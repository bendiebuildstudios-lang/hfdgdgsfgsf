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
            switch(theme){
                case WORLD->{
                    b(p,x-.25f,-1.64f,z-.25f,.5f,2.85f,.5f,0xff805635);
                    orb(p,x,1.32f,z,1.18f,0xff459653);
                    b(p,x-1.2f,5.8f,z-1.1f,2.4f,.5f,2.2f,0xffeaf7ff);
                    b(p,x-.7f,6.3f,z-.6f,1.4f,.45f,1.2f,0xfff8fcff);
                }
                case IMMERSIVE->{
                    b(p,x-.25f,-1.64f,z-.25f,.50f,5f,.50f,0xff181b28);
                    b(p,x-.28f,3.2f,z-.28f,.56f,.12f,.56f,0xff3d4d65);
                    b(p,-3.4f,3.9f,z-.14f,6.8f,.14f,.28f,0xff232c3a);
                }
                case UFO->{
                    b(p,x-.34f,-1.64f,z-.34f,.68f,2.4f,.68f,0xff386766);
                    b(p,x-.40f,.0f,z-.40f,.80f,.13f,.80f,0xff7df4ba);
                    orb(p,x,1.15f,z,.72f,0xff698ba1);
                    b(p,x-1.05f,4.9f,z-.75f,2.1f,.25f,1.5f,0xff677e96);
                    orb(p,x,5.28f,z,.55f,0xff66c7b0);
                }
                case MEGAPARTY->{} // No moving props in the nightclub.
                case UNDERWATER->{
                    for(int j=0;j<3;j++){float dx=(j-1)*.55f;
                        b(p,x+dx-.15f,-1.64f,z+j*.28f,.3f,1.0f+j*.45f,.3f,0xff35a899);
                        orb(p,x+dx,-.28f+j*.45f,z+j*.28f,.37f,j==1?0xffa48cdd:0xff57d7b1);}
                    b(p,x-.72f,3.2f,z-.23f,1.44f,.47f,.54f,0xff58b8d2);
                    b(p,x+.72f,3.28f,z-.12f,.45f,.27f,.30f,0xff7fcbdb);
                }
                case VOLCANO->{
                    for(int j=0;j<4;j++){float r=1.3f-j*.27f;
                        b(p,x-r,-1.64f+j*.60f,z-r,r*2,.62f,r*2,shade(0xff61352e,1-j*.10f));}
                    b(p,x-.36f,.66f,z-.36f,.72f,.12f,.72f,0xffff7c29);
                    b(p,x-.14f,-1.64f,z-1.42f,.28f,.85f,.15f,0xffff7b25);
                    b(p,x-.85f,-1.62f,z+1.55f,1.7f,.04f,2.1f,0xffe95123);
                }
                case CANDYLAND->{
                    int sweet=CANDY[Math.floorMod(i+side,CANDY.length)];
                    // Candy cane with alternating stripes and bent, deep hook.
                    for(int j=0;j<7;j++)b(p,x-.19f,-1.64f+j*.38f,z-.19f,.38f,.38f,.38f,j%2==0?0xfffff4ed:0xffe94767);
                    b(p,x-.19f,1.02f,z-.19f,.85f,.38f,.38f,0xfffff4ed);
                    b(p,x+.48f,.60f,z-.19f,.38f,.80f,.38f,0xffe94767);
                    float lx=x+side*1.75f,lz=z+1.35f;
                    b(p,lx-.13f,-1.64f,lz-.13f,.26f,2.75f,.26f,0xffffead6);
                    orb(p,lx,1.38f,lz,.86f,sweet);
                    b(p,lx-.30f,1.13f,lz-.79f,.60f,.50f,.13f,0xfff9efe7);
                    orb(p,x+side*1.1f,-1.24f,z-1.35f,.42f,CANDY[(i+1)%CANDY.length]);
                    b(p,x-1.15f,-1.69f,z-1.05f,2.30f,.10f,2.1f,0xffe59fac);
                }
                case JUNGLE->{
                    b(p,x-.36f,-1.64f,z-.36f,.72f,3.2f,.72f,0xff654831);
                    orb(p,x,1.75f,z,1.15f,0xff34753d);
                    orb(p,x+side*.7f,1.45f,z+.6f,.82f,0xff4b914a);
                    b(p,x+side*1.35f-.5f,-1.64f,z+1f,1f,.8f,1f,0xff88916a);
                    b(p,x+side*1.35f-.3f,-.84f,z+1.2f,.6f,.7f,.6f,0xff687d50);
                }
                case WINTER->{
                    b(p,x-.18f,-1.64f,z-.18f,.36f,2.3f,.36f,0xff706051);
                    for(int j=0;j<4;j++){float r=1.0f-.21f*j; b(p,x-r,-.9f+j*.55f,z-r,r*2,.56f,r*2,0xff52848b);
                        b(p,x-r,-.36f+j*.55f,z-r,r*2,.10f,r*2,0xffe5f6fd);}
                    orb(p,x+side*1.65f,-1.05f,z+1.35f,.52f,0xffe5f6fd);
                }
                case SUNSET->{
                    b(p,x-.20f,-1.64f,z-.20f,.4f,3.7f,.4f,0xff5b394c);
                    b(p,x-1.4f,1.95f,z-.3f,2.8f,.22f,.6f,0xff4f3046);
                    b(p,x-.3f,2.07f,z-1.4f,.6f,.22f,2.8f,0xff4f3046);
                    b(p,x-1.12f,1.62f,z-.24f,.35f,.4f,.48f,0xff5b394c);
                    b(p,x+.78f,1.62f,z-.24f,.35f,.4f,.48f,0xff5b394c);
                }
                case RETRO->{
                    b(p,x-.62f,-1.64f,z-.62f,1.24f,2.45f,1.24f,0xff473166);
                    b(p,x-.50f,.32f,z-.67f,1,.62f,.16f,c);
                    b(p,x-.62f,-.85f,z-.70f,1.24f,.1f,.16f,c);
                    b(p,x-1.15f,-1.64f,z+1.6f,2.3f,.03f,.11f,0xff8654c8);
                }
                case HAUNTED->{
                    b(p,x-.28f,-1.64f,z-.28f,.56f,2.76f,.56f,0xff3b3444);
                    b(p,x-.5f,.94f,z-.5f,1f,.65f,1f,0xff494351);
                    b(p,x-.43f,1.02f,z-.53f,.86f,.44f,.06f,0xffffc56f);
                    b(p,x-.56f,1.58f,z-.56f,1.12f,.17f,1.12f,0xff302b39);
                    b(p,x+side*1.45f-.4f,-1.64f,z+1.45f,.8f,.9f,.4f,0xff6d7084);
                }
            }
            stations.add(new Station(i,List.copyOf(local)));
        }
        p=(x,y,z,w,h,d,c)->fixed.add(new Box(x,y,z,w,h,d,c));
        if(theme==RideScenery.SUNSET)orb(p,0f,6.8f,40f,2.9f,0xffffb966);
        if(theme==RideScenery.HAUNTED)orb(p,-5f,7.8f,40f,1.3f,0xffbac4d7);
        if(theme==RideScenery.MEGAPARTY){
            // A dark, empty club room with stationary narrow wall accents.
            for(int side:SIDES){float x=side<0?-9.96f:9.84f;
                for(int i=0;i<5;i++){float z=3+i*8f;b(p,x,.5f,z,.12f,.11f,2.6f,0xff353843);b(p,x,2.8f,z+2.7f,.12f,1.65f,.10f,0xff373746);}
            }
        }
        return new Geometry(List.copyOf(fixed),List.copyOf(stations));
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

