package uk.bendiebuildstudios.partygames;
import java.util.*;
public final class RhythmRideEffectsSmoke {
    private static int checks;
    private static void check(boolean b){checks++;if(!b)throw new AssertionError("check "+checks);}
    public static void main(String[] args){
        var timeline=RhythmRideEffects.Timeline.from(Arrays.asList(1000L,1000L,1050L,1280L,1600L,4000L,-1L,700000L));
        check(timeline.size()==4);
        check(timeline.pulse(1000)==1);check(timeline.pulse(1280)==1);
        check(timeline.pulse(1600)==1);check(timeline.pulse(2000)==0);
        check(timeline.pulse(960)>0&&timeline.pulse(960)<1);
        check(timeline.pulse(1200)>0&&timeline.pulse(1200)<=1);
        check(timeline.pulse(-1)==0);check(RhythmRideEffects.Timeline.EMPTY.pulse(500)==0);
        for(long t=-3000;t<12000;t+=137){
            var sparks=RhythmRideEffects.sparks(t,31f);
            check(sparks.size()==RhythmRideEffects.MAX_SPARKS);
            check(sparks.equals(RhythmRideEffects.sparks(t,31f)));
            for(var s:sparks)check(Math.abs(s.x())>=1.85f&&Math.abs(s.x())<=3.15f&&s.z()>=.65f&&s.z()<=31.001f&&s.approach()>=0&&s.approach()<1&&s.length()<=1.03f);
        }
        var a=RhythmRideEffects.sparks(0,31f);var b=RhythmRideEffects.sparks(10,31f);
        check(a.stream().anyMatch(s->b.get(a.indexOf(s)).z()<s.z()));
        check((RhythmRideEffects.farLight(0,0)>>>24)==25);
        check((RhythmRideEffects.farLight(1,0)>>>24)==60);
        check((RhythmRideEffects.farLight(1,2)>>>24)==195);
        check(RhythmRideEffects.title(-3001).isEmpty());check(RhythmRideEffects.title(-3000).equals("3"));
        check(RhythmRideEffects.title(-2000).equals("2"));check(RhythmRideEffects.title(-1000).equals("1"));
        check(RhythmRideEffects.title(-1).equals("1"));check(RhythmRideEffects.title(0).equals("GO!"));
        check(RhythmRideEffects.title(699).equals("GO!"));check(RhythmRideEffects.title(700).isEmpty());
        System.out.println("Rhythm Ride visual effects smoke passed: "+checks+" checks.");
    }
}
