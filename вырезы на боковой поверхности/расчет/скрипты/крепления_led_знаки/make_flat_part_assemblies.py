# -*- coding: utf-8 -*-
"""Сборки КОМПАС плоской части знака: стенка + вставка с подложкой 2 мм + держатель LED (31.12.2026).
Создаёт в папке каждого знака сборку `сборка_плоская_часть_<short>.a3d` и проверяет состав/габарит.
"""
import os, re, sys, time, zipfile, win32com.client
if hasattr(sys.stdout, "reconfigure"):
    sys.stdout.reconfigure(encoding="utf-8")

PROJ = r"C:\Users\HOME_PC\Documents\мои чертежи\мак студио подставка-фильтр\вырезы на боковой поверхности"
MIR = r"C:\Users\HOME_PC\Documents\llm\мак студио подставка-фильтр\вырезы на боковой поверхности"
SIGNS = [
    ("бесконечность", "бесконечность", "∞", 1),
    ("замкнутый двойной интеграл", "замкнутый_двойной_интеграл", "∯", 2),
    ("лапласиан", "лапласиан", "∇²", 3),
    ("частная производная", "частная_производная", "∂", 4),
]


def get_app():
    app = win32com.client.GetActiveObject("Kompas.Application.5")
    return app, app.ksGetApplication7()


def save_replace(dd, path):
    tmp = path + ".new.a3d"
    try:
        if os.path.exists(tmp):
            os.remove(tmp)
        dd.SaveAs(tmp)
        try:
            dd.Close(0)
        except Exception:
            pass
        if not os.path.exists(tmp):
            raise RuntimeError("SaveAs did not create " + tmp)
        z = zipfile.ZipFile(tmp)
        names = z.namelist()
        z.close()
        if "Contents" not in names or "Sources" not in names:
            raise RuntimeError("bad a3d " + tmp)
        os.replace(tmp, path)
    except Exception:
        try:
            if os.path.exists(tmp):
                os.remove(tmp)
        except Exception:
            pass
        raise


def build(signdir, short, sym, wn):
    out = os.path.join(signdir, "сборка_плоская_часть_%s.a3d" % short)
    comps = [
        os.path.join(signdir, "стенка_плоская_%d.m3d" % wn),
        os.path.join(signdir, "вставка_%s_с_подложкой_reversed.m3d" % short),
        os.path.join(signdir, "держатель_led_%s_плоская.m3d" % short),
    ]
    for c in comps:
        if not os.path.exists(c):
            raise RuntimeError("missing component: " + c)
    app, app7 = get_app()
    doc = app7.Documents.Add(5, False)  # 5 = сборка
    if doc is None:
        raise RuntimeError("Documents.Add(5) failed")
    dd = win32com.client.dynamic.DumbDispatch(doc._oleobj_)
    tp = dd.TopPart
    try:
        tp.Name = "Плоская часть %s" % sym
    except Exception as e:
        print("  top name warn", repr(e), flush=True)
    for src in comps:
        pp = tp.Parts.AddFromFile(src, True, True)
        try:
            pp.Fixed = True
        except Exception:
            pass
        print("  + %-58s | %s" % (pp.Name, os.path.basename(pp.FileName or "")), flush=True)
    try:
        dd.Update()
    except Exception as e:
        print("  update warn", repr(e), flush=True)
    # verify list before save
    parts = list(tp.PartsEx(False) or [])
    names = []
    for pa in parts:
        pp = win32com.client.dynamic.DumbDispatch(pa._oleobj_)
        names.append(pp.Name)
    print("  parts (%d): %s" % (len(parts), " | ".join(names)), flush=True)
    if len(parts) != 3:
        raise RuntimeError("expected 3 parts, got %d" % len(parts))
    save_replace(dd, out)
    print("saved", out, os.path.getsize(out), flush=True)
    return out


if __name__ == "__main__":
    for folder, short, sym, wn in SIGNS:
        signdir = os.path.join(PROJ, folder)
        print("===", sym, flush=True)
        t = time.time()
        out = build(signdir, short, sym, wn)
        mir = os.path.join(MIR, folder)
        if os.path.isdir(mir):
            import shutil
            shutil.copy2(out, os.path.join(mir, os.path.basename(out)))
        print("done %.1fs" % (time.time() - t), flush=True)
