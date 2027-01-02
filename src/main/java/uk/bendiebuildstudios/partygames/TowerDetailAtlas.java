package uk.bendiebuildstudios.partygames;
/** Padded four-sample tile addresses. One physical quad uses the interior two-by-two pixels. */
final class TowerDetailAtlas {
    static final int WIDTH=1024,HEIGHT=768,CELL=4,COLUMNS=WIDTH/CELL,CAPACITY=COLUMNS*(HEIGHT/CELL);
    private TowerDetailAtlas(){}
    static int tileX(int i){return (i%COLUMNS)*CELL;}
    static int tileY(int i){return (i/COLUMNS)*CELL;}
    static float u0(int i){return (tileX(i)+1f)/WIDTH;}static float u1(int i){return (tileX(i)+3f)/WIDTH;}
    static float v0(int i){return (tileY(i)+1f)/HEIGHT;}static float v1(int i){return (tileY(i)+3f)/HEIGHT;}
    static int clampPixel(double x,double y,int w,int h){int c=Math.max(0,Math.min(w-1,(int)Math.floor(x))),r=Math.max(0,Math.min(h-1,(int)Math.floor(y)));return r*w+c;}
    /** Keep the calibrated centre and footprint even when a quadrant crosses UV bounds. */
    static int reanchor(int base,int center,int sample,int w,int h){
        if(center<0||sample<0)return base;
        return clampPixel(base%w+sample%w-center%w,base/w+sample/w-center/w,w,h);
    }
}
