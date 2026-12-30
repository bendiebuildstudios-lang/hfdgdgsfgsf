package uk.bendiebuildstudios.partygames;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * Full-screen, image-only test gallery. Every image is visible at once;
 * clicking a tile plays only that image's linked numbered voice clip.
 */
public final class PartyGamesSoundPreviewScreen extends Screen {
    private final PartyGamesImageTheme.Theme theme;
    private int columns;
    private int rows;
    private int cellWidth;
    private int cellHeight;

    public PartyGamesSoundPreviewScreen(PartyGamesImageTheme.Theme theme) {
        super(Component.literal("Image Test"));
        this.theme = theme;
    }

    @Override public void removed(){PartyGamesAudio.stopNumberCall();super.removed();}

    private void layout() {
        int count = Math.max(1,theme.imageCount());
        columns = Math.max(1, (int)Math.ceil(Math.sqrt(count * (width / (double)Math.max(1, height)))));
        columns = Math.min(columns, Math.max(1, width / 48));
        rows = (count + columns - 1) / columns;
        cellWidth = Math.max(1, width / columns);
        cellHeight = Math.max(1, height / rows);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        super.extractRenderState(g, mouseX, mouseY, delta);
        layout();

        // No title, announcer, menu, navigation, or game HUD: only the photos
        // and their own sound/subtitle labels are drawn.
        g.fill(0, 0, width, height, 0xFF080B10);
        for (int number = 1; number <= theme.imageCount(); number++) {
            int index = number - 1;
            int col = index % columns;
            int row = index / columns;
            int x = col * cellWidth;
            int y = row * cellHeight;
            int right = col == columns - 1 ? width : x + cellWidth;
            int bottom = row == rows - 1 ? height : y + cellHeight;
            int w = right - x;
            int h = bottom - y;
            boolean hovered = mouseX >= x && mouseX < right && mouseY >= y && mouseY < bottom;

            g.fill(x + 1, y + 1, right - 1, bottom - 1, hovered ? 0xFF52677D : 0xFF202B38);
            int imageBottom = y + Math.max(1, (int)(h * 0.48));
            ParkItems.drawTheme(g,theme,number, x + 3, y + 3, right - 3, imageBottom,
                0.0F, 1.0F, 0.0F, 1.0F);

            int textY = imageBottom + 2;
            int textWidth = Math.max(1, w - 8);
            String name = theme.imageName(number);
            g.centeredText(font, Component.literal(name), x + w / 2, textY,
                hovered ? 0xFFFFFFA8 : 0xFFFFFFFF);

            boolean hasSound = PartyGamesAudio.hasImagePreviewSound(theme, number);
            g.centeredText(font, Component.literal(hasSound ? "▶ PLAY SOUND" : "NO SOUND"),
                x + w / 2, textY + 10, hasSound ? 0xFF8FFFB0 : 0xFFFF8888);

            String subtitle = theme==PartyGamesImageTheme.Theme.IMAGINEFUN ? ParkItems.caption(number) : PartyGamesCallouts.imageNumber(theme, number);
            var lines = font.split(Component.literal(subtitle), textWidth);
            int maxLines = Math.max(1, (bottom - (textY + 21) - 2) / 9);
            int lineCount = Math.min(Math.min(3, maxLines), lines.size());
            for (int line = 0; line < lineCount; line++) {
                g.centeredText(font, lines.get(line), x + w / 2, textY + 21 + line * 9,
                    0xFFDCE6F2);
            }
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != 0) return super.mouseClicked(event, doubleClick);
        layout();
        int col = Math.max(0, Math.min(columns - 1, (int)(event.x() / cellWidth)));
        int row = Math.max(0, Math.min(rows - 1, (int)(event.y() / cellHeight)));
        int number = row * columns + col + 1;
        if (event.x() < 0 || event.y() < 0 || number > theme.imageCount()) return true;
        if (PartyGamesAudio.hasImagePreviewSound(theme, number)) {
            PartyGamesAudio.playImagePreview(theme, number);
        }
        return true;
    }
}
