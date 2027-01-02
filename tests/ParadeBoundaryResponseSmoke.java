package uk.bendiebuildstudios.partygames;
import java.util.*;
public class ParadeBoundaryResponseSmoke {
    static ParadeTimeline.Point p(double x,double y,double z){return new ParadeTimeline.Point(x,y,z);}
    static List<ParadeTimeline.Point> line(double x){return List.of(p(x,64,0),p(x,64,12),p(x,64,24));}
    static void check(boolean condition,String msg){if(!condition)throw new AssertionError(msg);}
    public static void main(String[] args){
        var left=line(-3);var right=line(3);var road=line(0);
        var r=new ParadeBoundaryResponse();
        r.update(left,right,road,p(-3.9,64,10),1000);
        check(!r.warning()&&!r.visible(1000),"left sidewalk should not warn");
        r.update(left,right,road,p(3.6,64,10),1050);
        check(!r.warning(),"right sidewalk should not warn");
        r.update(left,right,road,p(-2.5,64,10),1100);
        check(r.warning()&&r.sample(1100).size()==3,"crossing immediate cast");
        var target=p(0,64,10);r.update(left,right,road,target,1200);
        var first=r.sample(1200);var last=r.sample(2650);
        check(first.get(1).x()<last.get(1).x(),"cast approaches road");
        for(var a:last){check(Math.hypot(a.x()-target.x(),a.z()-target.z())>=1.44,"stand-off");check(a.y()==64,"ground anchor");}
        check(Math.hypot(last.get(0).x()-last.get(1).x(),last.get(0).z()-last.get(1).z())>1.2,"separate agents");
        r.update(left,right,road,p(3.01,64,10),2750);check(r.warning(),"hysteresis on boundary");
        r.update(left,right,road,p(3.8,64,10),2800);
        check(!r.warning()&&r.sample(2900).size()==3,"cast return");
        r.update(left,right,road,p(3.8,64,10),4000);
        check(!r.visible(4000),"return complete");
        r.update(left,right,road,p(1,64,10),4100);check(r.warning(),"join already inside");
        r.reset();r.update(left,right,road,p(0,64,25),4200);check(!r.warning(),"finite end");
        r.update(left,right,road,p(0,70,10),4300);check(!r.warning(),"roof ignored");
        r.update(left,right,road,p(12,64,10),4400);check(!r.warning(),"unrelated street");
        r.update(List.of(),List.of(),road,p(0,64,10),4500);check(!r.warning(),"unconfigured boundary ignored");
        check(ParadeBoundaryGeometry.zoneColor(left,right,road,p(-3.5,64,10))==0x4adb7566,"nearest sidewalk preview");
        System.out.println("ParadeBoundaryResponseSmoke PASS");
    }
}
