import os, sys, math, time, numpy as np, trimesh
import moderngl
from PIL import Image, ImageDraw, ImageFilter

proj = r"C:\Users\HOME_PC\Documents\мои чертежи\мак студио подставка-фильтр"
stlroot = os.path.join(proj, "thingiverse", ".stl")
sideorig = os.path.join(stlroot, "боковая поверхность без вырезов")
sg = os.path.join(proj, "вырезы на боковой поверхности")


def T(origin, xaxis, yaxis):
    x = np.array(xaxis, float)
    y = np.array(yaxis, float)
    z = np.cross(x, y)
    o = np.array(origin, float)
    M = np.eye(4)
    M[:3, 0] = x
    M[:3, 1] = y
    M[:3, 2] = z
    M[:3, 3] = o
    return M


I = T([0, 0, 0], [1, 0, 0], [0, 1, 0])
main_tc = T([0, 93, 0], [1, 0, 0], [0, 0, -1])
base_T = T([0, 47, 0], [1, 0, 0], [0, 0, 1])
spT = [
    T([102.5304832688106, 0.2, 102.53048327528818], [0, 0, 1], [0, 1, 0]),
    T([-102.5304832688106, 0.2, 102.53048327528818], [1, 0, 0], [0, 1, 0]),
    T([-102.5304832688106, 0.2, -102.5304832752882], [0, 0, 1], [0, 1, 0]),
    T([102.5304832688106, 0.2, -102.5304832752882], [1, 0, 0], [0, 1, 0]),
    T([102.5304832688106, 139.8, 102.53048327528818], [1, 0, 0], [0, -1, 0]),
    T([-102.5304832688106, 139.8, 102.53048327528818], [0, 0, 1], [0, -1, 0]),
    T([-102.5304832688106, 139.8, -102.5304832752882], [1, 0, 0], [0, -1, 0]),
    T([102.5304832688106, 139.8, -102.5304832752882], [0, 0, 1], [0, -1, 0]),
]
coT = [
    T([102.5304832688106, 28.2, 102.53048327528818], [1, 0, 0], [0, 1, 0]),
    T([-102.5304832688106, 28.2, 102.53048327528818], [1, 0, 0], [0, 1, 0]),
    T([-102.5304832688106, 28.2, -102.5304832752882], [1, 0, 0], [0, 1, 0]),
    T([102.5304832688106, 28.2, -102.5304832752882], [1, 0, 0], [0, 1, 0]),
    T([102.5304832688106, 111.8, 102.53048327528818], [1, 0, 0], [0, -1, 0]),
    T([-102.5304832688106, 111.8, 102.53048327528818], [1, 0, 0], [0, -1, 0]),
    T([-102.5304832688106, 111.8, -102.5304832752882], [1, 0, 0], [0, -1, 0]),
    T([102.5304832688106, 111.8, -102.5304832752882], [1, 0, 0], [0, -1, 0]),
]
tc_clamp1 = I
tc_clamp2 = T([0, 0, -55], [-1, 0, 0], [0, 1, 0])
tc_vsp = T([82.5, 82.5, -7], [1, 0, 0], [0, 1, 0])

COLORS = {
    "base": (68, 82, 100),
    "spacer": (94, 114, 134),
    "column": (126, 148, 170),
    "top_internal": (96, 114, 134),
    "wall": (72, 84, 100),
    "wall_flat": (76, 88, 104),
    "island": (96, 108, 122),
    "petg": (110, 238, 255),
}


def build_scene(corners="cut"):
    parts = []

    def mesh_tris(path):
        m = trimesh.load(path, process=True)
        tri = np.asarray(m.triangles, np.float32)
        nrm = np.asarray(m.face_normals, np.float32)
        return tri, nrm

    def add(name, cat, path, M, emissive=False, color=None):
        tri, nrm = mesh_tris(path)
        R = M[:3, :3].astype(np.float32)
        t = M[:3, 3].astype(np.float32)
        tri2 = tri @ R.T + t
        nrm2 = nrm @ R.T
        nrm2 /= np.maximum(np.linalg.norm(nrm2, axis=1, keepdims=True), 1e-9)
        c = np.array(color if color is not None else COLORS[cat], np.float32)
        parts.append(dict(name=name, cat=cat, tri=tri2, nrm=nrm2, emissive=emissive, color=c))

    add("base", "base", os.path.join(stlroot, "bottom_base.stl"), base_T)
    for i, M in enumerate(spT):
        add("spacer_%d" % (i + 1), "spacer", os.path.join(stlroot, "stepped_spacer.stl"), M)
    for i, M in enumerate(coT):
        add("column_%d" % (i + 1), "column", os.path.join(stlroot, "magnetic_column.stl"), M)

    internals = [
        ("clamp_1", "filter_clamp.stl", tc_clamp1),
        ("clamp_2", "filter_clamp.stl", tc_clamp2),
        ("vertical_spacer", "vertical_spacer.stl", tc_vsp),
        ("mount_1", "top_cover_mount.stl", I),
        ("mount_2", "top_cover_mount.stl", I),
        ("fan_module", "fan_module.stl", I),
        ("wire_cover", "wire_compartment_cover.stl", I),
    ]
    for nm, fn, M in internals:
        add(nm, "top_internal", os.path.join(stlroot, fn), main_tc @ M)

    for nm in ["housing_base_part_1", "housing_base_part_2", "housing_base_part_3", "housing_base_part_4"]:
        add(nm, "wall", os.path.join(sideorig, nm + ".stl"), main_tc)
    corner_variants = {1: "02", 2: "06", 3: "07", 4: "11"}
    for ci in range(1, 5):
        nm = "wall_corner_%d" % ci
        if corners == "cut":
            cp = os.path.join(sg, "угловые части", "расчет", "детали_углы",
                              "стенка_угол_%d_вариант%s.stl" % (ci, corner_variants[ci]))
            if not os.path.exists(cp):
                raise FileNotFoundError(cp)
        else:
            cp = os.path.join(sg, "углы без вырезов", "стенка_угол_%d.stl" % ci)
        add(nm, "wall", cp, main_tc)

    cut_walls = {
        "wall_flat_1": os.path.join(sg, "бесконечность", "стенка_плоская_1_с_вырезом_бесконечность.stl"),
        "wall_flat_2": os.path.join(sg, "замкнутый двойной интеграл", "стенка_плоская_2_с_вырезом_замкнутый двойной интеграл.stl"),
        "wall_flat_3": os.path.join(sg, "лапласиан", "стенка_плоская_3_с_вырезом_лапласиан.stl"),
        "wall_flat_4": os.path.join(sg, "частная производная", "стенка_плоская_4_с_вырезом_частная_производная.stl"),
    }
    for nm, p in cut_walls.items():
        add(nm, "wall_flat", p, main_tc)

    ins = [
        ("panel_inf", "панель_PETG_бесконечность.stl", "бесконечность", True),
        ("island_inf_1", "кусок_бесконечность_1.stl", "бесконечность", False),
        ("island_inf_2", "кусок_бесконечность_2.stl", "бесконечность", False),
        ("panel_oiint", "панель_PETG_замкнутый_двойной_интеграл.stl", "замкнутый двойной интеграл", True),
        ("island_oiint_1", "кусок_замкнутый_двойной_интеграл_1.stl", "замкнутый двойной интеграл", False),
        ("island_oiint_2", "кусок_замкнутый_двойной_интеграл_2.stl", "замкнутый двойной интеграл", False),
        ("island_oiint_3", "кусок_замкнутый_двойной_интеграл_3.stl", "замкнутый двойной интеграл", False),
        ("panel_lap", "панель_PETG_лапласиан.stl", "лапласиан", True),
        ("island_lap_1", "кусок_лапласиан_1.stl", "лапласиан", False),
        ("panel_partial", "панель_PETG_частная_производная.stl", "частная производная", True),
        ("island_partial_1", "кусок_частная_производная_1.stl", "частная производная", False),
    ]
    for nm, fn, folder, em in ins:
        add(nm, "petg" if em else "island", os.path.join(sg, folder, fn), main_tc, emissive=em)

    # bounding centroids of some parts for radial directions
    byname = {p["name"]: p for p in parts}

    def centroid(name):
        return byname[name]["tri"].reshape(-1, 3).mean(axis=0)

    def radial_dir(x, z, sign_diag=False):
        if sign_diag:
            sx = 1.0 if x >= 0 else -1.0
            sz = 1.0 if z >= 0 else -1.0
            return np.array([sx / math.sqrt(2), 0.0, sz / math.sqrt(2)])
        r = math.hypot(x, z)
        return np.array([x / r, 0.0, z / r]) if r > 1e-6 else np.zeros(3)

    offsets = {}
    offsets["base"] = np.array([0.0, -80.0, 0.0])

    # corner spacers/columns: four layers fan out diagonally
    for i in range(1, 9):
        nm = "spacer_%d" % i
        c = centroid(nm)
        d = radial_dir(c[0], c[2], sign_diag=True)
        if i <= 4:
            offsets[nm] = d * 60.0 + np.array([0, -10.0, 0])
        else:
            offsets[nm] = d * 60.0 + np.array([0, 95.0, 0])
    for i in range(1, 9):
        nm = "column_%d" % i
        c = centroid(nm)
        d = radial_dir(c[0], c[2], sign_diag=True)
        if i <= 4:
            offsets[nm] = d * 100.0 + np.array([0, 20.0, 0])
        else:
            offsets[nm] = d * 100.0 + np.array([0, 65.0, 0])

    # top cover internals stacked upward
    offsets["clamp_2"] = np.array([0.0, 30.0, 0.0])
    offsets["clamp_1"] = np.array([0.0, 105.0, 0.0])
    offsets["mount_1"] = np.array([0.0, 180.0, 0.0])
    offsets["mount_2"] = np.array([0.0, 250.0, 0.0])
    offsets["fan_module"] = np.array([0.0, 320.0, 0.0])
    offsets["wire_cover"] = np.array([0.0, 390.0, 0.0])
    offsets["vertical_spacer"] = np.array([170.0, 140.0, 0.0])

    # outer rim ring segments
    for i in range(1, 5):
        nm = "housing_base_part_%d" % i
        c = centroid(nm)
        d = radial_dir(c[0], c[2])
        offsets[nm] = d * 100.0 + np.array([0, 28.0, 0])

    # corners radial far out
    for i in range(1, 5):
        nm = "wall_corner_%d" % i
        c = centroid(nm)
        d = radial_dir(c[0], c[2], sign_diag=True)
        offsets[nm] = d * 280.0

    # flat walls + PETG panels + islands along outward normals
    offsets["wall_flat_1"] = np.array([170.0, 0, 0])
    offsets["wall_flat_2"] = np.array([0, 0, 170.0])
    offsets["wall_flat_3"] = np.array([-170.0, 0, 0])
    offsets["wall_flat_4"] = np.array([0, 0, -170.0])
    offsets["panel_inf"] = np.array([240.0, 0, 0])
    offsets["island_inf_1"] = np.array([300.0, 0, 0])
    offsets["island_inf_2"] = np.array([300.0, 0, 0])
    offsets["panel_oiint"] = np.array([0, 0, 240.0])
    offsets["island_oiint_1"] = np.array([0, 0, 300.0])
    offsets["island_oiint_2"] = np.array([0, 0, 300.0])
    offsets["island_oiint_3"] = np.array([0, 0, 300.0])
    offsets["panel_lap"] = np.array([-240.0, 0, 0])
    offsets["island_lap_1"] = np.array([-300.0, 0, 0])
    offsets["panel_partial"] = np.array([0, 0, -240.0])
    offsets["island_partial_1"] = np.array([0, 0, -300.0])

    names = [p["name"] for p in parts]
    tri = np.concatenate([p["tri"] for p in parts], axis=0)
    nrm = np.concatenate([p["nrm"] for p in parts], axis=0)
    colors = np.concatenate([np.repeat(p["color"][None, :], len(p["tri"]), axis=0) for p in parts], axis=0)
    emissive = np.concatenate([np.full(len(p["tri"]), p["emissive"], dtype=bool) for p in parts])
    pid = np.concatenate([np.full(len(p["tri"]), i, dtype=np.int32) for i, p in enumerate(parts)])
    offs = np.stack([offsets[n] for n in names], axis=0).astype(np.float32)
    return dict(parts=parts, names=names, tri=tri, nrm=nrm, colors=colors, emissive=emissive, pid=pid, offsets=offs)


SCENE = None
_BG_CACHE = {}


def get_scene():
    global SCENE
    if SCENE is None:
        SCENE = build_scene()
    return SCENE


def make_background(W, H, ss=1):
    Ws, Hs = W * ss, H * ss
    # vertical gradient + radial glow
    y = np.linspace(0, 1, Hs, dtype=np.float32)[:, None]
    x = np.linspace(-1, 1, Ws, dtype=np.float32)[None, :]
    top = np.array([14, 20, 30], np.float32)
    bot = np.array([6, 9, 14], np.float32)
    bg = top[None, None, :] * (1 - y[:, :, None]) + bot[None, None, :] * y[:, :, None]
    bg = np.repeat(bg, Ws, axis=1)
    # soft central glow
    yy = (np.linspace(-1, 1, Hs, dtype=np.float32)[:, None]) * (Hs / Ws)
    rr = np.sqrt((x * 2.2) ** 2 + (yy * 2.2) ** 2)
    glow = np.clip(1 - rr, 0, 1) ** 2.0
    bg += glow[:, :, None] * np.array([10, 18, 28], np.float32)[None, None, :]
    return np.clip(bg, 0, 255).astype(np.uint8)


def camera_basis(theta_deg, elev_deg):
    th = math.radians(theta_deg)
    el = math.radians(elev_deg)
    f = np.array([math.cos(th) * math.cos(el), math.sin(el), math.sin(th) * math.cos(el)], np.float64)
    f /= np.linalg.norm(f)
    up0 = np.array([0.0, 1.0, 0.0])
    r = np.cross(up0, f)
    r /= np.linalg.norm(r)
    u = np.cross(f, r)
    u /= np.linalg.norm(u)
    return r.astype(np.float32), u.astype(np.float32), f.astype(np.float32)


_GL_CACHE = {}

_BG_VS = """
#version 330
in vec2 in_pos;
out vec2 uv;
void main(){
    gl_Position = vec4(in_pos, 1.0, 1.0);
    uv = in_pos * 0.5 + 0.5;
}
"""

_BG_FS = """
#version 330
uniform sampler2D tex;
in vec2 uv;
out vec4 frag;
void main(){
    frag = vec4(texture(tex, uv).rgb, 1.0);
}
"""

_SCENE_VS = """
#version 330
in vec3 a_pos;
in vec3 a_nrm;
in vec3 a_col;
in float a_em;
in float a_pid;
uniform vec3 u_r;
uniform vec3 u_u;
uniform vec3 u_f;
uniform vec3 u_offsets[47];
uniform vec2 u_res;
uniform vec2 u_center;
uniform float u_scale;
out vec3 v_col;
out vec3 v_nrm;
out float v_em;
void main(){
    vec3 pos = a_pos + u_offsets[int(a_pid + 0.5)];
    float sx = dot(pos, u_r);
    float sy = -dot(pos, u_u);
    vec2 pix = vec2((sx - u_center.x) * u_scale + 0.5 * u_res.x,
                    (sy - u_center.y) * u_scale + 0.5 * u_res.y);
    vec2 ndc = vec2(pix.x / u_res.x * 2.0 - 1.0, 1.0 - pix.y / u_res.y * 2.0);
    float depth = dot(pos, u_f);
    gl_Position = vec4(ndc, -depth / 1024.0, 1.0);
    v_col = a_col;
    v_nrm = a_nrm;
    v_em = a_em;
}
"""

_SCENE_FS = """
#version 330
in vec3 v_col;
in vec3 v_nrm;
in float v_em;
uniform vec3 u_light;
out vec4 frag;
void main(){
    vec3 n = normalize(v_nrm);
    float dif = max(dot(n, u_light), 0.0);
    float shade = mix(0.42 + 0.62 * dif, 0.92 + 0.16 * dif, v_em);
    vec3 c = v_col * shade + v_em * vec3(25.0 / 255.0, 5.0 / 255.0, 0.0);
    frag = vec4(c, 1.0);
}
"""


def _build_gl(W, H, ss):
    import moderngl
    sc = get_scene()
    Ws, Hs = W * ss, H * ss
    ctx = moderngl.create_standalone_context(require=330)
    fbo = ctx.framebuffer(color_attachments=[ctx.renderbuffer((Ws, Hs), 3)],
                          depth_attachment=ctx.depth_renderbuffer((Ws, Hs)))
    # scene vertex buffer: pos, nrm, col, em, pid
    nt = len(sc["tri"])
    verts = np.empty((nt * 3, 11), dtype="f4")
    verts[:, 0:3] = sc["tri"].reshape(-1, 3)
    verts[:, 3:6] = np.repeat(sc["nrm"], 3, axis=0)
    verts[:, 6:9] = np.repeat(sc["colors"] / 255.0, 3, axis=0)
    verts[:, 9] = np.repeat(sc["emissive"].astype("f4"), 3)
    verts[:, 10] = np.repeat(sc["pid"].astype("f4"), 3)
    vbo = ctx.buffer(verts.tobytes())
    scene_prog = ctx.program(vertex_shader=_SCENE_VS, fragment_shader=_SCENE_FS)
    scene_vao = ctx.vertex_array(scene_prog, [(vbo, "3f 3f 3f 1f 1f", "a_pos", "a_nrm", "a_col", "a_em", "a_pid")])
    # background texture
    bg = make_background(W, H, ss)
    bg_tex = ctx.texture((Ws, Hs), 3, bg[::-1].tobytes())
    bg_tex.filter = (moderngl.LINEAR, moderngl.LINEAR)
    bg_prog = ctx.program(vertex_shader=_BG_VS, fragment_shader=_BG_FS)
    quad = ctx.buffer(np.array([[-1, -1], [1, -1], [-1, 1], [1, 1]], dtype="f4").tobytes())
    bg_vao = ctx.vertex_array(bg_prog, [(quad, "2f", "in_pos")])
    return dict(ctx=ctx, fbo=fbo, prog=scene_prog, vao=scene_vao, bg_prog=bg_prog, bg_vao=bg_vao, bg_tex=bg_tex, Ws=Ws, Hs=Hs)


def render_frame(theta_deg, elev_deg, explode=0.0, scale=None, center=None, W=1920, H=1080, ss=2, bg=None, caption=None):
    sc = get_scene()
    Ws, Hs = W * ss, H * ss
    r, u, f = camera_basis(theta_deg, elev_deg)
    L = 0.62 * f - 0.42 * r + 0.68 * u
    L /= np.linalg.norm(L)

    # projection bounds to auto-fit scale if not given
    if scale is None or center is None:
        offs = sc["offsets"] * float(explode)
        tris = sc["tri"] + offs[sc["pid"]][:, None, :]
        sx = tris @ r
        sy = -(tris @ u)
        if scale is None:
            xmin, xmax = float(sx.min()), float(sx.max())
            ymin, ymax = float(sy.min()), float(sy.max())
            spanx, spany = max(xmax - xmin, 1e-6), max(ymax - ymin, 1e-6)
            margin = 0.07
            scale = min(Ws * (1 - 2 * margin) / spanx, Hs * (1 - 2 * margin) / spany)
            center = ((xmin + xmax) * 0.5, (ymin + ymax) * 0.5)
        else:
            center = ((float(sx.min()) + float(sx.max())) * 0.5, (float(sy.min()) + float(sy.max())) * 0.5)
    cx, cy = center
    gl = _GL_CACHE.get((W, H, ss))
    if gl is None:
        gl = _build_gl(W, H, ss)
        _GL_CACHE[(W, H, ss)] = gl
    ctx = gl["ctx"]; fbo = gl["fbo"]; prog = gl["prog"]
    ctx.viewport = (0, 0, Ws, Hs)
    fbo.use()
    ctx.clear(depth=1.0)
    # background quad
    ctx.disable(moderngl.DEPTH_TEST)
    ctx.depth_mask = False
    gl["bg_tex"].use(0)
    gl["bg_prog"]["tex"].value = 0
    gl["bg_vao"].render(moderngl.TRIANGLE_STRIP)
    ctx.depth_mask = True
    ctx.enable(moderngl.DEPTH_TEST)
    ctx.depth_func = "<"
    ctx.disable(moderngl.CULL_FACE)
    # scene uniforms
    prog["u_r"].value = tuple(float(x) for x in r)
    prog["u_u"].value = tuple(float(x) for x in u)
    prog["u_f"].value = tuple(float(x) for x in f)
    prog["u_res"].value = (float(Ws), float(Hs))
    prog["u_center"].value = (float(cx), float(cy))
    prog["u_scale"].value = float(scale)
    prog["u_light"].value = tuple(float(x) for x in L)
    offs = (sc["offsets"] * float(explode)).astype("f4")
    prog["u_offsets"].write(offs.tobytes())
    gl["vao"].render(moderngl.TRIANGLES)
    raw = fbo.read(components=3)
    arr = np.frombuffer(raw, dtype=np.uint8).reshape((Hs, Ws, 3))[::-1]
    img = Image.fromarray(arr, "RGB").resize((W, H), Image.Resampling.LANCZOS)
    # bloom for cyan PETG
    arr = np.asarray(img).astype(np.float32)
    mask = np.clip((arr[:, :, 2] + arr[:, :, 1]) * 0.5 - arr[:, :, 0] - 30, 0, 90) / 90.0
    mask = (mask * (arr[:, :, 2] > 150)).astype(np.float32)
    mimg = Image.fromarray((np.clip(mask, 0, 1) * 255).astype(np.uint8), "L")
    blur = mimg.filter(ImageFilter.GaussianBlur(radius=10))
    bl = np.asarray(blur).astype(np.float32) / 255.0
    glowcol = np.array([80, 210, 255], np.float32)
    arr = arr + bl[:, :, None] * glowcol[None, None, :] * 0.75
    # mild vignette
    yy, xx = np.mgrid[0:H, 0:W].astype(np.float32)
    dx = (xx - W / 2) / (W / 2)
    dy = (yy - H / 2) / (H / 2)
    vig = np.clip(1 - 0.28 * (dx * dx + dy * dy), 0.55, 1)
    arr = arr * vig[:, :, None]
    img = Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8), "RGB")
    if caption:
        from PIL import ImageFont
        d = ImageDraw.Draw(img)
        font = ImageFont.truetype("C:/Windows/Fonts/SegoeUI.ttf", 28)
        d.text((48, H - 58), caption, font=font, fill=(205, 218, 232))
    return img


if __name__ == "__main__":
    mode = sys.argv[1] if len(sys.argv) > 1 else "preview"
    outdir = sys.argv[2] if len(sys.argv) > 2 else r"C:\Users\HOME_PC\AppData\Local\Temp\kilo\video"
    os.makedirs(outdir, exist_ok=True)
    if mode == "preview":
        t0 = time.time()
        im = render_frame(35, 20, explode=0.0, scale=3.6, center=(0, 0), W=1280, H=720, ss=2)
        t1 = time.time()
        im.save(os.path.join(outdir, "preview_assembled.png"))
        print("assembled rendered in %.2fs" % (t1 - t0))
        t0 = time.time()
        im2 = render_frame(35, 14, explode=1.0, scale=None, W=1280, H=720, ss=2)
        t1 = time.time()
        im2.save(os.path.join(outdir, "preview_exploded.png"))
        print("exploded rendered in %.2fs" % (t1 - t0))
