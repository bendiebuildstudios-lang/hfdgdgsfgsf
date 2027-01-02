package uk.bendiebuildstudios.partygames;

import java.nio.file.Files;
import java.nio.file.Path;

/** Guards hit presentation selection routing, including Disney READY and pending controls. */
public final class RideHitStyleUiSmoke{
    public static void main(String[] args)throws Exception{
        String s=Files.readString(Path.of("src/main/java/uk/bendiebuildstudios/partygames/PartyRhythmRideScreen.java"));
        for(String marker:new String[]{"HitPresentation.values()","case CLASSIC","case SABER_STRIKE","case SABER_STRIKE_EXTREME","case PUNCH_GLOVES","case BEAT_SABER","!twoD&&easyChartAvailable()","PartyRhythmRide.currentHitPresentation().title","PartyRhythmRide.selectHitPresentation(style)","case HIT_STYLES->hitStylesPage","styleReturn=page;switchPage(Page.HIT_STYLES)","if(styleReturn==Page.THEMES){renderDimension=dimension;pendingControls=controls;}","boolean fixed=s!=null&&lockedFilm(s.id())"}){
            if(!s.contains(marker))throw new AssertionError(marker);
        }
        // Both entry points route into the same independent selector.
        if(s.split("this::openHitStyles",-1).length!=3)throw new AssertionError("Missing environment or ready entry");
        for(int height=180;height<=1080;height++)for(int width:new int[]{180,255,285,400,640}){
            int cols=width>=400?4:width>=255?3:2,rows=(5+cols-1)/cols,gap=4;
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
        for(String marker:new String[]{"SABER_STRIKE_EXTREME(\"Saber Strike Extreme\")","PUNCH_GLOVES(\"Punch Gloves\")","BEAT_SABER(\"Beat Saber\")","saved.equals(\"DRUM_PAD\")||saved.equals(\"DRUM_HANDS\")","saveHitPresentation(HitPresentation.CLASSIC)","d==Difficulty.EASY&&currentDimension()!=RideScenery.Dimension.TWO_D","return dimension!=RideScenery.Dimension.TWO_D"})if(!core.contains(marker))throw new AssertionError(marker);
        if(s.contains("DRUM_PAD")||s.contains("DRUM_HANDS")||core.contains("HitPresentation.DRUM_PAD")||core.contains("HitPresentation.DRUM_HANDS"))throw new AssertionError("Removed drums still selectable");
        if(!cosmetics.contains("case PUNCH_GLOVES,BEAT_SABER->true")||!cosmetics.contains("hideHeldVisuals()?ItemStack.EMPTY")||!hands.contains("PartyRhythmRideCosmetics.hideNativeHands()"))throw new AssertionError("native hand rendering policies");
        String client=Files.readString(Path.of(path+"PartyGamesClient.java"));
        if(client.split("\"ride_hud\"",-1).length!=2||client.indexOf("\"ride_hud\"")<client.indexOf("\"parade_hud\""))throw new AssertionError("Ride HUD not final single callback");
        if(core.split("endPulse=endMarkerPulse", -1).length!=3||core.contains("if(scenery!=RideScenery.MEGAPARTY){double endPulse"))throw new AssertionError("Music-reactive distant square missing in a scenery");
        if(!core.contains("AIM_RING(\"Osu Aim (3D)\"")||!core.contains("AIM_GROW(\"Grow Aim (3D)\"")||!core.contains("activeControl.aiming()")||!s.contains("controls.next()")||!s.contains("next.help"))throw new AssertionError("Three distinct Easy Aim controls");
        if(!core.contains("!saved.equals(HitPresentation.CLASSIC.name())")||!core.contains("hitPresentation=mode;return true;")||!core.contains("if(game!=null){PartyRhythmRideScreen.noteRideExit();resetHitPresentation();}")||!core.contains("if(!sameRideSong(selectedSong,id))resetHitPresentation()"))throw new AssertionError("Hit presentation must reset only per idle song/run");
        if(!core.contains("if(mc.gui.hud.isHidden())return;")||!core.contains("if(hud.isHidden())hud.toggle();")||!core.contains("statusHud(g,t);")||!core.contains("if(t>=0)timingGuide(g,t);")||core.contains("if(t>=0&&!aimPunch())timingGuide(g,t)"))throw new AssertionError("HUD recovery or guide gate");
    }
}
