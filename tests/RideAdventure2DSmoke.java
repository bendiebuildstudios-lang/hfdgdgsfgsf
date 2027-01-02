package uk.bendiebuildstudios.partygames;
import java.util.*;
public class RideAdventure2DSmoke{
    static void ok(boolean b,String why){if(!b)throw new AssertionError(why);}
    static record R(int x,int y,int w,int h,int c){}
    static List<R> frame(String theme,int w,int h,long t){
        var out=new ArrayList<R>();
        RideAdventureRoutes.draw2D(theme,(x,y,bw,bh,c)->{
            ok(x>=0&&y>=0&&bw>0&&bh>0&&x+bw<=w&&y+bh<=h,"viewport clip "+theme);
            if(theme.equals("ROOMS")&&y>=h*35/100&&x<w/2&&x+bw>w/2&&!(x==0&&y==h*35/100&&bw==w&&c==0xff080d23))throw new AssertionError("room frame obstructs central lane");
            out.add(new R(x,y,bw,bh,c));
        },w,h,t,180000);
        return out;
    }
    public static void main(String[] args){
        for(long n=0;n<100;n++){
            ok(Math.abs(RideRoomRush2D.depth(n,1100)-RideRoomRush2D.depth(n,1000)+.65)<.003,"gate forward movement");
            ok(Math.abs(RideAdventure2D.depth(n,1100)-RideAdventure2D.depth(n,1000)+.65)<.003,"side prop forward movement");
        }
        ok(RideRoomRush2D.perspective(7)>RideRoomRush2D.perspective(21),"gate expands on approach");
        ok(RideAdventure2D.perspective(7)>RideAdventure2D.perspective(21),"near props expand");
        Set<Integer> types=new HashSet<>();for(long n=0;n<6;n++)types.add(RideRoomRush2D.room(n));ok(types.size()==6,"six distinct rooms");
        for(String theme:List.of("ROOMS","HILLS","CORNERS")){
            Set<List<R>> samples=new HashSet<>();int max=0,minColors=999;
            for(long t=0;t<180000;t+=853)for(int[] size:new int[][]{{12,12},{320,180},{640,360},{1920,1080}}){
                var f=frame(theme,size[0],size[1],t);
                ok(f.size()>2&&f.size()<600,"bounded artwork "+theme+" "+f.size());max=Math.max(max,f.size());
                if(size[0]==640){samples.add(f);minColors=Math.min(minColors,(int)f.stream().map(R::c).distinct().count());}
            }
            ok(samples.size()>180&&minColors>12,"varied detailed scene "+theme+" minColors="+minColors);
            System.out.println(theme+" 2D PASS "+samples.size()+" distinct frames, max "+max+" rects, colors >= "+minColors);
        }
    }
}
