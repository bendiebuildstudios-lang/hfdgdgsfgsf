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
    /** Source RGB at high opacity, never an invented lit color. */
    private static int dark(int rgb){return 0xe6000000|(rgb&0xffffff);}
}
