package uk.bendiebuildstudios.partygames;

import java.util.List;

/** A reveal never changes its granted reward, even if the animation is interrupted. */
public final class CrateAnimationPlan {
    public static final long DURATION_MS=3000;
    public static final int WINNING_TILE=24;
    private CrateAnimationPlan(){}
    public static boolean usesCrate(String animation){return "animation_chest".equals(animation)||"animation_open".equals(animation);}
    public static double progress(long elapsed){return Math.max(0,Math.min(1,(double)elapsed/DURATION_MS));}
    public static double rollPosition(double progress){
        double remaining=1-Math.max(0,Math.min(1,progress));
        return WINNING_TILE*(1-remaining*remaining*remaining);
    }
    public static String rollReward(List<String> pool,String winner,int tile){
        return tile==WINNING_TILE||pool.isEmpty()?winner:pool.get(Math.floorMod(tile,pool.size()));
    }
}
