package uk.bendiebuildstudios.partygames;

/** Nemo is an existing complete, non-looping 146s supplied recording. Start it
 * only when actually audible; do not spend the one-shot on a silent queue. */
final class ParadeNemoCuePolicy {
    static final double START_RANGE=32,MIN_GAIN=.12;
    static final long CONFIRM_MS=750,GRACE_MS=2400,RETRY_MS=600;
    enum Pending { WAIT, CONFIRMED, RETRY, FINISHED }
    static boolean eligible(double distance,float mixedGain){
        return Double.isFinite(distance)&&distance>=0&&distance<=START_RANGE&&mixedGain>=MIN_GAIN;
    }
    static Pending pending(boolean spent,boolean active,long age){
        if(spent)return active?Pending.WAIT:Pending.FINISHED;
        if(active)return age>=CONFIRM_MS?Pending.CONFIRMED:Pending.WAIT;
        return age>=GRACE_MS?Pending.RETRY:Pending.WAIT;
    }
    private ParadeNemoCuePolicy(){}
}
