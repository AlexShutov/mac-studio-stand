# -*- coding: utf-8 -*-
import os,sys,json,math,random,numpy as np
from shapely.geometry import Point,LineString,Polygon
from shapely.ops import unary_union
sys.path.insert(0,r"C:\Users\HOME_PC\Documents\llm\signled")
import layouts as LY
from final_tangent_layout import build_final, window_poly
from tangent_test import build_str
from greedy_tangent import dense_curve, greedy_open
from integral_network import nearest_param, trim_curve_dense

FLANGE_R=LY.FLANGE_R; CUP_R_OUT=LY.CUP_R_OUT; CUP_R_IN=LY.CUP_R_IN; EAR_R=LY.EAR_R; EAR_PAD_R=LY.EAR_PAD_R; HOLE_R=LY.HOLE_R
STRIP_HALF=LY.STRIP_HALF; CH_OUT_HALF=LY.CH_OUT_HALF; CH_IN_HALF=LY.CH_IN_HALF; PANEL_T=LY.PANEL_T; PANEL_MARGIN=LY.PANEL_MARGIN; STUB_LEN=LY.STUB_LEN

def auto_stub(pts,cup):
    P0=pts[cup]; best=None
    fx0=float(pts[:,0].min()-FLANGE_R); fx1=float(pts[:,0].max()+FLANGE_R); fz0=float(pts[:,1].min()-FLANGE_R); fz1=float(pts[:,1].max()+FLANGE_R)
    for deg in np.arange(0,360,2.5):
        a=math.radians(deg); end=P0+STUB_LEN*np.array([math.cos(a),math.sin(a)])
        seg=LineString([P0,end]); bb=seg.bounds
        dcup=min(seg.distance(Point(pts[k])) for k in range(len(pts)) if k!=cup)
        ext=max(0.0,fx0-(bb[0]-STRIP_HALF),(bb[2]+STRIP_HALF)-fx1,fz0-(bb[1]-STRIP_HALF),(bb[3]+STRIP_HALF)-fz1)
        score=dcup-2.5*ext
        if best is None or score>best[0]: best=(score,deg,end,dcup)
    return best[0],best[1],best[2]

def build_all():
    F=build_final()
    L={}
    # --- infinity ---
    pts=F['бесконечность']['points']; chain=list(range(len(pts)))
    L['бесконечность']=dict(symbol='∞',title='∞ (бесконечность)',points=pts,chain=chain,wall_bounds=(-62.0,62.0,-83.0,44.5))
    # --- laplacian ---
    pts=F['лапласиан']['points']; chain=list(range(len(pts)))
    L['лапласиан']=dict(symbol='∇²',title='∇² (лапласиан)',points=pts,chain=chain,wall_bounds=(-64.5,64.5,-83.0,44.5))
    # --- partial ---
    pts=F['частная производная']['points']; chain=list(range(len(pts)))
    L['частная производная']=dict(symbol='∂',title='∂ (частная производная)',points=pts,chain=chain,wall_bounds=(-47.5,47.5,-83.0,44.4))
    # --- integral: rebuild points with corrected ring_TR_BR and optimized chain order from prior analysis ---
    D=F['замкнутый двойной интеграл']; pts=list(D['points']); labels=list(D['labels'])
    idx=[i for i,l in enumerate(labels) if isinstance(l,tuple) and l[0]=='ring_TR_BR']
    S=build_str('замкнутый двойной интеграл'); Gc=S['ring'][1]
    J={'TL':np.array([-15.76,-7.26]),'TR':np.array([20.19,-8.51]),'BL':np.array([-18.8,-40.02]),'BR':np.array([16.7,-41.0])}
    rs={k:nearest_param(Gc,True,v)[0] for k,v in J.items()}; order=sorted(rs.items(),key=lambda kv:kv[1]); Glen=dense_curve(Gc,True,0.1)[1][-1]
    iTR=[k for k,(kk,v) in enumerate(order) if kk=='TR'][0]; k1,s1=order[iTR]; k2,s2=order[(iTR+1)%4]; s2u=s2 if s2>s1 else s2+Glen
    arc=trim_curve_dense(Gc,True,s1,s2u); p,a,LL=greedy_open(arc,13.0,0.0); B=J['BR']; c1=p[-2]; c2=B; d=np.linalg.norm(c2-c1); rr=13.0
    midpt=c1+(c2-c1)*0.5; h=math.sqrt(max(0,rr*rr-(d/2)**2)); perp=np.array([-(c2-c1)[1],(c2-c1)[0]])/d
    cands=[midpt+perp*h,midpt-perp*h]; poly=window_poly('замкнутый двойной интеграл'); good=[q for q in cands if poly.contains(Point(q))]; q3=good[0] if good else p[-1]
    npts=[]; nlabels=[]
    for i,(q,l) in enumerate(zip(pts,labels)):
        if i==idx[0]: npts.extend([p[1],p[2],q3]); nlabels.extend([('ring_TR_BR',1),('ring_TR_BR',2),('ring_TR_BR',3)])
        elif i in idx: continue
        else: npts.append(q); nlabels.append(l)
    pts=np.array(npts); labels=nlabels
    # nudge any tiny overlaps (<13.0) to 13.02
    for _ in range(5):
        Dm=np.linalg.norm(pts[:,None]-pts[None,:],axis=2); np.fill_diagonal(Dm,1e9)
        changed=False
        for i in range(len(pts)):
            for j in range(i+1,len(pts)):
                if Dm[i,j]<13.0:
                    u=pts[j]-pts[i]; u=u/np.linalg.norm(u); delta=(13.02-Dm[i,j])*0.5
                    pts[i]-=u*delta; pts[j]+=u*delta; changed=True
        if not changed: break
    # chain order optimized (hardcoded from optimizer result; remap indices!)
    # old indices mapping: new points order differs due added one; reconstruct mapping by labels/coords via optimizer rerun quickly -> do greedy search with fixed seed
    n=len(pts); Dm=np.linalg.norm(pts[:,None]-pts[None,:],axis=2); np.fill_diagonal(Dm,1e9); ADJ=13.8
    def ec(a,b): return 0.02 if Dm[a,b]<=ADJ else Dm[a,b]+5.0
    def cost(p): return sum(ec(p[i],p[i+1]) for i in range(n-1))
    def chans_of(p): return [(p[i],p[i+1],float(Dm[p[i],p[i+1]])) for i in range(n-1) if Dm[p[i],p[i+1]]>ADJ]
    best=None; bestc=1e18; random.seed(3)
    for restart in range(100):
        start=random.randrange(n); pp=[start]; rem=set(range(n))-{start}
        while rem:
            u=pp[-1]; v=min(rem,key=lambda x: ec(u,x)+random.random()*0.3); pp.append(v); rem.remove(v)
        c=cost(pp); improved=True; guard=0
        while improved and guard<30:
            improved=False; guard+=1
            for i in range(n-1):
                for j in range(i+2,n):
                    qq=pp[:]; qq[i+1:j+1]=reversed(qq[i+1:j+1]); cc=cost(qq)
                    if cc<c-1e-6: pp=qq; c=cc; improved=True; break
                if improved: break
            if improved: continue
            for i in range(n):
                for j in range(n):
                    if i==j or abs(i-j)==1: continue
                    qq=pp[:]; v=qq.pop(i); qq.insert(j,v); cc=cost(qq)
                    if cc<c-1e-6: pp=qq; c=cc; improved=True; break
                if improved: break
        ch=chans_of(pp)
        if best is None or (len(ch),c)<(len(chans_of(best) if best else []),bestc):
            best=pp[:]; bestc=c
    chain=list(best); jumps=chans_of(chain)
    print('∯ chain channels',len(jumps),[(i+1,chain.index(a)+1,chain.index(b)+1,round(d,1)) for i,(a,b,d) in enumerate(jumps)])
    L['замкнутый двойной интеграл']=dict(symbol='∯',title='∯ (замкнутый двойной интеграл)',points=pts,chain=chain,wall_bounds=(-50.0,50.0,-83.0,44.4),labels=labels,jumps=jumps)
    # --- channels & pins & footprints ---
    for name,lay in L.items():
        pts=lay['points'].copy(); chain=lay['chain']; n=len(pts)
        # enforce no overlap: all centre distances >= 13.02 mm (cup outer diameter 13.0)
        for _ in range(8):
            Dn=np.linalg.norm(pts[:,None]-pts[None,:],axis=2); np.fill_diagonal(Dn,1e9); ch=False
            for i in range(n):
                for j in range(i+1,n):
                    if Dn[i,j]<13.02:
                        u=pts[j]-pts[i]; u=u/np.linalg.norm(u); dd=(13.02-Dn[i,j])*0.5; pts[i]-=u*dd; pts[j]+=u*dd; ch=True
            if not ch: break
        lay['points']=pts
        chans=[]
        # internal gaps/transitions as channels:
        if name=='бесконечность':
            pairs=[(10,11,'переход через перекрестие 1'),(11,12,'переход через перекрестие 2')]
        elif name=='лапласиан':
            pairs=[(13,14,'канал от знака ∇ к цифре 2')]
        elif name=='частная производная':
            pairs=[]
        else:
            pairs=[(lay['chain'][lay['chain'].index(a) if False else 0] if False else a, b, 'переход между частями') for a,b,d in lay['jumps']]
        # make sure bridge pairs in chain sequence consecutive positions
        for k,(a,b,desc) in enumerate(pairs,1):
            chans.append(dict(id=f'br{k}',kind='bridge',cup_from=int(a),cup_to=int(b),pts=np.array([pts[a],pts[b]]),desc=desc,label=f'КАНАЛ {k}'))
        # add inlet/outlet
        startcup=chain[0]; endcup=chain[-1]
        manual_dirs={'бесконечность':{'in':180.0,'out':0.0}}.get(name,{})
        for cid,cup,kind,label in [('in',startcup,'inlet','ВХОД 3×AWG30'),('out',endcup,'outlet','ВЫХОД 3×AWG30')]:
            if cid in manual_dirs:
                deg=manual_dirs[cid]; a=math.radians(deg); end=pts[cup]+STUB_LEN*np.array([math.cos(a),math.sin(a)])
                sc=min(LineString([pts[cup],end]).distance(Point(pts[k])) for k in range(n) if k!=cup)
            else: sc,deg,end=auto_stub(pts,cup)
            chans.append(dict(id=cid,kind=kind,cup_from=int(cup),cup_to=None,pts=np.array([pts[cup],end]),label=label,dir_deg=float(deg),stub_clear=float(sc)))
        lay['chans']=chans
        # validate channel clearance
        for c in chans:
            Lc=LineString(c['pts']); excluded={c['cup_from']} | ({c['cup_to']} if c.get('cup_to') is not None else set())
            dm=min((Lc.distance(Point(pts[k])),k) for k in range(n) if k not in excluded)
            if c['kind']=='bridge' and dm[0]<6.5: print('  WARN channel',name,c['id'],'min cup dist %.2f to %d'%dm)
        # ears pins every3rd chain position
        fx0=float(pts[:,0].min()-FLANGE_R); fx1=float(pts[:,0].max()+FLANGE_R); fz0=float(pts[:,1].min()-FLANGE_R); fz1=float(pts[:,1].max()+FLANGE_R)
        chan_lines=[LineString(c['pts']) for c in chans]
        pins=[]; chosen=[]
        for pos in range(0,len(chain),3):
            cup=chain[pos]; P0=pts[cup]; best_ear=None
            for deg in np.arange(0,360,2.5):
                a=math.radians(deg); c=P0+EAR_R*np.array([math.cos(a),math.sin(a)])
                dcup=min(np.linalg.norm(c-pts[k]) for k in range(n) if k!=cup)-(CUP_R_IN+HOLE_R)
                dch=min(l.distance(Point(c)) for l in chan_lines)-(CH_IN_HALF+HOLE_R)
                dother=min([np.linalg.norm(c-o['center']) for o in pins],default=999)-(2*HOLE_R+1.0)
                ext=max(0.0,fx0-(c[0]-EAR_PAD_R),(c[0]+EAR_PAD_R)-fx1,fz0-(c[1]-EAR_PAD_R),(c[1]+EAR_PAD_R)-fz1)
                score=min(dcup,dch,dother)-3.0*ext
                if best_ear is None or score>best_ear[0]: best_ear=(score,deg,c,dcup,dch,dother,ext)
            pins.append(dict(pos=pos,seq=pos+1,cup=int(cup),deg=float(best_ear[1]),center=[float(best_ear[2][0]),float(best_ear[2][1])],clearance=dict(cup=float(best_ear[3]),chan=float(best_ear[4]),ear=float(best_ear[5])),ext=float(best_ear[6])))
        lay['pins']=pins
        parts=[Point(pts[k]).buffer(FLANGE_R,resolution=24) for k in range(n)]
        for c in chans: parts.append(LineString(c['pts']).buffer(STRIP_HALF,cap_style='round',join_style='round',resolution=8))
        for e in pins: parts.append(Point(e['center']).buffer(EAR_PAD_R,resolution=16))
        holder=unary_union(parts).buffer(0); panel=holder.buffer(PANEL_MARGIN,join_style='round',resolution=12).buffer(0)
        lay['holder_shape']=holder; lay['panel_shape']=panel
        def desc(geom):
            gs=[geom] if geom.geom_type=='Polygon' else list(geom.geoms)
            return dict(area=round(float(geom.area),1),bounds=[round(float(v),2) for v in geom.bounds],ext=round(float(geom.bounds[2]-geom.bounds[0]),2),ey=round(float(geom.bounds[3]-geom.bounds[1]),2),holes=int(sum(len(g.interiors) for g in gs)),polys=len(gs),valid=bool(geom.is_valid))
        lay['holder_stats']=desc(holder); lay['panel_stats']=desc(panel)
        Dm=np.linalg.norm(pts[:,None]-pts[None,:],axis=2); np.fill_diagonal(Dm,1e9)
        print('===',name,'cups',n,'pins',len(pins),'channels',len(chans),'min dist %.2f'%Dm.min())
        print(' channels',[(c['id'],c['kind'],round(LineString(c['pts']).length,1)) for c in chans])
        print(' pin min clear',min(e['clearance']['cup'] for e in pins),min(e['clearance']['chan'] for e in pins),min(e['clearance']['ear'] for e in pins))
        print(' panel',lay['panel_stats'],'wall',lay['wall_bounds'])
    return L

if __name__=='__main__':
    L=build_all()



