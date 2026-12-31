# -*- coding: utf-8 -*-
"""Построение сеток держателя LED и тонкой подложки 0,50 мм для математических знаков (28.12.2026).
Читает обновлённые эскизы в папках знаков; пишет STL, кривые/параметры/цепочки и payload для FreeCAD.
"""
import os, json, math, time
import numpy as np
import trimesh
from shapely.geometry import Point, LineString, Polygon
from shapely.ops import unary_union

BASE = r"C:\Users\HOME_PC\Documents\мои чертежи\мак студио подставка-фильтр\вырезы на боковой поверхности"
SIGNS = [
    ("бесконечность", "бесконечность", "∞"),
    ("замкнутый двойной интеграл", "замкнутый_двойной_интеграл", "∯"),
    ("лапласиан", "лапласиан", "∇²"),
    ("частная производная", "частная_производная", "∂"),
]
PLATE_BASE_OLD = 3.0
INSERT_T = 5.0
WEB_T = 0.6
CUP_IN_D = 10.0; CUP_OUT_D = 13.0; CUP_WALL = 1.5
CUP_R_IN = CUP_IN_D / 2.0; CUP_R_OUT = CUP_OUT_D / 2.0
CUP_H = 4.15
FLANGE_R = 8.0
CH_OUT_HALF = 2.5; CH_IN_HALF = 1.5; CH_WALL = 1.0; CH_WALL_H = 1.3
CH_TOP = WEB_T + CH_WALL_H
CH_Z0 = 0.30; CAV_Z0 = 0.599; SLOT_TOP = 4.60
EAR_PAD_R = 2.4
HOLE_R = 0.9            # отверстие держателя Ø1,8
BACKING_HOLE_R = 1.0    # отверстие панели Ø2,0
PIN_D = 1.75
PIN_LEN = WEB_T + 0.5   # 1,10 мм = полотно 0,6 + панель 0,5
PANEL_T = 0.5
PANEL_DEPTH_BACK = 140.0 - PANEL_T   # 139,5 — тыльная плоскость панели/плоскость склейки держателя
WALL_INNER_COORD = 140.0
OUTER_COORD = 145.0


def with_sign_extras(d):
    """Возвращает normal и u_axis; у старого контура ∞ их нет — плоскость X, координата u по Y."""
    n = d.get("normal"); u = d.get("u_axis")
    if n is None: n = [1.0, 0.0, 0.0]
    if u is None: u = [0.0, 1.0, 0.0]
    return np.array(n, float), np.array(u, float)


def load_contour(folder):
    p = [os.path.join(BASE, folder, f) for f in os.listdir(os.path.join(BASE, folder)) if f.startswith("контур_")][0]
    return json.load(open(p, encoding="utf-8"))


def geom_from_polys(polys):
    gs = []
    for g in polys:
        gs.append(Polygon([(p[0], p[1]) for p in g["ext"]], [[(q[0], q[1]) for q in h] for h in g["holes"]]))
    return unary_union(gs).buffer(0)


def polys_from_geom(geom, tol=0.03):
    gs = [geom] if geom.geom_type == "Polygon" else [g for g in geom.geoms if g.geom_type == "Polygon"]
    out = []
    for g in gs:
        sg = g.simplify(tol, preserve_topology=True)
        if sg.geom_type != "Polygon" or sg.is_empty: sg = g
        out.append(dict(ext=[[round(float(x), 4), round(float(y), 4)] for x, y in sg.exterior.coords],
                        holes=[[[round(float(x), 4), round(float(y), 4)] for x, y in h.coords] for h in sg.interiors]))
    return out


def extrude_poly(poly, z0, z1):
    if not poly.is_valid: poly = poly.buffer(0)
    if poly.is_empty: return None
    if poly.geom_type == "MultiPolygon":
        return trimesh.util.concatenate([extrude_poly(g, z0, z1) for g in poly.geoms if g.geom_type == "Polygon" and not g.is_empty])
    m = trimesh.creation.extrude_polygon(poly, height=float(z1 - z0))
    m.apply_translation([0, 0, float(z0)]); m.process(validate=True)
    return m


def cyl(radius, height, center, axis=None, sections=64):
    m = trimesh.creation.cylinder(radius=radius, height=height, sections=sections)
    if axis is not None:
        ax = np.asarray(axis, float); ax = ax / np.linalg.norm(ax)
        m.apply_transform(trimesh.geometry.align_vectors([0.0, 0.0, 1.0], ax))
    m.apply_translation(center)
    return m


def centered_print(mesh):
    m = mesh.copy(); lo, hi = m.bounds
    m.apply_translation([-0.5 * (lo[0] + hi[0]), -0.5 * (lo[1] + hi[1]), -lo[2]])
    return m


def to_world(mesh, normal, u_axis, origin_coord):
    # local (x=U, y=Z, z=height inward) -> world
    ez = -normal
    o = normal * origin_coord
    M = np.eye(4)
    M[0:3, 0] = u_axis; M[0:3, 1] = np.array([0, 0, 1.0]); M[0:3, 2] = ez; M[0:3, 3] = o
    m = mesh.copy(); m.apply_transform(M); m.process(validate=True)
    return m


def build_sign(folder, short, sym):
    t0 = time.time()
    leddir = os.path.join(BASE, folder, "крепление led " + folder)
    sketch_p = os.path.join(leddir, "эскиз_крепления_led_" + short + ".json")
    d = json.load(open(sketch_p, encoding="utf-8"))
    contour = load_contour(folder)
    normal, u_axis = with_sign_extras(contour)

    n = len(d["стаканы"])
    pts = np.zeros((n, 2)); chain = []
    for s in d["стаканы"]:
        pts[s["cup_index"]] = [s["u"], s["z"]]; chain.append(int(s["cup_index"]))
    chans = []
    for c in d["каналы"]:
        chans.append(dict(id=c["id"], kind=c["вид"], cup_from=c["cup_from"], cup_to=c["cup_to"],
                          pts=[tuple(q) for q in c["pts"]], length=c["длина_мм"]))
    pins = d["ушки_шпонок"]
    ear_centers = [tuple(e["центр"]) for e in pins]
    ear_cup = [int(e["cup_index"]) for e in pins]

    holder_poly = geom_from_polys(d["крепление_полигоны"])
    panel_poly = geom_from_polys(d["панель_полигоны"])
    # Ø2.0 отверстия в панели по ушкам
    panel_holes = [Point(x, y).buffer(BACKING_HOLE_R, resolution=24) for x, y in ear_centers]
    panel_with_holes = panel_poly.difference(unary_union(panel_holes)).buffer(0)
    if panel_with_holes.geom_type == "MultiPolygon":
        panel_with_holes = max([g for g in panel_with_holes.geoms if g.geom_type == "Polygon"], key=lambda g: g.area)

    print("====", folder, sym, "cups", n, "pins", len(pins), "chans", len(chans))
    print(" holder poly area %.1f, panel poly area %.1f" % (holder_poly.area, panel_poly.area))

    # --- держатель ---
    solids = [extrude_poly(holder_poly, 0.0, WEB_T)]
    for k in range(n):
        solids.append(cyl(CUP_R_OUT, CUP_H, [pts[k, 0], pts[k, 1], CUP_H / 2.0], sections=72))
    outer_polys_list = [LineString(c["pts"]).buffer(CH_OUT_HALF, cap_style="round", join_style="round", resolution=8) for c in chans]
    for op in outer_polys_list:
        solids.append(extrude_poly(op, CH_Z0, CH_TOP))
    outer_polys = unary_union(outer_polys_list).buffer(0)
    holder_raw = trimesh.boolean.union(solids, engine="manifold")

    cutters = []
    for k in range(n):
        cutters.append(cyl(CUP_R_IN, 12.0, [pts[k, 0], pts[k, 1], 4.0], sections=72))
    cav_polys_list = [LineString(c["pts"]).buffer(CH_IN_HALF, cap_style="round", join_style="round", resolution=8) for c in chans]
    for cp in cav_polys_list:
        cutters.append(extrude_poly(cp, CAV_Z0, SLOT_TOP))
    cav_polys = unary_union(cav_polys_list).buffer(0)
    # пазы 3,0 мм между соседними по цепи стаканами (кроме переходов-каналов)
    brid = {frozenset((c["cup_from"], c["cup_to"])) for c in chans if c["kind"] == "bridge"}
    slot_polys = []
    slots = []
    for i in range(len(chain) - 1):
        a, b = chain[i], chain[i + 1]
        if frozenset((a, b)) in brid: continue
        pa, pb = pts[a], pts[b]
        slope = LineString([tuple(pa), tuple(pb)]).buffer(CH_IN_HALF, cap_style="round", join_style="round", resolution=8)
        slot_polys.append(slope)
        cutters.append(extrude_poly(slope, CAV_Z0, SLOT_TOP))
        slots.append(dict(a=int(a), b=int(b), pos_from=i + 1, pos_to=i + 2, length=round(float(np.linalg.norm(pb - pa)), 2)))
    for x, y in ear_centers:
        cutters.append(cyl(HOLE_R, 5.0, [x, y, 2.0], sections=32))
    holder = trimesh.boolean.difference([holder_raw] + cutters, engine="manifold").process(validate=True)
    if holder.volume < 0: holder.invert()
    wall_bottom = float(d.get("геометрия", {}).get("граница_щели_z_мм", d["плоская_зона_стенки"][2]))
    hb0 = holder.bounds
    clipbox = trimesh.creation.box(extents=[300.0, 300.0, 20.0])
    clipbox.apply_translation([0.5 * (hb0[0][0] + hb0[1][0]), wall_bottom + 150.0, 10.0])
    holder = trimesh.boolean.intersection([holder, clipbox], engine="manifold").process(validate=True)
    if holder.volume < 0: holder.invert()
    print(" holder wt", holder.is_watertight, "vol %.1f" % holder.volume, "faces", len(holder.faces), "bounds", np.round(holder.bounds, 2).tolist())

    # --- тонкая панель 0,5 мм ---
    panel = extrude_poly(panel_with_holes, 0.0, PANEL_T)
    if panel.volume < 0: panel.invert()
    panel.process(validate=True)
    print(" panel wt", panel.is_watertight, "vol %.1f" % panel.volume, "area %.0f" % (panel.volume / PANEL_T), "holes", sum(len(g.interiors) for g in ([panel_with_holes] if panel_with_holes.geom_type == "Polygon" else panel_with_holes.geoms)), "bounds", np.round(panel.bounds, 2).tolist())

    # --- мировые ориентации ---
    holder_w = to_world(holder, normal, u_axis, PANEL_DEPTH_BACK)
    panel_w = to_world(panel, normal, u_axis, WALL_INNER_COORD)
    holder_w.process(validate=True); panel_w.process(validate=True)
    print(" holder world bounds", np.round(holder_w.bounds, 2).tolist(), "panel world bounds", np.round(panel_w.bounds, 2).tolist())

    # --- файлы ---
    os.makedirs(leddir, exist_ok=True)
    centered_print(holder).export(os.path.join(leddir, "держатель_led_%s_плоская.stl" % short))
    centered_print(panel).export(os.path.join(leddir, "подложка_%s_0_5мм.stl" % short))
    holder_w.export(os.path.join(leddir, "держатель_led_%s_плоская_в_сборе.stl" % short))
    panel_w.export(os.path.join(leddir, "подложка_%s_0_5мм_в_сборе.stl" % short))
    # корневые файлы знака (старые имена) + проекция
    sign_dir = os.path.join(BASE, folder)
    panel_w.export(os.path.join(sign_dir, "панель_PETG_%s.stl" % short))
    centered_print(panel).export(os.path.join(sign_dir, "панель_PETG_%s_печать.stl" % short))

    # --- проверки пересечений со стенкой и вставками ---
    checks = {}
    # файл стенки с вырезом данного знака имеет имя со словом знака
    keys = {"бесконечность": "бесконечность", "замкнутый двойной интеграл": "интеграл", "лапласиан": "лапласиан", "частная производная": "производная"}
    wcands = [f for f in os.listdir(sign_dir) if f.startswith("стенка_плоская_") and f.endswith(".stl") and keys[folder] in f]
    wall = trimesh.load(os.path.join(sign_dir, wcands[0]), force="mesh") if wcands else None
    plug_p = os.path.join(sign_dir, "вставка_%s_без_подложки.stl" % short)
    plug = trimesh.load(plug_p, force="mesh") if os.path.exists(plug_p) else None
    islands = []
    for i in range(1, 10):
        ip = os.path.join(sign_dir, "кусок_%s_%d.stl" % (short, i))
        if os.path.exists(ip): islands.append(trimesh.load(ip, force="mesh"))
    def inter_vol(a, b):
        if a is None or b is None: return None
        try:
            m = trimesh.boolean.intersection([a, b], engine="manifold")
            return round(float(m.volume) if len(m.faces) else 0.0, 4)
        except Exception as e:
            return "err:" + str(e)
    checks["держатель_водонепроницаемый"] = bool(holder.is_watertight)
    checks["панель_водонепроницаемая"] = bool(panel.is_watertight)
    checks["держатель_пересечение_с_панелью_мм3"] = inter_vol(holder_w, panel_w)
    checks["держатель_пересечение_со_вставкой_мм3"] = inter_vol(holder_w, plug)
    checks["панель_пересечение_со_вставкой_мм3"] = inter_vol(panel_w, plug)
    checks["панель_пересечение_со_стенкой_мм3"] = inter_vol(panel_w, wall) if wall is not None else None
    checks["держатель_пересечение_со_стенкой_мм3"] = inter_vol(holder_w, wall) if wall is not None else None
    checks["панель_пересечение_с_островками_мм3"] = round(sum(float(inter_vol(panel_w, isl) or 0) for isl in islands), 4) if islands else 0.0
    print(" checks", json.dumps(checks, ensure_ascii=False))

    # --- кривые/payload для FreeCAD ---
    all_outer = unary_union([LineString(c["pts"]).buffer(CH_OUT_HALF, cap_style="round", join_style="round", resolution=8) for c in chans]).buffer(0)
    all_cav = unary_union([LineString(c["pts"]).buffer(CH_IN_HALF, cap_style="round", join_style="round", resolution=8) for c in chans]).buffer(0)
    slots_geom = unary_union(slot_polys).buffer(0) if slot_polys else None
    payload = dict(
        знак=sym, файл=folder, short=short,
        normal=normal.tolist(), u_axis=u_axis.tolist(), wall_inner_coord=WALL_INNER_COORD, panel_back_coord=PANEL_DEPTH_BACK,
        wall_bottom_z=float(wall_bottom),
        loops=dict(
            полотно=polys_from_geom(holder_poly),
            стенки_каналов=polys_from_geom(all_outer),
            просвет_каналов=polys_from_geom(all_cav),
            пазы=polys_from_geom(slots_geom) if slots_geom is not None else [],
            панель=polys_from_geom(panel_with_holes),
        ),
        circles_cups=[[round(float(pts[k, 0]), 4), round(float(pts[k, 1]), 4)] for k in range(n)],
        circles_holes=[[round(float(x), 4), round(float(y), 4), int(ear_cup[i]), int(pins[i]["поз"])] for i, (x, y) in enumerate(ear_centers)],
        radii=dict(cup_out=CUP_R_OUT, cup_in=CUP_R_IN, hole=HOLE_R, cup_h=CUP_H, web_t=WEB_T,
                   ch_top=CH_TOP, ch_z0=CH_Z0, cav_z0=CAV_Z0, cav_top=SLOT_TOP, panel_t=PANEL_T,
                   hole_panel=BACKING_HOLE_R, flange_r=FLANGE_R),
    )
    json.dump(payload, open(os.path.join(leddir, "кривые_держателя_%s.json" % short), "w", encoding="utf-8"), ensure_ascii=False, indent=1)

    # --- цепочка ---
    chain_json = dict(
        знак=sym, файл=folder,
        order=chain, cup_count=n,
        стаканы=[dict(поз=i + 1, cup=chain[i], u=round(float(pts[chain[i], 0]), 3), z=round(float(pts[chain[i], 1]), 3)) for i in range(n)],
        каналы=[dict(id=c["id"], вид=c["kind"], cup_from=c["cup_from"], cup_to=c["cup_to"], поз_from=(chain.index(c["cup_from"]) + 1) if c["cup_from"] is not None else None,
                     поз_to=(chain.index(c["cup_to"]) + 1) if c["cup_to"] is not None else None, pts=[[round(float(a), 3), round(float(b), 3)] for a, b in c["pts"]],
                     длина_мм=round(float(LineString(c["pts"]).length), 2)) for c in chans],
        пазы=slots,
        ушки_шпонок=[dict(поз=e["поз"], cup_index=e["cup_index"], угол_град=e["угол_град"], центр=e["центр"], зазоры=e["зазоры"]) for e in pins],
        отверстия=dict(шаг="через 2 стакана цепи (поз. 1, 3, 5, ...)", держатель_мм=2 * HOLE_R, панель_мм=2 * BACKING_HOLE_R, шпонка_мм=PIN_D, шпонка_длина_мм=PIN_LEN),
    )
    json.dump(chain_json, open(os.path.join(leddir, "цепочка_led_%s.json" % short), "w", encoding="utf-8"), ensure_ascii=False, indent=2)

    # --- параметры держателя ---
    total_len = sum(float(LineString(c["pts"]).length) for c in chans)
    params = dict(
        знак=sym, папка=f"{folder}\\крепление led {folder}", файл_эскиза="эскиз_крепления_led_%s.json" % short,
        статус="рабочая версия для знака: держатель LED TPU 95A плоский; подложка PETG 0,50 мм фигурная = контур крепления + 2,5 мм везде",
        светодиод=dict(замер_калипером_мм=[10.11, 3.15], номинал_по_заданию_мм=dict(диаметр=10.0, высота=3.15),
                       подвод_проводов="3 провода AWG30 входят с одной стороны платы (5V/DIN/GND), выходят с противоположной (5V/DOUT/GND)",
                       посадка="стакан Ø10,0 внутренний — упругая посадка TPU на плату 10,11 мм; при необходимости рассверлить/подогреть"),
        стаканы=dict(шт=n, внутренний_мм=CUP_IN_D, наружный_мм=CUP_OUT_D, стенка_мм=CUP_WALL, глубина_мм=CUP_H,
                     материал="TPU 95A (гибкий), печать плоско",
                     расположение="Ø13 касаются, не пересекаются; минимальное расстояние центров %.2f мм" % min(np.linalg.norm(pts[i] - pts[j]) for i in range(n) for j in range(i + 1, n))),
        полотно_и_каналы=dict(толщина_полотна_мм=WEB_T, фланец_вокруг_стакана_радиус_мм=FLANGE_R,
                              канал_форма="открытая сверху П-образная ванна: две боковые стенки 1,0 мм на полотне 0,6 мм, крыши нет",
                              канал_наружная_ширина_мм=2 * CH_OUT_HALF, канал_просвет_мм=[2 * CH_IN_HALF, CH_WALL_H],
                              стенка_канала_мм=CH_WALL, высота_стенки_канала_мм=CH_WALL_H, крыша_канала="нет (открытый канал)",
                              паз_между_соседними_стаканами_мм=2 * CH_IN_HALF,
                              паз_вырез="открытый сверху паз 3,0 мм между полостями соседних по цепи стаканов; пол 0,6 мм",
                              верх_стенок_канала_от_плоскости_склейки_мм=round(CH_TOP, 2), пол_канала_от_плоскости_склейки_мм=WEB_T,
                              длина_трасс_суммарно_мм=round(total_len, 1),
                              внешние_ввод_вывод="открытые торцы каналов длиной 14 мм у стаканов поз. %s и %s" % (chain.index([c for c in chans if c["kind"] == "inlet"][0]["cup_from"]) + 1, chain.index([c for c in chans if c["kind"] == "outlet"][0]["cup_from"]) + 1)),
        цепочка_соединения=[dict(поз=i + 1, стакан=chain[i], центр_uz=[round(float(pts[chain[i], 0]), 3), round(float(pts[chain[i], 1]), 3)]) for i in range(n)],
        механическая_фиксация=dict(
            тип="шпонки Ø1,75 мм из обрезков филамента: отверстия Ø1,8 в полотне держателя и Ø2,0 в панели — через 2 стакана цепи (поз. %s)" % ", ".join(str(e["поз"]) for e in pins),
            отверстия=[dict(поз=e["поз"], cup_index=e["cup_index"], центр=[e["центр"][0], e["центр"][1]], угол_град=e["угол_град"]) for e in pins],
            схема="по одному отверстию через 2 стакана цепи",
            диаметр_отверстия_в_полотне_мм=2 * HOLE_R, диаметр_отверстия_в_панели_мм=2 * BACKING_HOLE_R,
            диаметр_шпонки_мм=PIN_D, зазор_мм=round(2 * HOLE_R - PIN_D, 2),
            штифт_длина_мм=round(PIN_LEN, 2),
            назначение="исключает поворот, смещение и провисание держателя относительно панели при склейке"),
        щель=dict(граница_z_мм=wall_bottom,
                  подрезка="нижняя кромка держателя и панели подрезана по границе щели — в щель ничего не выступает",
                  ушки_у_щели="перенесены на верхнюю сторону стакана: поз. %s" % ", ".join(str(e["поз"]) for e in pins if e.get("перенесено_вверх"))),
        панель=dict(материал="PETG прозрачный", толщина_мм=PANEL_T, печать="горизонтально плоско",
                    форма="контур крепления + 2,5 мм везде (не прямоугольная); у щели нижняя кромка подрезана по z=-83",
                    габарит_мм=[round(float(panel_with_holes.bounds[2] - panel_with_holes.bounds[0]), 2), round(float(panel_with_holes.bounds[3] - panel_with_holes.bounds[1]), 2)],
                    площадь_мм2=round(float(panel_with_holes.area), 1),
                    отверстий_окон=int(sum(len(g.interiors) for g in ([panel_with_holes] if panel_with_holes.geom_type == "Polygon" else panel_with_holes.geoms))),
                    отверстия_под_шпонки_мм=2 * BACKING_HOLE_R, шпонок_шт=len(pins)),
        печать=dict(
            держатель="плоско на постели, полотно вниз (Z=0 — плоскость склейки к панели), стаканы и стенки каналов вверх; поддержки не нужны; TPU 95A, слой 0,16–0,20 мм, 2–3 периметра",
            панель="PETG прозрачный 0,50 мм, горизонтально плоско, без поддержек; отверстия Ø2,0 по ушкам сквозные",
            сборка="вставка знака 5 мм (без подложки) и островки вставляются в вырез стенки заподлицо; тонкая панель 0,50 мм клеится с тыльной стороны вставок/стенки; держатель LED надевается отверстиями Ø1,8 на шпонки Ø1,75 в панели и клеится к тыльной стороне панели (B7000/цианоакрилат); светодиоды вставляются с тыльной стороны и фиксируются клеем"),
        объёмы=dict(держатель_мм3=round(float(holder.volume), 1), панель_0_5мм_мм3=round(float(panel.volume), 1)),
        проверки=checks,
        файлы=dict(держатель=f"держатель_led_{short}_плоская.stl/.step/.FCStd/.m3d", подложка=f"подложка_{short}_0_5мм.stl/.step",
                   панель=f"панель_PETG_{short}.stl/.step/.m3d", кривые=f"кривые_держателя_{short}.json",
                   цепочка=f"цепочка_led_{short}.json", схема=f"схема_держателя_{short}_плоская.png"),
    )
    json.dump(params, open(os.path.join(leddir, "параметры_держателя_%s.json" % short), "w", encoding="utf-8"), ensure_ascii=False, indent=2)

    # --- обновить корневой параметры_печати.json знака ---
    pp = os.path.join(sign_dir, "параметры_печати.json")
    if os.path.exists(pp):
        pj = json.load(open(pp, encoding="utf-8"))
    else:
        pj = {}
    pj["обновление_28_12_2026"] = dict(
        подложка="тонкая фигурная панель PETG 0,50 мм: контур = контур держателя LED + 2,5 мм везде; прямоугольная подложка удалена",
        вставка="вставка 5 мм без подложки без изменений",
        держатель="отдельный плоский держатель LED TPU 95A в папке крепление led знак; шпонки через 2 стакана цепи",
    )
    pj["панель_0_5мм"] = dict(габарит_мм=params["панель"]["габарит_мм"], площадь_мм2=params["панель"]["площадь_мм2"],
                              толщина_мм=PANEL_T, объем_мм3=round(float(panel.volume), 1), отверстий_окон=params["панель"]["отверстий_окон"],
                              отверстий_под_шпонки_шт=len(pins))
    pj["вставка_5мм_объем_мм3"] = round(float(plug.volume), 1) if plug is not None else None
    pj["панель_плюс_вставка_объем_мм3"] = round(float(panel.volume) + (float(plug.volume) if plug is not None else 0.0), 1)
    json.dump(pj, open(pp, "w", encoding="utf-8"), ensure_ascii=False, indent=2)

    print(" done %s %.1fs" % (sym, time.time() - t0))
    return params


if __name__ == "__main__":
    for folder, short, sym in SIGNS:
        build_sign(folder, short, sym)
