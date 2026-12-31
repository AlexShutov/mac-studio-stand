# -*- coding: utf-8 -*-
"""_reversed: восстановление чертежа (истории операций КОМПАС) для вставок с подложкой 2 мм.

Алгоритм: из контуров знака (контур_<знак>.json -> plug) и кривых держателя
(кривые_держателя_<знак>.json -> loops.панель) строятся полилинии эскизов в локальных координатах
стандартных плоскостей КОМПАС; затем в КОМПАС создаётся нативная деталь:
1) эскиз пробки на наружной плоскости (offset=±145) + базовое выдавливание Base 5 мм вглубь;
2) эскиз подложки на внутренней плоскости (offset=±140) + Boss 2 мм вглубь в то же тело.
Итог: 1 тело, дерево из 2 операций (Base 5 мм + Boss 2 мм) и 2 эскизов вместо импортированной
«Операции без истории»; файл вставка_<знак>_с_подложкой_reversed.m3d.
Все параметры вынесены в константы ниже."""
import json, os, sys
from shapely.geometry import Polygon
sys.stdout.reconfigure(encoding="utf-8")
BASE = r"C:\Users\HOME_PC\Documents\мои чертежи\мак студио подставка-фильтр\вырезы на боковой поверхности"
OUT = os.path.join(BASE, "расчет", "скетчи_reversed", "reversed_sketches.json")
SIMPLIFY_TOL = 0.03
SIGNS = {
 "бесконечность": dict(folder="бесконечность", short="бесконечность", wn=1, inner="140", outer_offset=-145.0, inner_offset=-140.0, plane="yz", inward="-x", local=lambda u,z: [-round(z,3), -round(u,3)]),
 "замкнутый_двойной_интеграл": dict(folder="замкнутый двойной интеграл", short="замкнутый_двойной_интеграл", wn=2, inner="140", outer_offset=-145.0, inner_offset=-140.0, plane="xz", inward="+y", local=lambda u,z: [round(u,3), -round(z,3)]),
 "лапласиан": dict(folder="лапласиан", short="лапласиан", wn=3, inner="140", outer_offset=145.0, inner_offset=140.0, plane="yz", inward="+x", local=lambda u,z: [-round(z,3), round(u,3)]),
 "частная_производная": dict(folder="частная производная", short="частная_производная", wn=4, inner="140", outer_offset=145.0, inner_offset=140.0, plane="xz", inward="-y", local=lambda u,z: [-round(u,3), -round(z,3)]),
}
def ring_local(ring, local):
    pts = [local(float(u), float(z)) for u, z in ring]
    # drop duplicate consecutive points and closing duplicate
    out = []
    for p in pts:
        if not out or (abs(p[0]-out[-1][0]) > 1e-4 or abs(p[1]-out[-1][1]) > 1e-4):
            out.append(p)
    if len(out) > 1 and abs(out[0][0]-out[-1][0]) <= 1e-4 and abs(out[0][1]-out[-1][1]) <= 1e-4:
        out.pop()
    return out
def maybe_simplify(ring_world, tol):
    poly = Polygon(ring_world)
    if not poly.is_valid: return ring_world
    if len(ring_world) > 25:
        sp = poly.simplify(tol, preserve_topology=True)
        pts = list(sp.exterior.coords)[:-1]
        if len(pts) >= 3:
            return pts
    return ring_world
res = {}
for key, S in SIGNS.items():
    sd=os.path.join(BASE,S["folder"]); led=os.path.join(sd,"крепление led "+S["folder"])
    c=json.load(open(os.path.join(sd,"контур_%s.json"%S["short"]),encoding="utf-8"))
    P=json.load(open(os.path.join(led,"кривые_держателя_%s.json"%S["short"]),encoding="utf-8"))
    # plug loops: list of polygons, each ext + holes; preserve original points? simplify slightly
    plug=[]
    for poly in c["plug"]["polygons"]:
        ext=maybe_simplify([(float(u),float(z)) for u,z in poly["ext"]], SIMPLIFY_TOL)
        holes=[[(float(u),float(z)) for u,z in h] for h in poly.get("holes",[])]
        plug.append(dict(ext=ring_local(ext,S["local"]), holes=[ring_local(h,S["local"]) for h in holes]))
    panel=[]
    for poly in P["loops"]["панель"]:
        ext=maybe_simplify([(float(u),float(z)) for u,z in poly["ext"]], SIMPLIFY_TOL)
        holes=[[(float(u),float(z)) for u,z in h] for h in poly.get("holes",[])]
        panel.append(dict(ext=ring_local(ext,S["local"]), holes=[ring_local(h,S["local"]) for h in holes]))
    def net_area(polys):
        tot=0
        for p in polys:
            tot += Polygon(p["ext"]).area - sum(Polygon(h).area for h in p["holes"])
        return tot
    plug_area=net_area(plug); panel_area=net_area(panel)
    res[key]=dict(short=S["short"], folder=S["folder"], wn=S["wn"], plane=S["plane"], inward=S["inward"],
                  outer_offset=S["outer_offset"], inner_offset=S["inner_offset"], plug=plug, panel=panel,
                  plug_area=round(plug_area,2), panel_area=round(panel_area,2),
                  plug_area_orig=c["plug"]["area"])
    print(key, "plane",S["plane"],"outer_off",S["outer_offset"],"inner_off",S["inner_offset"],"inward",S["inward"])
    print("  plug pts", [[len(p["ext"])]+[len(h) for h in p["holes"]] for p in plug], "area",round(plug_area,2),"orig",c["plug"]["area"],"diff",round(plug_area-c["plug"]["area"],3))
    print("  panel pts", [[len(p["ext"])]+[len(h) for h in p["holes"]] for p in panel], "area",round(panel_area,2))
os.makedirs(os.path.dirname(OUT), exist_ok=True)
json.dump(res, open(OUT,"w",encoding="utf-8"), ensure_ascii=False, separators=(",",":"))
print("wrote",OUT, os.path.getsize(OUT))
