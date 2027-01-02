package uk.bendiebuildstudios.partygames;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** Explicit multiplayer visual overlay of locally captured changed solids and optional verified removals.
 * Never imports the private editor, no block writes or packets. */
final class TowerSurveyOverlay{
    private static final Path DIR=FabricLoader.getInstance().getConfigDir().resolve("party-night-show-exports");
    private static final Identifier WHITE=Identifier.fromNamespaceAndPath("minecraft","textures/block/white_concrete.png");
    private static final int MAX_FACES=30_000;
    private static int viewRadius=384,lastFaces,lastCells,lastNative,lastNativeSkipped,lastNativeQuads,lastNativePending;
    private static final TowerSurveyMeshCache MESH_CACHE=new TowerSurveyMeshCache();private static boolean meshWarning;private static boolean budgetLimited;
    private static boolean appearanceBlocks=true,nativeBudgetLimited;
    private static Path baselinePath,capturedPath;private static long removalGeneration;private static boolean removalLoading;private static String removalScope="";
    private static TowerSurveyDelta.Delta delta;private static int[] colours;private static String scope="",description="";
    private static Object world;private static long generation;private static boolean loading;
    private static TowerSurveyProjectionSource projectionSource,cachedProjectionInput,cachedProjectionResult;
    private static PartyNightShowSetup.Stage cachedProjectionStage;
    private record SavedOverlay(TowerSurveyDelta.Delta delta,int[] colours,String scope,String description,Object world,Path baseline,Path captured,String removalScope,TowerSurveyRemovalMask mask,TowerSurveyProjectionSource projectionSource){}
    private static String scheduledId="";private static SavedOverlay suspended;private static long scheduledToken;private static TowerSurveyRemovalMask scheduledMask,preparedPendingMask;private static String preparedPendingScope="";
    private TowerSurveyOverlay(){}
    private static Minecraft mc(){return Minecraft.getInstance();}
    private static boolean remote(){var c=mc();return c.level!=null&&c.player!=null&&c.getConnection()!=null&&c.getSingleplayerServer()==null;}
    private static int say(FabricClientCommandSource s,String text,boolean ok){s.sendFeedback(Component.literal((ok?"§a":"§c")+text));return ok?1:0;}
    private static void notice(String text){if(mc().player!=null)mc().player.sendSystemMessage(Component.literal("§b[Tower overlay] §r"+text));}
    static boolean visible(){return delta!=null&&remote()&&world==mc().level&&scope.equals(PartyNightShowSetup.scope());}
    static void stop(){TowerSurveyRemovals.disable();preparedPendingMask=null;preparedPendingScope="";generation++;removalGeneration++;removalLoading=false;removalScope="";baselinePath=capturedPath=null;lastFaces=lastCells=lastNative=lastNativeSkipped=lastNativeQuads=lastNativePending=0;MESH_CACHE.clear();meshWarning=false;nativeBudgetLimited=false;budgetLimited=false;loading=false;delta=null;colours=null;world=null;scope="";description="";projectionSource=null;cachedProjectionStage=null;cachedProjectionInput=cachedProjectionResult=null;PartyNightShow.overlayGeometryChanged();}
    static void tick(){if(world!=null&&(!remote()||world!=mc().level||!scope.equals(PartyNightShowSetup.scope()))){if(scheduling())endScheduled(scheduledId);stop();}if(scheduling()&&suspended!=null&&scheduledMask!=null&&scheduledMask.count()>0&&!TowerSurveyRemovals.enabled()&&removalScope.isBlank()&&mc().level!=null&&TowerSurveyRemovals.supported(mc().level)){if(TowerSurveyRemovals.enable(mc().level,scheduledMask)){removalScope="scheduled verified removals";notice("Scheduled removal mask ON.");}}if(!scheduling()&&preparedPendingMask!=null&&visible()&&!TowerSurveyRemovals.enabled()&&TowerSurveyRemovals.supported(mc().level)&&TowerSurveyRemovals.enable(mc().level,preparedPendingMask)){removalScope=preparedPendingScope;preparedPendingMask=null;preparedPendingScope="";notice("Prepared removal mask ON.");}TowerSurveyRemovals.tick();}
    private static Path input(String name)throws IOException{
        if(name==null||name.length()>160||!name.matches("[A-Za-z0-9][A-Za-z0-9._-]*\\.csv\\.gz")||name.contains(".."))throw new IOException("Use a plain .csv.gz survey file name.");
        Path root=DIR.toRealPath(),file=root.resolve(name).toRealPath();if(!file.getParent().equals(root)||!Files.isRegularFile(file))throw new IOException("Survey not found in the exports folder.");return file;
    }
    static boolean localPairExists(TowerShowPreparation.Plan plan){try{return !input(plan.captured()).equals(input(plan.baseline()));}catch(IOException ex){return false;}}
    static List<String> localFiles(){return files();}
    private static List<String> files(){
        try(var paths=Files.list(DIR)){return paths.filter(Files::isRegularFile).map(p->p.getFileName().toString()).filter(n->n.endsWith(".csv.gz")).sorted().limit(100).toList();}
        catch(IOException e){return List.of();}
    }
    static TowerSurveyProjectionSource projectionSource(PartyNightShowSetup.Stage stage){
        if(stage==null||projectionSource==null||world!=mc().level)return null;
        if(cachedProjectionStage==stage&&cachedProjectionInput==projectionSource)return cachedProjectionResult;
        cachedProjectionStage=stage;cachedProjectionInput=projectionSource;cachedProjectionResult=null;
        if(!visible()||!stage.worldKey().equals(scope)||!stage.dimension().equals(PartyNightShowSetup.dimension()))return null;
        var mapping=stage.mapping();String hash=TowerSurveyModel.hashScope(scope);
        if(mapping!=null&&(!mapping.original()||!mapping.matchesDestination(hash)))return null;
        if(projectionSource.matches(hash,stage.dimension(),stage.minX(),stage.minY(),stage.minZ(),stage.maxX(),stage.maxY(),stage.maxZ()))cachedProjectionResult=projectionSource;return cachedProjectionResult;
    }
    static boolean scheduling(){return !scheduledId.isBlank();}
    static boolean ownsScheduled(String id){return id!=null&&!id.isBlank()&&scheduledId.equals(id);}
    static boolean comparisonBusy(){return loading||removalLoading;}
    private static String manualScope(TowerShowPreparation.Plan p){return p.radius()==0?"full verified comparison":"fixed cube ±"+p.radius()+" around "+p.x()+" "+p.y()+" "+p.z();}
    private static SavedOverlay snapshot(){return new SavedOverlay(delta,colours,scope,description,world,baselinePath,capturedPath,removalScope,TowerSurveyRemovals.currentMask(),projectionSource);}
    private static boolean sameVerifiedPair(Path oldFile,Path newFile){return visible()&&!delta.legacy()&&oldFile.equals(baselinePath)&&newFile.equals(capturedPath);}
    /** Capture only a verified overlay that actually covers the selected stage. */
    static TowerShowPreparation.Plan rememberedPlan(PartyNightShowSetup.Stage stage){
        if(scheduling()||comparisonBusy()||stage==null||!visible()||delta.legacy()||baselinePath==null||capturedPath==null||projectionSource(stage)==null)return null;
        int x=0,y=0,z=0,radius=0;
        String desiredScope=TowerSurveyRemovals.enabled()?removalScope:preparedPendingMask!=null?preparedPendingScope:"";
        if(!desiredScope.isBlank()&&!desiredScope.equals("full verified comparison")){
            var m=java.util.regex.Pattern.compile("fixed cube ±(\\d+) around (-?\\d+) (-?\\d+) (-?\\d+)").matcher(desiredScope);if(!m.matches())return null;
            try{radius=Integer.parseInt(m.group(1));x=Integer.parseInt(m.group(2));y=Integer.parseInt(m.group(3));z=Integer.parseInt(m.group(4));}catch(RuntimeException ignored){return null;}
        }
        try{return new TowerShowPreparation.Plan(capturedPath.getFileName().toString(),baselinePath.getFileName().toString(),x,y,z,radius);}catch(RuntimeException ignored){return null;}
    }
    static boolean beginScheduled(String id,TowerShowPreparation.Plan plan){
        if(!remote()||id==null||id.isBlank()||plan==null)return false;
        if(scheduledId.equals(id))return true;
        if(scheduling())endScheduled(scheduledId);
        if(loading||removalLoading){notice("Finish the manual overlay comparison before scheduling preparation. Manual overlay left unchanged.");return false;}
        final Path oldFile,newFile;try{oldFile=input(plan.baseline());newFile=input(plan.captured());if(oldFile.equals(newFile))throw new IOException("Choose distinct survey files.");}catch(IOException e){notice("Scheduled preparation unavailable: "+e.getMessage());return false;}
        scheduledId=id;long token=++scheduledToken;Object target=mc().level;String targetScope=PartyNightShowSetup.scope(),hash=TowerSurveyModel.hashScope(targetScope),dimension=PartyNightShowSetup.dimension();
        // The same verified manually prepared pair can be leased without flicker or rebuilding meshes.
        if(sameVerifiedPair(oldFile,newFile)&&TowerSurveyRemovals.enabled()&&removalScope.equals(manualScope(plan))){notice("Already prepared; existing manual overlay retained through the countdown and show.");return true;}
        if(sameVerifiedPair(oldFile,newFile)&&plan.radius()==0){suspended=snapshot();TowerSurveyRemovals.disable();removalScope="";scheduledMask=delta.removals();applyScheduledMask(plan);return true;}
        CompletableFuture.supplyAsync(()->{try{
            var old=TowerSurveyModel.read(oldFile);var now=TowerSurveyModel.read(newFile);
            var compared=TowerSurveyDelta.compare(old,now,hash,dimension,false);
            var mask=plan.radius()==0?compared.removals():TowerSurveyDelta.scopedRemovals(old,now,hash,dimension,plan.x(),plan.y(),plan.z(),plan.radius());
            return new ScheduledResult(compared,mask,TowerSurveyProjectionSource.create(old,now));
        }catch(IOException e){throw new java.util.concurrent.CompletionException(e);}}).whenComplete((result,error)->mc().execute(()->{
            if(token!=scheduledToken||!scheduledId.equals(id))return;
            if(!remote()||mc().level!=target||!targetScope.equals(PartyNightShowSetup.scope())){endScheduled(id);return;}
            if(error!=null){notice("Scheduled preparation not loaded: "+(error.getCause()==null?error.getMessage():error.getCause().getMessage()));endScheduled(id);return;}
            suspended=snapshot();
            TowerSurveyRemovals.disable();delta=result.delta();colours=delta.palette().stream().mapToInt(TowerSurveyOverlay::color).toArray();scope=targetScope;description=plan.captured()+" minus "+plan.baseline()+" (scheduled)";world=target;baselinePath=oldFile;capturedPath=newFile;removalScope="";scheduledMask=result.mask();projectionSource=result.projectionSource();PartyNightShow.overlayGeometryChanged();
            applyScheduledMask(plan);
        }));
        return true;
    }
    private static void applyScheduledMask(TowerShowPreparation.Plan plan){
        if(scheduledMask==null)notice("Scheduled additions visible, but full removals exceed the safe candidate limit. Configure an explicit smaller preparation radius.");
        else if(scheduledMask.count()==0)notice("Scheduled additions visible; no known removals in the configured region.");
        else if(TowerSurveyRemovals.enable(mc().level,scheduledMask)){removalScope=manualScope(plan);notice("Scheduled preparation ON: "+delta.added()+" additions, "+delta.changed()+" changes, "+scheduledMask.count()+" verified removal candidates.");}
        else notice("Scheduled additions visible; removal mask waiting for the terrain renderer.");
    }
    /** Explicit manual application: compare before replacing the current visual overlay. */
    static int applyPrepared(TowerShowPreparation.Plan plan,FabricClientCommandSource src){
        if(plan==null||!remote())return say(src,"Join the original multiplayer destination and configure this stage's preparation first.",false);
        if(scheduling()||comparisonBusy())return say(src,"Wait for or cancel the current preparation first.",false);
        final Path oldFile,newFile;try{oldFile=input(plan.baseline());newFile=input(plan.captured());if(oldFile.equals(newFile))throw new IOException("Choose distinct survey files.");}catch(IOException e){return say(src,e.getMessage(),false);}
        if(sameVerifiedPair(oldFile,newFile)&&TowerSurveyRemovals.enabled()&&removalScope.equals(manualScope(plan)))return say(src,"This preparation is already visible. No reload needed.",true);
        if(sameVerifiedPair(oldFile,newFile)&&plan.radius()==0){TowerSurveyRemovals.disable();removalScope="";applyManualMask(plan,delta.removals());return say(src,"Existing verified pair reused; prepared removal mask updated locally.",true);}
        Object target=mc().level;String targetScope=PartyNightShowSetup.scope(),hash=TowerSurveyModel.hashScope(targetScope),dimension=PartyNightShowSetup.dimension();long token=++generation;loading=true;
        CompletableFuture.supplyAsync(()->{try{
            var old=TowerSurveyModel.read(oldFile);var now=TowerSurveyModel.read(newFile);
            var compared=TowerSurveyDelta.compare(old,now,hash,dimension,false);
            var mask=plan.radius()==0?compared.removals():TowerSurveyDelta.scopedRemovals(old,now,hash,dimension,plan.x(),plan.y(),plan.z(),plan.radius());
            return new ScheduledResult(compared,mask,TowerSurveyProjectionSource.create(old,now));
        }catch(IOException e){throw new java.util.concurrent.CompletionException(e);}}).whenComplete((result,error)->mc().execute(()->{
            if(token!=generation)return;loading=false;
            if(!remote()||mc().level!=target||!targetScope.equals(PartyNightShowSetup.scope()))return;
            if(error!=null){notice("Preparation not loaded: "+(error.getCause()==null?error.getMessage():error.getCause().getMessage())+". Previous overlay unchanged.");return;}
            TowerSurveyRemovals.disable();delta=result.delta();colours=delta.palette().stream().mapToInt(TowerSurveyOverlay::color).toArray();scope=targetScope;description=plan.captured()+" minus "+plan.baseline()+" (prepared)";world=target;baselinePath=oldFile;capturedPath=newFile;removalScope="";projectionSource=result.projectionSource();PartyNightShow.overlayGeometryChanged();
            applyManualMask(plan,result.mask());
        }));
        return say(src,"Loading the saved survey preparation locally. No real blocks will be changed.",true);
    }
    private static void applyManualMask(TowerShowPreparation.Plan plan,TowerSurveyRemovalMask mask){
        preparedPendingMask=null;preparedPendingScope="";
        if(mask==null)notice("Prepared additions visible; full removals exceed the safe limit. Set a fixed near preparation radius.");
        else if(mask.count()==0)notice("Prepared additions visible; no verified removal candidates.");
        else if(TowerSurveyRemovals.enable(mc().level,mask)){removalScope=manualScope(plan);notice("Prepared "+delta.added()+" additions, "+delta.changed()+" changes, "+mask.count()+" verified removal candidates. Visual only.");}
        else {preparedPendingMask=mask;preparedPendingScope=manualScope(plan);notice("Prepared additions visible; removal mask will activate when terrain rendering is ready.");}
    }
    private record ScheduledResult(TowerSurveyDelta.Delta delta,TowerSurveyRemovalMask mask,TowerSurveyProjectionSource projectionSource){}
    private record ManualResult(TowerSurveyDelta.Delta delta,TowerSurveyProjectionSource projectionSource){}
    static void endScheduled(String id){
        if(!scheduledId.equals(id)||scheduledId.isBlank())return;
        scheduledId="";scheduledToken++;scheduledMask=null;var prior=suspended;suspended=null;
        if(prior==null)return;
        TowerSurveyRemovals.disable();delta=null;colours=null;scope="";description="";world=null;baselinePath=capturedPath=null;removalScope="";projectionSource=null;cachedProjectionStage=null;cachedProjectionInput=cachedProjectionResult=null;
        if(prior.world()!=null&&remote()&&prior.world()==mc().level&&prior.scope().equals(PartyNightShowSetup.scope())){
            delta=prior.delta();colours=prior.colours();scope=prior.scope();description=prior.description();world=prior.world();baselinePath=prior.baseline();capturedPath=prior.captured();removalScope=prior.removalScope();projectionSource=prior.projectionSource();
            if(prior.mask()!=null&&!TowerSurveyRemovals.enable(mc().level,prior.mask()))notice("Prior manual overlay restored; its removal mask could not be refreshed. Use removals on again.");
        }
        PartyNightShow.overlayGeometryChanged();
        notice("Scheduled preparation OFF; prior manual overlay restored if present.");
    }
    private static int start(String captured,String baseline,boolean legacy,FabricClientCommandSource src){
        if(scheduling())return say(src,"A scheduled show owns this overlay temporarily. Cancel the countdown or let the show finish first.",false);
        if(!remote())return say(src,"Join the original multiplayer destination first. This command only renders survey differences locally there.",false);
        if(loading)return say(src,"An overlay comparison is already running. Use surveyoverlay off to cancel.",false);
        final Path oldFile,newFile;try{oldFile=input(baseline);newFile=input(captured);if(oldFile.equals(newFile))throw new IOException("Choose different baseline and captured survey files.");}catch(IOException e){return say(src,e.getMessage(),false);}
        stop();world=mc().level;scope=PartyNightShowSetup.scope();String capturedScope=scope,dimension=PartyNightShowSetup.dimension();Object target=world;
        long token=++generation;loading=true;String hash=TowerSurveyModel.hashScope(capturedScope);
        CompletableFuture.supplyAsync(()->{try{var old=TowerSurveyModel.read(oldFile);var now=TowerSurveyModel.read(newFile);var compared=TowerSurveyDelta.compare(old,now,hash,dimension,legacy);return new ManualResult(compared,compared.legacy()?null:TowerSurveyProjectionSource.create(old,now));}
            catch(IOException e){throw new java.util.concurrent.CompletionException(e);}}).whenComplete((value,error)->mc().execute(()->{
            if(token!=generation)return;loading=false;
            if(!remote()||mc().level!=target||!capturedScope.equals(PartyNightShowSetup.scope())){stop();return;}
            if(error!=null){notice("Overlay not loaded: "+(error.getCause()==null?error.getMessage():error.getCause().getMessage()));stop();return;}
            delta=value.delta();projectionSource=value.projectionSource();baselinePath=oldFile;capturedPath=newFile;colours=delta.palette().stream().mapToInt(TowerSurveyOverlay::color).toArray();description=captured+" minus "+baseline;PartyNightShow.overlayGeometryChanged();
            notice("Showing "+delta.added()+" newly added and "+delta.changed()+" changed solid blocks at their original coordinates. "+delta.removed()+" removed candidates; removals OFF until explicitly enabled. "+delta.unknownColumns()+" unknown columns ignored."+ (delta.legacy()?" Legacy source unverified: removals cannot be hidden.":" Source server/dimension verified.")+" Native Minecraft shapes are available via appearance blocks; old ID-only surveys use default orientations. No real blocks or collisions changed. /amap show surveyoverlay removals status");
        }));
        return say(src,"Comparing local surveys in the background. No server requests or edits.",true);
    }
    private static int removalStatus(FabricClientCommandSource src){
        if(!visible()||delta==null)return say(src,"Load the two survey files first. Removal mask is OFF.",false);
        var value=delta;var mask=value.removals();
        String why=value.legacy()?" • unverified legacy survey; hiding prohibited":mask==null?" • full comparison exceeds "+TowerSurveyRemovalMask.MAX_REMOVED+"; use removals near <radius>":mask.count()==0?" • no known solid-to-air positions":" • "+mask.sections()+" affected sections";
        return say(src,"Removals "+(TowerSurveyRemovals.enabled()?"ON":"OFF")+" • "+value.removed()+" known candidates"+why+" • "+value.unknownColumns()+" unknown columns ignored"+(removalLoading?" • scoped comparison running":removalScope.isBlank()?"":" • "+removalScope)+(TowerSurveyRemovals.refreshing()?" • refreshing client meshes":"")+". Only unchanged baseline block IDs are visually hidden; real blocks and collision remain.",true);
    }
    private static int removalOn(FabricClientCommandSource src){
        if(scheduling())return say(src,"Scheduled show controls the removal mask until it finishes or is canceled.",false);
        if(!visible()||delta==null)return say(src,"Load a verified comparison of the original server/dimension first.",false);
        var value=delta;var mask=value.removals();
        if(value.legacy())return say(src,"Cannot hide removals for a legacy/unverified source. Keep changed-block overlay, or recapture with verified source identity.",false);
        if(mask==null)return say(src,"Over "+TowerSurveyRemovalMask.MAX_REMOVED+" removal candidates. Use /amap show surveyoverlay removals near 24 for a fixed local scope.",false);
        if(mask.count()==0)return say(src,"No known removed blocks in the compared surveys.",false);
        preparedPendingMask=null;preparedPendingScope="";removalGeneration++;removalLoading=false;
        if(!TowerSurveyRemovals.enable(mc().level,mask))return say(src,"This world's vanilla/Sodium removal render hook is not ready. Wait for terrain to load and retry; no removal mask enabled.",false);
        removalScope="full verified comparison";
        return say(src,"Visual removals ON: "+mask.count()+" verified candidates across "+mask.sections()+" sections. Only matching live block IDs hide; nearby meshes refresh in batches. No server effects/collision changes. /amap show surveyoverlay removals off restores rendering.",true);
    }
    private static int removalNear(FabricClientCommandSource src,int radius){
        if(scheduling())return say(src,"Scheduled show controls the removal mask until it finishes or is canceled.",false);
        if(!visible()||delta==null||delta.legacy()||baselinePath==null||capturedPath==null)return say(src,"Load a verified comparison on its original server/dimension first.",false);
        if(removalLoading)return say(src,"A scoped removal comparison is already running. Use removals off to cancel.",false);
        var p=mc().player.blockPosition();int x=p.getX(),y=p.getY(),z=p.getZ();
        String hash=TowerSurveyModel.hashScope(scope),dim=PartyNightShowSetup.dimension();
        Path baseline=baselinePath,captured=capturedPath;Object target=world;long token=++removalGeneration;
        preparedPendingMask=null;preparedPendingScope="";TowerSurveyRemovals.disable();removalScope="";removalLoading=true;
        CompletableFuture.supplyAsync(()->{try{return TowerSurveyDelta.scopedRemovals(TowerSurveyModel.read(baseline),TowerSurveyModel.read(captured),hash,dim,x,y,z,radius);}
            catch(IOException e){throw new java.util.concurrent.CompletionException(e);}}).whenComplete((mask,error)->mc().execute(()->{
            if(token!=removalGeneration)return;removalLoading=false;
            if(!visible()||world!=target)return;
            if(error!=null){notice("Scoped removals not enabled: "+(error.getCause()==null?error.getMessage():error.getCause().getMessage()));return;}
            if(mask==null){notice("Scoped region exceeds the safe removal limit; use a smaller radius.");return;}
            if(mask.count()==0){notice("No known removed blocks in that fixed local region.");return;}
            if(!TowerSurveyRemovals.enable(mc().level,mask)){notice("Renderer mask is not ready. No removals enabled.");return;}
            removalScope="fixed cube ±"+radius+" around "+x+" "+y+" "+z;
            notice("Scoped removals ON: "+mask.count()+" known candidates, "+removalScope+". Only live blocks matching the verified baseline hide; collisions and server state remain. Use removals off to restore.");
        }));
        return say(src,"Comparing verified removals inside fixed ±"+radius+" block cube around "+x+" "+y+" "+z+". Existing removal mask disabled while comparing.",true);
    }
    private static int removalProbe(FabricClientCommandSource src){
        if(!(mc().hitResult instanceof net.minecraft.world.phys.BlockHitResult hit)||mc().level==null)return say(src,"Aim at the remaining real block first.",false);
        var p=hit.getBlockPos();var mask=TowerSurveyRemovals.currentMask();var live=mc().level.getBlockState(p);
        String expected=mask==null?null:mask.expected(p.getX(),p.getY(),p.getZ());
        String id=net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(live.getBlock()).toString();
        return say(src,"Removal probe "+p.getX()+" "+p.getY()+" "+p.getZ()+" • live "+id+" • expected "+(expected==null?"not in active verified mask":expected)+" • "+(TowerSurveyRemovals.hidden(mc().level,p,live)?"eligible to hide (refresh if still visible)":"not hidden")+" • "+(TowerSurveyRemovals.refreshing()?"meshes refreshing":"mesh queue idle"),true);
    }
    static LiteralArgumentBuilder<FabricClientCommandSource> commands(){
        var root=ClientCommands.literal("surveyoverlay").requires(s->PartyGamesClient.authorizedDeveloper());
        root.executes(c->say(c.getSource(),"Use /amap show surveyoverlay <captured.csv.gz> <baseline.csv.gz> [legacy] or off/status. Optional appearance blocks|holograms, radius <16..384>, removals on/off/status/near <8..32>.",true));
        root.then(ClientCommands.literal("off").executes(c->{if(scheduling())return say(c.getSource(),"Cancel the scheduled show first; manual overlay is retained.",false);stop();return say(c.getSource(),"Overlay hidden; any visual removal mask OFF and original meshes refreshing.",true);}));
        root.then(ClientCommands.literal("removals").executes(c->removalStatus(c.getSource()))
            .then(ClientCommands.literal("status").executes(c->removalStatus(c.getSource())))
            .then(ClientCommands.literal("probe").executes(c->removalProbe(c.getSource())))
            .then(ClientCommands.literal("refresh").executes(c->say(c.getSource(),TowerSurveyRemovals.refresh()?"Rebuilding the same verified removal mask (no new candidates).":"No active removal mask.",TowerSurveyRemovals.enabled())))
            .then(ClientCommands.literal("on").executes(c->removalOn(c.getSource())))
            .then(ClientCommands.literal("near").then(ClientCommands.argument("radius",IntegerArgumentType.integer(8,32)).executes(c->removalNear(c.getSource(),IntegerArgumentType.getInteger(c,"radius")))))
            .then(ClientCommands.literal("off").executes(c->{if(scheduling())return say(c.getSource(),"Scheduled show controls removals until it finishes or is canceled.",false);preparedPendingMask=null;preparedPendingScope="";removalGeneration++;removalLoading=false;removalScope="";TowerSurveyRemovals.disable();return say(c.getSource(),"Visual removals OFF; original terrain meshes refreshing. Changed-solid hologram retained.",true);})));
        root.then(ClientCommands.literal("appearance").executes(c->say(c.getSource(),"Appearance: "+(appearanceBlocks?"native Minecraft blocks":"colored holograms")+". Use appearance blocks or holograms.",true))
            .then(ClientCommands.literal("blocks").executes(c->{appearanceBlocks=true;return say(c.getSource(),"Native Minecraft block appearance: cached section meshes, up to "+TowerSurveyMeshPlan.MAX_FRAME_QUADS+" baked quads per frame; no real blocks changed.",true);}))
            .then(ClientCommands.literal("holograms").executes(c->{appearanceBlocks=false;return say(c.getSource(),"Fast colored hologram appearance, nearest 30,000 visible faces. No real blocks changed.",true);})));
        root.then(ClientCommands.literal("radius").executes(c->say(c.getSource(),"Overlay radius "+viewRadius+" blocks; nearest detail first, maximum "+MAX_FACES+" visible faces.",true)).then(ClientCommands.argument("radius",IntegerArgumentType.integer(16,384)).executes(c->{viewRadius=IntegerArgumentType.getInteger(c,"radius");return say(c.getSource(),"Overlay radius set to "+viewRadius+" blocks; no change to Minecraft render distance.",true);})));
        root.then(ClientCommands.literal("status").executes(c->say(c.getSource(),loading?"Comparing survey files…":visible()?description+" • "+delta.added()+" added / "+delta.changed()+" changed / "+delta.removed()+" removed candidates • removals "+(TowerSurveyRemovals.enabled()?"ON":"OFF")+" • nearest-first radius "+viewRadius+" • last rendered "+lastCells+" cells / "+lastFaces+" faces • "+(appearanceBlocks?(meshWarning?"fallback • ":"native ")+lastNative+" blocks / "+lastNativeQuads+" baked quads"+(lastNativePending>0?" • "+lastNativePending+" sections building":"")+(nativeBudgetLimited?" (section quad budget reached; distant whole sections omitted)":"")+(lastNativeSkipped>0?" • "+lastNativeSkipped+" unavailable models":""):"colored holograms")+(budgetLimited?" (face budget reached; distant detail omitted)":"")+" • original coordinates • projection geometry "+(projectionSource(PartyNightShowSetup.current())!=null?"verified edited survey":"live terrain (no matching verified survey)"):"No changed-block overlay.",true)));
        root.then(ClientCommands.argument("captured",StringArgumentType.string()).suggests((c,b)->SharedSuggestionProvider.suggest(files(),b))
            .then(ClientCommands.argument("baseline",StringArgumentType.string()).suggests((c,b)->SharedSuggestionProvider.suggest(files(),b))
                .executes(c->start(StringArgumentType.getString(c,"captured"),StringArgumentType.getString(c,"baseline"),false,c.getSource()))
                .then(ClientCommands.literal("legacy").executes(c->start(StringArgumentType.getString(c,"captured"),StringArgumentType.getString(c,"baseline"),true,c.getSource())))));
        return root;
    }
    private static int color(String id){
        String k=TowerSurveyStateKey.base(id).substring(id.indexOf(':')+1);
        if(k.contains("leaves")||k.contains("vine")||k.contains("moss")||k.contains("grass")||k.contains("sapling"))return 0x527e3d;
        if(k.contains("log")||k.contains("wood")||k.contains("bark"))return 0x79582d;
        if(k.contains("sandstone")||k.contains("sand")||k.contains("birch"))return 0xd6bc87;
        if(k.contains("deepslate")||k.contains("blackstone")||k.contains("black_"))return 0x3e444a;
        if(k.contains("prismarine")||k.contains("oxidized")||k.contains("cyan"))return 0x38a2ac;
        if(k.contains("terracotta")||k.contains("brick")||k.contains("copper"))return 0xb77955;
        if(k.contains("stone")||k.contains("andesite")||k.contains("cobble"))return 0x9b9c98;
        if(k.contains("quartz")||k.contains("white_"))return 0xe5e3d8;
        String[] names={"red","orange","yellow","lime","green","blue","purple","magenta","pink","brown","gray","light_blue"};int[] rgb={0xc33e3e,0xe29a42,0xe4cf58,0xa5d348,0x4d8b4e,0x4d6cc7,0x9263c4,0xce62aa,0xe6a2b9,0x81613e,0x9c9a9b,0x6fbde0};
        for(int i=0;i<names.length;i++)if(k.startsWith(names[i]+"_"))return rgb[i];int h=id.hashCode();return ((95+(h&63))<<16)|((95+(h>>>8&63))<<8)|(95+(h>>>16&63));
    }
    private static boolean renderNative(LevelRenderContext ctx,PoseStack stack,TowerSurveyDelta.Delta data,double cx,double cy,double cz,double range){
        var result=MESH_CACHE.render(ctx,stack,data,colours,cx,cy,cz,range);
        lastNative=result.cells();lastNativeQuads=result.quads();lastNativeSkipped=result.skipped();lastNativePending=result.pending();nativeBudgetLimited=result.limited();
        if(!result.failed())return true;
        if(!meshWarning){meshWarning=true;notice("Native section mesh unavailable in this renderer; using bounded colored hologram fallback. No real blocks changed.");}
        return result.cells()>0;
    }
    static void render(LevelRenderContext ctx,PoseStack stack){
        if(!visible())return;var data=delta;var palette=colours;var camera=ctx.levelState().cameraRenderState;if(camera==null||camera.pos==null)return;
        double cx=camera.pos.x-data.minX(),cy=camera.pos.y-data.minY(),cz=camera.pos.z-data.minZ();
        final int radius=viewRadius;final double range=(double)radius*radius;
        stack.pushPose();stack.translate(data.minX(),data.minY(),data.minZ());
        if(appearanceBlocks){lastFaces=lastCells=0;budgetLimited=false;if(renderNative(ctx,stack,data,cx,cy,cz,range)){stack.popPose();return;}}
        else{lastNative=lastNativeSkipped=lastNativeQuads=lastNativePending=0;nativeBudgetLimited=false;}
        var stableChunks=TowerSurveyOverlayOrder.chunks(data.chunks(),TowerSurveyMeshPlan.anchor(cx),TowerSurveyMeshPlan.anchor(cy),TowerSurveyMeshPlan.anchor(cz),range);
        ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entityTranslucent(WHITE),(pose,out)->{
            int budget=MAX_FACES,drawn=0;boolean limited=false;
            for(var chunk:stableChunks){
                int cost=0;for(var c:chunk.cells())cost+=Integer.bitCount(c.mask());
                // Entire sections, no camera-dependent per-cell truncation.
                if(cost>budget){limited=true;break;}budget-=cost;
                for(var c:chunk.cells()){
                    int mask=TowerSurveyOverlayOrder.visibleMask(c,cx,cy,cz);
                    if(mask==0)continue;
                    for(int f=0;f<6;f++)if((mask&(1<<f))!=0)face(out,pose,c.x(),c.y(),c.z(),f,palette[c.material()]);
                    drawn++;
                }
            }
            lastFaces=MAX_FACES-budget;lastCells=drawn;budgetLimited=limited;
        });stack.popPose();
    }
    private static void vertex(VertexConsumer o,PoseStack.Pose p,float x,float y,float z,int color,float nx,float ny,float nz){o.addVertex(p,x,y,z).setColor(color).setUv(.5f,.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(15728880).setNormal(p,nx,ny,nz);}
    private static void face(VertexConsumer o,PoseStack.Pose p,float x,float y,float z,int f,int rgb){
        // Tiny outward displacement avoids coplanar z-fighting when replacing
        // the appearance of an existing real server solid. No collision.
        float X=x+1,Y=y+1,Z=z+1,q=.008f;double shade=f==3?1:f==2?.60:f<2?.88:.76;
        int c=0xdf000000|((int)(((rgb>>16)&255)*shade)<<16)|((int)(((rgb>>8)&255)*shade)<<8)|(int)((rgb&255)*shade);
        switch(f){
            case 0->{x-=q;vertex(o,p,x,y,z,c,-1,0,0);vertex(o,p,x,y,Z,c,-1,0,0);vertex(o,p,x,Y,Z,c,-1,0,0);vertex(o,p,x,Y,z,c,-1,0,0);}
            case 1->{X+=q;vertex(o,p,X,y,Z,c,1,0,0);vertex(o,p,X,y,z,c,1,0,0);vertex(o,p,X,Y,z,c,1,0,0);vertex(o,p,X,Y,Z,c,1,0,0);}
            case 2->{y-=q;vertex(o,p,x,y,Z,c,0,-1,0);vertex(o,p,x,y,z,c,0,-1,0);vertex(o,p,X,y,z,c,0,-1,0);vertex(o,p,X,y,Z,c,0,-1,0);}
            case 3->{Y+=q;vertex(o,p,x,Y,z,c,0,1,0);vertex(o,p,x,Y,Z,c,0,1,0);vertex(o,p,X,Y,Z,c,0,1,0);vertex(o,p,X,Y,z,c,0,1,0);}
            case 4->{z-=q;vertex(o,p,X,y,z,c,0,0,-1);vertex(o,p,x,y,z,c,0,0,-1);vertex(o,p,x,Y,z,c,0,0,-1);vertex(o,p,X,Y,z,c,0,0,-1);}
            default->{Z+=q;vertex(o,p,x,y,Z,c,0,0,1);vertex(o,p,X,y,Z,c,0,0,1);vertex(o,p,X,Y,Z,c,0,0,1);vertex(o,p,x,Y,Z,c,0,0,1);}
        }
    }
}
