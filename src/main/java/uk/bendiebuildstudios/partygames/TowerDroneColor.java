package uk.bendiebuildstudios.partygames;
/** Preserve source drone hue and cap washed-out highlights. Genuine grayscale stays neutral. */
final class TowerDroneColor {
    private TowerDroneColor(){}
    /** Positions interpolate smoothly, but an LED uses an actual reference cue, never a made-up RGB mixture. */
    static int cue(int from,int to,double fraction){return fraction<.5?from:to;}
    /** Enlarge each solid LED without changing its center or spread. */
    static float coreSize(float size){return size*.72f;}
    static int solid(int color){
        int r=(color>>>16)&255,g=(color>>>8)&255,b=color&255;
        int hi=Math.max(r,Math.max(g,b)),lo=Math.min(r,Math.min(g,b));if(hi==0)return 0;
        // Equal-channel drones are genuinely white/gray; only deepen chromatic source colours.
        double top=Math.min(222,Math.max(80,hi*1.08));
        double floor=(hi-lo<12)?top*lo/hi:top*(lo/(double)hi)*.28;
        int rr,gg,bb;if(hi==lo){rr=gg=bb=(int)Math.round(top);}else{
            rr=(int)Math.round(floor+(r-lo)/(double)(hi-lo)*(top-floor));
            gg=(int)Math.round(floor+(g-lo)/(double)(hi-lo)*(top-floor));
            bb=(int)Math.round(floor+(b-lo)/(double)(hi-lo)*(top-floor));
        }
        return (rr<<16)|(gg<<8)|bb;
    }
}
