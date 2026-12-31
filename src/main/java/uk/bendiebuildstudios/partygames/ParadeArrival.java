package uk.bendiebuildstudios.partygames;

/** Route-local, validated finale arrival marker. No remote command strings are executed. */
public record ParadeArrival(double x,double y,double z,float yaw,double distance,String warp) {
    public ParadeArrival {
        if(!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(z)||!Float.isFinite(yaw)||!Double.isFinite(distance)||
           Math.abs(x)>29_999_900||Math.abs(z)>29_999_900||Math.abs(y)>4096||distance<4||distance>64||
           warp==null||!warp.matches("[A-Za-z0-9_-]{1,48}"))throw new IllegalArgumentException("Invalid finale arrival");
    }
    double centerX(){return x-Math.sin(Math.toRadians(yaw))*distance;}
    double centerZ(){return z+Math.cos(Math.toRadians(yaw))*distance;}
    String center(){return centerX()+","+y+","+centerZ();}
    String encode(){return x+","+y+","+z+","+yaw+","+distance+","+warp;}
    ParadeArrival withDistance(double d){return new ParadeArrival(x,y,z,yaw,d,warp);}
    ParadeArrival withWarp(String w){return new ParadeArrival(x,y,z,yaw,distance,w);}
    static ParadeArrival parse(String value){
        if(value==null||value.length()>220)return null;
        try{String[] a=value.split(",",-1);if(a.length!=6)return null;
            return new ParadeArrival(Double.parseDouble(a[0]),Double.parseDouble(a[1]),Double.parseDouble(a[2]),Float.parseFloat(a[3]),Double.parseDouble(a[4]),a[5]);
        }catch(RuntimeException e){return null;}
    }
    static boolean due(boolean optedIn,boolean spent,long elapsed,long finaleStart){return optedIn&&!spent&&elapsed>=Math.max(0,finaleStart-2000)&&elapsed<finaleStart+90_000;}
}
