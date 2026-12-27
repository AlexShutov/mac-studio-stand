import os, math, json, numpy as np
from PIL import Image, ImageDraw, ImageFont, ImageFilter
from scipy import ndimage
from shapely.geometry import Polygon
from shapely import affinity
from shapely.ops import unary_union

BASE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
MASK_DIR = os.path.join(BASE, "маски")
REN_DIR = os.path.join(BASE, "рендеры")
UI = r"C:/Windows/Fonts/segoeui.ttf"; UIB = r"C:/Windows/Fonts/segoeuib.ttf"
SEED = 4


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
    # 2. Скошенный треугольник в широкой рамке
    s2 = chamfer([(-20, -24), (20, -24), (4, 30)], 6)
    t[2] = dict(glow=[s2], band=[s2.buffer(9, join_style=1).difference(s2)], light=[], groove=[s2.buffer(-4).exterior])
    # 7. Гнездо-скоба с V-вырезом и вложенной скобой
    base7 = chamfer([(-32, -12), (-20, -26), (24, -22), (36, 0), (18, 26), (-16, 24)], 4)
    vcut = Polygon([(-42, 10), (-12, 16), (-26, -6), (-42, 0)])
    socket = base7.difference(vcut)
    inner7 = base7.buffer(-6, join_style=1).difference(vcut)
    t[7] = dict(glow=[inner7], band=[socket.difference(inner7)], light=[], groove=[inner7.buffer(-3.5).exterior])
    # 11. Малый скошенный флажок
    s11 = chamfer([(-14, -10), (12, -10), (16, 8), (-4, 14)], 5)
    t[11] = dict(glow=[s11], band=[s11.buffer(6, join_style=1).difference(s11)], light=[], groove=[s11.buffer(-2.5).exterior])
    return t


def rings(g):
    out = []
    gs = list(g.geoms) if g.geom_type == "MultiPolygon" else [g]
    for p in gs:
        if p.geom_type == "Polygon":
            out.append((list(p.exterior.coords), [list(i.coords) for i in p.interiors]))
    return out


def orig_pts(g):
    if g.geom_type == "Polygon":
        return list(g.exterior.coords)
    return [c for p in g.geoms for c in p.exterior.coords]


def major_angle(pts):
    a = np.asarray(pts, float)
    c = a.mean(0)
    q = a - c
    cov = q.T @ q
    w, v = np.linalg.eigh(cov)
    d = v[:, np.argmax(w)]
    return math.degrees(math.atan2(d[1], d[0])), c


def place_form(tpl, slot_poly, margin=1.4):
    # общая геометрия шаблона (окно + рамка + канавки) для фита
    ext = unary_union(tpl["glow"] + tpl["band"])
    # центрируем шаблон по bbox
    x0, y0, x1, y1 = ext.bounds
    fx, fy = (x0 + x1) / 2, (y0 + y1) / 2
    def shift_geom(g):
        return affinity.translate(g, -fx, -fy)
    glow = [shift_geom(g) for g in tpl["glow"]]
    band = [shift_geom(g) for g in tpl["band"]]
    groove = [[(x - fx, y - fy) for x, y in (gl.coords if hasattr(gl, "coords") else gl)] for gl in tpl["groove"]]
    ext = shift_geom(ext)

    sp = orig_pts(slot_poly)
    ang_slot, cen = major_angle(sp)
    ang_form, _ = major_angle(orig_pts(ext))

    rect = slot_poly.minimum_rotated_rectangle
    rp = list(rect.exterior.coords)
    eLens = [math.dist(rp[i], rp[i + 1]) for i in range(4)]
    # выбираем поворот: длинная ось формы вдоль длинной оси слота, верх формы вверх
    best = None
    for cand in (ang_slot - ang_form, ang_slot - ang_form + 180):
        g1 = affinity.rotate(ext, cand, origin=(0, 0), use_radians=False)
        bb = g1.bounds
        w, h = bb[2] - bb[0], bb[3] - bb[1]
        up_ok = g1.centroid.y >= 0  # после центрирования: верхняя часть положительна
        # предпочтение: высота вдоль длинной оси слота
        score = h if h >= w else -w
        if up_ok:
            score += 0.01
        if best is None or score > best[0]:
            best = (score, cand)
    rot = best[1]
    ext_r = affinity.rotate(ext, rot, origin=(0, 0), use_radians=False)
    bb = ext_r.bounds
    w, h = bb[2] - bb[0], bb[3] - bb[1]
    # слот: ориентированный прямоугольник минимальной площади
    mrr_pts = np.array(rp[:4], float)
    cen_r = mrr_pts.mean(0)
    d1 = mrr_pts[1] - mrr_pts[0]; d2 = mrr_pts[2] - mrr_pts[1]
    L, Wd = (np.linalg.norm(d1), np.linalg.norm(d2))
    if Wd > L:
        L, Wd = Wd, L
    # вписываем по габаритам в ориентированный прямоугольник: оценим габариты формы в осях слота
    # повернём наклон слота к осям x/y
    slot_dir = d1 / np.linalg.norm(d1) if np.linalg.norm(d1) > np.linalg.norm(d2) else d2 / np.linalg.norm(d2)
    th = -math.degrees(math.atan2(slot_dir[1], slot_dir[0]))
    test = affinity.rotate(ext_r, th, origin=(0, 0))
    tb = test.bounds
    tw, thh = tb[2] - tb[0], tb[3] - tb[1]
    sc = min(L * 0.94 / max(tw, 1e-6), Wd * 0.94 / max(thh, 1e-6))
    tx, ty = cen_r
    sc_list = [sc, sc * 0.93, sc * 0.86, sc * 0.80, sc * 0.74]
    return dict(rot=rot, scales=sc_list, target=(float(tx), float(ty)), center_local=(fx, fy),
                glow=glow, band=band, groove=groove, ext=ext)


def transform_placed(p, sc):
    def tf(g):
        g = affinity.translate(g, -0, -0)
        g = affinity.rotate(g, p["rot"], origin=(0, 0))
        g = affinity.scale(g, sc, sc, origin=(0, 0))
        g = affinity.translate(g, p["target"][0], p["target"][1])
        return g
    glow = [tf(g) for g in p["glow"]]
    band = [tf(g) for g in p["band"]]
    groove = []
    for gl in p["groove"]:
        pts = []
        for x, y in gl:
            x1, y1 = affinity.rotate(Point_xy(x, y), p["rot"], origin=(0, 0)).coords[0]
            pts.append((x1 * sc + p["target"][0], y1 * sc + p["target"][1]))
        groove.append(pts)
    return glow, band, groove


def Point_xy(x, y):
    from shapely.geometry import Point
    return Point(x, y)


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
FILLET = 1.5


def render_plate(base_windows, glow_forms, bands, grooves, labels=None, callouts=False):
    Wp, Hp = 1400, 1800
    PPM = 12.0; SS = 2; px_mm = PPM * SS
    cw, chp = Wp * SS, Hp * SS
    plate_w_px = PLATE_W * px_mm; plate_h_px = PLATE_H * px_mm
    plate_cx, plate_cy = cw / 2, chp * 0.49
    x0 = plate_cx - plate_w_px / 2; y0 = plate_cy - plate_h_px / 2
    x1 = plate_cx + plate_w_px / 2; y1 = plate_cy + plate_h_px / 2

    def mm2px(xm, ym):
        return (plate_cx + xm * px_mm, plate_cy - ym * px_mm)

    # glow mask: базовые окна + светящиеся части форм
    mask_im = Image.new("L", (cw, chp), 0); dm = ImageDraw.Draw(mask_im)
    for pts in base_windows:
        dm.polygon([mm2px(x, y) for x, y in pts], fill=255)
    for g in glow_forms:
        for ext, ints in rings(g):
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
    inner_sh = np.clip(ndimage.binary_erosion(pl > 0.5, iterations=int(0.25 * px_mm)).astype(np.float32) - ndimage.binary_erosion(pl > 0.5, iterations=int(2.4 * px_mm)).astype(np.float32), 0, 1)
    plate_col *= (1 - 0.35 * inner_sh[:, :, None])
    a = a * (1 - plate[:, :, None]) + plate_col * plate[:, :, None]

    # рамки-окантовки добавленных форм
    for b in bands:
        bim = Image.new("L", (cw, chp), 0); db = ImageDraw.Draw(bim)
        for ext, ints in rings(b):
            db.polygon([mm2px(x, y) for x, y in ext], fill=255)
            for hole in ints:
                db.polygon([mm2px(x, y) for x, y in hole], fill=0)
        bm = np.asarray(bim, np.float32) / 255.0
        band_col = np.array([78, 60, 98], np.float32)
        shade = np.clip(0.85 + 0.30 * (1 - t), 0.6, 1.2)
        a = a * (1 - bm[:, :, None]) + band_col[None, None, :] * shade[:, :, None] * bm[:, :, None]
        # светлая и тёмная линии по границам полосы
        lim = Image.new("L", (cw, chp), 0); dl = ImageDraw.Draw(lim)
        dim = Image.new("L", (cw, chp), 0); dd = ImageDraw.Draw(dim)
        for ext, ints in rings(b):
            for ring in [ext] + ints:
                pp = [mm2px(x, y) for x, y in ring]
                dl.line(pp, fill=255, width=max(2, int(0.42 * px_mm)), joint="curve")
                dd.line(pp, fill=255, width=max(1, int(0.20 * px_mm)), joint="curve")
        el = np.asarray(lim, np.float32) / 255.0; ed = np.asarray(dim, np.float32) / 255.0
        a += el[:, :, None] * np.array([175, 140, 205], np.float32) * 0.50
        a *= (1 - 0.50 * ed[:, :, None])

    # канавки внутри добавленных форм
    for gl in grooves:
        pp = [mm2px(x, y) for x, y in gl]
        lim = Image.new("L", (cw, chp), 0); ImageDraw.Draw(lim).line(pp, fill=255, width=max(2, int(0.36 * px_mm)), joint="curve")
        e = np.asarray(lim, np.float32) / 255.0
        a *= (1 - 0.50 * e[:, :, None])
        lih = Image.new("L", (cw, chp), 0); ImageDraw.Draw(lih).line([(x + 2, y + 2) for x, y in pp], fill=255, width=max(1, int(0.12 * px_mm)), joint="curve")
        eh = np.asarray(lih, np.float32) / 255.0
        a += eh[:, :, None] * np.array([255, 215, 235], np.float32) * 0.30

    # окна: заливка градиентом малина->коралл, фаски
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
    bl1 = np.asarray(mimg.filter(ImageFilter.GaussianBlur(radius=11)), np.float32) / 255.0
    bl2 = np.asarray(mimg.filter(ImageFilter.GaussianBlur(radius=34)), np.float32) / 255.0
    a += bl1[:, :, None] * np.array([255, 64, 155], np.float32) * 0.50
    a += bl2[:, :, None] * np.array([150, 40, 210], np.float32) * 0.32
    dx = (xx - cw / 2) / (cw / 2); dy = (yy - chp / 2) / (chp / 2)
    a *= np.clip(1 - 0.30 * (dx * dx + dy * dy), 0.45, 1)[:, :, None]

    img = Image.fromarray(np.clip(a, 0, 255).astype(np.uint8), "RGB").resize((Wp, Hp), Image.Resampling.LANCZOS)
    if callouts and labels:
        d = ImageDraw.Draw(img)
        for k, (xm, ym) in labels.items():
            px, py = mm2px(xm / SS * (Wp / (cw / SS)), ym / SS * (Hp / (chp / SS)))
            # координаты в пикселях итогового изображения
            fx = Wp / 2 + xm * PPM
            fy = Hp * 0.49 - ym * PPM
            r0 = 26
            d.ellipse((fx - r0, fy - r0, fx + r0, fy + r0), fill=(16, 8, 26), outline=(255, 230, 80), width=4)
            txt = str(k)
            bb = d.textbbox((0, 0), txt, font=F(24, True))
            d.text((fx - (bb[2] - bb[0]) / 2, fy - (bb[3] - bb[1]) / 2 - 2), txt, font=F(24, True), fill=(255, 235, 120))
    return img


def main():
    meta = json.load(open(os.path.join(MASK_DIR, "плоский_узор.json"), encoding="utf-8"))
    polygons = {int(k): Polygon(v) for k, v in meta["polygons_mm"].items()}
    tpls = form_templates()
    rng = np.random.default_rng(SEED)

    # случайный выбор слотов под замену (с ограничениями по размеру/форме слота)
    big_slots = [2, 4]
    tri_slots = [1, 5, 8, 9, 10]
    small_slots = [3, 6, 7, 11]
    slot7 = int(rng.choice(big_slots))
    choices2 = list(rng.choice(tri_slots, size=2, replace=False))
    small_candidates = [s for s in small_slots if s != slot7]
    slot11 = int(rng.choice(small_candidates))
    replaced = {slot7: 7, int(choices2[0]): 2, int(choices2[1]): 2, slot11: 11}
    print("seed", SEED, "замены (окно -> форма):", replaced)

    placed_glow, placed_band, placed_groove = [], [], []
    remaining_windows = [v for k, v in polygons.items() if k not in replaced]
    labels = {}
    for slot_k, fk in replaced.items():
        slot = polygons[slot_k]
        p = place_form(tpls[fk], slot)
        # подбираем масштаб, чтобы рамка не наезжала на соседние окна/формы (зазор >= 1.5 мм)
        chosen = None
        for sc in p["scales"]:
            glow, band, groove = transform_placed(p, sc)
            ext = unary_union(band) if band else unary_union(glow)
            ok = True
            for other in remaining_windows:
                if ext.distance(other) < 1.5:
                    ok = False; break
            if ok:
                for og in placed_glow:
                    if ext.distance(og) < 1.5:
                        ok = False; break
            if ok:
                chosen = (sc, glow, band, groove)
                break
        if chosen is None:
            sc = p["scales"][-1]
            glow, band, groove = transform_placed(p, sc)
            chosen = (sc, glow, band, groove)
        sc, glow, band, groove = chosen
        placed_glow += glow; placed_band += band; placed_groove += groove
        exts = unary_union(glow).centroid
        labels[slot_k] = (exts.x, exts.y)
        print(f"окно {slot_k} -> форма {fk}: масштаб {sc:.3f}")

    glow_polys_orig = [Polygon(v) for v in polygons.values()]
    img = render_plate([list(p.exterior.coords) for p in remaining_windows], placed_glow, placed_band, placed_groove)
    cap = img.copy(); d = ImageDraw.Draw(cap)
    d.text((60, 60), "Плоский рендер — вариант 2: случайные замены на элементы 02 · 07 · 11", font=F(42, True), fill=(244, 230, 250))
    d.text((60, 110), "тот же эскиз «ферма», но часть окон заменена формами из каталога 213644: скошенный треугольник в рамке (02), гнездо-скоба с V-вырезом (07), малый скошенный флажок (11)",
           font=F(19), fill=(188, 160, 204))
    mapping = " · ".join(f"окно {k} → форма {v:02d}" for k, v in sorted(replaced.items()))
    d.text((60, img.height - 92), f"Случайная замена (seed {SEED}): {mapping}", font=F(21, True), fill=(230, 216, 240))
    d.text((60, img.height - 54), "Плата 60 × 114 мм; скругления 1,5 мм; тонкие стенки; окантовки и канавки у вставленных форм сохранены",
           font=F(19), fill=(168, 142, 188))
    cap.save(os.path.join(REN_DIR, "плоский_рендер_вариант2.png"))
    print("saved плоский_рендер_вариант2.png")

    # версия с подписями номеров форм на местах замены
    img_marks = render_plate([list(p.exterior.coords) for p in remaining_windows], placed_glow, placed_band, placed_groove,
                             labels=labels, callouts=True)
    dmk = ImageDraw.Draw(img_marks)
    dmk.text((60, 60), "Вариант 2 — подписи добавленных элементов (02, 07, 11)", font=F(40, True), fill=(244, 230, 250))
    img_marks.save(os.path.join(REN_DIR, "плоский_рендер_вариант2_подписи.png"))
    print("saved подписи")

    # сравнение: эскиз | вариант 1 | вариант 2
    v1 = Image.open(os.path.join(REN_DIR, "плоский_рендер_окна.png")).convert("RGB")
    sk = Image.open(r"C:\Users\HOME_PC\Documents\мои чертежи\мак студио подставка-фильтр\вырезы на боковой поверхности\ультраархив\как хочется сделать.jpg").convert("RGB")
    hh = 1300
    parts = [sk, v1, img]
    rs = [p.resize((int(p.width * hh / p.height), hh), Image.Resampling.LANCZOS) for p in parts]
    gap = 24
    comp = Image.new("RGB", (sum(r.width for r in rs) + gap * 2, hh), (9, 6, 14))
    x = 0
    for r in rs:
        comp.paste(r, (x, 0)); x += r.width + gap
    comp.save(os.path.join(REN_DIR, "плоский_рендер_вариант2_и_эскиз.png"))
    print("saved сравнение")

    out = dict(seed=SEED, replaced={str(k): v for k, v in replaced.items()},
               note="окна эскиза заменены формами 2/7/11 из каталога 213644 с их окантовками; остальные окна — исходные",
               glow_forms=[[list(g.exterior.coords)] for g in placed_glow],
               bands=[[list(b.exterior.coords)] for b in placed_band])
    json.dump(out, open(os.path.join(MASK_DIR, "плоский_узор_вариант2.json"), "w", encoding="utf-8"), ensure_ascii=False, indent=1)


if __name__ == "__main__":
    main()
