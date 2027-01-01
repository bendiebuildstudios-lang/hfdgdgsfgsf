package uk.bendiebuildstudios.partygames;
import java.nio.file.*;
import java.util.*;
public final class RideLyricMarkersSmoke {
    static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
    public static void main(String[] args)throws Exception{
        var m=new RideLyricMarkers("test_song","A \"title\"","An\\artist",200000);
        check(!m.mark(-1),"countdown clicks ignored");
        check(m.mark(0),"first line at playback start");
        check(!m.mark(0)&&!m.mark(30)&&!m.mark(119),"both buttons share debounce");
        check(m.mark(120)&&m.mark(500)&&!m.mark(499),"strict common monotonic timestamps");
        check(!m.mark(200001)&&m.mark(200000),"duration bounds");
        check(m.values().equals(List.of(0L,120L,500L,200000L)),"exact raw timing values");
        var folder=Files.createTempDirectory("ride-lyrics-smoke");
        try{
            Path chart=folder.resolve("test_song.json"),lrc=folder.resolve("test_song.lrc"),audio=folder.resolve("test_song.ogg");
            Files.writeString(chart,"original chart");Files.writeString(lrc,"original captions");Files.writeString(audio,"user audio");
            var first=m.save(folder);check(first.getFileName().toString().equals("test_song.lyric-timings.json"),"default marker file");
            String data=Files.readString(first);check(data.contains("\"markersMs\": [0, 120, 500, 200000]")&&data.contains("song-playback-start")&&data.contains("A \\\"title\\\"")&&data.contains("An\\\\artist"),"JSON metadata and escaping");
            var second=new RideLyricMarkers("test_song","A title","Artist",200000);second.mark(2000);var another=second.save(folder);
            check(!another.equals(first)&&Files.readString(first).equals(data),"unique subsequent saves preserve previous export");
            check(Files.readString(chart).equals("original chart")&&Files.readString(lrc).equals("original captions")&&Files.readString(audio).equals("user audio"),"no chart, captions or audio overwritten");
            try{new RideLyricMarkers("empty","Empty","",1000).save(folder);throw new AssertionError("empty export accepted");}catch(java.io.IOException expected){}
            System.out.println("PASS lyric marker debounce, exact audio-relative times, unique exports and chart/LRC/audio preservation");
        }finally{try(var paths=Files.walk(folder)){paths.sorted(Comparator.reverseOrder()).forEach(p->{try{Files.deleteIfExists(p);}catch(Exception e){throw new RuntimeException(e);}});}}
    }
}
