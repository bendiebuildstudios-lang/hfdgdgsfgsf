package uk.bendiebuildstudios.partygames;
import java.util.function.LongToDoubleFunction;

/** Deterministic, bounded actor motion. Authored cue times/positions are never
 * moved, and soundtrack time remains the only clock. */
final class StageActorMotionMath {
    private StageActorMotionMath(){}
    static double clamp(double x,double a,double b){return Math.max(a,Math.min(b,x));}
    private static double slope(double left,double right){
        if(left==0||right==0||Math.signum(left)!=Math.signum(right))return 0;
        return 2*left*right/(left+right);
    }
    /** Monotone cubic over a cue segment: no overshoot or stop/start between
     * uniformly moving samples. Optional neighbors use the segment slope. */
    static double interpolate(double a,double b,double before,double after,long dt,long dtBefore,long dtAfter,double fraction){
        if(dt<=0)return a;double f=clamp(fraction,0,1),d=(b-a)/dt;
        double m0=dtBefore>0?slope((a-before)/dtBefore,d):0,m1=dtAfter>0?slope(d,(after-b)/dtAfter):0;
        double f2=f*f,f3=f2*f;
        return clamp((2*f3-3*f2+1)*a+(f3-2*f2+f)*dt*m0+(-2*f3+3*f2)*b+(f3-f2)*dt*m1,Math.min(a,b),Math.max(a,b));
    }
    record Nod(float pitch,float yaw){}
    /** A voiced onset produces a down/up emphasis, and sustained speech gets
     * a smaller smooth head movement. Silence has no procedural head wobble. */
    static Nod speech(LongToDoubleFunction sample,long time){
        double now=(sample.applyAsDouble(time-50)+2*sample.applyAsDouble(time)+sample.applyAsDouble(time+50))/4;
        double earlier=(sample.applyAsDouble(time-180)+sample.applyAsDouble(time-120)+sample.applyAsDouble(time-60))/3;
        double later=(sample.applyAsDouble(time+40)+sample.applyAsDouble(time+100)+sample.applyAsDouble(time+160))/3;
        double loud=clamp((now-.06)/.66,0,1),rise=clamp((now-earlier)*2.2,0,1),release=clamp((now-later)*1.4,0,1);
        if(loud==0)return new Nod(0,0);
        float pitch=(float)clamp(4.2*loud+10*rise*loud-5*release*loud,-6,15);
        // Slight yaw follows the onset/release difference rather than a random oscillator.
        float yaw=(float)clamp((rise-release)*loud*4.5,-4.5,4.5);
        return new Nod(pitch,yaw);
    }
    static float stride(double speed){return (float)clamp(speed*.55,0,1.10);}
    static float walkPhase(double travelled){return (float)(Math.max(0,travelled)*5.2);}
}
