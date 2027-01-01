package uk.bendiebuildstudios.partygames;
import java.util.*;
public final class SmallWorldVisualTimelineSmoke {
    private static void ck(boolean condition,String label){if(!condition)throw new AssertionError(label);}
    private static void theme(long ms,SmallWorldPath.Theme expected){ck(SmallWorldPath.theme(ms,SmallWorldPath.REFERENCE_DURATION)==expected,"theme at "+ms);}
    public static void main(String[] args){
        theme(0,SmallWorldPath.Theme.LOAD);theme(18000,SmallWorldPath.Theme.DISPATCH);theme(40000,SmallWorldPath.Theme.GREETING);
        theme(109000,SmallWorldPath.Theme.NORTH);theme(133000,SmallWorldPath.Theme.EUROPE);
        theme(198000,SmallWorldPath.Theme.DROP);theme(209999,SmallWorldPath.Theme.DROP);theme(210000,SmallWorldPath.Theme.PALACE);
        theme(240000,SmallWorldPath.Theme.DROP);theme(249999,SmallWorldPath.Theme.DROP);theme(250000,SmallWorldPath.Theme.ASIA);
        theme(295000,SmallWorldPath.Theme.INDIA);theme(325000,SmallWorldPath.Theme.EGYPT);theme(340000,SmallWorldPath.Theme.AFRICA);
        theme(410000,SmallWorldPath.Theme.OCEANIA);theme(480000,SmallWorldPath.Theme.TROPICAL);
        theme(530000,SmallWorldPath.Theme.LATIN);theme(585000,SmallWorldPath.Theme.NORTH_AM);theme(635000,SmallWorldPath.Theme.FINALE);
        theme(730000,SmallWorldPath.Theme.LIFT);theme(780000,SmallWorldPath.Theme.RETURN);theme(800000,SmallWorldPath.Theme.EXIT);
        ck(SmallWorldPath.theme(396000,SmallWorldPath.REFERENCE_DURATION*2)==SmallWorldPath.Theme.DROP,"relative scaling");
        var samples=new ArrayList<RidePathRecording.Sample>();
        for(long t=0;t<=SmallWorldPath.REFERENCE_DURATION;t+=1000){double x=t/1000.0,y=t>=198000&&t<210000?70-(t-198000)/1200.0:t>=210000?60:70;
            samples.add(new RidePathRecording.Sample(t,x,y,20,0,0,RidePathRecording.VEHICLE));}
        samples.add(new RidePathRecording.Sample(SmallWorldPath.REFERENCE_DURATION,879,60,20,0,0,RidePathRecording.VEHICLE));
        var path=SmallWorldPath.build(new RidePathRecording.Route("Synthetic","0".repeat(64),"minecraft:overworld",samples));
        ck(path.duration()==SmallWorldPath.REFERENCE_DURATION,"mounted duration preserved");
        ck(path.nodes().stream().anyMatch(n->n.theme()==SmallWorldPath.Theme.DROP),"drop has nodes");
        ck(path.nodes().stream().anyMatch(n->n.theme()==SmallWorldPath.Theme.FINALE),"finale has nodes");
        var first=path.nodes().getFirst();ck(path.mask(0).hidden((int)first.x(),(int)first.y(),(int)first.z()),"initial corridor masked");
        ck(!path.mask(0).hidden(800,60,20),"distant future corridor not masked");
        ck(Math.abs(first.nx())<.01&&first.nz()<-.99,"left normal for eastbound route");
        ck(path.nearest(15,70,20,0,0).error()<1,"nearest geometry preserved");
        System.out.println("Small World timeline smoke passed");
    }
}
