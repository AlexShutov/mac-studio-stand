# -*- coding: utf-8 -*-
import os,sys,math,numpy as np
from scipy.optimize import minimize
sys.path.insert(0,r"C:\Users\HOME_PC\Documents\llm\signled")
from tangent_test import build_str, arc_resample_pts, point_at
from greedy_tangent import dense_curve, greedy_open, greedy_closed, tangent_closed_best

def opt_open_endpoints(curve,pitch=13.0):
    D,ss=dense_curve(curve,False,0.1); L=ss[-1]
    def pos(a): return np.array([np.interp(a,ss,D[:,0]),np.interp(a,ss,D[:,1])])
    # try maximum feasible interval count
    for N in range(int(math.floor(L/pitch)),0,-1):
        x0=np.linspace(0,L,N+1)[1:-1]
        if len(x0)==0:
            p=np.array([pos(0),pos(L)]); return p,np.array([0,L]),L
        def chords(x):
            aa=np.r_[0,x,L]; pp=np.array([pos(a) for a in aa]); return np.linalg.norm(np.diff(pp,axis=0),axis=1),aa,pp
        def obj(x):
            ch,aa,pp=chords(x); med=np.mean(ch); return np.sum((ch-med)**2)+250*np.sum(np.maximum(0,pitch+0.04-ch)**2)
        cons=[{'type':'ineq','fun':lambda x,i=i: x[i]-x[i-1]-0.3} for i in range(1,len(x0))]
        cons.append({'type':'ineq','fun':lambda x: L-x[-1]-0.3})
        for i in range(len(x0)+1): cons.append({'type':'ineq','fun':lambda x,i=i: chords(x)[0][i]-(pitch-0.05)})
        res=minimize(obj,x0,method='SLSQP',constraints=cons,bounds=[(0.15,L-0.15)]*len(x0),options={'maxiter':1500,'ftol':1e-9})
        ch,aa,pp=chords(res.x)
        if res.success and ch.min()>=pitch-0.06:
            return pp,aa,L
    # fallback greedy balanced
    best=None
    for off in np.arange(0,pitch,0.25):
        p,a,L2=greedy_open(curve,pitch,float(off)); gaps=(a[0],L2-a[-1])
        sc=(len(p),-max(gaps),-abs(gaps[0]-gaps[1]))
        if best is None or sc>best[0]: best=(sc,p,a,gaps)
    sc,p,a,gaps=best
    return p,a,L
def opt_closed(curve,pitch=13.0):
    D,ss=dense_curve(curve,True,0.1); L=ss[-1]
    def pos(a): a=a%L; return np.array([np.interp(a,ss,D[:,0]),np.interp(a,ss,D[:,1])])
    # choose N = greedy max points
    n,wrap,pts,arcs,info=tangent_closed_best(curve,pitch)
    N=n
    # initial arcs: evenly spaced with phase0
    x0=np.linspace(0,L,N+1)[1:-1]
    if len(x0)==0: return np.array([pos(0)]),np.array([0]),L
    def chords(x):
        aa=np.r_[0,x%L]; aa=np.sort(aa%L); pp=np.array([pos(a) for a in aa]); q=np.vstack([pp,pp[0]]); return np.linalg.norm(np.diff(q,axis=0),axis=1),aa,pp
    def obj(x):
        ch,aa,pp=chords(x); med=np.mean(ch); return np.sum((ch-med)**2)+100*np.sum(np.maximum(0,pitch-ch)**2)
    def unpack(x):
        aa=np.r_[0,np.sort(x%L)]; return aa
    cons=[]
    # use ordered variables directly instead of mod: x in increasing bounds [0,L]
    x0=np.linspace(0,L,N+1)[1:-1]
    def chords2(x):
        aa=np.r_[0,x,L]; pp=np.array([pos(a%L) for a in aa]); return np.linalg.norm(np.diff(pp,axis=0),axis=1),aa[:-1],pp[:-1],np.linalg.norm(pp[-1]-pp[0])
    def obj2(x):
        ch,_,_,wc=chords2(x); allc=np.r_[ch,wc]; med=np.mean(allc); return np.sum((allc-med)**2)+100*np.sum(np.maximum(0,pitch-allc)**2)
    for i in range(1,len(x0)): cons.append({'type':'ineq','fun':lambda x,i=i: x[i]-x[i-1]-0.5})
    cons.append({'type':'ineq','fun':lambda x: L-x[-1]-0.5})
    res=minimize(obj2,x0,method='SLSQP',constraints=cons,bounds=[(0.2,L-0.2)]*len(x0),options={'maxiter':1000,'ftol':1e-8})
    ch,aa,pp,wc=chords2(res.x); allc=np.r_[ch,wc]
    if res.success and allc.min()>=pitch-0.03:
        return pp,aa,L,allc
    # fallback: best greedy phase; then redistribute wrap leftover evenly by trying optimize with N-? keep greedy
    return pts,arcs,L,np.linalg.norm(np.diff(np.vstack([pts,pts[0]]),axis=0),axis=1)

if __name__=='__main__':
    for name in ['бесконечность','замкнутый двойной интеграл','лапласиан','частная производная']:
        S=build_str(name); print('===',name)
        for key,(typ,c) in S.items():
            if typ=='open':
                p,a,L=opt_open_endpoints(c); ch=np.linalg.norm(np.diff(p,axis=0),axis=1); print(' ',key,'open L%.1f pts%d chords min %.2f max %.2f'%(L,len(p),ch.min(),ch.max()))
            else:
                p,a,L,allc=opt_closed(c); print(' ',key,'closed L%.1f pts%d chords min %.2f max %.2f'%(L,len(p),allc.min(),allc.max()))



