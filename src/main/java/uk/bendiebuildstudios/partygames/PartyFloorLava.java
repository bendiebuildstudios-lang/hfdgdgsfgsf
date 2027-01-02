package uk.bendiebuildstudios.partygames;

import com.google.gson.*;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.io.IOException;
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
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** Local-only parkour visuals and virtual health, with party race results synchronized by the host. */
public final class PartyFloorLava {
    private PartyFloorLava(){}
    private static final int LIGHT=15728880;
    private static final Identifier WHITE=Identifier.fromNamespaceAndPath("minecraft","textures/block/white_wool.png");
    private static final Path FILE=FabricLoader.getInstance().getConfigDir().resolve("partygames-floor-lava.json");
    private static final Gson GSON=new GsonBuilder().setPrettyPrinting().create();
    private static final Map<String,Arena> MAPS=new LinkedHashMap<>();
    private record Arena(String name,String scope,double ox,double y,double oz,int fx,int fz,int width,int length,long seed,int start,int finish,List<Integer> safe,LavaRules.Mode mode){
        Arena tiles(Collection<Integer> list,int start,int finish){return new Arena(name,scope,ox,y,oz,fx,fz,width,length,seed,start,finish,List.copyOf(list),mode);}
        Arena mode(LavaRules.Mode m){return new Arena(name,scope,ox,y,oz,fx,fz,width,length,seed,start,finish,safe,m);}
        Arena generated(long seed){var l=LavaRules.generate(width,length,seed);return new Arena(name,scope,ox,y,oz,fx,fz,width,length,seed,l.start(),l.finish(),l.safe(),mode);}
        double lx(double x,double z){return (x-ox)*fz-(z-oz)*fx;}
        double lz(double x,double z){return (x-ox)*fx+(z-oz)*fz;}
        int cell(double x,double z){return LavaRules.at(width,length,(int)Math.floor(lx(x,z)),(int)Math.floor(lz(x,z)));}
        boolean floor(double y){return LavaFloorGeometry.floorLevel(this.y,y);}
    }
    private record Invite(String actor,JsonObject data){}
    private record Box(float x,float y,float z,float w,float h,float d,int color){}
    private static boolean loaded,preview;
    private static int paint=0,lastPaintCell=-1;
    private static String selected="";
    private static Arena arena,maskArena;
    private static LavaFloorGeometry.Grid floorGrid;
    private static LavaFloorGeometry.Grid grid(Arena a){if(maskArena!=a||floorGrid==null){maskArena=a;floorGrid=new LavaFloorGeometry.Grid(a.ox,a.y,a.oz,a.fx,a.fz,a.width,a.length,new HashSet<>(a.safe));}return floorGrid;}
    private static LavaRules.Session game;
    private static Object world;
    private static long startAt,finishAt,lastReport,lastSnapshot,snapshotSequence,seenSnapshot;
    private static int reportSeq,previousHealth=20;
    private static String session="",hostId="",winner="",lastStatus="";
    private static boolean raceEnded,localAbsent;
    private static LavaRaceState race;
    private static final Map<String,LavaRaceState.Row> scoreboard=new LinkedHashMap<>();
    private static Invite invitation;
    private static String scope(){return PartyNightShowSetup.scope();}
    private static String key(String name){return scope()+"|"+name.toLowerCase(Locale.ROOT);}
    private static String worldTag(){return Integer.toHexString(scope().hashCode());}
    private static String own(){return PartyGamesRelayClient.playerId();}
    private static boolean shared(){return !session.isBlank();}
    private static boolean host(){return shared()&&hostId.equals(own())&&PartyGamesRelayClient.isHost();}
    private static boolean member(String id){return PartyGamesRelayClient.players().stream().anyMatch(p->p.id().equals(id));}
    private static boolean hostActor(String id){return PartyGamesRelayClient.players().stream().anyMatch(p->p.id().equals(id)&&p.host());}
    private static int say(FabricClientCommandSource s,String text,boolean good){if(s==null)notice((good?"§a":"§e")+text);else s.sendFeedback(Component.literal((good?"§a":"§e")+text));return good?1:0;}
    private static void notice(String text){var p=Minecraft.getInstance().player;if(p!=null)p.sendSystemMessage(Component.literal("§6[Floor Is Lava] §r"+text));}
    private static void sound(String name,float pitch,float volume){try{Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath("minecraft",name)),pitch,volume));}catch(RuntimeException ignored){}}
    private static boolean valid(Arena a){
        if(a==null||a.name==null||!a.name.matches("[a-zA-Z0-9_-]{1,40}")||a.scope==null||a.scope.length()>512||!Double.isFinite(a.ox)||!Double.isFinite(a.oz)||!Double.isFinite(a.y)||Math.abs(a.ox)>29_999_900||Math.abs(a.oz)>29_999_900||Math.abs(a.y)>2048||Math.abs(a.fx)+Math.abs(a.fz)!=1||!LavaRules.validSize(a.width,a.length)||a.safe==null||a.safe.size()>a.width*a.length||a.mode==null)return false;
        if(!LavaRules.valid(a.width,a.length,a.start)||!LavaRules.valid(a.width,a.length,a.finish)||!a.safe.contains(a.start)||!a.safe.contains(a.finish))return false;
        return a.safe.stream().allMatch(i->i!=null&&LavaRules.valid(a.width,a.length,i))&&new HashSet<>(a.safe).size()==a.safe.size();
    }
    private static void load(){
        if(loaded)return;loaded=true;
        try{if(Files.isRegularFile(FILE)&&Files.size(FILE)<2_000_000)try(var reader=Files.newBufferedReader(FILE)){
            var j=JsonParser.parseReader(reader).getAsJsonObject();
            if(j.has("selected"))selected=j.get("selected").getAsString();
            for(var e:j.getAsJsonArray("arenas")){try{Arena a=GSON.fromJson(e,Arena.class);if(valid(a)&&MAPS.size()<64)MAPS.put(a.scope+"|"+a.name.toLowerCase(Locale.ROOT),a);}catch(RuntimeException ignored){}}
        }}catch(Exception ignored){}
    }
    private static void save()throws IOException{
        Files.createDirectories(FILE.getParent());Path tmp=Files.createTempFile(FILE.getParent(),"floor-lava",".tmp");
        try{JsonObject j=new JsonObject();j.addProperty("selected",selected);j.add("arenas",GSON.toJsonTree(MAPS.values()));Files.writeString(tmp,GSON.toJson(j));
            try{Files.move(tmp,FILE,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}catch(AtomicMoveNotSupportedException ex){Files.move(tmp,FILE,StandardCopyOption.REPLACE_EXISTING);}
        }finally{Files.deleteIfExists(tmp);}
    }
    private static Arena current(){load();Arena a=MAPS.get(selected);if(a!=null&&a.scope.equals(scope()))return a;return MAPS.values().stream().filter(v->v.scope.equals(scope())).findFirst().orElse(null);}
    private static boolean commit(Arena next){
        if(!valid(next))return false;String k=key(next.name),oldSelection=selected;Arena old=MAPS.put(k,next);selected=k;
        try{save();return true;}catch(IOException ex){if(old==null)MAPS.remove(k);else MAPS.put(k,old);selected=oldSelection;return false;}
    }
    private static Arena capture(String name,int width,int length,long seed){
        var p=Minecraft.getInstance().player;if(p==null)return null;var d=p.getDirection();int fx=d.getStepX(),fz=d.getStepZ();
        if(Math.abs(fx)+Math.abs(fz)!=1)return null;
        var l=LavaRules.generate(width,length,seed);
        double x=p.blockPosition().getX()+.5-(width/2+.5)*fz-.5*fx,z=p.blockPosition().getZ()+.5+(width/2+.5)*fx-.5*fz;
        return new Arena(name,scope(),x,p.getY(),z,fx,fz,width,length,seed,l.start(),l.finish(),l.safe(),LavaRules.Mode.PARKOUR);
    }
    private static int create(String name,int w,int l,FabricClientCommandSource src){
        load();if(active())return say(src,"Stop the race before editing.",false);if(!name.matches("[a-zA-Z0-9_-]{1,40}")||!LavaRules.validSize(w,l))return say(src,"Use a short name, width 5–41, length 9–80 and at most 2400 floor tiles.",false);if(MAPS.containsKey(key(name)))return say(src,"That map already exists. Use /amap lava select "+name+".",false);if(MAPS.size()>=64)return say(src,"There are already 64 saved lava maps.",false);
        var a=capture(name,w,l,new Random().nextLong());if(a==null||!commit(a))return say(src,"Could not save the map. Stand on a real flat floor first.",false);
        paint=0;preview=true;return say(src,"Generated "+name+" ("+w+"×"+l+"). Stand at the cyan start, with the course ahead. Green = safe; orange = lava; gold = finish.",true);
    }
    private static int select(String name,FabricClientCommandSource src){
        load();if(active())return say(src,"Stop the race before switching maps.",false);var a=MAPS.get(key(name));if(a==null)return say(src,"Unknown lava map in this world.",false);
        String old=selected;selected=key(name);try{save();}catch(IOException e){selected=old;return say(src,"Could not save selection.",false);}preview=true;paint=0;return say(src,"Selected "+a.name,true);
    }
    private static int list(FabricClientCommandSource src){load();Arena selected=current();int count=0;for(var a:MAPS.values())if(a.scope.equals(scope())){count++;src.sendFeedback(Component.literal((selected!=null&&selected.name.equals(a.name)?"§a✓ ":"§e")+a.name+" §7"+a.width+"×"+a.length+" "+a.mode));}return count==0?say(src,"No saved lava maps here.",false):1;}
    private static int generate(long seed,FabricClientCommandSource src){Arena a=current();if(active()||a==null)return say(src,"Stop the race and select a saved map first.",false);if(!commit(a.generated(seed)))return say(src,"Map could not be saved.",false);paint=0;preview=true;return say(src,"Generated new route using seed "+seed+".",true);}
    private static int mode(LavaRules.Mode type,FabricClientCommandSource src){Arena a=current();if(active()||a==null)return say(src,"Stop the race and select a saved map first.",false);return commit(a.mode(type))?say(src,"Map mode: "+type,true):say(src,"Could not save mode.",false);}
    private static int editTile(int tile,String action,FabricClientCommandSource src){
        Arena a=current();if(active()||a==null)return say(src,"Stop the race and select a saved map first.",false);
        if(!LavaRules.valid(a.width,a.length,tile))return say(src,"Stand inside the map on the real floor (or enter local x/z).",false);
        var safe=new LinkedHashSet<>(a.safe);int start=a.start,finish=a.finish;
        switch(action){case "add"->safe.add(tile);case "remove"->{if(tile==start||tile==finish)return say(src,"Move the start or finish first.",false);safe.remove(tile);}case "start"->{safe.add(tile);start=tile;}case "finish"->{safe.add(tile);finish=tile;}}
        if(!commit(a.tiles(safe,start,finish)))return say(src,"Could not save map.",false);preview=true;return say(src,"Saved "+action+" at "+LavaRules.x(a.width,tile)+", "+LavaRules.z(a.width,tile)+".",true);
    }
    private static int feetCell(){Arena a=current();var p=Minecraft.getInstance().player;return a==null||p==null||!a.floor(p.getY())?-1:a.cell(p.getX(),p.getZ());}
    private static void paintTick(Minecraft mc){
        if(paint==0)return;Arena a=current();if(a==null||mc.player==null||mc.level==null||WorldGameExclusivity.active()){paint=0;return;}
        if(!mc.player.onGround()||!a.floor(mc.player.getY())){lastPaintCell=-1;return;}
        int n=a.cell(mc.player.getX(),mc.player.getZ());if(n<0||n==lastPaintCell)return;lastPaintCell=n;
        var safe=new LinkedHashSet<>(a.safe);boolean changed=paint>0?safe.add(n):n!=a.start&&n!=a.finish&&safe.remove(n);
        if(changed&&!commit(a.tiles(safe,a.start,a.finish))){paint=0;notice("Paint stopped: unable to save map.");}
    }
    private static int guide(FabricClientCommandSource src){return say(src,"Stand on an empty flat floor, face along the course. /amap lava create <name> [width length] generates it. /amap lava preview; /amap lava select <name>; /amap lava generate [seed]; /amap lava add/remove/start/finish or paint/erase (walk), done saves. /amap lava mode parkour|dragon|guardian. /lava party starts the party race, /lava solo practices. /lava bridge while looking at a nearby lava tile places a temporary safe hologram. No real blocks or server health change.",true);}
    public static LiteralArgumentBuilder<FabricClientCommandSource> setupCommands(){
        var root=ClientCommands.literal("lava").requires(c->PartyGamesClient.authorizedDeveloper()).executes(c->guide(c.getSource()));
        root.then(ClientCommands.literal("guide").executes(c->guide(c.getSource())));
        root.then(ClientCommands.literal("create").then(ClientCommands.argument("name",StringArgumentType.word())
            .executes(c->create(StringArgumentType.getString(c,"name"),13,35,c.getSource()))
            .then(ClientCommands.argument("width",IntegerArgumentType.integer(5,41)).then(ClientCommands.argument("length",IntegerArgumentType.integer(9,80)).executes(c->create(StringArgumentType.getString(c,"name"),IntegerArgumentType.getInteger(c,"width"),IntegerArgumentType.getInteger(c,"length"),c.getSource()))))));
        for(String alias:List.of("select","use","load"))root.then(ClientCommands.literal(alias).then(ClientCommands.argument("name",StringArgumentType.word()).suggests((c,b)->{load();return net.minecraft.commands.SharedSuggestionProvider.suggest(MAPS.values().stream().filter(a->a.scope.equals(scope())).map(Arena::name).toList(),b);}).executes(c->select(StringArgumentType.getString(c,"name"),c.getSource()))));
        root.then(ClientCommands.literal("list").executes(c->list(c.getSource())));
        root.then(ClientCommands.literal("generate").executes(c->generate(new Random().nextLong(),c.getSource())).then(ClientCommands.argument("seed",LongArgumentType.longArg()).executes(c->generate(LongArgumentType.getLong(c,"seed"),c.getSource()))));
        root.then(ClientCommands.literal("preview").executes(c->{if(active()||current()==null)return say(c.getSource(),"Stop the race and choose a map first.",false);preview=!preview;if(!preview)paint=0;return say(c.getSource(),"Preview "+(preview?"on":"off")+".",true);}));
        for(String a:List.of("add","remove","start","finish")){
            root.then(ClientCommands.literal(a).executes(c->editTile(feetCell(),a,c.getSource()))
                .then(ClientCommands.argument("x",IntegerArgumentType.integer(0,40)).then(ClientCommands.argument("z",IntegerArgumentType.integer(0,79)).executes(c->{var m=current();return editTile(m==null?-1:LavaRules.at(m.width,m.length,IntegerArgumentType.getInteger(c,"x"),IntegerArgumentType.getInteger(c,"z")),a,c.getSource());}))));
        }
        for(String a:List.of("paint","erase"))root.then(ClientCommands.literal(a).executes(c->{if(active()||current()==null)return say(c.getSource(),"Stop the race and select a map first.",false);paint=a.equals("paint")?1:-1;lastPaintCell=-1;preview=true;return say(c.getSource(),"Walk the real floor to "+(paint>0?"add safe tiles":"remove safe tiles")+". /amap lava done saves and stops painting.",true);}));
        root.then(ClientCommands.literal("done").executes(c->{paint=0;preview=false;return say(c.getSource(),"Map saved; editing finished.",true);}));
        root.then(ClientCommands.literal("save").executes(c->{try{load();save();paint=0;return say(c.getSource(),"Maps saved.",true);}catch(IOException e){return say(c.getSource(),"Could not save maps.",false);}}));
        var modes=ClientCommands.literal("mode");for(var m:LavaRules.Mode.values())modes.then(ClientCommands.literal(m.name().toLowerCase(Locale.ROOT)).executes(c->mode(m,c.getSource())));root.then(modes);
        root.then(ClientCommands.literal("test").executes(c->launch(false,null,c.getSource())));
        return root;
    }
    static void open(){SharedPartyGame.selectForOpen("lava");launch(PartyGamesRelayClient.isConnected(),null,null);}
    public static LiteralArgumentBuilder<FabricClientCommandSource> commands(String name){
        var root=ClientCommands.literal(name).executes(c->launch(PartyGamesRelayClient.isConnected(),null,c.getSource()));
        for(boolean party:new boolean[]{false,true}){
            var play=ClientCommands.literal(party?"party":"solo").executes(c->launch(party,null,c.getSource()));
            for(var m:LavaRules.Mode.values())play.then(ClientCommands.literal(m.name().toLowerCase(Locale.ROOT)).executes(c->launch(party,m,c.getSource())));
            root.then(play);
        }
        root.then(ClientCommands.literal("start").executes(c->launch(PartyGamesRelayClient.isConnected(),null,c.getSource())));
        root.then(ClientCommands.literal("join").executes(c->{if(invitation==null||!acceptInvite(invitation))return say(c.getSource(),"No joinable party round in this world.",false);return 1;}));
        root.then(ClientCommands.literal("stop").executes(c->{stop();return say(c.getSource(),"Lava game stopped.",true);}));
        root.then(ClientCommands.literal("leave").executes(c->{stop();return say(c.getSource(),"Left the lava game.",true);}));
        root.then(ClientCommands.literal("guide").executes(c->guide(c.getSource())));
        root.then(ClientCommands.literal("bridge").executes(c->bridge(c.getSource())));
        root.then(ClientCommands.literal("maps").executes(c->list(c.getSource())));
        root.then(ClientCommands.literal("map").then(ClientCommands.argument("name",StringArgumentType.word()).suggests((c,b)->{load();return net.minecraft.commands.SharedSuggestionProvider.suggest(MAPS.values().stream().filter(v->v.scope.equals(scope())).map(Arena::name).toList(),b);}).executes(c->select(StringArgumentType.getString(c,"name"),c.getSource()))));
        return root;
    }
    private static String startLocation(Arena a){
        double x=LavaRules.x(a.width,a.start)+.5,z=LavaRules.z(a.width,a.start)+.5;
        return Math.round(a.ox+x*a.fz+z*a.fx)+" "+Math.round(a.y)+" "+Math.round(a.oz-x*a.fx+z*a.fz);
    }
    private static boolean startArea(Arena a){
        var p=Minecraft.getInstance().player;if(p==null||!a.floor(p.getY())||!p.onGround())return false;
        int t=a.cell(p.getX(),p.getZ());return t>=0&&a.safe.contains(t)&&Math.abs(LavaRules.x(a.width,t)-LavaRules.x(a.width,a.start))<=3&&LavaRules.z(a.width,t)==LavaRules.z(a.width,a.start);
    }
    private static int launch(boolean party,LavaRules.Mode requested,FabricClientCommandSource src){
        if(active())return say(src,"Stop the current lava game first.",false);if(!WorldGameExclusivity.allowOther())return 0;
        var mc=Minecraft.getInstance();if(mc.level==null||mc.player==null)return say(src,"Enter a world first.",false);
        if(party&&(!PartyGamesRelayClient.isConnected()||!PartyGamesRelayClient.isHost()))return say(src,"Only the party host can start. Guests: /lava join.",false);
        Arena a=current();if(a==null)a=capture("Practice",13,35,new Random().nextLong());if(a==null)return say(src,"Stand on a flat floor first.",false);if(requested!=null)a=a.mode(requested);
        if(!LavaRules.reachable(a.width,a.length,a.safe,a.start,a.finish))return say(src,"This route can't be crossed using two-block jumps. Add safe tiles to connect start to finish.",false);
        if(!startArea(a))return say(src,"Stand in the cyan starting area first. /amap lava preview shows it.",false);
        var members=PartyGamesRelayClient.players().stream().map(PartyGamesRelayClient.Player::id).distinct().limit(64).toList();
        if(party&&(members.size()<2||!members.contains(own())))return say(src,"Invite at least one other modded party player, or use /lava solo.",false);
        long now=System.currentTimeMillis(),wall=now+(party?15000:3000);
        if(party){
            String id=UUID.randomUUID().toString();begin(a,wall,id,own(),members);race=new LavaRaceState(members,wall,now);
            JsonObject j=packet("start");JsonObject map=GSON.toJsonTree(a).getAsJsonObject();map.remove("scope");j.add("arena",map);j.addProperty("world",worldTag());j.addProperty("start",wall);j.add("roster",GSON.toJsonTree(members));PartyGamesRelayClient.sendLavaEvent(j,true);report();
            return say(src,"Party race starts in 15 seconds. Everyone must reach the cyan start. Virtual health reaches zero = eliminated.",true);
        }
        begin(a,wall,"","",List.of());return say(src,"Practice starts in 3 seconds. Land on safe stepping stones; if you touch lava, return to the last safe tile.",true);
    }
    private static void begin(Arena a,long wall,String id,String host,List<String> roster){
        var mc=Minecraft.getInstance();arena=a;world=mc.level;game=new LavaRules.Session(a.width,a.length,a.start,a.finish,a.safe,a.mode,!id.isBlank());
        preview=false;paint=0;startAt=wall;finishAt=0;session=id;hostId=host;winner="";raceEnded=false;localAbsent=false;lastStatus="";
        reportSeq=0;lastReport=lastSnapshot=snapshotSequence=seenSnapshot=0;previousHealth=20;race=null;scoreboard.clear();invitation=null;
        for(String p:roster)scoreboard.put(p,new LavaRaceState.Row(p,20,0,"waiting",0,System.currentTimeMillis()));
    }
    public static boolean active(){return game!=null;}
    public static boolean visible(){return active()||preview&&current()!=null;}
    private static JsonObject packet(String kind){JsonObject j=new JsonObject();j.addProperty("kind",kind);j.addProperty("session",session);return j;}
    public static void stop(){if(shared()){if(host()){PartyGamesRelayClient.sendLavaEvent(packet("stop"),true);}else if(!raceEnded){lastStatus="left";report();}}clear();}
    private static void clear(){LavaFloorMask.stop();game=null;arena=null;world=null;session=hostId=winner="";race=null;scoreboard.clear();preview=false;paint=0;raceEnded=false;invitation=null;}
    private static int bridge(FabricClientCommandSource src){
        if(!active()||raceEnded||System.currentTimeMillis()<startAt||localAbsent)return say(src,"Start a lava run first.",false);var p=Minecraft.getInstance().player;if(p==null)return 0;
        var hit=p.pick(5d,1f,false);
        if(!(hit instanceof BlockHitResult b)||b.getType()!=HitResult.Type.BLOCK)return say(src,"Look at a nearby floor tile.",false);
        var pos=b.getBlockPos();if(!arena.floor(pos.getY()+1))return say(src,"Look at the physical floor or one-block-raised platform inside the lava arena.",false);
        int n=arena.cell(pos.getX()+.5,pos.getZ()+.5),here=arena.cell(p.getX(),p.getZ());
        boolean ok=game.build(n,here,p.onGround()&&arena.floor(p.getY()));
        return say(src,ok?"Temporary safe hologram placed for 16s. Bridges remaining: "+game.remaining:"Stand on a safe tile and aim at lava within four blocks; limited bridges per race.",ok);
    }
    private static String status(){
        if(lastStatus.equals("left"))return "left";if(localAbsent||game.eliminated)return "eliminated";if(game.complete)return "finished";
        if(System.currentTimeMillis()<startAt)return startArea(arena)?"ready":"waiting";return "running";
    }
    private static void report(){
        if(!shared()||game==null||!PartyGamesRelayClient.isConnected()||raceEnded)return;
        long now=System.currentTimeMillis();String st=status();int hp=st.equals("eliminated")?0:game.health,progress=st.equals("finished")?100:game.progress();
        int seq=++reportSeq;lastReport=now;
        if(host()){if(race!=null)race.accept(own(),hp,progress,st,seq,now);}
        else{var j=packet("report");j.addProperty("health",hp);j.addProperty("progress",progress);j.addProperty("status",st);j.addProperty("sequence",seq);PartyGamesRelayClient.sendLavaEvent(j,false);}
    }
    private static void snapshot(boolean force){
        if(!host()||race==null)return;long now=System.currentTimeMillis();if(!force&&now-lastSnapshot<450)return;lastSnapshot=now;
        scoreboard.clear();scoreboard.putAll(race.rows);raceEnded=race.ended;winner=race.winner;
        var j=packet("snapshot");j.addProperty("sequence",++snapshotSequence);j.addProperty("ended",raceEnded);j.addProperty("winner",winner);j.add("rows",GSON.toJsonTree(scoreboard.values()));
        PartyGamesRelayClient.sendLavaEvent(j,true);if(raceEnded&&finishAt==0){finishAt=now;notice(winner.isBlank()?"Race finished: everyone eliminated.":"Winner: "+playerName(winner));sound("entity.player.levelup",1f,.7f);}
    }
    private static String playerName(String id){return PartyGamesRelayClient.players().stream().filter(v->v.id().equals(id)).map(PartyGamesRelayClient.Player::name).findFirst().orElse("Racer");}
    private static boolean acceptInvite(Invite offer){
        try{if(active()||!hostActor(offer.actor)||Minecraft.getInstance().level==null||Minecraft.getInstance().player==null||!offer.data.get("world").getAsString().equals(worldTag()))return false;
            long wall=offer.data.get("start").getAsLong(),now=System.currentTimeMillis();if(wall<=now||wall>now+30000)return false;
            String id=offer.data.get("session").getAsString();UUID.fromString(id);
            JsonObject raw=offer.data.getAsJsonObject("arena").deepCopy();raw.addProperty("scope",scope());Arena a=GSON.fromJson(raw,Arena.class);if(!valid(a)||!LavaRules.reachable(a.width,a.length,a.safe,a.start,a.finish))return false;
            var roster=new ArrayList<String>();for(var e:offer.data.getAsJsonArray("roster")){if(roster.size()>=64)return false;String p=e.getAsString();UUID.fromString(p);if(roster.contains(p))return false;roster.add(p);}
            if(!roster.contains(own())||!roster.contains(offer.actor)||WorldGameExclusivity.active())return false;
            begin(a,wall,id,offer.actor,roster);report();notice("Joined the shared race. Go to cyan start at "+startLocation(a)+" before countdown ends.");return true;
        }catch(RuntimeException ex){return false;}
    }
    public static void receive(String actor,JsonObject data){
        try{if(!PartyGamesRelayClient.isConnected()||!member(actor)||actor.equals(own())||data==null)return;
            String kind=data.get("kind").getAsString(),id=data.get("session").getAsString();UUID.fromString(id);
            if(kind.equals("start")){if(!hostActor(actor)||active())return;invitation=new Invite(actor,data.deepCopy());if(!acceptInvite(invitation))notice("Party lava announced. Go to the host's world, leave any other game, then /lava join before countdown ends.");return;}
            if(!active()||!id.equals(session))return;
            if(kind.equals("stop")&&actor.equals(hostId)&&hostActor(actor)){clear();notice("Host stopped the lava race.");return;}
            if(kind.equals("report")&&host()&&race!=null){
                boolean first=race.ended;boolean accepted=race.accept(actor,data.get("health").getAsInt(),data.get("progress").getAsInt(),data.get("status").getAsString(),data.get("sequence").getAsInt(),System.currentTimeMillis());
                if(accepted&&race.ended&&!first)snapshot(true);return;
            }
            if(kind.equals("snapshot")&&!host()&&actor.equals(hostId)&&hostActor(actor)){
                long seq=data.get("sequence").getAsLong();if(seq<=seenSnapshot)return;
                var rows=new LinkedHashMap<String,LavaRaceState.Row>();for(var e:data.getAsJsonArray("rows")){
                    if(rows.size()>=64)return;var r=GSON.fromJson(e,LavaRaceState.Row.class);
                    if(r==null||!scoreboard.containsKey(r.id())||r.health()<0||r.health()>20||r.progress()<0||r.progress()>100||!Set.of("waiting","ready","running","eliminated","finished","left").contains(r.status())||rows.put(r.id(),r)!=null)return;
                }
                if(rows.size()!=scoreboard.size())return;String win=data.get("winner").getAsString();boolean ended=data.get("ended").getAsBoolean();if(!win.isBlank()&&!rows.containsKey(win))return;
                seenSnapshot=seq;scoreboard.clear();scoreboard.putAll(rows);
                var me=rows.get(own());if(me.status().equals("eliminated")&&!game.eliminated){game.eliminated=true;game.health=0;}
                raceEnded=ended;winner=win;if(raceEnded&&finishAt==0){finishAt=System.currentTimeMillis();notice(winner.isBlank()?"Race finished: everyone eliminated.":"Winner: "+playerName(winner));sound("entity.player.levelup",1f,.7f);}
            }
        }catch(RuntimeException ignored){}
    }
    public static void tick(Minecraft mc){
        LavaFloorMask.tick();
        if(!active()){
            paintTick(mc);if(preview&&(mc.level==null||current()==null))preview=false;
            Arena shown=preview&&paint==0?current():null;
            if(shown!=null&&mc.level!=null)LavaFloorMask.sync(mc.level,grid(shown),false);else LavaFloorMask.stop();
            return;
        }
        long now=System.currentTimeMillis();if(mc.level!=world||mc.player==null||shared()&&(!PartyGamesRelayClient.isConnected()||!hostActor(hostId))){clear();return;}
        if(mc.level!=null)LavaFloorMask.sync(mc.level,grid(arena),true);
        if(raceEnded)return;
        String before=status();
        if(now>=startAt&&!localAbsent){
            if(game.ticks==0&&!startArea(arena)){localAbsent=true;game.eliminated=true;game.health=0;notice("Missed the starting area. Eliminated from this run.");}
            else if(!game.complete&&!game.eliminated){
                var p=mc.player;double x=arena.lx(p.getX(),p.getZ()),z=arena.lz(p.getX(),p.getZ());
                boolean floor=arena.floor(p.getY()),contact=LavaFloorGeometry.contact(arena.y,p.getY(),p.onGround());
                game.tick(x,z,arena.cell(p.getX(),p.getZ()),contact,floor);
                if(game.health<previousHealth)sound("entity.player.hurt",.85f,.55f);previousHealth=game.health;
                if(game.complete&&!shared()&&finishAt==0){finishAt=now;notice("Course complete! Time "+time(now-startAt)+"; falls "+game.falls+".");sound("entity.player.levelup",1f,.8f);}
            }
        }
        String after=status();if(shared()&&(now-lastReport>=450||!after.equals(before)||!after.equals(lastStatus))){if(after.equals("eliminated")&&!lastStatus.equals("eliminated"))notice("Eliminated — your virtual health is empty. Watch the party scoreboard.");report();lastStatus=after;}
        if(host()&&race!=null){var roster=new HashSet<String>();PartyGamesRelayClient.players().forEach(p->roster.add(p.id()));race.tick(now,roster);snapshot(race.ended);}
    }
    private static String time(long ms){long s=Math.max(0,ms/1000);return (s/60)+":"+String.format(Locale.ROOT,"%02d",s%60);}
    public static void hud(GuiGraphicsExtractor g){
        if(game==null||arena==null)return;var mc=Minecraft.getInstance();if(mc.player==null)return;int w=g.guiWidth(),h=g.guiHeight(),cx=w/2;long now=System.currentTimeMillis();
        g.fill(0,0,w,39,0xe3241421);g.centeredText(mc.font,Component.literal("FLOOR IS LAVA • "+arena.mode+(shared()?" • PARTY RACE":" • PRACTICE")),cx,4,0xffffa342);
        g.centeredText(mc.font,Component.literal("VIRTUAL HEALTH "+game.health+"/20    "+time((finishAt>0?finishAt:now)-startAt)+"    "+game.progress()+"%    BRIDGES "+game.remaining),cx,17,0xfffef5e8);
        int bw=Math.min(142,w/2);g.fill(cx-bw/2,30,cx+bw/2,35,0xff4f1420);g.fill(cx-bw/2,30,cx-bw/2+bw*game.health/20,35,0xffff4545);
        String main="",sub="";int color=0xffffb84a;
        if(raceEnded){main=winner.equals(own())?"YOU WIN!":winner.isBlank()?"RACE OVER":"WINNER: "+playerName(winner);sub="/lava stop to leave";color=0xffffd45c;}
        else if(now<startAt){main="STARTING IN "+Math.max(1,(startAt-now+999)/1000);sub=startArea(arena)?"Ready — stay in the cyan start!":"Go to cyan start: "+startLocation(arena);}
        else if(game.eliminated||localAbsent){main="ELIMINATED";sub=shared()?"Waiting for the party results. /lava stop to leave":"/lava stop to leave";}
        else if(game.complete){main="COURSE COMPLETE!";sub=shared()?"Awaiting host result":"Time "+time(finishAt-startAt)+" • Falls "+game.falls;}
        else if(game.recovering){main="RETURN TO THE CYAN CHECKPOINT";sub="Step back onto your last safe tile to recover.";}
        else if(game.pulseWarning()){main="GUARDIAN PULSE!";sub="Keep moving!";}
        if(!main.isEmpty()){g.fill(Math.max(4,cx-145),h/2-24,Math.min(w-4,cx+145),h/2+17,0xdc29162b);g.centeredText(mc.font,Component.literal(main),cx,h/2-20,color);g.centeredText(mc.font,Component.literal(mc.font.plainSubstrByWidth(sub,w-12)),cx,h/2-6,0xfffef4df);}
        if(shared()){int y=44;var rows=new ArrayList<>(scoreboard.values());rows.sort(Comparator.comparingInt(LavaRaceState.Row::progress).reversed());for(var r:rows.stream().limit(8).toList()){
            String name=playerName(r.id()),line=name+"  "+r.health()+"♥ "+r.progress()+"% "+r.status().toUpperCase(Locale.ROOT);int max=Math.min(w/2,185);g.fill(w-max-5,y-1,w-2,y+10,0x9b241425);g.text(mc.font,Component.literal(mc.font.plainSubstrByWidth(line,max-4)),w-max,y,LavaRaceState.terminal(r.status())?0xffd8a3a8:0xfff5e6cf);y+=12;
        }}
        if(!raceEnded&&!game.complete&&!game.eliminated)g.centeredText(mc.font,Component.literal("JUMP GREEN TILES • /lava bridge • /lava stop"),cx,h-11,0xfff6eee1);
    }
    private static void add(List<Box> b,double x,double y,double z,double w,double h,double d,int color){if(w>0&&h>0&&d>0)b.add(new Box((float)x,(float)y,(float)z,(float)w,(float)h,(float)d,color));}
    private static void centered(List<Box> b,double x,double y,double z,double w,double h,double d,int c){add(b,x-w/2,y-h/2,z-d/2,w,h,d,c);}
    static void extractDragon(net.minecraft.client.renderer.state.level.LevelRenderState state){
        var p=Minecraft.getInstance().player;
        if(!active()||arena==null||p==null||raceEnded||game.mode!=LavaRules.Mode.DRAGON||!game.hazardVisible()){LavaDragonVisual.clear();return;}
        double x=arena.ox+game.hazardX*arena.fz+game.hazardZ*arena.fx,z=arena.oz-game.hazardX*arena.fx+game.hazardZ*arena.fz;
        LavaDragonVisual.extract(state,game,x,arena.y+2.2+Math.sin(System.currentTimeMillis()*.003)*.27,z,p.getX(),p.getZ());
    }
    public static void render(LevelRenderContext ctx,PoseStack stack){
        Arena a=active()?arena:preview?current():null;if(a==null)return;var p=Minecraft.getInstance().player;if(p==null)return;
        double px=a.lx(p.getX(),p.getZ()),pz=a.lz(p.getX(),p.getZ());if(Math.abs(px-a.width*.5)>110||Math.abs(pz-a.length*.5)>110||Math.abs(p.getY()-a.y)>80)return;
        Set<Integer> safe=active()?game.permanent:new HashSet<>(a.safe);long now=System.currentTimeMillis();double phase=now*.003;
        boolean lowered=LavaFloorMask.lowered(Minecraft.getInstance().level,grid(a));
        List<Box> floor=new ArrayList<>();
        // Local colored floor tiles use the same world render path as the existing map holograms.
        for(int z=0;z<a.length;z++)for(int x=0;x<a.width;x++){
            if(Math.abs(px-x)>40||Math.abs(pz-z)>40)continue;int cell=LavaRules.tile(a.width,x,z);
            boolean bridge=active()&&game.isBridge(cell),ok=safe.contains(cell)||bridge;
            int base=ok?0xd522a35b:0xe0d7420c,inner=ok?0xe24fda74:0xeaff7518;
            if(bridge){base=0xdb7d3bc2;inner=0xecc583ff;}if(cell==a.finish){base=0xe2bd8118;inner=0xf0ffe26e;}
            boolean checkpoint=active()&&game.recovering&&game.checkpoint==cell;
            if(cell==a.start||checkpoint||(!active()||now<startAt)&&safe.contains(cell)&&z==LavaRules.z(a.width,a.start)&&Math.abs(x-LavaRules.x(a.width,a.start))<=3){base=0xe12795ad;inner=0xf06ffaff;}
            if(!ok){int glow=(int)(24+18*Math.sin(phase+x*.58+z*.35));inner=(0xe8<<24)|(255<<16)|((80+glow)<<8)|16;}
            double level=LavaFloorGeometry.visualOffset(ok,lowered);
            add(floor,x+.012,level+.018,z+.012,.976,.009,.976,base);
            add(floor,x+.075,level+.031,z+.075,.85,.006,.85,inner);
            if(!ok){double off=.18+.14*Math.sin(phase*.8+x*.7+z);add(floor,x+.12,level+.042,z+off,.68,.004,.065,0xeaffcf52);}
        }
        stack.pushPose();stack.translate(a.ox,a.y,a.oz);stack.mulPose(Axis.YP.rotationDegrees((float)Math.toDegrees(Math.atan2(a.fx,a.fz))));
        ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entityTranslucent(WHITE),(pose,out)->{for(Box b:floor)top(out,pose,b);});
        if(active()&&game.hazardVisible()&&!raceEnded&&game.mode!=LavaRules.Mode.DRAGON){
            List<Box> mob=new ArrayList<>();hazard(mob,game,phase,px,pz);
            ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entitySolid(WHITE),(pose,out)->{for(Box b:mob)box(out,pose,b);});
        }
        if(active()&&!raceEnded&&(game.recovering||now<startAt)){
            int cell=game.recovering?game.checkpoint:a.start;double x=LavaRules.x(a.width,cell)+.5,z=LavaRules.z(a.width,cell)+.5;
            List<Box> beacon=new ArrayList<>();centered(beacon,x,1.02,z,.20,2.0,.20,0xaa38ffff);
            ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entityTranslucent(WHITE),(pose,out)->{for(Box b:beacon)box(out,pose,b);});
        }
        stack.popPose();
    }
    private static void hazard(List<Box> b,LavaRules.Session r,double phase,double playerX,double playerZ){
        double x=r.hazardX,z=r.hazardZ,y=r.mode==LavaRules.Mode.DRAGON?2.2+Math.sin(phase)*.27:1.5+Math.sin(phase)*.15;
        if(r.mode==LavaRules.Mode.DRAGON){
            centered(b,x,y,z,1.35,.85,2.0,0xff30233f);centered(b,x,y+.12,z+.99,.95,.72,.88,0xff242035);
            centered(b,x,y-.06,z+1.52,.65,.35,.7,0xff3a2a4b);for(int side:new int[]{-1,1}){
                centered(b,x+side*.32,y+.20,z+1.44,.24,.12,.13,0xffff6dff);
                centered(b,x+side*.78,y+.22,z-.22,.45,.17,1.5,0xff614182);
                double flap=Math.sin(phase*2.0)*.28;centered(b,x+side*1.57,y+.34+flap,z-.40,1.25,.16,1.28,0xff3d2d5e);
                centered(b,x+side*2.2,y+.34+flap,z-.6,.6,.13,.78,0xff7952a5);
            }
            for(int i=1;i<=3;i++)centered(b,x+Math.sin(phase+i)*.18*i,y-.04-i*.07,z-.85-i*.6,1.0-i*.2,.46-i*.085,.68,0xff30233f);
        }else{
            int body=r.pulseWarning()?0xffed9e31:0xff4bafa3;centered(b,x,y,z,1.3,1.25,1.3,body);centered(b,x,y+.1,z+.66,.72,.70,.15,0xffd6f0cf);centered(b,x,y+.1,z+.77,.30,.32,.10,r.pulseActive()?0xffff3f3f:0xff262043);
            for(int side:new int[]{-1,1}){centered(b,x+side*.88,y+.15,z,.42,.17,.22,0xffebaa5b);centered(b,x,y+.17,z+side*.88,.20,.18,.35,0xffebaa5b);}centered(b,x,y+.82,z,.22,.39,.22,0xffebaa5b);
            if(r.pulseWarning()||r.pulseActive()){int c=r.pulseActive()?0xfff63a21:0xfff7c137;for(int i=0;i<24;i++){double a=i*Math.PI/12;centered(b,x+Math.cos(a)*3.25,.09,z+Math.sin(a)*3.25,.26,.10,.26,c);}
                if(r.pulseActive())for(int i=1;i<13;i++){double p=i/13d;centered(b,x+(playerX-x)*p,y+(1-y)*p,z+(playerZ-z)*p,.11,.11,.11,0xffffdc52);}
            }
        }
    }
    private static void top(VertexConsumer o,PoseStack.Pose p,Box b){float X=b.x+b.w,Y=b.y+b.h,Z=b.z+b.d;face(o,p,b.x,Y,Z,X,Y,Z,X,Y,b.z,b.x,Y,b.z,0,1,0,b.color);}
    private static void box(VertexConsumer o,PoseStack.Pose p,Box b){float x=b.x,y=b.y,z=b.z,X=x+b.w,Y=y+b.h,Z=z+b.d;int c=b.color;
        face(o,p,x,y,Z,X,y,Z,X,Y,Z,x,Y,Z,0,0,1,c);face(o,p,X,y,z,x,y,z,x,Y,z,X,Y,z,0,0,-1,c);
        face(o,p,x,y,z,x,y,Z,x,Y,Z,x,Y,z,-1,0,0,c);face(o,p,X,y,Z,X,y,z,X,Y,z,X,Y,Z,1,0,0,c);top(o,p,b);
        face(o,p,x,y,z,X,y,z,X,y,Z,x,y,Z,0,-1,0,c);
    }
    private static void face(VertexConsumer o,PoseStack.Pose p,float x,float y,float z,float a,float b,float c,float d,float e,float f,float g,float h,float i,float nx,float ny,float nz,int color){
        vertex(o,p,x,y,z,0,1,nx,ny,nz,color);vertex(o,p,a,b,c,1,1,nx,ny,nz,color);vertex(o,p,d,e,f,1,0,nx,ny,nz,color);vertex(o,p,g,h,i,0,0,nx,ny,nz,color);
    }
    private static void vertex(VertexConsumer o,PoseStack.Pose p,float x,float y,float z,float u,float v,float nx,float ny,float nz,int c){o.addVertex(p,x,y,z).setColor(c).setUv(u,v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LIGHT).setNormal(p,nx,ny,nz);}
}
