# -*- coding: utf-8 -*-
import os,sys,json,math,numpy as np
sys.path.insert(0,r"C:\Users\HOME_PC\Documents\llm\signled")
from tangent_test import build_str
from greedy_tangent import dense_curve, greedy_open
from optimize_positions import opt_open_endpoints
from closed_chain import closed_chain
from integral_network import nearest_param, trim_curve_dense
from shapely.geometry import Polygon,Point
# load window polygons for containment checks
CONT=r"C:\Users\HOME_PC\Documents\мои чертежи\мак студио подставка-фильтр\вырезы на боковой поверхности\рассчет\контуры"
def window_poly(name):
    if name=='бесконечность':
        j=json.load(open(os.path.join(CONT,'бесконечность_контуры.json'),encoding='utf-8')); return Polygon(j['outer'],j['holes']).buffer(0)
    if name=='замкнутый двойной интеграл':
        j=json.load(open(os.path.join(CONT,'замкнутый_двойной_интеграл_контуры.json'),encoding='utf-8')); return Polygon(j['outers'][0],j['holes']).buffer(0)
    if name=='лапласиан':
        j=json.load(open(os.path.join(CONT,'лапласиан_контуры.json'),encoding='utf-8')); from shapely.ops import unary_union
        polys=[]
        for o in j['outers']:
            P=Polygon(o); hs=[h for h in j['holes'] if P.contains(Polygon(h).representative_point())]; polys.append(Polygon(o,hs))
        return unary_union(polys)
    if name=='частная производная':
        j=json.load(open(os.path.join(CONT,'частная_производная_контуры.json'),encoding='utf-8')); return Polygon(j['outers'][0],j['holes']).buffer(0)

def greedy_with_tail(curve,pitch=13.0,direction='fwd'):
    """tangent stepping from start endpoint; return points/arcs, leftover chord to other endpoint, curve"""
    c=curve if direction=='fwd' else curve[::-1].copy()
    p,a,L=greedy_open(c,pitch,0.0)
    end=np.array(c[-1]); lastchord=float(np.linalg.norm(p[-1]-end))
    return p,a,L,lastchord,c

def tangent_open_terminal(curve,pitch=13.0):
    """from grid: tangent cups along curve including start endpoint; if endpoint cup can be added by slight outward shift (<=3mm), add it."""
    p,a,L,last,dirc=greedy_with_tail(curve,pitch,'fwd')
    pts=list(p); info=dict(shift=0.0,added_endpoint=False,last_gap=last)
    if last>=pitch-0.05:
        pts.append(np.array(dirc[-1])); info['added_endpoint']=True
    elif last<pitch-0.05 and len(p)>=2:
        # try shift endpoint outward so chord=pitch
        e=np.array(dirc[-1]); u=e-p[-1]; d=np.linalg.norm(u)
        need=pitch-last
        if need<=3.0:
            shift_e=e+u/d*need
            pts.append(shift_e); info['shift']=float(need); info['added_endpoint']=True
    return np.array(pts),info

def build_final():
    OUT={}
    # ---------- infinity ----------
    S=build_str('бесконечность')
    pl,_,_=opt_open_endpoints(S['left'][1]); pr,_,_=opt_open_endpoints(S['right'][1])
    left=pl[1:-1]; right=pr[1:-1]; M=np.array([0.3,-24.2])
    pts=np.vstack([left,M,right[::-1]])
    # chain: left 0..10, M 11, right reversed 12..22
    chain=list(range(len(pts)))
    OUT['бесконечность']=dict(points=pts,chain=chain,meta=dict(left_n=len(left),mid=len(left),right_n=len(right)))
    # ---------- laplacian ----------
    S=build_str('лапласиан')
    N,P,arcs,npts,Ln=closed_chain(S['nabla'][1],13.0,0.0)
    # order start N5 -> ... -> N4 (break edge N4-N5)
    order=[5,6,7,8,9,10,11,12,13,0,1,2,3,4]
    nab=npts[order]
    # digit2 greedy offset 4 + shifted foot
    c=S['digit2'][1]
    p4,a4,L4=greedy_open(c,13.0,4.0)
    endpt=np.array(c[-1]); lastchord=float(np.linalg.norm(p4[-1]-endpt)); u=endpt-p4[-1]; d=np.linalg.norm(u); need=13.0-lastchord
    foot=endpt+u/d*max(need,0.0)
    dig=np.vstack([p4,foot])
    pts=np.vstack([nab,dig]); chain=list(range(len(pts)))
    OUT['лапласиан']=dict(points=pts,chain=chain,meta=dict(nab_n=len(nab),digit=[p.round(3).tolist() for p in p4]+[foot.round(3).tolist()],foot_shift=float(need)))
    # ---------- partial derivative ----------
    S=build_str('частная производная')
    # use optimized arcs from previous script saved manually: recompute quickly? reuse coordinates hardcoded from optimization output
    T=np.array([[-14.99,7.25],[-12.05,19.99],[-0.63,26.37],[12.44,26.87],[23.91,20.59],[30.11,9.07],[32.22,-3.84],[31.47,-16.9],[26.89,-29.36]])
    Lp=np.array([[26.89,-29.36],[24.26,-42.91],[18.63,-55.38],[10.57,-66.43],[-0.93,-73.85],[-14.43,-76.07],[-26.7,-70.01],[-31.96,-57.39],[-31.28,-43.74],[-26.12,-31.08],[-18.2,-19.95],[-7.06,-12.02],[6.47,-10.05],[18.4,-16.72]])
    # junction is T[-1] same as Lp[0]; chain T[0..7], junction, Lp[1..13]
    pts=np.vstack([T[:-1],Lp])
    chain=list(range(len(pts)))
    OUT['частная производная']=dict(points=pts,chain=chain,meta=dict(tail_n=8,loop_n=14))
    # ---------- closed double integral ----------
    S=build_str('замкнутый двойной интеграл'); Lc=S['left'][1]; Rc=S['right'][1]; Gc=S['ring'][1]
    approx={'TL':np.array([-15.76,-7.26]),'TR':np.array([20.19,-8.51]),'BL':np.array([-18.8,-40.02]),'BR':np.array([16.7,-41.0])}
    # use junctions same as prior
    J=approx
    BL=nearest_param(Lc,False,J['BL'])[0]; TL=nearest_param(Lc,False,J['TL'])[0]; Llen=dense_curve(Lc,False,0.1)[1][-1]
    BR=nearest_param(Rc,False,J['BR'])[0]; TR=nearest_param(Rc,False,J['TR'])[0]; Rlen=dense_curve(Rc,False,0.1)[1][-1]
    rs={k:nearest_param(Gc,True,v)[0] for k,v in J.items()}; orderr=sorted(rs.items(),key=lambda kv:kv[1]); Glen=dense_curve(Gc,True,0.1)[1][-1]
    arms={
     'L_bot':trim_curve_dense(Lc,False,0,BL),'L_mid':trim_curve_dense(Lc,False,BL,TL),'L_top':trim_curve_dense(Lc,False,TL,Llen),
     'R_bot':trim_curve_dense(Rc,False,0,BR),'R_mid':trim_curve_dense(Rc,False,BR,TR),'R_top':trim_curve_dense(Rc,False,TR,Rlen),
    }
    for i in range(4):
        k1,s1=orderr[i]; k2,s2=orderr[(i+1)%4]; s2u=s2 if s2>s1 else s2+Glen
        arms[f'ring_{k1}_{k2}']=trim_curve_dense(Gc,True,s1,s2u)
    # record ordered points per arm; junction endpoints shared
    arm_pts={}; junc_map={'L_bot':('LB', 'BL'),'L_top':('TL','LT'),'R_bot':('RB','BR'),'R_top':('TR','RT')}
    # terminal arms: tangent from junction? Use greedy from junction orientation reversed so junction =start; but want bulb endpoint adjusted; use tangent_open_terminal on arm oriented junction->bulb
    # orientation: L_bot curve bottom bulb -> BL; reverse to BL->bulb. L_top curve TL->top bulb already junction->bulb.
    term_curves={'L_bot':arms['L_bot'][::-1].copy(),'L_top':arms['L_top'],'R_bot':arms['R_bot'][::-1].copy(),'R_top':arms['R_top']}
    term_junc={'L_bot':'BL','L_top':'TL','R_bot':'BR','R_top':'TR'}
    terms={}
    for nm,c in term_curves.items():
        p,info=tangent_open_terminal(c); terms[nm]=dict(pts=p,info=info,junction=term_junc[nm])
        print('term',nm,'curve L %.1f pts%d'%(dense_curve(c,False,0.1)[1][-1],len(p)),'info',info,'contain bulbs',[window_poly('замкнутый двойной интеграл').contains(Point(q)) or window_poly('замкнутый двойной интеграл').boundary.distance(Point(q))<1.5 for q in p[-1:]])
    # junction-junction curves: L_mid BL->TL, R_mid BR->TR, ring arcs both orientations
    mid={}
    for nm,c in [('L_mid',arms['L_mid']),('R_mid',arms['R_mid'])]:
        p,a,LL=opt_open_endpoints(c); mid[nm]=dict(pts=p); print('mid',nm,'L %.1f pts%d'%(LL,len(p)))
    ring_arcs={}
    for nm in arms:
        if nm.startswith('ring_'):
            p,a,LL=opt_open_endpoints(arms[nm]); ring_arcs[nm]=dict(pts=p); print('arc',nm,'L %.1f pts%d'%(LL,len(p)))
    # assemble all unique cups: junctions + arm points excluding junction endpoints
    Jcoords=J
    pts=[]; labels=[]
    for k,v in [('J_TL',J['TL']),('J_TR',J['TR']),('J_BL',J['BL']),('J_BR',J['BR'])]:
        pts.append(v); labels.append(k)
    for nm,d in terms.items():
        P=d['pts']; # first point is junction; rest new
        for i,q in enumerate(P):
            if i==0: continue
            pts.append(q); labels.append((nm,i))
    def add_between(nm,p):
        # p endpoints are junctions; add inner points only
        for i in range(1,len(p)-1): pts.append(p[i]); labels.append((nm,i))
    add_between('L_mid',mid['L_mid']['pts']); add_between('R_mid',mid['R_mid']['pts'])
    for nm,d in ring_arcs.items(): add_between(nm,d['pts'])
    pts=np.array(pts)
    OUT['замкнутый двойной интеграл']=dict(points=pts,chain=None,labels=labels,terms=terms,mid=mid,ring_arcs=ring_arcs,meta=dict(junc=J))
    return OUT

if __name__=='__main__':
    L=build_final()
    for name,d in L.items():
        pts=d['points']; print('===',name,'cups',len(pts))
        D=np.linalg.norm(pts[:,None]-pts[None,:],axis=2); np.fill_diagonal(D,1e9)
        close=[(round(float(D[i,j]),2),i,j) for i in range(len(pts)) for j in range(i+1,len(pts)) if D[i,j]<12.95]
        print(' close<12.95',close,'min dist %.2f'%D.min())
        print(' bounds',np.round(pts.min(0),1).tolist(),np.round(pts.max(0),1).tolist())


