package uk.bendiebuildstudios.partygames;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Optional, visually-authored fireworks cue sheet for the Tower show.
 * MPV1 has no per-point type; never infer a firework from brightness, point
 * speed, color or density. Only explicitly labelled frame/point indices move
 * out of the drone layer. Authored bursts are independently timed visual
 * particle effects, never real-world fireworks/hardware or audio.
 */
final class NightShowFireworks {
    private NightShowFireworks(){}
    private static final int MAX_CUES=320,MAX_LABELS=NightShowFrames.MAX_FRAMES*NightShowFrames.MAX_POINTS;
    private static final int MAX_SPARKS=800;
    private static final String HEADER="NIGHTSHOW_FIREWORKS_V1";
    enum Shape {SPHERE,FAN,COMETS}
    record Spark(float x,float y,float tailX,float tailY,int color,int alpha,float radius){}
    record Point(short x,short y,int color){}
    record Burst(long start,int duration,float x,float y,float radius,int count,int color,Shape shape){}
    record Label(int frame,int point){}
    record Region(long firstMs,long lastMs,int minX,int minY,int maxX,int maxY){}
    record Sheet(List<Label> labels,List<Region> regions,List<Burst> bursts){}
    record Loaded(NightShowFrames.Data raw,NightShowFrames.Data drones,Track track){}
    static final class Track {
        static final Track EMPTY=new Track(200,List.of(),List.of());
        final int period;
        final List<List<Point>> frames;
        final List<Burst> bursts;
        Track(int period,List<List<Point>> frames,List<Burst> bursts){
            this.period=period;this.frames=List.copyOf(frames);this.bursts=List.copyOf(bursts);
        }
        boolean empty(){return frames.isEmpty()&&bursts.isEmpty();}
        int classifiedCount(int frame){return frame<0||frame>=frames.size()?0:frames.get(frame).size();}
        List<Spark> sample(long ms){
            if(ms<0||empty())return List.of();
            var out=new ArrayList<Spark>();
            if(!frames.isEmpty()){
                int n=(int)Math.min(frames.size()-1,ms/period);
                double f=(ms%period)/(double)period;
                // Untethered spark flashes use the source position and crossfade
                // each half-frame; there is no drone-style greedy matching.
                int index=f<.5?n:Math.min(frames.size()-1,n+1);
                int alpha=(int)Math.round(255*(f<.5?1-2*f:2*f-1));
                for(Point q:frames.get(index))if(alpha>4)out.add(new Spark(q.x,q.y,q.x,q.y-11,q.color,alpha,2.8f));
            }
            for(Burst b:bursts){
                if(out.size()>=MAX_SPARKS)break;
                double u=(ms-b.start)/(double)b.duration;if(u<0||u>=1)continue;
                for(int i=0;i<b.count&&out.size()<MAX_SPARKS;i++){
                    double theta=(i+.5)*Math.PI*2/b.count;
                    double decay=(1-u)*(1-u),ease=1-decay;
                    double ax=Math.cos(theta),ay=Math.sin(theta),r=b.radius;
                    if(b.shape==Shape.FAN){double fan=(i+.5)/b.count;ax=(fan-.5)*1.55;ay=.92+.25*Math.cos((fan-.5)*Math.PI);}
                    if(b.shape==Shape.COMETS){double fan=(i+.5)/b.count;ax=(fan-.5)*.85;ay=1.12-.12*Math.abs(fan-.5);}
                    float x=(float)(b.x+ax*r*ease),y=(float)(b.y+ay*r*ease-r*.24*u*u);
                    double previous=Math.max(0,u-.11),pe=1-(1-previous)*(1-previous);
                    float tx=(float)(b.x+ax*r*pe),ty=(float)(b.y+ay*r*pe-r*.24*previous*previous);
                    int alpha=Math.max(0,(int)(255*Math.pow(1-u,.65)*(0.78+.22*Math.sin((i+1)*2.7+u*30))));
                    if(alpha>5)out.add(new Spark(x,y,tx,ty,b.color,alpha,2.4f+(float)(1-u)*2));
                }
            }
            return List.copyOf(out);
        }
    }
    /** Simple explicit text format. Comments/empty lines allowed.
     * point,<absolute MPV1 frame index>,<point index in that frame>
     * region,<first ms>,<last ms>,<min source x>,<min source y>,<max source x>,<max source y>
     * burst,<start ms>,<duration ms>,<source x>,<source y>,<radius>,<spark count>,<RRGGBB>,<SPHERE|FAN|COMETS>
     */
    static Sheet read(InputStream in) throws IOException {
        Objects.requireNonNull(in,"cue stream");
        var labels=new ArrayList<Label>();var regions=new ArrayList<Region>();var bursts=new ArrayList<Burst>();
        boolean header=false;int lines=0;
        try(var reader=new BufferedReader(new InputStreamReader(in,StandardCharsets.UTF_8))){
            for(String raw;(raw=reader.readLine())!=null;){
                if(++lines>MAX_LABELS+MAX_CUES+1000||raw.length()>180)throw new IOException("Firework cue sheet exceeds limits");
                String line=raw.strip();if(line.isEmpty()||line.startsWith("#"))continue;
                if(!header){if(!line.equals(HEADER))throw new IOException("Invalid firework cue header");header=true;continue;}
                String[] p=line.split(",",-1);
                try{
                    if(p.length==3&&p[0].equals("point")){
                        int frame=Integer.parseInt(p[1]),point=Integer.parseInt(p[2]);
                        if(frame<0||frame>=NightShowFrames.MAX_FRAMES||point<0||point>=NightShowFrames.MAX_POINTS||labels.size()>=MAX_LABELS)throw new IllegalArgumentException();
                        labels.add(new Label(frame,point));
                    }else if(p.length==7&&p[0].equals("region")){
                        long first=Long.parseLong(p[1]),last=Long.parseLong(p[2]);
                        int ax=Integer.parseInt(p[3]),ay=Integer.parseInt(p[4]),bx=Integer.parseInt(p[5]),by=Integer.parseInt(p[6]);
                        if(first<0||last<first||last>NightShowFrames.END_MS||last-first>30_000||ax<-6000||bx>6000||ay< -1500||by>6000||bx<=ax||by<=ay||bx-ax>3500||by-ay>3500||regions.size()>=MAX_CUES)throw new IllegalArgumentException();
                        regions.add(new Region(first,last,ax,ay,bx,by));
                    }else if(p.length==9&&p[0].equals("burst")){
                        long start=Long.parseLong(p[1]);int duration=Integer.parseInt(p[2]);
                        float x=Float.parseFloat(p[3]),y=Float.parseFloat(p[4]),radius=Float.parseFloat(p[5]);
                        int count=Integer.parseInt(p[6]);if(!p[7].matches("[0-9a-fA-F]{6}"))throw new IllegalArgumentException();
                        int color=Integer.parseInt(p[7],16);Shape shape=Shape.valueOf(p[8]);
                        if(start<0||start>NightShowFrames.END_MS||duration<100||duration>6000||
                            !Float.isFinite(x)||!Float.isFinite(y)||!Float.isFinite(radius)||Math.abs(x)>6000||y< -1500||y>6000||
                            radius<5||radius>1800||count<4||count>128||bursts.size()>=MAX_CUES)throw new IllegalArgumentException();
                        bursts.add(new Burst(start,duration,x,y,radius,count,color,shape));
                    }else throw new IllegalArgumentException();
                }catch(IllegalArgumentException e){throw new IOException("Invalid firework cue on line "+lines,e);}
            }
        }
        if(!header)throw new IOException("Missing firework cue header");
        return new Sheet(List.copyOf(labels),List.copyOf(regions),List.copyOf(bursts));
    }
    /** Exact source index/coordinate table for a selected raw reference frame.
     * This is deliberately independent of the filtered preview, so saved
     * point indices never shift after cue edits.
     */
    static String diagnostic(NightShowFrames.Data raw,long ms){
        int index=raw.index(ms);var frame=raw.frames().get(index);
        var b=new StringBuilder("frame,ms,point,x,y,rgb\n");
        for(int i=0;i<frame.count();i++)b.append(index).append(',').append((long)index*raw.period()).append(',').append(i).append(',').append(frame.x()[i]).append(',').append(frame.y()[i]).append(',').append(String.format(Locale.ROOT,"%06X",frame.color()[i]&0xffffff)).append('\n');
        return b.toString();
    }
    static Sheet merge(Sheet a,Sheet b){var labels=new LinkedHashSet<>(a.labels());labels.addAll(b.labels());var regions=new LinkedHashSet<>(a.regions());regions.addAll(b.regions());var bursts=new LinkedHashSet<>(a.bursts());bursts.addAll(b.bursts());if(labels.size()>MAX_LABELS||regions.size()>MAX_CUES||bursts.size()>MAX_CUES)throw new IllegalArgumentException("Combined firework cue limit exceeded");return new Sheet(List.copyOf(labels),List.copyOf(regions),List.copyOf(bursts));}
    static Loaded unclassified(NightShowFrames.Data data){return new Loaded(data,data,Track.EMPTY);}
    static Loaded apply(NightShowFrames.Data data,Sheet sheet)throws IOException{
        if(sheet.labels.isEmpty()&&sheet.regions.isEmpty()&&sheet.bursts.isEmpty())return unclassified(data);
        // Validate every supplied index before touching any array; corruption
        // cannot partially strip the original drone formation.
        var marks=new HashMap<Integer,BitSet>();
        for(Label l:sheet.labels){
            if(l.frame<0||l.frame>=data.frames().size()||l.point<0||l.point>=data.frames().get(l.frame).count())
                throw new IOException("Firework point index does not exist in installed reference");
            BitSet m=marks.computeIfAbsent(l.frame,k->new BitSet());
            if(m.get(l.point))throw new IOException("Duplicate firework point label");m.set(l.point);
        }
        // Regions are authored/confirmed by the user, not guessed. Only
        // points within the explicit rectangle and timestamp range move.
        // Overlapping regions and point labels are idempotent.
        for(Region r:sheet.regions){
            int first=(int)((r.firstMs+data.period()-1)/data.period());
            int last=(int)Math.min(data.frames().size()-1,r.lastMs/data.period());
            if(first>last)throw new IOException("Firework region has no installed reference frames");
            for(int frame=first;frame<=last;frame++){
                var src=data.frames().get(frame);
                for(int i=0;i<src.count();i++)if(src.x()[i]>=r.minX&&src.x()[i]<=r.maxX&&src.y()[i]>=r.minY&&src.y()[i]<=r.maxY)
                    marks.computeIfAbsent(frame,k->new BitSet()).set(i);
            }
        }
        var drones=new ArrayList<NightShowFrames.Frame>(data.frames().size());
        var sparks=new ArrayList<List<Point>>(data.frames().size());
        for(int frame=0;frame<data.frames().size();frame++){
            var src=data.frames().get(frame);var m=marks.get(frame);
            if(m==null){drones.add(src);sparks.add(List.of());continue;}
            int n=src.count()-m.cardinality(),j=0;short[] x=new short[n],y=new short[n];int[] rgb=new int[n];var list=new ArrayList<Point>(m.cardinality());
            for(int i=0;i<src.count();i++){
                if(m.get(i))list.add(new Point(src.x()[i],src.y()[i],src.color()[i]));
                else{x[j]=src.x()[i];y[j]=src.y()[i];rgb[j++]=src.color()[i];}
            }
            sparks.add(List.copyOf(list));
            drones.add(new NightShowFrames.Frame(x,y,rgb,src.projection(),src.effect(),src.confidence()));
        }
        return new Loaded(data,new NightShowFrames.Data(data.period(),data.width(),data.height(),List.copyOf(drones)),
            new Track(data.period(),List.copyOf(sparks),sheet.bursts));
    }
}
