package uk.bendiebuildstudios.partygames;
import java.nio.file.*;
import java.util.*;
import java.io.*;

public final class RideSaberFitSmoke {
    static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
    public static void main(String[] args)throws Exception{
        var empty=RideSaberFitData.EMPTY;var f=RideSaberFitData.DEFAULT.shift(.15,-.1,.2,.3);
        check(f.x()==.15&&f.y()==-.1&&f.z()==.2&&f.scale()==1.3,"exact offset");
        var rotated=f.rotate(25,-40,70);check(rotated.pitch()==25&&rotated.yaw()==-40&&rotated.roll()==70,"exact rotation");
        var mirroredRotation=rotated.mirror();check(mirroredRotation.pitch()==25&&mirroredRotation.yaw()==40&&mirroredRotation.roll()==-70&&mirroredRotation.x()==-.15,"rotation mirror");
        check(rotated.rotate(0,180,0).yaw()==140,"180 yaw flip");
        check(RideSaberFitData.DEFAULT.rotate(0,365,0).yaw()==5,"angle wrap");
        check(rotated.shift(.05,0,0,.1).pitch()==25,"translation retains rotation");
        var fitted=empty.with(true,0,f);
        check(fitted.get(false,0).equals(RideSaberFitData.DEFAULT)&&fitted.get(true,1).equals(RideSaberFitData.DEFAULT),"independent group and lane");
        var both=fitted.mirror(true,1);
        check(both.get(true,1).x()==-.15&&both.get(true,1).y()==-.1&&both.get(true,1).z()==.2&&both.get(true,1).scale()==1.3,"mirror horizontal only");
        check(both.mirror(true,0).equals(both),"mirror involution");
        check(both.with(true,1,RideSaberFitData.DEFAULT).equals(fitted),"reset one hand only");
        check(RideSaberFitData.DEFAULT.shift(500,-500,500,500).equals(new RideSaberFitData.Fit(1.5,-1.5,1.5,3)),"bound shifts");
        check(RideSaberFitData.DEFAULT.shift(0,0,0,-500).scale()==RideSaberFitData.MIN_SCALE,"minimum scale");
        check(f.hudDepth()>1&&new RideSaberFitData.Fit(0,0,-1,1).hudDepth()<1,"HUD depth direction");
        try{new RideSaberFitData.Fit(Double.NaN,0,0,1);throw new AssertionError("NaN accepted");}catch(IllegalArgumentException expected){}
        Path dir=Files.createTempDirectory("saber-fit-smoke");
        try{Path path=dir.resolve("fit.properties");check(RideSaberFitData.load(path).equals(empty),"missing file defaults");
            RideSaberFitData.save(path,both);check(RideSaberFitData.load(path).equals(both),"exact round trip");
            var general=both.with(false,0,new RideSaberFitData.Fit(.2,.4,-.3,.7,30,-45,90));RideSaberFitData.save(path,general);check(RideSaberFitData.load(path).equals(general),"both scopes and rotation retained");
            Path legacy=dir.resolve("legacy.properties");Files.writeString(legacy,"general.red=0.15,-0.1,0.2,1.3");check(RideSaberFitData.load(legacy).get(false,0).equals(f),"four-value legacy migration");
            Path invalid=dir.resolve("bad");Files.writeString(invalid,"general.red=NaN,0,0,1");try{RideSaberFitData.load(invalid);throw new AssertionError("invalid file accepted");}catch(IOException expected){}
            check(Files.readString(invalid).equals("general.red=NaN,0,0,1"),"malformed file untouched");
            Path blocked=Files.createDirectory(dir.resolve("blocked"));try{RideSaberFitData.save(blocked,empty);throw new AssertionError("bad path accepted");}catch(IOException expected){}
            check(RideSaberFitData.load(path).equals(general),"previous fit not altered");
        }finally{try(var files=Files.walk(dir)){for(Path p:files.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(p);}}
        System.out.println("Saber fitting: exact offsets and rotations, mirrored hands, independent themes, bounds and persisted state passed.");
    }
}
