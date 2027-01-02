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
                if(frame(s,dimension[0],dimension[1],t).count()>4000)throw new AssertionError("Unbounded effects");
            }
        }
        for(var dim:RideScenery.Dimension.values())if(RideScenery.Dimension.parse(dim.title)!=dim)throw new AssertionError("Mode round-trip");
        if(RideScenery.WORLD.legacyDimension()!=RideScenery.Dimension.THREE_D||RideScenery.CANDYLAND.legacyDimension()!=RideScenery.Dimension.TWO_D)throw new AssertionError("Legacy mode migration");
        // The old one-second modulo reset teleported every scenic motif by
        // one complete slot. Verify the same identity retains its depth across
        // each millisecond boundary; only the faded near-to-far wrap is allowed.
        for(long boundary=-3000;boundary<=13000;boundary+=1000){
            long before=boundary-1,after=boundary;
            for(int i=0;i<12;i++){
                int id=RideScenery.stationIdentity(i,12,before),match=-1;
                for(int j=0;j<12;j++)if(RideScenery.stationIdentity(j,12,after)==id){match=j;break;}
                if(match<0)throw new AssertionError("Lost station identity");
                double a=RideScenery.stationApproach(i,12,before),b=RideScenery.stationApproach(match,12,after);
                if(a>.99&&b<.01){if(RideScenery.stationFade(a)>.001||RideScenery.stationFade(b)>.001)throw new AssertionError("Visible wrapped station");}
                else if(Math.abs(a-b)>.0001)throw new AssertionError("One-second jump: "+a+" -> "+b);
            }
            for(int i=0;i<6;i++){
                float a=RideScenery.stationZ(i,before),b=RideScenery.stationZ(i,after);
                if(Math.abs(a-b)>.02&&!(a< -2.7f&&b>35f))throw new AssertionError("3D station reset: "+a+" -> "+b);
            }
        }
        // Nightclub has only stationary solids; moving light/smoke is translucent.
        List<String> solidsA=new ArrayList<>(),solidsB=new ArrayList<>();
        RideScenery3D.draw(RideScenery.MEGAPARTY,(x,y,z,w,h,d,c)->{if((c>>>24)==255)solidsA.add(x+":"+y+":"+z+":"+w+":"+h+":"+d+":"+c);},0,.15);
        RideScenery3D.draw(RideScenery.MEGAPARTY,(x,y,z,w,h,d,c)->{if((c>>>24)==255)solidsB.add(x+":"+y+":"+z+":"+w+":"+h+":"+d+":"+c);},731,.85);
        if(!solidsA.equals(solidsB))throw new AssertionError("Moving solid nightclub props returned");
        System.out.println("12 matching 2D and 3D ride themes: clipping, bounds, budgets, continuous motion and stationary nightclub passed.");
    }
}
