"""Геометрия панелей для окон угловых деталей (варианты «склеиваемая панель» и «гибкая вставка»)."""
import os, sys, json, math, numpy as np, trimesh
from shapely.geometry import Polygon

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import corner_profile_geom as G

CLEAR = 0.2
SIMPLIFY_CONTOUR = 0.02
SIMPLIFY_PLUG = 0.0015
OVERLAP = 0.01          # перекрытие блока с подложкой для устойчивой булевой операции (в плоской модели)
STEP_U = 1.0            # шаг полос по дуге U для криволинейных сеток, мм
BEND_REFINE_U = 1.2     # шаг дробления рёбер по U перед изгибом эталонной сетки, мм
W_TOTAL = G.PLATE_THICK + G.INSERT_THICK_NOM  # 12,15 мм по нормали (подложка 7,15 + вставка 5)
LED_FILE = os.path.join(G.BASE, "подсветка_led_карманы.json")


_ACTUAL = {}
_RAW = {}
_POCKETS = {}


def led_pockets(ci):
    """Карманы под светодиоды: центр (U,z), точка дна (старая тыльная плоскость) и внутренняя нормаль."""
    if ci not in _POCKETS:
        d = json.load(open(LED_FILE, encoding='utf-8'))
        pk = d['углы'][str(ci)]['карманы']
        _POCKETS[ci] = {int(k): dict(center_uz=tuple(v['center_uz']), center_xyz=tuple(v['center_xyz']),
                                     axis_normal=tuple(v['axis_normal'])) for k, v in pk.items()}
    return _POCKETS[ci]


def _cyl_mesh(radius, height, center, axis, sections=40):
    ax = np.asarray(axis, float); ax /= np.linalg.norm(ax)
    m = trimesh.creation.cylinder(radius=radius, height=height, sections=sections)
    T = trimesh.geometry.align_vectors([0.0, 0.0, 1.0], ax)
    m.apply_transform(T)
    m.apply_translation(center)
    return m


def _cut_pockets_plate(mesh, ci):
    """Вычитает из изогнутой подложки 11 цилиндрических карманов (ось — внутренняя нормаль, дно на старой тыльной плоскости)."""
    pk = led_pockets(ci)
    cyls = []
    for k in sorted(pk):
        p0 = np.asarray(pk[k]['center_xyz'], float); n = np.asarray(pk[k]['axis_normal'], float); n /= np.linalg.norm(n)
        cyls.append(_cyl_mesh(G.LED_HOLE_R, 10.0, p0 + n * 5.0, n))
    res = mesh
    for c in cyls:
        res = trimesh.boolean.difference([res, c], engine='manifold')
    return res


def _cut_pockets_flat(base, ci, Uc, zc):
    """Вычитает из плоской подложки (координаты печати) 11 вертикальных цилиндрических карманов глубиной LED_DEPTH."""
    pk = led_pockets(ci)
    h = G.LED_DEPTH + 1.0
    cz = (G.LED_DEPTH - 1.0) / 2.0  # цилиндр от z=-1 до z=LED_DEPTH
    cyls = []
    for k in sorted(pk):
        cx, czz = pk[k]['center_uz']
        cyls.append(_cyl_mesh(G.LED_HOLE_R, h, [cx - Uc, czz - zc, cz], [0.0, 0.0, 1.0]))
    res = base
    for c in cyls:
        res = trimesh.boolean.difference([res, c], engine='manifold')
    return res


def actual_contours(ci):
    if ci not in _ACTUAL:
        _ACTUAL[ci] = G.actual_window_loops(ci)
    return _ACTUAL[ci]


def raw_contours(ci):
    """Неупрощённые фактические контуры окон из STL стенки — эталон для зазора."""
    if ci not in _RAW:
        _RAW[ci] = G.actual_window_loops(ci, simplify=0.0)
    return _RAW[ci]


def offset_window(ci, k, clear=CLEAR):
    """Контур окна в физической дуге U по фактическому STL стенки; контур вставки — внутрь на clear мм.

    Смещение подбирается так, чтобы минимальный зазор до фактического контура окна был ровно clear
    во всех точках (упрощение контура вставки 0,0015 мм компенсируется калибровкой смещения).
    Возвращает (coords_plug, poly_window, poly_plug, min_gap).
    """
    pts = raw_contours(ci)[k]
    if np.linalg.norm(pts[0] - pts[-1]) < 1e-9:
        pts = pts[:-1]
    P = Polygon(pts)
    if not P.is_valid:
        P = P.buffer(0)
    c = clear
    Q = None
    gap = 0.0
    for _ in range(8):
        Q = P.buffer(-c, join_style=1).simplify(SIMPLIFY_PLUG, preserve_topology=True)
        if Q.geom_type != 'Polygon':
            Q = max(Q.geoms, key=lambda g: g.area)
        gap = float(P.boundary.distance(Q.boundary))
        if abs(gap - clear) <= 1e-5:
            break
        c += (clear - gap)
    coords = np.asarray(Q.exterior.coords)[:-1]
    area_signed = 0.5 * np.sum(coords[:, 0] * np.roll(coords[:, 1], -1) - np.roll(coords[:, 0], -1) * coords[:, 1])
    if area_signed < 0:
        coords = coords[::-1]
    min_gap = float(P.boundary.distance(Q.boundary))
    return coords, P, Q, min_gap


def cap_columns(P, step=STEP_U):
    """Колонки вертикальных сечений выпуклого x-монотонного полигона (в координатах U,z)."""
    P = np.asarray(P, float); n = len(P)
    xs_unique = np.unique(np.round(P[:, 0], 6))
    xs_grid = np.arange(P[:, 0].min(), P[:, 0].max() + step * 0.5, step)
    xs = np.unique(np.round(np.r_[xs_unique, xs_grid], 6))
    cols = []
    for x in xs:
        if x < P[:, 0].min() - 1e-9 or x > P[:, 0].max() + 1e-9:
            continue
        zs = []
        for i in range(n):
            a = P[i]; b = P[(i + 1) % n]
            x0, x1 = a[0], b[0]; z0, z1 = a[1], b[1]
            if abs(x1 - x0) < 1e-12:
                if abs(x - x0) < 1e-7:
                    zs.extend([z0, z1])
            else:
                lo, hi = min(x0, x1), max(x0, x1)
                if lo - 1e-9 <= x <= hi + 1e-9:
                    t = (x - x0) / (x1 - x0)
                    if -1e-7 <= t <= 1 + 1e-7:
                        zs.append(z0 + t * (z1 - z0))
        if not zs:
            continue
        zlo, zhi = min(zs), max(zs)
        if zhi - zlo < 1e-4:
            z = 0.5 * (zlo + zhi)
            cols.append(dict(x=x, zlo=z, zhi=z, single=True))
        else:
            cols.append(dict(x=x, zlo=zlo, zhi=zhi, single=False))
    out = []
    for c in cols:
        if out and abs(c['x'] - out[-1]['x']) < 1e-5:
            if c['single'] and out[-1]['single']:
                continue
            zlo = min(c['zlo'], out[-1]['zlo']); zhi = max(c['zhi'], out[-1]['zhi'])
            out[-1] = dict(x=0.5 * (c['x'] + out[-1]['x']), zlo=zlo, zhi=zhi, single=False)
        else:
            out.append(c)
    return out


def strip_mesh(P):
    """Полосовая триангуляция выпуклого x-монотонного полигона по U (точное следование кривизне)."""
    cols = cap_columns(P)
    V = []; col_idx = []
    for c in cols:
        if c['single']:
            i = len(V); V.append((c['x'], c['zlo'])); col_idx.append((i, i))
        else:
            i0 = len(V); V.append((c['x'], c['zlo']))
            i1 = len(V); V.append((c['x'], c['zhi']))
            col_idx.append((i0, i1))
    tris = []
    for k in range(len(cols) - 1):
        (lo0, hi0) = col_idx[k]; (lo1, hi1) = col_idx[k + 1]
        s0 = (lo0 == hi0); s1 = (lo1 == hi1)
        if s0 and s1:
            continue
        if s0:
            tris.append((lo0, lo1, hi1))
        elif s1:
            tris.append((lo0, lo1, hi0))
        else:
            tris.append((lo0, lo1, hi1))
            tris.append((lo0, hi1, hi0))
    out = []
    for a, b, c in tris:
        pa, pb, pc = V[a], V[b], V[c]
        cr = (pb[0] - pa[0]) * (pc[1] - pa[1]) - (pb[1] - pa[1]) * (pc[0] - pa[0])
        if abs(cr) < 1e-9:
            continue
        out.append((a, b, c) if cr > 0 else (a, c, b))
    lower = [lo for lo, hi in col_idx]
    upper = [hi for lo, hi in col_idx]
    boundary = lower + upper[::-1]
    b2 = []
    for i in boundary:
        if not b2 or b2[-1] != i:
            b2.append(i)
    if len(b2) > 1 and b2[0] == b2[-1]:
        b2.pop()
    return np.asarray(V, float), np.asarray(out, dtype=np.int64), np.asarray(b2, dtype=np.int64)


def make_solid_mesh(Vtop, Vbot, tris, boundary):
    nv = len(Vtop)
    V = np.vstack([Vtop, Vbot]); F = []
    for a, b, c in tris:
        F.append([a, b, c]); F.append([nv + c, nv + b, nv + a])
    nb = len(boundary)
    for k in range(nb):
        a = int(boundary[k]); b = int(boundary[(k + 1) % nb])
        F.append([a, b, nv + b]); F.append([a, nv + b, nv + a])
    m = trimesh.Trimesh(vertices=V, faces=np.asarray(F, dtype=np.int64), process=True)
    trimesh.repair.fix_normals(m)
    if m.volume < 0:
        m.invert()
    return m


def mesh_insert_curved(ci, coords_plug, step=STEP_U):
    """Изогнутая вставка окна: наружная кожа (w=8 -> r_outer), внутренняя (w=3 -> r_inner)."""
    V2, tris, bd = strip_mesh(coords_plug)
    U = V2[:, 0]; z = V2[:, 1]
    Vo, _, _, _ = G.bend_map(ci, U, z, np.full(len(U), W_TOTAL))
    Vi, _, _, _ = G.bend_map(ci, U, z, np.full(len(U), G.PLATE_THICK))
    return make_solid_mesh(Vo, Vi, tris, bd)


def mesh_plate_curved(ci, rect, step=STEP_U):
    """Изогнутая подложка 7,15 мм: наружная грань по внутренней коже (w=PLATE_THICK), тыльная w=0, 11 цилиндрических карманов."""
    u0, u1, z0, z1 = rect
    nu = int(math.ceil((u1 - u0) / step))
    us = np.linspace(u0, u1, nu + 1); zs = np.array([z0, z1])
    U = np.repeat(us, 2); z = np.tile(zs, nu + 1); n = (nu + 1) * 2
    Vo, _, _, _ = G.bend_map(ci, U, z, np.full(n, G.PLATE_THICK))
    Vi, _, _, _ = G.bend_map(ci, U, z, np.zeros(n))
    V = np.vstack([Vo, Vi])
    def oi(i, j): return 2 * i + j
    def ii(i, j): return n + 2 * i + j
    F = []
    for i in range(nu):
        F.append([oi(i, 0), oi(i + 1, 0), oi(i + 1, 1)]); F.append([oi(i, 0), oi(i + 1, 1), oi(i, 1)])
        F.append([ii(i, 0), ii(i + 1, 1), ii(i + 1, 0)]); F.append([ii(i, 0), ii(i, 1), ii(i + 1, 1)])
        F.append([oi(i, 1), oi(i + 1, 1), ii(i + 1, 1)]); F.append([oi(i, 1), ii(i + 1, 1), ii(i, 1)])
        F.append([oi(i, 0), ii(i + 1, 0), oi(i + 1, 0)]); F.append([oi(i, 0), ii(i, 0), ii(i + 1, 0)])
    F.append([oi(0, 0), oi(0, 1), ii(0, 1)]); F.append([oi(0, 0), ii(0, 1), ii(0, 0)])
    F.append([oi(nu, 0), ii(nu, 1), oi(nu, 1)]); F.append([oi(nu, 0), ii(nu, 0), ii(nu, 1)])
    m = trimesh.Trimesh(vertices=V, faces=np.asarray(F, dtype=np.int64), process=True)
    trimesh.repair.fix_normals(m)
    if m.volume < 0:
        m.invert()
    return _cut_pockets_plate(m, ci)


def mesh_box_flat(rect, Uc, zc, w0=0.0, w1=G.PLATE_THICK, step=STEP_U):
    """Плоская подложка в координатах печати: X=U−Uc, Y=z−zc, Z=w (0 — тыльная, 3 — плоскость вставок)."""
    u0, u1, z0, z1 = rect
    nu = int(math.ceil((u1 - u0) / step))
    us = np.linspace(u0, u1, nu + 1)
    n = (nu + 1) * 4
    V = np.zeros((n, 3))
    def idx(i, j, wl): return (i * 2 + j) * 2 + wl
    for i, u in enumerate(us):
        for j, z in enumerate([z0, z1]):
            for wl, w in enumerate([w0, w1]):
                V[idx(i, j, wl)] = [u - Uc, z - zc, w]
    F = []
    for i in range(nu):
        a = idx(i, 0, 1); b = idx(i + 1, 0, 1); c = idx(i + 1, 1, 1); d = idx(i, 1, 1); F += [[a, b, c], [a, c, d]]
        a = idx(i, 0, 0); b = idx(i + 1, 1, 0); c = idx(i + 1, 0, 0); d = idx(i, 1, 0); F += [[a, b, c], [a, d, b]]
        a = idx(i, 1, 0); b = idx(i + 1, 1, 0); c = idx(i + 1, 1, 1); d = idx(i, 1, 1); F += [[a, b, c], [a, c, d]]
        a = idx(i, 0, 0); b = idx(i, 0, 1); c = idx(i + 1, 0, 1); d = idx(i + 1, 0, 0); F += [[a, b, c], [a, c, d]]
    for i in [0, nu]:
        a = idx(i, 0, 0); b = idx(i, 1, 0); c = idx(i, 1, 1); d = idx(i, 0, 1); F += [[a, b, c], [a, c, d]]
    m = trimesh.Trimesh(vertices=V, faces=np.asarray(F, dtype=np.int64), process=True)
    trimesh.repair.fix_normals(m)
    if m.volume < 0:
        m.invert()
    return m


def mesh_block_flat(coords_plug, Uc, zc, w0=G.PLATE_THICK - OVERLAP, w1=W_TOTAL):
    """Плоская вставка окна в координатах печати: от w=3−0.01 до w=8 (над подложкой 5 мм)."""
    V2, tris, bd = strip_mesh(coords_plug)
    U = V2[:, 0]; z = V2[:, 1]
    Vtop = np.c_[U - Uc, z - zc, np.full(len(U), w1)]
    Vbot = np.c_[U - Uc, z - zc, np.full(len(U), w0)]
    return make_solid_mesh(Vtop, Vbot, tris, bd)


def refine_u(mesh, max_du=BEND_REFINE_U):
    """Дробит рёбра с шагом по U больше max_du (Z и rdepth масштабируются, чтобы их не дробить)."""
    V = mesh.vertices.copy(); F = mesh.faces.copy()
    Vsc = np.c_[V[:, 0], V[:, 1] * 1e-3, V[:, 2] * 1e-3]
    Vs, Fs = trimesh.remesh.subdivide_to_size(Vsc, F, max_edge=max_du, max_iter=20)
    V2 = np.c_[Vs[:, 0], Vs[:, 1] * 1e3, Vs[:, 2] * 1e3]
    return V2, Fs


def window_bbox_actual(ci):
    allp = np.vstack(list(actual_contours(ci).values()))
    return float(allp[:, 0].min()), float(allp[:, 0].max()), float(allp[:, 1].min()), float(allp[:, 1].max())


def plate_rect_actual(ci):
    u0, u1, z0, z1 = window_bbox_actual(ci)
    return (u0 - G.PLATE_MARGIN, u1 + G.PLATE_MARGIN, z0 - G.PLATE_MARGIN, z1 + G.PLATE_MARGIN)


def build_corner(ci):
    rect = plate_rect_actual(ci)
    u0, u1, z0, z1 = rect
    Uc = 0.5 * (u0 + u1); zc = 0.5 * (z0 + z1)
    plug_coords = {}; plug_info = {}
    for k in range(1, 12):
        coords, P, Q, gap = offset_window(ci, k)
        plug_coords[k] = coords
        plug_info[k] = dict(area_window_u2=float(P.area), area_plug_u2=float(Q.area), min_gap_u_mm=float(gap))
    plate = mesh_plate_curved(ci, rect)
    inserts = {k: mesh_insert_curved(ci, p) for k, p in plug_coords.items()}
    box = _cut_pockets_flat(mesh_box_flat(rect, Uc, zc), ci, Uc, zc)
    blocks = [mesh_block_flat(p, Uc, zc) for p, k in [(plug_coords[k], k) for k in range(1, 12)]]
    tpu_flat = trimesh.boolean.union([box] + blocks, engine='manifold')
    Vref, Fref = refine_u(tpu_flat, BEND_REFINE_U)
    U = Vref[:, 0] + Uc; z = Vref[:, 1] + zc; w = Vref[:, 2]
    V3, _, _, _ = G.bend_map(ci, U, z, w)
    bent = trimesh.Trimesh(vertices=V3, faces=Fref.copy(), process=True)
    trimesh.repair.fix_normals(bent)
    if bent.volume < 0:
        bent.invert()
    return dict(plate=plate, inserts=inserts, tpu_flat=tpu_flat, bent=bent, plug_coords=plug_coords,
                plug_info=plug_info, rect=rect, Uc=Uc, zc=zc)


def local_frame(ci, U):
    """Локальный ортонормированный базис поверхности в точке U: касательная t (по U), вертикаль k, наружная нормаль n."""
    h = 0.05
    def p3(u):
        th, ro, ri = G._interp_theta_r(ci, np.array([u]))
        th = th[0]
        return np.array([ro[0] * np.cos(th), ro[0] * np.sin(th), 0.0])
    t = p3(U + h) - p3(U - h); t /= np.linalg.norm(t)
    k = np.array([0.0, 0.0, 1.0])
    n = np.cross(t, k)
    n /= np.linalg.norm(n)
    return t, n


def print_transform_insert(mesh, ci, coords_plug):
    """Печатная ориентация вставки: наружная кожа вверх, внутренняя вниз (дуга — свод над постелью).

    Локальная норма наружной кожи в центре окна — вертикаль печати Z; касательная по U и вертикаль сборки — X,Y.
    Возвращает (mesh_print, frame_info).
    """
    P = Polygon(coords_plug)
    c = P.centroid
    Uc, zc = float(c.x), float(c.y)
    t, n = local_frame(ci, Uc)
    th, ro, ri = G._interp_theta_r(ci, np.array([Uc]))
    th = th[0]
    p0 = np.array([ri[0] * np.cos(th), ri[0] * np.sin(th), zc])
    V = mesh.vertices - p0
    X = V @ t; Y = V[:, 2]  # (p-p0)·k = z-zc
    Z = V @ n
    Z = Z - Z.min(); X = X - 0.5 * (X.min() + X.max()); Y = Y - 0.5 * (Y.min() + Y.max())
    # правая тройка: X=t, Y=k, Z=n (t x k = n)
    Pnew = np.c_[X, Y, Z]
    m = trimesh.Trimesh(vertices=Pnew, faces=mesh.faces.copy(), process=True)
    trimesh.repair.fix_normals(m)
    if m.volume < 0:
        m.invert()
    return m, dict(center_u=Uc, center_z=zc, tangent=t.tolist(), normal=n.tolist())
