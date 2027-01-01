package uk.bendiebuildstudios.partygames;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/** Local player path only. Compressed exports contain no account name, server address,
 * nearby player/entity data, sign text, inventory, or packet capture. */
final class RidePathRecording {
    static final long INTERVAL_MS=50,MAX_DURATION_MS=45L*60*1000;
    static final int MAX_SAMPLES=(int)(MAX_DURATION_MS/INTERVAL_MS)+2;
    static final int VEHICLE=1,TELEPORT=2,WORLD_CHANGE=4,GAP=8;
    static final int BREAK_MASK=TELEPORT|WORLD_CHANGE|GAP;
    record Sample(long ms,double x,double y,double z,float yaw,float pitch,int flags){}
    record Route(String name,String scope,String dimension,List<Sample> samples){
        Route{samples=List.copyOf(samples);}
        long duration(){return samples.isEmpty()?0:samples.get(samples.size()-1).ms();}
        int breaks(){return (int)samples.stream().filter(p->(p.flags()&BREAK_MASK)!=0).count();}
    }
    private RidePathRecording(){}
    static boolean validName(String s){return s!=null&&s.matches("[A-Za-z0-9][A-Za-z0-9_-]{0,47}");}
    static boolean validScope(String s){return s!=null&&s.matches("[a-f0-9]{64}");}
    static boolean validDimension(String s){return s!=null&&s.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")&&s.length()<=160;}
    static float wrapYaw(float yaw){float q=yaw%360f;return q>=180?q-360:q< -180?q+360:q;}
    static Sample sample(long ms,double x,double y,double z,float yaw,float pitch,boolean riding,boolean worldChange,Sample previous){
        int flags=(riding?VEHICLE:0)|(worldChange?WORLD_CHANGE:0);
        if(previous!=null){
            long dt=ms-previous.ms();double dx=x-previous.x(),dy=y-previous.y(),dz=z-previous.z();
            double threshold=Math.max(8,Math.min(40,dt*.045));
            if(dx*dx+dy*dy+dz*dz>threshold*threshold)flags|=TELEPORT;
            if(dt>500)flags|=GAP;
        }
        return new Sample(ms,x,y,z,wrapYaw(yaw),Math.max(-90f,Math.min(90f,pitch)),flags);
    }
    static boolean valid(Sample p){
        return p.ms()>=0&&p.ms()<=MAX_DURATION_MS&&Double.isFinite(p.x())&&Double.isFinite(p.y())&&Double.isFinite(p.z())&&Math.abs(p.x())<=30_000_000&&Math.abs(p.z())<=30_000_000&&Math.abs(p.y())<=4096&&Float.isFinite(p.yaw())&&Float.isFinite(p.pitch())&&p.yaw()>=-180&&p.yaw()<180&&p.pitch()>=-90&&p.pitch()<=90&&(p.flags()&~15)==0;
    }
    private static IOException invalid(String reason){return new IOException("Invalid ride path: "+reason);}
    private static String line(BufferedReader in)throws IOException{
        StringBuilder text=new StringBuilder(96);int c;while((c=in.read())!=-1){if(c=='\n')break;if(c=='\r')continue;if(text.length()>=512)throw invalid("line exceeds 512 characters");text.append((char)c);}
        return c==-1&&text.isEmpty()?null:text.toString();
    }
    private static String value(BufferedReader in,String header)throws IOException{String s=line(in);if(s==null||!s.startsWith(header))throw invalid("missing "+header);return s.substring(header.length());}
    static Route read(Path input)throws IOException{
        if(Files.size(input)>24_000_000L)throw invalid("compressed file too large");
        try(var in=new BufferedReader(new InputStreamReader(new GZIPInputStream(Files.newInputStream(input)),StandardCharsets.UTF_8),32768)){
            if(!"#RidePath,1".equals(line(in)))throw invalid("unsupported file version");
            String name=value(in,"#name,"),scope=value(in,"#scope,"),dimension=value(in,"#dimension,");
            if(!validName(name)||!validScope(scope)||!validDimension(dimension))throw invalid("bad route metadata");
            if(!"#interval_ms,50".equals(line(in))||!"#flags,1=vehicle,2=teleport,4=world_change,8=sample_gap".equals(line(in))||!"#approx_corridor,half_width=4,below=1,above=5".equals(line(in))||!"t_ms,x,y,z,yaw,pitch,flags".equals(line(in)))throw invalid("missing route columns");
            var route=new ArrayList<Sample>();long previous=-1;String row;
            while((row=line(in))!=null){
                if(row.startsWith("#summary,")){
                    String[] fields=row.split(",",-1);
                    try{if(fields.length!=4||Integer.parseInt(fields[1])!=route.size()||Long.parseLong(fields[2])!=Math.max(0,previous)||Integer.parseInt(fields[3])!=(int)route.stream().filter(p->(p.flags()&BREAK_MASK)!=0).count())throw invalid("summary mismatch");}catch(NumberFormatException e){throw invalid("bad summary");}
                    if(route.size()<2||route.get(0).ms()!=0)throw invalid("too few samples or bad start");
                    return new Route(name,scope,dimension,route);
                }
                if(route.size()>=MAX_SAMPLES)throw invalid("too many samples");String[] f=row.split(",",-1);if(f.length!=7)throw invalid("bad sample row");
                try{
                    var p=new Sample(Long.parseLong(f[0]),Double.parseDouble(f[1]),Double.parseDouble(f[2]),Double.parseDouble(f[3]),Float.parseFloat(f[4]),Float.parseFloat(f[5]),Integer.parseInt(f[6]));
                    if(!valid(p)||p.ms()<=previous)throw invalid("out-of-range or unordered sample");route.add(p);previous=p.ms();
                }catch(NumberFormatException e){throw invalid("non-numeric sample");}
            }
            throw invalid("incomplete export");
        }
    }
    static void write(Route route,Path output)throws IOException{
        if(!validName(route.name())||!validScope(route.scope())||!validDimension(route.dimension())||route.samples().size()<2||route.samples().size()>MAX_SAMPLES||route.samples().get(0).ms()!=0)throw invalid("bad metadata or empty recording");
        long previous=-1;for(var p:route.samples()){if(!valid(p)||p.ms()<=previous)throw invalid("non-monotonic recording");previous=p.ms();}
        if(Files.exists(output,LinkOption.NOFOLLOW_LINKS))throw new FileAlreadyExistsException(output.toString());
        Path temp=Files.createTempFile(output.getParent(),"ride-path-",".tmp");
        try{
            try(var out=new BufferedWriter(new OutputStreamWriter(new GZIPOutputStream(Files.newOutputStream(temp)),StandardCharsets.UTF_8),32768)){
                out.write("#RidePath,1\n#name,"+route.name()+"\n#scope,"+route.scope()+"\n#dimension,"+route.dimension()+"\n#interval_ms,50\n#flags,1=vehicle,2=teleport,4=world_change,8=sample_gap\n#approx_corridor,half_width=4,below=1,above=5\nt_ms,x,y,z,yaw,pitch,flags\n");
                for(var p:route.samples())out.write(p.ms()+","+Double.toString(p.x())+","+Double.toString(p.y())+","+Double.toString(p.z())+","+Float.toString(p.yaw())+","+Float.toString(p.pitch())+","+p.flags()+"\n");
                out.write("#summary,"+route.samples().size()+","+route.duration()+","+route.breaks()+"\n");
            }
            Files.move(temp,output);
        }finally{Files.deleteIfExists(temp);}
    }
}
