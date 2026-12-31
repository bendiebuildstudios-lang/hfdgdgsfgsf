package uk.bendiebuildstudios.partygames;

/** Deterministic moving-stage choreography, synchronized by route progress. */
final class ParadeRalphMotion {
    static final int FLOORS=3;
    static final double ROOF_Y=7.5;
    private ParadeRalphMotion(){}
    static double unit(double x){return Math.max(0,Math.min(1,x));}
    static double ease(double x){x=unit(x);return x*x*(3-2*x);}
    static double climb(double progress,double start,double end){return ease((progress-start)/(end-start));}
    static double phase(double routeProgress,double routeLength,double speed){
        if(routeProgress<=0)return 0;if(routeProgress>=1)return 1;
        int cycles=(int)Math.max(1,Math.min(12,Math.floor(routeLength/Math.max(.1,speed)/24)));
        double raw=routeProgress*cycles;return raw-Math.floor(raw);
    }
    private static double jumpY(double p,double start,double end){
        double q=unit((p-start)/(end-start));
        if(q<.30)return ROOF_Y+.85*Math.sin(Math.PI*q/.30);
        return ROOF_Y-(ROOF_Y-1.15)*ease((q-.30)/.70);
    }
    private static double actorY(double p,double upStart,double upEnd,double downStart,double downEnd){
        return p<downStart?1.15+(ROOF_Y-1.15)*climb(p,upStart,upEnd):jumpY(p,downStart,downEnd);
    }
    static double hulkY(double p){return actorY(p,.02,.44,.75,.85);}
    static double ralphY(double p){return actorY(p,.11,.52,.81,.91);}
    static double felixY(double p){return actorY(p,.22,.80,.88,.99);}
    private static double actorZ(double p,double front,double roofStart,double roofEnd,double jumpStart,double jumpEnd){
        if(p<jumpStart)return front*(1-climb(p,roofStart,roofEnd));
        return front*climb(p,jumpStart,jumpStart+(jumpEnd-jumpStart)*.30);
    }
    static double hulkZ(double p){return actorZ(p,2.52,.42,.48,.75,.85);}
    static double ralphZ(double p){return actorZ(p,2.52,.50,.56,.81,.91);}
    static double felixZ(double p){return actorZ(p,2.68,.78,.83,.88,.99);}
    static double brickBreak(int floor){return .13+floor*.12;}
    static double windowBreak(int floor){return .23+floor*.12;}
    static double brickRepair(int floor){return .40+floor*.14;}
    static double windowRepair(int floor){return .45+floor*.14;}
    static boolean brickMissing(double p,int f){return p>=brickBreak(f)&&p<brickRepair(f);}
    static boolean windowMissing(double p,int f){return p>=windowBreak(f)&&p<windowRepair(f);}
    static double debris(double p,double start){return (p-start)/.065;}
    static boolean repairFlash(double p,int f){return p>=brickRepair(f)&&p<brickRepair(f)+.045||p>=windowRepair(f)&&p<windowRepair(f)+.045;}
    static double roofEffect(double p){return ease((p-.56)/.12)*(1-ease((p-.71)/.10));}
}
