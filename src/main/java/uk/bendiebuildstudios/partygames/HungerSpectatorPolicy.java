package uk.bendiebuildstudios.partygames;

/** Pure policy for client-only HG spectator presentation and server-authorized flight. */
final class HungerSpectatorPolicy {
    private HungerSpectatorPolicy(){}
    static boolean eliminated(boolean alive,boolean knocked){return !alive&&!knocked;}
    static boolean showGhost(boolean viewerEliminated,boolean targetAlive,boolean targetKnocked,boolean self,boolean virtualBot){
        return viewerEliminated&&eliminated(targetAlive,targetKnocked)&&!self&&!virtualBot;
    }
    static boolean suppressFlight(boolean minigameActive,boolean otherActive,boolean spectator,boolean mayfly,boolean fueledJetpack){
        return (otherActive||minigameActive&&!(spectator&&mayfly))&&!(fueledJetpack&&mayfly);
    }
}
