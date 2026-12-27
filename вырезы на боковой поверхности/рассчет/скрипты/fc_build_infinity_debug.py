import json, os, sys, traceback
import FreeCAD as App, Part, MeshPart
proj=r"C:\Users\HOME_PC\Documents\мои чертежи\мак студио подставка-фильтр"
stg=r"C:\Users\HOME_PC\Documents\llm\мак студио подставка-фильтр\вырезы на боковой поверхности\бесконечность"
os.makedirs(stg,exist_ok=True)
data=json.load(open(os.path.join(proj,"вырезы на боковой поверхности","рассчет","контуры","бесконечность_контуры.json"),encoding="utf-8"))
WALL_X0=140.0; WALL_X1=145.0; H=WALL_X1-WALL_X0
def vecs(pts): return [App.Vector(0.0,float(y),float(z)) for y,z in pts]
def face_from(ext,holes=()):
    w=[Part.makePolygon(vecs(ext)+vecs(ext)[:1])]
    for h in holes:
        hp=vecs(h); w.append(Part.makePolygon(hp+hp[:1]))
    print("wires",len(w),"done",flush=True)
    f=Part.makeFace(w,"Part::FaceMakerBullseye")
    print("face",f.ShapeType,f.Area,"valid",f.isValid(),flush=True)
    return f
def prism(ext,holes=(),x0=WALL_X0,h=H):
    f=face_from(ext,holes)
    s=f.extrude(App.Vector(h,0,0))
    print("extruded",s.ShapeType,s.Volume,"valid",s.isValid(),flush=True)
    if x0!=0: s.translate(App.Vector(x0,0,0))
    return s
pp=data["plug"]["polygons"][0]
plug=prism(pp["ext"],pp["holes"],140.0,H)
print("PLUG",plug.isValid(),len(plug.Solids),plug.Volume,plug.BoundBox,flush=True)
plug.exportStep(os.path.join(stg,"вставка_бесконечность_без_подложки.step"))
print("step exported",flush=True)
me=MeshPart.meshFromShape(Shape=plug,LinearDeflection=0.02,AngularDeflection=20.0,Relative=False)
print("mesh",me.CountFacets,me.Volume,flush=True)
me.write(os.path.join(stg,"вставка_бесконечность_без_подложки.stl"))
print("stl written",flush=True)
