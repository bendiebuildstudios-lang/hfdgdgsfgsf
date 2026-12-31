package uk.bendiebuildstudios.partygames.mixin;

import java.util.ArrayList;
import java.util.Collection;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import uk.bendiebuildstudios.partygames.PartyMinigameState;

/**
 * Vanilla BlindnessFogEnvironment queries hasEffect/getEffect. Overlay a real
 * MobEffectInstance only in the local client's queries, never mutate the server
 * status-effect map. Existing genuine effects are always returned unchanged.
 */
@Mixin(LivingEntity.class)
public abstract class AmongUsBlindnessMixin {
    @Unique private boolean partyGames$localCrewBlindness(){
        return (Object)this==Minecraft.getInstance().player&&PartyMinigameState.localLightsBlindness();
    }
    @Unique private static MobEffectInstance partyGames$blindness(){
        return new MobEffectInstance(MobEffects.BLINDNESS,-1,0,false,false,true);
    }
    @Inject(method="hasEffect(Lnet/minecraft/core/Holder;)Z",at=@At("RETURN"),cancellable=true)
    private void partyGames$hasBlindness(Holder<MobEffect> effect,CallbackInfoReturnable<Boolean> cir){
        if(!cir.getReturnValue()&&MobEffects.BLINDNESS.equals(effect)&&partyGames$localCrewBlindness())
            cir.setReturnValue(true);
    }
    @Inject(method="getEffect(Lnet/minecraft/core/Holder;)Lnet/minecraft/world/effect/MobEffectInstance;",at=@At("RETURN"),cancellable=true)
    private void partyGames$getBlindness(Holder<MobEffect> effect,CallbackInfoReturnable<MobEffectInstance> cir){
        if(cir.getReturnValue()==null&&MobEffects.BLINDNESS.equals(effect)&&partyGames$localCrewBlindness())
            cir.setReturnValue(partyGames$blindness());
    }
    @Inject(method="getActiveEffects()Ljava/util/Collection;",at=@At("RETURN"),cancellable=true)
    private void partyGames$blindnessIcon(CallbackInfoReturnable<Collection<MobEffectInstance>> cir){
        if(!partyGames$localCrewBlindness())return;
        var original=cir.getReturnValue();
        for(var instance:original)if(MobEffects.BLINDNESS.equals(instance.getEffect()))return;
        var effects=new ArrayList<>(original);
        effects.add(partyGames$blindness());
        cir.setReturnValue(effects);
    }
}
