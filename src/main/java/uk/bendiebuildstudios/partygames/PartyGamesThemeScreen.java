package uk.bendiebuildstudios.partygames;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class PartyGamesThemeScreen extends Screen {
    public PartyGamesThemeScreen() { super(Component.literal("Choose Image Bingo Theme")); }

    @Override
    protected void init() {
        int centre = this.width / 2;
        int w = Math.min(220, (this.width - 48) / 2);
        int gap = 12;
        int left = centre - w - gap / 2;
        int right = centre + gap / 2;
        int top = this.height / 2 - 72;
        addRenderableWidget(Button.builder(Component.literal("FOOD"), b -> start(PartyGamesImageTheme.Theme.FOOD))
            .bounds(left, top, w, 32).build());
        addRenderableWidget(Button.builder(Component.literal("FORTNITE"), b -> start(PartyGamesImageTheme.Theme.FORTNITE))
            .bounds(right, top, w, 32).build());
        addRenderableWidget(Button.builder(Component.literal("MARVEL"), b -> start(PartyGamesImageTheme.Theme.MARVEL))
            .bounds(left, top + 44, w, 32).build());
        addRenderableWidget(Button.builder(Component.literal("DISNEY"), b -> start(PartyGamesImageTheme.Theme.DISNEY))
            .bounds(right, top + 44, w, 32).build());
        addRenderableWidget(Button.builder(Component.literal("BACK"), b ->
            Minecraft.getInstance().gui.setScreen(new PartyGamesMenuScreen()))
            .bounds(centre - 65, top + 98, 130, 24).build());
    }

    private void start(PartyGamesImageTheme.Theme theme) {
        PartyGamesGameState.startImageBingo(theme);
        Minecraft.getInstance().gui.setScreen(new PartyGamesGameScreen());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        graphics.fill(0, 0, width, height, 0xD9080D16);
        int centre = width / 2;
        int panelW = Math.min(480, width - 24);
        int left = centre - panelW / 2;
        int top = height / 2 - 112;
        graphics.fill(left, top, left + panelW, top + 190, 0xF0192230);
        graphics.fill(left + 2, top + 2, left + panelW - 2, top + 4, 0xFFFFC94A);
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        graphics.centeredText(font, Component.literal("IMAGE BINGO"), centre, top + 16, 0xFFFFD45A);
        graphics.centeredText(font, Component.literal("Choose a picture collection"), centre, top + 36, 0xFFFFFFFF);
        graphics.centeredText(font, Component.literal("Food • Fortnite • Marvel • Disney"), centre, top + 172, 0xFFB9C7D8);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
