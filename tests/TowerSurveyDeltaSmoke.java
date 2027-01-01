package uk.bendiebuildstudios.partygames;
import java.nio.file.*;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.GZIPOutputStream;
public final class TowerSurveyDeltaSmoke{
 static void ck(boolean b,String why){if(!b)throw new AssertionError(why);}
 static TowerSurveyModel fixture(Path dir,String file,String header,String body)throws Exception{
    Path p=dir.resolve(file);try(var out=new GZIPOutputStream(Files.newOutputStream(p))){out.write((header+body).getBytes(StandardCharsets.UTF_8));}
    return TowerSurveyModel.read(p);
 }
 public static void main(String[]args)throws Exception{
    Path dir=Files.createTempDirectory("tower-delta-smoke");
    try{
     String hash=TowerSurveyModel.hashScope("example|minecraft:world"),dim="minecraft:world",d=Base64.getUrlEncoder().withoutPadding().encodeToString(dim.getBytes(StandardCharsets.UTF_8));
     String plain="#TowerBlockSurvey,1\n#bounds,100,50,200,103,52,203\n",columns="kind,x,y,z,length,block\n",header=plain+"#source,"+hash+","+d+"\n"+columns;
     String old="B,100,50,200,1,minecraft:stone\nB,101,50,200,1,minecraft:stone\nB,102,50,200,1,minecraft:dirt\nU,103,50,203,3,unloaded\n";
     String newer="B,100,50,200,1,minecraft:stone\nB,101,50,200,1,minecraft:sandstone\nB,103,51,201,1,minecraft:oak_planks\nB,103,51,203,1,minecraft:gold_block\n";
     var baseline=fixture(dir,"baseline.csv.gz",header,old);var captured=fixture(dir,"captured.csv.gz",header,newer);
     var delta=TowerSurveyDelta.compare(baseline,captured,hash,dim,false);
     ck(delta.added()==1&&delta.changed()==1&&delta.removed()==1&&delta.unknownColumns()==1,"only known added/changed solid cells");
     ck(delta.minX()==100&&delta.minY()==50&&delta.minZ()==200&&!delta.legacy(),"original coords and source");
     ck(delta.chunks().stream().mapToInt(c->c.cells().size()).sum()==2,"unchanged/removed/unknown excluded from render");
     try{TowerSurveyDelta.compare(baseline,captured,"b".repeat(64),dim,true);throw new AssertionError("wrong server accepted");}catch(IllegalArgumentException good){}
     try{TowerSurveyDelta.compare(baseline,captured,hash,"minecraft:other",true);throw new AssertionError("wrong dimension accepted");}catch(IllegalArgumentException good){}
     var legacy=fixture(dir,"legacy.csv.gz",plain+columns,old);
     try{TowerSurveyDelta.compare(legacy,captured,hash,dim,false);throw new AssertionError("legacy automatic overlay");}catch(IllegalArgumentException good){}
     ck(TowerSurveyDelta.compare(legacy,captured,hash,dim,true).legacy(),"explicit legacy allowed with known matching other source");
     var mismatch=fixture(dir,"mismatch.csv.gz",header.replace("103,52,203","104,52,203"),newer);
     try{TowerSurveyDelta.compare(baseline,mismatch,hash,dim,true);throw new AssertionError("bounds mismatch accepted");}catch(IllegalArgumentException good){}
     System.out.println("Tower changed-solid overlay source/bounds/legacy/unknown/removed policy smoke passed");
    }finally{try(var paths=Files.walk(dir)){paths.sorted(Comparator.reverseOrder()).forEach(p->{try{Files.deleteIfExists(p);}catch(IOException e){throw new RuntimeException(e);}});}}
 }
}
