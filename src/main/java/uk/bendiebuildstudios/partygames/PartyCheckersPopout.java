package uk.bendiebuildstudios.partygames;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Compact view of the SAME Checkers match. Cursor clicks are only accepted inside chat. */
public final class PartyCheckersPopout {
    private static boolean enabled,hidden,dragging;
    private static int selected=-1;
    private static String match="";
    private static Object world;
    private static double anchorX=1,anchorY=1;
    private static int preferredCell=22;
    private static PopoutGeometry.Resize resize;
    private static double resizeDx,resizeDy;
    private static final int HEADER=29,FOOTER=32,MARGIN=8;
    private record Bounds(int x,int y,int cell,int size,int footer){
        int right(){return x+size;}
        int bottom(){return y+size;}
        PopoutGeometry.Rect panel(){return new PopoutGeometry.Rect(x-3,y-HEADER,size+6,size+HEADER+footer);}
        boolean contains(double px,double py){return px>=x-3&&px<right()+3&&py>=y-HEADER&&py<bottom()+footer;}
    }
    private PartyCheckersPopout(){}
    private static boolean available(){
        return PartyCheckersState.hasMatch();
    }
    public static boolean enabled(){return enabled&&available();}
    public static void open(){open(-1);}
    /** Transfers the full-board selection without altering or restarting the shared match. */
    public static void open(int square){
        if(!available())return;
        var c=Minecraft.getInstance();
        world=c.level;match=PartyCheckersState.matchId();enabled=true;hidden=false;dragging=false;resize=null;
        selected=PartyCheckersState.canSelect(square)?square:PartyCheckersState.chain();
        c.gui.setScreen(null);
    }
    /** Called by the full board's constructor; reopening a screen is not a restart. */
    public static int takeSelection(){
        int old=enabled&&match.equals(PartyCheckersState.matchId())&&PartyCheckersState.canSelect(selected)?selected:-1;
        enabled=false;hidden=false;dragging=false;resize=null;selected=-1;
        return old;
    }
    private static void full(){
        dragging=false;resize=null;PartyCheckersScreen.open(); // constructor takes selection and disables compact mode
    }
    public static void toggleVisibility(){if(enabled()){hidden=!hidden;dragging=false;resize=null;}}
    public static void tick(Minecraft c){
        if(c.level==null||world!=c.level||!available()){
            enabled=false;hidden=false;dragging=false;resize=null;selected=-1;match="";world=c.level;return;
        }
        if(!match.equals(PartyCheckersState.matchId())){match=PartyCheckersState.matchId();selected=-1;}
        if(PartyCheckersState.chain()>=0&&PartyCheckersState.canSelect(PartyCheckersState.chain()))selected=PartyCheckersState.chain();
        else if(selected>=0&&!PartyCheckersState.canSelect(selected))selected=-1;
        if(!(c.gui.screen() instanceof ChatScreen)){dragging=false;resize=null;}
    }
    private static int footer(int h){return h<150?20:FOOTER;}
    private static PopoutGeometry.Area area(int w,int h){return new PopoutGeometry.Area(MARGIN-3,5,Math.max(MARGIN-2,w-MARGIN+3),Math.max(6,h-23));}
    private static Bounds bounds(int w,int h){
        var a=area(w,h);int footer=footer(h),max=PopoutGeometry.maxCell(a,6,HEADER+footer,8);
        int cell=Math.max(1,Math.min(preferredCell,max)),size=cell*8;
        var panel=PopoutGeometry.anchored(a,size+6,size+HEADER+footer,size+6,size+HEADER+footer,anchorX,anchorY);
        return new Bounds(panel.x()+3,panel.y()+HEADER,cell,size,footer);
    }
    private static void anchor(PopoutGeometry.Area a,PopoutGeometry.Rect p){
        anchorX=PopoutGeometry.fraction(p.x(),a.left(),a.right()-p.w());
        anchorY=PopoutGeometry.fraction(p.y(),a.top(),a.bottom()-p.h());
    }
    private static int chipX(int w){return Math.max(2,w-117);}
    private static int chipY(int h){return Math.max(2,h-51);}
    private static void label(GuiGraphicsExtractor g,String text,int x,int y,int width,int colour){
        var font=Minecraft.getInstance().font;
        if(width<3)return;
        g.centeredText(font,Component.literal(font.plainSubstrByWidth(text,width)),x+width/2,y,colour);
    }
    private static void button(GuiGraphicsExtractor g,String text,int x,int y,int w,int h,boolean active){
        g.fill(x,y,x+w,y+h,active?0xffdfbf73:0xe9383a4b);
        label(g,text,x+2,y+(h-8)/2,Math.max(2,w-4),active?0xff272133:0xffededf3);
    }
    public static void render(GuiGraphicsExtractor g){
        if(!enabled())return;
        var c=Minecraft.getInstance();var screen=c.gui.screen();
        if(screen!=null&&!(screen instanceof ChatScreen))return;
        int w=g.guiWidth(),h=g.guiHeight();
        if(hidden){button(g,"+ CHECKERS (F8)",chipX(w),chipY(h),109,17,false);return;}
        Bounds b=bounds(w,h);int x=b.x(),y=b.y(),cell=b.cell(),size=b.size();
        g.fill(x-3,y-HEADER,b.right()+3,b.bottom()+b.footer(),0xed141820);
        g.fill(x-3,y-HEADER,b.right()+3,y-HEADER+2,0xffdfbf73);
        int fullW=Math.max(20,Math.min(32,size/4)),hideW=16;
        label(g,"CHECKERS",x+9,y-HEADER+5,size-fullW-hideW-12,0xffffd84d);
        button(g,"FULL",b.right()-fullW-hideW-2,y-HEADER+4,fullW,13,false);
        button(g,"−",b.right()-hideW,y-HEADER+4,hideW,13,false);
        label(g,PartyCheckersState.message(),x,y-12,size,0xfff0eff4);
        var motion=PartyCheckersState.botMotion();boolean redView=PartyCheckersState.localRed();
        for(int row=0;row<8;row++)for(int col=0;col<8;col++){
            int sq=boardSquare(row,col,redView),px=x+col*cell,py=y+row*cell;
            String style=row>=4?PartyCheckersState.localBoard():PartyCheckersState.opponentBoard();
            int light=style.equals("checker_board_candy")?0xffffc6e6:style.equals("checker_board_royal")?0xffe8d18c:0xffece9e2;
            int dark=style.equals("checker_board_candy")?0xff4a6bd9:style.equals("checker_board_royal")?0xff263c72:0xff28282b;
            int color=((row+col)&1)==0?light:dark;
            if(PartyCheckersState.recentOpponent(sq))color=0xffb48b62;
            if(selected==sq||PartyCheckersState.chain()==sq)color=0xffefbf55;
            g.fill(px,py,px+cell,py+cell,color);
            String piece=PartyCheckersState.pieceAt(sq);
            if(!piece.equals(".")&&(motion==null||sq!=motion.from())){
                char p=piece.charAt(0);boolean red=p=='r'||p=='R';
                // Use the exact same equipped emoji/king rendering as the large board.
                if(cell>=11)PartyCheckersScreen.drawCheckerPiece(g,px,py,cell,red,Character.isUpperCase(p),PartyCheckersState.pieceStyle(red));
                else tinyPiece(g,px,py,cell,red,Character.isUpperCase(p));
            }
        }
        if(motion!=null){
            int from=redView?motion.from():63-motion.from(),to=redView?motion.to():63-motion.to();
            double t=motion.progress();int px=x+(int)Math.round((from%8+(to%8-from%8)*t)*cell),py=y+(int)Math.round((from/8+(to/8-from/8)*t)*cell);
            char p=motion.piece();boolean red=p=='r'||p=='R';
            if(cell>=11)PartyCheckersScreen.drawCheckerPiece(g,px,py,cell,red,Character.isUpperCase(p),PartyCheckersState.pieceStyle(red));
            else tinyPiece(g,px,py,cell,red,Character.isUpperCase(p));
        }
        int own=PartyCheckersState.capturedPieces(redView).length(),them=PartyCheckersState.capturedPieces(!redView).length();
        if(b.footer()==FOOTER)label(g,"CAPTURED  YOU "+own+"  •  THEM "+them,x,b.bottom()+3,size,0xffdbd9e7);
        String restart=PartyCheckersState.multiplayer()
            ?(PartyCheckersState.localRestartVoted()?"VOTED ":"RESTART ")+PartyCheckersState.restartVotes()+"/2":"RESTART";
        int restartW=Math.min(82,size/2);
        int restartY=b.bottom()+(b.footer()==FOOTER?15:3);
        button(g,restart,x,restartY,restartW,14,PartyCheckersState.localRestartVoted());
        label(g,screen instanceof ChatScreen?"CLICK PIECES":"T TO PLAY · F8",x+restartW+1,restartY+3,size-restartW-1-PopoutGeometry.GRIP,0xffe0d4aa);
        PopoutGrip.draw(g,b.panel());
    }
    private static void tinyPiece(GuiGraphicsExtractor g,int x,int y,int cell,boolean red,boolean king){
        int edge=king?0xffffd84d:0xff101018,body=red?0xffc83d45:0xff394452;
        if(cell<=4){int pad=cell>=3?1:0;g.fill(x+pad,y+pad,x+cell-pad,y+cell-pad,king?edge:body);return;}
        g.fill(x+1,y+1,x+cell-1,y+cell-1,edge);g.fill(x+2,y+2,x+cell-2,y+cell-2,body);
    }
    static int boardSquare(int row,int col,boolean localRed){
        if(row<0||row>=8||col<0||col>=8)return -1;int sq=row*8+col;return localRed?sq:63-sq;
    }
    private static boolean inside(double px,double py,int x,int y,int w,int h){return px>=x&&py>=y&&px<x+w&&py<y+h;}
    /** Return true only for a click consumed by the compact UI. Vanilla chat remains untouched elsewhere. */
    public static boolean click(Screen screen,MouseButtonEvent e){
        if(!enabled()||!(screen instanceof ChatScreen))return false;
        double px=e.x(),py=e.y();int w=screen.width,h=screen.height;
        if(hidden){
            if(!inside(px,py,chipX(w),chipY(h),109,17))return false;
            if(e.button()==0)hidden=false;return true;
        }
        var b=bounds(w,h);if(!b.contains(px,py))return false;
        if(e.button()!=0)return true;
        var corner=PopoutGeometry.corner(b.panel(),px,py);
        if(corner!=null){resizeDx=resizeDy=0;resize=new PopoutGeometry.Resize(b.panel(),corner,px,py);dragging=false;return true;}
        int fullW=Math.max(20,Math.min(32,b.size()/4)),hideW=16;
        if(inside(px,py,b.right()-hideW,b.y()-HEADER+4,hideW,13)){hidden=true;dragging=false;resize=null;return true;}
        if(inside(px,py,b.right()-fullW-hideW-2,b.y()-HEADER+4,fullW,13)){full();return true;}
        if(py<b.y()-14){dragging=true;return true;}
        if(inside(px,py,b.x(),b.bottom()+(b.footer()==FOOTER?15:3),Math.min(82,b.size()/2),14)){
            PartyCheckersState.restart();selected=-1;return true;
        }
        if(inside(px,py,b.x(),b.y(),b.size(),b.size())&&PartyCheckersState.active()){
            int row=(int)((py-b.y())/b.cell()),col=(int)((px-b.x())/b.cell());
            int sq=boardSquare(row,col,PartyCheckersState.localRed());
            if(sq<0)return true;
            if(selected<0){if(PartyCheckersState.canSelect(sq))selected=sq;}
            else if(selected==sq)selected=-1;
            else if(PartyCheckersState.canMove(selected,sq)){PartyCheckersState.move(selected,sq);selected=PartyCheckersState.chain();}
            else selected=PartyCheckersState.canSelect(sq)?sq:-1;
        }
        return true;
    }
    public static boolean drag(Screen screen,MouseButtonEvent event,double dx,double dy){
        if(!enabled()||hidden||event.button()!=0||!(screen instanceof ChatScreen))return false;
        var a=area(screen.width,screen.height);
        if(resize!=null){
            resizeDx+=dx;resizeDy+=dy;
            var r=PopoutGeometry.square(a,resize,resize.mouseX()+resizeDx,resize.mouseY()+resizeDy,6,HEADER+footer(screen.height),8,5);
            preferredCell=Math.max(1,(r.w()-6)/8);anchor(a,r);return true;
        }
        if(!dragging)return false;
        anchor(a,PopoutGeometry.move(a,bounds(screen.width,screen.height).panel(),dx,dy));return true;
    }
    public static boolean release(Screen screen,MouseButtonEvent event){
        if((!dragging&&resize==null)||event.button()!=0||!(screen instanceof ChatScreen))return false;
        dragging=false;resize=null;return true;
    }
}
