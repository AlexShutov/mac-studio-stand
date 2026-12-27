# -*- coding: utf-8 -*-
"""Пример держателя светодиодов для угла 1 (папка «крепление led пример»).

Строит:
  - плоскую печатную деталь держателя TPU (11 стаканов Ø10/Ø13, стенка 1,5 мм, глубина 4,15 мм,
    полотно 0,6 мм, открытые каналы 5,0/3,0 со стенками 1,0×1,3 мм, открытый вырез в стакане под провода,
    4 центровочных отверстия Ø1,8 на каждый третий стакан — окна 1, 4, 7, 10);
  - изогнутый эталон держателя в координатах сборки;
  - подложку угла 3,00 мм (как до карманов) с четырьмя центровочными отверстиями Ø1,8;
  - эталонную сборку угла: стенка угла 1 + 11 вставок окон + подложка 3 мм + держатель + штифты Ø1,75.
Не меняет существующие папки углов и сборки.
"""
import os, sys, json, math, time, shutil
import numpy as np
import trimesh
from shapely.geometry import Point, LineString, Polygon
from shapely.ops import unary_union

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.dirname(HERE)
PARTS = os.path.dirname(OUT)                       # ...\угловые части
SCRIPTS = os.path.join(PARTS, 'расчет', 'скрипты')
sys.path.insert(0, SCRIPTS)
import corner_profile_geom as G

CI = 1
PLATE_BASE = 3.0
INSERT_T = 5.0
WALL_T = 5.0

# стаканы и каналы (канал — открытая сверху П-образная ванна по эскизу 26.12.2026)
CUP_IN_D = 10.0
CUP_OUT_D = 13.0
CUP_WALL = 1.5
CUP_R_IN = CUP_IN_D / 2.0          # 5,0
CUP_R_OUT = CUP_OUT_D / 2.0        # 6,5
CUP_H = 4.15                       # глубина стакана от плоскости склейки (плата 3,15 + 1 мм)
WEB_T = 0.6                        # толщина полотна-подложки (по эскизу 0,6 мм)
FLANGE_R = 8.0                     # фланец вокруг стакана (1,5 мм за наружной стенкой)
CH_OUT_HALF = 2.5                  # наружная полуширина канала (наружная ширина 5,0 мм по эскизу)
CH_IN_HALF = 1.5                   # внутренняя полуширина канала (просвет 3,0 мм по эскизу)
CH_WALL = CH_OUT_HALF - CH_IN_HALF # 1,0 мм стенка канала (по эскизу)
CH_WALL_H = 1.3                    # высота боковых стенок канала над полотном (по пропорции эскиза; в эскизе не подписана)
CH_TOP = WEB_T + CH_WALL_H         # 1,9 мм от плоскости склейки — верх стенок канала (крыши нет)
CH_Z0 = 0.30                       # начало наружного тела стенок каналов (перекрытие с полотном)
CAV_Z0 = 0.599                     # низ ванны канала (дно — полотно 0,6 мм)
SLOT_TOP = 4.60                    # верх окна в стенке стакана — открытый вырез до верха стакана (4,15+запас), без нависающей перемычки
STRIP_HALF = 3.5                   # полуширина полотна-перемычки (ширина 7,0; запас 1,0 мм за стенкой канала)
EAR_R = 8.9                        # расстояние от центра стакана до центровочного отверстия
EAR_PAD_R = 2.4                    # радиус площадки-уха
HOLE_D = 1.8                       # отверстие в полотне держателя под шпонку: Ø1,75 (пруток филамента) + зазор 0,05 = 1,8 мм суммарно
HOLE_R = HOLE_D / 2.0
BACKING_HOLE_D = 2.0               # отверстие в подложке 3 мм (печать стоя): Ø2,0 — чтобы не было нависаний при печати
BACKING_HOLE_R = BACKING_HOLE_D / 2.0
PIN_D = 1.75
STUB_LEN = 14.0                    # внешние ввод/вывод канала (открытый торец)
R_PORT = CUP_R_OUT                 # канал выходит перпендикулярно из стенки стакана (r=6,5)

BEZ_N = 70
REFINE_DU = 1.2

CHAIN = dict(
    order=[10, 9, 11, 4, 3, 1, 5, 2, 8, 7, 6],
    phi_deg=[155.6, 178.9, 171.5, 132.7, 87.1, 4.5, 299.7, 238.9, 351.1, 41.6, 52.5],
    # центровочные отверстия на каждый третий стакан: окна 1, 4, 7, 10 (4 ушка); направления ушек свободны от портов и трасс
    ear_deg={1: 90.0, 4: 222.0, 7: 131.0, 10: 80.0},
)


def bend3(ci, U, z, w):
    """Отображение развёртки (U,z,w) в сборку для подложки 3,00 мм.
    w=0 — тыльная сторона подложки (r_inner−3S); w=3 — контакт с вставками (r_inner);
    w=8 — наружная кожа вставок; для держателя w=−h (h — высота печати от плоскости склейки)."""
    U = np.asarray(U, float); z = np.asarray(z, float); w = np.asarray(w, float)
    theta, ro, ri = G._interp_theta_r(ci, U)
    S = (ro - ri) / INSERT_T
    rad = ri + (w - PLATE_BASE) * S
    return np.stack([rad * np.cos(theta), rad * np.sin(theta), z], axis=-1)


def load_pockets():
    d = json.load(open(os.path.join(G.BASE, 'подсветка_led_карманы.json'), encoding='utf-8'))
    pk = d['углы'][str(CI)]['карманы']
    return {int(k): np.array(v['center_uz'], float) for k, v in pk.items()}


def load_rect():
    ct = json.load(open(os.path.join(G.BASE, 'контуры_панелей_углов.json'), encoding='utf-8'))
    return tuple(ct[str(CI)]['подложка'])


def extrude(poly, z0, z1):
    if not poly.is_valid:
        poly = poly.buffer(0)
    m = trimesh.creation.extrude_polygon(poly, height=float(z1 - z0))
    m.apply_translation([0, 0, z0])
    m.process(validate=True)
    return m


def cyl(radius, height, center, axis=None, sections=96):
    m = trimesh.creation.cylinder(radius=radius, height=height, sections=sections)
    if axis is not None:
        ax = np.asarray(axis, float); ax = ax / np.linalg.norm(ax)
        m.apply_transform(trimesh.geometry.align_vectors([0.0, 0.0, 1.0], ax))
    m.apply_translation(center)
    return m


def build_paths(P, dat):
    order = dat['order']; phi = [math.radians(a) for a in dat['phi_deg']]
    d = [np.array([math.cos(a), math.sin(a)]) for a in phi]
    paths = []
    for e in range(len(order) - 1):
        i = order[e]; j = order[e + 1]
        Pi = P[i]; Pj = P[j]
        A = Pi + R_PORT * d[e]; B = Pj - R_PORT * d[e + 1]
        dist = np.linalg.norm(B - A); Lc = 0.4 * dist
        tt = np.linspace(0, 1, BEZ_N)[:, None]
        C = (1 - tt) ** 3 * A + 3 * (1 - tt) ** 2 * tt * (A + Lc * d[e]) + 3 * (1 - tt) * tt ** 2 * (B - Lc * d[e + 1]) + tt ** 3 * B
        pre = np.linspace(Pi, A, 7)[:-1]; post = np.linspace(B, Pj, 8)[1:]
        paths.append(dict(kind='link', a=i, b=j, pts=np.vstack([pre, C, post]), curve=C))
    dir_in = -d[0]; dir_out = d[-1]
    for cup, dirn, typ in [(order[0], dir_in, 'in'), (order[-1], dir_out, 'out')]:
        end = P[cup] + STUB_LEN * dirn
        pts = np.linspace(P[cup], end, 24)
        pts_ext = np.linspace(P[cup], P[cup] + (STUB_LEN + 3.5) * dirn, 28)
        paths.append(dict(kind='stub_' + typ, cup=cup, pts=pts, pts_ext=pts_ext, dir=dirn))
    return paths, d


def build_holder_flat(P, rect, paths, hole_centers):
    parts2d = [Point(P[k]).buffer(FLANGE_R, resolution=32) for k in range(1, 12)]
    for pa in paths:
        parts2d.append(LineString(pa['pts']).buffer(STRIP_HALF, cap_style='round', join_style='round', resolution=8))
    for hc in hole_centers.values():
        parts2d.append(Point(hc).buffer(EAR_PAD_R, resolution=24))
    web_poly = unary_union(parts2d).buffer(0)
    # полотно не должно выходить за контур подложки 3 мм (запас 0,2 мм от края)
    u0, u1, z0, z1 = rect; eps = 0.2
    rect_poly = Polygon([(u0 + eps, z0 + eps), (u1 - eps, z0 + eps), (u1 - eps, z1 - eps), (u0 + eps, z1 - eps)])
    web_poly = web_poly.intersection(rect_poly).simplify(0.02, preserve_topology=True)

    web = extrude(web_poly, 0.0, WEB_T)
    solids = [web]
    for k in range(1, 12):
        solids.append(cyl(CUP_R_OUT, CUP_H, [P[k][0], P[k][1], CUP_H / 2.0], sections=96))
    # стенки канала: наружная ванна шириной 5,0 от Z=CH_Z0 до CH_TOP; крыши нет (открытый сверху канал)
    for pa in paths:
        poly = LineString(pa['pts']).buffer(CH_OUT_HALF, cap_style='round', join_style='round', resolution=8).simplify(0.01, preserve_topology=True)
        solids.append(extrude(poly, CH_Z0, CH_TOP))
    solid = trimesh.boolean.union(solids, engine='manifold')

    for k in range(1, 12):
        bore = cyl(CUP_R_IN, 12.0, [P[k][0], P[k][1], 4.0], sections=96)
        solid = trimesh.boolean.difference([solid, bore], engine='manifold')
    # просвет ванны: внутренняя область шириной 3,0 от низа ванны до верха стакана (открытый вырез без перемычки)
    for pa in paths:
        pts = pa.get('pts_ext', pa['pts'])
        poly = LineString(pts).buffer(CH_IN_HALF, cap_style='round', join_style='round', resolution=8).simplify(0.01, preserve_topology=True)
        cav = extrude(poly, CAV_Z0, SLOT_TOP)
        solid = trimesh.boolean.difference([solid, cav], engine='manifold')
    for hc in hole_centers.values():
        hole = cyl(HOLE_R, 4.0, [hc[0], hc[1], 0.0], sections=32)
        solid = trimesh.boolean.difference([solid, hole], engine='manifold')
    solid.process(validate=True)
    return solid, web_poly


def refine_for_bend(mesh, max_du=REFINE_DU):
    V = np.asarray(mesh.vertices, float).copy(); F = np.asarray(mesh.faces, np.int64)
    Vsc = np.c_[V[:, 0], V[:, 1] * 1e-3, V[:, 2] * 1e-3]
    Vs, Fs = trimesh.remesh.subdivide_to_size(Vsc, F, max_edge=float(max_du), max_iter=30)
    V2 = np.c_[Vs[:, 0], Vs[:, 1] * 1e3, Vs[:, 2] * 1e3]
    m = trimesh.Trimesh(vertices=V2, faces=Fs, process=True)
    trimesh.repair.fix_normals(m)
    return m


def bend_mesh_holder(ci, mesh_flat_raw):
    m = refine_for_bend(mesh_flat_raw)
    V = np.asarray(m.vertices, float)
    U = V[:, 0]; z = V[:, 1]; h = V[:, 2]
    xyz = bend3(ci, U, z, -h)
    mb = trimesh.Trimesh(vertices=xyz, faces=np.asarray(m.faces), process=True)
    trimesh.repair.fix_normals(mb)
    if mb.volume < 0:
        mb.invert()
    return mb


def build_backing_3mm(ci, rect):
    u0, u1, z0, z1 = rect
    step = 1.0
    nu = int(math.ceil((u1 - u0) / step))
    us = np.linspace(u0, u1, nu + 1); zs = np.array([z0, z1])
    U = np.repeat(us, 2); z = np.tile(zs, nu + 1); n = (nu + 1) * 2
    Vo = bend3(ci, U, z, np.full(n, PLATE_BASE))
    Vi = bend3(ci, U, z, np.zeros(n))
    V = np.vstack([Vo, Vi])
    def oi(i, j): return 2 * i + j
    def ii(i, j): return n + 2 * i + j
    F = []
    for i in range(nu):
        F += [[oi(i, 0), oi(i + 1, 0), oi(i + 1, 1)], [oi(i, 0), oi(i + 1, 1), oi(i, 1)]]
        F += [[ii(i, 0), ii(i + 1, 1), ii(i + 1, 0)], [ii(i, 0), ii(i, 1), ii(i + 1, 1)]]
        F += [[oi(i, 1), oi(i + 1, 1), ii(i + 1, 1)], [oi(i, 1), ii(i + 1, 1), ii(i, 1)]]
        F += [[oi(i, 0), ii(i + 1, 0), oi(i + 1, 0)], [oi(i, 0), ii(i, 0), ii(i + 1, 0)]]
    F += [[oi(0, 0), oi(0, 1), ii(0, 1)], [oi(0, 0), ii(0, 1), ii(0, 0)]]
    F += [[oi(nu, 0), ii(nu, 1), oi(nu, 1)], [oi(nu, 0), ii(nu, 0), ii(nu, 1)]]
    m = trimesh.Trimesh(vertices=V, faces=np.asarray(F, np.int64), process=True)
    trimesh.repair.fix_normals(m)
    if m.volume < 0:
        m.invert()
    return m


def radial_axis(ci, U):
    theta, ro, ri = G._interp_theta_r(ci, np.array([U]))
    a = float(theta[0])
    return np.array([math.cos(a), math.sin(a), 0.0])


def subtract_backing_holes(ci, backing, hole_centers):
    res = backing
    for hc in hole_centers.values():
        U_h, z_h = float(hc[0]), float(hc[1])
        ax = radial_axis(ci, U_h)
        # середина толщины подложки w=1.5 (между тыльной w=0 и контактной w=3)
        p = bend3(ci, np.array([U_h]), np.array([z_h]), np.array([PLATE_BASE * 0.5]))[0]
        hole = cyl(BACKING_HOLE_R, 9.0, p, axis=ax, sections=48)
        res = trimesh.boolean.difference([res, hole], engine='manifold')
    res.process(validate=True)
    return res


def pin_mesh(ci, hc, length=PLATE_BASE + WEB_T, n=24):
    U_h, z_h = float(hc[0]), float(hc[1]); ax = radial_axis(ci, U_h)
    # спан от w=-WEB_T (верх полотна) до w=+PLATE_BASE (тыльная сторона подложки, вся глубина отверстия)
    p = bend3(ci, np.array([U_h]), np.array([z_h]), np.array([(PLATE_BASE - WEB_T) * 0.5]))[0]
    return cyl(PIN_D / 2.0, length, p, axis=ax, sections=n)


def centered_print(mesh):
    m = mesh.copy()
    lo, hi = m.bounds
    m.apply_translation([-0.5 * (lo[0] + hi[0]), -0.5 * (lo[1] + hi[1]), -lo[2]])
    return m


def main():
    t0 = time.time()
    P = load_pockets(); rect = load_rect()
    order = CHAIN['order']; phi_deg = CHAIN['phi_deg']
    paths, d = build_paths(P, CHAIN)
    hole_centers = {}
    for cup, deg in CHAIN['ear_deg'].items():
        a = math.radians(deg)
        hole_centers[cup] = P[cup] + EAR_R * np.array([math.cos(a), math.sin(a)])

    print('1) плоский держатель...')
    flat_raw, web_poly = build_holder_flat(P, rect, paths, hole_centers)
    print('   watertight', flat_raw.is_watertight, 'vol %.1f' % flat_raw.volume, 'faces', len(flat_raw.faces))
    print('   bounds', flat_raw.bounds)

    print('2) изогнутый эталон...')
    bent = bend_mesh_holder(CI, flat_raw)
    print('   watertight', bent.is_watertight, 'vol %.1f' % bent.volume, 'faces', len(bent.faces), 'time %.1f' % (time.time() - t0))
    print('   bounds', bent.bounds)

    print('3) подложка 3 мм...')
    backing = build_backing_3mm(CI, rect)
    print('   без отверстий vol %.1f' % backing.volume, 'faces', len(backing.faces))
    backing = subtract_backing_holes(CI, backing, hole_centers)
    print('   watertight', backing.is_watertight, 'vol %.1f' % backing.volume, 'faces', len(backing.faces))

    # STL файлы
    flat_print = centered_print(flat_raw)
    flat_print.export(os.path.join(OUT, 'держатель_led_угол_1_плоская.stl'))
    bent.export(os.path.join(OUT, 'держатель_led_угол_1_изогнутая.stl'))
    centered_print(backing).export(os.path.join(OUT, 'подложка_угол_1_3мм.stl'))
    backing.export(os.path.join(OUT, 'подложка_угол_1_3мм_в_сборе.stl'))

    # сборка: стенка + вставки + подложка + держатель + штифты
    print('4) сборка...')
    wall = trimesh.load(G.wall_stl_path(CI), process=True)
    # вставки в координатах сборки (в папке панели лежат плоские печатные STL; собираем изогнутые эталоны заново)
    import corner_panels_geom as CP
    inserts = []
    for k in range(1, 12):
        coords_plug, _, _, _ = CP.offset_window(CI, k)
        inserts.append(CP.mesh_insert_curved(CI, coords_plug))
    pins = [pin_mesh(CI, hc) for hc in hole_centers.values()]
    asm = trimesh.util.concatenate([wall, backing, bent] + inserts + pins)
    asm.export(os.path.join(OUT, 'сборка_угол_1.stl'))

    # проверки
    def inter_vol(a, b):
        try:
            m = trimesh.boolean.intersection([a, b], engine='manifold')
            return float(m.volume) if len(m.faces) else 0.0
        except Exception as e:
            return -1.0
    checks = {}
    checks['держатель_плоский_водонепроницаемый'] = bool(flat_raw.is_watertight)
    checks['держатель_изогнутый_водонепроницаемый'] = bool(bent.is_watertight)
    checks['подложка_водонепроницаемая'] = bool(backing.is_watertight)
    checks['держатель_изогнутый_пересечение_с_подложкой_мм3'] = round(inter_vol(bent, backing), 4)
    checks['держатель_изогнутый_пересечение_со_стенкой_мм3'] = round(inter_vol(bent, wall), 4)
    checks['подложка_пересечение_со_стенкой_мм3'] = round(inter_vol(backing, wall), 4)
    checks['подложка_пересечение_со_вставками_мм3'] = round(sum(inter_vol(backing, ins) for ins in inserts), 4)
    checks['держатель_пересечение_со_вставками_мм3'] = round(sum(inter_vol(bent, ins) for ins in inserts), 4)

    # центры отверстий в сборке и в плоской развёртке
    holes = {}
    for cup, hc in hole_centers.items():
        holes[str(cup)] = dict(center_uz=[round(float(hc[0]), 3), round(float(hc[1]), 3)],
                               ear_deg=CHAIN['ear_deg'][cup])
    chain = []
    for pos, cup in enumerate(order):
        chain.append(dict(pos=pos + 1, led=cup, center_uz=[round(float(P[cup][0]), 3), round(float(P[cup][1]), 3)],
                          axis_out_deg=phi_deg[pos], port_in_deg=round((phi_deg[pos] + 180.0) % 360.0, 1),
                          port_out_deg=phi_deg[pos]))
    total_inner_len = sum(float(np.sum(np.linalg.norm(np.diff(pa['pts'], axis=0), axis=1))) for pa in paths)
    params = dict(
        угол=CI, папка='крепление led пример', статус='пример для проверки (один угол; остальные углы и сборки не менялись)',
        светодиод=dict(замер_калипером_мм=[10.11, 3.15], номинал_по_заданию_мм=dict(диаметр=10.0, высота=3.15),
                       подвод_проводов='3 провода AWG30 входят с одной стороны платы (5V/DIN/GND), выходят с противоположной (5V/DOUT/GND)',
                       посадка='стакан Ø10,0 внутренний — упругая посадка TPU на плату 10,11 мм; при необходимости рассверлить/подогреть'),
        стаканы=dict(шт=11, внутренний_мм=CUP_IN_D, наружный_мм=CUP_OUT_D, стенка_мм=CUP_WALL, глубина_мм=CUP_H,
                     материал='TPU 95A (гибкий), печать плоско'),
        полотно_и_каналы=dict(толщина_полотна_мм=WEB_T, ширина_полотна_перемычки_мм=2 * STRIP_HALF,
                              фланец_вокруг_стакана_радиус_мм=FLANGE_R,
                              канал_форма='открытая сверху П-образная ванна по эскизу 26.12.2026: две боковые стенки 1,0 мм на полотне 0,6 мм, крыши нет; провода укладываются сверху',
                              канал_наружная_ширина_мм=2 * CH_OUT_HALF, канал_просвет_мм=[2 * CH_IN_HALF, CH_WALL_H],
                              стенка_канала_мм=round(CH_WALL, 2), высота_стенки_канала_мм=CH_WALL_H,
                              крыша_канала='нет (открытый канал)',
                              окно_в_стенке_стакана_под_провода='открытый сверху вырез без нависающей перемычки: ширина 3,0 мм, от полотна 0,6 до верха стакана 4,15 мм',
                              окно_в_стенке_стакана_ширина_мм=2 * CH_IN_HALF, окно_в_стенке_стакана_верх_мм=CUP_H,
                              верх_стенок_канала_от_плоскости_склейки_мм=round(CH_TOP, 2), пол_канала_от_плоскости_склейки_мм=WEB_T,
                              длина_трасс_суммарно_мм=round(total_inner_len, 1),
                              внешние_ввод_вывод='открытые торцы каналов длиной %.0f мм: вход у LED №1 (стакан %d), выход у LED №11 (стакан %d)' % (STUB_LEN, order[0], order[-1])),
        цепочка_соединения=chain,
        порядок_соединения_led=order,
        направление_проводов='LED №%d (стакан %d) → LED №%d (стакан %d) → ... → LED №%d (стакан %d); входные/выходные порты противоположны (плата повернута по оси канала)' % (1, order[0], 2, order[1], len(order), order[-1]),
        механическая_фиксация=dict(
            тип='4 штифта/шпонки Ø1,75 мм из обрезков филамента (или печатные TPU-штифты): отверстия Ø1,8 в полотне держателя и Ø2,0 в подложке 3 мм (подложка печатается стоя — Ø2,0 чтобы не было нависаний) — на каждый третий стакан (окна 1, 4, 7, 10)',
            отверстия=[holes[str(c)] for c in holes],
            схема='по одному отверстию на каждый третий стакан: окна 1, 4, 7, 10',
            диаметр_отверстия_в_полотне_мм=HOLE_D, диаметр_отверстия_в_подложке_мм=BACKING_HOLE_D,
            диаметр_шпонки_мм=PIN_D, зазор_мм=round(HOLE_D - PIN_D, 2),
            расстояния_между_отверстиями_мм=sorted({round(float(np.linalg.norm(hole_centers[a] - hole_centers[b])), 2)
                                                    for i, a in enumerate(hole_centers) for b in list(hole_centers)[i + 1:]}),
            штифт_длина_мм=round(PLATE_BASE + WEB_T, 2),
            назначение='исключает поворот, смещение и провисание держателя относительно подложки при склейке; после приклеивания штифты остаются заподлицо/могут быть извлечены'),
        печать=dict(
            держатель='плоско на постели, полотно вниз (Z=0 — плоскость склейки к подложке), стаканы и стенки каналов вверх; поддержки не нужны (крыши-моста нет); '
                      'TPU 95A, слой 0,16–0,20 мм, 2–3 периметра; стенки каналов вертикальные 1,0×1,3 мм; после печати согнуть по профилю угла',
            подложка='PETG (склеиваемая панель): вертикально как в сборке, как раньше; 3 мм; 4 отверстия Ø2,0 под шпонку Ø1,75 — отверстия больше (2,0 мм), чтобы при печати стоя не было нависаний',
            сборка='сначала панель (подложка + 11 вставок) на стенку угла, затем держатель надеть отверстиями на штифты в подложке, прижать и приклеить по полотну/фланцам (B7000/цианоакрилат); '
                   'светодиоды вставить в стаканы с тыльной стороны и зафиксировать клеем B7000; припаять провода 3×AWG30 и уложить их сверху в открытые каналы'),
        объёмы=dict(держатель_плоский_мм3=round(float(flat_raw.volume), 1), держатель_изогнутый_мм3=round(float(bent.volume), 1),
                    подложка_3мм_мм3=round(float(backing.volume), 1),
                    экономия_против_подложки_7_15_с_карманами_мм3=round(99011.0 - float(backing.volume) - float(flat_raw.volume), 1),
                    пояснение='удалён слой 4,15 мм (~52,2 тыс. мм³ на угол 1); держатель %.1f мм³ (%.1f тыс. мм³); воздух проходит между стаканами' % (float(flat_raw.volume), float(flat_raw.volume) / 1000.0)),
        проверки=checks,
        файлы=dict(держатель_плоская='держатель_led_угол_1_плоская.stl', держатель_изогнутая='держатель_led_угол_1_изогнутая.stl',
                   подложка_3мм='подложка_угол_1_3мм.stl', сборка='сборка_угол_1.stl'),
    )
    json.dump(params, open(os.path.join(OUT, 'параметры_держателя_угол_1.json'), 'w', encoding='utf-8'), ensure_ascii=False, indent=2)
    json.dump(dict(order=order, phi_deg=phi_deg, ear_deg=CHAIN['ear_deg'], hole_centers=holes),
              open(os.path.join(OUT, 'цепочка_led_угол_1.json'), 'w', encoding='utf-8'), ensure_ascii=False, indent=2)
    print('checks:', json.dumps(checks, ensure_ascii=False))
    print('готово за %.1f с' % (time.time() - t0))
    print('папка:', OUT)


if __name__ == '__main__':
    main()
