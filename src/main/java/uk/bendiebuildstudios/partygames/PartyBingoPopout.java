package uk.bendiebuildstudios.partygames;

import java.util.List;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Compact Bingo card and corner widgets. Card marking is enabled while chat is open. */
public final class PartyBingoPopout {
    private static boolean enabled;
    private static boolean popoutPlayersVisible = true, popoutPetsVisible = true;
    private static boolean mainPlayersVisible = true, mainPetsVisible = true, mainSettingsOpen;
    private static boolean popoutSettingsOpen, hidePopoutGui, hideRecentCalls, hideSubtitles, hideCountdown;
    private static int petX=-1,petY=-1,playersX=-1,playersY=-1,cardX=-1,cardY=-1;
    private static float petScale=.78F,playersScale=1.0F,cardScale=1.0F;
    private static int draggingWidget=-1,resizingWidget=-1;
    private static PopoutGeometry.Resize resizeStart;
    private static double resizeDx,resizeDy;
    private static int[] resizeBase;
    static { loadLayout(); }
    private static boolean mainCardVisible = true;
    public static boolean mainCardVisible() { return mainCardVisible; }
    public static void toggleMainCard() { mainCardVisible = !mainCardVisible; }
    public static boolean mainPlayersVisible() { return mainPlayersVisible; }
    public static boolean mainPetsVisible() { return mainPetsVisible; }
    public static void drawMainControls(GuiGraphicsExtractor g, Minecraft mc) {
        if (mainPlayersVisible) {
            int n = PartyGamesGameScreen.displayPlayers().size();
            g.fill(12, 34, 150, 57, 0xCC101820);
            g.fill(12, 34, 150, 37, 0xFFE34B59);
            g.text(mc.font, Component.literal("PLAYERS (" + n + ")"), 18, 42, 0xFFFF7777);
            g.text(mc.font, Component.literal("X"), 119, 42, 0xFFFFFFFF);
        }
        g.text(mc.font, Component.literal("⚙"), 135, 42, 0xFFFFD66B);
        if (mainSettingsOpen) {
            g.fill(12, 60, 154, 105, 0xEE101820);
            g.text(mc.font, Component.literal("Players: " + (mainPlayersVisible ? "ON" : "OFF")), 20, 68, 0xFFFFFFFF);
            g.text(mc.font, Component.literal("Pets: " + (mainPetsVisible ? "ON" : "OFF")), 20, 86, 0xFFFFFFFF);
        }
    }
    public static boolean handleMainClick(MouseButtonEvent e) {
        if (e.button() != 0) return false;
        double x=e.x(), y=e.y();
        if (x>=130 && x<=154 && y>=38 && y<=57) { mainSettingsOpen=!mainSettingsOpen; return true; }
        if (mainSettingsOpen && x>=12 && x<=154 && y>=60 && y<=105) {
            if (y<84) mainPlayersVisible=!mainPlayersVisible; else mainPetsVisible=!mainPetsVisible;
            return true;
        }
        if (mainPlayersVisible && x>=112 && x<=130 && y>=38 && y<=57) { mainPlayersVisible=false; return true; }
        return false;
    }
    private PartyBingoPopout() {}

    public static boolean enabled() { return enabled; }
    public static void toggle() { finishWidgetEdit();enabled = !enabled; if(enabled)hidePopoutGui=false; }
    public static void open(){finishWidgetEdit();enabled=true;hidePopoutGui=false;Minecraft.getInstance().gui.setScreen(null);}
    private static void openFull(){finishWidgetEdit();Minecraft.getInstance().gui.setScreen(new PartyGamesGameScreen());}
    private static int playerRows(){return Math.min(5,PartyGamesGameScreen.displayPlayers().size());}
    private static int playersHeight(){return 23+playerRows()*15+(PartyGamesGameScreen.displayPlayers().size()>5?12:0);}
    private static int gridSize(){return PartyGamesGameState.mode==PartyGamesGameState.Mode.ARCADE_4X4?4:5;}
    private static int gridWidth(){return britishCard()?153:gridSize()*24;}
    private static int cardWidth(){return gridWidth()+12;}
    private static int gridTop(){return PartyGamesGameState.mode==PartyGamesGameState.Mode.AMERICAN_75?37:28;}
    private static int cardHeight(){return cardContentHeight()+29;}
    private static int[] sizes(int widget){return widget==0?new int[]{108,134}:widget==1?new int[]{124,playersHeight()}:new int[]{cardWidth(),cardHeight()};}

    private static float widgetScale(int widget){
        float raw=widget==0?petScale:widget==1?playersScale:cardScale;
        int[] size=sizes(widget);
        var window=Minecraft.getInstance().getWindow();
        return Math.max(.1f,Math.min(raw,Math.min((window.getGuiScaledWidth()-10f)/size[0],(window.getGuiScaledHeight()-34f)/size[1])));
    }
    private static int[] position(int width,int height,int widget,int widgetWidth,int widgetHeight){
        float s=widgetScale(widget);
        int x=widget==0?petX:widget==1?playersX:cardX,y=widget==0?petY:widget==1?playersY:cardY;
        if(x<0)x=widget==0?7:width-Math.round(widgetWidth*s)-8;
        if(y<0)y=widget==2?height-Math.round(widgetHeight*s)-5:width<560?98:widget==0?26:30;
        x=Math.max(4,Math.min(x,Math.max(4,width-Math.round(widgetWidth*s)-4)));
        y=Math.max(4,Math.min(y,Math.max(4,height-Math.round(widgetHeight*s)-4)));
        return new int[]{x,y};
    }
    private static int[] position(int width,int height,int widget){
        int[] size=sizes(widget);return position(width,height,widget,size[0],size[1]);
    }

    public static void toggleMinimized() { finishWidgetEdit();hidePopoutGui = !hidePopoutGui; saveLayout(); }
    public static boolean hideEntireGui() { return hidePopoutGui; }
    public static boolean hideCountdown() { return hideCountdown; }
    public static boolean hideRecentCalls() { return hideRecentCalls; }
    public static boolean hideSubtitles() { return hideSubtitles; }

    public static void render(GuiGraphicsExtractor g) {
        if (!enabled || !PartyGamesGameState.active || PartyGamesGameState.won) return;
        Minecraft mc = Minecraft.getInstance();
        if(!(mc.gui.screen() instanceof ChatScreen))finishWidgetEdit();
        int w = g.guiWidth(), h = g.guiHeight();
        if (!hidePopoutGui) {
            if (popoutPetsVisible && !CosmeticProfile.equipped().isEmpty()) {
                int[] pos=position(w,h,0);float scale=widgetScale(0);
                int mx=pos[0]+Math.round(54*scale),my=pos[1]+Math.round(45*scale);
                PartyGamesGameScreen.drawPetPreviewScaled(g,mc.font,pos[0],pos[1],mx,my,scale);
            }
            if (!PartyGamesGameState.hideBingoHeadsForHunger) drawPlayers(g, mc, w, h);
            drawCard(g, mc, w, h);
            drawBingoButton(g, mc, w, h);
            drawResizeHandles(g,w,h,popoutSettingsOpen);
            drawRecentCallsAndCaption(g,mc,w);
        }
        String[] labels={"⚙","↗",hidePopoutGui?"+":"−"};
        for(int i=0;i<3;i++){
            int x=w-77+i*24;
            PartyHudStyle.button(g,x,5,21,19,i==1?PartyHudStyle.MINT:0xe9344962);
            g.centeredText(mc.font,Component.literal(labels[i]),x+10,11,i==1?0xff122232:PartyHudStyle.TEXT);
        }
        if (popoutSettingsOpen) drawSettings(g, mc, w, h);
    }

    private static final String[] SETTING_NAMES={"Hide entire GUI","Hide recent calls","Hide subtitles","Hide countdown","Show players","Show companion","Reset widget layout"};
    private static boolean[] settingValues(){return new boolean[]{hidePopoutGui,hideRecentCalls,hideSubtitles,hideCountdown,popoutPlayersVisible,popoutPetsVisible};}
    private static void drawSettings(GuiGraphicsExtractor g,Minecraft mc,int width,int height){
        int left=Math.max(8,width-218),top=30;
        PartyHudStyle.panel(g,left,top,width-8-left,164,PartyHudStyle.GOLD);
        g.text(mc.font,Component.literal("POPOUT SETTINGS"),left+8,top+8,PartyHudStyle.GOLD);
        g.text(mc.font,Component.literal("Drag headers / either gold corner"),left+8,top+21,PartyHudStyle.MUTED);
        var values=settingValues();
        for(int i=0;i<SETTING_NAMES.length;i++){
            int y=top+35+i*17;
            g.fill(left+6,y,width-14,y+15,0xff23364a);
            g.text(mc.font,Component.literal(SETTING_NAMES[i]),left+10,y+4,PartyHudStyle.TEXT);
            if(i<values.length)g.text(mc.font,Component.literal(onOff(values[i])),width-36,y+4,values[i]?PartyHudStyle.MINT:PartyHudStyle.MUTED);
        }
    }
    private static String onOff(boolean value){return value?"ON":"OFF";}
    private static PopoutGeometry.Area editArea(int width,int height){return new PopoutGeometry.Area(4,4,Math.max(5,width-4),Math.max(5,height-4));}
    private static PopoutGeometry.Rect widgetRect(int width,int height,int widget){
        int[] pos=position(width,height,widget),size=sizes(widget);float scale=widgetScale(widget);
        return new PopoutGeometry.Rect(pos[0],pos[1],Math.max(1,Math.round(size[0]*scale)),Math.max(1,Math.round(size[1]*scale)));
    }
    private static void widgetPosition(int widget,int x,int y){
        if(widget==0){petX=x;petY=y;}else if(widget==1){playersX=x;playersY=y;}else{cardX=x;cardY=y;}
    }
    private static boolean beginWidgetEdit(double x,double y,int width,int height){
        // Card corners and header are directly editable. Settings still enable editing
        // the other two widgets and provide their existing show/hide and reset controls.
        for(int i:new int[]{2,1,0}){
            if(i!=2&&!popoutSettingsOpen)continue;
            if(i==0&&(!popoutPetsVisible||CosmeticProfile.equipped().isEmpty())||i==1&&(!popoutPlayersVisible||PartyGamesGameState.hideBingoHeadsForHunger))continue;
            var r=widgetRect(width,height,i);
            var corner=PopoutGeometry.corner(r,x,y);
            boolean drag=x>=r.x()&&x<r.right()&&y>=r.y()&&y<r.y()+13;
            if(corner==null&&!drag)continue;
            widgetPosition(i,r.x(),r.y());
            if(corner!=null){resizeDx=resizeDy=0;resizeStart=new PopoutGeometry.Resize(r,corner,x,y);resizeBase=sizes(i);resizingWidget=i;draggingWidget=-1;}
            else{draggingWidget=i;resizingWidget=-1;resizeStart=null;resizeBase=null;}
            return true;
        }
        return false;
    }
    private static boolean handleSettingsClick(double x,double y,int width){
        int left=Math.max(8,width-218),top=30;
        if(x<left||x>width-8||y<top||y>top+164)return false;
        if(y<top+35)return true;
        int row=(int)(y-top-35)/17;
        switch(row){
            case 0 -> hidePopoutGui=!hidePopoutGui;
            case 1 -> hideRecentCalls=!hideRecentCalls;
            case 2 -> hideSubtitles=!hideSubtitles;
            case 3 -> hideCountdown=!hideCountdown;
            case 4 -> popoutPlayersVisible=!popoutPlayersVisible;
            case 5 -> popoutPetsVisible=!popoutPetsVisible;
            case 6 -> {petX=petY=playersX=playersY=cardX=cardY=-1;petScale=.78f;playersScale=cardScale=1f;}
            default -> {}
        }
        saveLayout();return true;
    }
    public static boolean handleChatDrag(Screen screen,MouseButtonEvent event,double dx,double dy){
        if(!enabled||hidePopoutGui||!(screen instanceof ChatScreen)||event.button()!=0)return false;
        var area=editArea(screen.width,screen.height);
        if(draggingWidget>=0){
            var r=PopoutGeometry.move(area,widgetRect(screen.width,screen.height,draggingWidget),dx,dy);
            widgetPosition(draggingWidget,r.x(),r.y());return true;
        }
        if(resizingWidget>=0&&resizeStart!=null&&resizeBase!=null){
            if(!java.util.Arrays.equals(resizeBase,sizes(resizingWidget))){finishWidgetEdit();return true;}
            float max=Math.max(.1f,Math.min(1.8f,Math.min((screen.width-10f)/resizeBase[0],(screen.height-34f)/resizeBase[1])));
            resizeDx+=dx;resizeDy+=dy;
            var next=PopoutGeometry.aspect(area,resizeStart,resizeStart.mouseX()+resizeDx,resizeStart.mouseY()+resizeDy,resizeBase[0],resizeBase[1],.65f,max);
            float s=next.scale();if(resizingWidget==0)petScale=s;else if(resizingWidget==1)playersScale=s;else cardScale=s;
            widgetPosition(resizingWidget,next.rect().x(),next.rect().y());return true;
        }
        return false;
    }
    private static boolean finishWidgetEdit(){
        boolean changed=draggingWidget>=0||resizingWidget>=0;
        draggingWidget=-1;resizingWidget=-1;resizeStart=null;resizeBase=null;
        if(changed)saveLayout();return changed;
    }
    public static boolean handleChatRelease(Screen screen,MouseButtonEvent event){
        if(!(screen instanceof ChatScreen)||event.button()!=0)return false;
        return finishWidgetEdit();
    }
    private static float safeScale(String value){try{float s=Float.parseFloat(value);return Float.isFinite(s)?Math.max(.65f,Math.min(1.8f,s)):1f;}catch(RuntimeException ex){return 1f;}}
    private static void loadLayout(){
        try{Path file=FabricLoader.getInstance().getConfigDir().resolve("party-games-popout.properties");if(!Files.exists(file))return;
            Properties q=new Properties();try(var in=Files.newInputStream(file)){q.load(in);}
            petX=Integer.parseInt(q.getProperty("petX","-1"));petY=Integer.parseInt(q.getProperty("petY","-1"));
            playersX=Integer.parseInt(q.getProperty("playersX","-1"));playersY=Integer.parseInt(q.getProperty("playersY","-1"));
            cardX=Integer.parseInt(q.getProperty("cardX","-1"));cardY=Integer.parseInt(q.getProperty("cardY","-1"));
            petScale=safeScale(q.getProperty("petScale","0.78"));playersScale=safeScale(q.getProperty("playersScale","1"));cardScale=safeScale(q.getProperty("cardScale","1"));
            if(!"2".equals(q.getProperty("layoutVersion"))){
                if(petX==8&&petY==8){petX=petY=-1;if(petScale==1f)petScale=.78f;}
                if(playersY==8){playersX=playersY=-1;}
            }
            popoutPlayersVisible=Boolean.parseBoolean(q.getProperty("showPlayers","true"));popoutPetsVisible=Boolean.parseBoolean(q.getProperty("showPets","true"));
            hideRecentCalls=Boolean.parseBoolean(q.getProperty("hideRecent","false"));hideSubtitles=Boolean.parseBoolean(q.getProperty("hideSubtitles","false"));hideCountdown=Boolean.parseBoolean(q.getProperty("hideCountdown","false"));
        }catch(Exception ignored){}
    }
    private static void saveLayout(){
        try{Path file=FabricLoader.getInstance().getConfigDir().resolve("party-games-popout.properties");Properties q=new Properties();
            q.setProperty("layoutVersion","2");
            q.setProperty("petX",Integer.toString(petX));q.setProperty("petY",Integer.toString(petY));
            q.setProperty("playersX",Integer.toString(playersX));q.setProperty("playersY",Integer.toString(playersY));
            q.setProperty("cardX",Integer.toString(cardX));q.setProperty("cardY",Integer.toString(cardY));
            q.setProperty("petScale",Float.toString(petScale));q.setProperty("playersScale",Float.toString(playersScale));q.setProperty("cardScale",Float.toString(cardScale));
            q.setProperty("showPlayers",Boolean.toString(popoutPlayersVisible));q.setProperty("showPets",Boolean.toString(popoutPetsVisible));
            q.setProperty("hideRecent",Boolean.toString(hideRecentCalls));q.setProperty("hideSubtitles",Boolean.toString(hideSubtitles));q.setProperty("hideCountdown",Boolean.toString(hideCountdown));
            Files.createDirectories(file.getParent());try(OutputStream out=Files.newOutputStream(file)){q.store(out,"Minecraft Party Games popout layout");}
        }catch(Exception ignored){}
    }

    private static void drawResizeHandles(GuiGraphicsExtractor g,int width,int height,boolean settings){
        for(int i=0;i<3;i++){
            if(i!=2&&!settings)continue;
            if(i==0&&(!popoutPetsVisible||CosmeticProfile.equipped().isEmpty())||i==1&&(!popoutPlayersVisible||PartyGamesGameState.hideBingoHeadsForHunger))continue;
            var r=widgetRect(width,height,i);
            if(settings)g.fill(r.x()+2,r.y(),r.right()-2,r.y()+2,PartyHudStyle.MINT);
            PopoutGrip.draw(g,r);
        }
    }
    private static void drawRecentCallsAndCaption(GuiGraphicsExtractor g, Minecraft mc, int width) {
        int centre=width/2,y=5,barWidth=Math.min(202,Math.max(100,width-166));
        if(width<560)barWidth=Math.min(202,width-26);
        if(!hideCountdown){
            int seconds=(PartyGamesGameState.ticksUntilNextCall()+19)/20;
            if(PartyGamesGameState.mode==PartyGamesGameState.Mode.AMERICAN_75)seconds=Math.min(10,seconds);
            if(width<560)y=28;
            PartyHudStyle.panel(g,centre-barWidth/2,y,barWidth,25,PartyHudStyle.MINT);
            String title=PartyGamesGameState.called.isEmpty()?"FIRST CALL":"NEXT CALL";
            g.text(mc.font,Component.literal(title),centre-barWidth/2+7,y+7,PartyHudStyle.MUTED);
            String clock=seconds+"s";
            g.text(mc.font,Component.literal(clock),centre+barWidth/2-7-mc.font.width(clock),y+7,PartyHudStyle.TEXT);
            int left=centre-barWidth/2+7,right=centre+barWidth/2-7;
            g.fill(left,y+18,right,y+21,0xff34475d);
            g.fill(left,y+18,left+Math.round((right-left)*PartyGamesGameState.callTimerProgress()),y+21,PartyHudStyle.MINT);
            y+=29;
        }
        if(!hideRecentCalls){
            List<Integer> recent=PartyGamesGameState.recentCalls();
            int boxW=29,gap=4,stripW=5*boxW+4*gap,left=centre-stripW/2;
            if(width<560&&hideCountdown)y=28;
            PartyHudStyle.panel(g,left-5,y,stripW+10,31,0xff768cbe);
            for(int i=0;i<5;i++){
                int x=left+i*(boxW+gap),index=i-(5-recent.size());
                g.fill(x,y+5,x+boxW,y+27,0xff24364b);
                if(index<0)continue;
                int value=recent.get(index);
                if(index==recent.size()-1)g.fill(x,y+25,x+boxW,y+27,PartyHudStyle.GOLD);
                if(PartyGamesGameState.mode==PartyGamesGameState.Mode.IMAGE_5X5){
                    ParkItems.draw(g,value,x+2,y+6,x+boxW-2,y+24,0f,1f,0f,1f);
                }else{
                    String label=Integer.toString(value);
                    if(PartyGamesGameState.mode==PartyGamesGameState.Mode.AMERICAN_75)
                        label=(value<=15?"B":value<=30?"I":value<=45?"N":value<=60?"G":"O")+label;
                    int colour=PartyHudStyle.TEXT;
                    if(PartyGamesGameState.mode==PartyGamesGameState.Mode.ARCADE_4X4)
                        colour=new int[]{0xffff7777,0xffffe678,0xff77baff,0xffffffff}[Math.max(0,Math.min(3,(value-1)/20))];
                    float zoom=index==recent.size()-1?Math.min(1.65f,26f/mc.font.width(label)):1f;
                    g.pose().pushMatrix();
                    g.pose().translate(x+boxW/2,y+15);
                    g.pose().scale(zoom,zoom);
                    g.centeredText(mc.font,Component.literal(label),0,-4,colour);
                    g.pose().popMatrix();
                }
            }
            y+=35;
        }
        String caption=PartyGamesAudio.currentCaption();
        if(!hideSubtitles&&!caption.isBlank()){
            int maxWidth=Math.min(320,Math.max(120,width-252));
            List<String> lines=new java.util.ArrayList<>();StringBuilder line=new StringBuilder();
            for(String word:caption.split("\\s+")){
                String candidate=line.isEmpty()?word:line+" "+word;
                if(mc.font.width(candidate)>maxWidth&&!line.isEmpty()){lines.add(line.toString());line.setLength(0);}
                if(!line.isEmpty())line.append(' ');line.append(word);
            }
            if(!line.isEmpty())lines.add(line.toString());
            if(lines.size()>2)lines=lines.subList(0,2);
            int cw=Math.min(maxWidth,lines.stream().mapToInt(mc.font::width).max().orElse(maxWidth))+14;
            PartyHudStyle.panel(g,centre-cw/2,y,cw,lines.size()*10+9,0xff768cbe);
            for(int i=0;i<lines.size();i++)g.centeredText(mc.font,Component.literal(mc.font.plainSubstrByWidth(lines.get(i),maxWidth)),centre,y+5+i*10,PartyHudStyle.TEXT);
        }
    }

    private static void drawPlayers(GuiGraphicsExtractor g, Minecraft mc, int width, int height) {
        if (!popoutPlayersVisible) return;
        List<PartyGamesRelayClient.Player> party=PartyGamesGameScreen.displayPlayers();
        int count=Math.min(5,party.size());
        int[] pos=position(width,height,1);float scale=widgetScale(1);
        g.pose().pushMatrix();g.pose().translate(pos[0],pos[1]);g.pose().scale(scale,scale);
        PartyHudStyle.panel(g,0,0,124,playersHeight(),0xff88a8f5);
        g.text(mc.font,Component.literal("PARTY"),7,7,PartyHudStyle.TEXT);
        String total=""+party.size();g.text(mc.font,Component.literal(total),116-mc.font.width(total),7,PartyHudStyle.MUTED);
        for(int i=0;i<count;i++){
            var member=party.get(i);int row=20+i*15;
            g.fill(5,row-2,119,row+12,0xb923354b);
            PartyGamesGameScreen.drawCompactHead(g,member,7,row,11);
            String name=member.name();
            g.text(mc.font,Component.literal(mc.font.plainSubstrByWidth(name,91)),22,row+2,PartyHudStyle.TEXT);
            if(member.host())g.fill(113,row+3,117,row+7,PartyHudStyle.GOLD);
        }
        if(party.size()>count)g.centeredText(mc.font,Component.literal("+"+(party.size()-count)+" more"),62,20+count*15,PartyHudStyle.MUTED);
        g.pose().popMatrix();
    }

    private static boolean britishCard(){return PartyGamesGameState.mode==PartyGamesGameState.Mode.BRITISH_90;}
    private static int cardX(int width){return position(width,Minecraft.getInstance().getWindow().getGuiScaledHeight(),2)[0];}
    private static int cardY(int height){return position(Minecraft.getInstance().getWindow().getGuiScaledWidth(),height,2)[1];}
    private static int cardContentHeight(){return gridTop()+(britishCard()?127:gridSize()*21)+5;}
    private static int bingoButtonX(int width){return cardX(width)+Math.round(6*widgetScale(2));}
    private static int bingoButtonY(int height){return cardY(height)+Math.round((cardContentHeight()+4)*widgetScale(2));}
    private static void drawBingoButton(GuiGraphicsExtractor g,Minecraft mc,int width,int height){
        float scale=widgetScale(2);
        g.pose().pushMatrix();g.pose().translate(bingoButtonX(width),bingoButtonY(height));g.pose().scale(scale,scale);
        PartyHudStyle.button(g,0,0,gridWidth(),23,PartyHudStyle.GOLD);
        g.centeredText(mc.font,Component.literal("BINGO!"),gridWidth()/2,8,0xff172532);
        g.pose().popMatrix();
    }

    private static void drawCard(GuiGraphicsExtractor g,Minecraft mc,int width,int height){
        int[] pos=position(width,height,2);
        g.pose().pushMatrix();g.pose().translate(pos[0],pos[1]);g.pose().scale(widgetScale(2),widgetScale(2));
        int x=6,y=0;
        boolean british = britishCard();
        int rows = british ? 9 : (PartyGamesGameState.mode == PartyGamesGameState.Mode.ARCADE_4X4 ? 4 : 5);
        int cols = british ? 9 : rows;
        int cellW = british ? 17 : 24;
        int cellH = british ? 13 : 21;
        int cardH=cardContentHeight();
        List<PartyGamesGameState.WinnerCard> winners = PartyGamesGameState.winnerCardsForStage(PartyGamesGameState.roundStage);
        int winnerIndex = winners.isEmpty() ? 0 : (int)((System.currentTimeMillis() / 4000L) % winners.size());
        PartyGamesGameState.WinnerCard winner = PartyGamesGameState.roundClaimed && !winners.isEmpty() ? winners.get(winnerIndex) : null;
        int[][][] shownCards = winner == null ? PartyGamesGameState.cards : winner.cards();
        boolean[][][] shownMarks = winner == null ? PartyGamesGameState.markedCards : winner.marks();
        String heading=winner==null?"MY BINGO CARD":"WINNING CARD";
        PartyHudStyle.panel(g,0,0,cardWidth(),cardHeight(),PartyHudStyle.MINT);
        g.centeredText(mc.font,Component.literal(heading),cardWidth()/2,6,PartyHudStyle.TEXT);
        String stage=PartyGamesGameState.stageName().replace("WIN: ","");
        g.centeredText(mc.font,Component.literal(mc.font.plainSubstrByWidth(stage,cardWidth()-12)),cardWidth()/2,17,PartyHudStyle.MUTED);
        if(PartyGamesGameState.mode==PartyGamesGameState.Mode.AMERICAN_75){
            for(int c=0;c<5;c++)g.centeredText(mc.font,Component.literal("BINGO".substring(c,c+1)),x+c*cellW+cellW/2,gridTop()-9,PartyHudStyle.GOLD);
        }
        boolean blink = ((System.currentTimeMillis() / 350L) & 1L) == 0L;
        int[][] winning = winner == null ? null : shownCards[0];
        if (british) {
            for (int t = 0; t < 3; t++) {
                int sy = y + gridTop() + t * 44;
                for (int r = 0; r < 3; r++) for (int c = 0; c < 9; c++) {
                    int n = shownCards[t][r][c];
                    int cx = x + c * cellW, cy = sy + r * cellH;
                    boolean marked = shownMarks[t][r][c];
                    int baseColour = CosmeticProfile.cardColour();
                    boolean calledOutsideRecent = n > 0 && PartyGamesGameState.called.contains(n)
                        && (!PartyGamesGameState.recentCalls().contains(n)
                            || PartyGamesGameState.called.size() >= PartyGamesGameState.maximumCalls());
                    int colour = marked ? CosmeticProfile.markColour() : calledOutsideRecent ? 0xFFFFD34E : baseColour;
                    g.fill(cx, cy, cx + cellW - 1, cy + cellH - 1, colour);
                    if (n > 0) g.centeredText(mc.font, Component.literal(Integer.toString(n)), cx + cellW / 2, cy + 2, 0xFFFFFFFF);
                    if (!marked && calledOutsideRecent) drawCallOutline(g, cx, cy, cellW - 1, cellH - 1);
                    if (winner != null && blink && isWinningSquare(shownCards, shownMarks, t, r, c)) drawRedOutline(g, cx, cy, cellW - 1, cellH - 1);
                }
            }
        } else {
            for (int r = 0; r < rows; r++) for (int c = 0; c < cols; c++) {
                int n = shownCards[0][r][c];
                int cx = x + c * cellW, cy = y + gridTop() + r * cellH;
                boolean marked = shownMarks[0][r][c];
                int[] arcadeCardColours = {0xFF9B355B, 0xFF9A7A25, 0xFF285C9B, 0xFF626B9B};
                int baseColour = PartyGamesGameState.mode == PartyGamesGameState.Mode.ARCADE_4X4
                    ? arcadeCardColours[c] : CosmeticProfile.cardColour();
                boolean calledOutsideRecent = n > 0 && PartyGamesGameState.called.contains(n)
                    && (!PartyGamesGameState.recentCalls().contains(n)
                        || PartyGamesGameState.called.size() >= PartyGamesGameState.maximumCalls());
                int colour = marked ? CosmeticProfile.markColour() : calledOutsideRecent ? 0xFFFFD34E : baseColour;
                if (winner == null && PartyGamesGameState.roundStage == 1 && PartyGamesGameState.winningPattern[r][c]) colour = 0xFF9C69E8;
                g.fill(cx, cy, cx + cellW - 1, cy + cellH - 1, colour);
                if (PartyGamesGameState.mode == PartyGamesGameState.Mode.IMAGE_5X5 && n > 0) {
                    ParkItems.draw(g,n, cx + 1, cy + 1, cx + cellW - 2, cy + cellH - 2,
                        0.0F, 1.0F, 0.0F, 1.0F);
                    if (!marked && PartyGamesGameState.called.contains(n)
                        && (!PartyGamesGameState.recentCalls().contains(n)
                            || PartyGamesGameState.called.size() >= PartyGamesGameState.maximumCalls()))
                        drawCallOutline(g, cx, cy, cellW - 1, cellH - 1);
                } else if (n > 0) {
                    g.centeredText(mc.font, Component.literal(Integer.toString(n)), cx + cellW / 2, cy + 4, 0xFFFFFFFF);
                } else {
                    g.centeredText(mc.font, Component.literal("FREE"), cx + cellW / 2, cy + 4, 0xFFFFFFFF);
                }
                if(marked&&PartyGamesGameState.mode==PartyGamesGameState.Mode.IMAGE_5X5&&n>0){
                    g.fill(cx+1,cy+1,cx+cellW-1,cy+cellH-1,0x7050bd8a);
                    g.fill(cx+cellW-8,cy+cellH-8,cx+cellW-1,cy+cellH-1,0xff16483e);
                    g.centeredText(mc.font,Component.literal("✓"),cx+cellW-5,cy+cellH-8,PartyHudStyle.TEXT);
                }
                if (PartyGamesGameState.mode != PartyGamesGameState.Mode.IMAGE_5X5
                    && !marked && calledOutsideRecent) drawCallOutline(g, cx, cy, cellW - 1, cellH - 1);
                boolean highlight = winner != null && isWinningSquare(shownCards, shownMarks, 0, r, c);
                if ((highlight && blink) || (winner == null && PartyGamesGameState.roundStage == 1 && PartyGamesGameState.winningPattern[r][c])) drawPatternOutline(g, cx, cy, cellW - 1, cellH - 1);
            }
        }
        g.pose().popMatrix();
    }

    public static boolean isWinningSquare(int[][][] cards, boolean[][][] marks, int ticket, int row, int col) {
        int stage = PartyGamesGameState.roundStage;
        if (cards[ticket][row][col] <= 0) return false;
        if (stage >= 2) return true;
        if (stage == 1 && PartyGamesGameState.mode != PartyGamesGameState.Mode.BRITISH_90)
            return PartyGamesGameState.winningPattern[row][col];

        if (stage == 0) {
            // Select one winning line across the entire winner's card set.
            for (int t = 0; t < PartyGamesGameState.ticketCount(); t++) {
                for (int r = 0; r < PartyGamesGameState.rows(); r++) {
                    boolean complete = true;
                    for (int x = 0; x < PartyGamesGameState.columns(); x++)
                        if (cards[t][r][x] > 0 && !marks[t][r][x]) complete = false;
                    if (complete) return ticket == t && row == r;
                }
            }
            if (PartyGamesGameState.mode == PartyGamesGameState.Mode.BRITISH_90) return false;
            for (int x = 0; x < PartyGamesGameState.columns(); x++) {
                boolean complete = true;
                for (int r = 0; r < PartyGamesGameState.rows(); r++)
                    if (cards[0][r][x] > 0 && !marks[0][r][x]) complete = false;
                if (complete) return ticket == 0 && col == x;
            }
            boolean diagonal = true;
            for (int i = 0; i < PartyGamesGameState.rows(); i++)
                if (cards[0][i][i] > 0 && !marks[0][i][i]) diagonal = false;
            if (diagonal) return ticket == 0 && row == col;
            diagonal = true;
            for (int i = 0; i < PartyGamesGameState.rows(); i++) {
                int j = PartyGamesGameState.columns() - 1 - i;
                if (cards[0][i][j] > 0 && !marks[0][i][j]) diagonal = false;
            }
            return diagonal && ticket == 0 && row + col == PartyGamesGameState.columns() - 1;
        }
        return false;
    }

    private static void drawCallOutline(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + 2, 0xFFFFD83D);
        g.fill(x, y + h - 2, x + w, y + h, 0xFFFFD83D);
        g.fill(x, y, x + 2, y + h, 0xFFFFD83D);
        g.fill(x + w - 2, y, x + w, y + h, 0xFFFFD83D);
    }

    private static void drawPatternOutline(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        int colour = 0xFFD9A0FF;
        g.fill(x, y, x + w, y + 2, colour);
        g.fill(x, y + h - 2, x + w, y + h, colour);
        g.fill(x, y, x + 2, y + h, colour);
        g.fill(x + w - 2, y, x + w, y + h, colour);
    }

    public static void drawRedOutline(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + 2, 0xFFFF2020);
        g.fill(x, y + h - 2, x + w, y + h, 0xFFFF2020);
        g.fill(x, y, x + 2, y + h, 0xFFFF2020);
        g.fill(x + w - 2, y, x + w, y + h, 0xFFFF2020);
    }

    /** Called by the screen mouse event; returns true only for a click on the compact card. */
    public static boolean handleChatClick(Screen screen, MouseButtonEvent event) {
        if (!enabled || !(screen instanceof ChatScreen) || event.button() != 0 || !PartyGamesGameState.active || PartyGamesGameState.won)
            return false;
        double mx = event.x(), my = event.y();
        if (mx >= screen.width-77 && mx < screen.width-56 && my >= 5 && my < 24) {
            finishWidgetEdit();popoutSettingsOpen = !popoutSettingsOpen;
            return true;
        }
        if(mx>=screen.width-53&&mx<screen.width-32&&my>=5&&my<24){openFull();return true;}
        if (popoutSettingsOpen && handleSettingsClick(mx, my, screen.width)) return true;
        if (!hidePopoutGui && beginWidgetEdit(mx,my,screen.width,screen.height)) return true;
        if (mx >= screen.width-29 && mx < screen.width-8 && my >= 5 && my < 24) {
            finishWidgetEdit();hidePopoutGui = !hidePopoutGui;
            saveLayout();
            return true;
        }
        int[] petPos=position(screen.width,screen.height,0);float petSize=widgetScale(0),cardSize=widgetScale(2);
        if (!hidePopoutGui && popoutPetsVisible && !CosmeticProfile.equipped().isEmpty()
            && mx >= petPos[0] && mx <= petPos[0] + 108*petSize && my >= petPos[1] && my <= petPos[1] + 134*petSize) {
            if (PartyGamesGameState.petEmeraldVisible() && PartyGamesGameState.collectPetEmerald()) return true;
            PartyGamesGameState.interactWithPet(); return true;
        }
        if (hidePopoutGui) return false;
        int buttonX = bingoButtonX(screen.width), buttonY = bingoButtonY(screen.height);
        if (mx >= buttonX && mx < buttonX + gridWidth()*cardSize && my >= buttonY && my < buttonY + 23*cardSize) {
            if (!PartyGamesGameState.claimBingo()) PartyGamesAudio.playInvalidBingo();
            return true;
        }
        // Let players mark called numbers directly on the compact card while chat is open.
        if (!PartyGamesGameState.roundClaimed) {
            int x = cardX(screen.width), y = cardY(screen.height);
            double cardMx=(mx-x)/cardSize,cardMy=(my-y)/cardSize;
            x=6;y=0;mx=cardMx;my=cardMy;
            if (britishCard()) {
                int cellW = 17, cellH = 13;
                for (int ticket = 0; ticket < 3; ticket++) {
                    int gridY = y + gridTop() + ticket * 44;
                    int col = (int) ((mx - x) / cellW);
                    int row = (int) ((my - gridY) / cellH);
                    if (col >= 0 && col < 9 && row >= 0 && row < 3
                        && mx >= x && mx < x + 9 * cellW
                        && my >= gridY && my < gridY + 3 * cellH) {
                        PartyGamesGameState.markCell(ticket, row, col);
                        return true;
                    }
                }
            } else {
                int grid = PartyGamesGameState.mode == PartyGamesGameState.Mode.ARCADE_4X4 ? 4 : 5;
                int cellW = 24, cellH = 21;
                int startY = y + gridTop();
                int col = (int) ((mx - x) / cellW);
                int row = (int) ((my - startY) / cellH);
                if (col >= 0 && col < grid && row >= 0 && row < grid
                    && mx >= x && mx < x + grid * cellW
                    && my >= startY && my < startY + grid * cellH) {
                    PartyGamesGameState.markCell(0, row, col);
                    return true;
                }
            }
        }
        return false;
    }
}
