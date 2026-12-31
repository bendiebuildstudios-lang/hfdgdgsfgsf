package uk.bendiebuildstudios.partygames.mixin;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Invoke the same vanilla handlers as a normal left/right mouse press. */
@Mixin(Minecraft.class)
public interface KeyboardHeroClickInvoker {
    @Invoker("startAttack") boolean partyGames$keyboardLeft();
    @Invoker("startUseItem") void partyGames$keyboardRight();
}
