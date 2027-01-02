package uk.bendiebuildstudios.partygames.mixin;

import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.sounds.SoundSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import uk.bendiebuildstudios.partygames.RideMusicMute;

/** Suppress only MUSIC at final channel-volume calculation, never UI or gameplay audio. */
@Mixin(SoundEngine.class)
public abstract class RideMusicVolumeMixin {
    @Inject(method="calculateVolume(FLnet/minecraft/sounds/SoundSource;)F",at=@At("HEAD"),cancellable=true)
    private void partygames$muteRideMusic(float volume,SoundSource source,CallbackInfoReturnable<Float> cir){
        if(source==SoundSource.MUSIC&&RideMusicMute.muted())cir.setReturnValue(0f);
    }
}