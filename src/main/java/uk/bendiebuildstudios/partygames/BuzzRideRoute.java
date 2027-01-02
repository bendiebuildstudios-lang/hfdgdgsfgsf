package uk.bendiebuildstudios.partygames;

import java.util.ArrayList;
import java.util.List;

/** Pure, local path tracking for the recorded second Mania ride. */
final class BuzzRideRoute {
    static final double START_RADIUS=8, MAX_DRIFT=6;
    static final long MIN_DURATION=4_000;
    record Frame(long ms,double x,double y,double z,float yaw){}
    record Match(Frame frame,double error){}
    private record Run(int start,int end,long duration){}
    private final List<Frame> frames;
    private final boolean mounted;
    private BuzzRideRoute(List<Frame> frames,boolean mounted){this.frames=List.copyOf(frames);this.mounted=mounted;}
    boolean mounted(){return mounted;}
    long duration(){return frames.getLast().ms();}
    Frame first(){return frames.getFirst();}
    static BuzzRideRoute build(RidePathRecording.Route recording){
        var samples=recording.samples();Run run=longest(samples,true);boolean mounted=run!=null&&run.duration>=MIN_DURATION;
        if(!mounted)run=longest(samples,false);
        if(run==null||run.duration<MIN_DURATION)throw new IllegalArgumentException("Record at least four continuous seconds of the Buzz ride.");
        long zero=samples.get(run.start).ms();var frames=new ArrayList<Frame>();double length=0;
        for(int i=run.start;i<=run.end;i++){
            var p=samples.get(i);if(i>run.start){var q=samples.get(i-1);length+=Math.sqrt(sq(p.x()-q.x())+sq(p.y()-q.y())+sq(p.z()-q.z()));}
            if(i==run.start||i==run.end||p.ms()-zero-frames.getLast().ms()>=150)frames.add(new Frame(p.ms()-zero,p.x(),p.y(),p.z(),p.yaw()));
        }
        if(length<2||frames.size()<2)throw new IllegalArgumentException("Not enough movement in the recorded Buzz ride.");
        return new BuzzRideRoute(frames,mounted);
    }
    private static Run longest(List<RidePathRecording.Sample> samples,boolean mounted){
        Run best=null;int start=-1;
        for(int i=0;i<=samples.size();i++){
            boolean valid=i<samples.size()&&(samples.get(i).flags()&RidePathRecording.BREAK_MASK)==0&&(!mounted||(samples.get(i).flags()&RidePathRecording.VEHICLE)!=0);
            if(valid){if(start<0)start=i;continue;}
            if(start>=0&&i-start>=2){var run=new Run(start,i-1,samples.get(i-1).ms()-samples.get(start).ms());if(best==null||run.duration>best.duration)best=run;}
            start=-1;
        }
        return best;
    }
    private static double sq(double d){return d*d;}
    private static double clamp(double d,double lo,double hi){return Math.max(lo,Math.min(hi,d));}
    private int segment(long ms){int lo=0,hi=frames.size()-1;while(lo+1<hi){int m=(lo+hi)>>>1;if(frames.get(m).ms()<=ms)lo=m;else hi=m;}return lo;}
    private static Frame interpolate(Frame a,Frame b,double f){return new Frame(Math.round(a.ms+(b.ms-a.ms)*f),a.x+(b.x-a.x)*f,a.y+(b.y-a.y)*f,a.z+(b.z-a.z)*f,RidePathRecording.wrapYaw(a.yaw+RidePathRecording.wrapYaw(b.yaw-a.yaw)*(float)f));}
    Frame at(long ms){int i=segment(ms);Frame a=frames.get(i),b=frames.get(i+1);return interpolate(a,b,clamp((ms-a.ms)/(double)(b.ms-a.ms),0,1));}
    double startDistance(double x,double y,double z){Frame a=first();return Math.sqrt(sq(x-a.x)+sq(y-a.y)+sq(z-a.z));}
    Match nearest(double x,double y,double z,long prior,long expected){
        prior=Math.max(0,Math.min(duration(),prior));expected=Math.max(prior,Math.min(duration(),expected));long max=Math.min(duration(),prior+12_000);
        Match result=null;double quality=Double.POSITIVE_INFINITY;
        for(int i=segment(prior);i<=segment(max);i++){
            Frame a=frames.get(i),b=frames.get(i+1);double dt=b.ms-a.ms,dx=b.x-a.x,dy=b.y-a.y,dz=b.z-a.z,len=sq(dx)+sq(dy)+sq(dz);
            double f=len<1e-10?(expected-a.ms)/dt:((x-a.x)*dx+(y-a.y)*dy+(z-a.z)*dz)/len;
            f=clamp(f,Math.max(0,(prior-a.ms)/dt),Math.min(1,(max-a.ms)/dt));Frame p=interpolate(a,b,f);
            double err=sq(x-p.x)+sq(y-p.y)+sq(z-p.z),rank=err+.04*sq((p.ms-expected)/1000d);
            if(rank<quality){quality=rank;result=new Match(p,Math.sqrt(err));}
        }
        return result;
    }
    long galleryTime(long routeMs,long galleryDuration){return Math.round(clamp((double)routeMs/duration(),0,1)*galleryDuration);}
}
