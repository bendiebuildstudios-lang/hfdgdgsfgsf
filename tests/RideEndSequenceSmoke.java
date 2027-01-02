package uk.bendiebuildstudios.partygames;

import java.nio.file.Files;
import java.nio.file.Path;

/** Deterministic render-only finale storyboard and timing smoke. */
public final class RideEndSequenceSmoke {
    static void need(boolean v,String label){if(!v)throw new AssertionError(label);}
    public static void main(String[]args)throws Exception{
        for(String theme:new String[]{"VOLCANO","UFO","IMMERSIVE","CANDYLAND","HAUNTED","UNDERWATER","MINESHAFT"}){
            need(RideEndSequence.duration(theme)==2400,"theme duration "+theme);
            need(!RideEndSequence.active(theme,-1)&&RideEndSequence.active(theme,0)&&RideEndSequence.active(theme,2399)&&!RideEndSequence.active(theme,2400),"endpoints");
            int peak=0,last=0;
            for(long ms=0;ms<=2400;ms+=20){
                int alpha=RideEndSequence.overlayColor(theme,ms)>>>24;
                need(Math.abs(alpha-last)<=14,"smooth fade "+theme+" @ "+ms);
                if(ms<=1790)need(alpha>=last,"rise");if(ms>=1810)need(alpha<=last,"decay");
                last=alpha;peak=Math.max(alpha,peak);
                final int[] count={0,0};RideEndSequence.drawHud(theme,(x,y,w,h,c)->{need(x>=0&&y>=0&&x+w<=320&&y+h<=180&&w>0&&h>0,"screen bounds");need(++count[0]<=800,"HUD budget");},320,180,true,ms);
                RideEndSequence.draw3D(theme,(x,y,z,w,h,d,c)->{need(Float.isFinite(x+y+z+w+h+d)&&w>0&&h>0&&d>0,"finite world geometry");need(++count[1]<=100,"world budget");},ms);
                if(ms<0||ms>=2400)need(count[0]==0&&count[1]==0,"no stale draws");
            }
            need(last==0&&peak>=200,"clear then cover then clear");
            if(!theme.equals("IMMERSIVE")){int[] draws={0};RideEndSequence.draw3D(theme,(x,y,z,w,h,d,c)->draws[0]++,1200);need(draws[0]>0,"world finale absent "+theme);}
        }
        need(RideEndSequence.duration("WORLD")==0&&!RideEndSequence.active("DISNEY_CARS",100),"existing fireworks themes");
        String source=Files.readString(Path.of("src/main/java/uk/bendiebuildstudios/partygames/PartyRhythmRide.java"));
        need(source.contains("RideEndSequence.drawHud(")&&source.contains("RideEndSequence.draw3D(")&&source.contains("RideEndSequence.duration("),"real game entry hooks");
        System.out.println("Ride finales: seven themes, deterministic timing/alpha, bounded geometry, generic fallback and source lifecycle hooks verified.");
    }
}
