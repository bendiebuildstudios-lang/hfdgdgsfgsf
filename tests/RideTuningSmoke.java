package uk.bendiebuildstudios.partygames;
public final class RideTuningSmoke {
 public static void main(String[] args){
   if(RideTuning.DEFAULT.chartTime(1000)!=1000||RideTuning.DEFAULT.leadMs(3600)!=3600)throw new AssertionError("default");
   var delayed=new RideTuning(100,150);
   if(delayed.chartTime(1100)!=1000||delayed.leadMs(3600)!=2400)throw new AssertionError("delay/approach");
   var early=new RideTuning(-100,50);
   if(early.chartTime(900)!=1000||early.leadMs(3600)!=7200)throw new AssertionError("early/slow");
   var clamped=new RideTuning(9999,9999);
   if(clamped.offsetMs()!=1000||clamped.speedPercent()!=180)throw new AssertionError("clamp");
   System.out.println("Ride tuning smoke passed");
 }
}