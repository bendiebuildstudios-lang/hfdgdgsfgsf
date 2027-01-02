package uk.bendiebuildstudios.partygames;

import java.nio.file.*;
import java.util.List;

public final class RideCoverMotionSmoke {
    static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);}
    static void exact(double actual,double want,String name){check(Math.abs(actual-want)<1e-7,name);}
    public static void main(String[] args)throws Exception {
        var first=RideCoverMotion.stack(1,0,300,160,200,120);
        var middle=RideCoverMotion.stack(1,.5,300,160,200,120);
        var last=RideCoverMotion.stack(1,1,300,160,200,120);
        for(var s:new RideCoverMotion.Stack[]{first,middle,last}){exact(s.underneath().x(),300,"forward underneath stays fixed");exact(s.underneath().size(),200,"underlying cover stays full size");}
        exact(first.top().x(),460,"incoming starts at right");exact(first.top().size(),120,"incoming starts as neighbor");
        exact(middle.top().x(),380,"incoming overlaps center at midpoint");exact(last.top().x(),300,"next ends on top at center");exact(last.top().size(),200,"next ends at full art");
        var a=RideCoverMotion.stack(-1,0,300,160,200,120);
        var b=RideCoverMotion.stack(-1,.5,300,160,200,120);
        var c=RideCoverMotion.stack(-1,1,300,160,200,120);
        for(var s:new RideCoverMotion.Stack[]{a,b,c}){exact(s.underneath().x(),300,"previous underneath is already fixed center");check(s.underneath().selected(),"previous art selected underneath");}
        exact(a.top().x(),300,"previous peel starts at top center");exact(b.top().x(),380,"reverse top passes same midpoint");exact(c.top().x(),460,"old top peels to right");exact(c.top().size(),120,"old top returns to neighbor size");
        exact(RideCoverMotion.progress(-1),0,"negative time clamped");exact(RideCoverMotion.progress(RideCoverMotion.DURATION_NS*2),1,"finished time clamped");
        check(RideSongGroups.key("bs_1d38a","STAY","The Kid LAROI ft. Justin Bieber").equals(RideSongGroups.key("bs_29464","STAY","The Kid LAROI")),"same song with different artist metadata");
        check(RideSongGroups.key("bs_4324c","Lucid Dreams","Juice WRLD").equals(RideSongGroups.key("bs_101b0","Lucid Dreams","Juice WRLD")),"Lucid Dreams grouped");
        check(!RideSongGroups.key("unrelated","Stay","Another Artist").equals("stay"),"unrelated title not merged");
        Path dir=Files.createTempDirectory("ride-variant-test");Path f=dir.resolve("variants.properties");
        try{
            var prefs=new RideSongGroups.Preferences(f);var both=List.of("bs_1d38a","bs_29464");
            check(prefs.preferred("stay","EASY",both).equals("bs_1d38a"),"stable initial default");
            check(prefs.save("stay","EASY","bs_29464",both),"save exact preferred source");
            check(!prefs.save("stay","EASY","missing",both),"invalid source not saved");
            var again=new RideSongGroups.Preferences(f);
            check(again.preferred("stay","EASY",both).equals("bs_29464"),"saved preference persists");
            check(again.preferred("stay","NORMAL",List.of("bs_29464")).equals("bs_29464"),"unique chart picks actual available raw source");
            check(again.preferred("stay","EXPERT",both).equals("bs_1d38a"),"independent difficulty");
            check(again.preferred("stay","EASY",List.of("bs_1d38a")).equals("bs_1d38a"),"stale preference safely falls back");
        }finally{Files.deleteIfExists(f);Files.deleteIfExists(dir);}
        String path="src/main/java/uk/bendiebuildstudios/partygames/";
        String src=Files.readString(Path.of(path+"PartyRhythmRideScreen.java"));
        check(!src.contains("preview(hovering)")&&!src.contains("preview(focus.id())"),"hover or selected by arrow never previews");
        String swipe=src.substring(src.indexOf("private void swipe("),src.indexOf("private void clickSong("));
        check(swipe.contains("stopPreview()")&&!swipe.contains("previewSong(")&&!swipe.contains("clickSong("),"arrows stop preview without requesting playback");
        String request=src.substring(src.indexOf("private void clickSong("),src.indexOf("private void tickPreview("));
        check(request.contains("previewSelection(actual.id()")&&request.contains("previewTarget=id")&&request.contains("tickPreview()"),"explicit song click starts preview request");
        check(src.contains("()->clickSong(song)")&&src.contains("()->clickSong(focus)"),"actual list and cover click handlers");
        check(src.contains("returnAfterDifficulty?Page.READY:Page.THEMES")&&src.contains("returnAfterDifficulty=true"),"change difficulty returns to ready");
        check(src.contains("PartyRhythmRide.watchVariant(variant.id(),compareDifficulty)")&&src.contains("PartyRhythmRide.chooseSong(id)"),"watch and play exact original source");
        check(src.contains("CHART_COLORS[k]")&&src.contains("chartVariants(song,PartyRhythmRide.Difficulty.values()[k])"),"combined list difficulty availability squares");
        String audio=Files.readString(Path.of(path+"RideLyricCueAudio.java"));
        check(audio.contains("-20f,true,report")&&audio.contains("clip.loop(Clip.LOOP_CONTINUOUSLY)")&&audio.contains("sample*previewGain*fade"),"quiet looping preview without repeating decode");
        System.out.println("Ride stacked cover animation, merged chart preferences, silent arrow and click-only preview routes passed");
    }
}
