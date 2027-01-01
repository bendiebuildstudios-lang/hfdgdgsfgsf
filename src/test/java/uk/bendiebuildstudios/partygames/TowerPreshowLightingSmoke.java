package uk.bendiebuildstudios.partygames;
import java.util.*;
public final class TowerPreshowLightingSmoke {
    static void check(boolean p,String m){if(!p)throw new AssertionError(m);}
    public static void main(String[] args){
        var v=TowerPreshowLighting.Vec.class;
        var p=List.of(new TowerPreshowLighting.Vec(-12,1,0),new TowerPreshowLighting.Vec(12,1,0),new TowerPreshowLighting.Vec(-4,52,0),new TowerPreshowLighting.Vec(4,52,0));
        var result=TowerPreshowLighting.plan(p,new TowerPreshowLighting.Vec(0,5,70),52,24);
        check(result.beams().size()==7,"roof fan and two ground beams");
        for(var b:result.beams()){check(b.end().y()>b.start().y(),"aims above audience");check(b.end().z()>b.start().z(),"points audience direction");check(b.end().sub(b.start()).len()<150,"bounded beam");check(b.endWidth()>0&&b.endWidth()<=5,"bounded width");}
        check(TowerPreshowLighting.plan(List.of(),new TowerPreshowLighting.Vec(0,0,0),10,10).beams().isEmpty(),"no fake outline when no geometry");
        System.out.println("Tower preshow light geometry smoke passed");
    }
}
