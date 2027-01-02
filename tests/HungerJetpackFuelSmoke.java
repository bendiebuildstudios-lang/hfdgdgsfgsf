package uk.bendiebuildstudios.partygames;
public final class HungerJetpackFuelSmoke {
    static void check(boolean v,String message){if(!v)throw new AssertionError(message);}
    public static void main(String[] args){
        HungerPowerupTimers timer=new HungerPowerupTimers();
        timer.jetpack(400);check(timer.jetpackTicks()==200,"legacy capacity capped at ten seconds");
        for(int i=0;i<80;i++)timer.tick(0,true,true,true);
        check(timer.jetpackTicks()==120,"airborne consumes exactly ticks");
        for(int i=0;i<600;i++)timer.tick(0,true,true,false);
        check(timer.jetpackTicks()==120,"landing/nonflight conserves fuel");
        for(int i=0;i<119;i++)timer.tick(0,true,true,true);
        check(timer.jetpackTicks()==1,"resume uses same fuel");
        timer.tick(0,true,true,true);check(timer.jetpackTicks()==0,"fuel depleted");
        timer.jetpack(30);check(timer.jetpackTicks()==30&&timer.jetpackGeneration()==2,"short saved config respected");
        timer.tick(0,false,true,false);check(timer.jetpackTicks()==0,"death clears fuel even landed");
        timer.jetpack(2400);check(timer.jetpackTicks()==200,"long legacy capped");
        timer.big(20,2);int shield=0;
        for(int i=0;i<20;i++)shield=timer.tick(shield,true,true,false);
        check(shield==2&&timer.mode()==0&&timer.jetpackTicks()==200,"size and shield unaffected");
        HungerPowerupTimers snap=new HungerPowerupTimers();
        snap.load(0,0,0,0,2400);check(snap.jetpackTicks()==200,"legacy snapshot capped");
        timer.tick(0,true,false,true);snap.reconcileJetpack(timer.jetpackGeneration(),timer);
        check(snap.jetpackTicks()==199,"same activation snapshot cannot refill predicted fuel");
        snap.load(0,0,0,0,200);snap.reconcileJetpack(timer.jetpackGeneration()+1,timer);
        check(snap.jetpackTicks()==200,"new activation refills");
        System.out.println("HungerJetpackFuelSmoke PASS");
    }
}
