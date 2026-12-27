import os, sys, json, math, numpy as np, trimesh
from PIL import Image, ImageDraw
import xml.etree.ElementTree as ET

BASE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
PROJ = os.path.dirname(os.path.dirname(os.path.dirname(BASE)))
STL_DIR = os.path.join(PROJ, "вырезы на боковой поверхности", "углы без вырезов")
MASK_DIR = os.path.join(BASE, "маски")
CONT_DIR = os.path.join(BASE, "контуры")
os.makedirs(MASK_DIR, exist_ok=True)
os.makedirs(CONT_DIR, exist_ok=True)

CORNER_DIAG = {1: 45.0, 2: -45.0, 3: -135.0, 4: 135.0}
CORNER_VARIANT = {1: "2", 2: "6", 3: "7", 4: "11"}
MARGIN = 4.0
Z_BOTTOM = -83.0
ZTOP_SAFE = 34.2   # нижняя точка волнистого верхнего шва (консервативно ниже фактических 34.27..34.57)
DS = 12
SS = 2


def corner_profile(i):
    m = trimesh.load(os.path.join(STL_DIR, f"стенка_угол_{i}.stl"), process=True)
    n = np.asarray(m.face_normals); c = np.asarray(m.triangles_center); v = np.asarray(m.vertices)
    nl = np.linalg.norm(n, axis=1); rc = np.hypot(c[:, 0], c[:, 1])
    er = (n[:, 0] * c[:, 0] + n[:, 1] * c[:, 1]) / (nl * rc)
    outer = (er > 0.8) & (np.abs(n[:, 2]) < 0.32 * nl)
    fi = np.asarray(m.faces)[outer]
    vo = v[np.unique(fi)]
    ang = np.degrees(np.arctan2(vo[:, 1], vo[:, 0])); rr = np.hypot(vo[:, 0], vo[:, 1])
    amin, amax = float(ang.min()), float(ang.max())
    bins = np.arange(amin - 0.075, amax + 0.225, 0.15)
    xs, ys = [], []
    for k in range(len(bins) - 1):
        sel = (ang >= bins[k]) & (ang < bins[k + 1])
        if sel.sum() >= 3:
            xs.append(0.5 * (bins[k] + bins[k + 1])); ys.append(np.median(rr[sel]))
    xs = np.array(xs); ys = np.array(ys)
    th = np.radians(xs); dth = np.gradient(th)
    ds = np.sqrt(ys ** 2 + np.gradient(ys, th) ** 2) * dth
    s = np.r_[0.0, np.cumsum(ds[:-1])]
    sd = float(np.interp(CORNER_DIAG[i], xs, s))
    # крайние точки боковых швов по рёбрам границы наружной поверхности
    outer2 = (er > 0.75) & (np.abs(n[:, 2]) < 0.4 * nl)
    fo = np.asarray(m.faces)[outer2]
    edges = {}
    for f in fo:
        for a, b in ((f[0], f[1]), (f[1], f[2]), (f[2], f[0])):
            e = (a, b) if a < b else (b, a)
            edges[e] = edges.get(e, 0) + 1
    be = np.array([e for e, cnt in edges.items() if cnt == 1])
    ev = v[np.unique(be)]
    ea = np.degrees(np.arctan2(ev[:, 1], ev[:, 0]))
    eu = np.interp(ea, xs, s) - sd
    return dict(corner=i, ang=xs, r=ys, s=s, sd=sd,
                u_min=float(eu.min()), u_max=float(eu.max()))


# --- новый ключевой шов плоская/угол: границы на раскроенной поверхности угла ---
SEAM_P = {1: 57.0, 2: 45.0, 3: 59.5, 4: 42.5}
WAVE_AMP = 1.5; WAVE_PERIOD = 50.0; WAVE_Z0 = -48.5
KEY_RAMP = 3.5; KEY_TABS = [(-83.0, -47.5), (-39.5, -4.5), (3.0, 31.5)]
def seam_delta(z):
    z = np.asarray(z, float)
    w = WAVE_AMP * np.sin(2 * np.pi * (z - WAVE_Z0) / WAVE_PERIOD)
    k = np.zeros_like(z)
    for z0, z1 in KEY_TABS:
        up = np.clip((z - z0) / KEY_RAMP, 0, 1) * KEY_RAMP
        down = np.clip((z1 + KEY_RAMP - z) / KEY_RAMP, 0, 1) * KEY_RAMP
        k += np.minimum(up, down)
    return w + k
def _theta_for_coord(xs, coord, target):
    order = np.argsort(coord)
    return float(np.interp(target, coord[order], xs[order]))
def seam_u_bounds(ci, prof):
    xs = prof["ang"]; rr = prof["r"]; s = prof["s"]; sd = prof["sd"]
    th = np.radians(xs); x = rr * np.cos(th); y = rr * np.sin(th)
    zg = np.linspace(Z_BOTTOM + MARGIN, ZTOP_SAFE - MARGIN, 300)
    dd = seam_delta(zg)
    if ci == 1:
        lo_t = SEAM_P[1] + dd + 0.2; hi_t = SEAM_P[4] + dd + 0.2
        ulo = [np.interp(_theta_for_coord(xs, y, v), xs, s) - sd for v in lo_t]
        uhi = [np.interp(_theta_for_coord(xs, x, v), xs, s) - sd for v in hi_t]
    elif ci == 2:
        lo_t = SEAM_P[2] + dd + 0.2; hi_t = SEAM_P[1] + dd + 0.2
        ulo = [np.interp(_theta_for_coord(xs, x, v), xs, s) - sd for v in lo_t]
        uhi = [np.interp(_theta_for_coord(xs, -y, v), xs, s) - sd for v in hi_t]
    elif ci == 3:
        lo_t = -(SEAM_P[3] + dd + 0.2); hi_t = -(SEAM_P[2] + dd + 0.2)
        ulo = [np.interp(_theta_for_coord(xs, y, v), xs, s) - sd for v in lo_t]
        uhi = [np.interp(_theta_for_coord(xs, x, v), xs, s) - sd for v in hi_t]
    else:
        lo_t = -(SEAM_P[4] + dd + 0.2); hi_t = SEAM_P[3] + dd + 0.2
        ulo = [np.interp(_theta_for_coord(xs, x, v), xs, s) - sd for v in lo_t]
        uhi = [np.interp(_theta_for_coord(xs, y, v), xs, s) - sd for v in hi_t]
    return max(ulo) + MARGIN, min(uhi) - MARGIN

def polys_from_variant(vi):
    data = VARIANT_DATA[vi]
    return {int(k): v for k, v in data["polygons_mm"].items()}


VARIANT_DATA = json.load(open(os.path.join(MASK_DIR, "варианты_окон.json"), encoding="utf-8"))


def main():
    out = {}
    contour_out = {"описание": "Контуры окон вариантов 2, 6, 7, 11 на развёртке наружной поверхности угловых деталей; координаты u — длина дуги от диагонали угла (мм), z — высота сборки (мм).",
                   "запас_до_швов_мм": MARGIN, "нижняя_граница_z": Z_BOTTOM, "верхний_шов_z_min": ZTOP_SAFE,
                   "углы": {}}
    for ci in range(1, 5):
        vi = CORNER_VARIANT[ci]
        prof = corner_profile(ci)
        u0, u1 = seam_u_bounds(ci, prof)
        z0 = Z_BOTTOM + MARGIN; z1 = ZTOP_SAFE - MARGIN
        polys = polys_from_variant(vi)
        xs_all = [p[0] for poly in polys.values() for p in poly]
        ys_all = [p[1] for poly in polys.values() for p in poly]
        xc = 0.5 * (min(xs_all) + max(xs_all)); yc = 0.5 * (min(ys_all) + max(ys_all))
        pw = max(xs_all) - min(xs_all); ph = max(ys_all) - min(ys_all)
        uc = 0.5 * (u0 + u1); zc = 0.5 * (z0 + z1)
        sx = (u1 - u0) / pw; sy = (z1 - z0) / ph
        newpolys = {}
        for k, poly in polys.items():
            newpolys[k] = [[round(uc + sx * (x - xc), 4), round(zc + sy * (y - yc), 4)] for x, y in poly]
        # маска в пикселях на окно [u0,u1]x[z0,z1]
        Wmm = u1 - u0; Hmm = z1 - z0
        PXW = int(round(Wmm * DS)); PXH = int(round(Hmm * DS))
        DW, DH = PXW * SS, PXH * SS
        im = Image.new("L", (DW, DH), 0); d = ImageDraw.Draw(im)
        def P(u, z):
            return ((u - u0) / Wmm * DW, (z1 - z) / Hmm * DH)
        for k in sorted(newpolys):
            d.polygon([P(u, z) for u, z in newpolys[k]], fill=255)
        arr = np.asarray(im.resize((PXW, PXH), Image.Resampling.LANCZOS), dtype=np.uint8)
        fname = f"угол_{ci}_вариант{int(vi):02d}.png"
        Image.fromarray(arr, "L").save(os.path.join(MASK_DIR, fname))
        Image.fromarray(np.where(arr > 127, 255, 0).astype(np.uint8), "L").save(
            os.path.join(MASK_DIR, f"угол_{ci}_вариант{int(vi):02d}_bw.png"))
        cut_frac = float((arr > 127).mean())
        out[str(ci)] = dict(corner=ci, variant=int(vi), variant_name=VARIANT_DATA[vi]["name"],
                            mask_file=fname, mask_px=[PXW, PXH],
                            window_u=[round(u0, 4), round(u1, 4)], window_z=[round(z0, 4), round(z1, 4)],
                            scale_u=round(sx, 6), scale_z=round(sy, 6),
                            bbox_center_plate=[round(xc, 4), round(yc, 4)],
                            bbox_size_plate=[round(pw, 4), round(ph, 4)],
                            center_u=round(uc, 4), center_z=round(zc, 4),
                            corner_u=[round(prof["u_min"], 4), round(prof["u_max"], 4)],
                            corner_width=round(prof["u_max"] - prof["u_min"], 4),
                            cut_frac=round(cut_frac, 5),
                            margin_mm=MARGIN,
                            polygons_uz={str(k): v for k, v in newpolys.items()})
        contour_out["углы"][str(ci)] = dict(variant=int(vi), variant_name=VARIANT_DATA[vi]["name"],
                                            window_u=[round(u0, 4), round(u1, 4)], window_z=[round(z0, 4), round(z1, 4)],
                                            scale_u=round(sx, 6), scale_z=round(sy, 6), margin_mm=MARGIN,
                                            polygons_uz={str(k): v for k, v in newpolys.items()})
        print(f"угол {ci} -> вариант {vi} ({VARIANT_DATA[vi]['name']}): окно u [{u0:.2f},{u1:.2f}] ({u1-u0:.2f} мм) z [{z0:.2f},{z1:.2f}] ({z1-z0:.2f} мм); масштаб sx={sx:.4f} sy={sy:.4f} (x{sx/sy:.2f}); вырез {cut_frac*100:.2f}%")
    json.dump(out, open(os.path.join(MASK_DIR, "углы_варианты.json"), "w", encoding="utf-8"), ensure_ascii=False, indent=1)
    json.dump(contour_out, open(os.path.join(CONT_DIR, "углы_варианты_контуры.json"), "w", encoding="utf-8"), ensure_ascii=False, indent=1)
    print("saved masks/meta/contours")

if __name__ == "__main__":
    main()
