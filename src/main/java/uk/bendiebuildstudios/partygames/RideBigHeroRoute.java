package uk.bendiebuildstudios.partygames;

import java.util.*;

/** San Fransokyo-inspired Big Hero 6 ride. A distinct ground-level film journey,
 *  not a recolored Avengers environment. Absolute song-progress stations move
 *  past the rider continuously; all rendered geometry is virtual scenery. */
final class RideBigHeroRoute {
    private RideBigHeroRoute(){}
    private static final float FLOOR=-1.64f,SPACE=12.8f,SPEED=.0064f;
    private static final int RED=0xffc74a43,RED2=0xffe06050,ROOF=0xff344553,TEAL=0xff4c898e,
        GOLD=0xffffcc79,WHITE=0xfff2ecdf,GLASS=0xff7bc8df,INK=0xff273246,WOOD=0xff8c5e43;
    private record Palette(int sky,int horizon,int road,int walk,int water,int facade,int roof,int light){}
    private static Palette pal(int a,int b,int c,int d,int e,int f,int g,int h){return new Palette(0xff000000|a,0xff000000|b,0xff000000|c,0xff000000|d,0xff000000|e,0xff000000|f,0xff000000|g,0xff000000|h);}
    // Six unmistakably different places: hillside street, lantern district, SF robotics lab,
    // harbor crossing, rooftop wind skyline, morning university garden.
    private static final Palette[] PALETTE={
        pal(0x92cce3,0xf6c29f,0x666b73,0xbcae9f,0x528eac,0xd6ae90,0x576b76,0xffe1a6),
        pal(0xf5b58c,0xe9c4a4,0x817d7b,0xc8ab93,0x5799b0,0xdba98a,0x4c6570,0xffd68a),
        pal(0x8dbbdc,0xc0d7e7,0x646c80,0xb2bec8,0x6894b7,0x87b7c6,0x536d89,0x93e9f3),
        pal(0xf4a283,0xe8b6a1,0x6c727b,0xb5a49a,0x5196b5,0xc18b79,0x824d51,0xffdea0),
        pal(0x555d9c,0x9e8cb4,0x565a70,0x8a91a8,0x557caa,0x7296b9,0x4f5e85,0xc0f2f9),
        pal(0x9bcbe7,0xf0d9ba,0x727d80,0xc5d1c4,0x78b2ca,0xe1b99b,0x537e79,0xffe8b8)};
    private record Box(float x,float y,float z,float w,float h,float d,int color){}
    private record Key(int chapter,int variant,int side){}
    private static final Map<Key,List<Box>> CACHE=new HashMap<>();
    static int chapter(long time,long duration){return Math.min(5,(int)(Math.max(0,Math.min(time,Math.max(1,duration)-1))*6.0/Math.max(1,duration)));}
    static long arrival(long station){return Math.round(station*SPACE/SPEED);}
    private static long stationIndex(long time){return (long)Math.floor(Math.max(0,time)*SPEED/SPACE);}
    private static float stationZ(long station,long time){return (float)(station*SPACE-Math.max(0,time)*SPEED);}
    private static int shade(int c,float v){return 0xff000000|Math.min(255,(int)(((c>>>16)&255)*v))<<16|Math.min(255,(int)(((c>>>8)&255)*v))<<8|Math.min(255,(int)((c&255)*v));}
    private static int blend(int a,int b,double t){return 0xff000000|((int)(((a>>>16)&255)*(1-t)+((b>>>16)&255)*t)<<16)|((int)(((a>>>8)&255)*(1-t)+((b>>>8)&255)*t)<<8)|(int)((a&255)*(1-t)+(b&255)*t);}
    private static Palette color(long time,long duration){
        double at=Math.max(0,Math.min(5.999,time*6.0/Math.max(1,duration)));int i=(int)at;Palette a=PALETTE[i],b=PALETTE[Math.min(5,i+1)];
        double f=Math.max(0,(at-i-.77)/.23);f=f*f*(3-2*f);
        return new Palette(blend(a.sky(),b.sky(),f),blend(a.horizon(),b.horizon(),f),blend(a.road(),b.road(),f),blend(a.walk(),b.walk(),f),blend(a.water(),b.water(),f),blend(a.facade(),b.facade(),f),blend(a.roof(),b.roof(),f),blend(a.light(),b.light(),f));
    }
    private static void add(List<Box> p,float x,float y,float z,float w,float h,float d,int c){p.add(new Box(x-w/2,FLOOR+y,z-d/2,w,h,d,c));}
    private static void stepRoof(List<Box> p,float x,float y,float z,float w,float d,int c){
        // Layered outward eaves, narrower upper ridge, contrasting tile edge.
        add(p,x,y,z,w+.34f,.14f,d+.46f,c);
        add(p,x,y+.14f,z,w*.88f,.20f,d*.90f,shade(c,.90f));
        add(p,x,y+.34f,z,w*.70f,.16f,d*.70f,c);
        add(p,x,y+.50f,z,w*.44f,.12f,d*.54f,shade(c,1.24f));
        add(p,x,y+.62f,z,w*.20f,.10f,d*.44f,c);
        for(int side:new int[]{-1,1})add(p,x+side*(w*.48f),y+.08f,z-.02f,.20f,.12f,d+.49f,shade(c,1.27f));
    }
    private static void window(List<Box> p,float x,float y,float z,float w,float h,int c){
        add(p,x,y,z,w+.09f,h+.07f,.10f,WHITE);add(p,x,y+.04f,z-.06f,w,h,.05f,c);
        add(p,x,y+.04f+h*.47f,z-.09f,w,.035f,.045f,ROOF);
    }
    private static void lantern(List<Box> p,float x,float y,float z,boolean pole){
        if(pole){add(p,x,0,z,.10f,2.30f,.10f,ROOF);add(p,x+.22f,2.27f,z,.52f,.08f,.12f,ROOF);}
        add(p,x+(pole?.43f:0),y,z,.44f,.58f,.43f,RED2);
        add(p,x+(pole?.43f:0),y+.55f,z,.50f,.09f,.48f,GOLD);
        add(p,x+(pole?.43f:0),y-.06f,z,.48f,.09f,.47f,GOLD);
        add(p,x+(pole?.43f:0),y-.23f,z,.055f,.18f,.06f,RED);
    }
    private static void townhouse(List<Box> p,int side,int n,Palette scene){
        float x=side*5.05f,h=2.9f+(n%3)*.48f,z=0,w=2.8f,d=2.60f;
        int[] walls={0xffd4a27e,0xff8fbab2,0xffe0b6a9,0xffd9c28e};int facade=walls[n%walls.length];
        add(p,x,0,z,w,h,d,facade);add(p,x,.10f,-d/2-.06f,w+.05f,.16f,.13f,WHITE);
        // Stepped projecting bay window stack, characteristic San Francisco street facade.
        add(p,x,1.14f,-d/2-.20f,1.42f,1.16f,.48f,shade(facade,1.10f));
        for(int i=-1;i<=1;i++)window(p,x+i*.43f,1.30f,-d/2-.45f,.34f,.67f,GLASS);
        window(p,x-.79f,2.48f,-d/2-.06f,.49f,.49f,scene.light());
        window(p,x+.79f,2.48f,-d/2-.06f,.49f,.49f,scene.light());
        add(p,x,.27f,-d/2-.13f,.68f,.82f,.10f,WOOD);
        add(p,x,.99f,-d/2-.17f,.98f,.16f,.27f,RED);
        add(p,x,h-.32f,z,w+.11f,.13f,d+.15f,WHITE);
        stepRoof(p,x,h,z,w,d,scene.roof());lantern(p,side*3.05f,1.65f,-2.05f,true);
    }
    private static void tram(List<Box> p,int side,int n){
        float x=side*3.6f,z=0;
        add(p,x,.18f,z,1.36f,.62f,2.65f,RED);add(p,x,.80f,z,1.30f,.61f,2.46f,GOLD);
        add(p,x,1.39f,z,1.53f,.14f,2.74f,ROOF);add(p,x,1.53f,z,1.27f,.10f,2.38f,RED_DARK());
        add(p,x,.93f,-1.29f,.92f,.36f,.12f,GLASS);add(p,x,.43f,-1.36f,1.35f,.20f,.17f,WOOD);
        for(int i=-1;i<=1;i++){add(p,x-side*.68f,.91f,i*.68f,.075f,.32f,.44f,GLASS);}
        for(int a:new int[]{-1,1})for(int k:new int[]{-1,1}){add(p,x+a*.68f,.01f,k*.81f,.22f,.39f,.40f,INK);add(p,x+a*.77f,.12f,k*.81f,.05f,.15f,.18f,METAL());}
        add(p,x,.17f,-1.44f,.90f,.08f,.18f,GOLD);
        add(p,x,1.66f,0,.08f,.48f,.08f,ROOF);add(p,x,2.10f,0,.18f,.08f,.35f,ROOF);
        lantern(p,side*5.25f,1.65f,1.8f,true);
    }
    private static int RED_DARK(){return 0xff8d3442;}private static int METAL(){return 0xff9caab5;}
    private static void market(List<Box> p,int side,int n,Palette scene){
        float x=side*5.2f,z=.30f;
        add(p,x,0,z,3.0f,2.05f,2.55f,scene.facade());
        add(p,x,.18f,-1.08f,2.18f,.68f,.12f,WOOD);
        add(p,x,.89f,-1.14f,2.20f,.24f,.16f,GOLD);
        for(int k=-2;k<=2;k++)add(p,x+k*.43f,1.15f,-1.34f,.38f,.16f,.49f,(k&1)==0?RED:WHITE);
        stepRoof(p,x,2.05f,z,3.0f,2.6f,scene.roof());
        // Paper lantern strings and shop timber.
        for(int j=-1;j<=1;j++){add(p,x+j*.83f,.15f,-1.20f,.09f,1.78f,.09f,WOOD);lantern(p,x+j*.77f,1.64f,-1.43f,false);}
        add(p,x-.49f,.92f,-1.41f,.22f,.24f,.28f,0xffe6ab60);
        add(p,x+.49f,.92f,-1.41f,.22f,.24f,.28f,0xff7ca87c);
    }
    private static void torii(List<Box> p,int side,int n){
        float x=side*5.25f;
        for(int k:new int[]{-1,1}){
            add(p,x+k*1.15f,0,0,.32f,.33f,.40f,ROOF);
            add(p,x+k*1.15f,.33f,0,.25f,2.76f,.30f,RED);
            add(p,x+k*1.15f,2.95f,0,.38f,.12f,.38f,ROOF);
        }
        add(p,x,2.58f,0,2.93f,.18f,.31f,RED);add(p,x,3.20f,0,3.18f,.20f,.42f,ROOF);
        add(p,x,3.40f,0,2.77f,.12f,.35f,RED2);add(p,x,2.75f,0,.29f,.46f,.26f,GOLD);
        lantern(p,x-.72f,2.02f,-.21f,false);lantern(p,x+.72f,2.02f,-.21f,false);
        add(p,x,0,1.2f,2.8f,.16f,1.2f,sceneWalk());
    }
    private static int sceneWalk(){return 0xffbcae99;}
    private static void lab(List<Box> p,int side,int n,Palette scene){
        float x=side*5.0f,h=3.6f+n%3*.52f,d=2.7f;
        add(p,x,0,0,3.0f,h,d,0xffb2bdcb);
        add(p,x,.21f,-d/2-.1f,2.72f,h-.54f,.16f,0xff3d718e);
        for(int row=0;row<3;row++)for(int k=-1;k<=1;k++)add(p,x+k*.80f,.46f+row*.88f,-d/2-.24f,.70f,.70f,.08f,(row+k+n)%3==0?scene.light():0xff80c4d9);
        for(int k=-1;k<=1;k++)add(p,x+k*.83f,0,-d/2-.29f,.06f,h-.22f,.055f,WHITE);
        add(p,x,h,0,3.22f,.13f,2.94f,scene.roof());add(p,x,h+.13f,0,2.16f,.27f,1.84f,WHITE);
        // Three-dimensional robotics institute entrance and laboratory robot arm.
        add(p,x,.05f,-1.68f,1.32f,.17f,.63f,0xff7385a7);
        add(p,x,.22f,-1.65f,1.15f,.86f,.12f,WHITE);
        add(p,x,.97f,-1.70f,1.35f,.18f,.35f,scene.light());
        float r=side*3.36f;add(p,r,0,1.35f,.52f,.21f,.51f,ROOF);add(p,r,.21f,1.35f,.16f,.60f,.16f,RED);
        add(p,r+side*.20f,.74f,1.35f,.50f,.15f,.20f,RED2);add(p,r+side*.44f,.52f,1.28f,.13f,.34f,.14f,WHITE);
        add(p,r+side*.39f,.44f,1.28f,.22f,.095f,.23f,scene.light());
    }
    private static void bridge(List<Box> p,int side,int n,Palette scene){
        float x=side*5.25f;
        add(p,x,0,0,2.55f,.50f,2.9f,scene.walk());
        for(int k:new int[]{-1,1}){
            add(p,x+k*.80f,.50f,0,.36f,6.20f,.46f,RED_DARK());
            add(p,x+k*.80f,5.70f,0,.47f,.25f,.60f,RED2);
        }
        add(p,x,2.20f,0,2.05f,.25f,.43f,RED);
        add(p,x,4.15f,0,2.05f,.25f,.43f,RED);
        add(p,x,6.45f,0,2.15f,.27f,.56f,RED2);
        // Segmented suspension cable along the shore, separate from play lanes.
        for(int i=0;i<6;i++){
            float zz=-2.5f+i*.92f,yy=2.6f+2.3f*(float)Math.pow(Math.abs(i-2.5f)/2.5f,1.5);
            add(p,x-side*.63f,yy,zz,.09f,.10f,1.03f,GOLD);
            add(p,x-side*.63f,.50f,zz,.06f,Math.max(.1f,yy-.50f),.06f,RED);
        }
        add(p,x-side*1.12f,.42f,-1.5f,.07f,.58f,3.7f,RED);
        add(p,x-side*1.12f,.92f,-1.5f,.14f,.09f,3.7f,GOLD);
    }
    private static void windSkyline(List<Box> p,int side,int n,Palette scene){
        float x=side*5.55f,h=3.2f+n%3*.72f;
        add(p,x,0,0,2.8f,h,2.40f,scene.facade());
        for(int row=0;row<3;row++)for(int k=-1;k<=1;k++)add(p,x+k*.69f,.50f+row*.65f,-1.24f,.44f,.32f,.09f,(row+k+n)%2==0?scene.light():GLASS);
        add(p,x,h,0,3.0f,.16f,2.57f,scene.roof());stepRoof(p,x,h+.16f,0,2.30f,1.85f,scene.roof());
        float wy=h+1.27f;
        // Airborne fan/turbine silhouette above the city: central hub, broad pale ring, four sails.
        for(int i=0;i<8;i++){
            double a=i*Math.PI/4;float xx=x+(float)Math.cos(a)*.76f,yy=wy+(float)Math.sin(a)*.76f;
            add(p,xx,yy,-.10f,.29f,.24f,.19f,WHITE);
        }
        add(p,x,wy-.10f,-.14f,.30f,.29f,.22f,GLASS);
        for(int i=-1;i<=1;i+=2){add(p,x+i*.39f,wy,-.14f,.46f,.12f,.12f,WHITE);add(p,x,wy+i*.39f,-.14f,.12f,.46f,.12f,WHITE);}
        add(p,x,wy-.81f,0,.08f,.56f,.08f,TEAL);lantern(p,side*3.12f,1.65f,-1.60f,true);
    }
    private static void garden(List<Box> p,int side,int n,Palette scene){
        float x=side*5.15f;
        // Campus courtyard with stone planter, blossoms, modern institute roof and gateway.
        add(p,x,0,0,3.10f,.24f,2.7f,scene.walk());
        add(p,x,.24f,.35f,2.80f,.19f,2.20f,0xff638d67);
        add(p,x,.43f,.38f,.21f,1.75f,.24f,WOOD);
        for(int j=0;j<4;j++){float xx=x+(j%2==0?-.44f:.45f),yy=1.75f+j/2*.31f;add(p,xx,yy,.30f,.91f,.48f,.73f,j%2==0?0xffedaab8:0xfff3c0ce);}
        add(p,x,2.32f,.3f,.61f,.33f,.58f,0xfff8d0d0);
        add(p,x-side*.97f,.24f,-.91f,.94f,.15f,.35f,WOOD);
        add(p,x-side*.97f,.39f,-.91f,.07f,.40f,.30f,ROOF);add(p,x-side*.97f,.78f,-.91f,.98f,.13f,.32f,WOOD);
        lantern(p,side*3.25f,1.65f,1.45f,true);
        add(p,x+side*1.29f,.22f,1.28f,1.25f,1.9f,.85f,WHITE);
        stepRoof(p,x+side*1.29f,2.12f,1.28f,1.35f,1.0f,TEAL);
    }
    private static List<Box> station(int c,int variant,int side){
        return CACHE.computeIfAbsent(new Key(c,variant,side),k->{
            var p=new ArrayList<Box>();Palette scene=PALETTE[c];
            switch(c){
                case 0->{if((variant+side)%3==0)tram(p,side,variant);else townhouse(p,side,variant,scene);}
                case 1->{if((variant+side)%2==0)torii(p,side,variant);else market(p,side,variant,scene);}
                case 2->lab(p,side,variant,scene);
                case 3->bridge(p,side,variant,scene);
                case 4->windSkyline(p,side,variant,scene);
                default->{if((variant+side)%3==0)lab(p,side,variant,scene);else garden(p,side,variant,scene);}
            }
            return List.copyOf(p);
        });
    }
    private static List<Box> station2D(int c,int variant,int side){
        // A single city street can feature two different landmarks, not the
        // same mirrored object. Use an independent small cache key range for 2D.
        return CACHE.computeIfAbsent(new Key(c,variant+8,side),k->{
            var p=new ArrayList<Box>();Palette pal=PALETTE[c];int v=Math.floorMod(variant+(side>0?1:0),3);boolean feature=(variant&1)==(side>0?0:1);
            switch(c){
                case 0->{if(feature)tram(p,side,v);else townhouse(p,side,v,pal);}
                case 1->{if(feature)torii(p,side,v);else market(p,side,v,pal);}
                case 2->{if(feature)lab(p,side,v,pal);else townhouse(p,side,v,pal);}
                case 3->{if(feature)bridge(p,side,v,pal);else garden(p,side,v,pal);}
                case 4->{if(feature)windSkyline(p,side,v,pal);else market(p,side,v,pal);}
                default->{if(feature)lab(p,side,v,pal);else garden(p,side,v,pal);}
            }
            return List.copyOf(p);
        });
    }
    static boolean inwardFacade(int chapter,int variant,int side){
        return chapter==0?(variant+side)%3!=0:chapter==1?(variant+side)%2!=0:chapter==2||chapter==4||chapter==5&&(variant+side)%3==0;
    }
    private static void emit(RideScenery3D.Boxes p,Box b,float z,int chapter,int variant,int side){
        if(!inwardFacade(chapter,variant,side)){p.add(b.x(),b.y(),b.z()+z,b.w(),b.h(),b.d(),b.color());return;}
        float cx=side*(chapter==1?5.2f:chapter==4?5.55f:chapter==0?5.05f:5.0f);
        float xx=side<0?cx-b.z()-b.d():cx+b.z();
        float zz=side<0?b.x()-cx:cx-b.x()-b.w();
        // Front -Z becomes inward-facing +X/-X. Swap width and depth without
        // mirroring pixels, while keeping flight and bridge trajectories intact.
        p.add(xx,b.y(),zz+z,b.d(),b.h(),b.w(),b.color());
    }
    static void draw3D(RideScenery3D.Boxes target,long time,long duration,boolean extreme,double pulse){
        Palette pal=color(time,duration);int chapter=chapter(time,duration);float width=extreme?14:12,ceiling=extreme?14:11.5f;
        int reserve=RideBaymaxFlyby.sample(time,duration,extreme)!=null?RideBaymaxFlyby.boxCount():0;
        final int[] count={0};RideScenery3D.Boxes p=RideScenery3D.counted(target,count,650-reserve);
        // Bright sky enclosure and street/bay at ground level, not a black room.
        p.floor(-width,-1.82f,-4,width*2,.14f,51,pal.road());
        p.add(-width-.08f,-1.68f,-4,.08f,ceiling,51,pal.sky());p.add(width,-1.68f,-4,.08f,ceiling,51,pal.sky());
        p.add(-width,-1.68f,47,width*2,ceiling,.08f,pal.horizon());p.add(-width,-1.68f,-4.10f,width*2,ceiling,.08f,pal.sky());
        p.add(-width,ceiling-1.68f,-4,width*2,.08f,51,pal.sky());
        for(int side:new int[]{-1,1}){
            float x=side<0?-width:1.78f;int surface=chapter==3?pal.water():pal.walk();
            p.floor(x,-1.67f,-4,width-1.78f,.045f,51,surface);
            float curb=side<0?-2.12f:1.90f;p.floor(curb,-1.62f,-4,.20f,.09f,51,pal.walk());
            for(int j=0;j<5;j++){
                float xx=side*(8.3f+j*.48f),z=39f+j*1.31f,hh=2.0f+(j*7%5)*.53f+(chapter==4?1.2f:.0f);
                p.add(xx-.63f,-1.60f,z,1.28f,hh,1.92f,shade(pal.facade(),.77f+j*.035f));
                p.add(xx-.71f,-1.60f+hh,z-.10f,1.44f,.18f,2.08f,pal.roof());
            }
        }
        long first=Math.max(0,stationIndex(time)-1);
        // Submit nearest complete scenery stations first; never emit chopped-up landmarks
        // merely to fill a budget. Every block and the complete Baymax flyby fit within 650.
        for(long n=first;n<=first+6;n++){
            float z=stationZ(n,time);if(z< -4||z>46)continue;
            int c=chapter(arrival(n),duration),v=Math.floorMod((int)(n%997),3);
            for(int side:new int[]{-1,1}){
                var station=station(c,v,side);
                if(count[0]+station.size()>650-reserve)continue;
                for(Box b:station)if(b.z()+z<47)emit(p,b,z,c,v,side);
            }
        }
        RideBaymaxFlyby.draw3D(target,time,duration,extreme,pulse);
    }
    // Shared perspective for the ground, curb and all roadside scenery.
    // Units measure from the actual road shoulder, so a far station never
    // drifts away from its own floor or suddenly lifts upwards as it passes.
    static double perspective2D(float z){return 6.5/(6.5+Math.max(0,z));}
    static double ground2D(int horizon,int near,float z){return horizon+(near-horizon)*perspective2D(z);}
    static double roadEdge2D(double max,double k){return max*(.075+.89*k);}
    static int propX2D(float x,int cx,double max,double k){
        double edge=roadEdge2D(max,k),distance=(Math.abs(x)-1.78)*max*.18*k;
        return cx+(int)Math.round(Math.copySign(edge+distance,x));
    }
    static int propY2D(float y,int horizon,int near,float z){
        double k=perspective2D(z),scale=(near-horizon)/2.45*k;
        return (int)Math.round(ground2D(horizon,near,z)-(y-FLOOR)*scale);
    }
    static void draw2D(RideScenery.Paint target,int w,int h,long time,long duration,double pulse){
        if(w<12||h<12)return;Palette pal=color(time,duration);
        int cx=w/2,hy=h*35/100,near=h*87/100;double max=Math.min(w*.34,h*.70);
        int[] count={0};RideScenery.Paint p=(x,y,bw,bh,c)->{int x0=Math.max(0,x),y0=Math.max(0,y),x1=Math.min(w,x+bw),y1=Math.min(h,y+bh);if(x1>x0&&y1>y0&&count[0]<1700){target.rect(x0,y0,x1-x0,y1-y0,c);count[0]++;}};
        for(int i=0;i<18;i++){int y=i*hy/18,y2=(i+1)*hy/18;p.rect(0,y,w,y2-y,blend(pal.sky(),pal.horizon(),i/17.0));}
        p.rect(0,hy,w,h-hy,pal.road());
        // A continuous, narrowing road and two continuous shoulders. No
        // static giant beige side rectangles or floating gray wedge.
        int step=Math.max(3,(h-hy+89)/90);
        int curb=blend(pal.walk(),pal.facade(),.42),sideSurface=chapter(time,duration)==3?pal.walk():blend(pal.walk(),pal.road(),.20);
        for(int y=hy;y<h;y+=step){
            int height=Math.min(step,h-y);double k=(y-hy)/(double)Math.max(1,near-hy);
            int edge=(int)Math.round(roadEdge2D(max,k)),left=Math.max(0,cx-edge),right=Math.min(w,cx+edge);
            if(left>0){p.rect(0,y,left,height,sideSurface);p.rect(left-Math.max(1,w/240),y,Math.max(1,w/240),height,curb);}
            if(right<w){p.rect(right,y,w-right,height,sideSurface);p.rect(right,y,Math.max(1,w/240),height,curb);}
        }
        // Moderate view distance with closer stations fully visible on both shoulders.
        var boxes=new ArrayList<Box>(500);long first=Math.max(0,stationIndex(time)-1);
        for(long n=first;n<=first+7;n++){
            float z=stationZ(n,time);if(z< -6||z>57)continue;
            int c=chapter(arrival(n),duration),v=Math.floorMod((int)(n%997),3);
            for(int side:new int[]{-1,1})for(Box b:station2D(c,v,side)){
                // Offset opposite sides in depth, no mirrored pair directly across the road.
                float zz=z+b.z()+(side>0?2.15f:0);
                boxes.add(new Box(b.x(),b.y(),zz,b.w(),b.h(),b.d(),b.color()));
            }
        }
        boxes.sort(java.util.Comparator.comparingDouble(Box::z).reversed());
        for(Box box:boxes){
            float z=box.z();if(z<-.10f||z>58)continue;double k=perspective2D(z);
            int x=propX2D(box.x(),cx,max,k),x2=propX2D(box.x()+box.w(),cx,max,k);
            int top=propY2D(box.y()+box.h(),hy,near,z),bottom=propY2D(box.y(),hy,near,z);
            int c=blend(box.color(),pal.horizon(),Math.max(0,Math.min(.95,(z-43)/16.0)));
            p.rect(Math.min(x,x2),top,Math.max(1,Math.abs(x2-x)),Math.max(1,bottom-top),c);
        }
        RideBaymaxFlyby.draw2D(target,w,h,time,duration,pulse);
    }
}
