package uk.bendiebuildstudios.partygames;

import java.util.*;

/** Deterministic, bounded visual-only rhythm ride effects. Timing comes from the supplied chart,
 * not the scoring engine, player inputs, a presumed BPM, or an external music source. */
final class RhythmRideEffects {
    static final int MAX_SPARKS=44;
    private static final long MIN_PULSE_GAP=280,ATTACK_MS=85,DECAY_MS=320;
    private RhythmRideEffects(){}
    static final class Timeline {
        static final Timeline EMPTY=new Timeline(new long[0]);
        private final long[] times;
        private Timeline(long[] times){this.times=times;}
        static Timeline from(Collection<Long> timestamps){
            if(timestamps==null||timestamps.isEmpty())return EMPTY;
            var sorted=new TreeSet<Long>();
            for(Long t:timestamps)if(t!=null&&t>=0&&t<=600_000)sorted.add(t);
            var bounded=new ArrayList<Long>();long prior=-MIN_PULSE_GAP;
            for(long t:sorted){if(t-prior<MIN_PULSE_GAP)continue;bounded.add(t);prior=t;if(bounded.size()>=5000)break;}
            long[] copy=new long[bounded.size()];for(int i=0;i<copy.length;i++)copy[i]=bounded.get(i);
            return new Timeline(copy);
        }
        int size(){return times.length;}
        double pulse(long ms){
            if(ms<0||times.length==0)return 0;
            int i=Arrays.binarySearch(times,ms);if(i>=0)return 1;
            i=-i-1;double p=0;
            if(i>0){long age=ms-times[i-1];if(age<=DECAY_MS)p=1-smooth(age/(double)DECAY_MS);}
            if(i<times.length){long until=times[i]-ms;if(until<=ATTACK_MS)p=Math.max(p,1-smooth(until/(double)ATTACK_MS));}
            return clamp(p);
        }
    }
    record Spark(float x,float y,float z,float size,float length,int color,double approach){}
    private record SparkSeed(float x,float y,float size,int duration,long offset,int rgb){}
    private static final int[] PALETTE={0xff4e8b,0x37dfff,0xa36aff,0xffd94f,0x5df0a0,0x3d8bff,0xff883f};
    private static final SparkSeed[] SPARK_SEEDS=makeSparkSeeds();
    private static SparkSeed[] makeSparkSeeds(){
        var out=new SparkSeed[MAX_SPARKS];
        for(int i=0;i<MAX_SPARKS;i++){
            int side=(i&1)==0?-1:1;double a=random(i*7+11),b=random(i*7+13),c=random(i*7+17);
            int duration=1700+(int)(random(i*7+19)*1800);long offset=(long)(random(i*7+23)*duration);
            out[i]=new SparkSeed(side*(float)(1.85+1.30*a),(float)(-.85+3.5*b),(float)(.025+.035*c),duration,offset,PALETTE[i%PALETTE.length]);
        }
        return out;
    }
    static List<Spark> sparks(long ms,float farZ){
        float far=Math.max(10,Math.min(64,farZ));var out=new ArrayList<Spark>(MAX_SPARKS);
        for(var seed:SPARK_SEEDS){
            double progress=Math.floorMod(ms+seed.offset(),seed.duration())/(double)seed.duration();
            float z=(float)(far-(far-.65)*progress),length=(float)(.30+.72*progress);
            // Fade out at the wrap point, so each streak appears/disappears
            // smoothly rather than jumping from the rider back to the horizon.
            double edge=Math.min(1,Math.min(progress/.08,(1-progress)/.08));
            int alpha=(int)((100+110*Math.sin(Math.PI*progress))*smooth(edge));
            out.add(new Spark(seed.x(),seed.y(),z,seed.size(),length,alpha<<24|seed.rgb(),progress));
        }return List.copyOf(out);
    }
    static int farLight(double pulse,int layer){
        double p=clamp(pulse);
        // Subtle, small light only; no abrupt full-screen flash. Even dense charts never exceed these caps.
        int alpha=(int)Math.round(switch(layer){case 0->25+35*p;case 1->55+40*p;default->150+45*p;});
        int rgb=switch(layer){case 0->0x6db8e8;case 1->0x99d9f2;default->0xe3f5ff;};
        return alpha<<24|rgb;
    }
    static String title(long elapsed){
        if(elapsed>=-3000&&elapsed<0)return Long.toString((-elapsed+999)/1000);
        if(elapsed>=0&&elapsed<700)return "GO!";
        return "";
    }
    private static double random(int seed){long v=(seed*0x9e3779b97f4a7c15L);v^=v>>>30;v*=0xbf58476d1ce4e5b9L;v^=v>>>27;v*=0x94d049bb133111ebL;v^=v>>>31;return (v>>>11)*0x1.0p-53;}
    private static double clamp(double p){return Math.max(0,Math.min(1,p));}
    private static double smooth(double p){p=clamp(p);return p*p*(3-2*p);}
}
