# -*- coding: utf-8 -*-
import os,sys,json,math,numpy as np,textwrap
from shapely.geometry import Point,LineString,Polygon,MultiPolygon
from shapely.ops import unary_union
import matplotlib; matplotlib.use('Agg'); import matplotlib.pyplot as plt
from matplotlib.path import Path
from matplotlib.patches import PathPatch,Circle,Rectangle,Polygon as MplPoly
sys.path.insert(0,r"C:\Users\HOME_PC\Documents\llm\signled")
import layouts as LY, prepare_layouts as PL

PARTS=r"C:\Users\HOME_PC\Documents\мои чертежи\мак студио подставка-фильтр\вырезы на боковой поверхности"
TEAL='#1f9e83'; TEAL_D='#0c5c4a'; TEAL_L='#9fe3d1'; GREY='#8b95a3'; ORANGE='#d9662b'; NAVY='#163a5f'; MAG='#b02a74'; BLUE='#1f5f99'; GLYPH='#3c7a58'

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
        j=json.load(open(os.path.join(root,'лапласиан_контуры.json'),encoding='utf-8')); polys=[]
        for o in j['outers']:
            P=Polygon(o); hs=[h for h in j['holes'] if P.contains(Polygon(h).representative_point())]; polys.append(Polygon(o,hs))
        return polys
    if name=='частная производная':
        j=json.load(open(os.path.join(root,'частная_производная_контуры.json'),encoding='utf-8')); return [Polygon(j['outers'][0],j['holes'])]
    raise KeyError(name)

SYM={'бесконечность':'∞','замкнутый двойной интеграл':'∯','лапласиан':'∇²','частная производная':'∂'}
SYMFILE={'бесконечность':'бесконечность','замкнутый двойной интеграл':'замкнутый_двойной_интеграл','лапласиан':'лапласиан','частная производная':'частная_производная'}
SUBDIR={'бесконечность':'крепление led бесконечность','замкнутый двойной интеграл':'крепление led замкнутый двойной интеграл','лапласиан':'крепление led лапласиан','частная производная':'крепление led частная производная'}
THEORY={
 'бесконечность':'Граф ∞: два замкнутых кольца с общим центральным узлом (стакан поз. 2). Чтобы цепь не возвращалась в узел, она разорвана: левая половина поз. 1–18, канал через перекрестие поз. 18→19, правая половина поз. 19–39.',
 'замкнутый двойной интеграл':'Граф ∯: сеть из двух S-образных штрихов и овального кольца с 3 отверстиями (цикломатическое число 3) и 4 терминальными каплями. Найден гамильтонов путь по всем 54 стаканам: пересечения проходятся соседними стаканами; единственный канал поз. 31→32 над верхней дугой соединяет верхние части интегралов.',
 'лапласиан':'Граф ∇²: две несвязные компоненты. ∇ — замкнутое треугольное кольцо (поз. 1–20), разорвано в правом верхнем углу; канал поз. 20→21 через промежуток к цифре 2; цифра 2 — открытая цепь поз. 21–33.',
 'частная производная':'Граф ∂: петля с хвостом (lollipop): хвост от завитка поз. 1 до узла поз. 13, затем петля поз. 13–37. Цепь проходит все узлы один раз; внутренних каналов нет — только внешние вход и выход.'
}
# custom annotation positions for channel labels: id -> (x, z, ha, va)
LABEL_POS={
 'бесконечность':{'in':(-13.0,11.3,'center','bottom'),'br':(-2.0,3.0,'center','bottom'),'out':(29.0,-24.0,'center','center')},
 'лапласиан':{'in':(-5.0,21.0,'center','bottom'),'br':(26.5,11.5,'center','bottom'),'out':(61.0,-32.0,'center','center')},
 'замкнутый двойной интеграл':{'in':(-2.0,-55.0,'center','center'),'br':(25.0,40.0,'center','bottom'),'out':(-33.0,-86.5,'center','center')},
 'частная производная':{'in':(-2.0,13.0,'center','bottom'),'out':(3.0,-38.0,'center','center')}
}

def build_legend(name,lay,width=148):
    chain=lay['chain']; n=len(lay['points']); pins=lay['pins']; panel=lay['panel_stats']
    seq={cup:i+1 for i,cup in enumerate(chain)}
    brid=[c for c in lay['chans'] if c['kind']=='bridge']; inl=[c for c in lay['chans'] if c['kind']=='inlet'][0]; outl=[c for c in lay['chans'] if c['kind']=='outlet'][0]
    chparts=['вход: канал 14 мм к стакану поз. %d'%seq[inl['cup_from']]]
    for c in brid: chparts.append('переход поз. %d→%d: канал %.1f мм%s'%(seq[c['cup_from']],seq[c['cup_to']],LineString(c['pts']).length,(' — '+c.get('desc','')) if c.get('desc') else ''))
    chparts.append('выход: канал 14 мм от стакана поз. %d'%seq[outl['cup_from']])
    pin_pos=', '.join(str(e['seq']) for e in pins)
    wb=lay['wall_bounds']; pb=panel['bounds']
    extL=max(0,wb[0]-pb[0]); extR=max(0,pb[2]-wb[1]); extB=max(0,wb[2]-pb[1]); extT=max(0,pb[3]-wb[3])
    ext_txt=[]
    if extL>0.3: ext_txt.append('влево %.1f'%extL)
    if extR>0.3: ext_txt.append('вправо %.1f'%extR)
    if extB>0.3: ext_txt.append('вниз %.1f'%extB)
    if extT>0.3: ext_txt.append('вверх %.1f'%extT)
    ext_s=(' Выход контура панели за плоскую зону стенки: '+', '.join(ext_txt)+' мм (панель 0,50 мм ложится на внутреннюю поверхность у скругления/стыка — проверить при сборке).') if ext_txt else ' Контур панели целиком в плоской зоне стенки.'
    paras=[]
    paras.append('ЦЕПОЧКА СОЕДИНЕНИЯ (последовательно; нумерация стаканов = порядок в цепи; стрелки — направление провода; плата LED ориентируется по оси трассы: вход 5V/DIN/GND, выход 5V/DOUT/GND): всего %d стаканов Ø10,0/Ø13,0×4,15 (TPU 95A); цепь поз. 1→2→…→%d. Каналы: %s.'%(n,n,'; '.join(chparts)))
    paras.append('СОЕДИНЕНИЕ СОСЕДНИХ СТАКАНОВ: без отдельных каналов — стаканы Ø13 стоят рядом (центры ≤12,8 мм), полости Ø10 соединены открытым сверху пазом шириной 3,0 мм (одни вырезы переходят в другие); полотно-подложка 0,6 мм, фланец r8 вокруг стакана. Канал (только переход между частями/внешний ввод-вывод) — открытая сверху П-образная ванна: наруж. ширина 5,0, просвет 3,0, стенки 1,0×1,3, крыши нет.')
    paras.append('ТОПОЛОГИЯ (граф): '+THEORY[name])
    paras.append('КРЕПЛЕНИЕ (шпонки из филамента): отверстия Ø1,8 в ушках полотна держателя (ушко r2,4, центр на r8,9 от стакана) и такие же Ø2,0 в панели — на каждом 3-м стакане цепи: поз. %s (всего %d). Шпонки Ø1,75 мм из обрезков филамента длиной 1,10 мм = полотно 0,6 + панель 0,50 мм (зазор 0,05–0,1; вставляются с тыльной стороны заподлицо); держатель клеится к тыльной стороне панели (B7000/цианоакрилат).'%(pin_pos,len(pins)))
    paras.append('ПАНЕЛЬ (тонкая, только центровка): PETG прозрачный 0,50 мм, печать горизонтально плоско; контур не прямоугольный = контур крепления + 5,0 мм материала ВЕЗДЕ; габарит %.1f×%.1f мм, площадь %.0f мм², отверстий-окон в контуре %d; в панели %d отв. Ø2,0 по координатам ушек (поз. %s). Вставки окон 5 мм без изменений.%s'%(panel['ext'],panel['ey'],panel['area'],panel['holes'],len(pins),pin_pos,ext_s))
    paras.append('ПЕЧАТЬ: держатель — TPU 95A плоско на постели, полотно вниз (Z=0 — плоскость склейки к панели), стаканы и открытые каналы вверх, поддержки не нужны; стаканы Ø10/Ø13 глубина 4,15. Светодиоды вставляются в стаканы с тыльной стороны, припаиваются провода 3×AWG30, фиксируются клеем B7000; панель с вставками клеится на стенку изнутри, держатель — позади панели по полотну/фланцам на шпонках.')
    lines=[]
    for p in paras:
        lines.extend(textwrap.wrap(p,width=width,break_long_words=False,break_on_hyphens=False))
    return '\n'.join(lines),len(lines)

def draw_sign(name,lay,out_png):
    sym=SYM[name]; pts=lay['points']; chain=lay['chain']; n=len(pts)
    polys=load_window_polys(name); holder=lay['holder_shape']; panel=lay['panel_shape']; wb=lay['wall_bounds']; pb=panel.bounds; hb=holder.bounds
    txt,txt_lines=build_legend(name,lay)
    xmin=min(wb[0],pb[0],hb[0])-13; xmax=max(wb[1],pb[2],hb[1])+13; zmin=min(wb[2],pb[1],hb[1])-13; zmax=max(wb[3],pb[3],hb[3])+11
    W=xmax-xmin; H=zmax-zmin; aspect=H/W
    plot_w=12.2; plot_h=plot_w*aspect+0.9
    fig_w=14.8; leg_h=max(3.0,txt_lines*0.168+0.35); fig_h=plot_h+leg_h+0.7
    fig=plt.figure(figsize=(fig_w,fig_h),dpi=130)
    gs=fig.add_gridspec(2,1,height_ratios=[plot_h,leg_h],hspace=0.06,left=0.06,right=0.97,top=1-0.65/fig_h,bottom=0.22/fig_h)
    ax=fig.add_subplot(gs[0]); ax.set_aspect('equal'); ax.set_xlim(xmin,xmax); ax.set_ylim(zmin,zmax)
    ax.grid(True,alpha=0.22,lw=0.6); ax.set_axisbelow(True)
    ax.set_xlabel('U — поперечная координата знака, мм'); ax.set_ylabel('z — высота сборки, мм')
    ax.set_title('Держатель светодиодов знака %s — плоская развёртка (печать TPU 95A плоско: полотно к постели, стаканы и открытые каналы вверх)'%sym,fontsize=12.8,fontweight='bold',pad=10,color='#123')
    ax.add_patch(Rectangle((wb[0],wb[2]),wb[1]-wb[0],wb[3]-wb[2],fill=False,ec='#b9c0c8',ls=(0,(2,4)),lw=1.2,zorder=1))
    ax.text(0.985,0.015,'плоская зона стенки: %.0f×%.0f мм'%(wb[1]-wb[0],wb[3]-wb[2]),transform=ax.transAxes,fontsize=8,color='#9aa2aa',va='bottom',ha='right',zorder=1)
    for p in polys: ax.add_patch(PathPatch(compound_path(p),fc='#eef6f1',ec=GLYPH,lw=1.3,alpha=0.92,zorder=2))
    cp=compound_path(panel)
    if cp is not None: ax.add_patch(PathPatch(cp,fc='#dbeafe',ec='none',alpha=0.45,zorder=2.6))
    draw_boundary(ax,panel,color=BLUE,lw=2.0,ls=(0,(6,3)),zorder=3.2)
    cp=compound_path(holder)
    if cp is not None: ax.add_patch(PathPatch(cp,fc=TEAL_L,ec='none',alpha=0.60,zorder=3.0))
    draw_boundary(ax,holder,color=TEAL,lw=1.1,ls='-',zorder=3.1)
    brid={(c['cup_from'],c['cup_to']) for c in lay['chans'] if c['kind']=='bridge'}
    for i in range(len(chain)-1):
        a=chain[i]; b=chain[i+1]
        if (a,b) in brid or (b,a) in brid: continue
        pa=pts[a]; pb_=pts[b]; dist=float(np.linalg.norm(pb_-pa))
        if dist<=13.2:
            strip=LineString([pa,pb_]).buffer(1.5,cap_style='round',join_style='round',resolution=8)
            draw_poly(ax,strip,fc='white',ec='none',alpha=0.92,zorder=4.0)
    for c in lay['chans']:
        cpts=np.asarray(c['pts'],float)
        wall=LineString(cpts).buffer(LY.CH_OUT_HALF,cap_style='round',join_style='round',resolution=8)
        draw_poly(ax,wall,fc='#7ad5bd',ec=TEAL_D,lw=0.8,alpha=0.80,zorder=4.1)
    for c in lay['chans']:
        cpts=np.asarray(c['pts'],float)
        ax.plot(cpts[:,0],cpts[:,1],color='white',lw=1.55,ls=(0,(4,2.4)),zorder=4.4,solid_capstyle='round')
        ax.plot(cpts[:,0],cpts[:,1],color=TEAL_D,lw=0.35,alpha=0.6,zorder=4.45)
    for k in range(n):
        x,y=pts[k]; ax.add_patch(Circle((x,y),LY.CUP_R_IN,fc='white',ec=TEAL_D,lw=1.25,zorder=5.0)); ax.add_patch(Circle((x,y),LY.CUP_R_OUT,fc='none',ec=TEAL_D,lw=2.0,zorder=6.0))
    for e in lay['pins']:
        x,y=e['center']; ax.add_patch(Circle((x,y),LY.EAR_PAD_R,fc='#ffe8d6',ec=ORANGE,lw=1.0,ls=':',alpha=0.95,zorder=6.2)); ax.add_patch(Circle((x,y),LY.HOLE_R,fc=ORANGE,ec='#7a3410',lw=1.0,zorder=6.4))
        ax.plot([x-1.3,x+1.3],[y,y],color='white',lw=0.7,zorder=6.5); ax.plot([x,x],[y-1.3,y+1.3],color='white',lw=0.7,zorder=6.5)
    for i in range(len(chain)-1):
        a=chain[i]; b=chain[i+1]
        if (a,b) in brid or (b,a) in brid: continue
        pa=pts[a]; pb_=pts[b]; v=pb_-pa; d=np.linalg.norm(v)
        if d<1e-6: continue
        u=v/d; s=pa+u*min(2.2,0.3*d); e2=pa+u*min(4.4,0.62*d)
        if np.linalg.norm(e2-s)>1.2: ax.annotate('',xy=e2,xytext=s,arrowprops=dict(arrowstyle='-|>',color=NAVY,lw=1.0,mutation_scale=7),zorder=7.5)
    lp=LABEL_POS[name]
    for c in lay['chans']:
        cpts=np.asarray(c['pts'],float)
        if c['kind']=='inlet':
            p0=cpts[-1]; p1=cpts[0]; mid=0.5*(p0+p1); v=p1-p0; u=v/np.linalg.norm(v)
            ax.annotate('',xy=mid+u*5.0,xytext=mid-u*2.0,arrowprops=dict(arrowstyle='-|>',color=ORANGE,lw=2.0,mutation_scale=13),zorder=9)
        elif c['kind']=='outlet':
            p0=cpts[0]; p1=cpts[-1]; mid=0.5*(p0+p1); v=p1-p0; u=v/np.linalg.norm(v)
            ax.annotate('',xy=mid+u*5.0,xytext=mid-u*2.0,arrowprops=dict(arrowstyle='-|>',color=ORANGE,lw=2.0,mutation_scale=13),zorder=9)
        else:
            i0=int(len(cpts)*0.52); i1=min(len(cpts)-1,int(len(cpts)*0.68)); ax.annotate('',xy=cpts[i1],xytext=cpts[i0],arrowprops=dict(arrowstyle='-|>',color=NAVY,lw=2.2,mutation_scale=14),zorder=9)
        x,z,ha,va=lp[c['id']]
        if c['kind']=='inlet': t='ВХОД 3×AWG30\n(от предыдущего знака/контроллера)'; col=ORANGE; fs=8.3
        elif c['kind']=='outlet': t='ВЫХОД 3×AWG30\n(к следующему знаку/цепи)'; col=ORANGE; fs=8.3
        else:
            sf=chain.index(c['cup_from'])+1; st=chain.index(c['cup_to'])+1; t='КАНАЛ поз. %d→%d · %.1f мм\nпереход между частями знака'%(sf,st,LineString(cpts).length); col=TEAL_D; fs=8.0
        ax.text(x,z,t,color=col,fontsize=fs,fontweight='bold',ha=ha,va=va,zorder=9,bbox=dict(boxstyle='round,pad=0.22',fc='white',ec=col,lw=0.7,alpha=0.93))
    for pos,cup in enumerate(chain,1):
        x,y=pts[cup]; r=2.0 if n<40 else 1.85
        ax.add_patch(Circle((x,y),r,fc=MAG,ec='white',lw=0.7,zorder=8.5)); ax.text(x,y,str(pos),ha='center',va='center',fontsize=(7.2 if n<40 else 6.4),color='white',fontweight='bold',zorder=8.6)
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
        описание='Эскиз крепления светодиодов знака; плоская печать TPU; стаканы плотно соединены; каналы только между частями/внешние.')
    json.dump(d,open(out_json,'w',encoding='utf-8'),ensure_ascii=False,indent=1)

if __name__=='__main__':
    L=PL.build()
    for name,lay in L.items():
        d=os.path.join(PARTS,name,SUBDIR[name]); os.makedirs(d,exist_ok=True); sf=SYMFILE[name]
        png=os.path.join(d,f'схема_держателя_{sf}_плоская.png'); js=os.path.join(d,f'эскиз_крепления_led_{sf}.json')
        draw_sign(name,lay,png); save_json(name,lay,js); print('saved',os.path.getsize(png),os.path.basename(js).encode('unicode_escape').decode())

