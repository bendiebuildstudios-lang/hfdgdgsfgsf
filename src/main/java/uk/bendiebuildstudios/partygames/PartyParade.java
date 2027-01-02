package uk.bendiebuildstudios.partygames;

import com.google.gson.*;
import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.math.Axis;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.ClientAsset;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;

/** A local-only procession along a saved Main Street route. Neither props nor cast enter the server world. */
public final class PartyParade {
    private PartyParade(){}
    private static final String EVENT="parade_view";
    private static final int FULL_BRIGHT=15728880;
    private static final double SHIP_OFFSET=16,PAIR_OFFSET=176,FINALE_OFFSET=ParadeTimeline.FINALE_OFFSET,MYSTERY_OFFSET=ParadeTimeline.MYSTERY_OFFSET;
    private static final Identifier CANVAS=Identifier.fromNamespaceAndPath("minecraft","textures/block/white_wool.png");
    private static final Path SAVE=FabricLoader.getInstance().getConfigDir().resolve("party-parades.json");
    private static final Map<String,Route> ROUTES=new LinkedHashMap<>();
    private static final Map<String,String> LOCAL_SKINS=new LinkedHashMap<>();
    private static final Map<String,PlayerSkin> SKIN_CACHE=new java.util.concurrent.ConcurrentHashMap<>();
    private static final Set<String> SKIN_PENDING=java.util.concurrent.ConcurrentHashMap.newKeySet();
    private static final Map<String,Long> SKIN_RETRY=new java.util.concurrent.ConcurrentHashMap<>();
    private static final java.net.http.HttpClient SKIN_HTTP=java.net.http.HttpClient.newBuilder().connectTimeout(java.time.Duration.ofSeconds(8)).build();
    private static final Set<String> SKIN_SLOTS=Set.of("hook","jack_sparrow","mickey","walt","buzz","woody","marcher_a","marcher_b","marcher_c","princess_blue","princess_gold","princess_rose","princess_green","mirabel","isabela","ralph","vanellope","judy","nick","jessie","bo_peep","mr_incredible","elastigirl","peter_pan","pinocchio","jack_skellington","joy","sadness","thor","black_panther","loki","doctor_strange","scarlet_witch","miguel","merida","linguini","ellie","barley","hulk","ironman","starlord","rocket","stitch","deadpool","alien","surprise","walle","cars","tech1","tech2","tech3");
    static List<String> wardrobeRoles(){return SKIN_SLOTS.stream().sorted().toList();}
    private static final Set<String> RETIRED=new LinkedHashSet<>();
    private static final Map<String,PartySkinPlayer> MODELS=new LinkedHashMap<>();
    private static boolean loaded;
    private static String selected="",recording="",preview="",session="",owner="",ignored="";
    private static Object recordWorld,previewWorld,playingWorld,modelWorld;
    private static Route show;
    private static boolean storyMode;
    private static StoryParadeTimeline storyTimeline;
    private static ParadeTimeline.Path timeline;
    private static long startAt,seq,lastSequence,recordStarted;
    private static boolean shared,remote,soundStarted,recordingExit,viewerOptedIn;
    private static final Set<String> WARPED_SESSIONS=new LinkedHashSet<>();
    private static long warpGraceUntil;
    private static double mainLength,showSpeed,spacingExtra;
    private static long drainMs=-1;
    private static ParadeTimeline.Path mainPath;
    private static int recordTicks,publishTicks,audioTicks;
    private static final ParadeGuestInteraction GUESTS=new ParadeGuestInteraction();
    private static Map<String,ParadeGuestInteraction.Pose> guestPoses=Map.of();
    private static boolean guestUseHeld;
    private static long guestClickUntil;
    private static void resetGreetings(){GUESTS.reset();guestPoses=Map.of();guestUseHeld=false;guestClickUntil=0;ParadeGuestWave.clear();}
    private static final Map<String,MovingCue> CUES=new HashMap<>();
    private static final Map<String,OneShotCue> ONE_SHOTS=new HashMap<>();
    private static final Set<String> PLAYED_CUES=new HashSet<>();
    private static final String BUZZ_MUSIC="events/parade_buzz_music",WOODY_MUSIC="events/parade_woody_music",NEMO_MUSIC="events/parade_nemo";
    private static long nextNemoAttempt;
    private static boolean buzzMusicAvailable,woodyMusicAvailable;
    private static volatile ParadeAudioMix.Mix floatMix=ParadeAudioMix.mix(new double[0],1,false);
    // Each moving group has a separately replaceable sound slot. When a
    // custom slot is absent it uses one of the bundled original theme loops.
    private static final String[] CUE_FALLBACK={"events/parade_fun","events/parade_ship","events/parade_heroes","events/parade_fun","events/parade_space","events/parade_heroes","events/parade_space","events/parade_fun","events/parade_space","events/parade_fun","events/parade_finale","events/parade_finale","events/parade_fun","events/parade_finale","events/parade_heroes"};
    private static final double[] CUE_OFFSETS={0,SHIP_OFFSET,32,48,64,72,82,98,112,PAIR_OFFSET,FINALE_OFFSET,MYSTERY_OFFSET,128,144,160};

    private record Route(String name,String dimension,List<ParadeTimeline.Point> points,String warp,ParadeTimeline.Point warpPoint,boolean audio,List<ParadeTimeline.Point> exit,boolean loop,int durationSeconds){}
    private record Actor(String key,String role,ParadeTimeline.Pose pose,float bodyYaw,float pitch,float swing,String hat){}
    static String worldKey(){var c=Minecraft.getInstance();return c.level==null?"":c.level.dimension().toString();}
    private static boolean sameWorld(Route r){return r!=null&&!worldKey().isEmpty()&&worldKey().equals(r.dimension());}
    private static ParadeTimeline.Point here(){
        var p=Minecraft.getInstance().player;
        if(p==null)throw new IllegalStateException("Join the street first.");
        return new ParadeTimeline.Point(p.getX(),p.getY(),p.getZ());
    }
    private static boolean validName(String name){return name!=null&&name.matches("[A-Za-z0-9_-]{1,32}");}
    private static boolean validWarp(String name){return name!=null&&(name.isBlank()||name.matches("[A-Za-z0-9_-]{1,48}"));}
    private static int say(FabricClientCommandSource s,String text,boolean ok){
        s.sendFeedback(Component.literal((ok?"§a":"§e")+text));return ok?1:0;
    }
    private static void notice(String text){var p=Minecraft.getInstance().player;if(p!=null)p.sendSystemMessage(Component.literal("§e[Parade] "+text));}
    private static JsonArray point(ParadeTimeline.Point p){var a=new JsonArray();a.add(p.x());a.add(p.y());a.add(p.z());return a;}
    private static ParadeTimeline.Point point(JsonElement e){
        var a=e.getAsJsonArray();if(a.size()!=3)throw new IllegalArgumentException("Invalid point");
        return new ParadeTimeline.Point(a.get(0).getAsDouble(),a.get(1).getAsDouble(),a.get(2).getAsDouble());
    }
    private static JsonObject json(Route r){
        var j=new JsonObject();j.addProperty("name",r.name());j.addProperty("dimension",r.dimension());
        j.addProperty("warp",r.warp());j.addProperty("audio",r.audio());if(r.warpPoint()!=null)j.add("warpPoint",point(r.warpPoint()));
        var a=new JsonArray();for(var p:r.points())a.add(point(p));j.add("points",a);var exit=new JsonArray();for(var p:r.exit())exit.add(point(p));j.add("exit",exit);j.addProperty("loop",r.loop());j.addProperty("duration",r.durationSeconds());return j;
    }
    private static Route route(JsonObject j){
        String name=j.get("name").getAsString(),dimension=j.get("dimension").getAsString();
        String warp=j.has("warp")?j.get("warp").getAsString():"";
        if(!validName(name)||dimension.isBlank()||dimension.length()>160||!validWarp(warp))throw new IllegalArgumentException("Invalid route");
        var a=j.getAsJsonArray("points");if(a.size()<1||a.size()>ParadeTimeline.MAX_POINTS)throw new IllegalArgumentException("Invalid route point count");
        List<ParadeTimeline.Point> points=new ArrayList<>();for(var e:a)points.add(point(e));
        if(points.size()>1)new ParadeTimeline.Path(points);
        List<ParadeTimeline.Point> exit=new ArrayList<>();if(j.has("exit"))for(var e:j.getAsJsonArray("exit")){if(exit.size()>=ParadeTimeline.MAX_POINTS)throw new IllegalArgumentException("Too many exit points");exit.add(point(e));}
        boolean loop=j.has("loop")&&j.get("loop").getAsBoolean();
        var result=new Route(name,dimension,List.copyOf(points),warp,j.has("warpPoint")?point(j.get("warpPoint")):null,!j.has("audio")||j.get("audio").getAsBoolean(),List.copyOf(exit),loop,j.has("duration")?Math.max(180,Math.min(1200,j.get("duration").getAsInt())):600);
        if(!exit.isEmpty())new ParadeTimeline.Path(combined(result));return result;
    }
    private static void load(){
        if(loaded)return;loaded=true;
        try{if(Files.exists(SAVE)){
            var j=JsonParser.parseString(Files.readString(SAVE)).getAsJsonObject();
            selected=j.has("selected")?j.get("selected").getAsString():"";
            if(j.has("skins"))for(var e:j.getAsJsonObject("skins").entrySet())if(SKIN_SLOTS.contains(e.getKey())&&validUrl(e.getValue().getAsString()))LOCAL_SKINS.put(e.getKey(),e.getValue().getAsString());
            for(var e:j.getAsJsonArray("routes")){if(ROUTES.size()>=64)break;try{var r=route(e.getAsJsonObject());ROUTES.put(r.name(),r);}catch(RuntimeException ignored){}}
        }}catch(Exception ignored){}
    }
    private static void save(){
        try{var j=new JsonObject();j.addProperty("selected",selected);var a=new JsonArray();ROUTES.values().forEach(r->a.add(json(r)));j.add("routes",a);
            var skins=new JsonObject();LOCAL_SKINS.forEach(skins::addProperty);j.add("skins",skins);
            Files.createDirectories(SAVE.getParent());Files.writeString(SAVE,j.toString());
        }catch(Exception e){throw new IllegalStateException("Could not save parade route.",e);}
    }
    private static List<String> names(){load();return List.copyOf(ROUTES.keySet());}
    private static Route named(String name){load();return ROUTES.get(name==null||name.isBlank()?selected:name);}
    private static void select(Route r){selected=r.name();}
    private static Route withPoints(Route r,List<ParadeTimeline.Point> points){return new Route(r.name(),r.dimension(),List.copyOf(points),r.warp(),r.warpPoint(),r.audio(),List.of(),false,r.durationSeconds());}
    private static Route withExit(Route r,List<ParadeTimeline.Point> exit){return new Route(r.name(),r.dimension(),r.points(),r.warp(),r.warpPoint(),r.audio(),List.copyOf(exit),r.loop(),r.durationSeconds());}
    private static List<ParadeTimeline.Point> mainPoints(Route r){
        if(!r.loop())return r.points();
        var all=new ArrayList<>(r.points());ParadeTimeline.Point first=all.get(0),last=all.get(all.size()-1);
        if(all.size()<3||first.distance(last)>1.5)throw new IllegalArgumentException("Loop requires a closed route");
        if(first.distance(last)>=.15&&Math.hypot(first.x()-last.x(),first.z()-last.z())>=.08)all.add(first);
        return all;
    }
    private static List<ParadeTimeline.Point> combined(Route r){
        var all=new ArrayList<>(mainPoints(r));
        for(var p:r.exit())if(all.get(all.size()-1).distance(p)>=.15)all.add(p);
        if(all.size()>ParadeTimeline.MAX_POINTS)throw new IllegalArgumentException("Main and exit routes may contain at most 256 points");
        return all;
    }
    private static boolean editing(){return !recording.isBlank();}
    private static boolean busy(){return show!=null||editing();}
    private static int create(String name,FabricClientCommandSource s){
        load();if(busy()||!validName(name)||ROUTES.containsKey(name)||ROUTES.size()>=64||worldKey().isBlank())return say(s,"Choose a new parade route name while stopped.",false);
        try{var r=new Route(name,worldKey(),List.of(here()),"",null,true,List.of(),false,600);ROUTES.put(name,r);select(r);save();return say(s,"Created "+name+". Walk with /amap parade record, or mark pos1 and pos2.",true);}
        catch(RuntimeException e){return say(s,e.getMessage()==null?"Could not create route.":e.getMessage(),false);}
    }
    private static int use(String name,FabricClientCommandSource s){
        var r=named(name);if(r==null||busy())return say(s,"Choose an existing route while stopped.",false);
        select(r);save();return say(s,"Selected parade "+r.name()+".",true);
    }
    private static boolean append(Route r,ParadeTimeline.Point p,double spacing){return append(r,p,spacing,false);}
    private static boolean append(Route r,ParadeTimeline.Point p,double spacing,boolean exit){
        if(!exit&&!r.exit().isEmpty())throw new IllegalArgumentException("Clear the exit route before extending Main Street.");
        var points=new ArrayList<>(exit?r.exit():r.points());
        var last=points.isEmpty()?r.points().get(r.points().size()-1):points.get(points.size()-1);
        if(last.distance(p)<spacing)return false;
        points.add(p);var next=exit?withExit(r,points):withPoints(r,points);
        new ParadeTimeline.Path(combined(next));ROUTES.put(r.name(),next);return true;
    }
    private static int add(String name,FabricClientCommandSource s){
        var r=named(name);if(!sameWorld(r)||busy())return say(s,"Select a route in this world and stop before adding waypoints.",false);
        try{if(!append(r,here(),.15))return say(s,"Move farther away or use fewer than 256 points.",false);
            select(r);save();return say(s,"Added waypoint "+ROUTES.get(r.name()).points().size()+" to "+r.name()+".",true);
        }catch(RuntimeException e){return say(s,e.getMessage(),false);}
    }
    private static int pos(String name,boolean first,FabricClientCommandSource s){
        var r=named(name);if(!sameWorld(r)||busy())return say(s,"Select a route in this world and stop before setting corners.",false);
        try{
            var p=here();List<ParadeTimeline.Point> points=first?List.of(p):List.of(r.points().get(0),p);
            if(points.size()>1)new ParadeTimeline.Path(points);
            ROUTES.put(r.name(),withPoints(r,points));select(r);save();
            return say(s,first?"Set pos1; old waypoints replaced.":"Set pos2; straight route saved.",true);
        }catch(RuntimeException e){return say(s,e.getMessage(),false);}
    }
    private static int record(String name,FabricClientCommandSource s){return record(name,false,s);}
    private static int record(String name,boolean exit,FabricClientCommandSource s){
        var r=named(name);if(!sameWorld(r)||busy()||exit&&r.points().size()<2)return say(s,"Select a stopped route in this world first.",false);
        if(!exit&&!r.exit().isEmpty())return say(s,"Clear the saved exit before extending Main Street.",false);
        try{var p=here();var last=exit&&!r.exit().isEmpty()?r.exit().get(r.exit().size()-1):r.points().get(r.points().size()-1);
            if(last.distance(p)>5)return say(s,"Stand near the route's last waypoint, or set pos1 to begin a new route.",false);
            if(last.distance(p)>=1.25)append(r,p,1.25,exit);
            select(r);recording=r.name();recordingExit=exit;recordWorld=Minecraft.getInstance().level;recordTicks=0;recordStarted=System.currentTimeMillis();
            preview=r.name();previewWorld=recordWorld;
            return say(s,"Recording "+(exit?"exit":"Main Street")+" for "+r.name()+" every few steps. Walk the route, then /amap parade stop to save.",true);
        }catch(RuntimeException e){return say(s,e.getMessage(),false);}
    }
    private static void recordFinish(){
        if(recording.isBlank())return;
        String name=recording;
        if(recordWorld==Minecraft.getInstance().level&&Minecraft.getInstance().player!=null){
            try{var r=ROUTES.get(name);var p=here();var last=recordingExit&&!r.exit().isEmpty()?r.exit().get(r.exit().size()-1):r.points().get(r.points().size()-1);
                if(last.distance(p)<24&&Math.hypot(last.x()-p.x(),last.z()-p.z())>=.15)append(r,p,.15,recordingExit);
            }catch(RuntimeException ignored){}
        }
        recording="";recordWorld=null;recordingExit=false;
        try{save();notice("Route "+name+" saved ("+ROUTES.get(name).points().size()+" main, "+ROUTES.get(name).exit().size()+" exit waypoints).");}catch(RuntimeException e){notice("Could not save the route; it remains in this session.");}
    }
    private static int preview(String name,FabricClientCommandSource s){
        var r=named(name);if(!sameWorld(r)||show!=null)return say(s,"Choose a route in this world before previewing.",false);
        if(preview.equals(r.name())){preview="";previewWorld=null;return say(s,"Route preview hidden.",true);}
        select(r);preview=r.name();previewWorld=Minecraft.getInstance().level;
        return say(s,"Previewing "+r.name()+" with golden route markers. /amap parade test rehearses the full show locally.",true);
    }
    private static int setWarp(String name,String warp,FabricClientCommandSource s){
        var r=named(name);if(r==null||busy()||!validWarp(warp))return say(s,"Use a valid warp name while the event is stopped.",false);
        ROUTES.put(r.name(),new Route(r.name(),r.dimension(),r.points(),warp,r.warpPoint(),r.audio(),r.exit(),r.loop(),r.durationSeconds()));select(r);save();return say(s,"Saved server warp /warp "+warp+" for "+r.name()+".",true);
    }
    private static int warpPoint(String name,FabricClientCommandSource s){
        var r=named(name);if(!sameWorld(r)||busy())return say(s,"Choose a stopped route in this world first.",false);
        try{ROUTES.put(r.name(),new Route(r.name(),r.dimension(),r.points(),r.warp(),here(),r.audio(),r.exit(),r.loop(),r.durationSeconds()));select(r);save();return say(s,"Saved warp landing marker; preview shows it in cyan.",true);}
        catch(RuntimeException e){return say(s,"Could not capture warp marker.",false);}
    }
    private static int goWarp(String name,FabricClientCommandSource s){
        var r=named(name);var mc=Minecraft.getInstance();
        if(r==null||r.warp().isBlank()||mc.player==null)return say(s,"Set a server warp first with /amap parade setwarp <name> <warp>.",false);
        mc.player.connection.sendCommand("warp "+r.warp());return say(s,"Requested /warp "+r.warp()+".",true);
    }
    private static int audio(String name,boolean yes,FabricClientCommandSource s){
        var r=named(name);if(r==null||busy())return say(s,"Select a stopped route first.",false);
        ROUTES.put(r.name(),new Route(r.name(),r.dimension(),r.points(),r.warp(),r.warpPoint(),yes,r.exit(),r.loop(),r.durationSeconds()));save();
        return say(s,yes?"Optional locally installed soundtrack enabled.":"Silent parade enabled.",true);
    }
    private static int exitAdd(String name,FabricClientCommandSource s){
        var r=named(name);if(!sameWorld(r)||busy()||r.points().size()<2)return say(s,"Select a completed main route while stopped.",false);
        try{if(!append(r,here(),.15,true))return say(s,"Move away from the last exit point.",false);select(r);save();return say(s,"Added exit waypoint "+ROUTES.get(r.name()).exit().size()+".",true);}
        catch(RuntimeException e){return say(s,e.getMessage(),false);}
    }
    private static int exitClear(String name,FabricClientCommandSource s){
        var r=named(name);if(r==null||busy())return say(s,"Select a stopped route first.",false);
        ROUTES.put(r.name(),withExit(r,List.of()));save();return say(s,"Exit route cleared.",true);
    }
    private static int loop(String name,boolean yes,FabricClientCommandSource s){
        var r=named(name);if(r==null||busy())return say(s,"Select a stopped route first.",false);
        if(yes&&(r.points().size()<3||r.points().get(0).distance(r.points().get(r.points().size()-1))>1.5))
            return say(s,"Record a closed walking route ending within 1.5 blocks of pos1 before looping.",false);
        ROUTES.put(r.name(),new Route(r.name(),r.dimension(),r.points(),r.warp(),r.warpPoint(),r.audio(),r.exit(),yes,r.durationSeconds()));
        save();return say(s,yes?"Loop enabled. Add an exit route to gracefully stop after the next lap.":"Single procession enabled.",true);
    }
    private static boolean validUrl(String url){
        if(url==null||url.length()>2048)return false;
        try{var u=java.net.URI.create(url);return "https".equalsIgnoreCase(u.getScheme())&&u.getHost()!=null&&u.getUserInfo()==null;}catch(RuntimeException e){return false;}
    }
    private static int duration(String name,int minutes,FabricClientCommandSource s){
        var r=named(name);if(r==null||busy()||minutes<3||minutes>20)return say(s,"Select a stopped route and a duration from 3 to 20 minutes.",false);
        ROUTES.put(r.name(),new Route(r.name(),r.dimension(),r.points(),r.warp(),r.warpPoint(),r.audio(),r.exit(),r.loop(),minutes*60));save();
        return say(s,"Target "+minutes+" minutes saved; natural walking speed and route clearance are preserved.",true);
    }
    private static int skin(String role,String url,FabricClientCommandSource s){
        load();if(!SKIN_SLOTS.contains(role))return say(s,"Skin slots: "+String.join(", ",SKIN_SLOTS),false);
        if(url.equalsIgnoreCase("default"))LOCAL_SKINS.remove(role);
        else if(validUrl(url))LOCAL_SKINS.put(role,url);
        else return say(s,"Supply a direct HTTPS skin image URL you have permission to use, or default.",false);
        save();MODELS.clear();return say(s,"Saved local costume for "+role+".",true);
    }
    private static String configuredSkin(String role){String override=CharacterWardrobe.skin("parade_"+role);String url=override.isBlank()?LOCAL_SKINS.getOrDefault(role,""):override;
        if(url.isBlank()&&role.equals("jack_sparrow")){String legacy=CharacterWardrobe.skin("parade_hook");url=legacy.isBlank()?LOCAL_SKINS.getOrDefault("hook",""):legacy;}
        return url;}
    private static PlayerSkin localSkin(String role,PlayerSkin fallback){
        String url=configuredSkin(role);if(url.isBlank())return fallback;
        var cached=SKIN_CACHE.get(url);if(cached!=null)return cached;
        if(System.currentTimeMillis()>=SKIN_RETRY.getOrDefault(url,0L)&&SKIN_PENDING.add(url)){
            try{var request=java.net.http.HttpRequest.newBuilder(java.net.URI.create(url)).timeout(java.time.Duration.ofSeconds(10)).GET().build();
                SKIN_HTTP.sendAsync(request,java.net.http.HttpResponse.BodyHandlers.ofInputStream()).whenComplete((response,error)->{
                    SKIN_RETRY.put(url,System.currentTimeMillis()+60_000);
                    if(error!=null||response==null){SKIN_PENDING.remove(url);return;}
                    try(var input=response.body()){
                        if(response.statusCode()!=200)return;
                        byte[] bytes=input.readNBytes(262145);if(bytes.length>262144||bytes.length<24||
                            (bytes[0]&255)!=137||bytes[1]!=80||bytes[2]!=78||bytes[3]!=71||
                            java.nio.ByteBuffer.wrap(bytes,16,4).getInt()!=64||java.nio.ByteBuffer.wrap(bytes,20,4).getInt()!=64)return;
                        var image=com.mojang.blaze3d.platform.NativeImage.read(new java.io.ByteArrayInputStream(bytes));
                        if(image.getWidth()!=64||image.getHeight()!=64){image.close();return;}
                        Minecraft.getInstance().execute(()->{
                            Identifier texture=Identifier.fromNamespaceAndPath("partygames","paradeskins/"+UUID.nameUUIDFromBytes(url.getBytes(StandardCharsets.UTF_8)));
                            Minecraft.getInstance().getTextureManager().register(texture,new net.minecraft.client.renderer.texture.DynamicTexture(()->"Local parade costume",image));
                            SKIN_CACHE.put(url,PlayerSkin.insecure(new ClientAsset.Texture(){public Identifier id(){return texture;}public Identifier texturePath(){return texture;}},null,null,PlayerModelType.WIDE));
                        });
                    }catch(Exception ignored){}finally{SKIN_PENDING.remove(url);}
                });
            }catch(RuntimeException e){SKIN_RETRY.put(url,System.currentTimeMillis()+60_000);SKIN_PENDING.remove(url);}
        }
        return fallback;
    }
    private static void retire(String id){if(id.isBlank())return;RETIRED.add(id);while(RETIRED.size()>64)RETIRED.remove(RETIRED.iterator().next());}
    /** Announce a real shared parade thirty minutes before its normal start. */
    private static int schedule(String name,FabricClientCommandSource s){
        var route=named(name);
        if(!sameWorld(route)||busy()||route.points().size()<2)
            return say(s,"Select a saved route with at least two waypoints, in this world.",false);
        try{
            if(new ParadeTimeline.Path(mainPoints(route)).length()<12)
                return say(s,"Add a longer Main Street route (at least 12 blocks).",false);
            if(route.warp().isBlank())
                return say(s,"Set a server warp first with /amap parade setwarp <name> <warp>.",false);
            return ShowSchedule.schedule("parade","Parade",route.name(),route.warp(),s,
                ()->start(route.name(),false,s),PartyGamesRelayClient::sendParadeEvent);
        }catch(RuntimeException e){return say(s,e.getMessage(),false);}
    }
    private static int start(String name,boolean practice,FabricClientCommandSource s){return start(name,practice,false,s);}
    private static int start(String name,boolean practice,boolean story,FabricClientCommandSource s){
        var r=named(name);if(!sameWorld(r)||busy()||r.points().size()<2)return say(s,"Select a saved route with at least two waypoints, in this world.",false);
        if(!practice&&PartyGamesRelayClient.isConnected()&&!PartyGamesRelayClient.isHost())return say(s,"Only your party host can start a shared parade. /amap parade test is local.",false);
        try{
            var path=new ParadeTimeline.Path(combined(r));
            var main=new ParadeTimeline.Path(mainPoints(r));
            if(main.length()<12)return say(s,"Add a longer Main Street route (at least 12 blocks).",false);
            if(story&&PartyParadeFinale.exportCenter(r.name(),r.dimension()).isBlank())return say(s,"Select the original route with its saved clubhouse location first. No route or clubhouse will be replaced.",false);
            viewerOptedIn=true;
            play(r,path,UUID.randomUUID().toString(),false,!practice&&PartyGamesRelayClient.isConnected(),System.currentTimeMillis()+ParadeTimeline.COUNTDOWN_MS,story);
            select(r);seq=0;publishTicks=0;publish(true);
            if(main.length()<50)notice("Short route: the procession will travel more slowly to fit the choreography.");
            if(r.exit().isEmpty())notice("Add exit waypoints behind the viewing area to let the procession leave naturally.");
            return say(s,(story?"Story parade ":"Parade ")+r.name()+" starts in 2.5 seconds ("+Math.round(path.length())+" blocks).",true);
        }catch(RuntimeException e){return say(s,e.getMessage(),false);}
    }
    private static void play(Route r,ParadeTimeline.Path p,String id,boolean guest,boolean party,long time,boolean story){
        PartyParadeFinale.hidePreview();stopAudio();PLAYED_CUES.clear();nextNemoAttempt=0;resetGreetings();audioTicks=0;buzzMusicAvailable=cuePresent(BUZZ_MUSIC);woodyMusicAvailable=cuePresent(WOODY_MUSIC);show=r;timeline=p;mainPath=new ParadeTimeline.Path(mainPoints(r));mainLength=mainPath.length();showSpeed=mainPath.speed();spacingExtra=r.loop()?0:ParadeTimeline.extraSpacing(mainLength,p.length(),showSpeed,r.durationSeconds()*1000L);drainMs=-1;session=id;remote=guest;shared=party;playingWorld=Minecraft.getInstance().level;
        storyMode=story;storyTimeline=story?new StoryParadeTimeline(mainPath,p,r.durationSeconds(),StoryParadeFinale.DURATION_MS):null;
        owner=party?PartyGamesRelayClient.playerId():"";startAt=time;soundStarted=false;preview="";previewWorld=null;MODELS.clear();
    }
    private static void stopAudio(){
        StoryParadeAudio.stop();
        var manager=Minecraft.getInstance().getSoundManager();
        for(var cue:CUES.values())try{manager.stop(cue);}catch(RuntimeException ignored){}
        CUES.clear();floatMix=ParadeAudioMix.mix(new double[0],1,false);
        for(var cue:ONE_SHOTS.values())try{manager.stop(cue);}catch(RuntimeException ignored){}
        ONE_SHOTS.clear();
    }
    /** Local looping sound; coordinates follow the moving float every audio tick. */
    private static final class MovingCue extends AbstractTickableSoundInstance {
        private final long startedNano=System.nanoTime();
        private final String sid;
        private final boolean global;
        private final double offset;
        private final int blend;
        MovingCue(String id,boolean global,double offset,int blend){
            super(SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath("partygames",id)),
                net.minecraft.sounds.SoundSource.MUSIC,net.minecraft.util.RandomSource.create());
            sid=session;this.global=global;this.offset=offset;this.blend=blend;looping=!id.equals("events/parade_nemo");delay=0;relative=global;
            attenuation=SoundInstance.Attenuation.NONE;
            volume=global?.32f:.92f;pitch=1f;
            updatePosition();
        }
        private void updatePosition(){
            if(global){x=0;y=0;z=0;volume=floatMix.background();return;}
            var p=poseAt(elapsed(),offset);
            if(p==null)return;
            x=p.x();y=p.y()+2;z=p.z();
            var player=Minecraft.getInstance().player;
            if(player!=null){
                double buzz=buzzMusicAvailable?ParadeAudioTiming.buzzMix(finaleProgress(elapsed()),mainLength/showSpeed):0;
                double gain=blend==1?1-buzz:blend==2?buzz:1;
                volume=(float)(floatMix.gain(cueIndex(offset))*gain);
            }
        }
        @Override public void tick(){
            if(!viewerOptedIn||show==null||!session.equals(sid)||!show.audio()||!global&&poseAt(elapsed(),offset)==null){stop();return;}
            if(blend==2&&ParadeAudioTiming.buzzMix(finaleProgress(elapsed()),mainLength/showSpeed)<=0){stop();return;}
            updatePosition();
        }
    }
    private static boolean cuePresent(String id){return Minecraft.getInstance().getResourceManager().getResource(Identifier.fromNamespaceAndPath("partygames","sounds/"+id+".ogg")).isPresent();}
    private static void cue(String id,boolean global,double offset){cue(id,id,global,offset);}
    private static void cue(String slot,String id,boolean global,double offset){cue(slot,id,global,offset,0);}
    private static void cue(String slot,String id,boolean global,double offset,int blend){
        if(CUES.containsKey(slot)||!cuePresent(id)||id.equals(NEMO_MUSIC))return; // Nemo uses confirmed audible start below
        try{var sound=new MovingCue(id,global,offset,blend);CUES.put(slot,sound);Minecraft.getInstance().getSoundManager().play(sound);}catch(RuntimeException ignored){}
    }
    /** An optional supplied clip is local, non-looping, and tied to this show. */
    private static final class OneShotCue extends AbstractTickableSoundInstance {
        private final String sid=session;
        OneShotCue(String id,ParadeTimeline.Pose pose){this("partygames",id,pose);}
        OneShotCue(String namespace,String id,ParadeTimeline.Pose pose){
            super(SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(namespace,id)),
                clubhouseCue(id)?net.minecraft.sounds.SoundSource.MUSIC:net.minecraft.sounds.SoundSource.RECORDS,net.minecraft.util.RandomSource.create());
            boolean club=clubhouseCue(id);
            looping=false;delay=0;relative=club;attenuation=club?SoundInstance.Attenuation.NONE:SoundInstance.Attenuation.LINEAR;
            x=club?0:pose.x();y=club?0:pose.y()+1;z=club?0:pose.z();volume=club?.96f:1;pitch=1;
        }
        @Override public void tick(){if(!viewerOptedIn||show==null||!session.equals(sid)||!show.audio())stop();}
    }
    private static boolean audible(ParadeTimeline.Pose p){
        var player=Minecraft.getInstance().player;
        return p!=null&&player!=null&&player.distanceToSqr(p.x(),p.y(),p.z())<=48*48;
    }
    private static boolean clubhouseCue(String id){return id.startsWith("events/parade_clubhouse_");}
    private static boolean audibleClubhouse(ParadeTimeline.Pose p){var player=Minecraft.getInstance().player;return p!=null&&player!=null&&player.distanceToSqr(p.x(),p.y(),p.z())<=96*96;}
    private static void oneShot(long ms,long at,String key,String id,ParadeTimeline.Pose p){
        if(clubhouseCue(id)){
            // Finale viewers may arrive a few seconds after the warp. Do not
            // spend the cue while the viewer is still outside its audible area.
            if(ms<at||PLAYED_CUES.contains(key))return;
            long grace=id.endsWith("_spell")?2800:5000;
            if(ms-at>grace){PLAYED_CUES.add(key);return;}
            if(!audibleClubhouse(p)||!cuePresent(id))return;
            PLAYED_CUES.add(key);
        }else if(!ParadeAudioTiming.consume(ms,at,PLAYED_CUES,key)||!audible(p))return;
        // Use vanilla effects for the two cues that do not need owner-supplied recordings.
        String vanilla=switch(id){case "events/parade_magic"->"block.enchantment_table.use";case "events/parade_fireworks"->"entity.firework_rocket.blast";default->"";};
        if(vanilla.isBlank()&&!cuePresent(id))return;
        try{
            var manager=Minecraft.getInstance().getSoundManager();
            if(id.equals("events/parade_clubhouse_intro")){var spell=ONE_SHOTS.get("events/parade_clubhouse_spell");if(spell!=null&&manager.isActive(spell))manager.stop(spell);}
            var old=ONE_SHOTS.get(id);
            if(old!=null&&manager.isActive(old))return; // never overlap the same clip
            var sound=vanilla.isBlank()?new OneShotCue(id,p):new OneShotCue("minecraft",vanilla,p);
            ONE_SHOTS.put(id,sound);manager.play(sound);
        }catch(RuntimeException ignored){}
    }
    private static void tickOneShots(long ms){
        long flight=ParadeAudioTiming.flightTime(ParadeTimeline.entranceDistance(FINALE_OFFSET,spacingExtra),mainLength,showSpeed);
        var pad=poseAt(ms,FINALE_OFFSET);
        oneShot(ms,flight,"buzz_voice","events/parade_buzz_voice",pad==null?null:pad.local(0,3,0));
        long fire=fireworksStartMs();
        for(int i=0;i<ParadeFinaleTiming.BURSTS;i++){
            long at=fire+i*ParadeFinaleTiming.BURST_SPACING+ParadeFinaleTiming.LAUNCH;
            var p=poseAt(ms,MYSTERY_OFFSET);
            oneShot(ms,at,"firework_"+i,"events/parade_fireworks",p==null?endPose():p);
        }
        var center=PartyParadeFinale.audioCenter();
        var club=center==null?null:new ParadeTimeline.Pose(center.x,center.y,center.z,0);
        long start=clubhouseStartMs();
        oneShot(ms,start+1500,"spell","events/parade_clubhouse_spell",club);
        oneShot(ms,start+ParadeFinaleTiming.DESCENT,"club_intro","events/parade_clubhouse_intro",club);
        oneShot(ms,start+ParadeFinaleTiming.SWITCH_ENTER,"club_switch","events/parade_clubhouse_switch",club);
        oneShot(ms,start+ParadeFinaleTiming.DESCENT,"magic","events/parade_magic",club);
        oneShot(ms,start+ParadeFinaleTiming.BALLOON_IN,"balloon","events/parade_balloon",club);
        oneShot(ms,start+ParadeFinaleTiming.BALLOON_DEPART,"balloon_depart","events/parade_balloon",club);
        oneShot(ms,start+ParadeFinaleTiming.SWITCH_FLASH,"switch_magic","events/parade_magic",club);
        long barkAt=start+ParadeFinaleTiming.ROLL_CALL+3*ParadeFinaleTiming.ROLL_STEP;
        if(ParadeAudioTiming.consume(ms,barkAt,PLAYED_CUES,"pluto_bark")&&audible(club)){
            try{var bark=new OneShotCue("minecraft","entity.wolf.ambient",club);ONE_SHOTS.put("pluto_bark",bark);Minecraft.getInstance().getSoundManager().play(bark);}
            catch(RuntimeException ignored){}
        }
    }
    private static int cueIndex(double offset){for(int i=0;i<CUE_OFFSETS.length;i++)if(CUE_OFFSETS[i]==offset)return i;return -1;}
    private static void updateFloatMix(long ms){
        var mc=Minecraft.getInstance();double[] distances=new double[CUE_OFFSETS.length];java.util.Arrays.fill(distances,Double.POSITIVE_INFINITY);
        if(mc.player!=null)for(int i=0;i<CUE_OFFSETS.length;i++){var p=poseAt(ms,CUE_OFFSETS[i]);if(p!=null)distances[i]=Math.sqrt(mc.player.distanceToSqr(p.x(),p.y()+2,p.z()));}
        boolean voice=ONE_SHOTS.entrySet().stream().anyMatch(e->(e.getKey().startsWith("events/parade_clubhouse_")||e.getKey().equals("events/parade_buzz_voice"))&&mc.getSoundManager().isActive(e.getValue()));
        floatMix=ParadeAudioMix.mix(distances,1,voice);
    }
    private static void tickNemoAudio(long ms){
        var mc=Minecraft.getInstance();var manager=mc.getSoundManager();
        long now=System.nanoTime()/1_000_000L;
        var pending=CUES.get(NEMO_MUSIC);
        boolean spent=PLAYED_CUES.contains("nemo_once");
        if(pending!=null){
            long age=Math.max(0,(System.nanoTime()-pending.startedNano)/1_000_000L);
            switch(ParadeNemoCuePolicy.pending(spent,manager.isActive(pending),age)){
                case WAIT->{return;}
                case CONFIRMED->{PLAYED_CUES.add("nemo_once");return;}
                case FINISHED->{CUES.remove(NEMO_MUSIC);return;}
                case RETRY->{try{manager.stop(pending);}catch(RuntimeException ignored){}CUES.remove(NEMO_MUSIC);nextNemoAttempt=now+ParadeNemoCuePolicy.RETRY_MS;return;}
            }
        }
        if(spent||now<nextNemoAttempt||mc.player==null)return;
        var p=poseAt(ms,CUE_OFFSETS[12]);if(p==null)return;
        double distance=Math.sqrt(mc.player.distanceToSqr(p.x(),p.y()+2,p.z()));
        if(!ParadeNemoCuePolicy.eligible(distance,floatMix.gain(12))||!cuePresent(NEMO_MUSIC))return;
        try{
            var sound=new MovingCue(NEMO_MUSIC,false,CUE_OFFSETS[12],0);
            CUES.put(NEMO_MUSIC,sound);manager.play(sound);
        }catch(RuntimeException ex){CUES.remove(NEMO_MUSIC);nextNemoAttempt=now+ParadeNemoCuePolicy.RETRY_MS;}
    }
    private static void tickAudio(long ms){
        if(!show.audio()||ms<0)return;
        // No downloading or copying music: only installed, authorized pack resources.
        if(!soundStarted){soundStarted=true;cue("events/parade",true,0);}
        tickOneShots(ms);updateFloatMix(ms);tickNemoAudio(ms);
        if(++audioTicks%20!=0)return;
        var manager=Minecraft.getInstance().getSoundManager();
        for(var it=CUES.entrySet().iterator();it.hasNext();){var e=it.next();if(!e.getKey().equals(NEMO_MUSIC)&&!manager.isActive(e.getValue()))it.remove();}
        cue("events/parade",true,0);
        for(int i=0;i<CUE_OFFSETS.length;i++){
            if(i==12&&cuePresent(NEMO_MUSIC))continue; // dedicated nonlooping Nemo cue
            var p=poseAt(ms,CUE_OFFSETS[i]);
            if(near(p)){
                String slot=i==12?"parade_nemo_fallback":i==13?"events/parade_up":i==14?"events/parade_heroes6":String.format(Locale.ROOT,"events/parade_float_%02d",i+1);
                String id=i==10&&woodyMusicAvailable?WOODY_MUSIC:i!=12&&cuePresent(slot)?slot:CUE_FALLBACK[i];
                cue(slot,id,false,CUE_OFFSETS[i],i==10?1:0);
                // Start during the entrance, not at the visible flight; fade out as Woody arrives.
                if(i==10&&buzzMusicAvailable&&ParadeAudioTiming.buzzMix(finaleProgress(ms),mainLength/showSpeed)>0)
                    cue(BUZZ_MUSIC,BUZZ_MUSIC,false,FINALE_OFFSET,2);
            }
        }
    }
    private static void clearShow(){
        PartyParadeBoundary.clearRuntime();PartyParadeVehicleMask.stopPreview();
        retire(session);stopAudio();storyMode=false;storyTimeline=null;resetGreetings();warpGraceUntil=0;viewerOptedIn=false;show=null;timeline=null;mainPath=null;drainMs=-1;session="";owner="";shared=remote=false;playingWorld=null;MODELS.clear();soundStarted=false;
    }
    private static int stop(FabricClientCommandSource s){
        if(editing()){recordFinish();return say(s,"Recording stopped and route saved.",true);}
        if(show==null){preview="";previewWorld=null;PartyParadeVehicleMask.stopPreview();return say(s,"Parade preview hidden.",true);}
        if(remote)ignored=session;
        else if(!storyMode&&show.loop()&&!show.exit().isEmpty()&&drainMs<0){drainMs=Math.max(0,elapsed());publish(true);return say(s,"Ending the loop gracefully via the recorded exit route.",true);}
        else publish(false);
        clearShow();return say(s,"Parade stopped. No server blocks or entities were placed.",true);
    }
    private static void publish(boolean running){
        if(!shared||remote||!PartyGamesRelayClient.isConnected()||!PartyGamesRelayClient.isHost()||session.isBlank())return;
        JsonObject data=new JsonObject();data.addProperty("id",session);data.addProperty("seq",++seq);data.addProperty("running",running);data.addProperty("story",storyMode);
        if(running){data.add("route",json(show));data.addProperty("elapsed",System.currentTimeMillis()-startAt);data.addProperty("drain",drainMs);data.addProperty("clubhouse",PartyParadeFinale.exportCenter(show.name(),show.dimension()));data.addProperty("finaleArrival",PartyParadeFinale.exportArrival(show.name(),show.dimension()));data.add("boundary",PartyParadeBoundary.export(show.name(),show.dimension()));}
        PartyGamesRelayClient.sendParadeEvent(data);
    }
    /** Relay handler must be dispatched on the client thread, using the authenticated actor. */
    public static void receive(String actor,JsonObject data){
        if(ShowSchedule.receive("parade",actor,data))return;
        if(!viewerOptedIn||data==null||!PartyGamesRelayClient.isConnected()||PartyGamesRelayClient.isHost()||
            PartyGamesRelayClient.players().stream().noneMatch(p->p.host()&&p.id().equals(actor)))return;
        load();try{
            String id=data.get("id").getAsString();long next=data.get("seq").getAsLong();boolean running=data.get("running").getAsBoolean();
            if(!id.matches("[a-f0-9-]{36}")||next<1||RETIRED.contains(id)||ignored.equals(id))return;
            boolean fresh=!id.equals(session);
            if(!fresh&&next<=lastSequence)return;
            if(!running){if(!fresh&&remote)clearShow();else retire(id);return;}
            if(show!=null&&!remote)return;
            Route r=route(data.getAsJsonObject("route"));if(!sameWorld(r))return;
            boolean story=data.has("story")&&data.get("story").getAsBoolean();
            if(!fresh&&story!=storyMode)return;
            if(story&&(!data.has("clubhouse")||data.get("clubhouse").getAsString().isBlank()))return;
            var p=new ParadeTimeline.Path(combined(r));var main=new ParadeTimeline.Path(mainPoints(r));long now=System.currentTimeMillis(),elapsed=data.get("elapsed").getAsLong();
            long drain=data.has("drain")?data.get("drain").getAsLong():-1;
            if(main.length()<12||elapsed>3_600_000||drain< -1||drain>Math.max(0,elapsed))return;
            long corrected=ParadeTimeline.reconcileStart(startAt,now,elapsed,fresh);
            if(fresh){if(show!=null)clearShow();viewerOptedIn=true;play(r,p,id,true,true,corrected,story);owner=actor;notice(r.name()+" parade is starting. Follow the dancing procession!");}
            else startAt=corrected;
            drainMs=drain;lastSequence=next;
            PartyParadeFinale.applyCenter(r.name(),r.dimension(),data.has("clubhouse")?data.get("clubhouse").getAsString():"",data.has("finaleArrival")?data.get("finaleArrival").getAsString():"");
            PartyParadeBoundary.applyRemote(r.name(),r.dimension(),id,data.has("boundary")?data.getAsJsonObject("boundary"):new JsonObject());
        }catch(RuntimeException ignored){}
    }
    public static void tick(){
        PartyParadeBoundary.tick();PartyParadeVehicleMask.tick();
        var c=Minecraft.getInstance();
        // Observe an ordinary use-key rising edge only: no call to useItem,
        // attack, sendPacket, or cancellation of the player's vanilla input.
        boolean guestUse=c.options.keyUse.isDown();
        if(viewerOptedIn&&show!=null&&c.player!=null&&c.gui.screen()==null&&guestUse&&!guestUseHeld)guestClickUntil=System.currentTimeMillis()+600;
        guestUseHeld=guestUse;
        if(editing()&&(!Objects.equals(recordWorld,c.level)||c.player==null||System.currentTimeMillis()-recordStarted>1_200_000)){
            recordFinish();preview="";previewWorld=null;
        }
        if(editing()&&++recordTicks>=5){
            recordTicks=0;
            var r=ROUTES.get(recording);
            if(r!=null)try{
                var p=here();var last=recordingExit&&!r.exit().isEmpty()?r.exit().get(r.exit().size()-1):r.points().get(r.points().size()-1);
                if(last.distance(p)>24||r.points().size()+r.exit().size()>=ParadeTimeline.MAX_POINTS){notice("Recording reached its limit or a teleport was detected.");recordFinish();}
                else if(Math.hypot(last.x()-p.x(),last.z()-p.z())>=1.25)append(r,p,1.25,recordingExit);
            }catch(RuntimeException e){notice("Recording limit reached.");recordFinish();}
        }
        if(!preview.isBlank()&&previewWorld!=c.level){preview="";previewWorld=null;}
        if(show==null)return;
        if(warpGraceUntil>System.currentTimeMillis()&&(c.level==null||c.player==null||playingWorld!=c.level)){
            if(c.level!=null&&c.player!=null&&sameWorld(show)){playingWorld=c.level;MODELS.clear();}
            else return;
        }
        if(c.level==null||playingWorld!=c.level||shared&&!PartyGamesRelayClient.isConnected()||
            remote&&PartyGamesRelayClient.players().stream().noneMatch(p->p.host()&&p.id().equals(owner))||
            shared&&!remote&&!PartyGamesRelayClient.isHost()){
            clearShow();return;
        }
        long elapsed=System.currentTimeMillis()-startAt;
        String warp=PartyParadeFinale.finaleWarp();
        if(!warp.isBlank()&&ParadeArrival.due(viewerOptedIn,WARPED_SESSIONS.contains(session),elapsed,clubhouseStartMs())&&c.player!=null&&c.player.connection!=null){
            WARPED_SESSIONS.add(session);while(WARPED_SESSIONS.size()>32)WARPED_SESSIONS.remove(WARPED_SESSIONS.iterator().next());
            warpGraceUntil=System.currentTimeMillis()+25_000;
            c.player.connection.sendCommand("warp "+warp);notice("Heading to the finale viewing area."); 
        }
        if(storyMode){
            if(viewerOptedIn&&show.audio()&&elapsed>=0&&elapsed<storyTimeline.end())StoryParadeAudio.tick(storyTimeline,elapsed,storyCenter());else StoryParadeAudio.stop();
            if(elapsed>=storyTimeline.end()){if(!remote)publish(false);clearShow();notice("The parade has finished.");return;}
            if(!remote&&++publishTicks>=80){publishTicks=0;publish(true);}
            return;
        }
        if(!remote&&show.loop()&&drainMs<0&&elapsed>show.durationSeconds()*1000L){drainMs=elapsed;publish(true);}
        long travel=(long)Math.ceil((timeline.length()+ParadeTimeline.entranceDistance(ParadeTimeline.TAIL_OFFSET,spacingExtra)+ParadeTimeline.CLEARANCE)/showSpeed*1000d)+500;
        long showEnd=Math.max(travel,clubhouseStartMs()+PartyParadeFinale.showTailMillis());
        long audioEnd=Math.max(travel,clubhouseStartMs()+PartyParadeFinale.performanceTailMillis());
        if(drainMs>=0)audioEnd=Math.max(audioEnd,drainMs+travel);
        if(viewerOptedIn&&elapsed<=audioEnd)tickAudio(elapsed);else stopAudio();
        boolean finished=!show.loop()?elapsed>showEnd:drainMs>=0?elapsed>Math.max(showEnd,drainMs+travel):elapsed>Math.max(show.durationSeconds()*1000L,showEnd);
        if(finished){
            if(!remote)publish(false);
            clearShow();notice("The parade has finished.");return;
        }
        if(!remote&&++publishTicks>=80){publishTicks=0;publish(true);}
    }
    private static int joinViewer(FabricClientCommandSource s){
        viewerOptedIn=true;return say(s,"Parade viewing enabled. At the finale your client may use the configured viewing warp. /parade leave opts out.",true);
    }
    private static int leaveViewer(FabricClientCommandSource s){
        viewerOptedIn=false;stopAudio();PartyParadeBoundary.clearRuntime();PartyParadeVehicleMask.stopPreview();MODELS.clear();
        if(remote&&show!=null){String id=session;clearShow();RETIRED.remove(id);}
        return say(s,"Parade viewing disabled. You will not be warped to the finale.",true);
    }
    public static boolean visible(){return viewerOptedIn&&show!=null||!preview.isBlank()||PartyParadeBoundary.visible()||PartyParadeFinale.arrivalPreview();}
    public static boolean active(){return viewerOptedIn&&show!=null;}
    private static int guide(FabricClientCommandSource s){
        Minecraft.getInstance().execute(()->Minecraft.getInstance().gui.setScreen(new PartyDeveloperTutorialScreen("parade")));return 1;
    }
    private static LiteralArgumentBuilder<FabricClientCommandSource> routeCommand(String literal,boolean edit,java.util.function.BiFunction<String,FabricClientCommandSource,Integer> action){
        var command=ClientCommands.literal(literal);
        if(edit)command.requires(s->PartyGamesClient.authorizedDeveloper());
        return command.executes(c->action.apply("",c.getSource())).then(ClientCommands.argument("name",StringArgumentType.word())
            .suggests((c,b)->SharedSuggestionProvider.suggest(names(),b)).executes(c->action.apply(StringArgumentType.getString(c,"name"),c.getSource())));
    }
    public static LiteralArgumentBuilder<FabricClientCommandSource> commands(){
        return ClientCommands.literal("parade").executes(c->guide(c.getSource()))
            .then(PartyParadeBoundary.commands()).then(PartyParadeVehicleMask.commands())
            .then(ClientCommands.literal("join").executes(c->joinViewer(c.getSource())))
            .then(ClientCommands.literal("leave").executes(c->leaveViewer(c.getSource())))
            .then(ClientCommands.literal("guide").executes(c->guide(c.getSource())))
            .then(ClientCommands.literal("create").requires(s->PartyGamesClient.authorizedDeveloper()).then(ClientCommands.argument("name",StringArgumentType.word()).executes(c->create(StringArgumentType.getString(c,"name"),c.getSource()))))
            .then(routeCommand("use",false,PartyParade::use)).then(routeCommand("add",true,PartyParade::add))
            .then(routeCommand("pos1",true,(n,s)->pos(n,true,s))).then(routeCommand("pos2",true,(n,s)->pos(n,false,s)))
            .then(routeCommand("record",true,PartyParade::record)).then(routeCommand("exitrecord",true,(n,s)->record(n,true,s)))
            .then(routeCommand("exitadd",true,PartyParade::exitAdd)).then(routeCommand("exitclear",true,PartyParade::exitClear)).then(routeCommand("preview",false,PartyParade::preview))
            .then(ClientCommands.literal("loop").requires(s->PartyGamesClient.authorizedDeveloper())
                .then(ClientCommands.argument("name",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(names(),b))
                .then(ClientCommands.literal("on").executes(c->loop(StringArgumentType.getString(c,"name"),true,c.getSource())))
                .then(ClientCommands.literal("off").executes(c->loop(StringArgumentType.getString(c,"name"),false,c.getSource())))))
            .then(routeCommand("start",false,(n,s)->start(n,false,s))).then(routeCommand("test",false,(n,s)->start(n,true,s)))
            .then(ClientCommands.literal("story")
                .then(routeCommand("start",false,(n,s)->start(n,false,true,s)))
                .then(routeCommand("test",false,(n,s)->start(n,true,true,s)))
                .then(ClientCommands.literal("stop").executes(c->storyMode?stop(c.getSource()):say(c.getSource(),"No story parade is running.",false))))
            .then(routeCommand("schedule",false,PartyParade::schedule)).then(routeCommand("announce",false,PartyParade::schedule))
            .then(ClientCommands.literal("cancelschedule").executes(c->ShowSchedule.cancel("parade",c.getSource())))
            .then(ClientCommands.literal("skiptimer").executes(c->ShowSchedule.skip("parade",c.getSource())))
            .then(ClientCommands.literal("stop").executes(c->stop(c.getSource())))
            .then(ClientCommands.literal("finish").executes(c->{recordFinish();return 1;}))
            .then(routeCommand("warppoint",true,PartyParade::warpPoint)).then(routeCommand("warp",false,PartyParade::goWarp))
            .then(ClientCommands.literal("setwarp").requires(s->PartyGamesClient.authorizedDeveloper())
                .then(ClientCommands.argument("name",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(names(),b))
                .then(ClientCommands.argument("warp",StringArgumentType.word()).executes(c->setWarp(StringArgumentType.getString(c,"name"),StringArgumentType.getString(c,"warp"),c.getSource())))))
            .then(ClientCommands.literal("skin").requires(s->PartyGamesClient.authorizedDeveloper())
                .then(ClientCommands.argument("role",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(SKIN_SLOTS,b))
                .then(ClientCommands.argument("url",StringArgumentType.greedyString()).executes(c->skin(StringArgumentType.getString(c,"role"),StringArgumentType.getString(c,"url"),c.getSource())))))
            .then(ClientCommands.literal("audio").requires(s->PartyGamesClient.authorizedDeveloper())
                .then(ClientCommands.argument("name",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(names(),b))
                .then(ClientCommands.literal("on").executes(c->audio(StringArgumentType.getString(c,"name"),true,c.getSource())))
                .then(ClientCommands.literal("off").executes(c->audio(StringArgumentType.getString(c,"name"),false,c.getSource())))))
            .then(ClientCommands.literal("duration").requires(s->PartyGamesClient.authorizedDeveloper())
                .then(ClientCommands.argument("name",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(names(),b))
                .then(ClientCommands.argument("minutes",com.mojang.brigadier.arguments.IntegerArgumentType.integer(3,20)).executes(c->duration(StringArgumentType.getString(c,"name"),com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c,"minutes"),c.getSource())))))
            .then(ClientCommands.literal("clubhouse").requires(s->PartyGamesClient.authorizedDeveloper()).executes(c->PartyParadeFinale.armClubhouse(c.getSource()))
                .then(ClientCommands.literal("here").executes(c->PartyParadeFinale.setClubhouse(c.getSource())))
                .then(ClientCommands.literal("arrival").executes(c->PartyParadeFinale.setArrival(c.getSource())))
                .then(ClientCommands.literal("preview").executes(c->PartyParadeFinale.togglePreview(c.getSource())))
                .then(ClientCommands.literal("distance").then(ClientCommands.argument("blocks",com.mojang.brigadier.arguments.DoubleArgumentType.doubleArg(4,64)).executes(c->PartyParadeFinale.updateArrival(c.getSource(),com.mojang.brigadier.arguments.DoubleArgumentType.getDouble(c,"blocks"),null))))
                .then(ClientCommands.literal("warp").then(ClientCommands.argument("name",StringArgumentType.word()).executes(c->PartyParadeFinale.updateArrival(c.getSource(),null,StringArgumentType.getString(c,"name")))))
                .then(ClientCommands.literal("clear").executes(c->PartyParadeFinale.clearClubhouse(c.getSource()))))
            .then(ClientCommands.literal("list").executes(c->say(c.getSource(),"Parades: "+String.join(", ",names())+" • selected "+selected,true)))
            .then(ClientCommands.literal("remove").requires(s->PartyGamesClient.authorizedDeveloper())
                .then(ClientCommands.argument("name",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(names(),b)).executes(c->{
                    String name=StringArgumentType.getString(c,"name");if(busy()||ROUTES.remove(name)==null)return say(c.getSource(),"Stop and select an existing route.",false);
                    if(preview.equals(name))preview="";if(selected.equals(name))selected="";save();return say(c.getSource(),"Deleted route "+name+".",true);
                })));
    }

    static List<ParadeTimeline.Point> boundaryPath(String name){Route r=show!=null&&show.name().equals(name)?show:named(name);return r==null||!sameWorld(r)?List.of():mainPoints(r);}
    static List<String> boundaryNames(){return names();}
    static List<String> ashowNames(){load();return ROUTES.values().stream().filter(PartyParade::sameWorld).map(Route::name).toList();}
    static String ashowRunningName(){return show!=null?show.name():recording;}
    static String ashowPreviewName(){return previewWorld==Minecraft.getInstance().level?preview:"";}
    static boolean ashowHidePreview(String name){if(!name.equals(ashowPreviewName()))return false;preview="";previewWorld=null;PartyParadeVehicleMask.stopPreview();return true;}
    static int ashowClearWarp(String name,FabricClientCommandSource src){if(!PartyGamesClient.authorizedDeveloper())return say(src,"Developer access required.",false);return setWarp(name,"",src);}
    static String boundarySession(){return show==null?"":session;}
    static boolean boundaryRemote(){return remote;}
    static boolean boundaryEditing(){return editing();}
    static long elapsed(){return System.currentTimeMillis()-startAt;}
    static long deadpoolDanceTime(long ms){var cue=CUES.get("events/parade_float_06");if(cue!=null)return Math.max(0,(System.nanoTime()-cue.startedNano)/1_000_000L);return Math.max(0,ms-(long)(ParadeTimeline.entranceDistance(72,spacingExtra)/Math.max(.01,showSpeed)*1000));}
    static String sessionId(){return session;}
    static String routeName(){return show==null?selected:show.name();}
    static double mainLength(){return mainLength;}
    static double speed(){return showSpeed;}
    static double mysteryOffset(){return MYSTERY_OFFSET;}
    static long fireworksStartMs(){return showSpeed>0?(long)Math.ceil(Math.max(ParadeTimeline.entranceDistance(FINALE_OFFSET,spacingExtra)+mainLength*.975,ParadeTimeline.entranceDistance(MYSTERY_OFFSET,spacingExtra)+mainLength*.50)/showSpeed*1000):Long.MAX_VALUE/4;}
    static long clubhouseStartMs(){return storyMode&&storyTimeline!=null?storyTimeline.clubhouseStart():fireworksStartMs()+8000;}
    static void storyHud(net.minecraft.client.gui.GuiGraphicsExtractor g){
        if(!storyMode||!viewerOptedIn||storyTimeline==null||!near(storyCenter()))return;
        long age=storyTimeline.finaleAge(elapsed());if(age>=0)StoryParadeFinale.hud(g,age);
    }
    private static ParadeTimeline.Pose storyCenter(){var v=PartyParadeFinale.audioCenter();var end=endPose();return v==null?null:new ParadeTimeline.Pose(v.x,v.y,v.z,end==null?0:end.yaw());}
    static ParadeTimeline.Pose endPose(){return mainPath==null?null:mainPath.sample(mainLength);}
    static ParadeTimeline.Pose pairAnchor(){return mainPath==null?null:mainPath.sample(Math.max(0,Math.min(mainLength,travelDistance(clubhouseStartMs(),PAIR_OFFSET))));}
    private static double travelDistance(long ms,double offset){return ParadeTimeline.routeDistance(ms,ParadeTimeline.entranceDistance(offset,spacingExtra),mainLength,showSpeed,show.loop(),drainMs);}
    static ParadeTimeline.Pose poseAt(long ms,double offset){
        if(show==null||timeline==null)return null;
        double d=travelDistance(ms,offset);if(d<0)return null;
        return show.loop()&&drainMs<0?mainPath.sample(d):timeline.sampleIncludingTail(d);
    }
    private static ParadeTimeline.Pose fillerPose(long ms,double physicalOffset){
        double d=ParadeTimeline.routeDistance(ms,physicalOffset,mainLength,showSpeed,show.loop(),drainMs);
        if(d<0)return null;return show.loop()&&drainMs<0?mainPath.sample(d):timeline.sampleIncludingTail(d);
    }
    static ParadeTimeline.Pose fillerPoseBetween(long ms,double before,double after,double fraction){
        if(show==null||timeline==null||after<=before)return null;
        double a=ParadeTimeline.entranceDistance(before,spacingExtra),b=ParadeTimeline.entranceDistance(after,spacingExtra);
        return fillerPose(ms,a+(b-a)*Math.max(0,Math.min(1,fraction)));
    }
    static double fillerProgressBetween(long ms,double before,double after,double fraction){
        if(show==null||timeline==null||mainLength<=0||after<=before)return -1;
        double a=ParadeTimeline.entranceDistance(before,spacingExtra),b=ParadeTimeline.entranceDistance(after,spacingExtra);
        double offset=a+(b-a)*Math.max(0,Math.min(1,fraction));
        return Math.min(1,ParadeTimeline.routeDistance(ms,offset,mainLength,showSpeed,show.loop(),drainMs)/mainLength);
    }
    static double progressAt(long ms,double offset){return mainLength>0?Math.min(1,travelDistance(ms,offset)/mainLength):-1;}
    static double finaleProgress(long ms){return progressAt(ms,FINALE_OFFSET);}
    static boolean near(ParadeTimeline.Pose p){
        var c=Minecraft.getInstance();return p!=null&&c.player!=null&&c.player.distanceToSqr(p.x(),p.y(),p.z())<=96*96;
    }
    private static List<Actor> actors(long ms){
        if(timeline==null||ms<0)return List.of();var cast=new ArrayList<Actor>();
        double beat=ms*.007;
        for(int row=0;row<3;row++){
            var p=poseAt(ms,row*3.8);if(p==null)continue;
            for(int side=-1;side<=1;side+=2){
                double pulse=beat+row*1.2+side*.7;
                var pos=p.side(side*1.25+.17*Math.sin(pulse),.12*Math.abs(Math.sin(pulse*2)));
                String role=switch(row){case 0->"marcher_a";case 1->"marcher_b";default->"marcher_c";};
                cast.add(new Actor("lead_"+row+"_"+side,role,pos,p.yaw()+(float)Math.sin(pulse)*23f,
                    (float)Math.cos(pulse)*12,(float)(.5+.48*Math.sin(pulse*2)),"accessory_hat"));
            }
        }
        var ship=poseAt(ms,SHIP_OFFSET);
        if(ship!=null){
            ship=ship.local(0,.08*Math.sin(beat*.6),0);
            var p=ship.local(0,2.45,3.10);
            cast.add(new Actor("jack_sparrow","jack_sparrow",p,ship.yaw()+(float)Math.sin(beat)*32,4,(float)(.55+.4*Math.sin(beat)),""));
            for(int side=-1;side<=1;side+=2){
                var deck=ship.local(side*1.4,1.88,-1.56);
                cast.add(new Actor("ship_"+side,side<0?"marcher_b":"marcher_c",deck,ship.yaw()+side*45,4,(float)(.5+.4*Math.cos(beat+side)),"accessory_bow"));
            }
        }
        var pair=poseAt(ms,PAIR_OFFSET);
        if(pair!=null){
            double bounce=.07*Math.abs(Math.sin(beat*2));
            if(!PartyParadeFinale.clubhouseActive())cast.add(new Actor("mickey","mickey",pair.side(-.46,bounce),pair.yaw()+8,2,(float)(.16+.11*Math.sin(beat)),""));
            cast.add(new Actor("walt","walt",pair.side(.46,bounce),pair.yaw()-8,3,(float)(.16+.11*Math.sin(beat)),""));
        }
        if(PartyParadeFinale.clubhouseActive()){
            var anchor=pairAnchor();if(anchor==null)anchor=endPose();
            if(anchor!=null){
                var pos=PartyParadeFinale.actorPosition(new net.minecraft.world.phys.Vec3(anchor.x(),anchor.y(),anchor.z()));
                float heading=PartyParadeFinale.mickeyHeading(anchor.yaw());
                if(pos!=null)cast.add(new Actor("mickey","mickey",new ParadeTimeline.Pose(pos.x,pos.y,pos.z,heading),heading,0,PartyParadeFinale.mickeyWaving()?(float)(.5+.48*Math.sin(beat*2)):0,""));
                for(var friend:PartyParadeFinale.gangActors()){
                    if(friend.role().equals("pluto"))continue; // rendered as a dog in the finale geometry
                    var at=friend.position();
                    cast.add(new Actor("club_"+friend.role(),friend.role(),new ParadeTimeline.Pose(at.x,at.y,at.z,friend.heading()),friend.heading(),0,friend.swing(),""));
                }
            }
        }
        var pad=poseAt(ms,FINALE_OFFSET);
        if(pad!=null){
            var f=ParadeTimeline.finale(finaleProgress(ms));
            if(f.buzzVisible()){
                var p=pad.local(f.buzzSide(),f.buzzLift(),f.buzzForward());
                boolean fly=f.progress()>=.50;
                cast.add(new Actor("buzz","buzz",p,pad.yaw()+(fly?-60:0),fly?-25:0,(float)(.5+.48*Math.sin(beat*2)),""));
            }
            if(f.woodyVisible()){
                var p=pad.local(f.woodySide(),f.woodyLift(),f.woodyForward());
                cast.add(new Actor("woody","woody",p,pad.yaw(),f.progress()<.75?14:0,(float)(.3+.25*Math.sin(beat)),"accessory_hat"));
            }
        }
        // Mixed performers fill safe gaps; outer lanes leave centre space for sculptures.
        if(!show.loop()||mainLength>=ParadeTimeline.TAIL_OFFSET+16){
            int index=0;
            for(var walker:ParadeCast.walkers()){
                int id=index++;var p=fillerPoseBetween(ms,walker.before(),walker.after(),walker.fraction());
                if(p==null||!near(p))continue;
                double phase=beat+id*.8;
                double side=walker.side()*(walker.lateral()+.12*Math.sin(phase));
                var at=p.side(side,ParadeCast.lift(walker,ms,id));
                float pitch=walker.flying()?-14f+(float)Math.sin(phase)*12:5;
                float motion=walker.flying()?(float)(.42+.3*Math.sin(phase)):(float)(.48+.45*Math.sin(phase*2));
                cast.add(new Actor("cast_"+id+"_"+walker.side(),walker.role(),at,p.yaw()+(float)Math.sin(phase)*18,pitch,motion,walker.hat()));
            }
        }
        // One last pair walks behind the finale float.
        var tail=poseAt(ms,ParadeTimeline.TAIL_OFFSET);
        if(tail!=null)for(int side=-1;side<=1;side+=2){
            var p=tail.side(side*1.5,.1*Math.abs(Math.cos(beat)));
            cast.add(new Actor("tail_"+side,"marcher_a",p,tail.yaw()+side*12,4,(float)(.45+.45*Math.sin(beat+side)),"accessory_crown"));
        }
        return greetSpectator(cast,ms);
    }
    private static int greetingSide(Actor actor){
        // Only walkers safely clear of vehicle decks, marquee performers and scripted finale.
        String key=actor.key();
        if(!key.startsWith("lead_")&&!key.startsWith("interlude_")&&!key.startsWith("cast_")&&!key.startsWith("tail_"))return 0;
        return key.endsWith("_-1")?-1:key.endsWith("_1")?1:0;
    }
    private record GreetingTarget(UUID uuid,double x,double y,double z,double distance){}
    private static long greetingPass(long ms){
        return show!=null&&show.loop()&&mainLength>0?(long)Math.floor(Math.max(0,ms)*showSpeed/(1000*mainLength)):0;
    }
    private static List<GreetingTarget> greetingCandidates(ParadeTimeline.Pose p,int side,double radius){
        var c=Minecraft.getInstance();if(c.player==null||c.level==null||p==null)return List.of();
        Set<UUID> allowed=new HashSet<>();allowed.add(c.player.getUUID());
        if(shared)for(var member:PartyGamesRelayClient.players())try{allowed.add(UUID.fromString(member.uuid()));}catch(RuntimeException ignored){}
        var candidates=new ArrayList<GreetingTarget>();
        for(var player:c.level.players()){
            if(!allowed.contains(player.getUUID()))continue;
            double x=player.getX(),y=player.getY(),z=player.getZ();
            double d=side==0?Math.hypot(x-p.x(),z-p.z()):ParadeGreeting.score(p,side,x,y,z);
            if(Double.isFinite(d)&&d>=1.4&&d<=radius&&Math.abs(y-p.y())<=1.4)
                candidates.add(new GreetingTarget(player.getUUID(),x,y,z,d));
        }
        candidates.sort(Comparator.comparing(t->t.uuid().toString()));
        return candidates;
    }
    private static GreetingTarget chooseGreeting(String actor,ParadeTimeline.Pose p,int side,double radius,long ms,UUID avoid){
        long pass=greetingPass(ms);
        if(!ParadeGreeting.selected(session,actor,pass))return null;
        var candidates=greetingCandidates(p,side,radius);
        if(candidates.size()>1&&avoid!=null)candidates.removeIf(t->t.uuid().equals(avoid));
        int i=ParadeGreeting.choose(session,actor,pass,candidates.size());
        return i<0?null:candidates.get(i);
    }
    /** Local selection utility for independent decorative performers, with no relay or world changes. */
    static net.minecraft.world.phys.Vec3 greetingTarget(String actor,ParadeTimeline.Pose p,int side,double radius){
        var target=chooseGreeting(actor,p,side,Math.min(8,Math.max(0,radius)),elapsed(),null);
        return target==null?null:new net.minecraft.world.phys.Vec3(target.x(),target.y(),target.z());
    }
    static boolean greetingSelected(String actor,ParadeTimeline.Pose p){
        var target=chooseGreeting(actor,p,0,8,elapsed(),null);
        var player=Minecraft.getInstance().player;
        return target!=null&&player!=null&&target.uuid().equals(player.getUUID());
    }
    private static boolean guestVisible(Minecraft mc,net.minecraft.world.phys.Vec3 eye,net.minecraft.world.phys.Vec3 point){
        var hit=mc.level.clip(new net.minecraft.world.level.ClipContext(eye,point,net.minecraft.world.level.ClipContext.Block.OUTLINE,net.minecraft.world.level.ClipContext.Fluid.NONE,mc.player));
        return hit.getType()==net.minecraft.world.phys.HitResult.Type.MISS||eye.distanceTo(hit.getLocation())+.12>=eye.distanceTo(point);
    }
    private static List<Actor> greetSpectator(List<Actor> cast,long ms){
        var c=Minecraft.getInstance();
        if(c.player==null||c.level==null||PartyParadeBoundary.warning()){
            GUESTS.reset();guestPoses=Map.of();return cast;
        }
        var eye=c.player.getEyePosition(1f);var look=c.player.getLookAngle();
        boolean click=guestClickUntil>System.currentTimeMillis()&&c.gui.screen()==null;
        guestClickUntil=0;
        var candidates=new ArrayList<ParadeGuestInteraction.Candidate>();
        boolean clubhouse=PartyParadeFinale.clubhouseActive();
        for(var a:cast){
            if(!ParadeGuestInteraction.eligible(a.key(),clubhouse))continue;
            double dx=eye.x-a.pose().x(),dz=eye.z-a.pose().z(),d=Math.hypot(dx,dz),dy=eye.y-(a.pose().y()+1.55);
            if(d<1.4||d>8.5||Math.abs(dy)>3.5)continue;
            var point=new net.minecraft.world.phys.Vec3(a.pose().x(),a.pose().y()+1.35,a.pose().z());
            if(!guestVisible(c,eye,point))continue;
            boolean aimed=click&&point.subtract(eye).normalize().dot(look)>.965;
            float yaw=(float)Math.toDegrees(Math.atan2(-dx,dz)),pitch=(float)Math.toDegrees(Math.atan2(-dy,d));
            candidates.add(new ParadeGuestInteraction.Candidate(a.key(),d,a.bodyYaw(),yaw,a.pitch(),pitch,ParadeGuestInteraction.deck(a.key()),aimed));
        }
        guestPoses=GUESTS.update(candidates,ms,click);
        for(int i=0;i<cast.size();i++){
            var a=cast.get(i);var pose=guestPoses.get(a.key());if(pose==null)continue;
            // Never shift the performer out of their authored lane/deck. Keep
            // native walk and dance motion, blend only facing and waving.
            float swing=a.swing()*(1-pose.wave())+(.45f+.35f*pose.wavePhase())*pose.wave();
            cast.set(i,new Actor(a.key(),a.role(),a.pose(),pose.bodyYaw(),pose.pitch(),swing,a.hat()));
        }
        return cast;
    }
    static float decorativeGuestWave(String role,ParadeTimeline.Pose p,long ms){
        var mc=Minecraft.getInstance();
        if(p==null||mc.player==null||mc.level==null||PartyParadeBoundary.warning())return 0;
        var eye=mc.player.getEyePosition(1f);var point=new net.minecraft.world.phys.Vec3(p.x(),p.y()+1.25,p.z());
        double d=Math.hypot(eye.x-point.x,eye.z-point.z);
        if(d<1.4||d>8.5||Math.abs(eye.y-point.y)>3.8||!guestVisible(mc,eye,point))return 0;
        return ParadeGuestInteraction.decorativeWave(ms,role,d);
    }
    private static final class ParadeAvatar extends PartySkinPlayer{
        private final PlayerSkin costume;private final String role;
        ParadeAvatar(ClientLevel level,String key,String role){
            super(level,new GameProfile(UUID.nameUUIDFromBytes(("parade:"+key).getBytes(StandardCharsets.UTF_8)),key.length()>16?key.substring(0,16):key));
            this.role=role;Identifier candidate=Identifier.fromNamespaceAndPath("partygames","textures/entity/parade/"+role+".png");
            final Identifier texture=Minecraft.getInstance().getResourceManager().getResource(candidate).isPresent()?candidate:Identifier.fromNamespaceAndPath("partygames","textures/entity/parade/marcher_a.png");
            costume=PlayerSkin.insecure(new ClientAsset.Texture(){public Identifier id(){return texture;}public Identifier texturePath(){return texture;}},null,null,PlayerModelType.WIDE);
        }
        @Override public PlayerSkin getSkin(){return costume==null?super.getSkin():localSkin(role,costume);}
    }
    public static void extract(LevelRenderState state){
        var c=Minecraft.getInstance();
        if(c.level!=modelWorld){MODELS.clear();modelWorld=c.level;}
        if(c.level==null||show==null||!viewerOptedIn){MODELS.clear();return;}
        LIVE_ACTORS.clear();ParadeGuestWave.beginFrame();
        if(storyMode)StoryParade.extract(state,storyTimeline,elapsed(),storyCenter());
        else {for(var actor:actors(elapsed()))renderActor(state,actor.key(),actor.role(),actor.pose(),actor.bodyYaw(),actor.pitch(),actor.swing(),actor.hat());
        PartyParadeExtraFloats.extract(state);}
        PartyParadeBoundary.extract(state);
        MODELS.keySet().retainAll(LIVE_ACTORS);
    }
    private static final Set<String> LIVE_ACTORS=new HashSet<>();
    static void renderActor(LevelRenderState state,String key,String role,ParadeTimeline.Pose p,float bodyYaw,float pitch,float swing,String hat){renderActor(state,key,role,p,bodyYaw,pitch,swing,hat,1f);}
    static void renderActor(LevelRenderState state,String key,String role,ParadeTimeline.Pose p,float bodyYaw,float pitch,float swing,String hat,float scale){
        var c=Minecraft.getInstance();if(c.level==null||!near(p))return;LIVE_ACTORS.add(key);
        try{
            PartySkinPlayer npc=MODELS.computeIfAbsent(key,id->{
                PartySkinPlayer created=new ParadeAvatar(c.level,id,role);
                created.setId(-160000-Math.floorMod(id.hashCode(),20_000));return created;
            });

            npc.setPos(p.x(),p.y(),p.z());npc.setYRot(bodyYaw);npc.yBodyRot=bodyYaw;
            var guest=guestPoses.get(key);
            npc.setYHeadRot(bodyYaw+(guest!=null?guest.headYaw():key.startsWith("boundary_cast_")?0:(float)Math.sin(elapsed()*.009)*10));npc.setXRot(pitch);npc.attackAnim=swing;
            PartyPetHats.setHat(npc,hat,"parade");
            var render=c.getEntityRenderDispatcher().extractEntity(npc,1f);
            if(render instanceof net.minecraft.client.renderer.entity.state.AvatarRenderState sizeState)sizeState.scale=Math.max(.20f,Math.min(4f,Float.isFinite(scale)?scale:1f));
            render.x=p.x();render.y=p.y();render.z=p.z();render.lightCoords=FULL_BRIGHT;render.nameTag=null;
            if(guest!=null&&render instanceof net.minecraft.client.renderer.entity.state.AvatarRenderState avatar){avatar.bodyRot=bodyYaw;avatar.yRot=guest.headYaw();avatar.xRot=pitch;ParadeGuestWave.mark(avatar,guest);}
            state.entityRenderStates.add(render);
        }catch(RuntimeException ignored){}
    }

    static record Box(float x1,float y1,float z1,float x2,float y2,float z2,int color){}
    static void add(List<Box> boxes,double x1,double y1,double z1,double x2,double y2,double z2,int color){
        boxes.add(new Box((float)x1,(float)y1,(float)z1,(float)x2,(float)y2,(float)z2,color));
    }
    private static final int WOOD=0xff885231,DARKWOOD=0xff56371f,GOLD=0xfff5c64f,CREAM=0xffeee0bd,
        RED=0xffd44450,BLACK=0xff343741,CYAN=0xff75e7f6,LIME=0xff83e348,WHITE=0xfff9f4ee,
        LAVENDER=0xffa68be8,NAVY=0xff29345b;
    private static final int[] RAINBOW={0xfffb4d8e,0xffffa53a,0xfffcde58,0xff61e29e,0xff5dc9ff,0xff9975ff};
    private static List<Box> ship(long ms){var b=new ArrayList<Box>();ParadePirateFloat.draw((x,y,z,X,Y,Z,c)->add(b,x,y,z,X,Y,Z,c),ms);return b;}
    private static List<Box> landing(long ms){
        var b=new ArrayList<Box>();
        add(b,-2.5,.10,-4.5,2.5,.42,4.5,NAVY);add(b,-2.8,.42,-4.65,2.8,.75,4.65,LAVENDER);
        add(b,-2.48,.75,-4.36,2.48,1.10,4.36,WHITE);
        for(int side=-1;side<=1;side+=2)for(int z=-4;z<=4;z++){
            double x=side*2.65;int color=RAINBOW[Math.floorMod(z+(int)(ms/180),RAINBOW.length)];
            add(b,x-.12,.78,z-.29,x+.12,1.03,z+.29,color);
        }
        // Circular landing stripe and a central H marking.
        add(b,-1.6,1.1,-2.7,1.6,1.14,.6,NAVY);
        for(int k=0;k<24;k++){double a=k*Math.PI/12,x=1.55*Math.cos(a),z=-1.08+1.55*Math.sin(a);add(b,x-.13,1.14,z-.13,x+.13,1.17,z+.13,CYAN);}
        add(b,-.65,1.17,-1.72,-.4,1.20,-.45,WHITE);add(b,.4,1.17,-1.72,.65,1.20,-.45,WHITE);add(b,-.4,1.17,-1.2,.4,1.20,-.96,WHITE);
        add(b,-2.35,.9,2.9,-1.85,1.55,3.45,LIME);add(b,1.85,.9,2.9,2.35,1.55,3.45,LIME);
        return b;
    }
    private static List<Box> rocket(long ms,boolean firing){
        var b=new ArrayList<Box>();
        // Chunky circular body, stepped pointed nose, trim, window and four fins.
        add(b,-.56,0,-.56,.56,.26,.56,NAVY);add(b,-.7,.25,-.65,.7,2.95,.65,WHITE);
        add(b,-.54,2.95,-.52,.54,3.5,.52,LAVENDER);add(b,-.33,3.5,-.32,.33,3.96,.32,RED);add(b,-.12,3.96,-.12,.12,4.17,.12,GOLD);
        add(b,-.71,.48,-.66,.71,.75,.66,LIME);add(b,-.40,1.75,.66,.40,2.4,.74,NAVY);
        add(b,-.28,1.86,.75,.28,2.30,.77,CYAN);add(b,-.17,2.12,.78,.15,2.25,.80,WHITE);
        add(b,-.25,.83,.67,.25,1.7,.73,LAVENDER);add(b,.12,1.1,.74,.19,1.27,.77,GOLD);
        add(b,-1.03,.25,-.26,-.68,.85,.26,RED);add(b,.68,.25,-.26,1.03,.85,.26,RED);
        add(b,-.25,.25,.65,.25,.85,1.0,RED);add(b,-.25,.25,-1.0,.25,.85,-.65,RED);
        if(firing){
            double s=.15*Math.sin(ms*.023);
            add(b,-.28,-.55-s,-.28,.28,0,.28,CREAM);add(b,-.19,-1.18+s,-.19,.19,-.45,.19,CYAN);add(b,-.10,-1.55-s,-.1,.10,-1.04,.1,LAVENDER);
            for(int k=0;k<12;k++){double a=ms*.007+k*2.399,d=.25+(k%3)*.18,h=-.3-k*.15;
                double x=Math.cos(a)*d,z=Math.sin(a)*d;add(b,x-.045,h,z-.045,x+.045,h+.09,z+.045,RAINBOW[k%RAINBOW.length]);}
        }
        return b;
    }
    private static List<Box> car(long ms){
        var b=new ArrayList<Box>();add(b,-.7,.12,-1.0,.7,.48,1.0,LIME);add(b,-.52,.47,-.6,.52,.70,.43,CYAN);
        add(b,-.7,.45,.5,.7,.59,1.12,WHITE);add(b,-.54,.48,-1.1,.54,.60,-.86,RED);
        for(int side=-1;side<=1;side+=2)for(int z:new int[]{-1,1}){
            double x=side*.73,zz=z*.64;add(b,x-.2,.01,zz-.29,x+.2,.45,zz+.29,BLACK);
            add(b,x-.205,.12,zz-.13,x+.205,.34,zz+.13,GOLD);
        }
        add(b,-.04,.64,-.85,.04,1.12,-.77,BLACK);add(b,-.13,1.09,-.88,.13,1.24,-.68,RED);
        return b;
    }
    private static List<Box> rift(long ms){
        var b=new ArrayList<Box>();
        // Original floating nebula gate: shimmering rainbow segments, an irregular luminous center and radial sparks.
        double turn=ms*.0018;
        for(int k=0;k<32;k++){double a=k*Math.PI/16+turn,x=3.1*Math.cos(a),y=3.1*Math.sin(a),w=.34+.1*Math.sin(k*1.8+turn);
            add(b,x-w,y-w,-.22,x+w,y+w,.22,RAINBOW[(k+(int)(ms/220))%RAINBOW.length]);
        }
        for(int k=0;k<16;k++){double a=k*Math.PI/8-turn*2,x=2.3*Math.cos(a),y=2.3*Math.sin(a);
            add(b,x-.23,y-.23,-.1,x+.23,y+.23,.1,k%2==0?CYAN:LAVENDER);
            double burst=3.5+.35*Math.sin(turn*2+k),bx=burst*Math.cos(a),by=burst*Math.sin(a);
            add(b,bx-.08,by-.08,.18,bx+.08,by+.08,.34,WHITE);
        }
        return b;
    }
    static void draw(LevelRenderContext ctx,PoseStack stack,ParadeTimeline.Pose p,List<Box> boxes){
        if(!near(p)||boxes.isEmpty())return;
        stack.pushPose();
        stack.translate(p.x(),p.y(),p.z());stack.mulPose(Axis.YP.rotationDegrees(-p.yaw()));
        ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entitySolid(CANVAS),(pose,out)->{for(var b:boxes)box(out,pose,b);});
        stack.popPose();
    }
    private static void drawPreview(LevelRenderContext ctx,PoseStack stack){
        Route r=ROUTES.get(preview);if(!sameWorld(r)||r.points().isEmpty())return;
        var first=r.points().get(0);var boxes=new ArrayList<Box>();
        if(r.points().size()==1)add(boxes,-.24,.02,-.24,.24,.08,.24,GOLD);
        else try{
            var path=new ParadeTimeline.Path(combined(r));double main=new ParadeTimeline.Path(mainPoints(r)).length();int cap=0;
            for(double d=0;d<=path.length()&&cap<140;d+=Math.max(1.5,path.length()/1000)){
                var p=path.sample(d);if(!near(p))continue;cap++;
                double x=p.x()-first.x(),y=p.y()-first.y()+.025,z=p.z()-first.z();
                add(boxes,x-.19,y,z-.19,x+.19,y+.05,z+.19,d>main?CYAN:GOLD);
            }
            for(var p:combined(r)){
                var q=new ParadeTimeline.Pose(p.x(),p.y(),p.z(),0);if(!near(q))continue;
                double x=p.x()-first.x(),y=p.y()-first.y(),z=p.z()-first.z();
                add(boxes,x-.12,y+.04,z-.12,x+.12,y+.35,z+.12,LIME);
            }
        }catch(RuntimeException ignored){}
        if(r.warpPoint()!=null){
            var p=r.warpPoint();double x=p.x()-first.x(),y=p.y()-first.y(),z=p.z()-first.z();
            if(near(new ParadeTimeline.Pose(p.x(),p.y(),p.z(),0)))add(boxes,x-.45,y+.06,z-.45,x+.45,y+.15,z+.45,CYAN);
        }
        if(boxes.isEmpty())return;
        stack.pushPose();stack.translate(first.x(),first.y(),first.z());
        ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entitySolid(CANVAS),(pose,out)->{for(var b:boxes)box(out,pose,b);});
        stack.popPose();
    }
    /** Called with the renderer's world-translated private pose stack. Geometry submissions are batched per prop. */
    public static void render(LevelRenderContext ctx,PoseStack stack){
        PartyParadeBoundary.render(ctx,stack);
        if(!preview.isBlank())drawPreview(ctx,stack);
        if(PartyParadeFinale.arrivalPreview())PartyParadeFinale.render(ctx,stack);
        if(!viewerOptedIn||show==null||timeline==null)return;long ms=elapsed();if(ms<0)return;
        if(storyMode){StoryParade.render(ctx,stack,storyTimeline,ms,storyCenter());return;}
        var vessel=poseAt(ms,SHIP_OFFSET);if(vessel!=null)draw(ctx,stack,vessel.local(0,.08*Math.sin(ms*.0042),0),ship(ms));
        var pad=poseAt(ms,FINALE_OFFSET);
        if(pad!=null&&near(pad)){
            var f=ParadeTimeline.finale(finaleProgress(ms));
            draw(ctx,stack,pad,landing(ms));
            if(f.rocketVisible())draw(ctx,stack,pad.local(0,1.10+f.rocketLift(),f.rocketForward()),rocket(ms,f.progress()<.23||f.progress()>=.84));
            if(f.carVisible())draw(ctx,stack,pad.local(f.carSide(),.10,f.carForward()),car(ms));
            if(f.riftVisible())draw(ctx,stack,pad.local(0,1.10+f.riftLift()+1.9,3),rift(ms));
        }
        PartyParadeExtraFloats.render(ctx,stack);
        PartyParadeFinale.render(ctx,stack);
    }
    private static void box(VertexConsumer o,PoseStack.Pose p,Box b){
        float x=b.x1(),y=b.y1(),z=b.z1(),X=b.x2(),Y=b.y2(),Z=b.z2();int c=b.color();
        face(o,p,x,y,Z,X,y,Z,X,Y,Z,x,Y,Z,0,0,1,c);
        face(o,p,X,y,z,x,y,z,x,Y,z,X,Y,z,0,0,-1,c);
        face(o,p,x,y,z,x,y,Z,x,Y,Z,x,Y,z,-1,0,0,c);
        face(o,p,X,y,Z,X,y,z,X,Y,z,X,Y,Z,1,0,0,c);
        face(o,p,x,Y,Z,X,Y,Z,X,Y,z,x,Y,z,0,1,0,c);
        face(o,p,x,y,z,X,y,z,X,y,Z,x,y,Z,0,-1,0,c);
    }
    private static void face(VertexConsumer o,PoseStack.Pose p,float x1,float y1,float z1,float x2,float y2,float z2,
        float x3,float y3,float z3,float x4,float y4,float z4,float nx,float ny,float nz,int c){
        vertex(o,p,x1,y1,z1,0,1,nx,ny,nz,c);vertex(o,p,x2,y2,z2,1,1,nx,ny,nz,c);
        vertex(o,p,x3,y3,z3,1,0,nx,ny,nz,c);vertex(o,p,x4,y4,z4,0,0,nx,ny,nz,c);
    }
    private static void vertex(VertexConsumer o,PoseStack.Pose p,float x,float y,float z,float u,float v,float nx,float ny,float nz,int c){
        o.addVertex(p,x,y,z).setColor(c).setUv(u,v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(p,nx,ny,nz);
    }
}

