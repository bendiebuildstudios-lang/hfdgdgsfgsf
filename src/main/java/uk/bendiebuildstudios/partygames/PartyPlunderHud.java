package uk.bendiebuildstudios.partygames;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/** Short Fortnite-inspired gold pirate-token discovery banner. Cosmetic only. */
public final class PartyPlunderHud {
    private static int ticks;
    private PartyPlunderHud() {}

    public static void show() { ticks = 20 * 6; }
    public static void tick() { if (ticks > 0) ticks--; }

    public static void render(GuiGraphicsExtractor graphics) {
        if (ticks <= 0) return;
        Minecraft client = Minecraft.getInstance();
        int centre = graphics.guiWidth() / 2;
        int top = 34;
        int width = Math.min(430, graphics.guiWidth() - 24);
        int left = centre - width / 2;
        int alpha = Math.min(255, ticks * 5);
        int panel = (alpha << 24) | 0x00110B04;
        int gold = (alpha << 24) | 0x00F6B928;
        int bright = (alpha << 24) | 0x00FFF0A0;
        graphics.fill(left - 3, top - 3, left + width + 3, top + 83, gold);
        graphics.fill(left, top, left + width, top + 80, panel);
        graphics.fill(left + 8, top + 7, left + width - 8, top + 9, bright);
        graphics.fill(left + 8, top + 71, left + width - 8, top + 73, gold);
        graphics.centeredText(client.font, Component.literal("✦  YOU FOUND  ✦"),
            centre, top + 15, bright);
        graphics.centeredText(client.font, Component.literal("PIRATE SHOP ACCESS"),
            centre, top + 34, 0xFFFFD34D);
        graphics.centeredText(client.font, Component.literal("PIRATE TOKEN"),
            centre, top + 54, 0xFFFFFFFF);
    }
}
