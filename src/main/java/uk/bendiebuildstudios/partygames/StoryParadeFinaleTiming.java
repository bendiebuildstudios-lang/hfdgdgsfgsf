package uk.bendiebuildstudios.partygames;

/** All choreography sampled from shared show elapsed time. No world changes. */
final class StoryParadeFinaleTiming {
    static final long DURATION_MS=224_000;
    static final long DRONES=8_000,TONGUE=24_000,GAUNTLET=34_000, VILLAINS=45_000,
        VENT=65_000,PRESS=74_000,RUBBLE=84_000,RIFT=96_000,ROCKETS=106_000,
        VISITORS=124_000,GROW=136_000,THROW=147_000,REWIND=152_000,SNAP=174_000,
        END_TEXT=184_000,GIANTS=204_000,GIANT_THROW=212_000,GIANT_RIFT=218_000;
    static double unit(double n){return Math.max(0,Math.min(1,n));}
    static double smooth(double n){double v=unit(n);return v*v*(3-2*v);}
    static double progress(long ms,long start,long end){return smooth((ms-start)/(double)Math.max(1,end-start));}
    static double mix(double a,double b,double f){return a+(b-a)*unit(f);}
    static boolean in(long ms,long a,long b){return ms>=a&&ms<b;}
    static double castleDamage(long ms){if(ms<REWIND)return progress(ms,PRESS,RUBBLE);return 1-progress(ms,REWIND+3500,REWIND+18000);}
    static double storm(long ms){return progress(ms,PRESS+2000,RUBBLE+3000)*(1-progress(ms,REWIND,REWIND+17000));}
    static double violetRadius(long ms){return mix(2.2,5,progress(ms,VILLAINS+6000,VILLAINS+12000))+8*progress(ms,VISITORS,GROW+7000);}
    static double bubbleThrown(long ms){return progress(ms,THROW,REWIND);}
    static double aliceScale(long ms){return 1+6.5*progress(ms,GROW+1500,THROW-1000)*(1-progress(ms,REWIND,REWIND+15000));}
    record Rocket(double x,double y,double z,double door,double exit){}
    static Rocket rocket(long ms,int i){
        long at=RIFT+1300+i*600;double p=progress(ms,at,at+8500);
        double x=(i-3)*5.8,z=11+Math.abs(i-3)*1.1;
        double open=progress(ms,ROCKETS+i*450,ROCKETS+i*450+1800),exit=progress(ms,ROCKETS+1800+i*500,VISITORS-1000+i*80);
        return new Rocket(x,30*(1-p),z-20*(1-p),open,exit);
    }
    static double pixie(long ms){return progress(ms,SNAP,SNAP+9000);}
    static double giantBow(long ms){return progress(ms,GIANTS+1800,GIANTS+4200)*(1-progress(ms,GIANTS+4200,GIANTS+6500));}
    static double giantThrow(long ms){return progress(ms,GIANT_THROW,GIANT_THROW+4000);}
    static double giantExit(long ms){return progress(ms,GIANT_RIFT, DURATION_MS);}
    private StoryParadeFinaleTiming(){}
}
