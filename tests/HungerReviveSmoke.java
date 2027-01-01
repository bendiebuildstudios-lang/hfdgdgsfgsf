package uk.bendiebuildstudios.partygames;
final class HungerReviveSmoke {
    private static void check(boolean v,String message){if(!v)throw new AssertionError(message);}
    public static void main(String[] args){
        var KO=HungerReviveRules.Lethal.KNOCK;var OUT=HungerReviveRules.Lethal.ELIMINATE;
        check(HungerReviveRules.lethal(true,true)==KO,"duo with standing mate is knocked");
        check(HungerReviveRules.lethal(false,true)==OUT,"solo lethal stays elimination");
        check(HungerReviveRules.lethal(true,false)==OUT,"singleton or both down eliminates");
        check(!HungerReviveRules.standing(true,true,0)&&HungerReviveRules.standing(true,false,6),"knocked alive cannot act");
        check(HungerReviveRules.canRevive(true,true,true,true,9,true),"nearby standing mate can revive");
        check(!HungerReviveRules.canRevive(false,true,true,true,9,true),"enemy cannot revive");
        check(!HungerReviveRules.canRevive(true,false,true,true,9,true),"knocked rescuer cannot revive");
        check(!HungerReviveRules.canRevive(true,true,true,true,13,true),"outside revive range");
        check(!HungerReviveRules.canRevive(true,true,true,true,9,false),"wall blocks revive");
        int bleed=HungerReviveRules.BLEED_TICKS,progress=0,lease=HungerReviveRules.LEASE_TICKS;boolean done=false;
        for(int i=0;i<HungerReviveRules.REVIVE_TICKS;i++){
            if(i%6==0)lease=HungerReviveRules.LEASE_TICKS;
            var s=HungerReviveRules.tick(bleed,progress,lease,true,true);
            bleed=s.bleed();progress=s.progress();lease=s.lease();done=s.revived();
            check(!s.eliminated()&&done==(i+1==HungerReviveRules.REVIVE_TICKS),"exact 3-second held revival");
        }
        check(bleed==HungerReviveRules.BLEED_TICKS,"valid revive pauses bleedout");
        var paused=HungerReviveRules.tick(40,27,0,true,true);
        check(paused.progress()==0&&paused.bleed()==39,"released hold resets progress");
        check(HungerReviveRules.tick(500,20,12,true,false).eliminated(),"both down immediately wipes downed partner");
        check(HungerReviveRules.tick(1,0,0,false,true).eliminated(),"bleedout expires");
        check(HungerReviveRules.bleedAfterHit(600,5)==450&&HungerReviveRules.bleedAfterHit(10,Integer.MAX_VALUE)==0,"extra virtual hits reduce bleedout safely");
        System.out.println("Hunger duo knockout, revive lease, team wipe, solo elimination and bleedout smoke passed");
    }
}
