package uk.bendiebuildstudios.partygames.mixin;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import uk.bendiebuildstudios.partygames.PartyCharactersTracker;

@Mixin(EntityRenderer.class)
public abstract class PlayerOutlineMixin {
    @Inject(method="createRenderState(Lnet/minecraft/world/entity/Entity;F)Lnet/minecraft/client/renderer/entity/state/EntityRenderState;",at=@At("RETURN"))
    private void partyGames$colourGlow(Entity entity,float partialTicks,CallbackInfoReturnable<EntityRenderState> cir) {
        uk.bendiebuildstudios.partygames.PartyPetHats.extract(entity,cir.getReturnValue());
        if(entity instanceof Player player && PartyCharactersTracker.isTracked(player)){
            EntityRenderState state=cir.getReturnValue();
            state.outlineColor=0xFF55FF55;
            if(state.nameTag!=null)state.nameTag=Component.literal(state.nameTag.getString()).withColor(0x55FF55);
        }
    }
}
