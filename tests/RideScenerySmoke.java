package uk.bendiebuildstudios.partygames;
import java.util.*;

public final class RideScenerySmoke {
    record Frame(long hash,int count) {}
    static Frame frame(RideScenery s,int w,int h,long t){
        long[] hash={1};int[] count={0};
        s.draw((x,y,bw,bh,c)->{
            if(x<0||y<0||bw<1||bh<1||x+bw>w||y+bh>h)throw new AssertionError("Out of bounds: "+s);
            count[0]++;hash[0]=31*hash[0]+Objects.hash(x,y,bw,bh,c);
        },w,h,t,.35);
        return new Frame(hash[0],count[0]);
    }
    public static void main(String[] args){
        if(RideScenery.values().length!=12||RideScenery.parse("mega_party")!=RideScenery.MEGAPARTY)throw new AssertionError("Theme entry points");
        Set<Long> distinct=new HashSet<>();Set<Integer> volumes=new HashSet<>();
        for(RideScenery s:RideScenery.values()){
            if(RideScenery.parse(s.id())!=s)throw new AssertionError("Round-trip "+s);
            Frame a=frame(s,320,180,0),b=frame(s,320,180,523);
            if(a.equals(b)||a.count()<40||!distinct.add(a.hash()))throw new AssertionError("Static or duplicate theme "+s);
            if(!a.equals(frame(s,320,180,0)))throw new AssertionError("Non-deterministic");
            int[] volumeHash={1},boxes={0};for(long time:new long[]{-3000L,0L,500L,8999L}){volumeHash[0]=1;boxes[0]=0;RideScenery3D.draw(s,(x,y,z,w,d,h,c)->{if(!Float.isFinite(x+y+z+w+d+h)||w<=0||d<=0||h<=0)throw new AssertionError("Invalid 3D box "+s);boxes[0]++;volumeHash[0]=31*volumeHash[0]+c;},time,.5);if(boxes[0]<12||boxes[0]>300)throw new AssertionError("3D budget "+s+" "+boxes[0]);}if(!volumes.add(volumeHash[0]))throw new AssertionError("Duplicate 3D theme "+s);
            for(int[] dimension:new int[][]{{12,12},{120,84},{1920,1080}})for(long t:new long[]{-3000,0,12345,9000000}){
                if(frame(s,dimension[0],dimension[1],t).count()>30000)throw new AssertionError("Unbounded effects");
            }
        }
        for(var dim:RideScenery.Dimension.values())if(RideScenery.Dimension.parse(dim.title)!=dim)throw new AssertionError("Mode round-trip");
        if(RideScenery.WORLD.legacyDimension()!=RideScenery.Dimension.THREE_D||RideScenery.CANDYLAND.legacyDimension()!=RideScenery.Dimension.TWO_D)throw new AssertionError("Legacy mode migration");
        System.out.println("12 matching 2D and 3D ride themes: clipping, bounds, determinism, budget, persistence passed.");
    }
}
