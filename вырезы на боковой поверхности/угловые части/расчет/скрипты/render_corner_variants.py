import os, sys, math, time, json, numpy as np, trimesh
import moderngl
from PIL import Image, ImageDraw, ImageFont, ImageFilter

BASE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
PROJ = os.path.dirname(os.path.dirname(os.path.dirname(BASE)))
STL_DIR = os.path.join(PROJ, "вырезы на боковой поверхности", "углы без вырезов")
MASK_DIR = os.path.join(BASE, "маски")
OUT_DIR = os.path.join(BASE, "рендеры")
os.makedirs(OUT_DIR, exist_ok=True)

CORNER_DIAG = {1: 45.0, 2: -45.0, 3: -135.0, 4: 135.0}
COL_WALL = np.array([48, 36, 60], np.float32) / 255.0


def font(size, bold=False):
    for nm in (["segoeuib.ttf", "SegoeUI-Bold.ttf", "arialbd.ttf"] if bold else ["segoeui.ttf", "arial.ttf"]):
        p = os.path.join("C:/Windows/Fonts", nm)
        if os.path.exists(p):
            return ImageFont.truetype(p, size)
    return ImageFont.load_default()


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
    return dict(ang=xs, s=s, m=m)


def uv_for_corner(m, prof, theta_diag):
    tri = np.asarray(m.triangles, np.float32)
    nrm = np.asarray(m.face_normals, np.float32)
    c = tri.mean(axis=1); rc = np.hypot(c[:, 0], c[:, 1])
    outer = ((nrm[:, 0] * c[:, 0] + nrm[:, 1] * c[:, 1]) > 0.5 * rc) & (np.abs(nrm[:, 2]) < 0.35)
    p = tri.reshape(-1, 3)
    ang = np.degrees(np.arctan2(p[:, 1], p[:, 0]))
    ang = np.clip(ang, prof["ang"][0], prof["ang"][-1])
    s = np.interp(ang, prof["ang"], prof["s"])
    s_diag = float(np.interp(theta_diag, prof["ang"], prof["s"]))
    u = s - s_diag; z = p[:, 2]
    uv = np.stack([u, z], 1).reshape(-1, 3, 2).astype(np.float32)
    return tri, nrm, uv, outer[:, None]


VS = """
#version 330
in vec3 a_pos;
in vec3 a_nrm;
in vec2 a_uv;
in float a_outer;
uniform vec3 u_r; uniform vec3 u_u; uniform vec3 u_f;
uniform vec2 u_res; uniform vec2 u_center; uniform float u_scale;
out vec3 v_nrm; out vec2 v_uv; out float v_outer; out vec3 v_pos;
void main(){
    float sx = dot(a_pos, u_r);
    float sy = -dot(a_pos, u_u);
    vec2 pix = vec2((sx - u_center.x) * u_scale + 0.5 * u_res.x,
                    (sy - u_center.y) * u_scale + 0.5 * u_res.y);
    vec2 ndc = vec2(pix.x / u_res.x * 2.0 - 1.0, 1.0 - pix.y / u_res.y * 2.0);
    float depth = dot(a_pos, u_f);
    gl_Position = vec4(ndc, -depth / 1024.0, 1.0);
    v_nrm = a_nrm; v_uv = a_uv; v_outer = a_outer; v_pos = a_pos;
}
"""
FS = """
#version 330
uniform sampler2D u_mask;
uniform vec3 u_light;
uniform vec3 u_view;
uniform vec3 u_wall;
uniform vec2 u_norm;
uniform vec4 u_win;
in vec3 v_nrm; in vec2 v_uv; in float v_outer; in vec3 v_pos;
out vec4 frag;
void main(){
    vec3 n = normalize(v_nrm);
    float dif = max(dot(n, normalize(u_light)), 0.0);
    float rim = pow(1.0 - clamp(dot(n, normalize(u_view)), 0.0, 1.0), 2.2);
    vec3 base = u_wall * (0.32 + 0.90 * dif);
    base += vec3(0.58, 0.16, 0.52) * rim * 0.95;
    vec3 col = base; float em = 0.0;
    if (v_outer > 0.5) {
        vec2 tc = vec2((v_uv.x - u_win.x) / (u_win.y - u_win.x), (v_uv.y - u_win.z) / (u_win.w - u_win.z));
        if (tc.x > 0.0 && tc.x < 1.0 && tc.y > 0.0 && tc.y < 1.0) {
            float m = texture(u_mask, tc).r;
            em = smoothstep(0.30, 0.70, m);
        }
    }
    float gy = clamp((v_uv.y - u_win.z) / (u_win.w - u_win.z), 0.0, 1.0);
    vec3 hot = mix(vec3(1.0, 0.50, 0.30), vec3(1.0, 0.17, 0.58), gy);
    col = mix(col, hot, em);
    float shade = mix(0.35 + 0.90 * dif, 0.95 + 0.16 * dif, em);
    vec3 c = col * shade + em * vec3(0.16, 0.02, 0.07) + rim * vec3(0.16, 0.04, 0.18) * (1.0 - em);
    frag = vec4(c, 1.0);
}
"""


def make_background(Wp, Hp):
    y = np.linspace(0, 1, Hp, dtype=np.float32)[:, None]
    x = np.linspace(-1, 1, Wp, dtype=np.float32)[None, :]
    top = np.array([26, 10, 38], np.float32); bot = np.array([7, 4, 13], np.float32)
    bg = top[None, None, :] * (1 - y[:, :, None]) + bot[None, None, :] * y[:, :, None]
    bg = np.repeat(bg, Wp, axis=1)
    yy = np.linspace(-1, 1, Hp, dtype=np.float32)[:, None] * (Hp / Wp)
    rr = np.sqrt((x * 2.0) ** 2 + (yy * 2.0) ** 2)
    glow = np.clip(1 - rr, 0, 1) ** 2.0
    bg += glow[:, :, None] * np.array([56, 16, 62], np.float32)[None, None, :]
    return np.clip(bg, 0, 255).astype(np.uint8)


def camera_basis(theta_deg, elev_deg):
    th = math.radians(theta_deg); el = math.radians(elev_deg)
    f = np.array([math.cos(th) * math.cos(el), math.sin(th) * math.cos(el), math.sin(el)])
    up = np.array([0.0, 0.0, 1.0])
    r = np.cross(up, f); r /= np.linalg.norm(r)
    u = np.cross(f, r)
    return r.astype(np.float32), u.astype(np.float32), f.astype(np.float32)


def render_corner(ci, meta_i, Wp=1600, Hp=1280):
    prof = corner_profile(ci)
    tri, nrm, uv, outer = uv_for_corner(prof["m"], prof, CORNER_DIAG[ci])
    theta = CORNER_DIAG[ci] - 4.0; elev = 10.0
    r, u, f = camera_basis(theta, elev)
    L = 0.55 * f - 0.55 * r + 0.60 * u; L /= np.linalg.norm(L)
    pts = tri.reshape(-1, 3)
    sx = pts @ r; sy = -(pts @ u)
    margin = 0.07
    scale = min(Wp * (1 - 2 * margin) / (sx.max() - sx.min()), Hp * (1 - 2 * margin) / (sy.max() - sy.min()))
    scale *= 0.90
    cx = (sx.max() + sx.min()) * 0.5
    cy = (sy.max() + sy.min()) * 0.5 + 16.0 / scale
    ss = 2; Ws, Hs = Wp * ss, Hp * ss
    ctx = moderngl.create_standalone_context(require=330)
    fbo = ctx.framebuffer(color_attachments=[ctx.renderbuffer((Ws, Hs), 3)],
                          depth_attachment=ctx.depth_renderbuffer((Ws, Hs)))
    nf = len(tri)
    verts = np.empty((nf * 3, 9), dtype="f4")
    verts[:, 0:3] = tri.reshape(-1, 3)
    verts[:, 3:6] = np.repeat(nrm, 3, axis=0)
    verts[:, 6:8] = uv.reshape(-1, 2)
    verts[:, 8] = np.repeat(outer.astype("f4"), 3)
    vbo = ctx.buffer(verts.tobytes())
    prog = ctx.program(vertex_shader=VS, fragment_shader=FS)
    vao = ctx.vertex_array(prog, [(vbo, "3f 3f 2f 1f", "a_pos", "a_nrm", "a_uv", "a_outer")])
    mask = np.asarray(Image.open(os.path.join(MASK_DIR, meta_i["mask_file"])), dtype=np.uint8)
    mh, mw = mask.shape
    mtex = ctx.texture((mw, mh), 1, np.ascontiguousarray(mask[::-1]).tobytes())
    mtex.filter = (moderngl.LINEAR, moderngl.LINEAR)
    mtex.repeat_x = False; mtex.repeat_y = False
    bg = make_background(Wp, Hp)
    bg2 = np.asarray(Image.fromarray(bg, "RGB").resize((Ws, Hs), Image.Resampling.BICUBIC), dtype=np.uint8)
    bg_tex = ctx.texture((Ws, Hs), 3, bg2[::-1].tobytes())
    bg_tex.filter = (moderngl.LINEAR, moderngl.LINEAR)
    bg_prog = ctx.program(vertex_shader="""
    #version 330
    in vec2 in_pos; out vec2 v_uv;
    void main(){ gl_Position=vec4(in_pos,1.0,1.0); v_uv=in_pos*0.5+0.5; }
    """, fragment_shader="""
    #version 330
    uniform sampler2D u_tex; in vec2 v_uv; out vec4 frag;
    void main(){ frag=vec4(texture(u_tex,v_uv).rgb,1.0); }
    """)
    quad = ctx.buffer(np.array([[-1, -1], [1, -1], [-1, 1], [1, 1]], dtype="f4").tobytes())
    bg_vao = ctx.vertex_array(bg_prog, [(quad, "2f", "in_pos")])
    ctx.viewport = (0, 0, Ws, Hs)
    fbo.use(); ctx.clear(depth=1.0)
    ctx.disable(moderngl.DEPTH_TEST); ctx.depth_mask = False
    bg_tex.use(0); bg_prog["u_tex"].value = 0
    bg_vao.render(moderngl.TRIANGLE_STRIP)
    ctx.depth_mask = True; ctx.enable(moderngl.DEPTH_TEST); ctx.depth_func = "<"; ctx.disable(moderngl.CULL_FACE)
    prog["u_r"].value = tuple(float(x) for x in r)
    prog["u_u"].value = tuple(float(x) for x in u)
    prog["u_f"].value = tuple(float(x) for x in f)
    prog["u_res"].value = (float(Ws), float(Hs))
    prog["u_center"].value = (float(cx), float(cy))
    prog["u_scale"].value = float(scale * ss)
    prog["u_light"].value = tuple(float(x) for x in L)
    prog["u_view"].value = tuple(float(x) for x in f)
    prog["u_wall"].value = tuple(float(x) for x in COL_WALL)
    prog["u_win"].value = (float(meta_i["window_u"][0]), float(meta_i["window_u"][1]),
                           float(meta_i["window_z"][0]), float(meta_i["window_z"][1]))
    mtex.use(1); prog["u_mask"].value = 1
    vao.render(moderngl.TRIANGLES)
    raw = fbo.read(components=3)
    arr = np.frombuffer(raw, dtype=np.uint8).reshape((Hs, Ws, 3))[::-1]
    img = Image.fromarray(arr, "RGB").resize((Wp, Hp), Image.Resampling.LANCZOS)
    a = np.asarray(img).astype(np.float32)
    mb = np.clip((a[:, :, 0] - a[:, :, 1]) * 1.2 - 25, 0, 120) / 120.0
    mb = (mb * (a[:, :, 0] > 140)).astype(np.float32)
    mimg = Image.fromarray((np.clip(mb, 0, 1) * 255).astype(np.uint8), "L")
    bl = np.asarray(mimg.filter(ImageFilter.GaussianBlur(radius=13))).astype(np.float32) / 255.0
    bl2 = np.asarray(mimg.filter(ImageFilter.GaussianBlur(radius=36))).astype(np.float32) / 255.0
    a = a + bl[:, :, None] * np.array([255, 70, 160], np.float32)[None, None, :] * 0.85
    a = a + bl2[:, :, None] * np.array([150, 40, 210], np.float32)[None, None, :] * 0.45
    yy, xx = np.mgrid[0:Hp, 0:Wp].astype(np.float32)
    dx = (xx - Wp / 2) / (Wp / 2); dy = (yy - Hp / 2) / (Hp / 2)
    vig = np.clip(1 - 0.34 * (dx * dx + dy * dy), 0.45, 1)
    a *= vig[:, :, None]
    return Image.fromarray(np.clip(a, 0, 255).astype(np.uint8), "RGB")


def main():
    meta = json.load(open(os.path.join(MASK_DIR, "углы_варианты.json"), encoding="utf-8"))
    clean = {}
    for ci in range(1, 5):
        mi = meta[str(ci)]
        im = render_corner(ci, mi)
        clean[ci] = im
        fname = f"угол_{ci}_вариант{mi['variant']:02d}.png"
        cap = im.copy(); d = ImageDraw.Draw(cap)
        d.text((52, cap.height - 98), f"Угол {ci} — вариант {mi['variant']:02d}: {mi['variant_name']}", font=font(34, True), fill=(238, 226, 246))
        d.text((52, cap.height - 52),
               f"11 окон насквозь · масштаб по поверхности угла ×{mi['scale_u']:.2f} по ширине, ×{mi['scale_z']:.2f} по высоте · запас до швов {mi['margin_mm']:.1f} мм · вырез {mi['cut_frac']*100:.1f} %",
               font=font(20), fill=(182, 154, 196))
        cap.save(os.path.join(OUT_DIR, fname))
        print("saved", fname)

    tw, th = 900, 720; pad = 28; header = 122; barh = 92
    sw = pad * 3 + tw * 2; sh = header + pad + (th + barh) * 2 + pad
    sheet = Image.new("RGB", (sw, sh), (11, 6, 16)); d = ImageDraw.Draw(sheet)
    d.text((pad + 6, 22), "Варианты узоров на угловых деталях: 02 · 06 · 07 · 11", font=font(44, True), fill=(240, 228, 248))
    d.text((pad + 6, 78), "окна масштабированы почти на всю поверхность угла с запасом от швов (4 мм) · 11 окон насквозь · скругления сохраняются",
           font=font(21), fill=(176, 150, 192))
    for ci in range(1, 5):
        mi = meta[str(ci)]
        col = (ci - 1) % 2; row = (ci - 1) // 2
        x0 = pad + col * (tw + pad); y0 = header + row * (th + barh + pad)
        sheet.paste(clean[ci].resize((tw, th), Image.Resampling.LANCZOS), (x0, y0))
        d.text((x0 + 16, y0 + th + 12), f"Угол {ci} — вариант {mi['variant']:02d}: {mi['variant_name']}", font=font(25, True), fill=(236, 224, 244))
        d.text((x0 + 16, y0 + th + 46),
               f"окон 11 · вырез {mi['cut_frac']*100:.1f} % · масштаб ×{mi['scale_u']:.2f}/×{mi['scale_z']:.2f} · запас до швов {mi['margin_mm']:.1f} мм",
               font=font(18), fill=(176, 150, 192))
    sheet.save(os.path.join(OUT_DIR, "сводка_углов_варианты.png"))
    print("saved сводка_углов_варианты.png")


if __name__ == "__main__":
    t0 = time.time(); main(); print("done %.1fs" % (time.time() - t0))
