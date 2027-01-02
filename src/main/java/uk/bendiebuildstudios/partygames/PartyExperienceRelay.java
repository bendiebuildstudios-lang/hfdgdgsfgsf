package uk.bendiebuildstudios.partygames;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** Independent, authenticated public mod-player roster. Never joins or leaves the private party. */
final class PartyExperienceRelay {
    private static final String URL="wss://minecraft-party-games-relay.justthisproductions.workers.dev/api/experiences/ws";
    private static final HttpClient HTTP=HttpClient.newHttpClient();
    private static volatile WebSocket socket;
    private static volatile List<PartyGamesRelayClient.Player> direct=List.of();
    private static volatile Set<String> busy=Set.of();
    private static volatile Map<String,Integer> hgPublic=Map.of();
    private static int lastHg=-1;
    static Map<String,Integer> hgPublic(){return hgPublic;}
    private static volatile String local="";
    private static volatile long generation, retry;
    private static volatile boolean opening;
    private static boolean lastBusy;
    private static long heartbeat;
    private static volatile CompletableFuture<Void> tail=CompletableFuture.completedFuture(null);
    private PartyExperienceRelay(){}
    static String localId(){return local;}
    static List<PartyGamesRelayClient.Player> directPlayers(){return direct;}
    static void sendHg(JsonObject j){if(!local.isBlank())send(j);}
    static List<PartyGamesRelayClient.Player> players(){
        var result=new ArrayList<>(PartyGamesRelayClient.players());
        for(var p:direct)if(result.stream().noneMatch(q->q.id().equals(p.id())))result.add(p);
        return List.copyOf(result);
    }
    static List<PartyGamesRelayClient.Player> directPeers(){
        var own=Minecraft.getInstance().getUser().getProfileId().toString();var result=new ArrayList<PartyGamesRelayClient.Player>();var seen=new HashSet<String>();
        for(var p:direct)if(!p.uuid().isBlank()&&!p.uuid().equals(own)&&!p.id().equals(local)&&seen.add(p.uuid()))result.add(p);
        return List.copyOf(result);
    }
    static List<PartyGamesRelayClient.Player> peers(){
        // A direct authenticated ID wins over the corresponding social-party ID.
        var own=Minecraft.getInstance().getUser().getProfileId().toString();var result=new ArrayList<>(directPeers());var seen=new HashSet<String>();for(var p:result)seen.add(p.uuid());
        for(var p:PartyGamesRelayClient.players())if(!p.uuid().isBlank()&&!p.uuid().equals(own)&&!p.id().equals(PartyGamesRelayClient.playerId())&&seen.add(p.uuid()))result.add(p);
        return List.copyOf(result);
    }
    static boolean member(String id){return id!=null&&!id.isBlank()&&(direct.stream().anyMatch(p->p.id().equals(id))||PartyGamesRelayClient.players().stream().anyMatch(p->p.id().equals(id)));}
    static boolean directPeer(String id){return direct.stream().anyMatch(p->p.id().equals(id));}
    static String selfFor(String peer){return directPeer(peer)?local:PartyGamesRelayClient.playerId();}
    static boolean unavailable(String peer){if(busy.contains(peer))return true;String uuid=players().stream().filter(p->p.id().equals(peer)).map(PartyGamesRelayClient.Player::uuid).findFirst().orElse("");return !uuid.isBlank()&&direct.stream().anyMatch(p->p.uuid().equals(uuid)&&busy.contains(p.id()));}
    static boolean ready(){return !local.isBlank()||PartyGamesRelayClient.hasPartyMembership();}
    static void tick(Minecraft mc){
        if(mc.player==null||mc.level==null){hgPublic=Map.of();lastHg=-1;HungerRelay.disconnected();PartyRideInvites.disconnected();if(socket!=null||opening){generation++;opening=false;var old=socket;socket=null;local="";direct=List.of();busy=Set.of();if(old!=null)old.abort();}return;}
        long now=System.currentTimeMillis();
        if(socket==null&&!opening&&now>=retry){
            opening=true;long attempt=++generation;retry=now+20000;
            PartyRewardService.verifiedProof().thenCompose(proof->HTTP.newWebSocketBuilder().buildAsync(URI.create(URL),new WebSocket.Listener(){
                private final StringBuilder frame=new StringBuilder();
                @Override public void onOpen(WebSocket ws){if(attempt!=generation){ws.abort();return;}socket=ws;opening=false;tail=CompletableFuture.completedFuture(null);proof.addProperty("type","hello");send(proof);ws.request(1);}
                @Override public CompletableFuture<?> onText(WebSocket ws,CharSequence chunk,boolean last){
                    if(socket==ws){if(frame.length()+chunk.length()>1000000){ws.abort();reset(ws);}else{frame.append(chunk);if(last){String data=frame.toString();frame.setLength(0);mc.execute(()->{if(socket==ws)receive(data);});}}}ws.request(1);return CompletableFuture.completedFuture(null);
                }
                @Override public CompletableFuture<?> onClose(WebSocket ws,int code,String reason){reset(ws);return CompletableFuture.completedFuture(null);}
                @Override public void onError(WebSocket ws,Throwable e){reset(ws);}
            })).whenComplete((ws,e)->{if(attempt==generation){opening=false;if(e!=null)retry=System.currentTimeMillis()+20000;}});
        }
        HungerPublicLobby.tick();PartyRideInvites.tick();
        boolean current=SharedPartyGame.busy()||PartyRideInvites.presenceBusy();
        if(!local.isBlank()&&(current!=lastBusy||now>=heartbeat)){lastBusy=current;heartbeat=now+30000;var j=new JsonObject();j.addProperty("type","availability");j.addProperty("busy",current);send(j);}
    }
    private static void reset(WebSocket ws){if(socket!=ws)return;socket=null;local="";direct=List.of();busy=Set.of();hgPublic=Map.of();lastHg=-1;Minecraft.getInstance().execute(()->{HungerRelay.disconnected();PartyRideInvites.disconnected();});retry=System.currentTimeMillis()+10000;}
    private static synchronized void send(JsonObject j){
        var ws=socket;if(ws==null||ws.isOutputClosed())return;String payload=j.toString();
        tail=tail.handle((a,e)->(Void)null).thenCompose(a->socket==ws&&!ws.isOutputClosed()?ws.sendText(payload,true).thenApply(v->(Void)null):CompletableFuture.completedFuture(null));
    }
    static void towerPublic(JsonObject message){if(!local.isBlank())send(message);}
    static void event(String event,String to,String field,String value){
        if(!directPeer(to)||to.equals(local)||local.isBlank())return;
        var j=new JsonObject();j.addProperty("type","event");j.addProperty("event",event);var d=new JsonObject();d.addProperty("to",to);d.addProperty(field,value);j.add("data",d);send(j);
    }
    private static void receive(String encoded){
        try{
            var j=JsonParser.parseString(encoded).getAsJsonObject();String type=j.get("type").getAsString();
            if(type.equals("connected")){local=j.get("playerId").getAsString();heartbeat=0;}
            if(j.has("players")){
                var pp=new ArrayList<PartyGamesRelayClient.Player>();var bb=new HashSet<String>();var hh=new LinkedHashMap<String,Integer>();
                for(var elem:j.getAsJsonArray("players")){var p=elem.getAsJsonObject();String id=p.get("id").getAsString();pp.add(new PartyGamesRelayClient.Player(id,p.get("name").getAsString(),false,p.get("uuid").getAsString()));if(p.has("busy")&&p.get("busy").getAsBoolean())bb.add(id);if(!id.equals(local)&&p.has("hgCount")&&p.get("hgCount").getAsInt()>0)hh.put(id,p.get("hgCount").getAsInt());}
                direct=List.copyOf(pp);busy=Set.copyOf(bb);hgPublic=Collections.unmodifiableMap(hh);
            }
            if(type.startsWith("hg_room_")){HungerRelay.receive(j);return;}
            if(type.equals("tower_schedule_public")){TowerShowPreparation.publicReceive(j);return;}
            if(!type.equals("event"))return;String actor=j.get("from").getAsString(),event=j.get("event").getAsString();var d=j.getAsJsonObject("data");
            if(!directPeer(actor)||actor.equals(local)||!d.get("to").getAsString().equals(local))return;
            var mc=Minecraft.getInstance();
            switch(event){
                
                case "checkers_action"->{var before=PartyCheckersState.incomingInvitation();PartyCheckersState.receiveRemoteAction(actor,d.get("move").getAsString());var after=PartyCheckersState.incomingInvitation();if(after!=null&&!after.equals(before)){if(mc.gui.screen()==null||mc.gui.screen() instanceof PartyCheckersScreen||mc.gui.screen() instanceof PartyCheckersInviteScreen)PartyCheckersScreen.openInvitations();else if(mc.player!=null)mc.player.sendSystemMessage(Component.literal("§eCheckers invitation received. Type /checkers to view it."));}}
                case "checkers_snapshot"->PartyCheckersState.applyRemoteSnapshot(actor,d.get("board").getAsString());
                case "quick_duel_action"->{var before=QuickDuelState.incomingInvitation();QuickDuelState.receiveAction(actor,d.get("action").getAsString());var after=QuickDuelState.incomingInvitation();if(after!=null&&!after.equals(before)){if(mc.gui.screen()==null||mc.gui.screen() instanceof QuickDuelScreen)QuickDuelScreen.open();else if(mc.player!=null)mc.player.sendSystemMessage(Component.literal("§eMini-game invitation received. Open Party Minigames to respond."));}}
                case "quick_duel_view"->QuickDuelState.receiveView(actor,d.get("view").getAsString());
                case "ride_invite"->PartyRideInvites.receive(actor,d.get("payload").getAsString());
            }
        }catch(RuntimeException ignored){}
    }
}
