import uk.bendiebuildstudios.partygames.MemoryBuilderShowRules;
public final class MemoryBuilderShowSmoke {
    public static void main(String[] args){
        for(int n=0;n<=16;n++){
            int duration=MemoryBuilderShowRules.resultTicks(n);
            if(duration<100||duration>2400)throw new AssertionError("snapshot timer bounds");
            for(int i=0;i<n;i++){
                int start=duration-MemoryBuilderShowRules.LEAD-i*MemoryBuilderShowRules.SLOT;
                if(MemoryBuilderShowRules.effectAge(start,n,i)!=0)throw new AssertionError("beam start");
                int blast=MemoryBuilderShowRules.effectAge(start-MemoryBuilderShowRules.BEAM,n,i);
                if(!MemoryBuilderShowRules.destroyed(blast)||!MemoryBuilderShowRules.showing(blast))throw new AssertionError("blast within slot");
                if(!MemoryBuilderShowRules.finished(MemoryBuilderShowRules.effectAge(start-MemoryBuilderShowRules.SLOT,n,i)))throw new AssertionError("return after slot");
                if(!MemoryBuilderShowRules.finished(MemoryBuilderShowRules.effectAge(0,n,i)))throw new AssertionError("all losers complete by end of results");
            }
        }
        if(MemoryBuilderShowRules.tackleProgress(0)!=0||MemoryBuilderShowRules.tackleProgress(MemoryBuilderShowRules.IMPACT)!=1||MemoryBuilderShowRules.recoilProgress(MemoryBuilderShowRules.IMPACT+35)!=1)throw new AssertionError("finale curves");
        System.out.println("MemoryBuilderShowSmoke passed");
    }
}
