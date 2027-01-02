package uk.bendiebuildstudios.partygames;
import java.nio.file.*;
import java.util.*;
import java.io.IOException;

/** Verify migration, independent theme slots and bounded atomic persistence. */
public final class RideSaberConfigSmoke {
    static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
    public static void main(String[] args)throws Exception{
        Path dir=Files.createTempDirectory("ride-saber-config-");
        try{
            Path config=dir.resolve("sabers.json");
            Files.writeString(config,"{\"red\":{\"model\":\"legacy-r\",\"name\":\"Red\"},\"blue\":{\"model\":\"legacy-b\",\"name\":\"Blue\"}}");
            RideSaberConfig.State original=RideSaberConfig.load(config);
            check(original.slot(false,0).model().equals("legacy-r")&&original.slot(false,1).model().equals("legacy-b"),"legacy migration");
            check(original.slot(true,0).model().isBlank()&&original.slot(true,1).model().isBlank(),"new defaults");
            var katana=new RideSaberConfig.Slot("nbt64:sample","Held katana");
            var both=original.set(true,-1,katana);
            check(both.slot(false,0).equals(original.slot(false,0))&&both.slot(false,1).equals(original.slot(false,1)),"global slots preserved");
            check(both.slot(true,0).equals(katana)&&both.slot(true,1).equals(katana),"both hands");
            RideSaberConfig.save(config,both);
            check(RideSaberConfig.load(config).equals(both),"persisted exact snapshots");
            var red=new RideSaberConfig.Slot("nbt64:other","Red katana");
            var separate=both.set(true,0,red);
            check(separate.slot(true,0).equals(red)&&separate.slot(true,1).equals(katana),"separate lane");
            var cleared=separate.set(true,-1,RideSaberConfig.EMPTY_SLOT);
            RideSaberConfig.save(config,cleared);
            check(RideSaberConfig.load(config).equals(original),"clear restores theme defaults only");
            try{new RideSaberConfig.Slot("x".repeat(RideSaberConfig.MAX_MODEL+1),"bad");throw new AssertionError("oversized snapshot accepted");}catch(IllegalArgumentException expected){}
            Path invalid=dir.resolve("invalid.json");Files.writeString(invalid,"{");
            try{RideSaberConfig.load(invalid);throw new AssertionError("malformed accepted");}catch(IOException expected){}
            check(Files.readString(invalid).equals("{"),"malformed original altered");
            Files.write(invalid,new byte[RideSaberConfig.MAX_FILE+1]);
            try{RideSaberConfig.load(invalid);throw new AssertionError("oversized accepted");}catch(IOException expected){}
            Path blocked=Files.createDirectory(dir.resolve("blocked"));
            try{RideSaberConfig.save(blocked,both);throw new AssertionError("invalid save accepted");}catch(IOException expected){}
            check(RideSaberConfig.load(config).equals(original),"failed save affected prior config");
            System.out.println("Ride saber configuration: legacy migration, theme isolation, both/one hand, clear, bounds and atomic persistence passed.");
        }finally{try(var files=Files.walk(dir)){for(Path f:files.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(f);}}
    }
}
