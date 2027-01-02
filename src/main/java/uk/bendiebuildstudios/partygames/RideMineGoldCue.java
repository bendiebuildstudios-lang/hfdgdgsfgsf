package uk.bendiebuildstudios.partygames;
/** User-authored visual cues on the supplied Mine recording; no chart or recording changes. */
final class RideMineGoldCue {
    private RideMineGoldCue(){}
    static final String SONG="bs_5fc1";
    private static final long[] TIMES={39000L,60000L,90000L,103000L,124000L};
    private static final double[] LEVELS={1,1,.46,1,1};
    static double strength(String id,String scene,long ms){return strength(id,"","",scene,ms,0);}
    static double strength(String id,String title,String artist,String scene,long ms,double authoredPulse){
        if(!("MEGAPARTY".equals(scene)||"IMMERSIVE".equals(scene))||ms<0)return 0;
        if(SONG.equals(id))return scheduled(TIMES,LEVELS,ms);
        // These exact title/artist identities are from the user's supplied Beat Saber maps.
        if("Golden Hour".equalsIgnoreCase(title)&&"JVKE".equalsIgnoreCase(artist)&&id.matches("import_golden_hour(?:_[0-9]+)?"))
            return scheduled(new long[]{48000,124000},new double[]{1,1},ms);
        if("Golden".equalsIgnoreCase(title)&&"HUNTR/X".equalsIgnoreCase(artist)&&id.matches("import_golden(?:_[0-9]+)?")){
            // Warm baseline plus the supplied authored beat-light intensity; no invented lyric timestamps.
            double pulse=Double.isFinite(authoredPulse)?Math.max(0,Math.min(1,authoredPulse)):0;
            double start=smooth(ms/1100.0);
            return start*(.14+.86*smooth(pulse));
        }
        return 0;
    }
    private static double scheduled(long[] times,double[] levels,long ms){
        double peak=0;
        for(int i=0;i<times.length;i++){long age=ms-times[i];if(age<0||age>=2600)continue;
            double curve=age<180?smooth(age/180.0):age<650?1:1-smooth((age-650)/1950.0);
            peak=Math.max(peak,curve*levels[i]);}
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
