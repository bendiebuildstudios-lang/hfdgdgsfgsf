package uk.bendiebuildstudios.partygames;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Clickable gallery for checking which image is paired with each recorded call. */
public final class PartyGamesSoundPreviewScreen extends Screen {
    private static final int COLUMNS = 5;
    private static final int ROWS = 4;
    private static final int PAGE_SIZE = COLUMNS * ROWS;
    private final PartyGamesImageTheme.Theme theme;
    private int page;
    private int selectedNumber;

    public PartyGamesSoundPreviewScreen(PartyGamesImageTheme.Theme theme) {
        super(Component.literal("Bingo Sound Preview"));
        this.theme = theme;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        super.extractRenderState(g, mouseX, mouseY, delta);
        int left = Math.max(8, (width - 470) / 2);
        int top = 24;
        int panelRight = Math.min(width - 8, left + 470);
        g.fill(0, 0, width, height, 0xD9000000);
        g.fill(left, top, panelRight, height - 24, 0xF0101825);
        g.fill(left, top, panelRight, top + 3, 0xFFFFD34E);
        g.centeredText(font, Component.literal(theme.displayName().toUpperCase(java.util.Locale.ROOT) + " SOUND PREVIEW"),
            width / 2, top + 10, 0xFFFFE477);
        g.centeredText(font, Component.literal("Click an image to play its linked call"),
            width / 2, top + 25, 0xFFD8E2EF);

        int start = page * PAGE_SIZE;
        int cellW = 88;
        int cellH = 78;
        int gridW = COLUMNS * cellW;
        int gridLeft = (width - gridW) / 2;
        int gridTop = top + 48;
        for (int i = 0; i < PAGE_SIZE; i++) {
            int number = start + i + 1;
            if (number > theme.imageCount()) break;
            int col = i % COLUMNS;
            int row = i / COLUMNS;
            int x = gridLeft + col * cellW;
            int y = gridTop + row * cellH;
            boolean hasSound = PartyGamesAudio.hasImagePreviewSound(theme, number);
            boolean hovered = mouseX >= x && mouseX < x + cellW - 4 && mouseY >= y && mouseY < y + cellH - 4;
            g.fill(x, y, x + cellW - 4, y + cellH - 4, hovered ? 0xFF40536A : 0xFF263447);
            g.blit(theme.textureFor(number), x + 5, y + 4, x + cellW - 9, y + 51, 0.0F, 1.0F, 0.0F, 1.0F);
            g.centeredText(font, Component.literal(number + ". " + theme.imageName(number)),
                x + (cellW - 4) / 2, y + 54, 0xFFFFFFFF);
            g.centeredText(font, Component.literal(hasSound ? "▶ PLAY SOUND" : "NO RECORDING"),
                x + (cellW - 4) / 2, y + 66, hasSound ? 0xFF7CFFA0 : 0xFFFF8585);
            if (!hasSound) g.fill(x + 2, y + 2, x + cellW - 6, y + cellH - 6, 0x33000000);
        }

        int pages = Math.max(1, (theme.imageCount() + PAGE_SIZE - 1) / PAGE_SIZE);
        if (selectedNumber > 0) {
            int captionTop = height - 78;
            g.fill(left + 8, captionTop, panelRight - 8, captionTop + 27, 0xEE080D14);
            g.centeredText(font, Component.literal("PLAYING: " + theme.imageName(selectedNumber)
                + "  •  IMAGE " + selectedNumber), width / 2, captionTop + 3, 0xFFFFD76A);
            String subtitle = PartyGamesCallouts.imageNumber(theme, selectedNumber);
            var lines = font.split(Component.literal("SUBTITLE: " + subtitle), panelRight - left - 28);
            for (int line = 0; line < Math.min(2, lines.size()); line++) {
                g.centeredText(font, lines.get(line), width / 2, captionTop + 14 + line * 9, 0xFFFFFFFF);
            }
        } else {
            g.fill(left + 8, height - 67, panelRight - 8, height - 48, 0xAA080D14);
            g.centeredText(font, Component.literal("Select an image to see its spoken subtitle here."),
                width / 2, height - 61, 0xFFD8E2EF);
        }
        g.centeredText(font, Component.literal("PAGE " + (page + 1) + " / " + pages),
            width / 2, height - 27, 0xFFEAF0F8);
        g.fill(width / 2 - 112, height - 33, width / 2 - 48, height - 13, 0xFF35465A);
        g.centeredText(font, Component.literal("‹ PREVIOUS"), width / 2 - 80, height - 28, 0xFFFFFFFF);
        g.fill(width / 2 + 48, height - 33, width / 2 + 112, height - 13, 0xFF35465A);
        g.centeredText(font, Component.literal("NEXT ›"), width / 2 + 80, height - 28, 0xFFFFFFFF);
        g.fill(panelRight - 25, top + 7, panelRight - 7, top + 25, 0xFF7A3038);
        g.centeredText(font, Component.literal("X"), panelRight - 16, top + 11, 0xFFFFFFFF);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != 0) return super.mouseClicked(event, doubleClick);
        double mx = event.x(), my = event.y();
        int left = Math.max(8, (width - 470) / 2);
        int panelRight = Math.min(width - 8, left + 470);
        int top = 24;
        if (mx >= panelRight - 25 && mx < panelRight - 7 && my >= top + 7 && my < top + 25) {
            Minecraft.getInstance().gui.setScreen(null);
            return true;
        }
        if (my >= height - 33 && my < height - 13) {
            if (mx >= width / 2 - 112 && mx < width / 2 - 48) {
                page = Math.max(0, page - 1);
                return true;
            }
            if (mx >= width / 2 + 48 && mx < width / 2 + 112) {
                int pages = Math.max(1, (theme.imageCount() + PAGE_SIZE - 1) / PAGE_SIZE);
                page = Math.min(pages - 1, page + 1);
                return true;
            }
        }

        int cellW = 88, cellH = 78;
        int gridLeft = (width - COLUMNS * cellW) / 2;
        int gridTop = top + 48;
        if (mx >= gridLeft && mx < gridLeft + COLUMNS * cellW
            && my >= gridTop && my < gridTop + ROWS * cellH) {
            int col = (int)(mx - gridLeft) / cellW;
            int row = (int)(my - gridTop) / cellH;
            int number = page * PAGE_SIZE + row * COLUMNS + col + 1;
            if (number <= theme.imageCount()) {
                if (PartyGamesAudio.hasImagePreviewSound(theme, number)) {
                    selectedNumber = number;
                    PartyGamesAudio.playImagePreview(theme, number);
                } else if (Minecraft.getInstance().player != null) {
                    Minecraft.getInstance().gui.setOverlayMessage(
                        Component.literal("§cNo numbered sound recording is installed for " + theme.imageName(number) + "."), false);
                }
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }
}
