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
import org.lwjgl.glfw.GLFW;

/** Client-only carousel shooting gallery. All scenery, targets and hits are rendered locally. */
public final class PartyToyMania {
    private PartyToyMania(){}
    private static final int LIGHT=15728880;
    private static final Identifier TEXTURE=Identifier.fromNamespaceAndPath("minecraft","textures/block/white_wool.png");
    private static final Path FILE=FabricLoader.getInstance().getConfigDir().resolve("partygames-toystory-mania.json");
    private static final Gson GSON=new GsonBuilder().setPrettyPrinting().create();
    private static final Map<String,Arena> MAPS=new LinkedHashMap<>();
    private record Arena(String name,String scope,double x,double y,double z,float yaw){}
    private record Box(float x,float y,float z,float w,float h,float d,int color){}
    private record Spark(ToyManiaRules.Scene scene,ToyManiaRules.Target target,long at,int points){}
    private record Shot(ToyManiaRules.Scene scene,double ox,double oy,double oz,double x,double y,double z,long at){}
    private static final ArrayList<Spark> SPARKS=new ArrayList<>();
    private static boolean loaded,preview;
    private static String selected="";
    private static ToyManiaRules game;
    private static Arena arena;
    private static Object world;
    private static long started,lastFire,finished,feedbackAt;
    private static int mouseDown,consumed,lastScore;
    private static Integer previousFov;
    private static Shot lastShot;
    private static PartyNpcPet actor,jessieActor;
    private static boolean jessieNative;
    private static String blasterModel="";
    private static ItemStack rideBlaster=ItemStack.EMPTY;
    private static ToyManiaRules.Scene actorScene;
    private static boolean nativeActor;
    private record Invite(String id,String host,String lobby,long at,Arena room){}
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
                invite=new Invite(id,actor,PartyGamesRelayClient.lobbyCode(),at,a);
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
        try{if(Files.exists(FILE)&&Files.size(FILE)<262144)try(var reader=Files.newBufferedReader(FILE)){
            JsonObject j=JsonParser.parseReader(reader).getAsJsonObject();
            if(j.has("selected"))selected=j.get("selected").getAsString();
            if(j.has("blaster")&&j.get("blaster").isJsonPrimitive()){String raw=j.get("blaster").getAsString();if(raw.length()<=65536)blasterModel=raw;}
            for(JsonElement e:j.getAsJsonArray("arenas")){Arena a=GSON.fromJson(e,Arena.class);
                if(a!=null&&a.name!=null&&a.name.matches("[a-zA-Z0-9_-]{1,40}")&&a.scope!=null&&a.scope.length()<512&&Double.isFinite(a.x)&&Double.isFinite(a.y)&&Double.isFinite(a.z)&&Float.isFinite(a.yaw)&&MAPS.size()<128)MAPS.put(a.scope+"|"+a.name.toLowerCase(Locale.ROOT),a);
            }
        }}catch(Exception ignored){}
    }
    private static void save() throws IOException{
        Files.createDirectories(FILE.getParent());Path tmp=Files.createTempFile(FILE.getParent(),"toy-mania",".tmp");
        try{
            JsonObject j=new JsonObject();j.addProperty("selected",selected);j.addProperty("blaster",blasterModel);j.add("arenas",GSON.toJsonTree(MAPS.values()));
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
        preview=true;return say(s,"Saved "+name+" at your viewpoint. Face the main gallery and use /amap toystory preview to toggle the layout.",true);
    }
    private static int select(String name,FabricClientCommandSource s){load();if(active())return say(s,"Stop the current ride first.",false);String k=key(name);if(!MAPS.containsKey(k))return say(s,"No arena by that name in this world.",false);String old=selected;selected=k;try{save();}catch(IOException e){selected=old;return say(s,"Could not save selection.",false);}return say(s,"Selected "+name,true);}
    public static LiteralArgumentBuilder<FabricClientCommandSource> commands(String name){
        return ClientCommands.literal(name).executes(c->start(c.getSource()))
            .then(ClientCommands.literal("start").executes(c->start(c.getSource())))
            .then(ClientCommands.literal("test").executes(c->start(c.getSource())))
            .then(ClientCommands.literal("solo").executes(c->start(c.getSource())))
            .then(ClientCommands.literal("party").executes(c->startParty(c.getSource())))
            .then(ClientCommands.literal("join").executes(c->joinParty(c.getSource())))
            .then(ClientCommands.literal("scores").executes(c->say(c.getSource(),shared()?leaderboard():"No party ride active.",shared())))
            .then(ClientCommands.literal("stop").executes(c->{stop();return say(c.getSource(),"Ride stopped.",true);}))
            .then(ClientCommands.literal("leave").executes(c->{stop();return say(c.getSource(),"Ride stopped.",true);}))
            .then(ClientCommands.literal("guide").executes(c->guide(c.getSource())));
    }
    private static int guide(FabricClientCommandSource s){return say(s,"Build an empty 10×10 interior at least 5 blocks high. Stand in its center facing the screen and use /amap toystory create <name>. /amap toystory preview toggles layout; /toystory starts the local ride. Host /toystory party and guests /toystory join. Hold a custom blaster and /amap toystory blaster to register it. Aim and left/right click the virtual targets.",true);}
    private static int registerBlaster(FabricClientCommandSource s){
        load();if(active())return say(s,"Stop the ride before registering a blaster.",false);
        var p=Minecraft.getInstance().player;if(p==null||p.getMainHandItem().isEmpty())return say(s,"Hold your custom blaster in your main hand first.",false);
        ItemStack held=p.getMainHandItem();String encoded=HeldModel.encode(held);
        if(encoded.isBlank()||encoded.length()>65536||!ItemStack.isSameItemSameComponents(held,HeldModel.decode(encoded,"minecraft:air")))return say(s,"Could not preserve this item's complete model.",false);
        String previous=blasterModel;blasterModel=encoded;
        try{save();}catch(IOException e){blasterModel=previous;return say(s,"Could not save the blaster.",false);}
        return say(s,"Registered "+held.getHoverName().getString()+" as your client-only ride blaster.",true);
    }
    public static ItemStack heldStack(){return active()&&!rideBlaster.isEmpty()?rideBlaster:null;}
    public static boolean blasterEquipped(){return heldStack()!=null;}
    public static LiteralArgumentBuilder<FabricClientCommandSource> setupCommands(){
        var root=ClientCommands.literal("toystory").requires(c->PartyGamesClient.authorizedDeveloper()).executes(c->guide(c.getSource()));
        root.then(ClientCommands.literal("guide").executes(c->guide(c.getSource())));
        for(String command:List.of("blaster","setblaster"))root.then(ClientCommands.literal(command).executes(c->registerBlaster(c.getSource())));
        for(boolean replace:new boolean[]{false,true})root.then(ClientCommands.literal(replace?"anchor":"create").then(ClientCommands.argument("name",StringArgumentType.word()).executes(c->setArena(StringArgumentType.getString(c,"name"),replace,c.getSource()))));
        root.then(ClientCommands.literal("use").then(ClientCommands.argument("name",StringArgumentType.word()).executes(c->select(StringArgumentType.getString(c,"name"),c.getSource()))));
        root.then(ClientCommands.literal("list").executes(c->{load();for(Arena a:MAPS.values())if(a.scope.equals(scope()))c.getSource().sendFeedback(Component.literal("§e"+a.name+" §7"+Math.round(a.x)+" "+Math.round(a.y)+" "+Math.round(a.z)));return 1;}));
        root.then(ClientCommands.literal("preview").executes(c->{if(active())return say(c.getSource(),"Stop the ride before previewing.",false);if(current()==null)return say(c.getSource(),"Create an arena first.",false);preview=!preview;return say(c.getSource(),"Layout preview "+(preview?"on":"off")+".",true);}));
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
        begin(a,System.currentTimeMillis()+3000,"","","");
        return say(s,"Midway Mania starts in 3 seconds. Stay seated — aim and click!",true);
    }
    private static int startParty(FabricClientCommandSource s){
        if(!PartyGamesRelayClient.isConnected()||!PartyGamesRelayClient.isHost())return say(s,"Only the connected party host can start. Guests use /toystory join.",false);
        Arena a=readyRoom(s,null);if(a==null)return 0;long when=System.currentTimeMillis()+15_000;
        begin(a,when,UUID.randomUUID().toString(),own(),PartyGamesRelayClient.lobbyCode());
        JsonObject j=packet("invite");j.addProperty("at",when);j.add("room",GSON.toJsonTree(a));send(j,true);report(false);
        return say(s,"Party ride begins in 15 seconds. Guests stand in their seat and /toystory join.",true);
    }
    private static int joinParty(FabricClientCommandSource s){
        Invite inv=invite;long now=System.currentTimeMillis();
        if(inv==null||inv.at-now<1000||!PartyGamesRelayClient.isConnected()||!inv.lobby.equals(PartyGamesRelayClient.lobbyCode())||!hostActor(inv.host))return say(s,"No upcoming ride. Ask party host to use /toystory party.",false);
        Arena a=readyRoom(s,inv.room);if(a==null)return 0;
        begin(a,inv.at,inv.id,inv.host,inv.lobby);send(packet("join"),false);report(false);
        return say(s,"Joined! Same galleries, same countdown, your own score.",true);
    }
    private static void begin(Arena a,long when,String share,String host,String lobby){
        var mc=Minecraft.getInstance();stopAudio();rideAudioStarted=false;
        arena=a;world=mc.level;preview=false;game=new ToyManiaRules();rideBlaster=HeldModel.decode(blasterModel,"minecraft:air");SPARKS.clear();lastShot=null;lastScore=0;lastFire=finished=feedbackAt=0;actor=null;jessieActor=null;jessieNative=false;actorScene=null;nativeActor=false;
        latestScene=rearScene=null;latestTargets=rearTargets=List.of();session=share;partyHost=host;partyLobby=lobby;racers.clear();lastReport=0;invite=null;
        if(shared())racers.put(own(),new Racer(name(own()),0,0,0,false));
        started=System.nanoTime()+Math.max(0,when-System.currentTimeMillis())*1_000_000L;mouseDown=mouseMask();consumed=mouseDown;
        previousFov=mc.options.fov().get();mc.options.fov().set(90);mc.gui.setScreen(null);
    }
    public static boolean active(){return game!=null;}
    public static boolean visible(){return active()||preview&&current()!=null;}
    public static boolean controlsActive(){return active();}
    private static long elapsed(){return game==null?0:finished>0?game.duration():(System.nanoTime()-started)/1_000_000;}
    private static void restoreFov(){if(previousFov!=null){Minecraft.getInstance().options.fov().set(previousFov);previousFov=null;}}
    public static void stop(){if(shared()&&PartyGamesRelayClient.isConnected()&&partyLobby.equals(PartyGamesRelayClient.lobbyCode())){boolean host=partyHost.equals(own())&&PartyGamesRelayClient.isHost();send(packet(host?"stop":"leave"),host);}stopLocal();}
    private static void stopAudio(){if(rideAudio!=null){try{Minecraft.getInstance().getSoundManager().stop(rideAudio);}catch(RuntimeException ignored){}rideAudio=null;}}
    private static void syncAudio(long t){if(t<0||rideAudioStarted)return;rideAudioStarted=true;try{rideAudio=SimpleSoundInstance.forUI(SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath("partygames","events/toy_mania_full_ride")),1f,.9f);Minecraft.getInstance().getSoundManager().play(rideAudio);}catch(RuntimeException ignored){rideAudio=null;}}
    private static void stopLocal(){stopAudio();rideAudioStarted=false;restoreFov();game=null;arena=null;world=null;preview=false;actor=null;jessieActor=null;jessieNative=false;actorScene=null;nativeActor=false;rideBlaster=ItemStack.EMPTY;SPARKS.clear();lastShot=null;finished=0;mouseDown=consumed=0;session=partyHost=partyLobby="";racers.clear();latestScene=rearScene=null;latestTargets=rearTargets=List.of();}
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
        long time=elapsed(),wall=System.currentTimeMillis();if(time<0||wall-lastFire<120||game.cue(time).transition())return;lastFire=wall;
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
        if(mc.level!=world||mc.player==null||distance(arena,mc.player.getEyePosition(1f))>6.25){stop();notice("Ride ended because you left the seat.");return;}
        int mask=mouseMask(),fresh=mask&~mouseDown;mouseDown=mask;consumed&=mask;
        if(mc.gui.screen()!=null)consumed|=mask;else for(int b=0;b<2;b++)if((fresh&(1<<b))!=0&&(consumed&(1<<b))==0){consumed|=1<<b;fire();}
        long t=elapsed();syncAudio(t);if(t<0)return;var cue=game.cue(t);
        if(latestScene!=null&&latestScene!=cue.scene()){rearScene=latestScene;rearTargets=latestTargets;latestScene=null;latestTargets=List.of();}
        game.advance(t);SPARKS.removeIf(s->t-s.at>600);
        if(!cue.transition()&&!cue.done()){latestScene=cue.scene();latestTargets=game.targets(t);}
        if(shared()&&finished==0&&System.currentTimeMillis()-lastReport>=900)report(false);
        if(game.cue(t).done()&&finished==0){finished=System.currentTimeMillis();if(shared())report(true);restoreFov();RhythmCelebration.start();notice("Ride complete! Score "+game.score()+" — accuracy "+game.accuracy()+"%.");}
    }
    public static void hud(GuiGraphicsExtractor g){
        if(game==null)return;var mc=Minecraft.getInstance();if(mc.player==null)return;int w=g.guiWidth(),h=g.guiHeight(),cx=w/2;long t=elapsed();var cue=game.cue(t);
        g.fill(0,0,w,35,0xe3261840);g.centeredText(mc.font,Component.literal("MIDWAY MANIA  •  "+cue.scene().title+"  "+(cue.index()+1)+"/"+ToyManiaRules.SCENES.size()),cx,3,0xffffda54);
        g.centeredText(mc.font,Component.literal("SCORE "+game.score()+"    STREAK "+game.streak()+"    "+game.accuracy()+"%    "+Math.max(0,(cue.left()+999)/1000)+"s"),cx,16,0xfff7f1ff);
        int progress=(int)(w*Math.max(0,Math.min(1,(double)t/game.duration())));g.fill(0,30,progress,35,cue.scene().accent);
        if(shared()){String board=mc.font.plainSubstrByWidth("PARTY • "+leaderboard(),Math.max(20,w-12));g.fill(0,35,w,48,0xcb261840);g.centeredText(mc.font,Component.literal(board),cx,37,0xffffe6b2);}
        if(t<0){g.centeredText(mc.font,Component.literal("GET READY • "+Math.max(1,(-t+999)/1000)),cx,h/3,0xffffd650);}
        else if(finished>0){RhythmCelebration.hud(g,System.currentTimeMillis()-finished);g.fill(cx-100,h/2-33,cx+100,h/2+42,0xf021123b);g.centeredText(mc.font,Component.literal("MIDWAY COMPLETE!"),cx,h/2-27,0xffffdf5a);g.centeredText(mc.font,Component.literal("Score "+game.score()+" • "+game.hits()+"/"+game.shots()+" hits"),cx,h/2-11,0xfffef4ff);g.centeredText(mc.font,Component.literal("Best streak "+game.bestStreak()+" • "+game.accuracy()+"% accuracy"),cx,h/2+4,0xfffef4ff);g.centeredText(mc.font,Component.literal("/toystory stop to leave"),cx,h/2+23,0xffdbc6ff);}
        else{
            if(cue.transition())g.centeredText(mc.font,Component.literal("NEXT GALLERY • "+cue.scene().title),cx,h/3,0xfffbe690);
            else if(cue.elapsed()<9000){String text=(cue.scene()==ToyManiaRules.Scene.CARNIVAL?"Jessie / Woody":cue.scene().host)+": "+cue.scene().caption;String line=mc.font.plainSubstrByWidth(text,Math.max(40,w-20));g.fill(6,h-40,w-6,h-21,0xe61e1632);g.centeredText(mc.font,Component.literal(line),cx,h-35,0xfff9e7b2);}
            if(t-feedbackAt<700&&feedbackAt>0)g.centeredText(mc.font,Component.literal(lastScore>0?"+"+lastScore:"MISS"),cx,h/2-23,lastScore>0?0xff8fffa0:0xffff8298);
            if(!cue.transition()){
                Vec3 p=local(mc.player.getEyePosition(1f),arena,true),d=local(mc.player.getViewVector(1f),arena,false);
                ToyManiaRules.Target aim=game.aim(t,p.x,p.y,p.z,d.x,d.y,d.z);int c=aim==null?0xfff5efff:0xffffdf4c;
                g.fill(cx-6,h/2,cx-2,h/2+1,c);g.fill(cx+3,h/2,cx+7,h/2+1,c);g.fill(cx,h/2-6,cx+1,h/2-2,c);g.fill(cx,h/2+3,cx+1,h/2+7,c);
                if(aim!=null)g.centeredText(mc.font,Component.literal(aim.points()+" points"),cx,h/2+12,c);
            }
            g.centeredText(mc.font,Component.literal("AIM + LEFT OR RIGHT CLICK • /toystory stop"),cx,h-10,0xfff0e5ff);
        }
    }
    /** Native skins where configured; visible block characters remain as fallback. */
    public static void extract(LevelRenderState state){
        nativeActor=false;jessieNative=false;if(game==null||arena==null||finished>0)return;long t=elapsed();if(t<0)return;var cue=game.cue(t);
        if(cue.transition()||cue.elapsed()>15_000)return;
        var mc=Minecraft.getInstance();if(mc.level==null||mc.level!=world)return;
        boolean main=cue.elapsed()<10_000&&(cue.scene()==ToyManiaRules.Scene.PRACTICE||cue.scene()==ToyManiaRules.Scene.ROCKET||cue.scene()==ToyManiaRules.Scene.CARNIVAL);
        if(main)try{
            if(actor==null||actorScene!=cue.scene()){actor=new PartyNpcPet(mc.level,"wardrobe_"+cue.scene().skin);actor.setId(-398201);actorScene=cue.scene();}
            nativeActor=extractMiniature(state,actor,cue.scene()==ToyManiaRules.Scene.CARNIVAL?-1.57:-2.0,2.83,cue.elapsed());
        }catch(RuntimeException ignored){}
        // The supplied reference shows Jessie entering during the western gallery arrival.
        // Keep her visible within the central sightline throughout the spoken intro.
        if(cue.scene()==ToyManiaRules.Scene.CARNIVAL)try{
            if(jessieActor==null){jessieActor=new PartyNpcPet(mc.level,"wardrobe_parade_jessie");jessieActor.setId(-398202);}
            // Configured wardrobe skin or guaranteed handcrafted Jessie, never an unrelated default skin.
            var texture=Identifier.fromNamespaceAndPath("partygames","textures/entity/parade/jessie.png");
            String custom=CharacterWardrobe.skin("parade_jessie");
            if(custom!=null&&!custom.isBlank()||mc.getResourceManager().getResource(texture).isPresent())jessieNative=extractMiniature(state,jessieActor,1.42,2.83,cue.elapsed());
        }catch(RuntimeException ignored){}
    }
    private static boolean extractMiniature(LevelRenderState state,PartyNpcPet pet,double x,double z,long time){
        var mc=Minecraft.getInstance();Vec3 p=worldPoint(arena,x,-1.50,z);float yaw=arena.yaw+180;
        pet.setPos(p.x,p.y,p.z);pet.setPose(Pose.STANDING);pet.setYRot(yaw);pet.yBodyRot=yaw;pet.setYHeadRot(yaw);pet.setXRot((float)(Math.sin(time*.012)*8));
        var extracted=mc.getEntityRenderDispatcher().extractEntity(pet,1f);
        if(extracted instanceof AvatarRenderState avatar){avatar.x=p.x;avatar.y=p.y;avatar.z=p.z;avatar.nameTag=null;avatar.lightCoords=LIGHT;avatar.scale=.76f;avatar.bodyRot=yaw;avatar.yRot=(float)(Math.sin(time*.007)*12);avatar.walkAnimationSpeed=0;avatar.walkAnimationPos=0;state.entityRenderStates.add(avatar);return true;}
        return false;
    }
    private static void add(List<Box> b,double x,double y,double z,double w,double h,double d,int c){if(w>0&&h>0&&d>0)b.add(new Box((float)x,(float)y,(float)z,(float)w,(float)h,(float)d,c));}
    private static void centered(List<Box> b,double x,double y,double z,double w,double h,double d,int c){add(b,x-w/2,y-h/2,z-d/2,w,h,d,c);}
    private static void room(List<Box> b,ToyManiaRules.Scene scene,long time){
        int dark=0xff302542,trim=0xffffce61;
        add(b,-4.72,-1.72,-4.72,9.44,.12,9.44,dark);
        // Fixed planks, rails and twin ride seats. The physical player's movement never translates these.
        for(int i=-5;i<=5;i++)add(b,-4.67,-1.59,i*.86,9.34,.035,.060,0xff58425d);
        for(double x:new double[]{-1.34,1.21})add(b,x,-1.54,-4.65,.13,.065,9.30,0xff9e99a5);
        add(b,-1.56,-1.49,-.67,3.12,.16,1.68,0xff854d3c);
        for(double x:new double[]{-1.58,-.07,1.44})add(b,x,-1.33,-.69,.14,.31,1.72,0xffd94e3d);
        add(b,-1.58,-1.33,-.69,3.16,.28,.14,0xffd94e3d);
        // The launch wall stays in the footprint even during carousel transitions.
        for(double x:new double[]{-4.68,4.54}){add(b,x,-1.58,-4.68,.14,4.40,9.36,dark);
            for(int n=-4;n<=4;n++)if(n%2==0)add(b,x<0?x+.16:x-.10,-.82,n,.08,.85,.80,0xff42365f);
        }
        add(b,-4.68,-1.58,-4.68,9.36,4.40,.14,dark);
        add(b,-4.68,2.82,-4.68,9.36,.13,9.36,dark);
        for(int i=-4;i<=4;i++){centered(b,i,2.69,1.7,.32,.12,.33,(i%2==0)?trim:scene.accent);}
    }
    private static void booth(List<Box> b,ToyManiaRules.Scene s,long t){
        add(b,-4.45,-1.59,4.42,8.90,4.13,.14,s.back);
        add(b,-4.52,-1.60,3.96,.24,4.18,.55,s.frame);add(b,4.28,-1.60,3.96,.24,4.18,.55,s.frame);
        add(b,-4.52,2.39,3.94,9.04,.23,.57,s.frame);add(b,-4.50,-1.54,3.08,9,.16,1.43,s.frame);
        for(int i=0;i<18;i++){double x=-4.35+i*.51;centered(b,x,2.51,3.88,.15,.15,.11,(i%2==0)?s.accent:0xfffff3bf);}
        for(int i=0;i<9;i++){double x=-4+i*.99;add(b,x,-1.37,3.98,.48,.20,.11,s.accent);}
        switch(s){
            case PRACTICE->{for(int i=0;i<7;i++)centered(b,-3.7+i*1.22,1.88,4.24,.75,.28,.16,i%2==0?0xffffdc65:0xffef5e4c);
                for(int i=0;i<2;i++)add(b,-3.8,-.92+i*1.20,4.07,7.6,.11,.28,0xffe7b66b);}
            case FARM->{add(b,-4.3,-1.24,4.12,8.6,.64,.24,0xff6abd3f);add(b,-1.45,-.21,4.13,2.9,1.62,.26,0xffb94338);
                for(int i=0;i<5;i++)centered(b,0,1.38+i*.12,4.1,2.8-i*.44,.13,.35,0xffe45249);centered(b,0,.24,4.04,.87,.87,.17,0xff5d332b);
                for(int i=0;i<3;i++)add(b,-4.05,-.84+i*.77,3.93,8.1,.08,.18,i==0?0xff1594ce:0xff65c6e9);
                for(int i=0;i<3;i++){double x=-3.7+i*3.65;add(b,x,1.76,4.10,.75,.19,.12,0xfff8f6c2);}}
            case VOLCANO->{for(int n=0;n<9;n++){double width=6.3-n*.67;centered(b,0,-.99+n*.27,4.20,width,.28,.34,n<7?0xff6b473f:0xfff06535);}
                centered(b,0,1.29,4.02,.58,.25,.35,0xffffcf4a);
                for(int n=0;n<7;n++){double x=-3.9+n*1.30;centered(b,x,-1.21,4.0,.53,.37,.2,0xff1a7561);}
            }
            case PLATES->{for(int row=0;row<3;row++){add(b,-4.03,-1.1+row*.78,4.05,8.06,.13,.28,0xff855740);for(int j=0;j<8;j++)centered(b,-3.8+j*1.1,-1.03+row*.78,4.01,.14,.28,.13,0xffdadeba);}
                for(int i=0;i<5;i++)centered(b,-3.5+1.75*i,1.88,4.11,1,.15,.17,0xffebd8b4);}
            case ROCKET->{centered(b,0,.09,4.10,2.32,2.73,.25,0xff7668c7);centered(b,0,1.64,4.1,1.4,.38,.35,0xfff45155);
                centered(b,0,1.93,4.1,.70,.25,.35,0xfff45155);for(double x:new double[]{-1.48,1.48})centered(b,x,-.69,4.12,.72,1.11,.32,0xffef6b77);
                for(int i=0;i<12;i++){double a=i*2.4;centered(b,Math.cos(a)*3.7, .45+Math.sin(a)*1.55,4.15,.10,.10,.09,0xffefeeff);}
            }
            case CARNIVAL->{for(int i=0;i<10;i++){double x=-4.2+i*.93;add(b,x,1.98,4.04,.91,.28,.40,i%2==0?0xffe94663:0xfff6df91);}
                for(int n=0;n<3;n++){double y=-1.03+n*.87;add(b,-4.05,y,4.0,8.1,.10,.29,n%2==0?0xff561f81:0xffbd438a);}
                centered(b,0,1.79,4.05,1.1,.20,.16,0xfffff097);
            }
        }
    }
    private static void target(List<Box> b,ToyManiaRules.Scene scene,ToyManiaRules.Target t,boolean aimed){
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
                int alien=t.points()>=500?0xfff5d962:0xff79d967;
                centered(b,x,y,z,s*.82,s*.75,.21,alien);centered(b,x,y+s*.16,z,s,s*.43,.21,alien);
                centered(b,x-s*.46,y+s*.33,z,s*.19,s*.20,.22,alien);centered(b,x+s*.46,y+s*.33,z,s*.19,s*.20,.22,alien);
                for(int i=-1;i<=1;i++){centered(b,x+i*s*.23,y+s*.13,z-.13,s*.17,s*.20,.04,bright);centered(b,x+i*s*.23,y+s*.12,z-.16,s*.065,s*.09,.025,0xff39413f);}
                centered(b,x,y-s*.17,z-.13,s*.38,s*.10,.035,c);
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
        double x=scene==ToyManiaRules.Scene.CARNIVAL?-1.57:-2.0,y=-1.46,z=2.83;double bob=Math.sin(t*.014)*.035;int body=0xffffc957,head=0xfff1c3a0,hat=0xff8c4c2d;
        switch(scene){case FARM->{body=0xfff7a5c2;head=0xfffab9cc;hat=0xfff27fa8;}case VOLCANO->{body=0xff37ac53;head=0xff70d860;hat=0xff2e8747;}case PLATES->{body=0xff519050;head=0xff75b15e;hat=0xff305b38;}case ROCKET->{body=0xfff4f3e4;head=0xffefc9a7;hat=0xff89df4b;}default->{}}
        centered(b,x,y+.55,z,.51,.52,.34,body);centered(b,x-.15,y+.14,z,.22,.29,.25,hat);centered(b,x+.15,y+.14,z,.22,.29,.25,hat);
        for(int side:new int[]{-1,1})centered(b,x+side*.38,y+.60+side*bob,z,.19,.44,.25,body);
        centered(b,x,y+1.07+bob,z,.53,.51,.46,head);centered(b,x,y+1.36+bob,z,.61,.10,.50,hat);
        for(int side:new int[]{-1,1})centered(b,x+side*.13,y+1.11+bob,z-.242,.063,.071,.026,0xff402a3e);
        centered(b,x,y+.96+bob,z-.249,.19,.042+.023*Math.abs(Math.sin(t*.02)),.026,0xff704451);
        if(scene==ToyManiaRules.Scene.FARM)centered(b,x,y+1.02+bob,z-.29,.23,.14,.13,0xfff78ba9);
        if(scene==ToyManiaRules.Scene.VOLCANO)centered(b,x,y+.99+bob,z-.33,.31,.16,.20,0xff65cb54);
    }
    private static void jessie(List<Box> b,long t){
        // Cowgirl's red hat, braid, white/yellow shirt and blue jeans distinguish her even offline.
        double x=1.42,y=-1.46,z=2.83,bob=Math.sin(t*.013)*.045;
        for(double leg:new double[]{-.16,.16}){centered(b,x+leg,y+.23,z,.24,.44,.26,0xff3566a8);centered(b,x+leg,y+.045,z-.04,.28,.14,.34,0xff98512d);}
        centered(b,x,y+.70,z,.54,.57,.34,0xfff8f5df);centered(b,x,y+.88,z-.181,.53,.18,.045,0xffffd34f);centered(b,x,y+.49,z-.181,.51,.10,.04,0xff8b4728);
        for(int i:new int[]{-1,1}){centered(b,x+i*.39,y+.72+i*bob,z,.20,.43,.27,0xfff3d093);centered(b,x+i*.39,y+.90+i*bob,z,.20,.17,.28,0xffffd34f);}
        centered(b,x,y+1.22+bob,z,.55,.54,.48,0xffffccaa);centered(b,x+.24,y+1.15+bob,z+.20,.20,.68,.21,0xffaa492f);
        centered(b,x,y+1.49+bob,z,.79,.13,.68,0xffd72a32);centered(b,x,y+1.60+bob,z,.55,.18,.46,0xffdf393d);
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
                centered(b,s.target.x()+Math.cos(a)*rad,y,s.target.z()-.16-p*.48,.08*(1-p)+.025,.08*(1-p)+.025,s.scene==ToyManiaRules.Scene.PLATES?.035:.07,tint);
            }
        }
        if(lastShot!=null&&t-lastShot.at<190){double p=Math.max(0,(t-lastShot.at)/190d);
            for(int i=2;i>=0;i--){double q=Math.max(0,p-i*.11);double x=lastShot.ox+(lastShot.x-lastShot.ox)*q,y=lastShot.oy+(lastShot.y-lastShot.oy)*q,z=lastShot.oz+(lastShot.z-lastShot.oz)*q;shotVisual(b,lastShot,x,y,z);}
        }
    }
    public static void render(LevelRenderContext ctx,PoseStack stack){
        Arena a=game!=null?arena:preview?current():null;if(a==null)return;var mc=Minecraft.getInstance();if(mc.player==null||distance(a,mc.player.getEyePosition(1f))>196)return;
        long time=game==null?0:elapsed();var cue=game==null?new ToyManiaRules.Cue(ToyManiaRules.Scene.PRACTICE,0,0,0,false,0,false):game.cue(time);
        List<Box> common=new ArrayList<>(),gallery=new ArrayList<>();room(common,cue.scene(),time);booth(gallery,cue.scene(),time);
        if(game==null){for(var t:new ToyManiaRules().targets(ToyManiaRules.Scene.PRACTICE.transition+1000))target(gallery,cue.scene(),t,false);host(gallery,cue.scene(),time);}
        else if(!cue.transition()&&!cue.done()&&time>=0){
            Vec3 p=local(mc.player.getEyePosition(1f),a,true),d=local(mc.player.getViewVector(1f),a,false);var aim=game.aim(time,p.x,p.y,p.z,d.x,d.y,d.z);
            for(var t:game.targets(time))target(gallery,cue.scene(),t,aim!=null&&aim.id()==t.id());
            if(cue.elapsed()<10000&&!nativeActor)host(gallery,cue.scene(),cue.elapsed());
            if(cue.scene()==ToyManiaRules.Scene.CARNIVAL&&cue.elapsed()<15000&&!jessieNative)jessie(gallery,cue.elapsed());
            particles(gallery,time);
        }
        stack.pushPose();stack.translate(a.x,a.y,a.z);stack.mulPose(Axis.YP.rotationDegrees(-a.yaw));
        submit(ctx,stack,common);
        // Virtual vehicle path: scenery moves through the fixed room coordinate frame.
        // The actual player, real floor, saved arena and firing rays remain untouched.
        Transit motion=transit(cue);
        passage(ctx,stack,cue,motion);
        if(rearScene!=null&&rearScene!=cue.scene()){
            List<Box> previous=new ArrayList<>();booth(previous,rearScene,time);
            for(var t:rearTargets)target(previous,rearScene,t,false);
            departGallery(ctx,stack,previous,cue.transition()?motion.depart:1.0,motion.side);
        }
        if(cue.transition()){
            long remaining=cue.scene().transition-cue.elapsed();
            if(remaining<=5000&&cue.scene()==ToyManiaRules.Scene.CARNIVAL)jessie(gallery,cue.elapsed());
            if(remaining<=3000)host(gallery,cue.scene(),cue.elapsed());
            if(motion.arrive>0)arriveGallery(ctx,stack,gallery,motion.arrive,motion.side);
            travelDoor(ctx,stack,motion);
        }else submit(ctx,stack,gallery);
        stack.popPose();
    }
    /** Deterministic inverse camera path, synchronized to the same elapsed cue on every client. */
    private record Transit(double depart,double arrive,double distance,int side){}
    private static double smooth(double p){p=Math.max(0,Math.min(1,p));return p*p*(3-2*p);}
    private static Transit transit(ToyManiaRules.Cue cue){
        long span=Math.max(1,cue.scene().transition);
        double done=cue.transition()?Math.max(0,Math.min(span,cue.elapsed())):span;
        // Move at human-scale track speed, easing acceleration and braking.
        // Sum prior route segments, so the passing screen banks never reset at a cut.
        double base=0;for(int i=0;i<cue.index();i++)base+=ToyManiaRules.SCENES.get(i).transition*.0024;
        double distance=base+span*.0024*smooth(done/span);
        double depart=smooth(done/Math.min(3000d,span*.42));
        double arrive=smooth((done-(span-Math.min(4800d,span*.70)))/Math.min(4800d,span*.70));
        return new Transit(depart,arrive,distance,cue.index()%2==0?1:-1);
    }
    private static void departGallery(LevelRenderContext ctx,PoseStack stack,List<Box> boxes,double p,int side){
        // Inverse vehicle turn + forward translation around a stationary booth.
        // Its centre travels from ahead, along a side wall, and finally behind.
        double angle=side*Math.PI*p,rad=4.05;
        double cx=Math.sin(angle)*rad,cz=Math.cos(angle)*rad;
        float fit=(float)Math.min(1,1/(Math.abs(Math.cos(angle))+Math.abs(Math.sin(angle))));
        stack.pushPose();stack.translate(cx,0,cz);stack.mulPose(Axis.YP.rotationDegrees((float)Math.toDegrees(angle)));stack.scale(fit,1f,fit);stack.translate(0,0,-rad);submit(ctx,stack,boxes);stack.popPose();
    }
    private static void arriveGallery(LevelRenderContext ctx,PoseStack stack,List<Box> boxes,double p,int side){
        // Approach the next fixed gallery from the corridor bend. The near picture
        // grows and slides into exact target alignment when the vehicle docks.
        double angle=side*(1-p)*64,rad=4.05,r=Math.toRadians(angle);
        float fit=(float)((.40+.60*p)*Math.min(1,1/(Math.abs(Math.cos(r))+Math.abs(Math.sin(r)))));
        stack.pushPose();stack.translate(side*(1-p)*2.35,0,rad+(1-p)*.22);stack.mulPose(Axis.YP.rotationDegrees((float)angle));stack.scale(fit,.76f+.24f*(float)p,fit);stack.translate(0,0,-rad);submit(ctx,stack,boxes);stack.popPose();
    }
    private static final int[] PASS_COLORS={0xff355d83,0xff3d816e,0xff795369,0xff985551,0xff4064a5,0xffad8448};
    private static final int[] PASS_BULBS={0xffffca57,0xffe86550,0xff6bcfff,0xff76e481};
    private static void clippedSide(List<Box> b,double x,double y,double z,double width,double height,double length,int color){
        double lo=Math.max(-4.45,z),hi=Math.min(4.43,z+length);
        if(hi>lo)add(b,x,y,lo,width,height,hi-lo,color);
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
                clippedSide(b,outside,-1.47,lo,.18,3.91,length,0xff46343e);
                clippedSide(b,inside,-.78,lo+.15,.17,2.82,length-.30,theme);
                clippedSide(b,inside,-.86,lo+.08,.21,.12,length-.16,0xffc19657);
                clippedSide(b,inside,2.03,lo+.08,.21,.11,length-.16,0xffcda867);
                clippedSide(b,inside,-1.46,lo+.04,.24,.27,length-.08,0xff5b3a43);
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
            add(b,-4.42,2.52,z-.06,8.84,.14,.15,0xff8d6345);
            for(int side:new int[]{-1,1})centered(b,side*2.5,2.48,z,.16,.20,.16,PASS_BULBS[Math.floorMod(i+side,PASS_BULBS.length)]);
            // Only the virtual track sleepers move with the route, never the floor or seats.
            if(Math.abs(z)>.88)add(b,-1.56,-1.49,z-.065,3.12,.05,.13,0xffbaa083);
        }
        submit(ctx,stack,b);
    }
    private static void travelDoor(LevelRenderContext ctx,PoseStack stack,Transit motion){
        if(motion.depart<.58||motion.arrive>.97)return;
        List<Box> b=new ArrayList<>();double distance=motion.arrive,opening=smooth(distance);
        // Thick tunnel mouth approaches and opens, rather than a scenery pop.
        double z=4.10-(1-opening)*.36,panel=3.67*(1-opening);
        for(int side:new int[]{-1,1}){
            double x=side<0?-4.41:3.94;
            add(b,x,-1.49,z,.47,4.05,.34,0xff77503b);
            add(b,x+.08,-1.35,z-.07,.24,3.77,.08,0xffe0b468);
        }
        add(b,-4.41,2.46,z,8.82,.24,.34,0xff896342);
        if(panel>.03){add(b,-3.73,-1.44,z+.08,panel,3.82,.16,0xff2b273c);add(b,3.73-panel,-1.44,z+.08,panel,3.82,.16,0xff2b273c);}
        submit(ctx,stack,b);
    }
    private static void submit(LevelRenderContext ctx,PoseStack stack,List<Box> boxes){if(!boxes.isEmpty())ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entitySolid(TEXTURE),(p,out)->{for(Box b:boxes)box(out,p,b);});}
    private static void box(VertexConsumer out,PoseStack.Pose p,Box b){
        float x=b.x,y=b.y,z=b.z,X=x+b.w,Y=y+b.h,Z=z+b.d;int c=b.color;
        face(out,p,x,y,Z,X,y,Z,X,Y,Z,x,Y,Z,0,0,1,c);face(out,p,X,y,z,x,y,z,x,Y,z,X,Y,z,0,0,-1,c);
        face(out,p,x,y,z,x,y,Z,x,Y,Z,x,Y,z,-1,0,0,c);face(out,p,X,y,Z,X,y,z,X,Y,z,X,Y,Z,1,0,0,c);
        face(out,p,x,Y,Z,X,Y,Z,X,Y,z,x,Y,z,0,1,0,c);face(out,p,x,y,z,X,y,z,X,y,Z,x,y,Z,0,-1,0,c);
    }
    private static void face(VertexConsumer o,PoseStack.Pose p,float x,float y,float z,float a,float b,float c,float d,float e,float f,float g,float h,float i,float nx,float ny,float nz,int color){
        vertex(o,p,x,y,z,0,1,nx,ny,nz,color);vertex(o,p,a,b,c,1,1,nx,ny,nz,color);vertex(o,p,d,e,f,1,0,nx,ny,nz,color);vertex(o,p,g,h,i,0,0,nx,ny,nz,color);
    }
    private static void vertex(VertexConsumer o,PoseStack.Pose p,float x,float y,float z,float u,float v,float nx,float ny,float nz,int c){o.addVertex(p,x,y,z).setColor(c).setUv(u,v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LIGHT).setNormal(p,nx,ny,nz);}
}

