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
 public static void removalMaskSmoke(){
    var builder=new TowerSurveyRemovalMask.Builder();
    builder.add(-17,-64,-16,1);builder.add(-16,-63,-15,2);
    builder.add(29_999_999,319,-29_999_999,1);
    var mask=builder.build(List.of("minecraft:air","minecraft:stone","minecraft:dirt"));
    ck(mask.count()==3&&mask.sections()==3,"sparse world section grouping");
    ck(mask.matches(-17,-64,-16,"minecraft:stone")&&mask.matches(-16,-63,-15,"minecraft:dirt"),"negative coordinates kept");
    ck(mask.matches(29_999_999,319,-29_999_999,"minecraft:stone")&&mask.expected(-17,-63,-16)==null,"world border and nearby noncandidate");
    ck(!mask.matches(-17,-64,-16,"minecraft:dirt"),"later block replacement never hidden");
    var ranges=TowerSurveyRemovalMask.dirtyRanges(Set.of(new TowerSurveyRemovalMask.Section(0,0,0),new TowerSurveyRemovalMask.Section(1,0,0)));
    ck(ranges.size()==9&&ranges.stream().allMatch(r->r.minX()==-1&&r.maxX()==2&&r.minY()==r.maxY()&&r.minZ()==r.maxZ()),"adjacent neighbor sections deduplicated and merged into sparse runs");
    var distant=TowerSurveyRemovalMask.dirtyRanges(Set.of(new TowerSurveyRemovalMask.Section(0,0,0),new TowerSurveyRemovalMask.Section(100,0,0)));
    ck(distant.size()==18&&distant.stream().noneMatch(r->r.minX()<=50&&r.maxX()>=50),"no huge unrelated span invalidated");
    var oversized=new TowerSurveyRemovalMask.Builder();
    for(int i=0;i<=TowerSurveyRemovalMask.MAX_REMOVED;i++)oversized.add(i,1,0,1);
    ck(oversized.build(List.of("minecraft:air","minecraft:stone"))==null,"reject whole over-limit mask, not partial holes");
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
     ck(delta.chunks().stream().mapToInt(c->c.cells().size()).sum()==2,"unchanged/removed/unknown excluded from changed-solid render");
     var removals=delta.removals();
     ck(removals!=null&&removals.count()==1&&removals.sections()==1,"verified sparse removal retained");
     ck("minecraft:dirt".equals(removals.expected(102,50,200))&&removals.matches(102,50,200,"minecraft:dirt"),"matching original world position and material");
     ck(!removals.matches(102,50,200,"minecraft:stone")&&!removals.matches(102,50,200,"minecraft:air"),"real replacement and air never hidden");
     ck(removals.expected(103,51,203)==null&&removals.expected(101,50,200)==null&&removals.expected(100,50,200)==null,"unknown, changed and unchanged positions never removed");
     var unknownCapture=fixture(dir,"unknown-capture.csv.gz",header,newer+"U,102,50,200,3,unloaded\n");
     var unknownDelta=TowerSurveyDelta.compare(baseline,unknownCapture,hash,dim,false);
     ck(unknownDelta.removed()==0&&unknownDelta.unknownColumns()==2&&unknownDelta.removals().count()==0,"unknown captured column cannot become a visual hole");
     try{TowerSurveyDelta.compare(baseline,captured,"b".repeat(64),dim,true);throw new AssertionError("wrong server accepted");}catch(IllegalArgumentException good){}
     try{TowerSurveyDelta.compare(baseline,captured,hash,"minecraft:other",true);throw new AssertionError("wrong dimension accepted");}catch(IllegalArgumentException good){}
     var legacy=fixture(dir,"legacy.csv.gz",plain+columns,old);
     try{TowerSurveyDelta.compare(legacy,captured,hash,dim,false);throw new AssertionError("legacy automatic overlay");}catch(IllegalArgumentException good){}
     var oldLegacy=TowerSurveyDelta.compare(legacy,captured,hash,dim,true);
     ck(oldLegacy.legacy()&&oldLegacy.removals()==null&&oldLegacy.removed()==1,"legacy may show changed solids but cannot hide removals");
     var mismatch=fixture(dir,"mismatch.csv.gz",header.replace("103,52,203","104,52,203"),newer);
     try{TowerSurveyDelta.compare(baseline,mismatch,hash,dim,true);throw new AssertionError("bounds mismatch accepted");}catch(IllegalArgumentException good){}
     removalMaskSmoke();
     System.out.println("Tower changed-solid and verified sparse removal source/bounds/legacy/unknown/matching/range policy smoke passed");
    }finally{try(var paths=Files.walk(dir)){paths.sorted(Comparator.reverseOrder()).forEach(p->{try{Files.deleteIfExists(p);}catch(IOException e){throw new RuntimeException(e);}});}}
 }
}
