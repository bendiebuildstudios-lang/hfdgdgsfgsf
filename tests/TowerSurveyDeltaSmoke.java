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
 public static void orderSmoke(){
    var near=new TowerSurveyDelta.Chunk(0,0,0,List.of(new TowerSurveyDelta.Cell(15,1,1,1,63),new TowerSurveyDelta.Cell(1,1,1,1,63)));
    var middle=new TowerSurveyDelta.Chunk(1,0,0,List.of(new TowerSurveyDelta.Cell(16,1,1,1,63)));
    var far=new TowerSurveyDelta.Chunk(10,0,0,List.of(new TowerSurveyDelta.Cell(160,1,1,1,63)));
    var order=TowerSurveyOverlayOrder.chunks(List.of(far,middle,near),2.5,2.5,2.5,40*40);
    ck(order.equals(List.of(near,middle)),"nearest complete chunks first, far outside radius excluded");
    ck(TowerSurveyOverlayOrder.nearestCells(near.cells(),0,0,0).get(0).x()==1,"partial chunk nearest cell first");
    ck(TowerSurveyOverlayOrder.visibleMask(new TowerSurveyDelta.Cell(0,0,0,1,63),-1,-1,-1)==(1|4|16),"exact camera-facing faces");
    ck(TowerSurveyOverlayOrder.visibleMask(new TowerSurveyDelta.Cell(0,0,0,1,63),2,2,2)==(2|8|32),"opposite camera-facing faces");
    ck(TowerSurveyOverlayOrder.chunkDistance(middle,15.9,1,1)<1&&TowerSurveyOverlayOrder.chunkFarthest(near,15.9,1,1)>64,"distance bands include nearby cells across boundaries");
 }
 public static void scopedSmoke()throws Exception{
    var ctor=TowerSurveyModel.class.getDeclaredConstructors()[0];ctor.setAccessible(true);
    var source=new TowerSurveyModel.Source("a".repeat(64),"minecraft:world");
    var palette=List.of("minecraft:air","minecraft:stone");
    int size=40,height=2;int[] old=new int[size*size*height],now=new int[old.length];var unknown=new BitSet(size*size);unknown.set(1*size+1);
    Arrays.fill(old,1);now[(2*size+2)*height]=1;
    var a=(TowerSurveyModel)ctor.newInstance(-20,0,-20,size,height,size,null,source,palette,old,new BitSet());
    var b=(TowerSurveyModel)ctor.newInstance(-20,0,-20,size,height,size,null,source,palette,now,unknown);
    var mask=TowerSurveyDelta.scopedRemovals(a,b,"a".repeat(64),"minecraft:world",-18,0,-18,8);
    ck(mask.count()==11*11*2-3,"fixed cube includes only known solid-to-air positions");
    ck(mask.expected(-18,0,-18)==null&&mask.expected(-19,0,-19)==null&&mask.matches(-10,1,-10,"minecraft:stone"),"changed solid and unknown ignored; exact scoped edge included");
    ck(mask.expected(-9,0,-10)==null,"outside fixed cube never hidden");
    try{TowerSurveyDelta.scopedRemovals(a,b,"b".repeat(64),"minecraft:world",-18,0,-18,8);throw new AssertionError("wrong server accepted");}catch(IllegalArgumentException good){}
 }
 public static void stateSmoke()throws Exception{
    String stair="minecraft:oak_stairs[facing=north;half=bottom;shape=straight;waterlogged=false]";
    String turned="minecraft:oak_stairs[facing=south;half=bottom;shape=straight;waterlogged=false]";
    ck(TowerSurveyStateKey.normalize("minecraft:oak_stairs[shape=straight;facing=north;waterlogged=false;half=bottom]").equals(stair),"canonical stable state properties");
    ck(TowerSurveyStateKey.normalize("minecraft:oak_stairs[facing=north,facing=south]")==null&&TowerSurveyStateKey.normalize("minecraft:oak_stairs[facing=north;facing=south]")==null,"reject CSV delimiter and duplicate property");
    ck(TowerSurveyStateKey.sameForComparison("minecraft:oak_stairs",stair)&&!TowerSurveyStateKey.sameForComparison(stair,turned),"old IDs unknown, exact states compare");
    ck(TowerSurveyStateKey.partial("minecraft:red_carpet")&&TowerSurveyStateKey.partial("minecraft:oak_trapdoor")&&!TowerSurveyStateKey.partial("minecraft:stone"),"native partial selection");
    var ctor=TowerSurveyModel.class.getDeclaredConstructors()[0];ctor.setAccessible(true);
    var source=new TowerSurveyModel.Source("a".repeat(64),"minecraft:world");var palette=List.of("minecraft:air","minecraft:oak_stairs",stair,turned,"minecraft:red_carpet","minecraft:stone");
    int[] old=new int[27],now=new int[27];Arrays.fill(now,5);
    old[0]=1;now[0]=2;old[1]=2;now[1]=3;now[13]=4;
    var a=(TowerSurveyModel)ctor.newInstance(0,0,0,3,3,3,null,source,palette,old,new BitSet());
    var b=(TowerSurveyModel)ctor.newInstance(0,0,0,3,3,3,null,source,palette,now,new BitSet());
    var delta=TowerSurveyDelta.compare(a,b,"a".repeat(64),"minecraft:world",false);
    ck(delta.changed()==1&&delta.added()==25,"ID-only same block not false changed, exact state difference retained");
    ck(delta.chunks().stream().flatMap(c->c.cells().stream()).anyMatch(c->c.material()==4&&c.mask()==63),"fully surrounded carpet retained as native shape");
    ck(delta.chunks().stream().flatMap(c->c.cells().stream()).anyMatch(c->c.material()==5&&c.x()==1&&c.y()==0&&c.z()==1&&(c.mask()&8)!=0),"neighbor full cube has exposed top beside partial");
 }
 public static void grassSmoke()throws Exception{
    var ctor=TowerSurveyModel.class.getDeclaredConstructors()[0];ctor.setAccessible(true);
    var source=new TowerSurveyModel.Source("a".repeat(64),"minecraft:world");
    var palette=List.of("minecraft:air","minecraft:stone","minecraft:grass_block","minecraft:oak_stairs","minecraft:green_carpet");
    int[] old={1,2,2,0,0},now={2,0,3,2,4};
    var a=(TowerSurveyModel)ctor.newInstance(0,0,0,5,1,1,null,source,palette,old,new BitSet());
    var b=(TowerSurveyModel)ctor.newInstance(0,0,0,5,1,1,null,source,palette,now,new BitSet());
    var delta=TowerSurveyDelta.compare(a,b,"a".repeat(64),"minecraft:world",false);
    ck(delta.changed()==1&&delta.added()==1&&delta.removed()==0,"flatland grass skipped, grass-to-chair and green carpet retained");
    ck(delta.removals().count()==0&&TowerSurveyDelta.scopedRemovals(a,b,"a".repeat(64),"minecraft:world",2,0,0,8).count()==0,"baseline grass not hidden by global or scoped removal");
 }
 public static void projectionSourceSmoke()throws Exception{
    var ctor=TowerSurveyModel.class.getDeclaredConstructors()[0];ctor.setAccessible(true);
    var source=new TowerSurveyModel.Source("a".repeat(64),"minecraft:world");
    var palette=List.of("minecraft:air","minecraft:stone","minecraft:grass_block","minecraft:oak_stairs[facing=north;half=bottom;shape=straight;waterlogged=false]","minecraft:oak_leaves");
    int[] old={1,0,1,2,1,1,0,0},now={0,3,2,0,0,4,0,0};var unknown=new BitSet();unknown.set(4);
    var a=(TowerSurveyModel)ctor.newInstance(-4,10,20,8,1,1,null,source,palette,old,new BitSet());
    var b=(TowerSurveyModel)ctor.newInstance(-4,10,20,8,1,1,null,source,palette,now,unknown);
    var edit=TowerSurveyProjectionSource.create(a,b);
    ck(edit.matches("a".repeat(64),"minecraft:world",-4,10,20,3,10,20)&&!edit.matches("b".repeat(64),"minecraft:world",-4,10,20,3,10,20)&&!edit.matches("a".repeat(64),"minecraft:world",-5,10,20,3,10,20),"only matching source and original contained bounds bind");
    ck(edit.surface(-4,10,20)==TowerSurveyProjectionSource.AIR&&edit.surface(-3,10,20)==TowerSurveyProjectionSource.SOLID,"removed foreground becomes air and added surface becomes next ray hit");
    ck(edit.token(-3,10,20).equals(palette.get(3)),"exact edited stair state retained");
    ck(edit.surface(-2,10,20)==TowerSurveyProjectionSource.LIVE&&edit.surface(-1,10,20)==TowerSurveyProjectionSource.LIVE,"ignored grass edits remain live geometry");
    ck(edit.surface(0,10,20)==TowerSurveyProjectionSource.UNKNOWN&&edit.surface(1,10,20)==TowerSurveyProjectionSource.AIR,"unknown column is not air or solid; leaves never projected");
    ck(edit.surface(4,10,20)==TowerSurveyProjectionSource.LIVE,"outside survey remains live");
    int hit=Integer.MIN_VALUE;for(int x=-4;x<=3;x++){int q=edit.surface(x,10,20);if(q==TowerSurveyProjectionSource.UNKNOWN)break;if(q==TowerSurveyProjectionSource.SOLID){hit=x;break;}}
    ck(hit==-3,"conforming ray walks past removed former first hit to new edit");
 }
 public static void meshPlanSmoke(){
    var palette=List.of("minecraft:air","minecraft:red_wool");var chunks=new ArrayList<TowerSurveyDelta.Chunk>();
    for(int x=0;x<10;x++)for(int z=0;z<10;z++){
        var cells=new ArrayList<TowerSurveyDelta.Cell>();
        for(int n=0;n<400;n++)cells.add(new TowerSurveyDelta.Cell(x*16+n%16,n/256,z*16+(n/16)%16,1,1|4|16));
        chunks.add(new TowerSurveyDelta.Chunk(x,0,z,List.copyOf(cells)));
    }
    Collections.reverse(chunks);
    var a=TowerSurveyMeshPlan.select(chunks,2,2,2,384*384,c->TowerSurveyMeshPlan.estimate(c,palette));
    var b=TowerSurveyMeshPlan.select(chunks,14,14,14,384*384,c->TowerSurveyMeshPlan.estimate(c,palette));
    ck(a.chunks().equals(b.chunks()),"camera movement within section keeps entire selection stable");
    ck(a.limited()&&a.quads()<=TowerSurveyMeshPlan.MAX_FRAME_QUADS&&a.chunks().stream().mapToInt(c->c.cells().size()).sum()>2048,"whole-section mesh covers far more than old 2048 model cap");
    ck(a.chunks().get(0).cx()==0&&a.chunks().get(0).cz()==0,"nearest section first even if input reversed");
    ck(a.chunks().stream().allMatch(c->c.cells().size()==400),"no partial section truncation");
 }
 public static void refreshQueueSmoke(){
    var q=new TowerSurveyRefreshQueue();
    var near=new TowerSurveyRemovalMask.Range(0,0,0,2,0,0);
    var far=new TowerSurveyRemovalMask.Range(40,0,40,42,0,40);
    q.add(List.of(far,near),0,0);
    ck(q.ready(0,0,0,0,1).equals(List.of(near)),"prioritize visible nearby meshes");
    q.done(near,0);
    var column=TowerSurveyRefreshQueue.column(List.of(far,near),1,0);
    ck(column.equals(List.of(new TowerSurveyRemovalMask.Range(1,0,0,1,0,0))),"newly loaded chunk refresh stays inside known affected range");
    q.add(column,1,5);
    ck(q.ready(1,0,0,0,1).equals(List.of(far)),"new chunk never resets full refresh queue");
    q.done(far,1);
    ck(q.ready(6,0,0,0,1).equals(column),"delayed affected column refresh");
    q.done(column.get(0),6);
    ck(q.ready(20,0,0,0,1).equals(List.of(near)),"prior completed range retains second pass");
    q.done(near,20);q.done(far,21);q.done(column.get(0),26);
    ck(q.empty(),"all two-pass refresh work completes");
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
     var stateFile=fixture(dir,"state.csv.gz",header.replace("#TowerBlockSurvey,1","#TowerBlockSurvey,2"),"B,100,50,200,1,minecraft:oak_stairs[shape=straight;facing=north;half=bottom;waterlogged=false]\n");
     ck(stateFile.palette.contains("minecraft:oak_stairs[facing=north;half=bottom;shape=straight;waterlogged=false]"),"v2 state row canonicalized");
     Path stateRoundtrip=dir.resolve("state-roundtrip.csv.gz");TowerSurveyModel.write(stateFile.snapshot(),stateRoundtrip);
     ck(TowerSurveyModel.read(stateRoundtrip).palette.equals(stateFile.palette),"v2 state export/read round trip");
     removalMaskSmoke();orderSmoke();scopedSmoke();stateSmoke();grassSmoke();projectionSourceSmoke();meshPlanSmoke();refreshQueueSmoke();
     System.out.println("Tower changed-solid and verified sparse removal source/bounds/legacy/unknown/matching/range policy smoke passed");
    }finally{try(var paths=Files.walk(dir)){paths.sorted(Comparator.reverseOrder()).forEach(p->{try{Files.deleteIfExists(p);}catch(IOException e){throw new RuntimeException(e);}});}}
 }
}
