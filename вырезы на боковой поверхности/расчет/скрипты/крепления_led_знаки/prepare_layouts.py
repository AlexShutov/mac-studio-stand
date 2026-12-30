# -*- coding: utf-8 -*-
import os,sys,json,math,copy,numpy as np
from shapely.geometry import Point,LineString,Polygon
from shapely.ops import unary_union
sys.path.insert(0,r"C:\Users\HOME_PC\Documents\llm\signled")
import layouts as LY

PARTS=r"C:\Users\HOME_PC\Documents\мои чертежи\мак студио подставка-фильтр\вырезы на боковой поверхности"
SUBDIR={'бесконечность':'крепление led бесконечность','замкнутый двойной интеграл':'крепление led замкнутый двойной интеграл','лапласиан':'крепление led лапласиан','частная производная':'крепление led частная производная'}
SYMFILE={'бесконечность':'бесконечность','замкнутый двойной интеграл':'замкнутый_двойной_интеграл','лапласиан':'лапласиан','частная производная':'частная_производная'}

def build():
    L=LY.make_layouts()
    for c in L['бесконечность']['chans']:
        if c['id']=='br':
            c['pts']=LY.bez((-14.8,-6.2),(-10,-5.0),(2.5,-8.0),(5.2,-15.2),n=60); c['desc']='дуга над перекрестием (обход стаканов 24/9)'
    for c in L['замкнутый двойной интеграл']['chans']:
        if c['id']=='br':
            c['pts']=np.array([(4.7,21.2),(10,25.5),(15,31.5),(24,35.0),(33,34.5),(41,31.0),(37.2,27.8)],float); c['desc']='дуга над верхом знака (обход стаканов 20/41/1)'
    for name,lay in L.items():
        pts=lay['points']; chain=lay['chain']; n=len(pts)
        fx0=float(pts[:,0].min()-LY.FLANGE_R); fx1=float(pts[:,0].max()+LY.FLANGE_R); fz0=float(pts[:,1].min()-LY.FLANGE_R); fz1=float(pts[:,1].max()+LY.FLANGE_R)
        for c in lay['chans']:
            if c['pts'] is None:
                cup=c['cup_from']; P0=pts[cup]; best=None
                for deg in np.arange(0,360,2.5):
                    a=math.radians(deg); end=P0+LY.STUB_LEN*np.array([math.cos(a),math.sin(a)])
                    seg=LineString([P0,end]); bb=seg.bounds
                    dcup=min(seg.distance(Point(pts[k])) for k in range(n) if k!=cup)
                    ext=max(0.0,fx0-(bb[0]-LY.STRIP_HALF), (bb[2]+LY.STRIP_HALF)-fx1, fz0-(bb[1]-LY.STRIP_HALF), (bb[3]+LY.STRIP_HALF)-fz1)
                    score=dcup-2.5*ext
                    if best is None or score>best[0]: best=(score,deg,end,dcup,ext)
                c['pts']=np.array([P0,best[2]]); c['dir_deg']=float(best[1]); c['stub_clear']=float(best[3]); c['stub_ext']=float(best[4])
        chan_lines=[LineString(c['pts']) for c in lay['chans']]
        pin_positions=list(range(0,len(chain),3)); ears={}
        for pos in pin_positions:
            cup=chain[pos]; P0=pts[cup]; best=None
            for deg in np.arange(0,360,2.5):
                a=math.radians(deg); c=P0+LY.EAR_R*np.array([math.cos(a),math.sin(a)])
                dcup=min(np.linalg.norm(c-pts[k]) for k in range(n) if k!=cup) - (LY.CUP_R_IN+LY.HOLE_R)
                dch=min(l.distance(Point(c)) for l in chan_lines) - (LY.CH_IN_HALF+LY.HOLE_R)
                dother=min([np.linalg.norm(c-o['center']) for o in ears.values()], default=999.0) - (2*LY.HOLE_R+1.0)
                ext=max(0.0,fx0-(c[0]-LY.EAR_PAD_R), (c[0]+LY.EAR_PAD_R)-fx1, fz0-(c[1]-LY.EAR_PAD_R), (c[1]+LY.EAR_PAD_R)-fz1)
                score=min(dcup,dch,dother)-3.0*ext
                if best is None or score>best[0]: best=(score,deg,c,dcup,dch,dother,ext)
            ears[pos]=dict(pos=pos,seq=pos+1,cup=int(cup),deg=float(best[1]),center=[float(best[2][0]),float(best[2][1])],
                           clearance=dict(cup=float(best[3]),chan=float(best[4]),ear=float(best[5])),ext=float(best[6]))
        lay['pins']=list(ears.values())
        parts=[Point(pts[k]).buffer(LY.FLANGE_R,resolution=24) for k in range(n)]
        for c in lay['chans']: parts.append(LineString(c['pts']).buffer(LY.STRIP_HALF,cap_style='round',join_style='round',resolution=8))
        for e in lay['pins']: parts.append(Point(e['center']).buffer(LY.EAR_PAD_R,resolution=16))
        holder=unary_union(parts).buffer(0)
        panel=holder.buffer(LY.PANEL_MARGIN,join_style='round',resolution=12).buffer(0)
        lay['holder_shape']=holder; lay['panel_shape']=panel
        def desc(geom):
            geoms=[geom] if geom.geom_type=='Polygon' else list(geom.geoms)
            return dict(area=round(float(geom.area),1),bounds=[round(float(v),2) for v in geom.bounds],ext=round(float(geom.bounds[2]-geom.bounds[0]),2),ey=round(float(geom.bounds[3]-geom.bounds[1]),2),
                        holes=int(sum(len(g.interiors) for g in geoms)),polys=len(geoms),valid=bool(geom.is_valid))
        lay['holder_stats']=desc(holder); lay['panel_stats']=desc(panel)
        print('===',name,lay['symbol'],'cups',n,'pins',len(ears))
        print(' chain links max %.2f'%max(np.linalg.norm(pts[chain[i]]-pts[chain[i+1]]) for i in range(n-1)))
        print(' channels:',[(c['id'],round(LineString(c['pts']).length,1),c.get('dir_deg'),c.get('stub_ext')) for c in lay['chans']])
        print(' pin min clear: cup %.2f chan %.2f ear %.2f extmax %.2f'%(min(e['clearance']['cup'] for e in ears.values()),min(e['clearance']['chan'] for e in ears.values()),min(e['clearance']['ear'] for e in ears.values()),max(e['ext'] for e in ears.values())))
        print(' holder',lay['holder_stats'])
        print(' panel ',lay['panel_stats'],'wall',lay['wall_bounds'])
    return L

if __name__=='__main__':
    L=build()
