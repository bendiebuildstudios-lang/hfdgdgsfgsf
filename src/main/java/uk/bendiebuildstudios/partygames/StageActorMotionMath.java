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
    private static double envelope(LongToDoubleFunction sample,long t){
        return clamp((sample.applyAsDouble(t-50)+2*sample.applyAsDouble(t)+sample.applyAsDouble(t+50))/4,0,1);
    }
    private static double smooth(double p){p=clamp(p,0,1);return p*p*(3-2*p);}
    /** Source-driven nods: every distinct stressed onset accelerates the head
     * downward and releases upward. No random oscillator; all timing comes
     * from the supplied 50ms envelope. Use absolute aligned event samples so
     * a late joiner and ordinary playback give exactly the same result. */
    static Nod speech(LongToDoubleFunction sample,long time){
        double now=envelope(sample,time);
        double activity=smooth((now-.045)/.30);
        double accent=0,rebound=0;
        long aligned=Math.floorDiv(time,50)*50;
        for(long event=aligned-300;event<=aligned+50;event+=50){
            double e=envelope(sample,event),previous=(envelope(sample,event-100)+envelope(sample,event-50))*.5;
            // Distinguish a new stress from sustained accompaniment/noise.
            double strength=clamp((e-previous-.035)*3.0,0,1)*smooth((e-.08)/.42);
            if(strength<=.001)continue;
            double age=time-event+25; // half-sample alignment, not delayed after a syllable
            double pulse=age<0?0:age<65?smooth(age/65):1-smooth((age-65)/155);
            double back=age<150?0:age<210?smooth((age-150)/60):1-smooth((age-210)/95);
            accent=Math.max(accent,strength*pulse);
            rebound=Math.max(rebound,strength*back);
        }
        double rising=clamp((now-envelope(sample,time-95))*3,-1,1);
        double pitch=2.8*activity+17*accent-4.6*rebound;
        double yaw=4.1*rising*activity+1.8*(accent-rebound);
        return new Nod((float)clamp(pitch,-5,21),(float)clamp(yaw,-5.5,5.5));
    }
    /** When multiple actors are present, only a uniquely authored speaking
     * gesture may claim the shared envelope. Ambiguous overlap stays neutral. */
    static int speaker(boolean[] gesture){
        if(gesture.length==1)return 0;
        int found=-1;
        for(int i=0;i<gesture.length;i++)if(gesture[i]){if(found>=0)return -1;found=i;}
        return found;
    }
    static float stride(double speed){return (float)clamp(speed*.55,0,1.10);}
    static float walkPhase(double travelled){return (float)(Math.max(0,travelled)*5.2);}
}
