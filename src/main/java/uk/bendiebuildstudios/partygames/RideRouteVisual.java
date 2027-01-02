package uk.bendiebuildstudios.partygames;
/** Visual-only bend in the distant route. No world, camera, chart, or judgement
 * movement; all geometry within eight blocks of the rider is exactly unchanged. */
final class RideRouteVisual {
    static final float STRAIGHT_UNTIL=8f,MAX_X=4.8f,MAX_Y=1.7f;
    private RideRouteVisual(){}
    static double strength(float z){
        double f=Math.max(0,Math.min(1,(z-STRAIGHT_UNTIL)/21d));
        return f*f*(3-2*f);
    }
    static float x(float z,long t){return (float)(MAX_X*strength(z)*Math.sin(t/4300d+(z-STRAIGHT_UNTIL)*.115));}
    static float y(float z,long t){return (float)(MAX_Y*strength(z)*Math.sin(t/5600d+(z-STRAIGHT_UNTIL)*.145+1.1));}
    static int segments(float depth){return Math.max(1,Math.min(12,(int)Math.ceil(depth/3.8f)));}
}
