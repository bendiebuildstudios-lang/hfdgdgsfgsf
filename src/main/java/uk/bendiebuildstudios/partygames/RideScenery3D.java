package uk.bendiebuildstudios.partygames;

import java.util.ArrayList;
import java.util.List;
import java.util.EnumMap;

/** Block-scale, camera-depth geometry; purely decorative and never writes world blocks.
 * Local coordinates match the ride arena: +Z forwards, floor Y=-1.7, rails within |X|<1.5.
 * Each side contains at most six repeating scenic stations. Every motif has physical depth. */
final class RideScenery3D {
    @FunctionalInterface interface Boxes {void add(float x,float y,float z,float width,float height,float depth,int color);
        default void floor(float x,float y,float z,float width,float height,float depth,int color){add(x,y,z,width,height,depth,color);}
    }
    private static final int[] CANDY={0xfffa78b8,0xffb69aed,0xff80e4dc,0xffffd18e};
    private static final int[] NEON={0xffff5bd7,0xff40e9ea,0xffffc654,0xffab7fff,0xff8af67a};
    private static final int[] SIDES={-1,1};
    private record Box(float x,float y,float z,float w,float h,float d,int c,boolean ground){
        Box(float x,float y,float z,float w,float h,float d,int c){this(x,y,z,w,h,d,c,false);}
        void emit(Boxes p,float dz){if(ground)p.floor(x,y,z+dz,w,h,d,c);else p.add(x,y,z+dz,w,h,d,c);}
    }
    private static Boxes caching(List<Box> items){
        return new Boxes(){public void add(float x,float y,float z,float w,float h,float d,int c){items.add(new Box(x,y,z,w,h,d,c));}
            public void floor(float x,float y,float z,float w,float h,float d,int c){items.add(new Box(x,y,z,w,h,d,c,true));}};
    }
    static Boxes counted(Boxes target,int[] count,int limit){
        return new Boxes(){public void add(float x,float y,float z,float w,float h,float d,int c){if(count[0]<limit){target.add(x,y,z,w,h,d,c);count[0]++;}}
            public void floor(float x,float y,float z,float w,float h,float d,int c){if(count[0]<limit){target.floor(x,y,z,w,h,d,c);count[0]++;}}};
    }
    private record Station(int index,List<Box> boxes){}
    private record Geometry(List<Box> fixed,List<Station> stations){}
    private static final EnumMap<RideScenery,Geometry> CACHE=new EnumMap<>(RideScenery.class),EXTREME_CACHE=new EnumMap<>(RideScenery.class);
    private RideScenery3D(){}
    private static void b(Boxes sink,float x,float y,float z,float w,float h,float d,int c){sink.add(x,y,z,w,h,d,c);}
    private static int shade(int c,float f){return 0xff000000|((int)(((c>>16)&255)*f)<<16)|((int)(((c>>8)&255)*f)<<8)|(int)((c&255)*f);}
    /** Layered volumetric low-poly sphere, all layers have both width and depth. */
    private static void orb(Boxes p,float x,float y,float z,float r,int c){
        for(int i=-2;i<=2;i++){float k=(float)Math.sqrt(1-(i/2.8f)*(i/2.8f));float d=2*r*k;
            b(p,x-d/2,y+i*r*.38f,z-d/2,d,r*.4f,d,shade(c,.78f+.055f*(i+2)));}
    }
    static void draw(RideScenery theme,Boxes p,long t,double pulse){draw(theme,p,t,pulse,180000L);}
    static void draw(RideScenery theme,Boxes p,long t,double pulse,long duration){
        if(RideAdventureRoutes.supports(theme.name())){RideAdventureRoutes.draw3D(theme.name(),p,(id,x,y,z)->{if(id.startsWith("minecraft:lava[run=")&&id.endsWith("]")){int run=1;try{run=Math.max(1,Math.min(16,Integer.parseInt(id.substring(id.indexOf('=')+1,id.length()-1))));}catch(RuntimeException ignored){}b(p,x,y,z,1,.9f,run,previewBlockColor(id));}else b(p,x,y,z,1,1,1,previewBlockColor(id));},t,duration);return;}
        if(theme==RideScenery.WORLD){classicBlueSky(p,t);return;}
        if(RideFilmRoute.supports(theme)){RideFilmRoute.draw3D(theme,p,t,duration,true,pulse);return;}
        if(RideNaturalWorlds.supports(theme)){RideNaturalWorlds.draw3D(theme,p,t,duration,true,pulse);return;}
        if(RideNatureScenery.supports(theme)){RideNatureScenery.draw(theme,p,t,pulse,duration,true);return;}
        if(RideClassicRoutes.supports(theme)){RideClassicRoutes.draw3D(theme,p,t,pulse,duration,true);return;}
        if(theme==RideScenery.MEGAPARTY){
            // Identical pitch-black surfaces to Black Tunnel, never a colored room.
            Geometry black=CACHE.computeIfAbsent(RideScenery.IMMERSIVE,RideScenery3D::build);
            for(Box box:black.fixed())box.emit(p,0);
            syncedTunnelLights(p,t,pulse);return;
        }
        Geometry geometry=theme==RideScenery.IMMERSIVE?CACHE.computeIfAbsent(theme,RideScenery3D::build):EXTREME_CACHE.computeIfAbsent(theme,RideScenery3D::buildExtreme);
        for(Box box:geometry.fixed())box.emit(p,0);
        for(Station station:geometry.stations()){
            float z=RideScenery.stationZ(station.index(),theme==RideScenery.IMMERSIVE?6:12,t);if(z>46f)continue;
            for(Box box:station.boxes())box.emit(p,z);
        }
    }
    /** Retained internal compatibility only. All saved Extreme choices now use
     * identical standard detailed 3D geometry, with no second mode in the UI. */
    static void drawExtreme(RideScenery theme,Boxes p,long t,double pulse){draw(theme,p,t,pulse,180000L);}
    static void drawExtreme(RideScenery theme,Boxes p,long t,double pulse,long duration){draw(theme,p,t,pulse,duration);}
    private static void syncedTunnelLights(Boxes p,long t,double pulse){
        // The supplied pulse is the active authored or existing chart timeline,
        // not a fabricated song event. No solid wall lights and no full-room tint.
        double beat=Math.max(0,Math.min(1,pulse));if(beat<.018)return;
        for(int side:SIDES){
            for(int fixture=0;fixture<3;fixture++){
                float bx=side*3.10f,bz=5+fixture*9f,y=-.28f;
                int c=smoothNeon(t+fixture*620L+side*820L,1300);
                b(p,bx-.18f,y-.15f,bz-.06f,.36f,.30f,.12f,tint(c,(int)(beat*185)));
                b(p,bx-.08f,y-.045f,bz-.12f,.16f,.09f,.11f,tint(c,(int)(beat*242)));
                double phase=t/1700.0+fixture*.62+side*.34;
                for(int j=0;j<8;j++){
                    float f=j/8f,x=bx-side*(.84f+.19f*(float)Math.sin(phase))*f,z=bz+f*3.2f,
                          yy=y+f*(.42f+.18f*(float)Math.cos(phase));
                    b(p,x-.045f,yy-.038f,z-.05f,.09f,.076f,.48f,tint(c,(int)(beat*(180-55*f))));
                    b(p,x-.13f,yy-.12f,z-.06f,.26f,.24f,.48f,tint(c,(int)(beat*(48-20*f))));
                }
                // Soft particulate haze stays on the outer sides, below the note line.
                for(int j=0;j<4;j++){float f=Math.floorMod(t+j*700L+fixture*230L,2800L)/2800f,r=.13f+.20f*f;
                    int a=(int)(beat*42*Math.sin(Math.PI*f));if(a>0)b(p,bx-r,-1.50f+f*1.32f,bz-r,r*2,.23f,r*2,tint(c,a));}
            }
        }
    }
    /**
     * Genuine historical Blue Sky scenery (+1118, ae8eddfe), not another
     * version of the later distant 3D landscapes. Close, low clouds ride
     * along the cyan side wall; grass tufts travel next to the cart.
     * Only the tunnel length and continuous ring motion were modernized
     * for today's longer track; the original dimensions/colors are retained.
     */
    private static int previewBlockColor(String id){return id.contains("lava")||id.contains("magma")?0xffed672c:id.contains("nether")||id.contains("crimson")?0xff7b3341:id.contains("oak")?0xff966b37:id.contains("cobweb")?0xffd1d1d1:id.contains("lantern")||id.contains("shroomlight")?0xffffc878:0xff696762;}
    private static void classicBlueSky(Boxes p,long t){
        final int sky=0xff66baf4,grass=0xff67b44e;
        // Extend the original 22-block walls to the modern ~34-block track.
        // Far sky and ceiling hide real-world build leakage while keeping the
        // original cyan horizon. Unobstructed central lane remains exact.
        p.floor(-3.65f,-1.82f,-2.2f,7.30f,.12f,37.2f,0xff579b43);
        b(p,-3.65f,-1.64f,35f,7.30f,5.6f,.10f,sky);
        b(p,-3.65f,3.96f,-2.2f,7.30f,.10f,37.3f,sky);
        b(p,-3.65f,-1.64f,-2.3f,7.30f,5.6f,.10f,sky);
        for(int side:SIDES){
            float wallX=side<0?-3.65f:3.50f;
            b(p,wallX,-1.64f,-2.2f,.15f,5.6f,37.2f,sky);
            float grassX=side<0?-3.50f:1.55f;
            p.floor(grassX,-1.70f,-2.2f,1.95f,.10f,37.2f,grass);
            // Original cloud positions and silhouettes, low enough to be
            // visible near gameplay, with a full-ring (not per-slot) loop.
            double cloudTravel=Math.floorMod(t,13500L)*36.0/13500.0;
            for(int i=0;i<6;i++){
                float z=positiveMod(i*6.0-cloudTravel+(side<0?0:3.2)+3,36)-3;
                if(z< -2.8f||z>32.2f)continue;
                float cx=side<0?-3.46f:3.30f,cy=1.55f+(i%2)*.80f;
                b(p,cx,cy,z,.16f,.48f,2.30f,0xfff2f9ff);
                b(p,cx,cy+.36f,z+.42f,.16f,.43f,1.22f,0xfff9fcff);
                b(p,cx,cy+.14f,z+1.85f,.16f,.46f,.88f,0xffe9f3ff);
            }
            // At the original rail speed ~6.75 blocks/s. Preserve each
            // clump's location smoothly through the old 400ms boundary.
            double grassTravel=Math.floorMod(t,5600L)*37.8/5600.0;
            for(int i=0;i<14;i++){
                float z=positiveMod(.15+i*2.70-grassTravel+3,37.8)-3;
                if(z< -2.5f||z>34.3f)continue;
                float gx=side<0?-2.95f:2.80f;
                b(p,gx,-1.60f,z,.30f,.26f,.25f,0xff428e42);
                b(p,gx+(side<0?.28f:-.28f),-1.60f,z+.31f,.17f,.13f,.18f,0xff79c65b);
            }
        }
    }
    static float positiveMod(double x,double period){return (float)(x-Math.floor(x/period)*period);}
    private static void cloud(Boxes p,float x,float y,float z,int c){b(p,x-1.9f,y,z-.75f,3.8f,.35f,1.5f,shade(c,.9f));b(p,x-1.2f,y+.35f,z-.65f,2.4f,.45f,1.3f,c);b(p,x-.44f,y+.80f,z-.48f,1.4f,.25f,.96f,c);b(p,x+1.05f,y+.25f,z-.53f,1.45f,.32f,1.06f,c);}
    private static int[] extremePalette(RideScenery theme){return switch(theme){
        case WORLD->new int[]{0xff85c9f1,0xff559443,0xff85c9f1,0xffa4ba62};
        case UFO->new int[]{0xff071421,0xff253a35,0xff0d3033,0xff82d4b5};
        case UNDERWATER->new int[]{0xff123953,0xff2c716d,0xff145d79,0xff7cd2d7};
        case VOLCANO->new int[]{0xff5d1c25,0xff3a2527,0xff6c302b,0xffff8634};
        case CANDYLAND->new int[]{0xffc58cde,0xfff5b3c9,0xffcf91ce,0xfff6e2a8};
        case JUNGLE->new int[]{0xff38644b,0xff396330,0xff204937,0xff73a562};
        case WINTER->new int[]{0xff96b7dd,0xffcddfea,0xff96b7dd,0xffedf7ff};
        case SUNSET->new int[]{0xffdb745f,0xff723c58,0xff9e506d,0xffffcb82};
        case RETRO->new int[]{0xff190d36,0xff241b40,0xff301345,0xff62d9ec};
        case HAUNTED->new int[]{0xff222940,0xff343144,0xff252536,0xffb7c6cf};
        case DEADPOOL->new int[]{0xff3a192b,0xff28232a,0xff32232e,0xffca5364};
        case FRUITNINJA->new int[]{0xffc9bb83,0xff576944,0xff657e59,0xfff0cf78};
        case DISNEY_STITCH,DISNEY_BIGHERO,DISNEY_CARS,DISNEY_PIRATES,DISNEY_AVENGERS,DISNEY_UP,DISNEY_TOYSTORY,DISNEY_TANGLED->{int[] c=RideDisneyScenery.palette(theme);yield new int[]{c[1],c[2],c[0],c[3]};}
        default->new int[]{0xff000000,0xff000000,0xff000000,0xff000000};
    };}
    private static Geometry buildExtreme(RideScenery theme){
        var fixed=new ArrayList<Box>();var stations=new ArrayList<Station>();
        Boxes p=caching(fixed);
        int[] pal=extremePalette(theme);int sky=pal[0],floor=pal[1],wall=pal[2],accent=pal[3];
        p.floor(-15f,-1.84f,-5f,30f,.14f,52f,floor);
        b(p,-15.1f,-1.84f,-5f,.1f,17f,52f,wall);b(p,15f,-1.84f,-5f,.1f,17f,52f,wall);
        b(p,-15f,-1.84f,47f,30f,17f,.1f,sky);b(p,-15f,-1.84f,-5.1f,30f,17f,.1f,wall);
        b(p,-15f,15.16f,-5f,30f,.1f,52f,sky);
        // Track stays at the exact standard height; ground slopes begin outside the rails.
        for(int side:SIDES){float x=side<0?-14.8f:1.8f; 
            p.floor(x,-1.70f,-4f,13f,.04f,51f,shade(floor,.93f));
            for(int i=0;i<4;i++){float xx=side*(9.6f+(i%2)*2.3f),z=31f+i*4f;
                distant(theme,p,xx,z,i,side,pal);
            }
        }
        if(theme==RideScenery.SUNSET)orb(p,0,8.5f,44f,3.1f,0xffffbf75);
        if(theme==RideScenery.HAUNTED)orb(p,-7,9f,44f,1.8f,0xffbec5d7);
        if(theme==RideScenery.UFO)for(int j=0;j<18;j++)b(p,(j*31%270)*.1f-13.5f,8.5f+(j*23%46)*.1f,46.8f,.07f,.07f,.06f,0xff9de0d7);
        for(int i=0;i<12;i++)for(int side:SIDES){
            // Leave real breathing space between foreground landmarks, but use varied far layers.
            if(theme.sparseProps()&&!theme.stationVisible(i,side))continue;
            if(!theme.sparseProps()&&Math.floorMod(i+(side>0?1:0),4)==3)continue;
            var local=new ArrayList<Box>();Boxes q=(x,y,z,w,h,d,c)->local.add(new Box(x,y,z,w,h,d,c));
            float x=side*(4.5f+(i%3)*1.28f);
            int n=Math.floorMod(i+(side>0?2:0),theme.premium()||theme.collectionOnly()?12:6);
            Boxes detailed=(xx,y,zz,w,h,d,c)->q.add(xx,-1.64f+(y+1.64f)*1.22f,zz,w,h*1.22f,d,c);
            stationMotif(theme,detailed,x,0,side,i,n,NEON[Math.floorMod(i+side,NEON.length)]);
            // Grounded side strip carries a few subtle details, rather than extra large props.
            float xx=side*(7.4f+(i%2)*.65f);
            if(theme==RideScenery.WORLD){
                b(q,xx-1.6f,-1.62f,-1.1f,3.2f,.18f,2.2f,0xff649d46);
                for(int j=0;j<3;j++){float gx=xx-1+j*.83f,gz=(j%2)*.49f-.55f;b(q,gx,-1.43f,gz,.07f,.25f,.07f,0xff3b8035);b(q,gx-.07f,-1.19f,gz-.07f,.22f,.11f,.22f,j%2==0?0xffe9d771:0xfff7f0df);}
            }else if(theme==RideScenery.WINTER){
                b(q,xx-1.1f,-1.62f,-.9f,2.2f,.20f,1.8f,0xffe8f5fc);
            }else {
                b(q,xx-1.25f,-1.62f,-.8f,2.5f,.13f,1.6f,shade(floor,.98f));
                for(int j=0;j<2;j++)b(q,xx-.64f+j*.96f,-1.49f,-.38f,.25f,.28f,.25f,accent);
            }
            stations.add(new Station(i,List.copyOf(local)));
        }
        return new Geometry(List.copyOf(fixed),List.copyOf(stations));
    }
    private static void distant(RideScenery theme,Boxes p,float x,float z,int i,int side,int[] pal){
        int floor=pal[1],wall=pal[2],accent=pal[3];float h=2.0f+i%3;
        switch(theme){
            case WORLD,WINTER,DISNEY_UP,DISNEY_STITCH->{
                int grass=theme==RideScenery.WINTER?0xffc7dce9:0xff6da45d;
                b(p,x-2.0f,-1.64f,z-1.25f,4f,.7f,2.5f,grass);
                b(p,x-1.6f,-.94f,z-1f,3.2f,.55f,2f,shade(grass,.88f));
                b(p,x-1.2f,-.39f,z-.8f,2.4f,.45f,1.6f,grass);
            }
            case VOLCANO->{
                for(int j=0;j<4;j++){float w=3.6f-j*.57f;b(p,x-w/2,-1.64f+j*.76f,z-w/2,w,.76f,w,shade(wall,.76f+j*.05f));}
                if(i%2==0){b(p,x-.28f,-1.4f,z-1.84f,.56f,2.9f,.1f,accent);b(p,x-1.17f,-1.59f,z-2.1f,2.34f,.06f,.8f,0xffe87630);}
            }
            case UNDERWATER->{b(p,x-1.4f,-1.64f,z-1.4f,2.8f,1.0f,2.8f,shade(floor,.82f));for(int k=-1;k<=1;k++){float dx=k*.7f;b(p,x+dx-.16f,-.64f,z-.2f,.32f,1.8f+(k+i%2)*.4f,.4f,0xff459388);orb(p,x+dx,1.16f+(k+i%2)*.4f,z,.29f,accent);}}
            case JUNGLE->{b(p,x-.22f,-1.64f,z-.22f,.44f,4.5f,.44f,0xff79573d);orb(p,x,3.1f,z,1.45f,0xff3f7f4d);b(p,x-1.1f,-1.64f,z-1.6f,2.2f,.28f,2.4f,0xff547c44);}
            case CANDYLAND->{for(int k=0;k<3;k++){float xx=x+(k-1)*.8f;b(p,xx-.1f,-1.64f,z-.1f,.2f,2.4f+k*.35f,.2f,0xfff5ddea);orb(p,xx,.9f+k*.35f,z,.48f,CANDY[(i+k)%CANDY.length]);}}
            case UFO->{b(p,x-1.1f,-1.64f,z-1f,2.2f,h+1.3f,2f,wall);b(p,x-.8f,h-.34f,z-.8f,1.6f,.30f,1.6f,accent);b(p,x-.18f,-.7f,z-1.02f,.36f,h,.08f,accent);}
            case RETRO->{b(p,x-1.28f,-1.64f,z-.4f,2.56f,h+1f,.8f,wall);for(int j=0;j<4;j++){b(p,x-1.10f,-1.3f+j*.66f,z-.43f,2.2f,.075f,.08f,NEON[(i+j)%NEON.length]);}}
            case HAUNTED->{b(p,x-1.1f,-1.64f,z-.84f,2.2f,h+1.5f,1.68f,wall);b(p,x-.8f,h-.14f,z-.70f,1.6f,.7f,1.4f,shade(wall,.65f));for(int j=-1;j<=1;j++)b(p,x+j*.58f-.13f,-.3f,z-.86f,.26f,.45f,.08f,0xffb39d80);}
            default->{b(p,x-1.25f,-1.64f,z-1.03f,2.5f,h+1.8f,2.06f,wall);b(p,x-.84f,h+.16f,z-.74f,1.68f,.38f,1.48f,shade(wall,.82f));for(int j=0;j<3;j++)b(p,x-.75f,-.8f+j*.88f,z-1.05f,.30f,.22f,.08f,accent);if(i%2==0)b(p,x+.42f,-.8f,z-1.05f,.32f,2.2f,.08f,accent);}
        }
    }

    private static Geometry build(RideScenery theme){
        var fixed=new ArrayList<Box>();var stations=new ArrayList<Station>();
        Boxes p=caching(fixed);
        int sky=0xff0a1120,floor=0xff181b28,wall=0xff1f273c;
        switch(theme){
            case WORLD->{sky=0xff85c9f1;floor=0xff559443;wall=0xff99d8f8;}
            case IMMERSIVE->{sky=0xff000000;floor=0xff000000;wall=0xff000000;}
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
            case DEADPOOL->{sky=0xff3a192b;floor=0xff28232a;wall=0xff32232e;}
            case FRUITNINJA->{sky=0xffc9bb83;floor=0xff576944;wall=0xff657e59;}
            case DISNEY_STITCH,DISNEY_BIGHERO,DISNEY_CARS,DISNEY_PIRATES,DISNEY_AVENGERS,DISNEY_UP,DISNEY_TOYSTORY,DISNEY_TANGLED->{int[] c=RideDisneyScenery.palette(theme);sky=c[1];floor=c[2];wall=c[0];}
        }
        // Enclosed virtual scenery prevents real hotel walls/sky from leaking through the backdrop.
        p.floor(-10f,-1.82f,-4f,20f,.12f,47f,floor);
        b(p,-10.1f,-1.82f,-4f,.10f,13.5f,47f,wall);
        b(p,10f,-1.82f,-4f,.10f,13.5f,47f,wall);
        b(p,-10f,-1.82f,43f,20f,13.5f,.1f,sky);
        b(p,-10f,-1.82f,-4.1f,20f,13.5f,.1f,wall);
        b(p,-10f,11.68f,-4f,20f,.12f,47f,sky);
        // At the sides, two strips of contrasting terrain pass alongside the virtual cart.
        p.floor(-9.9f,-1.70f,-3f,8.2f,.06f,45f,shade(floor,.82f));
        p.floor(1.7f,-1.70f,-3f,8.2f,.06f,45f,shade(floor,.82f));
        if(theme!=RideScenery.MEGAPARTY&&theme!=RideScenery.IMMERSIVE)for(int i=0;i<(theme.extendedStations()?12:6);i++)for(int side:SIDES){
            if(!theme.stationVisible(i,side))continue;
            var local=new ArrayList<Box>();p=(x,y,z,w,h,d,c0)->local.add(new Box(x,y,z,w,h,d,c0));
            float z=0;
            float x=side*((theme.sparseProps()?5.15f:3.85f)+(i%2)*1.25f);
            int c=NEON[Math.floorMod(i+side,NEON.length)];
            Boxes raised=theme.sparseProps()?(xx,y,zz,w,h,d,col)->local.add(new Box(xx,-1.64f+(y+1.64f)*1.28f,zz,w,h*1.28f,d,col)):p;
            stationMotif(theme,raised,x,z,side,i,Math.floorMod(theme.sparseProps()?i/3+(side>0?2:0):i+(side>0?2:0),theme.extendedStations()?12:6),c);
            stations.add(new Station(i,List.copyOf(local)));
        }
        p=caching(fixed);
        if(theme.collectionOnly())RideDisneyScenery.distant3D(theme,p);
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
        if(theme==RideScenery.DEADPOOL)for(int side:SIDES)for(int j=0;j<4;j++){float xx=side*(4.8f+j*1.2f),zz=35+j*1.6f,h=3.5f+(j*7%5);b(p,xx-.55f,-1.64f,zz-.62f,1.1f,h,1.24f,0xff362632);b(p,xx-.35f,-1.64f+h,zz-.44f,.7f,.5f,.88f,0xff462d39);for(int k=0;k<2;k++)b(p,xx-.24f,-.5f+k*1.35f,zz-.65f,.20f,.16f,.05f,0xffdb6d65);}
        if(theme==RideScenery.FRUITNINJA)for(int side:SIDES)for(int j=0;j<3;j++){float xx=side*(4.5f+j*2.1f),zz=37+j*1.2f,h=2.2f+(j*5%3)*.9f;for(int k=0;k<3;k++){float r=1.1f-k*.27f;b(p,xx-r,-1.64f+k*h/3,zz-r,2*r,h/3,2*r,shade(0xff557953,1-k*.10f));}}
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
                float extra=variant%2==0?0f:.55f;b(p,x-.18f,-1.64f,z-.18f,.36f,2.5f+extra,.36f,0xff706051);
                for(int j=0;j<4;j++){float r=1.0f-.21f*j;b(p,x-r,-.9f+j*(.56f+extra*.20f),z-r,r*2,.56f+extra*.20f,r*2,0xff52848b);b(p,x-r,-.34f+j*(.56f+extra*.20f),z-r,r*2,.10f,r*2,0xffe5f6fd);}
            }
            case SUNSET->{
                switch(variant){
                    case 0->{b(p,x-.08f,-1.64f,z-.08f,.16f,3.45f,.16f,0xff3d3447);b(p,x-.08f,1.81f,z-.08f,side<0?1.1f:.18f,.15f,side>0?1.1f:.18f,0xff3d3447);b(p,x+(.22f*side),1.78f,z+.1f,.32f,.12f,.28f,0xffffd192);}
                    case 1,3->{float bx=x+side*1.7f,ht=variant==1?5.15f:3.65f,wd=variant==1?2.2f:2.5f;
                        b(p,bx-wd/2,-1.64f,z-1.1f,wd,ht,2.3f,variant==1?0xff60424f:0xff825367);
                        b(p,bx-wd/3,-1.64f+ht,z-.8f,wd*2/3,.65f,1.6f,0xff4c3848);
                        for(int j=0;j<3;j++){float yy=-1.1f+j*(ht-1)/3;b(p,bx-wd/4,yy,z-1.12f,.40f,.24f,.08f,0xffe6a779);b(p,bx+wd/8,yy,z-1.12f,.40f,.24f,.08f,0xffcb896e);}
                    }
                    case 2,4->{ // cars face along the track (-Z toward rider); long dimension is depth
                        int paint=variant==2?0xffad4658:0xff468a94;b(p,x-.65f,-1.39f,z-1.08f,1.3f,.43f,2.16f,paint);b(p,x-.48f,-.96f,z-.36f,.96f,.40f,1.04f,0xff526a80);
                        b(p,x-.44f,-.92f,z-.39f,.88f,.29f,.05f,0xff93bacd);
                        for(float wx:new float[]{-.68f,.48f})for(float wz:new float[]{-.73f,.54f})b(p,x+wx,-1.64f,z+wz,.2f,.31f,.32f,0xff24242e);
                        b(p,x-.54f,-1.25f,z-1.10f,.21f,.12f,.05f,0xfff2dcb7);b(p,x+.33f,-1.25f,z-1.10f,.21f,.12f,.05f,0xfff2dcb7);
                        b(p,x-.54f,-1.25f,z+1.08f,.21f,.11f,.05f,0xffad3643);b(p,x+.33f,-1.25f,z+1.08f,.21f,.11f,.05f,0xffad3643);
                        b(p,x-.58f,-1.34f,z-.02f,.07f,.13f,.22f,0xffb2b4b8);b(p,x+.51f,-1.34f,z-.02f,.07f,.13f,.22f,0xffb2b4b8);
                        b(p,x-.44f,-.92f,z+.68f,.88f,.29f,.05f,0xff7696ae);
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
            case DEADPOOL->deadpoolMotif(p,x,z,side,variant);
            case FRUITNINJA->fruitMotif(p,x,z,side,variant);
            case DISNEY_STITCH,DISNEY_BIGHERO,DISNEY_CARS,DISNEY_PIRATES,DISNEY_AVENGERS,DISNEY_UP,DISNEY_TOYSTORY,DISNEY_TANGLED->RideDisneyScenery.motif3D(theme,p,x,z,variant);
            case MEGAPARTY->{}
        }
    }
    private static void maskSign(Boxes p,float x,float y,float z){
        b(p,x-.61f,y-.62f,z-.08f,1.22f,1.24f,.18f,0xffb92b43);
        b(p,x-.48f,y-.16f,z-.10f,.38f,.48f,.06f,0xff23212a);b(p,x+.10f,y-.16f,z-.10f,.38f,.48f,.06f,0xff23212a);
        b(p,x-.40f,y+.02f,z-.13f,.23f,.13f,.04f,0xffeee9da);b(p,x+.17f,y+.02f,z-.13f,.23f,.13f,.04f,0xffeee9da);
    }
    private static void deadpoolMotif(Boxes p,float x,float z,int side,int n){
        int ink=0xff292631,red=0xffa32d42,steel=0xff535663,light=0xffe3b786;
        switch(n){
            case 0->{b(p,x-1.04f,-1.64f,z-.62f,2.08f,2.65f,1.24f,ink);b(p,x-1.08f,.90f,z-.67f,2.16f,.16f,1.34f,red);for(int j=-1;j<=1;j++)b(p,x+j*.55f-.15f,-.22f,z-.66f,.3f,.4f,.08f,light);}
            case 1->{b(p,x-1.15f,-1.64f,z-.86f,2.3f,1.7f,1.72f,0xff70474a);b(p,x-1.20f,.06f,z-.92f,2.4f,.17f,1.84f,red);b(p,x-.86f,-.58f,z-.9f,1.72f,.13f,.08f,light);b(p,x+.62f,-1.64f,z-.91f,.40f,1.08f,.10f,ink);}
            case 2->{b(p,x-.8f,-1.64f,z-.74f,1.6f,4f,1.48f,ink);b(p,x-.88f,2.36f,z-.82f,1.76f,.20f,1.64f,steel);b(p,x-.11f,.4f,z-.78f,.22f,1.75f,.08f,red);b(p,x-.62f,-1.2f,z-.78f,.22f,.4f,.08f,light);}
            case 3->{b(p,x-.96f,-1.64f,z-.44f,1.92f,2.45f,.88f,steel);b(p,x-.87f,-.38f,z-.50f,1.74f,1.10f,.08f,red);maskSign(p,x,.10f,z-.60f);}
            case 4->{b(p,x-.72f,-1.36f,z-1.02f,1.44f,.42f,2.04f,red);b(p,x-.54f,-.94f,z-.36f,1.08f,.42f,1.06f,ink);b(p,x-.48f,-.90f,z-.40f,.96f,.30f,.07f,0xff91adb5);for(float wx:new float[]{-.75f,.55f})for(float wz:new float[]{-.70f,.53f})b(p,x+wx,-1.64f,z+wz,.20f,.31f,.31f,0xff171820);}
            case 5->{for(int j=0;j<4;j++){float h=.55f+j*.42f;b(p,x-.88f+j*.42f,-1.64f,z-.67f,.40f,h,1.34f,steel);b(p,x-.88f+j*.42f,-1.64f+h,z-.69f,.40f,.06f,1.38f,red);}}
            case 6->{b(p,x-1.05f,-1.64f,z-.36f,.32f,2.75f,.72f,ink);b(p,x+.73f,-1.64f,z-.36f,.32f,2.75f,.72f,ink);b(p,x-1.05f,1.11f,z-.36f,2.10f,.34f,.72f,red);b(p,x-.63f,1.45f,z-.38f,1.26f,.12f,.76f,steel);}
            case 7->{b(p,x-1.03f,-1.64f,z-.85f,2.06f,.94f,1.70f,0xff885743);b(p,x-1.08f,-.70f,z-.9f,2.16f,.14f,1.8f,light);b(p,x-.8f,-.56f,z+.62f,.13f,1.55f,.13f,steel);b(p,x+.67f,-.56f,z+.62f,.13f,1.55f,.13f,steel);b(p,x-.96f,.99f,z-.8f,1.92f,.18f,1.6f,red);for(int j=-1;j<=1;j++)b(p,x+j*.46f-.16f,-.55f,z-.40f,.32f,.26f,.44f,0xffe0ae66);}
            case 8->{b(p,x-1.06f,-1.64f,z-.75f,2.12f,3.2f,1.5f,ink);for(int j=0;j<3;j++){b(p,x-.61f,-.90f+j*.70f,z-.80f,.25f,.16f,.10f,red);b(p,x+.34f,-.9f+j*.70f,z-.80f,.25f,.16f,.10f,light);}}
            case 9->{b(p,x-.95f,-1.64f,z-.52f,.3f,2.3f,1.04f,steel);b(p,x+.65f,-1.64f,z-.52f,.3f,2.3f,1.04f,steel);b(p,x-.95f,.66f,z-.54f,1.90f,.23f,1.08f,red);b(p,x-.12f,.35f,z-.58f,.24f,.24f,.08f,light);}
            case 10->{b(p,x-1.05f,-1.64f,z-.71f,2.1f,.72f,1.42f,ink);b(p,x-.67f,-.92f,z-.59f,1.34f,1.13f,1.18f,steel);maskSign(p,x,-.13f,z-.70f);}
            default->{b(p,x-.85f,-1.64f,z-.83f,1.7f,.58f,1.66f,ink);b(p,x-.56f,-1.06f,z-.58f,1.12f,.62f,1.16f,steel);b(p,x-.14f,-.44f,z-.2f,.28f,1.4f,.4f,red);b(p,x-.57f,.96f,z-.35f,1.14f,.12f,.70f,light);}
        }
    }
    private static void fruitMotif(Boxes p,float x,float z,int side,int n){
        int wood=0xff80543d,leaf=0xff568651,ripe=CANDY[n%CANDY.length];
        switch(n){
            case 0->{b(p,x-.22f,-1.64f,z-.22f,.44f,2.6f,.44f,wood);orb(p,x,1.12f,z,1.02f,leaf);orb(p,x-.60f,.76f,z+.3f,.22f,0xffd34b43);}
            case 1->{b(p,x-1.02f,-1.64f,z-.76f,2.04f,.54f,1.52f,wood);for(int j=-1;j<=1;j++)orb(p,x+j*.56f,-.95f,z,.30f,j%2==0?0xffe59e42:0xffb64c45);}
            case 2->{for(int j=-1;j<=1;j++){float xx=x+j*.48f,h=2.5f+(j%2)*.3f;b(p,xx-.08f,-1.64f,z-.08f,.16f,h,.16f,0xff67994a);b(p,xx-.15f,-.1f,z-.15f,.30f,.12f,.30f,0xffa5bd73);}}
            case 3->{b(p,x-.96f,-1.64f,z-.36f,.38f,2.5f,.72f,wood);b(p,x+.58f,-1.64f,z-.36f,.38f,2.5f,.72f,wood);b(p,x-1.06f,.86f,z-.45f,2.12f,.24f,.9f,0xffbd5347);b(p,x-.64f,1.10f,z-.50f,1.28f,.17f,1f,0xffedbf72);}
            case 4->{b(p,x-.82f,-1.64f,z-.82f,1.64f,1.06f,1.64f,wood);b(p,x-.84f,-.58f,z-.84f,1.68f,.13f,1.68f,0xffe2a95d);b(p,x-.06f,-1.64f,z-.86f,.12f,1.06f,.09f,0xffd7aa64);}
            case 5->{b(p,x-.18f,-1.64f,z-.18f,.36f,2.25f,.36f,wood);orb(p,x,.75f,z,.50f,0xffe99252);b(p,x-.53f,1.24f,z-.4f,1.06f,.13f,.8f,0xffd55a45);}
            case 6->{b(p,x-1.10f,-1.64f,z-.7f,2.20f,1.06f,1.4f,0xff566d58);b(p,x-.62f,-.58f,z-.47f,1.24f,1.3f,.94f,0xff374f4c);b(p,x-.15f,-1.64f,z-.75f,.30f,2.2f,.10f,0xff7acbc7);}
            case 7->{orb(p,x-.52f,-1.1f,z,.52f,0xff9b6ac1);orb(p,x+.6f,-1.16f,z+.30f,.46f,0xffe58b40);b(p,x-1.1f,-1.64f,z-.8f,2.2f,.09f,1.6f,wood);}
            case 8->{b(p,x-1.02f,-1.64f,z-.22f,2.04f,2.2f,.44f,0xffc6ac82);for(int j=-1;j<=1;j++)b(p,x+j*.6f-.05f,-1.64f,z-.26f,.10f,2.2f,.07f,wood);b(p,x-1.02f,-.60f,z-.29f,2.04f,.10f,.08f,wood);}
            case 9->{b(p,x-.2f,-1.64f,z-.2f,.4f,3.1f,.4f,wood);orb(p,x,1.7f,z,1.06f,leaf);orb(p,x+side*.72f,.9f,z+.4f,.34f,ripe);}
            case 10->{b(p,x-1.05f,-1.64f,z-.76f,2.1f,.82f,1.52f,0xff9f704c);b(p,x-1.09f,-.82f,z-.8f,2.18f,.16f,1.6f,0xffe0bb69);for(int j=-1;j<=1;j++)orb(p,x+j*.57f,-.51f,z,.23f,ripe);}
            default->{b(p,x-.88f,-1.64f,z-.32f,.28f,2.3f,.64f,wood);b(p,x+.60f,-1.64f,z-.32f,.28f,2.3f,.64f,wood);b(p,x-.88f,.66f,z-.32f,1.76f,.22f,.64f,leaf);orb(p,x,.20f,z,.40f,ripe);}
        }
    }
    private static void farUfo(Boxes p,long t){
        float x=(float)Math.sin(t/2500.0)*6.3f,y=7.6f,z=38.8f;
        b(p,x-1.95f,y,z-.92f,3.90f,.20f,1.84f,0xff435f79);
        b(p,x-1.65f,y+.2f,z-.78f,3.30f,.24f,1.56f,0xff7c8ba3);
        b(p,x-1.22f,y+.44f,z-.57f,2.44f,.20f,1.14f,0xff9da6b7);
        orb(p,x,y+.78f,z,.52f,0xff63d2bf);
        for(int k=-2;k<=2;k++)b(p,x+k*.66f-.09f,y+.12f,z-.96f,.18f,.10f,.12f,0xffdbfa91);
    }
    private static int smoothNeon(long t,int period){int i=(int)Math.floorMod(Math.floorDiv(t,period),NEON.length);double f=Math.floorMod(t,(long)period)/(double)period;f=f*f*(3-2*f);int a=NEON[i],b=NEON[(i+1)%NEON.length];return 0xff000000|((int)(((a>>16)&255)*(1-f)+((b>>16)&255)*f)<<16)|((int)(((a>>8)&255)*(1-f)+((b>>8)&255)*f)<<8)|(int)((a&255)*(1-f)+(b&255)*f);}
    private static int tint(int rgb,int alpha){return (alpha<<24)|(rgb&0xffffff);}
    private static void closePartyRoom(Boxes p){
        p.floor(-3.60f,-1.82f,-4f,7.20f,.12f,47f,0xff14131c);
        b(p,-3.62f,-1.7f,-4f,.10f,5.0f,47f,0xff171528);b(p,3.52f,-1.7f,-4f,.10f,5.0f,47f,0xff171528);
        b(p,-3.60f,-1.7f,43f,7.20f,5.0f,.10f,0xff171528);b(p,-3.60f,-1.7f,-4.1f,7.2f,5.0f,.10f,0xff171528);
        b(p,-3.60f,3.3f,-4f,7.20f,.10f,47f,0xff100e1c);
        p.floor(-3.50f,-1.7f,-3f,1.75f,.06f,45f,0xff211d32);p.floor(1.75f,-1.7f,-3f,1.75f,.06f,45f,0xff211d32);
    }
    private static void partyLights(Boxes p,long t,double pulse){
        // Stationary fixtures; only light and low-opacity haze animate.
        double beat=.32+.68*pulse;
        for(int side:SIDES){
            for(int band=0;band<4;band++){float x=side<0?-3.49f:3.43f,z=band*10f+1f;int c=smoothNeon(t+band*410L+side*820L,2100);b(p,x,-1.6f,z,.06f,4.7f,10f,tint(c,(int)(48+25*pulse)));}
            for(int i=0;i<5;i++){float z=3+i*8f,x=side<0?-3.44f:3.36f;int c=smoothNeon(t+i*320L+side*960L,760);
                int alpha=(int)(65+135*beat);b(p,x,.5f,z,.09f,.09f,2.6f,tint(c,alpha));b(p,x,1.2f,z+2.7f,.09f,1.2f,.09f,tint(c,alpha));
            }
            for(int fixture=0;fixture<2;fixture++){
                float bx=side*3.20f,bz=6+fixture*17f;double phase=t/1400.0+side*.7+fixture;
                float tx=side*(2.35f+(float)Math.sin(phase)*.30f),tz=bz-2+(float)Math.cos(phase)*3.0f;
                int c=smoothNeon(t+fixture*600L+side*820L,920);
                for(int k=0;k<10;k++){float f=k/10f,x=bx+(tx-bx)*f,y=.10f+f*(1.2f+(float)Math.sin(phase)*.38f),z=bz+(tz-bz)*f;
                    b(p,x-.18f,y-.09f,z-.25f,.36f,.18f,.50f,tint(c,(int)((85+85*beat)*(1-f*.35f))));
                    b(p,x-.06f,y-.027f,z-.19f,.12f,.054f,.38f,tint(c,(int)((130+95*beat)*(1-f*.25f))));
                }
                // Haze rises at fixed wall-side emitters, away from the play lanes.
                for(int k=0;k<5;k++){double f=Math.floorMod(t+k*540L+fixture*500,2700L)/2700.0;float r=(float)(.23+.40*f);
                    int alpha=(int)(61*Math.sin(Math.PI*f));if(alpha>0)b(p,bx-r-side*(float)(f*.35),-1.52f+(float)(f*1.7),bz-r,r*2,.28f+(.17f*(float)f),r*2,tint(0xb1c8dc,alpha));
                }
            }
        }
    }
}

