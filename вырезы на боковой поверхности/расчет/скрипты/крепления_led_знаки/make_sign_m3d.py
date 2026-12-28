# -*- coding: utf-8 -*-
"""Импорт STEP держателей LED и тонких подложек знаков в КОМПАС-3D -> нативные .m3d (28.12.2026)."""
import os, re, time, shutil, zipfile, win32com.client

PROJ = r"C:\Users\HOME_PC\Documents\мои чертежи\мак студио подставка-фильтр\вырезы на боковой поверхности"
MIR = r"C:\Users\HOME_PC\Documents\llm\мак студио подставка-фильтр\знаки на стенах"
SIGNS = [
    ("бесконечность", "бесконечность", "∞"),
    ("замкнутый двойной интеграл", "замкнутый_двойной_интеграл", "∯"),
    ("лапласиан", "лапласиан", "∇²"),
    ("частная производная", "частная_производная", "∂"),
]


def patch_meta(path, name):
    z = zipfile.ZipFile(path); items = [(i, z.read(i.filename)) for i in z.infolist()]; z.close()
    tmp = path + ".tmp"
    zo = zipfile.ZipFile(tmp, "w", zipfile.ZIP_DEFLATED)
    for info, data in items:
        if info.filename == "MetaProductInfo":
            txt = data.decode("utf-16")
            # заменить имя инфо-объекта (последнее свойство name без calc)
            txt = re.sub(r'(<property id="name" value="Open CASCADE STEP translator[^"]*" type="string" />)', '<property id="name" value="%s" type="string" />' % name, txt)
            if name not in txt:
                txt = re.sub(r'(<property id="name" value=")([^"]*)(" type="string" />\s*</infObject>)', lambda m: m.group(1) + name + m.group(3), txt)
            data = b"\xfe\xff" + txt.encode("utf-16-be")
        zi = zipfile.ZipInfo(info.filename, date_time=info.date_time); zi.compress_type = info.compress_type; zi.external_attr = info.external_attr
        zo.writestr(zi, data)
    zo.close(); os.replace(tmp, path)


def import_step(step, target_m3d, name):
    app = win32com.client.GetActiveObject("Kompas.Application.5"); app7 = app.ksGetApplication7()
    t = time.time()
    doc = app7.Documents.OpenEx(step, True, False, 0)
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
    print("imported %s -> %s (%s) %.1fs old=%r meta_name=%s size=%.2fMB" % (
        os.path.basename(step), os.path.basename(target_m3d), "ok" if ok else ok, time.time() - t, old, name in txt, os.path.getsize(target_m3d) / 1e6), flush=True)


if __name__ == "__main__":
    for folder, short, sym in SIGNS:
        leddir = os.path.join(PROJ, folder, "крепление led " + folder)
        signdir = os.path.join(PROJ, folder)
        mirsigndir = os.path.join(MIR, folder)
        os.makedirs(mirsigndir, exist_ok=True)
        # держатель
        hstep = os.path.join(leddir, "держатель_led_%s_плоская.step" % short)
        hm3d = os.path.join(signdir, "держатель_led_%s_плоская.m3d" % short)
        import_step(hstep, hm3d, "Держатель LED %s плоская" % sym)
        shutil.copy2(hm3d, os.path.join(leddir, "держатель_led_%s_плоская.m3d" % short))
        shutil.copy2(hm3d, os.path.join(mirsigndir, "держатель_led_%s_плоская.m3d" % short))
        # тонкая панель (подложка)
        pstep = os.path.join(leddir, "подложка_%s_0_5мм.step" % short)
        pm3d = os.path.join(signdir, "панель_PETG_%s.m3d" % short)
        import_step(pstep, pm3d, "Панель PETG %s 0,5 мм" % sym)
        shutil.copy2(pm3d, os.path.join(leddir, "подложка_%s_0_5мм.m3d" % short))
        shutil.copy2(pm3d, os.path.join(mirsigndir, "панель_PETG_%s.m3d" % short))
    print("done")
