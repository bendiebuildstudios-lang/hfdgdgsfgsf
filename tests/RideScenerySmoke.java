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
        Set<Long> distinct=new HashSet<>();
        for(RideScenery s:RideScenery.values()){
            if(RideScenery.parse(s.id())!=s)throw new AssertionError("Round-trip "+s);
            Frame a=frame(s,320,180,0),b=frame(s,320,180,523);
            if(s==RideScenery.WORLD||s==RideScenery.IMMERSIVE){if(a.count()!=0)throw new AssertionError("Legacy modes changed");continue;}
            if(a.equals(b)||a.count()<40||!distinct.add(a.hash()))throw new AssertionError("Static or duplicate theme "+s);
            if(!a.equals(frame(s,320,180,0)))throw new AssertionError("Non-deterministic");
            for(int[] dimension:new int[][]{{12,12},{120,84},{1920,1080}})for(long t:new long[]{-3000,0,12345,9000000}){
                if(frame(s,dimension[0],dimension[1],t).count()>30000)throw new AssertionError("Unbounded effects");
            }
        }
        System.out.println("Ride scenery: ten distinct animated themes; clipping, deterministic frames and legacy modes passed.");
    }
}
