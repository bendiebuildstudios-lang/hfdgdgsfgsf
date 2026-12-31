package uk.bendiebuildstudios.partygames;
import com.google.gson.*;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.nio.file.*;
import java.util.*;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult;

/** Local NPC launch points. No server entities, permissions or blocks are changed. */
public final class GameLaunchers {
    private record Launcher(String id,String name,String game,String map,double x,double y,double z,float yaw){}
    private static final Map<String,Launcher> NPCS=new LinkedHashMap<>();
    private static final Map<String,Launcher> REMOTE=new LinkedHashMap<>();
    private static final Map<String,String> REMOTE_SKINS=new HashMap<>();
    private static final Map<String,PartyNpcPet> MODELS=new HashMap<>();
    private static final Path FILE=FabricLoader.getInstance().getConfigDir().resolve("party-game-launchers.json");
    private static boolean loaded;
    private static Object world;
    private static final Gson GSON=new Gson();
    private static void load(){if(loaded)return;loaded=true;try{if(Files.exists(FILE))for(var element:JsonParser.parseString(Files.readString(FILE)).getAsJsonArray()){Launcher n=GSON.fromJson(element,Launcher.class);if(n!=null&&n.id()!=null&&n.game()!=null&&SharedPartyGame.GAMES.contains(n.game()))NPCS.put(n.id(),n);}}catch(Exception ignored){}}
    private static void save(){try{Files.createDirectories(FILE.getParent());Files.writeString(FILE,GSON.toJson(NPCS.values()));}catch(Exception e){throw new IllegalStateException("Can't save launchers",e);}}
    private static List<String> names(){load();return List.copyOf(NPCS.keySet());}
    private static int say(FabricClientCommandSource source,String message,boolean ok){source.sendFeedback(Component.literal((ok?"§a":"§e")+message));return ok?1:0;}
    private static int create(String id,String game,String map,FabricClientCommandSource source){
        load();var p=Minecraft.getInstance().player;String g=SharedPartyGame.canonical(game);
        if(p==null||!id.matches("[a-z0-9_]{1,24}")||!SharedPartyGame.GAMES.contains(g)||NPCS.containsKey(id))return say(source,"Choose a unique lowercase ID and supported game.",false);
        var n=new Launcher(id,SharedPartyGame.title(g),g,map,p.getX(),p.getY(),p.getZ(),p.getYRot());NPCS.put(id,n);save();return say(source,"Placed "+n.name()+". Right-click its model to open the game party.",true);
    }
    private static int rename(String id,String name,FabricClientCommandSource s){load();var n=NPCS.get(id);if(n==null||name.isBlank()||name.length()>48)return say(s,"Unknown NPC or invalid name.",false);NPCS.put(id,new Launcher(id,name,n.game(),n.map(),n.x(),n.y(),n.z(),n.yaw()));save();return say(s,"NPC name saved.",true);}
    private static int skin(String id,String url,FabricClientCommandSource s){load();if(!NPCS.containsKey(id)||!CosmeticProfile.setNpcSkin("launcher_"+id,url))return say(s,"Unknown NPC or invalid HTTPS skin URL.",false);return say(s,"NPC skin saved.",true);}
    static LiteralArgumentBuilder<FabricClientCommandSource> commands(){
        return ClientCommands.literal("npc").executes(c->say(c.getSource(),"/amap npc create <id> <game> [map] • name <id> <text> • skin <id> <url> • remove <id> • list",true))
            .then(ClientCommands.literal("create").requires(s->PartyGamesClient.authorizedDeveloper())
                .then(ClientCommands.argument("id",StringArgumentType.word()).then(ClientCommands.argument("game",StringArgumentType.word())
                    .suggests((c,b)->SharedSuggestionProvider.suggest(SharedPartyGame.GAMES,b))
                    .executes(c->create(StringArgumentType.getString(c,"id"),StringArgumentType.getString(c,"game"),"",c.getSource()))
                    .then(ClientCommands.argument("map",StringArgumentType.word()).executes(c->create(StringArgumentType.getString(c,"id"),StringArgumentType.getString(c,"game"),StringArgumentType.getString(c,"map"),c.getSource()))))))
            .then(ClientCommands.literal("name").requires(s->PartyGamesClient.authorizedDeveloper()).then(ClientCommands.argument("id",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(names(),b)).then(ClientCommands.argument("text",StringArgumentType.greedyString()).executes(c->rename(StringArgumentType.getString(c,"id"),StringArgumentType.getString(c,"text"),c.getSource())))))
            .then(ClientCommands.literal("skin").requires(s->PartyGamesClient.authorizedDeveloper()).then(ClientCommands.argument("id",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(names(),b)).then(ClientCommands.argument("url",StringArgumentType.greedyString()).executes(c->skin(StringArgumentType.getString(c,"id"),StringArgumentType.getString(c,"url"),c.getSource())))))
            .then(ClientCommands.literal("remove").requires(s->PartyGamesClient.authorizedDeveloper()).then(ClientCommands.argument("id",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(names(),b)).executes(c->{load();String id=StringArgumentType.getString(c,"id");if(NPCS.remove(id)==null)return 0;MODELS.remove(id);save();return 1;})))
            .then(ClientCommands.literal("list").executes(c->say(c.getSource(),"Game launchers: "+String.join(", ",names()),true)));
    }
    static JsonArray snapshot(){load();var result=new JsonArray();for(var n:NPCS.values()){if(result.size()>=100)break;var entry=GSON.toJsonTree(n).getAsJsonObject();entry.addProperty("skin",CosmeticProfile.npcSkin("launcher_"+n.id()));result.add(entry);}return result;}
    static void clearRemote(){REMOTE.clear();REMOTE_SKINS.clear();MODELS.clear();}
    static void receive(JsonArray entries){REMOTE.clear();REMOTE_SKINS.clear();for(var raw:entries){if(REMOTE.size()>=100)break;try{var j=raw.getAsJsonObject();var n=GSON.fromJson(j,Launcher.class);if(n==null||!n.id().matches("[a-z0-9_]{1,24}")||!SharedPartyGame.GAMES.contains(n.game())||!Double.isFinite(n.x())||!Double.isFinite(n.y())||!Double.isFinite(n.z()))continue;REMOTE.put(n.id(),n);String url=j.has("skin")?j.get("skin").getAsString():"";if(url.length()<=2048&&url.startsWith("https://"))REMOTE_SKINS.put(n.id(),url);}catch(RuntimeException ignored){}}}
    static String skinSource(String id){load();if(REMOTE.containsKey(id)&&!PartyGamesRelayClient.isHost())return REMOTE_SKINS.getOrDefault(id,"");return CosmeticProfile.npcSkin("launcher_"+id);}
    private static Collection<Launcher> visible(){load();var all=new LinkedHashMap<>(NPCS);if(!PartyGamesRelayClient.isHost())all.putAll(REMOTE);return all.values();}
    static void extract(LevelRenderState state){
        load();var mc=Minecraft.getInstance();if(mc.level==null||mc.player==null)return;
        if(world!=mc.level){world=mc.level;MODELS.clear();}
        for(var n:visible())if(mc.player.distanceToSqr(n.x(),n.y(),n.z())<=4096){
            try{var npc=MODELS.computeIfAbsent(n.id(),id->new PartyNpcPet(mc.level,"launcher_"+id));npc.setPos(n.x(),n.y(),n.z());npc.setYRot(n.yaw());npc.setYBodyRot(n.yaw());npc.setYHeadRot(n.yaw());
                var render=mc.getEntityRenderDispatcher().extractEntity(npc,1f);render.x=n.x();render.y=n.y();render.z=n.z();render.lightCoords=15728880;render.nameTag=Component.literal(n.name()+" • RIGHT CLICK");render.nameTagAttachment=new Vec3(0,2.35,0);state.entityRenderStates.add(render);
            }catch(RuntimeException ignored){}
        }
    }
    public static boolean interact(){
        if(SharedPartyGame.busy())return false;load();var mc=Minecraft.getInstance();if(mc.player==null||mc.level==null)return false;
        Vec3 eye=mc.player.getEyePosition(1f),ray=mc.player.getLookAngle();double max=5;
        if(mc.hitResult!=null&&mc.hitResult.getType()!=HitResult.Type.MISS)max=Math.min(max,eye.distanceTo(mc.hitResult.getLocation())+.1);
        Launcher best=null;
        for(var n:visible())for(double h:new double[]{.5,1,1.6}){Vec3 off=new Vec3(n.x(),n.y()+h,n.z()).subtract(eye);double d=off.dot(ray);if(d>=0&&d<=max&&off.subtract(ray.scale(d)).lengthSqr()<.48){best=n;max=d;}}
        if(best==null)return false;SharedPartyGame.launchNpc(best.game(),best.map());return true;
    }
}
