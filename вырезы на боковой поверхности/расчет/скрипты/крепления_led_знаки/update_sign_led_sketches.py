# -*- coding: utf-8 -*-
"""Обновление эскизов LED-креплений математических знаков (28.12.2026).

Изменения по заданию пользователя:
  - отверстия под шпонку из филамента ставятся через 2 стакана цепи (поз. 1, 3, 5, ...);
  - контур подложки (тонкая панель PETG 0,50 мм) = контур крепления + 2,5 мм везде
    (было + 5,0 мм); форма повторяет держатель и шире его на 2,5 мм.
Скрипт перечитывает готовые эскизы в папках знаков и перезаписывает JSON, PNG и сводку.
"""
import os, json, math
import numpy as np
from shapely.geometry import Point, LineString, Polygon, box
from shapely.ops import unary_union
import matplotlib
matplotlib.use('Agg')
import matplotlib.pyplot as plt
from matplotlib.path import Path
from matplotlib.patches import PathPatch, Circle, Rectangle, Polygon as MplPoly
from PIL import Image

BASE = r"C:\Users\HOME_PC\Documents\мои чертежи\мак студио подставка-фильтр\вырезы на боковой поверхности"
SIGNS = [
    ("бесконечность", "бесконечность", "∞", "∞ (бесконечность)"),
    ("замкнутый двойной интеграл", "замкнутый_двойной_интеграл", "∯", "∯ (замкнутый двойной интеграл)"),
    ("лапласиан", "лапласиан", "∇²", "∇² (лапласиан)"),
    ("частная производная", "частная_производная", "∂", "∂ (частная производная)"),
]
THEORY = {
    'бесконечность': 'Граф ∞: два кольца (левое поз. 1–11, правое поз. 13–23) и центральный стакан поз. 12 в перекрестии. Кольца разорваны у перекрестия; провод входит каналом в поз. 1, переходит каналами поз. 11→12 и 12→13 через перекрестие и выходит каналом из поз. 23.',
    'замкнутый двойной интеграл': 'Граф ∯: сеть из двух S-образных штрихов и овального кольца с 3 отверстиями. В местах пересечения стоят общие узловые стаканы (4 шт.). Шаг Ø13 требует каналов на некоторых переходах между штрихами и кольцом: поз. 13→14, 14→15, 15→16, 16→17, 21→22, 22→23, 23→24, 24→25 (длины ниже); остальные переходы — касание стаканов.',
    'лапласиан': 'Граф ∇²: две несвязанные компоненты. ∇ — кольцо поз. 1–14 (разорвано в правом верхнем углу); канал поз. 14→15 к цифре 2; цифра 2 — цепь поз. 15–22.',
    'частная производная': 'Граф ∂: петля с хвостом (lollipop). Хвост от завитка поз. 1 до узла поз. 9; затем петля поз. 9–22 (переход поз. 22→9 не замыкается). Цепь проходит все стаканы один раз; внутренних каналов нет — только внешние вход и выход.'
}
LABEL_POS = {
    'бесконечность': {'in': (-33.0, -41.0, 'center', 'center'), 'br1': (-24.0, -16.0, 'center', 'center'), 'br2': (29.0, -23.0, 'center', 'center'), 'out': (38.0, -35.0, 'center', 'center')},
    'лапласиан': {'in': (22.0, -14.0, 'left', 'center'), 'br1': (19.0, 12.0, 'center', 'bottom'), 'out': (64.0, -30.0, 'left', 'center')},
    'частная производная': {'in': (-33.0, 11.0, 'center', 'center'), 'out': (3.0, -38.0, 'center', 'center')},
    'замкнутый двойной интеграл': {'in': (23.0, 33.0, 'center', 'bottom'), 'out': (-39.0, -78.0, 'center', 'center')}
}
TEAL = '#1f9e83'; TEAL_D = '#0c5c4a'; TEAL_L = '#9fe3d1'; ORANGE = '#d9662b'; NAVY = '#163a5f'; MAG = '#b02a74'; BLUE = '#1f5f99'; GLYPH = '#3c7a58'
FLANGE_R = 8.0; STRIP_HALF = 3.5; EAR_R = 8.9; EAR_PAD_R = 2.4; HOLE_R = 0.9
CUP_R_IN = 5.0; CUP_R_OUT = 6.5; CH_OUT_HALF = 2.5; CH_IN_HALF = 1.5; PANEL_MARGIN = 2.5; PANEL_T = 0.5


def load_window_polys(name):
    root = os.path.join(BASE, "рассчет", "контуры")
    if name == 'бесконечность':
        j = json.load(open(os.path.join(root, 'бесконечность_контуры.json'), encoding='utf-8'))
        return [Polygon(j['outer'], j['holes'])]
    if name == 'замкнутый двойной интеграл':
        j = json.load(open(os.path.join(root, 'замкнутый_двойной_интеграл_контуры.json'), encoding='utf-8'))
        return [Polygon(j['outers'][0], j['holes'])]
    if name == 'лапласиан':
        j = json.load(open(os.path.join(root, 'лапласиан_контуры.json'), encoding='utf-8')); out = []
        for o in j['outers']:
            P = Polygon(o); hs = [h for h in j['holes'] if P.contains(Polygon(h).representative_point())]
            out.append(Polygon(o, hs))
        return out
    if name == 'частная производная':
        j = json.load(open(os.path.join(root, 'частная_производная_контуры.json'), encoding='utf-8'))
        return [Polygon(j['outers'][0], j['holes'])]
    raise KeyError(name)


def compound_path(geom):
    geoms = [geom] if geom.geom_type == 'Polygon' else list(geom.geoms); paths = []
    for g in geoms:
        ext = np.asarray(g.exterior.coords)
        if not g.exterior.is_ccw: ext = ext[::-1]
        paths.append(Path(ext, [Path.MOVETO] + [Path.LINETO] * (len(ext) - 2) + [Path.CLOSEPOLY]))
        for h in g.interiors:
            hh = np.asarray(h.coords)
            if h.is_ccw: hh = hh[::-1]
            paths.append(Path(hh, [Path.MOVETO] + [Path.LINETO] * (len(hh) - 2) + [Path.CLOSEPOLY]))
    return Path.make_compound_path(*paths) if paths else None


def draw_poly(ax, geom, **kw):
    geoms = [geom] if geom.geom_type == 'Polygon' else list(geom.geoms)
    for g in geoms:
        ax.add_patch(MplPoly(np.asarray(g.exterior.coords), closed=True, **kw))
        for h in g.interiors:
            ax.add_patch(MplPoly(np.asarray(h.coords), closed=True, **kw))


def draw_boundary(ax, geom, **kw):
    geoms = [geom] if geom.geom_type == 'Polygon' else list(geom.geoms)
    for g in geoms:
        c = np.asarray(g.exterior.coords); ax.plot(c[:, 0], c[:, 1], **kw)
        for h in g.interiors:
            hh = np.asarray(h.coords); ax.plot(hh[:, 0], hh[:, 1], **kw)


def polys_to_geom(polys):
    gs = []
    for g in polys:
        gs.append(Polygon([(p[0], p[1]) for p in g['ext']], [[(q[0], q[1]) for q in h] for h in g['holes']]))
    return unary_union(gs).buffer(0)


def geom_to_polys(geom):
    gs = [geom] if geom.geom_type == 'Polygon' else [g for g in geom.geoms if g.geom_type == 'Polygon']
    return [dict(ext=[[round(float(x), 3), round(float(y), 3)] for x, y in g.exterior.coords],
                 holes=[[[round(float(x), 3), round(float(y), 3)] for x, y in h.coords] for h in g.interiors]) for g in gs]


def desc(geom):
    gs = [geom] if geom.geom_type == 'Polygon' else [g for g in geom.geoms if g.geom_type == 'Polygon']
    return dict(area=round(float(geom.area), 1), bounds=[round(float(v), 2) for v in geom.bounds],
                ext=round(float(geom.bounds[2] - geom.bounds[0]), 2), ey=round(float(geom.bounds[3] - geom.bounds[1]), 2),
                holes=int(sum(len(g.interiors) for g in gs)), polys=len(gs), valid=bool(geom.is_valid))


def _best_ear(P0, cup, pts, chan_lines, pins, deg_list):
    fx0, fx1 = float(pts[:, 0].min() - FLANGE_R), float(pts[:, 0].max() + FLANGE_R)
    fz0, fz1 = float(pts[:, 1].min() - FLANGE_R), float(pts[:, 1].max() + FLANGE_R)
    best = None
    for deg in deg_list:
        a = math.radians(deg); c = P0 + EAR_R * np.array([math.cos(a), math.sin(a)])
        dcup = min(np.linalg.norm(c - pts[k]) for k in range(len(pts)) if k != cup) - (CUP_R_IN + HOLE_R)
        dch = min(l.distance(Point(c)) for l in chan_lines) - (CH_IN_HALF + HOLE_R)
        dother = min([np.linalg.norm(c - o['center']) for o in pins], default=999) - (2 * HOLE_R + 1.0)
        ext = max(0.0, fx0 - (c[0] - EAR_PAD_R), (c[0] + EAR_PAD_R) - fx1, fz0 - (c[1] - EAR_PAD_R), (c[1] + EAR_PAD_R) - fz1)
        score = min(dcup, dch, dother) - 3.0 * ext
        if best is None or score > best[0]:
            best = (score, deg, c, dcup, dch, dother, ext)
    return best


def recompute_ears(pts, chain, chans, wall_bottom=None):
    chan_lines = [LineString([tuple(q) for q in c['pts']]) for c in chans]
    pins = []
    for pos in range(0, len(chain), 2):
        cup = chain[pos]; P0 = pts[cup]
        best = _best_ear(P0, cup, pts, chan_lines, pins, np.arange(0, 360, 2.5))
        pins.append(dict(pos=pos, seq=pos + 1, cup=int(cup), deg=float(best[1]), center=[float(best[2][0]), float(best[2][1])],
                         clearance=dict(cup=float(best[3]), chan=float(best[4]), ear=float(best[5])), ext=float(best[6])))
    # Ушки у щели (нижняя граница плоской зоны стенки) переносим на верхнюю сторону стакана:
    # они не должны выпирать в щель и стоять вплотную к ней.
    if wall_bottom is not None:
        for i, e in enumerate(pins):
            if (e['center'][1] - EAR_PAD_R) < (float(wall_bottom) + 5.0):
                cup = e['cup']; P0 = pts[cup]
                other = pins[:i] + pins[i + 1:]
                best = _best_ear(P0, cup, pts, chan_lines, other, np.arange(2.5, 180.0, 2.5))
                e.update(deg=float(best[1]), center=[float(best[2][0]), float(best[2][1])],
                         clearance=dict(cup=float(best[3]), chan=float(best[4]), ear=float(best[5])), ext=float(best[6]),
                         moved_up=True)
    return pins


def build_shapes(pts, chans, pins, wall_bottom=None):
    parts = [Point(pts[k]).buffer(FLANGE_R, resolution=24) for k in range(len(pts))]
    for c in chans:
        parts.append(LineString([tuple(q) for q in c['pts']]).buffer(STRIP_HALF, cap_style='round', join_style='round', resolution=8))
    for e in pins:
        parts.append(Point(e['center']).buffer(EAR_PAD_R, resolution=16))
    holder = unary_union(parts).buffer(0)
    gs = [holder] if holder.geom_type == 'Polygon' else [g for g in holder.geoms if g.geom_type == 'Polygon']
    holder = max(gs, key=lambda g: g.area) if len(gs) > 1 else holder
    # Нижний выступ («юбка») у щели подрезаем по границе плоской зоны стенки:
    # держатель и подложка не должны заходить в щель ниже z стенки.
    if wall_bottom is not None:
        hb = holder.bounds
        clip = box(hb[0] - 50.0, float(wall_bottom), hb[2] + 50.0, hb[3] + 50.0)
        holder = holder.intersection(clip).buffer(0)
        gs = [holder] if holder.geom_type == 'Polygon' else [g for g in holder.geoms if g.geom_type == 'Polygon']
        holder = max(gs, key=lambda g: g.area) if len(gs) > 1 else holder
    panel = holder.buffer(PANEL_MARGIN, join_style='round', resolution=12).buffer(0)
    if wall_bottom is not None:
        pb = panel.bounds
        clip = box(pb[0] - 50.0, float(wall_bottom), pb[2] + 50.0, pb[3] + 50.0)
        panel = panel.intersection(clip).buffer(0)
    gs = [panel] if panel.geom_type == 'Polygon' else [g for g in panel.geoms if g.geom_type == 'Polygon']
    panel = max(gs, key=lambda g: g.area) if len(gs) > 1 else panel
    return holder, panel


def build_legend(name, lay, width=148):
    chain = lay['chain']; pts = lay['points']; n = len(pts); pins = lay['pins']; panel = lay['panel_stats']; seq = {cup: i + 1 for i, cup in enumerate(chain)}
    brid = [c for c in lay['chans'] if c['kind'] == 'bridge']; inl = [c for c in lay['chans'] if c['kind'] == 'inlet'][0]; outl = [c for c in lay['chans'] if c['kind'] == 'outlet'][0]
    chparts = ['вход: канал 14 мм к стакану поз. %d' % seq[inl['cup_from']]]
    for i, c in enumerate(brid, 1):
        chparts.append('К%d поз. %d→%d: %s%.1f мм' % (i, seq[c['cup_from']], seq[c['cup_to']], ('' if i > 1 else ('переход, ' if name != 'частная производная' else '')), LineString(c['pts']).length))
    chparts.append('выход: канал 14 мм от стакана поз. %d' % seq[outl['cup_from']])
    pin_pos = ', '.join(str(e['seq']) for e in pins)
    wb = lay['wall_bounds']; pb = panel['bounds']; ex = []
    for nm, v in [('влево', wb[0] - pb[0]), ('вправо', pb[2] - wb[1]), ('вниз', wb[2] - pb[1]), ('вверх', pb[3] - wb[3])]:
        if v > 0.3: ex.append('%s %.1f' % (nm, v))
    ext_s = (' Выход контура панели за плоскую зону стенки: ' + ', '.join(ex) + ' мм (панель 0,50 мм ложится на внутреннюю поверхность у скругления/стыка — проверить при сборке).') if ex else ' Контур панели целиком в плоской зоне стенки.'
    paras = []
    paras.append('ЦЕПОЧКА СОЕДИНЕНИЯ (последовательно; нумерация стаканов = порядок в цепи; стрелки — направление провода; плата LED ориентируется по оси трассы: вход 5V/DIN/GND, выход 5V/DOUT/GND): всего %d стаканов Ø10,0/Ø13,0×4,15 (TPU 95A); цепь поз. 1→2→…→%d. Каналы: %s.' % (n, n, '; '.join(chparts)))
    paras.append('РАСКЛАДКА И СОЕДИНЕНИЕ СТАКАНОВ: стаканы Ø13 НЕ пересекаются и стоят вплотную/касаются (расстояние центров соседних по штриху ≥13,0 мм, шаг по скелету выреза; в местах изгиба/узлов — минимальные зазоры). Полости Ø10 соседних стаканов соединены открытым сверху пазом 3,0 мм (одни вырезы переходят в другие); полотно 0,6 мм, фланец r8. Канал — открытая сверху П-образная ванна 5,0/3,0, стенки 1,0×1,3, без крыши — только переход между частями знака/внешний ввод-вывод.')
    paras.append('ТОПОЛОГИЯ (граф): ' + THEORY[name])
    moved = [str(e['seq']) for e in pins if e.get('moved_up')]
    moved_s = (' Ушки у щели перенесены на верхнюю сторону стаканов (поз. %s).' % ', '.join(moved)) if moved else ''
    paras.append('КРЕПЛЕНИЕ (шпонки из филамента): отверстия Ø1,8 в ушках полотна держателя (ушко r2,4, центр на r8,9 от стакана) и такие же Ø2,0 в панели — через 2 стакана цепи: поз. %s (всего %d). Шпонки Ø1,75 мм из обрезков филамента длиной 1,10 мм = полотно 0,6 + панель 0,50 мм (зазор 0,05–0,1; с тыльной стороны заподлицо); держатель клеится к тыльной стороне панели (B7000/цианоакрилат).%s' % (pin_pos, len(pins), moved_s))
    clip_s = ''
    if pb[1] <= wb[2] + 0.01:
        clip_s = ' Нижняя кромка держателя и панели подрезана по границе щели z=%.1f мм — в щель ничего не выступает.' % wb[2]
    paras.append('ПАНЕЛЬ (тонкая, только центровка): PETG прозрачный 0,50 мм, печать горизонтально плоско; контур не прямоугольный = контур крепления + 2,5 мм материала ВЕЗДЕ; габарит %.1f×%.1f мм, площадь %.0f мм², отверстий-окон в контуре %d; в панели %d отв. Ø2,0 по ушкам (поз. %s). Вставки окон 5 мм без изменений.%s%s' % (panel['ext'], panel['ey'], panel['area'], panel['holes'], len(pins), pin_pos, clip_s, ext_s))
    paras.append('ПЕЧАТЬ: держатель — TPU 95A плоско на постели, полотно вниз (Z=0 — плоскость склейки к панели), стаканы и открытые каналы вверх, поддержки не нужны. Светодиоды вставляются в стаканы с тыльной стороны, припаиваются провода 3×AWG30, фиксируются клеем B7000; панель с вставками клеится на стенку изнутри, держатель — позади панели по полотну/фланцам на шпонках.')
    lines = []
    import textwrap
    for p in paras:
        lines.extend(textwrap.wrap(p, width=width, break_long_words=False, break_on_hyphens=False))
    return '\n'.join(lines), len(lines)


def draw_sign(name, sym, lay, out_png):
    pts = lay['points']; chain = lay['chain']; n = len(pts); polys = load_window_polys(name); holder = lay['holder_shape']; panel = lay['panel_shape']; wb = lay['wall_bounds']; pb = panel.bounds; hb = holder.bounds
    txt, txt_lines = build_legend(name, lay)
    xmin = min(wb[0], pb[0], hb[0]) - 13; xmax = max(wb[1], pb[2], hb[1]) + 13; zmin = min(wb[2], pb[1], hb[1]) - 13; zmax = max(wb[3], pb[3], hb[3]) + 11
    W = xmax - xmin; H = zmax - zmin; aspect = H / W; plot_w = 12.2; plot_h = plot_w * aspect + 0.9; fig_w = 14.8; leg_h = max(3.2, txt_lines * 0.168 + 0.4); fig_h = plot_h + leg_h + 0.7
    fig = plt.figure(figsize=(fig_w, fig_h), dpi=130)
    gs = fig.add_gridspec(2, 1, height_ratios=[plot_h, leg_h], hspace=0.06, left=0.06, right=0.97, top=1 - 0.65 / fig_h, bottom=0.22 / fig_h)
    ax = fig.add_subplot(gs[0]); ax.set_aspect('equal'); ax.set_xlim(xmin, xmax); ax.set_ylim(zmin, zmax); ax.grid(True, alpha=0.22, lw=0.6); ax.set_axisbelow(True)
    ax.set_xlabel('U — поперечная координата знака, мм'); ax.set_ylabel('z — высота сборки, мм')
    ax.set_title('Держатель светодиодов знака %s — плоская развёртка (стаканы Ø13 касаются, не пересекаются; печать TPU 95A плоско)' % sym, fontsize=12.4, fontweight='bold', pad=10, color='#123')
    ax.add_patch(Rectangle((wb[0], wb[2]), wb[1] - wb[0], wb[3] - wb[2], fill=False, ec='#b9c0c8', ls=(0, (2, 4)), lw=1.2, zorder=1))
    ax.text(0.985, 0.015, 'плоская зона стенки: %.0f×%.0f мм' % (wb[1] - wb[0], wb[3] - wb[2]), transform=ax.transAxes, fontsize=8, color='#9aa2aa', va='bottom', ha='right', zorder=1)
    for p in polys: ax.add_patch(PathPatch(compound_path(p), fc='#eef6f1', ec=GLYPH, lw=1.3, alpha=0.92, zorder=2))
    cp = compound_path(panel)
    if cp is not None: ax.add_patch(PathPatch(cp, fc='#dbeafe', ec='none', alpha=0.45, zorder=2.6))
    draw_boundary(ax, panel, color=BLUE, lw=2.0, ls=(0, (6, 3)), zorder=3.2)
    cp = compound_path(holder)
    if cp is not None: ax.add_patch(PathPatch(cp, fc=TEAL_L, ec='none', alpha=0.60, zorder=3.0))
    draw_boundary(ax, holder, color=TEAL, lw=1.1, ls='-', zorder=3.1)
    brid = {frozenset((c['cup_from'], c['cup_to'])) for c in lay['chans'] if c['kind'] == 'bridge'}
    for i in range(len(chain) - 1):
        a = chain[i]; b = chain[i + 1]
        if frozenset((a, b)) in brid: continue
        pa = pts[a]; pb_ = pts[b]; dist = float(np.linalg.norm(pb_ - pa))
        if dist <= 15.5:
            strip = LineString([pa, pb_]).buffer(1.5, cap_style='round', join_style='round', resolution=8); draw_poly(ax, strip, fc='white', ec='none', alpha=0.92, zorder=4.0)
    for c in lay['chans']:
        cpts = np.asarray(c['pts'], float); wall = LineString(cpts).buffer(CH_OUT_HALF, cap_style='round', join_style='round', resolution=8); draw_poly(ax, wall, fc='#7ad5bd', ec=TEAL_D, lw=0.8, alpha=0.80, zorder=4.1)
    for c in lay['chans']:
        cpts = np.asarray(c['pts'], float); ax.plot(cpts[:, 0], cpts[:, 1], color='white', lw=1.55, ls=(0, (4, 2.4)), zorder=4.4, solid_capstyle='round'); ax.plot(cpts[:, 0], cpts[:, 1], color=TEAL_D, lw=0.35, alpha=0.6, zorder=4.45)
    for k in range(n):
        x, y = pts[k]; ax.add_patch(Circle((x, y), CUP_R_IN, fc='white', ec=TEAL_D, lw=1.25, zorder=5.0)); ax.add_patch(Circle((x, y), CUP_R_OUT, fc='none', ec=TEAL_D, lw=2.0, zorder=6.0))
    for e in lay['pins']:
        x, y = e['center']; ax.add_patch(Circle((x, y), EAR_PAD_R, fc='#ffe8d6', ec=ORANGE, lw=1.0, ls=':', alpha=0.95, zorder=6.2)); ax.add_patch(Circle((x, y), HOLE_R, fc=ORANGE, ec='#7a3410', lw=1.0, zorder=6.4))
        ax.plot([x - 1.3, x + 1.3], [y, y], color='white', lw=0.7, zorder=6.5); ax.plot([x, x], [y - 1.3, y + 1.3], color='white', lw=0.7, zorder=6.5)
    for i in range(len(chain) - 1):
        a = chain[i]; b = chain[i + 1]
        if frozenset((a, b)) in brid: continue
        pa = pts[a]; pb_ = pts[b]; v = pb_ - pa; d = np.linalg.norm(v)
        if d < 1e-6: continue
        u = v / d; s = pa + u * min(5.0, 0.4 * d); e2 = pa + u * min(8.5, 0.7 * d)
        if np.linalg.norm(e2 - s) > 1.5: ax.annotate('', xy=e2, xytext=s, arrowprops=dict(arrowstyle='-|>', color=NAVY, lw=1.0, mutation_scale=7), zorder=7.5)
    lp = LABEL_POS.get(name, {}); nb = len(brid)
    for i, c in enumerate(lay['chans'], 1):
        cpts = np.asarray(c['pts'], float)
        if c['kind'] == 'inlet':
            p0 = cpts[-1]; p1 = cpts[0]; mid = 0.5 * (p0 + p1); v = p1 - p0; u = v / np.linalg.norm(v); ax.annotate('', xy=mid + u * 5.0, xytext=mid - u * 2.0, arrowprops=dict(arrowstyle='-|>', color=ORANGE, lw=2.0, mutation_scale=13), zorder=9)
        elif c['kind'] == 'outlet':
            p0 = cpts[0]; p1 = cpts[-1]; mid = 0.5 * (p0 + p1); v = p1 - p0; u = v / np.linalg.norm(v); ax.annotate('', xy=mid + u * 5.0, xytext=mid - u * 2.0, arrowprops=dict(arrowstyle='-|>', color=ORANGE, lw=2.0, mutation_scale=13), zorder=9)
        else:
            i0 = int(len(cpts) * 0.5); i1 = max(0, i0 - 2); ax.annotate('', xy=cpts[i0], xytext=cpts[i1], arrowprops=dict(arrowstyle='-|>', color=NAVY, lw=2.2, mutation_scale=14), zorder=9)
        if c['id'] in lp: x, z, ha, va = lp[c['id']]
        else:
            midp = 0.5 * (cpts[0] + cpts[-1]); x, z = float(midp[0]), float(midp[1]) + 4.5; ha, va = 'center', 'bottom'
        if c['kind'] == 'inlet': t = 'ВХОД 3×AWG30\n(от предыдущего знака/контроллера)'; col = ORANGE; fs = 8.2
        elif c['kind'] == 'outlet': t = 'ВЫХОД 3×AWG30\n(к следующему знаку/цепи)'; col = ORANGE; fs = 8.2
        else:
            ff = chain.index(c['cup_from']) + 1; tt = chain.index(c['cup_to']) + 1; Lc = LineString(cpts).length
            if nb == 1: t = 'КАНАЛ поз. %d→%d · %.1f мм\nпереход между частями знака' % (ff, tt, Lc); fs = 8.0
            else: t = 'К%d: поз. %d→%d\n%.1f мм' % (i, ff, tt, Lc); fs = 6.8
            col = TEAL_D
        ax.text(x, z, t, color=col, fontsize=fs, fontweight='bold', ha=ha, va=va, zorder=9, bbox=dict(boxstyle='round,pad=0.18', fc='white', ec=col, lw=0.6, alpha=0.92))
    for pos, cup in enumerate(chain, 1):
        x, y = pts[cup]; r = 2.2 if n < 30 else 2.0; ax.add_patch(Circle((x, y), r, fc=MAG, ec='white', lw=0.7, zorder=8.5)); ax.text(x, y, str(pos), ha='center', va='center', fontsize=(7.2 if n < 30 else 6.6), color='white', fontweight='bold', zorder=8.6)
    for e in lay['pins']:
        x, y = e['center']; dx = x - pts[e['cup']][0]; dy = y - pts[e['cup']][1]; d = np.hypot(dx, dy); ux, uy = dx / d, dy / d
        ax.text(x + ux * 3.0, y + uy * 3.0, 'Ø1,8', color='#8a3f14', fontsize=5.5, ha='center', va='center', zorder=7, bbox=dict(boxstyle='round,pad=0.10', fc='white', ec=ORANGE, lw=0.45, alpha=0.9))
    ax.text(0.012, 0.985, 'панель PETG 0,50 мм = крепление + 2,5 мм везде: %.1f×%.1f мм, не прямоугольная' % (lay['panel_stats']['ext'], lay['panel_stats']['ey']), transform=ax.transAxes, fontsize=8.4, color=BLUE, ha='left', va='top', zorder=9, bbox=dict(boxstyle='round,pad=0.25', fc='white', ec=BLUE, lw=0.8, alpha=0.93))
    axn = fig.add_subplot(gs[1]); axn.axis('off'); axn.text(0.0, 1.01, txt, transform=axn.transAxes, ha='left', va='top', fontsize=8.0, color='#123', linespacing=1.34)
    fig.savefig(out_png, facecolor='white'); plt.close(fig)


def process(folder, fn, sym, title):
    p = os.path.join(BASE, folder, 'крепление led ' + folder, 'эскиз_крепления_led_' + fn + '.json')
    d = json.load(open(p, encoding='utf-8'))
    n = len(d['стаканы'])
    pts = np.zeros((n, 2)); chain = []
    for s in d['стаканы']:
        pts[s['cup_index']] = [s['u'], s['z']]; chain.append(int(s['cup_index']))
    chans = []
    for c in d['каналы']:
        kind = {'bridge': 'bridge', 'inlet': 'inlet', 'outlet': 'outlet'}[c['вид']]
        chans.append(dict(id=c['id'], kind=kind, cup_from=c['cup_from'], cup_to=c['cup_to'], pts=[tuple(q) for q in c['pts']],
                          label=c.get('метка'), desc=c.get('описание'), dir_deg=c.get('направление_град')))
    wall_bottom = float(d['плоская_зона_стенки'][2])
    pins = recompute_ears(pts, chain, chans, wall_bottom)
    holder, panel = build_shapes(pts, chans, pins, wall_bottom)
    hs, ps = desc(holder), desc(panel)
    d['ушки_шпонок'] = [dict(поз=e['seq'], cup_index=e['cup'], угол_град=round(e['deg'], 2), центр=[round(v, 3) for v in e['center']],
                              зазоры=e['clearance'], перенесено_вверх=bool(e.get('moved_up', False))) for e in pins]
    d['геометрия']['панель_запас_мм'] = PANEL_MARGIN
    d['геометрия']['панель_толщина_мм'] = PANEL_T
    d['геометрия']['шаг_шпонок'] = 'через 2 стакана цепи (поз. 1, 3, 5, ...)'
    d['геометрия']['граница_щели_z_мм'] = wall_bottom
    d['геометрия']['подрезка_по_щели'] = 'нижняя кромка держателя и панели подрезана по границе щели z=%.1f мм; ушки у щели перенесены вверх' % wall_bottom
    d['контур_крепления'] = hs; d['контур_панели'] = ps
    d['крепление_полигоны'] = geom_to_polys(holder); d['панель_полигоны'] = geom_to_polys(panel)
    d['описание'] = ('Эскиз крепления светодиодов знака; плоская печать TPU; стаканы Ø13 касаются (не пересекаются); каналы только между частями/внешние; '
                     'шпонки через 2 стакана цепи; подложка = контур крепления + 2,5 мм везде; нижняя кромка подрезана по границе щели z=%.1f мм, ушки у щели перенесены вверх.' % wall_bottom)
    json.dump(d, open(p, 'w', encoding='utf-8'), ensure_ascii=False, indent=1)
    lay = dict(points=pts, chain=chain, chans=chans, pins=pins, holder_shape=holder, panel_shape=panel, wall_bounds=d['плоская_зона_стенки'],
               holder_stats=hs, panel_stats=ps)
    png = os.path.join(BASE, folder, 'крепление led ' + folder, 'схема_держателя_' + fn + '_плоская.png')
    draw_sign(folder, sym, lay, png)
    print('%s: стаканов %d, шпонок %d (поз. %s), контур крепления %.1f×%.1f (%.0f мм²), панель %.1f×%.1f (%.0f мм²), отв.-окон %d' % (
        sym, n, len(pins), ','.join(str(e['seq']) for e in pins), hs['ext'], hs['ey'], hs['area'], ps['ext'], ps['ey'], ps['area'], ps['holes']))
    return png


if __name__ == '__main__':
    pngs = []
    for folder, fn, sym, title in SIGNS:
        pngs.append(process(folder, fn, sym, title))
    # сводка 2x2 из обновлённых схем
    imgs = [Image.open(p).convert('RGB') for p in pngs]
    w = max(im.width for im in imgs); h = max(im.height for im in imgs)
    scale = 0.5
    tw, th = int(w * scale), int(h * scale)
    sheet = Image.new('RGB', (tw * 2, th * 2), 'white')
    for i, im in enumerate(imgs):
        im = im.resize((tw, th), Image.LANCZOS)
        sheet.paste(im, ((i % 2) * tw, (i // 2) * th))
    out = os.path.join(BASE, 'крепления led знаки', 'сводка_эскизов_крепления_led_знаки.png')
    sheet.save(out, optimize=True)
    print('summary:', out)
