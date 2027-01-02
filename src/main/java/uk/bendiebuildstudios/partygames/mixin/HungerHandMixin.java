package uk.bendiebuildstudios.partygames.mixin;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import uk.bendiebuildstudios.partygames.PartyMinigameState;
import uk.bendiebuildstudios.partygames.HungerBowVisual;
import uk.bendiebuildstudios.partygames.PartyRhythmRideCosmetics;
import uk.bendiebuildstudios.partygames.BendieLauncherModel;
@Mixin(ItemInHandRenderer.class)
public abstract class HungerHandMixin {
    @Shadow private ItemStack mainHandItem;
    @Shadow private ItemStack offHandItem;
    @Shadow private void renderPlayerArm(PoseStack pose,SubmitNodeCollector collector,int light,float equip,float swing,HumanoidArm arm){throw new AssertionError();}
    @Unique private ItemStack partyGames$originalMain;
    @Unique private ItemStack partyGames$originalOff;
    @Unique private boolean partyGames$replaceMain;
    @Unique private boolean partyGames$replaceOff;
    @Unique private boolean partyGames$gunFit;
    @Unique private boolean partyGames$rideFit;
    @Unique private boolean partyGames$rideSharedPose;
    @Inject(method="submitHandsWithItems",at=@At("HEAD"),cancellable=true)
    private void partyGames$heldModel(float partial,PoseStack pose,SubmitNodeCollector collector,LocalPlayer player,int light,CallbackInfo ci){
        HungerBowVisual.end();
        if(PartyMinigameState.hungerSpectating()){ci.cancel();return;}
        if(PartyRhythmRideCosmetics.hideNativeHands()){ci.cancel();return;}
        if(PartyRhythmRideCosmetics.overrideHands()){
            partyGames$originalMain=mainHandItem;partyGames$originalOff=offHandItem;partyGames$replaceMain=partyGames$replaceOff=true;
            mainHandItem=PartyRhythmRideCosmetics.mainHand(player);offHandItem=PartyRhythmRideCosmetics.offHand(player);return;
        }
        ItemStack actual=uk.bendiebuildstudios.partygames.BuildBattle.heldStack();
        if(actual==null)actual=uk.bendiebuildstudios.partygames.PartyGuessWho.heldStack();
        if(actual==null)actual=uk.bendiebuildstudios.partygames.MemoryBuilders.heldStack();
        if(actual==null)actual=uk.bendiebuildstudios.partygames.PartyToyMania.heldStack();
        if(actual==null)actual=PartyMinigameState.hungerHeldStack();
        if(actual==null)actual=uk.bendiebuildstudios.partygames.PartyAlbum.heldStack();
        if(actual==null)actual=uk.bendiebuildstudios.partygames.ModelClipboard.heldPreview();
        if(actual!=null){partyGames$originalMain=mainHandItem;partyGames$replaceMain=true;mainHandItem=actual;}
        if(uk.bendiebuildstudios.partygames.BuildBattle.controlsActive()||PartyMinigameState.mysteryRoomActive()||uk.bendiebuildstudios.partygames.PartyToyMania.blasterEquipped()){
            partyGames$originalOff=offHandItem;partyGames$replaceOff=true;offHandItem=ItemStack.EMPTY;
        }
        HungerBowVisual.begin(player,actual);
    }
    /** Vanilla 26.2 uses this private renderer once per hand. Substitute the independent
     * physical swing progress in-place, retaining the actual vanilla attack transform. */
    @ModifyArgs(method="submitHandsWithItems",at=@At(value="INVOKE",target="Lnet/minecraft/client/renderer/ItemInHandRenderer;submitArmWithItem(Lnet/minecraft/client/player/AbstractClientPlayer;FFLnet/minecraft/world/InteractionHand;FLnet/minecraft/world/item/ItemStack;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;I)V"))
    private void partyGames$rideSwing(Args args){
        if(!PartyRhythmRideCosmetics.overrideHands()||!(args.get(0) instanceof LocalPlayer player))return;
        InteractionHand hand=args.get(3);float vanilla=args.get(4);
        // Both the arm and model use a single outer pose below; vanilla swing is idle.
        args.set(4,0f);args.set(6,0f);
    }
    /** Render the real skinned player arm through the vanilla arm renderer, even
     * with an empty hand. Ordinary held items continue through their vanilla pose. */
    @Inject(method="submitArmWithItem",at=@At("HEAD"),cancellable=true)
    private void partyGames$rideActualArm(AbstractClientPlayer player,float partial,float pitch,InteractionHand hand,float swing,ItemStack item,float equip,PoseStack pose,SubmitNodeCollector collector,int light,CallbackInfo ci){
        if(BendieLauncherModel.visible(player)&&player instanceof LocalPlayer local){
            if(hand==InteractionHand.MAIN_HAND){
                pose.pushPose();renderPlayerArm(pose,collector,light,0f,BendieLauncherModel.armSwing(),player.getMainArm());pose.popPose();
                BendieLauncherModel.render(pose,collector,local);
            }
            // Hide the real held visuals only while the virtual celebration prop is equipped.
            ci.cancel();return;
        }
        if(!PartyRhythmRideCosmetics.overrideHands()){
            if(hand==InteractionHand.MAIN_HAND&&!item.isEmpty())partyGames$gunFit=uk.bendiebuildstudios.partygames.HungerModelFits.pushHeldGun(pose);
            return;
        }
        HumanoidArm main=player.getMainArm(),arm=hand==InteractionHand.MAIN_HAND?main:(main==HumanoidArm.LEFT?HumanoidArm.RIGHT:HumanoidArm.LEFT);
        float progress=player instanceof LocalPlayer local?PartyRhythmRideCosmetics.swingProgress(local,hand,0f):0f;
        float hit=(float)Math.sin(Math.PI*Math.min(1f,progress));
        float sign=arm==HumanoidArm.LEFT?-1f:1f;
        pose.pushPose();partyGames$rideSharedPose=true;
        pose.translate(-sign*.07f*hit,-.18f*hit,-.22f*hit);
        pose.mulPose(Axis.XP.rotationDegrees(-32f*hit));
        pose.mulPose(Axis.ZP.rotationDegrees(sign*12f*hit));
        pose.pushPose();renderPlayerArm(pose,collector,light,0f,0f,arm);pose.popPose();
        // The normal main-hand empty path would draw that arm a second time.
        if(item.isEmpty()){pose.popPose();partyGames$rideSharedPose=false;ci.cancel();return;}
        partyGames$rideFit=PartyRhythmRideCosmetics.pushHeldFit(pose,arm);
    }
    @Inject(method="submitArmWithItem",at=@At("RETURN"))
    private void partyGames$restoreGunFit(AbstractClientPlayer player,float partial,float pitch,InteractionHand hand,float swing,ItemStack item,float equip,PoseStack pose,SubmitNodeCollector collector,int light,CallbackInfo ci){
        if(partyGames$rideFit){pose.popPose();partyGames$rideFit=false;}
        if(partyGames$rideSharedPose){pose.popPose();partyGames$rideSharedPose=false;}
        if(partyGames$gunFit){pose.popPose();partyGames$gunFit=false;}
    }
    /** A bow/map in the real inventory must not suppress the virtual second hand. */
    @Inject(method="evaluateWhichHandsToRender",at=@At("RETURN"),cancellable=true)
    private static void partyGames$rideBothHands(LocalPlayer player,CallbackInfoReturnable<Object> cir){
        boolean mystery=PartyMinigameState.mysteryRoomActive()||uk.bendiebuildstudios.partygames.PartyToyMania.blasterEquipped();
        if(!mystery&&!PartyRhythmRideCosmetics.overrideHands()&&!BendieLauncherModel.visible(player))return;
        Object selection=cir.getReturnValue();if(selection==null||!selection.getClass().isEnum())return;
        for(Object candidate:selection.getClass().getEnumConstants())if(candidate instanceof Enum<?> value&&value.name().equals(mystery?"RENDER_MAIN_HAND_ONLY":"RENDER_BOTH_HANDS")){cir.setReturnValue(candidate);return;}
    }
    @Inject(method="submitHandsWithItems",at=@At("RETURN"))
    private void partyGames$restoreHand(float partial,PoseStack pose,SubmitNodeCollector collector,LocalPlayer player,int light,CallbackInfo ci){
        HungerBowVisual.end();
        if(partyGames$replaceMain){mainHandItem=partyGames$originalMain;partyGames$originalMain=null;partyGames$replaceMain=false;}
        if(partyGames$replaceOff){offHandItem=partyGames$originalOff;partyGames$originalOff=null;partyGames$replaceOff=false;}
    }
}
