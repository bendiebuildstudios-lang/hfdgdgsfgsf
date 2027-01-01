package uk.bendiebuildstudios.partygames;
import java.util.*;
/** Pure, bounded pre-show light geometry. No world or sound changes. */
final class TowerPreshowLighting {
    record Vec(double x,double y,double z){
        Vec add(Vec b){return new Vec(x+b.x,y+b.y,z+b.z);}Vec sub(Vec b){return new Vec(x-b.x,y-b.y,z-b.z);}Vec mul(double n){return new Vec(x*n,y*n,z*n);}
        double len(){return Math.sqrt(x*x+y*y+z*z);}Vec unit(){double n=len();return n<1e-8?new Vec(0,1,0):mul(1/n);}
        Vec cross(Vec b){return new Vec(y*b.z-z*b.y,z*b.x-x*b.z,x*b.y-y*b.x);}
        double horizontal(){return Math.hypot(x,z);}
    }
    record Beam(Vec start,Vec end,double endWidth){}
    record Plan(List<Beam> beams){Plan{beams=List.copyOf(beams);}}
    static Plan plan(List<Vec> silhouette,Vec viewer,double height,double width){
        if(silhouette.isEmpty()||height<2||width<2)return new Plan(List.of());
        double minY=Double.POSITIVE_INFINITY,maxY=Double.NEGATIVE_INFINITY,mx=0,mz=0;
        for(Vec p:silhouette){minY=Math.min(minY,p.y);maxY=Math.max(maxY,p.y);mx+=p.x;mz+=p.z;}
        var center=new Vec(mx/silhouette.size(),minY,mz/silhouette.size());
        var n=new Vec(viewer.x-center.x,0,viewer.z-center.z);if(n.horizontal()<2)return new Plan(List.of());n=n.unit();
        var right=new Vec(n.z,0,-n.x);
        Vec roof=null,left=null,rightmost=null;double leftU=Double.POSITIVE_INFINITY,rightU=Double.NEGATIVE_INFINITY,roofU=Double.POSITIVE_INFINITY;
        for(Vec p:silhouette){var d=p.sub(center);double lateral=d.x*right.x+d.z*right.z;
            if(p.y>=maxY-1.5&&Math.abs(lateral)<roofU){roof=p;roofU=Math.abs(lateral);}
            if(p.y<=minY+Math.max(4,height*.25)){if(lateral<leftU){leftU=lateral;left=p;}if(lateral>rightU){rightU=lateral;rightmost=p;}}
        }
        if(roof==null||left==null||rightmost==null)return new Plan(List.of());
        double distance=Math.max(24,Math.min(96,n.horizontal()*20+Math.hypot(viewer.x-center.x,viewer.z-center.z)*.55));
        double rise=Math.max(28,Math.min(85,height*.9));double fan=Math.max(9,Math.min(32,width*.4));var result=new ArrayList<Beam>();
        for(int i=-2;i<=2;i++){
            Vec from=roof.add(right.mul(i*.7)).add(new Vec(0,.6,0));Vec end=from.add(n.mul(distance*.65)).add(right.mul(i*fan*.55)).add(new Vec(0,rise,0));
            result.add(new Beam(from,end,Math.max(1.5,Math.min(4,height*.045))));
        }
        for(int sign:new int[]{-1,1}){
            Vec edge=sign<0?left:rightmost;Vec from=new Vec(edge.x,minY+Math.max(5,Math.min(12,height*.13)),edge.z).add(n.mul(2.5)).add(right.mul(sign*2.5));
            Vec end=from.add(n.mul(distance)).add(right.mul(sign*fan*.65)).add(new Vec(0,rise*.72,0));result.add(new Beam(from,end,Math.max(2,Math.min(5,height*.06))));
        }
        return new Plan(result);
    }
    private TowerPreshowLighting(){}
}
