package uk.bendiebuildstudios.partygames;
import java.io.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
public class StageShowSmoke {
    static int checks=0;
    static void check(boolean v,String message){checks++;if(!v)throw new AssertionError(message);}
    static StageShowFrames.Data read(String json)throws IOException{return StageShowFrames.read(new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8)));}
    static void reject(String json){try{read(json);throw new AssertionError("Accepted invalid sample");}catch(IOException expected){checks++;}}
    public static void main(String[] args)throws Exception{
        String red=Base64.getEncoder().encodeToString(new byte[]{(byte)255,0,0}),blue=Base64.getEncoder().encodeToString(new byte[]{0,0,(byte)255});
        String json="{\"durationMs\":15000,\"audio\":\"events/stage_villains_a\",\"cues\":[{\"t\":0,\"actors\":[{\"role\":\"hook\",\"x\":0.2,\"yaw\":350}],\"backdrop\":{\"w\":1,\"h\":1,\"rgb\":\""+red+"\"},\"upper\":{\"w\":1,\"h\":1,\"rgb\":\""+blue+"\"}},{\"t\":2000,\"actors\":[{\"role\":\"hook\",\"x\":0.8,\"yaw\":10}],\"backdrop\":null},{\"t\":4000,\"actors\":[],\"upper\":null},{\"t\":14000}]}";
        var d=read(json);check(d.durationMs()==15000&&d.cues().size()==4&&d.audio().endsWith("_a"),"timeline metadata");
        var pair=d.pair(1000);check(pair.a().t()==0&&pair.b().t()==2000&&pair.fraction()==.5,"mid-cue timing");
        check(StageShowFrames.panelCell(pair.a().backdrop(),pair.b().backdrop(),0,0,1,1,.5)==0x800000,"backdrop black fade");
        check(StageShowFrames.panelCell(pair.a().upper(),pair.b().upper(),0,0,1,1,.5)==0x0000ff,"upper independently retained");
        var actor=StageShowFrames.actorAt(pair.a().actors().getFirst(),pair.b().actors(),.5);check(Math.abs(actor.x()-.5)<1e-9,"interpolated actor position");check(Math.abs(actor.yaw()-360)<1e-9,"short yaw turn");
        check(d.pair(4000).a().actors().isEmpty(),"actors clear independently");
        check(d.pair(14000).a().upper()==null&&d.pair(14999).a().t()==14000,"end state retained");
        check(StageShowFrames.reconcileStart(1000,6200,5000,15000,false)==1120,"small host correction clamped");
        check(StageShowFrames.reconcileStart(1000,8000,2000,15000,true)==6000,"new viewer reference clock");
        var refs=List.of("villains_a","villains_b","villains_c");for(String prev:refs)for(int i=0;i<2;i++){final int n=i;String selected=StageShowFrames.nextVariant(refs,prev,bound->n);check(!selected.equals(prev),"no immediate repeat");}
        check(StageShowFrames.nextVariant(refs,null,n->2).equals("villains_c"),"all variants eligible on first start");
        reject(json.replace("\"t\":0","\"t\":1"));reject(json.replace("\"t\":2000","\"t\":0"));reject(json.replace("stage_villains_a","bingo/british/1"));reject(json.replace("\"x\":0.2","\"x\":-0.1"));reject(json.replace("\"rgb\":\""+red+"\"","\"rgb\":\"AA==\""));
        reject(json.replace("\"durationMs\":15000","\"durationMs\":99999999"));reject(json.replace("\"w\":1","\"w\":65"));reject(json.replace("\"t\":14000","\"t\":17000"));
        if(args.length>0){
            java.nio.file.Path root=java.nio.file.Path.of(args[0]),stages=root.resolve("stages");
            for(String variant:refs){
                var plain=stages.resolve(variant+".json");var compressed=stages.resolve(variant+".json.gz");
                check(java.nio.file.Files.isRegularFile(plain)||java.nio.file.Files.isRegularFile(compressed),"installed reference "+variant);
                StageShowFrames.Data installed;try(InputStream stream=java.nio.file.Files.isRegularFile(plain)?java.nio.file.Files.newInputStream(plain):new java.util.zip.GZIPInputStream(java.nio.file.Files.newInputStream(compressed))){installed=StageShowFrames.read(stream);}
                check(installed.durationMs()>0&&installed.cues().size()>1,"installed timeline "+variant);
                var audio=root.resolve("sounds/"+installed.audio()+".ogg");check(java.nio.file.Files.isRegularFile(audio),"installed soundtrack "+variant);
                try(var stream=java.nio.file.Files.newInputStream(audio)){check(Arrays.equals(stream.readNBytes(4),new byte[]{79,103,103,83}),"Vorbis container "+variant);}
                check(com.google.gson.JsonParser.parseString(java.nio.file.Files.readString(root.resolve("sounds.json"))).getAsJsonObject().has(installed.audio()),"registered sound event "+variant);
            }
        }
        System.out.println("Stage show smoke passed: "+checks+" checks");
    }
}
