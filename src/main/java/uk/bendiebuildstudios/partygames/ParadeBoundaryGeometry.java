package uk.bendiebuildstudios.partygames;
import java.util.*;
/** Pure finite street-edge classifier shared by live crossing and zone previews. */
final class ParadeBoundaryGeometry {
    static final double MAX_ROAD_DISTANCE=24, EPS=.22, SAFE_WIDTH=3;
    /** Segment projection. Only finite street line segments count: no infinite end extensions. */
    private record Projection(double x,double y,double z,double dx,double dz,double t,double distance){}
    private static Projection nearest(List<ParadeTimeline.Point> path,ParadeTimeline.Point p,boolean strict){
        Projection best=null;
        for(int i=1;i<path.size();i++){
            var a=path.get(i-1);var b=path.get(i);double dx=b.x()-a.x(),dz=b.z()-a.z(),l=dx*dx+dz*dz;
            if(l<.0225)continue;
            double t=((p.x()-a.x())*dx+(p.z()-a.z())*dz)/l;
            if(strict&&(t<0||t>1))continue;t=Math.max(0,Math.min(1,t));
            double x=a.x()+dx*t,z=a.z()+dz*t,y=a.y()+(b.y()-a.y())*t,d=Math.hypot(p.x()-x,p.z()-z);
            if(best==null||d<best.distance())best=new Projection(x,y,z,dx,dz,t,d);
        }return best;
    }
    /** Positive = toward the street centre, negative = spectator side. NaN = no reliable local segment. */
    static double signed(List<ParadeTimeline.Point> line,List<ParadeTimeline.Point> road,ParadeTimeline.Point player){
        Projection edge=nearest(line,player,true);if(edge==null||edge.distance()>MAX_ROAD_DISTANCE||Math.abs(player.y()-edge.y())>2.4)return Double.NaN;
        var midpoint=new ParadeTimeline.Point(edge.x(),edge.y(),edge.z());Projection center=nearest(road,midpoint,false);
        if(center==null||Math.abs(center.y()-edge.y())>3)return Double.NaN;
        double len=Math.hypot(edge.dx(),edge.dz()),nx=-edge.dz()/len,nz=edge.dx()/len;
        double toward=(center.x()-edge.x())*nx+(center.z()-edge.z())*nz;
        if(Math.abs(toward)<.35||center.distance()>MAX_ROAD_DISTANCE)return Double.NaN;
        double sign=Math.copySign(1,toward)*((player.x()-edge.x())*nx+(player.z()-edge.z())*nz);
        // Restrict to this road corridor, never punish crossing an unrelated parallel street.
        if(sign>Math.abs(toward)+5)return Double.NaN;
        return sign;
    }
    /** Preview the exact runtime signed classification. Positive is red (toward
     * road); negative within 3 blocks is green. Unknown/unrelated streets omitted. */
    static int zoneColor(List<ParadeTimeline.Point> left,List<ParadeTimeline.Point> right,List<ParadeTimeline.Point> road,ParadeTimeline.Point p){
        double a=signed(left,road,p),b=signed(right,road,p);
        double nearest=Double.isFinite(a)&&(!Double.isFinite(b)||Math.abs(a)<=Math.abs(b))?a:b;
        if(Double.isFinite(nearest)&&nearest>=EPS)return 0xff354878; // R G B A: red translucent
        if(Double.isFinite(nearest)&&nearest<=-EPS&&nearest>=-SAFE_WIDTH)return 0x4adb7566; // green translucent
        return 0;
    }
}
