package uk.bendiebuildstudios.partygames;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.Arrays;
import java.util.zip.GZIPOutputStream;

public final class TowerSurveyModelSmoke {
    static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    static Path fixture(Path root,String name,String text)throws IOException{
        Path p=root.resolve(name);try(var out=new GZIPOutputStream(Files.newOutputStream(p))){out.write(text.getBytes(StandardCharsets.UTF_8));}return p;
    }
    static void reject(Path file)throws IOException{try{TowerSurveyModel.read(file);throw new AssertionError("Malformed survey accepted");}catch(IOException expected){}}
    public static void main(String[] args)throws Exception{
        Path root=Files.createTempDirectory("tower-survey-smoke");
        try{
            String head="#TowerBlockSurvey,1\n#bounds,100,40,200,103,44,203\n#observer,96.000,43.000,193.000,0.000,0.000\nkind,x,y,z,length,block\n";
            Path source=fixture(root,"original.csv.gz",head+"B,100,40,200,3,minecraft:oak_log\nB,101,41,200,1,minecraft:oak_leaves\nU,103,40,203,5,unloaded\n#summary,4,2,1\n");
            byte[] original=Files.readAllBytes(source);
            var m=TowerSurveyModel.read(source);
            check(m.solid()==4&&m.unknownColumns()==1&&m.minX==100&&m.minY==40&&m.minZ==200&&m.width==4&&m.height==5&&m.depth==4,"original dimensions/solid/unknown columns");
            check(m.observer.x()==96&&m.observer.z()==193,"observer metadata");
            var world=m.worldView(100,40,200);
            check(world.originalAnchor()&&world.unchanged(),"original world anchor/revision");
            var pick=world.ray(-100,41.5,200.5,1,0,0,256);
            check(pick!=null&&pick.x()==100&&pick.y()==41&&pick.z()==200,"256 block world-coordinate ray");
            check(world.ray(-100,41.5,200.5,1,0,0,128)==null,"bounded ray reach");
            check(world.sample(103,43,203)==-1&&world.sample(104,43,203)==-1&&world.sample(100,44,200)==0,"unknown/outside cells distinguished from known air");
            check(world.sample(101,41,200)==1&&world.surfaceSample(101,41,200)==0,"wrapped facade ignores leaves, raw solid pick retains them");
            var bounds=world.retainedBounds();
            check(bounds.min().equals(new TowerSurveyModel.Cell(100,40,200))&&bounds.max().equals(new TowerSurveyModel.Cell(101,42,200)),"retained-solid bounds exclude empty/unknown");
            var relative=m.worldView(-200,80,70);
            check(!relative.originalAnchor()&&relative.ray(-203,81.5,70.5,1,0,0,256).equals(new TowerSurveyModel.Cell(-200,81,70)),"translated negative-coordinate pick maps to hologram");
            check(relative.sample(-197,84,73)==-1,"translated unknown cells");
            var hit=m.ray(-3,1.5,.5,1,0,0,64);check(hit!=null&&hit.x()==0&&hit.y()==1&&hit.z()==0&&m.key(hit.index()).equals("minecraft:oak_log"),"ray enters virtual volume and finds first solid");
            check(m.erase(hit.index())&&m.solid()==3&&m.erased()==1,"erase only selected cell");
            check(!world.unchanged()&&world.sample(100,41,200)==0,"edit invalidates incremental facade scan snapshot");
            var leaf=m.ray(-3,1.5,.5,1,0,0,64);
            check(leaf!=null&&leaf.x()==1&&m.key(leaf.index()).equals("minecraft:oak_leaves"),"removed cell no longer occludes next virtual cell");
            check(m.undo()&&m.revision()==2&&m.solid()==4&&m.ray(-3,1.5,.5,1,0,0,64).x()==0,"undo restores ray and volume");
            check(m.ray(9,1.5,.5,-1,0,0,64).x()==1&&m.ray(-3,1.5,10,1,0,0,64)==null,"negative rays and misses");
            check(m.erase(hit.index()),"second erase");
            Path edited=root.resolve("edited.csv.gz");TowerSurveyModel.write(m.snapshot(),edited);
            check(Arrays.equals(original,Files.readAllBytes(source)),"source survey untouched");
            var re=TowerSurveyModel.read(edited);
            check(re.solid()==3&&re.unknownColumns()==1&&re.minX==100&&re.minY==40&&re.minZ==200&&re.observer.x()==96,"edited export preserves original dimensions and unknown columns");
            check(re.get(0,1,0)==0&&re.get(1,1,0)!=0,"save preserves only chosen deletion");
            try{TowerSurveyModel.write(m.snapshot(),edited);throw new AssertionError("existing export overwritten");}catch(FileAlreadyExistsException expected){}
            try{TowerSurveyModel.write(m.snapshot(),source);throw new AssertionError("source overwritten");}catch(FileAlreadyExistsException expected){}
            reject(fixture(root,"overlap.csv.gz",head+"B,100,40,200,3,minecraft:stone\nB,100,41,200,1,minecraft:stone\n"));
            reject(fixture(root,"outside.csv.gz",head+"B,100,43,200,3,minecraft:stone\n"));
            reject(fixture(root,"oversize.csv.gz","#TowerBlockSurvey,1\n#bounds,0,0,0,256,256,256\nkind,x,y,z,length,block\n"));
            reject(fixture(root,"key.csv.gz",head+"B,100,40,200,1,../evil\n"));
            StringBuilder cube=new StringBuilder("#TowerBlockSurvey,1\n#bounds,0,0,0,2,2,2\nkind,x,y,z,length,block\n");
            for(int x=0;x<3;x++)for(int z=0;z<3;z++)cube.append("B,").append(x).append(",0,").append(z).append(",3,minecraft:stone\n");
            var solid=TowerSurveyModel.read(fixture(root,"cube.csv.gz",cube.toString()));
            int middle=(1*3+1)*3+1;
            check(solid.faceMask(middle)==0,"internal faces not rendered");
            var top=solid.ray(1.5,5,1.5,0,-1,0,64);
            check(top!=null&&top.y()==2&&solid.erase(top.index())&&solid.faceMask(middle)!=0,"erase exposes neighbouring internal face");
            check(solid.undo()&&solid.faceMask(middle)==0,"undo updates cached visible faces");
            check(m.source==null,"legacy survey remains readable without source metadata");
            String hash=TowerSurveyModel.hashScope("example-server|minecraft:world");
            String dim=java.util.Base64.getUrlEncoder().withoutPadding().encodeToString("minecraft:world".getBytes(StandardCharsets.UTF_8));
            String big="#TowerBlockSurvey,1\n#bounds,0,0,0,255,191,255\n#source,"+hash+","+dim+"\nkind,x,y,z,length,block\nB,120,65,110,1,minecraft:stone\n";
            var larger=TowerSurveyModel.read(fixture(root,"large.csv.gz",big));
            check(larger.width==256&&larger.height==192&&larger.depth==256&&larger.solid()==1,"larger 12,582,912-position survey accepts sparse data");
            check(larger.source.scopeHash().equals(hash)&&larger.source.dimension().equals("minecraft:world"),"source identity metadata");
            int coarse=-1;for(var chunk:larger.chunks())if(chunk.lodCells().length>0)coarse=chunk.lodCells()[0];
            check(coarse>=0&&larger.lodMask(coarse)==63&&larger.lodX(coarse)==120&&larger.lodY(coarse)==64&&larger.lodZ(coarse)==108,"outer LOD silhouette");
            var target=larger.ray(120.5,68,110.5,0,-1,0,512);
            check(target!=null&&larger.erase(target.index())&&larger.lodMask(coarse)==0,"LOD updates after removing last voxel");
            check(larger.undo()&&larger.lodMask(coarse)==63,"LOD restored on undo");
            Path largeEdited=root.resolve("large-edited.csv.gz");TowerSurveyModel.write(larger.snapshot(),largeEdited);
            var largeRe=TowerSurveyModel.read(largeEdited);check(largeRe.source.equals(larger.source)&&largeRe.solid()==1,"edited export retains original scope and dimensions");
            check(larger.worldView(-100,20,-50).retainedBoundsWithin(20,85,60,20,85,60).min().equals(new TowerSurveyModel.Cell(20,85,60)),"crop bounds in translated world");
            check(larger.retainedBoundsWithin(0,0,0,10,10,10)==null,"crop excludes distant surrounding blocks");
            StringBuilder editNine=new StringBuilder("#TowerBlockSurvey,1\n#bounds,0,0,0,10,10,10\nkind,x,y,z,length,block\n");
            for(int xx=0;xx<11;xx++)for(int zz=0;zz<11;zz++)editNine.append("B,").append(xx).append(",0,").append(zz).append(",11,minecraft:stone\n");
            var brush=TowerSurveyModel.read(fixture(root,"brush.csv.gz",editNine.toString()));
            for(int size:new int[]{3,5,9}){
                long before=brush.revision();int expected=size*size*size;
                check(brush.eraseBrush(5,5,5,size)==expected&&brush.revision()==before+1,"exact cube brush "+size);
                check(brush.get(5,5,5)==0&&brush.solid()==1331-expected,"batch erased");
                check(brush.undoCount()==expected&&brush.solid()==1331&&brush.revision()==before+2,"whole batch undo");
            }
            check(brush.eraseBox(2,3,4,5,5,7)==48,"fill air rectangular volume");
            check(brush.undoCount()==48&&brush.solid()==1331,"fill undo");
            try{larger.eraseBox(0,0,0,255,191,255);throw new AssertionError("oversized edit accepted");}catch(IllegalArgumentException expected){}
            check(brush.eraseBrush(0,0,0,3)==8&&brush.undoCount()==8,"edge brush clipped safely");
            System.out.println("PASS Tower survey large bounds, source provenance, LOD, crop, brush batches, region fill, undo, roundtrip and original preservation");
        }finally{try(var paths=Files.walk(root)){paths.sorted(java.util.Comparator.reverseOrder()).forEach(p->{try{Files.deleteIfExists(p);}catch(IOException e){throw new RuntimeException(e);}});}}
    }
}
