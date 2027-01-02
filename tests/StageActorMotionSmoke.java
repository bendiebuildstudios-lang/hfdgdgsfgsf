package uk.bendiebuildstudios.partygames;
import java.nio.file.Files;
import java.nio.file.Path;
public final class StageActorMotionSmoke {
    static void need(boolean ok,String reason){if(!ok)throw new AssertionError(reason);}
    public static void main(String[] args)throws Exception{
        for(int i=0;i<=100;i++){
            double f=i/100d,value=StageActorMotionMath.interpolate(.2,.8,.1,.91,500,500,500,f);
            need(value>=.2&&value<=.8,"No path overshoot");
            double decreasing=StageActorMotionMath.interpolate(.8,.2,.95,.1,500,500,500,f);need(decreasing>=.2&&decreasing<=.8,"No path overshoot on reverse");
        }
        need(StageActorMotionMath.interpolate(.2,.8,.1,.91,500,500,500,0)==.2,"Exact first source cue");
        need(StageActorMotionMath.interpolate(.2,.8,.1,.91,500,500,500,1)==.8,"Exact last source cue");
        var silent=StageActorMotionMath.speech(t->0,1000);need(silent.pitch()==0&&silent.yaw()==0,"Silence remains still");
        var voiced=StageActorMotionMath.speech(t->t>=950&&t<=1120?.9:0,1000);
        need(voiced.pitch()>0&&voiced.pitch()<=21&&Math.abs(voiced.yaw())<=5.5,"Actual envelope onset drives bounded nod");
        need(voiced.equals(StageActorMotionMath.speech(t->t>=950&&t<=1120?.9:0,1000)),"Deterministic sample");
        java.util.function.LongToDoubleFunction two=t->(t>=950&&t<=1120||t>=1450&&t<=1610)?.9:0;
        float maxA=0,maxB=0;for(long t=850;t<1300;t+=10)maxA=Math.max(maxA,StageActorMotionMath.speech(two,t).pitch());
        for(long t=1350;t<1800;t+=10)maxB=Math.max(maxB,StageActorMotionMath.speech(two,t).pitch());
        need(maxA>10&&maxB>10,"Separate source stresses produce visible down/up nods");
        need(StageActorMotionMath.speech(two,1300).pitch()<2,"Nod releases between phrases");
        need(StageActorMotionMath.speech(two,2050).pitch()==0,"No lingering idle nod");
        need(StageActorMotionMath.speaker(new boolean[]{false})==0&&StageActorMotionMath.speaker(new boolean[]{false,true,false})==1&&StageActorMotionMath.speaker(new boolean[]{true,true})==-1&&StageActorMotionMath.speaker(new boolean[]{false,false})==-1,"Unique cue speaker only");
        need(StageActorMotionMath.stride(0)==0&&StageActorMotionMath.stride(1)>0,"Walk only with actual motion");
        need(StageActorMotionMath.walkPhase(2)>StageActorMotionMath.walkPhase(1),"Foot cycle follows distance");
        String folder="src/main/java/uk/bendiebuildstudios/partygames/";
        String stage=Files.readString(Path.of(folder+"PartyStageShow.java")),motion=Files.readString(Path.of(folder+"StageActorMotion.java")),keyframes=Files.readString(Path.of(folder+"StageActorOverrides.java"));
        need(stage.contains("avatar.xRot=motion.pitch()")&&stage.contains("avatar.walkAnimationPos=motion.walkPhase()")&&stage.contains("StageActorMotion.sample(ref,a,ms"),"Native and fallback same pose time");
        need(stage.contains("StageActorOverrides.prepare")&&stage.contains("StageActorOverrides.commands()")&&keyframes.contains("StandardOpenOption.CREATE_NEW"),"Local keyframe workflow no overwrite");
        need(motion.contains("ref.speechAt(time)")&&motion.contains("StageActorMotionMath.speaker(gesture)")&&motion.contains("ref.index(time)"),"Uses actual installed voice envelope and cue time");
        need(stage.contains("VillainsTheatreScenic")&&stage.contains("nativeFrame=new NativeFrame")&&stage.contains("!nativeIds.contains(a.id())"),"Scenic and nonduplicate actor path preserved");
        System.out.println("Stage actor motion: exact cue endpoints, smooth bounded motion, speech timing and scenic merge passed.");
    }
}
