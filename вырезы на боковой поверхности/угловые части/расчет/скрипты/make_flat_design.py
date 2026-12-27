import os, math, json, numpy as np
from PIL import Image, ImageDraw, ImageFont, ImageFilter
from scipy import ndimage
from shapely.geometry import Polygon
from shapely.ops import unary_union

BASE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
MASK_DIR = os.path.join(BASE, "маски")
REN_DIR = os.path.join(BASE, "рендеры")
os.makedirs(MASK_DIR, exist_ok=True)
os.makedirs(REN_DIR, exist_ok=True)

# окна по эскизу «как хочется сделать.jpg» (координаты эскиза 960x1280, y вниз)
SKETCH = {
    1: [(298, 156), (502, 164), (300, 394)],
    2: [(504, 228), (298, 456), (470, 800), (500, 790)],
    3: [(262, 512), (292, 525), (335, 655), (272, 700)],
    4: [(282, 758), (360, 775), (405, 812), (298, 935)],
    5: [(540, 177), (627, 272), (547, 380)],
    6: [(572, 385), (648, 305), (650, 600)],
    7: [(556, 405), (684, 757), (566, 600)],
    8: [(540, 630), (547, 795), (632, 775)],
    9: [(550, 852), (667, 913), (560, 1008)],
    10: [(580, 1040), (673, 932), (675, 1093)],
    11: [(498, 884), (486, 1062), (386, 968)],
}

PLATE_W, PLATE_H = 60.0, 114.0
PATTERN_H = 100.0
FILLET = 1.5

UI = r"C:/Windows/Fonts/segoeui.ttf"
UIB = r"C:/Windows/Fonts/segoeuib.ttf"
RUNIC = r"C:/Windows/Fonts/seguihis.ttf"


def F(size, bold=False):
    return ImageFont.truetype(UIB if bold else UI, size)


def to_mm():
    allp = np.array([p for pts in SKETCH.values() for p in pts], float)
    cx = (allp[:, 0].min() + allp[:, 0].max()) / 2
    cy = (allp[:, 1].min() + allp[:, 1].max()) / 2
    bh = allp[:, 1].max() - allp[:, 1].min()
    sc = PATTERN_H / bh
    wins = {}
    for k, pts in SKETCH.items():
        pm = [((x - cx) * sc, (cy - y) * sc) for x, y in pts]
        p = Polygon(pm)
        if not p.is_valid:
            p = p.buffer(0)
        q = p.buffer(-FILLET, join_style=1).buffer(FILLET, join_style=1)
        wins[k] = list(q.exterior.coords)
    return wins, sc


def bg_gradient(Wp, Hp):
    y = np.linspace(0, 1, Hp, dtype=np.float32)[:, None]
    x = np.linspace(-1, 1, Wp, dtype=np.float32)[None, :]
    top = np.array([26, 9, 36], np.float32)
    bot = np.array([7, 4, 13], np.float32)
    bg = top[None, None, :] * (1 - y[:, :, None]) + bot[None, None, :] * y[:, :, None]
    bg = np.repeat(bg, Wp, axis=1)
    yy = np.linspace(-1, 1, Hp, dtype=np.float32)[:, None] * (Hp / Wp)
    rr = np.sqrt((x * 2.0) ** 2 + (yy * 2.0) ** 2)
    glow = np.clip(1 - rr, 0, 1) ** 2.0
    bg += glow[:, :, None] * np.array([60, 16, 62], np.float32)[None, None, :]
    return np.clip(bg, 0, 255).astype(np.float32)


def render(wins, scale_mm_per_sketch):
    Wp, Hp = 1400, 1800
    PPM = 12.0            # px на мм платы
    SS = 2
    px_mm = PPM * SS
    canvas_w, canvas_h = Wp * SS, Hp * SS
    # плата (мм -> px SS): центр изображения
    plate_w_px = PLATE_W * px_mm
    plate_h_px = PLATE_H * px_mm
    plate_cx, plate_cy = canvas_w / 2, canvas_h * 0.49
    x0 = plate_cx - plate_w_px / 2; y0 = plate_cy - plate_h_px / 2
    x1 = plate_cx + plate_w_px / 2; y1 = plate_cy + plate_h_px / 2

    def mm2px(xm, ym):
        return (plate_cx + xm * px_mm, plate_cy - ym * px_mm)

    # маска окон (белое = сквозное окно), рисуем на SS-холсте
    mask_im = Image.new("L", (canvas_w, canvas_h), 0)
    dm = ImageDraw.Draw(mask_im)
    for pts in wins.values():
        dm.polygon([mm2px(x, y) for x, y in pts], fill=255)
    mask = np.asarray(mask_im, dtype=np.float32) / 255.0
    # маска платы
    plate_im = Image.new("L", (canvas_w, canvas_h), 0)
    dp = ImageDraw.Draw(plate_im)
    rad = 6.5 * px_mm
    dp.rounded_rectangle((x0, y0, x1, y1), radius=rad, fill=255)
    plate = np.asarray(plate_im, dtype=np.float32) / 255.0

    # фон
    bg = bg_gradient(Wp, Hp)
    bg_ss = np.asarray(Image.fromarray(bg.astype(np.uint8), "RGB").resize((canvas_w, canvas_h), Image.Resampling.BICUBIC), dtype=np.float32)
    a = bg_ss.copy()

    # текстура платы: тёмный сливово-графитовый металл с диагональной шлифовкой и лёгким шумом
    yy, xx = np.mgrid[0:canvas_h, 0:canvas_w].astype(np.float32)
    u = (xx - plate_cx) / plate_w_px
    v = (yy - plate_cy) / plate_h_px
    base_top = np.array([62, 46, 78], np.float32)
    base_bot = np.array([30, 22, 42], np.float32)
    t = (v + 0.5)
    plate_col = base_top[None, None, :] * (1 - t[:, :, None]) + base_bot[None, None, :] * t[:, :, None]
    # диагональные штрихи шлифовки
    rng = np.random.default_rng(7)
    br = rng.normal(0, 1, (canvas_h, canvas_w)).astype(np.float32)
    br = np.asarray(Image.fromarray(np.clip(br * 28 + 128, 0, 255).astype(np.uint8), "L").filter(ImageFilter.GaussianBlur(radius=0.6)), np.float32) / 255.0
    streak = np.sin((xx * 0.9 + yy * 0.5) * 0.35) * 0.5 + 0.5
    plate_col *= (0.86 + 0.22 * br[:, :, None]) * (0.92 + 0.10 * streak[:, :, None])
    # лёгкая выработка/пятна
    blot = rng.normal(0, 1, (canvas_h // 8, canvas_w // 8)).astype(np.float32)
    blot = np.asarray(Image.fromarray(np.clip(blot * 40 + 128, 0, 255).astype(np.uint8), "L").resize((canvas_w, canvas_h), Image.Resampling.BICUBIC).filter(ImageFilter.GaussianBlur(radius=18)), np.float32) / 255.0
    plate_col *= (0.90 + 0.18 * blot[:, :, None])

    # освещение платы: верхний-левый холодный свет + малиновая подсветка снизу-справа
    grad = np.clip(1.0 - 0.35 * ((u + 0.5) * 0.6 + (v + 0.5) * 0.8), 0.55, 1.15)
    plate_col *= grad[:, :, None]
    rim_plate = np.clip(np.maximum.reduce([np.abs(u) * 1.05, np.abs(v) * 0.95]) - 0.86, 0, 0.14) / 0.14
    plate_col += rim_plate[:, :, None] * np.array([120, 40, 120], np.float32)[None, None, :] * 0.55

    # фаска по краю платы (светлая линия и тёмная внутренняя тень)
    pl = plate.copy()
    edge_outer = np.clip(pl - ndimage.binary_erosion(pl > 0.5, iterations=max(1, int(0.55 * px_mm))).astype(np.float32), 0, 1)
    plate_col += edge_outer[:, :, None] * np.array([150, 120, 190], np.float32) * 0.55
    inner_sh = np.clip(ndimage.binary_erosion(pl > 0.5, iterations=int(0.25 * px_mm)).astype(np.float32) - ndimage.binary_erosion(pl > 0.5, iterations=int(2.4 * px_mm)).astype(np.float32), 0, 1)
    plate_col *= (1 - 0.35 * inner_sh[:, :, None])

    # композиция платы на фон
    a = a * (1 - plate[:, :, None]) + plate_col * plate[:, :, None]

    # окна: светящаяся заливка с градиентом (малина -> коралл), внутренняя фаска и тень
    cut = (mask > 0.5) & (plate > 0.5)
    gy = np.clip((yy - y0) / plate_h_px, 0, 1)   # 0 верх .. 1 низ
    hot_top = np.array([248, 38, 142], np.float32)
    hot_bot = np.array([255, 126, 74], np.float32)
    hotcol = hot_top[None, None, :] * (1 - gy[:, :, None]) + hot_bot[None, None, :] * gy[:, :, None]
    # лёгкий сдвиг градиента по горизонтали (слева холоднее, справа теплее)
    gx = np.clip((xx - x0) / plate_w_px, 0, 1)
    hotcol = hotcol * (1 - 0.12 * gx[:, :, None]) + np.array([255, 80, 140], np.float32)[None, None, :] * 0.12 * gx[:, :, None]
    m = cut.astype(np.float32)
    # тёмная кромка снаружи окна (утопленная фаска)
    dil = ndimage.binary_dilation(cut, iterations=max(1, int(0.55 * px_mm))).astype(np.float32)
    outer_rim = np.clip(dil - m, 0, 1) * plate
    a *= (1 - 0.42 * outer_rim[:, :, None])
    # светлая внутренняя фаска окна (блик по кромке)
    er = ndimage.binary_erosion(cut, iterations=max(1, int(0.30 * px_mm))).astype(np.float32)
    edge_in = np.clip(m - er, 0, 1)
    # затемнение внутри окна у кромки (глубина)
    sh_in = np.clip(ndimage.binary_erosion(cut, iterations=int(1.6 * px_mm)).astype(np.float32) - er, 0, 1)
    # заливка окна
    fill = hotcol * 0.98 + 18.0
    fill = fill * (1 - 0.22 * (1 - edge_in[:, :, None]))  # лёгкое затемнение к кромке
    a = a * (1 - m[:, :, None]) + fill * m[:, :, None]
    a += edge_in[:, :, None] * np.array([255, 210, 225], np.float32) * 0.42 * m[:, :, None]

    # bloom от окон
    mimg = Image.fromarray((np.clip(m, 0, 1) * 255).astype(np.uint8), "L")
    bl1 = np.asarray(mimg.filter(ImageFilter.GaussianBlur(radius=11)), np.float32) / 255.0
    bl2 = np.asarray(mimg.filter(ImageFilter.GaussianBlur(radius=34)), np.float32) / 255.0
    a += bl1[:, :, None] * np.array([255, 64, 155], np.float32)[None, None, :] * 0.50
    a += bl2[:, :, None] * np.array([150, 40, 210], np.float32)[None, None, :] * 0.32

    # виньетка
    dx = (xx - canvas_w / 2) / (canvas_w / 2); dy = (yy - canvas_h / 2) / (canvas_h / 2)
    vig = np.clip(1 - 0.30 * (dx * dx + dy * dy), 0.45, 1)
    a *= vig[:, :, None]

    img = Image.fromarray(np.clip(a, 0, 255).astype(np.uint8), "RGB").resize((Wp, Hp), Image.Resampling.LANCZOS)
    return img


def make_mask_file(wins):
    DS = 12
    mw, mh = int(PLATE_W * DS), int(PLATE_H * DS)
    im = Image.new("L", (mw, mh), 0)
    d = ImageDraw.Draw(im)
    for pts in wins.values():
        d.polygon([((x + PLATE_W / 2) * DS, (PLATE_H / 2 - y) * DS) for x, y in pts], fill=255)
    arr = np.asarray(im, dtype=np.uint8)
    Image.fromarray(arr, "L").save(os.path.join(MASK_DIR, "плоский_узор_окна.png"))
    Image.fromarray(np.where(arr > 127, 255, 0).astype(np.uint8), "L").save(os.path.join(MASK_DIR, "плоский_узор_окна_bw.png"))
    return arr


if __name__ == "__main__":
    wins, sc = to_mm()
    # минимальная толщина стенок между окнами
    polys = {k: Polygon(v) for k, v in wins.items()}
    min_wall = 1e9; pair = None
    ks = list(polys)
    for i in range(len(ks)):
        for j in range(i + 1, len(ks)):
            dist = polys[ks[i]].distance(polys[ks[j]])
            if dist < min_wall:
                min_wall = dist; pair = (ks[i], ks[j])
    meta = dict(plate_mm=[PLATE_W, PLATE_H], pattern_height_mm=PATTERN_H, fillet_mm=FILLET,
                sketch_scale_mm_per_px=round(sc, 5), windows=len(wins),
                min_wall_mm=round(float(min_wall), 2), min_wall_pair=pair,
                polygons_mm={str(k): [[round(x, 2), round(y, 2)] for x, y in v] for k, v in wins.items()})
    arr = make_mask_file(wins)
    meta["cut_frac"] = round(float((arr > 127).mean()), 4)
    with open(os.path.join(MASK_DIR, "плоский_узор.json"), "w", encoding="utf-8") as f:
        json.dump(meta, f, ensure_ascii=False, indent=1)
    print("окон:", len(wins), "мин. стенка:", meta["min_wall_mm"], "мм", pair, "вырез:", round(meta["cut_frac"] * 100, 1), "%")

    img = render(wins, sc)
    cap = img.copy(); d = ImageDraw.Draw(cap)
    d.text((60, 60), "Плоский рендер узора по эскизу «как хочется сделать»", font=F(44, True), fill=(244, 230, 250))
    d.text((60, 112), "11 сквозных окон: вытянутые трапеции и треугольники со скруглениями 1,5 мм", font=F(22), fill=(188, 160, 204))
    d.text((60, 146), "тонкие стенки ≈2–5 мм · наклонные параллельные рёбра фермы · окна насквозь", font=F(20), fill=(168, 144, 186))
    d.text((60, img.height - 92), "Плата 60 × 114 мм, узор 44,6 × 100 мм, 11 окон; авторский эскиз, переведён в геометрию и отрендерен",
           font=F(22, True), fill=(230, 216, 240))
    d.text((60, img.height - 54), "authoritarian sci-fi · geometric brutalism · ultra futuristic — вариант для переноса на угловые детали",
           font=F(20), fill=(168, 142, 188))
    out = os.path.join(REN_DIR, "плоский_рендер_окна.png")
    cap.save(out)
    print("saved", out)

    # сравнение с эскизом рядом
    sk = Image.open(r"C:\Users\HOME_PC\Documents\мои чертежи\мак студио подставка-фильтр\вырезы на боковой поверхности\ультраархив\как хочется сделать.jpg").convert("RGB")
    hh = 1500
    sk_r = sk.resize((int(sk.width * hh / sk.height), hh), Image.Resampling.LANCZOS)
    img_r = img.resize((int(img.width * hh / img.height), hh), Image.Resampling.LANCZOS)
    comp = Image.new("RGB", (sk_r.width + img_r.width + 30, hh), (9, 6, 14))
    comp.paste(sk_r, (0, 0)); comp.paste(img_r, (sk_r.width + 30, 0))
    comp.save(os.path.join(REN_DIR, "плоский_рендер_и_эскиз.png"))
    print("saved сравнение")
