package uk.bendiebuildstudios.partygames;

import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class PartyGamesGameScreen extends Screen {
    private static final int BRITISH_CELL_WIDTH = 27;
    private static final int BRITISH_CELL_HEIGHT = 18;
    private static final int BRITISH_TICKET_GAP = 8;
    private static final int STANDARD_CELL_WIDTH = 48;
    private static final int STANDARD_CELL_HEIGHT = 31;
    private static final int IMAGE_CELL_WIDTH = 84;
    private static final int IMAGE_CELL_HEIGHT = 70;
    private static final int ARCADE_CELL_WIDTH = 62;
    private static final int ARCADE_CELL_HEIGHT = 42;

    public PartyGamesGameScreen() { super(Component.literal("Bingo")); }

    @Override
    protected void init() {
        int centre = this.width / 2;
        int bottom = this.height - 34;
        this.addRenderableWidget(Button.builder(Component.literal("BINGO!"), b ->
            PartyGamesGameState.claimBingo()
        ).bounds(centre - 70, bottom, 140, 24).build());
        this.addRenderableWidget(Button.builder(Component.literal("MENU"), b ->
            Minecraft.getInstance().gui.setScreen(new PartyGamesMenuScreen())
        ).bounds(this.width - 88, 8, 78, 22).build());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        int centre = this.width / 2;
        graphics.centeredText(this.font, Component.literal(PartyGamesGameState.modeName()), centre, 5, 0xFFFFD54F);

        // Countdown remains centred at the top; Menu is in the top-right corner.
        int barWidth = 180;
        int barLeft = centre - barWidth / 2;
        graphics.fill(barLeft - 1, 19, barLeft + barWidth + 1, 29, 0xFF101010);
        graphics.fill(barLeft, 20, barLeft + barWidth, 28, 0xFF353535);
        int fill = Math.round(barWidth * PartyGamesGameState.callTimerProgress());
        if (fill > 0) graphics.fill(barLeft, 20, barLeft + fill, 28, 0xFF36C96B);
        int seconds = (PartyGamesGameState.ticksUntilNextCall() + 19) / 20;
        graphics.centeredText(this.font, Component.literal((PartyGamesGameState.called.isEmpty() ? "First call in " : "Next call in ") + seconds + "s"), centre, 31, 0xFFFFFFFF);

        // Five recent calls are right-aligned. Newest is at the far right;
        // each new call shifts the previous calls one position to the left.
        List<Integer> recent = PartyGamesGameState.recentCalls();
        int boxW = 34, gap = 5;
        int stripW = boxW * 5 + gap * 4;
        int stripX = this.width - stripW - 12;
        graphics.fill(stripX - 5, 39, this.width - 7, 73, 0xAA101318);
        for (int i = 0; i < 5; i++) {
            int x = stripX + i * (boxW + gap);
            graphics.fill(x, 44, x + boxW, 67, 0xFF111318);
            if (i < recent.size()) {
                graphics.fill(x + 1, 45, x + boxW - 1, 66, 0xFF3A414B);
                graphics.centeredText(this.font, Component.literal(Integer.toString(recent.get(i))), x + boxW / 2, 51, 0xFFFFFFFF);
            }
        }

        // The current call is displayed prominently on the left side.
        int latest = PartyGamesGameState.called.isEmpty() ? -1 : PartyGamesGameState.called.get(PartyGamesGameState.called.size() - 1);
        int callPanelX = 12;
        int callPanelY = Math.max(84, this.height / 2 - 48);
        graphics.fill(callPanelX, callPanelY, callPanelX + 112, callPanelY + 104, 0xDD111820);
        graphics.centeredText(this.font, Component.literal("NOW CALLING"), callPanelX + 56, callPanelY + 12, 0xFFFFD45A);
        if (latest > 0) {
            graphics.pose().pushMatrix();
            graphics.pose().scale(3.4F, 3.4F);
            graphics.centeredText(this.font, Component.literal(Integer.toString(latest)), Math.round((callPanelX + 56) / 3.4F), Math.round((callPanelY + 47) / 3.4F), 0xFFFFFF55);
            graphics.pose().popMatrix();
        } else {
            graphics.centeredText(this.font, Component.literal("---"), callPanelX + 56, callPanelY + 53, 0xFFFFFFFF);
        }

        if (PartyGamesGameState.mode == PartyGamesGameState.Mode.BRITISH_90) {
            int cellW = BRITISH_CELL_WIDTH;
            int cellH = BRITISH_CELL_HEIGHT;
            int ticketHeight = 3 * cellH + 15;
            int startY = Math.max(105, (this.height - 120 - 3 * ticketHeight) / 2);
            int startX = centre - (9 * cellW) / 2;
            for (int ticket = 0; ticket < 3; ticket++) {
                int headerY = startY + ticket * (ticketHeight + BRITISH_TICKET_GAP);
                graphics.centeredText(this.font, Component.literal("TICKET " + (ticket + 1)), centre, headerY, 0xFFFFD54F);
                int gridY = headerY + 12;
                int[] ticketColours = {0xFFFF72B6, 0xFF55C7E8, 0xFFB68CFF};
                int outline = ticketColours[ticket];
                int right = startX + 9 * cellW;
                int bottom = gridY + 3 * cellH;
                graphics.fill(startX - 3, gridY - 3, right + 3, gridY, outline);
                graphics.fill(startX - 3, bottom, right + 3, bottom + 3, outline);
                graphics.fill(startX - 3, gridY, startX, bottom, outline);
                graphics.fill(right, gridY, right + 3, bottom, outline);
                for (int r = 0; r < 3; r++) for (int c = 0; c < 9; c++) {
                    int x = startX + c * cellW;
                    int y = gridY + r * cellH;
                    int number = PartyGamesGameState.cards[ticket][r][c];
                    boolean marked = PartyGamesGameState.markedCards[ticket][r][c];
                    boolean called = number > 0 && PartyGamesGameState.called.contains(number) && !PartyGamesGameState.recentCalls().contains(number);
                    int bg = number == 0 ? 0xFF17191D : marked ? 0xFF247A45 : called ? 0xFFFFD52F : 0xFF30343B;
                    graphics.fill(x, y, x + cellW - 1, y + cellH - 1, bg);
                    if (number > 0) graphics.centeredText(this.font, Component.literal(Integer.toString(number)), x + cellW / 2, y + 4, 0xFFFFFFFF);
                }
            }
        } else if (PartyGamesGameState.mode == PartyGamesGameState.Mode.ARCADE_4X4) {
            int cellW = ARCADE_CELL_WIDTH;
            int cellH = ARCADE_CELL_HEIGHT;
            int startX = centre - (4 * cellW) / 2;
            int startY = Math.max(105, (this.height - 120 - 4 * cellH) / 2);
            int[] colors = {0xFFB52C36, 0xFFE0B52F, 0xFF347BC4, 0xFFE7E9EE};
            String[] names = {"RED", "YELLOW", "BLUE", "WHITE"};
            for (int c = 0; c < 4; c++) graphics.centeredText(this.font, Component.literal(names[c]), startX + c * cellW + cellW / 2, startY - 13, colors[c]);
            for (int r = 0; r < 4; r++) for (int c = 0; c < 4; c++) {
                int x = startX + c * cellW, y = startY + r * cellH;
                int number = PartyGamesGameState.cards[0][r][c];
                boolean marked = PartyGamesGameState.markedCards[0][r][c];
                boolean called = number > 0 && PartyGamesGameState.called.contains(number) && !PartyGamesGameState.recentCalls().contains(number);
                int bg = marked ? 0xFF247A45 : called ? 0xFFFFD52F : 0xFF252D3A;
                graphics.fill(x, y, x + cellW - 3, y + cellH - 3, bg);
                graphics.centeredText(this.font, Component.literal(Integer.toString(number)), x + (cellW - 3) / 2, y + 15, 0xFFFFFFFF);
            }
        } else if (PartyGamesGameState.mode == PartyGamesGameState.Mode.IMAGE_5X5) {
            int cellW = IMAGE_CELL_WIDTH;
            int cellH = IMAGE_CELL_HEIGHT;
            int startX = centre - (5 * cellW) / 2;
            int startY = Math.max(105, (this.height - 120 - 5 * cellH) / 2);
            for (int r = 0; r < 5; r++) for (int c = 0; c < 5; c++) {
                int x = startX + c * cellW;
                int y = startY + r * cellH;
                int number = PartyGamesGameState.cards[0][r][c];
                boolean marked = PartyGamesGameState.markedCards[0][r][c];
                boolean called = number > 0 && PartyGamesGameState.called.contains(number);
                int bg = number == 0 ? 0xFF17191D : marked ? 0xFF247A45 : called ? 0xFFFFD52F : 0xFF30343B;
                graphics.fill(x, y, x + cellW - 2, y + cellH - 2, bg);
                if (number > 0) {
                    graphics.blit(PartyGamesGameState.imageTheme.textureFor(number), x + 3, y + 3,
                        x + cellW - 5, y + cellH - 5, 0.0F, 1.0F, 0.0F, 1.0F);
                    if (marked) graphics.fill(x + 2, y + 2, x + cellW - 4, y + 5, 0xFF32D36B);
                }
            }
        } else {
            int cellW = STANDARD_CELL_WIDTH;
            int cellH = STANDARD_CELL_HEIGHT;
            int startX = centre - (5 * cellW) / 2;
            int startY = Math.max(105, (this.height - 120 - 5 * cellH) / 2);
            for (int r = 0; r < 5; r++) for (int c = 0; c < 5; c++) {
                int x = startX + c * cellW;
                int y = startY + r * cellH;
                int number = PartyGamesGameState.cards[0][r][c];
                boolean marked = PartyGamesGameState.markedCards[0][r][c];
                boolean free = (PartyGamesGameState.mode == PartyGamesGameState.Mode.AMERICAN_75 || PartyGamesGameState.mode == PartyGamesGameState.Mode.IMAGE_5X5) && r == 2 && c == 2;
                boolean called = number > 0 && PartyGamesGameState.called.contains(number);
                int bg = free && marked ? 0xFF247A45 : free ? 0xFF30343B : marked ? 0xFF247A45 : called ? 0xFFFFD52F : 0xFF30343B;
                graphics.fill(x, y, x + cellW - 2, y + cellH - 2, bg);
                String label = free ? "FREE" : PartyGamesGameState.mode == PartyGamesGameState.Mode.IMAGE_5X5 ? "IMG " + number : Integer.toString(number);
                graphics.centeredText(this.font, Component.literal(label), x + (cellW - 2) / 2, y + 10, 0xFFFFFFFF);
            }
        }

        // Large, high-contrast latest call.
        if (!PartyGamesGameState.called.isEmpty()) {
            int latestCall = PartyGamesGameState.called.get(PartyGamesGameState.called.size() - 1);
            graphics.fill(centre - 31, this.height - 91, centre + 31, this.height - 43, 0xDD111318);
            graphics.pose().pushMatrix();
            graphics.pose().scale(2.2F, 2.2F);
            graphics.centeredText(this.font, Component.literal(Integer.toString(latestCall)), Math.round(centre / 2.2F), Math.round((this.height - 79) / 2.2F), 0xFFFFFF55);
            graphics.pose().popMatrix();
        }

        if (PartyGamesGameState.won) {
            graphics.fill(centre - 130, this.height / 2 - 42, centre + 130, this.height / 2 + 42, 0xDD101010);
            graphics.centeredText(this.font, Component.literal("BINGO!"), centre, this.height / 2 - 17, 0xFFFFFF00);
            graphics.centeredText(this.font, Component.literal("YOU WON!"), centre, this.height / 2 + 7, 0xFFFFFFFF);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x();
        double mouseY = event.y();
        if (event.button() == 0 && !PartyGamesGameState.won) {
            int centre = this.width / 2;
            if (PartyGamesGameState.mode == PartyGamesGameState.Mode.BRITISH_90) {
                int cellW = BRITISH_CELL_WIDTH;
                int cellH = BRITISH_CELL_HEIGHT;
                int ticketHeight = 3 * cellH + 15;
                int startY = Math.max(105, (this.height - 120 - 3 * ticketHeight) / 2);
                int startX = centre - (9 * cellW) / 2;
                int col = (int) ((mouseX - startX) / cellW);
                if (col >= 0 && col < 9) {
                    for (int ticket = 0; ticket < 3; ticket++) {
                        int gridY = startY + ticket * (ticketHeight + BRITISH_TICKET_GAP) + 12;
                        int row = (int) ((mouseY - gridY) / cellH);
                        if (row >= 0 && row < 3 && mouseY >= gridY && mouseY < gridY + 3 * cellH) {
                            PartyGamesGameState.markCell(ticket, row, col);
                            return true;
                        }
                    }
                }
            } else {
                int grid = PartyGamesGameState.mode == PartyGamesGameState.Mode.ARCADE_4X4 ? 4 : 5;
                int cellW = grid == 4 ? ARCADE_CELL_WIDTH : PartyGamesGameState.mode == PartyGamesGameState.Mode.IMAGE_5X5 ? IMAGE_CELL_WIDTH : STANDARD_CELL_WIDTH;
                int cellH = grid == 4 ? ARCADE_CELL_HEIGHT : PartyGamesGameState.mode == PartyGamesGameState.Mode.IMAGE_5X5 ? IMAGE_CELL_HEIGHT : STANDARD_CELL_HEIGHT;
                int startX = centre - (grid * cellW) / 2;
                int startY = Math.max(105, (this.height - 120 - grid * cellH) / 2);
                int col = (int) ((mouseX - startX) / cellW);
                int row = (int) ((mouseY - startY) / cellH);
                if (col >= 0 && col < grid && row >= 0 && row < grid &&
                    mouseX >= startX && mouseY >= startY &&
                    mouseX < startX + grid * cellW && mouseY < startY + grid * cellH) {
                    PartyGamesGameState.markCell(0, row, col);
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
