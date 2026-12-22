package uk.bendiebuildstudios.partygames;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class PartyGamesMenuScreen extends Screen {
    private enum Page { HOME, MODES, SHOP, PARTY, CODE, TUTORIAL }
    private Page page = Page.HOME;

    public PartyGamesMenuScreen() { super(Component.literal("Minecraft Party Games")); }

    private void show(Page next) {
        page = next;
        this.clearWidgets();
        this.init();
    }

    @Override
    protected void init() {
        int centre = this.width / 2;
        int panelW = Math.min(460, this.width - 28);
        int buttonW = Math.min(190, (panelW - 36) / 2);
        int gap = 12;
        int left = centre - buttonW - gap / 2;
        int right = centre + gap / 2;
        int top = this.height / 2 - 48;

        switch (page) {
            case HOME -> {
                this.addRenderableWidget(Button.builder(Component.literal("PLAY BINGO"), b -> show(Page.MODES))
                    .bounds(left, top, buttonW, 30).build());
                this.addRenderableWidget(Button.builder(Component.literal("SHOP"), b -> show(Page.SHOP))
                    .bounds(right, top, buttonW, 30).build());
                this.addRenderableWidget(Button.builder(Component.literal("PARTY"), b -> show(Page.PARTY))
                    .bounds(left, top + 42, buttonW, 30).build());
                this.addRenderableWidget(Button.builder(Component.literal("ENTER CODE"), b -> show(Page.CODE))
                    .bounds(right, top + 42, buttonW, 30).build());
                this.addRenderableWidget(Button.builder(Component.literal("HOW TO PLAY"), b -> show(Page.TUTORIAL))
                    .bounds(centre - 66, top + 84, 132, 22).build());
                this.addRenderableWidget(Button.builder(Component.literal("X"), b -> onClose())
                    .bounds(centre + panelW / 2 - 34, top - 56, 24, 22).build());
            }
            case MODES -> {
                this.addRenderableWidget(Button.builder(Component.literal("BRITISH • 90 BALL"), b -> start(PartyGamesGameState.Mode.BRITISH_90))
                    .bounds(left, top, buttonW, 28).build());
                this.addRenderableWidget(Button.builder(Component.literal("AMERICAN • 75 BALL"), b -> start(PartyGamesGameState.Mode.AMERICAN_75))
                    .bounds(right, top, buttonW, 28).build());
                this.addRenderableWidget(Button.builder(Component.literal("IMAGE BINGO • 5×5"), b ->
                    Minecraft.getInstance().gui.setScreen(new PartyGamesThemeScreen()))
                    .bounds(left, top + 40, buttonW, 28).build());
                this.addRenderableWidget(Button.builder(Component.literal("ARCADE BINGO • 4×4"), b -> start(PartyGamesGameState.Mode.ARCADE_4X4))
                    .bounds(right, top + 40, buttonW, 28).build());
                this.addRenderableWidget(Button.builder(Component.literal("BACK"), b -> show(Page.HOME))
                    .bounds(centre - 54, top + 88, 108, 22).build());
            }
            case TUTORIAL -> {
                this.addRenderableWidget(Button.builder(Component.literal("PLAY: ONE LINE"), b -> PartyGamesAudio.playTutorialStep(1))
                    .bounds(left, top + 54, buttonW, 26).build());
                this.addRenderableWidget(Button.builder(Component.literal("PLAY: A PATTERN"), b -> PartyGamesAudio.playTutorialStep(2))
                    .bounds(right, top + 54, buttonW, 26).build());
                this.addRenderableWidget(Button.builder(Component.literal("PLAY: FULL HOUSE"), b -> PartyGamesAudio.playTutorialStep(3))
                    .bounds(centre - 95, top + 82, 190, 26).build());
                this.addRenderableWidget(Button.builder(Component.literal("BACK"), b -> show(Page.HOME))
                    .bounds(centre - 54, top + 140, 108, 22).build());
            }
            case SHOP -> {
                addShopItem(left, top, buttonW, "wolf", "WOLF PET PACK", 250);
                addShopItem(right, top, buttonW, "toy_duck", "TOY DUCK", 90);
                addShopItem(left, top + 34, buttonW, "mini_bee", "MINI BEE", 120);
                addShopItem(right, top + 34, buttonW, "crown", "GOLDEN CROWN", 160);
                addShopItem(left, top + 68, buttonW, "slime", "BABY SLIME", 140);
                addShopItem(right, top + 68, buttonW, "paw_trail", "PAW PRINTS", 80);
                this.addRenderableWidget(Button.builder(Component.literal("BACK"), b -> show(Page.HOME))
                    .bounds(centre - 54, top + 108, 108, 22).build());
            }
            case PARTY, CODE -> {
                this.addRenderableWidget(Button.builder(Component.literal("BACK"), b -> show(Page.HOME))
                    .bounds(centre - 54, top + 88, 108, 22).build());
            }
        }
    }

    private String shopItemLabel(String id, String name, int price) {
        if (CosmeticProfile.isOwned(id)) return CosmeticProfile.isEquipped(id) ? "EQUIPPED • " + name : "EQUIP • " + name;
        return name + " • " + price + " BINGOLD";
    }

    private void addShopItem(int x, int y, int width, String id, String name, int price) {
        this.addRenderableWidget(Button.builder(Component.literal(shopItemLabel(id, name, price)), b -> {
            CosmeticProfile.buyOrEquip(id, price);
            show(Page.SHOP);
        }).bounds(x, y, width, 28).build());
    }

    private void start(PartyGamesGameState.Mode mode) {
        PartyGamesGameState.start(mode);
        Minecraft.getInstance().gui.setScreen(new PartyGamesGameScreen());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        int centre = this.width / 2;
        int panelW = Math.min(460, this.width - 28);
        int left = centre - panelW / 2;
        int top = this.height / 2 - (page == Page.SHOP ? 150 : 116);
        graphics.fill(0, 0, this.width, this.height, 0xD9080D16);
        int panelHeight = page == Page.TUTORIAL ? 240 : page == Page.SHOP ? 300 : 190;
        graphics.fill(left, top, left + panelW, top + panelHeight, 0xF0192230);
        graphics.fill(left + 2, top + 2, left + panelW - 2, top + 5, 0xFFFFC94A);
        super.extractRenderState(graphics, mouseX, mouseY, delta);

        String heading = switch (page) {
            case HOME -> "MINECRAFT PARTY GAMES";
            case MODES -> "CHOOSE YOUR BINGO";
            case SHOP -> "THE SHOP";
            case PARTY -> "YOUR PARTY";
            case CODE -> "JOIN A PRIVATE LOBBY";
            case TUTORIAL -> "HOW TO PLAY BINGO";
        };
        graphics.centeredText(this.font, Component.literal(heading), centre, top + 18, 0xFFFFD45A);

        switch (page) {
            case HOME -> {
                graphics.centeredText(this.font, Component.literal("BINGO NIGHT"), centre, top + 40, 0xFFFFFFFF);
                graphics.centeredText(this.font, Component.literal("Play together. Mark your card. Call BINGO!"), centre, top + 66, 0xFFB9C7D8);
                graphics.centeredText(this.font, Component.literal("PLAY  •  SHOP  •  PARTY  •  PRIVATE CODE"), centre, top + 164, 0xFF91A5BB);
            }
            case MODES -> {
                graphics.centeredText(this.font, Component.literal("Choose a game to start a round."), centre, top + 58, 0xFFB9C7D8);
                graphics.centeredText(this.font, Component.literal("British  •  American  •  Image  •  Arcade"), centre, top + 164, 0xFF91A5BB);
            }
            case SHOP -> {
                graphics.centeredText(this.font, Component.literal("BINGOLD: " + CosmeticProfile.bingold()), centre, top + 255, 0xFFFFD45A);
                graphics.centeredText(this.font, Component.literal("Win a round to earn 35 Bingold."), centre, top + 273, 0xFF91A5BB);
                graphics.centeredText(this.font, Component.literal("Buy once • Equip or swap whenever you like."), centre, top + 288, 0xFF91A5BB);
            }
            case PARTY -> {
                graphics.centeredText(this.font, Component.literal("Party members, player heads and the host crown."), centre, top + 70, 0xFFFFFFFF);
                graphics.centeredText(this.font, Component.literal("The multiplayer relay still needs connecting to the mod."), centre, top + 91, 0xFFFFD45A);
                graphics.centeredText(this.font, Component.literal("No connected players can be shown yet."), centre, top + 164, 0xFF91A5BB);
            }
            case CODE -> {
                graphics.centeredText(this.font, Component.literal("Private six-character lobby codes will go here."), centre, top + 70, 0xFFFFFFFF);
                graphics.centeredText(this.font, Component.literal("Code entry cannot join a lobby until relay support is connected."), centre, top + 91, 0xFFFFD45A);
                graphics.centeredText(this.font, Component.literal("The keypad is not active yet."), centre, top + 164, 0xFF91A5BB);
            }
            case TUTORIAL -> {
                graphics.centeredText(this.font, Component.literal("1. Get one complete line across your card."), centre, top + 76, 0xFFFFFFFF);
                graphics.centeredText(this.font, Component.literal("2. Complete the pattern shown for that round."), centre, top + 94, 0xFFFFFFFF);
                graphics.centeredText(this.font, Component.literal("3. Mark every required space for a FULL HOUSE."), centre, top + 112, 0xFFFFFFFF);
                graphics.centeredText(this.font, Component.literal("Press each button to hear the supplied announcement."), centre, top + 164, 0xFF91A5BB);
            }
        }
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
