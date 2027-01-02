package uk.bendiebuildstudios.partygames;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Baymax's occasional flight past the Big Hero 6 route. Pure scenery only.
 *  An original voxel model with recognizable joined-eye visor, rounded suit,
 *  red flight armor, purple panels and animated rear propulsion. No audio,
 *  notes, hitboxes, blocks, camera transforms or gameplay modifications. */
final class RideBaymaxFlyby {
    private RideBaymaxFlyby(){}
    private static final int RED=0xffd53140,RED_LIGHT=0xfff05b62,RED_DARK=0xff9f2139,
        PURPLE=0xff704c9b,PURPLE_DARK=0xff483565,PURPLE_LIGHT=0xffa08bc9,
        WHITE=0xfff1f2f4,SHADOW=0xffd6dbe3,BLACK=0xff202635,
        METAL=0xff9daec6,BLUE=0xff7bd5ff;
    private static final int BODY=0,LEFT_ARM=1,RIGHT_ARM=2,WINGS=3;
    private record Part(float x,float y,float z,float w,float h,float d,int color,int motion){}
    record Flight(int index,int side,double progress,float x,float y,float z,float roll,float scale){}
    private static final List<Part> MODEL=build();
    private static final List<Part> FRONT_ORDER=MODEL.stream().sorted(Comparator.comparingDouble(Part::z).reversed()).toList();
    private static final int[] PASS_MS={5750,4900,6350,5350};
    private static double clamp(double p){return Math.max(0,Math.min(1,p));}
    private static double smooth(double p){p=clamp(p);return p*p*(3-2*p);}
    static int passCount(long duration){return duration>=150_000?4:duration>=85_000?3:duration>=38_000?2:duration>=10_000?1:0;}
    static long passLength(long duration,int index){return Math.min(PASS_MS[index%PASS_MS.length],Math.max(2600,duration/7));}
    static long passStart(long duration,int index){int n=passCount(duration);return n<=0||index<0||index>=n?-1:(duration/(n+1))*(index+1)-passLength(duration,index)/2;}
    static Flight sample(long time,long duration,boolean extreme){
        if(time<0||time>=duration)return null;
        int count=passCount(duration);
        for(int i=0;i<count;i++){
            long start=passStart(duration,i),len=passLength(duration,i);
            if(time<start||time>=start+len)continue;
            double u=(time-start)/(double)len;
            int side=(i&1)==0?-1:1;
            // Wide sweeping lateral trajectory, close to the rider but always outside the lane.
            float x=side*(float)(6.1-2.0*Math.sin(Math.PI*u)+.72*u*u+(.18*(i%2)));
            float y=(float)(3.1+.70*Math.sin(Math.PI*u+.35*i)-.80*u+.12*(i%3));
            float z=(float)(43-48*u);
            float roll=(float)(side*.14*Math.sin(Math.PI*2*u+i*.9));
            return new Flight(i,side,u,x,y,z,roll,extreme?1.05f:1.0f);
        }
        return null;
    }
    private static int shade(int color,float q){return (color&0xff000000)|Math.min(255,(int)(((color>>>16)&255)*q))<<16|Math.min(255,(int)(((color>>>8)&255)*q))<<8|Math.min(255,(int)((color&255)*q));}
    private static void part(List<Part> p,float x,float y,float z,float w,float h,float d,int c,int motion){
        p.add(new Part(x,y,z,w,h,d,c,motion));
    }
    /** Layered rounded volume with narrower outer bands. All dimensions are in ride-local blocks. */
    private static void orb(List<Part> p,float x,float y,float z,float rx,float ry,float rz,int color,int motion,int layers){
        float step=2*ry/layers;
        for(int row=0;row<layers;row++){
            float yy=-ry+step*(row+.5f),yf=yy/ry;
            float cross=(float)Math.sqrt(Math.max(.03,1-yf*yf));float r=rx*cross;
            // Fine bevel bands on major volumes; smaller suit details need only one
            // rounded layer. This bounds total geometry for a full scenery frame.
            if(rx<.30f||ry<.27f){
                part(p,x,y+yy,z,2*r+.012f,step+.009f,2*rz*cross,shade(color,.91f+.095f*(row/(float)Math.max(1,layers-1))),motion);
                continue;
            }
            for(int band=-1;band<=1;band++){
                float xx=band*r*.58f,xf=xx/Math.max(.01f,r);
                float d=(float)(2*rz*cross*Math.sqrt(Math.max(.15,1-xf*xf)));
                float w=band==0?r*.68f:r*.58f;
                int c=shade(color,.91f+.095f*(row/(float)Math.max(1,layers-1))-.035f*Math.abs(band));
                part(p,x+xx,y+yy,z,w+.012f,step+.009f,d,c,motion);
            }
        }
    }
    private static List<Part> build(){
        var p=new ArrayList<Part>();
        // Swept red wings with stepped shape, layered purple spar and painted edge.
        for(int side:new int[]{-1,1}){
            for(int i=0;i<6;i++){
                float k=i/5f,x=side*(.53f+.99f*k),y=.39f+.28f*k,z=.38f+.62f*k;
                part(p,x,y,z,.235f,.31f-.15f*k,.46f-.19f*k,PURPLE_DARK,WINGS);
                part(p,x,y+.075f,z-.12f,.216f,.22f-.115f*k,.33f-.09f*k,RED,WINGS);
                part(p,x,y+.17f-.07f*k,z-.13f,.22f,.043f,.35f-.11f*k,RED_LIGHT,WINGS);
            }
            part(p,side*1.52f,.67f,1.01f,.115f,.135f,.21f,PURPLE_LIGHT,WINGS);
            part(p,side*.61f,.19f,.49f,.19f,.27f,.24f,METAL,WINGS);
        }
        // Rounded inflatable figure and flight suit: broad chest, belly and segmented armor.
        orb(p,0,.02f,.06f,.59f,.69f,.40f,RED,BODY,7);
        orb(p,0,-.37f,-.01f,.48f,.36f,.32f,WHITE,BODY,5);
        orb(p,0,.29f,-.27f,.43f,.30f,.125f,RED_LIGHT,BODY,5);
        part(p,0,-.13f,-.39f,.49f,.09f,.07f,RED_DARK,BODY);
        part(p,0,-.32f,-.33f,.34f,.16f,.16f,PURPLE_DARK,BODY);
        orb(p,0,.24f,-.405f,.125f,.125f,.045f,PURPLE,BODY,5);
        part(p,0,.24f,-.458f,.10f,.027f,.025f,WHITE,BODY);
        // Shoulders, upper limbs and chunky red forearms/fists.
        for(int side:new int[]{-1,1}){
            int motion=side<0?LEFT_ARM:RIGHT_ARM;
            orb(p,side*.61f,.41f,.02f,.26f,.29f,.27f,PURPLE,motion,5);
            orb(p,side*.77f,.24f,.12f,.27f,.35f,.27f,RED,motion,5);
            orb(p,side*.93f,-.10f,.21f,.24f,.32f,.24f,RED_LIGHT,motion,5);
            part(p,side*.96f,-.23f,.0f,.32f,.075f,.065f,PURPLE_DARK,motion);
            orb(p,side*.99f,-.39f,.24f,.20f,.21f,.21f,RED,motion,5);
            for(int j=0;j<3;j++)part(p,side*.99f+(j-1)*.09f,-.42f,.035f,.027f,.10f,.027f,RED_DARK,motion);
            part(p,side*.77f,.37f,-.17f,.12f,.15f,.06f,PURPLE_LIGHT,motion);
        }
        // Short, separated thick legs tucked under the armor, purple knee pads and boots.
        for(int side:new int[]{-1,1}){
            orb(p,side*.25f,-.63f,.15f,.24f,.30f,.27f,RED_DARK,BODY,5);
            orb(p,side*.27f,-.88f,.27f,.23f,.26f,.31f,RED,BODY,5);
            part(p,side*.27f,-.77f,.005f,.26f,.18f,.09f,PURPLE,BODY);
            orb(p,side*.27f,-1.02f,.42f,.23f,.17f,.33f,RED_LIGHT,BODY,5);
            part(p,side*.27f,-1.02f,.70f,.23f,.17f,.13f,PURPLE_DARK,BODY);
            part(p,side*.27f,-1.02f,.79f,.13f,.11f,.06f,METAL,BODY);
        }
        // Neck and distinctly Baymax-shaped red helmet around the white oval face.
        orb(p,0,.63f,.04f,.29f,.21f,.25f,SHADOW,BODY,5);
        orb(p,0,.99f,.025f,.49f,.43f,.36f,RED,BODY,7);
        orb(p,0,1.015f,-.305f,.365f,.214f,.075f,WHITE,BODY,7);
        part(p,0,1.014f,-.389f,.26f,.025f,.026f,BLACK,BODY);
        for(int side:new int[]{-1,1}){
            // Baymax's iconic two dark eyes connected by one straight line.
            orb(p,side*.128f,1.014f,-.394f,.043f,.052f,.021f,BLACK,BODY,5);
            part(p,side*.135f,1.038f,-.416f,.017f,.017f,.005f,0xff647080,BODY);
            orb(p,side*.445f,1.025f,.01f,.085f,.17f,.17f,PURPLE,BODY,5);
            part(p,side*.315f,1.275f,-.17f,.10f,.08f,.10f,RED_LIGHT,BODY);
        }
        part(p,0,1.39f,.03f,.20f,.035f,.24f,RED_LIGHT,BODY);
        return List.copyOf(p);
    }
    @FunctionalInterface private interface RenderPart{void box(float x,float y,float z,float w,float h,float d,int color);}
    private static void model(RenderPart out,List<Part> parts,Flight f,double pulse){
        float cs=(float)Math.cos(f.roll()),sn=(float)Math.sin(f.roll()),s=f.scale();
        for(var part:parts){
            float dy=0,dz=0;
            double sway=Math.sin(Math.PI*2*f.progress()+f.index()*.8);
            if(part.motion()==LEFT_ARM||part.motion()==RIGHT_ARM){
                int side=part.motion()==LEFT_ARM?-1:1;
                dy=(float)(side*.072*sway);dz=(float)(side*.067*Math.sin(Math.PI*f.progress()));
            }else if(part.motion()==WINGS)dy=(float)(.03*Math.sin(Math.PI*3*f.progress()));
            float x=part.x(),y=part.y()+dy;
            out.box((x*cs-y*sn)*s,(x*sn+y*cs)*s,(part.z()+dz)*s,part.w()*s,part.h()*s,part.d()*s,part.color());
        }
        // Powered flight exhaust. Small local glows (not a screen flash) progressively trail behind.
        double wave=.5+.5*Math.sin(f.progress()*Math.PI*16+f.index());
        float flame=(float)(.37+.20*wave+.12*clamp(pulse));
        for(int side:new int[]{-1,1}){
            float x=side*.27f,y=-1.02f;
            out.box((x*cs-y*sn)*s,(x*sn+y*cs)*s,1.0f*s,.18f*s,.15f*s,flame*s,0xd8b1e9ff);
            out.box((x*cs-y*sn)*s,(x*sn+y*cs)*s,(1.00f+flame*.48f)*s,.10f*s,.10f*s,(flame*.72f)*s,0xa843a7fe);
            for(int j=0;j<3;j++){
                float trail=(float)(j*.23+.05*wave);
                out.box((x*cs-y*sn)*s,(x*sn+y*cs-.03f*j)*s,(1.2f+flame+trail)*s,.05f*s,.05f*s,.10f*s,(0x9a-j*25)<<24|0x73c8ff);
            }
        }
    }
    static int boxCount(){return MODEL.size()+10;}
    static void draw3D(RideScenery3D.Boxes p,long time,long duration,boolean extreme,double pulse){
        Flight f=sample(time,duration,extreme);if(f==null)return;
        model((x,y,z,w,h,d,c)->p.add(f.x()+x-w/2,f.y()-.95f+y-h/2,f.z()+z-d/2,w,h,d,c),MODEL,f,pulse);
    }
    static void draw2D(RideScenery.Paint paint,int width,int height,long time,long duration,double pulse){
        Flight f=sample(time,duration,false);if(f==null||width<12||height<12)return;
        double u=f.progress(),exit=smooth((u-.67)/.33);
        float cx=width/2f+f.side()*(float)(width*(.28+.105*u+.245*exit));
        float cy=(float)(height*(.25+.035*Math.sin(Math.PI*u+f.index()*.7)));
        float pixels=(float)(Math.min(width*.047,height*.105)*(.60+1.04*smooth(u)));
        model((x,y,z,w,h,d,c)->{
            // Same armor geometry, back-to-front. A tiny depth foreshortening retains its
            // visual shape even at the distant entrance; clip cleanly at the screen edge.
            float k=Math.max(.84f,Math.min(1.10f,1-z*.055f));
            int x0=Math.max(0,Math.round(cx+(x-w/2)*pixels*k)),y0=Math.max(0,Math.round(cy-(y+h/2)*pixels*k));
            int x1=Math.min(width,Math.max(x0+1,Math.round(cx+(x+w/2)*pixels*k))),y1=Math.min(height,Math.max(y0+1,Math.round(cy-(y-h/2)*pixels*k)));
            if(x1>x0&&y1>y0&&x0<width&&y0<height)paint.rect(x0,y0,x1-x0,y1-y0,c);
        },FRONT_ORDER,f,pulse);
    }
}
