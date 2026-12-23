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
import java.util.LinkedHashSet;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.EntityHitResult;

/**
 * Host-authoritative rules for the non-Bingo party games.
 * The relay transports actions; this class validates every action against
 * the current round and publishes a complete, serialisable game snapshot.
 */
public final class PartyMinigameState {
    public enum Game { AMONG_US, HIDE_AND_SEEK, HOT_POTATO, HUNGER_GAMES, ROCK_PAPER_SCISSORS }
    public static final class PlayerState {
        public final String id, name;
        public String role = "PLAYER";
        public boolean alive = true, ready = true;
        public int tasksDone, health = 20, eliminations;
        public String item = "NONE";
        public String choice = "";
        public int score;
        public final Set<Integer> completedTasks = new LinkedHashSet<>();
        PlayerState(String id, String name) { this.id=id; this.name=name; }
    }

    private static final Random RANDOM = new Random();
    private static final Map<String, PlayerState> PLAYERS = new LinkedHashMap<>();
    private static Game game;
    private static boolean active;
    private static String status = "Choose a minigame";
    private static int round = 0, timer = 0, tasksRequired = 3;
    private static String potatoHolder = "";
    private static String potatoPreviousHolder = "";
    private static int potatoInputCooldown;
    private static float previousHealth = -1.0F;
    private static int potatoTicks;
    private static String winner = "";
    private static String rpsPlayerA = "", rpsPlayerB = "";
    private static int rpsRound = 1;
    private static boolean meetingActive;
    private static boolean lightsSabotaged;
    private static int sabotageTicks;
    private static final Map<String,String> votes = new LinkedHashMap<>();
    private static final Map<String,Boolean> originalInvisibility = new LinkedHashMap<>();
    private static final List<String> log = new ArrayList<>();
    private static final List<PartyMapEditor.Point> mapTasks = new ArrayList<>();
    private static final List<PartyMapEditor.Point> mapArea = new ArrayList<>();
    private static int taskWorldCooldown;

    private PartyMinigameState() {}

    public static synchronized boolean active() { return active; }
    public static synchronized Game game() { return game; }
    public static synchronized String status() { return status; }
    public static synchronized int timer() { return timer; }
    public static synchronized String winner() { return winner; }
    public static synchronized boolean meetingActive() { return meetingActive; }
    public static synchronized boolean lightsSabotaged() { return lightsSabotaged; }
    public static synchronized List<PlayerState> players() { return List.copyOf(PLAYERS.values()); }
    public static synchronized PlayerState player(String id) { return PLAYERS.get(id); }
    public static synchronized String playerIdForName(String name) {
        if (name == null) return "";
        return PLAYERS.values().stream().filter(p -> p.name.equalsIgnoreCase(name.trim()))
            .map(p -> p.id).findFirst().orElse("");
    }
    public static synchronized String potatoHolder() { return potatoHolder; }
    public static synchronized int potatoSeconds() { return Math.max(0, potatoTicks / 20); }
    public static synchronized float potatoProgress() { return Math.max(0.0F, Math.min(1.0F, potatoTicks / 400.0F)); }
    public static synchronized List<String> log() { return List.copyOf(log); }
    public static synchronized List<PartyMapEditor.Point> mapTasks() { return List.copyOf(mapTasks); }
    public static synchronized List<PartyMapEditor.Point> mapArea() { return List.copyOf(mapArea); }
    public static synchronized int taskCount() { return mapTasks.size(); }
    public static synchronized boolean taskCompleted(String playerId, int index) { PlayerState p=PLAYERS.get(playerId); return p!=null&&p.completedTasks.contains(index); }

    public static synchronized void start(Game selected, List<PartyGamesRelayClient.Player> party) {
        if (party == null) party = List.of();
        restoreHiddenPlayers();
        game = selected; active = true; round++; timer = 20 * 180; winner = "";
        meetingActive = false; lightsSabotaged = false; sabotageTicks = 0; votes.clear();
        potatoHolder = ""; potatoPreviousHolder = ""; potatoTicks = 0; potatoInputCooldown = 0;
        previousHealth = -1.0F; rpsPlayerA = ""; rpsPlayerB = ""; rpsRound = 1;
        log.clear(); PLAYERS.clear(); mapTasks.clear(); mapArea.clear();
        if (PartyGamesRelayClient.isHost() && (selected == Game.AMONG_US || selected == Game.HIDE_AND_SEEK)) {
            mapTasks.addAll(PartyMapEditor.activeTasks());
            mapArea.addAll(PartyMapEditor.activeArea());
        }
        for (PartyGamesRelayClient.Player p : party) PLAYERS.put(p.id(), new PlayerState(p.id(), p.name()));
        // Include everyone on the Minecraft server tab list, even players who
        // are outside entity tracking range or have not joined the relay party.
        var connection = Minecraft.getInstance().getConnection();
        if (connection != null && (selected == Game.HOT_POTATO || selected == Game.HUNGER_GAMES)) {
            for (var info : connection.getOnlinePlayers()) {
                String externalId = "server:" + info.getProfile().id();
                boolean alreadyInParty = party.stream().anyMatch(p -> p.uuid().equals(info.getProfile().id().toString()));
                if (!alreadyInParty) PLAYERS.putIfAbsent(externalId,
                    new PlayerState(externalId, info.getProfile().name()));
            }
        }
        if (PLAYERS.size() < 2) {
            active = false;
            status = "At least two online server players are required.";
            return;
        }
        switch (selected) {
            case AMONG_US -> {
                status = "Crewmates: finish your tasks. Find and vote out the impostor.";
                List<PlayerState> shuffled = new ArrayList<>(PLAYERS.values());
                Collections.shuffle(shuffled, RANDOM);
                shuffled.get(0).role = "IMPOSTOR";
                for (int i=1;i<shuffled.size();i++) shuffled.get(i).role = "CREWMATE";
                tasksRequired = mapTasks.isEmpty() ? 3 : mapTasks.size();
                note(mapTasks.isEmpty() ? "Among Us started. Use the task button to complete practice tasks." :
                    "Among Us started with " + mapTasks.size() + " real-world tasks on " + PartyMapEditor.activeMap() + ".");
            }
            case HIDE_AND_SEEK -> {
                status = "Hiders: hide! The seeker must find everyone.";
                List<PlayerState> shuffled = new ArrayList<>(PLAYERS.values());
                Collections.shuffle(shuffled, RANDOM);
                shuffled.get(0).role = "SEEKER";
                for (int i=1;i<shuffled.size();i++) shuffled.get(i).role = "HIDER";
                note("Hide and Seek started. The seeker is chosen.");
            }
            case HOT_POTATO -> {
                status = "Pass the potato before the timer reaches zero!";
                potatoHolder = PartyGamesRelayClient.playerId();
                if (!PLAYERS.containsKey(potatoHolder)) potatoHolder = new ArrayList<>(PLAYERS.keySet()).get(0);
                potatoTicks = 20 * 20;
                note(PLAYERS.get(potatoHolder).name + " starts with the potato!");
            }
            case HUNGER_GAMES -> {
                status = "Loot, survive and be the last player standing.";
                for (PlayerState p : PLAYERS.values()) { p.health=20; p.item="EMPTY"; }
                note("The arena is open. Find loot and survive!");
            }
            case ROCK_PAPER_SCISSORS -> {
                List<PartyGamesRelayClient.Player> members = party.stream().filter(p -> PLAYERS.containsKey(p.id())).toList();
                if (members.size() < 2) { active = false; status = "Rock Paper Scissors needs two party players."; return; }
                rpsPlayerA = members.get(0).id(); rpsPlayerB = members.get(1).id();
                status = "Best of three. Both players choose at the same time.";
                note(PLAYERS.get(rpsPlayerA).name + " vs " + PLAYERS.get(rpsPlayerB).name + " — Round 1.");
            }
        }
        PartyGamesRelayClient.publishMinigameSnapshot(snapshot());
    }

    public static synchronized void tick() {
        applyHideVisibility();
        if (!active) return;
        handleWorldInteractions();
        if ((game == Game.AMONG_US || game == Game.HIDE_AND_SEEK) && Minecraft.getInstance().level != null) {
            Minecraft client=Minecraft.getInstance();
            for(int i=0;i<Math.min(3,mapArea.size());i++){
                PartyMapEditor.Point floor=mapArea.get(client.level.getRandom().nextInt(mapArea.size()));
                client.level.addParticle(net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER,
                    floor.x()+0.5,floor.y()+0.08,floor.z()+0.5,0,0.01,0);
            }
            if(game==Game.AMONG_US)for(int i=0;i<mapTasks.size();i++){
                if(taskCompleted(PartyGamesRelayClient.playerId(),i))continue;
                PartyMapEditor.Point p=mapTasks.get(i);
                double y=p.y()+0.1;
                int edge=client.level.getRandom().nextInt(4);
                double x=p.x()+(edge==0||edge==3?0.08:0.92);
                double z=p.z()+(edge<2?0.08:0.92);
                client.level.addParticle(net.minecraft.core.particles.ParticleTypes.END_ROD,x,y,z,0,0.015,0);
            }
        }
        if (!PartyGamesRelayClient.isHost()) return;
        if (game == Game.HIDE_AND_SEEK) { tagNearbyPlayers(); checkWin(); }
        if (game == Game.HUNGER_GAMES) syncHungerGamesHealth();
        if (timer > 0) timer--;
        if (game == Game.AMONG_US && lightsSabotaged && sabotageTicks > 0 && --sabotageTicks == 0) {
            lightsSabotaged = false; note("The lights sabotage expired.");
        }
        if (game == Game.HOT_POTATO && potatoTicks > 0) {
            potatoTicks--;
            if (potatoTicks == 0) {
                PlayerState exploded = PLAYERS.get(potatoHolder);
                if (exploded != null && exploded.alive) { exploded.alive=false; note(exploded.name + " was eliminated by the potato!"); }
                potatoPreviousHolder = "";
                choosePotatoHolder();
            }
        }
        if (timer == 0) finishByRemaining();
        if (timer % 20 == 0) PartyGamesRelayClient.publishMinigameSnapshot(snapshot());
    }

    public static synchronized void receiveAction(String from, JsonObject data) {
        if (!active || !PartyGamesRelayClient.isHost() || data == null) return;
        PlayerState actor = PLAYERS.get(from);
        if (actor == null || !actor.alive) return;
        String action = data.has("action") ? data.get("action").getAsString() : "";
        switch (game) {
            case AMONG_US -> amongUsAction(actor, action, data);
            case HIDE_AND_SEEK -> hideSeekAction(actor, action, data);
            case HOT_POTATO -> potatoAction(actor, action, data);
            case HUNGER_GAMES -> hungerAction(actor, action, data);
            case ROCK_PAPER_SCISSORS -> rpsAction(actor, action, data);
        }
        checkWin();
        PartyGamesRelayClient.publishMinigameSnapshot(snapshot());
    }

    private static void amongUsAction(PlayerState p, String action, JsonObject data) {
        if ("task".equals(action) && "CREWMATE".equals(p.role) && p.tasksDone < tasksRequired) {
            int index = data.has("taskIndex") ? data.get("taskIndex").getAsInt() : -1;
            if (!mapTasks.isEmpty()) {
                if (index < 0 || index >= mapTasks.size() || !p.completedTasks.add(index)) return;
                if (!data.has("playerX") || !data.has("playerY") || !data.has("playerZ")) { p.completedTasks.remove(index); return; }
                PartyMapEditor.Point task=mapTasks.get(index);
                double dx=data.get("playerX").getAsDouble()-(task.x()+0.5);
                double dy=data.get("playerY").getAsDouble()-(task.y()+0.5);
                double dz=data.get("playerZ").getAsDouble()-(task.z()+0.5);
                if(dx*dx+dy*dy+dz*dz>36.0){p.completedTasks.remove(index);return;}
                p.tasksDone = p.completedTasks.size();
            } else {
                p.tasksDone++;
            }
            note(p.name + " completed a task (" + p.tasksDone + "/" + tasksRequired + ").");
            if (PLAYERS.values().stream().filter(x -> "CREWMATE".equals(x.role)).allMatch(x -> x.tasksDone >= tasksRequired))
                end("CREWMATES WIN — all tasks completed!");
        } else if ("sabotage".equals(action) && "IMPOSTOR".equals(p.role) && !lightsSabotaged && !meetingActive) {
            lightsSabotaged = true; sabotageTicks = 20 * 30;
            note(p.name + " sabotaged the lights!");
            status = "LIGHTS SABOTAGED — crewmates must repair them.";
        } else if ("repair".equals(action) && "CREWMATE".equals(p.role) && lightsSabotaged) {
            lightsSabotaged = false; sabotageTicks = 0;
            note(p.name + " repaired the lights.");
            status = "Lights restored.";
        } else if ("report".equals(action) && !meetingActive) {
            meetingActive = true; votes.clear();
            status = "Meeting called! Players may vote.";
            note(p.name + " called a meeting.");
        } else if ("vote".equals(action) && meetingActive && data.has("target")) {
            String target = data.get("target").getAsString();
            if (PLAYERS.containsKey(target) && PLAYERS.get(target).alive && !target.equals(p.id)) {
                votes.put(p.id, target);
                note(p.name + " voted.");
                status = votes.size() + " votes recorded.";
            }
        } else if ("endmeeting".equals(action) && meetingActive && PartyGamesRelayClient.isHost()) {
            Map<String,Integer> totals = new LinkedHashMap<>();
            for (String target : votes.values()) totals.merge(target, 1, Integer::sum);
            int highest = totals.values().stream().mapToInt(Integer::intValue).max().orElse(0);
            List<String> leaders = totals.entrySet().stream().filter(e -> e.getValue() == highest && highest > 0)
                .map(Map.Entry::getKey).toList();
            if (leaders.size() == 1) {
                PlayerState ejected = PLAYERS.get(leaders.get(0));
                if (ejected != null) { ejected.alive = false; note(ejected.name + " was ejected."); }
            } else note("No one was ejected (tie or no votes).");
            meetingActive = false; votes.clear(); status = "Meeting ended.";
        }
    }

    private static void hideSeekAction(PlayerState p, String action, JsonObject data) {
        if ("tag".equals(action) && "SEEKER".equals(p.role) && data.has("target")) {
            PlayerState target = PLAYERS.get(data.get("target").getAsString());
            if (target != null && target.alive && "HIDER".equals(target.role)) {
                target.alive=false; note(p.name + " found " + target.name + "!");
            }
        } else if ("hide".equals(action) && "HIDER".equals(p.role)) {
            p.ready = !p.ready; note(p.name + (p.ready ? " left their hiding spot." : " is hiding."));
        }
    }

    private static void potatoAction(PlayerState p, String action, JsonObject data) {
        if ("return".equals(action) && p.id.equals(potatoPreviousHolder) && data.has("target")
            && data.get("target").getAsString().equals(potatoHolder)) {
            potatoHolder = p.id; potatoPreviousHolder = ""; potatoTicks = 20 * 20;
            note(p.name + " got the potato back after being hit!");
            return;
        }
        if (!"pass".equals(action) || !p.id.equals(potatoHolder) || !data.has("target")) return;
        String target = data.get("target").getAsString();
        PlayerState next = PLAYERS.get(target);
        if (next == null || !next.alive || next.id.equals(p.id)) return;
        potatoPreviousHolder = p.id;
        potatoHolder = next.id; potatoTicks = 20 * 20;
        note(p.name + " passed the potato to " + next.name + "!");
    }

    private static void rpsAction(PlayerState player, String action, JsonObject data) {
        if ("choose".equals(action) && data.has("choice")
            && (player.id.equals(rpsPlayerA) || player.id.equals(rpsPlayerB))) {
            String choice = data.get("choice").getAsString().toUpperCase(java.util.Locale.ROOT);
            if (!choice.equals("ROCK") && !choice.equals("PAPER") && !choice.equals("SCISSORS")) return;
            if (!player.choice.isEmpty()) return;
            player.choice = choice;
            PlayerState a = PLAYERS.get(rpsPlayerA), b = PLAYERS.get(rpsPlayerB);
            if (a == null || b == null || a.choice.isEmpty() || b.choice.isEmpty()) {
                status = "Choice locked. Waiting for the other player...";
                return;
            }
            if (a.choice.equals(b.choice)) note("Round " + rpsRound + " is a draw — both chose " + a.choice + ".");
            else {
                boolean aWins = (a.choice.equals("ROCK") && b.choice.equals("SCISSORS"))
                    || (a.choice.equals("PAPER") && b.choice.equals("ROCK"))
                    || (a.choice.equals("SCISSORS") && b.choice.equals("PAPER"));
                PlayerState roundWinner = aWins ? a : b;
                roundWinner.score++;
                note(roundWinner.name + " wins round " + rpsRound + " (" + a.choice + " vs " + b.choice + ").");
            }
            if (a.score >= 2 || b.score >= 2) end((a.score >= 2 ? a.name : b.name) + " WINS ROCK PAPER SCISSORS!");
            else { a.choice = ""; b.choice = ""; rpsRound++; status = "Round " + rpsRound + " — choose again!"; }
        }
    }

    private static void hungerAction(PlayerState p, String action, JsonObject data) {
        if ("loot".equals(action) && "EMPTY".equals(p.item)) {
            String[] loot = {"WOODEN_SWORD","STONE_SWORD","GOLDEN_APPLE","SHIELD"};
            p.item = loot[RANDOM.nextInt(loot.length)];
            note(p.name + " found " + p.item + ".");
        } else if ("attack".equals(action) && data.has("target")) {
            PlayerState target = PLAYERS.get(data.get("target").getAsString());
            if (target == null || !target.alive || target.id.equals(p.id)) return;
            int damage = "STONE_SWORD".equals(p.item) ? 7 : "WOODEN_SWORD".equals(p.item) ? 5 : 2;
            target.health = Math.max(0, target.health - damage);
            note(p.name + " hit " + target.name + " for " + damage + " damage.");
            if (target.health == 0) { target.alive=false; p.eliminations++; note(target.name + " was eliminated."); }
        } else if ("heal".equals(action) && "GOLDEN_APPLE".equals(p.item)) {
            p.health = Math.min(20, p.health + 10); p.item = "EMPTY"; note(p.name + " used a golden apple.");
        }
    }


    private static void handleWorldInteractions() {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.level == null) return;
        if (game == Game.AMONG_US && active && "CREWMATE".equals(
            PLAYERS.containsKey(PartyGamesRelayClient.playerId()) ? PLAYERS.get(PartyGamesRelayClient.playerId()).role : "")) {
            if (taskWorldCooldown > 0) taskWorldCooldown--;
            if (client.options.keyAttack.isDown() && taskWorldCooldown == 0
                && client.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit && !mapTasks.isEmpty()) {
                var pos = hit.getBlockPos();
                for (int i=0;i<mapTasks.size();i++) {
                    PartyMapEditor.Point point=mapTasks.get(i);
                    if (point.x()==pos.getX() && point.y()==pos.getY() && point.z()==pos.getZ()
                        && !taskCompleted(PartyGamesRelayClient.playerId(),i)) {
                        sendTaskAction(i);
                        taskWorldCooldown=12;
                        break;
                    }
                }
            }
        }
        if (game != Game.HOT_POTATO) return;
        if (potatoInputCooldown > 0) potatoInputCooldown--;
        String localName = client.player.getName().getString();
        if (localName.equals(PartyGamesRelayClient.playerName(potatoHolder))
            && client.options.keyAttack.isDown() && client.hitResult instanceof EntityHitResult hit
            && hit.getEntity() instanceof net.minecraft.world.entity.player.Player target
            && potatoInputCooldown == 0) {
            String targetName = target.getName().getString();
            String targetId = PLAYERS.values().stream().filter(p -> p.name.equals(targetName))
                .map(p -> p.id).findFirst().orElse("");
            if (!targetId.isBlank()) {
                PartyGamesRelayClient.sendMinigameAction("pass", targetId);
                potatoInputCooldown = 12;
            }
        }
        float health = client.player.getHealth();
        if (previousHealth >= 0.0F && health < previousHealth) {
            var damage = client.player.getLastDamageSource();
            if (damage != null && damage.getEntity() instanceof net.minecraft.world.entity.player.Player attacker
                && PartyGamesRelayClient.playerId().equals(potatoPreviousHolder)
                && PLAYERS.containsKey(potatoHolder)
                && attacker.getName().getString().equals(PLAYERS.get(potatoHolder).name)) {
                PartyGamesRelayClient.sendMinigameAction("return", potatoHolder);
            }
        }
        previousHealth = health;
    }

    private static void sendTaskAction(int index) {
        Minecraft client=Minecraft.getInstance();
        JsonObject data=new JsonObject();data.addProperty("action","task");data.addProperty("taskIndex",index);
        data.addProperty("playerX",client.player.getX());data.addProperty("playerY",client.player.getY());data.addProperty("playerZ",client.player.getZ());
        if(PartyGamesRelayClient.isHost()) receiveAction(PartyGamesRelayClient.playerId(),data);
        else PartyGamesRelayClient.sendMinigameTaskAction(index,client.player.getX(),client.player.getY(),client.player.getZ());
    }

    private static void applyHideVisibility() {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null) return;
        if (!active || game != Game.HIDE_AND_SEEK) { restoreHiddenPlayers(); return; }
        for (PlayerState player : PLAYERS.values()) {
            if (!"HIDER".equals(player.role)) continue;
            var entity = client.level.players().stream()
                .filter(p -> p.getName().getString().equals(player.name)).findFirst().orElse(null);
            if (entity == null) continue;
            if (!player.ready) {
                originalInvisibility.putIfAbsent(player.name, entity.isInvisible());
                entity.setInvisible(true);
            } else {
                Boolean original = originalInvisibility.remove(player.name);
                if (original != null) entity.setInvisible(original);
            }
        }
    }

    private static void restoreHiddenPlayers() {
        Minecraft client = Minecraft.getInstance();
        if (client.level != null) {
            for (var entry : originalInvisibility.entrySet()) {
                var entity = client.level.players().stream()
                    .filter(p -> p.getName().getString().equals(entry.getKey())).findFirst().orElse(null);
                if (entity != null) entity.setInvisible(entry.getValue());
            }
        }
        originalInvisibility.clear();
    }

    private static void syncHungerGamesHealth() {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null) return;
        for (PlayerState player : PLAYERS.values()) {
            var entity = client.level.players().stream()
                .filter(p -> p.getName().getString().equals(player.name)).findFirst().orElse(null);
            if (entity == null) continue;
            player.health = Math.max(0, (int)Math.ceil(entity.getHealth()));
            if (player.alive && player.health <= 0) {
                player.alive = false;
                note(player.name + " was eliminated in the arena!");
            }
        }
        checkWin();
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

    private static void choosePotatoHolder() {
        List<PlayerState> alive = PLAYERS.values().stream().filter(p -> p.alive).toList();
        if (alive.size() <= 1) { finishByRemaining(); return; }
        PlayerState next = alive.get(RANDOM.nextInt(alive.size()));
        potatoHolder = next.id; potatoTicks = 20 * 20;
        note(next.name + " received the potato!");
    }

    private static void checkWin() {
        if (!active) return;
        long alive = PLAYERS.values().stream().filter(p -> p.alive).count();
        if (alive <= 1) finishByRemaining();
        if (game == Game.AMONG_US) {
            long impostors = PLAYERS.values().stream().filter(p -> p.alive && "IMPOSTOR".equals(p.role)).count();
            long crew = PLAYERS.values().stream().filter(p -> p.alive && "CREWMATE".equals(p.role)).count();
            if (impostors == 0) end("CREWMATES WIN — impostor ejected!");
            else if (impostors >= crew) end("IMPOSTOR WINS!");
        }
    }

    private static void finishByRemaining() {
        List<PlayerState> alive = PLAYERS.values().stream().filter(p -> p.alive).toList();
        end(alive.isEmpty() ? "ROUND DRAW!" : alive.get(0).name + " WINS!");
    }
    private static void end(String result) { active=false; winner=result; status=result; note(result); }
    private static void note(String message) { log.add(0,message); while(log.size()>8) log.remove(log.size()-1); }

    public static synchronized JsonObject snapshot() {
        JsonObject out = new JsonObject();
        out.addProperty("game", game == null ? "" : game.name());
        out.addProperty("active", active); out.addProperty("status", status);
        out.addProperty("timer", timer); out.addProperty("winner", winner);
        out.addProperty("potatoHolder", potatoHolder); out.addProperty("potatoTicks", potatoTicks);
        out.addProperty("potatoPreviousHolder", potatoPreviousHolder);
        out.addProperty("meetingActive", meetingActive);
        out.addProperty("lightsSabotaged", lightsSabotaged); out.addProperty("sabotageTicks", sabotageTicks);
        out.addProperty("rpsPlayerA", rpsPlayerA); out.addProperty("rpsPlayerB", rpsPlayerB); out.addProperty("rpsRound", rpsRound);
        JsonObject voteData = new JsonObject(); votes.forEach(voteData::addProperty); out.add("votes", voteData);
        JsonArray people = new JsonArray();
        for (PlayerState p : PLAYERS.values()) {
            JsonObject item = new JsonObject();
            item.addProperty("id",p.id); item.addProperty("name",p.name); item.addProperty("role",p.role);
            item.addProperty("alive",p.alive); item.addProperty("ready",p.ready); item.addProperty("tasksDone",p.tasksDone);
            item.addProperty("health",p.health); item.addProperty("item",p.item); item.addProperty("eliminations",p.eliminations);
            item.addProperty("choice",p.choice); item.addProperty("score",p.score);
            JsonArray completed=new JsonArray();for(Integer index:p.completedTasks)completed.add(index);item.add("completedTasks",completed);
            people.add(item);
        }
        out.add("players",people);
        JsonArray areaPositions=new JsonArray();
        for(PartyMapEditor.Point point:mapArea){JsonArray coords=new JsonArray();coords.add(point.x());coords.add(point.y());coords.add(point.z());areaPositions.add(coords);}
        out.add("mapArea",areaPositions);
        JsonArray taskPositions=new JsonArray();
        for(PartyMapEditor.Point point:mapTasks){JsonArray coords=new JsonArray();coords.add(point.x());coords.add(point.y());coords.add(point.z());taskPositions.add(coords);}
        out.add("mapTasks",taskPositions);
        JsonArray messages = new JsonArray(); for(String line:log) messages.add(line);
        out.add("log",messages);
        return out;
    }

    public static synchronized void applySnapshot(JsonObject in) {
        if (in == null) return;
        try {
            game = Game.valueOf(in.get("game").getAsString());
            active = in.get("active").getAsBoolean(); status=in.get("status").getAsString();
            timer=in.get("timer").getAsInt(); winner=in.get("winner").getAsString();
            potatoHolder=in.get("potatoHolder").getAsString(); potatoTicks=in.get("potatoTicks").getAsInt();
            potatoPreviousHolder=in.has("potatoPreviousHolder") ? in.get("potatoPreviousHolder").getAsString() : "";
            meetingActive=in.has("meetingActive") && in.get("meetingActive").getAsBoolean();
            lightsSabotaged=in.has("lightsSabotaged") && in.get("lightsSabotaged").getAsBoolean();
            sabotageTicks=in.has("sabotageTicks")?in.get("sabotageTicks").getAsInt():0;
            rpsPlayerA=in.has("rpsPlayerA")?in.get("rpsPlayerA").getAsString():"";
            rpsPlayerB=in.has("rpsPlayerB")?in.get("rpsPlayerB").getAsString():"";
            rpsRound=in.has("rpsRound")?in.get("rpsRound").getAsInt():1;
            votes.clear(); if(in.has("votes") && in.get("votes").isJsonObject())
                in.getAsJsonObject("votes").entrySet().forEach(e -> votes.put(e.getKey(),e.getValue().getAsString()));
            PLAYERS.clear();
            for (var value : in.getAsJsonArray("players")) {
                JsonObject item=value.getAsJsonObject();
                PlayerState p=new PlayerState(item.get("id").getAsString(),item.get("name").getAsString());
                p.role=item.get("role").getAsString(); p.alive=item.get("alive").getAsBoolean();
                p.ready=!item.has("ready") || item.get("ready").getAsBoolean();
                p.tasksDone=item.get("tasksDone").getAsInt(); p.health=item.get("health").getAsInt();
                p.item=item.get("item").getAsString(); p.eliminations=item.get("eliminations").getAsInt();
                p.choice=item.has("choice")?item.get("choice").getAsString():"";
                p.score=item.has("score")?item.get("score").getAsInt():0;
                if(item.has("completedTasks")&&item.get("completedTasks").isJsonArray())
                    item.getAsJsonArray("completedTasks").forEach(v->p.completedTasks.add(v.getAsInt()));
                PLAYERS.put(p.id,p);
            }
            mapArea.clear();
            if(in.has("mapArea")&&in.get("mapArea").isJsonArray()) for(var value:in.getAsJsonArray("mapArea")){
                JsonArray coords=value.getAsJsonArray();if(coords.size()==3)mapArea.add(new PartyMapEditor.Point(coords.get(0).getAsInt(),coords.get(1).getAsInt(),coords.get(2).getAsInt()));
            }
            mapTasks.clear();
            if(in.has("mapTasks")&&in.get("mapTasks").isJsonArray()) for(var value:in.getAsJsonArray("mapTasks")){
                JsonArray coords=value.getAsJsonArray();if(coords.size()==3)mapTasks.add(new PartyMapEditor.Point(coords.get(0).getAsInt(),coords.get(1).getAsInt(),coords.get(2).getAsInt()));
            }
            log.clear(); in.getAsJsonArray("log").forEach(v->log.add(v.getAsString()));
        } catch (RuntimeException ignored) { }
    }
}
