package uk.bendiebuildstudios.partygames;

/** Deterministic, renderer-independent finale timing. */
final class ParadeFinaleTiming {
    static final int BURSTS=5;
    static final double DOOR_HALF_WIDTH=1.15,FLOOR_HEIGHT=.70,DOOR_HEIGHT=3.25,BASKET_FLOOR=.36;
    static final long BURST_SPACING=1200,LAUNCH=550,BURST_LIFE=3200;
    static final long WALK=4200,DOORS=4200,SPELL=6100,DESCENT=7600,LANDED=13500;
    static final long DOORS_GONE=15500,BALLOON_IN=22500,BALLOON_LANDED=27500,
        BASKET_OPEN=28200,ROLL_CALL=33100,ROLL_STEP=1800,FIRST_BOARD=45000,FIRST_DEPART=50500,FIRST_GONE=55200;
    static final long CLUBHOUSE_HOLD=180_000,REVERSE=LANDED+CLUBHOUSE_HOLD,REVERSE_END=REVERSE+(LANDED-DESCENT);
    static final long SWITCH_ENTER=REVERSE-13000,SWITCH_PULL=REVERSE-7600,SWITCH_FLASH=REVERSE-2650,SWITCH_LEAVE=REVERSE-2100;
    static final long RETURN_IN=REVERSE_END+600,RETURN_LANDED=RETURN_IN+5000,RETURN_OPEN=RETURN_LANDED+700,
        CLIMB_START=RETURN_OPEN+200,BOARD_SPACING=750,BOARD_TIME=2800,
        CLIMB_END=CLIMB_START+5*BOARD_SPACING+BOARD_TIME,BASKET_CLOSED=CLIMB_END+700,
        BALLOON_DEPART=BASKET_CLOSED+300,BALLOON_GONE=BALLOON_DEPART+4700,END=BALLOON_GONE;
    static final int CAST_COUNT=6;
    static final double BASKET_SCALE_X=2.4,BASKET_SCALE_Z=1.8;
    static final long GANG_IN=18500,GANG_SPACING=350,GANG_WALK=2100;
    private static final int[] ROLL_ORDER={2,3,4,5,1,0};
    static final String[] GANG_ROLES={"mickey","minnie","donald","daisy","goofy","pluto"};

    private ParadeFinaleTiming(){}
    static long burstAge(long elapsed,long start,int burst){return elapsed-start-burst*BURST_SPACING;}
    static boolean burstVisible(long age){return age>=0&&age<BURST_LIFE;}
    static double unit(double value){return Math.max(0,Math.min(1,value));}
    static double smooth(double value){double v=unit(value);return v*v*(3-2*v);}
    static double walk(long age){return smooth(age/(double)WALK);}
    static double doors(long age){return smooth((age-DOORS)/(double)(SPELL-DOORS));}
    static double drop(long age){
        if(age>=REVERSE)return 12*smooth((age-REVERSE)/(double)(REVERSE_END-REVERSE));
        return 12*(1-smooth((age-DESCENT)/(double)(LANDED-DESCENT)));
    }
    static double doorsFly(long age){return smooth((age-LANDED)/(double)(DOORS_GONE-LANDED));}
    static boolean balloon(long age){return age>=BALLOON_IN&&age<FIRST_GONE||age>=RETURN_IN&&age<BALLOON_GONE;}
    static double approachBalloon(long age){return smooth((age-BALLOON_IN)/(double)(BALLOON_LANDED-BALLOON_IN));}
    static double departure(long age){return smooth((age-BALLOON_DEPART)/(double)(BALLOON_GONE-BALLOON_DEPART));}
    record BalloonPose(double x,double y,double z){}
    static BalloonPose balloonPose(long age){
        double enter=age>=RETURN_IN?smooth((age-RETURN_IN)/(double)(RETURN_LANDED-RETURN_IN)):approachBalloon(age),exit=age>=RETURN_IN?departure(age):smooth((age-FIRST_DEPART)/(double)(FIRST_GONE-FIRST_DEPART));
        return new BalloonPose(7.1+12*(1-enter)+24*exit,9*(1-enter)+20*exit,5.7+6*(1-enter)+13*exit);
    }
    static double basketDoor(long age){if(age<RETURN_IN)return smooth((age-BALLOON_LANDED)/(double)(BASKET_OPEN-BALLOON_LANDED))*(1-smooth((age-FIRST_BOARD-BOARD_TIME-BOARD_SPACING)/(double)800));
        return smooth((age-RETURN_LANDED)/(double)(RETURN_OPEN-RETURN_LANDED))*(1-smooth((age-CLIMB_END)/(double)(BASKET_CLOSED-CLIMB_END)));}
    static double climb(long age){return smooth((age-CLIMB_START)/(double)(CLIMB_END-CLIMB_START));}
    record CastPose(double x,double y,double z){}
    static long boardStart(int i){return CLIMB_START+i*BOARD_SPACING;}
    static long boardEnd(int i){return boardStart(i)+BOARD_TIME;}
    static long gangIn(int i){return i==2||i==4?BALLOON_IN:i==3?ROLL_CALL-6000:i==0?LANDED+250:GANG_IN+(i-1)*GANG_SPACING;}
    static CastPose stage(int i){
        return switch(i){case 0->new CastPose(0,0,5.4);case 1->new CastPose(-1.6,0,6.2);
            case 2->new CastPose(1.6,0,6.2);case 3->new CastPose(-3.1,0,6.7);
            case 4->new CastPose(3.1,0,6.7);default->new CastPose(3.95,0,8.15);};
    }
    static CastPose seat(int i){
        return switch(i){case 0->new CastPose(0,0,.72);case 1->new CastPose(-1.28,0,.72);
            case 2->new CastPose(1.28,0,.72);case 3->new CastPose(-1.28,0,-.72);
            case 4->new CastPose(0,0,-.72);default->new CastPose(1.28,0,-.72);};
    }
    static boolean castVisible(long age,int i){return age<BALLOON_GONE&&(i==0?(age<SPELL+1000||age>=gangIn(0)):age>=gangIn(i)&&(!(i==2||i==4)||age<FIRST_GONE||age>=RETURN_IN));}
    static boolean castWaving(long age,int i){return castVisible(age,i)&&
        (age>=boardEnd(i)||(i==2||i==4)&&(age>=RETURN_IN||age>=FIRST_BOARD+BOARD_TIME&&age<FIRST_GONE)||rollCaller(age)==i||i==0&&(wand(age)||age>=LANDED&&age<boardStart(i))||i!=0&&age>=gangIn(i)+GANG_WALK&&age<boardStart(i));}
    static double buildProgress(long age){
        if(age>=REVERSE)return 1-unit((age-REVERSE)/(double)(REVERSE_END-REVERSE));
        return unit((age-DESCENT)/(double)(LANDED-DESCENT));
    }
    static double pieceProgress(long age,int piece){return smooth((buildProgress(age)-piece*.15)/.25);}
    static int rollCaller(long age){
        long i=(age-ROLL_CALL)/ROLL_STEP;
        return age<ROLL_CALL||i>=ROLL_ORDER.length?-1:ROLL_ORDER[(int)i];
    }
    static boolean tippingHat(long age){return rollCaller(age)==4;}
    private static CastPose mix(CastPose a,CastPose b,double q){
        return new CastPose(a.x+(b.x-a.x)*q,a.y+(b.y-a.y)*q,a.z+(b.z-a.z)*q);
    }
    static CastPose castPose(long age,int i){
        CastPose stage=stage(i);
        if(i==2||i==4){
            if(age<BASKET_OPEN){
                var b=balloonPose(age);var s=seat(i);
                return new CastPose(b.x+s.x,BASKET_FLOOR+b.y,b.z+s.z);
            }
            long end=BASKET_OPEN+GANG_WALK;
            if(age<end){
                var b=balloonPose(age);var s=seat(i);
                double q=smooth((age-BASKET_OPEN)/(double)GANG_WALK);
                var aboard=new CastPose(b.x+s.x,BASKET_FLOOR+b.y,b.z+s.z);
                var entry=new CastPose(b.x,0,b.z+2.1);
                return q<.4?mix(aboard,entry,q/.4):mix(entry,stage,(q-.4)/.6);
            }
        }else if(i==3&&age<gangIn(i)+GANG_WALK){
            double q=smooth((age-gangIn(i))/(double)GANG_WALK);
            var top=new CastPose(-4.65,2.85,-.2);var bottom=new CastPose(-4.65,0,5.0);
            return q<.72?mix(top,bottom,q/.72):mix(bottom,stage,(q-.72)/.28);
        }else if(i==5&&age<ROLL_CALL){
            double q=unit((age-gangIn(i))/(double)(ROLL_CALL-gangIn(i)));
            double angle=q*Math.PI*2;
            var edge=new CastPose(5.4*Math.sin(angle),.06*Math.abs(Math.sin(age*.014)),5.5*Math.cos(angle));
            return q<.86?edge:mix(edge,stage,(q-.86)/.14);
        }else if(age<gangIn(i)+GANG_WALK){
            double q=smooth((age-gangIn(i))/(double)GANG_WALK);
            return mix(new CastPose(0,0,3.72),stage,q);
        }
        if(i==0&&age>=SWITCH_ENTER&&age<REVERSE){
            CastPose door=new CastPose(0,0,3.65),inside=new CastPose(2.25,0,1.9);
            if(age<SWITCH_PULL){double q=smooth((age-SWITCH_ENTER)/(double)(SWITCH_PULL-SWITCH_ENTER));return q<.5?mix(stage,door,q*2):mix(door,inside,q*2-1);}
            if(age<SWITCH_LEAVE)return inside;
            double q=unit((age-SWITCH_LEAVE)/(double)(REVERSE-SWITCH_LEAVE));return q<.5?mix(inside,door,q*2):mix(door,stage,q*2-1);
        }
        if(i==2||i==4){
            long start=FIRST_BOARD+(i==4?BOARD_SPACING:0),end=start+BOARD_TIME;
            if(age>=start){
                var b=balloonPose(age);var s=seat(i);CastPose aboard=new CastPose(b.x+s.x,BASKET_FLOOR+b.y,b.z+s.z);
                if(age>=end)return aboard;
                double q=unit((age-start)/(double)BOARD_TIME);CastPose entry=new CastPose(b.x,0,b.z+2.1);
                return q<.66?mix(stage,entry,smooth(q/.66)):mix(entry,aboard,smooth((q-.66)/.34));
            }
        }
        if(age<boardStart(i))return stage;
        BalloonPose p=balloonPose(age);
        CastPose seat=seat(i);
        CastPose aboard=new CastPose(p.x+seat.x,BASKET_FLOOR+p.y,p.z+seat.z);
        if(age>=boardEnd(i))return aboard;
        double q=unit((age-boardStart(i))/(double)BOARD_TIME);
        CastPose entry=new CastPose(p.x,0,p.z+2.1);
        CastPose step=new CastPose(p.x,BASKET_FLOOR,p.z+1.13);
        CastPose lane=new CastPose(stage.x,0,p.z+2.65);
        if(q<.18)return mix(stage,lane,smooth(q/.18));
        if(q<.54)return mix(lane,entry,smooth((q-.18)/.36));
        if(q<.78)return mix(entry,step,smooth((q-.54)/.24));
        return mix(step,aboard,smooth((q-.78)/.22));
    }
    static boolean spell(long age){return age>=SPELL&&age<DESCENT+1600;}
    static boolean wand(long age){return age>=WALK&&age<DESCENT+1200;}
    static boolean building(long age){return age>=DESCENT&&age<REVERSE_END;}
    static double pixelSpread(long age){return smooth((age-LAUNCH)/(double)700);}
    static double fade(long age){return unit((BURST_LIFE-age)/550.0);}
}

