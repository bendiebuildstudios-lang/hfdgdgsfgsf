package uk.bendiebuildstudios.partygames;
public final class RideMineGoldCueSmoke {
  static void check(boolean ok,String desc){if(!ok)throw new AssertionError(desc);}
  public static void main(String[] args){
    long[] cues={39000,60000,90000,103000,124000};
    for(long t:cues){
      check(RideMineGoldCue.strength("bs_5fc1","MEGAPARTY",t-1)==0,"no early cue");
      double amount=RideMineGoldCue.strength("bs_5fc1","MEGAPARTY",t+180);
      check(Math.abs(amount-(t==90000?.46:1))<1e-8,"specified strength");
      check(RideMineGoldCue.strength("bs_5fc1","MEGAPARTY",t+1200)<amount,"fades");
      check(RideMineGoldCue.strength("bs_5fc1","MEGAPARTY",t+2600)==0,"back to true black");
      check(RideMineGoldCue.strength("bs_other","MEGAPARTY",t+300)==0,"other songs untouched");
      check(RideMineGoldCue.strength("bs_5fc1","WORLD",t+300)==0,"other scenery untouched");
      check(RideMineGoldCue.strength("bs_5fc1","IMMERSIVE",t+300)==amount,"black tunnel also supported");
    }
    check(RideMineGoldCue.tint(0xff000000,0)==0xff000000,"black restored exactly");
    check(RideMineGoldCue.tint(0x99000000,1)==0x99dea81b,"gold and preserved alpha");
    System.out.println("Five Mine-only gold cues, soft third, full black restore and alpha preservation PASS");
  }
}
