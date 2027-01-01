package uk.bendiebuildstudios.partygames;

import java.util.*;

/** World-independent path, themes and sparse 3D render mask for a locally recorded boat route. */
final class SmallWorldPath {
    static final long REFERENCE_DURATION=878602;
    static final double STEP=2.5, HALF_WIDTH=5.25, MASK_RADIUS=6.35;
    static final long BUCKET_MS=10_000;
    static final double DISTANCE_BUCKET=12.0;
    enum Theme {
        LOAD("Welcome",0xffe5bb91,0xffdca677,0xffec93a6),
        DISPATCH("Covered canal",0xff8ebcbe,0xffe7d4a9,0xffdc89b1),
        GREETING("Flower greeting",0xff27243f,0xff33935e,0xfff6b956),
        EUROPE("Storybook Europe",0xff284b50,0xffe96e44,0xffd6a9ef),
        NORTH("Snowy mountains",0xff2a5ca3,0xffeaf9ff,0xff8dcef4),
        PALACE("Onion dome palace",0xff502951,0xffe55587,0xffffc97f),
        MED("Mediterranean gardens",0xffedbe8b,0xffb87851,0xffe7e6c4),
        DROP("Starlight passage",0xff242a50,0xff718abc,0xffe9d9a4),
        ASIA("Japanese lantern garden",0xff20477c,0xffd74855,0xffecb5d4),
        INDIA("Indian palace gardens",0xff174d39,0xffe69b40,0xfff7d991),
        EGYPT("Golden bazaar",0xff4b4034,0xffc3924d,0xfff6d18b),
        OCEANIA("Oceania",0xff214b82,0xff8bcbaa,0xffd998d3),
        LATIN("Mountain festival",0xff226f40,0xffe7a43c,0xffeb86ad),
        NORTH_AM("North America",0xff3c4360,0xffd28a55,0xffeae2a9),
        AFRICA("Emerald jungle",0xff135c35,0xffdb8740,0xffd3cd68),
        AMERICAS("Mountain and prairie",0xff88bacb,0xffc27847,0xfff0d485),
        TROPICAL("Island festival",0xff70bfae,0xffe8a36c,0xfff3d573),
        PACIFIC("Ocean and islands",0xff6ab4d2,0xffdf95be,0xfff5dc9f),
        FINALE("World together",0xff4b3185,0xffebc570,0xfff4b7ee),
        LIFT("Clouds and clockwork",0xff889bcf,0xffd2c48b,0xffeef0d8),
        RETURN("Farewell flowers",0xff29263d,0xff32925c,0xfff0a5cc),
        FAIR("Friendship fair",0xffd1b6e4,0xffe4ab69,0xff87cbb4),
        EXIT("Farewell station",0xffe6ba93,0xffe8d3a3,0xffe49cbf);
        final String title; final int back,trim,accent;
        Theme(String title,int back,int trim,int accent){this.title=title;this.back=back;this.trim=trim;this.accent=accent;}
    }
    record Node(long ms,double x,double y,double z,double distance,double nx,double nz,Theme theme){}
    record Match(int segment,double alpha,double distance,long ms,double error){}
    record Section(int x,int y,int z){}
    static final class Mask {
        private final Map<Long,BitSet> sections;
        private Mask(Map<Long,BitSet> input){sections=Map.copyOf(input);}
        static Mask empty(){return new Mask(Map.of());}
        boolean hidden(int x,int y,int z){BitSet bits=sections.get(key(Math.floorDiv(x,16),Math.floorDiv(y,16),Math.floorDiv(z,16)));return bits!=null&&bits.get(index(x,y,z));}
        Set<Long> keys(){return sections.keySet();}
        List<Section> changed(Mask other){Set<Long> keys=new HashSet<>(sections.keySet());keys.addAll(other.sections.keySet());return keys.stream().filter(k->!Objects.equals(sections.get(k),other.sections.get(k))).map(SmallWorldPath::unpack).toList();}
        int sectionCount(){return sections.size();}
    }
    private final RidePathRecording.Route source;
    private final List<Node> nodes;
    private final Map<Integer,Map<Long,BitSet>> buckets;
    private final Map<Integer,Mask> distanceWindows;
    private final long duration;
    private SmallWorldPath(RidePathRecording.Route source,List<Node> nodes,long duration,Map<Integer,Map<Long,BitSet>> buckets,Map<Integer,Mask> distanceWindows){this.source=source;this.nodes=List.copyOf(nodes);this.duration=duration;this.buckets=Map.copyOf(buckets);this.distanceWindows=Map.copyOf(distanceWindows);}
    RidePathRecording.Route source(){return source;} List<Node> nodes(){return nodes;} long duration(){return duration;}
    double length(){return nodes.getLast().distance();}
    static Theme theme(long ms,long duration){
        long t=Math.max(0,Math.min(REFERENCE_DURATION,Math.round(ms*(double)REFERENCE_DURATION/Math.max(1,duration))));
        if(t<18_000)return Theme.LOAD;
        if(t<40_000)return Theme.DISPATCH;
        if(t<105_000)return Theme.GREETING;
        if(t<133_000)return Theme.NORTH;
        if(t<198_000)return Theme.EUROPE;
        if(t<210_000)return Theme.DROP;
        if(t<240_000)return Theme.PALACE;
        if(t<250_000)return Theme.DROP;
        if(t<295_000)return Theme.ASIA;
        if(t<325_000)return Theme.INDIA;
        if(t<340_000)return Theme.EGYPT;
        if(t<410_000)return Theme.AFRICA;
        if(t<480_000)return Theme.OCEANIA;
        if(t<530_000)return Theme.TROPICAL;
        if(t<585_000)return Theme.LATIN;
        if(t<635_000)return Theme.NORTH_AM;
        if(t<730_000)return Theme.FINALE;
        if(t<780_000)return Theme.LIFT;
        if(t<800_000)return Theme.RETURN;
        return Theme.EXIT;
    }
    private static double dist(RidePathRecording.Sample a,RidePathRecording.Sample b){return Math.sqrt(sq(a.x()-b.x())+sq(a.y()-b.y())+sq(a.z()-b.z()));}
    private static double sq(double x){return x*x;}
    private record Raw(long ms,double x,double y,double z,double distance){}
    static SmallWorldPath build(RidePathRecording.Route route){
        List<RidePathRecording.Sample> all=route.samples();int start=-1,bestStart=-1,bestEnd=-1;
        long best=-1;
        for(int i=0;i<=all.size();i++){
            boolean clean=i<all.size()&&(all.get(i).flags()&RidePathRecording.VEHICLE)!=0&&(all.get(i).flags()&RidePathRecording.BREAK_MASK)==0;
            if(clean){if(start<0)start=i;continue;}
            if(start>=0&&i-start>=2){long duration=all.get(i-1).ms()-all.get(start).ms();if(duration>best){best=duration;bestStart=start;bestEnd=i-1;}}
            start=-1;
        }
        if(bestStart<0||best<1000)throw new IllegalArgumentException("Recording has no continuous mounted boat route.");
        var first=all.get(bestStart);List<Raw> raw=new ArrayList<>();double distance=0;
        raw.add(new Raw(0,first.x(),first.y(),first.z(),0));
        for(int i=bestStart+1;i<=bestEnd;i++){var p=all.get(i);double d=dist(p,all.get(i-1));distance+=d;if(distance>6500||d>40)throw new IllegalArgumentException("Route is too long or discontinuous.");if(d>1e-5)raw.add(new Raw(p.ms()-first.ms(),p.x(),p.y(),p.z(),distance));}
        if(distance<5||raw.size()<2)throw new IllegalArgumentException("Not enough movement in the mounted recording.");
        List<Raw> frames=new ArrayList<>();int j=1;
        for(double d=0;d<distance;d+=STEP){while(j<raw.size()-1&&raw.get(j).distance()<d)j++;Raw a=raw.get(j-1),b=raw.get(j);double f=Math.max(0,Math.min(1,(d-a.distance())/Math.max(1e-6,b.distance()-a.distance())));
            frames.add(new Raw(Math.round(a.ms()+(b.ms()-a.ms())*f),a.x()+(b.x()-a.x())*f,a.y()+(b.y()-a.y())*f,a.z()+(b.z()-a.z())*f,d));}
        Raw end=raw.getLast();if(distance-frames.getLast().distance()<.05)frames.removeLast();frames.add(new Raw(best,end.x(),end.y(),end.z(),distance));
        List<Node> nodes=new ArrayList<>();double lastNx=1,lastNz=0;
        for(int i=0;i<frames.size();i++){Raw p=frames.get(i),a=frames.get(Math.max(0,i-1)),b=frames.get(Math.min(frames.size()-1,i+1));double dx=b.x()-a.x(),dz=b.z()-a.z(),h=Math.hypot(dx,dz);
            if(h>.08){lastNx=dz/h;lastNz=-dx/h;}
            Theme theme=theme(p.ms(),best);nodes.add(new Node(p.ms(),p.x(),p.y(),p.z(),p.distance(),lastNx,lastNz,theme));
        }
        Map<Integer,Map<Long,BitSet>> buckets=new HashMap<>(),distanceBuckets=new HashMap<>();
        for(int i=0;i<nodes.size()-1;i++){
            Node a=nodes.get(i),b=nodes.get(i+1);int steps=Math.max(1,(int)Math.ceil((b.distance()-a.distance())/1.0));
            for(int n=0;n<=steps;n++){double f=n/(double)steps;long ms=Math.round(a.ms()+(b.ms()-a.ms())*f);
                Map<Long,BitSet> mask=buckets.computeIfAbsent((int)(ms/BUCKET_MS),k->new HashMap<>());
                double x=a.x()+(b.x()-a.x())*f,y=a.y()+(b.y()-a.y())*f,z=a.z()+(b.z()-a.z())*f;
                stamp(mask,x,y,z);
                double d=a.distance()+(b.distance()-a.distance())*f;
                stamp(distanceBuckets.computeIfAbsent(distanceBucket(d),k->new HashMap<>()),x,y,z);
            }
        }
        // Precompute immutable contiguous arc-length windows off-thread. A slow
        // boarding/gallery segment still has at least 72 blocks of masked route
        // ahead; a fast descent can't suddenly allocate an oversized time window.
        Map<Integer,Mask> distanceWindows=new HashMap<>();
        for(int current=0;current<=distanceBucket(distance);current++){
            Map<Long,BitSet> merged=new HashMap<>();
            for(int i=current-2;i<=current+6;i++){Map<Long,BitSet> b=distanceBuckets.get(i);if(b!=null)b.forEach((k,v)->merged.compute(k,(key,old)->{if(old==null)return (BitSet)v.clone();old.or(v);return old;}));}
            distanceWindows.put(current,new Mask(merged));
        }
        return new SmallWorldPath(route,nodes,best,buckets,distanceWindows);
    }
    private static void stamp(Map<Long,BitSet> mask,double x,double y,double z){
        int y0=(int)Math.floor(y-2.15),y1=(int)Math.floor(y+6.25);
        for(int gx=(int)Math.floor(x-MASK_RADIUS);gx<=Math.floor(x+MASK_RADIUS);gx++)for(int gz=(int)Math.floor(z-MASK_RADIUS);gz<=Math.floor(z+MASK_RADIUS);gz++){
            if(sq(gx+.5-x)+sq(gz+.5-z)>MASK_RADIUS*MASK_RADIUS)continue;
            for(int gy=y0;gy<=y1;gy++){long k=key(Math.floorDiv(gx,16),Math.floorDiv(gy,16),Math.floorDiv(gz,16));mask.computeIfAbsent(k,v->new BitSet(4096)).set(index(gx,gy,gz));}
        }
    }
    private static long key(int x,int y,int z){return ((long)(x&0x3fffff)<<42)|((long)(z&0x3fffff)<<20)|(y&0xfffffL);}
    private static Section unpack(long k){int x=(int)(k>>42),z=(int)((k>>>20)&0x3fffff),y=(int)(k&0xfffff);return new Section(x,y<<12>>12,z<<10>>10);}
    private static int index(int x,int y,int z){return (Math.floorMod(y,16)<<8)|(Math.floorMod(z,16)<<4)|Math.floorMod(x,16);}
    Mask mask(long time){
        int current=(int)(Math.max(0,time)/BUCKET_MS);Map<Long,BitSet> merged=new HashMap<>();
        // 3D, route-time-windowed render mask. Adjacent stacked levels elsewhere
        // in the 14-minute loop are not hidden just because X/Z overlap.
        for(int i=current-2;i<=current+3;i++){Map<Long,BitSet> b=buckets.get(i);if(b==null)continue;b.forEach((k,v)->merged.compute(k,(key,old)->{if(old==null)return (BitSet)v.clone();old.or(v);return old;}));}
        return new Mask(merged);
    }
    static int distanceBucket(double distance){return (int)Math.floor(Math.max(0,distance)/DISTANCE_BUCKET);}
    Mask maskDistance(double distance){Mask window=distanceWindows.get(distanceBucket(Math.min(length(),distance)));return window==null?Mask.empty():window;}
    Match nearest(double x,double y,double z,int hint,double prior){
        int lo=Math.max(0,hint-3),hi=Math.min(nodes.size()-2,hint+12);
        Match best=null;double quality=Double.POSITIVE_INFINITY;
        for(int i=lo;i<=hi;i++){Node a=nodes.get(i),b=nodes.get(i+1);double dx=b.x()-a.x(),dy=b.y()-a.y(),dz=b.z()-a.z(),len=sq(dx)+sq(dy)+sq(dz);
            double f=len<1e-9?0:Math.max(0,Math.min(1,((x-a.x())*dx+(y-a.y())*dy+(z-a.z())*dz)/len));
            double err=sq(x-a.x()-f*dx)+sq(y-a.y()-f*dy)+sq(z-a.z()-f*dz),d=a.distance()+(b.distance()-a.distance())*f;
            double rank=err+Math.max(0,prior-d-.7)*.10+Math.max(0,d-prior-10)*.13;
            if(rank<quality){quality=rank;best=new Match(i,f,d,Math.round(a.ms()+(b.ms()-a.ms())*f),Math.sqrt(err));}
        }
        return best;
    }
    double startDistance(double x,double y,double z){Node p=nodes.getFirst();return Math.sqrt(sq(x-p.x())+sq(y-p.y())+sq(z-p.z()));}
}
