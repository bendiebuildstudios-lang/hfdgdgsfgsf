package uk.bendiebuildstudios.partygames;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class PartyGamesMenuScreen extends Screen {
    public PartyGamesMenuScreen() { super(Component.literal("Minecraft Party Games")); }

    @Override
    protected void init() {
        int centre = this.width / 2;
        int cardW = Math.min(190, (this.width - 48) / 2);
        int gap = 12;
        int left = centre - cardW - gap / 2;
        int right = centre + gap / 2;
        int top = this.height / 2 - 48;
        int h = 28;
        this.addRenderableWidget(Button.builder(Component.literal("BRITISH • 90 BALL"), b -> start(PartyGamesGameState.Mode.BRITISH_90))
            .bounds(left, top, cardW, h).build());
        this.addRenderableWidget(Button.builder(Component.literal("AMERICAN • 75 BALL"), b -> start(PartyGamesGameState.Mode.AMERICAN_75))
            .bounds(right, top, cardW, h).build());
        this.addRenderableWidget(Button.builder(Component.literal("IMAGE BINGO • 5×5"), b ->
            Minecraft.getInstance().gui.setScreen(new PartyGamesThemeScreen()))
            .bounds(left, top + 58, cardW, h).build());
        this.addRenderableWidget(Button.builder(Component.literal("ARCADE BINGO • 4×4"), b -> start(PartyGamesGameState.Mode.ARCADE_4X4))
            .bounds(right, top + 58, cardW, h).build());
        this.addRenderableWidget(Button.builder(Component.literal("CLOSE"), b -> onClose())
            .bounds(centre - 70, top + 112, 140, 22).build());
    }

    private void start(PartyGamesGameState.Mode mode) {
        PartyGamesGameState.start(mode);
        Minecraft.getInstance().gui.setScreen(new PartyGamesGameScreen());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        int centre = this.width / 2;
        int panelW = Math.min(440, this.width - 24);
        int left = centre - panelW / 2;
        int top = this.height / 2 - 112;
        graphics.fill(0, 0, this.width, this.height, 0xC9080D16);
        graphics.fill(left, top, left + panelW, top + 178, 0xF0192230);
        graphics.fill(left + 2, top + 2, left + panelW - 2, top + 4, 0xFFFFC94A);
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        graphics.centeredText(this.font, Component.literal("MINECRAFT PARTY GAMES"), centre, top + 16, 0xFFFFD45A);
        graphics.centeredText(this.font, Component.literal("BINGO NIGHT"), centre, top + 34, 0xFFFFFFFF);
        graphics.centeredText(this.font, Component.literal("Choose a game mode to get started"), centre, top + 70, 0xFFB9C7D8);
        graphics.centeredText(this.font, Component.literal("BRITISH  •  AMERICAN  •  IMAGE  •  ARCADE"), centre, top + 157, 0xFF91A5BB);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
