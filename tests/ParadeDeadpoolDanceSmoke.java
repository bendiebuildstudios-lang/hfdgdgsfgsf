package uk.bendiebuildstudios.partygames;
import java.nio.file.Files;
import java.nio.file.Path;
final class ParadeDeadpoolDanceSmoke{
    static void check(boolean yes,String msg){if(!yes)throw new AssertionError(msg);}
    static double yawDiff(double a,double b){return Math.abs(Math.atan2(Math.sin(Math.toRadians(a-b)),Math.cos(Math.toRadians(a-b))));}
    public static void main(String[]args)throws Exception{
        using();
        String root="src/main/java/uk/bendiebuildstudios/partygames/";
        String p=Files.readString(Path.of(root+"PartyParade.java")),e=Files.readString(Path.of(root+"PartyParadeExtraFloats.java")),r=Files.readString(Path.of(root+"PartyParadeDeadpool.java"));
        check(p.contains("deadpoolDanceTime(long ms)")&&p.contains("events/parade_float_06")&&p.contains("cue.startedNano"),"real audio cue clock");
        check(e.contains("PartyParadeDeadpool.render(ctx,stack,deadpoolPose,PartyParade.deadpoolDanceTime(ms))")&&!e.contains("var transfer=PartyParadeClawMotion.at(point(pickup)"),"permanent float dance, no alien handoff");
        check(e.contains("clawVehicle(ctx,stack,clawPose,ms)")&&e.contains("deadpoolVehicle(ctx,stack,deadpoolPose,ms)"),"independent floats preserved");
        check(r.contains("solve(shoulder,hand")&&r.contains("solve(hip,foot")&&r.contains("submitCustomGeometry"),"articulated mesh through render path");
        System.out.println("Deadpool visual choreography smoke passed: deterministic, bounded, connected joints and permanent float.");
    }
    private static void using(){
        int handHigh=0,handAccent=0,hops=0;var last=ParadeDeadpoolDance.sample(0);
        for(long ms=0;ms<=ParadeDeadpoolDance.TRACK_MS*2;ms+=10){
            var f=ParadeDeadpoolDance.sample(ms);
            check(Math.abs(f.x())<=.27&&f.hips()>=.78&&f.hips()<=1.01,"bounded podium and body");
            check(f.leftFoot().y()>=0&&f.rightFoot().y()>=0,"no foot beneath deck");
            check(yawDiff(f.yaw(),last.yaw())<.30&&Math.abs(f.x()-last.x())<.05,"smooth transitions");
            if(f.rightHand().y()>1.8||f.leftHand().y()>1.8)handHigh++;
            if(f.fingers()>.1)handAccent++;
            if(f.leftFoot().y()>.15&&f.rightFoot().y()>.15)hops++;
            for(int side:new int[]{-1,1}){
                var shoulder=new ParadeDeadpoolDance.V(f.lean()+side*.44,f.hips()+.60,0);
                var hand=side<0?f.leftHand():f.rightHand();
                var arm=ParadeDeadpoolDance.solve(shoulder,hand,new ParadeDeadpoolDance.V(side*.9,-.15,-.25),.36,.37);
                check(Math.abs(arm.bend().sub(arm.joint()).len()-.36)<1e-6,"connected upper arm");
                check(Math.abs(arm.end().sub(arm.bend()).len()-.37)<1e-6,"connected forearm");
            }
            last=f;
        }
        check(handHigh>100&&handAccent>100&&hops>100,"distinct recognizable movements");
        var a=ParadeDeadpoolDance.sample(100);var b=ParadeDeadpoolDance.sample(ParadeDeadpoolDance.TRACK_MS+100);
        check(a.equals(b),"loops with installed recording length");
    }
}
