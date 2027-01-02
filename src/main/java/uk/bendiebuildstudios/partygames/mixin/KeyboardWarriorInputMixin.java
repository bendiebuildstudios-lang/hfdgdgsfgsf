package uk.bendiebuildstudios.partygames.mixin;

import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import uk.bendiebuildstudios.partygames.PartyRhythm;

/** Listen to actual key transitions, not just the last sampled state of a game frame. */
@Mixin(KeyboardHandler.class)
abstract class KeyboardWarriorInputMixin {
    @Inject(method="keyPress(JILnet/minecraft/client/input/KeyEvent;)V",at=@At("HEAD"),cancellable=true,require=0)
    private void partyGames$rhythmInput(long window,int action,KeyEvent event,CallbackInfo ci){
        if(PartyRhythm.interceptKey(event.key(),action))ci.cancel();
    }
    // Keep the previous keyboard-handler signature available; polling remains a fallback.
    @Inject(method="keyPress(JIIII)V",at=@At("HEAD"),cancellable=true,require=0)
    private void partyGames$rhythmInputLegacy(long window,int key,int scanCode,int action,int modifiers,CallbackInfo ci){
        if(PartyRhythm.interceptKey(key,action))ci.cancel();
    }
}
