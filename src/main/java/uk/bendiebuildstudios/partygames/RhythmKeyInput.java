package uk.bendiebuildstudios.partygames;

/** Four lane keyboard edge input, independent of Minecraft/GLFW for unit tests.
 * GLFW printable keycodes equal the uppercase ASCII codes; K is the fourth lane,
 * with L as an optional fallback for keyboards that fail to register K.
 */
final class RhythmKeyInput {
    static final int PRESS=1;
    static int lane(int key){
        return switch(key){case 'D'->0;case 'F'->1;case 'J'->2;case 'K','L'->3;default->-1;};
    }
    private boolean callbacks;
    private int polledMask;
    void reset(int mask){callbacks=false;polledMask=mask&15;}
    int event(int key,int action){
        int lane=lane(key);if(lane<0)return -1;
        boolean firstWasPolled=!callbacks&&(polledMask&(1<<lane))!=0;
        callbacks=true;
        return action==PRESS&&!firstWasPolled?lane:-1;
    }
    int poll(int mask){
        mask&=15;int pressed=mask&~polledMask;polledMask=mask;
        return callbacks?0:pressed;
    }
}
