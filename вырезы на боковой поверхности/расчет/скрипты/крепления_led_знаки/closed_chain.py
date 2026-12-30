import sys,math,numpy as np
sys.path.insert(0,r"C:\Users\HOME_PC\Documents\llm\signled")
from tangent_test import build_str
from greedy_tangent import dense_curve

def chord_step_arc(D,ss,L,cur,P,start_scan=0.2):
    # first arc t>cur (unwrapped) where chord to point(cur) >= P; interpolate linearly between dense samples
    def pos(a):
        a=a%L; return np.array([np.interp(a,ss,D[:,0]),np.interp(a,ss,D[:,1])])
    p0=pos(cur); t=cur+start_scan
    prev_t=cur; prev_d=0.0
    while t<=cur+L+1e-9:
        d=np.linalg.norm(pos(t)-p0)
        if d>=P:
            # refine bisection between prev_t and t using dense interpolation; but pos(t) periodic; unwrapped okay via interp mod
            lo,hi=prev_t,t
            for _ in range(12):
                mid=0.5*(lo+hi); dm=np.linalg.norm(pos(mid)-p0)
                if dm<P: lo=mid
                else: hi=mid
            return hi
        prev_t=t; t+=0.05
    return None

def closed_chain(curve,pitch=13.0,s0=0.0,tol=1e-3,maxP=30.0):
    D,ss=dense_curve(curve,True,0.1); L=ss[-1]
    def pos(a):
        a=a%L; return np.array([np.interp(a,ss,D[:,0]),np.interp(a,ss,D[:,1])])
    # determine max N: try descending from floor(L/pitch)+2
    for N in range(int(L/pitch)+2,2,-1):
        def final_arc(P):
            cur=s0
            for i in range(N):
                nxt=chord_step_arc(D,ss,L,cur,P)
                if nxt is None: return None
                cur=nxt
            return cur-(s0+L)
        lo=pitch*0.8; hi=min(maxP,pitch*1.6)
        flo=final_arc(lo); fhi=final_arc(hi)
        if flo is None or fhi is None: continue
        if flo>0: continue  # even tiny P overshoots length? can't fit N
        if fhi<0: continue
        for _ in range(30):
            mid=0.5*(lo+hi); fm=final_arc(mid)
            if fm is None: fm=1e9
            if fm>0: hi=mid
            else: lo=mid
        P=0.5*(lo+hi)
        if P>=pitch-1e-4:
            # generate points with arcs
            cur=s0; arcs=[cur]
            for i in range(N-1):
                cur=chord_step_arc(D,ss,L,cur,P); arcs.append(cur)
            pts=np.array([pos(a) for a in arcs])
            return N,P,arcs,pts,L
    return None

if __name__=='__main__':
    for name,key in [('замкнутый двойной интеграл','ring'),('частная производная','loop'),('лапласиан','nabla')]:
        c=build_str(name)[key][1]
        for s0 in [0.0]:
            r=closed_chain(c,13.0,s0)
            if r:
                N,P,arcs,pts,L=r; ch=np.linalg.norm(np.diff(np.vstack([pts,pts[0]]),axis=0),axis=1)
                print(name,key,'L %.1f'%L,'N',N,'P %.2f'%P,'chords min %.2f max %.2f'%(ch.min(),ch.max()),'s0',s0)
            else: print('none',name,key)
