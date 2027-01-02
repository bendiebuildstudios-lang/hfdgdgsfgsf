package uk.bendiebuildstudios.partygames;

/** 2D held-item motion only. The normal 3D hand animation is deliberately untouched. */
final class RideHudSwing {
    private RideHudSwing(){}
    static float amount(float progress){
        float p=Math.max(0,Math.min(1,progress));
        // Quick downward slash, followed by a relaxed upward recovery.
        float a=p<=.22f?p/.22f:(1-p)/.78f;
        return a*a*(3-2*a);
    }
    static float pivotY(int height,int size,float amount){return height-size*.65f+amount*size*.40f;}
    static float angle(int side,float amount){return (side==0?-1:1)*(.22f-1.52f*amount);}
    /** Screen Y of the visible blade tip, for geometry/regression tests. */
    static double tipY(int height,int size,int side,float progress){
        float a=amount(progress);return pivotY(height,size,a)-Math.cos(angle(side,a))*size;
    }
}
