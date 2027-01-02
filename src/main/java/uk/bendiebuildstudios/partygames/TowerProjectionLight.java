package uk.bendiebuildstudios.partygames;

/** Gain applies only to previously recognized light pixels; darkness is not rendered. */
final class TowerProjectionLight {
    static final double DEFAULT_OPACITY=1.65;
    record Lower(double start,double opacityGain,double brightnessGain){
        Lower{if(!Double.isFinite(start+opacityGain+brightnessGain)||start<.4||start>.95||opacityGain<1||opacityGain>2.5||brightnessGain<1||brightnessGain>2.5)throw new IllegalArgumentException("Invalid lower light settings");}
        static Lower defaults(){return new Lower(.68,1.85,2);}
    }
    static int color(int color,double opacity){return color(color,opacity,null,0);}
    static int color(int color,double opacity,Lower lower,double row){
        return color(color,opacity,lower,row,false);
    }
    static int color(int color,double opacity,Lower lower,double row,boolean darkFill){
        int r=color>>16&255,g=color>>8&255,b=color&255,max=Math.max(r,Math.max(g,b)),min=Math.min(r,Math.min(g,b)),chroma=max-min;
        if(max<28||(chroma<13&&max<150))return darkFill?dark(color):0;
        int alpha=Math.min(225,Math.max(0,(chroma-10)*2+Math.max(0,max-134)));
        if(alpha<12)return darkFill?dark(color):0;
        double boost=0;
        if(lower!=null&&chroma>=13&&chroma>=max*.18){boost=Math.max(0,Math.min(1,(row-lower.start())/(1-lower.start())));boost=boost*boost*(3-2*boost);}
        alpha=(int)Math.min(255,Math.round(alpha*opacity*(lower==null?1:1+(lower.opacityGain()-1)*boost)));
        double gain=Math.min(1.8*(lower==null?1:1+(lower.brightnessGain()-1)*boost),255d/Math.max(1,max));
        return alpha<<24|(int)Math.min(255,r*gain)<<16|(int)Math.min(255,g*gain)<<8|(int)Math.min(255,b*gain);
    }
    /** Optional source-derived color reinforcement. Never invents a lit pixel from a dark one;
     * strong pixels keep their hue while dim-but-recognized skin/character colors become less transparent. */
    static int color(int color,double opacity,Lower lower,double row,boolean darkFill,boolean enhance){
        int lit=color(color,opacity,lower,row,darkFill);if(!enhance||color(color,opacity,lower,row,false)==0)return lit;
        int r=color>>16&255,g=color>>8&255,b=color&255,max=Math.max(r,Math.max(g,b)),min=Math.min(r,Math.min(g,b));
        double signal=Math.max(0,Math.min(1,(max-32)/108d));double chroma=Math.max(0,Math.min(1,(max-min-12)/55d));
        double strength=signal*(.55+.45*chroma);int alpha=lit>>>24;
        int floor=(int)Math.round(105+130*strength);alpha=Math.max(alpha,floor);
        // A modest amount, constrained by channel headroom, preserves source shading/hue.
        int R=lit>>16&255,G=lit>>8&255,B=lit&255,peak=Math.max(R,Math.max(G,B));
        double gain=Math.min(1+.12*strength,255d/Math.max(1,peak));
        return alpha<<24|(int)Math.round(R*gain)<<16|(int)Math.round(G*gain)<<8|(int)Math.round(B*gain);
    }
    /** Source RGB at high opacity, never an invented lit color. */
    private static int dark(int rgb){return 0xe6000000|(rgb&0xffffff);}
}
