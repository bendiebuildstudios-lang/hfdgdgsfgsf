package uk.bendiebuildstudios.partygames;
import java.util.*;
public final class TowerHybridProjectionSmoke {
    static void require(boolean yes,String why){if(!yes)throw new AssertionError(why);}
    public static void main(String[] args){
        var old=new TowerPerspectiveProjection.Face(1,2,3,0,0,1);
        var side=new TowerPerspectiveProjection.Face(1,2,3,1,0,0);
        var underside=new TowerPerspectiveProjection.Face(1,2,3,0,-1,0);
        var roof=new TowerPerspectiveProjection.Face(2,2,3,0,1,0);
        var base=Set.of(old);
        var extra=TowerHybridProjection.missing(base,List.of(old,side,underside),List.of(old,side,roof),10);
        require(extra.size()==3&&!extra.contains(old)&&extra.contains(side)&&extra.contains(underside)&&extra.contains(roof),"add-only exact face dedup, no old overlays");
        require(base.equals(Set.of(old)),"baseline unchanged");
        require(TowerHybridProjection.missing(base,List.of(side,underside),List.of(roof),1).size()==1,"bounded evenly chosen fill");
        var plane=new TowerHybridProjection.Plane(new TowerPerspectiveProjection.Vec(0,0,0),1,0,0,0,10,10);
        require(plane.pixel(new TowerPerspectiveProjection.Vec(2.5,7.5,3),10,10)==22,"same orthographic source UV");
        require(plane.pixel(new TowerPerspectiveProjection.Vec(2.5,7.5,9),10,10)==22,"recess depth must not distort source UV");
        require(plane.pixel(new TowerPerspectiveProjection.Vec(-1,7.5,9),10,10)==-1,"outside source no fill");
        var settings=TowerHybridProjection.Settings.defaults();require(TowerHybridProjection.remaining(28526,36000,settings)==7474,"baseline takes priority within budget");
        require(TowerHybridProjection.remaining(36000,36000,settings)==0,"full old render untouched");
        require(TowerHybridProjection.WORK_PER_VIEW*2<=TowerPerspectiveProjection.MAX_RAY_WORK,"bounded extra visibility work");
        require(!TowerHybridProjection.eligibleExtraMaterial("minecraft:iron_bars")&&!TowerHybridProjection.eligibleExtraMaterial("minecraft:oak_fence")&&TowerHybridProjection.eligibleExtraMaterial("minecraft:oak_slab")&&TowerHybridProjection.eligibleExtraMaterial("minecraft:brown_mushroom_block"),"new fill excludes foreground railings but retains building materials");
        System.out.println("Tower hybrid add-only projection smoke passed");
    }
}
