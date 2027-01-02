package uk.bendiebuildstudios.partygames;

import java.util.List;

/** Pure local-coordinate geometry for virtual aim-and-punch notes. No entity or block raycast. */
final class RideAimPunch {
    static final float SIZE=.60f,RING_HALF_DEPTH=.035f;
    record Point(double x,double y,double z){}
    record Target(RhythmEngine.Visible note,Point center,float depth){}
    private RideAimPunch(){}
    // Same chart times and colors; a deterministic grid puts either color in any position.
    static Point position(long ms,int lane,float z){
        long hash=(ms*0x9E3779B97F4A7C15L)^(ms>>>7);
        int slot=Math.floorMod((int)(hash^(hash>>>32)),9);
        if(lane==1)slot=(slot+4)%9; // separate opposite-color simultaneous notes
        return new Point((slot%3-1)*1.00,(slot/3)*.72-.42,z);
    }
    /** Leading face first touches the far edge of the fixed ring on the exact chart beat. */
    static float frontZ(long note,long time,long lead,float travel,float hitPlane){return hitPlane+RING_HALF_DEPTH+(float)((note-time)*travel/Math.max(1,lead));}
    static Target target(RhythmEngine.Visible n,long time,long lead,float travel,float hitPlane,int perfectWindow){
        float z=frontZ(n.ms(),time,lead,travel,hitPlane)+SIZE*.5f;
        return new Target(n,position(n.ms(),n.lane(),z),Math.max(.12f,2f*travel*perfectWindow/lead));
    }
    static Point intoLocal(double x,double y,double z,float yaw){
        double r=Math.toRadians(yaw),c=Math.cos(r),s=Math.sin(r);
        return new Point(c*x+s*z,y,-s*x+c*z);
    }
    static Point look(float yaw,float pitch,float arenaYaw){
        double p=Math.toRadians(pitch),y=Math.toRadians(yaw);
        return intoLocal(-Math.sin(y)*Math.cos(p),-Math.sin(p),Math.cos(y)*Math.cos(p),arenaYaw);
    }
    static Target select(List<RhythmEngine.Visible> notes,Point eye,Point ray,long time,long lead,float travel,float hitPlane,int perfectWindow,int window){
        Target best=null;
        double first=Double.POSITIVE_INFINITY;
        for(var n:notes){
            // A cube must be on screen and within its original timing judgement window.
            if(Math.abs(n.ms()-time)>window)continue;
            Target target=target(n,time,lead,travel,hitPlane,perfectWindow);
            double distance=intersection(eye,ray,target);
            if(distance<first){first=distance;best=target;}
        }
        return best;
    }
    static double intersection(Point eye,Point dir,Target t){
        Point c=t.center;
        double[] p={eye.x,eye.y,eye.z},d={dir.x,dir.y,dir.z},mid={c.x,c.y,c.z},half={SIZE/2.,SIZE/2.,t.depth/2.};
        double lo=0.01,hi=64;
        for(int axis=0;axis<3;axis++){
            double min=mid[axis]-half[axis],max=mid[axis]+half[axis];
            if(Math.abs(d[axis])<1e-8){if(p[axis]<min||p[axis]>max)return Double.POSITIVE_INFINITY;continue;}
            double a=(min-p[axis])/d[axis],b=(max-p[axis])/d[axis];
            lo=Math.max(lo,Math.min(a,b));hi=Math.min(hi,Math.max(a,b));
            if(lo>hi)return Double.POSITIVE_INFINITY;
        }
        return lo;
    }
}
