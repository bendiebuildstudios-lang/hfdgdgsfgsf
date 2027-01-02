package uk.bendiebuildstudios.partygames.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer.CrumblingOverlay;
import net.minecraft.world.level.block.entity.BlockEntity;
import uk.bendiebuildstudios.partygames.PartyNightShowHideArea;
import uk.bendiebuildstudios.partygames.TowerSurveyRemovals;

/** Also suppress global block-entity visual extraction inside the selected cuboid. */
@Mixin(BlockEntityRenderDispatcher.class)
public abstract class NightShowBlockEntityMixin {
    @Inject(method="tryExtractRenderState(Lnet/minecraft/world/level/block/entity/BlockEntity;FLnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;Z)Lnet/minecraft/client/renderer/blockentity/state/BlockEntityRenderState;",at=@At("HEAD"),cancellable=true)
    private void partygames$maskBlockEntity(BlockEntity entity,float delta,CrumblingOverlay overlay,boolean global,CallbackInfoReturnable<BlockEntityRenderState> cir){
        if(entity.getLevel() instanceof ClientLevel level&&(PartyNightShowHideArea.hidden(level,entity.getBlockPos())||TowerSurveyRemovals.hidden(level,entity.getBlockPos(),entity.getBlockState())))cir.setReturnValue(null);
    }
}
