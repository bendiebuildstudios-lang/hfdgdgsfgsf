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
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.AABB;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult;

/** Local NPC launch points. No server entities, permissions or blocks are changed. */
public final class GameLaunchers {
    private record Launcher(String id,String name,String game,String map,double x,double y,double z,float yaw,String dimension){}
    private record SkinEntry(String url,Identifier texture,long refreshAt){}
    private record Display(Launcher launcher,Identifier skin,String label){}
    private static final int MAX_VISIBLE=12;
    private static final Map<String,SkinEntry> SKIN_CACHE=new HashMap<>();
    private static final Map<String,Long> DRAW_RETRY=new java.util.concurrent.ConcurrentHashMap<>();
    private static final Map<String,Identifier> REJECTED_SKIN=new java.util.concurrent.ConcurrentHashMap<>();
    private static volatile List<Display> DRAW=List.of();
    private static final Map<String,Launcher> NPCS=new LinkedHashMap<>();
    private static final Map<String,Launcher> REMOTE=new LinkedHashMap<>();
    private static final Map<String,String> REMOTE_SKINS=new HashMap<>();
    private static final Path FILE=FabricLoader.getInstance().getConfigDir().resolve("party-game-launchers.json");
    private static boolean loaded;
    private static Object world;
    private static final Gson GSON=new Gson();
    private static String dimension(Minecraft mc){return mc.level==null?"":PartyNightShowSetup.scope();}
    private static Launcher validated(Launcher n){
        if(n==null||n.id()==null||!n.id().matches("[a-z0-9_]{1,24}")||n.game()==null||!SharedPartyGame.GAMES.contains(n.game())||
            !Double.isFinite(n.x())||!Double.isFinite(n.y())||!Double.isFinite(n.z())||!Float.isFinite(n.yaw())||Math.abs(n.x())>30_000_000||Math.abs(n.z())>30_000_000)return null;
        String name=n.name()==null||n.name().isBlank()?SharedPartyGame.title(n.game()):n.name();
        if(name.length()>48)name=name.substring(0,48);
        return new Launcher(n.id(),name,n.game(),n.map()==null?"":n.map(),n.x(),n.y(),n.z(),n.yaw(),n.dimension());
    }
    private static void load(){if(loaded)return;loaded=true;try{if(Files.exists(FILE))for(var element:JsonParser.parseString(Files.readString(FILE)).getAsJsonArray()){Launcher n=validated(GSON.fromJson(element,Launcher.class));if(n!=null)NPCS.put(n.id(),n);}}catch(Exception ignored){}}
    private static void save(){try{Files.createDirectories(FILE.getParent());Files.writeString(FILE,GSON.toJson(NPCS.values()));}catch(Exception e){throw new IllegalStateException("Can't save launchers",e);}}
    private static List<String> names(){load();return List.copyOf(NPCS.keySet());}
    record VoteAnchor(String id,String game,String scope,double x,double y,double z,float yaw){}
    static List<String> voteAnchorIds(){return names();}
    private static VoteAnchor anchor(Launcher n){return n==null?null:new VoteAnchor(n.id(),n.game(),n.dimension(),n.x(),n.y(),n.z(),n.yaw());}
    static VoteAnchor voteAnchor(String id){load();return anchor(NPCS.get(id));}
    static VoteAnchor nearestVoteAnchor(String game){load();var mc=Minecraft.getInstance();if(mc.player==null||mc.level==null)return null;String scope=dimension(mc);return NPCS.values().stream().filter(n->game.equals(n.game())&&scope.equals(n.dimension())&&mc.player.distanceToSqr(n.x(),n.y(),n.z())<=24*24).min(Comparator.comparingDouble(n->mc.player.distanceToSqr(n.x(),n.y(),n.z()))).map(GameLaunchers::anchor).orElse(null);}
    private static int say(FabricClientCommandSource source,String message,boolean ok){source.sendFeedback(Component.literal((ok?"§a":"§e")+message));return ok?1:0;}
    private static int create(String id,String game,String map,FabricClientCommandSource source){
        load();var p=Minecraft.getInstance().player;String g=SharedPartyGame.canonical(game);
        if(p==null||!id.matches("[a-z0-9_]{1,24}")||!SharedPartyGame.GAMES.contains(g)||NPCS.containsKey(id))return say(source,"Choose a unique lowercase ID and supported game.",false);
        var n=new Launcher(id,SharedPartyGame.title(g),g,map,p.getX(),p.getY(),p.getZ(),p.getYRot(),dimension(Minecraft.getInstance()));NPCS.put(id,n);save();return say(source,"Placed "+n.name()+" where you stand. Step back three blocks, then right-click its model to open the game party.",true);
    }
    private static int rename(String id,String name,FabricClientCommandSource s){load();var n=NPCS.get(id);if(n==null||name.isBlank()||name.length()>48)return say(s,"Unknown NPC or invalid name.",false);NPCS.put(id,new Launcher(id,name,n.game(),n.map(),n.x(),n.y(),n.z(),n.yaw(),n.dimension()));save();return say(s,"NPC name saved.",true);}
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
            .then(ClientCommands.literal("remove").requires(s->PartyGamesClient.authorizedDeveloper()).then(ClientCommands.argument("id",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(names(),b)).executes(c->{load();String id=StringArgumentType.getString(c,"id");if(NPCS.remove(id)==null)return 0;SKIN_CACHE.remove(id);DRAW_RETRY.remove(id);REJECTED_SKIN.remove(id);save();return 1;})))
            .then(PartyWorldVotePads.commands())
            .then(ClientCommands.literal("list").executes(c->say(c.getSource(),"Game launchers: "+String.join(", ",names()),true)));
    }
    static JsonArray snapshot(){load();var result=new JsonArray();for(var n:NPCS.values()){if(result.size()>=100)break;var entry=GSON.toJsonTree(n).getAsJsonObject();entry.addProperty("skin",CosmeticProfile.npcSkin("launcher_"+n.id()));result.add(entry);}return result;}
    static void clearRemote(){REMOTE.clear();REMOTE_SKINS.clear();SKIN_CACHE.clear();DRAW_RETRY.clear();REJECTED_SKIN.clear();DRAW=List.of();}
    static void receive(JsonArray entries){REMOTE.clear();REMOTE_SKINS.clear();for(var raw:entries){if(REMOTE.size()>=100)break;try{var j=raw.getAsJsonObject();var n=validated(GSON.fromJson(j,Launcher.class));if(n==null)continue;REMOTE.put(n.id(),n);String url=j.has("skin")?j.get("skin").getAsString():"";if(url.length()<=2048&&url.startsWith("https://"))REMOTE_SKINS.put(n.id(),url);}catch(RuntimeException ignored){}}}
    static String skinSource(String id){load();if(REMOTE.containsKey(id)&&!PartyGamesRelayClient.isHost())return REMOTE_SKINS.getOrDefault(id,"");return CosmeticProfile.npcSkin("launcher_"+id);}
    private static Collection<Launcher> launchers(){load();var all=new LinkedHashMap<>(NPCS);if(!PartyGamesRelayClient.isHost())all.putAll(REMOTE);return all.values();}
    /** Snapshot render work once per client tick, with a small fixed visible set. */
    static void tick(Minecraft mc){
        if(world!=mc.level){world=mc.level;SKIN_CACHE.clear();DRAW_RETRY.clear();REJECTED_SKIN.clear();DRAW=List.of();}
        if(mc.level==null||mc.player==null){DRAW=List.of();return;}
        String dim=dimension(mc);long now=System.currentTimeMillis();
        var nearby=launchers().stream().filter(n->(n.dimension()==null||n.dimension().isBlank()||dim.equals(n.dimension()))&&
            mc.player.distanceToSqr(n.x(),n.y(),n.z())<=4096)
            .sorted(Comparator.comparingDouble(n->mc.player.distanceToSqr(n.x(),n.y(),n.z()))).limit(MAX_VISIBLE).toList();
        var result=new ArrayList<Display>(nearby.size());var keep=new HashSet<String>();
        for(var n:nearby){
            String id=n.id(),url=skinSource(id);keep.add(id);
            var cached=SKIN_CACHE.get(id);
            if(cached==null||!Objects.equals(cached.url(),url)||now>=cached.refreshAt()){
                Identifier tex=null;
                try{tex=PartyNpcPet.launcherTexture(url);}catch(RuntimeException ignored){}
                cached=new SkinEntry(url,tex==null?GameLauncherVisual.FALLBACK:tex,now+(tex==null?1500:10_000));
                SKIN_CACHE.put(id,cached);
            }
            result.add(new Display(n,cached.texture(),GameLauncherVisual.safeLabel(n.name())));
        }
        SKIN_CACHE.keySet().retainAll(keep);DRAW_RETRY.keySet().retainAll(keep);REJECTED_SKIN.keySet().retainAll(keep);
        DRAW=List.copyOf(result);
    }
    static boolean visible(){return !DRAW.isEmpty();}
    /** No vanilla entity extractor, no head renderer and no model insertion into the world. */
    static void render(LevelRenderContext context,PoseStack stack){
        var camera=context.levelState().cameraRenderState;
        if(camera==null||camera.pos==null)return;
        long now=System.currentTimeMillis();
        for(var entry:DRAW){
            var n=entry.launcher();
            // When created on the player's exact feet, do not draw the inside
            // of the head around the first-person camera. Step back to reveal it.
            double dx=camera.pos.x-n.x(),dz=camera.pos.z-n.z();
            if(dx*dx+dz*dz<.16&&camera.pos.y>=n.y()&&camera.pos.y<=n.y()+1.92)continue;
            if(DRAW_RETRY.getOrDefault(n.id(),0L)>now)continue;
            Identifier skin=entry.skin().equals(REJECTED_SKIN.get(n.id()))?GameLauncherVisual.FALLBACK:entry.skin();
            try{GameLauncherVisual.draw(context,stack,n.x(),n.y(),n.z(),n.yaw(),skin,entry.label(),!skin.equals(GameLauncherVisual.FALLBACK));}
            catch(RuntimeException ex){
                // A failing custom skin stays on the built-in skin, rather than
                // retrying the same invalid render/texture on every frame.
                if(!skin.equals(GameLauncherVisual.FALLBACK)){
                    REJECTED_SKIN.put(n.id(),skin);
                    System.err.println("[Party Games] Game launcher "+n.id()+" uses fallback skin: "+ex.getClass().getSimpleName());
                    try{GameLauncherVisual.draw(context,stack,n.x(),n.y(),n.z(),n.yaw(),GameLauncherVisual.FALLBACK,entry.label(),false);continue;}
                    catch(RuntimeException ignored){}
                }
                DRAW_RETRY.put(n.id(),now+5000);
                System.err.println("[Party Games] Game launcher "+n.id()+" render skipped until retry: "+ex.getClass().getSimpleName());
            }
        }
    }
    public static boolean interact(){
        if(SharedPartyGame.busy())return false;var mc=Minecraft.getInstance();if(mc.player==null||mc.level==null||world!=mc.level)return false;
        Vec3 eye=mc.player.getEyePosition(1f),ray=mc.player.getLookAngle();double max=5;
        if(mc.hitResult!=null&&mc.hitResult.getType()!=HitResult.Type.MISS)max=Math.min(max,eye.distanceTo(mc.hitResult.getLocation())+.1);
        Launcher best=null;
        for(var entry:DRAW){
            var n=entry.launcher();var bounds=new AABB(n.x()-.48,n.y(),n.z()-.48,n.x()+.48,n.y()+1.86,n.z()+.48);
            var hit=bounds.clip(eye,eye.add(ray.scale(max)));
            if(hit.isPresent()){double distance=eye.distanceTo(hit.get());if(distance<=max){best=n;max=distance;}}
        }
        if(best==null)return false;if(SharedPartyGame.host())PartyWorldVotePads.noteLauncher(best.map().isBlank()?best.id():"");SharedPartyGame.launchNpc(best.game(),best.map());return true;
    }
}
