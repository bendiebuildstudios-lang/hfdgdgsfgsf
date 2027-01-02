package uk.bendiebuildstudios.partygames;
public class RideHillsVisualSmoke {
    static void ok(boolean v,String reason){if(!v)throw new AssertionError(reason);}
    public static void main(String[] args){
        float max=0,maxShort=0,min=0;
        for(long t=0;t<180000;t+=97){
            for(float z=-16;z<=4;z+=.25f)ok(RideRouteVisual.hillY(z,t)==0,"hit plane and rear stay flat");
            ok(Math.abs(RideRouteVisual.hillY(4.01f,t))<.001,"smooth hill entry");
            for(float z=4;z<31;z+=.25f){
                float y=RideRouteVisual.hillY(z,t);max=Math.max(max,y);min=Math.min(min,y);
                if(z<=8)maxShort=Math.max(maxShort,Math.abs(y));
                ok(Math.abs(y-RideRouteVisual.hillY(z+.01f,t))<.025,"continuous slope");
            }
            // Same world-space point as travel advances; amplitude fully open
            // beyond 14m, so the profile translates toward the rider.
            ok(Math.abs(RideRouteVisual.hillY(25,t)-RideRouteVisual.hillY(25-.65f,t+100))<.001,"forward wave travel");
        }
        ok(max>2&&min< -2&&maxShort>.65f,"visible long and short rolling slopes");
        float start=-16,depth=46.9f;int count=RideRouteVisual.hillSegments(start,depth);
        ok(count==47,"fine integer grid slices");
        for(int i=1;i<=count;i++){
            float a=RideRouteVisual.hillCut(start,depth,i-1,count),b=RideRouteVisual.hillCut(start,depth,i,count);
            ok(b>a&&b-a<=1.0001f,"bounded slice spacing");
        }
        float local=5.31f,localDepth=3.65f;int localCount=RideRouteVisual.hillSegments(local,localDepth);
        for(int i=1;i<localCount;i++)ok(RideRouteVisual.hillCut(local,localDepth,i,localCount)==Math.floor(local)+i,"terrain and rail share integer depth samples");
        System.out.println("RideHillsVisualSmoke PASS");
    }
}
