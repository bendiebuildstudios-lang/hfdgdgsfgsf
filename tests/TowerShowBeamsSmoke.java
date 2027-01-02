package uk.bendiebuildstudios.partygames;
import java.util.*;
public class TowerShowBeamsSmoke {
    private static void ok(boolean b,String why){if(!b)throw new AssertionError(why);}
    static TowerShowBeams.Vec v(double x,double y,double z){return new TowerShowBeams.Vec(x,y,z);}
    public static void main(String[] args){
        for(int yaw=0;yaw<360;yaw+=15){
            double a=Math.toRadians(yaw);var n=v(Math.sin(a),0,Math.cos(a));var r=v(n.z(),0,-n.x());
            var cells=new ArrayList<TowerShowBeams.Vec>();
            for(int x=-30;x<=30;x+=2)for(int y=0;y<=80;y+=2){
                if(y>65&&Math.abs(x)>14)continue; // tower roof narrower than lower facade
                cells.add(r.mul(x).add(n.mul(14)).add(v(0,y,0)));
            }
            var plan=TowerShowBeams.plan(cells,n,n.mul(90).add(v(0,5,0)),64,82,0,14);
            ok(plan.roof().size()==3&&plan.corners().size()==2,"actual fixture groups");
            ok(plan.roof().stream().allMatch(x->x.y()>80&&Math.abs(x.dot(r))<16),"roof follows upper tower, not full-width fake box");
            ok(plan.corners().stream().allMatch(x->x.y()<3&&x.dot(n)>14&&Math.abs(x.dot(r))>30),"ground outward toward viewer");
            ok(TowerShowBeams.rays(plan,0x0019dfff,41,255,1000).isEmpty(),"dim frame gate");
            ok(TowerShowBeams.rays(plan,0x0019dfff,220,29,1000).isEmpty(),"confidence gate");
            var rays=TowerShowBeams.rays(plan,0x0019dfff,220,255,1000);
            ok(rays.size()==TowerShowBeams.MAX_RAYS,"bounded fan and laser count");
            ok(rays.stream().filter(TowerShowBeams.Ray::laser).count()==4,"four thin rays");
            ok(rays.stream().filter(x->!x.laser()).allMatch(x->x.tip()>1.6&&x.end().y()>plan.roofY()+10),"broad cones above roof");
            ok(rays.stream().allMatch(x->x.tip()>x.root()&&x.end().sub(x.start()).dot(n)>0),"towards audience sky, widening");
            ok(rays.stream().allMatch(x->(x.rgb()&255)==255),"source hue saturated");
            ok(!rays.equals(TowerShowBeams.rays(plan,0x0019dfff,220,255,6000)),"smooth time sweep");
            int[] quads={0},maxAlpha={0};Set<Integer> alpha=new HashSet<>();Set<Long> normals=new HashSet<>();
            TowerShowBeams.mesh(plan,rays,(p0,p1,p2,p3,normal,c0,c1,c2,c3)->{
                quads[0]++;ok(Double.isFinite(p0.x()+p0.y()+p0.z()+p1.x()+p1.y()+p1.z()+p2.x()+p2.y()+p2.z()+p3.x()+p3.y()+p3.z()),"finite geometry");
                ok(Math.abs(normal.len()-1)<.001,"unit render normal");normals.add(Math.round(normal.dot(n)*1000));
                alpha.add(c0>>>24);alpha.add(c2>>>24);maxAlpha[0]=Math.max(maxAlpha[0],Math.max(c0>>>24,c2>>>24));
            });
            ok(quads[0]>100&&quads[0]<=TowerShowBeams.MAX_QUADS,"bounded crossed layered geometry");
            ok(maxAlpha[0]>150&&alpha.size()>8&&alpha.contains(0),"bright luminous core and atmospheric fade");
            ok(normals.size()>12,"not single flat facade plane");
        }
        var fallback=TowerShowBeams.plan(List.of(),v(0,0,1),v(0,0,80),40,65,-5,12);
        ok(fallback.roof().get(1).y()>60,"bounds fallback reaches roof");
        ok((TowerShowBeams.saturated(0x00339e30)>>8&255)==255,"preserve green hue");
        ok((TowerShowBeams.saturated(0x00dfbf25)>>16&255)==255,"preserve yellow hue");
        System.out.println("TowerShowBeamsSmoke PASS");
    }
}
