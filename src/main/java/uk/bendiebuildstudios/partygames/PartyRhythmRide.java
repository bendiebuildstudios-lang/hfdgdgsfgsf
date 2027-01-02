package uk.bendiebuildstudios.partygames;

import com.google.gson.*;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.io.InputStreamReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.function.Consumer;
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
import org.lwjgl.glfw.GLFW;

/** Stationary, client-only ride. All track motion, notes and hit bursts are virtual geometry. */
public final class PartyRhythmRide {
    private PartyRhythmRide(){}
    static final String MOD="partygames";
    private static final Path MAP_FILE=FabricLoader.getInstance().getConfigDir().resolve("partygames-ride-arenas.json");
    private static final Path CHART_DIR=FabricLoader.getInstance().getConfigDir().resolve("partygames-ride");
    private static final Path TUNING_FILE=FabricLoader.getInstance().getConfigDir().resolve("partygames-ride-tuning.json");
    private static final Path HIT_SOUND_FILE=FabricLoader.getInstance().getConfigDir().resolve("partygames-ride-hit-sound.json");
    private static boolean hitSoundLoaded;
    private static final int DEFAULT_HIT_SOUND=100;
    private static int hitSoundVolume=DEFAULT_HIT_SOUND;
    private static String customHitSound="";
    private static final Path LYRIC_CHANNEL_OFFSET_FILE=FabricLoader.getInstance().getConfigDir().resolve("partygames-ride-lyric-channel-offsets.json");
    private record LyricChannelOffsets(int flying,int subtitle){}
    private static final Map<String,LyricChannelOffsets> CHANNEL_OFFSETS=new LinkedHashMap<>();
    private static boolean lyricChannelsLoaded;
    private static final Path LYRIC_SIZE_FILE=FabricLoader.getInstance().getConfigDir().resolve("partygames-ride-lyric-size.json");
    private static final float DEFAULT_FLYING_SIZE=1.35f,DEFAULT_SUBTITLE_SIZE=1.25f,MIN_LYRIC_SIZE=.65f,MAX_LYRIC_SIZE=2.5f;
    private static boolean lyricSizesLoaded;
    private static float flyingLyricSize=DEFAULT_FLYING_SIZE,subtitleLyricSize=DEFAULT_SUBTITLE_SIZE;
    private static int flyingLyricLead=RideLyrics.DEFAULT_FLIGHT_LEAD;
    private static final Path LYRIC_OFFSET_FILE=FabricLoader.getInstance().getConfigDir().resolve("partygames-ride-lyric-offsets.json");
    private static final int MAX_LYRIC_OFFSET=60_000;
    private static final int RED=0xffff355b,BLUE=0xff31b8ff,WHITE=0xfff4eafa;
    private static final int FULL_BRIGHT=15728880;
    private static final float HIT_PLANE=2.65f;
    private static int rideHudW=320,rideHudH=180;
    private static Set<Long> simultaneousNotes=Set.of();
    private static boolean paired(long ms){return simultaneousNotes.contains(ms);}
    private static int noteColor(int lane,long ms){return skinColor(lane,paired(ms));}
    private static int skinColor(int lane,boolean pair){return RideCreativeTargets.color(RideShop.blockStyle(),lane,pair,RideShop.blockColor(0),RideShop.blockColor(1));}
    private static final long LEAD_MS=4500,COUNTDOWN_MS=3000;
    private static RideTuning tuning=RideTuning.DEFAULT;
    private static List<RideLyrics.Cue> lyrics=List.of();
    private static RideLyricPhrases.Display displayLyrics=RideLyricPhrases.EMPTY;
    private static boolean subtitles=true;
    private static final Map<String,List<RideLyrics.Cue>> EMBEDDED_LYRICS=new HashMap<>();
    private static final Map<String,Boolean> LYRIC_AVAILABILITY=new HashMap<>();
    private static final Map<String,RideTuning> TUNINGS=new LinkedHashMap<>();
    private static final Map<String,Integer> LYRIC_OFFSETS=new LinkedHashMap<>();
    private static boolean lyricOffsetsLoaded;
    private static boolean tuningsLoaded,calibrating,recording;
    private static Difficulty recordingDifficulty;
    private static final List<RhythmEngine.Note> RECORDED=new ArrayList<>();
    private static RideLyricMarkers lyricMarkers;
    private static RideLyricDraft lyricDraft;
    private static boolean lyricPreview;
    private static long lyricAudioStartNano;
    private static boolean lyricOnly(){return lyricMarkers!=null||lyricPreview;}
    private static int calibrationKeys;
    private record Arena(String name,String scope,double x,double y,double z,float yaw,String warp){}
    enum Difficulty { EASY, NORMAL, HARD, EXPERT, EXPERTPLUS; RhythmEngine.Difficulty timing(){return switch(this){case EASY->RhythmEngine.Difficulty.EASY;case NORMAL->RhythmEngine.Difficulty.NORMAL;default->RhythmEngine.Difficulty.HARD;};} static Difficulty parse(String s){return valueOf(s.toUpperCase(Locale.ROOT));} }
    private record Song(String id,String title,String artist,String audio,long duration,Map<Difficulty,RhythmEngine.Chart> charts,RhythmRideEffects.Timeline lighting){}
    private record Invite(String session,String host,String id,Difficulty difficulty,long wall,int signature,ControlMode controls){}
    private record Result(int score,double accuracy,int combo){}
    private record Burst(int side,long at,boolean hit,RideAimPunch.Point target,double screenScale){Burst(int side,long at,boolean hit){this(side,at,hit,null,1);}Burst(int side,long at,boolean hit,RideAimPunch.Point target){this(side,at,hit,target,1);}}
    private record RenderBox(float x,float y,float z,float w,float h,float d,int color){}
    private record NativeRideBlock(String id,float x,float y,float z){}
    private static final Map<String,Arena> ARENAS=new LinkedHashMap<>();
    private static final Map<String,Song> SONGS=new LinkedHashMap<>();
    private static final Map<String,Song> ALL_RIDE_SONGS=new LinkedHashMap<>();
    private static long playableOwnershipEpoch=Long.MIN_VALUE;
    private static final Map<String,Result> SCORES=new LinkedHashMap<>();
    private static final List<Burst> BURSTS=new ArrayList<>();
    private static String selectedArena="",selectedSong="",session="",sessionHost="";
    private static Invite invitation;
    private static boolean mapsLoaded,preview,immersive=false,audioStarted;
    private static boolean watching;
    private static int watchIndex;
    static boolean watching(){return watching&&game!=null;}
    private static int down,consumed,countdownCue=-1;
    private static long startNano,finishedAt,lastPublish,finishElapsed;
    private static RideScenery finishTheme;
    private static final RidePauseClock PAUSE_CLOCK=new RidePauseClock();
    private static boolean retainedPauseAudio;
    private static Object world;
    private static Arena arena;
    private static RhythmEngine game;
    private static RhythmRideEffects.Timeline lightTimeline=RhythmRideEffects.Timeline.EMPTY;
    private static final Map<String,Map<Difficulty,RhythmRideEffects.Timeline>> AUTHORED_LIGHTING=new HashMap<>();
    private static float endGlowZ=30.9f;
    private static SimpleSoundInstance audio;
    private static final Gson GSON=new GsonBuilder().setPrettyPrinting().create();
    private static String scope(){return PartyNightShowSetup.scope();}
    private static String key(String name){return scope()+"|"+name.toLowerCase(Locale.ROOT);}
    private static String safe(String id){if(id==null||!id.matches("[a-zA-Z0-9_-]{1,40}"))throw new IllegalArgumentException("Use a name with letters, digits, _ or -.");return id.toLowerCase(Locale.ROOT);}
    private static String str(JsonObject j,String k,String d){return j.has(k)&&!j.get(k).isJsonNull()?j.get(k).getAsString():d;}
    private static int message(FabricClientCommandSource s,String m,boolean ok){s.sendFeedback(Component.literal((ok?"§a":"§c")+m));return ok?1:0;}
    private static int pathMessage(FabricClientCommandSource s,String before,Path path,String after,boolean ok){s.sendFeedback(Component.literal((ok?"§a":"§c")+before).append(PartyLocalPaths.link(path)).append(Component.literal(after)));return ok?1:0;}
    private static void noticePath(String before,Path path,String after){var mc=Minecraft.getInstance();if(mc.gui.screen() instanceof PartyRhythmRideScreen screen)screen.showNotice(before+path.toAbsolutePath()+after);if(mc.player!=null)mc.player.sendSystemMessage(Component.literal("§d[Rhythm Ride] §r"+before).append(PartyLocalPaths.link(path)).append(Component.literal(after)));}
    private static void notice(String text){var mc=Minecraft.getInstance();if(mc.gui.screen() instanceof PartyRhythmRideScreen screen){screen.showNotice(text);return;}var p=mc.player;if(p!=null)p.sendSystemMessage(Component.literal("§d[Rhythm Ride] §r"+text));}
    private static void loadMaps(){
        if(mapsLoaded)return;mapsLoaded=true;
        try{if(!Files.isRegularFile(MAP_FILE))return;
            if(Files.size(MAP_FILE)>262144)return;
            JsonObject root=JsonParser.parseString(Files.readString(MAP_FILE)).getAsJsonObject();
            for(JsonElement e:root.getAsJsonArray("arenas")){
                Arena a=GSON.fromJson(e,Arena.class);
                if(a.name()!=null&&a.scope()!=null&&a.scope().length()<512&&Double.isFinite(a.x())&&Double.isFinite(a.y())&&Double.isFinite(a.z())&&Float.isFinite(a.yaw())&&Math.abs(a.x())<=30_000_000&&Math.abs(a.z())<=30_000_000&&ARENAS.size()<128)ARENAS.put(a.scope()+"|"+safe(a.name()),a);
            }
            selectedArena=str(root,"selected","");
        }catch(Exception ignored){}
    }
    private static void saveMaps()throws Exception{
        Files.createDirectories(MAP_FILE.getParent());JsonObject j=new JsonObject();j.add("arenas",GSON.toJsonTree(ARENAS.values()));j.addProperty("selected",selectedArena);
        Path tmp=MAP_FILE.resolveSibling(MAP_FILE.getFileName()+".tmp");Files.writeString(tmp,GSON.toJson(j));
        try{Files.move(tmp,MAP_FILE,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}catch(AtomicMoveNotSupportedException e){Files.move(tmp,MAP_FILE,StandardCopyOption.REPLACE_EXISTING);}
    }
    private static Arena current(){loadMaps();Arena a=ARENAS.get(selectedArena);if(a!=null&&a.scope().equals(scope()))return a;return ARENAS.values().stream().filter(v->v.scope().equals(scope())).findFirst().orElse(null);}
    private static float snapYaw(float yaw){float cardinal=Math.round(yaw/90f)*90f;return Math.abs(cardinal-yaw)<=10f?cardinal:yaw;}
    private static Arena capture(String name,String warp){
        var c=Minecraft.getInstance();if(c.player==null||c.level==null)throw new IllegalStateException("Join the world first.");
        var p=c.player.getEyePosition(1f);return new Arena(safe(name),scope(),p.x,p.y,p.z,snapYaw(c.player.getYRot()),warp==null?"":warp);
    }
    private static int setArena(String name,boolean replace,FabricClientCommandSource src){
        try{loadMaps();name=safe(name);String k=key(name);Arena old=ARENAS.get(k);
            if(!replace&&old!=null)return message(src,"That ride exists. Use anchor to reposition it.",false);
            if(old==null&&ARENAS.size()>=128)return message(src,"Arena limit reached.",false);
            Arena a=capture(name,old==null?"":old.warp());String before=selectedArena;ARENAS.put(k,a);selectedArena=k;
            try{saveMaps();}catch(Exception ex){if(old==null)ARENAS.remove(k);else ARENAS.put(k,old);selectedArena=before;throw ex;}
            preview=true;return message(src,"Saved "+a.name()+". Face down the empty room while seated. Virtual track preview enabled.",true);
        }catch(Exception e){return message(src,"Could not save ride: "+e.getMessage(),false);}
    }
    static List<String> arenaNames(){loadMaps();return ARENAS.values().stream().filter(a->a.scope().equals(scope())).map(Arena::name).sorted(String.CASE_INSENSITIVE_ORDER).toList();}
    static boolean selectArena(String name){if(active())return false;loadMaps();String k=key(name);Arena a=ARENAS.get(k);if(a==null||!a.scope().equals(scope()))return false;String before=selectedArena;selectedArena=k;try{saveMaps();return true;}catch(Exception e){selectedArena=before;notice("Could not save selected arena.");return false;}}
    static String arenaName(){Arena a=current();return a==null?"Temporary practice seat":a.name();}
    static boolean warp(){Arena a=current();var p=Minecraft.getInstance().player;if(a==null||a.warp().isBlank()||p==null){notice("No warp set for this ride.");return false;}p.connection.sendCommand("warp "+a.warp());return true;}
    static void nextArena(){loadMaps();List<Arena> list=ARENAS.values().stream().filter(v->v.scope().equals(scope())).toList();if(list.isEmpty())return;int i=list.indexOf(current());selectedArena=key(list.get((i+1)%list.size()).name());}
    static boolean active(){return game!=null;}
    public static boolean muteDefaultMusic(){var mc=Minecraft.getInstance();return game!=null&&finishedAt==0&&world!=null&&world==mc.level&&mc.player!=null;}
    private static void loadTunings(){
        if(tuningsLoaded)return;tuningsLoaded=true;
        try{if(!Files.isRegularFile(TUNING_FILE)||Files.size(TUNING_FILE)>65536)return;
            JsonObject j=JsonParser.parseString(Files.readString(TUNING_FILE)).getAsJsonObject();
            for(var e:j.entrySet()){try{if(TUNINGS.size()>=128)break;JsonObject v=e.getValue().getAsJsonObject();TUNINGS.put(safe(e.getKey()),new RideTuning(v.get("offset").getAsInt(),v.get("speed").getAsInt()));}catch(Exception ignored){}}
        }catch(Exception ignored){}
    }
    private static RideTuning tuneFor(String id){loadTunings();return TUNINGS.getOrDefault(id,RideTuning.DEFAULT);}
    private static float safeLyricSize(float value,float fallback){return Float.isFinite(value)?Math.max(MIN_LYRIC_SIZE,Math.min(MAX_LYRIC_SIZE,value)):fallback;}
    private static void loadLyricSizes(){
        if(lyricSizesLoaded)return;lyricSizesLoaded=true;
        try{if(!Files.isRegularFile(LYRIC_SIZE_FILE,LinkOption.NOFOLLOW_LINKS)||Files.size(LYRIC_SIZE_FILE)>2048)return;
            JsonObject data=JsonParser.parseString(Files.readString(LYRIC_SIZE_FILE)).getAsJsonObject();
            if(data.has("flying"))flyingLyricSize=safeLyricSize(data.get("flying").getAsFloat(),DEFAULT_FLYING_SIZE);
            if(data.has("subtitle"))subtitleLyricSize=safeLyricSize(data.get("subtitle").getAsFloat(),DEFAULT_SUBTITLE_SIZE);
            if(data.has("leadMs"))flyingLyricLead=Math.max(RideLyrics.MIN_FLIGHT_LEAD,Math.min(RideLyrics.MAX_FLIGHT_LEAD,data.get("leadMs").getAsInt()));
        }catch(Exception ignored){}
    }
    private static int lyricSizeStatus(FabricClientCommandSource src){
        loadLyricSizes();return message(src,String.format(Locale.ROOT,"Flying lyrics %.2fx • fixed subtitles %.2fx • flying lead %dms. Size/subtitlesize 0.65–2.5; lead 1100–6000ms.",flyingLyricSize,subtitleLyricSize,flyingLyricLead),true);
    }
    private static int changeLyricSize(FabricClientCommandSource src,float scale,boolean fixed){
        loadLyricSizes();float requested=safeLyricSize(scale,fixed?DEFAULT_SUBTITLE_SIZE:DEFAULT_FLYING_SIZE);
        float previousFlying=flyingLyricSize,previousFixed=subtitleLyricSize;int previousLead=flyingLyricLead;
        if(fixed)subtitleLyricSize=requested;else flyingLyricSize=requested;
        if(!saveLyricSizes()){flyingLyricSize=previousFlying;subtitleLyricSize=previousFixed;flyingLyricLead=previousLead;return message(src,"Could not save lyric size; previous scale kept.",false);}
        return message(src,String.format(Locale.ROOT,"%s size %.2fx saved. Song, notes, HUD and timing unchanged.",fixed?"Fixed subtitle":"Flying lyric",requested),true);
    }
    private static int changeLyricLead(FabricClientCommandSource src,int ms){
        loadLyricSizes();int previous=flyingLyricLead;flyingLyricLead=Math.max(RideLyrics.MIN_FLIGHT_LEAD,Math.min(RideLyrics.MAX_FLIGHT_LEAD,ms));
        if(!saveLyricSizes()){flyingLyricLead=previous;return message(src,"Could not save lyric distance; previous value kept.",false);}
        return message(src,"Flying lyrics now appear up to "+flyingLyricLead+"ms before the cue; arrival timing, subtitles and notes are unchanged.",true);
    }
    private static boolean saveLyricSizes(){
        Path tmp=null;
        try{JsonObject data=new JsonObject();data.addProperty("flying",flyingLyricSize);data.addProperty("subtitle",subtitleLyricSize);data.addProperty("leadMs",flyingLyricLead);
            Files.createDirectories(LYRIC_SIZE_FILE.getParent());tmp=Files.createTempFile(LYRIC_SIZE_FILE.getParent(),"ride-lyric-size-",".tmp");
            Files.writeString(tmp,GSON.toJson(data));try{Files.move(tmp,LYRIC_SIZE_FILE,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}catch(AtomicMoveNotSupportedException ex){Files.move(tmp,LYRIC_SIZE_FILE,StandardCopyOption.REPLACE_EXISTING);}
        }catch(Exception ex){return false;}
        finally{if(tmp!=null)try{Files.deleteIfExists(tmp);}catch(IOException ignored){}}
        return true;
    }
    private static void loadLyricOffsets(){
        if(lyricOffsetsLoaded)return;lyricOffsetsLoaded=true;
        try{if(!Files.isRegularFile(LYRIC_OFFSET_FILE)||Files.size(LYRIC_OFFSET_FILE)>65536)return;
            var data=JsonParser.parseString(Files.readString(LYRIC_OFFSET_FILE)).getAsJsonObject();
            for(var entry:data.entrySet())try{
                if(LYRIC_OFFSETS.size()>=128)break;
                int offset=entry.getValue().getAsInt();
                if(offset>=-MAX_LYRIC_OFFSET&&offset<=MAX_LYRIC_OFFSET&&offset!=0)LYRIC_OFFSETS.put(safe(entry.getKey()),offset);
            }catch(RuntimeException ignored){}
        }catch(Exception ignored){}
    }
    private static String lyricOffsetSong(){return game==null?selectedSong:game.chart().id();}
    private static int lyricOffsetFor(String id){loadLyricOffsets();return LYRIC_OFFSETS.getOrDefault(id,0);}
    private static void loadLyricChannels(){
        if(lyricChannelsLoaded)return;lyricChannelsLoaded=true;
        try{if(!Files.isRegularFile(LYRIC_CHANNEL_OFFSET_FILE,LinkOption.NOFOLLOW_LINKS)||Files.size(LYRIC_CHANNEL_OFFSET_FILE)>65536)return;
            JsonObject data=JsonParser.parseString(Files.readString(LYRIC_CHANNEL_OFFSET_FILE)).getAsJsonObject();
            for(var entry:data.entrySet())try{
                if(CHANNEL_OFFSETS.size()>=128)break;
                JsonObject pair=entry.getValue().getAsJsonObject();
                int flying=pair.has("flying")?pair.get("flying").getAsInt():0,subtitle=pair.has("subtitle")?pair.get("subtitle").getAsInt():0;
                if(Math.abs((long)flying)<=MAX_LYRIC_OFFSET&&Math.abs((long)subtitle)<=MAX_LYRIC_OFFSET&&(flying!=0||subtitle!=0))
                    CHANNEL_OFFSETS.put(safe(entry.getKey()),new LyricChannelOffsets(flying,subtitle));
            }catch(RuntimeException ignored){}
        }catch(Exception ignored){}
    }
    private static LyricChannelOffsets lyricChannels(String id){
        loadLyricChannels();return CHANNEL_OFFSETS.getOrDefault(id,new LyricChannelOffsets(0,0));
    }
    private static int effectiveLyricOffset(String id,boolean fixed){
        LyricChannelOffsets pair=lyricChannels(id);return lyricOffsetFor(id)+(fixed?pair.subtitle():pair.flying());
    }
    private static long lyricTime(long elapsed,boolean fixed){
        String id=lyricOffsetSong();LyricChannelOffsets pair=lyricChannels(id);
        return RideLyrics.offsetTime(elapsed,lyricOffsetFor(id),fixed?pair.subtitle():pair.flying());
    }
    private static int changeLyricChannel(FabricClientCommandSource src,int requested,boolean fixed){
        if(SONGS.isEmpty())reloadSongs();String id=lyricOffsetSong();Song song=SONGS.get(id);if(song==null)return message(src,"Select a song in Rhythm Ride first.",false);
        if(Math.abs((long)requested)>MAX_LYRIC_OFFSET)return message(src,"Channel offset must stay between -60000 and +60000 ms.",false);
        LyricChannelOffsets previous=lyricChannels(id),next=fixed?new LyricChannelOffsets(previous.flying(),requested):new LyricChannelOffsets(requested,previous.subtitle());
        if(previous.equals(next))return lyricOffsetStatus(src);
        if(!CHANNEL_OFFSETS.containsKey(id)&&CHANNEL_OFFSETS.size()>=128)return message(src,"Maximum 128 song channel adjustments saved; reset an existing channel first.",false);
        if(next.flying()==0&&next.subtitle()==0)CHANNEL_OFFSETS.remove(id);else CHANNEL_OFFSETS.put(id,next);
        Path temp=null;
        try{JsonObject data=new JsonObject();CHANNEL_OFFSETS.forEach((key,value)->{JsonObject pair=new JsonObject();pair.addProperty("flying",value.flying());pair.addProperty("subtitle",value.subtitle());data.add(key,pair);});
            Files.createDirectories(LYRIC_CHANNEL_OFFSET_FILE.getParent());temp=Files.createTempFile(LYRIC_CHANNEL_OFFSET_FILE.getParent(),"ride-lyric-channels-",".tmp");
            Files.writeString(temp,GSON.toJson(data));try{Files.move(temp,LYRIC_CHANNEL_OFFSET_FILE,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}catch(AtomicMoveNotSupportedException ex){Files.move(temp,LYRIC_CHANNEL_OFFSET_FILE,StandardCopyOption.REPLACE_EXISTING);}
        }catch(Exception ex){if(previous.flying()==0&&previous.subtitle()==0)CHANNEL_OFFSETS.remove(id);else CHANNEL_OFFSETS.put(id,previous);return message(src,"Could not save lyric channel offset; previous timing kept.",false);}
        finally{if(temp!=null)try{Files.deleteIfExists(temp);}catch(IOException ignored){}}
        return message(src,"Saved "+song.title()+" "+(fixed?"fixed subtitle":"flying lyric")+" adjustment "+lyricOffsetLabel(requested)+" • effective "+lyricOffsetLabel(effectiveLyricOffset(id,fixed))+". Other channel, notes and audio untouched.",true);
    }
    private static String lyricOffsetLabel(int offset){return (offset>0?"+":"")+offset+" ms"+(offset<0?" (earlier)":offset>0?" (later)":"");}
    private static int lyricOffsetStatus(FabricClientCommandSource src){
        if(SONGS.isEmpty())reloadSongs();String id=lyricOffsetSong();Song song=SONGS.get(id);
        if(song==null)return message(src,"Select a song in Rhythm Ride first.",false);
        LyricChannelOffsets pair=lyricChannels(id);
        return message(src,song.title()+" shared "+lyricOffsetLabel(lyricOffsetFor(id))+" • flying "+lyricOffsetLabel(pair.flying())+" (effective "+lyricOffsetLabel(effectiveLyricOffset(id,false))+") • fixed "+lyricOffsetLabel(pair.subtitle())+" (effective "+lyricOffsetLabel(effectiveLyricOffset(id,true))+"). Negative earlier, positive later.",true);
    }
    private static int changeLyricOffset(FabricClientCommandSource src,int amount,boolean relative){
        if(SONGS.isEmpty())reloadSongs();String id=lyricOffsetSong();Song song=SONGS.get(id);
        if(song==null)return message(src,"Select a song in Rhythm Ride first.",false);
        int previous=lyricOffsetFor(id);long requested=relative?(long)previous+amount:amount;
        if(requested< -MAX_LYRIC_OFFSET||requested>MAX_LYRIC_OFFSET)return message(src,"Lyric offset must stay between -60000 and +60000 ms.",false);
        int offset=(int)requested;if(offset==previous)return lyricOffsetStatus(src);
        if(previous==0&&offset!=0&&LYRIC_OFFSETS.size()>=128)return message(src,"Maximum 128 saved song offsets reached; reset an existing song offset first.",false);
        if(offset==0)LYRIC_OFFSETS.remove(id);else LYRIC_OFFSETS.put(id,offset);
        Path temp=null;
        try{
            JsonObject data=new JsonObject();LYRIC_OFFSETS.forEach(data::addProperty);
            Files.createDirectories(LYRIC_OFFSET_FILE.getParent());temp=Files.createTempFile(LYRIC_OFFSET_FILE.getParent(),"ride-lyric-offsets",".tmp");
            Files.writeString(temp,GSON.toJson(data));
            try{Files.move(temp,LYRIC_OFFSET_FILE,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}catch(AtomicMoveNotSupportedException ex){Files.move(temp,LYRIC_OFFSET_FILE,StandardCopyOption.REPLACE_EXISTING);}
        }catch(Exception ex){
            if(previous==0)LYRIC_OFFSETS.remove(id);else LYRIC_OFFSETS.put(id,previous);
            return message(src,"Could not save lyric offset; previous timing kept.",false);
        }finally{if(temp!=null)try{Files.deleteIfExists(temp);}catch(IOException ignored){}}
        return message(src,"Saved "+song.title()+" lyric offset "+lyricOffsetLabel(offset)+". Flying lyrics and fixed subtitles updated; notes/audio unaffected.",true);
    }
    static String tuningLabel(){if(SONGS.isEmpty())reloadSongs();return "Offset "+tuneFor(selectedSong).label()+" • CALIBRATE to adjust";}
    static boolean recordChart(Difficulty d){
        if(!PartyGamesClient.authorizedDeveloper()){notice("Admin only.");return false;}
        if(SONGS.isEmpty())reloadSongs();Song s=SONGS.get(selectedSong);
        if(s==null||s.charts().containsKey(d)){notice("Choose a difficulty which has no chart yet.");return false;}
        if(s.audio().isBlank()){notice("This song has no supplied playback audio to record against.");return false;}
        if(!launch(availableDifficulty(Difficulty.NORMAL),false))return false;
        recording=true;recordingDifficulty=d;RECORDED.clear();calibrationKeys=0;return true;
    }
    /** A timing-only listening session: selected local audio, one common marker per line. */
    private static boolean recordLyrics(){
        var mc=Minecraft.getInstance();if(mc.player==null||mc.level==null){notice("Enter a world first.");return false;}
        if(lyricMarkers!=null||calibrating||recording||game!=null&&finishedAt==0){notice("Save or stop your current ride first.");return false;}
        if(game!=null)stop(false);
        if(PartyGameLeave.anyGame()){notice("Leave the other minigame first.");return false;}
        if(SONGS.isEmpty())reloadSongs();Song song=SONGS.get(selectedSong);
        if(song==null||song.audio().isBlank()){notice("The selected song has no supplied playback audio.");return false;}
        try{
            var markers=new RideLyricMarkers(song.id(),song.title(),song.artist(),song.duration());
            // Do not require a saved cart seat, and do not leave an altered FOV for audio-only work.
            stop(false);install(song,availableDifficulty(Difficulty.NORMAL),capture("lyric-timing",""),"","",System.currentTimeMillis()+COUNTDOWN_MS);
            restoreRideFov(mc);lyricMarkers=markers;lyricAudioStartNano=0;
            notice("Lyric timing: click either mouse button once at the START of each sung line. Enter or /ride savelyrics saves.");return true;
        }catch(RuntimeException ex){stop(false);notice("Could not start lyric timing.");return false;}
    }
    private static long lyricElapsed(){return lyricAudioStartNano==0?-1:Math.max(0,(PAUSE_CLOCK.now(System.nanoTime())-lyricAudioStartNano)/1_000_000L);}
    private static boolean saveLyrics(){
        if(lyricMarkers==null){notice("Start with /ride recordlyrics.");return false;}
        if(lyricMarkers.empty()){notice("Tap at least one lyric line before saving.");return false;}
        try{
            Path path=lyricMarkers.save(CHART_DIR);int count=lyricMarkers.size();
            stop(false);noticePath("Saved "+count+" lyric-line timings. Upload: ",path,". Song audio, chart and LRC were not changed.");return true;
        }catch(Exception ex){notice("Lyric timings not saved: "+ex.getMessage());return false;}
    }
    private static int lyricRecordStatus(FabricClientCommandSource src){
        return lyricMarkers==null?message(src,"No lyric timing recording. /ride recordlyrics",false):
            message(src,"Recording "+lyricMarkers.title()+" • "+lyricMarkers.size()+" line markers"+(lyricMarkers.last()>=0?" • last "+lyricMarkers.last()+" ms":"")+". Enter or /ride savelyrics.",true);
    }
    private static Song selectedLyricSong(){if(SONGS.isEmpty())reloadSongs();return SONGS.get(selectedSong);}
    private static boolean canReplaceDraft(FabricClientCommandSource src){
        if(lyricDraft!=null&&lyricDraft.dirty()){message(src,"Unsaved lyric text exists. Save it or explicitly /ride lyrics clear before replacing the draft.",false);return false;}return true;
    }
    private static int draftStatus(FabricClientCommandSource src){
        var d=lyricDraft;if(d==null)return message(src,"No lyric draft. /ride lyrics convert expertplus, /ride lyrics markers, or /ride lyrics load.",false);
        if(d.atEnd())return message(src,d.title()+" • reached end • "+d.resolved()+"/"+d.size()+" marked ("+d.filled()+" text lines). /ride lyrics prev to revisit; /ride lyrics save when complete.",true);
        String text=d.currentText()==null?"[awaiting text]":d.currentText().isBlank()?"[skipped]":d.currentText();
        boolean last=d.cursor()+1==d.size();String next=last?"end of song "+RideLyricDraft.time(d.duration()):RideLyricDraft.time(d.nextTime());
        src.sendFeedback(Component.literal("§e"+d.title()+" • CUE "+(d.cursor()+1)+"/"+d.size()+" • "+RideLyricDraft.time(d.currentTime())+" → "+next));
        src.sendFeedback(Component.literal("§f"+text+" §7• "+d.resolved()+"/"+d.size()+" marked"));
        return 1;
    }
    private static RideLyricDraft draftFromChart(Song song,String key)throws Exception{
        Path local=CHART_DIR.resolve(song.id()+".json");
        if(!Files.isRegularFile(local)||Files.size(local)>2_000_000)throw new IOException("No local recorded chart for "+song.id()+". Record or select your saved difficulty first.");
        JsonObject raw=JsonParser.parseString(Files.readString(local)).getAsJsonObject();
        if(raw.get("durationMs").getAsLong()!=song.duration())throw new IllegalArgumentException("Local chart duration changed.");
        JsonObject charts=raw.getAsJsonObject("charts");JsonArray notes=charts==null?null:charts.getAsJsonArray(key);
        if(notes==null||notes.isEmpty()||notes.size()>5000)throw new IOException("No local "+key+" timestamps found.");
        var times=new ArrayList<Long>();for(var item:notes)times.add(item.getAsJsonObject().get("ms").getAsLong());
        return RideLyricDraft.fromTimes(song.id(),song.title(),song.duration(),times);
    }
    private static int convertLyrics(FabricClientCommandSource src,String difficulty){
        if(!canReplaceDraft(src))return 0;Song song=selectedLyricSong();if(song==null)return message(src,"Select a song first.",false);
        try{
            String key=Difficulty.parse(difficulty.replace("+","plus").replace("_","")).name().toLowerCase(Locale.ROOT);
            lyricDraft=draftFromChart(song,key);
            src.sendFeedback(Component.literal("§aConverted local "+key+" timestamps into "+lyricDraft.size()+" lyric-line cues. Chart and audio unchanged. Use /rhythm ride lyrics editor."));
            return draftStatus(src);
        }catch(Exception ex){return message(src,"Could not convert timestamps: "+ex.getMessage(),false);}
    }
    private static long markerFileTime(Path path){try{return Files.getLastModifiedTime(path).toMillis();}catch(Exception ex){return 0;}}
    private static RideLyricDraft draftFromMarkers(Song song)throws Exception{
        if(!Files.isDirectory(CHART_DIR))throw new IOException("No lyric marker exports found.");
        Path file;try(var stream=Files.list(CHART_DIR)){file=stream.filter(p->{String n=p.getFileName().toString();return Files.isRegularFile(p)&&n.startsWith(song.id()+".lyric-timings")&&n.endsWith(".json");}).max(Comparator.comparingLong(PartyRhythmRide::markerFileTime)).orElse(null);}
        if(file==null||Files.size(file)>128_000)throw new IOException("No valid recorder marker file for "+song.id()+".");
        var root=JsonParser.parseString(Files.readString(file)).getAsJsonObject();
        if(root.get("version").getAsInt()!=1||!root.get("songId").getAsString().equals(song.id())||root.get("durationMs").getAsLong()!=song.duration())throw new IllegalArgumentException("Marker song or duration does not match selection.");
        var values=root.getAsJsonArray("markersMs");if(values==null||values.size()>RideLyricMarkers.MAX_MARKERS)throw new IllegalArgumentException("Invalid marker list");
        var times=new ArrayList<Long>();for(var v:values)times.add(v.getAsLong());
        return RideLyricDraft.fromTimes(song.id(),song.title(),song.duration(),times);
    }
    private static int loadMarkers(FabricClientCommandSource src){
        if(!canReplaceDraft(src))return 0;Song song=selectedLyricSong();if(song==null)return message(src,"Select a song first.",false);
        try{lyricDraft=draftFromMarkers(song);src.sendFeedback(Component.literal("§aLoaded "+lyricDraft.size()+" recorded line starts. Use /rhythm ride lyrics editor."));return draftStatus(src);}
        catch(Exception ex){return message(src,"Could not load marker export: "+ex.getMessage(),false);}
    }
    private static int loadExistingLyrics(FabricClientCommandSource src){
        if(!canReplaceDraft(src))return 0;Song song=selectedLyricSong();if(song==null)return message(src,"Select a song first.",false);
        try{
            Path file=CHART_DIR.resolve(song.id()+".lrc");
            if(!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS)||Files.size(file)>65536)return message(src,"No local LRC for "+song.id()+".",false);
            var cues=RideLyrics.parse(Files.readString(file));if(cues.isEmpty())return message(src,"LRC contains no valid timed lines.",false);
            lyricDraft=RideLyricDraft.fromCues(song.id(),song.title(),song.duration(),cues);return draftStatus(src);
        }catch(Exception ex){return message(src,"Could not load captions: "+ex.getMessage(),false);}
    }
    private static int editLyric(FabricClientCommandSource src,String text){
        if(lyricDraft==null)return draftStatus(src);
        if(!lyricDraft.edit(text))return message(src,"Select an existing cue and enter 1–180 characters of plain lyric text.",false);
        return draftStatus(src);
    }
    private static int saveDraft(FabricClientCommandSource src,boolean replace){
        if(lyricDraft==null)return draftStatus(src);
        try{
            var saved=lyricDraft.save(CHART_DIR,replace);
            pathMessage(src,"Saved "+lyricDraft.filled()+" user-supplied timed lines: ",saved.file(),"",true);
            if(saved.backup()!=null)pathMessage(src,"Previous captions backed up: ",saved.backup(),"",true);
            return 1;
        }catch(FileAlreadyExistsException ex){return message(src,"Existing LRC not changed. /ride lyrics save replace explicitly backs it up then replaces it, or /ride lyrics load edits the existing file.",false);}
        catch(Exception ex){return message(src,"Could not save captions: "+ex.getMessage(),false);}
    }
    private static int listenCue(FabricClientCommandSource src){
        var d=lyricDraft;if(d==null||d.atEnd())return draftStatus(src);
        if(game!=null&&finishedAt==0)return message(src,"Stop the current song/recording before listening to one cue.",false);
        if(game!=null)stop(false);if(PartyGameLeave.anyGame())return message(src,"Leave the other experience first.",false);
        if(SONGS.isEmpty())reloadSongs();Song song=SONGS.get(d.id());
        if(song==null||song.audio().isBlank())return message(src,"The draft song has no supplied playback audio.",false);
        long from=Math.max(0,d.currentTime()-350),next=d.cursor()+1<d.size()?d.nextTime():d.currentTime()+3000;
        long to=Math.min(d.duration(),Math.min(next+450,from+RideLyricCueAudio.MAX_EXCERPT_MS));
        if(to<=from)return message(src,"Cue falls outside the audio duration.",false);
        draftStatus(src);
        return RideLyricCueAudio.listen(song.audio(),from,to,PartyRhythmRide::notice)?1:0;
    }
    private static int previewLyrics(FabricClientCommandSource src){
        var mc=Minecraft.getInstance();if(mc.player==null||mc.level==null)return message(src,"Enter a world first.",false);
        if(lyricMarkers!=null||calibrating||recording||game!=null&&finishedAt==0)return message(src,"Save or stop the current recording/ride first.",false);
        if(game!=null)stop(false);if(PartyGameLeave.anyGame())return message(src,"Leave the other experience first.",false);
        Song song=selectedLyricSong();
        if(song==null||song.audio().isBlank())return message(src,"No supplied playback audio for this song.",false);
        var cues=lyricDraft!=null&&lyricDraft.id().equals(song.id())?lyricDraft.cues():lyricsFor(song.id());if(cues.isEmpty())return message(src,"Add lyric text to at least one cue first.",false);
        try{
            Difficulty d=song.charts().containsKey(Difficulty.NORMAL)?Difficulty.NORMAL:song.charts().keySet().stream().min(Comparator.comparingInt(Difficulty::ordinal)).orElseThrow();
            stop(false);install(song,d,capture("lyric-preview",""),"","",System.currentTimeMillis()+COUNTDOWN_MS);
            restoreRideFov(mc);lyricPreview=true;lyrics=cues;displayLyrics=RideLyricPhrases.prepare(cues,song.duration());lyricAudioStartNano=0;
            return message(src,"Previewing "+song.title()+" with "+cues.size()+" supplied timed lines. No gameplay notes. /ride stop ends preview.",true);
        }catch(RuntimeException ex){stop(false);return message(src,"Could not start audio preview.",false);}
    }
    /** Read-only sources for the editing screen. Gameplay chart JSON is never written. */
    static RideLyricDraft editorDraft(){return lyricDraft;}
    static String editorSongTitle(){Song song=selectedLyricSong();return song==null?"No song selected":song.title();}
    record LyricEditorResult(boolean ok,boolean confirmReplace,String text){}
    static LyricEditorResult editorLoad(String kind){
        if(lyricDraft!=null&&lyricDraft.dirty())return new LyricEditorResult(false,false,"Save the current draft before replacing its timing source.");
        Song song=selectedLyricSong();if(song==null)return new LyricEditorResult(false,false,"Select a song first.");
        try{
            RideLyricDraft next=switch(kind){
                case "captions"->{var cues=lyricsFor(song.id());if(cues.isEmpty())throw new IOException("No supplied timed lyrics for this song.");yield RideLyricDraft.fromCues(song.id(),song.title(),song.duration(),cues);}
                case "markers"->draftFromMarkers(song);
                case "expertplus"->draftFromChart(song,"expertplus");
                default->throw new IOException("Unknown timing source.");
            };
            lyricDraft=next;return new LyricEditorResult(true,false,"Loaded "+next.size()+" cues. Original notes/audio unchanged.");
        }catch(Exception ex){return new LyricEditorResult(false,false,String.valueOf(ex.getMessage()));}
    }
    static LyricEditorResult editorSave(boolean replace){
        var draft=lyricDraft;if(draft==null)return new LyricEditorResult(false,false,"No lyric draft.");
        try{var saved=draft.save(CHART_DIR,replace);return new LyricEditorResult(true,false,"Saved "+draft.filled()+" lines to "+saved.file().getFileName()+(saved.backup()==null?".":" • previous LRC backed up."));}
        catch(FileAlreadyExistsException ex){return new LyricEditorResult(false,true,"Existing LRC unchanged. Choose Replace + backup to save over it.");}
        catch(Exception ex){return new LyricEditorResult(false,false,String.valueOf(ex.getMessage()));}
    }
    static boolean editorListen(boolean leadIn,Consumer<String> report){
        var d=lyricDraft;if(d==null||d.atEnd()){report.accept("Select a lyric cue first.");return false;}
        if(game!=null&&finishedAt==0||PartyGameLeave.anyGame()){report.accept("Stop the current game before local cue playback.");return false;}
        if(game!=null)stop(false);if(SONGS.isEmpty())reloadSongs();Song song=SONGS.get(d.id());
        if(song==null||song.audio().isBlank()){report.accept("No supplied local audio for this song.");return false;}
        long from=Math.max(0,d.currentTime()-(leadIn?5000:350)),next=d.cursor()+1<d.size()?d.nextTime():d.currentTime()+3000;
        long to=Math.min(d.duration(),Math.min(Math.max(next+450,d.currentTime()+500),from+RideLyricCueAudio.MAX_EXCERPT_MS));
        if(to<=from){report.accept("Cue falls outside the supplied audio duration.");return false;}
        return RideLyricCueAudio.listen(song.audio(),from,to,report);
    }
    private static int openLyricEditor(FabricClientCommandSource src){
        var mc=Minecraft.getInstance();if(mc.player==null||mc.level==null)return message(src,"Enter a world first.",false);
        if(lyricMarkers!=null||calibrating||recording||game!=null&&finishedAt==0)return message(src,"Stop or save your current ride/recording before opening the editor.",false);
        if(game!=null)stop(false);if(PartyGameLeave.anyGame())return message(src,"Leave the other experience first.",false);
        Song song=selectedLyricSong();if(song==null)return message(src,"Select a song first.",false);
        RideLyricCueAudio.stop();String status="Choose a timing source to begin.";
        // Resume an unsaved draft even if the menu now has another song selected.
        if(lyricDraft!=null&&!lyricDraft.id().equals(song.id())&&!lyricDraft.dirty())lyricDraft=null;
        if(lyricDraft==null){
            var loaded=editorLoad("captions");if(!loaded.ok())loaded=editorLoad("markers");
            if(loaded.ok())status=loaded.text();
        }else status=lyricDraft.id().equals(song.id())?"Current draft resumed.":"Resumed unsaved draft for "+lyricDraft.title()+".";
        String feedback=status;mc.execute(()->mc.gui.setScreen(new PartyRhythmRideLyricScreen(feedback)));
        return 1;
    }
    private static LiteralArgumentBuilder<FabricClientCommandSource> lyricEditorCommands(){
        return ClientCommands.literal("lyrics").executes(c->draftStatus(c.getSource()))
            .then(ClientCommands.literal("editor").executes(c->openLyricEditor(c.getSource())))
            .then(ClientCommands.literal("menu").executes(c->openLyricEditor(c.getSource())))
            .then(ClientCommands.literal("size").executes(c->lyricSizeStatus(c.getSource()))
                .then(ClientCommands.argument("scale",com.mojang.brigadier.arguments.FloatArgumentType.floatArg(MIN_LYRIC_SIZE,MAX_LYRIC_SIZE)).executes(c->changeLyricSize(c.getSource(),com.mojang.brigadier.arguments.FloatArgumentType.getFloat(c,"scale"),false)))
                .then(ClientCommands.literal("reset").executes(c->changeLyricSize(c.getSource(),DEFAULT_FLYING_SIZE,false))))
            .then(ClientCommands.literal("subtitlesize").executes(c->lyricSizeStatus(c.getSource()))
                .then(ClientCommands.argument("scale",com.mojang.brigadier.arguments.FloatArgumentType.floatArg(MIN_LYRIC_SIZE,MAX_LYRIC_SIZE)).executes(c->changeLyricSize(c.getSource(),com.mojang.brigadier.arguments.FloatArgumentType.getFloat(c,"scale"),true)))
                .then(ClientCommands.literal("reset").executes(c->changeLyricSize(c.getSource(),DEFAULT_SUBTITLE_SIZE,true))))
            .then(ClientCommands.literal("lead").executes(c->lyricSizeStatus(c.getSource()))
                .then(ClientCommands.argument("ms",com.mojang.brigadier.arguments.IntegerArgumentType.integer(RideLyrics.MIN_FLIGHT_LEAD,RideLyrics.MAX_FLIGHT_LEAD)).executes(c->changeLyricLead(c.getSource(),com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c,"ms"))))
                .then(ClientCommands.literal("reset").executes(c->changeLyricLead(c.getSource(),RideLyrics.DEFAULT_FLIGHT_LEAD))))
            .then(ClientCommands.literal("distance").executes(c->lyricSizeStatus(c.getSource()))
                .then(ClientCommands.argument("ms",com.mojang.brigadier.arguments.IntegerArgumentType.integer(RideLyrics.MIN_FLIGHT_LEAD,RideLyrics.MAX_FLIGHT_LEAD)).executes(c->changeLyricLead(c.getSource(),com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c,"ms"))))
                .then(ClientCommands.literal("reset").executes(c->changeLyricLead(c.getSource(),RideLyrics.DEFAULT_FLIGHT_LEAD))))
            .then(ClientCommands.literal("flyingoffset").executes(c->lyricOffsetStatus(c.getSource()))
                .then(ClientCommands.argument("ms",com.mojang.brigadier.arguments.IntegerArgumentType.integer(-MAX_LYRIC_OFFSET,MAX_LYRIC_OFFSET)).executes(c->changeLyricChannel(c.getSource(),com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c,"ms"),false)))
                .then(ClientCommands.literal("reset").executes(c->changeLyricChannel(c.getSource(),0,false))))
            .then(ClientCommands.literal("subtitleoffset").executes(c->lyricOffsetStatus(c.getSource()))
                .then(ClientCommands.argument("ms",com.mojang.brigadier.arguments.IntegerArgumentType.integer(-MAX_LYRIC_OFFSET,MAX_LYRIC_OFFSET)).executes(c->changeLyricChannel(c.getSource(),com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c,"ms"),true)))
                .then(ClientCommands.literal("reset").executes(c->changeLyricChannel(c.getSource(),0,true))))
            .then(ClientCommands.literal("offset").executes(c->lyricOffsetStatus(c.getSource()))
                .then(ClientCommands.argument("ms",com.mojang.brigadier.arguments.IntegerArgumentType.integer(-MAX_LYRIC_OFFSET,MAX_LYRIC_OFFSET)).executes(c->changeLyricOffset(c.getSource(),com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c,"ms"),false)))
                .then(ClientCommands.literal("reset").executes(c->changeLyricOffset(c.getSource(),0,false))))
            .then(ClientCommands.literal("nudge").then(ClientCommands.argument("ms",com.mojang.brigadier.arguments.IntegerArgumentType.integer(-MAX_LYRIC_OFFSET,MAX_LYRIC_OFFSET)).executes(c->changeLyricOffset(c.getSource(),com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c,"ms"),true))))
            .then(ClientCommands.literal("resetoffset").executes(c->changeLyricOffset(c.getSource(),0,false)))
            .then(ClientCommands.literal("offsetstatus").executes(c->lyricOffsetStatus(c.getSource())))
            .then(ClientCommands.literal("convert").then(ClientCommands.argument("difficulty",StringArgumentType.word()).suggests((c,b)->net.minecraft.commands.SharedSuggestionProvider.suggest(List.of("easy","normal","hard","expert","expertplus"),b)).executes(c->convertLyrics(c.getSource(),StringArgumentType.getString(c,"difficulty")))))
            .then(ClientCommands.literal("markers").executes(c->loadMarkers(c.getSource())))
            .then(ClientCommands.literal("load").executes(c->loadExistingLyrics(c.getSource())))
            .then(ClientCommands.literal("edit").then(ClientCommands.argument("text",StringArgumentType.greedyString()).executes(c->editLyric(c.getSource(),StringArgumentType.getString(c,"text")))))
            .then(ClientCommands.literal("next").executes(c->{if(lyricDraft!=null)lyricDraft.next();return draftStatus(c.getSource());}))
            .then(ClientCommands.literal("prev").executes(c->{if(lyricDraft!=null)lyricDraft.prev();return draftStatus(c.getSource());}))
            .then(ClientCommands.literal("goto").then(ClientCommands.argument("cue",com.mojang.brigadier.arguments.IntegerArgumentType.integer(1,1000)).executes(c->{if(lyricDraft==null)return draftStatus(c.getSource());if(!lyricDraft.go(com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c,"cue")))return message(c.getSource(),"Cue index out of range.",false);return draftStatus(c.getSource());})))
            .then(ClientCommands.literal("skip").executes(c->{if(lyricDraft!=null)lyricDraft.skip();return draftStatus(c.getSource());}))
            .then(ClientCommands.literal("status").executes(c->draftStatus(c.getSource())))
            .then(ClientCommands.literal("listen").executes(c->listenCue(c.getSource())))
            .then(ClientCommands.literal("stoplisten").executes(c->{RideLyricCueAudio.stop();return message(c.getSource(),"Cue audio stopped.",true);}))
            .then(ClientCommands.literal("preview").executes(c->previewLyrics(c.getSource())))
            .then(ClientCommands.literal("save").executes(c->saveDraft(c.getSource(),false)).then(ClientCommands.literal("replace").executes(c->saveDraft(c.getSource(),true))))
            .then(ClientCommands.literal("clear").executes(c->{lyricDraft=null;RideLyricCueAudio.stop();return message(c.getSource(),"Unsaved draft cleared; chart and existing LRC unchanged.",true);}));
    }
    private static JsonObject sourceChart(String id)throws Exception{
        Path local=CHART_DIR.resolve(id+".json");
        if(Files.isRegularFile(local)){if(Files.size(local)>2_000_000)throw new IllegalArgumentException("Chart file too large");return JsonParser.parseString(Files.readString(local)).getAsJsonObject();}
        var resource=Minecraft.getInstance().getResourceManager().getResource(Identifier.fromNamespaceAndPath(MOD,"ride/"+id+".json"));
        if(resource.isEmpty())throw new IllegalArgumentException("Original song chart not found.");
        try(var reader=new InputStreamReader(resource.get().open(),StandardCharsets.UTF_8)){return JsonParser.parseReader(reader).getAsJsonObject();}
    }
    private static void saveRecording(){
        if(!recording||game==null||recordingDifficulty==null)return;
        if(RECORDED.isEmpty()){notice("Record at least one hit before saving.");return;}
        String id=game.chart().id(),key=recordingDifficulty.name().toLowerCase(Locale.ROOT);
        try{
            JsonObject root=sourceChart(id);JsonObject charts=root.getAsJsonObject("charts");
            if(charts.has(key))throw new IllegalStateException("That difficulty already exists. Its chart has not been replaced.");
            if(root.get("durationMs").getAsLong()!=game.chart().durationMs())throw new IllegalStateException("Source chart changed while recording.");
            JsonArray hits=new JsonArray();for(var n:RECORDED.stream().sorted(Comparator.comparingLong(RhythmEngine.Note::ms).thenComparingInt(RhythmEngine.Note::lane)).toList()){
                JsonObject note=new JsonObject();note.addProperty("ms",n.ms());note.addProperty("side",n.lane());hits.add(note);
            }
            charts.add(key,hits);JsonArray made=root.has("recordedDifficulties")&&root.get("recordedDifficulties").isJsonArray()?root.getAsJsonArray("recordedDifficulties"):new JsonArray();
            if(!root.has("recordedDifficulties")||!root.get("recordedDifficulties").isJsonArray())root.add("recordedDifficulties",made);
            made.add(key);
            Files.createDirectories(CHART_DIR);Path file=CHART_DIR.resolve(id+".json"),tmp=CHART_DIR.resolve(id+".json.recording.tmp");
            Files.writeString(tmp,GSON.toJson(root));try{Files.move(tmp,file,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}catch(AtomicMoveNotSupportedException ex){Files.move(tmp,file,StandardCopyOption.REPLACE_EXISTING);}
            int count=RECORDED.size();stop(false);reloadSongs();selectedSong=id;notice("Saved "+count+" hits for "+selectedTitle()+" • "+key+". Original difficulties unchanged.");
        }catch(Exception ex){notice("Recording not saved: "+ex.getMessage());}
    }
    private static void recordHit(int side,long time){
        if(time<0||game==null||time>game.chart().durationMs()||RECORDED.size()>=5000)return;
        for(int i=RECORDED.size()-1;i>=0;i--){var prev=RECORDED.get(i);if(time-prev.ms()>=35)break;if(prev.lane()==side)return;}
        RECORDED.add(new RhythmEngine.Note(time,side));BURSTS.add(new Burst(side,time,true));if(BURSTS.size()>24)BURSTS.remove(0);
    }
    static boolean calibrate(Difficulty d){
        if(!PartyGamesClient.authorizedDeveloper()){notice("Admin only.");return false;}
        if(!launch(d,false))return false;calibrating=true;calibrationKeys=0;return true;
    }
    private static void saveCalibration(){
        if(!calibrating||game==null)return;
        String id=game.chart().id(),title=game.chart().title();RideTuning previous=TUNINGS.put(id,tuning);
        try{
            JsonObject j=new JsonObject();for(var e:TUNINGS.entrySet()){JsonObject value=new JsonObject();value.addProperty("offset",e.getValue().offsetMs());value.addProperty("speed",e.getValue().speedPercent());j.add(e.getKey(),value);}
            Files.createDirectories(TUNING_FILE.getParent());Path tmp=TUNING_FILE.resolveSibling(TUNING_FILE.getFileName()+".tmp");Files.writeString(tmp,GSON.toJson(j));try{Files.move(tmp,TUNING_FILE,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}catch(AtomicMoveNotSupportedException ex){Files.move(tmp,TUNING_FILE,StandardCopyOption.REPLACE_EXISTING);}
            String saved=tuning.label();stop(false);notice("Saved "+title+": "+saved);
        }catch(Exception e){if(previous==null)TUNINGS.remove(id);else TUNINGS.put(id,previous);notice("Could not save calibration; try again.");}
    }
    private static void calibrationInput(Minecraft mc){
        long handle=GLFW.glfwGetCurrentContext();if(handle==0||mc.gui.screen()!=null||GLFW.glfwGetWindowAttrib(handle,GLFW.GLFW_FOCUSED)==0){calibrationKeys=0;return;}
        int[] keys={GLFW.GLFW_KEY_LEFT,GLFW.GLFW_KEY_RIGHT,GLFW.GLFW_KEY_DOWN,GLFW.GLFW_KEY_UP,GLFW.GLFW_KEY_R,GLFW.GLFW_KEY_ENTER};
        int mask=0;for(int i=0;i<keys.length;i++)if(GLFW.glfwGetKey(handle,keys[i])==GLFW.GLFW_PRESS)mask|=1<<i;
        int pressed=mask&~calibrationKeys;calibrationKeys=mask;
        if(lyricMarkers!=null){if((pressed&32)!=0)saveLyrics();return;}
        if(recording){if((pressed&32)!=0)saveRecording();return;}
        if((pressed&1)!=0)tuning=new RideTuning(tuning.offsetMs()-25,tuning.speedPercent());
        if((pressed&2)!=0)tuning=new RideTuning(tuning.offsetMs()+25,tuning.speedPercent());
        if((pressed&4)!=0)tuning=new RideTuning(tuning.offsetMs(),tuning.speedPercent()-10);
        if((pressed&8)!=0)tuning=new RideTuning(tuning.offsetMs(),tuning.speedPercent()+10);
        if((pressed&16)!=0)tuning=RideTuning.DEFAULT;
        if((pressed&32)!=0)saveCalibration();
    }
    private static long chartTime(long elapsed){return tuning.chartTime(elapsed);}
    private static long lead(){return tuning.leadMs(LEAD_MS);}
    public static boolean controlsActive(){return game!=null&&finishedAt==0&&!PAUSE_CLOCK.paused()&&Minecraft.getInstance().gui.screen()==null;}
    public static float maxUpwardPitch(){return muteDefaultMusic()&&controlsActive()&&!lyricOnly()&&!recording&&!calibrating?(aimPunch()?-25f:0f):Float.NaN;}
    static boolean visible(){loadTheme();return !lyricOnly()&&(game!=null&&!effectiveImmersive()||preview&&current()!=null);}
    private static final Path THEME_FILE=FabricLoader.getInstance().getConfigDir().resolve("partygames-ride-theme.txt");
    enum ControlMode { CLASSIC("Classic","Two fixed lanes"), AIM_PUNCH("Aim & Punch (3D)","Aim at moving blocks"), AIM_RING("Osu Aim (3D)","Tap when the shrinking ring closes"), AIM_GROW("Grow Aim (3D)","Tap when the growing target reaches full size"); final String title,help;ControlMode(String title,String help){this.title=title;this.help=help;} boolean aiming(){return this!=CLASSIC;} ControlMode next(){return values()[(ordinal()+1)%values().length];} }
    enum HitPresentation {CLASSIC("Classic"),SABER_STRIKE("Saber Strike"),SABER_STRIKE_EXTREME("Saber Strike Extreme"),PUNCH_GLOVES("Punch Gloves"),BEAT_SABER("Beat Saber");final String title;HitPresentation(String title){this.title=title;}}
    private static final Path HIT_PRESENTATION_FILE=FabricLoader.getInstance().getConfigDir().resolve("partygames-ride-hit-presentation.txt");
    private static HitPresentation hitPresentation=HitPresentation.CLASSIC;
    private static boolean hitPresentationLoaded;
    static HitPresentation currentHitPresentation(){
        if(!hitPresentationLoaded){hitPresentationLoaded=true;try{if(Files.isRegularFile(HIT_PRESENTATION_FILE,LinkOption.NOFOLLOW_LINKS)&&Files.size(HIT_PRESENTATION_FILE)<64){String saved=Files.readString(HIT_PRESENTATION_FILE).strip();if(saved.equals("DRUM_PAD")||saved.equals("DRUM_HANDS")||!saved.equals(HitPresentation.CLASSIC.name())){hitPresentation=HitPresentation.CLASSIC;saveHitPresentation(HitPresentation.CLASSIC);}}}catch(Exception ignored){}}
        return hitPresentation;
    }
    static boolean selectHitPresentation(HitPresentation mode){
        currentHitPresentation();if(mode==null||game!=null&&finishedAt==0)return false;hitPresentation=mode;return true;
    }
    private static void resetHitPresentation(){currentHitPresentation();hitPresentation=HitPresentation.CLASSIC;}
    private static boolean saveHitPresentation(HitPresentation mode){Path tmp=null;
        try{Files.createDirectories(HIT_PRESENTATION_FILE.getParent());tmp=Files.createTempFile(HIT_PRESENTATION_FILE.getParent(),"ride-hit-presentation-",".tmp");Files.writeString(tmp,mode.name());
            try{Files.move(tmp,HIT_PRESENTATION_FILE,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}catch(AtomicMoveNotSupportedException ex){Files.move(tmp,HIT_PRESENTATION_FILE,StandardCopyOption.REPLACE_EXISTING);}
            hitPresentation=mode;return true;
        }catch(Exception ignored){return false;}finally{if(tmp!=null)try{Files.deleteIfExists(tmp);}catch(IOException ignored){}}
    }
    private static boolean styledHits(){return !recording&&!calibrating&&!lyricOnly()&&currentHitPresentation()!=HitPresentation.CLASSIC;}
    static boolean alternateHitPresentation(){return controlsActive()&&styledHits();}
    private static RideHitPresentation.Style visualHitStyle(){return RideHitPresentation.Style.valueOf(currentHitPresentation().name());}
    private static final Path CONTROL_FILE=FabricLoader.getInstance().getConfigDir().resolve("partygames-ride-controls.txt");
    private static ControlMode controlMode=ControlMode.CLASSIC,activeControl=ControlMode.CLASSIC;
    private static boolean controlLoaded;
    static ControlMode currentControlMode(){
        if(!controlLoaded){controlLoaded=true;try{if(Files.isRegularFile(CONTROL_FILE,LinkOption.NOFOLLOW_LINKS)&&Files.size(CONTROL_FILE)<64)controlMode=ControlMode.valueOf(Files.readString(CONTROL_FILE).strip());}catch(Exception ignored){}}
        loadTheme();return dimension==RideScenery.Dimension.TWO_D?ControlMode.CLASSIC:controlMode;
    }
    static ControlMode preferredControlMode(){currentControlMode();return controlMode;}
    private static ControlMode forDifficulty(Difficulty d,ControlMode requested){return d==Difficulty.EASY&&currentDimension()!=RideScenery.Dimension.TWO_D?requested:ControlMode.CLASSIC;}
    static boolean selectControlMode(ControlMode mode){
        loadTheme();if(mode==null||game!=null&&finishedAt==0||dimension==RideScenery.Dimension.TWO_D&&mode.aiming())return false;currentControlMode();Path tmp=null;
        try{Files.createDirectories(CONTROL_FILE.getParent());tmp=Files.createTempFile(CONTROL_FILE.getParent(),"ride-controls-",".tmp");Files.writeString(tmp,mode.name());
            try{Files.move(tmp,CONTROL_FILE,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}catch(AtomicMoveNotSupportedException ex){Files.move(tmp,CONTROL_FILE,StandardCopyOption.REPLACE_EXISTING);}
            controlMode=mode;return true;
        }catch(Exception ignored){return false;}finally{if(tmp!=null)try{Files.deleteIfExists(tmp);}catch(IOException ignored){}}
    }
    static ControlMode parseControlMode(JsonObject j){try{return ControlMode.valueOf(j.get("controls").getAsString());}catch(RuntimeException ignored){return ControlMode.CLASSIC;}}
    private static boolean aimPunch(){return dimension!=RideScenery.Dimension.TWO_D&&game!=null&&activeControl.aiming()&&!recording&&!calibrating&&!lyricOnly();}
    private static boolean effectiveImmersive(){return immersive;}
    private static float aimTravel(){return Math.max(1f,Math.min(28f,endGlowZ-HIT_PLANE-.35f));}
    private static RideAimPunch.Variant aimVariant(){return switch(activeControl){case AIM_RING->RideAimPunch.Variant.RINGS;case AIM_GROW->RideAimPunch.Variant.GROWING;default->RideAimPunch.Variant.MOVING;};}
    private static long aimLead(){return aimVariant()==RideAimPunch.Variant.MOVING?lead():RideAimPunch.approachLead(lead());}
    private static List<RhythmEngine.Visible> aimNotes(long noteTime){var notes=game.visible(noteTime,aimLead());return aimVariant()==RideAimPunch.Variant.MOVING?notes:RideAimPunch.displayNotes(notes,noteTime);}
    private static RideAimPunch.Target aimedTarget(long noteTime){
        var p=Minecraft.getInstance().player;if(p==null||arena==null||game==null)return null;
        var e=p.getEyePosition(1f);var origin=RideAimPunch.intoLocal(e.x-arena.x(),e.y-arena.y(),e.z-arena.z(),arena.yaw());
        var ray=RideAimPunch.look(p.getYRot(),p.getXRot(),arena.yaw());
        return RideAimPunch.select(aimNotes(noteTime),origin,ray,noteTime,aimLead(),aimTravel(),HIT_PLANE,game.perfectWindow(),game.window(),aimVariant());
    }
    private static RideScenery theme=RideScenery.WORLD;
    private static RideScenery lockedDisneyTheme;
    private static final Map<String,RideScenery> FILM_VIEWS=new HashMap<>();
    static RideScenery filmView(String id){RideScenery film=disneyTheme(id);return film==null?null:FILM_VIEWS.getOrDefault(id,film);}
    static boolean filmPartyLights(String id){return filmView(id)==RideScenery.MEGAPARTY;}
    static boolean selectFilmView(String id,RideScenery view){RideScenery film=disneyTheme(id);if(game!=null||film==null||view==null||view!=film&&view!=RideScenery.IMMERSIVE&&view!=RideScenery.MEGAPARTY&&view!=RideScenery.WORLD)return false;if(view==film)FILM_VIEWS.remove(id);else FILM_VIEWS.put(id,view);return true;}
    static boolean selectFilmPartyLights(String id,boolean party){return selectFilmView(id,party?RideScenery.MEGAPARTY:disneyTheme(id));}
    static RideScenery disneyTheme(String songId){if(songId==null)return null;Song s=ALL_RIDE_SONGS.get(songId);if(s==null)s=SONGS.get(songId);return RideDisneyCollection.theme(songId,s==null?"":s.title(),s==null?"":s.artist());}
    static String disneyFilm(String songId){return RideDisneyCollection.film(disneyTheme(songId));}
    private static RideScenery.Dimension dimension=RideScenery.Dimension.THREE_D;
    private static boolean themeLoaded,shortTrack;private static long nextPremiumThemeCheck;
    private static void loadTheme(){
        if(themeLoaded)return;themeLoaded=true;
        try{
            if(Files.isRegularFile(THEME_FILE,LinkOption.NOFOLLOW_LINKS)&&Files.size(THEME_FILE)<128){
                String[] parts=Files.readString(THEME_FILE).trim().split("\\s+"); theme=RideScenery.parse(parts[0]); if(theme.collectionOnly()||!RideShop.canUseTheme(theme))theme=RideScenery.WORLD;dimension=theme.legacyDimension(); if(parts.length>1){try{dimension=RideScenery.Dimension.parse(parts[1]);}catch(IllegalArgumentException ignored){}} if(dimension==RideScenery.Dimension.SCENIC_3D||dimension==RideScenery.Dimension.EXTREME_3D&&!theme.supportsDimension(dimension))dimension=theme.supportsDimension(RideScenery.Dimension.THREE_D)?RideScenery.Dimension.THREE_D:theme.legacyDimension();if(!theme.supportsDimension(dimension))dimension=theme.legacyDimension(); boolean migrateFloor=parts.length>2&&parts[2].equals("floor:off");if(parts.length>3)shortTrack=parts[3].equals("range:8");endGlowZ=shortTrack?8f:30.9f;immersive=dimension==RideScenery.Dimension.TWO_D;if(migrateFloor)saveTheme(theme,dimension);
            }
        }catch(Exception ignored){}
    }
    static RideScenery currentTheme(){loadTheme();if(game!=null&&lockedDisneyTheme!=null)return lockedDisneyTheme==RideScenery.MEGAPARTY&&dimension!=RideScenery.Dimension.TWO_D&&!lightTimeline.authored()?RideScenery.IMMERSIVE:lockedDisneyTheme;if(RideShop.requiresPurchase(theme)){long now=System.currentTimeMillis();if(now>=nextPremiumThemeCheck){nextPremiumThemeCheck=now+1000;if(!RideShop.canUseTheme(theme))theme=RideScenery.WORLD;}}return game!=null&&theme==RideScenery.MEGAPARTY&&dimension!=RideScenery.Dimension.TWO_D&&!lightTimeline.authored()?RideScenery.IMMERSIVE:theme;}
    static boolean immersive(){loadTheme();return effectiveImmersive();}
    static RideScenery.Dimension currentDimension(){loadTheme();var song=SONGS.get(selectedSong);var visual=game!=null?disneyTheme(game.chart().id()):song==null?null:RideDisneyCollection.theme(song.id(),song.title(),song.artist());return visual!=null&&dimension!=RideScenery.Dimension.TWO_D?RideScenery.Dimension.THREE_D:dimension;}
    static boolean selectTheme(RideScenery value){return selectTheme(value,currentDimension());}
    static boolean selectTheme(RideScenery value,RideScenery.Dimension mode){if(value==null||mode==null||value.collectionOnly()||!RideShop.canUseTheme(value)||!value.supportsDimension(mode))return false;return saveTheme(value,mode);}
    static boolean selectDimension(RideScenery.Dimension mode){loadTheme();if(mode==null)return false;if(!RideShop.canUseTheme(theme))theme=RideScenery.WORLD;var selected=SONGS.get(selectedSong);RideScenery visual=game!=null?disneyTheme(game.chart().id()):selected==null?theme:RideDisneyCollection.theme(selected.id(),selected.title(),selected.artist());if(game!=null&&visual==null)visual=currentTheme();if(visual==null)visual=theme;if(!visual.supportsDimension(mode))return false;return saveTheme(theme,mode);}
    private static boolean saveTheme(RideScenery value,RideScenery.Dimension mode){
        loadTheme();Path tmp=null;
        try{
            Files.createDirectories(THEME_FILE.getParent());tmp=Files.createTempFile(THEME_FILE.getParent(),"ride-theme-",".tmp");
            Files.writeString(tmp,value.id()+" "+mode.title.replace(" ","")+" floor:on range:"+(shortTrack?"8":"long"));
            try{Files.move(tmp,THEME_FILE,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}catch(AtomicMoveNotSupportedException ex){Files.move(tmp,THEME_FILE,StandardCopyOption.REPLACE_EXISTING);}
            theme=value;dimension=mode;immersive=mode==RideScenery.Dimension.TWO_D;nextPremiumThemeCheck=System.currentTimeMillis()+1000;
            if(mode==RideScenery.Dimension.SCENIC_3D&&(aimPunch()||value==RideScenery.MEGAPARTY))notice("Scenic bends are for Classic rides outside the stationary Mega Party club. This mode keeps the track straight.");return true;
        }catch(Exception ignored){return false;}finally{if(tmp!=null)try{Files.deleteIfExists(tmp);}catch(IOException ignored){}}
    }
    static boolean shortTrack(){loadTheme();return shortTrack;}
    static boolean setShortTrack(boolean value){loadTheme();boolean previous=shortTrack;shortTrack=value;if(saveTheme(theme,dimension)){endGlowZ=shortTrack?8f:30.9f;return true;}shortTrack=previous;return false;}
    static boolean toggleTrackDistance(){return setShortTrack(!shortTrack());}

    static void toggleView(){loadTheme();if(!selectDimension(dimension==RideScenery.Dimension.TWO_D?RideScenery.Dimension.THREE_D:RideScenery.Dimension.TWO_D))notice("Could not save ride theme; previous theme kept.");}
    private static LiteralArgumentBuilder<FabricClientCommandSource> themeCommands(String name){
        var command=ClientCommands.literal(name).executes(c->message(c.getSource(),"View: "+currentTheme().title+". Available: "+String.join(", ",RideShop.availableThemeNames()),true));
        for(RideScenery.Dimension mode:RideScenery.Dimension.values())if(mode==RideScenery.Dimension.TWO_D||mode==RideScenery.Dimension.THREE_D)command.then(ClientCommands.literal(mode.title.toLowerCase(Locale.ROOT).replace(" ","")).executes(c->selectDimension(mode)?message(c.getSource(),"Ride environment: "+currentTheme().title+" • "+mode.title,true):message(c.getSource(),"Could not save ride environment.",false)));
        for(RideScenery value:RideScenery.values())if(!value.collectionOnly())command.then(ClientCommands.literal(value.id()).executes(c->{if(!RideShop.canUseTheme(value)){RideShop.open(value);return message(c.getSource(),"Unlock this premium environment in the Rhythm Ride shop.",false);}return selectTheme(value)?message(c.getSource(),"Ride theme: "+value.title+". Song and timing unchanged.",true):message(c.getSource(),"Could not save ride theme; previous theme kept.",false);}));
        command.then(ClientCommands.literal("fruit_ninja").executes(c->{if(!RideShop.canUseTheme(RideScenery.FRUITNINJA)){RideShop.open(RideScenery.FRUITNINJA);return message(c.getSource(),"Unlock this premium environment in the Rhythm Ride shop.",false);}return selectTheme(RideScenery.FRUITNINJA)?message(c.getSource(),"Ride theme: Fruit Ninja.",true):message(c.getSource(),"Could not save environment.",false);}));
        for(String alias:new String[]{"mega_party","synced_lights","syncedlights"})command.then(ClientCommands.literal(alias).executes(c->selectTheme(RideScenery.MEGAPARTY)?message(c.getSource(),"Ride theme: Mega Party.",true):message(c.getSource(),"Could not save ride theme.",false)));
        return command;
    }
    static void open(){if(lyricMarkers!=null||lyricPreview&&finishedAt==0){notice("Save or stop the lyric timing/preview first.");return;}if(WorldGameExclusivity.active()&&!PartyRhythmRide.active()){WorldGameExclusivity.notice();return;}Minecraft.getInstance().execute(()->{if(finishedAt>0)stop(false);reloadSongs();if(PartyRideInvites.openIncoming())return;var pendingOffer=PartyRideInvites.offeredSong();if(pendingOffer!=null){PartyRideInvites.open(pendingOffer.difficulty());return;}PartyRhythmRideScreen.openLastBrowse();});}
    private static void decode(JsonObject j,String expected,boolean local){
        String id=safe(str(j,"id",expected)),title=str(j,"title",id),artist=str(j,"artist","");
        if(!id.equals(expected)||title.isBlank()||title.length()>80||artist.length()>100)throw new IllegalArgumentException("Invalid song metadata");
        long duration=j.get("durationMs").getAsLong();String sound=str(j,"audio","");
        if(!sound.isBlank()&&!sound.matches("[a-z0-9_/.-]{1,90}"))throw new IllegalArgumentException("Invalid audio ID");
        JsonObject charts=j.getAsJsonObject("charts");if(charts==null)throw new IllegalArgumentException("Missing charts");
        EnumMap<Difficulty,RhythmEngine.Chart> variants=new EnumMap<>(Difficulty.class);
        List<Long> lightingTimes=List.of();
        for(var d:Difficulty.values()){
            String k=d.name().toLowerCase(Locale.ROOT);if(!charts.has(k))continue;JsonArray notes=charts.getAsJsonArray(k);
            ArrayList<RhythmEngine.Note> list=new ArrayList<>();if(notes.size()>5000)throw new IllegalArgumentException("Too many notes");
            for(JsonElement e:notes){JsonObject n=e.getAsJsonObject();int side=n.get("side").getAsInt();if(side<0||side>1)throw new IllegalArgumentException("Invalid side");list.add(new RhythmEngine.Note(n.get("ms").getAsLong(),side));}
            list.sort(Comparator.comparingLong(RhythmEngine.Note::ms).thenComparingInt(RhythmEngine.Note::lane));
            if(list.size()>lightingTimes.size())lightingTimes=list.stream().map(RhythmEngine.Note::ms).filter(ms->ms<=duration).toList();
            // Preserve source timestamps and remove only too-close same-side hits, not opposite-side pairs.
            boolean recorded=j.has("recordedDifficulties")&&j.get("recordedDifficulties").isJsonArray()&&j.getAsJsonArray("recordedDifficulties").asList().stream().anyMatch(v->v.isJsonPrimitive()&&v.getAsString().equals(k));
            long gap=recorded?35:switch(d){case EASY->650;case NORMAL->210;case HARD->180;case EXPERT->160;case EXPERTPLUS->150;};
            long[] last={-1000,-1000};long previous=-1000;ArrayList<RhythmEngine.Note> spaced=new ArrayList<>();
            for(RhythmEngine.Note n:list){if(n.ms()-last[n.lane()]>=gap&&(recorded||d!=Difficulty.EASY||n.ms()-previous>=550)){spaced.add(n);last[n.lane()]=n.ms();previous=n.ms();}}
            variants.put(d,new RhythmEngine.Chart(id,title,120,duration,d.timing(),spaced));
        }
        // Supply a gentler Expert option only when the original has Expert+ but no Expert.
        if(!variants.containsKey(Difficulty.EXPERT)&&variants.containsKey(Difficulty.EXPERTPLUS)){
            var source=variants.get(Difficulty.EXPERTPLUS);var adapted=RideChartAdaptation.expert(source.notes());
            if(!adapted.isEmpty())variants.put(Difficulty.EXPERT,new RhythmEngine.Chart(id,title,120,duration,Difficulty.EXPERT.timing(),adapted));
        }
        if(variants.isEmpty())throw new IllegalArgumentException("No supported difficulty");
        Song prior=SONGS.get(id);
        var priorLights=AUTHORED_LIGHTING.getOrDefault(id,Map.of());
        SONGS.put(id,new Song(id,title,artist,sound,duration,Map.copyOf(variants),RhythmRideEffects.Timeline.from(lightingTimes)));
        var authored=new EnumMap<Difficulty,RhythmRideEffects.Timeline>(Difficulty.class);
        var declared=EnumSet.noneOf(Difficulty.class);
        for(var d:variants.keySet()){
            String key=d.name().toLowerCase(Locale.ROOT);var timeline=RideBeatSaberImport.lightingTimeline(j,key,duration);
            if(timeline!=null)authored.put(d,timeline);
            if(j.has("lighting")&&(!j.get("lighting").isJsonObject()||j.getAsJsonObject("lighting").has(key)))declared.add(d);
        }
        Map<Difficulty,RhythmRideEffects.Timeline> effective=authored;
        if(local&&prior!=null&&!priorLights.isEmpty()&&prior.audio().equals(sound)&&prior.duration()==duration){
            boolean compatible=!sound.isBlank()&&(!RideLocalAudio.local(sound)||RideBundledAssets.matchesRecording(sound.substring(RideLocalAudio.PREFIX.length()),CHART_DIR));
            effective=RideAuthoredLightInheritance.merge(prior.audio(),prior.duration(),prior.charts(),priorLights,sound,duration,variants,authored,declared,compatible);
        }
        if(effective.isEmpty())AUTHORED_LIGHTING.remove(id);else AUTHORED_LIGHTING.put(id,Map.copyOf(effective));
        if(j.has("lyrics")&&j.get("lyrics").isJsonArray()){
            var cues=new ArrayList<RideLyrics.Cue>();for(var el:j.getAsJsonArray("lyrics")){try{if(cues.size()>=1000)break;var cue=el.getAsJsonObject();cues.add(new RideLyrics.Cue(cue.get("ms").getAsLong(),cue.get("text").getAsString()));}catch(Exception ignored){}}
            EMBEDDED_LYRICS.put(id,RideLyrics.sorted(cues));
        }
    }
    private static void loadResource(String id){
        try{if(SONGS.size()>=100)return;id=safe(id);var resource=Minecraft.getInstance().getResourceManager().getResource(Identifier.fromNamespaceAndPath(MOD,"ride/"+id+".json"));
            if(resource.isPresent())try(var reader=new InputStreamReader(resource.get().open(),StandardCharsets.UTF_8)){decode(JsonParser.parseReader(reader).getAsJsonObject(),id,false);}
        }catch(Exception ignored){}
    }
    private static final Path IMPORT_DIR=CHART_DIR.resolve("imports");
    private static boolean importing,librarySyncing;
    private static long nextAutoImportPoll;
    private static String lastAutoImportProblem="";
    private static void pollAutoImports(Minecraft mc){
        if(game!=null||importing||librarySyncing||mc.level==null||mc.player==null||PartyGameLeave.anyGame()||ALL_RIDE_SONGS.isEmpty())return;
        long now=System.currentTimeMillis();if(now<nextAutoImportPoll)return;nextAutoImportPoll=now+3000;
        Set<String> reserved=new HashSet<>(ALL_RIDE_SONGS.keySet());Object level=mc.level;importing=true;
        java.util.concurrent.CompletableFuture.supplyAsync(()->{try{return RideAutoImport.scan(CHART_DIR,IMPORT_DIR,reserved,now);}catch(Exception ex){throw new java.util.concurrent.CompletionException(ex);}}).whenComplete((report,error)->mc.execute(()->{
            importing=false;
            if(error!=null){Throwable cause=error.getCause()!=null?error.getCause():error;String detail=java.util.Objects.toString(cause.getMessage(),"Invalid import folder");if(!detail.equals(lastAutoImportProblem)&&mc.level==level)notice("Auto import: "+detail);lastAutoImportProblem=detail;return;}
            lastAutoImportProblem="";if(report==null)return;
            if(report.repaired()){if(mc.level==level)notice("Restored cover for "+report.title()+" from its supplied map.");return;}
            if(report.imported()){if(game==null)reloadSongs();if(mc.level==level)notice("Auto-imported "+report.title()+" • supplied local audio included ("+report.id()+"). Find it in the Songs shop if locked.");}
            else if(report.error()!=null&&mc.level==level)notice("Auto import skipped: "+report.error());
        }));
    }
    static boolean librarySyncing(){return librarySyncing;}
    static boolean syncLibrary(){
        if(active()||importing||librarySyncing){notice("Stop the ride or import before syncing songs.");return false;}
        librarySyncing=true;Minecraft mc=Minecraft.getInstance();notice("Checking the shared authorized chart library...");
        java.util.concurrent.CompletableFuture.supplyAsync(()->{try{return RideSongLibrary.sync(CHART_DIR);}catch(Exception e){throw new java.util.concurrent.CompletionException(e);}}).whenComplete((result,error)->mc.execute(()->{librarySyncing=false;if(error!=null){notice("Library sync failed; existing songs kept.");return;}if(game==null)reloadSongs();notice("Library synced: "+result.count()+" authorized charts. Local songs unchanged.");}));return true;
    }
    private static int importBeatSaber(String filename,boolean withAudio,FabricClientCommandSource src){
        if(game!=null)return message(src,"Stop the current ride before importing.",false);
        if(importing||librarySyncing)return message(src,"An import or library sync is already running.",false);
        try{
            Files.createDirectories(CHART_DIR);Files.createDirectories(IMPORT_DIR);
            if(Files.isSymbolicLink(CHART_DIR)||Files.isSymbolicLink(IMPORT_DIR))return message(src,"Import folders must not be symbolic links.",false);
            reloadSongs();Set<String> reserved=new HashSet<>(ALL_RIDE_SONGS.keySet());long localCount;
            try(var files=Files.list(CHART_DIR)){var names=files.map(p->p.getFileName().toString()).filter(n->n.endsWith(".json")&&!n.contains(".lyric-timings")).toList();localCount=names.size();for(String n:names)reserved.add(n.substring(0,n.length()-5));}
            try(var files=Files.list(CHART_DIR)){for(Path p:files.toList()){String n=p.getFileName().toString();if(n.endsWith(".ogg"))reserved.add(n.substring(0,n.length()-4));}}
            if(localCount>=100)return message(src,"Local song limit reached (100). Move unused local charts out of the chart folder first.",false);
            importing=true;
            Minecraft mc=Minecraft.getInstance();Object level=mc.level;
            java.util.concurrent.CompletableFuture.supplyAsync(()->{
                try{
                    return RideAutoImport.manual(CHART_DIR,IMPORT_DIR,filename,reserved,withAudio);
                }catch(Exception ex){throw new java.util.concurrent.CompletionException(ex);}
            }).whenComplete((result,error)->mc.execute(()->{
                importing=false;
                if(error!=null){Throwable cause=error.getCause()!=null?error.getCause():error;if(mc.level==level)notice("Chart import failed: "+(cause.getMessage()==null?"Invalid map":cause.getMessage()));return;}
                if(game==null){reloadSongs();if(SONGS.containsKey(result.id()))selectedSong=result.id();}
                if(mc.level==level)notice("Imported "+result.title()+" as "+result.id()+" • "+result.difficulties()+" difficulties, "+result.notes()+" playable hits. "+(result.suppliedAudio()==null?"Chart only (silent); duration estimated from note data if not provided.":"Local supplied audio included.")+" Find it in the Songs shop if locked, or /rhythm ride songs once owned.");
            }));
            return message(src,withAudio?"Reading local chart and its supplied Ogg/Vorbis recording. Nothing is downloaded.":"Reading local Beat Saber charts only. No music is copied or downloaded.",true);
        }catch(Exception ex){importing=false;return message(src,"Could not prepare local import folder.",false);}
    }
    static void refreshSongLibrary(){if(game==null&&!importing&&!librarySyncing)reloadSongs();}
    private static void reloadSongs(){
        if(game!=null&&finishedAt==0)return;
        Map<String,Integer> explicitPrices=new HashMap<>();
        SONGS.clear();ALL_RIDE_SONGS.clear();EMBEDDED_LYRICS.clear();LYRIC_AVAILABILITY.clear();AUTHORED_LIGHTING.clear();
        try{var r=Minecraft.getInstance().getResourceManager().getResource(Identifier.fromNamespaceAndPath(MOD,"ride/catalog.json"));
            if(r.isPresent())try(var reader=new InputStreamReader(r.get().open(),StandardCharsets.UTF_8)){JsonElement root=JsonParser.parseReader(reader);JsonArray ids=root.isJsonArray()?root.getAsJsonArray():root.getAsJsonObject().getAsJsonArray("songs");
                for(JsonElement e:ids){if(e.isJsonPrimitive())loadResource(e.getAsString());else loadResource(e.getAsJsonObject().get("id").getAsString());}}
        }catch(Exception ignored){}
        for(JsonObject cached:RideSongLibrary.load(CHART_DIR))try{
            String id=safe(cached.get("id").getAsString());if(SONGS.containsKey(id))continue;
            int price=cached.has("libraryShopPrice")?cached.get("libraryShopPrice").getAsInt():0;
            decode(cached,id,true);if(price>0&&price<=100000)explicitPrices.put(id,price);
        }catch(Exception ignored){}
        try{if(Files.isDirectory(CHART_DIR,LinkOption.NOFOLLOW_LINKS))try(var files=Files.list(CHART_DIR)){for(Path file:files.filter(p->p.getFileName().toString().endsWith(".json")&&!p.getFileName().toString().contains(".lyric-timings")).sorted().limit(100).toList()){
                if(!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS)||Files.size(file)>2_000_000)continue;String id=file.getFileName().toString().replaceFirst("\\.json$","");try{decode(JsonParser.parseString(Files.readString(file)).getAsJsonObject(),id,true);}catch(Exception ignored){}
            }}
        }catch(Exception ignored){}
        ALL_RIDE_SONGS.putAll(SONGS);
        var supplied=new ArrayList<RideSongEntitlements.Chart>();
        for(var song:ALL_RIDE_SONGS.values()){
            if(song.id().equals("practice")||RideDisneyCollection.theme(song.id(),song.title(),song.artist())!=null)continue;
            supplied.add(new RideSongEntitlements.Chart(song.id(),song.title(),song.artist(),explicitPrices.getOrDefault(song.id(),0)));
        }
        var catalogue=RideSongEntitlements.build(supplied,RideShop.DEFAULT_SONG_PRICE);
        if(!ALL_RIDE_SONGS.isEmpty()&&!CosmeticProfile.migrateRideSongOwnership(catalogue.grandfatherIds()))notice("Could not save existing Ride song entitlements; check your profile before buying.");
        if(!CosmeticProfile.migrateRideSongGroups(catalogue.legacyIds()))notice("Could not save existing chart-group entitlements.");
        RideShop.updateSongCatalog(catalogue);
        rebuildPlayableSongs();
    }
    /** Preserve all supplied charts on disk/in the catalogue; only playable
     * entries depend on the current local wallet or temporary Plunder lease. */
    private static void rebuildPlayableSongs(){
        SONGS.clear();
        for(var song:ALL_RIDE_SONGS.values())if(RideShop.songUnlocked(song.id()))SONGS.put(song.id(),song);
        if(SONGS.isEmpty()){
            ArrayList<RhythmEngine.Note> drill=new ArrayList<>();for(int i=0;i<40;i++)drill.add(new RhythmEngine.Note(1500L+i*500,i%2));
            EnumMap<Difficulty,RhythmEngine.Chart> variants=new EnumMap<>(Difficulty.class);
            for(var d:Difficulty.values())variants.put(d,new RhythmEngine.Chart("practice","Silent Ride Practice",120,22000,d.timing(),drill));
            SONGS.put("practice",new Song("practice","Silent Ride Practice","","",22000,Map.copyOf(variants),RhythmRideEffects.Timeline.from(drill.stream().map(RhythmEngine.Note::ms).toList())));
        }
        if(!SONGS.containsKey(selectedSong))selectedSong=SONGS.keySet().iterator().next();
        playableOwnershipEpoch=CosmeticProfile.rideOwnershipEpoch();
    }
    private static void ensureRideOwnershipView(){
        if(game!=null)return;
        if(SONGS.isEmpty()){reloadSongs();return;}
        if(playableOwnershipEpoch!=CosmeticProfile.rideOwnershipEpoch())rebuildPlayableSongs();
    }
    record SongOption(String id,String title,String artist,boolean audible){}
    static List<SongOption> propSongOptions(){if(ALL_RIDE_SONGS.isEmpty())reloadSongs();return ALL_RIDE_SONGS.values().stream().map(v->new SongOption(v.id(),v.title(),v.artist(),!v.audio().isBlank())).sorted(Comparator.comparing(SongOption::title,String.CASE_INSENSITIVE_ORDER).thenComparing(SongOption::id)).toList();}
    static List<SongOption> songOptions(){ensureRideOwnershipView();return SONGS.values().stream().map(s->new SongOption(s.id(),s.title(),s.artist(),!s.audio().isBlank())).sorted(Comparator.comparing(SongOption::title,String.CASE_INSENSITIVE_ORDER).thenComparing(SongOption::id)).toList();}
    static boolean previewSong(String id,Consumer<String> report){if(active()||PartyGameLeave.anyGame())return false;ensureRideOwnershipView();var song=SONGS.get(id);if(song==null||song.audio().isBlank())return false;long start=Math.min(Math.max(0,song.duration()-RideLyricCueAudio.MAX_PREVIEW_MS),Math.max(0,song.duration()/4));return RideLyricCueAudio.listenPreview(song.audio(),start,Math.min(song.duration(),start+RideLyricCueAudio.MAX_PREVIEW_MS),report);}
    /** Explicit quiet shop preview can use a locked chart's own supplied local recording. */
    static boolean previewShopSong(String id,Consumer<String> report){
        if(active()||PartyGameLeave.anyGame())return false;
        if(ALL_RIDE_SONGS.isEmpty())reloadSongs();var song=ALL_RIDE_SONGS.get(id);if(song==null||song.audio().isBlank())return false;
        long start=Math.min(Math.max(0,song.duration()-RideLyricCueAudio.MAX_PREVIEW_MS),Math.max(0,song.duration()/4));
        return RideLyricCueAudio.listenPreview(song.audio(),start,Math.min(song.duration(),start+RideLyricCueAudio.MAX_PREVIEW_MS),report);
    }
    static String selectedSongId(){ensureRideOwnershipView();return selectedSong;}
    record VariantInfo(String id,String title,String artist,long duration,int notes,boolean audible){}
    static VariantInfo variantInfo(String id,Difficulty d){
        ensureRideOwnershipView();Song s=SONGS.get(id);if(s==null||d==null)return null;
        RhythmEngine.Chart chart=s.charts().get(d);
        return chart==null?null:new VariantInfo(s.id(),s.title(),s.artist(),s.duration(),chart.notes().size(),!s.audio().isBlank());
    }
    static boolean chooseSong(String id){ensureRideOwnershipView();if(active()||!SONGS.containsKey(id))return false;if(!sameRideSong(selectedSong,id))resetHitPresentation();selectedSong=id;return true;}
    private static boolean sameRideSong(String a,String b){if(Objects.equals(a,b))return true;Song left=SONGS.get(a),right=SONGS.get(b);return left!=null&&right!=null&&RideSongGroups.key(left.id(),left.title(),left.artist()).equals(RideSongGroups.key(right.id(),right.title(),right.artist()));}
    static String selectedTitle(){ensureRideOwnershipView();Song s=SONGS.get(selectedSong);if(s==null)return "No song";return s.title()+(s.audio().isBlank()?" [silent]":"")+(SONGS.values().stream().filter(v->v.title().equals(s.title())).count()>1?" • "+s.id():"");}
    static String selectedArtist(){ensureRideOwnershipView();Song s=SONGS.get(selectedSong);return s==null?"":s.artist();}
    static boolean hasLyrics(String id){if(id==null||id.isBlank())return false;if(game!=null&&id.equals(game.chart().id()))return !lyrics.isEmpty();return LYRIC_AVAILABILITY.computeIfAbsent(id,key->!lyricsFor(key).isEmpty());}
    private static List<RideLyrics.Cue> lyricsFor(String id){
        try{Path file=CHART_DIR.resolve(id+".lrc");if(Files.isRegularFile(file)&&Files.size(file)<=65536)return RideLyrics.parse(Files.readString(file));}catch(Exception ignored){}
        String bundled=RideBundledAssets.lyrics(id);if(bundled!=null)return RideLyrics.parse(bundled);
        return EMBEDDED_LYRICS.getOrDefault(id,List.of());
    }
    static void nextSong(int direction){ensureRideOwnershipView();var ids=new ArrayList<>(SONGS.keySet());if(!ids.isEmpty())chooseSong(ids.get(Math.floorMod(ids.indexOf(selectedSong)+direction,ids.size())));}
    static Difficulty availableDifficulty(Difficulty wanted){if(hasDifficulty(wanted))return wanted;Song s=SONGS.get(selectedSong);return s==null?Difficulty.NORMAL:s.charts().keySet().stream().min(Comparator.comparingInt(Difficulty::ordinal)).orElse(Difficulty.NORMAL);}
    static boolean hasAuthoredLights(String id,Difficulty d){if(id==null||d==null)return false;var t=AUTHORED_LIGHTING.getOrDefault(id,Map.of()).get(d);return t!=null&&t.authored()&&t.size()>0;}
    private static String authoredLightSummary(Song song){
        var rows=new ArrayList<String>();for(var d:Difficulty.values())if(song.charts().containsKey(d)){var t=AUTHORED_LIGHTING.getOrDefault(song.id(),Map.of()).get(d);if(t!=null&&t.authored()&&t.size()>0)rows.add(d.name()+": "+t.size());}
        return String.join(", ",rows);
    }
    private static int lightsStatus(FabricClientCommandSource src){
        ensureRideOwnershipView();String id=game==null?selectedSong:game.chart().id();Song song=SONGS.get(id);
        if(song==null)return message(src,"Select a Rhythm Ride song first.",false);
        String info=authoredLightSummary(song);return message(src,song.title()+" ("+song.id()+") • "+(info.isBlank()?"No authored light cues for this recording.":info+" authored light cues."),true);
    }
    private static int lightSongs(FabricClientCommandSource src){
        ensureRideOwnershipView();int count=0;var rows=ALL_RIDE_SONGS.values().stream().sorted(Comparator.comparing(Song::title,String.CASE_INSENSITIVE_ORDER)).toList();
        for(var song:rows){String info=authoredLightSummary(song);if(info.isBlank())continue;count++;src.sendFeedback(Component.literal("§e"+song.title()+" §7("+song.id()+") • "+info+(SONGS.containsKey(song.id())?"":" • locked")));}
        return message(src,count+" recordings have authored lights in the currently loaded catalogue.",true);
    }
    static boolean hasDifficulty(Difficulty d){ensureRideOwnershipView();Song s=SONGS.get(selectedSong);return s!=null&&s.charts().containsKey(d);}
    static boolean inviteAvailable(){return PartyRideInvites.incomingAvailable()||invitation!=null&&invitation.wall()>System.currentTimeMillis();}
    static PartyRideInvites.SongSpec partyOffer(Difficulty d){
        if(game!=null||lyricMarkers!=null||lyricPreview||importing||librarySyncing){notice("Finish the current ride or editor first.");return null;}
        reloadSongs();Song s=SONGS.get(selectedSong);if(s==null||!s.charts().containsKey(d)){notice("Choose a supported song and difficulty first.");return null;}
        return new PartyRideInvites.SongSpec(s.id(),s.title(),d,signature(s.charts().get(d)),forDifficulty(d,currentControlMode()));
    }
    static boolean partyChartAvailable(PartyRideInvites.SongSpec spec){
        if(game!=null||importing||librarySyncing)return false;reloadSongs();var s=SONGS.get(spec.id());return s!=null&&s.charts().containsKey(spec.difficulty())&&signature(s.charts().get(spec.difficulty()))==spec.signature();
    }
    static boolean invitedStart(PartyRideInvites.SongSpec spec,String id,String host,long wall){
        var mc=Minecraft.getInstance();if(mc.player==null||mc.level==null||lyricMarkers!=null||lyricPreview||SharedPartyGame.busy()||!partyChartAvailable(spec)){notice("Finish the current game and load the same invited song chart first.");return false;}
        Song s=SONGS.get(spec.id());Arena a=current();if(a==null||!inSeat(a))a=capture("practice","");
        stop(false);selectedSong=s.id();install(s,spec.difficulty(),a,id,host,wall);activeControl=forDifficulty(spec.difficulty(),spec.controls());return true;
    }
    static void invitedScore(String actor,int score,double accuracy,int combo){if(game!=null&&SCORES.size()<65)SCORES.put(actor,new Result(score,accuracy,combo));}
    private static int signature(RhythmEngine.Chart c){return Objects.hash(c.id(),c.durationMs(),c.difficulty().name(),c.notes());}
    private static boolean host(String actor){return PartyGamesRelayClient.players().stream().anyMatch(p->p.id().equals(actor)&&p.host());}
    private static boolean member(String actor){return PartyGamesRelayClient.players().stream().anyMatch(p->p.id().equals(actor));}
    private static Arena alignStartedSeat(Arena a){var player=Minecraft.getInstance().player;if(player==null||a==null)return a;var eye=player.getEyePosition(1f);return new Arena(a.name(),a.scope(),eye.x,eye.y,eye.z,a.yaw(),a.warp());}
    private static boolean inSeat(Arena a){var p=Minecraft.getInstance().player;if(p==null||a==null)return false;var e=p.getEyePosition(1f);double dx=e.x-a.x(),dy=e.y-a.y(),dz=e.z-a.z();return dx*dx+dy*dy+dz*dz<=16;}
    /** Local, unscored comparison playback of an exact already-installed chart variant. */
    private static int watchSelected(FabricClientCommandSource source,String difficulty){
        if(game!=null&&finishedAt==0)return message(source,"Stop the current ride first.",false);
        if(game==null)reloadSongs();Song song=SONGS.get(selectedSong);
        if(song==null)return message(source,"Choose an unlocked song first.",false);
        Difficulty d=null;
        try{if(difficulty!=null)d=Difficulty.parse(difficulty);else{for(Difficulty option:Difficulty.values())if(song.charts().containsKey(option)){d=option;break;}}}catch(IllegalArgumentException ex){return message(source,"Choose easy, normal, hard, expert or expertplus.",false);}
        if(d==null||!song.charts().containsKey(d))return message(source,"That difficulty is not available on the selected song.",false);
        return watchVariant(song.id(),d)?1:0;
    }
    static boolean watchVariant(String songId,Difficulty d){
        if(game!=null&&finishedAt==0||lyricMarkers!=null||lyricPreview||recording||calibrating||importing||librarySyncing){
            notice("Stop the current game or recording before watching a chart.");return false;
        }
        if(game!=null)stop(false);
        var mc=Minecraft.getInstance();
        if(mc.player==null||mc.level==null||PartyGameLeave.anyGame()||PartyRideInvites.incomingAvailable()||PartyRideInvites.offeredSong()!=null){
            notice("Finish the other game or pending party invitation first.");return false;
        }
        reloadSongs();Song song=SONGS.get(songId);
        if(song==null||d==null||!song.charts().containsKey(d)){notice("This exact chart variant or difficulty is unavailable.");return false;}
        if(song.audio().isBlank()){notice("This variant has no supplied song audio. Import or install its original recording first.");return false;}
        if(RideLocalAudio.local(song.audio())){
            String audioId=song.audio().substring(RideLocalAudio.PREFIX.length());
            if(!audioId.matches("[a-z0-9_-]{1,40}")||(!Files.isRegularFile(CHART_DIR.resolve(audioId+".ogg"),LinkOption.NOFOLLOW_LINKS)&&!RideBundledAssets.hasAudio(audioId))){
                notice("The supplied local song audio is missing for this variant.");return false;
            }
        }
        Arena a=current();if(a==null||!inSeat(a))a=capture("watch-preview","");
        stop(false);selectedSong=song.id();
        try{install(song,d,a,"","",System.currentTimeMillis()+COUNTDOWN_MS);watching=true;watchIndex=0;notice("WATCH PREVIEW • "+song.title()+" ["+song.id()+"] • Auto-hits, no score or rewards.");return true;}
        catch(RuntimeException ex){stop(false);notice("Could not start this chart preview.");return false;}
    }
    static boolean launch(Difficulty d,boolean shared){
        if(shared)return PartyRideInvites.open(d);
        if(lyricMarkers!=null||lyricPreview&&finishedAt==0){notice("Save or stop the lyric timing/preview first.");return false;}
        var mc=Minecraft.getInstance();if(mc.player==null||mc.level==null)return false;if(game==null)reloadSongs();
        Song s=SONGS.get(selectedSong);if(s==null||!RideShop.songUnlocked(s.id())||!s.charts().containsKey(d)){notice("Choose an unlocked song and supported difficulty.");return false;}
        if(PartyRhythm.playing()||PartyMinigameState.active()||MemoryBuilders.active()||BuildGuess.active()){notice("Leave the other minigame first.");return false;}
        if(shared&&(!PartyGamesRelayClient.isConnected()||!host(PartyGamesRelayClient.playerId()))){notice("Only the connected party host may start.");return false;}
        Arena a=current();if(a==null||!inSeat(a))a=capture("practice","");
        stop(true);long start=System.currentTimeMillis()+(shared?15000:COUNTDOWN_MS);String id=shared?UUID.randomUUID().toString():"",h=shared?PartyGamesRelayClient.playerId():"";
        install(s,d,a,id,h,start);
        if(shared){JsonObject j=new JsonObject();j.addProperty("kind","start");j.addProperty("session",id);j.addProperty("song",s.id());j.addProperty("difficulty",d.name());j.addProperty("start",start);j.addProperty("signature",signature(s.charts().get(d)));j.addProperty("controls",activeControl.name());PartyGamesRelayClient.sendRideEvent(j,true);notice("Invite sent. Riders have 15 seconds to /ride join.");}
        return true;
    }
    static boolean join(){if(PartyRideInvites.incomingAvailable())return PartyRideInvites.accept();if(lyricMarkers!=null||lyricPreview&&finishedAt==0){notice("Save or stop the lyric timing/preview first.");return false;}if(!inviteAvailable()){notice("No active ride invitation.");return false;}
        Invite i=invitation;if(game==null)reloadSongs();Song s=SONGS.get(i.id());if(s==null||!RideShop.songUnlocked(s.id())||!s.charts().containsKey(i.difficulty())||signature(s.charts().get(i.difficulty()))!=i.signature()){notice("You need the same song pack and chart version as the host.");return false;}
        if(PartyRhythm.playing()||PartyMinigameState.active()||MemoryBuilders.active()||BuildGuess.active()){notice("Leave the other minigame first.");return false;}
        Arena a=current();if(a==null||!inSeat(a))a=capture("practice","");
        stop(true);install(s,i.difficulty(),a,i.session(),i.host(),i.wall());activeControl=forDifficulty(i.difficulty(),i.controls());invitation=null;return true;
    }
    /** Place the luminous portal just in front of the real end wall, not behind it.
     * This keeps the end glow visible in small existing black-box ride rooms. */
    private static float visibleGlowEnd(Arena a){
        var level=Minecraft.getInstance().level;if(level==null)return 30.9f;
        double rad=Math.toRadians(a.yaw()),dx=-Math.sin(rad),dz=Math.cos(rad);
        for(float z=3.25f;z<31;z+=.25f){
            var p=net.minecraft.core.BlockPos.containing(a.x()+dx*z,a.y()+.58,a.z()+dz*z);
            if(!level.getBlockState(p).isAir())return Math.max(2.9f,z-.42f);
        }
        return 30.9f;
    }
    private static void restoreRideFov(Minecraft mc){
        GameViewOverrides.release("ride",mc);
    }
    private static void install(Song s,Difficulty d,Arena a,String id,String host,long wall){
        loadTheme();if(!RideShop.canUseTheme(theme))theme=RideScenery.WORLD;
        lockedDisneyTheme=RideDisneyCollection.theme(s.id(),s.title(),s.artist());
        boolean filmRide=lockedDisneyTheme!=null;if(filmRide&&filmPartyLights(s.id()))lockedDisneyTheme=RideScenery.MEGAPARTY;else if(filmRide)lockedDisneyTheme=filmView(s.id());
        watching=false;watchIndex=0;if(filmRide&&dimension!=RideScenery.Dimension.TWO_D){dimension=RideScenery.Dimension.THREE_D;immersive=false;}if(lockedDisneyTheme==null&&!theme.supportsDimension(dimension)){dimension=theme.supportsDimension(RideScenery.Dimension.THREE_D)?RideScenery.Dimension.THREE_D:theme.legacyDimension();immersive=dimension==RideScenery.Dimension.TWO_D;}activeControl=forDifficulty(d,currentControlMode());
        finishTheme=null;var mc=Minecraft.getInstance();loadHitSound();restoreRideFov(mc);GameViewOverrides.acquire("ride",mc);arena=alignStartedSeat(a);game=new RhythmEngine(s.charts().get(d),d==Difficulty.EASY?390:d==Difficulty.NORMAL?320:230,d==Difficulty.EASY?180:d==Difficulty.NORMAL?145:100,d==Difficulty.EASY?265:d==Difficulty.NORMAL?220:165,0);simultaneousNotes=RideNoteVisual.pairTimes(game.chart().notes());tuning=tuneFor(s.id());loadLyricOffsets();lyrics=lyricsFor(s.id());displayLyrics=RideLyricPhrases.prepare(lyrics,s.duration());calibrating=false;recording=false;lyricMarkers=null;lyricPreview=false;lyricAudioStartNano=0;RECORDED.clear();recordingDifficulty=null;calibrationKeys=0;lightTimeline=AUTHORED_LIGHTING.getOrDefault(s.id(),Map.of()).getOrDefault(d,s.lighting());endGlowZ=shortTrack?8f:30.9f;world=mc.level;session=id;sessionHost=host;startNano=System.nanoTime()+Math.max(0,wall-System.currentTimeMillis())*1_000_000;audioStarted=false;countdownCue=-1;finishedAt=lastPublish=finishElapsed=0;BURSTS.clear();SCORES.clear();preview=false;down=mouseMask();consumed=down;PartyRhythmRideScreen.noteRideInstall(s.id());mc.gui.setScreen(null);RideMusicMute.sync();
    }
    static void stop(boolean announce){
        PAUSE_CLOCK.reset();retainedPauseAudio=false;
        RideStageIsolation.stop();
        if(game!=null){PartyRhythmRideScreen.noteRideExit();resetHitPresentation();}
        boolean wasWatch=watching;
        if(announce&&!wasWatch&&session.isBlank())PartyRideInvites.cancelLobby();
        RideLyricCueAudio.stop();RideLocalAudio.stop();RideHitSound.stopPlaying();
        restoreRideFov(Minecraft.getInstance());
        if(PartyRideInvites.inMatch(session))PartyRideInvites.rideStopped(session);else if(announce&&!session.isBlank()&&sessionHost.equals(PartyGamesRelayClient.playerId())&&PartyGamesRelayClient.isConnected()){JsonObject j=new JsonObject();j.addProperty("kind","stop");j.addProperty("session",session);PartyGamesRelayClient.sendRideEvent(j,true);}
        if(audio!=null){try{Minecraft.getInstance().getSoundManager().stop(audio);}catch(RuntimeException ignored){}audio=null;}
        game=null;finishTheme=null;simultaneousNotes=Set.of();lockedDisneyTheme=null;watching=false;watchIndex=0;lyrics=List.of();displayLyrics=RideLyricPhrases.EMPTY;calibrating=false;recording=false;lyricMarkers=null;lyricPreview=false;lyricAudioStartNano=0;RECORDED.clear();recordingDifficulty=null;calibrationKeys=0;tuning=RideTuning.DEFAULT;lightTimeline=RhythmRideEffects.Timeline.EMPTY;arena=null;world=null;session=sessionHost="";finishedAt=finishElapsed=0;BURSTS.clear();SCORES.clear();consumed=down=0;
        RideMusicMute.sync();
        if(wasWatch&&announce&&Minecraft.getInstance().level!=null)Minecraft.getInstance().execute(PartyRhythmRideScreen::reopenComparison);
    }
    static boolean paused(){return PAUSE_CLOCK.paused();}
    static boolean pauseForMenu(){
        if(game==null||finishedAt!=0||!session.isBlank()||!PAUSE_CLOCK.pause(System.nanoTime()))return false;
        retainedPauseAudio=audioStarted&&RideLocalAudio.pause();
        if(audioStarted&&!retainedPauseAudio)audioStarted=false;
        if(audio!=null){try{Minecraft.getInstance().getSoundManager().stop(audio);}catch(RuntimeException ignored){}audio=null;audioStarted=false;}
        RideHitSound.stopPlaying();
        down=mouseMask();consumed=down;
        return true;
    }
    static void resumeFromMenu(){
        if(!PAUSE_CLOCK.paused())return;
        long shift=PAUSE_CLOCK.resume(System.nanoTime());
        startNano+=shift;if(lyricAudioStartNano!=0)lyricAudioStartNano+=shift;
        if(retainedPauseAudio&&!RideLocalAudio.resume())audioStarted=false;
        retainedPauseAudio=false;down=mouseMask();consumed=down;
    }
    static long elapsed(){return game==null?0:finishedAt>0?finishElapsed:(PAUSE_CLOCK.now(System.nanoTime())-startNano)/1_000_000;}
    private static int mouseMask(){long handle=GLFW.glfwGetCurrentContext();if(handle==0||GLFW.glfwGetWindowAttrib(handle,GLFW.GLFW_FOCUSED)==0)return 0;return (GLFW.glfwGetMouseButton(handle,GLFW.GLFW_MOUSE_BUTTON_LEFT)==GLFW.GLFW_PRESS?1:0)|(GLFW.glfwGetMouseButton(handle,GLFW.GLFW_MOUSE_BUTTON_RIGHT)==GLFW.GLFW_PRESS?2:0);}
    /** Called by vanilla mouse attack/use mixin. Never sends an attack, item, block or swing packet. */
    public static boolean intercept(int side){
        if(!controlsActive())return false;
        int bit=1<<side;
        if((consumed&bit)==0){consumed|=bit;press(side);}
        return true;
    }
    /** Snapshot the exact note which has already been judged. No changes to its timing or score. */
    private static Burst hitBurst(int side,long at,long noteTime,boolean accepted,RideAimPunch.Point aimed){
        if(!accepted)return new Burst(side,at,accepted,aimed);
        RhythmEngine.Note note=game.lastHitNote();
        if(note==null)return new Burst(side,at,true,aimed);
        var contact=aimed;
        if(contact==null){
            float z=RideAimPunch.frontZ(note.ms(),noteTime,lead(),aimTravel(),HIT_PLANE)+(aimPunch()?RideAimPunch.SIZE:RideNoteVisual.CLASSIC_SIZE)*.5f;
            contact=aimPunch()?(aimVariant()==RideAimPunch.Variant.MOVING?RideAimPunch.position(note.ms(),side,z):RideAimPunch.stationaryCenter(note.ms(),side,HIT_PLANE)):new RideAimPunch.Point(RideNoteVisual.center(side),RideNoteVisual.CLASSIC_Y,z);
        }
        return new Burst(side,at,true,contact,RideNoteVisual.screenContactScale(note.ms(),noteTime,lead(),rideHudW,rideHudH));
    }
    private static RideHitPresentation.Strike recentStrike(int side,long now){
        for(int i=BURSTS.size()-1;i>=0;i--){var b=BURSTS.get(i);long age=now-b.at();if(b.side()==side&&b.hit()&&age>=0&&age<=330&&b.target()!=null)return new RideHitPresentation.Strike(b.target(),b.screenScale(),age);}
        return null;
    }
    private static void press(int side){
        if(!controlsActive()||watching)return;
        if(aimPunch()){
            if(side!=0||elapsed()<0)return;
            long t=elapsed(),noteTime=chartTime(t);
            var target=aimedTarget(noteTime);
            int lane=target==null?0:target.note().lane();
            PartyRhythmRideCosmetics.swing(lane);
            var hit=game.pressNote(lane,target==null?-1:target.note().ms(),noteTime);
            if(hit==null)return;
            if(hit.value>0)playSlice(lane,hit==RhythmEngine.Hit.PERFECT);
            if(target!=null){BURSTS.add(hitBurst(lane,t,noteTime,hit.value>0,target.center()));if(BURSTS.size()>24)BURSTS.remove(0);}
            return;
        }
        PartyRhythmRideCosmetics.swing(side);if(lyricMarkers!=null){lyricMarkers.mark(lyricElapsed());return;}if(lyricPreview)return;if(recording){recordHit(side,elapsed());return;}if(calibrating||elapsed()<0)return;
        long eventTime=elapsed(),noteTime=chartTime(eventTime);RhythmEngine.Hit hit=game.press(side,noteTime);if(hit==null)return;
        if(hit.value>0)playSlice(side,hit==RhythmEngine.Hit.PERFECT);
        BURSTS.add(hitBurst(side,eventTime,noteTime,hit.value>0,null));
        if(BURSTS.size()>24)BURSTS.remove(0);
    }
    private static void loadHitSound(){
        if(hitSoundLoaded)return;hitSoundLoaded=true;
        try{if(!Files.isRegularFile(HIT_SOUND_FILE,LinkOption.NOFOLLOW_LINKS)||Files.size(HIT_SOUND_FILE)>2048){RideHitSound.prepare("",hitSoundVolume,PartyRhythmRide::notice);return;}
            JsonObject data=JsonParser.parseString(Files.readString(HIT_SOUND_FILE)).getAsJsonObject();
            if(data.has("volume"))hitSoundVolume=Math.max(0,Math.min(100,data.get("volume").getAsInt()));
            String custom=data.has("custom")?data.get("custom").getAsString():"";if(RideHitSound.validName(custom))customHitSound=custom;
        }catch(Exception ignored){}RideHitSound.prepare(customHitSound,hitSoundVolume,PartyRhythmRide::notice);
    }
    private static int hitSoundStatus(FabricClientCommandSource src){
        loadHitSound();return message(src,"Rhythm Ride hit sound "+hitSoundVolume+"% • "+RideHitSoundShop.status(RideHitSound.status(customHitSound))+" • 0 mutes it; preview tests it.",true);
    }
    private static int setHitSound(FabricClientCommandSource src,int volume){
        loadHitSound();int previous=hitSoundVolume;hitSoundVolume=Math.max(0,Math.min(100,volume));
        if(!saveHitSound()){hitSoundVolume=previous;return message(src,"Could not save hit sound volume; previous setting kept.",false);}
        RideHitSound.prepare(customHitSound,hitSoundVolume,PartyRhythmRide::notice);
        return hitSoundStatus(src);
    }
    private static boolean saveHitSound(){Path temp=null;
        try{JsonObject data=new JsonObject();data.addProperty("volume",hitSoundVolume);data.addProperty("custom",customHitSound);
            Files.createDirectories(HIT_SOUND_FILE.getParent());temp=Files.createTempFile(HIT_SOUND_FILE.getParent(),"ride-hit-sound-",".tmp");
            Files.writeString(temp,GSON.toJson(data));try{Files.move(temp,HIT_SOUND_FILE,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}catch(AtomicMoveNotSupportedException ex){Files.move(temp,HIT_SOUND_FILE,StandardCopyOption.REPLACE_EXISTING);}
        }catch(Exception ex){return false;}
        finally{if(temp!=null)try{Files.deleteIfExists(temp);}catch(IOException ignored){}}
        return true;
    }
    private static int chooseHitSound(FabricClientCommandSource src,String name){
        loadHitSound();String previous=customHitSound;String next=name.strip();
        if(!next.isEmpty()&&(!RideHitSound.validName(next)||!RideHitSound.choices().contains(next)))return pathMessage(src,"Put a .ogg or .wav file inside ",RideHitSound.DIR," first (2 MB, up to 2 seconds).",false);
        customHitSound=next;if(!saveHitSound()){customHitSound=previous;return message(src,"Could not save custom hit sound; previous setting kept.",false);}
        if(!RideHitSoundShop.selectClassic())return message(src,"Local sound saved; equip Classic / Local in Hit Sounds shop to hear it.",false);
        if(next.isEmpty()){RideHitSound.prepare("",hitSoundVolume,PartyRhythmRide::notice);return message(src,"Original crash-sweep hit effect restored.",true);}
        RideHitSound.prepare(next,hitSoundVolume,PartyRhythmRide::notice);return message(src,"Preparing local hit sound "+next+". Built-in effect stays available if loading fails.",true);
    }
    /** Local slash + crisp snap on successful virtual slices only; a tiny extra sparkle for PERFECT. */
    private static void playSlice(int side,boolean perfect){
        loadHitSound();if(hitSoundVolume==0)return;
        if(RideHitSoundShop.playEquipped(side,perfect,hitSoundVolume))return;
        if(RideHitSound.play(customHitSound,hitSoundVolume))return;
        RideHitSoundShop.playClassic(side,perfect,hitSoundVolume);
    }
    static boolean previewShopHitSound(RideShop.Product p){
        loadHitSound();if(hitSoundVolume==0)return false;
        if(RideHitSoundShop.play(p.id(),0,true,hitSoundVolume))return true;
        if(RideHitSound.play(customHitSound,hitSoundVolume))return true;
        return RideHitSoundShop.playClassic(0,true,hitSoundVolume);
    }
    private static void pollMouse(){
        int mask=mouseMask();int fresh=mask&~down;down=mask;consumed&=mask;
        if(!controlsActive()){consumed|=mask;return;}
        for(int side=0;side<2;side++){int bit=1<<side;if((fresh&bit)!=0&&(consumed&bit)==0){consumed|=bit;press(side);}}
    }
    private static void syncRideStage(Minecraft mc){if(game!=null&&arena!=null&&world==mc.level&&mc.level!=null&&!lyricOnly()&&!effectiveImmersive())RideStageIsolation.sync(mc.level,arena.x(),arena.y(),arena.z(),arena.yaw());else RideStageIsolation.stop();}
    static void tick(Minecraft mc){try{tickRide(mc);pollAutoImports(mc);}finally{syncRideStage(mc);RideStageIsolation.tick();RideMusicMute.sync();}}
    private static void tickRide(Minecraft mc){
        RideLyricCueAudio.tick(mc);
        if(game==null)return;
        if(mc.level!=world||mc.player==null||(!lyricOnly()&&!inSeat(arena))||!session.isBlank()&&(PartyRideInvites.inMatch(session)?!PartyRideInvites.connected(session):(!PartyGamesRelayClient.isConnected()||!host(sessionHost)))){stop(false);notice("Ride ended because you left the seat or party.");return;}
        if(PartyRhythm.playing()||PartyMinigameState.active()||MemoryBuilders.active()||BuildGuess.active()){stop(false);return;}
        if(PAUSE_CLOCK.paused()){pollMouse();return;}
        RidePitchLimit.apply(mc.player);
        if(calibrating||recording||lyricMarkers!=null){calibrationInput(mc);if(game==null)return;}
        if(!lyricOnly()&&finishedAt==0)GameViewOverrides.acquire("ride",mc);
        pollMouse();long t=elapsed();
        if(t>=-3000){int cue=t<0?(int)((-t+999)/1000):0;if(cue!=countdownCue&&countdownCue!=0){countdownCue=cue;mc.player.playSound(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_PLING.value(),.85f,cue==0?1.8f:1.1f);}}
        if(t>=0&&!audioStarted){audioStarted=true;Song song=SONGS.get(game.chart().id());if(song!=null&&!song.audio().isBlank()){
            try{if(session.isBlank()||RideLocalAudio.local(song.audio())){RideLocalAudio.start(song.audio(),startNano,message->{notice(message);if(watching){stop(false);PartyRhythmRideScreen.reopenComparison();}else if(lyricOnly())stop(false);});if(lyricOnly())lyricAudioStartNano=startNano;}
                else{audio=SimpleSoundInstance.forUI(SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(MOD,song.audio())),1f,.95f);mc.getSoundManager().play(audio);if(lyricOnly())lyricAudioStartNano=System.nanoTime();}}
            catch(Exception e){notice("Sound could not play.");if(watching){stop(false);PartyRhythmRideScreen.reopenComparison();return;}if(lyricOnly()){stop(false);return;}}
        }else if(lyricOnly()||watching){boolean wasWatch=watching;notice("Selected playback audio is unavailable.");stop(false);if(wasWatch)PartyRhythmRideScreen.reopenComparison();return;}}
        if(lyricOnly()){
            long duration=lyricMarkers!=null?lyricMarkers.duration():game.chart().durationMs();
            if(finishedAt==0&&lyricElapsed()>=duration){
                finishElapsed=duration;finishedAt=System.currentTimeMillis();RideLocalAudio.stop();
                if(audio!=null){try{mc.getSoundManager().stop(audio);}catch(RuntimeException ignored){}audio=null;}
            }
            if(lyricPreview&&finishedAt>0&&System.currentTimeMillis()-finishedAt>10000)stop(false);
            return;
        }
        if(watching){tickWatch(t);return;}
        if(calibrating||recording){BURSTS.removeIf(b->t-b.at()>400);if(t>=game.chart().durationMs()&&finishedAt==0){finishElapsed=t;finishedAt=System.currentTimeMillis();BURSTS.clear();restoreRideFov(mc);}return;}
        if(t>=0&&finishedAt==0){game.tick(chartTime(t));BURSTS.removeIf(b->t-b.at()>400);if(game.finished()&&t>=game.chart().durationMs()){
            if(RideDeadpoolChallenge.SONG.equals(game.chart().id())&&!CosmeticProfile.deadpoolKatanasEarned()){
                Song challengeSong=SONGS.get(game.chart().id());
                if(challengeSong!=null&&RideDeadpoolChallenge.complete(game,challengeSong.audio(),!watching&&!calibrating&&!recording&&!lyricOnly()&&!preview)){
                    if(CosmeticProfile.earnDeadpoolKatanas())notice("Deadpool Katanas unlocked! Zero misses in Bye Bye Bye.");
                    else if(!CosmeticProfile.hasPermanentDeadpoolPack())notice("Zero-miss clear! Own the Deadpool Pack permanently to earn the katanas.");
                    else notice("Zero-miss clear, but reward could not be saved. Please retry.");
                }
            }
            finishTheme=currentTheme();finishElapsed=t;finishedAt=System.currentTimeMillis();BURSTS.clear();restoreRideFov(mc);if(RideEndSequence.duration(finishTheme.name())==0)RhythmCelebration.start();publish(true);}else if(t-lastPublish>=1000){lastPublish=t;publish(false);}}
        if(finishedAt>0&&System.currentTimeMillis()-finishedAt>30000)stop(false);
    }
    private static void tickWatch(long elapsed){
        if(game==null||elapsed<0)return;
        long chartNow=chartTime(elapsed);var notes=game.chart().notes();int sounds=0;
        // Catch up each real note at its own timestamp before advancing the engine clock.
        // This is deterministic even if a client tick skips several or simultaneous hits.
        while(watchIndex<notes.size()&&notes.get(watchIndex).ms()<=chartNow){
            var n=notes.get(watchIndex++);
            RhythmEngine.Hit hit=game.press(n.lane(),n.ms());
            if(hit!=RhythmEngine.Hit.PERFECT){notice("Watch preview lost chart synchronization; stopped.");stop(false);PartyRhythmRideScreen.reopenComparison();return;}
            PartyRhythmRideCosmetics.swing(n.lane());
            long age=chartNow-n.ms();
            if(age<=400){BURSTS.add(hitBurst(n.lane(),Math.max(0,elapsed-age),n.ms(),true,null));if(BURSTS.size()>24)BURSTS.remove(0);}
            if(age<=150&&sounds++<4)playSlice(n.lane(),true);
        }
        game.tick(chartNow);BURSTS.removeIf(b->elapsed-b.at()>400);
        if(watchIndex==notes.size()&&elapsed>=game.chart().durationMs()&&chartNow>=game.chart().durationMs()){
            notice("Watch preview finished. No score or rewards recorded.");
            stop(false);PartyRhythmRideScreen.reopenComparison();
        }
    }
    private static void publish(boolean finish){
        if(watching||session.isBlank()||game==null)return;
        JsonObject j=new JsonObject();j.addProperty("kind","score");j.addProperty("session",session);j.addProperty("score",game.score());j.addProperty("accuracy",game.accuracy());j.addProperty("combo",game.bestCombo());j.addProperty("finished",finish);if(PartyRideInvites.inMatch(session))PartyRideInvites.publish(j);else if(PartyGamesRelayClient.isConnected())PartyGamesRelayClient.sendRideEvent(j,false);
    }
    public static void receive(String actor,JsonObject j){
        try{if(!PartyGamesRelayClient.isConnected()||!member(actor)||j==null)return;String kind=j.get("kind").getAsString(),id=j.get("session").getAsString();UUID.fromString(id);
            if(kind.equals("start")){if(!host(actor)||active())return;long wall=j.get("start").getAsLong(),now=System.currentTimeMillis();if(wall<=now||wall>now+20000)return;invitation=new Invite(id,actor,safe(j.get("song").getAsString()),Difficulty.parse(j.get("difficulty").getAsString()),wall,j.get("signature").getAsInt(),parseControlMode(j));notice("Party ride ready. Use /ride join before countdown ends.");}
            else if(kind.equals("stop")&&id.equals(session)&&actor.equals(sessionHost))stop(false);
            else if(kind.equals("score")&&game!=null&&id.equals(session)){int score=j.get("score").getAsInt(),combo=j.get("combo").getAsInt();double acc=j.get("accuracy").getAsDouble();if(score>=0&&score<=5_500_000&&combo>=0&&combo<=5000&&Double.isFinite(acc)&&acc>=0&&acc<=100&&SCORES.size()<65)SCORES.put(actor,new Result(score,acc,combo));}
        }catch(RuntimeException ignored){}
    }
    public static LiteralArgumentBuilder<FabricClientCommandSource> commands(String rootName){
        var root=ClientCommands.literal(rootName).executes(c->{open();return 1;});
        root.then(PartyRideInvites.command()).then(ClientCommands.literal("accept").executes(c->PartyRideInvites.accept()?1:0)).then(ClientCommands.literal("decline").executes(c->PartyRideInvites.decline()?1:0)).then(ClientCommands.literal("cancelinvite").executes(c->PartyRideInvites.cancelLobby()?1:0));
        if(rootName.equals("rhythm"))root.then(commands("ride"));
        for(boolean shared:new boolean[]{false,true}){
            var play=ClientCommands.literal(shared?"party":"start").executes(c->launch(availableDifficulty(Difficulty.NORMAL),shared)?1:0);
            for(var d:Difficulty.values())play.then(ClientCommands.literal(d.name().toLowerCase(Locale.ROOT)).executes(c->launch(d,shared)?1:0));root.then(play);
        }
        root.then(ClientCommands.literal("controls").executes(c->message(c.getSource(),"Ride controls: "+currentControlMode().title,true))
            .then(ClientCommands.literal("classic").executes(c->message(c.getSource(),selectControlMode(ControlMode.CLASSIC)?"Classic controls selected.":"Stop the ride before changing controls.",currentControlMode()==ControlMode.CLASSIC)))
            .then(ClientCommands.literal("aim").executes(c->message(c.getSource(),selectControlMode(ControlMode.AIM_PUNCH)?"Aim & Punch selected: available only on Easy with 3D scenery.":"Aim & Punch requires Easy difficulty and a 3D mode; stop any running ride first.",currentControlMode()==ControlMode.AIM_PUNCH)))
            .then(ClientCommands.literal("rings").executes(c->message(c.getSource(),selectControlMode(ControlMode.AIM_RING)?"Osu Aim selected (Easy / 3D).":"Stop the ride and select 3D first.",currentControlMode()==ControlMode.AIM_RING)))
            .then(ClientCommands.literal("grow").executes(c->message(c.getSource(),selectControlMode(ControlMode.AIM_GROW)?"Grow Aim selected (Easy / 3D).":"Stop the ride and select 3D first.",currentControlMode()==ControlMode.AIM_GROW))));
        root.then(ClientCommands.literal("stop").executes(c->{stop(true);return 1;})).then(ClientCommands.literal("leave").executes(c->{stop(true);return 1;})).then(ClientCommands.literal("join").executes(c->join()?1:0));
        var calibration=ClientCommands.literal("calibrate").executes(c->calibrate(availableDifficulty(Difficulty.NORMAL))?1:0);
        for(var d:Difficulty.values())calibration.then(ClientCommands.literal(d.name().toLowerCase(Locale.ROOT)).executes(c->calibrate(d)?1:0));root.then(calibration);
        var record=ClientCommands.literal("record");for(var d:Difficulty.values())record.then(ClientCommands.literal(d.name().toLowerCase(Locale.ROOT)).executes(c->recordChart(d)?1:0));root.then(record);
        root.then(ClientCommands.literal("saverecording").executes(c->{if(!recording)return message(c.getSource(),"Start recording a missing difficulty first.",false);saveRecording();return 1;}));
        root.then(ClientCommands.literal("recordlyrics").executes(c->recordLyrics()?1:0).then(ClientCommands.literal("status").executes(c->lyricRecordStatus(c.getSource()))));
        root.then(ClientCommands.literal("savelyrics").executes(c->saveLyrics()?1:0));
        root.then(lyricEditorCommands());
        root.then(ClientCommands.literal("subtitles").then(ClientCommands.literal("on").executes(c->{subtitles=true;return message(c.getSource(),"Ride subtitles enabled for supplied lyrics.",true);})).then(ClientCommands.literal("off").executes(c->{subtitles=false;return message(c.getSource(),"Ride subtitles hidden.",true);})));
        root.then(ClientCommands.literal("lightsstatus").executes(c->lightsStatus(c.getSource())));
        root.then(ClientCommands.literal("lightssongs").executes(c->lightSongs(c.getSource())));
        root.then(ClientCommands.literal("lyricstatus").executes(c->{if(lyricMarkers!=null)return lyricRecordStatus(c.getSource());if(SONGS.isEmpty())reloadSongs();String id=game==null?selectedSong:game.chart().id();int n=lyricsFor(id).size();return message(c.getSource(),n>0?n+" timed lyric lines loaded for "+id:"No supplied timed lyrics yet. Add "+id+".lrc to config/partygames-ride.",n>0);}));
        root.then(ClientCommands.literal("savecalibration").executes(c->{if(!calibrating)return message(c.getSource(),"Start a calibration preview first.",false);saveCalibration();return 1;}));
        root.then(ClientCommands.literal("import").executes(c->{try{Files.createDirectories(IMPORT_DIR);return pathMessage(c.getSource(),"Put one Beat Saber ZIP or extracted folder in ",IMPORT_DIR,". Click to open. Place a complete v2/v3 map ZIP or folder here, open Rhythm Ride and wait a few seconds. Compatible supplied audio and cover are automatic. /rhythm ride import <filename> is still chart-only.",true);}catch(Exception ex){return message(c.getSource(),"Could not create import folder.",false);}})
            .then(ClientCommands.argument("filename",StringArgumentType.greedyString())
                .suggests((ctx,b)->net.minecraft.commands.SharedSuggestionProvider.suggest(RideBeatSaberImport.candidates(IMPORT_DIR),b))
                .executes(ctx->importBeatSaber(StringArgumentType.getString(ctx,"filename"),false,ctx.getSource()))));
        root.then(ClientCommands.literal("importaudio").then(ClientCommands.argument("filename",StringArgumentType.greedyString())
                .suggests((ctx,b)->net.minecraft.commands.SharedSuggestionProvider.suggest(RideBeatSaberImport.candidates(IMPORT_DIR),b))
                .executes(ctx->importBeatSaber(StringArgumentType.getString(ctx,"filename"),true,ctx.getSource()))));
        root.then(ClientCommands.literal("shop").executes(c->PartyGamesClient.deferCommandScreen(RideShop::open)));
        root.then(ClientCommands.literal("locker").executes(c->PartyGamesClient.deferCommandScreen(RideShop::openLocker)));
        root.then(ClientCommands.literal("rescan").executes(c->{if(active()||importing||librarySyncing)return message(c.getSource(),"Stop the current ride or import first.",false);reloadSongs();return message(c.getSource(),"Rescanned "+SONGS.size()+" bundled, local and cached songs.",true);}));
        root.then(ClientCommands.literal("library").then(ClientCommands.literal("sync").executes(c->syncLibrary()?1:0)).then(ClientCommands.literal("folder").executes(c->pathMessage(c.getSource(),"Local charts: ",CHART_DIR,"",true))));
        root.then(ClientCommands.literal("watch").requires(source->PartyGamesClient.authorizedDeveloper()).executes(ctx->watchSelected(ctx.getSource(),null)).then(ClientCommands.argument("difficulty",StringArgumentType.word()).suggests((ctx,b)->net.minecraft.commands.SharedSuggestionProvider.suggest(java.util.Arrays.stream(Difficulty.values()).map(d->d.name().toLowerCase(java.util.Locale.ROOT)).toList(),b)).executes(ctx->watchSelected(ctx.getSource(),StringArgumentType.getString(ctx,"difficulty")))));
        root.then(ClientCommands.literal("songs").executes(c->{reloadSongs();for(Song s:SONGS.values())c.getSource().sendFeedback(Component.literal("§e"+s.id()+" §7— "+s.title()+(s.audio().isBlank()?" (silent)":"")));return 1;}));
        root.then(ClientCommands.literal("hud").executes(c->{var hud=Minecraft.getInstance().gui.hud;if(hud.isHidden())hud.toggle();return message(c.getSource(),"Rhythm Ride HUD visible. F1 toggles the normal GUI.",true);}));
        root.then(ClientCommands.literal("maps").executes(c->{loadMaps();Arena selected=current();int count=0;for(Arena a:ARENAS.values())if(a.scope().equals(scope())){count++;c.getSource().sendFeedback(Component.literal((selected!=null&&selected.name().equalsIgnoreCase(a.name())?"§a✓ ":"§e")+a.name()));}return count==0?message(c.getSource(),"No saved ride arenas in this world.",false):1;}));
        root.then(ClientCommands.literal("map").then(ClientCommands.argument("name",StringArgumentType.word())
            .suggests((c,b)->{loadMaps();return net.minecraft.commands.SharedSuggestionProvider.suggest(ARENAS.values().stream().filter(v->v.scope().equals(scope())).map(Arena::name).toList(),b);})
            .executes(c->{if(active())return message(c.getSource(),"Stop the current ride first.",false);loadMaps();String k=key(StringArgumentType.getString(c,"name"));Arena a=ARENAS.get(k);if(a==null||!a.scope().equals(scope()))return message(c.getSource(),"Unknown ride arena in this world.",false);return selectArena(a.name())?message(c.getSource(),"Selected "+a.name(),true):message(c.getSource(),"Could not select arena.",false);})));

        root.then(ClientCommands.literal("song").then(ClientCommands.argument("id",StringArgumentType.word()).suggests((c,b)->net.minecraft.commands.SharedSuggestionProvider.suggest(SONGS.keySet(),b)).executes(c->{if(active())return message(c.getSource(),"Stop the current ride first.",false);reloadSongs();try{String id=safe(StringArgumentType.getString(c,"id"));if(!chooseSong(id))return message(c.getSource(),"Unknown song.",false);return message(c.getSource(),"Selected "+selectedTitle(),true);}catch(Exception ex){return message(c.getSource(),"Invalid song.",false);}})));
        root.then(ClientCommands.literal("hitsound").executes(c->hitSoundStatus(c.getSource()))
            .then(ClientCommands.argument("percent",com.mojang.brigadier.arguments.IntegerArgumentType.integer(0,100)).executes(c->setHitSound(c.getSource(),com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c,"percent"))))
            .then(ClientCommands.literal("folder").executes(c->{try{Files.createDirectories(RideHitSound.DIR);return pathMessage(c.getSource(),"Put a local .ogg or .wav sound (up to 2s, 2 MB) in ",RideHitSound.DIR," then /rhythm ride hitsound custom <filename>.",true);}catch(Exception ex){return message(c.getSource(),"Could not create hit sound folder.",false);}}))
            .then(ClientCommands.literal("custom").then(ClientCommands.argument("filename",StringArgumentType.greedyString())
                .suggests((ctx,b)->net.minecraft.commands.SharedSuggestionProvider.suggest(RideHitSound.choices(),b))
                .executes(ctx->chooseHitSound(ctx.getSource(),StringArgumentType.getString(ctx,"filename")))))
            .then(ClientCommands.literal("default").executes(c->chooseHitSound(c.getSource(),"")))
            .then(ClientCommands.literal("reload").executes(c->{loadHitSound();RideHitSound.prepare(customHitSound,hitSoundVolume,PartyRhythmRide::notice);return message(c.getSource(),"Reloading local hit effect.",true);}))
            .then(ClientCommands.literal("mute").executes(c->setHitSound(c.getSource(),0)))
            .then(ClientCommands.literal("reset").executes(c->setHitSound(c.getSource(),DEFAULT_HIT_SOUND)))
            .then(ClientCommands.literal("preview").executes(c->{loadHitSound();if(hitSoundVolume==0)return message(c.getSource(),"Hit sound is muted.",false);playSlice(0,true);return message(c.getSource(),"Perfect-hit sound preview.",true);}))
        );
        root.then(themeCommands("view"));root.then(themeCommands("theme"));root.then(ClientCommands.literal("distance").executes(c->message(c.getSource(),"Ride distance: "+(shortTrack()?"8 blocks":"Infinite / Long"),true)).then(ClientCommands.literal("8").executes(c->setShortTrack(true)?message(c.getSource(),"Ride distance: 8 blocks",true):message(c.getSource(),"Could not save distance.",false))).then(ClientCommands.literal("infinite").executes(c->setShortTrack(false)?message(c.getSource(),"Ride distance: Infinite / Long",true):message(c.getSource(),"Could not save distance.",false))).then(ClientCommands.literal("long").executes(c->setShortTrack(false)?message(c.getSource(),"Ride distance: Infinite / Long",true):message(c.getSource(),"Could not save distance.",false))));root.then(PartyRhythmRideCosmetics.commands("cosmetic"));root.then(RideOwnershipTest.commands());
        return root;
    }
    public static LiteralArgumentBuilder<FabricClientCommandSource> setupCommands(){
        var root=ClientCommands.literal("ride").requires(s->PartyGamesClient.authorizedDeveloper());
        root.then(PartyRhythmRideCosmetics.commands());root.then(PartyRhythmRideCosmetics.commands("cosmetic"));
        for(boolean replace:new boolean[]{false,true})root.then(ClientCommands.literal(replace?"anchor":"create").then(ClientCommands.argument("name",StringArgumentType.word()).executes(c->setArena(StringArgumentType.getString(c,"name"),replace,c.getSource()))));
        root.then(ClientCommands.literal("select").then(ClientCommands.argument("name",StringArgumentType.word()).executes(c->{loadMaps();String k=key(StringArgumentType.getString(c,"name"));if(!ARENAS.containsKey(k))return message(c.getSource(),"Unknown ride arena in this world.",false);selectedArena=k;return message(c.getSource(),"Selected "+current().name(),true);})));
        root.then(ClientCommands.literal("list").executes(c->{loadMaps();for(Arena a:ARENAS.values())if(a.scope().equals(scope()))c.getSource().sendFeedback(Component.literal("§e"+a.name()+" §7"+Math.round(a.x())+" "+Math.round(a.y())+" "+Math.round(a.z())));return 1;}));
        root.then(ClientCommands.literal("test").executes(c->{open();return 1;}));
        root.then(ClientCommands.literal("preview").executes(c->{preview=!preview;return message(c.getSource(),"Preview "+(preview?"on":"off"),true);}));
        root.then(ClientCommands.literal("chartfolder").executes(c->{try{Files.createDirectories(CHART_DIR);return pathMessage(c.getSource(),"Local chart folder: ",CHART_DIR,"",true);}catch(Exception ex){return message(c.getSource(),"Could not create chart folder.",false);}}));
        root.then(ClientCommands.literal("guide").executes(c->{c.getSource().sendFeedback(Component.literal("§6Ride setup: §fSit in your cart facing the track. /amap ride create <name>; /amap ride preview; /amap ride test. Repeat for multiple arenas. /amap ride anchor <name> moves a seat."));return 1;}));
        return root;
    }

    private static void rect(GuiGraphicsExtractor g,int x,int y,int w,int h,int color){if(w>0&&h>0)g.fill(x,y,x+w,y+h,color);}
    private static int color(int lane){return skinColor(lane,false);}
    private static double depth(long ms,long t){return Math.max(0,Math.min(1,(ms-t)/(double)lead()));}
    /** Perspective tunnel HUD, independent of wall occlusion. No camera movement or world packets. */
    private static void tunnel(GuiGraphicsExtractor g,int w,int h,long t){
        rideHudW=w;rideHudH=h;
        g.fill(0,0,w,h,0xff020309);
        RideScenery scenery=currentTheme();var renderLights=lightTimeline.forParty(scenery==RideScenery.MEGAPARTY);double light=renderLights.pulse(t);
        double gold=goldRoomStrength(scenery,t);
        double surfaceDistance=scenery==RideScenery.DISNEY_CARS?RideCarsRoute.distance(t,game.chart().durationMs()):scenery==RideScenery.HILLS?RideRouteVisual.hillDistance(t):RideTrackGeometry.distance(t);
        RideScenery.Paint movingSurface=RideSurfaceFlow.decorate2D(scenery,(x,y,bw,bh,c)->rect(g,x,y,bw,bh,RideMineGoldCue.tint(c,gold)),w,h,surfaceDistance);
        if(scenery==RideScenery.DISNEY_AVENGERS&&game.chart().id().equals("bs_592"))RideInfinityWarRoute.draw2D(movingSurface,w,h,t,game.chart().durationMs(),light);
        else scenery.draw(movingSurface,w,h,t,light,game.chart().durationMs());
        if(gold>0)RideAuthoredLights.draw2D((x,y,bw,bh,c)->rect(g,x,y,bw,bh,RideMineGoldCue.tint(c,gold)),w,h,t,renderLights);
        else RideAuthoredLights.draw2D((x,y,bw,bh,c)->rect(g,x,y,bw,bh,c),w,h,t,renderLights);
        RideShop.overlay(g,w,h,t,scenery);
        int cx=w/2,hy=h*35/100,nearY=h*78/100;double max=Math.min(w*.45,h*.69);
        boolean boat=scenery==RideScenery.DISNEY_PIRATES,film=scenery.collectionOnly()||scenery==RideScenery.DEADPOOL;
        if(!boat&&scenery!=RideScenery.ROOMS)drawRoad(g,cx,hy,nearY,h,max,surfaceDistance,scenery==RideScenery.DISNEY_STITCH?RideStitchRoute.trackGroundColor(t,game.chart().durationMs()):0xff282b36);
        else if(boat)for(int i=0;i<14;i++){double a=1-(i-(Math.max(0,t)%420)/420d)/14d,k=a*a;int yy=hy+(int)((nearY-hy)*k),xx=(int)(max*(.15+.80*k)),len=Math.max(1,(int)(14*k));for(int side:new int[]{-1,1})rect(g,cx+side*xx-len/2,yy,len,Math.max(1,(int)(2*k)),0x9966c3d5);}
        // Tiny streaks live outside the two gameplay rails; depth brings them toward the rider.
        int sparkBudget=scenery==RideScenery.MEGAPARTY?16:RhythmRideEffects.MAX_SPARKS,sparksDrawn=0;
        if(finishedAt==0&&!film)for(var s:RhythmRideEffects.sparks(t,31f)){
            if(sparksDrawn++>=sparkBudget)break;
            double k=.038+.962*s.approach()*s.approach();
            int xx=cx+(int)(Math.copySign(max*(.70+Math.abs(s.x())*.17)*k,s.x()));
            int yy=hy+(int)((nearY-hy)*k-(s.y()+.35)*h*.10*k);
            int width=Math.max(1,(int)(1+2*k)),length=Math.max(1,(int)(2+9*k));
            rect(g,xx,yy,width,length,s.color());
        }
        double endPulse=endMarkerPulse(t);
        for(int layer=0;layer<3;layer++){
            int radius=Math.max(2,(int)((9-layer*3)*(1+.14*endPulse)));int y=hy-7;
            rect(g,cx-radius,y-radius,radius*2,radius*2,(renderLights.authored()?RhythmRideEffects.farLight(endPulse,layer,renderLights.tint(t)):RhythmRideEffects.farLight(endPulse,layer)));
        }
        if(!boat){
            double d=surfaceDistance;
            double phase=d%RideTrackGeometry.SLEEPER_SPACING/RideTrackGeometry.SLEEPER_SPACING;
            for(int i=17;i>=-4;i--){double z=(i-phase)/18.0,p=1-z;int y=hy+(int)((nearY-hy)*p*p);if(y>=h)continue;int width=(int)(max*(.04+.96*p*p)),thick=Math.max(1,(int)(5*p));rect(g,cx-width,y,width*2,Math.min(thick,h-y),0xff252a36);for(int side=-1;side<=1;side+=2)rect(g,cx+side*width/2-2,y,4,Math.min(thick+4,h-y),0xff777a8e);}
        }
        // rails and neon lane lines via perspective strips
        if(!boat)drawRailStrips(g,cx,hy,nearY,h,max);
        if(finishedAt==0)RidePassingProps.render2D(g,game.chart().id(),t,game.chart().durationMs(),scenery,w,h);
        long noteTime=chartTime(t);var visible=recording?List.<RhythmEngine.Visible>of():game.visible(noteTime,lead());long[] nearest=RideNoteVisual.nearest(visible,noteTime,game.window());
        // Thin centered rings match the actual note center/size at the judgement instant.
        for(int i=visible.size()-1;i>=0;i--){var n=visible.get(i);double k=RideNoteVisual.screenContactScale(n.ms(),noteTime,lead(),w,h),lit=RideNoteVisual.intensity(n.ms(),noteTime,lead(),game.window(),n.lane()<2&&nearest[n.lane()]==n.ms());int y=hy+(int)((nearY-hy)*k),x=cx+(int)((n.lane()==0?-1:1)*max*RideNoteVisual.SCREEN_LANE*k),s=Math.max(3,(int)(RideNoteVisual.screenSize(h)*k));int source=noteColor(n.lane(),n.ms()),c=RideNoteVisual.tint(source,lit);if(RideShop.bubbleBlocks())RideBubbleTargets.draw2D((a,b,ww,hh,cc)->rect(g,a,b,ww,hh,cc),x,y,s,c);else if(RideCreativeTargets.supports(RideShop.blockStyle()))RideCreativeTargets.draw2D((a,b,ww,hh,cc)->rect(g,a,b,ww,hh,cc),RideShop.blockStyle(),x,y,s,c);else if(scenery==RideScenery.FRUITNINJA){if(paired(n.ms())){rect(g,x-s/2-2,y-s/2-2,s+4,s+4,source);}RidePremiumTargets.draw2D((a,b,ww,hh,cc)->rect(g,a,b,ww,hh,RideNoteVisual.tint(cc,lit)),x,y,s,RidePremiumTargets.fruit(n.ms(),n.lane()),source);}else{rect(g,x-s/2-2,y-s/2-2,s+4,s+4,0xff1c1e2d);rect(g,x-s/2,y-s/2,s,s,c);rect(g,x-s/2+2,y-s/2+2,Math.max(1,s-4),Math.max(1,s/6),RideNoteVisual.tint(WHITE,lit));}}
        for(int side=0;side<2;side++){int x=cx+(int)((side==0?-1:1)*max*RideNoteVisual.SCREEN_LANE),s=RideNoteVisual.screenSize(h)+8,cl=RideNoteVisual.beatCue(visible,side,noteTime)?WHITE:color(side);rect(g,x-s/2,nearY-s/2,s,2,cl);rect(g,x-s/2,nearY+s/2-2,s,2,cl);rect(g,x-s/2,nearY-s/2,2,s,cl);rect(g,x+s/2-2,nearY-s/2,2,s,cl);}
        for(Burst b:BURSTS){long age=t-b.at();if(age<0||age>400)continue;int x=cx+(int)((b.side()==0?-1:1)*max*RideNoteVisual.SCREEN_LANE*b.screenScale()),y=hy+(int)((nearY-hy)*b.screenScale()),s=10+(int)(age/12);int c=b.hit()?color(b.side()):0xff626076;rect(g,x-s,y-s,2*s,2,c);rect(g,x-s,y+s,2*s,2,c);rect(g,x-s,y-s,2,2*s,c);rect(g,x+s,y-s,2,2*s,c);
            if(!styledHits())rect(g,x-8,nearY+25-(int)(12*Math.sin(Math.PI*age/400)),16,18,b.hit()?c:0xff655d6b);}
        if(finishedAt==0&&styledHits())RideHitPresentation.draw2D((x,y,bw,bh,c)->rect(g,x,y,bw,bh,c),visualHitStyle(),w,h,cx,hy,nearY,max,recentStrike(0,t),recentStrike(1,t),RideShop.saberColor(0),RideShop.saberColor(1),PartyRhythmRideCosmetics.hasPresentationModel(0),PartyRhythmRideCosmetics.hasPresentationModel(1));
        if(boat){int half=Math.max(28,w/7);rect(g,cx-half,h-12,half*2,12,0xff69422c);rect(g,cx-half-5,h-16,half*2+10,4,0xffad7949);for(int x=cx-half;x<cx+half;x+=Math.max(8,half/5))rect(g,x,h-12,2,12,0xff3b241b);}
        else{rect(g,cx-24,h-15,48,15,0xff2b2936);rect(g,cx-28,h-18,56,4,0xff5c5a6c);}
    }
    /** Join adjacent perspective rows into bounded, connected strips.
     * This reduces GuiRenderState nodes at high resolution without touching notes. */
    private static void drawRoad(GuiGraphicsExtractor g,int cx,int hy,int nearY,int end,double max,double distance,int centerColor){
        // Fully opaque, perspective-correct track bed from the horizon to the viewport edge.
        // Bounded strips match rail projection; the scenery never shows through the lanes.
        int den=Math.max(1,nearY-hy),step=Math.max(1,(end-hy+119)/120);
        for(int y=hy;y<end;y+=step){int h=Math.min(step,end-y);double f=(y+h-1-hy)/(double)den;int half=(int)(max*(.055+1.02*f));
            double z=18*(1-Math.sqrt(Math.max(0,f)))*RideTrackGeometry.SLEEPER_SPACING+distance;
            double phase=((z%2.7)+2.7)%2.7;
            int color=phase<.11?RideTrackGeometry.shade(centerColor,.74f):Math.floorMod((long)Math.floor(z/2.7),2)==0?centerColor:RideTrackGeometry.shade(centerColor,.91f);
            rect(g,cx-half,y,half*2,h,color);
            int shoulder=Math.max(1,(int)(3*f));rect(g,cx-half,y,shoulder,h,0xff58606a);rect(g,cx+half-shoulder,y,shoulder,h,0xff58606a);
        }
    }
    /** The distant target stays visible and follows the supplied chart/authored cue pulse in every scenery. */
    private static double goldRoomStrength(RideScenery scenery,long t){if(game==null||finishedAt>0)return 0;Song s=SONGS.get(game.chart().id());return s==null?0:RideMineGoldCue.strength(game.chart().id(),s.title(),s.artist(),scenery.name(),t,lightTimeline.pulse(t));}
    private static double endMarkerPulse(long t){
        Song song=game==null?null:SONGS.get(game.chart().id());
        double fallback=song==null?0:song.lighting().pulse(t);
        return Math.max(fallback,lightTimeline.pulse(t));
    }
    private static void drawRailStrips(GuiGraphicsExtractor g,int cx,int hy,int nearY,int end,double max){
        int step=Math.max(1,(end-hy+179)/180),den=Math.max(1,nearY-hy);
        for(int yy=hy;yy<end;yy+=step){
            int next=Math.min(end,yy+step);
            double a=(yy-hy)/(double)den,b=(next-1-hy)/(double)den;
            int low=(int)(max*(.04+.96*a)),high=(int)(max*(.04+.96*b)),rail=Math.max(1,(int)(2*b)),h=next-yy;
            rect(g,cx-high/2-rail,yy,(high-low)/2+rail*2+1,h,0xff9c9eb1);
            rect(g,cx+low/2-rail,yy,(high-low)/2+rail*2+1,h,0xff9c9eb1);
            rect(g,cx-high-1,yy,high-low+2,h,0xff692136);
            rect(g,cx+low-1,yy,high-low+2,h,0xff135b82);
        }
    }
    private static void countdownTitle(GuiGraphicsExtractor g,int cx,int h,long t){
        String title=RhythmRideEffects.title(t);if(title.isEmpty())return;
        var mc=Minecraft.getInstance();float scale=Math.max(2f,Math.min(4f,h/72f));
        int y=Math.max(43,h*42/100),color=t>=0?0xff8cf4ad:0xffffd36b;
        // Keep the world visible; only a small dark backing is behind the large title.
        int half=(int)((mc.font.width(title)+8)*scale/2);
        g.fill(cx-half,y-(int)(scale*7),cx+half,y+(int)(scale*7),0x98101828);
        var pose=g.pose();pose.pushMatrix();
        try{pose.translate((float)cx,(float)y);pose.scale(scale);
            g.centeredText(mc.font,Component.literal(title),0,-4,color);}
        finally{pose.popMatrix();}
    }
    private record LyricLayout(List<String> lines,float scale){}
    /** Keep size readable without changing timing/motion or clipping long lines at larger scales. */
    private static List<String> wrapLyric(net.minecraft.client.gui.Font font,String text,int maxWidth,int maxLines){
        List<String> lines=new ArrayList<>();String remaining=text.strip();
        while(!remaining.isBlank()&&lines.size()<maxLines){
            String part=font.plainSubstrByWidth(remaining,maxWidth);if(part.isEmpty())break;
            if(part.length()<remaining.length()){int split=part.lastIndexOf(' ');if(split>0)part=part.substring(0,split);}
            lines.add(part);remaining=remaining.substring(part.length()).stripLeading();
        }
        if(!remaining.isBlank()&&!lines.isEmpty()){
            int last=lines.size()-1;String clipped=font.plainSubstrByWidth(lines.get(last),Math.max(1,maxWidth-font.width("…")));
            lines.set(last,clipped+"…");
        }
        return lines;
    }
    private static LyricLayout layoutLyric(net.minecraft.client.gui.Font font,String text,float desired,float maxWidth,int maxLines){
        float scale=Math.max(.45f,desired);List<String> lines=List.of();
        for(int i=0;i<12;i++){
            lines=wrapLyric(font,text,Math.max(12,(int)(maxWidth/scale)),maxLines);
            if(lines.isEmpty()||!lines.get(lines.size()-1).endsWith("…")||scale<=.55f)break;
            scale=Math.max(.5f,scale*.88f);
        }
        return new LyricLayout(lines,scale);
    }
    private static void lyricHud(GuiGraphicsExtractor g,long t){
        if(lyrics.isEmpty()||finishedAt>0)return;loadLyricSizes();var font=Minecraft.getInstance().font;int w=g.guiWidth(),h=g.guiHeight();
        for(RideLyrics.Flight line:displayLyrics.flights(lyricTime(t,false),flyingLyricLead)){
            double a=line.approach(),perspective=a*a;int direction=line.left()?-1:1;
            double distant=Math.max(0,1-a/(1100d/2700d));
            float x=(float)(w*.5+direction*w*(.15+.52*perspective-.08*distant)),y=(float)(h*(.30-.25*perspective+.025*distant));
            float requested=(float)(.68+1.18*perspective-.12*distant)*flyingLyricSize*(float)(1+.10*line.cuePulse());
            int alpha=(int)(255*Math.min(1,Math.min(a*9,(1-a)*11)));
            if(alpha<20||line.text().isBlank())continue;int tint=line.left()?0xFFE4B1:0xBCEAFF;double pulse=line.cuePulse();
            int rr=(int)(((tint>>16)&255)*(1-pulse)+255*pulse),gg=(int)(((tint>>8)&255)*(1-pulse)+255*pulse),bb=(int)((tint&255)*(1-pulse)+255*pulse);
            int color=(alpha<<24)|(rr<<16)|(gg<<8)|bb;
            LyricLayout layout=layoutLyric(font,line.text(),requested,Math.max(30,w*.42f),2);
            float scale=layout.scale();if(layout.lines().isEmpty())continue;
            g.pose().pushMatrix();g.pose().translate(x,y);g.pose().scale(scale,scale);
            for(int i=0;i<layout.lines().size();i++)g.centeredText(font,Component.literal(layout.lines().get(i)),0,i*11,color);
            g.pose().popMatrix();
        }
    }
    private static void subtitleHud(GuiGraphicsExtractor g,long t){
        if(!subtitles||lyrics.isEmpty()||finishedAt>0||t<0)return;loadLyricSizes();
        String text=displayLyrics.current(lyricTime(t,true));if(text.isBlank())return;
        var font=Minecraft.getInstance().font;int w=g.guiWidth(),h=g.guiHeight(),cx=w/2,y=h>155?h-90:Math.max(34,h/2-15);
        float scaleLimit=Math.max(.7f,(y-33)/33f);
        LyricLayout layout=layoutLyric(font,text,Math.min(subtitleLyricSize,scaleLimit),Math.max(24,w-26),3);
        var lines=layout.lines();if(lines.isEmpty())return;float scale=layout.scale();
        int width=lines.stream().mapToInt(font::width).max().orElse(0)+12,top=-(lines.size()-1)*11;
        g.pose().pushMatrix();g.pose().translate(cx,y);g.pose().scale(scale,scale);
        g.fill(-width/2,top-3,(width+1)/2,11,0xd0111622);
        for(int i=0;i<lines.size();i++)g.centeredText(font,Component.literal(lines.get(i)),0,top+i*11,0xffffffff);
        g.pose().popMatrix();
    }
    /** Front-on timing strip: both lanes share one horizontal hit line, so depth can never disguise a double hit. */
    private static void timingGuide(GuiGraphicsExtractor g,long t){
        if(recording||finishedAt>0||t<0)return;
        int w=g.guiWidth(),h=g.guiHeight(),cx=w/2;
        if(h<64||w<48)return;
        int line=h-19,y=Math.max(34,line-Math.min(48,Math.max(14,h/4)));
        int lw=Math.min(16,Math.max(7,w/9)),gap=3,half=lw+gap+2;
        g.fill(cx-half,y-2,cx+half,line+5,0xe9121826);
        for(int lane=0;lane<2;lane++){int x=cx+(lane==0?-lw-gap:gap);g.fill(x,y,x+lw,line+4,0xc8000000|(RideNoteVisual.tint(color(lane),.4)&0xffffff));}
        long[] nearest={Long.MAX_VALUE,Long.MAX_VALUE};long now=chartTime(t);
        for(var n:game.visible(now,700)){
            if(n.lane()<0||n.lane()>1)continue;
            long dt=n.ms()-now;if(dt<0||dt>700)continue;
            int x=cx+(n.lane()==0?-lw-gap:gap),ny=Math.max(y,Math.min(line+2,line-(int)Math.round(dt*(line-y)/700.0)));
            nearest[n.lane()]=Math.min(nearest[n.lane()],n.ms());
            g.fill(x+1,ny-2,x+lw-1,ny+3,0xff111520);g.fill(x+2,ny-1,x+lw-2,ny+2,noteColor(n.lane(),n.ms()));
        }
        g.fill(cx-half,line,cx+half,line+1,0xfff7f1da);
        if(nearest[0]!=Long.MAX_VALUE&&nearest[1]!=Long.MAX_VALUE&&nearest[0]==nearest[1]&&Math.min(nearest[0],nearest[1])-now<=280&&y>43)
            g.centeredText(Minecraft.getInstance().font,Component.literal(aimPunch()?"2 TARGETS":"BOTH"),cx,y-10,skinColor(0,true));
    }
    private static void lyricRecordingHud(GuiGraphicsExtractor g,long countdown){
        var mc=Minecraft.getInstance();int w=g.guiWidth(),h=g.guiHeight(),cx=w/2;
        long t=finishedAt>0?lyricMarkers.duration():Math.max(0,lyricElapsed());
        g.fill(0,0,w,32,0xe3121320);
        g.centeredText(mc.font,Component.literal("LYRIC TIMING • "+lyricMarkers.title()),cx,3,WHITE);
        g.centeredText(mc.font,Component.literal(lyricMarkers.size()+" line starts • "+(t/1000)+"s / "+(lyricMarkers.duration()/1000)+"s"),cx,15,WHITE);
        rect(g,0,29,(int)(w*Math.min(1,t/(double)lyricMarkers.duration())),3,BLUE);
        if(countdown<0)countdownTitle(g,cx,h,countdown);
        else if(finishedAt>0)g.centeredText(mc.font,Component.literal("Finished • ENTER or /ride savelyrics to save"),cx,h/2,0xffffd36b);
        else if(lyricMarkers.last()>=0&&t-lyricMarkers.last()<700)g.centeredText(mc.font,Component.literal("LINE "+lyricMarkers.size()+" • "+lyricMarkers.last()+" ms"),cx,h/3,0xff8cf4ad);
        g.centeredText(mc.font,Component.literal("CLICK EITHER BUTTON AT EACH LINE START • ENTER SAVE"),cx,h-10,WHITE);
    }
    /** Editing preview only: one static caption in the center, never flying. Normal ride keeps lyricHud unchanged. */
    private static void staticLyricPreviewCaption(GuiGraphicsExtractor g,long t){
        String remaining=displayLyrics.current(lyricTime(t,true));if(remaining.isBlank())return;
        var font=Minecraft.getInstance().font;int w=g.guiWidth(),h=g.guiHeight(),cx=w/2,cy=h*40/100;
        float scale=Math.max(1f,Math.min(2.1f,w/260f));int max=Math.max(35,(int)((w-24)/scale));
        var lines=new ArrayList<String>();
        while(!remaining.isBlank()&&lines.size()<4){
            String part=font.plainSubstrByWidth(remaining,max);if(part.isEmpty())break;
            if(part.length()<remaining.length()){int split=part.lastIndexOf(' ');if(split>0)part=part.substring(0,split);}
            lines.add(part);remaining=remaining.substring(part.length()).stripLeading();
        }
        if(lines.isEmpty())return;
        int half=(int)Math.ceil((lines.stream().mapToInt(font::width).max().orElse(0)+12)*scale/2),halfH=(int)Math.ceil((lines.size()*11+8)*scale/2);
        g.fill(cx-half,cy-halfH,cx+half,cy+halfH,0xd0111622);
        var pose=g.pose();pose.pushMatrix();try{pose.translate((float)cx,(float)cy);pose.scale(scale,scale);int y=-(lines.size()*11)/2;for(String line:lines){g.centeredText(font,Component.literal(line),0,y,0xffffffff);y+=11;}}finally{pose.popMatrix();}
    }
    private static void lyricPreviewHud(GuiGraphicsExtractor g,long countdown){
        var mc=Minecraft.getInstance();int w=g.guiWidth(),h=g.guiHeight(),cx=w/2;long t=finishedAt>0?game.chart().durationMs():lyricElapsed();
        g.fill(0,0,w,32,0xe3121320);g.centeredText(mc.font,Component.literal("LYRIC PREVIEW • "+game.chart().title()),cx,3,WHITE);
        g.centeredText(mc.font,Component.literal(lyrics.size()+" lines • "+Math.max(0,t/1000)+"s / "+game.chart().durationMs()/1000+"s • offset "+lyricOffsetLabel(effectiveLyricOffset(game.chart().id(),true))),cx,15,WHITE);
        rect(g,0,29,(int)(w*Math.max(0,Math.min(1,t/(double)game.chart().durationMs()))),3,BLUE);
        if(countdown<0)countdownTitle(g,cx,h,countdown);
        else if(finishedAt>0)g.centeredText(mc.font,Component.literal("Preview complete • /ride lyrics status"),cx,h/2,0xffffd36b);
        else if(t>=0)staticLyricPreviewCaption(g,t);
        g.centeredText(mc.font,Component.literal("/ride stop to leave preview"),cx,h-10,WHITE);
    }
    private static String songClock(long ms){long seconds=Math.max(0,ms)/1000;return seconds/60+":"+(seconds%60<10?"0":"")+seconds%60;}
    /** One top status bar, extracted last so flying lyrics or other ride art cannot cover it. */
    private static void statusHud(GuiGraphicsExtractor g,long t){
        var mc=Minecraft.getInstance();int w=g.guiWidth(),cx=w/2;
        long duration=game.chart().durationMs();String clock=songClock(Math.min(duration,finishedAt>0?duration:Math.max(0,t)))+" / "+songClock(duration);
        String title=(watching?"WATCH PREVIEW • ":"RHYTHM RIDE • ")+game.chart().title();
        String stats=watching?"AUTO-PLAY • "+watchIndex+"/"+game.chart().notes().size()+" notes • UNRANKED":recording?"RECORDING "+recordingDifficulty+" • "+RECORDED.size()+" hits":calibrating?"CALIBRATION • "+tuning.label():"SCORE "+game.score()+"    COMBO "+game.combo()+"    ACC "+String.format(Locale.ROOT,"%.1f%%",game.accuracy())+"    MISS "+game.misses();
        if(w<170&&!watching&&!recording&&!calibrating)stats="S "+game.score()+"   C "+game.combo()+"   "+String.format(Locale.ROOT,"%.1f%%",game.accuracy())+"   M "+game.misses();
        g.fill(0,0,w,32,0xf3121320);
        int clockW=Math.min(w-4,mc.font.width(clock)+8),titleW=Math.max(0,w-clockW-10);
        if(titleW>12)g.text(mc.font,Component.literal(mc.font.plainSubstrByWidth(title,titleW)),4,3,WHITE);
        g.fill(w-clockW-2,1,w-2,13,0xff263950);
        g.text(mc.font,Component.literal(mc.font.plainSubstrByWidth(clock,Math.max(1,clockW-5))),w-clockW+1,3,WHITE);
        float scale=Math.min(1f,Math.max(.45f,(w-6)/(float)Math.max(1,mc.font.width(stats))));
        g.pose().pushMatrix();try{g.pose().translate(cx,15);g.pose().scale(scale,scale);g.centeredText(mc.font,Component.literal(stats),0,0,WHITE);}finally{g.pose().popMatrix();}
        int progress=(int)(w*Math.max(0,Math.min(1,(double)t/duration)));rect(g,0,29,progress,3,BLUE);
    }
    static void hud(GuiGraphicsExtractor g){
        if(game==null)return;loadTheme();pollMouse();var mc=Minecraft.getInstance();long t=elapsed();int w=g.guiWidth(),h=g.guiHeight(),cx=w/2;
        if(lyricMarkers!=null){lyricRecordingHud(g,t);return;}
        if(lyricPreview){lyricPreviewHud(g,t);return;}
        // The first render after a note crosses its hit line updates MISS immediately.
        // Watch catches up at exact note times in tickWatch; never advance it out of order.
        if(t>=0&&finishedAt==0&&!watching&&!recording&&!calibrating&&!paused())game.tick(chartTime(t));
        if(effectiveImmersive()&&mc.gui.screen()==null)tunnel(g,w,h,t);else if(mc.gui.screen()==null&&currentTheme()!=RideScenery.MEGAPARTY)RideShop.overlay(g,w,h,t,currentTheme());
        if(finishedAt>0&&finishTheme!=null&&mc.gui.screen()==null){long age=System.currentTimeMillis()-finishedAt;if(RideEndSequence.active(finishTheme.name(),age)){RideEndSequence.drawHud(finishTheme.name(),(x,y,bw,bh,col)->g.fill(x,y,x+bw,y+bh,col),w,h,effectiveImmersive(),age);return;}}
        // The 2D scene is gameplay, not a vanilla HUD; F1 only hides the ride overlays.
        if(mc.gui.hud.isHidden())return;
        PartyRhythmRideCosmetics.hud(g,effectiveImmersive());
        if(t< -3000)g.centeredText(mc.font,Component.literal("STARTING IN "+Math.max(1,(long)Math.ceil(-t/1000.0))),cx,h/2,0xffffd36b);
        else if(t<0)countdownTitle(g,cx,h,t);
        else if((calibrating||recording)&&finishedAt>0){g.centeredText(mc.font,Component.literal(recording?"Recording finished • ENTER saves chart":"Preview finished • ENTER saves settings"),cx,h/2,0xffffd36b);}
        else if(finishedAt>0){RhythmCelebration.hud(g,System.currentTimeMillis()-finishedAt);g.fill(cx-90,h/2-28,cx+90,h/2+45,0xf0181626);g.centeredText(mc.font,Component.literal("RIDE COMPLETE"),cx,h/2-22,0xffffd36b);g.centeredText(mc.font,Component.literal("Score: "+game.score()+"  Best streak: "+game.bestCombo()),cx,h/2-8,WHITE);g.centeredText(mc.font,Component.literal("Accuracy: "+String.format(Locale.ROOT,"%.1f%%",game.accuracy())+"  Misses: "+game.misses()),cx,h/2+6,WHITE);g.centeredText(mc.font,Component.literal("/ride to choose another song"),cx,h/2+23,0xffb7bfd8);}
        else {
            int offset=Math.max(31,Math.min(w/4,85));
            for(int lane=0;lane<2;lane++){
                RhythmEngine.Hit feedback=game.feedback(lane);
                long age=chartTime(t)-game.feedbackAt(lane);
                if(feedback!=null&&age>=0&&age<600){
                    int x=cx+(lane==0?-offset:offset);
                    g.centeredText(mc.font,Component.literal(feedback.label),x,h/3,color(lane));
                }
            }
        }
        if(t>=0&&t<700&&finishedAt==0)countdownTitle(g,cx,h,t);
        if(t>=0)lyricHud(g,t);
        if(aimPunch()&&t>=0&&finishedAt==0&&mc.gui.screen()==null){int cy=h/2;var target=aimedTarget(chartTime(t));int c=target==null?WHITE:color(target.note().lane());rect(g,cx-9,cy-1,5,2,c);rect(g,cx+5,cy-1,5,2,c);rect(g,cx-1,cy-9,2,5,c);rect(g,cx-1,cy+5,2,5,c);}
        if(t>=0)subtitleHud(g,t);
        if(t>=0)timingGuide(g,t);
        if(!session.isBlank()){int y=38;var rows=new ArrayList<>(SCORES.entrySet());rows.sort((a,b)->Integer.compare(b.getValue().score(),a.getValue().score()));for(var row:rows.stream().limit(5).toList()){String n=PartyRideInvites.inMatch(session)?PartyRideInvites.peerName(row.getKey()):PartyGamesRelayClient.players().stream().filter(p->p.id().equals(row.getKey())).map(p->p.name()).findFirst().orElse("Rider");g.text(mc.font,Component.literal(mc.font.plainSubstrByWidth(n+" "+row.getValue().score(),w/3)),4,y,WHITE);y+=11;}}
        g.centeredText(mc.font,Component.literal(watching?"WATCH ONLY • /ride stop TO RETURN":recording?"CLICK LEFT OR RIGHT ON THE BEAT • ENTER SAVE":calibrating?"←/→ delay • ↑/↓ speed • R reset • ENTER save":aimPunch()?(aimVariant()==RideAimPunch.Variant.RINGS?"AIM • LEFT CLICK AS THE RING CLOSES":aimVariant()==RideAimPunch.Variant.GROWING?"AIM • LEFT CLICK AS TARGET REACHES FULL SIZE":"AIM AT EITHER COLOR • LEFT CLICK ON THE BEAT"):"LEFT CLICK • LEFT    HIT ON WHITE RING    RIGHT CLICK • RIGHT"),cx,h-10,WHITE);
        statusHud(g,t);
    }
    /** Real world mode: geometry is camera-relative via the existing render stack. */
    public static void render(LevelRenderContext context,PoseStack stack){
        if(lyricOnly())return;loadTheme();
        Arena a=game!=null&&!effectiveImmersive()?arena:preview?current():null;if(a==null)return;long t=game==null?0:elapsed();
        List<RenderBox> boxes=new ArrayList<>(256),effects=new ArrayList<>(96);List<NativeRideBlock> nativeBlocks=new ArrayList<>();
        RideScenery scenery=currentTheme();var renderLights=lightTimeline.forParty(scenery==RideScenery.MEGAPARTY);double pulse=renderLights.pulse(t);
        double gold=goldRoomStrength(scenery,t);
        long scenicDuration=game==null?180000L:game.chart().durationMs();
        double trackDistance=scenery==RideScenery.DISNEY_CARS?RideCarsRoute.distance(t,scenicDuration):scenery==RideScenery.HILLS?RideRouteVisual.hillDistance(t):RideTrackGeometry.distance(t);
        int[] centerGround={0xff454954};boolean[] centerSeen={false};
        RideScenery3D.Boxes rawScenicSink=new RideScenery3D.Boxes(){public void add(float x,float y,float z,float w,float h,float d,int color){((color>>>24)==255?boxes:effects).add(new RenderBox(x,y,z,w,h,d,color));}public void floor(float x,float y,float z,float w,float h,float d,int color){if(!centerSeen[0]&&x<=-1.24f&&x+w>=1.24f&&z<=0&&z+d>=0&&y+h>=-2.2f&&y+h<=-1.55f&&(color>>>24)==255){centerGround[0]=color;centerSeen[0]=true;}add(x,y,z,w,h,d,color);}};
        RideScenery3D.Boxes goldRoomSink=gold<=0?rawScenicSink:new RideScenery3D.Boxes(){public void add(float x,float y,float z,float w,float h,float d,int color){rawScenicSink.add(x,y,z,w,h,d,RideMineGoldCue.tint(color,gold));}public void floor(float x,float y,float z,float w,float h,float d,int color){rawScenicSink.floor(x,y,z,w,h,d,RideMineGoldCue.tint(color,gold));}};
        RideScenery3D.Boxes scenicSink=RideSurfaceFlow.decorate3D(scenery,goldRoomSink,trackDistance);
        boolean boat=scenery==RideScenery.DISNEY_PIRATES,film=scenery.collectionOnly()||scenery==RideScenery.DEADPOOL;
        if(RideAdventureRoutes.supports(scenery.name()))RideAdventureRoutes.draw3D(scenery.name(),scenicSink,(id,x,y,z)->nativeBlocks.add(new NativeRideBlock(id,x,y,z)),t,scenicDuration);
        else if(game!=null&&scenery==RideScenery.DISNEY_AVENGERS&&game.chart().id().equals("bs_592"))RideInfinityWarRoute.draw3D(scenicSink,t,scenicDuration,true,pulse);
        else RideScenery3D.draw(scenery,scenicSink,t,pulse,scenicDuration);
        if(gold>0)RideAuthoredLights.draw3D(goldRoomSink,t,renderLights);
        else RideAuthoredLights.draw3D(rawScenicSink,t,renderLights);
        if(game!=null&&finishedAt>0&&finishTheme!=null)RideEndSequence.draw3D(finishTheme.name(),rawScenicSink::add,System.currentTimeMillis()-finishedAt);
        if(!boat&&scenery!=RideScenery.MEGAPARTY&&scenery!=RideScenery.ROOMS)RideTrackGeometry.floor((x,y,z,w,h,d,c)->boxes.add(new RenderBox(x,y,z,w,h,d,c)),shortTrack,trackDistance,true,scenery==RideScenery.DISNEY_STITCH?RideStitchRoute.trackGroundColor(t,scenicDuration):centerGround[0]);
        // A virtual, stationary cart surrounds the player's actual viewpoint. Rail scenery
        // travels underneath it, while a tiny chassis vibration suggests movement.
        if(game!=null&&boat){
            float bob=(float)(Math.sin(Math.max(0,t)/630.0)*.035);
            int wood=0xff70432a,edge=0xffbc925f,deck=0xff9f7447;
            boxes.add(new RenderBox(-.97f,-1.59f+bob,-.90f,1.94f,.19f,2.75f,wood));
            for(int plank=0;plank<9;plank++)boxes.add(new RenderBox(-.88f,-1.38f+bob,-.82f+plank*.275f,1.76f,.035f,.25f,deck));
            for(float x:new float[]{-1.02f,.88f}){boxes.add(new RenderBox(x,-1.48f+bob,-.90f,.14f,.46f,2.54f,wood));boxes.add(new RenderBox(x-.025f,-1.02f+bob,-.92f,.19f,.08f,2.59f,edge));}
            for(int row=0;row<4;row++){float width=1.75f-row*.36f;boxes.add(new RenderBox(-width*.5f,-1.48f+bob,1.56f+row*.22f,width,.32f,.22f,wood));boxes.add(new RenderBox(-width*.5f,-1.16f+bob,1.56f+row*.22f,width,.08f,.22f,edge));}
            boxes.add(new RenderBox(-.9f,-1.36f+bob,-.70f,1.8f,.12f,.31f,edge));
        }else if(game!=null){
            float bob=(float)(Math.sin(Math.max(0,t)/77.0)*.018);
            int iron=0xff777e8b,trim=0xffafb8c3,interior=0xff424953;
            boxes.add(new RenderBox(-.85f,-1.65f+bob,-.80f,1.70f,.16f,1.94f,interior));
            for(float x:new float[]{-.88f,.72f}){
                boxes.add(new RenderBox(x,-1.49f+bob,-.80f,.16f,.60f,1.94f,iron));
                boxes.add(new RenderBox(x-.025f,-.89f+bob,-.82f,.21f,.075f,1.98f,trim));
            }
            for(float z:new float[]{-.86f,1.06f}){
                boxes.add(new RenderBox(-.88f,-1.49f+bob,z,1.76f,.60f,.14f,iron));
                boxes.add(new RenderBox(-.90f,-.89f+bob,z-.025f,1.80f,.075f,.19f,trim));
            }
            for(float x:new float[]{-.74f,.55f})for(float z:new float[]{-.50f,.65f})
                boxes.add(new RenderBox(x,-1.74f+bob,z,.19f,.17f,.18f,0xff343741));
        }
        if(!boat)RideTrackGeometry.track((x,y,z,w,h,d,c)->boxes.add(new RenderBox(x,y,z,w,h,d,c)),shortTrack,trackDistance);
        else for(int i=0;i<18;i++){float z=1.2f+i*1.6f-(float)(Math.max(0,t)%420/420d*1.6),x=1.11f+z*.045f;for(int side:new int[]{-1,1})effects.add(new RenderBox(side*x-.18f,-1.675f,z,.36f,.015f,.45f,0x9966c3d5));}
        if(!aimPunch())for(int lane=0;lane<2;lane++){float x=RideNoteVisual.center(lane)-RideNoteVisual.CLASSIC_SIZE*.5f;int col=color(lane);int frame=game!=null&&RideNoteVisual.beatCue(game.visible(chartTime(t),lead()),lane,chartTime(t))?WHITE:col;boxes.add(new RenderBox(x,-1.35f,HIT_PLANE-.425f,RideNoteVisual.CLASSIC_SIZE,.08f,.85f,col));
            // The thin frame is centered at the exact judgement plane. The cube passes THROUGH it on the correct beat.
            float l=x-.07f,b=RideNoteVisual.CLASSIC_Y-RideNoteVisual.CLASSIC_SIZE*.5f-.07f,z=HIT_PLANE-.035f,w=RideNoteVisual.CLASSIC_SIZE+.14f,h=w,th=.025f;
            boxes.add(new RenderBox(l,b,z,w,th,.07f,frame));boxes.add(new RenderBox(l,b+h-th,z,w,th,.07f,frame));
            boxes.add(new RenderBox(l,b,z,th,h,.07f,frame));boxes.add(new RenderBox(l+w-th,b,z,th,h,.07f,frame));}
        if(game!=null){long noteTime=chartTime(t);float travel=Math.max(1f,Math.min(28f,endGlowZ-HIT_PLANE-.35f));
            float cubeDepth=RideNoteVisual.CLASSIC_SIZE; // visual cube only; judgement windows unchanged
            var visible=recording?List.<RhythmEngine.Visible>of():aimPunch()?aimNotes(noteTime):game.visible(noteTime,lead());long[] nearest=RideNoteVisual.nearest(visible,noteTime,game.window());
            if(aimPunch()){
                for(var n:visible){
                    double lit=RideNoteVisual.intensity(n.ms(),noteTime,lead(),game.window(),n.lane()<2&&nearest[n.lane()]==n.ms());
                    var variant=aimVariant();var target=RideAimPunch.target(n,noteTime,aimLead(),travel,HIT_PLANE,game.perfectWindow(),variant);
                    var p=target.center();float size=target.size(),depth=size; // moving and rings stay full-size; grow matches ray bounds
                    float x=(float)p.x()-size*.5f,y=(float)p.y()-size*.5f,z=(float)p.z()-depth*.5f;int col=RideNoteVisual.tint(noteColor(n.lane(),n.ms()),lit);
                    if(RideShop.bubbleBlocks())RideBubbleTargets.draw3D((a0,b0,c0,w0,h0,d0,col0)->effects.add(new RenderBox(a0,b0,c0,w0,h0,d0,col0)),x,y,z,size,size,depth,col);else if(RideCreativeTargets.supports(RideShop.blockStyle()))RideCreativeTargets.draw3D((a0,b0,c0,w0,h0,d0,col0)->boxes.add(new RenderBox(a0,b0,c0,w0,h0,d0,col0)),RideShop.blockStyle(),x,y,z,size,size,depth,col);else if(scenery==RideScenery.FRUITNINJA)RidePremiumTargets.draw3D((a0,b0,c0,w0,h0,d0,col0)->boxes.add(new RenderBox(a0,b0,c0,w0,h0,d0,RideNoteVisual.tint(col0,lit))),x,y,z,size,size,depth,RidePremiumTargets.fruit(n.ms(),n.lane()));
                    else boxes.add(new RenderBox(x,y,z,size,size,depth,col));
                    if(variant!=RideAimPunch.Variant.GROWING&&!RideShop.bubbleBlocks()&&!RideCreativeTargets.supports(RideShop.blockStyle())){
                    int edge=paired(n.ms())?col:RideNoteVisual.beatCue(n.ms(),noteTime)?WHITE:scenery==RideScenery.FRUITNINJA?col:RideNoteVisual.tint(0xff25314e,lit);
                    float rim=.035f,front=z-.005f;
                    boxes.add(new RenderBox(x,y,front,size,rim,.012f,edge));boxes.add(new RenderBox(x,y+size-rim,front,size,rim,.012f,edge));
                    boxes.add(new RenderBox(x,y,front,rim,size,.012f,(paired(n.ms())||scenery==RideScenery.FRUITNINJA)?col:edge));boxes.add(new RenderBox(x+size-rim,y,front,rim,size,.012f,(paired(n.ms())||scenery==RideScenery.FRUITNINJA)?col:edge));
                    }
                    if(variant==RideAimPunch.Variant.MOVING&&Math.abs(n.ms()-noteTime)<=game.window()){
                        int frame=RideNoteVisual.beatCue(n.ms(),noteTime)?WHITE:col;
                        float q=RideAimPunch.SIZE*.5f+.10f,th=.025f,zz=HIT_PLANE-.035f,b=(float)p.y()-q,l=(float)p.x()-q,w=q*2;
                        boxes.add(new RenderBox(l,b,zz,w,th,.07f,frame));boxes.add(new RenderBox(l,b+w-th,zz,w,th,.07f,frame));
                        boxes.add(new RenderBox(l,b,zz,th,w,.07f,frame));boxes.add(new RenderBox(l+w-th,b,zz,th,w,.07f,frame));
                    }
                    if(variant==RideAimPunch.Variant.RINGS){
                        int ringColor=RideNoteVisual.beatCue(n.ms(),noteTime)?WHITE:noteColor(n.lane(),n.ms());
                        RideAimPunch.approachRing((rx,ry,rz,rw,rh,rd,c)->boxes.add(new RenderBox(rx,ry,rz,rw,rh,rd,c)),p,n.ms(),noteTime,aimLead(),ringColor);
                    }else if(variant==RideAimPunch.Variant.GROWING){
                        int frame=n.ms()-noteTime>=0&&n.ms()-noteTime<=game.perfectWindow()?WHITE:0xff09090c;
                        float q=size*.5f+.025f,th=.018f,zz=z-.010f,b=(float)p.y()-q,l=(float)p.x()-q,ww=q*2;
                        boxes.add(new RenderBox(l,b,zz,ww,th,.018f,frame));boxes.add(new RenderBox(l,b+ww-th,zz,ww,th,.018f,frame));
                        boxes.add(new RenderBox(l,b,zz,th,ww,.018f,frame));boxes.add(new RenderBox(l+ww-th,b,zz,th,ww,.018f,frame));
                    }
                }
            }else for(var n:visible){
                float z=RideAimPunch.frontZ(n.ms(),noteTime,lead(),travel,HIT_PLANE),size=RideNoteVisual.CLASSIC_SIZE;
                float x=RideNoteVisual.center(n.lane())-size*.5f,y=RideNoteVisual.CLASSIC_Y-size*.5f;
                double lit=RideNoteVisual.intensity(n.ms(),noteTime,lead(),game.window(),n.lane()<2&&nearest[n.lane()]==n.ms());
                int col=RideNoteVisual.tint(noteColor(n.lane(),n.ms()),lit);
                if(RideShop.bubbleBlocks())RideBubbleTargets.draw3D((a0,b0,c0,w0,h0,d0,col0)->effects.add(new RenderBox(a0,b0,c0,w0,h0,d0,col0)),x,y,z,size,size,cubeDepth,col);else if(RideCreativeTargets.supports(RideShop.blockStyle()))RideCreativeTargets.draw3D((a0,b0,c0,w0,h0,d0,col0)->boxes.add(new RenderBox(a0,b0,c0,w0,h0,d0,col0)),RideShop.blockStyle(),x,y,z,size,size,cubeDepth,col);else if(scenery==RideScenery.FRUITNINJA)RidePremiumTargets.draw3D((a0,b0,c0,w0,h0,d0,col0)->boxes.add(new RenderBox(a0,b0,c0,w0,h0,d0,RideNoteVisual.tint(col0,lit))),x,y,z,size,size,cubeDepth,RidePremiumTargets.fruit(n.ms(),n.lane()));else boxes.add(new RenderBox(x,y,z,size,size,cubeDepth,col));
                if(!RideShop.bubbleBlocks()&&!RideCreativeTargets.supports(RideShop.blockStyle())){
                float rim=.032f,front=z-.005f;int fruitRim=(paired(n.ms())||scenery==RideScenery.FRUITNINJA)?col:RideNoteVisual.tint(0xff303044,lit);boxes.add(new RenderBox(x,y,front,size,rim,.008f,fruitRim));
                boxes.add(new RenderBox(x,y+size-rim,front,size,rim,.008f,(paired(n.ms())||scenery==RideScenery.FRUITNINJA)?col:RideNoteVisual.tint(0xffe6edff,lit)));
                boxes.add(new RenderBox(x,y,front,rim,size,.008f,(paired(n.ms())||scenery==RideScenery.FRUITNINJA)?col:RideNoteVisual.tint(0xffb9c8ec,lit)));boxes.add(new RenderBox(x+size-rim,y,front,rim,size,.008f,(paired(n.ms())||scenery==RideScenery.FRUITNINJA)?col:RideNoteVisual.tint(0xffb9c8ec,lit)));}
            }
            for(Burst b:BURSTS){long age=t-b.at();if(age<0||age>400)continue;float x=b.target()==null?RideNoteVisual.center(b.side()):(float)b.target().x(),by=b.target()==null?RideNoteVisual.CLASSIC_Y:(float)b.target().y(),bz=b.target()==null?2.35f:(float)b.target().z();int c=b.hit()?color(b.side()):0xff77727e;for(int i=0;i<8;i++){double angle=i*Math.PI/4;float r=.15f+age*.0016f;boxes.add(new RenderBox(x+(float)Math.cos(angle)*r,by+(float)Math.sin(angle)*r,bz,.09f,.09f,.09f,c));}}
        }
        if(game!=null&&finishedAt==0&&styledHits())RideHitPresentation.draw3D((x,y,z,w,h,d,c)->boxes.add(new RenderBox(x,y,z,w,h,d,c)),visualHitStyle(),recentStrike(0,t),recentStrike(1,t),RideShop.saberColor(0),RideShop.saberColor(1),PartyRhythmRideCosmetics.hasPresentationModel(0),PartyRhythmRideCosmetics.hasPresentationModel(1));
        // Fullbright, translucent light and streaks, independent from hit/miss particles.
        if(game!=null){
            int sparkBudget=scenery==RideScenery.MEGAPARTY?16:RhythmRideEffects.MAX_SPARKS,sparksDrawn=0;
            if(finishedAt==0&&!film)for(var s:RhythmRideEffects.sparks(t,31f)){
                if(sparksDrawn++>=sparkBudget)break;
                if((s.color()>>>24)>0)effects.add(new RenderBox(s.x()-s.size()*.5f,s.y(),s.z(),s.size(),s.size(),s.length(),s.color()));
            }
            {double endPulse=endMarkerPulse(t);float glowSize=Math.max(.50f,Math.min(1.35f,endGlowZ*.085f));
            for(int layer=0;layer<3;layer++){
                float radius=(float)(glowSize*(1.55-layer*.43)*(1+.18*endPulse)),cy=.58f;
                effects.add(new RenderBox(-radius,cy-radius,endGlowZ-layer*.035f,radius*2,radius*2,.018f,(renderLights.authored()?RhythmRideEffects.farLight(endPulse,layer,renderLights.tint(t)):RhythmRideEffects.farLight(endPulse,layer))));
            }
            float core=(float)(glowSize*(.31+.10*endPulse));
            int bright=(int)(210+45*endPulse);
            boxes.add(new RenderBox(-core,.58f-core,endGlowZ-.115f,core*2,core*2,.025f,0xff000000|bright<<16|0x00ffff));}
        }
        // Classic's distant rail and visual note positions share the same
        // continuous bend. Near the hit plane both offsets are exactly zero.
        // Aim Punch keeps all target geometry straight so hit rays stay exact.
        boolean curved=!aimPunch()&&(scenery==RideScenery.DISNEY_CARS||scenery==RideScenery.HILLS||scenery==RideScenery.CORNERS);
        stack.pushPose();stack.translate(a.x(),a.y(),a.z());stack.mulPose(Axis.YP.rotationDegrees(-a.yaw()));
        context.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entitySolid(Identifier.fromNamespaceAndPath("minecraft","textures/block/white_wool.png")),(pose,out)->{for(RenderBox b:boxes)if(curved)routeBox(out,pose,b,t,scenery);else box(out,pose,b);});
        if(!effects.isEmpty())context.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entityTranslucent(Identifier.fromNamespaceAndPath("minecraft","textures/block/white_wool.png")),(pose,out)->{for(RenderBox b:effects)if(curved)routeBox(out,pose,b,t,scenery);else box(out,pose,b);});
        if(!nativeBlocks.isEmpty()){var renderer=RideBlockRenderer.frame(context,stack);for(var nativeBlock:nativeBlocks)renderer.block(nativeBlock.id(),nativeBlock.x(),nativeBlock.y(),nativeBlock.z());}
        if(game!=null&&finishedAt==0)RidePassingProps.render3D(context,stack,game.chart().id(),t,scenicDuration,scenery,curved);
        stack.popPose();
    }
    /** Bend each depth slice of long floor/wall/rail boxes; internal cross-section
     * faces are omitted, keeping the number of submitted quads bounded. */
    private static void routeBox(VertexConsumer out,PoseStack.Pose pose,RenderBox b,long t,RideScenery scenery){
        boolean hills=scenery==RideScenery.HILLS;
        if(b.z()+b.d()<=(hills?RideRouteVisual.HILL_STRAIGHT_UNTIL:RideRouteVisual.STRAIGHT_UNTIL)){box(out,pose,b);return;}
        int segments=hills?RideRouteVisual.hillSegments(b.z(),b.d()):RideRouteVisual.segments(b.d()),c=b.color();float width=b.w(),height=b.h();
        for(int n=0;n<segments;n++){
            float z=hills?RideRouteVisual.hillCut(b.z(),b.d(),n,segments):b.z()+b.d()*n/segments,Z=hills?RideRouteVisual.hillCut(b.z(),b.d(),n+1,segments):b.z()+b.d()*(n+1)/segments;
            float x=b.x()+(scenery==RideScenery.HILLS?0:RideRouteVisual.x(z,t)),y=b.y()+(scenery==RideScenery.CORNERS?0:hills?RideRouteVisual.hillY(z,t):RideRouteVisual.y(z,t)),X=x+width,Y=y+height;
            float fx=b.x()+(scenery==RideScenery.HILLS?0:RideRouteVisual.x(Z,t)),fy=b.y()+(scenery==RideScenery.CORNERS?0:hills?RideRouteVisual.hillY(Z,t):RideRouteVisual.y(Z,t)),FX=fx+width,FY=fy+height;
            if(n==segments-1)face(out,pose,fx,fy,Z,FX,fy,Z,FX,FY,Z,fx,FY,Z,0,0,1,c);
            if(n==0)face(out,pose,X,y,z,x,y,z,x,Y,z,X,Y,z,0,0,-1,c);
            face(out,pose,x,y,z,fx,fy,Z,fx,FY,Z,x,Y,z,-1,0,0,c);
            face(out,pose,FX,fy,Z,X,y,z,X,Y,z,FX,FY,Z,1,0,0,c);
            face(out,pose,fx,FY,Z,FX,FY,Z,X,Y,z,x,Y,z,0,1,0,c);
            face(out,pose,x,y,z,X,y,z,FX,fy,Z,fx,fy,Z,0,-1,0,c);
        }
    }
    private static void box(VertexConsumer out,PoseStack.Pose pose,RenderBox b){
        float x=b.x(),y=b.y(),z=b.z(),X=x+b.w(),Y=y+b.h(),Z=z+b.d();int c=b.color();
        face(out,pose,x,y,Z,X,y,Z,X,Y,Z,x,Y,Z,0,0,1,c);face(out,pose,X,y,z,x,y,z,x,Y,z,X,Y,z,0,0,-1,c);
        face(out,pose,x,y,z,x,y,Z,x,Y,Z,x,Y,z,-1,0,0,c);face(out,pose,X,y,Z,X,y,z,X,Y,z,X,Y,Z,1,0,0,c);
        face(out,pose,x,Y,Z,X,Y,Z,X,Y,z,x,Y,z,0,1,0,c);face(out,pose,x,y,z,X,y,z,X,y,Z,x,y,Z,0,-1,0,c);
    }
    private static void face(VertexConsumer o,PoseStack.Pose p,float x,float y,float z,float a,float b,float c,float d,float e,float f,float g,float h,float i,float nx,float ny,float nz,int color){
        vertex(o,p,x,y,z,0,1,nx,ny,nz,color);vertex(o,p,a,b,c,1,1,nx,ny,nz,color);vertex(o,p,d,e,f,1,0,nx,ny,nz,color);vertex(o,p,g,h,i,0,0,nx,ny,nz,color);
    }
    private static void vertex(VertexConsumer o,PoseStack.Pose p,float x,float y,float z,float u,float v,float nx,float ny,float nz,int color){
        o.addVertex(p,x,y,z).setColor(color).setUv(u,v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(p,nx,ny,nz);
    }
}
