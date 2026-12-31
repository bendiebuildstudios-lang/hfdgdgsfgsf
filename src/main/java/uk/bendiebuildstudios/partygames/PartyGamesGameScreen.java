package uk.bendiebuildstudios.partygames;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import com.mojang.authlib.GameProfile;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.entity.EntityType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.animal.bee.Bee;
import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.cubemob.Slime;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.network.chat.Component;

public final class PartyGamesGameScreen extends Screen {
    private static final int BRITISH_CELL_WIDTH = 27;
    private static final int BRITISH_CELL_HEIGHT = 18;
    private static final int BRITISH_TICKET_GAP = 8;
    private static final int STANDARD_CELL_WIDTH = 48;
    private static final int STANDARD_CELL_HEIGHT = 31;
    private static final int IMAGE_CELL_WIDTH = 58;
    private static final int IMAGE_CELL_HEIGHT = 48;
    private static final int ARCADE_CELL_WIDTH = 62;
    private static final int ARCADE_CELL_HEIGHT = 42;
    private static final Map<String, PlayerSkin> PARTY_SKINS = new ConcurrentHashMap<>();
    private static final Set<String> PENDING_SKINS = ConcurrentHashMap.newKeySet();

    public PartyGamesGameScreen() { super(Component.literal("Bingo")); }

    @Override
    protected void init() {
        int centre = this.width / 2;
        int bottom = this.height - 34;
        this.addRenderableWidget(Button.builder(Component.literal("BINGO!"), b -> {
            try {
                if (!PartyGamesGameState.claimBingo()) PartyGamesAudio.playInvalidBingo();
            } catch (RuntimeException error) {
                PartyGamesAudio.playInvalidBingo();
                if (Minecraft.getInstance().player != null) {
                    Minecraft.getInstance().player.sendSystemMessage(
                        Component.literal("Bingo claim failed safely: " + error.getClass().getSimpleName()));
                }
            }
        }).bounds(this.width - 132, this.height - 46, 116, 30).build());
        this.addRenderableWidget(Button.builder(Component.literal("X"), b ->
            Minecraft.getInstance().gui.setScreen(null)
        ).bounds(this.width - 34, 8, 24, 22).build());
        var popout=Button.builder(Component.literal("POPOUT"),b->PartyBingoPopout.open())
            .bounds(this.width-122,13,82,17).build();
        popout.active=PartyGamesGameState.active&&!PartyGamesGameState.won;
        this.addRenderableWidget(popout);
        this.addRenderableWidget(Button.builder(Component.literal("HOST END GAME"), b -> {
            if (!PartyGamesRelayClient.isConnected() || PartyGamesRelayClient.isHost())
                PartyGamesGameState.endByHost();
        }).bounds(12, 8, 118, 22).build());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        // This is the dedicated full-card screen, not a transparent overlay on
        // the world/chat popout. Paint an opaque backing so HUD/world elements vanish.
        graphics.fill(0, 0, this.width, this.height, 0xFF101522);
        // Redraw the two controls after the opaque backing covers the world HUD.
        graphics.fill(12, 8, 130, 30, 0xFF1679D2);
        graphics.fill(14, 10, 128, 28, 0xFF258FEA);
        graphics.centeredText(this.font, Component.literal("HOST END GAME"), 71, 14, 0xFFFFFFFF);
        graphics.fill(this.width - 34, 8, this.width - 10, 30, 0xFF1679D2);
        graphics.centeredText(this.font, Component.literal("X"), this.width - 22, 14, 0xFFFFFFFF);
        if(PartyGamesGameState.active&&!PartyGamesGameState.won){
            PartyHudStyle.button(graphics,this.width-122,13,82,17,PartyHudStyle.MINT);
            graphics.centeredText(font,Component.literal("POPOUT ↗"),this.width-81,18,0xff172532);
        }
        int centre = this.width / 2;
        List<PartyGamesGameState.WinnerCard> claimWinners = PartyGamesGameState.roundClaimed
            ? PartyGamesGameState.winnerCardsForStage(PartyGamesGameState.roundStage) : List.of();
        int claimWinnerIndex = claimWinners.isEmpty() ? 0
            : (int)((System.currentTimeMillis() / 4000L) % claimWinners.size());
        PartyGamesGameState.WinnerCard claimWinner = claimWinners.isEmpty() ? null : claimWinners.get(claimWinnerIndex);
        int[][][] displayCards = PartyGamesGameState.cards;
        boolean[][][] displayMarks = PartyGamesGameState.markedCards;
        int boardBottomForCaption = -1;
        graphics.centeredText(this.font, Component.literal("🪙 " + CosmeticProfile.bingold()),
            this.width - 68, 5, 0xFFFFE45C);
        graphics.centeredText(this.font, Component.literal(PartyGamesGameState.modeName()), centre, 5, 0xFFFFE45C);
        if (!PartyBingoPopout.hideEntireGui() && PartyBingoPopout.mainPlayersVisible()) drawPartyHeads(graphics, this.width, 32);

        if (PartyGamesGameState.active && !PartyGamesGameState.won) {
        if (!PartyBingoPopout.hideCountdown() && !PartyBingoPopout.hideEntireGui()) {
            // Countdown remains centred at the top; Menu is in the top-right corner.
            int barWidth = 180;
            int barLeft = centre - barWidth / 2;
            graphics.fill(barLeft - 1, 19, barLeft + barWidth + 1, 29, 0xFF101010);
            graphics.fill(barLeft, 20, barLeft + barWidth, 28, 0xFF353535);
            int fill = Math.round(barWidth * PartyGamesGameState.callTimerProgress());
            if (fill > 0) graphics.fill(barLeft, 20, barLeft + fill, 28, 0xFF36C96B);
            int seconds = (PartyGamesGameState.ticksUntilNextCall() + 19) / 20;
            if (PartyGamesGameState.mode == PartyGamesGameState.Mode.AMERICAN_75) seconds = Math.min(10, seconds);
            graphics.centeredText(this.font, Component.literal(PartyGamesGameState.countdownActive()
                ? PartyGamesGameState.countdownLabel()
                : (PartyGamesGameState.called.isEmpty() ? "First call in " : "Next call in ") + seconds + "s"),
                centre, 31, PartyGamesGameState.countdownActive() ? 0xFFFFE45C : 0xFFFFFFFF);
    
            }

        if (!PartyBingoPopout.hideRecentCalls()) {
            // Four previous calls stay compact; the newest/current call is larger
            // and visually distinct in the fifth (right-most) slot.
            List<Integer> recent = PartyGamesGameState.recentCalls();
            int smallW = 28, smallH = 22, currentW = 42, currentH = 34, gap = 5;
            int stripW = smallW * 4 + currentW + gap * 4;
            int stripX = centre - stripW / 2;
            graphics.fill(stripX - 8, 37, stripX + stripW + 8, 77, 0xAA101318);

            for (int slot = 0; slot < 5; slot++) {
                boolean currentSlot = slot == 4;
                int boxW = currentSlot ? currentW : smallW;
                int boxH = currentSlot ? currentH : smallH;
                int x = stripX + slot * (smallW + gap);
                int y = 57 - boxH / 2;
                graphics.fill(x, y, x + boxW, y + boxH, 0xFF111318);
            }

            int firstSlot = 5 - recent.size();
            for (int i = 0; i < recent.size(); i++) {
                int slot = firstSlot + i;
                boolean isCurrent = slot == 4;
                int boxW = isCurrent ? currentW : smallW;
                int boxH = isCurrent ? currentH : smallH;
                int x = stripX + slot * (smallW + gap);
                int y = 57 - boxH / 2;
                int recentValue = recent.get(i);
                int recentBoxColour = CosmeticProfile.hud();
                int recentTextColour = 0xFFFFFFFF;
                if (PartyGamesGameState.mode == PartyGamesGameState.Mode.ARCADE_4X4) {
                    int colourIndex = Math.min(3, Math.max(0, (recentValue - 1) / 20));
                    int[] arcadeColours = {0xFFFF5555, 0xFFFFFF55, 0xFF5599FF, 0xFFFFFFFF};
                    recentBoxColour = arcadeColours[colourIndex];
                    recentTextColour = colourIndex == 1 || colourIndex == 3 ? 0xFF17202A : 0xFFFFFFFF;
                }
                graphics.fill(x + 1, y + 1, x + boxW - 1, y + boxH - 1, recentBoxColour);
                String recentNumber = PartyGamesGameState.mode == PartyGamesGameState.Mode.ARCADE_4X4 && recentValue == 23 && PartyGamesGameState.special23Ticks > 0
                    ? "5000" : Integer.toString(recentValue);
                if (PartyGamesGameState.mode == PartyGamesGameState.Mode.AMERICAN_75) {
                    String letter = recentValue <= 15 ? "B" : recentValue <= 30 ? "I" : recentValue <= 45 ? "N" : recentValue <= 60 ? "G" : "O";
                    recentNumber = letter + recentNumber;
                }
                if (PartyGamesGameState.mode == PartyGamesGameState.Mode.IMAGE_5X5) {
                    ParkItems.draw(graphics,recentValue,
                        x + 2, y + 2, x + boxW - 2, y + boxH - 2, 0.0F, 1.0F, 0.0F, 1.0F);
                } else if (isCurrent) {
                    graphics.pose().pushMatrix();
                    graphics.pose().scale(1.45F, 1.45F);
                    graphics.centeredText(this.font, Component.literal(recentNumber),
                        Math.round((x + boxW / 2.0F) / 1.45F), Math.round((y + boxH / 2.0F - 5) / 1.45F), recentTextColour);
                    graphics.pose().popMatrix();
                } else {
                    graphics.centeredText(this.font, Component.literal(recentNumber),
                        x + boxW / 2, y + 5, recentTextColour);
                }
            }
        }
        // Stage label is drawn directly above the announcer so the active
        // milestone is visually associated with the host.\n

        // The current call is displayed prominently on the left side.
        int latest = PartyGamesGameState.called.isEmpty() ? -1 : PartyGamesGameState.called.get(PartyGamesGameState.called.size() - 1);
        int callPanelX = 12;
        int callPanelY = Math.max(24, this.height / 2 - 132);
        int volumePanelY = Math.max(24, this.height / 2 - 122);
        graphics.fill(callPanelX, callPanelY, callPanelX + 112, callPanelY + 84, CosmeticProfile.hud());
        graphics.fill(callPanelX, callPanelY + 80, callPanelX + 112, callPanelY + 128, CosmeticProfile.hud());
        graphics.centeredText(this.font, Component.literal("NOW CALLING"), callPanelX + 56, callPanelY + 10, 0xFFFFE45C);
        if (latest > 0) {
            if (PartyGamesGameState.mode == PartyGamesGameState.Mode.ARCADE_4X4) {
                int colourIndex = Math.min(3, (latest - 1) / 20);
                String[] callColours = {"RED", "YELLOW", "BLUE", "WHITE"};
                int[] callArgb = {0xFFFF5555, 0xFFFFFF55, 0xFF5599FF, 0xFFFFFFFF};
                String displayNumber = latest == 23 && PartyGamesGameState.special23Ticks > 0 ? "5000" : Integer.toString(latest);
                graphics.centeredText(this.font, Component.literal(callColours[colourIndex] + " " + displayNumber),
                    callPanelX + 56, callPanelY + 35, callArgb[colourIndex]);
            } else if(PartyGamesGameState.mode==PartyGamesGameState.Mode.IMAGE_5X5){
                ParkItems.draw(graphics,latest,callPanelX+28,callPanelY+22,callPanelX+84,callPanelY+80,0.0F,1.0F,0.0F,1.0F);
                if (PartyGamesGameState.imageTheme == PartyGamesImageTheme.Theme.MARVEL
                    && PartyGamesGameState.imageTheme.imageId(latest).equals("to")
                    && (PartyGamesAudio.currentCaption().startsWith("A pile of ash")
                        || PartyGamesAudio.currentCaption().startsWith("Sorry Tony"))) {
                    drawTonyCoffin(graphics,callPanelX+84,callPanelY+35);
                }
                graphics.centeredText(this.font,Component.literal(PartyGamesGameState.imageTheme.imageName(latest)),callPanelX+56,callPanelY+85,0xFFFFFFFF);
            } else {
                String callText=Integer.toString(latest);
                if(PartyGamesGameState.mode==PartyGamesGameState.Mode.AMERICAN_75){
                    String letter=latest<=15?"B":latest<=30?"I":latest<=45?"N":latest<=60?"G":"O";
                    callText=letter+" "+latest;
                }
                graphics.pose().pushMatrix();
                graphics.pose().scale(3.4F, 3.4F);
                graphics.centeredText(this.font, Component.literal(callText), Math.round((callPanelX + 56) / 3.4F), Math.round((callPanelY + 33) / 3.4F), 0xFFFFFF55);
                graphics.pose().popMatrix();
            }
        } else {
            graphics.centeredText(this.font, Component.literal("---"), callPanelX + 56, callPanelY + 48, 0xFFFFFFFF);
        }
        // Clickable volume slider.
        graphics.centeredText(this.font, Component.literal("VOLUME"), callPanelX + 56, volumePanelY + 90, 0xFFDAE4FF);
        graphics.fill(callPanelX + 12, volumePanelY + 103, callPanelX + 100, volumePanelY + 109, 0xFF343B46);
        graphics.fill(callPanelX + 12, volumePanelY + 109,
            callPanelX + 12 + Math.round(88 * PartyGamesAudio.sliderPosition()), volumePanelY + 115, 0xFFFFE45C);
        graphics.fill(callPanelX + 9 + Math.round(88 * PartyGamesAudio.sliderPosition()), volumePanelY + 100,
            callPanelX + 15 + Math.round(88 * PartyGamesAudio.sliderPosition()), volumePanelY + 112, 0xFFFFFFFF);

        if (PartyBingoPopout.mainCardVisible() && (PartyGamesGameState.active || PartyGamesGameState.won)) {
        boolean blinkWinner = claimWinner != null && ((System.currentTimeMillis() / 350L) & 1L) == 0L;
        if (PartyGamesGameState.mode == PartyGamesGameState.Mode.BRITISH_90) {
            int cellW = BRITISH_CELL_WIDTH;
            int cellH = BRITISH_CELL_HEIGHT;
            int ticketHeight = 3 * cellH + 15;
            int startY = Math.max(110, (this.height - 156 - 3 * ticketHeight) / 2);
            int startX = centre - (9 * cellW) / 2;
            for (int ticket = 0; ticket < 3; ticket++) {
                int headerY = startY + ticket * (ticketHeight + BRITISH_TICKET_GAP);
                graphics.centeredText(this.font, Component.literal("TICKET " + (ticket + 1)), centre, headerY, 0xFFFFE45C);
                int gridY = headerY + 12;
                int outline = 0xFFE2E8FF;
                int right = startX + 9 * cellW;
                int bottom = gridY + 3 * cellH;
                graphics.fill(startX, gridY, right, bottom, CosmeticProfile.cardColour());
                graphics.fill(startX - 3, gridY - 3, right + 3, gridY, outline);
                graphics.fill(startX - 3, bottom, right + 3, bottom + 3, outline);
                graphics.fill(startX - 3, gridY, startX, bottom, outline);
                graphics.fill(right, gridY, right + 3, bottom, outline);
                for (int r = 0; r < 3; r++) for (int c = 0; c < 9; c++) {
                    int x = startX + c * cellW;
                    int y = gridY + r * cellH;
                    int number = displayCards[ticket][r][c];
                    boolean marked = displayMarks[ticket][r][c];
                    boolean called = number > 0 && PartyGamesGameState.called.contains(number)
                        && (!PartyGamesGameState.recentCalls().contains(number)
                            || PartyGamesGameState.called.size() >= PartyGamesGameState.maximumCalls());
                    int bg = number == 0 ? CosmeticProfile.cardColour() : marked ? CosmeticProfile.markColour() : called ? 0xFFFFE45C : PartyGamesGameState.roundStage == 1 && PartyGamesGameState.winningPattern[r][c] ? 0xFF9C69E8 : CosmeticProfile.cardColour();
                    graphics.fill(x, y, x + cellW - 1, y + cellH - 1, bg);
                    graphics.fill(x, y, x + cellW - 1, y + 1, 0xFFE2E8FF);
                    graphics.fill(x, y + cellH - 2, x + cellW - 1, y + cellH - 1, 0xFFE2E8FF);
                    graphics.fill(x, y, x + 1, y + cellH - 1, 0xFFE2E8FF);
                    graphics.fill(x + cellW - 2, y, x + cellW - 1, y + cellH - 1, 0xFFE2E8FF);
                    if (number > 0) graphics.centeredText(this.font, Component.literal(Integer.toString(number)), x + cellW / 2, y + 2, 0xFFFFFFFF);
                    if (!marked && called) drawCallOutline(graphics, x, y, cellW - 1, cellH - 1);
                    if (claimWinner != null && blinkWinner && PartyBingoPopout.isWinningSquare(displayCards, displayMarks, ticket, r, c)) PartyBingoPopout.drawRedOutline(graphics, x, y, cellW - 1, cellH - 1);
                    
                }
            }
        } else if (PartyGamesGameState.mode == PartyGamesGameState.Mode.ARCADE_4X4) {
            int cellW = ARCADE_CELL_WIDTH;
            int cellH = ARCADE_CELL_HEIGHT;
            int startX = centre - (4 * cellW) / 2;
            int startY = Math.max(105, (this.height - 120 - 4 * cellH) / 2);
            boardBottomForCaption = startY + 4 * cellH;
            graphics.fill(startX, startY, startX + 4 * cellW, startY + 4 * cellH, CosmeticProfile.cardColour());
            int[] colors = {0xFFFF6685, 0xFFFFD84D, 0xFF49B8FF, 0xFFE7E9EE};
            int[] cardColours = {0xFF9B355B, 0xFF9A7A25, 0xFF285C9B, 0xFF626B9B};
            String[] names = {"RED", "YELLOW", "BLUE", "WHITE"};
            for (int c = 0; c < 4; c++) graphics.centeredText(this.font, Component.literal(names[c]), startX + c * cellW + cellW / 2, startY - 13, colors[c]);
            graphics.fill(startX - 3, startY - 3, startX + 4 * cellW, startY, 0xFFE2E8FF);
            graphics.fill(startX - 3, startY + 4 * cellH - 3, startX + 4 * cellW, startY + 4 * cellH, 0xFFE2E8FF);
            graphics.fill(startX - 3, startY, startX, startY + 4 * cellH - 3, 0xFFE2E8FF);
            graphics.fill(startX + 4 * cellW - 3, startY, startX + 4 * cellW, startY + 4 * cellH - 3, 0xFFE2E8FF);
            for (int r = 0; r < 4; r++) for (int c = 0; c < 4; c++) {
                int x = startX + c * cellW, y = startY + r * cellH;
                int number = displayCards[0][r][c];
                boolean marked = displayMarks[0][r][c];
                boolean called = number > 0 && PartyGamesGameState.called.contains(number)
                    && (!PartyGamesGameState.recentCalls().contains(number)
                        || PartyGamesGameState.called.size() >= PartyGamesGameState.maximumCalls());
                int bg = marked ? CosmeticProfile.markColour()
                    : called && (!PartyGamesGameState.recentCalls().contains(number)
                        || PartyGamesGameState.called.size() >= PartyGamesGameState.maximumCalls()) ? 0xFFFFE45C
                    : PartyGamesGameState.roundStage == 1 && PartyGamesGameState.winningPattern[r][c] ? 0xFF9C69E8
                    : cardColours[c];
                graphics.fill(x, y, x + cellW - 3, y + cellH - 3, bg);
                graphics.fill(x, y, x + cellW - 3, y + 2, 0xFFE2E8FF);
                graphics.fill(x, y + cellH - 5, x + cellW - 3, y + cellH - 3, 0xFFE2E8FF);
                graphics.fill(x, y, x + 2, y + cellH - 3, 0xFFE2E8FF);
                graphics.fill(x + cellW - 5, y, x + cellW - 3, y + cellH - 3, 0xFFE2E8FF);
                graphics.centeredText(this.font, Component.literal(Integer.toString(number)), x + (cellW - 3) / 2, y + 13, 0xFFFFFFFF);
                if (!marked && called) drawCallOutline(graphics, x, y, cellW - 3, cellH - 3);
                if (claimWinner != null && blinkWinner && PartyBingoPopout.isWinningSquare(displayCards, displayMarks, 0, r, c)) PartyBingoPopout.drawRedOutline(graphics, x, y, cellW - 3, cellH - 3);
                
            }
        } else if (PartyGamesGameState.mode == PartyGamesGameState.Mode.IMAGE_5X5) {
            int cellW = Math.max(16, Math.round(Math.max(20, Math.min(IMAGE_CELL_WIDTH, (this.width - 150) / 5)) * 0.8F));
            int cellH = Math.max(12, Math.round(Math.max(14, Math.min(IMAGE_CELL_HEIGHT, (this.height - 100) / 5)) * 0.8F));
            int startX = centre-(5*cellW)/2;
            int startY = Math.max(96, (this.height - 105 - 5 * cellH) / 2) + 8;
            boardBottomForCaption = startY + 5 * cellH;
            graphics.fill(startX, startY, startX + 5 * cellW, startY + 5 * cellH, CosmeticProfile.cardColour());
            graphics.fill(startX - 3, startY - 3, startX + 5 * cellW, startY, 0xFFE2E8FF);
            graphics.fill(startX - 3, startY + 5 * cellH - 3, startX + 5 * cellW, startY + 5 * cellH, 0xFFE2E8FF);
            graphics.fill(startX - 3, startY, startX, startY + 5 * cellH - 3, 0xFFE2E8FF);
            graphics.fill(startX + 5 * cellW - 3, startY, startX + 5 * cellW, startY + 5 * cellH - 3, 0xFFE2E8FF);
            if (PartyGamesGameState.mode == PartyGamesGameState.Mode.AMERICAN_75) {
                String[] bingoLetters={"B","I","N","G","O"};
                for(int c=0;c<5;c++){
                    int lx=startX+c*cellW+2,ly=startY-18;
                    graphics.fill(lx,ly,lx+cellW-6,ly+15,0xFF26354B);
                    graphics.fill(lx,ly,lx+cellW-6,ly+2,0xFFFFD84D);
                    graphics.centeredText(this.font,Component.literal(bingoLetters[c]),lx+(cellW-6)/2,ly+3,0xFFFFFFFF);
                }
            }
            for (int r = 0; r < 5; r++) for (int c = 0; c < 5; c++) {
                int x = startX + c * cellW;
                int y = startY + r * cellH;
                int number = displayCards[0][r][c];
                boolean marked = displayMarks[0][r][c];
                boolean called = number > 0 && PartyGamesGameState.called.contains(number);
                boolean calledOutsideRecent = called && (!PartyGamesGameState.recentCalls().contains(number)
                    || PartyGamesGameState.called.size() >= PartyGamesGameState.maximumCalls());
                int bg = number == 0 && !marked ? CosmeticProfile.cardColour() : marked ? CosmeticProfile.markColour() : called && (!PartyGamesGameState.recentCalls().contains(number) || PartyGamesGameState.called.size() >= PartyGamesGameState.maximumCalls()) ? 0xFFFFE45C : PartyGamesGameState.roundStage == 1 && PartyGamesGameState.winningPattern[r][c] ? 0xFF9C69E8 : CosmeticProfile.cardColour();
                graphics.fill(x, y, x + cellW - 2, y + cellH - 2, bg);
                graphics.fill(x, y, x + cellW - 2, y + 2, 0xFFE2E8FF);
                graphics.fill(x, y + cellH - 4, x + cellW - 2, y + cellH - 2, 0xFFE2E8FF);
                graphics.fill(x, y, x + 2, y + cellH - 2, 0xFFE2E8FF);
                graphics.fill(x + cellW - 4, y, x + cellW - 2, y + cellH - 2, 0xFFE2E8FF);
                if (number > 0) {
                    // GuiGraphicsExtractor uses destination end coordinates and
                    // normalized UV bounds (0..1) for a full texture.
                    int imageInset = PartyGamesGameState.imageTheme == PartyGamesImageTheme.Theme.DISNEY ? 1 : 3;
                    ParkItems.draw(graphics,number,
                        x + imageInset, y + imageInset, x + cellW - imageInset - 2, y + cellH - imageInset - 2,
                        0.0F, 1.0F, 0.0F, 1.0F);
                    if (!marked && called && (!PartyGamesGameState.recentCalls().contains(number) || PartyGamesGameState.called.size() >= PartyGamesGameState.maximumCalls())) {
                        graphics.fill(x, y, x + cellW - 2, y + 3, 0xFFFFD83D);
                        graphics.fill(x, y + cellH - 5, x + cellW - 2, y + cellH - 2, 0xFFFFD83D);
                        graphics.fill(x, y, x + 3, y + cellH - 2, 0xFFFFD83D);
                        graphics.fill(x + cellW - 5, y, x + cellW - 2, y + cellH - 2, 0xFFFFD83D);
                    }
                    if (claimWinner != null && blinkWinner && PartyBingoPopout.isWinningSquare(displayCards, displayMarks, 0, r, c)) PartyBingoPopout.drawRedOutline(graphics, x, y, cellW - 2, cellH - 2);
                } else {
                    // The free square is a permanent centre label, not an empty tile.
                    graphics.centeredText(this.font, Component.literal("FREE"),
                        x + (cellW - 2) / 2, y + cellH / 2 - 4, 0xFFFFFFFF);
                }
            }
        } else {
            int cellW = STANDARD_CELL_WIDTH;
            int cellH = STANDARD_CELL_HEIGHT;
            int startX = centre - (5 * cellW) / 2;
            int startY = Math.max(105, (this.height - 120 - 5 * cellH) / 2)
                + (PartyGamesGameState.mode == PartyGamesGameState.Mode.AMERICAN_75 ? 8 : 0);
            graphics.fill(startX, startY, startX + 5 * cellW, startY + 5 * cellH, CosmeticProfile.cardColour());
            graphics.fill(startX - 3, startY - 3, startX + 5 * cellW, startY, 0xFFE2E8FF);
            graphics.fill(startX - 3, startY + 5 * cellH - 3, startX + 5 * cellW, startY + 5 * cellH, 0xFFE2E8FF);
            graphics.fill(startX - 3, startY, startX, startY + 5 * cellH - 3, 0xFFE2E8FF);
            graphics.fill(startX + 5 * cellW - 3, startY, startX + 5 * cellW, startY + 5 * cellH - 3, 0xFFE2E8FF);
            for (int r = 0; r < 5; r++) for (int c = 0; c < 5; c++) {
                int x = startX + c * cellW;
                int y = startY + r * cellH;
                int number = displayCards[0][r][c];
                boolean marked = displayMarks[0][r][c];
                boolean free = (PartyGamesGameState.mode == PartyGamesGameState.Mode.AMERICAN_75 || PartyGamesGameState.mode == PartyGamesGameState.Mode.IMAGE_5X5) && r == 2 && c == 2;
                boolean called = number > 0 && PartyGamesGameState.called.contains(number)
                    && (!PartyGamesGameState.recentCalls().contains(number)
                        || PartyGamesGameState.called.size() >= PartyGamesGameState.maximumCalls());
                int bg = free && marked ? CosmeticProfile.markColour() : free ? CosmeticProfile.cardColour() : marked ? CosmeticProfile.markColour() : called ? 0xFFFFE45C : PartyGamesGameState.roundStage == 1 && PartyGamesGameState.winningPattern[r][c] ? 0xFF9C69E8 : CosmeticProfile.cardColour();
                graphics.fill(x, y, x + cellW - 2, y + cellH - 2, bg);
                graphics.fill(x, y, x + cellW - 2, y + 2, 0xFFE2E8FF);
                graphics.fill(x, y + cellH - 4, x + cellW - 2, y + cellH - 2, 0xFFE2E8FF);
                graphics.fill(x, y, x + 2, y + cellH - 2, 0xFFE2E8FF);
                graphics.fill(x + cellW - 4, y, x + cellW - 2, y + cellH - 2, 0xFFE2E8FF);
                String label = free ? "FREE" : Integer.toString(number);
                graphics.centeredText(this.font, Component.literal(label), x + (cellW - 2) / 2, y + 8, 0xFFFFFFFF);
                if (!marked && called && !free) drawCallOutline(graphics, x, y, cellW - 2, cellH - 2);
                if (claimWinner != null && blinkWinner && PartyBingoPopout.isWinningSquare(displayCards, displayMarks, 0, r, c)) PartyBingoPopout.drawRedOutline(graphics, x, y, cellW - 2, cellH - 2);
                
            }
        }

        }
        }
        if (PartyGamesGameState.active && !PartyGamesGameState.won && PartyBingoPopout.mainPetsVisible() && !CosmeticProfile.equipped().isEmpty()) drawPetPreview(graphics, this.font, 8, this.height - 146, mouseX, mouseY);
        if (claimWinner != null) {
            drawClaimWinnerCard(graphics, claimWinner, blinkWinnerForClaim());
            String winnerId = claimWinner.playerId().isBlank() ? "LOCAL" : claimWinner.playerId();
            graphics.centeredText(this.font, Component.literal("WINNER ID • " + winnerId),
                this.width / 2, this.height / 2 - 150, 0xFFFFE45C);
        } else if (PartyGamesGameState.active && !PartyGamesGameState.won) drawAnnouncer(graphics);
        String spokenCaption=PartyGamesAudio.currentCaption();
        if(PartyGamesGameState.active && !PartyGamesGameState.won && !PartyBingoPopout.hideSubtitles() && !spokenCaption.isBlank()){
            int captionWidth=Math.min(600,this.width-180);
            java.util.List<String> lines=new java.util.ArrayList<>();
            StringBuilder line=new StringBuilder();
            for(String word:spokenCaption.split("\\s+")){
                String candidate=line.isEmpty()?word:line+" "+word;
                if(this.font.width(candidate)>captionWidth&&!line.isEmpty()){
                    lines.add(line.toString());
                    line.setLength(0);
                    line.append(word);
                }else{
                    if(!line.isEmpty())line.append(' ');
                    line.append(word);
                }
            }
            if(!line.isEmpty())lines.add(line.toString());
            if(lines.size()>6){
                lines=new java.util.ArrayList<>(lines.subList(0,6));
                String last=lines.get(5);
                while(this.font.width(last+"...")>captionWidth&&last.length()>8)last=last.substring(0,last.length()-1);
                lines.set(5,last+"...");
            }
            int lineHeight=11;
            int captionBase=boardBottomForCaption>0?Math.min(this.height-58,boardBottomForCaption+18):88;
            int captionY=captionBase-(lines.size()-1)*lineHeight;
            graphics.fill(centre-captionWidth/2-8,captionY-5,centre+captionWidth/2+8,
                captionY+lines.size()*lineHeight+3,0xCC101827);
            for(int i=0;i<lines.size();i++)
                graphics.centeredText(this.font,Component.literal(lines.get(i)),centre,captionY+i*lineHeight,0xFFFFFFFF);
        }
        // Compact, clearly labelled claim button at the bottom-right.
        graphics.fill(this.width - 132, this.height - 46, this.width - 16, this.height - 16, 0xFFFFD83D);
        graphics.fill(this.width - 129, this.height - 43, this.width - 19, this.height - 19, 0xFFFFF09A);
        graphics.centeredText(this.font, Component.literal("BINGO!"), this.width - 74, this.height - 36, 0xFF17202A);

        if (PartyGamesGameState.hostEndedTicks > 0) {
            graphics.fill(centre - 190, this.height / 2 - 42, centre + 190, this.height / 2 + 42, 0xEE101010);
            graphics.centeredText(this.font, Component.literal("HOST ENDED THE GAME"), centre,
                this.height / 2 - 5, 0xFFFFE45C);
        }

        if (PartyGamesGameState.roundClaimed && !PartyGamesGameState.won) {
            graphics.fill(centre - 190, this.height / 2 - 54, centre + 190, this.height / 2 - 28, 0xEE101820);
            graphics.centeredText(this.font, Component.literal("BINGO CHECKING • " + (claimWinner == null ? "WAITING FOR CLAIMS" : PartyGamesRelayClient.playerName(claimWinner.playerId()))),
                centre, this.height / 2 - 46, 0xFFFFE45C);
            graphics.centeredText(this.font, Component.literal("More players can still claim • " + ((PartyGamesGameState.transitionTicks + 19) / 20) + "s"), centre, this.height / 2 + 23, 0xFFB8C8D8);
        }

        if (PartyGamesGameState.won) {
            int panelTop = this.height / 2 - 116;
            int panelBottom = this.height / 2 + 112;
            graphics.fill(centre - 230, panelTop, centre + 230, panelBottom, 0xF0101820);
            graphics.fill(centre - 230, panelTop, centre + 230, panelTop + 3, 0xFFFFD447);
            graphics.centeredText(this.font, Component.literal("BINGO CHAMPIONS"), centre,
                panelTop + 13, 0xFFFFE45C);
            graphics.fill(centre - 48, panelTop + 28, centre + 48, panelTop + 48, 0xFF334A6B);
            graphics.centeredText(this.font, Component.literal("SEND GG!"), centre,
                panelTop + 34, 0xFFFFFFFF);

            String[] labels = PartyGamesGameState.mode == PartyGamesGameState.Mode.BRITISH_90
                ? new String[]{"1 • ONE LINE", "2 • TWO LINES", "3 • FULL HOUSE"}
                : new String[]{"1 • LINE", "2 • PATTERN", "3 • FULL HOUSE"};
            int baseY = this.height / 2 + 70;
            int[] podiumStages = {1, 0, 2};
            int[] podiumNumbers = {2, 1, 3};
            int[] podiumHeights = {58, 86, 43};
            int[] podiumCentres = {centre - 142, centre, centre + 142};
            int[] podiumColours = {0xFFB8C2CC, 0xFFFFD447, 0xFFCD8956};
            for (int i = 0; i < 3; i++) {
                int stage = podiumStages[i];
                int podiumX = podiumCentres[i];
                int podiumTop = baseY - podiumHeights[i];
                graphics.fill(podiumX - 56, podiumTop, podiumX + 56, baseY, 0xFF263447);
                graphics.fill(podiumX - 56, podiumTop, podiumX + 56, podiumTop + 4, podiumColours[i]);
                graphics.fill(podiumX - 56, baseY - 3, podiumX + 56, baseY, podiumColours[i]);
                graphics.centeredText(this.font, Component.literal(labels[stage]), podiumX,
                    podiumTop - 25, 0xFFFFE9A6);
                List<String> winners = PartyGamesGameState.winnersForStage(stage);
                drawWinnerHeads(graphics, podiumX, podiumTop + 3, winners);
                String names = winners.stream().map(PartyGamesGameScreen::displayPlayerName)
                    .reduce((a, b) -> a + ", " + b).orElse("No winner");
                int maxNameWidth = 104;
                while (this.font.width(names) > maxNameWidth && names.length() > 4)
                    names = names.substring(0, names.length() - 4) + "...";
                graphics.centeredText(this.font, Component.literal(names), podiumX,
                    podiumTop + 18, 0xFFFFFFFF);
                graphics.centeredText(this.font, Component.literal(Integer.toString(podiumNumbers[i])),
                    podiumX, podiumTop + 34, podiumColours[i]);
            }
        }
    }

    private static void drawCallOutline(GuiGraphicsExtractor graphics, int x, int y, int w, int h) {
        int colour = 0xFFFFD83D;
        graphics.fill(x, y, x + w, y + 2, colour);
        graphics.fill(x, y + h - 2, x + w, y + h, colour);
        graphics.fill(x, y, x + 2, y + h, colour);
        graphics.fill(x + w - 2, y, x + w, y + h, colour);
    }

    private static boolean blinkWinnerForClaim() {
        return ((System.currentTimeMillis() / 350L) & 1L) == 0L;
    }

    /** Replaces the announcer with the current claimant's full-size card while claims are checked. */
    private void drawClaimWinnerCard(GuiGraphicsExtractor g, PartyGamesGameState.WinnerCard winner, boolean blink) {
        int left = this.width - 252;
        int top = this.height / 2 - 132;
        int[][][] numbers = winner.cards();
        boolean[][][] marks = winner.marks();
        String name = displayPlayerName(winner.playerId());
        g.fill(left - 8, top - 8, left + 232, top + 232, 0xEE101820);
        g.fill(left - 8, top - 8, left + 232, top - 4, 0xFFFFD447);
        g.centeredText(this.font, Component.literal("WINNER ID • " + winner.playerId()), left + 112, top + 2, 0xFFFFE45C);
        int bottom;
        if (PartyGamesGameState.mode == PartyGamesGameState.Mode.BRITISH_90) {
            int cellW = 22, cellH = 15;
            for (int ticket = 0; ticket < 3; ticket++) {
                int gridY = top + 23 + ticket * 63;
                g.centeredText(this.font, Component.literal("TICKET " + (ticket + 1)), left + 99, gridY - 10, 0xFFD8E6F5);
                for (int row = 0; row < 3; row++) for (int col = 0; col < 9; col++) {
                    int x = left + col * cellW, y = gridY + row * cellH;
                    int value = numbers[ticket][row][col];
                    boolean marked = marks[ticket][row][col];
                    g.fill(x, y, x + cellW - 1, y + cellH - 1, marked ? CosmeticProfile.markColour() : CosmeticProfile.cardColour());
                    if (value > 0) g.centeredText(this.font, Component.literal(Integer.toString(value)), x + cellW / 2, y + 3, 0xFFFFFFFF);
                    if (blink && PartyBingoPopout.isWinningSquare(numbers, marks, ticket, row, col))
                        PartyBingoPopout.drawRedOutline(g, x, y, cellW - 1, cellH - 1);
                }
            }
            bottom = top + 23 + 3 * 63 - 3;
        } else {
            int count = PartyGamesGameState.mode == PartyGamesGameState.Mode.ARCADE_4X4 ? 4 : 5;
            int cellW = count == 4 ? 40 : 36;
            int cellH = count == 4 ? 32 : 28;
            int gridW = count * cellW;
            int startX = left + (224 - gridW) / 2;
            int startY = top + 28;
            for (int row = 0; row < count; row++) for (int col = 0; col < count; col++) {
                int x = startX + col * cellW, y = startY + row * cellH;
                int value = numbers[0][row][col];
                boolean marked = marks[0][row][col];
                g.fill(x, y, x + cellW - 2, y + cellH - 2, marked ? CosmeticProfile.markColour() : CosmeticProfile.cardColour());
                if (PartyGamesGameState.mode == PartyGamesGameState.Mode.IMAGE_5X5 && value > 0) {
                    int imageInset = PartyGamesGameState.imageTheme == PartyGamesImageTheme.Theme.DISNEY ? 1 : 2;
                    ParkItems.draw(g,value, x + imageInset, y + imageInset,
                        x + cellW - imageInset - 2, y + cellH - imageInset - 2, 0.0F, 1.0F, 0.0F, 1.0F);
                } else {
                    String label = value == 0 ? "FREE" : Integer.toString(value);
                    g.centeredText(this.font, Component.literal(label), x + cellW / 2, y + cellH / 2 - 4, 0xFFFFFFFF);
                }
                if (blink && PartyBingoPopout.isWinningSquare(numbers, marks, 0, row, col))
                    PartyBingoPopout.drawRedOutline(g, x, y, cellW - 2, cellH - 2);
            }
            bottom = startY + count * cellH;
        }
        g.centeredText(this.font, Component.literal(name), left + 112, bottom + 5, 0xFFFFFFFF);
    }

    /** Party members plus the local client, including ordinary singleplayer worlds. */
    public static List<PartyGamesRelayClient.Player> displayPlayers() {
        java.util.LinkedHashMap<String, PartyGamesRelayClient.Player> merged = new java.util.LinkedHashMap<>();
        for (PartyGamesRelayClient.Player player : PartyGamesRelayClient.players()) {
            String key = player.uuid() == null || player.uuid().isBlank() ? player.id() : player.uuid();
            merged.put(key, player);
        }
        Minecraft client = Minecraft.getInstance();
        if (client.getUser() != null) {
            String uuid = client.getUser().getProfileId().toString();
            String key = uuid;
            merged.putIfAbsent(key, new PartyGamesRelayClient.Player(
                PartyGamesRelayClient.playerId().isBlank() ? "local:" + uuid : PartyGamesRelayClient.playerId(),
                "Player", PartyGamesRelayClient.isHost(), uuid));
        }
        return List.copyOf(merged.values());
    }

    private static String displayPlayerName(String id) {
        return "Player";
    }

    private static void drawWinnerHeads(GuiGraphicsExtractor graphics, int centreX, int y, List<String> winnerIds) {
        if (winnerIds.isEmpty()) return;
        Map<String, PartyGamesRelayClient.Player> byId = new java.util.LinkedHashMap<>();
        for (PartyGamesRelayClient.Player player : displayPlayers()) byId.put(player.id(), player);
        List<PartyGamesRelayClient.Player> winners = winnerIds.stream().map(byId::get)
            .filter(java.util.Objects::nonNull).toList();
        if (winners.isEmpty()) return;
        int gap = 2;
        int headSize = Math.max(5, Math.min(11, (104 - gap * (winners.size() - 1)) / winners.size()));
        int total = winners.size() * headSize + (winners.size() - 1) * gap;
        int x = centreX - total / 2;
        for (PartyGamesRelayClient.Player winner : winners) {
            try {
                UUID uuid = UUID.fromString(winner.uuid());
                PlayerSkin skin = PARTY_SKINS.get(winner.uuid());
                if (skin == null && PENDING_SKINS.add(winner.uuid())) {
                    Minecraft.getInstance().getSkinManager().get(new GameProfile(uuid, "Player"))
                        .whenComplete((result, error) -> {
                            if (result != null) result.ifPresent(value -> PARTY_SKINS.put(winner.uuid(), value));
                            PENDING_SKINS.remove(winner.uuid());
                        });
                }
                var local = Minecraft.getInstance().player;
                if (local != null && local.getUUID().equals(uuid))
                    PlayerFaceExtractor.extractRenderState(graphics, local.getSkin(), x, y, headSize);
                else if (skin != null)
                    PlayerFaceExtractor.extractRenderState(graphics, skin, x, y, headSize);
                else
                    PlayerFaceExtractor.extractRenderState(graphics, DefaultPlayerSkin.get(uuid), x, y, headSize);
            } catch (RuntimeException ignored) {
                graphics.fill(x, y, x + headSize, y + headSize, 0xFF405A7A);
                graphics.centeredText(Minecraft.getInstance().font,
                    Component.literal("P"),
                    x + headSize / 2, y + Math.max(0, headSize / 4), 0xFFFFFFFF);
            }
            x += headSize + gap;
        }
    }

    public static void drawPartyHeads(GuiGraphicsExtractor graphics, int width) {
        drawPartyHeads(graphics, width, 5);
    }

    public static void drawPartyHeads(GuiGraphicsExtractor graphics, int width, int y) {
        if (!PartyGamesGameState.hideBingoHeadsForHunger) drawPartyHeads(graphics,width,y,displayPlayers());
    }

    public static void drawPartyHeads(GuiGraphicsExtractor graphics, int width, int y, List<PartyGamesRelayClient.Player> players) {
        drawPartyHeads(graphics,width,y,players,false);
    }

    public static void drawPartyHeadsCentered(GuiGraphicsExtractor graphics,int width,int y,List<PartyGamesRelayClient.Player> players) {
        drawPartyHeads(graphics,width,y,players,true);
    }

    private static void drawPartyHeads(GuiGraphicsExtractor graphics,int width,int y,List<PartyGamesRelayClient.Player> players,boolean centered) {
        if (players.isEmpty()) return;
        int headSize = Math.min(24, Math.max(8, (width - 300) / players.size() - 4));
        int gap = headSize <= 10 ? 2 : 4;
        int totalWidth = players.size() * headSize + Math.max(0, players.size() - 1) * gap;
        int x = centered ? Math.max(8,(width-totalWidth)/2) : Math.max(8,width-48-totalWidth);
        if (!centered) {
            int labelWidth = Minecraft.getInstance().font.width("PLAYERS (" + players.size() + ")") + 12;
            graphics.fill(x - labelWidth - 5, y, x - 2, y + headSize, 0xCC101820);
            graphics.centeredText(Minecraft.getInstance().font,
                Component.literal("PLAYERS (" + players.size() + ")"),
                x - labelWidth / 2 - 3, y + Math.max(1, (headSize - 8) / 2), 0xFFFF7777);
        }
        for (PartyGamesRelayClient.Player player : players) {
            String id = player.uuid();
            try {
                UUID uuid = UUID.fromString(id);
                var connection = Minecraft.getInstance().getConnection();
                var liveInfo = connection == null ? null : connection.getPlayerInfo(uuid);
                if (liveInfo != null) {
                    PlayerFaceExtractor.extractRenderState(graphics, liveInfo.getSkin(), x, y, headSize);
                } else {
                PlayerSkin skin = PARTY_SKINS.get(id);
                if (skin == null) {
                    if (PENDING_SKINS.add(id)) {
                        Minecraft.getInstance().getSkinManager().get(new GameProfile(uuid, "Player"))
                            .whenComplete((result, error) -> {
                                if (result != null) result.ifPresent(value -> PARTY_SKINS.put(id, value));
                                PENDING_SKINS.remove(id);
                            });
                    }
                    var localPlayer = Minecraft.getInstance().player;
            if(localPlayer!=null&&localPlayer.getUUID().equals(uuid))
                PlayerFaceExtractor.extractRenderState(graphics,localPlayer.getSkin(),x,y,headSize);
            else
                PlayerFaceExtractor.extractRenderState(graphics, DefaultPlayerSkin.get(uuid), x, y, headSize);
                } else {
                    PlayerFaceExtractor.extractRenderState(graphics, skin, x, y, headSize);
                }
                }
            } catch (RuntimeException error) {
                graphics.fill(x, y, x + headSize, y + headSize, player.host() ? 0xFFFFD84D : 0xFF405A7A);
                String initial = "P";
                graphics.centeredText(Minecraft.getInstance().font, Component.literal(initial), x + headSize / 2, y + Math.max(0, headSize / 4), 0xFFFFFFFF);
            }
            if(PartyMinigameState.active()){
                var participant=PartyMinigameState.player(player.id());
                if(participant!=null&&!participant.alive){
                    graphics.fill(x,y,x+headSize,y+headSize,0x99000000);
                    graphics.centeredText(Minecraft.getInstance().font,Component.literal("×"),x+headSize/2,y+Math.max(0,(headSize-8)/2),0xFFFF4B4B);
                }
            }
            x += headSize + gap;
        }
    }

    static void drawCompactHead(GuiGraphicsExtractor graphics,PartyGamesRelayClient.Player member,int x,int y,int size){
        try{
            UUID uuid=UUID.fromString(member.uuid());
            var client=Minecraft.getInstance();
            var info=client.getConnection()==null?null:client.getConnection().getPlayerInfo(uuid);
            var skin=info!=null?info.getSkin():PARTY_SKINS.get(uuid.toString());
            if(skin==null&&client.player!=null&&client.player.getUUID().equals(uuid))skin=client.player.getSkin();
            PlayerFaceExtractor.extractRenderState(graphics,skin==null?DefaultPlayerSkin.get(uuid):skin,x,y,size);
        }catch(RuntimeException ex){
            graphics.fill(x,y,x+size,y+size,0xff607791);
            graphics.centeredText(Minecraft.getInstance().font,Component.literal("?"),x+size/2,y+1,0xffffffff);
        }
    }

    private static void animateCompanion(LivingEntity entity, float headMotionScale, boolean reacting, String pet) {
        // Small, continuous idle look-around. The vanilla renderer keeps the
        // original mob model and texture; only its head/body orientation varies.
        float phase = (System.currentTimeMillis() % 7200L) / 7200.0F * (float)(Math.PI * 2.0);
        float headYaw = (float)Math.sin(phase) * 13.0F * headMotionScale;
        float bodyYaw = (float)Math.sin(phase * 0.55F) * 3.0F;
        if (reacting) {
            float reaction = (float)Math.sin(System.currentTimeMillis() / 65.0D);
            headYaw += reaction * 38.0F;
            bodyYaw += (pet.equals("mini_bee") || pet.equals("enderman") || pet.equals("ender_dragon") ? 70.0F : 24.0F) * reaction;
        }
        entity.setYRot(bodyYaw);
        entity.setYBodyRot(bodyYaw);
        entity.setYHeadRot(headYaw);
    }

    @SuppressWarnings("unchecked")
    private static <T extends LivingEntity> EntityType<T> petEntityType(String id) {
        return (EntityType<T>) BuiltInRegistries.ENTITY_TYPE
            .get(Identifier.fromNamespaceAndPath("minecraft", id)).orElseThrow().value();
    }

    // Preview entities are never added to the world. Reuse them within a world
    // instead of constructing mobs, tracking data and skin objects each frame.
    private static net.minecraft.client.multiplayer.ClientLevel previewLevel;
    private static final java.util.LinkedHashMap<String,LivingEntity> PREVIEW_MOBS=new java.util.LinkedHashMap<>(16,.75f,true);
    private static final java.util.Set<String> FAILED_PREVIEWS=new java.util.HashSet<>();
    public static void clearPreviewIfWorldChanged(net.minecraft.client.multiplayer.ClientLevel level){
        if(previewLevel!=level){PREVIEW_MOBS.clear();FAILED_PREVIEWS.clear();previewLevel=level;}
    }
    static LivingEntity previewMob(String pet,String accessory){
        var level=Minecraft.getInstance().level;if(level==null||pet==null||pet.isBlank())return null;
        clearPreviewIfWorldChanged(level);
        String key=pet+"|"+accessory;
        if(FAILED_PREVIEWS.contains(key))return null;
        var cached=PREVIEW_MOBS.get(key);if(cached!=null)return cached;
        try{
            LivingEntity mob=CosmeticProfile.isNpcPet(pet)?new PartyNpcPet(level,pet):switch(pet){
                case "wolf" -> new Wolf(petEntityType("wolf"),level){@Override public net.minecraft.world.item.DyeColor getCollarColor(){return net.minecraft.world.item.DyeColor.values()[new int[]{14,3,4,5,6,9,10,11,1,15}[accessory.startsWith("wolf_dye_")?Integer.parseInt(accessory.substring(9)):CosmeticProfile.dye()]];}};
                case "toy_duck" -> new Chicken(petEntityType("chicken"),level);
                case "mini_bee" -> new Bee(petEntityType("bee"),level);
                case "slime" -> new Slime(petEntityType("slime"),level);
                case "villager" -> new Villager(petEntityType("villager"),level);
                case "enderman" -> new EnderMan(petEntityType("enderman"),level);
                case "ender_dragon" -> new EnderDragon(petEntityType("ender_dragon"),level);
                case "fox","axolotl","panda","turtle","parrot" -> createOtherCompanion(pet,level);
                default -> null;
            };
            if(mob==null)return null;
            mob.setId(-1000-Math.floorMod(key.hashCode(),10000));
            if(mob instanceof Wolf wolf)wolf.setTame(true,true);
            PREVIEW_MOBS.put(key,mob);
            while(PREVIEW_MOBS.size()>24)PREVIEW_MOBS.remove(PREVIEW_MOBS.keySet().iterator().next());
            return mob;
        }catch(RuntimeException ex){
            if(FAILED_PREVIEWS.add(key))System.err.println("[Party Games] Pet preview unavailable: "+pet+" ("+ex+")");
            return null;
        }
    }
    /** Vanilla inventory extraction gets absolute screen coordinates. */
    public static boolean drawPlayerPreviewSafe(GuiGraphicsExtractor graphics,int x1,int y1,int x2,int y2,int size,int mouseX,int mouseY,LivingEntity entity){
        if(entity==null||x2<=x1||y2<=y1||size<=0)return false;
        try{
            InventoryScreen.extractEntityInInventoryFollowsMouse(graphics,x1,y1,x2,y2,size,0f,mouseX,mouseY,entity);
            return true;
        }catch(RuntimeException ex){
            // A malformed model or renderer should not close the whole menu.
            String key="render:"+entity.getType();
            if(FAILED_PREVIEWS.add(key))System.err.println("[Party Games] Entity preview failed: "+key+" ("+ex+")");
            try{graphics.disableScissor();}catch(RuntimeException ignored){}
            return false;
        }
    }
    public static void drawPetPreviewScaled(GuiGraphicsExtractor graphics,net.minecraft.client.gui.Font font,
        int left,int top,int mouseX,int mouseY,float scale){
        drawPetPreviewAt(graphics,font,left,top,mouseX,mouseY,scale,CosmeticProfile.equipped(),CosmeticProfile.equippedAccessory(),CosmeticProfile.equippedParticleEffect(),true);
    }
    public static void drawPetPreview(GuiGraphicsExtractor graphics,net.minecraft.client.gui.Font font,int left,int top,int mouseX,int mouseY){
        drawPetPreviewScaled(graphics,font,left,top,mouseX,mouseY,1);
    }
    public static void drawPetPreview(GuiGraphicsExtractor graphics,net.minecraft.client.gui.Font font,int left,int top,int mouseX,int mouseY,String pet,String accessory,String particle,boolean card){
        drawPetPreviewAt(graphics,font,left,top,mouseX,mouseY,1,pet,accessory,particle,card);
    }
    public static void drawPetPreviewAt(GuiGraphicsExtractor graphics,net.minecraft.client.gui.Font font,int left,int top,int mouseX,int mouseY,float scale,String pet,String accessory,String particle,boolean card){
        if(pet==null||pet.isBlank()||!Float.isFinite(scale)||scale<=0)return;
        scale=Math.max(.10f,Math.min(3f,scale));
        if(card){
            if(PartyBingoPopout.enabled())PartyHudStyle.panel(graphics,left,top,Math.round(108*scale),Math.round(134*scale),PartyHudStyle.GOLD);
            else{
                graphics.fill(left,top,left+Math.round(108*scale),top+Math.round(134*scale),CosmeticProfile.hud());
                graphics.fill(left,top,left+Math.round(108*scale),top+Math.max(1,Math.round(3*scale)),0xFFFFD84D);
            }
        }
        String key=pet+"|"+accessory;
        LivingEntity companion=previewMob(pet,accessory);
        boolean rendered=false;
        if(companion!=null&&!FAILED_PREVIEWS.contains("render:"+companion.getType())){
            try{
                PartyPetHats.setHat(companion,accessory.equals("party_host")||accessory.startsWith("wolf_dye_")?"":accessory,pet);
                if(companion instanceof Villager)companion.setItemSlot(EquipmentSlot.MAINHAND,
                    accessory.equals("party_host")?PartyGamesGameState.icons.stack("mic"):card&&PartyGamesGameState.petEmeraldVisible()?PartyGamesGameState.gift():ItemStack.EMPTY);
                if(companion instanceof Wolf wolf)wolf.setInSittingPose(PartyGamesGameState.petActionTicks>0&&PartyGamesGameState.petSittingReaction);
                if(companion instanceof Slime slime)slime.setSize(1,true);
                animateCompanion(companion,1f,PartyGamesGameState.petActionTicks>0,pet);
                if(companion instanceof PartyNpcPet){
                    double tick=System.currentTimeMillis()/450.0;
                    companion.setXRot((float)Math.sin(tick)*9);
                    companion.attackAnim=(float)(.25+.23*Math.sin(tick));
                    mouseX+=(int)(Math.sin(tick)*24);
                }
                int size=switch(pet){case "ender_dragon"->8;case "enderman"->28;case "villager"->35;
                    case "panda"->30;case "wolf","fox","turtle"->42;case "mini_bee"->49;case "toy_duck","parrot"->48;
                    case "axolotl"->43;case "slime"->36;default->35;};
                int x1=left+Math.round(5*scale),y1=top+Math.round(10*scale),x2=left+Math.round(103*scale),y2=top+Math.round(116*scale);
                // Small animals sit lower on the stage, while tall models are fitted to its bounds.
                if(!card){y1+=Math.round(9*scale);y2+=Math.round(7*scale);}
                int parts=pet.equals("slime")?PartyGamesGameState.slimeParts():1;
                for(int i=0;i<parts;i++){
                    int offset=Math.round((2*i-parts+1)*scale*17);
                    rendered|=drawPlayerPreviewSafe(graphics,x1+offset,y1,x2+offset,y2,Math.max(1,Math.round(size*scale/parts)),mouseX,mouseY,companion);
                }
            }catch(RuntimeException ex){
                if(FAILED_PREVIEWS.add(key))System.err.println("[Party Games] Pet setup failed: "+pet+" ("+ex+")");
            }
        }
        graphics.pose().pushMatrix();graphics.pose().translate(left,top);graphics.pose().scale(scale,scale);
        try{
            if(!rendered)graphics.centeredText(font,Component.literal("Preview unavailable"),54,65,0xFFD0D7EE);
            // Number marks, not pet clicks, trigger the companion's emotional effects.
            if (particle!=null&&!particle.isBlank()&&(!card||PartyGamesGameState.petMoodTicks>0)&&rendered) {
                int rise=card?(24-PartyGamesGameState.petMoodTicks)/3:(int)((System.currentTimeMillis()/110)%12);
                if(!card||PartyGamesGameState.petHappyReaction){
                    for(int i=0;i<3;i++){
                        int px=17+i*29,py=22-rise-(i%2)*7;
                        switch(particle){
                            case "particle_sparkles" -> drawPetSparkle(graphics,px,py);
                            case "particle_stars" -> drawPetStar(graphics,px,py);
                            case "particle_notes" -> drawPetNote(graphics,px,py);
                            case "particle_fireflies" -> drawPetFirefly(graphics,px,py);
                            default -> drawPetHeart(graphics,px,py);
                        }
                    }
                }else{
                    graphics.centeredText(font,Component.literal("!!"),54,19-rise,0xFFFF4545);
                    graphics.centeredText(font,Component.literal("GRR!"),54,31-rise,0xFFFF7777);
                }
            }
            if(card&&PartyGamesGameState.petEmeraldVisible())graphics.item(PartyGamesGameState.gift(),83,12);
            if(card){
                if(PartyBingoPopout.enabled())graphics.fill(4,114,104,130,0xdd23374d);
                graphics.centeredText(font,Component.literal(font.plainSubstrByWidth(CosmeticProfile.petName(pet),94)),54,119,0xFFFFFFFF);
            }
        }finally{graphics.pose().popMatrix();}
    }
    private static LivingEntity createOtherCompanion(String id,net.minecraft.client.multiplayer.ClientLevel level){
        // Explicit vanilla models, no custom substitute entity.
        return switch(id){
          case "fox" -> new net.minecraft.world.entity.animal.fox.Fox(petEntityType("fox"),level);
          case "axolotl" -> new net.minecraft.world.entity.animal.axolotl.Axolotl(petEntityType("axolotl"),level);
          case "panda" -> new net.minecraft.world.entity.animal.panda.Panda(petEntityType("panda"),level);
          case "turtle" -> new net.minecraft.world.entity.animal.turtle.Turtle(petEntityType("turtle"),level);
          case "parrot" -> new net.minecraft.world.entity.animal.parrot.Parrot(petEntityType("parrot"),level);
          default -> null;
        };
    }

    static void drawPartyParticle(GuiGraphicsExtractor g,String kind,int x,int y){
        switch(kind){
            case "particle_sparkles" -> drawPetSparkle(g,x,y);
            case "particle_stars" -> drawPetStar(g,x,y);
            case "particle_notes" -> drawPetNote(g,x,y);
            case "particle_fireflies" -> drawPetFirefly(g,x,y);
            default -> drawPetHeart(g,x,y);
        }
    }
    private static void drawPetSparkle(GuiGraphicsExtractor g,int x,int y){
        int c=0xFF9CEBFF;g.fill(x+4,y,x+6,y+10,c);g.fill(x,y+4,x+10,y+6,c);
        g.fill(x+2,y+2,x+4,y+4,0xFFFFFFFF);g.fill(x+7,y+7,x+9,y+9,0xFFFFFFFF);
    }
    private static void drawPetStar(GuiGraphicsExtractor g,int x,int y){
        int c=0xFFFFE45C;g.fill(x+4,y,x+7,y+10,c);g.fill(x,y+4,x+11,y+7,c);
        g.fill(x+2,y+2,x+9,y+9,c);g.fill(x+1,y+1,x+3,y+3,0xFFFFFFFF);
    }
    private static void drawPetNote(GuiGraphicsExtractor g,int x,int y){
        int c=0xFFB68CFF;g.fill(x+5,y,x+8,y+8,c);g.fill(x+2,y+6,x+7,y+9,c);
        g.fill(x+5,y+1,x+12,y+3,c);g.fill(x+10,y-1,x+12,y+2,c);
    }
    private static void drawPetFirefly(GuiGraphicsExtractor g,int x,int y){
        g.fill(x+3,y+3,x+8,y+8,0xFFFFFF88);g.fill(x+1,y+1,x+3,y+3,0xFFB8F57A);
        g.fill(x+8,y,x+10,y+2,0xFFB8F57A);g.fill(x+7,y+8,x+10,y+10,0xFFFFFFB0);
    }

    private static void drawPetHeart(GuiGraphicsExtractor graphics, int x, int y) {
        int pink = 0xFFFF5C9A;
        graphics.fill(x + 1, y, x + 4, y + 3, pink);
        graphics.fill(x + 5, y, x + 8, y + 3, pink);
        graphics.fill(x, y + 2, x + 9, y + 5, pink);
        graphics.fill(x + 1, y + 5, x + 8, y + 7, pink);
        graphics.fill(x + 3, y + 7, x + 6, y + 9, pink);
        graphics.fill(x + 2, y + 1, x + 3, y + 2, 0xFFFFC1D8);
    }

    private static void drawCompanion(GuiGraphicsExtractor graphics, int x, int y) {
        String pet = CosmeticProfile.equipped();
        int body = switch (pet) {
            case "wolf" -> 0xFFB8B8B8;
            case "toy_duck" -> 0xFFFFD83D;
            case "mini_bee" -> 0xFFFFC928;
            case "slime" -> 0xFF59D98E;
            case "villager" -> 0xFFB98A5A;
            case "enderman" -> 0xFF3B286C;
            case "ender_dragon" -> 0xFF5C3D91;
            case "crown" -> 0xFFFFE45C;
            case "paw_trail" -> 0xFFFF70B8;
            default -> 0xFFB8B8B8;
        };
        int wag = PartyGamesGameState.petActionTicks > 0 && (PartyGamesGameState.petActionTicks / 3) % 2 == 0 ? -5 : 0;
        if (pet.equals("wolf")) graphics.fill(x + 1, y + 13 + wag, x + 9, y + 17 + wag, body);
        graphics.fill(x + 5, y + 9, x + 31, y + 25, body);
        graphics.fill(x + 23, y + 3, x + 38, y + 18, body);
        graphics.fill(x + 24, y - 2, x + 29, y + 7, body);
        graphics.fill(x + 33, y - 2, x + 38, y + 7, body);
        graphics.fill(x + 33, y + 9, x + 36, y + 12, 0xFF20264D);
        graphics.fill(x + 36, y + 15, x + 41, y + 18, 0xFF303A70);
        graphics.fill(x + 9, y + 23, x + 14, y + 30, 0xFF8494D8);
        graphics.fill(x + 25, y + 23, x + 30, y + 30, 0xFF8494D8);
        // Costume overlays are drawn once in the scaled preview above this fallback model.
        if (pet.equals("mini_bee")) {
            graphics.fill(x + 7, y + 13, x + 30, y + 17, 0xFF303A70);
            graphics.fill(x + 5, y + 4, x + 14, y + 10, 0x99FFFFFF);
        } else if (pet.equals("toy_duck")) {
            graphics.fill(x + 36, y + 14, x + 44, y + 17, 0xFFFF9E45);
        } else if (pet.equals("crown")) {
            graphics.fill(x + 22, y - 8, x + 39, y - 3, 0xFFFFE45C);
            graphics.fill(x + 24, y - 12, x + 28, y - 7, 0xFFFFE45C);
            graphics.fill(x + 30, y - 14, x + 34, y - 7, 0xFFFFE45C);
            graphics.fill(x + 35, y - 12, x + 39, y - 7, 0xFFFFE45C);
        } else if (pet.equals("slime")) {
            graphics.fill(x + 27, y + 8, x + 30, y + 11, 0xFF246A55);
            graphics.fill(x + 34, y + 8, x + 37, y + 11, 0xFF246A55);
        } else if (pet.equals("villager")) {
            graphics.fill(x + 31, y + 13, x + 40, y + 20, 0xFFB9784C);
            graphics.fill(x + 29, y + 9, x + 32, y + 12, 0xFF303A70);
        } else if (pet.equals("enderman")) {
            graphics.fill(x + 27, y + 8, x + 31, y + 10, 0xFFDA65FF);
            graphics.fill(x + 34, y + 8, x + 38, y + 10, 0xFFDA65FF);
            graphics.fill(x + 6, y + 4, x + 9, y - 8, 0xFF3B286C);
            graphics.fill(x + 28, y + 4, x + 31, y - 8, 0xFF3B286C);
        } else if (pet.equals("ender_dragon")) {
            graphics.fill(x - 2, y + 4, x + 9, y - 8, 0xFF3B286C);
            graphics.fill(x + 31, y + 4, x + 44, y - 8, 0xFF3B286C);
            graphics.fill(x + 27, y + 8, x + 31, y + 10, 0xFFDA65FF);
            graphics.fill(x + 34, y + 8, x + 38, y + 10, 0xFFDA65FF);
        }
    }

    private static void drawTonyCoffin(GuiGraphicsExtractor g,int x,int y){
        int wood=0xFF50372A,trim=0xFFB58A58,cross=0xFFF0DDAA,ash=0xFFB8BEC5;
        g.fill(x+5,y+8,x+19,y+29,wood);g.fill(x+7,y+3,x+17,y+9,wood);
        g.fill(x+5,y+8,x+19,y+10,trim);g.fill(x+8,y+10,x+16,y+12,trim);
        g.fill(x+11,y+13,x+14,y+24,cross);g.fill(x+8,y+16,x+17,y+19,cross);
        g.fill(x+1,y+1,x+5,y+4,ash);g.fill(x+17,y-1,x+21,y+3,ash);g.fill(x+9,y-3,x+13,y,ash);
    }

    private void drawAnnouncer(GuiGraphicsExtractor graphics) {
        int x=this.width-104,y=this.height-174;
        PartyGamesGameState.Mode mode=PartyGamesGameState.mode;
        String heading=switch(mode){
            case BRITISH_90 -> "BINGO CALLER"; case AMERICAN_75 -> "GAME HOST";
            case IMAGE_5X5 -> switch(PartyGamesGameState.imageTheme){
                case FOOD -> "CHEF HOST"; case FORTNITE -> "JONESY HOST";
                case MARVEL -> "ALIVEPOOL"; case POKEMON -> "TRAINER"; case IMAGINEFUN -> "PARK HOST"; case DISNEY -> "MAGIC HOST";
            };
            case ARCADE_4X4 -> "PUPPET BINGO";
        };
        int skin=mode==PartyGamesGameState.Mode.IMAGE_5X5&&PartyGamesGameState.imageTheme==PartyGamesImageTheme.Theme.MARVEL?0xFF9A684F:0xFFF0C69E;
        int hair=switch(mode){
            case BRITISH_90 -> 0xFF4A2D25; case AMERICAN_75 -> 0xFF252B38;
            case IMAGE_5X5 -> switch(PartyGamesGameState.imageTheme){
                case FOOD -> 0xFF5A3420; case FORTNITE -> 0xFFB87B36; case MARVEL -> 0xFF171B25; case POKEMON -> 0xFF173B72; case IMAGINEFUN,DISNEY -> 0xFF6B3A73;
            };
            case ARCADE_4X4 -> 0xFF287B70;
        };
        int jacket=switch(mode){
            case BRITISH_90 -> 0xFF315F91; case AMERICAN_75 -> 0xFF8B303C;
            case IMAGE_5X5 -> switch(PartyGamesGameState.imageTheme){
                case FOOD -> 0xFF9B4F2C; case FORTNITE -> 0xFF2C79B9; case MARVEL -> 0xFF7B253B; case POKEMON -> 0xFFF1B92C; case IMAGINEFUN,DISNEY -> 0xFF7B54A5;
            };
            case ARCADE_4X4 -> 0xFF5D3E91;
        };
        graphics.fill(x-7,y-31,x+78,y+2,CosmeticProfile.hud());
        graphics.centeredText(this.font,Component.literal(PartyGamesGameState.stageName().replace("WIN: ", "")),
            x+35,y-26,0xFFFFFFFF);
        graphics.centeredText(this.font,Component.literal(heading),x+35,y-12,0xFFFFE45C);
        if(mode==PartyGamesGameState.Mode.ARCADE_4X4){
            graphics.fill(x+8,y+2,x+66,y+59,jacket);graphics.fill(x+14,y+8,x+34,y+28,0xFFFFFFFF);graphics.fill(x+42,y+8,x+60,y+28,0xFFFFFFFF);
            graphics.fill(x+22,y+14,x+29,y+24,0xFF111827);graphics.fill(x+48,y+14,x+55,y+24,0xFF111827);
            graphics.fill(x+25,y+39,x+52,y+50,0xFF35151C);graphics.fill(x+5,y+59,x+69,y+78,0xFF5D3E91);
        }else{
            graphics.fill(x+7,y+1,x+68,y+61,hair);graphics.fill(x+14,y+8,x+61,y+56,skin);graphics.fill(x+14,y+8,x+61,y+18,hair);
            graphics.fill(x+7,y+17,x+17,y+48,hair);graphics.fill(x+58,y+17,x+68,y+48,hair);
            graphics.fill(x+22,y+25,x+29,y+32,0xFF211B19);graphics.fill(x+46,y+25,x+53,y+32,0xFF211B19);
            graphics.fill(x+35,y+31,x+41,y+39,0xFFD69F78);
            graphics.fill(x+4,y+60,x+71,y+82,jacket);graphics.fill(x+29,y+60,x+46,y+70,0xFFE2E8F0);
            graphics.fill(x+35,y+68,x+40,y+79,mode==PartyGamesGameState.Mode.BRITISH_90?0xFFB63D4D:0xFFFFD84D);
            if(mode==PartyGamesGameState.Mode.BRITISH_90){graphics.fill(x+10,y-2,x+65,y+5,0xFF1F2937);graphics.fill(x+27,y-8,x+48,y-2,0xFF1F2937);}
            else if(mode==PartyGamesGameState.Mode.AMERICAN_75){graphics.fill(x+8,y+2,x+66,y+8,0xFF252B38);graphics.fill(x+29,y-4,x+45,y+3,0xFF252B38);}
            else if(PartyGamesGameState.imageTheme==PartyGamesImageTheme.Theme.FORTNITE){graphics.fill(x+12,y+2,x+64,y+8,0xFF2C79B9);graphics.fill(x+17,y-5,x+60,y+3,0xFF2C79B9);}
            else if(PartyGamesGameState.imageTheme==PartyGamesImageTheme.Theme.DISNEY){
                graphics.fill(x-5,y+16,x+12,y+39,0xFFDDF7FF);graphics.fill(x+63,y+16,x+80,y+39,0xFFDDF7FF);
                graphics.fill(x+17,y-8,x+58,y+9,0xFFFFD76A);graphics.fill(x+31,y-14,x+47,y-7,0xFFFFEBA1);
                graphics.fill(x+4,y+60,x+71,y+82,0xFF58B957);
            } else if(PartyGamesGameState.imageTheme==PartyGamesImageTheme.Theme.MARVEL){
                graphics.fill(x+7,y+1,x+68,y+61,0xFFB51F2B);
                graphics.fill(x+17,y+20,x+34,y+34,0xFF171717);graphics.fill(x+43,y+20,x+60,y+34,0xFF171717);
                graphics.fill(x+21,y+24,x+31,y+29,0xFFF5F5F5);graphics.fill(x+47,y+24,x+57,y+29,0xFFF5F5F5);
                graphics.fill(x+4,y+60,x+71,y+82,0xFFB51F2B);
            } else if(PartyGamesGameState.imageTheme==PartyGamesImageTheme.Theme.FOOD){
                graphics.fill(x+1,y-5,x+74,y+4,0xFF6B3B20);graphics.fill(x+17,y-14,x+58,y-4,0xFF8A512B);
                graphics.fill(x+34,y+30,x+48,y+48,0xFFD69F78);graphics.fill(x+38,y+39,x+51,y+50,0xFFB97855);
                graphics.fill(x+4,y+60,x+71,y+82,0xFF9B4F2C);
            } else if(PartyGamesGameState.imageTheme==PartyGamesImageTheme.Theme.FORTNITE){
                graphics.fill(x+1,y-5,x+74,y+4,0xFF2C79B9);graphics.fill(x+17,y-14,x+58,y-4,0xFFB87B36);
            }
        }
        boolean talking=PartyGamesAudio.isAnnouncementPlaying()&&(System.currentTimeMillis()/135L)%2L==0L;
        graphics.fill(x+28,y+39,x+45,y+(talking?53:44),0xFF35151C);
        if(talking){graphics.fill(x+30,y+40,x+43,y+43,0xFFFFFFFF);}
    }

    private void drawScribble(GuiGraphicsExtractor graphics, int x, int y, int w, int h) {
        // Small irregular strokes read as a hand-drawn pencil mark rather than
        // replacing the number with a solid highlight.
        int ink = 0xDFFFFFFF;
        graphics.fill(x + 5, y + h / 2, x + 10, y + h / 2 + 2, ink);
        graphics.fill(x + 9, y + h / 2 - 3, x + 12, y + h / 2 + 1, ink);
        graphics.fill(x + 12, y + h / 2 - 5, x + 15, y + h / 2 - 2, ink);
        graphics.fill(x + 15, y + h / 2 - 3, x + 19, y + h / 2, ink);
        graphics.fill(x + 18, y + h / 2, x + 22, y + h / 2 + 2, ink);
        graphics.fill(x + 21, y + h / 2 - 2, x + 24, y + h / 2 + 1, ink);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x();
        double mouseY = event.y();
        if(event.button()==0&&PartyGamesGameState.active&&!PartyGamesGameState.won&&mouseX>=width-122&&mouseX<width-40&&mouseY>=13&&mouseY<30){
            PartyBingoPopout.open();return true;
        }
        if (event.button() == 0 && PartyGamesGameState.won) {
            int centre = this.width / 2;
            int panelTop = this.height / 2 - 116;
            if (mouseX >= centre - 48 && mouseX <= centre + 48
                && mouseY >= panelTop + 28 && mouseY <= panelTop + 48) {
                boolean sent = PartyGamesRelayClient.sendGgMessage();
                if (Minecraft.getInstance().player != null)
                    Minecraft.getInstance().player.sendSystemMessage(Component.literal(sent
                        ? "§aGG! Message sent to your party."
                        : "§aGG! You congratulated the winners."));
                return true;
            }
        }
        if (PartyBingoPopout.handleMainClick(event)) return true;
        int panelY = Math.max(24, this.height / 2 - 122);
        if (event.button() == 0 && PartyGamesGameState.active&&!PartyGamesGameState.won&&PartyBingoPopout.mainPetsVisible()&&!CosmeticProfile.equipped().isEmpty() && mouseX >= 8 && mouseX < 116
            && mouseY >= this.height - 146 && mouseY < this.height - 12) {
            // When the villager is holding its 3D emerald, clicking anywhere in
            // the pet preview collects it; the item is rendered on the villager model.
            if (PartyGamesGameState.petEmeraldVisible() && PartyGamesGameState.collectPetEmerald()) return true;
            PartyGamesGameState.interactWithPet();
            return true;
        }
        if (event.button() == 0 && mouseX >= 21 && mouseX <= 111 && mouseY >= panelY + 100 && mouseY <= panelY + 116) {
            PartyGamesAudio.setVolume((float) Math.max(0.0, Math.min(1.0, (mouseX - 24.0) / 88.0)));
            return true;
        }
        if (event.button() == 0 && !PartyGamesGameState.won) {
            int centre = this.width / 2;
            if (PartyGamesGameState.mode == PartyGamesGameState.Mode.BRITISH_90) {
                int cellW = BRITISH_CELL_WIDTH;
                int cellH = BRITISH_CELL_HEIGHT;
                int ticketHeight = 3 * cellH + 15;
                int startY = Math.max(99, (this.height - 156 - 3 * ticketHeight) / 2);
                int startX = centre - (9 * cellW) / 2;
                int col = (int) ((mouseX - startX) / cellW);
                if (col >= 0 && col < 9) {
                    for (int ticket = 0; ticket < 3; ticket++) {
                        int gridY = startY + ticket * (ticketHeight + BRITISH_TICKET_GAP) + 12;
                        int row = (int) ((mouseY - gridY) / cellH);
                        if (row >= 0 && row < 3 && mouseY >= gridY && mouseY < gridY + 3 * cellH) {
                            PartyGamesGameState.markCell(ticket, row, col);
                            return true;
                        }
                    }
                }
            } else {
                int grid = PartyGamesGameState.mode == PartyGamesGameState.Mode.ARCADE_4X4 ? 4 : 5;
                int cellW = grid == 4 ? ARCADE_CELL_WIDTH : PartyGamesGameState.mode == PartyGamesGameState.Mode.IMAGE_5X5
                    ? Math.max(16, Math.round(Math.max(20, Math.min(IMAGE_CELL_WIDTH, (this.width - 150) / 5)) * 0.8F)) : STANDARD_CELL_WIDTH;
                int cellH = grid == 4 ? ARCADE_CELL_HEIGHT : PartyGamesGameState.mode == PartyGamesGameState.Mode.IMAGE_5X5
                    ? Math.max(12, Math.round(Math.max(14, Math.min(IMAGE_CELL_HEIGHT, (this.height - 100) / 5)) * 0.8F)) : STANDARD_CELL_HEIGHT;
                int startX = centre - (grid * cellW) / 2;
                int startY = PartyGamesGameState.mode == PartyGamesGameState.Mode.IMAGE_5X5
                    ? Math.max(88,(this.height-105-grid*cellH)/2)
                    : Math.max(105, (this.height - 120 - grid * cellH) / 2);
                int col = (int) ((mouseX - startX) / cellW);
                int row = (int) ((mouseY - startY) / cellH);
                if (col >= 0 && col < grid && row >= 0 && row < grid &&
                    mouseX >= startX && mouseY >= startY &&
                    mouseX < startX + grid * cellW && mouseY < startY + grid * cellH) {
                    PartyGamesGameState.markCell(0, row, col);
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
