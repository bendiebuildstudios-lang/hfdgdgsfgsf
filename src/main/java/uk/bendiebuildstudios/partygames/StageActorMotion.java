package uk.bendiebuildstudios.partygames;

import java.util.*;

/** Samples each actor at the existing stage clock. Motion is deterministic
 * for the installed variant, not client wall-clock or frame-rate dependent. */
final class StageActorMotion {
    private StageActorMotion(){}
    record Sample(StageShowFrames.Actor actor,float pitch,float headYaw,float stride,float walkPhase,boolean leftUp,boolean rightUp){}
    private record Cache(StageShowFrames.Data data,double width,double depth,long generation,Map<String,double[]> path){}
    private static volatile Cache cached;
    private static StageShowFrames.Actor find(List<StageShowFrames.Actor> actors,String id){for(var a:actors)if(a.id().equals(id))return a;return null;}
    private static StageShowFrames.Actor position(StageShowFrames.Data ref,long time,String id,StageShowFrames.Actor fallback){
        int i=ref.index(time);var cue=ref.cues().get(i);var a=find(cue.actors(),id);if(a==null)return fallback;
        var pair=ref.pair(time);var b=find(pair.b().actors(),id);
        var base=StageShowFrames.actorAt(a,pair.b().actors(),pair.fraction());
        double x=base.x(),y=base.y(),z=base.z();
        if(b!=null&&pair.a()!=pair.b()){
            var before=i>0?find(ref.cues().get(i-1).actors(),id):null;
            var after=i+2<ref.cues().size()?find(ref.cues().get(i+2).actors(),id):null;
            long dt=pair.b().t()-pair.a().t(),db=before==null?0:cue.t()-ref.cues().get(i-1).t(),da=after==null?0:ref.cues().get(i+2).t()-pair.b().t();
            double f=pair.fraction();
            x=StageActorMotionMath.interpolate(a.x(),b.x(),before==null?a.x():before.x(),after==null?b.x():after.x(),dt,db,da,f);
            y=StageActorMotionMath.interpolate(a.y(),b.y(),before==null?a.y():before.y(),after==null?b.y():after.y(),dt,db,da,f);
            z=StageActorMotionMath.interpolate(a.z(),b.z(),before==null?a.z():before.z(),after==null?b.z():after.z(),dt,db,da,f);
        }
        var k=StageActorOverrides.at(id,time);
        return new StageShowFrames.Actor(base.id(),base.role(),k.x()==null?x:k.x(),k.y()==null?y:k.y(),k.z()==null?z:k.z(),k.yaw()==null?base.yaw():k.yaw(),base.color(),base.headColor(),base.armsUp(),base.height());
    }
    private static double distance(StageShowFrames.Actor a,StageShowFrames.Actor b,double width,double depth){return Math.hypot((a.x()-b.x())*.92*width,(a.z()-b.z())*.92*depth);}
    private static synchronized Cache cache(StageShowFrames.Data ref,double width,double depth){
        long gen=StageActorOverrides.generation();Cache c=cached;if(c!=null&&c.data()==ref&&c.width()==width&&c.depth()==depth&&c.generation()==gen)return c;
        Map<String,double[]> paths=new HashMap<>();Map<String,StageShowFrames.Actor> previous=Map.of();
        for(int i=0;i<ref.cues().size();i++){
            var cue=ref.cues().get(i);Map<String,StageShowFrames.Actor> next=new HashMap<>();
            for(var a:cue.actors()){
                var p=position(ref,cue.t(),a.id(),a);double[] path=paths.computeIfAbsent(a.id(),id->new double[ref.cues().size()]);
                var old=previous.get(a.id());path[i]=old==null||i==0?0:path[i-1]+distance(old,p,width,depth);next.put(a.id(),p);
            }
            previous=next;
        }
        c=new Cache(ref,width,depth,gen,Map.copyOf(paths));cached=c;return c;
    }
    static Sample sample(StageShowFrames.Data ref,StageShowFrames.Actor fallback,long ms,double width,double depth){
        var actor=position(ref,ms,fallback.id(),fallback);var pair=ref.pair(ms);
        var key=StageActorOverrides.at(actor.id(),ms);
        Map<Long,Double> voiceSamples=new HashMap<>();
        var voice=StageActorMotionMath.speech(t->voiceSamples.computeIfAbsent(t,time->{
            if(time<0||time>ref.durationMs())return 0d;
            var cue=ref.pair(time).a().actors();
            boolean[] gesture=new boolean[cue.size()];
            for(int i=0;i<gesture.length;i++)gesture[i]=cue.get(i).armsUp();
            int speaker=StageActorMotionMath.speaker(gesture);
            return speaker>=0&&cue.get(speaker).id().equals(actor.id())?(double)ref.speechAt(time):0d;
        }),ms);
        // A late joiner or host clock correction samples the same exact pose.
        long lo=Math.max(0,ms-45),hi=Math.min(ref.durationMs(),ms+45);
        var previous=position(ref,lo,actor.id(),actor);var next=position(ref,hi,actor.id(),actor);
        double speed=distance(previous,next,width,depth)*1000/Math.max(1,hi-lo);
        int index=ref.index(ms);double[] prefix=cache(ref,width,depth).path().get(actor.id());
        var base=position(ref,pair.a().t(),actor.id(),actor);double travelled=(prefix==null?0:prefix[index])+distance(base,actor,width,depth);
        float stride=StageActorMotionMath.stride(speed),phase=StageActorMotionMath.walkPhase(travelled);
        float pitch=key.headPitch()==null?voice.pitch():key.headPitch().floatValue(),yaw=key.headYaw()==null?voice.yaw():key.headYaw().floatValue();
        return new Sample(actor,pitch,yaw,stride,phase,key.leftUp()==null?actor.armsUp():key.leftUp(),key.rightUp()==null?actor.armsUp():key.rightUp());
    }
}
