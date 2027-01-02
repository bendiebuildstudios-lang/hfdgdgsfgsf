package uk.bendiebuildstudios.partygames;

/** Pure arena-boundary and return-warp validation shared by the two building games. */
final class BuildingArenaRules {
    static final int RETURN_TICKS=60,MEMORY_RETURN_GRACE_TICKS=140;
    private BuildingArenaRules(){}
    static String warpName(String input){
        if(input==null)return "";
        String name=input.strip();
        return name.matches("[A-Za-z0-9_-]{1,48}")?name:"";
    }
    /** Position relative to the lower plot corner. Feet on half-slabs or at a block seam should not false-trigger. */
    static boolean inside(double x,double y,double z,int size){
        return Double.isFinite(x)&&Double.isFinite(y)&&Double.isFinite(z)
            &&x>=-.25&&x<=size+.25&&z>=-.25&&z<=size+.25&&y>=-.60&&y<=size+.25;
    }
    static final int MEMORY_FLIGHT_MARGIN=2, MEMORY_FLIGHT_HEIGHT=4;
    static boolean insideMemoryFlight(double x,double y,double z,int size){
        return Double.isFinite(x)&&Double.isFinite(y)&&Double.isFinite(z)&&x>=-MEMORY_FLIGHT_MARGIN-.25&&x<=size+MEMORY_FLIGHT_MARGIN+.25&&z>=-MEMORY_FLIGHT_MARGIN-.25&&z<=size+MEMORY_FLIGHT_MARGIN+.25&&y>=-.60&&y<=size+MEMORY_FLIGHT_HEIGHT+.25;
    }
    static int outsideTicks(boolean entered,Boolean inside,int previous){
        if(!entered||Boolean.TRUE.equals(inside))return 0;
        if(inside==null)return Math.max(0,Math.min(RETURN_TICKS,previous));
        return Math.min(RETURN_TICKS,Math.max(0,previous)+1);
    }
    static boolean memoryBoundaryActive(boolean building,int returnGrace){return building&&returnGrace<=0;}
    static int memoryOutsideTicks(boolean building,int returnGrace,boolean entered,Boolean inside,int previous){return memoryBoundaryActive(building,returnGrace)?outsideTicks(entered,inside,previous):0;}
    static int secondsLeft(int outsideTicks){return Math.max(0,(RETURN_TICKS-Math.max(0,outsideTicks)+19)/20);}
}
