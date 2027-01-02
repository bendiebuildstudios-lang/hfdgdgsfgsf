package uk.bendiebuildstudios.partygames;
public final class RideInfinityWarSmoke {
    public static void main(String[] args){
        long duration=207000L;
        int max2=0,max3=0;
        java.util.HashSet<Integer> chapters=new java.util.HashSet<>();
        for(long t=0;t<=duration;t+=671){
            chapters.add(RideInfinityWarRoute.chapter(t,duration));
            for(int[] size:new int[][]{{320,180},{1280,720},{2560,1440}}){
                int w=size[0],h=size[1];int[] calls={0,0};
                RideInfinityWarRoute.draw2D((x,y,bw,bh,c)->{
                    if(x<0||y<0||bw<=0||bh<=0||x+bw>w||y+bh>h)throw new AssertionError("2D bounds");
                    if(x==0&&y==h*35/100&&bw==w&&bh==h-y&&(c>>>24)==255)calls[1]++;
                    calls[0]++;
                },w,h,t,duration,.8);
                if(calls[1]!=1||calls[0]>=2000)throw new AssertionError("2D ground/budget "+calls[0]);
                max2=Math.max(max2,calls[0]);
            }
            for(boolean extreme:new boolean[]{false,true}){
                int[] calls={0};RideInfinityWarRoute.draw3D((x,y,z,w,h,d,c)->{
                    if(!Float.isFinite(x+y+z+w+h+d)||w<=0||h<=0||d<=0)throw new AssertionError("3D bounds");
                    if(y>=-1.64f&&y<5f&&h>.20f&&x<1.7f&&x+w> -1.7f&&z>-4&&z<43)throw new AssertionError("lane obstruction");
                    calls[0]++;
                },t,duration,extreme,.8);
                if(calls[0]>650)throw new AssertionError("3D budget "+calls[0]);max3=Math.max(max3,calls[0]);
            }
        }
        // Character flyby must advance toward the player and appear in both render modes.
        long crossing=Math.round(duration*.13);float[] near={Float.MAX_VALUE},far={Float.MAX_VALUE};int[] red2={0};
        RideInfinityWarRoute.draw3D((x,y,z,w,h,d,c)->{if(c==0xffa71e2a)far[0]=Math.min(far[0],z);},crossing-1200,duration,true,0);
        RideInfinityWarRoute.draw3D((x,y,z,w,h,d,c)->{if(c==0xffa71e2a)near[0]=Math.min(near[0],z);},crossing+1200,duration,true,1);
        RideInfinityWarRoute.draw2D((x,y,w,h,c)->{if(c==0xffa71e2a)red2[0]++;},1280,720,crossing,duration,.4);
        if(far[0]<12||near[0]>3||red2[0]<3)throw new AssertionError("Iron Man flyby movement/2D missing: "+far[0]+" -> "+near[0]);
        java.util.HashSet<Integer> filmColors=new java.util.HashSet<>();
        for(long t=duration/2;t<duration;t+=750)RideInfinityWarRoute.draw3D((x,y,z,w,h,d,c)->filmColors.add(c),t,duration,true,.6);
        for(int c:new int[]{0xff3c5157,0x5557cced,0xff936a9d,0xffb77fed,0xff68b8ec,0xffe9a052,0xffed6878,0xff79cd96,0xfff3d984})if(!filmColors.contains(c))throw new AssertionError("Missing signature landmark/stone "+Integer.toHexString(c));
        if(chapters.size()!=6||Math.abs(RideInfinityWarRoute.z(10,1000)-RideInfinityWarRoute.z(10,2000)-6.4)>0.001)throw new AssertionError("route progression");
        System.out.println("Infinity War route smoke passed: max2D="+max2+", max3D="+max3);
    }
}
