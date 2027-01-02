package uk.bendiebuildstudios.partygames;

/** Standalone regression of the actual Big Hero 6 route and Baymax draw entry points. */
public final class RideBigHeroRouteSmoke {
    public static void main(String[] args){
        int max3=0,max2=0,frames=0,flightFrames=0;
        for(int z=0;z<=50;z++){
            double f=RideBigHeroRoute.perspective2D(z),ground=RideBigHeroRoute.ground2D(94,234,z);
            if(Math.abs(RideBigHeroRoute.propY2D(-1.64f,94,234,z)-ground)>.51)throw new AssertionError("Prop foot floats at "+z);
            if(Math.abs(RideBigHeroRoute.propX2D(1.78f,240,160,f)-240-RideBigHeroRoute.roadEdge2D(160,f))>.51)throw new AssertionError("Prop shoulder mismatch at "+z);
            if(z>0&&ground>=RideBigHeroRoute.ground2D(94,234,z-1))throw new AssertionError("Approach ground must descend toward player");
        }
        for(long dur:new long[]{12_000,35_000,38_000,65_000,85_000,150_000,180_000,300_000}){
            int count=RideBaymaxFlyby.passCount(dur);long old=-1;
            for(int i=0;i<count;i++){
                long a=RideBaymaxFlyby.passStart(dur,i),b=a+RideBaymaxFlyby.passLength(dur,i);
                if(a<0||b>dur||a<old)throw new AssertionError("Overlapping flight");old=b;
            }
            for(long t=0;t<dur;t+=173){
                int[] n={0};RideBigHeroRoute.draw3D((x,y,z,w,h,d,c)->{
                    if(!Float.isFinite(x+y+z+w+h+d)||w<=0||h<=0||d<=0)throw new AssertionError("Bad 3D dimensions");n[0]++;
                },t,dur,false,.55);if(n[0]>650)throw new AssertionError("3D budget");max3=Math.max(max3,n[0]);
                n[0]=0;RideBigHeroRoute.draw3D((x,y,z,w,h,d,c)->n[0]++,t,dur,true,.55);
                if(n[0]>650)throw new AssertionError("Extreme budget");max3=Math.max(max3,n[0]);
                n[0]=0;RideBigHeroRoute.draw2D((x,y,w,h,c)->{
                    if(x<0||y<0||w<=0||h<=0||x+w>480||y+h>270)throw new AssertionError("Unclipped 2D");
                    n[0]++;
                },480,270,t,dur,.55);if(n[0]>=2000)throw new AssertionError("2D budget");max2=Math.max(max2,n[0]);frames++;
                var f=RideBaymaxFlyby.sample(t,dur,false);
                if(f!=null){
                    flightFrames++;RideBaymaxFlyby.draw3D((x,y,z,w,h,d,c)->{if(x<1.5&&x+w>-1.5)throw new AssertionError("Baymax overlaps note lane");},t,dur,false,1);
                    RideBaymaxFlyby.draw2D((x,y,w,h,c)->{if(x<288&&x+w>192)throw new AssertionError("Baymax covers central lane");},480,270,t,dur,1);
                    var f2=RideBaymaxFlyby.sample(t+16,dur,false);
                    if(f2!=null&&f2.index()==f.index()&&Math.abs(f2.z()-f.z())>.30)throw new AssertionError("Flight jump");
                }
            }
        }
        System.out.println("PASS "+frames+" Big Hero frames, "+flightFrames+" active flybys; max 3D="+max3+", max 2D="+max2);
    }
}
