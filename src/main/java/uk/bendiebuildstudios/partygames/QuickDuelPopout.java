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
    private static double anchorX=1,anchorY=1; // keep chat unobstructed by default
    private static int preferredW=184,preferredH=151;
    private static PopoutGeometry.Resize resize;
    private static double resizeDx,resizeDy;
    private static final int MARGIN=8,HEADER=56,FOOTER=24;
    private record Bounds(int x,int y,int w,int h,int header,int footer,QuickDuelUi.Board board){
        int right(){return x+w;}int bottom(){return y+h;}
        PopoutGeometry.Rect panel(){return new PopoutGeometry.Rect(x-3,y-header,w+6,h+header+footer);}
    }
    private QuickDuelPopout(){}
    public static boolean enabled(){return enabled&&QuickDuelState.hasMatch();}
    static boolean usesRpsPresentation(){int s=QuickDuelState.localSide();return enabled()&&!hidden&&QuickDuelState.game()==QuickDuelState.Game.ROCK_PAPER_SCISSORS&&QuickDuelState.choice(s)>=0&&QuickDuelState.choice(1-s)>=0;}
    static boolean revealConcealed(){return usesRpsPresentation()&&RpsRoundPresentation.concealing();}
    public static void open(){
        if(!QuickDuelState.hasMatch())return;
        var mc=Minecraft.getInstance();world=mc.level;enabled=true;hidden=false;dragging=false;resize=null;mc.gui.setScreen(null);
    }
    public static void disableForFull(){enabled=false;hidden=false;dragging=false;resize=null;}
    public static void toggleVisibility(){if(enabled()){hidden=!hidden;dragging=false;resize=null;}}
    public static void tick(Minecraft mc){
        RpsRoundPresentation.observe(mc);
        if(mc.level==null||world!=mc.level||!QuickDuelState.hasMatch()){disableForFull();world=mc.level;}
        if(!(mc.gui.screen() instanceof ChatScreen)){dragging=false;resize=null;}
    }
    private static int header(int sh){return sh<160?38:HEADER;}
    private static int footer(int sh){return sh<160?20:FOOTER;}
    private static PopoutGeometry.Area area(int sw,int sh){return new PopoutGeometry.Area(MARGIN-3,6,Math.max(MARGIN-2,sw-MARGIN+3),Math.max(7,sh-23));}
    private static Bounds bounds(int sw,int sh){
        int header=header(sh),footer=footer(sh);
        var p=PopoutGeometry.anchored(area(sw,sh),preferredW+6,preferredH+header+footer,86,24+header+footer,anchorX,anchorY);
        int x=p.x()+3,y=p.y()+header,w=Math.max(1,p.w()-6),h=Math.max(1,p.h()-header-footer);
        return new Bounds(x,y,w,h,header,footer,QuickDuelUi.layout(QuickDuelState.game(),x+3,y+3,w-6,h-6));
    }
    private static void anchor(PopoutGeometry.Area a,PopoutGeometry.Rect p){
        anchorX=PopoutGeometry.fraction(p.x(),a.left(),a.right()-p.w());
        anchorY=PopoutGeometry.fraction(p.y(),a.top(),a.bottom()-p.h());
    }
    private static int chipX(int w){return Math.max(8,w-124);}
    private static int chipY(int h){return Math.max(2,h-51);}
    public static void render(GuiGraphicsExtractor g){
        if(!enabled())return;
        RpsRoundPresentation.observe(Minecraft.getInstance());
        var screen=Minecraft.getInstance().gui.screen();if(screen!=null&&!(screen instanceof ChatScreen))return;
        if(hidden){QuickDuelUi.stone(g,"+ DUEL (F8)",chipX(g.guiWidth()),chipY(g.guiHeight()),116,17,false,false);return;}
        var b=bounds(g.guiWidth(),g.guiHeight());int x=b.x(),y=b.y(),w=b.w(),h=b.h();
        int header=b.header(),footer=b.footer();
        g.fill(x-3,y-header,b.right()+3,b.bottom()+footer,0xee131923);
        g.fill(x-3,y-header,b.right()+3,y-header+2,QuickDuelUi.GOLD);
        if(header==HEADER)QuickDuelUi.label(g,"PARTY GAME",x+9,y-header+6,Math.max(1,w-75),0xff9ba9ca);
        else QuickDuelUi.label(g,QuickDuelUi.title(QuickDuelState.game()),x+9,y-header+5,Math.max(1,w-75),QuickDuelUi.GOLD);
        QuickDuelUi.stone(g,"FULL",b.right()-64,y-header+4,42,14,false,false);
        QuickDuelUi.stone(g,"−",b.right()-19,y-header+4,19,14,false,false);
        if(header==HEADER)QuickDuelUi.label(g,QuickDuelUi.title(QuickDuelState.game()),x,y-header+23,w,QuickDuelUi.GOLD);
        String viewStatus=revealConcealed()?"Revealing choices…":QuickDuelState.status();
        String scoreText=revealConcealed()?"FIRST TO THREE":QuickDuelUi.scores();
        if(header==HEADER)QuickDuelUi.label(g,scoreText,x,y-24,w,QuickDuelUi.WHITE);
        QuickDuelUi.label(g,header==HEADER?viewStatus:scoreText+" • "+viewStatus,x,y-12,w,0xfff5d76b);
        QuickDuelUi.draw(g,b.board(),-1,-1);
        int rw=Math.min(82,w/2);
        QuickDuelUi.stone(g,QuickDuelState.multiplayer()?(QuickDuelState.localRestartVoted()?"VOTED ":"REMATCH ")+QuickDuelState.restartVotes()+"/2":"RESTART",x,b.bottom()+3,rw,15,QuickDuelState.localRestartVoted(),false);
        QuickDuelUi.label(g,screen instanceof ChatScreen?"CLICK TO PLAY":"T TO PLAY · F8",x+rw+1,b.bottom()+6,w-rw-1-PopoutGeometry.GRIP,0xffe5d5a0);
        PopoutGrip.draw(g,b.panel());
        if(usesRpsPresentation())RpsRoundPresentation.draw(g);
    }
    public static boolean click(Screen screen,MouseButtonEvent e){
        if(!enabled()||!(screen instanceof ChatScreen))return false;
        double px=e.x(),py=e.y();
        if(hidden){if(!QuickDuelUi.hit(px,py,chipX(screen.width),chipY(screen.height),116,17))return false;if(e.button()==0)hidden=false;return true;}
        var b=bounds(screen.width,screen.height);
        var panel=b.panel();
        if(!QuickDuelUi.hit(px,py,panel.x(),panel.y(),panel.w(),panel.h()))return false;
        if(e.button()!=0)return true;
        var corner=PopoutGeometry.corner(panel,px,py);
        if(corner!=null){resizeDx=resizeDy=0;resize=new PopoutGeometry.Resize(panel,corner,px,py);dragging=false;return true;}
        if(QuickDuelUi.hit(px,py,b.right()-19,b.y()-b.header()+4,19,14)){hidden=true;dragging=false;resize=null;return true;}
        if(QuickDuelUi.hit(px,py,b.right()-64,b.y()-b.header()+4,42,14)){QuickDuelScreen.open();return true;}
        if(py<b.y()-25){dragging=true;return true;}
        if(QuickDuelUi.hit(px,py,b.x(),b.bottom()+3,Math.min(82,b.w()/2),15)){QuickDuelState.restart();return true;}
        QuickDuelUi.play(b.board(),px,py);return true;
    }
    public static boolean drag(Screen screen,MouseButtonEvent event,double dx,double dy){
        if(!enabled()||hidden||event.button()!=0||!(screen instanceof ChatScreen))return false;
        var a=area(screen.width,screen.height);
        if(resize!=null){
            resizeDx+=dx;resizeDy+=dy;
            var r=PopoutGeometry.resize(a,resize,resize.mouseX()+resizeDx,resize.mouseY()+resizeDy,86,24+header(screen.height)+footer(screen.height));
            preferredW=Math.max(1,r.w()-6);preferredH=Math.max(1,r.h()-header(screen.height)-footer(screen.height));
            anchor(a,r);return true;
        }
        if(!dragging)return false;
        anchor(a,PopoutGeometry.move(a,bounds(screen.width,screen.height).panel(),dx,dy));return true;
    }
    public static boolean release(Screen screen,MouseButtonEvent event){if((!dragging&&resize==null)||event.button()!=0||!(screen instanceof ChatScreen))return false;dragging=false;resize=null;return true;}
}
