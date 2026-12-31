# -*- coding: utf-8 -*-
"""FreeCAD-построение точных тел держателя LED и подложки 2,0 мм для знаков (31.12.2026).
Читает кривые_держателя_<short>.json, пишет STEP/FCStd в папки крепление led знак.
"""
import os, sys, json, time, traceback
import FreeCAD as App, Part, MeshPart

BASE = r"C:\Users\HOME_PC\Documents\мои чертежи\мак студио подставка-фильтр\вырезы на боковой поверхности"
SIGNS = [
    ("бесконечность", "бесконечность", "∞"),
    ("замкнутый двойной интеграл", "замкнутый_двойной_интеграл", "∯"),
    ("лапласиан", "лапласиан", "∇²"),
    ("частная производная", "частная_производная", "∂"),
]
LOG = r"C:\Users\HOME_PC\Documents\llm\signled\fc_sign_led.log"
os.makedirs(os.path.dirname(LOG), exist_ok=True)
open(LOG, "w", encoding="utf-8").write("start\n")


def log(s):
    with open(LOG, "a", encoding="utf-8") as f: f.write(str(s) + "\n")


def build_one(folder, short, sym):
    t0 = time.time()
    leddir = os.path.join(BASE, folder, "крепление led " + folder)
    P = json.load(open(os.path.join(leddir, "кривые_держателя_%s.json" % short), encoding="utf-8"))
    nrm = P["normal"]; uax = P["u_axis"]; ez = [-nrm[0], -nrm[1], -nrm[2]]
    R = P["radii"]
    base_holder = float(P["panel_back_coord"])   # 139.5
    base_panel = float(P["wall_inner_coord"])    # 140.0
    EZ = App.Vector(ez[0], ez[1], ez[2])

    def pt(u, z, h, base):
        x = nrm[0] * (base - h) + uax[0] * u
        y = nrm[1] * (base - h) + uax[1] * u
        zz = nrm[2] * (base - h) + uax[2] * u + z
        return App.Vector(x, y, zz)

    def extrude_poly(poly, h0, h1, base):
        ext = [pt(u, z, h0, base) for u, z in poly["ext"]]
        wires = [Part.makePolygon(ext + [ext[0]])]
        for hole in poly.get("holes", []):
            hp = [pt(u, z, h0, base) for u, z in hole]
            wires.append(Part.makePolygon(hp + [hp[0]]))
        face = Part.makeFace(wires, "Part::FaceMakerBullseye")
        s = face.extrude(App.Vector(EZ.x * (h1 - h0), EZ.y * (h1 - h0), EZ.z * (h1 - h0)))
        if s.Volume < 0:
            try: s.reverse()
            except Exception: pass
        return s

    def extrude_loops(loops, h0, h1, base):
        return [extrude_poly(poly, h0, h1, base) for poly in loops]

    def cyl(u, z, r, h0, h1, base):
        return Part.makeCylinder(r, h1 - h0, pt(u, z, h0, base), EZ)

    def fuse_all(parts):
        parts = [p for p in parts if p is not None]
        if not parts: return None
        if len(parts) == 1: return parts[0]
        s = parts[0]
        for p in parts[1:]:
            s = s.fuse(p)
        return s

    def cut_all(solid, cutters):
        cutters = [c for c in cutters if c is not None]
        if not cutters: return solid
        # последовательная резка группами; compound как режущий инструмент допустим, но надёжнее fused
        for i, c in enumerate(cutters):
            solid = solid.cut(c)
            if i % 8 == 7: log("   cut %d/%d vol %.1f t %.1f" % (i + 1, len(cutters), solid.Volume, time.time() - t0))
        return solid

    # --------- держатель ----------
    web_parts = extrude_loops(P["loops"]["полотно"], 0.0, float(R["web_t"]), base_holder)
    web = fuse_all(web_parts)
    cups = [cyl(cu, cz, float(R["cup_out"]), 0.0, float(R["cup_h"]), base_holder) for cu, cz in P["circles_cups"]]
    chw = extrude_loops(P["loops"]["стенки_каналов"], float(R["ch_z0"]), float(R["ch_top"]), base_holder)
    solid = fuse_all([web] + cups + chw)
    log("%s: после объединения полотна/стаканов/стенок: vol %.2f solids %d valid %s t %.1f" % (sym, solid.Volume, len(solid.Solids), solid.isValid(), time.time() - t0))
    try:
        s2 = solid.removeSplitter()
        if len(s2.Solids) == len(solid.Solids): solid = s2
    except Exception as e:
        log("  removeSplitter warn " + repr(e))
    log("%s: removeSplitter vol %.2f faces %d valid %s t %.1f" % (sym, solid.Volume, len(solid.Faces), solid.isValid(), time.time() - t0))

    cutters = []
    for cu, cz in P["circles_cups"]:
        cutters.append(cyl(cu, cz, float(R["cup_in"]), -0.5, float(R["cup_h"]) + 0.5, base_holder))
    cutters += extrude_loops(P["loops"]["просвет_каналов"], float(R["cav_z0"]), float(R["cav_top"]), base_holder)
    cutters += extrude_loops(P["loops"]["пазы"], float(R["cav_z0"]), float(R["cav_top"]), base_holder)
    for hc in P["circles_holes"]:
        cutters.append(cyl(hc[0], hc[1], float(R["hole"]), -0.5, float(R["web_t"]) + 0.5, base_holder))
    solid = cut_all(solid, cutters)
    # подрезка по границе щели: ничего не должно выступать ниже нижней кромки стенки (z=-83)
    wall_bottom = P.get("wall_bottom_z")
    if wall_bottom is not None:
        clip = Part.makeBox(4000.0, 4000.0, 4000.0, App.Vector(-2000.0, -2000.0, float(wall_bottom)))
        try:
            clipped = solid.common(clip)
            if len(clipped.Solids) >= 1 and clipped.isValid():
                solid = clipped
        except Exception as e:
            log("  slit clip warn " + repr(e))
    try:
        s2 = solid.removeSplitter()
        if len(s2.Solids) == len(solid.Solids): solid = s2
    except Exception as e:
        log("  final removeSplitter warn " + repr(e))
    log("%s: держатель готов vol %.2f solids %d shells %d faces %d valid %s closed %s t %.1f" % (
        sym, solid.Volume, len(solid.Solids), len(solid.Shells), len(solid.Faces), solid.isValid(), solid.isClosed(), time.time() - t0))
    solid.exportStep(os.path.join(leddir, "держатель_led_%s_плоская.step" % short))
    doc = App.newDocument("holder_led_" + short)
    obj = doc.addObject("Part::Feature", "Держатель_LED_%s_плоская" % sym); obj.Shape = solid
    doc.recompute(); doc.saveAs(os.path.join(leddir, "держатель_led_%s_плоская.FCStd" % short))
    App.closeDocument(doc.Name)
    log("  holder STEP %.2f MB FCStd %.2f MB" % (os.path.getsize(os.path.join(leddir, "держатель_led_%s_плоская.step" % short)) / 1e6,
          os.path.getsize(os.path.join(leddir, "держатель_led_%s_плоская.FCStd" % short)) / 1e6))

    # --------- подложка 2,0 мм ----------
    panel_t = float(R["panel_t"])
    panel_parts = extrude_loops(P["loops"]["панель"], 0.0, panel_t, base_panel)
    panel = fuse_all(panel_parts)
    log("%s: панель %.2f мм vol %.2f solids %d faces %d valid %s closed %s t %.1f" % (
        sym, panel_t, panel.Volume, len(panel.Solids), len(panel.Faces), panel.isValid(), panel.isClosed(), time.time() - t0))
    panel_export_name = "подложка_%s_2мм.step" % short
    panel.exportStep(os.path.join(leddir, panel_export_name))
    log("  panel STEP %.2f MB" % (os.path.getsize(os.path.join(leddir, panel_export_name)) / 1e6))
    log("%s DONE %.1fs" % (sym, time.time() - t0))


if __name__ == "__main__":
    sel = os.environ.get("SIGN_FILTER", "")
    for folder, short, sym in SIGNS:
        if sel and sel not in (short, sym, folder): continue
        try:
            build_one(folder, short, sym)
        except Exception as e:
            log("ERR %s: %r\n%s" % (sym, e, traceback.format_exc()))
    log("ALL DONE")
