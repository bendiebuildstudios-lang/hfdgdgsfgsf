package uk.bendiebuildstudios.partygames;

import java.util.*;

/** Three independent classic rides, built as close roadside dioramas. All scenery is
 *  render-only, grounded outside the hit lanes; no world blocks or timing are changed. */
final class RideClassicRoutes {
    private RideClassicRoutes(){}
    private static final float FLOOR=-1.64f,SPACE=8.7f,SPEED=.0064f;
    private static final int[] NEON={0xff4be3ed,0xffe760c6,0xffa497ff,0xffffc55d,0xff6bf0a6};
    private static final int WHITE=0xfff1e6d4,IRON=0xff4b4658,GLASS=0xff829fb6,WOOD=0xff815e53,
        STONE=0xff6a677e,DARK=0xff303044,ROOF=0xff424153,AMBER=0xffffd181;
    private record Box(float x,float y,float z,float w,float h,float d,int c){}
    private record Key(RideScenery theme,int variant,int side){}
    private static final Map<Key,List<Box>> CACHE=new HashMap<>();
    private record RetroKey(int variant,int side,boolean extreme){}
    private static final Map<RetroKey,List<Box>> RETRO_INWARD_CACHE=new HashMap<>();
    static boolean supports(RideScenery theme){return theme==RideScenery.SUNSET||theme==RideScenery.RETRO||theme==RideScenery.HAUNTED;}
    private static int shade(int c,float q){return c&0xff000000|Math.min(255,(int)(((c>>>16)&255)*q))<<16|Math.min(255,(int)(((c>>>8)&255)*q))<<8|Math.min(255,(int)((c&255)*q));}
    private static int blend(int a,int b,float t){return 0xff000000|((int)(((a>>>16)&255)*(1-t)+((b>>>16)&255)*t)<<16)|((int)(((a>>>8)&255)*(1-t)+((b>>>8)&255)*t)<<8)|(int)((a&255)*(1-t)+(b&255)*t);}
    // centered / ground-relative boxes
    private static void b(List<Box> p,float x,float y,float z,float w,float h,float d,int c){p.add(new Box(x-w/2,FLOOR+y,z-d/2,w,h,d,c));}
    private static void orb(List<Box> p,float x,float y,float z,float r,int color){
        for(int i=-2;i<=2;i++){float width=2*r*(float)Math.sqrt(1-i*i/8f);b(p,x,y+i*r*.34f,z,width,r*.36f,width,shade(color,.88f+i*.05f));}
    }
    private static void lamp(List<Box> p,float x,float z,int c,boolean old){
        b(p,x,0,z,.10f,old?2.45f:2.70f,.10f,IRON);
        if(old){b(p,x,2.38f,z,.35f,.11f,.35f,DARK);b(p,x,2.49f,z,.27f,.38f,.27f,c);for(int i:new int[]{-1,1})for(int j:new int[]{-1,1})b(p,x+i*.14f,2.48f,z+j*.14f,.045f,.40f,.045f,DARK);b(p,x,2.86f,z,.39f,.09f,.39f,DARK);b(p,x,2.95f,z,.25f,.09f,.25f,IRON);b(p,x,3.04f,z,.09f,.13f,.09f,IRON);}
        else{b(p,x,2.66f,z,.57f,.12f,.18f,IRON);b(p,x,2.61f,z,.38f,.09f,.21f,c);}
    }
    private static void tinyWindows(List<Box> p,float x,float y,float z,float w,int rows,int c){
        for(int r=0;r<rows;r++)for(int i=-1;i<=1;i++)b(p,x+i*w*.25f,y+r*.58f,z,w*.15f,.30f,.07f,c);
    }
    private static void sunset(List<Box> p,int v,int side,float x){
        switch(v%8){
            case 0->{ // Townhouse with bay windows and roofline
                float h=2.75f;
                b(p,x,0,0,1.48f,h,2.20f,0xffa06b70);b(p,x,h,0,1.58f,.13f,2.29f,0xff5e4256);
                b(p,x,h+.13f,0,1.12f,.27f,1.72f,0xff6b485b);b(p,x,.04f,-1.13f,1.51f,.13f,.10f,WHITE);
                tinyWindows(p,x,.75f,-1.14f,1.42f,3,0xffe8b286);
                b(p,x,.12f,-1.19f,.43f,.65f,.09f,0xff664856);
                for(int j=-1;j<=1;j++)b(p,x-side*.76f,1.15f,j*.55f,.09f,.38f,.36f,0xffe8b286);
            }
            case 1->{ // Roadside burger/diner with vivid canopy and glass door
                b(p,x,0,0,1.51f,1.65f,2.45f,0xffb97870);b(p,x,1.65f,0,1.65f,.16f,2.55f,0xff6a5260);
                b(p,x,.18f,-1.26f,1.20f,.75f,.10f,0xff73a9b0);b(p,x,.95f,-1.36f,1.66f,.16f,.27f,0xffe65b60);
                for(int i=-1;i<=1;i++)b(p,x+i*.43f,.24f,-1.39f,.08f,.68f,.06f,WHITE);
                b(p,x,1.81f,-.4f,1.20f,.41f,.16f,0xffcb5260);b(p,x,1.92f,-.50f,.92f,.12f,.10f,AMBER);
                b(p,x,-.03f,1.52f,.68f,.33f,.50f,WOOD);lamp(p,side*2.48f,1.9f,AMBER,false);
            }
            case 2->{ // Classic parked car and tail-lights, close to the rail-side sidewalk
                b(p,x,.22f,0,1.23f,.36f,2.05f,0xffc34e62);b(p,x,.57f,.10f,.97f,.46f,1.13f,0xff7598ac);
                b(p,x,1.03f,.10f,1.04f,.09f,1.16f,0xffd2616d);b(p,x,.62f,-.49f,.81f,.31f,.055f,0xffbad0d5);
                for(int k:new int[]{-1,1})for(int j:new int[]{-1,1})b(p,x+k*.58f,.015f,j*.65f,.18f,.35f,.34f,0xff333344);
                for(int k:new int[]{-1,1}){b(p,x+k*.37f,.28f,-1.07f,.22f,.12f,.07f,AMBER);b(p,x+k*.37f,.28f,1.07f,.22f,.10f,.07f,0xffe04b55);}
                b(p,x,.20f,-1.13f,1.18f,.075f,.12f,METAL());lamp(p,x,1.95f,AMBER,false);
            }
            case 3->{ // Gas forecourt with canopy, pumps and tall sign
                b(p,x,0,0,1.58f,.13f,2.60f,0xffa18a89);
                for(int z:new int[]{-1,1}){b(p,x,.13f,z*.74f,.13f,1.89f,.14f,WHITE);b(p,x,.13f,z*.27f,.50f,.84f,.38f,0xffc8686a);b(p,x,.56f,z*.27f-.24f,.24f,.20f,.07f,0xff9ad5d6);}
                b(p,x,2.02f,0,1.65f,.20f,2.60f,WHITE);b(p,x,2.22f,0,1.66f,.13f,2.61f,0xffc84e5e);
                b(p,x,1.94f,0,1.31f,.06f,2.25f,AMBER);
                b(p,side*2.51f,0,-1.80f,.11f,2.59f,.12f,IRON);b(p,side*2.51f,2.46f,-1.8f,.53f,.28f,.16f,0xffc84e5e);
            }
            case 4->{ // Sunset palms, curb planter and road guardrail
                b(p,x,.02f,0,1.50f,.16f,1.30f,0xff8a7a82);b(p,x,.18f,0,1.33f,.10f,1.18f,0xff9e7c70);
                b(p,x,.28f,0,.21f,2.28f,.21f,0xff996d58);
                for(int k:new int[]{-1,1}){b(p,x+k*.36f,2.52f,0,.66f,.15f,.24f,0xff527d74);b(p,x,2.49f,k*.39f,.23f,.15f,.79f,0xff6d9581);}
                orb(p,x,2.71f,0,.31f,0xff6a9e82);
                for(int k=-1;k<=1;k++)b(p,side*2.32f,.06f,k*.60f,.09f,.52f,.10f,IRON);
                b(p,side*2.32f,.51f,0,.12f,.105f,1.60f,METAL());b(p,side*2.32f,.24f,0,.10f,.08f,1.60f,IRON);
            }
            case 5->{ // Modern office with stepped rooftop and different warm-lit windows
                b(p,x,0,0,1.48f,3.48f,2.44f,0xff725b72);
                b(p,x,3.48f,0,1.28f,.26f,2.08f,0xff695060);b(p,x,3.74f,.18f,.70f,.32f,1.32f,0xff8c6775);
                b(p,x,4.06f,.18f,.065f,.55f,.065f,IRON);
                tinyWindows(p,x,.61f,-1.25f,1.45f,5,0xfff4b981);
                for(int j=-1;j<=1;j++)for(int k=0;k<3;k++)b(p,x-side*.76f,.56f+k*.91f,j*.72f,.08f,.48f,.29f,0xffb38e89);
            }
            case 6->{ // Motel sign, entry porch, framed window
                b(p,x,0,.50f,1.50f,2.15f,1.67f,0xffba8c83);b(p,x,2.15f,.50f,1.62f,.12f,1.82f,0xff755260);
                b(p,x,.34f,-.37f,.80f,.66f,.08f,0xff8ab4bc);b(p,x,1.02f,-.54f,1.58f,.13f,.34f,0xffce6572);
                b(p,x,0,-1.38f,.13f,2.74f,.14f,IRON);b(p,x,2.17f,-1.38f,1.45f,.62f,.18f,0xffa7446e);
                b(p,x,2.43f,-1.50f,1.22f,.10f,.07f,AMBER);b(p,x,2.23f,-1.50f,.95f,.07f,.08f,0xffffae9d);
            }
            default->{ // Roadside billboard, barrier rails and planter
                b(p,x,0,0,1.20f,.20f,1.65f,0xffac9891);
                for(int k:new int[]{-1,1})b(p,x+k*.43f,.20f,0,.12f,2.47f,.15f,IRON);
                b(p,x,1.75f,0,1.61f,.85f,.18f,0xff87536b);
                b(p,x,1.88f,-.12f,1.34f,.17f,.08f,GOLDEN());b(p,x,2.19f,-.12f,.87f,.14f,.08f,WHITE);
                lamp(p,side*2.49f,1.40f,AMBER,false);
            }
        }
    }
    private static int METAL(){return 0xffa8a5b3;}private static int GOLDEN(){return 0xffffbf6c;}
    private static void cabinet(List<Box> p,float x,float z,int neon,int pattern){
        b(p,x,0,z,1.05f,1.97f,.78f,0xff4a356c);b(p,x,.12f,z-.43f,.83f,.73f,.12f,DARK);
        b(p,x,.87f,z-.50f,1.16f,.17f,.31f,neon);b(p,x,1.10f,z-.46f,.91f,.59f,.12f,INK());
        b(p,x,1.17f,z-.54f,.76f,.44f,.05f,0xff1e324c);
        for(int i=-2;i<=2;i++){float dx=i*.105f,yy=1.24f+((i*i+pattern)%3)*.095f;b(p,x+dx,yy,z-.59f,.072f,.073f,.025f,neon);}
        b(p,x,1.78f,z-.43f,.88f,.17f,.16f,neon);
        b(p,x-.28f,1.04f,z-.62f,.08f,.15f,.08f,0xffd4d3e1);orb(p,x-.28f,1.19f,z-.62f,.07f,0xfff46b96);
        for(int j=0;j<3;j++)b(p,x+.13f+j*.16f,1.04f,z-.61f,.09f,.04f,.10f,NEON[(pattern+j)%NEON.length]);
        b(p,x,2.00f,z,1.13f,.08f,.88f,neon);
    }
    private static int INK(){return 0xff252442;}
    private static void retro(List<Box> p,int v,int side,float x){
        int n=NEON[v%NEON.length];
        switch(v%8){
            case 0->{cabinet(p,x,-.65f,n,v);cabinet(p,x,.65f,NEON[(v+2)%5],v+1);}
            case 1->{ // Giant pixel-alien sculpture
                b(p,x,0,0,1.46f,.16f,1.25f,0xff4d306d);String[] shape={"00100100","01000010","01111110","11011011","11111111","10111101","00100100","01000010"};
                for(int r=0;r<shape.length;r++)for(int c=0;c<8;c++)if(shape[r].charAt(c)=='1')b(p,x+(c-3.5f)*.16f,1.05f+(7-r)*.16f,0,.157f,.16f,.29f,n);
                b(p,x,.16f,0,.13f,.89f,.12f,0xff573d7d);b(p,x,.98f,0,.64f,.09f,.50f,NEON[(v+1)%5]);
            }
            case 2->{ // Pinball table, sloped playing field and backglass
                b(p,x,0,0,1.12f,.13f,1.67f,0xff392c5d);
                for(int k:new int[]{-1,1})for(int j:new int[]{-1,1})b(p,x+k*.43f,.13f,j*.67f,.12f,.58f,.12f,0xffa4a0b4);
                for(int i=0;i<4;i++)b(p,x,.66f+i*.12f,-.69f+i*.46f,1.24f,.35f,.49f,0xff6d427e);
                for(int i=0;i<4;i++){b(p,x,.99f+i*.12f,-.69f+i*.46f,1.04f,.06f,.48f,n);b(p,x+(i%2==0?-.26f:.25f),1.05f+i*.12f,-.69f+i*.46f,.16f,.09f,.16f,NEON[(v+i)%5]);}
                b(p,x,1.33f,1.0f,1.23f,.78f,.23f,0xff3f2e63);b(p,x,1.50f,.85f,1.04f,.43f,.05f,0xffef8ac5);
                b(p,x,2.11f,1.0f,1.30f,.08f,.28f,n);
            }
            case 3->{ // Stacked falling-block sculptures
                int[][] a={{0,0},{1,0},{1,1},{2,1},{0,2},{1,2},{1,3},{2,3},{2,4},{3,4},{1,5},{2,5}};
                b(p,x,0,0,1.61f,.13f,1.25f,0xff48356d);
                for(int i=0;i<a.length;i++){float px=x+(a[i][0]-1.5f)*.32f,y=.15f+a[i][1]*.33f;int color=NEON[(i/4+v)%5];b(p,px,y,0,.31f,.30f,.43f,color);b(p,px,y+.25f,-.23f,.27f,.035f,.05f,WHITE);}
            }
            case 4->{ // Oversized arcade controller and oversized illuminated buttons
                b(p,x,0,0,1.53f,.27f,1.40f,0xff4c315e);b(p,x,.27f,0,1.45f,.14f,1.32f,n);
                b(p,x-.33f,.41f,-.10f,.28f,.15f,.29f,0xff2f2c45);
                b(p,x-.33f,.56f,-.10f,.12f,.66f,.12f,0xffb7b1bf);
                orb(p,x-.33f,1.23f,-.10f,.22f,0xffe64f88);
                for(int i=0;i<4;i++){float px=x+.13f+(i%2)*.29f,z=-.35f+(i/2)*.49f;b(p,px,.41f,z,.24f,.15f,.24f,NEON[(i+v)%5]);b(p,px,.54f,z,.19f,.05f,.20f,WHITE);}
            }
            case 5->{ // CRT and score display
                b(p,x,0,0,1.54f,1.66f,1.30f,0xff46366c);b(p,x,.49f,-.70f,1.36f,.94f,.16f,0xff7763a4);
                b(p,x,.59f,-.80f,1.16f,.74f,.08f,0xff243651);
                for(int i=0;i<7;i++){float dx=(i-3)*.14f;float yy=.66f+(i*7%4)*.12f;b(p,x+dx,yy,-.85f,.10f,.10f,.03f,NEON[(i+v)%5]);}
                b(p,x,1.66f,0,1.60f,.12f,1.37f,n);b(p,x,.25f,-.77f,.87f,.12f,.10f,NEON[(v+2)%5]);
                b(p,x-.41f,.08f,-.76f,.32f,.06f,.09f,0xffdd9ae5);b(p,x+.41f,.08f,-.76f,.32f,.06f,.09f,0xffdd9ae5);
            }
            case 6->{ // Neon arch, tokens and a capsule prize machine
                for(int k:new int[]{-1,1}){b(p,x+k*.59f,0,0,.24f,2.55f,.54f,0xff4f386e);b(p,x+k*.59f,.14f,-.31f,.08f,2.33f,.06f,n);}
                b(p,x,2.55f,0,1.53f,.21f,.60f,n);
                b(p,x,.15f,.04f,.77f,1.01f,.65f,0xff806cb0);b(p,x,1.16f,.04f,.76f,.70f,.65f,0xff729fbb);
                for(int k=0;k<4;k++)orb(p,x+(k%2==0?-.17f:.18f),1.30f+(k/2)*.23f,-.01f,.105f,NEON[(k+v)%5]);
                b(p,x,1.86f,0,.85f,.10f,.70f,n);
            }
            default->{cabinet(p,x,.15f,n,v);b(p,x,.09f,-1.25f,1.20f,.13f,.46f,0xff534378);for(int i=-1;i<=1;i++)b(p,x+i*.35f,.22f,-1.25f,.23f,.18f,.26f,NEON[(i+v+1)%5]);}
        }
    }
    private static void gothicWindow(List<Box> p,float x,float y,float z,float w,float h,int light){
        b(p,x,y,z,w+.13f,h+.12f,.13f,STONE);b(p,x,y+.08f,z-.08f,w,h-.02f,.07f,light);
        b(p,x,y+h,z-.08f,w*.78f,.17f,.09f,STONE);b(p,x,y+h+.17f,z-.08f,w*.46f,.15f,.09f,STONE);b(p,x,y+h+.32f,z-.08f,w*.18f,.13f,.09f,STONE);
        b(p,x,y+.06f,z-.13f,.055f,h-.02f,.05f,ROOF);b(p,x,y+h*.55f,z-.14f,w,.055f,.05f,ROOF);
    }
    private static void haunted(List<Box> p,int v,int side,float x){
        int candle=0xffffbc78,cold=0xff8296af;
        switch(v%8){
            case 0->{ // Gothic manor frontage, pointed stained-glass window
                b(p,x,0,0,1.48f,3.65f,2.25f,0xff555268);
                b(p,x,3.65f,0,1.63f,.14f,2.40f,ROOF);b(p,x,3.79f,0,1.21f,.34f,1.88f,DARK);b(p,x,4.13f,0,.78f,.34f,1.40f,ROOF);b(p,x,4.47f,0,.24f,.39f,.76f,DARK);
                gothicWindow(p,x,1.67f,-1.17f,.76f,.94f,candle);
                b(p,x,.08f,-1.17f,.62f,1.02f,.11f,WOOD);b(p,x,.73f,-1.24f,.11f,.10f,.08f,candle);
                for(int k:new int[]{-1,1})b(p,x+k*.62f,.13f,-1.15f,.12f,3.3f,.19f,STONE);
            }
            case 1->{ // Broken wrought-iron gate and stone pillars
                for(int k:new int[]{-1,1}){b(p,x+k*.60f,0,0,.28f,2.58f,.34f,STONE);b(p,x+k*.60f,2.58f,0,.42f,.16f,.44f,ROOF);b(p,x+k*.60f,2.74f,0,.20f,.31f,.22f,DARK);}
                for(int j=-2;j<=2;j++){b(p,x+j*.20f,.18f,0,.07f,1.76f,.11f,DARK);b(p,x+j*.20f,1.94f,0,.105f,.13f,.12f,ROOF);}
                b(p,x,.22f,0,1.14f,.08f,.11f,DARK);b(p,x,1.35f,0,1.14f,.08f,.11f,DARK);b(p,x,.78f,-.10f,.31f,.24f,.12f,IRON);b(p,x,.83f,-.17f,.08f,.10f,.06f,candle);
                lamp(p,side*2.48f,1.33f,candle,true);
            }
            case 2->{ // Cemetery with headstones, crooked stone markers and low moss
                b(p,x,0,0,1.52f,.12f,2.20f,0xff565e64);
                for(int i=0;i<3;i++){float xx=x+(i%2==0?-.32f:.30f),z=-.67f+i*.65f,hh=.55f+(i%2)*.25f;
                    b(p,xx,.12f,z,.46f,.15f,.36f,0xff6a707b);b(p,xx,.27f,z,.38f,hh,.24f,STONE);b(p,xx,.27f+hh,z,.29f,.14f,.22f,0xff767989);b(p,xx,.33f,z-.14f,.21f,.10f,.05f,DARK);b(p,xx,.46f,z-.145f,.19f,.035f,.045f,DARK);b(p,xx,.53f,z-.145f,.14f,.026f,.045f,DARK);}
                b(p,x,.13f,1.06f,1.48f,.08f,.17f,0xff77866e);b(p,x,.25f,1.02f,.09f,.37f,.10f,candle);
            }
            case 3->{ // Gnarled bare tree, overgrown iron railing
                b(p,x,0,0,.31f,2.61f,.34f,0xff66505b);b(p,x,.91f,0,.45f,.55f,.39f,WOOD);
                for(int k:new int[]{-1,1}){b(p,x+k*.28f,1.54f,0,.56f,.16f,.21f,WOOD);b(p,x+k*.52f,1.69f,0,.19f,.84f,.22f,0xff66505b);b(p,x+k*.57f,2.48f,.14f,.13f,.44f,.19f,WOOD);}
                b(p,x,2.59f,0,.21f,.51f,.20f,WOOD);
                for(int j=-1;j<=1;j++){b(p,side*2.42f,0,j*.52f,.09f,.82f,.09f,DARK);b(p,side*2.42f,.59f,j*.52f,.12f,.07f,.56f,ROOF);}
            }
            case 4->{ // Haunted grandfather clock and portrait in corridor
                b(p,x,0,0,.74f,2.97f,.66f,WOOD);b(p,x,2.89f,0,.93f,.14f,.76f,0xff9a735d);
                b(p,x,1.98f,-.38f,.65f,.67f,.10f,GOLDEN());
                orb(p,x,2.30f,-.44f,.27f,WHITE);b(p,x,2.29f,-.73f,.034f,.16f,.06f,DARK);b(p,x+.08f,2.28f,-.73f,.17f,.034f,.06f,DARK);
                b(p,x,.52f,-.38f,.53f,1.16f,.10f,DARK);b(p,x,1.01f,-.47f,.07f,.62f,.055f,GOLDEN());orb(p,x,.65f,-.46f,.13f,candle);
                b(p,x-side*.64f,1.14f,.78f,.13f,1.44f,1.16f,STONE);b(p,x-side*.72f,1.34f,.78f,.045f,1.05f,.84f,0xff766687);
            }
            case 5->{ // Grand staircase, candles and decorative Gothic spire
                for(int k=0;k<5;k++)b(p,x,k*.27f,-.86f+k*.36f,1.45f,.27f,1.0f,STONE);
                b(p,x,1.36f,.83f,1.42f,.13f,.74f,0xffa8a2a1);
                for(int z=-1;z<=1;z++)b(p,x-side*.63f,.25f+(z+1)*.35f,z*.56f,.09f,.71f,.09f,DARK);
                for(int k:new int[]{-1,1}){b(p,x+k*.33f,1.49f,.78f,.075f,.43f,.075f,WHITE);b(p,x+k*.33f,1.92f,.78f,.09f,.12f,.09f,candle);}
            }
            case 6->{ // Gothic bookshelf and mysterious spectral portrait
                b(p,x,0,0,1.48f,2.65f,.84f,WOOD);
                for(int r=0;r<3;r++){b(p,x,.15f+r*.74f,-.49f,1.43f,.10f,.13f,0xffa17872);for(int k=-2;k<=2;k++)b(p,x+k*.24f,.25f+r*.74f,-.50f,.19f,.48f+(k%2==0?.08f:0),.20f,NEONBOOK((r+k+8)%5));}
                b(p,x,2.65f,0,1.59f,.17f,.96f,DARK);lamp(p,side*2.47f,1.30f,candle,true);
            }
            default->{ // Crypt turret, pointed arch and ghostly window
                b(p,x,0,0,1.32f,3.15f,1.60f,STONE);b(p,x,3.15f,0,1.52f,.13f,1.80f,DARK);
                for(int j=0;j<4;j++){float r=1.1f-j*.25f;b(p,x,3.28f+j*.26f,0,r,.26f,r*.9f,ROOF);}
                gothicWindow(p,x,1.08f,-.83f,.58f,.92f,cold);
                b(p,x,.12f,-.87f,.58f,.68f,.11f,DARK);
                b(p,x,.92f,-.95f,.15f,.10f,.12f,candle);
            }
        }
    }
    private static int NEONBOOK(int i){return new int[]{0xff826477,0xff524e6c,0xff896453,0xff687b79,0xff999071}[i];}
    private static List<Box> station(RideScenery theme,int v,int side){
        return CACHE.computeIfAbsent(new Key(theme,v,side),k->{
            var p=new ArrayList<Box>();float x=side*(2.98f+(v%2)*.10f);
            if(theme==RideScenery.SUNSET)sunset(p,v,side,x);
            else if(theme==RideScenery.RETRO)retro(p,v,side,x);
            else haunted(p,v,side,x);
            return List.copyOf(p);
        });
    }
    private static int[] palette(RideScenery theme){return switch(theme){
        case SUNSET->new int[]{0xff624570,0xffe59c74,0xff774155,0xff99717c,0xfff9b571};
        case RETRO->new int[]{0xff48326f,0xff6855a1,0xff302952,0xff463768,0xff71dce7};
        default->new int[]{0xff37445c,0xff797a94,0xff494859,0xff5d586d,0xffd1d4e0};
    };}
    private static void surround(RideScenery theme,RideScenery3D.Boxes p,long time,boolean extreme){
        int[] pal=palette(theme);float width=theme==RideScenery.SUNSET?(extreme?5.15f:4.78f):(extreme?4.55f:4.18f),ceiling=8.4f;
        p.floor(-width,-1.82f,-3.5f,width*2,.14f,47.5f,pal[2]);
        // Safe inner sky wall, beyond close props but inside the old distant black wall.
        // Four soft height bands provide sky depth without reverting to a black enclosure.
        for(int i=0;i<6;i++){
            float y=-1.68f+i*ceiling/6f;int col=blend(pal[1],pal[0],i/5f);
            p.add(-width-.045f,y,-3.6f,.045f,ceiling/6f,47.6f,col);p.add(width,y,-3.6f,.045f,ceiling/6f,47.6f,col);
            p.add(-width,y,43.98f,width*2,ceiling/6f,.05f,col);
        }
        p.add(-width,ceiling-1.68f,-3.6f,width*2,.05f,47.6f,pal[0]);
        p.add(-width,-1.68f,-3.65f,width*2,ceiling,.05f,pal[0]);
        for(int side:new int[]{-1,1}){
            float a=side<0?-width:1.73f;p.floor(a,-1.66f,-3.5f,width-1.73f,.055f,47.45f,pal[3]);
            if(theme==RideScenery.RETRO)arcadeWall(p,side,width,time);
            p.floor(side<0?-1.94f:1.73f,-1.58f,-3.5f,.21f,.075f,47.4f,theme==RideScenery.SUNSET?0xffd0a6a0:theme==RideScenery.RETRO?0xff7765c6:STONE);
            for(int i=0;i<16;i++){float z=(float)(i*3.05+(-Math.max(0,time)*SPEED)%3.05-3.5f);
                p.floor(side<0?-1.70f:1.59f,-1.574f,z,.10f,.014f,.95f,theme==RideScenery.SUNSET?0xfff5c688:theme==RideScenery.RETRO?NEON[(i/3+(side>0?1:0))%5]:0xff817c96);}
        }
        // Bright, fixed horizon landmarks within the narrow scenic enclosure.
        far(theme,p,width);
    }
    // Shallow arcade fronts advance on the same absolute route clock as
    // the foreground stations, rather than drifting away from the rider.
    static final float WALL_CABINET_SPACING=7.9f;
    static float wallCabinetZ(long station,long time){return (float)(station*WALL_CABINET_SPACING-Math.max(0,time)*SPEED);}
    private static void arcadeWall(RideScenery3D.Boxes p,int side,float width,long time){
        float wall=side<0?-width:width-.14f,inside=side<0?wall+.16f:wall-.045f;
        long first=(long)Math.floor((Math.max(0,time)*SPEED-3.55f)/WALL_CABINET_SPACING);
        for(long station=first;station<=first+7;station++){
            float z=wallCabinetZ(station,time);
            if(z< -3.55f||z+1.53f>43.9f)continue;
            int i=Math.floorMod(station,NEON.length),neon=NEON[(i+(side>0?2:0))%NEON.length];
            p.add(wall,-1.50f,z,.14f,2.62f,1.53f,DARK);
            p.add(inside,.23f,z+.14f,.045f,.74f,1.25f,neon);
            p.add(side<0?inside+.047f:inside-.035f,.34f,z+.26f,.03f,.50f,1.01f,0xff24344f);
            p.add(inside,1.03f,z+.12f,.055f,.18f,1.29f,neon);
            p.add(inside,-.17f,z+.24f,.13f,.13f,1.11f,IRON);
            for(int j=0;j<3;j++)p.add(side<0?inside+.035f:inside-.025f,-.03f,z+.48f+j*.24f,.05f,.075f,.07f,NEON[(i+j)%NEON.length]);
            p.add(inside,-.81f,z+.53f,.04f,.45f,.42f,0xff66578b);
        }
    }
    /** Original cabinet fronts face -Z. Turn models 90° toward the lane,
     * without mirroring their controls or altering their depth motion. Keep
     * the pair of cabinets separated along Z, not shoved sideways into walls. */
    private static List<Box> inwardRetro(int variant,int side,boolean extreme){return RETRO_INWARD_CACHE.computeIfAbsent(new RetroKey(variant,side,extreme),key->buildInwardRetro(variant,side,extreme?4.55f:4.18f));}
    private static List<Box> buildInwardRetro(int variant,int side,float halfWidth){
        float cx=side*(2.98f+(variant%2)*.10f);
        List<Box> source=station(RideScenery.RETRO,variant,side);
        var turned=new ArrayList<Box>();
        if(variant%8==0){
            for(int j=0;j<2;j++){
                var pair=new ArrayList<Box>();cabinet(pair,cx,0,NEON[(variant+j*2)%NEON.length],variant+j);
                rotateRetro(pair,turned,cx,side,j==0?-.65f:.65f);
            }
        }else rotateRetro(source,turned,cx,side,0);
        float min=Float.POSITIVE_INFINITY,max=Float.NEGATIVE_INFINITY;
        for(var b:turned){min=Math.min(min,b.x());max=Math.max(max,b.x()+b.w());}
        float left=side<0?-halfWidth+.12f:1.89f,right=side<0?-1.89f:halfWidth-.12f;
        float scale=Math.min(1,(right-left)/(max-min)),center=(min+max)*.5f;
        float destination=Math.max(left+(max-min)*scale*.5f,Math.min(right-(max-min)*scale*.5f,center));
        var result=new ArrayList<Box>();
        for(var b:turned)result.add(new Box(destination+(b.x()-center)*scale,b.y(),b.z(),b.w()*scale,b.h(),b.d(),b.c()));
        return List.copyOf(result);
    }
    private static void rotateRetro(List<Box> source,List<Box> out,float cx,int side,float zOffset){
        for(var b:source){
            float x=cx+Math.min(side*b.z(),side*(b.z()+b.d()));
            float z=Math.min(-side*(b.x()-cx),-side*(b.x()+b.w()-cx))+zOffset;
            out.add(new Box(x,b.y(),z,b.d(),b.h(),b.w(),b.c()));
        }
    }
    private static void far(RideScenery theme,RideScenery3D.Boxes p,float width){
        int[] pal=palette(theme);
        if(theme==RideScenery.SUNSET||theme==RideScenery.HAUNTED){
            var sun=new ArrayList<Box>();orb(sun,theme==RideScenery.SUNSET?0:2.0f,theme==RideScenery.SUNSET?6.18f:6.20f,0,theme==RideScenery.SUNSET?1.85f:1.05f,pal[4]);
            for(Box b:sun)p.add(b.x(),b.y(),40+b.z(),b.w(),b.h(),Math.min(.30f,b.d()),b.c());
        }
        for(int side:new int[]{-1,1})for(int i=0;i<4;i++){
            float x=side*(2.20f+i*.47f+(theme==RideScenery.SUNSET?.48f:0)),z=34.2f+i*2.04f,hh=3.5f+(i*7%4)*.71f,ww=.68f;
            if(theme==RideScenery.RETRO){hh=2.6f+i*.36f;p.add(x-ww/2,-1.63f,z,ww,hh,1.25f,shade(pal[3],.84f));
                p.add(x-ww/2,-1.63f+hh,z,ww,.10f,1.3f,NEON[(i+(side>0?2:0))%5]);for(int j=0;j<3;j++)p.add(x-.25f,-.8f+j*.60f,z-.04f,.50f,.09f,.04f,NEON[(i+j)%5]);}
            else{
                p.add(x-ww/2,-1.63f,z,ww,hh,1.45f,shade(pal[3],.76f+i*.035f));
                p.add(x-.41f,-1.63f+hh,z-.05f,.82f,.14f,1.57f,shade(pal[0],.80f));
                if(theme==RideScenery.HAUNTED){p.add(x-.26f,-1.49f+hh,z+.15f,.52f,.43f,1.12f,ROOF);p.add(x-.13f,-1.06f+hh,z+.4f,.26f,.46f,.65f,DARK);p.add(x-.06f,-.60f+hh,z+.65f,.12f,.34f,.13f,DARK);}
                else if(i%2==0)p.add(x-.12f,-1.49f+hh,z+.45f,.24f,.38f,.43f,shade(pal[0],.72f));
                for(int j=0;j<3;j++)p.add(x-.16f,-.58f+j*.91f,z-.04f,.31f,.20f,.05f,theme==RideScenery.SUNSET?0xffeba47e:0xffb6a28a);
            }
        }
    }
    static int variant(RideScenery theme,long station,int side,long duration){
        int chapter=Math.min(4,(int)(Math.max(0,station)*SPACE/SPEED*5/Math.max(1,duration)));
        return Math.floorMod((int)(station%101)*3+(side>0?2:0)+chapter,8);
    }
    static int variant2D(RideScenery theme,long station,int side){return RideScenery.scenicVariant(station,side,8,theme.ordinal());}
    private static float z(long station,long time){return (float)(station*SPACE-Math.max(0,time)*SPEED);}
    private static long first(long time){return Math.max(0,(long)Math.floor(Math.max(0,time)*SPEED/SPACE)-1);}
    static void draw3D(RideScenery theme,RideScenery3D.Boxes target,long time,double pulse,long duration,boolean extreme){
        int[] count={0};RideScenery3D.Boxes p=RideScenery3D.counted(target,count,650);
        surround(theme,p,time,extreme);long first=first(time);
        for(long i=first;i<=first+6;i++){
            float zz=z(i,time);if(zz< -3.2f||zz>38.5f)continue;
            for(int side:new int[]{-1,1}){
                int v=variant(theme,i,side,duration);
                var items=theme==RideScenery.RETRO?inwardRetro(v,side,extreme):station(theme,v,side);
                if(count[0]+items.size()>650)continue; // never partially erase a motif
                float shift=theme==RideScenery.SUNSET?side*.48f:0;
                if(theme==RideScenery.HAUNTED){
                    // Move the complete Gothic prop rather than separating its
                    // doors/front details from the body. Keep it outside ±1.82.
                    float edge=Float.POSITIVE_INFINITY;
                    for(Box b:items)edge=Math.min(edge,side>0?b.x():-(b.x()+b.w()));
                    shift=side*Math.max(-.32f,1.89f-edge);
                }
                for(Box b:items)if(b.z()+zz+b.d()<=43.9f)p.add(b.x()+shift,b.y(),b.z()+zz,b.w(),b.h(),b.d(),b.c());
            }
        }
        if(theme==RideScenery.HAUNTED)for(int i=0;i<8;i++){
            float x=(i%2==0?-1:1)*(2.32f+(i%3)*.48f),zz=(float)(3+i*5.1-Math.max(0,time)*.0017%8);
            if(zz>-3&&zz<42)p.add(x-.26f,-1.40f,zz,.52f,.09f,1.62f,0x508b9db5);
        }
    }
    /**
     * Actual 2D road projection shared by PartyRhythmRide: road horizon, judgement
     * row and widening shoulder use the same perspective. This edge is evaluated
     * per painted rectangle, so a car or shop never disappears underneath the
     * subsequently drawn opaque track bed.
     */
    static int sunsetRoadEdge(int width,int height,int bottomY){
        int hy=height*35/100,nearY=height*78/100;
        double max=Math.min(width*.45,height*.69);
        int step=Math.max(1,(height-hy+119)/120);
        double k=Math.max(0,(bottomY+step-1-hy)/(double)Math.max(1,nearY-hy));
        return (int)Math.ceil(max*(.055+1.02*k))+2;
    }
    private static void sunsetRect(RideScenery.Paint paint,int width,int height,int side,float k,int x,int y,int bw,int bh,int color){
        if(bw<1||bh<1)return;
        int x0=Math.max(0,x),x1=Math.min(width,x+bw),y0=Math.max(0,y),y1=Math.min(height,y+bh);
        if(x1<=x0||y1<=y0)return;
        int cx=width/2;double max=Math.min(width*.45,height*.69);
        int noteSize=Math.max(14,Math.min(50,(int)(height*.16)));
        int noteEdge=(int)Math.ceil((max*.46+noteSize*.5)*k)+3;
        int outer=Math.max(noteEdge,sunsetRoadEdge(width,height,y1-1));
        if(side<0)x1=Math.min(x1,cx-outer);else x0=Math.max(x0,cx+outer);
        if(x1>x0&&y1>y0)paint.rect(x0,y0,x1-x0,y1-y0,color);
    }
    private static void carRect(RideScenery.Paint paint,int w,int h,int side,float k,float cx,float base,float s,float left,float top,float rw,float rh,int c){
        int x=Math.round(cx+left*s),y=Math.round(base+top*s),x2=Math.round(cx+(left+rw)*s),y2=Math.round(base+(top+rh)*s);
        sunsetRect(paint,w,h,side,k,x,y,Math.max(1,x2-x),Math.max(1,y2-y),c);
    }
    /** Front/rear silhouettes are aligned with the longitudinal roadway. On the
     * rider's side the vehicle's rear faces us; the other side has oncoming cars.
     * Never project a side-facing long car rectangle across the road. */
    record CarPose(float bob,float angle){}
    static CarPose sunsetCarPose(long time,long station,int side,float size){
        double phase=time/330.0+Math.floorMod(station,11)*.72+side*.23;
        return new CarPose((float)(Math.sin(phase)*size*.035),(float)(Math.sin(phase*.62)*Math.toRadians(1.7)));
    }
    private static void sunsetCar2D(RideScenery.Paint p,int w,int h,int side,float k,float cx,float base,float s,long station,long time){
        int[] paints={0xffbe5664,0xff5595a2,0xffdfb476,0xff8d79b3,0xff82aa9b};
        int color=paints[Math.floorMod((int)(station%997)+(side>0?2:0),paints.length)];
        boolean rear=side>0;
        // Feet/tires touch the exact road-level row, shadow is deliberately
        // narrow and longitudinal. Roof and window are front/rear trapezoids.
        carRect(p,w,h,side,k,cx,base,s,-.63f,-.06f,1.26f,.06f,0xff473745);
        // Tiny suspension movement around the center of each full front/rear
        // silhouette, with the shadow and road fixed. Heading stays longitudinal.
        CarPose pose=sunsetCarPose(time,station,side,s);
        final RideScenery.Paint scene=p;
        p=(x,y,bw,bh,c)->{
            // Rotate each colored pixel-art piece around the same chassis pivot
            // (instead of independent part animations), then re-clip to its lane.
            double dx=x+bw*.5-cx,dy=y+bh*.5-(base-s*.50f);
            int xx=x+(int)Math.round(-dy*pose.angle());
            int yy=y+(int)Math.round(dx*pose.angle()+pose.bob());
            sunsetRect(scene,w,h,side,k,xx,yy,bw,bh,c);
        };
        for(int j:new int[]{-1,1})carRect(p,w,h,side,k,cx,base,s,j*.45f-.12f,-.30f,.24f,.30f,0xff292b39);
        carRect(p,w,h,side,k,cx,base,s,-.60f,-.64f,1.20f,.44f,color);
        carRect(p,w,h,side,k,cx,base,s,-.53f,-.72f,1.06f,.13f,shade(color,1.15f));
        carRect(p,w,h,side,k,cx,base,s,-.47f,-1.00f,.94f,.31f,shade(color,1.08f));
        carRect(p,w,h,side,k,cx,base,s,-.39f,-1.09f,.78f,.12f,color);
        carRect(p,w,h,side,k,cx,base,s,-.36f,-.96f,.72f,.24f,rear?0xff6b9dab:0xffb3c8c9);
        carRect(p,w,h,side,k,cx,base,s,-.38f,-.74f,.76f,.055f,shade(color,.76f));
        for(int j:new int[]{-1,1}){
            carRect(p,w,h,side,k,cx,base,s,j*.49f-.11f,-.52f,.22f,.14f,rear?0xffff6568:0xffffdc9e);
            carRect(p,w,h,side,k,cx,base,s,j*.49f-.07f,-.49f,.14f,.055f,rear?0xffffa291:0xfffff2cd);
        }
        carRect(p,w,h,side,k,cx,base,s,-.56f,-.25f,1.12f,.09f,0xffb9b9c5);
        if(rear){
            carRect(p,w,h,side,k,cx,base,s,-.13f,-.39f,.26f,.115f,0xffe8e3be);
            carRect(p,w,h,side,k,cx,base,s,-.33f,-.57f,.66f,.04f,shade(color,.69f));
        }else{
            carRect(p,w,h,side,k,cx,base,s,-.27f,-.50f,.54f,.15f,0xff39394b);
            for(int i=-2;i<=2;i++)carRect(p,w,h,side,k,cx,base,s,i*.09f-.02f,-.48f,.04f,.095f,0xff8e91a0);
        }
    }
    private static void drawSunset2D(RideScenery.Paint p,int w,int h,long time,long duration){
        int hy=h*35/100,nearY=h*78/100,cx=w/2;
        double max=Math.min(w*.45,h*.69);long first=first(time);
        // Add adjacent asphalt lanes at that identical ground plane, behind
        // scenery and alongside the existing game road. No bridge/deck gap:
        // vehicle tires stand on the same perspective surface as the rails.
        int rowStep=Math.max(1,(h-hy+99)/100);
        for(int y=hy;y<h;y+=rowStep){
            int rh=Math.min(rowStep,h-y);float rowK=Math.max(0,(y+rh-1-hy)/(float)Math.max(1,nearY-hy));
            int edge=sunsetRoadEdge(w,h,y+rh-1),width=Math.max(2,(int)Math.round(max*(.075+.19*rowK)));
            for(int side:new int[]{-1,1}){
                int left=side<0?cx-edge-width:cx+edge;
                sunsetRect(p,w,h,side,Math.min(1,rowK),left,y,width,rh,0xff514451);
                int stripe=side<0?left: left+width-2;
                sunsetRect(p,w,h,side,Math.min(1,rowK),stripe,y,Math.max(1,Math.round(1+rowK)),rh,0xffb58782);
            }
        }
        for(long n=first+6;n>=first;n--){
            float zz=z(n,time);if(zz< -1||zz>38.5f)continue;
            float progress=1-Math.max(0,zz)/39f,k=.035f+.965f*progress*progress;
            // Exactly the same ground-level row as the notes and rails.
            float base=hy+(nearY-hy)*k;
            float s=Math.min(w*.055f,h*.10f)*(.09f+1.09f*k);
            for(int side:new int[]{-1,1}){
                int v=variant2D(RideScenery.SUNSET,n,side);
                float margin=(float)Math.max(2,max*.028*k)+s*.72f;
                float sx=cx+side*((float)(max*(.055+1.02*k))+margin);
                if(v%8==2){sunsetCar2D(p,w,h,side,k,sx,base,s,n,time);continue;}
                var parts=new ArrayList<>(station(RideScenery.SUNSET,v,side));
                parts.sort(Comparator.comparingDouble(Box::z).reversed());
                for(Box b:parts){
                    float rel=b.x()-side*3.04f,dk=Math.max(.86f,Math.min(1.12f,1-b.z()*.025f));
                    int xx=Math.round(sx+rel*s*dk),yy=Math.round(base-(b.y()-FLOOR+b.h())*s*dk);
                    sunsetRect(p,w,h,side,k,xx,yy,Math.max(1,Math.round(b.w()*s*dk)),Math.max(1,Math.round(b.h()*s*dk)),b.c());
                }
            }
        }
    }
    /** Called after the existing 2D theme-specific background (which remains unchanged). */
    static void draw2DProps(RideScenery theme,RideScenery.Paint p,int w,int h,long time,double pulse,long duration){
        if(w<12||h<12)return;
        if(theme==RideScenery.SUNSET){drawSunset2D(p,w,h,time,duration);return;}
        int hy=h*35/100;
        long first=first(time);
        for(long n=first+6;n>=first;n--){
            float zz=z(n,time);if(zz< -1||zz>38.5f)continue;
            float progress=1-Math.max(0,zz)/39f,k=progress*progress,s=Math.min(w*.065f,h*.115f)*(.12f+1.21f*k);
            for(int side:new int[]{-1,1}){
                float cx=w/2f+side*w*(.205f+.275f*k),base=hy+h*.48f*k;
                var parts=new ArrayList<>(station(theme,variant2D(theme,n,side),side));
                parts.sort(Comparator.comparingDouble(Box::z).reversed());
                for(Box b:parts){
                    float rel=b.x()-side*3.04f,dk=Math.max(.82f,Math.min(1.15f,1-b.z()*.04f));
                    int xx=Math.round(cx+rel*s*dk),yy=Math.round(base-(b.y()-FLOOR+b.h())*s*dk);
                    p.rect(xx,yy,Math.max(1,Math.round(b.w()*s*dk)),Math.max(1,Math.round(b.h()*s*dk)),b.c());
                }
            }
        }
    }
    static boolean inwardCabinetSafe(){
        for(boolean extreme:new boolean[]{false,true})for(int side:new int[]{-1,1})for(int v=0;v<8;v++){
            var boxes=inwardRetro(v,side,extreme);float wall=extreme?4.55f:4.18f;
            for(var box:boxes){
                float min=side<0?-(box.x()+box.w()):box.x(),max=side<0?-box.x():box.x()+box.w();
                if(min<1.889f||max>wall-.119f)return false;
                if(box.c()==0xff1e324c){ // CRT screen, strictly inside matching cabinet body
                    Box nearest=null;float delta=Float.POSITIVE_INFINITY;
                    for(var body:boxes)if(body.c()==0xff4a356c){
                        float d=Math.abs(body.z()+body.d()*.5f-box.z()-box.d()*.5f);
                        if(d<delta){delta=d;nearest=body;}
                    }
                    if(nearest==null||Math.abs(box.x()+box.w()*.5f)>=Math.abs(nearest.x()+nearest.w()*.5f))return false;
                }
            }
        }
        return true;
    }
    static boolean stationBoundsSafe(){
        for(RideScenery theme:new RideScenery[]{RideScenery.SUNSET,RideScenery.RETRO,RideScenery.HAUNTED})
            for(int v=0;v<8;v++)for(int side:new int[]{-1,1})for(Box b:station(theme,v,side)){
                if(!Float.isFinite(b.x()+b.y()+b.z()+b.w()+b.h()+b.d())||b.w()<=0||b.h()<=0||b.d()<=0)return false;
                if((side<0&&(b.x()<-4.11f||b.x()+b.w()>-1.56f))||(side>0&&(b.x()<1.56f||b.x()+b.w()>4.11f)))return false;
            }return true;
    }
}
