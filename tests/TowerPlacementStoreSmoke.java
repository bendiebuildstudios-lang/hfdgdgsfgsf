package uk.bendiebuildstudios.partygames;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
public final class TowerPlacementStoreSmoke {
    static void ck(boolean ok,String label){if(!ok)throw new AssertionError(label);}
    public static void main(String[]args)throws Exception{
        Path dir=Files.createTempDirectory("tower-placement-smoke");
        try{
            Path file=dir.resolve("placements.csv");var entries=TowerPlacementStore.read(file);ck(entries.isEmpty(),"new store");
            String a="a".repeat(64),b="b".repeat(64);
            var one=new TowerPlacementStore.Entry(a,"minecraft:overworld","original.csv.gz",100,-40,200,true);
            var two=new TowerPlacementStore.Entry(b,"minecraft:the_nether","edited-xyz.csv.gz",-130,80,-250,false);
            entries.put(a,one);entries.put(b,two);TowerPlacementStore.write(file,entries);
            var loaded=TowerPlacementStore.read(file);ck(loaded.equals(entries),"exact anchor and file restored separately per world");
            loaded.put(a,one.visibility(false));TowerPlacementStore.write(file,loaded);
            ck(!TowerPlacementStore.read(file).get(a).shown()&&TowerPlacementStore.read(file).get(b).equals(two),"stop persists visibility only");
            loaded.remove(a);TowerPlacementStore.write(file,loaded);
            ck(!TowerPlacementStore.read(file).containsKey(a)&&TowerPlacementStore.read(file).get(b).equals(two),"forget one world");
            try{new TowerPlacementStore.Entry(a,"minecraft:overworld","../x.csv.gz",0,0,0,true);throw new AssertionError("traversal accepted");}catch(IllegalArgumentException ok){}
            try{new TowerPlacementStore.Entry(a,"minecraft:overworld","x.txt",0,0,0,true);throw new AssertionError("wrong extension accepted");}catch(IllegalArgumentException ok){}
            try{new TowerPlacementStore.Entry(a,"minecraft:overworld","x.csv.gz",Integer.MAX_VALUE,0,0,true);throw new AssertionError("bad anchor accepted");}catch(IllegalArgumentException ok){}
            Files.writeString(file,"broken file",StandardCharsets.UTF_8);
            try{TowerPlacementStore.read(file);throw new AssertionError("malformed placement accepted");}catch(java.io.IOException ok){}
            ck(Files.readString(file).equals("broken file"),"corrupt source not changed by read");
            System.out.println("Tower per-world placement roundtrip, visibility, forget and validation smoke passed");
        }finally{try(var paths=Files.walk(dir)){paths.sorted(Comparator.reverseOrder()).forEach(p->{try{Files.deleteIfExists(p);}catch(Exception e){throw new RuntimeException(e);}});}}
    }
}
