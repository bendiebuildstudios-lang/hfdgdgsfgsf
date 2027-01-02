package uk.bendiebuildstudios.partygames;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Original storybook scenery for the Tangled collection entry.
 * Six progressive landscapes share absolute motion across 2D and 3D;
 * no song cues, beat lighting, player movement or server-world edits. */
final class RideTangledRoute {
    private RideTangledRoute(){}
    private static final double SPEED=.0064;
    private static final int[] SIDES={-1,1};
    private static final float FLOOR=-1.68f,NEAR=-4f,FAR=49f,LANE=1.85f;
    private static final int WOOD=0xff926447,CREAM=0xffe8d2a8,PURPLE=0xff8871b0,PLUM=0xff695785,GOLD=0xffe6b65a,GREEN=0xff709455,LEAF=0xff477b52,STONE=0xffa2a59a,WHITE=0xfff2e6cb,INK=0xff4a4347;
    private record Palette(int sky,int haze,int ground,int wall,int accent){}
    private static final Palette[] COLORS={
        new Palette(0xff91c7c3,0xffe1e7b8,0xff87a466,0xff60885d,0xffe2c56d),
        new Palette(0xffa8c6ca,0xfff1d7a6,0xffb4a17a,0xffaa8667,0xffb77890),
        new Palette(0xffc3a084,0xfff4d6a2,0xffa78765,0xff795e51,0xffe6b45b),
        new Palette(0xff89b7c4,0xffd8e0b4,0xff799e72,0xff71887a,0xff9577bb),
        new Palette(0xffe2ad9f,0xfff1cfa9,0xffac9877,0xff9b8b80,0xffa887c3),
        new Palette(0xff626a9e,0xffd2a9b0,0xff657c91,0xff647888,0xffffd98a)
    };
    private record Box(float x,float y,float z,float w,float h,float d,int color){}
    private record Prop(float at,List<Box> boxes){}
    @FunctionalInterface private interface Sink{void b(float x,float y,float z,float width,float height,float depth,int color);default void floor(float x,float y,float z,float w,float h,float d,int c){b(x,y,z,w,h,d,c);}}
    @FunctionalInterface private interface Model{void make(Sink sink);}
    private static final List<List<List<Prop>>> SETS=new ArrayList<>();
    static int rooms(long duration){return Math.max(6,Math.min(24,(int)(Math.max(120,Math.max(1,duration)*SPEED)/44)));}
    static double span(long duration){return Math.max(120,Math.max(1,duration)*SPEED)/rooms(duration);}
    static int room(long t,long duration){return Math.max(0,Math.min(rooms(duration)-1,(int)(Math.max(0,t)*SPEED/span(duration))));}
    static int chapter(int room,int count){return Math.max(0,Math.min(5,room*6/Math.max(1,count)));}
    private static int variant(int room,int count){int f=chapter(room,count),first=(int)Math.ceil(f*count/6.0);return Math.floorMod(room-first,4);}
    private static int shade(int c,double f){return 0xff000000|((int)(((c>>16)&255)*f)<<16)|((int)(((c>>8)&255)*f)<<8)|(int)((c&255)*f);}
    private static int blend(int a,int b,double f){f=Math.max(0,Math.min(1,f));return 0xff000000|((int)(((a>>16)&255)*(1-f)+((b>>16)&255)*f)<<16)|((int)(((a>>8)&255)*(1-f)+((b>>8)&255)*f)<<8)|(int)((a&255)*(1-f)+(b&255)*f);}
    private static int channel(Palette p,int c){return switch(c){case 0->p.sky;case 1->p.haze;case 2->p.ground;case 3->p.wall;default->p.accent;};}
    private static int color(long t,long duration,int c){
        double position=Math.max(0,t)*SPEED/span(duration);int r=room(t,duration),count=rooms(duration);
        Palette a=COLORS[chapter(r,count)],b=COLORS[chapter(Math.min(count-1,r+1),count)];double f=Math.max(0,Math.min(1,(position-r-.82)/.18));f=f*f*(3-2*f);
        return blend(channel(a,c),channel(b,c),f);
    }
    private static void b(Sink p,float x,float y,float z,float w,float h,float d,int c){if(w>0&&h>0&&d>0)p.b(x,y,z,w,h,d,c);}
    private static void obj(Sink p,float x,float y,float z,float w,float h,float d,int c){b(p,x-w/2,y,z-d/2,w,h,d,c);}
    private static void orb(Sink p,float x,float y,float z,float r,int c){for(int i=-2;i<=2;i++){float a=(float)Math.sqrt(1-i*i*.16)*r;obj(p,x,y+i*r*.38f,z,a*2,r*.39f,a*2,shade(c,.78+.055*(i+2)));}}
    private static void prop(List<Prop> set,float at,float x,float size,Model model){
        var boxes=new ArrayList<Box>();model.make((a,y,z,w,h,d,c)->boxes.add(new Box(x+a*size,FLOOR+y*size,z*size,w*size,h*size,d*size,c)));set.add(new Prop(at,List.copyOf(boxes)));
    }
    private static void tree(Sink p,int n){
        float h=2.3f+(n%3)*.48f;obj(p,0,0,0,.40f,h,.43f,WOOD);obj(p,.3f,.04f,0,.42f,.28f,.42f,WOOD);
        orb(p,0,h,0,.95f,LEAF);orb(p,.65f,h+.13f,.15f,.68f,0xff82a260);orb(p,-.57f,h-.15f,-.13f,.71f,shade(LEAF,.86));
        for(int j=0;j<2;j++)obj(p,-.56f+j*.90f,h-.70f,.1f,.09f,.58f,.09f,0xff8eaa6b);
    }
    private static void flowers(Sink p,int n){
        for(int i=-1;i<=1;i++){float x=i*.45f,h=.58f+(i+1)*.15f;obj(p,x,0,0,.09f,h,.09f,GREEN);orb(p,x,h,0,.23f,new int[]{PURPLE,GOLD,0xffd88ba6}[(i+n+4)%3]);obj(p,x+.11f,.24f,0,.28f,.08f,.13f,LEAF);}
        obj(p,0,.10f,0,1.55f,.11f,.37f,GREEN);
    }
    private static void stone(Sink p,int n){
        for(int i=0;i<3;i++)obj(p,.1f*(i%2),i*.30f,0,1.56f-i*.34f,.33f,1.34f-i*.26f,shade(STONE,.74+i*.10));
        obj(p,-.42f,.44f,.26f,.23f,.23f,.25f,LEAF);
    }
    private static void barrel(Sink p,float x,float z,int n){
        obj(p,x,0,z,.73f,.78f,.73f,WOOD);obj(p,x,.08f,z,.80f,.12f,.80f,INK);
        obj(p,x,.57f,z,.80f,.11f,.80f,INK);obj(p,x,.78f,z,.76f,.11f,.76f,CREAM);
    }
    private static void wagon(Sink p,int n){
        obj(p,0,.37f,0,1.83f,.17f,2.64f,WOOD);for(int j:new int[]{-1,1})for(int s:new int[]{-1,1}){obj(p,s*.98f,.04f,j*.85f,.28f,.62f,.62f,INK);obj(p,s*1.13f,.23f,j*.85f,.05f,.28f,.28f,WOOD);}
        for(int side:new int[]{-1,1})obj(p,side*.88f,.54f,0,.13f,.53f,2.51f,WOOD);
        obj(p,0,.54f,.98f,1.83f,.43f,.13f,WOOD);for(int i=-1;i<=1;i++)obj(p,i*.49f,.54f,.1f,.44f,.48f,.58f,GOLD);
        obj(p,0,.49f,-1.69f,.14f,.14f,1.2f,WOOD);
    }
    private static void arch(Sink p,int n){
        for(int s:new int[]{-1,1}){obj(p,s*1.23f,0,0,.42f,2.75f,.57f,STONE);obj(p,s*1.23f,2.75f,0,.58f,.24f,.65f,CREAM);}
        obj(p,0,2.99f,0,2.94f,.27f,.77f,STONE);obj(p,0,3.26f,0,2.30f,.19f,.72f,LEAF);
        for(int j=-1;j<=1;j++)orb(p,j*.72f,3.45f,0,.29f,GREEN);
    }
    private static void cottage(Sink p,int n){
        int roof=n%2==0?PURPLE:0xffb17069;obj(p,0,0,0,3.13f,.18f,2.7f,STONE);obj(p,0,.18f,0,2.90f,2.18f,2.41f,CREAM);
        for(int s:new int[]{-1,1}){obj(p,s*1.34f,.20f,-1.23f,.15f,2.12f,.09f,WOOD);obj(p,s*.77f,1.04f,-1.24f,.58f,.54f,.10f,0xff86bacb);obj(p,s*.77f,1.01f,-1.32f,.07f,.60f,.07f,WOOD);}
        obj(p,0,.18f,-1.26f,.58f,1.20f,.11f,WOOD);obj(p,0,2.15f,-1.24f,2.78f,.15f,.10f,WOOD);
        for(int i=0;i<4;i++)obj(p,0,2.36f+i*.21f,0,3.35f-i*.57f,.23f,2.85f-i*.24f,roof);
        obj(p,1.02f,2.81f,.35f,.32f,.89f,.34f,STONE);obj(p,1.02f,3.70f,.35f,.43f,.12f,.42f,CREAM);
    }
    private static void market(Sink p,int n){
        obj(p,0,0,0,2.72f,.17f,2.04f,WOOD);obj(p,0,.17f,-.41f,2.36f,.71f,1.05f,WOOD);obj(p,0,.88f,-.41f,2.53f,.14f,1.20f,CREAM);
        for(int s:new int[]{-1,1})for(float z:new float[]{-.83f,.74f})obj(p,s*1.15f,.17f,z,.15f,2.27f,.15f,WOOD);
        for(int i=-2;i<=2;i++)obj(p,i*.53f,2.44f,0,.55f,.17f,1.94f,(i+n)%2==0?PURPLE:CREAM);
        for(int j=-1;j<=1;j++)orb(p,j*.63f,1.17f,-.38f,.23f,new int[]{GOLD,0xffdc867c,GREEN}[(j+n+4)%3]);
    }
    private static void tavern(Sink p,int n){
        // Timbered inn with deep porch, warm amber windows and a hanging painted duck sign.
        obj(p,0,0,0,5.3f,.22f,3.65f,STONE);obj(p,0,.22f,.25f,4.6f,2.72f,3.08f,0xffb59a78);
        for(int j=-2;j<=2;j++)obj(p,j*1.08f,.22f,-1.32f,.18f,2.72f,.10f,WOOD);
        obj(p,0,1.66f,-1.36f,4.6f,.15f,.10f,WOOD);obj(p,0,.22f,-1.36f,.91f,1.48f,.12f,INK);
        for(int s:new int[]{-1,1}){obj(p,s*1.36f,1.10f,-1.38f,.92f,.71f,.09f,GOLD);obj(p,s*1.36f,1.08f,-1.45f,.09f,.75f,.07f,WOOD);obj(p,s*2.20f,.22f,-2.22f,.20f,2.08f,.20f,WOOD);}
        obj(p,0,2.30f,-1.89f,4.83f,.20f,1.64f,0xff78584d);
        for(int j=0;j<4;j++)obj(p,0,2.94f+j*.26f,.24f,5.0f-j*.61f,.27f,3.44f-j*.20f,0xff736057);
        obj(p,1.97f,3.32f,.53f,.43f,1.1f,.43f,STONE);
        obj(p,1.94f,2.22f,-2.20f,.09f,.57f,.09f,INK);obj(p,1.94f,1.71f,-2.20f,.91f,.61f,.16f,WOOD);
        obj(p,1.94f,1.93f,-2.30f,.64f,.34f,.06f,GOLD);obj(p,2.15f,2.20f,-2.32f,.20f,.20f,.06f,WHITE);obj(p,2.30f,2.19f,-2.34f,.13f,.085f,.06f,0xffe89a58);
        barrel(p,-1.42f,-2.13f,n);barrel(p,-.62f,-2.16f,n+1);
    }
    private static void tavernTable(Sink p,int n){
        for(int s:new int[]{-1,1})for(float z:new float[]{-.7f,.7f})obj(p,s*.91f,0,z,.20f,.77f,.20f,WOOD);
        obj(p,0,.77f,0,2.43f,.18f,1.78f,CREAM);
        for(int s:new int[]{-1,1}){obj(p,s*1.32f,.35f,0,.34f,.16f,1.81f,WOOD);for(float z:new float[]{-.70f,.70f})obj(p,s*1.32f,0,z,.20f,.35f,.20f,WOOD);}
        for(int j=-1;j<=1;j++){obj(p,j*.57f,.95f,-.22f,.28f,.25f,.27f,0xffb88e66);obj(p,j*.57f,.97f,-.36f,.25f,.05f,.06f,CREAM);}
        obj(p,.36f,.95f,.24f,.51f,.07f,.52f,WHITE);orb(p,.36f,1.05f,.24f,.16f,GOLD);
    }
    private static void bridge(Sink p,int n){
        obj(p,0,0,0,3.75f,.25f,2.87f,STONE);for(int s:new int[]{-1,1}){obj(p,s*1.60f,.25f,0,.18f,.72f,2.82f,WOOD);for(int j=-1;j<=1;j++)obj(p,s*1.60f,.25f,j*.88f,.24f,.88f,.24f,WOOD);}
        for(int j=-2;j<=2;j++)obj(p,0,.25f,j*.52f,3.56f,.05f,.08f,shade(STONE,.82));
    }
    private static void tower(Sink p,int n){
        // Tall cylindrical-looking stone shaft with a purple storybook conical roof.
        obj(p,0,0,0,2.62f,.52f,2.62f,STONE);
        for(int i=0;i<7;i++){float w=2.08f-i*.035f;obj(p,0,.52f+i*.64f,0,w,.65f,w,shade(STONE,.83+(i%3)*.055));if(i%2==0)obj(p,-.52f,.61f+i*.64f,-w/2-.025f,.28f,.18f,.06f,shade(STONE,.72));}
        obj(p,0,5.00f,0,2.86f,.24f,2.86f,WOOD);obj(p,0,5.24f,0,2.66f,1.56f,2.61f,CREAM);
        for(int s:new int[]{-1,1}){obj(p,s*.93f,5.33f,-1.32f,.18f,1.38f,.09f,WOOD);obj(p,s*.57f,5.84f,-1.36f,.59f,.61f,.13f,0xff7ea4b6);}
        obj(p,0,5.30f,-1.36f,.62f,1.06f,.15f,INK);obj(p,0,5.19f,-1.56f,1.56f,.21f,.48f,WOOD);
        for(int i=0;i<6;i++){float w=3.05f-i*.44f;obj(p,0,6.80f+i*.35f,0,w,.36f,w,shade(PURPLE,.73+i*.07));}
        obj(p,0,8.90f,0,.11f,.56f,.11f,GOLD);obj(p,.31f,9.25f,0,.61f,.29f,.12f,PURPLE);
        // Tall, slender golden ribbon down one side is a visual cue, not a moving light strip.
        for(int i=0;i<9;i++){float x=.69f+(i%3-1)*.15f;obj(p,x,5.12f-i*.43f,-1.42f+i*.025f,.14f,.46f,.16f,GOLD);}
    }
    private static void castle(Sink p,int n){
        obj(p,0,0,0,4.7f,.36f,3.5f,STONE);obj(p,0,.36f,0,3.76f,2.85f,2.58f,CREAM);
        for(int s:new int[]{-1,1}){obj(p,s*2.05f,.36f,.4f,1.1f,3.87f,1.19f,STONE);for(int i=0;i<4;i++){float w=1.48f-i*.28f;obj(p,s*2.05f,4.23f+i*.30f,.4f,w,.31f,w,PURPLE);}}
        for(int j=-2;j<=2;j++)obj(p,j*.73f,3.21f,0,.37f,.34f,1.90f,CREAM);
        obj(p,0,.36f,-1.32f,1.03f,1.67f,.10f,INK);for(int s:new int[]{-1,1})obj(p,s*1.22f,1.49f,-1.33f,.45f,.56f,.10f,0xff84aec3);
        obj(p,0,3.21f,0,1.51f,1.28f,1.43f,CREAM);for(int i=0;i<4;i++){float w=1.84f-i*.37f;obj(p,0,4.49f+i*.31f,0,w,.32f,w,PURPLE);}
    }
    private static void boat(Sink p,int n){
        obj(p,0,-.14f,0,1.44f,.29f,3.1f,WOOD);obj(p,0,.15f,0,1.72f,.19f,3.44f,CREAM);
        for(int side:new int[]{-1,1})obj(p,side*.78f,.33f,0,.12f,.26f,2.84f,WOOD);
        obj(p,0,.33f,-.77f,1.34f,.11f,.33f,WOOD);obj(p,0,.33f,.77f,1.34f,.11f,.33f,WOOD);
        obj(p,0,.33f,0,.30f,.13f,.33f,CREAM);lantern(p,0,.50f,0,.41f);
        for(int s:new int[]{-1,1})obj(p,s*.94f,.31f,0,.86f,.07f,.13f,WOOD);
    }
    private static void lantern(Sink p,float x,float y,float z,float s){
        obj(p,x,y,z,s*.77f,s*.14f,s*.77f,0xffc68c56);obj(p,x,y+s*.14f,z,s,s*.85f,s,0xffffdd8e);obj(p,x,y+s*.99f,z,s*.77f,s*.12f,s*.77f,0xffc68c56);
        obj(p,x,y+s*.43f,z-s*.51f,s*.47f,s*.13f,.03f,0xffe3a860);
    }
    private static void lanternPost(Sink p,int n){
        obj(p,0,0,0,.17f,2.58f,.17f,WOOD);obj(p,0,2.58f,0,.80f,.11f,.14f,WOOD);
        lantern(p,-.36f,2.03f,0,.46f);lantern(p,.36f,2.03f,0,.46f);
        flowers(p,n);
    }
    private static final int RAPUNZEL_GOWN=0xffae78c3,PASCAL_GREEN=0xff91bd54;
    private static void rapunzel(Sink p,int n){
        // Small distinctive lavender gown, gold hair and balcony-facing face.
        obj(p,0,0,0,.68f,.88f,.58f,RAPUNZEL_GOWN);obj(p,0,.88f,0,.43f,.51f,.40f,0xffc398d4);
        for(int s:new int[]{-1,1}){obj(p,s*.28f,.91f,0,.16f,.38f,.20f,0xffd6a8e0);obj(p,s*.32f,.87f,-.06f,.15f,.16f,.20f,0xffffd5b6);}
        obj(p,0,1.39f,0,.42f,.48f,.40f,0xffffd5b6);obj(p,0,1.74f,.02f,.48f,.16f,.47f,GOLD);
        obj(p,-.22f,1.41f,.02f,.14f,.42f,.42f,GOLD);obj(p,.23f,1.31f,.03f,.16f,.53f,.42f,GOLD);
        for(int j=0;j<4;j++)obj(p,.24f+.035f*j,1.24f-j*.23f,.04f,.12f,.24f,.15f,GOLD);
        for(int side:new int[]{-1,1})obj(p,side*.10f,1.60f,-.21f,.045f,.055f,.03f,INK);
    }
    private static void pascal(Sink p,int n){
        obj(p,0,0,0,1.55f,.38f,.66f,WOOD);obj(p,0,.38f,0,.49f,.33f,.38f,PASCAL_GREEN);
        obj(p,.25f,.52f,-.10f,.40f,.35f,.39f,PASCAL_GREEN);
        obj(p,.33f,.70f,-.31f,.13f,.14f,.08f,WHITE);obj(p,.36f,.73f,-.35f,.06f,.07f,.035f,INK);
        for(int j=0;j<3;j++)obj(p,-.27f-j*.14f,.42f+j*.06f,0,.18f,.15f,.15f,PASCAL_GREEN);
        for(int j=-1;j<=1;j++)obj(p,j*.18f,.38f,-.21f,.12f,.13f,.16f,0xff6e9840);
    }
    private static void waterfall(Sink p,int n){
        for(int j=0;j<4;j++){float w=4.1f-j*.66f;obj(p,0,j*.66f,0,w,.70f,2.08f,shade(STONE,.72+j*.07));}
        obj(p,.25f,.17f,-1.16f,1.32f,2.50f,.15f,0xff6caec6);obj(p,.14f,.18f,-1.28f,.28f,2.41f,.07f,0xffa9d9de);
        obj(p,0,.03f,-1.63f,3.8f,.12f,1.36f,0xff6f9db2);obj(p,.02f,.16f,-1.62f,1.65f,.10f,.58f,0xffc1e2de);
        for(int s:new int[]{-1,1})obj(p,s*1.50f,.41f,-.75f,.48f,.38f,.58f,LEAF);
    }
    private static void fountain(Sink p,int n){
        for(int j=0;j<3;j++)obj(p,0,j*.13f,0,3.04f-j*.38f,.14f,2.71f-j*.31f,STONE);
        obj(p,0,.38f,0,2.18f,.075f,1.96f,0xff70acc2);obj(p,0,.44f,0,.44f,.74f,.44f,CREAM);obj(p,0,1.16f,0,1.05f,.13f,1.05f,STONE);
        obj(p,0,1.29f,0,.09f,.65f,.09f,0xffb9e2e7);
        for(int j=-1;j<=1;j++)obj(p,j*.5f,.64f,.41f,.08f,.41f,.09f,0xffb9e2e7);
    }
    private static void villageGate(Sink p,int n){
        for(int side:new int[]{-1,1}){obj(p,side*1.35f,0,0,.42f,2.80f,.53f,WOOD);obj(p,side*1.35f,2.80f,0,.72f,.17f,.74f,GOLD);}
        obj(p,0,2.97f,0,3.0f,.21f,.47f,WOOD);
        for(int j=-2;j<=2;j++)obj(p,j*.55f,2.48f,-.06f,.33f,.46f,.08f,(j+n)%2==0?PURPLE:GOLD);
        obj(p,0,3.18f,0,1.52f,.18f,.51f,CREAM);
    }
    private static void hearth(Sink p,int n){
        obj(p,0,0,0,3.4f,.17f,2.7f,STONE);obj(p,0,.17f,.32f,3.10f,2.48f,.96f,0xff775747);
        for(int side:new int[]{-1,1})obj(p,side*1.08f,.17f,-.38f,.57f,1.45f,.54f,STONE);
        obj(p,0,1.62f,-.38f,2.71f,.26f,.61f,STONE);obj(p,0,.20f,-.42f,1.45f,1.38f,.07f,INK);
        for(int j=-1;j<=1;j++){obj(p,j*.33f,.28f,-.55f,.24f,.48f+(j+1)*.14f,.26f,0xffe59754);obj(p,j*.33f,.28f,-.69f,.12f,.25f,.05f,GOLD);}
        obj(p,0,1.88f,-.42f,3.03f,.14f,.75f,WOOD);barrel(p,-1.18f,-1.05f,n);
    }
    private static void tavernStage(Sink p,int n){
        obj(p,0,.08f,0,3.9f,.28f,2.9f,WOOD);for(int j=-2;j<=2;j++)obj(p,j*.67f,.37f,0,.65f,.05f,2.77f,shade(WOOD,.82+j*.04));
        for(int side:new int[]{-1,1}){obj(p,side*1.70f,.36f,.79f,.18f,2.43f,.18f,WOOD);obj(p,side*1.43f,.44f,.52f,.56f,1.54f,.16f,0xff934e65);lantern(p,side*1.55f,1.84f,-.60f,.39f);}
        obj(p,0,2.79f,.79f,3.45f,.15f,.22f,CREAM);
        obj(p,0,.36f,-.15f,.65f,.57f,.78f,0xffb18b60);obj(p,.6f,.38f,-.29f,.45f,.41f,.54f,INK);
    }
    private static void canyon(Sink p,int n){
        for(int j=0;j<4;j++){float w=4.0f-j*.7f;obj(p,0,j*.67f,0,w,.71f,2.7f-j*.35f,shade(0xffa08672,.72+j*.07));}
        obj(p,-.81f,.28f,-1.4f,.67f,1.12f,.70f,0xff806e66);obj(p,.75f,.10f,-1.55f,.84f,.54f,.91f,STONE);
        obj(p,0,.08f,-1.9f,3.2f,.08f,.70f,0xff8db5bd);
    }
    private static void dam(Sink p,int n){
        obj(p,0,0,0,4.0f,.22f,2.5f,STONE);
        for(int j=-2;j<=2;j++){obj(p,j*.70f,.22f,0,.61f,2.12f,.32f,WOOD);obj(p,j*.70f,.37f,-.24f,.17f,1.72f,.17f,shade(WOOD,.76));}
        for(int j=0;j<2;j++)obj(p,0,.53f+j*1.32f,-.26f,3.74f,.19f,.24f,CREAM);
        obj(p,0,.16f,-.88f,3.38f,.11f,1.22f,0xff6e9fb1);obj(p,.3f,.24f,-1.06f,1.47f,.06f,.46f,0xffaad6df);
    }
    private static void dock(Sink p,int n){
        obj(p,0,0,0,3.30f,.16f,3.44f,WOOD);
        for(int j=-2;j<=2;j++)obj(p,0,.16f,j*.62f,3.24f,.045f,.05f,shade(WOOD,.72));
        for(int side:new int[]{-1,1})for(int j=-1;j<=1;j++){obj(p,side*1.45f,.02f,j*1.24f,.20f,.52f,.20f,WOOD);obj(p,side*1.45f,.54f,j*1.24f,.29f,.11f,.29f,CREAM);}
        lantern(p,-1.23f,.67f,-1.1f,.44f);
    }
    private static void reeds(Sink p,int n){
        for(int j=-2;j<=2;j++){float x=j*.35f,h=.56f+(j*j%3)*.35f;obj(p,x,0,0,.11f,h,.10f,LEAF);obj(p,x,h,0,.17f,.17f,.17f,0xff936f4e);}
        for(int j=-1;j<=1;j++)obj(p,j*.55f,.02f,.48f,.42f,.07f,.39f,GREEN);
    }
    private static List<Prop> build(int f,int v){
        var set=new ArrayList<Prop>();float a=.14f+v*.019f,b=.46f-v*.017f,c=.78f+v*.014f;
        // Each chapter has a true story arc; iconic landmarks/actors are
        // placed in exactly one absolute room variant, not repeated on both sides.
        switch(f){
            case 0->{
                switch(v){
                    case 0->{prop(set,a,-5.6f,1.25f,p->tree(p,0));prop(set,b,6.2f,1.23f,p->waterfall(p,0));prop(set,c,-5.8f,1.27f,p->{tower(p,0);rapunzel((x,y,z,w,h,d,col)->p.b(x*.55f,y*.55f+5.18f,z*.55f-1.66f,w*.55f,h*.55f,d*.55f,col),0);});}
                    case 1->{prop(set,a,5.9f,1.35f,p->waterfall(p,1));prop(set,b,-5.5f,1.35f,p->pascal(p,1));prop(set,c,6.5f,1.22f,p->bridge(p,1));}
                    case 2->{prop(set,a,-6.2f,1.35f,p->arch(p,2));prop(set,b,6.6f,1.31f,p->tree(p,2));prop(set,c,-5.9f,1.25f,p->flowers(p,2));}
                    default->{prop(set,a,6.0f,1.26f,p->bridge(p,3));prop(set,b,-6.8f,1.28f,p->tree(p,3));prop(set,c,5.8f,1.22f,p->waterfall(p,3));}
                }
            }
            case 1->{
                switch(v){
                    case 0->{prop(set,a,-5.9f,1.31f,p->cottage(p,0));prop(set,b,6.2f,1.27f,p->market(p,0));prop(set,c,-5.8f,1.22f,p->villageGate(p,0));}
                    case 1->{prop(set,a,5.9f,1.33f,p->fountain(p,1));prop(set,b,-5.7f,1.31f,p->market(p,1));prop(set,c,6.3f,1.24f,p->wagon(p,1));}
                    case 2->{prop(set,a,-6.2f,1.33f,p->market(p,2));prop(set,b,6.0f,1.25f,p->wagon(p,2));prop(set,c,-6.4f,1.29f,p->cottage(p,2));}
                    default->{prop(set,a,6.4f,1.28f,p->villageGate(p,3));prop(set,b,-5.9f,1.31f,p->fountain(p,3));prop(set,c,5.8f,1.27f,p->market(p,3));}
                }
            }
            case 2->{
                switch(v){
                    case 0->{prop(set,a,-6.9f,1.35f,p->tavern(p,0));prop(set,b,5.3f,1.30f,p->tavernTable(p,0));prop(set,c,-5.6f,1.24f,p->hearth(p,0));}
                    case 1->{prop(set,a,6.9f,1.37f,p->tavernStage(p,1));prop(set,b,-5.5f,1.31f,p->tavernTable(p,1));prop(set,c,5.7f,1.24f,p->{barrel(p,-.8f,0,0);barrel(p,0,.3f,1);barrel(p,.8f,-.1f,2);});}
                    case 2->{prop(set,a,-6.1f,1.34f,p->hearth(p,2));prop(set,b,7.1f,1.37f,p->tavernStage(p,2));prop(set,c,-5.7f,1.25f,p->tavernTable(p,2));}
                    default->{prop(set,a,6.5f,1.33f,p->tavernTable(p,3));prop(set,b,-5.6f,1.36f,p->hearth(p,3));prop(set,c,5.9f,1.24f,p->wagon(p,3));}
                }
            }
            case 3->{
                switch(v){
                    case 0->{prop(set,a,-6.1f,1.34f,p->canyon(p,0));prop(set,b,6.2f,1.29f,p->dam(p,0));prop(set,c,-5.6f,1.30f,p->bridge(p,0));}
                    case 1->{prop(set,a,6.4f,1.39f,p->waterfall(p,1));prop(set,b,-5.7f,1.27f,p->canyon(p,1));prop(set,c,6.3f,1.29f,p->tree(p,1));}
                    case 2->{prop(set,a,-6.2f,1.35f,p->dam(p,2));prop(set,b,6.5f,1.29f,p->bridge(p,2));prop(set,c,-5.9f,1.31f,p->waterfall(p,2));}
                    default->{prop(set,a,6.0f,1.37f,p->bridge(p,3));prop(set,b,-6.4f,1.35f,p->canyon(p,3));prop(set,c,6.1f,1.30f,p->tree(p,3));}
                }
            }
            case 4->{
                switch(v){
                    case 0->{prop(set,a,-7.1f,1.32f,p->castle(p,0));prop(set,b,5.8f,1.27f,p->fountain(p,0));prop(set,c,-5.9f,1.30f,p->villageGate(p,0));}
                    case 1->{prop(set,a,7.1f,1.35f,p->villageGate(p,1));prop(set,b,-5.8f,1.29f,p->cottage(p,1));prop(set,c,5.9f,1.27f,p->lanternPost(p,1));}
                    case 2->{prop(set,a,-6.2f,1.30f,p->market(p,2));prop(set,b,7.1f,1.33f,p->fountain(p,2));prop(set,c,-5.7f,1.30f,p->villageGate(p,2));}
                    default->{prop(set,a,6.8f,1.35f,p->fountain(p,3));prop(set,b,-5.7f,1.31f,p->market(p,3));prop(set,c,6.1f,1.27f,p->lanternPost(p,3));}
                }
            }
            default->{
                switch(v){
                    case 0->{prop(set,a,-6.4f,1.35f,p->boat(p,0));prop(set,b,6.2f,1.28f,p->dock(p,0));prop(set,c,-7.5f,1.38f,p->reeds(p,0));}
                    case 1->{prop(set,a,6.3f,1.33f,p->dock(p,1));prop(set,b,-7.3f,1.32f,p->boat(p,1));prop(set,c,6.1f,1.31f,p->bridge(p,1));}
                    case 2->{prop(set,a,-6.2f,1.30f,p->lanternPost(p,2));prop(set,b,6.6f,1.38f,p->boat(p,2));prop(set,c,-7.2f,1.32f,p->dock(p,2));}
                    default->{prop(set,a,6.3f,1.35f,p->boat(p,3));prop(set,b,-6.1f,1.33f,p->reeds(p,3));prop(set,c,7.2f,1.33f,p->dock(p,3));}
                }
            }
        }
        // Asymmetric miniature details pass at the roadside where a narrow ride
        // room can still see them. They stay outside the note corridor.
        prop(set,.28f+v*.017f,(v%2==0?-1:1)*3.03f,.85f,p->{if(f==0||f==3)flowers(p,v);else if(f==2)barrel(p,0,0,v);else lanternPost(p,v);});
        prop(set,.65f-v*.017f,(v%2==0?1:-1)*3.08f,.85f,p->{if(f==1||f==4)barrel(p,0,0,v);else if(f==5)lanternPost(p,v);else stone(p,v);});
        return List.copyOf(set);
    }
    static {for(int f=0;f<6;f++){var variants=new ArrayList<List<Prop>>();for(int v=0;v<4;v++)variants.add(build(f,v));SETS.add(List.copyOf(variants));}}
    private static void clip(Sink p,float x,float y,float z,float w,float h,float d,int color){
        float lo=Math.max(NEAR,z),hi=Math.min(FAR,z+d);if(hi<=lo||w<=0||h<=0)return;
        if(y+h<=FLOOR+.06f||y>=3.40f||x+w<=-LANE||x>=LANE){p.b(x,y,lo,w,h,hi-lo,color);return;}
        if(x< -LANE)p.b(x,y,lo,-LANE-x,h,hi-lo,color);
        if(x+w>LANE)p.b(LANE,y,lo,x+w-LANE,h,hi-lo,color);
    }
    private static void scenery(long time,long duration,boolean extreme,Sink target){
        int count=rooms(duration);double span=span(duration),travel=Math.min(Math.max(0,time)*SPEED,count*span-.05);
        int first=Math.max(0,(int)Math.floor((travel+NEAR)/span)),last=Math.min(count-1,(int)Math.floor((travel+FAR)/span));
        Sink p=new Sink(){public void b(float x,float y,float z,float w,float h,float d,int c){clip(target,x,y,z,w,h,d,c);}public void floor(float x,float y,float z,float w,float h,float d,int c){float lo=Math.max(NEAR,z),hi=Math.min(FAR,z+d);if(hi>lo&&w>0&&h>0)target.floor(x,y,lo,w,h,hi-lo,c);}};
        for(int index=first;index<=last;index++){
            int f=chapter(index,count),v=variant(index,count);float start=(float)(index*span-travel),roomLength=(float)span;
            for(Prop prop:SETS.get(f).get(v)){
                float at=start+prop.at*roomLength;for(Box q:prop.boxes){float k=extreme?1.08f:1f;p.b(q.x*k,FLOOR+(q.y-FLOOR)*k,at+q.z,q.w*k,q.h*k,q.d,q.color);}
            }
            // The inn has a timbered veranda on one side and warm doorway edges.
            // Other scenes have open roadside banks, not an opaque interior box.
            if(f==2){
                float x=v%2==0?-10.9f:8.9f;Palette a=COLORS[f];
                p.floor(x,FLOOR,start,2.0f,.19f,roomLength,a.wall);
                p.b(x,FLOOR+3.1f,start,2.0f,.16f,roomLength,WOOD);
                for(int j=0;j<3;j++)p.b(x+.84f,FLOOR,start+(j+.2f)*roomLength/3,.20f,3.1f,.20f,WOOD);
            }else if(f==5){
                // River beside the deck, stone banks and floating little warm lanterns.
                for(int side:new int[]{-1,1}){float left=side<0?-13.5f:3.0f;p.floor(left,FLOOR+.014f,start,10.5f,.025f,roomLength,0xff6e97b0);
                    p.floor(side<0?-2.96f:2.56f,FLOOR+.025f,start,.40f,.12f,roomLength,STONE);}
                for(int j=0;j<5;j++){float x=(j%2==0?-1:1)*(4.1f+j*.88f),z=start+(j+.3f)*roomLength/5,y=FLOOR+4.15f+(j%3)*.63f+(float)Math.sin(time/2600.0+j)*.13f;
                    lantern((xx,yy,zz,w,h,d,col)->p.b(xx,yy,zz,w,h,d,col),x,y,z,.39f+(j%2)*.14f);}
            }

        }
    }
    static void draw3D(RideScenery3D.Boxes target,long time,long duration,boolean extreme,double ignoredPulse){
        float width=extreme?15f:12.3f,rear=-19f,far=53.1f,depth=far-rear;
        int sky=color(time,duration,0),haze=color(time,duration,1),ground=color(time,duration,2);
        target.floor(-width,FLOOR-.18f,rear,2*width,.17f,depth,ground);
        for(int side:SIDES)target.floor(side<0?-width:LANE,FLOOR-.018f,rear,width-LANE,.018f,depth,shade(ground,.89));
        for(int j=0;j<4;j++){float y=FLOOR+j*3.7f;int c=blend(haze,sky,j/3.0);target.add(-width-.09f,y,rear,.08f,3.71f,depth,c);target.add(width+.01f,y,rear,.08f,3.71f,depth,c);target.add(-width,y,far,2*width,3.71f,.08f,c);target.add(-width,y,rear-.09f,2*width,3.71f,.08f,c);}
        target.add(-width,FLOOR+14.9f,rear,2*width,.08f,depth,sky);
        int f=chapter(room(time,duration),rooms(duration));
        RideTangledWorld.draw3D(f,target,time,width);
        scenery(time,duration,extreme,new Sink(){public void b(float x,float y,float z,float w,float h,float d,int c){target.add(x,y,z,w,h,d,c);}public void floor(float x,float y,float z,float w,float h,float d,int c){target.floor(x,y,z,w,h,d,c);}});
    }
    static void draw2D(RideScenery.Paint target,int w,int h,long time,long duration,double ignoredPulse){
        if(w<12||h<12)return;RideScenery.Paint p=(x,y,bw,bh,c)->{int l=Math.max(0,x),t=Math.max(0,y),r=Math.min(w,x+bw),b=Math.min(h,y+bh);if(r>l&&b>t)target.rect(l,t,r-l,b-t,c);};
        int cx=w/2,hy=h*35/100,sky=color(time,duration,0),haze=color(time,duration,1),floor=color(time,duration,2),wall=color(time,duration,3);
        for(int i=0;i<16;i++){int y=i*hy/16,y2=(i+1)*hy/16;p.rect(0,y,w,y2-y,blend(sky,haze,i/15.0));}
        p.rect(0,hy,w,h-hy,floor);for(int i=0;i<10;i++){int y=hy+(h-hy)*i*i/100,y2=hy+(h-hy)*(i+1)*(i+1)/100;p.rect(0,y,w,y2-y,blend(floor,shade(floor,.73),i/11.0));}
        int f=chapter(room(time,duration),rooms(duration));
        RideTangledWorld.draw2D(f,p,w,h,time);
        var boxes=new ArrayList<Box>();
        scenery(time,duration,false,new Sink(){public void b(float x,float y,float z,float bw,float bh,float d,int c){boxes.add(new Box(x,y,z,bw,bh,d,c));}public void floor(float x,float y,float z,float bw,float bh,float d,int c){}});
        boxes.sort(Comparator.comparingDouble((Box q)->-(q.z+q.d*.5)));
        int nearY=h*78/100;double max=Math.min(w*.45,h*.69),unit=Math.min(w*.058,h*.10);
        for(Box q:boxes){
            if(q.z+q.d<-.4)continue;
            double progress=1-Math.max(0,Math.min(1,(q.z+1)/49d)),k=.035+.965*progress*progress,
                   back=1-Math.max(0,Math.min(1,(q.z+q.d+1)/49d)),k2=.035+.965*back*back;
            double s=unit*(.12+1.13*k),s2=unit*(.12+1.13*k2);
            int side=q.x+q.w*.5f<0?-1:1,edge=(int)Math.ceil(max*(.055+1.02*k))+2,edge2=(int)Math.ceil(max*(.055+1.02*k2))+2;
            int x=(int)Math.round(cx+side*(edge+s*.9)+(q.x-side*3.0)*s),X=x+Math.max(1,(int)Math.round(q.w*s));
            int x2=(int)Math.round(cx+side*(edge2+s2*.9)+(q.x-side*3.0)*s2),X2=x2+Math.max(1,(int)Math.round(q.w*s2));
            double base=hy+(nearY-hy)*k,base2=hy+(nearY-hy)*k2;
            int y=(int)Math.round(base-(q.y-FLOOR+q.h)*s),Y=(int)Math.round(base-(q.y-FLOOR)*s);
            int y2=(int)Math.round(base2-(q.y-FLOOR+q.h)*s2),Y2=(int)Math.round(base2-(q.y-FLOOR)*s2);
            final int bound=cx+side*edge;
            RideScenery.Paint clipped=(xx,yy,bw,bh,c)->{int l=side<0?xx:Math.max(xx,bound),r=side<0?Math.min(xx+bw,bound):xx+bw;if(r>l)p.rect(l,yy,r-l,bh,c);};
            if(side>0&&x2<x)clipped.rect(x2,Math.min(y,y2),x-x2,Math.max(Y,Y2)-Math.min(y,y2),shade(q.color,.74));
            else if(side<0&&X2>X)clipped.rect(X,Math.min(y,y2),X2-X,Math.max(Y,Y2)-Math.min(y,y2),shade(q.color,.74));
            if(y>y2)clipped.rect(Math.min(x,x2),y2,Math.max(X,X2)-Math.min(x,x2),y-y2,shade(q.color,1.06));
            clipped.rect(x,y,Math.max(1,X-x),Math.max(1,Y-y),q.color);
        }

    }
}
