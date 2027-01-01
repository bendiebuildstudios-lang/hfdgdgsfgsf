package uk.bendiebuildstudios.partygames;

/** Pure duo knockout and revival rules; only the match host commits state. */
final class HungerReviveRules {
    static final int BLEED_TICKS=600, REVIVE_TICKS=60, LEASE_TICKS=14, REVIVED_HEALTH=6;
    static final double RANGE=3.5;
    enum Lethal { KNOCK, ELIMINATE }
    record Step(int bleed,int progress,int lease,boolean revived,boolean eliminated){}
    private HungerReviveRules(){}
    static boolean standing(boolean alive,boolean knocked,int hp){return alive&&!knocked&&hp>0;}
    static Lethal lethal(boolean duo,boolean standingAlly){return duo&&standingAlly?Lethal.KNOCK:Lethal.ELIMINATE;}
    static boolean canRevive(boolean allies,boolean rescuerStanding,boolean targetAlive,boolean targetKnocked,double distanceSq,boolean clearRay){
        return allies&&rescuerStanding&&targetAlive&&targetKnocked&&Double.isFinite(distanceSq)&&distanceSq>=0&&distanceSq<=RANGE*RANGE&&clearRay;
    }
    static int bleedAfterHit(int ticks,int damage){return (int)Math.max(0,(long)ticks-Math.max(0L,(long)damage)*30);}
    static Step tick(int bleed,int progress,int lease,boolean validRescuer,boolean standingAlly){
        if(!standingAlly||bleed<=0)return new Step(0,0,0,false,true);
        if(validRescuer&&lease>0){
            int next=Math.min(REVIVE_TICKS,progress+1);
            return new Step(bleed,next,lease-1,next>=REVIVE_TICKS,false);
        }
        bleed--;
        return new Step(bleed,0,0,false,bleed<=0);
    }
}
