package uk.bendiebuildstudios.partygames;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Compact Bingo card and corner widgets. Card marking is enabled while chat is open. */
public final class PartyBingoPopout {
    private static boolean enabled;
    private static boolean popoutPlayersVisible = true, popoutPetsVisible = true, popoutSettingsOpen;
    private static boolean mainPlayersVisible = true, mainPetsVisible = true, mainSettingsOpen;
    private static boolean mainCardVisible = true;
    public static boolean mainCardVisible() { return mainCardVisible; }
    public static void toggleMainCard() { mainCardVisible = !mainCardVisible; }
    public static void drawMainCardToggle(GuiGraphicsExtractor g, Minecraft mc, int width, int height) {
        String symbol = mainCardVisible ? "−" : "+";
        g.fill(width - 28, 62, width - 8, 82, 0xDD101820);
        g.centeredText(mc.font, Component.literal(symbol), width - 18, 66, 0xFFFFFFFF);
        if (mainCardVisible) {
            int cardRight = width / 2 + 126;
            g.fill(cardRight - 18, 88, cardRight, 106, 0xDD101820);
            g.centeredText(mc.font, Component.literal("−"), cardRight - 9, 91, 0xFFFFFFFF);
        } else {
            g.fill(width / 2 + 104, 88, width / 2 + 126, 110, 0xDD101820);
            g.centeredText(mc.font, Component.literal("+"), width / 2 + 115, 92, 0xFF55E88A);
        }
    }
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

    public static void render(GuiGraphicsExtractor g) {
        if (!enabled || !PartyGamesGameState.active || PartyGamesGameState.won) return;
        Minecraft mc = Minecraft.getInstance();
        int w = g.guiWidth(), h = g.guiHeight();
        if (popoutPetsVisible && !CosmeticProfile.equipped().isEmpty()) PartyGamesGameScreen.drawPetPreview(g, mc.font, 8, 8, (int) mc.mouseHandler.xpos(), (int) mc.mouseHandler.ypos());
        drawPlayers(g, mc, w);
        drawRecentCallsAndCaption(g, mc, w);
        g.fill(w - 31, 8, w - 8, 31, 0xDD101820);
        g.centeredText(mc.font, Component.literal("+"), w - 19, 14, 0xFF55E88A);
        g.text(mc.font, Component.literal("⚙"), w - 43, 15, 0xFFFFD66B);
        if (popoutSettingsOpen) {
            int left=w-132;
            g.fill(left,35,w-8,78,0xEE101820);
            g.text(mc.font,Component.literal("Players: "+(popoutPlayersVisible?"ON":"OFF")),left+7,41,0xFFFFFFFF);
            g.text(mc.font,Component.literal("Pets: "+(popoutPetsVisible?"ON":"OFF")),left+7,59,0xFFFFFFFF);
        }
        drawCard(g, mc, w, h);
        drawBingoButton(g, mc, w, h);
    }

    private static void drawRecentCallsAndCaption(GuiGraphicsExtractor g, Minecraft mc, int width) {
        List<Integer> recent = PartyGamesGameState.recentCalls();
        int boxW = 30, gap = 4;
        int stripW = 5 * boxW + 4 * gap;
        int left = (width - stripW) / 2;
        g.fill(left - 6, 5, left + stripW + 6, 32, 0xAA101820);
        for (int i = 0; i < recent.size(); i++) {
            int value = recent.get(i), x = left + i * (boxW + gap);
            g.fill(x, 8, x + boxW, 29, 0xFF252B36);
            if (PartyGamesGameState.mode == PartyGamesGameState.Mode.IMAGE_5X5) {
                g.blit(PartyGamesGameState.imageTheme.textureFor(value), x + 2, 9, x + boxW - 2, 28,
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
        String caption = PartyGamesAudio.currentCaption();
        if (!caption.isBlank()) {
            int maxWidth = Math.min(520, width - 24);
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

    private static void drawPlayers(GuiGraphicsExtractor g, Minecraft mc, int width) {
        if (!popoutPlayersVisible) return;
        List<PartyGamesRelayClient.Player> party = PartyGamesGameScreen.displayPlayers();
        int count = Math.min(6, party.size());
        int left = width - 132, top = 8;
        g.fill(left, top, width - 8, top + 23 + count * 13, 0xCC101820);
        g.fill(left, top, width - 8, top + 3, 0xFFE34B59);
        g.centeredText(mc.font, Component.literal("PLAYERS (" + party.size() + ")"),
            left + 62, top + 7, 0xFFFF7777);
        for (int i = 0; i < count; i++) {
            String name = party.get(i).name();
            g.text(mc.font, Component.literal(name), left + 6, top + 21 + i * 13, 0xFFFFFFFF);
        }
    }

    private static boolean britishCard() { return PartyGamesGameState.mode == PartyGamesGameState.Mode.BRITISH_90; }
    private static int cardX(int width) { return width - (britishCard() ? 144 : 132); }
    private static int cardY(int height) { return height - (britishCard() ? 154 : 156); }
    private static int cardContentHeight() {
        return britishCard() ? 124
            : (PartyGamesGameState.mode == PartyGamesGameState.Mode.ARCADE_4X4 ? 4 : 5) * (PartyGamesGameState.mode == PartyGamesGameState.Mode.ARCADE_4X4 ? 19 : 19) + 22;
    }
    private static int bingoButtonX(int width) {
        int cols = britishCard() ? 9 : (PartyGamesGameState.mode == PartyGamesGameState.Mode.ARCADE_4X4 ? 4 : 5);
        int cellW = britishCard() ? 14 : 22;
        int cardLeft = cardX(width);
        int cardWidth = cols * cellW;
        return cardLeft + (cardWidth - 68) / 2;
    }
    private static int bingoButtonY(int height) { return cardY(height) + cardContentHeight() + 5; }

    private static void drawBingoButton(GuiGraphicsExtractor g, Minecraft mc, int width, int height) {
        int x = bingoButtonX(width), y = bingoButtonY(height);
        g.fill(x, y, x + 68, y + 17, 0xFFFFD83D);
        g.fill(x + 2, y + 2, x + 66, y + 15, 0xFFFFEE86);
        g.centeredText(mc.font, Component.literal("BINGO!"), x + 34, y + 5, 0xFF17202A);
    }

    private static void drawCard(GuiGraphicsExtractor g, Minecraft mc, int width, int height) {
        int x = cardX(width), y = cardY(height);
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
        String winnerName = winner == null ? "" : winner.playerId().isBlank() ? "YOU" : PartyGamesRelayClient.playerName(winner.playerId());
        String heading = winner == null ? "MY CARD • " + PartyGamesGameState.stageName().replace("WIN: ", "") : "WINNER " + (winnerIndex + 1) + "/" + winners.size() + ": " + winnerName;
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
                    g.blit(PartyGamesGameState.imageTheme.textureFor(n), cx + 1, cy + 1, cx + cellW - 2, cy + cellH - 2,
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
    }

    public static boolean isWinningSquare(int[][][] cards, boolean[][][] marks, int ticket, int row, int col) {
        int stage = PartyGamesGameState.roundStage;
        int number = cards[ticket][row][col];
        if (number <= 0) return false;
        if (stage >= 2) return true;
        if (stage == 1 && PartyGamesGameState.mode != PartyGamesGameState.Mode.BRITISH_90)
            return PartyGamesGameState.winningPattern[row][col];
        if (stage == 1 || stage == 0) {
            boolean rowComplete = true;
            for (int c = 0; c < PartyGamesGameState.columns(); c++) {
                if (cards[ticket][row][c] > 0 && !marks[ticket][row][c]) rowComplete = false;
            }
            if (rowComplete) return true;
            if (PartyGamesGameState.mode == PartyGamesGameState.Mode.BRITISH_90) return false;
            boolean colComplete = true;
            for (int r = 0; r < PartyGamesGameState.rows(); r++) {
                if (cards[ticket][r][col] > 0 && !marks[ticket][r][col]) colComplete = false;
            }
            if (colComplete) return true;
            if (row == col) {
                boolean diagonal = true;
                for (int i = 0; i < PartyGamesGameState.rows(); i++)
                    if (cards[ticket][i][i] > 0 && !marks[ticket][i][i]) diagonal = false;
                if (diagonal) return true;
            }
            if (row + col == PartyGamesGameState.columns() - 1) {
                boolean diagonal = true;
                for (int i = 0; i < PartyGamesGameState.rows(); i++) {
                    int j = PartyGamesGameState.columns() - 1 - i;
                    if (cards[ticket][i][j] > 0 && !marks[ticket][i][j]) diagonal = false;
                }
                if (diagonal) return true;
            }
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
        if (mx >= screen.width-31 && mx <= screen.width-8 && my >= 8 && my <= 31) {
            Minecraft.getInstance().gui.setScreen(new PartyGamesGameScreen());
            return true;
        }
        if (mx >= screen.width-48 && mx <= screen.width-28 && my >= 13 && my <= 31) { popoutSettingsOpen=!popoutSettingsOpen; return true; }
        if (popoutSettingsOpen && mx >= screen.width-132 && mx <= screen.width-8 && my >= 35 && my <= 78) {
            if (my < 56) popoutPlayersVisible=!popoutPlayersVisible; else popoutPetsVisible=!popoutPetsVisible;
            return true;
        }
        if (popoutPlayersVisible && mx >= screen.width-30 && mx <= screen.width-8 && my >= 13 && my <= 31) { popoutPlayersVisible=false; return true; }
        if (popoutPetsVisible && !CosmeticProfile.equipped().isEmpty() && mx >= 8 && mx <= 116 && my >= 8 && my <= 142) {
            if (mx >= 82 && mx <= 98 && my >= 80 && my <= 96 && PartyGamesGameState.collectPetEmerald()) return true;
            PartyGamesGameState.interactWithPet(); return true;
        }
        int buttonX = bingoButtonX(screen.width), buttonY = bingoButtonY(screen.height);
        if (mx >= buttonX && mx < buttonX + 68 && my >= buttonY && my < buttonY + 17) {
            if (!PartyGamesGameState.claimBingo()) PartyGamesAudio.playInvalidBingo();
            return true;
        }
        // Let players mark called numbers directly on the compact card while chat is open.
        if (!PartyGamesGameState.roundClaimed) {
            int x = cardX(screen.width), y = cardY(screen.height);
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
