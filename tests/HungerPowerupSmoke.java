import uk.bendiebuildstudios.partygames.HungerPowerupTimers;
public final class HungerPowerupSmoke {
    public static void main(String[] args){
        var p=new HungerPowerupTimers();p.big(600,1);
        int shield=0;for(int i=0;i<20;i++)shield=p.tick(shield,true,true);
        if(shield!=1||p.scale()!=.75f||p.ticks()!=580)throw new AssertionError("big effect first passive shield pulse");
        for(int i=0;i<580;i++)shield=p.tick(shield,true,true);
        if(shield!=20||p.scale()!=1f||p.ticks()!=0)throw new AssertionError("shield capped and big expires");
        p.big(300,1);p.mini();p.jetpack(20);
        if(p.scale()!=.5f||p.miniTicks()!=400||p.jetpackTicks()!=20)throw new AssertionError("mini/jetpack state");
        for(int i=0;i<20;i++)shield=p.tick(shield,true,true);
        if(p.jetpackTicks()!=0||p.miniTicks()!=380)throw new AssertionError("fuel expiration independent");
        for(int i=0;i<380;i++)p.tick(shield,true,true);
        if(p.scale()!=1f||p.miniTicks()!=0)throw new AssertionError("mini expiry");
        p.load(HungerPowerupTimers.BIG,30,3,19,40);
        if(p.tick(1,true,false)!=1)throw new AssertionError("guest shield not authoritative");
        p.tick(1,false,true);
        if(p.scale()!=1f||p.jetpackTicks()!=0)throw new AssertionError("eliminated clears effects");
        p.load(HungerPowerupTimers.MINI,Integer.MAX_VALUE,20,90,999999);
        if(p.miniTicks()!=400||p.shieldPerSecond()!=0||p.jetpackTicks()!=HungerPowerupTimers.JETPACK_TICKS)throw new AssertionError("snapshot clamps");
        System.out.println("HungerPowerupSmoke passed");
    }
}
