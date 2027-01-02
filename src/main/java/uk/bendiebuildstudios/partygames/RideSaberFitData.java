package uk.bendiebuildstudios.partygames;

import java.io.*;
import java.nio.file.*;
import java.util.*;

/** Pure, bounded, atomic per-hand calibration storage, independent of item snapshots. */
final class RideSaberFitData {
    static final double MIN_SCALE=.15,MAX_SCALE=3.0,MAX_OFFSET=1.5;
    record Fit(double x,double y,double z,double scale,double pitch,double yaw,double roll){
        Fit(double x,double y,double z,double scale){this(x,y,z,scale,0,0,0);}
        Fit{if(!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(z)||!Double.isFinite(scale)||Math.abs(x)>MAX_OFFSET||Math.abs(y)>MAX_OFFSET||Math.abs(z)>MAX_OFFSET||scale<MIN_SCALE||scale>MAX_SCALE||!Double.isFinite(pitch)||!Double.isFinite(yaw)||!Double.isFinite(roll)||Math.abs(pitch)>180||Math.abs(yaw)>180||Math.abs(roll)>180)throw new IllegalArgumentException("Invalid saber fit");}
        Fit shift(double dx,double dy,double dz,double ds){return new Fit(step(x+dx,-MAX_OFFSET,MAX_OFFSET),step(y+dy,-MAX_OFFSET,MAX_OFFSET),step(z+dz,-MAX_OFFSET,MAX_OFFSET),step(scale+ds,MIN_SCALE,MAX_SCALE),pitch,yaw,roll);}
        Fit rotate(double dp,double dy,double dr){return new Fit(x,y,z,scale,angle(pitch+dp),angle(yaw+dy),angle(roll+dr));}
        Fit mirror(){return new Fit(x==0?0:-x,y,z,scale,pitch,yaw==0?0:-yaw,roll==0?0:-roll);}
        double hudYaw(){return Math.max(.25,Math.abs(Math.cos(Math.toRadians(yaw))));}
        double hudPitch(){return Math.max(.25,Math.abs(Math.cos(Math.toRadians(pitch))));}
        private static double angle(double degrees){if(!Double.isFinite(degrees))throw new IllegalArgumentException("Invalid rotation");double wrapped=((degrees+180)%360+360)%360-180;return Math.round(wrapped*1000)/1000d;}
        double hudDepth(){return Math.max(.35,Math.min(2.0,1+z*.65));}
        private static double step(double v,double min,double max){return Math.round(Math.max(min,Math.min(max,v))*1000)/1000d;}
    }
    static final Fit DEFAULT=new Fit(0,0,0,1);
    record State(Fit red,Fit blue,Fit deadpoolRed,Fit deadpoolBlue){
        State{Objects.requireNonNull(red);Objects.requireNonNull(blue);Objects.requireNonNull(deadpoolRed);Objects.requireNonNull(deadpoolBlue);}
        Fit get(boolean deadpool,int side){if(side<0||side>1)throw new IllegalArgumentException("Invalid hand");return deadpool?(side==0?deadpoolRed:deadpoolBlue):(side==0?red:blue);}
        State with(boolean deadpool,int side,Fit next){if(side<0||side>1||next==null)throw new IllegalArgumentException("Invalid hand");
            return deadpool?new State(red,blue,side==0?next:deadpoolRed,side==1?next:deadpoolBlue):new State(side==0?next:red,side==1?next:blue,deadpoolRed,deadpoolBlue);}
        State mirror(boolean deadpool,int targetSide){return with(deadpool,targetSide,get(deadpool,1-targetSide).mirror());}
    }
    static final State EMPTY=new State(DEFAULT,DEFAULT,DEFAULT,DEFAULT);
    private static final int MAX_FILE=8192;
    private RideSaberFitData(){}
    private static Fit read(Properties p,String key)throws IOException{
        String value=p.getProperty(key);if(value==null)return DEFAULT;
        try{String[] a=value.split(",",-1);if(a.length!=4&&a.length!=7)throw new IllegalArgumentException();return new Fit(Double.parseDouble(a[0]),Double.parseDouble(a[1]),Double.parseDouble(a[2]),Double.parseDouble(a[3]),a.length==7?Double.parseDouble(a[4]):0,a.length==7?Double.parseDouble(a[5]):0,a.length==7?Double.parseDouble(a[6]):0);}
        catch(RuntimeException ex){throw new IOException("Invalid saved saber fit",ex);}
    }
    private static String stringify(Fit f){return f.x()+","+f.y()+","+f.z()+","+f.scale()+","+f.pitch()+","+f.yaw()+","+f.roll();}
    static State load(Path path)throws IOException{
        if(!Files.exists(path,LinkOption.NOFOLLOW_LINKS))return EMPTY;
        if(!Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS)||Files.size(path)>MAX_FILE)throw new IOException("Invalid saber fit file");
        try(var in=Files.newInputStream(path,LinkOption.NOFOLLOW_LINKS)){byte[] bytes=in.readNBytes(MAX_FILE+1);if(bytes.length>MAX_FILE)throw new IOException("Oversized saber fit file");
            Properties p=new Properties();try{p.load(new ByteArrayInputStream(bytes));}catch(IllegalArgumentException ex){throw new IOException("Invalid saber fit data",ex);}
            return new State(read(p,"general.red"),read(p,"general.blue"),read(p,"deadpool.red"),read(p,"deadpool.blue"));}
    }
    static void save(Path path,State state)throws IOException{
        if(Files.exists(path,LinkOption.NOFOLLOW_LINKS)&&!Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS))throw new IOException("Invalid saber fit save path");
        Properties p=new Properties();p.setProperty("general.red",stringify(state.red()));p.setProperty("general.blue",stringify(state.blue()));
        p.setProperty("deadpool.red",stringify(state.deadpoolRed()));p.setProperty("deadpool.blue",stringify(state.deadpoolBlue()));
        Files.createDirectories(path.getParent());Path tmp=Files.createTempFile(path.getParent(),"ride-saber-fit-",".tmp");
        try{try(var out=Files.newOutputStream(tmp)){p.store(out,"Rhythm Ride held-item calibration");}try{Files.move(tmp,path,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}catch(AtomicMoveNotSupportedException ex){Files.move(tmp,path,StandardCopyOption.REPLACE_EXISTING);}}
        finally{Files.deleteIfExists(tmp);}
    }
}
