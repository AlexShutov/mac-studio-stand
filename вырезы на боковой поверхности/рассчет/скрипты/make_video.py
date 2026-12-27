import os, sys, math, time, shutil, subprocess
import numpy as np
from PIL import Image, ImageDraw, ImageFont
import multiprocessing as mp

here = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, here)
import video_render as vr

proj = vr.proj
outdir = os.path.join(proj, "видео")
frames_dir = r"C:\Users\HOME_PC\AppData\Local\Temp\kilo\video\frames"
FPS = 24
W, H, SS = 1920, 1080, 2
N_A = 288  # 12 s turntable
N_B = 60   # 2.5 s assembled -> exploded
N_C = 228  # 9.5 s exploded rotation
N_TOTAL = N_A + N_B + N_C

FONT = None


def get_font():
    global FONT
    if FONT is None:
        FONT = ImageFont.truetype("C:/Windows/Fonts/SegoeUI.ttf", 26)
    return FONT


def fit_scale_and_center(explode, elev, theta0, theta1, margin=0.07):
    sc = vr.get_scene()
    tris = sc["tri"] + (sc["offsets"] * explode)[sc["pid"]][:, None, :]
    allv = tris.reshape(-1, 3)
    C = (allv.min(0) + allv.max(0)) * 0.5
    maxdx = 0.0
    maxdy = 0.0
    for th in np.linspace(theta0, theta1, 33):
        r, u, f = vr.camera_basis(float(th), elev)
        sx = allv @ r
        sy = -(allv @ u)
        cx = float(C @ r)
        cy = float(-(C @ u))
        maxdx = max(maxdx, float(np.abs(sx - cx).max()))
        maxdy = max(maxdy, float(np.abs(sy - cy).max()))
    Ws, Hs = W * SS, H * SS
    scale = min(Ws * (1 - 2 * margin) / (2 * maxdx), Hs * (1 - 2 * margin) / (2 * maxdy))
    return scale, C


def smoothstep(u):
    u = min(1.0, max(0.0, u))
    return u * u * (3.0 - 2.0 * u)


def build_tasks(sA, CA, sE, CE):
    tasks = []
    # A: turntable
    for i in range(N_A):
        th = 30.0 + 360.0 * i / (N_A - 1)
        r, u, f = vr.camera_basis(th, 20.0)
        center = (float(CA @ r), float(-(CA @ u)))
        alpha_cap = min(1.0, i / 18.0)
        global_fade = min(1.0, (i + 1) / 14.0)
        tasks.append((i, th, 20.0, 0.0, float(sA), center, [("Подставка Mac Studio · математические знаки", alpha_cap)], global_fade))
    # B: explosion transition
    for j in range(N_B):
        idx = N_A + j
        uu = smoothstep((j + 1) / N_B)
        th = 390.0 + 8.0 * uu
        elev = 20.0 + (14.0 - 20.0) * uu
        sc = sA + (sE - sA) * uu
        C = CA * (1.0 - uu) + CE * uu
        r, u, f = vr.camera_basis(th, elev)
        center = (float(C @ r), float(-(C @ u)))
        caps = []
        a1 = max(0.0, 1.0 - uu * 2.0)
        a2 = max(0.0, (uu - 0.5) * 2.0)
        if a1 > 0.01:
            caps.append(("Подставка Mac Studio · математические знаки", a1))
        if a2 > 0.01:
            caps.append(("Разнесённая сборка · 47 деталей", a2))
        tasks.append((idx, th, elev, uu, float(sc), center, caps, 1.0))
    # C: exploded rotation
    for j in range(N_C):
        idx = N_A + N_B + j
        th = 398.0 + 360.0 * j / (N_C - 1)
        r, u, f = vr.camera_basis(th, 14.0)
        center = (float(CE @ r), float(-(CE @ u)))
        alpha_cap = min(1.0, j / 18.0)
        remain = N_C - 1 - j
        global_fade = min(1.0, remain / 18.0)
        tasks.append((idx, th, 14.0, 1.0, float(sE), center, [("Разнесённая сборка · 47 деталей", alpha_cap)], global_fade))
    return tasks


def init_worker():
    vr.get_scene()


def render_task(task):
    idx, th, elev, explode, scale, center, caps, global_fade = task
    im = vr.render_frame(th, elev, explode=explode, scale=scale, center=center, W=W, H=H, ss=SS)
    if caps:
        overlay = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        d = ImageDraw.Draw(overlay)
        font = get_font()
        for text, alpha in caps:
            if alpha > 0.01:
                d.text((52, H - 64), text, font=font, fill=(208, 222, 236, int(210 * alpha)))
        im = Image.alpha_composite(im.convert("RGBA"), overlay).convert("RGB")
    if global_fade < 0.999:
        arr = np.asarray(im).astype(np.float32) * global_fade
        im = Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8), "RGB")
    fn = os.path.join(frames_dir, "frame_%05d.png" % idx)
    im.save(fn, compress_level=2)
    return idx


def encode(ffmpeg, start, count, out):
    cmd = [ffmpeg, "-y", "-hide_banner", "-loglevel", "error",
           "-framerate", str(FPS), "-start_number", str(start),
           "-i", os.path.join(frames_dir, "frame_%05d.png"),
           "-frames:v", str(count), "-c:v", "libx264", "-preset", "slow", "-crf", "16",
           "-pix_fmt", "yuv420p", "-movflags", "+faststart", "-r", str(FPS), out]
    subprocess.run(cmd, check=True)


if __name__ == "__main__":
    t0 = time.time()
    print("computing camera fit ...", flush=True)
    sA, CA = fit_scale_and_center(0.0, 20.0, 30.0, 390.0)
    sE, CE = fit_scale_and_center(1.0, 14.0, 398.0, 758.0)
    print("scales", round(sA, 3), round(sE, 3), "centers", CA.tolist(), CE.tolist(), flush=True)
    tasks = build_tasks(sA, CA, sE, CE)
    os.makedirs(outdir, exist_ok=True)
    if os.path.isdir(frames_dir):
        shutil.rmtree(frames_dir)
    os.makedirs(frames_dir, exist_ok=True)
    print("rendering", len(tasks), "frames with workers", min(8, os.cpu_count() or 4), flush=True)
    workers = min(8, os.cpu_count() or 4)
    with mp.Pool(workers, initializer=init_worker) as pool:
        done = 0
        for idx in pool.imap_unordered(render_task, tasks, chunksize=1):
            done += 1
            if done % 36 == 0:
                el = time.time() - t0
                print("frame %d/%d, %.0fs elapsed" % (done, len(tasks), el), flush=True)
    print("frames done in %.1fs, encoding..." % (time.time() - t0), flush=True)
    import imageio_ffmpeg
    ffmpeg = imageio_ffmpeg.get_ffmpeg_exe()
    out_all = os.path.join(outdir, "презентация_мак_студио_знаки.mp4")
    out_turn = os.path.join(outdir, "вращение_подставки.mp4")
    out_exp = os.path.join(outdir, "взрыв_схема.mp4")
    encode(ffmpeg, 0, N_TOTAL, out_all)
    encode(ffmpeg, 0, N_A, out_turn)
    encode(ffmpeg, N_A, N_B + N_C, out_exp)
    # posters
    r, u, f = vr.camera_basis(35.0, 20.0)
    posterA = vr.render_frame(35.0, 20.0, explode=0.0, scale=sA, center=(float(CA @ r), float(-(CA @ u))), W=W, H=H, ss=SS)
    posterA.save(os.path.join(outdir, "постер_вращение.png"))
    r, u, f = vr.camera_basis(35.0, 14.0)
    posterE = vr.render_frame(35.0, 14.0, explode=1.0, scale=sE, center=(float(CE @ r), float(-(CE @ u))), W=W, H=H, ss=SS)
    posterE.save(os.path.join(outdir, "постер_взрыв.png"))
    shutil.rmtree(frames_dir)
    print("ALL DONE in %.1fs" % (time.time() - t0), flush=True)
    for fn in [out_all, out_turn, out_exp]:
        print(fn, os.path.getsize(fn), flush=True)
