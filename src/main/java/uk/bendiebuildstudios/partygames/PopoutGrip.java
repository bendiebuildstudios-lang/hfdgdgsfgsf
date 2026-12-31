package uk.bendiebuildstudios.partygames;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Visible, high-contrast diagonal grips; identical corner hit zones for all popouts. */
final class PopoutGrip {
    private PopoutGrip(){}
    static void draw(GuiGraphicsExtractor g,PopoutGeometry.Rect r){
        int n=Math.min(PopoutGeometry.GRIP,Math.min(r.w(),r.h()));
        if(n<5)return;
        drawCorner(g,r.x(),r.y(),n,true);
        drawCorner(g,r.right()-n,r.bottom()-n,n,false);
    }
    private static void drawCorner(GuiGraphicsExtractor g,int x,int y,int n,boolean nw){
        g.fill(x,y,x+n,y+n,0xe61c2a40);
        int colour=0xffffd66b;
        // NW and SE have reflected diagonal strokes, legible against every board color.
        for(int line=3;line<n-1;line+=3)for(int i=0;i<=line;i++){
            int px=nw?x+i:x+n-1-i,py=nw?y+line-i:y+n-1-(line-i);
            g.fill(px,py,px+1,py+1,colour);
        }
    }
}
