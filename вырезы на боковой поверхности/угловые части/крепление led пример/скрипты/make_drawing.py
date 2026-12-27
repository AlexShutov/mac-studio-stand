# -*- coding: utf-8 -*-
"""Схема плоской развёртки держателя LED (угол 1), разрез узла и сборный лист."""
import os, sys, json, math, textwrap
import numpy as np
import matplotlib
matplotlib.use('Agg')
import matplotlib.pyplot as plt
from matplotlib.patches import Circle, Polygon as MplPoly, Rectangle
from shapely.geometry import Point, LineString, Polygon
from shapely.ops import unary_union
from PIL import Image, ImageDraw, ImageFont

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.dirname(HERE)
sys.path.insert(0, HERE)
import build_led_example as B

P = B.load_pockets(); rect = B.load_rect(); CH = B.CHAIN
paths, dvec = B.build_paths(P, CH)
order = CH['order']; phi = CH['phi_deg']
hole_centers = {}
for cup, deg in CH['ear_deg'].items():
    a = math.radians(deg)
    hole_centers[cup] = P[cup] + B.EAR_R * np.array([math.cos(a), math.sin(a)])

TEAL = '#1f9e83'; TEAL_D = '#0c5c4a'; TEAL_L = '#8fe0c9'
GREY = '#8b95a3'; ORANGE = '#d9662b'; NAVY = '#163a5f'; MAG = '#b02a74'; BLUEW = '#7fcde0'


def draw_flat_schematic(fn):
    fig = plt.figure(figsize=(15.5, 12.8), dpi=160)
    gs = fig.add_gridspec(2, 1, height_ratios=[3.3, 1.0], hspace=0.19, left=0.045, right=0.985, top=0.955, bottom=0.025)
    ax = fig.add_subplot(gs[0]); ax.set_aspect('equal')
    u0, u1, z0, z1 = rect
    ax.set_xlim(u0 - 4, u1 + 24); ax.set_ylim(z0 - 9, z1 + 9)
    ax.grid(True, alpha=0.25, lw=0.6); ax.set_axisbelow(True)
    ax.set_xlabel('U — дуга наружной поверхности от диагонали угла, мм', fontsize=10.5, labelpad=4)
    ax.set_ylabel('z — высота сборки, мм', fontsize=10.5)
    ax.set_title('Держатель светодиодов угла 1 — плоская развёртка (печать TPU 95A плоско: полотно к постели, стаканы и открытые каналы вверх)',
                 fontsize=13.2, fontweight='bold', pad=10, color='#123')
    ax.add_patch(Rectangle((u0, z0), u1 - u0, z1 - z0, fill=False, ec=GREY, ls=(0, (6, 3)), lw=1.4, zorder=1))
    ax.text(u1 - 2, z1 + 1.0, 'контур подложки 3 мм (%.1f × %.1f мм)' % (u1 - u0, z1 - z0),
            ha='right', va='bottom', fontsize=9.2, color=GREY)
    # полотно
    parts = [Point(P[k]).buffer(B.FLANGE_R, resolution=32) for k in range(1, 12)]
    for pa in paths:
        parts.append(LineString(pa['pts']).buffer(B.STRIP_HALF, cap_style='round', join_style='round', resolution=8))
    for hc in hole_centers.values():
        parts.append(Point(hc).buffer(B.EAR_PAD_R, resolution=24))
    web = unary_union(parts).buffer(0)
    eps = 0.2
    rect_poly = Polygon([(u0 + eps, z0 + eps), (u1 - eps, z0 + eps), (u1 - eps, z1 - eps), (u0 + eps, z1 - eps)])
    web = web.intersection(rect_poly).simplify(0.02, preserve_topology=True)
    ax.add_patch(MplPoly(np.asarray(web.exterior.coords), closed=True, fc=TEAL_L, ec=TEAL, lw=1.2, alpha=0.50, zorder=2))
    # каналы: наружная ширина 5,0, просвет 3,0, стенки 1,0 (открытые сверху)
    for pa in paths:
        co = LineString(pa['pts']).buffer(B.CH_OUT_HALF, cap_style='round', join_style='round', resolution=8)
        ci = LineString(pa.get('pts_ext', pa['pts'])).buffer(B.CH_IN_HALF, cap_style='round', join_style='round', resolution=8)
        ax.add_patch(MplPoly(np.asarray(co.exterior.coords), closed=True, fc=TEAL, ec=TEAL_D, lw=0.8, alpha=0.55, zorder=3))
        ax.plot(*ci.exterior.xy, color='white', lw=1.1, ls=(0, (3, 2)), zorder=4, alpha=0.95)
        ax.plot(*ci.exterior.xy, color=TEAL_D, lw=0.45, ls=(0, (3, 2)), zorder=4.1, alpha=0.9)
    # стрелки и подписи переходов цепочки
    for e, pa in enumerate(paths):
        if pa['kind'] != 'link':
            continue
        pts = pa['pts']
        seg = np.linalg.norm(np.diff(pts, axis=0), axis=1); s = np.cumsum(np.r_[0, seg])
        idx = int(np.searchsorted(s, 0.58 * s[-1]))
        i0 = max(1, idx - 2); i1 = min(len(pts) - 2, idx + 2)
        ax.annotate('', xy=pts[i1], xytext=pts[i0],
                    arrowprops=dict(arrowstyle='-|>', color=NAVY, lw=1.8, mutation_scale=14), zorder=7)
        kpos = order.index(pa['a']) + 1; knext = order.index(pa['b']) + 1
        mid = pts[len(pts) // 2]
        tang = pts[len(pts) // 2 + 2] - pts[len(pts) // 2 - 2]; tang = tang / np.linalg.norm(tang)
        off = np.array([-tang[1], tang[0]]) * 3.6
        ax.text(mid[0] + off[0], mid[1] + off[1], '%d→%d' % (kpos, knext), fontsize=8.5, color=NAVY,
                ha='center', va='center', zorder=8,
                bbox=dict(boxstyle='round,pad=0.16', fc='white', ec='none', alpha=0.78))
    # внешние выводы
    for pa in paths:
        if pa['kind'].startswith('stub'):
            pts = pa['pts']; i0 = len(pts) - 5; i1 = len(pts) - 2
            if pa['kind'] == 'stub_in':
                # провода входят извне к стакану: стрелка от конца канала к стакану
                ax.annotate('', xy=pts[i0], xytext=pts[i1], arrowprops=dict(arrowstyle='-|>', color=ORANGE, lw=2.0, mutation_scale=16), zorder=8)
                ax.text(pts[-1][0] + 1.5, pts[-1][1] - 3.2, 'ВХОД 3×AWG30\n(от предыдущего угла/контроллера)',
                        color=ORANGE, fontsize=8.4, fontweight='bold', ha='left', va='top')
            else:
                # провода выходят от стакана к следующему: стрелка от стакана к открытому торцу
                ax.annotate('', xy=pts[i1], xytext=pts[i0], arrowprops=dict(arrowstyle='-|>', color=ORANGE, lw=2.0, mutation_scale=16), zorder=8)
                ax.text(pts[-1][0] + 1.5, pts[-1][1] + 3.2, 'ВЫХОД 3×AWG30\n(к следующему углу/цепи)',
                        color=ORANGE, fontsize=8.4, fontweight='bold', ha='left', va='bottom')
    # стаканы и платы
    for pos, cup in enumerate(order, 1):
        x, y = P[cup]
        a = math.radians(phi[pos - 1])
        din = np.array([-math.cos(a), -math.sin(a)])
        dout = np.array([math.cos(a), math.sin(a)])
        ax.add_patch(Circle((x, y), B.CUP_R_OUT, fc='none', ec=TEAL_D, lw=2.0, zorder=6))
        ax.add_patch(Circle((x, y), B.CUP_R_IN, fc='white', ec=TEAL_D, lw=1.3, zorder=6.1))
        p_in = P[cup] + (B.CUP_R_OUT + 1.5) * din
        p_out = P[cup] + (B.CUP_R_OUT + 1.5) * dout
        ax.annotate('', xy=p_out, xytext=p_in, arrowprops=dict(arrowstyle='-|>', color=MAG, lw=1.3, ls='--', mutation_scale=11), zorder=7)
        ax.text(x, y + 0.15, 'окно %d' % cup, ha='center', va='center', fontsize=8.2, color='#123', fontweight='bold', zorder=8)
        ax.text(x, y - 1.5, 'цепь №%d' % pos, ha='center', va='center', fontsize=7.4, color=MAG, fontweight='bold', zorder=8)
        badge_deg = {6: 0.0}.get(cup, 135.0 if pos % 2 else 45.0)
        offang = math.radians(badge_deg)
        bx, by = x + (B.CUP_R_OUT + 3.0) * math.cos(offang), y + (B.CUP_R_OUT + 3.0) * math.sin(offang)
        ax.add_patch(Circle((bx, by), 2.0, fc=MAG, ec='white', lw=0.8, zorder=9))
        ax.text(bx, by, str(pos), ha='center', va='center', fontsize=8, color='white', fontweight='bold', zorder=9.1)
    # центровочные отверстия
    for cup, hc in hole_centers.items():
        ax.add_patch(Circle(hc, B.EAR_PAD_R, fc='none', ec=ORANGE, lw=1.0, ls=':', zorder=7))
        ax.add_patch(Circle(hc, B.HOLE_R, fc=ORANGE, ec='#7a3410', lw=1.0, zorder=8))
        ax.plot([hc[0] - 1.6, hc[0] + 1.6], [hc[1], hc[1]], color='white', lw=0.7, zorder=8.1)
        ax.plot([hc[0], hc[0]], [hc[1] - 1.6, hc[1] + 1.6], color='white', lw=0.7, zorder=8.1)
        rdir = hc - P[cup]; rdir = rdir / np.linalg.norm(rdir)
        lp = hc + rdir * 6.8
        ax.text(lp[0], lp[1], 'отв. Ø1,8\n(шпонка Ø1,75)', color=ORANGE, fontsize=8, ha='center', va='center', zorder=9,
                bbox=dict(boxstyle='round,pad=0.18', fc='white', ec=ORANGE, lw=0.6, alpha=0.95))
    # (размеры стаканов, полотна и каналов приведены в нижней таблице и на разрезе узла)

    axn = fig.add_subplot(gs[1]); axn.axis('off')
    txt = (
        "ЦЕПОЧКА СОЕДИНЕНИЯ (последовательно; плата LED повёрнута по оси своего канала: вход с одной стороны платы — 5V, DIN, GND — выход с противоположной — 5V, DOUT, GND):\n"
        "    1: окно 10  →  2: окно 9  →  3: окно 11  →  4: окно 4  →  5: окно 3  →  6: окно 1  →  7: окно 5  →  8: окно 2  →  9: окно 8  →  10: окно 7  →  11: окно 6\n"
        "    Входной и выходной порты каждого стакана противоположны (ось — диаметр стакана, фиолетовая стрелка). В каждом канале 3 провода AWG30; трассы стакан–стакан: %.1f мм + два внешних канала по %.0f мм:\n"
        "    ВХОД у стакана 10 (внизу справа), ВЫХОД у стакана 6 (вверху справа). Канал выходит из стакана перпендикулярно через ОТКРЫТЫЙ СВЕРХУ вырез шириной 3,0 мм\n"
        "    от полотна 0,6 до верха стакана 4,15 мм — без нависающей перемычки над проводом (стенка стакана удалена в зоне выреза на всю высоту).\n"
        "КАНАЛ (по эскизу 26.12.2026): открытая сверху П-образная ванна на полотне-подложке 0,6 мм: две боковые стенки толщиной 1,0 мм и высотой 1,3 мм,\n"
        "    наружная ширина 5,0 мм, внутренний просвет 3,0 мм, крыши нет — провода укладываются сверху после пайки; сверху ничего не перекрывает просвет.\n"
        "МЕХАНИЧЕСКОЕ ЦЕНТРИРОВАНИЕ: 4 отверстия Ø1,8 в ушках полотна — по одному на каждый третий стакан (окна 1, 4, 7, 10) + такие же 4 отверстия Ø2,0 в подложке 3 мм (печать стоя — без нависаний);\n"
        "    шпонки Ø1,75×3,6 мм из обрезков филамента 1,75 мм (зазор 0,05; полотно 0,6 + подложка 3,0; заподлицо) или печатные TPU держат держатель и не дают ему провисать при склейке.\n"
        "КЛЕЙ: светодиоды вставляются в стаканы с тыльной стороны, припаиваются провода 3×AWG30, светодиоды фиксируются клеем B7000; держатель приклеивается к подложке 3 мм (B7000/цианоакрилат)\n"
        "    по полотну и фланцам после центрирования на шпонках. Печать держателя: TPU 95A плоско, полотно к постели, стаканы и стенки каналов вверх, поддержки не нужны (крыши-моста нет)."
    ) % (384.6, B.STUB_LEN)
    axn.text(0.0, 1.0, txt, transform=axn.transAxes, ha='left', va='top', fontsize=8.35, color='#123', linespacing=1.40)
    fig.savefig(fn, facecolor='white')
    plt.close(fig)


def draw_section_detail(fn):
    """Разрез узла крепления вдоль оси порта стакана + сечение канала поперёк + легенда."""
    fig = plt.figure(figsize=(15.8, 6.0), dpi=170)
    gs = fig.add_gridspec(1, 2, width_ratios=[1.0, 2.55], wspace=0.02, left=0.01, right=0.99, top=0.93, bottom=0.03)
    ax = fig.add_subplot(gs[0]); ax.set_aspect('equal')
    CW = '#8fe0c9'; CE = TEAL_D
    # стенка 5 (x 0..5); вставка окна в проёме; подложка 3 (x 5..8)
    ax.add_patch(Rectangle((0, -26), 5, 52, fc='#6e7887', ec='#39424f', lw=1.0))
    ax.add_patch(Rectangle((0, -11), 5, 22, fc=BLUEW, ec='#2b6d80', lw=1.0))
    ax.add_patch(Rectangle((5, -26), 3, 52, fc='#9aa3b1', ec='#4a5462', lw=1.0))
    # полотно держателя 0,6 мм (x 8..8,6); в стакане отверстие Ø10 (|y|<5) — полотна нет
    for ylo, yhi in [(-25, -5), (5, 25)]:
        ax.add_patch(Rectangle((8, ylo), 0.6, yhi - ylo, fc=CW, ec=CE, lw=1.0, zorder=3))
    # стакан Ø10/Ø13: в плоскости разреза (вдоль оси порта) вырез под провода открыт сверху на всю высоту стенки
    # (от полотна 0,6 до верха стакана 4,15), поэтому верхнего ободка-перемычки нет; видны только нижние кольца на полотне.
    for sgn in (-1, 1):
        y0 = 5.0 if sgn > 0 else -6.5
        ax.add_patch(Rectangle((8.0, y0), 0.60, 1.5, fc=CW, ec=CE, lw=1.0, zorder=4))     # нижнее кольцо стакана на полотне
    # пунктирная проекция цилиндрической стенки стакана вне выреза (по бокам от плоскости разреза)
    ax.add_patch(Rectangle((8.6, -6.5), 3.55, 13.0, fill=False, ec=CE, lw=0.8, ls=(0, (3, 2)), alpha=0.55, zorder=2))
    ax.text(12.25, -6.5, 'стенка стакана вне выреза\n(открытый вырез по центру порта)', fontsize=6.4, color=CE, ha='left', va='center', alpha=0.8)
    # светодиод Ø10×3,15 от плоскости склейки x=8 до x=11,15
    ax.add_patch(Rectangle((8.03, -4.97), 3.15, 9.94, fc='#f3e6a8', ec='#9a7b22', lw=1.0, zorder=5))
    ax.text(9.55, 0, 'LED\nØ10×3,15', ha='center', va='center', fontsize=7.4, color='#5b4610', fontweight='bold', zorder=6)
    # провода 3×AWG30: от площадок на тыльной стороне LED (x≈11,15, y≈±4,2) вниз к полу канала x≈9,0 и наружу вдоль порта
    wire_cols = ['#c0392b', '#222222', '#e0a800']
    for sgn, y_side in [(-1, -4.2), (1, 4.2)]:
        for wi, dx in enumerate([0.0, 0.18, 0.36]):
            xw = 8.95 + dx
            y_start = sgn * 4.0
            y_mid = sgn * 8.5
            # кривая от площадки LED к полу канала
            yy = np.linspace(y_start, y_mid, 30)
            xx = xw + (11.05 - xw) * np.exp(-((yy - y_start) / (sgn * 1.8)) ** 2) if False else None
            # простая гладкая кривая: кубическая интерполяция
            t = np.linspace(0, 1, 30)
            x_c = (1 - t) ** 3 * (10.95 - 0.15 * wi) + 3 * (1 - t) ** 2 * t * 10.8 + 3 * (1 - t) * t ** 2 * xw + t ** 3 * xw
            y_c = (1 - t) ** 3 * y_start + 3 * (1 - t) ** 2 * t * (y_start + sgn * 0.25) + 3 * (1 - t) * t ** 2 * (sgn * 7.6) + t ** 3 * y_mid
            ax.plot(x_c, y_c, color=wire_cols[wi], lw=1.1, zorder=7, alpha=0.95)
            ax.plot([xw, xw], [y_mid, sgn * 23.5], color=wire_cols[wi], lw=1.1, zorder=7, alpha=0.95)
    ax.annotate('', xy=(9.1, -22.0), xytext=(9.1, -14.0), arrowprops=dict(arrowstyle='-|>', color=ORANGE, lw=1.5))
    ax.annotate('', xy=(9.1, 22.0), xytext=(9.1, 14.0), arrowprops=dict(arrowstyle='-|>', color=ORANGE, lw=1.5))
    ax.text(10.3, -19.0, 'к соседнему\nстакану', fontsize=7.0, color=ORANGE, va='center')
    ax.text(10.3, 19.0, 'от соседнего\nстакана', fontsize=7.0, color=ORANGE, va='center')
    # штифт центрирования (условно сверху): проходит полотно 0,6 и подложку 3,0
    ax.add_patch(Rectangle((8, 20.2), 0.6, 1.8, fc=CW, ec=CE, lw=0.7, zorder=4))
    ax.add_patch(Rectangle((5, 20.2), 3, 1.8, fc='#9aa3b1', ec='#4a5462', lw=0.7, zorder=4))
    ax.plot([5.0, 8.6], [21.1, 21.1], color=ORANGE, lw=2.4, zorder=6)
    # метки склейки подложка/полотно
    ax.plot([8.0, 8.0], [-10.2, -7.8], color='#7a3410', lw=2.0, zorder=8)
    ax.plot([8.0, 8.0], [7.8, 10.2], color='#7a3410', lw=2.0, zorder=8)
    # выноски с номерами
    def mark(num, x, y, tx, ty):
        ax.annotate(str(num), xy=(x, y), xytext=(tx, ty), fontsize=8.2, fontweight='bold', color='white',
                    ha='center', va='center', zorder=15,
                    arrowprops=dict(arrowstyle='-', color='#333333', lw=0.8, shrinkA=8, shrinkB=1),
                    bbox=dict(boxstyle='circle,pad=0.28', fc='#1f3b57', ec='none'))
    mark(1, 2.8, 16, -5.0, 16)
    mark(2, 2.2, 0, -5.0, 0)
    mark(3, 6.5, -19, -5.0, -19)
    mark(4, 8.3, -23, 3.5, -28.0)
    mark(5, 12.15, 5.8, 15.5, 15.0)
    mark(6, 10.2, 2.0, 15.5, 7.0)
    mark(7, 8.3, 16.5, 15.5, 22.0)
    mark(8, 9.15, -16.0, 15.5, -20.0)
    mark(9, 7.0, 21.1, 7.0, 27.5)
    mark(10, 8.0, -9.0, 15.5, -9.0)
    ax.text(16.8, 10.5, 'портовая ось стакана', fontsize=7.0, color='#666', ha='left', va='center', rotation=90)
    ax.set_xlim(-8.5, 23.5); ax.set_ylim(-31.0, 30.5); ax.axis('off')
    ax.set_title('Разрез узла крепления\n(вдоль оси порта стакана)', fontsize=10.3, fontweight='bold', pad=2)

    # правая часть: сечение канала и легенда
    ax2 = fig.add_subplot(gs[1]); ax2.axis('off'); ax2.set_xlim(0, 1); ax2.set_ylim(0, 1)
    axi = ax2.inset_axes([0.02, 0.40, 0.40, 0.57]); axi.set_aspect('equal')
    # полотно 7,0 × 0,6 (x от -3,5 до 3,5, z 0..0,6)
    axi.add_patch(Rectangle((-3.5, 0), 7.0, B.WEB_T, fc=CW, ec=CE, lw=1.0))
    # стенки канала: наружная ширина 5,0 (x ±2,5), просвет 3,0 (±1,5), толщина стенок 1,0, высота 1,3 от полотна
    axi.add_patch(Rectangle((-2.5, B.WEB_T), 1.0, B.CH_WALL_H, fc=CW, ec=CE, lw=1.0))
    axi.add_patch(Rectangle((1.5, B.WEB_T), 1.0, B.CH_WALL_H, fc=CW, ec=CE, lw=1.0))
    # 3 провода AWG30 в просвете (лежат на полотне), Ø≈0,5; открытый верх
    for xc, cc in [(-0.65, '#c0392b'), (0.0, '#222222'), (0.65, '#e0a800')]:
        axi.add_patch(Circle((xc, B.WEB_T + 0.25), 0.25, fc=cc, ec='none', alpha=0.95))
    axi.text(0, 2.65, 'Канал — открытая сверху П-образная ванна', ha='center', fontsize=8.8, fontweight='bold')
    axi.text(-3.8, 0.3, 'полотно\n7,0 × 0,6', ha='right', va='center', fontsize=7.3, color=CE)
    axi.text(2.65, 1.25, 'стенка 1,0\nпросвет 3,0\nвысота стенки 1,3\nнаруж. ширина 5,0', ha='left', va='center', fontsize=7.3, color=CE)
    axi.text(0, -0.5, 'в просвете 3 провода AWG30 (Ø≈0,5 мм) — укладываются сверху', ha='center', va='top', fontsize=7.3, color='#123')
    axi.set_xlim(-6.4, 8.2); axi.set_ylim(-1.5, 3.0); axi.axis('off')
    raw_lines = [
        '1  стенка угла — 5,0 мм',
        '2  вставка окна PETG — 5,0 мм (заподлицо с наружной кожей, без изменений)',
        '3  подложка PETG — 3,0 мм (как до карманов; без вырезов)',
        '4  полотно держателя TPU — 0,6 мм (перемычка 7,0; фланец r8,0; клей к подложке)',
        '5  стакан: внутр. Ø10,0; наруж. Ø13,0; стенка 1,5; глубина 4,15 от плоскости склейки; выступ за LED 1,0; вырез под провода открыт сверху: ширина 3,0 от полотна 0,6 до верха стакана 4,15 (без нависающей перемычки)',
        '6  светодиод WS2812B: замер 10,11×3,15 (номинал 10×3,15); фиксация клеем B7000 в стакане',
        '7  канал по эскизу 26.12.2026: открытый сверху; наруж. ширина 5,0; просвет 3,0; стенки 1,0×1,3; дно — полотно 0,6; верх стенок 1,9 от плоскости склейки',
        '8  провода 3×AWG30 (5V, GND, DIN→DOUT): выходят через открытый вырез и укладываются сверху в канал',
        '9  шпонки центрирования Ø1,75×3,6 мм (обрезок филамента): отв. Ø1,8 в полотне держателя и Ø2,0 в подложке (печать стоя) — по одному на каждый третий стакан (окна 1, 4, 7, 10)',
        '10 клей (B7000/цианоакрилат): плоскость контакта подложки 3 мм и полотна держателя; светодиоды фиксируются клеем B7000 в стаканах',
    ]
    legend = chr(10).join(textwrap.fill(t, width=88, subsequent_indent='     ') for t in raw_lines)
    ax2.text(0.43, 0.99, 'Обозначения и размеры, мм:', transform=ax2.transAxes, fontsize=9.0, fontweight='bold', va='top')
    ax2.text(0.43, 0.945, legend, transform=ax2.transAxes, fontsize=7.5, va='top', linespacing=1.40, color='#123')
    fig.savefig(fn, facecolor='white')
    plt.close(fig)


def compose_sheet(fn):
    """Сборный лист А2: изометрические виды + разрез + основные надписи и спецификация."""
    W, H = 3200, 2300
    im = Image.new('RGB', (W, H), 'white')
    d = ImageDraw.Draw(im)
    def font(name, size):
        for p in [os.path.join('C:/Windows/Fonts', name)]:
            try:
                return ImageFont.truetype(p, size)
            except Exception:
                pass
        return ImageFont.load_default()
    f_title = font('SegoeUIB.ttf', 58); f_sub = font('SegoeUI.ttf', 30)
    f_h = font('SegoeUIB.ttf', 30); f_b = font('SegoeUI.ttf', 24); f_s = font('SegoeUI.ttf', 20); f_tb = font('SegoeUIB.ttf', 26)
    # шапка
    d.rectangle([0, 0, W, 124], fill=(24, 46, 70))
    d.text((44, 12), 'СБОРОЧНЫЙ ЧЕРТЁЖ УГОЛА 1 · КРЕПЛЕНИЕ СВЕТОДИОДОВ LED (пример)', font=f_title, fill='white')
    d.text((46, 78), 'Мак-студио подставка-фильтр · вырезы на боковой поверхности · угловые части · крепление led пример', font=f_sub, fill=(190, 225, 235))
    # изображения
    def paste(path, x, y, w, h, caption=None):
        try:
            p = Image.open(path).convert('RGB'); p.thumbnail((w, h), Image.LANCZOS)
            xx = x + (w - p.width) // 2; yy = y + (h - p.height) // 2
            im.paste(p, (xx, yy))
            if caption:
                d.text((x + 6, y + h + 6), caption, font=f_s, fill=(40, 60, 80))
        except Exception as e:
            d.text((x + 10, y + 10), 'нет изображения: %s' % os.path.basename(path), font=f_s, fill='red')
    paste(os.path.join(OUT, 'вид_сборки_изнутри_угол_1.png'), 40, 140, 1500, 1000,
          'А. Вид изнутри башни: держатель TPU (бирюзовый) на подложке 3 мм; 11 стаканов Ø10/Ø13; открытые каналы 5,0/3,0; 4 ушка с отв. Ø1,8 (окна 1, 4, 7, 10)')
    paste(os.path.join(OUT, 'вид_разнесённый_угол_1.png'), 1580, 140, 1500, 1000,
          'Б. Разнесённая сборка: стенка угла (вариант 02) с вставками окон 5 мм → подложка 3 мм → держатель LED TPU')
    # разрез
    paste(os.path.join(OUT, 'разрез_узла_крепления_угол_1.png'), 40, 1210, 1900, 780, None)
    # правая колонка: спецификация / указания
    x0, y0, wbox = 1975, 1215, 1180
    d.rectangle([x0, y0, x0 + wbox, 2045], outline=(31, 59, 87), width=3)
    d.rectangle([x0, y0, x0 + wbox, y0 + 46], fill=(31, 59, 87))
    d.text((x0 + 14, y0 + 8), 'ОСНОВНЫЕ ДАННЫЕ И УКАЗАНИЯ ПО СБОРКЕ', font=f_h, fill='white')
    lines = [
        ('Держатель LED: TPU 95A, гибкий; печать плоско: полотно к постели, стаканы и каналы вверх; поддержки не нужны.', True),
        ('Стаканы: 11 шт. на угол; внутр. Ø10,0 (LED 10,11 — упругая посадка); наруж. Ø13,0; стенка 1,5; глубина 4,15; выступ за LED 1,0 мм.', False),
        ('Полотно-соединение: толщина 0,6; перемычка 7,0; фланец вокруг стакана r8,0.', False),
        ('Канал (по эскизу 26.12.2026): открытая сверху П-образная ванна: наруж. ширина 5,0; просвет 3,0; стенки 1,0; высота стенок 1,3; дно — полотно 0,6.', False),
        ('Канал входит/выходит из стакана перпендикулярно через открытый сверху вырез шириной 3,0 мм (от полотна 0,6 до верха стакана 4,15, без нависающей перемычки); провода укладываются сверху.', False),
        ('Цепочка LED (последовательно): 10 → 9 → 11 → 4 → 3 → 1 → 5 → 2 → 8 → 7 → 6. Вход — стакан 10 (низ справа), выход — стакан 6 (верх справа).', True),
        ('Плата LED повёрнута по оси канала: вход 5V/DIN/GND с одной стороны, выход 5V/DOUT/GND с противоположной; в канале 3 провода AWG30.', False),
        ('Центрирование: 4 отв. Ø1,8 в ушках полотна держателя — по одному на каждый третий стакан (окна 1, 4, 7, 10) + 4 отв. Ø2,0 в подложке 3 мм (печать стоя — без нависаний); шпонки Ø1,75×3,6 мм из обрезков филамента.', False),
        ('Клей: светодиоды вставляются в стаканы, припаиваются провода, LED фиксируются клеем B7000; держатель клеится к подложке 3 мм (B7000/цианоакрилат).', False),
        ('Подложка угла: PETG, 3,0 мм — как до карманов; вставки окон 5,0 мм без изменений; толщина панели снова 8,0 мм (воздух проходит свободно).', False),
        ('Экономия пластика: снят слой 4,15 мм (~52,2 тыс. мм³ на угол 1); держатель 4,36 тыс. мм³ (плоский) / 4,12 тыс. мм³ (изогнутый).', False),
        ('Плоская развёртка с цепочкой и размерами: см. файл «схема_держателя_угол_1_плоская.png».', False),
    ]
    yy = y0 + 62
    for txt, bold in lines:
        ff = f_tb if bold else f_b
        words = txt.split(' ')
        cur = ''
        for wd in words:
            test = (cur + ' ' + wd).strip()
            if d.textlength(test, font=ff) <= wbox - 34:
                cur = test
            else:
                col = (150, 30, 60) if bold else (25, 42, 60)
                d.text((x0 + 16, yy), cur, font=ff, fill=col); yy += 31
                cur = wd
        col = (150, 30, 60) if bold else (25, 42, 60)
        d.text((x0 + 16, yy), cur, font=ff, fill=col); yy += 36
    # основная надпись внизу
    yb = 2050; hb = 220
    d.rectangle([40, yb, W - 40, yb + hb], outline=(31, 59, 87), width=4)
    cols = [(40, 520, 'Обозначение', 'КР-УГОЛ-1-LED-01'),
            (560, 760, 'Наименование', 'Держатель светодиодов угла 1 (пример)\nплоская TPU-деталь + подложка 3 мм'),
            (1320, 560, 'Материал', 'TPU 95A (держатель);\nPETG (подложка 3 мм)'),
            (1880, 380, 'Масса / объём', 'держатель 4,36 см³\nподложка 46,80 см³'),
            (2260, 420, 'Масштаб', '1:1 (развёртка)\nразрез — схематично'),
            (2680, 480, 'Дата / лист', '26.12.2026\nлист 1 из 1')]
    for cx, cw, lab, val in cols:
        d.rectangle([cx, yb, cx + cw, yb + hb], outline=(31, 59, 87), width=2)
        d.text((cx + 12, yb + 8), lab, font=f_s, fill=(80, 100, 120))
        d.text((cx + 12, yb + 44), val, font=f_tb, fill=(15, 30, 45))
    im.save(fn)
    print('лист сохранён', fn)


if __name__ == '__main__':
    draw_flat_schematic(os.path.join(OUT, 'схема_держателя_угол_1_плоская.png'))
    draw_section_detail(os.path.join(OUT, 'разрез_узла_крепления_угол_1.png'))
    compose_sheet(os.path.join(OUT, 'сборочный_чертеж_угол_1.png'))
    print('схемы и лист сохранены')
