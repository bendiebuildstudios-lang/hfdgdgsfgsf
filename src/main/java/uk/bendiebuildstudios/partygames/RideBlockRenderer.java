package uk.bendiebuildstudios.partygames;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.block.model.BlockDisplayContext;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

/**
 * Visual-only vanilla block models for the moving ride environments. Geometry is
 * submitted to the same feature collector as entities/items, not inserted into
 * level chunk sections, and resource packs supply the currently baked models.
 */
final class RideBlockRenderer {
    private static final int FULL_BRIGHT=15728880,MAX_PER_FRAME=384,MAX_MODEL_KEYS=96;
    private static final BlockDisplayContext DISPLAY=BlockDisplayContext.create();
    private RideBlockRenderer(){}
    static Frame frame(LevelRenderContext context,PoseStack ridePose){return new Frame(context,ridePose);}

    static final class Frame {
        private final LevelRenderContext context;
        private final PoseStack pose;
        private final Minecraft client;
        private final BlockModelResolver resolver;
        // One resolved state per material/state per frame; no retained stale baked
        // models after a resource reload, and no mutation after submission.
        private final Map<String,Model> models=new HashMap<>();
        private final Set<String> unsupported=new HashSet<>();
        private TextureAtlasSprite lavaStill,lavaFlow;
        private boolean lavaUnavailable;
        private int submitted;
        private Frame(LevelRenderContext context,PoseStack ridePose){
            this.context=context;this.pose=ridePose;this.client=Minecraft.getInstance();
            this.resolver=new BlockModelResolver(client.getModelManager());
        }
        void block(String spec,float x,float y,float z){
            if(submitted>=MAX_PER_FRAME||spec==null||spec.length()>180||client.level==null
                ||!Float.isFinite(x)||!Float.isFinite(y)||!Float.isFinite(z)||Math.abs(x)>256||Math.abs(y)>256||Math.abs(z)>256)return;
            try{
                if(spec.equals("minecraft:lava")||spec.equals("lava")||spec.equals("minecraft:lava[flowing=true]")||spec.equals("lava[flowing=true]")){
                    if(lava(x,y,z,spec.contains("flowing=true"),1))submitted++;
                    return;
                }
                // Renderer-only repeated lava surface (not a Minecraft block
                // property). Tile the real animated fluid sprite per block,
                // submitting the entire short strip as one bounded draw.
                if(spec.matches("(minecraft:)?lava\\[run=(?:[1-9]|1[0-6])\\]")){
                    int run=Integer.parseInt(spec.substring(spec.indexOf('=')+1,spec.length()-1));
                    if(lava(x,y,z,false,run))submitted++;
                    return;
                }
                if(unsupported.contains(spec))return;
                Model model=models.get(spec);
                if(model==null){
                    if(models.size()+unsupported.size()>=MAX_MODEL_KEYS)return;
                    model=resolve(spec);
                    if(model==null){unsupported.add(spec);return;}
                    models.put(spec,model);
                }
                submitted++;
                pose.pushPose();
                try{
                    pose.translate(x,y,z);
                    if(model.block()!=null)model.block().submit(pose,context.submitNodeCollector(),FULL_BRIGHT,OverlayTexture.NO_OVERLAY,0);
                    else{
                        // A block-entity-only decorative model can use its closed
                        // block-item appearance, centered in the same virtual cell.
                        pose.translate(.5,.5,.5);
                        model.item().submit(pose,context.submitNodeCollector(),FULL_BRIGHT,OverlayTexture.NO_OVERLAY,0);
                    }
                }finally{pose.popPose();}
            }catch(RuntimeException|LinkageError unsupportedModel){if(unsupported.size()<MAX_MODEL_KEYS)unsupported.add(spec);}
        }
        private Model resolve(String spec){
            int bracket=spec.indexOf('[');
            String base=bracket<0?spec:spec.substring(0,bracket);
            if(!base.contains(":"))base="minecraft:"+base;
            if(!base.matches("minecraft:[a-z0-9_./-]{1,100}"))return null;
            if(bracket>=0&&(!spec.endsWith("]")||spec.indexOf('[',bracket+1)>=0))return null;
            var block=BuiltInRegistries.BLOCK.getValue(Identifier.parse(base));
            if(block==null||block.defaultBlockState().isAir())return null;
            BlockState state=block.defaultBlockState();
            // The scenery's adjacent fence posts run along the track. Explicit
            // properties override these defaults if a scene wants a different fit.
            if(base.endsWith("_fence")){
                state=property(state,"north","true");state=property(state,"south","true");
            }
            if(bracket>=0){
                String props=spec.substring(bracket+1,spec.length()-1);
                if(!props.isBlank())for(String assignment:props.split(",",-1)){
                    String[] pair=assignment.split("=",-1);
                    if(pair.length!=2||!pair[0].matches("[a-z0-9_]+")||!pair[1].matches("[a-z0-9_]+"))return null;
                    state=property(state,pair[0],pair[1]);
                }
            }
            var render=new BlockModelRenderState();
            resolver.update(render,state,DISPLAY);
            if(!render.isEmpty())return new Model(render,null);
            // Never create live chest/spawner BEs. If a pack has no independent
            // block model, the vanilla item representation is a read-only fallback.
            ItemStack stack=new ItemStack(block.asItem());if(stack.isEmpty())return null;
            var item=new ItemStackRenderState();
            client.getItemModelResolver().updateForTopItem(item,stack,ItemDisplayContext.NONE,client.level,null,0);
            return new Model(null,item);
        }
        private boolean lava(float x,float y,float z,boolean flowing,int run){
            if(lavaUnavailable)return false;
            if(lavaStill==null){
                try{
                    var model=client.getModelManager().getFluidStateModelSet().get(Blocks.LAVA.defaultBlockState().getFluidState());
                    lavaStill=model.stillMaterial().sprite();lavaFlow=model.flowingMaterial().sprite();
                }catch(RuntimeException|LinkageError missing){lavaUnavailable=true;return false;}
            }
            var sprite=flowing?lavaFlow:lavaStill;
            if(sprite==null)return false;
            // Fluid models use baked atlas sprites, not the solid block resolver.
            // A shallow source surface (or full-height flowing column) is visual only.
            float h=flowing?1f:.90f;
            pose.pushPose();
            try{
                pose.translate(x,y,z);
                context.submitNodeCollector().submitCustomGeometry(pose,RenderTypes.entitySolid(sprite.atlasLocation()),(p,out)->{for(int i=0;i<run;i++)fluidBox(out,p,sprite,h,i,i==0,i==run-1);});
            }finally{pose.popPose();}
            return true;
        }
    }
    private record Model(BlockModelRenderState block,ItemStackRenderState item){}
    private static BlockState property(BlockState state,String name,String value){
        Property<?> p=state.getBlock().getStateDefinition().getProperty(name);
        return p==null?state:propertyValue(state,p,value);
    }
    private static <T extends Comparable<T>> BlockState propertyValue(BlockState state,Property<T> property,String value){
        var match=property.getValue(value);
        return match.isPresent()?state.setValue(property,match.get()):state;
    }
    private static void fluidBox(VertexConsumer out,PoseStack.Pose pose,TextureAtlasSprite sprite,float height,float z,boolean near,boolean far){
        float u0=sprite.getU0(),u1=sprite.getU1(),v0=sprite.getV0(),v1=sprite.getV1(),Z=z+1;
        quad(out,pose,u0,u1,v0,v1,0,1,0,0,height,Z,1,height,Z,1,height,z,0,height,z);
        quad(out,pose,u0,u1,v0,v1,0,-1,0,0,0,z,1,0,z,1,0,Z,0,0,Z);
        if(near)quad(out,pose,u0,u1,v0,v1,0,0,-1,1,0,z,0,0,z,0,height,z,1,height,z);
        if(far)quad(out,pose,u0,u1,v0,v1,0,0,1,0,0,Z,1,0,Z,1,height,Z,0,height,Z);
        quad(out,pose,u0,u1,v0,v1,-1,0,0,0,0,z,0,0,Z,0,height,Z,0,height,z);
        quad(out,pose,u0,u1,v0,v1,1,0,0,1,0,Z,1,0,z,1,height,z,1,height,Z);
    }
    private static void quad(VertexConsumer out,PoseStack.Pose p,float u0,float u1,float v0,float v1,float nx,float ny,float nz,
                             float ax,float ay,float az,float bx,float by,float bz,float cx,float cy,float cz,float dx,float dy,float dz){
        vertex(out,p,ax,ay,az,u0,v1,nx,ny,nz);vertex(out,p,bx,by,bz,u1,v1,nx,ny,nz);
        vertex(out,p,cx,cy,cz,u1,v0,nx,ny,nz);vertex(out,p,dx,dy,dz,u0,v0,nx,ny,nz);
    }
    private static void vertex(VertexConsumer out,PoseStack.Pose p,float x,float y,float z,float u,float v,float nx,float ny,float nz){
        out.addVertex(p,x,y,z).setColor(0xffffffff).setUv(u,v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(p,nx,ny,nz);
    }
}
