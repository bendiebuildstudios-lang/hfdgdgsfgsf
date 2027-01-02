package uk.bendiebuildstudios.partygames.mixin;

import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import uk.bendiebuildstudios.partygames.RideEscapeMenu;

/** Minecraft 26.2 keyboard callback; other keys/screens continue through vanilla. */
@Mixin(KeyboardHandler.class)
abstract class RideEscapeMenuMixin {
    @Inject(method="keyPress(JILnet/minecraft/client/input/KeyEvent;)V",at=@At("HEAD"),cancellable=true)
    private void partyGames$rideEscape(long window,int action,KeyEvent event,CallbackInfo ci){
        if(RideEscapeMenu.intercept(window,action,event.key()))ci.cancel();
    }
}
