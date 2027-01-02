package uk.bendiebuildstudios.partygames;
import java.util.*;
/** Supplemental side viewpoint only for upper facade, sharing the existing orthographic UV. */
final class TowerSideProjection {
    static final int SIDE_RESERVE=864;
    /** Marker/base pass keeps its full limit; side view has a bounded independent reserve. */
    static int totalLimit(int baseLimit,int atlasCapacity){return Math.max(baseLimit,Math.min(atlasCapacity,baseLimit+SIDE_RESERVE));}
    static boolean upperRegion(int pixel,int width,int height){if(pixel<0||width<1||height<1)return false;double x=(pixel%width)/(double)width,y=(pixel/width)/(double)height;return x>=30d/144&&x<=80d/144&&y<=42d/108;}
    static boolean material(String id){if(!TowerHybridProjection.eligibleExtraMaterial(id))return false;String n=id.substring(10);return !(n.endsWith("_wall")||n.endsWith("_carpet")||n.endsWith("_pane")||n.endsWith("_door")||n.endsWith("_trapdoor")||n.endsWith("_button")||n.endsWith("_pressure_plate")||n.endsWith("_rail"));}
    record Selection<T>(List<T> selected,int missedFaces,int missedPatches){}
    /** One actual patch per chosen face, then additional patches fairly. No prior cells reclaimed. */
    static <T> Selection<T> choose(List<List<T>> groups,int capacity){
        int total=groups.stream().mapToInt(List::size).sum();if(capacity<=0)return new Selection<>(List.of(),groups.size(),total);
        var faces=TowerProjectionMarkers.evenly(groups,capacity);var out=new ArrayList<T>(Math.min(total,capacity));
        for(var group:faces)if(!group.isEmpty())out.add(group.get(0));
        for(int round=1;out.size()<capacity;round++){boolean found=false;for(var group:faces){if(round<group.size()&&out.size()<capacity){out.add(group.get(round));found=true;}}if(!found)break;}
        return new Selection<>(List.copyOf(out),groups.size()-faces.size(),total-out.size());
    }
    /** Give exact nearby-marker-facing faces first refusal, then distribute broad-radius faces;
     * only after every chosen face has one patch should additional patches consume slots. */
    static <T> Selection<T> choosePrioritized(List<List<T>> direct,List<List<T>> broad,int capacity){
        int total=direct.stream().mapToInt(List::size).sum()+broad.stream().mapToInt(List::size).sum();
        int faceCount=direct.size()+broad.size();
        if(capacity<=0)return new Selection<>(List.of(),faceCount,total);
        var directChosen=TowerProjectionMarkers.evenly(direct,capacity);
        var broadChosen=TowerProjectionMarkers.evenly(broad,Math.max(0,capacity-directChosen.size()));
        var out=new ArrayList<T>(Math.min(capacity,total));
        for(var group:directChosen)if(!group.isEmpty())out.add(group.getFirst());
        for(var group:broadChosen)if(!group.isEmpty())out.add(group.getFirst());
        for(int round=1;out.size()<capacity;round++){
            boolean found=false;
            for(var group:directChosen)if(round<group.size()&&out.size()<capacity){out.add(group.get(round));found=true;}
            for(var group:broadChosen)if(round<group.size()&&out.size()<capacity){out.add(group.get(round));found=true;}
            if(!found)break;
        }
        return new Selection<>(List.copyOf(out),faceCount-directChosen.size()-broadChosen.size(),total-out.size());
    }
    static TowerPerspectiveProjection.Camera camera(TowerPerspectiveProjection.Vec feet,Set<TowerPerspectiveProjection.Face> existing,TowerHybridProjection.Plane plane,int w,int h){
        var points=new ArrayList<TowerPerspectiveProjection.Vec>();
        for(var face:existing){var c=face.center();if(upperRegion(plane.pixel(c,w,h),w,h))points.add(c);}
        if(points.size()<4)return null;
        var target=new TowerPerspectiveProjection.Vec(0,0,0);for(var p:points)target=target.add(p);target=target.mul(1d/points.size());
        double dx=target.x()-feet.x(),dy=target.y()-feet.y()-1.62,dz=target.z()-feet.z();if(Math.hypot(dx,dz)<5)return null;
        double yaw=Math.toDegrees(Math.atan2(-dx,dz)),pitch=-Math.toDegrees(Math.atan2(dy,Math.hypot(dx,dz)));
        var seed=new TowerPerspectiveProjection.Settings(yaw,pitch,1.62,0,0,1,1,null,List.of());var camera=TowerPerspectiveProjection.Camera.of(feet,seed);
        double l=Double.POSITIVE_INFINITY,r=Double.NEGATIVE_INFINITY,b=Double.POSITIVE_INFINITY,t=Double.NEGATIVE_INFINITY;int count=0;
        for(var p:points){var uv=camera.project(p);if(uv==null)continue;l=Math.min(l,uv[0]);r=Math.max(r,uv[0]);b=Math.min(b,1-uv[1]);t=Math.max(t,1-uv[1]);count++;}
        if(count<4)return null;double padding=.08;l=Math.max(-2,l-padding);r=Math.min(2,r+padding);b=Math.max(-2,b-padding);t=Math.min(2,t+padding);
        try{return TowerPerspectiveProjection.Camera.of(feet,new TowerPerspectiveProjection.Settings(yaw,pitch,1.62,l,b,r-l,t-b,null,List.of()));}catch(IllegalArgumentException ex){return null;}
    }
    private TowerSideProjection(){}
}
