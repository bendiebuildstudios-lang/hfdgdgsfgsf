package uk.bendiebuildstudios.partygames;
import java.util.*;

/** Add-only secondary visibility. Legacy tiles remain unchanged. */
final class TowerHybridProjection {
    static final int MAX_EXTRA_CELLS=10000,WORK_PER_VIEW=3_000_000,RAYS_PER_VIEW=12000;
    record Settings(double elevatedEye,int maxExtraCells,double fillGain,boolean partialShapes,Double dronePlane){
        Settings(double elevatedEye,int maxExtraCells,double fillGain,boolean partialShapes){this(elevatedEye,maxExtraCells,fillGain,partialShapes,null);}
        Settings(double elevatedEye,int maxExtraCells,double fillGain){this(elevatedEye,maxExtraCells,fillGain,false);}
        Settings{if(!Double.isFinite(elevatedEye)||elevatedEye<0||elevatedEye>40||maxExtraCells<0||maxExtraCells>MAX_EXTRA_CELLS||!Double.isFinite(fillGain)||fillGain<.5||fillGain>1.25||(dronePlane!=null&&(!Double.isFinite(dronePlane)||Math.abs(dronePlane)>1024)))throw new IllegalArgumentException("Invalid hybrid fill settings");}
        static Settings defaults(){return new Settings(24,8000,1,false);}
        Settings shapes(boolean value){return new Settings(elevatedEye,maxExtraCells,fillGain,value,dronePlane);}
    }
    record Plane(TowerPerspectiveProjection.Vec center,double rx,double rz,double left,double bottom,double width,double height){
        int pixel(TowerPerspectiveProjection.Vec world,int w,int h){
            double u=((world.x()-center.x())*rx+(world.z()-center.z())*rz-left)/width,v=(world.y()-center.y()-bottom)/height;
            if(u<0||u>=1||v<0||v>=1)return -1;
            return (h-1-(int)(v*h))*w+(int)(u*w);
        }
        int subdivisions(TowerPerspectiveProjection.Face f,int w,int h){
            var a=f.uAxis();var b=f.vAxis();
            double du=Math.abs(a.x()*rx+a.z()*rz)+Math.abs(b.x()*rx+b.z()*rz),dv=Math.abs(a.y())+Math.abs(b.y());
            return Math.max(1,Math.min(3,(int)Math.ceil(Math.max(du*w/width,dv*h/height))));
        }
    }
    /** Exact face-key exclusion, preserving legacy pixels even if only one tile lies on that face.
     * Interleave ground/elevated discoveries so a cap cannot consume one viewpoint first. */
    static List<TowerPerspectiveProjection.Face> missing(Set<TowerPerspectiveProjection.Face> baseline,List<TowerPerspectiveProjection.Face> ground,List<TowerPerspectiveProjection.Face> elevated,int limit){
        if(limit<=0)return List.of();
        var seen=new LinkedHashSet<TowerPerspectiveProjection.Face>();
        for(int i=0;i<Math.max(ground.size(),elevated.size());i++){
            if(i<ground.size()&&!baseline.contains(ground.get(i)))seen.add(ground.get(i));
            if(i<elevated.size()&&!baseline.contains(elevated.get(i)))seen.add(elevated.get(i));
        }
        var all=new ArrayList<>(seen);if(all.size()<=limit)return List.copyOf(all);
        var out=new ArrayList<TowerPerspectiveProjection.Face>(limit);
        for(int i=0;i<limit;i++)out.add(all.get((int)((long)i*all.size()/limit)));
        return List.copyOf(out);
    }
    /** Do not newly paint foreground fence/plant/small decorative faces. They
     * still occlude rays and all pre-existing baseline tiles are untouched. */
    static boolean eligibleExtraMaterial(String id){
        if(id==null||!id.startsWith("minecraft:"))return false;String n=id.substring(10);
        if(n.equals("air")||n.equals("cave_air")||n.equals("void_air")||n.equals("iron_bars")||n.equals("chain")||n.endsWith("_fence")||n.endsWith("_fence_gate")||n.endsWith("_sign")||n.endsWith("_banner")||n.endsWith("_torch")||n.endsWith("_sapling")||n.endsWith("_leaves")||n.endsWith("_flower"))return false;
        return !Set.of("torch","wall_torch","short_grass","tall_grass","fern","large_fern","dead_bush","lantern","soul_lantern").contains(n);
    }
    static int remaining(int baselineCells,int globalLimit,Settings settings){return Math.max(0,Math.min(settings.maxExtraCells(),globalLimit-baselineCells));}
    private TowerHybridProjection(){}
}
