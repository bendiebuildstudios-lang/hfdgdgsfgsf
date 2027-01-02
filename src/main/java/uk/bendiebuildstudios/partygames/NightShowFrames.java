package uk.bendiebuildstudios.partygames;

import java.io.*;
import java.util.*;
import java.util.zip.GZIPInputStream;

/** Read only user-supplied, precomputed reference-plane visuals. No hardware or navigation outputs. */
final class NightShowFrames {
    static final int MAGIC=0x4d505631,MAX_POINTS=500,MAX_FRAMES=3600,MAX_PIXELS=16384;
    static final long END_MS=583076;
    record Frame(short[] x,short[] y,int[] color,byte[] projection,int effect,int confidence){
        int count(){return x.length;}
    }
    record Data(int period,int width,int height,List<Frame> frames){
        int index(long ms){return (int)Math.max(0,Math.min(frames.size()-1,ms/period));}
        double fraction(long ms){return Math.max(0,Math.min(1,(ms%period)/(double)period));}
    }
    record Pair(Frame a,Frame b,int[] mapping,boolean[] matched){}
    private NightShowFrames(){}
    static Data read(List<? extends InputStream> chunks) throws IOException{
        List<Frame> frames=new ArrayList<>();int period=-1,width=-1,height=-1;
        if(chunks==null||chunks.isEmpty()||chunks.size()>96)throw new IOException("No night show reference");
        for(InputStream raw:chunks){
            try(DataInputStream in=new DataInputStream(new BufferedInputStream(new GZIPInputStream(raw)))){
                if(in.readInt()!=MAGIC)throw new IOException("Invalid night show reference");
                int p=in.readUnsignedShort(),w=in.readUnsignedShort(),h=in.readUnsignedShort(),n=in.readInt();
                if(p<100||p>1000||w<1||h<1||(long)w*h>MAX_PIXELS||n<1||n>MAX_FRAMES-frames.size())throw new IOException("Reference bounds exceeded");
                if(period<0){period=p;width=w;height=h;}
                else if(period!=p||width!=w||height!=h)throw new IOException("Reference chunks differ");
                for(int f=0;f<n;f++){
                    int count=in.readUnsignedShort();if(count>MAX_POINTS)throw new IOException("Too many visual points");
                    short[] x=new short[count],y=new short[count];int[] colors=new int[count];
                    for(int i=0;i<count;i++){
                        x[i]=in.readShort();y[i]=in.readShort();
                        if(Math.abs((int)x[i])>6000||y[i]<-1500||y[i]>6000)throw new IOException("Invalid reference coordinate");
                        colors[i]=readColor(in);
                    }
                    byte[] pixels=in.readNBytes(w*h*3);if(pixels.length!=w*h*3)throw new EOFException("Missing projection frame");
                    frames.add(new Frame(x,y,colors,pixels,readColor(in),in.readUnsignedByte()));
                }
                if(in.read()!=-1)throw new IOException("Unexpected extra reference data");
            }
        }
        return new Data(period,width,height,List.copyOf(frames));
    }
    private static int readColor(DataInputStream in)throws IOException{return in.readUnsignedByte()<<16|in.readUnsignedByte()<<8|in.readUnsignedByte();}
    static int pixel(Frame frame,int index){byte[] p=frame.projection;int i=index*3;return ((p[i]&255)<<16)|((p[i+1]&255)<<8)|(p[i+2]&255);}
    static int blend(int a,int b,double t){
        t=Math.max(0,Math.min(1,t));
        int r=(int)Math.round((a>>16&255)*(1-t)+(b>>16&255)*t),g=(int)Math.round((a>>8&255)*(1-t)+(b>>8&255)*t),v=(int)Math.round((a&255)*(1-t)+(b&255)*t);
        return r<<16|g<<8|v;
    }
    static int intensity(int rgb){return Math.max(rgb>>16&255,Math.max(rgb>>8&255,rgb&255));}
    /** Greedy local matching for stable interpolation at 5Hz; unmatched points fade, not teleport. */
    static Pair pair(Frame a,Frame b){
        int[] map=new int[a.count()];Arrays.fill(map,-1);boolean[] matched=new boolean[b.count()];
        for(int i=0;i<a.count();i++){
            int best=-1,bestCost=Integer.MAX_VALUE;
            for(int j=0;j<b.count();j++){
                if(matched[j])continue;int dx=a.x[i]-b.x[j],dy=a.y[i]-b.y[j],dist=dx*dx+dy*dy;
                if(dist>220*220)continue;
                int c=a.color[i],d=b.color[j];
                int penalty=Math.abs((c>>16&255)-(d>>16&255))+Math.abs((c>>8&255)-(d>>8&255))+Math.abs((c&255)-(d&255));
                int cost=dist+penalty*8;if(cost<bestCost){best=j;bestCost=cost;}
            }
            if(best>=0){map[i]=best;matched[best]=true;}
        }
        return new Pair(a,b,map,matched);
    }
    /** Number of emitted points never exceeds the original frame cap, including transitions. */
    static int visibleCount(Pair pair,double f){
        int n=0;for(int i=0;i<pair.a.count();i++)if(pair.mapping[i]>=0||f<.5)n++;
        if(f>=.5)for(boolean matched:pair.matched)if(!matched)n++;
        return n;
    }
    static long reconcileStart(long localStart,long now,long elapsed,boolean fresh){
        if(elapsed<-9000||elapsed>END_MS+15_000)throw new IllegalArgumentException("Invalid show time");
        long desired=now-elapsed;if(fresh)return desired;
        long delta=desired-localStart;
        if(Math.abs(delta)>1800)return desired;
        return localStart+Math.max(-120,Math.min(120,delta));
    }
}
