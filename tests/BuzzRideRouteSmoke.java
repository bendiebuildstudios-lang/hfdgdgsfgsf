package uk.bendiebuildstudios.partygames;
import java.util.List;
public final class BuzzRideRouteSmoke {
    private static void check(boolean ok,String label){if(!ok)throw new AssertionError(label);}
    private static RidePathRecording.Sample p(long ms,double x,float yaw,int flags){return new RidePathRecording.Sample(ms,x,64,0,yaw,0,flags);}
    public static void main(String[] args){
        int m=RidePathRecording.VEHICLE;
        var recording=new RidePathRecording.Route("Buzz","a".repeat(64),"minecraft:overworld",List.of(p(0,-3,175,0),p(1000,0,175,m),p(3000,1,-175,m),p(5000,2,-170,m),p(6000,2,-170,m),p(11000,5,-160,m),p(12000,8,-160,0)));
        var path=BuzzRideRoute.build(recording);check(path.mounted()&&path.duration()==10000,"trim boarding and dismount");
        check(path.startDistance(0,64,0)==0,"boarding anchor");check(Math.abs(path.at(1000).yaw())>170,"rotate across yaw seam without spinning");
        var match=path.nearest(2,64,0,0,4000);check(match.error()<.01&&match.frame().ms()==4000,"position and timing align to recorded ride");
        var waiting=path.nearest(2,64,0,4000,5000);check(waiting.frame().ms()>=4000&&waiting.frame().ms()<=5000,"progress advances during stationary recorded scene");
        check(path.galleryTime(5000,300500)==150250&&path.galleryTime(10000,300500)==300500,"scale gallery to recording length");
        check(path.nearest(2,64,0,5000,5000).frame().ms()>=5000,"never rewind or jump to prior scene");
        System.out.println("Buzz ride route smoke OK");
    }
}
