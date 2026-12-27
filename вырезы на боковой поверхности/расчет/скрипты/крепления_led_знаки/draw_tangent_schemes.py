# -*- coding: utf-8 -*-
import os,sys,json,math,numpy as np,textwrap
from shapely.geometry import Point,LineString,Polygon
from shapely.ops import unary_union
import matplotlib; matplotlib.use('Agg'); import matplotlib.pyplot as plt
from matplotlib.path import Path
from matplotlib.patches import PathPatch,Circle,Rectangle,Polygon as MplPoly
sys.path.insert(0,r"C:\Users\HOME_PC\Documents\llm\signled")
import final_layouts_tangent as FL, layouts as LY

PARTS=r"C:\Users\HOME_PC\Documents\мои чертежи\мак студио подставка-фильтр\вырезы на боковой поверхности"
TEAL='#1f9e83'; TEAL_D='#0c5c4a'; TEAL_L='#9fe3d1'; GREY='#8b95a3'; ORANGE='#d9662b'; NAVY='#163a5f'; MAG='#b02a74'; BLUE='#1f5f99'; GLYPH='#3c7a58'
SYM={'бесконечность':'∞','замкнутый двойной интеграл':'∯','лапласиан':'∇²','частная производная':'∂'}
SYMFILE={'бесконечность':'бесконечность','замкнутый двойной интеграл':'замкнутый_двойной_интеграл','лапласиан':'лапласиан','частная производная':'частная_производная'}
SUBDIR={'бесконечность':'крепление led бесконечность','замкнутый двойной интеграл':'крепление led замкнутый двойной интеграл','лапласиан':'крепление led лапласиан','частная производная':'крепление led частная производная'}
THEORY={
 'бесконечность':'Граф ∞: два кольца (левое поз. 1–11, правое поз. 13–23) и центральный стакан поз. 12 в перекрестии. Кольца разорваны у перекрестия; провод входит каналом в поз. 1, переходит каналами поз. 11→12 и 12→13 через перекрестие и выходит каналом из поз. 23.',
 'замкнутый двойной интеграл':'Граф ∯: сеть из двух S-образных штрихов и овального кольца с 3 отверстиями. В местах пересечения стоят общие узловые стаканы (4 шт.). Шаг Ø13 требует каналов на некоторых переходах между штрихами и кольцом: поз. 13→14, 14→15, 15→16, 16→17, 21→22, 22→23, 23→24, 24→25 (длины ниже); остальные переходы — касание стаканов.',
 'лапласиан':'Граф ∇²: две несвязные компоненты. ∇ — кольцо поз. 1–14 (разорвано в правом верхнем углу); канал поз. 14→15 к цифре 2; цифра 2 — цепь поз. 15–22.',
 'частная производная':'Граф ∂: петля с хвостом (lollipop). Хвост от завитка поз. 1 до узла поз. 9; затем петля поз. 9–22 (переход поз. 22→9 не замыкается). Цепь проходит все стаканы один раз; внутренних каналов нет — только внешние вход и выход.'
}
LABEL_POS={
 'бесконечность':{'in':(-33.0,-41.0,'center','center'),'br1':(-24.0,-16.0,'center','center'),'br2':(29.0,-23.0,'center','center'),'out':(38.0,-35.0,'center','center')},
 'лапласиан':{'in':(22.0,-14.0,'left','center'),'br1':(19.0,12.0,'center','bottom'),'out':(64.0,-30.0,'left','center')},
 'частная производная':{'in':(-33.0,11.0,'center','center'),'out':(3.0,-38.0,'center','center')},
 'замкнутый двойной интеграл':{'in':(23.0,33.0,'center','bottom'),'out':(-39.0,-78.0,'center','center')}
}
def compound_path(geom):
    geoms=[geom] if geom.geom_type=='Polygon' else list(geom.geoms); paths=[]
    for g in geoms:
        ext=np.asarray(g.exterior.coords)
        if not g.exterior.is_ccw: ext=ext[::-1]
        paths.append(Path(ext,[Path.MOVETO]+[Path.LINETO]*(len(ext)-2)+[Path.CLOSEPOLY]))
        for h in g.interiors:
            hh=np.asarray(h.coords)
            if h.is_ccw: hh=hh[::-1]
            paths.append(Path(hh,[Path.MOVETO]+[Path.LINETO]*(len(hh)-2)+[Path.CLOSEPOLY]))
    return Path.make_compound_path(*paths) if paths else None
def draw_poly(ax,geom,**kw):
    geoms=[geom] if geom.geom_type=='Polygon' else list(geom.geoms)
    for g in geoms:
        ax.add_patch(MplPoly(np.asarray(g.exterior.coords),closed=True,**kw))
        for h in g.interiors: ax.add_patch(MplPoly(np.asarray(h.coords),closed=True,**kw))
def draw_boundary(ax,geom,**kw):
    geoms=[geom] if geom.geom_type=='Polygon' else list(geom.geoms)
    for g in geoms:
        c=np.asarray(g.exterior.coords); ax.plot(c[:,0],c[:,1],**kw)
        for h in g.interiors:
            hh=np.asarray(h.coords); ax.plot(hh[:,0],hh[:,1],**kw)
def load_window_polys(name):
    root=r"C:\Users\HOME_PC\Documents\мои чертежи\мак студио подставка-фильтр\вырезы на боковой поверхности\рассчет\контуры"
    if name=='бесконечность':
        j=json.load(open(os.path.join(root,'бесконечность_контуры.json'),encoding='utf-8')); return [Polygon(j['outer'],j['holes'])]
    if name=='замкнутый двойной интеграл':
        j=json.load(open(os.path.join(root,'замкнутый_двойной_интеграл_контуры.json'),encoding='utf-8')); return [Polygon(j['outers'][0],j['holes'])]
    if name=='лапласиан':
        j=json.load(open(os.path.join(root,'лапласиан_контуры.json'),encoding='utf-8')); out=[]
        for o in j['outers']:
            P=Polygon(o); hs=[h for h in j['holes'] if P.contains(Polygon(h).representative_point())]; out.append(Polygon(o,hs))
        return out
    if name=='частная производная':
        j=json.load(open(os.path.join(root,'частная_производная_контуры.json'),encoding='utf-8')); return [Polygon(j['outers'][0],j['holes'])]
    raise KeyError(name)

def build_legend(name,lay,width=148):
    chain=lay['chain']; pts=lay['points']; n=len(pts); pins=lay['pins']; panel=lay['panel_stats']; seq={cup:i+1 for i,cup in enumerate(chain)}
    brid=[c for c in lay['chans'] if c['kind']=='bridge']; inl=[c for c in lay['chans'] if c['kind']=='inlet'][0]; outl=[c for c in lay['chans'] if c['kind']=='outlet'][0]
    chparts=['вход: канал 14 мм к стакану поз. %d'%seq[inl['cup_from']]]
    for i,c in enumerate(brid,1): chparts.append('К%d поз. %d→%d: %s%.1f мм'%(i,seq[c['cup_from']],seq[c['cup_to']],('' if i>1 else ('переход, ' if name!='частная производная' else '')),LineString(c['pts']).length))
    chparts.append('выход: канал 14 мм от стакана поз. %d'%seq[outl['cup_from']])
    pin_pos=', '.join(str(e['seq']) for e in pins)
    wb=lay['wall_bounds']; pb=panel['bounds']; ex=[]; 
    for nm,v in [('влево',wb[0]-pb[0]),('вправо',pb[2]-wb[1]),('вниз',wb[2]-pb[1]),('вверх',pb[3]-wb[3])]:
        if v>0.3: ex.append('%s %.1f'%(nm,v))
    ext_s=(' Выход контура панели за плоскую зону стенки: '+', '.join(ex)+' мм (панель 0,50 мм ложится на внутреннюю поверхность у скругления/стыка — проверить при сборке).') if ex else ' Контур панели целиком в плоской зоне стенки.'
    paras=[]
    paras.append('ЦЕПОЧКА СОЕДИНЕНИЯ (последовательно; нумерация стаканов = порядок в цепи; стрелки — направление провода; плата LED ориентируется по оси трассы: вход 5V/DIN/GND, выход 5V/DOUT/GND): всего %d стаканов Ø10,0/Ø13,0×4,15 (TPU 95A); цепь поз. 1→2→…→%d. Каналы: %s.'%(n,n,'; '.join(chparts)))
    paras.append('РАСКЛАДКА И СОЕДИНЕНИЕ СТАКАНОВ: стаканы Ø13 НЕ пересекаются и стоят вплотную/касаются (расстояние центров соседних по штриху ≥13,0 мм, шаг по скелету выреза; в местах изгиба/узлов — минимальные зазоры). Полости Ø10 соседних стаканов соединены открытым сверху пазом 3,0 мм (одни вырезы переходят в другие); полотно 0,6 мм, фланец r8. Канал — открытая сверху П-образная ванна 5,0/3,0, стенки 1,0×1,3, без крыши — только переход между частями знака/внешний ввод-вывод.')
    paras.append('ТОПОЛОГИЯ (граф): '+THEORY[name])
    paras.append('КРЕПЛЕНИЕ (шпонки из филамента): отверстия Ø1,8 в ушках полотна держателя (ушко r2,4, центр на r8,9 от стакана) и такие же Ø2,0 в панели — на каждом 3-м стакане цепи: поз. %s (всего %d). Шпонки Ø1,75 мм из обрезков филамента длиной 1,10 мм = полотно 0,6 + панель 0,50 мм (зазор 0,05–0,1; с тыльной стороны заподлицо); держатель клеится к тыльной стороне панели (B7000/цианоакрилат).'%(pin_pos,len(pins)))
    paras.append('ПАНЕЛЬ (тонкая, только центровка): PETG прозрачный 0,50 мм, печать горизонтально плоско; контур не прямоугольный = контур крепления + 5,0 мм материала ВЕЗДЕ; габарит %.1f×%.1f мм, площадь %.0f мм², отверстий-окон в контуре %d; в панели %d отв. Ø2,0 по ушкам (поз. %s). Вставки окон 5 мм без изменений.%s'%(panel['ext'],panel['ey'],panel['area'],panel['holes'],len(pins),pin_pos,ext_s))
    paras.append('ПЕЧАТЬ: держатель — TPU 95A плоско на постели, полотно вниз (Z=0 — плоскость склейки к панели), стаканы и открытые каналы вверх, поддержки не нужны. Светодиоды вставляются в стаканы с тыльной стороны, припаиваются провода 3×AWG30, фиксируются клеем B7000; панель с вставками клеится на стенку изнутри, держатель — позади панели по полотну/фланцам на шпонках.')
    lines=[]
    for p in paras: lines.extend(textwrap.wrap(p,width=width,break_long_words=False,break_on_hyphens=False))
    return '\n'.join(lines),len(lines)

def draw_sign(name,lay,out_png):
    sym=SYM[name]; pts=lay['points']; chain=lay['chain']; n=len(pts); polys=load_window_polys(name); holder=lay['holder_shape']; panel=lay['panel_shape']; wb=lay['wall_bounds']; pb=panel.bounds; hb=holder.bounds
    txt,txt_lines=build_legend(name,lay)
    xmin=min(wb[0],pb[0],hb[0])-13; xmax=max(wb[1],pb[2],hb[1])+13; zmin=min(wb[2],pb[1],hb[1])-13; zmax=max(wb[3],pb[3],hb[3])+11
    W=xmax-xmin; H=zmax-zmin; aspect=H/W; plot_w=12.2; plot_h=plot_w*aspect+0.9; fig_w=14.8; leg_h=max(3.2,txt_lines*0.168+0.4); fig_h=plot_h+leg_h+0.7
    fig=plt.figure(figsize=(fig_w,fig_h),dpi=130)
    gs=fig.add_gridspec(2,1,height_ratios=[plot_h,leg_h],hspace=0.06,left=0.06,right=0.97,top=1-0.65/fig_h,bottom=0.22/fig_h)
    ax=fig.add_subplot(gs[0]); ax.set_aspect('equal'); ax.set_xlim(xmin,xmax); ax.set_ylim(zmin,zmax); ax.grid(True,alpha=0.22,lw=0.6); ax.set_axisbelow(True)
    ax.set_xlabel('U — поперечная координата знака, мм'); ax.set_ylabel('z — высота сборки, мм')
    ax.set_title('Держатель светодиодов знака %s — плоская развёртка (стаканы Ø13 касаются, не пересекаются; печать TPU 95A плоско)'%sym,fontsize=12.4,fontweight='bold',pad=10,color='#123')
    ax.add_patch(Rectangle((wb[0],wb[2]),wb[1]-wb[0],wb[3]-wb[2],fill=False,ec='#b9c0c8',ls=(0,(2,4)),lw=1.2,zorder=1))
    ax.text(0.985,0.015,'плоская зона стенки: %.0f×%.0f мм'%(wb[1]-wb[0],wb[3]-wb[2]),transform=ax.transAxes,fontsize=8,color='#9aa2aa',va='bottom',ha='right',zorder=1)
    for p in polys: ax.add_patch(PathPatch(compound_path(p),fc='#eef6f1',ec=GLYPH,lw=1.3,alpha=0.92,zorder=2))
    cp=compound_path(panel)
    if cp is not None: ax.add_patch(PathPatch(cp,fc='#dbeafe',ec='none',alpha=0.45,zorder=2.6))
    draw_boundary(ax,panel,color=BLUE,lw=2.0,ls=(0,(6,3)),zorder=3.2)
    cp=compound_path(holder)
    if cp is not None: ax.add_patch(PathPatch(cp,fc=TEAL_L,ec='none',alpha=0.60,zorder=3.0))
    draw_boundary(ax,holder,color=TEAL,lw=1.1,ls='-',zorder=3.1)
    brid={frozenset((c['cup_from'],c['cup_to'])) for c in lay['chans'] if c['kind']=='bridge'}
    for i in range(len(chain)-1):
        a=chain[i]; b=chain[i+1]
        if frozenset((a,b)) in brid: continue
        pa=pts[a]; pb_=pts[b]; dist=float(np.linalg.norm(pb_-pa))
        if dist<=15.5:
            strip=LineString([pa,pb_]).buffer(1.5,cap_style='round',join_style='round',resolution=8); draw_poly(ax,strip,fc='white',ec='none',alpha=0.92,zorder=4.0)
    for c in lay['chans']:
        cpts=np.asarray(c['pts'],float); wall=LineString(cpts).buffer(LY.CH_OUT_HALF,cap_style='round',join_style='round',resolution=8); draw_poly(ax,wall,fc='#7ad5bd',ec=TEAL_D,lw=0.8,alpha=0.80,zorder=4.1)
    for c in lay['chans']:
        cpts=np.asarray(c['pts'],float); ax.plot(cpts[:,0],cpts[:,1],color='white',lw=1.55,ls=(0,(4,2.4)),zorder=4.4,solid_capstyle='round'); ax.plot(cpts[:,0],cpts[:,1],color=TEAL_D,lw=0.35,alpha=0.6,zorder=4.45)
    for k in range(n):
        x,y=pts[k]; ax.add_patch(Circle((x,y),LY.CUP_R_IN,fc='white',ec=TEAL_D,lw=1.25,zorder=5.0)); ax.add_patch(Circle((x,y),LY.CUP_R_OUT,fc='none',ec=TEAL_D,lw=2.0,zorder=6.0))
    for e in lay['pins']:
        x,y=e['center']; ax.add_patch(Circle((x,y),LY.EAR_PAD_R,fc='#ffe8d6',ec=ORANGE,lw=1.0,ls=':',alpha=0.95,zorder=6.2)); ax.add_patch(Circle((x,y),LY.HOLE_R,fc=ORANGE,ec='#7a3410',lw=1.0,zorder=6.4))
        ax.plot([x-1.3,x+1.3],[y,y],color='white',lw=0.7,zorder=6.5); ax.plot([x,x],[y-1.3,y+1.3],color='white',lw=0.7,zorder=6.5)
    for i in range(len(chain)-1):
        a=chain[i]; b=chain[i+1]
        if frozenset((a,b)) in brid: continue
        pa=pts[a]; pb_=pts[b]; v=pb_-pa; d=np.linalg.norm(v)
        if d<1e-6: continue
        u=v/d; s=pa+u*min(5.0,0.4*d); e2=pa+u*min(8.5,0.7*d)
        if np.linalg.norm(e2-s)>1.5: ax.annotate('',xy=e2,xytext=s,arrowprops=dict(arrowstyle='-|>',color=NAVY,lw=1.0,mutation_scale=7),zorder=7.5)
    lp=LABEL_POS.get(name,{})
    nb=len(brid)
    for i,c in enumerate(lay['chans'],1):
        cpts=np.asarray(c['pts'],float)
        if c['kind']=='inlet':
            p0=cpts[-1]; p1=cpts[0]; mid=0.5*(p0+p1); v=p1-p0; u=v/np.linalg.norm(v); ax.annotate('',xy=mid+u*5.0,xytext=mid-u*2.0,arrowprops=dict(arrowstyle='-|>',color=ORANGE,lw=2.0,mutation_scale=13),zorder=9)
        elif c['kind']=='outlet':
            p0=cpts[0]; p1=cpts[-1]; mid=0.5*(p0+p1); v=p1-p0; u=v/np.linalg.norm(v); ax.annotate('',xy=mid+u*5.0,xytext=mid-u*2.0,arrowprops=dict(arrowstyle='-|>',color=ORANGE,lw=2.0,mutation_scale=13),zorder=9)
        else:
            i0=int(len(cpts)*0.5); i1=max(0,i0-2); ax.annotate('',xy=cpts[i0],xytext=cpts[i1],arrowprops=dict(arrowstyle='-|>',color=NAVY,lw=2.2,mutation_scale=14),zorder=9)
        if c['id'] in lp: x,z,ha,va=lp[c['id']]
        else:
            midp=0.5*(cpts[0]+cpts[-1]); x,z=float(midp[0]),float(midp[1])+4.5; ha,va='center','bottom'
        if c['kind']=='inlet': t='ВХОД 3×AWG30\n(от предыдущего знака/контроллера)'; col=ORANGE; fs=8.2
        elif c['kind']=='outlet': t='ВЫХОД 3×AWG30\n(к следующему знаку/цепи)'; col=ORANGE; fs=8.2
        else:
            ff=chain.index(c['cup_from'])+1; tt=chain.index(c['cup_to'])+1; Lc=LineString(cpts).length
            if nb==1: t='КАНАЛ поз. %d→%d · %.1f мм\nпереход между частями знака'%(ff,tt,Lc); fs=8.0
            else: t='К%d: поз. %d→%d\n%.1f мм'%(i,ff,tt,Lc); fs=6.8
            col=TEAL_D
        ax.text(x,z,t,color=col,fontsize=fs,fontweight='bold',ha=ha,va=va,zorder=9,bbox=dict(boxstyle='round,pad=0.18',fc='white',ec=col,lw=0.6,alpha=0.92))
    for pos,cup in enumerate(chain,1):
        x,y=pts[cup]; r=2.2 if n<30 else 2.0; ax.add_patch(Circle((x,y),r,fc=MAG,ec='white',lw=0.7,zorder=8.5)); ax.text(x,y,str(pos),ha='center',va='center',fontsize=(7.2 if n<30 else 6.6),color='white',fontweight='bold',zorder=8.6)
    for e in lay['pins']:
        x,y=e['center']; dx=x-pts[e['cup']][0]; dy=y-pts[e['cup']][1]; d=np.hypot(dx,dy); ux,uy=dx/d,dy/d
        ax.text(x+ux*3.0,y+uy*3.0,'Ø1,8',color='#8a3f14',fontsize=5.5,ha='center',va='center',zorder=7,bbox=dict(boxstyle='round,pad=0.10',fc='white',ec=ORANGE,lw=0.45,alpha=0.9))
    ax.text(0.012,0.985,'панель PETG 0,50 мм = крепление + 5,0 мм везде: %.1f×%.1f мм, не прямоугольная'%(lay['panel_stats']['ext'],lay['panel_stats']['ey']),transform=ax.transAxes,fontsize=8.4,color=BLUE,ha='left',va='top',zorder=9,bbox=dict(boxstyle='round,pad=0.25',fc='white',ec=BLUE,lw=0.8,alpha=0.93))
    axn=fig.add_subplot(gs[1]); axn.axis('off'); axn.text(0.0,1.01,txt,transform=axn.transAxes,ha='left',va='top',fontsize=8.0,color='#123',linespacing=1.34)
    fig.savefig(out_png,facecolor='white'); plt.close(fig)

def save_json(name,lay,out_json):
    chain=lay['chain']; pts=lay['points']
    def polys_geom(geom):
        gs=[geom] if geom.geom_type=='Polygon' else list(geom.geoms)
        return [dict(ext=[[round(float(x),3),round(float(y),3)] for x,y in g.exterior.coords],holes=[[[round(float(x),3),round(float(y),3)] for x,y in h.coords] for h in g.interiors]) for g in gs]
    d=dict(знак=SYM[name],файл=name,
        стаканы=[dict(поз=i+1,cup_index=int(c),u=round(float(pts[c][0]),3),z=round(float(pts[c][1]),3)) for i,c in enumerate(chain)],
        каналы=[dict(id=c['id'],вид=c['kind'],cup_from=int(c['cup_from']) if c.get('cup_from') is not None else None,cup_to=int(c['cup_to']) if c.get('cup_to') is not None else None,
                    поз_from=(chain.index(c['cup_from'])+1) if c.get('cup_from') is not None else None,поз_to=(chain.index(c['cup_to'])+1) if c.get('cup_to') is not None else None,
                    pts=[[round(float(a),3),round(float(b),3)] for a,b in c['pts']],длина_мм=round(float(LineString(c['pts']).length),2),метка=c.get('label'),описание=c.get('desc'),направление_град=c.get('dir_deg')) for c in lay['chans']],
        ушки_шпонок=[dict(поз=e['seq'],cup_index=e['cup'],угол_град=round(e['deg'],2),центр=[round(v,3) for v in e['center']],зазоры=e['clearance']) for e in lay['pins']],
        геометрия=dict(стакан=dict(внутр_мм=10.0,наруж_мм=13.0,стенка_мм=1.5,глубина_мм=4.15),полотно_мм=0.6,фланец_r=8.0,
                       канал=dict(наруж_ширина=5.0,просвет=3.0,стенки=[1.0,1.3],крыша='нет'),паз_соединения_мм=3.0,
                       панель_толщина_мм=0.5,панель_запас_мм=5.0,ушко_r=2.4,ушко_r_от_стакана=8.9,отв_держатель_мм=1.8,отв_панель_мм=2.0,шпонка_мм=[1.75,1.10]),
        контур_крепления=lay['holder_stats'],контур_панели=lay['panel_stats'],плоская_зона_стенки=list(lay['wall_bounds']),
        панель_полигоны=polys_geom(lay['panel_shape']),крепление_полигоны=polys_geom(lay['holder_shape']),
        описание='Эскиз крепления светодиодов знака; плоская печать TPU; стаканы Ø13 касаются (не пересекаются); каналы только между частями/внешние.')
    json.dump(d,open(out_json,'w',encoding='utf-8'),ensure_ascii=False,indent=1)

if __name__=='__main__':
    L=FL.build_all()
    for name,lay in L.items():
        d=os.path.join(PARTS,name,SUBDIR[name]); os.makedirs(d,exist_ok=True); sf=SYMFILE[name]
        png=os.path.join(d,f'схема_держателя_{sf}_плоская.png'); js=os.path.join(d,f'эскиз_крепления_led_{sf}.json')
        draw_sign(name,lay,png); save_json(name,lay,js); print('saved',os.path.getsize(png),os.path.basename(js).encode('unicode_escape').decode())

