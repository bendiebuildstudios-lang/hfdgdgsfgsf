package uk.bendiebuildstudios.partygames;

import java.nio.file.*;

public final class RideBrowserOriginSmoke {
    static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    public static void main(String[] args)throws Exception{
        Object world=new Object(),other=new Object();
        var pending=RideBrowserOrigin.pending(RideBrowserOrigin.Layout.STACK,true,"bs_11505","immortals",7,false);
        check(RideBrowserOrigin.bind(null,"bs_11505",world)==null,"command launch without browser origin stays ordinary");
        check(RideBrowserOrigin.bind(pending,"bs_6307",world)==null,"different exact chart cannot inherit stale Disney origin");
        check(RideBrowserOrigin.bind(pending,"bs_11505",null)==null,"no world means no active origin");
        var active=RideBrowserOrigin.bind(pending,"bs_11505",world);
        check(active!=null&&active.disney()&&active.layout()==RideBrowserOrigin.Layout.STACK,"Disney stack remembered");
        check(active.songId().equals("bs_11505")&&active.query().equals("immortals")&&active.scroll()==7&&!active.shared(),"group variant and browse position retained");
        check(active.validIn(world)&&!active.validIn(other)&&!active.validIn(null),"cross-world origin not reused");
        var ordinary=RideBrowserOrigin.bind(RideBrowserOrigin.pending(RideBrowserOrigin.Layout.COVERS,false,"bs_45826","",0,true),"bs_45826",world);
        check(ordinary!=null&&!ordinary.disney()&&ordinary.layout()==RideBrowserOrigin.Layout.COVERS&&ordinary.shared(),"ordinary party cover browser preserved without Disney filter");
        String base="src/main/java/uk/bendiebuildstudios/partygames/";
        String ui=Files.readString(Path.of(base+"PartyRhythmRideScreen.java"));
        check(ui.contains("this::launchWithOrigin")&&ui.contains("RideBrowserOrigin.bind(pendingOrigin,id")&&ui.contains("this::stopToBrowser"),"actual Ready and STOP buttons use origin lifecycle");
        check(ui.contains("browserPage=p")&&ui.contains("this::backToBrowser")&&ui.contains("origin.validIn(mc.level)"),"back preserves layout, stale world rejected");
        check(ui.contains("if(!active){lastOrigin=null;pendingOrigin=null;}")&&ui.contains("if(!active&&!origin.songId().isBlank())PartyRhythmRide.chooseSong"),"origin consumed only on idle return; active track untouched");
        check(ui.contains("PartyRideInvites.offeredSong()==null")&&ui.contains("reopenComparison()"),"canceled party offer not inherited, comparison still separate");
        String ride=Files.readString(Path.of(base+"PartyRhythmRide.java"));
        check(ride.contains("PartyRhythmRideScreen.noteRideInstall(s.id())")&&ride.contains("PartyRhythmRideScreen.noteRideExit()")&&ride.contains("PartyRhythmRideScreen.openLastBrowse()"),"core install/stop/open wired");
        String escape=Files.readString(Path.of(base+"RideEscapeMenu.java"));
        check(escape.contains("PartyRhythmRideScreen.openLastBrowse()")&&!escape.contains("PartyRhythmRide.stop"),"Escape opens live menu without stopping");
        System.out.println("Ride browser origin, exact chart/world binding, back/stop/finish/Escape routing passed");
    }
}
