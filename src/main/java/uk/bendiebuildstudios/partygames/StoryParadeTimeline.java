package uk.bendiebuildstudios.partygames;

import java.util.*;

/** Story variant shares the immutable recorded parade route without editing it. */
final class StoryParadeTimeline {
    static final int SCENES=35, CLUBHOUSE=34;
    private final long finaleMs;
    static final double GAP=18, FIRST_GAP=26;
    record SceneFrame(int index,ParadeTimeline.Pose pose,long elapsed,double progress,boolean holding){}
    private final ParadeTimeline.Path main,full;
    private final double speed,spacing;
    StoryParadeTimeline(ParadeTimeline.Path main,ParadeTimeline.Path full,int desiredSeconds,long finaleMs){
        this.main=Objects.requireNonNull(main);this.full=Objects.requireNonNull(full);
        if(main.length()<12||full.length()+.01<main.length())throw new IllegalArgumentException("Invalid story route");
        speed=main.speed();this.finaleMs=Math.max(1_000,Math.min(900_000,finaleMs));
        // Preserve ordinary walking speed. Only entrance gaps stretch when extra time is available.
        double available=Math.max(0,(Math.max(180,desiredSeconds)*1000L-this.finaleMs)*speed/1000-main.length()-FIRST_GAP);
        spacing=Math.max(GAP,Math.min(32,available/(SCENES-2)));
    }
    double offset(int i){return i==0?0:FIRST_GAP+(i-1)*spacing;}
    long entrance(int i){return (long)Math.ceil(offset(i)/speed*1000);}
    long clubhouseStart(){return (long)Math.ceil((offset(CLUBHOUSE)+main.length())/speed*1000);}
    long end(){return clubhouseStart()+finaleMs;}
    SceneFrame frame(int i,long ms){
        if(i<0||i>=SCENES||ms<0||ms>=clubhouseStart())return null;
        double distance=ms*speed/1000-offset(i);
        if(distance<0)return null;
        // Every group reaches the exact saved route endpoint; former groups continue along the
        // recorded exit. The final group stops at the clubhouse transition instead.
        ParadeTimeline.Pose p=i==CLUBHOUSE?main.sample(Math.min(main.length(),distance)):full.sampleIncludingTail(distance);
        if(p==null)return null;
        return new SceneFrame(i,p,Math.max(0,ms-entrance(i)),Math.min(1,distance/main.length()),false);
    }
    List<SceneFrame> frames(long ms){
        if(ms<0||ms>=clubhouseStart())return List.of();
        var list=new ArrayList<SceneFrame>();
        for(int i=0;i<SCENES;i++){var f=frame(i,ms);if(f!=null)list.add(f);}
        return list;
    }
    long finaleAge(long ms){return ms-clubhouseStart();}
}
