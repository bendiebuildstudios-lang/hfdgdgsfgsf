package uk.bendiebuildstudios.partygames;

import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;

/** Geometry for the round's local-only visibility mask; never changes entity flags or server state. */
final class ArenaGuestVisibility {
    private static Set<PartyMapEditor.Point> floor=Set.of();
    private ArenaGuestVisibility(){}
    static void setFloor(List<PartyMapEditor.Point> points){
        floor=Set.copyOf(points);
    }
    // Painted arena cells are a floor, not an unbounded vertical column. A few
    // blocks of headroom cover jumps while limiting spill into neighboring rooms.
    static boolean paintedContains(double x,double y,double z){
        int bx=(int)Math.floor(x), by=(int)Math.floor(y), bz=(int)Math.floor(z);
        for(int distance=0;distance<=4;distance++){
            if(floor.contains(new PartyMapEditor.Point(bx,by-distance,bz)))return true;
        }
        return false;
    }
    static boolean hungerContains(BlockPos a,BlockPos b,double x,double y,double z){
        if(a==null||b==null)return false;
        int lowY=Math.min(a.getY(),b.getY()),highY=Math.max(a.getY(),b.getY());
        // The common same-height corner setup defines a floor; actual 3-D
        // boundaries use both saved heights without extending to infinity.
        if(lowY==highY)highY+=4;
        return x>=Math.min(a.getX(),b.getX())&&x<Math.max(a.getX(),b.getX())+1.0
            &&z>=Math.min(a.getZ(),b.getZ())&&z<Math.max(a.getZ(),b.getZ())+1.0
            &&y>=lowY&&y<highY+1.0;
    }
}
