package uk.bendiebuildstudios.partygames;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.LinkedHashSet;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

/**
 * Host-authoritative rules for the non-Bingo party games.
 * The relay transports actions; this class validates every action against
 * the current round and publishes a complete, serialisable game snapshot.
 */
public final class PartyMinigameState {
    public enum Game { MURDER_MYSTERY, AMONG_US, HIDE_AND_SEEK, HOT_POTATO, HUNGER_GAMES, ROCK_PAPER_SCISSORS }
    public static final class PlayerState {
        public final String id, name;
        public String role = "PLAYER";
        public boolean alive = true, ready = true;
        public boolean deadBody, votedOut;
        public int blindTicks;
        public long shotTime,deathTime;
        int amongKillCooldown;
        public String amongKillerId="";
        public int amongKillerColour=-1,amongDeathVariant=-1;
        public double deadX, deadY, deadZ;
        public double botX, botY, botZ;
        public boolean botPositionSet;
        public int tasksDone, health = 20, shield, eliminations;
        public int hungerTeam=-1;
        public boolean hungerKnocked;
        public int hungerBleedTicks,hungerReviveTicks,hungerReviveLease;
        public String hungerDownedBy="",hungerReviveBy="";
        public String hungerEliminatedBy="";
        public String item = "NONE";
        public final String[] hotbar=new String[]{"EMPTY","EMPTY","EMPTY","EMPTY","EMPTY","EMPTY","EMPTY","EMPTY","EMPTY"};
        public final int[] hotbarCounts=new int[9];
        public int selectedSlot,damageFlashTicks,lastDamage,lastHealthDamage,lastShieldDamage,hitSerial;
        public int weaponCooldown,weaponCooldownTotal,consumeRemaining,consumeTotal,consumeSlot=-1,trainingResetTicks;
        public String consumingModel="";
        public double hitX,hitY,hitZ,knockbackX,knockbackZ;
        public final HungerPowerupTimers powerups=new HungerPowerupTimers();
        public void select(int slot){
            int next=Math.max(0,Math.min(8,slot));if(next!=selectedSlot)cancelConsumption();
            selectedSlot=next;item=hotbar[selectedSlot];
        }
        public void put(int slot,String id,int amount){hotbar[slot]=id;hotbarCounts[slot]=amount;if(slot==selectedSlot){cancelConsumption();select(slot);}}
        public void consume(){if(hotbarCounts[selectedSlot]>1)hotbarCounts[selectedSlot]--;else{hotbarCounts[selectedSlot]=0;hotbar[selectedSlot]="EMPTY";}select(selectedSlot);}
        public void cancelConsumption(){consumeRemaining=0;consumeTotal=0;consumeSlot=-1;consumingModel="";}
        public void cooldown(int ticks){weaponCooldown=Math.max(1,ticks);weaponCooldownTotal=weaponCooldown;}
        public String choice = "";
        public int score;
        public int woolColour;
        public final Set<Integer> completedTasks = new LinkedHashSet<>();
        private int fakeTaskIndex=-1,fakeTaskTicks;
        PlayerState(String id, String name) { this.id=id; this.name=name; }
    }

    private static final Random RANDOM = new Random();
    private static final Map<String, PlayerState> PLAYERS = new LinkedHashMap<>();
    private static final Map<String, String> POTATO_SELECTION = new LinkedHashMap<>();
    private static final Map<String, String> HUNGER_GAMES_SELECTION = new LinkedHashMap<>();
    private static final Set<String> skippedHungerMembers = new LinkedHashSet<>();
    private static String clearedLobby = "";
    private static boolean waitingForPads,forcedHungerCountdown;
    private static long padPreviewUntil;
    public static boolean previewHungerPads() { return !active && System.currentTimeMillis() < padPreviewUntil; }
    private static boolean skipHungerMember(PartyGamesRelayClient.Player member) {
        return !member.id().equals(localPlayerId()) && skippedHungerMembers.contains(member.id())
            && !HUNGER_GAMES_SELECTION.containsKey(member.uuid());
    }
    public static synchronized boolean waitingForHungerPlayers() {
        return active && game == Game.HUNGER_GAMES && hungerCountdownTicks > 0 &&
            waitingForPads;
    }
    private static final Map<Game,Set<String>> exclusions=new java.util.EnumMap<>(Game.class);
    private static String rosterLobby="";
    private static Set<String> skipped(Game mode){
        String key=PartyGamesRelayClient.lobbyCode();
        if(!java.util.Objects.equals(key,rosterLobby)){exclusions.clear();rosterLobby=key;}
        return exclusions.computeIfAbsent(mode,k->new LinkedHashSet<>());
    }
    static synchronized String roster(Game mode){
        var excluded=skipped(mode);
        return String.join(", ",PartyGamesRelayClient.players().stream().filter(p->!excluded.contains(p.id())).map(p->p.name()).toList());
    }
    static synchronized int select(Game mode,String name,boolean include,net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
        if(active||!PartyGamesRelayClient.isHost()){source.sendFeedback(net.minecraft.network.chat.Component.literal("Only the party host can edit players before a round."));return 0;}
        for(var member:PartyGamesRelayClient.players())if(member.name().equalsIgnoreCase(name)&&!member.host()){
            if(include)skipped(mode).remove(member.id());else skipped(mode).add(member.id());
            source.sendFeedback(net.minecraft.network.chat.Component.literal("Playing: "+roster(mode)));return 1;
        }
        source.sendFeedback(net.minecraft.network.chat.Component.literal("Choose another player in your party."));return 0;
    }
    private static boolean independentHungerRound,applyingIndependent;
    static boolean independentHungerRound(){return independentHungerRound;}
    static boolean netHost(){return independentHungerRound?HungerRelay.host():PartyGamesRelayClient.isHost();}
    static boolean netConnected(){return independentHungerRound?HungerRelay.connected():PartyGamesRelayClient.isConnected();}
    static String netLobbyCode(){return independentHungerRound?HungerRelay.room():PartyGamesRelayClient.lobbyCode();}
    static String netPlayerId(){return independentHungerRound?HungerRelay.id():PartyGamesRelayClient.playerId();}
    static List<PartyGamesRelayClient.Player> netPlayers(){return independentHungerRound?HungerRelay.players():PartyGamesRelayClient.players();}
    private static void publishNetSnapshot(JsonObject data){if(independentHungerRound)HungerRelay.snapshot(data);else PartyGamesRelayClient.publishMinigameSnapshot(data);}
    private static void sendNetAction(String action,String target){sendNetAction(action,target,null);}
    private static void sendNetAction(String action,String target,String choice){if(independentHungerRound)HungerRelay.action(action,target,choice);else PartyGamesRelayClient.sendMinigameAction(action,target,choice);}
    static synchronized void applyIndependentHungerSnapshot(JsonObject data){
        if(data==null||!HungerRelay.locked()||HungerRelay.host()||active&&game!=Game.HUNGER_GAMES||active&&soloTest)return;
        if(!data.has("game")||!"HUNGER_GAMES".equals(data.get("game").getAsString()))return;
        independentHungerRound=true;applyingIndependent=true;try{applySnapshot(data);}finally{applyingIndependent=false;}
    }
    static synchronized void independentHungerDisconnected(){
        if(!independentHungerRound)return;
        if(active&&game==Game.HUNGER_GAMES){active=false;pendingHungerWarp=false;clearCancelledHungerMatch();var player=Minecraft.getInstance().player;if(player!=null)player.sendSystemMessage(Component.literal("§eYou left the independent Hunger Games room."));}
        independentHungerRound=false;
    }
    private static long resultUntil;
    static boolean resultVisible(){return System.currentTimeMillis()<resultUntil;}
    private static String roundWarp="",roundRoom="";
    public static synchronized boolean mysteryRoomActive(){return active&&game==Game.MURDER_MYSTERY&&MurderRoomScope.visible();}
    private static void travel(){
        String safe=ArenaTravelPolicy.safe(roundWarp);
        // Legacy custom local commands are allowed only when explicitly saved locally;
        // never turn a remote snapshot into an arbitrary server command.
        String command=safe;
        if(command.isBlank()&&PartyMapEditor.validTravelCommand(roundWarp)&&(soloTest||netHost()||roundWarp.equals(PartyMapEditor.activeWarpCommand())))command=roundWarp;
        if(command.isBlank()){
            if(game!=Game.ROCK_PAPER_SCISSORS&&!activeMapName.isBlank()&&!meetingActive)
                travelNotice("§eNo warp saved for "+activeMapName+". Use the map's warp setup command.");
            return;
        }
        requestArenaTravel(command);
    }
    private static void travelNotice(String message){var p=Minecraft.getInstance().player;if(p!=null)p.sendSystemMessage(Component.literal(message));}
    private static void requestArenaTravel(String command){
        var mc=Minecraft.getInstance();
        if(mc.player==null||mc.getConnection()==null||mc.getCurrentServer()==null){travelNotice("§eSaved warp /"+command+" requires the Minecraft server. Staying here in singleplayer.");return;}
        if(command.startsWith("/"))command=command.substring(1);
        if(game==Game.MURDER_MYSTERY)MurderRoomScope.observe(command);
        sendServerCommand(command);travelNotice("§bWarp requested: /"+command);
    }
    private static Game game;
    private static boolean active;
    private static String status = "Choose a minigame";
    private static int round = 0, timer = 0, tasksRequired = 3;
    private static int leftArenaRound=-1;
    private static String leftArenaSession="";
    private static int leftHungerRound = -1;
    private static String leftHungerLobby = "";
    private static int hungerCountdownTicks,hungerGoTicks;
    private static int amongUsCountdownTicks,amongUsGoTicks;
    private static boolean hungerTraining;
    private static boolean hungerDuos;
    private static String trainingShooter="";
    private static net.minecraft.client.multiplayer.ClientLevel trainingLevel;
    private static final String TRAINING_TARGET="practice-bot-mannequin";
    private static String potatoHolder = "";
    private static String potatoPreviousHolder = "";
    private static int potatoInputCooldown;
    private static String pendingPotatoSwing="";
    private static int pendingPotatoSwingTicks;
    private static float previousHealth = -1.0F;
    private static int potatoTicks;
    private static String winner = "";
    private static String rpsPlayerA = "", rpsPlayerB = "";
    private static int rpsRound = 1;
    private static boolean meetingActive;
    private static boolean meetingResolved;
    private static String meetingReporter="", meetingEjected="", meetingResult="";
    private static int meetingFlashTicks;
    private static int meetingTicks;
    private static final int MEETING_TRAVEL_SLOT=AmongRoundRules.TRAVEL_SLOT,MEETING_ACCEPT_DELAY=AmongRoundRules.ACCEPT_TICK,MEETING_VOTE_TICKS=600;
    private static List<String> meetingTravelGuests=List.of();
    private static int meetingTravelAge;
    private static String meetingTravelCaller="";
    private static boolean soloTest;
    private static String soloPlayerId = "";
    private static String soloPreferredRole = "CREWMATE";
    private static int soloPreferredColour;
    private static String activeMapName = "";
    private static PartyMapEditor.Point mapMeetingButton;
    private static PartyMapEditor.Point mapLightsSwitch;
    private static final List<String> mapTaskRooms = new ArrayList<>();
    private static final List<PartyMapEditor.TaskModel> mapTaskModels = new ArrayList<>();
    private static int worldActionCooldown;
    private static String botAwaitingPlacement = "";
    private static boolean lightsSabotaged,localBlackoutTest;
    private static int sabotageTicks,lightsMask=AmongLightsCircuit.ALL_ON,lightsCycle;
    private static final Map<String,String> votes = new LinkedHashMap<>();
    private static final Map<net.minecraft.world.entity.player.Player,Boolean> originalInvisibility = new LinkedHashMap<>();
    private static final Map<UUID,Boolean> originalPotatoGlow = new LinkedHashMap<>();
    private static Object potatoGlowLevel;
    private static final List<String> log = new ArrayList<>();
    private static final List<PartyMapEditor.Point> mapTasks = new ArrayList<>();
    private static final List<PartyMapEditor.Point> mapArea = new ArrayList<>();
    private static int taskWorldCooldown;
    private static final Map<String,Integer> outOfBoundsTicks = new LinkedHashMap<>();
    private static final Set<Integer> randomRareChests = new LinkedHashSet<>();
    private static final Set<Integer> lootedHungerChests = new LinkedHashSet<>();
    private static int taskTrailCooldown;
    private static boolean pendingHungerWarp;
    private static int winnerCelebrationTicks, localSelectedSlot=-1;
    private static int hungerInputCooldown;
    private static String hungerArenaSnapshot="";
    public record Projectile(String owner,String model,net.minecraft.world.phys.Vec3 pos,net.minecraft.world.phys.Vec3 velocity,int age,double traveled) {}
    private static final List<Projectile> projectiles=new ArrayList<>();
    public static synchronized List<Projectile> hungerProjectiles(){return List.copyOf(projectiles);}
    private static final List<double[]> explosions=new ArrayList<>();
    private static int grenadeEventId, lastGrenadeEventId;
    private static double grenadeX,grenadeY,grenadeZ;
    private static int hammerEventId,lastHammerEventId; private static double hammerX,hammerY,hammerZ;

    private PartyMinigameState() {}

    public static synchronized boolean active() { return active; }
    public static synchronized Game game() { return game; }
    public static synchronized String status() { return status; }
    public static synchronized int timer() { return timer; }
    public static synchronized int amongUsCountdownSeconds(){return (amongUsCountdownTicks+19)/20;}
    public static synchronized boolean amongUsGo(){return amongUsGoTicks>0;}
    public static synchronized boolean hungerSpectating(){var me=PLAYERS.get(localPlayerId());return active&&game==Game.HUNGER_GAMES&&!hungerTraining&&me!=null&&HungerSpectatorPolicy.eliminated(me.alive,me.hungerKnocked);}
    static synchronized boolean hungerGhostVisible(PlayerState member){return member!=null&&HungerSpectatorPolicy.showGhost(hungerSpectating(),member.alive,member.hungerKnocked,member.id.equals(localPlayerId()),member.id.startsWith("practice-bot"));}
    public static synchronized boolean hungerMiniActive(){return hungerMiniTicks()>0;}
    public static synchronized int hungerMiniTicks(){var me=PLAYERS.get(localPlayerId());return active&&game==Game.HUNGER_GAMES&&me!=null&&me.alive?me.powerups.miniTicks():0;}
    public static synchronized boolean hungerJetpackFlying(){var me=PLAYERS.get(localPlayerId());return active&&game==Game.HUNGER_GAMES&&me!=null&&me.alive&&!me.hungerKnocked&&me.powerups.jetpackTicks()>0&&HungerPowerups.permittedFlight();}
    public static synchronized boolean hungerTraining(){return hungerTraining&&active&&game==Game.HUNGER_GAMES;}
    static synchronized boolean hungerDuos(){return hungerDuos&&!hungerTraining;}
    static synchronized boolean hungerHudActive(){return active&&game==Game.HUNGER_GAMES&&hungerCountdownTicks==0&&PLAYERS.containsKey(localPlayerId());}
    static synchronized boolean hungerInventoryControls(){return active&&game==Game.HUNGER_GAMES&&PLAYERS.containsKey(localPlayerId());}
    public static synchronized int clearHungerInventory(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
        var me=PLAYERS.get(localPlayerId());
        if(!hungerHudActive()||me==null||!me.alive){source.sendFeedback(Component.literal("§cStart a Hunger Games round or training first."));return 0;}
        requestAction("clear_inventory",Integer.toString(round));
        source.sendFeedback(Component.literal("§aClearing your virtual Hunger Games inventory."));return 1;
    }
    static synchronized void swapHungerInventory(int from,int to){
        if(hungerHudActive()&&from>=0&&from<9&&to>=0&&to<9&&from!=to)
            requestAction("swap_inventory",round+":"+from+":"+to);
    }
    static synchronized void dropHungerInventory(){
        var c=Minecraft.getInstance();if(c.player==null||!hungerHudActive())return;
        int slot=c.player.getInventory().getSelectedSlot();if(slot>=0&&slot<9)requestAction("drop_inventory",round+":"+slot);
    }
    static synchronized boolean hungerLobbyActive(){return active&&game==Game.HUNGER_GAMES&&!hungerTraining&&hungerCountdownTicks>0;}
    static synchronized boolean manageHungerLobby(){return !active||hungerLobbyActive()&&waitingForPads&&(soloTest||netHost());}
    static synchronized boolean setHungerDuos(boolean duos){
        if(!manageHungerLobby()||hungerLobbyActive()&&HungerPublicLobby.lockedMatch())return false;
        hungerDuos=duos;
        if(hungerLobbyActive()){assignHungerTeams();if(!soloTest)publishNetSnapshot(snapshot());}
        return true;
    }
    private static void assignHungerTeams(){
        if(HungerPublicLobby.lockedMatch()){
            int i=0;var teams=new LinkedHashMap<String,Integer>();for(var p:PLAYERS.values()){String mate=HungerPublicLobby.matchPartner(p.id);String key=mate==null?p.id:p.id.compareTo(mate)<0?p.id:mate;if(!teams.containsKey(key))teams.put(key,i++);p.hungerTeam=hungerDuos?teams.get(key):-1;}
        }else{int i=0;var order=new ArrayList<>(PLAYERS.values());if(hungerDuos&&soloTest){var local=PLAYERS.get(localPlayerId());order.remove(local);Collections.shuffle(order,RANDOM);if(local!=null)order.addFirst(local);}for(var p:order)p.hungerTeam=hungerDuos?i++/2:-1;}
    }
    private static boolean hungerAllies(PlayerState a,PlayerState b){return hungerDuos&&!hungerTraining&&a!=null&&b!=null&&a!=b&&a.hungerTeam>=0&&a.hungerTeam==b.hungerTeam;}
    static synchronized List<PlayerState> hungerLocalTeam(){
        var me=PLAYERS.get(localPlayerId());if(me==null)return List.of();
        var team=new ArrayList<PlayerState>();team.add(me);
        for(var p:PLAYERS.values())if(hungerAllies(me,p))team.add(p);
        return List.copyOf(team);
    }
    static synchronized List<PartyServerLobby.Member> hungerLobbyMembers(){
        var result=new ArrayList<PartyServerLobby.Member>();var relay=netPlayers();
        for(var p:PLAYERS.values()){
            var found=relay.stream().filter(r->r.id().equals(p.id)).findFirst().orElse(null);
            String raw=found!=null?found.uuid():p.id.startsWith("server:")?p.id.substring(7):p.id.startsWith("solo:")?p.id.substring(5):"";
            UUID uuid=null;try{uuid=UUID.fromString(raw);}catch(RuntimeException ignored){}
            result.add(new PartyServerLobby.Member(p.name,uuid,found!=null&&found.host(),p.id.equals(localPlayerId())));
        }
        return List.copyOf(result);
    }
    public static synchronized PartyMapEditor.TaskModel mapTaskModel(int index){return index>=0&&index<mapTaskModels.size()?mapTaskModels.get(index):PartyMapEditor.TaskModel.NONE;}
    public static synchronized int hungerCountdownSeconds() { return (hungerCountdownTicks + 19) / 20; }
    static synchronized boolean hungerChestsVisible(){return active&&game==Game.HUNGER_GAMES&&!hungerTraining&&!waitingForPads;}
    static synchronized boolean hungerGo(){return active&&game==Game.HUNGER_GAMES&&hungerGoTicks>0;}
    static synchronized String hungerCountdownLabel(){if(!active||game!=Game.HUNGER_GAMES||waitingForPads||hungerTraining)return "";int seconds=hungerCountdownSeconds();return seconds>0?Integer.toString(seconds):hungerGo()?"GO":"";}
    public static synchronized String winner() { return winner; }
    public static synchronized boolean isHungerChestLooted(int index){return game==Game.HUNGER_GAMES&&active&&lootedHungerChests.contains(index);}
    public static synchronized boolean randomRareChest(int index){return game==Game.HUNGER_GAMES&&active&&randomRareChests.contains(index);}
    private static void highlightStartingPads() {
        var world = Minecraft.getInstance().level;
        if (world == null || world.getGameTime() % 5 != 0) return;
        for (BlockPos pad : HungerGamesMapManager.activeArena().spawns()) {
            for (int i = 0; i < 8; i++) {
                double angle = i * Math.PI / 4;
                world.addParticle(ParticleTypes.END_ROD,
                    pad.getX() + .5 + .48 * Math.cos(angle), pad.getY() + .12,
                    pad.getZ() + .5 + .48 * Math.sin(angle), 0, .012, 0);
            }
        }
    }

    private static void syncWaitingHungerParty() {
        var members = netPlayers();
        if (members.stream().noneMatch(p -> p.id().equals(localPlayerId()))) return;
        Set<String> ids = new LinkedHashSet<>();
        boolean changed = false;
        for (var member : members) {
            if (!HungerPublicLobby.matchMember(member.id())||(!HungerPublicLobby.lockedMatch()&&skipHungerMember(member))) continue;
            ids.add(member.id());
            if (PLAYERS.containsKey(member.id())) continue;
            PLAYERS.remove("server:" + member.uuid());
            PlayerState joined = new PlayerState(member.id(), serverName(member));
            joined.item = "EMPTY";
            PLAYERS.put(member.id(), joined);
            changed = true;
        }
        boolean departed = PLAYERS.keySet().removeIf(id -> !id.startsWith("server:") && !ids.contains(id));
        if (changed || departed) {assignHungerTeams();publishNetSnapshot(snapshot());}
    }

    public static synchronized void refreshWaitingPads() {
        if (!active) {
            padPreviewUntil = System.currentTimeMillis() + 30000;
            return;
        }
        if (!active || game != Game.HUNGER_GAMES || hungerCountdownTicks <= 0
                || (!soloTest && !netHost())
                || !HungerGamesMapManager.activeName().equals(activeMapName)) return;
        HungerGamesMapManager.beginMatch();
        hungerArenaSnapshot = HungerGamesMapManager.exportArenaJson(activeMapName);
        var pads = HungerGamesMapManager.activeArena().spawns();
        if (!pads.isEmpty()) for (var bot : PLAYERS.values()) {
            if (!bot.id.startsWith("practice-bot") || bot.botPositionSet) continue;
            BlockPos pad = pads.get(Math.min(1, pads.size()-1));
            bot.botX = pad.getX()+1.5;
            bot.botY = pad.getY();
            bot.botZ = pad.getZ()+.5;
            bot.botPositionSet = true;
        }
        if (!soloTest) publishNetSnapshot(snapshot());
    }

    public static synchronized int forceHungerStart(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
        if(!PartyGamesClient.authorizedDeveloper()||!hungerLobbyActive()||(!soloTest&&!netHost())){
            source.sendFeedback(Component.literal("§cForce-start needs an active HG lobby. Use /leavegame if another game is active, then /hg to open an arena."));return 0;
        }
        if(PLAYERS.size()<2||(hungerDuos&&PLAYERS.values().stream().map(p->p.hungerTeam).distinct().count()<2)){
            source.sendFeedback(Component.literal("§cAdd another opponent: aim at the floor and use /hg addbot [name]. Duos need an opposing team."));return 0;
        }
        forcedHungerCountdown=true;
        if(waitingForPads){waitingForPads=false;hungerCountdownTicks=200;status="THE GAMES BEGIN IN 10...";playHungerCountdownDing(10);}
        source.sendFeedback(Component.literal("§aPodium check bypassed for this countdown. The round will start normally."));
        if(!soloTest)publishNetSnapshot(snapshot());
        return 1;
    }
    private static boolean allOnHungerPodiums(){
        if (HungerGamesMapManager.activeArena().spawns().isEmpty()) return false;
        if (PLAYERS.size() < 2) return false;
        if(hungerDuos&&PLAYERS.values().stream().map(p->p.hungerTeam).distinct().count()<2)return false;
        var client=Minecraft.getInstance(); if(client.level==null)return false;
        List<BlockPos> occupied=new ArrayList<>();
        List<BlockPos> spawns=HungerGamesMapManager.activeArena().spawns();
        for(PlayerState p:PLAYERS.values()){
            if(p.id.startsWith("practice-bot"))continue;
            var entity=matchEntity(p);
            if(entity==null)return false;
            var pos=entity.blockPosition();
            occupied.add(pos);
        }
        return HungerRules.allOnDistinctPads(occupied,spawns);
    }
    public static synchronized boolean showingHungerWinner(){
        return !active && game==Game.HUNGER_GAMES && winnerCelebrationTicks>0
            && PLAYERS.values().stream().anyMatch(p -> winner.startsWith(p.name+" WINS"));
    }
    public static synchronized String winnerDetails(){
        PlayerState champ=PLAYERS.values().stream().filter(p->!p.name.isBlank()&&winner.startsWith(p.name+" WINS")).findFirst().orElse(null);
        if(champ==null)return winner;
        if(hungerDuos){int kills=champ.eliminations;String names=champ.name;for(var p:PLAYERS.values())if(hungerAllies(champ,p)){names+=" & "+p.name;kills+=p.eliminations;}return names+"  •  TEAM KILLS: "+kills;}
        return champ.name+"  •  KILLS: "+champ.eliminations;
    }
    public static synchronized boolean meetingActive() { return meetingActive && active && game==Game.AMONG_US; }
    public static synchronized boolean meetingResolved() { return meetingResolved; }
    public static synchronized String meetingReporter() { return meetingReporter; }
    public static synchronized String meetingResult() { return meetingResult; }
    public static synchronized boolean hasVoted(String id) { return votes.containsKey(id); }
    public static synchronized int meetingVotesFor(String id) { return (int)votes.values().stream().filter(id::equals).count(); }
    public static synchronized int meetingVoteCount() { return votes.size(); }
    static String ejected(){return meetingEjected;}
    static float ejectionProgress(){return Math.max(0,Math.min(1,1-meetingTicks/100f));}
    static synchronized boolean ejectionPresentation(){return active&&game==Game.AMONG_US&&meetingActive&&meetingResolved&&!meetingEjected.isBlank();}
    static synchronized boolean amongEliminationPresentation(){
        if(game!=Game.AMONG_US||meetingActive)return false;
        var me=PLAYERS.get(localPlayerId());if(me==null)return false;
        long now=System.currentTimeMillis();
        for(PlayerState p:PLAYERS.values()){
            long age=now-p.deathTime;
            if(AmongDeathSequence.visible(p.id,p.amongKillerId,me.id,p.deadBody,age))return true;
        }
        return false;
    }
    public static synchronized int meetingSeconds() { return Math.max(0,(meetingTicks+19)/20); }
    static synchronized boolean meetingTravelPending(){return meetingActive&&!meetingResolved&&meetingTicks>MEETING_VOTE_TICKS;}
    static synchronized boolean amongGhost(){var me=PLAYERS.get(localPlayerId());return active&&game==Game.AMONG_US&&me!=null&&!me.alive;}
    static synchronized boolean canDoAmongTasks(){var me=PLAYERS.get(localPlayerId());return active&&game==Game.AMONG_US&&!meetingActive&&me!=null&&"CREWMATE".equals(me.role);}
    private static void startLightsCircuit(){
        lightsCycle=lightsCycle==Integer.MAX_VALUE?1:lightsCycle+1;
        lightsMask=AmongLightsCircuit.randomBrokenMask(RANDOM);
    }
    static synchronized void prepareLightsTest(){startLightsCircuit();}
    static synchronized boolean testBlackout(){
        if(!active||game!=Game.AMONG_US||meetingActive||mapLightsSwitch==null||(!soloTest&&!netHost()))return false;
        startLightsCircuit();
        lightsSabotaged=true;localBlackoutTest=true;sabotageTicks=0;
        if(!soloTest)publishNetSnapshot(snapshot());
        return true;
    }
    private static boolean lightsDisrupted(){
        return active&&game==Game.AMONG_US&&!meetingActive&&(lightsSabotaged||
            PLAYERS.values().stream().anyMatch(p->p.alive&&p.blindTicks>0));
    }
    /** Only crew receive sabotage blindness; impostors can still interact with the shared panel.
        The explicit developer test blinds its local tester regardless of role. */
    public static synchronized boolean localLightsBlindness(){
        if(!active)return PartyMapEditor.lightsTest();
        if(game!=Game.AMONG_US||meetingActive||amongUsCountdownTicks>0)return false;
        var me=PLAYERS.get(localPlayerId());
        return me!=null&&me.alive&&(me.blindTicks>0||lightsSabotaged&&("CREWMATE".equals(me.role)||localBlackoutTest));
    }
    static synchronized PartyMapEditor.Point darkPanel(){
        if(!active)return PartyMapEditor.lightsTest()?PartyMapEditor.activeLightsSwitch():null;
        var p=PLAYERS.get(localPlayerId());
        return lightsDisrupted()&&p!=null&&p.alive?mapLightsSwitch:null;
    }
    static synchronized int lightsPanelMask(){return lightsMask;}
    static synchronized int lightsPanelCycle(){return lightsCycle;}
    static synchronized boolean canUseLightsPanel(int panelRound,int cycle){
        if(panelRound!=round||cycle!=lightsCycle)return false;
        if(!active)return PartyMapEditor.lightsTest()&&near(PartyMapEditor.activeLightsSwitch(),null);
        var me=PLAYERS.get(localPlayerId());
        return me!=null&&me.alive&&amongUsCountdownTicks==0&&lightsDisrupted()&&near(mapLightsSwitch,me);
    }
    static synchronized void openLightsPanel(){
        var c=Minecraft.getInstance();if(c.player==null)return;
        if(!canUseLightsPanel(round,lightsCycle)){
            c.player.sendSystemMessage(Component.literal("§eMove close to the lights panel while the lights are out."));
            return;
        }
        c.gui.setScreen(new PartyLightsPanelScreen(round,lightsCycle));
    }
    static synchronized void toggleLightsSwitch(int panelRound,int cycle,int index){
        if(!canUseLightsPanel(panelRound,cycle)||index<0||index>=AmongLightsCircuit.SWITCH_COUNT)return;
        if(!active){
            lightsMask=AmongLightsCircuit.toggle(lightsMask,index);
            if(AmongLightsCircuit.repaired(lightsMask))PartyMapEditor.clearLightsTest();
        }else requestAction("lights_toggle",AmongLightsCircuit.target(panelRound,cycle,index));
    }
    static boolean near(PartyMapEditor.Point point,PlayerState actor){
        var entity=actor==null?Minecraft.getInstance().player:matchEntity(actor);
        return point!=null&&entity!=null&&entity.distanceToSqr(point.x()+.5,point.y()+.5,point.z()+.5)<=16;
    }
    static boolean bodyNearby(PlayerState actor){
        var entity=actor==null?null:matchEntity(actor);
        if(entity==null)return false;
        for(var other:PLAYERS.values())if(other.deadBody&&entity.distanceToSqr(other.deadX,other.deadY,other.deadZ)<=12.25)return true;
        return false;
    }
    static String contextAction(){
        var me=PLAYERS.get(localPlayerId());
        if(!active)return near(darkPanel(),null)?"REPAIR LIGHTS":"";
        if(game!=Game.AMONG_US||meetingActive||me==null||!me.alive)return "";
        if(near(darkPanel(),me))return "REPAIR LIGHTS";
        if(bodyNearby(me))return "REPORT BODY";
        return near(mapMeetingButton,me)?"CALL MEETING":"";
    }
    public static synchronized boolean lightsSabotaged() { return lightsSabotaged; }
    public static synchronized PartyMapEditor.Point meetingButtonPosition() { return mapMeetingButton; }
    public static synchronized PartyMapEditor.Point lightsPanelPosition() { return mapLightsSwitch; }
    public static synchronized List<PlayerState> players() { return List.copyOf(PLAYERS.values()); }
    public static synchronized PlayerState player(String id) { return PLAYERS.get(id); }
    public static synchronized int addPotatoPlayer(String name, net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        if (name == null || name.isBlank()) return 0;
        var connection = Minecraft.getInstance().getConnection();
        if (connection == null) { source.sendFeedback(Component.literal("§cJoin a server before adding Potato Tag players.")); return 0; }
        var match = connection.getOnlinePlayers().stream()
            .filter(info -> info.getProfile().name().equalsIgnoreCase(name.trim())).findFirst().orElse(null);
        if (match == null) { source.sendFeedback(Component.literal("§cPlayer is not on the server tab list: " + name)); return 0; }
        String uuid = match.getProfile().id().toString();
        POTATO_SELECTION.put(uuid, match.getProfile().name());
        if (active && game == Game.HOT_POTATO && (soloTest || netHost())) {
            PartyGamesRelayClient.Player partyMember = netPlayers().stream()
                .filter(player -> player.uuid().equals(uuid)).findFirst().orElse(null);
            String playerId = partyMember == null ? "server:" + uuid : partyMember.id();
            PLAYERS.putIfAbsent(playerId, new PlayerState(playerId, match.getProfile().name()));
            if (netHost() && !soloTest)
                publishNetSnapshot(snapshot());
        }
        source.sendFeedback(Component.literal("§aAdded " + match.getProfile().name() + " to the Potato Tag player list."));
        return 1;
    }
    public static synchronized int removePotatoPlayer(String name, net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        String key = POTATO_SELECTION.entrySet().stream()
            .filter(e -> e.getValue().equalsIgnoreCase(name == null ? "" : name.trim()))
            .map(Map.Entry::getKey).findFirst().orElse("");
        if (key.isEmpty()) { source.sendFeedback(Component.literal("§cThat player is not in the Potato Tag list.")); return 0; }
        String removed = POTATO_SELECTION.remove(key);
        if(active&&game==Game.HOT_POTATO&&(soloTest||netHost())){
            String id=playerIdForName(removed);
            if(!id.isBlank())handlePlayerDisconnect(id);
            if(!soloTest)publishNetSnapshot(snapshot());
        }
        source.sendFeedback(Component.literal("§eRemoved " + removed + " from the Potato Tag player list."));
        return 1;
    }
    public static synchronized int clearPotatoPlayers(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        POTATO_SELECTION.clear();
        source.sendFeedback(Component.literal("§ePotato Tag manual player list cleared. Party members will still be included."));
        return 1;
    }
    public static synchronized int listPotatoPlayers(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        String names = String.join(", ", POTATO_SELECTION.values());
        source.sendFeedback(Component.literal("§6Potato Tag extra players: " + (names.isEmpty() ? "none" : names)));
        return 1;
    } 
    /** Explicit Hunger Games/Battle Royale roster; tab-list names are suggestions, not auto-added. */
    public static synchronized int addHungerGamesPlayer(String name, net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        return addHungerRoster(name,source::sendFeedback);
    }
    static synchronized boolean addHungerFromLobby(String name){
        if(!manageHungerLobby())return false;
        var player=Minecraft.getInstance().player;
        return player!=null&&addHungerRoster(name,player::sendSystemMessage)>0;
    }
    private static int addHungerRoster(String name,java.util.function.Consumer<Component> feedback){
        if (name == null || name.isBlank()) return 0;
        if(HungerPublicLobby.lockedMatch()&&hungerLobbyActive()){feedback.accept(Component.literal("§cThis public round has been locked. Players must join the next lobby."));return 0;}
        var connection = Minecraft.getInstance().getConnection();
        if (connection == null) { feedback.accept(Component.literal("§cJoin a server before adding Hunger Games players.")); return 0; }
        var match = connection.getOnlinePlayers().stream()
            .filter(info -> info.getProfile().name().equalsIgnoreCase(name.trim())).findFirst().orElse(null);
        if (match == null) { feedback.accept(Component.literal("§cPlayer is not on the server tab list: " + name)); return 0; }
        String uuid = match.getProfile().id().toString();
        if (Minecraft.getInstance().player != null && Minecraft.getInstance().player.getUUID().toString().equals(uuid)) {
            feedback.accept(Component.literal("§eYou are already included in your own match."));
            return 0;
        }
        HUNGER_GAMES_SELECTION.put(uuid, match.getProfile().name());
        if (active && game == Game.HUNGER_GAMES && (soloTest || netHost())) {
            PartyGamesRelayClient.Player partyMember = netPlayers().stream()
                .filter(player -> player.uuid().equals(uuid)).findFirst().orElse(null);
            String playerId = partyMember == null ? "server:" + uuid : partyMember.id();
            PLAYERS.putIfAbsent(playerId, new PlayerState(playerId, match.getProfile().name()));
            if(hungerCountdownTicks>0)assignHungerTeams();
            else if(hungerDuos&&PLAYERS.get(playerId).hungerTeam<0)PLAYERS.get(playerId).hungerTeam=PLAYERS.values().stream().mapToInt(p->p.hungerTeam).max().orElse(-1)+1;
            if (netHost() && !soloTest) publishNetSnapshot(snapshot());
        }
        feedback.accept(Component.literal("§aAdded " + match.getProfile().name() + " to the Hunger Games / BR roster."));
        return 1;
    }

    public static synchronized int removeHungerGamesPlayer(String name, net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        String target = name == null ? "" : name.trim();
        boolean live = active && game == Game.HUNGER_GAMES;
        if (live && !soloTest && !netHost()) {
            source.sendFeedback(Component.literal("§eOnly the host can remove players."));
            return 0;
        }
        String id = live ? playerIdForName(target) : "";
        if (!id.isEmpty() && id.equals(localPlayerId())) {
            source.sendFeedback(Component.literal("§eUse /hg clear to end your match."));
            return 0;
        }
        String key = HUNGER_GAMES_SELECTION.entrySet().stream()
            .filter(e -> e.getValue().equalsIgnoreCase(target)).map(Map.Entry::getKey).findFirst().orElse("");
        if (key.isEmpty() && id.isEmpty()) {
            source.sendFeedback(Component.literal("§cThat player is not in the Hunger Games roster."));
            return 0;
        }
        String removed = key.isEmpty() ? target : HUNGER_GAMES_SELECTION.remove(key);
        if (!id.isEmpty() && PLAYERS.remove(id) != null) {
            if (!soloTest) {
                clearedLobby = netLobbyCode();
                skippedHungerMembers.add(id);
            }
            if (hungerCountdownTicks == 0) checkWin();else assignHungerTeams();
            if (active && !soloTest) publishNetSnapshot(snapshot());
        }
        source.sendFeedback(Component.literal("§eRemoved " + removed + " from the Hunger Games / BR roster."));
        return 1;
    }

    public static synchronized int clearHungerGamesPlayers(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        excludeClearedHungerRoster();
        if (!active || game == Game.HUNGER_GAMES) PartyGamesGameState.hideBingoHeadsForHunger = true;
        if (hungerTraining) stopTraining();
        if (game == Game.HUNGER_GAMES && active && !hungerTraining) {
            if (!soloTest && !netHost()) {
                leaveGame();
                source.sendFeedback(Component.literal("§eLeft Hunger Games and cleared your local roster. The host's match continues."));
                return 1;
            }
            endByHost();
        } else if (game == Game.HUNGER_GAMES && !active) {
            clearCancelledHungerMatch();
        }
        HUNGER_GAMES_SELECTION.clear();
        source.sendFeedback(Component.literal("§eHunger Games roster cleared. Your party is unchanged."));
        return 1;
    }

    public static synchronized int listHungerGamesPlayers(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        String names = String.join(", ", HUNGER_GAMES_SELECTION.values());
        source.sendFeedback(Component.literal("§6Hunger Games / BR selected players: " + (names.isEmpty() ? "none" : names)));
        return 1;
    }

    public static synchronized int hungerStatus(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        boolean live = active && game == Game.HUNGER_GAMES;
        if (!active) padPreviewUntil = System.currentTimeMillis() + 30000;
        var arena = active ? HungerGamesMapManager.activeArena() : HungerGamesMapManager.previewArena();
        source.sendFeedback(Component.literal("§aHG +" + PartyGamesClient.VARIANT + " • " + arena.name()
            + " • " + arena.spawns().size() + " pads • " + (live ? PLAYERS.size() : 0) + " players"));
        source.sendFeedback(Component.literal(live ? status : active ? "Hunger Games inactive" : "Starting pad preview • 30 seconds"));
        String names = live ? String.join(", ", PLAYERS.values().stream().map(p -> p.name).toList())
            : String.join(", ", HUNGER_GAMES_SELECTION.values());
        source.sendFeedback(Component.literal("§6Hunger Games / BR selected players: " + (names.isEmpty() ? "none" : names)));
        return 1;
    }

    public static synchronized String playerIdForName(String name) {
        if (name == null) return "";
        return PLAYERS.values().stream().filter(p -> p.name.equalsIgnoreCase(name.trim()))
            .map(p -> p.id).findFirst().orElse("");
    }
    public static synchronized net.minecraft.world.entity.player.Player potatoCarrierEntity(){
        PlayerState holder=PLAYERS.get(potatoHolder);
        return active&&game==Game.HOT_POTATO&&holder!=null&&holder.alive?matchEntity(holder):null;
    }
    public static synchronized boolean carriesPotato(net.minecraft.world.entity.player.Player player){
        return player!=null&&potatoCarrierEntity()==player;
    }
    public static synchronized net.minecraft.world.item.ItemStack hotPotatoHeldStack(){
        return active&&game==Game.HOT_POTATO&&localPlayerId().equals(potatoHolder)
            ?TntTagCosmetics.equipped():null;
    }
    public static synchronized String potatoHolder() { return potatoHolder; }
    public static synchronized int potatoSeconds() { return Math.max(0, (potatoTicks + 19) / 20); }
    public static synchronized float potatoProgress() { return Math.max(0.0F, Math.min(1.0F, potatoTicks / 400.0F)); }
    public static synchronized List<String> log() { return List.copyOf(log); }
    public static synchronized List<PartyMapEditor.Point> mapTasks() { return List.copyOf(mapTasks); }
    public static synchronized List<PartyMapEditor.Point> mapArea() { return List.copyOf(mapArea); }
    static synchronized int taskKind(int index){return Math.floorMod(index+round-1,6);}
    public static synchronized int taskCount() { return mapTasks.size(); }
    public static synchronized String taskRoomLabel(int index){return index>=0&&index<mapTaskRooms.size()?mapTaskRooms.get(index):"";}
    public static synchronized boolean taskCompleted(String playerId, int index) { PlayerState p=PLAYERS.get(playerId); return p!=null&&(p.completedTasks.contains(index)||!p.alive&&"IMPOSTOR".equals(p.role)); }
    public static synchronized String localPlayerId() { return soloTest ? soloPlayerId : netPlayerId(); }
    public static synchronized int blindTicks(String playerId) { PlayerState p=PLAYERS.get(playerId);return p==null?0:p.blindTicks; }
    public static synchronized int meetingFlashTicks() { return meetingFlashTicks; }
    public static synchronized boolean soloTest() { return soloTest; }
    public static synchronized String botAwaitingPlacement() { return botAwaitingPlacement; }
    public static synchronized int beginBotPlacement(String requested, net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        String id = requested == null ? "" : requested.trim().toLowerCase(java.util.Locale.ROOT);
        if (!active || !soloTest || (game != Game.AMONG_US&&game!=Game.HIDE_AND_SEEK) || !id.matches("[1-9][0-9]*")) {
            source.sendFeedback(Component.literal("§cUse /amap placebot <bot number> during a solo Among Us or Hide and Seek test.")); return 0;
        }
        String botId = "practice-bot-" + id;
        if (!PLAYERS.containsKey(botId)) { source.sendFeedback(Component.literal("§cThat practice bot is not in this round.")); return 0; }
        botAwaitingPlacement = botId;
        source.sendFeedback(Component.literal("§eRight-click a block to place Bot " + id + ".")); return 1;
    }
    public static synchronized int setSoloRole(String requested, net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        String role = requested == null ? "" : requested.trim().toUpperCase(java.util.Locale.ROOT);
        if (!role.equals("CREWMATE") && !role.equals("IMPOSTOR")) { source.sendFeedback(Component.literal("§cChoose crewmate or impostor.")); return 0; }
        soloPreferredRole = role;
        source.sendFeedback(Component.literal("§aSolo Among Us role set to " + role + " for your next test."));
        return 1;
    }
    public static synchronized int setSoloColour(String requested, net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        String[] colours = {"red","blue","green","yellow","purple","cyan","orange","pink","lime","magenta","light_blue","light_gray","gray","brown","black","white"};
        String value = requested == null ? "" : requested.trim().toLowerCase(java.util.Locale.ROOT).replace(' ', '_');
        for (int i=0;i<colours.length;i++) if (colours[i].equals(value)) { soloPreferredColour=i; source.sendFeedback(Component.literal("§aYour Among Us suit is now " + colours[i].replace('_',' ').toUpperCase(java.util.Locale.ROOT) + ".")); return 1; }
        source.sendFeedback(Component.literal("§cChoose a colour: " + String.join(", ", colours) + ".")); return 0;
    }
    public static synchronized void completeTaskFromScreen(int index) { if(canDoAmongTasks())sendTaskAction(index); }
    public static synchronized String activeMapName() { return activeMapName; }
    public static synchronized boolean shouldAutoAcceptTeleport(String message) {
        if(!active||game!=Game.AMONG_US||message==null||!roundWarp.isBlank())return false;
        String lower=message.toLowerCase(java.util.Locale.ROOT);
        return lower.contains("teleport")&&(lower.contains("request")||lower.contains("wants")||lower.contains("asked"));
    }
    public static synchronized void requestAction(String action,String target) {
        if(soloTest||netHost()){JsonObject data=new JsonObject();data.addProperty("action",action);if(target!=null)data.addProperty("target",target);receiveAction(localPlayerId(),data);}
        else sendNetAction(action,target);
    }
    public static synchronized void requestChoice(String choice) {
        if(soloTest){JsonObject data=new JsonObject();data.addProperty("action","choose");data.addProperty("choice",choice);receiveAction(localPlayerId(),data);}
        else sendNetAction("choose",null,choice);
    }
    public static synchronized boolean endHotPotato() {
        if (!active || game != Game.HOT_POTATO) return false;
        if (!soloTest && !netHost()) return false;
        end("HOT POTATO GAME ENDED");
        return true;
    }

    public static synchronized void start(Game selected,List<PartyGamesRelayClient.Player> party) { startRound(selected,party,false); }
    public static synchronized void startLocalHungerLobby() {
        var player = Minecraft.getInstance().player;
        if (player == null) return;
        String uuid = player.getUUID().toString();
        soloPlayerId = "solo:" + uuid;
        var party=new ArrayList<PartyGamesRelayClient.Player>();party.add(new PartyGamesRelayClient.Player(soloPlayerId,player.getName().getString(),true,uuid));
        for(var bot:ArenaPracticeBots.roster(Game.HUNGER_GAMES))party.add(new PartyGamesRelayClient.Player("practice-bot-"+bot.slot(),bot.name(),false,""));
        startRound(Game.HUNGER_GAMES,party,true);
    }

    static synchronized void refreshHungerPracticeBots(){
        if(!soloTest||!hungerLobbyActive()||!waitingForPads)return;
        var roster=ArenaPracticeBots.roster(Game.HUNGER_GAMES);
        var desired=roster.stream().map(bot->"practice-bot-"+bot.slot()).collect(java.util.stream.Collectors.toSet());
        PLAYERS.keySet().removeIf(id->id.startsWith("practice-bot-")&&!desired.contains(id));
        for(var bot:roster){
            String id="practice-bot-"+bot.slot();BlockPos pos=HungerGamesMapManager.botSpawn(bot.slot());
            if(pos==null)continue;
            var state=PLAYERS.computeIfAbsent(id,k->new PlayerState(k,bot.name()));
            state.botX=pos.getX()+.5;state.botY=pos.getY();state.botZ=pos.getZ()+.5;state.botPositionSet=true;
        }
        assignHungerTeams();
    }
    public static synchronized void startSolo(Game selected){startSolo(selected,"");}
    public static synchronized void startSoloHotPotatoMap(String map){startSolo(Game.HOT_POTATO,map);}
    public static synchronized void startHotPotatoMap(String map,List<PartyGamesRelayClient.Player> party){startRound(Game.HOT_POTATO,party,false,map);}
    private static void startSolo(Game selected,String hotPotatoMap) {
        Minecraft client=Minecraft.getInstance();if(client.player==null)return;
        if(selected==Game.HUNGER_GAMES){startLocalHungerLobby();return;}
        if(selected==Game.HIDE_AND_SEEK){
            if(PartyMapEditor.activeMapName().isBlank()||(!PartyMapEditor.activeGameModes().isEmpty()&&!PartyMapEditor.activeGameModes().contains("hidenseek")&&!"hidenseek".equals(PartyMapEditor.activeGameMode()))){
                client.player.sendSystemMessage(Component.literal("§cChoose a saved Hide and Seek map before testing."));
                return;
            }
        }
        String uuid=client.player.getUUID().toString();soloPlayerId="solo:"+uuid;
        List<PartyGamesRelayClient.Player> practice;
        if(selected==Game.HOT_POTATO&&!POTATO_SELECTION.isEmpty()) {
            practice=List.of(new PartyGamesRelayClient.Player(soloPlayerId,client.player.getName().getString(),true,uuid));
        } else if(selected==Game.AMONG_US||selected==Game.MURDER_MYSTERY||selected==Game.HIDE_AND_SEEK) {
            List<PartyGamesRelayClient.Player> placed=new ArrayList<>();
            placed.add(new PartyGamesRelayClient.Player(soloPlayerId,client.player.getName().getString(),true,uuid));
            for(var bot:ArenaPracticeBots.roster(selected))placed.add(new PartyGamesRelayClient.Player("practice-bot-"+bot.slot(),bot.name(),false,""));
            if(placed.size()==1&&selected==Game.MURDER_MYSTERY&&ArenaPracticeBots.enabled(selected)&&ArenaPracticeBots.choices(selected).isEmpty())placed.add(new PartyGamesRelayClient.Player("practice-bot-1","Bot 1",false,""));
            practice=placed;
        } else {
            String botName="Practice Bot";
            if(selected==Game.ROCK_PAPER_SCISSORS&&PracticeBots.custom()){
                var roster=PracticeBots.roster();
                if(roster.isEmpty()){client.player.sendSystemMessage(Component.literal("§cInvite a practice bot with /partybots duel invite <name> first."));return;}
                botName=roster.get(0).name()+" [Bot]";
            }
            practice=List.of(new PartyGamesRelayClient.Player(soloPlayerId,client.player.getName().getString(),true,uuid),
                new PartyGamesRelayClient.Player("practice-bot",botName,false,""));
        }
        startRound(selected,practice,true,hotPotatoMap);
    }
    private static String serverName(PartyGamesRelayClient.Player member){
        var client=Minecraft.getInstance();
        if(member.uuid()!=null&&!member.uuid().isBlank()){
            if(client.player!=null&&client.player.getUUID().toString().equals(member.uuid()))return client.player.getGameProfile().name();
            if(client.getConnection()!=null){
                var entry=client.getConnection().getOnlinePlayers().stream().filter(info->info.getProfile().id().toString().equals(member.uuid())).findFirst().orElse(null);
                if(entry!=null)return entry.getProfile().name();
            }
        }
        return member.name();
    }
    private static synchronized void startRound(Game selected,List<PartyGamesRelayClient.Player> party,boolean solo){startRound(selected,party,solo,"");}
    private static synchronized void startRound(Game selected,List<PartyGamesRelayClient.Player> party,boolean solo,String hotPotatoMap) {
        if(active||WorldGameExclusivity.otherWorld()){WorldGameExclusivity.notice();return;}
        // Only an explicit named Hot Potato start may use a saved map.
        hotPotatoMap=hotPotatoMap==null?"":hotPotatoMap.trim();
        if(selected==Game.HOT_POTATO&&!hotPotatoMap.isBlank()&&!PartyMapEditor.selectForMenu(hotPotatoMap,"hotpotato")){
            var client=Minecraft.getInstance();if(client.player!=null)client.player.sendSystemMessage(Component.literal("§cNo saved Hot Potato map named "+hotPotatoMap+"."));
            return;
        }
        hungerTraining=false;trainingShooter="";trainingLevel=null;amongUsCountdownTicks=0;amongUsGoTicks=0;
        leftHungerRound = -1;
        soloTest=solo;
        if (party == null) party = List.of();
        restoreHiddenPlayers();
        if (selected == Game.HUNGER_GAMES) { independentHungerRound=HungerPublicLobby.beginMatch(); PartyGamesGameState.hideBingoHeadsForHunger = true; }else independentHungerRound=false;
        if(selected!=Game.HUNGER_GAMES||!independentHungerRound&&!HungerPublicLobby.localPractice())SharedPartyGame.noteGame(selected.name(),"");
        game = selected; active = true; round++; timer = selected == Game.ROCK_PAPER_SCISSORS ? 10 * 20 : 20 * 180; winner = ""; hungerCountdownTicks = 0;hungerGoTicks=0;
        meetingActive = false;meetingResolved=false;meetingReporter="";meetingEjected="";meetingResult="";meetingFlashTicks=0;meetingTicks=0;meetingTravelGuests=List.of();meetingTravelCaller="";meetingTravelAge=0;lightsSabotaged = false;localBlackoutTest=false;lightsMask=AmongLightsCircuit.ALL_ON;sabotageTicks = 0; votes.clear();
        worldActionCooldown=0;outOfBoundsTicks.clear();taskTrailCooldown=0;
        potatoHolder = ""; potatoPreviousHolder = ""; potatoTicks = 0; potatoInputCooldown = 0;pendingPotatoSwing="";pendingPotatoSwingTicks=0;HotPotatoKillFeed.reset();
        previousHealth = -1.0F; rpsPlayerA = ""; rpsPlayerB = ""; rpsRound = 1;
        log.clear(); PLAYERS.clear(); mapTasks.clear(); mapTaskRooms.clear();mapTaskModels.clear(); mapArea.clear(); ArenaGuestVisibility.setFloor(mapArea);mapLightsSwitch=null; lootedHungerChests.clear();randomRareChests.clear();
        HungerGroundLoot.clear();
        HungerGamesMapManager.clearMatch();projectiles.clear();explosions.clear();localSelectedSlot=-1;hungerInputCooldown=0;winnerCelebrationTicks=0;
        if(selected==Game.HUNGER_GAMES){HungerGamesMapManager.beginMatch();HungerArsenal.startRound();hungerArenaSnapshot=HungerGamesMapManager.exportArenaJson(HungerGamesMapManager.activeName());}
        PartyMapEditor.clearLightsTest();
        activeMapName=selected==Game.HUNGER_GAMES?HungerGamesMapManager.activeName():PartyMapEditor.activeMapName();mapMeetingButton=PartyMapEditor.activeMeetingButton();
        if(selected==Game.HOT_POTATO){
            activeMapName=HotPotatoMapPolicy.selectedMap(hotPotatoMap,PartyMapEditor.activeMapName());
            mapMeetingButton=null;
        }
        if ((netHost()||soloTest) && (selected == Game.AMONG_US || selected == Game.HIDE_AND_SEEK || selected == Game.MURDER_MYSTERY)) {
            if (selected == Game.AMONG_US) {
                mapTasks.addAll(PartyMapEditor.activeTasks());
                mapTaskRooms.clear();mapTaskModels.clear();for(int i=0;i<mapTasks.size();i++){mapTaskRooms.add(PartyMapEditor.taskRoom(i));mapTaskModels.add(PartyMapEditor.taskModel(i));}
            }
            // Give each round a fresh random subset rather than assigning every task.
            if (selected == Game.AMONG_US && mapTasks.size() > 1) {
                List<Integer> order = new ArrayList<>();
                for (int i = 0; i < mapTasks.size(); i++) order.add(i);
                Collections.shuffle(order, RANDOM);
                int count = Math.min(3,mapTasks.size()) + RANDOM.nextInt(Math.max(1,mapTasks.size()-2));
                List<PartyMapEditor.Point> chosen = new ArrayList<>();
                List<String> rooms = new ArrayList<>();
                List<PartyMapEditor.TaskModel> models=new ArrayList<>();
                for (int i = 0; i < count; i++) {
                    int index = order.get(i);
                    chosen.add(mapTasks.get(index));
                    rooms.add(mapTaskRooms.get(index));
                    models.add(mapTaskModels.get(index));
                }
                mapTasks.clear(); mapTasks.addAll(chosen);
                mapTaskRooms.clear();mapTaskModels.clear(); mapTaskRooms.addAll(rooms);mapTaskModels.addAll(models);
            }
            mapArea.addAll(PartyMapEditor.activeArea());ArenaGuestVisibility.setFloor(mapArea);
            mapLightsSwitch=PartyMapEditor.activeLightsSwitch();
        }
        botAwaitingPlacement = "";
        if (selected == Game.HUNGER_GAMES && !solo) {
            if (!java.util.Objects.equals(clearedLobby, netLobbyCode()))
                skippedHungerMembers.clear();
            padPreviewUntil = 0;
        }
        for (PartyGamesRelayClient.Player p : party) {
            if(!solo&&(selected==Game.AMONG_US||selected==Game.HIDE_AND_SEEK||selected==Game.MURDER_MYSTERY)&&skipped(selected).contains(p.id()))continue;
            if (selected == Game.HUNGER_GAMES && !solo && (!HungerPublicLobby.matchMember(p.id())||(!HungerPublicLobby.lockedMatch()&&skipHungerMember(p)))) continue;
            if (selected != Game.HOT_POTATO || !solo || p.id().equals(localPlayerId()) || p.id().equals("practice-bot"))
                PLAYERS.put(p.id(), new PlayerState(p.id(), (selected==Game.HUNGER_GAMES||selected==Game.HOT_POTATO)?serverName(p):p.name()));
        }
        // Only players explicitly selected from the server tab list are added.
        // Suggestions use the tab list, but starting a game never imports everyone.
        var connection = Minecraft.getInstance().getConnection();
        if (connection != null && selected == Game.HUNGER_GAMES && !HungerPublicLobby.lockedMatch()) {
            for (var selectedPlayer : HUNGER_GAMES_SELECTION.entrySet()) {
                String uuid = selectedPlayer.getKey();
                PartyGamesRelayClient.Player partyMember = party.stream()
                    .filter(p -> p.uuid().equals(uuid)).findFirst().orElse(null);
                String playerId = partyMember == null ? "server:" + uuid : partyMember.id();
                PLAYERS.putIfAbsent(playerId, new PlayerState(playerId, selectedPlayer.getValue()));
            }
        }
        if (connection != null && selected == Game.HOT_POTATO) {
            for (var info : connection.getOnlinePlayers()) {
                String uuid = info.getProfile().id().toString();
                if (!POTATO_SELECTION.containsKey(uuid)) continue;
                PartyGamesRelayClient.Player partyMember = party.stream().filter(p -> p.uuid().equals(uuid)).findFirst().orElse(null);
                if (partyMember != null) {
                    PLAYERS.putIfAbsent(partyMember.id(), new PlayerState(partyMember.id(), info.getProfile().name()));
                } else {
                    String externalId = "server:" + uuid;
                    PLAYERS.putIfAbsent(externalId, new PlayerState(externalId, info.getProfile().name()));
                }
            }
        }
        if (soloTest && (selected == Game.AMONG_US||selected==Game.MURDER_MYSTERY||selected==Game.HIDE_AND_SEEK)) {
            for (PlayerState bot : PLAYERS.values()) if (bot.id.startsWith("practice-bot")) {
                int number = 1; try { number = Integer.parseInt(bot.id.substring("practice-bot-".length())); } catch (RuntimeException ignored) {}
                PartyMapEditor.Point spawn=PartyMapEditor.botSpawn(number);
                if(spawn!=null){bot.botX=spawn.x()+0.5;bot.botY=spawn.y();bot.botZ=spawn.z()+0.5;bot.botPositionSet=true;}
            }
        }
        if (selected == Game.HUNGER_GAMES) {
            HungerGamesMapManager.Arena arena=HungerGamesMapManager.activeArena();
            Minecraft client=Minecraft.getInstance();
            if (client.level == null) {
                active = false;
                status = "Join a world before starting Hunger Games.";
                return;
            }
            if (arena.spawns().isEmpty() && client.player != null)
                client.player.sendSystemMessage(Component.literal("§eNo starting pads saved. Stand on each pad and use /hgmap spawn."));
            // Stay in the waiting phase until each real participant occupies a distinct spawn.
            for(int i=0;i<arena.chests().size();i++)if(RANDOM.nextInt(100)<arena.rareChance())randomRareChests.add(i);
            for(PlayerState bot:PLAYERS.values())if(!arena.spawns().isEmpty() && bot.id.startsWith("practice-bot")){
                BlockPos pos=null;
                if(bot.id.startsWith("practice-bot-"))try{pos=HungerGamesMapManager.botSpawn(Integer.parseInt(bot.id.substring("practice-bot-".length())));}catch(RuntimeException ignored){}
                if(pos==null)pos=arena.spawns().get(Math.min(1,arena.spawns().size()-1));
                bot.botX=pos.getX()+.5;bot.botY=pos.getY();bot.botZ=pos.getZ()+.5;bot.botPositionSet=true;
            }
        }
        if (selected == Game.AMONG_US) {
            List<String> missing = new ArrayList<>();
            if (mapTasks.isEmpty()) missing.add("at least one task");
            if (mapMeetingButton == null) missing.add("a meeting button");
            if (mapLightsSwitch == null) missing.add("a lights repair panel");
            if (!missing.isEmpty()) {
                active = false;
                status = "Among Us map setup incomplete: " + String.join(", ", missing) + " required.";
                if (Minecraft.getInstance().player != null)
                    Minecraft.getInstance().player.sendSystemMessage(Component.literal("§cAmong Us cannot start. Add " + String.join(", ", missing) + " with /amap settask, /amap button and /amap setlights, then save the map."));
                return;
            }
        }
        if (PLAYERS.size() < 2 && !(selected == Game.HUNGER_GAMES && PLAYERS.size() == 1) && !soloArenaPreview()) {
            active = false;
            status = "At least two players are required.";
            if (Minecraft.getInstance().player != null)
                Minecraft.getInstance().player.sendSystemMessage(Component.literal("§cThis game needs at least two players. Add another player or configure practice bots if the mode supports solo testing."));
            return;
        }
        profileHumanParticipants=(int)PLAYERS.values().stream().filter(p->!p.id.startsWith("practice-bot")).count();
        switch (selected) {
            case MURDER_MYSTERY -> {
                var floors=PartyMapEditor.activeArea();
                if(floors.isEmpty()){
                    active=false;status="Paint the Murder Mystery floor with /amap paint or /amap fillinside first.";
                    if(Minecraft.getInstance().player!=null)Minecraft.getInstance().player.sendSystemMessage(Component.literal(status));
                    return;
                }
                if(soloTest)MurderRoomScope.fixBotSpawns(players(),floors);
                PartyMystery.begin(players(),floors,soloTest);
                status="";
            }
            case AMONG_US -> {
                status = "Crewmates: finish your tasks. Find and vote out the impostor.";
                List<PlayerState> shuffled = new ArrayList<>(PLAYERS.values());
                Collections.shuffle(shuffled, RANDOM);
                if(soloTest){
                    // Solo map testing must let the human complete real tasks.
                    PlayerState local=PLAYERS.get(soloPlayerId);if(local!=null)local.role=soloPreferredRole;
                    boolean assignedPracticeImpostor=false;
                    for(PlayerState other:PLAYERS.values())if(!other.id.equals(soloPlayerId)){
                        if(soloPreferredRole.equals("IMPOSTOR"))other.role="CREWMATE";
                        else if(!assignedPracticeImpostor){other.role="IMPOSTOR";assignedPracticeImpostor=true;}
                        else other.role="CREWMATE";
                    }
                }else{
                    shuffled.get(0).role = "IMPOSTOR";
                    for (int i=1;i<shuffled.size();i++) shuffled.get(i).role = "CREWMATE";
                }
                List<Integer> colourOrder=new ArrayList<>();for(int i=0;i<16;i++)colourOrder.add(i);
                Collections.shuffle(colourOrder,RANDOM);
                if(soloTest){PlayerState local=PLAYERS.get(soloPlayerId);if(local!=null){local.woolColour=soloPreferredColour;colourOrder.remove(Integer.valueOf(soloPreferredColour));}}
                int colourCursor=0;
                for(PlayerState member:PLAYERS.values())if(!soloTest||!member.id.equals(soloPlayerId))
                    member.woolColour=colourOrder.get(colourCursor++%colourOrder.size());
                tasksRequired = mapTasks.isEmpty() ? 3 : mapTasks.size();
                amongUsCountdownTicks=0;
            }
            case HIDE_AND_SEEK -> {
                status = "Hiders: hide! The seeker must find everyone.";
                List<PlayerState> shuffled = new ArrayList<>(PLAYERS.values());
                Collections.shuffle(shuffled, RANDOM);
                if(soloTest){
                    PlayerState local=PLAYERS.get(soloPlayerId);if(local!=null)local.role="SEEKER";
                    for(PlayerState other:PLAYERS.values())if(!other.id.equals(soloPlayerId))other.role="HIDER";
                }else{
                    shuffled.get(0).role = "SEEKER";
                    for (int i=1;i<shuffled.size();i++) shuffled.get(i).role = "HIDER";
                }
                note("Hide and Seek started. The seeker is chosen.");
            }
            case HOT_POTATO -> {
                status = "Pass the potato before the timer reaches zero!";
                potatoHolder = localPlayerId();
                if (!PLAYERS.containsKey(potatoHolder)) potatoHolder = new ArrayList<>(PLAYERS.keySet()).get(0);
                potatoTicks = 20 * 20;
                note(PLAYERS.get(potatoHolder).name + " starts with the potato!");
            }
            case HUNGER_GAMES -> {
                forcedHungerCountdown=false;waitingForPads = true;
                hungerCountdownTicks = 200;
                status = "Waiting for other players to join";
                assignHungerTeams();
                for (PlayerState p : PLAYERS.values()) { p.health=20; p.shield=0; p.item="EMPTY"; }
                note(status);
                var local = Minecraft.getInstance().player;
                if (local != null) local.sendSystemMessage(Component.literal("§eWaiting for other players to join" +
                    (soloTest && PLAYERS.size() == 1 ? " §7• /hg add <player>" : "")));

            }
            case ROCK_PAPER_SCISSORS -> {
                List<PartyGamesRelayClient.Player> members = party.stream().filter(p -> PLAYERS.containsKey(p.id())).toList();
                if (members.size() < 2) { active = false; status = "Rock Paper Scissors needs two party players."; return; }
                rpsPlayerA = members.get(0).id(); rpsPlayerB = members.get(1).id();
                status = "Both players choose at the same time.";
                note(PLAYERS.get(rpsPlayerA).name + " vs " + PLAYERS.get(rpsPlayerB).name + " — Round 1.");
            }
        }
        roundWarp=selected==Game.HUNGER_GAMES?
            ArenaTravelPolicy.hunger(HungerGamesMapManager.configuredWarp(),activeMapName,solo&&HungerPublicLobby.localPractice()):
            selected==Game.ROCK_PAPER_SCISSORS?"":PartyMapEditor.activeWarpCommand().trim();
        if(selected!=Game.HUNGER_GAMES&&selected!=Game.ROCK_PAPER_SCISSORS&&!activeMapName.isBlank()){
            if(roundWarp.isBlank())roundWarp=ArenaTravelPolicy.configured(PartyMapEditor.activeRoomDestination());
            else {String normalized=ArenaTravelPolicy.configured(roundWarp);if(!normalized.isBlank())roundWarp=normalized;}
        }
        if(roundWarp.isBlank()&&selected==Game.AMONG_US&&!activeMapName.isBlank())roundWarp="warp "+activeMapName;
        if(selected==Game.HOT_POTATO)roundWarp=HotPotatoMapPolicy.travel(activeMapName,roundWarp);
        if(selected==Game.MURDER_MYSTERY){
            roundRoom=MurderRoomScope.key(roundWarp);if(roundRoom.isBlank())roundRoom=PartyMapEditor.activeRoomDestination();if(roundRoom.isBlank())roundRoom=MurderRoomScope.currentDestination();
            MurderRoomScope.begin(roundRoom,mapArea);
        }else{roundRoom="";MurderRoomScope.clearRound();}
        WorldGameExclusivity.tick();
        PartyMapEditor.finishEditingForGame();
        travel();
        if(netHost()&&!soloTest)publishNetSnapshot(snapshot());
    }

    public static synchronized void tick() {
        MurderRoomScope.sync();
        if(active&&game==Game.MURDER_MYSTERY)MurderRoomScope.tickDiscovery();
        if(!PartyMystery.playing())PartyMystery.resetBow();
        if(!active||game!=Game.HUNGER_GAMES||Minecraft.getInstance().level==null)HungerGroundLoot.clear();
        else if(!soloTest&&!netHost())HungerGroundLoot.tickGuest();
        if(hungerTraining&&Minecraft.getInstance().level!=trainingLevel){stopTraining();HungerPowerups.tickFlight(Minecraft.getInstance(),false);return;}
        applyHideVisibility();
        applyPotatoGlow();
        tickPotatoSwing();
        if(amongUsGoTicks>0)amongUsGoTicks--;
        if(hungerGoTicks>0)hungerGoTicks--;
        if(active&&game==Game.AMONG_US&&(soloTest||netHost()))
            for(PlayerState member:PLAYERS.values())if(member.amongKillCooldown>0)member.amongKillCooldown--;
        if(game==Game.HUNGER_GAMES){
            if(hungerInputCooldown>0)hungerInputCooldown--;
            for(PlayerState p:PLAYERS.values()){
                if(p.damageFlashTicks>0)p.damageFlashTicks--;
                if(p.weaponCooldown>0)p.weaponCooldown--;
                if(p.trainingResetTicks>0&&--p.trainingResetTicks==0&&hungerTraining){p.health=20;p.shield=0;}
                if(!soloTest&&!netHost()&&p.consumeRemaining>1)p.consumeRemaining--;
                if(active&&hungerCountdownTicks==0)p.shield=p.powerups.tick(p.shield,p.alive&&!p.hungerKnocked,soloTest||netHost(),p.powerups.jetpackTicks()>0&&HungerPowerups.burnsFuel(p));
                else if(!active)p.powerups.clear();
            }
            if(winnerCelebrationTicks>0){winnerCelebrationTicks--;celebrateHungerWinner();}
        }
        HungerPowerups.tickFlight(Minecraft.getInstance(),hungerJetpackFlying(),amongGhost());
        if(pendingHungerWarp){pendingHungerWarp=false;String warp=ArenaTravelPolicy.returnWarp(roundWarp);if(!warp.isBlank())requestArenaTravel(warp);}
        if(meetingFlashTicks>0)meetingFlashTicks--;
        if(meetingActive&&meetingTicks>0)meetingTicks--;
        if (!active) return;
        if(game==Game.MURDER_MYSTERY&&!mysteryRoomActive())return;
        if(game==Game.AMONG_US && meetingActive){
            tickMeetingTravel();
            if(netHost()||soloTest){
                if(meetingTicks<=0){
                    if(meetingResolved) finishMeeting(); else resolveMeeting();
                    if(!soloTest)publishNetSnapshot(snapshot());
                }
            }
            return; // Do not consume the round timer or allow world actions during a meeting.
        }
        if(worldActionCooldown>0)worldActionCooldown--;
        if(game==Game.AMONG_US&&amongUsCountdownTicks>0){
            if(netHost()||soloTest){
                int previous=amongUsCountdownSeconds();
                amongUsCountdownTicks--;
                int next=amongUsCountdownSeconds();
                if(next!=previous){
                    playHungerCountdownDing(next);
                    if(next==0)amongUsGoTicks=20;
                    if(!soloTest)publishNetSnapshot(snapshot());
                }
            }
            return;
        }
        if (game == Game.HUNGER_GAMES && hungerCountdownTicks > 0) {
            highlightStartingPads();
            if (netHost() || soloTest) {
                if (!soloTest && waitingForPads) syncWaitingHungerParty();
                if(!forcedHungerCountdown&&!allOnHungerPodiums()){
                    if(!waitingForPads){
                        waitingForPads = true;
                        status="Waiting for other players to join";
                        hungerCountdownTicks=200;
                        if(!soloTest)publishNetSnapshot(snapshot());
                    }
                    return;
                }
                if(waitingForPads){
                    waitingForPads = false;
                    status="THE GAMES BEGIN IN 10...";playHungerCountdownDing(10);
                    if(!soloTest)publishNetSnapshot(snapshot());
                }
                int previousSecond = (hungerCountdownTicks + 19) / 20;
                hungerCountdownTicks--;
                int currentSecond = (hungerCountdownTicks + 19) / 20;
                if (currentSecond < previousSecond) {
                    if (currentSecond > 0) {
                        status = "THE GAMES BEGIN IN " + currentSecond + "...";
                        playHungerCountdownDing(currentSecond);
                    } else {
                        forcedHungerCountdown=false;hungerGoTicks=20;playHungerCountdownDing(0);
                        status = "The arena is open. Find loot and survive!";
                        note("The arena is open. Find loot and survive!");
                    }
                    publishNetSnapshot(snapshot());
                }
            }
            return;
        }
        if(game==Game.MURDER_MYSTERY){
            PartyMystery.release();
            for(var p:PLAYERS.values())if(p.weaponCooldown>0)p.weaponCooldown--;
            if((soloTest||netHost())&&PartyMystery.tick(players())&&!soloTest)publishNetSnapshot(snapshot());
        }else handleWorldInteractions();
        if(game==Game.HUNGER_GAMES){
            var client=Minecraft.getInstance();
            if(client.player!=null){
                tickLocalHungerReviveInput(client);
                if(!localHungerKnocked())syncHungerSelection(client);
            }
        }
        if (game == Game.AMONG_US && Minecraft.getInstance().level != null) {
            Minecraft client = Minecraft.getInstance();
            for (int i = 0; i < mapTasks.size(); i++) {
                PartyMapEditor.Point p = mapTasks.get(i);
                double y = p.y() + 0.12;
                if (taskCompleted(localPlayerId(), i)) {
                    continue;
                } else {
                    for (int corner = 0; corner < 4; corner++) {
                        double x = p.x() + (corner == 0 || corner == 3 ? 0.08 : 0.92);
                        double z = p.z() + (corner < 2 ? 0.08 : 0.92);
                        client.level.addParticle(ParticleTypes.END_ROD, x, y, z, 0, 0.015, 0);
                    }
                }
            }
        }
        if(game==Game.AMONG_US&&darkPanel()==null)drawTaskTrail();
        if(game==Game.AMONG_US&&(soloTest||netHost())&&tickFakeAmongTasks()&&!soloTest)publishNetSnapshot(snapshot());
        if (!netHost()&&!soloTest) return;
        if(game==Game.HUNGER_GAMES&&HungerGroundLoot.tickHost(players(),PartyMinigameState::hungerPosition)&&!soloTest)
            publishNetSnapshot(snapshot());
        if(game==Game.HUNGER_GAMES){tickHungerConsumptions();if(hungerTraining)tickTrainingShooter();else if(soloTest)tickHungerPracticeBots();tickHungerProjectiles();tickHungerRevives();}
        if(hungerTraining)return;
        enforceMapBoundary();
        removeDisconnectedPlayers();
        for(PlayerState participant:PLAYERS.values())if(participant.blindTicks>0)participant.blindTicks--;
        if (game == Game.HIDE_AND_SEEK) { tagNearbyPlayers(); checkWin(); }
        if(!active)return;
        if (game!=Game.AMONG_US&&timer > 0&&!soloArenaPreview()) timer--;
        if (game == Game.HOT_POTATO && potatoTicks > 0) {
            potatoTicks--;
            if (potatoTicks == 0) {
                PlayerState exploded = PLAYERS.get(potatoHolder);
                if (exploded != null && exploded.alive) { playPotatoExplosion(exploded); exploded.alive=false; HotPotatoKillFeed.exploded(exploded.name);note(exploded.name + " was eliminated by the potato!"); }
                potatoPreviousHolder = "";
                choosePotatoHolder();
            }
        }
        if(game!=Game.AMONG_US&&timer==0){if(game==Game.MURDER_MYSTERY)end("INNOCENTS WIN • TIME UP");else if(game==Game.ROCK_PAPER_SCISSORS){var a=PLAYERS.get(rpsPlayerA);var b=PLAYERS.get(rpsPlayerB);boolean ac=a!=null&&!a.choice.isBlank(),bc=b!=null&&!b.choice.isBlank();if(ac!=bc)finishLegacyRpsRound(ac?a:b,"Round won by timeout");else finishLegacyRpsRound(null,"DRAW — choose again!");}else finishByRemaining();}
        if (!soloTest&&netHost()&&(game==Game.AMONG_US?Minecraft.getInstance().level!=null&&Minecraft.getInstance().level.getGameTime()%20==0:timer%20==0)) publishNetSnapshot(snapshot());
    }

    public static synchronized void receiveAction(String from, JsonObject data) {
        if (!active || (!netHost()&&!soloTest) || data == null || (hungerTraining&&!from.equals(soloPlayerId))) return;
        if(!soloTest&&game==Game.ROCK_PAPER_SCISSORS&&data.has("action")&&"leave_arena".equals(data.get("action").getAsString())&&data.has("target")&&Integer.toString(round).equals(data.get("target").getAsString())&&!localPlayerId().equals(from)){handlePlayerDisconnect(from);return;}
        if(!soloTest&&game==Game.HOT_POTATO&&data.has("action")&&"leave_arena".equals(data.get("action").getAsString())&&data.has("target")&&Integer.toString(round).equals(data.get("target").getAsString())&&!localPlayerId().equals(from)){handlePlayerDisconnect(from);return;}
        if(!soloTest && (game==Game.AMONG_US||game==Game.MURDER_MYSTERY||game==Game.HIDE_AND_SEEK)
                && data.has("action")&&"leave_arena".equals(data.get("action").getAsString())
                && data.has("target")&&Integer.toString(round).equals(data.get("target").getAsString())
                && !localPlayerId().equals(from)&&PLAYERS.remove(from)!=null){
            votes.remove(from);
            votes.values().removeIf(from::equals);
            checkWin();
            if(active)publishNetSnapshot(snapshot());
            return;
        }
        if (game == Game.HUNGER_GAMES && !soloTest && data.has("action")
                && "leave_hunger".equals(data.get("action").getAsString()) && data.has("target")
                && Integer.toString(round).equals(data.get("target").getAsString())
                && !localPlayerId().equals(from) && PLAYERS.remove(from) != null) {
            clearedLobby = netLobbyCode();
            skippedHungerMembers.add(from);
            for (var p : netPlayers())
                if (p.id().equals(from)) HUNGER_GAMES_SELECTION.remove(p.uuid());
            if (hungerCountdownTicks == 0) checkWin();
            if (active) publishNetSnapshot(snapshot());
            return;
        }
        if((game==Game.HUNGER_GAMES&&hungerCountdownTicks>0)||(game==Game.AMONG_US&&amongUsCountdownTicks>0))return;
        if(game==Game.AMONG_US && meetingActive && data.has("action") &&
            "endmeeting".equals(data.get("action").getAsString())){
            if(from.equals(localPlayerId())&&!meetingResolved&&!meetingTravelPending()){
                resolveMeeting();
                if(!soloTest)publishNetSnapshot(snapshot());
            }
            return;
        }
        PlayerState actor = PLAYERS.get(from);
        String action = data.has("action") ? data.get("action").getAsString() : "";
        if (actor == null || !actor.alive&&!(game==Game.AMONG_US&&"task".equals(action)&&"CREWMATE".equals(actor.role)) || (game==Game.HUNGER_GAMES&&actor.health<=0)) return;
        switch (game) {
            case MURDER_MYSTERY -> PartyMystery.attack(actor,action,players());
            case AMONG_US -> amongUsAction(actor, action, data);
            case HIDE_AND_SEEK -> hideSeekAction(actor, action, data);
            case HOT_POTATO -> potatoAction(actor, action, data);
            case HUNGER_GAMES -> hungerAction(actor, action, data);
            case ROCK_PAPER_SCISSORS -> rpsAction(actor, action, data);
        }
        checkWin();
        if(!soloTest)publishNetSnapshot(snapshot());
    }

    private static boolean tickFakeAmongTasks(){
        boolean changed=false;
        for(var p:PLAYERS.values()){
            if(!p.alive||!"IMPOSTOR".equals(p.role)||p.id.startsWith("practice-bot")){p.fakeTaskIndex=-1;p.fakeTaskTicks=0;continue;}
            var entity=matchEntity(p);int nearest=-1;double best=9;
            if(entity!=null)for(int i=0;i<mapTasks.size();i++){
                if(p.completedTasks.contains(i))continue;
                var task=mapTasks.get(i);double d=entity.distanceToSqr(task.x()+.5,task.y()+.5,task.z()+.5);
                if(d<=best){best=d;nearest=i;}
            }
            if(nearest!=p.fakeTaskIndex){p.fakeTaskIndex=nearest;p.fakeTaskTicks=0;}
            if(nearest>=0&&++p.fakeTaskTicks>=AmongRoundRules.FAKE_TASK_TICKS){p.completedTasks.add(nearest);p.fakeTaskIndex=-1;p.fakeTaskTicks=0;changed=true;}
        }
        return changed;
    }
    private static void amongUsAction(PlayerState p, String action, JsonObject data) {
        if(meetingActive && (!"vote".equals(action) || meetingResolved || meetingTicks<=0)) return;
        if ("task".equals(action) && "CREWMATE".equals(p.role) && p.tasksDone < tasksRequired) {
            int index = data.has("taskIndex") ? data.get("taskIndex").getAsInt() : -1;
            if (!mapTasks.isEmpty()) {
                if (index < 0 || index >= mapTasks.size() || !p.completedTasks.add(index)) return;
                if (!data.has("playerX") || !data.has("playerY") || !data.has("playerZ")) { p.completedTasks.remove(index); return; }
                PartyMapEditor.Point task=mapTasks.get(index);
                var entity=matchEntity(p);
                if(entity==null){p.completedTasks.remove(index);return;}
                double dx=entity.getX()-(task.x()+0.5);
                double dy=entity.getY()-(task.y()+0.5);
                double dz=entity.getZ()-(task.z()+0.5);
                if(dx*dx+dy*dy+dz*dz>36.0){p.completedTasks.remove(index);return;}
                p.tasksDone = p.completedTasks.size();
            } else {
                p.tasksDone++;
            }
            note(p.name + " completed a task (" + p.tasksDone + "/" + tasksRequired + ").");
            boolean allCrewTasksDone=soloTest
                ? (PLAYERS.get(soloPlayerId)!=null && "CREWMATE".equals(PLAYERS.get(soloPlayerId).role)
                    && PLAYERS.get(soloPlayerId).tasksDone>=tasksRequired)
                : PLAYERS.values().stream().filter(x -> "CREWMATE".equals(x.role)).allMatch(x -> x.tasksDone >= tasksRequired);
            if (allCrewTasksDone) end(soloArenaPreview()?"PRACTICE TEST FINISHED":"CREWMATES WIN — all tasks completed!");
        } else if ("sabotage".equals(action) && "IMPOSTOR".equals(p.role) && !lightsSabotaged && !meetingActive&&mapLightsSwitch!=null) {
            if(!lightsDisrupted())startLightsCircuit();
            lightsSabotaged = true;localBlackoutTest=false;sabotageTicks = 0;
            note("The lights were sabotaged!");
            status = "LIGHTS SABOTAGED — crewmates must repair them.";
        } else if ("lights_toggle".equals(action)&&lightsDisrupted()&&p.alive&&near(mapLightsSwitch,p)&&data.has("target")&&data.get("target").isJsonPrimitive()&&data.get("target").getAsJsonPrimitive().isString()) {
            // Each click toggles one host-owned switch. Independent simultaneous clicks
            // are serialized, never overwrite another player's full panel state.
            int index=AmongLightsCircuit.parseTarget(data.get("target").getAsString(),round,lightsCycle);
            if(index<0)return;
            lightsMask=AmongLightsCircuit.toggle(lightsMask,index);
            if(AmongLightsCircuit.repaired(lightsMask)){
                for(var participant:PLAYERS.values())participant.blindTicks=0;
                lightsSabotaged = false;localBlackoutTest=false;sabotageTicks = 0;
                note(p.name + " repaired the lights.");
                status = "Lights restored.";
            }
        } else if ("report".equals(action) && !meetingActive&&(bodyNearby(p)||near(mapMeetingButton,p))) {
            meetingActive = true;meetingResolved=false;meetingReporter=p.id;meetingEjected="";meetingResult="";meetingFlashTicks=24;meetingTicks=MEETING_VOTE_TICKS;votes.clear();
            status = "MEETING CALLED — players may vote.";
            note(p.name + " called a meeting.");
            lightsSabotaged=false;localBlackoutTest=false;lightsMask=AmongLightsCircuit.ALL_ON;PartyMapEditor.clearLightsTest();for(var participant:PLAYERS.values())participant.blindTicks=0;
            beginMeetingTravel();
        } else if ("vote".equals(action) && meetingActive && data.has("target")) {
            if(meetingTravelPending()||votes.containsKey(p.id)) return;
            String target = data.get("target").getAsString();
            if ("SKIP".equalsIgnoreCase(target)) {
                votes.put(p.id, "SKIP");
                note(p.name + " voted.");
                status = votes.size() + " votes recorded.";
            } else if (PLAYERS.containsKey(target) && PLAYERS.get(target).alive && !target.equals(p.id)) {
                votes.put(p.id, target);
                note(p.name + " voted.");
                status = votes.size() + " votes recorded.";
            }
            if(PLAYERS.values().stream().filter(x->x.alive).allMatch(x->votes.containsKey(x.id))) resolveMeeting();
        } else if ("kill".equals(action) && "IMPOSTOR".equals(p.role) && !meetingActive && data.has("target")) {
            PlayerState target=PLAYERS.get(data.get("target").getAsString());
            // Only the authoritative host/solo state awards a kill. Validate actual loaded
            // player positions or registered solo bot positions, never a client-supplied coordinate.
            if(p.amongKillCooldown>0||!canAmongKill(p,target))return;
            var foot=amongFeet(target);if(foot==null)return;
            target.deadX=foot.x;target.deadY=foot.y;target.deadZ=foot.z;
            p.amongKillCooldown=12;
            target.alive=false;target.deadBody=true;target.deathTime=System.currentTimeMillis();
            target.amongKillerId=p.id;target.amongKillerColour=Math.floorMod(p.woolColour,16);target.amongDeathVariant=AmongDeathSequence.choose(RANDOM);
            p.eliminations++;playAmongUsSplat(target);note(target.name+" was eliminated.");
        } else if ("blind".equals(action) && "IMPOSTOR".equals(p.role) && !meetingActive && data.has("target")) {
            PlayerState target=PLAYERS.get(data.get("target").getAsString());
            if(target!=null&&target.alive&&"CREWMATE".equals(target.role)&&mapLightsSwitch!=null){
                if(!lightsDisrupted())startLightsCircuit();
                target.blindTicks=Integer.MAX_VALUE;note(p.name+" blinded "+target.name+".");
            }
        }
    }

    private static void resolveMeeting() {
        if(!meetingActive||meetingResolved)return;
        Map<String,Integer> totals=new LinkedHashMap<>();
        for(var vote:votes.entrySet()){
            PlayerState voter=PLAYERS.get(vote.getKey());
            if(voter!=null&&voter.alive)totals.merge(vote.getValue(),1,Integer::sum);
        }
        int highest=totals.values().stream().mapToInt(Integer::intValue).max().orElse(0);
        List<String> leaders=totals.entrySet().stream().filter(e->e.getValue()==highest).map(Map.Entry::getKey).toList();
        meetingEjected="";
        if(leaders.size()==1&&!"SKIP".equals(leaders.get(0))){
            PlayerState ejected=PLAYERS.get(leaders.get(0));
            if(ejected!=null&&ejected.alive){meetingEjected=ejected.id;meetingResult=ejected.name+" was ejected.";}
            else meetingResult="No one was ejected.";
        }else if(leaders.size()==1)meetingResult="The crew skipped the vote.";
        else meetingResult=highest==0?"No votes were cast.":"No one was ejected (tie).";
        meetingResolved=true;meetingTicks=20*5;status=meetingResult;note(meetingResult);
    }

    private static void finishMeeting() {
        PlayerState ejected=PLAYERS.get(meetingEjected);
        if(ejected!=null){ejected.alive=false;ejected.votedOut=true;ejected.deadBody=false;}
        // Reported bodies are cleared when the meeting ends, without reviving anyone.
        for(PlayerState p:PLAYERS.values()) if(!p.alive)p.deadBody=false;
        meetingActive=false;meetingResolved=false;meetingTicks=0;meetingTravelGuests=List.of();meetingTravelCaller="";meetingTravelAge=0;votes.clear();status=meetingResult;
        checkWin();
    }

    /** Short redstone-block particle burst at the exact kill location. */
    private static void playAmongUsSplat(PlayerState eliminated) {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null) return;
        var entity = client.level.players().stream()
            .filter(player -> player.getName().getString().equals(eliminated.name))
            .findFirst().orElse(null);
        double x = entity == null ? eliminated.deadX : entity.getX();
        double y = entity == null ? eliminated.deadY : entity.getY();
        double z = entity == null ? eliminated.deadZ : entity.getZ();
        var redstone = BuiltInRegistries.BLOCK.getValue(Identifier.fromNamespaceAndPath("minecraft", "redstone_block"));
        var particles = new BlockParticleOption(ParticleTypes.BLOCK, redstone.defaultBlockState());
        for (int i = 0; i < 28; i++) {
            double angle = RANDOM.nextDouble() * Math.PI * 2.0;
            double radius = 0.18 + RANDOM.nextDouble() * 0.65;
            client.level.addParticle(particles, x + Math.cos(angle) * radius, y + 0.12 + RANDOM.nextDouble() * 0.42,
                z + Math.sin(angle) * radius, (RANDOM.nextDouble() - 0.5) * 0.16, 0.08 + RANDOM.nextDouble() * 0.12,
                (RANDOM.nextDouble() - 0.5) * 0.16);
        }
    }

    /** Shared seeker/tag validation. Simulated hiders are only present in solo tests. */
    private static boolean canTagHideSeekTarget(PlayerState seeker,PlayerState target){
        if(seeker==null||target==null||!seeker.alive||!target.alive||
            !"SEEKER".equals(seeker.role)||!"HIDER".equals(target.role))return false;
        var entity=matchEntity(seeker);if(entity==null)return false;
        if(!target.id.startsWith("practice-bot")){
            var real=matchEntity(target);return real!=null&&entity.distanceToSqr(real)<=9.0;
        }
        if(!soloTest||!target.botPositionSet||entity.distanceToSqr(target.botX,target.botY,target.botZ)>9.0)return false;
        var client=Minecraft.getInstance();if(client.level==null)return false;
        var eye=entity.getEyePosition(1f);
        // A hidden bot cannot be tagged through a wall. Check body and head samples
        // so partially visible bots can still be found.
        for(double dy:new double[]{.35,.95,1.65}){
            var point=new net.minecraft.world.phys.Vec3(target.botX,target.botY+dy,target.botZ);
            if(client.level.clip(new net.minecraft.world.level.ClipContext(eye,point,
                net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,entity))
                .getType()==net.minecraft.world.phys.HitResult.Type.MISS)return true;
        }
        return false;
    }
    private static void hideSeekAction(PlayerState p, String action, JsonObject data) {
        if ("tag".equals(action) && "SEEKER".equals(p.role) && data.has("target")&&data.get("target").isJsonPrimitive()) {
            PlayerState target = PLAYERS.get(data.get("target").getAsString());
            if(canTagHideSeekTarget(p,target)){
                target.alive=false;target.ready=true;note(p.name+" found "+target.name+"!");
            }
        } else if ("hide".equals(action) && "HIDER".equals(p.role)) {
            p.ready = !p.ready; note(p.name + (p.ready ? " left their hiding spot." : " is hiding."));
        }
    }
    /** Menu practice action targets the nearest actual positioned bot, not a fabricated ID. */
    static synchronized boolean tagNearestHideSeekPracticeBot(){
        if(!active||game!=Game.HIDE_AND_SEEK||!soloTest)return false;
        var me=PLAYERS.get(localPlayerId());var client=Minecraft.getInstance();
        if(me==null||client.player==null)return false;
        var target=PLAYERS.values().stream().filter(p->p.id.startsWith("practice-bot")&&canTagHideSeekTarget(me,p))
            .min(java.util.Comparator.comparingDouble(p->client.player.distanceToSqr(p.botX,p.botY,p.botZ))).orElse(null);
        if(target==null){client.player.sendSystemMessage(Component.literal("§eFind a visible practice bot within three blocks."));return false;}
        requestAction("tag",target.id);return true;
    }
    /** Ray hit against local display-only bots. No real server player is attacked. */
    private static void attackHideSeekPracticeBot(){
        if(worldActionCooldown>0)return;
        var client=Minecraft.getInstance();var me=PLAYERS.get(localPlayerId());
        if(client.level==null||client.player==null||me==null||!me.alive||!"SEEKER".equals(me.role))return;
        var eye=client.player.getEyePosition(1f);var end=eye.add(client.player.getLookAngle().scale(4.5));
        var wall=client.level.clip(new net.minecraft.world.level.ClipContext(eye,end,
            net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,client.player));
        if(wall.getType()!=net.minecraft.world.phys.HitResult.Type.MISS)end=wall.getLocation();
        double nearest=eye.distanceToSqr(end);PlayerState chosen=null;
        for(var p:PLAYERS.values()){
            if(!p.id.startsWith("practice-bot")||!p.botPositionSet||!canTagHideSeekTarget(me,p))continue;
            var hit=new net.minecraft.world.phys.AABB(p.botX-.36,p.botY,p.botZ-.36,p.botX+.36,p.botY+1.86,p.botZ+.36).clip(eye,end);
            if(hit.isPresent()){
                double distance=eye.distanceToSqr(hit.get());
                if(distance<nearest){nearest=distance;chosen=p;}
            }
        }
        if(chosen!=null){requestAction("tag",chosen.id);worldActionCooldown=8;}
    }

    private static void potatoAction(PlayerState p, String action, JsonObject data) {
        if (!"hitpass".equals(action) || !p.id.equals(potatoHolder) || !data.has("target")) return;
        PlayerState attacker = PLAYERS.get(data.get("target").getAsString());
        if (attacker == null || !attacker.alive || attacker.id.equals(p.id)) return;
        var client=Minecraft.getInstance();
        if(client.level==null)return;
        var a=matchEntity(p);
        var b=matchEntity(attacker);
        if(a==null||b==null||a.distanceToSqr(b)>36)return;
        potatoPreviousHolder = p.id;
        potatoHolder = attacker.id;
        pendingPotatoSwing="";pendingPotatoSwingTicks=0;
        // Keep the fuse running when the potato changes hands.
        note(p.name + " punched " + attacker.name + " and passed the potato!");
    }

    private static void rpsAction(PlayerState player, String action, JsonObject data) {
        if ("choose".equals(action) && data.has("choice")
            && (player.id.equals(rpsPlayerA) || player.id.equals(rpsPlayerB))) {
            String choice = data.get("choice").getAsString().toUpperCase(java.util.Locale.ROOT);
            if (!choice.equals("ROCK") && !choice.equals("PAPER") && !choice.equals("SCISSORS")) return;
            if (!player.choice.isEmpty()) return;
            player.choice = choice;
            if(soloTest&&player.id.equals(soloPlayerId)){
                PlayerState bot=PLAYERS.values().stream().filter(p->p.id.startsWith("practice-bot")).findFirst().orElse(null);
                if(bot!=null&&bot.alive&&bot.choice.isEmpty()){
                    String[] choices={"ROCK","PAPER","SCISSORS"};
                    bot.choice=choices[RANDOM.nextInt(choices.length)];
                }
            }
            PlayerState a = PLAYERS.get(rpsPlayerA), b = PLAYERS.get(rpsPlayerB);
            if (a == null || b == null || a.choice.isEmpty() || b.choice.isEmpty()) {
                status = "Choice locked. Waiting for the other player...";
                return;
            }
            if (a.choice.equals(b.choice)) {
                note("DRAW — both chose " + a.choice + ". Choose again!");
                finishLegacyRpsRound(null,"DRAW — choose again!");
                return;
            }
            boolean aWins = (a.choice.equals("ROCK") && b.choice.equals("SCISSORS"))
                || (a.choice.equals("PAPER") && b.choice.equals("ROCK"))
                || (a.choice.equals("SCISSORS") && b.choice.equals("PAPER"));
            PlayerState roundWinner = aWins ? a : b;
            note(roundWinner.name + " wins (" + a.choice + " vs " + b.choice + ").");
            playRpsResult(roundWinner.id.equals(soloTest ? soloPlayerId : netPlayerId()));
            finishLegacyRpsRound(roundWinner,roundWinner.name+" wins the round!");
        }
    }

    private static void finishLegacyRpsRound(PlayerState winner,String detail){
        var a=PLAYERS.get(rpsPlayerA);var b=PLAYERS.get(rpsPlayerB);
        if(a==null||b==null){finishByRemaining();return;}
        if(winner!=null&&++winner.score>=3){end(winner.name+" WINS ROCK PAPER SCISSORS!");return;}
        a.choice="";b.choice="";rpsRound++;timer=200;
        status=detail+" • "+a.name+" "+a.score+" – "+b.score+" "+b.name+" • FIRST TO THREE";
    }
    private static void playRpsResult(boolean won) {
        Minecraft client=Minecraft.getInstance();
        if(client.player==null)return;
        if(won){
            client.player.playSound(SoundEvents.NOTE_BLOCK_PLING.value(),1.0F,1.5F);
            client.player.playSound(SoundEvents.FIREWORK_ROCKET_BLAST,0.8F,1.0F);
            if(client.level!=null)for(int i=0;i<18;i++){
                double angle=(Math.PI*2*i)/18.0;
                client.level.addParticle(ParticleTypes.FIREWORK,
                    client.player.getX()+Math.cos(angle)*1.2,
                    client.player.getY()+1.0+(i%3)*0.35,
                    client.player.getZ()+Math.sin(angle)*1.2,
                    Math.cos(angle)*0.08,0.08,Math.sin(angle)*0.08);
            }
        }else client.player.playSound(SoundEvents.NOTE_BLOCK_BASS.value(),0.9F,0.8F);
    }

    private static net.minecraft.world.phys.Vec3 hungerPosition(PlayerState p){
        if(p==null)return null;
        if(p.botPositionSet)return new net.minecraft.world.phys.Vec3(p.botX,p.botY+(p.hungerKnocked?.35:1),p.botZ);
        var c=Minecraft.getInstance();if(c.level==null)return null;
        var entity=c.level.players().stream().filter(e->e.getName().getString().equalsIgnoreCase(p.name)).findFirst().orElse(null);
        return entity==null?null:entity.position().add(0,p.hungerKnocked?.35:1,0);
    }
    private static void hungerAction(PlayerState p,String action,JsonObject data){
        if("revive".equals(action)||"revive_stop".equals(action)){
            if(!data.has("target"))return;try{String token=data.get("target").getAsString();int colon=token.indexOf(':');if(colon<1||Integer.parseInt(token.substring(0,colon))!=round)return;
                PlayerState down=PLAYERS.get(token.substring(colon+1));if(down==null)return;
                if("revive_stop".equals(action)){if(down.hungerReviveBy.equals(p.id))clearHungerRevive(down);}else requestHungerRevive(p,down);
            }catch(RuntimeException ignored){}return;
        }
        if(hungerRescuing(p)&&!"select".equals(action))return;
        if(("swap_inventory".equals(action)||"drop_inventory".equals(action)||"clear_inventory".equals(action))&&data.has("target")){
            String[] token=data.get("target").getAsString().split(":",-1);
            try{
                if(token.length<1||Integer.parseInt(token[0])!=round)return;
                if("clear_inventory".equals(action)&&token.length==1){
                    for(int i=0;i<9;i++)p.put(i,"EMPTY",0);p.cancelConsumption();return;
                }
                if(token.length<2)return;int from=Integer.parseInt(token[1]);if(from<0||from>=9)return;
                if("swap_inventory".equals(action)&&token.length==3){
                    int to=Integer.parseInt(token[2]);if(to<0||to>=9||to==from)return;
                    String model=p.hotbar[from];int count=p.hotbarCounts[from];
                    if(from==p.consumeSlot||to==p.consumeSlot)p.cancelConsumption();
                    p.put(from,p.hotbar[to],p.hotbarCounts[to]);p.put(to,model,count);return;
                }
                if("drop_inventory".equals(action)&&token.length==2&&p.hotbarCounts[from]>0){
                    var model=HungerArsenal.roundModel(p.hotbar[from]);var pos=hungerPosition(p);var entity=matchEntity(p);
                    if(model==null||pos==null||entity==null||!HungerGroundLoot.fromPlayer(model,pos,entity.getLookAngle(),p.id))return;
                    int count=p.hotbarCounts[from]-1;
                    p.put(from,count==0?"EMPTY":model.id(),count);return;
                }
            }catch(RuntimeException ignored){}
            return;
        }
        if("select".equals(action)&&data.has("target")){
            try{p.select(Integer.parseInt(data.get("target").getAsString()));}catch(RuntimeException ignored){}return;
        }
        if("loot".equals(action)&&data.has("target")){
            int index;try{index=Integer.parseInt(data.get("target").getAsString());}catch(RuntimeException e){return;}
            if(index<0||index>=HungerGamesMapManager.totalChestCount()||lootedHungerChests.contains(index))return;
            BlockPos chest=HungerGamesMapManager.chestAt(index);
            var pos=hungerPosition(p);if(pos==null||pos.distanceToSqr(new net.minecraft.world.phys.Vec3(chest.getX()+.5,chest.getY()+.5,chest.getZ()+.5))>36)return;
            boolean rare=HungerGamesMapManager.isRareChest(index);
            var loot=HungerArsenal.loot(rare,RANDOM);if(loot==null)return;
            if(!HungerGroundLoot.fromChest(loot,new net.minecraft.world.phys.Vec3(chest.getX()+.5,chest.getY()+.8,chest.getZ()+.5),pos))return;
            lootedHungerChests.add(index);
            note(p.name+" opened a "+(rare?"rare":"regular")+" chest.");return;
        }
        var model=HungerArsenal.roundModel(p.item);
        if(p.weaponCooldown>0||p.consumeRemaining>0)return;
        if("attack".equals(action)&&data.has("target")){
            var target=PLAYERS.get(data.get("target").getAsString());if(target==null||!target.alive||target==p)return;
            if(model!=null&&model.type()!=HungerArsenal.Type.SWING)return;
            var from=hungerPosition(p);var to=hungerPosition(target);double range=model==null?6:model.range();
            if(from==null||to==null||from.distanceToSqr(to)>range*range||blockedHungerRay(from,to))return;
            p.cooldown(model==null?10:model.cooldownTicks());
            if(hungerHammer(model))strikeHungerHammer(p,model,to);else hungerDamage(p,target,model==null?2:model.damage(),model==null?0:model.knockback(),from);return;
        }
        if("heal".equals(action)||"use".equals(action)){
            if(model==null||p.hotbarCounts[p.selectedSlot]<=0)return;
            switch(model.type()){
                case FOOD,SHIELD,MUSHROOM,MINI_MUSHROOM,JETPACK -> {
                    if(HungerPowerups.isPowerup(model.type())||(model.health()>0&&p.health<20)||(model.shield()>0&&p.shield<20)){
                        p.consumeSlot=p.selectedSlot;p.consumingModel=model.id();p.consumeTotal=model.consumeTicks();p.consumeRemaining=p.consumeTotal;
                        if(p.consumeRemaining==0)finishHungerConsumption(p);
                    }
                }
                case SWING -> {if(hungerHammer(model)){var impact=hammerAim(p,model.range());if(impact!=null){p.cooldown(model.cooldownTicks());strikeHungerHammer(p,model,impact);}}}
                case THROW,THROWABLE,GRENADE,GUN,THROWABLE_SHIELD -> {
                    var c=Minecraft.getInstance();if(c.level==null)return;
                    var entity=c.level.players().stream().filter(e->e.getName().getString().equalsIgnoreCase(p.name)).findFirst().orElse(null);
                    if(entity==null||projectiles.size()>=40)return;
                    if(model.type()==HungerArsenal.Type.THROW&&projectiles.stream().anyMatch(q->q.owner().equals(p.id)&&q.model().equals(model.id())))return;
                    var origin=entity.getEyePosition(1f);
                    var velocity=entity.getLookAngle().scale(model.type()==HungerArsenal.Type.GUN?1.6:.72);
                    p.cooldown(model.cooldownTicks());
                    projectiles.add(new Projectile(p.id,model.id(),origin,velocity,0,0));
                    if(model.type()!=HungerArsenal.Type.GUN&&model.type()!=HungerArsenal.Type.THROW)p.consume();
                }
                default -> {}
            }
        }
    }
    private static boolean blockedHungerRay(net.minecraft.world.phys.Vec3 from,net.minecraft.world.phys.Vec3 to){
        var c=Minecraft.getInstance();if(c.level==null||c.player==null)return true;
        return c.level.clip(new net.minecraft.world.level.ClipContext(from,to,net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,c.player)).getType()!=net.minecraft.world.phys.HitResult.Type.MISS;
    }
    private static void finishHungerConsumption(PlayerState p){
        var model=HungerArsenal.roundModel(p.consumingModel);
        if(p.alive&&model!=null&&model.consumable()&&p.consumeSlot==p.selectedSlot&&model.id().equals(p.item)&&p.hotbarCounts[p.selectedSlot]>0){
            boolean used;
            if(HungerPowerups.isPowerup(model.type()))used=HungerPowerups.activate(p,model);
            else{
                var vitals=HungerRules.heal(p.health,p.shield,model.health(),model.shield());
                used=vitals.health()!=p.health||vitals.shield()!=p.shield;
                if(used){p.health=vitals.health();p.shield=vitals.shield();}
            }
            if(used){
                p.consume();
                note(p.name+" used "+model.name()+".");
                if(p.id.equals(localPlayerId())&&Minecraft.getInstance().player!=null)
                    Minecraft.getInstance().player.playSound(SoundEvents.NOTE_BLOCK_PLING.value(),.65f,1.3f);
            }
        }
        p.cancelConsumption();
    }
    /** Local named NPCs: move toward nearby virtual opponents and melee with virtual damage only. */
    private static void tickHungerPracticeBots(){
        var c=Minecraft.getInstance();if(c.level==null||c.player==null||hungerCountdownTicks>0)return;
        for(var bot:PLAYERS.values()){
            if(!bot.id.startsWith("practice-bot-")||!hungerStanding(bot)||!bot.botPositionSet)continue;
            var from=hungerPosition(bot);
            PlayerState target=null;net.minecraft.world.phys.Vec3 dest=null;double nearest=24*24;
            for(var ally:PLAYERS.values())if(ally.alive&&ally.hungerKnocked&&hungerAllies(bot,ally)){
                var pos=hungerPosition(ally);if(pos!=null){double d=from.distanceToSqr(pos);if(d<nearest){nearest=d;dest=pos;target=ally;}}
            }
            if(target!=null&&canHungerRevive(bot,target)){requestHungerRevive(bot,target);continue;}
            boolean rescue=target!=null;
            if(!rescue)for(var opponent:PLAYERS.values()){
                if(opponent==bot||!opponent.alive||hungerAllies(bot,opponent))continue;
                var pos=hungerPosition(opponent);if(pos==null)continue;double d=from.distanceToSqr(pos);
                if(d<nearest){nearest=d;dest=pos;target=opponent;}
            }
            if(target==null)continue;
            if(!rescue&&nearest<5.0&&!blockedHungerRay(from,dest)){
                if(bot.weaponCooldown==0){hungerDamage(bot,target,2);bot.weaponCooldown=30;}continue;
            }
            double dx=dest.x-from.x,dz=dest.z-from.z,len=Math.hypot(dx,dz);
            if(len<.01||Math.abs(dest.y-from.y)>2.0)continue;
            var next=from.add(dx/len*.09,0,dz/len*.09);
            var feet=BlockPos.containing(next.x,next.y-1,next.z);
            if(c.level.getBlockState(feet).isAir()&&c.level.getBlockState(feet.above()).isAir()&&!c.level.getBlockState(feet.below()).isAir()&&!blockedHungerRay(from,next)){
                bot.botX=next.x;bot.botZ=next.z;
            }
        }
    }
    private static void tickHungerConsumptions(){
        boolean changed=false;
        for(PlayerState p:PLAYERS.values())if(p.consumeRemaining>0){
            if(!hungerStanding(p)||p.selectedSlot!=p.consumeSlot||!p.item.equals(p.consumingModel)){p.cancelConsumption();changed=true;}
            else if(--p.consumeRemaining==0){finishHungerConsumption(p);changed=true;}
        }
        if(changed&&!soloTest)publishNetSnapshot(snapshot());
    }
    private static void applyLocalKnockback(PlayerState target){
        var c=Minecraft.getInstance();if(c.player==null||!target.id.equals(localPlayerId())||!target.alive||target.hungerKnocked)return;
        if(Math.abs(target.knockbackX)+Math.abs(target.knockbackZ)<.0001)return;
        c.player.setDeltaMovement(c.player.getDeltaMovement().add(target.knockbackX,.10,target.knockbackZ));
    }
    private static boolean hungerStanding(PlayerState p){return p!=null&&HungerReviveRules.standing(p.alive,p.hungerKnocked,p.health);}
    private static boolean hasStandingHungerAlly(PlayerState down){for(var mate:PLAYERS.values())if(hungerAllies(down,mate)&&hungerStanding(mate))return true;return false;}
    private static void clearHungerRevive(PlayerState down){down.hungerReviveBy="";down.hungerReviveTicks=down.hungerReviveLease=0;}
    private static boolean hungerRescuing(PlayerState p){
        if(p==null)return false;for(var down:PLAYERS.values())if(down.alive&&down.hungerKnocked&&down.hungerReviveBy.equals(p.id))return true;return false;
    }
    private static boolean canHungerRevive(PlayerState rescuer,PlayerState down){
        if(!hungerStanding(rescuer)||down==null||!down.alive||!down.hungerKnocked||!hungerAllies(rescuer,down))return false;
        var from=hungerPosition(rescuer);var to=hungerPosition(down);
        return from!=null&&to!=null&&HungerReviveRules.canRevive(true,true,true,true,from.distanceToSqr(to),!blockedHungerRay(from,to));
    }
    private static void requestHungerRevive(PlayerState rescuer,PlayerState down){
        if(!canHungerRevive(rescuer,down))return;
        if(down.hungerReviveLease>0&&!down.hungerReviveBy.equals(rescuer.id))return;
        if(!down.hungerReviveBy.equals(rescuer.id)){clearHungerRevive(down);down.hungerReviveBy=rescuer.id;}
        rescuer.cancelConsumption();down.hungerReviveLease=HungerReviveRules.LEASE_TICKS;
    }
    private static void eliminateHungerDowned(PlayerState target,PlayerState credit){
        if(!target.alive)return;
        target.alive=false;target.health=0;target.hungerKnocked=false;target.hungerBleedTicks=0;target.hungerDownedBy="";
        clearHungerRevive(target);target.cancelConsumption();target.powerups.clear();
        if(credit!=null&&credit!=target)credit.eliminations++;
        target.deathTime=System.currentTimeMillis();target.hungerEliminatedBy=credit!=null&&credit!=target?credit.name:"";
        playHungerCannon(target);note(target.hungerEliminatedBy.isEmpty()?target.name+" was eliminated.":target.hungerEliminatedBy+" eliminated "+target.name+".");
    }
    private static void resolveHungerTeamWipes(){
        if(!hungerDuos||hungerTraining)return;
        for(var down:PLAYERS.values())if(down.alive&&down.hungerKnocked&&!hasStandingHungerAlly(down))eliminateHungerDowned(down,PLAYERS.get(down.hungerDownedBy));
    }
    private static void tickHungerRevives(){
        if(!hungerDuos||hungerTraining||!active||hungerCountdownTicks>0||!(soloTest||netHost()))return;
        boolean changed=false;
        for(var down:PLAYERS.values())if(down.alive&&down.hungerKnocked){
            var rescuer=PLAYERS.get(down.hungerReviveBy);
            int previous=down.hungerReviveTicks;
            var step=HungerReviveRules.tick(down.hungerBleedTicks,down.hungerReviveTicks,down.hungerReviveLease,canHungerRevive(rescuer,down),hasStandingHungerAlly(down));
            down.hungerBleedTicks=step.bleed();down.hungerReviveTicks=step.progress();down.hungerReviveLease=step.lease();
            if(step.eliminated()){eliminateHungerDowned(down,PLAYERS.get(down.hungerDownedBy));changed=true;continue;}
            if(step.revived()){
                String helper=rescuer==null?"A teammate":rescuer.name;
                down.hungerKnocked=false;down.health=HungerReviveRules.REVIVED_HEALTH;down.shield=0;down.hungerBleedTicks=0;down.hungerDownedBy="";clearHungerRevive(down);
                note(helper+" revived "+down.name+"!");changed=true;continue;
            }
            if(step.progress()==0)down.hungerReviveBy="";
            changed|=(previous>0&&step.progress()==0)||(step.progress()>0&&step.progress()%10==0)||(step.progress()==0&&step.bleed()%20==0);
        }
        if(changed){checkWin();if(!soloTest)publishNetSnapshot(snapshot());}
    }
    private static String hungerReviveInputTarget="";
    private static int hungerReviveInputRound=-1,hungerReviveInputDelay;
    public static synchronized boolean localHungerKnocked(){
        var me=PLAYERS.get(localPlayerId());return active&&game==Game.HUNGER_GAMES&&hungerCountdownTicks<=0&&me!=null&&me.alive&&me.hungerKnocked;
    }
    /** Ignore movement input on this modded client while knocked; no position/health packets or teleport. */
    public static synchronized void suppressHungerKnockedInput(Minecraft c){
        if(!localHungerKnocked()||c.player==null)return;
        c.options.keyUp.setDown(false);c.options.keyDown.setDown(false);c.options.keyLeft.setDown(false);c.options.keyRight.setDown(false);
        c.options.keyJump.setDown(false);c.options.keySprint.setDown(false);
    }
    public static synchronized PlayerState hungerReviveTarget(){
        var c=Minecraft.getInstance();var me=PLAYERS.get(localPlayerId());
        if(!active||game!=Game.HUNGER_GAMES||!hungerDuos||hungerTraining||hungerCountdownTicks>0||c.player==null||c.level==null||c.gui.screen()!=null||!hungerStanding(me))return null;
        var eye=c.player.getEyePosition(1f);var ray=c.player.getLookAngle();
        PlayerState chosen=null;double best=Double.POSITIVE_INFINITY;
        for(var p:PLAYERS.values())if(canHungerRevive(me,p)){
            var pos=hungerPosition(p);if(pos==null)continue;var offset=pos.subtract(eye);double d=offset.lengthSqr();
            if(d<best&&(d<1||offset.normalize().dot(ray)>.35)){chosen=p;best=d;}
        }
        return chosen;
    }
    private static void resetHungerReviveInput(){
        if(hungerReviveInputRound!=round){hungerReviveInputRound=round;hungerReviveInputTarget="";hungerReviveInputDelay=0;}
    }
    private static void queueHungerRevive(PlayerState target){
        resetHungerReviveInput();
        if(!hungerReviveInputTarget.equals(target.id)){
            if(!hungerReviveInputTarget.isBlank())requestAction("revive_stop",round+":"+hungerReviveInputTarget);
            hungerReviveInputTarget=target.id;hungerReviveInputDelay=0;
        }
        if(hungerReviveInputDelay<=0){hungerReviveInputDelay=6;requestAction("revive",round+":"+target.id);}
    }
    private static void tickLocalHungerReviveInput(Minecraft c){
        resetHungerReviveInput();if(hungerReviveInputDelay>0)hungerReviveInputDelay--;
        var target=c.options.keyUse.isDown()?hungerReviveTarget():null;
        if(target!=null){queueHungerRevive(target);return;}
        if(!hungerReviveInputTarget.isBlank()){String before=hungerReviveInputTarget;hungerReviveInputTarget="";hungerReviveInputDelay=0;requestAction("revive_stop",round+":"+before);}
    }

    private static void hungerDamage(PlayerState attacker,PlayerState target,int amount){
        hungerDamage(attacker,target,amount,0,hungerPosition(attacker));
    }
    private static void hungerDamage(PlayerState attacker,PlayerState target,int amount,double knockback,net.minecraft.world.phys.Vec3 source){
        if(!target.alive||amount<=0||hungerAllies(attacker,target))return;
        if(target.hungerKnocked){
            target.hungerBleedTicks=HungerReviveRules.bleedAfterHit(target.hungerBleedTicks,amount);clearHungerRevive(target);
            if(target.hungerBleedTicks==0)eliminateHungerDowned(target,attacker);
            return;
        }
        if(target.health<=0)return;
        for(var down:PLAYERS.values())if(down.hungerReviveBy.equals(target.id))clearHungerRevive(down);
        int oldHealth=target.health,oldShield=target.shield;
        var vitals=HungerRules.damage(oldHealth,oldShield,amount);target.health=vitals.health();target.shield=vitals.shield();
        target.lastHealthDamage=oldHealth-target.health;target.lastShieldDamage=oldShield-target.shield;
        target.lastDamage=target.lastHealthDamage+target.lastShieldDamage;target.damageFlashTicks=24;target.hitSerial++;
        var pos=hungerPosition(target);if(pos!=null){target.hitX=pos.x;target.hitY=pos.y;target.hitZ=pos.z;}
        target.knockbackX=0;target.knockbackZ=0;
        if(source!=null&&pos!=null&&knockback>0){
            double dx=pos.x-source.x,dz=pos.z-source.z,length=Math.hypot(dx,dz);
            if(length>.001){
                target.knockbackX=dx/length*knockback;target.knockbackZ=dz/length*knockback;
                if(target.botPositionSet){
                    // Training targets and bots use local visual displacement only.
                    var dest=pos.add(target.knockbackX,0,target.knockbackZ);
                    if(!blockedHungerRay(pos,dest)){target.botX+=target.knockbackX;target.botZ+=target.knockbackZ;}
                }else if(target.health>0)applyLocalKnockback(target);
            }
        }
        note(attacker.name+" hit "+target.name+" for "+target.lastDamage+".");
        if(target.health==0){
            target.cancelConsumption();target.powerups.clear();
            if(hungerTraining&&target.id.equals(TRAINING_TARGET)){target.trainingResetTicks=24;return;}
            if(HungerReviveRules.lethal(hungerDuos&&!hungerTraining,hasStandingHungerAlly(target))==HungerReviveRules.Lethal.KNOCK){
                target.hungerKnocked=true;target.hungerBleedTicks=HungerReviveRules.BLEED_TICKS;target.hungerDownedBy=attacker==target?"":attacker.id;
                target.knockbackX=target.knockbackZ=0;clearHungerRevive(target);
                note(target.name+" was knocked down! Teammate: hold right click nearby to revive.");
            }else eliminateHungerDowned(target,attacker);
            resolveHungerTeamWipes();
        }
    }
    private static void tickHungerProjectiles(){
        if(projectiles.isEmpty())return;
        var c=Minecraft.getInstance();if(c.level==null)return;
        for(int i=projectiles.size()-1;i>=0;i--){
            Projectile shot=projectiles.get(i);var model=HungerArsenal.roundModel(shot.model());var owner=PLAYERS.get(shot.owner());
            if(model==null||owner==null){projectiles.remove(i);continue;}
            if(model.type()==HungerArsenal.Type.THROW&&shot.traveled()<0){
                var target=hungerPosition(owner);
                if(!owner.alive||target==null||shot.age()>=480){projectiles.remove(i);continue;}
                var delta=target.subtract(shot.pos());
                if(delta.lengthSqr()<=1.44){projectiles.remove(i);owner.cooldown(model.cooldownTicks());continue;}
                var velocity=delta.normalize().scale(1.2);
                projectiles.set(i,new Projectile(shot.owner(),shot.model(),shot.pos().add(velocity),velocity,shot.age()+1,-1));
                continue;
            }
            double speed=Math.sqrt(shot.velocity().lengthSqr());
            double step=HungerRules.stepDistance(model.range()-shot.traveled(),speed);
            var next=speed>.0001?shot.pos().add(shot.velocity().scale(step/speed)):shot.pos();
            int age=shot.age()+1;
            var clip=c.level.clip(new net.minecraft.world.level.ClipContext(shot.pos(),next,net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,c.player));
            boolean wall=clip.getType()!=net.minecraft.world.phys.HitResult.Type.MISS;
            if(wall)next=clip.getLocation();
            var segment=next.subtract(shot.pos());double length=segment.lengthSqr();
            PlayerState victim=null;double first=2;
            for(PlayerState candidate:PLAYERS.values()){
                if(!candidate.alive||(candidate.health<=0&&!candidate.hungerKnocked)||candidate==owner||hungerAllies(owner,candidate))continue;
                var point=hungerPosition(candidate);if(point==null)continue;
                double projection=length<=.00001?0:point.subtract(shot.pos()).dot(segment)/length;
                if(wall&&projection>1)continue;
                double t=Math.max(0,Math.min(1,projection));
                if(t<first&&point.distanceToSqr(shot.pos().add(segment.scale(t)))<=.60){victim=candidate;first=t;}
            }
            if(victim!=null)next=shot.pos().add(segment.scale(first));
            double traveled=shot.traveled()+Math.sqrt(shot.pos().distanceToSqr(next));
            if(wall||victim!=null||traveled>=model.range()-.001||age>=240||step<=.0001){
                if(model.type()==HungerArsenal.Type.THROW)projectiles.set(i,new Projectile(shot.owner(),shot.model(),next,net.minecraft.world.phys.Vec3.ZERO,age,-1));
                else projectiles.remove(i);
                if(hungerHammer(model)){strikeHungerHammer(owner,model,victim==null?(wall?next.add(shot.pos().subtract(next).normalize().scale(.10)):next):java.util.Objects.requireNonNullElse(hungerPosition(victim),next));}else if(model.type()==HungerArsenal.Type.GRENADE){
                    grenadeEventId++;grenadeX=next.x;grenadeY=next.y;grenadeZ=next.z;showGrenadeEffect(next);
                    for(PlayerState p:PLAYERS.values()){
                        var pos=hungerPosition(p);if(p.alive&&pos!=null&&pos.distanceToSqr(next)<=25)hungerDamage(owner,p,model.damage(),model.knockback(),next);
                    }
                }else if(victim!=null)hungerDamage(owner,victim,model.damage(),model.knockback(),shot.pos());
                checkWin();
                if(!active)return;
                if(!soloTest&&netHost())publishNetSnapshot(snapshot());
            }else{
                var velocity=model.type()==HungerArsenal.Type.GUN?shot.velocity():shot.velocity().add(0,-0.035,0);
                projectiles.set(i,new Projectile(shot.owner(),shot.model(),next,velocity,age,traveled));
            }
        }
        if(!soloTest&&netHost()&&timer%3==0)publishNetSnapshot(snapshot());
    }
    private static boolean hungerHammer(HungerArsenal.Model model){return model!=null&&(model.type()==HungerArsenal.Type.SWING||model.type()==HungerArsenal.Type.THROW||model.type()==HungerArsenal.Type.THROWABLE)&&HungerHammerRules.isNamedHammer(model.name());}
    private static net.minecraft.world.phys.Vec3 hammerAim(PlayerState owner,double range){
        var c=Minecraft.getInstance();var entity=matchEntity(owner);if(c.level==null||entity==null)return null;
        var eye=entity.getEyePosition(1f);var ray=entity.getLookAngle();double max=range;
        var wall=c.level.clip(new net.minecraft.world.level.ClipContext(eye,eye.add(ray.scale(range)),net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,entity));
        boolean hitsWall=wall.getType()!=net.minecraft.world.phys.HitResult.Type.MISS;
        if(hitsWall)max=Math.min(max,Math.sqrt(eye.distanceToSqr(wall.getLocation())));
        var point=eye.add(ray.scale(hitsWall?Math.max(0,max-.10):max));
        for(var target:PLAYERS.values())if(target.alive&&(target.health>0||target.hungerKnocked)&&target!=owner&&!hungerAllies(owner,target)){
            var pos=hungerPosition(target);if(pos==null)continue;var offset=pos.subtract(eye);double d=offset.dot(ray);
            if(d>0&&d<=max&&offset.subtract(ray.scale(d)).lengthSqr()<.8){max=d;point=pos;}
        }
        return point;
    }
    private static void strikeHungerHammer(PlayerState owner,HungerArsenal.Model model,net.minecraft.world.phys.Vec3 center){
        hammerEventId++;hammerX=center.x;hammerY=center.y;hammerZ=center.z;showHammerEffect(center);
        for(var target:PLAYERS.values())if(target!=owner&&target.alive&&!hungerAllies(owner,target)){
            var pos=hungerPosition(target);if(pos==null)continue;double d=pos.distanceToSqr(center);
            if(HungerHammerRules.withinRadius(d)&&(d<.01||!blockedHungerRay(center,pos)))hungerDamage(owner,target,model.damage(),model.knockback(),center);
        }
    }
    private static void showHammerEffect(net.minecraft.world.phys.Vec3 center){
        var c=Minecraft.getInstance();if(c.level==null)return;
        var rng=new java.util.Random(Double.doubleToLongBits(center.x)^Double.doubleToLongBits(center.y)^Double.doubleToLongBits(center.z));
        var last=center.add((rng.nextDouble()-.5)*2,20,(rng.nextDouble()-.5)*2);
        for(int i=1;i<=8;i++){
            double y=20*(1-i/8.0);var point=i==8?center:center.add((rng.nextDouble()-.5)*3,y,(rng.nextDouble()-.5)*3);
            lightningSegment(c,last,point);if(i==3||i==5)lightningSegment(c,point,point.add((rng.nextDouble()-.5)*5,-3,(rng.nextDouble()-.5)*5));last=point;
        }
        for(int i=0;i<36;i++){double a=i*Math.PI/18;double x=Math.cos(a),z=Math.sin(a);c.level.addParticle(ParticleTypes.FIREWORK,center.x+x*.24,center.y+.15,center.z+z*.24,x*.26,.13,z*.26);}
        c.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath("minecraft","entity.lightning_bolt.thunder")),.85f,1f));
        c.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath("minecraft","entity.lightning_bolt.impact")),1f,.85f));
    }
    private static void lightningSegment(Minecraft c,net.minecraft.world.phys.Vec3 from,net.minecraft.world.phys.Vec3 to){
        var delta=to.subtract(from);int n=Math.max(1,(int)Math.ceil(Math.sqrt(delta.lengthSqr())/.16));
        for(int i=0;i<=n;i++){var p=from.add(delta.scale(i/(double)n));c.level.addParticle(ParticleTypes.END_ROD,p.x,p.y,p.z,0,0,0);}
    }
    private static void showGrenadeEffect(net.minecraft.world.phys.Vec3 p){
        var c=Minecraft.getInstance();if(c.level==null)return;
        c.level.addParticle(ParticleTypes.EXPLOSION_EMITTER,p.x,p.y,p.z,0,0,0);
        for(int i=0;i<24;i++)c.level.addParticle(ParticleTypes.CLOUD,p.x,p.y,p.z,(RANDOM.nextDouble()-.5)*.35,RANDOM.nextDouble()*.3,(RANDOM.nextDouble()-.5)*.35);
        c.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath("minecraft","entity.generic.explode")),1f,.95f));
    }
    /** Handle explicit right-click use, even on an air-block model. */
    public static synchronized boolean hungerVirtualBowActive(){var me=PLAYERS.get(localPlayerId());return active&&game==Game.HUNGER_GAMES&&hungerCountdownTicks<=0&&me!=null&&me.alive&&me.health>0;}
    public static synchronized net.minecraft.world.item.ItemStack hungerHeldStack(){
        if(PartyMystery.playing())return PartyMystery.hand();
        if(!active||game!=Game.HUNGER_GAMES)return null;
        var p=PLAYERS.get(localPlayerId());
        if(p==null||!p.alive)return net.minecraft.world.item.ItemStack.EMPTY;
        var model=HungerArsenal.roundModel(p.item);
        return model==null?net.minecraft.world.item.ItemStack.EMPTY:model.preview();
    }
    private static boolean hideArenaGuest(net.minecraft.world.entity.Entity entity){
        if(!active || (game!=Game.AMONG_US&&game!=Game.MURDER_MYSTERY&&game!=Game.HUNGER_GAMES) || !(entity instanceof net.minecraft.world.entity.player.Player player))return false;
        var c=Minecraft.getInstance();
        if(c.player==null||c.level==null||entity==c.player||!PLAYERS.containsKey(localPlayerId())||!c.level.players().contains(player))return false;
        if(game==Game.MURDER_MYSTERY&&!mysteryRoomActive())return false;
        if(game==Game.HUNGER_GAMES&&hungerTraining)return false;
        String target=MurderRoomScope.key(roundWarp), observed=MurderRoomScope.currentDestination();
        if(!observed.isBlank()&&!MurderRoomScope.destinationMatches(target,observed))return false;
        boolean inside;
        if(game==Game.HUNGER_GAMES){var map=HungerGamesMapManager.activeArena();inside=ArenaGuestVisibility.hungerContains(map.min(),map.max(),player.getX(),player.getY(),player.getZ());}
        else if(game==Game.MURDER_MYSTERY)inside=MurderRoomScope.roomContains(player.getX(),player.getY(),player.getZ(),0);
        else inside=ArenaGuestVisibility.paintedContains(player.getX(),player.getY(),player.getZ());
        if(!inside)return false;
        for(var member:PLAYERS.values())if(matchEntity(member)==player)return false;
        return true;
    }
    public static synchronized boolean hideHungerPlayer(net.minecraft.world.entity.Entity entity){
        if(hideArenaGuest(entity))return true;
        if(active&&(game==Game.AMONG_US||game==Game.MURDER_MYSTERY)){
            for(var member:PLAYERS.values())if((game==Game.AMONG_US||!member.alive)&&matchEntity(member)==entity)return true;
            return false;
        }
        if(!active||game!=Game.HUNGER_GAMES)return false;
        for(var member:PLAYERS.values())if((!member.alive||member.hungerKnocked)&&!(hungerTraining&&member.id.equals(localPlayerId()))&&matchEntity(member)==entity)return true;
        return false;
    }
    // startAttack is cancelled for virtual weapons. Use the inherited two-argument
    // animation path to avoid LocalPlayer.swing(hand)'s outgoing swing packet.
    static void swingVirtualWeapon(){
        var player=Minecraft.getInstance().player;
        if(player!=null)player.swing(net.minecraft.world.InteractionHand.MAIN_HAND,false);
    }
    public static synchronized boolean attackHunger(){
        if(PartyMystery.playing()){PartyMystery.input(false);return true;}
        if(active&&game==Game.HIDE_AND_SEEK&&soloTest){attackHideSeekPracticeBot();return true;}
        if(active&&game==Game.AMONG_US)return true;
        if(!active||game!=Game.HUNGER_GAMES)return false;
        if(hungerCountdownTicks>0)return true;
        var c=Minecraft.getInstance();var me=PLAYERS.get(localPlayerId());
        if(c.player==null||c.level==null||me==null||!me.alive||me.health<=0)return true;
        if(hungerInputCooldown>0||hungerRescuing(me)||(!hungerReviveInputTarget.isBlank()&&c.options.keyUse.isDown()))return true;
        syncHungerSelection(c);
        var model=HungerArsenal.roundModel(me.item);
        if(me.consumeRemaining<=0&&(model==null||model.type()==HungerArsenal.Type.SWING))swingVirtualWeapon();
        if(me.weaponCooldown>0||me.consumeRemaining>0)return true;
        if(model!=null&&model.type()==HungerArsenal.Type.GUN){hungerInputCooldown=1;requestAction("use",null);return true;}
        if(model!=null&&model.type()!=HungerArsenal.Type.SWING)return true;
        var eye=c.player.getEyePosition(1f);var ray=c.player.getLookAngle();
        double max=model==null?6:model.range();
        var wall=c.level.clip(new net.minecraft.world.level.ClipContext(eye,eye.add(ray.scale(max)),net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,c.player));
        if(wall.getType()!=net.minecraft.world.phys.HitResult.Type.MISS)max=Math.min(max,Math.sqrt(eye.distanceToSqr(wall.getLocation())));
        PlayerState nearest=null;
        for(PlayerState p:PLAYERS.values())if(p.alive&&(p.health>0||p.hungerKnocked)&&!p.id.equals(me.id)&&!hungerAllies(me,p)){
            var point=hungerPosition(p);if(point==null)continue;
            var offset=point.subtract(eye);double distance=offset.dot(ray);
            if(distance>0&&distance<=max&&offset.subtract(ray.scale(distance)).lengthSqr()<.8){nearest=p;max=distance;}
        }
        if(nearest!=null){hungerInputCooldown=1;requestAction("attack",nearest.id);}
        else if(hungerHammer(model)){hungerInputCooldown=1;requestAction("use",null);}
        return true;
    }
    public static synchronized boolean useHungerItem(){
        if(PartyMystery.playing()){PartyMystery.input(true);return true;}
        if(active&&game==Game.HIDE_AND_SEEK&&soloTest&&!botAwaitingPlacement.isEmpty()){
            // Reposition a practice display without sending a real item/block use.
            var client=Minecraft.getInstance();
            if(client.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit&&
                hit.getType()==net.minecraft.world.phys.HitResult.Type.BLOCK&&hit.getDirection()==net.minecraft.core.Direction.UP){
                var bot=PLAYERS.get(botAwaitingPlacement);
                if(bot!=null&&bot.alive){
                    var foot=hit.getBlockPos().relative(hit.getDirection());
                    bot.botX=foot.getX()+.5;bot.botY=foot.getY();bot.botZ=foot.getZ()+.5;bot.botPositionSet=true;
                    note(bot.name+" was manually placed.");
                }
                botAwaitingPlacement="";worldActionCooldown=12;
            }
            return true;
        }
        String prompt=contextAction();
        if(!prompt.isEmpty()){
            if(prompt.startsWith("REPAIR")){
                if(!active||worldActionCooldown<=0){
                    // Real placed levers are optional inputs to the virtual host circuit.
                    // This path consumes the click without touching the actual block state.
                    int index=AmongLightsLevers.clicked(Minecraft.getInstance(),darkPanel());
                    if(index>=0){
                        if(AmongLightsLevers.debounce()&&canUseLightsPanel(round,lightsCycle))
                            toggleLightsSwitch(round,lightsCycle,index);
                    }else openLightsPanel();
                    if(active)worldActionCooldown=15;
                }
            }else if(active&&worldActionCooldown<=0){
                worldActionCooldown=15;
                requestAction("report",null);
            }
            return true;
        }
        if(active&&game==Game.AMONG_US)return true;
        var c=Minecraft.getInstance();
        if(!active||game!=Game.HUNGER_GAMES||c.player==null||c.level==null)return false;
        if(hungerCountdownTicks>0)return true;
        var me=PLAYERS.get(localPlayerId());if(me==null||!me.alive||me.health<=0)return true;
        var rescue=hungerReviveTarget();if(rescue!=null){queueHungerRevive(rescue);return true;}
        if(hungerInputCooldown>0||hungerRescuing(me))return true;
        syncHungerSelection(c);
        var eye=c.player.getEyePosition(1f);var ray=c.player.getLookAngle();
        int nearest=-1;double best=6.0;
        for(int i=0;!hungerTraining&&i<HungerGamesMapManager.totalChestCount();i++){
            if(lootedHungerChests.contains(i))continue;
            BlockPos pos=HungerGamesMapManager.chestAt(i);
            var offset=new net.minecraft.world.phys.Vec3(pos.getX()+.5,pos.getY()+.55,pos.getZ()+.5).subtract(eye);
            double distance=offset.dot(ray);
            if(distance>0&&distance<best&&offset.subtract(ray.scale(distance)).lengthSqr()<.75){nearest=i;best=distance;}
        }
        if(nearest>=0){hungerInputCooldown=5;requestAction("loot",Integer.toString(nearest));}
        else if(me.weaponCooldown<=0&&me.consumeRemaining<=0){
            var selected=HungerArsenal.roundModel(me.item);
            if(selected!=null&&selected.type()==HungerArsenal.Type.JETPACK&&!HungerPowerups.permittedFlight()){
                hungerInputCooldown=20;
                c.player.sendSystemMessage(Component.literal("§eJetpack needs existing server flight permission."));return true;
            }
            hungerInputCooldown=1;requestAction("use",null);
        }
        return true;
    }
    private static void syncHungerSelection(Minecraft client){
        int slot=client.player.getInventory().getSelectedSlot();
        if(slot!=localSelectedSlot){
            localSelectedSlot=slot;
            if(!soloTest&&!netHost()){var me=PLAYERS.get(localPlayerId());if(me!=null)me.select(slot);}
            requestAction("select",Integer.toString(slot));
        }
    }
    /** A separate local practice session, without podiums, warps or real opponents. */
    public static synchronized int placeHungerMannequin(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
        var c=Minecraft.getInstance();
        if(!PartyGamesClient.authorizedDeveloper()||c.player==null||c.level==null)return 0;
        if(WorldGameExclusivity.otherWorld()){WorldGameExclusivity.notice();return 0;}
        if(active&&!hungerTraining){source.sendFeedback(Component.literal("§cLeave the current minigame before opening training."));return 0;}
        if(!(c.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit)||hit.getType()!=net.minecraft.world.phys.HitResult.Type.BLOCK){
            source.sendFeedback(Component.literal("§cLook at a solid block to place the mannequin."));return 0;
        }
        BlockPos point=hit.getBlockPos().above();
        if(!hungerTraining){
            restoreHiddenPlayers();soloTest=true;soloPlayerId="solo:"+c.player.getUUID();
            game=Game.HUNGER_GAMES;active=true;hungerTraining=true;trainingShooter="";trainingLevel=c.level;round++;
            timer=0;winner="";status="TRAINING — test your arsenal";log.clear();PLAYERS.clear();
            hungerCountdownTicks=0;amongUsCountdownTicks=0;amongUsGoTicks=0;
            pendingHungerWarp=false;winnerCelebrationTicks=0;worldActionCooldown=0;localSelectedSlot=-1;hungerInputCooldown=0;
            HungerGroundLoot.clear();
            projectiles.clear();explosions.clear();lootedHungerChests.clear();randomRareChests.clear();
            HungerGamesMapManager.clearMatch();HungerArsenal.startRound();
            PlayerState me=new PlayerState(soloPlayerId,c.player.getGameProfile().name());
            var models=HungerArsenal.roundModels();
            for(int i=0;i<Math.min(9,models.size());i++)me.put(i,models.get(i).id(),models.get(i).maxStack());
            me.select(c.player.getInventory().getSelectedSlot());PLAYERS.put(me.id,me);
        }
        PlayerState target=new PlayerState(TRAINING_TARGET,"Training Mannequin");
        target.botPositionSet=true;target.botX=point.getX()+.5;target.botY=point.getY();target.botZ=point.getZ()+.5;
        PLAYERS.put(TRAINING_TARGET,target);
        source.sendFeedback(Component.literal("§aTraining mannequin placed. Test your hotbar items; use /hgmap mannequin equip <name> or /hgmap mannequin remove."));
        return 1;
    }
    public record HungerGrant(boolean ok,String message){}
    /** Developer/host-only virtual hotbar grant. No server item or inventory commands. */
    public static synchronized HungerGrant grantHungerItem(String name){
        if(!PartyGamesClient.authorizedDeveloper())return new HungerGrant(false,"Developer access required.");
        if(!active||game!=Game.HUNGER_GAMES||hungerCountdownTicks>0)return new HungerGrant(false,"Start Hunger Games or mannequin training first.");
        if(!soloTest&&!netHost())return new HungerGrant(false,"Only the game host can grant items.");
        var me=PLAYERS.get(localPlayerId());
        if(me==null||!me.alive)return new HungerGrant(false,"Spectators cannot receive items.");
        var model=HungerArsenal.grantModel(name,hungerTraining);
        if(model==null)return new HungerGrant(false,"Choose a unique model from /hgmap models; new models enter the next normal round.");
        int slot=-1;
        if(hungerTraining){slot=me.selectedSlot;}
        else{
            for(int i=0;i<9;i++)if(me.hotbar[i].equals(model.id())&&me.hotbarCounts[i]<model.maxStack()){slot=i;break;}
            if(slot<0)for(int i=0;i<9;i++)if(me.hotbarCounts[i]<=0||me.hotbar[i].equals("EMPTY")){slot=i;break;}
        }
        if(slot<0)return new HungerGrant(false,"Your virtual hotbar is full.");
        me.put(slot,model.id(),model.maxStack());
        if(!soloTest)publishNetSnapshot(snapshot());
        return new HungerGrant(true,"Granted "+model.name()+" in "+(hungerTraining?"training":"virtual hotbar")+" slot "+(slot+1)+".");
    }
    public static synchronized int grantHungerItem(String name,net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
        var result=grantHungerItem(name);source.sendFeedback(Component.literal((result.ok()?"§a":"§c")+result.message()));return result.ok()?1:0;
    }
    public static synchronized int equipHungerTraining(String name,net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
        if(!hungerTraining())return 0;
        var model=HungerArsenal.roundModels().stream().filter(m->m.name().equalsIgnoreCase(name)||m.id().equalsIgnoreCase(name)).findFirst().orElse(null);
        var me=PLAYERS.get(localPlayerId());
        if(model==null||me==null){source.sendFeedback(Component.literal("§cUnknown arsenal model. Check /hgmap models."));return 0;}
        me.put(me.selectedSlot,model.id(),model.maxStack());me.select(me.selectedSlot);
        source.sendFeedback(Component.literal("§aEquipped "+model.name()+" in training slot "+(me.selectedSlot+1)+"."));return 1;
    }
    public static synchronized int setTrainingVitals(boolean mannequin,int health,int shield,net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
        if(!hungerTraining()||!PartyGamesClient.authorizedDeveloper())return 0;
        var p=PLAYERS.get(mannequin?TRAINING_TARGET:localPlayerId());if(p==null)return 0;
        p.health=Math.max(1,Math.min(20,health));p.shield=Math.max(0,Math.min(20,shield));p.alive=true;p.trainingResetTicks=0;p.cancelConsumption();
        source.sendFeedback(Component.literal("§a"+(mannequin?"Mannequin":"Your training")+" vitals: "+p.health+" health, "+p.shield+" shield."));
        return 1;
    }
    static synchronized int setTrainingShooter(String name,net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
        if(!hungerTraining()||!PartyGamesClient.authorizedDeveloper())return 0;
        if("off".equalsIgnoreCase(name)){trainingShooter="";var mannequin=PLAYERS.get(TRAINING_TARGET);if(mannequin!=null)mannequin.put(0,"EMPTY",0);source.sendFeedback(Component.literal("§aTraining mannequin stopped shooting."));return 1;}
        var gun=HungerArsenal.roundModels().stream().filter(m->m.type()==HungerArsenal.Type.GUN&&(name.isBlank()||m.name().equalsIgnoreCase(name)||m.id().equalsIgnoreCase(name))).findFirst().orElse(null);
        if(gun==null){source.sendFeedback(Component.literal("§cRegister a virtual gun or choose one from /hgmap models."));return 0;}
        trainingShooter=gun.id();var mannequin=PLAYERS.get(TRAINING_TARGET);if(mannequin!=null)mannequin.put(0,gun.id(),1);
        source.sendFeedback(Component.literal("§aTraining mannequin shooting with "+gun.name()+". Use /hgmap mannequin stopshoot or revive."));return 1;
    }
    private static void tickTrainingShooter(){
        if(trainingShooter.isBlank()||projectiles.size()>=40)return;
        var bot=PLAYERS.get(TRAINING_TARGET);var me=PLAYERS.get(localPlayerId());var gun=HungerArsenal.roundModel(trainingShooter);
        if(bot==null||me==null||!me.alive||bot.health<=0||bot.weaponCooldown>0||gun==null)return;
        var from=hungerPosition(bot);var to=hungerPosition(me);if(from==null||to==null||from.distanceToSqr(to)>gun.range()*gun.range()||from.distanceToSqr(to)<.01||blockedHungerRay(from,to))return;
        bot.cooldown(Math.max(20,gun.cooldownTicks()));
        projectiles.add(new Projectile(bot.id,gun.id(),from,to.subtract(from).normalize().scale(1.6),0,0));
    }
    private static void stopTraining(){
        HungerGroundLoot.clear();
        trainingShooter="";
        active=false;hungerTraining=false;trainingLevel=null;projectiles.clear();explosions.clear();PLAYERS.clear();
        winner="";status="Training ended.";restoreHiddenPlayers();
    }
    public static synchronized int removeHungerMannequin(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
        if(!hungerTraining())return 0;
        stopTraining();source.sendFeedback(Component.literal("§aTraining mannequin removed."));return 1;
    }
    public static synchronized int killHungerTestSubject(String name,net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
        if(!PartyGamesClient.authorizedDeveloper()||!active||game!=Game.HUNGER_GAMES||(!soloTest&&!netHost()))return 0;
        PlayerState target=PLAYERS.values().stream().filter(p->p.alive&&!p.id.equals(localPlayerId())&&p.name.equalsIgnoreCase(name)).findFirst().orElse(null);
        var actor=PLAYERS.get(localPlayerId());
        if(target==null||actor==null){source.sendFeedback(Component.literal("§cChoose a living registered test player or Practice Bot."));return 0;}
        hungerDamage(actor,target,100);checkWin();
        if(!soloTest)publishNetSnapshot(snapshot());
        return 1;
    }
    /** Prefer a real direct damage event; practice swings cover PvP-disabled servers. */
    public static synchronized void confirmedPotatoHit(net.minecraft.world.entity.Entity causing,net.minecraft.world.entity.Entity direct,net.minecraft.world.entity.Entity damaged){
        if(!canObserveExternalPotatoCarrier()||causing!=direct||causing!=potatoCarrierEntity()||
            !(damaged instanceof net.minecraft.world.entity.player.Player victim))return;
        passObservedPotato(victim);
    }
    private static boolean canObserveExternalPotatoCarrier(){
        return HotPotatoPunchPolicy.externalObservation(active&&game==Game.HOT_POTATO,soloTest||netHost(),potatoHolder);
    }
    private static void passObservedPotato(net.minecraft.world.entity.player.Player victim){
        var target=PLAYERS.values().stream().filter(p->p.alive&&matchEntity(p)==victim).findFirst().orElse(null);
        if(target==null||target.id.equals(potatoHolder))return;
        JsonObject data=new JsonObject();data.addProperty("action","hitpass");data.addProperty("target",target.id);receiveAction(potatoHolder,data);
    }
    /** A server-broadcast main-hand swing is required. Never transfer from mere proximity. */
    public static synchronized void observedPotatoSwing(net.minecraft.world.entity.Entity swinger){
        if(!canObserveExternalPotatoCarrier()||swinger!=potatoCarrierEntity())return;
        pendingPotatoSwing=potatoHolder;pendingPotatoSwingTicks=HotPotatoPunchPolicy.RETRY_TICKS;
        tryObservedPotatoSwing();
    }
    private static void tickPotatoSwing(){
        if(pendingPotatoSwingTicks<=0)return;
        if(!canObserveExternalPotatoCarrier()||!pendingPotatoSwing.equals(potatoHolder)){pendingPotatoSwing="";pendingPotatoSwingTicks=0;return;}
        pendingPotatoSwingTicks--;
        tryObservedPotatoSwing();
        if(pendingPotatoSwingTicks<=0)pendingPotatoSwing="";
    }
    private static void tryObservedPotatoSwing(){
        var c=Minecraft.getInstance();var carrier=potatoCarrierEntity();
        if(c.level==null||carrier==null||!canObserveExternalPotatoCarrier()||!pendingPotatoSwing.equals(potatoHolder))return;
        var eye=carrier.getEyePosition(1f);
        double yaw=Math.toRadians(carrier.getYHeadRot()),pitch=Math.toRadians(carrier.getXRot());
        var dir=new net.minecraft.world.phys.Vec3(-Math.sin(yaw)*Math.cos(pitch),-Math.sin(pitch),Math.cos(yaw)*Math.cos(pitch));
        var end=eye.add(dir.scale(HotPotatoPunchPolicy.REACH));
        var block=c.level.clip(new net.minecraft.world.level.ClipContext(eye,end,net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,carrier));
        if(block.getType()!=net.minecraft.world.phys.HitResult.Type.MISS)end=block.getLocation();
        double best=eye.distanceToSqr(end)+1e-6;
        net.minecraft.world.entity.player.Player target=null;
        // Include bystanders in the ray so a closer unregistered player prevents a false pass.
        for(var candidate:c.level.players()){
            if(candidate==carrier||candidate.isSpectator()||!candidate.isAlive())continue;
            var bounds=candidate.getBoundingBox().inflate(HotPotatoPunchPolicy.AIM_PADDING);
            var hit=bounds.contains(eye)?java.util.Optional.of(eye):bounds.clip(eye,end);
            if(hit.isEmpty())continue;
            double d=eye.distanceToSqr(hit.get());
            if(d<best){best=d;target=candidate;}
        }
        if(target!=null){
            // One animation can produce at most one attempt. A subsequent real damage
            // packet also checks the current holder, so it cannot bounce TNT back twice.
            pendingPotatoSwing="";pendingPotatoSwingTicks=0;passObservedPotato(target);
        }
    }

    private static final double AMONG_KILL_RANGE_SQ=16.0;
    private static net.minecraft.world.phys.Vec3 amongFeet(PlayerState member){
        if(member==null)return null;
        if(member.id.startsWith("practice-bot")){
            return soloTest&&member.botPositionSet?new net.minecraft.world.phys.Vec3(member.botX,member.botY,member.botZ):null;
        }
        var entity=matchEntity(member);return entity==null?null:entity.position();
    }
    private static boolean canAmongKill(PlayerState impostor,PlayerState target){
        if(!active||game!=Game.AMONG_US||meetingActive||amongUsCountdownTicks>0||impostor==null||target==null||impostor==target||
            !impostor.alive||!"IMPOSTOR".equals(impostor.role)||!target.alive||!"CREWMATE".equals(target.role))return false;
        var from=amongFeet(impostor);var to=amongFeet(target);
        if(from==null||to==null||from.distanceToSqr(to)>AMONG_KILL_RANGE_SQ)return false;
        var client=Minecraft.getInstance();var actor=matchEntity(impostor);
        if(client.level==null||actor==null)return false;
        // Hologram suits are not entities; use their real-world anchor. No kills through solid walls.
        var ray=client.level.clip(new net.minecraft.world.level.ClipContext(actor.getEyePosition(1f),to.add(0,1.0,0),
            net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,actor));
        return ray.getType()==net.minecraft.world.phys.HitResult.Type.MISS;
    }
    private static PlayerState chooseAmongKill(PlayerState me,boolean aimedOnly){
        var client=Minecraft.getInstance();if(client.player==null||client.level==null||me==null)return null;
        var eye=client.player.getEyePosition(1f);var look=client.player.getLookAngle();
        PlayerState nearest=null,aimed=null;double nearestSq=Double.POSITIVE_INFINITY,aimedDist=Double.POSITIVE_INFINITY;
        for(PlayerState candidate:PLAYERS.values()){
            if(!canAmongKill(me,candidate))continue;
            var foot=amongFeet(candidate);if(foot==null)continue;
            // Native hit is optional because suit proxies are client-only and real players are invisible.
            if(client.hitResult instanceof EntityHitResult hit&&matchEntity(candidate)==hit.getEntity())return candidate;
            double distance=client.player.position().distanceToSqr(foot);
            if(distance<nearestSq){nearest=candidate;nearestSq=distance;}
            var offset=foot.add(0,1.0,0).subtract(eye);
            double projection=offset.dot(look);
            if(projection>0&&projection<aimedDist&&offset.subtract(look.scale(projection)).lengthSqr()<=.85){
                aimed=candidate;aimedDist=projection;
            }
        }
        return aimed!=null?aimed:aimedOnly?null:nearest;
    }
    private static boolean queueAmongKill(PlayerState target,boolean feedback){
        var client=Minecraft.getInstance();var me=PLAYERS.get(localPlayerId());
        if(worldActionCooldown>0||me==null||!me.alive||!"IMPOSTOR".equals(me.role))return false;
        if(!canAmongKill(me,target)){
            if(feedback&&client.player!=null)client.player.sendSystemMessage(Component.literal("§eNo living crewmate in kill range (4 blocks)."));
            return false;
        }
        // Send only the matched participant id; relay host rechecks actual positions and role.
        requestAction("kill",target.id);worldActionCooldown=12;return true;
    }
    static synchronized boolean killAmongFromMenu(String targetId){
        var me=PLAYERS.get(localPlayerId());
        var target=targetId==null||targetId.isBlank()?chooseAmongKill(me,false):PLAYERS.get(targetId);
        return queueAmongKill(target,true);
    }
    static synchronized void amongKillInput(Minecraft client){
        if(!active||game!=Game.AMONG_US||!PLAYERS.containsKey(localPlayerId()))return;
        // START_CLIENT_TICK occurs BEFORE vanilla Q handling. Always consume the in-game
        // drop binding so even crewmates/spectators cannot accidentally drop a server item.
        while(client.options.keyDrop.consumeClick()){
            if(client.gui.screen()!=null||client.player==null||client.level==null||meetingActive||amongUsCountdownTicks>0)continue;
            var me=PLAYERS.get(localPlayerId());if(me==null||!me.alive||!"IMPOSTOR".equals(me.role))continue;
            queueAmongKill(chooseAmongKill(me,false),true);
        }
    }

    private static void handleWorldInteractions() {
        Minecraft client=Minecraft.getInstance();if(client.player==null||client.level==null||client.gui.screen()!=null)return;
        String local=localPlayerId();
        if(game==Game.AMONG_US&&active&&(client.options.keyAttack.isDown()||client.options.keyUse.isDown())&&worldActionCooldown==0){
            PlayerState me=PLAYERS.get(local);
            if(me!=null&&!meetingActive&&"CREWMATE".equals(me.role)&&botAwaitingPlacement.isEmpty()){
                var eye=client.player.getEyePosition(1f);var ray=client.player.getLookAngle();
                double best=5.0;int closest=-1;
                if(client.hitResult!=null&&client.hitResult.getType()!=net.minecraft.world.phys.HitResult.Type.MISS)
                    best=Math.min(best,eye.distanceToSqr(client.hitResult.getLocation())>25?5:Math.sqrt(eye.distanceToSqr(client.hitResult.getLocation()))+.25);
                for(int i=0;i<mapTasks.size();i++){
                    var model=mapTaskModel(i);if(!model.custom()||taskCompleted(local,i))continue;
                    var pos=mapTasks.get(i);
                    var offset=new net.minecraft.world.phys.Vec3(pos.x()+.5+model.x(),pos.y()+.5+model.y(),pos.z()+.5+model.z()).subtract(eye);
                    double d=offset.dot(ray);
                    if(d>0&&d<best&&offset.subtract(ray.scale(d)).lengthSqr()<.36){closest=i;best=d;}
                }
                if(closest>=0){client.gui.setScreen(new PartyTaskScreen(closest));worldActionCooldown=15;return;}
            }
            if(client.hitResult instanceof net.minecraft.world.phys.BlockHitResult block){
                var pos=block.getBlockPos();
                if (!botAwaitingPlacement.isEmpty() && client.options.keyUse.isDown()) {
                    PlayerState bot = PLAYERS.get(botAwaitingPlacement);
                    if (block.getType()!=net.minecraft.world.phys.HitResult.Type.BLOCK || block.getDirection()!=net.minecraft.core.Direction.UP) return;
                    if (bot != null && bot.alive) { var place = pos.relative(block.getDirection()); bot.botX = place.getX()+0.5; bot.botY = place.getY(); bot.botZ = place.getZ()+0.5; bot.botPositionSet = true; note(bot.name + " was manually placed."); }
                    botAwaitingPlacement = ""; worldActionCooldown = 12; return;
                }
                if(me!=null&&me.alive&&mapMeetingButton!=null&&Math.abs(pos.getX()-mapMeetingButton.x())<=1&&pos.getY()==mapMeetingButton.y()&&Math.abs(pos.getZ()-mapMeetingButton.z())<=1){
                    requestAction("report",null);worldActionCooldown=15;
                }else if(me!=null&&me.alive&&mapLightsSwitch!=null&&Math.abs(pos.getX()-mapLightsSwitch.x())<=1&&pos.getY()>=mapLightsSwitch.y()&&pos.getY()<=mapLightsSwitch.y()+2&&pos.getZ()==mapLightsSwitch.z()&&lightsDisrupted()){
                    if(canUseLightsPanel(round,lightsCycle)){openLightsPanel();worldActionCooldown=15;}
                }else if(me!=null&&"CREWMATE".equals(me.role)){
                    int nearestTask=-1;double nearestTaskDistance=Double.MAX_VALUE;
                    for(int i=0;i<mapTasks.size();i++){
                        if(taskCompleted(local,i))continue;
                        PartyMapEditor.Point point=mapTasks.get(i);
                        double tx=point.x()+0.5-(pos.getX()+0.5),ty=point.y()-(pos.getY()),tz=point.z()+0.5-(pos.getZ()+0.5);
                        double distance=tx*tx+ty*ty+tz*tz;
                        if(distance<nearestTaskDistance){nearestTaskDistance=distance;nearestTask=i;}
                    }
                    if(nearestTask>=0){
                        PartyMapEditor.Point target=mapTasks.get(nearestTask);
                        double px=target.x()+0.5-client.player.getX(),py=target.y()+0.5-client.player.getY(),pz=target.z()+0.5-client.player.getZ();
                        boolean lookingAtTask=nearestTaskDistance<=9.0;
                        boolean closeEnough=px*px+py*py+pz*pz<=25.0;
                        if(lookingAtTask&&closeEnough){client.gui.setScreen(new PartyTaskScreen(nearestTask));worldActionCooldown=15;}
                    }
                }
            }
            if(me!=null&&me.alive&&"IMPOSTOR".equals(me.role)&&worldActionCooldown==0)
                queueAmongKill(chooseAmongKill(me,true),false);
        }
        // Hot Potato passes on a direct punch input, even when the server has PvP damage disabled.
    }


    /** Fabric's actual entity attack callback, not walking or standing nearby. */
    public static synchronized void onPlayerPunch(net.minecraft.world.entity.player.Player attacker,net.minecraft.world.entity.Entity target){
        var client=Minecraft.getInstance();
        if(hungerTraining||!active||attacker!=client.player||!(target instanceof net.minecraft.world.entity.player.Player victim)||worldActionCooldown>0)return;
        String id=game==Game.HOT_POTATO?PLAYERS.values().stream().filter(p->matchEntity(p)==victim).map(p->p.id).findFirst().orElse(""):playerIdForName(victim.getName().getString());
        if(id.isBlank()||id.equals(localPlayerId()))return;
        if(game==Game.HOT_POTATO&&localPlayerId().equals(potatoHolder)){
            worldActionCooldown=6;requestAction("hitpass",id);
        }
    }

    private static void applyPotatoGlow() {
        Minecraft client = Minecraft.getInstance();
        if(client.level!=potatoGlowLevel){originalPotatoGlow.clear();potatoGlowLevel=client.level;}
        if (client.level == null) return;
        Set<UUID> glowingNow = new LinkedHashSet<>();
        var carrier=potatoCarrierEntity();
        if(carrier!=null){
            UUID id=carrier.getUUID();
            originalPotatoGlow.putIfAbsent(id,carrier.isCurrentlyGlowing());
            carrier.setGlowingTag(true);
            glowingNow.add(id);
        }
        for (var entry : new ArrayList<>(originalPotatoGlow.entrySet())) {
            if (glowingNow.contains(entry.getKey())) continue;
            for (var entity : client.level.players()) {
                if (entity.getUUID().equals(entry.getKey())) {
                    entity.setGlowingTag(entry.getValue());
                    break;
                }
            }
            originalPotatoGlow.remove(entry.getKey());
        }
    }

    private static void removeDisconnectedPlayers() {
        var connection=Minecraft.getInstance().getConnection();if(connection==null)return;
        Set<String> online=new LinkedHashSet<>();
        for(var info:connection.getOnlinePlayers())online.add(info.getProfile().name().toLowerCase(java.util.Locale.ROOT));
        for(PlayerState p:new ArrayList<>(PLAYERS.values())){
            if(p.id.startsWith("practice-bot")||p.id.equals(localPlayerId()))continue;
            if(!online.contains(p.name.toLowerCase(java.util.Locale.ROOT))){
                PLAYERS.remove(p.id);outOfBoundsTicks.remove(p.id);note(p.name+" left the server and was removed from the game.");
            }
        }
        checkWin();
    }

    private static void drawTaskTrail() {
        Minecraft client=Minecraft.getInstance();if(client.player==null||client.level==null||taskTrailCooldown-->0)return;taskTrailCooldown=4;
        PlayerState me=PLAYERS.get(localPlayerId());if(me==null||(!"CREWMATE".equals(me.role)&&!(me.alive&&"IMPOSTOR".equals(me.role))))return;
        PartyMapEditor.Point target=null;double best=Double.MAX_VALUE;
        for(int i=0;i<mapTasks.size();i++){if(taskCompleted(localPlayerId(),i))continue;PartyMapEditor.Point q=mapTasks.get(i);
            double dx=q.x()+0.5-client.player.getX(),dy=q.y()+0.5-client.player.getY(),dz=q.z()+0.5-client.player.getZ();
            double d=dx*dx+dy*dy+dz*dz;if(d<best){best=d;target=q;}}
        if(target==null)return;
        double sx=client.player.getX(),sy=client.player.getY()+0.8,sz=client.player.getZ();
        double dx=target.x()+0.5-sx,dy=target.y()+0.5-sy,dz=target.z()+0.5-sz;
        int count=Math.min(18,Math.max(4,(int)(Math.sqrt(best)/1.5)));
        for(int i=1;i<count;i++){double t=i/(double)count;client.level.addParticle(ParticleTypes.HAPPY_VILLAGER,sx+dx*t,sy+dy*t,sz+dz*t,0,0,0);}
    }
    private static void enforceMapBoundary() {
        if((game!=Game.AMONG_US&&game!=Game.HIDE_AND_SEEK)||mapArea.isEmpty())return;
        Minecraft client=Minecraft.getInstance();if(client.level==null)return;
        Set<Long> playableColumns=new LinkedHashSet<>();
        for(PartyMapEditor.Point point:mapArea)playableColumns.add(((long)point.x()<<32)^(point.z()&0xffffffffL));
        for(PlayerState player:new ArrayList<>(PLAYERS.values())){
            if(!player.alive||player.id.startsWith("practice-bot"))continue;
            var entity=matchEntity(player);
            if(entity==null)continue;var pos=entity.blockPosition();
            long column=((long)pos.getX()<<32)^(pos.getZ()&0xffffffffL);
            if(playableColumns.contains(column)){outOfBoundsTicks.remove(player.id);continue;}
            int ticks=outOfBoundsTicks.getOrDefault(player.id,0)+1;outOfBoundsTicks.put(player.id,ticks);
            if(player.id.equals(localPlayerId())&&ticks%20==0)client.player.sendSystemMessage(Component.literal("§cRETURN TO THE PLAY AREA — "+Math.max(0,5-ticks/20)+"s"));
            if(ticks==1)note(player.name+" left the playable area. Return within 5 seconds or be removed.");
            if(ticks>=100){PLAYERS.remove(player.id);outOfBoundsTicks.remove(player.id);note(player.name+" left the playable area and was removed from the game.");}
        }
        checkWin();
    }
    private static void sendTaskAction(int index) {
        Minecraft client=Minecraft.getInstance();
        JsonObject data=new JsonObject();data.addProperty("action","task");data.addProperty("taskIndex",index);
        data.addProperty("playerX",client.player.getX());data.addProperty("playerY",client.player.getY());data.addProperty("playerZ",client.player.getZ());
        if(soloTest||netHost())receiveAction(localPlayerId(),data);
        else PartyGamesRelayClient.sendMinigameTaskAction(index,client.player.getX(),client.player.getY(),client.player.getZ());
    }

    static synchronized net.minecraft.world.entity.player.Player matchEntity(PlayerState member) {
        var client = Minecraft.getInstance();
        if (client.level == null || member.id.startsWith("practice-bot")) return null;
        if (member.id.equals(localPlayerId())) return client.player;
        String uuid = member.id.startsWith("server:") ? member.id.substring(7) : "";
        if (uuid.isBlank()) for (var p : netPlayers()) {
            if (member.id.equals(p.id())) { uuid = p.uuid(); break; }
        }
        for (var entity : client.level.players()) {
            if (uuid != null && !uuid.isBlank() ? entity.getUUID().toString().equalsIgnoreCase(uuid)
                    : entity.getGameProfile().name().equalsIgnoreCase(member.name)) return entity;
        }
        return null;
    }

    private static void applyHideVisibility() {
        var client = Minecraft.getInstance();
        if (client.level == null || !active || (game==Game.MURDER_MYSTERY&&!mysteryRoomActive()) || (game != Game.HIDE_AND_SEEK && game != Game.AMONG_US && game != Game.MURDER_MYSTERY && game != Game.HUNGER_GAMES)) {
            restoreHiddenPlayers();
            return;
        }
        var viewer = PLAYERS.get(localPlayerId());
        var hidden = new java.util.HashSet<net.minecraft.world.entity.player.Player>();
        for (PlayerState member : PLAYERS.values()) {
            boolean hide = switch (game) {
                case MURDER_MYSTERY -> !member.alive;
                case AMONG_US -> true;
                case HIDE_AND_SEEK -> "HIDER".equals(member.role) && !member.ready;
                case HUNGER_GAMES -> !member.alive&&!(hungerTraining&&member.id.equals(localPlayerId()));
                default -> false;
            };
            if (!hide) continue;
            var entity = matchEntity(member);
            if (entity == null) continue;
            hidden.add(entity);
            originalInvisibility.putIfAbsent(entity,entity.isInvisible());
            entity.setInvisible(true);
        }
        originalInvisibility.entrySet().removeIf(entry -> {
            if (hidden.contains(entry.getKey())) return false;
            entry.getKey().setInvisible(entry.getValue());
            return true;
        });
    }

    private static void restoreHiddenPlayers() {
        originalInvisibility.forEach((entity, invisible) -> entity.setInvisible(invisible));
        originalInvisibility.clear();
    }

    private static void tagNearbyPlayers() {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null) return;
        PlayerState seeker = PLAYERS.values().stream().filter(p -> p.alive && "SEEKER".equals(p.role)).findFirst().orElse(null);
        if (seeker == null) return;
        var seekerEntity = client.level.players().stream()
            .filter(p -> p.getName().getString().equals(seeker.name)).findFirst().orElse(null);
        if (seekerEntity == null) return;
        for (PlayerState hider : PLAYERS.values()) {
            if (!hider.alive || !"HIDER".equals(hider.role)) continue;
            var target = client.level.players().stream()
                .filter(p -> p.getName().getString().equals(hider.name)).findFirst().orElse(null);
            if (target != null && seekerEntity.distanceToSqr(target) <= 9.0) {
                hider.alive = false; hider.ready = true;
                note(seeker.name + " tagged " + hider.name + "!");
            }
        }
    }

    private static void playHungerCountdownDing(int number) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null) return;
        var soundId = Identifier.fromNamespaceAndPath("minecraft", "block.note_block.bell");
        var sound = net.minecraft.sounds.SoundEvent.createVariableRangeEvent(soundId);
        float pitch = number == 0 ? 1.65F : number == 1 ? 1.22F : number == 2 ? 1.0F : .85F;
        client.getSoundManager().play(
            net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(sound, 2.0F, pitch));
    }

    private static void playHungerCannon(PlayerState eliminated) {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null) return;
        var entity = client.level.players().stream()
            .filter(player -> player.getName().getString().equals(eliminated.name))
            .findFirst().orElse(null);
        if (entity == null) {
            var sound=net.minecraft.sounds.SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath("minecraft","entity.generic.explode"));
            client.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(sound, 0.73F, 1.0F));
            return;
        }
        double x = entity.getX(), y = entity.getY() + 1.0, z = entity.getZ();
        client.level.addParticle(ParticleTypes.EXPLOSION_EMITTER, x, y, z, 0, 0, 0);
        for (int i = 0; i < 18; i++) {
            double angle = RANDOM.nextDouble() * Math.PI * 2.0;
            double radius = 0.4 + RANDOM.nextDouble();
            client.level.addParticle(ParticleTypes.CLOUD,
                x + Math.cos(angle) * radius, y + RANDOM.nextDouble(),
                z + Math.sin(angle) * radius,
                (RANDOM.nextDouble() - 0.5) * 0.2, 0.06,
                (RANDOM.nextDouble() - 0.5) * 0.2);
        }
        var soundId = Identifier.fromNamespaceAndPath("minecraft", "entity.generic.explode");
        var sound = net.minecraft.sounds.SoundEvent.createVariableRangeEvent(soundId);
        client.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(sound, 0.73F, 1.0F));
    }

    private static void playPotatoExplosion(PlayerState exploded) {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null) return;
        var entity = client.level.players().stream()
            .filter(player -> player.getName().getString().equals(exploded.name))
            .findFirst().orElse(null);
        if (entity == null) return;
        double x = entity.getX(), y = entity.getY() + 1.0, z = entity.getZ();
        client.level.addParticle(ParticleTypes.EXPLOSION_EMITTER, x, y, z, 0, 0, 0);
        for (int i = 0; i < 28; i++) {
            double angle = RANDOM.nextDouble() * Math.PI * 2.0;
            double radius = 0.5 + RANDOM.nextDouble() * 1.5;
            client.level.addParticle(ParticleTypes.FIREWORK,
                x + Math.cos(angle) * radius, y + RANDOM.nextDouble() * 1.8,
                z + Math.sin(angle) * radius,
                (RANDOM.nextDouble() - 0.5) * 0.15, 0.04 + RANDOM.nextDouble() * 0.12,
                (RANDOM.nextDouble() - 0.5) * 0.15);
        }
        var soundId = Identifier.fromNamespaceAndPath("minecraft", "entity.firework_rocket.large_blast");
        var sound = net.minecraft.sounds.SoundEvent.createVariableRangeEvent(soundId);
        client.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(sound, 1.0F, 1.0F));
    }

    private static void choosePotatoHolder() {
        List<PlayerState> alive = PLAYERS.values().stream().filter(p -> p.alive).toList();
        if (alive.size() <= 1) { finishByRemaining(); return; }
        PlayerState next = alive.get(RANDOM.nextInt(alive.size()));
        potatoHolder = next.id; potatoTicks = 20 * 20;pendingPotatoSwing="";pendingPotatoSwingTicks=0;
        note(next.name + " received the potato!");
    }

    /** Remove a party member cleanly when their relay connection closes. */
    public static synchronized void handlePlayerDisconnect(String playerId) {
        if (hungerTraining || !active || playerId == null || playerId.isBlank()) return;
        PlayerState removed = PLAYERS.remove(playerId);
        if (removed == null) return;
        note(removed.name + " disconnected from the minigame.");
        if (game == Game.ROCK_PAPER_SCISSORS
            && (playerId.equals(rpsPlayerA) || playerId.equals(rpsPlayerB))) {
            String survivorId = playerId.equals(rpsPlayerA) ? rpsPlayerB : rpsPlayerA;
            PlayerState survivor = PLAYERS.get(survivorId);
            end(survivor == null ? "ROUND ENDED — player disconnected."
                : survivor.name + " WINS BY FORFEIT!");
            return;
        }
        if (game == Game.HIDE_AND_SEEK && "SEEKER".equals(removed.role)) {
            PlayerState replacement = PLAYERS.values().stream().filter(p -> p.alive).findFirst().orElse(null);
            if (replacement != null) {
                replacement.role = "SEEKER";
                note(replacement.name + " became the new seeker.");
            }
        }
        if (game == Game.HOT_POTATO && playerId.equals(potatoHolder)) choosePotatoHolder();
        if (active) checkWin();
        if (netHost() && !soloTest)
            publishNetSnapshot(snapshot());
    }

    private static boolean soloArenaPreview(){return soloTest&&PLAYERS.size()==1&&(game==Game.AMONG_US||game==Game.MURDER_MYSTERY||game==Game.HIDE_AND_SEEK);}
    private static void checkWin() {
        if (!active||hungerTraining||soloArenaPreview() || (game==Game.AMONG_US&&meetingActive) || (game == Game.HUNGER_GAMES && hungerCountdownTicks > 0)) return;
        if(game==Game.HUNGER_GAMES&&hungerDuos&&(soloTest||netHost()))resolveHungerTeamWipes();
        long alive = PLAYERS.values().stream().filter(p -> p.alive).count();
        if(game==Game.MURDER_MYSTERY){
            if(PLAYERS.values().stream().noneMatch(p->p.alive&&"KILLER".equals(p.role)))end("INNOCENTS WIN");
            else if(alive<=1)end("KILLER WINS");
            return;
        }
        if(game==Game.HUNGER_GAMES&&hungerDuos){
            if(PLAYERS.values().stream().filter(p->p.alive).map(p->p.hungerTeam).distinct().count()<=1)finishByRemaining();
            return;
        }
        if (alive <= 1&&game!=Game.AMONG_US) finishByRemaining();
        if (game == Game.AMONG_US) {
            long impostors = PLAYERS.values().stream().filter(p -> p.alive && "IMPOSTOR".equals(p.role)).count();
            long crew = PLAYERS.values().stream().filter(p -> p.alive && "CREWMATE".equals(p.role)).count();
            if (impostors == 0) end("CREWMATES WIN — impostor ejected!");
            else if (AmongRoundRules.impostorsWin(impostors,crew,soloTest)) end("IMPOSTOR WINS!");
        }
    }

    private static void finishByRemaining() {
        List<PlayerState> alive = PLAYERS.values().stream().filter(p -> p.alive).toList();
        if(game==Game.HUNGER_GAMES&&hungerDuos&&!alive.isEmpty()){
            var champ=alive.get(0);String mates=PLAYERS.values().stream().filter(p->hungerAllies(champ,p)).map(p->p.name).reduce((a,b)->a+" & "+b).orElse("");
            end(champ.name+" WINS"+(mates.isBlank()?"!":" WITH "+mates+"!"));return;
        }
        end(alive.isEmpty() ? "ROUND DRAW!" : alive.get(0).name + " WINS!");
    }
    // Record completed real party games only; cancelled rounds and training do not count.
    private static int profileHumanParticipants;
    private static void recordProfileResult(String session, String result) {
        if (soloTest || hungerTraining || game==null || session.isBlank() ||
                !netConnected() || profileHumanParticipants<2) return;
        PlayerState me=PLAYERS.get(localPlayerId());
        if(me==null)return;
        if(game==Game.ROCK_PAPER_SCISSORS&&!me.id.equals(rpsPlayerA)&&!me.id.equals(rpsPlayerB))return;
        boolean draw=result.equals("ROUND DRAW!")||result.equals("ROCK PAPER SCISSORS DRAW!");
        boolean win=false,recognized=draw;
        if(game==Game.AMONG_US){
            if(result.startsWith("CREWMATES WIN")){recognized=true;win="CREWMATE".equals(me.role);}
            else if(result.startsWith("IMPOSTOR WINS")){recognized=true;win="IMPOSTOR".equals(me.role);}
        }else if(game==Game.MURDER_MYSTERY){
            if(result.startsWith("INNOCENTS WIN")){recognized=true;win=!"KILLER".equals(me.role);}
            else if(result.startsWith("KILLER WINS")){recognized=true;win="KILLER".equals(me.role);}
        }
        if(!recognized && !result.isBlank()){
            PlayerState champ=PLAYERS.values().stream().filter(p->result.startsWith(p.name+" WINS")).findFirst().orElse(null);
            if(champ!=null){recognized=true;win=me.id.equals(champ.id)||(game==Game.HUNGER_GAMES&&hungerAllies(champ,me));}
        }
        if(recognized)PartyProfileStats.record(game.name(),session+":"+round,win,game==Game.HUNGER_GAMES?me.eliminations:0);
    }
    private static void end(String result) {
        HungerGroundLoot.clear();
        if(hungerTraining){stopTraining();return;}
        if(active)recordProfileResult(snapshotSession,result);
        resultUntil=System.currentTimeMillis()+(game==Game.AMONG_US?8200:6000);
        restoreHiddenPlayers();
        active = false; amongUsCountdownTicks=0;amongUsGoTicks=0;meetingActive=false;meetingResolved=false;meetingTicks=0;votes.clear();winner = result; status = result; note(result);
        if(game==Game.HUNGER_GAMES){restoreHiddenPlayers();pendingHungerWarp=true;winnerCelebrationTicks=20*12;projectiles.clear();}
        if (game == Game.HUNGER_GAMES && "GAME ENDED BY HOST".equals(result)) clearCancelledHungerMatch();
        if (netHost() && !soloTest) publishNetSnapshot(snapshot());
    }
    private static void celebrateHungerWinner(){
        if(winnerCelebrationTicks%5!=0)return;
        var c=Minecraft.getInstance();if(c.level==null)return;
        var champ=PLAYERS.values().stream().filter(p->winner.startsWith(p.name+" WINS")).findFirst().orElse(null);
        if(champ==null)return;
        var entity=c.level.players().stream().filter(p->p.getName().getString().equalsIgnoreCase(champ.name)).findFirst().orElse(null);
        if(entity!=null)for(int i=0;i<6;i++)c.level.addParticle(ParticleTypes.HAPPY_VILLAGER,entity.getX()+RANDOM.nextDouble()-.5,entity.getY()+RANDOM.nextDouble()*2,entity.getZ()+RANDOM.nextDouble()-.5,0,.05,0);
        BlockPos podium=HungerGamesMapManager.activeArena().podium();
        if(podium!=null)for(int i=0;i<8;i++)c.level.addParticle(ParticleTypes.FIREWORK,podium.getX()+.5,podium.getY()+1.6,podium.getZ()+.5,(RANDOM.nextDouble()-.5)*.8,RANDOM.nextDouble()*.6,(RANDOM.nextDouble()-.5)*.8);
    }

    private static void excludeClearedHungerRoster() {
        if (netHost()) {
            clearedLobby = netLobbyCode();
            skippedHungerMembers.clear();
            for (var member : netPlayers())
                if (!member.id().equals(netPlayerId())) skippedHungerMembers.add(member.id());
        }
        padPreviewUntil = 0;
    }

    private static void clearCancelledHungerMatch() {
        pendingHungerWarp=false;hungerGoTicks=0;
        waitingForPads = false;
        padPreviewUntil = 0;
        PartyGamesGameState.hideBingoHeadsForHunger = true;
        restoreHiddenPlayers();
        PLAYERS.clear();
        HUNGER_GAMES_SELECTION.clear();
        projectiles.clear();
        explosions.clear();
        hungerCountdownTicks = 0;
        winnerCelebrationTicks = 0;
        winner = "";
    }

    public static synchronized void endByHost(){
        if(!active)return;
        if(!soloTest&&!netHost())return;
        if (game == Game.HUNGER_GAMES && !hungerTraining) excludeClearedHungerRoster();
        end("GAME ENDED BY HOST");
    }
    static synchronized void dismissResult(){resultUntil=0;winner="";if(game==Game.HUNGER_GAMES)pendingHungerWarp=false;}
    public static synchronized void leaveGame(){
        if(hungerTraining){stopTraining();return;}
        if(active&&!soloTest&&!netHost()&&(game==Game.AMONG_US||game==Game.MURDER_MYSTERY||game==Game.HIDE_AND_SEEK||game==Game.HOT_POTATO||game==Game.ROCK_PAPER_SCISSORS)){
            leftArenaRound=round;leftArenaSession=lastSession;
            sendNetAction("leave_arena",Integer.toString(round));
        }
        if (game == Game.HUNGER_GAMES && active && !soloTest && !netHost()) {
            sendNetAction("leave_hunger", Integer.toString(round));
            leftHungerRound = round;
            leftHungerLobby = netLobbyCode();
        }
        if (game == Game.HUNGER_GAMES && !hungerTraining &&
                (!active || (!soloTest && !netHost()))) clearCancelledHungerMatch();
        if(soloTest||netHost())endByHost();
        else {active=false;restoreHiddenPlayers();status="You left the minigame.";}
        if(game==Game.HUNGER_GAMES){pendingHungerWarp=false;winnerCelebrationTicks=0;dismissResult();if(independentHungerRound&&HungerRelay.connected())HungerRelay.leave();}
    }
    private static void note(String message) { log.add(0,message); while(log.size()>8) log.remove(log.size()-1); }

    private static boolean meetingName(String name){return name!=null&&name.matches("[A-Za-z0-9_]{1,16}");}
    private static void beginMeetingTravel(){
        meetingTravelAge=0;meetingTravelGuests=List.of();meetingTravelCaller="";
        for(var participant:PLAYERS.values()){participant.fakeTaskIndex=-1;participant.fakeTaskTicks=0;}
        var reporter=PLAYERS.get(meetingReporter);
        if(soloTest||reporter==null||!meetingName(reporter.name)||Minecraft.getInstance().getCurrentServer()==null)return;
        meetingTravelCaller=reporter.name;
        meetingTravelGuests=PLAYERS.values().stream().filter(p->p.alive&&!p.id.equals(meetingReporter)&&!p.id.startsWith("practice-bot")&&meetingName(p.name)).map(p->p.name).distinct().sorted(String.CASE_INSENSITIVE_ORDER).toList();
        // Leave every player a separate request and acceptance window, then 30 seconds to vote.
        meetingTicks=MEETING_VOTE_TICKS+meetingTravelGuests.size()*MEETING_TRAVEL_SLOT+10;
    }
    private static void tickMeetingTravel(){
        if(soloTest||meetingResolved||!meetingTravelPending()||meetingTravelGuests.isEmpty()||Minecraft.getInstance().getCurrentServer()==null)return;
        int elapsed=meetingTravelAge++;int slot=elapsed/MEETING_TRAVEL_SLOT,phase=elapsed%MEETING_TRAVEL_SLOT;
        if(slot>=meetingTravelGuests.size())return;
        var self=PLAYERS.get(localPlayerId());var reporter=PLAYERS.get(meetingReporter);
        String guest=meetingTravelGuests.get(slot);
        if(self==null||!self.alive||reporter==null||!reporter.alive||!reporter.name.equalsIgnoreCase(meetingTravelCaller)||!meetingName(guest)||!meetingName(meetingTravelCaller))return;
        // Never act on an unrelated server user or an arbitrary name from a snapshot.
        if(PLAYERS.values().stream().noneMatch(p->p.alive&&!p.id.startsWith("practice-bot")&&p.name.equalsIgnoreCase(guest)))return;
        if(phase==AmongRoundRules.REQUEST_TICK&&self.name.equalsIgnoreCase(guest))sendServerCommand("tpa "+meetingTravelCaller);
        if(phase==MEETING_ACCEPT_DELAY&&self.id.equals(meetingReporter))sendServerCommand("tpaccept "+guest);
    }
    private static void sendServerCommand(String command) {
        Minecraft client=Minecraft.getInstance();
        if(client.player!=null&&client.player.connection!=null)client.player.connection.sendCommand(command.startsWith("/")?command.substring(1):command);
    }

    private static final String snapshotSession = UUID.randomUUID().toString();
    private static long outgoingSequence, lastSequence;
    private static String lastSession = "";
    public static synchronized JsonObject snapshot() {
        JsonObject out = new JsonObject();
        out.addProperty("game", game == null ? "" : game.name());
        out.addProperty("roundWarp",roundWarp);out.addProperty("roundRoom",roundRoom);
        if(game==Game.HOT_POTATO){out.addProperty("hotPotatoMapChosen",!activeMapName.isBlank());out.add("potatoKillFeed",HotPotatoKillFeed.snapshot());}
        out.addProperty("session", snapshotSession);
        out.addProperty("sequence", ++outgoingSequence);
        out.addProperty("hungerCountdownTicks", hungerCountdownTicks);
        out.addProperty("hungerDuos",hungerDuos);
        out.addProperty("waitingForPads", waitingForHungerPlayers());
        out.addProperty("amongUsCountdownTicks",amongUsCountdownTicks);
        out.addProperty("active", active); out.addProperty("status", status);
        out.addProperty("timer", timer); out.addProperty("winner", winner);
        out.addProperty("potatoHolder", potatoHolder); out.addProperty("potatoTicks", potatoTicks);
        out.addProperty("potatoPreviousHolder", potatoPreviousHolder);
        out.addProperty("meetingActive", meetingActive);out.addProperty("meetingFlashTicks",meetingFlashTicks);out.addProperty("meetingTicks",meetingTicks);
        out.addProperty("meetingResolved",meetingResolved);out.addProperty("meetingReporter",meetingReporter);out.addProperty("meetingEjected",meetingEjected);out.addProperty("meetingResult",meetingResult);out.addProperty("meetingTravelCaller",meetingTravelCaller);JsonArray meetingGuests=new JsonArray();meetingTravelGuests.forEach(meetingGuests::add);out.add("meetingTravelGuests",meetingGuests);
        out.addProperty("round",round);out.addProperty("mapName",activeMapName);
        if(mapMeetingButton!=null){JsonArray b=new JsonArray();b.add(mapMeetingButton.x());b.add(mapMeetingButton.y());b.add(mapMeetingButton.z());out.add("meetingButton",b);}
        out.addProperty("lightsSabotaged", lightsSabotaged); out.addProperty("sabotageTicks", sabotageTicks);
        if(game==Game.AMONG_US){out.addProperty("lightsMask",lightsMask);out.addProperty("lightsCycle",lightsCycle);}
        out.addProperty("rpsPlayerA", rpsPlayerA); out.addProperty("rpsPlayerB", rpsPlayerB); out.addProperty("rpsRound", rpsRound);
        JsonObject voteData = new JsonObject(); votes.forEach(voteData::addProperty); out.add("votes", voteData);
        JsonArray people = new JsonArray();
        for (PlayerState p : PLAYERS.values()) {
            JsonObject item = new JsonObject();
            item.addProperty("id",p.id); item.addProperty("name",p.name); item.addProperty("role",p.role);
            item.addProperty("alive",p.alive); item.addProperty("ready",p.ready); item.addProperty("tasksDone",p.tasksDone);
            item.addProperty("health",p.health);item.addProperty("shield",p.shield);item.addProperty("hungerTeam",p.hungerTeam);
            if(game==Game.HUNGER_GAMES){item.addProperty("hungerKnocked",p.hungerKnocked);item.addProperty("hungerBleedTicks",p.hungerBleedTicks);item.addProperty("hungerReviveTicks",p.hungerReviveTicks);item.addProperty("hungerReviveBy",p.hungerReviveBy);item.addProperty("hungerDownedBy",p.hungerDownedBy);}
            JsonArray slots=new JsonArray();for(String slot:p.hotbar)slots.add(slot);item.add("hotbar",slots);item.addProperty("selectedSlot",p.selectedSlot);
            JsonArray counts=new JsonArray();for(int count:p.hotbarCounts)counts.add(count);item.add("hotbarCounts",counts);
            item.addProperty("damageFlashTicks",p.damageFlashTicks);item.addProperty("lastDamage",p.lastDamage);
            item.addProperty("lastHealthDamage",p.lastHealthDamage);item.addProperty("lastShieldDamage",p.lastShieldDamage);item.addProperty("hitSerial",p.hitSerial);
            item.addProperty("hitX",p.hitX);item.addProperty("hitY",p.hitY);item.addProperty("hitZ",p.hitZ);
            item.addProperty("knockbackX",p.knockbackX);item.addProperty("knockbackZ",p.knockbackZ);
            item.addProperty("weaponCooldown",p.weaponCooldown);item.addProperty("weaponCooldownTotal",p.weaponCooldownTotal);
            item.addProperty("consumeRemaining",p.consumeRemaining);item.addProperty("consumeTotal",p.consumeTotal);
            item.addProperty("consumeSlot",p.consumeSlot);item.addProperty("consumingModel",p.consumingModel);
            if(game==Game.HUNGER_GAMES){HungerPowerups.write(p,item);item.addProperty("hungerEliminatedBy",p.hungerEliminatedBy);}
            item.addProperty("botPositionSet",p.botPositionSet);item.addProperty("botX",p.botX);item.addProperty("botY",p.botY);item.addProperty("botZ",p.botZ); item.addProperty("item",p.item); item.addProperty("eliminations",p.eliminations);
            item.addProperty("blindTicks",p.blindTicks);item.addProperty("deadBody",p.deadBody);item.addProperty("votedOut",p.votedOut);
            if(game==Game.AMONG_US&&p.deadBody){item.addProperty("amongKillerId",p.amongKillerId);item.addProperty("amongKillerColour",p.amongKillerColour);item.addProperty("amongDeathVariant",p.amongDeathVariant);}
            item.addProperty("deadX",p.deadX);item.addProperty("deadY",p.deadY);item.addProperty("deadZ",p.deadZ);
            item.addProperty("choice",p.choice); item.addProperty("score",p.score); item.addProperty("woolColour",p.woolColour);
            JsonArray completed=new JsonArray();for(Integer index:p.completedTasks)completed.add(index);item.add("completedTasks",completed);
            people.add(item);
        }
        out.add("players",people);
        if(game==Game.MURDER_MYSTERY)PartyMystery.write(out);
        if(game==Game.HUNGER_GAMES){
            out.addProperty("hungerArena",hungerArenaSnapshot);out.add("arsenal",HungerArsenal.snapshot());out.addProperty("bulletCosmetic",HungerBulletCosmetic.snapshot());out.add("bulletOverrides",HungerBulletCosmetic.overrideSnapshot());
            out.add("floorLoot",HungerGroundLoot.snapshot());
            JsonArray shots=new JsonArray();
            for(Projectile p:projectiles){JsonObject shot=new JsonObject();shot.addProperty("owner",p.owner());shot.addProperty("model",p.model());shot.addProperty("x",p.pos().x);shot.addProperty("y",p.pos().y);shot.addProperty("z",p.pos().z);shot.addProperty("age",p.age());shot.addProperty("traveled",p.traveled());shots.add(shot);}
            out.add("projectiles",shots);out.addProperty("grenadeEventId",grenadeEventId);out.addProperty("grenadeX",grenadeX);out.addProperty("grenadeY",grenadeY);out.addProperty("grenadeZ",grenadeZ);out.addProperty("hammerEventId",hammerEventId);out.addProperty("hammerX",hammerX);out.addProperty("hammerY",hammerY);out.addProperty("hammerZ",hammerZ);
        }
        JsonArray looted=new JsonArray();lootedHungerChests.forEach(looted::add);out.add("lootedHungerChests",looted);
        JsonArray rare=new JsonArray();randomRareChests.forEach(rare::add);out.add("randomRareChests",rare);
        JsonArray areaPositions=new JsonArray();
        for(PartyMapEditor.Point point:mapArea){JsonArray coords=new JsonArray();coords.add(point.x());coords.add(point.y());coords.add(point.z());areaPositions.add(coords);}
        out.add("mapArea",areaPositions);
        JsonArray taskPositions=new JsonArray();
        for(PartyMapEditor.Point point:mapTasks){JsonArray coords=new JsonArray();coords.add(point.x());coords.add(point.y());coords.add(point.z());taskPositions.add(coords);}
        out.add("mapTasks",taskPositions);
        JsonArray roomLabels=new JsonArray();for(int i=0;i<mapTasks.size();i++)roomLabels.add(i<mapTaskRooms.size()?mapTaskRooms.get(i):"");out.add("mapTaskRooms",roomLabels);
        JsonArray models=new JsonArray();for(int i=0;i<mapTasks.size();i++)models.add(mapTaskModel(i).json());out.add("mapTaskModels",models);
        if(mapLightsSwitch!=null){JsonArray lights=new JsonArray();lights.add(mapLightsSwitch.x());lights.add(mapLightsSwitch.y());lights.add(mapLightsSwitch.z());out.add("mapLightsSwitch",lights);}
        JsonArray messages = new JsonArray(); for(String line:log) messages.add(line);
        out.add("log",messages);
        return out;
    }

    public static synchronized void applySnapshot(JsonObject in) {
        if(independentHungerRound&&!applyingIndependent&&active)return;
        if(!applyingIndependent&&!active)independentHungerRound=false;
        if (in == null||hungerTraining||(netHost()&&!soloTest&&in.has("game")&&"HUNGER_GAMES".equals(in.get("game").getAsString()))) return;
        try {
            String session = in.has("session") ? in.get("session").getAsString() : "";
            long sequence = in.has("sequence") ? in.get("sequence").getAsLong() : 0;
            if (!session.isEmpty() && session.equals(lastSession) && sequence <= lastSequence) return;
            if(leftArenaRound>=0&&session.equals(leftArenaSession)&&in.has("round")&&in.get("round").getAsInt()==leftArenaRound)return;
            if (leftHungerRound >= 0 && "HUNGER_GAMES".equals(in.get("game").getAsString())) {
                if (in.has("round") && in.get("round").getAsInt() == leftHungerRound
                        && java.util.Objects.equals(leftHungerLobby, netLobbyCode())) return;
                leftHungerRound = -1;
            }
            if (in.get("active").getAsBoolean()
                    && in.has("players") && !netHost()) {
                boolean included = false;
                for (var value : in.getAsJsonArray("players"))
                    if (netPlayerId().equals(value.getAsJsonObject().get("id").getAsString())) included = true;
                if (!included) {
                    if (active && !soloTest && game == Game.HUNGER_GAMES) {
                        active = false;
                        clearCancelledHungerMatch();
                    }
                    return;
                }
            }
            if(active&&soloTest)return;
            if(WorldGameExclusivity.otherWorld()||active&&game!=Game.valueOf(in.get("game").getAsString()))return;
            soloTest=false;
            boolean wasMeeting=meetingActive;int previousRound=round;
            game = Game.valueOf(in.get("game").getAsString());
            if(game==Game.MURDER_MYSTERY)PartyMystery.read(in);
            if (game == Game.HUNGER_GAMES) PartyGamesGameState.hideBingoHeadsForHunger = true;
            int previousAmong=amongUsCountdownSeconds();
            amongUsCountdownTicks=in.has("amongUsCountdownTicks")?Math.max(0,in.get("amongUsCountdownTicks").getAsInt()):0;
            int nextAmong=amongUsCountdownSeconds();
            if(game==Game.AMONG_US&&in.get("active").getAsBoolean()&&nextAmong!=previousAmong){
                playHungerCountdownDing(nextAmong);
                if(previousAmong>0&&nextAmong==0)amongUsGoTicks=20;
            }
            int previousHungerCountdown = hungerCountdownTicks;boolean previousWaitingForPads=waitingForPads;
            hungerCountdownTicks = in.has("hungerCountdownTicks") ? in.get("hungerCountdownTicks").getAsInt() : 0;
            if(game==Game.HUNGER_GAMES)hungerDuos=in.has("hungerDuos")&&in.get("hungerDuos").getAsBoolean();
            int previousHungerSecond = (previousHungerCountdown + 19) / 20;
            int incomingHungerSecond = (hungerCountdownTicks + 19) / 20;
            boolean wasActive=active;
            active = in.get("active").getAsBoolean(); status=in.get("status").getAsString();
            waitingForPads = in.has("waitingForPads") ? in.get("waitingForPads").getAsBoolean()
                : status.startsWith("Waiting");
            if(game==Game.HUNGER_GAMES&&active&&!waitingForPads){
                if(incomingHungerSecond>0&&(previousWaitingForPads||previousHungerSecond==0||incomingHungerSecond<previousHungerSecond))
                    playHungerCountdownDing(incomingHungerSecond);
                else if(incomingHungerSecond==0&&previousHungerSecond>0&&!previousWaitingForPads&&wasActive){
                    hungerGoTicks=20;playHungerCountdownDing(0);
                }
            }else if(game!=Game.HUNGER_GAMES||waitingForPads||!active)hungerGoTicks=0;
            if(wasActive&&!active&&game==Game.HUNGER_GAMES){pendingHungerWarp=true;winnerCelebrationTicks=20*12;restoreHiddenPlayers();}
            if (!active && game == Game.HUNGER_GAMES && "GAME ENDED BY HOST".equals(status)) {
                lastSession=session;lastSequence=sequence;
                leftHungerRound = in.has("round") ? in.get("round").getAsInt() : round;
                leftHungerLobby = netLobbyCode();
                clearCancelledHungerMatch();
                return;
            }
            timer=in.get("timer").getAsInt(); winner=in.get("winner").getAsString();
            potatoHolder=in.get("potatoHolder").getAsString(); potatoTicks=in.get("potatoTicks").getAsInt();
            potatoPreviousHolder=in.has("potatoPreviousHolder") ? in.get("potatoPreviousHolder").getAsString() : "";
            meetingActive=in.has("meetingActive") && in.get("meetingActive").getAsBoolean();
            meetingFlashTicks=in.has("meetingFlashTicks")?in.get("meetingFlashTicks").getAsInt():0;
            meetingTicks=in.has("meetingTicks")?in.get("meetingTicks").getAsInt():0;
            meetingResolved=in.has("meetingResolved")&&in.get("meetingResolved").getAsBoolean();
            meetingReporter=in.has("meetingReporter")?in.get("meetingReporter").getAsString():"";
            meetingEjected=in.has("meetingEjected")?in.get("meetingEjected").getAsString():"";
            meetingResult=in.has("meetingResult")?in.get("meetingResult").getAsString():"";
            round=in.has("round")?in.get("round").getAsInt():round;
            if(game==Game.HOT_POTATO&&!netHost())HotPotatoKillFeed.receive(session,round,in.has("potatoKillFeed")&&in.get("potatoKillFeed").isJsonArray()?in.getAsJsonArray("potatoKillFeed"):null);
            activeMapName=in.has("mapName")?in.get("mapName").getAsString():activeMapName;
            if(game==Game.HUNGER_GAMES){
                if(in.has("hungerArena"))HungerGamesMapManager.applyMatchArena(activeMapName,in.get("hungerArena").getAsString());
                if(in.has("arsenal"))HungerArsenal.applySnapshot(in.getAsJsonArray("arsenal"));
                HungerBulletCosmetic.applySnapshot(in.has("bulletCosmetic")&&in.get("bulletCosmetic").isJsonPrimitive()&&in.get("bulletCosmetic").getAsJsonPrimitive().isString()?in.get("bulletCosmetic").getAsString():"",in.has("bulletOverrides")&&in.get("bulletOverrides").isJsonObject()?in.getAsJsonObject("bulletOverrides"):new JsonObject());
                HungerGroundLoot.applySnapshot(active&&in.has("floorLoot")&&in.get("floorLoot").isJsonArray()?in.getAsJsonArray("floorLoot"):null);
                projectiles.clear();
                if(in.has("projectiles"))for(var v:in.getAsJsonArray("projectiles")){
                    JsonObject shot=v.getAsJsonObject();projectiles.add(new Projectile(shot.get("owner").getAsString(),shot.get("model").getAsString(),new net.minecraft.world.phys.Vec3(shot.get("x").getAsDouble(),shot.get("y").getAsDouble(),shot.get("z").getAsDouble()),net.minecraft.world.phys.Vec3.ZERO,shot.get("age").getAsInt(),shot.has("traveled")?shot.get("traveled").getAsDouble():0));
                }
                if(in.has("grenadeEventId")){
                    int event=in.get("grenadeEventId").getAsInt();
                    if(event!=lastGrenadeEventId&&round==previousRound&&event>0)showGrenadeEffect(new net.minecraft.world.phys.Vec3(in.get("grenadeX").getAsDouble(),in.get("grenadeY").getAsDouble(),in.get("grenadeZ").getAsDouble()));
                    lastGrenadeEventId=event;
                }
                if(in.has("hammerEventId")){int event=in.get("hammerEventId").getAsInt();if(event!=lastHammerEventId&&round==previousRound&&session.equals(lastSession)&&event>0)showHammerEffect(new net.minecraft.world.phys.Vec3(in.get("hammerX").getAsDouble(),in.get("hammerY").getAsDouble(),in.get("hammerZ").getAsDouble()));lastHammerEventId=event;}
            }
            mapMeetingButton=null;mapLightsSwitch=null;
            if(in.has("mapLightsSwitch")&&in.get("mapLightsSwitch").isJsonArray()){JsonArray lights=in.getAsJsonArray("mapLightsSwitch");if(lights.size()==3)mapLightsSwitch=new PartyMapEditor.Point(lights.get(0).getAsInt(),lights.get(1).getAsInt(),lights.get(2).getAsInt());}
            if(in.has("meetingButton")&&in.get("meetingButton").isJsonArray()){JsonArray b=in.getAsJsonArray("meetingButton");if(b.size()==3)mapMeetingButton=new PartyMapEditor.Point(b.get(0).getAsInt(),b.get(1).getAsInt(),b.get(2).getAsInt());}
            if(!wasMeeting&&meetingActive){PartyMapEditor.clearLightsTest();meetingFlashTicks=24;}
            roundWarp=in.has("roundWarp")?in.get("roundWarp").getAsString():"";
            // Older hosts did not distinguish an explicit selection from a stale editor map.
            if(game==Game.HOT_POTATO&&!HotPotatoMapPolicy.remoteSelected(in.has("hotPotatoMapChosen")&&in.get("hotPotatoMapChosen").getAsBoolean(),activeMapName)){
                roundWarp="";activeMapName="";
            }
            if(game==Game.MURDER_MYSTERY&&active){
                if(!wasActive||previousRound!=round){
                    roundRoom=MurderRoomScope.key(in.has("roundRoom")?in.get("roundRoom").getAsString():roundWarp);
                    MurderRoomScope.begin(roundRoom,List.of());
                }
            }else{roundRoom="";MurderRoomScope.clearRound();}
            if(active&&(!wasActive||previousRound!=round))travel();
            else if(active&&game==Game.AMONG_US&&!wasMeeting&&meetingActive){
                meetingTravelAge=0;meetingTravelCaller=in.has("meetingTravelCaller")?in.get("meetingTravelCaller").getAsString():"";
                var names=new java.util.ArrayList<String>();if(in.has("meetingTravelGuests")&&in.get("meetingTravelGuests").isJsonArray())for(var value:in.getAsJsonArray("meetingTravelGuests")){if(names.size()>=64)break;if(value.isJsonPrimitive()&&value.getAsJsonPrimitive().isString()&&meetingName(value.getAsString())&&!names.contains(value.getAsString()))names.add(value.getAsString());}
                meetingTravelGuests=List.copyOf(names);
            }
            if(wasActive&&!active)resultUntil=System.currentTimeMillis()+(game==Game.AMONG_US?8200:6000);
            lightsSabotaged=in.has("lightsSabotaged") && in.get("lightsSabotaged").getAsBoolean();
            sabotageTicks=in.has("sabotageTicks")?in.get("sabotageTicks").getAsInt():0;
            if(game==Game.AMONG_US){
                lightsMask=in.has("lightsMask")?in.get("lightsMask").getAsInt()&AmongLightsCircuit.ALL_ON:
                    (lightsSabotaged?0:AmongLightsCircuit.ALL_ON);
                lightsCycle=in.has("lightsCycle")?Math.max(0,in.get("lightsCycle").getAsInt()):0;
            }
            rpsPlayerA=in.has("rpsPlayerA")?in.get("rpsPlayerA").getAsString():"";
            rpsPlayerB=in.has("rpsPlayerB")?in.get("rpsPlayerB").getAsString():"";
            rpsRound=in.has("rpsRound")?in.get("rpsRound").getAsInt():1;
            votes.clear(); if(in.has("votes") && in.get("votes").isJsonObject())
                in.getAsJsonObject("votes").entrySet().forEach(e -> votes.put(e.getKey(),e.getValue().getAsString()));
            Set<String> oldAlive=new LinkedHashSet<>();
            Map<String,PlayerState> oldStates=round==previousRound&&session.equals(lastSession)?new LinkedHashMap<>(PLAYERS):Map.of();
            if(round==previousRound)for(PlayerState old:PLAYERS.values())if(old.alive)oldAlive.add(old.id);
            PLAYERS.clear();
            lootedHungerChests.clear();if(in.has("lootedHungerChests"))in.getAsJsonArray("lootedHungerChests").forEach(e->lootedHungerChests.add(e.getAsInt()));
            randomRareChests.clear();if(in.has("randomRareChests"))in.getAsJsonArray("randomRareChests").forEach(e->randomRareChests.add(e.getAsInt()));
            for (var value : in.getAsJsonArray("players")) {
                JsonObject item=value.getAsJsonObject();
                PlayerState p=new PlayerState(item.get("id").getAsString(),item.get("name").getAsString());
                p.role=item.get("role").getAsString(); p.alive=item.get("alive").getAsBoolean();
                p.ready=!item.has("ready") || item.get("ready").getAsBoolean();
                p.tasksDone=item.get("tasksDone").getAsInt(); p.health=item.get("health").getAsInt();p.shield=item.has("shield")?item.get("shield").getAsInt():0;
                p.item=item.get("item").getAsString();
                p.hungerTeam=item.has("hungerTeam")?item.get("hungerTeam").getAsInt():-1;
                if(game==Game.HUNGER_GAMES){p.hungerKnocked=p.alive&&p.health==0&&item.has("hungerKnocked")&&item.get("hungerKnocked").getAsBoolean();p.hungerBleedTicks=p.hungerKnocked&&item.has("hungerBleedTicks")?Math.max(0,Math.min(HungerReviveRules.BLEED_TICKS,item.get("hungerBleedTicks").getAsInt())):0;p.hungerReviveTicks=p.hungerKnocked&&item.has("hungerReviveTicks")?Math.max(0,Math.min(HungerReviveRules.REVIVE_TICKS,item.get("hungerReviveTicks").getAsInt())):0;p.hungerReviveBy=p.hungerKnocked&&item.has("hungerReviveBy")?item.get("hungerReviveBy").getAsString():"";p.hungerDownedBy=p.hungerKnocked&&item.has("hungerDownedBy")?item.get("hungerDownedBy").getAsString():"";}
                if(item.has("hotbar")){
                    var slots=item.getAsJsonArray("hotbar");var counts=item.has("hotbarCounts")?item.getAsJsonArray("hotbarCounts"):null;
                    for(int i=0;i<Math.min(9,slots.size());i++){
                        p.hotbar[i]=slots.get(i).getAsString();p.hotbarCounts[i]="EMPTY".equals(p.hotbar[i])?0:counts!=null&&i<counts.size()?Math.max(1,Math.min(64,counts.get(i).getAsInt())):1;
                    }
                    p.select(item.has("selectedSlot")?item.get("selectedSlot").getAsInt():0);
                }
                p.damageFlashTicks=item.has("damageFlashTicks")?item.get("damageFlashTicks").getAsInt():0;p.lastDamage=item.has("lastDamage")?item.get("lastDamage").getAsInt():0;
                p.lastHealthDamage=item.has("lastHealthDamage")?item.get("lastHealthDamage").getAsInt():p.lastDamage;
                p.lastShieldDamage=item.has("lastShieldDamage")?item.get("lastShieldDamage").getAsInt():0;
                p.hitSerial=item.has("hitSerial")?item.get("hitSerial").getAsInt():0;
                p.hitX=item.has("hitX")?item.get("hitX").getAsDouble():0;p.hitY=item.has("hitY")?item.get("hitY").getAsDouble():0;p.hitZ=item.has("hitZ")?item.get("hitZ").getAsDouble():0;
                p.knockbackX=item.has("knockbackX")?item.get("knockbackX").getAsDouble():0;p.knockbackZ=item.has("knockbackZ")?item.get("knockbackZ").getAsDouble():0;
                p.weaponCooldown=item.has("weaponCooldown")?item.get("weaponCooldown").getAsInt():0;
                p.weaponCooldownTotal=item.has("weaponCooldownTotal")?item.get("weaponCooldownTotal").getAsInt():0;
                p.consumeRemaining=item.has("consumeRemaining")?item.get("consumeRemaining").getAsInt():0;
                p.consumeTotal=item.has("consumeTotal")?item.get("consumeTotal").getAsInt():0;
                p.consumeSlot=item.has("consumeSlot")?item.get("consumeSlot").getAsInt():-1;
                p.consumingModel=item.has("consumingModel")?item.get("consumingModel").getAsString():"";
                var previous=oldStates.get(p.id);
                if(game==Game.HUNGER_GAMES){HungerPowerups.read(p,item,previous!=null&&p.id.equals(localPlayerId())?previous.powerups:null);p.hungerEliminatedBy=item.has("hungerEliminatedBy")?item.get("hungerEliminatedBy").getAsString():"";}
                if(previous!=null&&p.hitSerial==previous.hitSerial)p.damageFlashTicks=Math.min(previous.damageFlashTicks,p.damageFlashTicks);
                if(game==Game.HUNGER_GAMES&&active&&previous!=null&&p.hitSerial>previous.hitSerial&&!netHost())applyLocalKnockback(p);
                p.botPositionSet=item.has("botPositionSet")&&item.get("botPositionSet").getAsBoolean();
                if(p.botPositionSet){p.botX=item.get("botX").getAsDouble();p.botY=item.get("botY").getAsDouble();p.botZ=item.get("botZ").getAsDouble();}
                p.eliminations=item.get("eliminations").getAsInt();
                p.blindTicks=item.has("blindTicks")?item.get("blindTicks").getAsInt():0;
                p.deadBody=item.has("deadBody")&&item.get("deadBody").getAsBoolean();
                if(game==Game.AMONG_US&&p.deadBody){
                    p.amongKillerId=item.has("amongKillerId")?item.get("amongKillerId").getAsString():previous==null?"":previous.amongKillerId;
                    p.amongKillerColour=item.has("amongKillerColour")?item.get("amongKillerColour").getAsInt():previous==null?-1:previous.amongKillerColour;
                    if(p.amongKillerColour<0||p.amongKillerColour>=16)p.amongKillerColour=-1;
                    p.amongDeathVariant=item.has("amongDeathVariant")?AmongDeathSequence.variant(item.get("amongDeathVariant").getAsInt()):previous==null?-1:previous.amongDeathVariant;
                }
                p.votedOut=item.has("votedOut")&&item.get("votedOut").getAsBoolean();
                p.deadX=item.has("deadX")?item.get("deadX").getAsDouble():0;
                p.deadY=item.has("deadY")?item.get("deadY").getAsDouble():0;
                p.deadZ=item.has("deadZ")?item.get("deadZ").getAsDouble():0;
                p.choice=item.has("choice")?item.get("choice").getAsString():"";
                p.score=item.has("score")?item.get("score").getAsInt():0;
                if(previous!=null&&round==previousRound){
                    p.deathTime=previous.alive&&!p.alive?System.currentTimeMillis():previous.deathTime;
                    p.shotTime=previous.hitSerial!=p.hitSerial?System.currentTimeMillis():previous.shotTime;
                    if(game==Game.MURDER_MYSTERY&&p.score>previous.score&&p.id.equals(localPlayerId()))PartyMystery.chime(p.score);
                }
                p.woolColour=item.has("woolColour")?Math.floorMod(item.get("woolColour").getAsInt(),16):Math.floorMod(PLAYERS.size(),16);
                if(item.has("completedTasks")&&item.get("completedTasks").isJsonArray())
                    item.getAsJsonArray("completedTasks").forEach(v->p.completedTasks.add(v.getAsInt()));
                PLAYERS.put(p.id,p);
                if(game==Game.HUNGER_GAMES && !netHost() && wasActive && previousRound==round && session.equals(lastSession) && oldAlive.contains(p.id) && !p.alive)playHungerCannon(p);
            }
            if(active&&(!wasActive||previousRound!=round||!session.equals(lastSession)))profileHumanParticipants=(int)PLAYERS.values().stream().filter(p->!p.id.startsWith("practice-bot")).count();
            if(!netHost()&&wasActive&&!active&&previousRound==round&&session.equals(lastSession))recordProfileResult(session,winner);
            if(game==Game.HUNGER_GAMES&&active&&hungerCountdownTicks>0&&(!wasActive||previousRound!=round)&&Minecraft.getInstance().gui.screen() instanceof HungerLobbyScreen)Minecraft.getInstance().gui.setScreen(null);
            if(game==Game.ROCK_PAPER_SCISSORS&&active&&(!wasActive||previousRound!=round))Minecraft.getInstance().gui.setScreen(new PartyMinigameScreen());
            if(game==Game.ROCK_PAPER_SCISSORS&&wasActive&&!active){var me=PLAYERS.get(localPlayerId());if(me!=null&&!netHost()&&winner.startsWith(me.name+" WINS"))playRpsResult(true);}
            mapArea.clear();
            if(in.has("mapArea")&&in.get("mapArea").isJsonArray()) for(var value:in.getAsJsonArray("mapArea")){
                JsonArray coords=value.getAsJsonArray();if(coords.size()==3)mapArea.add(new PartyMapEditor.Point(coords.get(0).getAsInt(),coords.get(1).getAsInt(),coords.get(2).getAsInt()));
            }
            ArenaGuestVisibility.setFloor(mapArea);
            if(active&&game==Game.MURDER_MYSTERY)MurderRoomScope.setArea(mapArea);
            mapTasks.clear();mapTaskRooms.clear();mapTaskModels.clear();
            if(in.has("mapTasks")&&in.get("mapTasks").isJsonArray()) for(var value:in.getAsJsonArray("mapTasks")){
                JsonArray coords=value.getAsJsonArray();if(coords.size()==3)mapTasks.add(new PartyMapEditor.Point(coords.get(0).getAsInt(),coords.get(1).getAsInt(),coords.get(2).getAsInt()));
            }
            if(in.has("mapTaskRooms")&&in.get("mapTaskRooms").isJsonArray())for(var value:in.getAsJsonArray("mapTaskRooms"))mapTaskRooms.add(value.getAsString());
            if(in.has("mapTaskModels")&&in.get("mapTaskModels").isJsonArray())for(var value:in.getAsJsonArray("mapTaskModels"))mapTaskModels.add(PartyMapEditor.TaskModel.read(value));
            if (!active) restoreHiddenPlayers();
            lastSession=session;lastSequence=sequence;
            log.clear(); in.getAsJsonArray("log").forEach(v->log.add(v.getAsString()));
        } catch (RuntimeException ignored) { }
    }
}
