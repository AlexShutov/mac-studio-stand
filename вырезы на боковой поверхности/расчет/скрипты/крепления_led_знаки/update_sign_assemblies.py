# -*- coding: utf-8 -*-
"""Обновление всех сборок со знаками: добавить вставки 5 мм и держатели LED, пересохранить связанные сборки (28.12.2026)."""
import os, shutil, time, win32com.client

PROJ = r"C:\Users\HOME_PC\Documents\мои чертежи\мак студио подставка-фильтр"
MIR = r"C:\Users\HOME_PC\Documents\llm\мак студио подставка-фильтр"
BACK = r"C:\Users\HOME_PC\Documents\llm\signled\backup_a3d_20261228"
SIGNS = [
    ("бесконечность", "бесконечность", "∞"),
    ("замкнутый двойной интеграл", "замкнутый_двойной_интеграл", "∯"),
    ("лапласиан", "лапласиан", "∇²"),
    ("частная производная", "частная_производная", "∂"),
]


def backup(p):
    os.makedirs(BACK, exist_ok=True)
    rel = p.replace(":", "").replace("\\", "__")
    dst = os.path.join(BACK, rel)
    if not os.path.exists(dst): shutil.copy2(p, dst)


def get_app():
    app = win32com.client.GetActiveObject("Kompas.Application.5")
    return app, app.ksGetApplication7()


def open_doc(path):
    app, app7 = get_app()
    doc = app7.Documents.OpenEx(path, True, False, 0)
    dd = win32com.client.dynamic.DumbDispatch(doc._oleobj_)
    return dd


def close_doc(dd):
    try: dd.Close(0)
    except Exception: pass


def save_replace(dd, path):
    tmp = path + ".new.a3d"
    if os.path.exists(tmp): os.remove(tmp)
    dd.SaveAs(tmp)
    close_doc(dd)
    if not os.path.exists(tmp): raise RuntimeError("SaveAs did not create " + tmp)
    # проверить, что архив читается
    import zipfile
    z = zipfile.ZipFile(tmp); names = z.namelist(); z.close()
    if "Contents" not in names or "Sources" not in names: raise RuntimeError("bad a3d " + tmp)
    os.replace(tmp, path)


def add_components(path, source_root, label):
    t = time.time()
    backup(path)
    dd = open_doc(path)
    tp = dd.TopPart
    parts = list(tp.PartsEx(False) or [])
    existing = {}
    for pa in parts:
        pp = win32com.client.dynamic.DumbDispatch(pa._oleobj_)
        fn = pp.FileName or ""
        existing[os.path.normcase(os.path.basename(fn))] = pp
    print("%s: opened %s, parts %d" % (label, os.path.basename(path), len(parts)), flush=True)
    added = 0
    for folder, short, sym in SIGNS:
        sd = os.path.join(source_root, folder)
        for fn in ["вставка_%s_без_подложки.m3d" % short, "держатель_led_%s_плоская.m3d" % short]:
            src = os.path.join(sd, fn)
            if not os.path.exists(src):
                print("  MISSING", src, flush=True); continue
            key = os.path.normcase(fn)
            if key in existing:
                print("  exists", fn, flush=True); continue
            pp = tp.Parts.AddFromFile(src, True, True)
            try: pp.Fixed = True
            except Exception: pass
            existing[key] = pp; added += 1
            o = pp.Placement.GetOrigin(); m = pp.Placement.GetMatrix3D()
            ident = (m == (1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1))
            print("  added", pp.Name, "ident", ident, "origin", o, flush=True)
    print("%s: total parts %d (+%d), saving..." % (label, len(list(tp.PartsEx(False) or [])), added), flush=True)
    save_replace(dd, path)
    print("%s: saved %.1fs" % (label, time.time() - t), flush=True)


def resave(path, label):
    if not os.path.exists(path):
        print("SKIP missing", label, path, flush=True); return
    t = time.time(); backup(path)
    dd = open_doc(path)
    try:
        n = len(list(dd.TopPart.PartsEx(False) or []))
    except Exception:
        n = -1
    save_replace(dd, path)
    print("resaved %s (%s) parts %d %.1fs" % (label, os.path.basename(path), n, time.time() - t), flush=True)


if __name__ == "__main__":
    # 1) обложки знаков — добавить вставки 5 мм и держатели LED
    add_components(os.path.join(PROJ, "вырезы на боковой поверхности", "Верхняя крышка - знаки математические и вырезы по углам.a3d"), PROJ + r"\вырезы на боковой поверхности", "PROJ активная")
    add_components(os.path.join(PROJ, "вырезы на боковой поверхности", "Верхняя крышка - знаки математические.a3d"), MIR + r"\знаки на стенах", "PROJ без угловых окон")
    add_components(os.path.join(MIR, "вырезы на боковой поверхности", "Верхняя крышка - знаки математические и вырезы по углам.a3d"), MIR + r"\вырезы на боковой поверхности", "MIR активная")
    add_components(os.path.join(MIR, "вырезы на боковой поверхности", "Верхняя крышка - знаки математические.a3d"), MIR + r"\знаки на стенах", "MIR без угловых окон")
    add_components(os.path.join(MIR, "знаки на стенах", "Верхняя крышка - знаки математические.a3d"), MIR + r"\знаки на стенах", "MIR знаки на стенах")
    # 2) крышки с фильтром и корпусные сборки — пересохранить после обновления подчинённых сборок
    for root, tag in [(PROJ, "PROJ"), (MIR, "MIR")]:
        for rel in [
            r"верхняя крышка с фильтром\Верхняя крышка фильтра математические знаки.a3d",
            r"верхняя крышка с фильтром\Верхняя крышка фильтра математические знаки и вырезы по углам.a3d",
            r"Корпус мак студии сборка математические знаки.a3d",
            r"Корпус мак студии сборка математические знаки и вырезы по углам.a3d",
        ]:
            resave(os.path.join(root, rel), tag + " " + os.path.basename(rel))
    print("ALL DONE", flush=True)
