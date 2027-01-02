package uk.bendiebuildstudios.partygames;

/** Ground-level classic perspective for Rolling Hills and Twists & Turns.
 * All side props follow a single negative-Z route; the central game lane is
 * deliberately not moved or bent in the screen-space renderer. */
final class RideAdventure2D {
    private RideAdventure2D(){}
    private static final int[] SIDES={-1,1};
    static final float SPACE=7.5f,SPEED=.0065f;
    static float depth(long station,long time){return (float)(station*SPACE-Math.max(0,time)*SPEED);}
    static double perspective(float z){double q=1-Math.max(0,Math.min(1,z/47d));return .035+.965*q*q;}
    static void draw(String theme,RideScenery.Paint p,int w,int h,long t){
        if(w<=0||h<=0)return;
        boolean hills=theme.equals("HILLS");int cx=w/2,hy=h*35/100,near=h*78/100;
        double max=Math.min(w*.45,h*.69);
        if(hills)hillsBackdrop(p,w,h,hy,cx);else cornersBackdrop(p,w,h,hy,cx);
        // Motion cues on the grass/paving verges follow the actual depth clock,
        // never reverse or slide independently when one station wraps.
        long first=(long)Math.floor(Math.max(0,t)*SPEED/SPACE)-1;
        for(long n=first+7;n>=first;n--){
            float z=depth(n,t);if(z<-.4f||z>47)continue;
            double k=perspective(z),s=Math.max(1,Math.min(w*.065,h*.115)*(.12+1.13*k));
            int base=(int)Math.round(hy+(near-hy)*k),edge=(int)Math.ceil(max*(.055+1.02*k));
            for(int side:SIDES){
                int variant=Math.floorMod(n*3+(side>0?2:0),5);
                int xx=cx+side*(edge+2+(int)Math.round(s*.9));
                Painter q=new Painter(p,w,h,cx,edge,xx,base,side,s);
                if(hills){
                    // Broad low grass mounds, shrubs and small flowers
                    // are side-bound; their bases stay at the track level.
                    q.r(-.78,-.10,1.65,.10,0xff406c44);
                    if(variant==0||variant==3)tree(q,side,variant);
                    else if(variant==1){q.r(-.65,0,1.3,.18,0xff527c4c);q.r(-.48,.18,.98,.23,0xff78a962);for(int j=0;j<3;j++){q.r(-.47+j*.38,.33,.07,.28,0xff5e8d55);q.r(-.56+j*.38,.58,.25,.16,j%2==0?0xfff3d78d:0xfff0b5c0);}}
                    else if(variant==2){q.r(-.67,0,.16,1.18,0xff8a6f52);q.r(.53,0,.16,1.18,0xff8a6f52);q.r(-.67,.33,1.36,.12,0xffb89568);q.r(-.67,.82,1.36,.12,0xffb89568);q.r(-.67,1.18,.16,.08,0xffd1b687);q.r(.53,1.18,.16,.08,0xffd1b687);}
                    else{q.r(-.74,0,1.48,.27,0xff729072);q.r(-.62,.27,1.1,.26,0xff9ba78f);q.r(-.38,.53,.67,.18,0xffb9c0a6);q.r(-.18,.70,.28,.12,0xfff1e6c1);}
                }else{
                    // Alternating recessed turns: each side receives a
                    // different opening, lit panel, bend marker or alcove.
                    int wall=variant%2==0?0xff7b8794:0xff606d7d;
                    q.r(-.84,0,1.68,.17,0xff4c5668);
                    if(variant==0||variant==2){
                        q.r(-.83,.16,1.65,2.68,wall);q.r(-.70,.25,1.39,2.45,0xff303b4b);
                        q.r(-.48,.34,.96,2.20,0xff465365);q.r(-.72,2.68,1.44,.13,0xffbcc7cd);
                        q.r(-.64,.22,.12,2.42,0xff91a5b3);q.r(.55,.22,.12,2.42,0xff91a5b3);
                        q.r(-.14,.82,.28,.12,0xffe6b66b);q.r(-.11,1.17,.22,.12,0xffe6b66b);
                    }else if(variant==1||variant==3){
                        q.r(-.82,0,1.65,2.65,wall);q.r(-.74,.15,1.5,.21,0xff4d596a);
                        q.r(-.68,.44,1.36,.14,0xffa7b2bf);q.r(-.68,2.20,1.36,.13,0xffa7b2bf);
                        q.r(-.60,.85,1.2,.67,0xff253748);int arrow=0xffe0c36d;
                        for(int j=0;j<3;j++)q.r(-.34+side*j*.16,1.14+Math.abs(j-1)*.10,.28,.095,arrow);
                        q.r(-.50,1.17,.68,.11,arrow);q.r(-.60,1.92,1.2,.09,0xffabbfce);
                    }else{
                        q.r(-.75,0,1.5,1.85,0xff637583);q.r(-.58,.32,1.16,1.23,0xff2f4858);q.r(-.5,1.12,1.0,.18,0xff7abac3);
                        q.r(-.65,1.85,1.3,.13,0xffaebfc3);q.r(-.13,.42,.25,.30,0xffe7b66e);
                    }
                }
            }
        }
    }
    private static void tree(Painter q,int side,int v){
        q.r(-.13,0,.26,1.38,0xff826545);q.r(-.19,.18,.10,.53,0xffb89962);
        q.r(-.79,1.02,1.58,.58,0xff407b4d);q.r(-.63,1.56,1.26,.45,0xff619b5e);q.r(-.38,1.98,.76,.24,0xff8dbc72);
        if(v==3)q.r(side*.30,1.46,.19,.18,0xffe8b682);
    }
    private static void hillsBackdrop(RideScenery.Paint p,int w,int h,int hy,int cx){
        rect(p,w,h,0,0,w,h,0xff80c6ef);
        for(int n=0;n<5;n++)rect(p,w,h,0,n*hy/5,w,Math.max(1,(n+1)*hy/5-n*hy/5),mix(0xff4e9ee3,0xffc4e4f0,n/4d));
        rect(p,w,h,0,hy,w,h-hy,0xff78a960);
        // Small pixel-clouds and irregular distant slopes, not two huge mirrors.
        for(int i=0;i<4;i++){int x=(i*37+7)%93*w/100,y=Math.max(1,hy*(1+i%2)/5),a=Math.max(2,w/(12+i*2)),hh=Math.max(1,h/48);
            rect(p,w,h,x-a/2,y,a,hh,0xffd8eef4);rect(p,w,h,x-a/3,y-hh/2,a*2/3,hh,0xffeef8f8);}
        for(int i=0;i<13;i++){
            int x=i*w/13,y=hy-(int)(hy*(.10+.12*Math.sin(i*.93+.5))),ww=w/13+2;
            rect(p,w,h,x,y,ww,Math.max(1,hy-y),0xff6e9f80);
            int y2=Math.max(y,hy-(int)(hy*(.05+.08*Math.sin(i*1.21+1.7))));
            rect(p,w,h,x,y2,ww,Math.max(1,hy-y2),0xff55865b);
        }
        for(int j=0;j<7;j++){int y=hy+(int)((h-hy)*(j*j/49d)),next=hy+(int)((h-hy)*((j+1)*(j+1)/49d));rect(p,w,h,0,y,w,Math.max(1,next-y),mix(0xff8cba75,0xff5c944e,j/6d));}
    }
    private static void cornersBackdrop(RideScenery.Paint p,int w,int h,int hy,int cx){
        rect(p,w,h,0,0,w,h,0xff364759);for(int i=0;i<5;i++)rect(p,w,h,0,i*hy/5,w,Math.max(1,(i+1)*hy/5-i*hy/5),mix(0xff526979,0xff263746,i/4d));
        rect(p,w,h,0,hy,w,h-hy,0xff646d78);
        for(int side:SIDES){int x=cx+side*Math.max(2,w/14);rect(p,w,h,side<0?x-w/7:x,Math.max(0,hy-h/8),w/7,Math.max(2,h/8),0xff435467);}
        // Distinct far bend cues give the route a visible next turn instead
        // of a flat pair of blank walls; the track hit plane never shifts.
        int sign=Math.max(4,w/25);rect(p,w,h,cx-sign*2,Math.max(0,hy-h/12),sign*4,Math.max(2,h/23),0xff283c4b);
        rect(p,w,h,cx-sign,Math.max(0,hy-h/12+h/80),sign*2,Math.max(1,h/100),0xffc3b77b);
    }
    private static int mix(int a,int b,double f){return 0xff000000|((int)(((a>>>16)&255)*(1-f)+((b>>>16)&255)*f)<<16)|((int)(((a>>>8)&255)*(1-f)+((b>>>8)&255)*f)<<8)|(int)((a&255)*(1-f)+(b&255)*f);}
    private static final class Painter{
        final RideScenery.Paint p;final int w,h,cx,edge,x,y,side;final double s;
        Painter(RideScenery.Paint p,int w,int h,int cx,int edge,int x,int y,int side,double s){this.p=p;this.w=w;this.h=h;this.cx=cx;this.edge=edge;this.x=x;this.y=y;this.side=side;this.s=s;}
        void r(double xx,double yy,double ww,double hh,int c){
            int a=x+(int)Math.round(xx*s),b=y-(int)Math.round((yy+hh)*s),r=a+Math.max(1,(int)Math.round(ww*s)),bottom=b+Math.max(1,(int)Math.round(hh*s));
            if(side<0)r=Math.min(r,cx-edge-2);else a=Math.max(a,cx+edge+2);
            if(r>a)rect(p,w,h,a,b,r-a,bottom-b,c);
        }
    }
    private static void rect(RideScenery.Paint p,int w,int h,int x,int y,int a,int b,int c){
        int xx=Math.max(0,x),yy=Math.max(0,y),r=Math.min(w,x+a),bottom=Math.min(h,y+b);
        if(r>xx&&bottom>yy)p.rect(xx,yy,r-xx,bottom-yy,c);
    }
}
