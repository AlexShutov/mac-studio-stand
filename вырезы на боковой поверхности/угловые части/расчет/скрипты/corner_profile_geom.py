"""Профиль наружной/внутренней кожи угловых деталей по сечению Корпуса и раскройные функции.

Координаты сборки: центр башни в (0,0); угол 1 — 45°, угол 2 — −45°, угол 3 — −135°, угол 4 — 135°.
Физическая координата U на наружной поверхности — длина дуги от диагонали угла по наружной коже Корпуса.
Радиальная глубина w отсчитывается от тыльной стороны подложки (новый торец под светодиоды): радиус = r_inner + (w − PLATE_THICK)·S,
S = (r_outer − r_inner)/5 (толщина стенки по лучу / 5 мм).
При w=0 — тыльная сторона подложки (r_inner − PLATE_THICK·S), w=PLATE_THICK (7,15) — плоскость контакта подложки и вставок (r_inner),
w=PLATE_THICK+5 (12,15) — наружная поверхность вставок (r_outer), толщина подложки теперь 3 + (3,15 + 1) = 7,15 мм.
"""
import os, json, math, numpy as np, trimesh

PROJ = os.path.dirname(os.path.dirname(os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))))
BASE = os.path.join(PROJ, "вырезы на боковой поверхности", "угловые части", "расчет")
STL_PLAIN = os.path.join(PROJ, "вырезы на боковой поверхности", "углы без вырезов")
KORPUS_STL = os.path.join(PROJ, "верхняя крышка с фильтром", "Корпус.stl")
MASK_DIR = os.path.join(BASE, "маски")
CONTOUR_FILE = os.path.join(BASE, "контуры", "углы_варианты_контуры.json")

DIAG = {1: 45.0, 2: -45.0, 3: -135.0, 4: 135.0}
VARIANT = {1: "2", 2: "6", 3: "7", 4: "11"}
# Параметры стенки и панели (как у плоских знаков)
WALL_CLEAR = 0.2        # зазор вставки к стенке по контуру
PLATE_BASE = 3.0        # исходная подложка за стенкой (пол под карманами светодиодов)
# Светодиоды WS2812B на белой круглой плате (замер штангенциркулем 25.12.2026: Ø17,1 мм, высота 3,15 мм)
LED_D_MEASURED = 17.1   # диаметр платы светодиода по замеру
LED_H_MEASURED = 3.15   # высота светодиода вместе с платой по замеру
LED_CLEAR_D = 0.3       # зазор под посадку по диаметру (0,15 мм на сторону)
LED_HOLE_D = 17.4       # диаметр цилиндрического кармана = 17,1 + 0,3
LED_HOLE_R = 8.7        # радиус кармана
LED_DEPTH = 4.15        # глубина кармана = высота светодиода 3,15 + 1 мм
PLATE_ADD = 4.15        # прирост толщины подложки = LED_DEPTH
PLATE_THICK = PLATE_BASE + PLATE_ADD  # полная толщина подложки 7,15 мм (пол 3 мм + слой под карманы 4,15 мм)
INSERT_THICK_NOM = 5.0  # толщина вставки = толщина стенки
PLATE_MARGIN = 1.5      # подложка = габарит окон + по 1.5 мм с каждой стороны


def wrap_deg(a):
    return (np.asarray(a, float) + 180.0) % 360.0 - 180.0


def _densify_closed(pts, max_seg=0.5):
    out = []
    n = len(pts)
    for i in range(n):
        a = np.asarray(pts[i], float)
        b = np.asarray(pts[(i + 1) % n], float)
        L = float(np.linalg.norm(b - a))
        k = max(1, int(math.ceil(L / max_seg)))
        for j in range(k):
            out.append(a + (b - a) * (j / k))
    return np.asarray(out)


def _load_korpus_section():
    m = trimesh.load(KORPUS_STL, process=True)
    sec = m.section(plane_origin=[150.0, 150.0, 8.5], plane_normal=[0.0, 0.0, 1.0])
    loops = []
    for p in sec.discrete:
        arr = np.asarray(p, float) - np.array([150.0, 150.0, 8.5])
        arr = arr[:, :2]
        arr = _densify_closed(arr, 0.5)
        loops.append(arr)
    loops.sort(key=lambda arr: -np.hypot(arr[:, 0], arr[:, 1]).max())
    return loops[0], loops[1]


def _corner_arrays(arr, ci, half_window=42.0):
    c0 = DIAG[ci]
    ang = np.degrees(np.arctan2(arr[:, 1], arr[:, 0]))
    rel = wrap_deg(ang - c0)
    rr = np.hypot(arr[:, 0], arr[:, 1])
    sel = np.abs(rel) <= half_window
    rel = rel[sel]; rr = rr[sel]
    order = np.argsort(rel)
    rel = rel[order]; rr = rr[order]
    # удалить редкие дубли по углу
    keep = np.r_[True, np.diff(rel) > 1e-4]
    rel = rel[keep]; rr = rr[keep]
    xy = np.c_[rr * np.cos(np.radians(c0 + rel)), rr * np.sin(np.radians(c0 + rel))]
    ds = np.linalg.norm(np.diff(xy, axis=0), axis=1)
    s = np.r_[0.0, np.cumsum(ds)]
    s0 = float(np.interp(0.0, rel, s))
    U = s - s0
    return dict(rel=rel, r=rr, U=U, ang=c0 + rel)


def _cutter_profile(ci):
    m = trimesh.load(os.path.join(STL_PLAIN, f"стенка_угол_{ci}.stl"), process=True)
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
    sd = float(np.interp(DIAG[ci], xs, s))
    return dict(ang=xs, r=ys, s=s, sd=sd, u=s - sd)


_LOOPS = None
_PROFILES = {}


def profiles():
    global _LOOPS
    if _PROFILES:
        return _PROFILES
    if _LOOPS is None:
        _LOOPS = _load_korpus_section()
    outer, inner = _LOOPS
    for ci in range(1, 5):
        po = _corner_arrays(outer, ci)
        pi = _corner_arrays(inner, ci)
        pc = _cutter_profile(ci)
        # общий угловой диапазон по наружному контуру
        _PROFILES[ci] = dict(outer=po, inner=pi, cutter=pc, diag=DIAG[ci])
    return _PROFILES


def physical_profile(ci):
    """Наружный профиль угла в физической координате U (дуга от диагонали по коже Корпуса)."""
    return profiles()[ci]['outer']


def cutter_theta(ci, u_c):
    """Перевод исходной раскройной координаты контура u (как в углы_варианты_контуры.json) в угол θ (градусы)."""
    pc = profiles()[ci]['cutter']
    return np.interp(np.asarray(u_c, float), pc['u'], pc['ang'])


def u_phys_from_cutter(ci, u_c):
    """Перевод раскройной координаты контура u в физическую дугу наружной кожи U (изометрия для плоской печати)."""
    p = profiles()[ci]
    ang = cutter_theta(ci, u_c)
    rel = wrap_deg(ang - DIAG[ci])
    return np.interp(rel, p['outer']['rel'], p['outer']['U'])


def phys_from_warp(u_phys):
    """Обратный перевод физической дуги U в координату контура u_cutter."""
    pass  # не требуется: контуры храним в физической U


def _interp_theta_r(ci, U):
    p = profiles()[ci]
    U = np.asarray(U, float)
    Uo = p['outer']['U']; relo = p['outer']['rel']; ro = p['outer']['r']
    rel = np.interp(U, Uo, relo)
    ro_v = np.interp(U, Uo, ro)
    ri_v = np.interp(rel, p['inner']['rel'], p['inner']['r'])
    return np.radians(DIAG[ci] + rel), ro_v, ri_v


def bend_map(ci, U, z, w):
    """Отображение плоской развёртки (U, z, w) в координаты сборки.

    Координата w — толщина по нормали к листу, отсчитываемая от тыльной стороны подложки:
    w=0 — тыльная сторона подложки (нормальный отступ 3 мм внутрь от внутренней кожи);
    w=3 — плоскость контакта подложки и вставок (внутренняя кожа стенки, r_inner);
    w=8 — наружная поверхность вставок (наружная кожа стенки, r_outer).
    Толщина стенки по нормали 5 мм; по лучу от центра она равна t=r_outer−r_inner,
    поэтому радиальный масштаб S=t/5 и радиус точки ρ = r_inner + (w−3)·S.
    На плоских участках S=1/sinθ (луч идёт наискось), в скруглённом углу S≈1.
    Такое отображение даёт на плоских крыльях нормальную толщину 3 и 5 мм, а вставки
    точно заполняют радиально вырезанные окна.
    """
    theta, ro, ri = _interp_theta_r(ci, U)
    t = ro - ri
    S = t / INSERT_THICK_NOM
    rad = ri + (np.asarray(w, float) - PLATE_THICK) * S
    return np.stack([rad * np.cos(theta), rad * np.sin(theta), np.asarray(z, float)], axis=-1), theta, ro, ri


def map_flat(ci, U, z, w):
    return bend_map(ci, U, z, w)


def wall_thickness(ci, U):
    theta, ro, ri = _interp_theta_r(ci, U)
    return ro - ri


def load_contours():
    data = json.load(open(CONTOUR_FILE, encoding="utf-8"))
    out = {}
    for ci in range(1, 5):
        d = data['углы'][str(ci)]
        out[ci] = {int(k): np.asarray(v, float) for k, v in d['polygons_uz'].items()}
    return out


def wall_stl_path(ci):
    return os.path.join(BASE, 'детали_углы', f'стенка_угол_{ci}_вариант{int(VARIANT[ci]):02d}.stl')


def actual_window_loops(ci, simplify=0.02):
    """Реальные контуры окон из STL стенки (без доверия к старым JSON).

    Берём рёбра наружной кожи, лежащие на границе с боковыми поверхностями окон,
    переводим вершины в физическую дугу U и высоту z, замыкаем циклы и отбираем
    контуры окон (площадь ~0.25..0.6 тыс. мм², размеры 15..50 мм).
    Возвращает dict k -> Nx2 (U,z) в порядке исходной нумерации окон (по ближайшему центроиду).
    """
    import trimesh
    from collections import defaultdict
    from shapely.geometry import Polygon
    wall = trimesh.load(wall_stl_path(ci), process=True)
    n = np.asarray(wall.face_normals); c = np.asarray(wall.triangles_center); v = np.asarray(wall.vertices)
    nl = np.linalg.norm(n, axis=1); rc = np.hypot(c[:, 0], c[:, 1])
    er = np.zeros(len(n)); m = rc > 1e-9
    er[m] = (n[m, 0] * c[m, 0] + n[m, 1] * c[m, 1]) / (nl[m] * rc[m])
    outer = (er > 0.5) & (np.abs(n[:, 2]) < 0.5 * nl)
    faces = np.asarray(wall.faces)[outer]
    ec = defaultdict(int)
    for f in faces:
        for a, b in ((f[0], f[1]), (f[1], f[2]), (f[2], f[0])):
            e = (a, b) if a < b else (b, a)
            ec[e] += 1
    bedges = [e for e, cnt in ec.items() if cnt == 1]
    adj = defaultdict(list)
    for a, b in bedges:
        adj[a].append(b); adj[b].append(a)
    p = profiles()[ci]['outer']; c0 = DIAG[ci]
    def toUz(ind):
        q = v[ind]; ang = np.degrees(np.arctan2(q[1], q[0])); rel = wrap_deg(ang - c0)
        return float(np.interp(rel, p['rel'], p['U'])), float(q[2])
    seen = set(); loops = []
    for s in list(adj):
        if s in seen:
            continue
        # обход цикла (все вершины степени 2)
        loop = [s]; seen.add(s)
        prev = None; cur = s
        while True:
            nxts = [y for y in adj[cur] if y != prev]
            if not nxts:
                break
            nxt = nxts[0]
            if nxt == s:
                break
            if nxt in seen:
                break
            loop.append(nxt); seen.add(nxt); prev, cur = cur, nxt
        if len(loop) < 12:
            continue
        arr = np.array([toUz(i) for i in loop])
        # площадь полигона
        area = 0.5 * abs(np.sum(arr[:, 0] * np.roll(arr[:, 1], -1) - np.roll(arr[:, 0], -1) * arr[:, 1]))
        wU = arr[:, 0].max() - arr[:, 0].min(); hZ = arr[:, 1].max() - arr[:, 1].min()
        if 250.0 <= area <= 650.0 and 15.0 <= wU <= 50.0 and 12.0 <= hZ <= 50.0:
            # ориентация CCW и упрощение контура
            P = Polygon(arr)
            if not P.exterior.is_ccw:
                arr = arr[::-1]
            P = Polygon(arr).simplify(simplify, preserve_topology=True)
            if P.geom_type == 'Polygon' and P.area > 250.0:
                coords = np.asarray(P.exterior.coords)[:-1]
                if not Polygon(coords).exterior.is_ccw:
                    coords = coords[::-1]
                loops.append(coords)
    # сопоставить с исходными окнами JSON по ближайшему центроиду
    ref = contours_phys(ci)
    out = {}
    for coords in loops:
        cen = Polygon(coords).centroid
        bestk = min(ref, key=lambda k: Polygon(ref[k]).centroid.distance(cen))
        out[bestk] = coords
    if len(out) != 11:
        raise RuntimeError(f'угол {ci}: извлечено {len(out)} окон вместо 11 (циклов-кандидатов {len(loops)})')
    return out


def contours_phys(ci):
    """Контуры окон в физической координате U (du -> U), z без изменений."""
    raw = load_contours()[ci]
    out = {}
    for k, pts in raw.items():
        U = u_phys_from_cutter(ci, pts[:, 0])
        out[k] = np.c_[U, pts[:, 1]]
    return out


def window_bbox(ci):
    ps = contours_phys(ci)
    allp = np.vstack(list(ps.values()))
    return float(allp[:, 0].min()), float(allp[:, 0].max()), float(allp[:, 1].min()), float(allp[:, 1].max())


def plate_rect(ci):
    u0, u1, z0, z1 = window_bbox(ci)
    return (u0 - PLATE_MARGIN, u1 + PLATE_MARGIN, z0 - PLATE_MARGIN, z1 + PLATE_MARGIN)


if __name__ == '__main__':
    p = profiles()
    for ci in range(1, 5):
        o = p[ci]['outer']
        print(f'угол {ci}: физ. дуга {o["U"].min():.1f}..{o["U"].max():.1f}, r {o["r"].min():.3f}..{o["r"].max():.3f}')
