package uk.bendiebuildstudios.partygames.mixin;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import uk.bendiebuildstudios.partygames.PartyCharactersTracker;

@Mixin(Minecraft.class)
public abstract class MinecraftGlowMixin {
    @Inject(method="startAttack",at=@At("HEAD"),cancellable=true)
    private void partyGames$virtualAttack(CallbackInfoReturnable<Boolean> cir){
        if(uk.bendiebuildstudios.partygames.PartyMinigameState.localHungerKnocked()){cir.setReturnValue(true);return;}
        if(uk.bendiebuildstudios.partygames.PartyGuessWho.attack()||uk.bendiebuildstudios.partygames.PartyToyMania.intercept(0)||uk.bendiebuildstudios.partygames.BendieFireworkLauncher.intercept(false)||uk.bendiebuildstudios.partygames.PartyMemoryFour.interact(0)||uk.bendiebuildstudios.partygames.PartyRhythmRide.intercept(0)||uk.bendiebuildstudios.partygames.BuildBattle.input(false)||uk.bendiebuildstudios.partygames.MemoryBuilders.input(false)||uk.bendiebuildstudios.partygames.PartyMinigameState.attackHunger())cir.setReturnValue(true);
    }
    @Inject(method="startUseItem",at=@At("HEAD"),cancellable=true)
    private void partyGames$virtualItem(CallbackInfo ci){
        if(uk.bendiebuildstudios.partygames.PartyMinigameState.localHungerKnocked()){ci.cancel();return;}
        if(uk.bendiebuildstudios.partygames.PartyGuessWho.use()||uk.bendiebuildstudios.partygames.PartyToyMania.intercept(1)||uk.bendiebuildstudios.partygames.BendieFireworkLauncher.intercept(true)||uk.bendiebuildstudios.partygames.PartyMemoryFour.interact(1)||uk.bendiebuildstudios.partygames.PartyRhythmRide.intercept(1)||uk.bendiebuildstudios.partygames.BuildBattle.input(true)||uk.bendiebuildstudios.partygames.MemoryBuilders.input(true)||uk.bendiebuildstudios.partygames.PartyMinigameState.useHungerItem()||uk.bendiebuildstudios.partygames.PartyHangmanDisplay.interact()||uk.bendiebuildstudios.partygames.PartyBoardTables.interact()||uk.bendiebuildstudios.partygames.BingoCardTables.interact()||uk.bendiebuildstudios.partygames.GameLaunchers.interact()||uk.bendiebuildstudios.partygames.PartyAlbum.intercept())ci.cancel();
    }
    @Inject(method="continueAttack",at=@At("HEAD"),cancellable=true)
    private void partyGames$virtualBuildHold(boolean attacking,CallbackInfo ci){if(uk.bendiebuildstudios.partygames.PartyGuessWho.intercepting()||uk.bendiebuildstudios.partygames.PartyMinigameState.localHungerKnocked()||uk.bendiebuildstudios.partygames.PartyMinigameState.mysteryRoomActive()||uk.bendiebuildstudios.partygames.PartyToyMania.controlsActive()||uk.bendiebuildstudios.partygames.BendieFireworkLauncher.equipped()||uk.bendiebuildstudios.partygames.PartyMemoryFour.aiming()||uk.bendiebuildstudios.partygames.PartyRhythmRide.controlsActive()||uk.bendiebuildstudios.partygames.MemoryBuilders.controlsActive()||uk.bendiebuildstudios.partygames.BuildGuess.controlsActive()||uk.bendiebuildstudios.partygames.BuildBattle.controlsActive())ci.cancel();}
    @Inject(method="shouldEntityAppearGlowing",at=@At("HEAD"),cancellable=true)
    private void partyGames$nativeGlow(Entity entity,CallbackInfoReturnable<Boolean> cir) {
        if(entity instanceof Player player && (PartyCharactersTracker.isTracked(player)||uk.bendiebuildstudios.partygames.PartyMinigameState.carriesPotato(player)))cir.setReturnValue(true);
    }
}
