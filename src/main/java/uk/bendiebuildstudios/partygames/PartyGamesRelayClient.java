package uk.bendiebuildstudios.partygames;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

public final class PartyGamesRelayClient {
    private static final String BASE_URL = "https://minecraft-party-games-relay.justthisproductions.workers.dev";
    private static final HttpClient HTTP = HttpClient.newHttpClient();
    private static volatile WebSocket socket;
    private static volatile String lobbyCode = "";
    private static volatile String status = "Not connected";
    private static volatile String playerId = "";
    private static volatile boolean host;
    private static volatile List<Player> players = List.of();
    private static volatile java.util.Set<String> verifiedDeveloperIds=java.util.Set.of();
    private static volatile boolean verifyingDeveloper;
    private static volatile long nextDeveloperVerify;

    // All sends share a bounded FIFO. A frame must finish before the next
    // sendText call or Java's WebSocket may reject the second frame.
    private static WebSocket sendSocket;
    private static CompletableFuture<Void> sendTail=CompletableFuture.completedFuture(null);
    private static int pendingFrames;
    private static synchronized void sendFrame(WebSocket ws,String payload){
        if(ws==null||ws.isOutputClosed()||payload.length()>65536)return;
        if(sendSocket!=ws){sendSocket=ws;sendTail=CompletableFuture.completedFuture(null);pendingFrames=0;}
        if(pendingFrames>=256)return;
        pendingFrames++;
        sendTail=sendTail.handle((ignored,error)->(Void)null).thenCompose(ignored->{
            if(socket!=ws||ws.isOutputClosed())return CompletableFuture.<Void>completedFuture(null);
            try{return ws.sendText(payload,true).<Void>handle((sent,error)->null);}
            catch(RuntimeException ex){return CompletableFuture.<Void>completedFuture(null);}
        }).whenComplete((ignored,error)->{synchronized(PartyGamesRelayClient.class){if(sendSocket==ws&&pendingFrames>0)pendingFrames--;}});
    }

    public record Player(String id, String name, boolean host, String uuid) {}
    private PartyGamesRelayClient() {}
    static {
        PartyCheckersState.setBusyCheck(()->QuickDuelState.active()||PartyMemoryFour.tabletopActive());
        QuickDuelState.setBusyCheck(()->PartyCheckersState.active()||PartyMemoryFour.tabletopActive());
    }

    public static void createLobby(String name) {
        status = "Creating party...";
        HttpRequest request = HttpRequest.newBuilder(URI.create(BASE_URL + "/api/lobbies"))
            .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.noBody()).build();
        HTTP.sendAsync(request, HttpResponse.BodyHandlers.ofString()).whenComplete((response, error) -> {
            if (error != null) { status = "Could not create party"; return; }
            try {
                if (response.statusCode() < 200 || response.statusCode() >= 300) {
                    status = "Party creation failed (" + response.statusCode() + ")";
                    return;
                }
                joinLobby(JsonParser.parseString(response.body()).getAsJsonObject().get("code").getAsString(), name);
            } catch (RuntimeException ex) { status = "Invalid relay response"; }
        });
    }

    public static void joinLobby(String code, String name) {
        String clean = code == null ? "" : code.trim().toUpperCase(Locale.ROOT);
        if (!clean.matches("[A-HJ-NP-Z2-9]{6}")) { status = "Enter a valid six-character invite code"; return; }
        leaveSocketOnly();
        playerId = ""; host = false; players = List.of();
        lobbyCode = clean;
        status = "Connecting...";
        URI uri = URI.create(BASE_URL.replace("https://", "wss://") + "/api/lobbies/" + clean + "/ws");
        HTTP.newWebSocketBuilder().buildAsync(uri, new WebSocket.Listener() {
            @Override public void onOpen(WebSocket ws) {
                socket = ws;
                JsonObject hello = new JsonObject();
                hello.addProperty("type", "hello");
                hello.addProperty("name", "Player");
                hello.addProperty("uuid", Minecraft.getInstance().getUser().getProfileId().toString());
                sendFrame(ws,hello.toString());
                status = "Connected";
                ws.request(1);
            }
            @Override public CompletableFuture<?> onText(WebSocket ws, CharSequence data, boolean last) {
                if (last && socket == ws) handleMessage(data.toString());
                ws.request(1);
                return CompletableFuture.completedFuture(null);
            }
            @Override public CompletableFuture<?> onClose(WebSocket ws, int code, String reason) {
                if (socket == ws) {
                    socket = null; playerId = ""; host = false; status = "Disconnected"; players = List.of();verifiedDeveloperIds=java.util.Set.of();
                }
                return CompletableFuture.completedFuture(null);
            }
            @Override public void onError(WebSocket ws, Throwable error) {
                if (socket == ws) {
                    socket = null; playerId = ""; host = false; players = List.of();verifiedDeveloperIds=java.util.Set.of(); status = "Connection error";
                }
            }
        }).whenComplete((ws, error) -> {
            if (error != null) { socket = null; host = false; status = "Could not connect to party"; }
        });
    }

    private static void handleMessage(String raw) {
        try {
            JsonObject message = JsonParser.parseString(raw).getAsJsonObject();
            String type = message.has("type") ? message.get("type").getAsString() : "";
            if (type.equals("connected")) {
                playerId = message.get("playerId").getAsString();
                host = message.get("host").getAsBoolean();
                readPlayers(message.getAsJsonArray("players"));
            } else if (type.equals("players")) {
                readPlayers(message.getAsJsonArray("players"));
            } else if (type.equals("state") && message.has("state")) {
                JsonObject state = message.getAsJsonObject("state");
                Minecraft.getInstance().execute(() -> PartyGamesGameState.applyRelaySnapshot(state));
            } else if (type.equals("event") && message.has("event")) {
                String event = message.get("event").getAsString();
                if(WorldGameExclusivity.blocksEvent(event))return;
                if(event.equals("hg_lobby_action")&&isHost()&&message.has("data")){String actor=message.get("from").getAsString();var data=message.getAsJsonObject("data");Minecraft.getInstance().execute(()->HungerPublicLobby.receiveAction(actor,data));
                } else if(event.equals("hg_lobby_state")&&!isHost()&&message.has("data")){String actor=message.get("from").getAsString();var data=message.getAsJsonObject("data");Minecraft.getInstance().execute(()->HungerPublicLobby.receiveState(actor,data));
                } else if(event.equals("companion_presence")&&message.has("data")){
                    String sender=message.has("from")?message.get("from").getAsString():"";
                    JsonObject data=message.getAsJsonObject("data");
                    Minecraft.getInstance().execute(()->PartyServerLobby.acceptPet(sender,data));
                } else if(event.equals("bingo_card_table")&&message.has("data")){
                    String sender=message.has("from")?message.get("from").getAsString():"";
                    JsonObject data=message.getAsJsonObject("data");Minecraft.getInstance().execute(()->BingoCardTables.receive(sender,data));
                } else if (event.equals("host_ended_game")) {
                    if (!isHost()) Minecraft.getInstance().execute(PartyGamesGameState::applyHostEndedGame);
                } else if (event.equals("bingo_claim")) {
                    Minecraft.getInstance().execute(() -> {
                        int claimedStage = message.has("data") && message.get("data").isJsonObject()
                            && message.getAsJsonObject("data").has("stage")
                            ? message.getAsJsonObject("data").get("stage").getAsInt() : -1;
                        if (claimedStage != PartyGamesGameState.roundStage) return;
                        String claimedGameId = message.has("data") && message.get("data").isJsonObject()
                            && message.getAsJsonObject("data").has("gameId")
                            ? message.getAsJsonObject("data").get("gameId").getAsString() : "";
                        String claimantId = message.has("from") ? message.get("from").getAsString() : "";
                        if (isHost() && message.has("data") && message.get("data").isJsonObject())
                            PartyGamesGameState.acceptRemoteBingoClaim(message.getAsJsonObject("data"), claimantId);
                        // Other clients wait for the host's validated claim snapshot.
                        // Raw claim events must not restart or overlap the voice sequence.
                    });
                } else if (event.equals("gg_message")) {
                    String senderId = message.has("from") ? message.get("from").getAsString() : "";
                    Minecraft.getInstance().execute(() -> {
                        Minecraft client = Minecraft.getInstance();
                        if (client.player != null)
                            client.player.sendSystemMessage(Component.literal("§aGG! §f"
                                + playerName(senderId) + " congratulated the Bingo winners."));
                    });
                } else if (event.equals("tutorial_skip_vote")) {
                    String voterId = message.has("from") ? message.get("from").getAsString() : "";
                    Minecraft.getInstance().execute(() -> {
                        if (Minecraft.getInstance().gui.screen() instanceof PartyGamesTutorialScreen tutorial)
                            tutorial.receiveSkipVote(voterId);
                    });
                } else if (event.equals("tutorial_skip")) {
                    Minecraft.getInstance().execute(() -> {
                        if (Minecraft.getInstance().gui.screen() instanceof PartyGamesTutorialScreen tutorial)
                            tutorial.skipFromVote();
                    });
                } else if (event.equals("image_vote_start") && !isHost() && message.has("data")) {
                    JsonArray themes = message.getAsJsonObject("data").getAsJsonArray("themes");
                    List<PartyGamesImageTheme.Theme> choices = new ArrayList<>();
                    for (var item : themes) {
                        try { choices.add(PartyGamesImageTheme.Theme.valueOf(item.getAsString())); }
                        catch (IllegalArgumentException ignored) { }
                    }
                    if (!choices.isEmpty()&&choices.size()<=3) Minecraft.getInstance().execute(() -> {
                        if(!WorldGameExclusivity.active())Minecraft.getInstance().gui.setScreen(new PartyGamesImageVoteScreen(choices, false));});
                } else if (event.equals("image_vote") && isHost() && message.has("data")) {
                    String voterId = message.has("from") ? message.get("from").getAsString() : "";
                    String theme = message.getAsJsonObject("data").get("theme").getAsString();
                    Minecraft.getInstance().execute(() -> PartyGamesImageVoteScreen.receiveVote(voterId, theme));
                } else if (event.equals("vote_display_tally") && !isHost() && message.has("data")) {
                    String origin=message.has("from")?message.get("from").getAsString():"";JsonObject data=message.getAsJsonObject("data");
                    Minecraft.getInstance().execute(()->{if(players().stream().anyMatch(p->p.host()&&p.id().equals(origin)))VoteDisplayTally.receive(data);});
                } else if (event.equals("tutorial_start") && !isHost() && message.has("data")) {
                    JsonObject data = message.getAsJsonObject("data");
                    PartyGamesGameState.Mode tutorialMode = PartyGamesGameState.Mode.valueOf(data.get("mode").getAsString());
                    PartyGamesImageTheme.Theme tutorialTheme = PartyGamesImageTheme.Theme.valueOf(data.get("imageTheme").getAsString());
                    Minecraft.getInstance().execute(() -> {if(!WorldGameExclusivity.active())Minecraft.getInstance().gui.setScreen(
                        new PartyGamesTutorialScreen(tutorialMode, tutorialTheme, true));});
                } else if (event.equals("minigame_action") && isHost() && message.has("data")) {
                    JsonObject data = message.getAsJsonObject("data");
                    String actor = message.has("from") ? message.get("from").getAsString() : "";
                    Minecraft.getInstance().execute(() -> PartyMinigameState.receiveAction(actor, data));
                } else if (event.equals("minigame_snapshot") && message.has("data")) {
                    String origin=message.has("from")?message.get("from").getAsString():"";
                    if(isHost()||players().stream().noneMatch(p->p.host()&&p.id().equals(origin)))return;
                    JsonObject data = message.getAsJsonObject("data");
                    Minecraft.getInstance().execute(() -> {
                        if(PartyMinigameState.hungerTraining())return;
                        PartyMinigameState.applySnapshot(data);
                        if (Minecraft.getInstance().gui.screen() == null && PartyMinigameState.active() && !PartyGamesClient.gameScreenMinimized()
                            && PartyMinigameState.game() != PartyMinigameState.Game.MURDER_MYSTERY
                            && PartyMinigameState.game() != PartyMinigameState.Game.AMONG_US
                            && PartyMinigameState.game() != PartyMinigameState.Game.HUNGER_GAMES)
                            Minecraft.getInstance().gui.setScreen(new PartyMinigameScreen());
                    });
                } else if (event.equals("minigame_map_vote_cancel") && !isHost() && message.has("data")) {
                    String cancelledGame=message.getAsJsonObject("data").get("game").getAsString();
                    String sender=message.has("from")?message.get("from").getAsString():"";
                    Minecraft.getInstance().execute(()->{
                        if(players().stream().anyMatch(p->p.host() && p.id().equals(sender)))
                            PartyMinigameMapScreen.cancelVote(cancelledGame);
                    });
                } else if (event.equals("minigame_map_vote_start") && !isHost() && message.has("data")) {
                    JsonObject data = message.getAsJsonObject("data");
                    PartyMinigameState.Game game = PartyMinigameState.Game.valueOf(data.get("game").getAsString());
                    List<String> maps = new ArrayList<>();
                    data.getAsJsonArray("maps").forEach(item -> maps.add(item.getAsString()));
                    String origin=message.has("from")?message.get("from").getAsString():"";
                    Minecraft.getInstance().execute(() -> {if(players().stream().noneMatch(p->p.host()&&p.id().equals(origin)))return;
                        PartyWorldVotePads.accept(game,maps,data.has("worldPads")&&data.get("worldPads").isJsonObject()?data.getAsJsonObject("worldPads"):null);PartyMinigameMapScreen.openVote(game,maps,false);});
                } else if (event.equals("minigame_map_vote") && isHost() && message.has("data")) {
                    String voter = message.has("from") ? message.get("from").getAsString() : "";
                    String map = message.getAsJsonObject("data").get("map").getAsString();
                    Minecraft.getInstance().execute(() -> PartyMinigameMapScreen.receiveVote(voter, map));
                } else if (event.equals("minigame_map_vote_result") && !isHost() && message.has("data")) {
                    String origin=message.has("from")?message.get("from").getAsString():"";
                    if(isHost()||players().stream().noneMatch(p->p.host()&&p.id().equals(origin)))return;
                    JsonObject data = message.getAsJsonObject("data");
                    String game = data.get("game").getAsString();
                    String map = data.get("map").getAsString();
                    String mapJson = data.has("mapJson") ? data.get("mapJson").getAsString() : "";
                    Minecraft.getInstance().execute(() -> PartyMinigameMapScreen.receiveResult(game, map, mapJson));
                } else if(event.equals("party_profile")&&message.has("data")){
                    String actor=message.has("from")?message.get("from").getAsString():"";var data=message.getAsJsonObject("data");Minecraft.getInstance().execute(()->PartyProfiles.receive(actor,data));
                } else if(event.equals("party_game")&&!isHost()&&message.has("data")){
                    String sender=message.has("from")?message.get("from").getAsString():"";if(players().stream().noneMatch(p->p.host()&&p.id().equals(sender)))return;
                    var data=message.getAsJsonObject("data");Minecraft.getInstance().execute(()->SharedPartyGame.receive(data));
                } else if(event.equals("memory_action")&&isHost()&&message.has("data")){
                    String actor=message.has("from")?message.get("from").getAsString():"";var data=message.getAsJsonObject("data");Minecraft.getInstance().execute(()->MemoryBuilders.receiveAction(actor,data));
                } else if(event.equals("memory_snapshot")&&!isHost()&&message.has("data")){
                    String sender=message.has("from")?message.get("from").getAsString():"";if(players().stream().noneMatch(p->p.host()&&p.id().equals(sender)))return;
                    var data=message.getAsJsonObject("data");Minecraft.getInstance().execute(()->MemoryBuilders.applySnapshot(data));
                } else if(event.equals("party_board_claim_result")&&message.has("data")&&message.has("from")&&message.get("from").getAsString().equals("relay")){
                    JsonObject data=message.getAsJsonObject("data");Minecraft.getInstance().execute(()->PartyBoardTables.receiveClaim(data));
                } else if(event.equals("party_board_table")&&message.has("data")){
                    String actor=message.has("from")?message.get("from").getAsString():"";JsonObject data=message.getAsJsonObject("data");
                    Minecraft.getInstance().execute(()->PartyBoardTables.receive(actor,data));
                } else if(event.equals("parade_view")&&message.has("data")){
                    String actor=message.has("from")?message.get("from").getAsString():"";JsonObject data=message.getAsJsonObject("data");
                    if(players().stream().noneMatch(p->p.host()&&p.id().equals(actor)))return;
                    Minecraft.getInstance().execute(()->PartyParade.receive(actor,data));
                } else if(event.equals("memory_four_event")&&message.has("data")){
                    String actor=message.has("from")?message.get("from").getAsString():"";JsonObject data=message.getAsJsonObject("data");
                    Minecraft.getInstance().execute(()->PartyMemoryFour.receive(actor,data));
                } else if(event.equals("stageshow_view")&&message.has("data")){
                    String actor=message.has("from")?message.get("from").getAsString():"";JsonObject data=message.getAsJsonObject("data");
                    if(players().stream().noneMatch(p->p.host()&&p.id().equals(actor)))return;
                    Minecraft.getInstance().execute(()->PartyStageShow.receive(actor,data));
                } else if(event.equals("ride_event")&&message.has("data")){
                    String actor=message.has("from")?message.get("from").getAsString():"";JsonObject data=message.getAsJsonObject("data");
                    Minecraft.getInstance().execute(()->PartyRhythmRide.receive(actor,data));
                } else if(event.equals("album_event")&&message.has("data")){
                    String actor=message.has("from")?message.get("from").getAsString():"";JsonObject data=message.getAsJsonObject("data");
                    Minecraft.getInstance().execute(()->PartyAlbum.receive(actor,data));
                } else if(event.equals("toy_mania_event")&&message.has("data")){
                    String actor=message.has("from")?message.get("from").getAsString():"";JsonObject data=message.getAsJsonObject("data");
                    Minecraft.getInstance().execute(()->PartyToyMania.receive(actor,data));
                } else if(event.equals("lava_event")&&message.has("data")){
                    String actor=message.has("from")?message.get("from").getAsString():"";JsonObject data=message.getAsJsonObject("data");
                    Minecraft.getInstance().execute(()->PartyFloorLava.receive(actor,data));
                } else if(event.equals("rhythm_event")&&message.has("data")){
                    String actor=message.has("from")?message.get("from").getAsString():"";JsonObject data=message.getAsJsonObject("data");
                    Minecraft.getInstance().execute(()->PartyRhythm.receive(actor,data));
                } else if(event.equals("bendie_firework")&&message.has("data")){
                    String actor=message.has("from")?message.get("from").getAsString():"";BendieFireworkLauncher.receive(actor,message.getAsJsonObject("data"));
                } else if(event.equals("nightshow_view")&&message.has("data")){
                    String actor=message.has("from")?message.get("from").getAsString():"";JsonObject data=message.getAsJsonObject("data");
                    if(players().stream().noneMatch(p->p.host()&&p.id().equals(actor)))return;
                    Minecraft.getInstance().execute(()->PartyNightShow.receive(actor,data));
                } else if(event.equals("hangman_display")&&message.has("data")){
                    String actor=message.has("from")?message.get("from").getAsString():"";JsonObject data=message.getAsJsonObject("data");
                    if(players().stream().noneMatch(p->p.host()&&p.id().equals(actor)))return;
                    Minecraft.getInstance().execute(()->PartyHangmanDisplay.receive(actor,data));
                } else if((event.equals("drawing_action")||event.equals("drawing_view")||event.equals("hangman_action")||event.equals("hangman_snapshot")||event.equals("family_cards_action")||event.equals("family_cards_view")||event.equals("build_guess_action")||event.equals("build_guess_snapshot")||event.equals("build_guess_prompt")||event.equals("build_battle_action")||event.equals("build_battle_snapshot"))&&message.has("data")){
                    String actor=message.has("from")?message.get("from").getAsString():"";
                    if(actor.isBlank()||actor.equals(playerId())||players().stream().noneMatch(p->p.id().equals(actor)))return;
                    var data=message.getAsJsonObject("data");
                    boolean action=event.endsWith("_action");
                    if(action&&!isHost())return;
                    if(!action&&players().stream().noneMatch(p->p.host()&&p.id().equals(actor)))return;
                    if(data.has("to")&&!data.get("to").getAsString().equals(playerId()))return;
                    Minecraft.getInstance().execute(()->{
                        switch(event){
                            case "drawing_action","drawing_view"->{if(data.has("guesswho")&&data.get("guesswho").getAsBoolean())PartyGuessWho.receive(actor,event,data);else if(data.has("npat")&&data.get("npat").getAsBoolean())PartyNpat.receive(actor,event,data);else PartyDrawingGames.receive(actor,event,data);}
                            case "hangman_action","hangman_snapshot"->PartyHangman.receive(actor,event,data);
                            case "family_cards_action","family_cards_view"->PartyFamilyCards.receive(actor,event,data);
                            case "build_guess_action"->BuildGuess.receiveAction(actor,data);
                            case "build_guess_snapshot"->BuildGuess.applySnapshot(data);
                            case "build_guess_prompt"->BuildGuess.receivePrompt(data);
                            case "build_battle_action"->BuildBattle.receiveAction(actor,data);
                            case "build_battle_snapshot"->BuildBattle.applySnapshot(data);
                        }
                    });
                } else if(event.equals("quick_duel_action")&&message.has("data")){
                    String actor=message.has("from")?message.get("from").getAsString():"";var data=message.getAsJsonObject("data");
                    if(actor.equals(playerId())||players().stream().noneMatch(p->p.id().equals(actor))||!data.has("to")||!data.get("to").getAsString().equals(playerId()))return;
                    String action=data.get("action").getAsString();
                    Minecraft.getInstance().execute(()->{
                        var before=QuickDuelState.incomingInvitation();boolean had=QuickDuelState.hasMatch();QuickDuelState.receiveAction(actor,action);
                        var incoming=QuickDuelState.incomingInvitation();var mc=Minecraft.getInstance();
                        if(incoming!=null&&!incoming.equals(before)){
                            if(!QuickDuelState.otherGameActive()&&!PartyMinigameState.active()&&!(PartyGamesGameState.active&&!PartyGamesGameState.won)&&(mc.gui.screen()==null||mc.gui.screen() instanceof QuickDuelScreen))QuickDuelScreen.open();
                            else if(mc.player!=null)mc.player.sendSystemMessage(Component.literal("§eMini-game invitation received. Open Party Minigames to respond."));
                        }
                        if(!had&&QuickDuelState.hasMatch())openNewQuickDuelMatch();
                    });
                } else if(event.equals("quick_duel_view")&&message.has("data")){
                    String actor=message.has("from")?message.get("from").getAsString():"";var data=message.getAsJsonObject("data");
                    if(actor.equals(playerId())||players().stream().noneMatch(p->p.id().equals(actor))||!data.has("to")||!data.get("to").getAsString().equals(playerId()))return;
                    String view=data.get("view").getAsString();
                    Minecraft.getInstance().execute(()->{boolean had=QuickDuelState.hasMatch();QuickDuelState.receiveView(actor,view);if(!had&&QuickDuelState.hasMatch())openNewQuickDuelMatch();});
                } else if (event.equals("checkers_action") && message.has("data")) {
                    String actor = message.has("from") ? message.get("from").getAsString() : "";
                    String move = message.getAsJsonObject("data").get("move").getAsString();
                    if(actor.equals(playerId())||players().stream().noneMatch(p->p.id().equals(actor)))return;
                    Minecraft.getInstance().execute(() -> {
                        var before=PartyCheckersState.incomingInvitation();boolean hadMatch=PartyCheckersState.hasMatch();
                        PartyCheckersState.receiveRemoteAction(actor,move);
                        var now=PartyCheckersState.incomingInvitation();var mc=Minecraft.getInstance();
                        if(now!=null&&!now.equals(before)){
                            if(!PartyCheckersState.otherGameActive()&&!PartyMinigameState.active()&&!(PartyGamesGameState.active&&!PartyGamesGameState.won)&&(mc.gui.screen()==null||mc.gui.screen() instanceof PartyCheckersScreen))
                                PartyCheckersScreen.openInvitations();
                            else if(mc.player!=null)mc.player.sendSystemMessage(Component.literal("§eCheckers invitation received. Type /checkers to view it."));
                        }
                        if(!hadMatch&&PartyCheckersState.hasMatch())openNewCheckersMatch();
                    });
                } else if (event.equals("checkers_snapshot") && message.has("data")) {
                    String sender=message.has("from")?message.get("from").getAsString():"";
                    if(sender.equals(playerId())||players().stream().noneMatch(p->p.id().equals(sender)))return;
                    String board = message.getAsJsonObject("data").get("board").getAsString();
                    Minecraft.getInstance().execute(() -> {
                        boolean hadMatch=PartyCheckersState.hasMatch();
                        PartyCheckersState.applyRemoteSnapshot(sender,board);
                        if(!hadMatch&&PartyCheckersState.hasMatch())openNewCheckersMatch();
                    });
                }
            }
        } catch (RuntimeException ignored) { status = "Received an invalid party message"; }
    }

    private static void openNewQuickDuelMatch(){
        var mc=Minecraft.getInstance();
        if(PartyGamesClient.quickDuelScreenMinimized()||QuickDuelState.otherGameActive()||PartyMinigameState.active()||(PartyGamesGameState.active&&!PartyGamesGameState.won))return;
        if(mc.gui.screen()==null||mc.gui.screen() instanceof QuickDuelScreen)QuickDuelScreen.open();
        else if(mc.player!=null)mc.player.sendSystemMessage(Component.literal("§aMini-game match ready. Open Party Minigames to play."));
    }
    private static void openNewCheckersMatch(){
        var mc=Minecraft.getInstance();
        if(PartyGamesClient.gameScreenMinimized()||PartyCheckersState.otherGameActive()||PartyMinigameState.active()||(PartyGamesGameState.active&&!PartyGamesGameState.won))return;
        if(mc.gui.screen()==null||mc.gui.screen() instanceof PartyCheckersScreen)mc.gui.setScreen(new PartyCheckersScreen());
        else if(mc.player!=null)mc.player.sendSystemMessage(Component.literal("§aCheckers match ready. Type /checkers to open the board."));
    }
    private static void readPlayers(JsonArray array) {
        List<Player> previous = players;
        List<Player> parsed = new ArrayList<>();
        java.util.Set<String> verified=new java.util.HashSet<>();
        if (array != null) array.forEach(element -> {
            if (!element.isJsonObject()) return;
            JsonObject item = element.getAsJsonObject();
            if(item.has("id")&&item.has("developerVerified")&&item.get("developerVerified").getAsBoolean())verified.add(item.get("id").getAsString());
            parsed.add(new Player(item.has("id") ? item.get("id").getAsString() : "",
                "Player",
                item.has("host") && item.get("host").getAsBoolean(),
                item.has("uuid") ? item.get("uuid").getAsString() : ""));
        });
        players = List.copyOf(parsed);verifiedDeveloperIds=java.util.Set.copyOf(verified);
        host = players.stream().anyMatch(player -> player.id().equals(playerId) && player.host());
        if (socket != null) status = host ? "Connected • Party host" : "Connected • Party member";
        List<String> disconnected = previous.stream().map(Player::id)
            .filter(id -> !id.isBlank() && parsed.stream().noneMatch(player -> player.id().equals(id)))
            .toList();
        if (!disconnected.isEmpty()) Minecraft.getInstance().execute(() ->
            disconnected.forEach(PartyMinigameState::handlePlayerDisconnect));
    }


    public static void redeemCode(String code, Consumer<Integer> callback) {
        String clean = code == null ? "" : code.trim();
        if (!clean.matches("[0-9]{5}")) {
            Minecraft.getInstance().execute(() -> callback.accept(-1));
            return;
        }
        JsonObject payload = new JsonObject();
        payload.addProperty("code", clean);
        payload.addProperty("uuid", Minecraft.getInstance().getUser().getProfileId().toString());
        HttpRequest request = HttpRequest.newBuilder(URI.create(BASE_URL + "/api/redeem"))
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(payload.toString())).build();
        HTTP.sendAsync(request, HttpResponse.BodyHandlers.ofString()).whenComplete((response, error) -> {
            int result = -3;
            if (error == null && response != null) {
                if (response.statusCode() >= 200 && response.statusCode() < 300) {
                    try {
                        JsonObject body = JsonParser.parseString(response.body()).getAsJsonObject();
                        result = body.has("amount") ? body.get("amount").getAsInt() : -3;
                    } catch (RuntimeException ignored) { result = -3; }
                } else if (response.statusCode() == 409) result = -2;
                else if (response.statusCode() == 400) result = -1;
            }
            int finalResult = result;
            Minecraft.getInstance().execute(() -> callback.accept(finalResult));
        });
    }

    static void sendCompanionPresence(String pet,int dye){
        WebSocket ws=socket;if(ws==null||ws.isOutputClosed())return;
        JsonObject message=new JsonObject(),data=new JsonObject();
        message.addProperty("type","event");message.addProperty("event","companion_presence");
        data.addProperty("pet",pet);data.addProperty("dye",dye);message.add("data",data);
        sendFrame(ws,message.toString());
    }

    public static void publishState() {
        WebSocket ws = socket;
        if (ws == null || !host || ws.isOutputClosed()) return;
        JsonObject message = new JsonObject();
        message.addProperty("type", "state");
        message.add("state", PartyGamesGameState.relaySnapshot());
        sendFrame(ws,message.toString());
    }

    public static void sendVoteDisplayTally(JsonObject data){memoryEvent("vote_display_tally",data,true);}

    public static void sendImageVoteStart(List<PartyGamesImageTheme.Theme> options) {
        WebSocket ws = socket;
        if (ws == null || !host || ws.isOutputClosed()) return;
        JsonObject message = new JsonObject();
        message.addProperty("type", "event");
        message.addProperty("event", "image_vote_start");
        JsonObject data = new JsonObject();
        JsonArray themes = new JsonArray();
        options.forEach(theme -> themes.add(theme.name()));
        data.add("themes", themes);
        message.add("data", data);
        sendFrame(ws,message.toString());
    }

    public static void sendImageVote(PartyGamesImageTheme.Theme theme) {
        WebSocket ws = socket;
        if (ws == null || ws.isOutputClosed()) return;
        JsonObject message = new JsonObject();
        message.addProperty("type", "event");
        message.addProperty("event", "image_vote");
        JsonObject data = new JsonObject();
        data.addProperty("theme", theme.name());
        message.add("data", data);
        sendFrame(ws,message.toString());
    }

    public static void sendTutorialStart(PartyGamesGameState.Mode mode, PartyGamesImageTheme.Theme theme) {
        WebSocket ws = socket;
        if (ws == null || !host || ws.isOutputClosed()) return;
        JsonObject message = new JsonObject();
        message.addProperty("type", "event");
        message.addProperty("event", "tutorial_start");
        JsonObject data = new JsonObject();
        data.addProperty("mode", mode.name());
        data.addProperty("imageTheme", (theme == null ? PartyGamesGameState.imageTheme : theme).name());
        message.add("data", data);
        sendFrame(ws,message.toString());
    }

    public static void sendTutorialSkipVote() {
        WebSocket ws = socket;
        if (ws == null || ws.isOutputClosed()) return;
        JsonObject message = new JsonObject();
        message.addProperty("type", "event");
        message.addProperty("event", "tutorial_skip_vote");
        sendFrame(ws,message.toString());
    }

    public static void sendTutorialSkip() {
        WebSocket ws = socket;
        if (ws == null || !host || ws.isOutputClosed()) return;
        JsonObject message = new JsonObject();
        message.addProperty("type", "event");
        message.addProperty("event", "tutorial_skip");
        sendFrame(ws,message.toString());
    }

    public static void publishMinigameSnapshot(JsonObject snapshot) {
        if (PartyMinigameState.soloTest()) return;
        WebSocket ws = socket;
        if (ws == null || !host || ws.isOutputClosed()) return;
        JsonObject message = new JsonObject();
        message.addProperty("type", "event");
        message.addProperty("event", "minigame_snapshot");
        message.add("data", snapshot);
        sendFrame(ws,message.toString());
    }

    public static void sendMinigameMapVoteStart(PartyMinigameState.Game game, List<String> maps) {
        WebSocket ws = socket;
        if (ws == null || !host || ws.isOutputClosed()) return;
        JsonObject message = new JsonObject();
        message.addProperty("type", "event");
        message.addProperty("event", "minigame_map_vote_start");
        JsonObject data = new JsonObject();
        data.addProperty("game", game.name());
        JsonArray options = new JsonArray();
        maps.forEach(options::add);
        data.add("maps", options);
        JsonObject worldPads=PartyWorldVotePads.payload(game,maps);if(worldPads!=null)data.add("worldPads",worldPads);
        message.add("data", data);
        sendFrame(ws,message.toString());
    }

    public static void cancelMapVote(PartyMinigameState.Game game) {
        WebSocket ws = socket;
        if (ws == null || !host || ws.isOutputClosed()) return;
        JsonObject message = new JsonObject(), data = new JsonObject();
        message.addProperty("type","event");
        message.addProperty("event","minigame_map_vote_cancel");
        data.addProperty("game",game.name());
        message.add("data",data);
        sendFrame(ws,message.toString());
    }

    public static void sendMinigameMapVote(String map) {
        WebSocket ws = socket;
        if (ws == null || ws.isOutputClosed()) return;
        JsonObject message = new JsonObject();
        message.addProperty("type", "event");
        message.addProperty("event", "minigame_map_vote");
        JsonObject data = new JsonObject();
        data.addProperty("map", map);
        message.add("data", data);
        sendFrame(ws,message.toString());
    }

    public static void sendMinigameMapVoteResult(PartyMinigameState.Game game, String map, String mapJson) {
        WebSocket ws = socket;
        if (ws == null || !host || ws.isOutputClosed()) return;
        JsonObject message = new JsonObject();
        message.addProperty("type", "event");
        message.addProperty("event", "minigame_map_vote_result");
        JsonObject data = new JsonObject();
        data.addProperty("game", game.name());
        data.addProperty("map", map);
        data.addProperty("mapJson", mapJson == null ? "" : mapJson);
        message.add("data", data);
        sendFrame(ws,message.toString());
    }

    public static void sendMinigameAction(String action, String target) {
        sendMinigameAction(action, target, null);
    }

    public static void sendMinigameAction(String action, String target, String choice) {
        JsonObject data = new JsonObject();
        data.addProperty("action", action);
        if (target != null) data.addProperty("target", target);
        if (choice != null) data.addProperty("choice", choice);
        if (isHost()) {
            PartyMinigameState.receiveAction(playerId, data);
            return;
        }
        WebSocket ws = socket;
        if (ws == null || ws.isOutputClosed()) return;
        JsonObject message = new JsonObject();
        message.addProperty("type", "event");
        message.addProperty("event", "minigame_action");
        message.add("data", data);
        sendFrame(ws,message.toString());
    }

    public static void sendMinigameTaskAction(int taskIndex, double playerX, double playerY, double playerZ) {
        JsonObject data = new JsonObject();
        data.addProperty("action", "task");
        data.addProperty("taskIndex", taskIndex);
        data.addProperty("playerX", playerX);
        data.addProperty("playerY", playerY);
        data.addProperty("playerZ", playerZ);
        if (isHost()) {
            PartyMinigameState.receiveAction(playerId, data);
            return;
        }
        WebSocket ws = socket;
        if (ws == null || ws.isOutputClosed()) return;
        JsonObject message = new JsonObject();
        message.addProperty("type", "event");
        message.addProperty("event", "minigame_action");
        message.add("data", data);
        sendFrame(ws,message.toString());
    }

    public static void sendHostEndedGame() {
        WebSocket ws = socket;
        if (ws == null || !host || ws.isOutputClosed()) return;
        JsonObject message = new JsonObject();
        message.addProperty("type", "event");
        message.addProperty("event", "host_ended_game");
        sendFrame(ws,message.toString());
    }

    public static void sendBingoClaim() {
        WebSocket ws = socket;
        if (ws == null || ws.isOutputClosed()) return;
        JsonObject message = new JsonObject();
        message.addProperty("type", "event");
        message.addProperty("event", "bingo_claim");
        JsonObject data = new JsonObject();
        data.addProperty("stage", PartyGamesGameState.roundStage);
        data.addProperty("gameId", PartyGamesGameState.currentGameId());
        JsonArray cardTickets = new JsonArray();
        JsonArray markTickets = new JsonArray();
        for (int ticket = 0; ticket < PartyGamesGameState.ticketCount(); ticket++) {
            JsonArray cardRows = new JsonArray();
            JsonArray markRows = new JsonArray();
            for (int row = 0; row < PartyGamesGameState.rows(); row++) {
                JsonArray cardRow = new JsonArray();
                JsonArray markRow = new JsonArray();
                for (int col = 0; col < PartyGamesGameState.columns(); col++) {
                    cardRow.add(PartyGamesGameState.cards[ticket][row][col]);
                    markRow.add(PartyGamesGameState.markedCards[ticket][row][col]);
                }
                cardRows.add(cardRow);
                markRows.add(markRow);
            }
            cardTickets.add(cardRows);
            markTickets.add(markRows);
        }
        data.add("cards", cardTickets);
        data.add("marks", markTickets);
        message.add("data", data);
        sendFrame(ws,message.toString());
    }

    public static boolean sendGgMessage() {
        WebSocket ws = socket;
        if (ws == null || ws.isOutputClosed()) return false;
        JsonObject message = new JsonObject();
        message.addProperty("type", "event");
        message.addProperty("event", "gg_message");
        sendFrame(ws,message.toString());
        return true;
    }


    public static void sendDrawingEvent(String event,JsonObject data){memoryEvent(event,data,event.equals("drawing_view"));}
    public static void sendWordGameEvent(String event,JsonObject data){memoryEvent(event,data,event.equals("hangman_snapshot")||event.equals("hangman_display"));}
    public static void sendPartyBoardTable(JsonObject data){memoryEvent("party_board_table",data,false);}
    public static void sendPartyBoardClaim(JsonObject data){memoryEvent("party_board_claim",data,false);}
    public static void sendParadeEvent(JsonObject data){memoryEvent("parade_view",data,true);}
    public static void sendNightShowEvent(JsonObject data){memoryEvent("nightshow_view",data,true);}
    public static void sendBendieFirework(JsonObject data){memoryEvent("bendie_firework",data,false);}
    public static void sendStageShowEvent(JsonObject data){memoryEvent("stageshow_view",data,true);}
    public static void sendMemoryFourEvent(JsonObject data,boolean hostOnly){memoryEvent("memory_four_event",data,hostOnly);}
    public static void sendRhythmEvent(JsonObject data,boolean hostOnly){memoryEvent("rhythm_event",data,hostOnly);}
    public static void sendRideEvent(JsonObject data,boolean hostOnly){memoryEvent("ride_event",data,hostOnly);}
    public static void sendAlbumEvent(JsonObject data){memoryEvent("album_event",data,false);}
    public static void sendToyManiaEvent(JsonObject data,boolean hostOnly){memoryEvent("toy_mania_event",data,hostOnly);}
    public static void sendLavaEvent(JsonObject data,boolean hostOnly){memoryEvent("lava_event",data,hostOnly);}
    static void sendHungerLobby(String event,JsonObject data,boolean hostOnly){if(event.equals("hg_lobby_state")||event.equals("hg_lobby_action"))memoryEvent(event,data,hostOnly);}
    public static void sendFamilyCardEvent(String event,JsonObject data){memoryEvent(event,data,event.equals("family_cards_view"));}
    public static void sendBuildBattleEvent(String event,JsonObject data){if(event.equals("build_battle_action")||event.equals("build_battle_snapshot"))memoryEvent(event,data,event.equals("build_battle_snapshot"));}
    public static void sendBuildGuessEvent(String event,JsonObject data){memoryEvent(event,data,!event.equals("build_guess_action"));}
    public static void sendBingoCardTable(JsonObject data){memoryEvent("bingo_card_table",data,false);}
    public static void publishPublicProfile(JsonObject data){memoryEvent("party_profile",data,false);}
    public static void publishPartyGame(JsonObject data){memoryEvent("party_game",data,true);}
    public static void sendMemoryAction(JsonObject data){memoryEvent("memory_action",data,false);}
    public static void publishMemorySnapshot(JsonObject data){memoryEvent("memory_snapshot",data,true);}
    private static void memoryEvent(String event,JsonObject data,boolean hostOnly){WebSocket ws=socket;if(ws==null||ws.isOutputClosed()||hostOnly&&!host)return;var m=new JsonObject();m.addProperty("type","event");m.addProperty("event",event);m.add("data",data);sendFrame(ws,m.toString());}
    public static void sendQuickDuelAction(String action){
        String to=QuickDuelState.actionRecipient(action);if(to==null||to.isBlank()||to.equals(playerId()))return;
        var data=new JsonObject();data.addProperty("to",to);data.addProperty("action",action);memoryEvent("quick_duel_action",data,false);
    }
    public static void publishQuickDuelView(String view){
        String to=QuickDuelState.viewRecipient();if(to==null||to.isBlank()||to.equals(playerId()))return;
        var data=new JsonObject();data.addProperty("to",to);data.addProperty("view",view);memoryEvent("quick_duel_view",data,false);
    }
    public static void sendCheckersAction(String move) {
        WebSocket ws=socket;if(ws==null||ws.isOutputClosed())return;
        JsonObject message=new JsonObject();message.addProperty("type","event");message.addProperty("event","checkers_action");
        JsonObject data=new JsonObject();data.addProperty("move",move);message.add("data",data);sendFrame(ws,message.toString());
    }
    public static void publishCheckersSnapshot(String board) {
        WebSocket ws=socket;if(ws==null||ws.isOutputClosed())return;
        JsonObject message=new JsonObject();message.addProperty("type","event");message.addProperty("event","checkers_snapshot");
        JsonObject data=new JsonObject();data.addProperty("board",board);message.add("data",data);sendFrame(ws,message.toString());
    }

    public static void leave() {
        String leavingId = playerId;
        leaveSocketOnly();
        lobbyCode = ""; playerId = ""; host = false; players = List.of();verifiedDeveloperIds=java.util.Set.of(); status = "Not connected";
        if (leavingId != null && !leavingId.isBlank())
            Minecraft.getInstance().execute(() -> PartyMinigameState.handlePlayerDisconnect(leavingId));
    }
    private static void leaveSocketOnly() {
        WebSocket ws = socket; socket = null;verifiedDeveloperIds=java.util.Set.of();nextDeveloperVerify=0;
        if (ws != null && !ws.isOutputClosed()) ws.sendClose(WebSocket.NORMAL_CLOSURE, "Leaving party");
    }
    public static boolean isConnected() { WebSocket ws = socket; return ws != null && !ws.isOutputClosed(); }
    public static boolean hasPartyMembership() {
        String id = playerId;
        return isConnected() && !id.isBlank() && players.stream().anyMatch(p -> id.equals(p.id()));
    }
    public static boolean isHost() { return isConnected() && host; }
    public static String playerId() { return playerId; }
    public static String playerName(String id) {
        return players.stream().anyMatch(player -> player.id().equals(id)) ? "Player" : "Player";
    }
    public static String lobbyCode() { return lobbyCode; }
    public static String status() { return status; }
    public static boolean isVerifiedDeveloper(String actorId){
        return isConnected()&&verifiedDeveloperIds.contains(actorId)&&players.stream().anyMatch(p->p.id().equals(actorId)&&PartyDeveloperRoles.isDeveloperUuid(p.uuid()));
    }
    static void verifyDeveloperIdentity(){
        var ws=socket;
        if(ws==null||ws.isOutputClosed()||playerId.isBlank()||!PartyDeveloperRoles.localDeveloper()||isVerifiedDeveloper(playerId)||verifyingDeveloper||System.currentTimeMillis()<nextDeveloperVerify)return;
        verifyingDeveloper=true;nextDeveloperVerify=System.currentTimeMillis()+25_000;
        PartyRewardService.verifiedProof().whenComplete((proof,error)->{
            verifyingDeveloper=false;
            if(error==null&&proof!=null&&socket==ws&&!ws.isOutputClosed()){
                proof.addProperty("type","developer_verify");sendFrame(ws,proof.toString());
            }
        });
    }
    public static List<Player> players() { return players; }
}
