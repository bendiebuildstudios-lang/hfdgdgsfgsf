package uk.bendiebuildstudios.partygames;
/** User-authored visual cues on the supplied Mine recording; no chart or recording changes. */
final class RideMineGoldCue {
    private RideMineGoldCue(){}
    static final String SONG="bs_5fc1";
    private static final long[] TIMES={39000L,60000L,90000L,103000L,124000L};
    private static final double[] LEVELS={1,1,.46,1,1};
    static double strength(String id,String scene,long ms){
        if(!SONG.equals(id)||!("MEGAPARTY".equals(scene)||"IMMERSIVE".equals(scene)))return 0;
        double peak=0;
        for(int i=0;i<TIMES.length;i++){long age=ms-TIMES[i];if(age<0||age>=2600)continue;
            double curve=age<180?smooth(age/180.0):age<650?1:1-smooth((age-650)/1950.0);
            peak=Math.max(peak,curve*LEVELS[i]);}
        return peak;
    }
    private static double smooth(double p){p=Math.max(0,Math.min(1,p));return p*p*(3-2*p);}
    static int tint(int color,double strength){
        if(strength<=0)return color;strength=Math.min(1,strength);
        int r=color>>>16&255,g=color>>>8&255,b=color&255;
        double lum=(r*.2126+g*.7152+b*.0722)/255;
        int tr=(int)(222+33*lum),tg=(int)(168+73*lum),tb=(int)(27+148*lum);
        return (color&0xff000000)|((int)Math.round(r+(tr-r)*strength)<<16)|((int)Math.round(g+(tg-g)*strength)<<8)|(int)Math.round(b+(tb-b)*strength);
    }
}
