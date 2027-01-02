package uk.bendiebuildstudios.partygames;

import java.util.*;

public final class RideTangledRouteSmoke {
    private record Frame(long hash,int count,int close,int backdrop){}
    private static void need(boolean ok,String why){if(!ok)throw new AssertionError(why);}
    private static Frame frame(long t,long duration,boolean extreme,double pulse){
        long[] hash={1};int[] count={0},close={0},sky={0};
        RideTangledRoute.draw3D((x,y,z,w,h,d,c)->{
            need(Float.isFinite(x+y+z+w+h+d)&&w>0&&h>0&&d>0,"Tangled valid volume");
            if(z+d>-18f&&z<48.99f&&y<3.39f&&y+h>-1.619f+.002f)need(x+w<=-1.849f||x>=1.849f,"Tangled lane obstruction");
            if(z>=0&&z<30&&y>-1.65f&&y<3.4f&&(x>=1.84f&&x<3.6f||x+w<=-1.84f&&x+w>-3.6f))close[0]++;
            if(z>53&&x<-10&&w>20&&h>2){int max=Math.max(c>>16&255,Math.max(c>>8&255,c&255));need(max>145,"dark room backdrop");sky[0]++;}
            hash[0]=31*hash[0]+Objects.hash(x,y,z,w,h,d,c);count[0]++;
        },t,duration,extreme,pulse);
        need(count[0]>25&&count[0]<650&&sky[0]>=4,"bounded bright Tangled route: "+count[0]);
        return new Frame(hash[0],count[0],close[0],sky[0]);
    }
    private static long flat(long t,long duration,int w,int h,double pulse){
        long[] hash={1};int[] count={0};boolean[] ground={false};
        RideTangledRoute.draw2D((x,y,bw,bh,c)->{need(x>=0&&y>=0&&bw>0&&bh>0&&x+bw<=w&&y+bh<=h,"Tangled 2D clip");if(x==0&&y==h*35/100&&bw==w&&bh==h-y)ground[0]=true;hash[0]=31*hash[0]+Objects.hash(x,y,bw,bh,c);count[0]++;},w,h,t,duration,pulse);
        need(ground[0]&&count[0]>20&&count[0]<2000,"Tangled grounded bounded 2D");return hash[0];
    }
    public static void main(String[] args){
        long duration=180000;int rooms=RideTangledRoute.rooms(duration);need(rooms>=18&&rooms<=24,"Tangled room count");var sets=new HashSet<Long>();var images=new HashSet<Long>();var worlds=new HashSet<Integer>();
        for(int r=0;r<rooms;r++){
            long t=Math.round((r+.5)*RideTangledRoute.span(duration)/.0064);
            need(RideTangledRoute.room(t,duration)==r,"progressive Tangled route");worlds.add(RideTangledRoute.chapter(r,rooms));
            Frame a=frame(t,duration,true,.1);need(a.close>0,"near roadside landmarks");sets.add(a.hash);images.add(flat(t,duration,640,360,.1));
            need(a.hash==frame(t,duration,true,.9).hash,"no synced geometry lights");need(flat(t,duration,640,360,.1)==flat(t,duration,640,360,.9),"no synced 2D lights");
        }
        need(worlds.size()==6&&sets.size()==rooms&&images.size()==rooms,"Tangled distinct chapters and subrooms");
        Set<Long> backdropGeometry=new HashSet<>();Set<Integer> actors=new HashSet<>();
        for(int chapter=0;chapter<6;chapter++){
            long[] sig={1};int[] count={0};RideTangledWorld.draw3D(chapter,(x,y,z,w,h,d,c)->{sig[0]=31*sig[0]+Objects.hash(x,y,z,w,h,d);count[0]++;},12000,15);
            need(backdropGeometry.add(sig[0])&&count[0]>25,"distinct chapter-specific environment geometry");
        }
        for(long t=0;t<duration;t+=500){
            Map<Integer,float[]> ranges=new HashMap<>();
            RideTangledRoute.draw3D((x,y,z,w,h,d,c)->{if(c==0xffae78c3||c==0xff91bd54){actors.add(c);float[] r=ranges.computeIfAbsent(c,k->new float[]{Float.POSITIVE_INFINITY,Float.NEGATIVE_INFINITY});r[0]=Math.min(r[0],z);r[1]=Math.max(r[1],z+d);}},t,duration,true,0);
            for(float[] r:ranges.values())need(r[1]-r[0]<3.5f,"duplicate concurrent named cameo");
        }
        need(actors.size()==2,"Rapunzel and Pascal cameos visible");
        for(long d:new long[]{60000,180000,300000})for(int i=0;i<6;i++){long t=(2L*i+1)*d/12;frame(t,d,false,.5);flat(t,d,320,180,.5);}
        for(int[] size:new int[][]{{12,12},{120,84},{1920,1080}})flat(523,duration,size[0],size[1],.5);
        System.out.println("Tangled progressive storybook route, bright environment, safe lane and unsynced lighting passed.");
    }
}
