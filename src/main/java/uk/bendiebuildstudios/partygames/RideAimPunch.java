package uk.bendiebuildstudios.partygames;

import java.util.List;

/** Pure local-coordinate geometry for virtual aim-and-punch notes. No entity or block raycast. */
final class RideAimPunch {
    static final float SIZE=.60f,RING_HALF_DEPTH=.035f;
    record Point(double x,double y,double z){}
    enum Variant{MOVING,RINGS,GROWING}
    record Target(RhythmEngine.Visible note,Point center,float depth,float size){Target(RhythmEngine.Visible note,Point center,float depth){this(note,center,depth,SIZE);}}
    private RideAimPunch(){}
    // Same chart times and colors; a deterministic grid puts either color in any position.
    static int slot(long ms,int lane){
        long hash=(ms*0x9E3779B97F4A7C15L)^(ms>>>7);
        int slot=Math.floorMod((int)(hash^(hash>>>32)),9);
        return lane==1?(slot+4)%9:slot; // separate opposite-color simultaneous notes
    }
    static Point position(long ms,int lane,float z){
        int slot=slot(ms,lane);
        return new Point((slot%3-1)*1.00,(slot/3)*.72-.42,z);
    }
    static long approachLead(long visualLead){return Math.max(900,Math.min(1800,visualLead/3));}
    /** One unresolved target per grid cell. The earliest stays put until hit or missed. */
    static List<RhythmEngine.Visible> displayNotes(List<RhythmEngine.Visible> notes,long time){
        RhythmEngine.Visible[] slots=new RhythmEngine.Visible[9];
        for(var n:notes){if(n.ms()<time||n.lane()<0||n.lane()>1)continue;int s=slot(n.ms(),n.lane());if(slots[s]==null||n.ms()<slots[s].ms())slots[s]=n;}
        var out=new java.util.ArrayList<RhythmEngine.Visible>(9);
        for(var n:slots)if(n!=null)out.add(n);
        out.sort(java.util.Comparator.comparingLong(RhythmEngine.Visible::ms).thenComparingInt(RhythmEngine.Visible::lane));return out;
    }
    static Point stationaryCenter(long ms,int lane,float hitPlane){return position(ms,lane,hitPlane+RING_HALF_DEPTH+SIZE*.5f);}
    static float approachRadius(long note,long time,long lead){
        double remaining=Math.max(0,Math.min(1,(note-time)/(double)Math.max(1,lead)));
        return SIZE*.5f+.045f+.34f*(float)remaining;
    }
    @FunctionalInterface interface Ring {void segment(float x,float y,float z,float w,float h,float d,int color);}
    /** Thin contracting world-space circle at the fixed target's front face. */
    static void approachRing(Ring out,Point center,long note,long time,long lead,int color){
        float radius=approachRadius(note,time,lead),th=.025f,z=(float)center.z()-SIZE*.5f-.022f;
        for(int i=0;i<24;i++){
            double a=i*Math.PI/12,b=(i+1)*Math.PI/12;
            float x0=(float)(center.x()+Math.cos(a)*radius),y0=(float)(center.y()+Math.sin(a)*radius),
                x1=(float)(center.x()+Math.cos(b)*radius),y1=(float)(center.y()+Math.sin(b)*radius);
            out.segment(Math.min(x0,x1)-th/2,Math.min(y0,y1)-th/2,z,Math.abs(x1-x0)+th,Math.abs(y1-y0)+th,.018f,color);
        }
    }
    /** Leading face first touches the far edge of the fixed ring on the exact chart beat. */
    static float frontZ(long note,long time,long lead,float travel,float hitPlane){return hitPlane+RING_HALF_DEPTH+(float)((note-time)*travel/Math.max(1,lead));}
    /** Original moving Aim & Punch geometry and tolerance are kept intact. */
    static Target target(RhythmEngine.Visible n,long time,long lead,float travel,float hitPlane,int perfectWindow){
        float z=frontZ(n.ms(),time,lead,travel,hitPlane)+SIZE*.5f;
        return new Target(n,position(n.ms(),n.lane(),z),Math.max(.12f,2f*travel*perfectWindow/lead));
    }
    static float growingSize(long note,long time,long lead){
        double remaining=Math.max(0,Math.min(1,(note-time)/(double)Math.max(1,lead))),p=1-remaining;
        return .16f+(SIZE-.16f)*(float)(p*p);
    }
    static Target target(RhythmEngine.Visible n,long time,long lead,float travel,float hitPlane,int perfectWindow,Variant variant){
        if(variant==Variant.MOVING)return target(n,time,lead,travel,hitPlane,perfectWindow);
        float size=variant==Variant.GROWING?growingSize(n.ms(),time,lead):SIZE;
        return new Target(n,stationaryCenter(n.ms(),n.lane(),hitPlane),size,size);
    }
    static Point intoLocal(double x,double y,double z,float yaw){
        double r=Math.toRadians(yaw),c=Math.cos(r),s=Math.sin(r);
        return new Point(c*x+s*z,y,-s*x+c*z);
    }
    static Point look(float yaw,float pitch,float arenaYaw){
        double p=Math.toRadians(pitch),y=Math.toRadians(yaw);
        return intoLocal(-Math.sin(y)*Math.cos(p),-Math.sin(p),Math.cos(y)*Math.cos(p),arenaYaw);
    }
    static Target select(List<RhythmEngine.Visible> notes,Point eye,Point ray,long time,long lead,float travel,float hitPlane,int perfectWindow,int window){return select(notes,eye,ray,time,lead,travel,hitPlane,perfectWindow,window,Variant.MOVING);}
    static Target select(List<RhythmEngine.Visible> notes,Point eye,Point ray,long time,long lead,float travel,float hitPlane,int perfectWindow,int window,Variant variant){
        Target best=null;
        double first=Double.POSITIVE_INFINITY;
        for(var n:variant==Variant.MOVING?notes:displayNotes(notes,time)){
            // Strict Ride's visible list already omits late notes; the early window is unchanged.
            if(Math.abs(n.ms()-time)>window||variant!=Variant.MOVING&&n.ms()<time)continue;
            Target target=target(n,time,lead,travel,hitPlane,perfectWindow,variant);
            double distance=intersection(eye,ray,target);
            if(distance<first){first=distance;best=target;}
        }
        return best;
    }
    static double intersection(Point eye,Point dir,Target t){
        Point c=t.center;
        double[] p={eye.x,eye.y,eye.z},d={dir.x,dir.y,dir.z},mid={c.x,c.y,c.z},half={t.size/2.,t.size/2.,t.depth/2.};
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
