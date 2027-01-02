package uk.bendiebuildstudios.partygames;

/** Compute only the temporary local modifier; never overwrite the server baseline. */
final class GameMovementPolicy {
    private GameMovementPolicy(){}
    static double hungerMultiplier(double original,boolean mini){
        if(!Double.isFinite(original)||original<=0)return 0;
        double target=mini?.5:.1;
        return Math.max(-.99,Math.min(16,target/original-1));
    }
}
