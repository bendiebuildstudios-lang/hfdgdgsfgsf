package uk.bendiebuildstudios.partygames;

import java.util.*;

/** Pure slab/stair geometry; shape boxes are local block coordinates. */
final class TowerPartialGeometry {
    record Box(double x,double y,double z,double X,double Y,double Z){
        Box{if(!Double.isFinite(x+y+z+X+Y+Z)||x<0||y<0||z<0||X>1||Y>1||Z>1||X<=x||Y<=y||Z<=z)throw new IllegalArgumentException("Invalid partial block box");}
        double min(int axis){return axis==0?x:axis==1?y:z;}
        double max(int axis){return axis==0?X:axis==1?Y:Z;}
    }
    static final List<Box> FULL=List.of(new Box(0,0,0,1,1,1)),AIR=List.of();
    static boolean full(List<Box> boxes){return boxes.size()==1&&boxes.get(0).equals(FULL.get(0));}
    record Hit(double t,int nx,int ny,int nz){}
    static Hit hit(List<Box> boxes,int x,int y,int z,TowerPerspectiveProjection.Vec origin,TowerPerspectiveProjection.Vec direction,double start,double end){
        double[] o={origin.x()-x,origin.y()-y,origin.z()-z},d={direction.x(),direction.y(),direction.z()};Hit best=null;
        for(Box box:boxes){
            double near=Double.NEGATIVE_INFINITY,far=Double.POSITIVE_INFINITY;int axis=-1;
            for(int i=0;i<3;i++){
                if(Math.abs(d[i])<1e-9){if(o[i]<box.min(i)||o[i]>box.max(i)){far=Double.NEGATIVE_INFINITY;break;}continue;}
                double a=(box.min(i)-o[i])/d[i],b=(box.max(i)-o[i])/d[i],n=Math.min(a,b),f=Math.max(a,b);
                if(n>near){near=n;axis=i;}far=Math.min(far,f);
                if(far<near)break;
            }
            if(axis<0||far<near||far<start-1e-6||near>end+1e-6||near>far)continue;
            double t=Math.max(start,near);if(best!=null&&t>=best.t())continue;
            int normal=d[axis]>0?-1:1;best=new Hit(t,axis==0?normal:0,axis==1?normal:0,axis==2?normal:0);
        }return best;
    }
    /** Center and two half-widths on the true outward plane. The envelope
     * partitions projected shape coordinates into disjoint visible rectangles. */
    record Patch(double x,double y,double z,double halfU,double halfV){
        TowerPerspectiveProjection.Vec center(TowerPerspectiveProjection.Face f){return new TowerPerspectiveProjection.Vec(f.x()+x,f.y()+y,f.z()+z);}
    }
    static List<Patch> patches(List<Box> boxes,TowerPerspectiveProjection.Face f){
        int axis=f.nx()!=0?0:f.ny()!=0?1:2,sign=axis==0?f.nx():axis==1?f.ny():f.nz();
        int u=axis==0?2:0,v=axis==1?2:1;
        var us=new TreeSet<Double>();var vs=new TreeSet<Double>();for(Box b:boxes){us.add(b.min(u));us.add(b.max(u));vs.add(b.min(v));vs.add(b.max(v));}
        var U=new ArrayList<>(us);var V=new ArrayList<>(vs);var out=new ArrayList<Patch>();
        for(int i=0;i+1<U.size();i++)for(int j=0;j+1<V.size();j++){
            double l=U.get(i),r=U.get(i+1),b=V.get(j),t=V.get(j+1),m=(l+r)*.5,n=(b+t)*.5;
            double plane=sign>0?Double.NEGATIVE_INFINITY:Double.POSITIVE_INFINITY;
            for(Box q:boxes)if(m>q.min(u)-1e-9&&m<q.max(u)+1e-9&&n>q.min(v)-1e-9&&n<q.max(v)+1e-9)plane=sign>0?Math.max(plane,q.max(axis)):Math.min(plane,q.min(axis));
            if(!Double.isFinite(plane))continue;
            double[] c=new double[3];c[axis]=plane;c[u]=m;c[v]=n;
            out.add(new Patch(c[0],c[1],c[2],(r-l)*.5,(t-b)*.5));
        }
        return List.copyOf(out);
    }
    private TowerPartialGeometry(){}
}
