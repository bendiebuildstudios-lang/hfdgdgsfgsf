package uk.bendiebuildstudios.partygames;

import java.util.*;

/**
 * Local telephone-chain practice. A built-in sketch is the first drawing; the
 * player's description and recreation form the rest. No simulated AI judgment.
 */
final class SoloGarticPractice {
    static final int REVEAL_STEPS=4;
    static final long GUESS_MS=40_000,DRAW_MS=75_000,REVEAL_MS=9_000;
    private final SoloDrawingMatch.Sketch sketch;
    private final List<PartyDrawingGames.Stroke> drawing=new ArrayList<>();
    private long started,deadline;
    private String stage="GARTIC_GUESS",description="";
    private int reveal;
    SoloGarticPractice(long now,Random rng){
        var pool=SoloDrawingMatch.sketches();sketch=pool.get(rng.nextInt(pool.size()));
        started=now;deadline=now+GUESS_MS;
    }
    String stage(){return stage;}
    long remaining(long now){return Math.max(0,deadline-now);}
    int step(){return stage.equals("GARTIC_GUESS")?0:1;}
    int reveal(){return reveal;}
    String prompt(){return stage.equals("GARTIC_DRAW")?description:"";}
    String message(){return switch(stage){
        case "GARTIC_GUESS"->"Describe the bot drawing in your own words.";
        case "GARTIC_DRAW"->"Recreate your description. You won't see the bot drawing.";
        default->"Chain complete! Compare the original sketch and your recreation.";
    };}
    List<PartyDrawingGames.Stroke> ink(long now){
        if(stage.equals("GARTIC_GUESS")){
            int n=Math.min(sketch.ink().size(),Math.max(1,(int)Math.ceil(sketch.ink().size()*Math.max(0,now-started)/(double)REVEAL_MS)));
            return sketch.ink().subList(0,n);
        }
        if(stage.equals("GARTIC_DRAW"))return List.copyOf(drawing);
        if(reveal==1)return sketch.ink();
        if(reveal==3)return List.copyOf(drawing);
        return List.of();
    }
    boolean submit(String text,long now){
        if(stage.equals("GARTIC_GUESS")){
            if(text==null||text.isBlank())return false;
            description=text;stage="GARTIC_DRAW";started=now;deadline=now+DRAW_MS;return true;
        }
        if(stage.equals("GARTIC_DRAW")){stage="RESULT";deadline=0;reveal=0;return true;}
        return false;
    }
    boolean tick(long now){
        if(stage.equals("RESULT")||now<deadline)return false;
        if(stage.equals("GARTIC_GUESS"))return submit(sketch.word(),now);
        return submit("",now);
    }
    boolean line(PartyDrawingGames.Stroke s){
        if(!stage.equals("GARTIC_DRAW")||s==null||drawing.size()>=650||!PartyDrawingRules.validStroke(s.x1(),s.y1(),s.x2(),s.y2(),s.pen(),s.weight(),12))return false;
        drawing.add(s);return true;
    }
    void clear(){if(stage.equals("GARTIC_DRAW"))drawing.clear();}
    void show(int step){if(stage.equals("RESULT"))reveal=Math.max(0,Math.min(REVEAL_STEPS-1,step));}
    String revealText(){return reveal==0?sketch.word():reveal==2?description:"";}
    String revealAuthor(){return switch(reveal){case 0->"Original prompt";case 1->"Sketch Bot";case 2->"Your description";default->"Your recreation";};}
    boolean image(){return reveal==1||reveal==3;}
}