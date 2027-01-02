package uk.bendiebuildstudios.partygames;

import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundSource;

/**
 * Temporary runtime-only MUSIC volume override. Never modifies Options,
 * OptionInstance, saved sound settings, or the engine's source gain.
 */
public final class RideMusicMute {
    private static volatile boolean muted;
    private static boolean refreshPending;
    private RideMusicMute(){}

    /** Called by the sound-engine volume mixin, potentially off the client thread. */
    public static boolean muted(){return muted;}

    /** Client thread only. Reapply the existing category volume whenever the lease changes. */
    static void sync(){
        boolean next=PartyRhythmRide.muteDefaultMusic();
        if(next!=muted){muted=next;refreshPending=true;}
        if(!refreshPending)return;
        try{
            var manager=Minecraft.getInstance().getSoundManager();
            if(manager==null)return;
            // 26.2 refreshCategoryVolume recalculates every active channel in this category
            // through SoundEngine.calculateVolume, preserving original option and source gain.
            manager.refreshCategoryVolume(SoundSource.MUSIC);
            refreshPending=false;
        }catch(RuntimeException ignored){/* Retry on next client tick; never touch saved settings. */}
    }
}