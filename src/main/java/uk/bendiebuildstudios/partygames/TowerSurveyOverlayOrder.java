package uk.bendiebuildstudios.partygames;
import java.util.*;

/** Pure nearest-first overlay geometry ordering. No world reads or writes. */
final class TowerSurveyOverlayOrder {
    private record Ranked(TowerSurveyDelta.Chunk chunk,double edge,double center){}
    private static double square(double x){return x*x;}
    private static double axis(double p,double min,double max){return p<min?min-p:p>max?p-max:0;}
    static double cellDistance(TowerSurveyDelta.Cell c,double x,double y,double z){
        return square(axis(x,c.x(),c.x()+1))+square(axis(y,c.y(),c.y()+1))+square(axis(z,c.z(),c.z()+1));
    }
    static double chunkDistance(TowerSurveyDelta.Chunk c,double x,double y,double z){
        double X=c.cx()*16d,Y=c.cy()*16d,Z=c.cz()*16d;
        return square(axis(x,X,X+16))+square(axis(y,Y,Y+16))+square(axis(z,Z,Z+16));
    }
    private static double far(double p,double min,double max){return Math.max(Math.abs(p-min),Math.abs(p-max));}
    static double chunkFarthest(TowerSurveyDelta.Chunk c,double x,double y,double z){
        double X=c.cx()*16d,Y=c.cy()*16d,Z=c.cz()*16d;
        return square(far(x,X,X+16))+square(far(y,Y,Y+16))+square(far(z,Z,Z+16));
    }
    static List<TowerSurveyDelta.Chunk> chunks(List<TowerSurveyDelta.Chunk> input,double x,double y,double z,double radiusSquared){
        var ranked=new ArrayList<Ranked>();
        for(var c:input){
            double X=c.cx()*16d,Y=c.cy()*16d,Z=c.cz()*16d;
            double near=square(axis(x,X,X+16))+square(axis(y,Y,Y+16))+square(axis(z,Z,Z+16));
            if(near>radiusSquared)continue;
            ranked.add(new Ranked(c,near,square(x-X-8)+square(y-Y-8)+square(z-Z-8)));
        }
        ranked.sort(Comparator.comparingDouble(Ranked::edge).thenComparingDouble(Ranked::center)
            .thenComparingInt(v->v.chunk().cx()).thenComparingInt(v->v.chunk().cy()).thenComparingInt(v->v.chunk().cz()));
        var result=new ArrayList<TowerSurveyDelta.Chunk>(ranked.size());for(var r:ranked)result.add(r.chunk());return result;
    }
    static List<TowerSurveyDelta.Cell> nearestCells(List<TowerSurveyDelta.Cell> cells,double x,double y,double z){
        var result=new ArrayList<>(cells);
        result.sort(Comparator.comparingDouble((TowerSurveyDelta.Cell c)->cellDistance(c,x,y,z))
            .thenComparingInt(TowerSurveyDelta.Cell::x).thenComparingInt(TowerSurveyDelta.Cell::y).thenComparingInt(TowerSurveyDelta.Cell::z));
        return result;
    }
    static int visibleMask(TowerSurveyDelta.Cell c,double x,double y,double z){
        int mask=c.mask();
        if(x>c.x())mask&=~1;if(x<c.x()+1)mask&=~2;
        if(y>c.y())mask&=~4;if(y<c.y()+1)mask&=~8;
        if(z>c.z())mask&=~16;if(z<c.z()+1)mask&=~32;
        return mask;
    }
    private TowerSurveyOverlayOrder(){}
}
