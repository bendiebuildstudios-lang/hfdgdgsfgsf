package uk.bendiebuildstudios.partygames;

import java.util.ArrayList;
import java.util.List;
import java.util.HashMap;
import java.util.Map;

/** A road-level, visual-only Cars journey. Distance is integrated from a smooth
 * acceleration profile; no note/chart/audio time is ever used or changed here.
 * Road, passing scenery and traffic advance together on absolute coordinates. */
final class RideCarsRoute {
    private RideCarsRoute(){}
    private static final float FLOOR=-1.68f,SPACING=10.5f,NEAR=-5f,FAR=47f;
    private static final int ASPHALT=0xff3c3c43,WHITE=0xffe8e6d7,YELLOW=0xffefc34e,TYRE=0xff202129,GLASS=0xffa4c6d3,RED=0xffbd3039;
    // Urban departure, open highway, town, mountain pass, race, slow finish.
    private static final double[] SPEED={.0055,.0115,.0048,.0130,.0165,.0060,.0035};
    private static final int[] SKY={0xff9dbee0,0xff8abfdf,0xffefae7a,0xffc8997a,0xff78acd1,0xff53466a};
    private static final int[] LAND={0xff7b7775,0xffc79860,0xffab7753,0xffb36d4c,0xff697078,0xff55515c};
    private static final int[] HORIZON={0xffbdc9d8,0xffe8c887,0xffeaa967,0xffdf9765,0xff9ac3d8,0xffd08578};
    private static final int[] PAINT={0xffc52f38,0xff3c80cc,0xffedb747,0xff54a67f,0xff9468ab};
    private static final int[] SIDES={-1,1};
    private record Block(float x,float y,float z,float w,float h,float d,int c){}
    private record Key(int scene,int variant,int side){}
    private static final Map<Key,List<Block>> CACHE=new HashMap<>();
    interface Shape{void add(float x,float y,float z,float w,float h,float d,int c);default void floor(float x,float y,float z,float w,float h,float d,int c){add(x,y,z,w,h,d,c);}}
    static int chapter(long t,long duration){return Math.min(5,(int)(Math.max(0,Math.min(t,Math.max(1,duration)-1))*6.0/Math.max(1,duration)));}
    private static double segmentLength(long duration){return Math.max(1,duration)/6.0;}
    static double speed(long t,long duration){
        double span=segmentLength(duration),position=Math.max(0,t)/span;
        if(position>=6)return SPEED[6];
        int k=(int)position;double f=position-k,s=f*f*(3-2*f);
        return SPEED[k]+(SPEED[k+1]-SPEED[k])*s;
    }
    static double distance(long t,long duration){
        double span=segmentLength(duration),pos=Math.max(0,t)/span,dist=0;
        int end=Math.min(6,(int)pos);
        for(int k=0;k<end;k++)dist+=span*(SPEED[k]+SPEED[k+1])*.5;
        if(end==6)return dist+Math.max(0,t-Math.max(1,duration))*SPEED[6];
        double f=pos-end;
        // Exact integral of smoothstep interpolation: f^3 - .5*f^4.
        return dist+span*(SPEED[end]*f+(SPEED[end+1]-SPEED[end])*(f*f*f-.5*f*f*f*f));
    }
    static int chapterAtDistance(double d,long duration){
        for(int i=1;i<6;i++)if(d<distance(Math.round(Math.max(1,duration)*i/6.0),duration))return i-1;
        return 5;
    }
    private static int mix(int a,int b,double f){return 0xff000000|((int)(((a>>>16)&255)*(1-f)+((b>>>16)&255)*f)<<16)|((int)(((a>>>8)&255)*(1-f)+((b>>>8)&255)*f)<<8)|(int)((a&255)*(1-f)+(b&255)*f);}
    private static int shade(int c,double f){return mix(0xff000000,c,f);}
    private static int color(int[] palette,long t,long duration){
        double p=Math.max(0,Math.min(5.9999,t/segmentLength(duration)));int n=(int)p;
        double f=Math.max(0,(p-n-.76)/.24);f=f*f*(3-2*f);
        return mix(palette[n],palette[Math.min(5,n+1)],f);
    }
    private static void box(Shape p,float x,float y,float z,float w,float h,float d,int c){p.add(x-w/2,y,z-d/2,w,h,d,c);}
    private static void post(Shape p,float x,float z,float h,int c){box(p,x,0,z,.15f,h,.15f,c);}
    private static void roadLamp(Shape p,float x,float z,int side){
        post(p,x,z,4.5f,0xff66666d);box(p,x-side*.4f,4.35f,z,.85f,.14f,.18f,0xff66666d);
        box(p,x-side*.75f,4.23f,z,.42f,.18f,.28f,0xffffe3b4);
    }
    private static void building(Shape p,float x,float z,float w,float h,float d,int c,int roof,int glow,boolean tall){
        box(p,x,0,z,w,h,d,c);box(p,x,h,z,w+.17f,.22f,d+.18f,roof);
        // Building façades now face the actual roadway across from each
        // other, not the far horizon. Keep all panes/doors within the
        // inward side of the block, with a slight positive surface offset.
        int side=x>0?1:-1;float face=x-side*(w*.5f+.047f);
        int columns=Math.max(2,Math.min(3,(int)(d/1.1f))),rows=Math.min(3,Math.max(1,(int)(h/.9f)-1));
        for(int j=0;j<rows;j++)for(int i=0;i<columns;i++){
            float zz=z-d*.5f+(i+.5f)*d/columns,y=(tall?.72f:1.20f)+j*(h-(tall?.95f:1.43f))/rows;
            if(j==0&&tall&&i==1)continue;
            box(p,face,y,zz,.094f,.49f,Math.min(.70f,d/columns*.65f),shade(glow,.92));
            // A single lit inset pane keeps detail readable within the bounded scene budget.
        }
        if(!tall){
            box(p,face,.38f,z-.61f,.09f,1.06f,.78f,0xff704f45);
            box(p,face-side*.058f,.55f,z+.55f,.10f,.68f,Math.min(1.16f,d*.39f),glow);
        }else{
            box(p,face,.0f,z,.09f,1.14f,.74f,0xff65534c);
            box(p,face-side*.062f,.45f,z+.25f,.043f,.07f,.05f,0xffe6bd84);
            box(p,x,h+.22f,z,w*.68f,.34f,d*.67f,roof);
        }
        // Small far-facing detail retains depth at approach, but the primary
        // door and window grid is on the side visible from the cart.
        box(p,x,h*.57f,z-d*.5f-.025f,.56f,.45f,.055f,glow);
    }
    private static void cactus(Shape p,float x,float z,float h){
        int c=0xff537c46;box(p,x,0,z,.37f,h,.39f,c);
        for(int side:SIDES){float arm=x+side*.4f;box(p,arm,h*.43f,z,.62f,.23f,.31f,c);box(p,arm+side*.2f,h*.43f,z,.24f,h*.37f,.28f,c);}
    }
    private static void mesa(Shape p,float x,float z,float w,float h,float depth,int c){
        for(int j=0;j<5;j++)box(p,x+j*.14f,h*j/5,z,w*(1-j*.15f),h/5,depth*(1-j*.13f),shade(c,.63+j*.087));
        box(p,x+.58f,h,z,w*.32f,.18f,depth*.37f,0xffd19369);
    }
    private static void routeSign(Shape p,float x,float z,int color,int accent){
        post(p,x,z,2.3f,0xff74664f);box(p,x,1.9f,z,1.25f,.78f,.16f,accent);
        box(p,x,2.03f,z-.10f,1f,.52f,.04f,color);
        for(int i=-1;i<=1;i++)box(p,x+i*.26f,2.2f,z-.13f,.16f,.08f,.03f,WHITE);
    }
    private static void petrol(Shape p,float x,float z,int side){
        building(p,x+side*.72f,z,3.1f,2.0f,4.3f,0xffad785a,RED,0xffefd091,false);
        float front=x-side*1.8f;for(int i:SIDES){post(p,front,z+i*1.3f,2.65f,0xffe9c6a0);box(p,front,0,z+i*.73f,.48f,1.22f,.60f,RED);box(p,front,1.03f,z+i*.73f,.52f,.23f,.62f,WHITE);}
        box(p,front,2.65f,z,1.9f,.20f,3.8f,RED);box(p,front,2.85f,z,1.5f,.13f,3.4f,WHITE);
    }
    private static void diner(Shape p,float x,float z,int side){
        building(p,x,z,3.2f,2.5f,4.2f,0xffbb8e69,0xff438ca4,0xffffd895,false);
        float f=x-side*1.67f;
        box(p,f,1.9f,z,.72f,.16f,4.5f,0xff3a849b);
        for(int i=-2;i<=2;i++)box(p,f-side*.38f,2.01f,z+i*.69f,.08f,.23f,.39f,0xffffbe68);
        post(p,x-side*1.4f,z+2.5f,3.3f,0xff80624d);
        box(p,x-side*1.4f,3f,z+2.5f,1.3f,.55f,.22f,0xffed8057);
    }
    private static void grandstand(Shape p,float x,float z,int side,int variant){
        for(int row=0;row<4;row++){
            float xx=x+side*row*.64f;box(p,xx,row*.42f,z,1.15f,.43f,7.8f,0xff6e727b);
            for(int j=0;j<4;j++)box(p,xx,row*.42f+.46f,z+(j-1.5f)*1.75f,.42f,.20f,1.48f,PAINT[(variant+j+row)%PAINT.length]);
        }
        for(int j:SIDES)post(p,x+side*2.8f,z+j*3.7f,4.7f,0xff505560);
        box(p,x+side*1.7f,4.72f,z,3.6f,.17f,8.1f,0xffd0d4da);
        roadLamp(p,x-side*.55f,z+3.8f,side);
    }
    private static void barrier(Shape p,float x,float z,boolean checker){
        box(p,x,0,z,.44f,.42f,8.8f,0xffa7abb0);
        for(int i=0;i<8;i++)box(p,x,.42f,z-3.85f+i*1.10f,.47f,.22f,1.1f,checker?(i%2==0?WHITE:RED):0xffe4d0a2);
    }
    private static void finishGate(Shape p,float z){
        for(int side:SIDES){box(p,side*5.4f,0,z,.65f,4.8f,.8f,RED);box(p,side*5.4f,4.75f,z,.95f,.28f,1.1f,WHITE);}
        box(p,0,4.7f,z,11.4f,.55f,.62f,0xff272a32);
        for(int i=0;i<20;i++)for(int j=0;j<2;j++)if((i+j)%2==0)box(p,-5.25f+i*.55f,4.72f+j*.25f,z-.33f,.55f,.24f,.05f,WHITE);
    }
    private static List<Block> build(Key key){
        var list=new ArrayList<Block>();Shape p=(x,y,z,w,h,d,c)->list.add(new Block(x,y+FLOOR,z,w,h,d,c));
        int s=key.side(),v=key.variant();float x=s*8.1f;
        switch(key.scene()){
            case 0->{building(p,x,0,3.7f,5f+v*.7f,5.3f,0xff756e71,0xff555767,0xffe6bd84,true);building(p,x+s*3.3f,3.4f,2.7f,7.2f-v*.52f,4.2f,0xff646e88,0xff55596a,0xffa8d7e6,true);roadLamp(p,s*5.3f,-3.4f,s);}
            case 1->{mesa(p,s*10.5f,1,5.5f,3.7f+v*.65f,5.7f,0xffb57452);cactus(p,s*6.2f,-2.3f,1.3f+v*.18f);routeSign(p,s*5.8f,3,0xff346d58,WHITE);}
            case 2->{if(v%2==0)petrol(p,x,0,s);else diner(p,x,0,s);routeSign(p,s*5.7f,3.85f,0xff8f4c3e,0xfff3d8a0);}
            case 3->{mesa(p,s*10.1f,0,6.8f,5.5f+v*.55f,7.6f,0xffad6048);mesa(p,s*13.5f,3.6f,4.3f,7.2f-v*.35f,4.8f,0xffbf754e);cactus(p,s*6.3f,-3f,1.5f);routeSign(p,s*5.5f,2.9f,0xff32363b,YELLOW);}
            case 4->{grandstand(p,s*7.7f,0,s,v);barrier(p,s*5.35f,0,true);}
            default->{if(v%2==0){building(p,x,0,3.4f,3.4f,5.5f,0xff53495d,0xffde685d,0xff79c4dd,false);roadLamp(p,s*5.75f,-2.6f,s);}else{grandstand(p,s*7.7f,0,s,v);barrier(p,s*5.35f,0,true);}routeSign(p,s*5.9f,3.8f,0xffc74854,WHITE);}
        }
        return List.copyOf(list);
    }
    /** +Z is driving forward. Rear lamps are at -Z; oncoming traffic is
     * rotated 180° with headlights at -Z. Wheels always sit at road level. */
    enum Vehicle{SEDAN,SPORT,COMPACT,PICKUP,VAN}
    static void car(Shape sink,float x,float z,int direction,int paint,Vehicle type){
        Shape p=(a,b,c,w,h,d,col)->sink.add(x+(direction>0?a:-a-w),FLOOR+b,z+(direction>0?c:-c-d),w,h,d,col);
        float length=switch(type){case COMPACT->2.23f;case VAN->3.20f;case PICKUP->3.05f;case SPORT->2.84f;default->2.72f;};
        float width=type==Vehicle.VAN||type==Vehicle.PICKUP?1.64f:1.50f;
        float hood=type==Vehicle.SPORT?.67f:.78f,roof=type==Vehicle.VAN?1.65f:type==Vehicle.SPORT?1.13f:1.24f;
        box(p,0,.23f,0,width,hood-.23f,length,paint);
        if(type==Vehicle.VAN){
            box(p,0,hood,-.17f,width-.10f,roof-hood,length-.37f,paint);
            box(p,0,1.06f,length*.5f-.33f,width-.35f,.42f,.10f,GLASS);
            for(int k:SIDES)box(p,k*width*.49f,1.03f,-.02f,.09f,.40f,1.72f,GLASS);
        }else{
            float cab=type==Vehicle.PICKUP?1.07f:type==Vehicle.COMPACT?1.25f:1.34f,cabZ=type==Vehicle.PICKUP?.52f:.10f;
            box(p,0,hood,cabZ,width-.30f,roof-hood,cab,GLASS);
            box(p,0,roof,cabZ,width-.29f,.13f,cab,paint);
            box(p,0,hood,length*.35f,width-.12f,.14f,length*.25f,paint);
            if(type==Vehicle.PICKUP){
                box(p,0,hood,-length*.30f,width-.31f,.075f,length*.36f,TYRE);
                for(int k:SIDES)box(p,k*(width*.5f-.07f),hood,-length*.30f,.15f,.25f,length*.36f,paint);
                box(p,0,hood,-length*.48f,width,.23f,.12f,paint);
            }else box(p,0,hood,-length*.35f,width-.12f,.13f,length*.20f,paint);
        }
        // Expressive eyes on the forward windshield, with contrasting pupils
        // and a friendly grille-mouth. Direction transform above rotates all
        // details together; outgoing traffic still shows its normal rear.
        float eyeZ=type==Vehicle.VAN?length*.5f-.25f:(type==Vehicle.PICKUP?.52f:.10f)+(type==Vehicle.PICKUP?1.07f:type==Vehicle.COMPACT?1.25f:1.34f)*.5f+.025f;
        float eyeY=type==Vehicle.VAN?1.17f:hood+.09f,eyeH=type==Vehicle.SPORT?.22f:.30f;
        for(int side:SIDES){box(p,side*.245f,eyeY,eyeZ,.40f,eyeH,.045f,0xfff8f5e8);
            box(p,side*.245f+.025f,eyeY+.04f,eyeZ+.033f,.17f,eyeH*.69f,.025f,0xff5788a4);
            box(p,side*.245f+.04f,eyeY+.065f,eyeZ+.045f,.083f,eyeH*.49f,.020f,TYRE);
            box(p,side*.245f+.015f,eyeY+.13f,eyeZ+.058f,.035f,.055f,.016f,WHITE);}
        float wheelZ=length*.335f,half=length*.5f;
        for(int side:SIDES){
            for(int fore:SIDES){box(p,side*(width*.5f-.03f),.02f,fore*wheelZ,.29f,.53f,.53f,TYRE);box(p,side*(width*.5f+.12f),.18f,fore*wheelZ,.04f,.24f,.24f,0xffbdc4cb);}
            box(p,side*.46f,.47f,half+.045f,.34f,.20f,.12f,0xffffedd7);
            box(p,side*.46f,.48f,-half-.045f,.32f,.17f,.10f,0xffff4851);
        }
        box(p,0,.28f,half+.06f,width-.10f,.12f,.10f,0xffb9babd);
        box(p,0,.40f,half+.115f,.69f,.13f,.045f,TYRE);box(p,0,.47f,half+.143f,.49f,.045f,.023f,WHITE);
        for(int side:SIDES)box(p,side*.36f,.44f,half+.12f,.075f,.09f,.04f,TYRE);
        box(p,0,.28f,-half-.06f,width-.10f,.12f,.10f,0xff666971);
        // Neutral rear plate and bumper, entirely on the rear face. No eyes,
        // grille or bright front headlight color on this end of the model.
        box(p,0,.43f,-half-.103f,.34f,.14f,.043f,0xffd8dce3);box(p,0,.47f,-half-.129f,.23f,.05f,.018f,0xff43494e);
        if(type==Vehicle.SPORT){box(p,0,hood+.14f,.95f,.18f,.045f,.74f,YELLOW);box(p,0,roof+.13f,.07f,.17f,.035f,1.24f,YELLOW);for(int k:SIDES)box(p,k*.43f,hood+.13f,-1.07f,.11f,.22f,.12f,TYRE);box(p,0,hood+.33f,-1.07f,1.57f,.11f,.37f,shade(paint,.82));}

    }
    // World-local +X is the rider's visual LEFT, as with the red note lane.
    // Use right-hand roads: left/oncoming is +X, right/outgoing is -X.
    static int trafficDirection(int side){return side>0?-1:1;}
    static double trafficSpacing(int side){return trafficDirection(side)>0?22:38;}
    static double trafficDistance(int side,long time,long duration){
        // Forward traffic travels 62% of the rider's road speed in the same
        // direction. Its apparent backward closure is only 38% of the road
        // flow, not almost stationary like the previous constant velocity.
        // Opposing traffic travels the other way and closes much faster.
        return distance(time,duration)*(trafficDirection(side)>0?.38:1.32);
    }
    static float trafficZ(long id,int side,long time,long duration){return (float)(id*trafficSpacing(side)-trafficDistance(side,time,duration));}
    static final float FLOW_SPACING=4.10f;
    static float flowZ(long index,double travelled){return (float)(index*FLOW_SPACING-travelled);}
    /** Every dash, asphalt seam and reflector belongs to a stable world-space
     * distance, not a screen animation. They grow toward the rider under normal
     * perspective, move by the exact integrated vehicle speed, and bend with
     * the same route transform as the rails, cars and scenery. */
    private static void roadFlow(Shape p,double travelled,int scene){
        long first=(long)Math.floor((travelled+NEAR)/FLOW_SPACING);
        for(long n=first;n<=first+14;n++){
            float z=flowZ(n,travelled);
            // Long inside lane dash and shorter outer shoulder dash, both
            // clipped to the road plane at each end of the visible enclosure.
            float lo=Math.max(NEAR,z),hi=Math.min(FAR,z+2.0f);
            if(hi>lo)for(int side:SIDES)p.floor(side*1.75f-.063f,FLOOR+.048f,lo,.126f,.023f,hi-lo,scene==4?WHITE:YELLOW);
            lo=Math.max(NEAR,z+.34f);hi=Math.min(FAR,z+1.42f);
            if(hi>lo)for(int side:SIDES)p.floor(side*4.35f-.057f,FLOOR+.046f,lo,.114f,.020f,hi-lo,0xffe7d8b3);
            // Discrete fine asphalt repair seams, which provide texture-flow
            // over the flat road without putting geometry in target lanes.
            if(n%2==0&&z>=NEAR&&z+.065f<=FAR)
                for(int side:SIDES)p.floor(side<0?-4.27f:1.92f,FLOOR+.041f,z,2.35f,.012f,.065f,0xff53515d);
            if(n%2==0&&z>=NEAR&&z+.20f<=FAR){
                for(int side:SIDES){
                    float x=side*4.47f-.075f;
                    p.add(x,FLOOR+.033f,z,.15f,.57f,.16f,0xffcabba3);
                    p.add(x-.018f,FLOOR+.47f,z-.012f,.186f,.13f,.184f,0xfff6c875);
                }
            }
        }
    }
    static void draw3D(RideScenery3D.Boxes target,long time,long duration,boolean extreme,double pulse){
        int[] count={0};Shape p=new Shape(){public void add(float x,float y,float z,float w,float h,float d,int c){if(count[0]<650){target.add(x,y,z,w,h,d,c);count[0]++;}}
            public void floor(float x,float y,float z,float w,float h,float d,int c){if(count[0]<650){target.floor(x,y,z,w,h,d,c);count[0]++;}}};double travelled=distance(time,duration);
        int scene=chapter(time,duration),sky=color(SKY,time,duration),land=color(LAND,time,duration),horizon=color(HORIZON,time,duration);
        if(scene==0&&travelled>42)land=LAND[1];else if(scene==2)land=LAND[1];
        float width=extreme?17:15;
        // Continuous road with stable asphalt, shoulders and markings. Broad
        // terrain and sky envelope keep server blocks from leaking through.
        p.floor(-width,FLOOR-.18f,NEAR,width*2,.16f,FAR-NEAR+2,land);
        p.floor(-5.1f,FLOOR-.025f,NEAR,10.2f,.055f,FAR-NEAR+1,ASPHALT);
        p.add(-width-.1f,FLOOR,NEAR,.1f,16,FAR-NEAR+1,sky);
        p.add(width,FLOOR,NEAR,.1f,16,FAR-NEAR+1,sky);
        // Sky-colored far plane, not a black enclosure; soft horizon band and distant terrain silhouette.
        p.add(-width,FLOOR,FAR,width*2,16,.12f,sky);
        p.add(-width,FLOOR,FAR-.10f,width*2,5.5f,.09f,horizon);
        for(int side:SIDES){for(int k=0;k<4;k++){float ww=2.7f+k*.43f,hh=2.1f+(k%3)*.9f;float xx=side*(8.4f+k*2f);p.add(xx-ww*.5f,FLOOR,FAR-2.1f-k*.25f,ww,hh,1.3f,shade(land,.87+k*.035));}}
        p.add(-width,FLOOR,NEAR-.12f,width*2,16,.12f,sky);
        p.add(-width,FLOOR+16,NEAR,width*2,.1f,FAR-NEAR+1,sky);
        for(int s:SIDES){
            p.floor(s*4.75f-.055f,FLOOR+.033f,NEAR,.11f,.016f,FAR-NEAR,WHITE);
            p.floor(s*5.17f-.10f,FLOOR-.01f,NEAR,.20f,.06f,FAR-NEAR,scene==4?RED:shade(land,.78));
        }
        roadFlow(p,travelled,scene);
        // Road traffic uses stable absolute coordinates. Same-direction cars
        // drive slower than the rider; opposite traffic approaches in the other lane.
        for(int s:SIDES){
            double traffic=trafficDistance(s,time,duration);
            double spacing=trafficSpacing(s);long n0=(long)Math.floor((traffic+NEAR)/spacing);
            for(long n=n0;n<=n0+3;n++){
                float z=trafficZ(n,s,time,duration);if(z<NEAR+1.85f||z>FAR-1.85f)continue;
                int v=Math.floorMod((int)n+(s>0?1:3),PAINT.length);
                Vehicle kind=Vehicle.values()[Math.floorMod((int)n+(s>0?2:0),Vehicle.values().length)];
                car(p,s*3.05f,z,trafficDirection(s),PAINT[v],kind);
            }
        }
        // Preserve intact cars/road cues first; nearest complete scenery sets
        // take the remaining budget before farther ones.
        long first=Math.max(0,(long)Math.floor((travelled+NEAR-4)/SPACING));
        for(long n=first;n<=first+7;n++){
            double absolute=n*SPACING;float z=(float)(absolute-travelled);if(z<NEAR-4||z>FAR)continue;
            int c=chapterAtDistance(absolute,duration),variant=Math.floorMod((int)n,4);
            // After the short city departure the majority of the route reads
            // as a desert drive. Radiator-town stops are intermittent.
            int scenic=c==0&&n>3?1:c==2&&variant!=0?1:c;
            for(int side:SIDES){var parts=CACHE.computeIfAbsent(new Key(scenic,variant,side),RideCarsRoute::build);if(count[0]+parts.size()>620)continue;for(Block b:parts){
                float lo=Math.max(NEAR,b.z()+z),hi=Math.min(FAR,b.z()+z+b.d());
                float left=Math.max(side<0?-width+.13f:4.65f,b.x());
                float right=Math.min(side<0?-4.65f:width-.13f,b.x()+b.w());
                if(hi>lo&&right>left)p.add(left,b.y(),lo,right-left,b.h(),hi-lo,b.c());
            }}
            // Finish arch once at the finale entrance, not a repeating loop.
            if(c==5&&chapterAtDistance((n-1)*SPACING,duration)<5)finishGate((a,b,d,w,h,e,col)->p.add(a,b+FLOOR,d,w,h,e,col),z);
        }

    }
    /** Ground projection is shared with the rail renderer: the horizon at 35%,
     * the judgement/near road row at 78%, and the same shoulder wedge.
     * Never animate object Y or spread separately from its forward depth. */
    static double flatDepth(float z){return 6.5/(6.5+Math.max(0,z));}
    static double flatGroundY(int hy,int near,float z){return hy+(near-hy)*flatDepth(z);}
    static int flatRoadEdge(int width,int height,int bottom){
        int hy=height*35/100,near=height*78/100;
        double max=Math.min(width*.45,height*.69);
        int step=Math.max(1,(height-hy+119)/120);
        return (int)Math.ceil(max*(.055+1.02*Math.max(0,(bottom+step-1-hy)/(double)Math.max(1,near-hy))))+2;
    }
    private static void flatRect(RideScenery.Paint sink,int width,int height,int side,double f,int x,int y,int w,int h,int c){
        int left=Math.max(0,x),right=Math.min(width,x+w),top=Math.max(0,y),bottom=Math.min(height,y+h);
        if(left>=right||top>=bottom)return;
        if(side!=0){int cx=width/2;double max=Math.min(width*.45,height*.69);
            int note=(int)Math.ceil((max*.46+Math.max(14,Math.min(50,height*.16))*.5)*f)+3,
                edge=Math.max(note,flatRoadEdge(width,height,bottom-1));
            if(side<0)right=Math.min(right,cx-edge);else left=Math.max(left,cx+edge);}
        if(right>left&&bottom>top)sink.rect(left,top,right-left,bottom-top,c);
    }
    private static int flatX(float x,int cx,double max,double f){
        // Local +X is visual left, the same convention as the 3D ride.
        double offset=max*(.055+1.02*f)+(Math.abs(x)-1.75)*max*.095*f;
        return cx-(int)Math.round(Math.copySign(offset,x));
    }
    private static int flatY(float y,float z,int hy,int near){
        double f=flatDepth(z),scale=(near-hy)/(-FLOOR)*f*.82;
        return (int)Math.round(flatGroundY(hy,near,z)-(y-FLOOR)*scale);
    }
    private static void projectFlat(RideScenery.Paint p,Block b,int w,int h,int cx,int hy,int near,double max){
        if(b.z()+b.d()<0||b.z()>FAR)return;
        float z=Math.max(0,b.z()),back=Math.min(FAR,b.z()+b.d());if(back<z)return;
        double f=flatDepth(z),g=flatDepth(back);
        int x0=flatX(b.x(),cx,max,f),x1=flatX(b.x()+b.w(),cx,max,f),l=Math.min(x0,x1),r=Math.max(x0,x1);
        int top=flatY(b.y()+b.h(),z,hy,near),bottom=flatY(b.y(),z,hy,near);
        int a0=flatX(b.x(),cx,max,g),a1=flatX(b.x()+b.w(),cx,max,g),al=Math.min(a0,a1),ar=Math.max(a0,a1);
        int at=flatY(b.y()+b.h(),back,hy,near),ab=flatY(b.y(),back,hy,near);
        int side=b.x()+b.w()*.5f>0?-1:1;
        // A shallow side and roof make the same dimensional buildings and
        // expressive car ends read as volumes, not billboard cut-outs.
        if(side<0&&ar>r)flatRect(p,w,h,side,f,r,Math.min(top,at),ar-r,Math.max(bottom,ab)-Math.min(top,at),shade(b.c(),.78));
        if(side>0&&al<l)flatRect(p,w,h,side,f,al,Math.min(top,at),l-al,Math.max(bottom,ab)-Math.min(top,at),shade(b.c(),.78));
        if(at<top)flatRect(p,w,h,side,f,Math.min(l,al),at,Math.max(r,ar)-Math.min(l,al),top-at,mix(b.c(),WHITE,.14));
        flatRect(p,w,h,side,f,l,top,Math.max(1,r-l),Math.max(1,bottom-top),b.c());
    }
    static void draw2D(RideScenery.Paint target,int w,int h,long time,long duration,double ignoredPulse){
        if(w<12||h<12)return;
        int cx=w/2,hy=h*35/100,near=h*78/100,scene=chapter(time,duration);
        double max=Math.min(w*.45,h*.69),travelled=distance(time,duration);
        int sky=color(SKY,time,duration),horizon=color(HORIZON,time,duration),ground=color(LAND,time,duration);
        if(scene==0&&travelled>42||scene==2)ground=LAND[1];
        for(int j=0;j<16;j++){int y=j*hy/16,y2=(j+1)*hy/16;flatRect(target,w,h,0,0,0,y,w,y2-y,mix(sky,horizon,j/15.0));}
        flatRect(target,w,h,0,0,0,hy,w,h-hy,ground);
        // Road-level adjacent asphalt lanes, continuous from the distant
        // horizon. These are outside the opaque game rail bed.
        int step=Math.max(1,(h-hy+89)/90);
        for(int y=hy;y<h;y+=step){int rh=Math.min(step,h-y),edge=flatRoadEdge(w,h,y+rh-1);double f=Math.max(0,(y+rh-1-hy)/(double)Math.max(1,near-hy));
            int sw=Math.max(1,(int)(max*.31*f+max*.03));
            for(int side:SIDES){int x=side<0?cx-edge-sw:cx+edge;
                flatRect(target,w,h,side,f,x,y,sw,rh,ASPHALT);
                flatRect(target,w,h,side,f,side<0?x:x+sw-2,y,Math.max(1,(int)(1+f)),rh,0xffc9b99c);}
        }
        // Distant rocky silhouettes continue right to the actual vanishing point.
        for(int side:SIDES)for(int j=0;j<5;j++){
            int x=cx+side*(w/8+j*w/11),width=Math.max(2,w/(10+j)),height=Math.max(1,h/(18+j));
            flatRect(target,w,h,0,0,x-width/2,hy-height,width,height,shade(ground,.78+j*.028));
        }
        var parts=new ArrayList<Block>();
        Shape collect=(x,y,z,bw,bh,d,c)->parts.add(new Block(x,y,z,bw,bh,d,c));
        roadFlow(collect,travelled,scene);
        long first=Math.max(0,(long)Math.floor((travelled-4)/SPACING));
        for(long n=first;n<=first+5;n++){
            double absolute=n*SPACING;float z=(float)(absolute-travelled);if(z< -4||z>FAR)continue;
            int c=chapterAtDistance(absolute,duration),v=Math.floorMod((int)n,4),scenic=c==0&&n>3?1:c==2&&v!=0?1:c;
            for(int side:SIDES)for(Block b:CACHE.computeIfAbsent(new Key(scenic,v,side),RideCarsRoute::build))
                parts.add(new Block(b.x(),b.y(),b.z()+z,b.w(),b.h(),b.d(),b.c()));
        }
        for(int side:SIDES){
            double traffic=trafficDistance(side,time,duration);long n0=(long)Math.floor(traffic/trafficSpacing(side));
            for(long n=n0;n<=n0+3;n++){float z=trafficZ(n,side,time,duration);if(z< -3||z>FAR)continue;
                int v=Math.floorMod((int)n+(side>0?1:3),PAINT.length);
                car(collect,side*3.05f,z,trafficDirection(side),PAINT[v],Vehicle.values()[Math.floorMod((int)n+(side>0?2:0),Vehicle.values().length)]);
            }
        }
        parts.sort(java.util.Comparator.comparingDouble((Block b)->b.z()+b.d()).reversed());
        for(Block b:parts)projectFlat(target,b,w,h,cx,hy,near,max);
    }

}
