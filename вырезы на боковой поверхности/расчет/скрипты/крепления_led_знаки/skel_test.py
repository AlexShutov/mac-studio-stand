# -*- coding: utf-8 -*-
import json,os,numpy as np
from shapely.geometry import Polygon,Point,LineString
from shapely.ops import unary_union
from PIL import Image, ImageDraw
from scipy.ndimage import distance_transform_edt, binary_dilation
import matplotlib; matplotlib.use('Agg'); import matplotlib.pyplot as plt
from matplotlib.path import Path
from matplotlib.patches import PathPatch,Circle

ROOT=r"C:\Users\HOME_PC\Documents\мои чертежи\мак студио подставка-фильтр\вырезы на боковой поверхности\рассчет\контуры"
def load_signs():
    out={}
    j=json.load(open(os.path.join(ROOT,'бесконечность_контуры.json'),encoding='utf-8'))
    out['бесконечность']=([Polygon(j['outer'],j['holes'])],'∞')
    j=json.load(open(os.path.join(ROOT,'замкнутый_двойной_интеграл_контуры.json'),encoding='utf-8'))
    out['замкнутый_двойной_интеграл']=([Polygon(j['outers'][0],j['holes'])],'∯')
    j=json.load(open(os.path.join(ROOT,'лапласиан_контуры.json'),encoding='utf-8'))
    polys=[]
    for o in j['outers']:
        P=Polygon(o); hs=[h for h in j['holes'] if P.contains(Polygon(h).representative_point())]
        polys.append(Polygon(o,hs))
    out['лапласиан']=(polys,'∇²')
    j=json.load(open(os.path.join(ROOT,'частная_производная_контуры.json'),encoding='utf-8'))
    out['частная_производная']=([Polygon(j['outers'][0],j['holes'])],'∂')
    return out

def rasterize(polys,step=0.5,pad=5.0):
    allb=unary_union(polys).bounds; x0,y0,x1,y1=allb
    x0-=pad; y0-=pad; x1+=pad; y1+=pad
    W=int(round((x1-x0)/step)); H=int(round((y1-y0)/step))
    img=Image.new('L',(W,H),0); dr=ImageDraw.Draw(img)
    def px(coords): return [((x-x0)/step,(y-y0)/step) for x,y in coords]
    for p in polys:
        dr.polygon(px(p.exterior.coords),fill=1)
        for h in p.interiors: dr.polygon(px(h.coords),fill=0)
    return np.array(img)>0,(x0,y0,step)

def thin_zhang_suen(img):
    I=img.astype(np.uint8).copy()
    changed=True
    while changed:
        changed=False
        for step in [0,1]:
            P=np.pad(I,1,mode='constant')
            p2=P[:-2,1:-1]; p3=P[:-2,2:]; p4=P[1:-1,2:]; p5=P[2:,2:]; p6=P[2:,1:-1]; p7=P[2:,:-2]; p8=P[1:-1,:-2]; p9=P[:-2,:-2]
            B=p2+p3+p4+p5+p6+p7+p8+p9
            seq=[p2,p3,p4,p5,p6,p7,p8,p9,p2]
            A=np.zeros_like(I,dtype=np.uint8)
            for k in range(8): A+=((seq[k]==0)&(seq[k+1]==1)).astype(np.uint8)
            if step==0:
                cond=(I==1)&(B>=2)&(B<=6)&(A==1)&((p2*p4*p6)==0)&((p4*p6*p8)==0)
            else:
                cond=(I==1)&(B>=2)&(B<=6)&(A==1)&((p2*p4*p8)==0)&((p2*p6*p8)==0)
            if cond.any(): I[cond]=0; changed=True
    return I.astype(bool)

def skeleton_graph(sk):
    ys,xs=np.nonzero(sk); pts=set(zip(ys.tolist(),xs.tolist()))
    def nbrs(p):
        y,x=p; out=[]
        for dy in (-1,0,1):
            for dx in (-1,0,1):
                if dy==0 and dx==0: continue
                q=(y+dy,x+dx)
                if q in pts:
                    # avoid diagonal shortcuts? count all 8
                    out.append(q)
        return out
    deg={p:len(nbrs(p)) for p in pts}
    return pts,deg,nbrs

def extract_polylines(sk):
    pts,deg,nbrs=skeleton_graph(sk)
    # edges between pixels; trace paths between nodes deg!=2
    visited_edges=set(); paths=[]
    nodes=[p for p in pts if deg[p]!=2]
    def ekey(a,b): return (a,b) if a<b else (b,a)
    for start in nodes:
        for nb in nbrs(start):
            if ekey(start,nb) in visited_edges: continue
            path=[start,nb]; visited_edges.add(ekey(start,nb)); prev,cur=start,nb
            while cur not in nodes and deg.get(cur,0)==2:
                nexts=[q for q in nbrs(cur) if q!=prev]
                # pick unvisited or any
                nxt=None
                for q in nexts:
                    if ekey(cur,q) not in visited_edges: nxt=q; break
                if nxt is None: break
                visited_edges.add(ekey(cur,nxt)); path.append(nxt); prev,cur=cur,nxt
            paths.append(path)
    # remaining loops (all deg2)
    for p in pts:
        for nb in nbrs(p):
            if ekey(p,nb) in visited_edges: continue
            path=[p,nb]; visited_edges.add(ekey(p,nb)); prev,cur=p,nb
            while cur!=p:
                nexts=[q for q in nbrs(cur) if q!=prev]
                nxt=None
                for q in nexts:
                    if ekey(cur,q) not in visited_edges: nxt=q; break
                if nxt is None: break
                visited_edges.add(ekey(cur,nxt)); path.append(nxt); prev,cur=cur,nxt
            paths.append(path)
    return paths,nodes

def sample_paths(paths,origin,step,spacing):
    x0,y0,st=origin
    res=[]
    for path in paths:
        arr=np.array(path,float); xy=np.c_[x0+(arr[:,1]+.5)*st,y0+(arr[:,0]+.5)*st]
        seg=np.linalg.norm(np.diff(xy,axis=0),axis=1); s=np.cumsum(np.r_[0,seg]); L=s[-1]
        if L<2: continue
        n=max(1,int(round(L/spacing)))
        for k in range(n):
            t=(k+0.5)*L/n
            i=np.searchsorted(s,t)-1; i=max(0,min(len(xy)-2,i)); f=(t-s[i])/max(seg[i],1e-9)
            res.append(xy[i]+(xy[i+1]-xy[i])*f)
    return np.array(res)

if __name__=='__main__':
    for name,(polys,sym) in load_signs().items():
        mask,origin=rasterize(polys,0.6,pad=3)
        sk=thin_zhang_suen(mask)
        paths,nodes=extract_polylines(sk)
        x0,y0,st=origin
        sklen=0
        for p in paths:
            arr=np.array(p,float); xy=np.c_[x0+(arr[:,1]+.5)*st,y0+(arr[:,0]+.5)*st]; sklen+=np.linalg.norm(np.diff(xy,axis=0),axis=1).sum()
        print('===',name,'skel paths',len(paths),'nodes',len(nodes),'len %.1f'%sklen,'pts initial')
        pts=sample_paths(paths,origin,st,9.0)
        print(' sampled raw',len(pts))
        # dedupe closer than 5mm
        keep=[]
        for p in pts:
            if all(np.linalg.norm(p-q)>5.0 for q in keep): keep.append(p)
        print(' unique',len(keep))
        # plot skeleton + points
        fig,ax=plt.subplots(figsize=(9,9))
        for p in polys:
            ext=np.array(p.exterior.coords); ax.add_patch(PathPatch(Path(ext),fc='#cdeee6',ec='#0c5c4a'))
            for h in p.interiors: ax.add_patch(PathPatch(Path(np.array(h.coords)),fc='white',ec='#0c5c4a'))
        yy,xx=np.nonzero(sk); ax.plot(x0+(xx+.5)*st,y0+(yy+.5)*st,'.',ms=1,color='#444')
        if len(keep):
            keep=np.array(keep); ax.plot(keep[:,0],keep[:,1],'ro',ms=2)
        ax.set_aspect('equal'); ax.set_title(f'{sym} pts {len(keep)}'); fig.savefig(os.path.join(r'C:\Users\HOME_PC\AppData\Local\Temp\kilo',f'debug_{name}.png'),dpi=110); plt.close(fig)
        print(' bounds pts',np.round(keep.min(0),1),np.round(keep.max(0),1))
