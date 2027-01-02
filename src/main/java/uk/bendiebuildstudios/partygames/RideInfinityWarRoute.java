package uk.bendiebuildstudios.partygames;

/** Visual-only Infinity War journey. Absolute route positions stay fixed as the
 * scenery passes; different chapters are not copies of the Avengers city. */
final class RideInfinityWarRoute {
    private RideInfinityWarRoute(){}
    private static final float SPACING=12.8f, SPEED=.0064f;
    private static final int[] SIDES={-1,1};
    private static final int GOLD=0xffdbad64, ORANGE=0xfff0a052, VIOLET=0xffa881d8, TEAL=0xff62dcd6;
    private static final int[] STONES={0xffb77fed,0xff68b8ec,0xffe9a052,0xffed6878,0xff79cd96,0xfff3d984};
    // sky, horizon, terrain, rock, accent
    private static final int[][] COLORS={
        {0xff42365c,0xff987da1,0xff645c80,0xff77738e,0xff8ac6e3},
        {0xff644454,0xffd08b64,0xff976b59,0xffb18468,0xffffcc73},
        {0xff816092,0xffdc987e,0xff9c6b62,0xffb08676,0xffdfb3f0},
        {0xff729b90,0xffd1c58f,0xff829452,0xff59713e,0xff92e3d5},
        {0xff735e8f,0xffc2a9b1,0xff6b8154,0xff637456,0xffbba5ef},
        {0xffa06278,0xfff0bd84,0xff9a8a58,0xff655845,0xffffd585}
    };
    static int chapter(long t,long duration){return Math.min(5,(int)(6.0*Math.max(0,Math.min(t,Math.max(1,duration)-1))/Math.max(1,duration)));}
    static float z(long station,long time){return (float)(station*SPACING-Math.max(0,time)*SPEED);}
    private static long arrival(long n){return Math.round(n*SPACING/SPEED);}
    private static int mix(int a,int b,double f){
        f=Math.max(0,Math.min(1,f));return 0xff000000|((int)(((a>>>16)&255)*(1-f)+((b>>>16)&255)*f)<<16)|((int)(((a>>>8)&255)*(1-f)+((b>>>8)&255)*f)<<8)|(int)((a&255)*(1-f)+(b&255)*f);
    }
    private static int color(long t,long duration,int i){
        double pos=Math.max(0,Math.min(5.9999,6.0*t/Math.max(1,duration)));int c=(int)pos;
        double f=Math.max(0,(pos-c-.72)/.28);return mix(COLORS[c][i],COLORS[Math.min(5,c+1)][i],f*f*(3-2*f));
    }
    private static int shade(int c,double f){return mix(0xff141421,c,f);}
    @FunctionalInterface private interface Shape{void b(float x,float y,float z,float w,float h,float d,int c);}
    private static void block(Shape p,float x,float y,float z,float w,float h,float d,int c){p.b(x-w/2,y,z-d/2,w,h,d,c);}
    private static void ring(Shape p,float y,float r,int c,int segments){
        for(int i=0;i<segments;i++){double a=i*2*Math.PI/segments;block(p,(float)Math.cos(a)*r,y+(float)Math.sin(a)*r,0,r*.31f,r*.31f,.18f,c);}
    }
    private static void ridge(Shape p,int rock,int accent,int variant){
        for(int i=0;i<4;i++){float h=.8f+(3-i)*.30f;block(p,(i-1.5f)*.91f,i*.34f,i*.28f,1.4f,h,2.9f-i*.36f,shade(rock,.70+.07*i));}
        block(p,.64f,2.22f,.66f,.74f,.63f,.7f,accent);
    }
    private static void debris(Shape p,int rock,int accent,int v){
        for(int i=0;i<5;i++){float x=(i-2)*.61f,y=1.1f+(i%3)*.86f,z=(i%2-.5f)*1.6f;block(p,x,y,z,.62f+(i%2)*.38f,.43f+(i%3)*.18f,.72f,shade(rock,.68+.08*i));}
        block(p,0,.16f,0,3.3f,.26f,2.2f,rock);block(p,-.54f,2.4f,.4f,.30f,.17f,.42f,accent);
    }
    private static void forge(Shape p,int rock,int accent,int v){
        block(p,0,.1f,0,3.8f,.30f,3.0f,rock);
        for(int s:SIDES){block(p,s*1.32f,.4f,0,.42f,3.65f,.65f,shade(rock,.65));block(p,s*1.32f,3.7f,-.1f,.62f,.45f,.85f,accent);}
        block(p,0,2.5f,0,2.45f,.22f,.65f,GOLD);ring(p,2.84f,1.0f,accent,12);
        block(p,0,2.46f,-.22f,.58f,.58f,.5f,0xffffe6aa);
        for(int j=-1;j<=1;j++)block(p,j*.85f,.4f,-.74f,.46f,.36f,.45f,ORANGE);
    }
    private static void titan(Shape p,int rock,int accent,int v){
        // Asymmetric shattered arches and tipped strata, unlike an urban skyline.
        for(int i=0;i<4;i++){float x=(i-1.5f)*.66f;block(p,x,i*.76f,0,.92f,1.05f,1.62f,shade(rock,.70+i*.06));}
        block(p,1.45f,2.55f,0,1.08f,.65f,1.50f,accent);
        block(p,-1.48f,0,.1f,.46f,1.55f,.62f,shade(rock,.69));block(p,-1.4f,1.55f,.1f,.8f,.46f,.76f,rock);
        for(int i=0;i<3;i++)block(p,(i-1)*1.1f,.03f,-1.05f,.74f,.32f,.56f,shade(rock,.59));
    }
    private static void hillside(Shape p,int rock,int accent,int v){
        for(int i=0;i<4;i++)block(p,0,i*.4f,0,4.1f-i*.73f,.4f,3.0f-i*.49f,shade(rock,.62+i*.10));
        block(p,-.8f,1.4f,0,.17f,1.3f,.18f,0xff65553a);block(p,-.8f,2.55f,0,2.2f,.30f,1.0f,0xff5e8b51);block(p,-.8f,2.85f,0,1.25f,.24f,1.35f,0xff789e56);
        block(p,1.1f,.15f,-.65f,.72f,.17f,.75f,accent);
    }
    private static void tech(Shape p,int rock,int accent,int v){
        block(p,0,.04f,0,3.5f,.2f,2.75f,rock);block(p,0,.25f,0,1.8f,.46f,1.50f,shade(rock,.56));
        for(int s:SIDES){block(p,s*1.05f,.23f,.25f,.56f,1.65f,.72f,rock);block(p,s*1.05f,1.88f,.25f,.55f,.22f,.75f,accent);block(p,s*.73f,.95f,-.1f,.1f,.13f,.85f,TEAL);}
        block(p,0,1.62f,0,1.38f,.14f,1.25f,GOLD);
    }
    private static void portal(Shape p,int rock,int accent,int v){
        block(p,0,0,0,3.7f,.20f,2.1f,rock);ring(p,2.04f,1.56f,ORANGE,16);ring(p,2.04f,1.34f,0xffffd18c,16);
        for(int i=0;i<5;i++){double a=(i+v*.19)*Math.PI*2/5;block(p,(float)Math.cos(a)*1.88f,2.12f+(float)Math.sin(a)*1.71f,-.09f,.13f,.14f,.12f,GOLD);}
    }
    private static void shield(Shape p,int rock,int accent,int v){
        block(p,0,0,0,4.2f,.23f,2.7f,rock);
        for(int i=0;i<7;i++){float x=(i-3)*.53f,y=1.12f+(3-Math.abs(i-3))*.31f;block(p,x,.25f,0,.22f,y,1.10f,accent);block(p,x,y+.25f,0,.45f,.12f,1.18f,TEAL);}
    }
    private static void gauntlet(Shape p,int rock,int accent,int v){
        block(p,0,.02f,0,2.9f,.27f,2.5f,shade(rock,.64));
        block(p,0,.29f,0,1.38f,1.05f,.78f,GOLD);
        block(p,0,1.34f,0,1.72f,1.13f,.86f,0xffc9924c);
        for(int i=0;i<4;i++){float x=(i-1.5f)*.40f;block(p,x,2.47f,0,.33f,1.1f+(i==1?.24f:0),.60f,GOLD);block(p,x,2.60f,-.37f,.24f,.25f,.16f,STONES[i]);}
        block(p,-1.05f,1.62f,0,.42f,.98f,.62f,GOLD);block(p,-1.05f,1.96f,-.38f,.26f,.25f,.14f,STONES[4]);block(p,0,1.79f,-.47f,.50f,.48f,.22f,STONES[5]);
    }
    private static void worldObject(Shape p,int chapter,int variant){
        int rock=COLORS[chapter][3],accent=COLORS[chapter][4];
        switch(chapter){
            case 0->{if(variant%3==0)portal(p,rock,accent,variant);else debris(p,rock,accent,variant);}
            case 1->{if(variant%3==0)forge(p,rock,accent,variant);else if(variant%3==1)ridge(p,rock,accent,variant);else debris(p,rock,accent,variant);}
            case 2->{if(variant%3==0)portal(p,rock,accent,variant);else if(variant%3==1)titan(p,rock,accent,variant);else ridge(p,rock,accent,variant);}
            case 3->{if(variant%3==0)tech(p,rock,accent,variant);else hillside(p,rock,accent,variant);}
            case 4->{if(variant%3==0)shield(p,rock,accent,variant);else if(variant%3==1)tech(p,rock,accent,variant);else portal(p,rock,accent,variant);}
            default->{if(variant%3==0)gauntlet(p,rock,accent,variant);else if(variant%3==1)hillside(p,rock,accent,variant);else portal(p,rock,accent,variant);}
        }
    }
    private static void station(Shape p,long n,long duration,float z,boolean extreme){
        int c=chapter(arrival(n),duration);
        for(int side:SIDES){
            int v=(int)Math.floorMod(n+(side>0?1:0),6);
            float x=side*(extreme?6.6f:5.8f),scale=v%2==0?1f:.86f;
            Shape near=(a,b,d,w,h,len,color)->p.b(x+a*scale,-1.64f+b*scale,z+d,w*scale,h*scale,len,color);
            worldObject(near,c,v);
            if(extreme||v%3==1){
                float farX=side*(extreme?11.4f:9.7f);
                Shape far=(a,b,d,w,h,len,col)->p.b(farX+a*.86f,-1.64f+b*.93f,z+d+3.2f,w*.86f,h*.93f,len,shade(col,.86));
                if(c<=2)ridge(far,COLORS[c][3],COLORS[c][4],v);else hillside(far,COLORS[c][3],COLORS[c][4],v);
            }
        }
    }
    static void draw3D(RideScenery3D.Boxes p,long time,long duration,boolean extreme,double pulse){
        float width=extreme?15f:12.5f,ceiling=extreme?15:12;
        int sky=color(time,duration,0),horizon=color(time,duration,1),floor=color(time,duration,2);
        p.add(-width,-1.84f,-4,width*2,.14f,51,floor);
        p.add(-width-.08f,-1.72f,-4,.08f,ceiling,51,sky);p.add(width,-1.72f,-4,.08f,ceiling,51,sky);
        p.add(-width,-1.72f,47,width*2,ceiling,.08f,horizon);p.add(-width,-1.72f,-4.1f,width*2,ceiling,.08f,sky);p.add(-width,ceiling-1.72f,-4,width*2,.08f,51,sky);
        for(int s:SIDES)p.add(s<0?-width:1.85f,-1.69f,-4,width-1.85f,.035f,51,shade(floor,.85));
        long first=Math.max(0,(long)Math.floor((Math.max(0,time)*SPEED-4)/SPACING));
        Shape sink=(x,y,z,w,h,d,c)->{if(z+d>=-4&&z<47)p.add(x,y,z,w,h,d,c);};
        for(long n=first;n<=first+4;n++){float z=z(n,time);if(z>=-4&&z<=46)station(sink,n,duration,z,extreme);}
        // Distant celestial discs and colored points, never occupying hit lanes.
        for(int i=0;i<9;i++){float x=SIDES[i%2]*(5.2f+(i%4)*1.75f),y=5.3f+(i%3)*1.4f;float s=.07f+(i%3)*.055f;p.add(x,y,43-i*.15f,s,s,.08f,mix(horizon,COLORS[chapter(time,duration)][4],.75));}
        float moonX=chapter(time,duration)%2==0?-8.5f:8.5f;
        for(int j=-3;j<=3;j++){float w=(float)Math.sqrt(1-j*j/16.0)*3.6f;p.add(moonX-w/2,7.5f+j*.45f,45,w,.45f,.12f,mix(horizon,ORANGE,.55));}
    }
    static void draw2D(RideScenery.Paint target,int w,int h,long time,long duration,double pulse){
        if(w<12||h<12)return;
        RideScenery.Paint p=(x,y,a,b,c)->{int x0=Math.max(0,x),y0=Math.max(0,y),x1=Math.min(w,x+a),y1=Math.min(h,y+b);if(x1>x0&&y1>y0)target.rect(x0,y0,x1-x0,y1-y0,c);};
        int hy=h*35/100,cx=w/2,sky=color(time,duration,0),horizon=color(time,duration,1),floor=color(time,duration,2);
        for(int i=0;i<18;i++){int y=i*hy/18,y1=(i+1)*hy/18;p.rect(0,y,w,y1-y,mix(sky,horizon,i/17.0));}
        p.rect(0,hy,w,h-hy,floor);
        int moonX=chapter(time,duration)%2==0?w*20/100:w*80/100,r=Math.max(2,h/17);
        for(int j=-6;j<=6;j++){int bw=Math.max(1,(int)(r*Math.sqrt(1-j*j/49.0))),yy=h/9+j*r/7;p.rect(moonX-bw,yy,2*bw+1,Math.max(1,r/7+1),mix(horizon,ORANGE,.55));}
        for(int i=0;i<16;i++){int x=(i*107+33)%w,y=(i*47+11)%Math.max(1,hy);if(Math.abs(x-cx)>w/5)p.rect(x,y,Math.max(1,h/250),Math.max(1,h/250),mix(horizon,TEAL,.65));}
        float unit=Math.min(w*.056f,h*.10f);
        Shape projected=(x,y,z,bw,bh,bd,col)->{
            float k=2.7f/(2.7f+Math.max(0,z+1f)),s=unit*(.65f+2.15f*k)*k;
            int xx=Math.round(cx+x*s),yy=Math.round(hy+h*.43f*k-(y+1.64f+bh)*s);
            p.rect(xx,yy,Math.max(1,Math.round(bw*s)),Math.max(1,Math.round(bh*s)),col);
        };
        long first=Math.max(0,(long)Math.floor((Math.max(0,time)*SPEED-4)/SPACING));
        for(long n=first+4;n>=first;n--){float z=z(n,time);if(z>=-1&&z<=46)station(projected,n,duration,z,false);}
        int dot=Math.max(1,(int)(h*.004*(1+Math.max(0,Math.min(1,pulse)))));
        for(int i=0;i<12;i++){double f=Math.floorMod(time+i*281L,2300L)/2300.0;int x=cx+SIDES[i%2]*(int)(w*(.32+.16*f)),y=hy+(int)(h*.38*f);p.rect(x,y,dot,dot,mix(floor,COLORS[chapter(time,duration)][4],.84));}
    }
}
