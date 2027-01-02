package uk.bendiebuildstudios.partygames;

import com.google.gson.*;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.io.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

/** Client-only, reference-derived night show. All lights are drawn virtual geometry, not real entities or hardware. */
public final class PartyNightShow {
    private static final long COUNTDOWN=4000,END=NightShowFrames.END_MS;
    private static final int FULL_BRIGHT=15728880,MAX_CELLS=4096,MAX_HD_CELLS=16384,MAX_SURFACE_CELLS=36000;
    private static final java.nio.file.Path BUDGET_PREF=net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("partygames-tower-budget.txt");
    private static int surfaceTileBudget=readBudgetPreference();
    private static boolean coverageDiscovery;
    private static int fullBaselineTiles=-1,fullAddedTiles,fullSkippedFaces;
    private record ProtectedBaseline(PartyNightShowSetup.Stage stage,Object world,TowerSurveyModel.WorldView survey,int width,int height,int budget,List<Cell> tiles,Set<Long> missing){}
    private static ProtectedBaseline protectedBaseline;
    private static boolean fullCoverage=false,faceEnhance=true;
    private static String budgetLabel(){return fullCoverage?"FULL (safe additive; base "+surfaceTileBudget+(fullBaselineTiles<0?"":", retained "+fullBaselineTiles+", added "+fullAddedTiles+", omitted faces "+fullSkippedFaces)+")":Integer.toString(surfaceTileBudget);}
    private static int readBudgetPreference(){
        try{return TowerCoverageBudget.standardPreference(java.nio.file.Files.isRegularFile(BUDGET_PREF)?java.nio.file.Files.readString(BUDGET_PREF):null);}
        catch(Exception e){return MAX_SURFACE_CELLS;}
    }
    private static boolean saveBudgetPreference(int value){
        java.nio.file.Path tmp=null;
        try{
            java.nio.file.Files.createDirectories(BUDGET_PREF.getParent());
            tmp=java.nio.file.Files.createTempFile(BUDGET_PREF.getParent(),"tower-budget-",".tmp");
            java.nio.file.Files.writeString(tmp,Integer.toString(value));
            try{java.nio.file.Files.move(tmp,BUDGET_PREF,java.nio.file.StandardCopyOption.ATOMIC_MOVE,java.nio.file.StandardCopyOption.REPLACE_EXISTING);}
            catch(java.nio.file.AtomicMoveNotSupportedException e){java.nio.file.Files.move(tmp,BUDGET_PREF,java.nio.file.StandardCopyOption.REPLACE_EXISTING);}
            return true;
        }catch(Exception e){return false;}
        finally{if(tmp!=null)try{java.nio.file.Files.deleteIfExists(tmp);}catch(Exception ignored){}}
    }
    private static int[] surfaceCounts(int[] desired,int slots,int existing){return fullCoverage?TowerCoverageBudget.refinement(desired,existing,TowerDetailAtlas.CAPACITY):TowerPerspectiveProjection.budget(desired,slots);}
    static int faceEnhance(int requested,FabricClientCommandSource src){if(requested!=0){faceEnhance=requested==2;detailStage=null;detailBucket=-1;}return feedback(src,"Tower character color enhancement: "+(faceEnhance?"ON":"OFF")+". Original dark regions and calibration retained.",true);}
    static int tileBudget(int requested,FabricClientCommandSource src){
        if(requested!=0){
            if(stage!=null||pending!=null)return feedback(src,"Stop the show before changing the tile budget.",false);
            if(requested<0){
                if(!fullCoverage&&previewCellsStage!=null&&!previewCells.isEmpty()&&projectionPreviewWorld==Minecraft.getInstance().level)
                    protectedBaseline=new ProtectedBaseline(previewCellsStage,projectionPreviewWorld,previewSurveyView,previewGridW,previewGridH,surfaceTileBudget,previewCells,Set.copyOf(missingMarkerChunks));
                fullCoverage=true;
            }
            else{
                int value=Math.max(MAX_SURFACE_CELLS,Math.min(48000,requested));
                if(!saveBudgetPreference(value))return feedback(src,"Could not save local budget preference; previous mode retained.",false);
                surfaceTileBudget=value;fullCoverage=false;protectedBaseline=null;
            }
            invalidateProjectionGeometry();
        }
        return feedback(src,fullCoverage?"Tower budget FULL (safe additive diagnostic): exact "+surfaceTileBudget+" standard geometry retained, then missing faces prioritized within the detail atlas. Full is session-only; /ashow budget 36000 restores and saves the known-good standard budget. No calibration, masks or world changes.":"Tower tile budget: "+surfaceTileBudget+" (plus up to "+TowerSideProjection.SIDE_RESERVE+" supplemental side tiles). Explicit numeric choices are saved locally; FULL is session-only. Re-preview to compare.",true);
    }
    private static final String TRACK="events/nightshow_avengers";
    private static final Identifier CANVAS=Identifier.fromNamespaceAndPath("partygames","textures/misc/nightshow_white.png");
    private static final Set<String> RETIRED=new LinkedHashSet<>();
    private static NightShowFrames.Data data;
    private static NightShowFrames.Data rawReference;
    private static NightShowFireworks.Track fireworkTrack=NightShowFireworks.Track.EMPTY;
    private static CompletableFuture<NightShowFireworks.Loaded> loading;
    private static PartyNightShowSetup.Stage stage;
    private static Pending pending;
    private static Object world;
    private static String session="",owner="",ignored="";
    private static boolean shared,remote,audioAttempted,reduced;
    private static Object personalNightConnection;
    private static boolean personalNightActive;
    private static final java.nio.file.Path NIGHT_PREF=net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("partygames-night-show-autonight.txt");
    private static boolean personalNightEnabled=readNightPreference();
    static boolean autoNightEnabled(){return personalNightEnabled;}
    private static boolean readNightPreference(){try{return !java.nio.file.Files.exists(NIGHT_PREF)||!java.nio.file.Files.readString(NIGHT_PREF).trim().equalsIgnoreCase("off");}catch(Exception e){return true;}}
    private static void setNightPreference(boolean value){personalNightEnabled=value;try{java.nio.file.Files.writeString(NIGHT_PREF,value?"on":"off");}catch(Exception ignored){}if(!value)leaveWatchArea();}
    private static void leaveWatchArea(){Object previous=personalNightConnection;personalNightConnection=null;personalNightActive=false;var c=Minecraft.getInstance();if(previous!=null&&c.getSingleplayerServer()==null&&c.player!=null&&c.player.connection==previous){try{c.player.connection.sendCommand("ptime reset");}catch(RuntimeException ignored){}}}
    private static void watchArea(){
        var c=Minecraft.getInstance();var v=stage==null?null:stage.viewer();
        if(!personalNightEnabled||c.getSingleplayerServer()!=null||v==null||c.player==null||world!=c.level){leaveWatchArea();return;}
        boolean inside=Math.abs(c.player.getY()-v.y())<=24&&Math.pow(c.player.getX()-v.x(),2)+Math.pow(c.player.getZ()-v.z(),2)<=Math.pow(stage.watchRadius(),2);
        if(personalNightConnection!=null&&personalNightConnection!=c.player.connection)leaveWatchArea();
        if(inside&&(personalNightConnection==null||!personalNightActive)){
            try{c.player.connection.sendCommand("ptime night");personalNightConnection=c.player.connection;personalNightActive=true;}catch(RuntimeException ignored){}
        }else if(!inside&&personalNightConnection==c.player.connection&&personalNightActive){
            // Explicit daytime makes the exit visible even if the server's natural time is already night.
            try{c.player.connection.sendCommand("ptime day");personalNightActive=false;}catch(RuntimeException ignored){}
        }
    }
    public static LiteralArgumentBuilder<FabricClientCommandSource> autoNightCommand(){return ClientCommands.literal("autonight").then(ClientCommands.literal("on").executes(c->{setNightPreference(true);return feedback(c.getSource(),"Personal night mode enabled for this client.",true);})).then(ClientCommands.literal("off").executes(c->{setNightPreference(false);return feedback(c.getSource(),"Personal night mode disabled for this client.",true);}));}
    private static long startAt,sequence,lastSequence;
    private static int ticks,pairIndex=-1;
    private static NightShowFrames.Pair pair;
    private static ShowSound sound;
    private static List<Cell> cells=List.of();
    private static String projectionPreviewName="";private static Object projectionPreviewWorld;
    private static long projectionPreviewMs=-1;
    private static boolean dronePreviewOnly;
    private static PartyNightShowSetup.Stage previewCellsStage;
    private static TowerSurveyModel.WorldView previewSurveyView;
    private static List<Cell> previewCells=List.of();
    private static int previewGridW,previewGridH;
    private static float previewPlane;
    private static PartyNightShowSetup.Stage previewCoverageStage;private static long previewCoverageMs=Long.MIN_VALUE;
    private static float sampledPlane;
    private static TowerShowBeams.Plan activeBeamPlan;
    private static String preshowPreviewName="";private static Object preshowPreviewWorld;private static PartyNightShowSetup.Stage remotePreshow,preCacheStage;private static Object preCacheWorld;private static long preRetry;
    private static List<ScanEdge> preEdges=List.of();private static TowerPreshowLighting.Plan prePlan=new TowerPreshowLighting.Plan(List.of());
    private record Pending(PartyNightShowSetup.Stage stage,Object world,boolean practice){}
    private record Cell(float x,float y,float z,float halfW,float halfH,int pixel,float nx,float nz,float ny,TowerPerspectiveProjection.Face face,boolean extra){Cell(float x,float y,float z,float halfW,float halfH,int pixel,float nx,float nz,float ny){this(x,y,z,halfW,halfH,pixel,nx,nz,ny,null,false);}Cell(float x,float y,float z,float halfW,float halfH,int pixel,float nx,float nz){this(x,y,z,halfW,halfH,pixel,nx,nz,0,null,false);}Cell(float x,float y,float z,float halfW,float halfH,int pixel){this(x,y,z,halfW,halfH,pixel,Float.NaN,Float.NaN,0,null,false);}}
    private PartyNightShow(){}

    private static int feedback(FabricClientCommandSource src,String message,boolean ok){
        src.sendFeedback(Component.literal((ok?"§a":"§c")+message));return ok?1:0;
    }
    private static void notice(String message){
        if(coverageDiscovery)return;
        var c=Minecraft.getInstance();if(c.player!=null)c.player.sendSystemMessage(Component.literal("§b"+message));
    }
    private static boolean hasProjection(PartyNightShowSetup.Stage s){return s!=null&&s.width()>=2&&s.height()>=2&&(s.projection().perspective()!=null||s.projection().angle()!=null||!s.facade().isEmpty());}
    private static boolean inWorld(PartyNightShowSetup.Stage s){
        var c=Minecraft.getInstance();return s!=null&&c.level!=null&&s.dimension().equals(c.level.dimension().toString())&&s.worldKey().equals(PartyNightShowSetup.scope());
    }
    public static LiteralArgumentBuilder<FabricClientCommandSource> startCommand(){return ClientCommands.literal("start")
        .requires(s->PartyGamesClient.authorizedDeveloper())
        .executes(c->request(c.getSource(),null,false))
        .then(ClientCommands.argument("name",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(PartyNightShowSetup.names(),b)).executes(c->request(c.getSource(),StringArgumentType.getString(c,"name"),false)));}
    public static LiteralArgumentBuilder<FabricClientCommandSource> scheduleCommand(){return scheduleRoot("schedule");}
    public static LiteralArgumentBuilder<FabricClientCommandSource> announceCommand(){return scheduleRoot("announce");}
    private static LiteralArgumentBuilder<FabricClientCommandSource> scheduleRoot(String command){
        var root=ClientCommands.literal(command).requires(s->PartyGamesClient.authorizedDeveloper()).executes(c->schedule(c.getSource(),null,ShowSchedule.DEFAULT_MINUTES));
        var duration=ClientCommands.argument("minutes",IntegerArgumentType.integer(1,ShowSchedule.MAX_MINUTES))
            .executes(c->schedule(c.getSource(),null,IntegerArgumentType.getInteger(c,"minutes")))
            .then(ClientCommands.argument("name",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(PartyNightShowSetup.names(),b)).executes(c->schedule(c.getSource(),StringArgumentType.getString(c,"name"),IntegerArgumentType.getInteger(c,"minutes"))));
        root.then(duration);
        root.then(ClientCommands.literal("minutes").then(ClientCommands.argument("minutes",IntegerArgumentType.integer(1,ShowSchedule.MAX_MINUTES))
            .executes(c->schedule(c.getSource(),null,IntegerArgumentType.getInteger(c,"minutes")))
            .then(ClientCommands.argument("name",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(PartyNightShowSetup.names(),b)).executes(c->schedule(c.getSource(),StringArgumentType.getString(c,"name"),IntegerArgumentType.getInteger(c,"minutes"))))));
        root.then(ClientCommands.argument("name",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(PartyNightShowSetup.names(),b)).executes(c->schedule(c.getSource(),StringArgumentType.getString(c,"name"),ShowSchedule.DEFAULT_MINUTES)));
        return root;
    }
    public static LiteralArgumentBuilder<FabricClientCommandSource> cancelScheduleCommand(){return ClientCommands.literal("cancelschedule")
        .requires(s->PartyGamesClient.authorizedDeveloper())
        .executes(c->ShowSchedule.cancel("tower",c.getSource()));}
    public static LiteralArgumentBuilder<FabricClientCommandSource> skipTimerCommand(){return ClientCommands.literal("skiptimer")
        .requires(s->PartyGamesClient.authorizedDeveloper())
        .executes(c->ShowSchedule.skip("tower",c.getSource()));}
    static int scheduleFromShortcut(FabricClientCommandSource src,String name,int minutes){
        if(!PartyGamesClient.authorizedDeveloper())return feedback(src,"Developer access is restricted.",false);
        return schedule(src,name,minutes);
    }
    private static int schedule(FabricClientCommandSource src,String name,int minutes){
        var selected=name==null?PartyNightShowSetup.current():PartyNightShowSetup.named(name);
        if(!inWorld(selected))return feedback(src,"Select or create a show stage in this world first.",false);
        if(!hasProjection(selected))return feedback(src,"Map and scan the building facade before scheduling.",false);
        if(selected.warp().isBlank())return feedback(src,"Set the arrival warp with /amap show warp "+selected.name()+" <warp> first.",false);
        var viewer=selected.viewer();
        if(viewer==null)return feedback(src,"Set the audience circle center with /amap show viewer "+selected.name()+" first.",false);
        int result=ShowSchedule.schedule("tower","Avengers: Power the Night",selected.name(),selected.warp(),minutes,src,()->{
            if(stage!=null||pending!=null||PartyStageShow.active()||PartyParade.active()){notice("The scheduled night show could not start because another show is running.");return;}
            request(src,selected.name(),false);
        },payload->{String phase=payload.get("showSchedule").getAsString(),id=payload.get("id").getAsString();
            if(phase.equals("announce")){var preparation=TowerShowPreparation.planForSchedule(selected);TowerShowPreparation.attach(payload,preparation);if(preparation!=null)TowerShowPreparation.announcement(id,selected.name(),preparation,payload.get("due").getAsLong(),null);else notice("No enabled verified survey preparation saved for "+selected.name()+". Configure /amap show prepareoverlay set "+selected.name()+" <captured.csv.gz> <baseline.csv.gz> or remember an active verified pair.");}else if(phase.equals("starting"))TowerShowPreparation.starting(id);else if(phase.equals("cancel"))TowerShowPreparation.end(id);
            ShowSchedule.circlePayload(payload,viewer.x(),viewer.y(),viewer.z(),selected.watchRadius());if(selected.preshow()&&"announce".equals(phase)){var p=PartyNightShowSetup.encodeStage(selected);p.remove("projectionMarkers");p.remove("projectionMarkersRadius");p.remove("projectionMarkersOnly");payload.add("preshowStage",p);}PartyGamesRelayClient.sendNightShowEvent(payload);TowerShowPreparation.publicSchedule(payload);});
        if(result>0)ShowSchedule.setCircle("tower",viewer.x(),viewer.y(),viewer.z(),selected.watchRadius());
        return result;
    }
    public static LiteralArgumentBuilder<FabricClientCommandSource> testCommand(){return ClientCommands.literal("test")
        .requires(s->PartyGamesClient.authorizedDeveloper())
        .executes(c->request(c.getSource(),null,true))
        .then(ClientCommands.argument("name",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(PartyNightShowSetup.names(),b)).executes(c->request(c.getSource(),StringArgumentType.getString(c,"name"),true)));}
    public static LiteralArgumentBuilder<FabricClientCommandSource> stopCommand(){return ClientCommands.literal("stop")
        .executes(c->{ShowSchedule.clearCircle("tower");if(pending==null&&stage==null){if(!ShowSchedule.scheduledId("tower").isBlank())return ShowSchedule.cancel("tower",c.getSource());TowerShowPreparation.endPlayback();clearPreshowPreview();PartyNightShowHideArea.hidePreview();return feedback(c.getSource(),"No night show running; any hide preview restored.",true);}
            if(stage!=null){if(shared&&!remote)publish(false);else if(remote)ignored=session;clear();}pending=null;TowerShowPreparation.endPlayback();
            return feedback(c.getSource(),"Night show stopped on this client.",true);});}
    public static LiteralArgumentBuilder<FabricClientCommandSource> statusCommand(){return ClientCommands.literal("status")
        .executes(c->feedback(c.getSource(),stage!=null?"Show "+stage.name()+" ("+Math.max(0,elapsed()/1000)+" / "+(END+TowerHulkFinale.DURATION_MS)/1000+" s)":
            pending!=null?"Reference data loading.":"Night show idle.",true));}
    public static LiteralArgumentBuilder<FabricClientCommandSource> effectsCommand(){return ClientCommands.literal("effects")
        .then(ClientCommands.literal("low").executes(c->{reduced=true;return feedback(c.getSource(),"Reduced night show effects.",true);}))
        .then(ClientCommands.literal("full").executes(c->{reduced=false;return feedback(c.getSource(),"Full night show effects.",true);}));}
    private static int request(FabricClientCommandSource source,String name,boolean practice){
        var c=Minecraft.getInstance();var selected=name==null?PartyNightShowSetup.current():PartyNightShowSetup.named(name);
        if(!inWorld(selected))return feedback(source,"Select or create a show stage in this world first.",false);
        if(!hasProjection(selected))return feedback(source,"Mark pos1 and pos2, then scan the building facade before starting.",false);
        if(!practice&&PartyGamesRelayClient.isConnected()&&!PartyGamesRelayClient.isHost())
            return feedback(source,"The party host starts the shared show. Use /amap show test for a local rehearsal.",false);
        if(stage!=null){if(shared&&!remote)publish(false);clear();}
        if(!practice&&!TowerShowPreparation.activeFor(selected.name()))TowerShowPreparation.announcement(UUID.randomUUID().toString(),selected.name(),TowerShowPreparation.planForSchedule(selected),System.currentTimeMillis(),null);
        clearPreshowPreview();hideProjectionPreview();PartyNightShowSetup.hideAlignmentOutline();pending=new Pending(selected,c.level,practice);ensureData();
        if(data!=null){beginPending();return feedback(source,"Night show starts in four seconds.",true);}
        return feedback(source,"Loading the installed night show reference.",true);
    }
    private static java.nio.file.Path fireworksPath(){return net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("partygames-nightshow-fireworks.tsv");}
    static LiteralArgumentBuilder<FabricClientCommandSource> fireworksCommand(){
        var root=ClientCommands.literal("fireworks").requires(s->PartyGamesClient.authorizedDeveloper());
        root.executes(c->feedback(c.getSource(),java.nio.file.Files.isRegularFile(fireworksPath())?"Bundled verified firework zones plus local additions are used. /ashow fireworks reload after edits.":"Bundled visually verified firework zones active; additional local cues optional. Uncertain points are retained.",true));
        root.then(ClientCommands.literal("reload").executes(c->{
            if(stage!=null||pending!=null||loading!=null)return feedback(c.getSource(),"Stop the show and wait for reference loading first.",false);
            hideProjectionPreview();data=null;rawReference=null;fireworkTrack=NightShowFireworks.Track.EMPTY;ensureData();return feedback(c.getSource(),"Reloading reference and local firework cue sheet.",true);
        }));
        root.then(ClientCommands.literal("template").executes(c->{
            try{var path=fireworksPath();if(java.nio.file.Files.exists(path))return feedback(c.getSource(),"Cue sheet already exists; not overwritten.",false);
                java.nio.file.Files.writeString(path,"NIGHTSHOW_FIREWORKS_V1\n# point,frame,index\n# region,first-ms,last-ms,min-x,min-y,max-x,max-y\n# burst,start-ms,duration-ms,x,y,radius,count,RRGGBB,SPHERE|FAN|COMETS\n",java.nio.file.StandardOpenOption.CREATE_NEW);
                return feedback(c.getSource(),"Created config/partygames-nightshow-fireworks.tsv. Only add visually verified cues.",true);
            }catch(IOException e){return feedback(c.getSource(),"Could not create cue template.",false);}
        }));
        root.then(ClientCommands.literal("diagnostic").then(ClientCommands.argument("seconds",IntegerArgumentType.integer(0,582)).executes(c->{
            if(rawReference==null){ensureData();return feedback(c.getSource(),"Loading reference; repeat diagnostic once loaded.",false);}
            int seconds=IntegerArgumentType.getInteger(c,"seconds");
            try{var path=fireworksPath().resolveSibling("partygames-nightshow-frame-"+seconds+"-"+System.currentTimeMillis()+".csv");
                java.nio.file.Files.writeString(path,NightShowFireworks.diagnostic(rawReference,seconds*1000L),java.nio.file.StandardOpenOption.CREATE_NEW);
                return feedback(c.getSource(),"Saved raw point indices and coordinates to config/"+path.getFileName(),true);
            }catch(IOException e){return feedback(c.getSource(),"Could not save raw point diagnostic.",false);}
        })));
        return root;
    }
    private static void ensureData(){
        if(data!=null||loading!=null)return;
        var resources=Minecraft.getInstance().getResourceManager();
        loading=CompletableFuture.supplyAsync(()->{
            var inputs=new ArrayList<InputStream>();
            try{
                // The visual decoder may publish independently compressed chunks to bound packaging size.
                for(int i=0;i<96;i++){
                    var id=Identifier.fromNamespaceAndPath("partygames",String.format(Locale.ROOT,"nightshow/reference-%02d.mpv1.gz",i));
                    var resource=resources.getResource(id);if(resource.isEmpty())break;
                    inputs.add(resource.get().open());
                }
                if(inputs.isEmpty()){
                    var resource=resources.getResource(Identifier.fromNamespaceAndPath("partygames","nightshow/reference.mpv1.gz"));
                    if(resource.isPresent())inputs.add(resource.get().open());
                }
                var result=NightShowFrames.read(inputs);
                if((long)result.frames().size()*result.period()<END-250||((long)result.frames().size()-1)*result.period()>END+1000)
                    throw new IOException("Incomplete night show reference");
                // Verified regions are from the exact supplied 583-second premiere video.
                NightShowFireworks.Loaded baseline=NightShowFireworks.unclassified(result);
                NightShowFireworks.Sheet verified=new NightShowFireworks.Sheet(List.of(),List.of(),List.of());
                var bundled=resources.getResource(Identifier.fromNamespaceAndPath("partygames","nightshow/fireworks-verified.tsv"));
                if(bundled.isPresent())try(var cueInput=bundled.get().open()){
                    verified=NightShowFireworks.read(cueInput);
                    baseline=NightShowFireworks.apply(result,verified);
                }catch(IOException|RuntimeException error){Minecraft.getInstance().execute(()->notice("Bundled fireworks cues invalid; original points retained."));}
                var cuePath=fireworksPath();
                if(java.nio.file.Files.isRegularFile(cuePath))try(var cueInput=java.nio.file.Files.newInputStream(cuePath)){
                    return TowerVerifiedCueCorrections.apply(NightShowFireworks.apply(result,NightShowFireworks.merge(verified,NightShowFireworks.read(cueInput))));
                }catch(IOException|RuntimeException error){Minecraft.getInstance().execute(()->notice("Local fireworks additions invalid; bundled corrections retained. Check the cue file."));}
                return TowerVerifiedCueCorrections.apply(baseline);
            }catch(IOException e){throw new java.util.concurrent.CompletionException(e);}
            finally{for(var in:inputs)try{in.close();}catch(IOException ignored){}}
        });
    }
    private static void beginPending(){
        var p=pending;pending=null;if(p==null||p.world()!=Minecraft.getInstance().level||!inWorld(p.stage()))return;
        if(!p.practice()&&PartyGamesRelayClient.isConnected()&&!PartyGamesRelayClient.isHost()){notice("Only the party host can start the shared show.");return;}
        install(p.stage(),UUID.randomUUID().toString(),System.currentTimeMillis()+COUNTDOWN,false,
            !p.practice()&&PartyGamesRelayClient.isConnected(),PartyGamesRelayClient.playerId());
        publish(true);
    }
    private static void install(PartyNightShowSetup.Stage next,String id,long start,boolean guest,boolean party,String host){
        clear();stage=next;session=id;startAt=start;remote=guest;shared=party;owner=host;TowerShowPreparation.playback(next.name());
        world=Minecraft.getInstance().level;
        if(!guest)PartyNightShowSetup.rememberPlayed(next);
        var mc=Minecraft.getInstance();
        if(personalNightEnabled&&mc.player!=null){var prior=ShowSchedule.takeCircleConnection("tower");if(prior!=null&&prior.connection()==mc.player.connection){personalNightConnection=prior.connection();personalNightActive=prior.night();}}
        PartyNightShowHideArea.start(next);if(!guest)TowerShowPreparation.publicPlayback(next.name(),id,start);audioAttempted=false;sequence=lastSequence=0;ticks=0;pairIndex=-1;
        ensureData();if(data!=null)buildCells();
    }
    private static boolean publicRemote;private static String publicScheduleId="";
    static void receivePublicPlayback(String actor,String schedule,String id,String name,long start){
        if(stage!=null||pending!=null||PartyStageShow.active()||PartyParade.active())return;
        var next=PartyNightShowSetup.named(name);if(!inWorld(next)||!hasProjection(next))return;
        install(next,id,start,true,false,actor);publicRemote=true;publicScheduleId=schedule;
    }
    static void endPublicPlayback(String actor,String schedule){if(publicRemote&&owner.equals(actor)&&publicScheduleId.equals(schedule))clear();}
    private static long elapsed(){return System.currentTimeMillis()-startAt;}
    public static boolean visible(){return stage!=null&&data!=null||projectionPreviewVisible()||preshowStage()!=null;}
    static String ashowRunningName(){return stage!=null?stage.name():pending!=null?pending.stage().name():"";}
    static List<String> ashowPreviewNames(){
        var names=new LinkedHashSet<String>();if(projectionPreviewVisible())names.add(projectionPreviewName);
        if(preshowPreviewWorld==Minecraft.getInstance().level&&!preshowPreviewName.isBlank())names.add(preshowPreviewName);
        return List.copyOf(names);
    }
    static boolean ashowHidePreview(String name){
        boolean stopped=false;if(projectionPreviewVisible()&&projectionPreviewName.equalsIgnoreCase(name)){hideProjectionPreview();stopped=true;}
        if(preshowPreviewWorld==Minecraft.getInstance().level&&preshowPreviewName.equalsIgnoreCase(name)){clearPreshowPreview();stopped=true;}
        return stopped;
    }
    public static boolean active(){return stage!=null;}
    private static void retire(String id){if(id==null||id.isEmpty())return;RETIRED.add(id);while(RETIRED.size()>32)RETIRED.remove(RETIRED.iterator().next());}
    private static void clear(){
        TowerHulkFinaleRenderer.clear();
        if(stage!=null){TowerShowPreparation.endPlayback();if(!remote)TowerShowPreparation.publicFinish();}
        if(!remote&&stage!=null)PartyNightShowSetup.preserveAfterPlayback(stage);
        PartyNightShowHideArea.stop();leaveWatchArea();retire(session);if(sound!=null){try{Minecraft.getInstance().getSoundManager().stop(sound);}catch(RuntimeException ignored){}sound=null;}
        stage=null;world=null;session=owner="";shared=remote=publicRemote=false;publicScheduleId="";pair=null;pairIndex=-1;cells=List.of();activeBeamPlan=null;
    }
    private static void publish(boolean active){
        if(!shared||remote||stage==null||!PartyGamesRelayClient.isHost())return;
        var payload=new JsonObject();payload.addProperty("session",session);payload.addProperty("active",active);
        payload.addProperty("seq",++sequence);payload.addProperty("elapsed",elapsed());
        if(active){payload.add("stage",PartyNightShowSetup.encodeStage(stage));TowerShowPreparation.attach(payload,TowerShowPreparation.plan(stage));}
        PartyGamesRelayClient.sendNightShowEvent(payload);
    }
    private static boolean host(String actor){return PartyGamesRelayClient.players().stream().anyMatch(p->p.host()&&p.id().equals(actor));}
    public static void receive(String actor,JsonObject message){
        if(ShowSchedule.receive("tower",actor,message)){
            try{if(message!=null&&actor!=null&&!actor.equals(PartyGamesRelayClient.playerId())&&host(actor)){
                TowerShowPreparation.receive(actor,message);
                String phase=message.get("showSchedule").getAsString();if("announce".equals(phase)&&message.has("preshowStage")&&ShowSchedule.scopedCircle("tower")){
                    var next=PartyNightShowSetup.decodeStage(message.getAsJsonObject("preshowStage"));
                    if(next.preshow()&&next.name().equals(ShowSchedule.scheduledName("tower"))&&inWorld(next))remotePreshow=next;
                }else if("cancel".equals(phase)||"starting".equals(phase))remotePreshow=null;
            }}catch(RuntimeException ignored){}return;
        }
        if(actor==null||actor.equals(PartyGamesRelayClient.playerId())||!PartyGamesRelayClient.isConnected()||!host(actor)||message==null)return;
        try{
            String id=message.get("session").getAsString();UUID.fromString(id);
            if(RETIRED.contains(id)||ignored.equals(id)||publicRemote&&session.equals(id))return;
            long seq=message.get("seq").getAsLong();if(seq<=0||seq>1_000_000)return;
            boolean same=stage!=null&&remote&&session.equals(id)&&owner.equals(actor);
            if(same&&seq<=lastSequence)return;
            if(!message.get("active").getAsBoolean()){if(same)clear();else retire(id);return;}
            long age=message.get("elapsed").getAsLong();
            long now=System.currentTimeMillis(),corrected=NightShowFrames.reconcileStart(startAt,now,age,!same);
            if(!same){
                if(stage!=null&&!remote)return;var next=PartyNightShowSetup.decodeStage(message.getAsJsonObject("stage"));
                if(!inWorld(next)||!hasProjection(next))return;
                if(!TowerShowPreparation.activeFor(next.name())&&PartyGamesRelayClient.isVerifiedDeveloper(actor)&&message.has("preparation"))TowerShowPreparation.directPlayback(id,next.name(),message.getAsJsonObject("preparation"),actor);
                pending=null;install(next,id,corrected,true,true,actor);
            }else startAt=corrected;
            lastSequence=seq;
        }catch(RuntimeException ignored){}
    }
    private static final class ShowSound extends AbstractTickableSoundInstance {
        final String id=session;
        ShowSound(){
            super(SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath("partygames",TRACK)),SoundSource.RECORDS,RandomSource.create());
            looping=false;relative=true;attenuation=SoundInstance.Attenuation.NONE;volume=1;pitch=1;x=y=z=0;
        }
        @Override public void tick(){if(stage==null||!session.equals(id)||elapsed()>END+500)stop();}
    }
    private static void audio(long ms){
        if(audioAttempted||ms<0)return;audioAttempted=true;
        // The sound manager has no seek API. Never start the full soundtrack off-time for a late viewer.
        if(ms>900)return;
        if(Minecraft.getInstance().getResourceManager().getResource(Identifier.fromNamespaceAndPath("partygames","sounds/"+TRACK+".ogg")).isEmpty())return;
        try{sound=new ShowSound();Minecraft.getInstance().getSoundManager().play(sound);}catch(RuntimeException ignored){}
    }
    public static void tick(){
        var c=Minecraft.getInstance();TowerShowPreparation.tick();
        if(projectionPreviewWorld!=c.level||stage!=null)hideProjectionPreview();
        if(preshowPreviewWorld!=c.level||stage!=null){preshowPreviewName="";preshowPreviewWorld=null;}if(remotePreshow!=null&&(!inWorld(remotePreshow)||!remotePreshow.name().equals(ShowSchedule.scheduledName("tower"))))remotePreshow=null;
        if(pending!=null&&pending.world()!=c.level)pending=null;
        if(loading!=null&&loading.isDone()){
            try{var loaded=loading.join();rawReference=loaded.raw();data=loaded.drones();fireworkTrack=loaded.track();}catch(RuntimeException e){
                if(pending!=null||stage!=null||projectionPreviewMs>=0)notice("Night show reference could not be loaded.");
                pending=null;ShowSchedule.clearCircle("tower");TowerShowPreparation.endPlayback();if(stage!=null){if(shared&&!remote)publish(false);clear();}
            }finally{loading=null;}
            if(data!=null){if(stage!=null)buildCells();if(pending!=null)beginPending();}
        }
        if(stage==null){overlayGeometryDirty=false;leaveWatchArea();return;}
        if(c.level==null||world!=c.level||shared&&!PartyGamesRelayClient.isConnected()||
            remote&&(publicRemote?!PartyExperienceRelay.directPeer(owner):!host(owner))||shared&&!remote&&!PartyGamesRelayClient.isHost()){
            clear();return;
        }
        if(overlayGeometryDirty){overlayGeometryDirty=false;if(data!=null)buildCells();}
        long ms=elapsed();
        if(ms>=END+TowerHulkFinale.DURATION_MS){if(!remote)publish(false);clear();notice("Night show finished.");return;}
        watchArea();
        if(ms>=END){TowerHulkFinaleRenderer.tick(session,ms-END,near(stage));if(!remote&&++ticks>=80){ticks=0;publish(true);}return;}
        // Clock/audio remain tied to the supplied soundtrack even if the graphics file is loading.
        audio(ms);
        if(data!=null&&ms>=0){
            int index=data.index(ms);
            if(index!=pairIndex){
                pair=NightShowFrames.pair(data.frames().get(index),data.frames().get(Math.min(index+1,data.frames().size()-1)));
                pairIndex=index;
            }
        }
        if(!remote&&++ticks>=80){ticks=0;publish(true);}
    }

    public static void hideProjectionPreview(){protectedBaseline=null;projectionPreviewName="";projectionPreviewWorld=null;projectionPreviewMs=-1;dronePreviewOnly=false;previewCellsStage=null;previewCoverageStage=null;previewCoverageMs=Long.MIN_VALUE;previewSurveyView=null;previewCells=List.of();}
    private static boolean projectionPreviewVisible(){return !projectionPreviewName.isBlank()&&projectionPreviewWorld==Minecraft.getInstance().level;}
    static int projectionPreview(String name,FabricClientCommandSource src,long time){return startPreview(name,src,time,false);}
    static int dronePreview(String name,FabricClientCommandSource src,long time){return startPreview(name,src,time,true);}
    private static int startPreview(String name,FabricClientCommandSource src,long time,boolean dronesOnly){
        if(stage!=null||pending!=null)return feedback(src,"Stop the current show before previewing alignment.",false);
        var s=name==null||name.isBlank()?PartyNightShowSetup.current():PartyNightShowSetup.named(name);
        if(!inWorld(s)||(!dronesOnly&&!hasProjection(s)))return feedback(src,"Select a saved Tower stage and set its corners, then use projection align or scan.",false);
        PartyNightShowSetup.hideAlignmentOutline();projectionPreviewName=s.name();projectionPreviewWorld=Minecraft.getInstance().level;projectionPreviewMs=time;dronePreviewOnly=dronesOnly;previewCellsStage=null;
        if(time>=0)ensureData();
        return feedback(src,(dronesOnly?"Drone-only preview at "+time/1000+"s. No audio or show started.":time<0?"Static color calibration visible on the scanned façade. No audio or show started.":"Static reference frame at "+time/1000+"s selected. No audio or show started.")+(TowerSurveyOverlay.projectionSource(s)!=null?" Verified edited survey geometry active.":" Live terrain geometry (load the verified survey overlay for edited geometry)."),true);
    }
    private static Set<TowerPerspectiveProjection.Face> seaExcludedFaces; // client layout pass only
    private static final Set<Long> missingMarkerChunks=new HashSet<>();
    private static long markerChunkRefreshAt;
    private static boolean overlayGeometryDirty;
    static void overlayGeometryChanged(){protectedBaseline=null;invalidateProjectionGeometry();overlayGeometryDirty=true;}
    static void invalidateProjectionGeometry(){previewCellsStage=null;previewCoverageStage=null;detailStage=null;detailBucket=-1;fullBaselineTiles=-1;fullAddedTiles=fullSkippedFaces=0;}
    private static void noteMissingChunk(int x,int z){missingMarkerChunks.add(((long)(x>>4)<<32)|((z>>4)&0xffffffffL));}
    private static boolean loadedMarkerChunk(){var level=Minecraft.getInstance().level;if(level==null||missingMarkerChunks.isEmpty()||System.currentTimeMillis()<markerChunkRefreshAt)return false;markerChunkRefreshAt=System.currentTimeMillis()+1500;for(long key:missingMarkerChunks){int x=(int)(key>>32)<<4,z=(int)key<<4;if(level.hasChunkAt(new net.minecraft.core.BlockPos(x,0,z)))return true;}return false;}
    private static List<Cell> layout(PartyNightShowSetup.Stage current,int sourceW,int sourceH){
        if(!fullCoverage)return layoutOnce(current,sourceW,sourceH);
        // FULL used to reconstruct the entire tower differently, then disable all
        // two-by-two detail when the atlas overflowed. The standard map is now an
        // immutable prefix; candidates can only append previously absent faces.
        List<Cell> baseline;
        var saved=protectedBaseline;
        if(saved!=null&&saved.stage()==current&&saved.world()==Minecraft.getInstance().level&&saved.width()==sourceW&&saved.height()==sourceH&&saved.budget()==surfaceTileBudget&&java.util.Objects.equals(saved.survey(),TowerSurveyEditor.surveyView())){
            baseline=saved.tiles();missingMarkerChunks.clear();missingMarkerChunks.addAll(saved.missing());
        }else{
            fullCoverage=false;
            try{baseline=layoutOnce(current,sourceW,sourceH);}finally{fullCoverage=true;}
        }
        fullBaselineTiles=baseline.size();fullAddedTiles=fullSkippedFaces=0;
        if(current==null||baseline.size()>=TowerDetailAtlas.CAPACITY){
            notice("FULL: standard geometry retained; no spare detail atlas slots.");
            return baseline;
        }
        var pendingChunks=new HashSet<>(missingMarkerChunks);
        List<Cell> candidate;
        coverageDiscovery=true;
        try{candidate=layoutOnce(current,sourceW,sourceH);}
        catch(RuntimeException ex){coverageDiscovery=false;notice("FULL discovery could not complete; exact standard geometry retained.");return baseline;}
        finally{coverageDiscovery=false;missingMarkerChunks.addAll(pendingChunks);seaExcludedFaces=null;}
        // Direct saved marker-facing patches first, then calibrated upper source
        // rows. Entire face groups are appended without replacing known geometry.
        var seeds=new HashSet<>(current.markers().glowSeeds());
        java.util.function.ToIntFunction<List<Cell>> rank=group->{
            var f=group.getFirst().face();
            boolean direct=f!=null&&TowerProjectionMarkers.pointsToward(seeds,f.x()-current.minX(),f.y()-current.minY(),f.z()-current.minZ(),f.nx(),f.ny(),f.nz());
            boolean upper=group.stream().anyMatch(tile->tile.pixel()/sourceW<(int)Math.ceil(sourceH*.42));
            return direct?0:upper?1:2;
        };
        var priority=Comparator.<List<Cell>>comparingInt(rank).thenComparingInt(group->-group.getFirst().face().y());
        var added=TowerCoverageBudget.augment(baseline,candidate,Cell::face,priority,TowerDetailAtlas.CAPACITY);
        fullAddedTiles=added.extraTiles();fullSkippedFaces=added.skippedFaces();
        notice("FULL additive: "+baseline.size()+" exact standard tiles retained; "+added.extraTiles()+" tiles on "+added.addedFaces()+" new faces, "+added.skippedFaces()+" faces omitted at the detail atlas limit. Existing colors, masks and calibration unchanged.");
        return added.tiles();
    }
    private static List<Cell> layoutOnce(PartyNightShowSetup.Stage current,int sourceW,int sourceH){
        missingMarkerChunks.clear();seaExcludedFaces=current!=null&&!current.markers().sea().isEmpty()?new HashSet<>():null;
        var result=layoutSurface(current,sourceW,sourceH);
        if(current==null||(current.exclusions().isEmpty()&&current.markers().sea().isEmpty()&&TowerSurveyOverlay.projectionSource(current)==null))return result;
        // Final safety check across all renderer modes. Earlier face checks also
        // prevent excluded surfaces from spending marker/side-view tile budget.
        var kept=result.stream().filter(tile->tile.face()==null||!excluded(current,tile.face())).toList();
        if(seaExcludedFaces!=null){notice("Sea lantern exclusions: "+seaExcludedFaces.size()+" distinct surface faces skipped before tile allocation; "+TowerProjectionMarkers.excludedCount(current.markers(),current.maxX()-current.minX()+1,current.height(),current.maxZ()-current.minZ()+1)+" in-bounds positions masked. "+(result.size()-kept.size())+" late guard tiles removed.");seaExcludedFaces=null;}
        return kept;
    }
    private static boolean excluded(PartyNightShowSetup.Stage s,TowerPerspectiveProjection.Face f){
        var edited=TowerSurveyOverlay.projectionSource(s);if(edited!=null){int sample=edited.surface(f.x(),f.y(),f.z());if(sample==TowerSurveyProjectionSource.AIR||sample==TowerSurveyProjectionSource.UNKNOWN)return true;}
        if(seaExcludedFaces!=null&&TowerProjectionMarkers.excludes(s.markers(),s.maxX()-s.minX()+1,s.height(),s.maxZ()-s.minZ()+1,f.x()-s.minX(),f.y()-s.minY(),f.z()-s.minZ())){seaExcludedFaces.add(f);return true;}
        return s.excluded(f.x(),f.y(),f.z(),f.nx(),f.ny(),f.nz());
    }
    private static List<Cell> layoutSurface(PartyNightShowSetup.Stage current,int sourceW,int sourceH){
        if(current==null||current.center()==null)return List.of();
        if(current.projection().hybrid()!=null&&current.projection().angle()!=null&&!current.projection().smooth()&&current.viewer()!=null)return hybridLayout(current,sourceW,sourceH);
        if(current.projection().perspective()!=null)return perspectiveLayout(current,sourceW,sourceH);
        if(current.projection().angle()!=null)return current.projection().smooth()?angledLayout(current,sourceW,sourceH):conformingLayout(current,sourceW,sourceH);
        var out=new ArrayList<Cell>();var center=current.center();var p=current.projection();
        int w=current.width(),h=current.height(),stride=fullCoverage?1:NightShowProjectionLayout.stride(w,h,MAX_CELLS);
        float nx=current.facing().dx(),nz=current.facing().dz(),rx=nz,rz=-nx;
        for(var sample:current.facade()){
            if(!fullCoverage&&out.size()>=MAX_CELLS)break;
            var face=new TowerPerspectiveProjection.Face(sample.x(),sample.y(),sample.z(),(int)nx,0,(int)nz);if(excluded(current,face))continue;
            var tile=NightShowProjectionLayout.tile(w,h,sample.u(),sample.v(),stride,sourceW,sourceH,p.scale(),p.shiftX(),p.shiftY());
            if(tile==null)continue;
            double side=tile.u()-sample.u()-.5,up=tile.v()-sample.v()-.5,depth=.5+p.depth();
            // The sampled block's outward surface is the anchor; stride tiles fill the gaps between scan rays.
            out.add(new Cell((float)(sample.x()+.5+nx*depth+rx*side-center.x()),(float)(sample.y()+.5+up-center.y()),
                (float)(sample.z()+.5+nz*depth+rz*side-center.z()),(float)(tile.halfW()+.002),(float)(tile.halfH()+.002),tile.pixel(),Float.NaN,Float.NaN,0,face,false));
        }
        return List.copyOf(out);
    }
    /** Camera tangent-plane fit from the saved audience viewer. The optional
     * user calibration file may specify a tighter plane and independent UV grid. */
    static TowerPerspectiveProjection.Settings defaultPerspective(PartyNightShowSetup.Stage s){
        var v=s.viewer();if(v==null)throw new IllegalArgumentException("Set the saved audience position first.");
        if(v.x()>=s.minX()&&v.x()<s.maxX()+1&&v.z()>=s.minZ()&&v.z()<s.maxZ()+1&&v.y()+1.62>=s.minY()&&v.y()+1.62<s.maxY()+1)throw new IllegalArgumentException("Audience eye must be outside the stage.");
        var feet=new TowerPerspectiveProjection.Vec(v.x(),v.y(),v.z());
        double dx=(s.minX()+s.maxX()+1)*.5-v.x(),dy=(s.minY()+s.maxY()+1)*.5-v.y()-1.62,dz=(s.minZ()+s.maxZ()+1)*.5-v.z();
        double yaw=Math.toDegrees(Math.atan2(-dx,dz)),pitch=-Math.toDegrees(Math.atan2(dy,Math.hypot(dx,dz)));
        double plane=medianSurface(s);
        var provisional=new TowerPerspectiveProjection.Settings(yaw,pitch,1.62,0,0,1,1,plane,List.of());
        var camera=TowerPerspectiveProjection.Camera.of(feet,provisional);
        double left=Double.POSITIVE_INFINITY,right=Double.NEGATIVE_INFINITY,bottom=Double.POSITIVE_INFINITY,top=Double.NEGATIVE_INFINITY;
        for(double X:new double[]{s.minX(),s.maxX()+1})for(double Y:new double[]{s.minY(),s.maxY()+1})for(double Z:new double[]{s.minZ(),s.maxZ()+1}){
            var uv=camera.project(new TowerPerspectiveProjection.Vec(X,Y,Z));if(uv==null)throw new IllegalArgumentException("Audience is too close to the stage box; move farther back.");
            left=Math.min(left,uv[0]);right=Math.max(right,uv[0]);bottom=Math.min(bottom,1-uv[1]);top=Math.max(top,1-uv[1]);
        }
        return new TowerPerspectiveProjection.Settings(yaw,pitch,1.62,left,bottom,right-left,top-bottom,plane,List.of());
    }
    /** Fixed audience camera sees true exposed vertical, upper and underside
     * block faces. Source UVs are sampled at bounded world-face subtiles. */
    private static List<Cell> perspectiveLayout(PartyNightShowSetup.Stage s,int w,int h){
        var level=Minecraft.getInstance().level;var v=s.viewer();if(level==null||v==null)return List.of();
        var p=s.projection();var camera=TowerPerspectiveProjection.Camera.of(new TowerPerspectiveProjection.Vec(v.x(),v.y(),v.z()),p.perspective());
        var bounds=new TowerPerspectiveProjection.Bounds(s.minX(),s.minY(),s.minZ(),s.maxX(),s.maxY(),s.maxZ());
        var survey=TowerSurveyEditor.surveyView();var edited=TowerSurveyOverlay.projectionSource(s);var block=new net.minecraft.core.BlockPos.MutableBlockPos();
        var faces=TowerPerspectiveProjection.visible(camera,bounds,w,h,(x,y,z)->{
            if(survey!=null)return survey.surfaceSample(x,y,z);
            if(edited!=null){int value=edited.surface(x,y,z);if(value!=TowerSurveyProjectionSource.LIVE)return value;}
            block.set(x,y,z);if(!level.hasChunkAt(block))return -1;var state=level.getBlockState(block);
            return !state.isAir()&&!state.is(net.minecraft.tags.BlockTags.LEAVES)&&state.getFluidState().isEmpty()?1:0;
        });
        faces=faces.stream().filter(f->!excluded(s,f)).toList();
        int[] wanted=new int[faces.size()];for(int i=0;i<wanted.length;i++)wanted[i]=TowerPerspectiveProjection.subdivisions(camera,faces.get(i),w,h);
        int[] counts=surfaceCounts(wanted,MAX_SURFACE_CELLS,0);var out=new ArrayList<Cell>(Math.min(TowerDetailAtlas.CAPACITY,faces.size()*4));var c=s.center();
        for(int i=0;i<faces.size();i++){
            var f=faces.get(i);int n=counts[i];float half=.5f/n+.0003f;
            for(int y=0;y<n;y++)for(int x=0;x<n;x++){
                var center=f.point((x+.5)/n-.5,(y+.5)/n-.5);int pixel=camera.pixel(center,w,h);if(pixel<0)continue;
                out.add(new Cell((float)(center.x()+f.nx()*p.depth()-c.x()),(float)(center.y()+f.ny()*p.depth()-c.y()),(float)(center.z()+f.nz()*p.depth()-c.z()),half,half,pixel,f.nx(),f.nz(),f.ny(),f,false));
                if(!fullCoverage&&out.size()>=MAX_SURFACE_CELLS)return List.copyOf(out);
            }
        }
        return List.copyOf(out);
    }
    /** Same UV plane as conformingLayout; no change to old pixels. */
    private static TowerHybridProjection.Plane hybridPlane(PartyNightShowSetup.Stage s){
        var c=s.center();var p=s.projection();double nx=normalX(s),nz=normalZ(s),rx=nz,rz=-nx;
        double u0=Double.POSITIVE_INFINITY,u1=Double.NEGATIVE_INFINITY;
        for(double x:new double[]{s.minX()-c.x(),s.maxX()+1-c.x()})for(double z:new double[]{s.minZ()-c.z(),s.maxZ()+1-c.z()}){
            double u=x*rx+z*rz;u0=Math.min(u0,u);u1=Math.max(u1,u);
        }
        double baseW=u1-u0,baseH=s.height(),baseLeft=u0,baseBottom=s.minY()-c.y();var fit=p.fittedRect();
        if(fit!=null){baseLeft+=baseW*fit.left();baseBottom+=baseH*fit.bottom();baseW*=fit.width();baseH*=fit.height();}
        double imageW=baseW*p.scale(),imageH=baseH*p.scale();
        return new TowerHybridProjection.Plane(new TowerPerspectiveProjection.Vec(c.x(),c.y(),c.z()),rx,rz,baseLeft+(baseW-imageW)*.5+p.shiftX(),baseBottom+(baseH-imageH)*.5+p.shiftY(),imageW,imageH);
    }
    /** A secondary observation camera is used only to discover extra exposed faces. Its UV is never used. */
    private static TowerPerspectiveProjection.Camera hybridView(PartyNightShowSetup.Stage s,double rise,Set<TowerPerspectiveProjection.Face> baseline){
        var v=s.viewer();var feet=new TowerPerspectiveProjection.Vec(v.x(),v.y()+rise,v.z());
        double dx=(s.minX()+s.maxX()+1)*.5-feet.x(),dy=(s.minY()+s.maxY()+1)*.5-feet.y()-1.62,dz=(s.minZ()+s.maxZ()+1)*.5-feet.z();
        if(Math.hypot(dx,dz)<2)return null;
        double yaw=Math.toDegrees(Math.atan2(-dx,dz)),pitch=-Math.toDegrees(Math.atan2(dy,Math.hypot(dx,dz)));
        var seed=new TowerPerspectiveProjection.Settings(yaw,pitch,1.62,0,0,1,1,null,List.of());
        var camera=TowerPerspectiveProjection.Camera.of(feet,seed);
        // Frame the actual existing projection faces, not distant selection-box
        // corners that may lie behind or extremely near an elevated audience eye.
        double[] us=new double[baseline.size()],vs=new double[baseline.size()];int count=0;
        for(var face:baseline){var uv=camera.project(face.center());if(uv!=null){us[count]=uv[0];vs[count]=1-uv[1];count++;}}
        if(count<4)return null;
        Arrays.sort(us,0,count);Arrays.sort(vs,0,count);int trim=count/100;
        double left=us[trim],right=us[count-1-trim],bottom=vs[trim],top=vs[count-1-trim],padX=Math.max(.03,(right-left)*.08),padY=Math.max(.03,(top-bottom)*.08);
        left=Math.max(-2,left-padX);right=Math.min(2,right+padX);bottom=Math.max(-2,bottom-padY);top=Math.min(2,top+padY);
        try{return TowerPerspectiveProjection.Camera.of(feet,new TowerPerspectiveProjection.Settings(yaw,pitch,1.62,left,bottom,right-left,top-bottom,null,List.of()));}catch(IllegalArgumentException ex){return null;}
    }
    /** Live slab/stair state shapes only. Hidden imported surveys have no
     * state properties, so they deliberately keep the old full-cube fallback. */
    private static final class PartialShapes{
        final net.minecraft.client.multiplayer.ClientLevel level;
        final TowerSurveyProjectionSource edited;
        final Map<Long,List<TowerPartialGeometry.Box>> cache=new HashMap<>();
        final net.minecraft.core.BlockPos.MutableBlockPos pos=new net.minecraft.core.BlockPos.MutableBlockPos();
        boolean failed;
        private final Set<Long> temporaryGlow=new HashSet<>(),temporarySea=new HashSet<>();
        PartialShapes(net.minecraft.client.multiplayer.ClientLevel level){this(level,null,null);}
        PartialShapes(net.minecraft.client.multiplayer.ClientLevel level,PartyNightShowSetup.Stage stage){this(level,stage,TowerSurveyOverlay.projectionSource(stage));}
        PartialShapes(net.minecraft.client.multiplayer.ClientLevel level,PartyNightShowSetup.Stage stage,TowerSurveyProjectionSource edited){this.level=level;this.edited=edited;if(stage!=null){var original=verifiedOriginal(stage);if(original!=null){
            for(var seed:stage.markers().glowSeeds()){int x=stage.minX()+seed.x(),y=stage.minY()+seed.y(),z=stage.minZ()+seed.z();if(original.sample(x,y,z)==0)temporaryGlow.add(new net.minecraft.core.BlockPos(x,y,z).asLong());}
            for(var seed:stage.markers().sea()){int x=stage.minX()+seed.x(),y=stage.minY()+seed.y(),z=stage.minZ()+seed.z();if(original.sample(x,y,z)==0)temporarySea.add(new net.minecraft.core.BlockPos(x,y,z).asLong());}
        }}}
        private static TowerSurveyModel.WorldView verifiedOriginal(PartyNightShowSetup.Stage stage){
            var view=TowerSurveyEditor.installedView();var mapping=stage.mapping();if(view==null||mapping==null||mapping.sourceHash().isBlank()||!view.unchanged())return null;
            var model=view.model();var source=model.source;if(source==null||!mapping.sourceHash().equals(source.scopeHash())||!mapping.sourceDimension().equals(source.dimension()))return null;
            if(mapping.dx()!=model.minX-view.ox()||mapping.dy()!=model.minY-view.oy()||mapping.dz()!=model.minZ-view.oz())return null;
            return view;
        }
        boolean temporary(int x,int y,int z){pos.set(x,y,z);if(!level.hasChunkAt(pos))return false;var state=level.getBlockState(pos);long key=pos.asLong();return temporaryGlow.contains(key)&&state.is(net.minecraft.world.level.block.Blocks.GLOWSTONE)||temporarySea.contains(key)&&state.is(net.minecraft.world.level.block.Blocks.SEA_LANTERN);}
        
        boolean awaitingChunk(int x,int y,int z){if(edited!=null&&edited.surface(x,y,z)!=TowerSurveyProjectionSource.LIVE)return false;return !level.hasChunkAt(pos.set(x,y,z));}
        String material(int x,int y,int z){
            if(edited!=null){int value=edited.surface(x,y,z);if(value==TowerSurveyProjectionSource.UNKNOWN||value==TowerSurveyProjectionSource.AIR)return "";if(value==TowerSurveyProjectionSource.SOLID)return TowerSurveyStateKey.base(edited.token(x,y,z));}
            pos.set(x,y,z);return level.hasChunkAt(pos)?net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).toString():"";
        }
        List<TowerPartialGeometry.Box> sample(int x,int y,int z){
            pos.set(x,y,z);long markerKey=pos.asLong();
            int value=edited==null?TowerSurveyProjectionSource.LIVE:edited.surface(x,y,z);
            if(value==TowerSurveyProjectionSource.UNKNOWN)return null;if(value==TowerSurveyProjectionSource.AIR)return TowerPartialGeometry.AIR;
            net.minecraft.world.level.block.state.BlockState state;
            if(value==TowerSurveyProjectionSource.SOLID){String token=edited.token(x,y,z);if(!TowerSurveyStateKey.partial(token))return TowerPartialGeometry.FULL;
                state=null;if(!TowerSurveyStateKey.explicit(token)&&level.hasChunkAt(pos)){var live=level.getBlockState(pos);if(TowerSurveyStateKey.base(token).equals(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(live.getBlock()).toString()))state=live;}
                if(state==null)state=TowerSurveyBlockStates.resolve(token);if(state==null)return TowerPartialGeometry.FULL;
            }else{if(!level.hasChunkAt(pos))return null;state=level.getBlockState(pos);}
            // Ignore only the exact saved marker type on verified original AIR for layout geometry. The physical block stays untouched.
            if(value==TowerSurveyProjectionSource.LIVE&&(temporaryGlow.contains(markerKey)&&state.is(net.minecraft.world.level.block.Blocks.GLOWSTONE)||temporarySea.contains(markerKey)&&state.is(net.minecraft.world.level.block.Blocks.SEA_LANTERN)))return TowerPartialGeometry.AIR;
            if(state.isAir()||state.is(net.minecraft.tags.BlockTags.LEAVES)||!state.getFluidState().isEmpty())return TowerPartialGeometry.AIR;
            if(value!=TowerSurveyProjectionSource.SOLID&&!(state.getBlock() instanceof net.minecraft.world.level.block.SlabBlock)&&!(state.getBlock() instanceof net.minecraft.world.level.block.StairBlock))return TowerPartialGeometry.FULL;
            long key=pos.asLong();var old=cache.get(key);if(old!=null)return old;
            List<TowerPartialGeometry.Box> result;
            try{
                var shape=state.getShape(level,pos,net.minecraft.world.phys.shapes.CollisionContext.empty());
                var boxes=new ArrayList<TowerPartialGeometry.Box>();for(var b:shape.toAabbs()){if(boxes.size()>=16)throw new IllegalArgumentException("Too many partial boxes");boxes.add(new TowerPartialGeometry.Box(b.minX,b.minY,b.minZ,b.maxX,b.maxY,b.maxZ));}
                result=boxes.isEmpty()?TowerPartialGeometry.AIR:TowerPartialGeometry.full(boxes)?TowerPartialGeometry.FULL:List.copyOf(boxes);
            }catch(RuntimeException ex){failed=true;result=TowerPartialGeometry.FULL;}
            if(cache.size()<16384)cache.put(key,result);return result;
        }
    }
    /** Replace only fake cube tiles on selected live partial faces. Full-block
     * cells stay exactly unchanged; patch envelopes are disjoint along a face. */
    private static List<Cell> adaptPartialCells(List<Cell> old,PartialShapes shapes,PartyNightShowSetup.Stage s,TowerHybridProjection.Plane plane,int w,int h){
        if(shapes==null||old.isEmpty())return old;
        var groups=new LinkedHashMap<TowerPerspectiveProjection.Face,List<Cell>>();
        for(Cell tile:old){var f=tile.face();if(f!=null)groups.computeIfAbsent(f,k->new ArrayList<>()).add(tile);}
        groups.entrySet().removeIf(e->{var f=e.getKey();var boxes=shapes.sample(f.x(),f.y(),f.z());return boxes==null||boxes.isEmpty()||boxes==TowerPartialGeometry.FULL;});
        if(shapes.failed)notice("Some slab/stair shapes were unavailable; those faces keep the previous full-block rendering.");
        if(groups.isEmpty())return old;
        int spare=MAX_SURFACE_CELLS-old.size();var replaced=new HashMap<TowerPerspectiveProjection.Face,List<Cell>>();var c=s.center();double depth=s.projection().depth();
        for(var entry:groups.entrySet()){
            var f=entry.getKey();var prior=entry.getValue();var boxes=shapes.sample(f.x(),f.y(),f.z());if(boxes==null||boxes.isEmpty()||boxes==TowerPartialGeometry.FULL)continue;
            var patches=TowerPartialGeometry.patches(boxes,f);if(patches.isEmpty()||!fullCoverage&&patches.size()>prior.size()+spare)continue;
            var u=f.uAxis();var v=f.vAxis();double uPixels=Math.max(Math.abs(u.x()*plane.rx()+u.z()*plane.rz())*w/plane.width(),Math.abs(u.y())*h/plane.height()),vPixels=Math.max(Math.abs(v.x()*plane.rx()+v.z()*plane.rz())*w/plane.width(),Math.abs(v.y())*h/plane.height());
            int allowed=fullCoverage?Math.max(prior.size(),patches.size()):prior.size()+spare,total=0;int[] nu=new int[patches.size()],nv=new int[patches.size()];
            for(int i=0;i<patches.size();i++){var patch=patches.get(i);nu[i]=Math.max(1,Math.min(4,(int)Math.ceil(2*patch.halfU()*uPixels)));nv[i]=Math.max(1,Math.min(4,(int)Math.ceil(2*patch.halfV()*vPixels)));total+=nu[i]*nv[i];}
            while(total>allowed){boolean reduced=false;for(int i=0;i<patches.size()&&total>allowed;i++){if(nu[i]>=nv[i]&&nu[i]>1){nu[i]--;total-=nv[i];reduced=true;}else if(nv[i]>1){nv[i]--;total-=nu[i];reduced=true;}}if(!reduced)break;}
            var cells=new ArrayList<Cell>(total);boolean extra=prior.get(0).extra();
            for(int i=0;i<patches.size();i++){
                var patch=patches.get(i);var origin=patch.center(f);double hu=patch.halfU()/nu[i],hv=patch.halfV()/nv[i];
                for(int y=0;y<nv[i];y++)for(int x=0;x<nu[i];x++){
                    var at=origin.add(u.mul(-patch.halfU()+(x+.5)*2*hu)).add(v.mul(-patch.halfV()+(y+.5)*2*hv));int pixel=plane.pixel(at,w,h);if(pixel<0)continue;
                    cells.add(new Cell((float)(at.x()+f.nx()*depth-c.x()),(float)(at.y()+f.ny()*depth-c.y()),(float)(at.z()+f.nz()*depth-c.z()),(float)hu,(float)hv,pixel,f.nx(),f.nz(),f.ny(),f,extra));
                }
            }
            if(cells.size()>allowed)continue;replaced.put(f,List.copyOf(cells));spare+=prior.size()-cells.size();
        }
        if(replaced.isEmpty())return old;
        var out=new ArrayList<Cell>(MAX_SURFACE_CELLS);var emitted=new HashSet<TowerPerspectiveProjection.Face>();
        for(Cell tile:old){var patch=replaced.get(tile.face());if(patch==null){out.add(tile);continue;}if(emitted.add(tile.face()))out.addAll(patch);}
        return List.copyOf(out);
    }
    /** Explicit marker blocks prioritize real exposed face geometry. They never modify terrain or source colors. */
    private record MarkerPatch(TowerPerspectiveProjection.Face face,TowerPartialGeometry.Patch patch){}
    private record MarkerResult(List<Cell> cells,int added){}
    private static MarkerResult markedCells(PartyNightShowSetup.Stage s,PartialShapes shapes,TowerHybridProjection.Plane plane,int w,int h,List<Cell> baseline,int tileLimit){
        var mask=s.markers();if(!mask.hasGlow())return new MarkerResult(baseline,0);
        var known=new HashSet<TowerPerspectiveProjection.Face>();if(!mask.only())for(Cell tile:baseline)if(tile.face()!=null)known.add(tile.face());
        var explicitSeeds=new HashSet<>(mask.glowSeeds());
        var selected=new ArrayList<MarkerPatch>();var directFaces=new HashSet<TowerPerspectiveProjection.Face>();int air=0,unknown=0,hidden=0,covered=0,outside=0;var eye=s.viewer();var c=s.center();
        int[][] dirs={{1,0,0},{-1,0,0},{0,1,0},{0,-1,0},{0,0,1},{0,0,-1}};
        var candidates=TowerProjectionMarkers.expanded(mask,s.maxX()-s.minX()+1,s.height(),s.maxZ()-s.minZ()+1);
        if(candidates==null){notice("Marker radius exceeds 90,000 candidates; reduce it. Existing projection retained.");return new MarkerResult(baseline,0);}
        for(int code:candidates){
            int x=s.minX()+TowerProjectionMarkers.x(code),y=s.minY()+TowerProjectionMarkers.y(code),z=s.minZ()+TowerProjectionMarkers.z(code);
            var boxes=shapes.sample(x,y,z);if(boxes==null){unknown++;if(shapes.awaitingChunk(x,y,z))noteMissingChunk(x,z);continue;}if(boxes.isEmpty()){air++;continue;}
            var material=shapes.material(x,y,z);
            if(!TowerHybridProjection.eligibleExtraMaterial(material)){air++;continue;}
            boolean exposed=false,hasCoverage=false;
            for(int[] n:dirs){
                var f=new TowerPerspectiveProjection.Face(x,y,z,n[0],n[1],n[2]);if(excluded(s,f))continue;
                // Main or elevated audience-facing surfaces only, not the hidden rear of a marked wall.
                double dot=(eye.x()-x-.5)*n[0]+(eye.y()+1.62-y-.5)*n[1]+(eye.z()-z-.5)*n[2];
                double elevated=dot+s.projection().hybrid().elevatedEye()*n[1];
                var side=s.sideViewer();double sideDot=side==null?Double.NEGATIVE_INFINITY:(side.x()-x-.5)*n[0]+(side.y()+1.62-y-.5)*n[1]+(side.z()-z-.5)*n[2];
                boolean sideMarked=sideDot>0&&TowerSideProjection.upperRegion(plane.pixel(f.center(),w,h),w,h);
                boolean explicitlyFacing=TowerProjectionMarkers.pointsToward(explicitSeeds,x-s.minX(),y-s.minY(),z-s.minZ(),n[0],n[1],n[2]);
                if(Math.max(dot,elevated)<=0&&!sideMarked&&!explicitlyFacing)continue;
                var neighbor=shapes.sample(x+n[0],y+n[1],z+n[2]);if(neighbor==null&&shapes.awaitingChunk(x+n[0],y+n[1],z+n[2]))noteMissingChunk(x+n[0],z+n[2]);
                for(var raw:TowerPartialGeometry.patches(boxes,f))for(var patch:TowerPartialGeometry.exposed(raw,f,neighbor)){
                    exposed=true;if(known.contains(f)){hasCoverage=true;continue;}
                    if(plane.pixel(patch.center(f),w,h)<0){outside++;continue;}
                    selected.add(new MarkerPatch(f,patch));if(explicitlyFacing)directFaces.add(f);hasCoverage=true;
                }
            }
            if(!exposed)hidden++;else if(hasCoverage)covered++;
        }
        int slots=TowerCoverageBudget.slots(baseline.size(),selected.size(),tileLimit,fullCoverage);
        // Never remove pre-existing hybrid coverage. A seed pass may not take
        // previously lit faces away elsewhere; report the true remaining budget.
        var grouped=new LinkedHashMap<TowerPerspectiveProjection.Face,List<MarkerPatch>>();
        for(var patch:selected)grouped.computeIfAbsent(patch.face(),f->new ArrayList<>()).add(patch);
        for(var patches:grouped.values())patches.sort(Comparator.comparingDouble((MarkerPatch x)->-x.patch().halfU()*x.patch().halfV()));
        // Marked face direction outranks radius-only guesses. Upper targets first in the direct list.
        var directGroups=grouped.entrySet().stream().filter(e->directFaces.contains(e.getKey())).sorted(Comparator.comparingInt((Map.Entry<TowerPerspectiveProjection.Face,List<MarkerPatch>> e)->-e.getKey().y())).map(Map.Entry::getValue).toList();
        var broadGroups=grouped.entrySet().stream().filter(e->!directFaces.contains(e.getKey())).map(Map.Entry::getValue).toList();
        var choice=TowerSideProjection.choosePrioritized(directGroups,broadGroups,slots);
        int skipped=choice.missedPatches();var chosen=choice.selected();int[] wanted=new int[chosen.size()];
        for(int i=0;i<chosen.size();i++)wanted[i]=Math.min(4,plane.subdivisions(chosen.get(i).face(),w,h));
        int[] counts=surfaceCounts(wanted,slots,baseline.size());
        var out=new ArrayList<Cell>(baseline.size()+TowerCoverageBudget.total(counts));out.addAll(baseline);double depth=s.projection().depth();
        for(int i=0;i<chosen.size();i++){
            var mp=chosen.get(i);var f=mp.face();var patch=mp.patch();var u=f.uAxis();var v=f.vAxis();var origin=patch.center(f);int n=counts[i];if(n<=0)continue;
            float hu=(float)(patch.halfU()/n),hv=(float)(patch.halfV()/n);
            for(int j=0;j<n;j++)for(int k=0;k<n;k++){
                var at=origin.add(u.mul(-patch.halfU()+(k+.5)*2*hu)).add(v.mul(-patch.halfV()+(j+.5)*2*hv));int pixel=plane.pixel(at,w,h);if(pixel<0)continue;
                if(!fullCoverage&&out.size()>=tileLimit)break;
                out.add(new Cell((float)(at.x()+f.nx()*depth-c.x()),(float)(at.y()+f.ny()*depth-c.y()),(float)(at.z()+f.nz()*depth-c.z()),hu,hv,pixel,f.nx(),f.nz(),f.ny(),f,true));
            }
        }
        notice("Projection markers: "+mask.glowCount()+" glowstone seeds, radius "+mask.radius()+", "+candidates.size()+" candidates; "+covered+" eligible/already mapped; "+air+" air/filtered; "+unknown+" unloaded; "+hidden+" buried/away-facing/blocked; "+outside+" patches outside UV; "+grouped.size()+" eligible new faces ("+directFaces.size()+" direct priority), "+choice.missedFaces()+" faces/"+skipped+" patches over budget; "+baseline.size()+" existing tiles retained, "+(out.size()-baseline.size())+" new tiles"+(skipped>0&&!mask.only()?" (try markers only)":"")+". Black source pixels remain dark.");
        return new MarkerResult(List.copyOf(out),out.size()-baseline.size());
    }
    private static List<Cell> upperSideCells(PartyNightShowSetup.Stage s,PartialShapes shapes,TowerHybridProjection.Plane plane,int w,int h,List<Cell> baseline){
        int sideLimit=TowerSideProjection.totalLimit(surfaceTileBudget,TowerDetailAtlas.CAPACITY);int capacity=Math.max(0,sideLimit-baseline.size());var known=new HashSet<TowerPerspectiveProjection.Face>();
        for(Cell cell:baseline)if(cell.face()!=null)known.add(cell.face());
        var point=s.sideViewer();var camera=TowerSideProjection.camera(new TowerPerspectiveProjection.Vec(point.x(),point.y(),point.z()),known,plane,w,h);
        if(camera==null){notice("Supplemental upper sideview could not frame loaded facade; existing tiles retained.");return baseline;}
        var bounds=new TowerPerspectiveProjection.Bounds(s.minX(),s.minY(),s.minZ(),s.maxX(),s.maxY(),s.maxZ());
        var visible=TowerPerspectiveProjection.visibleShaped(camera,bounds,w,h,shapes::sample,TowerHybridProjection.WORK_PER_VIEW,TowerHybridProjection.RAYS_PER_VIEW);
        var groups=new ArrayList<List<MarkerPatch>>();int already=0,east=0,filtered=0;var block=new net.minecraft.core.BlockPos.MutableBlockPos();
        for(var face:visible){if(excluded(s,face)||!TowerSideProjection.upperRegion(plane.pixel(face.center(),w,h),w,h))continue;
            if(known.contains(face)){already++;continue;}
            if(!TowerSideProjection.material(shapes.material(face.x(),face.y(),face.z()))){filtered++;continue;}
            var boxes=shapes.sample(face.x(),face.y(),face.z());if(boxes==null||boxes.isEmpty()){filtered++;continue;}
            var neighbor=shapes.sample(face.x()+face.nx(),face.y()+face.ny(),face.z()+face.nz());
            var patches=new ArrayList<MarkerPatch>();for(var raw:TowerPartialGeometry.patches(boxes,face))for(var patch:TowerPartialGeometry.exposed(raw,face,neighbor)){
                if(plane.pixel(patch.center(face),w,h)<0)continue;patches.add(new MarkerPatch(face,patch));
            }
            if(patches.isEmpty()){filtered++;continue;}
            patches.sort(Comparator.comparingDouble((MarkerPatch x)->-x.patch().halfU()*x.patch().halfV()));
            groups.add(List.copyOf(patches));if(face.nx()>0)east++;
        }
        if(fullCoverage)capacity=groups.stream().mapToInt(List::size).sum();
        var choice=TowerSideProjection.choose(groups,capacity);var chosen=choice.selected();
        int[] wanted=new int[chosen.size()];for(int i=0;i<chosen.size();i++){var q=chosen.get(i);wanted[i]=Math.min(3,plane.subdivisions(q.face(),w,h));}
        int[] counts=surfaceCounts(wanted,capacity,baseline.size());var result=new ArrayList<Cell>(baseline.size()+TowerCoverageBudget.total(counts));result.addAll(baseline);var center=s.center();double depth=s.projection().depth();
        for(int i=0;i<chosen.size();i++){var q=chosen.get(i);var face=q.face();var patch=q.patch();var u=face.uAxis();var v=face.vAxis();var origin=patch.center(face);int n=counts[i];if(n<=0)continue;
            float hu=(float)(patch.halfU()/n),hv=(float)(patch.halfV()/n);for(int y=0;y<n;y++)for(int x=0;x<n;x++){var at=origin.add(u.mul(-patch.halfU()+(x+.5)*2*hu)).add(v.mul(-patch.halfV()+(y+.5)*2*hv));int pixel=plane.pixel(at,w,h);if(pixel<0||!fullCoverage&&result.size()>=sideLimit)continue;
                result.add(new Cell((float)(at.x()+face.nx()*depth-center.x()),(float)(at.y()+face.ny()*depth-center.y()),(float)(at.z()+face.nz()*depth-center.z()),hu,hv,pixel,face.nx(),face.nz(),face.ny(),face,true));}
        }
        notice("Upper sideview: "+already+" already mapped faces; "+groups.size()+" new visible upper faces ("+east+" east), "+filtered+" filtered/blocked, "+choice.missedFaces()+" faces/"+choice.missedPatches()+" patches over budget. "+baseline.size()+" existing tiles retained, "+(result.size()-baseline.size())+" side tiles added "+(fullCoverage?"(FULL coverage).":"(dedicated upper reserve "+(sideLimit-surfaceTileBudget)+")."));
        return List.copyOf(result);
    }
    private static List<Cell> hybridLayout(PartyNightShowSetup.Stage s,int w,int h){
        boolean hasMarkers=s.markers().hasGlow();var level=Minecraft.getInstance().level;
        if(!hasMarkers&&s.sideViewer()==null)return hybridBaseLayout(s,w,h);
        if(level==null)return List.of();
        if(TowerSurveyEditor.surveyView()!=null){notice("Hide virtual survey to render explicit markers and sideview against actual loaded blocks.");return s.markers().only()?List.of():hybridBaseLayout(s,w,h);}
        var fullBase=s.markers().only()?List.<Cell>of():hybridBaseLayout(s,w,h);var shapes=new PartialShapes(level,s);var plane=hybridPlane(s);
        var baseline=fullBase;
        if(hasMarkers){
            // Preserve every original conforming tile. Explicitly wanted faces
            // take precedence over speculative hybrid extras and the supplemental
            // reserve; don't let generic coverage crowd out a captured glowstone face.
            baseline=fullBase.stream().filter(tile->!tile.extra()).toList();
            int limit=s.sideViewer()!=null&&!s.markers().only()?TowerSideProjection.totalLimit(surfaceTileBudget,TowerDetailAtlas.CAPACITY):surfaceTileBudget;
            baseline=markedCells(s,shapes,plane,w,h,baseline,limit).cells();
            if(!s.markers().only())baseline=appendGenericExtras(fullBase,baseline);
        }
        if(s.sideViewer()!=null&&!s.markers().only())baseline=upperSideCells(s,shapes,plane,w,h,baseline);
        return baseline;
    }
    private static List<Cell> appendGenericExtras(List<Cell> source,List<Cell> preferred){
        var known=new HashSet<TowerPerspectiveProjection.Face>();
        for(var cell:preferred)if(cell.face()!=null)known.add(cell.face());
        var groups=new LinkedHashMap<TowerPerspectiveProjection.Face,List<Cell>>();
        for(var cell:source)if(cell.extra()&&cell.face()!=null&&!known.contains(cell.face()))
            groups.computeIfAbsent(cell.face(),f->new ArrayList<>()).add(cell);
        var out=new ArrayList<Cell>(preferred);int skipped=0,added=0;
        for(var group:groups.values()){
            if(!fullCoverage&&out.size()+group.size()>surfaceTileBudget){skipped+=group.size();continue;}
            out.addAll(group);added+=group.size();
        }
        if(skipped>0)notice("Glowstone priority: "+preferred.size()+" original/wanted tiles retained; "+added+" generic tiles added, "+skipped+" generic tiles omitted to keep explicit wanted surfaces first.");
        return List.copyOf(out);
    }
    private static List<Cell> hybridBaseLayout(PartyNightShowSetup.Stage s,int w,int h){
        var baseline=conformingLayout(s,w,h);var settings=s.projection().hybrid();
        int remaining=fullCoverage?Integer.MAX_VALUE:TowerHybridProjection.remaining(baseline.size(),MAX_SURFACE_CELLS,settings);
        var level=Minecraft.getInstance().level;if(baseline.isEmpty()||level==null)return baseline;
        var survey=TowerSurveyEditor.surveyView();var edited=TowerSurveyOverlay.projectionSource(s);var shapes=settings.partialShapes()&&survey==null?new PartialShapes(level,null,edited):null;var plane=hybridPlane(s);
        if(settings.partialShapes()&&survey!=null)notice("Survey-ID-only preview cannot know slab/stair state shapes. Hide the hologram in a real materialized world to use partial-shape correction.");
        if(remaining<=0)return adaptPartialCells(baseline,shapes,s,plane,w,h);
        var occupied=new HashSet<TowerPerspectiveProjection.Face>();for(var tile:baseline)if(tile.face()!=null)occupied.add(tile.face());
        var bounds=new TowerPerspectiveProjection.Bounds(s.minX(),s.minY(),s.minZ(),s.maxX(),s.maxY(),s.maxZ());var block=new net.minecraft.core.BlockPos.MutableBlockPos();
        TowerPerspectiveProjection.Sampler sampler=(x,y,z)->{
            if(survey!=null)return survey.surfaceSample(x,y,z);
            if(edited!=null){int value=edited.surface(x,y,z);if(value!=TowerSurveyProjectionSource.LIVE)return value;}
            block.set(x,y,z);if(!level.hasChunkAt(block))return -1;var state=level.getBlockState(block);
            return !state.isAir()&&!state.is(net.minecraft.tags.BlockTags.LEAVES)&&state.getFluidState().isEmpty()?1:0;
        };
        var ground=hybridView(s,0,occupied);var higher=settings.elevatedEye()>0?hybridView(s,settings.elevatedEye(),occupied):null;
        List<TowerPerspectiveProjection.Face> a=ground==null?List.of():shapes==null?TowerPerspectiveProjection.visible(ground,bounds,w,h,sampler,TowerHybridProjection.WORK_PER_VIEW,TowerHybridProjection.RAYS_PER_VIEW):TowerPerspectiveProjection.visibleShaped(ground,bounds,w,h,shapes::sample,TowerHybridProjection.WORK_PER_VIEW,TowerHybridProjection.RAYS_PER_VIEW);
        List<TowerPerspectiveProjection.Face> b=higher==null?List.of():shapes==null?TowerPerspectiveProjection.visible(higher,bounds,w,h,sampler,TowerHybridProjection.WORK_PER_VIEW,TowerHybridProjection.RAYS_PER_VIEW):TowerPerspectiveProjection.visibleShaped(higher,bounds,w,h,shapes::sample,TowerHybridProjection.WORK_PER_VIEW,TowerHybridProjection.RAYS_PER_VIEW);
        // Keep decorative foreground objects as occluders, not newly lit extras.
        java.util.function.Predicate<TowerPerspectiveProjection.Face> eligible=f->{
            if(excluded(s,f))return false;
            if(survey!=null){var model=survey.model();int material=model.get(f.x()-survey.ox(),f.y()-survey.oy(),f.z()-survey.oz());return TowerHybridProjection.eligibleExtraMaterial(TowerSurveyStateKey.base(model.palette.get(material)));}
            if(edited!=null){int value=edited.surface(f.x(),f.y(),f.z());if(value!=TowerSurveyProjectionSource.LIVE)return value==TowerSurveyProjectionSource.SOLID&&TowerHybridProjection.eligibleExtraMaterial(TowerSurveyStateKey.base(edited.token(f.x(),f.y(),f.z())));}
            block.set(f.x(),f.y(),f.z());return level.hasChunkAt(block)&&TowerHybridProjection.eligibleExtraMaterial(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(level.getBlockState(block).getBlock()).toString());
        };
        a=a.stream().filter(eligible).toList();b=b.stream().filter(eligible).toList();
        var faces=TowerHybridProjection.missing(occupied,a,b,remaining);
        int[] desired=new int[faces.size()];for(int i=0;i<desired.length;i++)desired[i]=plane.subdivisions(faces.get(i),w,h);
        int[] count=surfaceCounts(desired,remaining,baseline.size());
        var out=new ArrayList<Cell>(baseline.size()+TowerCoverageBudget.total(count));out.addAll(baseline);var c=s.center();double depth=s.projection().depth();
        fillLoop:for(int i=0;i<faces.size();i++){
            var f=faces.get(i);int n=count[i];float half=.5f/n+.0003f;
            for(int y=0;y<n;y++)for(int x=0;x<n;x++){
                var center=f.point((x+.5)/n-.5,(y+.5)/n-.5);int pixel=plane.pixel(center,w,h);if(pixel<0)continue;
                out.add(new Cell((float)(center.x()+f.nx()*depth-c.x()),(float)(center.y()+f.ny()*depth-c.y()),(float)(center.z()+f.nz()*depth-c.z()),half,half,pixel,f.nx(),f.nz(),f.ny(),f,true));
                if(!fullCoverage&&(out.size()>=MAX_SURFACE_CELLS||out.size()-baseline.size()>=remaining))break fillLoop;
            }
        }
        return adaptPartialCells(List.copyOf(out),shapes,s,plane,w,h);
    }
    private static float lateralCenter(PartyNightShowSetup.Stage s){
        if(s.projection().angle()==null)return 0;var c=s.center();return (float)(((s.minX()+s.maxX()+1)*.5-c.x())*normalZ(s)-((s.minZ()+s.maxZ()+1)*.5-c.z())*normalX(s));
    }
    private static float normalX(PartyNightShowSetup.Stage s){return s.projection().angle()==null?s.facing().dx():(float)Math.sin(Math.toRadians(s.projection().angle()));}
    private static float normalZ(PartyNightShowSetup.Stage s){return s.projection().angle()==null?s.facing().dz():(float)-Math.cos(Math.toRadians(s.projection().angle()));}
    /** Orthographic rays walk voxel boundaries in the saved region, from the selected audience angle.
     * Image tiles follow the first solid block on each ray without changing terrain. */
    private static List<Cell> angledLayout(PartyNightShowSetup.Stage s,int w,int h){
        var level=Minecraft.getInstance().level;if(level==null)return List.of();
        var survey=TowerSurveyEditor.surveyView();var edited=TowerSurveyOverlay.projectionSource(s);
        int raySteps=Math.min(520,s.maxX()-s.minX()+s.maxZ()-s.minZ()+8);
        var c=s.center();var p=s.projection();double nx=normalX(s),nz=normalZ(s),rx=nz,rz=-nx;
        double u0=Double.POSITIVE_INFINITY,u1=Double.NEGATIVE_INFINITY,d0=Double.POSITIVE_INFINITY,d1=Double.NEGATIVE_INFINITY;
        for(double x:new double[]{s.minX()-c.x(),s.maxX()+1-c.x()})for(double z:new double[]{s.minZ()-c.z(),s.maxZ()+1-c.z()}){
            double u=x*rx+z*rz,d=x*nx+z*nz;u0=Math.min(u0,u);u1=Math.max(u1,u);d0=Math.min(d0,d);d1=Math.max(d1,d);
        }
        double baseW=u1-u0,baseH=s.height(),baseLeft=u0,baseBottom=s.minY()-c.y();var fit=p.fittedRect();
        if(fit!=null){baseLeft+=baseW*fit.left();baseBottom+=baseH*fit.bottom();baseW*=fit.width();baseH*=fit.height();}
        double imageW=baseW*p.scale(),imageH=baseH*p.scale(),left=baseLeft+(baseW-imageW)*.5+p.shiftX(),bottom=baseBottom+(baseH-imageH)*.5+p.shiftY();
        double dw=imageW/w,dh=imageH/h,maxY=s.maxY()+1-c.y(),minY=s.minY()-c.y();
        var out=new ArrayList<Cell>(Math.min(MAX_HD_CELLS,w*h));
        var block=new net.minecraft.core.BlockPos.MutableBlockPos();
        int rayBudget=Math.max(1,Math.min(MAX_HD_CELLS,8_000_000/raySteps)),stride=NightShowProjectionLayout.stride(w,h,rayBudget);
        for(int row=0;row<h;row+=stride)for(int col=0;col<w;col+=stride){
            int colEnd=Math.min(w,col+stride),rowEnd=Math.min(h,row+stride);
            double l=Math.max(u0,left+col*dw),r=Math.min(u1,left+colEnd*dw);
            double b=Math.max(minY,bottom+(h-rowEnd)*dh),t=Math.min(maxY,bottom+(h-row)*dh);
            if(r-l<.001||t-b<.001)continue;
            double u=(l+r)*.5,y=(b+t)*.5,front=d1+.01,sx=c.x()+rx*u+nx*front,sz=c.z()+rz*u+nz*front;
            int iy=(int)Math.floor(c.y()+y),ix=(int)Math.floor(sx),iz=(int)Math.floor(sz),fnx=0,fnz=0;
            double vx=-nx,vz=-nz,deltaX=Math.abs(vx)<1e-7?Double.POSITIVE_INFINITY:1/Math.abs(vx),deltaZ=Math.abs(vz)<1e-7?Double.POSITIVE_INFINITY:1/Math.abs(vz);
            int stepX=vx>0?1:-1,stepZ=vz>0?1:-1;
            double nextX=Double.isInfinite(deltaX)?deltaX:((stepX>0?ix+1:ix)-sx)/vx;
            double nextZ=Double.isInfinite(deltaZ)?deltaZ:((stepZ>0?iz+1:iz)-sz)/vz;
            double travel=0,extent=d1-d0+.03;
            for(int steps=0;steps<raySteps&&travel<=extent;steps++){
                if(ix>=s.minX()&&ix<=s.maxX()&&iz>=s.minZ()&&iz<=s.maxZ()&&iy>=s.minY()&&iy<=s.maxY()){
                    block.set(ix,iy,iz);
                    int sample=survey!=null?survey.sample(ix,iy,iz):edited==null?TowerSurveyProjectionSource.LIVE:edited.surface(ix,iy,iz);if(sample==TowerSurveyProjectionSource.LIVE)sample=!level.hasChunkAt(block)?-1:level.getBlockState(block).isAir()?0:1;
                    if(sample<0)break;
                    if(sample>0){
                        if(fnx==0&&fnz==0){if(Math.abs(nx)>=Math.abs(nz))fnx=nx>=0?1:-1;else fnz=nz>=0?1:-1;}
                        var face=new TowerPerspectiveProjection.Face(ix,iy,iz,fnx,0,fnz);
                        if(excluded(s,face))break;
                        double d=front-travel+p.depth()+.012;
                        out.add(new Cell((float)(rx*u+nx*d),(float)y,(float)(rz*u+nz*d),(float)((r-l)*.5+.001),(float)((t-b)*.5+.001),((row+rowEnd-1)/2)*w+(col+colEnd-1)/2,Float.NaN,Float.NaN,0,face,false));break;
                    }
                }
                if(nextX<nextZ){travel=nextX;nextX+=deltaX;ix+=stepX;fnx=-stepX;fnz=0;}
                else{travel=nextZ;nextZ+=deltaZ;iz+=stepZ;fnx=0;fnz=-stepZ;}
            }
        }
        if(p.smooth()&&!out.isEmpty()){
            // Put the silhouette's lit pixels in one continuous plane just in front of the nearest
            // sampled facade. The shape comes from ray hits, not from a rectangular overlay.
            double plane=out.stream().mapToDouble(tile->tile.x()*nx+tile.z()*nz).max().orElse(0)+.035;
            for(int i=0;i<out.size();i++){var tile=out.get(i);double side=tile.x()*rx+tile.z()*rz;
                out.set(i,new Cell((float)(rx*side+nx*plane),tile.y(),(float)(rz*side+nz*plane),tile.halfW(),tile.halfH(),tile.pixel(),Float.NaN,Float.NaN,0,tile.face(),false));
            }
        }
        return List.copyOf(out);
    }
    /** Explicit bounded silhouette fit from the same audience-facing solid sample rule used for wrap. */
    private static FacadeMask facadeMask(PartyNightShowSetup.Stage s,double angle,int minY,int rows){
        var level=Minecraft.getInstance().level;if(level==null)throw new IllegalArgumentException("No loaded Tower world.");
        var survey=TowerSurveyEditor.surveyView();var edited=TowerSurveyOverlay.projectionSource(s);var c=s.center();
        if(c==null||s.height()<2)throw new IllegalArgumentException("Set the stage bounds first.");
        double nx=Math.sin(Math.toRadians(angle)),nz=-Math.cos(Math.toRadians(angle)),rx=nz,rz=-nx;
        double u0=Double.POSITIVE_INFINITY,u1=Double.NEGATIVE_INFINITY,d0=Double.POSITIVE_INFINITY,d1=Double.NEGATIVE_INFINITY;
        for(double x:new double[]{s.minX()-c.x(),s.maxX()+1-c.x()})for(double z:new double[]{s.minZ()-c.z(),s.maxZ()+1-c.z()}){
            double u=x*rx+z*rz,d=x*nx+z*nz;u0=Math.min(u0,u);u1=Math.max(u1,u);d0=Math.min(d0,d);d1=Math.max(d1,d);
        }
        double vx=-nx,vz=-nz,deltaX=Math.abs(vx)<1e-7?Double.POSITIVE_INFINITY:1/Math.abs(vx),deltaZ=Math.abs(vz)<1e-7?Double.POSITIVE_INFINITY:1/Math.abs(vz),front=d1+.015,extent=d1-d0+.05;
        int stepX=vx>0?1:-1,stepZ=vz>0?1:-1,raySteps=Math.min(520,s.maxX()-s.minX()+s.maxZ()-s.minZ()+8);
        int cols=64;int height=s.maxY()-minY+1;boolean[] occupancy=new boolean[cols*rows],unknown=new boolean[cols*rows];double[] depths=new double[cols*rows];var block=new net.minecraft.core.BlockPos.MutableBlockPos();
        for(int row=0;row<rows;row++)for(int col=0;col<cols;col++){
            double u=u0+(u1-u0)*(col+.5)/cols,y=minY+height*(row+.5)/rows;
            double sx=c.x()+rx*u+nx*front,sz=c.z()+rz*u+nz*front;
            int iy=(int)Math.floor(y),ix=(int)Math.floor(sx),iz=(int)Math.floor(sz);
            double nextX=Double.isInfinite(deltaX)?deltaX:((stepX>0?ix+1:ix)-sx)/vx,nextZ=Double.isInfinite(deltaZ)?deltaZ:((stepZ>0?iz+1:iz)-sz)/vz,travel=0;
            for(int steps=0;steps<raySteps&&travel<=extent;steps++){
                if(ix>=s.minX()&&ix<=s.maxX()&&iz>=s.minZ()&&iz<=s.maxZ()&&iy>=minY&&iy<=s.maxY()){
                    block.set(ix,iy,iz);
                    int sample;
                    if(survey!=null)sample=survey.surfaceSample(ix,iy,iz);
                    else {sample=edited==null?TowerSurveyProjectionSource.LIVE:edited.surface(ix,iy,iz);if(sample==TowerSurveyProjectionSource.LIVE){if(!level.hasChunkAt(block))sample=-1;else {var state=level.getBlockState(block);sample=!state.isAir()&&!state.is(net.minecraft.tags.BlockTags.LEAVES)&&state.getFluidState().isEmpty()?1:0;}}}
                    if(sample<0){unknown[row*cols+col]=true;break;}
                    if(sample>0){occupancy[row*cols+col]=true;depths[row*cols+col]=front-travel+.08;break;}
                }
                if(nextX<nextZ){travel=nextX;nextX+=deltaX;ix+=stepX;}else{travel=nextZ;nextZ+=deltaZ;iz+=stepZ;}
            }
        }
        return new FacadeMask(occupancy,unknown,depths,cols,rows,minY,height,u0,u1,c,nx,nz);
    }
    record ScanEdge(PartyNightShowSetup.Point a,PartyNightShowSetup.Point b){}
    private record FacadeMask(boolean[] occupied,boolean[] unknown,double[] depths,int cols,int rows,int minY,int height,double u0,double u1,PartyNightShowSetup.Point center,double nx,double nz){
        int unknownCount(int startRow){int n=0;for(int i=startRow*cols;i<unknown.length;i++)if(unknown[i])n++;return n;}
        boolean[] cropped(int startRow){return java.util.Arrays.copyOfRange(occupied,startRow*cols,occupied.length);}
        PartyNightShowSetup.Point point(int x,int y,double d){double u=u0+(u1-u0)*x/cols,v=minY+(double)height*y/rows;return new PartyNightShowSetup.Point(center.x()+nz*u+nx*d,v,center.z()-nx*u+nz*d);}
    }
    static TowerProjectionFit.Result autoFit(PartyNightShowSetup.Stage s,double angle){
        var m=facadeMask(s,angle,s.minY(),64);
        if(m.unknownCount(0)>m.cols()*m.rows()/5)throw new IllegalArgumentException("Too much of the Tower is not loaded. Move closer or import the full edited survey first.");
        return TowerProjectionFit.fit(m.occupied(),m.cols(),m.rows(),s.projection().mirrored());
    }
    static java.util.List<ScanEdge> actualOutline(PartyNightShowSetup.Stage s,double angle){
        var m=facadeMask(s,angle,s.minY(),96);var edges=TowerProjectionFit.outerEdges(m.occupied(),m.cols(),m.rows());
        if(edges.isEmpty()||m.unknownCount(0)>m.cols()*m.rows()/5)throw new IllegalArgumentException("Not enough loaded facade. Move closer or import the full edited survey first.");
        var out=new java.util.ArrayList<ScanEdge>(edges.size());
        for(var e:edges){double d=m.depths()[e.owner()];out.add(new ScanEdge(m.point(e.x(),e.y(),d),m.point(e.x2(),e.y2(),d)));}
        return java.util.List.copyOf(out);
    }
    record Extension(int blocks,double score){}
    static Extension autoExtend(PartyNightShowSetup.Stage s,double angle){
        int sx=s.maxX()-s.minX()+1,sz=s.maxZ()-s.minZ()+1;
        int max=Math.min(32,Math.min(256-s.height(),(int)(TowerSurveyModel.MAX_VOLUME/((long)sx*sz))-s.height()));
        max=Math.min(max,s.minY()+2048);var survey=TowerSurveyEditor.surveyView();
        if(survey!=null)max=Math.min(max,s.minY()-survey.oy());
        if(max<3)throw new IllegalArgumentException("No verified lower survey space within the stage limit. Use a larger edited survey or choose a manual lower bound.");
        var m=facadeMask(s,angle,s.minY()-max,96);
        int oldStart=(int)Math.round(max*(double)m.rows()/m.height());
        double baseline=0;
        if(m.unknownCount(oldStart)>(m.rows()-oldStart)*m.cols()/5)throw new IllegalArgumentException("Current facade is not fully loaded; move closer or use the edited survey.");
        try{baseline=TowerProjectionFit.fit(m.cropped(oldStart),m.cols(),m.rows()-oldStart,s.projection().mirrored()).score();}catch(IllegalArgumentException ignored){}
        int bestN=0;double best=baseline;
        for(int n=3;n<=max;n+=2){
            int start=(int)Math.round((max-n)*(double)m.rows()/m.height()),added=oldStart-start,rows=m.rows()-start;
            if(added<1||m.unknownCount(start)>rows*m.cols()/5)continue;
            boolean[] mask=m.cropped(start);
            if(!TowerProjectionFit.credibleExtension(mask,m.cols(),rows,added))continue;
            try{var result=TowerProjectionFit.fit(mask,m.cols(),rows,s.projection().mirrored());if(result.score()>=.45&&result.score()>best+.008){best=result.score();bestN=n;}}catch(IllegalArgumentException ignored){}
        }
        if(bestN==0||best<baseline+.035)throw new IllegalArgumentException("Couldn't reliably identify a lower facade rather than ground/scenery. Use /amap show expand bottom <blocks> then scanoutline and autofit; no bounds changed.");
        return new Extension(bestN,best);
    }
    private record VisibleFace(int x,int y,int z,int nx,int nz){}
    /** Project original pixels orthographically onto true exposed block faces, not a floating screen. */
    private static List<Cell> conformingLayout(PartyNightShowSetup.Stage s,int w,int h){
        var level=Minecraft.getInstance().level;if(level==null)return List.of();
        var survey=TowerSurveyEditor.surveyView();var edited=TowerSurveyOverlay.projectionSource(s);
        int raySteps=Math.min(520,s.maxX()-s.minX()+s.maxZ()-s.minZ()+8);
        var c=s.center();var p=s.projection();double nx=normalX(s),nz=normalZ(s),rx=nz,rz=-nx;
        double u0=Double.POSITIVE_INFINITY,u1=Double.NEGATIVE_INFINITY,d0=Double.POSITIVE_INFINITY,d1=Double.NEGATIVE_INFINITY;
        for(double x:new double[]{s.minX()-c.x(),s.maxX()+1-c.x()})for(double z:new double[]{s.minZ()-c.z(),s.maxZ()+1-c.z()}){
            double u=x*rx+z*rz,d=x*nx+z*nz;u0=Math.min(u0,u);u1=Math.max(u1,u);d0=Math.min(d0,d);d1=Math.max(d1,d);
        }
        double baseW=u1-u0,baseH=s.height(),baseLeft=u0,baseBottom=s.minY()-c.y();var fit=p.fittedRect();
        if(fit!=null){baseLeft+=baseW*fit.left();baseBottom+=baseH*fit.bottom();baseW*=fit.width();baseH*=fit.height();}
        double imageW=baseW*p.scale(),imageH=baseH*p.scale(),left=baseLeft+(baseW-imageW)*.5+p.shiftX(),bottom=baseBottom+(baseH-imageH)*.5+p.shiftY();
        double dw=imageW/w,dh=imageH/h,minY=s.minY()-c.y(),maxY=s.maxY()+1-c.y(),front=d1+.015;
        int cols=Math.min(160,Math.max(w,(int)Math.ceil((u1-u0)*2))),rows=Math.min(160,Math.max(h,s.height()*2));
        // Bound worst-case DDA work even for the larger Tower boxes.
        int rayBudget=Math.max(1,8_000_000/Math.max(1,raySteps));while((long)cols*rows>rayBudget){if(cols>=rows)cols--;else rows--;}
        double vx=-nx,vz=-nz,deltaX=Math.abs(vx)<1e-7?Double.POSITIVE_INFINITY:1/Math.abs(vx),deltaZ=Math.abs(vz)<1e-7?Double.POSITIVE_INFINITY:1/Math.abs(vz);
        int stepX=vx>0?1:-1,stepZ=vz>0?1:-1;
        var found=new LinkedHashSet<VisibleFace>();var block=new net.minecraft.core.BlockPos.MutableBlockPos();
        for(int row=0;row<rows;row++)for(int col=0;col<cols;col++){
            double u=u0+(u1-u0)*(col+.5)/cols,y=minY+(maxY-minY)*(row+.5)/rows;
            double sx=c.x()+rx*u+nx*front,sz=c.z()+rz*u+nz*front;
            int iy=(int)Math.floor(c.y()+y),ix=(int)Math.floor(sx),iz=(int)Math.floor(sz),fnx=0,fnz=0;
            double nextX=Double.isInfinite(deltaX)?deltaX:((stepX>0?ix+1:ix)-sx)/vx,nextZ=Double.isInfinite(deltaZ)?deltaZ:((stepZ>0?iz+1:iz)-sz)/vz;
            double travel=0,extent=d1-d0+.05;
            for(int steps=0;steps<raySteps&&travel<=extent;steps++){
                if(ix>=s.minX()&&ix<=s.maxX()&&iz>=s.minZ()&&iz<=s.maxZ()&&iy>=s.minY()&&iy<=s.maxY()){
                    block.set(ix,iy,iz);
                    int sample;
                    if(survey!=null)sample=survey.surfaceSample(ix,iy,iz);
                    else {sample=edited==null?TowerSurveyProjectionSource.LIVE:edited.surface(ix,iy,iz);if(sample==TowerSurveyProjectionSource.LIVE){if(!level.hasChunkAt(block))sample=-1;else {var state=level.getBlockState(block);sample=!state.isAir()&&!state.is(net.minecraft.tags.BlockTags.LEAVES)&&state.getFluidState().isEmpty()?1:0;}}}
                    if(sample<0)break;
                    if(sample>0){
                        if(fnx==0&&fnz==0){if(Math.abs(nx)>=Math.abs(nz))fnx=nx>=0?1:-1;else fnz=nz>=0?1:-1;}
                        found.add(new VisibleFace(ix,iy,iz,fnx,fnz));break;
                    }
                }
                if(nextX<nextZ){travel=nextX;nextX+=deltaX;ix+=stepX;fnx=-stepX;fnz=0;}
                else{travel=nextZ;nextZ+=deltaZ;iz+=stepZ;fnx=0;fnz=-stepZ;}
            }
        }
        var out=new ArrayList<Cell>(Math.min(MAX_SURFACE_CELLS,Math.max(w*h,found.size())));
        for(var face:found){
            if(excluded(s,new TowerPerspectiveProjection.Face(face.x(),face.y(),face.z(),face.nx(),0,face.nz())))continue;
            double fx=face.x()+.5+face.nx()*.5-c.x(),fz=face.z()+.5+face.nz()*.5-c.z(),fy=face.y()-c.y();
            double frx=face.nz(),frz=-face.nx(),cos=frx*rx+frz*rz;if(cos<.0001)continue;
            double midU=fx*rx+fz*rz,fu0=Math.max(left,midU-cos*.5),fu1=Math.min(left+imageW,midU+cos*.5);
            double fv0=Math.max(bottom,fy),fv1=Math.min(bottom+imageH,fy+1);
            if(fu1-fu0<1e-6||fv1-fv0<1e-6)continue;
            int cu=Math.max(0,(int)Math.floor((fu0-left)/dw)),cuEnd=Math.min(w-1,(int)Math.ceil((fu1-left)/dw)-1);
            int rv=Math.max(0,(int)Math.floor((fv0-bottom)/dh)),rvEnd=Math.min(h-1,(int)Math.ceil((fv1-bottom)/dh)-1);
            // Refinement is optional; never sacrifice an entire conforming face in FULL mode.
            if(fullCoverage&&TowerCoverageBudget.coarse(out.size(),(cuEnd-cu+1)*(rvEnd-rv+1),TowerDetailAtlas.CAPACITY)){
                double mid=(fu0+fu1)*.5,vertical=(fv0+fv1)*.5,side=(mid-midU)/cos,depth=p.depth();
                int u=Math.max(0,Math.min(w-1,(int)((mid-left)/dw))),v=Math.max(0,Math.min(h-1,(int)((vertical-bottom)/dh)));
                out.add(new Cell((float)(fx+frx*side+face.nx()*depth),(float)vertical,(float)(fz+frz*side+face.nz()*depth),(float)((fu1-fu0)/(2*cos)+.0003),(float)((fv1-fv0)*.5+.0003),(h-1-v)*w+u,face.nx(),face.nz(),0,new TowerPerspectiveProjection.Face(face.x(),face.y(),face.z(),face.nx(),0,face.nz()),false));
                continue;
            }
            for(int v=rv;v<=rvEnd;v++)for(int u=cu;u<=cuEnd;u++){
                if(!fullCoverage&&out.size()>=MAX_SURFACE_CELLS)return List.copyOf(out);
                double l=Math.max(fu0,left+u*dw),r=Math.min(fu1,left+(u+1)*dw),b=Math.max(fv0,bottom+v*dh),t=Math.min(fv1,bottom+(v+1)*dh);
                if(r-l<1e-6||t-b<1e-6)continue;
                double side=((l+r)*.5-midU)/cos,depth=p.depth();
                out.add(new Cell((float)(fx+frx*side+face.nx()*depth),(float)((b+t)*.5),(float)(fz+frz*side+face.nz()*depth),(float)((r-l)/(2*cos)+.0003),(float)((t-b)*.5+.0003),(h-1-v)*w+u,face.nx(),face.nz(),0,new TowerPerspectiveProjection.Face(face.x(),face.y(),face.z(),face.nx(),0,face.nz()),false));
            }
        }
        return List.copyOf(out);
    }
    // A padded 4x4 sample atlas: one unchanged world quad per existing mapped tile.
    private static final Identifier DETAIL_TEXTURE=Identifier.fromNamespaceAndPath("partygames","dynamic/tower_detail_atlas");
    private static final java.nio.file.Path DETAIL_PREF=net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("partygames-tower-detail.txt");
    private static int detailResolution=readDetailPreference();
    private static boolean detailFailed;
    private static com.mojang.blaze3d.platform.NativeImage detailImage;
    private static net.minecraft.client.renderer.texture.DynamicTexture detailTexture;
    private static List<Cell> detailCells=List.of();
    private static PartyNightShowSetup.Stage detailStage;
    private static int detailW,detailH,detailBucket=-1;
    private static int[] detailSamples=new int[0],detailColors=new int[0];
    private static boolean[] detailVisible=new boolean[0];
    private static NightShowFrames.Frame detailA,detailB;
    private static int readDetailPreference(){try{if(java.nio.file.Files.exists(DETAIL_PREF)){String raw=java.nio.file.Files.readString(DETAIL_PREF).trim();if(raw.equals("1")||raw.equals("v2:1"))return 1;if(raw.equals("v2:2"))return 2;}}catch(Exception ignored){}return 4;}
    static int detailMode(int mode,FabricClientCommandSource src){
        if(mode==1||mode==2||mode==4){try{java.nio.file.Files.writeString(DETAIL_PREF,"v2:"+mode);detailResolution=mode;detailFailed=false;detailStage=null;detailBucket=-1;}catch(Exception ex){return feedback(src,"Couldn't save detail setting; previous setting kept.",false);}}
        else if(mode!=0)return feedback(src,"Choose detail 1, 2 or 4.",false);
        return feedback(src,"Tower projection detail: "+(detailResolution>1?detailResolution+" x "+detailResolution+" color samples per calibrated tile (same geometry; source resolution unchanged)":"1 color sample per tile")+(detailFailed?" • texture unavailable, flat fallback.":""),true);
    }
    private static void mapDetail(List<Cell> surface,PartyNightShowSetup.Stage s,int w,int h){
        detailCells=surface;detailStage=s;detailW=w;detailH=h;detailSamples=new int[surface.size()*detailResolution*detailResolution];detailColors=new int[detailSamples.length];detailVisible=new boolean[surface.size()];detailA=detailB=null;detailBucket=-1;
        var p=s.projection();var c=s.center();float nx=normalX(s),nz=normalZ(s);
        var plane=p.angle()!=null&&(p.perspective()==null||p.hybrid()!=null)?hybridPlane(s):null;
        TowerPerspectiveProjection.Camera camera=null;
        if(plane==null&&p.perspective()!=null&&s.viewer()!=null){var viewer=s.viewer();camera=TowerPerspectiveProjection.Camera.of(new TowerPerspectiveProjection.Vec(viewer.x(),viewer.y(),viewer.z()),p.perspective());}
        for(int i=0;i<surface.size();i++){
            var tile=surface.get(i);float fx=Float.isNaN(tile.nx())?nx:tile.nx(),fz=Float.isNaN(tile.nz())?nz:tile.nz();
            double bx=tile.x()+c.x()-fx*p.depth(),by=tile.y()+c.y()-tile.ny()*p.depth(),bz=tile.z()+c.z()-fz*p.depth();
            if(tile.ny()!=0){bx=tile.x()+c.x();bz=tile.z()+c.z();}
            int center=sampleDetail(plane,camera,bx,by,bz,w,h);
            int resolution=detailResolution,samples=resolution*resolution;
            for(int q=0;q<samples;q++){
                double u=TowerDetailAtlas.offset(q%resolution,resolution)*tile.halfW(),up=-TowerDetailAtlas.offset(q/resolution,resolution)*tile.halfH();
                double dx=tile.ny()!=0?u:fz*u,dy=tile.ny()!=0?0:up,dz=tile.ny()!=0?-up*tile.ny():-fx*u;
                int pixel;
                if(plane!=null||camera!=null){int raw=sampleDetail(plane,camera,bx+dx,by+dy,bz+dz,w,h);pixel=TowerDetailAtlas.reanchor(tile.pixel(),center,raw,w,h);}
                else {double px=tile.pixel()%w+.5+u*w/Math.max(.001,s.width()*p.scale()),py=tile.pixel()/w+.5-up*h/Math.max(.001,s.height()*p.scale());pixel=TowerDetailAtlas.clampPixel(px,py,w,h);}
                detailSamples[i*samples+q]=sourcePixel(pixel,w,h,s);
            }
        }
    }
    private static int sampleDetail(TowerHybridProjection.Plane plane,TowerPerspectiveProjection.Camera camera,double x,double y,double z,int w,int h){
        if(plane==null&&camera==null)return -1;
        var at=new TowerPerspectiveProjection.Vec(x,y,z);
        return plane!=null?plane.pixel(at,w,h):camera.pixel(at,w,h);
    }
    /** At most one texture upload per 100 ms of show time. Colors are calculated once per source pixel, not per quad. */
    private static boolean prepareDetail(List<Cell> surface,PartyNightShowSetup.Stage s,int w,int h,NightShowFrames.Frame a,NightShowFrames.Frame b,double fraction,int period){
        if(detailResolution==1||detailFailed||surface.isEmpty()||surface.size()>TowerDetailAtlas.CAPACITY||a==null||b==null)return false;
        try{
            if(detailTexture==null){
                detailImage=new com.mojang.blaze3d.platform.NativeImage(TowerDetailAtlas.WIDTH,TowerDetailAtlas.HEIGHT,true);
                detailTexture=new net.minecraft.client.renderer.texture.DynamicTexture(()->"Tower high-resolution detail",detailImage);
                Minecraft.getInstance().getTextureManager().register(DETAIL_TEXTURE,detailTexture);
            }
            if(detailStage!=s||detailCells!=surface||detailW!=w||detailH!=h)mapDetail(surface,s,w,h);
            int steps=Math.max(1,(period+99)/100),bucket=Math.min(steps,(int)Math.floor(Math.max(0,Math.min(1,fraction))*steps));
            boolean first=detailA==null;
            if(!first&&detailA==a&&detailB==b&&detailBucket==bucket)return true;
            detailA=a;detailB=b;detailBucket=bucket;
            double f=bucket/(double)steps;var align=s.projection();
            int[] base=new int[w*h],extra=new int[w*h];double gain=align.hybrid()==null?1:align.hybrid().fillGain();
            for(int j=0;j<base.length;j++){
                int rgb=NightShowFrames.blend(NightShowFrames.pixel(a,j),NightShowFrames.pixel(b,j),f);
                double row=(j/w)/(double)Math.max(1,h-1);
                base[j]=TowerProjectionLight.color(rgb,align.opacity(),align.lowerLight(),row,s.darkFill(),faceEnhance);
                extra[j]=gain==1?base[j]:TowerProjectionLight.color(rgb,align.opacity()*gain,align.lowerLight(),row,s.darkFill(),faceEnhance);
            }
            boolean changed=first;int resolution=detailResolution,samples=resolution*resolution;
            for(int i=0;i<surface.size();i++){
                boolean lit=false;var palette=surface.get(i).extra()?extra:base;
                for(int q=0;q<samples;q++){
                    int k=i*samples+q,color=palette[detailSamples[k]];lit|=(color>>>24)!=0;
                    if(first||detailColors[k]!=color){
                        detailColors[k]=color;changed=true;int x=TowerDetailAtlas.tileX(i),y=TowerDetailAtlas.tileY(i),cx=q%resolution,cy=q/resolution;
                        for(int yy=TowerDetailAtlas.start(cy,resolution);yy<TowerDetailAtlas.end(cy,resolution);yy++)
                            for(int xx=TowerDetailAtlas.start(cx,resolution);xx<TowerDetailAtlas.end(cx,resolution);xx++)detailImage.setPixel(x+xx,y+yy,color);
                    }
                }detailVisible[i]=lit;
            }
            if(changed)detailTexture.upload();return true;
        }catch(RuntimeException ex){detailFailed=true;try{if(detailTexture!=null)detailTexture.close();else if(detailImage!=null)detailImage.close();}catch(RuntimeException ignored){}detailTexture=null;detailImage=null;detailStage=null;notice("Tower detail texture unavailable; using flat color. /amap show projection detail 4 retries.");return false;}
    }
    private static void detailQuad(VertexConsumer out,PoseStack.Pose pose,Cell tile,float nx,float nz,int index){
        if(!detailVisible[index])return;
        float u0=TowerDetailAtlas.u0(index),u1=TowerDetailAtlas.u1(index),v0=TowerDetailAtlas.v0(index),v1=TowerDetailAtlas.v1(index);
        float x=tile.x(),y=tile.y(),z=tile.z(),w=tile.halfW(),h=tile.halfH();int white=0xffffffff;
        if(tile.ny()!=0){
            h*=tile.ny();vertex3(out,pose,x-w,y,z+h,u0,v1,0,tile.ny(),0,white);vertex3(out,pose,x+w,y,z+h,u1,v1,0,tile.ny(),0,white);vertex3(out,pose,x+w,y,z-h,u1,v0,0,tile.ny(),0,white);vertex3(out,pose,x-w,y,z-h,u0,v0,0,tile.ny(),0,white);return;
        }
        float fx=Float.isNaN(tile.nx())?nx:tile.nx(),fz=Float.isNaN(tile.nz())?nz:tile.nz(),dx=fz*w,dz=-fx*w;
        vertex(out,pose,x-dx,y-h,z-dz,u0,v1,fx,fz,white);vertex(out,pose,x+dx,y-h,z+dz,u1,v1,fx,fz,white);vertex(out,pose,x+dx,y+h,z+dz,u1,v0,fx,fz,white);vertex(out,pose,x-dx,y+h,z-dz,u0,v0,fx,fz,white);
    }
    private static void surfaceQuad(VertexConsumer out,PoseStack.Pose pose,Cell tile,float nx,float nz,int color){
        if(tile.ny()!=0){float x=tile.x(),y=tile.y(),z=tile.z(),w=tile.halfW(),h=tile.halfH()*tile.ny();
            vertex3(out,pose,x-w,y,z+h,0,1,0,tile.ny(),0,color);vertex3(out,pose,x+w,y,z+h,1,1,0,tile.ny(),0,color);vertex3(out,pose,x+w,y,z-h,1,0,0,tile.ny(),0,color);vertex3(out,pose,x-w,y,z-h,0,0,0,tile.ny(),0,color);return;}
        float fx=Float.isNaN(tile.nx())?nx:tile.nx(),fz=Float.isNaN(tile.nz())?nz:tile.nz();
        quad(out,pose,tile.x(),tile.y(),tile.z(),tile.halfW(),tile.halfH(),fz,-fx,fx,fz,color);
    }
    private static float medianSurface(PartyNightShowSetup.Stage current){
        var perspective=current.projection().perspective();if(perspective!=null&&perspective.dronePlane()!=null)return perspective.dronePlane().floatValue();var hybrid=current.projection().hybrid();if(hybrid!=null&&hybrid.dronePlane()!=null)return hybrid.dronePlane().floatValue();
        var c=current.center();float nx=normalX(current),nz=normalZ(current);
        if(current.projection().angle()!=null&&perspective==null){var mapped=stage==current?cells:previewCellsStage==current?previewCells:List.<Cell>of();if(!mapped.isEmpty()){double[] ds=mapped.stream().filter(t->!t.extra()).mapToDouble(t->t.x()*nx+t.z()*nz).sorted().toArray();if(ds.length>0)return (float)(ds[ds.length/2]-current.projection().depth());}}
        if(current.facade().isEmpty())return (float)((current.frontX()-c.x())*nx+(current.frontZ()-c.z())*nz);
        double[] levels=current.facade().stream().mapToDouble(f->(f.x()+.5-c.x())*nx+(f.z()+.5-c.z())*nz+.5).sorted().toArray();
        int mid=levels.length/2;return(float)(levels.length%2==0?(levels[mid-1]+levels[mid])*.5:levels[mid]);
    }
    private static void buildCells(){
        if(data==null||stage==null)return;
        cells=layout(stage,data.width(),data.height());sampledPlane=medianSurface(stage);
        // Resolve actual fixture positions once from the mapped physical faces,
        // not from the drone plane or by scanning all cells every rendered frame.
        var center=stage.center();var beamSurfaces=new ArrayList<TowerShowBeams.Vec>();
        for(var tile:cells)if(!tile.extra()){
            var face=tile.face();
            if(face!=null)beamSurfaces.add(new TowerShowBeams.Vec(face.x()+.5+face.nx()*.5-center.x(),face.y()+.5+face.ny()*.5-center.y(),face.z()+.5+face.nz()*.5-center.z()));
            else beamSurfaces.add(new TowerShowBeams.Vec(tile.x(),tile.y(),tile.z()));
        }
        float nx=normalX(stage),nz=normalZ(stage);var viewer=stage.viewer();
        var view=viewer==null?new TowerShowBeams.Vec(nx*80,0,nz*80):new TowerShowBeams.Vec(viewer.x()-center.x(),viewer.y()-center.y(),viewer.z()-center.z());
        activeBeamPlan=TowerShowBeams.plan(beamSurfaces,new TowerShowBeams.Vec(nx,0,nz),view,stage.width(),stage.height(),stage.minY()-center.y(),sampledPlane);
    }
    private static int sourcePixel(int pixel,int width,int height,PartyNightShowSetup.Stage stage){pixel=TowerUpperProjectionWarp.pixel(pixel,width,height,stage.upperWarp());boolean mirrored=stage.projection().mirrored();return mirrored?(pixel/width)*width+width-1-(pixel%width):pixel;}
    private static int calibrationColor(int pixel,int w,int h){
        int x=pixel%w,y=pixel/w;
        if(x==0||y==0||x==w-1||y==h-1)return 0xffe9c450;
        if(Math.abs(x-w/2)<=1||Math.abs(y-h/2)<=1)return 0xffe6f4ff;
        int[] colors={0xffa72e3f,0xff296fb8,0xff389c62,0xff7b4ab2};
        return colors[(x<w/2?0:1)+(y<h/2?0:2)];
    }
    private record DronePlacement(float plane,float shiftX,float shiftY,float size,float spread){}
    static PartyNightShowSetup.Point effectiveDroneAnchor(PartyNightShowSetup.Stage s){
        var p=s.projection();if(p.droneAnchor()!=null)return p.droneAnchor();
        float plane=stage==s?(float)(sampledPlane+p.depth()):previewCellsStage==s?(float)(previewPlane+p.depth()):(float)(medianSurface(s)+p.depth());
        var d=dronePlacement(s,plane);var c=s.center();float nx=normalX(s),nz=normalZ(s);
        return new PartyNightShowSetup.Point(c.x()+nx*d.plane()+nz*d.shiftX(),c.y()+d.shiftY(),c.z()+nz*d.plane()-nx*d.shiftX());
    }
    private static DronePlacement dronePlacement(PartyNightShowSetup.Stage s,float defaultPlane){
        var p=s.projection();var c=s.center();var anchor=p.droneAnchor();
        if(anchor==null)return new DronePlacement(defaultPlane,(float)p.droneProjectionShiftX()+lateralCenter(s),(float)(p.droneProjectionShiftY()+s.height()*(1-p.droneProjectionScale())*.5),(float)p.droneSize(),(float)p.droneSpread());
        float nx=normalX(s),nz=normalZ(s);
        double x=anchor.x()-c.x(),z=anchor.z()-c.z();
        return new DronePlacement((float)(x*nx+z*nz),(float)(x*nz-z*nx),(float)(anchor.y()-c.y()),(float)p.droneSize(),(float)p.droneSpread());
    }

    /** Inspect a real aimed face against the exact cached static projection. No rescan or world mutations. */
    static int probeProjection(PartyNightShowSetup.Stage s,net.minecraft.world.phys.BlockHitResult hit,FabricClientCommandSource src){
        var pos=hit.getBlockPos();var d=hit.getDirection();int x=pos.getX(),y=pos.getY(),z=pos.getZ(),nx=d.getStepX(),ny=d.getStepY(),nz=d.getStepZ();
        var mc=Minecraft.getInstance();if(mc.level==null||!mc.level.hasChunkAt(pos))return feedback(src,"Target block is not loaded.",false);
        String material=net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(mc.level.getBlockState(pos).getBlock()).toString();
        String label="Probe "+x+" "+y+" "+z+" "+d.name()+" "+material;
        int w=s.maxX()-s.minX()+1,h=s.height(),dep=s.maxZ()-s.minZ()+1,xx=x-s.minX(),yy=y-s.minY(),zz=z-s.minZ();
        if(xx<0||yy<0||zz<0||xx>=w||yy>=h||zz>=dep)return feedback(src,label+" • outside selected stage bounds.",false);
        boolean sea=TowerProjectionMarkers.excludes(s.markers(),w,h,dep,xx,yy,zz),region=s.excluded(x,y,z,nx,ny,nz);
        int radius=s.markers().radius();boolean direct=TowerProjectionMarkers.pointsToward(new HashSet<>(s.markers().glowSeeds()),xx,yy,zz,nx,ny,nz);
        long wanted=s.markers().glowSeeds().stream().filter(q->{long dx=q.x()-xx,dy=q.y()-yy,dz=q.z()-zz;return dx*dx+dy*dy+dz*dz<=radius*radius;}).count();
        if(previewCellsStage!=s||projectionPreviewMs<0||data==null)return feedback(src,label+" • glow seeds nearby: "+wanted+" • sea excluded: "+sea+" • region excluded: "+region+" • run a static frame first, then probe again.",false);
        var f=new TowerPerspectiveProjection.Face(x,y,z,nx,ny,nz);int sw=previewGridW,sh=previewGridH;var frame=data.frames().get(data.index(projectionPreviewMs));
        int count=0,dark=0,other=0,firstPixel=-1;String rgb="";
        for(Cell tile:previewCells){var face=tile.face();if(face==null||face.x()!=x||face.y()!=y||face.z()!=z)continue;if(!face.equals(f)){other++;continue;}count++;int pixel=sourcePixel(tile.pixel(),sw,sh,s);int color=NightShowFrames.pixel(frame,pixel);if(TowerProjectionLight.color(color,s.projection().opacity())==0)dark++;if(firstPixel<0){firstPixel=pixel;rgb=String.format(java.util.Locale.ROOT,"#%06X",color&0xffffff);}}
        int center=-1;String centerRGB="outside source";
        if(s.projection().angle()!=null&&(s.projection().perspective()==null||s.projection().hybrid()!=null)){center=hybridPlane(s).pixel(f.center(),sw,sh);if(center>=0){center=sourcePixel(center,sw,sh,s);centerRGB=String.format(java.util.Locale.ROOT,"#%06X",NightShowFrames.pixel(frame,center)&0xffffff);}}
        String uv=firstPixel>=0?(firstPixel%sw)+","+(firstPixel/sw)+" "+rgb:"center "+(center>=0?(center%sw)+","+(center/sw)+" "+centerRGB:centerRGB);
        var side=s.sideViewer();double dot=side==null?Double.NaN:(side.x()-x-.5)*nx+(side.y()+1.62-y-.5)*ny+(side.z()-z-.5)*nz;
        var neighborPos=new net.minecraft.core.BlockPos(x+nx,y+ny,z+nz);boolean neighborLoaded=mc.level.hasChunkAt(neighborPos);
        String neighborName=neighborLoaded?net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(mc.level.getBlockState(neighborPos).getBlock()).toString():"UNLOADED";
        var shapes=new PartialShapes(mc.level,s);var shape=shapes.sample(x,y,z);var neighborShape=shapes.sample(x+nx,y+ny,z+nz);
        boolean markerIgnored=shapes.temporary(x+nx,y+ny,z+nz);
        int exposedPatches=0,validPatches=0;if(shape!=null&&s.projection().hybrid()!=null){var plane=hybridPlane(s);for(var patch:TowerPartialGeometry.patches(shape,f))for(var part:TowerPartialGeometry.exposed(patch,f,neighborShape)){exposedPatches++;if(plane.pixel(part.center(f),sw,sh)>=0)validPatches++;}}
        var candidateList=TowerProjectionMarkers.expanded(s.markers(),w,h,dep);boolean candidate=candidateList!=null&&candidateList.contains(TowerProjectionMarkers.pack(xx,yy,zz));
        boolean hybrid=s.projection().hybrid()!=null&&s.projection().angle()!=null&&!s.projection().smooth()&&s.viewer()!=null;
        String route=hybrid?(TowerSurveyEditor.surveyView()!=null?"hybrid survey preview (markers disabled)":"hybrid live geometry"):s.projection().perspective()!=null?"perspective":"standard";
        String gate=count>0?"mapped":!hybrid?"not hybrid":TowerSurveyEditor.surveyView()!=null?"survey overlay active":sea||region?"excluded":candidateList==null?"candidate cap":!candidate?"not candidate":shape==null?"target unloaded":!TowerHybridProjection.eligibleExtraMaterial(material)?"material filtered":exposedPatches==0?(neighborLoaded?"boundary blocked":"neighbor unloaded"):validPatches==0?"patch outside source":"live geometry eligible; cached/budget omission";
        return feedback(src,label+" • tiles on aimed face "+count+" ("+dark+" source-dark); other faces "+other+" • UV "+uv+" • wanted seeds "+wanted+" • direct face marker "+direct+" • sea excluded "+sea+" • region excluded "+region+" • side viewer "+(side==null?"not set":String.format(java.util.Locale.ROOT,"dot %.2f",dot))+" • budget "+budgetLabel()+" • live neighbor "+neighborName+(markerIgnored?" (verified temporary, geometry ignored)":"")+" • exposed/UV patches "+exposedPatches+"/"+validPatches+" • candidate "+candidate+" • route "+route+" • cached tiles "+previewCells.size()+" • result "+gate,true);
    }

    private static void renderProjectionPreview(LevelRenderContext ctx,PoseStack stack){
        if(!projectionPreviewVisible())return;
        var s=PartyNightShowSetup.named(projectionPreviewName);
        if(!inWorld(s)||(!dronePreviewOnly&&!hasProjection(s))||!near(s))return;
        var ref=data;NightShowFrames.Frame frame=projectionPreviewMs<0||ref==null?null:ref.frames().get(ref.index(projectionPreviewMs));
        int w=frame==null?24:ref.width(),h=frame==null?32:ref.height();
        var surveyView=TowerSurveyEditor.surveyView();if(previewCellsStage!=s||previewGridW!=w||previewGridH!=h||!java.util.Objects.equals(previewSurveyView,surveyView)||loadedMarkerChunk()){previewSurveyView=surveyView;previewCellsStage=s;previewGridW=w;previewGridH=h;previewCells=layout(s,w,h);previewPlane=medianSurface(s);}
        var surface=previewCells;
        if(frame!=null&&!dronePreviewOnly&&(previewCoverageStage!=s||previewCoverageMs!=projectionPreviewMs)){previewCoverageStage=s;previewCoverageMs=projectionPreviewMs;int dark=0;
            for(Cell cell:surface){int pixel=sourcePixel(cell.pixel(),w,h,s);if(TowerProjectionLight.color(NightShowFrames.pixel(frame,pixel),s.projection().opacity())==0)dark++;}
            notice("Frame coverage: "+surface.size()+" mapped tiles; "+dark+" source-dark tiles "+(s.darkFill()?"shaded":"transparent")+". Unmapped surfaces are not counted.");}
        var c=s.center();float nx=normalX(s),nz=normalZ(s),rx=nz,rz=-nx;
        var a=s.projection();float scale=(float)(s.height()/1000d*a.droneProjectionScale());var drone=dronePlacement(s,(float)(previewPlane+a.depth()));boolean low=reduced;
        stack.pushPose();stack.translate(c.x(),c.y(),c.z());
        boolean detailed=frame!=null&&!dronePreviewOnly&&prepareDetail(surface,s,w,h,frame,frame,0,ref.period());
        if(detailed)ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entityTranslucent(DETAIL_TEXTURE),(pose,out)->{for(int i=0;i<surface.size();i++)detailQuad(out,pose,surface.get(i),nx,nz,i);});
        else if(!dronePreviewOnly)ctx.submitNodeCollector().submitCustomGeometry(stack,frame==null?RenderTypes.entitySolid(CANVAS):RenderTypes.entityTranslucent(CANVAS),(pose,out)->{
            for(var tile:surface){
                int pixel=sourcePixel(tile.pixel(),w,h,s);int color=frame==null?calibrationColor(pixel,w,h):TowerProjectionLight.color(NightShowFrames.pixel(frame,pixel),a.opacity()*(tile.extra()&&a.hybrid()!=null?a.hybrid().fillGain():1),a.lowerLight(),(pixel/w)/(double)Math.max(1,h-1),s.darkFill(),faceEnhance);
                if((color>>>24)==0)continue;
                surfaceQuad(out,pose,tile,nx,nz,color);
            }
        });
        if(frame!=null)ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entityTranslucent(CANVAS),(pose,out)->{
            for(int i=0;i<frame.count();i++)point(out,pose,frame.x()[i]*scale*drone.spread()+drone.shiftX(),frame.y()[i]*scale*drone.spread()+drone.shiftY(),frame.color()[i],255,scale,rx,rz,nx,nz,drone.plane(),low,drone.size());
            if(!dronePreviewOnly)drawFireworks(out,pose,projectionPreviewMs,scale,rx,rz,nx,nz,drone.plane(),drone.shiftX(),drone.shiftY(),drone.spread());
        });
        stack.popPose();
    }
    private static boolean near(PartyNightShowSetup.Stage s){
        var p=Minecraft.getInstance().player;var center=s.center();
        if(p==null||center==null)return false;
        double range=Math.min(384,Math.max(176,s.height()*3.0+s.width()));
        return p.distanceToSqr(center.x(),center.y(),center.z())<=range*range;
    }
    static int preshowPreview(String name,FabricClientCommandSource src){
        if(stage!=null||pending!=null)return feedback(src,"Stop the current show first.",false);
        var s=name==null||name.isBlank()?PartyNightShowSetup.current():PartyNightShowSetup.named(name);
        if(!inWorld(s)||s.viewer()==null||!hasProjection(s))return feedback(src,"Select a calibrated stage with its audience viewer.",false);
        hideProjectionPreview();PartyNightShowSetup.hideAlignmentOutline();preshowPreviewName=s.name();preshowPreviewWorld=Minecraft.getInstance().level;preCacheStage=null;
        return feedback(src,"Preshow preview: cyan facade edges and sky spotlights. /amap show preshow stop dismisses it.",true);
    }
    private static void clearPreshowPreview(){preshowPreviewName="";preshowPreviewWorld=null;preCacheStage=null;preEdges=List.of();prePlan=new TowerPreshowLighting.Plan(List.of());}
    static int stopPreshowPreview(FabricClientCommandSource src){clearPreshowPreview();return feedback(src,"Manual preshow preview stopped.",true);}
    private static PartyNightShowSetup.Stage preshowStage(){
        if(stage!=null)return stage.preshow()&&elapsed()<0?stage:null;
        if(pending!=null)return pending.stage().preshow()?pending.stage():null;
        if(preshowPreviewWorld==Minecraft.getInstance().level&&!preshowPreviewName.isBlank())return PartyNightShowSetup.named(preshowPreviewName);
        String name=ShowSchedule.scheduledName("tower");if(name.isBlank())return null;
        if(remotePreshow!=null&&remotePreshow.name().equals(name)&&inWorld(remotePreshow))return remotePreshow;
        var local=PartyNightShowSetup.named(name);return inWorld(local)&&local.preshow()?local:null;
    }
    private static TowerPreshowLighting.Vec preVec(PartyNightShowSetup.Point p){return new TowerPreshowLighting.Vec(p.x(),p.y(),p.z());}
    private static void renderPreshow(LevelRenderContext ctx,PoseStack stack,PartyNightShowSetup.Stage s){
        if(s==null||s.viewer()==null||!inWorld(s)||!near(s))return;
        var c=Minecraft.getInstance();long now=System.currentTimeMillis();
        if(preCacheStage!=s||preCacheWorld!=c.level){preCacheStage=s;preCacheWorld=c.level;preRetry=0;preEdges=List.of();prePlan=new TowerPreshowLighting.Plan(List.of());}
        if(preEdges.isEmpty()&&now>=preRetry){
            preRetry=now+2500;try{double angle=s.projection().angle()==null?Math.toDegrees(Math.atan2(s.facing().dx(),-s.facing().dz())):s.projection().angle();preEdges=actualOutline(s,angle);
                var points=new ArrayList<TowerPreshowLighting.Vec>();for(var edge:preEdges){points.add(preVec(edge.a()));points.add(preVec(edge.b()));}
                prePlan=TowerPreshowLighting.plan(points,preVec(s.viewer()),s.height(),s.width());
            }catch(RuntimeException ignored){}
        }
        if(preEdges.isEmpty())return;
        double fade=stage==null?1:Math.max(0,Math.min(1,-elapsed()/700d));var edges=preEdges;var beams=prePlan.beams();var c0=s.center();
        stack.pushPose();stack.translate(c0.x(),c0.y(),c0.z());
        ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.lines(),(pose,out)->{
            for(var edge:edges){var a=edge.a();var b=edge.b();double dx=b.x()-a.x(),dy=b.y()-a.y(),dz=b.z()-a.z(),len=Math.sqrt(dx*dx+dy*dy+dz*dz);if(len<.0001)continue;
                int halo=((int)(fade*90)<<24)|0x239aff,core=((int)(fade*235)<<24)|0x55e9ff;
                for(int i=0;i<2;i++){int color=i==0?halo:core;float width=i==0?5:2;out.addVertex(pose,(float)(a.x()-c0.x()),(float)(a.y()-c0.y()),(float)(a.z()-c0.z())).setColor(color).setNormal(pose,(float)(dx/len),(float)(dy/len),(float)(dz/len)).setLineWidth(width);out.addVertex(pose,(float)(b.x()-c0.x()),(float)(b.y()-c0.y()),(float)(b.z()-c0.z())).setColor(color).setNormal(pose,(float)(dx/len),(float)(dy/len),(float)(dz/len)).setLineWidth(width);}
            }
        });
        ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entityTranslucent(CANVAS),(pose,out)->{
            var center=preVec(c0);var viewer=preVec(s.viewer());int i=0;for(var beam:beams){if(reduced&&i++%2!=0)continue;var from=beam.start().sub(center);var target=beam.end().sub(center);var direction=target.sub(from).unit();var side=direction.cross(viewer.sub(beam.start())).unit();if(Math.abs(side.x())+Math.abs(side.z())<.01)side=direction.cross(new TowerPreshowLighting.Vec(1,0,0)).unit();var other=direction.cross(side).unit();
                for(var axis:List.of(side,other)){preshowRibbon(out,pose,from,target,axis,.18,beam.endWidth(),((int)(fade*78)<<24)|0xafdfff);preshowRibbon(out,pose,from,target,axis,.10,beam.endWidth()*.34,((int)(fade*176)<<24)|0xf2f9ff);}
            }
        });stack.popPose();
    }
    private static void preshowRibbon(VertexConsumer out,PoseStack.Pose pose,TowerPreshowLighting.Vec from,TowerPreshowLighting.Vec target,TowerPreshowLighting.Vec side,double startWidth,double endWidth,int color){
        var a=from.sub(side.mul(startWidth));var b=from.add(side.mul(startWidth));var c=target.add(side.mul(endWidth));var d=target.sub(side.mul(endWidth));var normal=b.sub(a).cross(d.sub(a)).unit();
        // Two-sided tapered luminous volume; fade the far tips rather than painting a solid sky rectangle.
        for(int i=0;i<2;i++){var points=i==0?List.of(a,b,c,d):List.of(b,a,d,c);for(int j=0;j<4;j++){var v=points.get(j);int col=j<2?color:color&0x00ffffff;vertex3(out,pose,(float)v.x(),(float)v.y(),(float)v.z(),j==0||j==3?0:1,j<2?1:0,(float)(normal.x()*(i==0?1:-1)),(float)(normal.y()*(i==0?1:-1)),(float)(normal.z()*(i==0?1:-1)),col);}}
    }
    public static void render(LevelRenderContext ctx,PoseStack stack){
        var current=stage;var framePair=pair;var activeData=data;
        if(current==null){renderPreshow(ctx,stack,preshowStage());renderProjectionPreview(ctx,stack);return;}
        long ms=elapsed();
        if(ms<0){renderPreshow(ctx,stack,preshowStage());return;}
        if(ms>=END){if(near(current))TowerHulkFinaleRenderer.render(ctx,stack,current,ms-END);return;}
        if(framePair==null||activeData==null||!near(current))return;
        double fraction=activeData.index(ms)==pairIndex?activeData.fraction(ms):1;
        var center=current.center();List<Cell> surface=cells;var alignment=current.projection();
        float nx=normalX(current),nz=normalZ(current),rx=nz,rz=-nx;
        final float scale=(float)(current.height()/1000d*alignment.droneProjectionScale()),plane=(float)(sampledPlane+alignment.depth());
        final var drone=dronePlacement(current,plane);
        final boolean low=reduced;final int height=current.height(),width=current.width();
        stack.pushPose();stack.translate(center.x(),center.y(),center.z());
        boolean detailed=prepareDetail(surface,current,activeData.width(),activeData.height(),framePair.a(),framePair.b(),fraction,activeData.period());
        if(detailed)ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entityTranslucent(DETAIL_TEXTURE),(pose,out)->{for(int i=0;i<surface.size();i++)detailQuad(out,pose,surface.get(i),nx,nz,i);});
        else ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entityTranslucent(CANVAS),(pose,out)->{
            for(var cell:surface){
                int pixel=sourcePixel(cell.pixel(),activeData.width(),activeData.height(),current);int color=TowerProjectionLight.color(NightShowFrames.blend(NightShowFrames.pixel(framePair.a(),pixel),NightShowFrames.pixel(framePair.b(),pixel),fraction),alignment.opacity()*(cell.extra()&&alignment.hybrid()!=null?alignment.hybrid().fillGain():1),alignment.lowerLight(),(pixel/activeData.width())/(double)Math.max(1,activeData.height()-1),current.darkFill(),faceEnhance);
                if((color>>>24)==0)continue;
                surfaceQuad(out,pose,cell,nx,nz,color);
            }
        });
        ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entityTranslucent(CANVAS),(pose,out)->{
            drawPoints(out,pose,framePair,fraction,scale,rx,rz,nx,nz,drone.plane(),drone.shiftX(),drone.shiftY(),low,drone.size(),drone.spread());
            drawFireworks(out,pose,ms,scale,rx,rz,nx,nz,drone.plane(),drone.shiftX(),drone.shiftY(),drone.spread());
        });
        final var beamPlan=activeBeamPlan;
        if(!low&&beamPlan!=null)ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entityTranslucent(CANVAS),(pose,out)->
            drawAmbience(out,pose,framePair,fraction,ms,beamPlan));
        stack.popPose();
    }
    private static void drawFireworks(VertexConsumer out,PoseStack.Pose pose,long ms,float scale,float rx,float rz,float nx,float nz,float plane,float sx,float sy,float spread){
        for(var spark:fireworkTrack.sample(ms)){
            float x=spark.x()*scale*spread+sx,y=spark.y()*scale*spread+sy,tx=spark.tailX()*scale*spread+sx,ty=spark.tailY()*scale*spread+sy;
            float radius=Math.max(.045f,Math.min(.18f,scale*spark.radius()));
            for(int i=1;i<=4;i++){float f=i/5f,xx=tx+(x-tx)*f,yy=ty+(y-ty)*f;quad(out,pose,xx*rx+nx*(plane+.14f),yy,xx*rz+nz*(plane+.14f),radius*.55f,radius*.55f,rx,rz,nx,nz,((int)(spark.alpha()*f*.60f)<<24)|spark.color());}
            quad(out,pose,x*rx+nx*(plane+.16f),y,x*rz+nz*(plane+.16f),radius,radius,rx,rz,nx,nz,(spark.alpha()<<24)|spark.color());
        }
    }
    private static void drawPoints(VertexConsumer out,PoseStack.Pose pose,NightShowFrames.Pair pair,double f,float scale,float rx,float rz,float nx,float nz,float plane,float shiftX,float shiftY,boolean low,float droneSize,float droneSpread){
        var a=pair.a();var b=pair.b();
        for(int i=0;i<a.count();i++){
            int j=pair.mapping()[i];if(j<0&&f>=.5)continue;
            double x=a.x()[i],y=a.y()[i];int color=a.color()[i],alpha=255;
            if(j>=0){x+=(b.x()[j]-x)*f;y+=(b.y()[j]-y)*f;color=TowerDroneColor.cue(color,b.color()[j],f);}
            else alpha=(int)(255*(1-2*f));
            point(out,pose,(float)x*scale*droneSpread+shiftX,(float)y*scale*droneSpread+shiftY,color,alpha,scale,rx,rz,nx,nz,plane,low,droneSize);
        }
        if(f>=.5)for(int j=0;j<b.count();j++)if(!pair.matched()[j])
            point(out,pose,b.x()[j]*scale*droneSpread+shiftX,b.y()[j]*scale*droneSpread+shiftY,b.color()[j],(int)(255*(2*f-1)),scale,rx,rz,nx,nz,plane,low,droneSize);
    }
    private static void point(VertexConsumer out,PoseStack.Pose pose,float side,float y,int color,int alpha,float scale,float rx,float rz,float nx,float nz,float plane,boolean low,float droneSize){
        if(alpha<=12||NightShowFrames.intensity(color)<3)return;
        float radius=TowerDroneVolume.radius(scale,droneSize,alpha);
        // Same mapped center, source-corrected colour and configured size. Full-bright
        // outward-facing cube faces give each individual drone depth from every viewpoint.
        float x=side*rx+nx*(plane+.056f),z=side*rz+nz*(plane+.056f);
        int rgb=TowerVerifiedCueCorrections.displayColor(color);
        TowerDroneVolume.draw(x,y,z,radius,rx,rz,nx,nz,rgb,alpha,
            (vx,vy,vz,u,v,fx,fy,fz,argb)->vertex3(out,pose,vx,vy,vz,u,v,fx,fy,fz,argb));
    }
    private static void horizontal(VertexConsumer out,PoseStack.Pose p,float x,float y,float z,float s,float rx,float rz,float nx,float nz,int direction,int color){
        float[] xx={x-rx*s-nx*s,x+rx*s-nx*s,x+rx*s+nx*s,x-rx*s+nx*s};
        float[] zz={z-rz*s-nz*s,z+rz*s-nz*s,z+rz*s+nz*s,z-rz*s+nz*s};
        for(int i=0;i<4;i++){int j=direction>0?3-i:i;out.addVertex(p,xx[j],y,zz[j]).setColor(color).setUv(i==0||i==3?0:1,i<2?1:0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(p,0,direction,0);}
    }
    private static void drawAmbience(VertexConsumer out,PoseStack.Pose pose,NightShowFrames.Pair pair,double f,long ms,TowerShowBeams.Plan plan){
        int color=NightShowFrames.blend(pair.a().effect(),pair.b().effect(),f);
        int confidence=(int)Math.round(pair.a().confidence()*(1-f)+pair.b().confidence()*f);
        int power=NightShowFrames.intensity(color);
        var rays=TowerShowBeams.rays(plan,color,power,confidence,ms);
        TowerShowBeams.mesh(plan,rays,(a,b,c,d,n,ca,cb,cc,cd)->{
            float nx=(float)n.x(),ny=(float)n.y(),nz=(float)n.z();
            vertex3(out,pose,(float)a.x(),(float)a.y(),(float)a.z(),0,1,nx,ny,nz,ca);
            vertex3(out,pose,(float)b.x(),(float)b.y(),(float)b.z(),1,1,nx,ny,nz,cb);
            vertex3(out,pose,(float)c.x(),(float)c.y(),(float)c.z(),1,0,nx,ny,nz,cc);
            vertex3(out,pose,(float)d.x(),(float)d.y(),(float)d.z(),0,0,nx,ny,nz,cd);
        });
    }
    private static void quad(VertexConsumer out,PoseStack.Pose p,float x,float y,float z,float w,float h,float rx,float rz,float nx,float nz,int color){
        float dx=rx*w,dz=rz*w;
        vertex(out,p,x-dx,y-h,z-dz,0,1,nx,nz,color);vertex(out,p,x+dx,y-h,z+dz,1,1,nx,nz,color);
        vertex(out,p,x+dx,y+h,z+dz,1,0,nx,nz,color);vertex(out,p,x-dx,y+h,z-dz,0,0,nx,nz,color);
    }
    private static void vertex(VertexConsumer out,PoseStack.Pose p,float x,float y,float z,float u,float v,float nx,float nz,int color){vertex3(out,p,x,y,z,u,v,nx,0,nz,color);}
    private static void vertex3(VertexConsumer out,PoseStack.Pose p,float x,float y,float z,float u,float v,float nx,float ny,float nz,int color){out.addVertex(p,x,y,z).setColor(color).setUv(u,v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(p,nx,ny,nz);}
}
