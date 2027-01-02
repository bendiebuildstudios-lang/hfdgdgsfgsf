package uk.bendiebuildstudios.partygames;

import java.util.*;

public final class RideNatureScenerySmoke {
    record Frame(long signature,int boxes,int closeProps,int brightBackdrop){}
    static void need(boolean yes,String why){if(!yes)throw new AssertionError(why);}
    static Frame frame(RideScenery theme,long time,long duration,boolean extreme,double pulse){
        long[] signature={1};int[] boxes={0},close={0},backdrop={0};
        RideNatureScenery.draw(theme,(x,y,z,w,h,d,c)->{
            need(Float.isFinite(x+y+z+w+h+d)&&w>0&&h>0&&d>0,"finite geometry "+theme);
            if(z<46.99f&&y<3.34f&&y+h>-1.615f+.002f)need(x+w<=-1.819f||x>=1.819f,"obstructed hit lane "+theme+" "+x+" "+y+" "+z);
            if(y>-1.60f&&y<3.35f&&z>=0&&z<32&&(x>=1.81f&&x<3.45f||x+w<=-1.81f&&x+w>-3.45f))close[0]++;
            if(z>=47&&x< -8&&w>16&&h>2){int R=c>>16&255,G=c>>8&255,B=c&255;need(Math.max(R,Math.max(G,B))>=160,"dark rectangular backdrop "+theme);backdrop[0]++;}
            signature[0]=31*signature[0]+Objects.hash(x,y,z,w,h,d,c);boxes[0]++;
        },time,pulse,duration,extreme);
        need(boxes[0]>35&&boxes[0]<(extreme?500:300),"scenery budget "+theme+" "+boxes[0]);
        need(close[0]>0,"close roadside props "+theme);need(backdrop[0]>=4,"sky/haze backdrop "+theme);
        return new Frame(signature[0],boxes[0],close[0],backdrop[0]);
    }
    public static void main(String[] args){
        long duration=180000L;var themes=List.of(RideScenery.CANDYLAND,RideScenery.JUNGLE,RideScenery.WINTER);var distinct=new HashSet<Long>();
        for(var s:themes){
            need(RideNatureScenery.supports(s),"support");
            var chapterHashes=new HashSet<Long>();
            for(int c=0;c<4;c++){
                long t=(2L*c+1)*duration/8;
                Frame a=frame(s,t,duration,false,.2),b=frame(s,t,duration,true,.2);
                need(a.signature()!=b.signature(),"extreme is a genuine deeper environment");
                need(a.equals(frame(s,t,duration,false,.8)),"no beat-driven scenery reset");
                chapterHashes.add(a.signature());
            }
            need(chapterHashes.size()==4,"progressive scenery within theme");
            distinct.add(frame(s,0,duration,false,.5).signature());
            for(long t:new long[]{-3000,0,499,8999,60000,9000000})frame(s,t,duration,false,.5);
        }
        need(distinct.size()==3,"three distinct themed environments");
        for(long n=0;n<100;n++){long t=RideNatureScenery.stationArrival(n);need(Math.abs(RideNatureScenery.stationZ(n,t+1)-RideNatureScenery.stationZ(n,t))<.007,"absolute continuous motion");}
        // Existing Candyland background remains in RideScenery; assert only its
        // alternative foreground emits many distinct, clipped passing designs.
        var flatShapes=new HashSet<Long>();
        for(int i=0;i<48;i++){
            long t=1000L*i+523;long[] sig={1};int[] count={0};
            RideNatureScenery.drawCandy2DProps((x,y,w,h,c)->{need(x>=0&&y>=0&&w>0&&h>0&&x+w<=640&&y+h<=360&&(c>>>24)>0,"Candy flat clip");sig[0]=31*sig[0]+Objects.hash(x,y,w,h,c);count[0]++;},640,360,t,duration);
            need(count[0]>0&&count[0]<1800,"Candy flat foreground budget");flatShapes.add(sig[0]);
        }
        need(flatShapes.size()>=16,"Candy passing designs must be diverse");
        for(int[] size:new int[][]{{12,12},{120,84},{1920,1080}}){int[] count={0};RideNatureScenery.drawCandy2DProps((x,y,w,h,c)->{need(x>=0&&y>=0&&w>0&&h>0&&x+w<=size[0]&&y+h<=size[1],"Candy resize clip");count[0]++;},size[0],size[1],523,duration);need(count[0]<3600,"Candy resized foreground bounded");}
        // Explicit user-facing verge colors, continuous volcanic river and distinct saucers.
        for(var theme:new RideScenery[]{RideScenery.JUNGLE,RideScenery.CANDYLAND,RideScenery.WINTER,RideScenery.UNDERWATER,RideScenery.VOLCANO,RideScenery.UFO}){
            int[] counts={0,0,0};int color=switch(theme){case JUNGLE->0xff438c3f;case CANDYLAND->0xffffd28a;case WINTER->0xffe4eff8;case UNDERWATER->0xffe0c78b;case VOLCANO->0xff24191d;default->0xff596e89;};
            for(long t=0;t<20000;t+=479){
                java.util.Arrays.fill(counts,0);
                RideScenery3D.drawExtreme(theme,(x,y,z,w,h,d,c)->{
                    if(c==color){if(x<0)counts[0]++;else counts[1]++; if(theme!=RideScenery.UFO)need(x+w<=-1.74f||x>=1.74f,"verge in note lane "+theme);}
                    counts[2]++;
                },t,.4);
                need(counts[0]>0&&counts[1]>0,"both sides "+theme);
                need(counts[2]<=650,"expanded scene budget "+theme+" "+counts[2]);
            }
        }
        need(!RideNatureScenery.supports(RideScenery.MEGAPARTY),"other themes untouched");
        System.out.println("Candyland/Jungle/Winter 3D progressive scenery, close props, bright sky and lane safety passed.");
    }
}
