package uk.bendiebuildstudios.partygames;

/** Input-only state machine for a virtual one-arrow Murder Mystery bow. */
final class MysteryBowDraw {
    private boolean drawing,blocked;
    private int ticks;
    boolean drawing(){return drawing;}
    int ticks(){return ticks;}
    void press(boolean eligible){
        if(eligible&&!blocked&&!drawing){drawing=true;ticks=0;}
    }
    boolean cancel(){
        if(!drawing)return false;
        drawing=false;ticks=0;blocked=true;
        return true;
    }
    boolean tick(boolean useDown,boolean eligible){
        if(!eligible){drawing=false;ticks=0;blocked=useDown;return false;}
        if(blocked){if(!useDown)blocked=false;return false;}
        if(!drawing)return false;
        if(useDown){ticks=Math.min(20,ticks+1);return false;}
        boolean fire=ticks>=3;
        drawing=false;ticks=0;return fire;
    }
    void reset(){drawing=blocked=false;ticks=0;}
}
