package uk.bendiebuildstudios.partygames;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Always-visible letter keys near an active virtual Hangman set. Chat or a tiny cursor screen
 * enables clicking without replacing the world view; all guesses use the normal authority path. */
public final class PartyHangmanHud {
    private PartyHangmanHud(){}
    private static final int GOLD=0xffffd84d,WHITE=0xfff7f3ff,GREY=0xff929bad,TEAL=0xff56e0c4;
    private record Layout(int cols,int cell,int top,int center){
        int rowWidth(int row){return Math.min(cols,26-row*cols)*cell;}
        int keyX(int i){return center-rowWidth(i/cols)/2+i%cols*cell;}
        int keyY(int i){return top+i/cols*cell;}
        int rows(){return (26+cols-1)/cols;}
        int panelLeft(){return center-cols*cell/2-4;}
        int panelRight(){return center+cols*cell/2+4;}
        int panelTop(){return top-15;}
        int panelBottom(){return top+rows()*cell+12;}
        boolean contains(double x,double y){return x>=panelLeft()&&x<panelRight()&&y>=panelTop()&&y<panelBottom();}
        int keyAt(double x,double y){
            for(int i=0;i<26;i++){int l=keyX(i),t=keyY(i);if(x>=l&&x<l+cell-2&&y>=t&&y<t+cell-2)return i;}
            return -1;
        }
    }
    private static Layout layout(int w,int h){
        int cols=w>=246?13:9,cell=Math.max(8,Math.min(22,(w-14)/cols)),rows=(26+cols-1)/cols;
        return new Layout(cols,cell,Math.max(21,h-49-rows*cell),w/2);
    }
    private static boolean enabled(){return PartyHangmanDisplay.keyboardNearby();}
    public static boolean isCursor(Screen screen){return screen instanceof Cursor;}
    public static boolean openCursor(){
        if(!enabled())return false;
        Minecraft.getInstance().gui.setScreen(new Cursor());return true;
    }
    public static void render(GuiGraphicsExtractor g){
        if(!enabled())return;
        var screen=Minecraft.getInstance().gui.screen();
        if(screen==null)draw(g,-1,-1,false);
    }
    public static void renderChat(GuiGraphicsExtractor g,int mx,int my){
        if(enabled()&&Minecraft.getInstance().gui.screen() instanceof ChatScreen)draw(g,mx,my,true);
    }
    private static void draw(GuiGraphicsExtractor g,int mx,int my,boolean cursor){
        var l=layout(g.guiWidth(),g.guiHeight());var font=Minecraft.getInstance().font;
        g.fill(l.panelLeft(),l.panelTop(),l.panelRight(),l.panelBottom(),0xdd111827);
        g.fill(l.panelLeft(),l.panelTop(),l.panelRight(),l.panelTop()+1,GOLD);
        g.centeredText(font,Component.literal(PartyHangman.displayTurn()),l.center(),l.panelTop()+4,PartyHangman.localCanGuess()?GOLD:GREY);
        String guessed=PartyHangman.displayGuessed(),mask=PartyHangman.displayMask();boolean allowed=PartyHangman.localCanGuess();
        for(int i=0;i<26;i++){
            String letter=String.valueOf((char)('A'+i));int x=l.keyX(i),y=l.keyY(i),r=x+l.cell()-2,b=y+l.cell()-2;
            boolean used=guessed.contains(letter),known=mask.contains(letter),hover=l.keyAt(mx,my)==i;
            int bg=used?(known?0xff265a47:0xff502f42):allowed?(hover?0xff607c9a:0xff30425f):0xff252c39;
            g.fill(x,y,r,b,bg);
            if(allowed&&!used&&hover)g.fill(x,y,r,y+1,GOLD);
            g.centeredText(font,Component.literal(letter),x+(r-x)/2,y+Math.max(0,(b-y-8)/2),used?(known?TEAL:0xffff8093):allowed?WHITE:GREY);
        }
        String hint=cursor?"CLICK A LETTER • ESC TO WALK":"T / RIGHT-CLICK SET TO GUESS";
        g.centeredText(font,Component.literal(font.plainSubstrByWidth(hint,Math.max(1,l.panelRight()-l.panelLeft()-4))),l.center(),l.panelBottom()-10,GREY);
    }
    private static boolean click(int width,int height,MouseButtonEvent e){
        if(!enabled())return false;
        var l=layout(width,height);
        if(!l.contains(e.x(),e.y()))return false;
        int i=l.keyAt(e.x(),e.y());
        if(i>=0&&e.button()==0&&PartyHangman.localCanGuess())PartyHangman.guess(String.valueOf((char)('A'+i)));
        return true;
    }
    public static boolean clickChat(Screen screen,MouseButtonEvent e){
        return screen instanceof ChatScreen&&click(screen.width,screen.height,e);
    }
    /** Only captures the cursor; never paints the full screen, changes game state or sends raw chat. */
    private static final class Cursor extends Screen {
        Cursor(){super(Component.literal("Hangman letters"));}
        @Override public boolean isPauseScreen(){return false;}
        @Override public void tick(){super.tick();if(!enabled())Minecraft.getInstance().gui.setScreen(null);}
        @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){if(enabled())draw(g,mx,my,true);}
        @Override public boolean mouseClicked(MouseButtonEvent e,boolean twice){return click(width,height,e)||super.mouseClicked(e,twice);}
    }
}
