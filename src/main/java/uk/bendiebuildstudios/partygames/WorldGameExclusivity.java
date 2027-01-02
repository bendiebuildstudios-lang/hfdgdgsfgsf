package uk.bendiebuildstudios.partygames;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** A world round owns input and HUD focus. Other sessions leave without disconnecting the shared party. */
final class WorldGameExclusivity {
    private WorldGameExclusivity(){}
    static boolean main(){return PartyMinigameState.active()&&PartyMinigameState.game()!=PartyMinigameState.Game.ROCK_PAPER_SCISSORS;}
    static boolean otherWorld(){return MemoryBuilders.active()||BuildGuess.active()||BuildBattle.active()||PartyRhythmRide.active()||PartyToyMania.active()||PartyFloorLava.active();}
    static boolean active(){return main()||otherWorld();}
    static String sheet(){return main()?"minigame":MemoryBuilders.active()?"memorybuilders":BuildGuess.active()?"buildguess":BuildBattle.active()?"buildbattle":PartyRhythmRide.active()?"ride":PartyToyMania.active()?"toymania":PartyFloorLava.active()?"lava":"";}
    static void notice(){
        var p=Minecraft.getInstance().player;
        if(p!=null)p.sendSystemMessage(Component.literal("§cLeave your current world minigame before playing another game."));
    }
    static boolean allowOther(){if(!active())return true;notice();return false;}
    static boolean blocksEvent(String event){
        if(!active())return false;
        return switch(event){
            case "image_vote_start","tutorial_start","minigame_map_vote_start","quick_duel_view","quick_duel_action",
                "checkers_snapshot","checkers_action","memory_four_event","bingo_card_table","drawing_view","drawing_action",
                "hangman_snapshot","hangman_action","family_cards_view","family_cards_action","rhythm_event"->true;
            case "memory_snapshot","memory_action"->!sheet().equals("memorybuilders");
            case "build_guess_snapshot","build_guess_action","build_guess_prompt"->!sheet().equals("buildguess");
            case "build_battle_snapshot","build_battle_action"->!sheet().equals("buildbattle");
            case "ride_event"->!sheet().equals("ride");
            case "lava_event"->!sheet().equals("lava");
            default->false;
        };
    }
    static void tick(){
        if(!active())return;
        if(main()){
            if(MemoryBuilders.active())MemoryBuilders.stop();
            if(BuildGuess.active())BuildGuess.stop();
            if(BuildBattle.active())BuildBattle.stop();
            if(PartyRhythmRide.active())PartyRhythmRide.stop(true);
            if(PartyToyMania.active())PartyToyMania.stop();
        }else if((MemoryBuilders.active()||BuildGuess.active()||BuildBattle.active())&&PartyRhythmRide.active())PartyRhythmRide.stop(true);
        if((MemoryBuilders.active()||BuildGuess.active()||BuildBattle.active()||PartyRhythmRide.active())&&PartyToyMania.active())PartyToyMania.stop();
        if((main()||MemoryBuilders.active()||BuildGuess.active()||BuildBattle.active()||PartyRhythmRide.active()||PartyToyMania.active())&&PartyFloorLava.active())PartyFloorLava.stop();
        if(QuickDuelState.hasMatch())QuickDuelState.stop();
        if(PartyCheckersState.hasMatch())PartyCheckersState.stop();
        if(PartyMemoryFour.active())PartyMemoryFour.leaveForWorld();
        if(PartyNpat.hasSession())PartyNpat.stop();
        if(PartyDrawingGames.hasSession())PartyDrawingGames.end();
        if(PartyGuessWho.hasMatch())PartyGuessWho.stop();
        if(PartyHangman.hasMatch())PartyHangman.stop();
        if(PartyFamilyCards.active())PartyFamilyCards.stop();
        if(PartyRhythm.active())PartyRhythm.stop(true);
        PartyGamesGameState.leaveForWorld();
        if(PartyBingoPopout.enabled())PartyBingoPopout.toggle();
        if(QuickDuelPopout.enabled())QuickDuelPopout.disableForFull();
        if(PartyFamilyCardPopout.enabled())PartyFamilyCardPopout.disableForFull();
    }
}
