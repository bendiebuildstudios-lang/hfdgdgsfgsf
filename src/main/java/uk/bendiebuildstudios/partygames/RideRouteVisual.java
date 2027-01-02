package uk.bendiebuildstudios.partygames;
/** Visual-only bend in the distant route. No world, camera, chart, or judgement
 * movement; the generic route stays flat through eight blocks, Hills through four blocks. */
final class RideRouteVisual {
    static final float STRAIGHT_UNTIL=8f,MAX_X=4.8f,MAX_Y=1.7f;
    private RideRouteVisual(){}
    static double strength(float z){
        double f=Math.max(0,Math.min(1,(z-STRAIGHT_UNTIL)/21d));
        return f*f*(3-2*f);
    }
    static float x(float z,long t){return (float)(MAX_X*strength(z)*Math.sin(t/4300d+(z-STRAIGHT_UNTIL)*.115));}
    static float y(float z,long t){return (float)(MAX_Y*strength(z)*Math.sin(t/5600d+(z-STRAIGHT_UNTIL)*.145+1.1));}
    /** Hill-specific rolling wave, advected with the actual route distance.
     * The hit ring/cubes remain exactly flat through z=4. */
    static final float HILL_STRAIGHT_UNTIL=4f;
    static double hillDistance(long t){return Math.max(0,t)*.0065;}
    static float hillY(float z,long t){
        double f=Math.max(0,Math.min(1,(z-HILL_STRAIGHT_UNTIL)/10d));
        double strength=f*f*(3-2*f);
        return (float)(2.15*strength*Math.sin((hillDistance(t)+z-4)*Math.PI*2/19.0+.85));
    }
    /** Sample every integer depth plane shared across ALL boxes, so the top
     * of the rail and its bed meet without separate coarse wave samples. */
    static int hillSegments(float start,float depth){
        float end=start+depth;return Math.max(1,(int)Math.ceil(end)-(int)Math.floor(start));
    }
    static float hillCut(float start,float depth,int n,int count){
        return n<=0?start:n>=count?start+depth:(float)Math.floor(start)+n;
    }
    static int segments(float depth){return Math.max(1,Math.min(12,(int)Math.ceil(depth/3.8f)));}
}
