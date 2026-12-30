#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Собирает colorPicker/assets/stand.bin (формат MCS1 v2) из STL-деталей проекта.

Раскладка деталей та же, что в сцене видео-рендера проекта
(вырезы на боковой поверхности/рассчет/скрипты/video_render.py), поэтому модель стоит как в готовых рендерах.
Координаты: миллиметры, ось Y — вверх. Формат MCS1 (little-endian):
  "MCS1", u16 версия=2, u16 резерв, s32 части, s32 вершины, s32 индексы, 6 x f32 габарит (min xyz, max xyz),
  таблица частей, вершины (7 x f32: pos xyz, normal xyz, id), индексы s32,
  блок освещения StandLighting ("LGT2", 5 x s32 счётчика 44/4/96/96/48, 44 LED окон, старты и длины
  4 групп знаков, 96 LED знаков, 96 точек ленты, 96 касательных, 96 нормалей, 48 x RGB усилений, 48 x K),
  s32 CRC32 всего предыдущего.
id частей: 1 — стенки и островки; 2..45 — вставки окон; 46..49 — вставки знаков; 50 — металл корпуса;
51 — ножки основания (светлый матовый пластик); 52..55 — подложки 3 мм углов 1..4; 60, 62, 63 — цвет нижней подсветки, лента и стол без геометрии в ассете.

Запуск: python tools/build_stand_bin.py
"""
import datetime
import hashlib
import json
import math
import os
import struct
import zlib

import numpy as np
import trimesh
from shapely.geometry import LineString, Point, Polygon
from shapely.ops import unary_union

PROJ = r"C:\Users\HOME_PC\Documents\мои чертежи\мак студио подставка-фильтр"
OUT_DIR = os.path.join(PROJ, "colorPicker", "assets")
STL = os.path.join(PROJ, "thingiverse", ".stl")
SIDE = os.path.join(STL, "боковая поверхность без вырезов")
SG = os.path.join(PROJ, "вырезы на боковой поверхности")
CREASE_DEG = 38.0
ID_BODY = 1
ID_WINDOW_FIRST = 2
ID_METAL = 50
ID_FOOT = 51
ID_BACKING_FIRST = 52
ID_BACKLIGHT = 60
ID_RIBBON = 62
ID_TABLE = 63
ID_COUNT = 64
K_MAX = 2.5
# Окна и подложки — крупные плоскости с широким рассеянием. Знаки печатаются из прозрачного PETG,
# который становится белым и мутным: рассеяние широкое (σ=6, a=0.35), без тёмных провалов между LED;
# мягкие светлые точки на знаках даёт отдельная узкая составляющая поля (hot-spot scattering в шейдере).
WINDOW_A_NARROW = 0.3
WINDOW_SIGMA_WIDE_MM = 25.0
SIGN_A_NARROW = 0.35
SIGN_SIGMA_WIDE_MM = 6.0
Z_WINDOW_MM = 4.0
Z_SIGN_MM = 2.1
SAMPLE_AREA_MM2 = 0.25
RIBBON_PLANE_DESIGN_Z = -82.5
# Лента нижней подсветки — на круговом креплении со скосом 45° внутри периметра, светит вниз-наружу
# в щель забора воздуха: глубина 10 мм от наружной кожи (смещение 5 мм внутрь от внутренней кожи 140 мм
# → r=135 на flats), высота 20 мм от нижнего торца основания y=−7 → y=13 (прорезь y=0…10, низ стенки y=10).
RIBBON_Y_RENDER = 13.0
RIBBON_INWARD_MM = 5.0
RIBBON_OUTER_DEPTH_MM = 10.0
RIBBON_THICKNESS_MM = 2.0
LIGHTING_TAG = b"LGT2"
SIGN_LED_RULES = {
    46: {"normal": (1.0, 0.0, 0.0), "point": lambda u, z: [137.9, u, z]},
    47: {"normal": (0.0, -1.0, 0.0), "point": lambda u, z: [u, -137.9, z]},
    48: {"normal": (-1.0, 0.0, 0.0), "point": lambda u, z: [-137.9, -u, z]},
    49: {"normal": (0.0, 1.0, 0.0), "point": lambda u, z: [-u, 137.9, z]},
}
SIGN_FOLDERS = [
    ("бесконечность", 46, "бесконечность", ["кусок_бесконечность_1.stl", "кусок_бесконечность_2.stl"]),
    ("замкнутый двойной интеграл", 47, "замкнутый_двойной_интеграл",
     ["кусок_замкнутый_двойной_интеграл_1.stl", "кусок_замкнутый_двойной_интеграл_2.stl",
      "кусок_замкнутый_двойной_интеграл_3.stl"]),
    ("лапласиан", 48, "лапласиан", ["кусок_лапласиан_1.stl"]),
    ("частная производная", 49, "частная_производная", ["кусок_частная_производная_1.stl"]),
]
WALL_FILES = [
    ("бесконечность", "стенка_плоская_1_с_вырезом_бесконечность.stl"),
    ("замкнутый двойной интеграл", "стенка_плоская_2_с_вырезом_замкнутый двойной интеграл.stl"),
    ("лапласиан", "стенка_плоская_3_с_вырезом_лапласиан.stl"),
    ("частная производная", "стенка_плоская_4_с_вырезом_частная производная.stl"),
]
CORNER_VARIANTS = {1: "02", 2: "06", 3: "07", 4: "11"}
SCRIPTS_DIR = os.path.join(SG, "угловые части", "расчет", "скрипты")
_INSERT_MATRICES = {}
_MODULES = {}
_BACKINGS = {}


def script_modules():
    """Ленивая загрузка CAD-модулей проекта (профиль стенки, панели, держатели LED)."""
    if not _MODULES:
        import sys
        if SCRIPTS_DIR not in sys.path:
            sys.path.insert(0, SCRIPTS_DIR)
        import corner_panels_geom as panels
        import build_led_all as led_all
        import corner_profile_geom as profile
        _MODULES.update(panels=panels, led_all=led_all, profile=profile)
    return _MODULES


def apply_matrix(matrix, points):
    return np.asarray(points, float) @ matrix[:3, :3].T + matrix[:3, 3]


def apply_rotation(matrix, vectors):
    return np.asarray(vectors, float) @ matrix[:3, :3].T


def backing_mesh(corner):
    """Подложка 3 мм угла из build_led_all.build_backing_3mm (координаты сборки, ось Z вверх)."""
    if corner not in _BACKINGS:
        mods = script_modules()
        rect = mods["panels"].plate_rect_actual(corner)
        _BACKINGS[corner] = mods["led_all"].build_backing_3mm(corner, rect)
    return _BACKINGS[corner].copy()


def corner_insert_path(corner, window):
    return os.path.join(SG, "угловые части", "угол %d" % corner, "склеиваемая панель угол %d" % corner,
                        "вставка_угол_%d_окно_%02d.stl" % (corner, window))


def sign_insert_path(folder, stem):
    return os.path.join(SG, folder, "вставка_%s_без_подложки.stl" % stem)


def sign_sketch_path(folder):
    return os.path.join(SG, folder, "крепление led " + folder,
                        "эскиз_крепления_led_%s.json" % folder.replace(" ", "_"))


def corner_holder_path(corner):
    return os.path.join(SG, "угловые части", "угол %d" % corner, "крепление led угол %d" % corner,
                        "параметры_держателя_угол_%d.json" % corner)


def wall_paths():
    paths = []
    for corner in range(1, 5):
        paths.append(os.path.join(SG, "угловые части", "расчет", "детали_углы",
                                  "стенка_угол_%d_вариант%s.stl" % (corner, CORNER_VARIANTS[corner])))
    for folder, wall in WALL_FILES:
        paths.append(os.path.join(SG, folder, wall))
    return paths


def backing_depth_stats(mesh, corner):
    """Глубины вершин подложки в координатах bend3: должны лежать на плоскостях w=0 и w=3."""
    mods = script_modules()
    p = mods["profile"].profiles()[corner]["outer"]
    ang = np.asarray(p["ang"], float)
    u_arr = np.asarray(p["U"], float)
    verts = np.asarray(mesh.vertices, float)
    ang_v = np.degrees(np.arctan2(verts[:, 1], verts[:, 0]))
    u_v = np.interp(ang_v, ang, u_arr)
    _, ro, ri = mods["profile"]._interp_theta_r(corner, u_v)
    scale = (np.asarray(ro) - np.asarray(ri)) / 5.0
    radial = np.hypot(verts[:, 0], verts[:, 1])
    w = 3.0 + (radial - np.asarray(ri)) / scale
    low = w[w < 1.5]
    high = w[w >= 1.5]
    if len(low) == 0 or len(high) == 0:
        raise SystemExit("Подложка угла %d не имеет двух поверхностей w=0 и w=3" % corner)
    thickness = float(np.median(high) - np.median(low))
    if float(low.max()) > 0.35 or float(high.min()) < 2.65 or abs(thickness - 3.0) > 0.15:
        raise SystemExit("Подложка угла %d: толщина по нормали не 3 мм (w=%.2f..%.2f), толщина %.2f"
                         % (corner, float(low.min()), float(high.max()), thickness))
    return {
        "w_back_mm": round(float(np.median(low)), 3),
        "w_front_mm": round(float(np.median(high)), 3),
        "normal_thickness_mm": round(thickness, 3),
    }


def insert_assembly_matrix(corner, window):
    """Матрица печать → сборка для STL вставки окна угла.

    Вставки в проекте лежат в печатных координатах (centered, наружная кожа вверх), а не в координатах сборки.
    Обратное преобразование — та же ортогональная рамка окна (касательная t, вертикаль k, нормаль n),
    что в скриптах угловых панелей (corner_panels_geom.print_transform_insert), со сдвигами по габариту вставки.
    Возвращает матрицу 4x4 из координат печатного STL в координаты сборки (ось Z вверх, как у Корпуса; далее MAIN).
    """
    if corner not in _INSERT_MATRICES:
        import sys
        if SCRIPTS_DIR not in sys.path:
            sys.path.insert(0, SCRIPTS_DIR)
        import corner_panels_geom as cp
        import corner_profile_geom as g
        from shapely.geometry import Polygon
        frames = {}
        for k in range(1, 12):
            coords = cp.offset_window(corner, k)[0]
            mesh = cp.mesh_insert_curved(corner, coords)
            c = Polygon(coords).centroid
            uc, zc = float(c.x), float(c.y)
            t, n = cp.local_frame(corner, uc)
            th, ro, ri = g._interp_theta_r(corner, np.array([uc]))
            p0 = np.array([ri[0] * np.cos(th[0]), ri[0] * np.sin(th[0]), zc])
            vert = np.array([0.0, 0.0, 1.0])
            rel = mesh.vertices - p0
            along = rel @ t
            up = rel[:, 2]
            depth = rel @ n
            shift = np.array([0.5 * (along.min() + along.max()), 0.5 * (up.min() + up.max()), depth.min()])
            basis = np.column_stack([t, vert, n])
            m = np.eye(4)
            m[:3, :3] = basis
            m[:3, 3] = p0 + basis @ shift
            frames[k] = m
        _INSERT_MATRICES[corner] = frames
    return _INSERT_MATRICES[corner][window]


def transform(origin, xaxis, yaxis):
    x = np.array(xaxis, float)
    y = np.array(yaxis, float)
    z = np.cross(x, y)
    m = np.eye(4)
    m[:3, 0] = x
    m[:3, 1] = y
    m[:3, 2] = z
    m[:3, 3] = np.array(origin, float)
    return m


IDENTITY = transform([0, 0, 0], [1, 0, 0], [0, 1, 0])
MAIN = transform([0, 93, 0], [1, 0, 0], [0, 0, -1])
BASE = transform([0, 47, 0], [1, 0, 0], [0, 0, 1])
SPACERS = [
    transform([102.5304832688106, 0.2, 102.53048327528818], [0, 0, 1], [0, 1, 0]),
    transform([-102.5304832688106, 0.2, 102.53048327528818], [1, 0, 0], [0, 1, 0]),
    transform([-102.5304832688106, 0.2, -102.5304832752882], [0, 0, 1], [0, 1, 0]),
    transform([102.5304832688106, 0.2, -102.5304832752882], [1, 0, 0], [0, 1, 0]),
    transform([102.5304832688106, 139.8, 102.53048327528818], [1, 0, 0], [0, -1, 0]),
    transform([-102.5304832688106, 139.8, 102.53048327528818], [0, 0, 1], [0, -1, 0]),
    transform([-102.5304832688106, 139.8, -102.5304832752882], [1, 0, 0], [0, -1, 0]),
    transform([102.5304832688106, 139.8, -102.5304832752882], [0, 0, 1], [0, -1, 0]),
]
COLUMNS = [
    transform([102.5304832688106, 28.2, 102.53048327528818], [1, 0, 0], [0, 1, 0]),
    transform([-102.5304832688106, 28.2, 102.53048327528818], [1, 0, 0], [0, 1, 0]),
    transform([-102.5304832688106, 28.2, -102.5304832752882], [1, 0, 0], [0, 1, 0]),
    transform([102.5304832688106, 28.2, -102.5304832752882], [1, 0, 0], [0, 1, 0]),
    transform([102.5304832688106, 111.8, 102.53048327528818], [1, 0, 0], [0, -1, 0]),
    transform([-102.5304832688106, 111.8, 102.53048327528818], [1, 0, 0], [0, -1, 0]),
    transform([-102.5304832688106, 111.8, -102.5304832752882], [1, 0, 0], [0, -1, 0]),
    transform([102.5304832688106, 111.8, -102.5304832752882], [0, 0, 1], [0, -1, 0]),
]
# Ножки основания: 4 круглые детали Ø80×5 мм приклеены к низу основания под местами крепления колон,
# ось Z детали — вниз (плоскость склейки z=5 у основания y=−7, наружная сторона z=0 на y=−12).
FOOT_STL = os.path.join(PROJ, "основание-подставка", "ножка", "ножка.stl")
FEET = [
    transform([102.5304832688106, -12, 102.53048327528818], [1, 0, 0], [0, 0, -1]),
    transform([-102.5304832688106, -12, 102.53048327528818], [1, 0, 0], [0, 0, -1]),
    transform([-102.5304832688106, -12, -102.53048327528818], [1, 0, 0], [0, 0, -1]),
    transform([102.5304832688106, -12, -102.53048327528818], [1, 0, 0], [0, 0, -1]),
]


def parts_list():
    """Список (имя, путь к STL или готовый Trimesh, матрица 4x4, id части)."""
    items = []

    def add(name, source, matrix, part_id=ID_BODY):
        items.append((name, source, matrix, part_id))

    add("base", os.path.join(STL, "bottom_base.stl"), BASE, ID_METAL)
    add("base_insert", os.path.join(STL, "base_insert.stl"), BASE, ID_METAL)
    for i, matrix in enumerate(FEET):
        add("foot_%d" % (i + 1), FOOT_STL, matrix, ID_FOOT)
    for i, matrix in enumerate(SPACERS):
        add("spacer_%d" % (i + 1), os.path.join(STL, "stepped_spacer.stl"), matrix, ID_METAL)
    for i, matrix in enumerate(COLUMNS):
        add("column_%d" % (i + 1), os.path.join(STL, "magnetic_column.stl"), matrix, ID_METAL)
    internals = [
        ("clamp_1", "filter_clamp.stl", IDENTITY),
        ("clamp_2", "filter_clamp.stl", transform([0, 0, -55], [-1, 0, 0], [0, 1, 0])),
        ("vertical_spacer", "vertical_spacer.stl", transform([82.5, 82.5, -7], [1, 0, 0], [0, 1, 0])),
        ("mount_1", "top_cover_mount.stl", IDENTITY),
        ("mount_2", "top_cover_mount.stl", IDENTITY),
        ("fan_module", "fan_module.stl", IDENTITY),
        ("wire_cover", "wire_compartment_cover.stl", IDENTITY),
    ]
    for name, file, matrix in internals:
        add(name, os.path.join(STL, file), MAIN @ matrix, ID_METAL)
    for i in range(1, 5):
        add("housing_base_part_%d" % i, os.path.join(SIDE, "housing_base_part_%d.stl" % i), MAIN, ID_METAL)
    for corner in range(1, 5):
        add("wall_corner_%d" % corner,
            os.path.join(SG, "угловые части", "расчет", "детали_углы",
                         "стенка_угол_%d_вариант%s.stl" % (corner, CORNER_VARIANTS[corner])), MAIN, ID_BODY)
    for i, (folder, wall) in enumerate(WALL_FILES):
        add("wall_flat_%d" % (i + 1), os.path.join(SG, folder, wall), MAIN, ID_BODY)
    for folder, sign_id, stem, islands in SIGN_FOLDERS:
        add("вставка_знак_%s" % stem, sign_insert_path(folder, stem), MAIN, sign_id)
        for island in islands:
            add("island_%s" % island[:-4], os.path.join(SG, folder, island), MAIN, ID_BODY)
    for corner in range(1, 5):
        for window in range(1, 12):
            add("вставка_угол_%d_окно_%02d" % (corner, window), corner_insert_path(corner, window),
                MAIN @ insert_assembly_matrix(corner, window),
                ID_WINDOW_FIRST + (corner - 1) * 11 + window - 1)
    for corner in range(1, 5):
        add("подложка_угол_%d" % corner, backing_mesh(corner), MAIN, ID_BACKING_FIRST + corner - 1)
    return items


def split_normals(mesh):
    """Нормали вершин: сглаженные, но расщеплённые на рёбрах с двугранным углом больше CREASE_DEG."""
    vertices = [tuple(float(c) for c in v) for v in mesh.vertices]
    faces = mesh.faces
    normals = [tuple(float(c) for c in n) for n in mesh.face_normals]
    areas = [float(a) for a in mesh.area_faces]
    neighbors = [[int(f) for f in row if f >= 0] for row in mesh.vertex_faces]
    limit = math.cos(math.radians(CREASE_DEG))
    index = {}
    out_positions = []
    out_normals = []
    out_faces = []
    for fi in range(len(faces)):
        normal = normals[fi]
        corner = []
        for vi in faces[fi]:
            ax = ay = az = 0.0
            for fj in neighbors[vi]:
                other = normals[fj]
                if other[0] * normal[0] + other[1] * normal[1] + other[2] * normal[2] >= limit:
                    weight = areas[fj]
                    ax += other[0] * weight
                    ay += other[1] * weight
                    az += other[2] * weight
            length = math.sqrt(ax * ax + ay * ay + az * az)
            if length < 1e-12:
                ax, ay, az = normal
            else:
                ax, ay, az = ax / length, ay / length, az / length
            px, py, pz = vertices[vi]
            key = (round(px, 3), round(py, 3), round(pz, 3), round(ax, 3), round(ay, 3), round(az, 3))
            at = index.get(key)
            if at is None:
                at = len(out_positions)
                index[key] = at
                out_positions.append((px, py, pz))
                out_normals.append((ax, ay, az))
            corner.append(at)
        out_faces.append(corner)
    return np.array(out_positions), np.array(out_normals), np.array(out_faces, dtype=np.int64)


def sha256(path):
    digest = hashlib.sha256()
    with open(path, "rb") as handle:
        digest.update(handle.read())
    return digest.hexdigest()


def ray_contour(geom, samples=360, radius=400.0):
    """Первое пересечение радиальных лучей из оси с границей полигона, углы 0..359° по порядку."""
    boundary = geom.boundary
    points = []
    for deg in range(samples):
        a = math.radians(deg)
        line = LineString([(0.0, 0.0), (radius * math.cos(a), radius * math.sin(a))])
        inter = line.intersection(boundary)
        if inter.is_empty:
            raise SystemExit("Луч контура под %d° не пересёк границу" % deg)
        candidates = []
        geoms = list(inter.geoms) if hasattr(inter, "geoms") else [inter]
        for g in geoms:
            if g.geom_type == "Point":
                candidates.append((g.x, g.y))
            elif g.geom_type == "MultiPoint":
                candidates.extend((p.x, p.y) for p in g.geoms)
            elif g.geom_type in ("LineString", "LinearRing"):
                candidates.extend((x, y) for x, y in g.coords)
            elif g.geom_type == "MultiLineString":
                for sub in g.geoms:
                    candidates.extend((x, y) for x, y in sub.coords)
        if not candidates:
            raise SystemExit("Луч контура под %d° не дал точек" % deg)
        best = min(candidates, key=lambda p: p[0] * p[0] + p[1] * p[1])
        points.append([float(best[0]), float(best[1])])
    return points


def resample_closed(points, count):
    """Равномерная выборка count точек по длине замкнутой ломаной (по часовой стрелке от первой точки)."""
    arr = np.asarray(points, float)
    closed = np.vstack([arr, arr[0]])
    seg = np.linalg.norm(np.diff(closed, axis=0), axis=1)
    cum = np.r_[0.0, np.cumsum(seg)]
    total = float(cum[-1])
    result = []
    for k in range(count):
        s = total * k / count
        idx = int(np.searchsorted(cum, s, side="right") - 1)
        idx = min(max(idx, 0), len(seg) - 1)
        if seg[idx] <= 1e-12:
            result.append(closed[idx])
            continue
        t = (s - cum[idx]) / seg[idx]
        result.append(closed[idx] + (closed[idx + 1] - closed[idx]) * t)
    return np.asarray(result, float)


def sample_triangles(vertices, normals, faces, selector):
    """Детерминированная сетка точек по выбранным треугольникам (без ГСЧ), площадь на точку ~SAMPLE_AREA_MM2."""
    pts = []
    nrm = []
    face_indices = np.nonzero(selector)[0]
    for face_idx in face_indices:
        fi = faces[face_idx]
        tri = vertices[fi]
        area = 0.5 * float(np.linalg.norm(np.cross(tri[1] - tri[0], tri[2] - tri[0])))
        k = max(1, int(math.ceil(area / SAMPLE_AREA_MM2)))
        base = int(face_idx) % 7
        for j in range(k):
            u = (0.5 + (j + base) * 0.6180339887498949) % 1.0
            v = (0.5 + (j * 3 + base) * 0.4142135623730951) % 1.0
            if u + v > 1.0:
                u, v = 1.0 - u, 1.0 - v
            w = 1.0 - u - v
            pts.append(u * tri[0] + v * tri[1] + w * tri[2])
            nrm.append(normals[face_idx])
    return np.asarray(pts, float), np.asarray(nrm, float)


def sample_triangles_interpolated(vertices, corner_normals, faces, selector):
    """То же, но нормаль точки интерполируется по угловым сглаженным нормальам (как в шейдере рендера)."""
    pts = []
    nrm = []
    for fi in faces[selector]:
        tri = vertices[fi]
        tri_n = corner_normals[fi]
        area = 0.5 * float(np.linalg.norm(np.cross(tri[1] - tri[0], tri[2] - tri[0])))
        k = max(1, int(math.ceil(area / SAMPLE_AREA_MM2)))
        base = int(fi[0]) % 7
        for j in range(k):
            u = (0.5 + (j + base) * 0.6180339887498949) % 1.0
            v = (0.5 + (j * 3 + base) * 0.4142135623730951) % 1.0
            if u + v > 1.0:
                u, v = 1.0 - u, 1.0 - v
            w = 1.0 - u - v
            pts.append(u * tri[0] + v * tri[1] + w * tri[2])
            n = u * tri_n[0] + v * tri_n[1] + w * tri_n[2]
            length = float(np.linalg.norm(n))
            nrm.append(n / length if length > 1e-9 else tri_n[0])
    return np.asarray(pts, float), np.asarray(nrm, float)


def field_sum(sample_pts, sample_normals, leds, a_narrow, sigma, z_kernel):
    """Поле точечных источников по T2.7: a*N(d;z)+(1-a)*exp(-d^2/(2 sigma^2)), z фиксирована по типу вставки."""
    total = np.zeros(len(sample_pts))
    zz = z_kernel * z_kernel
    z3 = zz * z_kernel
    for led in leds:
        vec = sample_pts - np.asarray(led, float)
        r2 = np.sum(vec * vec, axis=1)
        z_perp = np.sum(vec * sample_normals, axis=1)
        d2 = np.maximum(0.0, r2 - z_perp * z_perp)
        narrow = z3 / ((d2 + zz) ** 1.5)
        wide = np.exp(-d2 / (2.0 * sigma * sigma))
        total += a_narrow * narrow + (1.0 - a_narrow) * wide
    return total


def mesh_group_distance(stl_path, matrices, stations):
    src = trimesh.load(stl_path, process=True, force="mesh")
    best = 1e9
    for mat in matrices:
        verts = apply_matrix(mat, src.vertices)
        tm = trimesh.Trimesh(vertices=verts, faces=src.faces.copy(), process=False)
        _, dist, _ = trimesh.proximity.closest_point(tm, stations)
        best = min(best, float(np.min(dist)))
    return best


def build_lighting_info():
    """Точечные LED, контур ленты и нормализация поля по T2 §4–7; возвращает (блок байт, метаданные, K/усиления)."""
    mods = script_modules()
    led_all = mods["led_all"]
    profile = mods["profile"]

    window_leds = np.zeros((44, 3), float)
    corner_led_ids = {}
    corner_rays = {}
    for corner in range(1, 5):
        params = json.load(open(corner_holder_path(corner), encoding="utf-8"))
        chain = params["цепочка_соединения"]
        led_ids = sorted(int(item["led"]) for item in chain)
        if led_ids != list(range(1, 12)):
            raise SystemExit("Угол %d: ожидались LED 1..11 по одному, получено %s" % (corner, led_ids))
        corner_led_ids["угол %d" % corner] = [int(item["led"]) for item in chain]
        hits = 0
        for item in chain:
            led = int(item["led"])
            u = float(item["center_uz"][0])
            z = float(item["center_uz"][1])
            p_design = led_all.bend3(corner, np.array([u]), np.array([z]), np.array([-1.0]))[0]
            window_leds[(corner - 1) * 11 + led - 1] = apply_matrix(MAIN, p_design)
            theta, _, _ = profile._interp_theta_r(corner, np.array([u]))
            angle = float(theta[0])
            direction = np.array([math.cos(angle), math.sin(angle), 0.0])
            insert = trimesh.load(corner_insert_path(corner, led), process=True, force="mesh")
            ins_m = insert_assembly_matrix(corner, led)
            verts = apply_matrix(ins_m, insert.vertices)
            tm = trimesh.Trimesh(vertices=verts, faces=insert.faces.copy(), process=False)
            locs, _, tri_idx = tm.ray.intersects_location(p_design[None, :], direction[None, :], multiple_hits=True)
            if len(locs) > 0 and any(float(tm.face_normals[t] @ direction) > 0.5 for t in tri_idx):
                hits += 1
        if hits != 11:
            raise SystemExit("Угол %d: луч наружу попал в наружную грань вставки только %d/11" % (corner, hits))
        corner_rays["угол %d" % corner] = hits

    sign_leds = []
    sign_starts = []
    sign_counts = []
    sign_rays = {}
    cursor = 0
    for folder, sign_id, stem, _ in SIGN_FOLDERS:
        rule = SIGN_LED_RULES[sign_id]
        sketch = json.load(open(sign_sketch_path(folder), encoding="utf-8"))
        cups = sketch["стаканы"]
        insert = trimesh.load(sign_insert_path(folder, stem), process=True, force="mesh")
        nd = np.asarray(rule["normal"], float)
        hits = 0
        for cup in cups:
            p_design = np.asarray(rule["point"](float(cup["u"]), float(cup["z"])), float)
            sign_leds.append(apply_matrix(MAIN, p_design))
            locs, _, tri_idx = insert.ray.intersects_location(p_design[None, :], nd[None, :], multiple_hits=True)
            if len(locs) > 0 and any(float(insert.face_normals[t] @ nd) > 0.5 for t in tri_idx):
                hits += 1
        if hits != len(cups):
            raise SystemExit("Знак %s: луч наружу попал в наружную грань вставки %d/%d"
                             % (stem, hits, len(cups)))
        sign_starts.append(cursor)
        sign_counts.append(len(cups))
        sign_rays["вставка_знак_%s" % stem] = {"hits": hits, "count": len(cups)}
        cursor += len(cups)
    if cursor != 96:
        raise SystemExit("Всего LED знаков должно быть 96, получено %d" % cursor)
    sign_leds = np.asarray(sign_leds, float)

    walls = [trimesh.load(p, process=True, force="mesh") for p in wall_paths()]
    whole = trimesh.util.concatenate(walls)
    section = whole.section(plane_origin=[0.0, 0.0, RIBBON_PLANE_DESIGN_Z], plane_normal=[0.0, 0.0, 1.0])
    if len(section.discrete) == 0:
        raise SystemExit("Сечение стенок для ленты пустое")
    rings = [Polygon(np.asarray(q)[:, :2]).buffer(0) for q in section.discrete]
    inner_pts = ray_contour(unary_union(rings), 360)
    inner_poly = Polygon(inner_pts).buffer(0)
    if inner_poly.geom_type != "Polygon" or not inner_poly.is_valid:
        raise SystemExit("Внутренний контур сечения стенок не полигон")
    offset = inner_poly.buffer(-RIBBON_INWARD_MM).buffer(0)
    if offset.geom_type != "Polygon" or not offset.is_valid or offset.area <= 0:
        raise SystemExit("Контур ленты после смещения внутрь на %.1f мм не полигон" % RIBBON_INWARD_MM)
    resampled = resample_closed(ray_contour(offset, 360), 96)
    points = np.zeros((96, 3), float)
    tangents = np.zeros((96, 3), float)
    normals = np.zeros((96, 3), float)
    for k in range(96):
        points[k] = [resampled[k, 0], RIBBON_Y_RENDER, -resampled[k, 1]]
    for k in range(96):
        prev = points[(k - 1) % 96]
        nxt = points[(k + 1) % 96]
        tangent = np.array([nxt[0] - prev[0], 0.0, nxt[2] - prev[2]])
        length = float(np.linalg.norm(tangent))
        if length < 1e-9:
            raise SystemExit("Станция ленты %d вырождена" % k)
        tangent /= length
        radial = np.array([points[k, 0], 0.0, points[k, 2]])
        radial /= float(np.linalg.norm(radial))
        perp = np.array([-tangent[2], 0.0, tangent[0]])
        if float(perp @ radial) < 0.0:
            perp = -perp
        normal = perp + np.array([0.0, -1.0, 0.0])
        normal /= float(np.linalg.norm(normal))
        tangents[k] = tangent
        normals[k] = normal
    wall_gaps = [float(inner_poly.exterior.distance(Point(float(p[0]), float(p[1])))) for p in resampled]
    wall_gap_min = min(wall_gaps)
    if wall_gap_min < 4.0 or not all(inner_poly.contains(Point(float(p[0]), float(p[1]))) for p in resampled):
        raise SystemExit("Станции ленты задевают стенку или вышли за внутренний контур: зазор %.3f мм"
                         % wall_gap_min)
    wall_bottom_y = float(apply_matrix(MAIN, whole.vertices)[:, 1].min())
    if not (wall_bottom_y < RIBBON_Y_RENDER < 120.0):
        raise SystemExit("Лента не внутри корпуса выше прорези: y=%.2f, низ стенки y=%.2f"
                         % (RIBBON_Y_RENDER, wall_bottom_y))
    base_src = trimesh.load(os.path.join(STL, "bottom_base.stl"), process=True, force="mesh")
    base_render = trimesh.Trimesh(vertices=apply_matrix(BASE, base_src.vertices),
                                  faces=base_src.faces.copy(), process=False)
    _, base_dist_arr, _ = trimesh.proximity.closest_point(base_render, points)
    base_dist = float(np.min(base_dist_arr))
    spacers_dist = mesh_group_distance(os.path.join(STL, "stepped_spacer.stl"), SPACERS, points)
    columns_dist = mesh_group_distance(os.path.join(STL, "magnetic_column.stl"), COLUMNS, points)
    if base_dist < 6.0 or spacers_dist < 6.0 or columns_dist < 6.0:
        raise SystemExit("Лента задевает основание/проставки/столбики: основание %.2f мм, "
                         "проставки %.2f мм, столбики %.2f мм" % (base_dist, spacers_dist, columns_dist))

    norm_by_name = {}
    gains = []
    contrast = []
    window_k = []
    for corner in range(1, 5):
        for window in range(1, 12):
            idx = (corner - 1) * 11 + window - 1
            mesh = trimesh.load(corner_insert_path(corner, window), process=True, force="mesh")
            matrix = MAIN @ insert_assembly_matrix(corner, window)
            verts = apply_matrix(matrix, mesh.vertices)
            tm = trimesh.Trimesh(vertices=verts, faces=mesh.faces.copy(), process=False)
            fn = tm.face_normals
            cen = tm.triangles_center
            radial = np.stack([cen[:, 0], np.zeros(len(cen)), cen[:, 2]], axis=1)
            radial /= np.linalg.norm(radial, axis=1)[:, None]
            dots = np.sum(fn * radial, axis=1)
            sel = dots > 0.7
            if not sel.any() and (dots < -0.7).any():
                fn = -fn
                sel = dots < -0.7
            if not sel.any():
                raise SystemExit("Окно %d угла %d: не найдена наружная кожа вставки" % (window, corner))
            sp_pos, sp_nrm, sp_faces = split_normals(tm)
            pts, nrm = sample_triangles_interpolated(sp_pos, sp_nrm, sp_faces, sel)
            field = field_sum(pts, nrm, [window_leds[idx]], WINDOW_A_NARROW, WINDOW_SIGMA_WIDE_MM, Z_WINDOW_MM)
            median = float(np.median(field))
            peak = float(np.max(field))
            k = peak / median if median > 0 else 0.0
            if not (median > 0 and k <= K_MAX + 1e-6):
                raise SystemExit("Нормализация окна %d угла %d даёт K=%.3f > K_max %.2f"
                                 % (window, corner, k, K_MAX))
            gain = [1.0 / median] * 3
            gains.extend(gain)
            contrast.append(k)
            window_k.append(k)
            name = "вставка_угол_%d_окно_%02d" % (corner, window)
            norm_by_name[name] = {
                "median_field": round(median, 5),
                "peak_field": round(peak, 5),
                "K": round(k, 3),
                "gain_rgb": [round(float(g), 5) for g in gain],
            }

    sign_k = []
    for s, (folder, sign_id, stem, _) in enumerate(SIGN_FOLDERS):
        leds = sign_leds[sign_starts[s]:sign_starts[s] + sign_counts[s]]
        mesh = trimesh.load(sign_insert_path(folder, stem), process=True, force="mesh")
        verts = apply_matrix(MAIN, mesh.vertices)
        tm = trimesh.Trimesh(vertices=verts, faces=mesh.faces.copy(), process=False)
        fn = tm.face_normals
        ndir = apply_rotation(MAIN, np.asarray(SIGN_LED_RULES[sign_id]["normal"], float))
        dots = fn @ ndir
        sel = dots > 0.7
        if not sel.any() and (dots < -0.7).any():
            fn = -fn
            sel = dots < -0.7
        if not sel.any():
            raise SystemExit("Знак %s: не найдена наружная грань вставки" % stem)
        pts, nrm = sample_triangles(verts, fn, tm.faces, sel)
        field = field_sum(pts, nrm, leds, SIGN_A_NARROW, SIGN_SIGMA_WIDE_MM, Z_SIGN_MM)
        median = float(np.median(field))
        peak = float(np.max(field))
        k = peak / median if median > 0 else 0.0
        if not (median > 0 and k <= K_MAX + 1e-6):
            raise SystemExit("Нормализация знака %s даёт K=%.3f > K_max %.2f" % (stem, k, K_MAX))
        gain = [1.0 / median] * 3
        gains.extend(gain)
        contrast.append(k)
        sign_k.append(k)
        name = "вставка_знак_%s" % stem
        norm_by_name[name] = {
            "median_field": round(median, 5),
            "peak_field": round(peak, 5),
            "K": round(k, 3),
            "gain_rgb": [round(float(g), 5) for g in gain],
        }
    gains = np.asarray(gains, float).reshape(48, 3)
    contrast = np.asarray(contrast, float)

    block = bytearray()
    block += LIGHTING_TAG
    block += struct.pack("<iiiii", 44, 4, 96, 96, 48)
    block += window_leds.astype("<f4").reshape(-1).tobytes()
    block += struct.pack("<4i", *sign_starts)
    block += struct.pack("<4i", *sign_counts)
    block += sign_leds.astype("<f4").reshape(-1).tobytes()
    block += points.astype("<f4").reshape(-1).tobytes()
    block += tangents.astype("<f4").reshape(-1).tobytes()
    block += normals.astype("<f4").reshape(-1).tobytes()
    block += gains.astype("<f4").reshape(-1).tobytes()
    block += contrast.astype("<f4").reshape(-1).tobytes()
    if len(block) != 5960:
        raise SystemExit("Размер блока освещения %d вместо 5960" % len(block))

    lighting_meta = {
        "window_leds": 44,
        "sign_leds": 96,
        "ribbon_stations": 96,
        "sign_groups": {
            "вставка_знак_%s" % stem: {"start": int(sign_starts[s]), "count": int(sign_counts[s])}
            for s, (_, _, stem, _) in enumerate(SIGN_FOLDERS)
        },
        "ribbon_contour": [[round(float(points[k, 0]), 3), round(float(points[k, 2]), 3)] for k in range(96)],
        "ribbon": {
            "y_render_mm": RIBBON_Y_RENDER,
            "flat_radial_range_mm": [134.0, 136.0],
            "thickness_mm": RIBBON_THICKNESS_MM,
            "plane_design_z_mm": RIBBON_PLANE_DESIGN_Z,
            "inward_mm": RIBBON_INWARD_MM,
            "outer_depth_mm": RIBBON_OUTER_DEPTH_MM,
            "placement": "круговое крепление со скосом 45°, лента светит вниз-наружу в щель забора воздуха",
            "height_from_bottom_mm": round(RIBBON_Y_RENDER - (-7.0), 3),
            "mount_tilt_deg": 45.0,
            "wall_min_gap_mm": round(wall_gap_min, 3),
            "base_min_gap_mm": round(base_dist, 3),
            "columns_min_gap_mm": round(columns_dist, 3),
            "spacers_min_gap_mm": round(spacers_dist, 3),
            "wall_bottom_y_mm": round(wall_bottom_y, 3),
            "slit_y_render_mm": [0.0, 10.0],
        },
        "normalization": {
            "window": {"a_narrow": WINDOW_A_NARROW, "sigma_wide_mm": WINDOW_SIGMA_WIDE_MM, "z_mm": Z_WINDOW_MM},
            "sign": {"a_narrow": SIGN_A_NARROW, "sigma_wide_mm": SIGN_SIGMA_WIDE_MM, "z_mm": Z_SIGN_MM},
            "a_narrow": WINDOW_A_NARROW,
            "sigma_wide_mm": WINDOW_SIGMA_WIDE_MM,
            "z_window_mm": Z_WINDOW_MM,
            "z_sign_mm": Z_SIGN_MM,
            "k_max": K_MAX,
            "k_max_window": round(max(window_k), 3),
            "k_max_sign": round(max(sign_k), 3),
            "k_max_actual": round(float(contrast.max()), 3),
            "sample_area_mm2": SAMPLE_AREA_MM2,
        },
        "checks": {
            "corner_leds_unique": corner_led_ids,
            "corner_rays_outer": {"per_corner": corner_rays, "total": int(sum(corner_rays.values()))},
            "sign_rays_outer": {"per_sign": sign_rays,
                                "total": int(sum(v["hits"] for v in sign_rays.values()))},
        },
    }
    return bytes(block), lighting_meta, norm_by_name


def main():
    items = parts_list()
    for _, source, _, _ in items:
        if isinstance(source, str) and not os.path.exists(source):
            raise SystemExit("Нет файла: %s" % source)
    table = b""
    vertex_chunks = []
    index_chunks = []
    infos = []
    backing_checks = {}
    vertex_total = 0
    index_total = 0
    all_min = np.array([1e9, 1e9, 1e9])
    all_max = np.array([-1e9, -1e9, -1e9])
    for name, source, matrix, part_id in items:
        if isinstance(source, str):
            mesh = trimesh.load(source, process=True, force="mesh")
        else:
            mesh = source.copy()
        if mesh.is_watertight and mesh.volume < 0:
            mesh.invert()
        if ID_BACKING_FIRST <= part_id <= ID_BACKING_FIRST + 3:
            corner = part_id - ID_BACKING_FIRST + 1
            bodies = len(mesh.split(only_watertight=False))
            if not mesh.is_watertight or bodies != 1 or mesh.volume <= 0:
                raise SystemExit("Подложка угла %d: watertight=%s тел=%d объём=%.1f"
                                 % (corner, mesh.is_watertight, bodies, float(mesh.volume)))
            depth_stats = backing_depth_stats(mesh, corner)
            backing_checks["угол %d" % corner] = {
                "watertight": True,
                "bodies": bodies,
                "volume_mm3": round(float(mesh.volume), 1),
                "w_back_mm": depth_stats["w_back_mm"],
                "w_front_mm": depth_stats["w_front_mm"],
                "normal_thickness_mm": depth_stats["normal_thickness_mm"],
            }
        positions, normals, faces = split_normals(mesh)
        positions = positions @ matrix[:3, :3].T + matrix[:3, 3]
        normals = normals @ matrix[:3, :3].T
        part_min = positions.min(axis=0)
        part_max = positions.max(axis=0)
        all_min = np.minimum(all_min, part_min)
        all_max = np.maximum(all_max, part_max)
        encoded = name.encode("utf-8")
        table += struct.pack("<H", len(encoded)) + encoded
        table += struct.pack("<iiiii", part_id, vertex_total, len(positions), index_total, int(faces.size))
        ids = np.full((len(positions), 1), float(part_id))
        vertex_chunks.append(np.hstack([positions, normals, ids]).astype("<f4").tobytes())
        index_chunks.append((faces + vertex_total).astype("<i4").tobytes())
        if isinstance(source, str):
            source_label = os.path.relpath(source, PROJ)
            source_sha = sha256(source)
        else:
            source_label = "build_led_all.build_backing_3mm + corner_panels_geom.plate_rect_actual"
            source_sha = None
        infos.append({
            "name": name,
            "id": part_id,
            "source": source_label,
            "sha256": source_sha,
            "vertices": int(len(positions)),
            "triangles": int(len(faces)),
            "min": [round(float(v), 3) for v in part_min],
            "max": [round(float(v), 3) for v in part_max],
        })
        vertex_total += int(len(positions))
        index_total += int(faces.size)

    # --- проверки ---
    ids = [info["id"] for info in infos]
    for needed in list(range(2, 50)) + list(range(ID_BACKING_FIRST, ID_BACKING_FIRST + 4)):
        count = ids.count(needed)
        if count != 1:
            raise SystemExit("Часть с id %d встречается %d раз, а нужна ровно одна" % (needed, count))
    if ids.count(ID_BODY) < 1 or ids.count(ID_METAL) < 1:
        raise SystemExit("В ассете нет частей материалов стенок (id 1) или металла (id %d)" % ID_METAL)
    if ids.count(ID_FOOT) != 4:
        raise SystemExit("В ассете должно быть 4 ножки (id %d), найдено %d" % (ID_FOOT, ids.count(ID_FOOT)))
    for synthetic in (56, 57, 58, 59, ID_BACKLIGHT, 61, ID_RIBBON, ID_TABLE):
        if synthetic in ids:
            raise SystemExit("Синтетический id %d не должен иметь геометрии в ассете" % synthetic)
    size = all_max - all_min
    if not (280 <= size[0] <= 300 and 280 <= size[2] <= 300 and 120 <= size[1] <= 200):
        raise SystemExit("Габарит модели неожиданный (X, Y, Z): %s" % size.tolist())
    corners = {}
    for info in infos:
        if info["name"].startswith("wall_corner_"):
            corners[int(info["name"].rsplit("_", 1)[1])] = (np.array(info["min"]), np.array(info["max"]))
    for info in infos:
        if info["name"].startswith("вставка_угол_"):
            corner = int(info["name"].split("_")[2])
            center = (np.array(info["min"]) + np.array(info["max"])) * 0.5
            low, high = corners[corner]
            if np.any(center < low - 3) or np.any(center > high + 3):
                raise SystemExit("Вставка %s оказалась вне своего угла — проверь её координаты" % info["name"])

    lighting_block, lighting_meta, norm_by_name = build_lighting_info()
    for info in infos:
        entry = norm_by_name.get(info["name"])
        if entry is not None:
            info.update(entry)
    lighting_meta["checks"]["backings"] = backing_checks
    lighting_meta["materials"] = {
        "walls_id": ID_BODY,
        "metal_id": ID_METAL,
        "foot_id": ID_FOOT,
        "backing_first_id": ID_BACKING_FIRST,
        "synthetic_ids": {"backlight_color": ID_BACKLIGHT, "ribbon": ID_RIBBON, "table": ID_TABLE},
        "id_count": ID_COUNT,
    }

    header = struct.pack("<4sHHiii", b"MCS1", 2, 0, len(items), vertex_total, index_total)
    header += struct.pack("<6f", float(all_min[0]), float(all_min[1]), float(all_min[2]),
                          float(all_max[0]), float(all_max[1]), float(all_max[2]))
    payload = (header + table + b"".join(vertex_chunks) + b"".join(index_chunks) + lighting_block)
    data = payload + struct.pack("<I", zlib.crc32(payload) & 0xFFFFFFFF)

    os.makedirs(OUT_DIR, exist_ok=True)
    with open(os.path.join(OUT_DIR, "stand.bin"), "wb") as handle:
        handle.write(data)
    meta = {
        "format": "MCS1",
        "version": 2,
        "created": datetime.date.today().isoformat(),
        "source_scene": "вырезы на боковой поверхности/рассчет/скрипты/video_render.py",
        "crease_degrees": CREASE_DEG,
        "parts": len(items),
        "vertices": vertex_total,
        "triangles": index_total // 3,
        "bytes": len(data),
        "bounds_min": [round(float(v), 3) for v in all_min],
        "bounds_max": [round(float(v), 3) for v in all_max],
        "window_leds": lighting_meta["window_leds"],
        "sign_leds": lighting_meta["sign_leds"],
        "ribbon_stations": lighting_meta["ribbon_stations"],
        "ribbon_contour": lighting_meta["ribbon_contour"],
        "ribbon": lighting_meta["ribbon"],
        "normalization": lighting_meta["normalization"],
        "materials": lighting_meta["materials"],
        "checks": lighting_meta["checks"],
        "items": infos,
    }
    with open(os.path.join(OUT_DIR, "stand_meta.json"), "w", encoding="utf-8") as handle:
        json.dump(meta, handle, ensure_ascii=False, indent=2)
    print("stand.bin v2: parts=%d vertices=%d triangles=%d bytes=%d"
          % (len(items), vertex_total, index_total // 3, len(data)))
    print("bounds min=%s max=%s" % (meta["bounds_min"], meta["bounds_max"]))
    print("lighting: window_leds=%d sign_leds=%d ribbon=%d K_max=%.2f (limit %.2f)"
          % (meta["window_leds"], meta["sign_leds"], meta["ribbon_stations"],
             meta["normalization"]["k_max_actual"], meta["normalization"]["k_max"]))
    print("ribbon gaps mm: wall=%.2f base=%.2f columns=%.2f spacers=%.2f (y=%.2f)"
          % (meta["ribbon"]["wall_min_gap_mm"], meta["ribbon"]["base_min_gap_mm"],
             meta["ribbon"]["columns_min_gap_mm"], meta["ribbon"]["spacers_min_gap_mm"],
             meta["ribbon"]["y_render_mm"]))


if __name__ == "__main__":
    main()
