package uk.bendiebuildstudios.partygames;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Play/Create map flow and host-resolved party map voting for Among Us and Hide and Seek. */
public final class PartyMinigameMapScreen extends Screen {
    private enum View { PLAY, CREATE, VOTE }
    private static final Random RANDOM = new Random();
    private static PartyMinigameMapScreen current;
    private final PartyMinigameState.Game game;
    private final View view;
    private final boolean hostVote;
    private final List<String> maps;
    private final Map<String, String> votes = new LinkedHashMap<>();
    private EditBox mapNameInput;
    private EditBox inviteCodeInput;
    private boolean connectedAtOpen;
    private int ticksLeft = 20 * 15;
    private boolean submitted;
    private int page, overdue;
    private List<String> visibleMaps(int start, int spacing) {
        int perPage = Math.max(1,(height-start-32)/spacing);
        int pages = Math.max(1,(maps.size()+perPage-1)/perPage);
        page = Math.min(page,pages-1);
        if (pages > 1) {
            if (page>0) addRenderableWidget(Button.builder(Component.literal("← PREV"), b->{page--;rebuildWidgets();})
                .bounds(width/2-106,height-27,100,21).build());
            if (page+1<pages) addRenderableWidget(Button.builder(Component.literal("NEXT →"), b->{page++;rebuildWidgets();})
                .bounds(width/2+6,height-27,100,21).build());
        }
        return maps.subList(page*perPage,Math.min(maps.size(),(page+1)*perPage));
    }
    public static void cancelVote(String gameName) {
        if (current == null || current.view != View.VOTE || !current.game.name().equals(gameName)) return;
        var client = Minecraft.getInstance();
        var vote = current;
        current = null;
        if (client.gui.screen()==vote) openPlay(vote.game);
        if (client.player!=null) client.player.sendSystemMessage(Component.literal("§eMap vote cancelled."));
    }
    private void leaveVote() {
        if (view != View.VOTE || current != this) return;
        current = null;
        if (hostVote && PartyGamesRelayClient.isHost()) PartyGamesRelayClient.cancelMapVote(game);
    }
    @Override public void onClose() { leaveVote(); super.onClose(); }

    private PartyMinigameMapScreen(PartyMinigameState.Game game, View view, List<String> maps, boolean hostVote) {
        super(Component.literal(mode(game).toUpperCase(java.util.Locale.ROOT)+" Maps"));
        this.game = game; this.view = view; this.maps = List.copyOf(maps); this.hostVote = hostVote; connectedAtOpen = PartyGamesRelayClient.isConnected(); current = this;
    }
    static String mode(PartyMinigameState.Game game) {
        return switch(game){case MURDER_MYSTERY->"murdermystery";case AMONG_US->"amongus";case HUNGER_GAMES->"hungergames";case HOT_POTATO->"hotpotato";default->"hidenseek";};
    }
    static List<String> mapsFor(PartyMinigameState.Game game){return game==PartyMinigameState.Game.HUNGER_GAMES?HungerGamesMapManager.mapNames():PartyMapEditor.savedMapNames(mode(game));}
    public static void openPlay(PartyMinigameState.Game game) {
        Minecraft.getInstance().gui.setScreen(new PartyMinigameMapScreen(game, View.PLAY, mapsFor(game), false));
    }
    public static void openVote(PartyMinigameState.Game game, List<String> maps, boolean host) {
        Minecraft.getInstance().gui.setScreen(new PartyMinigameMapScreen(game, View.VOTE, maps, host));
    }
    public static void receiveVote(String voterId, String map) {
        if (current != null && current.view == View.VOTE && current.hostVote && current.maps.contains(map))
            if (voterId != null && !voterId.isBlank() && Minecraft.getInstance().gui.screen() == current
                    && PartyGamesRelayClient.players().stream().anyMatch(p -> p.id().equals(voterId)))
                current.votes.putIfAbsent(voterId, map);
    }
    public static void receiveResult(String gameName, String map, String mapJson) {
        try {
            PartyMinigameState.Game game = PartyMinigameState.Game.valueOf(gameName);
            if (game == PartyMinigameState.Game.HUNGER_GAMES) {
                if (!mapJson.isBlank()) HungerGamesMapManager.importArenaJson(map, mapJson);
                HungerGamesMapManager.selectForMenu(map);
            } else {
                if (!mapJson.isBlank()) PartyMapEditor.importMapJson(map, mapJson);
                PartyMapEditor.selectForMenu(map, mode(game));
            }
            var client = Minecraft.getInstance();
            if (current != null && current.view == View.VOTE && current.game == game) {
                if (client.gui.screen() == current) client.gui.setScreen(null);
                current = null;
            }
        } catch (RuntimeException ignored) { }
    }
    private void show(View next, List<String> options, boolean isHost) {
        Minecraft.getInstance().gui.setScreen(new PartyMinigameMapScreen(game, next, options, isHost));
    }
    @Override protected void init() {
        int panelWidth = Math.min(650, width - 32), left = (width - panelWidth) / 2;
        addRenderableWidget(Button.builder(Component.literal("← BACK"), b -> {
            leaveVote();
            if (view == View.CREATE) show(View.PLAY, mapsFor(game), false);
            else Minecraft.getInstance().gui.setScreen(new PartyGamesMenuScreen());
        }).bounds(left + 10, 18, 88, 24).build());
        if (view == View.PLAY) {
            addRenderableWidget(Button.builder(Component.literal("+ CREATE MAP"), b -> show(View.CREATE, List.of(), false))
                .bounds(left + panelWidth - 132, 18, 122, 24).build());
            int y = 104;
            if (!PartyGamesRelayClient.isConnected()) {
                addRenderableWidget(Button.builder(Component.literal(panelWidth<334?"CREATE PARTY":"CREATE PRIVATE PARTY"), b ->
                    PartyGamesRelayClient.createLobby(Minecraft.getInstance().getUser().getName()))
                    .bounds(left + 14, 56, Math.min(154,panelWidth-180), 28).build());
                inviteCodeInput = new EditBox(font, left + 24 + Math.min(154,panelWidth-180), 56, Math.max(66, panelWidth - 284), 28, Component.literal("Invite code"));
                inviteCodeInput.setMaxLength(6);
                addRenderableWidget(inviteCodeInput);
                addRenderableWidget(Button.builder(Component.literal("JOIN"), b ->
                    PartyGamesRelayClient.joinLobby(inviteCodeInput.getValue(), Minecraft.getInstance().getUser().getName()))
                    .bounds(left + panelWidth - 96, 56, 82, 28).build());
                y = 104;
            }
            if (PartyGamesRelayClient.isConnected() && PartyGamesRelayClient.isHost() && !maps.isEmpty()) {
                addRenderableWidget(Button.builder(Component.literal("START PARTY MAP VOTE"), b -> startVote())
                    .bounds(left + 14, 56, panelWidth - 28, 28).build());
                y = 104;
            }
            if (!PartyGamesRelayClient.isConnected()||PartyGamesRelayClient.isHost()) {
                for (String map : visibleMaps(y,32)) {
                    final String selected = map;
                    addRenderableWidget(Button.builder(Component.literal("PLAY  •  " + map),
                        b -> {if(PartyGamesRelayClient.isHost())PartyGamesRelayClient.sendMinigameMapVoteResult(game,selected,PartyMapEditor.exportMapJson(selected));PartyGamesMenuScreen.startMinigameWithMap(game, selected);})
                        .bounds(left + 14, y, panelWidth - 28, 27).build());
                    y += 32;
                }
            }
        } else if (view == View.CREATE) {
            mapNameInput = new EditBox(font, left + 24, 112, panelWidth - 48, 28, Component.literal("Map name"));
            mapNameInput.setMaxLength(32); addRenderableWidget(mapNameInput);
            addRenderableWidget(Button.builder(Component.literal("CREATE " + mode(game).toUpperCase(java.util.Locale.ROOT) + " MAP"),
                b -> createMap()).bounds(left + 24, 154, panelWidth - 48, 32).build());
        } else {
            int y = 104, buttonWidth = Math.min(390, panelWidth - 40);
            for (String map : visibleMaps(y,34)) {
                final String selected = map;
                addRenderableWidget(Button.builder(Component.literal("VOTE  •  " + map), b -> castVote(selected))
                    .bounds((width - buttonWidth) / 2, y, buttonWidth, 28).build());
                y += 34;
            }
        }
    }
    private void createMap() {
        String name = mapNameInput == null ? "" : mapNameInput.getValue().trim();
        if (!name.matches("[A-Za-z0-9_-]{1,32}")) {
            if (Minecraft.getInstance().player != null) Minecraft.getInstance().player.sendSystemMessage(
                Component.literal("§cUse 1–32 letters, numbers, underscores or hyphens for the map name."));
            return;
        }
        if (!PartyMapEditor.createForMenu(name, mode(game))) {
            if (Minecraft.getInstance().player != null) Minecraft.getInstance().player.sendSystemMessage(
                Component.literal("§cThat map already exists or could not be created."));
            return;
        }
        Minecraft.getInstance().gui.setScreen(null);
    }
    private void startVote() {
        if (!PartyGamesRelayClient.isHost() || maps.isEmpty()) return;
        PartyGamesRelayClient.sendMinigameMapVoteStart(game, maps);
        openVote(game, maps, true);
    }
    private void castVote(String map) {
        if (submitted) return;
        submitted = true;
        if (hostVote) votes.put(PartyGamesRelayClient.playerId().isBlank() ? "HOST" : PartyGamesRelayClient.playerId(), map);
        else PartyGamesRelayClient.sendMinigameMapVote(map);
        if (Minecraft.getInstance().player != null) Minecraft.getInstance().player.sendSystemMessage(
            Component.literal("§aVote submitted for " + map + ". Waiting for the host to start the game."));
    }
    @Override public void tick() {
        if (view == View.PLAY && PartyGamesRelayClient.isConnected() != connectedAtOpen
            && Minecraft.getInstance().gui.screen() == this) {
            openPlay(game);
            return;
        }
        if (view != View.VOTE || Minecraft.getInstance().gui.screen() != this) return;
        if (connectedAtOpen && (!PartyGamesRelayClient.isConnected() || hostVote != PartyGamesRelayClient.isHost())) {
            current = null;
            openPlay(game);
            return;
        }
        if (!hostVote) {
            if (ticksLeft>0) ticksLeft--;
            else if (++overdue>=200) cancelVote(game.name());
            return;
        }
        var members = PartyGamesRelayClient.players();
        if (!members.isEmpty()) votes.keySet().removeIf(id -> !id.equals("HOST") &&
            !id.equals(PartyGamesRelayClient.playerId()) && members.stream().noneMatch(p -> p.id().equals(id)));
        if (--ticksLeft <= 0) resolveVote();
    }
    private void resolveVote() {
        if (!hostVote || Minecraft.getInstance().gui.screen() != this || maps.isEmpty()) return;
        Map<String, Integer> totals = new LinkedHashMap<>();
        for (String map : maps) totals.put(map, 0);
        for (String map : votes.values()) totals.computeIfPresent(map, (key, value) -> value + 1);
        int high = totals.values().stream().mapToInt(Integer::intValue).max().orElse(0);
        List<String> tied = totals.entrySet().stream().filter(e -> e.getValue() == high).map(Map.Entry::getKey).toList();
        String winner = tied.isEmpty() ? maps.get(0) : tied.get(RANDOM.nextInt(tied.size()));
        PartyGamesRelayClient.sendMinigameMapVoteResult(game, winner, game==PartyMinigameState.Game.HUNGER_GAMES?HungerGamesMapManager.exportArenaJson(winner):PartyMapEditor.exportMapJson(winner));
        current = null;
        PartyGamesMenuScreen.startMinigameWithMap(game, winner);
    }
    @Override public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        graphics.fill(0, 0, width, height, 0xFF111A35);
        int panelWidth = Math.min(650, width - 32), left = (width - panelWidth) / 2, top = 48;
        int panelHeight = height - 54;
        graphics.fill(left, top, left + panelWidth, top + panelHeight, 0xFF28345F);
        graphics.fill(left, top, left + panelWidth / 4, top + 5, 0xFFFF5C8A);
        graphics.fill(left + panelWidth / 4, top, left + panelWidth / 2, top + 5, 0xFF42D9F5);
        graphics.fill(left + panelWidth / 2, top, left + panelWidth * 3 / 4, top + 5, 0xFFFFD84D);
        graphics.fill(left + panelWidth * 3 / 4, top, left + panelWidth, top + 5, 0xFF8BE36B);
        String title = switch(game){case MURDER_MYSTERY->"MURDER MYSTERY";case AMONG_US->"AMONG US";case HUNGER_GAMES->"HUNGER GAMES / BR";case HOT_POTATO->"HOT POTATO";default->"HIDE AND SEEK";};
        graphics.centeredText(font, Component.literal(title + (view == View.PLAY ? " • PLAY MAP" : view == View.CREATE ? " • CREATE MAP" : " • PARTY MAP VOTE")),
            width / 2, 6, 0xFFFFD84D);
        if (view == View.PLAY) {
            graphics.centeredText(font, Component.literal(PartyGamesRelayClient.isConnected()
                ? (PartyGamesRelayClient.isHost() ? "Choose a party vote, then everyone picks the map." : "Waiting for the party host to start a map vote.")
                : "Choose a saved map or create a new one."), width / 2, 90, 0xFFFFFFFF);
            if (maps.isEmpty()) graphics.centeredText(font, Component.literal("NO SAVED MAPS YET • CREATE ONE TO GET STARTED"),
                width / 2, 138, 0xFFFFC56B);
        } else if (view == View.CREATE) {
            graphics.centeredText(font, Component.literal("Give your map a name. You'll then record its layout in-world."),
                width / 2, 84, 0xFFFFFFFF);
            graphics.centeredText(font, Component.literal(game == PartyMinigameState.Game.AMONG_US
                ? "Among Us setup requires tasks, a meeting button and a lights panel."
                : "Paint the playable floor, save a warp and add practice bots as needed."),
                width / 2, 198, 0xFFB9C9FF);
        } else {
            graphics.centeredText(font, Component.literal(hostVote
                ? "Voting closes in " + ((ticksLeft + 19) / 20) + "s • votes received: " + votes.size()
                : (ticksLeft == 0 ? "WAITING FOR THE HOST RESULT" :
                    (submitted ? "VOTE SUBMITTED" : "PICK A MAP") + " • " + ((ticksLeft + 19) / 20) + "s")),
                width / 2, 90, 0xFFFFFFFF);
        }
        super.extractRenderState(graphics, mouseX, mouseY, delta);
    }
    @Override public boolean isPauseScreen() { return false; }
}
