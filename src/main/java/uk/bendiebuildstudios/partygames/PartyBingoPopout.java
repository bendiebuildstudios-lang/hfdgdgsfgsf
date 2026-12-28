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
    private static boolean popoutPlayersVisible = true, popoutPetsVisible = true;
    private static boolean mainPlayersVisible = true, mainPetsVisible = true, mainSettingsOpen;
    private static boolean popoutSettingsOpen, hidePopoutGui, hideRecentCalls, hideCountdown;
    private static int petPosition, playersPosition, cardPosition;
    private static String selectedPosition = "PET";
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

    private static int[] position(int width, int height, int widget, int widgetWidth, int widgetHeight) {
        int choice = widget == 0 ? petPosition : widget == 1 ? playersPosition : cardPosition;
        return switch (choice) {
            case 1 -> new int[]{8, widget == 0 ? 8 : 42};
            case 2 -> new int[]{Math.max(8, (width - widgetWidth) / 2), widget == 0 ? 8 : 42};
            case 3 -> new int[]{8, Math.max(8, height - widgetHeight - 8)};
            default -> widget == 0 ? new int[]{8, 8}
                : widget == 1 ? new int[]{width - widgetWidth - 8, 8}
                : new int[]{width - widgetWidth - 8, height - widgetHeight - 28};
        };
    }

    public static boolean hideCountdown() { return hideCountdown; }
    public static boolean hideRecentCalls() { return hideRecentCalls; }

    public static void render(GuiGraphicsExtractor g) {
        if (!enabled || !PartyGamesGameState.active || PartyGamesGameState.won) return;
        Minecraft mc = Minecraft.getInstance();
        int w = g.guiWidth(), h = g.guiHeight();
        if (!hidePopoutGui) {
            if (popoutPetsVisible && !CosmeticProfile.equipped().isEmpty()) {
                int[] pos = position(w, h, 0, 108, 134);
                PartyGamesGameScreen.drawPetPreview(g, mc.font, pos[0], pos[1], (int) mc.mouseHandler.xpos(), (int) mc.mouseHandler.ypos());
            }
            drawPlayers(g, mc, w, h);
            drawCard(g, mc, w, h);
            drawBingoButton(g, mc, w, h);
        }
        if (!hidePopoutGui && !hideRecentCalls) drawRecentCallsAndCaption(g, mc, w);
        g.fill(w - 58, 8, w - 35, 31, 0xDD101820);
        g.centeredText(mc.font, Component.literal("⚙"), w - 46, 14, 0xFFFFD66B);
        g.fill(w - 31, 8, w - 8, 31, 0xDD101820);
        g.centeredText(mc.font, Component.literal("+"), w - 19, 14, 0xFF55E88A);
        if (popoutSettingsOpen) drawSettings(g, mc, w, h);
    }

    private static void drawSettings(GuiGraphicsExtractor g, Minecraft mc, int width, int height) {
        int left = Math.max(8, width - 238), top = 38;
        g.fill(left, top, width - 8, top + 142, 0xF0101828);
        g.fill(left, top, width - 8, top + 3, 0xFFFFD84D);
        g.text(mc.font, Component.literal("POPOUT SETTINGS"), left + 8, top + 8, 0xFFFFD84D);
        g.text(mc.font, Component.literal("Move: " + selectedPosition + "  [click row]"), left + 8, top + 24, 0xFFFFFFFF);
        g.text(mc.font, Component.literal("Pet location: " + locationName(petPosition)), left + 8, top + 42, 0xFFFFFFFF);
        g.text(mc.font, Component.literal("Players location: " + locationName(playersPosition)), left + 8, top + 58, 0xFFFFFFFF);
        g.text(mc.font, Component.literal("Card location: " + locationName(cardPosition)), left + 8, top + 74, 0xFFFFFFFF);
        g.text(mc.font, Component.literal("Hide entire GUI: " + onOff(hidePopoutGui)), left + 8, top + 91, 0xFFFFFFFF);
        g.text(mc.font, Component.literal("Hide 5 recent calls: " + onOff(hideRecentCalls)), left + 8, top + 107, 0xFFFFFFFF);
        g.text(mc.font, Component.literal("Hide countdown: " + onOff(hideCountdown)), left + 8, top + 123, 0xFFFFFFFF);
    }

    private static String onOff(boolean value) { return value ? "ON" : "OFF"; }
    private static String locationName(int value) {
        return switch (value) { case 1 -> "TOP LEFT"; case 2 -> "TOP CENTRE"; case 3 -> "BOTTOM LEFT"; default -> "DEFAULT"; };
    }

    private static boolean handleSettingsClick(double x, double y, int width) {
        int left = Math.max(8, width - 238), top = 38;
        if (x < left || x > width - 8 || y < top || y > top + 142) return false;
        if (y < top + 41) return true;
        if (y < top + 57) { petPosition = (petPosition + 1) % 4; selectedPosition = "PET"; }
        else if (y < top + 73) { playersPosition = (playersPosition + 1) % 4; selectedPosition = "PLAYERS"; }
        else if (y < top + 89) { cardPosition = (cardPosition + 1) % 4; selectedPosition = "CARD"; }
        else if (y < top + 105) hidePopoutGui = !hidePopoutGui;
        else if (y < top + 121) hideRecentCalls = !hideRecentCalls;
        else hideCountdown = !hideCountdown;
        return true;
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

    private static void drawPlayers(GuiGraphicsExtractor g, Minecraft mc, int width, int height) {
        if (!popoutPlayersVisible) return;
        List<PartyGamesRelayClient.Player> party = PartyGamesGameScreen.displayPlayers();
        int count = Math.min(5, Math.max(5, party.size()));
        int[] pos = position(width, height, 1, 124, 23 + count * 13);
        int left = pos[0], top = pos[1];
        g.fill(left, top, width - 8, top + 23 + count * 13, 0xCC101820);
        g.fill(left, top, width - 8, top + 3, 0xFFE34B59);
        g.centeredText(mc.font, Component.literal("PLAYERS (" + party.size() + ")"),
            left + 62, top + 7, 0xFFFF7777);
        String[] examples = {"Alex", "Sam", "Jordan", "Taylor", "Morgan"};
        for (int i = 0; i < count; i++) {
            String name = i < party.size() ? party.get(i).name() : examples[i] + " (preview)";
            g.text(mc.font, Component.literal(name), left + 6, top + 21 + i * 13, 0xFFFFFFFF);
        }
    }

    private static boolean britishCard() { return PartyGamesGameState.mode == PartyGamesGameState.Mode.BRITISH_90; }
    private static int cardX(int width) { return position(width, Minecraft.getInstance().getWindow().getGuiScaledHeight(), 2, britishCard() ? 144 : 132, 176)[0]; }
    private static int cardY(int height) { return position(Minecraft.getInstance().getWindow().getGuiScaledWidth(), height, 2, britishCard() ? 144 : 132, 176)[1]; }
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
        if (popoutSettingsOpen && handleSettingsClick(mx, my, screen.width)) return true;
        if (mx >= screen.width-31 && mx <= screen.width-8 && my >= 8 && my <= 31) {
            Minecraft.getInstance().gui.setScreen(new PartyGamesGameScreen());
            return true;
        }
        int[] petPos = position(screen.width, screen.height, 0, 108, 134);
        if (!hidePopoutGui && popoutPetsVisible && !CosmeticProfile.equipped().isEmpty()
            && mx >= petPos[0] && mx <= petPos[0] + 108 && my >= petPos[1] && my <= petPos[1] + 134) {
            if (PartyGamesGameState.petEmeraldVisible() && PartyGamesGameState.collectPetEmerald()) return true;
            PartyGamesGameState.interactWithPet(); return true;
        }
        if (hidePopoutGui) return false;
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
