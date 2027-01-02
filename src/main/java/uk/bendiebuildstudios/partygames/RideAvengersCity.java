package uk.bendiebuildstudios.partygames;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Street-level, absolute-coordinate Avengers city route. Building footprints
 * and elevations never animate. Only route depth and the occasional overhead
 * decorative character move; no world blocks, entities or gameplay changes.
 */
final class RideAvengersCity {
    private RideAvengersCity(){}
    static final float GROUND=-1.70f,STREET_EDGE=1.75f,SPACING=6.8f,SPEED=.0064f;
    private static final int ASPHALT=0xff373c49,SIDEWALK=0xff737d88,SLATE=0xff506577,
        STEEL=0xff96acb9,GLASS=0xff547e9b,WINDOW=0xff90d1dc,AMBER=0xffdfbe7d,
        DARK=0xff25384a,RED=0xffa82234,GOLD=0xffe7b64f,LIT=0xffd9fcff;
    private record Box(float x,float y,float z,float w,float h,float d,int c){}
    private interface Shape{void b(float x,float y,float z,float w,float h,float d,int c);}
    record Building(int side,long index,float x,float z,float w,float d,float height,int variant,boolean far){}
    record Flight(float x,float y,float z,float phase,int side){}
    private static int mix(int a,int b,double t){
        t=Math.max(0,Math.min(1,t));return 0xff000000|((int)(((a>>>16)&255)*(1-t)+((b>>>16)&255)*t)<<16)|((int)(((a>>>8)&255)*(1-t)+((b>>>8)&255)*t)<<8)|(int)((a&255)*(1-t)+(b&255)*t);
    }
    private static int dark(int c,double s){return mix(0xff000000,c,s);}
    private static int hash(long n,int side){long x=n*0x9e3779b97f4a7c15L+side*0x632be59bd9b4e019L;x^=x>>>33;x*=0xff51afd7ed558ccdL;x^=x>>>33;return (int)(x^(x>>>32));}
    static float depth(long index,long time,boolean far){return (float)(index*(far?SPACING*2:SPACING)-Math.max(0,time)*SPEED);}
    static Building building(long index,int side,long time,boolean far){
        int key=hash(index,side),v=Math.floorMod(key,6);
        float w=far?3.8f+(key>>>5&3)*.45f:2.65f+(key>>>5&3)*.38f;
        float d=far?7.4f+(key>>>8&3)*.9f:4.8f+(key>>>8&3)*.43f;
        float h=(far?6.6f:3.7f)+(key>>>12&7)*(far?.88f:.76f);
        if(v==5)h+=1.3f;
        // Inner footprints clear both note lanes and the flying character corridor.
        float edge=far?9.3f:3.65f+(key>>>18&1)*.18f;
        float x=side<0?-edge-w:edge;
        return new Building(side,index,x,depth(index,time,far)-d*.5f,w,d,h,v,far);
    }
    private static void tower(Shape p,Building b){
        float x=b.x,z=b.z,w=b.w,d=b.d,h=b.height;
        int variant=b.variant;
        int body=switch(variant){
            case 0->0xff786a65;case 1->0xff596b7c;case 2->0xff93a2ad;case 3->0xff536f87;case 4->0xff747a85;default->0xff627c91;
        };
        if(b.far)body=dark(body,.81);
        int trim=mix(body,0xffeef3f7,.19),front=b.side<0?1:-1;float inward=front>0?x+w:x-.026f;
        // Identical base height for every station, including skyline towers and stepped roofs.
        p.b(x,GROUND,z,w,h,d,body);
        p.b(x-.055f,GROUND,z-.055f,w+.11f,.18f,d+.11f,0xff414955);
        p.b(x-.055f,GROUND+h-.04f,z-.055f,w+.11f,.15f,d+.11f,trim);
        if(b.far){
            p.b(x+w*.13f,GROUND+h,z+d*.13f,w*.74f,.40f,d*.74f,trim);
            p.b(x+w*.24f,GROUND+h+.4f,z+d*.24f,w*.52f,.45f,d*.52f,body);
            for(int i=0;i<3;i++)p.b(x+w*(.18f+i*.28f),GROUND+.7f,z-.025f,w*.11f,h-1.1f,.022f,dark(WINDOW,.72));
            return;
        }
        if(variant==5){ // distinctive sleek high-rise with a lit angular crest
            p.b(x+w*.16f,GROUND+h,z+d*.10f,w*.68f,.85f,d*.80f,STEEL);
            p.b(x+w*.31f,GROUND+h+.85f,z+d*.23f,w*.38f,.48f,d*.54f,DARK);
            p.b(x+w*.48f,GROUND+h+1.33f,z+d*.52f,.12f,.75f,.12f,STEEL);
            p.b(x+w*.43f,GROUND+h+.12f,z+d*.10f-.02f,w*.14f,.48f,.045f,LIT);
        }else if(variant==2||variant==4){
            p.b(x+w*.15f,GROUND+h,z+d*.17f,w*.70f,.34f,d*.66f,trim);
            if(variant==4)p.b(x+w*.43f,GROUND+h+.34f,z+d*.42f,w*.14f,.48f,d*.16f,STEEL);
        }else{
            p.b(x+w*.09f,GROUND+h,z+d*.08f,w*.82f,.20f,d*.84f,trim);
        }
        // Front-facing and street-facing windows. A dark inset frame
        // and alternating illuminated panels make the facades readable.
        for(int col=0;col<3;col++){
            float xx=x+w*(.12f+col*.29f),ww=w*.17f;
            p.b(xx,GROUND+.65f,z-.025f,ww,h-1.12f,.022f,variant==0?DARK:GLASS);
            p.b(xx+.025f,GROUND+.80f,z-.037f,ww-.05f,h-1.40f,.014f,((b.index+col)&1)==0?WINDOW:dark(WINDOW,.67));
        }
        for(int floor=0;floor<3;floor++){
            float yy=GROUND+.82f+(h-1.38f)*(floor+1)/4f;
            p.b(x+w*.08f,yy,z-.057f,w*.84f,.12f,.030f,body);
            p.b(inward,yy,z+d*.07f,.027f,.12f,d*.86f,body);
        }
        for(int col=0;col<3;col++){
            float zz=z+d*(.11f+col*.30f);
            p.b(inward,GROUND+.58f,zz,.028f,h-1.06f,d*.15f,((col+b.index)&1)==0?WINDOW:dark(WINDOW,.72));
        }
        // Street entrance rests on the same plane as the building.
        p.b(x+w*.38f,GROUND+.18f,z-.065f,w*.24f,Math.min(1.32f,h*.33f),.055f,DARK);
        if(variant==0||variant==3)p.b(x+w*.25f,GROUND+1.52f,z-.19f,w*.50f,.13f,.22f,variant==0?AMBER:WINDOW);
    }
    private static List<Building> city(long time,boolean extreme){
        var result=new ArrayList<Building>(40);
        for(boolean far:new boolean[]{false,true}){
            double space=far?SPACING*2:SPACING;
            long first=(long)Math.floor((Math.max(0,time)*SPEED-6)/space);
            int count=far?(extreme?6:5):10;
            for(long n=first;n<=first+count;n++)for(int side:new int[]{-1,1}){
                var b=building(n,side,time,far);
                if(b.z+b.d>=-5&&b.z<61)result.add(b);
            }
        }
        return result;
    }
    static Flight flight(long time,long duration){
        // A non-repeating absolute schedule within the actual song. First
        // entrance occurs after four seconds; then one every 20 seconds.
        if(time<4000||time>duration)return null;
        long elapsed=time-4000,index=elapsed/20_000,phase=elapsed%20_000;
        if(phase>=5_000)return null;
        float progress=phase/5000f;
        int side=(hash(index,1)&1)==0?1:-1;
        float x=side*(3.0f-.28f*(float)Math.sin(progress*Math.PI));
        float y=1.25f-.63f*(float)Math.sin(progress*Math.PI)+.35f*progress;
        return new Flight(x,y,49f-57f*progress,progress,side);
    }
    private static void hero(Shape p,Flight f,long time){
        float x=f.x,y=f.y,z=f.z;
        // Original blocky red-and-gold armored superhero, chest light,
        // helmet faceplate and glowing palms; faces the approaching rider.
        p.b(x-.30f,y-.26f,z-.18f,.60f,.53f,.38f,RED);
        p.b(x-.20f,y-.13f,z-.205f,.40f,.26f,.065f,0xffb93436);
        p.b(x-.095f,y-.035f,z-.245f,.19f,.17f,.045f,0xff51d8ef);
        p.b(x-.048f,y+.003f,z-.266f,.096f,.094f,.027f,LIT);
        p.b(x-.21f,y+.27f,z-.18f,.42f,.40f,.38f,RED);
        p.b(x-.175f,y+.28f,z-.205f,.35f,.30f,.045f,GOLD);
        p.b(x-.160f,y+.42f,z-.235f,.103f,.047f,.033f,LIT);
        p.b(x+.057f,y+.42f,z-.235f,.103f,.047f,.033f,LIT);
        p.b(x-.09f,y+.31f,z-.236f,.18f,.027f,.025f,0xff805c38);
        float wave=.045f*(float)Math.sin(time/85.0);
        for(int side:new int[]{-1,1}){
            float a=x+side*.38f;
            p.b(a-.09f,y-.06f+wave*side,z-.13f,.18f,.30f,.25f,GOLD);
            p.b(a-.11f,y-.17f+wave*side,z-.32f,.22f,.24f,.33f,RED);
            p.b(a-.065f,y-.11f+wave*side,z-.343f,.13f,.10f,.028f,LIT);
            float leg=x+side*.15f;
            p.b(leg-.105f,y-.52f,z+.07f,.21f,.29f,.29f,GOLD);
            p.b(leg-.115f,y-.64f,z+.25f,.23f,.20f,.38f,RED);
            p.b(leg-.073f,y-.60f,z+.63f,.146f,.12f,.08f,LIT);
            // Slightly varying light exhaust, never a weapon or collision.
            for(int i=0;i<4;i++){
                float r=.135f-i*.022f,flicker=.025f*(float)Math.sin(time/58.0+i*1.9);
                p.b(leg-r/2,y-.55f-r/2,z+.71f+i*.20f,r,r,.23f+flicker,i==0?LIT:i%2==0?0xff79d6f7:0xff4b9fd4);
            }
        }
    }
    private static int sky(long time,long duration){
        double p=Math.max(0,Math.min(1,time/(double)Math.max(1,duration)));
        return p<.5?mix(0xff607b9d,0xff3e5475,p*2):mix(0xff3e5475,0xff344368,(p-.5)*2);
    }
    static void draw3D(RideScenery3D.Boxes sink,long time,long duration,boolean extreme,double pulse){
        int sky=sky(time,duration),horizon=mix(sky,0xff9aaebf,.35);
        float width=extreme?17:15,ceiling=extreme?17:15,far=62;
        sink.floor(-width,GROUND-.14f,-6,width*2,.14f,far+6,ASPHALT);
        sink.add(-width-.07f,GROUND,-6,.07f,ceiling,far+6,sky);
        sink.add(width,GROUND,-6,.07f,ceiling,far+6,sky);
        sink.add(-width,GROUND,far,width*2,ceiling,.07f,horizon);
        sink.add(-width,GROUND,-6,width*2,ceiling,.07f,sky);
        sink.add(-width,GROUND+ceiling,-6,width*2,.07f,far+6,sky);
        // Flat curbs and sidewalks; body footprints share GROUND throughout.
        for(int side:new int[]{-1,1}){
            float x=side<0?-width:STREET_EDGE;
            sink.floor(x,GROUND-.065f,-6,width-STREET_EDGE,.065f,far+6,SIDEWALK);
            float curb=side<0?-STREET_EDGE-.10f:STREET_EDGE;
            sink.floor(curb,GROUND-.028f,-6,.10f,.055f,far+6,STEEL);
        }
        for(var b:city(time,extreme)){double haze=Math.max(0,Math.min(.90,(b.z-43)/18.0));tower((x,y,z,w,h,d,c)->sink.add(x,y,z,w,h,d,mix(c,horizon,haze)),b);}
        Flight f=flight(time,duration);if(f!=null)hero(sink::add,f,time);
    }
    private static double k(float z){return 7.0/(7.0+Math.max(0,z));}
    static double roadEdge(double max,double k){return max*(.055+1.02*k);}
    static double baseY(int hy,int near,float z){return hy+(near-hy)*k(z);}
    private static int px(float worldX,int cx,double max,double f,boolean airborne){
        double abs=Math.abs(worldX);
        double projected=airborne?abs*max/3.3*f:roadEdge(max,f)+(abs-STREET_EDGE)*max*.33*f;
        return cx+(int)Math.round(Math.copySign(projected,worldX));
    }
    private static void project(RideScenery.Paint p,Box b,int cx,int hy,int near,double max,boolean air){
        float z=b.z;if(z<-.1f)return;
        double f=k(z),scale=(near-hy)/(-GROUND)*f;
        int left=px(b.x,cx,max,f,air),right=px(b.x+b.w,cx,max,f,air);
        int bottom=(int)Math.round(baseY(hy,near,z)-(b.y-GROUND)*scale);
        int top=(int)Math.round(baseY(hy,near,z)-(b.y-GROUND+b.h)*scale);
        p.rect(Math.min(left,right),top,Math.max(1,Math.abs(right-left)),Math.max(1,bottom-top),b.c);
    }
    static void draw2D(RideScenery.Paint out,int w,int h,long time,long duration,double pulse){
        if(w<12||h<12)return;
        RideScenery.Paint clipped=(x,y,bw,bh,c)->{int x0=Math.max(0,x),y0=Math.max(0,y),x1=Math.min(w,x+bw),y1=Math.min(h,y+bh);if(x1>x0&&y1>y0)out.rect(x0,y0,x1-x0,y1-y0,c);};
        int cx=w/2,hy=h*35/100,near=h*78/100;double max=Math.min(w*.45,h*.69);
        int sky=sky(time,duration),horizon=mix(sky,0xffa5b5c4,.40);
        for(int i=0;i<20;i++){int a=i*hy/20,b=(i+1)*hy/20;clipped.rect(0,a,w,b-a,mix(sky,horizon,i/19.0));}
        clipped.rect(0,hy,w,h-hy,SIDEWALK);
        // Perspective curb converges on the exact vanilla-like ride road edge.
        int curbStep=Math.max(3,(h-hy+119)/120);
        for(int y=hy;y<h;y+=curbStep){double f=(y-hy)/(double)Math.max(1,near-hy);int edge=(int)Math.round(roadEdge(max,f));
            for(int sign:new int[]{-1,1})clipped.rect(cx+sign*edge+(sign<0?-3:0),y,3,Math.min(curbStep,h-y),STEEL);}
        var boxes=new ArrayList<Box>(500);
        Shape gather=(x,y,z,a,b,d,c)->boxes.add(new Box(x,y,z,a,b,d,c));
        for(var b:city(time,false)){double haze=Math.max(0,Math.min(.94,(b.z-43)/18.0));tower((x,y,z,bw,bh,d,c)->gather.b(x,y,z,bw,bh,d,mix(c,horizon,haze)),b);}
        boxes.sort(Comparator.comparingDouble(Box::z).reversed());
        for(var b:boxes)project(clipped,b,cx,hy,near,max,false);
        Flight f=flight(time,duration);
        if(f!=null){boxes.clear();hero(gather,f,time);boxes.sort(Comparator.comparingDouble(Box::z).reversed());for(var b:boxes)project(clipped,b,cx,hy,near,max,true);}
    }
}
