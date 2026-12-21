package uk.bendiebuildstudios.partygames;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class PartyGamesGameScreen extends Screen {
    private int lastDrawn = -1;

    public PartyGamesGameScreen() {
        super(Component.literal("Bingo"));
    }

    @Override
    protected void init() {
        int centre = this.width / 2;
        int bottom = this.height - 38;
        this.addRenderableWidget(Button.builder(Component.literal("CALL NEXT NUMBER"), b -> {
            lastDrawn = PartyGamesGameState.drawNext();
        }).bounds(centre - 155, bottom, 150, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal("CLAIM BINGO!"), b -> {
            if (PartyGamesGameState.claimBingo()) {
                lastDrawn = -2;
            }
        }).bounds(centre + 5, bottom, 150, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal("New Card"), b -> {
            PartyGamesGameState.start(PartyGamesGameState.mode);
            lastDrawn = -1;
        }).bounds(centre - 155, bottom - 25, 95, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal("Menu"), b ->
            Minecraft.getInstance().gui.setScreen(new PartyGamesMenuScreen())
        ).bounds(centre + 60, bottom - 25, 95, 20).build());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        int centre = this.width / 2;
        graphics.centeredText(this.font, Component.literal(PartyGamesGameState.modeName()), centre, 12, 0xFFFFD54F);
        graphics.centeredText(this.font, Component.literal("Called: " + PartyGamesGameState.called.size() + " / " + PartyGamesGameState.maximumCalls()), centre, 27, 0xFFFFFFFF);

        int rows = PartyGamesGameState.rows();
        int cols = PartyGamesGameState.columns();
        int cell = PartyGamesGameState.mode == PartyGamesGameState.Mode.BRITISH_90 ? 34 : 48;
        int gridWidth = cols * cell;
        int startX = centre - gridWidth / 2;
        int startY = Math.max(48, (this.height - 120 - rows * 31) / 2);
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                int x = startX + c * cell;
                int y = startY + r * 31;
                int number = PartyGamesGameState.card[r][c];
                boolean marked = PartyGamesGameState.marked[r][c];
                int bg = marked ? 0xFF2E8B57 : 0xFF30343B;
                if (number == 0) bg = 0xFFB8860B;
                graphics.fill(x, y, x + cell - 2, y + 28, bg);
                String label = number == 0 ? "FREE" :
                    PartyGamesGameState.mode == PartyGamesGameState.Mode.IMAGE_5X5 ? "IMG " + number : Integer.toString(number);
                graphics.centeredText(this.font, Component.literal(label), x + (cell - 2) / 2, y + 10, 0xFFFFFFFF);
            }
        }

        String recent = PartyGamesGameState.called.isEmpty() ? "Waiting for first call" :
            "Latest call: " + PartyGamesGameState.called.get(PartyGamesGameState.called.size() - 1);
        graphics.centeredText(this.font, Component.literal(recent), centre, startY + rows * 31 + 8, 0xFFFFFF55);
        if (PartyGamesGameState.won) {
            graphics.fill(centre - 130, this.height / 2 - 42, centre + 130, this.height / 2 + 42, 0xDD101010);
            graphics.centeredText(this.font, Component.literal("BINGO!"), centre, this.height / 2 - 17, 0xFFFFFF00);
            graphics.centeredText(this.font, Component.literal("YOU WON!"), centre, this.height / 2 + 7, 0xFFFFFFFF);
        } else if (lastDrawn > 0) {
            graphics.centeredText(this.font, Component.literal("NUMBER " + lastDrawn), centre, this.height - 68, 0xFF55FF55);
        } else if (lastDrawn == -2) {
            graphics.centeredText(this.font, Component.literal("BINGO!"), centre, this.height - 68, 0xFFFFFF00);
        }
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
