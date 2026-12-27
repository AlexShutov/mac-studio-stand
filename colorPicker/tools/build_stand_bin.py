#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Собирает colorPicker/assets/stand.bin (формат MCS1) из STL-деталей проекта.

Раскладка деталей та же, что в сцене видео-рендера проекта
(вырезы на боковой поверхности/рассчет/скрипты/video_render.py), поэтому модель стоит как в готовых рендерах.
Координаты: миллиметры, ось Y — вверх. Формат MCS1 (little-endian):
  "MCS1", u16 версия=1, u16 резерв, s32 части, s32 вершины, s32 индексы, 6 x f32 габарит (min xyz, max xyz),
  таблица частей, вершины (7 x f32: pos xyz, normal xyz, id), индексы s32, s32 CRC32 всего предыдущего.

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

PROJ = r"C:\Users\HOME_PC\Documents\мои чертежи\мак студио подставка-фильтр"
OUT_DIR = os.path.join(PROJ, "colorPicker", "assets")
STL = os.path.join(PROJ, "thingiverse", ".stl")
SIDE = os.path.join(STL, "боковая поверхность без вырезов")
SG = os.path.join(PROJ, "вырезы на боковой поверхности")
CREASE_DEG = 38.0
ID_BODY = 1
ID_WINDOW_FIRST = 2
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
    ("частная производная", "стенка_плоская_4_с_вырезом_частная_производная.stl"),
]
CORNER_VARIANTS = {1: "02", 2: "06", 3: "07", 4: "11"}
SCRIPTS_DIR = os.path.join(SG, "угловые части", "расчет", "скрипты")
_INSERT_MATRICES = {}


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


def parts_list():
    """Список (имя, путь к STL, матрица 4x4, id части)."""
    items = []

    def add(name, path, matrix, part_id=ID_BODY):
        items.append((name, path, matrix, part_id))

    add("base", os.path.join(STL, "bottom_base.stl"), BASE)
    for i, matrix in enumerate(SPACERS):
        add("spacer_%d" % (i + 1), os.path.join(STL, "stepped_spacer.stl"), matrix)
    for i, matrix in enumerate(COLUMNS):
        add("column_%d" % (i + 1), os.path.join(STL, "magnetic_column.stl"), matrix)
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
        add(name, os.path.join(STL, file), MAIN @ matrix)
    for i in range(1, 5):
        add("housing_base_part_%d" % i, os.path.join(SIDE, "housing_base_part_%d.stl" % i), MAIN)
    for corner in range(1, 5):
        add("wall_corner_%d" % corner,
            os.path.join(SG, "угловые части", "расчет", "детали_углы",
                         "стенка_угол_%d_вариант%s.stl" % (corner, CORNER_VARIANTS[corner])), MAIN)
    for i, (folder, wall) in enumerate(WALL_FILES):
        add("wall_flat_%d" % (i + 1), os.path.join(SG, folder, wall), MAIN)
    for folder, sign_id, stem, islands in SIGN_FOLDERS:
        add("sign_%s" % stem, os.path.join(SG, folder, "панель_PETG_%s.stl" % stem), MAIN, sign_id)
        for island in islands:
            add("island_%s" % island[:-4], os.path.join(SG, folder, island), MAIN)
    for corner in range(1, 5):
        for window in range(1, 12):
            add("вставка_угол_%d_окно_%02d" % (corner, window),
                os.path.join(SG, "угловые части", "угол %d" % corner, "склеиваемая панель угол %d" % corner,
                             "вставка_угол_%d_окно_%02d.stl" % (corner, window)),
                MAIN @ insert_assembly_matrix(corner, window),
                ID_WINDOW_FIRST + (corner - 1) * 11 + window - 1)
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


def main():
    items = parts_list()
    for _, path, _, _ in items:
        if not os.path.exists(path):
            raise SystemExit("Нет файла: %s" % path)
    table = b""
    vertex_chunks = []
    index_chunks = []
    infos = []
    vertex_total = 0
    index_total = 0
    all_min = np.array([1e9, 1e9, 1e9])
    all_max = np.array([-1e9, -1e9, -1e9])
    for name, path, matrix, part_id in items:
        mesh = trimesh.load(path, process=True, force="mesh")
        if mesh.is_watertight and mesh.volume < 0:
            mesh.invert()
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
        infos.append({
            "name": name,
            "id": part_id,
            "source": os.path.relpath(path, PROJ),
            "sha256": sha256(path),
            "vertices": int(len(positions)),
            "triangles": int(len(faces)),
            "min": [round(float(v), 3) for v in part_min],
            "max": [round(float(v), 3) for v in part_max],
        })
        vertex_total += int(len(positions))
        index_total += int(faces.size)

    # --- проверки ---
    ids = [info["id"] for info in infos]
    for needed in range(2, 50):
        count = ids.count(needed)
        if count != 1:
            raise SystemExit("Часть с id %d встречается %d раз, а нужна ровно одна" % (needed, count))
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

    header = struct.pack("<4sHHiii", b"MCS1", 1, 0, len(items), vertex_total, index_total)
    header += struct.pack("<6f", float(all_min[0]), float(all_min[1]), float(all_min[2]),
                          float(all_max[0]), float(all_max[1]), float(all_max[2]))
    payload = header + table + b"".join(vertex_chunks) + b"".join(index_chunks)
    data = payload + struct.pack("<I", zlib.crc32(payload) & 0xFFFFFFFF)

    os.makedirs(OUT_DIR, exist_ok=True)
    with open(os.path.join(OUT_DIR, "stand.bin"), "wb") as handle:
        handle.write(data)
    meta = {
        "format": "MCS1",
        "created": datetime.date.today().isoformat(),
        "source_scene": "вырезы на боковой поверхности/рассчет/скрипты/video_render.py",
        "crease_degrees": CREASE_DEG,
        "parts": len(items),
        "vertices": vertex_total,
        "triangles": index_total // 3,
        "bytes": len(data),
        "bounds_min": [round(float(v), 3) for v in all_min],
        "bounds_max": [round(float(v), 3) for v in all_max],
        "items": infos,
    }
    with open(os.path.join(OUT_DIR, "stand_meta.json"), "w", encoding="utf-8") as handle:
        json.dump(meta, handle, ensure_ascii=False, indent=2)
    print("stand.bin: parts=%d vertices=%d triangles=%d bytes=%d"
          % (len(items), vertex_total, index_total // 3, len(data)))
    print("bounds min=%s max=%s" % (meta["bounds_min"], meta["bounds_max"]))


if __name__ == "__main__":
    main()
