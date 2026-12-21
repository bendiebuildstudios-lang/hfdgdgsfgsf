package uk.bendiebuildstudios.partygames;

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
    private static final int AUTO_CALL_TICKS = 100;

    public PartyGamesGameScreen() { super(Component.literal("Bingo")); }

    @Override
    protected void init() {
        int centre = this.width / 2;
        int bottom = this.height - 38;
        this.addRenderableWidget(Button.builder(Component.literal("CLAIM BINGO!"), b ->
            PartyGamesGameState.claimBingo()
        ).bounds(centre - 155, bottom, 150, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal("New Card"), b -> {
            PartyGamesGameState.start(PartyGamesGameState.mode);
        }).bounds(centre + 5, bottom, 95, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal("Menu"), b ->
            Minecraft.getInstance().gui.setScreen(new PartyGamesMenuScreen())
        ).bounds(centre + 105, bottom, 50, 20).build());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        int centre = this.width / 2;
        graphics.centeredText(this.font, Component.literal(PartyGamesGameState.modeName()), centre, 8, 0xFFFFD54F);
        graphics.centeredText(this.font, Component.literal("Automatic calls • mark called numbers by clicking them"), centre, 22, 0xFFFFFFFF);
        graphics.centeredText(this.font, Component.literal("Called: " + PartyGamesGameState.called.size() + " / " + PartyGamesGameState.maximumCalls()), centre, 36, 0xFFCCCCCC);

        if (PartyGamesGameState.mode == PartyGamesGameState.Mode.BRITISH_90) {
            int cellW = BRITISH_CELL_WIDTH;
            int cellH = BRITISH_CELL_HEIGHT;
            int ticketHeight = 3 * cellH + 15;
            int startY = Math.max(52, (this.height - 120 - 3 * ticketHeight) / 2);
            int startX = centre - (9 * cellW) / 2;
            for (int ticket = 0; ticket < 3; ticket++) {
                int headerY = startY + ticket * (ticketHeight + BRITISH_TICKET_GAP);
                graphics.centeredText(this.font, Component.literal("CARD " + (ticket + 1)), centre, headerY, 0xFFFFD54F);
                int gridY = headerY + 12;
                for (int r = 0; r < 3; r++) for (int c = 0; c < 9; c++) {
                    int x = startX + c * cellW;
                    int y = gridY + r * cellH;
                    int number = PartyGamesGameState.cards[ticket][r][c];
                    boolean marked = PartyGamesGameState.markedCards[ticket][r][c];
                    boolean called = number > 0 && PartyGamesGameState.called.contains(number);
                    int bg = number == 0 ? 0xFF17191D : marked ? 0xFF247A45 : called ? 0xFF80651E : 0xFF30343B;
                    graphics.fill(x, y, x + cellW - 1, y + cellH - 1, bg);
                    if (number > 0) graphics.centeredText(this.font, Component.literal(Integer.toString(number)), x + cellW / 2, y + 4, 0xFFFFFFFF);
                }
            }
        } else {
            int cellW = STANDARD_CELL_WIDTH;
            int cellH = STANDARD_CELL_HEIGHT;
            int startX = centre - (5 * cellW) / 2;
            int startY = Math.max(58, (this.height - 120 - 5 * cellH) / 2);
            for (int r = 0; r < 5; r++) for (int c = 0; c < 5; c++) {
                int x = startX + c * cellW;
                int y = startY + r * cellH;
                int number = PartyGamesGameState.cards[0][r][c];
                boolean marked = PartyGamesGameState.markedCards[0][r][c];
                boolean called = number > 0 && PartyGamesGameState.called.contains(number);
                int bg = number == 0 ? 0xFF17191D : marked ? 0xFF247A45 : called ? 0xFF80651E : 0xFF30343B;
                graphics.fill(x, y, x + cellW - 2, y + cellH - 2, bg);
                if (number > 0) {
                    String label = PartyGamesGameState.mode == PartyGamesGameState.Mode.IMAGE_5X5 ? "IMG " + number : Integer.toString(number);
                    graphics.centeredText(this.font, Component.literal(label), x + (cellW - 2) / 2, y + 10, 0xFFFFFFFF);
                }
            }
        }

        String recent = PartyGamesGameState.called.isEmpty() ? "Waiting for first call" :
            "Latest call: " + PartyGamesGameState.called.get(PartyGamesGameState.called.size() - 1);
        graphics.centeredText(this.font, Component.literal(recent), centre, this.height - 64, 0xFFFFFF55);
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
                int startY = Math.max(52, (this.height - 120 - 3 * ticketHeight) / 2);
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
                int cellW = STANDARD_CELL_WIDTH;
                int cellH = STANDARD_CELL_HEIGHT;
                int startX = centre - (5 * cellW) / 2;
                int startY = Math.max(58, (this.height - 120 - 5 * cellH) / 2);
                int col = (int) ((mouseX - startX) / cellW);
                int row = (int) ((mouseY - startY) / cellH);
                if (col >= 0 && col < 5 && row >= 0 && row < 5 &&
                    mouseX >= startX && mouseY >= startY &&
                    mouseX < startX + 5 * cellW && mouseY < startY + 5 * cellH) {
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
