package uk.bendiebuildstudios.partygames;

import com.google.gson.*;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import org.lwjgl.glfw.GLFW;

/** Four input lanes and nine pitches; local practice consumes gameplay inputs only during a round. */
public final class PartyRhythm {
    private static final String MOD="partygames";
    static final String[] HIT_KEYS={"D","F","J","K"};
    private static final int[] GLFW_KEYS={GLFW.GLFW_KEY_D,GLFW.GLFW_KEY_F,GLFW.GLFW_KEY_J,GLFW.GLFW_KEY_K};
    private static final int[] SEMITONES={1,3,5,6,8,10,11,13,15};
    private static final int[] COLORS={0xffdd535a,0xffe7c54d,0xff41c9be,0xff916de3};
    private static long leadMs=2700L;
    private static RhythmEngine engine;
    private static Object world;
    private static long startNano,completeAt,partyStartWall,lastPublish;
    private static int keyMask,offsetMs;
    private static boolean hidden,localNotes,backingEnabled,audioStarted,partyResultSent;
    private static final RhythmKeyInput INPUT=new RhythmKeyInput(), MOUSE_INPUT=new RhythmKeyInput();
    private static String selectedSong="jingle_bells";
    private static final java.nio.file.Path CHART_DIR=net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("partygames-rhythm");
    private static final List<String> BUILTIN=List.of("twinkle","jingle_bells");
    private static String soundtrack="",session="",sessionHost="",sessionPeer="";
    private static SimpleSoundInstance backing;
    private static Invite invitation,accepted;
    private static Outgoing outgoing;
    private static final Map<String,Result> SCORES=new LinkedHashMap<>();
    private record Selection(RhythmEngine.Chart chart,String audio){}
    private record Invite(String session,String host,Selection selection,long expiry){}
    private record Outgoing(String session,String target,Selection selection,long expiry){}
    record Song(String id,String title){}
    private record Result(int score,double accuracy,int combo,boolean done){}
    private PartyRhythm(){}
    static boolean localNotes(){return playing()?localNotes:localNotes&&!PartyRhythmKeyboard.ready(Minecraft.getInstance());}
    static void toggleLocalNotes(){if(!playing()){if(PartyRhythmKeyboard.ready(Minecraft.getInstance())){localNotes=false;notice("Equipped instrument takes priority. Unequip it for local practice.");}else localNotes=!localNotes;}}
    static boolean registerKeyboard(){if(playing())return false;boolean ok=PartyRhythmKeyboard.bind(Minecraft.getInstance(),true);notice(ok?"Instrument registered from your equipped piano or harmonica. Keep the keyboard layout active and look at clear air during the game.":"Equip the server piano or wear your harmonica before registering.");return ok;}
    static boolean instrumentReady(){return PartyRhythmKeyboard.ready(Minecraft.getInstance());}
    static boolean keyboardReady(){return localNotes||instrumentReady();}
    static boolean enableLocalPractice(){if(playing()||instrumentReady())return false;localNotes=true;notice("Local practice enabled. No live instrument actions will be sent.");return true;}
    private static boolean requireKeyboard(){return requireKeyboard(true);}
    private static boolean requireKeyboard(boolean prompt){
        if(instrumentReady()){localNotes=false;return true;}
        if(localNotes)return true;
        notice("Equip your server piano in either hand or harmonica on your head. Or choose PLAY LOCALLY (practice).");
        var mc=Minecraft.getInstance();
        if(prompt&&!(mc.gui.screen() instanceof PartyRhythmScreen))
            mc.execute(()->mc.gui.setScreen(new PartyRhythmScreen()));
        return false;
    }
    static boolean backingEnabled(){return backingEnabled;}
    static void toggleBacking(){backingEnabled=!backingEnabled;}
    static String selectedSong(){return selectedSong;}
    static String selectedTitle(){return songs().stream().filter(s->s.id().equals(selectedSong)).map(Song::title).findFirst().orElse("Scale Drill");}
    static void chooseOpponent(RhythmEngine.Difficulty d){Minecraft.getInstance().execute(()->Minecraft.getInstance().gui.setScreen(new PartyRhythmScreen(d,true)));}
    static void nextSong(int direction){var all=songs();if(all.isEmpty())return;int i=0;for(int n=0;n<all.size();n++)if(all.get(n).id().equals(selectedSong))i=n;selectedSong=all.get(Math.floorMod(i+direction,all.size())).id();}
    public static boolean active(){return engine!=null;}
    public static boolean playing(){return engine!=null&&completeAt==0;}
    public static boolean toggleVisibility(){if(engine==null)return false;hidden=!hidden;return true;}
    public static void open(){if(!WorldGameExclusivity.allowOther())return;SharedPartyGame.selectForOpen("rhythm");Minecraft.getInstance().execute(()->{if(engine!=null&&completeAt>0)stop(false);songScanUntil=0;Minecraft.getInstance().gui.setScreen(new PartyRhythmScreen());});}
    static int feedback(FabricClientCommandSource source,String value,boolean ok){
        source.sendFeedback(Component.literal((ok?"§a":"§e")+value));return ok?1:0;
    }
    private static void notice(String value){var p=Minecraft.getInstance().player;if(p!=null)p.sendSystemMessage(Component.literal("§d[Keyboard Warrior] §r"+value));}
    public static LiteralArgumentBuilder<FabricClientCommandSource> commands(String commandName){
        var root=ClientCommands.literal(commandName).executes(c->{open();return 1;});
        root.then(ClientCommands.literal("open").executes(c->{open();return 1;}));
        for(boolean shared:new boolean[]{false,true}){
            var start=ClientCommands.literal(shared?"party":"start").executes(c->launch(RhythmEngine.Difficulty.NORMAL,shared)?1:0);
            for(var d:RhythmEngine.Difficulty.values())start.then(ClientCommands.literal(d.name().toLowerCase(Locale.ROOT)).executes(c->launch(d,shared)?1:0));
            if(shared)start.then(ClientCommands.argument("player",com.mojang.brigadier.arguments.StringArgumentType.word()).suggests((c,b)->net.minecraft.commands.SharedSuggestionProvider.suggest(opponents().stream().map(p->p.name()).toList(),b)).executes(c->invitePlayer(com.mojang.brigadier.arguments.StringArgumentType.getString(c,"player"),RhythmEngine.Difficulty.NORMAL)?1:0).then(ClientCommands.argument("level",com.mojang.brigadier.arguments.StringArgumentType.word()).suggests((c,b)->net.minecraft.commands.SharedSuggestionProvider.suggest(List.of("easy","normal","hard"),b)).executes(c->{try{return invitePlayer(com.mojang.brigadier.arguments.StringArgumentType.getString(c,"player"),RhythmEngine.Difficulty.parse(com.mojang.brigadier.arguments.StringArgumentType.getString(c,"level")))?1:0;}catch(IllegalArgumentException e){return feedback(c.getSource(),"Choose easy, normal or hard.",false);}})));
            root.then(start);
        }
        root.then(ClientCommands.literal("join").executes(c->joinInvite()?1:0));
        root.then(ClientCommands.literal("decline").executes(c->{cancelPending();return 1;}));
        root.then(ClientCommands.literal("stop").executes(c->{stop(true);return 1;})).then(ClientCommands.literal("leave").executes(c->{stop(true);return 1;}));
        root.then(ClientCommands.literal("hide").executes(c->{return toggleVisibility()?1:0;}));
        root.then(ClientCommands.literal("keyboard").executes(c->registerKeyboard()?1:0));
        root.then(ClientCommands.literal("localnotes").then(ClientCommands.literal("on").executes(c->{if(playing())return feedback(c.getSource(),"Stop the game first.",false);localNotes=true;return feedback(c.getSource(),"Practice piano enabled.",true);})).then(ClientCommands.literal("off").executes(c->{if(playing())return feedback(c.getSource(),"Stop the game first.",false);localNotes=false;return feedback(c.getSource(),"Server keyboard mode: no extra local piano sounds.",true);})));
        root.then(ClientCommands.literal("backing").then(ClientCommands.literal("on").executes(c->{if(playing())return feedback(c.getSource(),"Stop the game first.",false);backingEnabled=true;localNotes=true;return feedback(c.getSource(),"Optional backing enabled for local practice only.",true);})).then(ClientCommands.literal("off").executes(c->{backingEnabled=false;return feedback(c.getSource(),"Silent charts enabled.",true);})));
        root.then(ClientCommands.literal("songs").executes(c->{songScanUntil=0;var all=songs();for(int i=0;i<all.size();i+=5){var chunk=all.subList(i,Math.min(i+5,all.size()));feedback(c.getSource(),chunk.stream().map(song->song.id()+" = "+song.title()).reduce((a,b)->a+"; "+b).orElse("Scale Drill"),true);}return 1;}));
        root.then(ClientCommands.literal("song").then(ClientCommands.argument("name",com.mojang.brigadier.arguments.StringArgumentType.word()).suggests((c,b)->net.minecraft.commands.SharedSuggestionProvider.suggest(songs().stream().map(Song::id).toList(),b)).executes(c->{String name=com.mojang.brigadier.arguments.StringArgumentType.getString(c,"name");if(songs().stream().noneMatch(song->song.id().equals(name)))return feedback(c.getSource(),"Unknown song. /keyboardwarrior songs",false);selectedSong=name;return feedback(c.getSource(),"Selected "+selectedTitle()+".",true);})));
        root.then(ClientCommands.literal("chartfolder").requires(c->PartyGamesClient.authorizedDeveloper()).executes(c->{try{java.nio.file.Files.createDirectories(CHART_DIR);var example=CHART_DIR.resolve("example.json.template");if(!java.nio.file.Files.exists(example))java.nio.file.Files.writeString(example,"{\"id\":\"my_song\",\"title\":\"My Song\",\"bpm\":120,\"durationMs\":6000,\"charts\":{\"normal\":[{\"ms\":2000,\"lane\":0},{\"ms\":2500,\"lane\":1}]}}");}catch(Exception ignored){}return feedback(c.getSource(),"Put your exact chart JSON files in config/partygames-rhythm (example.json.template included). Legacy lane 0–8 is the pitch slot; optional slot/high specifies register. Four input lanes are assigned automatically; ms from start. Use /keyboardwarrior songs to list.",true);}));
        root.then(ClientCommands.literal("instrumentstatus").executes(c->feedback(c.getSource(),PartyRhythmKeyboard.status(Minecraft.getInstance()),true)));
        root.then(ClientCommands.literal("lead").then(ClientCommands.argument("ms",IntegerArgumentType.integer(1500,4500)).executes(c->{leadMs=IntegerArgumentType.getInteger(c,"ms");return feedback(c.getSource(),"Note preview lead: "+leadMs+"ms.",true);})));
        root.then(ClientCommands.literal("offset").then(ClientCommands.argument("ms",IntegerArgumentType.integer(-250,250)).executes(c->{offsetMs=IntegerArgumentType.getInteger(c,"ms");return feedback(c.getSource(),"Input timing offset "+offsetMs+"ms.",true);})));
        return root;
    }
    private static JsonObject readChart(String id) throws Exception {
        if(id==null||!id.matches("[a-z0-9_-]{1,40}"))throw new IllegalArgumentException("Invalid chart id");
        var path=CHART_DIR.resolve(id+".json");
        if(java.nio.file.Files.isRegularFile(path,java.nio.file.LinkOption.NOFOLLOW_LINKS)){
            if(java.nio.file.Files.size(path)>262144)throw new IllegalArgumentException("Chart too large");
            return JsonParser.parseString(java.nio.file.Files.readString(path)).getAsJsonObject();
        }
        var resource=Minecraft.getInstance().getResourceManager().getResource(Identifier.fromNamespaceAndPath(MOD,"rhythm/"+id+".json"));
        if(resource.isEmpty())throw new IllegalArgumentException("Missing chart");
        try(var in=resource.get().open()){
            byte[] bytes=in.readNBytes(262145);if(bytes.length>262144)throw new IllegalArgumentException("Chart too large");
            return JsonParser.parseString(new String(bytes,StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }
    private static List<Song> songCache=List.of();private static long songScanUntil;
    static List<Song> songs(){
        long now=System.currentTimeMillis();if(now<songScanUntil&&!songCache.isEmpty())return songCache;
        Set<String> ids=new LinkedHashSet<>(BUILTIN);
        try{var catalog=Minecraft.getInstance().getResourceManager().getResource(Identifier.fromNamespaceAndPath(MOD,"rhythm/catalog.json"));if(catalog.isPresent())try(var in=catalog.get().open()){byte[] bytes=in.readNBytes(16385);if(bytes.length<=16384)for(JsonElement e:JsonParser.parseString(new String(bytes,StandardCharsets.UTF_8)).getAsJsonArray()){String id=e.getAsString();if(id.matches("[a-z0-9_-]{1,40}")&&ids.size()<96)if(!id.equals("starter"))ids.add(id);}}}catch(Exception ignored){}
        try(var list=java.nio.file.Files.list(CHART_DIR)){
            list.limit(96).filter(p->java.nio.file.Files.isRegularFile(p,java.nio.file.LinkOption.NOFOLLOW_LINKS)).map(p->p.getFileName().toString()).filter(n->n.matches("[a-z0-9_-]{1,40}\\.json")).map(n->n.substring(0,n.length()-5)).sorted().forEach(ids::add);
        }catch(Exception ignored){}
        ids.remove("starter"); // Neon Steps is no longer offered, even from an old catalog.
        var out=new ArrayList<Song>();
        for(String id:ids)try{JsonObject chart=readChart(id);String title=chart.get("title").getAsString();if(!title.isBlank()&&title.length()<=80)out.add(new Song(id,title+(chart.has("arrangement")?" (approx.)":"")));}catch(Exception ignored){}
        if(out.isEmpty())out.add(new Song("scale_drill","Scale Drill"));
        if(out.stream().noneMatch(song->song.id().equals(selectedSong)))selectedSong=out.getFirst().id();
        songScanUntil=now+10000;return songCache=List.copyOf(out);
    }
    private static Selection load(String id,RhythmEngine.Difficulty difficulty){
        if("starter".equals(id))throw new IllegalArgumentException("That chart is no longer available.");
        if(!"scale_drill".equals(id))try{
            JsonObject j=readChart(id);String chartId=j.get("id").getAsString(),title=j.get("title").getAsString();
            String audio=j.has("audio")&&!j.get("audio").isJsonNull()?j.get("audio").getAsString():"";
            if(!audio.isBlank()&&!audio.matches("events/rhythm_[a-z0-9_]{1,40}"))throw new IllegalArgumentException("Audio id");
            var charts=j.getAsJsonObject("charts");String key=difficulty.name().toLowerCase(Locale.ROOT);
            var array=charts.has(key)?charts.getAsJsonArray(key):charts.has("normal")?charts.getAsJsonArray("normal"):charts.entrySet().iterator().next().getValue().getAsJsonArray();
            ArrayList<RhythmEngine.Note> notes=new ArrayList<>();
            for(var element:array){
                if(notes.size()>=5000)throw new IllegalArgumentException("Too many notes");
                JsonObject n=element.getAsJsonObject();long ms=n.get("ms").getAsLong();int slot=n.has("slot")?n.get("slot").getAsInt():n.get("lane").getAsInt();boolean high=n.has("high")&&n.get("high").getAsBoolean();
                if(slot<0||slot>8)throw new IllegalArgumentException("Invalid pitch");
                // This server instrument is monophonic. Keep one supplied pitch per simultaneous/too-close timestamp.
                if(!notes.isEmpty()&&ms-notes.get(notes.size()-1).ms()<35)continue;
                notes.add(new RhythmEngine.Note(ms,hitLane(slot),slot,high));
            }
            var chart=new RhythmEngine.Chart(chartId,title,j.get("bpm").getAsInt(),j.get("durationMs").getAsLong(),difficulty,notes);
            return new Selection(chart,audio);
        }catch(Exception e){throw new IllegalArgumentException("Chart could not load: "+id,e);}
        // Always-available elementary G scale drill, not a song.
        ArrayList<RhythmEngine.Note> notes=new ArrayList<>();long gap=switch(difficulty){case EASY->750;case NORMAL->600;case HARD->400;};
        for(int i=0;i<32;i++){int step=i%16,lane=step<=8?step:16-step;notes.add(new RhythmEngine.Note(1500+i*gap,hitLane(lane),lane,false));}
        return new Selection(new RhythmEngine.Chart("scale_drill","Scale Drill",100,1500+32*gap+1500,difficulty,notes),"");
    }
    private static int hitLane(int slot){return slot*4/9;}
    private static JsonObject encode(Selection selection){
        var c=selection.chart();var j=new JsonObject();j.addProperty("id",c.id());j.addProperty("title",c.title());j.addProperty("bpm",c.bpm());j.addProperty("duration",c.durationMs());j.addProperty("difficulty",c.difficulty().name());
        j.addProperty("version",2);StringJoiner packed=new StringJoiner(",");for(var note:c.notes())packed.add(Long.toString(note.ms()*18+note.slot()*2+(note.high()?1:0),36));j.addProperty("notes",packed.toString());return j;
    }
    private static Selection decode(JsonObject j){
        if(!j.has("version")||j.get("version").getAsInt()!=2)throw new IllegalArgumentException("Incompatible chart version");String packed=j.get("notes").getAsString();if(packed.isBlank()||packed.length()>42000)throw new IllegalArgumentException("Chart payload");
        var notes=new ArrayList<RhythmEngine.Note>();for(String field:packed.split(",",-1)){if(notes.size()>=5000||!field.matches("[0-9a-z]{1,6}"))throw new IllegalArgumentException("Chart note");long n=Long.parseLong(field,36);int slot=(int)(n%18)/2;boolean high=(n%2)!=0;notes.add(new RhythmEngine.Note(n/18,hitLane(slot),slot,high));}
        return new Selection(new RhythmEngine.Chart(j.get("id").getAsString(),j.get("title").getAsString(),j.get("bpm").getAsInt(),j.get("duration").getAsLong(),RhythmEngine.Difficulty.parse(j.get("difficulty").getAsString()),notes),"");
    }
    private static boolean busy(){return PartyMinigameState.active()||MemoryBuilders.active()||BuildGuess.active()||PartyDrawingGames.active()||PartyHangman.active()||PartyFamilyCards.active()||(PartyGamesGameState.active&&!PartyGamesGameState.won)||PartyParade.active()||PartyNightShow.active()||PartyRhythmRide.active();}
    static java.util.List<PartyGamesRelayClient.Player> opponents(){if(!PartyGamesRelayClient.isConnected())return List.of();String me=PartyGamesRelayClient.playerId();return PartyGamesRelayClient.players().stream().filter(p->!p.id().equals(me)).toList();}
    static boolean pending(){expire();return outgoing!=null||accepted!=null;}
    static String pendingText(){expire();if(outgoing!=null)return "Waiting for "+playerName(outgoing.target())+" to accept.";if(accepted!=null)return "Waiting for "+playerName(accepted.host())+" to start.";return "";}
    static String invitationText(){return inviteAvailable()?"Challenge from "+playerName(invitation.host())+": "+invitation.selection().chart().title():"";}
    private static String playerName(String id){return PartyGamesRelayClient.players().stream().filter(p->p.id().equals(id)).map(p->p.name()).findFirst().orElse("Player");}
    private static void expire(){long now=System.currentTimeMillis();if(outgoing!=null&&(outgoing.expiry()<=now||!member(outgoing.target())))outgoing=null;if(invitation!=null&&(invitation.expiry()<=now||!member(invitation.host())))invitation=null;if(accepted!=null&&(accepted.expiry()<=now||!member(accepted.host())))accepted=null;}
    static boolean launch(RhythmEngine.Difficulty level,boolean shared){
        var mc=Minecraft.getInstance();if(mc.player==null||mc.level==null){notice("Join a world to play.");return false;}
        if(busy()){notice("Finish the current party game first.");return false;}
        if(!requireKeyboard())return false;
        if(shared){chooseOpponent(level);return true;}
        Selection chosen;try{chosen=load(selectedSong,level);}catch(IllegalArgumentException e){notice(e.getMessage());return false;}
        stop(true);install(chosen,"","","",System.currentTimeMillis()+3000);return true;
    }
    static boolean invitePlayer(String name,RhythmEngine.Difficulty level){
        var p=opponents().stream().filter(v->v.id().equals(name)||v.name().equalsIgnoreCase(name)).findFirst().orElse(null);
        if(p==null){notice("Choose a player who is already in your shared party.");return false;}
        expire();if(active()||busy()||outgoing!=null||invitation!=null||accepted!=null){notice("Finish your current game or invitation first.");return false;}
        if(Minecraft.getInstance().level==null||!requireKeyboard())return false;
        Selection chart;try{chart=load(selectedSong,level);}catch(IllegalArgumentException e){notice(e.getMessage());return false;}
        outgoing=new Outgoing(UUID.randomUUID().toString(),p.id(),new Selection(chart.chart(),""),System.currentTimeMillis()+45_000);
        JsonObject j=packet("invite",outgoing.session(),p.id());j.add("chart",encode(outgoing.selection()));j.addProperty("expiry",outgoing.expiry());send(j);
        notice("Challenge sent to "+p.name()+". The game starts only after they accept.");return true;
    }
    static boolean inviteAvailable(){expire();return invitation!=null;}
    static boolean joinInvite(){
        expire();var inv=invitation;if(inv==null){notice("No upcoming rhythm challenge.");return false;}
        if(busy()||active()||Minecraft.getInstance().level==null||!member(inv.host())){notice("Finish your current game first.");return false;}
        if(!requireKeyboard())return false;
        accepted=new Invite(inv.session(),inv.host(),inv.selection(),System.currentTimeMillis()+20_000);invitation=null;
        send(packet("accept",accepted.session(),accepted.host()));notice("Challenge accepted. Waiting for synchronized start.");return true;
    }
    static void cancelPending(){
        expire();if(outgoing!=null)send(packet("stop",outgoing.session(),outgoing.target()));
        else if(invitation!=null)send(packet("stop",invitation.session(),invitation.host()));
        else if(accepted!=null)send(packet("stop",accepted.session(),accepted.host()));
        outgoing=null;invitation=null;accepted=null;
    }
    private static JsonObject packet(String kind,String id,String target){var j=new JsonObject();j.addProperty("kind",kind);j.addProperty("session",id);j.addProperty("target",target);return j;}
    private static void send(JsonObject j){PartyGamesRelayClient.sendRhythmEvent(j,false);}
    private static void install(Selection sel,String id,String host,String peer,long wall){
        var mc=Minecraft.getInstance();if(PartyRhythmKeyboard.ready(mc))localNotes=false;
        if(!localNotes){PartyRhythmKeyboard.begin(mc);notice("LIVE SERVER INSTRUMENT • look into clear air; successful notes play the equipped instrument.");}
        engine=new RhythmEngine(sel.chart());soundtrack=backingEnabled&&localNotes&&id.isBlank()?sel.audio():"";world=mc.level;session=id;sessionHost=host;sessionPeer=peer;partyStartWall=wall;
        startNano=System.nanoTime()+Math.max(0,wall-System.currentTimeMillis())*1_000_000L;keyMask=readKeys();INPUT.reset(keyMask);MOUSE_INPUT.reset(readMouse());completeAt=lastPublish=0;hidden=audioStarted=partyResultSent=false;SCORES.clear();mc.gui.setScreen(null);RhythmControlLease.begin(mc);
        notice("Temporary controls • Swap hands: "+mc.options.keySwapOffhand.getTranslatedKeyMessage().getString()+" • Move right: "+mc.options.keyRight.getTranslatedKeyMessage().getString());
    }
    static long elapsed(){return engine==null?0:(System.nanoTime()-startNano)/1_000_000L;}
    private static void clearBacking(){if(backing!=null){try{Minecraft.getInstance().getSoundManager().stop(backing);}catch(RuntimeException ignored){}backing=null;}}
    public static void stop(boolean announce){
        if(announce){if(!session.isBlank()&&member(sessionPeer))send(packet("stop",session,sessionPeer));cancelPending();}
        else{outgoing=null;invitation=null;accepted=null;}
        RhythmControlLease.end();PartyRhythmKeyboard.end(Minecraft.getInstance());clearBacking();engine=null;world=null;session=sessionHost=sessionPeer=soundtrack="";completeAt=0;hidden=false;keyMask=0;INPUT.reset(0);MOUSE_INPUT.reset(0);SCORES.clear();
    }
    private static boolean member(String actor){return actor!=null&&!actor.isBlank()&&PartyGamesRelayClient.isConnected()&&PartyGamesRelayClient.players().stream().anyMatch(p->p.id().equals(actor));}
    /** Targeted, consent-based casual challenge. No rewards or ranked stat grants. */
    public static void receive(String actor,JsonObject data){
        try{
            if(!member(actor)||data==null||!PartyGamesRelayClient.playerId().equals(data.get("target").getAsString())||actor.equals(PartyGamesRelayClient.playerId()))return;
            String kind=data.get("kind").getAsString(),id=data.get("session").getAsString();UUID.fromString(id);expire();long now=System.currentTimeMillis();
            if(kind.equals("invite")){
                if(active()||busy()||outgoing!=null||accepted!=null||invitation!=null)return;
                long expiry=data.get("expiry").getAsLong();if(expiry<now+250||expiry>now+55_000)return;
                Selection selection=decode(data.getAsJsonObject("chart"));
                invitation=new Invite(id,actor,selection,expiry);notice(playerName(actor)+" challenged you: "+selection.chart().title()+". Type /keyboardwarrior join to accept, or /keyboardwarrior decline.");
            }else if(kind.equals("accept")){
                var pending=outgoing;if(pending==null||!pending.session().equals(id)||!pending.target().equals(actor)||active()||busy())return;
                if(!requireKeyboard(false)){send(packet("stop",id,actor));outgoing=null;return;}long wall=now+4000;outgoing=null;install(pending.selection(),id,PartyGamesRelayClient.playerId(),actor,wall);
                JsonObject start=packet("start",id,actor);start.addProperty("start",wall);send(start);
            }else if(kind.equals("start")){
                var a=accepted;if(a==null||!a.session().equals(id)||!a.host().equals(actor)||active()||busy())return;
                long wall=data.get("start").getAsLong();if(wall<now+250||wall>now+12_000)return;
                if(!requireKeyboard(false)){send(packet("stop",id,actor));accepted=null;return;}
                accepted=null;install(a.selection(),id,actor,actor,wall);
            }else if(kind.equals("stop")){
                if(invitation!=null&&invitation.session().equals(id)&&invitation.host().equals(actor))invitation=null;
                if(accepted!=null&&accepted.session().equals(id)&&accepted.host().equals(actor))accepted=null;
                if(outgoing!=null&&outgoing.session().equals(id)&&outgoing.target().equals(actor)){outgoing=null;notice(playerName(actor)+" declined or cancelled the challenge.");}
                if(id.equals(session)&&actor.equals(sessionPeer)){stop(false);notice("Your opponent ended the rhythm challenge.");}
            }else if(kind.equals("score")&&engine!=null&&id.equals(session)&&actor.equals(sessionPeer)){
                int score=data.get("score").getAsInt(),combo=data.get("combo").getAsInt();double acc=data.get("accuracy").getAsDouble();boolean done=data.get("done").getAsBoolean();
                int max=engine.chart().notes().size();
                if(score<0||score>max*1100||combo<0||combo>max||!Double.isFinite(acc)||acc<0||acc>100)return;
                Result prior=SCORES.get(actor);if(prior!=null&&(prior.done()||score<prior.score()))return;
                SCORES.put(actor,new Result(score,acc,combo,done));
            }
        }catch(RuntimeException ignored){}
    }
    private static void publishScore(boolean done){
        if(session.isBlank()||!member(sessionPeer))return;
        JsonObject j=packet("score",session,sessionPeer);j.addProperty("score",engine.score());j.addProperty("accuracy",engine.accuracy());j.addProperty("combo",engine.bestCombo());j.addProperty("done",done);send(j);
    }
    private static int readKeys(){
        try{
            long w=GLFW.glfwGetCurrentContext();if(w==0||GLFW.glfwGetWindowAttrib(w,GLFW.GLFW_FOCUSED)==GLFW.GLFW_FALSE)return 0;
            int mask=0;for(int i=0;i<4;i++)if(GLFW.glfwGetKey(w,GLFW_KEYS[i])==GLFW.GLFW_PRESS)mask|=1<<i;
            if(GLFW.glfwGetKey(w,GLFW.GLFW_KEY_L)==GLFW.GLFW_PRESS)mask|=1<<3;
            if(localNotes)for(int k=GLFW.GLFW_KEY_1;k<=GLFW.GLFW_KEY_9;k++)if(GLFW.glfwGetKey(w,k)==GLFW.GLFW_PRESS)mask|=1<<RhythmKeyInput.lane(k);
            return mask;
        }catch(RuntimeException e){return 0;}
    }
    private static int readMouse(){
        if(!localNotes)return 0;
        try{
            long w=GLFW.glfwGetCurrentContext();if(w==0||GLFW.glfwGetWindowAttrib(w,GLFW.GLFW_FOCUSED)==GLFW.GLFW_FALSE)return 0;
            return (GLFW.glfwGetMouseButton(w,GLFW.GLFW_MOUSE_BUTTON_LEFT)==GLFW.GLFW_PRESS?1:0)|
                (GLFW.glfwGetMouseButton(w,GLFW.GLFW_MOUSE_BUTTON_RIGHT)==GLFW.GLFW_PRESS?8:0);
        }catch(RuntimeException ignored){return 0;}
    }
    private static boolean controlsActive(){
        var mc=Minecraft.getInstance();return playing()&&mc.level!=null&&mc.level==world&&mc.gui.screen()==null;
    }
    public static boolean localControlsActive(){return controlsActive()&&localNotes;}
    // D/F/J/K are notes in either game mode, independent of temporary vanilla
    // key leases. Only local practice takes digits/mouse away from Minecraft.
    public static boolean interceptKey(int key,int action){
        if(!controlsActive())return false;
        if(RhythmKeyInput.letterLane(key)<0&&(!localNotes||key<'1'||key>'9'))return false;
        onKeyEvent(key,action);
        return true;
    }
    public static void onKeyEvent(int key,int action){
        if(!controlsActive())return;
        var mc=Minecraft.getInstance();
        if(!mc.isSameThread()){mc.execute(()->onKeyEvent(key,action));return;}
        int lane=INPUT.event(key,action);
        if(lane<0)return;
        keyMask|=1<<lane;judge(lane,elapsed());
    }
    public static boolean interceptMouse(int button,int action){
        if(!localControlsActive()||(button!=GLFW.GLFW_MOUSE_BUTTON_LEFT&&button!=GLFW.GLFW_MOUSE_BUTTON_RIGHT))return false;
        var mc=Minecraft.getInstance();
        if(!mc.isSameThread()){mc.execute(()->interceptMouse(button,action));return true;}
        int lane=MOUSE_INPUT.event(button==GLFW.GLFW_MOUSE_BUTTON_LEFT?RhythmKeyInput.LEFT_CLICK:RhythmKeyInput.RIGHT_CLICK,action);
        if(lane>=0){keyMask|=1<<lane;judge(lane,elapsed());}
        return true;
    }
    private static void judge(int lane,long ms){
        if(!playing()||ms<0||ms>engine.chart().durationMs()+engine.chart().difficulty().window)return;
        RhythmEngine.Hit hit=engine.press(lane,ms+offsetMs);
        if(hit!=null&&hit.value>0&&engine.lastHitNote()!=null){
            if(localNotes)noteSound(engine.lastHitNote());else PartyRhythmKeyboard.queue(engine.lastHitNote());
        }
    }
    private static void noteSound(RhythmEngine.Note note){
        if(!localNotes)return;
        try{var event=SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath("minecraft","block.note_block.bit"));
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(event,(float)(.5*Math.pow(2,(SEMITONES[note.slot()]+RhythmInstrumentClicks.octave(note.slot(),note.high()))/12.0)),.65f));
        }catch(RuntimeException ignored){}
    }
    private static void update(Minecraft mc){
        if(engine==null)return;
        if(mc.level==null||mc.level!=world||(!session.isBlank()&&(!PartyGamesRelayClient.isConnected()||!member(sessionPeer)))){stop(false);return;}
        long ms=elapsed();
        if(ms>=0&&!audioStarted){audioStarted=true;if(!soundtrack.isBlank()&&ms<300){
            try{var event=SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(MOD,soundtrack));backing=SimpleSoundInstance.forUI(event,1f,.85f);mc.getSoundManager().play(backing);}catch(RuntimeException ignored){}
        }}
        int keys=readKeys(),mouse=readMouse();
        if(mc.gui.screen()!=null){INPUT.reset(keys);MOUSE_INPUT.reset(mouse);}
        int pressed=INPUT.poll(keys)|MOUSE_INPUT.poll(mouse);keyMask=keys|mouse;
        if(ms>=0&&completeAt==0){
            engine.tick(ms+offsetMs);
            if(mc.gui.screen()==null)for(int lane=0;lane<4;lane++)if((pressed&(1<<lane))!=0)judge(lane,ms);
            if(engine.finished()){
                PartyRhythmKeyboard.flush(mc);PartyRhythmKeyboard.end(mc);RhythmControlLease.end();clearBacking();completeAt=System.currentTimeMillis();RhythmCelebration.start();notice("Finished: "+engine.score()+" points • "+String.format(Locale.ROOT,"%.1f%%",engine.accuracy())+" accuracy. /keyboardwarrior to replay.");
                if(!partyResultSent){partyResultSent=true;publishScore(true);}
            }else if(System.currentTimeMillis()-lastPublish>1000){lastPublish=System.currentTimeMillis();publishScore(false);}
        }
        if(completeAt>0&&System.currentTimeMillis()-completeAt>25_000)stop(false);
    }
    public static void tick(Minecraft mc){
        if(!playing())PartyRhythmKeyboard.observe(mc);
        expire();
        update(mc);PartyRhythmKeyboard.flush(mc);
    }
    public static void suppressBindings(Minecraft mc){
        if(!controlsActive()){RhythmControlLease.end();return;}
        RhythmControlLease.begin(mc);
        // Local practice must not mine/place or switch real hotbar slots, even
        // if a mouse callback cannot attach on a particular Minecraft mapping.
        if(localNotes)for(var mapping:mc.options.keyMappings){
            var bound=com.mojang.blaze3d.platform.InputConstants.getKey(mapping.saveString());
            if(bound.getType()==com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM&&bound.getValue()>='1'&&bound.getValue()<='9'||
                bound.getType()==com.mojang.blaze3d.platform.InputConstants.Type.MOUSE&&(bound.getValue()==0||bound.getValue()==1))
                RhythmControlLease.clear(mapping);
        }
    }
    private static void center(GuiGraphicsExtractor g,String text,int cx,int y,int color){g.centeredText(Minecraft.getInstance().font,Component.literal(text),cx,y,color);}
    public static void render(GuiGraphicsExtractor g){
        var mc=Minecraft.getInstance();if(engine==null||mc.gui.screen()!=null)return;
        update(mc);if(engine==null)return;int sw=g.guiWidth(),sh=g.guiHeight();
        if(hidden){g.text(mc.font,Component.literal("Rhythm • F8 to show"),8,sh-48,0xfff3d4a3);return;}
        long ms=elapsed();int w=Math.max(72,Math.min(320,sw-14)),cx=sw/2,left=cx-w/2,laneW=Math.max(8,w/4),right=left+laneW*4;
        int top=32,bottom=Math.max(top+44,sh-42),line=bottom-27;
        int zone=Math.max(1,(int)Math.round((line-top)*engine.chart().difficulty().window/(double)leadMs));
        int hitTop=Math.max(top,line-zone),hitBottom=Math.min(bottom-12,line+zone);
        g.fill(left-4,top-24,right+4,bottom+15,0xdf151622);
        center(g,engine.chart().title()+(engine.chart().id().startsWith("kb_bs_")?" (approx.)":"")+" · "+engine.chart().difficulty(),cx,top-20,0xfff5d76c);
        center(g,"Score "+engine.score()+"   x"+engine.combo()+"   "+String.format(Locale.ROOT,"%.1f%%",engine.accuracy()),cx,top-9,0xfffaf2e8);
        g.text(mc.font,Component.literal(localNotes?"LOCAL":"LIVE INSTRUMENT"),left+3,bottom+4,localNotes?0xfff1cb6c:0xff82f4a8);
        long displayMs=ms+offsetMs;
        var visible=engine.visible(displayMs,leadMs);boolean[] hittable=new boolean[4];
        for(var n:visible)if(n.lane()<4&&Math.abs(n.ms()-displayMs)<=engine.chart().difficulty().window)hittable[n.lane()]=true;
        for(int i=0;i<4;i++){
            int x=left+i*laneW;g.fill(x,top,x+laneW-1,bottom,i%2==0?0x881f2939:0x88303746);
            int keyColor=(keyMask&(1<<i))!=0?COLORS[i]:hittable[i]?0xff9dffaf:0xff647081;
            g.fill(x+1,hitTop,x+laneW-2,hitBottom,hittable[i]?0x9951e268:0x4421dcb0);
            g.fill(x+1,hitTop,x+laneW-2,hitTop+2,keyColor);g.fill(x+1,hitBottom-2,x+laneW-2,hitBottom,keyColor);
            g.fill(x+1,line-1,x+laneW-2,line+2,keyColor);
            center(g,HIT_KEYS[i],x+laneW/2,Math.min(bottom-9,hitBottom+4),0xffffffff);
        }
        for(var n:visible){
            double fraction=(n.ms()-displayMs)/(double)leadMs;int y=(int)Math.round(line-fraction*(line-top));
            if(y<top||y>hitBottom+1)continue;int x=left+n.lane()*laneW;
            // Leading edge enters the upper border at the first accepted timestamp.
            int y0=Math.max(top,y-13),y1=Math.min(bottom-12,y+1);
            if(y1<=y0)continue;
            g.fill(x+2,y0,x+laneW-3,y1,COLORS[n.lane()]);
            g.fill(x+3,y0+1,x+laneW-4,Math.min(y1,y0+4),0x88ffffff);
        }
        if(ms<0)center(g,"STARTING IN "+Math.max(1,(-ms+999)/1000),cx,top+12,0xffffd87b);
        else if(completeAt>0){RhythmCelebration.hud(g,System.currentTimeMillis()-completeAt);center(g,"FINISHED!  /keyboardwarrior to replay",cx,top+12,0xff86e4b9);}
        else if(engine.feedback()!=null&&ms-engine.feedbackAt()<650){
            var h=engine.feedback();int color=switch(h){case PERFECT->0xff83f4b9;case GOOD,OK->0xffffd76a;default->0xffff7d80;};center(g,h.label,cx,top+12,color);
        }
        if(!SCORES.isEmpty()){
            int rank=1;for(Result r:SCORES.values())if(r.score()>engine.score())rank++;
            center(g,"Party rank "+rank+" / "+(SCORES.size()+1)+" · Best combo "+engine.bestCombo(),cx,bottom+7,0xffe6d3b5);
        }
    }
}
