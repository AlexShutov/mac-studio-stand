# -*- coding: utf-8 -*-
"""Постобработка объединённых деталей «знак + подложка 2 мм»: проверка сетки и печатная ориентация (31.12.2026).
Читает вставка_<short>_с_подложкой.stl (в координатах сборки), пишет вставка_<short>_с_подложкой_печать.stl
(плоско на постели, толщина по Z, центр XY в нуле) и отчёт.
"""
import os, json, math
import numpy as np
import trimesh

BASE = r"C:\Users\HOME_PC\Documents\мои чертежи\мак студио подставка-фильтр\вырезы на боковой поверхности"
SIGNS = [
    ("бесконечность", "бесконечность", "∞"),
    ("замкнутый двойной интеграл", "замкнутый_двойной_интеграл", "∯"),
    ("лапласиан", "лапласиан", "∇²"),
    ("частная производная", "частная_производная", "∂"),
]


def load_axes(folder):
    files = [f for f in os.listdir(os.path.join(BASE, folder)) if f.startswith("контур_")]
    d = json.load(open(os.path.join(BASE, folder, files[0]), encoding="utf-8"))
    n = d.get("normal") or [1.0, 0.0, 0.0]
    u = d.get("u_axis") or [0.0, 1.0, 0.0]
    return np.array(n, float), np.array(u, float)


if __name__ == "__main__":
    report = []
    for folder, short, sym in SIGNS:
        sd = os.path.join(BASE, folder)
        n, u = load_axes(folder)
        p = os.path.join(sd, "вставка_%s_с_подложкой.stl" % short)
        m = trimesh.load(p, process=True, force="mesh")
        if not m.is_watertight:
            m.merge_vertices()
            m.process(validate=True)
        bb = m.bounds.copy()
        vol = float(m.volume)
        # world -> print: X=u_axis, Y=world Z, Z=normal (right-handed)
        ez = np.array([0.0, 0.0, 1.0])
        R = np.vstack([u, ez, n])  # rows: print X,Y,Z expressed from world axes
        if np.linalg.det(R) < 0:
            raise RuntimeError("left-handed print transform for %s" % sym)
        mp = m.copy()
        mp.vertices = mp.vertices @ R.T
        lo, hi = mp.bounds
        mp.apply_translation([-0.5 * (lo[0] + hi[0]), -0.5 * (lo[1] + hi[1]), -lo[2]])
        outp = os.path.join(sd, "вставка_%s_с_подложкой_печать.stl" % short)
        mp.export(outp)
        pbb = mp.bounds
        info = dict(знак=sym, файл_сборки=os.path.basename(p), файл_печати=os.path.basename(outp),
                    bounds_сборка=[[round(float(x), 3) for x in bb[0]], [round(float(x), 3) for x in bb[1]]],
                    bounds_печать=[[round(float(x), 3) for x in pbb[0]], [round(float(x), 3) for x in pbb[1]]],
                    thickness_мм=round(float(pbb[1][2] - pbb[0][2]), 3),
                    volume_мм3=round(vol, 1), watertight=bool(m.is_watertight), faces=int(len(m.faces)))
        print("%s: combined watertight=%s vol=%.1f bounds=%s print_thickness=%.2f" % (
            sym, info["watertight"], vol, info["bounds_сборка"], info["thickness_мм"]))
        report.append(info)
        # обновить параметры печати знака
        pp = os.path.join(sd, "параметры_печати.json")
        pj = json.load(open(pp, encoding="utf-8")) if os.path.exists(pp) else {}
        pj["объединенная_вставка_с_подложкой_2мм"] = info
        json.dump(pj, open(pp, "w", encoding="utf-8"), ensure_ascii=False, indent=2)
    out = os.path.join(BASE, "крепления led знаки", "объединенные_вставки_2мм_отчет.json")
    os.makedirs(os.path.dirname(out), exist_ok=True)
    json.dump(report, open(out, "w", encoding="utf-8"), ensure_ascii=False, indent=2)
    print("report:", out)
