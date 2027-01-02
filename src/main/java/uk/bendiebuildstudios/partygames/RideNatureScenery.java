package uk.bendiebuildstudios.partygames;

import java.util.ArrayList;
import java.util.List;
import java.util.EnumMap;

/** Three open, richly themed rail environments. Bright continuous terrain,
 * individual roadside objects, layered distant landscapes, no black tunnel.
 * All geometry is decorative; the foreground hit lanes and timing are untouched. */
final class RideNatureScenery {
    private static final int[] SIDES={-1,1};
    private RideNatureScenery(){}
    private static final float FLOOR=-1.68f,NEAR=-4f,FAR=47f,LANE=1.82f;
    private static final double SPEED=.0064,SPACE=8.6;
    private static final int WHITE=0xfff7f0e7,PINK=0xffed8aba,RED=0xffdf5b75,MINT=0xff8edac4,BLUE=0xff89bde0,YELLOW=0xffffd992,PURPLE=0xffb099dc,WOOD=0xff846247,LEAF=0xff447f4a,STONE=0xff8b9880,SNOW=0xffe4f4fc,ICE=0xffa7d9ed;
    private record Palette(int sky,int haze,int ground,int trim,int distant){}
    private static final Palette[][] COLORS={
        {new Palette(0xffa7c9ff,0xfff8d6ec,0xfff0a9c2,0xfff7dada,0xffd39bd4),new Palette(0xffc3c2ff,0xfffcccc7,0xffc5a2dc,0xfff6d7b2,0xffb5b5f1),new Palette(0xff9edbdc,0xfffee8c4,0xffaadaae,0xffffd0a8,0xff92bfc2),new Palette(0xffd8bbef,0xffffd9dc,0xffe7a8c9,0xffffe4d4,0xffe1b4df)},
        {new Palette(0xff97cba9,0xffd9e6b2,0xff739953,0xff9daf6c,0xff5d845b),new Palette(0xff8fbca1,0xffd6d9a7,0xff668454,0xff97a47c,0xff526e59),new Palette(0xff8ed2c6,0xffc9e2b6,0xff649c73,0xff88b2a2,0xff567e68),new Palette(0xffb3caa1,0xffe8d9af,0xff7b9859,0xffa9b683,0xff658b5c)},
        {new Palette(0xffb0d7f5,0xffe4f5fc,0xffd7edf8,0xfff0fbff,0xffb1cadc),new Palette(0xffa8d3ef,0xffd5eefc,0xffb9e0f0,0xffe0f6ff,0xffa7c6dc),new Palette(0xffc3d9ee,0xffeeeafd,0xffdbeaf5,0xffeaf6ff,0xffa7bed7),new Palette(0xffa5cae8,0xffdceefa,0xffd2e8f2,0xfff2faff,0xff97b9d5)}
    };
    private record Box(float x,float y,float z,float w,float h,float d,int c){}
    private record Station(List<Box> near,List<Box> far){}
    @FunctionalInterface private interface Sink{void b(float x,float y,float z,float w,float h,float d,int color);default void floor(float x,float y,float z,float w,float h,float d,int c){b(x,y,z,w,h,d,c);}}
    private static final EnumMap<RideScenery,Station[][]> CACHE=new EnumMap<>(RideScenery.class);
    static boolean supports(RideScenery s){return s==RideScenery.CANDYLAND||s==RideScenery.JUNGLE||s==RideScenery.WINTER;}
    static int chapter(long time,long duration){return Math.min(3,(int)(Math.max(0,Math.min(time,Math.max(1,duration)-1))*4/Math.max(1,duration)));}
    static float stationZ(long station,long time){return (float)(station*SPACE-Math.max(0,time)*SPEED);}
    static long stationArrival(long index){return Math.round(index*SPACE/SPEED);}
    private static int paletteIndex(RideScenery s){return s==RideScenery.CANDYLAND?0:s==RideScenery.JUNGLE?1:2;}
    private static int shade(int c,double f){return 0xff000000|((int)(((c>>16)&255)*f)<<16)|((int)(((c>>8)&255)*f)<<8)|(int)((c&255)*f);}
    private static int mix(int a,int b,double f){f=Math.max(0,Math.min(1,f));return 0xff000000|((int)(((a>>16)&255)*(1-f)+((b>>16)&255)*f)<<16)|((int)(((a>>8)&255)*(1-f)+((b>>8)&255)*f)<<8)|(int)((a&255)*(1-f)+(b&255)*f);}
    private static int channel(Palette p,int c){return switch(c){case 0->p.sky;case 1->p.haze;case 2->p.ground;case 3->p.trim;default->p.distant;};}
    private static int color(RideScenery s,long time,long duration,int channel){
        double pos=Math.max(0,Math.min(3.999,time*4.0/Math.max(1,duration))),f=Math.max(0,((pos-Math.floor(pos))-.78)/.22);f=f*f*(3-2*f);
        int ch=(int)pos;var a=COLORS[paletteIndex(s)];return mix(channel(a[ch],channel),channel(a[Math.min(3,ch+1)],channel),f);
    }
    private static void b(Sink p,float x,float y,float z,float w,float h,float d,int c){if(w>0&&h>0&&d>0)p.b(x,y,z,w,h,d,c);}
    private static void obj(Sink p,float x,float y,float z,float w,float h,float d,int c){b(p,x-w/2,y,z-d/2,w,h,d,c);}
    private static void orb(Sink p,float x,float y,float z,float r,int c){
        for(int i=-2;i<=2;i++){float a=(float)Math.sqrt(1-i*i*.16)*r;obj(p,x,y+i*r*.38f,z,a*2,r*.39f,a*2,shade(c,.79+.052*(i+2)));}
    }
    private static void candyCane(Sink p,int v){
        int c=new int[]{RED,PURPLE,BLUE,MINT}[v%4];for(int i=0;i<7;i++)obj(p,-.28f,i*.30f,0,.31f,.30f,.31f,i%2==0?WHITE:c);
        obj(p,-.04f,2.10f,0,.80f,.30f,.31f,WHITE);obj(p,.35f,1.82f,0,.30f,.57f,.31f,c);
        obj(p,.35f,1.65f,0,.30f,.17f,.31f,WHITE);
    }
    private static void lollipop(Sink p,int v){
        int c=new int[]{PINK,YELLOW,MINT,PURPLE,BLUE}[v%5];obj(p,0,0,0,.17f,1.82f,.17f,WHITE);
        orb(p,0,2.02f,0,.69f,c);
        obj(p,0,1.90f,-.64f,.98f,.13f,.08f,WHITE);obj(p,0,1.65f,-.68f,.14f,.65f,.08f,WHITE);
        obj(p,.25f,2.19f,-.59f,.35f,.13f,.07f,WHITE);
    }
    private static void cupcake(Sink p,int v){
        int c=new int[]{PINK,BLUE,MINT,PURPLE}[v%4];obj(p,0,0,0,1.03f,.33f,1.03f,0xffad805c);obj(p,0,.33f,0,1.28f,.36f,1.22f,0xffdfa77a);
        for(int i=-1;i<=1;i++)obj(p,i*.33f,.10f,-.62f,.10f,.46f,.08f,0xffbb8969);
        orb(p,0,.83f,0,.66f,c);orb(p,0,1.41f,0,.36f,WHITE);orb(p,0,1.74f,0,.12f,RED);
    }
    private static void wafer(Sink p,int v){
        int c=v%2==0?0xffe4b585:0xffbf926f;
        for(int i=0;i<3;i++){obj(p,0,i*.23f,0,1.45f,.15f,1.15f,c);obj(p,0,i*.23f+.15f,0,1.40f,.08f,1.11f,PINK);}
        obj(p,0,.69f,0,1.45f,.17f,1.15f,c);
        for(int i=-1;i<=1;i++){obj(p,i*.39f,.86f,0,.04f,.035f,1.08f,shade(c,.72));obj(p,0,.86f,i*.31f,1.38f,.035f,.04f,shade(c,.72));}
    }
    private static void gumdrops(Sink p,int v){
        for(int i=0;i<3;i++){float x=(i-1)*.58f,z=i%2*.47f-.20f;orb(p,x,.39f+(i%2)*.16f,z,.37f,new int[]{PINK,YELLOW,MINT,PURPLE,BLUE}[(i+v)%5]);}
        obj(p,0,0,0,1.9f,.10f,1.3f,0xffead4c0);
    }
    private static void chocolate(Sink p,int v){
        int c=0xff956247;obj(p,0,0,0,1.5f,.22f,1.50f,c);
        for(int j=0;j<3;j++)for(int k=0;k<2;k++)obj(p,(k-.5f)*.67f,.22f,(j-1)*.44f,.61f,.15f,.39f,shade(c,.86+j*.08));
        obj(p,0,.39f,-.74f,1.36f,.14f,.06f,PINK);
    }
    private static void candyCastle(Sink p,int v){
        int c=new int[]{PINK,PURPLE,MINT,YELLOW}[v%4];obj(p,0,0,0,3.9f,.28f,2.9f,0xffedccad);obj(p,0,.28f,0,2.8f,2.02f,1.8f,c);
        for(int s:new int[]{-1,1}){obj(p,s*1.5f,.28f,.24f,.75f,2.77f,.82f,WHITE);orb(p,s*1.5f,3.08f,.24f,.45f,c);}
        obj(p,0,2.30f,0,2.8f,.21f,1.98f,WHITE);for(int i=-2;i<=2;i++)obj(p,i*.54f,2.51f,0,.30f,.30f,1.82f,c);
        obj(p,0,.28f,-.95f,.80f,.95f,.09f,0xffb57a9e);obj(p,0,1.35f,-.95f,.37f,.37f,.10f,YELLOW);
    }
    private static void candyHill(Sink p,int v){
        int c=new int[]{PINK,PURPLE,MINT,YELLOW,BLUE}[v%5];
        for(int i=0;i<4;i++)obj(p,0,i*.51f,0,3.4f-i*.54f,.52f,2.8f-i*.48f,shade(c,.76+i*.075));
        for(int i=-1;i<=1;i++)obj(p,i*.7f,2.04f,-.46f,.28f,.19f,.30f,WHITE);
    }
    private static void candyTree(Sink p,int v){
        obj(p,0,0,0,.24f,2.36f,.24f,0xffdfaa91);
        orb(p,0,2.30f,0,.93f,new int[]{PINK,PURPLE,MINT,BLUE}[v%4]);orb(p,.55f,2.55f,.08f,.52f,WHITE);
        for(int i=-1;i<=1;i++)obj(p,i*.40f,1.91f,-.63f,.13f,.13f,.15f,RED);
    }
    private static void fern(Sink p,int v){
        obj(p,0,0,0,.11f,.90f,.12f,LEAF);
        for(int i=0;i<3;i++){float w=1.15f-i*.25f;obj(p,0,.20f+i*.24f,0,w,.075f,.21f,shade(LEAF,.9+i*.10));obj(p,0,.20f+i*.24f,0,.21f,.075f,w,shade(LEAF,.80+i*.10));}
        obj(p,0,.84f,0,.34f,.09f,.34f,0xffa6c16d);
    }
    private static void jungleTree(Sink p,int v){
        float h=2.55f+(v%3)*.43f;obj(p,0,0,0,.46f,h,.48f,WOOD);obj(p,.22f,.02f,.02f,.63f,.35f,.42f,WOOD);
        orb(p,0,h,0,.95f,LEAF);orb(p,.55f,h+.20f,0,.64f,0xff68965b);orb(p,-.48f,h+.03f,.36f,.66f,shade(LEAF,.82));
        for(int j=0;j<2;j++)obj(p,(j==0?-.54f:.52f),h-.72f,j*.37f-.2f,.09f,.62f,.09f,0xff7d9c63);
    }
    private static void bamboo(Sink p,int v){
        for(int i=-1;i<=1;i++){float x=i*.43f,h=1.65f+(i+1)*.35f;obj(p,x,0,0,.16f,h,.17f,0xff8bb16a);for(int j=1;j<4;j++)obj(p,x,j*h/4,0,.20f,.045f,.20f,0xff517c50);obj(p,x+(i%2==0?.18f:-.14f),h-.5f,.01f,.54f,.09f,.21f,LEAF);}
    }
    private static void ruin(Sink p,int v){
        obj(p,0,0,0,1.65f,.30f,1.45f,STONE);obj(p,0,.30f,0,1.32f,1.55f,.80f,shade(STONE,.75));
        for(int s:new int[]{-1,1})obj(p,s*.44f,.38f,-.43f,.16f,1.36f,.10f,STONE);
        obj(p,0,1.85f,0,1.56f,.23f,1.0f,STONE);obj(p,0,2.08f,0,1.20f,.18f,.83f,shade(STONE,1.1));
        obj(p,0,.36f,-.44f,.41f,.59f,.08f,0xff4c564d);obj(p,-.38f,1.20f,-.45f,.17f,.43f,.10f,LEAF);
    }
    private static void idol(Sink p,int v){
        obj(p,0,0,0,1.48f,.25f,1.36f,STONE);obj(p,0,.25f,0,1.06f,.62f,.82f,shade(STONE,.82));
        obj(p,0,.87f,0,1.20f,.97f,.91f,STONE);for(int s:new int[]{-1,1})obj(p,s*.29f,1.45f,-.47f,.31f,.16f,.09f,0xff53624e);
        obj(p,0,1.27f,-.52f,.23f,.34f,.15f,shade(STONE,.74));obj(p,0,1.08f,-.50f,.55f,.11f,.09f,0xff53624e);
        obj(p,0,1.84f,0,1.37f,.14f,1.00f,LEAF);
    }
    private static void temple(Sink p,int v){
        for(int i=0;i<4;i++)obj(p,0,i*.38f,0,4.4f-i*.74f,.39f,3.6f-i*.60f,shade(STONE,.78+i*.055));
        obj(p,0,1.52f,.14f,1.72f,1.39f,1.71f,STONE);obj(p,0,2.91f,.14f,2.0f,.19f,1.94f,shade(STONE,.83));
        obj(p,0,1.52f,-.74f,.57f,.90f,.09f,0xff414b42);for(int i=0;i<4;i++)obj(p,0,i*.33f,-1.7f+i*.26f,1.13f,.34f,.54f,shade(STONE,.92));
        obj(p,-1.65f,.61f,-.86f,.17f,1.09f,.14f,LEAF);
    }
    private static void waterfall(Sink p,int v){
        for(int i=0;i<3;i++)obj(p,0,i*.91f,0,3.3f-i*.49f,.92f,2.6f-i*.33f,shade(STONE,.72+i*.10));
        obj(p,-.28f,.12f,-1.35f,.62f,2.60f,.12f,0xff77c9ce);obj(p,-.38f,.33f,-1.43f,.19f,2.15f,.08f,0xffbdebf0);
        obj(p,0,.06f,-1.89f,2.65f,.05f,1.17f,0xff8ed5d6);orb(p,.98f,2.65f,.22f,.44f,LEAF);
    }
    private static void jungleFlowers(Sink p,int v){
        for(int i=0;i<3;i++){float x=(i-1)*.51f,h=.70f+i*.17f;obj(p,x,0,0,.10f,h,.10f,LEAF);orb(p,x,h,0,.26f,new int[]{RED,YELLOW,PURPLE}[(i+v)%3]);}
        obj(p,0,.14f,0,1.55f,.10f,.28f,LEAF);
    }
    private static void pine(Sink p,int v){
        float h=.93f+(v%4)*.25f;obj(p,0,0,0,.22f,h*1.2f,.22f,WOOD);
        for(int i=0;i<4;i++){float width=(1.55f-i*.26f)*(h*.72f);float y=.45f+i*.53f*h;obj(p,0,y,0,width,.52f*h,width,shade(0xff54858b,.84+i*.06));obj(p,0,y+.52f*h-.08f,0,width,.13f,width,SNOW);}
        obj(p,0,2.05f*h,0,.21f,.36f*h,.21f,SNOW);
    }
    private static void birch(Sink p,int v){
        float h=2.05f+(v%3)*.32f;obj(p,0,0,0,.19f,h,.19f,0xffe5e7e4);
        for(int i=0;i<4;i++)obj(p,0,.31f+i*.41f,-.10f,.19f,.10f,.07f,0xff586574);
        for(int s:new int[]{-1,1}){obj(p,s*.30f,h*.72f,0,.58f,.11f,.12f,0xffe5e7e4);obj(p,s*.57f,h*.72f,.0f,.13f,.60f,.12f,0xffe5e7e4);}
        obj(p,0,h,0,.45f,.15f,.48f,SNOW);
    }
    private static void snowman(Sink p,int v){
        orb(p,0,.45f,0,.51f,SNOW);orb(p,0,1.12f,0,.41f,WHITE);orb(p,0,1.70f,0,.32f,SNOW);
        obj(p,0,1.40f,0,.74f,.14f,.25f,v%2==0?RED:BLUE);
        for(int s:new int[]{-1,1}){obj(p,s*.11f,1.77f,-.30f,.07f,.07f,.05f,0xff37434e);obj(p,s*.56f,1.12f,0,.52f,.09f,.11f,WOOD);}
        obj(p,0,1.61f,-.36f,.11f,.12f,.19f,0xffdf954e);obj(p,0,1.99f,0,.76f,.10f,.72f,0xff40576b);obj(p,0,2.08f,0,.49f,.35f,.48f,0xff40576b);
        for(int i=0;i<2;i++)obj(p,0,.7f+i*.26f,-.42f,.09f,.09f,.07f,0xff536472);
    }
    private static void ice(Sink p,int v){
        for(int i=-1;i<=1;i++){float h=.48f+(i+1)*.35f+(v%2)*.17f;obj(p,i*.48f,0,0,.40f,h,.46f,ICE);obj(p,i*.48f,h,0,.26f,.20f,.29f,0xffd7f3fe);obj(p,i*.48f-.08f,.12f,-.25f,.08f,h*.65f,.05f,WHITE);}
        obj(p,0,0,0,1.75f,.095f,1.03f,0xffb4d8e8);
    }
    private static void sled(Sink p,int v){
        for(int s:new int[]{-1,1}){obj(p,s*.39f,.04f,0,.12f,.13f,1.43f,WOOD);obj(p,s*.39f,.14f,-.59f,.12f,.22f,.19f,WOOD);obj(p,s*.39f,.15f,.59f,.12f,.23f,.18f,WOOD);}
        obj(p,0,.25f,0,1.08f,.17f,1.3f,RED);for(int i=-1;i<=1;i++)obj(p,i*.30f,.43f,0,.055f,.04f,1.25f,0xffb57661);
        obj(p,0,.42f,.57f,1.08f,.36f,.12f,WOOD);
    }
    private static void cabin(Sink p,int v){
        obj(p,0,0,0,3.4f,.26f,2.65f,SNOW);obj(p,0,.26f,0,2.9f,1.95f,2.3f,0xffaa8768);
        for(int i=0;i<3;i++)obj(p,0,2.21f+i*.24f,0,3.4f-i*.55f,.25f,2.8f-i*.25f,SNOW);
        obj(p,0,.26f,-1.17f,.64f,1.25f,.10f,WOOD);for(int s:new int[]{-1,1})obj(p,s*.89f,1.08f,-1.18f,.57f,.46f,.08f,YELLOW);
        obj(p,1.04f,2.69f,.14f,.31f,.49f,.33f,0xff997d70);obj(p,1.04f,3.18f,.14f,.45f,.14f,.43f,SNOW);
    }
    private static void snowHill(Sink p,int v){
        for(int i=0;i<4;i++)obj(p,0,i*.52f,0,3.98f-i*.68f,.53f,3.1f-i*.42f,shade(i==3?SNOW:0xffb7d8e9,.81+i*.06));
    }
    private static List<Box> boxes(java.util.function.Consumer<Sink> model){
        var out=new ArrayList<Box>();model.accept((x,y,z,w,h,d,c)->out.add(new Box(x,y,z,w,h,d,c)));return List.copyOf(out);
    }
    private static Station make(RideScenery theme,int chapter,int n){
        List<Box> near=boxes(p->{
            int kind=(n+chapter*3)%12;
            switch(theme){
                case CANDYLAND->{switch(kind){case 0,7->candyCane(p,n);case 1,8->lollipop(p,n);case 2,9->cupcake(p,n);case 3->wafer(p,n);case 4,10->gumdrops(p,n);case 5->chocolate(p,n);default->{lollipop(p,n);obj(p,.55f,0,.40f,.42f,.29f,.43f,YELLOW);}}}
                case JUNGLE->{switch(kind){case 0,8->jungleTree(p,n);case 1,6->fern(p,n);case 2,9->ruin(p,n);case 3,10->bamboo(p,n);case 4->idol(p,n);case 5,11->jungleFlowers(p,n);default->{fern(p,n);obj(p,.50f,0,.34f,.43f,.32f,.47f,STONE);}}}
                case WINTER->{switch(kind){case 0,7->pine(p,n);case 1,8->birch(p,n);case 2,9->snowman(p,n);case 3,10->ice(p,n);case 4,11->sled(p,n);case 5->pine(p,n+2);default->{ice(p,n);orb(p,.55f,.26f,.44f,.28f,SNOW);}}}
                default->{}
            }
        });
        List<Box> far=boxes(p->{
            switch(theme){
                case CANDYLAND->{switch((chapter+n)%4){case 0->candyHill(p,n);case 1->candyCastle(p,n);case 2->candyTree(p,n);default->{candyHill(p,n);obj(p,.94f,2.16f,-.45f,.20f,.61f,.21f,WHITE);orb(p,.94f,2.88f,-.45f,.34f,PINK);}}}
                case JUNGLE->{switch((chapter+n)%4){case 0->temple(p,n);case 1->jungleTree(p,n);case 2->waterfall(p,n);default->{temple(p,n);obj(p,-1.1f,.30f,-1.4f,.38f,.55f,.4f,LEAF);}}}
                case WINTER->{switch((chapter+n)%4){case 0->snowHill(p,n);case 1->cabin(p,n);case 2->ice(p,n);default->birch(p,n);}}
                default->{}
            }
        });
        return new Station(near,far);
    }
    private static Station station(RideScenery theme,int chapter,int variant){
        Station[][] all=CACHE.computeIfAbsent(theme,s->new Station[4][12]);Station old=all[chapter][variant];if(old==null)all[chapter][variant]=old=make(theme,chapter,variant);return old;
    }
    /** Only side scenery may rise through the note corridor; distant sky, floors and tall foliage are safe. */
    private static void clip(Sink p,float x,float y,float z,float w,float h,float d,int c){
        float lo=Math.max(NEAR,z),hi=Math.min(FAR,z+d);if(hi<=lo||w<=0||h<=0)return;
        if(y+h<=FLOOR+.065f||y>=3.35f||x+w<=-LANE||x>=LANE){p.b(x,y,lo,w,h,hi-lo,c);return;}
        if(x< -LANE)p.b(x,y,lo,-LANE-x,h,hi-lo,c);
        if(x+w>LANE)p.b(LANE,y,lo,x+w-LANE,h,hi-lo,c);
    }
    private static void emit(Sink p,List<Box> boxes,float cx,float z,int side,float scale){
        for(Box q:boxes){float x=side>0?cx+q.x*scale:cx-(q.x+q.w)*scale;
            clip(p,x,FLOOR+q.y*scale,z+q.z*scale,q.w*scale,q.h*scale,q.d*scale,q.c);}
    }
    private static void terrain(Sink p,RideScenery theme,long t,long duration,boolean extreme){
        int sky=color(theme,t,duration,0),haze=color(theme,t,duration,1),land=color(theme,t,duration,2),trim=color(theme,t,duration,3),far=color(theme,t,duration,4);
        float width=extreme?14.5f:11f;
        p.floor(-width,FLOOR-.20f,NEAR,width*2,.18f,51f,land);
        int verge=theme==RideScenery.JUNGLE?0xff438c3f:theme==RideScenery.CANDYLAND?0xffffd28a:theme==RideScenery.WINTER?0xffe4eff8:shade(land,.90);
        p.floor(-width,FLOOR-.027f,NEAR,width-LANE,.025f,51f,verge);p.floor(LANE,FLOOR-.027f,NEAR,width-LANE,.025f,51f,verge);
        if(theme==RideScenery.JUNGLE){
            for(int side:SIDES){
                float x=side<0?-LANE-.48f:LANE;
                p.floor(x,FLOOR-.002f,NEAR,.48f,.018f,51f,0xff6eaa4f);
                for(int i=0;i<7;i++){float z=(float)(Math.floorMod(t+i*1130L,8100L)/8100.0*48+NEAR);
                    float xx=side*(2.05f+(i%3)*.28f);
                    p.b(xx-.14f,FLOOR+.018f,z,.28f,.09f,.25f,i%2==0?0xff78b84e:0xff326c3a);}
            }
        }
        // Pale horizon and high distant sky conceal room leakage without a nearby black box.
        for(int i=0;i<4;i++){
            float y=FLOOR+i*3.3f;int c=mix(haze,sky,i/3.0);
            p.b(-width-.09f,y,NEAR,.08f,3.31f,51.1f,c);p.b(width+.01f,y,NEAR,.08f,3.31f,51.1f,c);
            p.b(-width,y,47.01f,width*2,3.31f,.08f,c);
        }
        p.b(-width,FLOOR+13.3f,NEAR,width*2,.07f,51.1f,sky);
        for(int side:SIDES){float x=side<0?-width:width-1.10f;
            // Different low terrain contours along the far verge. Winter has individually spaced trees
            // near the track, not a repetitive curtain of background trees.
            for(int i=0;i<3;i++){float z=29+i*5.4f;float xx=x+side*(i%2)*.18f;
                if(theme==RideScenery.WINTER){p.b(xx,FLOOR,z,1.05f,1.15f+i*.27f,3.3f,far);p.b(xx,FLOOR+1.15f+i*.27f,z+.45f,.78f,.27f,2.42f,SNOW);}
                else if(theme==RideScenery.CANDYLAND){p.b(xx,FLOOR,z,1.10f,1.18f+i*.22f,3.50f,far);p.b(xx,FLOOR+1.18f+i*.22f,z+.38f,.76f,.33f,2.72f,trim);}
                else {p.b(xx,FLOOR,z,1.10f,1.15f+i*.29f,3.35f,far);p.b(xx,FLOOR+1.15f+i*.29f,z+.41f,.84f,.25f,2.53f,0xff8ea56d);}
            }
        }
        if(theme==RideScenery.CANDYLAND){
            // Frosting clouds and candy-colored horizon, with a large distant cupcake island.
            for(int i=0;i<4;i++){float x=(i-1.5f)*5.5f,y=7.3f+(i%2)*1.0f,z=40.7f+(i%2)*2.1f;
                p.b(x-1.3f,y,z,2.6f,.35f,1.4f,trim);p.b(x-.7f,y+.35f,z+.16f,1.5f,.43f,1.1f,WHITE);}
        }else if(theme==RideScenery.JUNGLE){
            // Distant jungle canopy and a pale sunlit opening, not featureless dark walls.
            for(int i=0;i<4;i++){float x=(i<2?-1:1)*(4.0f+(i%2)*3.4f),y=4.8f+(i%2)*.52f;
                p.b(x-1.55f,y,43.0f,3.1f,.52f,1.57f,shade(far,.86));p.b(x-1.05f,y+.52f,43.27f,2.12f,.52f,1.09f,far);}
        }else {
            // Broad icy ridgelines and pale sky instead of an endless rear tree wall.
            for(int i=0;i<5;i++){float x=(i-2)*4.3f,y=1.45f+(i%3)*.51f;
                clip(p,x-2.4f,FLOOR,44.0f,4.8f,y+1.8f,1.9f,far);clip(p,x-1.5f,y+.08f,44.34f,3.0f,.82f,1.2f,SNOW);clip(p,x-.67f,y+.90f,44.65f,1.34f,.53f,.65f,WHITE);}
        }
        // Small grounded verge details move smoothly, leaving the lane and hit area untouched.
        for(int i=0;i<10;i++){float z=(float)(42-Math.floorMod(t+i*800L,8000L)/8000.0*46),x=(i%2==0?-1:1)*(2.10f+(i%3)*.36f);
            p.floor(x-.10f,FLOOR,z,.20f,.025f,.23f,trim);}
    }
    static void draw(RideScenery theme,RideScenery3D.Boxes target,long t,double pulse,long duration,boolean extreme){
        if(!supports(theme))throw new IllegalArgumentException("Not a nature scene");
        Sink p=new Sink(){public void b(float x,float y,float z,float w,float h,float d,int c){target.add(x,y,z,w,h,d,c);}public void floor(float x,float y,float z,float w,float h,float d,int c){target.floor(x,y,z,w,h,d,c);}};terrain(p,theme,t,duration,extreme);
        // Absolute station identity never wraps. Individual silhouettes progress
        // even through the end of a song; no nearby object teleports or repeats every second.
        long first=Math.max(0,(long)Math.floor((Math.max(0,t)*SPEED+NEAR)/SPACE));long last=first+7;
        for(long i=first;i<=last;i++){
            float z=stationZ(i,t);if(z<NEAR-3||z>FAR+2)continue;
            int c=chapter(stationArrival(i),duration),n=Math.floorMod((int)i,12),side=(i%2==0?-1:1);Station s=station(theme,c,n);
            float x=side*(2.74f+(n%3)*.18f);emit(p,s.near,x,z,side,extreme?1.10f:1f);
            // Jungle has a thicker, asymmetrical undergrowth border; the winter
            // and candy roads remain airy and their trees/sweets stay individual.
            if(theme==RideScenery.JUNGLE&&n%2==0){var small=station(theme,c,(n+1)%12);emit(p,small.near,-side*3.16f,z+2.35f,-side,.74f);}
            if(n%2==0){float fx=-side*(5.4f+(n%3)*.55f);emit(p,s.far,fx,z+2.85f,-side,extreme?1.18f:1f);}
            if(extreme&&n%3==1){var alt=station(theme,c,(n+5)%12);emit(p,alt.far,side*8.4f,z+4.2f,side,1.03f);}
        }
    }
    /** Candyland-only foreground pass. Uses the original flat background, horizon,
     * station perspective and fades; only the objects travelling past the player change. */
    static void drawCandy2DProps(RideScenery.Paint target,int w,int h,long time,long duration){
        if(w<12||h<12)return;
        int cx=w/2,hy=h*35/100,nearY=h*78/100;double max=Math.min(w*.45,h*.69);
        for(int depth=11;depth>=0;depth--){
            long absolute=depth+Math.floorDiv(time,1000L);
            int identity=RideScenery.stationIdentity(depth,12,time);double progress=RideScenery.stationApproach(depth,12,time),k=.06+.94*progress*progress,opacity=RideScenery.stationFade(progress);
            if(opacity<=.01)continue;int ground=hy+(int)((nearY-hy)*k),size=Math.max(2,(int)(h*.14*k));
            for(int side:SIDES){
                if(!RideScenery.CANDYLAND.stationVisible(identity,side))continue;
                // The track/hit rings use the inner .55 spread. Keep silhouettes on the outer verge.
                int anchor=cx+(int)(side*max*(1.40+.12*(identity%3))*k),edge=(int)Math.round(cx+side*max*.86*k);
                RideScenery.Paint p=(x,y,bw,bh,c)->{
                    int left=Math.max(0,x),right=Math.min(w,x+bw),top=Math.max(0,y),bottom=Math.min(h,y+bh);
                    if(side<0)right=Math.min(right,edge);else left=Math.max(left,edge);
                    if(right>left&&bottom>top){int alpha=(int)Math.round((c>>>24)*opacity);if(alpha>0)target.rect(left,top,right-left,bottom-top,(alpha<<24)|(c&0xffffff));}
                };
                // A full 16-design cycle for each side, rather than four near-identical
                // objects. The absolute station seed remains the same across each frame.
                int variant=Math.floorMod(Math.floorDiv(absolute,3)*5+(side>0?7:0),16);
                candyFlat(p,anchor,ground,size,variant);
            }
        }
    }
    private static void flatBox(RideScenery.Paint p,int x,int y,int w,int h,int c){if(w>0&&h>0)p.rect(x,y,w,h,c);}
    private static void flatDisc(RideScenery.Paint p,int x,int y,int rx,int ry,int c){
        if(rx<1||ry<1)return;
        for(int j=-ry;j<=ry;j++){int dx=(int)(rx*Math.sqrt(Math.max(0,1-j*j/(double)(ry*ry))));flatBox(p,x-dx,y+j,2*dx+1,1,c);}
    }
    private static void candyFlat(RideScenery.Paint p,int x,int y,int s,int n){
        int q=Math.max(1,s/4),tiny=Math.max(1,s/8),half=Math.max(1,s/2);
        int a=new int[]{PINK,YELLOW,MINT,PURPLE,BLUE,RED}[Math.floorMod(n,6)],b=new int[]{RED,BLUE,PURPLE,PINK,YELLOW,MINT}[Math.floorMod(n,6)];
        switch(n){
            case 0->{ // Striped lollipop
                flatBox(p,x-tiny,y-2*s,tiny*2,2*s,WHITE);flatDisc(p,x,y-2*s,s,s,a);flatDisc(p,x,y-2*s,half,half,WHITE);flatDisc(p,x,y-2*s,q,q,b);
            }
            case 1->{ // Tall candy cane
                for(int i=0;i<8;i++)flatBox(p,x-q,y-(i+1)*q,q*2,q,i%2==0?WHITE:b);
                flatBox(p,x-q,y-2*s-q,s,q,WHITE);flatBox(p,x+s-q*2,y-2*s-q,q*2,q*3,b);flatBox(p,x+s-q*2,y-2*s+q,q*2,q,WHITE);
            }
            case 2->{ // Cupcake
                flatBox(p,x-s,y-s,s*2,s,0xffd6a074);for(int j=-2;j<=2;j++)flatBox(p,x+j*q,y-s,tiny,s,0xffad7654);
                flatDisc(p,x,y-s,s,half,a);flatDisc(p,x,y-s-half,half,half,WHITE);flatDisc(p,x,y-s-half*2,q,q,RED);
            }
            case 3->{ // Chocolate bar
                flatBox(p,x-s,y-s*2,s*2,s*2,0xff865840);for(int j=0;j<3;j++)for(int i=0;i<2;i++)flatBox(p,x-s+tiny+i*s,y-2*s+tiny+j*s*2/3,s-tiny*2,Math.max(1,s*2/3-tiny*2),0xffb88259);
                flatBox(p,x-s,y-half,s*2,half,a);flatBox(p,x-q,y-half,q*2,half,WHITE);
            }
            case 4->{ // Gumdrop cluster
                for(int i=-1;i<=1;i++){int c=new int[]{a,b,YELLOW}[i+1];flatDisc(p,x+i*half,y-q,half,half+(i%2==0?q:0),c);flatBox(p,x+i*half-half,y-q,half*2,q,c);}
            }
            case 5->{ // Ice cream cone
                for(int j=0;j<s;j++){int width=Math.max(1,(s-j)*2/3);flatBox(p,x-width/2,y-s+j,width,1,0xffc08d62);}
                flatDisc(p,x,y-s,s,half,a);flatDisc(p,x+q,y-s-half,half,half,b);flatDisc(p,x-q,y-s-half,half,half,WHITE);
            }
            case 6->{ // Wafer stack
                for(int i=0;i<4;i++){flatBox(p,x-s,y-(i+1)*q,s*2,q,0xffdda575);flatBox(p,x-s,y-(i+1)*q,s*2,tiny,i%2==0?a:WHITE);}for(int j=-2;j<=2;j++)flatBox(p,x+j*q,y-q*4,tiny,q*4,0xffb87b58);
            }
            case 7->{ // Wrapped sweet
                flatDisc(p,x,y-half,s,half,a);for(int j=0;j<q*3;j++){int r=q+j/2;flatBox(p,x-s-j,y-half-r,1,r*2+1,b);flatBox(p,x+s+j,y-half-r,1,r*2+1,b);}flatDisc(p,x,y-half,half,q,WHITE);
            }
            case 8->{ // Pink pastry ring
                flatDisc(p,x,y-s,s,s,0xffc68b64);flatDisc(p,x,y-s,s-q,s-q,a);flatDisc(p,x,y-s,half,half,0xff8b5976);
                for(int j=0;j<6;j++){double angle=j*Math.PI/3;flatBox(p,x+(int)(Math.cos(angle)*s*.7),y-s+(int)(Math.sin(angle)*s*.7),tiny,q,WHITE);}
            }
            case 9->{ // Frosted cookie
                flatDisc(p,x,y-s,s,s,0xffd5ae79);flatDisc(p,x,y-s,s-q,s-q,a);for(int j=0;j<5;j++)flatDisc(p,x+(j%3-1)*half,y-s+(j%2)*half-q,tiny,tiny,0xff936149);
            }
            case 10->{ // Candy castle
                flatBox(p,x-s,y-s*2,s*2,s*2,a);for(int j=-1;j<=1;j+=2){flatBox(p,x+j*s-q,y-s*2-q,q*2,s*2+q,WHITE);flatDisc(p,x+j*s,y-s*2-q,half,q,b);}
                flatBox(p,x-s,y-s*2,s*2,q,WHITE);flatBox(p,x-q,y-s,q*2,s,b);flatBox(p,x-q,y-s*2+half,q*2,q,YELLOW);
            }
            case 11->{ // Fruit-shaped sweet / sour candy
                flatDisc(p,x-half,y-s,half+q,s,RED);flatDisc(p,x+half,y-s,half+q,s,a);flatBox(p,x-tiny,y-2*s-q,tiny*2,half,0xff6b954e);flatDisc(p,x+q,y-2*s-q,half,q,MINT);
            }
            case 12->{ // Marshmallow stack
                for(int j=0;j<3;j++){flatBox(p,x-half-j*q/2,y-(j+1)*half,s+j*q,half,WHITE);flatBox(p,x-half-j*q/2,y-(j+1)*half,s+j*q,tiny,j%2==0?a:b);}
                flatDisc(p,x,y-3*half,q,q,RED);
            }
            case 13->{ // Peppermint wheel on a plinth
                flatBox(p,x-q,y-half,q*2,half,WHITE);flatDisc(p,x,y-s-q,s,s,WHITE);
                for(int j=-s;j<=s;j++){int dx=(int)(s*Math.sqrt(Math.max(0,1-j*j/(double)(s*s))));if(j%Math.max(1,q*2)<q)flatBox(p,x-dx,y-s-q+j,2*dx+1,1,b);}
                flatDisc(p,x,y-s-q,q,q,a);
            }
            case 14->{ // Candy tree
                flatBox(p,x-tiny,y-2*s,tiny*2,2*s,0xffc58f77);flatDisc(p,x,y-2*s,s,s,a);flatDisc(p,x-half,y-2*s+q,half,half,b);flatDisc(p,x+half,y-2*s-q,half,half,WHITE);
            }
            default->{ // Candy cottage
                flatBox(p,x-s,y-s,s*2,s,a);for(int j=0;j<s;j++){int r=Math.max(1,(j+1));flatBox(p,x-r,y-2*s+j,r*2+1,1,b);}flatBox(p,x-q,y-half,q*2,half,0xffb77e68);flatBox(p,x-half-q,y-s,q*2,q*2,WHITE);flatBox(p,x+q,y-s,q*2,q*2,WHITE);
            }
        }
    }

}
