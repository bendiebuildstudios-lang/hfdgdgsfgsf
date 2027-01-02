package uk.bendiebuildstudios.partygames;

import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

/** Tests scenery speed/distance independently from charts, road-facing vehicle
 * details, stable passing direction and bounded unique route scenery. */
public final class RideCarsRouteSmoke {
    private static void need(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    public static void main(String[] args){
        for(long duration:new long[]{60_000L,180_000L,300_000L}){
            need(RideCarsRoute.trafficDirection(1)==-1&&RideCarsRoute.trafficDirection(-1)==1,"Screen-left must approach face-first, screen-right must face forward");
            need(RideCarsRoute.distance(-500,duration)==0,"No motion in countdown");
            double min=1,max=0;
            for(long t=0;t<=duration;t+=100){
                double v=RideCarsRoute.speed(t,duration),next=RideCarsRoute.distance(t+1,duration)-RideCarsRoute.distance(t,duration);
                need(v>0&&Math.abs(v-next)<.00005,"Integrated motion derivative");
                min=Math.min(v,min);max=Math.max(v,max);
                double road=RideCarsRoute.distance(t+100,duration)-RideCarsRoute.distance(t,duration);
                double same=RideCarsRoute.trafficZ(10,-1,t,duration)-RideCarsRoute.trafficZ(10,-1,t+100,duration);
                double oncoming=RideCarsRoute.trafficZ(10,1,t,duration)-RideCarsRoute.trafficZ(10,1,t+100,duration);
                need(same>0&&same<road&&oncoming>road&&Math.abs(same/road-.38)<.002,"World-forward outgoing car, genuine opposite closure");
                need(RideCarsRoute.chapterAtDistance(RideCarsRoute.distance(t,duration),duration)==RideCarsRoute.chapter(t,duration),"Distance-based progression");
            }
            need(max>min*3,"Visually varied speed");
        }
        // Each individual roadside reflector/dash advances by the exact
        // integrated travel distance rather than drifting sideways.
        for(long t=0;t<180000;t+=211){double a=RideCarsRoute.distance(t,180000),b=RideCarsRoute.distance(t+37,180000);
            long n=(long)Math.floor(a/RideCarsRoute.FLOW_SPACING)+5;
            need(Math.abs((RideCarsRoute.flowZ(n,a)-RideCarsRoute.flowZ(n,b))-(b-a))<.001,"Optic flow not tied to route speed");
        }
        Set<Long> signatures=new HashSet<>();
        for(var v:RideCarsRoute.Vehicle.values())for(int direction:new int[]{-1,1}){
            boolean[] oriented={false,false,false,false,false};long[] signature={1};
            RideCarsRoute.car((x,y,z,w,h,d,c)->{
                signature[0]=signature[0]*31+Objects.hash(x,y,z,w,h,d,c);
                if(c==0xffffedd7)oriented[0]|=(z+d*.5f)*direction>0;
                if(c==0xffff4851)oriented[1]|=(z+d*.5f)*direction<0;
                if(c==0xffc52f38&&d>2&&d>w)oriented[2]=true;
                if(c==0xff5788a4){need((z+d*.5f)*direction>0,"Eyes painted on wrong end");oriented[3]=true;}
                if(c==0xffd8dce3){need((z+d*.5f)*direction<0,"Rear number plate on wrong end");oriented[4]=true;}
            },0,0,direction,0xffc52f38,v);
            need(oriented[0]&&oriented[1]&&oriented[2]&&oriented[3]&&oriented[4],"Road-aligned headlights/taillights/body "+v);
            signatures.add(signature[0]);
        }
        need(signatures.size()==10,"Five distinct vehicle shapes and both headings");
        Set<Long> scenes=new HashSet<>();
        for(int chapter=0;chapter<6;chapter++)for(boolean extreme:new boolean[]{false,true}){
            long t=(chapter*2L+1)*180000/12;int[] n={0};long[] hash={1};
            RideCarsRoute.draw3D((x,y,z,w,h,d,c)->{need(Float.isFinite(x+y+z+w+h+d)&&w>0&&h>0&&d>0,"Valid geometry");n[0]++;hash[0]=hash[0]*31+Objects.hash(x,y,z,w,h,d,c);},t,180000L,extreme,.4);
            need(n[0]>=20&&n[0]<=650,"Bounded geometry: "+n[0]);if(!extreme)scenes.add(hash[0]);
        }
        need(scenes.size()==6,"Six different scenes");
        for(long t=0;t<180000;t+=173)for(boolean extreme:new boolean[]{false,true}){
            int[] total={0},posts={0};
            RideCarsRoute.draw3D((x,y,z,w,h,d,c)->{
                total[0]++;if(c==0xfff6c875){posts[0]++;need(Math.abs(x)>4.25f&&Math.abs(x)<4.65f,"Flow post lane clearance");}
                if(y> -1.67f&&y<.25f&&h<2.2f&&w<2f&&d<4f&&(x>=1.85f&&x+w<4.55f||x+w<=-1.85f&&x> -4.55f))
                    need(z>=-5.001f&&z+d<=47.001f,"Traffic extends through end wall");
            },t,180000,extreme,.5);need(total[0]<=650&&posts[0]>=10,"Optic flow budget/presence "+total[0]+" / "+posts[0]);
        }
        for(int z=46;z>0;z--)need(RideCarsRoute.flatGroundY(94,210,z)<RideCarsRoute.flatGroundY(94,210,z-1),"Forward ground depth not monotone");
        need(RideCarsRoute.flatGroundY(94,210,0)==210,"Ground row must meet the exact rail near row");
        Set<Long> flat=new HashSet<>();
        for(long t=0;t<180000;t+=3131)for(int[] size:new int[][]{{320,180},{480,270},{1920,1080},{240,320}}){
            int[] n={0};long[] sig={1};boolean[] ground={false};
            RideCarsRoute.draw2D((x,y,w,h,c)->{need(x>=0&&y>=0&&w>0&&h>0&&x+w<=size[0]&&y+h<=size[1],"Cars 2D viewport bounds");
                if(x==0&&y==size[1]*35/100&&w==size[0]&&h==size[1]-y)ground[0]=true;
                n[0]++;sig[0]=31*sig[0]+Objects.hash(x,y,w,h,c);
            },size[0],size[1],t,180000,.5);
            need(n[0]>20&&n[0]<2000&&ground[0],"Cars flat perspective budget / ground "+n[0]);flat.add(sig[0]);
        }
        need(flat.size()>100,"2D route must advance smoothly and vary by chapter");
        System.out.println("Cars route: integrated pacing, traffic orientation, ground-level 2D projection and geometry passed.");
    }
}
