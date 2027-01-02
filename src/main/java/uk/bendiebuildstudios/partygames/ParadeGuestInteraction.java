package uk.bendiebuildstudios.partygames;
import java.util.*;

/** Pure, local guest interaction scheduler. It never changes a route, a cast
 * position or shared show time. Several nearby actors can acknowledge a guest
 * without the whole procession turning in unison. */
final class ParadeGuestInteraction {
    static final int MAX_WAVES=3, MAX_GAZES=6;
    static final long WAVE_MS=2300, REPEAT_MS=6500, STAGGER_MS=420;
    record Candidate(String key,double distance,float baseYaw,float targetYaw,float basePitch,float targetPitch,boolean deck,boolean aimed){}
    record Pose(float bodyYaw,float headYaw,float pitch,float wave,float wavePhase,boolean rightArm){}
    private final Map<String,Long> waves=new HashMap<>(),lastWave=new HashMap<>(),seenAt=new HashMap<>();
    private long nextWave,lastNow=Long.MIN_VALUE;
    void reset(){waves.clear();lastWave.clear();seenAt.clear();nextWave=0;lastNow=Long.MIN_VALUE;}
    static boolean eligible(String key,boolean clubhouse){
        if(key.startsWith("boundary_cast_")||key.startsWith("club_")||key.equals("buzz")||key.equals("woody"))return false;
        return key.startsWith("lead_")||key.startsWith("interlude_")||key.startsWith("cast_")||key.startsWith("tail_")||key.startsWith("ship_")||key.equals("jack_sparrow")||key.equals("walt")||key.equals("mickey")&&!clubhouse;
    }
    static boolean deck(String key){return key.startsWith("ship_")||key.equals("jack_sparrow");}
    private static double smooth(double x){x=Math.max(0,Math.min(1,x));return x*x*(3-2*x);}
    static float delta(float to,float from){float x=(to-from)%360;return x>180?x-360:x< -180?x+360:x;}
    static float clamp(float v,float lo,float hi){return Math.max(lo,Math.min(hi,v));}
    static float waveWeight(long age){
        if(age<0||age>=WAVE_MS)return 0;
        return (float)Math.min(smooth(age/280d),smooth((WAVE_MS-age)/420d));
    }
    static float decorativeWave(long ms,String key,double distance){
        if(distance<1.4||distance>8.5)return 0;
        long phase=Math.floorMod(ms+(long)Math.floorMod(key.hashCode(),4000),4800);
        return waveWeight(phase);
    }
    Map<String,Pose> update(List<Candidate> candidates,long now,boolean requested){
        if(lastNow!=Long.MIN_VALUE&&now<lastNow-500){reset();}
        lastNow=now;
        var list=candidates.stream().filter(c->Double.isFinite(c.distance)&&c.distance>=1.4&&c.distance<=8.5)
            .sorted(Comparator.comparingInt((Candidate c)->requested&&c.aimed?0:waves.containsKey(c.key)?1:2).thenComparingDouble(Candidate::distance).thenComparing(Candidate::key)).limit(MAX_GAZES).toList();
        var ids=new HashSet<String>();for(var c:list)ids.add(c.key);
        waves.entrySet().removeIf(e->now-e.getValue()>=WAVE_MS||now<e.getValue()||!ids.contains(e.getKey()));
        seenAt.keySet().retainAll(ids);
        lastWave.entrySet().removeIf(e->now-e.getValue()>REPEAT_MS*3||now<e.getValue());
        for(var c:list)seenAt.putIfAbsent(c.key,now);
        if(requested){
            for(var c:list)if(c.aimed&&!waves.containsKey(c.key)&&waves.size()<MAX_WAVES&&now-lastWave.getOrDefault(c.key,now-REPEAT_MS)>=1200){
                waves.put(c.key,now);lastWave.put(c.key,now);nextWave=now+STAGGER_MS;break;
            }
        }
        if(now>=nextWave&&waves.size()<MAX_WAVES)for(var c:list){
            if(waves.containsKey(c.key)||now-lastWave.getOrDefault(c.key,now-REPEAT_MS)<REPEAT_MS)continue;
            waves.put(c.key,now);lastWave.put(c.key,now);nextWave=now+STAGGER_MS;break;
        }
        Map<String,Pose> result=new HashMap<>();
        for(var c:list){
            float gaze=(float)(smooth((now-seenAt.get(c.key))/300d)*smooth((8.5-c.distance)/1.25));
            long age=waves.containsKey(c.key)?now-waves.get(c.key):-1;float wave=waveWeight(age),phase=age<0?0:(float)Math.sin(age*.014);
            float turn=delta(c.targetYaw,c.baseYaw);
            float body=clamp(turn*(c.deck?.30f:.48f),c.deck?-32f:-63f,c.deck?32f:63f)*gaze;
            float head=clamp(turn-body,-72,72)*gaze;
            float pitch=c.basePitch+(clamp(c.targetPitch,-24,36)-c.basePitch)*gaze;
            result.put(c.key,new Pose(c.baseYaw+body,head,pitch,wave,phase,turn<=0));
        }
        return Map.copyOf(result);
    }
}
