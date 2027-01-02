package uk.bendiebuildstudios.partygames.mixin;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import uk.bendiebuildstudios.partygames.PartyRhythm;
/** Backstop against held or custom-mapped interactions leaking into local practice. Live-server piano never matches this predicate. */
@Mixin(Minecraft.class)
abstract class KeyboardWarriorLocalActionsMixin {
    @Inject(method="startAttack",at=@At("HEAD"),cancellable=true)
    private void partyGames$practiceAttack(CallbackInfoReturnable<Boolean> cir){
        if(PartyRhythm.localControlsActive())cir.setReturnValue(false);
    }
    @Inject(method="continueAttack",at=@At("HEAD"),cancellable=true,require=0)
    private void partyGames$practiceHold(boolean down,CallbackInfo ci){
        if(PartyRhythm.localControlsActive())ci.cancel();
    }
    @Inject(method="startUseItem",at=@At("HEAD"),cancellable=true)
    private void partyGames$practiceUse(CallbackInfo ci){
        if(PartyRhythm.localControlsActive())ci.cancel();
    }
}
