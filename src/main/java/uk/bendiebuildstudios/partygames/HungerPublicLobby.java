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
    private static boolean created, open, duos=true, publicLobby, joinRequested, launchPending;
    private static long nextPublish;
    private static Set<String> matchMembers=Set.of();
    private static Map<String,String> matchPartners=Map.of();
    private static boolean matchLocked;
    private static boolean localLaunchPending,localPractice;
    private static boolean localDuos;private static List<String> localMaps=List.of();private static String localVote="";
    private HungerPublicLobby(){}
    static void tell(String message){var p=Minecraft.getInstance().player;if(p!=null)p.sendSystemMessage(Component.literal("§e"+message));}
    static boolean active(){return open&&PartyGamesRelayClient.hasPartyMembership()&&room.equals(PartyGamesRelayClient.lobbyCode());}
    static boolean publicLobby(){return publicLobby&&active();}
    static boolean duos(){return duos;}
    static List<String> maps(){return maps;}
    static Map<String,String> partners(){return Map.copyOf(partners);}
    static Map<String,String> invites(){return Map.copyOf(invitations);}
    static Map<String,String> votes(){return Map.copyOf(votes);}
    static boolean joining(){return joinRequested&&System.currentTimeMillis()<pendingUntil;}
    static boolean creating(){return created&&!PartyGamesRelayClient.hasPartyMembership();}
    static String self(){return PartyGamesRelayClient.playerId();}
    private static boolean host(){return PartyGamesRelayClient.isHost();}
    private static boolean member(String id){return PartyGamesRelayClient.players().stream().anyMatch(p->p.id().equals(id));}
    private static Set<String> members(){var ids=new LinkedHashSet<String>();for(var p:PartyGamesRelayClient.players())ids.add(p.id());return ids;}
    private static boolean readyMap(String map,int count){
        try{
            var j=com.google.gson.JsonParser.parseString(HungerGamesMapManager.exportArenaJson(map)).getAsJsonObject();
            return j.getAsJsonArray("spawns").size()>=Math.max(2,count)
              &&j.has("warpCommand")&&!HungerGamesMapManager.safeWarp(j.get("warpCommand").getAsString()).isBlank()
              &&!j.get("warpCommand").getAsString().isBlank();
        }catch(RuntimeException invalid){return false;}
    }
    static void openScreen(){
        if(!active()&&!PartyGamesRelayClient.isConnected()){localDuos=PartyMinigameState.hungerDuos();refreshLocalMaps();}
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
        if(active()||PartyGamesRelayClient.isConnected()||SharedPartyGame.busy()){tell("Use /leavegame and leave any multiplayer party before local practice.");return;}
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
        if(PartyGamesRelayClient.isConnected()&&!host()){tell("Ask your party host to open Hunger Games.");return;}
        publicLobby=false;created=true;createUntil=System.currentTimeMillis()+25000;launchPending=false;joinRequested=false;
        if(PartyGamesRelayClient.hasPartyMembership()){beginHost();return;}
        PartyGamesRelayClient.createLobby(Minecraft.getInstance().getUser().getName());
    }
    private static void beginHost(){
        if(!host()||!PartyGamesRelayClient.hasPartyMembership()||SharedPartyGame.busy())return;
        var available=new ArrayList<>(HungerGamesMapManager.mapNames().stream().filter(m->readyMap(m,2)).toList());
        Collections.shuffle(available);maps=List.copyOf(available.subList(0,Math.min(3,available.size())));
        room=PartyGamesRelayClient.lobbyCode();created=false;open=true;duos=true;votes.clear();partners.clear();invitations.clear();publish();
    }
    static void togglePublic(){
        if(active()&&host()){publicLobby=!publicLobby;publish();}
    }
    static void toggleDuos(){
        if(active()&&host()){duos=!duos;partners.clear();invitations.clear();publish();}
    }
    static void action(String kind,String value){
        if(!active())return;
        var d=new JsonObject();d.addProperty("kind",kind);d.addProperty("value",value);d.addProperty("room",room);
        if(host())receiveAction(self(),d);else PartyGamesRelayClient.sendHungerLobby("hg_lobby_action",d,false);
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
        PartyGamesRelayClient.sendHungerLobby("hg_lobby_state",j,true);
    }
    static void receiveState(String sender,JsonObject d){
        if(host()||!PartyGamesRelayClient.players().stream().anyMatch(p->p.host()&&p.id().equals(sender)))return;
        try{
            if(!d.get("room").getAsString().equals(PartyGamesRelayClient.lobbyCode()))return;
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
        if(!active()||!host()||SharedPartyGame.busy())return;
        var ids=members();
        if(ids.size()<2){tell("At least two players must join first.");return;}
        if(duos&&(ids.size()<4||ids.stream().anyMatch(id->!partners.containsKey(id)||!ids.contains(partners.get(id))||!id.equals(partners.get(partners.get(id)))))){
            tell("Duos need at least two complete teams. Each player must accept a duo invite.");return;
        }
        String winner=voteWinner();if(winner.isBlank()||!readyMap(winner,ids.size())){tell("Winning arena needs a saved warp and enough podium pads.");return;}
        if(!HungerGamesMapManager.selectForMenu(winner)){tell("Winning map is no longer available.");return;}
        if(!PartyMinigameState.setHungerDuos(duos))return;
        matchMembers=Set.copyOf(ids);matchPartners=Map.copyOf(partners);matchLocked=true;launchPending=true;
        closeAdvertisement();open=false;
        PartyGamesRelayClient.sendMinigameMapVoteResult(PartyMinigameState.Game.HUNGER_GAMES,winner,HungerGamesMapManager.exportArenaJson(winner));
        PartyGamesMenuScreen.startMinigameWithMap(PartyMinigameState.Game.HUNGER_GAMES,winner);
        if(!PartyMinigameState.active()){matchLocked=false;launchPending=false;open=true;publish();}
        else Minecraft.getInstance().gui.setScreen(null);
    }
    static boolean beginMatch(){localPractice=localLaunchPending;localLaunchPending=false;boolean lock=launchPending;launchPending=false;if(!lock){matchLocked=false;matchMembers=Set.of();matchPartners=Map.of();}return lock;}
    static boolean lockedMatch(){return matchLocked;}
    static boolean matchMember(String id){return !matchLocked||matchMembers.contains(id);}
    static String matchPartner(String id){return matchPartners.get(id);}
    static void closeAdvertisement(){
        publicLobby=false;var j=new JsonObject();j.addProperty("room",room);j.addProperty("open",false);
        if(host())PartyGamesRelayClient.sendHungerLobby("hg_lobby_state",j,true);
    }
    private static void reset(){open=false;publicLobby=false;maps=List.of();votes.clear();partners.clear();invitations.clear();room="";}
    static void closeLobby(){if(host())closeAdvertisement();reset();}
    static void tick(){
        long now=System.currentTimeMillis();
        if(created&&host()&&PartyGamesRelayClient.hasPartyMembership())beginHost();
        else if(created&&now>=createUntil){created=false;tell("Could not create the Hunger Games party. Try again.");}
        if(joinRequested&&now>=pendingUntil){joinRequested=false;pendingHost="";pendingNonce="";}
        if(open&&(!PartyGamesRelayClient.hasPartyMembership()||!room.equals(PartyGamesRelayClient.lobbyCode())))reset();
        if(open&&SharedPartyGame.busy()){if(host())closeAdvertisement();reset();}
        if(!active()||!host())return;
        var ids=members();
        votes.keySet().retainAll(ids);
        partners.entrySet().removeIf(e->!ids.contains(e.getKey())||!ids.contains(e.getValue()));
        invitations.entrySet().removeIf(e->!ids.contains(e.getKey())||!ids.contains(e.getValue()));
        if(now>=nextPublish){nextPublish=now+1000;publish();}
    }
    static int publicCount(){return publicLobby()&&host()?Math.min(64,PartyGamesRelayClient.players().size()):0;}
    static void requestJoin(String hostId){
        if(PartyGamesRelayClient.isConnected()||SharedPartyGame.busy()||joining()){tell("Leave your current party or use /leavegame before joining another experience.");return;}
        if(!PartyExperienceRelay.hgPublic().containsKey(hostId))return;
        pendingHost=hostId;pendingNonce=UUID.randomUUID().toString();pendingUntil=System.currentTimeMillis()+25000;joinRequested=true;
        PartyExperienceRelay.event("hg_public_join",hostId,"request",pendingNonce);
    }
    static void direct(String event,String actor,String payload){
        if(event.equals("hg_public_join")){
            if(!publicLobby()||!host()||PartyGamesRelayClient.players().size()>=64||!payload.matches("[0-9a-f-]{36}"))return;
            PartyExperienceRelay.event("hg_public_ticket",actor,"ticket",payload+":"+room);
        }else if(event.equals("hg_public_ticket")){
            if(!joining()||!actor.equals(pendingHost)||PartyGamesRelayClient.isConnected()||SharedPartyGame.busy())return;
            String[] parts=payload.split(":",-1);if(parts.length!=2||!parts[0].equals(pendingNonce)||!parts[1].matches("[A-HJ-NP-Z2-9]{6}"))return;
            pendingHost="";pendingNonce="";
            PartyGamesRelayClient.joinLobby(parts[1],Minecraft.getInstance().getUser().getName());
        }
    }
}
