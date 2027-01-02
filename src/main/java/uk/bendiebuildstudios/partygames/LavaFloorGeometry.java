package uk.bendiebuildstudios.partygames;

import java.util.*;
/** Pure arena-level and exact visual floor mask geometry; collision/game state
 * never uses the render mask. The saved anchor and green tiles are unchanged. */
final class LavaFloorGeometry {
    static final double FLOOR_TOLERANCE=.65;
    private LavaFloorGeometry(){}
    static boolean floorLevel(double base,double feet){
        if(!Double.isFinite(base)||!Double.isFinite(feet))return false;
        double delta=feet-base;
        return Math.abs(delta)<FLOOR_TOLERANCE||Math.abs(delta-1)<FLOOR_TOLERANCE;
    }
    static boolean contact(double base,double feet,boolean grounded){return grounded||feet<base-FLOOR_TOLERANCE;}
    /** Unsafe visual lava only is one block lower. Safe/bridge/checkpoint
     * holograms remain at their original anchor height. */
    static double visualOffset(boolean safe,boolean maskReady){return !safe&&maskReady?-1d:0d;}
    record Grid(double ox,double y,double oz,int fx,int fz,int width,int length,Set<Integer> safe){
        Grid{safe=Set.copyOf(safe);}
        boolean aligned(){
            return Double.isFinite(ox+y+oz)&&Math.abs(ox-Math.rint(ox))<.01&&Math.abs(oz-Math.rint(oz))<.01&&Math.abs(y-Math.rint(y))<.01
                &&Math.abs(fx)+Math.abs(fz)==1&&LavaRules.validSize(width,length);
        }
        int floorY(){return (int)Math.round(y)-1;}
        int cell(double worldX,double worldZ){
            double x=(worldX-ox)*fz-(worldZ-oz)*fx,z=(worldX-ox)*fx+(worldZ-oz)*fz;
            return LavaRules.at(width,length,(int)Math.floor(x),(int)Math.floor(z));
        }
        boolean hides(int x,int blockY,int z){
            if(!aligned()||blockY!=floorY())return false;
            int c=cell(x+.5,z+.5);
            return c>=0&&!safe.contains(c);
        }
        NightShowHideBounds bounds(){
            if(!aligned())throw new IllegalArgumentException("Lava visual floor mask needs an aligned full-block floor");
            int x=(int)Math.round(ox),z=(int)Math.round(oz),dx=fz*width+fx*length,dz=-fx*width+fz*length;
            return new NightShowHideBounds(Math.min(x,x+dx),floorY(),Math.min(z,z+dz),Math.max(x,x+dx)-1,floorY(),Math.max(z,z+dz)-1);
        }
    }
}
