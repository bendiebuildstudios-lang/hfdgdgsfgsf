package uk.bendiebuildstudios.partygames;

import java.util.*;

/** Pure path and parade clock math: no world entities, packets or rendering state. */
final class ParadeTimeline {
    static final int MAX_POINTS=256;
    static final double MAX_SEGMENT=512, MAX_LENGTH=1800;
    static final double SPEED=2.65, FINALE_OFFSET=192, MYSTERY_OFFSET=208, TAIL_OFFSET=224, CLEARANCE=7;
    static final long COUNTDOWN_MS=2500;

    record Point(double x,double y,double z) {
        Point {
            if(!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(z)||
                Math.abs(x)>29_999_900||Math.abs(z)>29_999_900||Math.abs(y)>2048)
                throw new IllegalArgumentException("Invalid waypoint");
        }
        double distance(Point p){return Math.sqrt((p.x-x)*(p.x-x)+(p.y-y)*(p.y-y)+(p.z-z)*(p.z-z));}
    }
    record Pose(double x,double y,double z,float yaw) {
        Pose side(double offset,double lift){
            double angle=Math.toRadians(yaw);
            return new Pose(x+Math.cos(angle)*offset,y+lift,z+Math.sin(angle)*offset,yaw);
        }
        Pose local(double side,double lift,double forward){
            var p=side(side,lift);double a=Math.toRadians(yaw);
            return new Pose(p.x-Math.sin(a)*forward,p.y,p.z+Math.cos(a)*forward,yaw);
        }
    }
    static final class Path {
        private final List<Point> points;
        private final double[] cumulative;
        private final double length;
        Path(List<Point> points){
            if(points==null||points.size()<2||points.size()>MAX_POINTS)throw new IllegalArgumentException("Route needs 2–256 waypoints");
            this.points=List.copyOf(points);cumulative=new double[points.size()];
            double total=0;
            for(int i=1;i<points.size();i++){
                Point a=points.get(i-1),b=points.get(i);
                double distance=a.distance(b);
                if(distance<.15||distance>MAX_SEGMENT||Math.hypot(b.x-a.x,b.z-a.z)<.08)
                    throw new IllegalArgumentException("Waypoints must be spaced .15–512 blocks along the street");
                total+=distance;if(total>MAX_LENGTH)throw new IllegalArgumentException("Route exceeds 1800 blocks");
                cumulative[i]=total;
            }
            length=total;
        }
        double length(){return length;}
        List<Point> points(){return points;}
        Pose sample(double distance){
            if(!Double.isFinite(distance)||distance<0||distance>length)return null;
            int index=Arrays.binarySearch(cumulative,distance);
            if(index<0)index=-index-2;
            index=Math.max(0,Math.min(points.size()-2,index));
            Point a=points.get(index),b=points.get(index+1);
            double f=Math.max(0,Math.min(1,(distance-cumulative[index])/(cumulative[index+1]-cumulative[index])));
            float yaw=(float)Math.toDegrees(Math.atan2(-(b.x-a.x),b.z-a.z));
            return new Pose(a.x+(b.x-a.x)*f,a.y+(b.y-a.y)*f,a.z+(b.z-a.z)*f,yaw);
        }
        double speed(){return Math.min(SPEED,Math.max(.6,length/30d));}
        double distanceAt(long elapsedMs,double offset){return elapsedMs*speed()/1000d-offset;}
        Pose atTime(long elapsedMs,double offset){
            if(elapsedMs<0)return null;
            return sample(distanceAt(elapsedMs,offset));
        }
        Pose sampleIncludingTail(double distance){
            if(distance<=length)return sample(distance);
            if(distance>length+CLEARANCE)return null;
            Pose end=sample(length);return end.local(0,0,distance-length);
        }
        long durationMs(){return (long)Math.ceil((length+TAIL_OFFSET+CLEARANCE)/speed()*1000d)+500;}
    }
    record Finale(double progress,double rocketLift,double rocketForward,boolean rocketVisible,
                  boolean buzzVisible,double buzzSide,double buzzLift,double buzzForward,
                  boolean carVisible,double carSide,double carForward,
                  boolean woodyVisible,double woodySide,double woodyLift,double woodyForward,
                  boolean riftVisible,double riftLift){}
    private static double ease(double x){x=Math.max(0,Math.min(1,x));return x*x*(3-2*x);}
    static Finale finale(double progress){
        double p=Math.max(0,Math.min(1,progress));
        double rocketLift=p<.23?12*(1-ease(p/.23)):p<.84?0:14*ease((p-.84)/.13);
        double rocketForward=p<.84?-1.0:-1+4*ease((p-.84)/.13);
        boolean rocketVisible=p<.975;
        boolean buzz=p>=.23&&p<.67;
        double walk=ease((p-.23)/.13),flight=ease((p-.50)/.17);
        double bzSide=1.15+2.0*walk+5.2*flight,bzLift=1.1+7.5*flight,bzForward=-1+2.6*walk+3*flight;
        boolean car=p>=.57&&p<.81;
        double arrive=ease((p-.57)/.18);
        double carSide=-2.8+1.45*arrive,carForward=-11+11*arrive;
        boolean woody=p>=.57&&p<.84;
        double board=ease((p-.75)/.09);
        double woodySide=carSide*(1-board),woodyForward=carForward*(1-board)-1.0*board,woodyLift=.7+.6*board;
        return new Finale(p,rocketLift,rocketForward,rocketVisible,buzz,bzSide,bzLift,bzForward,
            car,carSide,carForward,woody,woodySide,woodyLift,woodyForward,p>=.81&&p<.995,14);
    }
    private static final double[] GROUPS={0,16,32,48,64,82,98,112,128,144,160,176,192,208,224};
    static double groupFraction(double offset){
        int group=0;for(int i=1;i<GROUPS.length;i++)if(offset>=GROUPS[i])group=i;else break;
        return group/(double)(GROUPS.length-1);
    }
    static double entranceDistance(double offset,double extraSpacing){return offset+Math.max(0,extraSpacing)*groupFraction(offset);}
    /** Stretch entrances, not walking speed. The claw and carried vehicle stay in the same group. */
    static double extraSpacing(double mainLength,double fullLength,double speed,long requestedMs){
        double tail=(fullLength+TAIL_OFFSET+CLEARANCE)/speed*1000+500;
        double rocket=(FINALE_OFFSET+mainLength*.975)/speed*1000+22_000;
        double mystery=(MYSTERY_OFFSET+mainLength*.5)/speed*1000+22_000;
        double fromTail=(requestedMs-tail)*speed/1000;
        double fromRocket=(requestedMs-rocket)*speed/1000/groupFraction(FINALE_OFFSET);
        double fromMystery=(requestedMs-mystery)*speed/1000/groupFraction(MYSTERY_OFFSET);
        return Math.max(0,Math.min(fromTail,Math.min(fromRocket,fromMystery)));
    }
    static double routeDistance(long ms,double offset,double mainLength,double speed,boolean loop,long drainMs){
        double raw=ms*speed/1000d-offset;
        if(raw<0||!loop)return raw;
        if(drainMs<0)return raw%mainLength;
        double at=drainMs*speed/1000d-offset;
        if(at<0)return -1;
        return raw-Math.floor(at/mainLength)*mainLength;
    }
    static long reconcileStart(long localStart,long now,long remoteElapsed,boolean fresh){
        if(remoteElapsed<-COUNTDOWN_MS-5000||remoteElapsed>3_600_000)throw new IllegalArgumentException("Invalid parade time");
        long wanted=now-remoteElapsed;
        if(fresh)return wanted;
        // Smooth ordinary relay latency/clock drift, but recover promptly from large skips.
        long difference=wanted-localStart;
        if(Math.abs(difference)>2000)return wanted;
        return localStart+Math.max(-150,Math.min(150,difference));
    }
}
