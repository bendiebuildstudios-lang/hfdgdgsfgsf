package uk.bendiebuildstudios.partygames.mixin;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundDamageEventPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import uk.bendiebuildstudios.partygames.PartyMinigameState;
@Mixin(ClientPacketListener.class)
public class PotatoDamageMixin {
    @Inject(method="handleDamageEvent",at=@At("RETURN"))
    private void partyGames$observedHit(ClientboundDamageEventPacket packet,CallbackInfo ci){
        var world=Minecraft.getInstance().level;if(world==null)return;
        var source=packet.getSource(world);
        PartyMinigameState.confirmedPotatoHit(source.getEntity(),source.getDirectEntity(),world.getEntity(packet.entityId()));
    }
}
