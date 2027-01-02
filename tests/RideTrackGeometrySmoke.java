package uk.bendiebuildstudios.partygames;
import java.util.*;
public class RideTrackGeometrySmoke {
    record Box(float x,float y,float z,float w,float h,float d,int c){}
    static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    public static void main(String[] args){
        for(boolean shortTrack:new boolean[]{true,false}){
            List<Box> first=new ArrayList<>(),next=new ArrayList<>();
            RideTrackGeometry.track((x,y,z,w,h,d,c)->first.add(new Box(x,y,z,w,h,d,c)),shortTrack,0);
            RideTrackGeometry.track((x,y,z,w,h,d,c)->next.add(new Box(x,y,z,w,h,d,c)),shortTrack,RideTrackGeometry.distance(20));
            float rear=RideTrackGeometry.rear(shortTrack),front=RideTrackGeometry.front(shortTrack);
            check(first.stream().filter(b->b.c()==0xffb0a6b6).count()==2,"two continuous rails");
            check(Math.abs(front-(shortTrack?8f:30.9f))<.001,"rail front equals end light");
            check(first.stream().filter(b->b.c()==0xffdedce6).count()==2&&first.stream().filter(b->b.c()==0xffdedce6).allMatch(b->Math.abs(b.z()+b.d()-front)<.001),"both bright caps reach exact marker");
            check(first.stream().anyMatch(b->b.c()==0xff67626e&&Math.abs(b.z()+b.d()-front)<.001),"terminal tie reaches marker");
            for(Box b:first){check(b.z()>=rear-.001&&b.z()+b.d()<=front+.001,"track bounds");check(b.y()+b.h()<=-1.38f,"track below gameplay notes");}
            var tie=first.stream().filter(b->b.c()==0xff45424d&&Math.abs(b.z())<.001).findFirst().orElseThrow();
            check(next.stream().anyMatch(b->b.c()==tie.c()&&Math.abs(b.z()+RideTrackGeometry.distance(20))<.002),"sleeper moves backward");
            check(first.stream().anyMatch(b->b.z()<=rear+.4f&&b.c()==0xff45424d),"sleepers at rear");
            List<Box> floor=new ArrayList<>();
            RideTrackGeometry.floor((x,y,z,w,h,d,c)->floor.add(new Box(x,y,z,w,h,d,c)),shortTrack,0,false);
            check(floor.isEmpty(),"floor off leaves no extra gray geometry");
            RideTrackGeometry.floor((x,y,z,w,h,d,c)->floor.add(new Box(x,y,z,w,h,d,c)),shortTrack,0,true);
            check(floor.stream().filter(b->b.c()==0xff77777b).count()==2,"unbroken gray side floor");
            check(floor.stream().allMatch(b->b.z()>=rear-.001&&b.z()+b.d()<=(shortTrack?8:30.9)+.001&&b.y()+b.h()<=-1.60f&&b.x()>=-2.101f&&b.x()+b.w()<=2.101f),"full floor stays below rails and inside its width");
            List<Box> movingFloor=new ArrayList<>();
            RideTrackGeometry.floor((x,y,z,w,h,d,c)->movingFloor.add(new Box(x,y,z,w,h,d,c)),shortTrack,RideTrackGeometry.distance(20),true);
            check(!movingFloor.equals(floor),"floor panel seams animate");
            check(floor.stream().anyMatch(b->b.x()==-1.24f&&b.w()==2.48f&&b.y()==-1.69f),"continuous base directly below rails");
            check(floor.stream().anyMatch(b->b.x()==-1.24f&&b.y()==-1.615f&&movingFloor.stream().noneMatch(b::equals)),"center panel also moves");
            List<Box> themed=new ArrayList<>();RideTrackGeometry.floor((x,y,z,w,h,d,c)->themed.add(new Box(x,y,z,w,h,d,c)),shortTrack,0,true,0xffebd3a3);
            check(themed.stream().anyMatch(b->b.x()==-1.24f&&b.c()==0xffebd3a3),"center preserves original themed color");
        }
        for(int yaw=0;yaw<360;yaw++){
            double angle=Math.toRadians(yaw),sin=Math.sin(angle),cos=Math.cos(angle);
            var bounds=RideStageGeometry.dirtyRanges(17.3,64.5,-11.8,sin,cos);
            for(double side:new double[]{-34.9,0,34.9})for(double forward:new double[]{-18.9,-16,0,68.9})for(double y:new double[]{59.0,64.5,85.0}){
                int x=(int)Math.floor(17.3+side*cos-forward*sin),z=(int)Math.floor(-11.8+side*sin+forward*cos);
                check(bounds.stream().anyMatch(b->b.contains(x,(int)Math.floor(y),z)),"dirty range covers mask margin all rotations");
            }
        }
        check(RideStageGeometry.contains(0,-1.65,-16,0,0,0),"extended rail is masked");
        check(!RideStageGeometry.contains(0,-1.65,-19.1,0,0,0),"outside bounded rear unaffected");
        System.out.println("RideTrackGeometrySmoke PASS");
    }
}
