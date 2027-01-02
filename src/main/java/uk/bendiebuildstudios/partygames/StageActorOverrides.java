package uk.bendiebuildstudios.partygames;

import com.google.gson.*;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.nio.file.*;
import java.util.*;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;

/** Optional user-authored actor motion, read locally before show playback.
 * Never changes variant choice, soundtrack, projection pixels or actor entrances. */
final class StageActorOverrides {
    private static final Path FOLDER=FabricLoader.getInstance().getConfigDir().resolve("party-stage-motion");
    private static final List<String> VARIANTS=List.of("villains_a","villains_b","villains_c");
    private static final int MAX_BYTES=2*1024*1024,MAX_KEYS=18000;
    record Key(long t,Double x,Double y,Double z,Double yaw,Double headPitch,Double headYaw,Boolean leftUp,Boolean rightUp){}
    private static final Key EMPTY=new Key(0,null,null,null,null,null,null,null,null);
    private static volatile Map<String,List<Key>> keys=Map.of();
    private static volatile long generation;
    private static String status="No local actor keyframe file loaded.";
    private StageActorOverrides(){}
    static long generation(){return generation;}
    static void prepare(String variant,StageShowFrames.Data data){
        Map<String,List<Key>> next=Map.of();String message="Using bundled actor positions and speech envelope for "+variant+".";
        if(VARIANTS.contains(variant)&&data!=null){
            Path file=FOLDER.resolve(variant+".json");
            if(Files.isRegularFile(file))try{
                if(Files.size(file)>MAX_BYTES)throw new IllegalArgumentException("Keyframe file exceeds 2 MiB.");
                next=parse(JsonParser.parseString(Files.readString(file)).getAsJsonObject(),variant,data.durationMs());
                int count=next.values().stream().mapToInt(List::size).sum();message="Loaded "+count+" local actor keyframes for "+variant+".";
            }catch(Exception ex){message="Invalid local actor keyframes: "+ex.getMessage()+". Bundled cues kept.";System.err.println("[Party Games] "+message);}
        }
        keys=next;status=message;generation++;
    }
    static Map<String,List<Key>> parse(JsonObject root,String variant,long duration){
        if(root.get("version").getAsInt()!=1||!variant.equals(root.get("variant").getAsString()))throw new IllegalArgumentException("Wrong keyframe version or variant.");
        var actors=root.getAsJsonObject("actors");if(actors==null||actors.size()>24)throw new IllegalArgumentException("Invalid actors map.");
        Map<String,List<Key>> out=new LinkedHashMap<>();int total=0;
        for(var e:actors.entrySet()){
            String id=e.getKey();if(!id.matches("[A-Za-z0-9_-]{1,40}"))throw new IllegalArgumentException("Invalid actor ID.");
            var list=e.getValue().getAsJsonArray();total+=list.size();if(total>MAX_KEYS)throw new IllegalArgumentException("Too many keyframes.");
            var track=new ArrayList<Key>();long last=-1;
            for(var value:list){var j=value.getAsJsonObject();double raw=j.get("t").getAsDouble();if(!Double.isFinite(raw)||raw!=Math.rint(raw)||raw<0||raw>duration||raw<=last)throw new IllegalArgumentException("Times must be increasing integer milliseconds in the variant.");
                last=(long)raw;track.add(new Key(last,number(j,"x",0,1),number(j,"y",0,1),number(j,"z",0,1),number(j,"yaw",-360,360),number(j,"headPitch",-45,45),number(j,"headYaw",-90,90),bool(j,"leftUp"),bool(j,"rightUp")));}
            if(!track.isEmpty())out.put(id,List.copyOf(track));
        }
        return Map.copyOf(out);
    }
    private static Double number(JsonObject j,String k,double min,double max){if(!j.has(k)||j.get(k).isJsonNull())return null;double n=j.get(k).getAsDouble();if(!Double.isFinite(n)||n<min||n>max)throw new IllegalArgumentException("Invalid "+k);return n;}
    private static Boolean bool(JsonObject j,String k){if(!j.has(k)||j.get(k).isJsonNull())return null;if(!j.get(k).isJsonPrimitive()||!j.getAsJsonPrimitive(k).isBoolean())throw new IllegalArgumentException("Invalid "+k);return j.get(k).getAsBoolean();}
    static Key at(String id,long time){return at(keys.get(id),time);}
    static Key at(List<Key> list,long time){
        if(list==null||list.isEmpty()||time<list.getFirst().t()||time>list.getLast().t())return EMPTY;
        int lo=0,hi=list.size()-1;while(lo<hi){int m=(lo+hi+1)>>>1;if(list.get(m).t()<=time)lo=m;else hi=m-1;}
        Key a=list.get(lo);if(time==a.t()||lo+1==list.size())return a;
        Key b=list.get(lo+1);double f=(time-a.t())/(double)(b.t()-a.t());
        return new Key(time,mix(a.x(),b.x(),f),mix(a.y(),b.y(),f),mix(a.z(),b.z(),f),yaw(a.yaw(),b.yaw(),f),mix(a.headPitch(),b.headPitch(),f),mix(a.headYaw(),b.headYaw(),f),a.leftUp(),a.rightUp());
    }
    private static Double mix(Double a,Double b,double f){return a==null||b==null?null:a+(b-a)*f;}
    private static Double yaw(Double a,Double b,double f){return a==null||b==null?null:a+((((b-a)%360+540)%360)-180)*f;}
    static LiteralArgumentBuilder<FabricClientCommandSource> commands(){
        var root=ClientCommands.literal("motion").requires(s->PartyGamesClient.authorizedDeveloper());
        root.then(ClientCommands.literal("status").executes(c->say(c.getSource(),status+" Actor keyframes are local; install the same file for every viewer.",true)));
        root.then(ClientCommands.literal("folder").executes(c->{try{Files.createDirectories(FOLDER);return say(c.getSource(),"Local keyframes: "+FOLDER+"; add villains_a.json, villains_b.json or villains_c.json. Loaded on next show start.",true);}catch(Exception ex){return say(c.getSource(),"Could not create motion folder.",false);}}));
        root.then(ClientCommands.literal("template").then(ClientCommands.argument("variant",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(VARIANTS,b)).executes(c->template(StringArgumentType.getString(c,"variant"),c.getSource()))));
        return root;
    }
    private static int say(FabricClientCommandSource src,String text,boolean ok){src.sendFeedback(Component.literal((ok?"§a":"§e")+text));return ok?1:0;}
    private static int template(String variant,FabricClientCommandSource src){
        if(!VARIANTS.contains(variant))return say(src,"Choose villains_a, villains_b or villains_c.",false);
        try{Files.createDirectories(FOLDER);Path file=FOLDER.resolve(variant+".template.json");
            var root=new JsonObject();root.addProperty("version",1);root.addProperty("variant",variant);root.addProperty("notes","Example source cue positions only. Replace/add accurate user-supplied millisecond positions, yaw/headPitch/headYaw in degrees, leftUp/rightUp booleans. Omit unknown fields. Rename to "+variant+".json to activate next show.");
            var actors=new JsonObject();var cruella=new JsonArray();for(int i=0;i<2;i++){var k=new JsonObject();k.addProperty("t",52000+i*500);k.addProperty("x",.48+i*.002);k.addProperty("y",0);k.addProperty("z",.44);k.addProperty("yaw",0);cruella.add(k);}actors.add("cruella",cruella);for(String role:List.of("hook","maleficent","queen"))actors.add(role,new JsonArray());root.add("actors",actors);
            Files.writeString(file,new GsonBuilder().setPrettyPrinting().create().toJson(root),StandardOpenOption.CREATE_NEW);
            return say(src,"Saved "+file+". Edit the template using your exact visual timings, then rename to "+variant+".json. Existing active files were not modified.",true);
        }catch(FileAlreadyExistsException ex){return say(src,"A template already exists. It was not overwritten.",false);}catch(Exception ex){return say(src,"Could not write motion template.",false);}
    }
}
