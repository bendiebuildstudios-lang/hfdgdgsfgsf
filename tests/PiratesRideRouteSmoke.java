package uk.bendiebuildstudios.partygames;

import java.util.*;

public final class PiratesRideRouteSmoke {
    private static void need(boolean ok,String why){if(!ok)throw new AssertionError(why);}
    private record Frame(long signature,int count,boolean water,boolean mermaid){}
    private static Frame frame(long t,long duration,boolean rich,double pulse){
        long[] sig={1};int[] count={0},sides={0,0,0};boolean[] water={false},mermaid={false},roof={false};
        PiratesRideRoute.draw3D((x,y,z,w,h,d,c)->{
            need(Float.isFinite(x+y+z+w+h+d)&&w>0&&h>0&&d>0,"invalid geometry");
            count[0]++;sig[0]=31*sig[0]+Objects.hash(x,y,z,w,h,d,c);
            if(x==-32&&w==64&&y+h<=-1.69f){water[0]=true;need(z<=-19&&z+d>=69&&((c&255)>((c>>16)&255)),"continuous blue ocean under boat and both sides");}
            if(w<.11f&&d>=74f&&h>4f&&Math.abs(x)>31.9f){sides[x<0?0:1]++;need(z<=-19&&z+d>=69,"sky side depth gap");need((c>>>24)==255,"opaque cavern wall");}
            if(z<=-19&&d<.11f&&x==-32&&w==64&&h>4f)sides[2]++;
            if(c==0xff5da798&&z>=0&&z<=3.5f)mermaid[0]=true;
            if(c==0xff5da798||c==0xff8bc7aa||c==0xffa95e59){need(x>1.9f,"mermaid must stay outside right boat lane");}
            if(z>=-4.1f&&z<54.9f&&y<3.4f&&y+h>-1.665f+.001f)
                need(x+w<=-1.899f||x>=1.899f,"scenery intruding on boat/game lane");
            if(y>=22.9f&&x<=-32.1f&&x+w>=32.1f&&z<=-19.1f&&z+d>=69.1f)roof[0]=true;
            if(z>=-5&&z<55&&x< -1.9f&&x+w>1.9f&&y>2.8f&&y<15f)
                throw new AssertionError("unexpected low ceiling/room panel");
        },t,duration,rich,pulse);
        need(count[0]>=30&&count[0]<650,"geometry budget "+count[0]);need(water[0],"wide water surface required");need(roof[0],"continuous high roof joins every wall and rear camera");need(sides[0]==6&&sides[1]==6&&sides[2]==6,"side and rear horizons must exist");
        return new Frame(sig[0],count[0],water[0],mermaid[0]);
    }
    private static long flat(long t,long duration,int w,int h,double pulse){
        long[] sig={1};int[] count={0};boolean[] ground={false};
        PiratesRideRoute.draw2D((x,y,bw,bh,c)->{need(x>=0&&y>=0&&bw>0&&bh>0&&x+bw<=w&&y+bh<=h,"2D bounds");if(x==0&&y==h*35/100&&bw==w&&bh==h-y)ground[0]=true;sig[0]=31*sig[0]+Objects.hash(x,y,bw,bh,c);count[0]++;},w,h,t,duration,pulse);
        need(ground[0],"water horizon meets track");need(count[0]>20&&count[0]<2000,"2D budget");return sig[0];
    }
    public static void main(String[] args){
        long duration=180000;int rooms=PiratesRideRoute.rooms(duration);need(rooms>16&&rooms<=24,"progressive route");
        var shapes=new HashSet<Long>();var images=new HashSet<Long>();var regions=new HashSet<Integer>();var mermaidRooms=new HashSet<Integer>();
        for(int r=0;r<rooms;r++){
            long t=Math.round((r+.5)*PiratesRideRoute.length(duration)/.0058);
            need(PiratesRideRoute.room(t,duration)==r,"non-looping room progression");
            regions.add(PiratesRideRoute.family(r,rooms));shapes.add(frame(t,duration,true,.1).signature);images.add(flat(t,duration,640,360,.1));
            need(frame(t,duration,true,.1).signature==frame(t,duration,true,.9).signature,"no beat-synced geometry");
            need(flat(t,duration,640,360,.1)==flat(t,duration,640,360,.9),"no beat-synced flat lights");
            for(long t2=Math.round(r*PiratesRideRoute.length(duration)/.0058);t2<t+PiratesRideRoute.length(duration)/.0058*.5;t2+=200)
                if(frame(t2,duration,true,.5).mermaid)mermaidRooms.add(r);
        }
        need(regions.size()==6&&shapes.size()==rooms&&images.size()==rooms,"distinct coast regions and ships");
        need(mermaidRooms.size()==1,"exactly one rare mermaid encounter: "+mermaidRooms);
        for(long d:new long[]{60000,180000,300000})for(int i=0;i<6;i++){long t=(2L*i+1)*d/12;frame(t,d,false,.5);flat(t,d,320,180,.5);}
        for(int[] size:new int[][]{{12,12},{120,84},{1920,1080}})flat(12345,duration,size[0],size[1],.5);
        List<Float> waveA=new ArrayList<>(),waveB=new ArrayList<>();
        PiratesRideRoute.draw3D((x,y,z,w,h,d,c)->{if(Math.abs(y+1.69f)<.001f&&Math.abs(d-.18f)<.001f)waveA.add(z);},2000,duration,true,.5);
        PiratesRideRoute.draw3D((x,y,z,w,h,d,c)->{if(Math.abs(y+1.69f)<.001f&&Math.abs(d-.18f)<.001f)waveB.add(z);},2100,duration,true,.5);
        need(waveA.size()>15&&waveA.stream().anyMatch(z->waveB.stream().anyMatch(v->Math.abs(v-z+.58f)<.002f)),"water visibly moves backwards at scene speed");
        System.out.println("Pirate enclosed ocean, ship variety, rear roof, moving water, rare encounter, unobstructed boat lane and no beat lighting passed.");
    }
}
