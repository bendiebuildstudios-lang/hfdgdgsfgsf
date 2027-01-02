package uk.bendiebuildstudios.partygames;

/** Pure repeating visual choreography for the moving science-fair float. */
final class ParadeTechMotion {
    private ParadeTechMotion(){}
    record Light(double progress,double opacity,boolean returning){}
    static int cycles(double length,double speed){
        if(!Double.isFinite(length)||!Double.isFinite(speed))return 1;
        return (int)Math.max(1,Math.min(12,Math.floor(length/Math.max(.1,speed)/24)));
    }
    static double phase(double progress,double length,double speed){
        if(!Double.isFinite(progress)||progress<=0||progress>=1)return 0;
        double raw=progress*cycles(length,speed);
        return raw-Math.floor(raw);
    }
    private static double ease(double x){double q=Math.max(0,Math.min(1,x));return q*q*(3-2*q);}
    private static double ramp(double q,double a,double b){return ease((q-a)/(b-a));}
    static double approach(double q){return ramp(q,.035,.12)*(1-ramp(q,.25,.34));}
    static double press(double q){return ramp(q,.12,.19)*(1-ramp(q,.23,.30));}
    static double jostle(double q){return ramp(q,.015,.055)*(1-ramp(q,.15,.20));}
    static Light light(int index,int count,double q){
        if(index<0||index>=count||count<=0||!Double.isFinite(q))return null;
        double order=index/(double)Math.max(1,count-1);
        double start=.18+.19*order,returnStart=.72+.14*(1-order);
        if(q<=start||q>=returnStart+.12)return null;
        boolean returning=q>=returnStart;
        double progress=returning?1-ramp(q,returnStart,returnStart+.12):ramp(q,start,start+.16);
        return new Light(progress,ease(progress/.085),returning);
    }
}
