package uk.bendiebuildstudios.partygames;

import java.nio.file.Files;
import java.nio.file.Path;

/** Guards hit presentation selection routing, including Disney READY and pending controls. */
public final class RideHitStyleUiSmoke{
    public static void main(String[] args)throws Exception{
        String s=Files.readString(Path.of("src/main/java/uk/bendiebuildstudios/partygames/PartyRhythmRideScreen.java"));
        for(String marker:new String[]{"HitPresentation.CLASSIC","HitPresentation.SABER_STRIKE","HitPresentation.DRUM_PAD","PartyRhythmRide.currentHitPresentation().title","PartyRhythmRide.selectHitPresentation(style)","case HIT_STYLES->hitStylesPage","styleReturn=page;switchPage(Page.HIT_STYLES)","if(styleReturn==Page.THEMES){renderDimension=dimension;pendingControls=controls;}","boolean fixed=s!=null&&lockedFilm(s.id())"}){
            if(!s.contains(marker))throw new AssertionError(marker);
        }
        // Both entry points route into the same independent selector.
        if(s.split("this::openHitStyles",-1).length!=3)throw new AssertionError("Missing environment or ready entry");
        for(int height=180;height<=1080;height++)for(boolean wide:new boolean[]{false,true}){
            int h=wide?Math.max(22,Math.min(94,height-124)):Math.max(15,Math.min(48,(height-122)/3-2));
            int end=wide?72+h:72+2*(h+2)+h;
            if(end>height-48)throw new AssertionError("Cards overlap DONE at "+height);
            for(boolean fixed:new boolean[]{false,true}){
                int styleY=height-(fixed?119:97);
                if(styleY+19>height-(fixed?97:74))throw new AssertionError("Selector overlaps ready controls");
            }
        }
    }
}
