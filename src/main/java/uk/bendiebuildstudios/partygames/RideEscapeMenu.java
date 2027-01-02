package uk.bendiebuildstudios.partygames;

import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

/** Replace Escape only in a live ride with no other GUI; solo pauses, shared ride keeps running. */
public final class RideEscapeMenu {
    private RideEscapeMenu(){}
    public static boolean intercept(long window,int action,int key){
        if(key!=GLFW.GLFW_KEY_ESCAPE||action!=GLFW.GLFW_PRESS||window==0||window!=GLFW.glfwGetCurrentContext())return false;
        var mc=Minecraft.getInstance();
        if(mc.level==null||mc.player==null||mc.gui.screen()!=null||!PartyRhythmRide.muteDefaultMusic()||!PartyRhythmRide.controlsActive())return false;
        PartyRhythmRideScreen.openLastBrowse();
        return true;
    }
}
