package uk.bendiebuildstudios.partygames;
import java.util.List;

/** Render-only corridor limits and dirty ranges; bounds include a block margin
 * beyond the rotated virtual stage, including the extended rear track. */
final class RideStageGeometry {
    static final double SIDE=34,REAR=-18,FRONT=68,LOW=-5,HIGH=20;
    private RideStageGeometry(){}
    static List<NightShowHideBounds> dirtyRanges(double x,double y,double z,double sin,double cos){
        double minX=x,maxX=x,minZ=z,maxZ=z;
        for(double side:new double[]{-SIDE-1,SIDE+1})for(double forward:new double[]{REAR-1,FRONT+1}){
            double X=x+side*cos-forward*sin,Z=z+side*sin+forward*cos;
            minX=Math.min(minX,X);maxX=Math.max(maxX,X);minZ=Math.min(minZ,Z);maxZ=Math.max(maxZ,Z);
        }
        int loX=(int)Math.floor(minX),hiX=(int)Math.floor(maxX),loZ=(int)Math.floor(minZ),hiZ=(int)Math.floor(maxZ);
        int split=(int)Math.floor(y+7);
        var low=new NightShowHideBounds(loX,(int)Math.floor(y+LOW-1),loZ,hiX,split,hiZ);
        var high=new NightShowHideBounds(loX,split+1,loZ,hiX,(int)Math.ceil(y+HIGH+1),hiZ);
        return List.of(low,high);
    }
    static boolean contains(double side,double dy,double forward,double sideMargin,double yMargin,double forwardMargin){
        return Math.abs(side)<=SIDE+sideMargin&&dy>=LOW-yMargin&&dy<=HIGH+yMargin&&forward>=REAR-forwardMargin&&forward<=FRONT+forwardMargin;
    }
}
