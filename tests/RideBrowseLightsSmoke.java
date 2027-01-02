package uk.bendiebuildstudios.partygames;
import java.nio.file.*;
import java.io.*;
import java.util.*;
final class RideBrowseLightsSmoke {
    static void check(boolean b){if(!b)throw new AssertionError();}
    static RhythmEngine.Chart chart(long ms,long duration){return new RhythmEngine.Chart("bs_42277","Test",120,duration,RhythmEngine.Difficulty.NORMAL,List.of(new RhythmEngine.Note(ms,0),new RhythmEngine.Note(ms+1000,1)));}
    static void pure(){
        var gate=new RideBrowsePreviewGate();check(gate.focus("first",0,false));check(!gate.ready(299_000_000L));check(gate.ready(300_000_000L));gate.requested();
        check(!gate.ready(10_000_000_000L));check(!gate.focus("first",11_000_000_000L,false));check(!gate.ready(12_000_000_000L));
        check(gate.focus("second",12_000_000_000L,false));check(!gate.ready(12_200_000_000L));check(gate.focus("third",12_250_000_000L,false));check(!gate.ready(12_500_000_000L));check(gate.ready(12_550_000_000L));gate.requested();gate.clear();check(!gate.ready(99_000_000_000L));
        check(gate.focus("click",99_000_000_000L,true));check(gate.ready(99_000_000_000L));
        var c=chart(1000,10000);var prior=Map.of("normal",c);var lights=Map.of("normal","original");
        check(RideAuthoredLightInheritance.merge("audio",10000,prior,lights,"audio",10000,Map.of("normal",chart(1000,10000)),Map.of(),Set.of(),true).equals(lights));
        check(RideAuthoredLightInheritance.merge("audio",10000,prior,lights,"audio",10000,Map.of("normal",chart(1100,10000)),Map.of(),Set.of(),true).isEmpty());
        check(RideAuthoredLightInheritance.merge("audio",10000,prior,lights,"audio",10000,prior,Map.of(),Set.of(),false).isEmpty());
        check(RideAuthoredLightInheritance.merge("audio",10000,prior,lights,"other",10000,prior,Map.of(),Set.of(),true).isEmpty());
        check(RideAuthoredLightInheritance.merge("audio",10000,prior,lights,"audio",11000,prior,Map.of(),Set.of(),true).isEmpty());
        check(RideAuthoredLightInheritance.merge("audio",10000,prior,lights,"audio",10000,prior,Map.of(),Set.of("normal"),true).isEmpty());
        check(RideAuthoredLightInheritance.merge("audio",10000,prior,lights,"audio",10000,prior,Map.of("normal","new"),Set.of("normal"),true).get("normal").equals("new"));
        check(RideAuthoredLightInheritance.merge("audio",10000,prior,lights,"audio",10000,Map.of("expert",c),Map.of(),Set.of(),true).isEmpty());
    }
    public static void main(String[] args)throws Exception{
        pure();
        Path dir=Path.of(args[0]);check(!RideBundledAssets.matchesRecording("not-known",dir));check(RideBundledAssets.matchesRecording("bs_42277",dir));
        Path f=dir.resolve("bs_42277.ogg");Files.write(f,RideBundledAssets.audio("bs_42277"));check(RideBundledAssets.matchesRecording("bs_42277",dir));
        try(var raf=new RandomAccessFile(f.toFile(),"rw")){int b=raf.read();raf.seek(0);raf.write(b^1);}
        check(!RideBundledAssets.matchesRecording("bs_42277",dir));Files.delete(f);
        System.out.println("Browser debounce and exact-light inheritance smoke passed");
    }
}
