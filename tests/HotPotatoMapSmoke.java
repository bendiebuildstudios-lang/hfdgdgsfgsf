import uk.bendiebuildstudios.partygames.HotPotatoMapPolicy;
public final class HotPotatoMapSmoke {
    public static void main(String[] args){
        String none=HotPotatoMapPolicy.selectedMap("","mall");
        if(!none.isEmpty()||!HotPotatoMapPolicy.travel(none,"warp mall").isEmpty())throw new AssertionError("stale editor must not warp");
        String selected=HotPotatoMapPolicy.selectedMap("rink","rink");
        if(!selected.equals("rink")||!HotPotatoMapPolicy.travel(selected,"warp rink").equals("warp rink"))throw new AssertionError("explicit arena lost");
        if(HotPotatoMapPolicy.remoteSelected(false,"mall")||HotPotatoMapPolicy.remoteSelected(true,"")||!HotPotatoMapPolicy.remoteSelected(true,"rink"))throw new AssertionError("guest explicit-map marker");
        if(!HotPotatoMapPolicy.selectedMap("rink",null).isEmpty())throw new AssertionError("failed map selection");
        System.out.println("HotPotatoMapSmoke passed");
    }
}
