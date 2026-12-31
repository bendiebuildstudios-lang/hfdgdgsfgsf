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

/** Preview-only render layer: exact 3D held item attached to a model's animated head. */
public final class PartyPetHats {
    private record BoundHat(String id,String fingerprint,ItemStack stack,CosmeticProfile.HatFit fit){}
    private record ExtractedHat(ItemStackRenderState model,CosmeticProfile.HatFit fit,String id){}
    private static final Map<Entity,BoundHat> HATS=Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<EntityRenderState,ExtractedHat> MODELS=Collections.synchronizedMap(new WeakHashMap<>());
    private static final java.util.Set<String> WARNED=java.util.concurrent.ConcurrentHashMap.newKeySet();
    private PartyPetHats(){}
    @SuppressWarnings({"rawtypes","unchecked"})
    public static void register(){
        LivingEntityRenderLayerRegistrationCallback.EVENT.register((type,renderer,helper,context)->helper.register(new HatLayer((RenderLayerParent)renderer)));
    }
    static CosmeticProfile.HatFit defaultFit(String pet,String accessory){
        if(CosmeticProfile.isCustomHat(accessory)){
            var specific=CosmeticProfile.hatFit(pet,accessory);
            if(specific.height()!=.31||specific.scale()!=.62)return specific;
        }
        return switch(pet){
                case "mini_bee"->new CosmeticProfile.HatFit(.24,.44);
                case "toy_duck","parrot"->new CosmeticProfile.HatFit(.29,.38);
                case "wolf","fox"->new CosmeticProfile.HatFit(.24,.50);
                case "villager"->new CosmeticProfile.HatFit(.65,.68);
                case "enderman"->new CosmeticProfile.HatFit(.52,.6);
                case "turtle","axolotl"->new CosmeticProfile.HatFit(.19,.40);
                default->new CosmeticProfile.HatFit(.49,.62);};
    }
    public static void setHat(LivingEntity entity,String accessory,String pet){
        if(accessory==null||accessory.isBlank()){HATS.remove(entity);return;}
        try{
            String fingerprint=accessory;
            CosmeticProfile.HatFit fit=defaultFit(pet,accessory);
            CosmeticProfile.CustomHat custom=null;
            if(CosmeticProfile.isCustomHat(accessory)){
                custom=CosmeticProfile.customHat(accessory);
                if(custom==null){HATS.remove(entity);return;}
                fingerprint=custom.itemId()+"|"+custom.model();
            }else if(!accessory.startsWith("accessory_")){HATS.remove(entity);return;}
            var adjusted=PartyAccessoriesScreen.preview!=null?PartyAccessoriesScreen.preview:CosmeticProfile.adjustment(pet,accessory);
            if(adjusted!=null)fit=adjusted;
            var old=HATS.get(entity);
            if(old!=null&&old.id().equals(accessory)&&old.fingerprint().equals(fingerprint)&&old.fit().equals(fit))return;
            ItemStack hat;
            if(custom!=null)hat=HeldModel.decode(custom.model(),custom.itemId());
            else{
                hat=new ItemStack(Items.PAPER);
                hat.set(DataComponents.ITEM_MODEL,Identifier.fromNamespaceAndPath("partygames",accessory));
            }
            if(hat.isEmpty())HATS.remove(entity);
            else HATS.put(entity,new BoundHat(accessory,fingerprint,hat,fit));
        }catch(RuntimeException ex){HATS.remove(entity);warn(accessory,ex);}
    }
    private static void warn(String id,RuntimeException ex){
        if(WARNED.add(id))System.err.println("[Party Games] Hat preview skipped: "+id+" ("+ex+")");
    }
    public static void extract(Entity entity,EntityRenderState state){
        if(state==null)return;
        BoundHat hat=HATS.get(entity);
        if(hat==null||Minecraft.getInstance().level==null){MODELS.remove(state);return;}
        try{
            var model=new ItemStackRenderState();
            Minecraft.getInstance().getItemModelResolver().updateForTopItem(model,hat.stack(),ItemDisplayContext.HEAD,
                Minecraft.getInstance().level,entity instanceof LivingEntity wearer ? wearer : null,entity.getId());
            MODELS.put(state,new ExtractedHat(model,hat.fit(),hat.id()));
        }catch(RuntimeException ex){MODELS.remove(state);warn(hat.id(),ex);}
    }
    /** Vanilla animals group their heads differently. Only attach to an actual head (or slime cube). */
    private static final String[][] HEAD_PATHS={
        {"head","real_head"},{"head"},{"bone","head"},{"body","head"},{"upper_body","head"},
        {"body","neck","head"},{"body","bone","head"},{"root","head"},{"cube"},{"bone"},{"body"}
    };
    private static String[] findHead(ModelPart root){
        for(String[] path:HEAD_PATHS){
            ModelPart part=root;boolean found=true;
            for(String segment:path){if(!part.hasChild(segment)){found=false;break;}part=part.getChild(segment);}
            if(found)return path;
        }
        return null;
    }
    private static final class HatLayer<S extends EntityRenderState,M extends EntityModel<S>> extends RenderLayer<S,M>{
        HatLayer(RenderLayerParent<S,M> parent){super(parent);}
        @Override public void submit(PoseStack pose,SubmitNodeCollector collector,int light,S state,float yRot,float xRot){
            var hat=MODELS.get(state);if(hat==null||hat.model().isEmpty())return;
            ModelPart root=getParentModel().root();
            String[] path=findHead(root);if(path==null)return;
            pose.pushPose();
            try{
                root.translateAndRotate(pose);
                ModelPart part=root;
                for(String segment:path){part=part.getChild(segment);part.translateAndRotate(pose);}
                pose.translate(hat.fit().x(),-hat.fit().height(),hat.fit().z());
                pose.mulPose(Axis.YP.rotationDegrees((float)hat.fit().rotation()));
                pose.mulPose(Axis.ZP.rotationDegrees(180));
                float scale=(float)hat.fit().scale();pose.scale(scale,scale,scale);
                hat.model().submit(pose,collector,light,OverlayTexture.NO_OVERLAY,0);
            }catch(RuntimeException ex){warn(hat.id(),ex);}
            finally{pose.popPose();}
        }
    }
}
