package uk.bendiebuildstudios.partygames;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class PartyGamesMenuScreen extends Screen {
    public PartyGamesMenuScreen() {
        super(Component.literal("Minecraft Party Games"));
    }

    @Override
    protected void init() {
        int centre = this.width / 2;
        int top = this.height / 2 - 62;
        this.addRenderableWidget(Button.builder(Component.literal("British Bingo • 90 balls"), b -> start(PartyGamesGameState.Mode.BRITISH_90))
            .bounds(centre - 105, top, 210, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal("American Bingo • 75 balls"), b -> start(PartyGamesGameState.Mode.AMERICAN_75))
            .bounds(centre - 105, top + 25, 210, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal("Image Bingo • 5×5"), b -> start(PartyGamesGameState.Mode.IMAGE_5X5))
            .bounds(centre - 105, top + 50, 210, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal("Close"), b -> onClose())
            .bounds(centre - 105, top + 83, 210, 20).build());
    }

    private void start(PartyGamesGameState.Mode mode) {
        PartyGamesGameState.start(mode);
        Minecraft.getInstance().gui.setScreen(new PartyGamesGameScreen());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        graphics.centeredText(this.font, Component.literal("MINECRAFT PARTY GAMES"), this.width / 2, this.height / 2 - 105, 0xFFFFD54F);
        graphics.centeredText(this.font, Component.literal("1.0.0 • Variant 1"), this.width / 2, this.height / 2 - 89, 0xFFBDBDBD);
        graphics.centeredText(this.font, Component.literal("Choose your Bingo game"), this.width / 2, this.height / 2 - 75, 0xFFFFFFFF);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
