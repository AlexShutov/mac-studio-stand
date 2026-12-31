# -*- coding: utf-8 -*-
"""Импорт объединённых деталей «вставка знака + подложка 2,0 мм» в КОМПАС-3D -> .m3d (31.12.2026).
Имя модели = имя компонента в сборках: «Вставка <знак> с подложкой 2 мм».
"""
import os, re, time, shutil, zipfile, win32com.client

PROJ = r"C:\Users\HOME_PC\Documents\мои чертежи\мак студио подставка-фильтр\вырезы на боковой поверхности"
MIR = r"C:\Users\HOME_PC\Documents\llm\мак студио подставка-фильтр\знаки на стенах"
SIGNS = [
    ("бесконечность", "бесконечность", "∞", "Вставка бесконечность с подложкой 2 мм"),
    ("замкнутый двойной интеграл", "замкнутый_двойной_интеграл", "∯", "Вставка замкнутый двойной интеграл с подложкой 2 мм"),
    ("лапласиан", "лапласиан", "∇²", "Вставка лапласиан с подложкой 2 мм"),
    ("частная производная", "частная_производная", "∂", "Вставка частная производная с подложкой 2 мм"),
]


def patch_meta(path, name):
    z = zipfile.ZipFile(path); items = [(i, z.read(i.filename)) for i in z.infolist()]; z.close()
    tmp = path + ".tmp"
    zo = zipfile.ZipFile(tmp, "w", zipfile.ZIP_DEFLATED)
    for info, data in items:
        if info.filename == "MetaProductInfo":
            txt = data.decode("utf-16")
            txt = re.sub(r'(<property id="name" value="Open CASCADE STEP translator[^"]*" type="string" />)',
                         '<property id="name" value="%s" type="string" />' % name, txt)
            if name not in txt:
                txt = re.sub(r'(<property id="name" value=")([^"]*)(" type="string" />\s*</infObject>)',
                             lambda m: m.group(1) + name + m.group(3), txt)
            data = b"\xfe\xff" + txt.encode("utf-16-be")
        zi = zipfile.ZipInfo(info.filename, date_time=info.date_time)
        zi.compress_type = info.compress_type; zi.external_attr = info.external_attr
        zo.writestr(zi, data)
    zo.close(); os.replace(tmp, path)


def import_step(step, target_m3d, name):
    app = win32com.client.GetActiveObject("Kompas.Application.5"); app7 = app.ksGetApplication7()
    t = time.time()
    doc = app7.Documents.OpenEx(step, True, False, 0)
    if doc is None:
        raise RuntimeError("OpenEx failed: " + step)
    dd = win32com.client.dynamic.DumbDispatch(doc._oleobj_)
    tp = dd.TopPart
    old = tp.Name
    tp.Name = name; tp.Marking = ""
    try: dd.Update()
    except Exception: pass
    if os.path.exists(target_m3d): os.remove(target_m3d)
    ok = dd.SaveAs(target_m3d)
    try: dd.Close(0)
    except Exception: pass
    patch_meta(target_m3d, name)
    z = zipfile.ZipFile(target_m3d); txt = z.read("MetaProductInfo").decode("utf-16")
    print("imported %s -> %s (res=%r) %.1fs old=%r meta_name=%s size=%.2fMB" % (
        os.path.basename(step), os.path.basename(target_m3d), ok, time.time() - t, old, name in txt,
        os.path.getsize(target_m3d) / 1e6), flush=True)


if __name__ == "__main__":
    for folder, short, sym, name in SIGNS:
        sd = os.path.join(PROJ, folder)
        mir = os.path.join(MIR, folder)
        os.makedirs(mir, exist_ok=True)
        step = os.path.join(sd, "вставка_%s_с_подложкой.step" % short)
        m3d = os.path.join(sd, "вставка_%s_с_подложкой.m3d" % short)
        import_step(step, m3d, name)
        for ext in (".m3d", ".stl", ".step", "_печать.stl"):
            src = os.path.join(sd, "вставка_%s_с_подложкой%s" % (short, ext))
            if os.path.exists(src):
                shutil.copy2(src, os.path.join(mir, os.path.basename(src)))
    print("done")
