package uk.bendiebuildstudios.partygames;

import java.util.ArrayList;
import java.util.List;
import java.util.EnumMap;
import java.util.Map;
import java.util.HashMap;

/**
 * A film journey is not a short repeating ring: every visible station belongs
 * to an absolute route coordinate and one of six song-progress chapters.
 * Geometry is cached by chapter/variant, never rebuilt every frame; a station
 * keeps its identity as it passes the player. Palette transitions are blended
 * across chapter boundaries and the hit lane/camera are never modified.
 */
final class RideFilmRoute {
    private RideFilmRoute(){}
    private static final float SPACE=13.6f,SPEED=.0064f;
    private static final int INK=0xff292b35,WHITE=0xfff1e9db,LEAF=0xff4e8350,GOLD=0xffd9ab58;
    private static final int[] COLORS={0xffe76669,0xffedbd59,0xff64b3d4,0xff9d79c0,0xff69ba83};
    private enum Kind {
        MESA,CAR,GARAGE,GAS,DINER,TRACK,STADIUM,FLAG,CITY,BRIDGE,FINISH,
        BED,BLOCKS,TOYBOX,TRAIN,WESTERN,ARCADE,ALIEN,ROCKET,PLANET,PLAYSET,
        DOCK,TAVERN,SHIP,ISLAND,FORT,CAVE,TREASURE,LAGOON,
        BEACH,PALM,HUT,SURF,LAB,REEF,WATERFALL,FLOWERS,
        GATE,TRAM,ROBOT,HIGHRISE,TORII,
        REACTOR,PLATFORM,PORTAL,SPACE,POWER,
        HOUSE,BALLOONS,CLOUD,MOUNTAIN,CAMP,
        ALLEY,WAREHOUSE,TRANSIT,VAULT,ROOFTOP,MARKET,CHIMI,MERC
    }
    record Scene(int sky,int ground,int horizon,int material,int trim,int glow,Kind landmark,Kind companion){}
    private static Scene scene(int sky,int ground,int horizon,int mat,int trim,int glow,Kind near,Kind other){return new Scene(0xff000000|sky,0xff000000|ground,0xff000000|horizon,0xff000000|mat,0xff000000|trim,0xff000000|glow,near,other);}
    private static final EnumMap<RideScenery,List<Scene>> ROUTES=new EnumMap<>(RideScenery.class);
    static {
        ROUTES.put(RideScenery.DISNEY_CARS,List.of(
            scene(0x78b2d2,0x9b694b,0xd3b083,0xb76b49,0x78483b,0xf4cb79,Kind.MESA,Kind.CAR),
            scene(0xe09d71,0x8d6449,0xc58a5f,0xc77a51,0x9e343c,0xf7cb8a,Kind.GARAGE,Kind.GAS),
            scene(0xf1a16f,0x995c45,0xd47f59,0x9d513c,0xe0b169,0xe8cf8c,Kind.DINER,Kind.MESA),
            scene(0x6da1c9,0x4a505b,0x9ab7c3,0x696f81,0xa23f49,0xf5d07d,Kind.STADIUM,Kind.TRACK),
            scene(0x463957,0x42404f,0x7a5263,0x4d5973,0xd14956,0xf7be75,Kind.CITY,Kind.CAR),
            scene(0xf39b75,0x514b58,0xe2b27b,0x756a71,0xc53f48,0xffe1a4,Kind.FINISH,Kind.FLAG)));
        ROUTES.put(RideScenery.DISNEY_TOYSTORY,List.of(
            scene(0x85bfdc,0xb78d63,0xeacb98,0xd1a871,0x577cba,0xf4d26d,Kind.BED,Kind.BLOCKS),
            scene(0xe9b47e,0xbf8e69,0xe6c393,0xb66e4b,0x975644,0xf1cc82,Kind.TRAIN,Kind.WESTERN),
            scene(0x35456c,0x54495d,0x566a86,0x6b4a78,0x64aecc,0xf5bf6e,Kind.ARCADE,Kind.ALIEN),
            scene(0x142342,0x35435d,0x3d507a,0xb4bfca,0x5d7fbd,0x6ee8e2,Kind.ROCKET,Kind.PLANET),
            scene(0x8bbdd9,0xb3a179,0xe3d7a1,0xc19c69,0xc65552,0x85c867,Kind.PLAYSET,Kind.TOYBOX),
            scene(0xeab48b,0xad946f,0xe5c49a,0xc58c62,0x6287ba,0xf6d57c,Kind.BLOCKS,Kind.HOUSE)));
        ROUTES.put(RideScenery.DISNEY_PIRATES,List.of(
            scene(0x5d8396,0x3e6870,0x77949b,0x775335,0xb58a57,0xf4d68b,Kind.DOCK,Kind.TAVERN),
            scene(0x617c90,0x48636c,0x9b9e9d,0x765538,0xc8b18b,0xe8bc72,Kind.SHIP,Kind.DOCK),
            scene(0x1b304b,0x30525f,0x4b6873,0x5c5248,0xb4ac83,0xc9dfde,Kind.SHIP,Kind.ISLAND),
            scene(0x282b38,0x414546,0x54535a,0x6d6657,0x9a7c4c,0xf4d168,Kind.CAVE,Kind.TREASURE),
            scene(0x655f65,0x595759,0x9e8372,0x777365,0xa68b66,0xf3bb7d,Kind.FORT,Kind.TAVERN),
            scene(0x73acb5,0x397e83,0xb3c79d,0x827247,0x557d52,0xf5d68d,Kind.LAGOON,Kind.ISLAND)));
        ROUTES.put(RideScenery.DISNEY_STITCH,List.of(
            scene(0x72bee0,0xe4c696,0xb3e0dc,0xb68e5f,0xdf9461,0xf9db8c,Kind.BEACH,Kind.SURF),
            scene(0x6eacd0,0xb7bc87,0xe2d5a4,0xc5a777,0xd16c53,0xffd18a,Kind.HUT,Kind.PALM),
            scene(0x283b65,0x414c6a,0x5a7ca0,0x718fba,0x488cba,0x86e7e2,Kind.LAB,Kind.ROCKET),
            scene(0x1d6687,0x438b93,0x559eab,0x5f9f8b,0x9f78bb,0x79d8cd,Kind.REEF,Kind.SURF),
            scene(0x518fa0,0x70934d,0xa6c4a3,0x6d8b58,0x82764c,0x8bd9d9,Kind.WATERFALL,Kind.PALM),
            scene(0xd69380,0x9f995f,0xe9bf85,0xa88458,0xe87563,0xf9d48d,Kind.FLOWERS,Kind.BEACH)));
        ROUTES.put(RideScenery.DISNEY_BIGHERO,List.of(
            scene(0xf0a281,0x695f6c,0xd2a3a0,0xb36e67,0x596c89,0xeecf87,Kind.CITY,Kind.TRAM),
            scene(0x9ebdba,0x6f8b73,0xded2ac,0xc75450,0xbba078,0xf3de9f,Kind.TORII,Kind.GATE),
            scene(0x6f88b1,0x48566c,0x8094b3,0x8399bb,0x5375a2,0x67cde0,Kind.LAB,Kind.ROBOT),
            scene(0xf0a387,0x655c68,0xdb9b89,0xa95155,0x796c7b,0xe9cc91,Kind.BRIDGE,Kind.TRAM),
            scene(0x312b55,0x44435f,0x5b537e,0x5c6a94,0xcb5c70,0x6ee4e0,Kind.HIGHRISE,Kind.CITY),
            scene(0x5d7dab,0x515e78,0x90a7c2,0x8cacc4,0xd75d61,0xb0edf0,Kind.ROBOT,Kind.POWER)));
        ROUTES.put(RideScenery.DISNEY_AVENGERS,List.of(
            scene(0x688fb0,0x46566b,0x8ba5bc,0x62748b,0x9ba7b3,0x9bd6df,Kind.CITY,Kind.BRIDGE),
            scene(0x234465,0x35485e,0x537da0,0x637994,0x94abcd,0x65e5ff,Kind.REACTOR,Kind.LAB),
            scene(0x457894,0x465965,0x8ca9b5,0x657a8b,0x8ea3b4,0xb6e0e1,Kind.PLATFORM,Kind.POWER),
            scene(0x597c83,0x587b65,0xa5b497,0x738f81,0xc6aa68,0x73e2d2,Kind.GATE,Kind.PORTAL),
            scene(0x201b46,0x393958,0x564c78,0x63728d,0xab82bc,0x84cfef,Kind.SPACE,Kind.PLANET),
            scene(0x334b6f,0x3b4358,0x6a839e,0x737b93,0xc4a15f,0x7be5f2,Kind.HIGHRISE,Kind.REACTOR)));
        ROUTES.put(RideScenery.DISNEY_UP,List.of(
            scene(0x86bbd7,0xa1b477,0xded6ad,0xd3aa74,0x996c69,0xf5d67e,Kind.HOUSE,Kind.BALLOONS),
            scene(0x80b6d9,0xa4c1bc,0xdce5dd,0xc8a472,0x80adbf,0xf9d9a2,Kind.BALLOONS,Kind.CLOUD),
            scene(0x9cc7df,0xb6d0cb,0xeff0de,0xd6e2de,0x91b4c8,0xf4dfaf,Kind.CLOUD,Kind.BALLOONS),
            scene(0x6f9ba5,0x7c9d72,0xb2c2a5,0x728b76,0x536c59,0xdad7a2,Kind.MOUNTAIN,Kind.CAMP),
            scene(0x80abbd,0x729a77,0xb0ccbe,0x698a7c,0x8cc4ca,0xc4f0ed,Kind.WATERFALL,Kind.MOUNTAIN),
            scene(0xe5b188,0x91ac73,0xe7d9a9,0xba9867,0xa27663,0xf7d68d,Kind.CAMP,Kind.HOUSE)));
        ROUTES.put(RideScenery.DISNEY_TANGLED,List.of(
            scene(0x86bcd5,0x76a467,0xb6d3a2,0xa68764,0x846194,0xffd47a,Kind.HOUSE,Kind.FLOWERS),
            scene(0xabc5b8,0x789963,0xd5c7ac,0x9d795b,0xa36b59,0xf9d48d,Kind.TAVERN,Kind.CAMP),
            scene(0x739eb2,0x557f56,0x9fbba9,0x9b8c7e,0x6e5284,0xffcd77,Kind.HOUSE,Kind.MOUNTAIN),
            scene(0xd1b293,0x9f956d,0xf3d6af,0xd1b084,0x825b90,0xf6c56d,Kind.HOUSE,Kind.GATE),
            scene(0x77618c,0x635c79,0xc58a95,0xb49166,0x9870a8,0xffd37e,Kind.DOCK,Kind.BALLOONS),
            scene(0x35345d,0x515069,0x705b80,0x8e7194,0xa481ac,0xffca58,Kind.BALLOONS,Kind.HOUSE)));
        ROUTES.put(RideScenery.DEADPOOL,List.of(
            scene(0x4b3447,0x3e3740,0x745160,0x5d414c,0xaa3f4f,0xe3a293,Kind.ALLEY,Kind.MERC),
            scene(0x62444c,0x514046,0x88636a,0x765c5d,0xbd4a55,0xf0b08b,Kind.WAREHOUSE,Kind.VAULT),
            scene(0x5d415b,0x48414e,0x80617c,0x65506b,0xc64b61,0xe0aa9b,Kind.TRANSIT,Kind.CHIMI),
            scene(0x393248,0x423b4e,0x70596b,0x635568,0xcc5260,0xbfc1c8,Kind.VAULT,Kind.PLATFORM),
            scene(0x7a5357,0x4b4149,0x9c7173,0x70636a,0xd25d65,0xf6c7a3,Kind.ROOFTOP,Kind.HIGHRISE),
            scene(0x4b354d,0x393742,0x745366,0x65515f,0xc84c5f,0xeab19d,Kind.CHIMI,Kind.MERC)));
    }
    static boolean supports(RideScenery theme){return ROUTES.containsKey(theme);}
    static int chapter(long t,long duration){return Math.min(5,(int)(Math.max(0,Math.min(t,Math.max(1,duration)-1))*6/Math.max(1,duration)));}
    static long arrival(long station){return Math.round(station*SPACE/SPEED);}
    static int stationChapter(long station,long duration){return chapter(arrival(station),duration);}
    static double track(long t){return Math.max(0,t)*SPEED;}
    static float stationZ(long station,long t){return (float)(station*SPACE-track(t));}
    static Scene chapterScene(RideScenery theme,int chapter){return ROUTES.get(theme).get(chapter);}
    private static int blend(int a,int b,double t){return 0xff000000|((int)(((a>>>16)&255)*(1-t)+((b>>>16)&255)*t)<<16)|((int)(((a>>>8)&255)*(1-t)+((b>>>8)&255)*t)<<8)|(int)((a&255)*(1-t)+(b&255)*t);}
    private static int shade(int c,float f){return 0xff000000|((int)(((c>>>16)&255)*f)<<16)|((int)(((c>>>8)&255)*f)<<8)|(int)((c&255)*f);}
    private static int sceneColor(RideScenery theme,long t,long duration,int channel){
        double pos=Math.max(0,Math.min(5.999,t*6.0/Math.max(1,duration))),fraction=pos-Math.floor(pos);int n=(int)pos;
        Scene a=chapterScene(theme,n), b=chapterScene(theme,Math.min(5,n+1));
        // Smooth transition over the last 26% of each chapter; never a flash.
        double f=Math.max(0,(fraction-.74)/.26);f=f*f*(3-2*f);
        return blend(color(a,channel),color(b,channel),f);
    }
    private static int color(Scene s,int channel){return switch(channel){case 0->s.sky();case 1->s.ground();default->s.horizon();};}
    private record Box(float x,float y,float z,float w,float h,float d,int c){}
    private record Key(RideScenery theme,int chapter,int variant,int side,boolean extreme){}
    private static final Map<Key,List<Box>> CACHE=new HashMap<>();
    @FunctionalInterface private interface Shape{void b(float x,float y,float z,float w,float h,float d,int c);}
    private static void b(Shape p,float x,float y,float z,float w,float h,float d,int c){p.b(x,y,z,w,h,d,c);}
    private static void block(Shape p,float x,float y,float z,float w,float h,float d,int c){b(p,x-w/2,y,z-d/2,w,h,d,c);}
    private static void ball(Shape p,float x,float y,float z,float r,int c){for(int k=-1;k<=1;k++){float w=(float)Math.sqrt(1-k*k*.36)*2*r;block(p,x,y+k*r*.55f,z,w,r*.58f,w,shade(c,k==1?1:k==0?.92f:.83f));}}
    private static void pillar(Shape p,float x,float h,float z,int c){block(p,x,0,z,.24f,h,.24f,c);}
    private static void plinth(Shape p,float w,int c){block(p,0,0,0,w,.22f,w*.65f,c);}
    private static void building(Shape p,float w,float h,float d,int mat,int trim,int glow,int n){
        block(p,0,0,0,w,h,d,mat);block(p,0,h,0,w+.17f,.18f,d+.17f,trim);block(p,0,h+.18f,0,w*.68f,.18f,d*.72f,trim);
        for(int j=0;j<Math.min(4,(int)(h/.56f));j++)for(int k=-1;k<=1;k+=2)block(p,k*w*.27f,.40f+j*.54f,-d/2-.04f,w*.18f,.22f,.08f,glow);
        if((n&1)==0)block(p,0,0,-d/2-.05f,w*.20f,Math.min(1.15f,h),.10f,trim);
    }
    private static void roof(Shape p,float w,float h,float d,int mat){for(int i=0;i<3;i++)block(p,0,h+i*.24f,0,w+.2f-i*w*.23f,.25f,d+.18f-i*d*.10f,mat);}
    private static void arch(Shape p,float w,float h,int mat,int trim){block(p,-w/2+.2f,0,0,.45f,h,1.1f,mat);block(p,w/2-.2f,0,0,.45f,h,1.1f,mat);block(p,0,h,0,w,.25f,1.18f,trim);block(p,0,h+.25f,0,w*.76f,.15f,1.0f,trim);}
    private static void car(Shape p,int mat,int glass,int n){
        block(p,0,.20f,0,1.4f,.56f,2.4f,mat);block(p,0,.76f,.18f,1.12f,.48f,1.25f,glass);block(p,0,1.24f,.18f,1.14f,.13f,1.27f,mat);
        block(p,0,.76f,-.84f,1.25f,.12f,.48f,mat);
        for(int k:new int[]{-1,1})for(int j:new int[]{-1,1}){block(p,k*.72f,0,j*.80f,.25f,.48f,.45f,INK);block(p,k*.84f,.14f,j*.80f,.05f,.19f,.21f,0xffb6bfc4);}
        for(int k:new int[]{-1,1}){block(p,k*.43f,.46f,-1.24f,.24f,.16f,.09f,WHITE);block(p,k*.43f,.46f,1.24f,.24f,.10f,.09f,0xffb62e39);}
        block(p,0,.25f,-1.27f,1.35f,.10f,.10f,0xffb7b7be);
        for(int k:new int[]{-1,1}){block(p,k*.24f,.85f,-.48f,.39f,.28f,.06f,WHITE);block(p,k*.24f,.90f,-.52f,.18f,.19f,.035f,0xff5788a4);block(p,k*.24f+.025f,.925f,-.54f,.075f,.12f,.025f,INK);}
        block(p,0,.37f,-1.34f,.64f,.12f,.04f,INK);block(p,0,.43f,-1.37f,.44f,.04f,.025f,WHITE);
    }
    private static void tree(Shape p,int mat,int trim,float size){block(p,0,0,0,.35f*size,size*1.7f,.35f*size,mat);ball(p,0,size*1.7f,0,.76f*size,trim);}
    private static void palm(Shape p,int mat,int trim,int n){for(int j=0;j<4;j++)block(p,j*.08f,.65f*j,0,.28f,.72f,.28f,mat);block(p,.20f,2.6f,0,2.65f,.16f,.45f,trim);block(p,.20f,2.6f,0,.48f,.16f,2.3f,trim);block(p,.20f,2.76f,0,1.10f,.21f,1.10f,trim);}
    private static void rails(Shape p,int mat,int trim){for(int k=0;k<3;k++)block(p,0,0,(k-1)*.66f,3.0f,.09f,.22f,mat);for(int k:new int[]{-1,1})block(p,k*.60f,.09f,0,.08f,.08f,2.1f,trim);}
    private static void ship(Shape p,int mat,int trim,int glow,int n){
        block(p,0,.10f,0,2.4f,.40f,4.4f,mat);block(p,0,.50f,0,2.1f,.42f,3.9f,mat);block(p,0,.92f,0,1.95f,.14f,3.8f,trim);
        for(int k:new int[]{-1,1}){pillar(p,k*.73f,1.5f,.85f,mat);block(p,k*.73f,1.48f,.15f,.12f,.13f,2.6f,trim);}
        pillar(p,0,4.8f,-.65f,mat);block(p,0,2.3f,-.65f,2.2f,1.92f,.20f,glow);block(p,0,4.22f,-.65f,1.6f,.15f,.20f,glow);
        pillar(p,0,3.4f,1.18f,mat);block(p,0,1.8f,1.18f,1.55f,1.22f,.17f,glow);block(p,.23f,4.72f,-.65f,.52f,.31f,.06f,INK);
    }
    private static void balloons(Shape p,int n,float y){for(int j=0;j<5;j++){float x=(j-2)*.49f,z=(j%3-1)*.39f,h=y+(j%2)*.44f;block(p,x,0,z,.035f,h,.035f,WHITE);ball(p,x,h,z,.40f,COLORS[(j+n)%5]);}}
    private static void hill(Shape p,int mat,float h,float w){for(int k=0;k<4;k++)block(p,0,k*h/4,0,w*(1-k*.17f),h/4,w*.75f*(1-k*.15f),shade(mat,.74f+k*.075f));}
    private static void machine(Shape p,int mat,int trim,int glow,int n){block(p,0,0,0,2.1f,2.5f,1.2f,mat);block(p,0,.8f,-.66f,1.65f,1.12f,.16f,trim);for(int j=0;j<3;j++)block(p,(j-1)*.43f,1.2f,-.76f,.19f,.13f,.08f,glow);block(p,0,2.50f,0,2.25f,.17f,1.28f,glow);}
    private static void sceneObject(Shape p,Kind type,Scene s,int n){
        int mat=s.material(),trim=s.trim(),glow=s.glow();float h=2.5f+(n%3)*.55f;
        switch(type){
            case MESA->{hill(p,mat,4.2f+n%2,4.1f);block(p,0,4.2f+n%2,0,1.2f,.55f,1.35f,trim);block(p,-1.7f,0,-1.12f,.4f,1.3f,.4f,LEAF);block(p,-1.4f,.6f,-1.12f,.6f,.18f,.22f,LEAF);}
            case CAR->car(p,n%2==0?trim:glow,0xff83b2c6,n);
            case GARAGE->{building(p,3.8f,2.7f,2.5f,mat,trim,glow,n);block(p,0,.12f,-1.29f,2.5f,1.45f,.12f,INK);for(int j=0;j<3;j++)block(p,0,.45f+j*.43f,-1.36f,2.4f,.09f,.08f,trim);block(p,0,2.1f,-1.37f,2.1f,.31f,.08f,glow);}
            case GAS->{plinth(p,3.4f,trim);for(int k:new int[]{-1,1}){block(p,k*.85f,.22f,0,.48f,1.5f,.58f,mat);block(p,k*.85f,.95f,-.32f,.34f,.38f,.09f,glow);pillar(p,k*1.35f,2.75f,.46f,trim);}block(p,0,2.75f,0,3.2f,.25f,1.4f,trim);block(p,0,3f,0,2.5f,.12f,1.25f,glow);}
            case DINER->{building(p,3.7f,2.5f,2.4f,mat,trim,glow,n);block(p,0,1.9f,-1.4f,3.9f,.20f,.75f,trim);for(int j=-2;j<=2;j++)block(p,j*.56f,2.10f,-1.5f,.24f,.10f,.14f,glow);}
            case TRACK->{plinth(p,3.6f,INK);for(int j=-1;j<=1;j++){block(p,j*.95f,.22f,0,.4f,.035f,2f,WHITE);pillar(p,j*.95f,1.55f,.75f,trim);block(p,j*.95f,1.4f,.75f,.55f,.32f,.15f,j%2==0?trim:WHITE);}}
            case STADIUM->{for(int j=0;j<4;j++){block(p,0,j*.48f,j*.40f,4.0f,.48f,2.2f,mat);for(int k=-1;k<=1;k++)block(p,k*1.1f,j*.48f+.48f,j*.4f-.65f,.8f,.17f,.45f,(j+k)%2==0?trim:glow);}for(int k:new int[]{-1,1})pillar(p,k*1.7f,3.5f,1.2f,INK);}
            case FLAG->{pillar(p,0,3.3f,0,mat);block(p,.58f,2.70f,0,1.2f,.72f,.12f,WHITE);for(int j=0;j<3;j++)for(int k=0;k<2;k++)if((j+k)%2==0)block(p,.18f+j*.4f,2.72f+k*.36f,-.075f,.4f,.36f,.03f,INK);}
            case FINISH->{arch(p,3.8f,3.1f,trim,glow);for(int k=-3;k<=3;k++)block(p,k*.45f,3.11f,-.62f,.42f,.20f,.10f,k%2==0?WHITE:INK);block(p,0,0,0,2.2f,.15f,1.8f,GOLD);}
            case CITY,HIGHRISE->{for(int j=-1;j<=1;j++){float ht=h+2.2f+Math.abs(j)*.7f;final int index=j;Shape q=(x,y,z,w,a,d,c)->p.b(x+index*1.45f,y,z+Math.abs(index)*.5f,w,a,d,c);building(q,1.32f,ht,1.45f,j%2==0?mat:shade(mat,.80f),trim,glow,n+j);}}
            case BRIDGE->{arch(p,3.9f,4.2f,mat,trim);for(int j=-2;j<=2;j++)block(p,j*.62f,2.2f+Math.abs(j)*.35f,0,.10f,2f-Math.abs(j)*.35f,.10f,trim);block(p,0,.34f,0,3.9f,.25f,2.7f,mat);}
            case BED->{block(p,0,.15f,0,3.5f,.56f,3.2f,trim);block(p,0,.71f,0,3.35f,.42f,3.0f,WHITE);block(p,0,1.13f,.50f,3.3f,.15f,2.0f,mat);block(p,0,1.14f,-.92f,2.3f,.28f,.75f,glow);block(p,0,.15f,-1.62f,3.55f,2.8f,.30f,trim);}
            case BLOCKS->{for(int j=-1;j<=1;j++){float ht=.8f+Math.abs(j)*.4f;block(p,j*1.06f,0,0,1.0f,ht,1.0f,COLORS[(j+n+6)%5]);block(p,j*1.06f,ht*.4f,-.52f,.6f,.14f,.07f,WHITE);block(p,j*1.06f,ht*.2f,-.54f,.12f,.5f,.05f,WHITE);}block(p,0,.80f,.1f,.78f,.78f,.78f,glow);}
            case TOYBOX->{block(p,0,0,0,3.3f,1.25f,2.4f,mat);block(p,0,1.25f,0,3.4f,.18f,2.5f,trim);for(int j=-1;j<=1;j++)ball(p,j*.85f,1.72f,0,.44f,COLORS[(j+n+6)%5]);block(p,0,.5f,-1.23f,1.7f,.32f,.08f,glow);}
            case TRAIN->{rails(p,mat,trim);block(p,0,.22f,0,1.8f,.64f,2.8f,trim);block(p,0,.86f,-.5f,1.38f,.60f,1.45f,mat);block(p,0,.86f,.68f,1.45f,1.20f,.92f,mat);block(p,0,2.06f,.68f,1.6f,.14f,1.08f,glow);block(p,0,1.46f,-.9f,.34f,.65f,.34f,INK);for(int k:new int[]{-1,1})for(int j=-1;j<=1;j++)block(p,k*.9f,.18f,j*.83f,.25f,.52f,.52f,INK);}
            case WESTERN->{building(p,3.2f,2.8f,2.3f,mat,trim,glow,n);block(p,0,2.25f,-1.2f,2.25f,.42f,.15f,trim);block(p,-1.85f,0,-.6f,.30f,1.8f,.30f,LEAF);block(p,-1.6f,.8f,-.6f,.64f,.2f,.2f,LEAF);}
            case ARCADE->{machine(p,mat,trim,glow,n);for(int j=-1;j<=1;j++)block(p,j*.42f,.62f,-.76f,.20f,.12f,.19f,COLORS[(j+n+6)%5]);}
            case ALIEN->{plinth(p,2.8f,trim);ball(p,0,1.28f,0,1.02f,0xff8db64c);ball(p,0,2.02f,0,.73f,0xff95c451);for(int j=-1;j<=1;j++){block(p,j*.36f,2.06f,-.65f,.31f,.23f,.10f,WHITE);block(p,j*.36f,2.06f,-.73f,.10f,.15f,.05f,INK);}block(p,0,2.73f,0,.12f,.42f,.12f,0xff95c451);ball(p,0,3.14f,0,.19f,0xff95c451);}
            case ROCKET->{block(p,0,.35f,0,1.6f,3.5f,1.6f,mat);block(p,0,3.85f,0,1.2f,.46f,1.2f,trim);block(p,0,4.31f,0,.7f,.5f,.7f,trim);block(p,0,4.81f,0,.31f,.35f,.31f,trim);ball(p,0,2.6f,-.70f,.40f,glow);for(int k:new int[]{-1,1})block(p,k*.95f,.3f,0,.3f,1.3f,1.2f,trim);block(p,0,.05f,0,.48f,.32f,.48f,glow);}
            case PLANET,SPACE->{ball(p,0,2.6f,0,1.55f,mat);block(p,0,2.41f,0,4.0f,.14f,.65f,glow);block(p,0,2.41f,0,.62f,.14f,3.0f,glow);ball(p,-1.6f,4.35f,.6f,.48f,trim);}
            case PLAYSET->{arch(p,3.5f,2.7f,mat,trim);block(p,0,.55f,0,3.3f,.31f,1.4f,mat);block(p,0,2.95f,0,3.6f,.14f,1.4f,glow);for(int k:new int[]{-1,1})block(p,k*1.25f,.85f,-.62f,.48f,.75f,.16f,COLORS[(n+k+6)%5]);}
            case DOCK->{block(p,0,0,0,4.0f,.25f,2.8f,mat);for(int j=-1;j<=1;j++){pillar(p,j*1.35f,1.5f,-1.06f,mat);block(p,j*1.35f,1.45f,-1.06f,.32f,.13f,.25f,glow);}block(p,0,.96f,-1.05f,3.9f,.10f,.13f,trim);block(p,.8f,.22f,.4f,.75f,.65f,.75f,trim);}
            case TAVERN->{building(p,3.5f,2.3f,2.6f,mat,trim,glow,n);roof(p,3.6f,2.48f,2.6f,trim);block(p,1.3f,1.6f,-1.5f,.63f,.35f,.12f,glow);}
            case SHIP->ship(p,mat,trim,glow,n);
            case ISLAND->{hill(p,mat,2.2f,4.2f);Shape q=(x,y,z,w,a,d,c)->p.b(x+.6f,y+2.2f,z,w,a,d,c);palm(q,trim,LEAF,n);}
            case FORT->{for(int k:new int[]{-1,1}){block(p,k*1.4f,0,0,.95f,4.1f,1.5f,mat);block(p,k*1.4f,4.1f,0,1.15f,.27f,1.7f,trim);}block(p,0,0,0,2.9f,2.6f,1.25f,mat);block(p,0,0,-.68f,.85f,1.65f,.12f,INK);for(int j=-2;j<=2;j++)block(p,j*.45f,2.6f,0,.25f,.37f,1.25f,trim);}
            case CAVE->{arch(p,4.25f,3.2f,mat,trim);block(p,0,0,.72f,3.5f,3.06f,.12f,INK);for(int j=-2;j<=2;j++){float ht=.6f+(n+j+5)%3*.3f;block(p,j*.64f,3.15f-ht,0,.22f,ht,.45f,trim);}block(p,0,.12f,-.35f,1.25f,.46f,.78f,glow);}
            case TREASURE->{block(p,0,0,0,2.5f,1.05f,1.7f,mat);block(p,0,1.05f,0,2.6f,.22f,1.8f,GOLD);for(int k:new int[]{-1,1})block(p,k*.76f,0,-.87f,.16f,1.05f,.08f,GOLD);block(p,0,.48f,-.92f,.30f,.27f,.12f,glow);for(int j=-1;j<=1;j++)ball(p,j*.65f,1.45f,0,.26f,glow);}
            case LAGOON->{hill(p,mat,2.8f,4.2f);block(p,-.5f,.25f,-1.6f,.7f,2.52f,.14f,0xff7ed6d5);block(p,-.5f,.1f,-1.92f,2.2f,.09f,1.0f,glow);Shape q=(x,y,z,w,a,d,c)->p.b(x+.55f,y+2.8f,z,w,a,d,c);palm(q,trim,LEAF,n);}
            case BEACH->{plinth(p,4,mat);block(p,0,.24f,0,3.1f,.08f,1.1f,0xff65b9cf);block(p,0,.32f,-.5f,3.1f,.06f,.17f,WHITE);pillar(p,1.15f,2.4f,0,trim);block(p,1.15f,2.4f,0,2.1f,.15f,1.35f,glow);block(p,1.15f,2.55f,0,1.55f,.18f,1.05f,trim);}
            case PALM->palm(p,mat,LEAF,n);
            case HUT->{building(p,3.2f,2.1f,2.2f,mat,trim,glow,n);roof(p,3.2f,2.28f,2.2f,trim);block(p,0,.2f,-1.21f,2.3f,.13f,.7f,glow);}
            case SURF->{plinth(p,3.5f,0xff62b4c8);for(int j=-1;j<=1;j++){block(p,j*.85f,.22f,0,.36f,2.3f+(j+1)*.17f,.18f,COLORS[(j+n+6)%5]);block(p,j*.85f,.90f,-.11f,.36f,.14f,.08f,WHITE);block(p,j*.85f,2.45f+(j+1)*.17f,0,.24f,.24f,.18f,glow);}}
            case LAB->{machine(p,mat,trim,glow,n);for(int k:new int[]{-1,1}){block(p,k*1.32f,0,0,.46f,3.1f,.9f,mat);block(p,k*1.32f,.5f,-.5f,.18f,2.2f,.12f,glow);}}
            case REEF->{for(int j=-1;j<=1;j++){float y=1.4f+(j+1)*.52f;block(p,j*1.05f,0,0,.33f,y,.33f,mat);ball(p,j*1.05f,y,0,.55f,COLORS[(j+n+6)%5]);block(p,j*1.05f-.42f,.75f,0,.84f,.21f,.21f,trim);}}
            case WATERFALL->{hill(p,mat,4.8f,4.6f);block(p,0,.15f,-1.85f,.82f,4.52f,.14f,glow);block(p,0,.4f,-1.94f,.20f,3.65f,.08f,0xffeffafb);block(p,0,.07f,-2.15f,3.1f,.08f,1.35f,0xff66b6cb);}
            case FLOWERS->{for(int j=-1;j<=1;j++){pillar(p,j*.94f,1.8f+(j+1)*.24f,0,LEAF);ball(p,j*.94f,1.80f+(j+1)*.24f,0,.50f,COLORS[(n+j+6)%5]);ball(p,j*.94f,1.80f+(j+1)*.24f,-.44f,.22f,glow);}plinth(p,3.7f,mat);}
            case GATE,TORII->{arch(p,3.8f,3.3f,mat,trim);block(p,0,3.66f,0,4.15f,.17f,1.25f,trim);for(int k:new int[]{-1,1}){ball(p,k*1.42f,2.95f,-.6f,.25f,glow);block(p,k*1.42f,0,0,.75f,.27f,1.15f,trim);}}
            case TRAM->{rails(p,mat,trim);block(p,0,.22f,0,1.72f,1.66f,3.25f,mat);block(p,0,1.88f,0,1.84f,.21f,3.4f,trim);for(int j=-1;j<=1;j++){block(p,-.89f,.93f,j*.85f,.06f,.5f,.53f,glow);block(p,.89f,.93f,j*.85f,.06f,.50f,.53f,glow);}block(p,0,1.0f,-1.65f,1.15f,.48f,.08f,glow);}
            case ROBOT->{plinth(p,3,trim);ball(p,0,1.30f,0,1.08f,WHITE);ball(p,0,2.69f,0,.64f,WHITE);ball(p,-1.04f,1.2f,0,.45f,WHITE);ball(p,1.04f,1.2f,0,.45f,WHITE);block(p,0,2.73f,-.59f,.75f,.07f,.08f,INK);for(int k:new int[]{-1,1})block(p,k*.35f,.18f,0,.55f,.75f,.55f,WHITE);}
            case REACTOR->{plinth(p,3.4f,mat);ball(p,0,1.82f,0,1.25f,trim);ball(p,0,1.82f,-.88f,.68f,glow);ball(p,0,1.82f,-1.35f,.27f,WHITE);for(int k:new int[]{-1,1})pillar(p,k*1.33f,3.36f,0,mat);}
            case PLATFORM->{block(p,0,0,0,4.4f,.45f,3.2f,mat);for(int j=-1;j<=1;j++)block(p,j*1.25f,.45f,0,.12f,.04f,2.8f,glow);for(int k:new int[]{-1,1}){pillar(p,k*1.8f,3.1f,.85f,trim);block(p,k*1.8f,3.1f,.85f,.52f,.20f,.5f,glow);}block(p,0,2.7f,1.1f,3.7f,.16f,.4f,trim);}
            case PORTAL->{arch(p,3.45f,3.4f,trim,glow);block(p,0,.10f,.18f,2.6f,3.1f,.15f,glow);block(p,0,.27f,.06f,1.92f,2.76f,.08f,INK);for(int j=-1;j<=1;j++)block(p,j*.8f,3.42f,-.6f,.25f,.13f,.10f,WHITE);}
            case POWER->{for(int k:new int[]{-1,1}){block(p,k*1f,0,0,.65f,3.5f,.65f,mat);block(p,k*1f,.3f,-.38f,.2f,2.65f,.10f,glow);ball(p,k*1f,3.64f,0,.37f,glow);}block(p,0,2.8f,0,2.0f,.22f,.35f,trim);}
            case HOUSE->{building(p,3.1f,2.2f,2.4f,mat,trim,glow,n);roof(p,3.1f,2.38f,2.4f,trim);block(p,0,0,-1.23f,.52f,1.0f,.1f,trim);}
            case BALLOONS->{building(p,1.9f,1.3f,1.5f,mat,trim,glow,n);roof(p,1.9f,1.48f,1.5f,trim);balloons(p,n,3.45f);}
            case CLOUD->{block(p,0,0,0,3.8f,.35f,2.5f,WHITE);block(p,-.6f,.35f,0,2.7f,.65f,2.0f,WHITE);block(p,.7f,.35f,.3f,1.9f,.4f,1.6f,glow);ball(p,-.8f,.85f,0,.6f,WHITE);}
            case MOUNTAIN->{hill(p,mat,5.7f+(n%2)*.7f,4.6f);for(int j=0;j<2;j++)block(p,-.45f,4.8f+j*.45f,0,1.1f-j*.3f,.45f,.9f-j*.2f,glow);}
            case CAMP->{tree(p,trim,LEAF,1.25f);block(p,1.25f,0,.55f,1.5f,.92f,1.6f,mat);block(p,1.25f,.92f,.55f,1.12f,.37f,1.6f,trim);block(p,1.25f,0,-.32f,.48f,.72f,.10f,INK);}
            case ALLEY->{building(p,3.6f,3.6f,2.2f,mat,trim,glow,n);block(p,0,1.75f,-1.2f,2.7f,.25f,.2f,trim);for(int j=-1;j<=1;j++)block(p,j*.9f,.59f,-1.24f,.38f,.32f,.10f,glow);}
            case WAREHOUSE->{building(p,4.1f,3.2f,2.7f,mat,trim,glow,n);block(p,0,.12f,-1.39f,2.6f,2.1f,.12f,INK);for(int j=0;j<4;j++)block(p,0,.3f+j*.44f,-1.47f,2.5f,.09f,.06f,trim);}
            case TRANSIT->{car(p,trim,mat,n);block(p,0,1.37f,.18f,.8f,.15f,.58f,glow);}
            case VAULT->{arch(p,3.5f,3.2f,mat,trim);ball(p,0,1.75f,-.24f,1.15f,mat);ball(p,0,1.75f,-1.1f,.49f,trim);block(p,0,1.65f,-1.53f,.63f,.22f,.16f,glow);}
            case ROOFTOP->{building(p,3.5f,4.2f,2.5f,mat,trim,glow,n);for(int k:new int[]{-1,1}){block(p,k*.95f,4.55f,0,.45f,1.4f,.45f,trim);block(p,k*.95f,5.95f,0,.63f,.14f,.63f,glow);}}
            case CHIMI->{
                // Preserve the original brown counter, red canopy and warm
                // snack display that the player liked, with a richer stall.
                block(p,0,0,0,2.55f,.94f,1.70f,0xff885743);
                block(p,0,.94f,0,2.68f,.14f,1.80f,0xffe3b786);
                for(int k:new int[]{-1,1}){pillar(p,k*1.04f,2.9f,.57f,0xff535663);pillar(p,k*1.04f,2.9f,-.57f,0xff535663);}
                block(p,0,2.90f,0,2.8f,.18f,1.84f,0xffa32d42);
                block(p,0,3.08f,0,2.15f,.15f,1.3f,0xffe3b786);
                for(int j=-1;j<=1;j++){block(p,j*.66f,1.08f,-.39f,.39f,.27f,.55f,0xffe0ae66);block(p,j*.66f,1.09f,-.47f,.19f,.13f,.18f,0xffa17c50);}
                block(p,0,.43f,-.9f,1.7f,.22f,.08f,0xffe3b786);
            }
            case MERC->{
                final int red=0xffad3044,dark=0xff292631;
                plinth(p,2.5f,dark);
                for(int k:new int[]{-1,1}){block(p,k*.32f,.22f,0,.46f,.98f,.46f,red);block(p,k*.32f,.22f,-.12f,.50f,.25f,.65f,dark);block(p,k*.64f,1.2f,0,.35f,1.1f,.38f,red);block(p,k*.64f,1.2f,-.05f,.40f,.24f,.40f,dark);}
                block(p,0,1.17f,0,1.24f,.91f,.56f,red);block(p,-.43f,1.30f,-.29f,.28f,.58f,.08f,dark);block(p,.43f,1.30f,-.29f,.28f,.58f,.08f,dark);
                block(p,0,1.13f,-.02f,1.30f,.18f,.62f,dark);block(p,0,1.19f,-.37f,.25f,.23f,.08f,0xffd4b77a);
                block(p,0,2.08f,0,.70f,.70f,.62f,red);block(p,-.19f,2.38f,-.33f,.26f,.28f,.08f,dark);block(p,.19f,2.38f,-.33f,.26f,.28f,.08f,dark);
                block(p,-.19f,2.49f,-.38f,.16f,.07f,.07f,WHITE);block(p,.19f,2.49f,-.38f,.16f,.07f,.07f,WHITE);
            }
            case MARKET->{for(int k:new int[]{-1,1}){pillar(p,k*1.38f,2.65f,-.65f,mat);pillar(p,k*1.38f,2.65f,.65f,mat);}block(p,0,2.65f,0,3.15f,.28f,1.8f,trim);block(p,0,.2f,0,2.8f,.95f,1.2f,mat);for(int j=-1;j<=1;j++)ball(p,j*.83f,1.45f,0,.32f,glow);}
        }
    }
    // Two context-specific secondary motifs per chapter prevent the route
    // from alternating the same pair every few seconds.
    private static Kind secondary(RideScenery film,int chapter,int pick){
        Kind[][] pair=switch(film){
            case DISNEY_CARS->new Kind[][]{{Kind.FLAG,Kind.MESA},{Kind.DINER,Kind.CAR},{Kind.GAS,Kind.TRACK},{Kind.CAR,Kind.FLAG},{Kind.GAS,Kind.HIGHRISE},{Kind.TRACK,Kind.STADIUM}};
            case DISNEY_TOYSTORY->new Kind[][]{{Kind.TOYBOX,Kind.PLAYSET},{Kind.BLOCKS,Kind.TOYBOX},{Kind.ROCKET,Kind.TRANSIT},{Kind.ALIEN,Kind.SPACE},{Kind.TRAIN,Kind.BLOCKS},{Kind.BED,Kind.TOYBOX}};
            case DISNEY_PIRATES->new Kind[][]{{Kind.TREASURE,Kind.FORT},{Kind.TAVERN,Kind.FORT},{Kind.LAGOON,Kind.DOCK},{Kind.FORT,Kind.ISLAND},{Kind.SHIP,Kind.DOCK},{Kind.PALM,Kind.TREASURE}};
            case DISNEY_STITCH->new Kind[][]{{Kind.PALM,Kind.HUT},{Kind.FLOWERS,Kind.DINER},{Kind.ALIEN,Kind.PORTAL},{Kind.LAGOON,Kind.WATERFALL},{Kind.HUT,Kind.FLOWERS},{Kind.PALM,Kind.SURF}};
            case DISNEY_BIGHERO->new Kind[][]{{Kind.BRIDGE,Kind.GATE},{Kind.HOUSE,Kind.FLOWERS},{Kind.REACTOR,Kind.POWER},{Kind.CITY,Kind.HIGHRISE},{Kind.BRIDGE,Kind.LAB},{Kind.TORII,Kind.LAB}};
            case DISNEY_AVENGERS->new Kind[][]{{Kind.TRAM,Kind.HIGHRISE},{Kind.VAULT,Kind.POWER},{Kind.LAB,Kind.PLATFORM},{Kind.MOUNTAIN,Kind.WATERFALL},{Kind.PORTAL,Kind.ROCKET},{Kind.POWER,Kind.BRIDGE}};
            case DISNEY_UP->new Kind[][]{{Kind.CAMP,Kind.FLOWERS},{Kind.HOUSE,Kind.CLOUD},{Kind.BALLOONS,Kind.CAMP},{Kind.PALM,Kind.WATERFALL},{Kind.LAGOON,Kind.CAMP},{Kind.BALLOONS,Kind.FLOWERS}};
            case DEADPOOL->new Kind[][]{{Kind.CHIMI,Kind.MARKET},{Kind.TRANSIT,Kind.MERC},{Kind.MARKET,Kind.VAULT},{Kind.WAREHOUSE,Kind.MERC},{Kind.TRANSIT,Kind.POWER},{Kind.ROOFTOP,Kind.WAREHOUSE}};
            default->throw new IllegalArgumentException("Not a film route");
        };
        return pair[chapter][pick&1];
    }
    private static List<Box> build(Key k){
        Scene s=chapterScene(k.theme(),k.chapter());var boxes=new ArrayList<Box>();
        Shape sink=(x,y,z,w,h,d,c)->boxes.add(new Box(x,y,z,w,h,d,c));
        int n=k.variant();float side=k.side(),x=side*(k.extreme()?6.3f:4.95f);
        // Landmark and companion switch sides at alternating stations, then
        // vary scale and offset by position. No identical mirrored pairs.
        int slot=Math.floorMod(n+(side>0?2:0),4);boolean main=(slot==0||slot==2);
        Kind type=switch(slot){case 0->s.landmark();case 1->s.companion();case 2->secondary(k.theme(),k.chapter(),0);default->secondary(k.theme(),k.chapter(),1);};
        Shape near=(xx,y,z,w,h,d,c)->sink.b(x+xx*(main?1f:.84f),-1.64f+y*(main?1.12f:.90f),z,w*(main?1f:.84f),h*(main?1.12f:.90f),d,c);
        sceneObject(near,type,s,n);
        // Different second layer: distant structures rather than another copy
        // of the foreground landmark. Detailed mode extends this depth layer.
        if(k.extreme()||n%3==1){
            Kind background=main?s.companion():s.landmark();
            float xx=side*(k.extreme()?10.6f:8.8f);
            Shape far=(a,b,c,w,h,d,col)->sink.b(xx+a*.72f,-1.64f+b*.82f,c+4.1f,w*.72f,h*.82f,d*.8f,shade(col,.75f));
            sceneObject(far,background,s,(n+2)%4);
        }
        return List.copyOf(boxes);
    }
    private static List<Box> station(RideScenery theme,long n,long duration,int side,boolean extreme){
        return CACHE.computeIfAbsent(new Key(theme,stationChapter(n,duration),Math.floorMod((int)n,4),side,extreme),RideFilmRoute::build);
    }
    static void draw3D(RideScenery theme,RideScenery3D.Boxes p,long time,long duration,boolean extreme,double pulse){
        if(theme==RideScenery.DISNEY_AVENGERS){RideAvengersCity.draw3D(p,time,duration,true,pulse);return;}
        if(theme==RideScenery.DISNEY_BIGHERO){RideBigHeroRoute.draw3D(p,time,duration,true,pulse);return;}
        if(theme==RideScenery.DISNEY_PIRATES){PiratesRideRoute.draw3D(p,time,duration,true,pulse);return;}
        if(theme==RideScenery.DEADPOOL){RideDeadpoolRoute.draw3D(p,time,duration,true,pulse);return;}
        if(theme==RideScenery.DISNEY_CARS){RideCarsRoute.draw3D(p,time,duration,true,pulse);return;}
        if(theme==RideScenery.DISNEY_STITCH){RideStitchRoute.draw3D(p,time,duration,true,pulse);return;}
        if(theme==RideScenery.DISNEY_TANGLED){RideTangledRoute.draw3D(p,time,duration,true,pulse);return;}
        if(theme==RideScenery.DISNEY_TOYSTORY){ToyStoryRideRoute.draw3D(p,time,duration,true,pulse);return;}
        int sky=sceneColor(theme,time,duration,0),floor=sceneColor(theme,time,duration,1),horizon=sceneColor(theme,time,duration,2);
        float width=extreme?14:12,ceiling=extreme?15:12;
        p.floor(-width,-1.84f,-4f,width*2,.14f,51f,floor);
        p.add(-width-.08f,-1.72f,-4f,.08f,ceiling,51f,sky);p.add(width,-1.72f,-4f,.08f,ceiling,51f,sky);
        p.add(-width,-1.72f,47f,width*2,ceiling,.08f,horizon);p.add(-width,-1.72f,-4.1f,width*2,ceiling,.08f,sky);
        p.add(-width,ceiling-1.72f,-4f,width*2,.08f,51f,sky);
        for(int side:new int[]{-1,1}){float x=side<0?-width:1.75f;p.floor(x,-1.70f,-4f,width-1.75f,.04f,51f,shade(floor,.88f));}
        long first=(long)Math.floor((track(time)-4)/SPACE);
        // A maximum of five stations (ten near + optional far landmarks).
        for(long n=Math.max(0,first);n<=first+5;n++){float z=stationZ(n,time);if(z< -4f||z>46f)continue;
            for(int side:new int[]{-1,1})for(Box b:station(theme,n,duration,side,extreme))if(b.z()+z<47f)p.add(b.x(),b.y(),b.z()+z,b.w(),b.h(),b.d(),b.c());
        }
    }
    private static Kind upFlatKind(long n,long duration,int side){
        int chapter=stationChapter(n,duration);
        Kind[][] pairs={{Kind.HOUSE,Kind.CAMP},{Kind.BALLOONS,Kind.CLOUD},{Kind.BALLOONS,Kind.FLOWERS},{Kind.MOUNTAIN,Kind.CAMP},{Kind.WATERFALL,Kind.PALM},{Kind.CAMP,Kind.HOUSE}};
        boolean primary=(side<0)==((n&1)==0);Kind type=pairs[chapter][primary?0:1];
        // The iconic flying house is a single landmark, not two identical houses
        // mirrored on both sides or repeated in every visible row. 4*SPACE
        // exceeds the visible -1..46 station interval (including model depth).
        if(type==Kind.BALLOONS&&Math.floorMod(n,4)!=0)type=Kind.MOUNTAIN;
        return type;
    }
    static String upFlatKindName(long n,long duration,int side){return upFlatKind(n,duration,side).name();}
    private static List<Box> upFlatStation(long n,long duration,int side){
        int chapter=stationChapter(n,duration),variant=Math.floorMod((int)n,4);
        Scene scene=chapterScene(RideScenery.DISNEY_UP,chapter);boolean primary=(side<0)==((n&1)==0);Kind type=upFlatKind(n,duration,side);
        var out=new ArrayList<Box>();
        float x=side*5.05f,scale=primary?1f:.88f;
        Shape p=(a,b,c,w,h,d,col)->out.add(new Box(x+a*scale,-1.64f+b*scale,c+(side>0?2.1f:0),w*scale,h*scale,d,col));
        sceneObject(p,type,scene,Math.floorMod(variant+(side>0?1:0),4));
        return List.copyOf(out);
    }
    static void draw2D(RideScenery theme,RideScenery.Paint target,int w,int h,long time,long duration,double pulse){
        if(theme==RideScenery.DISNEY_CARS){RideCarsRoute.draw2D(target,w,h,time,duration,pulse);return;}
        if(theme==RideScenery.DISNEY_AVENGERS){RideAvengersCity.draw2D(target,w,h,time,duration,pulse);return;}
        if(theme==RideScenery.DISNEY_BIGHERO){RideBigHeroRoute.draw2D(target,w,h,time,duration,pulse);return;}
        if(theme==RideScenery.DISNEY_PIRATES){PiratesRideRoute.draw2D(target,w,h,time,duration,pulse);return;}
        if(theme==RideScenery.DEADPOOL){RideDeadpoolRoute.draw2D(target,w,h,time,duration,pulse);return;}
        if(theme==RideScenery.DISNEY_STITCH){RideStitchRoute.draw2D(target,w,h,time,duration,pulse);return;}
        if(theme==RideScenery.DISNEY_TANGLED){RideTangledRoute.draw2D(target,w,h,time,duration,pulse);return;}
        if(theme==RideScenery.DISNEY_TOYSTORY){ToyStoryRideRoute.draw2D(target,w,h,time,duration,pulse);return;}
        if(w<12||h<12)return;
        RideScenery.Paint p=(x,y,bw,bh,c)->{int x0=Math.max(0,x),y0=Math.max(0,y),x1=Math.min(w,x+bw),y1=Math.min(h,y+bh);if(x1>x0&&y1>y0)target.rect(x0,y0,x1-x0,y1-y0,c);};
        int cx=w/2,hy=h*35/100;float unit=Math.min(w*.056f,h*.10f);int sky=sceneColor(theme,time,duration,0),floor=sceneColor(theme,time,duration,1),horizon=sceneColor(theme,time,duration,2);
        for(int i=0;i<18;i++){int y=i*hy/18,y2=(i+1)*hy/18;p.rect(0,y,w,y2-y,blend(sky,horizon,i/17.0));}
        p.rect(0,hy,w,h-hy,floor);
        long first=(long)Math.floor((track(time)-4)/SPACE);
        for(long n=first+5;n>=Math.max(0,first);n--){float z=stationZ(n,time);if(z< -1f||z>46f)continue;
            for(int side:new int[]{-1,1})for(Box b:theme==RideScenery.DISNEY_UP?upFlatStation(n,duration,side):station(theme,n,duration,side,false)){
                float zz=z+b.z(),depth=Math.max(.0f,zz+1f),k=2.7f/(2.7f+depth),scale=unit*(.65f+2.15f*k)*k;
                float x=cx+b.x()*scale,y=hy+(h*.43f)*k-(b.y()+1.64f+b.h())*scale;
                p.rect(Math.round(x),Math.round(y),Math.max(1,Math.round(b.w()*scale)),Math.max(1,Math.round(b.h()*scale)),b.c());
            }
        }
        // Subtle far-edge pulse is not a full-screen flash.
        int glow=chapterScene(theme,chapter(time,duration)).glow();
        int s=Math.max(1,(int)(h*.004f*(1+pulse)));for(int i=0;i<15;i++){double f=Math.floorMod(time+i*397L,2100L)/2100.0;int x=cx+(i%2==0?-1:1)*(int)(w*(.30+.17*f)),y=hy+(int)(h*.29*f*f);p.rect(x,y,s,s,shade(glow,.75f));}
    }
}
