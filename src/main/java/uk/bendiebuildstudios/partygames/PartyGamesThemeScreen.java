package uk.bendiebuildstudios.partygames;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Selectable picture collections for Image Bingo. */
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
        int top = Math.max(36, this.height / 2 - 80);
        int cardHeight = Math.min(42,Math.max(20,(height-top-50)/3-6));
        int row=cardHeight+6;
        addCardButton("FOOD", PartyGamesImageTheme.Theme.FOOD, left, top, cardWidth, cardHeight);
        addCardButton("FORTNITE", PartyGamesImageTheme.Theme.FORTNITE, right, top, cardWidth, cardHeight);
        addCardButton("MARVEL", PartyGamesImageTheme.Theme.MARVEL, left, top + row, cardWidth, cardHeight);
        addCardButton("DISNEY", PartyGamesImageTheme.Theme.DISNEY, right, top + row, cardWidth, cardHeight);
        addCardButton("POKÉMON", PartyGamesImageTheme.Theme.POKEMON,left,top+2*row,cardWidth,cardHeight);
        int count=ParkItems.count();
        Button park=Button.builder(Component.literal(count==40?"IMAGINEFUN":"IF • "+count+"/40"),b->start(PartyGamesImageTheme.Theme.IMAGINEFUN))
            .bounds(right,top+2*row,cardWidth,cardHeight).build();
        park.active=count==40;
        addRenderableWidget(park);
        addRenderableWidget(Button.builder(Component.literal("BACK TO GAME MODES"), b ->
            Minecraft.getInstance().gui.setScreen(new PartyGamesMenuScreen()))
            .bounds(centre - 95, top + 3*row+4, 190, 28).build());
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
        int top=Math.max(36,height/2-80);
        int w=Math.min(250,(Math.min(620,width-32)-48)/2);
        int h=Math.min(42,Math.max(20,(height-top-50)/3-6));
        graphics.fill(width/2-w-17,top-30,width/2+w+17,top+3*(h+6)+35,PANEL);
        graphics.centeredText(font,Component.literal("IMAGE BINGO"),width/2,top-21,YELLOW);
        super.extractRenderState(graphics,mouseX,mouseY,delta);
        var themes=java.util.List.of(PartyGamesImageTheme.Theme.FOOD,PartyGamesImageTheme.Theme.FORTNITE,
            PartyGamesImageTheme.Theme.MARVEL,PartyGamesImageTheme.Theme.DISNEY,
            PartyGamesImageTheme.Theme.POKEMON,PartyGamesImageTheme.Theme.IMAGINEFUN);
        for(int i=0;i<themes.size();i++){
            int x=width/2+(i%2==0?-w-9:9)+4,y=top+i/2*(h+6)+4;
            int size=Math.min(h-8,Math.max(0,(w-94)/2));
            if(size>10)ParkItems.drawTheme(graphics,themes.get(i),1,x,y,x+size,y+size,0,1,0,1);
        }
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
