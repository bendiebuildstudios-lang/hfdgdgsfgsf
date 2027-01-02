package uk.bendiebuildstudios.partygames;

import java.util.*;
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.block.model.BlockDisplayContext;
import net.minecraft.client.renderer.texture.OverlayTexture;

/** Native resource-pack block geometry for partial survey cells, not real blocks. */
final class TowerSurveyNativeModels {
    static final int MAX_MODELS=1024,MAX_KEYS=256;
    private final LevelRenderContext ctx;
    private final PoseStack pose;
    private final BlockModelResolver resolver;
    private final Map<String,BlockModelRenderState> models=new HashMap<>();
    private final Set<String> unsupported=new HashSet<>();
    private static final BlockDisplayContext DISPLAY=BlockDisplayContext.create();
    private int submitted;
    TowerSurveyNativeModels(LevelRenderContext ctx,PoseStack pose){
        this.ctx=ctx;this.pose=pose;resolver=new BlockModelResolver(Minecraft.getInstance().getModelManager());
    }
    int count(){return submitted;}
    boolean full(){return submitted>=MAX_MODELS;}
    boolean submit(String key,int x,int y,int z){
        if(full()||unsupported.contains(key))return false;
        try{
            var model=models.get(key);
            if(model==null){
                if(models.size()+unsupported.size()>=MAX_KEYS)return false;
                var state=TowerSurveyBlockStates.resolve(key);
                if(state==null){unsupported.add(key);return false;}
                model=new BlockModelRenderState();resolver.update(model,state,DISPLAY);
                if(model.isEmpty()){unsupported.add(key);return false;}
                models.put(key,model);
            }
            pose.pushPose();
            try{pose.translate(x,y,z);model.submit(pose,ctx.submitNodeCollector(),15728880,OverlayTexture.NO_OVERLAY,0);}
            finally{pose.popPose();}
            submitted++;return true;
        }catch(RuntimeException|LinkageError ex){if(unsupported.size()<MAX_KEYS)unsupported.add(key);return false;}
    }
}
