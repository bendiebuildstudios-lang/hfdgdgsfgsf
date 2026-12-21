package uk.bendiebuildstudios.partygames;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

public final class PartyGamesHud implements HudElement {
    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, net.minecraft.client.DeltaTracker deltaTracker) {
        if (!PartyGamesGameState.active) return;
        Minecraft client = Minecraft.getInstance();
        int width = graphics.guiWidth();
        int centre = width / 2;
        int max = PartyGamesGameState.maximumCalls();
        int calls = PartyGamesGameState.called.size();
        int barWidth = 182;
        int left = centre - barWidth / 2;
        int top = 12;

        // Countdown bar drains from full to empty between automatic calls.
        graphics.fill(left - 1, top - 1, left + barWidth + 1, top + 11, 0xFF202020);
        graphics.fill(left, top, left + barWidth, top + 10, 0xFF353535);
        float remaining = PartyGamesGameState.callTimerProgress();
        int fillWidth = Math.round(barWidth * remaining);
        if (fillWidth > 0) graphics.fill(left, top, left + fillWidth, top + 10, 0xFF36C96B);

        String title = calls == 0 ? "BINGO • First call in " :
            "BINGO • Next number in ";
        int seconds = (PartyGamesGameState.ticksUntilNextCall() + 19) / 20;
        graphics.centeredText(client.font, Component.literal(title + seconds + "s"), centre, top + 13, 0xFFFFFFFF);

        if (PartyGamesGameState.winTicks > 0) {
            int height = graphics.guiHeight();
            graphics.fill(centre - 150, height / 2 - 38, centre + 150, height / 2 + 42, 0xCC101010);
            graphics.pose().pushMatrix();
            graphics.pose().scale(3.0F, 3.0F);
            graphics.centeredText(client.font, Component.literal("BINGO!"), centre / 3, (height / 2 - 18) / 3, 0xFFFFFF00);
            graphics.pose().popMatrix();
            graphics.centeredText(client.font, Component.literal("MINECRAFT PARTY GAMES"), centre, height / 2 + 22, 0xFFFFFFFF);
        }
    }
}
