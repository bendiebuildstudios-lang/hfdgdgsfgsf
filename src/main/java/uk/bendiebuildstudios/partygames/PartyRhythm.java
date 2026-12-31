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

/** Nine-lane rhythm practice and optional party challenge. Raw key reads never consume or send server input. */
public final class PartyRhythm {
    private static final String MOD="partygames";
    static final String[] NOTE_NAMES={"G","A","B","C","D","E","F","G","A"};
    private static final int[] SEMITONES={1,3,5,6,8,10,11,13,15};
    private static final int[] COLORS={0xffdd535a,0xfff08b42,0xffe7c54d,0xff80d66c,0xff41c9be,0xff4698f0,0xff916de3,0xffd46dda,0xffef799b};
    private static final long LEAD=1800L;
    private static RhythmEngine engine;
    private static Object world;
    private static long startNano,completeAt,partyStartWall,lastPublish;
    private static int keyMask,offsetMs;
    private static boolean hidden,localNotes,backingEnabled,audioStarted,partyResultSent;
    private static String selectedSong="starter";
    private static final java.nio.file.Path CHART_DIR=net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("partygames-rhythm");
    private static final List<String> BUILTIN=List.of("starter","twinkle","jingle_bells");
    private static String soundtrack="",session="",sessionHost="";
    private static SimpleSoundInstance backing;
    private static Invite invitation;
    private static final Map<String,Result> SCORES=new LinkedHashMap<>();
    private record Selection(RhythmEngine.Chart chart,String audio){}
    private record Invite(String session,String host,Selection selection,long startWall){}
    record Song(String id,String title){}
    private record Result(int score,double accuracy,int combo,boolean done){}
    private PartyRhythm(){}
    static boolean localNotes(){return localNotes;}
    static void toggleLocalNotes(){localNotes=!localNotes;}
    static boolean backingEnabled(){return backingEnabled;}
    static void toggleBacking(){backingEnabled=!backingEnabled;}
    static String selectedSong(){return selectedSong;}
    static String selectedTitle(){return songs().stream().filter(s->s.id().equals(selectedSong)).map(Song::title).findFirst().orElse("Scale Drill");}
    static void nextSong(int direction){var all=songs();if(all.isEmpty())return;int i=0;for(int n=0;n<all.size();n++)if(all.get(n).id().equals(selectedSong))i=n;selectedSong=all.get(Math.floorMod(i+direction,all.size())).id();}
    public static boolean active(){return engine!=null;}
    public static boolean playing(){return engine!=null&&completeAt==0;}
    public static boolean toggleVisibility(){if(engine==null)return false;hidden=!hidden;return true;}
    public static void open(){Minecraft.getInstance().execute(()->{if(engine!=null&&completeAt>0)stop(false);Minecraft.getInstance().gui.setScreen(new PartyRhythmScreen());});}
    static int feedback(FabricClientCommandSource source,String value,boolean ok){
        source.sendFeedback(Component.literal((ok?"§a":"§e")+value));return ok?1:0;
    }
    private static void notice(String value){var p=Minecraft.getInstance().player;if(p!=null)p.sendSystemMessage(Component.literal("§d[Rhythm] §r"+value));}
    public static LiteralArgumentBuilder<FabricClientCommandSource> commands(String commandName){
        var root=ClientCommands.literal(commandName).executes(c->{open();return 1;});
        root.then(ClientCommands.literal("open").executes(c->{open();return 1;}));
        for(boolean shared:new boolean[]{false,true}){
            var start=ClientCommands.literal(shared?"party":"start").executes(c->launch(RhythmEngine.Difficulty.NORMAL,shared)?1:0);
            for(var d:RhythmEngine.Difficulty.values())start.then(ClientCommands.literal(d.name().toLowerCase(Locale.ROOT)).executes(c->launch(d,shared)?1:0));
            root.then(start);
        }
        root.then(ClientCommands.literal("join").executes(c->joinInvite()?1:0));
        root.then(ClientCommands.literal("stop").executes(c->{stop(true);return 1;}));
        root.then(ClientCommands.literal("hide").executes(c->{return toggleVisibility()?1:0;}));
        root.then(ClientCommands.literal("localnotes").then(ClientCommands.literal("on").executes(c->{localNotes=true;return feedback(c.getSource(),"Practice piano enabled.",true);})).then(ClientCommands.literal("off").executes(c->{localNotes=false;return feedback(c.getSource(),"Server keyboard mode: no extra local piano sounds.",true);})));
        root.then(ClientCommands.literal("backing").then(ClientCommands.literal("on").executes(c->{backingEnabled=true;localNotes=true;return feedback(c.getSource(),"Optional backing enabled for local practice only.",true);})).then(ClientCommands.literal("off").executes(c->{backingEnabled=false;return feedback(c.getSource(),"Silent charts enabled.",true);})));
        root.then(ClientCommands.literal("songs").executes(c->{return feedback(c.getSource(),"Songs: "+songs().stream().map(song->song.id()+" = "+song.title()).reduce((a,b)->a+"; "+b).orElse("Scale Drill"),true);}));
        root.then(ClientCommands.literal("song").then(ClientCommands.argument("name",com.mojang.brigadier.arguments.StringArgumentType.word()).suggests((c,b)->net.minecraft.commands.SharedSuggestionProvider.suggest(songs().stream().map(Song::id).toList(),b)).executes(c->{String name=com.mojang.brigadier.arguments.StringArgumentType.getString(c,"name");if(songs().stream().noneMatch(song->song.id().equals(name)))return feedback(c.getSource(),"Unknown song. /rhythm songs",false);selectedSong=name;return feedback(c.getSource(),"Selected "+selectedTitle()+".",true);})));
        root.then(ClientCommands.literal("chartfolder").requires(c->PartyGamesClient.authorizedDeveloper()).executes(c->{try{java.nio.file.Files.createDirectories(CHART_DIR);var example=CHART_DIR.resolve("example.json.template");if(!java.nio.file.Files.exists(example))java.nio.file.Files.writeString(example,"{\"id\":\"my_song\",\"title\":\"My Song\",\"bpm\":120,\"durationMs\":6000,\"charts\":{\"normal\":[{\"ms\":2000,\"lane\":0},{\"ms\":2500,\"lane\":1}]}}");}catch(Exception ignored){}return feedback(c.getSource(),"Put your exact chart JSON files in config/partygames-rhythm (example.json.template included). Lane 0–8; ms from start. Use /rhythm songs to list.",true);}));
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
        try(var list=java.nio.file.Files.list(CHART_DIR)){
            list.limit(96).filter(p->java.nio.file.Files.isRegularFile(p,java.nio.file.LinkOption.NOFOLLOW_LINKS)).map(p->p.getFileName().toString()).filter(n->n.matches("[a-z0-9_-]{1,40}\\.json")).map(n->n.substring(0,n.length()-5)).sorted().forEach(ids::add);
        }catch(Exception ignored){}
        var out=new ArrayList<Song>();
        for(String id:ids)try{JsonObject chart=readChart(id);String title=chart.get("title").getAsString();if(!title.isBlank()&&title.length()<=80)out.add(new Song(id,title));}catch(Exception ignored){}
        if(out.isEmpty())out.add(new Song("starter","Scale Drill"));songScanUntil=now+2000;return songCache=List.copyOf(out);
    }
    private static Selection load(String id,RhythmEngine.Difficulty difficulty){
        try{
            JsonObject j=readChart(id);String chartId=j.get("id").getAsString(),title=j.get("title").getAsString();
            String audio=j.has("audio")&&!j.get("audio").isJsonNull()?j.get("audio").getAsString():"";
            if(!audio.isBlank()&&!audio.matches("events/rhythm_[a-z0-9_]{1,40}"))throw new IllegalArgumentException("Audio id");
            var charts=j.getAsJsonObject("charts");String key=difficulty.name().toLowerCase(Locale.ROOT);
            var array=charts.has(key)?charts.getAsJsonArray(key):charts.has("normal")?charts.getAsJsonArray("normal"):charts.entrySet().iterator().next().getValue().getAsJsonArray();
            ArrayList<RhythmEngine.Note> notes=new ArrayList<>();
            for(var element:array){
                if(notes.size()>=5000)throw new IllegalArgumentException("Too many notes");
                JsonObject n=element.getAsJsonObject();notes.add(new RhythmEngine.Note(n.get("ms").getAsLong(),n.get("lane").getAsInt()));
            }
            var chart=new RhythmEngine.Chart(chartId,title,j.get("bpm").getAsInt(),j.get("durationMs").getAsLong(),difficulty,notes);
            return new Selection(chart,audio);
        }catch(Exception e){if(!id.equals("starter"))throw new IllegalArgumentException("Chart could not load: "+id,e);notice("Starter chart not found; using a simple scale drill.");}
        // Always-available elementary G scale drill, not a song.
        ArrayList<RhythmEngine.Note> notes=new ArrayList<>();long gap=switch(difficulty){case EASY->750;case NORMAL->600;case HARD->400;};
        for(int i=0;i<32;i++){int step=i%16,lane=step<=8?step:16-step;notes.add(new RhythmEngine.Note(1500+i*gap,lane));}
        return new Selection(new RhythmEngine.Chart("scale_drill","Scale Drill",100,1500+32*gap+1500,difficulty,notes),"");
    }
    private static JsonObject encode(Selection selection){
        var c=selection.chart();var j=new JsonObject();j.addProperty("id",c.id());j.addProperty("title",c.title());j.addProperty("bpm",c.bpm());j.addProperty("duration",c.durationMs());j.addProperty("difficulty",c.difficulty().name());
        StringJoiner packed=new StringJoiner(",");for(var note:c.notes())packed.add(Long.toString(note.ms()*9+note.lane(),36));j.addProperty("notes",packed.toString());return j;
    }
    private static Selection decode(JsonObject j){
        String packed=j.get("notes").getAsString();if(packed.isBlank()||packed.length()>42000)throw new IllegalArgumentException("Chart payload");
        var notes=new ArrayList<RhythmEngine.Note>();for(String field:packed.split(",",-1)){if(notes.size()>=5000||!field.matches("[0-9a-z]{1,6}"))throw new IllegalArgumentException("Chart note");long n=Long.parseLong(field,36);notes.add(new RhythmEngine.Note(n/9,(int)(n%9)));}
        return new Selection(new RhythmEngine.Chart(j.get("id").getAsString(),j.get("title").getAsString(),j.get("bpm").getAsInt(),j.get("duration").getAsLong(),RhythmEngine.Difficulty.parse(j.get("difficulty").getAsString()),notes),"");
    }
    private static boolean busy(){return PartyMinigameState.active()||MemoryBuilders.active()||BuildGuess.active()||PartyDrawingGames.active()||PartyHangman.active()||PartyFamilyCards.active()||PartyCheckersState.active()||QuickDuelState.active()||(PartyGamesGameState.active&&!PartyGamesGameState.won)||PartyParade.active()||PartyNightShow.active();}
    static boolean launch(RhythmEngine.Difficulty level,boolean shared){
        var mc=Minecraft.getInstance();if(mc.player==null||mc.level==null){notice("Join a world to play.");return false;}
        if(busy()){notice("Finish the current party game first.");return false;}
        if(shared&&(!PartyGamesRelayClient.isConnected()||!PartyGamesRelayClient.isHost())){notice("Join a shared party and ask its host to start the rhythm challenge.");return false;}
        stop(true);invitation=null;String sid=shared?UUID.randomUUID().toString():"",host=shared?PartyGamesRelayClient.playerId():"";
        long wall=System.currentTimeMillis()+(shared?15_000L:3_000L);
        Selection chosen;try{chosen=load(selectedSong,level);}catch(IllegalArgumentException e){notice(e.getMessage());return false;}
        install(shared?new Selection(chosen.chart(),""):chosen,sid,host,wall);
        if(shared){
            JsonObject packet=new JsonObject();packet.addProperty("kind","start");packet.addProperty("session",sid);packet.add("chart",encode(chosen));packet.addProperty("start",wall);
            PartyGamesRelayClient.sendRhythmEvent(packet,true);notice("Party invited. Other players have 15 seconds to use /rhythm join.");
        }
        return true;
    }
    static boolean inviteAvailable(){return invitation!=null&&System.currentTimeMillis()<invitation.startWall();}
    static boolean joinInvite(){
        var inv=invitation;if(inv==null||System.currentTimeMillis()>inv.startWall()-250){notice("No upcoming rhythm challenge.");invitation=null;return false;}
        if(busy()||Minecraft.getInstance().level==null||!PartyGamesRelayClient.isConnected()){notice("Finish your current game first.");return false;}
        Selection chart=inv.selection();stop(true);install(chart,inv.session(),inv.host(),inv.startWall());invitation=null;return true;
    }
    private static void install(Selection sel,String id,String host,long wall){
        var mc=Minecraft.getInstance();engine=new RhythmEngine(sel.chart());soundtrack=backingEnabled&&localNotes&&id.isBlank()?sel.audio():"";world=mc.level;session=id;sessionHost=host;partyStartWall=wall;
        startNano=System.nanoTime()+Math.max(0,wall-System.currentTimeMillis())*1_000_000L;keyMask=readKeys();completeAt=lastPublish=0;hidden=audioStarted=partyResultSent=false;SCORES.clear();mc.gui.setScreen(null);
    }
    static long elapsed(){return engine==null?0:(System.nanoTime()-startNano)/1_000_000L;}
    private static void clearBacking(){if(backing!=null){try{Minecraft.getInstance().getSoundManager().stop(backing);}catch(RuntimeException ignored){}backing=null;}}
    public static void stop(boolean announce){
        if(announce&&!session.isBlank()&&sessionHost.equals(PartyGamesRelayClient.playerId())&&PartyGamesRelayClient.isConnected()){
            JsonObject packet=new JsonObject();packet.addProperty("kind","stop");packet.addProperty("session",session);PartyGamesRelayClient.sendRhythmEvent(packet,true);
        }
        clearBacking();engine=null;world=null;session=sessionHost=soundtrack="";completeAt=0;hidden=false;keyMask=0;SCORES.clear();
    }
    private static boolean member(String actor){return PartyGamesRelayClient.players().stream().anyMatch(p->p.id().equals(actor));}
    private static boolean host(String actor){return PartyGamesRelayClient.players().stream().anyMatch(p->p.id().equals(actor)&&p.host());}
    /** Untrusted casual race totals only. No currency, XP or ranked stat grants. */
    public static void receive(String actor,JsonObject data){
        try{
            if(!PartyGamesRelayClient.isConnected()||!member(actor)||data==null)return;
            String kind=data.get("kind").getAsString(),id=data.get("session").getAsString();UUID.fromString(id);
            if(kind.equals("start")){
                if(!host(actor)||playing())return;long wall=data.get("start").getAsLong(),now=System.currentTimeMillis();
                if(wall<now+250||wall>now+30_000)return;
                Selection selection=decode(data.getAsJsonObject("chart"));
                invitation=new Invite(id,actor,selection,wall);notice("Party rhythm challenge: "+selection.chart().title()+"! Type /rhythm join before the countdown ends.");
            }else if(kind.equals("stop")){
                if(!host(actor))return;if(invitation!=null&&invitation.session().equals(id))invitation=null;
                if(id.equals(session)&&actor.equals(sessionHost)){stop(false);notice("The host stopped the rhythm challenge.");}
            }else if(kind.equals("score")&&engine!=null&&id.equals(session)&&!actor.equals(PartyGamesRelayClient.playerId())){
                int score=data.get("score").getAsInt(),combo=data.get("combo").getAsInt();double acc=data.get("accuracy").getAsDouble();boolean done=data.get("done").getAsBoolean();
                int max=engine.chart().notes().size();
                if(score<0||score>max*1100||combo<0||combo>max||!Double.isFinite(acc)||acc<0||acc>100)return;
                Result prior=SCORES.get(actor);if(prior!=null&&(prior.done()||score<prior.score()))return;
                if(SCORES.size()<64||prior!=null)SCORES.put(actor,new Result(score,acc,combo,done));
            }
        }catch(RuntimeException ignored){}
    }
    private static void publishScore(boolean done){
        if(session.isBlank()||!PartyGamesRelayClient.isConnected())return;
        JsonObject packet=new JsonObject();packet.addProperty("kind","score");packet.addProperty("session",session);packet.addProperty("score",engine.score());packet.addProperty("accuracy",engine.accuracy());packet.addProperty("combo",engine.bestCombo());packet.addProperty("done",done);
        PartyGamesRelayClient.sendRhythmEvent(packet,false);
    }
    private static int readKeys(){
        try{
            long w=GLFW.glfwGetCurrentContext();if(w==0||GLFW.glfwGetWindowAttrib(w,GLFW.GLFW_FOCUSED)==GLFW.GLFW_FALSE)return 0;
            int mask=0;for(int i=0;i<9;i++)if(GLFW.glfwGetKey(w,GLFW.GLFW_KEY_1+i)==GLFW.GLFW_PRESS||GLFW.glfwGetKey(w,GLFW.GLFW_KEY_KP_1+i)==GLFW.GLFW_PRESS)mask|=1<<i;
            return mask;
        }catch(RuntimeException e){return 0;}
    }
    private static void noteSound(int lane){
        if(!localNotes)return;
        try{var event=SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath("minecraft","block.note_block.harp"));
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(event,(float)(.5*Math.pow(2,SEMITONES[lane]/12.0)),.65f));
        }catch(RuntimeException ignored){}
    }
    private static void update(Minecraft mc){
        if(engine==null)return;
        if(mc.level==null||mc.level!=world||(!session.isBlank()&&(!PartyGamesRelayClient.isConnected()||!sessionHost.equals(PartyGamesRelayClient.playerId())&&!host(sessionHost)))){stop(false);return;}
        long ms=elapsed();
        if(ms>=0&&!audioStarted){audioStarted=true;if(!soundtrack.isBlank()&&ms<300){
            try{var event=SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(MOD,soundtrack));backing=SimpleSoundInstance.forUI(event,1f,.85f);mc.getSoundManager().play(backing);}catch(RuntimeException ignored){}
        }}
        int keys=readKeys(),pressed=keys&~keyMask;keyMask=keys;
        if(ms>=0&&completeAt==0){
            engine.tick(ms+offsetMs);
            if(mc.gui.screen()==null&&ms<=engine.chart().durationMs())for(int lane=0;lane<9;lane++)if((pressed&(1<<lane))!=0){engine.press(lane,ms+offsetMs);noteSound(lane);}
            if(engine.finished()){
                clearBacking();completeAt=System.currentTimeMillis();notice("Finished: "+engine.score()+" points • "+String.format(Locale.ROOT,"%.1f%%",engine.accuracy())+" accuracy. /rhythm to replay.");
                if(!partyResultSent){partyResultSent=true;publishScore(true);}
            }else if(System.currentTimeMillis()-lastPublish>1000){lastPublish=System.currentTimeMillis();publishScore(false);}
        }
        if(completeAt>0&&System.currentTimeMillis()-completeAt>25_000)stop(false);
    }
    public static void tick(Minecraft mc){
        if(invitation!=null&&System.currentTimeMillis()>invitation.startWall())invitation=null;
        update(mc);
    }
    private static void center(GuiGraphicsExtractor g,String text,int cx,int y,int color){g.centeredText(Minecraft.getInstance().font,Component.literal(text),cx,y,color);}
    public static void render(GuiGraphicsExtractor g){
        var mc=Minecraft.getInstance();if(engine==null||mc.gui.screen()!=null)return;
        update(mc);if(engine==null)return;int sw=g.guiWidth(),sh=g.guiHeight();
        if(hidden){g.text(mc.font,Component.literal("Rhythm • F8 to show"),8,sh-48,0xfff3d4a3);return;}
        long ms=elapsed();int w=Math.max(72,Math.min(252,sw-14)),cx=sw/2,left=cx-w/2,laneW=Math.max(8,w/9),right=left+laneW*9;
        int top=32,bottom=Math.max(top+28,sh-49),line=bottom-20;
        g.fill(left-4,top-24,right+4,bottom+15,0xdf151622);
        center(g,engine.chart().title()+" · "+engine.chart().difficulty(),cx,top-20,0xfff5d76c);
        center(g,"Score "+engine.score()+"   x"+engine.combo()+"   "+String.format(Locale.ROOT,"%.1f%%",engine.accuracy()),cx,top-9,0xfffaf2e8);
        for(int i=0;i<9;i++){
            int x=left+i*laneW;g.fill(x,top,x+laneW-1,bottom,i%2==0?0x881f2939:0x88303746);
            g.fill(x+1,line-2,x+laneW-2,line+3,(keyMask&(1<<i))!=0?COLORS[i]:0xff647081);
            center(g,Integer.toString(i+1),x+laneW/2,line+5,0xffffffff);
            center(g,NOTE_NAMES[i]+(i>=7?"↑":""),x+laneW/2,line+15,0xffd8dbe2);
        }
        for(var n:engine.visible(ms,LEAD)){
            double fraction=(n.ms()-ms)/(double)LEAD;int y=(int)Math.round(line-fraction*(line-top));
            if(y<top||y>line+9)continue;int x=left+n.lane()*laneW;
            g.fill(x+2,y-3,x+laneW-3,y+4,COLORS[n.lane()]);g.fill(x+3,y-2,x+laneW-4,y,0x88ffffff);
        }
        if(ms<0)center(g,"STARTING IN "+Math.max(1,(-ms+999)/1000),cx,top+12,0xffffd87b);
        else if(completeAt>0)center(g,"FINISHED!  /rhythm to replay",cx,top+12,0xff86e4b9);
        else if(engine.feedback()!=null&&ms-engine.feedbackAt()<650){
            var h=engine.feedback();int color=switch(h){case PERFECT->0xff83f4b9;case GOOD,OK->0xffffd76a;default->0xffff7d80;};center(g,h.label,cx,top+12,color);
        }
        if(!SCORES.isEmpty()){
            int rank=1;for(Result r:SCORES.values())if(r.score()>engine.score())rank++;
            center(g,"Party rank "+rank+" / "+(SCORES.size()+1)+" · Best combo "+engine.bestCombo(),cx,bottom+7,0xffe6d3b5);
        }else center(g,(localNotes?"LOCAL PIANO":"SERVER KEYBOARD")+"   •   F8 HUD   •   /rhythm stop",cx,bottom+7,0xffd9d9e7);
    }
}
