package uk.bendiebuildstudios.partygames;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Explicit private singleplayer-only conversion. The integrated server, not
 * a packet or fake client block, places verified defaults into real AIR only. */
final class TowerSurveyMaterializer {
    private enum Mode{PREVIEW,PLACE,CAPTURE}
    private record Context(IntegratedServer server,ResourceKey<Level> dimension,Object clientWorld,String scope,UUID player,TowerSurveyModel.WorldView view){}
    private record Plan(Context context,TowerSurveyModel.Snapshot survey,TowerMaterializePolicy.Region region,long until,long candidates){}
    private static final class Job{
        final Context context;final Mode mode;final TowerSurveyModel.Snapshot survey;final TowerMaterializePolicy.Region region;final Path target;
        final int[] capture;final BitSet unknown;final List<String> palette=new ArrayList<>();final Map<String,Integer> ids=new HashMap<>();
        BlockState[] states;int captureLow=-1,captureHigh=-1;volatile int cursor,found,occupied,unsupported,unloaded,unsafe,placed,retainedOutside;volatile boolean cancelled;
        boolean inFlight;long lastNotice;
        Job(Context context,Mode mode,TowerSurveyModel.Snapshot survey,TowerMaterializePolicy.Region region,Path target){
            this.context=context;this.mode=mode;this.survey=survey;this.region=region;this.target=target;
            capture=mode==Mode.CAPTURE?new int[survey.blocks().length]:null;unknown=mode==Mode.CAPTURE?new BitSet(survey.width()*survey.depth()):null;
            if(capture!=null){palette.addAll(survey.palette());for(int i=0;i<palette.size();i++)ids.put(palette.get(i),i);}
        }
    }
    private static Job job;private static Plan prepared;private static boolean writing;
    private TowerSurveyMaterializer(){}
    private static Minecraft mc(){return Minecraft.getInstance();}
    static boolean busy(){return job!=null||writing;}
    private static int say(FabricClientCommandSource s,String text,boolean ok){s.sendFeedback(Component.literal((ok?"§a":"§c")+text));return ok?1:0;}
    private static void notice(String text){var p=mc().player;if(p!=null)p.sendSystemMessage(Component.literal("§b[Tower blocks] §r"+text));}
    private static Context context(){
        var c=mc();var server=c.getSingleplayerServer();var view=TowerSurveyEditor.installedView();
        if(c.level==null||c.player==null||server==null||server.isPublished()||view==null||PartyGameLeave.anyGame())throw new IllegalStateException("Use this only in your private singleplayer world, with a survey installed and no other experience active.");
        return new Context(server,c.level.dimension(),c.level,PartyNightShowSetup.scope(),c.player.getUUID(),view);
    }
    private static boolean same(Context c){
        var m=mc();return m.level==c.clientWorld()&&m.player!=null&&m.player.getUUID().equals(c.player())&&m.getSingleplayerServer()==c.server()&&!c.server().isPublished()
            &&PartyNightShowSetup.scope().equals(c.scope())&&c.view().unchanged()&&c.view().equals(TowerSurveyEditor.installedView());
    }
    private static TowerMaterializePolicy.Region full(TowerSurveyModel.Snapshot s){return new TowerMaterializePolicy.Region(0,0,0,s.width()-1,s.height()-1,s.depth()-1);}
    private static int preview(FabricClientCommandSource src,boolean selection){
        try{if(busy())return say(src,"Wait for or cancel the current block/capture operation.",false);Context c=context();var snap=c.view().model().snapshot();
            var region=selection?TowerSurveyEditor.materializeSelection():full(snap);if(region==null)return say(src,"Set both /toweredit pos1 and pos2 first.",false);
            prepared=null;job=new Job(c,Mode.PREVIEW,snap,region,null);
            return say(src,"Checking "+region.size()+" survey positions at local coordinates "+(c.view().ox()+region.x())+" "+(c.view().oy()+region.y())+" "+(c.view().oz()+region.z())+" to "+(c.view().ox()+region.X())+" "+(c.view().oy()+region.Y())+" "+(c.view().oz()+region.Z())+". Preview only; no real blocks yet.",true);
        }catch(RuntimeException e){return say(src,e.getMessage(),false);}
    }
    private static int confirm(FabricClientCommandSource src){
        if(busy())return say(src,"Wait for the preview first.",false);var p=prepared;
        if(p==null||System.currentTimeMillis()>p.until()||!same(p.context())){prepared=null;return say(src,"Preview expired or the world/survey changed. Run /toweredit materialize again.",false);}
        if(p.candidates()==0)return say(src,"No safe air-only blocks are available in this selection.",false);
        prepared=null;job=new Job(p.context(),Mode.PLACE,p.survey(),p.region(),null);
        return say(src,"Confirmed REAL local block placement (air-only, up to "+TowerMaterializePolicy.MAX_WRITES+" per run). Leave the area clear. /toweredit materialize cancel stops further placement; already placed blocks stay.",true);
    }
    private static int capture(FabricClientCommandSource src,String name){
        try{if(busy())return say(src,"Wait for or cancel the current operation.",false);Context c=context();Path target=TowerSurveyEditor.captureTarget(name);var snap=c.view().model().snapshot();
            prepared=null;job=new Job(c,Mode.CAPTURE,snap,full(snap),target);
            return say(src,"Reading real blocks inside the installed survey at local "+c.view().ox()+" "+c.view().oy()+" "+c.view().oz()+" to "+(c.view().ox()+snap.width()-1)+" "+(c.view().oy()+snap.height()-1)+" "+(c.view().oz()+snap.depth()-1)+". Export "+target.getFileName()+" keeps original coordinates. Unloaded columns remain unknown; source unchanged.",true);
        }catch(IOException|RuntimeException e){return say(src,e.getMessage(),false);}
    }
    static boolean cancelCurrent(){
        Job j=job;prepared=null;if(j==null)return false;j.cancelled=true;job=null;notice("Cancelled "+j.mode.name().toLowerCase(Locale.ROOT)+". "+j.placed+" real blocks already placed remain. Source survey unchanged.");return true;
    }
    private static int cancel(FabricClientCommandSource src){if(!cancelCurrent())return say(src,writing?"Capture file is finishing; no real blocks being placed.":"No active block operation.",true);return 1;}
    static void tick(){
        Job j=job;
        if(j==null){if(prepared!=null&&(System.currentTimeMillis()>prepared.until()||!same(prepared.context())))prepared=null;return;}
        if(!same(j.context)){cancelCurrent();return;}if(j.inFlight)return;
        j.inFlight=true;j.context.server().execute(()->{
            String failure=null;boolean done=false;
            try{if(j.cancelled||j.context.server().isPublished())throw new IllegalStateException("Private world changed.");
                ServerLevel level=j.context.server().getLevel(j.context.dimension());
                if(level==null||level.players().stream().noneMatch(p->p.getUUID().equals(j.context.player())))throw new IllegalStateException("Player is no longer in the selected integrated world.");
                done=j.mode==Mode.CAPTURE?captureStep(j,level):placementStep(j,level);
            }catch(RuntimeException e){failure=e.getMessage()==null?"Block operation failed.":e.getMessage();done=true;}
            final String error=failure;final boolean finished=done;
            mc().execute(()->finishBatch(j,finished,error));
        });
    }
    private static BlockState defaultState(String id){
        if(!TowerMaterializePolicy.safeId(id))return null;
        try{int colon=id.indexOf(':');Identifier key=Identifier.fromNamespaceAndPath(id.substring(0,colon),id.substring(colon+1));
            var block=BuiltInRegistries.BLOCK.getValue(key);if(block==null||!key.equals(BuiltInRegistries.BLOCK.getKey(block))||block instanceof FallingBlock)return null;
            BlockState state=block.defaultBlockState();return state.isAir()||state.hasBlockEntity()||!state.getFluidState().isEmpty()?null:state;
        }catch(RuntimeException ex){return null;}
    }
    private static boolean validLoaded(ServerLevel level,BlockPos p){return !level.isOutsideBuildHeight(p)&&level.getWorldBorder().isWithinBounds(p)&&level.hasChunkAt(p);}
    private static boolean placementStep(Job j,ServerLevel level){
        if(j.states==null){j.states=new BlockState[j.survey.palette().size()];for(int i=1;i<j.states.length;i++)j.states[i]=defaultState(j.survey.palette().get(i));}
        var s=j.survey;var view=j.context.view();int checks=0,writes=0;long deadline=System.nanoTime()+3_000_000L;var pos=new BlockPos.MutableBlockPos();
        while(j.cursor<j.region.size()&&checks++<TowerMaterializePolicy.MAX_CHECKS_PER_BATCH&&System.nanoTime()<deadline&&!j.cancelled&&!j.context.server().isPublished()){
            if(j.mode==Mode.PLACE&&(writes>=TowerMaterializePolicy.MAX_WRITES_PER_BATCH||j.placed>=TowerMaterializePolicy.MAX_WRITES))break;
            int index=j.region.index(j.cursor++,s.height(),s.depth()),material=s.blocks()[index];if(material==0)continue;
            var state=j.states[material];if(state==null){j.unsupported++;continue;}
            int y=index%s.height(),z=index/s.height()%s.depth(),x=index/s.height()/s.depth();pos.set(view.ox()+x,view.oy()+y,view.oz()+z);
            if(!validLoaded(level,pos)){j.unloaded++;continue;}
            if(!level.getBlockState(pos).isAir()){j.occupied++;continue;}
            boolean besidePlayer=false;var box=new AABB(pos).inflate(.1);for(var player:level.players())if(player.getBoundingBox().intersects(box)){besidePlayer=true;break;}
            if(besidePlayer){j.unsafe++;continue;}
            j.found++;
            // No neighbour update/drops: conservative placement of exact known
            // default block states. Existing blocks are never replaced.
            if(j.mode==Mode.PLACE){if(level.setBlock(pos,state,18)){j.placed++;writes++;}else j.unsafe++;}
        }
        return j.cancelled||j.cursor>=j.region.size()||j.mode==Mode.PLACE&&j.placed>=TowerMaterializePolicy.MAX_WRITES;
    }
    private static boolean captureStep(Job j,ServerLevel level){
        var s=j.survey;var view=j.context.view();int columns=s.width()*s.depth(),checks=0;long deadline=System.nanoTime()+3_000_000L;var pos=new BlockPos.MutableBlockPos();
        // Find the buildable vertical interval once. Survey anchors can put
        // padded rows below bedrock/above build height; that does NOT make an
        // otherwise loaded whole column unknown. Preserve source-only rows.
        if(j.captureLow<0){
            var range=TowerMaterializePolicy.captureRange(s.height(),y->!level.isOutsideBuildHeight(pos.set(view.ox(),view.oy()+y,view.oz())));
            if(range==null)throw new IllegalStateException("Installed survey is entirely outside this world's build height. Restore the same local placement used for materialization.");
            j.captureLow=range.low();j.captureHigh=range.high();
        }
        while(j.cursor<columns&&checks+s.height()<=TowerMaterializePolicy.MAX_CHECKS_PER_BATCH&&System.nanoTime()<deadline&&!j.cancelled&&!j.context.server().isPublished()){
            int col=j.cursor++,x=col/s.depth(),z=col%s.depth(),base=col*s.height();checks+=s.height();
            pos.set(view.ox()+x,view.oy()+j.captureLow,view.oz()+z);
            if(!validLoaded(level,pos)){j.unknown.set(col);j.unloaded++;continue;}
            // Preserve source rows outside the physical world where known.
            // An older unknown column has no source blocks there; keep those
            // unrepresentable rows air while recovering its loaded real area.
            if(j.captureLow>0){System.arraycopy(s.blocks(),base,j.capture,base,j.captureLow);j.retainedOutside+=j.captureLow;}
            if(j.captureHigh<s.height()-1){int high=j.captureHigh+1,n=s.height()-high;System.arraycopy(s.blocks(),base+high,j.capture,base+high,n);j.retainedOutside+=n;}
            for(int y=j.captureLow;y<=j.captureHigh;y++){
                pos.set(view.ox()+x,view.oy()+y,view.oz()+z);var block=level.getBlockState(pos);if(block.isAir())continue;
                String key=BuiltInRegistries.BLOCK.getKey(block.getBlock()).toString();Integer id=j.ids.get(key);
                if(id==null){if(j.palette.size()>=4096)throw new IllegalStateException("Capture has too many block kinds.");id=j.palette.size();j.ids.put(key,id);j.palette.add(key);}
                j.capture[base+y]=id;j.found++;
            }
        }
        return j.cancelled||j.cursor>=columns;
    }
    private static void finishBatch(Job j,boolean done,String error){
        if(job!=j)return;j.inFlight=false;
        if(error!=null||j.cancelled||!same(j.context)){job=null;prepared=null;notice((error==null?"Operation stopped because the world/survey changed.":error)+" "+j.placed+" real blocks placed remain.");return;}
        if(!done){long now=System.currentTimeMillis();if(now-j.lastNotice>10_000){j.lastNotice=now;int total=j.mode==Mode.CAPTURE?j.survey.width()*j.survey.depth():j.region.size();notice(j.mode.name().toLowerCase(Locale.ROOT)+" "+(100L*j.cursor/Math.max(1,total))+"%"+(j.mode==Mode.PLACE?" • "+j.placed+" placed":""));}return;}
        job=null;
        if(j.mode==Mode.PREVIEW){
            prepared=new Plan(j.context,j.survey,j.region,System.currentTimeMillis()+180_000,j.found);
            notice("Preview: "+j.found+" placeable into AIR, "+j.occupied+" existing blocks kept, "+j.unloaded+" unloaded/outside, "+j.unsupported+" unsupported, "+j.unsafe+" near player/unsafe. Limit "+TowerMaterializePolicy.MAX_WRITES+" real blocks per run. /toweredit materialize confirm within 3 minutes to build; no blocks changed yet.");
        }else if(j.mode==Mode.PLACE){
            TowerSurveyEditor.afterMaterialized(j.context.view());
            notice("Placed "+j.placed+" real blocks, kept "+j.occupied+" occupied, skipped "+j.unloaded+" unloaded, "+j.unsupported+" unsupported, "+j.unsafe+" unsafe."+(j.placed>=TowerMaterializePolicy.MAX_WRITES?" Run materialize preview again for remaining air positions.":"")+" Hologram hidden; real blocks are walkable/breakable. /toweredit capture <newname> to export real edits.");
        }else{
            if(j.unknown.cardinality()==j.survey.width()*j.survey.depth()||j.found==0){notice("Capture cancelled: "+(j.found==0?"no real solid blocks found":"every column is unknown/unloaded")+". No empty file saved and no hologram replaced. Stand by the materialized Tower with its original local survey placement and retry with a new filename.");return;}
            var s=j.survey;var result=new TowerSurveyModel.Snapshot(s.minX(),s.minY(),s.minZ(),s.width(),s.height(),s.depth(),s.observer(),s.source(),List.copyOf(j.palette),j.capture,j.unknown);
            writing=true;
            CompletableFuture.supplyAsync(()->{try{TowerSurveyModel.write(result,j.target);return TowerSurveyModel.read(j.target);}catch(IOException e){throw new java.util.concurrent.CompletionException(e);}}).whenComplete((loaded,err)->mc().execute(()->{
                writing=false;if(err!=null){notice("Capture could not finish: "+(err.getCause()==null?err.getMessage():err.getCause().getMessage()));return;}
                boolean adopted=TowerSurveyEditor.adoptCaptured(j.target,loaded,j.context.view(),j.context.scope());
                notice("Captured "+j.found+" real block positions ("+j.unloaded+" unknown columns; "+j.retainedOutside+" source-only positions outside build height preserved) in "+j.target.getFileName()+". Original survey coordinates/source kept. "+(adopted?"Captured hologram installed hidden; /toweredit preview to see additions/removals.":"Capture file saved separately; current unsaved model/world was preserved. Save/clear it before importing the new file."));
            }));
        }
    }
    static LiteralArgumentBuilder<FabricClientCommandSource> commands(){
        return ClientCommands.literal("materialize").executes(c->preview(c.getSource(),false))
            .then(ClientCommands.literal("preview").executes(c->preview(c.getSource(),false)))
            .then(ClientCommands.literal("selection").executes(c->preview(c.getSource(),true)))
            .then(ClientCommands.literal("confirm").executes(c->confirm(c.getSource())))
            .then(ClientCommands.literal("cancel").executes(c->cancel(c.getSource())))
            .then(ClientCommands.literal("status").executes(c->{Job j=job;return say(c.getSource(),j!=null?j.mode+" • "+j.cursor+" positions/columns checked • "+j.placed+" real blocks placed":writing?"Capture file finishing.":prepared!=null?"Preview ready: "+prepared.candidates()+" placeable. /toweredit materialize confirm.":"No operation active.",true);}));
    }
    static LiteralArgumentBuilder<FabricClientCommandSource> captureCommand(){
        return ClientCommands.literal("capture").then(ClientCommands.argument("newname",StringArgumentType.string()).executes(c->capture(c.getSource(),StringArgumentType.getString(c,"newname"))));
    }
}
