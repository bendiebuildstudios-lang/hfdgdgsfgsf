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
    record Activity(String id,String kind,long started){
        long age(){return Math.max(0,System.currentTimeMillis()-started);}
        boolean visible(boolean pet){return age()<(pet?3000:4500);}
        JsonObject json(){var value=new JsonObject();value.addProperty("id",id);value.addProperty("kind",kind);return value;}
    }
    private static final List<String> EMOTES=List.of("wave","dance","celebrate");
    private static final List<String> PARTICLES=List.of("particle_hearts","particle_sparkles","particle_stars","particle_notes","particle_fireflies");
    private static final Map<UUID,Activity> remoteEmotes=new HashMap<>(),remoteParticles=new HashMap<>();
    private static Activity localEmote,localParticle;
    private static String ticket="";
    private static boolean lastLive;
    private static long refreshAt;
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
        if(Minecraft.getInstance().gui.screen() instanceof PartyServerLobbyScreen){
            String plain=line.toLowerCase(Locale.ROOT).strip();
            if(plain.startsWith("party:")&&(plain.contains("joined your party")||plain.contains("left your party")||plain.contains("joined the party")||plain.contains("left the party")||
                plain.contains("disbanded")||plain.contains("removed from")||plain.contains("kicked from")))
                refreshAt=System.currentTimeMillis()+1000;
        }
    }
    static void emote(String kind){
        if(!EMOTES.contains(kind)||!(Minecraft.getInstance().gui.screen() instanceof PartyServerLobbyScreen))return;
        if(localEmote!=null&&localEmote.age()<750)return;
        localEmote=new Activity(UUID.randomUUID().toString(),kind,System.currentTimeMillis());nextPresence=0;
    }
    static void petReaction(){
        if(CosmeticProfile.equipped().isBlank()||!(Minecraft.getInstance().gui.screen() instanceof PartyServerLobbyScreen))return;
        if(localParticle!=null&&localParticle.age()<750)return;
        String kind=CosmeticProfile.equippedParticleEffect();
        if(!PARTICLES.contains(kind))kind="particle_hearts";
        localParticle=new Activity(UUID.randomUUID().toString(),kind,System.currentTimeMillis());nextPresence=0;
    }
    static Activity action(Member member,boolean pet){
        Activity activity=member.local()?(pet?localParticle:localEmote):(pet?remoteParticles:remoteEmotes).get(PartyLobbySkins.uuid(member));
        return activity!=null&&activity.visible(pet)?activity:null;
    }
    private static void receiveAction(JsonObject item,UUID player,boolean pet){
        var map=pet?remoteParticles:remoteEmotes;
        var raw=item.get(pet?"particle":"emote");
        if(raw==null||!raw.isJsonObject()){map.remove(player);return;}
        try{
            var obj=raw.getAsJsonObject();String id=obj.get("id").getAsString(),kind=obj.get("kind").getAsString();
            if(!(pet?PARTICLES:EMOTES).contains(kind))return;
            UUID.fromString(id);
            long age=Math.max(0,obj.get("age").getAsLong());
            if(age>6500){map.remove(player);return;}
            var previous=map.get(player);
            if(previous==null||!previous.id().equals(id))
                map.put(player,new Activity(id,kind,System.currentTimeMillis()-age));
        }catch(RuntimeException ignored){}
    }
    private static void clearPresenceSession(){
        ticket="";serverCompanions.clear();remoteEmotes.clear();remoteParticles.clear();
        localEmote=localParticle=null;lastLive=false;nextPresence=0;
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
        UUID id=PartyLobbySkins.uuid(member);
        if(id==null)return null;
        var value=serverCompanions.get(id);
        if(value==null||value.expires()<=System.currentTimeMillis())value=companions.get(id);
        if((value==null||value.expires()<=System.currentTimeMillis())&&member.uuid()!=null&&!id.equals(member.uuid()))
            value=companions.get(member.uuid());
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
        if(!next.equals(room)){room=next;clearPresenceSession();}
        advertiseUntil=System.currentTimeMillis()+120_000;nextPresence=0;
    }
    private static void tickPresence(Minecraft mc){
        long now=System.currentTimeMillis();
        boolean live=mc.gui.screen() instanceof PartyServerLobbyScreen screen&&screen.serverLobby();
        if(live)advertiseUntil=now+120_000;
        if(live!=lastLive){lastLive=live;nextPresence=0;if(!live){localEmote=localParticle=null;remoteEmotes.clear();remoteParticles.clear();}}
        if(room.isEmpty()||now>=advertiseUntil||presencePending||now<nextPresence)return;
        String pet=CosmeticProfile.equipped();
        if(!knownPet(pet))pet="";
        final String requestedRoom=room,requestedTicket=ticket;
        final ClientPacketListener connection=source;
        var data=new JsonObject();data.addProperty("room",requestedRoom);data.addProperty("pet",pet);data.addProperty("dye",CosmeticProfile.dye());
        data.addProperty("session",true);data.addProperty("live",live);
        if(live){
            if(localEmote!=null&&localEmote.visible(false))data.add("emote",localEmote.json());
            if(localParticle!=null&&localParticle.visible(true))data.add("particle",localParticle.json());
        }
        presencePending=true;nextPresence=now+(live?1200:15000);
        PartyRewardService.partyPresence(data,requestedTicket).whenComplete((response,error)->mc.execute(()->{
            presencePending=false;
            if(!Objects.equals(room,requestedRoom)||connection!=source)return;
            if(error!=null||response==null){nextPresence=System.currentTimeMillis()+5000;return;}
            if(response.statusCode()==403){ticket="";nextPresence=System.currentTimeMillis()+(requestedTicket.isEmpty()?10000:1000);return;}
            if(response.statusCode()!=200){nextPresence=System.currentTimeMillis()+10000;return;}
            try{
                var json=JsonParser.parseString(response.body()).getAsJsonObject();
                if(json.has("ticket")&&!json.get("ticket").isJsonNull()){
                    String received=json.get("ticket").getAsString();
                    ticket=UUID.fromString(received).toString();
                }else nextPresence=System.currentTimeMillis()+15000; // Older relay fallback.
                var entries=json.getAsJsonObject("companions");
                serverCompanions.clear();
                for(var member:members){
                    UUID id=PartyLobbySkins.uuid(member);
                    if(id==null||member.local())continue;
                    var raw=entries.get(id.toString());
                    if(raw==null&&member.uuid()!=null)raw=entries.get(member.uuid().toString());
                    if(raw==null||!raw.isJsonObject()){
                        remoteEmotes.remove(id);remoteParticles.remove(id);continue;
                    }
                    var item=raw.getAsJsonObject();
                    String selected=item.get("pet").getAsString();
                    if(knownPet(selected)){
                        int dye=Math.max(0,Math.min(9,item.get("dye").getAsInt()));
                        long expires=Math.min(System.currentTimeMillis()+45000,item.get("expires").getAsLong());
                        serverCompanions.put(id,new Companion(selected,dye,expires));
                    }
                    if(mc.gui.screen() instanceof PartyServerLobbyScreen){receiveAction(item,id,false);receiveAction(item,id,true);}
                }
            }catch(RuntimeException ignored){}
        }));
    }
    static void tick(Minecraft mc){
        if(source!=mc.getConnection()){
            parser=null;members=List.of();source=mc.getConnection();status="";companions.clear();room="";clearPresenceSession();advertised="";refreshAt=0;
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
        if(refreshAt!=0&&System.currentTimeMillis()>=refreshAt&&parser==null){
            refreshAt=0;
            if(mc.gui.screen() instanceof PartyServerLobbyScreen screen&&screen.serverLobby())refresh();
        }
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
            if(mc.gui.screen() instanceof PartyServerLobbyScreen screen&&screen.serverLobby())screen.refreshMembers();
            else if(mc.gui.screen()==null||mc.gui.screen() instanceof net.minecraft.client.gui.screens.ChatScreen)
                mc.gui.setScreen(new PartyServerLobbyScreen());
        }
    }
}
