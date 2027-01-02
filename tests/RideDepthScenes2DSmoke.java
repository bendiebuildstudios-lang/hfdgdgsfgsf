package uk.bendiebuildstudios.partygames;
import java.util.*;

public final class RideDepthScenes2DSmoke {
    record R(int x,int y,int w,int h,int c){}
    static List<R> frame(String id,int w,int h,long t){
        List<R> out=new ArrayList<>();
        RideDepthScenes2D.draw(id,(x,y,a,b,c)->{if(x<0||y<0||a<=0||b<=0||x+a>w||y+b>h)throw new AssertionError("Clip "+id);out.add(new R(x,y,a,b,c));},w,h,t);
        if(out.size()>4000||out.size()<30)throw new AssertionError("Frame budget "+id+" "+out.size());
        int hy=h*35/100;
        if(out.stream().noneMatch(r->r.x==0&&r.y==hy&&r.w==w&&r.h==h-hy))throw new AssertionError("Ground plane "+id);
        return out;
    }
    public static void main(String[] args){
        for(String id:new String[]{"MINESHAFT","NETHER"}){
            Set<Integer> colors=new HashSet<>();Set<List<R>> frames=new HashSet<>();
            for(long t=0;t<18000;t+=347){
                List<R> a=frame(id,640,360,t);frames.add(a);a.forEach(r->colors.add(r.c));
                if(!a.equals(frame(id,640,360,t)))throw new AssertionError("Nondeterministic "+id);
            }
            if(frames.size()<40||colors.size()<40)throw new AssertionError("Insufficient variety "+id);
            for(int[] size:new int[][]{{120,84},{1920,1080}})for(long t:new long[]{0,942,12345,9000000})frame(id,size[0],size[1],t);
        }
        if(frame("MINESHAFT",640,360,1300).equals(frame("NETHER",640,360,1300)))throw new AssertionError("Shared art");
        System.out.println("Mineshaft and Nether 2D: complete ground, deterministic approach, varied palette and bounded clipping passed.");
    }
}
