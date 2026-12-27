import os, math, json, numpy as np
from PIL import Image, ImageDraw, ImageFont, ImageFilter
from scipy import ndimage
from shapely.geometry import Polygon, box
from shapely import affinity
from shapely.ops import unary_union, nearest_points

BASE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
MASK_DIR = os.path.join(BASE, "маски")
REN_DIR = os.path.join(BASE, "рендеры")
VAR_DIR = os.path.join(REN_DIR, "варианты_окон")
os.makedirs(VAR_DIR, exist_ok=True)
UI = r"C:/Windows/Fonts/segoeui.ttf"; UIB = r"C:/Windows/Fonts/segoeuib.ttf"


def F(sz, bold=False):
    return ImageFont.truetype(UIB if bold else UI, sz)


def chamfer(pts, d):
    a = np.asarray(pts, float); n = len(a); out = []
    for i in range(n):
        p = a[i]; pa = a[i - 1]; pb = a[(i + 1) % n]
        va = pa - p; vb = pb - p
        la = np.linalg.norm(va); lb = np.linalg.norm(vb)
        da = min(d, 0.45 * la); db = min(d, 0.45 * lb)
        out.append(tuple(p + va / la * da)); out.append(tuple(p + vb / lb * db))
    return Polygon(out)


def form_templates():
    t = {}
    s2 = chamfer([(-20, -24), (20, -24), (4, 30)], 6)
    t[2] = dict(glow=[s2], band=[s2.buffer(9, join_style=1).difference(s2)], groove=[s2.buffer(-4).exterior],
                ref=np.array([4.0, 30.0]) - np.array(s2.centroid.coords[0]))
    base7 = chamfer([(-32, -12), (-20, -26), (24, -22), (36, 0), (18, 26), (-16, 24)], 4)
    vcut = Polygon([(-42, 10), (-12, 16), (-26, -6), (-42, 0)])
    socket = base7.difference(vcut)
    inner7 = base7.buffer(-6, join_style=1).difference(vcut)
    t[7] = dict(glow=[inner7], band=[socket.difference(inner7)], groove=[inner7.buffer(-3.5).exterior],
                ref=np.array([36.0, 0.0]) - np.array(base7.centroid.coords[0]))
    s11 = chamfer([(-14, -10), (12, -10), (16, 8), (-4.2, 14)], 5)
    t[11] = dict(glow=[s11], band=[s11.buffer(6, join_style=1).difference(s11)], groove=[s11.buffer(-2.5).exterior],
                 ref=np.array([16.0, 8.0]) - np.array(s11.centroid.coords[0]))
    return t


def rings(g):
    out = []
    gs = list(g.geoms) if g.geom_type == "MultiPolygon" else [g]
    for p in gs:
        if p.geom_type == "Polygon":
            out.append((list(p.exterior.coords), [list(i.coords) for i in p.interiors]))
    return out


def apply_affine_pts(pts, A, t):
    a = np.asarray(pts, float)
    return (a @ A.T + t).tolist()


def rot2(deg):
    th = math.radians(deg); c, s = math.cos(th), math.sin(th)
    return np.array([[c, -s], [s, c]])


def grid_axis(p):
    pts = list(p.exterior.coords)[:-1]
    edges = []
    for i in range(len(pts)):
        a = np.asarray(pts[i], float)
        b = np.asarray(pts[(i + 1) % len(pts)], float)
        d = b - a
        edges.append((float(np.linalg.norm(d)), math.degrees(math.atan2(d[1], d[0])) % 180))
    return max(edges, key=lambda e: e[0])[1]


def to_grid(p, target):
    delta = (target - grid_axis(p) + 90) % 180 - 90
    return affinity.rotate(p, delta, origin=p.centroid)


def normalize_shape(p, target, aspect, target_area):
    q = p
    for _ in range(20):
        rect = q.minimum_rotated_rectangle
        rp = np.array(list(rect.exterior.coords)[:4], float)
        e1 = rp[1] - rp[0]
        e2 = rp[2] - rp[1]
        l1 = float(np.linalg.norm(e1))
        l2 = float(np.linalg.norm(e2))
        if l2 > l1:
            e1, e2 = e2, e1
            l1, l2 = l2, l1
        e1 = e1 / l1
        e2 = e2 / l2
        fill = q.area / (l1 * l2)
        mrr_area = target_area / fill
        long = math.sqrt(mrr_area * aspect)
        short = math.sqrt(mrr_area / aspect)
        basis = np.array([e1, e2])
        transform = basis.T @ np.diag([long / l1, short / l2]) @ basis
        q = affinity.affine_transform(q, [transform[0, 0], transform[0, 1], transform[1, 0], transform[1, 1], 0, 0])
    return to_grid(q, target)


def initial_layout(replacements, polys, templates, target):
    result = {}
    for k, slot in polys.items():
        if k in replacements:
            p = templates[replacements[k]]["glow"][0]
        else:
            p = slot
        p = normalize_shape(p, target, NORMALIZE_ASPECT, TARGET_WINDOW_AREA_MM2)
        result[k] = affinity.translate(p, slot.centroid.x - p.centroid.x, slot.centroid.y - p.centroid.y)
    return result


def clamp_to_plate(p):
    minx, miny, maxx, maxy = p.bounds
    lo_x = -PLATE_W / 2 + MIN_WALL_MM
    hi_x = PLATE_W / 2 - MIN_WALL_MM
    lo_y = -PLATE_H / 2 + MIN_WALL_MM
    hi_y = PLATE_H / 2 - MIN_WALL_MM
    dx = 0.0
    dy = 0.0
    if minx < lo_x:
        dx = lo_x - minx
    elif maxx > hi_x:
        dx = hi_x - maxx
    if miny < lo_y:
        dy = lo_y - miny
    elif maxy > hi_y:
        dy = hi_y - maxy
    q = affinity.translate(p, dx, dy)
    if q.within(SAFE_PLATE):
        return q
    center = SAFE_PLATE.centroid
    vx = center.x - q.centroid.x
    vy = center.y - q.centroid.y
    lo = 0.0
    hi = 1.0
    for _ in range(32):
        mid = (lo + hi) / 2
        test = affinity.translate(q, vx * mid, vy * mid)
        if test.within(SAFE_PLATE):
            hi = mid
        else:
            lo = mid
    return affinity.translate(q, vx * hi, vy * hi)


def separate(p, q, index):
    d = p.distance(q)
    if d >= MIN_WALL_MM + 0.02:
        return p, q
    if d > 1e-7:
        a, b = nearest_points(p, q)
        vx = a.x - b.x
        vy = a.y - b.y
    else:
        vx = p.centroid.x - q.centroid.x
        vy = p.centroid.y - q.centroid.y
    norm = math.hypot(vx, vy)
    if norm < 1e-7:
        angle = 0.37 * index
        vx = math.cos(angle)
        vy = math.sin(angle)
        norm = 1.0
    vx /= norm
    vy /= norm
    if d > 1e-7:
        amount = MIN_WALL_MM - d + 0.04
    else:
        amount = 1.0
        for _ in range(30):
            pp = affinity.translate(p, vx * amount / 2, vy * amount / 2)
            qq = affinity.translate(q, -vx * amount / 2, -vy * amount / 2)
            if pp.distance(qq) >= MIN_WALL_MM + 0.04:
                break
            amount *= 2
    pp = affinity.translate(p, vx * amount / 2, vy * amount / 2)
    qq = affinity.translate(q, -vx * amount / 2, -vy * amount / 2)
    return clamp_to_plate(pp), clamp_to_plate(qq)


def polygon_metrics(polys):
    keys = sorted(polys)
    pair = (float("inf"), None)
    for i, a in enumerate(keys):
        for b in keys[i + 1:]:
            d = polys[a].distance(polys[b])
            if d < pair[0]:
                pair = (d, (a, b))
    edge = min((PLATE.boundary.distance(p), k) for k, p in polys.items())
    valid = all(p.is_valid and p.geom_type == "Polygon" and not p.interiors for p in polys.values())
    material = PLATE.difference(unary_union(list(polys.values())))
    eroded = material.buffer(-MIN_WALL_MM / 2, join_style=1)
    connected = not eroded.is_empty and eroded.geom_type == "Polygon"
    return pair, edge, valid, connected


def size_metrics(polys, target):
    keys = sorted(polys)
    areas = [polys[k].area for k in keys]
    grid_dims = []
    mrr_dims = []
    for k in keys:
        p = polys[k]
        q = affinity.rotate(p, -target, origin=p.centroid)
        minx, miny, maxx, maxy = q.bounds
        grid_dims.append((maxx - minx, maxy - miny))
        rect = p.minimum_rotated_rectangle
        rp = np.array(list(rect.exterior.coords)[:4], float)
        lengths = [float(np.linalg.norm(rp[(i + 1) % 4] - rp[i])) for i in range(4)]
        mrr_dims.append((max(lengths), min(lengths)))
    area_ratio = max(areas) / min(areas)
    grid_width_ratio = max(d[0] for d in grid_dims) / min(d[0] for d in grid_dims)
    grid_height_ratio = max(d[1] for d in grid_dims) / min(d[1] for d in grid_dims)
    mrr_long_ratio = max(d[0] for d in mrr_dims) / min(d[0] for d in mrr_dims)
    mrr_short_ratio = max(d[1] for d in mrr_dims) / min(d[1] for d in mrr_dims)
    return {
        "area_ratio": area_ratio,
        "grid_width_ratio": grid_width_ratio,
        "grid_height_ratio": grid_height_ratio,
        "mrr_long_ratio": mrr_long_ratio,
        "mrr_short_ratio": mrr_short_ratio,
        "max_ratio": max(area_ratio, grid_width_ratio, grid_height_ratio, mrr_long_ratio, mrr_short_ratio),
        "mean_area_mm2": float(np.mean(areas)),
        "areas_mm2": {str(k): round(polys[k].area, 4) for k in keys},
        "mrr_mm": {str(k): [round(max(lengths), 4), round(min(lengths), 4)] for k, lengths in zip(keys, mrr_dims)}
    }


def layout_polygons(replacements, polys, templates, target):
    initial = initial_layout(replacements, polys, templates, target)
    for attempt in range(12):
        factor = 1.0 - attempt * 0.04
        current = {k: affinity.scale(p, factor, factor, origin=p.centroid) for k, p in initial.items()}
        current = {k: clamp_to_plate(p) for k, p in current.items()}
        for iteration in range(500):
            keys = sorted(current)
            for i, a in enumerate(keys):
                for j in range(i + 1, len(keys)):
                    b = keys[j]
                    current[a], current[b] = separate(current[a], current[b], i + j)
            for k in keys:
                current[k] = clamp_to_plate(current[k])
            pair, edge, valid, connected = polygon_metrics(current)
            if valid and connected and pair[0] >= MIN_WALL_MM - 1e-6 and edge[0] >= MIN_WALL_MM - 1e-6:
                return current, factor, pair, edge, iteration + 1
            if valid and pair[0] >= MIN_WALL_MM - 1e-6 and edge[0] >= MIN_WALL_MM - 1e-6 and not connected:
                current = {k: affinity.scale(p, 0.98, 0.98, origin=p.centroid) for k, p in current.items()}
    raise RuntimeError("Не удалось разместить окна с зазором %.2f мм" % MIN_WALL_MM)


def bg_gradient(Wp, Hp):
    y = np.linspace(0, 1, Hp, dtype=np.float32)[:, None]
    x = np.linspace(-1, 1, Wp, dtype=np.float32)[None, :]
    top = np.array([26, 9, 36], np.float32); bot = np.array([7, 4, 13], np.float32)
    bg = top[None, None, :] * (1 - y[:, :, None]) + bot[None, None, :] * y[:, :, None]
    bg = np.repeat(bg, Wp, axis=1)
    yy = np.linspace(-1, 1, Hp, dtype=np.float32)[:, None] * (Hp / Wp)
    rr = np.sqrt((x * 2.0) ** 2 + (yy * 2.0) ** 2)
    bg += (np.clip(1 - rr, 0, 1) ** 2)[:, :, None] * np.array([60, 16, 62], np.float32)[None, None, :]
    return np.clip(bg, 0, 255).astype(np.float32)


PLATE_W, PLATE_H = 60.0, 114.0
MIN_WALL_MM = 3.2
TARGET_WINDOW_AREA_MM2 = 160.0
NORMALIZE_ASPECT = 1.6
GRID_ANGLE_DEG = math.degrees(math.atan2(1.0, 0.16))
PLATE = box(-PLATE_W / 2 + 6.5, -PLATE_H / 2 + 6.5, PLATE_W / 2 - 6.5, PLATE_H / 2 - 6.5).buffer(6.5, join_style=1)
SAFE_PLATE = PLATE.buffer(-MIN_WALL_MM, join_style=1)


def draw_plate(base_windows, glow_rings, band_rings, grooves, Wp=900, Hp=1500, PPM=9.0):
    SS = 2; px_mm = PPM * SS
    cw, chp = Wp * SS, Hp * SS
    plate_cx, plate_cy = cw / 2, chp * 0.455
    plate_w_px = PLATE_W * px_mm; plate_h_px = PLATE_H * px_mm
    x0 = plate_cx - plate_w_px / 2; y0 = plate_cy - plate_h_px / 2
    x1 = plate_cx + plate_w_px / 2; y1 = plate_cy + plate_h_px / 2

    def mm2px(xm, ym):
        return (plate_cx + xm * px_mm, plate_cy - ym * px_mm)

    mask_im = Image.new("L", (cw, chp), 0); dm = ImageDraw.Draw(mask_im)
    for pts in base_windows:
        dm.polygon([mm2px(x, y) for x, y in pts], fill=255)
    for ext, ints in glow_rings:
        dm.polygon([mm2px(x, y) for x, y in ext], fill=255)
        for hole in ints:
            dm.polygon([mm2px(x, y) for x, y in hole], fill=0)
    mask = np.asarray(mask_im, np.float32) / 255.0

    plate_im = Image.new("L", (cw, chp), 0)
    ImageDraw.Draw(plate_im).rounded_rectangle((x0, y0, x1, y1), radius=6.5 * px_mm, fill=255)
    plate = np.asarray(plate_im, np.float32) / 255.0

    bg = bg_gradient(Wp, Hp)
    a = np.asarray(Image.fromarray(bg.astype(np.uint8), "RGB").resize((cw, chp), Image.Resampling.BICUBIC), np.float32)
    yy, xx = np.mgrid[0:chp, 0:cw].astype(np.float32)
    u = (xx - plate_cx) / plate_w_px; v = (yy - plate_cy) / plate_h_px
    base_top = np.array([62, 46, 78], np.float32); base_bot = np.array([30, 22, 42], np.float32)
    t = (v + 0.5)
    plate_col = base_top[None, None, :] * (1 - t[:, :, None]) + base_bot[None, None, :] * t[:, :, None]
    rng = np.random.default_rng(7)
    br = rng.normal(0, 1, (chp, cw)).astype(np.float32)
    br = np.asarray(Image.fromarray(np.clip(br * 28 + 128, 0, 255).astype(np.uint8), "L").filter(ImageFilter.GaussianBlur(radius=0.6)), np.float32) / 255.0
    streak = np.sin((xx * 0.9 + yy * 0.5) * 0.35) * 0.5 + 0.5
    plate_col *= (0.86 + 0.22 * br[:, :, None]) * (0.92 + 0.10 * streak[:, :, None])
    grad = np.clip(1.0 - 0.35 * ((u + 0.5) * 0.6 + (v + 0.5) * 0.8), 0.55, 1.15)
    plate_col *= grad[:, :, None]
    rim_plate = np.clip(np.maximum.reduce([np.abs(u) * 1.05, np.abs(v) * 0.95]) - 0.86, 0, 0.14) / 0.14
    plate_col += rim_plate[:, :, None] * np.array([120, 40, 120], np.float32)[None, None, :] * 0.55
    pl = plate.copy()
    edge_outer = np.clip(pl - ndimage.binary_erosion(pl > 0.5, iterations=max(1, int(0.55 * px_mm))).astype(np.float32), 0, 1)
    plate_col += edge_outer[:, :, None] * np.array([150, 120, 190], np.float32) * 0.55
    inner_sh = np.clip(ndimage.binary_erosion(pl > 0.5, iterations=max(1, int(0.25 * px_mm))).astype(np.float32) -
                       ndimage.binary_erosion(pl > 0.5, iterations=int(2.4 * px_mm)).astype(np.float32), 0, 1)
    plate_col *= (1 - 0.35 * inner_sh[:, :, None])
    a = a * (1 - plate[:, :, None]) + plate_col * plate[:, :, None]

    # рамки-окантовки вставленных форм
    for ext, ints in band_rings:
        bim = Image.new("L", (cw, chp), 0); db = ImageDraw.Draw(bim)
        db.polygon([mm2px(x, y) for x, y in ext], fill=255)
        for hole in ints:
            db.polygon([mm2px(x, y) for x, y in hole], fill=0)
        bm = np.asarray(bim, np.float32) / 255.0
        band_col = np.array([78, 60, 98], np.float32)
        shade = np.clip(0.85 + 0.30 * (1 - t), 0.6, 1.2)
        a = a * (1 - bm[:, :, None]) + band_col[None, None, :] * shade[:, :, None] * bm[:, :, None]
        lim = Image.new("L", (cw, chp), 0); dl = ImageDraw.Draw(lim)
        dim = Image.new("L", (cw, chp), 0); dd = ImageDraw.Draw(dim)
        for ring in [ext] + ints:
            pp = [mm2px(x, y) for x, y in ring]
            dl.line(pp, fill=255, width=max(2, int(0.42 * px_mm)), joint="curve")
            dd.line(pp, fill=255, width=max(1, int(0.20 * px_mm)), joint="curve")
        el = np.asarray(lim, np.float32) / 255.0; ed = np.asarray(dim, np.float32) / 255.0
        a += el[:, :, None] * np.array([175, 140, 205], np.float32) * 0.50
        a *= (1 - 0.50 * ed[:, :, None])

    # канавки
    for gl in grooves:
        pp = [mm2px(x, y) for x, y in gl]
        lim = Image.new("L", (cw, chp), 0); ImageDraw.Draw(lim).line(pp, fill=255, width=max(2, int(0.36 * px_mm)), joint="curve")
        e = np.asarray(lim, np.float32) / 255.0
        a *= (1 - 0.50 * e[:, :, None])
        lih = Image.new("L", (cw, chp), 0); ImageDraw.Draw(lih).line([(x + 2, y + 2) for x, y in pp], fill=255, width=max(1, int(0.12 * px_mm)), joint="curve")
        eh = np.asarray(lih, np.float32) / 255.0
        a += eh[:, :, None] * np.array([255, 215, 235], np.float32) * 0.30

    cut = (mask > 0.5) & (plate > 0.5)
    gy = np.clip((yy - y0) / plate_h_px, 0, 1)
    hot = np.array([248, 38, 142], np.float32)[None, None, :] * (1 - gy[:, :, None]) + \
          np.array([255, 126, 74], np.float32)[None, None, :] * gy[:, :, None]
    gx = np.clip((xx - x0) / plate_w_px, 0, 1)
    hot = hot * (1 - 0.12 * gx[:, :, None]) + np.array([255, 80, 140], np.float32)[None, None, :] * 0.12 * gx[:, :, None]
    m = cut.astype(np.float32)
    dil = ndimage.binary_dilation(cut, iterations=max(1, int(0.55 * px_mm))).astype(np.float32)
    a *= (1 - 0.42 * np.clip(dil - m, 0, 1)[:, :, None])
    er = ndimage.binary_erosion(cut, iterations=max(1, int(0.30 * px_mm))).astype(np.float32)
    edge_in = np.clip(m - er, 0, 1)
    fill = hot * 0.98 + 18.0
    fill *= (1 - 0.22 * (1 - edge_in[:, :, None]))
    a = a * (1 - m[:, :, None]) + fill * m[:, :, None]
    a += edge_in[:, :, None] * np.array([255, 210, 225], np.float32) * 0.42 * m[:, :, None]
    mimg = Image.fromarray((np.clip(m, 0, 1) * 255).astype(np.uint8), "L")
    bl1 = np.asarray(mimg.filter(ImageFilter.GaussianBlur(radius=max(2, int(round(0.03 * px_mm))))), np.float32) / 255.0
    bl2 = np.asarray(mimg.filter(ImageFilter.GaussianBlur(radius=max(4, int(round(0.10 * px_mm))))), np.float32) / 255.0
    a += bl1[:, :, None] * np.array([255, 64, 155], np.float32) * 0.50
    a += bl2[:, :, None] * np.array([150, 40, 210], np.float32) * 0.32
    dx = (xx - cw / 2) / (cw / 2); dy = (yy - chp / 2) / (chp / 2)
    a *= np.clip(1 - 0.30 * (dx * dx + dy * dy), 0.45, 1)[:, :, None]
    return Image.fromarray(np.clip(a, 0, 255).astype(np.uint8), "RGB").resize((Wp, Hp), Image.Resampling.LANCZOS)


VARIANTS = {
    1: {1: 2, 2: 7, 11: 11},
    2: {5: 2, 4: 7, 3: 11, 10: 2},
    3: {2: 7, 9: 2, 10: 11},
    4: {1: 7, 4: 11, 8: 2, 6: 11},
    5: {2: 7, 5: 2, 8: 2, 11: 11},
    6: {4: 7, 1: 11, 9: 2, 10: 2},
    7: {2: 7, 3: 11, 7: 11, 10: 11},
    8: {2: 7, 1: 2, 5: 2, 8: 2, 9: 2, 10: 2},
    9: {4: 7, 6: 11, 7: 11, 1: 2, 11: 11},
    10: {2: 7, 4: 7, 1: 2, 5: 2, 9: 11, 10: 11},
    11: {5: 2, 8: 2, 9: 2, 10: 2, 11: 11, 3: 11},
    12: {2: 7, 6: 7, 9: 2, 4: 11},
}
NAMES = {1: "Гнездо в центре", 2: "Скоба слева + треугольники справа", 3: "Гнездо + нижняя пара",
         4: "Гнездо сверху + флажки", 5: "Гнездо + треугольное трио", 6: "Скоба внизу + флаг сверху",
         7: "Гнездо + флажки справа", 8: "Гнездо + все треугольники в рамках", 9: "Скоба внизу + колонка флажков",
         10: "Двойное гнездо + пара флажков", 11: "Треугольники в рамках + флажки слева", 12: "Двойное гнездо + акценты"}


def main():
    with open(os.path.join(MASK_DIR, "плоский_узор.json"), encoding="utf-8") as f:
        meta = json.load(f)
    polys = {int(k): Polygon(v) for k, v in meta["polygons_mm"].items()}
    tpls = form_templates()
    results = {}
    tile_imgs = {}
    for vi in range(1, 13):
        rec = VARIANTS[vi]
        final, factor, pair, edge, iterations = layout_polygons(rec, polys, tpls, GRID_ANGLE_DEG)
        pair, edge, valid, connected = polygon_metrics(final)
        sizes = size_metrics(final, GRID_ANGLE_DEG)
        if not valid or not connected or pair[0] < MIN_WALL_MM - 1e-6 or edge[0] < MIN_WALL_MM - 1e-6 or sizes["max_ratio"] > 1.3 + 1e-6:
            raise RuntimeError("Проверка геометрии варианта %d не пройдена" % vi)
        glow_rings = [(list(p.exterior.coords), [list(i.coords) for i in p.interiors]) for p in final.values()]
        img = draw_plate([], glow_rings, [], [])
        cap = img.copy(); d = ImageDraw.Draw(cap)
        repl = " · ".join(f"окно {k} → форма {v:02d}" for k, v in sorted(rec.items()))
        d.text((40, 40), f"Вариант {vi:02d} — {NAMES[vi]}", font=F(32, True), fill=(244, 230, 250))
        d.text((40, 84), f"Замены: {repl}", font=F(18), fill=(188, 160, 204))
        d.text((40, img.height - 74), "размеры окон выровнены ≤ 30% · зазор ≥ 3,2 мм · одна обводка",
               font=F(16), fill=(168, 142, 188))
        cap.save(os.path.join(VAR_DIR, f"вариант_{vi:02d}.png"))
        tile_imgs[vi] = img
        results[str(vi)] = dict(
            name=NAMES[vi],
            replacements={str(k): v for k, v in rec.items()},
            single_outline=True,
            grid_angle_deg=round(GRID_ANGLE_DEG, 4),
            min_wall_mm=MIN_WALL_MM,
            scale=round(factor, 4),
            min_pair_gap_mm=round(pair[0], 4),
            min_pair=[int(pair[1][0]), int(pair[1][1])],
            min_edge_gap_mm=round(edge[0], 4),
            min_edge_window=int(edge[1]),
            material_connected=connected,
            target_window_area_mm2=TARGET_WINDOW_AREA_MM2,
            normalization_aspect=NORMALIZE_ASPECT,
            size_metrics=sizes,
            polygons_mm={str(k): [[round(x, 4), round(y, 4)] for x, y in p.exterior.coords] for k, p in final.items()},
            interiors_mm={str(k): [[[round(x, 4), round(y, 4)] for x, y in ring.coords] for ring in p.interiors] for k, p in final.items() if p.interiors}
        )
        print("saved вариант", vi, "gap", round(pair[0], 4), "edge", round(edge[0], 4), "size_ratio", round(sizes["max_ratio"], 4))

    cols, rows = 4, 3
    tw, th = 330, 550
    cap_h = 86
    pad, header = 26, 120
    Wp = pad + cols * (tw + pad)
    Hp = header + rows * (th + cap_h + pad) + pad
    sheet = Image.new("RGB", (Wp, Hp), (11, 6, 16))
    d = ImageDraw.Draw(sheet)
    d.text((pad + 4, 22), "Варианты узора окон: печатабельная сетка + элементы 02 · 07 · 11",
           font=F(36, True), fill=(240, 228, 248))
    d.text((pad + 4, 70), "размеры окон ≤ 30% · зазор ≥ 3,2 мм · одна обводка · длинные грани параллельны",
           font=F(19), fill=(176, 150, 192))
    for vi in range(1, 13):
        c = (vi - 1) % cols; r = (vi - 1) // cols
        x0 = pad + c * (tw + pad); y0 = header + r * (th + cap_h + pad)
        tile = tile_imgs[vi].resize((tw, th), Image.Resampling.LANCZOS)
        sheet.paste(tile, (x0, y0))
        rec = VARIANTS[vi]
        repl = " · ".join(f"{k}→{v:02d}" for k, v in sorted(rec.items()))
        d.text((x0 + 6, y0 + th + 6), f"{vi:02d}. {NAMES[vi]}", font=F(17, True), fill=(234, 222, 242))
        d.text((x0 + 6, y0 + th + 32), f"замены: {repl}", font=F(13), fill=(165, 143, 184))
        d.text((x0 + 6, y0 + th + 52), "вторые обводки удалены · один сквозной контур", font=F(11), fill=(140, 122, 160))
    sheet.save(os.path.join(REN_DIR, "сводка_вариантов_окон.png"))
    with open(os.path.join(MASK_DIR, "варианты_окон.json"), "w", encoding="utf-8") as f:
        json.dump(results, f, ensure_ascii=False, indent=1)
    print("saved сводка")


if __name__ == "__main__":
    main()
