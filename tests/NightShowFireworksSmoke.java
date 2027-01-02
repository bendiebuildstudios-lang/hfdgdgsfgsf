package uk.bendiebuildstudios.partygames;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
public final class NightShowFireworksSmoke {
    private static void need(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
    private static NightShowFireworks.Sheet sheet(String text)throws Exception{
        return NightShowFireworks.read(new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8)));
    }
    public static void main(String[] args)throws Exception{
        short[] x=new short[500],y=new short[500];int[] col=new int[500];byte[] proj=new byte[3*9];
        for(int i=0;i<500;i++){x[i]=(short)(i-250);y[i]=(short)(i+10);col[i]=i%2==0?0xffffff:0x882233;}
        var a=new NightShowFrames.Frame(x,y,col,proj,0xffffff,255);
        var data=new NightShowFrames.Data(200,3,3,List.of(a,a,a));
        var unlabelled=NightShowFireworks.unclassified(data);
        need(unlabelled.drones()==data&&unlabelled.track().sample(0).isEmpty(),"bright unclassified reference must keep all 500 drones and not invent sparks");
        var loaded=NightShowFireworks.apply(data,sheet("NIGHTSHOW_FIREWORKS_V1\npoint,0,3\npoint,0,10\npoint,2,41\nburst,30,500,500,1000,230,12,FFCC77,FAN\n"));
        need(loaded.drones().frames().get(0).count()==498&&loaded.drones().frames().get(1).count()==500&&loaded.drones().frames().get(2).count()==499,"only exact labelled source indices removed");
        need(data.frames().get(0).count()==500&&loaded.drones().frames().get(0).projection()==proj,"original data and projection intact");
        need(loaded.track().classifiedCount(0)==2&&loaded.track().classifiedCount(1)==0&&loaded.track().classifiedCount(2)==1,"independent layer partition");
        need(loaded.track().sample(0).size()==2,"no authored burst before its time");
        need(loaded.track().sample(100).size()==12,"authored burst appears at cue; source sparks crossfade");
        need(loaded.track().sample(330).size()>=12&&loaded.track().sample(600).stream().noneMatch(s->s.radius()>3),"authored burst ends independently");
        var only=NightShowFireworks.apply(data,sheet("NIGHTSHOW_FIREWORKS_V1\nburst,10,400,0,1000,80,4,FFFFFF,SPHERE\n"));
        need(only.drones().frames().stream().allMatch(f->f.count()==500)&&only.track().sample(100).size()==4,"adding cue never deletes unmarked drones");
        var region=NightShowFireworks.apply(data,sheet("NIGHTSHOW_FIREWORKS_V1\nregion,200,400,-249,11,-243,17\n"));
        need(region.drones().frames().get(0).count()==500&&region.drones().frames().get(1).count()==493&&region.drones().frames().get(2).count()==493,"region only affects specified frame/time boundaries");
        need(region.raw()==data&&NightShowFireworks.diagnostic(region.raw(),200).contains("1,200,2,-248,12,FFFFFF"),"raw index diagnostics remain stable");
        for(String bad:List.of("invalid","NIGHTSHOW_FIREWORKS_V1\npoint,0,500","NIGHTSHOW_FIREWORKS_V1\npoint,99,2","NIGHTSHOW_FIREWORKS_V1\npoint,0,2\npoint,0,2","NIGHTSHOW_FIREWORKS_V1\nburst,1,100,NaN,0,30,8,FFCC77,FAN")){
            try{NightShowFireworks.apply(data,sheet(bad));throw new AssertionError("invalid cue sheet accepted: "+bad);}catch(IOException expected){}
        }
        System.out.println("Night show authored fireworks: explicit separation, unchanged untyped points, bounded timing and invalid-cue protection passed.");
    }
}
