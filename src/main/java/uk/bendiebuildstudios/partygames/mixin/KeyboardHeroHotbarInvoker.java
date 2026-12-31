package uk.bendiebuildstudios.partygames.mixin;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Use vanilla's carried-item synchronization before playing the selected pitch. */
@Mixin(MultiPlayerGameMode.class)
public interface KeyboardHeroHotbarInvoker {
    @Invoker("ensureHasSentCarriedItem") void partyGames$syncKeyboardSlot();
}
