package uk.bendiebuildstudios.partygames.mixin;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import uk.bendiebuildstudios.partygames.ParadeGuestWave;

/** Native raised-arm side-to-side wave, limited to marked parade render states.
 * Does not change actual player inputs, animations or inventory. */
@Mixin(PlayerModel.class)
public abstract class ParadeGuestWaveMixin {
    @Inject(method="setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V",at=@At("TAIL"),require=0)
    private void partyGames$friendlyWave(AvatarRenderState state,CallbackInfo ci){
        var motion=ParadeGuestWave.get(state);if(motion==null)return;
        var model=(PlayerModel)(Object)this;boolean right=motion.right();var arm=right?model.rightArm:model.leftArm;var sleeve=right?model.rightSleeve:model.leftSleeve;
        float w=motion.weight(),sign=right?1f:-1f;
        arm.xRot=arm.xRot*(1-w)-2.18f*w;
        arm.yRot=arm.yRot*(1-w)+sign*.04f*w;
        arm.zRot=arm.zRot*(1-w)+sign*(.54f+.27f*motion.phase())*w;
        sleeve.xRot=arm.xRot;sleeve.yRot=arm.yRot;sleeve.zRot=arm.zRot;
    }
}
