package uk.bendiebuildstudios.partygames;
/** Local audiovisual alignment; approach speed never changes the note's actual hit timestamp. */
record RideTuning(int offsetMs,int speedPercent){
    static final RideTuning DEFAULT=new RideTuning(0,100);
    RideTuning{offsetMs=Math.max(-1000,Math.min(1000,offsetMs));speedPercent=Math.max(50,Math.min(180,speedPercent));}
    long chartTime(long elapsed){return elapsed-offsetMs;}
    long leadMs(long base){return Math.round(base*100.0/speedPercent);}
    String label(){return (offsetMs>=0?"+":"")+offsetMs+"ms • "+speedPercent+"% speed";}
}
