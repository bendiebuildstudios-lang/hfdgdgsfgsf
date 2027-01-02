package uk.bendiebuildstudios.partygames;
/** Rules shared by meeting scheduling and host-owned round progression. */
final class AmongRoundRules {
    static final int FAKE_TASK_TICKS=60,TRAVEL_SLOT=70,REQUEST_TICK=8,ACCEPT_TICK=40;
    private AmongRoundRules(){}
    static boolean impostorsWin(long impostors,long livingCrew,boolean practice){
        return impostors>0&&(livingCrew==0||!practice&&impostors>=livingCrew);
    }
}
