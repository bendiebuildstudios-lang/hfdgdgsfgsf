package uk.bendiebuildstudios.partygames;
import java.nio.file.*;
import java.util.*;
public final class RidePathRecordingSmoke {
    static void check(boolean ok,String what){if(!ok)throw new AssertionError(what);}
    public static void main(String[] args)throws Exception{
        var a=RidePathRecording.sample(0,100,65,200,350,20,false,false,null);
        var b=RidePathRecording.sample(50,100.5,65,200.3,361,-20,true,false,a);
        var c=RidePathRecording.sample(100,230,70,310,180,100,true,false,b);
        var d=RidePathRecording.sample(1000,231,70,310,0,0,true,true,c);
        check(a.flags()==0&&a.yaw()==-10,"yaw normalization");
        check(b.flags()==RidePathRecording.VEHICLE&&b.yaw()==1,"vehicle movement");
        check((c.flags()&RidePathRecording.TELEPORT)!=0&&c.pitch()==90,"teleport flagged, pitch bounded");
        check((d.flags()&RidePathRecording.WORLD_CHANGE)!=0&&(d.flags()&RidePathRecording.GAP)!=0,"world and stall markers");
        var route=new RidePathRecording.Route("Pirates_Ride","a".repeat(64),"minecraft:overworld",List.of(a,b,c,d));
        check(route.duration()==1000&&route.breaks()==2,"correct timeline");
        var dir=Files.createTempDirectory("ride-path-smoke");
        try{
            var file=dir.resolve("pirates.csv.gz");RidePathRecording.write(route,file);var bytes=Files.readAllBytes(file);
            check(RidePathRecording.read(file).equals(route),"lossless route export/import");
            try{RidePathRecording.write(route,file);throw new AssertionError("overwrote recording");}catch(FileAlreadyExistsException expected){}
            check(Arrays.equals(bytes,Files.readAllBytes(file)),"original unchanged");
            try{RidePathRecording.write(new RidePathRecording.Route("Bad","x".repeat(64),"minecraft:overworld",List.of(a,b)),dir.resolve("bad.csv.gz"));throw new AssertionError("invalid scope accepted");}catch(java.io.IOException expected){}
            var longRoute=new ArrayList<RidePathRecording.Sample>();RidePathRecording.Sample prev=null;
            for(long ms=0;ms<=30*60*1000L;ms+=50){prev=RidePathRecording.sample(ms,100+ms*.002,65,200,0,0,true,false,prev);longRoute.add(prev);}
            var longer=new RidePathRecording.Route("ThirtyMinutes","b".repeat(64),"minecraft:overworld",longRoute);
            var longFile=dir.resolve("long.csv.gz");RidePathRecording.write(longer,longFile);
            var read=RidePathRecording.read(longFile);check(read.duration()==30*60*1000L&&read.samples().size()==36001&&read.breaks()==0,"30-minute ride within bounded recording");
            check(!RidePathRecording.valid(new RidePathRecording.Sample(0,Double.NaN,0,0,0,0,0)),"nonfinite sample rejected");
            System.out.println("PASS ride path lossless export, scope, timestamps, vehicle and teleport flags, 30-minute capture, no overwrite");
        }finally{try(var paths=Files.walk(dir)){paths.sorted(Comparator.reverseOrder()).forEach(p->{try{Files.deleteIfExists(p);}catch(Exception e){throw new RuntimeException(e);}});}}
    }
}
