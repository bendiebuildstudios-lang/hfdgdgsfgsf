package uk.bendiebuildstudios.partygames;

/** Pure pixel geometry. The opposite corner stays put when a grip is dragged. */
final class PopoutGeometry {
    static final int GRIP=12;
    enum Corner{NW,SE}
    record Area(int left,int top,int right,int bottom){
        int width(){return Math.max(1,right-left);}
        int height(){return Math.max(1,bottom-top);}
    }
    record Rect(int x,int y,int w,int h){
        int right(){return x+w;}
        int bottom(){return y+h;}
    }
    record Resize(Rect start,Corner corner,double mouseX,double mouseY){}
    record Scaled(Rect rect,float scale){}
    private PopoutGeometry(){}
    private static int clamp(int n,int lo,int hi){return Math.max(lo,Math.min(Math.max(lo,hi),n));}
    static double fraction(int pos,int min,int max){return max<=min?0:Math.max(0,Math.min(1,(pos-min)/(double)(max-min)));}
    private static int fit(int requested,int minimum,int maximum){
        return clamp(requested,Math.min(minimum,Math.max(1,maximum)),Math.max(1,maximum));
    }
    static Rect anchored(Area a,int wantedW,int wantedH,int minW,int minH,double ax,double ay){
        int w=fit(wantedW,minW,a.width()),h=fit(wantedH,minH,a.height());
        return new Rect(a.left+(int)Math.round(Math.max(0,Math.min(1,ax))*(a.width()-w)),
                a.top+(int)Math.round(Math.max(0,Math.min(1,ay))*(a.height()-h)),w,h);
    }
    static Rect move(Area a,Rect r,double dx,double dy){
        return new Rect(clamp((int)Math.round(r.x+dx),a.left,a.right-r.w),
                clamp((int)Math.round(r.y+dy),a.top,a.bottom-r.h),r.w,r.h);
    }
    static Corner corner(Rect r,double x,double y){
        int grip=Math.min(GRIP,Math.min(r.w,r.h));
        if(x>=r.x&&x<r.x+grip&&y>=r.y&&y<r.y+grip)return Corner.NW;
        if(x>=r.right()-grip&&x<r.right()&&y>=r.bottom()-grip&&y<r.bottom())return Corner.SE;
        return null;
    }
    private static int availableW(Area a,Resize r){return r.corner==Corner.NW?clamp(r.start.right(),a.left+1,a.right)-a.left:a.right-clamp(r.start.x,a.left,a.right-1);}
    private static int availableH(Area a,Resize r){return r.corner==Corner.NW?clamp(r.start.bottom(),a.top+1,a.bottom)-a.top:a.bottom-clamp(r.start.y,a.top,a.bottom-1);}
    private static double deltaX(Resize r,double x){return (x-r.mouseX)*(r.corner==Corner.NW?-1:1);}
    private static double deltaY(Resize r,double y){return (y-r.mouseY)*(r.corner==Corner.NW?-1:1);}
    private static Rect pivot(Area a,Resize r,int w,int h){
        int x=r.corner==Corner.NW?r.start.right()-w:r.start.x;
        int y=r.corner==Corner.NW?r.start.bottom()-h:r.start.y;
        return new Rect(clamp(x,a.left,a.right-w),clamp(y,a.top,a.bottom-h),w,h);
    }
    static Rect resize(Area a,Resize r,double x,double y,int minW,int minH){
        return pivot(a,r,fit((int)Math.round(r.start.w+deltaX(r,x)),minW,availableW(a,r)),
                fit((int)Math.round(r.start.h+deltaY(r,y)),minH,availableH(a,r)));
    }
    static int maxCell(Area a,int padW,int padH,int cells){
        return Math.max(1,Math.min((a.width()-padW)/cells,(a.height()-padH)/cells));
    }
    static Rect square(Area a,Resize r,double x,double y,int padW,int padH,int cells,int minCell){
        double dx=deltaX(r,x),dy=deltaY(r,y),d=Math.abs(dx)>=Math.abs(dy)?dx:dy;
        int max=Math.max(1,Math.min((availableW(a,r)-padW)/cells,(availableH(a,r)-padH)/cells));
        int cell=fit((int)Math.round((r.start.w-padW+d)/cells),minCell,max);
        return pivot(a,r,cell*cells+padW,cell*cells+padH);
    }
    static Scaled aspect(Area a,Resize r,double x,double y,int baseW,int baseH,float min,float max){
        double dx=deltaX(r,x)/baseW,dy=deltaY(r,y)/baseH,d=Math.abs(dx)>=Math.abs(dy)?dx:dy;
        double initial=Math.min(r.start.w/(double)baseW,r.start.h/(double)baseH);
        double fit=Math.min(max,Math.min(availableW(a,r)/(double)baseW,availableH(a,r)/(double)baseH));
        float scale=(float)Math.max(Math.min(min,fit),Math.min(fit,initial+d));
        int w=Math.max(1,Math.min(availableW(a,r),Math.round(baseW*scale)));
        int h=Math.max(1,Math.min(availableH(a,r),Math.round(baseH*scale)));
        return new Scaled(pivot(a,r,w,h),scale);
    }
}
