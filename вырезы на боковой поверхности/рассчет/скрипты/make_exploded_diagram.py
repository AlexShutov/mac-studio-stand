import os, sys, time
import numpy as np
here = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, here)
import video_render as vr

def fit_scale_and_center(explode, elev, theta0, theta1, margin=0.07):
    sc = vr.get_scene()
    tris = sc["tri"] + (sc["offsets"] * explode)[sc["pid"]][:, None, :]
    allv = tris.reshape(-1, 3)
    C = (allv.min(0) + allv.max(0)) * 0.5
    maxdx = 0.0; maxdy = 0.0
    for th in np.linspace(theta0, theta1, 33):
        r, u, f = vr.camera_basis(float(th), elev)
        sx = allv @ r; sy = -(allv @ u)
        cx = float(C @ r); cy = float(-(C @ u))
        maxdx = max(maxdx, float(np.abs(sx - cx).max()))
        maxdy = max(maxdy, float(np.abs(sy - cy).max()))
    W, H, SS = 1920, 1080, 2
    Ws, Hs = W * SS, H * SS
    scale = min(Ws * (1 - 2 * margin) / (2 * maxdx), Hs * (1 - 2 * margin) / (2 * maxdy))
    return scale, C

if __name__ == "__main__":
    t0 = time.time()
    sc = vr.get_scene()
    print("scene parts", len(sc["parts"]), "tris", len(sc["tri"]), flush=True)
    sE, CE = fit_scale_and_center(1.0, 14.0, 398.0, 758.0)
    r, u, f = vr.camera_basis(35.0, 14.0)
    outdir = os.path.join(vr.proj, "видео")
    os.makedirs(outdir, exist_ok=True)
    out = os.path.join(outdir, "взрывная_диаграмма.png")
    im = vr.render_frame(35.0, 14.0, explode=1.0, scale=sE,
                         center=(float(CE @ r), float(-(CE @ u))), W=1920, H=1080, ss=2)
    im.save(out)
    print("saved", out, os.path.getsize(out), "in %.1fs" % (time.time() - t0), flush=True)
