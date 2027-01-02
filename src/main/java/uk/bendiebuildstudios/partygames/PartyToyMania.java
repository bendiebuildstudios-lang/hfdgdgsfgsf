package uk.bendiebuildstudios.partygames;

import com.google.gson.*;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.player.PlayerSkin;
import com.mojang.authlib.GameProfile;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EquipmentSlot;
import org.lwjgl.glfw.GLFW;

/** Client-only carousel shooting gallery. All scenery, targets and hits are rendered locally. */
public final class PartyToyMania {
    private PartyToyMania(){}
    private static final int LIGHT=15728880;
    private enum Mat {
        PAINT("white_concrete"), OAK("oak_planks"), SPRUCE("spruce_planks"), DARK_OAK("dark_oak_planks"),
        BIRCH("birch_planks"), RED_CLAY("red_terracotta"), YELLOW_CLAY("yellow_terracotta"), BROWN_CLAY("brown_terracotta"),
        GREEN_CLAY("green_terracotta"), BLUE_CLAY("blue_terracotta"), ORANGE_CLAY("orange_terracotta"), WHITE_CLAY("white_terracotta"),
        BRICK("bricks"), STONE("stone_bricks"), BLACKSTONE("polished_blackstone"), DEEPSLATE("deepslate_tiles"),
        SANDSTONE("sandstone_top"), RED_SAND("red_sandstone"), COPPER("cut_copper"), OX_COPPER("oxidized_cut_copper"),
        GOLD("gold_block"), IRON("iron_block"), QUARTZ("quartz_block_side"), HAY("hay_block_side"),
        LOG("stripped_spruce_log"), WOOL("white_wool"), CONCRETE("light_gray_concrete"), BOOKS("bookshelf"),
        LAMP("redstone_lamp_on"), PRISMARINE("dark_prismarine"), BARREL("barrel_side"), PURPLE("purple_concrete"), RED_WOOL("red_wool"), MAGENTA("magenta_terracotta");
        final Identifier texture; Mat(String path){texture=Identifier.fromNamespaceAndPath("minecraft","textures/block/"+path+".png");}
    }
    private static final Path FILE=FabricLoader.getInstance().getConfigDir().resolve("partygames-toystory-mania.json");
    private static final Gson GSON=new GsonBuilder().setPrettyPrinting().create();
    private static final Map<String,Arena> MAPS=new LinkedHashMap<>();
    private record Arena(String name,String scope,double x,double y,double z,float yaw){}
    private record Box(float x,float y,float z,float w,float h,float d,int color,Mat material,String model){}
    private record Spark(ToyManiaRules.Scene scene,ToyManiaRules.Target target,long at,int points){}
    private record Shot(ToyManiaRules.Scene scene,double ox,double oy,double oz,double x,double y,double z,long at){}
    private static final ArrayList<Spark> SPARKS=new ArrayList<>();
    private static final EnumMap<ToyManiaRules.Scene,List<Box>> ROOM_CACHE=new EnumMap<>(ToyManiaRules.Scene.class),BOOTH_CACHE=new EnumMap<>(ToyManiaRules.Scene.class),SCREEN_BOOTH_CACHE=new EnumMap<>(ToyManiaRules.Scene.class),SCREEN_ENTRY_CACHE=new EnumMap<>(ToyManiaRules.Scene.class);
    private static boolean loaded,preview;
    private static ToyManiaRules.ViewMode preferredView=ToyManiaRules.ViewMode.THREE_D;
    private static ToyManiaRules.ViewMode view(){return game!=null?game.view():buzzPreview!=null?ToyManiaRules.ViewMode.THREE_D:preferredView;}
    private static boolean screenMode(){return view()==ToyManiaRules.ViewMode.SCREEN;}
    private static BuzzRideRoute buzzRoute;
    private static Arena buzzPreview;
    private static boolean buzzLoading,buzzAwaiting;
    private static long buzzGeneration,buzzProgress,buzzTrackNanos;
    private static int buzzDrift;
    private static double buzzEyeOffset;
    private record PreparedBuzz(RidePathRecording.Route source,BuzzRideRoute route){}
    private static String selected="";
    private static ToyManiaRules game;
    private static Arena arena;
    private static Object world;
    private static long started,lastFire,finished,feedbackAt,resultCelebrated;
    private static final long RESULT_TRAVEL_MS=6000, RIDE_AUDIO_MS=324500;
    private record PodiumRider(String key,String name,UUID uuid,int score,int hits,int shots){}
    private static final Map<String,PartySkinPlayer> podiumActors=new HashMap<>();
    private static final Set<String> nativePodium=new HashSet<>();
    private static int mouseDown,consumed,lastScore;
    private static Shot lastShot;
    private static final Map<String,PartyNpcPet> rideActors=new HashMap<>();
    private static Object rideActorLevel;
    private static String blasterModel="";
    private static final Map<String,String> HATS=new HashMap<>();
    private static final Map<String,ItemStack> rideHats=new HashMap<>();
    private static ItemStack rideBlaster=ItemStack.EMPTY;
    private record Invite(String id,String host,String lobby,long at,Arena room,ToyManiaRules.ViewMode view){}
    private record Racer(String name,int score,int hits,int shots,boolean done){}
    private static Invite invite;
    private static String session="",partyHost="",partyLobby="";
    private static final Map<String,Racer> racers=new HashMap<>();
    private static long lastReport;
    private static SimpleSoundInstance rideAudio;
    private static boolean rideAudioStarted;
    private static ToyManiaRules.Scene latestScene,rearScene;
    private static List<ToyManiaRules.Target> latestTargets=List.of(),rearTargets=List.of();
    private static boolean shared(){return !session.isEmpty();}
    private static String own(){return PartyGamesRelayClient.playerId();}
    private static boolean member(String id){return PartyGamesRelayClient.players().stream().anyMatch(p->p.id().equals(id));}
    private static boolean hostActor(String id){return PartyGamesRelayClient.players().stream().anyMatch(p->p.id().equals(id)&&p.host());}
    private static String name(String id){return PartyGamesRelayClient.players().stream().filter(p->p.id().equals(id)).map(PartyGamesRelayClient.Player::name).findFirst().orElse("Rider");}
    private static JsonObject packet(String kind){JsonObject j=new JsonObject();j.addProperty("kind",kind);j.addProperty("session",session);return j;}
    private static void send(JsonObject j,boolean hostOnly){PartyGamesRelayClient.sendToyManiaEvent(j,hostOnly);}
    private static String leaderboard(){return racers.values().stream().sorted(Comparator.comparingInt(Racer::score).reversed().thenComparing(Comparator.comparingInt(Racer::hits).reversed()).thenComparing(Racer::name)).limit(4).map(r->r.name+" "+r.score+" ("+(r.shots==0?0:Math.round(100d*r.hits/r.shots))+"%)").reduce((a,b)->a+" | "+b).orElse("No riders");}
    private static void report(boolean done){
        if(!shared()||game==null)return;
        Racer r=new Racer(name(own()),game.score(),game.hits(),game.shots(),done);racers.put(own(),r);
        JsonObject j=packet("score");j.addProperty("score",r.score);j.addProperty("hits",r.hits);j.addProperty("shots",r.shots);j.addProperty("done",done);send(j,false);lastReport=System.currentTimeMillis();
    }
    private static boolean validRoom(Arena a){return a!=null&&a.name!=null&&a.name.matches("[a-zA-Z0-9_-]{1,40}")&&a.scope!=null&&a.scope.length()<512&&Double.isFinite(a.x)&&Math.abs(a.x)<30_000_000&&Double.isFinite(a.z)&&Math.abs(a.z)<30_000_000&&Double.isFinite(a.y)&&Math.abs(a.y)<2048&&Float.isFinite(a.yaw);}
    public static void receive(String actor,JsonObject j){
        try{
            if(actor.equals(own())||!member(actor)||!PartyGamesRelayClient.isConnected())return;
            String kind=j.get("kind").getAsString(),id=j.get("session").getAsString();
            if(!id.matches("[0-9a-fA-F-]{36}"))return;
            long now=System.currentTimeMillis();
            if(kind.equals("invite")){
                if(!hostActor(actor)||active())return;
                long at=j.get("at").getAsLong();Arena a=GSON.fromJson(j.get("room"),Arena.class);
                if(!validRoom(a)||at<now+1000||at>now+45000)return;
                ToyManiaRules.ViewMode mode=ToyManiaRules.ViewMode.parse(j.has("view")?j.get("view").getAsString():"3d");
                invite=new Invite(id,actor,PartyGamesRelayClient.lobbyCode(),at,a,mode);
                notice(name(actor)+" invites you to a synchronized ride. Stand in your ride seat and /toystory join before countdown ends.");return;
            }
            if(!shared()||!session.equals(id)||!partyLobby.equals(PartyGamesRelayClient.lobbyCode()))return;
            if(kind.equals("stop")&&actor.equals(partyHost)&&hostActor(actor)){stopLocal();notice("The host stopped the ride.");return;}
            if(kind.equals("join")&&elapsed()<0){racers.putIfAbsent(actor,new Racer(name(actor),0,0,0,false));report(false);return;}
            if(kind.equals("leave")){racers.remove(actor);return;}
            if(!kind.equals("score"))return;
            int score=j.get("score").getAsInt(),hits=j.get("hits").getAsInt(),shots=j.get("shots").getAsInt();boolean done=j.get("done").getAsBoolean();Racer old=racers.get(actor);
            if(score<0||hits<0||shots<hits||shots>Math.max(0,elapsed())/120+25||score>hits*3000L||done&&elapsed()<game.duration()-2000)return;
            if(old!=null&&(old.done||score<old.score||hits<old.hits||shots<old.shots))return;
            racers.put(actor,new Racer(name(actor),score,hits,shots,done));
        }catch(RuntimeException ignored){}
    }
    private static String scope(){return PartyNightShowSetup.scope();}
    private static String key(String name){return scope()+"|"+name.toLowerCase(Locale.ROOT);}
    private static void load(){
        if(loaded)return;loaded=true;
        try{if(Files.exists(FILE)&&Files.size(FILE)<524288)try(var reader=Files.newBufferedReader(FILE)){
            JsonObject j=JsonParser.parseReader(reader).getAsJsonObject();
            if(j.has("selected"))selected=j.get("selected").getAsString();
            if(j.has("view"))preferredView=ToyManiaRules.ViewMode.parse(j.get("view").getAsString());
            if(j.has("blaster")&&j.get("blaster").isJsonPrimitive()){String raw=j.get("blaster").getAsString();if(raw.length()<=65536)blasterModel=raw;}
            if(j.has("hats")&&j.get("hats").isJsonObject())for(String role:List.of("woody","jessie","buzz"))if(j.getAsJsonObject("hats").has(role)){String raw=j.getAsJsonObject("hats").get(role).getAsString();if(raw.length()<=65536)HATS.put(role,raw);}
            for(JsonElement e:j.getAsJsonArray("arenas")){Arena a=GSON.fromJson(e,Arena.class);
                if(a!=null&&a.name!=null&&a.name.matches("[a-zA-Z0-9_-]{1,40}")&&a.scope!=null&&a.scope.length()<512&&Double.isFinite(a.x)&&Double.isFinite(a.y)&&Double.isFinite(a.z)&&Float.isFinite(a.yaw)&&MAPS.size()<128)MAPS.put(a.scope+"|"+a.name.toLowerCase(Locale.ROOT),a);
            }
        }}catch(Exception ignored){}
    }
    private static void save() throws IOException{
        Files.createDirectories(FILE.getParent());Path tmp=Files.createTempFile(FILE.getParent(),"toy-mania",".tmp");
        try{
            JsonObject j=new JsonObject();j.addProperty("selected",selected);j.addProperty("view",preferredView==ToyManiaRules.ViewMode.SCREEN?"screen":"3d");j.addProperty("blaster",blasterModel);j.add("hats",GSON.toJsonTree(HATS));j.add("arenas",GSON.toJsonTree(MAPS.values()));
            Files.writeString(tmp,GSON.toJson(j));
            try{Files.move(tmp,FILE,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}catch(AtomicMoveNotSupportedException ex){Files.move(tmp,FILE,StandardCopyOption.REPLACE_EXISTING);}
        }finally{Files.deleteIfExists(tmp);}
    }
    private static Arena current(){load();Arena a=MAPS.get(selected);if(a!=null&&a.scope.equals(scope()))return a;return MAPS.values().stream().filter(v->v.scope.equals(scope())).findFirst().orElse(null);}
    private static Arena capture(String name){var p=Minecraft.getInstance().player;if(p==null)return null;var v=p.getEyePosition(1f);return new Arena(name,scope(),v.x,v.y,v.z,p.getYRot());}
    private static int say(FabricClientCommandSource s,String text,boolean good){s.sendFeedback(Component.literal((good?"§a":"§e")+text));return good?1:0;}
    private static void notice(String text){var p=Minecraft.getInstance().player;if(p!=null)p.sendSystemMessage(Component.literal("§6[Midway Mania] §r"+text));}
    private static int setArena(String name,boolean replace,FabricClientCommandSource s){
        load();if(active())return say(s,"Stop the current ride first.",false);
        if(!name.matches("[a-zA-Z0-9_-]{1,40}"))return say(s,"Use a short arena name with letters, digits or underscores.",false);
        String k=key(name);Arena before=MAPS.get(k);if(!replace&&before!=null)return say(s,"Arena exists. Use anchor to replace its location.",false);
        Arena a=capture(name);if(a==null)return say(s,"Enter your 10×10 room first.",false);String prior=selected;
        MAPS.put(k,a);selected=k;try{save();}catch(IOException e){if(before==null)MAPS.remove(k);else MAPS.put(k,before);selected=prior;return say(s,"Could not save arena.",false);}
        buzzPreview=null;preview=true;return say(s,"Saved "+name+" at your viewpoint. Face the main gallery and use /amap toystory preview to toggle the layout.",true);
    }
    private static int select(String name,FabricClientCommandSource s){load();if(active())return say(s,"Stop the current ride first.",false);String k=key(name);if(!MAPS.containsKey(k))return say(s,"No arena by that name in this world.",false);String old=selected;selected=k;try{save();}catch(IOException e){selected=old;return say(s,"Could not save selection.",false);}buzzPreview=null;return say(s,"Selected "+name,true);}
    private static int chooseView(FabricClientCommandSource s,ToyManiaRules.ViewMode next,boolean launch){
        load();if(active())return say(s,"Stop the current ride before changing the view.",false);var prior=preferredView;preferredView=next;
        try{save();}catch(IOException e){preferredView=prior;return say(s,"Could not save ride view.",false);}
        if(launch)return start(s);
        return say(s,"Toy Story Mania view: "+(screenMode()?"SCREEN (2D)":"3D")+". Use /toystory to start.",true);
    }
    public static LiteralArgumentBuilder<FabricClientCommandSource> commands(String name){
        return ClientCommands.literal(name).executes(c->start(c.getSource()))
            .then(ClientCommands.literal("start").executes(c->start(c.getSource())))
            .then(ClientCommands.literal("screen").executes(c->chooseView(c.getSource(),ToyManiaRules.ViewMode.SCREEN,true)))
            .then(ClientCommands.literal("3d").executes(c->chooseView(c.getSource(),ToyManiaRules.ViewMode.THREE_D,true)))
            .then(ClientCommands.literal("mode").then(ClientCommands.literal("screen").executes(c->chooseView(c.getSource(),ToyManiaRules.ViewMode.SCREEN,false))).then(ClientCommands.literal("3d").executes(c->chooseView(c.getSource(),ToyManiaRules.ViewMode.THREE_D,false))))
            .then(ClientCommands.literal("test").executes(c->start(c.getSource())))
            .then(ClientCommands.literal("solo").executes(c->start(c.getSource())))
            .then(ClientCommands.literal("party").executes(c->startParty(c.getSource())))
            .then(ClientCommands.literal("join").executes(c->joinParty(c.getSource())))
            .then(ClientCommands.literal("scores").executes(c->say(c.getSource(),shared()?leaderboard():"No party ride active.",shared())))
            .then(ClientCommands.literal("stop").executes(c->{stop();return say(c.getSource(),"Ride stopped.",true);}))
            .then(ClientCommands.literal("leave").executes(c->{stop();return say(c.getSource(),"Ride stopped.",true);}))
            .then(ClientCommands.literal("guide").executes(c->guide(c.getSource())));
    }
    private static LiteralArgumentBuilder<FabricClientCommandSource> buzzRouteCommand(String label,boolean showPreview){
        return ClientCommands.literal(label).executes(c->requestBuzz(c.getSource(),"Buzz",showPreview))
            .then(ClientCommands.argument("recording",StringArgumentType.string()).suggests((c,b)->net.minecraft.commands.SharedSuggestionProvider.suggest(PartyRideRecorder.localRecordings(),b))
                .executes(c->requestBuzz(c.getSource(),StringArgumentType.getString(c,"recording"),showPreview)));
    }
    public static LiteralArgumentBuilder<FabricClientCommandSource> buzzCommands(String name){
        return ClientCommands.literal(name).executes(c->requestBuzz(c.getSource(),"Buzz",false))
            .then(buzzRouteCommand("start",false)).then(buzzRouteCommand("preview",true))
            .then(ClientCommands.literal("stop").executes(c->{if(buzzRoute==null&&buzzPreview==null&&!buzzLoading)return say(c.getSource(),"No Mania 2 ride is active.",false);stop();return say(c.getSource(),"Toy Story Mania 2 stopped.",true);}))
            .then(ClientCommands.literal("guide").executes(c->say(c.getSource(),"/riderecord start Buzz • ride normally facing the gallery • /riderecord stop • return to boarding • /toystory2 start Buzz. /toystory2 preview Buzz shows the entrance; /toystory2 stop exits. Mania 1 stays separate.",true)));
    }
    private static Arena buzzArena(BuzzRideRoute.Frame f,double eyeOffset){return new Arena("Buzz_Mania_2",scope(),f.x(),f.y()+eyeOffset,f.z(),f.yaw());}
    private static Arena previewArena(){return buzzPreview!=null?buzzPreview:current();}
    private static void clearBuzz(){
        buzzGeneration++;buzzLoading=buzzAwaiting=false;buzzRoute=null;buzzPreview=null;buzzProgress=buzzTrackNanos=0;buzzDrift=0;
    }
    private static int requestBuzz(FabricClientCommandSource source,String recording,boolean showPreview){
        if(active()||buzzLoading)return say(source,"Stop the active ride or wait for the recording to load.",false);
        if(!WorldGameExclusivity.allowOther()||PartySmallWorld.active()||PartyNightShow.active()||PartyStageShow.active())return say(source,"Stop your current experience first.",false);
        var mc=Minecraft.getInstance();if(mc.level==null||mc.player==null)return say(source,"Enter the recorded ride's world first.",false);
        var expectedWorld=mc.level;long token=++buzzGeneration;buzzLoading=true;
        java.util.concurrent.CompletableFuture.supplyAsync(()->{try{
            var raw=PartyRideRecorder.readLocalRecording(recording);return new PreparedBuzz(raw,BuzzRideRoute.build(raw));
        }catch(IOException|RuntimeException ex){throw new java.util.concurrent.CompletionException(ex);}}).whenComplete((prepared,error)->mc.execute(()->{
            if(token!=buzzGeneration)return;buzzLoading=false;
            if(error!=null){notice("Could not load Buzz recording: "+(error.getCause()==null?error.getMessage():error.getCause().getMessage()));return;}
            if(mc.level!=expectedWorld||mc.player==null||!PartyRideRecorder.matchesLocalWorld(prepared.source())){notice("Buzz recording belongs to another server or dimension.");return;}
            if(active()||WorldGameExclusivity.active()||PartySmallWorld.active()||PartyNightShow.active()||PartyStageShow.active())return;
            var p=mc.player;var path=prepared.route();if(path.startDistance(p.getX(),p.getY(),p.getZ())>BuzzRideRoute.START_RADIUS){notice("Return to the Buzz recording's boarding point (within 8 blocks).");return;}
            double eyeOffset=p.getEyePosition(1f).y-p.getY();Arena entrance=buzzArena(path.first(),eyeOffset);
            if(showPreview){preview=true;buzzPreview=entrance;prepareRideActors();notice("Mania 2 entrance preview ready. /toystory2 stop closes it.");return;}
            begin(entrance,System.currentTimeMillis(),"","","");buzzRoute=path;buzzEyeOffset=eyeOffset;buzzProgress=0;buzzTrackNanos=System.nanoTime();buzzDrift=0;buzzAwaiting=path.mounted()&&!p.isPassenger();
            notice(buzzAwaiting?"Toy Story Mania 2 armed. Board your real Buzz vehicle normally.":"Toy Story Mania 2 started. Follow the recorded ride; aim and shoot the virtual targets.");
        }));
        return say(source,"Loading local Buzz recording for Toy Story Mania 2…",true);
    }
    private static boolean tickBuzz(Minecraft mc){
        var p=mc.player;if(buzzRoute==null||p==null)return false;
        long now=System.nanoTime();double x=p.getX(),y=p.getY(),z=p.getZ();
        if(buzzAwaiting){
            if(buzzRoute.startDistance(x,y,z)>BuzzRideRoute.START_RADIUS){stopLocal();notice("Left the recorded boarding point; Mania 2 cancelled.");return false;}
            if(!p.isPassenger())return false;
            buzzAwaiting=false;buzzEyeOffset=p.getEyePosition(1f).y-p.getY();buzzTrackNanos=now;notice("Boarded — Toy Story Mania 2 begins!");
        }
        if(finished>0)return true;
        long expected=Math.min(buzzRoute.duration(),buzzProgress+Math.max(0,Math.min(250,(now-buzzTrackNanos)/1_000_000L)));buzzTrackNanos=now;
        var match=buzzRoute.nearest(x,y,z,buzzProgress,expected);
        if(match==null||match.error()>BuzzRideRoute.MAX_DRIFT||buzzRoute.mounted()&&!p.isPassenger()&&buzzRoute.duration()-buzzProgress>1500){
            if(++buzzDrift>=40){stopLocal();notice("Left the recorded Buzz route; Mania 2 stopped.");}return false;
        }
        buzzDrift=0;buzzProgress=Math.max(buzzProgress,match.frame().ms());
        if(buzzRoute.duration()-buzzProgress<1200&&match.error()<1.1&&expected>=buzzRoute.duration()-100)buzzProgress=buzzRoute.duration();
        arena=buzzArena(buzzRoute.at(buzzProgress),buzzEyeOffset);return true;
    }
    private static String rideTitle(){return buzzRoute!=null?"TOY STORY MANIA 2":screenMode()?"MIDWAY MANIA • SCREEN":"MIDWAY MANIA";}
    private static int guide(FabricClientCommandSource s){return say(s,"Build an empty 10×10 interior at least 5 blocks high. Stand in its center facing the screen and use /amap toystory create <name>. /amap toystory preview toggles layout; /toystory screen starts the flat shooting screen; /toystory 3d starts the original gallery; /toystory starts your selected view. Host /toystory party and guests /toystory join. Hold a custom blaster and /amap toystory blaster to register it. Aim and left/right click the virtual targets.",true);}
    private static int registerBlaster(FabricClientCommandSource s){
        load();if(active())return say(s,"Stop the ride before registering a blaster.",false);
        var p=Minecraft.getInstance().player;if(p==null||ModelClipboard.source().isEmpty())return say(s,"Hold a custom blaster or capture one with /getmodel first.",false);
        ItemStack held=ModelClipboard.source();String encoded=ModelClipboard.encodeSource();
        if(encoded.isBlank()||encoded.length()>65536||!ItemStack.isSameItemSameComponents(held,HeldModel.decode(encoded,"minecraft:air")))return say(s,"Could not preserve this item's complete model.",false);
        String previous=blasterModel;blasterModel=encoded;
        try{save();}catch(IOException e){blasterModel=previous;return say(s,"Could not save the blaster.",false);}
        return say(s,"Registered "+held.getHoverName().getString()+" as your client-only ride blaster.",true);
    }
    private static int registerHat(String role,FabricClientCommandSource s){
        load();role=role.toLowerCase(Locale.ROOT);
        if(!List.of("woody","jessie","buzz").contains(role))return say(s,"Choose woody, jessie or buzz.",false);
        if(active())return say(s,"Stop the ride before registering a mannequin hat.",false);
        var p=Minecraft.getInstance().player;if(p==null||ModelClipboard.source().isEmpty())return say(s,"Hold the custom hat item or capture one with /getmodel first.",false);
        ItemStack held=ModelClipboard.source();String encoded=ModelClipboard.encodeSource();
        if(encoded.isBlank()||encoded.length()>65536||!ItemStack.isSameItemSameComponents(held,HeldModel.decode(encoded,"minecraft:air")))return say(s,"Could not preserve the hat's complete item components.",false);
        String before=HATS.put(role,encoded);try{save();}catch(IOException ex){if(before==null)HATS.remove(role);else HATS.put(role,before);return say(s,"Could not save the mannequin hat.",false);}
        return say(s,"Registered "+held.getHoverName().getString()+" for "+role+"'s mannequin.",true);
    }
    public static ItemStack heldStack(){return controlsActive()&&!rideBlaster.isEmpty()?rideBlaster:null;}
    public static boolean blasterEquipped(){return heldStack()!=null;}
    public static LiteralArgumentBuilder<FabricClientCommandSource> setupCommands(){
        var root=ClientCommands.literal("toystory").requires(c->PartyGamesClient.authorizedDeveloper()).executes(c->guide(c.getSource()));
        root.then(ClientCommands.literal("guide").executes(c->guide(c.getSource())));
        for(String command:List.of("blaster","setblaster"))root.then(ClientCommands.literal(command).executes(c->registerBlaster(c.getSource())));
        for(String command:List.of("hat","sethat"))root.then(ClientCommands.literal(command).then(ClientCommands.argument("character",StringArgumentType.word()).executes(c->registerHat(StringArgumentType.getString(c,"character"),c.getSource()))));
        for(boolean replace:new boolean[]{false,true})root.then(ClientCommands.literal(replace?"anchor":"create").then(ClientCommands.argument("name",StringArgumentType.word()).executes(c->setArena(StringArgumentType.getString(c,"name"),replace,c.getSource()))));
        root.then(ClientCommands.literal("use").then(ClientCommands.argument("name",StringArgumentType.word()).executes(c->select(StringArgumentType.getString(c,"name"),c.getSource()))));
        root.then(ClientCommands.literal("list").executes(c->{load();for(Arena a:MAPS.values())if(a.scope.equals(scope()))c.getSource().sendFeedback(Component.literal("§e"+a.name+" §7"+Math.round(a.x)+" "+Math.round(a.y)+" "+Math.round(a.z)));return 1;}));
        root.then(ClientCommands.literal("preview").executes(c->{if(active())return say(c.getSource(),"Stop the ride before previewing.",false);if(current()==null)return say(c.getSource(),"Create an arena first.",false);if(buzzPreview!=null){buzzPreview=null;preview=false;}preview=!preview;return say(c.getSource(),"Layout preview "+(preview?"on":"off")+".",true);}));
        root.then(ClientCommands.literal("test").executes(c->start(c.getSource())));
        root.then(ClientCommands.literal("stop").executes(c->{stop();return say(c.getSource(),"Ride stopped.",true);}));
        return root;
    }
    private static double distance(Arena a,Vec3 eye){double dx=eye.x-a.x,dy=eye.y-a.y,dz=eye.z-a.z;return dx*dx+dy*dy+dz*dz;}
    private static Arena readyRoom(FabricClientCommandSource s,Arena offered){
        if(active()){say(s,"Ride already active. Use /toystory stop first.",false);return null;}
        if(!WorldGameExclusivity.allowOther())return null;
        var mc=Minecraft.getInstance();if(mc.player==null||mc.level==null){say(s,"Enter a world first.",false);return null;}
        Vec3 eye=mc.player.getEyePosition(1f);Arena a=current();
        if(offered!=null&&offered.scope.equals(scope())&&distance(offered,eye)<=6.25)a=offered;
        else if(a==null&&offered==null)a=capture("practice");
        if(a==null||distance(a,eye)>6.25){say(s,"Return to the selected ride centre or either seat first.",false);return null;}
        return a;
    }
    private static int start(FabricClientCommandSource s){
        Arena a=readyRoom(s,null);if(a==null)return 0;
        begin(a,System.currentTimeMillis(),"","","",preferredView);
        return say(s,"Midway Mania is starting. Stay seated — aim and click!",true);
    }
    private static int startParty(FabricClientCommandSource s){
        if(!PartyGamesRelayClient.isConnected()||!PartyGamesRelayClient.isHost())return say(s,"Only the connected party host can start. Guests use /toystory join.",false);
        Arena a=readyRoom(s,null);if(a==null)return 0;long when=System.currentTimeMillis()+15_000;
        begin(a,when,UUID.randomUUID().toString(),own(),PartyGamesRelayClient.lobbyCode(),preferredView);
        JsonObject j=packet("invite");j.addProperty("at",when);j.addProperty("view",screenMode()?"screen":"3d");j.add("room",GSON.toJsonTree(a));send(j,true);report(false);
        return say(s,"Party ride begins in 15 seconds. Guests stand in their seat and /toystory join.",true);
    }
    private static int joinParty(FabricClientCommandSource s){
        Invite inv=invite;long now=System.currentTimeMillis();
        if(inv==null||inv.at-now<1000||!PartyGamesRelayClient.isConnected()||!inv.lobby.equals(PartyGamesRelayClient.lobbyCode())||!hostActor(inv.host))return say(s,"No upcoming ride. Ask party host to use /toystory party.",false);
        Arena a=readyRoom(s,inv.room);if(a==null)return 0;
        begin(a,inv.at,inv.id,inv.host,inv.lobby,inv.view);send(packet("join"),false);report(false);
        return say(s,"Joined! Same galleries, same countdown, your own score.",true);
    }
    private static void begin(Arena a,long when,String share,String host,String lobby){begin(a,when,share,host,lobby,ToyManiaRules.ViewMode.THREE_D);}
    private static void begin(Arena a,long when,String share,String host,String lobby,ToyManiaRules.ViewMode mode){
        var mc=Minecraft.getInstance();clearBuzz();restoreFov();stopAudio();rideAudioStarted=false;
        arena=a;world=mc.level;preview=false;game=new ToyManiaRules(mode);rideBlaster=HeldModel.decode(blasterModel,"minecraft:air");rideHats.clear();HATS.forEach((role,model)->{ItemStack hat=HeldModel.decode(model,"minecraft:air");if(!hat.isEmpty())rideHats.put(role,hat);});SPARKS.clear();lastShot=null;lastScore=0;lastFire=finished=feedbackAt=resultCelebrated=0;podiumActors.clear();nativePodium.clear();rideActors.clear();rideActorLevel=null;prepareRideActors();
        latestScene=rearScene=null;latestTargets=rearTargets=List.of();session=share;partyHost=host;partyLobby=lobby;racers.clear();lastReport=0;invite=null;
        if(shared())racers.put(own(),new Racer(name(own()),0,0,0,false));
        started=System.nanoTime()+Math.max(0,when-System.currentTimeMillis())*1_000_000L;mouseDown=mouseMask();consumed=mouseDown;
        GameViewOverrides.acquire("toy",mc);mc.gui.setScreen(null);
    }
    public static boolean active(){return game!=null;}
    public static boolean visible(){return active()&&!buzzAwaiting||preview&&previewArena()!=null;}
    public static boolean controlsActive(){return active()&&!buzzAwaiting;}
    private static long elapsed(){if(game==null)return 0;if(buzzRoute==null)return (System.nanoTime()-started)/1_000_000;if(buzzAwaiting)return -1000;return finished>0?game.duration()+Math.max(0,System.currentTimeMillis()-finished):buzzRoute.galleryTime(buzzProgress,game.duration());}
    private static long resultAge(long t){return game==null?0:Math.max(0,t-game.duration());}
    private static void restoreFov(){GameViewOverrides.release("toy",Minecraft.getInstance());}
    public static void stop(){if(shared()&&PartyGamesRelayClient.isConnected()&&partyLobby.equals(PartyGamesRelayClient.lobbyCode())){boolean host=partyHost.equals(own())&&PartyGamesRelayClient.isHost();send(packet(host?"stop":"leave"),host);}stopLocal();}
    private static void stopAudio(){if(rideAudio!=null){try{Minecraft.getInstance().getSoundManager().stop(rideAudio);}catch(RuntimeException ignored){}rideAudio=null;}}
    private static void syncAudio(long t){if(buzzRoute!=null||t<0||rideAudioStarted)return;rideAudioStarted=true;try{rideAudio=SimpleSoundInstance.forUI(SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath("partygames","events/toy_mania_full_ride")),1f,.9f);Minecraft.getInstance().getSoundManager().play(rideAudio);}catch(RuntimeException ignored){rideAudio=null;}}
    private static void stopLocal(){clearBuzz();stopAudio();rideAudioStarted=false;restoreFov();game=null;arena=null;world=null;preview=false;rideActors.clear();rideActorLevel=null;rideBlaster=ItemStack.EMPTY;rideHats.clear();SPARKS.clear();lastShot=null;finished=resultCelebrated=0;podiumActors.clear();nativePodium.clear();mouseDown=consumed=0;session=partyHost=partyLobby="";racers.clear();latestScene=rearScene=null;latestTargets=rearTargets=List.of();}
    private static int mouseMask(){long h=GLFW.glfwGetCurrentContext();if(h==0||GLFW.glfwGetWindowAttrib(h,GLFW.GLFW_FOCUSED)==0)return 0;return (GLFW.glfwGetMouseButton(h,GLFW.GLFW_MOUSE_BUTTON_LEFT)==GLFW.GLFW_PRESS?1:0)|(GLFW.glfwGetMouseButton(h,GLFW.GLFW_MOUSE_BUTTON_RIGHT)==GLFW.GLFW_PRESS?2:0);}
    public static boolean intercept(int button){
        if(!controlsActive())return false;int bit=1<<button;
        if((consumed&bit)==0){consumed|=bit;fire();}
        return true;
    }
    private static Vec3 local(Vec3 p,Arena a,boolean point){
        double angle=Math.toRadians(-a.yaw),cs=Math.cos(angle),sn=Math.sin(angle),x=p.x-(point?a.x:0),y=p.y-(point?a.y:0),z=p.z-(point?a.z:0);
        return new Vec3(cs*x-sn*z,y,sn*x+cs*z);
    }
    private static Vec3 worldPoint(Arena a,double x,double y,double z){double r=Math.toRadians(a.yaw),cs=Math.cos(r),sn=Math.sin(r);return new Vec3(a.x+cs*x-sn*z,a.y+y,a.z+sn*x+cs*z);}
    private static void sound(String name,float pitch,float volume){
        try{Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath("minecraft",name)),pitch,volume));}catch(RuntimeException ignored){}
    }
    private static String shotSound(ToyManiaRules.Scene scene){return switch(scene){case PRACTICE,FARM,PLATES->"entity.snowball.throw";case VOLCANO,CARNIVAL->"entity.arrow.shoot";case ROCKET->"block.note_block.pling";};}
    private static String hitSound(ToyManiaRules.Scene scene){return switch(scene){case PRACTICE->"entity.experience_orb.pickup";case FARM->"entity.chicken.egg";case VOLCANO->"entity.firework_rocket.blast";case PLATES->"block.glass.break";case ROCKET->"block.note_block.chime";case CARNIVAL->"entity.arrow.hit_player";};}
    private static void fire(){
        if(game==null||finished>0||Minecraft.getInstance().gui.screen()!=null)return;
        long time=elapsed(),wall=System.currentTimeMillis();if(!game.canShoot(time)||wall-lastFire<120)return;lastFire=wall;
        var p=Minecraft.getInstance().player;if(p==null)return;
        Vec3 eye=local(p.getEyePosition(1f),arena,true),look=local(p.getViewVector(1f),arena,false).normalize();
        var scene=game.cue(time).scene();
        Vec3 muzzle=eye.add(look.scale(.36)).add(.12,-.23,0);
        var h=game.fire(time,eye.x,eye.y,eye.z,look.x,look.y,look.z);
        if(h!=null){SPARKS.add(new Spark(scene,h.target(),time,h.score()));if(SPARKS.size()>32)SPARKS.remove(0);lastShot=new Shot(scene,muzzle.x,muzzle.y,muzzle.z,h.target().x(),h.target().y(),h.target().z(),time);lastScore=h.score();sound(hitSound(scene),1.15f+(h.target().points()>400?.22f:0),.72f);}
        else {Vec3 miss=eye.add(look.scale(3.5));lastShot=new Shot(scene,muzzle.x,muzzle.y,muzzle.z,miss.x,miss.y,miss.z,time);lastScore=0;sound(shotSound(scene),1.15f,.48f);}
        feedbackAt=time;
    }
    public static void tick(Minecraft mc){
        if(game==null)return;
        if(shared()&&(!PartyGamesRelayClient.isConnected()||!partyLobby.equals(PartyGamesRelayClient.lobbyCode())||!hostActor(partyHost))){stopLocal();notice("Party ride disconnected.");return;}
        if(mc.level!=world||mc.player==null||buzzRoute==null&&distance(arena,mc.player.getEyePosition(1f))>6.25){stop();notice("Ride ended because you left the seat.");return;}
        if(buzzRoute!=null&&!tickBuzz(mc))return;
        int mask=mouseMask(),fresh=mask&~mouseDown;mouseDown=mask;consumed&=mask;
        if(mc.gui.screen()!=null)consumed|=mask;else for(int b=0;b<2;b++)if((fresh&(1<<b))!=0&&(consumed&(1<<b))==0){consumed|=1<<b;fire();}
        long t=elapsed();syncAudio(t);if(t<0)return;var cue=game.cue(t);
        if(latestScene!=null&&latestScene!=cue.scene()){rearScene=latestScene;rearTargets=latestTargets;latestScene=null;latestTargets=List.of();}
        game.advance(t);SPARKS.removeIf(s->t-s.at>600);
        if(!cue.transition()&&!cue.done()&&!ToyManiaRules.shootingOpen(cue)){SPARKS.clear();lastShot=null;feedbackAt=0;}
        if(!cue.transition()&&!cue.done()){latestScene=cue.scene();latestTargets=game.targets(t);}
        if(shared()&&finished==0&&System.currentTimeMillis()-lastReport>=900)report(false);
        if(game.cue(t).done()&&finished==0){finished=System.currentTimeMillis();restoreFov();if(shared())report(true);notice("Final score: "+game.score()+" — "+game.accuracy()+"% accuracy.");}
        if(finished>0&&resultAge(t)>=RESULT_TRAVEL_MS&&resultCelebrated==0){resultCelebrated=System.currentTimeMillis();RhythmCelebration.start();}
        // Continuous captured audio lasts through the results/exit cue. Every
        // synchronized rider independently exits at the same playhead, without
        // a host stop packet truncating another client's last few milliseconds.
        if(t>=(buzzRoute==null?RIDE_AUDIO_MS:game.duration()+RESULT_TRAVEL_MS+5000)){String title=rideTitle();stopLocal();notice(title+" complete!");}
    }
    public static void hud(GuiGraphicsExtractor g){
        if(game==null)return;var mc=Minecraft.getInstance();if(mc.player==null)return;int w=g.guiWidth(),h=g.guiHeight(),cx=w/2;if(buzzAwaiting){g.centeredText(mc.font,Component.literal("MANIA 2 • BOARD THE BUZZ RIDE"),cx,h/3,0xffffd650);return;}long t=elapsed();var cue=game.cue(t);
        if(finished>0||cue.done()){
            long age=resultAge(t);
            if(resultCelebrated>0)RhythmCelebration.hud(g,System.currentTimeMillis()-resultCelebrated);
            // Keep the actual 3D result booth clearly visible instead of covering
            // the riders and their scoreboards with a large modal results card.
            g.fill(0,0,w,25,0xdc281740);
            g.centeredText(mc.font,Component.literal(rideTitle()+(age<RESULT_TRAVEL_MS?" • FINAL SCORES":" • RESULTS")),cx,4,0xffffe1a4);
            if(shared())g.centeredText(mc.font,Component.literal(mc.font.plainSubstrByWidth(leaderboard(),Math.max(20,w-12))),cx,14,0xfff7ebff);
            else g.centeredText(mc.font,Component.literal("SCORE "+game.score()+"  •  "+game.accuracy()+"% accuracy"),cx,14,0xfff7ebff);
            if(age>=RESULT_TRAVEL_MS)g.centeredText(mc.font,Component.literal(game.hits()+"/"+game.shots()+" hits • best streak "+game.bestStreak()),cx,h-13,0xfffff2d0);
            return;
        }
        g.fill(0,0,w,35,0xe3261840);g.centeredText(mc.font,Component.literal(rideTitle()+"  •  "+cue.scene().title+"  "+(cue.index()+1)+"/"+ToyManiaRules.SCENES.size()),cx,3,0xffffda54);
        g.centeredText(mc.font,Component.literal("SCORE "+game.score()+"    STREAK "+game.streak()+"    "+game.accuracy()+"%    "+Math.max(0,((cue.transition()?cue.left():ToyManiaRules.shootingLeft(cue))+999)/1000)+"s"),cx,16,0xfff7f1ff);
        int progress=(int)(w*Math.max(0,Math.min(1,(double)t/game.duration())));g.fill(0,30,progress,35,cue.scene().accent);
        if(shared()){String board=mc.font.plainSubstrByWidth("PARTY • "+leaderboard(),Math.max(20,w-12));g.fill(0,35,w,48,0xcb261840);g.centeredText(mc.font,Component.literal(board),cx,37,0xffffe6b2);}
        if(t<0){String waiting=t< -3000?"WAITING FOR RIDERS":"GET READY • "+Math.max(1,(-t+999)/1000);g.centeredText(mc.font,Component.literal(waiting),cx,h/3,0xffffd650);}
        else{
            if(cue.transition()){ /* The gallery title now approaches in 3D along the virtual route. */ }
            else if(cue.elapsed()<9000){String text=(cue.scene()==ToyManiaRules.Scene.CARNIVAL?"Jessie / Woody":cue.scene().host)+": "+cue.scene().caption;String line=mc.font.plainSubstrByWidth(text,Math.max(40,w-20));g.fill(6,h-40,w-6,h-21,0xe61e1632);g.centeredText(mc.font,Component.literal(line),cx,h-35,0xfff9e7b2);}
            if(cue.scene()==ToyManiaRules.Scene.CARNIVAL&&!cue.transition()&&cue.left()>0&&cue.left()<=3000)g.centeredText(mc.font,Component.literal("ENDS IN "+((cue.left()+999)/1000)),cx,h/3,0xffffd650);
            if(t-feedbackAt<700&&feedbackAt>0)g.centeredText(mc.font,Component.literal(lastScore>0?"+"+lastScore:"MISS"),cx,h/2-23,lastScore>0?0xff8fffa0:0xffff8298);
            if(ToyManiaRules.shootingOpen(cue)){
                Vec3 p=local(mc.player.getEyePosition(1f),arena,true),d=local(mc.player.getViewVector(1f),arena,false);
                ToyManiaRules.Target aim=game.aim(t,p.x,p.y,p.z,d.x,d.y,d.z);int c=aim==null?0xfff5efff:0xffffdf4c;
                g.fill(cx-6,h/2,cx-2,h/2+1,c);g.fill(cx+3,h/2,cx+7,h/2+1,c);g.fill(cx,h/2-6,cx+1,h/2-2,c);g.fill(cx,h/2+3,cx+1,h/2+7,c);
                if(aim!=null)g.centeredText(mc.font,Component.literal(aim.points()+" points"),cx,h/2+12,c);
            }
            boolean shootingClosed=!cue.transition()&&!cue.done()&&!ToyManiaRules.shootingOpen(cue);
            if(shootingClosed)g.centeredText(mc.font,Component.literal("SHOOTING COMPLETE"),cx,h/3,0xffffd650);
            g.centeredText(mc.font,Component.literal(shootingClosed?"NEXT GALLERY • /toystory stop":"AIM + LEFT OR RIGHT CLICK • /toystory stop"),cx,h-10,0xfff0e5ff);
        }
    }
    private static double hostX(ToyManiaRules.Scene scene,long time){if(scene==ToyManiaRules.Scene.ROCKET)return ToyManiaRules.SPACE_BUZZ_X;double start=scene==ToyManiaRules.Scene.CARNIVAL?-1.57:-2.00;double p=smooth((time-7500)/4500d);return start+(-3.72-start)*p;}
    private static double jessieX(long time){return 1.42+(3.72-1.42)*smooth((time-9000)/4500d);}
    private static Identifier rideCharacterTexture(String role){
        if(!role.equals("woody")&&!role.equals("jessie"))return null;
        ItemStack customHat=rideHats.get(role);String variant=customHat!=null&&!customHat.isEmpty()?"_hatless":"";
        return Identifier.fromNamespaceAndPath("partygames","textures/entity/toystory/"+role+variant+".png");
    }
    private static boolean hasSkin(String role){
        var mc=Minecraft.getInstance();
        try{String skin=CharacterWardrobe.skin("parade_"+role);Identifier ride=rideCharacterTexture(role);return skin!=null&&!skin.isBlank()||ride!=null&&mc.getResourceManager().getResource(ride).isPresent()||mc.getResourceManager().getResource(Identifier.fromNamespaceAndPath("partygames","textures/entity/parade/"+role+".png")).isPresent();}
        catch(RuntimeException ignored){return false;}
    }
    private static void dress(PartyNpcPet pet,String role){
        ItemStack hat=rideHats.get(role);
        if(hat!=null&&!hat.isEmpty())pet.setItemSlot(EquipmentSlot.HEAD,hat.copy());
    }
    private static List<PodiumRider> podiumRiders(){
        var mc=Minecraft.getInstance();if(mc.player==null||game==null)return List.of();
        List<PodiumRider> riders=new ArrayList<>();
        riders.add(new PodiumRider(shared()?own():"local",mc.player.getName().getString(),mc.player.getUUID(),game.score(),game.hits(),game.shots()));
        if(shared()){
            // Two-seat gallery: the local rider and the leading other competitor.
            // The HUD still lists the party leaderboard for larger groups.
            racers.entrySet().stream().filter(e->!e.getKey().equals(own()))
                .sorted(Comparator.<Map.Entry<String,Racer>>comparingInt(e->e.getValue().score()).reversed().thenComparing(e->e.getKey()))
                .findFirst().ifPresent(e->{
                    UUID uuid=null;for(var p:PartyGamesRelayClient.players())if(p.id().equals(e.getKey()))try{uuid=UUID.fromString(p.uuid());}catch(RuntimeException ignored){}
                    Racer r=e.getValue();riders.add(new PodiumRider(e.getKey(),r.name(),uuid,r.score(),r.hits(),r.shots()));
                });
        }
        return List.copyOf(riders);
    }
    private static double podiumX(int slot,int count){return count==1?0:slot==0?-1.88:1.88;}
    private static PartySkinPlayer podiumActor(PodiumRider rider,int slot){
        PartySkinPlayer existing=podiumActors.get(rider.key());if(existing!=null)return existing;
        var mc=Minecraft.getInstance();if(rider.uuid()==null||mc.level==null||mc.player==null)return null;
        AbstractClientPlayer source=null;
        if(mc.player.getUUID().equals(rider.uuid()))source=mc.player;
        else for(Object p:mc.level.players())if(p instanceof AbstractClientPlayer live&&live.getUUID().equals(rider.uuid())){source=live;break;}
        if(source==null)return null; // Do not invent another player's skin.
        final PlayerSkin skin=source.getSkin();if(skin==null)return null;
        String profileName=source.getName().getString().replaceAll("[^A-Za-z0-9_]","");if(profileName.isBlank())profileName="Rider";if(profileName.length()>16)profileName=profileName.substring(0,16);
        PartySkinPlayer model=new PartySkinPlayer(mc.level,new GameProfile(rider.uuid(),profileName)){@Override public PlayerSkin getSkin(){return skin;}};
        model.setId(-398220-slot);podiumActors.put(rider.key(),model);return model;
    }
    private static void extractPodium(LevelRenderState state){
        var mc=Minecraft.getInstance();List<PodiumRider> riders=podiumRiders();
        for(int i=0;i<riders.size();i++)try{
            PodiumRider rider=riders.get(i);PartySkinPlayer model=podiumActor(rider,i);if(model==null)continue;
            Vec3 pos=worldPoint(arena,podiumX(i,riders.size()),-1.29,3.21);float yaw=arena.yaw+180;
            model.setPos(pos.x,pos.y,pos.z);model.setPose(Pose.STANDING);model.setYRot(yaw);model.yBodyRot=yaw;model.setYHeadRot(yaw);model.setXRot(0);
            var extracted=mc.getEntityRenderDispatcher().extractEntity(model,1f);
            if(extracted instanceof AvatarRenderState avatar){avatar.x=pos.x;avatar.y=pos.y;avatar.z=pos.z;avatar.nameTag=null;avatar.lightCoords=LIGHT;avatar.scale=1.04f;avatar.bodyRot=yaw;avatar.yRot=0;avatar.walkAnimationSpeed=0;avatar.walkAnimationPos=0;state.entityRenderStates.add(avatar);nativePodium.add(rider.key());}
        }catch(RuntimeException ignored){}
    }
    private static String nativeHost(ToyManiaRules.Scene scene){return switch(scene){case PRACTICE,CARNIVAL->"woody";case ROCKET->"buzz";default->"";};}
    private static void prepareRideActors(){
        var mc=Minecraft.getInstance();if(mc.level==null)return;
        if(rideActorLevel!=mc.level){rideActors.clear();rideActorLevel=mc.level;}
        String[] roles={"woody","jessie","buzz"};
        for(int i=0;i<roles.length;i++)try{
            String role=roles[i];if(rideActors.containsKey(role)||!hasSkin(role))continue;
            PartyNpcPet pet=new PartyNpcPet(mc.level,"wardrobe_parade_"+role,rideCharacterTexture(role));pet.setId(-398201-i);dress(pet,role);
            pet.getSkin();rideActors.put(role,pet); // Begin cached/remote skin resolution before any visible scene.
        }catch(RuntimeException ignored){}
    }
    /** Native miniatures throughout arrival and live galleries, never a temporary block mannequin. */
    public static void extract(LevelRenderState state){
        nativePodium.clear();Arena a=game!=null?arena:preview?previewArena():null;if(a==null)return;
        var mc=Minecraft.getInstance();if(mc.level==null||mc.player==null||game!=null&&mc.level!=world||distance(a,mc.player.getEyePosition(1f))>196)return;
        long t=game==null?0:elapsed();if(t<0)return;
        var cue=game==null?new ToyManiaRules.Cue(ToyManiaRules.Scene.PRACTICE,0,0,0,false,0,false):game.cue(t);
        if(cue.done()){if(resultAge(t)>=RESULT_TRAVEL_MS)extractPodium(state);return;}
        prepareRideActors();Transit motion=cue.transition()?transit(cue):null;
        if(motion!=null&&!ToyManiaRules.travel(motion.progress,motion.side).arrivalVisible())return;
        long remaining=cue.scene().transition-cue.elapsed();long time=cue.transition()?0:cue.elapsed();
        String role=nativeHost(cue.scene());
        if(!role.isBlank()&&(!cue.transition()||remaining<=(cue.scene()==ToyManiaRules.Scene.ROCKET?5500:3000)))extractRideActor(state,a,role,hostX(cue.scene(),time),2.90,time,motion);
        if(cue.scene()==ToyManiaRules.Scene.CARNIVAL&&(!cue.transition()||remaining<=5000))extractRideActor(state,a,"jessie",jessieX(time),2.90,time,motion);
    }
    private static void extractRideActor(LevelRenderState state,Arena a,String role,double x,double z,long time,Transit motion){
        try{
            PartyNpcPet pet=rideActors.get(role);if(pet==null||!pet.hasResolvedRideSkin())return;
            var mc=Minecraft.getInstance();double y=-1.38;float yaw=a.yaw+180,scale=.81f;
            if(motion!=null){
                z+=ToyManiaRules.travel(motion.progress,motion.side).arrivalZ();
            }
            Vec3 p=worldPoint(a,x,y,z);
            pet.setPos(p.x,p.y,p.z);pet.setPose(Pose.STANDING);pet.setYRot(yaw);pet.yBodyRot=yaw;pet.setYHeadRot(yaw);pet.setXRot((float)(Math.sin(time*.012)*8));
            var extracted=mc.getEntityRenderDispatcher().extractEntity(pet,1f);
            if(extracted instanceof AvatarRenderState avatar){avatar.x=p.x;avatar.y=p.y;avatar.z=p.z;avatar.nameTag=null;avatar.lightCoords=LIGHT;avatar.scale=scale;avatar.bodyRot=yaw;avatar.yRot=(float)(Math.sin(time*.007)*12);avatar.walkAnimationSpeed=0;avatar.walkAnimationPos=0;state.entityRenderStates.add(avatar);}
        }catch(RuntimeException ignored){}
    }
    private static void add(List<Box> b,double x,double y,double z,double w,double h,double d,int c){paint(b,Mat.PAINT,x,y,z,w,h,d,c);}
    private static void paint(List<Box> b,Mat m,double x,double y,double z,double w,double h,double d,int c){if(w>0&&h>0&&d>0)b.add(new Box((float)x,(float)y,(float)z,(float)w,(float)h,(float)d,c,m,null));}
    private static void material(List<Box> b,Mat m,double x,double y,double z,double w,double h,double d){paint(b,m,x,y,z,w,h,d,0xffffffff);}
    private static void solid(List<Box> b,Mat m,double x,double y,double z,double w,double h,double d){material(b,m,x-w/2,y-h/2,z-d/2,w,h,d);}
    private static void prop(List<Box> b,String item,double x,double y,double z,double size){b.add(new Box((float)x,(float)y,(float)z,(float)size,0,0,0xffffffff,Mat.PAINT,item));}
    private static void centered(List<Box> b,double x,double y,double z,double w,double h,double d,int c){add(b,x-w/2,y-h/2,z-d/2,w,h,d,c);}
    private record Style(Mat frame,Mat trim,Mat back,Mat ledge,int sign,int letters,String title,String subtitle){}
    private static Style style(ToyManiaRules.Scene scene){return switch(scene){
        case PRACTICE->new Style(Mat.RED_CLAY,Mat.GOLD,Mat.BLUE_CLAY,Mat.OAK,0xff712c33,0xffffe3a0,"MIDWAY MANIA","PRACTICE RANGE");
        case FARM->new Style(Mat.SPRUCE,Mat.YELLOW_CLAY,Mat.GREEN_CLAY,Mat.OAK,0xff6b4232,0xffffe1a1,"HAMM & EGGS","FARMYARD SPLASH");
        case VOLCANO->new Style(Mat.RED_SAND,Mat.ORANGE_CLAY,Mat.BLACKSTONE,Mat.SANDSTONE,0xff6b372f,0xffffd772,"DINO DARTS","BALLOON BLAST");
        case PLATES->new Style(Mat.GREEN_CLAY,Mat.OAK,Mat.BLUE_CLAY,Mat.SPRUCE,0xff44513c,0xfff4e6b0,"ARMY MEN","SHOOT CAMP");
        case ROCKET->new Style(Mat.OX_COPPER,Mat.IRON,Mat.DEEPSLATE,Mat.COPPER,0xff283b62,0xffcaffff,"BUZZ LIGHTYEAR","SPACE RING TOSS");
        case CARNIVAL->new Style(Mat.BROWN_CLAY,Mat.GOLD,Mat.SANDSTONE,Mat.SPRUCE,0xff6a362b,0xffffdaa0,"WOODY'S ROOTIN' TOOTIN'","SHOOTIN' GALLERY");
    };}
    private static void room(List<Box> b,ToyManiaRules.Scene scene,long time){
        // Authentic boardwalk: independent block-scale tiled planks, never moving
        // with the player's view. Only the virtual ride track moves on transitions.
        material(b,Mat.DARK_OAK,-4.72,-1.72,-4.72,9.44,.12,9.44);
        for(int i=0;i<12;i++){double x=-4.68+i*.78;material(b,i%3==0?Mat.OAK:Mat.SPRUCE,x,-1.600,-4.68,.76,.045,9.36);}
        for(double x:new double[]{-1.34,1.21})material(b,Mat.IRON,x,-1.54,-4.65,.13,.065,9.30);
        material(b,Mat.DARK_OAK,-1.56,-1.49,-.67,3.12,.16,1.68);
        for(double x:new double[]{-1.58,-.07,1.44})material(b,Mat.RED_CLAY,x,-1.33,-.69,.14,.31,1.72);
        material(b,Mat.RED_CLAY,-1.58,-1.33,-.69,3.16,.28,.14);
        // Deep wooden wainscot and framed walls; the layered set hides the plain physical room.
        for(int side:new int[]{-1,1}){double x=side<0?-4.68:4.54;material(b,Mat.DARK_OAK,x,-1.58,-4.68,.14,4.40,9.36);
            for(int n=-4;n<=4;n+=2){material(b,Mat.LOG,side<0?-4.48:4.29,-1.58,n-.10,.20,4.37,.24);material(b,Mat.BROWN_CLAY,side<0?-4.47:4.27,-1.48,n+.16,.20,.75,1.50);}
        }
        material(b,Mat.DARK_OAK,-4.68,-1.58,-4.68,9.36,4.40,.14);
        material(b,Mat.DARK_OAK,-4.68,2.82,-4.68,9.36,.13,9.36);
        for(int i=-4;i<=4;i++){solid(b,Mat.SPRUCE,i,2.65,1.72,.27,.24,.45);centered(b,i,2.49,1.72,.12,.15,.14,i%2==0?0xffffcd66:scene.accent);}
    }
    private static final Map<Character,String> FONT=Map.ofEntries(
        Map.entry('A',"0E11111F111111"),Map.entry('B',"1E11111E11111E"),Map.entry('C',"0E11101010110E"),
        Map.entry('D',"1E11111111111E"),Map.entry('E',"1F10101E10101F"),Map.entry('F',"1F10101E101010"),
        Map.entry('G',"0E11101711110F"),Map.entry('H',"1111111F111111"),Map.entry('I',"0E04040404040E"),
        Map.entry('J',"0702020212120C"),Map.entry('K',"11121418141211"),Map.entry('L',"1010101010101F"),
        Map.entry('M',"111B1515111111"),Map.entry('N',"11191915131311"),Map.entry('O',"0E11111111110E"),
        Map.entry('P',"1E11111E101010"),Map.entry('Q',"0E11111115120D"),Map.entry('R',"1E11111E141211"),
        Map.entry('S',"0F10100E01011E"),Map.entry('T',"1F040404040404"),Map.entry('U',"1111111111110E"),
        Map.entry('V',"11111111110A04"),Map.entry('W',"11111115151B11"),Map.entry('X',"11110A040A1111"),
        Map.entry('Y',"11110A04040404"),Map.entry('Z',"1F01020408101F"),Map.entry('&',"0C12140C15120D"),Map.entry('\'',"04040800000000"),Map.entry(' ',"00000000000000"),
        Map.entry('0',"0E11131519110E"),Map.entry('1',"040C040404040E"),Map.entry('2',"0E11010204081F"),Map.entry('3',"1E01010601011E"),Map.entry('4',"02060A121F0202"),
        Map.entry('5',"1F10101E01011E"),Map.entry('6',"0E10101E11110E"),Map.entry('7',"1F010204080808"),Map.entry('8',"0E11110E11110E"),Map.entry('9',"0E11110F01010E"),Map.entry('-',"0000001F000000"),Map.entry('_',"0000000000001F"));
    private static void textSign(List<Box> b,String text,double center,double y,double z,double px,int color){
        
        // Runs of adjacent lettering pixels are merged into a single stroke.
        for(int i=0;i<text.length();i++){String glyph=FONT.getOrDefault(text.charAt(i),FONT.get(' '));for(int row=0;row<7;row++){int bits=Integer.parseInt(glyph.substring(row*2,row*2+2),16);int col=0;while(col<5){if((bits&(1<<(4-col)))==0){col++;continue;}int start=col;while(col<5&&(bits&(1<<(4-col)))!=0)col++;double stroke=(col-start)*px*.97;add(b,ToyManiaRules.audienceStrokeX(center,text.length(),px,i*6+start,stroke),y+(6-row)*px,z,stroke,px*.91,.018,color);}}}
    }
    private static void column(List<Box> b,Style v,double x,double z){
        material(b,Mat.DARK_OAK,x-.36,-1.58,z-.27,.72,.23,.66);material(b,v.trim,x-.32,-1.35,z-.23,.64,.12,.58);
        material(b,v.frame,x-.23,-1.23,z-.15,.46,3.37,.47);
        material(b,Mat.LOG,x-.27,-1.18,z-.20,.09,3.24,.57);material(b,Mat.LOG,x+.18,-1.18,z-.20,.09,3.24,.57);
        for(double y:new double[]{-.77,.34,1.45}){material(b,v.trim,x-.27,y,z-.19,.54,.11,.57);paint(b,Mat.PAINT,x-.11,y+.03,z-.205,.22,.22,.035,v.letters);}
        material(b,Mat.DARK_OAK,x-.34,2.14,z-.25,.68,.20,.65);material(b,v.trim,x-.30,2.34,z-.22,.60,.14,.60);
    }
    private static List<Box> fixedRoom(ToyManiaRules.Scene scene){return ROOM_CACHE.computeIfAbsent(scene,key->{List<Box> b=new ArrayList<>();room(b,key,0);return List.copyOf(b);});}
    private static List<Box> fixedBooth(ToyManiaRules.Scene scene,boolean showScreen){
        if(!screenMode())return BOOTH_CACHE.computeIfAbsent(scene,key->{List<Box> b=new ArrayList<>();booth(b,key,0);return List.copyOf(b);});
        return showScreen?SCREEN_BOOTH_CACHE.computeIfAbsent(scene,key->{List<Box> b=new ArrayList<>();screenBooth(b,key);return List.copyOf(b);}):SCREEN_ENTRY_CACHE.computeIfAbsent(scene,key->{List<Box> b=new ArrayList<>();screenEntrance(b,key);return List.copyOf(b);});
    }
    private static void booth(List<Box> b,ToyManiaRules.Scene scene,long t){
        Style v=style(scene);
        // Three depths: stage-facing proscenium, tiered counter/targets, distant relief backdrop.
        material(b,v.back,-4.46,-1.59,4.42,8.92,4.13,.14);
        for(int bay=0;bay<4;bay++)material(b,Mat.DARK_OAK,-4.4+bay*2.2,-1.58,4.29,.12,3.74,.13);
        material(b,Mat.DARK_OAK,-4.5,-1.58,3.93,9,.19,.54);
        material(b,v.ledge,-4.49,-1.39,3.96,8.98,.12,.51);
        material(b,Mat.DARK_OAK,-4.47,-1.56,3.08,8.94,.14,1.34);
        material(b,v.ledge,-4.47,-1.44,3.10,8.94,.09,.87);
        for(int i=0;i<9;i++){double x=-4.25+i*.96;material(b,v.frame,x,-1.40,3.075,.77,.18,.17);material(b,v.trim,x+.28,-1.35,3.04,.18,.08,.05);}
        column(b,v,-4.13,3.14);column(b,v,4.13,3.14);column(b,v,-4.43,4.00);column(b,v,4.43,4.00);
        // Real textured wood/terracotta cornice, recessed coloured plaque, chunky gold outline.
        material(b,Mat.DARK_OAK,-4.45,2.60,3.08,8.90,.19,.81);
        material(b,v.trim,-4.32,2.49,3.07,8.64,.10,.67);
        material(b,v.frame,-4.22,2.04,3.12,8.44,.48,.27);
        add(b,-3.68,2.27,2.968,7.36,.35,.055,v.sign);
        double fontScale=Math.min(.047,7.0/(v.title.length()*6));
        textSign(b,v.title,0,2.297,2.940,fontScale,v.letters);
        add(b,-2.74,2.03,2.975,5.48,.25,.05,v.sign);
        textSign(b,v.subtitle,0,2.053,2.940,.0285,v.letters);
        for(int i=0;i<16;i++){double x=-4.05+i*.54;solid(b,Mat.GOLD,x,2.72,3.04,.13,.13,.12);centered(b,x,2.72,2.96,.075,.075,.05,i%2==0?0xffffdf9c:scene.accent);}
        // Native lantern and small block props are placed outside the shooting lanes.
        prop(b,"lantern",-3.86,1.81,3.05,.70);prop(b,"lantern",3.86,1.81,3.05,.70);
        switch(scene){
            case PRACTICE->{
                for(int i=0;i<8;i++){double x=-3.92+i*1.12;material(b,i%2==0?Mat.RED_CLAY:Mat.YELLOW_CLAY,x,1.40,4.06,.91,.30,.17);}
                for(int row=0;row<2;row++){double y=-.89+row*1.13;material(b,Mat.OAK,-3.92,y-.18,4.07,7.84,.12,.31);for(int i=0;i<5;i++)solid(b,Mat.RED_CLAY,-2.8+i*1.40,y+.13,4.20,.36,.36,.16);}
                prop(b,"target",-3.81,-.98,3.83,.82);prop(b,"target",3.81,-.98,3.83,.82);
            }
            case FARM->{
                // Barn, hills, fenced pond, hay and growing crops.
                material(b,Mat.GREEN_CLAY,-4.08,-1.23,4.10,8.16,.66,.24);
                for(int i=0;i<5;i++)solid(b,Mat.GREEN_CLAY,-3.36+i*1.58,-.48+.18*Math.sin(i),4.24,1.77,.93,.15);
                material(b,Mat.RED_CLAY,-1.35,-.49,4.02,2.70,1.58,.29);material(b,Mat.LOG,-1.47,-.49,3.96,.13,1.57,.17);material(b,Mat.LOG,1.34,-.49,3.96,.13,1.57,.17);
                for(int i=0;i<5;i++)solid(b,Mat.DARK_OAK,0,1.12+i*.12,4.00,2.90-i*.48,.18,.39);
                material(b,Mat.DARK_OAK,-.47,-.44,3.93,.94,1.07,.13);add(b,-.38,-.32,3.90,.76,.82,.035,0xff8b5140);
                for(int i=0;i<5;i++){double x=-3.95+i*1.65;material(b,Mat.PRISMARINE,x,-1.02,3.91,1.37,.17,.22);material(b,Mat.BLUE_CLAY,x,-.84,4.02,1.39,.12,.12);}
                for(double x:new double[]{-3.75,3.75}){material(b,Mat.OAK,x-.28,-1.38,3.53,.56,.43,.51);prop(b,"hay_block",x,-.87,3.72,.75);prop(b,"wheat",x*.95,-.32,4.05,.57);}
            }
            case VOLCANO->{
                for(int n=0;n<8;n++){double width=6.5-n*.70;solid(b,n%3==0?Mat.RED_SAND:Mat.BLACKSTONE,0,-1.05+n*.27,4.13,width,.30,.37);}
                for(int i=0;i<5;i++)solid(b,Mat.ORANGE_CLAY,-.36+i*.18,.62+i*.13,3.89,.20,.30,.10);
                solid(b,Mat.RED_CLAY,0,1.10,3.91,.55,.24,.14);centered(b,0,1.34,3.90,.43,.22,.12,0xffffbd45);
                for(int i=0;i<8;i++){double x=-3.94+i*1.08;solid(b,Mat.GREEN_CLAY,x,-1.12,3.85,.48,.50,.24);solid(b,Mat.SANDSTONE,x+.14,-.96,4.12,.42,.30,.25);}
                prop(b,"bone",-3.74,-.85,3.64,.74);prop(b,"magma_block",3.75,-.85,3.69,.76);prop(b,"fern",3.69,-.35,3.99,.60);
            }
            case PLATES->{
                for(int row=0;row<3;row++){double y=-1.18+row*.80;material(b,Mat.SPRUCE,-3.99,y,4.09,7.98,.14,.27);for(int j=0;j<7;j++){double x=-3.45+j*1.15;solid(b,Mat.WHITE_CLAY,x,y+.25,4.22,.36,.36,.13);}}
                for(double x:new double[]{-3.75,3.75}){solid(b,Mat.BARREL,x,-1.02,3.73,.56,.62,.51);prop(b,"barrel",x,-.78,3.81,.68);prop(b,"green_wool",x,-.27,4.02,.58);}
                for(int i=0;i<4;i++)solid(b,Mat.GREEN_CLAY,-3.0+i*2,1.42,4.20,1.25,.26,.14);
            }
            case ROCKET->{
                // Layered launch gantry, copper rocket, planet rings and console banks.
                for(int i=0;i<18;i++){double x=-4.05+((i*31)%80)/10d,y=-.65+((i*29)%24)/10d;centered(b,x,y,4.20,.09,.09,.09,0xffdbffff);}
                solid(b,Mat.IRON,0,.13,4.10,1.90,2.36,.27);solid(b,Mat.OX_COPPER,0,.21,3.91,1.42,1.65,.14);
                solid(b,Mat.RED_CLAY,0,1.38,4.09,1.29,.38,.33);solid(b,Mat.RED_CLAY,0,1.63,4.10,.67,.23,.30);
                for(double x:new double[]{-1.24,1.24})solid(b,Mat.COPPER,x,-.59,4.02,.53,1.13,.30);
                for(double x:new double[]{-3.63,3.63}){solid(b,Mat.OX_COPPER,x,-1.05,3.75,.65,.60,.49);prop(b,"sea_lantern",x,-.72,3.76,.68);prop(b,"end_rod",x,-.20,4.03,.70);}
                for(int k=0;k<12;k++){double angle=k*Math.PI/6;centered(b,Math.cos(angle)*3.63,.42+Math.sin(angle)*1.21,4.12,.11,.11,.09,0xff81ddff);}
            }
            case CARNIVAL->{
                // A miniature western puppet-theatre: saloon storefronts, layered
                // wood facades, awnings, barrels and desert scenery behind critters.
                for(int i=0;i<6;i++){double x=-3.86+i*1.32;material(b,Mat.DARK_OAK,x,-1.26,4.08,1.13,1.57,.19);material(b,i%2==0?Mat.OAK:Mat.SANDSTONE,x+.08,-1.11,3.99,.97,1.34,.14);}
                for(double x:new double[]{-2.68,0,2.68}){material(b,Mat.SPRUCE,x-.64,-1.38,3.95,1.28,.17,.28);material(b,Mat.SANDSTONE,x-.56,-1.09,4.00,1.12,1.60,.16);material(b,Mat.DARK_OAK,x-.33,-1.02,3.88,.66,1.10,.12);material(b,Mat.SPRUCE,x-.73,.55,3.93,1.46,.20,.37);material(b,Mat.BROWN_CLAY,x-.62,.75,4.02,1.24,.43,.20);textSign(b,x<0?"STORE":x==0?"SALOON":"LIVERY",x,.86,3.96,.028,0xffffdfaf);}
                for(int i=0;i<10;i++){double x=-3.91+i*.78;material(b,i%2==0?Mat.RED_CLAY:Mat.WHITE_CLAY,x,1.31,4.03,.75,.19,.42);}
                for(double x:new double[]{-3.78,3.78}){solid(b,Mat.BARREL,x,-1.03,3.69,.60,.61,.56);prop(b,"barrel",x,-.90,3.59,.79);prop(b,"cactus",x,-.22,4.06,.73);prop(b,"lantern",x*.95,.47,4.12,.53);}
                for(int i=0;i<4;i++){double x=-2.9+i*1.94;solid(b,Mat.OAK,x,-1.37,3.62,.52,.24,.35);}
            }
        }
    }
    /** Flat illustrated carnival-screen mode. All imagery is authored as thin
     * color strokes on a single screen; the surrounding ride room remains 3D. */
    private static void screenRect(List<Box> b,double x,double y,double w,double h,int c,int layer){
        if(w<=0||h<=0)return;double z=3.58-layer*.008;
        centered(b,x,y,z,w,h,.006,c);
    }
    private static void screenOval(List<Box> b,double x,double y,double rx,double ry,int c,int layer){
        int rows=9;for(int i=0;i<rows;i++){double f=(i+.5)/rows*2-1,ww=rx*2*Math.sqrt(Math.max(0,1-f*f));
            screenRect(b,x,y+f*ry,ww,ry*2/rows+.005,c,layer);}
    }
    /** Physical proscenium and closed curtain for the whole arrival/departure.
     * No shooting canvas or target art is submitted until the live cue starts. */
    private static void screenEntrance(List<Box> b,ToyManiaRules.Scene scene){
        Style v=style(scene);
        material(b,Mat.DARK_OAK,-4.47,-1.58,3.67,8.94,4.12,.34);
        material(b,v.frame,-4.40,-1.48,3.35,.31,3.97,.35);
        material(b,v.frame,4.09,-1.48,3.35,.31,3.97,.35);
        material(b,v.trim,-4.24,-1.52,3.32,8.48,.21,.37);
        material(b,v.trim,-4.24,2.23,3.32,8.48,.25,.38);
        // Deep curtain pleats read as a real covered shooting stage, not a
        // floating UI frame or a miniature of the next screen.
        for(int i=0;i<32;i++){
            double x=-4.08+i*.255,z=3.53+(i%3)*.035;
            int shade=i%3==0?0xff602d3b:i%3==1?0xff793748:0xff914455;
            paint(b,Mat.RED_WOOL,x,-1.30,z,.262,3.54,.12,shade);
            paint(b,Mat.RED_WOOL,x+.04,2.02,z-.08,.18,.22,.16,0xffac5661);
        }
        material(b,Mat.DARK_OAK,-.045,-1.30,3.42,.09,3.54,.14);
        for(int side:new int[]{-1,1}){solid(b,Mat.GOLD,side*3.92,1.96,3.39,.12,.16,.16);prop(b,"lantern",side*3.93,1.74,3.20,.55);}
        add(b,-3.90,2.47,3.30,7.80,.29,.12,v.sign);
        textSign(b,v.title,0,2.49,3.28,Math.min(.032,7.5/(v.title.length()*6)),v.letters);
    }
    private static void screenBooth(List<Box> b,ToyManiaRules.Scene scene){
        Style v=style(scene);
        // Physical wood frame, shallow flush canvas, illustrated backgrounds.
        material(b,Mat.DARK_OAK,-4.47,-1.58,3.62,8.94,4.08,.27);
        material(b,v.frame,-4.32,-1.45,3.45,.20,3.93,.15);
        material(b,v.frame,4.12,-1.45,3.45,.20,3.93,.15);
        material(b,v.trim,-4.24,-1.48,3.42,8.48,.17,.18);
        material(b,v.frame,-4.24,2.22,3.42,8.48,.27,.18);
        screenRect(b,0,.39,8.24,3.65,scene.back,0);
        screenRect(b,0,-1.14,8.23,.57,0xff6a8b57,1);
        switch(scene){
            case PRACTICE->{
                for(int j=0;j<12;j++)screenRect(b,-3.82+j*.69,1.8,.68,.79,j%2==0?0xffd65659:0xfff6d68a,2);
                for(int j=0;j<5;j++)screenRect(b,-3.15+j*1.55,-.91,1.35,.13,0xffd7a567,2);
                screenRect(b,0,-.19,7.9,.12,0xffb37a4c,2);
            }
            case FARM->{
                for(int j=0;j<5;j++){double x=-3.4+j*1.7;screenOval(b,x,-.13,1.28,.86,j%2==0?0xff7bb66e:0xff99c678,1);}
                screenRect(b,-.1,.18,2.72,1.45,0xffba4545,2);
                for(int j=0;j<6;j++)screenRect(b,-.1,.96+j*.13,2.95-j*.43,.15,0xff6f4b3c,3);
                screenRect(b,-.1,-.27,.85,.94,0xff784741,3);
                screenRect(b,.88,.36,.39,.49,0xfff2e2ae,3);screenRect(b,-1.08,.36,.39,.49,0xfff2e2ae,3);
                screenRect(b,0,-.91,7.85,.53,0xff6bc4d6,3);
                for(int j=0;j<7;j++)screenRect(b,-3.57+j*1.16,-.97+(j%2)*.17,.67,.045,0xffb7ebdd,4);
                for(int side:new int[]{-1,1}){screenOval(b,side*3.45,-.53,.42,.30,0xffdfad56,4);screenRect(b,side*3.45,-.65,.71,.05,0xffab7740,5);}
            }
            case VOLCANO->{
                for(int j=0;j<7;j++)screenRect(b,0,-.95+j*.38,6.5-j*.75,.39,j%2==0?0xff84534d:0xff9b6d58,2);
                screenRect(b,0,1.28,.82,.43,0xffff9652,3);screenOval(b,0,1.71,1.10,.25,0xffe8b38c,3);
                for(int j=0;j<7;j++)screenOval(b,-3.5+j*1.17,-1.1,.43,.31,0xff71984f,3);
            }
            case PLATES->{
                screenRect(b,0,.73,7.85,.14,0xff927b54,2);screenRect(b,0,-.16,7.85,.14,0xff927b54,2);screenRect(b,0,-1.02,7.85,.14,0xff927b54,2);
                for(int side:new int[]{-1,1}){screenRect(b,side*3.68,.60,.53,2.31,0xff506b47,3);for(int j=0;j<3;j++)screenRect(b,side*3.68,-.22+j*.81,.44,.08,0xffc3b67b,4);}
                for(int j=0;j<7;j++)screenRect(b,-3.3+j*1.1,1.69,.59,.37,j%2==0?0xff7c965d:0xffb0b78a,3);
            }
            case ROCKET->{
                screenRect(b,0,.39,8.21,3.62,0xff262d60,1);
                for(int j=0;j<24;j++)screenRect(b,-3.9+(j*37%79)*.1,-.85+(j*19%29)*.1,.07,.07,0xffdadff9,2);
                screenOval(b,-2.9,.97,.80,.66,0xff8db9de,2);screenRect(b,-2.9,.94,2.12,.10,0xffd4bf92,3);
                screenRect(b,.15,.25,.86,1.89,0xffe7e9e3,2);for(int j=0;j<4;j++)screenRect(b,.15,1.21+j*.10,.85-j*.18,.12,0xffde5961,3);
                screenOval(b,.15,.67,.26,.26,0xff74bfd7,3);
                for(int side:new int[]{-1,1})screenRect(b,side*.67,-.36,.36,.61,0xffda5961,3);
            }
            case CARNIVAL->{
                for(int j=0;j<5;j++){double x=-3.08+j*1.54;screenRect(b,x,-.07,1.42,2.18,j%2==0?0xffca955d:0xffdcba82,2);screenRect(b,x,-.43,.45,.93,0xff85573d,3);screenRect(b,x,.79,1.48,.29,0xff926043,3);}
                for(int j=0;j<12;j++)screenRect(b,-3.86+j*.70,1.82,.69,.41,j%2==0?0xffd75959:0xffefe2c5,4);
                for(int j=0;j<5;j++)screenRect(b,-3.1+j*1.55,-.97,1.38,.18,0xffbd915f,4);
            }
        }
        // Different painted scenery stays entirely in canvas, targets sit on
        // one common face in front. The plaque is physically attached on top.
        add(b,-3.90,2.47,3.40,7.80,.29,.12,v.sign);
        textSign(b,v.title,0,2.49,3.38,Math.min(.032,7.5/(v.title.length()*6)),v.letters);
    }
    private static void screenTarget(List<Box> b,ToyManiaRules.Scene scene,ToyManiaRules.Target t,boolean aimed){
        double x=t.x(),y=t.y(),s=t.size();int c=t.color(),white=0xfffff2dd;
        // Layers 13-17 are all thinner than one game pixel and remain at the
        // screen plane (3.48), where the existing ray-distance test hits.
        switch(scene){
            case PRACTICE,CARNIVAL->{
                screenOval(b,x,y,s*.53,s*.53,scene==ToyManiaRules.Scene.CARNIVAL?0xffc49350:white,13);
                screenOval(b,x,y,s*.42,s*.42,c,14);screenOval(b,x,y,s*.24,s*.24,white,15);screenOval(b,x,y,s*.12,s*.12,c,16);
            }
            case FARM->{
                screenOval(b,x-s*.04,y-s*.08,s*.47,s*.31,c,13);screenOval(b,x+s*.20,y+s*.20,s*.25,s*.24,c,14);
                screenRect(b,x+s*.46,y+s*.17,s*.26,s*.13,0xffffaa38,15);
                screenRect(b,x+s*.25,y+s*.26,s*.08,s*.08,0xff453845,16);
                screenOval(b,x-s*.12,y-s*.04,s*.22,s*.12,white,15);
            }
            case VOLCANO->{
                screenOval(b,x,y,s*.48,s*.53,c,13);screenOval(b,x-s*.16,y+s*.20,s*.10,s*.16,white,14);
                screenRect(b,x,y-s*.57,s*.11,s*.13,c,14);screenRect(b,x,y-s*.75,.018,s*.30,white,13);
            }
            case PLATES->{
                screenOval(b,x,y,s*.53,s*.53,t.points()>=500?0xffffd455:white,13);
                screenOval(b,x,y,s*.37,s*.37,c,14);screenOval(b,x,y,s*.16,s*.16,white,15);
            }
            case ROCKET->{
                int skin=t.points()>=500?0xffffd455:0xff86ce63;
                screenOval(b,x,y,s*.48,s*.37,skin,13);
                for(int side:new int[]{-1,1})screenRect(b,x+side*s*.47,y+s*.12,s*.17,s*.20,skin,14);
                for(int i=-1;i<=1;i++){screenOval(b,x+i*s*.24,y+s*.11,s*.09,s*.11,white,15);screenOval(b,x+i*s*.24,y+s*.11,s*.038,s*.05,0xff333b37,16);}
                screenRect(b,x,y-s*.19,s*.36,s*.10,c,15);
            }
        }
        if(aimed){for(int side:new int[]{-1,1}){
            screenRect(b,x+side*s*.60,y,.04,s*.39,white,17);screenRect(b,x,y+side*s*.60,s*.39,.04,white,17);
        }}
    }
    private static void target(List<Box> b,ToyManiaRules.Scene scene,ToyManiaRules.Target t,boolean aimed){
        if(screenMode()){screenTarget(b,scene,t,aimed);return;}
        double x=t.x(),y=t.y(),z=t.z(),s=t.size();int c=t.color(),bright=aimed?0xffffffc2:0xfffff8df;
        // The patterned face remains aligned with the existing ray-plane/hit bounds.
        switch(scene){
            case PRACTICE->{centered(b,x,y,z,s*.70,s,.21,c);centered(b,x,y,z,s,s*.70,.21,c);centered(b,x,y,z-.13,s*.47,s*.47,.07,bright);}
            case FARM->{
                centered(b,x,y-.08*s,z,s*.94,s*.61,.23,c);centered(b,x+s*.22,y+s*.21,z-.025,s*.44,s*.47,.23,c);
                centered(b,x+s*.46,y+s*.20,z-.10,s*.25,s*.14,.16,0xffffaa38);
                centered(b,x+s*.25,y+s*.29,z-.155,s*.09,s*.09,.026,0xff3d3040);
                centered(b,x-s*.15,y-s*.04,z-.135,s*.44,s*.23,.05,bright);
            }
            case VOLCANO->{
                centered(b,x,y,z,s*.70,s,.21,c);centered(b,x,y,z,s*.90,s*.76,.21,c);
                centered(b,x-s*.19,y+s*.22,z-.13,s*.19,s*.27,.035,bright);
                centered(b,x,y-s*.55,z,.09,.12,.15,c);centered(b,x,y-s*.81,z,.027,.38,.026,0xfff8e2ce);
            }
            case PLATES->{
                int rim=t.points()>=500?0xffffcf43:0xfff1ead9;
                centered(b,x,y,z,s*.73,s,.16,rim);centered(b,x,y,z,s,s*.73,.16,rim);
                centered(b,x,y,z-.10,s*.67,s*.49,.05,c);centered(b,x,y,z-.11,s*.49,s*.67,.04,c);
                centered(b,x,y,z-.14,s*.34,s*.34,.03,bright);
            }
            case ROCKET->{
                // Match the popular flat alien artwork with truly volumetric,
                // rounded voxel slices, tapered ears, three round white eyes
                // and a small mouth. Target id, center and hit extent stay exact.
                int alien=t.points()>=500?0xffffd455:0xff86ce63;
                for(int j=-3;j<=3;j++){
                    double f=j/3.7,k=Math.sqrt(1-f*f);
                    centered(b,x,y+j*s*.105,z,s*.94*k,s*.113,.23*k,alien);
                }
                for(int side:new int[]{-1,1})for(int j=0;j<3;j++)
                    centered(b,x+side*s*(.44+j*.045),y+s*(.035+j*.065),z,s*(.19-j*.045),s*.080,.18-j*.025,alien);
                for(int i=-1;i<=1;i++){
                    double ex=x+i*s*.24;
                    centered(b,ex,y+s*.11,z-.127,s*.18,s*.14,.041,0xfffff2dd);
                    centered(b,ex,y+s*.11,z-.13,s*.13,s*.22,.039,0xfffff2dd);
                    centered(b,ex,y+s*.11,z-.153,s*.077,s*.075,.025,0xff333b37);
                    centered(b,ex,y+s*.11,z-.156,s*.051,s*.101,.021,0xff333b37);
                }
                centered(b,x,y-s*.19,z-.132,s*.36,s*.10,.031,c);
                centered(b,x,y-s*.19,z-.148,s*.28,s*.045,.016,0xff4d6f43);
            }
            case CARNIVAL->{
                // Western wood / brass bullseyes and bonus sheriff-star marks.
                centered(b,x,y,z,s*.74,s,.21,0xffb5763d);centered(b,x,y,z,s,s*.74,.21,0xffb5763d);
                centered(b,x,y,z-.125,s*.70,s*.70,.06,c);centered(b,x,y,z-.17,s*.43,s*.43,.04,bright);
            }
        }
        if(scene==ToyManiaRules.Scene.PRACTICE||scene==ToyManiaRules.Scene.CARNIVAL)centered(b,x,y,z-.215,s*.23,s*.23,.035,t.points()>=500?0xffe66a35:0xff544063);
        if(aimed){for(int i:new int[]{-1,1}){centered(b,x+i*s*.6,y,z-.23,.055,s*.40,.035,bright);centered(b,x,y+i*s*.6,z-.23,s*.40,.055,.035,bright);}}
    }
    private static void host(List<Box> b,ToyManiaRules.Scene scene,long t){
        double x=hostX(scene,t),y=-1.35,z=2.90,bob=Math.sin(t*.014)*.035;
        solid(b,Mat.OAK,x,y-.035,z,.75,.10,.68);
        if(scene==ToyManiaRules.Scene.FARM){
            // Hamm: unmistakable pink pig body, four legs, snout, ears and coin slot.
            centered(b,x,y+.40,z,.87,.49,.56,0xffee9eb9);
            for(double dx:new double[]{-.26,.26})for(double dz:new double[]{-.17,.17})centered(b,x+dx,y+.13,z+dz,.16,.25,.19,0xffcf83a2);
            centered(b,x,y+.49+bob,z-.31,.55,.42,.39,0xfff7b6ca);
            for(double dx:new double[]{-.18,.18}){centered(b,x+dx,y+.73+bob,z-.29,.18,.19,.14,0xffec87ad);centered(b,x+dx,y+.55+bob,z-.516,.07,.07,.026,0xff503745);}
            centered(b,x,y+.41+bob,z-.53,.28,.16,.14,0xffef83a4);for(double dx:new double[]{-.07,.07})centered(b,x+dx,y+.43+bob,z-.61,.045,.045,.022,0xffb96085);
            centered(b,x,y+.655,z+.03,.22,.03,.08,0xff9a6385);centered(b,x+.38,y+.49,z+.37,.13,.10,.17,0xffd47e9e);return;
        }
        if(scene==ToyManiaRules.Scene.VOLCANO){
            // Rex: broad dinosaur hips, short forearms, long stepped tail and moving jaw.
            centered(b,x,y+.60,z,.73,.69,.53,0xff699b43);centered(b,x,y+.35,z-.11,.54,.50,.52,0xffa6bb66);
            for(double dx:new double[]{-.26,.26}){centered(b,x+dx,y+.20,z,.29,.39,.36,0xff638e41);centered(b,x+dx,y+.08,z-.16,.33,.13,.32,0xff9baa5a);centered(b,x+dx,y+.74,z-.20,.14,.27,.18,0xff6eac48);}
            for(int k=0;k<4;k++)centered(b,x,y+.55-k*.08,z+.30+k*.16,.38-k*.073,.30-k*.055,.19,0xff5c9340);
            centered(b,x,y+1.14+bob,z-.08,.53,.56,.44,0xff80b752);centered(b,x,y+1.03+bob,z-.36,.50,.25,.26,0xff9dc65e);
            for(double dx:new double[]{-.13,.13})centered(b,x+dx,y+1.23+bob,z-.31,.105,.10,.035,0xfff4efce);
            for(double dx:new double[]{-.13,.13})centered(b,x+dx,y+1.23+bob,z-.34,.052,.062,.022,0xff373a2e);
            centered(b,x,y+.92+bob,z-.38,.35,.09,.18,0xff5b7839);return;
        }
        boolean army=scene==ToyManiaRules.Scene.PLATES,buzz=scene==ToyManiaRules.Scene.ROCKET;
        int jacket=army?0xff679653:buzz?0xffe9eae1:0xffe9bb45,legs=army?0xff4d7743:buzz?0xff764ea8:0xff345e9b,cap=army?0xff477743:buzz?0xff76bd59:0xff955330;
        for(double leg:new double[]{-.15,.15}){centered(b,x+leg,y+.23,z,.23,.42,.25,legs);centered(b,x+leg,y+.07,z-.04,.28,.13,.34,army?0xff375735:buzz?0xff84ce65:0xff8b442e);}
        centered(b,x,y+.69,z,.53,.54,.34,jacket);
        if(!army&&!buzz){for(int i:new int[]{-1,1})centered(b,x+i*.16,y+.72,z-.18,.14,.46,.04,0xfff4ede4);centered(b,x,y+.48,z-.186,.51,.09,.05,0xff703c2d);centered(b,x,y+.53,z-.21,.14,.12,.035,0xffeeca69);centered(b,x,y+.92,z-.195,.37,.10,.04,0xffc94045);}
        if(buzz){centered(b,x,y+.79,z-.183,.48,.23,.06,0xff8ecb67);centered(b,x+.13,y+.78,z-.222,.10,.10,.03,0xffea5e58);centered(b,x,y+.49,z-.182,.53,.11,.04,0xff8752b2);}
        for(int side:new int[]{-1,1})centered(b,x+side*.38,y+.70+side*bob,z,.19,.44,.25,jacket);
        centered(b,x,y+1.18+bob,z,.54,.52,.46,army?0xff7daa60:0xfff2c5a2);
        String role=buzz?"buzz":army?"":"woody";
        if(!role.isEmpty()&&rideHats.containsKey(role))prop(b,"hat:"+role,x,y+1.44+bob,z,.79);
        else{centered(b,x,y+1.46+bob,z,.72,.12,.59,cap);centered(b,x,y+1.56+bob,z,.49,.14,.48,cap);}
        for(double side:new double[]{-.13,.13})centered(b,x+side,y+1.22+bob,z-.24,.065,.07,.022,0xff36383b);
        centered(b,x,y+1.08+bob,z-.25,.18,.035+.023*Math.abs(Math.sin(t*.02)),.026,0xff88534a);
    }
    private static void alienGuide(List<Box> b,long t){
        // Arrival mascot: reference shows the three-eyed Little Green Man sign
        // before Buzz appears. A recognizable mini figure takes that cue, not a
        // randomly assigned player skin.
        double x=ToyManiaRules.SPACE_ALIEN_X,y=-1.35,z=2.91,bob=Math.sin(t*.012)*.045;
        solid(b,Mat.OX_COPPER,x,y-.035,z,.75,.10,.68);
        for(double leg:new double[]{-.14,.14})centered(b,x+leg,y+.14,z,.22,.29,.25,0xff4869bd);
        centered(b,x,y+.54,z,.54,.52,.35,0xff5b82cf);
        centered(b,x,y+.74,z-.183,.54,.13,.045,0xff7655b2);
        for(int side:new int[]{-1,1}){centered(b,x+side*.35,y+.53+side*bob,z,.17,.33,.22,0xff8ad452);}
        for(int j=-3;j<=3;j++){double f=j/3.7,k=Math.sqrt(1-f*f);centered(b,x,y+1.02+bob+j*.071,z,.76*k,.079,.52*k,0xff86ce63);}
        for(int side:new int[]{-1,1})for(int j=0;j<3;j++)centered(b,x+side*(.34+j*.045),y+1.07+bob+j*.065,z,.21-j*.05,.08,.22-j*.04,0xff86ce63);
        centered(b,x,y+1.36+bob,z,.09,.24,.09,0xff79be46);centered(b,x,y+1.49+bob,z,.16,.15,.15,0xffb6ed75);
        for(int i=-1;i<=1;i++){centered(b,x+i*.19,y+1.10+bob,z-.252,.17,.12,.035,0xfffff2dd);centered(b,x+i*.19,y+1.10+bob,z-.254,.12,.19,.035,0xfffff2dd);centered(b,x+i*.19,y+1.09+bob,z-.275,.064,.078,.022,0xff333b37);}
        centered(b,x,y+.89+bob,z-.26,.27,.05,.028,0xff437b38);
    }
    private static void jessie(List<Box> b,long t){
        // Cowgirl's red hat, braid, white/yellow shirt and blue jeans distinguish her even offline.
        double x=jessieX(t),y=-1.35,z=2.90,bob=Math.sin(t*.013)*.045;solid(b,Mat.OAK,x,y-.035,z,.75,.10,.68);
        for(double leg:new double[]{-.16,.16}){centered(b,x+leg,y+.23,z,.24,.44,.26,0xff3566a8);centered(b,x+leg,y+.045,z-.04,.28,.14,.34,0xff98512d);}
        centered(b,x,y+.70,z,.54,.57,.34,0xfff8f5df);centered(b,x,y+.88,z-.181,.53,.18,.045,0xffffd34f);centered(b,x,y+.49,z-.181,.51,.10,.04,0xff8b4728);
        for(int i:new int[]{-1,1}){centered(b,x+i*.39,y+.72+i*bob,z,.20,.43,.27,0xfff3d093);centered(b,x+i*.39,y+.90+i*bob,z,.20,.17,.28,0xffffd34f);}
        centered(b,x,y+1.22+bob,z,.55,.54,.48,0xffffccaa);centered(b,x+.24,y+1.15+bob,z+.20,.20,.68,.21,0xffaa492f);
        if(rideHats.containsKey("jessie"))prop(b,"hat:jessie",x,y+1.49+bob,z,.79);
        else{centered(b,x,y+1.49+bob,z,.79,.13,.68,0xffd72a32);centered(b,x,y+1.60+bob,z,.55,.18,.46,0xffdf393d);}
        for(double side:new double[]{-.13,.13})centered(b,x+side,y+1.27+bob,z-.253,.07,.079,.026,0xff48432e);
        centered(b,x,y+1.12+bob,z-.26,.20,.035+.025*Math.abs(Math.sin(t*.02)),.03,0xff9a4a47);
    }
    private static void shotVisual(List<Box> b,Shot shot,double x,double y,double z){
        switch(shot.scene){
            case PRACTICE->centered(b,x,y,z,.18,.18,.24,0xffffd83e);
            case FARM->{centered(b,x,y,z,.13,.20,.19,0xfffff2d7);centered(b,x,y,z,.21,.13,.17,0xfffff9e8);}
            case VOLCANO->{centered(b,x,y,z,.09,.09,.38,0xffef4a4a);centered(b,x,y,z-.12,.20,.20,.10,0xffffb940);}
            case PLATES->{centered(b,x,y,z,.18,.18,.18,0xfffbf8e7);centered(b,x,y,z-.093,.03,.16,.02,0xffb64843);}
            case ROCKET->{for(int k=0;k<8;k++){double a=k*Math.PI/4;centered(b,x+Math.cos(a)*.15,y+Math.sin(a)*.15,z,.075,.075,.09,0xff8dff64);}}
            case CARNIVAL->{centered(b,x,y,z,.08,.08,.32,0xffe1a04d);centered(b,x,y,z+.12,.20,.20,.07,0xfff44850);}
        }
    }
    private static void particles(List<Box> b,long t){
        for(Spark s:SPARKS){long age=t-s.at;if(age<0||age>600)continue;double p=age/600d;
            for(int i=0;i<10;i++){double a=i*Math.PI*2/10;double rad=s.target.size()*(.45+1.22*p),y=s.target.y()+Math.sin(a)*rad-p*p*.55;
                int tint=switch(s.scene){case FARM->i%2==0?0xfffff8db:0xffffbd52;case VOLCANO->i%2==0?s.target.color():0xffff8c55;case PLATES->0xfff1ead8;case ROCKET->i%2==0?0xff9eff8a:0xff72dcff;case CARNIVAL->i%2==0?0xffffce4d:0xfff98351;default->i%2==0?s.target.color():0xffffed9a;};
                centered(b,s.target.x()+Math.cos(a)*rad,y,screenMode()?ToyManiaRules.SCREEN_FACE_Z-.035:s.target.z()-.16-p*.48,.08*(1-p)+.025,.08*(1-p)+.025,screenMode()?.012:s.scene==ToyManiaRules.Scene.PLATES?.035:.07,tint);
            }
        }
        if(lastShot!=null&&t-lastShot.at<190){double p=Math.max(0,(t-lastShot.at)/190d);
            for(int i=2;i>=0;i--){double q=Math.max(0,p-i*.11);double x=lastShot.ox+(lastShot.x-lastShot.ox)*q,y=lastShot.oy+(lastShot.y-lastShot.oy)*q,z=lastShot.oz+(lastShot.z-lastShot.oz)*q;shotVisual(b,lastShot,x,y,z);}
        }
    }
    public static void render(LevelRenderContext ctx,PoseStack stack){
        Arena a=game!=null?arena:preview?previewArena():null;if(a==null)return;var mc=Minecraft.getInstance();if(mc.player==null||distance(a,mc.player.getEyePosition(1f))>196)return;
        long time=game==null?0:elapsed();var cue=game==null?new ToyManiaRules.Cue(ToyManiaRules.Scene.PRACTICE,0,0,0,false,0,false):game.cue(time);
        if(game!=null&&cue.done()){renderResults(ctx,stack,a,time,cue);return;}
        boolean screenLive=ToyManiaRules.screenVisible(view(),cue,game!=null&&time>=0);
        List<Box> common=fixedRoom(cue.scene()),gallery=new ArrayList<>(fixedBooth(cue.scene(),screenLive));
        if(game==null){if(!screenMode())for(var t:new ToyManiaRules(view()).targets(ToyManiaRules.Scene.PRACTICE.transition+1000))target(gallery,cue.scene(),t,false);}
        else if(!cue.transition()&&!cue.done()&&time>=0){
            Vec3 p=local(mc.player.getEyePosition(1f),a,true),d=local(mc.player.getViewVector(1f),a,false);var aim=game.aim(time,p.x,p.y,p.z,d.x,d.y,d.z);
            for(var t:game.targets(time))target(gallery,cue.scene(),t,aim!=null&&aim.id()==t.id());
            if(nativeHost(cue.scene()).isBlank())host(gallery,cue.scene(),cue.elapsed());
            if(cue.scene()==ToyManiaRules.Scene.ROCKET)alienGuide(gallery,cue.elapsed());
            particles(gallery,time);
        }
        stack.pushPose();stack.translate(a.x,a.y,a.z);stack.mulPose(Axis.YP.rotationDegrees(-a.yaw));
        submit(ctx,stack,common);
        // Virtual vehicle path: scenery moves through the fixed room coordinate frame.
        // The actual player, real floor, saved arena and firing rays remain untouched.
        Transit motion=transit(cue);
        passage(ctx,stack,cue,motion);
        if(rearScene!=null&&rearScene!=cue.scene()){
            List<Box> previous=new ArrayList<>(fixedBooth(rearScene,false));
            if(!screenMode())for(var t:rearTargets)target(previous,rearScene,t,false);
            if(cue.transition())departGallery(ctx,stack,previous,motion);
        }
        if(cue.transition()){
            long remaining=cue.scene().transition-cue.elapsed();
            if(cue.scene()==ToyManiaRules.Scene.ROCKET){
                if(remaining<=5500)alienGuide(gallery,5500-remaining);
            }else if(nativeHost(cue.scene()).isBlank()&&remaining<=3000)host(gallery,cue.scene(),3000-remaining);
            if(ToyManiaRules.travel(motion.progress,motion.side).arrivalVisible()){
                // 3D keeps its physical set dressing on approach. Screen mode
                // keeps the curtain closed, including its targets, until docking.
                if(!screenMode()){
                    long liveAt=cue.scene().transition;for(int i=0;i<cue.index();i++)liveAt+=ToyManiaRules.SCENES.get(i).transition+ToyManiaRules.SCENES.get(i).duration;
                    for(var target:new ToyManiaRules().targets(liveAt))target(gallery,cue.scene(),target,false);
                }
                arriveGallery(ctx,stack,gallery,motion);
            }
            travelDoor(ctx,stack,cue.scene().title,motion);
        }else submit(ctx,stack,gallery);
        stack.popPose();
    }
    private static String podiumLabel(String name){
        String label=name.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9 _-]"," ").trim();
        if(label.isEmpty())return "RIDER";return label.substring(0,Math.min(16,label.length()));
    }
    private static void fallbackPodium(List<Box> b,double x,int slot){
        // A deliberate neutral display mannequin if the real player's texture is
        // not currently known. It is never substituted with someone else's skin.
        double y=-1.29,z=3.21;int body=slot==0?0xff9377c3:0xff588bd1,head=0xffdabde4;
        for(int side:new int[]{-1,1}){centered(b,x+side*.15,y+.34,z,.29,.59,.29,0xff4a386c);centered(b,x+side*.37,y+.88,z,.21,.57,.28,body);}
        centered(b,x,y+.84,z,.61,.64,.38,body);centered(b,x,y+1.41,z,.56,.56,.56,head);
        centered(b,x,y+1.04,z-.2,.32,.09,.035,0xffd5b2ec);
    }
    private static List<Box> resultsSet(List<PodiumRider> riders,boolean settled){
        List<Box> b=new ArrayList<>();
        if(settled){
            material(b,Mat.RED_WOOL,-4.69,-1.69,-4.69,9.38,.16,9.38);
            for(int side:new int[]{-1,1}){double x=side<0?-4.67:4.44;material(b,Mat.PURPLE,x,-1.53,-4.67,.23,4.40,9.34);material(b,Mat.MAGENTA,x+(side<0?.14:-.08),-1.49,-4.55,.12,.42,9.10);}
            material(b,Mat.PURPLE,-4.67,-1.53,-4.67,9.34,4.4,.20);
            material(b,Mat.DARK_OAK,-4.68,2.76,-4.68,9.36,.15,9.36);
        }
        // Purple prize theatre and red carpet, with a layered gold presentation arch.
        material(b,Mat.PURPLE,-4.47,-1.49,4.43,8.94,4.20,.15);
        material(b,Mat.RED_WOOL,-4.48,-1.52,2.87,8.96,.17,1.57);
        material(b,Mat.MAGENTA,-4.40,-1.34,4.12,.35,3.98,.30);material(b,Mat.MAGENTA,4.05,-1.34,4.12,.35,3.98,.30);
        for(double side:new double[]{-1,1}){
            solid(b,Mat.RED_CLAY,side*4.02,.59,3.86,.52,3.85,.52);
            for(double y:new double[]{-1.2,-.14,1.0,2.2})solid(b,Mat.GOLD,side*4.02,y,3.80,.62,.13,.58);
            prop(b,"lantern",side*3.77,2.12,3.62,.66);
        }
        material(b,Mat.DARK_OAK,-4.23,2.51,3.80,8.46,.23,.53);material(b,Mat.GOLD,-4.13,2.42,3.74,8.26,.10,.57);
        add(b,-3.08,2.11,3.70,6.16,.48,.07,0xffb64051);textSign(b,buzzRoute!=null?"MANIA 2 RESULTS":"MIDWAY RESULTS",0,2.18,3.67,.052,0xffffdc82);
        for(int i=0;i<riders.size();i++){
            var r=riders.get(i);double x=podiumX(i,riders.size());int c=i==0?0xffd7adff:0xffa3dcff;
            solid(b,Mat.RED_CLAY,x,-1.40,3.21,1.62,.23,.99);
            solid(b,Mat.GOLD,x,-1.31,3.21,1.47,.09,.83);
            // Each rider's physical score plaque remains legible above their own mannequin.
            material(b,Mat.GOLD,x-1.65,.83,3.93,3.30,1.28,.13);
            add(b,x-1.55,.93,3.89,3.10,1.08,.06,0xff382052);
            String label=podiumLabel(r.name()),score=Integer.toString(r.score());
            textSign(b,label,x,1.72,3.86,Math.min(.045,2.90/(label.length()*6)),c);
            textSign(b,score,x,1.09,3.855,Math.min(.100,2.86/(score.length()*6)),0xffffe471);
            if(settled&&!nativePodium.contains(r.key()))fallbackPodium(b,x,i);
        }
        return b;
    }
    private static void renderResults(LevelRenderContext ctx,PoseStack stack,Arena a,long time,ToyManiaRules.Cue cue){
        long age=resultAge(time);List<PodiumRider> riders=podiumRiders();
        stack.pushPose();stack.translate(a.x,a.y,a.z);stack.mulPose(Axis.YP.rotationDegrees(-a.yaw));
        if(age<RESULT_TRAVEL_MS){
            // Actual source leaves the last game at ~472s, travels past the old
            // western gallery, and reaches the prize stage ~478s.
            submit(ctx,stack,fixedRoom(ToyManiaRules.Scene.CARNIVAL));
            double base=0;for(var scene:ToyManiaRules.SCENES)base+=scene.transition*.0024;
            double travelled=RESULT_TRAVEL_MS*.0024*smooth(age/(double)RESULT_TRAVEL_MS),remaining=RESULT_TRAVEL_MS*.0024-travelled;
            Transit motion=new Transit(base+travelled,remaining,1,Math.max(0,Math.min(1,age/(double)RESULT_TRAVEL_MS)));
            passage(ctx,stack,cue,motion);
            List<Box> former=new ArrayList<>(fixedBooth(ToyManiaRules.Scene.CARNIVAL,false));if(!screenMode())for(var target:latestTargets)target(former,ToyManiaRules.Scene.CARNIVAL,target,false);
            departGallery(ctx,stack,former,motion);
            if(ToyManiaRules.travel(motion.progress,motion.side).arrivalVisible())arriveGallery(ctx,stack,resultsSet(riders,false),motion);
            travelDoor(ctx,stack,"MIDWAY RESULTS",motion);
        }else submit(ctx,stack,resultsSet(riders,true));
        stack.popPose();
    }
    /** Deterministic inverse camera path, synchronized to the same elapsed cue on every client. */
    private record Transit(double distance,double remaining,int side,double progress){}
    private static double smooth(double p){p=Math.max(0,Math.min(1,p));return p*p*(3-2*p);}
    private static Transit transit(ToyManiaRules.Cue cue){
        long span=Math.max(1,cue.scene().transition);
        double done=cue.transition()?Math.max(0,Math.min(span,cue.elapsed())):span;
        // Move at human-scale track speed, easing acceleration and braking.
        // Sum prior route segments, so the passing screen banks never reset at a cut.
        double base=0;for(int i=0;i<cue.index();i++)base+=ToyManiaRules.SCENES.get(i).transition*.0024;
        double travelled=span*.0024*smooth(done/span),remaining=span*.0024-travelled,distance=base+travelled;
        return new Transit(distance,remaining,cue.index()%2==0?1:-1,done/span);
    }
    private static void departGallery(LevelRenderContext ctx,PoseStack stack,List<Box> boxes,Transit motion){
        // Previous gallery moves sideways behind the wood wall. It never rotates
        // across the route, changes size or crosses the rider's actual seat.
        double dx=ToyManiaRules.travel(motion.progress,motion.side).departX();
        if(Math.abs(dx)>=9.45)return;
        List<Box> visible=new ArrayList<>();
        for(Box b:boxes){
            if(b.model!=null){if(b.x+dx>-4.49&&b.x+dx<4.49)visible.add(new Box((float)(b.x+dx),b.y,b.z,b.w,b.h,b.d,b.color,b.material,b.model));continue;}
            float lo=(float)Math.max(-4.49,b.x+dx),hi=(float)Math.min(4.49,b.x+dx+b.w);
            if(hi>lo)visible.add(new Box(lo,b.y,b.z,hi-lo,b.h,b.d,b.color,b.material,null));
        }
        submit(ctx,stack,visible);
    }
    private static void arriveGallery(LevelRenderContext ctx,PoseStack stack,List<Box> boxes,Transit motion){
        // Fixed upright destination. Full width, height, orientation and targets
        // exactly match the live gallery; only a short axial translation docks it.
        double dz=ToyManiaRules.travel(motion.progress,motion.side).arrivalZ();
        stack.pushPose();stack.translate(0,0,dz);submit(ctx,stack,boxes);stack.popPose();
    }
    private static final int[] PASS_COLORS={0xff355d83,0xff3d816e,0xff795369,0xff985551,0xff4064a5,0xffad8448};
    private static final int[] PASS_BULBS={0xffffca57,0xffe86550,0xff6bcfff,0xff76e481};
    private static void clippedSide(List<Box> b,double x,double y,double z,double width,double height,double length,int color){
        double lo=Math.max(-4.45,z),hi=Math.min(4.43,z+length);
        if(hi>lo)paint(b,Mat.PAINT,x,y,lo,width,height,hi-lo,color);
    }
    private static void clippedMat(List<Box> b,Mat m,double x,double y,double z,double width,double height,double length){
        double lo=Math.max(-4.45,z),hi=Math.min(4.43,z+length);
        if(hi>lo)material(b,m,x,y,lo,width,height,hi-lo);
    }
    private static void passage(LevelRenderContext ctx,PoseStack stack,ToyManiaRules.Cue cue,Transit motion){
        List<Box> b=new ArrayList<>();
        // Banks of framed, illuminated side screens as seen in the reference.
        // Every bay has a persistent virtual track coordinate and passes from in
        // front of the rider to behind, rather than scrolling an image in place.
        double spacing=2.75;long first=(long)Math.floor((motion.distance-5)/spacing);
        for(long i=first;i<=first+6;i++){
            double centre=i*spacing-motion.distance,lo=centre-spacing*.46,length=spacing*.92;
            if(lo>=4.43||lo+length<=-4.45)continue;
            int theme=PASS_COLORS[Math.floorMod(i,PASS_COLORS.length)];
            for(int side:new int[]{-1,1}){
                double outside=side<0?-4.41:4.23,inside=side<0?-4.22:4.06;
                clippedMat(b,Mat.DARK_OAK,outside,-1.47,lo,.18,3.91,length);
                clippedSide(b,inside,-.78,lo+.15,.17,2.82,length-.30,theme);
                clippedMat(b,Mat.GOLD,inside,-.86,lo+.08,.21,.12,length-.16);
                clippedMat(b,Mat.GOLD,inside,2.03,lo+.08,.21,.11,length-.16);
                clippedMat(b,Mat.SPRUCE,inside,-1.46,lo+.04,.24,.27,length-.08);
                clippedSide(b,inside,-.91,lo+.08,.19,2.97,.12,0xff854e39);
                clippedSide(b,inside,-.91,lo+length-.20,.19,2.97,.12,0xff854e39);
                double faceX=side<0?inside+.19:inside-.055;
                // Screen relief uses the same warm, painted-carnival visual language.
                for(int icon=0;icon<3;icon++){
                    double iconZ=lo+.37+icon*.73,iconY=.19+Math.sin(i*1.7+icon)*.48;
                    clippedSide(b,faceX,iconY,iconZ,.065,.45,.42,0xffe2bd76);
                    clippedSide(b,faceX,iconY+.12,iconZ+.12,.08,.20,.19,theme);
                }
                clippedSide(b,faceX,1.74,lo+.23,.08,.10,length-.46,0xffecce8a);
            }
        }
        // Dense overhead beams and coloured carnival bulbs provide strong parallax
        // even when the player looks along the middle instead of at a side wall.
        long beam=(long)Math.floor((motion.distance-4.6)/1.05);
        for(long i=beam;i<beam+11;i++){
            double z=i*1.05-motion.distance;if(z< -4.45||z>4.43)continue;
            material(b,Mat.LOG,-4.42,2.52,z-.06,8.84,.14,.15);
            for(int side:new int[]{-1,1})centered(b,side*2.5,2.48,z,.16,.20,.16,PASS_BULBS[Math.floorMod(i+side,PASS_BULBS.length)]);
            // Only the virtual track sleepers move with the route, never the floor or seats.
            if(Math.abs(z)>.88)material(b,Mat.SPRUCE,-1.56,-1.49,z-.065,3.12,.05,.13);
        }
        submit(ctx,stack,b);
    }
    private static void travelDoor(LevelRenderContext ctx,PoseStack stack,String title,Transit motion){
        ToyManiaRules.TravelFrame frame=ToyManiaRules.travel(motion.progress,motion.side);
        // A framed holding wall fills the front while the old booth leaves.
        // On the practice entrance there was no previous gallery to cover it.
        if(!frame.arrivalVisible()){
            List<Box> back=new ArrayList<>();
            material(back,Mat.DARK_OAK,-4.46,-1.59,4.43,8.92,4.38,.13);
            for(int n=-4;n<=4;n+=2)material(back,Mat.SPRUCE,n-.08,-1.56,4.29,.16,4.2,.16);
            submit(ctx,stack,back);return;
        }
        if(!frame.doorVisible())return;
        double z=frame.doorZ(),hinge=ToyManiaRules.DOOR_HINGE_X;
        List<Box> b=new ArrayList<>();
        for(int side:new int[]{-1,1}){
            double x=side<0?-4.10:3.64;
            material(b,Mat.SPRUCE,x,-1.49,0,.46,4.05,.34);
            material(b,Mat.GOLD,x+.08,-1.35,-.07,.24,3.77,.08);
        }
        material(b,Mat.SPRUCE,-4.10,2.46,0,8.2,.24,.34);
        // Title belongs to the actual door header, never a floating obstacle.
        String text=title.toUpperCase(Locale.ROOT);double px=Math.min(.039,7.2/Math.max(1,text.length()*6));
        double width=(text.length()*6-1)*px;
        add(b,-width/2-.12,2.16,-.055,width+.24,7*px+.105,.095,0xff3b283f);
        textSign(b,text,0,2.205,-.073,px,0xffffe2a0);
        stack.pushPose();stack.translate(0,0,z);submit(ctx,stack,b);
        // Each leaf rotates about its own jamb, not the middle of the corridor.
        // They are fully parallel to the side walls before the doorway advances.
        for(int side:new int[]{-1,1}){
            List<Box> leaf=new ArrayList<>();double w=ToyManiaRules.DOOR_LEAF_WIDTH,x=side<0?0:-w;
            material(leaf,Mat.DARK_OAK,x,-1.44,.06,w,3.82,.16);
            material(leaf,Mat.SPRUCE,x+.09,-1.31,.035,w-.18,.13,.08);
            material(leaf,Mat.SPRUCE,x+.09,2.13,.035,w-.18,.13,.08);
            for(int j=1;j<=3;j++)material(leaf,Mat.SPRUCE,x+j*w/4,-1.33,.035,.10,3.58,.08);
            stack.pushPose();stack.translate(side*hinge,0,0);
            stack.mulPose(Axis.YP.rotationDegrees((float)(side*frame.doorAngle())));
            submit(ctx,stack,leaf);stack.popPose();
        }
        stack.popPose();
    }
    private static void submit(LevelRenderContext ctx,PoseStack stack,List<Box> boxes){
        if(boxes.isEmpty())return;
        // Each material gets one draw submission. Actual block textures repeat at
        // block scale across long faces instead of stretching a wool square.
        EnumMap<Mat,List<Box>> batches=new EnumMap<>(Mat.class);
        for(Box b:boxes)if(b.model==null)batches.computeIfAbsent(b.material,m->new ArrayList<>()).add(b);else submitProp(ctx,stack,b);
        batches.forEach((material,batch)->ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entitySolid(material.texture),(p,out)->{for(Box b:batch)box(out,p,b);}));
    }
    private static void submitProp(LevelRenderContext ctx,PoseStack stack,Box b){
        // Resource-pack-aware native item/block model resolution; display only.
        var mc=Minecraft.getInstance();if(mc.level==null)return;
        try{
            boolean hat=b.model.startsWith("hat:");
            ItemStack item=hat?rideHats.getOrDefault(b.model.substring(4),ItemStack.EMPTY):new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath("minecraft",b.model)));
            if(item.isEmpty())return;
            var state=new ItemStackRenderState();mc.getItemModelResolver().updateForTopItem(state,item,hat?ItemDisplayContext.HEAD:ItemDisplayContext.FIXED,mc.level,null,0);
            stack.pushPose();
            try{stack.translate(b.x,b.y,b.z);stack.mulPose(Axis.YP.rotationDegrees(180));stack.scale(b.w,b.w,b.w);state.submit(stack,ctx.submitNodeCollector(),LIGHT,OverlayTexture.NO_OVERLAY,0);}
            finally{stack.popPose();}
        }catch(RuntimeException ignored){}
    }
    private static int shade(int c,float f){return (c&0xff000000)|Math.min(255,Math.round(((c>>>16)&255)*f))<<16|Math.min(255,Math.round(((c>>>8)&255)*f))<<8|Math.min(255,Math.round((c&255)*f));}
    private static void box(VertexConsumer out,PoseStack.Pose p,Box b){
        float x=b.x,y=b.y,z=b.z,X=x+b.w,Y=y+b.h,Z=z+b.d;int c=b.color;
        boolean tile=b.material!=Mat.PAINT;
        tiled(out,p,x,y,Z,X,y,Z,X,Y,Z,x,Y,Z,0,0,1,shade(c,.87f),b.w,b.h,tile);
        tiled(out,p,X,y,z,x,y,z,x,Y,z,X,Y,z,0,0,-1,shade(c,.96f),b.w,b.h,tile);
        tiled(out,p,x,y,z,x,y,Z,x,Y,Z,x,Y,z,-1,0,0,shade(c,.80f),b.d,b.h,tile);
        tiled(out,p,X,y,Z,X,y,z,X,Y,z,X,Y,Z,1,0,0,shade(c,.76f),b.d,b.h,tile);
        tiled(out,p,x,Y,Z,X,Y,Z,X,Y,z,x,Y,z,0,1,0,c,b.w,b.d,tile);
        tiled(out,p,x,y,z,X,y,z,X,y,Z,x,y,Z,0,-1,0,shade(c,.65f),b.w,b.d,tile);
    }
    private static void tiled(VertexConsumer o,PoseStack.Pose p,float x,float y,float z,float a,float b,float c,float d,float e,float f,float g,float h,float i,float nx,float ny,float nz,int color,float width,float height,boolean repeat){
        int u=repeat?Math.max(1,(int)Math.ceil(width)):1,v=repeat?Math.max(1,(int)Math.ceil(height)):1;
        for(int row=0;row<v;row++)for(int col=0;col<u;col++){
            float u0=repeat?col/width:0,u1=repeat?Math.min(1,(col+1)/width):1,v0=repeat?row/height:0,v1=repeat?Math.min(1,(row+1)/height):1;
            float texW=repeat?Math.min(1,width-col):1,texH=repeat?Math.min(1,height-row):1;
            float ux=a-x,uy=b-y,uz=c-z,vx=g-x,vy=h-y,vz=i-z;
            vertex(o,p,x+ux*u0+vx*v0,y+uy*u0+vy*v0,z+uz*u0+vz*v0,0,texH,nx,ny,nz,color);
            vertex(o,p,x+ux*u1+vx*v0,y+uy*u1+vy*v0,z+uz*u1+vz*v0,texW,texH,nx,ny,nz,color);
            vertex(o,p,x+ux*u1+vx*v1,y+uy*u1+vy*v1,z+uz*u1+vz*v1,texW,0,nx,ny,nz,color);
            vertex(o,p,x+ux*u0+vx*v1,y+uy*u0+vy*v1,z+uz*u0+vz*v1,0,0,nx,ny,nz,color);
        }
    }
    private static void vertex(VertexConsumer o,PoseStack.Pose p,float x,float y,float z,float u,float v,float nx,float ny,float nz,int c){o.addVertex(p,x,y,z).setColor(c).setUv(u,v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LIGHT).setNormal(p,nx,ny,nz);}
}
