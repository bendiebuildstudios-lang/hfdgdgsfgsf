package uk.bendiebuildstudios.partygames;

import java.util.ArrayList;
import java.util.List;
import java.util.EnumMap;

/** Block-scale, camera-depth geometry; purely decorative and never writes world blocks.
 * Local coordinates match the ride arena: +Z forwards, floor Y=-1.7, rails within |X|<1.5.
 * Each side contains at most six repeating scenic stations. Every motif has physical depth. */
final class RideScenery3D {
    @FunctionalInterface interface Boxes {void add(float x,float y,float z,float width,float height,float depth,int color);}
    private static final int[] CANDY={0xfffa78b8,0xffb69aed,0xff80e4dc,0xffffd18e};
    private static final int[] NEON={0xffff5bd7,0xff40e9ea,0xffffc654,0xffab7fff,0xff8af67a};
    private static final int[] SIDES={-1,1};
    private record Box(float x,float y,float z,float w,float h,float d,int c){void emit(Boxes p,float dz){p.add(x,y,z+dz,w,h,d,c);}}
    private record Station(int index,List<Box> boxes){}
    private record Geometry(List<Box> fixed,List<Station> stations){}
    private static final EnumMap<RideScenery,Geometry> CACHE=new EnumMap<>(RideScenery.class);
    private RideScenery3D(){}
    private static void b(Boxes sink,float x,float y,float z,float w,float h,float d,int c){sink.add(x,y,z,w,h,d,c);}
    private static int shade(int c,float f){return 0xff000000|((int)(((c>>16)&255)*f)<<16)|((int)(((c>>8)&255)*f)<<8)|(int)((c&255)*f);}
    /** Layered volumetric low-poly sphere, all layers have both width and depth. */
    private static void orb(Boxes p,float x,float y,float z,float r,int c){
        for(int i=-2;i<=2;i++){float k=(float)Math.sqrt(1-(i/2.8f)*(i/2.8f));float d=2*r*k;
            b(p,x-d/2,y+i*r*.38f,z-d/2,d,r*.4f,d,shade(c,.78f+.055f*(i+2)));}
    }
    static void draw(RideScenery theme,Boxes p,long t,double pulse){
        Geometry geometry=CACHE.computeIfAbsent(theme,RideScenery3D::build);
        for(Box box:geometry.fixed())box.emit(p,0);
        for(Station station:geometry.stations()){
            float z=RideScenery.stationZ(station.index(),t);
            for(Box box:station.boxes())box.emit(p,z);
        }
        if(theme==RideScenery.MEGAPARTY)partyLights(p,t,pulse);
    }
    private static Geometry build(RideScenery theme){
        var fixed=new ArrayList<Box>();var stations=new ArrayList<Station>();
        Boxes p=(x,y,z,w,h,d,c)->fixed.add(new Box(x,y,z,w,h,d,c));
        int sky=0xff0a1120,floor=0xff181b28,wall=0xff1f273c;
        switch(theme){
            case WORLD->{sky=0xff85c9f1;floor=0xff559443;wall=0xff99d8f8;}
            case IMMERSIVE->{sky=0xff030509;floor=0xff131621;wall=0xff0a0d17;}
            case UFO->{sky=0xff071421;floor=0xff253a35;wall=0xff0d3033;}
            case MEGAPARTY->{sky=0xff030308;floor=0xff101015;wall=0xff09090e;}
            case UNDERWATER->{sky=0xff123953;floor=0xff2c716d;wall=0xff145d79;}
            case VOLCANO->{sky=0xff5d1c25;floor=0xff3a2527;wall=0xff6c302b;}
            case CANDYLAND->{sky=0xffc58cde;floor=0xfff5b3c9;wall=0xffcf91ce;}
            case JUNGLE->{sky=0xff38644b;floor=0xff396330;wall=0xff204937;}
            case WINTER->{sky=0xff96b7dd;floor=0xffcddfea;wall=0xff6689ae;}
            case SUNSET->{sky=0xffdb745f;floor=0xff723c58;wall=0xff9e506d;}
            case RETRO->{sky=0xff190d36;floor=0xff241b40;wall=0xff301345;}
            case HAUNTED->{sky=0xff222940;floor=0xff343144;wall=0xff252536;}
        }
        // Enclosed virtual scenery prevents real hotel walls/sky from leaking through the backdrop.
        b(p,-10f,-1.82f,-4f,20f,.12f,47f,floor);
        b(p,-10.1f,-1.82f,-4f,.10f,13.5f,47f,wall);
        b(p,10f,-1.82f,-4f,.10f,13.5f,47f,wall);
        b(p,-10f,-1.82f,43f,20f,13.5f,.1f,sky);
        b(p,-10f,-1.82f,-4.1f,20f,13.5f,.1f,wall);
        b(p,-10f,11.68f,-4f,20f,.12f,47f,sky);
        // At the sides, two strips of contrasting terrain pass alongside the virtual cart.
        b(p,-9.9f,-1.70f,-3f,8.2f,.06f,45f,shade(floor,.82f));
        b(p,1.7f,-1.70f,-3f,8.2f,.06f,45f,shade(floor,.82f));
        if(theme!=RideScenery.MEGAPARTY)for(int i=0;i<6;i++)for(int side:SIDES){
            var local=new ArrayList<Box>();p=(x,y,z,w,h,d,c0)->local.add(new Box(x,y,z,w,h,d,c0));
            float z=0;
            float x=side*(3.85f+(i%2)*1.25f);
            int c=NEON[Math.floorMod(i+side,NEON.length)];
            stationMotif(theme,p,x,z,side,i,Math.floorMod(i+(side>0?2:0),6),c);
            stations.add(new Station(i,List.copyOf(local)));
        }
        p=(x,y,z,w,h,d,c)->fixed.add(new Box(x,y,z,w,h,d,c));
        if(theme==RideScenery.SUNSET){
            orb(p,0f,6.8f,40f,2.9f,0xffffb966);
            for(int side:SIDES)for(int i=0;i<4;i++){float x=side*(5.4f+(i%2)*2.2f),z=30+i*2.9f,h=3.2f+(i*7%5)*1.2f;
                b(p,x-.74f,-1.64f,z-.9f,1.48f,h,1.8f,0xff59384e);
                b(p,x-.55f,-1.64f+h,z-.7f,1.1f,.42f,1.4f,0xff6c4858);
                if(i%2==0)b(p,x-.37f,.2f,z-.92f,.24f,.3f,.05f,0xfff2b07c);
            }
        }
        if(theme==RideScenery.VOLCANO)for(int side:SIDES)for(int i=0;i<3;i++){
            float x=side*(3.8f+i*2.2f),z=37+i*1.2f,h=1.4f+(i*3%4)*.8f;
            b(p,x-1.0f,-1.64f,z-1.1f,2.0f,h,2.2f,0xff573538);
            b(p,x-.65f,-1.64f+h,z-.85f,1.30f,.72f,1.7f,0xff463138);
            if(i==1)b(p,x-.16f,-.75f,z-1.13f,.32f,h,.08f,0xffe65a2c);
        }
        if(theme==RideScenery.HAUNTED)orb(p,-5f,7.8f,40f,1.3f,0xffbac4d7);
        if(theme==RideScenery.MEGAPARTY){
            // A dark, empty club room with stationary narrow wall accents.
            for(int side:SIDES){float x=side<0?-9.96f:9.84f;
                for(int i=0;i<5;i++){float z=3+i*8f;b(p,x,.5f,z,.12f,.11f,2.6f,0xff353843);b(p,x,2.8f,z+2.7f,.12f,1.65f,.10f,0xff373746);}
            }
        }
        return new Geometry(List.copyOf(fixed),List.copyOf(stations));
    }
    private static void stationMotif(RideScenery theme,Boxes p,float x,float z,int side,int i,int variant,int c){
        switch(theme){
            case WORLD->{
                switch(variant%3){
                    case 0->{b(p,x-.25f,-1.64f,z-.25f,.5f,2.85f,.5f,0xff805635);orb(p,x,1.32f,z,1.18f,0xff459653);}
                    case 1->{b(p,x-1.25f,-1.66f,z-1.15f,2.5f,.08f,2.3f,0xff70a7bd);b(p,x-1.3f,-1.62f,z-1.2f,2.6f,.1f,.15f,0xff56844d);for(int j=-1;j<=1;j++){b(p,x+j*.65f,-1.6f,z+.9f,.08f,.42f,.08f,0xff467d47);b(p,x+j*.65f-.12f,-1.19f,z+.8f,.28f,.12f,.28f,j%2==0?0xffffcc61:0xfff092ab);}}
                    default->{b(p,x-.95f,-1.64f,z-.85f,1.9f,.62f,1.7f,0xff82967f);b(p,x-.5f,-1.02f,z-.4f,1.1f,.56f,.95f,0xff95a695);b(p,x+side*1.2f,-1.64f,z+.9f,.6f,.38f,.6f,0xff5d914d);}
                }
                if(variant%2==0){b(p,x-1.2f,5.8f,z-1.1f,2.4f,.5f,2.2f,0xffeaf7ff);b(p,x-.7f,6.3f,z-.6f,1.4f,.45f,1.2f,0xfff8fcff);}
            }
            case IMMERSIVE->{
                if(variant%3==0){b(p,x-.25f,-1.64f,z-.25f,.50f,5f,.50f,0xff181b28);b(p,x-.28f,3.2f,z-.28f,.56f,.12f,.56f,0xff3d4d65);}
                else if(variant%3==1){b(p,side<0?-9.8f:9.65f,1.1f,z-.9f,.15f,.1f,1.8f,0xff2e394b);b(p,side<0?-9.8f:9.65f,1.1f,z+.8f,.15f,1.35f,.1f,0xff39485d);}
                else{b(p,x-.35f,-1.64f,z-.4f,.7f,.9f,.8f,0xff181b28);b(p,x-.38f,-.75f,z-.4f,.76f,.1f,.8f,0xff3d4d65);}
                if(side<0&&variant%2==0)b(p,-3.4f,3.9f,z-.14f,6.8f,.14f,.28f,0xff232c3a);
            }
            case UFO->{
                switch(variant%3){
                    case 0->{b(p,x-.34f,-1.64f,z-.34f,.68f,2.4f,.68f,0xff386766);b(p,x-.40f,.0f,z-.40f,.80f,.13f,.80f,0xff7df4ba);orb(p,x,1.15f,z,.72f,0xff698ba1);}
                    case 1->{b(p,x-.25f,-1.64f,z-.25f,.5f,2.1f,.5f,0xff405962);b(p,x-.85f,.48f,z-.7f,1.7f,.22f,1.4f,0xff687d90);b(p,x-.12f,.7f,z-.12f,.24f,.85f,.24f,0xff81d4b5);orb(p,x,1.65f,z,.38f,0xff75ceb4);}
                    default->{b(p,x-.96f,-1.64f,z-.35f,.27f,2.6f,.7f,0xff375460);b(p,x+.69f,-1.64f,z-.35f,.27f,2.6f,.7f,0xff375460);b(p,x-.96f,.96f,z-.35f,1.92f,.3f,.7f,0xff5f8495);b(p,x-.68f,1.05f,z-.36f,1.36f,.1f,.12f,0xff77d8b4);}
                }
                if(variant%2==0){b(p,x-1.05f,4.9f,z-.75f,2.1f,.25f,1.5f,0xff677e96);orb(p,x,5.28f,z,.55f,0xff66c7b0);}
            }
            case UNDERWATER->{
                switch(variant%3){
                    case 0->{for(int j=0;j<3;j++){float dx=(j-1)*.55f;b(p,x+dx-.15f,-1.64f,z+j*.28f,.3f,1.0f+j*.45f,.3f,0xff35a899);orb(p,x+dx,-.28f+j*.45f,z+j*.28f,.37f,j==1?0xffa48cdd:0xff57d7b1);}}
                    case 1->{b(p,x-1.05f,-1.64f,z-.75f,2.1f,.62f,1.5f,0xff465c66);b(p,x-.6f,-1.02f,z-.48f,1.2f,.5f,.96f,0xff69818a);orb(p,x+side*.35f,-.38f,z+.1f,.34f,0xffbea5cf);}
                    default->{for(int j=-1;j<=1;j++){float xx=x+j*.55f,h=1.35f+Math.abs(j)*.52f;b(p,xx-.07f,-1.64f,z-.15f,.14f,h,.30f,0xff3b8978);b(p,xx-.28f,-1.64f+h,z-.2f,.56f,.2f,.4f,0xff67b39b);}}
                }
                if(variant%2==0){b(p,x-.72f,3.2f,z-.23f,1.44f,.47f,.54f,0xff58b8d2);b(p,x+.72f,3.28f,z-.12f,.45f,.27f,.30f,0xff7fcbdb);}
            }
            case VOLCANO->{
                int basalt=0xff383139,rock=0xff5a3834,deep=0xff9a362b,hot=0xffff7c29;
                switch(variant){
                    case 0->{ // shallow lava pool, cracked crust
                        b(p,x-1.35f,-1.64f,z-1.25f,2.7f,.15f,2.5f,basalt);b(p,x-1.02f,-1.50f,z-.94f,2.04f,.06f,1.88f,deep);b(p,x-.55f,-1.43f,z-.68f,1.10f,.02f,1.36f,hot);b(p,x+.83f,-1.48f,z+.45f,.42f,.14f,.45f,rock);
                    }
                    case 1->{ // naturally eroded basalt arch with open middle
                        b(p,x-1.10f,-1.64f,z-.52f,.58f,2.5f,1.04f,rock);b(p,x+.52f,-1.64f,z-.52f,.58f,2.5f,1.04f,basalt);b(p,x-1.10f,.86f,z-.52f,2.20f,.56f,1.04f,rock);b(p,x-.54f,1.42f,z-.35f,1.08f,.28f,.70f,basalt);
                    }
                    case 2->{ // uneven cooled basalt columns
                        for(int j=0;j<4;j++){float xx=x+(j%2)*.7f-.5f,zz=z+(j/2)*.65f-.5f,h=.85f+((j*7+side+4)%4)*.48f;b(p,xx,-1.64f,zz,.62f,h,.62f,j%2==0?basalt:0xff514248);b(p,xx,-1.64f+h,zz,.62f,.10f,.62f,0xff706068);}
                    }
                    case 3->{ // low vent and fissures rather than full volcano
                        b(p,x-.9f,-1.64f,z-.9f,1.8f,.4f,1.8f,basalt);b(p,x-.55f,-1.24f,z-.55f,1.1f,.42f,1.1f,rock);b(p,x-.27f,-.82f,z-.27f,.54f,.10f,.54f,hot);b(p,x-1.25f,-1.63f,z-.08f,2.5f,.035f,.16f,deep);
                    }
                    case 4->{ // lava falls over a layered rocky cliff
                        b(p,x-1.12f,-1.64f,z-.7f,2.24f,2.65f,1.4f,rock);b(p,x-.8f,1.01f,z-.55f,1.6f,.42f,1.1f,basalt);b(p,x-.25f,-1.64f,z-.74f,.50f,2.72f,.10f,deep);b(p,x-.17f,-1.64f,z-.77f,.27f,2.72f,.06f,hot);b(p,x-.75f,-1.62f,z-1.25f,1.5f,.055f,.72f,deep);
                    }
                    default->{ // small layered volcanic hill
                        for(int j=0;j<3;j++){float r=1.19f-j*.29f;b(p,x-r,-1.64f+j*.40f,z-r,r*2,.43f,r*2,shade(rock,1-j*.09f));}
                        b(p,x-.32f,-.38f,z-.32f,.64f,.09f,.64f,hot);
                    }
                }
            }
            case CANDYLAND->{
                int sweet=CANDY[variant%CANDY.length];
                switch(variant){
                    case 0->{b(p,x-.13f,-1.64f,z-.13f,.26f,2.75f,.26f,0xffffead6);orb(p,x,1.38f,z,.86f,sweet);b(p,x-.30f,1.13f,z-.79f,.60f,.50f,.13f,0xfff9efe7);}
                    case 1->{for(int j=0;j<7;j++)b(p,x-.19f,-1.64f+j*.38f,z-.19f,.38f,.38f,.38f,j%2==0?0xfffff4ed:0xffe94767);b(p,x-.19f,1.02f,z-.19f,.85f,.38f,.38f,0xfffff4ed);b(p,x+.48f,.60f,z-.19f,.38f,.80f,.38f,0xffe94767);}
                    case 2->{b(p,x-1.1f,-1.64f,z-.9f,2.2f,.78f,1.8f,0xffc27685);b(p,x-1.12f,-.86f,z-.92f,2.24f,.15f,1.84f,sweet);b(p,x-.72f,-.71f,z-.60f,1.44f,.55f,1.20f,0xfff4d2bb);b(p,x-.74f,-.16f,z-.62f,1.48f,.14f,1.24f,0xfff9eee4);}
                    case 3->{orb(p,x-.52f,-1.1f,z,.54f,sweet);orb(p,x+.60f,-1.13f,z+.38f,.50f,CANDY[(variant+1)%CANDY.length]);}
                    case 4->{b(p,x-1.02f,-1.64f,z-.3f,.38f,2.45f,.6f,0xfff8ece3);b(p,x+.64f,-1.64f,z-.3f,.38f,2.45f,.6f,0xfff8ece3);b(p,x-1.02f,.81f,z-.3f,2.04f,.35f,.6f,sweet);b(p,x-.6f,1.16f,z-.32f,1.2f,.16f,.64f,0xffffcb7e);}
                    default->{b(p,x-.94f,-1.64f,z-.94f,1.88f,.42f,1.88f,0xffe7bea9);b(p,x-.65f,-1.22f,z-.65f,1.30f,.45f,1.30f,sweet);b(p,x-.33f,-.77f,z-.33f,.66f,.30f,.66f,0xfff6e5dc);}
                }
            }
            case JUNGLE->{
                switch(variant%3){
                    case 0->{b(p,x-.36f,-1.64f,z-.36f,.72f,3.2f,.72f,0xff654831);orb(p,x,1.75f,z,1.15f,0xff34753d);orb(p,x+side*.7f,1.45f,z+.6f,.82f,0xff4b914a);}
                    case 1->{b(p,x-.98f,-1.64f,z-.6f,1.96f,.42f,1.2f,0xff67725f);b(p,x-.94f,-1.22f,z-.52f,.42f,2.0f,1.05f,0xff8c957d);b(p,x+.52f,-1.22f,z-.52f,.42f,2.0f,1.05f,0xff8c957d);b(p,x-.94f,.78f,z-.52f,1.88f,.38f,1.05f,0xff647b57);b(p,x+.7f,.10f,z-.58f,.10f,.78f,.09f,0xff3a7644);}
                    default->{b(p,x-.85f,-1.64f,z-.75f,1.7f,.62f,1.5f,0xff677d5b);b(p,x-.5f,-1.02f,z-.45f,1f,.7f,.9f,0xff88916a);b(p,x+side*.8f,-1.64f,z+.7f,.42f,.55f,.5f,0xff3d8148);}
                }
            }
            case WINTER->{
                switch(variant%3){
                    case 0->{b(p,x-.18f,-1.64f,z-.18f,.36f,2.3f,.36f,0xff706051);for(int j=0;j<4;j++){float r=1.0f-.21f*j;b(p,x-r,-.9f+j*.55f,z-r,r*2,.56f,r*2,0xff52848b);b(p,x-r,-.36f+j*.55f,z-r,r*2,.10f,r*2,0xffe5f6fd);}}
                    case 1->{orb(p,x,-1.16f,z,.52f,0xffe1f1f8);orb(p,x,-.38f,z,.36f,0xffedf9fe);b(p,x-.48f,-.65f,z-.37f,.96f,.13f,.74f,0xff8b4d68);b(p,x-.05f,-.38f,z-.38f,.10f,.08f,.20f,0xffdc8a49);}
                    default->{b(p,x-1.05f,-1.64f,z-.75f,2.1f,.25f,1.5f,0xffa5bdcc);for(int j=-1;j<=1;j++){float h=1.1f+.34f*(j+1);b(p,x+j*.55f,-1.39f,z-.15f,.34f,h,.38f,0xffc6e5f4);b(p,x+j*.55f,-1.39f,z-.17f,.08f,h,.05f,0xff88bad9);}}
                }
            }
            case SUNSET->{
                switch(variant){
                    case 0->{b(p,x-.08f,-1.64f,z-.08f,.16f,3.45f,.16f,0xff3d3447);b(p,x-.08f,1.81f,z-.08f,side<0?1.1f:.18f,.15f,side>0?1.1f:.18f,0xff3d3447);b(p,x+(.22f*side),1.78f,z+.1f,.32f,.12f,.28f,0xffffd192);}
                    case 1,3->{float bx=x+side*1.7f,ht=variant==1?5.15f:3.65f,wd=variant==1?2.2f:2.5f;
                        b(p,bx-wd/2,-1.64f,z-1.1f,wd,ht,2.3f,variant==1?0xff60424f:0xff825367);
                        b(p,bx-wd/3,-1.64f+ht,z-.8f,wd*2/3,.65f,1.6f,0xff4c3848);
                        for(int j=0;j<3;j++){float yy=-1.1f+j*(ht-1)/3;b(p,bx-wd/4,yy,z-1.12f,.40f,.24f,.08f,0xffe6a779);b(p,bx+wd/8,yy,z-1.12f,.40f,.24f,.08f,0xffcb896e);}
                    }
                    case 2,4->{ // passing roadside cars; simple depth, glass and wheels
                        int paint=variant==2?0xffad4658:0xff468a94;b(p,x-.65f,-1.39f,z-1.08f,1.3f,.43f,2.16f,paint);b(p,x-.48f,-.96f,z-.36f,.96f,.40f,1.04f,0xff526a80);
                        b(p,x-.44f,-.92f,z-.39f,.88f,.29f,.05f,0xff93bacd);
                        for(float wx:new float[]{-.68f,.48f})for(float wz:new float[]{-.73f,.54f})b(p,x+wx,-1.64f,z+wz,.2f,.31f,.32f,0xff24242e);
                        b(p,x-.54f,-1.25f,z-1.10f,.21f,.12f,.05f,0xfff2dcb7);b(p,x+.33f,-1.25f,z-1.10f,.21f,.12f,.05f,0xfff2dcb7);
                    }
                    default->{b(p,x-.20f,-1.64f,z-.20f,.4f,3.7f,.4f,0xff5b394c);b(p,x-1.4f,1.95f,z-.3f,2.8f,.22f,.6f,0xff4f3046);b(p,x-.3f,2.07f,z-1.4f,.6f,.22f,2.8f,0xff4f3046);}
                }
            }
            case RETRO->{
                switch(variant%3){
                    case 0->{b(p,x-.62f,-1.64f,z-.62f,1.24f,2.45f,1.24f,0xff473166);b(p,x-.50f,.32f,z-.67f,1,.62f,.16f,c);b(p,x-.62f,-.85f,z-.70f,1.24f,.1f,.16f,c);}
                    case 1->{b(p,x-.98f,-1.64f,z-.35f,.24f,2.2f,.70f,0xff443260);b(p,x+.74f,-1.64f,z-.35f,.24f,2.2f,.70f,0xff443260);b(p,x-.98f,.56f,z-.35f,1.96f,.18f,.70f,c);}
                    default->{for(int j=-1;j<=1;j++){float h=.50f+Math.abs(j)*.45f;b(p,x+j*.56f-.25f,-1.64f,z-.28f,.50f,h,.56f,0xff4c326c);b(p,x+j*.56f-.25f,-1.64f+h,z-.28f,.50f,.08f,.56f,c);}}
                }
            }
            case HAUNTED->{
                switch(variant%3){
                    case 0->{b(p,x-.28f,-1.64f,z-.28f,.56f,2.76f,.56f,0xff3b3444);b(p,x-.5f,.94f,z-.5f,1f,.65f,1f,0xff494351);b(p,x-.43f,1.02f,z-.53f,.86f,.44f,.06f,0xffffc56f);b(p,x-.56f,1.58f,z-.56f,1.12f,.17f,1.12f,0xff302b39);}
                    case 1->{b(p,x-.75f,-1.64f,z-.45f,1.5f,.35f,.9f,0xff383641);b(p,x-.45f,-1.29f,z-.25f,.90f,1.05f,.5f,0xff5c5c69);b(p,x-.32f,-.24f,z-.21f,.64f,.16f,.42f,0xff656674);}
                    default->{b(p,x-.96f,-1.64f,z-.35f,.35f,2.2f,.7f,0xff383541);b(p,x+.61f,-1.64f,z-.35f,.35f,2.2f,.7f,0xff383541);b(p,x-.96f,.56f,z-.35f,1.92f,.35f,.7f,0xff504959);b(p,x-.12f,.05f,z-.12f,.24f,.52f,.24f,0xffcaa86c);}
                }
            }
            case MEGAPARTY->{}
        }
    }
    private static int tint(int rgb,int alpha){return (alpha<<24)|(rgb&0xffffff);}
    private static void partyLights(Boxes p,long t,double pulse){
        // Stationary fixtures; only light and low-opacity haze animate.
        double beat=.32+.68*pulse;
        for(int side:SIDES){
            for(int i=0;i<5;i++){float z=3+i*8f,x=side<0?-9.80f:9.68f;int c=NEON[Math.floorMod(i+(int)Math.floorMod(t/400L,NEON.length)+side,NEON.length)];
                int alpha=(int)(65+135*beat);b(p,x,.5f,z,.09f,.09f,2.6f,tint(c,alpha));b(p,x,2.8f,z+2.7f,.09f,1.65f,.09f,tint(c,alpha));
            }
            for(int fixture=0;fixture<2;fixture++){
                float bx=side*7.9f,bz=10+fixture*17f;double phase=t/1400.0+side*.7+fixture;
                float tx=side*2.5f+(float)Math.sin(phase)*2.4f,tz=bz-3+(float)Math.cos(phase)*4.5f;
                int c=NEON[Math.floorMod(fixture+side+(int)Math.floorMod(t/550L,NEON.length),NEON.length)];
                for(int k=0;k<7;k++){float f=k/7f,x=bx+(tx-bx)*f,y=4.4f+f*3.1f,z=bz+(tz-bz)*f;
                    b(p,x-.17f,y-.12f,z-.28f,.34f,.24f,.56f,tint(c,(int)((75+65*beat)*(1-f*.5f))));
                }
                // Haze rises at fixed wall-side emitters, away from the play lanes.
                for(int k=0;k<3;k++){double f=Math.floorMod(t+k*700L+fixture*500,2100L)/2100.0;float r=(float)(.25+.55*f);
                    int alpha=(int)(30*Math.sin(Math.PI*f));if(alpha>0)b(p,bx-r,-1.52f+(float)(f*2.4),bz-r,r*2,.28f,r*2,tint(0xb1c8dc,alpha));
                }
            }
        }
    }
}

