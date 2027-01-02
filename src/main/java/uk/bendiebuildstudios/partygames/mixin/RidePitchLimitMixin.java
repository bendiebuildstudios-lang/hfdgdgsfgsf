package uk.bendiebuildstudios.partygames.mixin;

import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import uk.bendiebuildstudios.partygames.RidePitchLimit;

/** Clamp immediately after vanilla applies local mouse look, before rendering or hit-testing. */
@Mixin(Entity.class)
abstract class RidePitchLimitMixin {
    @Inject(method="turn(DD)V",at=@At("TAIL"))
    private void partyGames$ridePitch(double yaw,double pitch,CallbackInfo ci){
        RidePitchLimit.apply((Entity)(Object)this);
    }
}
