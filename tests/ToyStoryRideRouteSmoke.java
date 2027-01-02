package uk.bendiebuildstudios.partygames;

import java.util.*;

public final class ToyStoryRideRouteSmoke {
    private record Frame(long hash,List<Float> depth,int count){}
    private static void need(boolean ok,String why){if(!ok)throw new AssertionError(why);}
    private static Frame frame(long time,long duration,boolean rich){
        long[] h={1};int[] n={0};var depth=new ArrayList<Float>();
        ToyStoryRideRoute.draw3D((x,y,z,w,height,d,c)->{
            need(Float.isFinite(x+y+z+w+height+d)&&w>0&&height>0&&d>0,"valid volume");
            need(z>=-20.001&&z+d<=47.001,"sightline clip");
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
        double span=ToyStoryRideRoute.span(duration);long bedTime=Math.round(span*.16/.0064);
        int[] bed={0,0,0};
        ToyStoryRideRoute.draw3D((x,y,z,w,h,d,c)->{if((Math.abs(y-3.62f)<.01f||Math.abs(y-4.02f)<.01f)&&w>7&&d>7&&z<0&&z+d>0)bed[0]++;if(y< -1.6f&&h>5&&w<.5f&&((x<-3&&x> -4)||(x>3&&x<4))&&z>=-4&&z<5)bed[1]++;if((Math.abs(x-9.6f)<.1f||Math.abs(x+9.68f)<.1f)&&h>7&&w<.1f)bed[2]++;},bedTime,duration,true,.5);
        need(bed[0]>=2&&bed[1]>=2&&bed[2]>=2,"cozier bedroom with high mattress over open legs");
        int[] outside={0};ToyStoryRideRoute.draw3D((x,y,z,w,h,d,c)->{if(Math.abs(y-3.62f)<.01f&&w>7&&d>7&&z<0&&z+d>0)outside[0]++;},bedTime+1500,duration,true,.5);need(outside[0]==0,"under-bed passage exits");
        // Every visible chapter join closes both the vertical and lateral
        // cross-section difference. Test both directions across all six worlds,
        // and ensure rear third-person sightline has floor and ceiling.
        for(int room=1;room<rooms;room++){
            int from=ToyStoryRideRoute.chapter(room-1,rooms),to=ToyStoryRideRoute.chapter(room,rooms);
            if(from==to)continue;
            long at=Math.round((room*span-10)/.0064);
            float join=(float)(room*span-at*.0064);
            float wa=from==0||from==5?9.6f:15f,wb=to==0||to==5?9.6f:15f;
            float ha=from==0||from==5?8.1f:from==2?7.4f:14f,hb=to==0||to==5?8.1f:to==2?7.4f:14f;
            boolean[] sealed={wa==wb,ha==hb,wa==wb};
            ToyStoryRideRoute.draw3D((x,y,z,w,h,d,c)->{
                if(z>join||z+d<join||d>.16f)return;
                if(x>=Math.min(wa,wb)-.01f&&x+w>=Math.max(wa,wb)&&y< -1.6f&&y+h>=Math.max(ha,hb)-1.64f)sealed[0]=true;
                if(x< -1.85f&&x+w>1.85f&&y<=Math.min(ha,hb)-1.63f&&y+h>=Math.max(ha,hb)-1.64f)sealed[1]=true;
                if(x<=-Math.max(wa,wb)&&x+w<=-Math.min(wa,wb)+.01f&&y< -1.6f&&y+h>=Math.max(ha,hb)-1.64f)sealed[2]=true;
            },at,duration,true,.5);
            need(sealed[0]&&sealed[1]&&sealed[2],"sealed chapter "+from+" -> "+to);
        }
        for(long at:new long[]{0,1000,duration/2,duration-100}){
            boolean[] cover={false,false,false};
            ToyStoryRideRoute.draw3D((x,y,z,w,h,d,c)->{if(z<=-19&&z+d>=-19&&x<0&&x+w>0){if(y< -1.64f&&h<.3f)cover[0]=true;if(y>3.25f&&h<.3f)cover[1]=true;}if(z<=-19.99f&&z+d<=-19.9f&&x<0&&x+w>0&&h>7f)cover[2]=true;},at,duration,true,.5);
            need(cover[0]&&cover[1]&&cover[2],"third person rear closure "+at);
        }
        long ballTime=Math.round(span*.71/.0064);Set<Integer> luxo=new HashSet<>();ToyStoryRideRoute.draw3D((x,y,z,w,h,d,c)->luxo.add(c),ballTime,duration,true,.5);
        need(luxo.containsAll(Set.of(0xfff4cc3f,0xff376cb5,0xffcc2b35)),"recognizable yellow blue red Luxo ball");
        long blocksTime=Math.round((1+.69)*span/.0064);int[] sideLetters={0,0};ToyStoryRideRoute.draw3D((x,y,z,w,h,d,c)->{if(w<.07f&&h>.06f&&d>.10f&&(c==0xffd9574f||c==0xff4d85bd||c==0xffefc34c)){if(x>2)sideLetters[0]++;if(x<-2)sideLetters[1]++;}},blocksTime,duration,true,.5);need(sideLetters[0]>=6,"embossed side lettering faces track");
        // Ground plane and shoulder are identical for a prop foot at every depth.
        for(int z=0;z<=45;z++){double k=ToyStoryRideRoute.perspective2D(z);need(Math.abs(ToyStoryRideRoute.toyY2D(-1.64f,63,156,z)-ToyStoryRideRoute.ground2D(63,156,z))<.51,"toy grounded at depth "+z);need(Math.abs(ToyStoryRideRoute.toyX2D(1.85f,160,100,k)-160-ToyStoryRideRoute.edge2D(100,k))<.51,"toy shoulder depth "+z);}
        need(!ToyStoryRideRoute.unique2D(duration).isEmpty(),"unique toy schedule");
        // The film dispatcher intentionally offers a single detailed 3D route.
        List<Integer> standard=new ArrayList<>(),extra=new ArrayList<>();
        RideFilmRoute.draw3D(RideScenery.DISNEY_TOYSTORY,(x,y,z,w,h,d,c)->standard.add(c),5000,duration,false,.5);
        RideFilmRoute.draw3D(RideScenery.DISNEY_TOYSTORY,(x,y,z,w,h,d,c)->extra.add(c),5000,duration,true,.5);
        need(standard.equals(extra),"one 3D option uses rich route");
        System.out.println("Toy Story six distinct room worlds, progressing scenery, hit lane safety and single rich 3D passed.");
    }
}
