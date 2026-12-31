package uk.bendiebuildstudios.partygames;

/** Deterministic, renderer-independent finale timing. */
final class ParadeFinaleTiming {
    static final int BURSTS=5;
    static final long BURST_SPACING=1200,LAUNCH=550,BURST_LIFE=3200;
    static final long WALK=4200,DOORS=4200,SPELL=6100,DESCENT=7600,LANDED=11500,END=14000;
    private ParadeFinaleTiming(){}
    static long burstAge(long elapsed,long start,int burst){return elapsed-start-burst*BURST_SPACING;}
    static boolean burstVisible(long age){return age>=0&&age<BURST_LIFE;}
    static double unit(double value){return Math.max(0,Math.min(1,value));}
    static double smooth(double value){double v=unit(value);return v*v*(3-2*v);}
    static double walk(long age){return smooth(age/(double)WALK);}
    static double doors(long age){return smooth((age-DOORS)/(double)(SPELL-DOORS));}
    static double drop(long age){return 12*(1-smooth((age-DESCENT)/(double)(LANDED-DESCENT)));}
    static boolean spell(long age){return age>=SPELL&&age<DESCENT+1600;}
    static boolean wand(long age){return age>=WALK&&age<DESCENT+1200;}
    static boolean building(long age){return age>=DESCENT;}
    static double pixelSpread(long age){return smooth((age-LAUNCH)/(double)700);}
    static double fade(long age){return unit((BURST_LIFE-age)/550.0);}
}
