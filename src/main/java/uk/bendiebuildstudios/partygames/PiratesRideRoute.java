package uk.bendiebuildstudios.partygames;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** A pirate boat journey across actual water scenery, not a track tunnel.
 * One shared continuous absolute route for the flat and volumetric presentations.
 * No audio, beat lighting, chart or player position changes. */
final class PiratesRideRoute {
    private PiratesRideRoute(){}
    private static final double SPEED=.0058;
    private static final float WATER=-1.70f,NEAR=-4f,FAR=55f,LANE=1.9f;
    private static final int[] SIDES={-1,1};
    private static final int WHITE=0xffe7d7b0,INK=0xff293139,WOOD=0xff8d6746,DECK=0xffb89161,ROCK=0xff6d7779;
    private record Palette(int sky,int haze,int sea,int deep,int rock,int green){}
    private static final Palette[] PALETTES={
        new Palette(0xff85b4c6,0xffd8dfcc,0xff4c8998,0xff387681,0xff869084,0xff5e8261),
        new Palette(0xff95b9c8,0xffd8d7b9,0xff4e99a1,0xff327c87,0xff968f78,0xff658d66),
        new Palette(0xff75a1b6,0xffbccdd2,0xff3b7d91,0xff285973,0xff78868a,0xff567c66),
        new Palette(0xff526a83,0xffa4aeb4,0xff315d70,0xff2a4b5b,0xff69757e,0xff4c6a66),
        new Palette(0xffc3a199,0xffe9ba9a,0xff578b9a,0xff386b81,0xff8d8680,0xff637e67),
        new Palette(0xff7fa6b5,0xffd4d4b6,0xff4a8b91,0xff33737e,0xff888a78,0xff70915c)
    };
    private record Box(float x,float y,float z,float w,float h,float d,int c){}
    private record Prop(float at,List<Box> boxes){}
    @FunctionalInterface private interface Sink{void b(float x,float y,float z,float w,float h,float d,int c);}
    @FunctionalInterface private interface ObjectModel{void make(Sink sink);}
    private static final List<List<List<Prop>>> ROOMS=new ArrayList<>();
    static int rooms(long duration){double distance=Math.max(132,Math.max(1,duration)*SPEED);return Math.max(6,Math.min(24,(int)(distance/44)));}
    static double length(long duration){return Math.max(132,Math.max(1,duration)*SPEED)/rooms(duration);}
    static int room(long time,long duration){return Math.max(0,Math.min(rooms(duration)-1,(int)(Math.max(0,time)*SPEED/length(duration))));}
    static int family(int room,int count){return Math.max(0,Math.min(5,room*6/Math.max(1,count)));}
    private static int variant(int room,int count){int f=family(room,count),first=(int)Math.ceil(f*count/6.0);return Math.floorMod(room-first,4);}
    private static int shade(int c,double f){return 0xff000000|((int)(((c>>16)&255)*f)<<16)|((int)(((c>>8)&255)*f)<<8)|(int)((c&255)*f);}
    private static int mix(int a,int b,double f){f=Math.max(0,Math.min(1,f));return 0xff000000|((int)(((a>>16)&255)*(1-f)+((b>>16)&255)*f)<<16)|((int)(((a>>8)&255)*(1-f)+((b>>8)&255)*f)<<8)|(int)((a&255)*(1-f)+(b&255)*f);}
    private static void b(Sink p,float x,float y,float z,float w,float h,float d,int c){if(w>0&&h>0&&d>0)p.b(x,y,z,w,h,d,c);}
    private static void obj(Sink p,float x,float y,float z,float w,float h,float d,int c){b(p,x-w/2,y,z-d/2,w,h,d,c);}
    private static void ball(Sink p,float x,float y,float z,float radius,int c){
        for(int i=-2;i<=2;i++){float r=(float)Math.sqrt(1-i*i*.16)*radius;obj(p,x,y+i*radius*.35f,z,r*2,radius*.36f,r*2,shade(c,.77+.055*(i+2)));}
    }
    private static void prop(List<Prop> set,float at,float x,float size,ObjectModel model){
        var boxes=new ArrayList<Box>();model.make((a,y,z,w,h,d,c)->boxes.add(new Box(x+a*size,WATER+y*size,z*size,w*size,h*size,d*size,c)));set.add(new Prop(at,List.copyOf(boxes)));
    }
    private static void rock(Sink p,float x,float z,float size,int n){
        int color=shade(ROCK,.78+(n%4)*.09);
        for(int i=0;i<4;i++){float k=size*(1-i*.19f);obj(p,x+(i%2)*.19f*size,i*.39f*size,z+(i%2)*.15f*size,k,.41f*size,k*.86f,shade(color,.75+i*.09));}
        obj(p,x-.40f*size,0,z+.35f*size,size*.35f,.34f*size,size*.45f,shade(color,.73));
        obj(p,x+.38f*size,.04f,z-.34f*size,size*.38f,.27f*size,size*.43f,shade(color,.84));
    }
    private static void palm(Sink p,float x,float z,int n){
        for(int i=0;i<5;i++)obj(p,x+i*.09f,i*.52f,z,.24f,.54f,.26f,WOOD);
        obj(p,x+.38f,2.62f,z,2.48f,.14f,.34f,0xff4f8157);obj(p,x+.38f,2.62f,z,.37f,.14f,2.38f,0xff5b915e);
        obj(p,x+.38f,2.75f,z,1.03f,.20f,1.04f,0xff80a967);ball(p,x+.38f,2.51f,z,.20f,WOOD);
    }
    private static void island(Sink p,int n,boolean beach){
        obj(p,0,-.26f,0,6.45f,.64f,6.6f,beach?0xffd7bb83:0xff8c9180);
        obj(p,.25f,.36f,.30f,5.25f,.56f,5.3f,beach?0xffa5aa77:0xff788c72);
        rock(p,-1.35f,.8f,2.55f,n);rock(p,1.20f,-.8f,2.15f,n+1);
        palm(p,1.70f,1.35f,n);if(beach)palm(p,-2.0f,-1.55f,n+1);
        for(int i=0;i<3;i++)obj(p,-1.5f+i*1.3f,.04f,-3.15f,.85f,.10f,.18f,0xffe1d6ad);
    }
    private static void cove(Sink p,int n){
        rock(p,-1.9f,-.22f,3.7f,n);rock(p,1.6f,.85f,3.4f,n+2);obj(p,0,-.1f,1.05f,5.4f,.55f,3.7f,0xff9b9d85);
        obj(p,0,4.25f,.48f,4.5f,.71f,2.05f,shade(ROCK,.76));obj(p,0,4.96f,.57f,3.2f,.55f,1.72f,shade(ROCK,.84));
        obj(p,0,.27f,1.72f,2.4f,3.6f,.18f,0xff343d4a);
        for(int i=0;i<3;i++)obj(p,(i-1)*.72f,3.45f,.15f,.24f,.73f,.38f,shade(ROCK,.91));
        obj(p,0,.08f,-1.62f,2.75f,.08f,.50f,0xffd0d8bc);
    }
    private static void pier(Sink p,int n){
        obj(p,0,.48f,0,4.0f,.21f,6.6f,DECK);
        for(int s:SIDES)for(int j=-2;j<=2;j++){
            obj(p,s*1.78f,-.65f,j*1.32f,.31f,1.9f,.31f,WOOD);
            obj(p,s*1.78f,1.24f,j*1.32f,.42f,.14f,.42f,WHITE);
        }
        for(int j=-3;j<=3;j++)obj(p,0,.69f,j*.90f,3.82f,.045f,.075f,shade(WOOD,.68));
        obj(p,-1.43f,.69f,1.05f,.78f,.70f,.78f,WOOD);obj(p,-1.43f,1.39f,1.05f,.86f,.09f,.86f,DECK);
        obj(p,.88f,.69f,-1.33f,.73f,.57f,.71f,WOOD);obj(p,.88f,1.26f,-1.33f,.81f,.10f,.81f,DECK);
        if(n%2==0){obj(p,0,.69f,2.55f,2.4f,1.55f,1.53f,WOOD);obj(p,0,2.24f,2.55f,2.62f,.20f,1.78f,0xff8c5b4d);}
    }
    private static void tavern(Sink p,int n){
        obj(p,0,.08f,0,4.9f,.38f,4.5f,ROCK);obj(p,0,.46f,0,4.1f,2.60f,3.25f,0xffb59b78);
        for(int j=0;j<3;j++)obj(p,0,3.05f+j*.25f,0,4.55f-j*.76f,.26f,3.71f-j*.39f,0xff805647);
        obj(p,0,.47f,-1.66f,.95f,1.65f,.11f,INK);for(int s:SIDES){obj(p,s*1.29f,1.42f,-1.68f,.74f,.65f,.10f,0xff86b1c2);obj(p,s*1.29f,1.42f,-1.75f,.09f,.67f,.08f,WOOD);}
        obj(p,0,2.05f,-1.76f,2.5f,.30f,.12f,WOOD);obj(p,0,2.17f,-1.84f,1.73f,.08f,.07f,WHITE);
    }
    /** Different hull lengths, sail rigs and colors make each vessel recognizably distinct. */
    private static void ship(Sink p,int kind){
        float len=switch(kind){case 0->6.2f;case 1->9.0f;case 2->7.8f;default->4.6f;};
        float beam=switch(kind){case 0->2.6f;case 1->3.2f;case 2->2.85f;default->1.95f;};
        int wood=kind==2?0xff52443c:kind==1?0xff815537:WOOD,sail=kind==2?0xff868b8d:kind==1?0xffe1c5a0:0xffeee2bd;
        // Tapered bow and stern, long axis along the channel, visible broadside from the neighboring route.
        obj(p,0,-.24f,0,beam*.82f,.41f,len*.86f,wood);obj(p,0,.17f,0,beam,.48f,len,shade(wood,1.08));obj(p,0,.65f,0,beam*.94f,.24f,len*.89f,DECK);
        obj(p,0,.21f,-len*.51f,beam*.60f,.46f,len*.12f,wood);obj(p,0,.27f,-len*.59f,beam*.32f,.31f,len*.08f,wood);
        obj(p,0,.65f,len*.38f,beam*.98f,.50f,len*.17f,wood);obj(p,0,1.15f,len*.38f,beam*.91f,.15f,len*.17f,DECK);
        for(int side:SIDES){
            obj(p,side*beam*.45f,.85f,0,.13f,.16f,len*.83f,wood);
            for(int j=0;j<4;j++){float z=-len*.34f+j*len*.22f;obj(p,side*beam*.45f,.84f,z,.11f,.55f,.11f,wood);if(kind==1||kind==2)obj(p,side*beam*.51f,.33f,z,.09f,.23f,.27f,INK);}
        }
        int masts=kind==1?3:kind==3?1:2;
        for(int m=0;m<masts;m++){
            float z=(m-(masts-1)*.50f)*len*.29f,h=(kind==1?6.1f:kind==3?3.9f:5.0f)-m*.35f;
            obj(p,0,.88f,z,.20f,h,.20f,wood);obj(p,0,.88f+h,z,.68f,.13f,.18f,wood);
            // Two sail shapes, visible from front and side. Individual sections
            // vary depth and width, forming a slightly curved fullbright cloth.
            if(kind==3){obj(p,-.38f,2.6f,z,1.20f,1.62f,.14f,sail);obj(p,.31f,2.8f,z,.48f,1.22f,.14f,sail);}
            else for(int j=0;j<3;j++){float width=beam*(.91f-j*.12f),y=1.93f+j*.86f+(kind==1?.30f:0);obj(p,0,y,z-j*.08f,width,.78f,.17f,shade(sail,.80+j*.055));obj(p,0,y+.79f,z-j*.08f,width+.14f,.09f,.19f,wood);}
            if(m==0){obj(p,.47f,h+.63f,z,.93f,.42f,.11f,kind==2?INK:0xffb93e3e);obj(p,.45f,h+.75f,z-.06f,.20f,.17f,.06f,WHITE);}
        }
        if(kind==1){obj(p,0,1.31f,len*.40f,beam*.72f,.91f,len*.15f,wood);for(int j=-1;j<=1;j++)obj(p,j*.55f,1.56f,len*.48f,.34f,.28f,.07f,0xffe3bf7b);}
        if(kind==2){obj(p,0,1.23f,-len*.37f,.74f,.28f,.30f,0xffa7a3a2);obj(p,0,4.65f,-.14f,1.0f,.19f,.17f,wood);}
    }
    private static void wreck(Sink p,int n){
        obj(p,0,-.34f,0,2.8f,.54f,5.65f,0xff51473c);obj(p,.43f,.20f,1.25f,2.1f,.39f,2.69f,WOOD);
        for(int i=0;i<5;i++)obj(p,-.62f+i*.26f,.15f,i*.46f-1.3f,.24f,.40f,2.09f,shade(WOOD,.78));
        for(int i=0;i<4;i++)obj(p,-.70f+i*.38f,.49f+i*.32f,-.4f,.23f,.45f,.23f,WOOD);
        obj(p,0,1.34f,-.3f,1.68f,.66f,.16f,0xff78766b);rock(p,-1.9f,1.9f,1.67f,n);
    }
    private static void fort(Sink p,int n){
        obj(p,0,-.14f,0,6.2f,.68f,4.6f,ROCK);obj(p,0,.54f,0,4.8f,2.45f,2.7f,0xffa0a493);
        for(int s:SIDES){obj(p,s*2.27f,.54f,.1f,1.3f,3.82f,1.45f,0xff999e91);obj(p,s*2.27f,4.36f,.1f,1.57f,.22f,1.72f,ROCK);}
        for(int j=-2;j<=2;j++)obj(p,j*.82f,2.99f,-.7f,.33f,.40f,.70f,ROCK);
        obj(p,0,.54f,-1.38f,1.17f,1.69f,.12f,INK);obj(p,-1.17f,1.21f,-1.39f,.34f,.27f,.10f,INK);obj(p,1.17f,1.21f,-1.39f,.34f,.27f,.10f,INK);
    }
    private static void mermaid(Sink out,int n){
        // The encounter is on the right of the boat. Turn the complete sculpt
        // inward: facial plane -Z becomes -X, without mirroring the model.
        Sink p=(x,y,z,w,h,d,c)->out.b(z,y,-x-w,d,h,w,c);
        int tail=0xff5da798,fin=0xff8bc7aa,hair=0xff94533e,hairLight=0xffb97050,
            skin=0xffe2bd9e,skinShade=0xffc99276,top=0xff54899e;
        // Original tall rock swallowed the seated torso. This low layered
        // pedestal reaches only the hip, leaving the complete figure visible.
        obj(p,-.06f,0,0,1.85f,.28f,1.34f,0xff657175);
        obj(p,-.17f,.28f,.08f,1.63f,.24f,1.15f,0xff7e8988);
        obj(p,-.22f,.52f,.10f,1.22f,.18f,.90f,0xff8d9992);
        obj(p,-.77f,0,.30f,.66f,.30f,.69f,ROCK);
        // One continuous curved taper from seated waist to a forked fish fin.
        obj(p,.04f,.68f,.01f,.66f,.36f,.49f,tail);
        obj(p,.40f,.60f,-.025f,.74f,.38f,.54f,tail);
        obj(p,.78f,.46f,-.12f,.60f,.32f,.46f,0xff4e958e);
        obj(p,1.10f,.29f,-.23f,.49f,.25f,.38f,tail);
        obj(p,1.38f,.15f,-.34f,.42f,.19f,.32f,0xff63b6a5);
        obj(p,1.62f,.10f,-.39f,.34f,.14f,.25f,tail);
        for(int j:new int[]{-1,1}){
            obj(p,1.85f,.10f,-.39f+j*.22f,.45f,.13f,.34f,fin);
            obj(p,2.09f,.07f,-.39f+j*.38f,.32f,.10f,.28f,0xff6dbab1);
            obj(p,2.23f,.055f,-.39f+j*.49f,.17f,.08f,.19f,fin);
        }
        // Contrasting scales and slender torso with a blue top and neck.
        for(int j=0;j<3;j++)obj(p,.19f+j*.29f,.76f-j*.13f,-.30f-j*.047f,.14f,.09f,.065f,0xffa2d4bb);
        obj(p,-.06f,.98f,.02f,.48f,.35f,.40f,skin);
        obj(p,-.08f,1.30f,.04f,.62f,.48f,.43f,top);
        obj(p,-.08f,1.73f,.03f,.56f,.18f,.37f,skin);
        obj(p,-.08f,1.91f,.04f,.24f,.18f,.22f,skinShade);
        // Layered hair behind the head, recognizable eyes, nose and small smile.
        ball(p,-.08f,2.26f,.065f,.35f,hair);
        obj(p,-.08f,2.06f,-.09f,.48f,.40f,.40f,skin);
        obj(p,-.08f,2.42f,.025f,.57f,.14f,.45f,hairLight);
        obj(p,-.33f,1.64f,.20f,.22f,.78f,.29f,hair);
        obj(p,.20f,1.83f,.22f,.20f,.61f,.27f,hairLight);
        obj(p,-.08f,1.70f,.27f,.46f,.65f,.20f,hair);
        for(int j:new int[]{-1,1}){
            obj(p,-.08f+j*.105f,2.25f,-.307f,.11f,.072f,.045f,WHITE);
            obj(p,-.08f+j*.105f,2.255f,-.333f,.048f,.060f,.021f,INK);
            obj(p,-.08f+j*.105f,2.33f,-.309f,.12f,.025f,.035f,hair);
        }
        obj(p,-.08f,2.18f,-.326f,.078f,.065f,.065f,skinShade);
        obj(p,-.08f,2.12f,-.325f,.14f,.034f,.027f,0xffa95e59);
        obj(p,-.08f,2.145f,-.34f,.09f,.016f,.016f,0xffe9b8a8);
        // One arm rests against the rock; the other curves up in a gentle pose.
        obj(p,-.43f,1.42f,.04f,.22f,.39f,.22f,skin);
        obj(p,-.54f,1.18f,.08f,.17f,.28f,.20f,skinShade);
        obj(p,-.61f,1.045f,.02f,.19f,.12f,.21f,skin);
        obj(p,.26f,1.48f,-.025f,.19f,.34f,.19f,skin);
        obj(p,.37f,1.70f,-.12f,.23f,.17f,.20f,skin);
        obj(p,.49f,1.78f,-.17f,.15f,.25f,.15f,skinShade);
        obj(p,.49f,2.00f,-.20f,.18f,.16f,.15f,skin);
    }
    private static List<Prop> build(int family,int v){
        var set=new ArrayList<Prop>();float a=.15f+v*.018f,b=.46f-v*.015f,c=.78f+v*.013f;
        // Each region is a different stretch of coastline, with different vessel rigs
        // and approaching landmarks. Nothing is repeated in a tight mirrored ring.
        switch(family){
            case 0->{
                switch(v){
                    case 0->{prop(set,a,-7.2f,1.35f,p->pier(p,0));prop(set,b,9.0f,1.37f,p->ship(p,3));prop(set,c,-9.2f,1.28f,p->tavern(p,0));}
                    case 1->{prop(set,a,8.4f,1.37f,p->pier(p,1));prop(set,b,-9.0f,1.39f,p->ship(p,0));prop(set,c,8.7f,1.28f,p->island(p,1,true));}
                    case 2->{prop(set,a,-9.4f,1.28f,p->tavern(p,2));prop(set,b,9.0f,1.47f,p->ship(p,1));prop(set,c,-7.2f,1.36f,p->pier(p,2));}
                    default->{prop(set,a,9.1f,1.27f,p->island(p,3,true));prop(set,b,-8.6f,1.45f,p->ship(p,3));prop(set,c,8.2f,1.33f,p->pier(p,3));}
                }
            }
            case 1->{
                switch(v){
                    case 0->{prop(set,a,-9.2f,1.40f,p->island(p,0,true));prop(set,b,10.0f,1.45f,p->ship(p,0));prop(set,c,8.7f,1.38f,p->cove(p,0));}
                    case 1->{prop(set,a,9.1f,1.42f,p->island(p,1,true));prop(set,b,-8.1f,1.43f,p->ship(p,3));prop(set,c,-8.6f,1.35f,p->cove(p,1));}
                    case 2->{prop(set,a,-9.0f,1.40f,p->cove(p,2));prop(set,b,9.2f,1.48f,p->ship(p,1));prop(set,c,-9.2f,1.33f,p->island(p,2,true));}
                    default->{prop(set,a,8.6f,1.42f,p->cove(p,3));prop(set,b,-8.8f,1.45f,p->ship(p,0));prop(set,c,9.1f,1.33f,p->island(p,3,false));}
                }
            }
            case 2->{
                switch(v){
                    case 0->{prop(set,a,-9.5f,1.42f,p->ship(p,1));prop(set,b,5.95f,1.47f,p->mermaid(p,0));prop(set,c,-8.7f,1.38f,p->island(p,0,false));}
                    case 1->{prop(set,a,10.0f,1.50f,p->ship(p,2));prop(set,b,-8.9f,1.38f,p->island(p,1,false));prop(set,c,8.3f,1.32f,p->wreck(p,1));}
                    case 2->{prop(set,a,-9.1f,1.44f,p->ship(p,0));prop(set,b,9.4f,1.38f,p->cove(p,2));prop(set,c,9.2f,1.49f,p->ship(p,1));}
                    default->{prop(set,a,9.2f,1.41f,p->ship(p,3));prop(set,b,-8.8f,1.43f,p->island(p,3,false));prop(set,c,-8.6f,1.32f,p->wreck(p,3));}
                }
            }
            case 3->{
                switch(v){
                    case 0->{prop(set,a,-8.6f,1.44f,p->cove(p,0));prop(set,b,8.0f,1.42f,p->wreck(p,0));prop(set,c,-9.3f,1.42f,p->ship(p,2));}
                    case 1->{prop(set,a,8.6f,1.52f,p->cove(p,1));prop(set,b,-8.9f,1.44f,p->ship(p,2));prop(set,c,8.0f,1.38f,p->wreck(p,1));}
                    case 2->{prop(set,a,-8.0f,1.42f,p->wreck(p,2));prop(set,b,9.4f,1.46f,p->cove(p,2));prop(set,c,-8.8f,1.44f,p->ship(p,2));}
                    default->{prop(set,a,8.7f,1.44f,p->cove(p,3));prop(set,b,-8.7f,1.40f,p->wreck(p,3));prop(set,c,9.0f,1.47f,p->island(p,3,false));}
                }
            }
            case 4->{
                switch(v){
                    case 0->{prop(set,a,-9.0f,1.45f,p->fort(p,0));prop(set,b,9.3f,1.53f,p->ship(p,1));prop(set,c,-8.2f,1.35f,p->pier(p,0));}
                    case 1->{prop(set,a,9.1f,1.42f,p->fort(p,1));prop(set,b,-9.3f,1.43f,p->ship(p,0));prop(set,c,8.7f,1.37f,p->tavern(p,1));}
                    case 2->{prop(set,a,-8.9f,1.45f,p->ship(p,2));prop(set,b,9.4f,1.41f,p->fort(p,2));prop(set,c,-8.8f,1.38f,p->island(p,2,true));}
                    default->{prop(set,a,9.1f,1.45f,p->ship(p,1));prop(set,b,-9.1f,1.43f,p->fort(p,3));prop(set,c,8.2f,1.37f,p->pier(p,3));}
                }
            }
            default->{
                switch(v){
                    case 0->{prop(set,a,-9.2f,1.45f,p->island(p,0,true));prop(set,b,9.0f,1.38f,p->ship(p,3));prop(set,c,-9.1f,1.41f,p->pier(p,0));}
                    case 1->{prop(set,a,9.3f,1.42f,p->island(p,1,false));prop(set,b,-9.2f,1.49f,p->ship(p,1));prop(set,c,8.0f,1.28f,p->tavern(p,1));}
                    case 2->{prop(set,a,-9.0f,1.44f,p->cove(p,2));prop(set,b,9.0f,1.45f,p->ship(p,0));prop(set,c,-9.1f,1.32f,p->island(p,2,true));}
                    default->{prop(set,a,9.0f,1.39f,p->pier(p,3));prop(set,b,-9.2f,1.49f,p->ship(p,1));prop(set,c,9.2f,1.41f,p->island(p,3,true));}
                }
            }
        }
        // Continuous uneven rocky shoreline, not matching paired decorative props.
        prop(set,.30f+v*.014f,(v%2==0?-1:1)*5.5f,1.08f,p->rock(p,0,0,2.15f,v));
        prop(set,.63f-v*.018f,(v%2==0?1:-1)*5.4f,1.0f,p->rock(p,0,0,1.80f,v+1));
        return List.copyOf(set);
    }
    static {
        for(int f=0;f<6;f++){var variants=new ArrayList<List<Prop>>();for(int v=0;v<4;v++)variants.add(build(f,v));ROOMS.add(List.copyOf(variants));}
    }
    private static void clip(Sink p,float x,float y,float z,float w,float h,float d,int c){
        float lo=Math.max(NEAR,z),hi=Math.min(FAR,z+d);if(hi<=lo||w<=0||h<=0)return;
        if(x+w<=-LANE||x>=LANE||y+h<=WATER+.035f||y>=3.4f){p.b(x,y,lo,w,h,hi-lo,c);return;}
        if(x< -LANE)p.b(x,y,lo,-LANE-x,h,hi-lo,c);
        if(x+w>LANE)p.b(LANE,y,lo,x+w-LANE,h,hi-lo,c);
    }
    private static int palette(long time,long duration,int channel){
        int count=rooms(duration),r=room(time,duration),f=family(r,count),next=family(Math.min(count-1,r+1),count);
        double frac=Math.max(0,Math.min(1,(Math.max(0,time)*SPEED/length(duration)-r-.80)/.20));frac=frac*frac*(3-2*frac);
        Palette a=PALETTES[f],b=PALETTES[next];int x=switch(channel){case 0->a.sky;case 1->a.haze;case 2->a.sea;case 3->a.deep;case 4->a.rock;default->a.green;},y=switch(channel){case 0->b.sky;case 1->b.haze;case 2->b.sea;case 3->b.deep;case 4->b.rock;default->b.green;};
        return mix(x,y,frac);
    }
    private static void scenery(long time,long duration,boolean extreme,Sink target){
        int count=rooms(duration);double length=length(duration),travel=Math.min(Math.max(0,time)*SPEED,count*length-.05);
        int first=Math.max(0,(int)Math.floor((travel+NEAR)/length)),last=Math.min(count-1,(int)Math.floor((travel+FAR)/length));
        Sink p=(x,y,z,w,h,d,c)->clip(target,x,y,z,w,h,d,c);
        for(int room=first;room<=last;room++){
            int f=family(room,count),v=variant(room,count);float start=(float)(room*length-travel),span=(float)length;
            for(Prop prop:ROOMS.get(f).get(v)){float z=start+prop.at*span;
                for(Box box:prop.boxes){float scale=extreme?1.10f:1f;p.b(box.x*scale,WATER+(box.y-WATER)*scale,z+box.z,box.w*scale,box.h*scale,box.d,box.c);}
            }
            if(extreme){
                // Extra far-depth rocky islands and silhouettes, not a new room enclosure.
                Palette a=PALETTES[f];for(int side:SIDES){float x=side*17.6f,z=start+span*(side<0?.43f:.76f);
                    for(int j=0;j<3;j++)p.b(x-3.2f+j*.48f,WATER-.1f+j*.68f,z-2f+j*.3f,6.4f-j*.93f,.69f,4.1f-j*.6f,shade(a.rock,.76+j*.07));
                    p.b(x-2.32f,WATER+1.98f,z-1.1f,4.45f,.16f,2.1f,a.green);
                }
            }
        }
    }
    static void draw3D(RideScenery3D.Boxes target,long time,long duration,boolean extreme,double ignoredPulse){
        int sea=mix(palette(time,duration,2),0xff367fb7,.40),deep=mix(palette(time,duration,3),0xff285f9b,.43),sky=palette(time,duration,0),haze=palette(time,duration,1);
        // Wide water stage inside a high vaulted rock enclosure. The painted
        // horizon remains beyond the ships, with no nearby tunnel or rails.
        target.floor(-32f,WATER-.16f,-19f,64f,.16f,88f,sea);
        for(int side:SIDES){float x=side<0?-32f:7f;target.floor(x,WATER-.025f,-19f,25f,.015f,88f,deep);}
        // Join the lateral ocean surface exactly at its ends, behind every
        // foreground ship and island. The narrow haze line blends into sky
        // bands rather than an artificial dark wall, including when looking
        // sideways from the boat. The distant front plane uses the same hues.
        for(int band=0;band<6;band++){
            float y=WATER-.05f+band*4.17f,h=4.18f;
            int c=mix(mix(haze,sky,Math.min(1,(band+.30)/4.7)),0xff292f38,Math.max(0,(band-1)/4.0));
            target.add(-32.10f,y,-19f,.10f,h,88.10f,c);
            target.add(32f,y,-19f,.10f,h,88.10f,c);
            target.add(-32f,y,69f,64f,h,.10f,c);
            target.add(-32f,y,-19.10f,64f,h,.10f,c);
        }
        // Opaque high ceiling joins each wall and both end caps; at first and
        // third person the real world/sky can no longer show through above.
        // Rock ledges and hanging strata soften the large rectangular shell,
        // but remain higher than even the tallest ship mast and all note lanes.
        int vault=mix(0xff22262d,shade(palette(time,duration,4),.52),.46);
        target.add(-32.10f,22.95f,-19.10f,64.20f,.32f,88.20f,vault);
        double travelled=Math.max(0,time)*SPEED;
        long first=(long)Math.floor((travelled-19)/12.0);
        for(long n=first;n<=first+8;n++){
            float z=(float)(n*12-travelled),lo=Math.max(-19.1f,z),hi=Math.min(69.1f,z+12.10f);
            if(hi<=lo)continue;
            int salt=Math.floorMod(n,7);
            // Wider pale strata at the cavern perimeter, darker over the sea.
            for(int side:SIDES){
                float ledge=5.5f+Math.floorMod(n*3+side,5)*.8f;
                float x=side<0?-32.1f:32.1f-ledge;
                target.add(x,17.85f+salt*.23f,lo,ledge,5.4f-salt*.23f,hi-lo,shade(vault,.83+salt*.025));
                float inner=side<0?x+ledge-.12f:x-3.2f;
                target.add(inner,20.35f,lo,3.32f,2.78f,hi-lo,shade(vault,1.08));
                float dripX=side<0?x+ledge*.60f:x+ledge*.33f,dripZ=Math.max(lo,z+2.4f+salt*.65f),depth=Math.min(hi-dripZ,1.05f+salt*.21f);
                if(depth>.05f)target.add(dripX,16.70f+salt*.16f,dripZ,1.35f+salt*.14f,3.2f,depth,shade(vault,.92));
            }
            // Broad uneven arch ribs high above the route. Their top joins
            // the vault itself and the side strata; no floating ceiling trim.
            float thickness=Math.min(hi-lo,1.25f+salt*.23f);
            target.add(-22.0f,22.12f-salt*.085f,lo,44f,.88f+salt*.085f,thickness,shade(vault,1.14));
        }
        // Long horizon silhouettes beyond the normal near-prop range.
        int f=family(room(time,duration),rooms(duration));Palette a=PALETTES[f];
        for(int side:SIDES)for(int i=0;i<3;i++){float x=side*(16+i*9),z=58+i*3,h=.9f+(i+f)%3*.57f;target.add(x-3.8f,WATER-.05f,z,7.6f,h,1.45f,shade(a.rock,.77));target.add(x-2.7f,WATER-.05f+h,z+.18f,5.4f,.27f,1.1f,shade(a.green,.83));}
        // Stationary boat with an unmistakable moving sea: foam streaks are
        // attached to absolute water coordinates, steadily passing backwards
        // at the same speed as the islands and ships. Layered highlights give
        // the surface texture even while viewed from third person.
        long waveFirst=(long)Math.floor((travelled-19)/6.0);
        for(long n=waveFirst;n<=waveFirst+14;n++){
            float z=(float)(n*6-travelled);
            if(z< -19||z>67)continue;
            for(int side:SIDES){
                int k=Math.floorMod(n*5+side*11,13);
                float x=side*(3.15f+k*1.45f),w=1.8f+Math.floorMod(n+side,4)*.70f;
                target.floor(x-w/2,WATER+.010f,z,w,.012f,.18f,mix(sea,haze,.38+(k%3)*.06));
                if((n+side)%2==0)target.floor(x-w*.30f,WATER+.022f,z+.19f,w*.60f,.012f,.11f,mix(sea,0xffcae8f1,.52));
            }
        }
        scenery(time,duration,extreme,target::add);
    }
    static void draw2D(RideScenery.Paint target,int w,int h,long time,long duration,double ignoredPulse){
        if(w<12||h<12)return;
        RideScenery.Paint p=(x,y,bw,bh,c)->{int l=Math.max(0,x),t=Math.max(0,y),r=Math.min(w,x+bw),b=Math.min(h,y+bh);if(r>l&&b>t)target.rect(l,t,r-l,b-t,c);};
        int cx=w/2,hy=h*35/100,sky=palette(time,duration,0),haze=palette(time,duration,1),sea=palette(time,duration,2),deep=palette(time,duration,3);
        for(int i=0;i<16;i++){int y=i*hy/16,y2=(i+1)*hy/16;p.rect(0,y,w,y2-y,mix(sky,haze,i/15.0));}
        p.rect(0,hy,w,h-hy,sea);
        for(int i=0;i<10;i++){int y=hy+(h-hy)*i*i/100,y2=hy+(h-hy)*(i+1)*(i+1)/100;p.rect(0,y,w,y2-y,mix(sea,deep,i/11.0));}
        // Shoreline and distant islands sit at the vanishing point and vary with each region.
        int f=family(room(time,duration),rooms(duration));for(int side:SIDES)for(int i=0;i<5;i++){int x=cx+side*(w/7+i*w/14),rw=Math.max(2,w/(15+i)),height=Math.max(1,h*(3+(i+f)%5)/100);
            p.rect(x-rw/2,hy-height,rw,height,shade(PALETTES[f].rock,.75));p.rect(x-rw/4,hy-height-1,rw/2,Math.max(1,h/120),shade(PALETTES[f].green,.8));}
        double moved=Math.max(0,time)*SPEED;
        long waveFirst=(long)Math.floor(moved/5.0);
        for(long n=waveFirst+12;n>=waveFirst;n--){
            double z=n*5.0-moved;if(z<0)continue;
            double perspective=1/(1+z*.13),v=perspective*perspective;
            int yy=hy+(int)((h-hy)*v);
            for(int side:SIDES){
                int k=Math.floorMod(n*7+side*3,9);
                int xx=cx+side*(int)(w*(.045+(.16+k*.038)*perspective)),width=Math.max(1,(int)(w*(.022+.09*v)));
                p.rect(xx-width/2,yy,width,Math.max(1,(int)(1+v*h*.006)),mix(sea,haze,.40));
                if((n+side)%2==0)p.rect(xx-width/4,yy+1,width/2,Math.max(1,(int)(v*h*.004)),mix(sea,0xffc7e9ef,.54));
            }
        }
        var boxes=new ArrayList<Box>();scenery(time,duration,false,(x,y,z,bw,bh,d,c)->boxes.add(new Box(x,y,z,bw,bh,d,c)));
        boxes.sort(Comparator.comparingDouble((Box q)->-(q.z+q.d*.5)));
        double focal=Math.min(w*.64,h*.91);
        for(Box q:boxes){if(q.z+q.d<-.4)continue;double k=focal/Math.max(.9,q.z+4.0),k2=focal/Math.max(.9,q.z+q.d+4.0);
            int x=(int)Math.round(cx+q.x*k),X=(int)Math.round(cx+(q.x+q.w)*k),y=(int)Math.round(hy-(q.y+q.h)*k),Y=(int)Math.round(hy-q.y*k);
            int x2=(int)Math.round(cx+q.x*k2),X2=(int)Math.round(cx+(q.x+q.w)*k2),y2=(int)Math.round(hy-(q.y+q.h)*k2),Y2=(int)Math.round(hy-q.y*k2);
            if(q.x>=LANE&&x2<x)p.rect(x2,Math.min(y,y2),x-x2,Math.max(Y,Y2)-Math.min(y,y2),shade(q.c,.75));
            else if(q.x+q.w<=-LANE&&X2>X)p.rect(X,Math.min(y,y2),X2-X,Math.max(Y,Y2)-Math.min(y,y2),shade(q.c,.75));
            if(y>y2)p.rect(Math.min(x,x2),y2,Math.max(X,X2)-Math.min(x,x2),y-y2,shade(q.c,1.06));
            p.rect(x,y,Math.max(1,X-x),Math.max(1,Y-y),q.c);
        }
    }
}
