package uk.bendiebuildstudios.partygames.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import uk.bendiebuildstudios.partygames.BuildBattle;

/** Filter requested self-motion before vanilla collision and packet handling.
 * Never replace move(), manipulate a real box, write a position or grant flight.
 */
@Mixin(Entity.class)
abstract class BuildBattleMovementMixin {
    @ModifyVariable(method="move(Lnet/minecraft/world/entity/MoverType;Lnet/minecraft/world/phys/Vec3;)V",at=@At("HEAD"),argsOnly=true,ordinal=0,require=0)
    private Vec3 partyGames$clipBuildBattleMovement(Vec3 movement,MoverType type,Vec3 original){
        if(type==MoverType.SELF&&(Object)this instanceof LocalPlayer player&&BuildBattle.controlsActive())
            return BuildBattle.clipMovement(player,movement);
        return movement;
    }
}
