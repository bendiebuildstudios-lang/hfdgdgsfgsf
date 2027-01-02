package uk.bendiebuildstudios.partygames;

import java.util.*;
import com.google.gson.*;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** Independent invitation room for a single Rhythm Ride. Never changes the social party. */
final class PartyRideInvites {
    static final int MAX_RIDERS=8;
    private static final long INVITE_MS=90_000, ACCEPT_MS=120_000, SPACING_MS=2200;
    record SongSpec(String id,String title,PartyRhythmRide.Difficulty difficulty,int signature,PartyRhythmRide.ControlMode controls){
        SongSpec(String id,String title,PartyRhythmRide.Difficulty difficulty,int signature){this(id,title,difficulty,signature,PartyRhythmRide.ControlMode.CLASSIC);}
        SongSpec{if(!validSong(id)||difficulty==null||controls==null)throw new IllegalArgumentException("Invalid song invitation");title=clean(title);if(title.isBlank())title=id;}
    }
    record Guest(String id,String name,String status){}
    private enum State{QUEUED,INVITED,ACCEPTED,DECLINED,BUSY,OFFLINE,EXPIRED}
    private record Sent(String id,String name,String ticket,State state,long until){
        Sent with(State value,long ends){return new Sent(id,name,ticket,value,ends);}
    }
    private record Incoming(String actor,String name,String session,String ticket,SongSpec song,long until,boolean accepted){}
    private record Match(String id,String host,String self,Set<String> players){}
    private static final LinkedHashSet<String> DRAFT=new LinkedHashSet<>();
    private static final LinkedHashMap<String,Sent> SENT=new LinkedHashMap<>();
    private static final LinkedHashSet<String> RETIRED=new LinkedHashSet<>();
    private static SongSpec offer;
    private static String lobby="",owner="";
    private static Incoming incoming;
    private static Match match;
    private static Runnable continueToSongs;
    private static long lastSend;
    private static String status="";
    private PartyRideInvites(){}
    private static boolean validSong(String id){return id!=null&&id.matches("[A-Za-z0-9_-]{1,40}");}
    private static boolean uuid(String id){return id!=null&&id.matches("[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}");}
    private static String clean(String text){String value=text==null?"":text.replaceAll("[\\p{Cntrl}§]","").strip();return value.length()>180?value.substring(0,180):value;}
    private static void retire(String ticket){if(ticket==null)return;RETIRED.add(ticket);while(RETIRED.size()>128)RETIRED.remove(RETIRED.iterator().next());}
    private static void notice(String text){status=text;var p=Minecraft.getInstance().player;if(p!=null&&!(Minecraft.getInstance().gui.screen() instanceof PartyRideInviteScreen))p.sendSystemMessage(Component.literal("§d[Rhythm Ride] §r"+text));}
    static String status(){return status;}
    static String peerName(String id){return PartyExperienceRelay.directPlayers().stream().filter(p->p.id().equals(id)).map(PartyGamesRelayClient.Player::name).findFirst().orElse("Rider");}
    static List<PartyGamesRelayClient.Player> peers(){return PartyExperienceRelay.directPeers();}
    private static boolean online(String id){return uuid(id)&&!id.equals(PartyExperienceRelay.localId())&&PartyExperienceRelay.directPeer(id);}
    static boolean ready(){return !PartyExperienceRelay.localId().isBlank();}
    private static boolean anotherExperience(){return SharedPartyGame.busy()||!PartyCheckersState.incomingInviter().isBlank()||!PartyCheckersState.outgoingTarget().isBlank()||!QuickDuelState.incomingInviter().isBlank()||!QuickDuelState.outgoingTarget().isBlank();}
    static boolean presenceBusy(){return offer!=null||incoming!=null&&incoming.accepted();}
    static boolean selected(String id){return DRAFT.contains(id);}
    static int selectedCount(){return DRAFT.size();}
    static void clearDraft(){DRAFT.clear();continueToSongs=null;}
    static void toggle(String id){if(DRAFT.remove(id))return;if(DRAFT.size()>=MAX_RIDERS-1){notice("Choose up to "+(MAX_RIDERS-1)+" guests.");return;}if(online(id)&&!PartyExperienceRelay.unavailable(id))DRAFT.add(id);}
    static boolean pickRecipients(Runnable next){
        if(incomingAvailable()){openIncoming();return false;}
        if(offer!=null){showLobby();return true;}
        if(anotherExperience()){notice("Finish your current game first.");return false;}
        clearDraft();continueToSongs=next;status="Choose the riders you want to invite.";
        Minecraft.getInstance().gui.setScreen(new PartyRideInviteScreen(PartyRideInviteScreen.Mode.PICK));return true;
    }
    static void continueSelection(){DRAFT.removeIf(id->!online(id));if(DRAFT.isEmpty()){notice("Choose at least one online mod player.");return;}Runnable next=continueToSongs;continueToSongs=null;if(next!=null)next.run();}
    static void backFromPicker(){clearDraft();PartyRhythmRide.open();}
    static boolean incomingAvailable(){return incoming!=null&&System.currentTimeMillis()<incoming.until()&&online(incoming.actor());}
    static boolean openIncoming(){if(!incomingAvailable())return false;Minecraft.getInstance().gui.setScreen(new PartyRideInviteScreen(PartyRideInviteScreen.Mode.INCOMING));return true;}
    static String inviter(){return incoming==null?"":incoming.name();}
    static SongSpec incomingSong(){return incoming==null?null:incoming.song();}
    static boolean incomingAccepted(){return incoming!=null&&incoming.accepted();}
    static SongSpec offeredSong(){return offer;}
    static List<Guest> guests(){return SENT.values().stream().map(s->new Guest(s.id(),s.name(),s.state().name())).toList();}
    static int acceptedCount(){return (int)SENT.values().stream().filter(s->s.state()==State.ACCEPTED&&online(s.id())).count();}
    private static void showLobby(){Minecraft.getInstance().gui.setScreen(new PartyRideInviteScreen(PartyRideInviteScreen.Mode.LOBBY));}
    static boolean open(PartyRhythmRide.Difficulty difficulty){
        if(incomingAvailable()){openIncoming();return false;}
        if(offer!=null){showLobby();return true;}
        if(anotherExperience()){notice("Finish your current game first.");return false;}
        SongSpec song=PartyRhythmRide.partyOffer(difficulty);if(song==null)return false;
        DRAFT.removeIf(id->!online(id));
        if(DRAFT.isEmpty())return pickRecipients(()->open(difficulty));
        if(!ready()){notice("Connecting to online mod players. Try again when connected.");return false;}
        offer=song;lobby=UUID.randomUUID().toString();owner=PartyExperienceRelay.localId();SENT.clear();
        for(String id:DRAFT)queue(id);clearDraft();status="Inviting selected riders to "+song.title()+".";
        showLobby();tick();return true;
    }
    private static void queue(String id){if(SENT.size()<MAX_RIDERS-1&&online(id)&&!SENT.containsKey(id))SENT.put(id,new Sent(id,peerName(id),UUID.randomUUID().toString(),State.QUEUED,0));}
    private static boolean inviteNamed(String player,PartyRhythmRide.Difficulty difficulty){
        var targets=peers().stream().filter(p->p.name().equalsIgnoreCase(player)).toList();
        if(targets.size()!=1){notice("Choose one exact online mod-player name.");return false;}
        String id=targets.getFirst().id();if(PartyExperienceRelay.unavailable(id)){notice("That player is already in an experience.");return false;}
        if(offer!=null){if(SENT.size()>=MAX_RIDERS-1&&!SENT.containsKey(id)){notice("This ride invitation lobby is full.");return false;}queue(id);showLobby();return true;}
        clearDraft();DRAFT.add(id);return open(difficulty);
    }
    static LiteralArgumentBuilder<FabricClientCommandSource> command(){
        return ClientCommands.literal("invite").executes(c->open(PartyRhythmRide.availableDifficulty(PartyRhythmRide.Difficulty.NORMAL))?1:0)
            .then(ClientCommands.argument("player",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(peers().stream().map(PartyGamesRelayClient.Player::name).toList(),b))
                .executes(c->inviteNamed(StringArgumentType.getString(c,"player"),PartyRhythmRide.availableDifficulty(PartyRhythmRide.Difficulty.NORMAL))?1:0)
                .then(ClientCommands.argument("song",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(PartyRhythmRide.songOptions().stream().map(PartyRhythmRide.SongOption::id).toList(),b))
                    .executes(c->{if(offer!=null){notice("Cancel the existing song lobby before choosing another song.");return 0;}PartyRhythmRide.songOptions();if(!PartyRhythmRide.chooseSong(StringArgumentType.getString(c,"song"))){notice("Unknown or unavailable song.");return 0;}return inviteNamed(StringArgumentType.getString(c,"player"),PartyRhythmRide.availableDifficulty(PartyRhythmRide.Difficulty.NORMAL))?1:0;})));
    }
    private static JsonObject base(String session,String ticket){var j=new JsonObject();j.addProperty("session",session);if(ticket!=null)j.addProperty("ticket",ticket);return j;}
    private static void send(String kind,String to,JsonObject j){
        if(!online(to))return;
        PartyExperienceRelay.event("ride_invite",to,"payload",kind+":"+j.toString());
    }
    private static void sendInvite(Sent guest){
        var j=base(lobby,guest.ticket());j.addProperty("song",offer.id());j.addProperty("title",offer.title());j.addProperty("difficulty",offer.difficulty().name());j.addProperty("signature",offer.signature());j.addProperty("controls",offer.controls().name());
        send("invite",guest.id(),j);
    }
    private static void clearLobby(){offer=null;lobby=owner="";SENT.clear();}
    static boolean cancelLobby(){
        if(offer==null)return false;
        for(Sent s:SENT.values())if(s.state()==State.INVITED||s.state()==State.ACCEPTED){send("cancel",s.id(),base(lobby,s.ticket()));retire(s.ticket());}
        clearLobby();clearDraft();notice("Ride invitations cancelled.");return true;
    }
    static boolean accept(){
        if(!incomingAvailable()||incoming.accepted())return false;
        if(anotherExperience()){notice("Finish the other game before accepting.");return false;}
        if(!PartyRhythmRide.partyChartAvailable(incoming.song())){notice("You need the same song chart and difficulty as the inviter.");return false;}
        send("accept",incoming.actor(),base(incoming.session(),incoming.ticket()));
        incoming=new Incoming(incoming.actor(),incoming.name(),incoming.session(),incoming.ticket(),incoming.song(),System.currentTimeMillis()+ACCEPT_MS,true);
        notice("Accepted. Get to your ride seat and wait for "+incoming.name()+" to start.");return true;
    }
    static boolean decline(){
        if(incoming==null)return false;send("decline",incoming.actor(),base(incoming.session(),incoming.ticket()));retire(incoming.ticket());incoming=null;notice("Ride invitation declined.");return true;
    }
    static boolean start(){
        if(offer==null||!owner.equals(PartyExperienceRelay.localId()))return false;
        var accepted=SENT.values().stream().filter(s->s.state()==State.ACCEPTED&&online(s.id())).toList();
        if(accepted.isEmpty()){notice("Wait for at least one rider to accept.");return false;}
        long wall=System.currentTimeMillis()+8000;String id=lobby,host=owner;var members=new LinkedHashSet<String>();members.add(host);accepted.forEach(s->members.add(s.id()));
        if(!PartyRhythmRide.invitedStart(offer,id,host,wall))return false;
        match=new Match(id,host,host,Set.copyOf(members));
        for(Sent s:SENT.values()){
            if(s.state()==State.ACCEPTED&&members.contains(s.id())){var j=base(id,s.ticket());j.addProperty("start",wall);var roster=new JsonArray();members.forEach(roster::add);j.add("members",roster);send("start",s.id(),j);}
            else if(s.state()==State.INVITED)send("cancel",s.id(),base(id,s.ticket()));
            retire(s.ticket());
        }
        clearLobby();status="";return true;
    }
    static boolean inMatch(String id){return match!=null&&match.id().equals(id);}
    static boolean connected(String id){return inMatch(id)&&match.self().equals(PartyExperienceRelay.localId())&&(match.self().equals(match.host())||online(match.host()));}
    static void publish(JsonObject score){
        if(match==null)return;for(String id:match.players())if(!id.equals(match.self()))send("score",id,score);
    }
    static void rideStopped(String id){
        if(!inMatch(id))return;Match old=match;match=null;String kind=old.self().equals(old.host())?"stop":"leave";
        for(String participant:old.players())if(!participant.equals(old.self()))send(kind,participant,base(old.id(),null));
    }
    static void disconnected(){clearLobby();clearDraft();incoming=null;match=null;status="";}
    static void tick(){
        long now=System.currentTimeMillis();
        if(incoming!=null&&(!online(incoming.actor())||incoming.until()<=now)){retire(incoming.ticket());incoming=null;notice("Ride invitation expired.");}
        else if(incoming!=null&&incoming.accepted()&&anotherExperience())decline();
        if(offer==null)return;
        if(!owner.equals(PartyExperienceRelay.localId())){clearLobby();notice("Online player connection changed. Invite again.");return;}
        if(anotherExperience()){cancelLobby();return;}
        for(var e:new ArrayList<>(SENT.entrySet())){
            Sent s=e.getValue();State next=s.state();
            if(next==State.QUEUED||next==State.INVITED||next==State.ACCEPTED){
                if(!online(s.id()))next=State.OFFLINE;else if(next!=State.QUEUED&&s.until()<=now)next=State.EXPIRED;
            }
            if(next!=s.state())SENT.put(e.getKey(),s.with(next,0));
        }
        if(now-lastSend<SPACING_MS)return;
        for(Sent s:new ArrayList<>(SENT.values()))if(s.state()==State.QUEUED){
            if(PartyExperienceRelay.unavailable(s.id())){SENT.put(s.id(),s.with(State.BUSY,0));continue;}
            sendInvite(s);SENT.put(s.id(),s.with(State.INVITED,now+INVITE_MS));lastSend=now;break;
        }
    }
    static void receive(String actor,String wire){
        if(!online(actor)||wire==null||wire.length()>2048)return;
        try{
            int colon=wire.indexOf(':');if(colon<=0)return;String kind=wire.substring(0,colon);JsonObject j=JsonParser.parseString(wire.substring(colon+1)).getAsJsonObject();
            String session=j.get("session").getAsString();if(!uuid(session))return;
            if(kind.equals("score")||kind.equals("stop")||kind.equals("leave")){
                if(!inMatch(session)||!match.players().contains(actor))return;
                if(kind.equals("stop")&&actor.equals(match.host())){match=null;PartyRhythmRide.stop(false);return;}
                if(kind.equals("leave")&&!actor.equals(match.host())){var next=new LinkedHashSet<>(match.players());next.remove(actor);match=new Match(match.id(),match.host(),match.self(),Set.copyOf(next));return;}
                if(kind.equals("score")){int points=j.get("score").getAsInt(),combo=j.get("combo").getAsInt();double accuracy=j.get("accuracy").getAsDouble();if(points>=0&&points<=5_500_000&&combo>=0&&combo<=5000&&Double.isFinite(accuracy)&&accuracy>=0&&accuracy<=100)PartyRhythmRide.invitedScore(actor,points,accuracy,combo);}
                return;
            }
            String ticket=j.get("ticket").getAsString();if(!uuid(ticket)||RETIRED.contains(ticket))return;
            if(kind.equals("invite")){
                if(incoming!=null&&incoming.ticket().equals(ticket))return;
                if(offer!=null||incomingAvailable()||anotherExperience()){send("busy",actor,base(session,ticket));retire(ticket);return;}
                var song=new SongSpec(j.get("song").getAsString(),clean(j.get("title").getAsString()),PartyRhythmRide.Difficulty.valueOf(j.get("difficulty").getAsString()),j.get("signature").getAsInt(),PartyRhythmRide.parseControlMode(j));
                incoming=new Incoming(actor,peerName(actor),session,ticket,song,System.currentTimeMillis()+INVITE_MS,false);
                notice(peerName(actor)+" invited you to "+song.title()+" ("+song.difficulty().name()+" • "+song.controls().title+"). Type /ride to accept or decline.");
                var screen=Minecraft.getInstance().gui.screen();if(screen==null||screen instanceof PartyRhythmRideScreen)openIncoming();return;
            }
            if((kind.equals("accept")||kind.equals("decline")||kind.equals("busy"))&&offer!=null&&lobby.equals(session)){
                Sent s=SENT.get(actor);if(s==null||!s.ticket().equals(ticket)||s.until()<=System.currentTimeMillis()||s.state()!=State.INVITED&&s.state()!=State.ACCEPTED)return;
                if(kind.equals("accept")&&s.state()==State.INVITED){SENT.put(actor,s.with(State.ACCEPTED,System.currentTimeMillis()+ACCEPT_MS));notice(s.name()+" accepted the ride invite.");}
                else if(kind.equals("decline")||kind.equals("busy")){SENT.put(actor,s.with(kind.equals("busy")?State.BUSY:State.DECLINED,0));retire(ticket);notice(s.name()+(kind.equals("busy")?" is already in another experience.":" declined the ride invite."));}
                return;
            }
            if(!incomingAvailable()||!incoming.actor().equals(actor)||!incoming.session().equals(session)||!incoming.ticket().equals(ticket))return;
            if(kind.equals("cancel")){retire(ticket);incoming=null;notice("The inviter cancelled the ride.");return;}
            if(kind.equals("start")&&incoming.accepted()){
                long wall=j.get("start").getAsLong(),now=System.currentTimeMillis();if(wall<=now||wall>now+20_000||anotherExperience()){send("leave",actor,base(session,null));retire(ticket);incoming=null;notice("Could not start the invited ride in time.");return;}
                var roster=j.getAsJsonArray("members");if(roster==null||roster.size()<2||roster.size()>MAX_RIDERS)return;var members=new LinkedHashSet<String>();
                for(var el:roster){String id=el.getAsString();if(!uuid(id)||!members.add(id))return;}
                String me=PartyExperienceRelay.localId();if(!members.contains(me)||!members.contains(actor))return;
                if(!PartyRhythmRide.invitedStart(incoming.song(),session,actor,wall)){send("leave",actor,base(session,null));retire(ticket);incoming=null;return;}
                match=new Match(session,actor,me,Set.copyOf(members));retire(ticket);incoming=null;status="";
            }
        }catch(RuntimeException ignored){}
    }
}
