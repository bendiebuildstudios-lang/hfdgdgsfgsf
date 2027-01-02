package uk.bendiebuildstudios.partygames;
import java.util.*;
import static uk.bendiebuildstudios.partygames.StoryParadeFinaleTiming.*;
public final class StoryParadeFinaleSmoke {
    private static void need(boolean v,String msg){if(!v)throw new AssertionError(msg);}
    public static void main(String[] args){
        long[] phases={0,DRONES,TONGUE,GAUNTLET,VILLAINS,VENT,PRESS,RUBBLE,RIFT,ROCKETS,VISITORS,GROW,THROW,REWIND,SNAP,END_TEXT,GIANTS,GIANT_THROW,GIANT_RIFT,DURATION_MS};
        for(int i=1;i<phases.length;i++)need(phases[i]>phases[i-1],"strictly ordered finale phases");
        need(castleDamage(PRESS)==0&&castleDamage(RUBBLE)==1&&castleDamage(REWIND)==1&&castleDamage(SNAP)==0,"castle restoration reverses destruction");
        need(storm(0)==0&&storm(RIFT)==1&&storm(SNAP)==0,"gray/rain phase");
        Set<Double> pads=new HashSet<>();for(int i=0;i<7;i++){
            var early=rocket(RIFT,i);var landed=rocket(VISITORS,i);need(early.y()>0&&landed.y()==0,"rocket lands");
            need(pads.add(landed.x()),"seven distinct pads");need(landed.door()==1&&landed.exit()==1,"seven independent open doors and disembarkation");
            for(long t=RIFT;t<VISITORS;t+=50){var a=rocket(t,i);var b=rocket(t+50,i);need(b.y()<=a.y()+.001&&b.door()>=a.door()&&b.exit()>=a.exit(),"continuous rocket approach/open/exit");}
        }
        need(violetRadius(GROW)>violetRadius(VISITORS)&&aliceScale(GROW)==1&&aliceScale(THROW)>6&&aliceScale(SNAP)==1,"bubble problem and Alice growth/reversal");
        need(bubbleThrown(THROW)==0&&bubbleThrown(REWIND)==1,"bubble throw before rewind");
        need(pixie(SNAP)==0&&pixie(END_TEXT)==1,"snap complete before end text");
        need(giantBow(GIANTS+4200)>.99&&giantBow(GIANT_THROW)==0&&giantThrow(GIANT_RIFT)==1&&giantExit(DURATION_MS)==1,"bow before lift and throw/rift");
        System.out.println("Story parade finale: ordered phases, restoration, seven rockets, growth, snap and giant departure passed.");
    }
}
