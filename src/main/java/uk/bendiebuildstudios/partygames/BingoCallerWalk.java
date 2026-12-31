package uk.bendiebuildstudios.partygames;

/** Pure interpolation shared by recorded caller movement and its head/body orientation. */
final class BingoCallerWalk {
    private BingoCallerWalk(){}
    static double lerp(double a,double b,double f){return a+(b-a)*Math.max(0,Math.min(1,f));}
    static float yaw(float a,float b,double f){
        double delta=((b-a+180.0)%360.0+360.0)%360.0-180.0;
        return (float)lerp(a,a+delta,f);
    }
}
