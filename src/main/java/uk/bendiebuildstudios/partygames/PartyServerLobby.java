package uk.bendiebuildstudios.partygames;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;

/** Observes the real server command, leaving all party management on the server. */
final class PartyServerLobby {
    record Member(String name,UUID uuid,boolean leader,boolean local){}
    record Companion(String pet,int dye,long expires){}
    private static final Map<UUID,Companion> companions=new HashMap<>();
    private static final Map<UUID,Companion> serverCompanions=new HashMap<>();
    private static String room="";
    private static long advertiseUntil,nextPresence;
    private static boolean presencePending;
    private static PartyListParser parser;
    private static ClientPacketListener source;
    private static int waited,quiet,heartbeat;
    private static String lobby="",advertised="";
    private static List<Member> members=List.of();
    private static String status="";

    static void begin(){
        var mc=Minecraft.getInstance();
        if(mc.getConnection()==null||mc.player==null)return;
        source=mc.getConnection();
        parser=new PartyListParser(source.getOnlinePlayers().stream().map(p->p.getProfile().name()).toList());
        waited=quiet=0;
        status="Reading the server's party list...";
    }
    static void refresh(){
        var mc=Minecraft.getInstance();
        if(mc.getConnection()==null||mc.player==null)return;
        begin();
        mc.player.connection.sendCommand("party list");
    }
    static void accept(String line){
        if(parser!=null&&parser.accept(line))quiet=0;
    }
    static List<Member> members(){return members;}
    static String status(){return status;}
    static boolean waiting(){return parser!=null;}
    static boolean knownPet(String pet){
        return pet!=null&&pet.length()<=80&&pet.matches("[a-z0-9_]*")&&
            (pet.isEmpty()||List.of("wolf","mini_bee","villager","slime","enderman","ender_dragon","fox","axolotl","panda","turtle","parrot","toy_duck").contains(pet)||CosmeticProfile.isNpcPet(pet));
    }
    static Companion companion(Member member){
        if(member.local())return new Companion(CosmeticProfile.equipped(),CosmeticProfile.dye(),Long.MAX_VALUE);
        if(member.uuid()==null)return null;
        var value=serverCompanions.get(member.uuid());
        if(value==null||value.expires()<=System.currentTimeMillis())value=companions.get(member.uuid());
        return value!=null&&value.expires()>System.currentTimeMillis()?value:null;
    }
    static void acceptPet(String sender,JsonObject data){
        if(!PartyGamesRelayClient.isConnected()||!Objects.equals(lobby,PartyGamesRelayClient.lobbyCode()))return;
        try{
            var peer=PartyGamesRelayClient.players().stream().filter(p->p.id().equals(sender)).findFirst().orElse(null);
            if(peer==null)return;
            var id=UUID.fromString(peer.uuid());
            String pet=data.get("pet").getAsString();
            if(!knownPet(pet))return;
            int dye=Math.max(0,Math.min(9,data.has("dye")?data.get("dye").getAsInt():0));
            if(companions.size()<256||companions.containsKey(id))companions.put(id,new Companion(pet,dye,System.currentTimeMillis()+30000));
        }catch(RuntimeException ignored){}
    }
    private static void startPresence(Minecraft mc){
        String next="";
        // Only publish after an explicit party-list request; the raw roster and
        // connection address stay local. Share only the equipped cosmetic.
        if(members.size()>1&&mc.getCurrentServer()!=null){
            try{
                String roster=members.stream().map(m->m.name().toLowerCase(Locale.ROOT)).sorted().collect(java.util.stream.Collectors.joining("\n"));
                String description=mc.getCurrentServer().ip.toLowerCase(Locale.ROOT)+"\n"+roster;
                next=HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(description.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
            }catch(java.security.NoSuchAlgorithmException ignored){}
        }
        if(!next.equals(room)){room=next;serverCompanions.clear();}
        advertiseUntil=System.currentTimeMillis()+120_000;nextPresence=0;
    }
    private static void tickPresence(Minecraft mc){
        long now=System.currentTimeMillis();
        if(mc.gui.screen() instanceof PartyServerLobbyScreen)advertiseUntil=now+120_000;
        if(room.isEmpty()||now>=advertiseUntil||presencePending||now<nextPresence)return;
        String pet=CosmeticProfile.equipped();
        if(!knownPet(pet))pet="";
        final String requestedRoom=room;
        final ClientPacketListener connection=source;
        var data=new JsonObject();data.addProperty("room",requestedRoom);data.addProperty("pet",pet);data.addProperty("dye",CosmeticProfile.dye());
        presencePending=true;nextPresence=now+15_000;
        PartyRewardService.authorizedRequest("/api/party/presence",data).whenComplete((response,error)->mc.execute(()->{
            presencePending=false;
            if(!Objects.equals(room,requestedRoom)||connection!=source||error!=null||response==null||response.statusCode()!=200)return;
            try{
                var entries=JsonParser.parseString(response.body()).getAsJsonObject().getAsJsonObject("companions");
                serverCompanions.clear();
                for(var member:members){
                    if(member.uuid()==null||member.local())continue;
                    var raw=entries.get(member.uuid().toString());
                    if(raw==null||!raw.isJsonObject())continue;
                    var item=raw.getAsJsonObject();
                    String selected=item.get("pet").getAsString();
                    if(!knownPet(selected))continue;
                    int dye=Math.max(0,Math.min(9,item.get("dye").getAsInt()));
                    long expires=Math.min(System.currentTimeMillis()+45000,item.get("expires").getAsLong());
                    serverCompanions.put(member.uuid(),new Companion(selected,dye,expires));
                }
            }catch(RuntimeException ignored){}
        }));
    }
    static void tick(Minecraft mc){
        if(source!=mc.getConnection()){
            parser=null;members=List.of();source=mc.getConnection();status="";companions.clear();serverCompanions.clear();room="";advertised="";
        }
        String next=PartyGamesRelayClient.isConnected()?PartyGamesRelayClient.lobbyCode():"";
        if(!next.equals(lobby)){lobby=next;companions.clear();advertised="";heartbeat=0;}
        if(!lobby.isEmpty()&&mc.player!=null){
            String pet=CosmeticProfile.equipped();int dye=CosmeticProfile.dye();
            String signature=pet+"|"+dye+"|"+PartyGamesRelayClient.players().size();
            if(!advertised.equals(signature)||++heartbeat>=150){
                if(knownPet(pet))PartyGamesRelayClient.sendCompanionPresence(pet,dye);
                advertised=signature;heartbeat=0;
            }
        }
        tickPresence(mc);
        if(parser==null)return;
        waited++;quiet++;
        if((parser.recognized()&&quiet>=14&&(!parser.names().isEmpty()||parser.noParty()))||waited>=120){
            var result=parser;parser=null;
            if(mc.player==null||source==null)return;
            Map<String,Member> list=new LinkedHashMap<>();
            String self=mc.player.getGameProfile().name();
            UUID local=mc.player.getUUID();
            for(String name:result.names()){
                var entry=source.getOnlinePlayers().stream().filter(p->p.getProfile().name().equalsIgnoreCase(name)).findFirst().orElse(null);
                boolean own=name.equalsIgnoreCase(self);
                UUID id=own?local:entry==null?null:entry.getProfile().id();
                list.put(name.toLowerCase(Locale.ROOT),new Member(name,id,name.equalsIgnoreCase(result.leader()),own));
            }
            if(result.recognized()&&(result.noParty()||!list.isEmpty()))list.putIfAbsent(self.toLowerCase(Locale.ROOT),new Member(self,local,false,true));
            List<Member> ordered=new ArrayList<>(list.values());
            ordered.sort(Comparator.comparingInt(m->m.local()?0:m.leader()?1:2));
            members=List.copyOf(ordered);
            startPresence(mc);
            status=result.noParty()?"You're not in a server party":
                list.isEmpty()?"Couldn't read the party list. Check the response in chat and try again.":
                members.size()+" "+(members.size()==1?"member":"members")+" in your server party";
            if(mc.gui.screen() instanceof PartyServerLobbyScreen screen)screen.refreshMembers();
            else if(mc.gui.screen()==null||mc.gui.screen() instanceof net.minecraft.client.gui.screens.ChatScreen)
                mc.gui.setScreen(new PartyServerLobbyScreen());
        }
    }
}
