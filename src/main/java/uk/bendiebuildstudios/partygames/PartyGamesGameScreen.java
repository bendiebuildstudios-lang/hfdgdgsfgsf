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
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.network.chat.Component;

public final class PartyGamesGameScreen extends Screen {
    private static final int BRITISH_CELL_WIDTH = 27;
    private static final int BRITISH_CELL_HEIGHT = 18;
    private static final int BRITISH_TICKET_GAP = 8;
    private static final int STANDARD_CELL_WIDTH = 48;
    private static final int STANDARD_CELL_HEIGHT = 31;
    private static final int IMAGE_CELL_WIDTH = 84;
    private static final int IMAGE_CELL_HEIGHT = 70;
    private static final int ARCADE_CELL_WIDTH = 62;
    private static final int ARCADE_CELL_HEIGHT = 42;
    private static final Map<String, PlayerSkin> PARTY_SKINS = new ConcurrentHashMap<>();
    private static final Set<String> PENDING_SKINS = ConcurrentHashMap.newKeySet();

    public PartyGamesGameScreen() { super(Component.literal("Bingo")); }

    @Override
    protected void init() {
        int centre = this.width / 2;
        int bottom = this.height - 34;
        this.addRenderableWidget(Button.builder(Component.literal(""), b -> {
            try {
                if (!PartyGamesGameState.claimBingo()) PartyGamesAudio.playInvalidBingo();
            } catch (RuntimeException error) {
                PartyGamesAudio.playInvalidBingo();
                if (Minecraft.getInstance().player != null) {
                    Minecraft.getInstance().player.sendSystemMessage(
                        Component.literal("Bingo claim failed safely: " + error.getClass().getSimpleName()));
                }
            }
        }).bounds(this.width - 176, this.height - 58, 160, 44).build());
        this.addRenderableWidget(Button.builder(Component.literal("X"), b ->
            Minecraft.getInstance().gui.setScreen(null)
        ).bounds(this.width - 34, 8, 24, 22).build());
        this.addRenderableWidget(Button.builder(Component.literal("HOST END GAME"), b -> {
            if (!PartyGamesRelayClient.isConnected() || PartyGamesRelayClient.isHost())
                PartyGamesGameState.endByHost();
        }).bounds(12, this.height - 30, 118, 20).build());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        int centre = this.width / 2;
        graphics.centeredText(this.font, Component.literal("🪙 " + CosmeticProfile.bingold()),
            this.width - 68, 5, 0xFFFFE45C);
        graphics.centeredText(this.font, Component.literal(PartyGamesGameState.modeName()), centre, 5, 0xFFFFE45C);
        drawPartyHeads(graphics, this.width, 32);

        // Countdown remains centred at the top; Menu is in the top-right corner.
        int barWidth = 180;
        int barLeft = centre - barWidth / 2;
        graphics.fill(barLeft - 1, 19, barLeft + barWidth + 1, 29, 0xFF101010);
        graphics.fill(barLeft, 20, barLeft + barWidth, 28, 0xFF353535);
        int fill = Math.round(barWidth * PartyGamesGameState.callTimerProgress());
        if (fill > 0) graphics.fill(barLeft, 20, barLeft + fill, 28, 0xFF36C96B);
        int seconds = (PartyGamesGameState.ticksUntilNextCall() + 19) / 20;
        graphics.centeredText(this.font, Component.literal(PartyGamesGameState.countdownActive()
            ? PartyGamesGameState.countdownLabel()
            : (PartyGamesGameState.called.isEmpty() ? "First call in " : "Next call in ") + seconds + "s"),
            centre, 31, PartyGamesGameState.countdownActive() ? 0xFFFFE45C : 0xFFFFFFFF);

        // Four recent calls sit centrally. The newest call occupies the
        // right-most slot, so each new call enters from the right and older
        // calls move left.
        List<Integer> recent = PartyGamesGameState.recentCalls();
        int boxW = 32, gap = 4;
        int stripW = boxW * 5 + gap * 4;
        int stripX = centre - stripW / 2;
        graphics.fill(stripX - 8, 39, stripX + stripW + 8, 73, 0xAA101318);
        for (int i = 0; i < 5; i++) {
            int x = stripX + i * (boxW + gap);
            graphics.fill(x, 43, x + boxW, 68, 0xFF111318);
        }
        int firstSlot = 5 - recent.size();
        for (int i = 0; i < recent.size(); i++) {
            int x = stripX + (firstSlot + i) * (boxW + gap);
            graphics.fill(x + 1, 44, x + boxW - 1, 67, 0xFF3A414B);
            String recentNumber = PartyGamesGameState.mode == PartyGamesGameState.Mode.ARCADE_4X4 && recent.get(i) == 23 && PartyGamesGameState.special23Ticks > 0
                ? "5000" : Integer.toString(recent.get(i));
            graphics.centeredText(this.font, Component.literal(recentNumber), x + boxW / 2, 50, 0xFFFFFFFF);
        }
        graphics.centeredText(this.font, Component.literal(PartyGamesGameState.stageName().replace("WIN: ", "")),
            centre, 82, 0xFFFFFFFF);

        // The current call is displayed prominently on the left side.
        int latest = PartyGamesGameState.called.isEmpty() ? -1 : PartyGamesGameState.called.get(PartyGamesGameState.called.size() - 1);
        int callPanelX = 12;
        int callPanelY = Math.max(24, this.height / 2 - 122);
        graphics.fill(callPanelX, callPanelY, callPanelX + 112, callPanelY + 72, 0xDD111820);
        graphics.fill(callPanelX, callPanelY + 80, callPanelX + 112, callPanelY + 128, 0xDD111820);
        graphics.centeredText(this.font, Component.literal("NOW CALLING"), callPanelX + 56, callPanelY + 10, 0xFFFFE45C);
        if (latest > 0) {
            if (PartyGamesGameState.mode == PartyGamesGameState.Mode.ARCADE_4X4) {
                int colourIndex = Math.min(3, (latest - 1) / 20);
                String[] callColours = {"RED", "YELLOW", "BLUE", "WHITE"};
                int[] callArgb = {0xFFFF5555, 0xFFFFFF55, 0xFF5599FF, 0xFFFFFFFF};
                String displayNumber = latest == 23 && PartyGamesGameState.special23Ticks > 0 ? "5000" : Integer.toString(latest);
                graphics.centeredText(this.font, Component.literal(callColours[colourIndex] + " " + displayNumber),
                    callPanelX + 56, callPanelY + 35, callArgb[colourIndex]);
            } else {
                graphics.pose().pushMatrix();
                graphics.pose().scale(3.4F, 3.4F);
                graphics.centeredText(this.font, Component.literal(Integer.toString(latest)), Math.round((callPanelX + 56) / 3.4F), Math.round((callPanelY + 33) / 3.4F), 0xFFFFFF55);
                graphics.pose().popMatrix();
            }
        } else {
            graphics.centeredText(this.font, Component.literal("---"), callPanelX + 56, callPanelY + 48, 0xFFFFFFFF);
        }
        // Clickable volume slider.
        graphics.centeredText(this.font, Component.literal("VOLUME"), callPanelX + 56, callPanelY + 82, 0xFFDAE4FF);
        graphics.fill(callPanelX + 12, callPanelY + 95, callPanelX + 100, callPanelY + 101, 0xFF343B46);
        graphics.fill(callPanelX + 12, callPanelY + 101,
            callPanelX + 12 + Math.round(88 * PartyGamesAudio.sliderPosition()), callPanelY + 107, 0xFFFFE45C);
        graphics.fill(callPanelX + 9 + Math.round(88 * PartyGamesAudio.sliderPosition()), callPanelY + 92,
            callPanelX + 15 + Math.round(88 * PartyGamesAudio.sliderPosition()), callPanelY + 104, 0xFFFFFFFF);

        if (PartyGamesGameState.mode == PartyGamesGameState.Mode.BRITISH_90) {
            int cellW = BRITISH_CELL_WIDTH;
            int cellH = BRITISH_CELL_HEIGHT;
            int ticketHeight = 3 * cellH + 15;
            int startY = Math.max(99, (this.height - 156 - 3 * ticketHeight) / 2);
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
                    int number = PartyGamesGameState.cards[ticket][r][c];
                    boolean marked = PartyGamesGameState.markedCards[ticket][r][c];
                    boolean called = number > 0 && PartyGamesGameState.called.contains(number) && !PartyGamesGameState.recentCalls().contains(number);
                    int bg = number == 0 ? CosmeticProfile.cardColour() : marked ? CosmeticProfile.markColour() : called ? 0xFFFFE45C : PartyGamesGameState.roundStage == 1 && PartyGamesGameState.winningPattern[r][c] ? 0xFF9C69E8 : CosmeticProfile.cardColour();
                    graphics.fill(x, y, x + cellW - 1, y + cellH - 1, bg);
                    graphics.fill(x, y, x + cellW - 1, y + 1, 0xFFE2E8FF);
                    graphics.fill(x, y + cellH - 2, x + cellW - 1, y + cellH - 1, 0xFFE2E8FF);
                    graphics.fill(x, y, x + 1, y + cellH - 1, 0xFFE2E8FF);
                    graphics.fill(x + cellW - 2, y, x + cellW - 1, y + cellH - 1, 0xFFE2E8FF);
                    if (number > 0) graphics.centeredText(this.font, Component.literal(Integer.toString(number)), x + cellW / 2, y + 2, 0xFFFFFFFF);
                    
                }
            }
        } else if (PartyGamesGameState.mode == PartyGamesGameState.Mode.ARCADE_4X4) {
            int cellW = ARCADE_CELL_WIDTH;
            int cellH = ARCADE_CELL_HEIGHT;
            int startX = centre - (4 * cellW) / 2;
            int startY = Math.max(105, (this.height - 120 - 4 * cellH) / 2);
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
                int number = PartyGamesGameState.cards[0][r][c];
                boolean marked = PartyGamesGameState.markedCards[0][r][c];
                boolean called = number > 0 && PartyGamesGameState.called.contains(number) && !PartyGamesGameState.recentCalls().contains(number);
                int bg = marked ? CosmeticProfile.markColour() : called && !PartyGamesGameState.recentCalls().contains(number) ? 0xFFFFE45C : PartyGamesGameState.roundStage == 1 && PartyGamesGameState.winningPattern[r][c] ? 0xFF9C69E8 : cardColours[c];
                graphics.fill(x, y, x + cellW - 3, y + cellH - 3, bg);
                graphics.fill(x, y, x + cellW - 3, y + 2, 0xFFE2E8FF);
                graphics.fill(x, y + cellH - 5, x + cellW - 3, y + cellH - 3, 0xFFE2E8FF);
                graphics.fill(x, y, x + 2, y + cellH - 3, 0xFFE2E8FF);
                graphics.fill(x + cellW - 5, y, x + cellW - 3, y + cellH - 3, 0xFFE2E8FF);
                graphics.centeredText(this.font, Component.literal(Integer.toString(number)), x + (cellW - 3) / 2, y + 13, 0xFFFFFFFF);
                
            }
        } else if (PartyGamesGameState.mode == PartyGamesGameState.Mode.IMAGE_5X5) {
            int cellW = IMAGE_CELL_WIDTH;
            int cellH = IMAGE_CELL_HEIGHT;
            int startX = centre - (5 * cellW) / 2;
            int startY = Math.max(105, (this.height - 120 - 5 * cellH) / 2);
            graphics.fill(startX, startY, startX + 5 * cellW, startY + 5 * cellH, CosmeticProfile.cardColour());
            graphics.fill(startX - 3, startY - 3, startX + 5 * cellW, startY, 0xFFE2E8FF);
            graphics.fill(startX - 3, startY + 5 * cellH - 3, startX + 5 * cellW, startY + 5 * cellH, 0xFFE2E8FF);
            graphics.fill(startX - 3, startY, startX, startY + 5 * cellH - 3, 0xFFE2E8FF);
            graphics.fill(startX + 5 * cellW - 3, startY, startX + 5 * cellW, startY + 5 * cellH - 3, 0xFFE2E8FF);
            for (int r = 0; r < 5; r++) for (int c = 0; c < 5; c++) {
                int x = startX + c * cellW;
                int y = startY + r * cellH;
                int number = PartyGamesGameState.cards[0][r][c];
                boolean marked = PartyGamesGameState.markedCards[0][r][c];
                boolean called = number > 0 && PartyGamesGameState.called.contains(number);
                int bg = number == 0 ? CosmeticProfile.cardColour() : marked ? CosmeticProfile.markColour() : called && !PartyGamesGameState.recentCalls().contains(number) ? 0xFFFFE45C : PartyGamesGameState.roundStage == 1 && PartyGamesGameState.winningPattern[r][c] ? 0xFF9C69E8 : CosmeticProfile.cardColour();
                graphics.fill(x, y, x + cellW - 2, y + cellH - 2, bg);
                graphics.fill(x, y, x + cellW - 2, y + 2, 0xFFE2E8FF);
                graphics.fill(x, y + cellH - 4, x + cellW - 2, y + cellH - 2, 0xFFE2E8FF);
                graphics.fill(x, y, x + 2, y + cellH - 2, 0xFFE2E8FF);
                graphics.fill(x + cellW - 4, y, x + cellW - 2, y + cellH - 2, 0xFFE2E8FF);
                if (number > 0) {
                    // blit expects destination width and height here, not
                    // the bottom-right screen coordinates.
                    graphics.blit(PartyGamesGameState.imageTheme.textureFor(number), x + 3, y + 3,
                        cellW - 8, cellH - 8, 0.0F, 0.0F, 1.0F, 1.0F);
                    
                }
            }
        } else {
            int cellW = STANDARD_CELL_WIDTH;
            int cellH = STANDARD_CELL_HEIGHT;
            int startX = centre - (5 * cellW) / 2;
            int startY = Math.max(105, (this.height - 120 - 5 * cellH) / 2);
            graphics.fill(startX, startY, startX + 5 * cellW, startY + 5 * cellH, CosmeticProfile.cardColour());
            graphics.fill(startX - 3, startY - 3, startX + 5 * cellW, startY, 0xFFE2E8FF);
            graphics.fill(startX - 3, startY + 5 * cellH - 3, startX + 5 * cellW, startY + 5 * cellH, 0xFFE2E8FF);
            graphics.fill(startX - 3, startY, startX, startY + 5 * cellH - 3, 0xFFE2E8FF);
            graphics.fill(startX + 5 * cellW - 3, startY, startX + 5 * cellW, startY + 5 * cellH - 3, 0xFFE2E8FF);
            for (int r = 0; r < 5; r++) for (int c = 0; c < 5; c++) {
                int x = startX + c * cellW;
                int y = startY + r * cellH;
                int number = PartyGamesGameState.cards[0][r][c];
                boolean marked = PartyGamesGameState.markedCards[0][r][c];
                boolean free = (PartyGamesGameState.mode == PartyGamesGameState.Mode.AMERICAN_75 || PartyGamesGameState.mode == PartyGamesGameState.Mode.IMAGE_5X5) && r == 2 && c == 2;
                boolean called = number > 0 && PartyGamesGameState.called.contains(number)
                    && !PartyGamesGameState.recentCalls().contains(number);
                int bg = free && marked ? CosmeticProfile.markColour() : free ? CosmeticProfile.cardColour() : marked ? CosmeticProfile.markColour() : called ? 0xFFFFE45C : PartyGamesGameState.roundStage == 1 && PartyGamesGameState.winningPattern[r][c] ? 0xFF9C69E8 : CosmeticProfile.cardColour();
                graphics.fill(x, y, x + cellW - 2, y + cellH - 2, bg);
                graphics.fill(x, y, x + cellW - 2, y + 2, 0xFFE2E8FF);
                graphics.fill(x, y + cellH - 4, x + cellW - 2, y + cellH - 2, 0xFFE2E8FF);
                graphics.fill(x, y, x + 2, y + cellH - 2, 0xFFE2E8FF);
                graphics.fill(x + cellW - 4, y, x + cellW - 2, y + cellH - 2, 0xFFE2E8FF);
                String label = free ? "FREE" : Integer.toString(number);
                graphics.centeredText(this.font, Component.literal(label), x + (cellW - 2) / 2, y + 8, 0xFFFFFFFF);
                
            }
        }

        if (!CosmeticProfile.equipped().isEmpty()) drawPetPreview(graphics, mouseX, mouseY);
        drawAnnouncer(graphics);
        // Large, high-contrast yellow claim button at the bottom-right.
        graphics.fill(this.width - 176, this.height - 58, this.width - 16, this.height - 14, 0xFFFFE45C);
        graphics.fill(this.width - 173, this.height - 55, this.width - 19, this.height - 17, 0xFFFFF09A);
        graphics.pose().pushMatrix();
        graphics.pose().scale(2.0F, 2.0F);
        graphics.centeredText(this.font, Component.literal("BINGO"), Math.round((this.width - 96) / 2.0F), Math.round((this.height - 42) / 2.0F), 0xFFFFFFFF);
        graphics.pose().popMatrix();

        if (PartyGamesGameState.hostEndedTicks > 0) {
            graphics.fill(centre - 190, this.height / 2 - 42, centre + 190, this.height / 2 + 42, 0xEE101010);
            graphics.centeredText(this.font, Component.literal("HOST ENDED THE GAME"), centre,
                this.height / 2 - 5, 0xFFFFE45C);
        }

        if (PartyGamesGameState.roundClaimed && !PartyGamesGameState.won) {
            graphics.fill(centre - 190, this.height / 2 - 54, centre + 190, this.height / 2 + 54, 0xEE101820);
            graphics.centeredText(this.font, Component.literal("ANYONE ELSE HAVE A BINGO?"),
                centre, this.height / 2 - 39, 0xFFFFE45C);
            List<String> winners = PartyGamesGameState.winnersForStage(PartyGamesGameState.roundStage);
            String names = winners.stream().map(PartyGamesRelayClient::playerName).reduce((a, b) -> a + ", " + b).orElse("Waiting for claims...");
            graphics.centeredText(this.font, Component.literal(names), centre, this.height / 2 - 8, 0xFFFFFFFF);
            graphics.centeredText(this.font, Component.literal("Claim window closing soon"), centre, this.height / 2 + 23, 0xFFB8C8D8);
        }

        if (PartyGamesGameState.won) {
            graphics.fill(centre - 220, this.height / 2 - 112, centre + 220, this.height / 2 + 112, 0xF0101820);
            graphics.centeredText(this.font, Component.literal("BINGO CHAMPIONS"), centre, this.height / 2 - 96, 0xFFFFE45C);
            String[] labels = PartyGamesGameState.mode == PartyGamesGameState.Mode.BRITISH_90
                ? new String[]{"1 • ONE LINE", "2 • TWO LINES", "3 • FULL HOUSE"}
                : new String[]{"1 • LINE", "2 • PATTERN", "3 • FULL HOUSE"};
            for (int stage = 0; stage < 3; stage++) {
                int y = this.height / 2 - 62 + stage * 54;
                graphics.fill(centre - 204, y - 5, centre + 204, y + 42, 0xAA263447);
                graphics.centeredText(this.font, Component.literal(labels[stage]), centre, y, 0xFFFFD66B);
                String names = PartyGamesGameState.winnersForStage(stage).stream()
                    .map(PartyGamesRelayClient::playerName).reduce((a, b) -> a + "  •  " + b).orElse("No winner recorded");
                graphics.centeredText(this.font, Component.literal(names), centre, y + 20, 0xFFFFFFFF);
            }
            drawPartyHeads(graphics, this.width, this.height / 2 + 88);
        }
    }

    public static void drawPartyHeads(GuiGraphicsExtractor graphics, int width) {
        drawPartyHeads(graphics, width, 5);
    }

    public static void drawPartyHeads(GuiGraphicsExtractor graphics, int width, int y) {
        List<PartyGamesRelayClient.Player> players = PartyGamesRelayClient.players();
        if (players.isEmpty()) return;
        int headSize = Math.min(24, Math.max(8, (width - 300) / players.size() - 4));
        int gap = headSize <= 10 ? 2 : 4;
        int totalWidth = players.size() * headSize + Math.max(0, players.size() - 1) * gap;
        int x = Math.max(8, width - 48 - totalWidth);
        for (PartyGamesRelayClient.Player player : players) {
            String id = player.uuid();
            try {
                UUID uuid = UUID.fromString(id);
                PlayerSkin skin = PARTY_SKINS.get(id);
                if (skin == null) {
                    if (PENDING_SKINS.add(id)) {
                        Minecraft.getInstance().getSkinManager().get(new GameProfile(uuid, player.name()))
                            .whenComplete((result, error) -> {
                                if (result != null) result.ifPresent(value -> PARTY_SKINS.put(id, value));
                                PENDING_SKINS.remove(id);
                            });
                    }
                    PlayerFaceExtractor.extractRenderState(graphics, DefaultPlayerSkin.get(uuid), x, y, headSize);
                } else {
                    PlayerFaceExtractor.extractRenderState(graphics, skin, x, y, headSize);
                }
            } catch (RuntimeException error) {
                graphics.fill(x, y, x + headSize, y + headSize, player.host() ? 0xFFFFD84D : 0xFF405A7A);
                String initial = player.name().isEmpty() ? "?" : player.name().substring(0, 1).toUpperCase();
                graphics.centeredText(Minecraft.getInstance().font, Component.literal(initial), x + headSize / 2, y + Math.max(0, headSize / 4), 0xFFFFFFFF);
            }
            x += headSize + gap;
        }
    }

    private static void animateCompanion(LivingEntity entity, float headMotionScale) {
        // Small, continuous idle look-around. The vanilla renderer keeps the
        // original mob model and texture; only its head/body orientation varies.
        float phase = (System.currentTimeMillis() % 7200L) / 7200.0F * (float)(Math.PI * 2.0);
        float headYaw = (float)Math.sin(phase) * 13.0F * headMotionScale;
        float bodyYaw = (float)Math.sin(phase * 0.55F) * 3.0F;
        entity.setYRot(bodyYaw);
        entity.setYBodyRot(bodyYaw);
        entity.setYHeadRot(headYaw);
    }

    private void drawPetPreview(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        var level = Minecraft.getInstance().level;
        String pet = CosmeticProfile.equipped();
        if (level != null && pet.equals("wolf")) {
            Wolf wolf = new Wolf((EntityType<Wolf>) BuiltInRegistries.ENTITY_TYPE
                .get(Identifier.fromNamespaceAndPath("minecraft", "wolf")).orElseThrow().value(), level);
            wolf.setId(-1);
            wolf.setTame(true, true);
            wolf.setInSittingPose(PartyGamesGameState.petActionTicks > 0);
            animateCompanion(wolf, 1.0F);
            InventoryScreen.extractEntityInInventoryFollowsMouse(graphics, 12, this.height - 142,
                112, this.height - 18, 58, 0.0F, mouseX, mouseY, wolf);
            return;
        }
        if (level != null && pet.equals("mini_bee")) {
            Bee bee = new Bee((EntityType<Bee>) BuiltInRegistries.ENTITY_TYPE
                .get(Identifier.fromNamespaceAndPath("minecraft", "bee")).orElseThrow().value(), level);
            bee.setId(-2);
            animateCompanion(bee, 1.0F);
            InventoryScreen.extractEntityInInventoryFollowsMouse(graphics, 12, this.height - 142,
                112, this.height - 18, 48, 0.0F, mouseX, mouseY, bee);
            return;
        }
        if (level != null && pet.equals("toy_duck")) {
            Chicken chicken = new Chicken((EntityType<Chicken>) BuiltInRegistries.ENTITY_TYPE
                .get(Identifier.fromNamespaceAndPath("minecraft", "chicken")).orElseThrow().value(), level);
            chicken.setId(-3);
            animateCompanion(chicken, 1.0F);
            InventoryScreen.extractEntityInInventoryFollowsMouse(graphics, 12, this.height - 142,
                112, this.height - 18, 48, 0.0F, mouseX, mouseY, chicken);
            return;
        }
        if (level != null && pet.equals("villager")) {
            Villager villager = new Villager((EntityType<Villager>) BuiltInRegistries.ENTITY_TYPE
                .get(Identifier.fromNamespaceAndPath("minecraft", "villager")).orElseThrow().value(), level);
            villager.setId(-4);
            animateCompanion(villager, 0.7F);
            InventoryScreen.extractEntityInInventoryFollowsMouse(graphics, 12, this.height - 142,
                112, this.height - 18, 58, 0.0F, mouseX, mouseY, villager);
            return;
        }
        // Use the real vanilla mob artwork rather than the old hand-drawn
        // placeholder creatures. These textures are supplied by Minecraft.
        Identifier mobImage = switch (pet) {
            case "mini_bee" -> Identifier.fromNamespaceAndPath("minecraft", "textures/item/bee_spawn_egg.png");
            case "ender_dragon" -> Identifier.fromNamespaceAndPath("minecraft", "textures/item/dragon_head.png");
            case "toy_duck" -> Identifier.fromNamespaceAndPath("minecraft", "textures/item/chicken_spawn_egg.png");
            case "villager" -> Identifier.fromNamespaceAndPath("minecraft", "textures/item/villager_spawn_egg.png");
            case "enderman" -> Identifier.fromNamespaceAndPath("minecraft", "textures/item/enderman_spawn_egg.png");
            case "slime" -> Identifier.fromNamespaceAndPath("minecraft", "textures/item/slime_spawn_egg.png");
            default -> null;
        };
        if (mobImage != null) {
            graphics.fill(8, this.height - 146, 116, this.height - 12, 0xAA111820);
            graphics.blit(mobImage, 20, this.height - 136, 84, 84, 0.0F, 0.0F, 1.0F, 1.0F);
            return;
        }
        graphics.pose().pushMatrix();
        graphics.pose().translate(18.0F, this.height - 112.0F);
        graphics.pose().scale(1.5F, 1.5F);
        drawCompanion(graphics, 0, 0);
        graphics.pose().popMatrix();
    }

    private void drawCompanion(GuiGraphicsExtractor graphics, int x, int y) {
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
        String accessory = CosmeticProfile.equippedAccessory();
        if (accessory.equals("accessory_hat") || accessory.equals("accessory_crown")) {
            graphics.fill(x + 22, y - 7, x + 40, y - 3, accessory.equals("accessory_crown") ? 0xFFFFE45C : 0xFF303A70);
        } else if (accessory.equals("accessory_scarf")) {
            graphics.fill(x + 8, y + 17, x + 31, y + 21, 0xFFE34B59);
        } else if (accessory.equals("accessory_wings")) {
            graphics.fill(x + 1, y + 5, x + 8, y + 14, 0x99FFFFFF);
            graphics.fill(x + 28, y + 2, x + 35, y + 10, 0x99FFFFFF);
        }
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

    private void drawAnnouncer(GuiGraphicsExtractor graphics) {
        int x = this.width - 104;
        int y = this.height - 174;
        graphics.fill(x - 7, y - 16, x + 78, y + 2, 0xDD111820);
        String heading = PartyGamesGameState.mode == PartyGamesGameState.Mode.ARCADE_4X4 ? "PUPPET BINGO" : "ANNOUNCER";
        graphics.centeredText(this.font, Component.literal(heading), x + 35, y - 12, 0xFFFFE45C);
        // A larger Minecraft-inspired host: block hair, a shaped face,
        // bright eyes, a nose, collar and jacket instead of the old flat square.
        if (PartyGamesGameState.mode == PartyGamesGameState.Mode.ARCADE_4X4) {
            graphics.fill(x + 8, y + 2, x + 66, y + 59, 0xFF287B70);
            graphics.fill(x + 14, y + 8, x + 34, y + 28, 0xFFFFFFFF);
            graphics.fill(x + 42, y + 8, x + 60, y + 28, 0xFFFFFFFF);
            graphics.fill(x + 22, y + 14, x + 29, y + 24, 0xFF111827);
            graphics.fill(x + 48, y + 14, x + 55, y + 24, 0xFF111827);
            graphics.fill(x + 25, y + 35, x + 52, y + 48, 0xFF6E203D);
            graphics.fill(x + 29, y + 35, x + 48, y + 39, 0xFFFFFFFF);
            graphics.fill(x + 5, y + 59, x + 69, y + 78, 0xFF5D3E91);
        } else {
            // Pixel-art announcer with hair, ears, eyes, nose, shirt and tie.
            graphics.fill(x + 7, y + 1, x + 68, y + 61, 0xFF30221F);
            graphics.fill(x + 14, y + 8, x + 61, y + 56, 0xFFF0C69E);
            graphics.fill(x + 14, y + 8, x + 61, y + 18, 0xFF4A2D25);
            graphics.fill(x + 7, y + 17, x + 17, y + 48, 0xFF4A2D25);
            graphics.fill(x + 58, y + 17, x + 68, y + 48, 0xFF4A2D25);
            graphics.fill(x + 22, y + 25, x + 29, y + 32, 0xFF211B19);
            graphics.fill(x + 46, y + 25, x + 53, y + 32, 0xFF211B19);
            graphics.fill(x + 35, y + 31, x + 41, y + 39, 0xFFD69F78);
            graphics.fill(x + 27, y + 47, x + 48, y + 51, 0xFF8B4547);
            graphics.fill(x + 4, y + 60, x + 71, y + 82, 0xFF315F91);
            graphics.fill(x + 29, y + 60, x + 46, y + 70, 0xFFE2E8F0);
            graphics.fill(x + 35, y + 68, x + 40, y + 79, 0xFFB63D4D);
        }
        boolean talking = PartyGamesAudio.isAnnouncementPlaying()
            && (System.currentTimeMillis() / 135L) % 2L == 0L;
        graphics.fill(x + 28, y + 34, x + 45, y + (talking ? 48 : 39), 0xFF35151C);
        if (talking) {
            graphics.fill(x + 30, y + 35, x + 43, y + 38, 0xFFFFFFFF);
            graphics.fill(x + 32, y + 42, x + 41, y + 46, 0xFFB83E59);
        }
        graphics.fill(x + 19, y + 33, x + 24, y + 37, 0x55E96B73);
        graphics.fill(x + 49, y + 33, x + 54, y + 37, 0x55E96B73);
        graphics.fill(x + 58, y + 38, x + 68, y + 40, 0xFFB8C8D8);
        graphics.fill(x + 65, y + 35, x + 68, y + 43, 0xFFB8C8D8);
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
        int panelY = Math.max(24, this.height / 2 - 122);
        if (event.button() == 0 && !CosmeticProfile.equipped().isEmpty() && mouseX >= 12 && mouseX <= 112
            && mouseY >= this.height - 142 && mouseY <= this.height - 18) {
            PartyGamesGameState.interactWithPet();
            return true;
        }
        if (event.button() == 0 && mouseX >= 21 && mouseX <= 111 && mouseY >= panelY + 90 && mouseY <= panelY + 106) {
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
                int cellW = grid == 4 ? ARCADE_CELL_WIDTH : PartyGamesGameState.mode == PartyGamesGameState.Mode.IMAGE_5X5 ? IMAGE_CELL_WIDTH : STANDARD_CELL_WIDTH;
                int cellH = grid == 4 ? ARCADE_CELL_HEIGHT : PartyGamesGameState.mode == PartyGamesGameState.Mode.IMAGE_5X5 ? IMAGE_CELL_HEIGHT : STANDARD_CELL_HEIGHT;
                int startX = centre - (grid * cellW) / 2;
                int startY = Math.max(105, (this.height - 120 - grid * cellH) / 2);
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
