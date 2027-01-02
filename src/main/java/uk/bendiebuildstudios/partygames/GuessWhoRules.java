package uk.bendiebuildstudios.partygames;

/** Authoritative two-player rules; slot indexes never leave the 24 candidate range. */
final class GuessWhoRules {
    static final int COUNT=24, MASK=(1<<COUNT)-1;
    private final int[] secret={-1,-1},eliminated={0,0};
    private int turn=0,winner=-1,epoch=1;
    private boolean ended;
    int secret(int p){return secret[p];}
    int eliminated(int p){return eliminated[p];}
    int turn(){return turn;} int epoch(){return epoch;} int winner(){return winner;}
    boolean setup(){return !ended&&(secret[0]<0||secret[1]<0);}
    boolean active(){return !ended&&!setup();}
    boolean finished(){return ended;}
    private static boolean slot(int n){return n>=0&&n<COUNT;}
    boolean choose(int p,int n){if(!setup()||p<0||p>1||secret[p]>=0||!slot(n))return false;secret[p]=n;return true;}
    boolean toggle(int p,int n,int expected){if(!active()||p!=turn||expected!=epoch||!slot(n))return false;eliminated[p]^=1<<n;return true;}
    boolean end(int p,int expected){if(!active()||p!=turn||expected!=epoch)return false;turn=1-turn;epoch++;return true;}
    boolean guess(int p,int n,int expected){if(!active()||p!=turn||expected!=epoch||!slot(n))return false;winner=secret[1-p]==n?p:1-p;ended=true;epoch++;return true;}
}
