package uk.bendiebuildstudios.partygames;
import java.nio.file.*;
import java.util.*;
public final class RideLyricDraftSmoke {
    static void check(boolean result,String what){if(!result)throw new AssertionError(what);}
    public static void main(String[] args)throws Exception{
        var draft=RideLyricDraft.fromTimes("test_song","Test",5000,List.of(1000L,1001L,3000L,1000L,1100L,2300L));
        check(draft.size()==3&&draft.currentTime()==1000&&draft.nextTime()==2300,"near-simultaneous punches deduped and sorted");
        check(draft.edit("User supplied first line")&&draft.cursor()==1&&draft.currentTime()==2300,"edit advances");
        check(draft.next()&&draft.cursor()==2&&draft.prev()&&draft.cursor()==1,"next and previous");
        check(!draft.edit("[00:00.000]bad")&&!draft.edit("bad\nline"),"LRC injection rejected");
        check(draft.skip()&&draft.cursor()==2&&draft.edit("User supplied last line")&&draft.atEnd()&&draft.complete(),"skip and final marker");
        check(draft.prev()&&draft.currentTime()==3000&&draft.go(1)&&draft.currentText().equals("User supplied first line"),"revisit cues");
        check(draft.cues().size()==2&&draft.cues().get(1).ms()==3000,"only user-supplied non-skipped text emitted");
        var dir=Files.createTempDirectory("ride-lyric-draft-smoke");
        try{
            Path chart=dir.resolve("test_song.json"),audio=dir.resolve("test_song.ogg"),old=dir.resolve("test_song.lrc");
            Files.writeString(chart,"user chart");Files.writeString(audio,"user audio");Files.writeString(old,"[00:00.000]old caption");
            try{draft.save(dir,false);throw new AssertionError("Existing LRC overwritten");}catch(FileAlreadyExistsException expected){}
            check(Files.readString(old).contains("old caption"),"default save protects existing file");
            var saved=draft.save(dir,true);check(saved.backup()!=null&&Files.readString(saved.backup()).contains("old caption"),"explicit replace makes backup");
            check(RideLyrics.parse(Files.readString(saved.file())).equals(draft.cues()),"saved LRC round trips exact timing/text");
            check(Files.readString(chart).equals("user chart")&&Files.readString(audio).equals("user audio"),"chart and audio untouched");
            var loaded=RideLyricDraft.fromCues("test_song","Test",5000,RideLyrics.parse(Files.readString(saved.file())));
            check(loaded.size()==2&&loaded.complete(),"load existing captions");
            var incomplete=RideLyricDraft.fromTimes("another","Another",5000,List.of(100L,1000L));incomplete.edit("Only first");
            try{incomplete.save(dir,false);throw new AssertionError("Incomplete draft saved");}catch(java.io.IOException expected){}
            System.out.println("PASS lyric cue conversion, editing/navigation, skipped lines, LRC backup and chart/audio preservation");
        }finally{try(var paths=Files.walk(dir)){paths.sorted(Comparator.reverseOrder()).forEach(p->{try{Files.deleteIfExists(p);}catch(Exception e){throw new RuntimeException(e);}});}}
    }
}
