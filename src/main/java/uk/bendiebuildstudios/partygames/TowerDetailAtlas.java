package uk.bendiebuildstudios.partygames;
/** Four-by-four source samples in one unchanged calibrated world quad, with two-texel edge gutters. */
final class TowerDetailAtlas {
    static final int WIDTH=2048,HEIGHT=1536,CELL=8,INNER=4,GUTTER=2,COLUMNS=WIDTH/CELL,CAPACITY=COLUMNS*(HEIGHT/CELL);
    private TowerDetailAtlas(){}
    static int tileX(int i){return (i%COLUMNS)*CELL;}
    static int tileY(int i){return (i/COLUMNS)*CELL;}
    static float u0(int i){return (tileX(i)+GUTTER)/(float)WIDTH;}static float u1(int i){return (tileX(i)+GUTTER+INNER)/(float)WIDTH;}
    static float v0(int i){return (tileY(i)+GUTTER)/(float)HEIGHT;}static float v1(int i){return (tileY(i)+GUTTER+INNER)/(float)HEIGHT;}
    /** Interior spans a full tile. Four starts/ends tile at equal quarter-width intervals. */
    static double offset(int i,int samples){return 2.0*(i+.5)/samples-1.0;}
    // Pixel ranges include edge gutters; inclusive start, exclusive end.
    static int start(int i,int samples){return i==0?0:GUTTER+i*INNER/samples;}
    static int end(int i,int samples){return i==samples-1?CELL:GUTTER+(i+1)*INNER/samples;}
    static int clampPixel(double x,double y,int w,int h){int c=Math.max(0,Math.min(w-1,(int)Math.floor(x))),r=Math.max(0,Math.min(h-1,(int)Math.floor(y)));return r*w+c;}
    /** Keep the calibrated centre and footprint even when a subcell crosses UV bounds. */
    static int reanchor(int base,int center,int sample,int w,int h){
        if(center<0||sample<0)return base;
        return clampPixel(base%w+sample%w-center%w,base/w+sample/w-center/w,w,h);
    }
}
