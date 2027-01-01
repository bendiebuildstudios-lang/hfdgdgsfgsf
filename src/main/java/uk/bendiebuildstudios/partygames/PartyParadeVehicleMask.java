package uk.bendiebuildstudios.partygames;

import com.google.gson.*;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.component.DataComponents;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/** User-selected real server-rendered vehicle models. Purely local render culling. */
public final class PartyParadeVehicleMask {
    private static final Path FILE=FabricLoader.getInstance().getConfigDir().resolve("party-parade-vehicle-masks.json");
    private static final int MAX_ROUTES=64,MAX_MARKS=16;
    private static final Map<String,List<Mark>> SAVED=new LinkedHashMap<>();
    private record Mark(UUID target,String kind,double x,double y,double z,int radius,String fingerprint,int range,boolean typeOnly){
        Mark{if(target==null||!eligibleType(kind)||!Double.isFinite(x+y+z)||Math.abs(x)>30_000_000||Math.abs(z)>30_000_000||Math.abs(y)>4096||radius<0||radius>10||fingerprint==null||(!fingerprint.isEmpty()&&!fingerprint.matches("[0-9a-f]{64}"))||range<3||range>32)throw new IllegalArgumentException("Invalid vehicle selection.");}
        boolean matches(UUID uuid,String type,double ex,double ey,double ez){return ParadeVehicleRule.matches(target,kind,x,y,z,radius,uuid,type,ex,ey,ez);}
    }
    private record Trail(Mark mark,Entity entity,String fingerprint,double x,double y,double z){}
    private record Active(Object world,String key,List<Trail> trails,boolean preview){}
    private static final Map<UUID,Trail> TRACKED=new HashMap<>();
    private static Object trackWorld;
    private static String trackKey="";
    // Renderer extraction/submit guard covers models whose renderer skips the
    // normal culling branch. Weak keys never own or mutate Minecraft entities.
    private static final Map<EntityRenderState,Object> HIDDEN_STATES=Collections.synchronizedMap(new WeakHashMap<>());
    private static boolean loaded,unreadable;
    private static Object previewWorld;
    private static String previewKey="",suppressedSession="";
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
    private static String fingerprint(Entity e){
        try{
            StringBuilder data=new StringBuilder();
            if(e instanceof Display.ItemDisplay display)appendStack(data,display.getSlot(0).get());
            else if(e instanceof Display.BlockDisplay display&&display.blockRenderState()!=null)
                data.append("block:").append(display.blockRenderState().blockState().toString());
            else if(e instanceof LivingEntity living){
                for(var slot:new EquipmentSlot[]{EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET,EquipmentSlot.MAINHAND,EquipmentSlot.OFFHAND}){
                    ItemStack item=living.getItemBySlot(slot);if(!item.isEmpty()){data.append(slot.name()).append(':');appendStack(data,item);}
                }
            }
            if(data.isEmpty())return "";
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data.toString().getBytes(StandardCharsets.UTF_8)));
        }catch(Exception ignored){return "";}
    }
    private static void appendStack(StringBuilder data,ItemStack item){
        if(item==null||item.isEmpty())return;
        data.append(BuiltInRegistries.ITEM.getKey(item.getItem())).append('|').append(item.get(DataComponents.ITEM_MODEL)).append('|').append(item.get(DataComponents.CUSTOM_MODEL_DATA)).append(';');
    }
    private static double distanceSq(Entity e,double x,double y,double z){double dx=e.getX()-x,dy=e.getY()-y,dz=e.getZ()-z;return dx*dx+dy*dy+dz*dz;}
    private static boolean live(Entity e){return eligible(e)&&!e.isRemoved();}
    private static boolean exact(Mark m,Entity e){return m.target().equals(e.getUUID())&&m.kind().equals(type(e));}
    private static boolean replaceable(Trail t,Entity e){
        if(!live(e)||!t.mark().kind().equals(type(e)))return false;
        return ParadeVehicleRule.replacement(t.mark().kind(),t.fingerprint(),t.mark().range(),t.mark().typeOnly(),type(e),fingerprint(e),distanceSq(e,t.x(),t.y(),t.z()));
    }
    private static Trail resolve(Mark m,Trail previous,Set<Entity> claimed){
        var c=mc();
        if(previous!=null&&live(previous.entity())&&!claimed.contains(previous.entity())){
            Entity e=previous.entity();String fp=previous.fingerprint().isEmpty()?fingerprint(e):previous.fingerprint();
            return new Trail(m,e,fp,e.getX(),e.getY(),e.getZ());
        }
        double x=previous==null?m.x():previous.x(),y=previous==null?m.y():previous.y(),z=previous==null?m.z():previous.z();
        String fp=previous==null?m.fingerprint():previous.fingerprint();
        Trail search=new Trail(m,null,fp,x,y,z);int r=m.range();
        Entity best=null;double nearest=Double.POSITIVE_INFINITY;
        for(Entity e:c.level.getEntities(c.player,new AABB(x-r,y-r,z-r,x+r,y+r,z+r),PartyParadeVehicleMask::eligible)){
            if(claimed.contains(e))continue;
            if(exact(m,e)){best=e;break;}
            if(!replaceable(search,e))continue;
            double d=distanceSq(e,x,y,z);if(d<nearest){nearest=d;best=e;}
        }
        if(best==null)return search;
        return new Trail(m,best,fp.isEmpty()?fingerprint(best):fp,best.getX(),best.getY(),best.getZ());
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
                    var j=item.getAsJsonObject();marks.add(new Mark(UUID.fromString(j.get("uuid").getAsString()),j.get("kind").getAsString(),j.get("x").getAsDouble(),j.get("y").getAsDouble(),j.get("z").getAsDouble(),j.get("radius").getAsInt(),j.has("fingerprint")?j.get("fingerprint").getAsString():"",j.has("range")?j.get("range").getAsInt():10,j.has("typeOnly")&&j.get("typeOnly").getAsBoolean()));
                }
                SAVED.put(row.getKey(),List.copyOf(marks));
            }
        }catch(Exception ex){SAVED.clear();unreadable=true;}
    }
    private static void save(String key,List<Mark> marks)throws Exception{
        if(unreadable)throw new IllegalStateException("Saved vehicle mask file is unreadable; preserved rather than overwritten.");
        var next=new LinkedHashMap<>(SAVED);if(marks.isEmpty())next.remove(key);else next.put(key,List.copyOf(marks));if(next.size()>MAX_ROUTES)throw new IllegalArgumentException("Too many saved routes.");
        var root=new JsonObject();next.forEach((k,v)->{var a=new JsonArray();for(Mark m:v){var j=new JsonObject();j.addProperty("uuid",m.target().toString());j.addProperty("kind",m.kind());j.addProperty("x",m.x());j.addProperty("y",m.y());j.addProperty("z",m.z());j.addProperty("radius",m.radius());j.addProperty("fingerprint",m.fingerprint());j.addProperty("range",m.range());j.addProperty("typeOnly",m.typeOnly());a.add(j);}root.add(k,a);});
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
    private static int add(FabricClientCommandSource s,int radius,int range,boolean typeOnly){
        try{String key=requireKey();if(PartyParade.active())return say(s,"Stop the parade before editing vehicle selections.",false);
            Entity e=targeted();if(e==null)return say(s,"Aim at a loaded vehicle, armour stand or display model within 32 blocks. Real block-built vehicles cannot be hidden by this command.",false);
            List<Mark> next=new ArrayList<>(SAVED.getOrDefault(key,List.of()));
            String signature=fingerprint(e);var mark=new Mark(e.getUUID(),type(e),e.getX(),e.getY(),e.getZ(),radius,signature,range,typeOnly);
            int existing=-1;for(int i=0;i<next.size();i++)if(next.get(i).target().equals(mark.target())){existing=i;break;}
            if(existing<0){if(next.size()>=MAX_MARKS)return say(s,"Maximum 16 selections per parade route.",false);next.add(mark);}else next.set(existing,mark);
            save(key,next);if(!key.equals(trackKey)||trackWorld!=mc().level){TRACKED.clear();trackWorld=mc().level;trackKey=key;}TRACKED.put(mark.target(),new Trail(mark,e,signature,e.getX(),e.getY(),e.getZ()));tick();
            return say(s,"Saved vehicle selection "+(existing<0?next.size():existing+1)+" ("+mark.kind()+")"+(radius==0?". Tracks selected model and matching replacements.":". Also masks linked model group within "+radius+" blocks of its tracked location.")+" Fingerprint "+(signature.isEmpty()?"unavailable (narrow type match)":signature.substring(0,12))+". /parade hidevehicles preview on to check. No server changes.",true);
        }catch(Exception e){return say(s,e.getMessage()==null?"Could not save selection.":e.getMessage(),false);}
    }
    private static int group(FabricClientCommandSource s,int radius){
        try{String key=requireKey();if(PartyParade.active())return say(s,"Stop the parade before registering model components.",false);
            Entity target=targeted();if(target==null)return say(s,"Aim at the bus chassis/lower half within 32 blocks.",false);
            var c=mc();double x=target.getX(),y=target.getY(),z=target.getZ();
            List<Entity> members=new ArrayList<>();members.add(target);
            for(Entity e:c.level.getEntities(c.player,new AABB(x-radius,y-radius,z-radius,x+radius,y+radius,z+radius),PartyParadeVehicleMask::eligible)){
                if(e==target||distanceSq(e,x,y,z)>radius*(double)radius)continue;
                // Explicit spatial selection captures model components now, not
                // every future display along the parade route. Independently
                // track each component by ID/model signature after registration.
                if(ParadeVehicleRule.modelType(type(e))||type(e).equals(type(target)))members.add(e);
            }
            members.sort(Comparator.comparingDouble(e->distanceSq(e,x,y,z)));
            var byId=new LinkedHashMap<UUID,Mark>();for(Mark m:SAVED.getOrDefault(key,List.of()))byId.put(m.target(),m);
            List<Trail> added=new ArrayList<>();
            for(Entity e:members){String signature=fingerprint(e);var mark=new Mark(e.getUUID(),type(e),e.getX(),e.getY(),e.getZ(),0,signature,Math.min(24,radius*2),false);
                byId.put(mark.target(),mark);added.add(new Trail(mark,e,signature,e.getX(),e.getY(),e.getZ()));}
            if(byId.size()>MAX_MARKS)return say(s,"Too many nearby components for a precise group. Aim at the lower and upper halves separately with /parade hidevehicles track, or use a smaller radius.",false);
            save(key,List.copyOf(byId.values()));
            if(!key.equals(trackKey)||trackWorld!=c.level){TRACKED.clear();trackWorld=c.level;trackKey=key;}
            for(var trail:added)TRACKED.put(trail.mark().target(),trail);tick();
            return say(s,"Registered "+members.size()+" currently loaded model components in the "+radius+"-block selection, each tracked independently. /parade hidevehicles list to check/remove a component; /parade hidevehicles preview on to hide. No players or server blocks changed.",true);
        }catch(Exception e){return say(s,e.getMessage()==null?"Could not register group.":e.getMessage(),false);}
    }
    private static int list(FabricClientCommandSource s){
        try{String key=requireKey();var items=SAVED.getOrDefault(key,List.of());if(items.isEmpty())return say(s,"No saved vehicle selections.",false);
            for(int i=0;i<items.size();i++){var m=items.get(i);s.sendFeedback(Component.literal("§e"+(i+1)+". "+m.kind()+" at "+Math.round(m.x())+" "+Math.round(m.y())+" "+Math.round(m.z())+(m.radius()>0?" • "+m.radius()+"-block model group":" • tracked entity")+" • replacement range "+m.range()+" • model "+(m.fingerprint().isEmpty()?"type/position":m.fingerprint().substring(0,12))));}
            return 1;
        }catch(Exception e){return say(s,e.getMessage(),false);}
    }
    private static int remove(FabricClientCommandSource s,int index){
        try{String key=requireKey();if(PartyParade.active())return say(s,"Stop the parade before editing vehicle selections.",false);var items=new ArrayList<>(SAVED.getOrDefault(key,List.of()));
            if(index==0)items.clear();else if(index>items.size())return say(s,"Use /parade hidevehicles list and a matching selection number.",false);else items.remove(index-1);
            save(key,items);tick();return say(s,index==0?"Cleared this route's vehicle selections.":"Removed vehicle selection "+index+".",true);
        }catch(Exception e){return say(s,e.getMessage(),false);}
    }
    private static int preview(FabricClientCommandSource s,Boolean enable){
        if(Boolean.FALSE.equals(enable)){if(PartyParade.active())return show(s);stopPreview();return say(s,"Vehicle preview off; actual vehicles visible again.",true);}
        try{String key=requireKey();if(PartyParade.active())return say(s,"Stop the active parade to preview selection.",false);
            if(Boolean.FALSE.equals(enable)||enable==null&&key.equals(previewKey)&&previewWorld==mc().level){stopPreview();return say(s,"Vehicle preview off; actual vehicles visible again.",true);}
            if(SAVED.getOrDefault(key,List.of()).isEmpty())return say(s,"Add a vehicle selection first.",false);
            previewKey=key;previewWorld=mc().level;tick();return say(s,"Local vehicle mask preview ON until /parade hidevehicles preview off, show, parade stop or world change.",true);
        }catch(Exception e){return say(s,e.getMessage(),false);}
    }
    static void stopPreview(){previewKey="";previewWorld=null;active=null;suppressedSession="";TRACKED.clear();trackWorld=null;trackKey="";HIDDEN_STATES.clear();}
    private static int show(FabricClientCommandSource s){stopPreview();if(PartyParade.active())suppressedSession=PartyParade.boundarySession();return say(s,"Vehicles visible. Saved selections retained for the next parade.",true);}
    static void tick(){
        var c=mc();if(c.level==null||c.player==null){stopPreview();return;}
        if(previewKey.isBlank()&&!PartyParade.active()){active=null;suppressedSession="";if(trackWorld!=c.level){TRACKED.clear();trackWorld=null;trackKey="";}return;}
        String session=PartyParade.boundarySession(),key=scopedKey();
        if(!previewKey.isBlank()&&(!previewKey.equals(key)||previewWorld!=c.level||PartyParade.active())){previewWorld=null;previewKey="";}
        if(!suppressedSession.isBlank()&&!suppressedSession.equals(session))suppressedSession="";
        boolean preview=!previewKey.isBlank()&&previewWorld==c.level;
        if(key.isBlank()||(!preview&&(!PartyParade.active()||session.equals(suppressedSession)))){active=null;return;}
        load();var marks=SAVED.getOrDefault(key,List.of());
        if(!key.equals(trackKey)||trackWorld!=c.level){TRACKED.clear();trackWorld=c.level;trackKey=key;}
        Set<UUID> retained=new HashSet<>();Set<Entity> claimed=Collections.newSetFromMap(new IdentityHashMap<>());List<Trail> trails=new ArrayList<>();
        for(var m:marks){retained.add(m.target());Trail t=resolve(m,TRACKED.get(m.target()),claimed);if(t.entity()!=null)claimed.add(t.entity());TRACKED.put(m.target(),t);trails.add(t);}
        TRACKED.keySet().retainAll(retained);active=marks.isEmpty()?null:new Active(c.level,key,List.copyOf(trails),preview);
    }
    private static boolean directHit(Trail t,Entity e){
        Mark m=t.mark();
        if(exact(m,e)||t.entity()==e&&live(e))return true;
        if(m.radius()>0&&ParadeVehicleRule.matches(m.target(),m.kind(),t.x(),t.y(),t.z(),m.radius(),e.getUUID(),type(e),e.getX(),e.getY(),e.getZ()))return true;
        // During the frame before the next client tick, hide matching replacements
        // only if the prior entity really vanished, not another similar live model.
        return !live(t.entity())&&replaceable(t,e);
    }
    public static boolean hides(Entity e){
        Active a=active;if(a==null||a.world()!=mc().level||(!a.preview()&&!PartyParade.active())||!eligible(e))return false;
        for(var t:a.trails()){
            if(directHit(t,e))return true;
            // Only true passengers of the chosen carrier, never a player's model
            // or unrelated nearby decorative entities, are implicitly included.
            if(ParadeVehicleRule.modelType(type(e))){Entity parent=e.getVehicle();for(int n=0;n<4&&parent!=null;n++,parent=parent.getVehicle()){
                if(parent instanceof Player)break;if(live(parent)&&directHit(t,parent))return true;
            }}
        }
        return false;
    }
    public static void rememberRenderState(Entity e,EntityRenderState state){if(state==null)return;if(hides(e))HIDDEN_STATES.put(state,mc().level);else HIDDEN_STATES.remove(state);}
    public static boolean hidesRenderState(EntityRenderState state){Active a=active;return a!=null&&a.world()==mc().level&&HIDDEN_STATES.get(state)==a.world();}
    private static int inspect(FabricClientCommandSource s){
        Entity e=targeted();if(e==null)return say(s,"Aim at the visible bus model within 32 blocks.",false);
        String fp=fingerprint(e);return say(s,"Target type: "+type(e)+" • client entity "+e.getId()+" • model fingerprint "+(fp.isEmpty()?"unavailable":fp.substring(0,12))+" • "+Math.round(e.getX())+" "+Math.round(e.getY())+" "+Math.round(e.getZ()),true);
    }
    static LiteralArgumentBuilder<FabricClientCommandSource> commands(){
        var root=ClientCommands.literal("hidevehicles").requires(s->PartyGamesClient.authorizedDeveloper()).executes(c->list(c.getSource()));
        root.then(ClientCommands.literal("add").executes(c->add(c.getSource(),0,12,false)).then(ClientCommands.argument("radius",IntegerArgumentType.integer(1,10)).executes(c->add(c.getSource(),IntegerArgumentType.getInteger(c,"radius"),12,false))));
        root.then(ClientCommands.literal("track").executes(c->add(c.getSource(),0,12,true)).then(ClientCommands.argument("range",IntegerArgumentType.integer(3,32)).executes(c->add(c.getSource(),0,IntegerArgumentType.getInteger(c,"range"),true))));
        root.then(ClientCommands.literal("group").executes(c->group(c.getSource(),8)).then(ClientCommands.argument("radius",IntegerArgumentType.integer(2,10)).executes(c->group(c.getSource(),IntegerArgumentType.getInteger(c,"radius")))));
        root.then(ClientCommands.literal("inspect").executes(c->inspect(c.getSource())));
        root.then(ClientCommands.literal("list").executes(c->list(c.getSource())));
        root.then(ClientCommands.literal("preview").executes(c->preview(c.getSource(),null)).then(ClientCommands.literal("on").executes(c->preview(c.getSource(),true))).then(ClientCommands.literal("off").executes(c->preview(c.getSource(),false))));
        root.then(ClientCommands.literal("show").executes(c->show(c.getSource())));
        root.then(ClientCommands.literal("remove").then(ClientCommands.argument("index",IntegerArgumentType.integer(1,MAX_MARKS)).executes(c->remove(c.getSource(),IntegerArgumentType.getInteger(c,"index")))));
        root.then(ClientCommands.literal("clear").executes(c->remove(c.getSource(),0)));
        return root;
    }
}
