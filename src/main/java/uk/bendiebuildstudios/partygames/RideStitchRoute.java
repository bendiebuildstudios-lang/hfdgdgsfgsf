package uk.bendiebuildstudios.partygames;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** A continuous, sunny tropical route; the same absolute scenery stations
 * support the 2D panorama and the client-only 3D beach scene. */
final class RideStitchRoute {
    private RideStitchRoute(){}
    static final float GROUND=-1.70f,SPACE=10.0f,SPEED=.0064f,ROAD_EDGE=1.75f;
    private static final int SAND=0xffebd3a3,WATER=0xff43b7c9,FOAM=0xffdbf6e8,LEAF=0xff408d64,
        LEAF2=0xff69ad6e,WOOD=0xffaa7553,THATCH=0xffceaa65,WHITE=0xfffdf5df,
        CORAL=0xffe76f70,TURQUOISE=0xff65c7c9,YELLOW=0xffffd16b,BLUE=0xff5495d7,
        PURPLE=0xffa67dc5,INK=0xff25394c;
    private static final int[] SKY={0xff70bfdf,0xff7ec6df,0xff65bfd7,0xff80c0c7,0xffeb9b7e,0xffeda886};
    private static final int[] HORIZON={0xffd1e7d9,0xfff9e4b0,0xffc3eada,0xffd1e7ba,0xffffc48b,0xfff7dbac};
    private static final int[] TERRAIN={SAND,0xffd0cc94,SAND,0xff8fba77,0xffe3bc8a,SAND};
    private enum Set {PALMS,UMBRELLA,SURF_SHACK,FRUIT_STALL,PASTEL_HOUSE,BEACH_SIGN,SAIL,REEF,LOOKOUT,HILL,WATERFALL,FLOWERS,PARTY,UKULELE,STITCH,SURF_RACK,BEACH_CABANA}
    // Independent, deliberately asymmetric coast and town schedules.
    // Both sides visit all four designs in a chapter, not two alternates.
    private static final Set[][] LAND_ROUTE={
      {Set.PASTEL_HOUSE,Set.SURF_SHACK,Set.FRUIT_STALL,Set.PALMS},
      {Set.PASTEL_HOUSE,Set.FRUIT_STALL,Set.LOOKOUT,Set.FLOWERS},
      {Set.SURF_SHACK,Set.PASTEL_HOUSE,Set.STITCH,Set.BEACH_SIGN},
      {Set.HILL,Set.WATERFALL,Set.PASTEL_HOUSE,Set.PALMS},
      {Set.PARTY,Set.UKULELE,Set.PASTEL_HOUSE,Set.FRUIT_STALL},
      {Set.PASTEL_HOUSE,Set.SURF_SHACK,Set.PARTY,Set.FLOWERS}
    };
    private static final Set[][] BEACH_ROUTE={
      {Set.UMBRELLA,Set.SURF_RACK,Set.BEACH_CABANA,Set.BEACH_SIGN},
      {Set.BEACH_CABANA,Set.SURF_RACK,Set.UMBRELLA,Set.STITCH},
      {Set.SAIL,Set.LOOKOUT,Set.UMBRELLA,Set.REEF},
      {Set.FLOWERS,Set.BEACH_CABANA,Set.SURF_RACK,Set.UMBRELLA},
      {Set.UMBRELLA,Set.SURF_RACK,Set.BEACH_CABANA,Set.STITCH},
      {Set.SURF_RACK,Set.SAIL,Set.STITCH,Set.UMBRELLA}
    };
    private interface Shape{void box(float x,float y,float z,float w,float h,float d,int c);default void floor(float x,float y,float z,float w,float h,float d,int c){box(x,y,z,w,h,d,c);}}
    private record Box(float x,float y,float z,float w,float h,float d,int c){}
    record Station(long index,int side,int chapter,int slot,float depth){}
    private static int mix(int a,int b,double f){f=Math.max(0,Math.min(1,f));return 0xff000000|((int)(((a>>>16)&255)*(1-f)+((b>>>16)&255)*f)<<16)|((int)(((a>>>8)&255)*(1-f)+((b>>>8)&255)*f)<<8)|(int)((a&255)*(1-f)+(b&255)*f);}
    static int chapter(long t,long duration){return Math.min(5,(int)(Math.max(0,Math.min(t,Math.max(1,duration)-1))*6/Math.max(1,duration)));}
    private static int palette(int[] colors,long t,long duration){
        double p=Math.max(0,Math.min(5.999,t*6.0/Math.max(1,duration)));int i=(int)p;
        double f=Math.max(0,(p-i-.72)/.28);f=f*f*(3-2*f);
        return mix(colors[i],colors[Math.min(5,i+1)],f);
    }
    static Station station(long n,int side,long t,long duration){
        return new Station(n,side,chapter(Math.round(n*SPACE/SPEED),duration),Math.floorMod((int)(n%997)*3+(side<0?1:0),4),(float)(n*SPACE-Math.max(0,t)*SPEED));
    }
    private static List<Station> stations(long t,long duration){
        long first=(long)Math.floor((Math.max(0,t)*SPEED-5)/SPACE);
        var out=new ArrayList<Station>(16);
        for(long n=first;n<=first+8;n++)for(int side:new int[]{-1,1}){
            var s=station(n,side,t,duration);if(s.depth>=-6&&s.depth<=58)out.add(s);
        }
        return out;
    }
    private static void b(Shape p,float x,float y,float z,float w,float h,float d,int c){p.box(x-w/2,y,z-d/2,w,h,d,c);}
    private static void palm(Shape p,float x,float z,float scale,int lean){
        for(int i=0;i<5;i++)b(p,x+lean*i*.07f*scale,i*.54f*scale,z,.25f*scale,.58f*scale,.25f*scale,i%2==0?WOOD:0xffc28c58);
        float top=2.7f*scale,cx=x+lean*.28f*scale;
        b(p,cx,top,z,1.15f*scale,.23f*scale,1.0f*scale,LEAF);
        for(int side:new int[]{-1,1}){
            b(p,cx+side*.68f*scale,top-.13f*scale,z,1.32f*scale,.20f*scale,.48f*scale,LEAF2);
            b(p,cx+side*1.19f*scale,top-.34f*scale,z,.42f*scale,.23f*scale,.37f*scale,LEAF);
            b(p,cx,top-.12f*scale,z+side*.67f*scale,.45f*scale,.18f*scale,1.28f*scale,LEAF2);
        }
        for(int side:new int[]{-1,1})b(p,cx+side*.18f*scale,top-.27f*scale,z-.14f*scale,.27f*scale,.28f*scale,.25f*scale,0xff6e5540);
    }
    private static void flowers(Shape p,float x,float z,int n){
        for(int i=0;i<3;i++){float q=x+(i-1)*.52f,y=.38f+(i&1)*.18f;
            b(p,q,0,z,.10f,y,.10f,LEAF);
            b(p,q,y,z,.36f,.17f,.28f,(n+i)%2==0?CORAL:PURPLE);
            b(p,q,y+.045f,z-.145f,.14f,.105f,.05f,YELLOW);
        }
    }
    private static void roof(Shape p,float y,float w,float d,int c){
        for(int i=0;i<4;i++)b(p,0,y+i*.21f,0,w-i*.45f,.23f,d-i*.25f,c);
    }
    private static void hut(Shape p,boolean rental){
        b(p,0,0,0,3.55f,.17f,2.70f,WOOD);
        b(p,0,.17f,0,3.30f,1.95f,2.45f,rental?0xffb4d9c6:0xffe9bd91);
        b(p,0,.17f,-1.25f,.78f,1.25f,.08f,WOOD);
        for(int j:new int[]{-1,1}){
            b(p,j*1.06f,.75f,-1.25f,.65f,.52f,.06f,INK);
            b(p,j*1.06f,.79f,-1.29f,.55f,.43f,.05f,TURQUOISE);
        }
        roof(p,2.12f,3.85f,2.82f,rental?THATCH:CORAL);
        b(p,0,1.78f,-1.30f,2.52f,.32f,.08f,rental?CORAL:TURQUOISE);
        b(p,0,1.89f,-1.35f,1.82f,.09f,.05f,WHITE);
    }
    private static void surfboard(Shape p,float x,float z,float scale,int color){
        float h=2.15f*scale;
        b(p,x,0,z,.34f*scale,h*.80f,.19f*scale,color);
        b(p,x,h*.80f,z,.25f*scale,h*.13f,.18f*scale,color);
        b(p,x,h*.93f,z,.12f*scale,h*.07f,.14f*scale,color);
        b(p,x,h*.25f,z-.104f*scale,.34f*scale,.12f*scale,.035f*scale,WHITE);
        b(p,x,h*.42f,z-.104f*scale,.09f*scale,h*.28f,.035f*scale,YELLOW);
    }
    private static void umbrella(Shape p,float x,float z,int c){
        b(p,x,0,z,.12f,2.02f,.12f,WOOD);
        b(p,x,1.98f,z,2.15f,.14f,1.25f,c);
        b(p,x,1.98f,z,1.25f,.14f,2.15f,c);
        b(p,x,2.12f,z,1.40f,.12f,1.40f,WHITE);
        b(p,x,2.24f,z,.68f,.13f,.68f,c);
        b(p,x+1.05f,.10f,z,.86f,.15f,1.56f,WHITE);
        b(p,x+1.05f,.26f,z+.56f,.86f,.36f,.32f,c);
    }
    private static void stall(Shape p){
        b(p,0,0,0,2.8f,.92f,1.65f,WOOD);
        b(p,0,.92f,0,3.02f,.14f,1.80f,THATCH);
        for(int side:new int[]{-1,1})for(int front:new int[]{-1,1})b(p,side*1.29f,0,front*.72f,.12f,2.7f,.12f,WOOD);
        b(p,0,2.7f,0,3.1f,.18f,1.95f,TURQUOISE);
        for(int j=-3;j<=3;j++)b(p,j*.43f,2.57f,-.99f,.43f,.24f,.12f,j%2==0?YELLOW:WHITE);
        for(int j=-2;j<=2;j++)b(p,j*.43f,1.08f,-.32f,.28f,.29f,.30f,j%3==0?CORAL:j%3==1?YELLOW:LEAF2);
    }
    private static void sail(Shape p){
        b(p,0,.03f,0,2.75f,.35f,3.6f,WOOD);
        b(p,0,.38f,0,2.45f,.22f,3.22f,WHITE);
        b(p,0,.61f,0,.14f,3.18f,.14f,WOOD);
        for(int i=0;i<7;i++){
            float w=1.75f-i*.21f;
            b(p,w*.25f,.68f+i*.40f,0,w,.40f,.12f,i%2==0?WHITE:0xffeee5c9);
        }
        b(p,0,3.68f,0,.60f,.28f,.10f,CORAL);
        for(int side:new int[]{-1,1})b(p,side*1.51f,.07f,.42f,.34f,.22f,2.25f,WOOD);
    }
    private static void hill(Shape p,boolean falls){
        for(int i=0;i<5;i++)b(p,0,i*.94f,.44f,4.9f-i*.65f,.96f,4.4f-i*.55f,i%2==0?0xff638c68:0xff78a373);
        if(falls){b(p,0,.12f,-1.62f,.74f,3.88f,.16f,0xff7fd5df);b(p,0,.13f,-1.72f,.22f,3.69f,.10f,FOAM);b(p,0,.03f,-2.30f,3.2f,.085f,1.38f,WATER);}
    }
    private static void stitch(Shape p,long t){
        // Original voxel character: bright blue, large blue/lavender ears,
        // dark eyes and pale chest patch, a little companion on a surfboard.
        b(p,0,0,0,1.85f,.16f,.90f,CORAL);
        b(p,0,.16f,0,1.48f,.07f,.75f,YELLOW);
        for(int side:new int[]{-1,1})b(p,side*.24f,.23f,0,.38f,.31f,.40f,BLUE);
        b(p,0,.37f,0,.88f,.73f,.53f,BLUE);
        b(p,0,.43f,-.285f,.47f,.48f,.09f,0xff9bd6ea);
        b(p,0,1.02f,0,1.05f,.64f,.63f,BLUE);
        b(p,0,1.58f,0,.85f,.17f,.48f,BLUE);
        b(p,0,1.05f,-.325f,.58f,.28f,.12f,0xff8fcee4);
        b(p,0,1.27f,-.40f,.30f,.18f,.12f,INK);
        float twitch=.06f*(float)Math.sin(t/260.0);
        for(int side:new int[]{-1,1}){
            b(p,side*.32f,1.23f,-.34f,.25f,.29f,.08f,INK);
            b(p,side*.28f,1.42f,-.385f,.075f,.08f,.03f,WHITE);
            b(p,side*.68f,1.22f+twitch*side,-.01f,.38f,.57f,.22f,BLUE);
            b(p,side*.92f,1.29f+twitch*side,-.02f,.25f,.46f,.19f,BLUE);
            b(p,side*.80f,1.33f+twitch*side,-.145f,.30f,.34f,.05f,0xffb998cc);
            b(p,side*.53f,.68f,.01f,.24f,.45f,.28f,BLUE);
        }
    }
    private static void party(Shape p,boolean ukulele){
        b(p,0,0,0,3.8f,.20f,3.30f,WOOD);
        for(int s:new int[]{-1,1})for(int front:new int[]{-1,1})b(p,s*1.61f,.20f,front*1.33f,.16f,2.55f,.16f,WOOD);
        roof(p,2.75f,4.02f,3.55f,THATCH);
        for(int i=-3;i<=3;i++)b(p,i*.53f,2.51f,-1.67f,.25f,.19f,.22f,i%2==0?CORAL:YELLOW);
        if(ukulele){
            b(p,0,.20f,0,1.25f,.72f,.60f,WOOD);b(p,0,.92f,0,.47f,1.17f,.23f,WOOD);
            b(p,0,.48f,-.32f,.35f,.31f,.08f,INK);b(p,0,.96f,-.14f,.07f,.94f,.04f,WHITE);
        }else{
            for(int i=-1;i<=1;i++){b(p,i*.95f,.20f,0,.72f,.60f,.72f,WOOD);b(p,i*.95f,.80f,0,.78f,.12f,.78f,WHITE);}
        }
    }
    private static void object(Shape p,Set kind,long time,int n){
        switch(kind){
            case PALMS->{palm(p,-1.1f,.42f,1.15f,-1);palm(p,1.21f,-.50f,.84f,1);flowers(p,0,-.88f,n);}
            case UMBRELLA->{umbrella(p,-.80f,0,CORAL);surfboard(p,1.37f,.75f,.90f,TURQUOISE);}
            case SURF_SHACK->{hut(p,true);surfboard(p,-1.92f,-.70f,1f,CORAL);surfboard(p,1.91f,-.65f,.84f,TURQUOISE);}
            case FRUIT_STALL->stall(p);
            case PASTEL_HOUSE->{hut(p,false);flowers(p,0,-1.61f,n);palm(p,1.8f,.80f,.72f,1);}
            case BEACH_SIGN->{b(p,0,0,0,.18f,2.20f,.18f,WOOD);b(p,0,1.51f,-.08f,1.75f,.46f,.16f,TURQUOISE);b(p,.24f,2.04f,-.05f,1.39f,.36f,.15f,CORAL);surfboard(p,-1.25f,.44f,.90f,YELLOW);}
            case SAIL->sail(p);
            case REEF->{for(int j=-1;j<=1;j++){b(p,j*.90f,0,0,.29f,.82f+(j&1)*.30f,.28f,j%2==0?CORAL:PURPLE);b(p,j*.90f,.49f,0,.68f,.16f,.25f,LEAF2);}b(p,0,.04f,.70f,2.46f,.10f,1.20f,WATER);}
            case LOOKOUT->{b(p,0,0,0,3.62f,.24f,2.80f,WOOD);for(int j:new int[]{-1,1})b(p,j*1.61f,.24f,-1.17f,.14f,1.28f,.14f,WOOD);b(p,0,1.38f,-1.17f,3.42f,.12f,.16f,WOOD);palm(p,1.4f,.81f,.75f,1);}
            case HILL->hill(p,false);
            case WATERFALL->hill(p,true);
            case FLOWERS->{flowers(p,-1.25f,-.3f,n);flowers(p,1.18f,-.49f,n+1);palm(p,0,.68f,.92f,1);}
            case PARTY->party(p,false);
            case UKULELE->party(p,true);
            case STITCH->stitch(p,time);
            case SURF_RACK->{b(p,0,0,0,2.9f,.15f,1.55f,WOOD);b(p,0,.65f,0,2.65f,.12f,.28f,WOOD);for(int j=-2;j<=2;j++)surfboard(p,j*.48f,0,.72f+(j%2)*.10f,new int[]{CORAL,TURQUOISE,YELLOW,BLUE,PURPLE}[j+2]);}
            case BEACH_CABANA->{umbrella(p,-.63f,.05f,TURQUOISE);b(p,.91f,.07f,-.46f,.83f,.13f,1.10f,WHITE);b(p,.91f,.20f,-.46f,.69f,.10f,.90f,CORAL);flowers(p,-.65f,.72f,n);}
        }
    }
    private static Set kind(Station s){
        // A named mascot gets one absolute station per 90 blocks. Our whole
        // visible corridor is shorter than that, so no duplicate Stitch can
        // ever appear simultaneously, regardless of 2D/3D or frame timing.
        if(s.index>=0&&Math.floorMod(s.index,9)==2&&s.side==(Math.floorMod(Math.floorDiv(s.index,9),2)==0?1:-1))return Set.STITCH;
        int shore=seaSide(s.chapter);if(shore==0)shore=1;
        Set motif=(s.side==shore?BEACH_ROUTE:LAND_ROUTE)[s.chapter][s.slot];
        return motif==Set.STITCH?(s.side==shore?Set.BEACH_SIGN:Set.FRUIT_STALL):motif;
    }
    static int mascotCount(long time,long duration){int n=0;for(var s:stations(time,duration))if(kind(s)==Set.STITCH)n++;return n;}
    static String stationKind(long n,int side,long duration){return kind(station(n,side,0,duration)).name();}
    private static void scene(Shape p,Station s,long time){
        Set kind=kind(s);
        float center=s.side*(kind==Set.STITCH?3.20f:kind==Set.SAIL?9.80f:5.45f);
        Shape q=(x,y,z,w,h,d,c)->p.box(center+x,GROUND+y,s.depth+z,w,h,d,c);
        object(q,kind,time+(s.index*137),(int)Math.floorMod(s.index,20));

    }
    private static int seaSide(int c){return c==0||c==2?1:c==5?-1:0;}
    private static void coast(Shape p,long time,long duration,float width){
        long first=(long)Math.floor((Math.max(0,time)*SPEED-5)/SPACE);
        for(long n=first;n<=first+8;n++){
            int c=chapter(Math.round(n*SPACE/SPEED),duration),sea=seaSide(c);
            float z=(float)(n*SPACE-Math.max(0,time)*SPEED)-SPACE*.50f;
            if(z+SPACE<-6||z>62)continue;
            for(int side:new int[]{-1,1}){
                // The continuous inner beach is drawn once by draw3D. Only
                // the outer coastline varies with scene or chapter.
                float edge=8.2f,x=side<0?-width:edge;
                float z0=Math.max(-6,z),z1=Math.min(62,z+SPACE);
                if(z1<=z0)continue;
                p.floor(x,GROUND-.039f,z0,width-edge,.039f,z1-z0,TERRAIN[c]);
                if(sea==side){float wx=side<0?-width:edge;
                    p.floor(wx,GROUND+.015f,z0,width-edge,.04f,z1-z0,WATER);
                    for(int i=0;i<3;i++){
                        float off=(float)Math.floorMod(time+i*391L+n*233L,1300L)/1300f;
                        float a=side<0?-edge-.22f-off*1.18f:edge+.12f+off*1.18f;
                        float wave0=Math.max(-6,z+i*3.2f),wave1=Math.min(62,z+i*3.2f+2.52f);if(wave1>wave0)p.floor(a,GROUND+.06f,wave0,.11f,.03f,wave1-wave0,FOAM);
                    }
                }
            }
        }
    }
    static int trackGroundColor(long time,long duration){return palette(TERRAIN,time,duration);}
    static void draw3D(RideScenery3D.Boxes sink,long t,long duration,boolean extreme,double pulse){
        int sky=palette(SKY,t,duration),horizon=palette(HORIZON,t,duration),floor=palette(TERRAIN,t,duration);
        float width=extreme?16.5f:14f,height=14f,far=62;
        sink.floor(-width,GROUND-.14f,-6,width*2,.14f,far+6,floor);
        // Both roadside verges are continuous warm sand for the full visible
        // shell, including the town/hill chapters. Keep water beyond x±8.2.
        for(int side:new int[]{-1,1})sink.floor(side<0?-8.2f:ROAD_EDGE,GROUND+.001f,-6,8.2f-ROAD_EDGE,.009f,far+6,floor);
        sink.add(-width-.08f,GROUND,-6,.08f,height,far+6,sky);sink.add(width,GROUND,-6,.08f,height,far+6,sky);
        sink.add(-width,GROUND,far,width*2,height,.08f,horizon);sink.add(-width,GROUND,-6.08f,width*2,height,.08f,sky);
        sink.add(-width,GROUND+height,-6,width*2,.08f,far+6,sky);
        coast(new Shape(){public void box(float x,float y,float z,float w,float h,float d,int c){sink.add(x,y,z,w,h,d,c);}public void floor(float x,float y,float z,float w,float h,float d,int c){sink.floor(x,y,z,w,h,d,c);}},t,duration,width);
        for(var st:stations(t,duration)){double haze=Math.max(0,Math.min(.94,(st.depth-42)/16.0));
            scene((x,y,z,w,h,d,c)->sink.add(x,y,z,w,h,d,mix(c,horizon,haze)),st,t);}
        // Distant flat-topped small islands in the sky-colored horizon, not rising props.
        for(int i=0;i<3;i++)sink.add(9.8f+i*1.2f,GROUND,57f-i*.25f,2.35f,1.0f+i*.47f,3.0f,mix(LEAF,horizon,.35));
    }
    private static double k(float z){return 7.0/(7.0+Math.max(0,z));}
    static double groundY(int hy,int near,float z){return hy+(near-hy)*k(z);}
    private static double edge(double max,double f){return max*(.055+1.02*f);}
    private static int px(float x,int cx,double max,double f){double b=edge(max,f)+(Math.abs(x)-ROAD_EDGE)*max*.33*f;return cx+(int)Math.round(Math.copySign(b,x));}
    private static void project(RideScenery.Paint p,Box b,int cx,int hy,int near,double max){
        if(b.z<-.1f)return;double f=k(b.z),scale=(near-hy)/(-GROUND)*f;
        int x=px(b.x,cx,max,f),x2=px(b.x+b.w,cx,max,f);
        int y=(int)Math.round(groundY(hy,near,b.z)-(b.y-GROUND+b.h)*scale);
        int y2=(int)Math.round(groundY(hy,near,b.z)-(b.y-GROUND)*scale);
        p.rect(Math.min(x,x2),y,Math.max(1,Math.abs(x2-x)),Math.max(1,y2-y),b.c);
    }
    static void draw2D(RideScenery.Paint out,int w,int h,long t,long duration,double pulse){
        if(w<12||h<12)return;
        RideScenery.Paint p=(x,y,bw,bh,c)->{int l=Math.max(0,x),a=Math.max(0,y),r=Math.min(w,x+bw),b=Math.min(h,y+bh);if(r>l&&b>a)out.rect(l,a,r-l,b-a,c);};
        int cx=w/2,hy=h*35/100,near=h*78/100;double max=Math.min(w*.45,h*.69);
        int sky=palette(SKY,t,duration),horizon=palette(HORIZON,t,duration),floor=trackGroundColor(t,duration);
        for(int i=0;i<20;i++){int y=i*hy/20,y2=(i+1)*hy/20;p.rect(0,y,w,y2-y,mix(sky,horizon,i/19.0));}
        p.rect(0,hy,w,h-hy,floor);
        // Layered ocean wedge, gentle foam lines, and distant island silhouettes.
        int sea=seaSide(chapter(t,duration)),step=Math.max(3,(h-hy+119)/120);
        if(sea!=0)for(int y=hy;y<h;y+=step){
            double f=(y-hy)/(double)Math.max(1,near-hy);// Match the real 3D beach width: shoreline beyond x=8.2,
            // not 4.5 where huts and umbrellas appeared to float.
            int shore=(int)(edge(max,f)+max*.33*(8.2-ROAD_EDGE)*f);
            int x=sea>0?cx+shore:0,right=sea>0?w:cx-shore;
            p.rect(x,y,Math.max(0,right-x),Math.min(step,h-y),mix(WATER,0xff84d5d6,Math.min(1,f*.43)));
            int wave=(int)((Math.floorMod(t+y*21L,1900L)/1900.0)*Math.max(2,max*.25*f));
            p.rect(sea>0?x+wave:right-wave-2,y,2,Math.min(step,h-y),FOAM);
        }
        var list=new ArrayList<Box>(480);
        Shape gather=(x,y,z,a,b,d,c)->list.add(new Box(x,y,z,a,b,d,c));
        for(var st:stations(t,duration)){double haze=Math.max(0,Math.min(.95,(st.depth-42)/16.0));
            scene((x,y,z,a,b,d,c)->gather.box(x,y,z,a,b,d,mix(c,horizon,haze)),st,t);}
        list.sort(Comparator.comparingDouble(Box::z).reversed());
        for(var b:list)project(p,b,cx,hy,near,max);
    }
}
