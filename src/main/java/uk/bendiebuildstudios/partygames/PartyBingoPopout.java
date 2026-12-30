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
    private static float petScale=1.0F,playersScale=1.0F,cardScale=1.0F;
    private static int draggingWidget=-1,resizingWidget=-1;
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
    public static void toggle() { enabled = !enabled; }

    private static float widgetScale(int widget){return widget==0?petScale:widget==1?playersScale:cardScale;}
    private static int[] position(int width,int height,int widget,int widgetWidth,int widgetHeight){
        float s=widgetScale(widget);
        int x=widget==0?petX:widget==1?playersX:cardX,y=widget==0?petY:widget==1?playersY:cardY;
        if(x<0)x=widget==0?8:width-Math.round(widgetWidth*s)-(widget==1?28:8);
        if(y<0)y=widget==2?height-Math.round(widgetHeight*s)-28:8;
        x=Math.max(4,Math.min(x,Math.max(4,width-Math.round(widgetWidth*s)-4)));
        y=Math.max(4,Math.min(y,Math.max(4,height-Math.round(widgetHeight*s)-4)));
        if(widget==0){petX=x;petY=y;}else if(widget==1){playersX=x;playersY=y;}else{cardX=x;cardY=y;}
        return new int[]{x,y};
    }

    public static void toggleMinimized() { hidePopoutGui = !hidePopoutGui; saveLayout(); }
    public static boolean hideEntireGui() { return hidePopoutGui; }
    public static boolean hideCountdown() { return hideCountdown; }
    public static boolean hideRecentCalls() { return hideRecentCalls; }
    public static boolean hideSubtitles() { return hideSubtitles; }

    public static void render(GuiGraphicsExtractor g) {
        if (!enabled || !PartyGamesGameState.active || PartyGamesGameState.won) return;
        Minecraft mc = Minecraft.getInstance();
        int w = g.guiWidth(), h = g.guiHeight();
        if (!hidePopoutGui) {
            if (popoutPetsVisible && !CosmeticProfile.equipped().isEmpty()) {
                int[] pos = position(w, h, 0, 108, 134);
                int mx=pos[0]+Math.round(54*petScale),my=pos[1]+Math.round(45*petScale);
                PartyGamesGameScreen.drawPetPreviewScaled(g,mc.font,pos[0],pos[1],mx,my,petScale);
            }
            if (!PartyGamesGameState.hideBingoHeadsForHunger) drawPlayers(g, mc, w, h);
            drawCard(g, mc, w, h);
            drawBingoButton(g, mc, w, h);
            if(popoutSettingsOpen)drawResizeHandles(g,w,h);
        }
        if (!hidePopoutGui) drawRecentCallsAndCaption(g, mc, w);
        g.fill(w - 58, 8, w - 35, 31, CosmeticProfile.hud());
        g.centeredText(mc.font, Component.literal("⚙"), w - 46, 14, 0xFFFFD66B);
        g.fill(w - 31, 8, w - 8, 31, CosmeticProfile.hud());
        g.centeredText(mc.font, Component.literal(hidePopoutGui ? "+" : "X"), w - 19, 14,
            hidePopoutGui ? 0xFF55E88A : 0xFFFF7777);
        if (popoutSettingsOpen) drawSettings(g, mc, w, h);
    }

    private static void drawSettings(GuiGraphicsExtractor g,Minecraft mc,int width,int height){
        int left=Math.max(8,width-250),top=38;
        g.fill(left,top,width-8,top+138,0xF0101828);g.fill(left,top,width-8,top+3,0xFFFFD84D);
        g.text(mc.font,Component.literal("POPOUT SETTINGS"),left+8,top+8,0xFFFFD84D);
        g.text(mc.font,Component.literal("Drag a widget's top bar to move it."),left+8,top+25,0xFFFFFFFF);
        g.text(mc.font,Component.literal("Drag its bottom-right corner to resize."),left+8,top+40,0xFFFFFFFF);
        g.text(mc.font,Component.literal("Hide entire GUI: "+onOff(hidePopoutGui)),left+8,top+61,0xFFFFFFFF);
        g.text(mc.font,Component.literal("Hide 5 recent calls: "+onOff(hideRecentCalls)),left+8,top+78,0xFFFFFFFF);
        g.text(mc.font,Component.literal("Hide subtitles: "+onOff(hideSubtitles)),left+8,top+95,0xFFFFFFFF);
        g.text(mc.font,Component.literal("Hide countdown: "+onOff(hideCountdown)),left+8,top+112,0xFFFFFFFF);
    }
    private static String onOff(boolean value){return value?"ON":"OFF";}
    private static boolean beginWidgetEdit(double x,double y,int width,int height){
        int[][] pos={position(width,height,0,108,134),position(width,height,1,124,88),position(width,height,2,britishCard()?134:118,176)};
        int[] ws={108,124,britishCard()?134:118},hs={134,88,176};
        for(int i=0;i<3;i++){float s=widgetScale(i);int left=pos[i][0],top=pos[i][1],w=Math.round(ws[i]*s),h=Math.round(hs[i]*s);
            if(x>=left+w-12&&x<=left+w+2&&y>=top+h-12&&y<=top+h+2){resizingWidget=i;draggingWidget=-1;return true;}
            if(x>=left&&x<=left+w&&y>=top&&y<=top+13){draggingWidget=i;resizingWidget=-1;return true;}
        }return false;
    }
    private static boolean handleSettingsClick(double x,double y,int width){
        int left=Math.max(8,width-250),top=38;
        if(x<left||x>width-8||y<top+55||y>top+138)return false;
        if(y<top+76)hidePopoutGui=!hidePopoutGui;
        else if(y<top+93)hideRecentCalls=!hideRecentCalls;
        else if(y<top+110)hideSubtitles=!hideSubtitles;
        else hideCountdown=!hideCountdown;
        return true;
    }
    public static boolean handleChatDrag(Screen screen,MouseButtonEvent event,double dx,double dy){
        if(!enabled||!(screen instanceof ChatScreen)||!popoutSettingsOpen||event.button()!=0)return false;
        if(draggingWidget>=0){if(draggingWidget==0){petX+=Math.round(dx);petY+=Math.round(dy);}
            else if(draggingWidget==1){playersX+=Math.round(dx);playersY+=Math.round(dy);}
            else{cardX+=Math.round(dx);cardY+=Math.round(dy);}return true;}
        if(resizingWidget>=0){float s=widgetScale(resizingWidget)+(float)((dx+dy)/180.0);
            s=Math.max(0.65F,Math.min(1.8F,s));if(resizingWidget==0)petScale=s;else if(resizingWidget==1)playersScale=s;else cardScale=s;return true;}
        return false;
    }
    public static boolean handleChatRelease(Screen screen,MouseButtonEvent event){
        if(!(screen instanceof ChatScreen)||event.button()!=0)return false;
        boolean changed=draggingWidget>=0||resizingWidget>=0;draggingWidget=-1;resizingWidget=-1;
        if(changed)saveLayout();return changed;
    }
    private static float safeScale(String value){try{float s=Float.parseFloat(value);return Float.isFinite(s)?Math.max(.65f,Math.min(1.8f,s)):1f;}catch(RuntimeException ex){return 1f;}}
    private static void loadLayout(){
        try{Path file=FabricLoader.getInstance().getConfigDir().resolve("party-games-popout.properties");if(!Files.exists(file))return;
            Properties q=new Properties();try(var in=Files.newInputStream(file)){q.load(in);}
            petX=Integer.parseInt(q.getProperty("petX","-1"));petY=Integer.parseInt(q.getProperty("petY","-1"));
            playersX=Integer.parseInt(q.getProperty("playersX","-1"));playersY=Integer.parseInt(q.getProperty("playersY","-1"));
            cardX=Integer.parseInt(q.getProperty("cardX","-1"));cardY=Integer.parseInt(q.getProperty("cardY","-1"));
            petScale=safeScale(q.getProperty("petScale","1"));playersScale=safeScale(q.getProperty("playersScale","1"));cardScale=safeScale(q.getProperty("cardScale","1"));
        }catch(Exception ignored){}
    }
    private static void saveLayout(){
        try{Path file=FabricLoader.getInstance().getConfigDir().resolve("party-games-popout.properties");Properties q=new Properties();
            q.setProperty("petX",Integer.toString(petX));q.setProperty("petY",Integer.toString(petY));
            q.setProperty("playersX",Integer.toString(playersX));q.setProperty("playersY",Integer.toString(playersY));
            q.setProperty("cardX",Integer.toString(cardX));q.setProperty("cardY",Integer.toString(cardY));
            q.setProperty("petScale",Float.toString(petScale));q.setProperty("playersScale",Float.toString(playersScale));q.setProperty("cardScale",Float.toString(cardScale));
            Files.createDirectories(file.getParent());try(OutputStream out=Files.newOutputStream(file)){q.store(out,"Minecraft Party Games popout layout");}
        }catch(Exception ignored){}
    }

    private static void drawResizeHandles(GuiGraphicsExtractor g,int width,int height){
        int[][] pos={position(width,height,0,108,134),position(width,height,1,124,88),position(width,height,2,britishCard()?134:118,176)};
        int[] ws={108,124,britishCard()?134:118},hs={134,88,176};
        for(int i=0;i<3;i++){float s=widgetScale(i);int x=pos[i][0],y=pos[i][1],w=Math.round(ws[i]*s),h=Math.round(hs[i]*s);
            g.fill(x,y,x+w,y+3,0xFF43C9E8);g.fill(x+w-9,y+h-9,x+w,y+h,0xFFFFD84D);}
    }
    private static void drawRecentCallsAndCaption(GuiGraphicsExtractor g, Minecraft mc, int width) {
        if (!hideRecentCalls) {
            List<Integer> recent = PartyGamesGameState.recentCalls();
            int boxW = 30, gap = 4;
            int stripW = 5 * boxW + 4 * gap;
            int left = (width - stripW) / 2;
            g.fill(left - 6, 5, left + stripW + 6, 32, 0xAA101820);
            for (int i = 0; i < recent.size(); i++) {
                int value = recent.get(i), x = left + i * (boxW + gap);
                g.fill(x, 8, x + boxW, 29, 0xFF252B36);
                if (PartyGamesGameState.mode == PartyGamesGameState.Mode.IMAGE_5X5) {
                    ParkItems.draw(g,value, x + 2, 9, x + boxW - 2, 28,
                        0.0F, 1.0F, 0.0F, 1.0F);
                } else {
                    String label = Integer.toString(value);
                    if (PartyGamesGameState.mode == PartyGamesGameState.Mode.AMERICAN_75) {
                        String letter = value <= 15 ? "B" : value <= 30 ? "I" : value <= 45 ? "N" : value <= 60 ? "G" : "O";
                        label = letter + label;
                    }
                    int colour = 0xFFFFFFFF;
                    if (PartyGamesGameState.mode == PartyGamesGameState.Mode.ARCADE_4X4) {
                        int band = Math.min(3, (value - 1) / 20);
                        int[] colours = {0xFFFF5555, 0xFFFFFF55, 0xFF5599FF, 0xFFFFFFFF};
                        colour = colours[band];
                    }
                    g.centeredText(mc.font, Component.literal(label), x + boxW / 2, 14, colour);
                }
            }
        }
        String caption = PartyGamesAudio.currentCaption();
        if (!hideSubtitles && !caption.isBlank()) {
            int maxWidth = Math.min(460, width - 24);
            StringBuilder line = new StringBuilder();
            List<String> lines = new java.util.ArrayList<>();
            for (String word : caption.split("\\s+")) {
                String candidate = line.isEmpty() ? word : line + " " + word;
                if (mc.font.width(candidate) > maxWidth && !line.isEmpty()) {
                    lines.add(line.toString()); line.setLength(0); line.append(word);
                } else {
                    if (!line.isEmpty()) line.append(' ');
                    line.append(word);
                }
            }
            if (!line.isEmpty()) lines.add(line.toString());
            if (lines.size() > 2) lines = lines.subList(0, 2);
            int y = 36;
            g.fill(width / 2 - maxWidth / 2 - 6, y - 3, width / 2 + maxWidth / 2 + 6,
                y + lines.size() * 10 + 1, 0xBB101820);
            for (int i = 0; i < lines.size(); i++)
                g.centeredText(mc.font, Component.literal(lines.get(i)), width / 2, y + i * 10, 0xFFFFFFFF);
        }
    }

    private static void drawPlayers(GuiGraphicsExtractor g, Minecraft mc, int width, int height) {
        if (!popoutPlayersVisible) return;
        List<PartyGamesRelayClient.Player> party = PartyGamesGameScreen.displayPlayers();
        int count = Math.min(5, Math.max(5, party.size()));
        int[] pos=position(width,height,1,124,23+count*13);
        g.pose().pushMatrix();g.pose().translate(pos[0],pos[1]);g.pose().scale(playersScale,playersScale);
        g.fill(0,0,124,23+count*13,0xCC101820);g.fill(0,0,124,3,0xFFE34B59);
        g.centeredText(mc.font,Component.literal("PLAYERS ("+party.size()+")"),62,7,0xFFFF7777);
        String[] examples={"Alex","Sam","Jordan","Taylor","Morgan"};
        for(int i=0;i<count;i++){String name=i<party.size()?party.get(i).name():examples[i]+" (preview)";g.text(mc.font,Component.literal(name),6,21+i*13,0xFFFFFFFF);}
        g.pose().popMatrix();
    }

    private static boolean britishCard() { return PartyGamesGameState.mode == PartyGamesGameState.Mode.BRITISH_90; }
    private static int cardX(int width) { return position(width, Minecraft.getInstance().getWindow().getGuiScaledHeight(), 2, britishCard() ? 134 : 118, 176)[0]; }
    private static int cardY(int height) { return position(Minecraft.getInstance().getWindow().getGuiScaledWidth(), height, 2, britishCard() ? 134 : 118, 176)[1]; }
    private static int cardContentHeight() {
        return britishCard() ? 124
            : (PartyGamesGameState.mode == PartyGamesGameState.Mode.ARCADE_4X4 ? 4 : 5) * (PartyGamesGameState.mode == PartyGamesGameState.Mode.ARCADE_4X4 ? 19 : 19) + 22;
    }
    private static int bingoButtonX(int width){int cols=britishCard()?9:(PartyGamesGameState.mode==PartyGamesGameState.Mode.ARCADE_4X4?4:5);int cw=britishCard()?14:22;return cardX(width)+Math.round(((cols*cw-68)/2.0F)*cardScale);}
    private static int bingoButtonY(int height){return cardY(height)+Math.round((cardContentHeight()+5)*cardScale);}
    private static void drawBingoButton(GuiGraphicsExtractor g,Minecraft mc,int width,int height){
        float s=cardScale;int x=bingoButtonX(width),y=bingoButtonY(height);
        g.fill(x,y,x+Math.round(68*s),y+Math.round(17*s),0xFFFFD83D);
        g.fill(x+Math.round(2*s),y+Math.round(2*s),x+Math.round(66*s),y+Math.round(15*s),0xFFFFEE86);
        g.centeredText(mc.font,Component.literal("BINGO!"),x+Math.round(34*s),y+Math.round(5*s),0xFF17202A);
    }

    private static void drawCard(GuiGraphicsExtractor g,Minecraft mc,int width,int height){
        int[] pos=position(width,height,2,britishCard()?134:118,176);
        g.pose().pushMatrix();g.pose().translate(pos[0],pos[1]);g.pose().scale(cardScale,cardScale);
        int x=0,y=0;
        boolean british = britishCard();
        int rows = british ? 9 : (PartyGamesGameState.mode == PartyGamesGameState.Mode.ARCADE_4X4 ? 4 : 5);
        int cols = british ? 9 : rows;
        int cellW = british ? 14 : 22;
        int cellH = british ? 11 : 19;
        int cardH = british ? 124 : cols * cellH + 22;
        List<PartyGamesGameState.WinnerCard> winners = PartyGamesGameState.winnerCardsForStage(PartyGamesGameState.roundStage);
        int winnerIndex = winners.isEmpty() ? 0 : (int)((System.currentTimeMillis() / 4000L) % winners.size());
        PartyGamesGameState.WinnerCard winner = PartyGamesGameState.roundClaimed && !winners.isEmpty() ? winners.get(winnerIndex) : null;
        int[][][] shownCards = winner == null ? PartyGamesGameState.cards : winner.cards();
        boolean[][][] shownMarks = winner == null ? PartyGamesGameState.markedCards : winner.marks();
        String winnerId = winner == null ? "" : winner.playerId().isBlank() ? "LOCAL" : winner.playerId();
        String heading = winner == null ? "MY CARD • " + PartyGamesGameState.stageName().replace("WIN: ", "") : "WINNER ID: " + winnerId;
        g.fill(x - 4, y - 4, x + cols * cellW + 4, y + cardH, 0xE6101820);
        g.fill(x - 4, y - 4, x + cols * cellW + 4, y - 1, 0xFF45D878);
        g.centeredText(mc.font, Component.literal(heading), x + cols * cellW / 2, y + 2, 0xFF8CFFAA);
        boolean blink = ((System.currentTimeMillis() / 350L) & 1L) == 0L;
        int[][] winning = winner == null ? null : shownCards[0];
        if (british) {
            for (int t = 0; t < 3; t++) {
                int sy = y + 17 + t * 35;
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
                    if (n > 0) g.centeredText(mc.font, Component.literal(Integer.toString(n)), cx + cellW / 2, cy + 1, 0xFFFFFFFF);
                    if (!marked && calledOutsideRecent) drawCallOutline(g, cx, cy, cellW - 1, cellH - 1);
                    if (winner != null && blink && isWinningSquare(shownCards, shownMarks, t, r, c)) drawRedOutline(g, cx, cy, cellW - 1, cellH - 1);
                }
            }
        } else {
            for (int r = 0; r < rows; r++) for (int c = 0; c < cols; c++) {
                int n = shownCards[0][r][c];
                int cx = x + c * cellW, cy = y + 17 + r * cellH;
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
                if (PartyGamesGameState.mode != PartyGamesGameState.Mode.IMAGE_5X5
                    && !marked && calledOutsideRecent) drawCallOutline(g, cx, cy, cellW - 1, cellH - 1);
                boolean highlight = winner != null && isWinningSquare(shownCards, shownMarks, 0, r, c);
                if ((highlight && blink) || (winner == null && PartyGamesGameState.roundStage == 1 && PartyGamesGameState.winningPattern[r][c])) drawPatternOutline(g, cx, cy, cellW - 1, cellH - 1);
            }
        }
        if (winner != null) {
            g.centeredText(mc.font, Component.literal(PartyGamesGameState.stageName().replace("WIN: ", "") + " WINNING CARD"),
                x + cols * cellW / 2, y + cardH - 10, 0xFFFF7777);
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
        if (mx >= screen.width-58 && mx <= screen.width-35 && my >= 8 && my <= 31) {
            popoutSettingsOpen = !popoutSettingsOpen;
            return true;
        }
        if (popoutSettingsOpen && beginWidgetEdit(mx,my,screen.width,screen.height)) return true;
        if (popoutSettingsOpen && handleSettingsClick(mx, my, screen.width)) return true;
        if (mx >= screen.width-31 && mx <= screen.width-8 && my >= 8 && my <= 31) {
            hidePopoutGui = !hidePopoutGui;
            saveLayout();
            return true;
        }
        int[] petPos = position(screen.width, screen.height, 0, 108, 134);
        if (!hidePopoutGui && popoutPetsVisible && !CosmeticProfile.equipped().isEmpty()
            && mx >= petPos[0] && mx <= petPos[0] + 108*petScale && my >= petPos[1] && my <= petPos[1] + 134*petScale) {
            if (PartyGamesGameState.petEmeraldVisible() && PartyGamesGameState.collectPetEmerald()) return true;
            PartyGamesGameState.interactWithPet(); return true;
        }
        if (hidePopoutGui) return false;
        int buttonX = bingoButtonX(screen.width), buttonY = bingoButtonY(screen.height);
        if (mx >= buttonX && mx < buttonX + 68*cardScale && my >= buttonY && my < buttonY + 17*cardScale) {
            if (!PartyGamesGameState.claimBingo()) PartyGamesAudio.playInvalidBingo();
            return true;
        }
        // Let players mark called numbers directly on the compact card while chat is open.
        if (!PartyGamesGameState.roundClaimed) {
            int x = cardX(screen.width), y = cardY(screen.height);
            double cardMx=(mx-x)/cardScale,cardMy=(my-y)/cardScale;
            x=0;y=0;mx=cardMx;my=cardMy;
            if (britishCard()) {
                int cellW = 14, cellH = 11;
                for (int ticket = 0; ticket < 3; ticket++) {
                    int gridY = y + 17 + ticket * 35;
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
                int cellW = 22, cellH = 19;
                int startY = y + 17;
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
