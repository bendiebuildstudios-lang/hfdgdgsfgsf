package uk.bendiebuildstudios.partygames;

/** Deterministic, renderer-independent finale timing. */
final class ParadeFinaleTiming {
    static final int BURSTS=5;
    static final double DOOR_HALF_WIDTH=1.15,FLOOR_HEIGHT=.70,DOOR_HEIGHT=3.25,BASKET_FLOOR=.36;
    static final long BURST_SPACING=1200,LAUNCH=550,BURST_LIFE=3200;
    static final long WALK=4200,DOORS=4200,SPELL=6100,DESCENT=7600,LANDED=11500;
    static final long DOORS_GONE=13500,BALLOON_IN=12300,BALLOON_LANDED=17300,
        BASKET_OPEN=17800,CLIMB_START=18000,CLIMB_END=20800,BASKET_CLOSED=21500,
        BALLOON_DEPART=21800,BALLOON_GONE=26500;
    static final long CLUBHOUSE_HOLD=180_000,REVERSE=LANDED+CLUBHOUSE_HOLD,
        END=REVERSE+(LANDED-DESCENT);
    private ParadeFinaleTiming(){}
    static long burstAge(long elapsed,long start,int burst){return elapsed-start-burst*BURST_SPACING;}
    static boolean burstVisible(long age){return age>=0&&age<BURST_LIFE;}
    static double unit(double value){return Math.max(0,Math.min(1,value));}
    static double smooth(double value){double v=unit(value);return v*v*(3-2*v);}
    static double walk(long age){return smooth(age/(double)WALK);}
    static double doors(long age){return smooth((age-DOORS)/(double)(SPELL-DOORS));}
    static double drop(long age){
        if(age>=REVERSE)return 12*smooth((age-REVERSE)/(double)(END-REVERSE));
        return 12*(1-smooth((age-DESCENT)/(double)(LANDED-DESCENT)));
    }
    static double doorsFly(long age){return smooth((age-LANDED)/(double)(DOORS_GONE-LANDED));}
    static boolean balloon(long age){return age>=BALLOON_IN&&age<BALLOON_GONE;}
    static double approachBalloon(long age){return smooth((age-BALLOON_IN)/(double)(BALLOON_LANDED-BALLOON_IN));}
    static double departure(long age){return smooth((age-BALLOON_DEPART)/(double)(BALLOON_GONE-BALLOON_DEPART));}
    record BalloonPose(double x,double y,double z){}
    static BalloonPose balloonPose(long age){
        double enter=approachBalloon(age),exit=departure(age);
        return new BalloonPose(7.1+12*(1-enter)+24*exit,9*(1-enter)+20*exit,5.7+6*(1-enter)+13*exit);
    }
    static double basketDoor(long age){return smooth((age-BALLOON_LANDED)/(double)(BASKET_OPEN-BALLOON_LANDED))*
        (1-smooth((age-CLIMB_END)/(double)(BASKET_CLOSED-CLIMB_END)));}
    static double climb(long age){return smooth((age-CLIMB_START)/(double)(CLIMB_END-CLIMB_START));}
    static boolean spell(long age){return age>=SPELL&&age<DESCENT+1600;}
    static boolean wand(long age){return age>=WALK&&age<DESCENT+1200;}
    static boolean building(long age){return age>=DESCENT&&age<END;}
    static double pixelSpread(long age){return smooth((age-LAUNCH)/(double)700);}
    static double fade(long age){return unit((BURST_LIFE-age)/550.0);}
}
