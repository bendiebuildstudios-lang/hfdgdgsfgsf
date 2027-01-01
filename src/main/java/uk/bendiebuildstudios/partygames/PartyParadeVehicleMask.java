package uk.bendiebuildstudios.partygames;

import com.google.gson.*;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.nio.file.*;
import java.util.*;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/** User-selected real server-rendered vehicle models. Purely local render culling. */
public final class PartyParadeVehicleMask {
    private static final Path FILE=FabricLoader.getInstance().getConfigDir().resolve("party-parade-vehicle-masks.json");
    private static final int MAX_ROUTES=64,MAX_MARKS=16;
    private static final Map<String,List<Mark>> SAVED=new LinkedHashMap<>();
    private record Mark(UUID target,String kind,double x,double y,double z,int radius){
        Mark{if(target==null||!eligibleType(kind)||!Double.isFinite(x+y+z)||Math.abs(x)>30_000_000||Math.abs(z)>30_000_000||Math.abs(y)>4096||radius<0||radius>6)throw new IllegalArgumentException("Invalid vehicle selection.");}
        boolean matches(UUID uuid,String type,double ex,double ey,double ez){return ParadeVehicleRule.matches(target,kind,x,y,z,radius,uuid,type,ex,ey,ez);}
    }
    private record Active(Object world,String key,List<Mark> marks,boolean preview){}
    private static boolean loaded,unreadable;
    private static Object previewWorld;
    private static String previewKey="",suppressedSession="";
    private static long previewUntil;
    private static volatile Active active;
    private PartyParadeVehicleMask(){}
    static boolean eligibleType(String id){return ParadeVehicleRule.eligibleType(id);}
    private static Minecraft mc(){return Minecraft.getInstance();}
    private static String scopedKey(){
        var c=mc();String route=PartyParade.routeName();
        return c.level==null||route.isBlank()||PartyParade.boundaryPath(route).size()<2?"":PartyNightShowSetup.scope()+"|"+route;
    }
    private static String type(Entity e){var id=BuiltInRegistries.ENTITY_TYPE.getKey(e.getType());return id==null||!"minecraft".equals(id.getNamespace())?"":id.getPath();}
    private static boolean eligible(Entity e){
        var c=mc();return e!=null&&!(e instanceof Player)&&c.level!=null&&e.level()==c.level&&c.level.getEntity(e.getId())==e&&eligibleType(type(e));
    }
    private static void load(){
        if(loaded)return;loaded=true;
        try{if(!Files.isRegularFile(FILE))return;
            var root=JsonParser.parseString(Files.readString(FILE)).getAsJsonObject();
            for(var row:root.entrySet()){
                if(SAVED.size()>=MAX_ROUTES)throw new IllegalArgumentException("Too many saved vehicle mask routes.");
                List<Mark> marks=new ArrayList<>();
                for(var item:row.getValue().getAsJsonArray()){
                    if(marks.size()>=MAX_MARKS)throw new IllegalArgumentException("Too many vehicle selections.");
                    var j=item.getAsJsonObject();marks.add(new Mark(UUID.fromString(j.get("uuid").getAsString()),j.get("kind").getAsString(),j.get("x").getAsDouble(),j.get("y").getAsDouble(),j.get("z").getAsDouble(),j.get("radius").getAsInt()));
                }
                SAVED.put(row.getKey(),List.copyOf(marks));
            }
        }catch(Exception ex){SAVED.clear();unreadable=true;}
    }
    private static void save(String key,List<Mark> marks)throws Exception{
        if(unreadable)throw new IllegalStateException("Saved vehicle mask file is unreadable; preserved rather than overwritten.");
        var next=new LinkedHashMap<>(SAVED);if(marks.isEmpty())next.remove(key);else next.put(key,List.copyOf(marks));if(next.size()>MAX_ROUTES)throw new IllegalArgumentException("Too many saved routes.");
        var root=new JsonObject();next.forEach((k,v)->{var a=new JsonArray();for(Mark m:v){var j=new JsonObject();j.addProperty("uuid",m.target().toString());j.addProperty("kind",m.kind());j.addProperty("x",m.x());j.addProperty("y",m.y());j.addProperty("z",m.z());j.addProperty("radius",m.radius());a.add(j);}root.add(k,a);});
        Files.createDirectories(FILE.getParent());Path tmp=FILE.resolveSibling(FILE.getFileName()+".tmp");Files.writeString(tmp,root.toString());
        try{Files.move(tmp,FILE,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}catch(AtomicMoveNotSupportedException e){Files.move(tmp,FILE,StandardCopyOption.REPLACE_EXISTING);}
        SAVED.clear();SAVED.putAll(next);
    }
    private static Entity targeted(){
        var c=mc();if(c.player==null||c.level==null)return null;
        var eye=c.player.getEyePosition(1f);var end=eye.add(c.player.getLookAngle().scale(32));
        if(c.hitResult instanceof EntityHitResult h&&eligible(h.getEntity())&&h.getLocation().distanceToSqr(eye)<=32*32)return h.getEntity();
        Entity best=null;double distance=32*32;
        for(Entity e:c.level.getEntities(c.player,new AABB(eye,end).inflate(1.0),PartyParadeVehicleMask::eligible)){
            // Display entities often have tiny/zero hitboxes. Permit a modest
            // targeting tolerance, but still choose only an actual model on the ray.
            var hit=e.getBoundingBox().inflate(.55).clip(eye,end);if(hit.isEmpty())continue;
            double d=eye.distanceToSqr(hit.get());if(d<distance){distance=d;best=e;}
        }
        return best;
    }
    private static int say(FabricClientCommandSource s,String text,boolean ok){s.sendFeedback(Component.literal((ok?"§a":"§c")+text));return ok?1:0;}
    private static String requireKey(){load();String key=scopedKey();if(key.isBlank())throw new IllegalArgumentException("Select a saved parade route in this world first.");return key;}
    private static int add(FabricClientCommandSource s,int radius){
        try{String key=requireKey();if(PartyParade.active())return say(s,"Stop the parade before editing vehicle selections.",false);
            Entity e=targeted();if(e==null)return say(s,"Aim at a loaded vehicle, armour stand or display model within 32 blocks. Real block-built vehicles cannot be hidden by this command.",false);
            List<Mark> next=new ArrayList<>(SAVED.getOrDefault(key,List.of()));
            var mark=new Mark(e.getUUID(),type(e),e.getX(),e.getY(),e.getZ(),radius);
            int existing=-1;for(int i=0;i<next.size();i++)if(next.get(i).target().equals(mark.target())){existing=i;break;}
            if(existing<0){if(next.size()>=MAX_MARKS)return say(s,"Maximum 16 selections per parade route.",false);next.add(mark);}else next.set(existing,mark);
            save(key,next);tick();
            return say(s,"Saved vehicle selection "+(existing<0?next.size():existing+1)+" ("+mark.kind()+")"+(radius==0?". Exact entity only.":". Also masks eligible models in a "+radius+"-block radius around this point.")+" /parade hidevehicles preview to check. No server changes.",true);
        }catch(Exception e){return say(s,e.getMessage()==null?"Could not save selection.":e.getMessage(),false);}
    }
    private static int list(FabricClientCommandSource s){
        try{String key=requireKey();var items=SAVED.getOrDefault(key,List.of());if(items.isEmpty())return say(s,"No saved vehicle selections.",false);
            for(int i=0;i<items.size();i++){var m=items.get(i);s.sendFeedback(Component.literal("§e"+(i+1)+". "+m.kind()+" at "+Math.round(m.x())+" "+Math.round(m.y())+" "+Math.round(m.z())+(m.radius()>0?" • "+m.radius()+"-block model group":" • exact entity")));}
            return 1;
        }catch(Exception e){return say(s,e.getMessage(),false);}
    }
    private static int remove(FabricClientCommandSource s,int index){
        try{String key=requireKey();if(PartyParade.active())return say(s,"Stop the parade before editing vehicle selections.",false);var items=new ArrayList<>(SAVED.getOrDefault(key,List.of()));
            if(index==0)items.clear();else if(index>items.size())return say(s,"Use /parade hidevehicles list and a matching selection number.",false);else items.remove(index-1);
            save(key,items);tick();return say(s,index==0?"Cleared this route's vehicle selections.":"Removed vehicle selection "+index+".",true);
        }catch(Exception e){return say(s,e.getMessage(),false);}
    }
    private static int preview(FabricClientCommandSource s){
        try{String key=requireKey();if(PartyParade.active())return say(s,"Stop the active parade to preview selection.",false);
            if(key.equals(previewKey)&&previewWorld==mc().level){stopPreview();return say(s,"Vehicle preview off; actual vehicles visible again.",true);}
            if(SAVED.getOrDefault(key,List.of()).isEmpty())return say(s,"Add a vehicle selection first.",false);
            previewKey=key;previewWorld=mc().level;previewUntil=System.currentTimeMillis()+60_000;tick();return say(s,"Local vehicle mask preview for 60 seconds. /parade hidevehicles show restores visuals immediately.",true);
        }catch(Exception e){return say(s,e.getMessage(),false);}
    }
    static void stopPreview(){previewKey="";previewWorld=null;previewUntil=0;active=null;suppressedSession="";}
    private static int show(FabricClientCommandSource s){stopPreview();if(PartyParade.active())suppressedSession=PartyParade.boundarySession();return say(s,"Vehicles visible. Saved selections retained for the next parade.",true);}
    static void tick(){
        var c=mc();if(c.level==null||c.player==null){stopPreview();return;}
        if(previewKey.isBlank()&&!PartyParade.active()){active=null;suppressedSession="";return;}
        String session=PartyParade.boundarySession(),key=scopedKey();
        if(!previewKey.isBlank()&&(!previewKey.equals(key)||previewWorld!=c.level||System.currentTimeMillis()>=previewUntil||PartyParade.active())){previewWorld=null;previewKey="";previewUntil=0;}
        if(!suppressedSession.isBlank()&&!suppressedSession.equals(session))suppressedSession="";
        boolean preview=!previewKey.isBlank()&&previewWorld==c.level;
        if(key.isBlank()||(!preview&&(!PartyParade.active()||session.equals(suppressedSession)))){active=null;return;}
        load();var marks=SAVED.getOrDefault(key,List.of());active=marks.isEmpty()?null:new Active(c.level,key,marks,preview);
    }
    public static boolean hides(Entity e){
        Active a=active;if(a==null||a.world()!=mc().level||(!a.preview()&&!PartyParade.active())||!eligible(e))return false;
        String type=type(e);for(var m:a.marks())if(m.matches(e.getUUID(),type,e.getX(),e.getY(),e.getZ()))return true;return false;
    }
    static LiteralArgumentBuilder<FabricClientCommandSource> commands(){
        var root=ClientCommands.literal("hidevehicles").requires(s->PartyGamesClient.authorizedDeveloper()).executes(c->list(c.getSource()));
        root.then(ClientCommands.literal("add").executes(c->add(c.getSource(),0)).then(ClientCommands.argument("radius",IntegerArgumentType.integer(1,6)).executes(c->add(c.getSource(),IntegerArgumentType.getInteger(c,"radius")))));
        root.then(ClientCommands.literal("list").executes(c->list(c.getSource())));
        root.then(ClientCommands.literal("preview").executes(c->preview(c.getSource())));
        root.then(ClientCommands.literal("show").executes(c->show(c.getSource())));
        root.then(ClientCommands.literal("remove").then(ClientCommands.argument("index",IntegerArgumentType.integer(1,MAX_MARKS)).executes(c->remove(c.getSource(),IntegerArgumentType.getInteger(c,"index")))));
        root.then(ClientCommands.literal("clear").executes(c->remove(c.getSource(),0)));
        return root;
    }
}
