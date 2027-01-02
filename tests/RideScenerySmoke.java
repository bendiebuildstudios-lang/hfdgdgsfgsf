package uk.bendiebuildstudios.partygames;
import java.util.*;

public final class RideScenerySmoke {
    record Frame(long hash,int count) {}
    static Frame frame(RideScenery s,int w,int h,long t){
        long[] hash={1};int[] count={0};
        s.draw((x,y,bw,bh,c)->{
            if(x<0||y<0||bw<1||bh<1||x+bw>w||y+bh>h)throw new AssertionError("Out of bounds: "+s);
            count[0]++;hash[0]=31*hash[0]+Objects.hash(x,y,bw,bh,c);
        },w,h,t,.35);
        return new Frame(hash[0],count[0]);
    }
    public static void main(String[] args){
        if(RideScenery.values().length!=27||RideScenery.parse("mega_party")!=RideScenery.MEGAPARTY)throw new AssertionError("Theme entry points");
        Set<Long> distinct=new HashSet<>();Set<Integer> volumes=new HashSet<>();
        int adventure=0;for(var s:RideScenery.values())if(RideAdventureRoutes.supports(s.name())){adventure++;if(s.collectionOnly()||s.premium()||!RideScenery.names().contains(s.id())||s.legacyDimension()!=RideScenery.Dimension.THREE_D)throw new AssertionError("Adventure theme must be public and default to 3D: "+s);}
        if(adventure!=5)throw new AssertionError("Five distinct adventure styles");
        for(RideScenery s:RideScenery.values()){
            if(RideScenery.parse(s.id())!=s)throw new AssertionError("Round-trip "+s);
            Frame a=frame(s,320,180,0),b=frame(s,320,180,523);
            if(a.equals(b)||a.count()<(s==RideScenery.IMMERSIVE?19:RideAdventureRoutes.supports(s.name())?24:40)||!distinct.add(a.hash()))throw new AssertionError("Static or duplicate theme "+s);
            if(!a.equals(frame(s,320,180,0)))throw new AssertionError("Non-deterministic");
            int[] volumeHash={1},boxes={0};for(long time:new long[]{-3000L,0L,500L,8999L}){volumeHash[0]=1;boxes[0]=0;RideScenery3D.draw(s,(x,y,z,w,d,h,c)->{if(!Float.isFinite(x+y+z+w+d+h)||w<=0||d<=0||h<=0)throw new AssertionError("Invalid 3D box "+s);boxes[0]++;volumeHash[0]=31*volumeHash[0]+c;},time,.5);if(boxes[0]<(s==RideScenery.IMMERSIVE?8:12)||boxes[0]>650)throw new AssertionError("3D budget "+s+" "+boxes[0]);}if(!volumes.add(volumeHash[0]))throw new AssertionError("Duplicate 3D theme "+s);
            for(int[] dimension:new int[][]{{12,12},{120,84},{1920,1080}})for(long t:new long[]{-3000,0,12345,9000000}){
                if(frame(s,dimension[0],dimension[1],t).count()>4000)throw new AssertionError("Unbounded effects");
            }
        }
        for(var dim:RideScenery.Dimension.values())if(RideScenery.Dimension.parse(dim.title)!=dim)throw new AssertionError("Mode round-trip");
        if(RideScenery.WORLD.legacyDimension()!=RideScenery.Dimension.THREE_D||RideScenery.CANDYLAND.legacyDimension()!=RideScenery.Dimension.TWO_D)throw new AssertionError("Legacy mode migration");
        // The old one-second modulo reset teleported every scenic motif by
        // one complete slot. Verify the same identity retains its depth across
        // each millisecond boundary; only the faded near-to-far wrap is allowed.
        for(long boundary=-3000;boundary<=13000;boundary+=1000){
            long before=boundary-1,after=boundary;
            for(int i=0;i<12;i++){
                int id=RideScenery.stationIdentity(i,12,before),match=-1;
                for(int j=0;j<12;j++)if(RideScenery.stationIdentity(j,12,after)==id){match=j;break;}
                if(match<0)throw new AssertionError("Lost station identity");
                double a=RideScenery.stationApproach(i,12,before),b=RideScenery.stationApproach(match,12,after);
                if(a>.99&&b<.01){if(RideScenery.stationFade(a)>.001||RideScenery.stationFade(b)>.001)throw new AssertionError("Visible wrapped station");}
                else if(Math.abs(a-b)>.0001)throw new AssertionError("One-second jump: "+a+" -> "+b);
            }
            for(int i=0;i<6;i++){
                float a=RideScenery.stationZ(i,before),b=RideScenery.stationZ(i,after);
                if(Math.abs(a-b)>.02&&!(a< -2.7f&&b>35f))throw new AssertionError("3D station reset: "+a+" -> "+b);
            }
        }
        // Every visible absolute station keeps its identity across rollover; left/right
        // motifs differ, and shuffled complete blocks avoid the old 12-second loop.
        for(int count:new int[]{2,3,6,8,12,16})for(int salt=0;salt<27;salt++){
            for(long group=-2;group<45;group++){
                Set<Integer> left=new HashSet<>(),right=new HashSet<>();
                for(int i=0;i<count;i++){
                    long n=group*count+i;int a=RideScenery.scenicVariant(n,-1,count,salt),b=RideScenery.scenicVariant(n,1,count,salt);
                    if(a==b||a<0||b<0||a>=count||b>=count)throw new AssertionError("Mirrored prop");
                    left.add(a);right.add(b);
                }
                if(left.size()!=count||right.size()!=count)throw new AssertionError("Missing motif");
            }
            boolean varied=false;
            for(long n=0;n<100;n++)if(RideScenery.scenicVariant(n,-1,count,salt)!=RideScenery.scenicVariant(n+12,-1,count,salt)){varied=true;break;}
            if(!varied)throw new AssertionError("Fixed 12-second motif loop");
        }
        for(long b=-3000;b<=600000;b+=1000)for(int depth=1;depth<12;depth++)
            if(RideScenery.absoluteStation(depth,b-1)!=RideScenery.absoluteStation(depth-1,b))
                throw new AssertionError("Prop identity changed at rollover");
        // Nightclub has only stationary solids; moving light/smoke is translucent.
        List<String> solidsA=new ArrayList<>(),solidsB=new ArrayList<>();
        RideScenery3D.draw(RideScenery.MEGAPARTY,(x,y,z,w,h,d,c)->{if((c>>>24)==255)solidsA.add(x+":"+y+":"+z+":"+w+":"+h+":"+d+":"+c);},0,.15);
        RideScenery3D.draw(RideScenery.MEGAPARTY,(x,y,z,w,h,d,c)->{if((c>>>24)==255)solidsB.add(x+":"+y+":"+z+":"+w+":"+h+":"+d+":"+c);},731,.85);
        if(!solidsA.equals(solidsB)||solidsA.size()!=8)throw new AssertionError("Synced lights must keep eight fixed black surfaces");
        for(String solid:solidsA)if(!solid.endsWith(":-16777216"))throw new AssertionError("Synced lights solid geometry not pitch black");
        int[] zero={0},active={0};RideScenery3D.draw(RideScenery.MEGAPARTY,(x,y,z,w,h,d,c)->zero[0]++,0,0);
        RideScenery3D.draw(RideScenery.MEGAPARTY,(x,y,z,w,h,d,c)->{if((c>>>24)<255)active[0]++;},0,.9);
        if(zero[0]!=8||active[0]<10)throw new AssertionError("Synced lights pulse must switch translucent lights only");
        for(RideScenery s:RideScenery.values()){
            List<String> a=new ArrayList<>(),b=new ArrayList<>();
            RideScenery3D.draw(s,(x,y,z,w,h,d,c)->a.add(x+":"+y+":"+z+":"+w+":"+h+":"+d+":"+c),523,.5);
            RideScenery3D.drawExtreme(s,(x,y,z,w,h,d,c)->b.add(x+":"+y+":"+z+":"+w+":"+h+":"+d+":"+c),523,.5);
            if(!a.equals(b))throw new AssertionError("Legacy detailed alias differs from standard: "+s);
        }
        for(RideScenery theme:RideScenery.values()){
            boolean[] ground={false};int w=1893,h=927,hy=h*35/100;
            theme.draw((x,y,bw,bh,c)->{if(x==0&&y==hy&&bw==w&&bh==h-hy)ground[0]=true;},w,h,1200,.35);
            if(!ground[0])throw new AssertionError("Ground horizon does not meet track vanishing point: "+theme);
        }
        if(RideScenery.Dimension.parse("Scenic3D")!=RideScenery.Dimension.SCENIC_3D)throw new AssertionError("Scenic mode persistence");
        for(long t:new long[]{-3000,0,1000,8000,60000,9000000}){
            for(float z:new float[]{-4,0,2.65f,8})if(RideRouteVisual.x(z,t)!=0||RideRouteVisual.y(z,t)!=0)throw new AssertionError("Hit region must stay fixed");
            if(Math.abs(RideRouteVisual.x(8.001f,t))>.001||Math.abs(RideRouteVisual.y(8.001f,t))>.001)throw new AssertionError("Discontinuous route start");
            for(float z=9;z<=43;z+=.25f)if(!Float.isFinite(RideRouteVisual.x(z,t)+RideRouteVisual.y(z,t))||Math.abs(RideRouteVisual.x(z,t))>RideRouteVisual.MAX_X+.001||Math.abs(RideRouteVisual.y(z,t))>RideRouteVisual.MAX_Y+.001)throw new AssertionError("Route outside bound");
        }
        if(RideRouteVisual.segments(.5f)!=1||RideRouteVisual.segments(47f)>12)throw new AssertionError("Route geometry budget");
        if(RideRouteVisual.x(28,0)==RideRouteVisual.x(28,1000))throw new AssertionError("Route must vary over time");
        if(Arrays.stream(RideScenery.values()).filter(RideScenery::premium).count()!=2||!RideScenery.DEADPOOL.premium()||!RideScenery.FRUITNINJA.premium())throw new AssertionError("Only premium new themes are marked locked");
        if(RideScenery.parse("fruit_ninja")!=RideScenery.FRUITNINJA||RideScenery.parse("Deadpool")!=RideScenery.DEADPOOL)throw new AssertionError("Premium theme IDs");
        Set<Integer> fruitKinds=new HashSet<>();for(long t=0;t<10000;t+=137){int k=RidePremiumTargets.fruit(t,0);if(k!=RidePremiumTargets.fruit(t,0)||k<0||k>=6)throw new AssertionError("Fruit must be deterministic");fruitKinds.add(k);}
        if(fruitKinds.size()!=6)throw new AssertionError("Missing varied fruit models");
        for(int k=0;k<6;k++){
            int[] count={0};RidePremiumTargets.draw3D((x,y,z,w,h,d,c)->{if(x<-.001||y<-.001||z<-.001||x+w>.501||y+h>.501||z+d>.251||w<=0||h<=0||d<=0)throw new AssertionError("Fruit exceeded original hitbox");count[0]++;},0,0,0,.5f,.5f,.25f,k);
            if(count[0]<2||count[0]>8)throw new AssertionError("Fruit geometry budget");
            Set<Integer> colors=new HashSet<>();RidePremiumTargets.draw2D((x,y,w,h,c)->colors.add(c),40,40,28,k,0xff31b8ff);
            if(!colors.contains(0xff31b8ff))throw new AssertionError("Lane rim missing");
        }
        for(long boundary=0;boundary<=12000;boundary+=1000)for(int i=0;i<12;i++){float a=RideScenery.stationZ(i,12,boundary-1),b=RideScenery.stationZ(i,12,boundary);if(Math.abs(a-b)>.02&&!(a< -2.7f&&b>73f))throw new AssertionError("Premium station loop discontinuity");}
        for(var theme:RideScenery.values())if(theme.sparseProps()){
            for(int side:new int[]{-1,1}){int occupied=0;for(int i=0;i<12;i++)if(theme.stationVisible(i,side))occupied++;if(occupied!=4)throw new AssertionError("Sparse station budget "+theme);}
        }
        int[] black={0};RideScenery3D.draw(RideScenery.IMMERSIVE,(x,y,z,w,h,d,c)->{if(c!=0xff000000)throw new AssertionError("Black tunnel solid color");black[0]++;},0,.5);if(black[0]!=8)throw new AssertionError("Black tunnel side props present");
        List<Float> ufoA=new ArrayList<>(),ufoB=new ArrayList<>();
        RideScenery3D.draw(RideScenery.UFO,(x,y,z,w,h,d,c)->{if(y>7&&z>37&&c==0xff435f79)ufoA.add(x);},0,.5);
        RideScenery3D.draw(RideScenery.UFO,(x,y,z,w,h,d,c)->{if(y>7&&z>37&&c==0xff435f79)ufoB.add(x);},1200,.5);
        if(ufoA.size()!=1||ufoB.size()!=1||ufoA.equals(ufoB))throw new AssertionError("Far background UFO motion missing");
        if(RideScenery.Dimension.parse("3D EXTREME")!=RideScenery.Dimension.EXTREME_3D||RideScenery.Dimension.parse("extreme3d")!=RideScenery.Dimension.EXTREME_3D)throw new AssertionError("Extreme mode persistence");
        for(var theme:RideScenery.values()){int[] count={0};RideScenery3D.drawExtreme(theme,(x,y,z,w,h,d,c)->{if(!Float.isFinite(x+y+z+w+h+d)||w<=0||h<=0||d<=0)throw new AssertionError("Invalid Extreme geometry");count[0]++;},1560,.42);if(count[0]<8||count[0]>650)throw new AssertionError("Extreme geometry budget "+theme+" "+count[0]);}
        List<Float> cloudsA=new ArrayList<>(),cloudsB=new ArrayList<>(),grassA=new ArrayList<>(),grassB=new ArrayList<>();
        boolean[] exactWall={false},exactGrass={false};
        RideScenery3D.drawExtreme(RideScenery.WORLD,(x,y,z,w,h,d,c)->{if(c==0xfff2f9ff&&y>=1.55f&&y<=2.36f)cloudsA.add(z);if(c==0xff428e42)grassA.add(z);if(x==-3.65f&&c==0xff66baf4&&w==.15f)exactWall[0]=true;if(x==-3.50f&&c==0xff67b44e&&w==1.95f)exactGrass[0]=true;},0,.5);
        RideScenery3D.drawExtreme(RideScenery.WORLD,(x,y,z,w,h,d,c)->{if(c==0xfff2f9ff&&y>=1.55f&&y<=2.36f)cloudsB.add(z);if(c==0xff428e42)grassB.add(z);},1400,.5);
        if(cloudsA.isEmpty()||cloudsA.equals(cloudsB)||grassA.isEmpty()||grassA.equals(grassB)||!exactWall[0]||!exactGrass[0])throw new AssertionError("Historical Blue Sky wall/grass/cloud geometry or motion missing");
        if(!RideScenery.WORLD.supportsDimension(RideScenery.Dimension.THREE_D)||!RideScenery.WORLD.supportsDimension(RideScenery.Dimension.TWO_D)||RideScenery.WORLD.supportsDimension(RideScenery.Dimension.SCENIC_3D)||RideScenery.WORLD.supportsDimension(RideScenery.Dimension.EXTREME_3D)||!RideScenery.UFO.supportsDimension(RideScenery.Dimension.THREE_D))throw new AssertionError("Blue Sky mode availability");
        for(var single:new RideScenery[]{RideScenery.WORLD,RideScenery.IMMERSIVE,RideScenery.UFO})if(single.supportsDimension(RideScenery.Dimension.EXTREME_3D)||!single.supportsDimension(RideScenery.Dimension.THREE_D))throw new AssertionError("Single detailed 3D "+single);
        for(var any:RideScenery.values())if(any.supportsDimension(RideScenery.Dimension.SCENIC_3D)||any.supportsDimension(RideScenery.Dimension.EXTREME_3D)||!any.supportsDimension(RideScenery.Dimension.TWO_D)||!any.supportsDimension(RideScenery.Dimension.THREE_D))throw new AssertionError("Only 2D and 3D available");
        for(var film:RideScenery.values())if(film.collectionOnly()||film==RideScenery.DEADPOOL){if(!film.supportsDimension(RideScenery.Dimension.TWO_D)||!film.supportsDimension(RideScenery.Dimension.THREE_D)||film.supportsDimension(RideScenery.Dimension.SCENIC_3D)||film.supportsDimension(RideScenery.Dimension.EXTREME_3D))throw new AssertionError("Film options: one 2D and 3D "+film);}
        // Every route emits explicit terrain/floor semantics, without changing what
        // legacy lambda sinks see. Geometry and color counts are identical.
        for(RideScenery s:RideScenery.values())for(long t:new long[]{0,17000,58000,121000}){
            List<String> original=new ArrayList<>(),tagged=new ArrayList<>();int[] floors={0};
            RideScenery3D.draw(s,(x,y,z,w,h,d,c)->original.add(x+":"+y+":"+z+":"+w+":"+h+":"+d+":"+c),t,.42);
            RideScenery3D.draw(s,new RideScenery3D.Boxes(){
                public void add(float x,float y,float z,float w,float h,float d,int c){tagged.add(x+":"+y+":"+z+":"+w+":"+h+":"+d+":"+c);}
                public void floor(float x,float y,float z,float w,float h,float d,int c){floors[0]++;add(x,y,z,w,h,d,c);}
            },t,.42);
            if((s==RideScenery.ROOMS?floors[0]!=0:floors[0]==0)||!original.equals(tagged))throw new AssertionError("Floor metadata missing or geometry changed "+s);
        }
        RideDisneySmoke.main(new String[0]);
        RideFilmRouteSmoke.main(new String[0]);
        System.out.println("27 themes: continuous motion, horizon, scenic route, premium fruit bounds and stationary club passed.");
    }
}
