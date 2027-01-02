package uk.bendiebuildstudios.partygames.mixin;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import uk.bendiebuildstudios.partygames.PartyRhythm;
/** Only local practice consumes clicks; the equipped server instrument keeps its vanilla interactions. */
@Mixin(MouseHandler.class)
abstract class KeyboardWarriorMouseMixin {
    @Inject(method="onButton(JLnet/minecraft/client/input/MouseButtonInfo;I)V",at=@At("HEAD"),cancellable=true,require=0)
    private void partyGames$rhythmMouse(long window,MouseButtonInfo info,int action,CallbackInfo ci){
        if(PartyRhythm.interceptMouse(info.button(),action))ci.cancel();
    }
    @Inject(method="onPress(JIII)V",at=@At("HEAD"),cancellable=true,require=0)
    private void partyGames$rhythmMouseLegacy(long window,int button,int action,int mods,CallbackInfo ci){
        if(PartyRhythm.interceptMouse(button,action))ci.cancel();
    }
}
