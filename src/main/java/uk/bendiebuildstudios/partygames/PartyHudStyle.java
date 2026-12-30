package uk.bendiebuildstudios.partygames;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Compact translucent panels with pixel-cut corners. */
final class PartyHudStyle {
    static final int INK=0xe7111d2d, LINE=0xff344d63, TEXT=0xfff3f7ff, MUTED=0xffb4c7dd,
        MINT=0xff66e4ce, GOLD=0xffffd66e;
    static void panel(GuiGraphicsExtractor g,int x,int y,int w,int h,int accent){
        if(w<5||h<5)return;
        g.fill(x+2,y+3,x+w+2,y+h+2,0x44050a15);
        g.fill(x+2,y,x+w-2,y+1,LINE);
        g.fill(x+2,y+h-1,x+w-2,y+h,LINE);
        g.fill(x,y+2,x+1,y+h-2,LINE);
        g.fill(x+w-1,y+2,x+w,y+h-2,LINE);
        g.fill(x+1,y+1,x+w-1,y+h-1,INK);
        g.fill(x+3,y+1,x+w-3,y+3,accent);
    }
    static void button(GuiGraphicsExtractor g,int x,int y,int w,int h,int accent){
        if(w<4||h<4)return;
        g.fill(x+2,y,x+w-2,y+h,accent);
        g.fill(x,y+2,x+w,y+h-2,accent);
        g.fill(x+2,y+h-3,x+w-2,y+h-1,0x33152238);
    }
}
