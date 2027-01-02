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
    private boolean connectedAtOpen;
    private int ticksLeft = 20 * 15;
    private boolean submitted;
    private int page, overdue;
    private List<String> visibleMaps(int start, int spacing) {
        int perPage = Math.max(1,(height-start-32)/spacing)*2;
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
        if(WorldGameExclusivity.active()){
            if(PartyMinigameState.active()&&PartyMinigameState.game()==PartyMinigameState.Game.MURDER_MYSTERY&&game==PartyMinigameState.Game.MURDER_MYSTERY){Minecraft.getInstance().gui.setScreen(null);return;}
            if(WorldGameExclusivity.main()&&PartyMinigameState.game()==game&&!PartyMinigameState.ejectionPresentation()&&!PartyMinigameState.amongEliminationPresentation()){
                Minecraft.getInstance().gui.setScreen(game==PartyMinigameState.Game.HUNGER_GAMES&&PartyMinigameState.hungerLobbyActive()?new PartyServerLobbyScreen(true):
                    PartyMinigameState.meetingActive()?new PartyMeetingScreen():new PartyMinigameScreen());
            }else WorldGameExclusivity.notice();
            return;
        }
        if(game==PartyMinigameState.Game.HUNGER_GAMES){HungerPublicLobby.openScreen();return;}
        SharedPartyGame.selectForOpen(game.name());
        Minecraft.getInstance().gui.setScreen(new PartyMinigameMapScreen(game, View.PLAY, mapsFor(game), false));
    }
    public static void openVote(PartyMinigameState.Game game, List<String> maps, boolean host) {
        if(WorldGameExclusivity.active())return;
        if(game==PartyMinigameState.Game.HUNGER_GAMES){HungerPublicLobby.openScreen();return;}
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
            else PartyGamesMenuScreen.openMinigames();
        }).bounds(left + 10, 18, 88, 24).build());
        if (view == View.PLAY) {
            addRenderableWidget(Button.builder(Component.literal("+ CREATE MAP"), b -> show(View.CREATE, List.of(), false))
                .bounds(left + panelWidth - 132, 18, 122, 24).build());
            int y = 74;
            if (PartyGamesRelayClient.isConnected() && PartyGamesRelayClient.isHost() && !maps.isEmpty()) {
                addRenderableWidget(Button.builder(Component.literal("START PARTY MAP VOTE"), b -> startVote())
                    .bounds(left + 14, 56, panelWidth - 28, 28).build());
                y = 104;
            }
            if(game==PartyMinigameState.Game.HOT_POTATO){
                addRenderableWidget(Button.builder(Component.literal("TNT SHOP • PREVIEW AND EQUIP"), b->Minecraft.getInstance().gui.setScreen(new TntTagShopScreen(this)))
                    .bounds(left+14,y,panelWidth-28,27).build());
                y+=32;
            }
            if (!PartyGamesRelayClient.isConnected()||PartyGamesRelayClient.isHost()) {
                if(game==PartyMinigameState.Game.HOT_POTATO){
                    addRenderableWidget(Button.builder(Component.literal("PLAY HERE • NO MAP"),b->PartyGamesMenuScreen.startPartyMode(game))
                        .bounds(left+14,y,panelWidth-28,27).build());
                    y+=32;
                }
                int grid=0,cw=(panelWidth-34)/2;
                for (String map : visibleMaps(y,32)) {
                    final String selected = map;
                    addRenderableWidget(Button.builder(Component.literal("PLAY  •  " + map),
                        b -> {if(PartyGamesRelayClient.isHost())PartyGamesRelayClient.sendMinigameMapVoteResult(game,selected,game==PartyMinigameState.Game.HUNGER_GAMES?HungerGamesMapManager.exportArenaJson(selected):PartyMapEditor.exportMapJson(selected));PartyGamesMenuScreen.startMinigameWithMap(game, selected);})
                        .bounds(left+14+(grid%2)*(cw+6),y+(grid/2)*32,cw,27).build());
                    grid++;
                }
            }
        } else if (view == View.CREATE) {
            mapNameInput = new EditBox(font, left + 24, 112, panelWidth - 48, 28, Component.literal("Map name"));
            mapNameInput.setMaxLength(32); addRenderableWidget(mapNameInput);
            addRenderableWidget(Button.builder(Component.literal("CREATE " + mode(game).toUpperCase(java.util.Locale.ROOT) + " MAP"),
                b -> createMap()).bounds(left + 24, 154, panelWidth - 48, 32).build());
        } else {
            int y = 104, buttonWidth = (panelWidth-34)/2,grid=0;
            for (String map : visibleMaps(y,34)) {
                final String selected = map;
                addRenderableWidget(Button.builder(Component.literal("VOTE  •  " + map), b -> castVote(selected))
                    .bounds(left+14+(grid%2)*(buttonWidth+6),y+(grid/2)*34,buttonWidth,28).build());
                grid++;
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
        graphics.fill(0, 0, width, height, 0xff121127);
        int accent=PassArt.palette[CosmeticProfile.tint(false)];
        for(int i=0;i<32;i++)graphics.fill(0,i*height/32,width,(i+1)*height/32,((68-i*2)<<24)|(accent&0xffffff));
        int panelWidth = Math.min(650, width - 32), left = (width - panelWidth) / 2, top = 48;
        int panelHeight = height - 54;
        graphics.fill(left,top,left+panelWidth,top+panelHeight,0xdf19162e);
        graphics.fill(left,top,left+panelWidth,top+3,accent);
        String title = switch(game){case MURDER_MYSTERY->"MURDER MYSTERY";case AMONG_US->"AMONG US";case HUNGER_GAMES->"HUNGER GAMES / BR";case HOT_POTATO->"HOT POTATO";default->"HIDE AND SEEK";};
        graphics.centeredText(font, Component.literal(title + (view == View.PLAY ? " • CHOOSE AN ARENA" : view == View.CREATE ? " • CREATE MAP" : " • PARTY MAP VOTE")),
            width / 2, 6, 0xFFFFD84D);
        if (view == View.PLAY) {
            graphics.centeredText(font, Component.literal(PartyGamesRelayClient.isConnected()
                ? (PartyGamesRelayClient.isHost() ? "Choose an arena or start a party map vote." : "Waiting for the party host to start a map vote.")
                : "Choose a saved arena or create a new one."), width / 2, PartyGamesRelayClient.isConnected()&&PartyGamesRelayClient.isHost()&&!maps.isEmpty()?90:58, 0xFFFFFFFF);
            if (maps.isEmpty()&&game!=PartyMinigameState.Game.HOT_POTATO) graphics.centeredText(font, Component.literal("NO SAVED MAPS YET • CREATE ONE TO GET STARTED"),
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
        for(var child:children())if(child instanceof Button button&&button.visible){
            int x=button.getX(),y=button.getY(),w=button.getWidth(),h=button.getHeight();
            boolean hover=mouseX>=x&&mouseX<x+w&&mouseY>=y&&mouseY<y+h;
            graphics.fill(x,y+2,x+w,y+h+2,0xff110f24);
            graphics.fill(x,y,x+w,y+h,hover&&button.active?0xffffcf58:0xff383357);
            graphics.fill(x+2,y+2,x+w-2,y+4,0x669f92c5);
            graphics.centeredText(font,Component.literal(font.plainSubstrByWidth(button.getMessage().getString(),Math.max(1,w-6))),x+w/2,y+(h-8)/2,hover&&button.active?0xff19162e:0xffffffff);
        }
    }
    @Override public boolean isPauseScreen() { return false; }
}
