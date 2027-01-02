package uk.bendiebuildstudios.partygames;
import java.util.*;

/** Whole-section overlay selection. The anchor only changes on a section crossing,
 * so tiny view movements cannot make one arm/head cell compete with another. */
final class TowerSurveyMeshPlan {
    static final int MAX_FRAME_QUADS=96_000,MAX_CACHE_QUADS=240_000,MAX_CHUNK_QUADS=32_768,MAX_BUILD_CELLS=4096,MAX_BUILD_CHUNKS=4;
    static int anchor(double coordinate){return Math.floorDiv((int)Math.floor(coordinate),16)*16+8;}
    static int estimate(TowerSurveyDelta.Chunk chunk,List<String> palette){
        int total=0;
        for(var cell:chunk.cells()){
            boolean partial=TowerSurveyStateKey.partial(palette.get(cell.material()));
            total+=partial?18:Math.max(1,Integer.bitCount(cell.mask()));
        }
        return Math.max(1,total);
    }
    record Selection(List<TowerSurveyDelta.Chunk> chunks,boolean limited,int quads){}
    static Selection select(List<TowerSurveyDelta.Chunk> chunks,double cx,double cy,double cz,double radiusSquared,java.util.function.ToIntFunction<TowerSurveyDelta.Chunk> cost){
        var ordered=TowerSurveyOverlayOrder.chunks(chunks,anchor(cx),anchor(cy),anchor(cz),radiusSquared);
        var result=new ArrayList<TowerSurveyDelta.Chunk>();int total=0;boolean limited=false;
        for(var chunk:ordered){int q=Math.max(1,cost.applyAsInt(chunk));if(q>MAX_CHUNK_QUADS)q=MAX_CHUNK_QUADS;
            if(total+q>MAX_FRAME_QUADS){limited=true;break;}
            result.add(chunk);total+=q;
        }
        return new Selection(List.copyOf(result),limited,total);
    }
    private TowerSurveyMeshPlan(){}
}
