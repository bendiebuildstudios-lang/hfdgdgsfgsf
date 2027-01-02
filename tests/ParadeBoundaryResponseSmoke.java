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
        check(r.warning()&&r.sample(1100).size()==6,"crossing immediate cast");
        var target=p(0,64,10);r.update(left,right,road,target,1200);
        var first=r.sample(1200);var last=r.sample(2700+300);
        check(first.get(5).x()<last.get(5).x(),"cast approaches far side of road");
        // Six evenly spaced stewards span every direction, not a semicircle.
        double[] angles=new double[last.size()];
        for(int i=0;i<last.size();i++){var a=last.get(i);double dx=a.x()-target.x(),dz=a.z()-target.z();
            check(Math.abs(Math.hypot(dx,dz)-ParadeBoundaryResponse.STANDOFF)<1e-6,"stand-off");check(a.y()==64,"ground anchor");
            angles[i]=Math.atan2(dz,dx);
            double yaw=Math.toRadians(a.yaw());check((-Math.sin(yaw)*-dx+Math.cos(yaw)*-dz)>1.74,"faces rider");
        }
        Arrays.sort(angles);for(int i=0;i<angles.length;i++){double gap=(i+1==angles.length?angles[0]+Math.PI*2:angles[i+1])-angles[i];check(Math.abs(gap-Math.PI/3)<1e-6,"full 360 degree ring");}
        for(int i=0;i<last.size();i++)for(int j=i+1;j<last.size();j++)check(Math.hypot(last.get(i).x()-last.get(j).x(),last.get(i).z()-last.get(j).z())>=1.74,"separate agents");
        r.update(left,right,road,p(0,64,11),3100);var moved=r.sample(3200);for(var a:moved)check(Math.abs(Math.hypot(a.x(),a.z()-11)-ParadeBoundaryResponse.STANDOFF)<1e-6,"ring follows rider");
        check(Math.hypot(moved.get(0).x()-last.get(0).x(),moved.get(0).z()-last.get(0).z())<=1.001,"follow smoothly");
        r.update(left,right,road,p(3.01,64,10),3250);check(r.warning(),"hysteresis on boundary");
        r.update(left,right,road,p(3.8,64,10),3300);
        check(!r.warning()&&r.sample(3400).size()==6,"cast return");
        r.update(left,right,road,p(3.8,64,10),4600);
        check(!r.visible(4600),"return complete");
        r.update(left,right,road,p(1,64,10),4700);check(r.warning(),"join already inside");
        r.reset();r.update(left,right,road,p(0,64,25),4800);check(!r.warning(),"finite end");
        r.update(left,right,road,p(0,70,10),4900);check(!r.warning(),"roof ignored");
        r.update(left,right,road,p(12,64,10),5000);check(!r.warning(),"unrelated street");
        r.update(List.of(),List.of(),road,p(0,64,10),5100);check(!r.warning(),"unconfigured boundary ignored");
        check(ParadeBoundaryGeometry.zoneColor(left,right,road,p(-3.5,64,10))==0x4adb7566,"nearest sidewalk preview");
        System.out.println("ParadeBoundaryResponseSmoke PASS");
    }
}
