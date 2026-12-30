import os, json, numpy as np
from PIL import Image, ImageDraw

BASE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
MASK_DIR = os.path.join(BASE, "маски")
meta = json.load(open(os.path.join(MASK_DIR, "плоский_узор.json"), encoding="utf-8"))

W, H = 64.0, 108.0
DS = 12
SS = 2
PXW, PXH = int(W * DS), int(H * DS)
DW, DH = PXW * SS, PXH * SS


def P(x, y):
    return ((x + W / 2.0) * DS * SS, (H / 2.0 - y) * DS * SS)


def make():
    polys = {int(k): v for k, v in meta["polygons_mm"].items()}
    for ci in range(1, 5):
        im = Image.new("L", (DW, DH), 0)
        d = ImageDraw.Draw(im)
        for k in sorted(polys):
            d.polygon([P(x, y) for x, y in polys[k]], fill=255)
        arr = np.asarray(im.resize((PXW, PXH), Image.Resampling.LANCZOS), dtype=np.uint8)
        Image.fromarray(arr, "L").save(os.path.join(MASK_DIR, f"угол_{ci}_эскиз.png"))
        Image.fromarray(np.where(arr > 127, 255, 0).astype(np.uint8), "L").save(
            os.path.join(MASK_DIR, f"угол_{ci}_эскиз_bw.png"))
        print("угол", ci, "окон:", len(polys), "вырез:", round(float((arr > 127).mean()) * 100, 1), "%")
    out = dict(window_mm=[W, H], z_center=-26.0, fillet_mm=meta["fillet_mm"],
               pattern_height_mm=meta["pattern_height_mm"], pattern_width_mm=round(
                   max(max(x for x, _ in p) for p in polys.values()) - min(min(x for x, _ in p) for p in polys.values()), 1),
               windows=len(polys), min_wall_mm=meta["min_wall_mm"], cut_frac=meta["cut_frac"],
               note="тот же узор по эскизу на всех 4 углах; окна насквозь, скругления как на плоском рендере")
    json.dump(out, open(os.path.join(MASK_DIR, "угол_эскиз.json"), "w", encoding="utf-8"), ensure_ascii=False, indent=1)


if __name__ == "__main__":
    make()
