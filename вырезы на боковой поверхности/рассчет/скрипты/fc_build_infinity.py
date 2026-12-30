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
    f=Part.makeFace(w,"Part::FaceMakerBullseye")
    return f
def prism(ext,holes=(),x0=WALL_X0,h=H):
    f=face_from(ext,holes)
    s=f.extrude(App.Vector(h,0,0))
    if x0!=0: s.translate(App.Vector(x0,0,0))
    return s
report={}
try:
    # 1) PETG plug only (0.2 mm smaller than cutout), 5 mm thick flush with wall
    pp=data["plug"]["polygons"][0]
    plug=prism(pp["ext"],pp["holes"],140.0,H)
    print("PLUG valid",plug.isValid(),"solids",len(plug.Solids),"faces",len(plug.Faces),"vol",plug.Volume,"box",plug.BoundBox)
    plug.exportStep(os.path.join(stg,"вставка_бесконечность_без_подложки.step"))
    me=MeshPart.meshFromShape(Shape=plug,LinearDeflection=0.02,AngularDeflection=10.0,Relative=False)
    me.write(os.path.join(stg,"вставка_бесконечность_без_подложки.stl"))
    report["plug"]=dict(valid=plug.isValid(),vol=plug.Volume,solids=len(plug.Solids),stl_facets=me.CountFacets)
    # 2) backing plate 3 mm thick behind wall, bbox +3 mm each dimension
    pl=data["plate"]
    plate=Part.makeBox(pl["x1"]-pl["x0"],pl["y1"]-pl["y0"],pl["z1"]-pl["z0"],App.Vector(pl["x0"],pl["y0"],pl["z0"]))
    print("PLATE valid",plate.isValid(),"vol",plate.Volume,"box",plate.BoundBox)
    # 3) fuse plug + plate -> PETG panel
    panel=plug.fuse(plate)
    print("PANEL fused solids",len(panel.Solids),"vol",panel.Volume,"expected",plug.Volume+plate.Volume,"valid",panel.isValid())
    try:
        panel=panel.removeSplitter()
        print("PANEL after removeSplitter solids",len(panel.Solids),"vol",panel.Volume,"shape",panel.ShapeType)
    except Exception as e:
        print("removeSplitter err",e)
    if len(panel.Solids)!=1:
        # try overlap sliver fuse? fallback report
        print("WARNING panel solids",len(panel.Solids))
    panel.exportStep(os.path.join(stg,"панель_PETG_бесконечность.step"))
    mep=MeshPart.meshFromShape(Shape=panel,LinearDeflection=0.02,AngularDeflection=10.0,Relative=False)
    mep.write(os.path.join(stg,"панель_PETG_бесконечность.stl"))
    report["plate"]=dict(valid=plate.isValid(),vol=plate.Volume)
    report["panel"]=dict(valid=panel.isValid(),vol=panel.Volume,solids=len(panel.Solids),stl_facets=mep.CountFacets,expected=plug.Volume+plate.Volume)
    # 4) two wall islands (frgaments inside infinity lobes), exact contour of holes, 5 mm thick flush with wall
    for i,h in enumerate(data["holes"]):
        isl=prism(h,(),140.0,H)
        name=f"кусок_бесконечность_{i+1}"
        print("ISLAND",i+1,"valid",isl.isValid(),"solids",len(isl.Solids),"vol",isl.Volume,"bounds",isl.BoundBox)
        isl.exportStep(os.path.join(stg,name+".step"))
        mei=MeshPart.meshFromShape(Shape=isl,LinearDeflection=0.02,AngularDeflection=10.0,Relative=False)
        mei.write(os.path.join(stg,name+".stl"))
        report[name]=dict(valid=isl.isValid(),vol=isl.Volume,solids=len(isl.Solids),stl_facets=mei.CountFacets)
except Exception as e:
    traceback.print_exc(); sys.exit(1)
json.dump(report,open(os.path.join(stg,"параметры_печати.json"),"w",encoding="utf-8"),ensure_ascii=False,indent=2)
for f in sorted(os.listdir(stg)):
    print(f,os.path.getsize(os.path.join(stg,f)))
