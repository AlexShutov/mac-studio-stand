# -*- coding: utf-8 -*-
"""Объединённые детали знаков: вставка 5 мм + подложка 2,0 мм в одно тело (31.12.2026).
Создаёт в папке каждого знака канонические файлы вставка_<short>_с_подложкой.step/.stl/.FCStd (толщина 2 мм).
Старые отдельные вставки сохранены; версии 0,5 мм заменены на актуальные.
"""
import os, sys, json, time, traceback
import FreeCAD as App, Part, MeshPart

BASE = r"C:\Users\HOME_PC\Documents\мои чертежи\мак студио подставка-фильтр\вырезы на боковой поверхности"
LOG = r"C:\Users\HOME_PC\Documents\llm\signled\fc_combined.log"
REPORT = r"C:\Users\HOME_PC\Documents\llm\signled\fc_combined_2mm_report.json"
os.makedirs(os.path.dirname(LOG), exist_ok=True)
open(LOG, "w", encoding="utf-8").write("start\n")


def log(s):
    with open(LOG, "a", encoding="utf-8") as f:
        f.write(str(s) + "\n")


SIGNS = [
    ("бесконечность", "бесконечность", "∞", "Вставка бесконечность с подложкой 2 мм"),
    ("замкнутый двойной интеграл", "замкнутый_двойной_интеграл", "∯", "Вставка замкнутый двойной интеграл с подложкой 2 мм"),
    ("лапласиан", "лапласиан", "∇²", "Вставка лапласиан с подложкой 2 мм"),
    ("частная производная", "частная_производная", "∂", "Вставка частная производная с подложкой 2 мм"),
]


def build_one(folder, short, sym, name):
    t0 = time.time()
    signdir = os.path.join(BASE, folder)
    ins_step = os.path.join(signdir, "вставка_%s_без_подложки.step" % short)
    pan_step = os.path.join(signdir, "крепление led " + folder, "подложка_%s_2мм.step" % short)
    a = Part.read(ins_step)
    b = Part.read(pan_step)
    log("%s: insert vol %.2f solids %d z[%.3f..%.3f]; panel vol %.2f solids %d z[%.3f..%.3f]" % (
        sym, a.Volume, len(a.Solids), a.BoundBox.ZMin, a.BoundBox.ZMax,
        b.Volume, len(b.Solids), b.BoundBox.ZMin, b.BoundBox.ZMax))
    fused = a.fuse(b)
    if len(fused.Solids) > 1:
        try:
            r2 = fused.removeSplitter()
            if len(r2.Solids) == 1:
                fused = r2
        except Exception as e:
            log("  removeSplitter warn %r" % (e,))
    try:
        r2 = fused.removeSplitter()
        if len(r2.Solids) >= 1:
            fused = r2
    except Exception as e:
        log("  final removeSplitter warn %r" % (e,))
    vsum = a.Volume + b.Volume
    dv = fused.Volume - vsum
    ok = (len(fused.Solids) == 1 and fused.isValid() and fused.isClosed() and abs(dv) < 1.0)
    log("%s: fused solids=%d vol=%.2f sum=%.2f dv=%.3f valid=%s closed=%s faces=%d ok=%s t=%.1f" % (
        sym, len(fused.Solids), fused.Volume, vsum, dv, fused.isValid(), fused.isClosed(), len(fused.Faces), ok, time.time() - t0))
    if not ok:
        raise RuntimeError("bad fuse for %s: solids=%d valid=%s closed=%s dv=%.3f" % (
            sym, len(fused.Solids), fused.isValid(), fused.isClosed(), dv))
    out_step = os.path.join(signdir, "вставка_%s_с_подложкой.step" % short)
    out_stl = os.path.join(signdir, "вставка_%s_с_подложкой.stl" % short)
    out_fc = os.path.join(signdir, "вставка_%s_с_подложкой.FCStd" % short)
    fused.exportStep(out_step)
    me = MeshPart.meshFromShape(Shape=fused, LinearDeflection=0.02, AngularDeflection=12.0, Relative=False)
    okm = me.write(out_stl)
    doc = App.newDocument("combined_" + short)
    obj = doc.addObject("Part::Feature", name)
    obj.Label = name
    obj.Shape = fused
    doc.recompute()
    doc.saveAs(out_fc)
    App.closeDocument(doc.Name)
    log("  wrote STEP %.2f MB, STL %.2f MB facets=%d mesh_vol=%.1f okm=%s, FCStd %.2f MB" % (
        os.path.getsize(out_step) / 1e6, os.path.getsize(out_stl) / 1e6, me.CountFacets, me.Volume, okm,
        os.path.getsize(out_fc) / 1e6))
    return dict(folder=folder, short=short, name=name, file_m3d="вставка_%s_с_подложкой.m3d" % short,
                volume=fused.Volume, insert_volume=a.Volume, panel_volume=b.Volume,
                bounds=[fused.BoundBox.XMin, fused.BoundBox.YMin, fused.BoundBox.ZMin,
                        fused.BoundBox.XMax, fused.BoundBox.YMax, fused.BoundBox.ZMax],
                facets=me.CountFacets, valid=fused.isValid(), closed=fused.isClosed(), solids=len(fused.Solids))


if __name__ == "__main__":
    rep = []
    for folder, short, sym, name in SIGNS:
        try:
            rep.append(build_one(folder, short, sym, name))
        except Exception as e:
            log("ERR %s: %r\n%s" % (sym, e, traceback.format_exc()))
            raise
    json.dump(rep, open(REPORT, "w", encoding="utf-8"), ensure_ascii=False, indent=2)
    log("ALL DONE")
