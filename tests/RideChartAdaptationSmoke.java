package uk.bendiebuildstudios.partygames;
import java.util.*;
final class RideChartAdaptationSmoke {
    public static void main(String[] args){
        var a=new ArrayList<RhythmEngine.Note>();for(int i=0;i<30;i++){a.add(new RhythmEngine.Note(1000+i*80L,i%2));if(i%5==0)a.add(new RhythmEngine.Note(1000+i*80L,1-i%2));}
        var exact=List.copyOf(a);var b=RideChartAdaptation.expert(a);
        if(b.isEmpty()||b.size()>=a.size()||!a.equals(exact)||!a.containsAll(b))throw new AssertionError("Source or timing changed");
        long last=-10000;long[] lanes={-10000,-10000};for(var n:b){if(n.ms()-last<220||n.ms()-lanes[n.lane()]<310)throw new AssertionError("Adapted chart still too dense");last=n.ms();lanes[n.lane()]=last;}
        if(!b.equals(RideChartAdaptation.expert(a)))throw new AssertionError("Non-deterministic adaptation");
        System.out.println("Expert fallback preserves original notes and thins rapid bursts.");
    }
}
