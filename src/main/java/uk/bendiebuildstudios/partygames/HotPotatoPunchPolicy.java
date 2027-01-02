package uk.bendiebuildstudios.partygames;
/** Practice-only interpretation of observed server swing animations. */
final class HotPotatoPunchPolicy {
    static final double REACH=4.5,AIM_PADDING=.25;
    static final int RETRY_TICKS=2;
    private HotPotatoPunchPolicy(){}
    static boolean externalObservation(boolean running,boolean authority,String holder){
        return running&&authority&&holder!=null&&holder.startsWith("server:");
    }
}
