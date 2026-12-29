package uk.bendiebuildstudios.partygames;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/** Short Fortnite-inspired gold pirate-token discovery banner. Cosmetic only. */
public final class PartyPlunderHud {
    private static int ticks;
    private PartyPlunderHud() {}

    public static void show() { ticks = 20 * 6;
        var chime=net.minecraft.sounds.SoundEvent.createVariableRangeEvent(net.minecraft.resources.Identifier.fromNamespaceAndPath("minecraft","block.amethyst_block.chime"));
        Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(chime,.85f,1f)); }
    public static void tick() { if (ticks > 0) ticks--; }

    public static void render(GuiGraphicsExtractor graphics) {
        int seconds=CosmeticProfile.plunderSecondsRemaining();
        if(seconds>0)graphics.centeredText(Minecraft.getInstance().font,Component.literal("PLUNDER  "+seconds+"s"),graphics.guiWidth()/2,7,0xffffcf55);
        if (ticks <= 0) return;
        Minecraft client = Minecraft.getInstance();
        int centre = graphics.guiWidth() / 2;
        int top = 95;
        int r=21+(int)(5*Math.sin(ticks*.16)),half=(int)(r*Math.abs(Math.cos(Math.max(0,ticks-60)*.16)));
        for(int i=-r;i<=r;i++){
            int dx=(int)(half*Math.sqrt(1.0-(double)i*i/(r*r)));
            graphics.fill(centre-dx-2,56+i,centre+dx+3,57+i,0xffac591b);
            graphics.fill(centre-dx,54+i,centre+dx+1,55+i,Math.abs(i)>r-4?0xffffe38a:0xffec9922);
        }
        if(half>12)graphics.centeredText(client.font,Component.literal("☠"),centre,50,0xff542510);
        for(int i=0;i<16;i++){double a=i*Math.PI/8+ticks*.03;int x=centre+(int)(Math.cos(a)*35),y=54+(int)(Math.sin(a)*35);graphics.fill(x,y,x+2,y+2,0xffffda67);}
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
