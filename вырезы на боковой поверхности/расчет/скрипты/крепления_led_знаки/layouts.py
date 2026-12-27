# -*- coding: utf-8 -*-
import os,sys,json,math,numpy as np
from shapely.geometry import Point,LineString,Polygon
from shapely.ops import unary_union
SCRIPTS=r"C:\Users\HOME_PC\Documents\мои чертежи\мак студио подставка-фильтр\вырезы на боковой поверхности\угловые части\расчет\скрипты"
sys.path.insert(0,SCRIPTS); sys.path.insert(0,r"C:\Users\HOME_PC\Documents\llm\signled")

FLANGE_R=8.0; CUP_R_OUT=6.5; CUP_R_IN=5.0; EAR_R=8.9; EAR_PAD_R=2.4; HOLE_R=0.9; STRIP_HALF=3.5; CH_OUT_HALF=2.5; CH_IN_HALF=1.5
PANEL_T=0.5; PANEL_MARGIN=5.0; STUB_LEN=14.0

def bez(p0,p1,p2,p3,n=40):
    tt=np.linspace(0,1,n)[:,None]; p0,p1,p2,p3=[np.array(p,float) for p in (p0,p1,p2,p3)]
    return (1-tt)**3*p0+3*(1-tt)**2*tt*p1+3*(1-tt)*tt**2*p2+tt**3*p3

def polyline_len(pts):
    pts=np.array(pts,float); return float(np.sum(np.linalg.norm(np.diff(pts,axis=0),axis=1)))

def channel_clearance(pts, pts_all, exclude_cups=(), thr_note=None):
    # returns min distance from polyline to cup centers excluding endpoints ids
    line=LineString(pts); out={}
    for k,c in enumerate(pts_all):
        if k in exclude_cups: continue
        out[k]=float(line.distance(Point(c)))
    return out

def make_layouts():
    base=r"C:\Users\HOME_PC\Documents\llm\signled"
    L={}
    # ---------- infinity ----------
    p=np.load(os.path.join(base,'pts_бесконечность.npy'))
    # indices as N39
    chain=[9,24,30,6,25,12,27,0,23,11,21,5,20,10,22,2,37,19,   # left half end 19
           14,29,4,34,17,38,8,35,18,36,1,28,15,33,7,31,16,32,3,26,13] # right half
    # bridge channel 19->14 curved above cup9
    br=bez(( -14.8,-6.2),(-11.0,-10.2),(-1.5,-10.6),(5.2,-15.2),n=40)
    chans=[
      dict(id='in',kind='inlet',cup_from=9,cup_to=None,pts=np.array([p[9],[-6.2,-2.2]]),label='ВХОД 3×AWG30'),
      dict(id='br',kind='bridge',cup_from=19,cup_to=14,pts=br,label='канал через перекрестие: половинки ∞'),
      dict(id='out',kind='outlet',cup_from=13,cup_to=None,pts=None,label='ВЫХОД 3×AWG30'),
    ]
    L['бесконечность']=dict(symbol='∞',title='∞ (бесконечность)',points=p,chain=chain,chans=chans,
        wall_bounds=(-62.0,62.0,-83.0,44.5),group='L→R через канал перекрестия',channels_note='вход, канал перекрестия 19→14, выход')
    # ---------- closed double integral ----------
    p=np.load(os.path.join(base,'pts_замкнутый_двойной_интеграл.npy')); p=p.copy(); p[23]=[20.7,-3.5]
    chain=[2,38,17,34,8,26,53,16,32,4,30,15,28,11,33,22,47,6,51,25,14,27,5,48,50,37,9,42,19,39,3,43,1,20,41,10,49,23,29,7,40,18,24,36,12,31,52,35,13,46,21,45,0,44]
    # channel 3->43 above top arch
    br=np.vstack([[p[3]],bez((4.7,21.2),(9.5,26.8),(22.0,35.0),(37.2,27.8),n=50)[1:-1],[p[43]]])
    # better curve segmented points check later
    chans=[dict(id='in',kind='inlet',cup_from=2,cup_to=None,pts=None,label='ВХОД 3×AWG30'),
           dict(id='br',kind='bridge',cup_from=3,cup_to=43,pts=br,label='канал между частями интеграла: верх левого → верх правого'),
           dict(id='out',kind='outlet',cup_from=44,cup_to=None,pts=None,label='ВЫХОД 3×AWG30')]
    L['замкнутый двойной интеграл']=dict(symbol='∯',title='∯ (замкнутый двойной интеграл)',points=p,chain=chain,chans=chans,
        wall_bounds=(-50.0,50.0,-83.0,44.4),group='единая цепочка с одним каналом 3→43',channels_note='вход, канал между частями интеграла (верх), выход')
    # ---------- laplacian ----------
    p=np.load(os.path.join(base,'pts_лапласиан.npy'))
    idx=list(range(len(p))) # N35 indices 0..34 correspondence
    # rebuild nabla points using selected indices and new evenly spaced top edge
    nabla_ids=[8,16,4,31,21,9,19,0,18,11,20,5,22,10] # 14 original kept (exclude 32,33,34 and top originals 27,14,28,2,17 handled replaced)
    # top edge evenly spaced points from x -55.2..9.8 z=0.9 (first is point8 at (-55.2,2.9) already)
    top_new=[(-45.9,0.9),(-36.6,0.9),(-27.3,0.9),(-18.0,0.9),(-8.7,0.9),(0.6,0.9)]
    pts_nabla=[p[8]]+[np.array(q) for q in top_new]+[p[i] for i in nabla_ids if i!=8]
    # order: T0=(0.6,0.9) -> ... leftwards ->8 ->16->4->31->21->9->19->0->18->11->20->5->22->10
    # construct ordered list T0,T1.. reverse top_new? top points from -8.7 to -45.9? Let's set list:
    top_pts=[np.array([0.6,0.9]),np.array([-8.7,0.9]),np.array([-18.0,0.9]),np.array([-27.3,0.9]),np.array([-36.6,0.9]),np.array([-45.9,0.9])]
    rest=[8,16,4,31,21,9,19,0,18,11,20,5,22,10]
    pts=[]; chain=[]
    for q in top_pts: chain.append(len(pts)); pts.append(q)
    for i in rest: chain.append(len(pts)); pts.append(p[i])
    # digit2 from original indices
    dig=[3,26,13,25,6,24,12,23,1,30,15,29,7]
    dig_start=len(pts); digchain=[]
    for i in dig: digchain.append(len(pts)); pts.append(p[i])
    chain=chain+digchain
    pts=np.array(pts)
    # channel from nabla top-right point index corresponding p[10] (now at some index) to digit2 bulb p[3] (index?)
    # identify chain positions:
    # nabla last cup index = chain[19] (20th), digit start = dig_start
    n_last=chain[19]; d_start=dig_start
    br=np.array([pts[n_last],pts[d_start]])
    chans=[dict(id='in',kind='inlet',cup_from=chain[0],cup_to=None,pts=None,label='ВХОД 3×AWG30'),
           dict(id='br',kind='bridge',cup_from=n_last,cup_to=d_start,pts=br,label='канал от знака ∇ до цифры 2'),
           dict(id='out',kind='outlet',cup_from=digchain[-1],cup_to=None,pts=None,label='ВЫХОД 3×AWG30')]
    L['лапласиан']=dict(symbol='∇²',title='∇² (лапласиан)',points=pts,chain=chain,chans=chans,
        wall_bounds=(-64.5,64.5,-83.0,44.5),group='цепочка ∇ → канал → цепочка 2',channels_note='вход, канал ∇→2, выход')
    # ---------- partial derivative ----------
    p=np.load(os.path.join(base,'pts_частная_производная.npy'))
    chain=[1,25,12,23,6,24,13,26,3,28,15,30,7,11,22,2,34,19,9,36,16,31,4,21,10,17,32,0,20,33,8,35,18,5,29,14,27]
    chans=[dict(id='in',kind='inlet',cup_from=1,cup_to=None,pts=None,label='ВХОД 3×AWG30'),
           dict(id='out',kind='outlet',cup_from=27,cup_to=None,pts=None,label='ВЫХОД 3×AWG30')]
    L['частная производная']=dict(symbol='∂',title='∂ (частная производная)',points=p,chain=chain,chans=chans,
        wall_bounds=(-47.5,47.5,-83.0,44.4),group='единая непрерывная цепочка (петля разорвана у узла)',channels_note='только внешние вход и выход; внутренних каналов нет')
    return L

if __name__=='__main__':
    L=make_layouts()
    for name,lay in L.items():
        pts=lay['points']; chain=lay['chain']
        print('===',name,'cups',len(pts),'chain',len(chain),'unique',len(set(chain)))
        D=np.linalg.norm(pts[:,None]-pts[None,:],axis=2); np.fill_diagonal(D,1e9)
        # consecutive distances along chain
        seg=[(chain[i],chain[i+1],float(D[chain[i],chain[i+1]])) for i in range(len(chain)-1)]
        # skip channel endpoints
        chset={(c['cup_from'],c['cup_to']) for c in lay['chans'] if c['kind']=='bridge'}
        bad=[s for s in seg if s[2]>13.0 and (s[0],s[1]) not in chset and (s[1],s[0]) not in chset]
        print(' max link %.2f'%max(s[2] for s in seg),'bad>13',bad,'bridge',chset)
        # channels geometry
        for c in lay['chans']:
            if c['pts'] is None:
                # choose stub direction auto
                cup=c['cup_from']; P0=pts[cup]; best=None
                # exclude own cup and channel bridge? check clearance from all other cups and channel polylines
                for deg in np.arange(0,360,2.5):
                    a=math.radians(deg); end=P0+STUB_LEN*np.array([math.cos(a),math.sin(a)])
                    segline=LineString([P0,end])
                    dcup=min(segline.distance(Point(pts[k])) for k in range(len(pts)) if k!=cup)
                    # also clearance to existing bridge channels? skip
                    # boundary margin inside wall? leave open
                    score=dcup
                    # prefer pointing outward? no
                    if best is None or score>best[0]: best=(score,deg,end)
                c['pts']=np.array([P0,best[2]]); c['dir_deg']=float(best[1]); c['stub_clear']=float(best[0])
            Lc=LineString(c['pts']); excluded=set()
            if c.get('cup_from') is not None: excluded.add(c['cup_from'])
            if c.get('cup_to') is not None: excluded.add(c['cup_to'])
            dmin=min((Lc.distance(Point(pts[k])),k) for k in range(len(pts)) if k not in excluded)
            print('  chan',c['id'],c['kind'],'len %.1f'%Lc.length,'min_cup_dist %.2f to cup %s'%(dmin[0],dmin[1]), 'dir' in c and c.get('dir_deg'))
        # wall bounds vs approximate holder bounds
        print('  pts bounds',np.round(pts.min(0),1),np.round(pts.max(0),1),'wall',lay['wall_bounds'])
    # save for next stage? pickle via json simple

