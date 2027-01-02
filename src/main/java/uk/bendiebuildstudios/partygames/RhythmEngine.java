package uk.bendiebuildstudios.partygames;

import java.util.ArrayList;
import java.util.List;

/** Rendering, audio and networking-independent timing/scoring. Times are milliseconds from the song's first sample. */
final class RhythmEngine {
    enum Difficulty {
        EASY(320,80,145,3), NORMAL(240,55,120,2), HARD(140,35,75,1);
        final int window,perfect,good,vis;
        Difficulty(int window,int perfect,int good,int vis){this.window=window;this.perfect=perfect;this.good=good;this.vis=vis;}
        static Difficulty parse(String value){return valueOf(value.toUpperCase(java.util.Locale.ROOT));}
    }
    record Note(long ms,int lane,int slot,boolean high) {
        Note(long ms,int lane){this(ms,lane,lane,false);}
        Note{if(ms<0||ms>600_000L||lane<0||lane>8||slot<0||slot>8)throw new IllegalArgumentException("Invalid note");}
    }
    record Chart(String id,String title,int bpm,long durationMs,Difficulty difficulty,List<Note> notes) {
        Chart {
            if(id==null||!id.matches("[a-z0-9_-]{1,40}")||title==null||title.isBlank()||title.length()>80||bpm<30||bpm>300||durationMs<1000||durationMs>600_000L||difficulty==null||notes==null||notes.isEmpty()||notes.size()>5000)throw new IllegalArgumentException("Invalid chart");
            notes=List.copyOf(notes);
            long[] lastByLane=new long[9];java.util.Arrays.fill(lastByLane,-1000L);long last=-1;
            for(Note n:notes){if(n==null||n.ms()<last||n.ms()>durationMs||n.ms()-lastByLane[n.lane()]<35)throw new IllegalArgumentException("Out of order/duplicate note");last=n.ms();lastByLane[n.lane()]=n.ms();}
        }
    }
    enum Hit {
        PERFECT(1000,100,"PERFECT"), GOOD(700,70,"GREAT"), OK(400,40,"OK"), MISS(0,0,"MISS"), WRONG(0,0,"WRONG");
        final int value,weight; final String label;
        Hit(int value,int weight,String label){this.value=value;this.weight=weight;this.label=label;}
    }
    record Visible(long ms,int lane,int slot,boolean high){}
    private final Chart chart;
    private final int window, perfectWindow, goodWindow, lateWindow;
    private final byte[] state;
    private int cursor,score,combo,best,judged,hit,miss,wrong,perfect,weight;
    private long now=-1,feedbackAt=-10_000;
    private int feedbackLane=-1;
    private Hit feedback;
    private final Hit[] laneFeedback=new Hit[9];
    private final long[] laneFeedbackAt=new long[9];
    private Note lastHitNote;
    RhythmEngine(Chart chart){this(chart,chart.difficulty().window,chart.difficulty().perfect,chart.difficulty().good);}
    RhythmEngine(Chart chart,int window,int perfectWindow,int goodWindow){this(chart,window,perfectWindow,goodWindow,window);}
    /** Asymmetric judgement: a ride may close its gate at the hit line without changing early tolerance. */
    RhythmEngine(Chart chart,int window,int perfectWindow,int goodWindow,int lateWindow){this.chart=chart;this.window=window;this.perfectWindow=perfectWindow;this.goodWindow=goodWindow;this.lateWindow=Math.max(0,Math.min(window,lateWindow));state=new byte[chart.notes().size()];}
    int window(){return window;}
    int lateWindow(){return lateWindow;}
    int perfectWindow(){return perfectWindow;}
    Chart chart(){return chart;}
    void tick(long ms){
        now=Math.max(now,ms);
        while(cursor<state.length){
            Note n=chart.notes().get(cursor);
            if(state[cursor]!=0){cursor++;continue;}
            if(now-n.ms()<=lateWindow)break;
            state[cursor++]=2;award(Hit.MISS,n.lane(),now);
        }
    }
    Hit press(int lane,long ms){
        lastHitNote=null;
        if(lane<0||lane>8||ms<0||ms>chart.durationMs()+lateWindow||finished()){return null;}
        tick(ms);
        int pick=-1;long distance=Long.MAX_VALUE;
        for(int i=cursor;i<state.length;i++){
            Note n=chart.notes().get(i);
            long d=n.ms()-now;
            if(d>window)break;
            if(state[i]==0&&n.lane()==lane&&d>=-lateWindow&&Math.abs(d)<distance){pick=i;distance=Math.abs(d);}
        }
        if(pick<0){award(Hit.WRONG,lane,now);return Hit.WRONG;}
        Hit h=distance<=perfectWindow?Hit.PERFECT:distance<=goodWindow?Hit.GOOD:Hit.OK;
        state[pick]=1;lastHitNote=chart.notes().get(pick);award(h,lane,now);return h;
    }
    /** Score the exact visible note identified by virtual world-space aim (not another note in its lane). */
    Hit pressNote(int lane,long noteMs,long ms){
        lastHitNote=null;
        if(lane<0||lane>1||ms<0||ms>chart.durationMs()+lateWindow||finished())return null;
        tick(ms);
        for(int i=cursor;i<state.length;i++){
            Note n=chart.notes().get(i);long d=n.ms()-now;
            if(d>window)break;
            if(state[i]!=0||n.lane()!=lane||n.ms()!=noteMs||d< -lateWindow)continue;
            long distance=Math.abs(d);
            Hit result=distance<=perfectWindow?Hit.PERFECT:distance<=goodWindow?Hit.GOOD:Hit.OK;
            state[i]=1;lastHitNote=n;award(result,lane,now);return result;
        }
        award(Hit.WRONG,lane,now);return Hit.WRONG;
    }
    private void award(Hit result,int lane,long ms){
        feedback=result;feedbackLane=lane;feedbackAt=ms;laneFeedback[lane]=result;laneFeedbackAt[lane]=ms;
        if(result==Hit.WRONG)wrong++;
        else judged++;
        if(result.value>0){hit++;if(result==Hit.PERFECT)perfect++;combo++;best=Math.max(best,combo);score+=result.value+Math.min(100,combo*5);weight+=result.weight;}
        else {combo=0;if(result==Hit.MISS)miss++;}
    }
    List<Visible> visible(long ms,long ahead){
        ArrayList<Visible> notes=new ArrayList<>();
        for(int i=cursor;i<state.length;i++){Note n=chart.notes().get(i);if(n.ms()>ms+ahead)break;if(state[i]==0&&n.ms()>=ms-lateWindow)notes.add(new Visible(n.ms(),n.lane(),n.slot(),n.high()));}
        return notes;
    }
    boolean finished(){return now>=chart.durationMs()+lateWindow&&judged>=state.length;}
    int score(){return score;} int combo(){return combo;} int bestCombo(){return best;} int hits(){return hit;} int misses(){return miss;} int wrong(){return wrong;} int perfect(){return perfect;}
    double accuracy(){return judged+wrong==0?100.0:((double)weight)/(judged+wrong);}
    Note lastHitNote(){return lastHitNote;}
    Hit feedback(int lane){return laneFeedback[lane];} long feedbackAt(int lane){return laneFeedbackAt[lane];}
    Hit feedback(){return feedback;} int feedbackLane(){return feedbackLane;} long feedbackAt(){return feedbackAt;}
}
