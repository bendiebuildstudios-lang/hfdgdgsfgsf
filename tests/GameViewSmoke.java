package uk.bendiebuildstudios.partygames;
public final class GameViewSmoke {
    private static void check(boolean value,String reason){if(!value)throw new AssertionError(reason);}
    public static void main(String[] args){
        var fov=new GameFovLease();
        check(fov.acquire("hunger",74)==90,"use game FOV");
        check(fov.acquire("ride",90)==67,"new owner does not overwrite baseline");
        check(fov.release("hunger").isEmpty(),"one game cannot restore over another");
        check(fov.release("ride").orElse(-1)==74,"last release restores exact starting FOV");
        check(fov.release("ride").isEmpty(),"duplicate stops cannot overwrite FOV");
        check(fov.acquire("toy",105)==90&&fov.release("toy").orElse(-1)==105,"new session captures latest FOV");
        check(fov.acquire("hunger",81)==90&&fov.acquire("ride",90)==67,"ride uses 67 only");
        check(fov.release("ride").orElse(-1)==90,"remaining owner restores own FOV");
        check(fov.release("hunger").orElse(-1)==81,"original FOV restored");
        double original=.22;
        check(Math.abs(original*(1+GameMovementPolicy.hungerMultiplier(original,false))-.1)<1e-8,"neutral local game speed");
        check(Math.abs(original*(1+GameMovementPolicy.hungerMultiplier(original,true))-.5)<1e-8,"mini mushroom local boost");
        check(GameMovementPolicy.hungerMultiplier(0,true)==0,"don't move invalid immobilized player");
        System.out.println("PASS: shared FOV lease and baseline-preserving movement");
    }
}
