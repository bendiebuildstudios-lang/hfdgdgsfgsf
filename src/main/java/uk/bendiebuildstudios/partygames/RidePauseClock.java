package uk.bendiebuildstudios.partygames;

/** Local monotonic pause lease. Negative countdown time is preserved just like chart time. */
final class RidePauseClock {
    private boolean paused;
    private long at;
    boolean paused(){return paused;}
    boolean pause(long now){if(paused)return false;at=now;paused=true;return true;}
    long now(long realNow){return paused?at:realNow;}
    long resume(long now){if(!paused)return 0;long delta=Math.max(0,now-at);reset();return delta;}
    void reset(){paused=false;at=0;}
}
