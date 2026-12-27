import os, math, json, numpy as np
from PIL import Image, ImageDraw, ImageFont, ImageFilter
from scipy import ndimage
from shapely.geometry import Polygon, Point
from shapely.ops import unary_union

BASE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
MASK_DIR = os.path.join(BASE, "маски")
REN_DIR = os.path.join(BASE, "рендеры")
os.makedirs(MASK_DIR, exist_ok=True); os.makedirs(REN_DIR, exist_ok=True)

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


def rot(pts, deg):
    th = math.radians(deg); c, s = math.cos(th), math.sin(th)
    return Polygon([(x * c - y * s, x * s + y * c) for x, y in pts])


def strip_between(p1, p2, off, width, ch=2.0):
    """вытянутая скошенная полоса вдоль отрезка p1-p2, смещённая на off по нормали"""
    p1 = np.array(p1, float); p2 = np.array(p2, float)
    d = (p2 - p1) / np.linalg.norm(p2 - p1); n = np.array([-d[1], d[0]])
    a = p1 + n * off + d * 0; b = p2 + n * off
    w = n * width / 2
    poly = [tuple(a + w), tuple(b + w), tuple(b - w), tuple(a - w)]
    # скошенные концы вдоль направления
    e = d * ch
    q = [tuple(a + w - e + n * ch), tuple(a + w + d * 0.0), tuple(a - w), ]
    pts = [tuple(a + w - e), tuple(a + w + e * 0.0), tuple(b + w - e * 0), tuple(b + w * 1.0),
           tuple(b - w + e), tuple(a - w + e)]
    # проще: прямоугольник со скошенными углами
    return chamfer([tuple(a + w), tuple(b + w), tuple(b - w), tuple(a - w)], ch)


def make_forms():
    forms = {}

    # 1. Большая скошенная трапеция (двойной контур, ступенчатый срез сбоку)
    s1 = chamfer([(-22, -32), (16, -32), (30, 30), (-10, 30)], 7)
    notch = chamfer([(22, 2), (36, 2), (36, -10), (22, -10)], 2)
    s1 = s1.difference(notch)
    b1 = s1.buffer(7, join_style=1).difference(s1)
    forms[1] = dict(name="Скошенная трапеция (двойной контур)",
                    desc=["большая вытянутая трапеция со скошенными углами;", "ступенчатый срез на правой стороне;",
                          "окантовка: тёмная рамка + параллельная канавка внутри"],
                    glow=[s1], light=[], bands=[b1], grooves=[s1.buffer(-4).exterior])

    # 2. Скошенный треугольник в широкой рамке
    s2 = chamfer([(-20, -24), (20, -24), (4, 30)], 6)
    b2 = s2.buffer(9, join_style=1).difference(s2)
    forms[2] = dict(name="Треугольник в широкой рамке",
                    desc=["вытянутый треугольник со скошенными углами;", "широкая наружная рамка-фаска;",
                          "внутренняя параллельная канавка по контуру"],
                    glow=[s2], light=[], bands=[b2], grooves=[s2.buffer(-4).exterior])

    # 3. Малый треугольный вентиляционный вырез (перевёрнутый)
    s3 = chamfer([(-14, 12), (14, 12), (0, -18)], 4)
    b3 = s3.buffer(6, join_style=1).difference(s3)
    forms[3] = dict(name="Малый перевёрнутый треугольный вент",
                    desc=["перевёрнутый скошенный треугольник;", "утолщённая рамка относительно окна;",
                          "вложенный треугольный проём с канавкой"],
                    glow=[s3], light=[], bands=[b3], grooves=[s3.buffer(-2.6).exterior])

    # 4. Вытянутый клин + параллельная световая канавка (диагональная полоса)
    blade = chamfer([(-28, 10), (22, 10), (28, -12), (-22, -12)], 5)
    blade = rot(blade.exterior.coords[:-1], -28)
    strip = chamfer([(-16, 3.4), (16, 3.4), (16, 7.6), (-16, 7.6)], 1.8)
    strip = rot(strip.exterior.coords[:-1], -28)
    b4 = blade.buffer(6, join_style=1).difference(blade)
    b4s = strip.buffer(4.5, join_style=1).difference(strip)
    forms[4] = dict(name="Клин + параллельная световая канавка",
                    desc=["вытянутый клин со скошенными углами (наклон ~28°);", "рядом параллельная узкая полоса-канавка",
                          "под светящуюся вставку (как синяя полоса на боковине)"],
                    glow=[blade], light=[strip], bands=[b4, b4s], grooves=[blade.buffer(-4).exterior])

    # 5. Вытянутая скошенная плашка (октагон-шамфер) с вложенным окном
    outer5 = chamfer([(-28, -12), (28, -12), (28, 12), (-28, 12)], 7)
    inner5 = chamfer([(-18, -6.5), (18, -6.5), (18, 6.5), (-18, 6.5)], 4)
    b5 = outer5.difference(inner5)
    b5o = outer5.buffer(5, join_style=1).difference(outer5)
    forms[5] = dict(name="Вытянутая скошенная плашка (шамфер)",
                    desc=["вытянутый «октагон» с большими фасками по углам;", "вложенное узкое окно-слот;",
                          "толстая рамка + внешний контур-канавка"],
                    glow=[inner5], light=[], bands=[b5o, b5], grooves=[outer5.buffer(-3).exterior])

    # 6. Трапеция со ступенькой-нишей
    s6 = chamfer([(-26, -22), (26, -22), (18, 24), (-18, 24)], 5)
    step = chamfer([(-30, -24), (2, -24), (2, -10), (-14, -10), (-14, -16), (-26, -16)], 2)
    s6 = s6.difference(step)
    b6 = s6.buffer(7, join_style=1).difference(s6)
    forms[6] = dict(name="Трапеция со ступенькой-нишей",
                    desc=["скошенная трапеция с вырезом-ступенькой внизу слева;", "рамка-фаска по контуру;",
                          "ступень образует «полку» внутри окна"],
                    glow=[s6], light=[], bands=[b6], grooves=[s6.buffer(-3.5).exterior])

    # 7. Гнездо-скоба с V-вырезом и вложенной скобой
    base7 = chamfer([(-32, -12), (-20, -26), (24, -22), (36, 0), (18, 26), (-16, 24)], 4)
    vcut = Polygon([(-42, 10), (-12, 16), (-26, -6), (-42, 0)])
    socket = base7.difference(vcut)
    inner7 = base7.buffer(-6, join_style=1).difference(vcut)
    b7 = socket.difference(inner7)
    forms[7] = dict(name="Гнездо-скоба с V-вырезом",
                    desc=["неправильный скошенный шестиугольник с V-вырезом сбоку;", "вложенная скоба-пластина внутри;",
                          "широкая рамка, внутренняя канавка по скобе"],
                    glow=[inner7], light=[], bands=[b7], grooves=[inner7.buffer(-3.5).exterior])

    # 8. Угловая скоба-шеврон с параллельной канавкой
    s8 = chamfer([(-30, 16), (-8, 30), (30, 6), (22, -6), (-4, 14), (-18, 4)], 4)
    b8 = s8.buffer(6, join_style=1).difference(s8)
    forms[8] = dict(name="Угловая скоба-шеврон",
                    desc=["изогнутая угловая пластина-скоба (шеврон) со скошенными концами;", "вложенная параллельная канавка",
                          "повторяет излом рамки внутри гнезда"],
                    glow=[s8], light=[], bands=[b8], grooves=[s8.buffer(-3.5).exterior])

    # 9. Световая полоса-шестигранник (вытянутая, фаски на концах)
    s9 = Polygon([(-34, 0), (-27, 5.2), (27, 5.2), (34, 0), (27, -5.2), (-27, -5.2)])
    s9 = chamfer(s9.exterior.coords[:-1], 1.4)
    b9 = s9.buffer(4.5, join_style=1).difference(s9)
    forms[9] = dict(name="Световая полоса с фасками на концах",
                    desc=["очень вытянутый шестигранник (длинная световая полоса);", "фаски на концах, узкая канавка-обрамление;",
                          "встречается на крыше, козырьке и вдоль рёбер"],
                    glow=[], light=[s9], bands=[b9], grooves=[])

    # 10. Открытая рамка-кайма со ступенчатым скосом (окантовка)
    outer10 = chamfer([(-34, -26), (18, -26), (34, -12), (34, 26), (-2, 26), (-2, 16), (22, 16), (22, -10),
                       (10, -18), (-34, -18)], 4)
    inner10 = outer10.buffer(-5.5, join_style=2)
    gap = Polygon([(20, -30), (40, -30), (40, 12), (20, 12)])
    band10 = outer10.difference(inner10).difference(gap)
    forms[10] = dict(name="Открытая рамка-кайма со ступенчатым скосом",
                     desc=["открытая (с разрывом) рамка-кайма со ступенькой;", "толщина 5,5 мм, скошенные углы;",
                           "служит окантовкой плит и рёбер"],
                     glow=[], light=[], bands=[band10], grooves=[])

    # 11. Малый скошенный «флажок» (трапеция-нотч)
    s11 = chamfer([(-14, -10), (12, -10), (16, 8), (-4, 14)], 5)
    b11 = s11.buffer(6, join_style=1).difference(s11)
    forms[11] = dict(name="Малый скошенный флажок",
                     desc=["небольшая трапеция с косым срезом и скошенными углами;", "толстая рамка относительно окна;",
                           "встречается у козырька и на передней части"],
                     glow=[s11], light=[], bands=[b11], grooves=[s11.buffer(-2.5).exterior])

    # 12. Нижний трапецевидный брусок-порог
    s12 = Polygon([(-34, 0), (-26, 6.5), (26, 6.5), (36, 2), (30, -6.5), (-30, -6.5)])
    s12 = chamfer(s12.exterior.coords[:-1], 1.6)
    b12 = s12.buffer(5, join_style=1).difference(s12)
    forms[12] = dict(name="Трапецевидный брусок-порог",
                     desc=["длинный низкий брусок-порог с скошенными концами;", "вложенная канавка вдоль кромки;",
                           "обрамляет низ корпуса и колёсные ниши"],
                     glow=[s12], light=[], bands=[b12], grooves=[s12.buffer(-2.4).exterior])
    return forms


def geom_rings(g):
    """возвращает список (exterior, [interiors]) для Polygon/MultiPolygon"""
    if g.is_empty:
        return []
    out = []
    gs = list(g.geoms) if g.geom_type == "MultiPolygon" else [g]
    for p in gs:
        if p.geom_type == "Polygon":
            out.append((list(p.exterior.coords), [list(i.coords) for i in p.interiors]))
    return out


def tile_bg(Wt, Ht):
    y = np.linspace(0, 1, Ht, dtype=np.float32)[:, None]
    xx = np.linspace(-1, 1, Wt, dtype=np.float32)[None, :]
    top = np.array([46, 34, 60], np.float32); bot = np.array([26, 19, 36], np.float32)
    bg = top[None, None, :] * (1 - y[:, :, None]) + bot[None, None, :] * y[:, :, None]
    bg = np.repeat(bg, Wt, axis=1)
    yy = np.linspace(-1, 1, Ht, dtype=np.float32)[:, None] * (Ht / Wt)
    rr = np.sqrt((xx * 1.8) ** 2 + (yy * 1.8) ** 2)
    bg += (np.clip(1 - rr, 0, 1) ** 2)[:, :, None] * np.array([40, 12, 42], np.float32)[None, None, :]
    return bg.astype(np.float32)


def render_tile(f, Wt=330, Ht=360, SS=2):
    Ws, Hs = Wt * SS, Ht * SS
    # рамка плитки (скруглённая тёмная пластина)
    bg = tile_bg(Wt, Ht)
    bg_ss = np.asarray(Image.fromarray(bg.astype(np.uint8), "RGB").resize((Ws, Hs), Image.Resampling.BICUBIC), np.float32)

    # все геометрии для фита
    allg = []
    for k in ("glow", "light"):
        for g in f[k]:
            allg.append(g)
    for b in f["bands"]:
        allg.append(b)
    pts = []
    for g in allg:
        pts += list(g.exterior.coords) if g.geom_type == "Polygon" else [pp for p in g.geoms for pp in p.exterior.coords]
    arr = np.array(pts, float)
    xmin, xmax = arr[:, 0].min(), arr[:, 0].max(); ymin, ymax = arr[:, 1].min(), arr[:, 1].max()
    cx, cy = (xmin + xmax) / 2, (ymin + ymax) / 2
    content_w, content_h = Ws * 0.72, Hs * 0.70
    sc = min(content_w / (xmax - xmin), content_h / (ymax - ymin))
    ox, oy = Ws / 2, Hs * 0.47

    def T(x, y):
        return (ox + (x - cx) * sc, oy - (y - cy) * sc)

    a = bg_ss.copy()
    # светящиеся маски
    def rasterize(gl):
        im = Image.new("L", (Ws, Hs), 0); d = ImageDraw.Draw(im)
        for g in gl:
            for ext, ints in geom_rings(g):
                d.polygon([T(x, y) for x, y in ext], fill=255)
                for hole in ints:
                    d.polygon([T(x, y) for x, y in hole], fill=0)
        return np.asarray(im, np.float32) / 255.0

    m_glow = rasterize(f["glow"]); m_light = rasterize(f["light"])
    # окантовки-рамки (bands): слегка приподнятые металлические полосы с фаской
    for b in f["bands"]:
        bim = rasterize([b])
        band_col = np.array([78, 60, 98], np.float32)
        shade = np.clip(0.85 + 0.3 * (1 - np.linspace(0, 1, Hs, dtype=np.float32))[:, None], 0.6, 1.2)
        a = a * (1 - bim[:, :, None]) + band_col[None, None, :] * shade[:, :, None] * bim[:, :, None]
        # светлая и тёмная линии по границам полосы
        for g in [b]:
            for ext, ints in geom_rings(g):
                for ring in [ext] + ints:
                    p2 = [T(x, y) for x, y in ring]
                    im_l = Image.new("L", (Ws, Hs), 0); ImageDraw.Draw(im_l).line(p2, fill=255, width=max(2, int(0.09 * sc)), joint="curve")
                    e = np.asarray(im_l, np.float32) / 255.0
                    a += e[:, :, None] * np.array([175, 140, 205], np.float32) * 0.50
                    im_d = Image.new("L", (Ws, Hs), 0); ImageDraw.Draw(im_d).line(p2, fill=255, width=max(1, int(0.045 * sc)), joint="curve")
                    ed = np.asarray(im_d, np.float32) / 255.0
                    a *= (1 - 0.55 * ed[:, :, None])

    # канавки внутри окон (тёмная тонкая линия + светлый блик сбоку)
    for gline in f["grooves"]:
        coords = gline.coords if hasattr(gline, "coords") else gline
        p2 = [T(x, y) for x, y in coords]
        im_l = Image.new("L", (Ws, Hs), 0); ImageDraw.Draw(im_l).line(p2, fill=255, width=max(2, int(0.075 * sc)), joint="curve")
        e = np.asarray(im_l, np.float32) / 255.0
        a *= (1 - 0.55 * e[:, :, None])
        im_h = Image.new("L", (Ws, Hs), 0); ImageDraw.Draw(im_h).line([(x + 1.5, y + 1.5) for x, y in p2], fill=255, width=max(1, int(0.03 * sc)), joint="curve")
        eh = np.asarray(im_h, np.float32) / 255.0
        a += eh[:, :, None] * np.array([255, 215, 235], np.float32) * 0.35 * (m_glow[:, :, None] * 0.5 + 0.5)

    # заливка окон: малиново-коралловый градиент по вертикали плитки
    yy, xx = np.mgrid[0:Hs, 0:Ws].astype(np.float32)
    gy = np.clip(yy / Hs, 0, 1)
    hot = np.array([248, 38, 142], np.float32)[None, None, :] * (1 - gy[:, :, None]) + \
          np.array([255, 126, 74], np.float32)[None, None, :] * gy[:, :, None]
    # световые полосы: холодный голубовато-белый
    lightc = np.array([150, 225, 255], np.float32)[None, None, :] * (1 - gy[:, :, None]) + \
             np.array([235, 250, 255], np.float32)[None, None, :] * gy[:, :, None]

    # тёмная утопленная кромка снаружи и светлая фаска внутри
    for m, colr, bright in [(m_glow, hot, 0.55), (m_light, lightc, 0.75)]:
        cut = m > 0.5
        if not cut.any():
            continue
        dil = ndimage.binary_dilation(cut, iterations=max(1, int(0.35 * sc))).astype(np.float32)
        a *= (1 - 0.42 * np.clip(dil - m, 0, 1)[:, :, None])
        er = ndimage.binary_erosion(cut, iterations=max(1, int(0.20 * sc))).astype(np.float32)
        edge = np.clip(m - er, 0, 1)
        fill = colr * 1.0 + 16.0
        fill *= (1 - 0.20 * (1 - edge[:, :, None]))
        a = a * (1 - m[:, :, None]) + fill * m[:, :, None]
        a += edge[:, :, None] * np.array([255, 220, 240], np.float32) * bright * m[:, :, None]

    # bloom
    mimg = Image.fromarray((np.clip(np.maximum(m_glow, m_light), 0, 1) * 255).astype(np.uint8), "L")
    bl1 = np.asarray(mimg.filter(ImageFilter.GaussianBlur(radius=max(2, int(round(0.045 * sc))))), np.float32) / 255.0
    bl2 = np.asarray(mimg.filter(ImageFilter.GaussianBlur(radius=max(4, int(round(0.13 * sc))))), np.float32) / 255.0
    a += bl1[:, :, None] * np.array([255, 60, 150], np.float32) * 0.48
    a += bl2[:, :, None] * np.array([150, 40, 210], np.float32) * 0.30
    # виньетка плитки
    dx = (xx - Ws / 2) / (Ws / 2); dy = (yy - Hs / 2) / (Hs / 2)
    a *= np.clip(1 - 0.28 * (dx * dx + dy * dy), 0.45, 1)[:, :, None]

    img = Image.fromarray(np.clip(a, 0, 255).astype(np.uint8), "RGB").resize((Wt, Ht), Image.Resampling.LANCZOS)
    # скруглённая маска плитки
    mask = Image.new("L", (Wt, Ht), 0)
    ImageDraw.Draw(mask).rounded_rectangle((1, 1, Wt - 2, Ht - 2), radius=16, fill=255)
    plate = Image.new("RGB", (Wt, Ht), (12, 7, 18))
    plate.paste(img, (0, 0), mask)
    return plate


def main():
    forms = make_forms()
    # сохранить каталог (полигоны в локальных координатах)
    cat = {}
    for k, f in forms.items():
        def allrings(gs):
            out = []
            for g in gs:
                for ext, ints in geom_rings(g):
                    out.append([[round(x, 2), round(y, 2)] for x, y in ext])
            return out
        cat[str(k)] = dict(name=f["name"], description=f["desc"],
                           glow=allrings(f["glow"]), light=allrings(f["light"]),
                           bands=allrings(f["bands"]))
    json.dump(cat, open(os.path.join(MASK_DIR, "формы_213644.json"), "w", encoding="utf-8"), ensure_ascii=False, indent=1)

    cols, rows = 4, 3
    tw, th = 330, 360
    cap_h = 106
    pad, header = 28, 126
    Wp = pad + cols * (tw + pad)
    Hp = header + rows * (th + cap_h + pad) + pad
    sheet = Image.new("RGB", (Wp, Hp), (11, 6, 16))
    d = ImageDraw.Draw(sheet)
    d.text((pad + 4, 22), "Формы вырезов и окантовок из референса «Снимок экрана 2026-10-31 213644»", font=F(38, True), fill=(240, 228, 248))
    d.text((pad + 4, 72), "authoritarian sci-fi · geometric brutalism: скошенные трапеции и треугольники, двойные контуры, ступеньки, скобы и световые полосы",
           font=F(20), fill=(176, 150, 192))
    for i in range(1, 13):
        f = forms[i]
        c = (i - 1) % cols; r = (i - 1) // cols
        x0 = pad + c * (tw + pad); y0 = header + r * (th + cap_h + pad)
        tile = render_tile(f, tw, th)
        sheet.paste(tile, (x0, y0))
        # номер в бейдже
        bx, by = x0 + 16, y0 + 16
        d.ellipse((bx, by, bx + 46, by + 46), fill=(18, 10, 26), outline=(255, 90, 170), width=3)
        d.text((bx + 11, by + 8), f"{i:02d}", font=F(20, True), fill=(255, 210, 235))
        d.text((x0 + 6, y0 + th + 6), f"{i}. {f['name']}", font=F(18, True), fill=(234, 222, 242))
        for li, line in enumerate(f["desc"][:3]):
            d.text((x0 + 6, y0 + th + 34 + li * 20), line, font=F(13), fill=(162, 142, 180))
    sheet.save(os.path.join(REN_DIR, "формы_213644_рендер.png"))
    print("saved формы_213644_рендер.png", (Wp, Hp))

    # размеченный референс
    ref = Image.open(r"C:\Users\HOME_PC\Documents\мои чертежи\мак студио подставка-фильтр\вырезы на боковой поверхности\ультраархив\Снимок экрана 2026-10-31 213644.png").convert("RGB")
    Wr, Hr = ref.size
    dr = ImageDraw.Draw(ref)
    # приблизительные координаты найденных форм (доли ширины/высоты)
    marks = {
        1: (0.77, 0.37), 2: (0.885, 0.43), 3: (0.79, 0.54), 4: (0.43, 0.38),
        5: (0.44, 0.58), 6: (0.55, 0.68), 7: (0.64, 0.61), 8: (0.685, 0.62),
        9: (0.43, 0.255), 10: (0.545, 0.30), 11: (0.385, 0.355), 12: (0.70, 0.78),
    }
    for k, (fx, fy) in marks.items():
        cx, cy = int(fx * Wr), int(fy * Hr)
        r0 = 22
        dr.ellipse((cx - r0, cy - r0, cx + r0, cy + r0), outline=(255, 220, 60), width=4, fill=(20, 8, 28))
        dr.text((cx - 9, cy - 12), f"{k}", font=F(20, True), fill=(255, 235, 120))
    ref.save(os.path.join(REN_DIR, "формы_213644_на_референсе.png"))
    print("saved annotated reference")


if __name__ == "__main__":
    main()
