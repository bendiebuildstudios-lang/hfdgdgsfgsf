package uk.bendiebuildstudios.partygames.mixin;

import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import uk.bendiebuildstudios.partygames.PartyRecentChatOverlay;

/** Observe text at the chat component, including Fabric's local command feedback.
 * 26.x routes delivery through addMessage and client/server/player wrappers; the
 * Component is the first argument. No cancellation or modification. */
@Mixin(ChatComponent.class)
public abstract class RecentPartyChatCaptureMixin {
    @ModifyVariable(method={"addMessage","addClientSystemMessage","addServerSystemMessage","addPlayerMessage"},at=@At("HEAD"),argsOnly=true,ordinal=0,require=0)
    private Component partyGames$rememberDeliveredChat(Component message){
        PartyRecentChatOverlay.capture(message);
        return message;
    }
}
