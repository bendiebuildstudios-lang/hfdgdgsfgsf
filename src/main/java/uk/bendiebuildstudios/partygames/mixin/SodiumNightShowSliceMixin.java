package uk.bendiebuildstudios.partygames.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import uk.bendiebuildstudios.partygames.PartyNightShowHideArea;

/** Optional Sodium 0.9.x render-only slice. No dependency on Sodium at compile time. */
@Pseudo
@Mixin(targets="net.caffeinemc.mods.sodium.client.world.LevelSlice",remap=false)
public abstract class SodiumNightShowSliceMixin {
    @Unique private ClientLevel partygames$maskLevel;
    @Unique private boolean partygames$reported;
    @Inject(method="<init>(Lnet/minecraft/client/multiplayer/ClientLevel;)V",at=@At("RETURN"),require=0,remap=false)
    private void partygames$captureRenderWorld(ClientLevel level,CallbackInfo ci){
        partygames$maskLevel=level;
    }
    @Inject(method="getBlockState(III)Lnet/minecraft/world/level/block/state/BlockState;",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private void partygames$hideState(int x,int y,int z,CallbackInfoReturnable<BlockState> cir){
        ClientLevel level=partygames$maskLevel;
        if(level==null)return;
        if(!partygames$reported){
            partygames$reported=true;
            PartyNightShowHideArea.sodiumHookReady(level);
        }
        if(PartyNightShowHideArea.hidden(level,x,y,z))cir.setReturnValue(Blocks.AIR.defaultBlockState());
    }
    @Inject(method="getBlockEntity(III)Lnet/minecraft/world/level/block/entity/BlockEntity;",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private void partygames$hideBlockEntity(int x,int y,int z,CallbackInfoReturnable<BlockEntity> cir){
        ClientLevel level=partygames$maskLevel;
        if(level!=null&&PartyNightShowHideArea.hidden(level,x,y,z))cir.setReturnValue(null);
    }
}
