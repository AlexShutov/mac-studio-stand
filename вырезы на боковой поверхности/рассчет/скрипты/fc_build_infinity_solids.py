import json, os, sys, traceback
logp=r"C:\Users\HOME_PC\Documents\llm\мак студио подставка-фильтр\вырезы на боковой поверхности\бесконечность\build.log"
def log(s):
    with open(logp,"a",encoding="utf-8") as f: f.write(str(s)+"\n")
open(logp,"w").write("start\n")
try:
    import FreeCAD as App, Part
    proj=r"C:\Users\HOME_PC\Documents\мои чертежи\мак студио подставка-фильтр"
    stg=r"C:\Users\HOME_PC\Documents\llm\мак студио подставка-фильтр\вырезы на боковой поверхности\бесконечность"
    data=json.load(open(os.path.join(proj,"вырезы на боковой поверхности","рассчет","контуры","бесконечность_контуры.json"),encoding="utf-8"))
    def vecs(pts): return [App.Vector(0.0,float(y),float(z)) for y,z in pts]
    def face_from(ext,holes=()):
        w=[Part.makePolygon(vecs(ext)+vecs(ext)[:1])]
        for h in holes:
            hp=vecs(h); w.append(Part.makePolygon(hp+hp[:1]))
        return Part.makeFace(w,"Part::FaceMakerBullseye")
    def prism(ext,holes=(),x0=140.0,h=5.0):
        s=face_from(ext,holes).extrude(App.Vector(h,0,0)); s.translate(App.Vector(x0,0,0)); return s
    report={}
    pp=data["plug"]["polygons"][0]
    plug=prism(pp["ext"],pp["holes"])
    log("plug valid=%s vol=%.6f solids=%d"%(plug.isValid(),plug.Volume,len(plug.Solids)))
    plug.exportStep(os.path.join(stg,"вставка_бесконечность_без_подложки.step")); log("plug step ok")
    pl=data["plate"]
    plate=Part.makeBox(pl["x1"]-pl["x0"],pl["y1"]-pl["y0"],pl["z1"]-pl["z0"],App.Vector(pl["x0"],pl["y0"],pl["z0"]))
    log("plate valid=%s vol=%.6f solids=%d"%(plate.isValid(),plate.Volume,len(plate.Solids)))
    plate.exportStep(os.path.join(stg,"подложка_бесконечность.step")); log("plate step ok")
    panel=plug.fuse(plate)
    log("fuse ok solids=%d vol=%.6f valid=%s type=%s"%(len(panel.Solids),panel.Volume,panel.isValid(),panel.ShapeType))
    try:
        p2=panel.removeSplitter()
        log("removeSplitter solids=%d vol=%.6f type=%s"%(len(p2.Solids),p2.Volume,p2.ShapeType))
        if len(p2.Solids)==1: panel=p2
    except Exception as e:
        log("removeSplitter ERR "+repr(e))
    panel.exportStep(os.path.join(stg,"панель_PETG_бесконечность.step")); log("panel step ok solids=%d vol=%.6f"%(len(panel.Solids),panel.Volume))
    report["plug"]=dict(valid=plug.isValid(),vol=plug.Volume,solids=len(plug.Solids))
    report["plate"]=dict(valid=plate.isValid(),vol=plate.Volume,solids=len(plate.Solids))
    report["panel"]=dict(valid=panel.isValid(),vol=panel.Volume,solids=len(panel.Solids),expected=plug.Volume+plate.Volume)
    for i,h in enumerate(data["holes"]):
        isl=prism(h,())
        name=f"кусок_бесконечность_{i+1}"
        log("%s valid=%s vol=%.6f solids=%d"%(name,isl.isValid(),isl.Volume,len(isl.Solids)))
        isl.exportStep(os.path.join(stg,name+".step"))
        report[name]=dict(valid=isl.isValid(),vol=isl.Volume,solids=len(isl.Solids))
    json.dump(report,open(os.path.join(stg,"параметры_печати.json"),"w",encoding="utf-8"),ensure_ascii=False,indent=2)
    log("ALL STEP DONE")
except Exception as e:
    log("ERR "+repr(e)+"\n"+traceback.format_exc())
