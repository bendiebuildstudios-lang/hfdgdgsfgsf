package uk.bendiebuildstudios.partygames;
/** Pure presentation interpolation, independent of damage or chase rules. */
final class LavaDragonMotion {
    static double yaw(double x,double z){return Math.toDegrees(Math.atan2(-x,z));}
    static double approachAngle(double a,double b,double f){double delta=(b-a)%360;if(delta>180)delta-=360;if(delta< -180)delta+=360;return a+delta*Math.max(0,Math.min(1,f));}
    static double step(double old,double target,double elapsed){return old+(target-old)*(1-Math.exp(-Math.max(0,Math.min(200,elapsed))/80.0));}
}
