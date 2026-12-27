# -*- coding: utf-8 -*-
"""Кривые для изогнутой нативной модели: разбиение на непересекающиеся по высоте слои.
Слой A (0..0,6): полотно с отверстиями (отверстия вырезаются булево в FreeCAD).
Слой B (0,6..1,9): стенки стаканов вне пазов + стенки каналов вне стаканов.
Слой C (1,9..4,15): только стенки стаканов вне пазов.
"""
import os, sys, json, math, io, contextlib
import numpy as np
from shapely.geometry import Point, LineString, Polygon
from shapely.ops import unary_union
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
with contextlib.redirect_stdout(io.StringIO()):
    import build_led_example as B
    import prepare_native_curves as PN

P = B.load_pockets(); rect = B.load_rect(); paths, dvec = B.build_paths(P, B.CHAIN)
hole_centers = {}
for cup, deg in B.CHAIN['ear_deg'].items():
    a = math.radians(deg); hole_centers[cup] = P[cup] + B.EAR_R * np.array([math.cos(a), math.sin(a)])

chan_outer = unary_union([LineString(pa['pts']).buffer(B.CH_OUT_HALF, cap_style='round', join_style='round', resolution=8) for pa in paths]).buffer(0)
cav_inner = unary_union([LineString(pa.get('pts_ext', pa['pts'])).buffer(B.CH_IN_HALF, cap_style='round', join_style='round', resolution=8) for pa in paths]).buffer(0)

def loop_curves(poly):
    dense = np.asarray(poly.exterior.coords[:-1], float)
    simp = PN.rdp_closed(dense, 0.03)
    simp = PN.resample_edges(simp, max_step=1.5)
    runs, corners = PN.split_runs(simp, corner_deg=15.0)
    pieces = PN.chop_runs(runs, max_pts=24)
    return dict(area_target=round(float(poly.area), 2), runs=[np.round(r, 4).tolist() for r in runs],
                pieces=[np.round(pc, 4).tolist() for pc in pieces])

# стаканы: кольцо r5..r6.5 минус полоса пазов шириной 3 вдоль оси порта
phi_by_cup = {B.CHAIN['order'][i]: B.CHAIN['phi_deg'][i] for i in range(11)}
cup_arcs = []
cup_disks = []
for k in range(1, 12):
    cx, cy = P[k]
    ro = Point(cx, cy).buffer(B.CUP_R_OUT, resolution=48)
    ri = Point(cx, cy).buffer(B.CUP_R_IN, resolution=48)
    ann = ro.difference(ri)
    a = math.radians(phi_by_cup[k]); d = np.array([math.cos(a), math.sin(a)]); n = np.array([-d[1], d[0]])
    # полоса |n.(p-P)| <= 1.5 (вдоль оси порта)
    L = 9.0; W = B.CH_IN_HALF
    c = P[k]; corners = [c + d * L + n * W, c - d * L + n * W, c - d * L - n * W, c + d * L - n * W]
    strip = Polygon(corners).buffer(0.01).buffer(-0.01)  # чуть скруглить? оставим прямоугольник
    strip = Polygon(corners)
    arcs = ann.difference(strip)
    polys = [arcs] if arcs.geom_type == 'Polygon' else list(arcs.geoms)
    polys = [g for g in polys if g.area > 0.01]
    cup_arcs.append(dict(cup=k, polys=[loop_curves(g) for g in polys]))
    cup_disks.append(ro)

# стенки каналов вне стаканов: channel_outer минус просвет минус диски стаканов r6.5
cw = chan_outer.difference(cav_inner).difference(unary_union(cup_disks)).buffer(0)
cw_polys = [cw] if cw.geom_type == 'Polygon' else [g for g in cw.geoms if g.area > 0.05]
print('cup_arcs polys', [len(c['polys']) for c in cup_arcs])
print('channel walls polys', len(cw_polys), 'areas', [round(g.area, 1) for g in cw_polys], 'total', round(sum(g.area for g in cw_polys), 1))
data = dict(web=dict(area_target=round(float(PN.web.area), 2),
                     runs=[np.round(r, 4).tolist() for r in PN.split_runs(PN.resample_edges(PN.rdp_closed(np.asarray(PN.web.exterior.coords[:-1], float), 0.03), 1.5), 15.0)[0]],
                     pieces=PN.loops['полотно']['pieces']),
            cup_arcs=cup_arcs,
            channel_walls=[loop_curves(g) for g in cw_polys],
            circles_cups=D_CUPS if False else [[round(float(P[k][0]), 4), round(float(P[k][1]), 4)] for k in range(1, 12)],
            circles_holes=[[round(float(hole_centers[c][0]), 4), round(float(hole_centers[c][1]), 4), int(c)] for c in hole_centers],
            radii=dict(cup_out=B.CUP_R_OUT, cup_in=B.CUP_R_IN, hole=B.HOLE_R, cup_h=B.CUP_H, web_t=B.WEB_T,
                       ch_top=round(B.CH_TOP, 4), ch_wall_top=round(B.CH_TOP, 4)))
json.dump(data, open(os.path.join(os.path.dirname(HERE), 'кривые_изогнутых_слоёв_угол_1.json'), 'w', encoding='utf-8'), ensure_ascii=False, indent=1)
print('saved bent layer curves')
