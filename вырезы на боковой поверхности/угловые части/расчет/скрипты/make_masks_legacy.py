import os, math, json, numpy as np
from PIL import Image, ImageDraw
from scipy import ndimage
from shapely.geometry import Polygon
from shapely.ops import unary_union

BASE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
MASK_DIR = os.path.join(BASE, "маски")
REN_DIR = os.path.join(BASE, "рендеры")
os.makedirs(MASK_DIR, exist_ok=True)
os.makedirs(REN_DIR, exist_ok=True)

W, H = 80.0, 108.0
DS = 12
SS = 2
PXW, PXH = int(W * DS), int(H * DS)
DW, DH = PXW * SS, PXH * SS
Z_C = -25.5
FILLET = 1.6          # скругление углов окон, мм
SHEAR = 0.16          # наклон решётки фермы: сдвиг x на 0.16*y (длинные стороны окон параллельны)
FRAME = 6.5           # толщина наружной рамы фермы, мм


def cavity_h(v):
    """полуширина внутренней полости фермы (без наружной рамы 6 мм): низ 18.5, верх 14.0"""
    return 18.5 - 0.047 * (v + 48.0)


# окна в локальном кадре фермы (u — поперёк, v — вдоль вертикали), все вытянутые трапеции/треугольники,
# соседние окна разделены параллельными стойками (общие горизонтальные основания и параллельные наклонные стороны)
TEMPLATE_A = [
    # верхняя вытянутая трапеция под скошенной шапкой
    [(-8.0, 29.0), (-5.0, 46.0), (3.0, 46.0), (8.0, 29.0)],
    # левая вытянутая трапеция (верхняя пара) и правый вытянутый треугольник с параллельной стороной
    [(-15.0, 23.0), (-4.0, 23.0), (-1.0, 1.0), (-13.0, 1.0)],
    [(5.0, 23.0), (15.0, 23.0), (8.0, 1.0)],
    # левый вытянутый треугольник и правая трапеция с параллельной стороной (нижняя пара)
    [(-16.0, -5.0), (-16.0, -23.0), (-7.0, -23.0)],
    [(-7.5, -5.0), (14.0, -5.0), (10.0, -23.0), (1.5, -23.0)],
    # нижняя вытянутая трапеция (расширяется к низу фермы)
    [(-10.0, -29.0), (4.0, -29.0), (10.0, -44.0), (-16.0, -44.0)],
]

TEMPLATE_B = [
    # верхняя вытянутая трапеция (сужается вниз)
    [(-9.0, 46.0), (5.0, 46.0), (2.0, 29.0), (-4.0, 29.0)],
    # центральная длинная трапеция
    [(-9.0, 25.0), (9.0, 25.0), (7.0, 4.0), (-7.0, 4.0)],
    # нижняя пара: левая вытянутая трапеция + правый вытянутый треугольник с параллельными сторонами
    [(-14.0, -2.0), (-6.0, -2.0), (-1.0, -21.0), (-9.0, -21.0)],
    [(4.0, -2.0), (15.0, -2.0), (9.0, -21.0)],
    # нижняя вытянутая трапеция
    [(-8.0, -27.0), (4.0, -27.0), (12.0, -44.0), (-14.0, -44.0)],
]

DESIGNS = {
    1: ("Ферма A", TEMPLATE_A, 1.0),
    2: ("Ферма A (зеркало)", TEMPLATE_A, -1.0),
    3: ("Ферма B", TEMPLATE_B, 1.0),
    4: ("Ферма B (зеркало)", TEMPLATE_B, -1.0),
}


def rounded_polygon(pts, fillet):
    p = Polygon(pts)
    if not p.is_valid:
        p = p.buffer(0)
    q = p.buffer(-fillet, join_style=1).buffer(fillet, join_style=1)
    return list(q.exterior.coords)


def transform(pts, mirror, shear):
    out = []
    for u, v in pts:
        u = u * mirror
        x = u + shear * v * mirror
        out.append((x, v))
    return out


def P(x, y):
    return ((x + W / 2.0) * DS * SS, (H / 2.0 - y) * DS * SS)


def stats(arr):
    cut = arr > 127
    wall = ~cut
    lab, n = ndimage.label(wall, structure=np.array([[0, 1, 0], [1, 1, 1], [0, 1, 0]]))
    border = set(np.unique(np.r_[lab[0, :], lab[-1, :], lab[:, 0], lab[:, -1]]))
    isl = [i for i in range(1, n + 1) if i not in border and (lab == i).sum() >= 2.0 * DS * DS]
    clab, cn = ndimage.label(cut)
    mx = 0
    for row in cut:
        d = np.diff(np.r_[0, row.astype(int), 0])
        st = np.where(d == 1)[0]; en = np.where(d == -1)[0]
        if len(st):
            mx = max(mx, float((en - st).max() / DS))
    return dict(cut_frac=round(float(cut.mean()), 4), cut_area_mm2=round(float(cut.mean()) * W * H, 1),
                n_windows=int(cn), islands=len(isl),
                islands_area_mm2=round(sum((lab == i).sum() for i in isl) / DS / DS, 1),
                max_bridge_mm=round(mx, 1))


def make_masks():
    meta = {}
    for ci, (name, tpl, mirror) in DESIGNS.items():
        # филетированные окна в локальном кадре, затем наклон/зеркало и центровка в окне 80x108
        wins = []
        for poly in tpl:
            rp = rounded_polygon(poly, FILLET)
            wins.append(transform(rp, mirror, SHEAR))
        allp = np.array([p for w in wins for p in w])
        cx = (allp[:, 0].min() + allp[:, 0].max()) / 2
        cy = (allp[:, 1].min() + allp[:, 1].max()) / 2
        wins = [[(x - cx, y - cy) for x, y in w] for w in wins]
        allp = np.array([p for w in wins for p in w])
        # вырез = светящаяся ферма: силуэт (выпуклая оболочка окон + наружная рама 6.5 мм) минус окна
        union = unary_union([Polygon(w) for w in wins])
        silhouette = union.convex_hull.buffer(FRAME, join_style=1)
        frame = silhouette.difference(union)
        geoms = list(frame.geoms) if frame.geom_type == "MultiPolygon" else [frame]
        im = Image.new("L", (DW, DH), 0)
        d = ImageDraw.Draw(im)
        for g in geoms:
            ext = list(g.exterior.coords)
            d.polygon([P(x, y) for x, y in ext], fill=255)
            for hole in g.interiors:
                d.polygon([P(x, y) for x, y in list(hole.coords)], fill=0)
        arr = np.asarray(im.resize((PXW, PXH), Image.Resampling.LANCZOS), dtype=np.uint8)
        Image.fromarray(arr, "L").save(os.path.join(MASK_DIR, f"угол_{ci}_архив.png"))
        Image.fromarray(np.where(arr > 127, 255, 0).astype(np.uint8), "L").save(
            os.path.join(MASK_DIR, f"угол_{ci}_архив_bw.png"))
        st = stats(arr)
        meta[f"corner{ci}"] = dict(name=name, template="A" if "A" in name else "B", mirror=mirror,
                                   shear=SHEAR, fillet_mm=FILLET, frame_mm=FRAME, window_mm=[W, H], z_center=Z_C,
                                   windows=len(wins), stats=st)
        print(f"угол {ci} «{name}»: windows={len(wins)} cut={st['cut_frac']*100:.1f}% comps={st['n_windows']} "
              f"islands={st['islands']} max_chord={st['max_bridge_mm']} mm "
              f"bbox x[{allp[:,0].min():.1f}..{allp[:,0].max():.1f}] y[{allp[:,1].min():.1f}..{allp[:,1].max():.1f}]")
    with open(os.path.join(MASK_DIR, "архив_углы.json"), "w", encoding="utf-8") as f:
        json.dump(meta, f, ensure_ascii=False, indent=1)
    return meta


if __name__ == "__main__":
    make_masks()
