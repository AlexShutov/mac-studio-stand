import os, sys, math, time, json, numpy as np, trimesh
import moderngl
from PIL import Image, ImageDraw, ImageFont, ImageFilter

BASE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
PROJ = os.path.dirname(os.path.dirname(os.path.dirname(BASE)))
SCRIPTS = os.path.join(PROJ, "вырезы на боковой поверхности", "рассчет", "скрипты")
sys.path.insert(0, SCRIPTS)
import video_render as vr

MASK_DIR = os.path.join(BASE, "маски")
REN_DIR = os.path.join(PROJ, "вырезы на боковой поверхности", "рендеры")
STL_DIR = os.path.join(PROJ, "вырезы на боковой поверхности", "углы без вырезов")
os.makedirs(REN_DIR, exist_ok=True)

PXW, PXH = 1760, 1320
CORNER_DIAG = {1: 45.0, 2: -45.0, 3: -135.0, 4: 135.0}

VS = """
#version 330
in vec3 a_pos;
in vec3 a_nrm;
in float a_em;
in float a_pid;
in vec2 a_uv;
in float a_outer;
in float a_layer;
uniform vec3 u_r; uniform vec3 u_u; uniform vec3 u_f;
uniform vec3 u_offsets[47];
uniform vec2 u_res; uniform vec2 u_center; uniform float u_scale;
out vec3 v_nrm; out float v_em; out vec2 v_uv; out float v_outer; out float v_layer; out vec3 v_pos;
void main(){
    vec3 pos = a_pos + u_offsets[int(a_pid + 0.5)];
    float sx = dot(pos, u_r);
    float sy = -dot(pos, u_u);
    vec2 pix = vec2((sx - u_center.x) * u_scale + 0.5 * u_res.x,
                    (sy - u_center.y) * u_scale + 0.5 * u_res.y);
    vec2 ndc = vec2(pix.x / u_res.x * 2.0 - 1.0, 1.0 - pix.y / u_res.y * 2.0);
    float depth = dot(pos, u_f);
    gl_Position = vec4(ndc, -depth / 1024.0, 1.0);
    v_nrm = a_nrm; v_em = a_em; v_uv = a_uv; v_outer = a_outer; v_layer = a_layer; v_pos = pos;
}
"""
FS = """
#version 330
uniform sampler2DArray u_masks;
uniform vec3 u_light;
uniform vec3 u_view;
uniform vec3 u_wall;
uniform vec4 u_win[4];
in vec3 v_nrm; in float v_em; in vec2 v_uv; in float v_outer; in float v_layer; in vec3 v_pos;
out vec4 frag;
void main(){
    vec3 n = normalize(v_nrm);
    float dif = max(dot(n, normalize(u_light)), 0.0);
    float rim = pow(1.0 - clamp(dot(n, normalize(u_view)), 0.0, 1.0), 2.2);
    vec3 base = u_wall * (0.34 + 0.90 * dif);
    base += vec3(0.62, 0.16, 0.55) * rim * 0.40;
    vec3 col = base; float em = v_em;
    if (v_outer > 0.5) {
        vec4 w = u_win[int(v_layer + 0.5)];
        vec2 tc = vec2((v_uv.x - w.x) / (w.y - w.x), (v_uv.y - w.z) / (w.w - w.z));
        if (tc.x > 0.0 && tc.x < 1.0 && tc.y > 0.0 && tc.y < 1.0) {
            float m = texture(u_masks, vec3(tc, v_layer)).r;
            em = smoothstep(0.30, 0.70, m);
        }
    }
    float gy = clamp((v_pos.y - 15.0) / 240.0, 0.0, 1.0);
    vec3 hot = mix(vec3(1.0, 0.50, 0.30), vec3(1.0, 0.17, 0.58), gy);
    col = mix(col, hot, em);
    float shade = mix(0.34 + 0.92 * dif, 0.96 + 0.16 * dif, em);
    vec3 c = col * shade + em * vec3(0.17, 0.02, 0.07) + rim * vec3(0.07, 0.02, 0.08) * (1.0 - em);
    frag = vec4(c, 1.0);
}
"""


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
    return dict(ang=xs, s=s)


def extend_scene(sc):
    main_tc = vr.main_tc
    R = main_tc[:3, :3]; t = main_tc[:3, 3]
    ntri = len(sc["tri"])
    uv_all = np.zeros((ntri, 3, 2), "f4")
    outer_all = np.zeros(ntri, "f4"); layer_all = np.zeros(ntri, "f4")
    for i in range(1, 5):
        nm = f"wall_corner_{i}"
        pid = sc["names"].index(nm)
        msk = sc["pid"] == pid
        tris_w = sc["tri"][msk].astype(np.float64)
        loc = (tris_w - t) @ R
        prof = corner_profile(i)
        p = loc.reshape(-1, 3)
        ang = np.degrees(np.arctan2(p[:, 1], p[:, 0]))
        ang = np.clip(ang, prof["ang"][0], prof["ang"][-1])
        s = np.interp(ang, prof["ang"], prof["s"])
        s_diag = float(np.interp(CORNER_DIAG[i], prof["ang"], prof["s"]))
        u = s - s_diag; v = p[:, 2]
        uv_all[msk] = np.stack([u, v], 1).reshape(-1, 3, 2).astype("f4")
        nrm_w = sc["nrm"][msk].astype(np.float64); nrm_l = nrm_w @ R
        c = loc.mean(axis=1); rc = np.hypot(c[:, 0], c[:, 1])
        out = ((nrm_l[:, 0] * c[:, 0] + nrm_l[:, 1] * c[:, 1]) > 0.5 * rc) & (np.abs(nrm_l[:, 2]) < 0.35)
        outer_all[msk] = out.astype("f4"); layer_all[msk] = float(i - 1)
    sc["uv"] = uv_all; sc["outer"] = outer_all; sc["layer"] = layer_all
    return sc


def render(sc, theta, elev, out_path, title=None, sub=None, Wp=1920, Hp=1080, ss=2):
    Ws, Hs = Wp * ss, Hp * ss
    r, u, f = vr.camera_basis(theta, elev)
    L = 0.55 * f - 0.55 * r + 0.60 * u; L /= np.linalg.norm(L)
    offs0 = np.zeros(47 * 3, dtype="f4")
    tris = sc["tri"]
    sx = tris @ r; sy = -(tris @ u)
    margin = 0.07
    scale = min(Wp * (1 - 2 * margin) / (sx.max() - sx.min()), Hp * (1 - 2 * margin) / (sy.max() - sy.min()))
    cx = (sx.max() + sx.min()) * 0.5; cy = (sy.max() + sy.min()) * 0.5
    ctx = moderngl.create_standalone_context(require=330)
    fbo = ctx.framebuffer(color_attachments=[ctx.renderbuffer((Ws, Hs), 3)],
                          depth_attachment=ctx.depth_renderbuffer((Ws, Hs)))
    nt = len(tris)
    verts = np.empty((nt * 3, 12), dtype="f4")
    verts[:, 0:3] = tris.reshape(-1, 3)
    verts[:, 3:6] = np.repeat(sc["nrm"], 3, axis=0)
    verts[:, 6] = np.repeat(sc["emissive"], 3)
    verts[:, 7] = np.repeat(sc["pid"], 3)
    verts[:, 8:10] = sc["uv"].reshape(-1, 2)
    verts[:, 10] = np.repeat(sc["outer"], 3)
    verts[:, 11] = np.repeat(sc["layer"], 3)
    vbo = ctx.buffer(verts.tobytes())
    prog = ctx.program(vertex_shader=VS, fragment_shader=FS)
    vao = ctx.vertex_array(prog, [(vbo, "3f 3f 1f 1f 2f 1f 1f", "a_pos", "a_nrm", "a_em", "a_pid", "a_uv", "a_outer", "a_layer")])
    cmeta = json.load(open(os.path.join(MASK_DIR, "углы_варианты.json"), encoding="utf-8"))
    layers = []
    for ci in range(1, 5):
        mi = cmeta[str(ci)]
        m = Image.open(os.path.join(MASK_DIR, mi["mask_file"])).convert("L").resize((PXW, PXH), Image.Resampling.LANCZOS)
        layers.append(np.ascontiguousarray(np.asarray(m, dtype=np.uint8)[::-1]))
    mtex = ctx.texture_array((PXW, PXH, 4), 1, np.stack(layers, 0).tobytes())
    mtex.filter = (moderngl.LINEAR, moderngl.LINEAR)
    mtex.repeat_x = False; mtex.repeat_y = False
    y = np.linspace(0, 1, Hp, dtype=np.float32)[:, None]
    xx = np.linspace(-1, 1, Wp, dtype=np.float32)[None, :]
    top = np.array([30, 8, 34], np.float32); bot = np.array([7, 4, 12], np.float32)
    bg = top[None, None, :] * (1 - y[:, :, None]) + bot[None, None, :] * y[:, :, None]
    bg = np.repeat(bg, Wp, axis=1)
    yy = np.linspace(-1, 1, Hp, dtype=np.float32)[:, None] * (Hp / Wp)
    rr = np.sqrt((xx * 2.1) ** 2 + (yy * 2.1) ** 2)
    glow = np.clip(1 - rr, 0, 1) ** 2
    bg += glow[:, :, None] * np.array([62, 16, 58], np.float32)[None, None, :]
    bg2 = np.asarray(Image.fromarray(np.clip(bg, 0, 255).astype(np.uint8), "RGB").resize((Ws, Hs), Image.Resampling.BICUBIC), dtype=np.uint8)
    bg_tex = ctx.texture((Ws, Hs), 3, bg2[::-1].tobytes())
    bg_tex.filter = (moderngl.LINEAR, moderngl.LINEAR)
    bg_prog = ctx.program(vertex_shader=vr._BG_VS, fragment_shader=vr._BG_FS)
    quad = ctx.buffer(np.array([[-1, -1], [1, -1], [-1, 1], [1, 1]], dtype="f4").tobytes())
    bg_vao = ctx.vertex_array(bg_prog, [(quad, "2f", "in_pos")])
    ctx.viewport = (0, 0, Ws, Hs)
    fbo.use(); ctx.clear(depth=1.0)
    ctx.disable(moderngl.DEPTH_TEST); ctx.depth_mask = False
    bg_tex.use(0); bg_prog["tex"].value = 0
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
    prog["u_wall"].value = (48 / 255.0, 36 / 255.0, 60 / 255.0)
    prog["u_offsets"].write(offs0.tobytes())
    wins = []
    for ci in range(1, 5):
        mi = cmeta[str(ci)]
        wins.append([float(mi["window_u"][0]), float(mi["window_u"][1]),
                     float(mi["window_z"][0]), float(mi["window_z"][1])])
    prog["u_win"].write(np.array(wins, dtype="f4").tobytes())
    mtex.use(1); prog["u_masks"].value = 1
    vao.render(moderngl.TRIANGLES)
    raw = fbo.read(components=3)
    arr = np.frombuffer(raw, dtype=np.uint8).reshape((Hs, Ws, 3))[::-1]
    img = Image.fromarray(arr, "RGB").resize((Wp, Hp), Image.Resampling.LANCZOS)
    a = np.asarray(img).astype(np.float32)
    mb = np.clip((a[:, :, 0] - a[:, :, 1]) - 85.0, 0, 130) / 130.0
    mb = (mb * (a[:, :, 0] > 185)).astype(np.float32)
    mimg = Image.fromarray((np.clip(mb, 0, 1) * 255).astype(np.uint8), "L")
    bl = np.asarray(mimg.filter(ImageFilter.GaussianBlur(radius=10))).astype(np.float32) / 255.0
    bl2 = np.asarray(mimg.filter(ImageFilter.GaussianBlur(radius=26))).astype(np.float32) / 255.0
    a = a + bl[:, :, None] * np.array([255, 72, 160], np.float32)[None, None, :] * 0.72
    a = a + bl2[:, :, None] * np.array([150, 40, 210], np.float32)[None, None, :] * 0.36
    yy2, xx2 = np.mgrid[0:Hp, 0:Wp].astype(np.float32)
    dx = (xx2 - Wp / 2) / (Wp / 2); dy = (yy2 - Hp / 2) / (Hp / 2)
    vig = np.clip(1 - 0.32 * (dx * dx + dy * dy), 0.48, 1)
    a *= vig[:, :, None]
    img = Image.fromarray(np.clip(a, 0, 255).astype(np.uint8), "RGB")
    if title:
        d = ImageDraw.Draw(img)
        d.text((52, Hp - 98), title, font=font(34, True), fill=(240, 226, 248))
        d.text((52, Hp - 52), sub, font=font(20), fill=(178, 150, 194))
    img.save(out_path)
    print("saved", os.path.basename(out_path))


VIEWS = [
    ("вид1", 35.0, 2),
    ("вид2", 125.0, 3),
    ("вид3", -135.0, 4),
    ("вид4", -45.0, 1),
]

if __name__ == "__main__":
    t0 = time.time()
    sc = extend_scene(vr.build_scene(corners="plain"))
    cm = json.load(open(os.path.join(MASK_DIR, "углы_варианты.json"), encoding="utf-8"))
    for nm, theta, ci in VIEWS:
        mi = cm[str(ci)]
        render(sc, theta, 18.0, os.path.join(REN_DIR, f"корпус_со_знаками_и_вырезами_{nm}.png"),
               title=f"Боковая поверхность: математические знаки и окна на углах — {nm.replace('вид', 'вид ')}",
               sub=f"угол {ci}: вариант {mi['variant']:02d} «{mi['variant_name']}» · 11 окон насквозь · масштаб почти на всю поверхность · запас до швов 4 мм")
    print("done %.1fs" % (time.time() - t0))
