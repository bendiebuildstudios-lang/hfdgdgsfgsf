package uk.bendiebuildstudios.partygames;
import java.util.List;

/** Visual hints only; the earliest unresolved note (and its simultaneous partner) guides the player and does not change any note, window, judgement or score. */
final class RideNoteVisual {
    static final float CLASSIC_CENTER=.96f,CLASSIC_SIZE=.42f,CLASSIC_Y=-.33f;
    static final double SCREEN_LANE=.46;
    static final int BOTH_PURPLE=0xffad68f5;
    /** Exact paired timestamps from the immutable chart, never from remaining visible notes. */
    static java.util.Set<Long> pairTimes(List<RhythmEngine.Note> notes){java.util.Map<Long,Integer> lanes=new java.util.HashMap<>();for(var n:notes)if(n.lane()==0||n.lane()==1)lanes.merge(n.ms(),1<<n.lane(),(a,b)->a|b);java.util.Set<Long> pairs=new java.util.HashSet<>();lanes.forEach((ms,mask)->{if(mask==3)pairs.add(ms);});return java.util.Set.copyOf(pairs);}
    private RideNoteVisual(){}
    static long[] nearest(List<RhythmEngine.Visible> notes,long time,int window){
        long[] result={Long.MIN_VALUE,Long.MIN_VALUE};long earliest=Long.MAX_VALUE;
        for(var n:notes)if(n.lane()<2&&n.ms()>=time-window)earliest=Math.min(earliest,n.ms());
        for(var n:notes)if(n.lane()<2&&n.ms()==earliest)result[n.lane()]=earliest;
        return result;
    }
    static double intensity(long note,long time,long lead,int window,boolean next){
        if(next)return 1;
        if(Math.abs(note-time)<=window)return .76;
        double f=1-Math.max(0,Math.min(1,(note-time-window)/(double)Math.max(1,lead-window)));
        return .48+.28*f*f;
    }
    static int tint(int argb,double strength){
        strength=Math.max(0,Math.min(1,strength));
        return (argb&0xff000000)|((int)(((argb>>>16)&255)*strength)<<16)|((int)(((argb>>>8)&255)*strength)<<8)|(int)((argb&255)*strength);
    }
    static float center(int lane){return lane==0?CLASSIC_CENTER:-CLASSIC_CENTER;}
    static int screenSize(int height){return Math.max(14,Math.min(50,(int)(height*.16)));}
    /** Ring flashes at the timestamp, not at the start of the generous scoring window. */
    static boolean beatCue(long note,long time){return time>=note&&time-note<=90;}
    static boolean beatCue(List<RhythmEngine.Visible> notes,int lane,long time){for(var n:notes)if(n.lane()==lane&&beatCue(n.ms(),time))return true;return false;}
    /** Earliest overlap of approaching note outline and the ring on both screen axes. */
    static double screenContactScale(int w,int h){double span=Math.min(w*.45,h*.69)*SCREEN_LANE,dy=h*78/100-h*35/100;int size=screenSize(h),ring=(size+8)/2;double hx=(span-ring-2)/(span+size*.5),hy=(dy-ring-2)/(dy+size*.5);return Math.max(.035,Math.min(1,Math.max(hx,hy)));}
    static double screenContactScale(long note,long time,long lead,int w,int h){double base=screenContactScale(w,h),raw=screenScale(note,time,lead);return .035+(base-.035)*(raw-.035)/.965;}
    static double screenScale(long note,long time,long lead){double d=Math.max(-.11,Math.min(1,(note-time)/(double)Math.max(1,lead))),p=1-d;return .035+.965*p*p;}
}
