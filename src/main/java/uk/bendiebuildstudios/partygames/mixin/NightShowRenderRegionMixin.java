package uk.bendiebuildstudios.partygames.mixin;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import uk.bendiebuildstudios.partygames.PartyNightShowHideArea;

/** Render snapshot only. Never intercept ClientLevel's actual state, collision or network. */
@Mixin(RenderSectionRegion.class)
public abstract class NightShowRenderRegionMixin {
    @Shadow @Final private ClientLevel level;
    @Inject(method="getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;",at=@At("HEAD"),cancellable=true)
    private void partygames$maskBlock(BlockPos pos,CallbackInfoReturnable<BlockState> cir){
        if(PartyNightShowHideArea.hidden(level,pos))cir.setReturnValue(Blocks.AIR.defaultBlockState());
    }
    @Inject(method="getFluidState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/material/FluidState;",at=@At("HEAD"),cancellable=true)
    private void partygames$maskFluid(BlockPos pos,CallbackInfoReturnable<FluidState> cir){
        if(PartyNightShowHideArea.hidden(level,pos))cir.setReturnValue(Blocks.AIR.defaultBlockState().getFluidState());
    }
    @Inject(method="getBlockEntity(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/entity/BlockEntity;",at=@At("HEAD"),cancellable=true)
    private void partygames$maskBlockEntity(BlockPos pos,CallbackInfoReturnable<BlockEntity> cir){
        if(PartyNightShowHideArea.hidden(level,pos))cir.setReturnValue(null);
    }
}
