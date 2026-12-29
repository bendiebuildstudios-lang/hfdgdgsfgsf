package uk.bendiebuildstudios.partygames;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Local preview-only render layer. It follows the animated head, never spawns a pet as a hat. */
public final class PartyPetHats {
    private static final Map<Entity,ItemStack> HATS=Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<EntityRenderState,ItemStackRenderState> MODELS=Collections.synchronizedMap(new WeakHashMap<>());
    private PartyPetHats(){}
    @SuppressWarnings({"rawtypes","unchecked"})
    public static void register(){
        LivingEntityRenderLayerRegistrationCallback.EVENT.register((type,renderer,helper,context)->helper.register(new HatLayer((RenderLayerParent)renderer)));
    }
    public static void setHat(LivingEntity entity,String accessory){
        HATS.remove(entity);
        if(accessory==null||accessory.isBlank())return;
        ItemStack hat;
        if("custom_pet_hat".equals(accessory))hat=CosmeticProfile.petHatStack();
        else if(accessory.startsWith("accessory_")){
            hat=new ItemStack(Items.PAPER);
            hat.set(DataComponents.ITEM_MODEL,Identifier.fromNamespaceAndPath("partygames",accessory));
        }else return;
        if(!hat.isEmpty())HATS.put(entity,hat);
    }
    public static void extract(Entity entity,EntityRenderState state){
        ItemStack hat=HATS.get(entity);
        if(hat==null){MODELS.remove(state);return;}
        if(Minecraft.getInstance().level==null){MODELS.remove(state);return;}
        var model=new ItemStackRenderState();
        Minecraft.getInstance().getItemModelResolver().updateForTopItem(model,hat,ItemDisplayContext.HEAD,Minecraft.getInstance().level,null,0);
        MODELS.put(state,model);
    }
    private static final class HatLayer<S extends EntityRenderState,M extends EntityModel<S>> extends RenderLayer<S,M>{
        HatLayer(RenderLayerParent<S,M> parent){super(parent);}
        @Override public void submit(PoseStack pose,SubmitNodeCollector collector,int light,S state,float yRot,float xRot){
            var hat=MODELS.get(state);if(hat==null||hat.isEmpty())return;
            ModelPart root=getParentModel().root();
            pose.pushPose();
            root.translateAndRotate(pose);
            if(root.hasChild("head")){
                root.getChild("head").translateAndRotate(pose);
                pose.translate(0,-0.31,0);
            }else if(root.hasChild("bone")){
                var bone=root.getChild("bone");bone.translateAndRotate(pose);
                if(bone.hasChild("head")){bone.getChild("head").translateAndRotate(pose);pose.translate(0,-0.31,0);}
                else pose.translate(0,-0.3,-0.17);
            }else {pose.popPose();return;}
            pose.mulPose(Axis.ZP.rotationDegrees(180));
            pose.scale(0.62f,0.62f,0.62f);
            hat.submit(pose,collector,light,OverlayTexture.NO_OVERLAY,0);
            pose.popPose();
        }
    }
}
