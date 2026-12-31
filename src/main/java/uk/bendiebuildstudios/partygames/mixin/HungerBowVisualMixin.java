package uk.bendiebuildstudios.partygames.mixin;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import uk.bendiebuildstudios.partygames.HungerBowVisual;

/** Render-only use state for the fake Hunger Games bow. */
@Mixin(LivingEntity.class)
public abstract class HungerBowVisualMixin {
    @Inject(method="isUsingItem",at=@At("HEAD"),cancellable=true,require=0)
    private void partyGames$bowUsing(CallbackInfoReturnable<Boolean> info){
        if(HungerBowVisual.get((LivingEntity)(Object)this)!=null)info.setReturnValue(true);
    }
    @Inject(method="getUsedItemHand",at=@At("HEAD"),cancellable=true,require=0)
    private void partyGames$bowHand(CallbackInfoReturnable<InteractionHand> info){
        if(HungerBowVisual.get((LivingEntity)(Object)this)!=null)info.setReturnValue(InteractionHand.MAIN_HAND);
    }
    @Inject(method="getUseItem",at=@At("HEAD"),cancellable=true,require=0)
    private void partyGames$bowStack(CallbackInfoReturnable<ItemStack> info){
        var d=HungerBowVisual.get((LivingEntity)(Object)this);if(d!=null)info.setReturnValue(d.stack());
    }
    @Inject(method="getUseItemRemainingTicks",at=@At("HEAD"),cancellable=true,require=0)
    private void partyGames$bowRemaining(CallbackInfoReturnable<Integer> info){
        var d=HungerBowVisual.get((LivingEntity)(Object)this);if(d!=null)info.setReturnValue(72000-d.ticks());
    }
    @Inject(method="getTicksUsingItem",at=@At("HEAD"),cancellable=true,require=0)
    private void partyGames$bowElapsed(CallbackInfoReturnable<Integer> info){
        var d=HungerBowVisual.get((LivingEntity)(Object)this);if(d!=null)info.setReturnValue(d.ticks());
    }
}
