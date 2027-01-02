package uk.bendiebuildstudios.partygames;
public final class RideHitGainSmoke{
 static int sample(byte[] b){return (short)((b[0]&255)|(b[1]<<8));}
 public static void main(String[] args){
  byte[] full={0,64};RideHitGain.apply(full,100);if(sample(full)!=29000)throw new AssertionError("normalize loud");
  byte[] half={0,64};RideHitGain.apply(half,50);if(sample(half)!=14500)throw new AssertionError("half volume");
  byte[] quiet={100,0};RideHitGain.apply(quiet,100);if(sample(quiet)!=800)throw new AssertionError("bounded gain");
  byte[] silent={0,64};RideHitGain.apply(silent,0);if(sample(silent)!=0)throw new AssertionError("mute");
  System.out.println("Hit sound volume normalization passed");
 }
}