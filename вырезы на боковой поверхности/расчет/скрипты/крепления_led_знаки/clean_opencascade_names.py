# -*- coding: utf-8 -*-
"""Чистка поля «Обозначение» (marking.base) от Open CASCADE STEP translator в моделях и сборках (30.12.2026).
Меняет только MetaProductInfo (marking base -> ""); геометрия и имена моделей не затрагиваются.
"""
import os, re, zipfile, shutil

ROOTS = [
    r"C:\Users\HOME_PC\Documents\мои чертежи\мак студио подставка-фильтр",
    r"C:\Users\HOME_PC\Documents\llm\мак студио подставка-фильтр",
]
BACK = r"C:\Users\HOME_PC\Documents\llm\fixbugs_backup_20261230"
PAT = re.compile(r'(<property id="base" value=")Open CASCADE STEP translator[^"]*(" type="string" />)')


def backup(path):
    import hashlib
    os.makedirs(BACK, exist_ok=True)
    key = hashlib.md5(path.encode("utf-8")).hexdigest()[:10] + "_" + os.path.basename(path)
    dst = os.path.join(BACK, key)
    if not os.path.exists(dst):
        shutil.copy2(path, dst)


def patch_file(path):
    z = zipfile.ZipFile(path)
    if "MetaProductInfo" not in z.namelist():
        z.close(); return 0
    items = [(i, z.read(i.filename)) for i in z.infolist()]
    z.close()
    changed = 0
    out = []
    for info, data in items:
        if info.filename == "MetaProductInfo":
            txt = data.decode("utf-16")
            txt2, n = PAT.subn(r'\g<1>\g<2>', txt)
            if n:
                changed = n
                data = b"\xfe\xff" + txt2.encode("utf-16-be")
        out.append((info, data))
    if not changed:
        return 0
    backup(path)
    tmp = path + ".clean.tmp"
    zo = zipfile.ZipFile(tmp, "w", zipfile.ZIP_DEFLATED)
    for info, data in out:
        zi = zipfile.ZipInfo(info.filename, date_time=info.date_time)
        zi.compress_type = info.compress_type
        zi.external_attr = info.external_attr
        zo.writestr(zi, data)
    zo.close()
    os.replace(tmp, path)
    return changed


if __name__ == "__main__":
    total = 0
    for root in ROOTS:
        for dp, dn, fn in os.walk(root):
            if ".git" in dp or "reversed_work" in dp:
                continue
            for f in fn:
                if not f.lower().endswith((".m3d", ".a3d")):
                    continue
                if ".bak" in f.lower() or "$$$" in f or f.endswith(".tmp"):
                    continue
                p = os.path.join(dp, f)
                try:
                    n = patch_file(p)
                except Exception as e:
                    print("ERR", os.path.relpath(p, root), repr(e))
                    continue
                if n:
                    total += n
                    print("cleaned", n, "|", os.path.relpath(p, root))
    print("TOTAL cleaned base properties:", total)
