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
    private static List<Prop> build(int f,int v){
        var set=new ArrayList<Prop>();float a=.14f+v*.019f,b=.46f-v*.017f,c=.78f+v*.014f;
        // Story-specific full compositions rather than repeating mirrored trees or cottages.
        switch(f){
            case 0->{
                switch(v){
                    case 0->{prop(set,a,-5.6f,1.25f,p->tree(p,0));prop(set,b,6.4f,1.23f,p->arch(p,0));prop(set,c,-5.8f,1.27f,p->tower(p,0));}
                    case 1->{prop(set,a,5.6f,1.25f,p->tree(p,1));prop(set,b,-5.8f,1.35f,p->tower(p,1));prop(set,c,6.5f,1.22f,p->bridge(p,1));}
                    case 2->{prop(set,a,-6.2f,1.35f,p->arch(p,2));prop(set,b,6.6f,1.31f,p->tree(p,2));prop(set,c,-5.9f,1.25f,p->tower(p,2));}
                    default->{prop(set,a,6.0f,1.26f,p->tower(p,3));prop(set,b,-6.8f,1.28f,p->tree(p,3));prop(set,c,5.8f,1.22f,p->arch(p,3));}
                }
            }
            case 1->{
                switch(v){
                    case 0->{prop(set,a,-5.9f,1.31f,p->cottage(p,0));prop(set,b,6.2f,1.27f,p->market(p,0));prop(set,c,-5.8f,1.22f,p->wagon(p,0));}
                    case 1->{prop(set,a,5.9f,1.33f,p->cottage(p,1));prop(set,b,-5.7f,1.31f,p->market(p,1));prop(set,c,6.3f,1.24f,p->arch(p,1));}
                    case 2->{prop(set,a,-6.2f,1.33f,p->market(p,2));prop(set,b,6.0f,1.25f,p->wagon(p,2));prop(set,c,-6.4f,1.29f,p->cottage(p,2));}
                    default->{prop(set,a,6.4f,1.28f,p->cottage(p,3));prop(set,b,-5.9f,1.31f,p->arch(p,3));prop(set,c,5.8f,1.27f,p->market(p,3));}
                }
            }
            case 2->{
                // The song-specific inn sequence: warm timbered buildings, long tables, barrels.
                switch(v){
                    case 0->{prop(set,a,-6.9f,1.35f,p->tavern(p,0));prop(set,b,5.3f,1.30f,p->tavernTable(p,0));prop(set,c,-5.6f,1.24f,p->{barrel(p,-.75f,0,0);barrel(p,.03f,.32f,1);barrel(p,.78f,-.15f,2);});}
                    case 1->{prop(set,a,6.9f,1.37f,p->tavern(p,1));prop(set,b,-5.5f,1.31f,p->tavernTable(p,1));prop(set,c,5.7f,1.24f,p->wagon(p,1));}
                    case 2->{prop(set,a,-6.1f,1.34f,p->tavernTable(p,2));prop(set,b,7.1f,1.37f,p->tavern(p,2));prop(set,c,-5.7f,1.25f,p->{barrel(p,-.7f,-.2f,2);barrel(p,.15f,.24f,3);barrel(p,.89f,.1f,0);});}
                    default->{prop(set,a,6.5f,1.33f,p->tavern(p,3));prop(set,b,-5.6f,1.36f,p->tavernTable(p,3));prop(set,c,5.9f,1.24f,p->market(p,3));}
                }
            }
            case 3->{
                switch(v){
                    case 0->{prop(set,a,-6.1f,1.34f,p->tower(p,0));prop(set,b,6.2f,1.29f,p->tree(p,0));prop(set,c,-5.6f,1.30f,p->bridge(p,0));}
                    case 1->{prop(set,a,6.4f,1.39f,p->tower(p,1));prop(set,b,-5.7f,1.27f,p->arch(p,1));prop(set,c,6.3f,1.29f,p->tree(p,1));}
                    case 2->{prop(set,a,-6.2f,1.35f,p->tree(p,2));prop(set,b,6.5f,1.29f,p->tower(p,2));prop(set,c,-5.9f,1.31f,p->bridge(p,2));}
                    default->{prop(set,a,6.0f,1.37f,p->bridge(p,3));prop(set,b,-6.4f,1.35f,p->tower(p,3));prop(set,c,6.1f,1.30f,p->tree(p,3));}
                }
            }
            case 4->{
                switch(v){
                    case 0->{prop(set,a,-7.1f,1.32f,p->castle(p,0));prop(set,b,5.8f,1.27f,p->market(p,0));prop(set,c,-5.9f,1.30f,p->cottage(p,0));}
                    case 1->{prop(set,a,7.1f,1.35f,p->castle(p,1));prop(set,b,-5.8f,1.29f,p->cottage(p,1));prop(set,c,5.9f,1.27f,p->lanternPost(p,1));}
                    case 2->{prop(set,a,-6.2f,1.30f,p->market(p,2));prop(set,b,7.1f,1.33f,p->castle(p,2));prop(set,c,-5.7f,1.30f,p->bridge(p,2));}
                    default->{prop(set,a,6.8f,1.35f,p->castle(p,3));prop(set,b,-5.7f,1.31f,p->market(p,3));prop(set,c,6.1f,1.27f,p->cottage(p,3));}
                }
            }
            default->{
                switch(v){
                    case 0->{prop(set,a,-6.4f,1.35f,p->boat(p,0));prop(set,b,6.2f,1.28f,p->lanternPost(p,0));prop(set,c,-7.5f,1.38f,p->castle(p,0));}
                    case 1->{prop(set,a,6.3f,1.33f,p->boat(p,1));prop(set,b,-7.3f,1.32f,p->castle(p,1));prop(set,c,6.1f,1.31f,p->bridge(p,1));}
                    case 2->{prop(set,a,-6.2f,1.30f,p->lanternPost(p,2));prop(set,b,6.6f,1.38f,p->boat(p,2));prop(set,c,-7.2f,1.32f,p->castle(p,2));}
                    default->{prop(set,a,6.3f,1.35f,p->boat(p,3));prop(set,b,-6.1f,1.33f,p->bridge(p,3));prop(set,c,7.2f,1.33f,p->castle(p,3));}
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
            if(extreme){
                int tint=COLORS[f].wall;float z=start+roomLength*.60f;
                for(int side:new int[]{-1,1}){float x=side*10.8f;
                    if(f==0||f==3){p.b(x-.2f,FLOOR,z,.40f,3.25f,.40f,WOOD);p.b(x-1.22f,FLOOR+3.10f,z-.8f,2.44f,.75f,2.03f,LEAF);p.b(x-.77f,FLOOR+3.85f,z-.48f,1.54f,.48f,1.43f,0xff83a16a);}
                    else{p.b(x-1.20f,FLOOR,z-1.0f,2.4f,2.6f,2.1f,tint);p.b(x-1.30f,FLOOR+2.6f,z-1.09f,2.6f,.19f,2.3f,PURPLE);p.b(x-.80f,FLOOR+2.79f,z-.73f,1.6f,.42f,1.6f,PURPLE);}
                }
            }
        }
    }
    static void draw3D(RideScenery3D.Boxes target,long time,long duration,boolean extreme,double ignoredPulse){
        float width=extreme?15f:12.3f;int sky=color(time,duration,0),haze=color(time,duration,1),ground=color(time,duration,2),wall=color(time,duration,3);
        target.floor(-width,FLOOR-.18f,NEAR,2*width,.17f,57f,ground);
        for(int s:new int[]{-1,1})target.floor(s<0?-width:LANE,FLOOR-.018f,NEAR,width-LANE,.018f,57f,shade(ground,.89));
        // Distant bright horizon and high sky, not a close featureless black box.
        for(int i=0;i<4;i++){float y=FLOOR+i*3.7f;int c=blend(haze,sky,i/3.0);target.add(-width-.09f,y,NEAR,.08f,3.71f,57f,c);target.add(width+.01f,y,NEAR,.08f,3.71f,57f,c);target.add(-width,y,53.1f,2*width,3.71f,.08f,c);}
        target.add(-width,FLOOR+14.9f,NEAR,2*width,.08f,57f,sky);
        int f=chapter(room(time,duration),rooms(duration));
        for(int side:new int[]{-1,1})for(int i=0;i<3;i++){
            float x=side*(6.5f+i*2.1f),z=46.5f+i*1.9f,h=1.28f+(i+f)%3*.52f;
            target.add(x-1.8f,FLOOR,z,3.6f,h,1.4f,shade(wall,.82));target.add(x-1.15f,FLOOR+h,z+.28f,2.30f,.47f,1.05f,wall);
        }
        if(f==5){for(int j=0;j<8;j++){float x=(j%2==0?-1:1)*(2.8f+(j%4)*2.0f),z=44.2f+(j%3)*2.4f,y=5.8f+(j%3)*.59f+(float)Math.sin(time/3100.0+j)*.10f;lantern(target::add,x,y,z,.36f);}}
        scenery(time,duration,extreme,new Sink(){public void b(float x,float y,float z,float w,float h,float d,int c){target.add(x,y,z,w,h,d,c);}public void floor(float x,float y,float z,float w,float h,float d,int c){target.floor(x,y,z,w,h,d,c);}});
    }
    static void draw2D(RideScenery.Paint target,int w,int h,long time,long duration,double ignoredPulse){
        if(w<12||h<12)return;RideScenery.Paint p=(x,y,bw,bh,c)->{int l=Math.max(0,x),t=Math.max(0,y),r=Math.min(w,x+bw),b=Math.min(h,y+bh);if(r>l&&b>t)target.rect(l,t,r-l,b-t,c);};
        int cx=w/2,hy=h*35/100,sky=color(time,duration,0),haze=color(time,duration,1),floor=color(time,duration,2),wall=color(time,duration,3);
        for(int i=0;i<16;i++){int y=i*hy/16,y2=(i+1)*hy/16;p.rect(0,y,w,y2-y,blend(sky,haze,i/15.0));}
        p.rect(0,hy,w,h-hy,floor);for(int i=0;i<10;i++){int y=hy+(h-hy)*i*i/100,y2=hy+(h-hy)*(i+1)*(i+1)/100;p.rect(0,y,w,y2-y,blend(floor,shade(floor,.73),i/11.0));}
        int f=chapter(room(time,duration),rooms(duration));for(int side:new int[]{-1,1})for(int i=0;i<5;i++){int x=cx+side*(w/7+i*w/14),bw=Math.max(3,w/(15+i)),height=Math.max(1,h*(3+(i+f)%6)/100);p.rect(x-bw/2,hy-height,bw,height,shade(wall,.76));p.rect(x-bw/4,hy-height-Math.max(1,h/120),bw/2,Math.max(1,h/120),wall);}
        if(f==5)for(int j=0;j<9;j++){int x=cx+(int)((j-4)*w*.109),y=hy/4+(int)((j%3)*h*.05+Math.sin(time/3100.0+j)*h*.006),s=Math.max(1,h/37);p.rect(x-s/2,y,s,s*2,0xffffdd8e);p.rect(x-s/2,y+s*2-1,s,1,0xffbf8754);}
        var boxes=new ArrayList<Box>();scenery(time,duration,false,(x,y,z,bw,bh,d,c)->boxes.add(new Box(x,y,z,bw,bh,d,c)));boxes.sort(Comparator.comparingDouble((Box q)->-(q.z+q.d*.5)));
        double focal=Math.min(w*.64,h*.91);for(Box q:boxes){if(q.z+q.d<-.4)continue;double k=focal/Math.max(.9,q.z+4),k2=focal/Math.max(.9,q.z+q.d+4);
            int x=(int)Math.round(cx+q.x*k),X=(int)Math.round(cx+(q.x+q.w)*k),y=(int)Math.round(hy-(q.y+q.h)*k),Y=(int)Math.round(hy-q.y*k);
            int x2=(int)Math.round(cx+q.x*k2),X2=(int)Math.round(cx+(q.x+q.w)*k2),y2=(int)Math.round(hy-(q.y+q.h)*k2),Y2=(int)Math.round(hy-q.y*k2);
            if(q.x>=LANE&&x2<x)p.rect(x2,Math.min(y,y2),x-x2,Math.max(Y,Y2)-Math.min(y,y2),shade(q.color,.74));
            else if(q.x+q.w<=-LANE&&X2>X)p.rect(X,Math.min(y,y2),X2-X,Math.max(Y,Y2)-Math.min(y,y2),shade(q.color,.74));
            if(y>y2)p.rect(Math.min(x,x2),y2,Math.max(X,X2)-Math.min(x,x2),y-y2,shade(q.color,1.06));
            p.rect(x,y,Math.max(1,X-x),Math.max(1,Y-y),q.color);
        }
    }
}
