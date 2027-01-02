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
        need(films==8,"Expected seven Disney plus premium film route");
        boolean[] aligned={false};
        RideFilmRoute.draw3D(RideScenery.DISNEY_CARS,(x,y,z,w,h,d,c)->{if((c==0xff78483b||c==0xfff4cb79)&&d==2.4f&&w<d)aligned[0]=true;},0,180000,false,.5);
        need(aligned[0],"Cars geometry stays road-aligned in the new route");
        System.out.println("Film progression: 8 cinematic six-chapter routes passed.");
    }
}
