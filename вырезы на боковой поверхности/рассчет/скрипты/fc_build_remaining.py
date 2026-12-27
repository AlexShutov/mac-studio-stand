import json, os, sys, traceback
import FreeCAD as App, Part, MeshPart, Mesh
logp=r"C:\Users\HOME_PC\Documents\llm\мак студио подставка-фильтр\build_remaining.log"
def log(s):
    with open(logp,"a",encoding="utf-8") as f: f.write(str(s)+"\n")
open(logp,"w").write("start\n")
try:
    proj=r"C:\Users\HOME_PC\Documents\мои чертежи\мак студио подставка-фильтр"
    stg=r"C:\Users\HOME_PC\Documents\llm\мак студио подставка-фильтр\вырезы на боковой поверхности"
    contdir=os.path.join(proj,"вырезы на боковой поверхности","рассчет","контуры")
    cfgs=[
      ("oiint","замкнутый_двойной_интеграл_контуры.json","замкнутый двойной интеграл","замкнутый_двойной_интеграл","кусок_замкнутый_двойной_интеграл"),
      ("laplacian","лапласиан_контуры.json","лапласиан","лапласиан","кусок_лапласиан"),
      ("partial","частная_производная_контуры.json","частная производная","частная_производная","кусок_частная_производная"),
    ]
    def v3(a): return App.Vector(float(a[0]),float(a[1]),float(a[2]))
    def make_solid(coords_local, holes_local, normal, uaxis, extrude_len=5.0):
        n=[float(x) for x in normal]; ua=[float(x) for x in uaxis]; za=[0.0,0.0,1.0]
        def wpts(pts):
            out=[]
            for u,z in pts:
                out.append(App.Vector(n[0]*145.0+ua[0]*u, n[1]*145.0+ua[1]*u, n[2]*145.0+ua[2]*u+z))
            return out
        wires=[Part.makePolygon(wpts(coords_local)+wpts(coords_local)[:1])]
        for h in holes_local:
            hp=wpts(h); wires.append(Part.makePolygon(hp+hp[:1]))
        f=Part.makeFace(wires,"Part::FaceMakerBullseye")
        s=f.extrude(App.Vector(-n[0]*extrude_len,-n[1]*extrude_len,-n[2]*extrude_len))
        return s
    def box_from_corners(corners):
        xs=[c.x for c in corners]; ys=[c.y for c in corners]; zs=[c.z for c in corners]
        return Part.makeBox(max(xs)-min(xs),max(ys)-min(ys),max(zs)-min(zs),App.Vector(min(xs),min(ys),min(zs)))
    report={}
    for key,jn,folder,short,island_prefix in cfgs:
        d=json.load(open(os.path.join(contdir,jn),encoding="utf-8"))
        normal=d["normal"]; uaxis=d["u_axis"]
        outdir=os.path.join(stg,folder); os.makedirs(outdir,exist_ok=True)
        log("==== %s folder=%s"%(key,folder))
        # plug components
        plugs=[]
        for pp in d["plug"]["polygons"]:
            s=make_solid(pp["ext"],pp["holes"],normal,uaxis,5.0)
            log(" plugcomp valid=%s vol=%.6f solids=%d"%(s.isValid(),s.Volume,len(s.Solids)))
            plugs.append(s)
        plug_shape=plugs[0] if len(plugs)==1 else Part.makeCompound(plugs)
        plug_shape.exportStep(os.path.join(outdir,"вставка_%s_без_подложки.step"%short))
        # backing plate 137..140 in normal coordinate, rectangle centered in u,z
        pl=d["plate"]; n=[float(x) for x in normal]; ua=[float(x) for x in uaxis]; za=[0.0,0.0,1.0]
        corners=[]
        for dd in [137.0,140.0]:
            for uu in [pl["y0"],pl["y1"]]:
                for zz in [pl["z0"],pl["z1"]]:
                    corners.append(App.Vector(n[0]*dd+ua[0]*uu, n[1]*dd+ua[1]*uu, n[2]*dd+ua[2]*uu+zz))
        plate=box_from_corners(corners)
        log(" plate valid=%s vol=%.6f solids=%d box=%s"%(plate.isValid(),plate.Volume,len(plate.Solids),plate.BoundBox))
        # fuse panel
        panel=plate
        for s in plugs:
            panel=panel.fuse(s)
        try:
            p2=panel.removeSplitter()
            if len(p2.Solids)==len(panel.Solids): panel=p2
        except Exception as e: log(" removeSplitter err "+repr(e))
        log(" panel valid=%s vol=%.6f solids=%d expected=%.6f"%(panel.isValid(),panel.Volume,len(panel.Solids),plate.Volume+sum(s.Volume for s in plugs)))
        panel.exportStep(os.path.join(outdir,"панель_PETG_%s.step"%short))
        # islands from holes sorted by centroid u (x coord in local is first coordinate)
        holes=sorted(d["holes"], key=lambda h: sum(p[0] for p in h)/len(h))
        islands=[]
        for i,h in enumerate(holes):
            isl=make_solid(h,[],normal,uaxis,5.0)
            islands.append((i+1,isl))
            log(" island %d valid=%s vol=%.6f solids=%d"%(i+1,isl.isValid(),isl.Volume,len(isl.Solids)))
            isl.exportStep(os.path.join(outdir,"%s_%d.step"%(island_prefix,i+1)))
        report[key]=dict(plug_vol=sum(s.Volume for s in plugs),plate_vol=plate.Volume,panel_vol=panel.Volume,panel_solids=len(panel.Solids),
                         plug_parts=len(plugs), islands=[dict(n=n,vol=s.Volume) for n,s in islands],
                         hole_areas=d["hole_areas"], plug_area=d["plug"]["area"], plate_area=pl["width"]*pl["height"])
        # meshes
        items=[("вставка_%s_без_подложки"%short,plug_shape),("панель_PETG_%s"%short,panel)]+[(("%s_%d"%(island_prefix,idx)),s) for idx,s in islands]
        for name,shape in items:
            me=MeshPart.meshFromShape(Shape=shape,LinearDeflection=0.02,AngularDeflection=12.0,Relative=False)
            stl=os.path.join(outdir,name+".stl")
            ok=me.write(stl)
            log(" mesh %s facets=%d vol=%.4f bytes=%d ok=%s"%(name,me.CountFacets,me.Volume,os.path.getsize(stl) if os.path.exists(stl) else -1,ok))
            report[key].setdefault("meshes",{})[name]=dict(facets=me.CountFacets,volume=me.Volume)
        json.dump(report[key],open(os.path.join(outdir,"параметры_печати.json"),"w",encoding="utf-8"),ensure_ascii=False,indent=2)
    json.dump(report,open(os.path.join(stg,"параметры_печати_остальные.json"),"w",encoding="utf-8"),ensure_ascii=False,indent=2)
    log("ALL DONE")
except Exception as e:
    log("ERR "+repr(e)+"\n"+traceback.format_exc())
