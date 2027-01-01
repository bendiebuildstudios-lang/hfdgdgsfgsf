package uk.bendiebuildstudios.partygames;
import java.util.*;
public final class TowerPartialGeometrySmoke {
    static void require(boolean b,String why){if(!b)throw new AssertionError(why);}
    static boolean eq(double a,double b){return Math.abs(a-b)<1e-8;}
    public static void main(String[] args){
        var bottom=List.of(new TowerPartialGeometry.Box(0,0,0,1,.5,1));
        var top=List.of(new TowerPartialGeometry.Box(0,.5,0,1,1,1));
        var down=new TowerPerspectiveProjection.Face(0,0,0,0,-1,0);var up=new TowerPerspectiveProjection.Face(0,0,0,0,1,0);
        require(eq(TowerPartialGeometry.patches(top,down).get(0).y(),.5),"top slab underside at half block");
        require(eq(TowerPartialGeometry.patches(bottom,up).get(0).y(),.5),"bottom slab top surface at half block");
        var stairs=List.of(new TowerPartialGeometry.Box(0,0,0,1,.5,1),new TowerPartialGeometry.Box(0,.5,.5,1,1,1));
        var pp=TowerPartialGeometry.patches(stairs,up);require(pp.size()==2,"stair stepped top has two disjoint patches");
        require(eq(pp.stream().mapToDouble(p->4*p.halfU()*p.halfV()).sum(),1),"stair patches cover area exactly once");
        require(pp.stream().anyMatch(p->eq(p.y(),.5))&&pp.stream().anyMatch(p->eq(p.y(),1)),"actual step planes");
        var b=new TowerPerspectiveProjection.Bounds(0,0,0,2,0,0);
        var origin=new TowerPerspectiveProjection.Vec(-1,.75,.5);var dir=new TowerPerspectiveProjection.Vec(1,0,0);
        var f=TowerPerspectiveProjection.traceShaped(origin,dir,b,(x,y,z)->x==0?bottom:x==1?TowerPartialGeometry.FULL:TowerPartialGeometry.AIR);
        require(f!=null&&f.x()==1,"ray goes through empty slab half to next real block");
        f=TowerPerspectiveProjection.traceShaped(new TowerPerspectiveProjection.Vec(-1,.25,.5),dir,b,(x,y,z)->x==0?bottom:TowerPartialGeometry.FULL);
        require(f!=null&&f.x()==0&&f.nx()==-1,"ray hits lower slab shape");
        var hit=TowerPartialGeometry.hit(top,0,0,0,new TowerPerspectiveProjection.Vec(.5,-1,.5),new TowerPerspectiveProjection.Vec(0,1,0),0,3);
        require(hit!=null&&hit.ny()==-1&&eq(hit.t(),1.5),"actual half-block underside ray hit");
        require(TowerPartialGeometry.full(TowerPartialGeometry.FULL)&&!TowerPartialGeometry.full(bottom),"full blocks distinguishable");
        var low=TowerProjectionLight.Lower.defaults();int color=0x0d2d06,legacy=TowerProjectionLight.color(color,2.15),enhanced=TowerProjectionLight.color(color,2.15,low,.94);
        require((enhanced>>>24)>(legacy>>>24)&&((enhanced>>8)&255)>((legacy>>8)&255),"recognized lower green stronger");
        require(TowerProjectionLight.color(0x001002,2.15,low,1)==0&&TowerProjectionLight.color(0,2.15,low,1)==0,"black and too-dark remain no-op");
        require(TowerProjectionLight.color(color,2.15,low,.3)==legacy,"upper/source unchanged");
        require(TowerProjectionLight.color(0x333333,2.15,low,1)==TowerProjectionLight.color(0x333333,2.15),"neutral dark unchanged");
        System.out.println("Tower partial shape and lower light smoke passed");
    }
}
