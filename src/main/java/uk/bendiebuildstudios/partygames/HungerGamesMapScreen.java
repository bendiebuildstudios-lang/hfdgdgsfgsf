package uk.bendiebuildstudios.partygames;

/** Legacy entrance: both aliases and menu use the unified lobby, never a map picker. */
public final class HungerGamesMapScreen {
    private HungerGamesMapScreen(){}
    public static void open(){PartyMinigameMapScreen.openPlay(PartyMinigameState.Game.HUNGER_GAMES);}
    static void openPractice(){open();}
}
