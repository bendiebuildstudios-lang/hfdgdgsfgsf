package uk.bendiebuildstudios.partygames;
public final class AmongRoundRulesSmoke {
    public static void main(String[] args){
        if(AmongRoundRules.impostorsWin(0,1,false)||AmongRoundRules.impostorsWin(1,2,false)||!AmongRoundRules.impostorsWin(1,1,false)||!AmongRoundRules.impostorsWin(2,1,false)||AmongRoundRules.impostorsWin(1,1,true)||!AmongRoundRules.impostorsWin(1,0,true))throw new AssertionError("Living parity and practice rules");
        if(AmongRoundRules.FAKE_TASK_TICKS!=60||AmongRoundRules.REQUEST_TICK>=AmongRoundRules.ACCEPT_TICK||AmongRoundRules.ACCEPT_TICK>=AmongRoundRules.TRAVEL_SLOT||AmongRoundRules.ACCEPT_TICK-AmongRoundRules.REQUEST_TICK<20)throw new AssertionError("Three-second fake tasks and staggered teleport commands");
        System.out.println("PASS: Among Us parity and meeting schedule");
    }
}
