# -*- coding: utf-8 -*-
"""Обновление сетки в 3MF печати держателей LED после подрезки у щели (30.12.2026).
Сохраняет настройки проекта Creality Print; заменяет только mesh в 3D/Objects/object_1.model.
"""
import os, re, zipfile, shutil
import numpy as np
import trimesh

BASE = r"C:\Users\HOME_PC\Documents\мои чертежи\мак студио подставка-фильтр\вырезы на боковой поверхности"
SIGNS = [
    ("бесконечность", "бесконечность"),
    ("замкнутый двойной интеграл", "замкнутый_двойной_интеграл"),
    ("лапласиан", "лапласиан"),
    ("частная производная", "частная_производная"),
]

if __name__ == "__main__":
    for folder, short in SIGNS:
        led = os.path.join(BASE, folder, "крепление led " + folder)
        stl = os.path.join(led, "держатель_led_%s_плоская.stl" % short)
        f3 = os.path.join(led, "печать_держатель_led_%s.3mf" % "бесконечность" if False else "печать_держатель_led_%s.3mf" % folder.split()[0])
        # точное имя 3mf ищем в папке
        cand = [f for f in os.listdir(led) if f.lower().endswith(".3mf")]
        if not cand:
            print("skip no 3mf", folder); continue
        f3 = os.path.join(led, cand[0])
        m = trimesh.load(stl, process=True, force="mesh")
        m.merge_vertices()
        lo, hi = m.bounds
        cz = 0.5 * (lo[2] + hi[2])  # старый 3MF хранит толщину по центру Z: -2.075..2.075
        verts = m.vertices.copy()
        verts[:, 0] -= 0.5 * (lo[0] + hi[0])
        verts[:, 1] -= 0.5 * (lo[1] + hi[1])
        verts[:, 2] -= cz
        z = zipfile.ZipFile(f3)
        items = [(i, z.read(i.filename)) for i in z.infolist()]
        z.close()
        out = []
        for info, data in items:
            if info.filename == "3D/Objects/object_1.model":
                s = data.decode("utf-8")
                # заменяем содержимое mesh, сохраняя заголовок и обёртку
                head = s[:s.index("<mesh>") + 6]
                tail = s[s.index("</mesh>"):]
                vlines = ['     <vertex x="%.6f" y="%.6f" z="%.6f"/>' % (x, y, zz) for x, y, zz in verts]
                tlines = ['     <triangle v1="%d" v2="%d" v3="%d"/>' % (int(a), int(b), int(c)) for a, b, c in m.faces]
                mesh = "\n    <vertices>\n" + "\n".join(vlines) + "\n    </vertices>\n    <triangles>\n" + "\n".join(tlines) + "\n    </triangles>\n   "
                data = (head + mesh + tail).encode("utf-8")
            out.append((info, data))
        tmp = f3 + ".tmp"
        zo = zipfile.ZipFile(tmp, "w", zipfile.ZIP_DEFLATED)
        for info, data in out:
            zi = zipfile.ZipInfo(info.filename, date_time=info.date_time)
            zi.compress_type = info.compress_type
            zi.external_attr = info.external_attr
            zo.writestr(zi, data)
        zo.close()
        os.replace(tmp, f3)
        print("updated 3MF", os.path.basename(f3), "verts", len(verts), "tris", len(m.faces),
              "bounds local z %.2f..%.2f" % (verts[:, 2].min(), verts[:, 2].max()))
