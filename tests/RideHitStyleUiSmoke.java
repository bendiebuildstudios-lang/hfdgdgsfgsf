package uk.bendiebuildstudios.partygames;

import java.nio.file.Files;
import java.nio.file.Path;

/** Guards hit presentation selection routing, including Disney READY and pending controls. */
public final class RideHitStyleUiSmoke{
    public static void main(String[] args)throws Exception{
        String s=Files.readString(Path.of("src/main/java/uk/bendiebuildstudios/partygames/PartyRhythmRideScreen.java"));
        for(String marker:new String[]{"HitPresentation.values()","case CLASSIC","case SABER_STRIKE","case SABER_STRIKE_EXTREME","case PUNCH_GLOVES","case BEAT_SABER","case DRUM_PAD","case DRUM_HANDS","!PartyRhythmRide.drumControls()&&!twoD&&easyChartAvailable()","PartyRhythmRide.currentHitPresentation().title","PartyRhythmRide.selectHitPresentation(style)","case HIT_STYLES->hitStylesPage","styleReturn=page;switchPage(Page.HIT_STYLES)","if(styleReturn==Page.THEMES){renderDimension=dimension;pendingControls=controls;}","boolean fixed=s!=null&&lockedFilm(s.id())"}){
            if(!s.contains(marker))throw new AssertionError(marker);
        }
        // Both entry points route into the same independent selector.
        if(s.split("this::openHitStyles",-1).length!=3)throw new AssertionError("Missing environment or ready entry");
        for(int height=180;height<=1080;height++)for(int width:new int[]{180,255,285,400,640}){
            int cols=width>=400?4:width>=255?3:2,rows=(7+cols-1)/cols,gap=4;
            int h=Math.max(8,Math.min(86,(height-124-(rows-1)*gap)/rows));
            int end=72+(rows-1)*(h+gap)+h;
            if(end>height-48)throw new AssertionError("Cards overlap DONE at "+height);
            for(boolean fixed:new boolean[]{false,true}){
                int styleY=height-(fixed?119:97);
                if(styleY+19>height-(fixed?97:74))throw new AssertionError("Selector overlaps ready controls");
            }
        }
        String path="src/main/java/uk/bendiebuildstudios/partygames/";
        String core=Files.readString(Path.of(path+"PartyRhythmRide.java")),cosmetics=Files.readString(Path.of(path+"PartyRhythmRideCosmetics.java")),hands=Files.readString(Path.of(path+"mixin/HungerHandMixin.java"));
        for(String marker:new String[]{"SABER_STRIKE_EXTREME(\"Saber Strike Extreme\")","PUNCH_GLOVES(\"Punch Gloves\")","BEAT_SABER(\"Beat Saber\")","DRUM_HANDS(\"Drum Hands\")","return currentHitPresentation()==HitPresentation.DRUM_HANDS","!drumControls()&&d==Difficulty.EASY","!drumControls()&&dimension!=RideScenery.Dimension.TWO_D","HitPresentation.DRUM_PAD||currentHitPresentation()==HitPresentation.DRUM_HANDS"})if(!core.contains(marker))throw new AssertionError(marker);
        if(!cosmetics.contains("case PUNCH_GLOVES,BEAT_SABER,DRUM_HANDS->true")||!cosmetics.contains("hideHeldVisuals()?ItemStack.EMPTY")||!hands.contains("PartyRhythmRideCosmetics.hideNativeHands()"))throw new AssertionError("native hand rendering policies");
    }
}
