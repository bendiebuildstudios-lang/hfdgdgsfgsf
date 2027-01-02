package uk.bendiebuildstudios.partygames;

import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** The game owns one transient client movement modifier, not a server /speed command.
 * Removing just our modifier leaves the player's actual server-provided speed intact.
 */
final class HungerMovementLock {
    private static final Identifier MODIFIER=Identifier.fromNamespaceAndPath("partygames","hunger_movement");
    private static AttributeInstance movement;
    private HungerMovementLock(){}
    private static boolean active(Minecraft c){
        return c.player!=null&&c.level!=null&&PartyMinigameState.active()&&PartyMinigameState.game()==PartyMinigameState.Game.HUNGER_GAMES;
    }
    static boolean blocks(String command){
        if(!active(Minecraft.getInstance())||command==null)return false;
        String verb=command.strip().toLowerCase(Locale.ROOT);
        if(verb.startsWith("/"))verb=verb.substring(1);
        verb=verb.split("\\s+",2)[0];
        int namespace=verb.lastIndexOf(':');if(namespace>=0)verb=verb.substring(namespace+1);
        if(!java.util.Set.of("speed","walkspeed","flyspeed","wspeed","fspeed").contains(verb))return false;
        var c=Minecraft.getInstance();if(c.player!=null)c.player.sendSystemMessage(Component.literal("§cMovement speed is controlled by Hunger Games until the round ends."));
        return true;
    }
    private static void clearMovement(){
        if(movement!=null){movement.removeModifier(MODIFIER);movement=null;}
    }
    static void tick(Minecraft c){
        if(!active(c)){
            clearMovement();GameViewOverrides.release("hunger",c);return;
        }
        GameViewOverrides.acquire("hunger",c);
        if(PartyMinigameState.hungerSpectating()){clearMovement();return;}
        var speed=c.player.getAttribute(Attributes.MOVEMENT_SPEED);
        if(speed!=movement){clearMovement();movement=speed;}
        if(movement==null)return;
        // A server attribute update can replace the local modifier. Recalculate against
        // the current unmodified value every tick so no old baseline is written back.
        movement.removeModifier(MODIFIER);
        double amount=GameMovementPolicy.hungerMultiplier(movement.getValue(),PartyMinigameState.hungerMiniTicks()>0);
        if(Math.abs(amount)>1e-6)movement.addTransientModifier(new AttributeModifier(MODIFIER,amount,AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }
}
