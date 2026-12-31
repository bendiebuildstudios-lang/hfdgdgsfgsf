package uk.bendiebuildstudios.partygames;

import java.util.Set;

/** Shared elapsed-time cues; silence rather than a late replay or a duplicate after clock correction. */
final class ParadeAudioTiming {
    static final long CUE_WINDOW_MS=900;
    private ParadeAudioTiming(){}
    static long flightTime(double entranceDistance,double mainLength,double speed){
        if(speed<=0)return Long.MAX_VALUE/4;
        return (long)Math.ceil((entranceDistance+mainLength*.50)/speed*1000d);
    }
    static boolean consume(long elapsed,long scheduled,Set<String> consumed,String key){
        if(elapsed<scheduled||!consumed.add(key))return false;
        return elapsed-scheduled<=CUE_WINDOW_MS;
    }
    private static double smooth(double t){t=Math.max(0,Math.min(1,t));return t*t*(3-2*t);}
    /** Crossfade on the opening and closing sections of the astronaut's appearance. */
    static double buzzMix(double progress,double durationSeconds){
        if(progress<=.23||progress>=.67||durationSeconds<=0)return 0;
        double in=Math.min(.12,2.5/durationSeconds);
        double out=Math.min(.10,2.5/durationSeconds);
        return Math.min(smooth((progress-.23)/in),smooth((.67-progress)/out));
    }
}
