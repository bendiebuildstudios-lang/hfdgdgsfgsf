package uk.bendiebuildstudios.partygames;
import java.util.*;
public final class TowerSideProjectionSmoke {
    static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
    public static void main(String[] args){
        check(TowerSideProjection.upperRegion(28*144+48,144,108),"upper exposed column eligible");
        check(!TowerSideProjection.upperRegion(60*144+48,144,108),"lower region excluded");
        check(!TowerSideProjection.upperRegion(10*144+90,144,108),"far-right unrelated region excluded");
        check(TowerSideProjection.material("minecraft:stripped_oak_wood")&&!TowerSideProjection.material("minecraft:oak_fence"),"structural filter");
        var groups=List.of(List.of(1,2,3),List.of(4,5),List.of(6));
        var one=TowerSideProjection.choose(groups,3);check(one.selected().equals(List.of(1,4,6))&&one.missedFaces()==0&&one.missedPatches()==3,"one tile per chosen face before detail");
        var two=TowerSideProjection.choose(groups,4);check(two.selected().equals(List.of(1,4,6,2))&&two.missedPatches()==2,"fair extra patches");
        check(TowerSideProjection.choose(groups,1).missedFaces()==2,"reports omitted faces");
        check(TowerSideProjection.choose(groups,0).missedPatches()==6,"zero capacity never reclaims existing tiles");
        int limit=TowerSideProjection.totalLimit(36000,36864);check(limit==36864,"separate upper coverage reserve fits detail atlas");
        var actual=new ArrayList<List<Integer>>();for(int i=0;i<382;i++)actual.add(i<10?List.of(i,i+382):List.of(i));
        var recovered=TowerSideProjection.choose(actual,limit-36000);
        check(recovered.missedFaces()==0&&recovered.missedPatches()==0&&recovered.selected().size()==392,"all 382 observed faces/392 patches fit with full original markers");
        System.out.println("Tower upper sideview region and append budget smoke passed");
    }
}
