# -*- coding: utf-8 -*-
import os,sys,json,math,numpy as np
from scipy.interpolate import splprep,splev
from scipy.ndimage import gaussian_filter1d
from shapely.geometry import Point,LineString,Polygon
sys.path.insert(0,r"C:\Users\HOME_PC\Documents\llm\signled")

CP=json.load(open(r"C:\Users\HOME_PC\Documents\llm\signled\cleanpaths.json",encoding='utf-8'))

def get_path(sign,pid,rev=False):
    pts=np.array(CP[sign.replace(' ','_')][pid]['pts'],float)
    if rev: pts=pts[::-1]
    return pts

def smooth_curve(pts,closed=False,step=0.5,sigma_mm=0.8):
    pts=np.asarray(pts,float)
    if closed:
        if np.linalg.norm(pts[0]-pts[-1])>1e-6: pts=np.vstack([pts,pts[0]])
    # resample by arc length
    seg=np.linalg.norm(np.diff(pts,axis=0),axis=1); s=np.cumsum(np.r_[0,seg]); L=s[-1]
    n=max(4,int(math.ceil(L/step)))
    ss=np.linspace(0,L,n)
    x=np.interp(ss,s,pts[:,0]); y=np.interp(ss,s,pts[:,1])
    if closed:
        x=x[:-1]; y=y[:-1]  # open array, wrap smooth
        sig=max(1.0,sigma_mm/step)
        x=gaussian_filter1d(x,sig,mode='wrap'); y=gaussian_filter1d(y,sig,mode='wrap')
        x=np.r_[x,x[0]]; y=np.r_[y,y[0]]
    else:
        sig=max(1.0,sigma_mm/step)
        x0,y0=x[0],y[0]; x1,y1=x[-1],y[-1]
        x=gaussian_filter1d(x,sig,mode='nearest'); y=gaussian_filter1d(y,sig,mode='nearest')
        # keep endpoints near original (blend 1mm)
        x[0],y[0]=x0,y0; x[-1],y[-1]=x1,y1
    return np.c_[x,y]

def arc_resample_pts(curve,closed=False):
    pts=np.asarray(curve,float)
    if closed and np.linalg.norm(pts[0]-pts[-1])>1e-6: pts=np.vstack([pts,pts[0]])
    seg=np.linalg.norm(np.diff(pts,axis=0),axis=1); s=np.cumsum(np.r_[0,seg]); return pts,s,s[-1]

def point_at(curve,s,arc,closed=False):
    return np.array([np.interp(arc,s,curve[:,0]),np.interp(arc,s,curve[:,1])])

def tangent_open(curve,pitch=13.0,tol=0.02):
    pts,s,L=arc_resample_pts(curve,closed=False)
    N=int(math.floor(L/pitch))
    p=np.array([point_at(pts,s,0.0)])
    while N>=1:
        arcs=np.linspace(0,L,N+1); p=np.array([point_at(pts,s,a) for a in arcs])
        chords=np.linalg.norm(np.diff(p,axis=0),axis=1)
        if chords.min()>=pitch-tol: break
        N-=1
    return p,float(L)

def tangent_closed(curve,pitch=13.0,tol=0.02,phase_frac=0.0):
    pts,s,L=arc_resample_pts(curve,closed=True)
    N=int(math.floor(L/pitch))
    while N>=3:
        arcs=(np.linspace(0,L,N,endpoint=False)+phase_frac*L/N)%L
        arcs=np.sort(arcs)
        p=np.array([point_at(pts,s,a) for a in arcs])
        q=np.vstack([p,p[0]]); chords=np.linalg.norm(np.diff(q,axis=0),axis=1)
        if chords.min()>=pitch-tol: break
        N-=1
    return p,float(L)

def concat(parts):
    out=[]
    for p in parts:
        p=np.asarray(p,float)
        for q in p:
            if not out or np.linalg.norm(out[-1]-q)>1e-6: out.append(q)
    return np.array(out)

def build_str(name):
    if name=='бесконечность':
        left=smooth_curve(concat([get_path('бесконечность',2)]),closed=False)
        right=smooth_curve(concat([get_path('бесконечность',0)]),closed=False)
        center=smooth_curve(concat([get_path('бесконечность',1)]),closed=False)
        return dict(left=('open',left),right=('open',right))
    if name=='замкнутый двойной интеграл':
        Ls=concat([get_path('замкнутый двойной интеграл',6),get_path('замкнутый двойной интеграл',11,True),get_path('замкнутый двойной интеграл',2,True),get_path('замкнутый двойной интеграл',1),get_path('замкнутый двойной интеграл',5)])
        Rs=concat([get_path('замкнутый двойной интеграл',12),get_path('замкнутый двойной интеграл',10,True),get_path('замкнутый двойной интеграл',7,True),get_path('замкнутый двойной интеграл',8),get_path('замкнутый двойной интеграл',3,True)])
        ring=concat([get_path('замкнутый двойной интеграл',4),get_path('замкнутый двойной интеграл',8,True),get_path('замкнутый двойной интеграл',9),get_path('замкнутый двойной интеграл',10),get_path('замкнутый двойной интеграл',13,True),get_path('замкнутый двойной интеграл',11,True),get_path('замкнутый двойной интеграл',0,True),get_path('замкнутый двойной интеграл',1)])
        return dict(left=('open',smooth_curve(Ls,False)),right=('open',smooth_curve(Rs,False)),ring=('closed',smooth_curve(ring,True)))
    if name=='лапласиан':
        nab=concat([get_path('лапласиан',4),get_path('лапласиан',3,True)])
        dig=concat([get_path('лапласиан',6),get_path('лапласиан',0,True)])
        return dict(nabla=('closed',smooth_curve(nab,True)),digit2=('open',smooth_curve(dig,False)))
    if name=='частная производная':
        tail=smooth_curve(concat([get_path('частная производная',0,True)]),False)
        loop=smooth_curve(concat([get_path('частная производная',1)]),True)
        return dict(tail=('open',tail),loop=('closed',loop))

if __name__=='__main__':
    import matplotlib; matplotlib.use('Agg'); import matplotlib.pyplot as plt
    from matplotlib.patches import Circle
    for name in ['бесконечность','замкнутый двойной интеграл','лапласиан','частная производная']:
        S=build_str(name); print('===',name)
        fig,ax=plt.subplots(figsize=(10,10)); allp=[]
        for key,(typ,c) in S.items():
            if typ=='open':
                p,L=tangent_open(c)
            else:
                p,L=tangent_closed(c)
            print(' ',key,typ,'L %.1f'%L,'pts',len(p),'bounds',np.round(p.min(0),1).tolist(),np.round(p.max(0),1).tolist())
            ax.plot(c[:,0],c[:,1],color='#999',lw=0.8)
            for q in p: ax.add_patch(Circle(q,6.5,fc='none',ec='#1f9e83',lw=0.8)); ax.plot(q[0],q[1],'o',ms=2,color='#b02a74')
            allp.append((key,p))
        # pairwise overlaps across all points
        P=np.vstack([p for _,p in allp]); keys=[]
        for k,p in allp: keys+= [k]*len(p)
        D=np.linalg.norm(P[:,None]-P[None,:],axis=2); np.fill_diagonal(D,1e9)
        close=[(i,j,round(float(D[i,j]),2),keys[i],keys[j]) for i in range(len(P)) for j in range(i+1,len(P)) if D[i,j]<12.99]
        print(' total pts',len(P),'close pairs<12.99:',len(close)); print('  ',close[:25])
        ax.set_aspect('equal'); ax.set_title(f'{name} tangent test'); fig.savefig(os.path.join(r'C:\Users\HOME_PC\AppData\Local\Temp\kilo',f'tan_{name}.png'),dpi=110); plt.close(fig)



