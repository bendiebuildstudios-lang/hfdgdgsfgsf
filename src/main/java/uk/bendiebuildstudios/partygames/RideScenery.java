package uk.bendiebuildstudios.partygames;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Cosmetic-only scenery. Screen-space rectangles project looping shapes at different depths.
 * Scenery is painted behind the existing ride rails, notes and judgement line. */
public enum RideScenery {
    WORLD("Blue Sky / World"), IMMERSIVE("Black Tunnel"),
    UFO("UFO Abduction"), MEGAPARTY("Mega Party"), UNDERWATER("Underwater"),
    VOLCANO("Volcano"), CANDYLAND("Candyland"), JUNGLE("Jungle Temple"),
    WINTER("Winter Wonderland"), SUNSET("Sunset Speedway"), RETRO("Retro Arcade"),
    HAUNTED("Haunted Mansion");
    enum Dimension { TWO_D("2D"), THREE_D("3D"), SCENIC_3D("Scenic3D"); final String title; Dimension(String title){this.title=title;} static Dimension parse(String value){return switch(value.trim().toLowerCase(Locale.ROOT)){case "2d"->TWO_D;case "3d"->THREE_D;case "scenic","scenic3d","curved3d"->SCENIC_3D;default->throw new IllegalArgumentException("Expected 2D, 3D or Scenic3D.");};} }
    Dimension legacyDimension(){return this==WORLD?Dimension.THREE_D:Dimension.TWO_D;}
    final String title;
    RideScenery(String title){this.title=title;}
    String id(){return name().toLowerCase(Locale.ROOT);}
    static List<String> names(){return Arrays.stream(values()).map(RideScenery::id).toList();}
    static RideScenery parse(String value){
        String id=value.trim().toLowerCase(Locale.ROOT).replace("_","").replace("-","").replace(" ","");
        return Arrays.stream(values()).filter(s->s.id().equals(id)).findFirst().orElseThrow(()->new IllegalArgumentException("Unknown theme."));
    }
    @FunctionalInterface interface Paint {void rect(int x,int y,int w,int h,int color);}
    private static final int[] SIDES={-1,1};
    private static final int[] PARTY={0xfff95bd7,0xff40e9ea,0xffffc654,0xffab7fff,0xff8af67a};
    private static final int[] CANDY={0xffff6fbb,0xffad90ff,0xff71d7d9,0xffffd689};
    private static int color(int r,int g,int b){return 0xff000000|(r<<16)|(g<<8)|b;}
    private static int mix(int a,int b,double f){
        f=Math.max(0,Math.min(1,f));return color((int)(((a>>16)&255)*(1-f)+((b>>16)&255)*f),(int)(((a>>8)&255)*(1-f)+((b>>8)&255)*f),(int)((a&255)*(1-f)+(b&255)*f));
    }
    private static int phase(long t,int duration){return (int)Math.floorMod(t,(long)duration);}
    private static double cycle(long t,int duration){return phase(t,duration)/(double)duration;}
    private static void box(Paint p,int x,int y,int w,int h,int c){if(w>0&&h>0)p.rect(x,y,w,h,c);}
    // Draw at most 24 horizontal bands per ellipse rather than one GUI
    // extraction node for every physical pixel on a high-resolution viewport.
    private static void disc(Paint p,int x,int y,int rx,int ry,int c){
        if(rx<1||ry<1)return;
        int rows=2*ry+1,bands=Math.min(rows,24);
        int lastX=Integer.MIN_VALUE,lastWidth=0,lastY=0,lastHeight=0;
        for(int i=0;i<bands;i++){
            int lo=i*rows/bands-ry,hi=(i+1)*rows/bands-ry,mid=(lo+hi-1)/2;
            int dx=(int)Math.round(rx*Math.sqrt(Math.max(0,1-mid*mid/(double)(ry*ry))));
            int xx=x-dx,width=dx*2+1,yy=y+lo,height=hi-lo;
            if(xx==lastX&&width==lastWidth&&lastY+lastHeight==yy){lastHeight+=height;continue;}
            if(lastHeight>0)box(p,lastX,lastY,lastWidth,lastHeight,c);
            lastX=xx;lastWidth=width;lastY=yy;lastHeight=height;
        }
        if(lastHeight>0)box(p,lastX,lastY,lastWidth,lastHeight,c);
    }
    // Bounded connected beam segments, avoiding thousands of tiny GUI nodes.
    private static void line(Paint p,int x,int y,int x2,int y2,int thick,int c){
        if(x==x2||y==y2){box(p,Math.min(x,x2),Math.min(y,y2),Math.abs(x2-x)+thick,Math.abs(y2-y)+thick,c);return;}
        int n=Math.max(Math.abs(x2-x),Math.abs(y2-y)),steps=Math.max(1,Math.min(48,(n+Math.max(1,thick)-1)/Math.max(1,thick)));
        for(int i=0;i<steps;i++){
            double a=i/(double)steps,b=(i+1d)/steps;
            int ax=x+(int)((x2-x)*a),ay=y+(int)((y2-y)*a),bx=x+(int)((x2-x)*b),by=y+(int)((y2-y)*b);
            box(p,Math.min(ax,bx),Math.min(ay,by),Math.abs(bx-ax)+thick,Math.abs(by-ay)+thick,c);
        }
    }
    // Station identity advances through a full ring. At an interval boundary
    // an existing station keeps its depth/color/side; only the departed one wraps.
    static int stationIdentity(int depth,int count,long t){return (int)Math.floorMod(depth+Math.floorDiv(t,1000L),(long)count);}
    static double stationApproach(int depth,int count,long t){return 1-(depth+1-cycle(t,1000))/count;}
    static float stationZ(int index,long t){
        double travel=Math.floorMod(t,6000L)*6.4/1000.0,z=2.6+index*6.4-travel;
        while(z< -2.8)z+=38.4;
        return (float)z;
    }
    static double stationFade(double approach){
        double a=Math.max(0,Math.min(1,approach/.07)),b=Math.max(0,Math.min(1,(1-approach)/.09));
        double v=Math.min(a,b);return v*v*(3-2*v);
    }
    private static int fade(int color,double factor){return (color&0x00ffffff)|((int)Math.round((color>>>24)*factor)<<24);}
    private static void star(Paint p,int x,int y,int r,int c){box(p,x-r,y,r*2+1,1,c);box(p,x,y-r,1,r*2+1,c);}
    private static void sky(Paint p,int w,int h,int top,int bottom){
        for(int i=0;i<18;i++){int y=i*h/18,y2=(i+1)*h/18;box(p,0,y,w,y2-y,mix(top,bottom,i/17.0));}
    }
    private static void drawPartyLights(Paint p,int w,int h,long t,double pulse){
        int cx=w/2,hy=h*35/100;double beat=.32+.68*pulse;
        for(int side:SIDES){
            // Narrow horizontal/vertical strips on a dark, stationary wall.
            for(int i=0;i<5;i++){
                int xx=cx+side*(w*31/100+i*w/31),yy=h*18/100+i*h/12;
                int hue=PARTY[Math.floorMod(i+side+phase(t,2000)/400,PARTY.length)];
                int c=fade(hue,.24+.60*beat);
                box(p,xx-w/35,yy,Math.max(2,w/17),Math.max(1,h/175),c);
                box(p,xx,yy+h/22,Math.max(1,w/320),Math.max(3,h/15),c);
            }
            for(int fixture=0;fixture<2;fixture++){
                int x=cx+side*(w*38/100-fixture*w/9),y=h*13/100;
                double swing=Math.sin(t/1450.0+side*.7+fixture);
                int tx=cx+side*(int)(w*(.29+.10*swing)),ty=hy+h/12;
                int hue=PARTY[Math.floorMod(fixture+side+phase(t,2500)/500,PARTY.length)];
                line(p,x,y,tx,ty,Math.max(1,h/180),fade(hue,.25+.28*beat));
            }
            // Haze drifts from fixed side emitters; softly fades at both ends.
            for(int k=0;k<3;k++){
                double f=cycle(t+k*760L+side*210L,2280);int xx=cx+side*(w*39/100)+(int)(Math.sin(f*3+k)*w*.015);
                int yy=h*88/100-(int)(f*h*.28),r=Math.max(2,(int)(w*(.014+.026*f)));
                int c=fade(0xff91a4bf,.10*stationFade(f));if((c>>>24)>0)disc(p,xx,yy,r,Math.max(2,r/3),c);
            }
        }
    }
    /** Stable identities pick different silhouettes, not merely alternate colors.
     * Every station remains outside the hit lanes and uses a bounded shape budget. */
    private void stationMotif(Paint p,int x,int y,int s,int side,int variant){
        int half=Math.max(1,s/2),q=Math.max(1,s/4),t=Math.max(1,s/6);
        switch(this){
            case WORLD->{
                switch(variant%3){
                    case 0->{box(p,x-s/7,y-s,s/4+1,s,0xff805635);disc(p,x,y-2*s,s*2,s,0xff378450);disc(p,x,y-2*s-s/3,s,s,0xff61a956);}
                    case 1->{box(p,x-s,y-q,s*2,q,0xff384d4e);box(p,x-s+q,y-t,s*2-2*q,t,0xff74c3d9);for(int j=-1;j<=1;j++){box(p,x+j*half,y-half,t,half,0xff518f46);box(p,x+j*half-t,y-half,t*2,t,j%2==0?0xffffdb5d:0xffee8b98);}}
                    default->{box(p,x-s,y-half,s*2,half,0xff6d8c7a);box(p,x-half,y-s,s,half,0xff8eaaa0);box(p,x+side*s,y-q,half,q,0xff83aa4a);}
                }
            }
            case IMMERSIVE->{
                if(variant%3==0){box(p,x-q,y-s*3,half+1,s*3,0xff181b28);box(p,x-q,y-s*3,half+1,t,0xff354253);}
                else if(variant%3==1){box(p,x-s,y-2*s,s*2,t,0xff252f40);box(p,x+s-t,y-2*s,t,s,0xff354253);}
                else{box(p,x-half,y-s,half,s,0xff141824);box(p,x-half,y-s,half,t,0xff334258);}
            }
            case UFO->{
                switch(variant%3){
                    case 0->{box(p,x-half,y-s*3,s,s*3,0xff2a5d64);box(p,x-half,y-s*2,s,t,0xff6df9a9);disc(p,x,y-s*3,s,half,0xff426f77);}
                    case 1->{box(p,x-q,y-2*s,half,2*s,0xff30434b);disc(p,x,y-2*s,s,half,0xff65869a);box(p,x-t,y-3*s,t*2,s,0xff76e6b3);box(p,x-half,y-q,s,q,0xff3a6974);}
                    default->{box(p,x-s,y-2*s,q,2*s,0xff2b5059);box(p,x+s-q,y-2*s,q,2*s,0xff2b5059);box(p,x-s,y-2*s,s*2,q,0xff547f8e);box(p,x-half,y-2*s+t,s,t,0xff78e5a8);}
                }
            }
            case UNDERWATER->{
                switch(variant%3){
                    case 0->{box(p,x,y-2*s,q,2*s,0xff2b9d85);for(int j=0;j<3;j++)disc(p,x+side*half,y-j*half,Math.max(1,s/3),Math.max(1,s/5),j%2==0?0xff4bd6a9:0xffbf8af2);}
                    case 1->{box(p,x-s,y-half,s*2,half,0xff465b65);box(p,x-half,y-s,s,half,0xff69818a);box(p,x-t,y-s-quarter(s),t*2,quarter(s),0xffc7adcc);}
                    default->{for(int j=-1;j<=1;j++){box(p,x+j*half,y-s-Math.abs(j)*half,t,s+Math.abs(j)*half,0xff3a8875);box(p,x+j*half-t,y-s-Math.abs(j)*half,t*3,t,0xff7ec9a9);}}
                }
            }
            case VOLCANO->{
                int basalt=0xff383038,rock=0xff5a3a37,lit=0xffff7a29,deep=0xff932f26;
                switch(variant){
                    case 0->{ // glowing lava pool, edged with cooled crust
                        box(p,x-s,y-half,s*2,half,basalt);box(p,x-s+q,y-quarter(s),s*2-2*q,quarter(s),deep);box(p,x-half,y-t,s,t,lit);box(p,x+side*s,y-quarter(s),q,quarter(s),rock);
                    }
                    case 1->{ // basalt arch
                        box(p,x-s,y-s*2,q,2*s,rock);box(p,x+s-q,y-2*s,q,2*s,rock);box(p,x-s,y-2*s,2*s,half,basalt);box(p,x-half,y-2*s,s,t,0xffbd5540);
                    }
                    case 2->{ // uneven cooled basalt pillars
                        for(int j=-1;j<=1;j++){int h=s+Math.abs(j-side)*q;box(p,x+j*half,y-h,Math.max(1,half-t),h, j==0?basalt:0xff4e4144);box(p,x+j*half,y-h,Math.max(1,half-t),t,0xff796565);}
                    }
                    case 3->{ // vent with orange fissure and warm rocks
                        box(p,x-half,y-half,s,half,basalt);box(p,x-quarter(s),y-s,half,half,rock);box(p,x-t,y-s,t*2,t,lit);box(p,x-side*half,y-t,half,t,deep);box(p,x+side*half,y-t,half,t,deep);
                    }
                    case 4->{ // lava falling through a cliff
                        box(p,x-s,y-2*s,s*2,2*s,rock);box(p,x-half,y-2*s,s,half,basalt);box(p,x-t,y-2*s,t*2,2*s,deep);box(p,x-t,y-2*s,t,2*s,lit);box(p,x-half,y-t,s,t,lit);
                    }
                    default->{ // low volcanic hill, not another tall copy
                        box(p,x-s,y-half,s*2,half,rock);box(p,x-half,y-s,s,half,basalt);box(p,x-quarter(s),y-s-t,half,t,lit);box(p,x+side*s,y-t,half,t,deep);
                    }
                }
            }
            case CANDYLAND->{
                int sweet=CANDY[variant%CANDY.length];
                switch(variant){
                    case 0->{box(p,x-1,y-2*s,Math.max(2,s/5),2*s,0xffe5c6bd);disc(p,x,y-2*s,s,s,sweet);disc(p,x,y-2*s,half,half,0xffeec9da);}
                    case 1->{for(int j=0;j<5;j++)box(p,x-t,y-(j+1)*half,t*2,half,j%2==0?0xfff8f0dc:0xffdf5b76);box(p,x-t,y-2*s-half,half,t*2,0xfff8f0dc);box(p,x+half-t,y-2*s-half,t*2,half,0xffdf5b76);}
                    case 2->{box(p,x-s,y-s,s*2,s,0xffb76879);box(p,x-s,y-s,s*2,q,sweet);box(p,x-half,y-s-q,s,q,0xfff7eccc);for(int j=-1;j<=1;j++)box(p,x+j*half,y-half,t,t,0xfffcf0d8);}
                    case 3->{disc(p,x-half,y-q,half,half,sweet);disc(p,x+half,y-q,half,half,CANDY[(variant+1)%CANDY.length]);}
                    case 4->{box(p,x-s,y-2*s,q,2*s,0xfff7ede2);box(p,x+s-q,y-2*s,q,2*s,0xfff7ede2);box(p,x-s,y-2*s,s*2,q,sweet);box(p,x-half,y-2*s-q,s,q,0xfff3cd86);}
                    default->{box(p,x-s,y-half,s*2,half,0xffe6b8a7);box(p,x-half,y-s,s,half,sweet);box(p,x-quarter(s),y-s-q,half,q,0xfff8eee2);}
                }
            }
            case JUNGLE->{
                switch(variant%3){
                    case 0->{box(p,x-s/3,y-3*s,Math.max(2,s/2),3*s,0xff64533f);disc(p,x,y-3*s,s*2,s,0xff306e42);disc(p,x+side*s,y-3*s,s,s,0xff4d8a4c);}
                    case 1->{box(p,x-s,y-half,s*2,half,0xff66745f);box(p,x-s,y-2*s,half,2*s,0xff89907a);box(p,x+half,y-2*s,half,2*s,0xff89907a);box(p,x-s,y-2*s,s*2,q,0xff526445);}
                    default->{box(p,x-half,y-s,s,s,0xff7c8670);box(p,x-s,y-half,s*2,half,0xff536b4b);box(p,x+side*q,y-s,q,half,0xff82a74b);}
                }
            }
            case WINTER->{
                switch(variant%3){
                    case 0->{box(p,x-s/5,y-s,s/3+1,s,0xff3e5564);for(int j=0;j<3;j++){int r=s-j*s/4;disc(p,x,y-s-j*s/2,r,half,j%2==0?0xffb9d8de:0xff71919c);}}
                    case 1->{disc(p,x,y-half,half,half,0xffdcecf5);disc(p,x,y-s,Math.max(1,s/3),Math.max(1,s/3),0xfff3faff);box(p,x-quarter(s),y-s-quarter(s),half,t,0xff815992);}
                    default->{box(p,x-s,y-half,s*2,half,0xff93adc5);for(int j=-1;j<=1;j++){int h=s+q*(j+1);box(p,x+j*half,y-h,q,h,0xffc6e5f4);box(p,x+j*half,y-h,t,h,0xff86b7d6);}}
                }
            }
            case SUNSET->{
                switch(variant){
                    case 0->{box(p,x-t,y-3*s,t*2,3*s,0xff30283d);box(p,x-t,y-3*s,s, t*2,0xff30283d);box(p,x+s-t,y-3*s,q,t,0xffffd192);}
                    case 1->{box(p,x-s,y-3*s,s*2,3*s,0xff553944);box(p,x-half,y-4*s,s,s,0xff443142);for(int j=0;j<3;j++){box(p,x-half,y-(j+1)*s,q,t,0xffe8a37c);box(p,x+q,y-(j+1)*s,q,t,0xffcd876e);}}
                    case 2->{box(p,x-s,y-half,s*2,half,0xff9f4657);box(p,x-half,y-s,s,half,0xff624d65);box(p,x-half,y-s+t,s,t,0xffd4a9a1);disc(p,x-half,y-t,q,q,0xff20212d);disc(p,x+half,y-t,q,q,0xff20212d);}
                    case 3->{box(p,x-s,y-2*s,s*2,2*s,0xff654052);box(p,x-s,y-2*s,s*2,q,0xffc4886d);box(p,x-half,y-3*s,s,s,0xff503344);}
                    case 4->{box(p,x-s,y-half,s*2,half,0xff397e87);box(p,x-quarter(s),y-s,s,half,0xff7899ad);box(p,x-quarter(s),y-s+t,s,t,0xffb4d0e0);disc(p,x-half,y-t,q,q,0xff20212d);disc(p,x+half,y-t,q,q,0xff20212d);}
                    default->{box(p,x-s/5,y-3*s,q,3*s,0xff392342);for(int j=-1;j<=1;j++)line(p,x,y-3*s,x+j*s*2,y-2*s,q,0xff392342);}
                }
            }
            case RETRO->{
                int c=PARTY[variant%PARTY.length];switch(variant%3){
                    case 0->{box(p,x-half,y-2*s,s,2*s,0xff392954);box(p,x-half,y-2*s,s,q,c);box(p,x-half,y-s,s,q,c);}
                    case 1->{box(p,x-s,y-2*s,q,2*s,0xff47336d);box(p,x+s-q,y-2*s,q,2*s,0xff47336d);box(p,x-s,y-2*s,s*2,t,c);}
                    default->{for(int j=-1;j<=1;j++){box(p,x+j*half,y-half-Math.abs(j)*q,half,half,0xff49346d);box(p,x+j*half,y-half-Math.abs(j)*q,half,t,c);}}
                }
            }
            case HAUNTED->{
                switch(variant%3){
                    case 0->{box(p,x-s/3,y-2*s,s*2/3+1,2*s,0xff343141);box(p,x-half,y-2*s,s,q,0xff606071);box(p,x-quarter(s),y-2*s+half,half+1,Math.max(1,s/3),0xffd8aa62);}
                    case 1->{box(p,x-s,y-half,s*2,half,0xff31303d);box(p,x-half,y-s,s,half,0xff555663);box(p,x-quarter(s),y-s-half,half,half,0xff5c5c6e);}
                    default->{box(p,x-s,y-2*s,q,2*s,0xff34323c);box(p,x+s-q,y-2*s,q,2*s,0xff34323c);box(p,x-s,y-2*s,s*2,q,0xff56505d);box(p,x-t,y-2*s+q,t*2,half,0xffd6b27a);}
                }
            }
            case MEGAPARTY->{}
        }
    }
    private static int quarter(int s){return Math.max(1,s/4);}
    void draw(Paint target,int w,int h,long t,double pulse){
        if(w<12||h<12)return;
        Paint p=(x,y,bw,bh,c)->{int left=Math.max(0,x),top=Math.max(0,y),right=Math.min(w,x+bw),bottom=Math.min(h,y+bh);if(right>left&&bottom>top)target.rect(left,top,right-left,bottom-top,c);};
        int cx=w/2,hy=h*35/100,nearY=h*78/100,scale=Math.max(1,Math.min(w,h)/30);
        double max=Math.min(w*.45,h*.69);
        int top=0xff060d24,bottom=0xff231844,ground=0xff18203c;
        switch(this){
            case WORLD->{top=0xff73bae9;bottom=0xffbce9ff;ground=0xff518b42;}
            case IMMERSIVE->{top=0xff03040a;bottom=0xff121420;ground=0xff0e1019;}
            case UFO->{top=0xff02091c;bottom=0xff18524b;ground=0xff0d252a;}
            case MEGAPARTY->{top=0xff020207;bottom=0xff08090f;ground=0xff0d0e14;}
            case UNDERWATER->{top=0xff083a59;bottom=0xff082036;ground=0xff224a59;}
            case VOLCANO->{top=0xff220c16;bottom=0xff962c17;ground=0xff3c1b1d;}
            case CANDYLAND->{top=0xff344877;bottom=0xff9d517d;ground=0xff633d6e;}
            case JUNGLE->{top=0xff102b24;bottom=0xff355c45;ground=0xff283b28;}
            case WINTER->{top=0xff0b2949;bottom=0xff527ba7;ground=0xff304c6b;}
            case SUNSET->{top=0xff40224e;bottom=0xffe38755;ground=0xff4f2b45;}
            case RETRO->{top=0xff10092d;bottom=0xff39145e;ground=0xff19132f;}
            case HAUNTED->{top=0xff090e22;bottom=0xff303c52;ground=0xff222033;}
            default->{}
        }
        sky(p,w,h,top,bottom);box(p,0,hy,w,h-hy,ground);
        // Stationary distant silhouettes, near features advance with track perspective.
        switch(this){
            case WORLD->{for(int i=0;i<7;i++){int x=(int)Math.floorMod(i*101L+t/240,w),y=hy/4+(i%3)*hy/6;disc(p,x,y,scale*3,scale,0xffe8f7ff);disc(p,x+scale*2,y+scale/2,scale*2,scale,0xfff7fbff);} }
            case IMMERSIVE->{for(int i=0;i<16;i++)star(p,(i*71+9)%w,(i*53+13)%Math.max(1,hy),1,0xff263042);}
            case UFO->{
                for(int i=0;i<48;i++)star(p,(i*97+17)%w,(i*37+5)%Math.max(1,hy),i%6==0?2:1,0xff85b9b5);
                int ux=cx+(int)(w*.25*Math.sin(t/2100.0)),uy=hy/2,rx=Math.max(8,w/12),ry=Math.max(3,h/28);
                for(int j=0;j<6;j++){int yy=uy+ry+j*scale;int span=rx/4+j*scale;box(p,ux-span,yy,span*2,scale,mix(0xff477c62,bottom,j/6.0));}
                disc(p,ux,uy,rx,ry,0xff647f9b);disc(p,ux,uy-ry/2,rx/2,ry,0xff63b9b4);
                for(int j=-2;j<=2;j++)box(p,ux+j*rx/3-1,uy+ry/3,3,2,phase(t+j*200,1000)<500?0xffddff8b:0xff4aaf7d);
            }
            case MEGAPARTY->drawPartyLights(p,w,h,t,pulse);
            case VOLCANO, JUNGLE, WINTER, HAUNTED->{
                for(int side:SIDES)for(int j=0;j<4;j++){
                    int sx=cx+side*(w/7+j*w/9),base=hy,peak=base-h/(3+j);
                    int c=mix(ground,top,.65-j*.12);
                    for(int y=peak;y<base;y+=Math.max(1,scale)){int r=(y-peak)/2;box(p,sx-r,y,r*2+1,scale,c);}
                    if(this==WINTER)disc(p,sx,peak+scale,scale*2,scale,0xffdcecf4);
                    if(this==VOLCANO)box(p,sx-scale,peak,2*scale,Math.max(1,(base-peak)/3),0xffbd522b);
                }
                if(this==HAUNTED)disc(p,w*3/4,hy/3,scale*3,scale*3,0xffa9b4bf);
            }
            case SUNSET->{disc(p,cx,hy-h/10,Math.max(8,h/8),Math.max(5,h/10),0xffffbc79);for(int j=0;j<5;j++){int y=hy-h/10+j*scale*2;box(p,cx-h/8,y,h/4,scale,mix(top,bottom,.7));}
                int base=hy;
                for(int side:SIDES)for(int j=0;j<7;j++){int bw=Math.max(4,w/(22+j%3*5)),xx=cx+side*(w/10+j*w/18),bh=h*(8+(j*7)%16)/100,color=mix(ground,top,.3+j*.06);
                    box(p,xx-bw/2,base-bh,bw,bh,color);if(j%3==0)box(p,xx-bw/4,base-bh-h/32,bw/2,h/32,color);
                    for(int k=1;k<=2;k++)if((j+k)%3!=0)box(p,xx-bw/4,base-bh+k*bh/3,Math.max(1,bw/5),Math.max(1,h/180),0xffbc8b74);
                }
            }
            case RETRO->{for(int side:SIDES)for(int j=1;j<=5;j++){int x=cx+side*j*w/12;line(p,cx,hy,x,h,1,0xff5a3d80);}for(int j=0;j<9;j++)box(p,0,hy+(int)(h*.6*j*j/81),w,1,0xff5a3d80);}
            case UNDERWATER->{for(int j=0;j<7;j++){int x=j*w/7+(int)(Math.sin(t/2500.0+j)*w/12);line(p,x,0,x+scale*4,hy+h/8,1,0xff23637a);}}
            case CANDYLAND->{for(int j=0;j<6;j++){int x=(j*w/5+scale*2)%w,y=hy/3+(j%2)*scale;disc(p,x,y,scale*3,scale,CANDY[j%CANDY.length]);}}
            default->{}
        }
        // Advancing scenic objects, clipped outside the hit lanes, with fixed deterministic spacing.
        if(this!=MEGAPARTY)for(int depth=11;depth>=0;depth--){
            int i=stationIdentity(depth,12,t);double progress=stationApproach(depth,12,t),k=.06+.94*progress*progress;
            double opacity=stationFade(progress);if(opacity<=.01)continue;
            Paint scenic=opacity>=.999?p:(x,y,bw,bh,c)->p.rect(x,y,bw,bh,fade(c,opacity));
            int y=hy+(int)((nearY-hy)*k),s=Math.max(2,(int)(h*.105*k));
            for(int side:SIDES){
                int x=cx+(int)(side*max*(1.08+.12*(i%3))*k);
                stationMotif(scenic,x,y,s,side,Math.floorMod(i+(side>0?2:0),6));
            }
        }
        // Light effects above or to the outer edge of the lanes; no flashes of the entire screen.
        int count=this==MEGAPARTY?0:this==WINTER||this==UFO?26:20;
        for(int i=0;i<count;i++){
            int side=(i%2==0?-1:1);double f=cycle(t+i*379L,1500+(i%5)*310);
            int x=cx+side*(int)(max*(.64+.75*f)),y=(int)(hy+(nearY-hy)*f*f-h*.25*((i%5)/5.0));
            int r=1+(int)(f*scale*.55);int c=switch(this){
                case MEGAPARTY,RETRO,CANDYLAND->PARTY[i%PARTY.length];
                case UNDERWATER->0xff74adbf;case VOLCANO->0xfff58a4b;case WINTER->0xffd7eef2;
                case UFO->0xff85e7a5;case JUNGLE->0xffa1c57a;case HAUNTED->0xff8897b9;
                default->0xffe4a36a;
            };
            c=fade(c,stationFade(f));if((c>>>24)==0)continue;
            if(this==UNDERWATER)disc(p,x,y-r,r,r,c);else if(this==MEGAPARTY||this==WINTER)star(p,x,y,r+(int)(pulse*scale),c);else box(p,x,y,r,r,c);
        }
    }
}
