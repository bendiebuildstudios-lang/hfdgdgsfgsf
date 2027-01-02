package uk.bendiebuildstudios.partygames;
import java.util.*;
public final class RideTravelDirectionSmoke {
    record X(float x,float y,float z,float w,float h,float d,int c){}
    static void check(boolean b,String why){if(!b)throw new AssertionError(why);}
    static List<X> frame(RideScenery theme,long time){
        var a=new ArrayList<X>();
        RideScenery3D.draw(theme,(x,y,z,w,h,d,c)->a.add(new X(x,y,z,w,h,d,c)),time,0,180000);
        return a;
    }
    static void assertPasses(RideScenery theme,long t,int color,float y){
        List<X> before=frame(theme,t),after=frame(theme,t+100);
        for(int side:new int[]{-1,1}){
            var visible=before.stream().filter(b->b.c==color&&Math.abs(b.y-y)<.001&&b.z>1&&b.z<35&&Math.signum(b.x)==side).toList();
            check(!visible.isEmpty(),"expected passing props "+theme);
            for(var p:visible)check(after.stream().anyMatch(b->b.c==p.c&&Math.abs(p.x-b.x)<.001&&Math.abs(p.z-b.z-.64)<.003&&Math.abs(b.y-p.y)<.001),"same prop moves negative Z "+theme+" "+p);
        }
    }
    public static void main(String[] args){
        for(long n=-2;n<100;n++){
            check(Math.abs(RideClassicRoutes.wallCabinetZ(n,1100)-RideClassicRoutes.wallCabinetZ(n,1000)+.64)<.003,"cabinet negative Z");
            check(Math.abs(RideNaturalWorlds.underwaterVergeZ(n,1100)-RideNaturalWorlds.underwaterVergeZ(n,1000)+.64)<.003,"reef negative Z");
        }
        check(RideClassicRoutes.inwardCabinetSafe(),"both sides inward, all 8 motifs lane and wall clearance");
        for(long time=0;time<60000;time+=1700){
            assertPasses(RideScenery.RETRO,time,0xff24344f,.34f);
            assertPasses(RideScenery.UNDERWATER,time,0xffbaa66d,RideNaturalWorlds.GROUND+.005f);
        }
        System.out.println("RideTravelDirectionSmoke PASS");
    }
}
