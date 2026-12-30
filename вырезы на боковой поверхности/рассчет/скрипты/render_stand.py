import os, json, time, numpy as np, trimesh
from PIL import Image, ImageDraw, ImageFilter, ImageFont

here = os.path.dirname(os.path.abspath(__file__))
assets = os.path.abspath(os.path.join(here, ".."))
proj = os.path.abspath(os.path.join(assets, "..", ".."))
stl = os.path.join(proj, "thingiverse", ".stl", "боковая поверхность без вырезов")


def norm(v):
    v = np.asarray(v, dtype=np.float64)
    return v / np.linalg.norm(v)


def load_parts():
    ps = []
    for n in sorted(os.listdir(stl)):
        m = trimesh.load(os.path.join(stl, n), process=False)
        ps.append((n, np.asarray(m.triangles, dtype=np.float64), np.asarray(m.face_normals, dtype=np.float64)))
    return ps


parts = load_parts()
glyphs = {k: Image.open(os.path.join(assets, "png", k + ".png")).convert("RGBA") for k in ["partial", "oiint", "oiiint", "laplacian"]}
placements = {
    "wall_flat_1.stl": dict(normal=np.array([1.0, 0, 0]), key="partial", center_z=-24.3, H=72.0, plane=145.0),
    "wall_flat_2.stl": dict(normal=np.array([0, -1.0, 0]), key="oiint", center_z=-24.3, H=72.0, plane=145.0),
    "wall_flat_3.stl": dict(normal=np.array([-1.0, 0, 0]), key="oiiint", center_z=-24.3, H=72.0, plane=145.0),
    "wall_flat_4.stl": dict(normal=np.array([0, 1.0, 0]), key="laplacian", center_z=-24.3, H=72.0, plane=145.0),
}


def render(parts_subset, size, forward, up_ref=(0, 0, 1), margin=0.07, ss=2,
           bg_top=(22, 28, 38), bg_bot=(11, 14, 20), base=(80, 88, 104),
           overlay_names=None, caption=None):
    W, Hh = size
    Ws, Hs = W * ss, Hh * ss
    f = norm(forward)
    r = norm(np.cross(up_ref, f))
    u = np.cross(f, r)
    tris = np.concatenate([p[1] for p in parts_subset], axis=0)
    nrms = np.concatenate([p[2] for p in parts_subset], axis=0)
    names = []
    for p in parts_subset:
        names += [p[0]] * len(p[1])
    names = np.array(names)
    allv = tris.reshape(-1, 3)
    sx = allv @ r
    sy = -(allv @ u)
    xmin, xmax = sx.min(), sx.max()
    ymin, ymax = sy.min(), sy.max()
    spanx, spany = max(xmax - xmin, 1e-6), max(ymax - ymin, 1e-6)
    scale = min(Ws * (1 - 2 * margin) / spanx, Hs * (1 - 2 * margin) / spany)
    offx = (Ws - spanx * scale) / 2 - xmin * scale
    offy = (Hs - spany * scale) / 2 - ymin * scale
    L = norm(0.55 * f - 0.40 * r + 0.75 * u)
    dif = np.clip(nrms @ L, 0, 1)
    pshade = np.ones(len(tris))
    for nm, sh in [("wall_corner", 0.97), ("housing_base", 0.90)]:
        pshade[np.char.startswith(names, nm)] = sh
    inten = (0.42 + 0.58 * dif) * pshade
    facing = (nrms @ f) > -0.08
    idx = np.where(facing)[0]
    depth = tris[idx].mean(axis=1) @ f
    order = idx[np.argsort(depth)]
    img = Image.new("RGB", (Ws, Hs), bg_bot)
    gd = ImageDraw.Draw(img)
    for yy in range(Hs):
        t = yy / (Hs - 1)
        gd.line((0, yy, Ws, yy), fill=(int(bg_top[0] * (1 - t) + bg_bot[0] * t),
                                         int(bg_top[1] * (1 - t) + bg_bot[1] * t),
                                         int(bg_top[2] * (1 - t) + bg_bot[2] * t)))
    dr = ImageDraw.Draw(img)
    pts = np.stack([tris[order] @ r, -(tris[order] @ u)], axis=-1) * scale
    pts[..., 0] += offx
    pts[..., 1] += offy
    cols = np.clip(inten[order, None] * np.array(base)[None, :], 0, 255).astype(np.uint8)
    for k in range(len(order)):
        tri = pts[k]
        dr.polygon([(float(tri[0, 0]), float(tri[0, 1])), (float(tri[1, 0]), float(tri[1, 1])),
                    (float(tri[2, 0]), float(tri[2, 1]))],
                   fill=(int(cols[k, 0]), int(cols[k, 1]), int(cols[k, 2])))
    if overlay_names:
        for nm in overlay_names:
            pl = placements[nm]
            normal = pl["normal"]
            if float(normal @ f) <= 0.12:
                continue
            g = glyphs[pl["key"]]
            gw, gh = g.size
            Hm = pl["H"]
            Wm = Hm * gw / gh
            u_axis = norm(np.cross([0, 0, 1], normal))
            z_axis = np.array([0, 0, 1.0])
            center = normal * pl["plane"] + z_axis * pl["center_z"]
            P0 = np.array([offx + scale * float(center @ r), offy + scale * float(-(center @ u))])
            Ju = scale * np.array([float(u_axis @ r), float(-(u_axis @ u))])
            Jv = scale * np.array([float(z_axis @ r), float(-(z_axis @ u))])
            jin = np.linalg.inv(np.stack([Ju, Jv], axis=1))
            A11 = gw / Wm * jin[0, 0]
            A12 = gw / Wm * jin[0, 1]
            A13 = gw / 2 - (A11 * P0[0] + A12 * P0[1])
            A21 = -gh / Hm * jin[1, 0]
            A22 = -gh / Hm * jin[1, 1]
            A23 = gh / 2 - (A21 * P0[0] + A22 * P0[1])
            warped = g.transform((Ws, Hs), Image.Transform.AFFINE,
                                 (A11, A12, A13, A21, A22, A23), resample=Image.Resampling.BICUBIC)
            alpha = warped.split()[3]
            img = img.convert("RGBA")
            for rad, mul, col in [(16 * ss, 0.55, (40, 195, 255)), (6 * ss, 0.8, (85, 225, 255))]:
                m = alpha.filter(ImageFilter.GaussianBlur(rad)).point(lambda v: min(255, int(v * mul)))
                gl = Image.new("RGBA", (Ws, Hs), (col[0], col[1], col[2], 0))
                gl.putalpha(m)
                img = Image.alpha_composite(img, gl)
            core = Image.new("RGBA", (Ws, Hs), (185, 248, 255, 255))
            core.putalpha(alpha)
            img = Image.alpha_composite(img, core)
            img = img.convert("RGB")
    img = img.resize((W, Hh), Image.Resampling.LANCZOS)
    if caption:
        d2 = ImageDraw.Draw(img)
        font = ImageFont.truetype("C:/Windows/Fonts/segoeui.ttf", 24)
        d2.text((40, Hh - 50), caption, font=font, fill=(175, 190, 208))
    return img


if __name__ == "__main__":
    v1 = render(parts, (1600, 1200), forward=(1.0, -1.15, 0.72),
                overlay_names=["wall_flat_1.stl", "wall_flat_2.stl"],
                caption="Вид 1 · грани 1 (+X) и 2 (−Y): частная производная и замкнутый поверхностный интеграл · PETG, подсветка изнутри")
    v1.save(os.path.join(assets, "рендер_вид_1.png"))
    v2 = render(parts, (1600, 1200), forward=(-1.0, 1.15, 0.72),
                overlay_names=["wall_flat_3.stl", "wall_flat_4.stl"],
                caption="Вид 2 · грани 3 (−X) и 4 (+Y): замкнутый объёмный интеграл и лапласиан · PETG, подсветка изнутри")
    v2.save(os.path.join(assets, "рендер_вид_2.png"))

    tile_w, tile_h = 820, 610
    labels = [("wall_flat_1.stl", "Грань 1 · стенка плоская 1 (плоскость +X)", "частная производная"),
              ("wall_flat_2.stl", "Грань 2 · стенка плоская 2 (плоскость −Y)", "замкнутый поверхностный интеграл"),
              ("wall_flat_3.stl", "Грань 3 · стенка плоская 3 (плоскость −X)", "замкнутый объёмный интеграл"),
              ("wall_flat_4.stl", "Грань 4 · стенка плоская 4 (плоскость +Y)", "лапласиан")]
    tiles = []
    for nm, t1, t2 in labels:
        p = [x for x in parts if x[0] == nm][0]
        tiles.append(render([p], (tile_w, tile_h), forward=tuple(placements[nm]["normal"]), margin=0.08, overlay_names=[nm]))
    W = 2 * tile_w + 3 * 30
    H = 2 * (tile_h + 86) + 3 * 30 + 100
    sheet = Image.new("RGB", (W, H), (12, 16, 22))
    d = ImageDraw.Draw(sheet)
    BOLD = "C:/Windows/Fonts/segoeuib.ttf"
    FONT = "C:/Windows/Fonts/segoeui.ttf"
    d.text((30, 26), "Развёртка плоских граней: по одному знаку на грань (вид снаружи, лицом к грани)", font=ImageFont.truetype(BOLD, 34), fill=(235, 242, 250))
    d.text((30, 70), "Все четыре детали — «стенка плоская 1…4»; угловые детали без вырезов. Знак по центру плоской зоны, высота ≈72 мм.", font=ImageFont.truetype(FONT, 21), fill=(150, 166, 184))
    y0 = 110
    for i, t in enumerate(tiles):
        cx = 30 + (i % 2) * (tile_w + 30)
        cy = y0 + (i // 2) * (tile_h + 86 + 30)
        sheet.paste(t, (cx, cy))
        d.rectangle((cx, cy, cx + tile_w, cy + tile_h), outline=(42, 54, 68), width=2)
        d.text((cx + 14, cy + tile_h + 12), labels[i][1], font=ImageFont.truetype(BOLD, 24), fill=(224, 234, 244))
        d.text((cx + 14, cy + tile_h + 42), "знак: " + labels[i][2] + "  ·  высота ≈72 мм", font=ImageFont.truetype(FONT, 21), fill=(130, 220, 240))
    sheet.save(os.path.join(assets, "рендер_развертка_граней.png"))

    CW, CH = 3200, 1310
    comb = Image.new("RGB", (CW, CH), (12, 16, 22))
    dc = ImageDraw.Draw(comb)
    dc.text((40, 22), "Рендер предложения: математические знаки на четырёх плоских гранях боковой поверхности", font=ImageFont.truetype(BOLD, 38), fill=(235, 242, 250))
    dc.text((40, 72), "Подставка «Мак-студио» · вставки из прозрачного PETG, подсветка изнутри · знаки отрендерены из LaTeX (Latin Modern Math) · модели КОМПАС не изменены", font=ImageFont.truetype(FONT, 22), fill=(150, 166, 184))
    comb.paste(v1, (0, 110))
    comb.paste(v2, (1600, 110))
    comb.save(os.path.join(assets, "рендер_подставки_со_знаками.png"))
    print("renders done")
