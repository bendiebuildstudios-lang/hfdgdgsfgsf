package uk.bendiebuildstudios.partygames;

import com.google.gson.*;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.math.Axis;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.zip.GZIPInputStream;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.Pose;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.world.phys.BlockHitResult;

/** Dedicated, client-only mapped theatre. No blocks, entities, commands, or time on the server are changed. */
public final class PartyStageShow {
    static final long COUNTDOWN=4000;
    private static final int FULL_BRIGHT=15728880;
    private static final List<String> REFERENCES=List.of("villains","villains_a","villains_b","villains_c");
    private static final List<String> VARIANTS=List.of("villains_a","villains_b","villains_c");
    private static final Identifier CANVAS=Identifier.fromNamespaceAndPath("minecraft","textures/block/white_wool.png");
    private static final Path CONFIG=net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("party-stage-show.json");
    private static final Path WATCH=net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("party-stage-show-watch.txt");
    private static final LinkedHashMap<String,Stage> STAGES=new LinkedHashMap<>();
    private static final Map<String,MirrorModel> MIRRORS=new HashMap<>();
    private static final Set<String> DECOR_FLIPS=new HashSet<>();
    private static MirrorModel cachedMirror;
    private static Object cachedMirrorWorld;
    private static ItemStack cachedMirrorStack=ItemStack.EMPTY;
    private static long mirrorRetryAt;
    private record StageAvatar(String role,PartyNpcPet npc){}
    private record NativeFrame(Stage stage,String session,StageShowFrames.Data data,long ms,Set<String> ids){}
    private static final Map<String,StageAvatar> ACTORS=new HashMap<>();
    private static Object actorWorld;
    private static String actorSession="";
    private static NativeFrame nativeFrame;
    private static final Map<String,String> SELECTED=new HashMap<>(),LAST_VARIANTS=new HashMap<>();
    private static final LinkedHashSet<String> RETIRED=new LinkedHashSet<>();
    private static final Map<String,StageShowFrames.Data> CACHE=new HashMap<>();
    private static boolean loaded,opted=readWatch(),audioAttempted,remote,shared,reduced;
    private static String preview="",session="",owner="",variant="",ignored="";
    private static Object previewWorld,world;
    private static String decorPreview="";
    private static Object decorWorld;
    private static Stage stage;
    private static StageShowFrames.Data data;
    private static Pending pending;
    private static CompletableFuture<StageShowFrames.Data> loading;
    private static String loadingVariant="";
    private static long startAt,sequence,lastSequence,expectedDuration;
    private static int ticks;
    private static ShowSound sound;
    private record Pending(Stage stage,String variant,Object world,boolean test){}
    private record MirrorModel(String stack,String item,float size,float yaw,float pitch,float roll){
        MirrorModel(String stack,String item,float size){this(stack,item,size,0,0,0);}
        MirrorModel{if(stack==null||stack.isBlank()||stack.length()>48_000||item==null||item.length()>256||!Float.isFinite(size)||size<.1f||size>64f||!Float.isFinite(yaw)||!Float.isFinite(pitch)||!Float.isFinite(roll)||Math.abs(yaw)>360||Math.abs(pitch)>360||Math.abs(roll)>360)throw new IllegalArgumentException("Invalid mirror model");Identifier.parse(item);}
        MirrorModel resized(float next){return new MirrorModel(stack,item,next,yaw,pitch,roll);}
        MirrorModel rotated(String axis,float value){return switch(axis){case "pitch"->new MirrorModel(stack,item,size,yaw,value,roll);case "roll"->new MirrorModel(stack,item,size,yaw,pitch,value);default->new MirrorModel(stack,item,size,value,pitch,roll);};}
    }
    private record Point(double x,double y,double z){
        Point{if(!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(z)||Math.abs(x)>29_999_984||Math.abs(z)>29_999_984||Math.abs(y)>2048)throw new IllegalArgumentException("Invalid stage coordinate");}
    }
    private record Bounds(Point a,Point b){
        Bounds{
            if(a==null)throw new IllegalArgumentException("Set the first corner");
            if(b!=null&&(Math.abs(a.x-b.x)>=160||Math.abs(a.y-b.y)>=160||Math.abs(a.z-b.z)>=160))throw new IllegalArgumentException("Each zone must be at most 160 blocks per dimension");
        }
        boolean ready(){return b!=null;}
        double minX(){return b==null?a.x:Math.min(a.x,b.x);} double maxX(){return (b==null?a.x:Math.max(a.x,b.x))+1;}
        double minY(){return b==null?a.y:Math.min(a.y,b.y);} double maxY(){return (b==null?a.y:Math.max(a.y,b.y))+1;}
        double minZ(){return b==null?a.z:Math.min(a.z,b.z);} double maxZ(){return (b==null?a.z:Math.max(a.z,b.z))+1;}
        double width(PartyNightShowSetup.Facing f){return f.dx()==0?maxX()-minX():maxZ()-minZ();}
        double height(){return maxY()-minY();}
        double depth(PartyNightShowSetup.Facing f){return f.dx()==0?maxZ()-minZ():maxX()-minX();}
        Point center(){return new Point((minX()+maxX())*.5,(minY()+maxY())*.5,(minZ()+maxZ())*.5);}
        /** Front left-to-right and front-to-back both measured in the audience's orientation. */
        Point at(PartyNightShowSetup.Facing f,double u,double y,double d){
            double x,z;switch(f){
                case NORTH->{x=maxX()-u*width(f);z=minZ()+d*depth(f);}
                case SOUTH->{x=minX()+u*width(f);z=maxZ()-d*depth(f);}
                case EAST->{x=maxX()-d*depth(f);z=maxZ()-u*width(f);}
                case WEST->{x=minX()+d*depth(f);z=minZ()+u*width(f);}
                default->throw new IllegalStateException();
            }return new Point(x,y,z);
        }
    }
    private record Stage(String name,String scope,String dimension,String reference,PartyNightShowSetup.Facing facing,Bounds floor,Bounds backdrop,Bounds upper,Point viewer,String warp){
        Stage{
            if(name==null||!name.matches("[A-Za-z0-9_-]{1,40}")||scope==null||scope.length()>2048||dimension==null||dimension.isBlank()||dimension.length()>160||!REFERENCES.contains(reference)||facing==null||warp==null||!warp.matches("[A-Za-z0-9_-]{0,48}"))throw new IllegalArgumentException("Invalid theatre");
            if(floor!=null){
                for(Bounds area:new Bounds[]{backdrop,upper})if(area!=null&&distance(floor.center(),area.center())>256)throw new IllegalArgumentException("Projection zones must be within 256 blocks of the stage");
                if(viewer!=null&&distance(floor.center(),viewer)>256)throw new IllegalArgumentException("Viewer must be within 256 blocks of the stage");
            }
        }
        boolean ready(){
            return floor!=null&&floor.ready()&&floor.width(facing)>=2&&floor.depth(facing)>=2&&backdrop!=null&&backdrop.ready()&&backdrop.width(facing)>=2&&backdrop.height()>=2&&upper!=null&&upper.ready()&&upper.width(facing)>=2&&upper.height()>=2&&viewer!=null;
        }
        Bounds zone(String zone){return switch(zone){case "stage"->floor;case "backdrop"->backdrop;default->upper;};}
        Stage zone(String z,Bounds value){
            return new Stage(name,scope,dimension,reference,facing,z.equals("stage")?value:floor,z.equals("backdrop")?value:backdrop,z.equals("upper")?value:upper,viewer,warp);
        }
        Stage ref(String value){return new Stage(name,scope,dimension,value,facing,floor,backdrop,upper,viewer,warp);}
        Stage face(PartyNightShowSetup.Facing f){return new Stage(name,scope,dimension,reference,f,floor,backdrop,upper,viewer,warp);}
        Stage view(Point p){return new Stage(name,scope,dimension,reference,facing,floor,backdrop,upper,p,warp);}
        Stage withWarp(String value){return new Stage(name,scope,dimension,reference,facing,floor,backdrop,upper,viewer,value);}
    }
    private PartyStageShow(){}
    private static double distance(Point a,Point b){double x=a.x-b.x,y=a.y-b.y,z=a.z-b.z;return Math.sqrt(x*x+y*y+z*z);}
    private static String scope(){return PartyNightShowSetup.scope();}
    private static String dimension(){return PartyNightShowSetup.dimension();}
    private static String key(String scope,String name){return scope+"|"+name.toLowerCase(Locale.ROOT);}
    private static String variantOrThrow(String name){String r=name.toLowerCase(Locale.ROOT);if(!REFERENCES.contains(r))throw new IllegalArgumentException("Unknown stage reference");return r;}
    private static boolean inWorld(Stage s){return s!=null&&Minecraft.getInstance().level!=null&&s.scope.equals(scope())&&s.dimension.equals(dimension());}
    private static int say(FabricClientCommandSource src,String msg,boolean ok){src.sendFeedback(Component.literal((ok?"§a":"§c")+(msg==null?"Theatre operation failed.":msg)));return ok?1:0;}
    private static void notice(String message){var p=Minecraft.getInstance().player;if(p!=null)p.sendSystemMessage(Component.literal("§b[Stage Show] "+message));}
    private static JsonArray point(Point p){JsonArray a=new JsonArray();a.add(p.x);a.add(p.y);a.add(p.z);return a;}
    private static Point point(JsonElement value){JsonArray a=value.getAsJsonArray();if(a.size()!=3)throw new IllegalArgumentException("Invalid point");return new Point(a.get(0).getAsDouble(),a.get(1).getAsDouble(),a.get(2).getAsDouble());}
    private static JsonObject bounds(Bounds b){JsonObject j=new JsonObject();j.add("a",point(b.a));if(b.b!=null)j.add("b",point(b.b));return j;}
    private static Point blockPoint(JsonElement value){Point p=point(value);if(p.x!=Math.rint(p.x)||p.y!=Math.rint(p.y)||p.z!=Math.rint(p.z))throw new IllegalArgumentException("Nonintegral block corner");return p;}
    private static Bounds bounds(JsonElement value){JsonObject j=value.getAsJsonObject();return new Bounds(blockPoint(j.get("a")),j.has("b")?blockPoint(j.get("b")):null);}
    static JsonObject encode(Stage s){
        JsonObject j=new JsonObject();j.addProperty("name",s.name);j.addProperty("dimension",s.dimension);j.addProperty("reference",s.reference);j.addProperty("facing",s.facing.name());
        if(s.floor!=null)j.add("stage",bounds(s.floor));if(s.backdrop!=null)j.add("backdrop",bounds(s.backdrop));if(s.upper!=null)j.add("upper",bounds(s.upper));if(s.viewer!=null)j.add("viewer",point(s.viewer));j.addProperty("warp",s.warp);return j;
    }
    static Stage decode(JsonObject j,String currentScope){
        return new Stage(j.get("name").getAsString(),currentScope,j.get("dimension").getAsString(),variantOrThrow(j.get("reference").getAsString()),PartyNightShowSetup.Facing.valueOf(j.get("facing").getAsString()),j.has("stage")?bounds(j.get("stage")):null,j.has("backdrop")?bounds(j.get("backdrop")):null,j.has("upper")?bounds(j.get("upper")):null,j.has("viewer")?point(j.get("viewer")):null,j.has("warp")?j.get("warp").getAsString():"");
    }
    private static boolean readWatch(){try{return Files.exists(WATCH)&&Files.readString(WATCH).trim().equals("on");}catch(Exception e){return false;}}
    private static void setWatch(boolean on){
        opted=on;try{Files.createDirectories(WATCH.getParent());Files.writeString(WATCH,on?"on":"off");}catch(Exception ignored){}
        if(!on&&remote)clear(false);
    }
    private static void load(){
        if(loaded)return;loaded=true;
        try{
            if(!Files.isRegularFile(CONFIG)||Files.size(CONFIG)>8_000_000)return;
            JsonObject root=JsonParser.parseString(Files.readString(CONFIG)).getAsJsonObject();
            if(root.has("selected"))for(var entry:root.getAsJsonObject("selected").entrySet())SELECTED.put(entry.getKey(),entry.getValue().getAsString());
            if(root.has("lastVariants"))for(var entry:root.getAsJsonObject("lastVariants").entrySet())if(VARIANTS.contains(entry.getValue().getAsString()))LAST_VARIANTS.put(entry.getKey(),entry.getValue().getAsString());
            if(root.has("stages"))for(JsonElement e:root.getAsJsonArray("stages")){
                if(STAGES.size()>=64)break;try{JsonObject j=e.getAsJsonObject();Stage s=decode(j,j.get("scope").getAsString());STAGES.put(key(s.scope,s.name),s);}catch(RuntimeException ignored){}
            }
            if(root.has("decorFlips")&&root.get("decorFlips").isJsonArray())for(var v:root.getAsJsonArray("decorFlips"))if(v.isJsonPrimitive()&&STAGES.containsKey(v.getAsString()))DECOR_FLIPS.add(v.getAsString());
            if(root.has("mirrors")&&root.get("mirrors").isJsonObject())for(var entry:root.getAsJsonObject("mirrors").entrySet()){
                if(!STAGES.containsKey(entry.getKey()))continue;
                try{var j=entry.getValue().getAsJsonObject();MIRRORS.put(entry.getKey(),new MirrorModel(j.get("stack").getAsString(),j.get("item").getAsString(),j.get("size").getAsFloat(),j.has("yaw")?j.get("yaw").getAsFloat():0,j.has("pitch")?j.get("pitch").getAsFloat():0,j.has("roll")?j.get("roll").getAsFloat():0));}catch(RuntimeException ignored){}
            }
        }catch(Exception ignored){}
    }
    private static void save()throws IOException{
        JsonObject json=new JsonObject(),selected=new JsonObject();SELECTED.forEach(selected::addProperty);json.add("selected",selected);JsonObject last=new JsonObject();LAST_VARIANTS.forEach(last::addProperty);json.add("lastVariants",last);
        JsonArray list=new JsonArray();for(Stage s:STAGES.values()){JsonObject j=encode(s);j.addProperty("scope",s.scope);list.add(j);}json.add("stages",list);
        JsonObject mirrors=new JsonObject();MIRRORS.forEach((k,m)->{JsonObject j=new JsonObject();j.addProperty("stack",m.stack);j.addProperty("item",m.item);j.addProperty("size",m.size);j.addProperty("yaw",m.yaw);j.addProperty("pitch",m.pitch);j.addProperty("roll",m.roll);mirrors.add(k,j);});json.add("mirrors",mirrors);JsonArray flips=new JsonArray();DECOR_FLIPS.forEach(flips::add);json.add("decorFlips",flips);
        Files.createDirectories(CONFIG.getParent());Path tmp=CONFIG.resolveSibling(CONFIG.getFileName()+".tmp");Files.writeString(tmp,json.toString());
        try{Files.move(tmp,CONFIG,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}catch(AtomicMoveNotSupportedException e){Files.move(tmp,CONFIG,StandardCopyOption.REPLACE_EXISTING);}
    }
    private static List<String> names(){load();return STAGES.values().stream().filter(s->s.scope.equals(scope())).map(Stage::name).toList();}
    static List<String> ashowNames(){return names();}
    static String ashowRunningName(){return stage!=null?stage.name:pending!=null?pending.stage.name:"";}
    static List<String> ashowPreviewNames(){var out=new LinkedHashSet<String>();if(previewVisible())out.add(preview);if(decorPreviewVisible())out.add(decorPreview);return List.copyOf(out);}
    static boolean ashowHidePreview(String name){boolean stopped=false;if(previewVisible()&&preview.equalsIgnoreCase(name)){preview="";previewWorld=null;stopped=true;}if(decorPreviewVisible()&&decorPreview.equalsIgnoreCase(name)){hideDecorPreview();stopped=true;}return stopped;}
    private static Stage named(String name){load();if(name==null||name.isBlank())name=SELECTED.get(scope());return name==null?null:STAGES.get(key(scope(),name));}
    private static Stage require(String name){Stage s=named(name);if(!inWorld(s))throw new IllegalArgumentException("Create or select a theatre first.");return s;}
    private static void commit(Stage s,boolean showOutline)throws IOException{
        String k=key(s.scope,s.name);Stage old=STAGES.put(k,s);String before=SELECTED.put(s.scope,s.name);
        try{save();}catch(IOException e){if(old==null)STAGES.remove(k);else STAGES.put(k,old);if(before==null)SELECTED.remove(s.scope);else SELECTED.put(s.scope,before);throw e;}
        if(showOutline){preview=s.name;previewWorld=Minecraft.getInstance().level;}
    }
    private static Point looked(){
        var c=Minecraft.getInstance();if(c.player==null||c.level==null)throw new IllegalStateException("Join the world first");
        var b=c.hitResult instanceof BlockHitResult hit?hit.getBlockPos():c.player.blockPosition();return new Point(b.getX(),b.getY(),b.getZ());
    }
    private static Point feet(){var p=Minecraft.getInstance().player;if(p==null)throw new IllegalStateException("Join the world first");return new Point(p.getX(),p.getY(),p.getZ());}
    private static PartyNightShowSetup.Facing inferFacing(){var p=Minecraft.getInstance().player;if(p==null)return PartyNightShowSetup.Facing.NORTH;return switch(p.getDirection()){
        case NORTH->PartyNightShowSetup.Facing.SOUTH;case SOUTH->PartyNightShowSetup.Facing.NORTH;case EAST->PartyNightShowSetup.Facing.WEST;case WEST->PartyNightShowSetup.Facing.EAST;default->PartyNightShowSetup.Facing.NORTH;};}
    private static int create(FabricClientCommandSource src,String name,String ref){
        try{load();if(Minecraft.getInstance().level==null)throw new IllegalArgumentException("Join the world first");if(named(name)!=null)throw new IllegalArgumentException("Theatre already exists");if(STAGES.size()>=64)throw new IllegalArgumentException("Too many saved theatres");
            Stage s=new Stage(name,scope(),dimension(),variantOrThrow(ref),inferFacing(),null,null,null,null,"");commit(s,true);return say(src,"Created "+name+". Mark stage, backdrop and upper pos1/pos2, then facing and viewer.",true);
        }catch(Exception e){return say(src,e.getMessage(),false);}
    }
    private static int update(FabricClientCommandSource src,String name,java.util.function.UnaryOperator<Stage> action){
        try{Stage s=action.apply(require(name));commit(s,true);return say(src,"Saved "+s.name+(s.ready()?". All three zones and viewer are defined.":". Finish mapping the three zones and viewer."),true);}catch(Exception e){return say(src,e.getMessage(),false);}
    }
    private static int corner(FabricClientCommandSource src,String name,String z,boolean first){
        return update(src,name,s->{Point p=looked();Bounds before=s.zone(z);if(!first&&before==null)throw new IllegalArgumentException("Set "+z+" pos1 first");return s.zone(z,first?new Bounds(p,null):new Bounds(before.a,p));});
    }
    private static LiteralArgumentBuilder<FabricClientCommandSource> namedCommand(String command,java.util.function.BiFunction<FabricClientCommandSource,String,Integer> action){
        return ClientCommands.literal(command).executes(c->action.apply(c.getSource(),"")).then(ClientCommands.argument("name",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(names(),b)).executes(c->action.apply(c.getSource(),StringArgumentType.getString(c,"name"))));
    }
    private static MirrorModel mirror(Stage s){load();return MIRRORS.get(key(s.scope,s.name));}
    private static void saveMirror(Stage s,MirrorModel value)throws IOException{
        String k=key(s.scope,s.name);MirrorModel previous=MIRRORS.get(k);
        if(value==null)MIRRORS.remove(k);else MIRRORS.put(k,value);
        try{save();}catch(IOException e){if(previous==null)MIRRORS.remove(k);else MIRRORS.put(k,previous);throw e;}
        cachedMirror=null;cachedMirrorWorld=null;cachedMirrorStack=ItemStack.EMPTY;mirrorRetryAt=0;
    }
    private static int setMirror(FabricClientCommandSource src,String name){
        try{
            if(stage!=null||pending!=null)return say(src,"Finish the current stage show before changing its mirror.",false);
            Stage s=require(name);var player=Minecraft.getInstance().player;
            if(player==null)return say(src,"Join the world and hold the server item first.",false);
            ItemStack held=ModelClipboard.source();if(held.isEmpty())return say(src,"Hold the mirror model in your main hand first.",false);
            String snapshot=ModelClipboard.encodeSource();
            if(snapshot.isBlank()||snapshot.length()>48_000)return say(src,"The held item metadata is missing or too large to save safely.",false);
            MirrorModel old=mirror(s);float size=old!=null?old.size:(float)Math.max(1,Math.min(8,s.upper==null?2:s.upper.height()*.7));
            saveMirror(s,new MirrorModel(snapshot,BuiltInRegistries.ITEM.getKey(held.getItem()).toString(),size,old==null?0:old.yaw,old==null?0:old.pitch,old==null?0:old.roll));
            return say(src,"Saved "+held.getHoverName().getString()+" as the virtual mirror for "+s.name+" (size "+size+"). /amap stageshow decor preview to view.",true);
        }catch(Exception e){return say(src,e.getMessage(),false);}
    }
    private static int sizeMirror(FabricClientCommandSource src,String name,double value){
        try{
            if(stage!=null||pending!=null)return say(src,"Finish the current stage show before resizing its mirror.",false);
            Stage s=require(name);MirrorModel model=mirror(s);
            if(model==null)return say(src,"Hold your custom mirror item and use /amap stageshow mirror set first.",false);
            if(!Double.isFinite(value)||value<.1||value>64)return say(src,"Mirror size must be between 0.1 and 64.",false);
            saveMirror(s,model.resized((float)value));
            return say(src,"Mirror size "+value+" saved for "+s.name+".",true);
        }catch(Exception e){return say(src,e.getMessage(),false);}
    }
    private static int rotateMirror(FabricClientCommandSource src,String name,String axis,double value){
        try{
            if(stage!=null||pending!=null)return say(src,"Stop the performance before adjusting mirror rotation.",false);
            Stage s=require(name);MirrorModel model=mirror(s);if(model==null)return say(src,"Hold a custom mirror item and use /amap stageshow mirror set first.",false);
            if(!Double.isFinite(value)||Math.abs(value)>360)return say(src,"Rotation must be between -360 and 360 degrees.",false);
            saveMirror(s,model.rotated(axis,(float)value));
            return say(src,"Mirror "+axis+" set to "+value+"° for "+s.name+". The stage facing is unchanged.",true);
        }catch(Exception e){return say(src,e.getMessage(),false);}
    }
    private static int clearMirror(FabricClientCommandSource src,String name){
        try{if(stage!=null||pending!=null)return say(src,"Finish the current stage show before changing its mirror.",false);
            Stage s=require(name);saveMirror(s,null);return say(src,"Restored the built-in procedural mirror for "+s.name+".",true);
        }catch(Exception e){return say(src,e.getMessage(),false);}
    }
    private static int mirrorStatus(FabricClientCommandSource src,String name){
        try{Stage s=require(name);MirrorModel m=mirror(s);return say(src,m==null?"Using the built-in mirror. Hold an item and use /amap stageshow mirror set to customize.":"Custom virtual mirror: "+m.item+" • size "+m.size+" • yaw "+m.yaw+"° pitch "+m.pitch+"° roll "+m.roll+"° for "+s.name,true);}catch(Exception e){return say(src,e.getMessage(),false);}
    }
    private static boolean decorReady(Stage s){
        return s!=null&&s.floor!=null&&s.floor.ready()&&s.backdrop!=null&&s.backdrop.ready()&&s.upper!=null&&s.upper.ready()&&s.backdrop.width(s.facing)>=2&&s.backdrop.height()>=2&&s.upper.width(s.facing)>=2&&s.upper.height()>=2;
    }
    public static void hideDecorPreview(){decorPreview="";decorWorld=null;}
    private static boolean decorPreviewVisible(){return !decorPreview.isBlank()&&decorWorld==Minecraft.getInstance().level;}
    private static boolean decorFlipped(Stage s){load();return DECOR_FLIPS.contains(key(s.scope,s.name));}
    private static int flipDecor(FabricClientCommandSource src,String name){
        try{if(stage!=null||pending!=null)return say(src,"Stop the performance before flipping decorations.",false);
            Stage s=require(name);String k=key(s.scope,s.name);boolean before=DECOR_FLIPS.contains(k);
            if(before)DECOR_FLIPS.remove(k);else DECOR_FLIPS.add(k);
            try{save();}catch(IOException failure){if(before)DECOR_FLIPS.add(k);else DECOR_FLIPS.remove(k);throw failure;}
            return say(src,"All decor facing "+(before?"restored":"flipped 180°")+"; stage and projections unchanged.",true);
        }catch(Exception failure){return say(src,failure.getMessage(),false);}
    }
    private static int decorPreview(FabricClientCommandSource src,String name){
        try{
            if(stage!=null||pending!=null)return say(src,"Stop the current stage performance before previewing decorations.",false);
            Stage s=require(name);
            if(!decorReady(s))return say(src,"Map stage, backdrop and upper/mirror corners before previewing decorations.",false);
            if(decorPreviewVisible()&&decorPreview.equalsIgnoreCase(s.name)){hideDecorPreview();return say(src,"Stage decorations hidden.",true);}
            preview="";previewWorld=null;decorPreview=s.name;decorWorld=Minecraft.getInstance().level;
            return say(src,"Stage decorations and mirror visible. No audio or performance started. /amap stageshow decor stop hides them.",true);
        }catch(Exception e){return say(src,e.getMessage(),false);}
    }
    /** Decorations belong to the mapped theatre, not the separate Tower show. */
    public static LiteralArgumentBuilder<FabricClientCommandSource> decorCommands(){
        var branch=ClientCommands.literal("decor").requires(s->PartyGamesClient.authorizedDeveloper());
        branch.then(namedCommand("preview",PartyStageShow::decorPreview));
        branch.then(namedCommand("flip",PartyStageShow::flipDecor));
        for(String command:List.of("stop","hide","clear"))branch.then(ClientCommands.literal(command).executes(c->{hideDecorPreview();return say(c.getSource(),"Stage decoration preview hidden.",true);}));
        return branch;
    }
    private static int saveWarp(FabricClientCommandSource src,String name,String warp){
        try{Stage s=require(name);String value=warp.equalsIgnoreCase("none")?"":warp;commit(s.withWarp(value),false);
            return say(src,value.isBlank()?"Removed arrival warp for "+s.name+".":"Saved arrival warp /warp "+value+" for "+s.name+".",true);
        }catch(Exception e){return say(src,e.getMessage(),false);}
    }
    private static int schedule(FabricClientCommandSource src,String name){
        try{Stage s=require(name);
            if(!s.ready())return say(src,"Finish mapping all theatre zones and viewer before scheduling.",false);
            if(s.warp.isBlank())return say(src,"Set the arrival warp with /amap stageshow warp "+s.name+" <warp> first.",false);
            if(s.reference.equals("villains")){for(String ref:VARIANTS)if(!installed(ref))return say(src,"Install all stage reference variants first.",false);}
            else if(!installed(s.reference))return say(src,"Install the selected stage reference first.",false);
            return ShowSchedule.schedule("theatre","Disney Villains: Unfairly Ever After",s.name,s.warp,src,()->{
                if(stage!=null||pending!=null||PartyNightShow.active()||PartyParade.active()){notice("The scheduled stage show could not start because another show is running.");return;}
                request(src,s.name,null,false);
            },PartyGamesRelayClient::sendStageShowEvent);
        }catch(Exception e){return say(src,e.getMessage(),false);}
    }
    public static LiteralArgumentBuilder<FabricClientCommandSource> commands(){
        var root=ClientCommands.literal("stageshow");
        root.then(ClientCommands.literal("guide").executes(c->say(c.getSource(),"/amap stageshow create <name>, then stage|backdrop|upper pos1 and pos2, facing <direction>, viewer, warp <name> <warp>, decor preview, preview, test, start or schedule (30 minutes). Spectators: watch on.",true)));
        root.then(ClientCommands.literal("create").requires(s->PartyGamesClient.authorizedDeveloper()).then(ClientCommands.argument("name",StringArgumentType.word())
            .executes(c->create(c.getSource(),StringArgumentType.getString(c,"name"),"villains")).then(ClientCommands.argument("reference",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(REFERENCES,b)).executes(c->create(c.getSource(),StringArgumentType.getString(c,"name"),StringArgumentType.getString(c,"reference"))))));
        for(String zone:List.of("stage","backdrop","upper","mirror")){
            String z=zone.equals("mirror")?"upper":zone;var branch=ClientCommands.literal(zone).requires(s->PartyGamesClient.authorizedDeveloper());
            branch.then(namedCommand("pos1",(src,name)->corner(src,name,z,true)));branch.then(namedCommand("pos2",(src,name)->corner(src,name,z,false)));
            if(zone.equals("mirror")){
                branch.then(namedCommand("set",PartyStageShow::setMirror));
                branch.then(namedCommand("clear",PartyStageShow::clearMirror));
                branch.then(namedCommand("status",PartyStageShow::mirrorStatus));
                var size=ClientCommands.argument("scale",DoubleArgumentType.doubleArg(.1,64))
                    .executes(c->sizeMirror(c.getSource(),"",DoubleArgumentType.getDouble(c,"scale")))
                    .then(ClientCommands.argument("name",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(names(),b))
                        .executes(c->sizeMirror(c.getSource(),StringArgumentType.getString(c,"name"),DoubleArgumentType.getDouble(c,"scale"))));
                branch.then(ClientCommands.literal("size").then(size));
                for(String rotation:List.of("rotate","yaw","pitch","roll")){
                    var degrees=ClientCommands.argument("degrees",DoubleArgumentType.doubleArg(-360,360)).executes(c->rotateMirror(c.getSource(),"",rotation,DoubleArgumentType.getDouble(c,"degrees"))).then(ClientCommands.argument("name",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(names(),b)).executes(c->rotateMirror(c.getSource(),StringArgumentType.getString(c,"name"),rotation,DoubleArgumentType.getDouble(c,"degrees"))));
                    branch.then(ClientCommands.literal(rotation).then(degrees));
                }
            }
            root.then(branch);
        }
        var facing=ClientCommands.literal("facing").requires(s->PartyGamesClient.authorizedDeveloper());
        for(var f:PartyNightShowSetup.Facing.values())facing.then(namedCommand(f.name().toLowerCase(Locale.ROOT),(src,name)->update(src,name,s->s.face(f))));root.then(facing);
        root.then(namedCommand("viewer",(src,name)->update(src,name,s->s.view(feet()))).requires(s->PartyGamesClient.authorizedDeveloper()));
        root.then(namedCommand("use",(src,name)->update(src,name,s->s)).requires(s->PartyGamesClient.authorizedDeveloper()));
        root.then(namedCommand("preview",(src,name)->{try{Stage s=require(name);preview=s.name;previewWorld=Minecraft.getInstance().level;return say(src,"Stage (green), backdrop (cyan), upper (magenta), viewer (gold) visible. Hide with /amap stageshow hide.",true);}catch(Exception e){return say(src,e.getMessage(),false);}}).requires(s->PartyGamesClient.authorizedDeveloper()));
        root.then(decorCommands());
        root.then(ClientCommands.literal("warp").requires(s->PartyGamesClient.authorizedDeveloper()).then(ClientCommands.argument("value",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(names(),b)).executes(c->saveWarp(c.getSource(),"",StringArgumentType.getString(c,"value"))).then(ClientCommands.argument("warp",StringArgumentType.word()).executes(c->saveWarp(c.getSource(),StringArgumentType.getString(c,"value"),StringArgumentType.getString(c,"warp"))))));
        root.then(namedCommand("schedule",PartyStageShow::schedule).requires(s->PartyGamesClient.authorizedDeveloper()));
        root.then(namedCommand("announce",PartyStageShow::schedule).requires(s->PartyGamesClient.authorizedDeveloper()));
        root.then(ClientCommands.literal("cancelschedule").requires(s->PartyGamesClient.authorizedDeveloper()).executes(c->ShowSchedule.cancel("theatre",c.getSource())));
        root.then(ClientCommands.literal("skiptimer").requires(s->PartyGamesClient.authorizedDeveloper()).executes(c->ShowSchedule.skip("theatre",c.getSource())));
        root.then(ClientCommands.literal("hide").requires(s->PartyGamesClient.authorizedDeveloper()).executes(c->{preview="";previewWorld=null;hideDecorPreview();return say(c.getSource(),"Theatre outline and decoration preview hidden.",true);}));
        root.then(ClientCommands.literal("list").executes(c->{for(String name:names()){Stage s=named(name);c.getSource().sendFeedback(Component.literal("§e"+name+" • "+(s.ready()?"ready":"not fully mapped")+" • warp "+(s.warp.isBlank()?"not set":s.warp)));}return 1;}));
        var reference=ClientCommands.literal("reference").requires(s->PartyGamesClient.authorizedDeveloper());
        for(String r:REFERENCES)reference.then(namedCommand(r,(src,name)->update(src,name,s->s.ref(r))));root.then(reference);
        root.then(namedCommand("clear",(src,name)->{
            try{Stage s=require(name);String k=key(s.scope,s.name),before=SELECTED.get(s.scope);STAGES.remove(k);MirrorModel previousMirror=MIRRORS.remove(k);boolean flipped=DECOR_FLIPS.remove(k);if(s.name.equals(before))SELECTED.remove(s.scope);try{save();}catch(IOException e){STAGES.put(k,s);if(previousMirror!=null)MIRRORS.put(k,previousMirror);if(flipped)DECOR_FLIPS.add(k);if(before!=null)SELECTED.put(s.scope,before);throw e;}if(preview.equals(s.name))preview="";if(decorPreview.equalsIgnoreCase(s.name))hideDecorPreview();return say(src,"Removed mapped theatre. World unchanged.",true);}catch(Exception e){return say(src,e.getMessage(),false);}
        }).requires(s->PartyGamesClient.authorizedDeveloper()));
        for(boolean test:new boolean[]{true,false}){
            var branch=ClientCommands.literal(test?"test":"start").requires(s->PartyGamesClient.authorizedDeveloper()).executes(c->request(c.getSource(),"",null,test));
            var arg=ClientCommands.argument("name",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(names(),b)).executes(c->request(c.getSource(),StringArgumentType.getString(c,"name"),null,test));
            arg.then(ClientCommands.argument("variant",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(REFERENCES,b)).executes(c->request(c.getSource(),StringArgumentType.getString(c,"name"),StringArgumentType.getString(c,"variant"),test)));
            root.then(branch.then(arg));
        }
        root.then(ClientCommands.literal("stop").executes(c->{if(stage==null&&pending==null){if(decorPreviewVisible()){hideDecorPreview();return say(c.getSource(),"Stage decoration preview hidden.",true);}return say(c.getSource(),"No stage show running.",false);}if(stage!=null){if(shared&&!remote)publish(false);if(remote)ignored=session;clear(true);}pending=null;return say(c.getSource(),"Stage show stopped.",true);}));
        root.then(ClientCommands.literal("status").executes(c->say(c.getSource(),stage!=null?"Stage show "+stage.name+" ("+Math.max(0,elapsed()/1000)+" / "+expectedDuration/1000+"s)":pending!=null?"Stage show reference loading.":"Stage show idle.",true)));
        root.then(ClientCommands.literal("watch").then(ClientCommands.literal("on").executes(c->{setWatch(true);return say(c.getSource(),"Stage show viewing enabled.",true);})).then(ClientCommands.literal("off").executes(c->{setWatch(false);return say(c.getSource(),"Stage show viewing disabled.",true);})));
        root.then(ClientCommands.literal("effects").then(ClientCommands.literal("low").executes(c->{reduced=true;return say(c.getSource(),"Reduced stage projection effects.",true);})).then(ClientCommands.literal("full").executes(c->{reduced=false;return say(c.getSource(),"Full stage projection effects.",true);})));
        return root;
    }
    private static Identifier referencePath(String ref,boolean gzip){return Identifier.fromNamespaceAndPath("partygames","stages/"+ref+".json"+(gzip?".gz":""));}
    private static boolean installed(String ref){var resources=Minecraft.getInstance().getResourceManager();return resources.getResource(referencePath(ref,false)).isPresent()||resources.getResource(referencePath(ref,true)).isPresent();}
    private static String choose(Stage s,String ref){
        if(!ref.equals("villains")){if(!installed(ref))throw new IllegalArgumentException("Requested stage reference isn't installed.");return ref;}
        for(String value:VARIANTS)if(!installed(value))throw new IllegalArgumentException("All three show references must be installed before random playback.");
        return StageShowFrames.nextVariant(VARIANTS,LAST_VARIANTS.get(key(s.scope,s.name)),bound->java.util.concurrent.ThreadLocalRandom.current().nextInt(bound));
    }
    private static int request(FabricClientCommandSource src,String name,String forced,boolean test){
        try{
            Stage s=require(name);if(!s.ready())return say(src,"Map stage, backdrop and upper corners, facing and viewer before starting.",false);
            if(!test&&PartyGamesRelayClient.isConnected()&&!PartyGamesRelayClient.isHost())return say(src,"Party host starts the shared show. Use test for local rehearsal.",false);
            if(PartyParade.active()||PartyNightShow.active())return say(src,"Stop the other active show first.",false);
            String selected=choose(s,forced==null?s.reference:variantOrThrow(forced));
            if(stage!=null){if(shared&&!remote)publish(false);clear(true);}
            preview="";hideDecorPreview();pending=new Pending(s,selected,Minecraft.getInstance().level,test);ensureData(selected);
            if(CACHE.containsKey(selected)){beginPending();return say(src,"Stage performance starts in four seconds.",true);}
            return say(src,"Loading the installed stage reference.",true);
        }catch(Exception e){return say(src,e.getMessage(),false);}
    }
    private static void ensureData(String ref){
        if(CACHE.containsKey(ref)||loading!=null)return;
        var resources=Minecraft.getInstance().getResourceManager();loadingVariant=ref;
        loading=CompletableFuture.supplyAsync(()->{
            try{
                var r=resources.getResource(referencePath(ref,false));if(r.isPresent())try(var in=r.get().open()){return StageShowFrames.read(in);}
                var gz=resources.getResource(referencePath(ref,true));if(gz.isPresent())try(var in=new GZIPInputStream(gz.get().open())){return StageShowFrames.read(in);}
                throw new IOException("Missing stage reference");
            }catch(IOException e){throw new java.util.concurrent.CompletionException(e);}
        });
    }
    private static boolean audioPresent(StageShowFrames.Data d){
        return Minecraft.getInstance().getResourceManager().getResource(Identifier.fromNamespaceAndPath("partygames","sounds/"+d.audio()+".ogg")).isPresent();
    }
    private static void beginPending(){
        Pending p=pending;if(p==null)return;StageShowFrames.Data d=CACHE.get(p.variant);
        if(d==null){ensureData(p.variant);return;}pending=null;
        if(p.world!=Minecraft.getInstance().level||!inWorld(p.stage)||(!p.test&&PartyGamesRelayClient.isConnected()&&!PartyGamesRelayClient.isHost()))return;
        if(!audioPresent(d)){notice("The installed stage soundtrack is missing.");return;}
        install(p.stage,p.variant,UUID.randomUUID().toString(),System.currentTimeMillis()+COUNTDOWN,false,!p.test&&PartyGamesRelayClient.isConnected(),PartyGamesRelayClient.playerId(),d.durationMs());
        LAST_VARIANTS.put(key(p.stage.scope,p.stage.name),p.variant);try{save();}catch(IOException ignored){}publish(true);
    }
    private static void install(Stage next,String ref,String id,long start,boolean guest,boolean party,String host,long duration){
        clear(true);hideDecorPreview();stage=next;variant=ref;session=id;startAt=start;remote=guest;shared=party;owner=host;expectedDuration=duration;world=Minecraft.getInstance().level;
        audioAttempted=false;sequence=lastSequence=0;ticks=0;data=CACHE.get(ref);ensureData(ref);
    }
    private static long elapsed(){return System.currentTimeMillis()-startAt;}
    public static boolean active(){return stage!=null;}
    private static boolean previewVisible(){return !preview.isBlank()&&previewWorld==Minecraft.getInstance().level;}
    public static boolean visible(){return previewVisible()||decorPreviewVisible()||stage!=null;}
    private static void retire(String id){if(id==null||id.isEmpty())return;RETIRED.add(id);while(RETIRED.size()>40)RETIRED.remove(RETIRED.iterator().next());}
    private static void clear(boolean remember){
        if(remember)retire(session);if(sound!=null){try{Minecraft.getInstance().getSoundManager().stop(sound);}catch(RuntimeException ignored){}sound=null;}
        stage=null;data=null;world=null;session=owner=variant="";shared=remote=false;ACTORS.clear();nativeFrame=null;actorWorld=null;actorSession="";
    }
    private static void publish(boolean active){
        if(!shared||remote||stage==null||!PartyGamesRelayClient.isHost())return;
        var j=new JsonObject();j.addProperty("session",session);j.addProperty("active",active);j.addProperty("seq",++sequence);j.addProperty("elapsed",elapsed());
        if(active){j.add("stage",encode(stage));j.addProperty("variant",variant);j.addProperty("durationMs",expectedDuration);}PartyGamesRelayClient.sendStageShowEvent(j);
    }
    private static boolean host(String actor){return PartyGamesRelayClient.players().stream().anyMatch(p->p.host()&&p.id().equals(actor));}
    public static void receive(String actor,JsonObject j){
        if(ShowSchedule.receive("theatre",actor,j))return;
        if(!opted||actor==null||actor.equals(PartyGamesRelayClient.playerId())||!PartyGamesRelayClient.isConnected()||!host(actor)||j==null)return;
        try{
            String id=j.get("session").getAsString();UUID.fromString(id);if(RETIRED.contains(id)||ignored.equals(id))return;
            long seq=j.get("seq").getAsLong();if(seq<1||seq>1_000_000)return;
            boolean same=stage!=null&&remote&&owner.equals(actor)&&session.equals(id);if(same&&seq<=lastSequence)return;
            if(!j.get("active").getAsBoolean()){if(same)clear(true);else retire(id);return;}
            String ref=variantOrThrow(j.get("variant").getAsString());long duration=j.get("durationMs").getAsLong();if(ref.equals("villains")||duration<1||duration>StageShowFrames.MAX_DURATION_MS||!installed(ref))return;
            long age=j.get("elapsed").getAsLong(),corrected=StageShowFrames.reconcileStart(startAt,System.currentTimeMillis(),age,duration,!same);
            if(!same){
                if(stage!=null&&!remote||PartyNightShow.active()||PartyParade.active())return;
                Stage s=decode(j.getAsJsonObject("stage"),scope());if(!inWorld(s)||!s.ready())return;
                pending=null;install(s,ref,id,corrected,true,true,actor,duration);
            }else{if(!variant.equals(ref)||duration!=expectedDuration)return;startAt=corrected;}
            lastSequence=seq;
        }catch(RuntimeException ignored){}
    }
    private static final class ShowSound extends AbstractTickableSoundInstance{
        final String id=session;final long duration=expectedDuration;
        ShowSound(String track){super(SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath("partygames",track)),SoundSource.RECORDS,RandomSource.create());looping=false;relative=true;attenuation=SoundInstance.Attenuation.NONE;volume=1;pitch=1;x=y=z=0;}
        @Override public void tick(){if(stage==null||!id.equals(session)||elapsed()>duration+500)stop();}
    }
    private static void audio(long ms){
        if(audioAttempted||ms<0||data==null)return;audioAttempted=true;
        // SoundManager cannot seek; never restart the soundtrack at the wrong timestamp for a late joiner.
        if(ms>900){if(remote)notice("Joined the visuals in progress; soundtrack begins with the next full performance.");return;}
        if(!audioPresent(data))return;
        try{sound=new ShowSound(data.audio());Minecraft.getInstance().getSoundManager().play(sound);}catch(RuntimeException ignored){}
    }
    public static void tick(){
        var c=Minecraft.getInstance();if(cachedMirrorWorld!=c.level){cachedMirror=null;cachedMirrorWorld=null;cachedMirrorStack=ItemStack.EMPTY;mirrorRetryAt=0;}if(previewWorld!=c.level)preview="";if(decorWorld!=c.level)hideDecorPreview();if(pending!=null&&pending.world!=c.level)pending=null;
        if(loading!=null&&loading.isDone()){
            String ref=loadingVariant;try{StageShowFrames.Data d=loading.join();CACHE.put(ref,d);}
            catch(RuntimeException e){if(pending!=null&&pending.variant.equals(ref)){pending=null;notice("Stage show reference could not be loaded.");}
                if(stage!=null&&variant.equals(ref)){if(shared&&!remote)publish(false);clear(true);notice("Stage show reference could not be loaded.");}}
            finally{loading=null;loadingVariant="";}
        }
        if(pending!=null)beginPending();
        if(stage==null)return;
        if(world!=c.level||c.level==null||shared&&!PartyGamesRelayClient.isConnected()||remote&&!host(owner)||shared&&!remote&&!PartyGamesRelayClient.isHost()){clear(true);return;}
        if(data==null){data=CACHE.get(variant);ensureData(variant);if(data!=null&&data.durationMs()!=expectedDuration){clear(true);notice("Stage show data differs from the host. Update your mod.");return;}}
        long ms=elapsed();if(ms>=expectedDuration){if(!remote)publish(false);clear(true);notice("Stage performance finished.");return;}
        audio(ms);if(!remote&&++ticks>=80){ticks=0;publish(true);}
    }

    private static void line(VertexConsumer out,PoseStack.Pose pose,double x,double y,double z,double X,double Y,double Z,int color,float width){
        double dx=X-x,dy=Y-y,dz=Z-z,n=Math.sqrt(dx*dx+dy*dy+dz*dz);if(n<.0001)return;
        out.addVertex(pose,(float)x,(float)y,(float)z).setColor(color).setNormal(pose,(float)(dx/n),(float)(dy/n),(float)(dz/n)).setLineWidth(width);
        out.addVertex(pose,(float)X,(float)Y,(float)Z).setColor(color).setNormal(pose,(float)(dx/n),(float)(dy/n),(float)(dz/n)).setLineWidth(width);
    }
    private static void outline(VertexConsumer out,PoseStack.Pose p,Bounds b,int color){
        if(b==null)return;double x=b.minX(),y=b.minY(),z=b.minZ(),X=b.maxX(),Y=b.maxY(),Z=b.maxZ();
        for(double h:new double[]{y,Y}){line(out,p,x,h,z,X,h,z,color,4);line(out,p,X,h,z,X,h,Z,color,4);line(out,p,X,h,Z,x,h,Z,color,4);line(out,p,x,h,Z,x,h,z,color,4);}
        for(double a:new double[]{x,X})for(double c:new double[]{z,Z})line(out,p,a,y,c,a,Y,c,color,4);
    }
    private static void showPreview(LevelRenderContext ctx,PoseStack stack){
        if(!previewVisible())return;Stage s=named(preview);if(!inWorld(s))return;
        var player=Minecraft.getInstance().player;if(player==null)return;
        Point origin=s.floor!=null?s.floor.center():s.backdrop!=null?s.backdrop.center():s.upper!=null?s.upper.center():s.viewer;
        if(origin!=null&&player.distanceToSqr(origin.x,origin.y,origin.z)>384*384)return;
        ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.lines(),(p,out)->{
            outline(out,p,s.floor,0xff57ff85);outline(out,p,s.backdrop,0xff50dcff);outline(out,p,s.upper,0xffef5dff);
            if(s.viewer!=null){Point v=s.viewer;line(out,p,v.x-.5,v.y+.1,v.z,v.x+.5,v.y+.1,v.z,0xffffd350,5);line(out,p,v.x,v.y+.1,v.z-.5,v.x,v.y+.1,v.z+.5,0xffffd350,5);line(out,p,v.x,v.y,v.z,v.x,v.y+2,v.z,0xffffd350,5);}
        });
    }
    static String wardrobeKey(String role){return "stage_"+role.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]","_");}
    private static Point actorPosition(Stage s,StageShowFrames.Actor a){
        double y=s.floor.minY()+1+a.y()*Math.max(0,s.floor.height()-1);
        return s.floor.at(s.facing,.04+.92*a.x(),y,.04+.92*a.z());
    }
    static float actorYaw(PartyNightShowSetup.Facing f,double cueYaw){
        return (float)(Math.toDegrees(Math.atan2(-f.dx(),f.dz()))+cueYaw);
    }
    /** Native local-only display players, using the exact projection-frame cue interpolation. */
    public static void extract(LevelRenderState state){
        var mc=Minecraft.getInstance();nativeFrame=null;
        if(actorWorld!=mc.level||!actorSession.equals(session)){ACTORS.clear();actorWorld=mc.level;actorSession=session;}
        Stage s=stage;StageShowFrames.Data ref=data;
        if(mc.level==null||mc.player==null||s==null||ref==null||world!=mc.level||s.floor==null){ACTORS.clear();return;}
        long ms=elapsed();Point origin=s.floor.center();
        if(ms<0||ms>=ref.durationMs()||mc.player.distanceToSqr(origin.x,origin.y,origin.z)>384*384){ACTORS.clear();return;}
        StageShowFrames.Pair pair=ref.pair(ms);Set<String> keep=new HashSet<>(),rendered=new HashSet<>();
        for(StageShowFrames.Actor previous:pair.a().actors()){
            StageShowFrames.Actor a=StageShowFrames.actorAt(previous,pair.b().actors(),pair.fraction());
            keep.add(a.id());
            try{
                String role=wardrobeKey(a.role()); StageAvatar cached=ACTORS.get(a.id());
                if(cached==null||!cached.role.equals(role)){
                    PartyNpcPet npc=new PartyNpcPet(mc.level,"wardrobe_"+role);
                    npc.setId(-310000-Math.floorMod(a.id().hashCode(),20000));
                    cached=new StageAvatar(role,npc);ACTORS.put(a.id(),cached);
                }
                PartyNpcPet npc=cached.npc;Point pos=actorPosition(s,a);
                float yaw=actorYaw(s.facing,a.yaw()),size=(float)(a.height()/1.8);
                npc.setPos(pos.x,pos.y,pos.z);npc.setPose(Pose.STANDING);
                npc.setYRot(yaw);npc.yBodyRot=yaw;npc.setYHeadRot(yaw);
                float speaking=pair.a().actors().size()==1?ref.speechAt(ms):0f;
                double speechPhase=ms*.016+a.id().hashCode()*.01;
                npc.setXRot((float)(Math.sin(speechPhase)*10*speaking));npc.attackAnim=0;
                var extracted=mc.getEntityRenderDispatcher().extractEntity(npc,1f);
                if(!(extracted instanceof AvatarRenderState avatar))continue;
                avatar.x=pos.x;avatar.y=pos.y;avatar.z=pos.z;avatar.lightCoords=FULL_BRIGHT;avatar.nameTag=null;
                avatar.scale=size;avatar.bodyRot=yaw;avatar.yRot=(float)(Math.sin(speechPhase*.73)*9*speaking);
                // Cue arms-up means both empty arms raised. No real equipment or actions are sent.
                if(a.armsUp()){
                    avatar.leftArmPose=HumanoidModel.ArmPose.THROW_TRIDENT;
                    avatar.rightArmPose=HumanoidModel.ArmPose.THROW_TRIDENT;avatar.attackTime=0;
                }
                StageShowFrames.Actor next=pair.b().actors().stream().filter(v->v.id().equals(a.id())).findFirst().orElse(previous);
                Point before=actorPosition(s,previous),after=actorPosition(s,next);
                double distance=Math.hypot(after.x-before.x,after.z-before.z),seconds=Math.max(.05,(pair.b().t()-pair.a().t())/1000d);
                double speed=distance/seconds;
                float stride=distance<.025?0:(float)Math.max(.52,Math.min(1.1,speed*.72+.35));
                float phase=(float)(ms*.012);avatar.walkAnimationSpeed=stride;avatar.walkAnimationPos=phase;
                if(stride>0)avatar.y+=Math.abs(Math.sin(phase*.6662f))*stride*.055*size;
                state.entityRenderStates.add(avatar);rendered.add(a.id());
            }catch(RuntimeException modelFailure){/* The procedural actor remains visible if native extraction fails. */}
        }
        ACTORS.keySet().retainAll(keep);
        nativeFrame=new NativeFrame(s,session,ref,ms,Set.copyOf(rendered));
    }
    public static void render(LevelRenderContext ctx,PoseStack stack){
        showPreview(ctx,stack);
        Stage decorated=stage!=null?stage:decorPreviewVisible()?named(decorPreview):null;
        if(decorated!=null&&inWorld(decorated)&&decorReady(decorated))renderDecor(ctx,stack,decorated,stage!=null);
        Stage s=stage;StageShowFrames.Data ref=data;if(s==null||ref==null||s.floor==null)return;
        NativeFrame frame=nativeFrame;
        boolean sameFrame=frame!=null&&frame.stage==s&&frame.data==ref&&frame.session.equals(session);
        long ms=sameFrame?frame.ms:elapsed();if(ms<0||ms>=ref.durationMs())return;Point origin=s.floor.center();var player=Minecraft.getInstance().player;
        Set<String> nativeIds=sameFrame?frame.ids:Set.of();
        if(player==null||player.distanceToSqr(origin.x,origin.y,origin.z)>384*384)return;
        final StageShowFrames.Pair pair=ref.pair(ms);final boolean low=reduced;
        float nx=s.facing.dx(),nz=s.facing.dz(),rx=nz,rz=-nx;
        stack.pushPose();stack.translate(origin.x,origin.y,origin.z);
        ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entityTranslucent(CANVAS),(p,out)->{
            projection(out,p,s.backdrop,s.facing,origin,pair.a().backdrop(),pair.b().backdrop(),pair.fraction(),rx,rz,nx,nz,low);
            projection(out,p,s.upper,s.facing,origin,pair.a().upper(),pair.b().upper(),pair.fraction(),rx,rz,nx,nz,low);
            for(StageShowFrames.Actor a:pair.a().actors())if(!nativeIds.contains(a.id()))actor(out,p,s,origin,StageShowFrames.actorAt(a,pair.b().actors(),pair.fraction()),ms,rx,rz,nx,nz);
        });
        stack.popPose();
    }
    /**
     * Static architectural accents based on the supplied theatre's oval mirror, portrait frames and gold arch.
     * Render solid trim behind the existing projection plane during performance; preview glass is never rendered during a show.
     */
    private static boolean renderMirror(LevelRenderContext ctx,PoseStack stack,Stage s,Point origin,boolean running){
        MirrorModel model=mirror(s);if(model==null||s.upper==null)return false;
        var mc=Minecraft.getInstance();if(mc.level==null)return false;
        if(!model.equals(cachedMirror)||cachedMirrorWorld!=mc.level){
            cachedMirror=model;cachedMirrorWorld=mc.level;cachedMirrorStack=ItemStack.EMPTY;mirrorRetryAt=0;
        }
        if(cachedMirrorStack.isEmpty()&&System.currentTimeMillis()>=mirrorRetryAt){
            cachedMirrorStack=HeldModel.decode(model.stack,model.item);mirrorRetryAt=System.currentTimeMillis()+2000;
        }
        if(cachedMirrorStack.isEmpty())return false;
        float nx=s.facing.dx(),nz=s.facing.dz();
        // Keep the item behind the projected picture during playback, using a conservative model depth.
        // Preview is centered on the upper front plane with a tiny audience-facing offset.
        double d=running?-(model.size*.55+.08):.10;
        Point point=s.upper.at(s.facing,.5,s.upper.minY()+s.upper.height()*.48,0);
        var item=new ItemStackRenderState();
        try{
            mc.getItemModelResolver().updateForTopItem(item,cachedMirrorStack,ItemDisplayContext.FIXED,mc.level,null,0);
            stack.pushPose();
            try{
                stack.translate(point.x-origin.x+d*nx,point.y-origin.y,point.z-origin.z+d*nz);
                stack.mulPose(Axis.YP.rotationDegrees((float)Math.toDegrees(Math.atan2(nx,nz))+model.yaw+(decorFlipped(s)?180f:0f)));
                stack.mulPose(Axis.XP.rotationDegrees(model.pitch));stack.mulPose(Axis.ZP.rotationDegrees(model.roll));
                stack.scale(model.size,model.size,model.size);
                item.submit(stack,ctx.submitNodeCollector(),FULL_BRIGHT,OverlayTexture.NO_OVERLAY,0);
            }finally{stack.popPose();}
            return true;
        }catch(RuntimeException malformedModel){return false;}
    }
    private static void renderDecor(LevelRenderContext ctx,PoseStack stack,Stage s,boolean running){
        Point origin=s.floor.center();var player=Minecraft.getInstance().player;
        if(player==null||player.distanceToSqr(origin.x,origin.y,origin.z)>384*384)return;
        float flip=decorFlipped(s)?-1f:1f;
        float nx=s.facing.dx()*flip,nz=s.facing.dz()*flip,rx=nz,rz=-nx;
        stack.pushPose();stack.translate(origin.x,origin.y,origin.z);
        final boolean customMirror=renderMirror(ctx,stack,s,origin,running);
        ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entitySolid(CANVAS),(p,out)->{
            // Lower arch is outside the mapped panel edges. Upper portrait trim sits behind projection in a show.
            double bw=s.backdrop.width(s.facing),bh=s.backdrop.height(),uw=s.upper.width(s.facing),uh=s.upper.height();
            Point bc=s.backdrop.at(s.facing,.5,s.backdrop.minY(),0),uc=s.upper.at(s.facing,.5,s.upper.minY()+uh*.48,0);
            float bx=(float)(bc.x-origin.x),by=(float)(bc.y-origin.y),bz=(float)(bc.z-origin.z);
            float ux=(float)(uc.x-origin.x),uy=(float)(uc.y-origin.y),uz=(float)(uc.z-origin.z);
            float trim=(float)Math.max(.07,Math.min(.34,Math.min(bw,bh)*.021));
            float archW=(float)(bw*.51),archTop=(float)(bh*1.025),shoulder=(float)(bh*.81);
            float archRise=archTop-shoulder;
            for(int side:new int[]{-1,1}){
                box(out,p,bx,by,bz,side*(archW+trim),shoulder*.5f,.02f,trim*2,shoulder*.5f,trim*.85f,rx,rz,nx,nz,0xff26182e);
                box(out,p,bx,by,bz,side*archW,shoulder*.5f,.06f,trim*.50f,shoulder*.5f,trim*.48f,rx,rz,nx,nz,0xffae8350);
                box(out,p,bx,by,bz,side*(archW+trim),trim*.85f,.12f,trim*3,trim*.85f,trim*1.25f,rx,rz,nx,nz,0xff493041);
            }
            for(int i=0;i<36;i++){
                double a=Math.PI*i/36,b=Math.PI*(i+1)/36;
                float x=(float)(archW*Math.cos(a)),y=shoulder+(float)(archRise*Math.sin(a)),X=(float)(archW*Math.cos(b)),Y=shoulder+(float)(archRise*Math.sin(b));
                float d=(running?-.04f:.035f)*flip;
                ribbon(out,p,bx,by,bz,x,y,X,Y,trim*2.2f,d,rx,rz,nx,nz,0xff291b34);
                ribbon(out,p,bx,by,bz,x,y,X,Y,trim*.46f,d+.01f,rx,rz,nx,nz,i%3==0?0xffd9b46b:0xff9e7748);
            }
            float mw=(float)Math.max(.16,Math.min(uw*.115,uh*.38)),mh=(float)(uh*.43);
            float gold=(float)Math.max(.045,Math.min(mw,mh)*.09),frameDepth=(running?-.045f:.075f)*flip;
            // The oval opening remains clear for the existing upper projection.
            if(!customMirror)for(int i=0;i<48;i++){
                double a=i*Math.PI*2/48,b=(i+1)*Math.PI*2/48;
                float x=mw*(float)Math.cos(a),y=mh*(float)Math.sin(a),X=mw*(float)Math.cos(b),Y=mh*(float)Math.sin(b);
                if(!running){
                    float d=frameDepth-.018f,cx=ux+d*nx,cz=uz+d*nz;
                    int glass=shade(0xff293345,.75f+(float)(.22*Math.sin(a)));
                    face(out,p,cx,uy,cz,cx+x*rx,uy+y,cz+x*rz,cx+X*rx,uy+Y,cz+X*rz,cx,uy,cz,nx,0,nz,glass);
                }
                ribbon(out,p,ux,uy,uz,x,y,X,Y,gold*2.1f,frameDepth,rx,rz,nx,nz,0xff35223d);
                ribbon(out,p,ux,uy,uz,x,y,X,Y,gold*.82f,frameDepth+.004f,rx,rz,nx,nz,i%4==0?0xffd3a75c:0xff9d733d);
                if(i%6==0)box(out,p,ux,uy,uz,x,y,frameDepth+.012f,gold*.72f,gold*.72f,gold*.42f,rx,rz,nx,nz,0xffc5a269);
            }
            // Curved portrait gallery surrounding the central mirror, matching the broad visual arrangement.
            float portraitW=(float)Math.min(uw*.071,uh*.21),portraitH=(float)(uh*.20);
            for(int side:new int[]{-1,1})for(int i=0;i<3;i++){
                float px=side*(float)(uw*(.23+i*.108)),py=(float)(uh*(.07+(i%2)*.17));
                portrait(out,p,ux,uy,uz,px,py,portraitW,portraitH,side*(12+i*8),gold*.58f,frameDepth,rx,rz,nx,nz,!running);
            }
            // Low, flanking theatre plinths stay clear of the main acting space.
            float plinth=(float)Math.max(.08,Math.min(.45,s.floor.width(s.facing)*.035));
            for(double u:new double[]{.035,.965}){
                Point a=s.floor.at(s.facing,u,s.floor.minY()+1,.90);
                box(out,p,(float)(a.x-origin.x),(float)(a.y-origin.y),(float)(a.z-origin.z),0,plinth*.6f,0,plinth,plinth*.6f,plinth,rx,rz,nx,nz,0xff281c36);
                box(out,p,(float)(a.x-origin.x),(float)(a.y-origin.y),(float)(a.z-origin.z),0,plinth*1.25f,0,plinth*.72f,plinth*.12f,plinth*.72f,rx,rz,nx,nz,0xffb18b50);
            }
        });
        stack.popPose();
    }
    private static void portrait(VertexConsumer out,PoseStack.Pose p,float x,float y,float z,float cx,float cy,float w,float h,float degrees,float t,float d,float rx,float rz,float nx,float nz,boolean glass){
        double a=Math.toRadians(degrees);float c=(float)Math.cos(a),s=(float)Math.sin(a);
        float[] xx=new float[4],yy=new float[4];float[] u={-w,w,w,-w},v={-h,-h,h,h};
        for(int i=0;i<4;i++){xx[i]=cx+u[i]*c-v[i]*s;yy[i]=cy+u[i]*s+v[i]*c;}
        if(glass)face(out,p,x+xx[0]*rx+d*nx,y+yy[0],z+xx[0]*rz+d*nz,x+xx[1]*rx+d*nx,y+yy[1],z+xx[1]*rz+d*nz,x+xx[2]*rx+d*nx,y+yy[2],z+xx[2]*rz+d*nz,x+xx[3]*rx+d*nx,y+yy[3],z+xx[3]*rz+d*nz,nx,0,nz,0xff241d37);
        for(int i=0;i<4;i++){int j=(i+1)%4;ribbon(out,p,x,y,z,xx[i],yy[i],xx[j],yy[j],t*2,d+.005f,rx,rz,nx,nz,0xff4d3155);ribbon(out,p,x,y,z,xx[i],yy[i],xx[j],yy[j],t*.58f,d+.009f,rx,rz,nx,nz,0xffbc8d4a);}
    }
    private static void ribbon(VertexConsumer out,PoseStack.Pose p,float x,float y,float z,float u,float v,float U,float V,float width,float d,float rx,float rz,float nx,float nz,int color){
        double length=Math.hypot(U-u,V-v);if(length<.0001)return;
        float a=(float)(-(V-v)*width*.5/length),b=(float)((U-u)*width*.5/length);
        float x1=x+(u-a)*rx+d*nx,z1=z+(u-a)*rz+d*nz,x2=x+(U-a)*rx+d*nx,z2=z+(U-a)*rz+d*nz;
        float x3=x+(U+a)*rx+d*nx,z3=z+(U+a)*rz+d*nz,x4=x+(u+a)*rx+d*nx,z4=z+(u+a)*rz+d*nz;
        face(out,p,x1,y+v-b,z1,x2,y+V-b,z2,x3,y+V+b,z3,x4,y+v+b,z4,nx,0,nz,color);
    }
    private static void projection(VertexConsumer out,PoseStack.Pose p,Bounds zone,PartyNightShowSetup.Facing f,Point origin,StageShowFrames.Panel a,StageShowFrames.Panel b,double fraction,float rx,float rz,float nx,float nz,boolean low){
        if(zone==null||(a==null&&b==null))return;int w=Math.max(a==null?1:a.w(),b==null?1:b.w()),h=Math.max(a==null?1:a.h(),b==null?1:b.h());if(low){w=Math.max(1,w/2);h=Math.max(1,h/2);}double width=zone.width(f),height=zone.height();
        for(int v=0;v<h;v++)for(int u=0;u<w;u++){
            int color=StageShowFrames.panelCell(a,b,u,v,w,h,fraction);if((color&0xffffff)==0)continue;
            Point c=zone.at(f,(u+.5)/w,zone.maxY()-(v+.5)*height/h,0);
            float x=(float)(c.x-origin.x+.025*nx),y=(float)(c.y-origin.y),z=(float)(c.z-origin.z+.025*nz),hw=(float)(width/w*.502),hh=(float)(height/h*.502);
            face(out,p,x-rx*hw,y-hh,z-rz*hw,x+rx*hw,y-hh,z+rz*hw,x+rx*hw,y+hh,z+rz*hw,x-rx*hw,y+hh,z-rz*hw,nx,0,nz,0xe8000000|color);
        }
    }
    private static void actor(VertexConsumer out,PoseStack.Pose p,Stage s,Point origin,StageShowFrames.Actor a,long ms,float rx,float rz,float nx,float nz){
        Point pos=actorPosition(s,a);float x=(float)(pos.x-origin.x),y=(float)(pos.y-origin.y),z=(float)(pos.z-origin.z),scale=(float)(a.height()/1.9);
        float sin=(float)Math.sin(Math.toRadians(a.yaw())),cos=(float)Math.cos(Math.toRadians(a.yaw()));
        float R=rx*cos+nx*sin,S=rz*cos+nz*sin,N=nx*cos-rx*sin,Z=nz*cos-rz*sin;
        int primary=0xff000000|a.color(),head=0xff000000|a.headColor(),dark=shade(primary,.55f),accent=shade(primary,1.23f);
        float swing=.07f*(float)Math.sin(ms*.008+a.id().hashCode())*scale;String role=a.role().toLowerCase(Locale.ROOT);
        box(out,p,x,y,z,0,.98f*scale,0,.36f*scale,.67f*scale,.22f*scale,R,S,N,Z,primary);
        box(out,p,x,y,z,0,1.59f*scale,0,.245f*scale,.245f*scale,.245f*scale,R,S,N,Z,head);
        for(int side:new int[]{-1,1}){
            box(out,p,x,y,z,side*.18f*scale,.28f*scale,side*swing,.17f*scale,.28f*scale,.18f*scale,R,S,N,Z,dark);
            box(out,p,x,y,z,side*.48f*scale,(a.armsUp()?1.34f:.96f)*scale,-side*swing,.115f*scale,.29f*scale,.115f*scale,R,S,N,Z,accent);
            box(out,p,x,y,z,side*.48f*scale,(a.armsUp()?1.66f:.61f)*scale,-side*swing,.115f*scale,.10f*scale,.115f*scale,R,S,N,Z,head);
            // Tiny contrasting eyes sit at the front of the stylised block head.
            box(out,p,x,y,z,side*.09f*scale,1.66f*scale,.247f*scale,.032f*scale,.030f*scale,.008f*scale,R,S,N,Z,0xff392c39);
        }
        if(role.contains("cruella")){
            box(out,p,x,y,z,-.13f*scale,1.81f*scale,0,.135f*scale,.09f*scale,.27f*scale,R,S,N,Z,0xfff1eeee);
            box(out,p,x,y,z,.13f*scale,1.81f*scale,0,.135f*scale,.09f*scale,.27f*scale,R,S,N,Z,0xff201e28);
            box(out,p,x,y,z,0,.94f*scale,-.20f*scale,.40f*scale,.63f*scale,.07f*scale,R,S,N,Z,0xfff0e9dd);
        }else if(role.contains("hook")){
            box(out,p,x,y,z,0,1.80f*scale,0,.39f*scale,.06f*scale,.29f*scale,R,S,N,Z,0xff9c193d);
            box(out,p,x,y,z,0,1.90f*scale,0,.22f*scale,.10f*scale,.20f*scale,R,S,N,Z,0xffba2444);
            box(out,p,x,y,z,.27f*scale,1.99f*scale,0,.08f*scale,.24f*scale,.025f*scale,R,S,N,Z,0xffeddaff);
            box(out,p,x,y,z,-.48f*scale,.48f*scale,0,.10f*scale,.10f*scale,.10f*scale,R,S,N,Z,0xffd7dce7);
        }else if(role.contains("maleficent")){
            box(out,p,x,y,z,0,1.81f*scale,0,.25f*scale,.09f*scale,.25f*scale,R,S,N,Z,0xff201829);
            for(int side:new int[]{-1,1}){box(out,p,x,y,z,side*.19f*scale,1.98f*scale,0,.085f*scale,.20f*scale,.085f*scale,R,S,N,Z,0xff21172f);box(out,p,x,y,z,side*.27f*scale,2.17f*scale,0,.055f*scale,.12f*scale,.06f*scale,R,S,N,Z,0xff241b30);}
            box(out,p,x,y,z,0,.80f*scale,-.21f*scale,.39f*scale,.67f*scale,.07f*scale,R,S,N,Z,0xff271733);
        }else if(role.contains("queen")||role.contains("mirror")){
            box(out,p,x,y,z,0,1.84f*scale,0,.25f*scale,.08f*scale,.21f*scale,R,S,N,Z,0xffddbb53);
            for(int side:new int[]{-1,0,1})box(out,p,x,y,z,side*.17f*scale,1.96f*scale,0,.055f*scale,.09f*scale,.08f*scale,R,S,N,Z,0xffffd86d);
        }else box(out,p,x,y,z,0,1.81f*scale,0,.25f*scale,.07f*scale,.25f*scale,R,S,N,Z,dark);
    }
    private static int shade(int c,float gain){
        int r=Math.min(255,Math.round((c>>16&255)*gain)),g=Math.min(255,Math.round((c>>8&255)*gain)),b=Math.min(255,Math.round((c&255)*gain));return (c&0xff000000)|(r<<16)|(g<<8)|b;
    }
    private static void box(VertexConsumer out,PoseStack.Pose p,float X,float Y,float Z,float u,float v,float d,float w,float h,float depth,float rx,float rz,float nx,float nz,int color){
        float x=X+u*rx+d*nx,y=Y+v,z=Z+u*rz+d*nz;
        float[] xx={x-w*rx-depth*nx,x+w*rx-depth*nx,x+w*rx+depth*nx,x-w*rx+depth*nx};
        float[] zz={z-w*rz-depth*nz,z+w*rz-depth*nz,z+w*rz+depth*nz,z-w*rz+depth*nz};float b=y-h,t=y+h;
        // Corner order is outward-facing in the audience's coordinate system.
        side(out,p,xx,zz,3,2,b,t,nx,nz,color);side(out,p,xx,zz,1,0,b,t,-nx,-nz,shade(color,.75f));
        side(out,p,xx,zz,2,1,b,t,rx,rz,shade(color,.85f));side(out,p,xx,zz,0,3,b,t,-rx,-rz,shade(color,.85f));
        face(out,p,xx[3],t,zz[3],xx[2],t,zz[2],xx[1],t,zz[1],xx[0],t,zz[0],0,1,0,shade(color,1.08f));
        face(out,p,xx[0],b,zz[0],xx[1],b,zz[1],xx[2],b,zz[2],xx[3],b,zz[3],0,-1,0,shade(color,.64f));
    }
    private static void side(VertexConsumer out,PoseStack.Pose p,float[] x,float[] z,int a,int b,float bottom,float top,float nX,float nZ,int color){
        face(out,p,x[a],bottom,z[a],x[b],bottom,z[b],x[b],top,z[b],x[a],top,z[a],nX,0,nZ,color);
    }
    private static void face(VertexConsumer out,PoseStack.Pose p,float x,float y,float z,float a,float b,float c,float d,float e,float f,float g,float h,float i,float nx,float ny,float nz,int color){
        vertex(out,p,x,y,z,0,1,nx,ny,nz,color);vertex(out,p,a,b,c,1,1,nx,ny,nz,color);vertex(out,p,d,e,f,1,0,nx,ny,nz,color);vertex(out,p,g,h,i,0,0,nx,ny,nz,color);
    }
    private static void vertex(VertexConsumer out,PoseStack.Pose p,float x,float y,float z,float u,float v,float nx,float ny,float nz,int color){
        out.addVertex(p,x,y,z).setColor(color).setUv(u,v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(p,nx,ny,nz);
    }
}
