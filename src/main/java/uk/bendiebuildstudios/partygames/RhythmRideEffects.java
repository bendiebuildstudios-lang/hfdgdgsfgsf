package uk.bendiebuildstudios.partygames;

import java.util.*;

/** Deterministic, bounded visual-only rhythm ride effects. Timing comes from the supplied chart,
 * not the scoring engine, player inputs, a presumed BPM, or an external music source. */
final class RhythmRideEffects {
    static final int MAX_SPARKS=44;
    private static final long MIN_PULSE_GAP=280,ATTACK_MS=85,DECAY_MS=320;
    private RhythmRideEffects(){}
    /** Supported Beat Saber basic lighting event (groups 0..4, color/action 0..12). */
    record LightEvent(long ms,int group,int value,double brightness){
        LightEvent{
            if(ms<0||ms>600_000||group<0||group>4||value<0||value>12||!Double.isFinite(brightness)||brightness<0||brightness>1)
                throw new IllegalArgumentException("Invalid basic light event");
        }
    }
    record LightState(double intensity,int rgb){}
    static final class Timeline {
        static final Timeline EMPTY=new Timeline(new long[0]);
        private final long[] times;
        private final List<LightEvent>[] groups;
        private final int authoredCount;
        private Timeline(long[] times){this.times=times;this.groups=null;this.authoredCount=0;}
        private Timeline(List<LightEvent>[] groups,int count){this.times=new long[0];this.groups=groups;this.authoredCount=count;}
        /** Exact source timestamps, including intro events before the first note. */
        @SuppressWarnings("unchecked")
        static Timeline authored(Collection<LightEvent> events){
            List<LightEvent>[] groups=(List<LightEvent>[])new List<?>[5];
            for(int g=0;g<groups.length;g++)groups[g]=new ArrayList<>();
            int count=0;
            if(events!=null)for(var event:events){
                if(event==null)continue;
                if(count>=5000)break;
                groups[event.group()].add(event);count++;
            }
            for(int g=0;g<groups.length;g++){
                groups[g].sort(Comparator.comparingLong(LightEvent::ms));groups[g]=List.copyOf(groups[g]);
            }
            return new Timeline(groups,count);
        }
        boolean authored(){return groups!=null;}
        /** Authored light effects and the chart-driven fallback are Mega Party exclusives. */
        Timeline forParty(boolean megaParty){return megaParty?this:EMPTY;}
        private LightEvent last(int group,long ms){
            if(groups==null||ms<0)return null;var list=groups[group];
            int lo=0,hi=list.size();while(lo<hi){int mid=(lo+hi)>>>1;if(list.get(mid).ms()<=ms)lo=mid+1;else hi=mid;}
            return lo==0?null:list.get(lo-1);
        }
        private double level(LightEvent event,long ms){
            if(event==null||event.value()==0)return 0;
            int action=(event.value()-1)%4;
            long age=Math.max(0,ms-event.ms());
            // Basic flash/fade events specify occurrence and brightness, not a duration.
            // Keep a bounded, local visual interpretation of the original event semantics.
            double envelope=switch(action){
                case 1->.28+.72*(1-smooth(age/220d)); // flash then steady glow
                case 2->1-smooth(age/500d);          // fade to dark
                default->1;                         // steady on / transition
            };
            return clamp(event.brightness()*envelope);
        }
        private int rgb(LightEvent event){
            if(event==null||event.value()==0)return 0x7db8f0;
            return switch((event.value()-1)/4){case 0->0x529aff;case 1->0xff5b6a;default->0xf3f6ff;};
        }
        /** Independent source light group, with exact timestamp and bounded action envelope. */
        LightState group(int group,long ms){
            if(!authored()||group<0||group>=groups.length)return new LightState(0,0x7db8f0);
            var event=last(group,ms);return new LightState(level(event,ms),rgb(event));
        }
        /** Weighted mix of active source light groups; ambient blue when no group is lit. */
        int tint(long ms){
            if(!authored())return 0x99d9f2;
            double red=0,green=0,blue=0,total=0;
            for(int group=0;group<groups.length;group++){
                var event=last(group,ms);double v=level(event,ms);int c=rgb(event);
                red+=v*((c>>16)&255);green+=v*((c>>8)&255);blue+=v*(c&255);total+=v;
            }
            if(total<=.0001)return 0x7db8f0;
            return ((int)(red/total)<<16)|((int)(green/total)<<8)|(int)(blue/total);
        }
        static Timeline from(Collection<Long> timestamps){
            if(timestamps==null||timestamps.isEmpty())return EMPTY;
            var sorted=new TreeSet<Long>();
            for(Long t:timestamps)if(t!=null&&t>=0&&t<=600_000)sorted.add(t);
            var bounded=new ArrayList<Long>();long prior=-MIN_PULSE_GAP;
            for(long t:sorted){if(t-prior<MIN_PULSE_GAP)continue;bounded.add(t);prior=t;if(bounded.size()>=5000)break;}
            long[] copy=new long[bounded.size()];for(int i=0;i<copy.length;i++)copy[i]=bounded.get(i);
            return new Timeline(copy);
        }
        int size(){return authored()?authoredCount:times.length;}
        double pulse(long ms){
            if(ms<0)return 0;
            if(authored()){double max=0;for(int group=0;group<groups.length;group++)max=Math.max(max,level(last(group,ms),ms));return clamp(max);}
            if(times.length==0)return 0;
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
    /** Tint only the existing small local glow; never a full-screen flashing filter. */
    static int farLight(double pulse,int layer,int tint){
        int base=farLight(pulse,layer),alpha=base>>>24;
        double mix=switch(layer){case 0->.15;case 1->.34;default->.68;};
        int r=(int)(((tint>>16)&255)*(1-mix)+255*mix),g=(int)(((tint>>8)&255)*(1-mix)+255*mix),b=(int)((tint&255)*(1-mix)+255*mix);
        return alpha<<24|r<<16|g<<8|b;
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
