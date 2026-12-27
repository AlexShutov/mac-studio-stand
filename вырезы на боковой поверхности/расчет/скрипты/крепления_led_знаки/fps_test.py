# -*- coding: utf-8 -*-
import sys,os,math,heapq,numpy as np
sys.path.insert(0,r"C:\Users\HOME_PC\Documents\llm\signled")
from skel_test import load_signs,rasterize,thin_zhang_suen
import matplotlib; matplotlib.use('Agg'); import matplotlib.pyplot as plt
from matplotlib.path import Path
from matplotlib.patches import PathPatch,Circle

def fps_skeleton(sk, origin, N, start=None):
    ys,xs=np.nonzero(sk); idx={p:i for i,p in enumerate(zip(ys.tolist(),xs.tolist()))}
    coords=np.c_[xs+0.5,ys+0.5]; n=len(ys)
    # adjacency using 8-neighbors with weights
    adj=[[] for _ in range(n)]
    for (y,x),i in idx.items():
        for dy in (-1,0,1):
            for dx in (-1,0,1):
                if dy==0 and dx==0: continue
                j=idx.get((y+dy,x+dx))
                if j is not None: adj[i].append((j,math.hypot(dx,dy)))
    def dijkstra(sources):
        dist=np.full(n,1e18); h=[]
        for s in sources:
            dist[s]=0; heapq.heappush(h,(0,s))
        while h:
            d,u=heapq.heappop(h)
            if d>dist[u]+1e-12: continue
            for v,w in adj[u]:
                nd=d+w
                if nd<dist[v]-1e-12: dist[v]=nd; heapq.heappush(h,(nd,v))
        return dist
    # start: pixel closest to polygon bbox top? choose argmin y then x? use start index if given else topmost-leftmost endpoint
    if start is None:
        # pick pixel with max y? actually top = min y in image coords; choose lexicographically smallest y then x
        i0=int(np.lexsort((xs,ys))[0])
    else: i0=idx[start]
    chosen=[i0]; dist=dijkstra([i0])
    for _ in range(N-1):
        i=int(np.argmax(dist)); chosen.append(i); dist=dijkstra(chosen)
    pts=np.array([[origin[0]+coords[i,0]*origin[2], origin[1]+coords[i,1]*origin[2]] for i in chosen])
    return pts,chosen

if __name__=='__main__':
    counts={'бесконечность':39,'замкнутый_двойной_интеграл':54,'лапласиан':35,'частная_производная':37}
    for name,(polys,sym) in load_signs().items():
        mask,origin=rasterize(polys,0.5,pad=3); sk=thin_zhang_suen(mask)
        N=counts[name]; pts,ch=fps_skeleton(sk,origin,N)
        # verify inside polygon
        from shapely.geometry import Point
        from shapely.ops import unary_union
        U=unary_union(polys); inside=sum(U.contains(Point(p)) or U.boundary.distance(Point(p))<0.6 for p in pts)
        print(name,'N',N,'inside',inside,'bounds',np.round(pts.min(0),1),np.round(pts.max(0),1))
        # nearest spacing stats
        D=np.linalg.norm(pts[:,None]-pts[None,:],axis=2); np.fill_diagonal(D,1e9)
        print(' nn min %.2f median %.2f max %.2f'%(D.min(1).min(),np.median(D.min(1)),D.min(1).max()))
        fig,ax=plt.subplots(figsize=(12,12))
        for p in polys:
            ax.add_patch(PathPatch(Path(np.array(p.exterior.coords)),fc='#d9f2ee',ec='#0c5c4a',lw=1.2))
            for h in p.interiors: ax.add_patch(PathPatch(Path(np.array(h.coords)),fc='white',ec='#0c5c4a',lw=1.2))
        for k,c in enumerate(pts):
            ax.add_patch(Circle(c,6.5,fc='none',ec='#1f9e83',lw=0.9,alpha=.8)); ax.add_patch(Circle(c,5.0,fc='none',ec='#0c5c4a',lw=0.6,alpha=.6))
            ax.plot(c[0],c[1],'o',color='#b02a74',ms=7); ax.text(c[0],c[1],str(k),ha='center',va='center',fontsize=6,color='white',fontweight='bold')
        ax.set_aspect('equal'); ax.set_title(f'{sym} FPS N={N}'); ax.grid(alpha=.2)
        fig.savefig(os.path.join(r'C:\Users\HOME_PC\AppData\Local\Temp\kilo',f'fps_{name}.png'),dpi=140); plt.close(fig)
        np.save(os.path.join(r'C:\Users\HOME_PC\Documents\llm\signled',f'pts_{name}.npy'),pts)


