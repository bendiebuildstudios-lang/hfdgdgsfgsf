package uk.bendiebuildstudios.partygames;

/** One preview per stable browse focus. No repeats merely because the short excerpt ended. */
final class RideBrowsePreviewGate {
    static final long DELAY_NANOS=300_000_000L;
    private String id="";
    private long since;
    private boolean requested;
    boolean focus(String next,long now,boolean immediate){
        if(next==null)next="";
        if(id.equals(next)){if(immediate&&!requested)since=now-DELAY_NANOS;return false;}
        id=next;since=immediate?now-DELAY_NANOS:now;requested=false;return true;
    }
    String target(){return id;}
    boolean ready(long now){return !id.isBlank()&&!requested&&now-since>=DELAY_NANOS;}
    void requested(){requested=true;}
    void clear(){id="";requested=false;since=0;}
}
