package uk.bendiebuildstudios.partygames;

/** Server instrument uses only the first seven hotbar slots: left low, right high. Legacy slots 8/9 are high G/A remapped to slots 1/2. */
final class RhythmInstrumentClicks {
    private RhythmInstrumentClicks(){}
    static int instrumentSlot(int slot){return slot==7?0:slot==8?1:slot;}
    static boolean rightClick(int slot,boolean high){return slot==7||slot==8||high;}
    static int octave(int slot,boolean high){return slot>=0&&slot<7&&high?12:0;}
}
