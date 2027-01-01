package uk.bendiebuildstudios.partygames;

public final class HungerSpectatorSmoke {
    private static void check(boolean value,String description){if(!value)throw new AssertionError(description);}
    public static void main(String[] args){
        check(!HungerSpectatorPolicy.eliminated(true,false),"living player not eliminated");
        check(!HungerSpectatorPolicy.eliminated(true,true),"knocked teammate can revive");
        check(!HungerSpectatorPolicy.eliminated(false,true),"knocked marker cannot grant spectator status");
        check(HungerSpectatorPolicy.eliminated(false,false),"fully eliminated");
        check(!HungerSpectatorPolicy.showGhost(false,false,false,false,false),"alive and knocked viewers cannot see ghosts");
        check(HungerSpectatorPolicy.showGhost(true,false,false,false,false),"eliminated viewer sees another eliminated real participant");
        check(!HungerSpectatorPolicy.showGhost(true,true,false,false,false),"normal alive players are not ghost proxies");
        check(!HungerSpectatorPolicy.showGhost(true,true,true,false,false),"downed players use normal revive proxy");
        check(!HungerSpectatorPolicy.showGhost(true,false,false,true,false),"no self ghost");
        check(!HungerSpectatorPolicy.showGhost(true,false,false,false,true),"no fake ghosts from eliminated practice bots");
        check(!HungerSpectatorPolicy.suppressFlight(true,false,true,true,false),"eliminated can use existing server permission");
        check(HungerSpectatorPolicy.suppressFlight(true,false,true,false,false),"unpermitted flight not enabled");
        check(HungerSpectatorPolicy.suppressFlight(true,false,true,false,true),"stale jetpack cannot bypass server permission");
        check(HungerSpectatorPolicy.suppressFlight(true,false,false,true,false),"alive and knocked remain grounded");
        check(!HungerSpectatorPolicy.suppressFlight(true,false,false,true,true),"authorized fueled jetpack preserved");
        check(HungerSpectatorPolicy.suppressFlight(false,true,true,true,false),"other game restrictions preserved");
        check(!HungerSpectatorPolicy.suppressFlight(false,false,false,false,false),"outside round no guard");
        System.out.println("PASS: HG spectator matrix, ghost visibility and permission-preserving flight");
    }
}
