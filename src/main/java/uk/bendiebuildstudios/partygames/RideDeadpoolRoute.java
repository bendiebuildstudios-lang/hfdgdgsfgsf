package uk.bendiebuildstudios.partygames;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * A street-and-backlot film route. Six ordered locations, stable set dressing,
 * recurring food stand and character, and a continuous ground plane. All
 * scenery is original block-built client geometry, not placed server blocks.
 */
final class RideDeadpoolRoute {
    private RideDeadpoolRoute(){}
    static final float GROUND=-1.70f,SPACE=9.4f,SPEED=.0064f,ROAD_EDGE=1.75f;
    private static final int RED=0xffb42e43,DEEP_RED=0xff792034,MASK=0xff262431,WHITE=0xffeee8df,
        STEEL=0xff85949e,GOLD=0xffe0aa66,FOOD=0xffdeb381,GLASS=0xff81b6c5,SHADOW=0xff30333d;
    private static final int[] SKY={0xff7f8d9d,0xff6d708c,0xff66687e,0xff5a627c,0xff454461,0xff79596f};
    private static final int[] GROUND_COLORS={0xff5a6069,0xff50545f,0xff4c515a,0xff49505c,0xff414651,0xff55525d};
    private static final int[] HORIZON={0xffb2a7a0,0xffaa8793,0xff9a938c,0xff7e929e,0xff796c8a,0xffce9c94};
    private enum Set {STAND,BRICK,FOOD_TRUCK,SHOP,ROOFTOP,ALLEY,WAREHOUSE,LOADING,DEPOT,TRAIN,NEON,ARCADE,MARQUEE,PLAZA}
    private static final Set[][] LOCATIONS={
        {Set.STAND,Set.BRICK,Set.FOOD_TRUCK,Set.SHOP},
        {Set.ROOFTOP,Set.ALLEY,Set.BRICK,Set.SHOP},
        {Set.WAREHOUSE,Set.LOADING,Set.DEPOT,Set.WAREHOUSE},
        {Set.DEPOT,Set.TRAIN,Set.LOADING,Set.DEPOT},
        {Set.NEON,Set.ARCADE,Set.STAND,Set.SHOP},
        {Set.MARQUEE,Set.PLAZA,Set.FOOD_TRUCK,Set.STAND}
    };
    private record Box(float x,float y,float z,float w,float h,float d,int c){}
    private interface Shape {void box(float x,float y,float z,float w,float h,float d,int c);}
    record Station(long index,int chapter,int side,int slot,float z){}
    private static int mix(int a,int b,double f){f=Math.max(0,Math.min(1,f));return 0xff000000|((int)(((a>>>16)&255)*(1-f)+((b>>>16)&255)*f)<<16)|((int)(((a>>>8)&255)*(1-f)+((b>>>8)&255)*f)<<8)|(int)((a&255)*(1-f)+(b&255)*f);}
    static int chapter(long time,long duration){return Math.min(5,(int)(Math.max(0,Math.min(time,Math.max(1,duration)-1))*6/Math.max(1,duration)));}
    private static int palette(int[] colors,long time,long duration){
        double v=Math.max(0,Math.min(5.999,time*6.0/Math.max(1,duration)));int index=(int)v;
        double f=Math.max(0,(v-index-.70)/.30);f=f*f*(3-2*f);return mix(colors[index],colors[Math.min(5,index+1)],f);
    }
    static float depth(long index,long time){return (float)(index*SPACE-Math.max(0,time)*SPEED);}
    static Station station(long index,int side,long time,long duration){
        int c=chapter(Math.round(index*SPACE/SPEED),duration);
        // Opposite sides have different objects and pairs form each location.
        return new Station(index,c,side,Math.floorMod((int)index*2+(side<0?1:0),4),depth(index,time));
    }
    private static List<Station> stations(long time,long duration){
        long first=(long)Math.floor((Math.max(0,time)*SPEED-5)/SPACE);
        var result=new ArrayList<Station>(16);
        for(long n=first;n<=first+8;n++)for(int side:new int[]{-1,1}){
            Station a=station(n,side,time,duration);
            if(a.z>=-7&&a.z<=58)result.add(a);
        }
        return result;
    }
    /** All scene-local vertical positions are relative to one road plane. */
    private static void block(Shape p,float x,float y,float z,float w,float h,float d,int c){p.box(x-w/2,y,z-d/2,w,h,d,c);}
    private static void pillar(Shape p,float x,float z,float h,int c){block(p,x,0,z,.13f,h,.13f,c);}
    private static void plank(Shape p,float x,float y,float z,float w,float h,float d,int c){block(p,x,y,z,w,h,d,c);}
    private static void window(Shape p,float x,float y,float z,float w,float h,int color){
        block(p,x,y,z,w+.11f,h+.10f,.075f,SHADOW);block(p,x,y+.05f,z-.044f,w,h,.025f,color);
        block(p,x,y+.05f,z-.063f,.065f,h,.018f,STEEL);
    }
    private static void building(Shape p,float w,float h,float d,int mat,int trim,int glass,boolean fireEscape){
        block(p,0,0,0,w,h,d,mat);block(p,0,0,0,w+.12f,.18f,d+.12f,SHADOW);
        block(p,0,h,0,w+.18f,.17f,d+.18f,trim);block(p,0,h+.17f,0,w*.76f,.24f,d*.75f,trim);
        for(int i=0;i<3;i++)for(int j=0;j<2;j++)window(p,(j==0?-.27f:.27f)*w,.70f+i*(h-.9f)/3f,-d/2-.035f,w*.20f,Math.min(.80f,h*.18f),((i+j)&1)==0?glass:mix(glass,SHADOW,.46));
        block(p,0,.18f,-d/2-.05f,.66f,1.20f,.075f,SHADOW);
        if(fireEscape){
            for(int i=0;i<2;i++){float y=1.7f+i*1.37f;block(p,w*.29f,y,-d/2-.32f,w*.39f,.10f,.60f,STEEL);block(p,w*.29f,y+.60f,-d/2-.57f,w*.39f,.10f,.10f,STEEL);}
            block(p,w*.40f,.25f,-d/2-.46f,.10f,h-.4f,.08f,STEEL);block(p,w*.19f,.25f,-d/2-.46f,.10f,h-.4f,.08f,STEEL);
        }
    }
    /** A real recognizable red-and-cream awning, warm counter, food rolls and price placard. */
    private static void stand(Shape p){
        block(p,0,0,0,3.25f,.18f,2.2f,SHADOW);
        block(p,0,.18f,.10f,2.8f,.96f,1.68f,0xff815840);
        block(p,0,1.14f,.10f,2.96f,.14f,1.82f,GOLD);
        block(p,0,.48f,-.78f,1.58f,.30f,.05f,0xffecd0a2);
        for(int side:new int[]{-1,1})for(int front:new int[]{-1,1})pillar(p,side*1.27f,front*.75f,2.9f,SHADOW);
        block(p,0,2.9f,0,3.18f,.16f,2.05f,DEEP_RED);
        for(int j=0;j<7;j++)block(p,(j-3)*.44f,2.74f,-1.04f,.44f,.27f,.12f,j%2==0?RED:WHITE);
        block(p,0,3.07f,0,2.25f,.16f,1.48f,WHITE);
        block(p,0,3.25f,-.76f,2.20f,.39f,.07f,RED);block(p,0,3.34f,-.81f,1.66f,.14f,.04f,GOLD);
        for(int i=-1;i<=1;i++){block(p,i*.62f,1.29f,-.46f,.40f,.20f,.55f,FOOD);block(p,i*.62f,1.33f,-.71f,.25f,.11f,.10f,WHITE);}
        block(p,1.05f,1.28f,.40f,.42f,.34f,.40f,SHADOW);
        block(p,-.95f,1.28f,.44f,.38f,.44f,.34f,0xffb8b5ae);
    }
    private static void truck(Shape p){
        // Non-overlapping body panels: avoid equal-depth red and cream faces.
        block(p,0,1.16f,0,2.1f,.97f,3.65f,WHITE);
        block(p,0,.36f,-.95f,2.1f,.80f,1.75f,RED);
        block(p,0,.36f,.875f,2.1f,.80f,1.90f,WHITE);
        block(p,0,1.18f,-1.53f,1.85f,.71f,.12f,GLASS);block(p,0,2.12f,0,2.15f,.14f,3.75f,RED);
        block(p,0,1.31f,1.25f,1.76f,.65f,.13f,SHADOW);
        block(p,0,.98f,1.31f,1.90f,.12f,.28f,GOLD);
        for(int side:new int[]{-1,1})for(int z:new int[]{-1,1})block(p,side*1.0f,0,z*1.18f,.24f,.48f,.49f,SHADOW);
        for(int side:new int[]{-1,1})block(p,side*.65f,.63f,-1.86f,.32f,.18f,.065f,WHITE);
    }
    private static void crate(Shape p,float x,float y,float z,float size){
        block(p,x,y,z,size,size,size,0xff9d7556);block(p,x,y+size*.82f,z,size+.05f,size*.12f,size+.05f,0xffc2a17b);
        block(p,x,y+size*.07f,z-size/2-.025f,size*.18f,size*.74f,.045f,0xff74523c);
    }
    private static void shutter(Shape p,float w,float h,float d){
        block(p,0,0,0,w,h,d,0xff707477);block(p,0,0,-d/2-.045f,w*.68f,h*.74f,.095f,SHADOW);
        for(int i=0;i<5;i++)block(p,0,.15f+i*h*.13f,-d/2-.11f,w*.65f,.065f,.055f,STEEL);
        block(p,0,h-.25f,0,w+.13f,.24f,d+.13f,DEEP_RED);
        for(int j:new int[]{-1,1})block(p,j*w*.43f,.15f,-d/2-.05f,.13f,1.0f,.13f,GOLD);
    }
    private static void platform(Shape p,boolean train){
        block(p,0,0,0,3.65f,.22f,5.1f,STEEL);block(p,0,.22f,-2.48f,3.55f,.08f,.17f,GOLD);
        for(int side:new int[]{-1,1})pillar(p,side*1.6f,.76f,2.75f,SHADOW);
        block(p,0,2.75f,.72f,3.75f,.18f,2.30f,DEEP_RED);
        block(p,0,2.60f,-.48f,1.62f,.23f,.08f,WHITE);
        if(train){
            block(p,0,.35f,.85f,2.20f,1.62f,4.3f,0xff808f9b);
            block(p,0,1.25f,-1.32f,1.82f,.56f,.10f,GLASS);
            block(p,0,1.97f,.85f,2.3f,.14f,4.41f,SHADOW);
            for(int j=-1;j<=1;j++)block(p,-1.11f,1.12f,.85f+j*1.21f,.07f,.52f,.75f,GLASS);
        }else{
            block(p,0,.22f,.20f,2.40f,.44f,.54f,SHADOW);block(p,0,.68f,.40f,2.40f,.10f,.55f,STEEL);
        }
    }
    private static void storefront(Shape p,boolean neon){
        building(p,4.2f,3.2f,3.3f,neon?0xff59465e:0xffaa8b72,neon?DEEP_RED:0xff8b4c45,neon?0xffb88ee4:AMBER(),false);
        block(p,0,1.72f,-1.75f,3.12f,.28f,.18f,neon?RED:0xff835c49);
        block(p,0,1.80f,-1.86f,2.75f,.10f,.04f,neon?0xffef83a7:GOLD);
        for(int i=-1;i<=1;i++)block(p,i*.95f,.35f,-1.75f,.76f,.80f,.10f,neon?0xff7d95cd:GLASS);
    }
    private static int AMBER(){return 0xfff0c276;}
    private static void set(Shape p,Set kind,int chapter,long n){
        switch(kind){
            case STAND->stand(p);
            case FOOD_TRUCK->truck(p);
            case BRICK->building(p,4.20f,4.85f,3.6f,0xff95665b,0xff73534f,AMBER(),true);
            case SHOP->storefront(p,false);
            case ROOFTOP->{
                building(p,4.25f,5.65f,3.4f,0xff7b6c78,0xff5a4b5c,GLASS,true);
                block(p,-.85f,6.06f,.55f,1.12f,.85f,1.32f,0xff92929a);
                block(p,-.85f,6.90f,.55f,1.22f,.18f,1.43f,SHADOW);
                for(int j:new int[]{-1,1})pillar((x,y,z,w,h,d,c)->p.box(x,y+6.0f,z,w,h,d,c),j*.90f,-.9f,1.7f,STEEL);
            }
            case ALLEY->{
                building(p,4.15f,4.35f,3.6f,0xff897779,0xff654f59,0xff96aeb6,true);
                block(p,1.2f,.25f,-1.92f,1.15f,.72f,.80f,0xff466b6b);
                block(p,1.20f,.98f,-1.92f,1.20f,.11f,.85f,SHADOW);
            }
            case WAREHOUSE->shutter(p,4.35f,3.55f,4.2f);
            case LOADING->{
                block(p,0,0,0,3.75f,.40f,3.5f,STEEL);block(p,0,.40f,.68f,3.40f,2.13f,1.95f,0xff805d56);
                for(int i=-2;i<=2;i++)block(p,i*.57f,.48f,-.31f,.09f,1.91f,.07f,0xffb18472);
                crate(p,-1.02f,.40f,-.79f,.80f);crate(p,.02f,.40f,-.91f,.92f);crate(p,.02f,1.32f,-.91f,.68f);
            }
            case DEPOT->platform(p,false);
            case TRAIN->platform(p,true);
            case NEON->storefront(p,true);
            case ARCADE->{
                storefront(p,true);
                for(int i=-1;i<=1;i++){
                    block(p,i*.85f,0,-2.10f,.66f,1.58f,.48f,SHADOW);
                    block(p,i*.85f,.83f,-2.37f,.48f,.46f,.06f,i%2==0?0xffdf75b2:0xff66c8d4);
                    block(p,i*.85f,1.28f,-2.37f,.47f,.14f,.07f,GOLD);
                }
            }
            case MARQUEE->{
                building(p,4.25f,4.25f,3.6f,0xff6f5868,DEEP_RED,AMBER(),false);
                block(p,0,2.3f,-2.05f,4.0f,.32f,.55f,RED);
                for(int i=-4;i<=4;i++)block(p,i*.42f,2.36f,-2.36f,.16f,.12f,.055f,GOLD);
                block(p,0,2.71f,-1.93f,3.15f,.66f,.17f,SHADOW);
                block(p,0,2.96f,-2.03f,2.64f,.16f,.05f,WHITE);
            }
            case PLAZA->{
                block(p,0,0,0,3.8f,.15f,3.8f,STEEL);
                block(p,0,.15f,0,2.15f,.52f,2.15f,SHADOW);
                block(p,0,.67f,0,1.80f,.10f,1.80f,RED);
                for(int side:new int[]{-1,1}){pillar(p,side*1.55f,.75f,2.5f,SHADOW);block(p,side*1.55f,2.50f,.75f,.31f,.29f,.31f,GOLD);}
            }
        }
    }
    static boolean characterAt(Station st){
        // The same fixed actor stands beside a landmark at a given route coordinate.
        // Once every few stations, on alternating sides; never every single block.
        return Math.floorMod(st.index,4)==0&&st.side==(Math.floorMod(st.index/4,2)==0?1:-1);
    }
    static boolean characterAt2D(Station st){
        // 7 x 9.4 blocks > the complete -7..58 visible station window.
        // Fixed absolute placements mean no duplicate actor or frame-to-frame switching.
        return Math.floorMod(st.index,7)==0&&st.side==(Math.floorMod(st.index/7,2)==0?1:-1);
    }
    private static void character(Shape p,Station st,long t){
        float cx=st.side*2.73f,z=st.z-1.25f,y=GROUND;
        float wave=(float)Math.sin((t+st.index*73)/210.0);
        // Gentle inward turn as the rider approaches, with a steady stance.
        float proximity=Math.max(0f,Math.min(1f,(15f-Math.abs(z))/12f));
        float angle=st.side*(.12f+.12f*proximity+.025f*wave);
        float cs=(float)Math.cos(angle),sn=(float)Math.sin(angle);
        Shape original=p;
        p=(x0,y0,z0,w0,h0,d0,c0)->{float dx=x0+w0/2-cx,dz=z0+d0/2-z;
            original.box(cx+dx*cs+dz*sn-w0/2,y0,z-dx*sn+dz*cs-d0/2,w0,h0,d0,c0);};
        // Stylized red/black mask, white eyes, chest harness, utility belt,
        // boots and crossed decorative hilts. A playful one-handed wave.
        for(int side:new int[]{-1,1}){
            block(p,cx+side*.19f,y,z,.32f,.59f,.34f,MASK);
            block(p,cx+side*.19f,y+.18f,z-.015f,.28f,.44f,.33f,RED);
            block(p,cx+side*.19f,y,z-.065f,.35f,.17f,.42f,MASK);
        }
        block(p,cx,y+.59f,z,.76f,.63f,.41f,RED);
        for(int side:new int[]{-1,1})block(p,cx+side*.27f,y+.61f,z-.21f,.17f,.57f,.07f,MASK);
        block(p,cx,y+.58f,z,.79f,.12f,.46f,MASK);block(p,cx,y+.59f,z-.25f,.13f,.10f,.05f,GOLD);
        block(p,cx,y+1.21f,z,.52f,.53f,.46f,RED);
        for(int side:new int[]{-1,1}){
            block(p,cx+side*.13f,y+1.36f,z-.24f,.18f,.23f,.055f,MASK);
            block(p,cx+side*.13f,y+1.46f,z-.275f,.105f,.055f,.025f,WHITE);
        }
        float arm=cx-st.side*.48f;
        block(p,arm,y+.66f,z,.21f,.53f,.24f,RED);block(p,arm,y+.63f,z-.05f,.23f,.18f,.27f,MASK);
        float raised=cx+st.side*.48f;
        block(p,raised,y+1.01f,z,.22f,.28f,.25f,RED);
        block(p,raised+st.side*(.13f+wave*.06f),y+1.24f,z-.05f,.22f,.37f,.24f,RED);
        block(p,raised+st.side*(.13f+wave*.06f),y+1.56f,z-.08f,.25f,.17f,.25f,MASK);
        // Visible decorative hilts remain behind shoulders, no interaction.
        block(p,cx-.34f,y+1.12f,z+.27f,.11f,.37f,.14f,SHADOW);
        block(p,cx+.34f,y+1.12f,z+.27f,.11f,.37f,.14f,SHADOW);
    }
    private static Shape inward(Shape p,int side,float cx,float depth,float scale){
        return (x,y,z,w,h,d,c)->{float xx=side<0?-(z+d):z,zz=side<0?x:-(x+w);
            p.box(cx+xx*scale,GROUND+y,depth+zz,d*scale,h,w,c);};
    }
    static boolean compactStandSafe(){
        for(int side:new int[]{-1,1}){
            boolean[] safe={true},front={false};
            stand(inward((x,y,z,w,h,d,c)->{
                if(side<0?x< -4.40f||x+w> -1.82f:x<1.82f||x+w>4.40f)safe[0]=false;
                if(c==RED&&Math.abs(w-.07f*.78f)<.002f&&d>2){front[0]=side<0?x> -3.30f:x<3.30f;}
            },side,side*3.30f,0,.78f));
            if(!safe[0]||!front[0])return false;
        }
        return true;
    }
    private static void scene(Shape p,Station st,long time){scene(p,st,time,false);}
    private static void scene(Shape p,Station st,long time,boolean spatial){
        Set kind=LOCATIONS[st.chapter][st.slot];
        float center=st.side*5.85f;
        // Dense, organized scene set along the same street. Character has its own
        // inner sidewalk lane, separated from the architecture and the notes.
        Shape q=(x,y,z,w,h,d,c)->p.box(center+x,GROUND+y,st.z+z,w,h,d,c);
        if(spatial&&kind!=Set.TRAIN&&kind!=Set.FOOD_TRUCK){
            // Source storefront fronts point -Z. A true quarter turn places
            // the left frontage at +X, the right frontage at -X; no mirror.
            float cx=st.side*(kind==Set.STAND?3.30f:5.85f),scale=kind==Set.STAND?.78f:1f;
            q=inward(p,st.side,cx,st.z,scale);
        }
        set(q,kind,st.chapter,st.index);
        // Small lamp/planter gives every street a coherent repeating streetscape.
        float inner=st.side*3.36f;
        if(Math.floorMod(st.index+st.side,2)==0){
            p.box(inner-.055f,GROUND,st.z+2.65f,.11f,2.15f,.11f,SHADOW);
            p.box(inner-.18f,GROUND+2.12f,st.z+2.52f,.36f,.18f,.37f,GOLD);
        }
        if(spatial?characterAt(st):characterAt2D(st))character(p,st,time);
    }
    private static void skyline(Shape p,long time,long duration,boolean extreme){
        long first=(long)Math.floor((Math.max(0,time)*SPEED-5)/(SPACE*1.55));
        for(long n=first;n<first+(extreme?6:5);n++)for(int side:new int[]{-1,1}){
            float z=(float)(n*SPACE*1.55-Math.max(0,time)*SPEED);
            if(z<-6||z>60)continue;
            float x=side<0?-14f:10.15f,h=4.9f+Math.floorMod((int)(n*13+side*3),5)*.80f;
            int c=mix(0xff4f566b,HORIZON[chapter(Math.round(n*SPACE*1.55/SPEED),duration)],.24);
            p.box(x,GROUND,z,3.70f,h,6.0f,c);
            p.box(x+.46f,GROUND+h,z+.7f,2.78f,.38f,4.6f,mix(c,STEEL,.25));
            for(int j=0;j<2;j++)p.box(x+.85f+j*1.55f,GROUND+.65f,z-.03f,.15f,h-1.05f,.025f,0xffad9e99);
        }
    }
    static void draw3D(RideScenery3D.Boxes sink,long time,long duration,boolean extreme,double pulse){
        int sky=palette(SKY,time,duration),horizon=palette(HORIZON,time,duration),ground=palette(GROUND_COLORS,time,duration);
        float width=extreme?17f:15f,ceiling=15.5f,far=62;
        sink.floor(-width,GROUND-.14f,-6,width*2,.14f,far+6,ground);
        sink.add(-width-.08f,GROUND,-6,.08f,ceiling,far+6,sky);sink.add(width,GROUND,-6,.08f,ceiling,far+6,sky);
        sink.add(-width,GROUND,far,width*2,ceiling,.08f,horizon);
        sink.add(-width,GROUND,-6.08f,width*2,ceiling,.08f,sky);
        sink.add(-width,GROUND+ceiling,-6,width*2,.08f,far+6,sky);
        for(int side:new int[]{-1,1}){
            float x=side<0?-width:ROAD_EDGE;
            sink.floor(x,GROUND-.05f,-6,width-ROAD_EDGE,.05f,far+6,0xff69616a);
            sink.floor((side<0?-ROAD_EDGE-.12f:ROAD_EDGE),GROUND-.02f,-6,.12f,.05f,far+6,STEEL);
        }
        skyline(sink::add,time,duration,extreme);
        for(var st:stations(time,duration)){
            double haze=Math.max(0,Math.min(.93,(st.z-42)/16.0));
            scene((x,y,z,w,h,d,c)->sink.add(x,y,z,w,h,d,mix(c,horizon,haze)),st,time,true);
        }
    }
    private static double k(float z){return 7.0/(7.0+Math.max(0,z));}
    static double groundY(int hy,int near,float z){return hy+(near-hy)*k(z);}
    private static double edge(double max,double f){return max*(.055+1.02*f);}
    private static int px(float x,int cx,double max,double f){
        double d=edge(max,f)+(Math.abs(x)-ROAD_EDGE)*max*.33*f;return cx+(int)Math.round(Math.copySign(d,x));
    }
    private static void project(RideScenery.Paint p,Box b,int cx,int hy,int near,double max){
        if(b.z<-.10f)return;double f=k(b.z),scale=(near-hy)/(-GROUND)*f;
        int x=px(b.x,cx,max,f),x2=px(b.x+b.w,cx,max,f);
        int y=(int)Math.round(groundY(hy,near,b.z)-(b.y-GROUND+b.h)*scale);
        int y2=(int)Math.round(groundY(hy,near,b.z)-(b.y-GROUND)*scale);
        p.rect(Math.min(x,x2),y,Math.max(1,Math.abs(x2-x)),Math.max(1,y2-y),b.c);
    }
    static void draw2D(RideScenery.Paint out,int w,int h,long time,long duration,double pulse){
        if(w<12||h<12)return;
        RideScenery.Paint p=(x,y,bw,bh,c)->{int l=Math.max(0,x),top=Math.max(0,y),r=Math.min(w,x+bw),bot=Math.min(h,y+bh);if(r>l&&bot>top)out.rect(l,top,r-l,bot-top,c);};
        int cx=w/2,hy=h*35/100,near=h*78/100;double max=Math.min(w*.45,h*.69);
        int sky=palette(SKY,time,duration),horizon=palette(HORIZON,time,duration);
        for(int i=0;i<20;i++){int y=i*hy/20,y2=(i+1)*hy/20;p.rect(0,y,w,y2-y,mix(sky,horizon,i/19.0));}
        p.rect(0,hy,w,h-hy,0xff69616a);
        int step=Math.max(3,(h-hy+119)/120);
        for(int y=hy;y<h;y+=step){double f=(y-hy)/(double)Math.max(1,near-hy);int e=(int)Math.round(edge(max,f));
            for(int side:new int[]{-1,1})p.rect(cx+side*e+(side<0?-3:0),y,3,Math.min(step,h-y),STEEL);}
        var list=new ArrayList<Box>(500);
        Shape gather=(x,y,z,bw,bh,d,c)->list.add(new Box(x,y,z,bw,bh,d,c));
        skyline(gather,time,duration,false);
        for(var st:stations(time,duration)){double haze=Math.max(0,Math.min(.95,(st.z-42)/16.0));
            scene((x,y,z,bw,bh,d,c)->gather.box(x,y,z,bw,bh,d,mix(c,horizon,haze)),st,time);}
        list.sort(Comparator.comparingDouble(Box::z).reversed());
        for(var b:list)project(p,b,cx,hy,near,max);
    }
}
