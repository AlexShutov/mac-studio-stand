# -*- coding: utf-8 -*-
"""Держатель светодиодов LED для угла CI (1..4): плоская печатная деталь TPU, изогнутый эталон,
подложка 3 мм с 4 отверстиями Ø2,0, эталонная сборка. Читает цепочка_led_угол_N.json из папки угол N\\крепление led угол N."""
import os, sys, json, math, time
import numpy as np
import trimesh
from shapely.geometry import Point, LineString, Polygon
from shapely.ops import unary_union

SCRIPTS = os.path.dirname(os.path.abspath(__file__))
PARTS = os.path.dirname(os.path.dirname(SCRIPTS))  # ...\угловые части
sys.path.insert(0, SCRIPTS)
import corner_profile_geom as G
import corner_panels_geom as CP

PLATE_BASE = 3.0
INSERT_T = 5.0
CUP_IN_D = 10.0; CUP_OUT_D = 13.0; CUP_WALL = 1.5
CUP_R_IN = CUP_IN_D / 2.0; CUP_R_OUT = CUP_OUT_D / 2.0
CUP_H = 4.15
WEB_T = 0.6
FLANGE_R = 8.0
CH_OUT_HALF = 2.5; CH_IN_HALF = 1.5; CH_WALL = 1.0; CH_WALL_H = 1.3
CH_TOP = WEB_T + CH_WALL_H
CH_Z0 = 0.30; CAV_Z0 = 0.599; SLOT_TOP = 4.60
STRIP_HALF = 3.5
EAR_R = 8.9; EAR_PAD_R = 2.4
HOLE_D = 1.8; HOLE_R = HOLE_D / 2.0
BACKING_HOLE_D = 2.0; BACKING_HOLE_R = BACKING_HOLE_D / 2.0
PIN_D = 1.75
STUB_LEN = 14.0
R_PORT = CUP_R_OUT
BEZ_N = 70; REFINE_DU = 1.2

def outdir(ci):
    return os.path.join(PARTS, f"угол {ci}", f"крепление led угол {ci}")

def load_chain(ci):
    with open(os.path.join(outdir(ci), f"цепочка_led_угол_{ci}.json"), encoding="utf-8") as f:
        d = json.load(f)
    d["ear_deg"] = {int(k): float(v) for k, v in d["ear_deg"].items()}
    return d

def bend3(ci, U, z, w):
    U = np.asarray(U, float); z = np.asarray(z, float); w = np.asarray(w, float)
    theta, ro, ri = G._interp_theta_r(ci, U)
    S = (ro - ri) / INSERT_T
    rad = ri + (w - PLATE_BASE) * S
    return np.stack([rad * np.cos(theta), rad * np.sin(theta), z], axis=-1)

def load_pockets(ci):
    d = json.load(open(os.path.join(G.BASE, "подсветка_led_карманы.json"), encoding="utf-8"))
    pk = d["углы"][str(ci)]["карманы"]
    return {int(k): np.array(v["center_uz"], float) for k, v in pk.items()}

def load_rect(ci):
    ct = json.load(open(os.path.join(G.BASE, "контуры_панелей_углов.json"), encoding="utf-8"))
    return tuple(ct[str(ci)]["подложка"])

def extrude(poly, z0, z1):
    if not poly.is_valid:
        poly = poly.buffer(0)
    if poly.geom_type != "Polygon":
        geoms = [g for g in getattr(poly, "geoms", []) if g.geom_type == "Polygon"]
        poly = max(geoms, key=lambda g: g.area)
    m = trimesh.creation.extrude_polygon(poly, height=float(z1 - z0))
    m.apply_translation([0, 0, z0]); m.process(validate=True)
    return m

def cyl(radius, height, center, axis=None, sections=96):
    m = trimesh.creation.cylinder(radius=radius, height=height, sections=sections)
    if axis is not None:
        ax = np.asarray(axis, float); ax = ax / np.linalg.norm(ax)
        m.apply_transform(trimesh.geometry.align_vectors([0.0, 0.0, 1.0], ax))
    m.apply_translation(center)
    return m

def build_paths(P, dat):
    order = dat["order"]; phi = [math.radians(a) for a in dat["phi_deg"]]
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
        paths.append(dict(kind="link", a=i, b=j, pts=np.vstack([pre, C, post]), curve=C))
    dir_in = -d[0]; dir_out = d[-1]
    for cup, dirn, typ in [(order[0], dir_in, "in"), (order[-1], dir_out, "out")]:
        end = P[cup] + STUB_LEN * dirn
        pts = np.linspace(P[cup], end, 24)
        pts_ext = np.linspace(P[cup], P[cup] + (STUB_LEN + 3.5) * dirn, 28)
        paths.append(dict(kind="stub_" + typ, cup=cup, pts=pts, pts_ext=pts_ext, dir=dirn))
    return paths, d

def hole_centers(P, dat):
    hc = {}
    for cup, deg in dat["ear_deg"].items():
        a = math.radians(deg)
        hc[cup] = P[cup] + EAR_R * np.array([math.cos(a), math.sin(a)])
    return hc

def build_holder_flat(P, rect, paths, hole_centers_):
    parts2d = [Point(P[k]).buffer(FLANGE_R, resolution=32) for k in range(1, 12)]
    for pa in paths:
        parts2d.append(LineString(pa["pts"]).buffer(STRIP_HALF, cap_style="round", join_style="round", resolution=8))
    for hc in hole_centers_.values():
        parts2d.append(Point(hc).buffer(EAR_PAD_R, resolution=24))
    web_poly = unary_union(parts2d).buffer(0)
    u0, u1, z0, z1 = rect; eps = 0.2
    rect_poly = Polygon([(u0 + eps, z0 + eps), (u1 - eps, z0 + eps), (u1 - eps, z1 - eps), (u0 + eps, z1 - eps)])
    web_poly = web_poly.intersection(rect_poly).simplify(0.02, preserve_topology=True)
    if web_poly.geom_type != "Polygon":
        geoms = [g for g in web_poly.geoms if g.geom_type == "Polygon"]
        web_poly = max(geoms, key=lambda g: g.area)
    web = extrude(web_poly, 0.0, WEB_T)
    solids = [web]
    for k in range(1, 12):
        solids.append(cyl(CUP_R_OUT, CUP_H, [P[k][0], P[k][1], CUP_H / 2.0], sections=96))
    for pa in paths:
        poly = LineString(pa["pts"]).buffer(CH_OUT_HALF, cap_style="round", join_style="round", resolution=8).simplify(0.01, preserve_topology=True)
        solids.append(extrude(poly, CH_Z0, CH_TOP))
    solid = trimesh.boolean.union(solids, engine="manifold")
    for k in range(1, 12):
        bore = cyl(CUP_R_IN, 12.0, [P[k][0], P[k][1], 4.0], sections=96)
        solid = trimesh.boolean.difference([solid, bore], engine="manifold")
    for pa in paths:
        pts = pa.get("pts_ext", pa["pts"])
        poly = LineString(pts).buffer(CH_IN_HALF, cap_style="round", join_style="round", resolution=8).simplify(0.01, preserve_topology=True)
        cav = extrude(poly, CAV_Z0, SLOT_TOP)
        solid = trimesh.boolean.difference([solid, cav], engine="manifold")
    for hc in hole_centers_.values():
        hole = cyl(HOLE_R, 4.0, [hc[0], hc[1], 0.0], sections=32)
        solid = trimesh.boolean.difference([solid, hole], engine="manifold")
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
    xyz = bend3(ci, V[:, 0], V[:, 1], -V[:, 2])
    mb = trimesh.Trimesh(vertices=xyz, faces=np.asarray(m.faces), process=True)
    trimesh.repair.fix_normals(mb)
    if mb.volume < 0: mb.invert()
    return mb

def build_backing_3mm(ci, rect):
    u0, u1, z0, z1 = rect
    step = 1.0
    nu = int(math.ceil((u1 - u0) / step))
    us = np.linspace(u0, u1, nu + 1); zs = np.array([z0, z1])
    U = np.repeat(us, 2); z = np.tile(zs, nu + 1); n = (nu + 1) * 2
    Vo = bend3(ci, U, z, np.full(n, PLATE_BASE)); Vi = bend3(ci, U, z, np.zeros(n))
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
    if m.volume < 0: m.invert()
    return m

def radial_axis(ci, U):
    theta, ro, ri = G._interp_theta_r(ci, np.array([U]))
    a = float(theta[0])
    return np.array([math.cos(a), math.sin(a), 0.0])

def subtract_backing_holes(ci, backing, hole_centers_):
    res = backing
    for hc in hole_centers_.values():
        U_h, z_h = float(hc[0]), float(hc[1])
        ax = radial_axis(ci, U_h)
        p = bend3(ci, np.array([U_h]), np.array([z_h]), np.array([PLATE_BASE * 0.5]))[0]
        hole = cyl(BACKING_HOLE_R, 9.0, p, axis=ax, sections=48)
        res = trimesh.boolean.difference([res, hole], engine="manifold")
    res.process(validate=True)
    return res

def pin_mesh(ci, hc, length=PLATE_BASE + WEB_T, n=24):
    U_h, z_h = float(hc[0]), float(hc[1]); ax = radial_axis(ci, U_h)
    p = bend3(ci, np.array([U_h]), np.array([z_h]), np.array([(PLATE_BASE - WEB_T) * 0.5]))[0]
    return cyl(PIN_D / 2.0, length, p, axis=ax, sections=n)

def centered_print(mesh):
    m = mesh.copy(); lo, hi = m.bounds
    m.apply_translation([-0.5 * (lo[0] + hi[0]), -0.5 * (lo[1] + hi[1]), -lo[2]])
    return m

def build(ci, skip_assembly=False):
    t0 = time.time(); OUT = outdir(ci); os.makedirs(OUT, exist_ok=True)
    P = load_pockets(ci); rect = load_rect(ci); CHAIN = load_chain(ci)
    order = CHAIN["order"]; phi_deg = CHAIN["phi_deg"]
    paths, d = build_paths(P, CHAIN)
    hc = hole_centers(P, CHAIN)
    print(f"=== угол {ci} === order {order}")
    print("1) плоский держатель...")
    flat_raw, web_poly = build_holder_flat(P, rect, paths, hc)
    print("   watertight", flat_raw.is_watertight, "vol %.1f" % flat_raw.volume, "faces", len(flat_raw.faces), "bounds", np.round(flat_raw.bounds, 2).tolist())
    print("2) изогнутый эталон...")
    bent = bend_mesh_holder(ci, flat_raw)
    print("   watertight", bent.is_watertight, "vol %.1f" % bent.volume, "faces", len(bent.faces), "time %.1f" % (time.time() - t0))
    print("3) подложка 3 мм...")
    backing = build_backing_3mm(ci, rect)
    backing = subtract_backing_holes(ci, backing, hc)
    print("   watertight", backing.is_watertight, "vol %.1f" % backing.volume, "faces", len(backing.faces))
    flat_print = centered_print(flat_raw)
    flat_print.export(os.path.join(OUT, f"держатель_led_угол_{ci}_плоская.stl"))
    bent.export(os.path.join(OUT, f"держатель_led_угол_{ci}_изогнутая.stl"))
    centered_print(backing).export(os.path.join(OUT, f"подложка_угол_{ci}_3мм.stl"))
    backing.export(os.path.join(OUT, f"подложка_угол_{ci}_3мм_в_сборе.stl"))
    checks = {}
    if not skip_assembly:
        print("4) сборка...")
        wall = trimesh.load(G.wall_stl_path(ci), process=True)
        inserts = []
        for k in range(1, 12):
            coords_plug, _, _, _ = CP.offset_window(ci, k)
            inserts.append(CP.mesh_insert_curved(ci, coords_plug))
        pins = [pin_mesh(ci, h_) for h_ in hc.values()]
        asm = trimesh.util.concatenate([wall, backing, bent] + inserts + pins)
        asm.export(os.path.join(OUT, f"сборка_угол_{ci}.stl"))
        def inter_vol(a, b):
            try:
                m = trimesh.boolean.intersection([a, b], engine="manifold")
                return float(m.volume) if len(m.faces) else 0.0
            except Exception:
                return -1.0
        checks["держатель_плоский_водонепроницаемый"] = bool(flat_raw.is_watertight)
        checks["держатель_изогнутый_водонепроницаемый"] = bool(bent.is_watertight)
        checks["подложка_водонепроницаемая"] = bool(backing.is_watertight)
        checks["держатель_изогнутый_пересечение_с_подложкой_мм3"] = round(inter_vol(bent, backing), 4)
        checks["держатель_изогнутый_пересечение_со_стенкой_мм3"] = round(inter_vol(bent, wall), 4)
        checks["подложка_пересечение_со_стенкой_мм3"] = round(inter_vol(backing, wall), 4)
        checks["подложка_пересечение_со_вставками_мм3"] = round(sum(inter_vol(backing, ins) for ins in inserts), 4)
        checks["держатель_пересечение_со_вставками_мм3"] = round(sum(inter_vol(bent, ins) for ins in inserts), 4)
    holes = {}
    for cup, h_ in hc.items():
        holes[str(cup)] = dict(center_uz=[round(float(h_[0]), 3), round(float(h_[1]), 3)], ear_deg=CHAIN["ear_deg"][cup])
    chain = []
    for pos, cup in enumerate(order):
        chain.append(dict(pos=pos + 1, led=cup, center_uz=[round(float(P[cup][0]), 3), round(float(P[cup][1]), 3)],
                          axis_out_deg=phi_deg[pos], port_in_deg=round((phi_deg[pos] + 180.0) % 360.0, 1), port_out_deg=phi_deg[pos]))
    total_len = sum(float(np.sum(np.linalg.norm(np.diff(pa["pts"], axis=0), axis=1))) for pa in paths)
    params = dict(
        угол=ci, папка=f"угол {ci}\\крепление led угол {ci}", статус="рабочая версия для угла (подложка 3 мм в склеиваемой панели, старая гибкая вставка удалена)",
        светодиод=dict(замер_калипером_мм=[10.11, 3.15], номинал_по_заданию_мм=dict(диаметр=10.0, высота=3.15),
                       подвод_проводов="3 провода AWG30 входят с одной стороны платы (5V/DIN/GND), выходят с противоположной (5V/DOUT/GND)",
                       посадка="стакан Ø10,0 внутренний — упругая посадка TPU на плату 10,11 мм; при необходимости рассверлить/подогреть"),
        стаканы=dict(шт=11, внутренний_мм=CUP_IN_D, наружный_мм=CUP_OUT_D, стенка_мм=CUP_WALL, глубина_мм=CUP_H,
                     материал="TPU 95A (гибкий), печать плоско"),
        полотно_и_каналы=dict(толщина_полотна_мм=WEB_T, ширина_полотна_перемычки_мм=2 * STRIP_HALF,
                              фланец_вокруг_стакана_радиус_мм=FLANGE_R,
                              канал_форма="открытая сверху П-образная ванна по эскизу 26.12.2026: две боковые стенки 1,0 мм на полотне 0,6 мм, крыши нет; провода укладываются сверху",
                              канал_наружная_ширина_мм=2 * CH_OUT_HALF, канал_просвет_мм=[2 * CH_IN_HALF, CH_WALL_H],
                              стенка_канала_мм=round(CH_WALL, 2), высота_стенки_канала_мм=CH_WALL_H, крыша_канала="нет (открытый канал)",
                              окно_в_стенке_стакана_под_провода="открытый сверху вырез без нависающей перемычки: ширина 3,0 мм, от полотна 0,6 до верха стакана 4,15 мм",
                              окно_в_стенке_стакана_ширина_мм=2 * CH_IN_HALF, окно_в_стенке_стакана_верх_мм=CUP_H,
                              верх_стенок_канала_от_плоскости_склейки_мм=round(CH_TOP, 2), пол_канала_от_плоскости_склейки_мм=WEB_T,
                              длина_трасс_суммарно_мм=round(total_len, 1),
                              внешние_ввод_вывод="открытые торцы каналов длиной %.0f мм: вход у LED №1 (стакан %d), выход у LED №11 (стакан %d)" % (STUB_LEN, order[0], order[-1])),
        цепочка_соединения=chain, порядок_соединения_led=order,
        направление_проводов="LED №%d (стакан %d) → LED №%d (стакан %d) → ... → LED №%d (стакан %d); входные/выходные порты противоположны (плата повёрнута по оси канала)" % (1, order[0], 2, order[1], len(order), order[-1]),
        механическая_фиксация=dict(
            тип="4 штифта/шпонки Ø1,75 мм из обрезков филамента (или печатные TPU-штифты): отверстия Ø1,8 в полотне держателя и Ø2,0 в подложке 3 мм (подложка печатается стоя — Ø2,0 чтобы не было нависаний) — на каждый третий стакан (окна 1, 4, 7, 10)",
            отверстия=[holes[str(c)] for c in holes], схема="по одному отверстию на каждый третий стакан: окна 1, 4, 7, 10",
            диаметр_отверстия_в_полотне_мм=HOLE_D, диаметр_отверстия_в_подложке_мм=BACKING_HOLE_D,
            диаметр_шпонки_мм=PIN_D, зазор_мм=round(HOLE_D - PIN_D, 2),
            расстояния_между_отверстиями_мм=sorted({round(float(np.linalg.norm(hc[a] - hc[b])), 2) for i, a in enumerate(hc) for b in list(hc)[i + 1:]}),
            штифт_длина_мм=round(PLATE_BASE + WEB_T, 2),
            назначение="исключает поворот, смещение и провисание держателя относительно подложки при склейке; после приклеивания штифты остаются заподлицо/могут быть извлечены"),
        печать=dict(
            держатель="плоско на постели, полотно вниз (Z=0 — плоскость склейки к подложке), стаканы и стенки каналов вверх; поддержки не нужны (крыши-моста нет); TPU 95A, слой 0,16–0,20 мм, 2–3 периметра; стенки каналов вертикальные 1,0×1,3 мм; после печати согнуть по профилю угла",
            подложка="PETG (склеиваемая панель): вертикально как в сборке, как раньше; 3 мм; 4 отверстия Ø2,0 под шпонку Ø1,75 — отверстия больше (2,0 мм), чтобы при печати стоя не было нависаний",
            сборка="сначала панель (подложка + 11 вставок) на стенку угла, затем держатель надеть отверстиями на штифты в подложке, прижать и приклеить по полотну/фланцам (B7000/цианоакрилат); светодиоды вставить в стаканы с тыльной стороны и зафиксировать клеем B7000; припаять провода 3×AWG30 и уложить их сверху в открытые каналы"),
        объёмы=dict(держатель_плоский_мм3=round(float(flat_raw.volume), 1), держатель_изогнутый_мм3=round(float(bent.volume), 1),
                    подложка_3мм_мм3=round(float(backing.volume), 1)),
        проверки=checks,
        файлы=dict(держатель_плоская=f"держатель_led_угол_{ci}_плоская.stl", держатель_изогнутая=f"держатель_led_угол_{ci}_изогнутая.stl",
                   подложка_3мм=f"подложка_угол_{ci}_3мм.stl", сборка=f"сборка_угол_{ci}.stl"),
    )
    json.dump(params, open(os.path.join(OUT, f"параметры_держателя_угол_{ci}.json"), "w", encoding="utf-8"), ensure_ascii=False, indent=2)
    json.dump(dict(order=order, phi_deg=phi_deg, ear_deg={str(k): v for k, v in CHAIN["ear_deg"].items()}, hole_centers=holes),
              open(os.path.join(OUT, f"цепочка_led_угол_{ci}.json"), "w", encoding="utf-8"), ensure_ascii=False, indent=2)
    print("checks:", json.dumps(checks, ensure_ascii=False))
    print("готово угол %d за %.1f с" % (ci, time.time() - t0))

if __name__ == "__main__":
    args = [int(a) for a in sys.argv[1:]] or [1, 2, 3, 4]
    for ci in args:
        build(ci)
