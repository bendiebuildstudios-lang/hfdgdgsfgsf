package uk.bendiebuildstudios.partygames;
import java.util.List;

/** Visual hints only; the earliest unresolved note (and its simultaneous partner) guides the player and does not change any note, window, judgement or score. */
final class RideNoteVisual {
    static final float CLASSIC_CENTER=.96f,CLASSIC_SIZE=.42f,CLASSIC_Y=-.33f;
    static final double SCREEN_LANE=.46;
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
    static double screenScale(long note,long time,long lead){double d=Math.max(-.11,Math.min(1,(note-time)/(double)Math.max(1,lead))),p=1-d;return .035+.965*p*p;}
}
