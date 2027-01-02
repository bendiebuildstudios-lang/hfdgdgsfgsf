package uk.bendiebuildstudios.partygames;

/** Host-owned timed effects; Minecraft-independent so tick and reset behaviour can be tested. */
public final class HungerPowerupTimers {
    public static final int REGULAR=0, BIG=1, MINI=2;
    public static final int MINI_TICKS=400, MAX_TICKS=2400, JETPACK_TICKS=200;
    private int mode,ticks,shieldPerSecond,shieldClock,jetpackTicks,jetpackGeneration;

    public int mode(){return mode;}
    public int ticks(){return ticks;}
    public int shieldPerSecond(){return shieldPerSecond;}
    public int shieldClock(){return shieldClock;}
    public int jetpackTicks(){return jetpackTicks;}
    public int jetpackGeneration(){return jetpackGeneration;}
    public int miniTicks(){return mode==MINI?ticks:0;}
    public float scale(){return mode==BIG?.75f:mode==MINI?.5f:1f;}
    public void big(int duration,int gain){mode=BIG;ticks=clamp(duration,1,MAX_TICKS);shieldPerSecond=clamp(gain,0,20);shieldClock=0;}
    public void mini(){mode=MINI;ticks=MINI_TICKS;shieldClock=0;shieldPerSecond=0;}
    public void jetpack(int duration){jetpackTicks=clamp(duration,1,JETPACK_TICKS);if(jetpackGeneration<Integer.MAX_VALUE)jetpackGeneration++;}
    public void stopJetpack(){jetpackTicks=0;}
    /** A same-generation snapshot can correct fuel downward, never refill a
     * locally predicted meter. Only an actual subsequent use increments generation. */
    public void reconcileJetpack(int generation,HungerPowerupTimers previous){
        jetpackGeneration=Math.max(0,generation);
        if(previous!=null&&generation>0&&generation==previous.jetpackGeneration)jetpackTicks=Math.min(jetpackTicks,previous.jetpackTicks);
    }
    public void clear(){clearSize();stopJetpack();}
    private void clearSize(){mode=REGULAR;ticks=0;shieldClock=0;shieldPerSecond=0;}
    /** Legacy call counts an unknown/airborne tick conservatively. */
    public int tick(int shield,boolean alive,boolean authority){return tick(shield,alive,authority,true);}
    public int tick(int shield,boolean alive,boolean authority,boolean airborneFlight){
        if(!alive){clear();return shield;}
        if(mode!=REGULAR&&ticks>0){
            if(mode==BIG&&++shieldClock>=20){
                shieldClock=0;if(authority)shield=Math.min(20,shield+shieldPerSecond);
            }
            if(--ticks==0)clearSize();
        }
        if(jetpackTicks>0&&airborneFlight)jetpackTicks--;
        return shield;
    }
    public void load(int mode,int ticks,int gain,int clock,int jetpackTicks){
        this.mode=mode==BIG||mode==MINI?mode:REGULAR;
        this.ticks=clamp(ticks,0,mode==MINI?MINI_TICKS:MAX_TICKS);
        this.shieldPerSecond=mode==BIG?clamp(gain,0,20):0;
        this.shieldClock=mode==BIG?clamp(clock,0,19):0;
        this.jetpackTicks=clamp(jetpackTicks,0,JETPACK_TICKS);
        if(this.ticks==0||this.mode==REGULAR)clearSize();
    }
    private static int clamp(int n,int min,int max){return Math.max(min,Math.min(max,n));}
}
