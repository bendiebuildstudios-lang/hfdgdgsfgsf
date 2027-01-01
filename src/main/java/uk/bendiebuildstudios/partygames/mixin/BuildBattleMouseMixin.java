package uk.bendiebuildstudios.partygames.mixin;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import uk.bendiebuildstudios.partygames.BuildBattle;

@Mixin(MouseHandler.class)
abstract class BuildBattleMouseMixin {
    @Inject(method="onScroll(JDD)V",at=@At("HEAD"),cancellable=true,require=0)
    private void partyGames$virtualBuildScroll(long window,double x,double y,CallbackInfo ci){if(BuildBattle.interceptScroll(y))ci.cancel();}
}
