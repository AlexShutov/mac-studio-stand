# -*- coding: utf-8 -*-
"""Подготовка чистых кривых держателя: контуры (полотно, стенки каналов, просвет) и окружности.
Каждый контур разбит на куски Безье-сплайнов (отрезки между углами и плавными участками) для КОМПАС/FreeCAD."""
import os, sys, json, math
import numpy as np
from shapely.geometry import Point, LineString, Polygon
from shapely.ops import unary_union
from scipy.interpolate import splprep, splev

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import build_led_example as B

P = B.load_pockets(); rect = B.load_rect(); paths, dvec = B.build_paths(P, B.CHAIN)
parts = [Point(P[k]).buffer(B.FLANGE_R, resolution=32) for k in range(1, 12)]
for pa in paths:
    parts.append(LineString(pa['pts']).buffer(B.STRIP_HALF, cap_style='round', join_style='round', resolution=8))
hole_centers = {}
for cup, deg in B.CHAIN['ear_deg'].items():
    a = math.radians(deg); hc = P[cup] + B.EAR_R * np.array([math.cos(a), math.sin(a)]); hole_centers[cup] = hc
    parts.append(Point(hc).buffer(B.EAR_PAD_R, resolution=24))
u0, u1, z0, z1 = rect; eps = 0.2
rectp = Polygon([(u0 + eps, z0 + eps), (u1 - eps, z0 + eps), (u1 - eps, z1 - eps), (u0 + eps, z1 - eps)])
web = unary_union(parts).buffer(0).intersection(rectp)
co = unary_union([LineString(pa['pts']).buffer(B.CH_OUT_HALF, cap_style='round', join_style='round', resolution=8) for pa in paths]).buffer(0)
cav = unary_union([LineString(pa.get('pts_ext', pa['pts'])).buffer(B.CH_IN_HALF, cap_style='round', join_style='round', resolution=8) for pa in paths]).buffer(0)


def rdp_closed(points, tol):
    """Упрощение замкнутого контура: разбиваем по самой дальней паре точек на две дуги и применяем RDP."""
    pts = np.asarray(points, float)
    # найти две самые удалённые точки (примерно диаметр) для разреза кольца
    i0 = 0
    j = int(np.argmax(np.linalg.norm(pts - pts[i0], axis=1)))
    i = int(np.argmax(np.linalg.norm(pts - pts[j], axis=1)))
    if i > j: i, j = j, i
    def rdp(seg, tol):
        if len(seg) < 3: return seg
        a = seg[0]; b = seg[-1]; ab = b - a; L = np.linalg.norm(ab)
        if L < 1e-12:
            d = np.linalg.norm(seg - a, axis=1)
        else:
            rel = seg - a
            d = np.abs(ab[0] * rel[:, 1] - ab[1] * rel[:, 0]) / L
        k = int(np.argmax(d))
        if d[k] > tol:
            left = rdp(seg[:k + 1], tol); right = rdp(seg[k:], tol)
            return np.vstack([left[:-1], right])
        return np.vstack([a, b])
    arc1 = pts[i:j + 1]; arc2 = np.vstack([pts[j:], pts[:i + 1]])
    r1 = rdp(arc1, tol); r2 = rdp(arc2, tol)
    return np.vstack([r1[:-1], r2[:-1]])


def resample_edges(pts, max_step=1.2):
    out = []
    n = len(pts)
    for i in range(n):
        a = pts[i]; b = pts[(i + 1) % n]
        d = np.linalg.norm(b - a)
        k = max(1, int(math.ceil(d / max_step)))
        for j in range(k):
            out.append(a + (b - a) * (j / float(k)))
    return np.asarray(out, float)


def split_pieces(pts, max_pts=16, corner_deg=15.0):
    """Разбить замкнутый контур на открытые куски сплайна: разрезы в острых углах и каждые max_pts точек."""
    n = len(pts)
    corners = []
    for i in range(n):
        a = pts[(i - 1) % n]; b = pts[i]; c = pts[(i + 1) % n]
        v1 = b - a; v2 = c - b; n1 = np.linalg.norm(v1); n2 = np.linalg.norm(v2)
        if n1 < 1e-9 or n2 < 1e-9: continue
        ang = math.degrees(math.acos(np.clip(np.dot(v1 / n1, v2 / n2), -1, 1)))
        if ang > corner_deg: corners.append(i)
    corners = sorted(set(corners))
    pieces = []
    if not corners:
        runs = [np.vstack([pts, pts[:1]])]
    elif len(corners) == 1:
        c0 = corners[0]
        runs = [np.vstack([pts[c0:], pts[:c0 + 1]])]
    else:
        runs = []
        for ci in range(len(corners)):
            i0 = corners[ci]; i1 = corners[(ci + 1) % len(corners)]
            run = []; k = i0
            while True:
                run.append(pts[k])
                if k == i1: break
                k = (k + 1) % n
            runs.append(np.asarray(run, float))
    for run in runs:
        m = len(run)
        nsub = max(1, int(math.ceil((m - 1) / float(max_pts - 1))))
        for s in range(nsub):
            a = int(round(s * (m - 1) / nsub)); b = int(round((s + 1) * (m - 1) / nsub))
            seg = run[a:b + 1]
            if len(seg) >= 2:
                pieces.append(np.asarray(seg, float))
    return pieces, corners


def eval_pieces_error(pieces, poly_boundary):
    """Оценить максимальное отклонение сплайн-кусков от исходной границы полигона."""
    dmax = 0.0
    for seg in pieces:
        if len(seg) < 3:
            continue
        tck, u = splprep([seg[:, 0], seg[:, 1]], s=0, k=min(3, len(seg) - 1))
        uu = np.linspace(0, 1, 40); x, y = splev(uu, tck)
        for qx, qy in zip(x, y):
            dmax = max(dmax, poly_boundary.distance(Point(qx, qy)))
    return dmax


def split_runs(pts, corner_deg=15.0):
    n = len(pts); corners = []
    for i in range(n):
        a = pts[(i - 1) % n]; b = pts[i]; c = pts[(i + 1) % n]
        v1 = b - a; v2 = c - b; n1 = np.linalg.norm(v1); n2 = np.linalg.norm(v2)
        if n1 < 1e-9 or n2 < 1e-9: continue
        ang = math.degrees(math.acos(np.clip(np.dot(v1 / n1, v2 / n2), -1, 1)))
        if ang > corner_deg: corners.append(i)
    corners = sorted(set(corners))
    if not corners:
        return [np.vstack([pts, pts[:1]])], corners
    if len(corners) == 1:
        c0 = corners[0]; return [np.vstack([pts[c0:], pts[:c0 + 1]])], corners
    runs = []
    for ci in range(len(corners)):
        i0 = corners[ci]; i1 = corners[(ci + 1) % len(corners)]
        run = []; k = i0
        while True:
            run.append(pts[k])
            if k == i1: break
            k = (k + 1) % n
        runs.append(np.asarray(run, float))
    return runs, corners


def chop_runs(runs, max_pts=24):
    pieces = []
    for run in runs:
        m = len(run)
        if m <= 2:
            pieces.append(run); continue
        nsub = max(1, int(math.ceil((m - 1) / float(max_pts - 1))))
        for s in range(nsub):
            a = int(round(s * (m - 1) / nsub)); b = int(round((s + 1) * (m - 1) / nsub))
            seg = run[a:b + 1]
            if len(seg) >= 2: pieces.append(seg)
    return pieces


loops = {}
for name, poly in [('полотно', web), ('стенки_каналов', co), ('просвет_каналов', cav)]:
    dense = np.asarray(poly.exterior.coords[:-1], float)
    simp = rdp_closed(dense, 0.03)
    simp = resample_edges(simp, max_step=1.5)
    runs, corners = split_runs(simp, corner_deg=15.0)
    pieces = chop_runs(runs, max_pts=24)
    err = eval_pieces_error(runs, poly.boundary)
    loops[name] = dict(area_target=round(float(poly.area), 2), points_simplified=int(len(simp)), corners=len(corners),
                       runs=[np.round(r, 4).tolist() for r in runs],
                       pieces=[np.round(pc, 4).tolist() for pc in pieces],
                       error_mm=round(float(err), 3))
    print(name, 'verts', len(simp), 'corners', len(corners), 'runs', len(runs), 'pieces', len(pieces),
          'err %.3f mm' % err, 'total pts', sum(len(pc) for pc in pieces))

# профиль изгиба угла 1 для FreeCAD/КОМПАС (таблица U -> theta, ri, S)
us = np.linspace(-85.0, 95.0, 3601)
th, ro_v, ri_v = B.G._interp_theta_r(1, us)
S_v = (ro_v - ri_v) / B.INSERT_T
bend_profile = dict(U=np.round(us, 4).tolist(), theta_deg=np.round(np.degrees(th), 6).tolist(),
                    ri=np.round(ri_v, 5).tolist(), S=np.round(S_v, 6).tolist())
data = dict(loops=loops,
            circles_cups=[[round(float(P[k][0]), 4), round(float(P[k][1]), 4)] for k in range(1, 12)],
            circles_holes=[[round(float(hole_centers[c][0]), 4), round(float(hole_centers[c][1]), 4), int(c)] for c in hole_centers],
            radii=dict(cup_out=B.CUP_R_OUT, cup_in=B.CUP_R_IN, hole=B.HOLE_R, cup_h=B.CUP_H, web_t=B.WEB_T,
                       ch_top=round(B.CH_TOP, 4), cav_z0=round(B.CAV_Z0, 4), cav_top=B.SLOT_TOP, strip_half=B.STRIP_HALF),
            bend_profile=bend_profile)
json.dump(data, open(os.path.join(os.path.dirname(HERE), 'кривые_держателя_угол_1.json'), 'w', encoding='utf-8'), ensure_ascii=False, indent=1)
print('saved curves json')
