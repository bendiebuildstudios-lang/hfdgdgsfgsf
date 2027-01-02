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
    enum Dimension { TWO_D("2D"), THREE_D("3D"); final String title; Dimension(String title){this.title=title;} static Dimension parse(String value){return switch(value.trim().toLowerCase(Locale.ROOT)){case "2d"->TWO_D;case "3d"->THREE_D;default->throw new IllegalArgumentException("Expected 2D or 3D.");};} }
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
    private static final int[] PARTY={0xfff95bd7,0xff40e9ea,0xffffc654,0xffab7fff,0xff8af67a};
    private static final int[] CANDY={0xffff6fbb,0xffad90ff,0xff71d7d9,0xffffd689};
    private static int color(int r,int g,int b){return 0xff000000|(r<<16)|(g<<8)|b;}
    private static int mix(int a,int b,double f){
        f=Math.max(0,Math.min(1,f));return color((int)(((a>>16)&255)*(1-f)+((b>>16)&255)*f),(int)(((a>>8)&255)*(1-f)+((b>>8)&255)*f),(int)((a&255)*(1-f)+(b&255)*f));
    }
    private static int phase(long t,int duration){return (int)Math.floorMod(t,(long)duration);}
    private static double cycle(long t,int duration){return phase(t,duration)/(double)duration;}
    private static void box(Paint p,int x,int y,int w,int h,int c){if(w>0&&h>0)p.rect(x,y,w,h,c);}
    private static void disc(Paint p,int x,int y,int rx,int ry,int c){
        if(rx<1||ry<1)return;
        for(int j=-ry;j<=ry;j++){int dx=(int)Math.round(rx*Math.sqrt(Math.max(0,1-j*j/(double)(ry*ry))));box(p,x-dx,y+j,dx*2+1,1,c);}
    }
    private static void line(Paint p,int x,int y,int x2,int y2,int thick,int c){
        int n=Math.max(Math.abs(x2-x),Math.abs(y2-y));
        for(int i=0;i<=n;i+=Math.max(1,thick)){double f=n==0?0:i/(double)n;box(p,x+(int)((x2-x)*f),y+(int)((y2-y)*f),thick,thick,c);}
    }
    private static void star(Paint p,int x,int y,int r,int c){box(p,x-r,y,r*2+1,1,c);box(p,x,y-r,1,r*2+1,c);}
    private static void sky(Paint p,int w,int h,int top,int bottom){
        for(int i=0;i<18;i++){int y=i*h/18,y2=(i+1)*h/18;box(p,0,y,w,y2-y,mix(top,bottom,i/17.0));}
    }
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
            case MEGAPARTY->{top=0xff160a3b;bottom=0xff462451;ground=0xff261744;}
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
        sky(p,w,h,top,bottom);box(p,0,hy+h/9,w,h,ground);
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
            case MEGAPARTY->{
                int dx=cx,dy=hy/3,r=Math.max(6,h/13);
                disc(p,dx,dy,r,r,0xff8278ad);
                for(int j=-r;j<r;j+=Math.max(2,r/4)){int span=(int)Math.sqrt(r*r-j*j);box(p,dx-span,dy+j,span*2,1,PARTY[Math.floorMod(j+phase(t,1500)/300,PARTY.length)]);}
                for(int side:new int[]{-1,1}){int endpoint=cx+side*(w/3+(int)(w*.10*Math.sin(t/900.0+side)));line(p,dx,dy+r,endpoint,h/2,scale,PARTY[Math.floorMod(side+phase(t,2000)/400,PARTY.length)]);}
            }
            case VOLCANO, JUNGLE, WINTER, HAUNTED->{
                for(int side:new int[]{-1,1})for(int j=0;j<4;j++){
                    int sx=cx+side*(w/7+j*w/9),base=hy+h/9,peak=base-h/(3+j);
                    int c=mix(ground,top,.65-j*.12);
                    for(int y=peak;y<base;y+=Math.max(1,scale)){int r=(y-peak)/2;box(p,sx-r,y,r*2+1,scale,c);}
                    if(this==WINTER)disc(p,sx,peak+scale,scale*2,scale,0xffdcecf4);
                    if(this==VOLCANO)box(p,sx-scale,peak,2*scale,Math.max(1,(base-peak)/3),0xffbd522b);
                }
                if(this==HAUNTED)disc(p,w*3/4,hy/3,scale*3,scale*3,0xffa9b4bf);
            }
            case SUNSET->{disc(p,cx,hy-h/10,Math.max(8,h/8),Math.max(5,h/10),0xffffbc79);for(int j=0;j<5;j++){int y=hy-h/10+j*scale*2;box(p,cx-h/8,y,h/4,scale,mix(top,bottom,.7));}}
            case RETRO->{for(int side:new int[]{-1,1})for(int j=1;j<=5;j++){int x=cx+side*j*w/12;line(p,cx,hy,x,h,1,0xff5a3d80);}for(int j=0;j<9;j++)box(p,0,hy+(int)(h*.6*j*j/81),w,1,0xff5a3d80);}
            case UNDERWATER->{for(int j=0;j<7;j++){int x=j*w/7+(int)(Math.sin(t/2500.0+j)*w/12);line(p,x,0,x+scale*4,hy+h/8,1,0xff23637a);}}
            case CANDYLAND->{for(int j=0;j<6;j++){int x=(j*w/5+scale*2)%w,y=hy/3+(j%2)*scale;disc(p,x,y,scale*3,scale,CANDY[j%CANDY.length]);}}
            default->{}
        }
        // Advancing scenic objects, clipped outside the hit lanes, with fixed deterministic spacing.
        for(int i=11;i>=0;i--){
            double progress=1-(i+1-cycle(t,1000))/12.0,k=.06+.94*progress*progress;
            int y=hy+(int)((nearY-hy)*k),s=Math.max(2,(int)(h*.105*k));
            for(int side:new int[]{-1,1}){
                int x=cx+(int)(side*max*(1.08+.12*(i%3))*k);
                switch(this){
                    case WORLD->{box(p,x-s/7,y-s,s/4+1,s,0xff805635);disc(p,x,y-2*s,s*2,s,0xff378450);disc(p,x,y-2*s-s/3,s,s,0xff61a956);}
                    case IMMERSIVE->{box(p,x-s/4,y-s*3,s/2+1,s*3,0xff181b28);box(p,x-s/4,y-s*3,s/2+1,Math.max(1,s/6),0xff354253);}
                    case UFO->{box(p,x-s/2,y-s*3,s,s*3,0xff2a5d64);box(p,x-s/2,y-s*2,s,Math.max(1,s/5),0xff6df9a9);disc(p,x,y-s*3,s,s/2,0xff426f77);}
                    case MEGAPARTY->{int c=PARTY[Math.floorMod(i+side+phase(t,2200)/440,PARTY.length)];box(p,x-s/2,y-2*s,s,2*s,0xff443e71);box(p,x-s/2,y-s*2,s,Math.max(2,s/4),c);star(p,x,y-s*3,s,c);}
                    case UNDERWATER->{box(p,x,y-2*s,Math.max(1,s/4),2*s,0xff2b9d85);for(int j=0;j<3;j++)disc(p,x+side*s/2,y-j*s/2,Math.max(1,s/3),Math.max(1,s/5),j%2==0?0xff4bd6a9:0xffbf8af2);}
                    case VOLCANO->{box(p,x-s/2,y-s,s,s,0xff542829);box(p,x-s/2,y-s,s,Math.max(1,s/4),0xffe26b28);box(p,x+side*s,y-s/2,Math.max(1,s/2),Math.max(1,s/2),0xff962b18);}
                    case CANDYLAND->{box(p,x-1,y-2*s,Math.max(2,s/5),2*s,0xffe5c6bd);disc(p,x,y-2*s,s,s,CANDY[i%CANDY.length]);disc(p,x,y-2*s,s/2,s/2,0xffeec9da);}
                    case JUNGLE->{box(p,x-s/3,y-3*s,Math.max(2,s/2),3*s,0xff64533f);disc(p,x,y-3*s,s*2,s,0xff306e42);disc(p,x+side*s,y-3*s,s,s,0xff4d8a4c);}
                    case WINTER->{box(p,x-s/5,y-s,s/3+1,s,0xff3e5564);for(int j=0;j<3;j++){int r=s-j*s/4;disc(p,x,y-s-j*s/2,r,Math.max(1,s/2),j%2==0?0xffb9d8de:0xff71919c);}}
                    case SUNSET->{box(p,x-s/5,y-3*s,Math.max(1,s/4),3*s,0xff392342);for(int j=-1;j<=1;j++)line(p,x,y-3*s,x+j*s*2,y-2*s,Math.max(1,s/4),0xff392342);}
                    case RETRO->{int c=PARTY[i%PARTY.length];box(p,x-s/2,y-2*s,s,2*s,0xff392954);box(p,x-s/2,y-2*s,s,Math.max(1,s/4),c);box(p,x-s/2,y-s,s,Math.max(1,s/4),c);}
                    case HAUNTED->{box(p,x-s/3,y-2*s,s*2/3+1,2*s,0xff343141);box(p,x-s/2,y-2*s,s,Math.max(1,s/4),0xff606071);box(p,x-s/4,y-s*3/2,s/2+1,Math.max(1,s/3),0xffd8aa62);}
                    default->{}
                }
            }
        }
        // Light effects above or to the outer edge of the lanes; no flashes of the entire screen.
        int count=this==MEGAPARTY?64:this==WINTER||this==UFO?26:20;
        for(int i=0;i<count;i++){
            int side=(i%2==0?-1:1);double f=cycle(t+i*379L,1500+(i%5)*310);
            int x=cx+side*(int)(max*(.64+.75*f)),y=(int)(hy+(nearY-hy)*f*f-h*.25*((i%5)/5.0));
            int r=1+(int)(f*scale*.55);int c=switch(this){
                case MEGAPARTY,RETRO,CANDYLAND->PARTY[i%PARTY.length];
                case UNDERWATER->0xff74adbf;case VOLCANO->0xfff58a4b;case WINTER->0xffd7eef2;
                case UFO->0xff85e7a5;case JUNGLE->0xffa1c57a;case HAUNTED->0xff8897b9;
                default->0xffe4a36a;
            };
            if(this==UNDERWATER)disc(p,x,y-r,r,r,c);else if(this==MEGAPARTY||this==WINTER)star(p,x,y,r+(int)(pulse*scale),c);else box(p,x,y,r,r,c);
        }
    }
}
