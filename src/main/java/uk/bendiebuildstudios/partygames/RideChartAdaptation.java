package uk.bendiebuildstudios.partygames;
import java.util.*;
/** Thin an already supplied Expert+ chart into a single-click Expert fallback; never move source timestamps. */
final class RideChartAdaptation {
    private RideChartAdaptation(){}
    static List<RhythmEngine.Note> expert(List<RhythmEngine.Note> source) {
        var out=new ArrayList<RhythmEngine.Note>();
        long last=-10000;long[] laneLast={-10000,-10000};int previousLane=-1;
        for(int i=0;i<source.size();){
            long t=source.get(i).ms();boolean[] available={false,false};int end=i;
            while(end<source.size()&&source.get(end).ms()==t){available[source.get(end).lane()]=true;end++;}
            if(t-last>=220){
                int chosen=-1;
                // When an original chord exists, prefer alternating hands rather than adding both at once.
                if(previousLane>=0&&available[1-previousLane]&&t-laneLast[1-previousLane]>=310)chosen=1-previousLane;
                else for(int lane=0;lane<2;lane++)if(available[lane]&&t-laneLast[lane]>=310){chosen=lane;break;}
                if(chosen>=0){out.add(new RhythmEngine.Note(t,chosen));last=t;laneLast[chosen]=t;previousLane=chosen;}
            }
            i=end;
        }
        return List.copyOf(out);
    }
}
