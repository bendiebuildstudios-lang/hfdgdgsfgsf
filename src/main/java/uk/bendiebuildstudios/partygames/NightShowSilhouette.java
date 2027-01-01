package uk.bendiebuildstudios.partygames;

import java.util.ArrayList;
import java.util.List;

/** Projection-plane contour traced from the supplied 4K whole-building mask. No world edits. */
final class NightShowSilhouette {
    private NightShowSilhouette(){}
    record Point(double x,double y,double z){}
    // Full silhouette: upper tower top and lower right wing, normalized to the 144x108 source crop.
    private static final double[][] PROFILE={{.009,.099},{.059,.025},{.136,0},{.255,.037},{.377,.074},{.445,.049},{.545,.142},{.564,.235},{.555,.451},{.645,.494},{.75,.519},{.836,.568},{.882,.660},{.905,.772},{.973,.889},{.995,.951},{.945,.988},{.009,.988},{0,.963},{0,.907},{.036,.852},{.041,.253},{.009,.222}};
    static boolean contains(double u,double v){
        if(u<0||u>1||v<0||v>1)return false;boolean inside=false;
        for(int i=0,j=PROFILE.length-1;i<PROFILE.length;j=i++){
            var a=PROFILE[i];var b=PROFILE[j];if((a[1]>v)!=(b[1]>v)&&u<(b[0]-a[0])*(v-a[1])/(b[1]-a[1])+a[0])inside=!inside;
        }return inside;
    }
    static double rotate(double angle,double delta){return ((angle+delta+180)%360+360)%360-180;}
    /** Uses the same yaw, projected extents, scale, and shift as the aligned surface renderer. */
    static List<Point> points(double minX,double minY,double minZ,double maxX,double maxY,double maxZ,double cx,double cy,double cz,double angle,double scale,double shiftX,double shiftY,double depth){return points(minX,minY,minZ,maxX,maxY,maxZ,cx,cy,cz,angle,scale,shiftX,shiftY,depth,false);}
    static List<Point> points(double minX,double minY,double minZ,double maxX,double maxY,double maxZ,double cx,double cy,double cz,double angle,double scale,double shiftX,double shiftY,double depth,boolean mirrored){return points(minX,minY,minZ,maxX,maxY,maxZ,cx,cy,cz,angle,scale,shiftX,shiftY,depth,mirrored,null);}
    static List<Point> points(double minX,double minY,double minZ,double maxX,double maxY,double maxZ,double cx,double cy,double cz,double angle,double scale,double shiftX,double shiftY,double depth,boolean mirrored,TowerProjectionFit.Rect fit){
        double nx=Math.sin(Math.toRadians(angle)),nz=-Math.cos(Math.toRadians(angle)),rx=nz,rz=-nx;
        double left=Double.POSITIVE_INFINITY,right=Double.NEGATIVE_INFINITY,front=Double.NEGATIVE_INFINITY;
        for(double x:new double[]{minX-cx,maxX-cx})for(double z:new double[]{minZ-cz,maxZ-cz}){
            double u=x*rx+z*rz,d=x*nx+z*nz;left=Math.min(left,u);right=Math.max(right,u);front=Math.max(front,d);
        }
        double h=maxY-minY,baseW=right-left,baseH=h,baseLeft=left,baseBottom=minY-cy;
        if(fit!=null){baseLeft+=baseW*fit.left();baseBottom+=baseH*fit.bottom();baseW*=fit.width();baseH*=fit.height();}
        double w=baseW*scale,hh=baseH*scale;
        double imageLeft=baseLeft+(baseW-w)*.5+shiftX,bottom=baseBottom+(baseH-hh)*.5+shiftY,plane=front+depth+.06;
        var out=new ArrayList<Point>(PROFILE.length);
        for(double[] p:PROFILE){double u=imageLeft+(mirrored?1-p[0]:p[0])*w,y=bottom+(1-p[1])*hh;out.add(new Point(cx+rx*u+nx*plane,cy+y,cz+rz*u+nz*plane));}
        return List.copyOf(out);
    }
}
