package uk.bendiebuildstudios.partygames;
import net.minecraft.client.Minecraft;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.network.chat.Component;
/** Leave the current game(s), retaining the shared party and all editor data. */
final class PartyGameLeave {
    private PartyGameLeave(){}
    static boolean anyGame(){
        return PartyMinigameState.active()||MemoryBuilders.active()||BuildGuess.active()||BuildBattle.active()||PartyRhythmRide.active()||PartyToyMania.active()||PartyFloorLava.active()||
            PartyRhythm.active()||PartyGamesGameState.active||PartyCheckersState.active()||QuickDuelState.active()||
            PartyMemoryFour.active()||PartyNpat.active()||PartyDrawingGames.active()||PartyGuessWho.active()||PartyHangman.active()||PartyFamilyCards.active();
    }
    static int hostOnly(FabricClientCommandSource source){source.sendFeedback(Component.literal("§cOnly the host can end the game. Use /leavegame to leave it yourself."));return 0;}
    static int leave(FabricClientCommandSource source){
        boolean changed=anyGame()||QuickDuelState.hasMatch()||PartyCheckersState.hasMatch()||PartyGuessWho.hasMatch()||PartyHangman.hasMatch()||PartyDrawingGames.hasSession()||PartyNpat.hasSession()||PartyMinigameState.resultVisible();
        if(PartyMinigameState.active())PartyMinigameState.leaveGame();
        PartyMinigameState.dismissResult();
        if(MemoryBuilders.active())MemoryBuilders.stop();
        if(BuildGuess.active())BuildGuess.stop();
        if(BuildBattle.active())BuildBattle.stop();
        if(PartyRhythmRide.active())PartyRhythmRide.stop(true);
        if(PartyToyMania.active())PartyToyMania.stop();
        if(PartyFloorLava.active())PartyFloorLava.stop();
        if(PartyRhythm.active())PartyRhythm.stop(true);
        if(PartyCheckersState.hasMatch())PartyCheckersState.stop();
        if(QuickDuelState.hasMatch())QuickDuelState.stop();
        if(PartyMemoryFour.active())PartyMemoryFour.leaveForWorld();
        if(PartyNpat.hasSession())PartyNpat.stop();
        if(PartyDrawingGames.hasSession())PartyDrawingGames.end();
        if(PartyGuessWho.hasMatch())PartyGuessWho.stop();
        if(PartyHangman.hasMatch())PartyHangman.stop();
        if(PartyFamilyCards.active())PartyFamilyCards.stop();
        PartyGamesGameState.leaveForWorld();
        if(PartyBingoPopout.enabled())PartyBingoPopout.toggle();
        var c=Minecraft.getInstance();c.gui.setScreen(null);
        source.sendFeedback(Component.literal(changed?"§aLeft the current minigame. Your party membership is unchanged.":"§eNo minigame was active."));
        return 1;
    }
}
