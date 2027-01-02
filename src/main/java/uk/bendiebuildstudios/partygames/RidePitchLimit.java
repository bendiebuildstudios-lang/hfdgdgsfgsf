package uk.bendiebuildstudios.partygames;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;

/** Hold the rider's upward pitch inside the playable field. No settings, packets, or remote entities. */
public final class RidePitchLimit {
    private RidePitchLimit(){}
    public static void apply(Entity entity){
        var mc=Minecraft.getInstance();
        if(entity==null||entity!=mc.player||mc.level==null||mc.gui.screen()!=null)return;
        float minimum=PartyRhythmRide.maxUpwardPitch();
        if(!Float.isFinite(minimum))return;
        // Match the actual view and hit ray, including interpolated camera pitch.
        if(entity.getXRot()<minimum)entity.setXRot(minimum);
        if(entity.xRotO<minimum)entity.xRotO=minimum;
    }
}
