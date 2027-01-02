package uk.bendiebuildstudios.partygames;
public final class ParadeNemoCueSmoke{
 static void need(boolean v,String reason){if(!v)throw new AssertionError(reason);}
 public static void main(String[] args){
  need(!ParadeNemoCuePolicy.eligible(90,0)&&!ParadeNemoCuePolicy.eligible(30,0),"Silent render-distance start blocked");
  need(!ParadeNemoCuePolicy.eligible(30,.09f)&&ParadeNemoCuePolicy.eligible(30,.22f)&&ParadeNemoCuePolicy.eligible(8,.8f),"Audible start only");
  var p=ParadeNemoCuePolicy.Pending.class;
  need(ParadeNemoCuePolicy.pending(false,false,1200)==ParadeNemoCuePolicy.Pending.WAIT,"Wait for async stream");
  need(ParadeNemoCuePolicy.pending(false,false,2400)==ParadeNemoCuePolicy.Pending.RETRY,"Failed stream may retry");
  need(ParadeNemoCuePolicy.pending(false,true,500)==ParadeNemoCuePolicy.Pending.WAIT,"No immediate consumption");
  need(ParadeNemoCuePolicy.pending(false,true,750)==ParadeNemoCuePolicy.Pending.CONFIRMED,"Active audible one-shot consumed");
  need(ParadeNemoCuePolicy.pending(true,false,146000)==ParadeNemoCuePolicy.Pending.FINISHED,"Finished track not replayed");
  need(ParadeNemoCuePolicy.pending(true,true,10000)==ParadeNemoCuePolicy.Pending.WAIT,"Keep current live recording");
  System.out.println("Nemo audible start, async stream retry and confirmed one-shot passed.");
 }
}
