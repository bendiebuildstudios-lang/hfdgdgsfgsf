package uk.bendiebuildstudios.partygames;

import java.util.*;

public final class ToyStoryRideRouteSmoke {
    private record Frame(long hash,List<Float> depth,int count){}
    private static void need(boolean ok,String why){if(!ok)throw new AssertionError(why);}
    private static Frame frame(long time,long duration,boolean rich){
        long[] h={1};int[] n={0};var depth=new ArrayList<Float>();
        ToyStoryRideRoute.draw3D((x,y,z,w,height,d,c)->{
            need(Float.isFinite(x+y+z+w+height+d)&&w>0&&height>0&&d>0,"valid volume");
            need(z>=-4.001&&z+d<=47.001,"sightline clip");
            if(z> -3.85f&&z<46.90f&&y<3.24f&&y+height>-1.49f+.001f)
                need(x+w<=-1.849f||x>=1.849f,"scenic object in hit lane: "+x+" "+y+" "+z+" "+w);
            if(z>=2&&z+d<=43&&w>.15&&height>.12)depth.add(z);
            h[0]=31*h[0]+Objects.hash(x,y,z,w,height,d,c);n[0]++;
        },time,duration,rich,.5);
        need(n[0]>10&&n[0]<650,"geometry bounded: "+n[0]);return new Frame(h[0],List.copyOf(depth),n[0]);
    }
    private static long flat(long t,long duration,int w,int h){
        long[] sig={1};int[] n={0};ToyStoryRideRoute.draw2D((x,y,bw,bh,c)->{
            need(x>=0&&y>=0&&bw>0&&bh>0&&x+bw<=w&&y+bh<=h,"2D clip");
            sig[0]=31*sig[0]+Objects.hash(x,y,bw,bh,c);n[0]++;
        },w,h,t,duration,.5);
        need(n[0]>20&&n[0]<2000,"2D budget "+n[0]);return sig[0];
    }
    public static void main(String[] args){
        long duration=180000;int rooms=ToyStoryRideRoute.rooms(duration);
        need(rooms>=18&&rooms<=24,"progressive room count");
        Set<Long> geometry=new HashSet<>(),paint=new HashSet<>();Set<Integer> worlds=new HashSet<>();
        for(int r=0;r<rooms;r++){
            long t=Math.round((r+.5)*ToyStoryRideRoute.span(duration)/.0064);
            need(ToyStoryRideRoute.room(t,duration)==r,"room progress");
            worlds.add(ToyStoryRideRoute.chapter(r,rooms));geometry.add(frame(t,duration,true).hash);paint.add(flat(t,duration,640,360));
            need(frame(t,duration,true).hash==frame(t,duration,true).hash,"deterministic");
        }
        need(worlds.size()==6&&geometry.size()==rooms&&paint.size()==rooms,"unique arrangements in all six worlds");
        long boundary=Math.round(ToyStoryRideRoute.span(duration)/.0064);
        Frame a=frame(boundary-1,duration,true),b=frame(boundary,duration,true);
        boolean shared=a.depth.stream().anyMatch(z->b.depth.stream().anyMatch(zz->Math.abs(z-zz-.0064f)<.001f));
        need(shared,"world structure moves continuously over room boundary");
        for(long d:new long[]{60000,180000,300000})for(int i=0;i<6;i++){
            long t=(2L*i+1)*d/12;frame(t,d,true);flat(t,d,320,180);
        }
        for(int[] size:new int[][]{{12,12},{120,84},{1920,1080}})flat(523,duration,size[0],size[1]);
        // The film dispatcher intentionally offers a single detailed 3D route.
        List<Integer> standard=new ArrayList<>(),extra=new ArrayList<>();
        RideFilmRoute.draw3D(RideScenery.DISNEY_TOYSTORY,(x,y,z,w,h,d,c)->standard.add(c),5000,duration,false,.5);
        RideFilmRoute.draw3D(RideScenery.DISNEY_TOYSTORY,(x,y,z,w,h,d,c)->extra.add(c),5000,duration,true,.5);
        need(standard.equals(extra),"one 3D option uses rich route");
        System.out.println("Toy Story six distinct room worlds, progressing scenery, hit lane safety and single rich 3D passed.");
    }
}
