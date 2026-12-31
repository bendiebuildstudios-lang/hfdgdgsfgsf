package uk.bendiebuildstudios.partygames;

/** Pure timing and geometry of a harmless virtual skin-pixel firework. */
final class BendieFireworkGeometry {
    static final long RISE_MS=1050,BLOOM_MS=480,FADE_START_MS=3450,END_MS=4850,COOLDOWN_MS=900;
    static final int PIXELS=64,DOTS_PER_PIXEL=9,MAX_SHOTS=4,SPARKS=112;
    static final double FORWARD=23.0,HEIGHT=17.0,CELL=1.42,DOT_SPACING=CELL/3.0;
    record Point(double x,double y,double z,double size,double alpha){}
    record Uv(float u,float v){}
    private BendieFireworkGeometry(){}
    static boolean active(long age){return age>=0&&age<END_MS;}
    static boolean burst(long age){return age>=RISE_MS&&age<END_MS;}
    static boolean cooldownReady(long last,long now){return last==Long.MIN_VALUE||now>=last&&now-last>=COOLDOWN_MS;}
    static float recoil(long age){return (float)(1-clamp(age/350.0));}
    static double fade(long age){if(!active(age))return 0;return 1-smooth((age-FADE_START_MS)/(double)(END_MS-FADE_START_MS));}
    // Shooter faces local +Z. Sky portrait is vertical and faces back toward the shooter.
    static Point rocket(long age){
        double t=smooth(clamp(age/(double)RISE_MS));
        return new Point(0,.24+HEIGHT*t,0.55+FORWARD*t,.11+.07*t,1);
    }
    static Point dot(long age,int pixel,int sub,long seed){
        if(!burst(age)||pixel<0||pixel>=PIXELS||sub<0||sub>=DOTS_PER_PIXEL)return null;
        int row=pixel/8,col=pixel%8,ix=sub%3,iy=sub/3;
        double t=smooth((age-RISE_MS)/(double)BLOOM_MS),a=fade(age);
        double phase=random(seed+pixel*37L+sub*171L)*Math.PI*2;
        // Columns increase from the shooter's left to right, not mirrored.
        double x=((3.5-col)*CELL+(1-ix)*DOT_SPACING)*t;
        double y=HEIGHT+(.22+(3.5-row)*CELL+(iy-1)*DOT_SPACING)*t;
        double z=FORWARD+.55+Math.sin(phase)*.028*t;
        double motion=age*.0045+phase;
        x+=Math.sin(motion)*.007*t;y+=Math.cos(motion*.83)*.007*t;
        double size=(.228+.008*random(seed+pixel*131L+sub*17L))*(.48+.52*t);
        double alpha=a*(.88+.12*(.5+.5*Math.sin(motion)));
        return new Point(x,y,z,size,alpha);
    }
    static Uv uv(int pixel,boolean hat){
        if(pixel<0||pixel>=PIXELS)throw new IllegalArgumentException("Pixel index");
        return new Uv(((hat?40:8)+pixel%8+.5f)/64f,(8+pixel/8+.5f)/64f);
    }
    static Point glitter(long age,int i,long seed){
        if(!burst(age)||i<0||i>=SPARKS)return null;
        double angle=random(seed+23L*i)*Math.PI*2,ray=1.0+random(seed+149L*i)*2.5;
        double rise=smooth((age-RISE_MS)/(double)BLOOM_MS);
        // A bright perimeter ring and slow, outward confetti; keep the face itself unobscured.
        double radius=(6.0+ray*clamp((age-RISE_MS)/3400.0))*rise;
        double x=Math.cos(angle)*radius,y=HEIGHT+.22+Math.sin(angle)*radius;
        double z=FORWARD+.55+(random(seed+971L*i)-.5)*2.5*rise;
        double twinkle=.45+.55*(.5+.5*Math.sin(age*.009+i*1.95));
        return new Point(x,y,z,.045+.045*random(seed+43L*i),fade(age)*rise*twinkle);
    }
    static Point trail(long age,int i,long seed){
        if(age<0||age>RISE_MS+350||i<0||i>=42)return null;
        long time=age-i*24L;
        if(time<0||time>=RISE_MS)return null;
        Point r=rocket(time);
        double decay=1-clamp((age-time)/1100.0),phase=i*2.399963+seed*.002;
        double spread=.06+(age-time)*.00045;
        return new Point(r.x+Math.cos(phase)*spread,r.y+Math.sin(phase)*spread,r.z+(random(seed+i)-.5)*spread,
            .035+.06*decay,decay);
    }
    private static double random(long seed){long v=seed+0x9e3779b97f4a7c15L;v=(v^(v>>>30))*0xbf58476d1ce4e5b9L;v=(v^(v>>>27))*0x94d049bb133111ebL;v^=v>>>31;return (v>>>11)*0x1.0p-53;}
    private static double clamp(double value){return Math.max(0,Math.min(1,value));}
    private static double smooth(double value){double t=clamp(value);return t*t*(3-2*t);}
}
