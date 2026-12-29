package uk.bendiebuildstudios.partygames.mixin;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import uk.bendiebuildstudios.partygames.PartyCharactersTracker;

@Mixin(Minecraft.class)
public abstract class MinecraftGlowMixin {
    @Inject(method="shouldEntityAppearGlowing",at=@At("HEAD"),cancellable=true)
    private void partyGames$nativeGlow(Entity entity,CallbackInfoReturnable<Boolean> cir) {
        if(entity instanceof Player player && PartyCharactersTracker.isTracked(player))cir.setReturnValue(true);
    }
}
