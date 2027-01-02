package uk.bendiebuildstudios.partygames;
public final class RideSweepPcmSmoke {
  public static void main(String[] args){
    byte[] a=RideSweepPcm.make(),b=RideSweepPcm.make();
    if(a.length!=RideSweepPcm.FRAMES*2||!java.util.Arrays.equals(a,b))throw new AssertionError("Unstable PCM");
    if(RideSweepPcm.FRAMES*1000L/RideSweepPcm.RATE>110)throw new AssertionError("Note cut is too long");
    RideHitGain.apply(a,100);int peak=0,tail=0;
    for(int i=0;i<a.length;i+=2){int v=Math.abs((short)((a[i]&255)|(a[i+1]<<8)));peak=Math.max(peak,v);if(i>a.length*.9)tail=Math.max(tail,v);}
    if(peak<20000||peak>30000||tail>peak/10)throw new AssertionError("Impact level/tail "+peak+"/"+tail);
    System.out.println("Original short click-crash PCM bounded, normalized, and decays cleanly.");
  }
}