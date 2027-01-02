package uk.bendiebuildstudios.partygames;

import java.util.*;

public final class RideFilmRouteSmoke {
    static void need(boolean v,String why){if(!v)throw new AssertionError(why);}
    static long signature(RideScenery theme,long t,long duration,boolean extreme){
        long[] hash={1};int[] count={0};
        RideFilmRoute.draw3D(theme,(x,y,z,w,h,d,c)->{need(Float.isFinite(x+y+z+w+h+d)&&w>0&&h>0&&d>0,"Valid film geometry");count[0]++;hash[0]=hash[0]*31+Objects.hash(x,y,z,w,h,d,c);},t,duration,extreme,.5);
        need(count[0]>=20&&count[0]<=650,"Bounded film scene "+theme+" "+count[0]);return hash[0];
    }
    public static void main(String[] args){
        need(RideFilmRoute.arrival(1)>0,"positive distance");
        for(long duration:new long[]{60000L,180000L,300000L}){
            for(int chapter=0;chapter<6;chapter++){long middle=(2L*chapter+1)*duration/12;need(RideFilmRoute.chapter(middle,duration)==chapter,"duration-scaled chapter");}
            for(long station=0;station<80;station++){long t=RideFilmRoute.arrival(station);need(Math.abs(RideFilmRoute.stationZ(station,t+1)-RideFilmRoute.stationZ(station,t))<.008,"Continuous station movement");need(RideFilmRoute.stationChapter(station,duration)==RideFilmRoute.chapter(t,duration),"Stable absolute station");}
        }
        int films=0;
        for(var theme:RideScenery.values())if(RideFilmRoute.supports(theme)){films++;
            Set<Integer> sky=new HashSet<>();Set<Long> spatial=new HashSet<>(),flat=new HashSet<>();
            for(int chapter=0;chapter<6;chapter++){
                long t=(2L*chapter+1)*180000L/12;sky.add(RideFilmRoute.chapterScene(theme,chapter).sky());spatial.add(signature(theme,t,180000L,true));signature(theme,t,180000L,false);
                long[] hash={1};int[] count={0};RideFilmRoute.draw2D(theme,(x,y,w,h,c)->{need(x>=0&&y>=0&&x+w<=640&&y+h<=360&&w>0&&h>0,"2D film clip");hash[0]=hash[0]*31+Objects.hash(x,y,w,h,c);count[0]++;},640,360,t,180000L,.5);need(count[0]>20&&count[0]<2000,"2D film budget");flat.add(hash[0]);
            }
            need(sky.size()==6&&spatial.size()==6&&flat.size()==6,"Every film must progress through six distinctive scenes "+theme);
        }
        need(films==9,"Expected eight Disney plus premium film route");
        int balloons=0;for(long row=0;row<Math.round(180000*.0064/13.6);row++){
            need(!RideFilmRoute.upFlatKindName(row,180000,-1).equals(RideFilmRoute.upFlatKindName(row,180000,1)),"UP opposite sides repeat");
            int visible=0;for(long q=row;q<row+4;q++)for(int side:new int[]{-1,1})if(RideFilmRoute.upFlatKindName(q,180000,side).equals("BALLOONS"))visible++;
            need(visible<=1,"UP floating house duplicated");balloons+=visible;
        }need(balloons>0,"UP flying house retained");
        for(long t=-3000;t<180_000;t+=1371)for(boolean detailed:new boolean[]{false,true}){
            boolean[] sand={false,false};int expectedTerrain=RideStitchRoute.trackGroundColor(t,180000);
            RideStitchRoute.draw3D((x,y,z,w,h,d,c)->{
                if(c==expectedTerrain&&d>=67.99f&&h<=.02f&&z<=-6&&z+d>=62){
                    int i=x<0?0:1;need(x+w<=-1.749f||x>=1.749f,"Stitch sand crosses rail lane");sand[i]=true;
                }
            },t,180000,detailed,.5);
            need(sand[0]&&sand[1],"Stitch continuous color-matched terrain must reach the shell horizon on both sides");
        }
        RideCarsRouteSmoke.main(new String[0]);
        System.out.println("Film progression: 9 cinematic six-chapter routes passed.");
    }
}
