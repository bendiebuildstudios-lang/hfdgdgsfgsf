package uk.bendiebuildstudios.partygames;
import java.util.*;

/** Local-only enforcement presentation. A finite street-edge region is enough to
 * start a response; a spectator already in the road need not first cross it. */
final class ParadeBoundaryResponse {
    static final int CAST_COUNT=3;
    static final double STANDOFF=1.45, MAX_APPROACH=5.5;
    static final long APPROACH_MS=1250, RETURN_MS=1100;
    record Edge(int side,double signed,double x,double y,double z,double nx,double nz,double tx,double tz){}
    record Actor(double x,double y,double z,float yaw,float pitch,float gesture){}
    private Edge anchor;
    private ParadeTimeline.Point target;
    private boolean warning;
    private long entered,returned;
    private List<Actor> atReturn=List.of();
    boolean warning(){return warning;}
    boolean visible(long now){return anchor!=null&&(warning||now-returned<RETURN_MS);}
    void reset(){anchor=null;target=null;warning=false;entered=returned=0;atReturn=List.of();}
    static Edge nearest(List<ParadeTimeline.Point> left,List<ParadeTimeline.Point> right,List<ParadeTimeline.Point> road,ParadeTimeline.Point p){
        Edge best=null;
        for(int side=0;side<2;side++){
            var line=side==0?left:right;
            double signed=ParadeBoundaryGeometry.signed(line,road,p);
            if(!Double.isFinite(signed))continue;
            double bestDist=Double.POSITIVE_INFINITY;Edge candidate=null;
            for(int i=1;i<line.size();i++){
                var a=line.get(i-1);var b=line.get(i);double dx=b.x()-a.x(),dz=b.z()-a.z(),l=Math.hypot(dx,dz);
                if(l<.15)continue;
                double t=((p.x()-a.x())*dx+(p.z()-a.z())*dz)/(l*l);
                if(t<0||t>1)continue;
                double x=a.x()+t*dx,z=a.z()+t*dz,y=a.y()+t*(b.y()-a.y()),d=Math.hypot(p.x()-x,p.z()-z);
                if(d>=bestDist)continue;
                double tx=dx/l,tz=dz/l,nx=-tz,nz=tx;
                // Match the signed classifier normal; at exactly the edge either normal
                // is harmless (no warning until a definite inward classification).
                if(((p.x()-x)*nx+(p.z()-z)*nz)*signed<0){nx=-nx;nz=-nz;}
                bestDist=d;candidate=new Edge(side,signed,x,y,z,nx,nz,tx,tz);
            }
            if(candidate!=null&&(best==null||Math.abs(candidate.signed())<Math.abs(best.signed())))best=candidate;
        }
        return best;
    }
    void update(List<ParadeTimeline.Point> left,List<ParadeTimeline.Point> right,List<ParadeTimeline.Point> road,ParadeTimeline.Point p,long now){
        Edge edge=nearest(left,right,road,p);
        boolean inRoad=edge!=null&&edge.signed()>=ParadeBoundaryGeometry.EPS;
        boolean clearlySafe=edge==null||edge.signed()<=-ParadeBoundaryGeometry.EPS;
        if(warning&&!clearlySafe){
            if(Math.hypot(p.x()-anchor.x(),p.z()-anchor.z())>9&&inRoad){anchor=edge;entered=now;}
            target=p;
        }else if(inRoad){
            anchor=edge;target=p;warning=true;entered=now;atReturn=List.of();
        }else if(warning){
            atReturn=sample(now);warning=false;returned=now;
        }else if(anchor!=null&&now-returned>=RETURN_MS){reset();}
    }
    private static double smooth(double v){v=Math.max(0,Math.min(1,v));return v*v*(3-2*v);}
    private static float face(double x,double z,double tx,double tz){return (float)Math.toDegrees(Math.atan2(x-tx,tz-z));}
    private Actor station(int i){
        double along=(i-1)*1.35;
        double x=anchor.x()-anchor.nx()*.65+anchor.tx()*along,z=anchor.z()-anchor.nz()*.65+anchor.tz()*along;
        return new Actor(x,anchor.y(),z,face(x,z,x+anchor.nx(),z+anchor.nz()),0,0);
    }
    List<Actor> sample(long now){
        if(!visible(now))return List.of();
        List<Actor> out=new ArrayList<>(CAST_COUNT);
        for(int i=0;i<CAST_COUNT;i++){
            Actor station=station(i);
            if(!warning){
                Actor start=atReturn.get(i);double f=smooth((now-returned)/(double)RETURN_MS);
                double x=start.x()+(station.x()-start.x())*f,z=start.z()+(station.z()-start.z())*f;
                out.add(new Actor(x,anchor.y(),z,face(x,z,station.x(),station.z()),0,0));continue;
            }
            double age=Math.max(0,now-entered),along=(i-1)*1.35;
            double goalX=target.x()-anchor.nx()*STANDOFF+anchor.tx()*along,goalZ=target.z()-anchor.nz()*STANDOFF+anchor.tz()*along;
            double dx=goalX-station.x(),dz=goalZ-station.z(),distance=Math.hypot(dx,dz);
            double move=Math.min(MAX_APPROACH,distance);
            double f=smooth((age-i*95)/APPROACH_MS);
            double x=station.x()+(distance>0?dx/distance*move*f:0),z=station.z()+(distance>0?dz/distance*move*f:0);
            // Keep the three stewards in a readable line rather than a rotating ring.
            // Individual actors never step inside the chosen stand-off radius.
            double d=Math.hypot(x-target.x(),z-target.z());
            if(d<STANDOFF){if(d<1e-6){x=target.x()-anchor.nx()*STANDOFF;z=target.z()-anchor.nz()*STANDOFF;}else{x=target.x()+(x-target.x())*STANDOFF/d;z=target.z()+(z-target.z())*STANDOFF/d;}}
            float gesture=(float)(age<APPROACH_MS?.45+.35*Math.sin(age*.014+i):.24+.18*Math.sin(age*.008+i));
            out.add(new Actor(x,anchor.y(),z,face(x,z,target.x(),target.z()),-4,gesture));
        }
        return List.copyOf(out);
    }
}
