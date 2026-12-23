package uk.bendiebuildstudios.partygames;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Four clear, selectable picture collections for Image Bingo. */
public final class PartyGamesThemeScreen extends Screen {
    private static final int PANEL = 0xFF343B78;
    private static final int CARD = 0xFF17618F;
    private static final int YELLOW = 0xFFFFD84D;

    public PartyGamesThemeScreen() { super(Component.literal("Choose Image Bingo Theme")); }

    @Override
    protected void init() {
        int panelWidth = Math.min(620, this.width - 32);
        int cardWidth = Math.min(250, (panelWidth - 48) / 2);
        int gap = 18;
        int centre = this.width / 2;
        int left = centre - cardWidth - gap / 2;
        int right = centre + gap / 2;
        int top = Math.max(62, this.height / 2 - 105);
        int cardHeight = 42;
        addCardButton("FOOD", PartyGamesImageTheme.Theme.FOOD, left, top, cardWidth, cardHeight);
        addCardButton("FORTNITE", PartyGamesImageTheme.Theme.FORTNITE, right, top, cardWidth, cardHeight);
        addCardButton("MARVEL", PartyGamesImageTheme.Theme.MARVEL, left, top + 62, cardWidth, cardHeight);
        addCardButton("DISNEY", PartyGamesImageTheme.Theme.DISNEY, right, top + 62, cardWidth, cardHeight);
        addRenderableWidget(Button.builder(Component.literal("BACK TO GAME MODES"), b ->
            Minecraft.getInstance().gui.setScreen(new PartyGamesMenuScreen()))
            .bounds(centre - 95, top + 132, 190, 28).build());
    }

    private void addCardButton(String label, PartyGamesImageTheme.Theme theme,
                               int x, int y, int width, int height) {
        addRenderableWidget(Button.builder(Component.literal(label), b -> start(theme))
            .bounds(x, y, width, height).build());
    }

    private void start(PartyGamesImageTheme.Theme theme) {
        PartyGamesMenuScreen.startImageBingo(theme);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        graphics.fill(0, 0, width, height, 0xFF171B3B);
        int panelWidth = Math.min(650, width - 24);
        int centre = width / 2;
        int left = centre - panelWidth / 2;
        int top = Math.max(34, height / 2 - 145);
        graphics.fill(left, top, left + panelWidth, top + 230, PANEL);
        graphics.fill(left, top, left + panelWidth / 4, top + 5, 0xFFFF5C8A);
        graphics.fill(left + panelWidth / 4, top, left + panelWidth / 2, top + 5, 0xFF42D9F5);
        graphics.fill(left + panelWidth / 2, top, left + panelWidth * 3 / 4, top + 5, YELLOW);
        graphics.fill(left + panelWidth * 3 / 4, top, left + panelWidth, top + 5, 0xFF8BE36B);
        int cardWidth = Math.min(250, (panelWidth - 48) / 2);
        int gap = 18;
        int x1 = centre - cardWidth - gap / 2;
        int x2 = centre + gap / 2;
        int y1 = top + 68;
        graphics.fill(x1, y1, x1 + cardWidth, y1 + 42, CARD);
        graphics.fill(x2, y1, x2 + cardWidth, y1 + 42, CARD);
        graphics.fill(x1, y1 + 62, x1 + cardWidth, y1 + 104, CARD);
        graphics.fill(x2, y1 + 62, x2 + cardWidth, y1 + 104, CARD);
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        int frame=(int)((System.currentTimeMillis()/4500L)%40L)+1;
        graphics.blit(PartyGamesImageTheme.Theme.FOOD.textureFor(frame),x1+8,y1+5,x1+42,y1+39,0.0F,1.0F,0.0F,1.0F);
        graphics.blit(PartyGamesImageTheme.Theme.FORTNITE.textureFor((int)((System.currentTimeMillis()/4500L)%38L)+1),x2+8,y1+5,x2+42,y1+39,0.0F,1.0F,0.0F,1.0F);
        graphics.blit(PartyGamesImageTheme.Theme.MARVEL.textureFor((int)((System.currentTimeMillis()/4500L)%40L)+1),x1+8,y1+67,x1+42,y1+101,0.0F,1.0F,0.0F,1.0F);
        graphics.blit(PartyGamesImageTheme.Theme.DISNEY.textureFor((int)((System.currentTimeMillis()/4500L)%40L)+1),x2+8,y1+67,x2+42,y1+101,0.0F,1.0F,0.0F,1.0F);
        graphics.centeredText(font, Component.literal("IMAGE BINGO"), centre, top + 18, YELLOW);
        graphics.centeredText(font, Component.literal("Choose a picture collection"), centre, top + 39, 0xFFFFFFFF);
        graphics.centeredText(font, Component.literal("Your card will use pictures from the collection you choose."),
            centre, top + 194, 0xFFDAE4FF);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
