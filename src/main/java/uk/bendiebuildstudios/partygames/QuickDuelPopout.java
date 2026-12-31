package uk.bendiebuildstudios.partygames;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;

/** Compact view of QuickDuelState. Open chat for a cursor, close chat to walk. */
public final class QuickDuelPopout {
    private static boolean enabled,hidden,dragging;
    private static Object world;
    private static double anchorX=0,anchorY=1; // leave Bingo's customary lower-right card unobstructed
    private static final int MARGIN=8,HEADER=42,FOOTER=22;
    private record Bounds(int x,int y,int w,int h,QuickDuelUi.Board board){
        int right(){return x+w;}int bottom(){return y+h;}
    }
    private QuickDuelPopout(){}
    public static boolean enabled(){return enabled&&QuickDuelState.hasMatch();}
    public static void open(){
        if(!QuickDuelState.hasMatch())return;
        var mc=Minecraft.getInstance();world=mc.level;enabled=true;hidden=false;dragging=false;mc.gui.setScreen(null);
    }
    public static void disableForFull(){enabled=false;hidden=false;dragging=false;}
    public static void toggleVisibility(){if(enabled()){hidden=!hidden;dragging=false;}}
    public static void tick(Minecraft mc){
        if(mc.level==null||world!=mc.level||!QuickDuelState.hasMatch()){disableForFull();world=mc.level;}
        if(!(mc.gui.screen() instanceof ChatScreen))dragging=false;
    }
    private static Bounds bounds(int sw,int sh){
        int w=Math.max(80,Math.min(184,sw-2*MARGIN)),h=Math.max(25,Math.min(151,sh-HEADER-FOOTER-45));
        int minX=MARGIN,maxX=Math.max(minX,sw-w-MARGIN),minY=HEADER+6,maxY=Math.max(minY,sh-h-FOOTER-23);
        int x=minX+(int)Math.round((maxX-minX)*anchorX),y=minY+(int)Math.round((maxY-minY)*anchorY);
        return new Bounds(x,y,w,h,QuickDuelUi.layout(QuickDuelState.game(),x+3,y+3,w-6,h-6));
    }
    private static int chipX(int w){return 8;}
    private static int chipY(int h){return Math.max(2,h-51);}
    public static void render(GuiGraphicsExtractor g){
        if(!enabled())return;
        var screen=Minecraft.getInstance().gui.screen();if(screen!=null&&!(screen instanceof ChatScreen))return;
        if(hidden){QuickDuelUi.stone(g,"+ DUEL (F8)",chipX(g.guiWidth()),chipY(g.guiHeight()),116,17,false,false);return;}
        var b=bounds(g.guiWidth(),g.guiHeight());int x=b.x(),y=b.y(),w=b.w(),h=b.h();
        g.fill(x-3,y-HEADER,b.right()+3,b.bottom()+FOOTER,0xee131923);
        g.fill(x-3,y-HEADER,b.right()+3,y-HEADER+2,QuickDuelUi.GOLD);
        QuickDuelUi.label(g,QuickDuelUi.title(QuickDuelState.game()),x,y-HEADER+5,w-52,QuickDuelUi.GOLD);
        QuickDuelUi.stone(g,"FULL",b.right()-47,y-HEADER+4,29,13,false,false);
        QuickDuelUi.stone(g,"−",b.right()-16,y-HEADER+4,16,13,false,false);
        QuickDuelUi.label(g,QuickDuelUi.scores(),x,y-24,w,QuickDuelUi.WHITE);
        QuickDuelUi.label(g,QuickDuelState.status(),x,y-12,w,0xfff5d76b);
        QuickDuelUi.draw(g,b.board(),-1,-1);
        int rw=Math.min(82,w/2);
        QuickDuelUi.stone(g,QuickDuelState.multiplayer()?(QuickDuelState.localRestartVoted()?"VOTED ":"REMATCH ")+QuickDuelState.restartVotes()+"/2":"RESTART",x,b.bottom()+3,rw,15,QuickDuelState.localRestartVoted(),false);
        QuickDuelUi.label(g,screen instanceof ChatScreen?"CLICK TO PLAY":"T TO PLAY · F8",x+rw+1,b.bottom()+6,w-rw-1,0xffe5d5a0);
    }
    public static boolean click(Screen screen,MouseButtonEvent e){
        if(!enabled()||!(screen instanceof ChatScreen))return false;
        double px=e.x(),py=e.y();
        if(hidden){if(!QuickDuelUi.hit(px,py,chipX(screen.width),chipY(screen.height),116,17))return false;if(e.button()==0)hidden=false;return true;}
        var b=bounds(screen.width,screen.height);
        if(!QuickDuelUi.hit(px,py,b.x()-3,b.y()-HEADER,b.w()+6,b.h()+HEADER+FOOTER))return false;
        if(e.button()!=0)return true;
        if(QuickDuelUi.hit(px,py,b.right()-16,b.y()-HEADER+4,16,13)){hidden=true;dragging=false;return true;}
        if(QuickDuelUi.hit(px,py,b.right()-47,b.y()-HEADER+4,29,13)){QuickDuelScreen.open();return true;}
        if(py<b.y()-25){dragging=true;return true;}
        if(QuickDuelUi.hit(px,py,b.x(),b.bottom()+3,Math.min(82,b.w()/2),15)){QuickDuelState.restart();return true;}
        QuickDuelUi.play(b.board(),px,py);return true;
    }
    public static boolean drag(Screen screen,MouseButtonEvent event,double dx,double dy){
        if(!enabled()||!dragging||hidden||event.button()!=0||!(screen instanceof ChatScreen))return false;
        var b=bounds(screen.width,screen.height);
        int minX=MARGIN,maxX=Math.max(minX,screen.width-b.w()-MARGIN),minY=HEADER+6,maxY=Math.max(minY,screen.height-b.h()-FOOTER-23);
        if(maxX>minX)anchorX=Math.max(0,Math.min(1,(b.x()+dx-minX)/(maxX-minX)));
        if(maxY>minY)anchorY=Math.max(0,Math.min(1,(b.y()+dy-minY)/(maxY-minY)));
        return true;
    }
    public static boolean release(Screen screen,MouseButtonEvent event){if(!dragging||event.button()!=0)return false;dragging=false;return true;}
}
