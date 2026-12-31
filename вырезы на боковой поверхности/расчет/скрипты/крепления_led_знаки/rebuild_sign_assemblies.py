# -*- coding: utf-8 -*-
"""Пересборка всех сборок со знаками: объединённые вставки «знак+подложка 2 мм», точные имена и цвет как у вставок в углах (31.12.2026).
- Новые подсборки крышек собираются заново из активных моделей с именами из MetaProductInfo.
- Цвет объединённых вставок знаков берётся у вставок окон в углах (0xFFE68C).
- Родительские сборки пересохраняются после обновления дочерних; ножки сохраняются.
- Старые модели не удаляются; оригиналы сборок копируются в резервную папку.
"""
import os, re, glob, time, shutil, zipfile, win32com.client, pythoncom
IID_COLOR = pythoncom.MakeIID("{BE6A80EE-38FE-4432-8331-BF864830761C}")

PROJ = r"C:\Users\HOME_PC\Documents\мои чертежи\мак студио подставка-фильтр"
MIR = r"C:\Users\HOME_PC\Documents\llm\мак студио подставка-фильтр"
BACK = r"C:\Users\HOME_PC\Documents\llm\fixbugs_backup_20261230"
SIGNS = [
    ("бесконечность", "бесконечность", "∞"),
    ("замкнутый двойной интеграл", "замкнутый_двойной_интеграл", "∯"),
    ("лапласиан", "лапласиан", "∇²"),
    ("частная производная", "частная_производная", "∂"),
]


def model_name(path):
    z = zipfile.ZipFile(path)
    m = z.read("MetaProductInfo").decode("utf-16")
    names = re.findall(r'<property[^>]*id="name"[^>]*value="([^"]*)"', m)
    return names[-1] if names else None


def corner_insert_color():
    """Цвет вставок окон в углах (из угол 1.a3d); по ним красим объединённые вставки знаков."""
    p = os.path.join(PROJ, "вырезы на боковой поверхности", "угловые части", "угол 1", "угол 1.a3d")
    try:
        dd = open_doc(p, read_only=True)
        col = None
        for pa in list(dd.TopPart.PartsEx(False) or []):
            pp = win32com.client.dynamic.DumbDispatch(pa._oleobj_)
            if pp.Name.startswith("Вставка угол") or pp.Name.startswith("Вставка окна"):
                col = int(pp.Color)
                break
        dd.Close(0)
        if col is not None:
            return col
    except Exception as e:
        print("corner color warn:", repr(e), flush=True)
    return 0xFFE68C


def backup(path):
    os.makedirs(BACK, exist_ok=True)
    rel = path.replace(":", "").replace("\\", "__")
    dst = os.path.join(BACK, rel)
    if not os.path.exists(dst):
        shutil.copy2(path, dst)


def get_app():
    app = win32com.client.GetActiveObject("Kompas.Application.5")
    return app, app.ksGetApplication7()


def open_doc(path, read_only=True):
    app, app7 = get_app()
    doc = app7.Documents.OpenEx(path, read_only, False, 0)
    if doc is None:
        raise RuntimeError("OpenEx failed: " + path)
    return win32com.client.dynamic.DumbDispatch(doc._oleobj_)


def save_replace(dd, path):
    tmp = path + ".new.a3d"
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


def new_assembly(path, comp_paths, top_name, label):
    t = time.time()
    backup(path)
    app, app7 = get_app()
    doc = app7.Documents.Add(5, False)  # 5 = сборка
    if doc is None:
        raise RuntimeError("Documents.Add(5) failed")
    dd = win32com.client.dynamic.DumbDispatch(doc._oleobj_)
    tp = dd.TopPart
    try:
        tp.Name = top_name
    except Exception as e:
        print("  top name warn", repr(e), flush=True)
    print("%s: rebuilding %s (%d components)" % (label, os.path.basename(path), len(comp_paths)), flush=True)
    sign_color = corner_insert_color()
    for src in comp_paths:
        if not os.path.exists(src):
            raise RuntimeError("missing source: " + src)
        pp = tp.Parts.AddFromFile(src, True, True)
        try:
            pp.Fixed = True
        except Exception:
            pass
        print("  + %-44s | %s" % (pp.Name, os.path.basename(pp.FileName or "")), flush=True)
    try:
        dd.Update()
    except Exception as e:
        print("  update warn", repr(e), flush=True)
    # цвет объединённых вставок знаков = цвет вставок окон в углах (после Update объекты получают свойство Color)
    for pa in list(tp.PartsEx(False) or []):
        pp2 = win32com.client.dynamic.DumbDispatch(pa._oleobj_)
        if "с подложкой 2 мм" in pp2.Name:
            try:
                qi = pp2._oleobj_.QueryInterface(IID_COLOR, pythoncom.IID_IDispatch)
                cd = win32com.client.dynamic.DumbDispatch(qi)
                cd.SetAdvancedColor(int(sign_color), 0.5, 0.6, 0.8, 0.8, 1.0, 0.5)
                if callable(getattr(pp2, "Update", None)):
                    pp2.Update()
            except Exception as e:
                print("  color warn", pp2.Name, repr(e), flush=True)
    print("  sign color = %d (0x%06X)" % (sign_color, sign_color), flush=True)
    save_replace(dd, path)
    print("%s: saved %.1fs" % (label, time.time() - t), flush=True)


def resave(path, label):
    if not os.path.exists(path):
        print("SKIP missing", path, flush=True)
        return
    t = time.time()
    backup(path)
    dd = open_doc(path, read_only=False)
    try:
        dd.Update()
    except Exception as e:
        print("  update warn", repr(e), flush=True)
    save_replace(dd, path)
    print("resaved %s (%s) %.1fs" % (label, os.path.basename(path), time.time() - t), flush=True)


def sync_sign_models():
    """Копирует актуальные модели знаков из проекта в зеркало (активные папки и старую «знаки на стенах»)."""
    for folder, short, sym in SIGNS:
        ps = os.path.join(PROJ, "вырезы на боковой поверхности", folder)
        targets = [
            os.path.join(MIR, "вырезы на боковой поверхности", folder),
            os.path.join(MIR, "знаки на стенах", folder),
        ]
        for dst in targets:
            os.makedirs(dst, exist_ok=True)
        for f in os.listdir(ps):
            if f.lower().endswith(".m3d"):
                src = os.path.join(ps, f)
                for dst in targets:
                    shutil.copy2(src, os.path.join(dst, f))
        print("synced models", folder, flush=True)


def cover_sources(base_dir, with_corners=True, root_mode=False):
    """Список файлов компонентов крышки знаков."""
    comps = []
    for i in range(1, 5):
        comps.append(os.path.join(base_dir, "основание_часть_%d.m3d" % i))
    for i in range(1, 5):
        comps.append(os.path.join(base_dir, "стенка_плоская_%d.m3d" % i))
    if with_corners:
        if root_mode:  # зеркало «знаки на стенах» — плоские имена файлов
            for i in range(1, 5):
                comps.append(os.path.join(base_dir, "стенка_угол_%d.m3d" % i))
        else:
            for i in range(1, 5):
                comps.append(os.path.join(base_dir, "угловые части", "угол %d" % i, "угол %d.a3d" % i))
    else:
        for i in range(1, 5):
            comps.append(os.path.join(base_dir, "углы без вырезов", "стенка_угол_%d.m3d" % i))
    for folder, short, sym in SIGNS:
        sd = os.path.join(base_dir, folder)
        comps.append(os.path.join(sd, "вставка_%s_с_подложкой.m3d" % short))
        islands = glob.glob(os.path.join(sd, "кусок_%s_*.m3d" % short))
        islands.sort(key=lambda p: int(re.search(r"_(\d+)\.m3d$", p).group(1)))
        comps.extend(islands)
        comps.append(os.path.join(sd, "держатель_led_%s_плоская.m3d" % short))
    return comps


def verify(path, label, expect_count=None):
    dd = open_doc(path)
    parts = list(dd.TopPart.PartsEx(False) or [])
    names = []
    bad = []
    badm = []
    mism = []
    feet = 0
    n_comb = 0
    n_comb_color = 0
    for pa in parts:
        pp = win32com.client.dynamic.DumbDispatch(pa._oleobj_)
        nm = pp.Name
        names.append(nm)
        if "CASCADE" in nm or "translator" in nm.lower():
            bad.append(nm)
        try:
            mk = pp.Marking
        except Exception:
            mk = ""
        if "CASCADE" in (mk or "") or "translator" in (mk or "").lower():
            badm.append((nm, mk))
        if nm == "Ножка подставки":
            feet += 1
        if nm.startswith("Вставка ") and nm.endswith(" с подложкой 2 мм"):
            n_comb += 1
            if int(pp.Color) == CORNER_COLOR:
                n_comb_color += 1
        try:
            mn = model_name(pp.FileName)
            if mn and mn != nm:
                mism.append((nm, mn, os.path.basename(pp.FileName)))
        except Exception:
            pass
    print("VERIFY %s: parts=%d (expect %s) CASCADE_name=%d CASCADE_marking=%d mismatches=%d feet=%d comb=%d colored=%d" % (
        label, len(parts), expect_count if expect_count is not None else "?", len(bad), len(badm), len(mism), feet, n_comb, n_comb_color), flush=True)
    if bad:
        print("   BAD NAMES:", bad, flush=True)
    if badm:
        print("   BAD MARKINGS:", badm[:8], flush=True)
    if mism:
        print("   MISMATCH:", mism[:8], flush=True)
    print("   NAMES:", [n for n in names if ("Вставка" in n or "Держатель" in n or "Ножка" in n)], flush=True)
    dd.Close(0)


if __name__ == "__main__":
    CORNER_COLOR = corner_insert_color()
    print("COLOR вставок в углах = %d (0x%06X)" % (CORNER_COLOR, CORNER_COLOR), flush=True)
    sync_sign_models()
    # 1) подсборки крышек со знаками
    a_base = os.path.join(PROJ, "вырезы на боковой поверхности")
    m_base = os.path.join(MIR, "вырезы на боковой поверхности")
    z_base = os.path.join(MIR, "знаки на стенах")
    new_assembly(os.path.join(a_base, "Верхняя крышка - знаки математические и вырезы по углам.a3d"),
                 cover_sources(a_base, True, False), "Верхняя крышка - знаки математические и вырезы по углам", "PROJ углы")
    new_assembly(os.path.join(a_base, "Верхняя крышка - знаки математические.a3d"),
                 cover_sources(a_base, False, False), "Верхняя крышка - знаки математические", "PROJ без углов")
    new_assembly(os.path.join(m_base, "Верхняя крышка - знаки математические и вырезы по углам.a3d"),
                 cover_sources(m_base, True, False), "Верхняя крышка - знаки математические и вырезы по углам", "MIR углы")
    new_assembly(os.path.join(m_base, "Верхняя крышка - знаки математические.a3d"),
                 cover_sources(m_base, False, False), "Верхняя крышка - знаки математические", "MIR без углов")
    new_assembly(os.path.join(z_base, "Верхняя крышка - знаки математические.a3d"),
                 cover_sources(z_base, True, True), "Верхняя крышка - знаки математические", "MIR знаки на стенах")
    # 2) родительские сборки — пересохранить после обновления дочерних
    for root, tag in [(PROJ, "PROJ"), (MIR, "MIR")]:
        for rel in [
            r"верхняя крышка с фильтром\Верхняя крышка фильтра математические знаки.a3d",
            r"верхняя крышка с фильтром\Верхняя крышка фильтра математические знаки и вырезы по углам.a3d",
            r"Корпус мак студии сборка математические знаки.a3d",
            r"Корпус мак студии сборка математические знаки и вырезы по углам.a3d",
        ]:
            resave(os.path.join(root, rel), tag + " " + os.path.basename(rel))
    # 3) проверки
    verify(os.path.join(a_base, "Верхняя крышка - знаки математические и вырезы по углам.a3d"), "PROJ крышка углы", 27)
    verify(os.path.join(a_base, "Верхняя крышка - знаки математические.a3d"), "PROJ крышка без углов", 27)
    verify(os.path.join(m_base, "Верхняя крышка - знаки математические и вырезы по углам.a3d"), "MIR крышка углы", 27)
    verify(os.path.join(m_base, "Верхняя крышка - знаки математические.a3d"), "MIR крышка без углов", 27)
    verify(os.path.join(z_base, "Верхняя крышка - знаки математические.a3d"), "MIR знаки на стенах", 27)
    verify(os.path.join(PROJ, "Корпус мак студии сборка математические знаки.a3d"), "PROJ корпус знаки", 23)
    verify(os.path.join(PROJ, "Корпус мак студии сборка математические знаки и вырезы по углам.a3d"), "PROJ корпус углы", 23)
    verify(os.path.join(MIR, "Корпус мак студии сборка математические знаки.a3d"), "MIR корпус знаки", 23)
    verify(os.path.join(MIR, "Корпус мак студии сборка математические знаки и вырезы по углам.a3d"), "MIR корпус углы", 23)
    print("ALL DONE", flush=True)
