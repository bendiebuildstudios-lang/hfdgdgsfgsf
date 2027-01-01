package uk.bendiebuildstudios.partygames.mixin;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import uk.bendiebuildstudios.partygames.BuildBattle;

@Mixin(KeyboardHandler.class)
abstract class BuildBattleKeyboardMixin {
    @Inject(method="keyPress(JILnet/minecraft/client/input/KeyEvent;)V",at=@At("HEAD"),cancellable=true,require=0)
    private void partyGames$virtualBuildKey(long window,int action,KeyEvent event,CallbackInfo ci){if(BuildBattle.interceptKey(event.key(),action))ci.cancel();}
    @Inject(method="keyPress(JIIII)V",at=@At("HEAD"),cancellable=true,require=0)
    private void partyGames$virtualBuildKeyLegacy(long window,int key,int scanCode,int action,int modifiers,CallbackInfo ci){if(BuildBattle.interceptKey(key,action))ci.cancel();}
}
