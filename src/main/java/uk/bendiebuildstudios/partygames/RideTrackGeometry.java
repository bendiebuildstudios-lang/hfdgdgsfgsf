package uk.bendiebuildstudios.partygames;

/** Virtual fixed corridor with repeating surfaces travelling toward and past
 * the rider. Independent from chart time, note placement, camera and world. */
final class RideTrackGeometry {
    private RideTrackGeometry(){}
    static final float SHORT_REAR=-8f,LONG_REAR=-16f,SHORT_FRONT=8f,LONG_FRONT=30.9f,LONG_FLOOR_FRONT=30.9f;
    static final float SLEEPER_SPACING=1.35f;
    @FunctionalInterface interface Sink {void add(float x,float y,float z,float w,float h,float d,int color);}
    static double distance(long ms){return Math.max(0,ms)/160d*SLEEPER_SPACING;}
    static float rear(boolean shortTrack){return shortTrack?SHORT_REAR:LONG_REAR;}
    static float front(boolean shortTrack){return shortTrack?SHORT_FRONT:LONG_FRONT;}
    private static float floorFront(boolean shortTrack){return shortTrack?SHORT_FRONT:LONG_FLOOR_FRONT;}
    private static double phase(double distance,double spacing){return ((Math.max(0,distance)%spacing)+spacing)%spacing;}
    /** Rails extend behind the actual stationary seat; moving sleepers and rail
     * joints follow the same negative-Z phase. No geometry exceeds front/rear. */
    static void track(Sink out,boolean shortTrack,double distance){
        float lo=rear(shortTrack),hi=front(shortTrack);
        for(float x:new float[]{-.62f,.54f}){
            // A thin rail can disappear to subpixel width halfway along the
            // perspective view. Continuous silver cap is visible at distance
            // while keeping original centerline, height and rail clearance.
            out.add(x-.015f,-1.49f,lo,.12f,.10f,hi-lo,0xffb0a6b6);
            out.add(x-.025f,-1.40f,lo,.14f,.012f,hi-lo,0xffdedce6);
        }
        // A fixed end tie closes the last sub-spacing gap at the actual glow
        // marker while the rest move continuously past the cart.
        out.add(-1.3f,-1.60f,hi-.18f,2.6f,.11f,.18f,0xff67626e);
        double p=phase(distance,SLEEPER_SPACING);
        for(double z=Math.floor((lo+p)/SLEEPER_SPACING)*SLEEPER_SPACING-p;z<hi;z+=SLEEPER_SPACING){
            float a=(float)Math.max(lo,z),b=(float)Math.min(hi,z+.25);
            if(b<=a)continue;
            out.add(-1.3f,-1.60f,a,2.6f,.11f,b-a,0xff45424d);
            if(b-a>.035f)out.add(-1.3f,-1.499f,a,2.6f,.012f,Math.min(.035f,b-a),0xff7b7682);
            // Small moving fishplate/joint, in the rail footprint, not a note lane.
            for(float x:new float[]{-.622f,.538f})out.add(x-.02f,-1.497f,a,.134f,.103f,Math.min(.075f,b-a),0xff827b89);
        }
    }
    static int shade(int c,float f){return 0xff000000|((int)(((c>>>16)&255)*f)<<16)|((int)(((c>>>8)&255)*f)<<8)|(int)((c&255)*f);}
    /** The gray floor stays unbroken while shallow panel lines stream under the
     * cart. Alternating shades of the existing gray preserve the themed scenery. */
    static void floor(Sink out,boolean shortTrack,double distance,boolean visible){
        floor(out,shortTrack,distance,visible,0xff454954);
    }
    static void floor(Sink out,boolean shortTrack,double distance,boolean visible,int centerColor){
        if(!visible)return;
        float lo=rear(shortTrack),hi=floorFront(shortTrack);
        // Base is fixed, so no opening or flicker when a segment wraps.
        for(float x:new float[]{-2.10f,1.24f})out.add(x,-1.69f,lo,.86f,.075f,hi-lo,0xff77777b);
        // Center beneath both rails uses the original scenery colour, and travels in the same phase.
        out.add(-1.24f,-1.69f,lo,2.48f,.075f,hi-lo,centerColor);
        final double spacing=2.7;
        double p=phase(distance,spacing);
        for(double z=Math.floor((lo+p)/spacing)*spacing-p;z<hi;z+=spacing){
            float a=(float)Math.max(lo,z),b=(float)Math.min(hi,z+spacing-.055);
            if(b>a){for(float x:new float[]{-2.10f,1.24f})out.add(x,-1.615f,a,.86f,.004f,b-a,0xff808084);
                int shade=Math.floorMod((long)Math.floor((z+distance)/spacing),2)==0?centerColor:shade(centerColor,.94f);
                out.add(-1.24f,-1.615f,a,2.48f,.004f,b-a,shade);}

            float seam=(float)Math.max(lo,z+spacing-.055),end=(float)Math.min(hi,z+spacing);
            if(end>seam){for(float x:new float[]{-2.10f,1.24f})out.add(x,-1.615f,seam,.86f,.004f,end-seam,0xff5e6065);
                out.add(-1.24f,-1.615f,seam,2.48f,.004f,end-seam,shade(centerColor,.76f));}
        }
    }
}
