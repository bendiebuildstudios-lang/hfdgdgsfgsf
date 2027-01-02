package uk.bendiebuildstudios.partygames;

import java.util.*;
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.renderer.v1.Renderer;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.Mesh;
import net.fabricmc.fabric.api.client.renderer.v1.model.FabricBlockStateModel;
import net.fabricmc.fabric.api.client.renderer.v1.render.FabricOrderedSubmitNodeCollector;
import net.fabricmc.fabric.api.client.renderer.v1.render.ChunkSectionLayerHelper;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Cached, whole-section baked block model geometry. Uses Fabric's native model
 * quads, including resource-pack UVs, material layers and actual partial shapes.
 * Never inserts blocks or entities into the world. */
final class TowerSurveyMeshCache {
    record Key(int x,int y,int z){}
    record Built(Mesh mesh,int count,int skipped,int quads,boolean translucent){}
    record Stats(int cells,int quads,int skipped,int pending,boolean limited,boolean failed){}
    private final LinkedHashMap<Key,Built> cache=new LinkedHashMap<>(128,.75f,true);
    private final Map<Integer,BlockState> states=new HashMap<>();
    private final Map<Key,Integer> estimates=new HashMap<>();
    private final Set<Integer> unsupported=new HashSet<>();
    private Object dataIdentity,modelIdentity,modelSetIdentity,worldIdentity,rendererIdentity;
    private int cachedQuads;
    private boolean failed;
    private static Key key(TowerSurveyDelta.Chunk c){return new Key(c.cx(),c.cy(),c.cz());}
    void clear(){cache.clear();states.clear();unsupported.clear();estimates.clear();cachedQuads=0;dataIdentity=modelIdentity=modelSetIdentity=worldIdentity=rendererIdentity=null;failed=false;}
    private static int directionBit(Direction face){if(face==null)return 0;return switch(face){case WEST->1;case EAST->2;case DOWN->4;case UP->8;case NORTH->16;case SOUTH->32;};}
    private Built build(TowerSurveyDelta.Delta data,TowerSurveyDelta.Chunk chunk,int[] colours,Renderer renderer){
        var mc=Minecraft.getInstance();
        var mesh=renderer.mutableMesh();var emitter=mesh.emitter();var random=RandomSource.create();
        int skipped=0,count=0;int[] quads={0};boolean[] overflow={false},translucent={false};
        int bx=chunk.cx()*16,by=chunk.cy()*16,bz=chunk.cz()*16;
        for(var cell:chunk.cells()){
            int id=cell.material();if(unsupported.contains(id)){skipped++;continue;}
            BlockState state=states.get(id);if(state==null){
                state=TowerSurveyBlockStates.resolve(data.palette().get(id));if(state==null){unsupported.add(id);skipped++;continue;}states.put(id,state);
            }
            var model=mc.getModelManager().getBlockStateModelSet().get(state);
            var fabric=(FabricBlockStateModel)(Object)model;
            int before=quads[0],x=cell.x()-bx,y=cell.y()-by,z=cell.z()-bz;
            int mask=cell.mask(),tint=0xff000000|colours[id];
            boolean partial=TowerSurveyStateKey.partial(data.palette().get(id));
            emitter.pushTransform(q->{
                if(quads[0]>=TowerSurveyMeshPlan.MAX_CHUNK_QUADS){overflow[0]=true;return false;}
                // For overlay geometry cull faces only when already covered by
                // adjacent changed full blocks. No camera-facing cull or live-state test.
                Direction face=q.cullFace();if(!partial&&face!=null&&(mask&directionBit(face))==0)return false;
                q.translate(x,y,z);if(q.tintIndex()>=0){q.multiplyColor(tint);q.tintIndex(-1);}
                q.cullFace(null);if(q.chunkLayer()==ChunkSectionLayer.TRANSLUCENT)translucent[0]=true;
                quads[0]++;return true;
            });
            try{
                BlockPos worldPos=new BlockPos(data.minX()+cell.x(),data.minY()+cell.y(),data.minZ()+cell.z());
                random.setSeed(worldPos.asLong()*0x9e3779b97f4a7c15L);
                // A deliberately empty context avoids resolving real server neighbors
                // into the virtual captured build. State/UV still comes from the pack.
                fabric.emitQuads(emitter,BlockAndTintGetter.EMPTY,worldPos,state,random,face->!partial&&face!=null&&(mask&directionBit(face))==0);
            }catch(RuntimeException|LinkageError ex){unsupported.add(id);skipped++;}
            finally{emitter.popTransform();}
            if(overflow[0])return null;
            if(quads[0]>before)count++;else if(!unsupported.contains(id))skipped++;
        }
        return new Built(mesh.immutableCopy(),count,skipped,mesh.size(),translucent[0]);
    }
    private void put(Key key,Built built){
        while(!cache.isEmpty()&&(cachedQuads+built.quads()>TowerSurveyMeshPlan.MAX_CACHE_QUADS||cache.size()>=512)){
            var iter=cache.entrySet().iterator();var old=iter.next();cachedQuads-=old.getValue().quads();iter.remove();
        }
        cache.put(key,built);cachedQuads+=built.quads();
    }
    Stats render(LevelRenderContext ctx,PoseStack stack,TowerSurveyDelta.Delta data,int[] colours,double cx,double cy,double cz,double range){
        var mc=Minecraft.getInstance();
        try{
            var renderer=Renderer.get();var modelSet=mc.getModelManager().getBlockStateModelSet();var stamp=modelSet.get(Blocks.STONE.defaultBlockState());
            if(dataIdentity!=data||worldIdentity!=mc.level||modelIdentity!=stamp||modelSetIdentity!=modelSet||rendererIdentity!=renderer){
                clear();dataIdentity=data;worldIdentity=mc.level;modelIdentity=stamp;modelSetIdentity=modelSet;rendererIdentity=renderer;
            }
            if(failed||renderer==null)return new Stats(0,0,0,0,false,true);
            var selection=TowerSurveyMeshPlan.select(data.chunks(),cx,cy,cz,range,c->{var old=cache.get(key(c));return old==null?estimates.computeIfAbsent(key(c),k->TowerSurveyMeshPlan.estimate(c,data.palette())):old.quads();});
            int buildCells=0,buildChunks=0,rendered=0,quads=0,skipped=0,pending=0;boolean limited=selection.limited();
            var collector=(FabricOrderedSubmitNodeCollector)(Object)ctx.submitNodeCollector();
            for(var chunk:selection.chunks()){
                Key key=key(chunk);Built built=cache.get(key);
                if(built==null){
                    if(buildChunks>=TowerSurveyMeshPlan.MAX_BUILD_CHUNKS||buildCells>0&&buildCells+chunk.cells().size()>TowerSurveyMeshPlan.MAX_BUILD_CELLS){pending++;continue;}
                    buildChunks++;buildCells+=chunk.cells().size();built=build(data,chunk,colours,renderer);
                    if(built==null){failed=true;return new Stats(rendered,quads,skipped,pending,true,true);}
                    put(key,built);
                }
                if(quads+built.quads()>TowerSurveyMeshPlan.MAX_FRAME_QUADS){limited=true;break;}
                if(built.quads()>0){
                    stack.pushPose();try{stack.translate(chunk.cx()*16,chunk.cy()*16,chunk.cz()*16);
                        collector.submitBlockModel(stack,ChunkSectionLayerHelper::getMovingBlockRenderType,built.translucent(),List.of(),built.mesh(),new int[0],15728880,OverlayTexture.NO_OVERLAY,0);
                    }finally{stack.popPose();}
                }
                rendered+=built.count();quads+=built.quads();skipped+=built.skipped();
            }
            return new Stats(rendered,quads,skipped,pending,limited,false);
        }catch(RuntimeException|LinkageError ex){failed=true;return new Stats(0,0,0,0,false,true);}
    }
}
