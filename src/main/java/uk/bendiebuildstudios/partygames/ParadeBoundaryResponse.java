package uk.bendiebuildstudios.partygames;
import java.util.*;

/** Client-only cast response: six evenly spaced stewards form a complete ring
 * around a spectator in the marked parade street. Nothing collides or moves
 * the actual player. Sidewalk classification remains shared with zone preview. */
final class ParadeBoundaryResponse {
    static final int CAST_COUNT=6;
    static final double STANDOFF=1.75;
    static final long APPROACH_MS=1350, RETURN_MS=1250;
    private static final long FOLLOW_MS=75;
    record Edge(int side,double signed,double x,double y,double z,double nx,double nz,double tx,double tz){}
    record Actor(double x,double y,double z,float yaw,float pitch,float gesture){}
    private Edge anchor,lastRoadEdge;
    private ParadeTimeline.Point target,previousTarget;
    private boolean warning;
    private long entered,returned,targetAt,approachDuration;
    private List<Actor> starts=List.of(),atReturn=List.of();
    boolean warning(){return warning;}
    boolean visible(long now){return anchor!=null&&(warning||now-returned<RETURN_MS);}
    void reset(){anchor=lastRoadEdge=null;target=previousTarget=null;warning=false;entered=returned=targetAt=0;approachDuration=APPROACH_MS;starts=atReturn=List.of();}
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
            // Use the actual current street grade, not player jumping height.
            if(inRoad)lastRoadEdge=edge;
            previousTarget=center(now);target=new ParadeTimeline.Point(p.x(),lastRoadEdge.y(),p.z());targetAt=now;
        }else if(inRoad){
            // Re-entry during release continues from the existing actors.
            List<Actor> old=visible(now)?sample(now):List.of();
            anchor=lastRoadEdge=edge;target=previousTarget=new ParadeTimeline.Point(p.x(),edge.y(),p.z());targetAt=entered=now;
            warning=true;atReturn=List.of();
            if(old.size()==CAST_COUNT)starts=old;else{var a=new ArrayList<Actor>(CAST_COUNT);for(int i=0;i<CAST_COUNT;i++)a.add(station(i));starts=List.copyOf(a);}
            double far=0;for(var a:starts)far=Math.max(far,Math.hypot(a.x()-p.x(),a.z()-p.z()));
            approachDuration=Math.max(APPROACH_MS,Math.min(3750,(long)(far*220)));
        }else if(warning){
            atReturn=sample(now);warning=false;returned=now;
            // Release to the edge on the safe side actually reached. If the
            // player left the finite corridor altogether, use the last road edge.
            anchor=edge==null?lastRoadEdge:edge;
        }else if(anchor!=null&&now-returned>=RETURN_MS){reset();}
    }
    private static double smooth(double v){v=Math.max(0,Math.min(1,v));return v*v*(3-2*v);}
    private static float face(double x,double z,double tx,double tz){return (float)Math.toDegrees(Math.atan2(x-tx,tz-z));}
    private static double angleDelta(double from,double to){return Math.atan2(Math.sin(to-from),Math.cos(to-from));}
    private ParadeTimeline.Point center(long now){
        double f=smooth((now-targetAt)/(double)FOLLOW_MS);
        return new ParadeTimeline.Point(previousTarget.x()+(target.x()-previousTarget.x())*f,previousTarget.y()+(target.y()-previousTarget.y())*f,previousTarget.z()+(target.z()-previousTarget.z())*f);
    }
    private Actor station(int i){
        double along=(i-(CAST_COUNT-1)*.5)*1.05;
        double x=anchor.x()-anchor.nx()*.78+anchor.tx()*along,z=anchor.z()-anchor.nz()*.78+anchor.tz()*along;
        return new Actor(x,anchor.y(),z,face(x,z,x+anchor.nx(),z+anchor.nz()),0,0);
    }
    List<Actor> sample(long now){
        if(!visible(now))return List.of();
        List<Actor> out=new ArrayList<>(CAST_COUNT);
        ParadeTimeline.Point c=warning?center(now):null;
        for(int i=0;i<CAST_COUNT;i++){
            Actor station=station(i);
            if(!warning){
                Actor start=atReturn.get(i);double f=smooth((now-returned)/(double)RETURN_MS);
                double x=start.x()+(station.x()-start.x())*f,y=start.y()+(station.y()-start.y())*f,z=start.z()+(station.z()-start.z())*f;
                float yaw=f>.99?station.yaw():face(x,z,station.x(),station.z());
                out.add(new Actor(x,y,z,yaw,0,0));continue;
            }
            long age=Math.max(0,now-entered);
            // The station order wraps around both sides of the rider, with
            // exact 60-degree spacing once approach finishes. Polar approach
            // avoids cutting the path straight through the player's body.
            double goal=(i-(CAST_COUNT-1)*.5)*Math.PI*2/CAST_COUNT;
            Actor start=starts.get(i);double dx=start.x()-c.x(),dz=start.z()-c.z();
            double radial=-(dx*anchor.nx()+dz*anchor.nz()),along=dx*anchor.tx()+dz*anchor.tz();
            double initialAngle=Math.atan2(along,radial),initialRadius=Math.max(STANDOFF,Math.hypot(dx,dz));
            double f=smooth((age-i*55)/(double)approachDuration),theta=initialAngle+angleDelta(initialAngle,goal)*f,distance=initialRadius+(STANDOFF-initialRadius)*f;
            double x=c.x()-anchor.nx()*distance*Math.cos(theta)+anchor.tx()*distance*Math.sin(theta);
            double z=c.z()-anchor.nz()*distance*Math.cos(theta)+anchor.tz()*distance*Math.sin(theta);
            double y=start.y()+(c.y()-start.y())*f;
            float gesture=(float)(age<approachDuration?.40+.20*Math.sin(age*.012+i):.20+.12*Math.sin(age*.006+i));
            out.add(new Actor(x,y,z,face(x,z,c.x(),c.z()),0,gesture));
        }
        return List.copyOf(out);
    }
}
