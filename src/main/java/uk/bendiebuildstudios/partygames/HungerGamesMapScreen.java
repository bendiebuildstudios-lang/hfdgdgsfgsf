package uk.bendiebuildstudios.partygames;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Saved arena chooser used by /hungergames, /hg and /br. */
public final class HungerGamesMapScreen extends Screen {
    private final List<String> maps;

    private HungerGamesMapScreen() {
        super(Component.literal("Hunger Games / Battle Royale Arenas"));
        maps = HungerGamesMapManager.mapNames();
    }

    public static void open() { PartyMinigameMapScreen.openPlay(PartyMinigameState.Game.HUNGER_GAMES); }
    static void openPractice() { Minecraft.getInstance().gui.setScreen(new HungerGamesMapScreen()); }

    @Override
    protected void init() {
        int panelWidth = Math.min(620, width - 32);
        int left = (width - panelWidth) / 2;
        addRenderableWidget(Button.builder(Component.literal("← BACK"), b ->
            Minecraft.getInstance().gui.setScreen(new PartyGamesMenuScreen()))
            .bounds(left + 10, 18, 88, 24).build());
        addRenderableWidget(Button.builder(Component.literal("CREATE ARENA GUIDE"), b -> {
            if (Minecraft.getInstance().player != null) Minecraft.getInstance().player.sendSystemMessage(
                Component.literal("§eCreate an arena with /amap create <name> hungergames. Then use /amap spawn, chest, pos1, pos2 and podium to set it up."));
        }).bounds(left + panelWidth - 174, 18, 164, 24).build());

        addRenderableWidget(Button.builder(Component.literal(PartyMinigameState.hungerDuos()?"MODE: DUOS":"MODE: SOLOS"), b->{
            if(PartyMinigameState.setHungerDuos(!PartyMinigameState.hungerDuos()))b.setMessage(Component.literal(PartyMinigameState.hungerDuos()?"MODE: DUOS":"MODE: SOLOS"));
        }).bounds(width/2-80,110,160,23).build());
        int y = 141;
        for (String map : maps) {
            final String selected = map;
            String label = (map.equalsIgnoreCase(HungerGamesMapManager.activeName()) ? "ACTIVE  •  " : "PLAY  •  ") + map;
            addRenderableWidget(Button.builder(Component.literal(label), b -> selectAndStart(selected))
                .bounds(left + 20, y, panelWidth - 40, 28).build());
            y += 34;
        }
    }

    private void selectAndStart(String map) {
        if (PartyGamesRelayClient.isConnected() && !PartyGamesRelayClient.isHost()) {
            if (Minecraft.getInstance().player != null) Minecraft.getInstance().player.sendSystemMessage(
                Component.literal("§cOnly the party host can choose and start the Hunger Games / BR arena."));
            return;
        }
        if (!HungerGamesMapManager.selectForMenu(map)) {
            if (Minecraft.getInstance().player != null) Minecraft.getInstance().player.sendSystemMessage(
                Component.literal("§cThat arena no longer exists. Reopen /hungergames and choose a saved arena."));
            return;
        }
        if (PartyGamesRelayClient.isConnected()) {
            PartyGamesRelayClient.sendMinigameMapVoteResult(PartyMinigameState.Game.HUNGER_GAMES, map,
                HungerGamesMapManager.exportArenaJson(map));
        }
        PartyGamesMenuScreen.startMinigameWithMap(PartyMinigameState.Game.HUNGER_GAMES, map);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        graphics.fill(0, 0, width, height, 0xFF111A35);
        int panelWidth = Math.min(620, width - 32);
        int left = (width - panelWidth) / 2;
        int panelHeight = Math.max(220, height - 96);
        graphics.fill(left, 48, left + panelWidth, 48 + panelHeight, 0xFF28345F);
        graphics.fill(left, 48, left + panelWidth / 4, 53, 0xFFFF5C8A);
        graphics.fill(left + panelWidth / 4, 48, left + panelWidth / 2, 53, 0xFF42D9F5);
        graphics.fill(left + panelWidth / 2, 48, left + panelWidth * 3 / 4, 53, 0xFFFFD84D);
        graphics.fill(left + panelWidth * 3 / 4, 48, left + panelWidth, 53, 0xFF8BE36B);
        graphics.centeredText(font, Component.literal("HUNGER GAMES / BATTLE ROYALE"), width / 2, 64, 0xFFFFD84D);
        graphics.centeredText(font, Component.literal(PartyGamesRelayClient.isConnected()
            ? (PartyGamesRelayClient.isHost() ? "Choose the arena for your party." : "Waiting for the party host to choose an arena.")
            : "Choose a saved arena to start a match."), width / 2, 82, 0xFFFFFFFF);
        HungerGamesMapManager.Arena arena = HungerGamesMapManager.activeArena();
        graphics.centeredText(font, Component.literal("ACTIVE: " + HungerGamesMapManager.activeName()
            + "  •  SPAWNS: " + arena.spawns().size() + "  •  CHESTS: " + arena.chests().size()),
            width / 2, 96, 0xFFB9C9FF);
        if (maps.isEmpty()) graphics.centeredText(font, Component.literal("NO ARENAS SAVED • CREATE ONE WITH /amap create <name> hungergames"),
            width / 2, 168, 0xFFFFC56B);
        super.extractRenderState(graphics, mouseX, mouseY, delta);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
