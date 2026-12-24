package uk.bendiebuildstudios.partygames;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Compact Bingo card and corner widgets. Card marking is deliberately enabled only while chat is open. */
public final class PartyBingoPopout {
    private static boolean enabled;
    private PartyBingoPopout() {}

    public static boolean enabled() { return enabled; }
    public static void toggle() { enabled = !enabled; }

    public static void render(GuiGraphicsExtractor g) {
        if (!enabled || !PartyGamesGameState.active) return;
        Minecraft mc = Minecraft.getInstance();
        int w = g.guiWidth(), h = g.guiHeight();
        drawPet(g, mc);
        drawPlayers(g, mc, w);
        drawBingoButton(g, mc, w, h);
        drawCard(g, mc, w, h);
        if (mc.gui.screen() instanceof ChatScreen) {
            g.centeredText(mc.font, Component.literal("CLICK CARD TO MARK"), w - 76, h - 139, 0xFFB9FFC8);
        }
    }

    private static void drawPet(GuiGraphicsExtractor g, Minecraft mc) {
        if (CosmeticProfile.equipped().isEmpty()) return;
        g.fill(8, 8, 78, 65, 0xCC101820);
        g.fill(8, 8, 78, 11, 0xFF55D98B);
        g.centeredText(mc.font, Component.literal("PET"), 43, 15, 0xFFFFFFFF);
        int body = switch (CosmeticProfile.equipped()) {
            case "toy_duck" -> 0xFFFFD83D; case "mini_bee" -> 0xFFFFC928;
            case "slime" -> 0xFF59D98E; case "enderman" -> 0xFF3B286C;
            case "ender_dragon" -> 0xFF5C3D91; default -> 0xFFB8B8B8;
        };
        g.fill(28, 31, 58, 50, body);
        g.fill(49, 26, 64, 43, body);
        g.fill(53, 32, 56, 35, 0xFF20264D);
        g.fill(61, 37, 66, 40, 0xFF303A70);
        g.centeredText(mc.font, Component.literal(CosmeticProfile.equipped().replace('_',' ').toUpperCase()), 43, 53, 0xFFFFFFFF);
    }

    private static void drawPlayers(GuiGraphicsExtractor g, Minecraft mc, int width) {
        List<PartyMinigameState.PlayerState> gamePlayers = PartyMinigameState.players();
        List<PartyGamesRelayClient.Player> party = PartyGamesRelayClient.players();
        int count = Math.min(6, !gamePlayers.isEmpty() ? gamePlayers.size() : party.size());
        int left = width - 132, top = 8;
        g.fill(left, top, width - 8, top + 23 + count * 13, 0xCC101820);
        g.fill(left, top, width - 8, top + 3, 0xFFE34B59);
        g.centeredText(mc.font, Component.literal("PLAYERS (" + (!gamePlayers.isEmpty() ? gamePlayers.size() : party.size()) + ")"),
            left + 62, top + 7, 0xFFFF7777);
        for (int i = 0; i < count; i++) {
            String name = !gamePlayers.isEmpty() ? gamePlayers.get(i).name : party.get(i).name();
            g.text(mc.font, Component.literal(name), left + 6, top + 21 + i * 13, 0xFFFFFFFF);
        }
    }

    private static boolean britishCard() { return PartyGamesGameState.mode == PartyGamesGameState.Mode.BRITISH_90; }
    private static int cardX(int width) { return width - (britishCard() ? 144 : 132); }
    private static int cardY(int height) { return height - 140; }
    private static int bingoButtonX(int width) { return width - 116; }
    private static int bingoButtonY(int height) { return height - 168; }

    private static void drawBingoButton(GuiGraphicsExtractor g, Minecraft mc, int width, int height) {
        int x = bingoButtonX(width), y = bingoButtonY(height);
        g.fill(x, y, x + 104, y + 24, 0xFFFFD83D);
        g.fill(x + 2, y + 2, x + 102, y + 22, 0xFFFFEE86);
        g.centeredText(mc.font, Component.literal("BINGO!"), x + 52, y + 7, 0xFF17202A);
    }

    private static void drawCard(GuiGraphicsExtractor g, Minecraft mc, int width, int height) {
        int x = cardX(width), y = cardY(height);
        boolean british = britishCard();
        int rows = british ? 9 : (PartyGamesGameState.mode == PartyGamesGameState.Mode.ARCADE_4X4 ? 4 : 5);
        int cols = british ? 9 : rows;
        int cellW = british ? 14 : 22;
        int cellH = british ? 11 : 19;
        int cardH = british ? 124 : cols * cellH + 22;
        g.fill(x - 4, y - 4, x + cols * cellW + 4, y + cardH, 0xE6101820);
        g.fill(x - 4, y - 4, x + cols * cellW + 4, y - 1, 0xFF45D878);
        g.centeredText(mc.font, Component.literal("MY BINGO CARD"), x + cols * cellW / 2, y + 2, 0xFF8CFFAA);
        if (british) {
            for (int t = 0; t < 3; t++) {
                int sy = y + 17 + t * 35;
                for (int r = 0; r < 3; r++) for (int c = 0; c < 9; c++) {
                    int n = PartyGamesGameState.cards[t][r][c];
                    int cx = x + c * cellW, cy = sy + r * cellH;
                    boolean marked = PartyGamesGameState.markedCards[t][r][c];
                    int colour = marked ? CosmeticProfile.markColour() : n > 0 && PartyGamesGameState.called.contains(n) ? 0xFF8A7334 : 0xFF263342;
                    g.fill(cx, cy, cx + cellW - 1, cy + cellH - 1, colour);
                    if (n > 0) g.centeredText(mc.font, Component.literal(Integer.toString(n)), cx + cellW / 2, cy + 1, 0xFFFFFFFF);
                }
            }
        } else {
            for (int r = 0; r < rows; r++) for (int c = 0; c < cols; c++) {
                int n = PartyGamesGameState.cards[0][r][c];
                int cx = x + c * cellW, cy = y + 17 + r * cellH;
                boolean marked = PartyGamesGameState.markedCards[0][r][c];
                int colour = marked ? CosmeticProfile.markColour() : n > 0 && PartyGamesGameState.called.contains(n) ? 0xFF8A7334 : 0xFF263342;
                g.fill(cx, cy, cx + cellW - 1, cy + cellH - 1, colour);
                if (PartyGamesGameState.mode == PartyGamesGameState.Mode.IMAGE_5X5 && n > 0) {
                    g.blit(PartyGamesGameState.imageTheme.textureFor(n), cx + 1, cy + 1, cx + cellW - 2, cy + cellH - 2,
                        0.0F, 1.0F, 0.0F, 1.0F);
                } else if (n > 0) {
                    g.centeredText(mc.font, Component.literal(Integer.toString(n)), cx + cellW / 2, cy + 4, 0xFFFFFFFF);
                } else {
                    g.centeredText(mc.font, Component.literal("FREE"), cx + cellW / 2, cy + 4, 0xFFFFFFFF);
                }
            }
        }
    }

    /** Called by the screen mouse event; returns true only for a click on the compact card. */
    public static boolean handleChatClick(Screen screen, MouseButtonEvent event) {
        if (!enabled || !(screen instanceof ChatScreen) || event.button() != 0 || !PartyGamesGameState.active || PartyGamesGameState.won)
            return false;
        double mx = event.x(), my = event.y();
        int buttonX = bingoButtonX(screen.width), buttonY = bingoButtonY(screen.height);
        if (mx >= buttonX && mx < buttonX + 104 && my >= buttonY && my < buttonY + 24) {
            if (!PartyGamesGameState.claimBingo()) PartyGamesAudio.playInvalidBingo();
            return true;
        }
        int width = screen.width, height = screen.height;
        int x = cardX(width), y = cardY(height);
        boolean british = britishCard();
        int rows = british ? 9 : (PartyGamesGameState.mode == PartyGamesGameState.Mode.ARCADE_4X4 ? 4 : 5);
        int cols = british ? 9 : rows;
        int cellW = british ? 14 : 22, cellH = british ? 11 : 19;
        if (mx < x || mx >= x + cols * cellW || my < y + 17) return false;
        int col = (int)((mx - x) / cellW);
        if (british) {
            int ticket = (int)((my - y - 17) / 30);
            int row = (int)(((my - y - 17) % 30) / cellH);
            if (ticket < 0 || ticket >= 3 || row < 0 || row >= 3) return false;
            PartyGamesGameState.markCell(ticket, row, col);
            return true;
        }
        int row = (int)((my - y - 17) / cellH);
        if (row < 0 || row >= rows) return false;
        PartyGamesGameState.markCell(0, row, col);
        return true;
    }
}
