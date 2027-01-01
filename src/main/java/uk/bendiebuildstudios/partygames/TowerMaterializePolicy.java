package uk.bendiebuildstudios.partygames;
/** Pure bounded region indexing and conservative materialization policy. */
final class TowerMaterializePolicy{
    static final int MAX_WRITES=250_000,MAX_CHECKS_PER_BATCH=16_384,MAX_WRITES_PER_BATCH=128;
    record Region(int x,int y,int z,int X,int Y,int Z){
        Region{if(x<0||y<0||z<0||X<x||Y<y||Z<z||X>4095||Y>4095||Z>4095||(long)(X-x+1)*(Y-y+1)*(Z-z+1)>TowerSurveyModel.MAX_VOLUME)throw new IllegalArgumentException("Invalid materialize region.");}
        int size(){return (X-x+1)*(Y-y+1)*(Z-z+1);}
        int index(int cursor,int modelHeight,int modelDepth){int h=Y-y+1,d=Z-z+1;return ((x+cursor/(h*d))*modelDepth+z+(cursor/h)%d)*modelHeight+y+cursor%h;}
    }
    record VerticalRange(int low,int high){}
    static VerticalRange captureRange(int height,java.util.function.IntPredicate valid){
        if(height<1||height>256)throw new IllegalArgumentException("Invalid capture height.");
        int low=-1,high=-1;for(int y=0;y<height;y++)if(valid.test(y)){if(low<0)low=y;high=y;}
        return low<0?null:new VerticalRange(low,high);
    }
    static boolean safeId(String id){
        if(id==null||!id.startsWith("minecraft:"))return false;
        String n=id.substring(10);
        if(n.contains("command_block")||n.contains("spawner")||n.contains("portal")||n.contains("piston")||n.contains("redstone")||n.contains("pressure_plate")||n.contains("tripwire")||n.contains("button")||n.contains("observer")||n.contains("repeater")||n.contains("comparator")||n.contains("sculk")||n.contains("campfire"))return false;
        return switch(n){
            case "air","cave_air","void_air","tnt","fire","soul_fire","lava","water","powder_snow","cactus","magma_block","sweet_berry_bush","pointed_dripstone","structure_block","structure_void","jigsaw","barrier","light","respawn_anchor","lever","dispenser","dropper","moving_piston","end_gateway"->false;
            default->true;
        };
    }
    private TowerMaterializePolicy(){}
}
