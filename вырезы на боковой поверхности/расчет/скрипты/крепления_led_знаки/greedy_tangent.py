# -*- coding: utf-8 -*-
import os,sys,json,math,numpy as np
sys.path.insert(0,r"C:\Users\HOME_PC\Documents\llm\signled")
from tangent_test import build_str, smooth_curve, concat, get_path, arc_resample_pts, point_at

def dense_curve(curve,closed=False,step=0.1):
    pts=np.asarray(curve,float)
    if closed:
        if np.linalg.norm(pts[0]-pts[-1])>1e-6: pts=np.vstack([pts,pts[0]])
    seg=np.linalg.norm(np.diff(pts,axis=0),axis=1); s=np.cumsum(np.r_[0,seg]); L=s[-1]
    n=max(4,int(math.ceil(L/step))); ss=np.linspace(0,L,n+1)
    x=np.interp(ss,s,pts[:,0]); y=np.interp(ss,s,pts[:,1]); return np.c_[x,y],ss

def greedy_open(curve,pitch=13.0,offset=0.0,tol=0.02):
    dense,ss=dense_curve(curve,False,0.1); L=ss[-1]
    def pos(a):
        a=max(0.0,min(L,a)); return np.array([np.interp(a,ss,dense[:,0]),np.interp(a,ss,dense[:,1])])
    s0=min(max(offset,0.0),L)
    pts=[pos(s0)]; arcs=[s0]; cur=s0
    while True:
        nxt=None
        # search starting at cur+pitch chunk; scan dense samples
        i0=int(np.searchsorted(ss,cur+pitch*0.6))
        for i in range(i0,len(ss)):
            d=np.linalg.norm(dense[i]-pts[-1])
            if d>=pitch-tol: nxt=i; break
        if nxt is None: break
        pts.append(dense[nxt]); arcs.append(float(ss[nxt])); cur=float(ss[nxt])
    return np.array(pts),np.array(arcs),L

def tangent_open_balanced(curve,pitch=13.0):
    pts,arcs,L=greedy_open(curve,pitch,0.0)
    used=arcs[-1]-arcs[0]; leftover=max(0.0,L-used)
    pts,arcs,L=greedy_open(curve,pitch,leftover/2.0)
    # report gaps to endpoints
    return pts,arcs,L,dict(gap_start=float(arcs[0]),gap_end=float(L-arcs[-1]))

def greedy_closed(curve,pitch=13.0,phase=0.0,tol=0.02):
    dense,ss=dense_curve(curve,True,0.1); L=ss[-1]
    def pos(a):
        a=a%L; return np.array([np.interp(a,ss,dense[:,0]),np.interp(a,ss,dense[:,1])])
    s0=phase%L; pts=[pos(s0)]; arcs=[s0]; cur=s0
    while True:
        nxt=None
        # search increasing unwrapped arc
        a0=cur+pitch*0.6
        # sample dense indices along unwrapped
        # use dense samples array extended
        start_id=int(np.floor(a0/0.1))
        # simple scan with dense index modulo but ensure unwrapped <= s0+L-pitch? 
        # find first arc t in (cur, s0+L] such that chord >= pitch
        t=cur+0.1
        while t<=s0+L+1e-9:
            q=pos(t)
            if np.linalg.norm(q-pts[-1])>=pitch-tol:
                nxt=t; break
            t+=0.1
        if nxt is None: break
        if nxt>=s0+L-1e-6: break
        pts.append(pos(nxt)); arcs.append(nxt); cur=nxt
    # check wrap chord last->first and last arc not too close to closure
    close_chord=float(np.linalg.norm(pts[0]-pts[-1])) if len(pts)>1 else 0.0
    wrap_arc=float(s0+L-cur)
    return np.array(pts),np.array(arcs),L,dict(wrap_chord=close_chord,wrap_arc=wrap_arc)

def tangent_closed_best(curve,pitch=13.0):
    L=dense_curve(curve,True,0.2)[1][-1]
    best=None
    for ph in np.arange(0,L,max(0.5,pitch/30)):
        pts,arcs,_,info=greedy_closed(curve,pitch,float(ph))
        n=len(pts); wrapc=info['wrap_chord']
        if wrapc<pitch-0.05:  # last too close to first -> overlap
            pts=pts[:-1]; arcs=arcs[:-1]; wrapc=float(np.linalg.norm(pts[0]-pts[-1])) if len(pts)>1 else 0
        # score: more points, then wrap chord close to pitch/small gap, then balanced
        score=(n, -max(0,wrapc-pitch)) # we want wrap chord >=13; larger gap means less touching but no overlap; prefer small gap >=13? max points fixed; prefer wrap chord near13? We'll just note
        if best is None or n>best[0] or (n==best[0] and wrapc<best[1]):
            best=(n,float(wrapc),pts,arcs,info)
    return best

if __name__=='__main__':
    for name in ['бесконечность','замкнутый двойной интеграл','лапласиан','частная производная']:
        S=build_str(name); print('===',name)
        for key,(typ,c) in S.items():
            if typ=='open':
                pts,arcs,L,info=tangent_open_balanced(c); print(' ',key,'open L%.1f pts%d gaps %.1f/%.1f'%(L,len(pts),info['gap_start'],info['gap_end']))
            else:
                n,wrap,pts,arcs,info=tangent_closed_best(c); print(' ',key,'closed L%.1f pts%d wrap chord %.1f'%(L:=info['wrap_arc']+arcs[-1]-arcs[0] if False else 0,n,wrap))
