package uk.bendiebuildstudios.partygames;

import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** Keep the modded Hunger Games view and server-provided /speed setting consistent.
 * The server remains authoritative over whether its ordinary command is available.
 */
final class HungerMovementLock {
    private static Object connection,level;
    private static Integer previousFov;
    private static int appliedSpeed;
    private static boolean sending;
    private HungerMovementLock(){}
    private static boolean active(Minecraft c){
        return c.player!=null&&c.level!=null&&PartyMinigameState.active()&&PartyMinigameState.game()==PartyMinigameState.Game.HUNGER_GAMES;
    }
    static boolean blocks(String command){
        if(sending||!active(Minecraft.getInstance())||command==null)return false;
        String verb=command.strip().toLowerCase(Locale.ROOT);
        if(verb.startsWith("/"))verb=verb.substring(1);
        verb=verb.split("\\s+",2)[0];
        int namespace=verb.lastIndexOf(':');if(namespace>=0)verb=verb.substring(namespace+1);
        if(!java.util.Set.of("speed","walkspeed","flyspeed","wspeed","fspeed").contains(verb))return false;
        var c=Minecraft.getInstance();if(c.player!=null)c.player.sendSystemMessage(Component.literal("§cMovement speed is controlled by Hunger Games until the round ends."));
        return true;
    }
    private static void speed(Minecraft c,int value){
        if(c.player==null||c.player.connection==null||c.getCurrentServer()==null)return;
        sending=true;
        try{c.player.connection.sendCommand("speed "+value);}
        finally{sending=false;}
    }
    static void tick(Minecraft c){
        if(!active(c)){
            if(previousFov!=null){
                c.options.fov().set(previousFov);
                if(appliedSpeed!=1&&c.player!=null&&c.player.connection==connection&&c.level==level)speed(c,1);
                previousFov=null;connection=null;level=null;appliedSpeed=0;
            }
            return;
        }
        if(previousFov==null||c.player.connection!=connection||c.level!=level){
            if(previousFov!=null)c.options.fov().set(previousFov);
            previousFov=c.options.fov().get();connection=c.player.connection;level=c.level;appliedSpeed=0;
        }
        if(c.options.fov().get()!=90)c.options.fov().set(90);
        int desired=PartyMinigameState.hungerMiniTicks()>0?5:1;
        if(desired!=appliedSpeed){speed(c,desired);appliedSpeed=desired;}
    }
}
