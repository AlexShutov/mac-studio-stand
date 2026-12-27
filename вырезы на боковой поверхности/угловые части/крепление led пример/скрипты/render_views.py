# -*- coding: utf-8 -*-
import os, sys, math, time
import numpy as np, trimesh
from PIL import Image
PARTS = r'C:\Users\HOME_PC\Documents\мои чертежи\мак студио подставка-фильтр\вырезы на боковой поверхности\угловые части'
OUT = os.path.join(PARTS, 'крепление led пример')
VRDIR = r'C:\Users\HOME_PC\Documents\мои чертежи\мак студио подставка-фильтр\вырезы на боковой поверхности\рассчет\скрипты'
sys.path.insert(0, VRDIR)
import video_render as VR

main_tc = VR.T([0, 93, 0], [1, 0, 0], [0, 0, -1])

def mesh_tris_path(path):
    m = trimesh.load(path, process=True)
    tri = np.asarray(m.triangles, np.float32)
    nrm = np.asarray(m.face_normals, np.float32)
    return tri, nrm

def mesh_tris(mesh):
    tri = np.asarray(mesh.triangles, np.float32)
    nrm = np.asarray(mesh.face_normals, np.float32)
    return tri, nrm

def assembly_inserts():
    sys.path.insert(0, os.path.join(PARTS, 'расчет', 'скрипты'))
    import corner_profile_geom as G
    import corner_panels_geom as CP
    out = []
    for k in range(1, 12):
        coords_plug, _, _, _ = CP.offset_window(1, k)
        out.append(CP.mesh_insert_curved(1, coords_plug))
    return out

def build_scene(explode=False, inserts_cache=None):
    parts = []
    def add(name, tri, nrm, color, emissive=False, offset=(0,0,0), M=None):
        R = (M if M is not None else main_tc)[:3, :3].astype(np.float32)
        t = (M if M is not None else main_tc)[:3, 3].astype(np.float32)
        tri2 = tri @ R.T + t
        nrm2 = nrm @ R.T
        nrm2 /= np.maximum(np.linalg.norm(nrm2, axis=1, keepdims=True), 1e-9)
        parts.append(dict(name=name, tri=tri2, nrm=nrm2, emissive=emissive,
                          color=np.array(color, np.float32), offset=np.array(offset, np.float32)))
    if inserts_cache is None:
        inserts_cache = assembly_inserts()
    wallp = os.path.join(PARTS, 'расчет', 'детали_углы', 'стенка_угол_1_вариант02.stl')
    odir_v = (-1/math.sqrt(2), 0.0, 1/math.sqrt(2))  # toward interior in renderer world
    if explode:
        off_b = tuple(22.0 * np.array(odir_v))
        off_h = tuple(54.0 * np.array(odir_v))
    else:
        off_b = (0,0,0); off_h = (0,0,0)
    tri, nrm = mesh_tris_path(wallp)
    add('wall', tri, nrm, (86, 100, 120), offset=(0,0,0))
    for k, im in enumerate(inserts_cache, 1):
        tri, nrm = mesh_tris(im)
        add('insert_%d' % k, tri, nrm, (120, 185, 220), emissive=False, offset=(0,0,0))
    tri, nrm = mesh_tris_path(os.path.join(OUT, 'подложка_угол_1_3мм_в_сборе.stl'))
    add('backing', tri, nrm, (150, 160, 175), offset=off_b)
    tri, nrm = mesh_tris_path(os.path.join(OUT, 'держатель_led_угол_1_изогнутая.stl'))
    add('holder', tri, nrm, (120, 235, 205), offset=off_h)
    # pins as explicit meshes already omitted from bent STL; load from assembly? build small cylinders from hole data
    import json
    dat = json.load(open(os.path.join(OUT, 'цепочка_led_угол_1.json'), encoding='utf-8'))
    # skip pins in render for now; they are small
    names = [p['name'] for p in parts]
    tri = np.concatenate([p['tri'] for p in parts], axis=0)
    nrm = np.concatenate([p['nrm'] for p in parts], axis=0)
    colors = np.concatenate([np.repeat(p['color'][None, :], len(p['tri']), axis=0) for p in parts], axis=0)
    emissive = np.concatenate([np.full(len(p['tri']), p['emissive'], dtype=bool) for p in parts])
    pid = np.concatenate([np.full(len(p['tri']), i, dtype=np.int32) for i, p in enumerate(parts)])
    offs = np.stack([p['offset'] for p in parts], axis=0).astype(np.float32)
    if len(offs) < 47:
        offs = np.vstack([offs, np.zeros((47 - len(offs), 3), np.float32)])
    return dict(parts=parts, names=names, tri=tri, nrm=nrm, colors=colors, emissive=emissive, pid=pid, offsets=offs)

def render(sc, theta, elev, out, W=1400, H=1000, ss=2, explode=0.0):
    VR.get_scene = lambda: sc
    VR._GL_CACHE.clear()
    im = VR.render_frame(theta, elev, explode=explode, scale=None, center=None, W=W, H=H, ss=ss)
    im.save(out)
    print('saved', out)

if __name__ == '__main__':
    ins = assembly_inserts()
    sc0 = build_scene(False, ins)
    sc1 = build_scene(True, ins)
    t0=time.time()
    render(sc0, 135, 18, os.path.join(OUT, 'вид_сборки_изнутри_угол_1.png'))
    render(sc0, -45, 18, os.path.join(OUT, 'вид_сборки_снаружи_угол_1.png'))
    render(sc1, 135, 18, os.path.join(OUT, 'вид_разнесённый_угол_1.png'), explode=1.0)
    print('time', time.time()-t0)
