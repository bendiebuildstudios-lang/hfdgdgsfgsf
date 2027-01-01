package uk.bendiebuildstudios.partygames;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** Pre-round HG/BR lobby: discovery is opt-in, membership is voluntary, host owns votes and duos. */
final class HungerPublicLobby {
    private static final Map<String,String> votes=new LinkedHashMap<>(), partners=new LinkedHashMap<>(), invitations=new LinkedHashMap<>();
    private static List<String> maps=List.of();
    private static String room="", pendingHost="", pendingNonce="";
    private static long pendingUntil,createUntil;
    private static boolean created, open, duos=true, publicLobby, joinRequested, launchPending,lockRequested;
    private static long nextPublish;
    private static Set<String> matchMembers=Set.of();
    private static Map<String,String> matchPartners=Map.of();
    private static boolean matchLocked;
    private static boolean localLaunchPending,localPractice;
    private static boolean localDuos;private static List<String> localMaps=List.of();private static String localVote="";
    private HungerPublicLobby(){}
    static void tell(String message){var p=Minecraft.getInstance().player;if(p!=null)p.sendSystemMessage(Component.literal("§e"+message));}
    static boolean active(){return open&&HungerRelay.connected()&&room.equals(HungerRelay.room());}
    static boolean publicLobby(){return publicLobby&&active();}
    static boolean duos(){return duos;}
    static List<String> maps(){return maps;}
    static Map<String,String> partners(){return Map.copyOf(partners);}
    static Map<String,String> invites(){return Map.copyOf(invitations);}
    static Map<String,String> votes(){return Map.copyOf(votes);}
    static boolean joining(){return joinRequested&&System.currentTimeMillis()<pendingUntil;}
    static boolean creating(){return created&&!HungerRelay.connected();}
    static String self(){return HungerRelay.id();}
    private static boolean host(){return HungerRelay.host();}
    private static boolean member(String id){return HungerRelay.players().stream().anyMatch(p->p.id().equals(id));}
    private static Set<String> members(){var ids=new LinkedHashSet<String>();for(var p:HungerRelay.players())ids.add(p.id());return ids;}
    private static boolean readyMap(String map,int count){
        try{
            var j=com.google.gson.JsonParser.parseString(HungerGamesMapManager.exportArenaJson(map)).getAsJsonObject();
            return j.getAsJsonArray("spawns").size()>=Math.max(2,count)
              &&j.has("warpCommand")&&!HungerGamesMapManager.safeWarp(j.get("warpCommand").getAsString()).isBlank()
              &&!j.get("warpCommand").getAsString().isBlank();
        }catch(RuntimeException invalid){return false;}
    }
    static void openScreen(){
        if(!active()&&!HungerRelay.connected()){localDuos=PartyMinigameState.hungerDuos();refreshLocalMaps();}
        Minecraft.getInstance().gui.setScreen(new HungerLobbyScreen());
    }
    private static void refreshLocalMaps(){
        var available=new ArrayList<String>();
        for(String map:HungerGamesMapManager.mapNames())try{
            var j=com.google.gson.JsonParser.parseString(HungerGamesMapManager.exportArenaJson(map)).getAsJsonObject();
            if(j.getAsJsonArray("spawns").size()>0||j.getAsJsonArray("chests").size()>0||j.has("min")||j.has("max")||!map.equalsIgnoreCase("default"))available.add(map);
        }catch(RuntimeException ignored){}
        if(localMaps.isEmpty()||!available.containsAll(localMaps)||localMaps.size()<Math.min(3,available.size())){
            Collections.shuffle(available);localMaps=List.copyOf(available.subList(0,Math.min(3,available.size())));
        }
        if(!localMaps.contains(localVote))localVote=localMaps.isEmpty()?"":localMaps.getFirst();
    }
    static List<String> localMaps(){return localMaps;}
    static String localVote(){return localVote;}
    static boolean localDuos(){return localDuos;}
    static void localVote(String map){if(localMaps().contains(map))localVote=map;}
    static void toggleLocalDuos(){localDuos=!localDuos;}
    static void launchLocal(){
        if(active()||HungerRelay.connected()||SharedPartyGame.busy()){tell("Use /leavegame before local practice.");return;}
        refreshLocalMaps();
        if(localVote.isBlank()||!HungerGamesMapManager.selectForMenu(localVote)){tell("Create a saved arena with /hgmap create <name> first.");return;}
        if(!PartyMinigameState.setHungerDuos(localDuos))return;
        localLaunchPending=true;
        PartyMinigameState.startLocalHungerLobby();
        if(PartyMinigameState.active())Minecraft.getInstance().gui.setScreen(null);
        else localLaunchPending=false;
    }
    static boolean localPractice(){return localPractice;}

    static void create(){
        if(SharedPartyGame.busy()){tell("Use /leavegame before opening a Hunger Games lobby.");return;}
        if(HungerRelay.connected()){tell("You are already in a Hunger Games room.");return;}
        if(HungerRelay.id().isBlank()){tell("Connecting to the mod-player service; try again in a moment.");return;}
        publicLobby=false;created=true;createUntil=System.currentTimeMillis()+25000;launchPending=false;joinRequested=false;
        HungerRelay.create();
    }
    private static void beginHost(){
        if(!host()||!HungerRelay.connected()||SharedPartyGame.busy())return;
        var available=new ArrayList<>(HungerGamesMapManager.mapNames().stream().filter(m->readyMap(m,2)).toList());
        Collections.shuffle(available);maps=List.copyOf(available.subList(0,Math.min(3,available.size())));
        room=HungerRelay.room();created=false;open=true;duos=true;votes.clear();partners.clear();invitations.clear();publish();
    }
    static void togglePublic(){
        if(active()&&host()){HungerRelay.publicLobby(!publicLobby);}
    }
    static void toggleDuos(){
        if(active()&&host()){duos=!duos;partners.clear();invitations.clear();publish();}
    }
    static void action(String kind,String value){
        if(!active())return;
        var d=new JsonObject();d.addProperty("kind",kind);d.addProperty("value",value);d.addProperty("room",room);
        if(host())receiveAction(self(),d);else HungerRelay.event("lobby_action",d);
    }
    static void receiveAction(String actor,JsonObject d){
        if(!active()||!host()||!member(actor))return;
        try{
            if(!d.get("room").getAsString().equals(room))return;
            var kind=d.get("kind").getAsString();var value=d.get("value").getAsString();
            switch(kind){
                case "vote"->{if(maps.contains(value))votes.put(actor,value);}
                case "invite"->{if(duos&&member(value)&&!actor.equals(value)&&!partners.containsKey(actor)&&!partners.containsKey(value))invitations.put(actor,value);}
                case "accept"->{
                    if(duos&&actor.equals(invitations.get(value))&&member(value)&&!partners.containsKey(actor)&&!partners.containsKey(value)){
                        partners.put(actor,value);partners.put(value,actor);
                        invitations.entrySet().removeIf(e->e.getKey().equals(actor)||e.getKey().equals(value)||e.getValue().equals(actor)||e.getValue().equals(value));
                    }
                }
                case "decline"->{if(actor.equals(invitations.get(value)))invitations.remove(value);}
                case "unpair"->{String other=partners.remove(actor);if(other!=null)partners.remove(other);}
                default->{return;}
            }
            publish();
        }catch(RuntimeException ignored){}
    }
    private static void put(JsonObject j,String field,Map<String,String> map){var data=new JsonObject();map.forEach(data::addProperty);j.add(field,data);}
    private static void read(JsonObject j,String field,Map<String,String> into){
        into.clear();if(j.has(field)&&j.get(field).isJsonObject())for(var e:j.getAsJsonObject(field).entrySet())into.put(e.getKey(),e.getValue().getAsString());
    }
    private static void publish(){
        if(!host()||!open)return;
        var j=new JsonObject();j.addProperty("room",room);j.addProperty("open",true);j.addProperty("duos",duos);j.addProperty("public",publicLobby);
        var m=new JsonArray();maps.forEach(m::add);j.add("maps",m);put(j,"votes",votes);put(j,"partners",partners);put(j,"invites",invitations);
        HungerRelay.event("lobby_state",j);
    }
    static void receiveState(String sender,JsonObject d){
        if(host()||!HungerRelay.players().stream().anyMatch(p->p.host()&&p.id().equals(sender)))return;
        try{
            if(!d.get("room").getAsString().equals(HungerRelay.room()))return;
            if(!d.get("open").getAsBoolean()){reset();return;}
            if(SharedPartyGame.busy())return;
            room=d.get("room").getAsString();duos=d.get("duos").getAsBoolean();open=true;publicLobby=d.get("public").getAsBoolean();
            var options=new ArrayList<String>();for(var e:d.getAsJsonArray("maps"))if(options.size()<3)options.add(e.getAsString());maps=List.copyOf(options);
            read(d,"votes",votes);read(d,"partners",partners);read(d,"invites",invitations);
            if(joinRequested){joinRequested=false;openScreen();}
        }catch(RuntimeException ignored){}
    }
    static String voteWinner(){
        var ordered=new ArrayList<>(maps);var hostVote=votes.get(self());
        ordered.sort(Comparator.<String>comparingLong(m->votes.values().stream().filter(m::equals).count()).reversed().thenComparing(m->!m.equals(hostVote)));
        return ordered.isEmpty()?"":ordered.getFirst();
    }
    static void launch(){
        if(!active()||!host()||SharedPartyGame.busy()||lockRequested)return;
        var ids=members();
        if(ids.size()<2){tell("At least two players must join first.");return;}
        if(duos&&ids.size()==2&&partners.containsKey(self())){tell("Your accepted duo needs another opponent, or choose Solos.");return;}
        String winner=voteWinner();if(winner.isBlank()||!readyMap(winner,ids.size())){tell("Winning arena needs a saved warp and enough podium pads.");return;}
        lockRequested=true;HungerRelay.lock();
    }
    private static void launchLocked(){
        lockRequested=false;
        var ids=members();String winner=voteWinner();
        if(ids.size()<2||winner.isBlank()||!readyMap(winner,ids.size())||!HungerGamesMapManager.selectForMenu(winner)||!PartyMinigameState.setHungerDuos(duos)){
            tell("Lobby or map changed. Reopen Hunger Games and try again.");HungerRelay.leave();return;
        }
        // Respect mutually accepted pairs. Randomly pair the remaining players at lock time.
        partners.entrySet().removeIf(e->!ids.contains(e.getKey())||!ids.contains(e.getValue())||!e.getKey().equals(partners.get(e.getValue())));
        if(duos){var unpaired=new ArrayList<>(ids.stream().filter(id->!partners.containsKey(id)).toList());Collections.shuffle(unpaired);
            for(int n=0;n+1<unpaired.size()&&ids.size()>2;n+=2){String x=unpaired.get(n),y=unpaired.get(n+1);partners.put(x,y);partners.put(y,x);}
        }else partners.clear();
        matchMembers=Set.copyOf(ids);matchPartners=Map.copyOf(partners);matchLocked=true;launchPending=true;open=false;publicLobby=false;
        PartyMinigameState.start(PartyMinigameState.Game.HUNGER_GAMES,HungerRelay.players());
        if(!PartyMinigameState.active()){matchLocked=false;launchPending=false;HungerRelay.leave();}
        else Minecraft.getInstance().gui.setScreen(null);
    }
    static boolean beginMatch(){localPractice=localLaunchPending;localLaunchPending=false;boolean lock=launchPending;launchPending=false;if(!lock){matchLocked=false;matchMembers=Set.of();matchPartners=Map.of();}return lock;}
    static boolean lockedMatch(){return matchLocked;}
    static boolean matchMember(String id){return !matchLocked||matchMembers.contains(id);}
    static String matchPartner(String id){return matchPartners.get(id);}
    private static void reset(){open=false;publicLobby=false;maps=List.of();votes.clear();partners.clear();invitations.clear();room="";created=false;joinRequested=false;lockRequested=false;}
    static void closeLobby(){HungerRelay.leave();reset();}
    static void roomLost(){reset();PartyMinigameState.independentHungerDisconnected();}
    static void roomUpdated(){
        if(HungerRelay.host()&&created&&!open&&!HungerRelay.locked())beginHost();
        if(HungerRelay.locked()&&host()&&lockRequested){launchLocked();return;}
        if(lockRequested&&!HungerRelay.locked()){lockRequested=false;tell("Lobby changed; lock the vote again.");}
        if(HungerRelay.locked()){open=false;publicLobby=false;return;}
        if(active()&&host()){publicLobby=HungerRelay.advertised();publish();}
    }
    static void tick(){
        long now=System.currentTimeMillis();
        if(created&&host()&&HungerRelay.connected())beginHost();
        else if(created&&now>=createUntil){created=false;tell("Could not create the Hunger Games lobby. Try again.");}
        if(joinRequested&&now>=pendingUntil){joinRequested=false;pendingHost="";pendingNonce="";}
        if(open&&(!HungerRelay.connected()||!room.equals(HungerRelay.room())))reset();
        if(open&&SharedPartyGame.busy()){HungerRelay.leave();reset();return;}
        if(HungerRelay.connected()&&HungerRelay.locked()&&!PartyMinigameState.active()&&PartyMinigameState.game()==PartyMinigameState.Game.HUNGER_GAMES&&PartyMinigameState.independentHungerRound()&&!PartyMinigameState.resultVisible()){HungerRelay.leave();return;}
        if(!active()||!host())return;
        var ids=members();
        votes.keySet().retainAll(ids);
        partners.entrySet().removeIf(e->!ids.contains(e.getKey())||!ids.contains(e.getValue()));
        invitations.entrySet().removeIf(e->!ids.contains(e.getKey())||!ids.contains(e.getValue()));
        if(now>=nextPublish){nextPublish=now+1000;publish();}
    }
    static int publicCount(){return publicLobby()&&host()?Math.min(64,HungerRelay.players().size()):0;}
    static void requestJoin(String hostId){
        if(HungerRelay.connected()||SharedPartyGame.busy()||joining()){tell("Use /leavegame before joining another experience.");return;}
        if(!PartyExperienceRelay.hgPublic().containsKey(hostId))return;
        pendingUntil=System.currentTimeMillis()+25000;joinRequested=true;HungerRelay.join(hostId);
    }
    static void acceptInvite(){
        if(HungerRelay.connected()||SharedPartyGame.busy())return;
        pendingUntil=System.currentTimeMillis()+25000;joinRequested=true;HungerRelay.accept();
    }
    // Legacy social-party HG packet is deliberately ignored: independent rooms carry all state.
    static void direct(String event,String actor,String payload){}
}
