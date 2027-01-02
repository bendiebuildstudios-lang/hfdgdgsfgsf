package uk.bendiebuildstudios.partygames;
import java.nio.file.*;
import java.util.*;
public final class RideCustomSaberSmoke {
    private static void check(boolean condition){if(!condition)throw new AssertionError();}
    static void modelChecks()throws Exception{
        String red="nbt64:capture-red-components",blue="nbt64:capture-blue-components";
        var original=Map.<String,RideCustomSaberData.Pair>of();
        var a=RideCustomSaberData.update(original,"  My   Saber ",0,red);
        String id=RideCustomSaberData.idFor("my saber");check(a.size()==1&&a.get(id).red().equals(red)&&a.get(id).blue().isEmpty()&&original.isEmpty());
        var b=RideCustomSaberData.update(a,"MY SABER",1,blue);check(b.size()==1&&b.get(id).red().equals(red)&&b.get(id).blue().equals(blue)&&a.get(id).blue().isEmpty());
        var c=RideCustomSaberData.update(b,"Another / Saber",-1,blue);check(c.size()==2&&c.get(id).red().equals(red));
        var props=RideCustomSaberData.encode(c);check(RideCustomSaberData.decode(props).equals(c));
        check(RideCustomSaberData.idFor("MY SABER").equals(id)&&id.matches("ride_saber_user_[a-f0-9]{24}"));
        try{RideCustomSaberData.update(c,"Bad",3,red);throw new AssertionError();}catch(IllegalArgumentException expected){}
        try{RideCustomSaberData.update(c,"Bad",0,"item:diamond_sword");throw new AssertionError();}catch(IllegalArgumentException expected){}
        try{RideCustomSaberData.update(c,"Bad",0,"nbt64:"+"x".repeat(RideCustomSaberData.MAX_MODEL));throw new AssertionError();}catch(IllegalArgumentException expected){}
        props.setProperty(id+".blue","bad");try{RideCustomSaberData.decode(props);throw new AssertionError();}catch(java.io.IOException expected){}
        Map<String,RideCustomSaberData.Pair> full=Map.of();for(int i=0;i<RideCustomSaberData.MAX_ENTRIES;i++)full=RideCustomSaberData.update(full,"Saber "+i,-1,blue);
        try{RideCustomSaberData.update(full,"Overflow",-1,blue);throw new AssertionError();}catch(IllegalArgumentException expected){}
        check(RideCustomSaberData.update(full,"Saber 0",1,red).size()==RideCustomSaberData.MAX_ENTRIES);
    }
    public static void main(String[] args)throws Exception{
        modelChecks();Path path=Path.of(args[0],"sabers.properties");
        check(RideCustomSaberData.load(path).isEmpty());
        var model=RideCustomSaberData.update(Map.of(),"Model - ⚡",-1,"nbt64:exact-original-snapshot");
        RideCustomSaberData.save(path,model);check(RideCustomSaberData.load(path).equals(model));
        System.out.println("Personal custom saber registry smoke passed");
    }
}
