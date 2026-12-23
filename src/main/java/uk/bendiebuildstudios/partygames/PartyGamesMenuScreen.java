package uk.bendiebuildstudios.partygames;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public final class PartyGamesMenuScreen extends Screen {
    private enum Page { HOME, MODES, SHOP, PARTY, CODE, TUTORIAL }
    private Page page = Page.HOME;

    private static final int NAV_WIDTH = 174;
    private static final Identifier HERO_IMAGE =
        Identifier.fromNamespaceAndPath("partygames", "textures/bingo/fortnite/victory_royale.png");
    private static final Identifier FOOD_IMAGE =
        Identifier.fromNamespaceAndPath("partygames", "textures/bingo/food/pizzaa.png");
    private static final Identifier MARVEL_IMAGE =
        Identifier.fromNamespaceAndPath("partygames", "textures/bingo/marvel/dp.png");

    public PartyGamesMenuScreen() {
        super(Component.literal("Bingo"));
    }

    private void show(Page next) {
        page = next;
        this.clearWidgets();
        this.init();
    }

    private int contentLeft() { return NAV_WIDTH + 28; }
    private int contentWidth() { return Math.max(220, this.width - contentLeft() - 28); }

    @Override
    protected void init() {
        int navX = 22;
        int navY = Math.max(74, this.height / 2 - 118);
        int navW = NAV_WIDTH - 42;

        addNavButton("HOME", Page.HOME, navX, navY, navW);
        addNavButton("PLAY BINGO", Page.MODES, navX, navY + 42, navW);
        addNavButton("PARTY LOBBY", Page.PARTY, navX, navY + 84, navW);
        addNavButton("BINGOLD SHOP", Page.SHOP, navX, navY + 126, navW);
        addNavButton("HOW TO PLAY", Page.TUTORIAL, navX, navY + 168, navW);
        addNavButton("JOIN WITH CODE", Page.CODE, navX, navY + 210, navW);

        int x = contentLeft();
        int w = contentWidth();
        int centre = x + w / 2;
        int top = 112;
        int gap = 12;
        int half = (w - gap) / 2;

        switch (page) {
            case HOME -> {
                addPrimaryButton("PLAY NOW", b -> show(Page.MODES), x + 24, this.height - 82, 170, 36);
                addSecondaryButton("CREATE / JOIN PARTY", b -> show(Page.PARTY), x + 206, this.height - 82,
                    Math.max(150, Math.min(220, w - 230)), 36);
                addSecondaryButton("BINGOLD SHOP", b -> show(Page.SHOP), x + 24, this.height - 38, 170, 26);
            }
            case MODES -> {
                int cardY = top + 72;
                addPrimaryButton("BRITISH BINGO  •  90 BALL", b -> start(PartyGamesGameState.Mode.BRITISH_90),
                    x + 12, cardY, half, 34);
                addSecondaryButton("AMERICAN BINGO  •  75 BALL", b -> start(PartyGamesGameState.Mode.AMERICAN_75),
                    x + half + gap, cardY, half, 34);
                addSecondaryButton("IMAGE BINGO  •  5 × 5", b ->
                    Minecraft.getInstance().gui.setScreen(new PartyGamesThemeScreen()),
                    x + 12, cardY + 52, half, 34);
                addSecondaryButton("ARCADE BINGO  •  4 × 4", b -> start(PartyGamesGameState.Mode.ARCADE_4X4),
                    x + half + gap, cardY + 52, half, 34);
            }
            case TUTORIAL -> {
                addSecondaryButton("ONE LINE", b -> PartyGamesAudio.playTutorialStep(1), x + 12, top + 90, half, 32);
                addSecondaryButton("A PATTERN", b -> PartyGamesAudio.playTutorialStep(2), x + half + gap, top + 90, half, 32);
                addPrimaryButton("FULL HOUSE", b -> PartyGamesAudio.playTutorialStep(3), centre - 95, top + 142, 190, 32);
            }
            case SHOP -> {
                int itemW = half;
                addShopItem(x + 12, top + 64, itemW, "wolf", "WOLF PET PACK", 250);
                addShopItem(x + half + gap, top + 64, itemW, "toy_duck", "TOY DUCK", 90);
                addShopItem(x + 12, top + 108, itemW, "mini_bee", "MINI BEE", 120);
                addShopItem(x + half + gap, top + 108, itemW, "crown", "GOLDEN CROWN", 160);
                addShopItem(x + 12, top + 152, itemW, "slime", "BABY SLIME", 140);
                addShopItem(x + half + gap, top + 152, itemW, "paw_trail", "PAW PRINTS", 80);
            }
            case PARTY -> {
                addPrimaryButton("CREATE PARTY", b -> {}, x + 12, this.height - 76, 170, 34);
                addSecondaryButton("JOIN PARTY", b -> show(Page.CODE), x + 194, this.height - 76,
                    Math.max(140, Math.min(180, w - 206)), 34);
            }
            case CODE -> {
                addSecondaryButton("BACK TO PARTY", b -> show(Page.PARTY), x + 12, this.height - 76, 160, 32);
            }
        }

        addRenderableWidget(Button.builder(Component.literal("✕"), b -> onClose())
            .bounds(this.width - 38, 12, 26, 24).build());
    }

    private void addNavButton(String label, Page target, int x, int y, int width) {
        addRenderableWidget(Button.builder(Component.literal(label), b -> show(target))
            .bounds(x, y, width, 30).build());
    }

    private void addPrimaryButton(String label, java.util.function.Consumer<Button> action,
                                  int x, int y, int width, int height) {
        addRenderableWidget(Button.builder(Component.literal(label), button -> action.accept(button))
            .bounds(x, y, width, height).build());
    }

    private void addSecondaryButton(String label, java.util.function.Consumer<Button> action,
                                    int x, int y, int width, int height) {
        addRenderableWidget(Button.builder(Component.literal(label), button -> action.accept(button))
            .bounds(x, y, width, height).build());
    }

    private String shopItemLabel(String id, String name, int price) {
        if (CosmeticProfile.isOwned(id)) return CosmeticProfile.isEquipped(id) ? "EQUIPPED  •  " + name : "EQUIP  •  " + name;
        return name + "  •  " + price + " BINGOLD";
    }

    private void addShopItem(int x, int y, int width, String id, String name, int price) {
        addSecondaryButton(shopItemLabel(id, name, price), b -> {
            CosmeticProfile.buyOrEquip(id, price);
            show(Page.SHOP);
        }, x, y, width, 34);
    }

    private void start(PartyGamesGameState.Mode mode) {
        PartyGamesGameState.mode = mode;
        Minecraft.getInstance().gui.setScreen(new PartyGamesTutorialScreen(mode, null));
    }

    public static void startImageBingo(PartyGamesImageTheme.Theme theme) {
        PartyGamesGameState.mode = PartyGamesGameState.Mode.IMAGE_5X5;
        PartyGamesGameState.imageTheme = theme;
        Minecraft.getInstance().gui.setScreen(new PartyGamesTutorialScreen(PartyGamesGameState.Mode.IMAGE_5X5, theme));
    }

    private void drawImage(GuiGraphicsExtractor graphics, Identifier image, int x, int y, int width, int height) {
        graphics.blit(image, x, y, width, height, 0.0F, 1.0F, 0.0F, 1.0F);
    }

    private void panel(GuiGraphicsExtractor graphics, int x, int y, int w, int h, int color) {
        graphics.fill(x, y, x + w, y + h, color);
        graphics.fill(x, y, x + w, y + 2, 0xFFFFC94A);
    }

    private void label(GuiGraphicsExtractor graphics, String value, int x, int y, int color) {
        graphics.centeredText(this.font, Component.literal(value), x, y, color);
    }

    private void centered(GuiGraphicsExtractor graphics, String value, int x, int y, int color) {
        graphics.centeredText(this.font, Component.literal(value), x, y, color);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        int x = contentLeft();
        int w = contentWidth();
        int centre = x + w / 2;

        graphics.fill(0, 0, this.width, this.height, 0xFF080D18);
        graphics.fill(0, 0, NAV_WIDTH, this.height, 0xFF101A2B);
        graphics.fill(NAV_WIDTH - 2, 0, NAV_WIDTH, this.height, 0xFFFFC94A);
        graphics.fill(18, 22, 56, 60, 0xFFFFC94A);
        centered(graphics, "B", 37, 33, 0xFF111827);
        label(graphics, "BINGO CLUB", 66, 29, 0xFFFFFFFF);
        label(graphics, "PARTY GAMES", 66, 43, 0xFF9EADC2);
        label(graphics, "YOUR NIGHT. YOUR NUMBERS.", 20, this.height - 42, 0xFF8393AA);

        // Navigation rail highlight
        int activeY = switch (page) {
            case HOME -> Math.max(74, this.height / 2 - 118);
            case MODES -> Math.max(74, this.height / 2 - 118) + 42;
            case PARTY, CODE -> Math.max(74, this.height / 2 - 118) + 84;
            case SHOP -> Math.max(74, this.height / 2 - 118) + 126;
            case TUTORIAL -> Math.max(74, this.height / 2 - 118) + 168;
        };
        graphics.fill(10, activeY - 3, 14, activeY + 32, 0xFFFFC94A);

        label(graphics, "BINGO CLUB  /  " + page.name().replace('_', ' '), x + 12, 18, 0xFF8FA2BB);
        super.extractRenderState(graphics, mouseX, mouseY, delta);

        switch (page) {
            case HOME -> {
                int heroY = 48;
                int heroH = Math.max(170, this.height - 164);
                panel(graphics, x + 8, heroY, w - 16, heroH, 0xFF17243A);
                int imageW = Math.min(w - 32, Math.max(180, (w - 32) * 2 / 3));
                int imageH = heroH - 4;
                drawImage(graphics, HERO_IMAGE, x + w - imageW - 10, heroY + 2, imageW, imageH);
                graphics.fill(x + 8, heroY + 2, x + w - imageW + 2, heroY + heroH - 2, 0xF0101B2D);
                label(graphics, "THE BIG NIGHT", x + 28, heroY + 28, 0xFFFFD45A);
                label(graphics, "BINGO", x + 24, heroY + 58, 0xFFFFFFFF);
                label(graphics, "IS BACK.", x + 24, heroY + 82, 0xFFFFD45A);
                label(graphics, "Pick your game. Bring your friends.", x + 28, heroY + 116, 0xFFD6E0EF);
                label(graphics, "Win rounds. Earn Bingold. Make it yours.", x + 28, heroY + 132, 0xFFB2C1D4);
                int tileY = heroY + heroH - 62;
                panel(graphics, x + 22, tileY, 88, 46, 0xFF202F48);
                panel(graphics, x + 118, tileY, 88, 46, 0xFF202F48);
                panel(graphics, x + 214, tileY, 88, 46, 0xFF202F48);
                centered(graphics, "90 BALL", x + 66, tileY + 17, 0xFFFFFFFF);
                centered(graphics, "IMAGE", x + 162, tileY + 17, 0xFFFFFFFF);
                centered(graphics, "ARCADE", x + 258, tileY + 17, 0xFFFFFFFF);
                label(graphics, "BINGOLD  " + CosmeticProfile.bingold(), x + 24, this.height - 112, 0xFFFFD45A);
            }
            case MODES -> {
                panel(graphics, x + 8, 48, w - 16, this.height - 116, 0xFF17243A);
                label(graphics, "CHOOSE YOUR GAME", x + 24, 76, 0xFFFFFFFF);
                label(graphics, "Four ways to play. One big BINGO.", x + 24, 96, 0xFFB2C1D4);
                int rowY = 144;
                int half = (w - 36) / 2;
                panel(graphics, x + 12, rowY, half, 78, 0xFF20334E);
                panel(graphics, x + 24 + half, rowY, half, 78, 0xFF20334E);
                drawImage(graphics, FOOD_IMAGE, x + half - 8, rowY + 6, 64, 64);
                drawImage(graphics, MARVEL_IMAGE, x + w - 88, rowY + 6, 64, 64);
                centered(graphics, "BRITISH", x + 12 + half / 2, rowY + 27, 0xFFFFFFFF);
                centered(graphics, "AMERICAN", x + 24 + half + half / 2, rowY + 27, 0xFFFFFFFF);
                label(graphics, "IMAGE BINGO  •  FORTNITE / MARVEL / DISNEY / FOOD", x + 24, rowY + 100, 0xFFFFD45A);
                label(graphics, "ARCADE BINGO  •  FAST 4 × 4 CARDS", x + 24, rowY + 118, 0xFFFFD45A);
            }
            case SHOP -> {
                panel(graphics, x + 8, 48, w - 16, this.height - 116, 0xFF17243A);
                label(graphics, "THE BINGOLD SHOP", x + 24, 76, 0xFFFFFFFF);
                label(graphics, "Your balance: " + CosmeticProfile.bingold() + " BINGOLD", x + 24, 96, 0xFFFFD45A);
                label(graphics, "Unlock companions and cosmetics. Earn Bingold by playing.", x + 24, 116, 0xFFB2C1D4);
            }
            case PARTY -> {
                panel(graphics, x + 8, 48, w - 16, this.height - 116, 0xFF17243A);
                label(graphics, "YOUR PARTY", x + 24, 76, 0xFFFFFFFF);
                label(graphics, "Bring your friends into the next Bingo night.", x + 24, 96, 0xFFB2C1D4);
                int slotY = 142;
                int slots = Math.min(4, Math.max(2, (w - 48) / 132));
                for (int i = 0; i < slots; i++) {
                    int slotX = x + 18 + i * ((w - 48) / slots);
                    panel(graphics, slotX, slotY, Math.max(90, (w - 60) / slots), 112,
                        i == 0 ? 0xFF263A56 : 0xFF1C2A40);
                    centered(graphics, i == 0 ? "YOU" : "OPEN SLOT", slotX + Math.max(90, (w - 60) / slots) / 2,
                        slotY + 22, i == 0 ? 0xFFFFD45A : 0xFF9EADC2);
                    centered(graphics, i == 0 ? "LOCAL PLAYER" : "WAITING FOR PLAYER",
                        slotX + Math.max(90, (w - 60) / slots) / 2, slotY + 74, 0xFFD6E0EF);
                }
                label(graphics, "PLAYER HEADS  •  READY STATUS  •  EQUIPPED COMPANIONS", x + 24, slotY + 132, 0xFFFFD45A);
                label(graphics, "The live player list appears here when lobby connections are enabled.", x + 24, slotY + 150, 0xFFB2C1D4);
            }
            case CODE -> {
                panel(graphics, x + 8, 48, w - 16, this.height - 116, 0xFF17243A);
                label(graphics, "JOIN A PRIVATE PARTY", x + 24, 76, 0xFFFFFFFF);
                label(graphics, "Enter your friend's six-character lobby code.", x + 24, 98, 0xFFB2C1D4);
                centered(graphics, "—  —  —  —  —  —", centre, 164, 0xFFFFD45A);
                label(graphics, "Lobby code entry will activate with multiplayer relay support.", x + 24, 208, 0xFFB2C1D4);
            }
            case TUTORIAL -> {
                panel(graphics, x + 8, 48, w - 16, this.height - 116, 0xFF17243A);
                label(graphics, "HOW TO PLAY", x + 24, 76, 0xFFFFFFFF);
                label(graphics, "01   Match the numbers or pictures on your card.", x + 24, 120, 0xFFD6E0EF);
                label(graphics, "02   Complete the pattern announced for the round.", x + 24, 148, 0xFFD6E0EF);
                label(graphics, "03   Call BINGO when you've completed it!", x + 24, 176, 0xFFFFD45A);
                label(graphics, "Use the voice buttons below to hear the game calls.", x + 24, 214, 0xFFB2C1D4);
            }
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
