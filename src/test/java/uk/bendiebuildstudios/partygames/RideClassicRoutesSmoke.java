package uk.bendiebuildstudios.partygames;

import java.util.HashSet;
import java.util.Arrays;

/** Regression of actual classic scenery draw entry points, including Sunset road-level correction. */
public final class RideClassicRoutesSmoke {
    public static void main(String[] args){
        var poseA=RideClassicRoutes.sunsetCarPose(0,4,1,60);var poseB=RideClassicRoutes.sunsetCarPose(1000,4,1,60);
        if(poseA.equals(poseB)||!poseA.equals(RideClassicRoutes.sunsetCarPose(0,4,1,60)))throw new AssertionError("Car movement must be smooth and deterministic");
        for(long t=0;t<10_000;t+=11)for(int side:new int[]{-1,1}){var pose=RideClassicRoutes.sunsetCarPose(t,12,side,60);if(Math.abs(pose.bob())>2.101f||Math.abs(pose.angle())>.030f)throw new AssertionError("Excessive car movement");}
        if(!RideClassicRoutes.stationBoundsSafe())throw new AssertionError("Near motif crosses lane/side wall");
        int max3=0,max2=0,frames=0;int[] lights={0,0};
        for(var theme:new RideScenery[]{RideScenery.SUNSET,RideScenery.RETRO,RideScenery.HAUNTED})
            for(long d:new long[]{30_000,180_000,300_000}){
                for(int side:new int[]{-1,1}){
                    var kinds=new HashSet<Integer>();for(int i=0;i<40;i++)kinds.add(RideClassicRoutes.variant(theme,i,side,d));
                    if(kinds.size()<8)throw new AssertionError("Insufficient station variety");
                }
                for(long t=0;t<d;t+=173){
                    int[] n={0};for(boolean extreme:new boolean[]{false,true}){
                        n[0]=0;float shell=theme==RideScenery.SUNSET?(extreme?5.20f:4.83f):(extreme?4.6f:4.23f);
                        RideClassicRoutes.draw3D(theme,(x,y,z,w,h,depth,c)->{
                            if(!Float.isFinite(x+y+z+w+h+depth)||w<=0||h<=0||depth<=0||x< -shell-.01||x+w>shell+.01)
                                throw new AssertionError("Bad geometry "+theme+" "+x+"/"+(x+w));
                            if((theme==RideScenery.SUNSET||theme==RideScenery.HAUNTED)&&z<33&&z+depth>-.3&&y+h>-.85f&&y<1.10f&&w<6&&x+w> -1.82f&&x<1.82f)throw new AssertionError("Classic side scenery 3D note buffer collision "+x+"/"+(x+w)+" z="+z);n[0]++;
                        },t,.7,d,extreme);if(n[0]>650)throw new AssertionError("3D budget");max3=Math.max(max3,n[0]);
                    }
                    n[0]=0;RideClassicRoutes.draw2DProps(theme,(x,y,w,h,c)->{
                        if(theme==RideScenery.SUNSET){
                            int edge=RideClassicRoutes.sunsetRoadEdge(480,270,y+h-1);
                            if(x<0||y<0||x+w>480||y+h>270||x+w>240-edge&&x<240+edge)throw new AssertionError("Sunset road collision");
                            if(c==0xffff6568)lights[0]++;if(c==0xffffdc9e)lights[1]++;
                        }else{
                            int l=Math.max(0,x),r=Math.min(480,x+w);if(r>l&&l<288&&r>192)throw new AssertionError("Non-Sunset 2D prop overlaps central lane");
                        }
                        if(w<=0||h<=0)throw new AssertionError("Bad rect");n[0]++;
                    },480,270,t,.7,d);if(n[0]>=2000)throw new AssertionError("2D budget");
                    max2=Math.max(max2,n[0]);frames++;
                }
            }
        if(lights[0]==0||lights[1]==0)throw new AssertionError("Cars not visible");
        int aspects=0;
        for(int[] sz:new int[][]{{320,240},{1920,1080},{240,320},{600,180}})for(long t=0;t<180_000;t+=791){
            int sw=sz[0],sh=sz[1];RideClassicRoutes.draw2DProps(RideScenery.SUNSET,(x,y,w,h,c)->{
                int edge=RideClassicRoutes.sunsetRoadEdge(sw,sh,y+h-1);
                if(x<0||y<0||x+w>sw||y+h>sh||x+w>sw/2-edge&&x<sw/2+edge)throw new AssertionError("Aspect ratio road collision");
            },sw,sh,t,.7,180_000);aspects++;
        }
        System.out.println("PASS "+frames+" classic frames, "+aspects+" extra aspect-ratio frames; max 3D="+max3+", 2D="+max2+", rear/front light rects="+Arrays.toString(lights));
    }
}
