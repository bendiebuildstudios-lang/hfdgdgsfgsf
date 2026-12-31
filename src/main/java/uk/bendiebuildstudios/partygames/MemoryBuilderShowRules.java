package uk.bendiebuildstudios.partygames;

/** Deterministic presentation clock shared by host and every viewer. */
public final class MemoryBuilderShowRules {
    public static final int LEAD=16, BEAM=24, SLOT=56, TAIL=18, FINALE=160, IMPACT=58;
    private MemoryBuilderShowRules(){}
    public static int resultTicks(int eliminated){return Math.max(100,LEAD+Math.max(0,Math.min(16,eliminated))*SLOT+TAIL);}
    public static int effectAge(int remaining,int eliminated,int index){return resultTicks(eliminated)-Math.max(0,remaining)-LEAD-index*SLOT;}
    public static boolean destroyed(int age){return age>=BEAM;}
    public static boolean showing(int age){return age>=0&&age<SLOT;}
    public static boolean finished(int age){return age>=SLOT;}
    public static double clamp(double n){return Math.max(0,Math.min(1,n));}
    public static double smooth(double n){double t=clamp(n);return t*t*(3-2*t);}
    public static double tackleProgress(int age){return smooth((age-12)/(double)(IMPACT-12));}
    public static double recoilProgress(int age){return clamp((age-IMPACT)/35d);}
}
