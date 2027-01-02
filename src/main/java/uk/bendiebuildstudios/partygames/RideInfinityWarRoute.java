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
        // Titan is a broken alien arena: monumental arch, tilted fragments and fractured terrace.
        block(p,0,.02f,0,4.0f,.28f,3.4f,shade(rock,.65));
        for(int side:SIDES){for(int j=0;j<4;j++){
            float x=side*(1.43f-j*.12f),y=.30f+j*.68f;
            block(p,x,y,.10f+j*.05f,.68f,.67f,.90f,shade(rock,.72+.07*j));
            block(p,x,y+.48f,-.36f+j*.05f,.75f,.12f,.18f,shade(rock,.93));
        }}
        for(int j=0;j<6;j++){if(j==3||j==4)continue;float x=(j-2.5f)*.52f,y=2.85f+(2.5f-Math.abs(j-2.5f))*.30f;
            block(p,x,y,.26f,.64f,.58f,.96f,shade(rock,.9));}
        for(int i=0;i<5;i++)block(p,(i-2)*.67f,.11f+(i%3)*.18f,-1.4f+(i%2)*.45f,.55f,.30f,.62f,shade(rock,.57+.05*i));
        block(p,.38f,3.69f,-.18f,.56f,.29f,.42f,accent);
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
        // Distinct curved Wakandan energy shield: transparent cells and bright hex junctions.
        for(int row=0;row<3;row++)for(int col=-2;col<=2;col++){
            if(row==2&&Math.abs(col)==2)continue;
            float x=col*.68f+(row%2==1?.32f:0),y=.46f+row*.64f,z=.18f+Math.abs(col)*.10f;
            block(p,x,y,z,.63f,.52f,.07f,0x5557cced);
            block(p,x,y+.52f,z-.04f,.59f,.050f,.08f,TEAL);
            block(p,x-.31f,y+.22f,z-.04f,.046f,.32f,.08f,accent);
        }
        block(p,0,.22f,0,3.63f,.14f,.65f,0xff50a8b5);
        for(int side:SIDES){block(p,side*1.86f,.23f,0,.26f,1.9f,.62f,0xff425b65);block(p,side*1.86f,1.97f,0,.45f,.30f,.72f,TEAL);}
    }
    private static void gauntlet(Shape p,int rock,int accent,int v){
        block(p,0,.02f,0,2.9f,.27f,2.5f,shade(rock,.64));
        block(p,0,.29f,0,1.38f,1.05f,.78f,GOLD);
        block(p,0,1.34f,0,1.72f,1.13f,.86f,0xffc9924c);
        block(p,0,.43f,-.42f,1.32f,.18f,.16f,0xfff2cc83);
        block(p,0,1.32f,-.42f,1.57f,.12f,.16f,0xfff2cc83);
        block(p,0,2.17f,-.47f,1.55f,.12f,.17f,0xfff2cc83);
        for(int i=-1;i<=1;i++)block(p,i*.49f,1.49f,-.48f,.13f,.53f,.07f,0xff8d632d);
        for(int i=0;i<4;i++){float x=(i-1.5f)*.40f;block(p,x,2.47f,0,.33f,1.1f+(i==1?.24f:0),.60f,GOLD);block(p,x,2.61f,-.40f,.31f,.31f,.18f,0xfff2cc83);block(p,x,2.65f,-.51f,.22f,.22f,.12f,STONES[i]);}
        block(p,-1.05f,1.62f,0,.42f,.98f,.62f,GOLD);block(p,-1.05f,1.96f,-.40f,.31f,.31f,.16f,0xfff2cc83);block(p,-1.05f,2.00f,-.50f,.25f,.23f,.14f,STONES[4]);block(p,0,1.72f,-.52f,.59f,.58f,.17f,0xfff2cc83);block(p,0,1.79f,-.65f,.45f,.44f,.15f,STONES[5]);
    }
    private static final int RED_ARMOR=0xffa71e2a, GOLD_ARMOR=0xffe2b64f, ARC=0xffb8efff;
    /** Red-and-gold armor, lit eye slits and chest reactor, flying towards
     * the cart just outside the left/right play lanes. All timing is cosmetic. */
    private static void ironMan(Shape p,float wing){
        block(p,0,.02f,.10f,.53f,.58f,.30f,RED_ARMOR);
        block(p,0,.60f,.02f,.42f,.43f,.37f,RED_ARMOR);
        block(p,0,.65f,-.19f,.32f,.30f,.08f,GOLD_ARMOR);
        for(int s:SIDES){
            block(p,s*.098f,.82f,-.235f,.095f,.046f,.035f,ARC);
            block(p,s*.37f,.25f,.04f,.22f,.31f,.28f,GOLD_ARMOR);
            block(p,s*.48f,.12f,-.07f,.24f,.23f,.35f,RED_ARMOR);
            block(p,s*.49f,.16f,-.26f,.12f,.12f,.07f,ARC);
            block(p,s*.15f,-.19f,.19f,.21f,.25f,.35f,GOLD_ARMOR);
            block(p,s*.15f,-.44f,.32f,.22f,.25f,.45f,RED_ARMOR);
            block(p,s*.15f,-.51f,.64f,.13f,.13f,.17f,ARC);
            block(p,s*.15f,-.51f,.81f,.09f,.09f,.45f+wing,0xff68cffa);
        }
        block(p,0,.31f,-.083f,.18f,.18f,.06f,ARC);
        block(p,0,.05f,-.068f,.33f,.09f,.06f,GOLD_ARMOR);
        block(p,0,.61f,-.24f,.16f,.035f,.025f,0xff703b28);
    }
    private static void flyby(Shape p,long t,long duration){
        // Three authored passes, spaced by song-time fractions. No beat/pulse dependence.
        double[] points={.13,.43,.77};
        for(int i=0;i<points.length;i++){
            long at=Math.round(points[i]*Math.max(1,duration));
            float f=(t-(at-1800L))/3600f;
            if(f<0||f>1)continue;
            float side=i%2==0?1:-1;
            float x=side*(3.20f+.74f*(1-f)),y=1.47f+1.18f*(1-f),z=25.5f-30.5f*f;
            Shape suit=(a,b,c,w,h,d,col)->p.b(x+a,y+b,z+c,w,h,d,col);
            ironMan(suit,.14f+.13f*(float)Math.sin(f*Math.PI));
        }
    }
    private static void wakandaTemple(Shape p,int rock,int accent,int v){
        int slate=0xff3c5157,metal=0xff5b7378,foliage=0xff4b7041;
        block(p,0,.03f,0,4.5f,.32f,3.6f,shade(rock,.83));
        block(p,0,.35f,.05f,3.7f,.75f,3.1f,slate);
        block(p,0,1.10f,.13f,3.25f,.45f,2.6f,metal);
        block(p,0,1.55f,.25f,2.6f,.8f,2.1f,slate);
        block(p,0,2.35f,.32f,1.70f,.44f,1.7f,metal);
        block(p,0,2.79f,.38f,.98f,.48f,1.15f,slate);
        block(p,0,3.27f,.38f,.24f,.90f,.27f,TEAL);
        for(int j=-2;j<=2;j++){
            float x=j*.69f;
            block(p,x,.36f,-1.58f,.30f,.67f,.18f,0xffb7e3d8);
            block(p,x,1.15f,-1.26f,.095f,.34f,.08f,TEAL);
            if(Math.abs(j)<=1)block(p,x,1.65f,-.92f,.11f,.61f,.08f,TEAL);
        }
        for(int side:SIDES){
            block(p,side*1.95f,.28f,.65f,.27f,1.9f,.30f,0xff726043);
            block(p,side*1.95f,1.94f,.65f,1.0f,.35f,.95f,foliage);
            block(p,side*1.95f,2.27f,.7f,.67f,.28f,.71f,0xff759c5a);
            block(p,side*1.30f,.11f,-1.95f,.15f,1.5f,.15f,slate);
            block(p,side*1.30f,1.54f,-1.95f,.23f,.22f,.23f,TEAL);
        }
    }
    private static void thanos(Shape p,int rock,int accent,int v){
        int skin=0xff936a9d,dark=0xff513f66,armor=0xff404553,gold=0xffc69c52;
        block(p,0,.03f,0,3.2f,.28f,2.7f,shade(rock,.63));
        for(int side:SIDES){
            block(p,side*.50f,.31f,.10f,.83f,1.58f,.76f,armor);
            block(p,side*.50f,.31f,-.20f,.91f,.42f,1.06f,gold);
            block(p,side*1.05f,2.24f,.03f,.57f,.76f,.78f,gold);
            block(p,side*1.20f,1.58f,.02f,.49f,.75f,.62f,skin);
            block(p,side*1.27f,1.23f,-.12f,.55f,.40f,.60f,side<0?gold:skin);
        }
        block(p,0,1.8f,.10f,1.63f,1.32f,.88f,armor);
        block(p,0,2.82f,-.04f,1.43f,.27f,.80f,gold);
        block(p,0,2.13f,-.38f,1.48f,.23f,.15f,gold);
        block(p,0,3.10f,.01f,.96f,1.04f,.89f,skin);
        block(p,0,3.08f,-.35f,.75f,.38f,.32f,skin);
        for(int i=-2;i<=2;i++)block(p,i*.125f,3.10f,-.53f,.045f,.20f,.028f,dark);
        block(p,-.24f,3.74f,-.48f,.16f,.055f,.045f,0xffe4d7df);
        block(p,.24f,3.74f,-.48f,.16f,.055f,.045f,0xffe4d7df);
        block(p,0,3.53f,-.47f,.17f,.12f,.18f,skin);
        block(p,0,3.42f,-.53f,.31f,.06f,.025f,dark);
        for(int i=0;i<3;i++)block(p,-1.30f+(i-1)*.15f,1.36f,-.46f,.10f,.12f,.035f,STONES[i]);
    }
    private static final int HULK_GREEN=0xff659e47, HULK_SHADE=0xff426e33, HULK_PURPLE=0xff5a456f;
    private static final int QUINJET_HULL=0xff657b91, QUINJET_GLASS=0xff73c5d7;
    private static final int SPIDEY_RED=0xffce3543, SPIDEY_BLUE=0xff315982, STRANGE_CAPE=0xffb52a47;

    /** A muscular Hulk statue on the pitched roof platform, facing the passing cart.
     * Skin, hair, torn shorts and wide clenched hands read at low resolution. */
    private static void hulkRoof(Shape p,int rock,int accent,int v){
        int wall=0xff596a73,trim=0xff95aab3;
        block(p,0,.02f,0,4.0f,.28f,3.0f,shade(rock,.72));
        block(p,0,.30f,0,3.48f,1.35f,2.50f,wall);
        block(p,0,1.65f,0,3.85f,.21f,2.82f,trim);
        for(int j=-2;j<=2;j++){
            block(p,j*.63f,.58f,-1.28f,.33f,.64f,.07f,0xff263c50);
            block(p,j*.63f,1.28f,-1.34f,.33f,.09f,.08f,TEAL);
        }
        for(int side:SIDES){
            block(p,side*.51f,1.86f,.08f,.65f,.43f,.77f,HULK_GREEN);
            block(p,side*.38f,2.29f,.04f,.62f,.80f,.69f,HULK_GREEN);
            block(p,side*.38f,2.76f,.04f,.63f,.40f,.70f,HULK_PURPLE);
            block(p,side*.37f,2.69f,-.34f,.30f,.13f,.08f,HULK_SHADE);
            block(p,side*.82f,3.58f,.02f,.78f,.60f,.83f,HULK_GREEN);
            block(p,side*1.13f,3.13f,-.02f,.61f,.61f,.72f,HULK_GREEN);
            block(p,side*1.29f,2.77f,-.15f,.72f,.51f,.76f,HULK_SHADE);
            for(int j=0;j<3;j++)block(p,side*1.29f+(j-1)*.16f,2.92f,-.55f,.11f,.17f,.13f,HULK_GREEN);
            block(p,side*.36f,3.57f,-.4f,.64f,.45f,.14f,0xff80b95b);
        }
        block(p,0,3.04f,0,1.30f,.25f,.75f,HULK_PURPLE);
        block(p,0,3.28f,0,1.69f,.95f,.84f,HULK_GREEN);
        block(p,0,3.27f,-.39f,.24f,.68f,.08f,HULK_SHADE);
        block(p,0,4.22f,.01f,.55f,.23f,.58f,HULK_SHADE);
        block(p,0,4.35f,-.02f,1.00f,.87f,.90f,HULK_GREEN);
        block(p,0,5.02f,-.03f,1.07f,.28f,.96f,0xff29332b);
        block(p,-.44f,4.68f,-.03f,.18f,.43f,.88f,0xff29332b);
        block(p,.44f,4.68f,-.03f,.18f,.43f,.88f,0xff29332b);
        for(int side:SIDES){
            block(p,side*.23f,4.77f,-.49f,.26f,.095f,.065f,HULK_SHADE);
            block(p,side*.20f,4.69f,-.50f,.16f,.055f,.065f,0xffeef3d8);
            block(p,side*.18f,4.69f,-.542f,.062f,.055f,.025f,0xff242e26);
        }
        block(p,0,4.54f,-.48f,.19f,.12f,.12f,HULK_GREEN);
        block(p,0,4.44f,-.51f,.45f,.08f,.08f,0xff29382b);
        block(p,0,4.45f,-.56f,.31f,.04f,.04f,0xffd7ddc7);
    }
    /** Spider-Man is posed on a narrow roof edge, with mask lenses and blue suit legs. */
    private static void spiderMan(Shape p,int rock,int accent,int v){
        block(p,0,.03f,.0f,3.2f,.30f,2.7f,shade(rock,.7));
        block(p,0,.33f,.15f,2.52f,1.12f,1.88f,0xff4e6275);
        block(p,0,1.45f,.15f,2.85f,.19f,2.11f,0xffa7b7c4);
        for(int side:SIDES){
            block(p,side*.46f,1.64f,-.12f,.45f,.26f,.64f,SPIDEY_RED);
            block(p,side*.43f,1.88f,.02f,.54f,.35f,.57f,SPIDEY_BLUE);
            block(p,side*.31f,2.17f,.24f,.42f,.36f,.68f,SPIDEY_BLUE);
            block(p,side*.55f,2.70f,-.01f,.26f,.43f,.36f,SPIDEY_RED);
            block(p,side*.74f,2.45f,-.18f,.31f,.27f,.32f,SPIDEY_RED);
            block(p,side*.73f,2.42f,-.34f,.20f,.18f,.26f,SPIDEY_RED);
        }
        block(p,0,2.43f,.0f,.94f,.72f,.54f,SPIDEY_RED);
        block(p,0,2.47f,-.29f,.48f,.44f,.06f,SPIDEY_BLUE);
        block(p,0,2.71f,-.33f,.14f,.22f,.06f,0xff19212a);
        for(int k=0;k<3;k++)block(p,0,2.72f+k*.07f,-.34f,.39f-k*.07f,.032f,.05f,0xff19212a);
        block(p,0,3.14f,0,.73f,.74f,.72f,SPIDEY_RED);
        for(int side:SIDES){block(p,side*.20f,3.44f,-.40f,.28f,.25f,.09f,0xff15202e);block(p,side*.19f,3.46f,-.45f,.19f,.16f,.06f,0xfff5f2ed);}
        block(p,0,3.28f,-.365f,.045f,.54f,.025f,0xff6f2433);
        block(p,0,3.74f,-.365f,.63f,.035f,.025f,0xff6f2433);
    }
    /** Sorcerer framed by a portal, distinct cloak and dark blue robe. */
    private static void strange(Shape p,int rock,int accent,int v){
        portal(p,rock,accent,v);
        block(p,0,.31f,-.32f,.72f,.29f,.52f,0xff343047);
        block(p,0,.60f,-.31f,.80f,.74f,.50f,0xff263e66);
        block(p,0,1.34f,-.32f,1.05f,.75f,.54f,0xff395e8b);
        block(p,0,.73f,-.01f,1.47f,1.51f,.15f,STRANGE_CAPE);
        for(int side:SIDES){
            block(p,side*.64f,1.61f,-.23f,.32f,.51f,.37f,0xff395e8b);
            block(p,side*.83f,1.68f,-.46f,.25f,.24f,.27f,0xffd9ad89);
            block(p,side*.47f,1.84f,-.06f,.30f,.45f,.23f,STRANGE_CAPE);
        }
        block(p,0,1.37f,-.61f,.94f,.11f,.08f,0xffa8996a);
        block(p,0,1.87f,-.65f,.23f,.29f,.12f,0xffa78643);
        block(p,0,1.95f,-.73f,.10f,.13f,.06f,0xff75dbaa);
        block(p,0,2.09f,-.32f,.63f,.60f,.58f,0xffd9ad89);
        for(int side:SIDES)block(p,side*.19f,2.43f,-.62f,.14f,.09f,.042f,0xfff1e5cf);
        block(p,0,2.58f,-.32f,.68f,.23f,.62f,0xff35313b);
        block(p,0,2.18f,-.65f,.28f,.12f,.055f,0xff563f3d);
        block(p,0,2.13f,-.66f,.15f,.13f,.05f,0xff563f3d);
    }
    /** Quinjet: recognizable wide backward swept wings, pointed cockpit, twin jets,
     * tail fins and Avengers-style circular emblem on hull. Not a central obstacle. */
    private static void quinjet(Shape p){
        block(p,0,.20f,.15f,1.13f,.46f,2.8f,QUINJET_HULL);
        block(p,0,.20f,-1.53f,.69f,.31f,.90f,0xff798d9d);
        block(p,0,.23f,-2.03f,.34f,.21f,.30f,0xffa9bbc3);
        block(p,0,.66f,-.70f,.76f,.28f,.94f,QUINJET_GLASS);
        block(p,0,.70f,-1.20f,.58f,.13f,.35f,0xffa2d7dc);
        block(p,0,.20f,1.58f,.64f,.31f,.55f,QUINJET_HULL);
        for(int side:SIDES){
            for(int j=0;j<5;j++){
                float x=side*(.67f+j*.35f),z=.0f+j*.25f;
                block(p,x,.35f,z,.43f,.16f,1.55f-j*.13f,QUINJET_HULL);
                block(p,x,.48f,z-.63f+j*.065f,.44f,.075f,.20f,0xffb1bfca);
            }
            block(p,side*.72f,.15f,1.12f,.45f,.42f,.90f,0xff34495d);
            block(p,side*.72f,.21f,1.61f,.29f,.29f,.25f,0xff86d6e9);
            block(p,side*.72f,.24f,2.05f,.18f,.20f,.75f,0xff5db4d9);
            block(p,side*.62f,.55f,1.20f,.18f,.75f,.67f,QUINJET_HULL);
            block(p,side*2.11f,.35f,1.10f,.25f,.10f,.27f,side<0?0xffcf4e4e:0xff69d9aa);
            block(p,side*.58f,.42f,-.10f,.06f,.18f,.55f,0xffd3dbe2);
        }
        // White emblem is segmented, like painted insignia rather than floating text.
        ring(p,.47f,.28f,0xffd7e3e8,8);
        block(p,0,.40f,-.10f,.17f,.25f,.07f,0xffd7e3e8);
    }
    private static void jetFlyby(Shape p,long t,long duration){
        double[] points={.31,.65,.88};
        for(int i=0;i<points.length;i++){
            long at=Math.round(points[i]*Math.max(1,duration));
            float f=(t-(at-2200L))/4400f;if(f<0||f>1)continue;
            float side=i%2==0?-1:1;
            float x=side*(6.25f+.80f*(1-f)),y=3.10f+1.35f*(1-f),z=31-37*f;
            Shape jet=(a,b,c,w,h,d,col)->p.b(x+a,y+b,z+c,w,h,d,col);
            quinjet(jet);
        }
    }
    private static final int CAP_BLUE=0xff2e4f7c,CAP_RED=0xffb52d3e,CAP_WHITE=0xffe9e3d5;
    private static void captainAmerica(Shape p,int rock,int accent,int v){
        block(p,0,.02f,0,2.8f,.22f,2.15f,shade(rock,.7));
        for(int side:SIDES){
            block(p,side*.27f,.24f,0,.40f,.79f,.45f,CAP_BLUE);
            block(p,side*.27f,.24f,-.09f,.43f,.23f,.61f,0xff474b56);
            block(p,side*.56f,1.06f,-.02f,.27f,.58f,.33f,CAP_BLUE);
            block(p,side*.63f,.88f,-.16f,.28f,.30f,.33f,CAP_RED);
        }
        block(p,0,1.02f,0,1.02f,.72f,.53f,CAP_BLUE);
        for(int j=-2;j<=2;j++)block(p,j*.16f,1.02f,-.29f,.10f,.25f,.055f,j%2==0?CAP_RED:CAP_WHITE);
        block(p,0,1.49f,-.29f,.32f,.12f,.055f,CAP_WHITE);block(p,0,1.37f,-.30f,.12f,.33f,.06f,CAP_WHITE);
        block(p,0,1.75f,0,.63f,.67f,.59f,CAP_BLUE);
        block(p,0,1.76f,-.32f,.43f,.31f,.06f,0xffd6ab87);
        for(int side:SIDES)block(p,side*.16f,2.11f,-.335f,.13f,.075f,.04f,CAP_WHITE);
        block(p,0,2.30f,-.32f,.14f,.15f,.06f,CAP_WHITE);
        // Round vibranium shield carried in front, concentric rings, star hub.
        for(int row=-4;row<=4;row++){float y=1.35f+row*.125f,outer=(float)Math.sqrt(1-row*row/22.0)*1.20f;
            block(p,-.53f,y,-.51f,outer,.13f,.10f,CAP_RED);
            if(Math.abs(row)<4)block(p,-.53f,y,-.57f,outer*.70f,.13f,.045f,CAP_WHITE);
            if(Math.abs(row)<3)block(p,-.53f,y,-.61f,outer*.43f,.13f,.045f,CAP_BLUE);
        }
        block(p,-.53f,1.35f,-.65f,.32f,.075f,.045f,CAP_WHITE);block(p,-.53f,1.24f,-.65f,.075f,.31f,.045f,CAP_WHITE);
    }
    private static void worldObject(Shape p,int chapter,int variant){
        int rock=COLORS[chapter][3],accent=COLORS[chapter][4];
        switch(chapter){
            case 0->{if(variant%3==0)portal(p,rock,accent,variant);else if(variant==1||variant==4)spiderMan(p,rock,accent,variant);else debris(p,rock,accent,variant);}
            case 1->{if(variant%3==0)forge(p,rock,accent,variant);else if(variant%3==1)ridge(p,rock,accent,variant);else debris(p,rock,accent,variant);}
            case 2->{if(variant%3==0)debris(p,rock,accent,variant);else if(variant%3==1)titan(p,rock,accent,variant);else if(variant==2)strange(p,rock,accent,variant);else ridge(p,rock,accent,variant);}
            case 3->{if(variant%3==0)wakandaTemple(p,rock,accent,variant);else if(variant%3==1)shield(p,rock,accent,variant);else if(variant==2)hulkRoof(p,rock,accent,variant);else hillside(p,rock,accent,variant);}
            case 4->{if(variant==0)captainAmerica(p,rock,accent,variant);else if(variant%3==0)shield(p,rock,accent,variant);else if(variant==1)wakandaTemple(p,rock,accent,variant);else if(variant==4)hulkRoof(p,rock,accent,variant);else thanos(p,rock,accent,variant);}
            default->{if(variant%3==0)gauntlet(p,rock,accent,variant);else if(variant%3==1)thanos(p,rock,accent,variant);else portal(p,rock,accent,variant);}
        }
    }
    private static int uniqueCharacter(int c,int variant){
        if(c==0&&(variant==1||variant==4))return 1;
        if(c==2&&variant==2)return 2;
        if(c==3&&variant==2||c==4&&variant==4)return 3;
        if(c==4&&(variant==2||variant==5)||c==5&&variant%3==1)return 4;
        if(c==4&&variant==0)return 5;
        return 0;
    }
    /** Absolute route placement, not a camera-dependent nearest-actor swap.
     * No second copy can sit within five stations (64 blocks) of its first. */
    private static int visualKind(int c,int v){int actor=uniqueCharacter(c,v);if(actor!=0)return actor;return c==0&&v%3==0||c==5&&v%3==2?2:0;}
    static boolean uniqueAt2D(long n,int side,long duration){
        int c=chapter(arrival(n),duration),v=(int)Math.floorMod(n+(side>0?1:0),6),kind=visualKind(c,v);
        if(kind==0)return true;long previous=-100;
        for(long q=0;q<=n;q++)for(int s:SIDES){
            int qChapter=chapter(arrival(q),duration),qVariant=(int)Math.floorMod(q+(s>0?1:0),6);
            if(visualKind(qChapter,qVariant)!=kind)continue;
            boolean selected=q-previous>=5;
            if(q==n&&s==side)return selected;
            if(selected)previous=q;
        }return false;
    }
    static int visibleVisualKind(long n,int side,long duration){int c=chapter(arrival(n),duration),v=(int)Math.floorMod(n+(side>0?1:0),6);return uniqueAt2D(n,side,duration)?visualKind(c,v):0;}
    static int visibleCharacter2D(long n,int side,long duration){int c=chapter(arrival(n),duration),v=(int)Math.floorMod(n+(side>0?1:0),6);return uniqueAt2D(n,side,duration)?uniqueCharacter(c,v):0;}
    private static void station(Shape p,long n,long duration,float z,boolean extreme){station(p,n,duration,z,extreme,false);}
    private static void station(Shape p,long n,long duration,float z,boolean extreme,boolean flat){
        int c=chapter(arrival(n),duration);
        for(int side:SIDES){
            int v=(int)Math.floorMod(n+(side>0?1:0),6);
            float x=side*(extreme?5.6f:5.1f),scale=v%2==0?1.12f:1f;
            Shape near=(a,b,d,w,h,len,color)->p.b(x+a*scale,-1.64f+b*scale,z+d,w*scale,h*scale,len,color);
            if(!uniqueAt2D(n,side,duration)){
                // Preserve distinct set dressing in a gated character slot.
                if(c==0)tech(near,COLORS[c][3],COLORS[c][4],v);
                else if(c==2)forge(near,COLORS[c][3],COLORS[c][4],v);
                else if(c==3||c==4&&v==4)hillside(near,COLORS[c][3],COLORS[c][4],v);
                else titan(near,COLORS[c][3],COLORS[c][4],v);
            }else worldObject(near,c,v);

        }
    }
    static void draw3D(RideScenery3D.Boxes p,long time,long duration,boolean extreme,double pulse){
        int chapterNow=chapter(time,duration);
        RideInfinityWarWorld.draw3D(chapterNow,p,time);
        long first=Math.max(0,(long)Math.floor((Math.max(0,time)*SPEED-4)/SPACING));
        Shape sink=(x,y,z,w,h,d,c)->{if(z+d>=-4&&z<47)p.add(x,y,z,w,h,d,c);};
        for(long n=first;n<=first+4;n++){float z=z(n,time);if(z>=-4&&z<=46)station(sink,n,duration,z,extreme);}
        flyby(sink,time,duration);jetFlyby(sink,time,duration);

    }
    static void draw2D(RideScenery.Paint target,int w,int h,long time,long duration,double pulse){
        if(w<12||h<12)return;
        RideScenery.Paint p=(x,y,a,b,c)->{int x0=Math.max(0,x),y0=Math.max(0,y),x1=Math.min(w,x+a),y1=Math.min(h,y+b);if(x1>x0&&y1>y0)target.rect(x0,y0,x1-x0,y1-y0,c);};
        int hy=h*35/100,cx=w/2,sky=color(time,duration,0),horizon=color(time,duration,1),floor=color(time,duration,2);
        RideInfinityWarWorld.draw2D(chapter(time,duration),p,w,h,time);
        float unit=Math.min(w*.056f,h*.10f),max=(float)Math.min(w*.45,h*.69);int nearY=h*78/100;
        Shape projected=(x,y,z,bw,bh,bd,col)->{
            float progress=1-Math.max(0,Math.min(1,(z+1)/47f)),k=.035f+.965f*progress*progress,s=unit*(.13f+1.18f*k);
            int side=x+bw*.5f>=0?1:-1,edge=(int)Math.ceil(max*(.055+1.02*k))+2;
            float ground=hy+(nearY-hy)*k;
            int xx=Math.round(cx+side*(edge+s*1.70f)+(x-side*5.2f)*s),yy=Math.round(ground-(y+1.64f+bh)*s);
            int right=xx+Math.max(1,Math.round(bw*s));
            if(side<0)right=Math.min(right,cx-edge);else xx=Math.max(xx,cx+edge);
            if(right>xx)p.rect(xx,yy,right-xx,Math.max(1,Math.round(bh*s)),col);
        };
        long first=Math.max(0,(long)Math.floor((Math.max(0,time)*SPEED-4)/SPACING));
        for(long n=first+4;n>=first;n--){float z=z(n,time);if(z>=-1&&z<=46)station(projected,n,duration,z,false,true);}
        flyby(projected,time,duration);jetFlyby(projected,time,duration);
        int dot=Math.max(1,(int)(h*.004*(1+Math.max(0,Math.min(1,pulse)))));
        for(int i=0;i<12;i++){double f=Math.floorMod(time+i*281L,2300L)/2300.0;int x=cx+SIDES[i%2]*(int)(w*(.32+.16*f)),y=hy+(int)(h*.38*f);p.rect(x,y,dot,dot,mix(floor,COLORS[chapter(time,duration)][4],.84));}
    }
}
