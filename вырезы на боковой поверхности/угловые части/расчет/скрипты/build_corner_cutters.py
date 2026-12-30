import os, sys, json, math, numpy as np, trimesh, mapbox_earcut
from shapely.geometry import Polygon
from PIL import Image

BASE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
PROJ = os.path.dirname(os.path.dirname(os.path.dirname(BASE)))
STL_DIR = os.path.join(PROJ, "вырезы на боковой поверхности", "углы без вырезов")
MASK_DIR = os.path.join(BASE, "маски")
OUT = r"C:\Users\HOME_PC\AppData\Local\Temp\kilo\corners_cut"
os.makedirs(OUT, exist_ok=True)
CORNER_DIAG = {1: 45.0, 2: -45.0, 3: -135.0, 4: 135.0}
MAX_EDGE = 3.0       # мм, дробление длинных рёбер контура для точного радиального проецирования
SIMPLIFY = 0.03      # мм, упрощение контура (сохраняет скругления и форму)
MARGIN_OUT = 5.0
MARGIN_IN = 20.0
SLAB_DIR_BACK = 14.0
SLAB_THICK = 4.0
SEAL = 1.0

def corner_profile(i):
    m = trimesh.load(os.path.join(STL_DIR, f"стенка_угол_{i}.stl"), process=True)
    n = np.asarray(m.face_normals); c = np.asarray(m.triangles_center); v = np.asarray(m.vertices)
    nl = np.linalg.norm(n, axis=1); rc = np.hypot(c[:, 0], c[:, 1])
    er = (n[:, 0] * c[:, 0] + n[:, 1] * c[:, 1]) / (nl * rc)
    outer = (er > 0.8) & (np.abs(n[:, 2]) < 0.32 * nl)
    fi = np.asarray(m.faces)[outer]
    vo = v[np.unique(fi)]
    ang = np.degrees(np.arctan2(vo[:, 1], vo[:, 0])); rr = np.hypot(vo[:, 0], vo[:, 1])
    amin, amax = float(ang.min()), float(ang.max())
    bins = np.arange(amin - 0.075, amax + 0.225, 0.15)
    xs, ys = [], []
    for k in range(len(bins) - 1):
        sel = (ang >= bins[k]) & (ang < bins[k + 1])
        if sel.sum() >= 3:
            xs.append(0.5 * (bins[k] + bins[k + 1])); ys.append(np.median(rr[sel]))
    xs = np.array(xs); ys = np.array(ys)
    th = np.radians(xs); dth = np.gradient(th)
    ds = np.sqrt(ys ** 2 + np.gradient(ys, th) ** 2) * dth
    s = np.r_[0.0, np.cumsum(ds[:-1])]
    sd = float(np.interp(CORNER_DIAG[i], xs, s))
    return dict(ang=xs, r=ys, s=s, sd=sd)

def subdivide(poly, max_edge):
    out=[]
    n=len(poly)
    for i in range(n):
        a=np.array(poly[i],float); b=np.array(poly[(i+1)%n],float)
        L=np.linalg.norm(b-a)
        k=max(1,int(math.ceil(L/max_edge)))
        for j in range(k):
            out.append(tuple(a+(b-a)*(j/k)))
    return out

def to_theta_r(poly, prof, margin):
    pts=np.array(poly,float); u=pts[:,0]; z=pts[:,1]
    ang=np.interp(prof['sd']+u, prof['s'], prof['ang'])
    rr=np.interp(ang, prof['ang'], prof['r'])+margin
    th=np.radians(ang)
    return np.stack([rr*np.cos(th), rr*np.sin(th), z], axis=1), ang

def window_solid(poly, prof):
    # убрать замыкающую точку и подчистить возможные повторы подряд
    pts=[tuple(q) for q in poly]
    if len(pts)>1 and math.hypot(pts[0][0]-pts[-1][0], pts[0][1]-pts[-1][1])<1e-9:
        pts=pts[:-1]
    clean=[]
    for q in pts:
        if not clean or math.hypot(q[0]-clean[-1][0], q[1]-clean[-1][1])>1e-9:
            clean.append(q)
    if len(clean)>1 and math.hypot(clean[0][0]-clean[-1][0], clean[0][1]-clean[-1][1])<1e-9:
        clean=clean[:-1]
    poly=clean
    p=Polygon(poly)
    if not p.exterior.is_ccw: poly=poly[::-1]
    sp=Polygon(poly).simplify(SIMPLIFY, preserve_topology=True)
    if sp.is_valid and sp.geom_type=='Polygon' and sp.exterior:
        poly=list(sp.exterior.coords)
        if len(poly)>1 and math.hypot(poly[0][0]-poly[-1][0], poly[0][1]-poly[-1][1])<1e-9: poly=poly[:-1]
        if not sp.exterior.is_ccw: poly=poly[::-1]
    poly=subdivide(poly, MAX_EDGE)
    P=np.array(poly,float); n=len(poly)
    # earcut needs CCW? just triangulate; ensure boundary points
    tris=mapbox_earcut.triangulate_float64(P.astype(np.float64), np.array([n],dtype=np.uint32)).reshape(-1,3)
    # ensure 2D CCW orientation of triangles
    orient=[]; 
    for a,b,c in tris:
        cr=(P[b,0]-P[a,0])*(P[c,1]-P[a,1])-(P[b,1]-P[a,1])*(P[c,0]-P[a,0])
        orient.append((a,b,c) if cr>0 else (a,c,b))
    tris=np.array(orient)
    O,_=to_theta_r(poly,prof,MARGIN_OUT)
    I,_=to_theta_r(poly,prof,-MARGIN_IN)
    V=np.vstack([O,I])
    F=[]
    for a,b,c in tris:
        F.append([a,b,c])            # outer cap (+radial)
        F.append([n+c,n+b,n+a])      # inner cap (-radial)
    for k in range(n):
        k2=(k+1)%n
        # side quad O_k, O_k2, I_k2, I_k ; orientation fixed later
        F.append([k,k2,n+k2]); F.append([k,n+k2,n+k])
    m=trimesh.Trimesh(vertices=V, faces=np.array(F,dtype=np.int64), process=True)
    trimesh.repair.fix_normals(m)
    if m.volume<0: m.invert()
    return m

def slab_solid(prof, u0, u1, z0, z1, nu=48):
    us=np.linspace(u0,u1,nu+1)
    ang=np.interp(prof['sd']+us, prof['s'], prof['ang']); th=np.radians(ang)
    r=np.interp(ang, prof['ang'], prof['r'])
    Ri=r-SLAB_DIR_BACK; Ro=r-(SLAB_DIR_BACK-SLAB_THICK)
    V=[]; idx={}
    for k in range(len(us)):
        for li,R in enumerate([Ri[k],Ro[k]]):
            for zi,z in enumerate([z0,z1]):
                idx[(k,li,zi)]=len(V); V.append([R*np.cos(th[k]), R*np.sin(th[k]), z])
    F=[]
    for k in range(len(us)-1):
        # outer radial surface (li=1), inner radial surface (li=0)
        for li in [0,1]:
            a=idx[(k,li,0)];b=idx[(k+1,li,0)];c=idx[(k+1,li,1)];d=idx[(k,li,1)]
            F += [[a,b,c],[a,c,d]]
        # bottom z0, top z1
        for zi in [0,1]:
            a=idx[(k,0,zi)];b=idx[(k+1,0,zi)];c=idx[(k+1,1,zi)];d=idx[(k,1,zi)]
            F += [[a,b,c],[a,c,d]]
    # end caps
    for k in [0,len(us)-1]:
        a=idx[(k,0,0)];b=idx[(k,1,0)];c=idx[(k,1,1)];d=idx[(k,0,1)]
        F += [[a,b,c],[a,c,d]]
    m=trimesh.Trimesh(vertices=np.array(V), faces=np.array(F,dtype=np.int64), process=True)
    trimesh.repair.fix_normals(m)
    if m.volume<0: m.invert()
    return m

def main():
    meta=json.load(open(os.path.join(MASK_DIR,'углы_варианты.json'),encoding='utf-8'))
    summary={}
    for ci in range(1,5):
        mi=meta[str(ci)]
        prof=corner_profile(ci)
        polys={int(k):v for k,v in mi['polygons_uz'].items()}
        solids=[]; wininfo=[]
        all_u=[];all_z=[]
        for k in sorted(polys):
            poly=polys[k]
            m=window_solid(poly,prof)
            solids.append(m)
            p=Polygon(poly)
            wininfo.append(dict(id=k, valid=bool(p.is_valid), area_uz=round(p.area,2), watertight=bool(m.is_watertight), vol=round(float(m.volume),1), faces=len(m.faces)))
            all_u += [q[0] for q in poly]; all_z += [q[1] for q in poly]
        u0,u1=min(all_u)+SEAL,max(all_u)-SEAL
        z0,z1=min(all_z)+SEAL,max(all_z)-SEAL
        slab=slab_solid(prof,u0,u1,z0,z1)
        solids.append(slab)
        print(f'corner {ci}: windows {len(polys)}, slab vol {slab.volume:.0f} watertight {slab.is_watertight}; union...')
        comb=trimesh.boolean.union(solids, engine='manifold')
        print('  combined watertight',comb.is_watertight,'vol',round(comb.volume,1),'faces',len(comb.faces),'bodies',comb.body_count if hasattr(comb,'body_count') else '?','bounds',comb.bounds.round(2).tolist())
        out=os.path.join(OUT,f'cutter_corner_{ci}.stl')
        comb.export(out)
        summary[str(ci)]=dict(variant=mi['variant'], windows=wininfo, cutter_vol=round(float(comb.volume),2), cutter_faces=len(comb.faces), watertight=bool(comb.is_watertight), slab=dict(u=[round(float(u0),2),round(float(u1),2)],z=[round(float(z0),2),round(float(z1),2)]))
    json.dump(summary,open(os.path.join(OUT,'cutters_summary.json'),'w',encoding='utf-8'),ensure_ascii=False,indent=1)
    print('saved to',OUT)

if __name__=='__main__':
    main()
