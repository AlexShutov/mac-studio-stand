# -*- coding: utf-8 -*-
import sys,os,math,numpy as np
sys.path.insert(0,r"C:\Users\HOME_PC\Documents\llm\signled")
from skel_test import load_signs,rasterize,thin_zhang_suen
import matplotlib; matplotlib.use('Agg'); import matplotlib.pyplot as plt
from matplotlib.collections import LineCollection

def clean_graph(sk):
    ys,xs=np.nonzero(sk); pts=set(zip(ys.tolist(),xs.tolist()))
    adj={p:[] for p in pts}
    for y,x in pts:
        for dy,dx in [(0,1),(0,-1),(1,0),(-1,0)]:
            if (y+dy,x+dx) in pts: adj[(y,x)].append((y+dy,x+dx))
        for dy,dx in [(1,1),(1,-1),(-1,1),(-1,-1)]:
            if (y+dy,x+dx) in pts:
                if (y+dy,x) in pts or (y,x+dx) in pts: continue
                adj[(y,x)].append((y+dy,x+dx))
    return {p:list(set(v)) for p,v in adj.items()}

def trace_paths(adj):
    deg={p:len(v) for p,v in adj.items()}; vis=set(); out=[]
    def ek(a,b): return (a,b) if a<b else (b,a)
    nodes=[p for p,d in deg.items() if d!=2]
    for st in nodes:
        for nb in adj[st]:
            if ek(st,nb) in vis: continue
            path=[st,nb]; vis.add(ek(st,nb)); prev,cur=st,nb
            while deg.get(cur,0)==2:
                nxts=[q for q in adj[cur] if q!=prev]
                nxt=None
                for q in nxts:
                    if ek(cur,q) not in vis: nxt=q; break
                if nxt is None: break
                vis.add(ek(cur,nxt)); path.append(nxt); prev,cur=cur,nxt
            out.append(path)
    for st in adj:
        for nb in adj[st]:
            if ek(st,nb) in vis: continue
            path=[st,nb]; vis.add(ek(st,nb)); prev,cur=st,nb
            while cur!=st:
                nxts=[q for q in adj[cur] if q!=prev]
                nxt=None
                for q in nxts:
                    if ek(cur,q) not in vis: nxt=q; break
                if nxt is None: break
                vis.add(ek(cur,nxt)); path.append(nxt); prev,cur=cur,nxt
            out.append(path)
    return out,deg

if __name__=='__main__':
    for name,(polys,sym) in load_signs().items():
        mask,origin=rasterize(polys,0.5,pad=3); sk=thin_zhang_suen(mask); adj=clean_graph(sk); paths,deg=trace_paths(adj)
        x0,y0,st=origin
        print('===',name,'nodes deg!=2',sum(1 for d in deg.values() if d!=2),'paths',len(paths))
        lens=[]; segs=[]
        for k,p in enumerate(paths):
            arr=np.array(p,float); xy=np.c_[x0+(arr[:,1]+.5)*st,y0+(arr[:,0]+.5)*st]
            L=float(np.sum(np.linalg.norm(np.diff(xy,axis=0),axis=1))); lens.append((L,len(p),tuple(np.round(xy[0],1)),tuple(np.round(xy[-1],1))))
            if L>4: segs.append(xy)
        lens.sort(reverse=True)
        for L,n,a,b in lens[:18]: print('  L %.1f n %d %s -> %s'%(L,n,a,b))
        fig,ax=plt.subplots(figsize=(10,10))
        for p in polys:
            ax.plot(*np.array(p.exterior.coords).T,color='#0c5c4a',lw=0.6)
            for h in p.interiors: ax.plot(*np.array(h.coords).T,color='#0c5c4a',lw=0.6)
        cols=['#1f77b4','#d62728','#ff7f0e','#2ca02c','#9467bd','#8c564b','#e377c2','#17becf']
        for i,xy in enumerate(segs): ax.plot(xy[:,0],xy[:,1],color=cols[i%len(cols)],lw=2.0)
        ax.set_aspect('equal'); ax.set_title(f'{sym}: paths>4mm {len(segs)}')
        fig.savefig(os.path.join(r'C:\Users\HOME_PC\AppData\Local\Temp\kilo',f'cleanpaths_{name}.png'),dpi=110); plt.close(fig)
