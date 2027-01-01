package uk.bendiebuildstudios.partygames;

/** Gain applies only to previously recognized light pixels; darkness is not rendered. */
final class TowerProjectionLight {
    static final double DEFAULT_OPACITY=1.65;
    static int color(int color,double opacity){
        int r=color>>16&255,g=color>>8&255,b=color&255,max=Math.max(r,Math.max(g,b)),min=Math.min(r,Math.min(g,b)),chroma=max-min;
        if(max<28||(chroma<13&&max<150))return 0;
        int alpha=Math.min(225,Math.max(0,(chroma-10)*2+Math.max(0,max-134)));
        if(alpha<12)return 0;
        alpha=(int)Math.min(255,Math.round(alpha*opacity));
        double gain=Math.min(1.8,255d/Math.max(1,max));
        return alpha<<24|(int)Math.min(255,r*gain)<<16|(int)Math.min(255,g*gain)<<8|(int)Math.min(255,b*gain);
    }
}
