package uk.bendiebuildstudios.partygames;

/** Cosmetic-only ending storyboard, shared by flat and world ride rendering.
 * No game state, player position, audio, clocks or random state are written. */
final class RideEndSequence {
    static final long DURATION_MS=2400;
    private static final int[] SWEETS={0xff8fc9ff,0xffff78b7,0xffffd97c,0xffad93ff,0xff7fe7c2};
    @FunctionalInterface interface Paint {void rect(int x,int y,int w,int h,int color);}
    @FunctionalInterface interface Boxes {void add(float x,float y,float z,float w,float h,float d,int color);}
    private RideEndSequence(){}
    static long duration(String theme){if(theme==null)return 0;return switch(theme){
        case "VOLCANO","UFO","IMMERSIVE","CANDYLAND","HAUNTED","UNDERWATER","MINESHAFT"->DURATION_MS;
        default->0;
    };}
    static boolean active(String theme,long age){return age>=0&&age<duration(theme);}
    private static double clamp(double x){return Math.max(0,Math.min(1,x));}
    private static double smooth(double x){x=clamp(x);return x*x*(3-2*x);}
    static double reveal(long age){return smooth(age/400.0)*(1-smooth((age-1710)/490.0));}
    static double cover(long age){return smooth((age-650)/1020.0)*(1-smooth((age-1790)/610.0));}
    static int overlayColor(String theme,long age){
        int rgb=switch(theme){case "VOLCANO"->0xff8c36;case "UFO"->0xddffe8;case "CANDYLAND"->0xf7b5e3;case "HAUNTED"->0xe6eef7;case "UNDERWATER"->0x4b9bc8;case "MINESHAFT"->0x17120d;default->0x050609;};
        // Soft one-peak screen wash; no abrupt white frame or rapid flash.
        int max=theme.equals("IMMERSIVE")||theme.equals("MINESHAFT")?250:theme.equals("UFO")||theme.equals("HAUNTED")?222:233;
        return (int)Math.round(max*cover(age))<<24|rgb;
    }
    private static int fade(int color,double a){return color&0xffffff|(int)Math.round((color>>>24)*clamp(a))<<24;}
    private static double frac(int seed){int v=seed*0x45d9f3b;v=(v^(v>>>16))*0x45d9f3b;return ((v^(v>>>16))&0x7fffffff)/(double)0x7fffffff;}
    private static final class Canvas {
        final Paint p;final int w,h;Canvas(Paint p,int w,int h){this.p=p;this.w=w;this.h=h;}
        void box(double x,double y,double width,double height,int c){
            int l=Math.max(0,(int)Math.floor(x*w)),r=Math.min(w,(int)Math.ceil((x+width)*w));
            int t=Math.max(0,(int)Math.floor(y*h)),b=Math.min(h,(int)Math.ceil((y+height)*h));
            if(r>l&&b>t&&(c>>>24)!=0)p.rect(l,t,r-l,b-t,c);
        }
        void disc(double x,double y,double rx,double ry,int c){
            if(rx<=0||ry<=0)return;
            // Deliberately chunky 12-band silhouette; bounded extraction cost.
            for(int i=0;i<12;i++){double q=(i+.5)/6-1,dx=rx*Math.sqrt(Math.max(0,1-q*q));box(x-dx,y-ry+i*ry/6,dx*2,ry/6,c);}
        }
    }
    static void drawHud(String theme,Paint paint,int width,int height,boolean flat,long age){
        if(!active(theme,age)||width<1||height<1)return;
        Canvas c=new Canvas(paint,width,height);double a=reveal(age),p=smooth(age/1700.0);
        if(flat)switch(theme){
            case "VOLCANO"->{
                for(int i=0;i<6;i++){double w=.58-i*.085;c.box(.50-w*.5,.72-i*.052,w,.07,fade(i%2==0?0xff46302d:0xff654036,a));}
                c.box(.451,.40,.098,.032,fade(0xffff922d,a));c.box(.474,.42,.052,.11,fade(0xffd84b19,a));
                for(int i=0;i<30;i++){double launch=frac(i+3)*.48,phase=clamp((age/1700.0-launch)/.62),vx=(frac(i+52)-.5)*.58;double x=.5+vx*phase,y=.40-.53*phase+.30*phase*phase;
                    double aa=a*smooth(phase*8)*(1-smooth((phase-.82)/.18));double r=.006+frac(i+80)*.012;c.box(x,y,r,r*1.5,fade(i%3==0?0xffffcc54:0xffff6324,aa));}
                for(int i=0;i<9;i++){double q=clamp(age/1800.0-i*.055);c.disc(.5+(frac(i+90)-.5)*q*.30,.39-q*.28,.025+q*.07,.020+q*.035,fade(0xff372d36,a*q*.55));}
            }
            case "UFO"->{
                double r=.065+.22*p,y=.20+.08*p;
                // Beam widens toward rider. A luminous saucer and alien head.
                for(int i=0;i<12;i++){double q=i/12.0,beam=r*(.26+1.08*q);c.box(.5-beam,y+.035+q*.57,beam*2,.052,fade(0xff7efaac,a*(.12+.36*p)));}
                c.disc(.5,y-r*.24,r*.42,r*.43,fade(0xff83c8cb,a));c.disc(.5,y-r*.24,r*.24,r*.28,fade(0xff73b864,a));c.box(.5-r*.15,y-r*.30,r*.08,r*.08,fade(0xff172e30,a));c.box(.5+r*.07,y-r*.30,r*.08,r*.08,fade(0xff172e30,a));
                c.disc(.5,y,r,r*.23,fade(0xff45636e,a));c.disc(.5,y-r*.08,r*.92,r*.16,fade(0xffa7c6d1,a));for(int i=-3;i<=3;i++)c.box(.5+i*r*.23-r*.025,y+r*.03,r*.05,r*.05,fade(0xffb1ffae,a));
            }
            case "HAUNTED"->{
                double r=.045+.19*p,y=.35+.07*p;
                c.disc(.5,y-r*.35,r*.65,r*.66,fade(0xffe4f0fc,a*.86));c.box(.5-r*.64,y-r*.30,r*1.28,r*1.55,fade(0xffd6e6f0,a*.86));c.box(.5-r*.95,y+.08,r*.38,r*.20,fade(0xffd6e6f0,a*.8));c.box(.5+r*.57,y+.08,r*.38,r*.20,fade(0xffd6e6f0,a*.8));
                for(int i=0;i<3;i++)c.box(.5-r*.64+i*r*.45,y+r*1.15,r*.34,r*.30,fade(0xffd6e6f0,a*.78));
                c.disc(.5-r*.22,y-r*.35,r*.10,r*.17,fade(0xff405267,a));c.disc(.5+r*.22,y-r*.35,r*.10,r*.17,fade(0xff405267,a));c.disc(.5,y-r*.05,r*.08,r*.13,fade(0xff55677d,a));
                for(int i=0;i<7;i++){double q=(i+1)/7.0;c.disc(frac(i+33),.88-q*.25*p,.23+.25*p,.035+.055*p,fade(0xffedf2fa,a*.12));}
            }
            case "CANDYLAND"->{
                for(int i=0;i<32;i++){double start=frac(i+4)*.50,q=clamp((age/1800.0-start)/.70),x=.50+(frac(i+68)-.50)*1.35*q,y=.65-q*(.80+frac(i+80)*.52)+q*q*.98;
                    double radius=.009+q*(i%3==0?.062:.021),alpha=a*smooth(q*8);int color=fade(SWEETS[i%SWEETS.length],alpha);
                    if(i%3==0){c.disc(x,y,radius,radius*1.1,color);c.disc(x,y,radius*.46,radius*.51,fade(0xfff9f4e9,alpha));c.box(x-radius*.13,y+radius,radius*.26,radius*.76,fade(0xfff7dfc5,alpha));}
                    else c.box(x-radius,y-radius,radius*2,radius*.85,color);
                }
            }
            case "UNDERWATER"->{for(int i=0;i<18;i++){double r=(.008+.02*frac(i+12))*(1+p),x=frac(i+13)+.018*Math.sin(i+age/350.0),y=1.0-frac(i+70)*p-p*.4;c.disc(x,y,r,r,fade(0xffb6edff,a*.32));c.disc(x,y,r*.65,r*.65,fade(0xff348eb8,a*.25));}}
            case "MINESHAFT"->{c.disc(.5,.45,.18*(1-p)+.02,.30*(1-p)+.02,fade(0xffffc06a,a*.22));}
            default->{}
        }
        int color=overlayColor(theme,age);if((color>>>24)>0)paint.rect(0,0,width,height,color);
    }
    private static void b(Boxes out,double x,double y,double z,double w,double h,double d,int color,double alpha){
        int c=fade(color,alpha);if((c>>>24)>0&&w>0&&h>0&&d>0)out.add((float)x,(float)y,(float)z,(float)w,(float)h,(float)d,c);
    }
    static void draw3D(String theme,Boxes out,long age){
        if(!active(theme,age))return;
        double a=reveal(age),p=smooth(age/1700.0);
        switch(theme){
            case "VOLCANO"->{
                // Volcano on far side of track; lava rises and smoke drifts behind.
                double z=18,x=5.0;
                for(int i=0;i<7;i++){double r=5.4-i*.64;b(out,x-r,-1.55+i*.72,z-r*.60,r*2,.74,r*1.2,i%2==0?0xff493438:0xff654039,a);}
                b(out,x-.85,3.45,z-.45,1.7,.28,.9,0xffff8a29,a);
                for(int i=0;i<35;i++){double phase=clamp((age/1700.0-frac(i+4)*.36)/.72),px=x+(frac(i+30)-.5)*9*phase,pz=z+(frac(i+67)-.5)*5*phase,py=3.55+9*phase-5*phase*phase,size=.10+frac(i+81)*.18;double alpha=a*smooth(phase*8)*(1-smooth((phase-.85)/.15));b(out,px,py,pz,size,size*1.9,size,i%3==0?0xffffc34e:0xffff5d24,alpha);}
                for(int i=0;i<10;i++){double q=clamp(age/1900.0-i*.055),size=.38+q*1.75;b(out,x+(frac(i+101)-.5)*q*4-size/2,3.6+q*5,z+(frac(i+150)-.5)*2-size/2,size,size,size,0xff493c43,a*q*.60);}
            }
            case "UFO"->{
                double z=16-10*p,y=2.0+1.7*p,r=1.1+1.8*p;
                // Octagonal disk approximated by stepped rings; the beam is a
                // sequence of widening translucent sections, no damage or lift.
                for(int i=0;i<3;i++){double scale=1-i*.25,rr=r*scale;b(out,-rr,y+i*.17,z-rr*.60,rr*2,.19,rr*1.2,i==1?0xff93c0c9:0xff54707d,a);}
                b(out,-r*.40,y+.46,z-r*.24,r*.8,.61,r*.48,0xff9fd8cc,a*.78);
                b(out,-r*.16,y+.58,z-r*.18,r*.32,.35,r*.26,0xff8ac36f,a);
                for(int side:new int[]{-1,1})b(out,side*r*.085-.065,y+.76,z-r*.19-.03,.13,.11,.04,0xff25383b,a);
                for(int i=-3;i<=3;i++)b(out,i*r*.24-.07,y+.10,z-r*.59-.04,.14,.11,.07,0xffb4ffba,a);
                for(int i=0;i<10;i++){double q=i/10.0,rr=r*(.20+.75*q),h=(y+1.35)/10;b(out,-rr,y-(i+1)*h,z-rr*.52,rr*2,h+.04,rr*1.04,0xff7bf9ae,a*(.08+.16*p));}
            }
            case "HAUNTED"->{
                double z=17-13*p,y=-.30+.36*p,r=.35+.80*p;
                b(out,-r*.50,y+r,z,r,1.11*r,.78*r,0xffe7effb,a*.85);b(out,-r*.52,y-r*.06,z+.04,r*1.04,r*1.15,r*.85,0xffd5e6f1,a*.82);
                for(int side:new int[]{-1,1}){b(out,side*r*.58-.17*r,y+r*.40,z+.06,.34*r,.26*r,.76*r,0xffd5e6f1,a*.78);b(out,side*r*.22-.07*r,y+r*1.59,z-.02,r*.14,r*.22,.05,0xff405367,a*.9);}
                b(out,-r*.06,y+r*1.31,z-.02,r*.12,r*.18,.05,0xff52657a,a*.9);
                for(int i=0;i<3;i++)b(out,-r*.52+i*r*.36,y-r*.37,z+.06,r*.25,r*.33,r*.78,0xffd5e6f1,a*.82);
                for(int i=0;i<9;i++){double q=(i+1)/9.0,xx=-5+frac(i+41)*8;b(out,xx,-1.1+q*p*.7,2+frac(i+57)*11,2.1+p*2,.13+p*.14,1.8,0xffedf4f9,a*.13);}
            }
            case "CANDYLAND"->{
                for(int i=0;i<32;i++){double q=clamp((age/1800.0-frac(i+4)*.3)/.85),x=(frac(i+31)-.5)*12*q,y=.45+q*(4+frac(i+63)*5)-q*q*6,z=14-q*13+frac(i+11)*5,sz=.12+q*(i%3==0?.38:.10);double alpha=a*smooth(q*6);
                    b(out,x-sz/2,y,z,sz,sz,sz,SWEETS[i%SWEETS.length],alpha);if(i%3==0){b(out,x-sz*.18,y+sz*.18,z-.03,sz*.36,sz*.54,.05,0xfffdf4dd,alpha);b(out,x-sz*.10,y-sz*.65,z+sz*.36,sz*.20,sz*.65,sz*.22,0xfff7e2c7,alpha);}
                }
            }
            case "UNDERWATER"->{for(int i=0;i<18;i++){double s=.09+.24*frac(i+17),z=3+frac(i+57)*13,x=(frac(i+72)-.5)*9,y=-1.3+p*(1.3+frac(i+4)*5);b(out,x,y,z,s,s,s,0xffc7f2ff,a*.30);}}
            case "MINESHAFT"->{b(out,-.14,1.6,9,.28,.42,.30,0xffffc37b,a*(1-p));}
            default->{}
        }
    }
}
