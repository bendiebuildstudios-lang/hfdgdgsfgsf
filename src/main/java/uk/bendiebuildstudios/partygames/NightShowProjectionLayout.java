package uk.bendiebuildstudios.partygames;

/** Pure rectangular projected-image mapping in facade sample coordinates, independent of real world state. */
final class NightShowProjectionLayout {
    record Tile(double u,double v,double halfW,double halfH,int pixel){}
    private NightShowProjectionLayout(){}
    static int stride(int width,int height,int cap){
        int step=1;while(((width+step-1)/step)*((height+step-1)/step)>cap)step++;return step;
    }
    static Tile tile(int width,int height,int u,int v,int stride,int sourceWidth,int sourceHeight,double scale,double shiftX,double shiftY){
        double imageW=width*scale,imageH=height*scale;
        double imageU=(width-imageW)*.5+shiftX,imageV=(height-imageH)*.5+shiftY;
        double left=Math.max(u,imageU),right=Math.min(Math.min(width,u+stride),imageU+imageW);
        double bottom=Math.max(v,imageV),top=Math.min(Math.min(height,v+stride),imageV+imageH);
        if(right-left<.001||top-bottom<.001)return null;
        double midU=(left+right)*.5,midV=(bottom+top)*.5;
        int col=Math.max(0,Math.min(sourceWidth-1,(int)((midU-imageU)/imageW*sourceWidth)));
        int row=Math.max(0,Math.min(sourceHeight-1,(int)((1-(midV-imageV)/imageH)*sourceHeight)));
        return new Tile(midU,midV,(right-left)*.5,(top-bottom)*.5,row*sourceWidth+col);
    }
}
