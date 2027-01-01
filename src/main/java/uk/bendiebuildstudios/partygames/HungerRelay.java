package uk.bendiebuildstudios.partygames;

import com.google.gson.JsonObject;
import java.util.*;
import net.minecraft.client.Minecraft;

/** Authenticated independent experience membership. The social party socket is never touched. */
final class HungerRelay {
    private static String room="",inviteHost="",inviteName="";
    private static volatile List<PartyGamesRelayClient.Player> players=List.of();
    private static boolean locked,advertised;
    private static long invitationUntil;
    private HungerRelay(){}
    static String room(){return room;}
    static List<PartyGamesRelayClient.Player> players(){return players;}
    static String id(){return PartyExperienceRelay.localId();}
    static boolean connected(){return !room.isBlank()&&!id().isBlank();}
    static boolean host(){return connected()&&room.equals(id());}
    static boolean locked(){return locked;}
    static boolean advertised(){return advertised;}
    static boolean invitation(){return !inviteHost.isBlank()&&System.currentTimeMillis()<invitationUntil;}
    static String invitationName(){return inviteName;}
    static void decline(){inviteHost="";inviteName="";invitationUntil=0;}
    static List<PartyGamesRelayClient.Player> invitePeers(){return PartyExperienceRelay.directPlayers().stream().filter(p->!p.id().equals(id())&&players.stream().noneMatch(q->q.id().equals(p.id()))&&!PartyExperienceRelay.unavailable(p.id())).toList();}
    private static void send(String type,String field,String value){
        var j=new JsonObject();j.addProperty("type","hg_room_"+type);if(field!=null)j.addProperty(field,value);PartyExperienceRelay.sendHg(j);
    }
    static void create(){send("create",null,null);}
    static void join(String host){if(!connected())send("join","host",host);}
    static void accept(){if(invitation()){join(inviteHost);decline();}}
    static void invite(String target){if(host()&&!locked&&invitePeers().stream().anyMatch(p->p.id().equals(target)))send("invite","target",target);}
    static void leave(){if(connected())send("leave",null,null);}
    static void lock(){if(host()&&!locked){var j=new JsonObject();j.addProperty("type","hg_room_lock");var ids=new com.google.gson.JsonArray();for(var p:players)ids.add(p.id());j.add("members",ids);PartyExperienceRelay.sendHg(j);}}
    static void publicLobby(boolean value){if(host()&&!locked){var j=new JsonObject();j.addProperty("type","hg_room_public");j.addProperty("open",value);PartyExperienceRelay.sendHg(j);}}
    static void event(String event,JsonObject data){
        if(!connected())return;
        var j=new JsonObject();j.addProperty("type","hg_room_event");j.addProperty("event",event);j.add("data",data);PartyExperienceRelay.sendHg(j);
    }
    static void snapshot(JsonObject data){if(host())event("snapshot",data);}
    static void action(String action,String target,String choice){
        var d=new JsonObject();d.addProperty("action",action);if(target!=null)d.addProperty("target",target);if(choice!=null)d.addProperty("choice",choice);event("action",d);
    }
    static void receive(JsonObject j){
        try{
            String type=j.get("type").getAsString();
            if(type.equals("hg_room_invitation")){
                if(connected()||SharedPartyGame.busy())return;
                inviteHost=j.get("host").getAsString();inviteName=j.get("name").getAsString();invitationUntil=System.currentTimeMillis()+60000;
                var p=Minecraft.getInstance().player;if(p!=null)p.sendSystemMessage(net.minecraft.network.chat.Component.literal("§e"+inviteName+" invited you to Hunger Games. Open /hg to accept or decline."));
            }else if(type.equals("hg_room_roster")){
                String old=room;room=j.get("room").getAsString();locked=j.has("locked")&&j.get("locked").getAsBoolean();advertised=j.has("public")&&j.get("public").getAsBoolean();
                var next=new ArrayList<PartyGamesRelayClient.Player>();for(var item:j.getAsJsonArray("players")){
                    var q=item.getAsJsonObject();next.add(new PartyGamesRelayClient.Player(q.get("id").getAsString(),q.get("name").getAsString(),q.get("host").getAsBoolean(),q.get("uuid").getAsString()));
                }players=List.copyOf(next);
                if(!old.isBlank()&&room.isBlank())HungerPublicLobby.roomLost();
                else if(!room.isBlank())HungerPublicLobby.roomUpdated();
            }else if(type.equals("hg_room_event")){
                if(!connected()||!room.equals(j.get("room").getAsString()))return;
                String sender=j.get("from").getAsString(),event=j.get("event").getAsString();var d=j.getAsJsonObject("data");
                if(players.stream().noneMatch(p->p.id().equals(sender)))return;
                if(event.equals("lobby_state")&&!host()&&sender.equals(room))HungerPublicLobby.receiveState(sender,d);
                else if(event.equals("lobby_action")&&host())HungerPublicLobby.receiveAction(sender,d);
                else if(event.equals("snapshot")&&!host()&&sender.equals(room))PartyMinigameState.applyIndependentHungerSnapshot(d);
                else if(event.equals("action")&&host())PartyMinigameState.receiveAction(sender,d);
            }
        }catch(RuntimeException ignored){}
    }
    static void disconnected(){
        if(!room.isBlank()){room="";players=List.of();locked=false;advertised=false;HungerPublicLobby.roomLost();}
        decline();
    }
}
