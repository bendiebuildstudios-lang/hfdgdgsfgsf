package uk.bendiebuildstudios.partygames;

import java.util.*;
import com.google.gson.*;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** NPAT, host authoritative. The existing private drawing relay transports tagged packets. */
final class PartyNpat {
    private static final Random RNG=new Random();
    private static Session game;
    private static String invitation="",host="",room="",id="",notice="";
    private static final LinkedHashSet<String> ready=new LinkedHashSet<>();
    private static JsonObject view=new JsonObject();
    private static long deadline,lastSend,lastSeen,rev,pendingAt;
    private static final List<String> draft=new ArrayList<>();
    private static boolean dirty,localLocked,solo;
    private static int draftRound=-1;
    private static final class Session {
        final String id=UUID.randomUUID().toString();
        final List<NpatRules.Round> rounds=NpatRules.rounds(RNG);
        final List<String> players;
        final Map<String,String> names=new LinkedHashMap<>();
        final Map<String,Integer> totals=new LinkedHashMap<>();
        final Map<String,List<String>> sheets=new LinkedHashMap<>();
        final Set<String> locked=new HashSet<>();
        Map<String,List<NpatRules.Answer>> scored=Map.of();
        int index,reveal;long deadline,revision;String phase="FORM";
        Session(List<String> ids){players=new ArrayList<>(ids);for(String p:ids){names.put(p,name(p));totals.put(p,0);}}
        NpatRules.Round round(){return rounds.get(index);}
    }
    static boolean connected(){return PartyGamesRelayClient.hasPartyMembership();}
    static boolean isHost(){return connected()&&PartyGamesRelayClient.isHost();}
    private static String me(){return solo?"solo":PartyGamesRelayClient.playerId();}
    private static boolean member(String p){return connected()&&PartyGamesRelayClient.players().stream().anyMatch(x->x.id().equals(p));}
    private static String name(String p){if(p.equals("solo"))return "You";if(p.equals("bot-1"))return "Amber (bot)";if(p.equals("bot-2"))return "Robin (bot)";return PartyGamesRelayClient.players().stream().filter(x->x.id().equals(p)).findFirst().map(SharedPartyGame::memberName).orElse("Player");}
    static boolean active(){return !id.isBlank()&&!phase().equals("RESULT");}
    static boolean hasSession(){return !id.isBlank();}
    static String phase(){return str(view,"phase");}
    static int round(){return num(view,"round");}
    static String letter(){return str(view,"letter");}
    static int seconds(){return (int)Math.max(0,(deadline-System.currentTimeMillis()+999)/1000);}
    static boolean locked(){return localLocked||bool(view,"locked");}
    static boolean readyLocal(){return isHost()?ready.contains(me()):bool(view,"ready");}
    static int readyCount(){return isHost()?ready.size():num(view,"readyCount");}
    static String status(){return notice;}
    static boolean hasInvite(){return !invitation.isBlank();}
    static boolean canStart(){return isHost()&&!active()&&(!SharedPartyGame.busy())&&readyCount()>=2;}
    static List<String> categories(){return strings(view,"categories");}
    static List<String> drafts(){return List.copyOf(draft);}
    static JsonObject currentView(){return view;}
    static String str(JsonObject q,String k){try{return q.get(k).getAsString();}catch(Exception ignored){return "";}}
    static int num(JsonObject q,String k){try{return q.get(k).getAsInt();}catch(Exception ignored){return 0;}}
    static boolean bool(JsonObject q,String k){try{return q.get(k).getAsBoolean();}catch(Exception ignored){return false;}}
    static JsonArray arr(JsonObject q,String k){try{return q.getAsJsonArray(k);}catch(Exception ignored){return new JsonArray();}}
    static List<String> strings(JsonObject q,String k){var out=new ArrayList<String>();try{for(var e:arr(q,k))if(e.isJsonPrimitive()&&out.size()<8)out.add(NpatRules.clean(e.getAsString()));}catch(Exception ignored){}return out;}
    private static JsonArray stringArray(Collection<String> list){var a=new JsonArray();for(String s:list)a.add(s);return a;}
    private static void chat(String s){var p=Minecraft.getInstance().player;if(p!=null)p.sendSystemMessage(Component.literal(s));}
    static void open(){
        if(!WorldGameExclusivity.allowOther())return;
        if(!active()&&SharedPartyGame.busy()){chat("§cFinish your current game first.");return;}
        if(!hasSession()){SharedPartyGame.selectForOpen("npat");if(isHost())ensureLobby();}
        Minecraft.getInstance().gui.setScreen(new PartyNpatScreen());
    }
    static void party(){SharedPartyGame.openFor("npat");}
    private static void ensureLobby(){
        String code=PartyGamesRelayClient.lobbyCode();if(invitation.isBlank()||!room.equals(code)||!host.equals(me())){
            invitation=UUID.randomUUID().toString();host=me();room=code;ready.clear();ready.add(me());notice="Invite friends; everyone opens NPAT and presses Ready.";
        }
        publishLobby();
    }
    static void toggleReady(){
        if(isHost()){ensureLobby();return;}
        if(!hasInvite()||!member(host)){notice="Ask the host to open NPAT first.";return;}
        var q=packet("ready");q.addProperty("invite",invitation);q.addProperty("ready",!readyLocal());send(host,q,false);
    }
    static void start(boolean practice){
        if(active()||SharedPartyGame.busy()||!WorldGameExclusivity.allowOther())return;
        if(!practice&&!canStart())return;
        solo=practice;List<String> players;
        if(practice){players=List.of("solo","bot-1","bot-2");}
        else {players=ready.stream().filter(PartyNpat::member).limit(8).toList();if(players.size()<2)return;}
        game=new Session(players);id=game.id;draftRound=-1;begin();publish();
    }
    private static void begin(){
        var g=game;g.phase="FORM";g.reveal=0;g.sheets.clear();g.locked.clear();g.scored=Map.of();g.deadline=System.currentTimeMillis()+NpatRules.ROUND_SECONDS*1000L;
        for(String p:g.players){var vals=new ArrayList<String>();for(String cat:g.round().categories()){
            var options=NpatRules.options(cat,g.round().letter());vals.add(p.startsWith("bot-")&&RNG.nextInt(10)>0?options.get(RNG.nextInt(options.size())):"");}
            g.sheets.put(p,vals);if(p.startsWith("bot-"))g.locked.add(p);}
    }
    static void edit(int index,String value){
        if(!phase().equals("FORM")||locked()||index<0||index>=draft.size())return;
        draft.set(index,NpatRules.clean(value));dirty=true;pendingAt=System.currentTimeMillis();
    }
    static void flush(){if(dirty)submit(false);}
    static void lock(){if(!phase().equals("FORM")||locked())return;localLocked=true;submit(true);}
    private static void submit(boolean lock){
        if(!phase().equals("FORM")||id.isBlank())return;
        var q=packet("submit");q.addProperty("id",id);q.addProperty("round",round());q.addProperty("locked",lock);q.add("answers",stringArray(draft));dirty=false;
        if(game!=null)handle(me(),q);else send(host,q,false);
    }
    private static void handle(String actor,JsonObject q){
        if(game==null){if(str(q,"type").equals("ready")&&isHost()&&invitation.equals(str(q,"invite"))){if(bool(q,"ready")&&ready.size()<8)ready.add(actor);else if(!bool(q,"ready"))ready.remove(actor);publishLobby();}return;}
        var g=game;if(!g.id.equals(str(q,"id"))||!g.players.contains(actor))return;
        if(str(q,"type").equals("leave")&&!actor.equals(me())){g.locked.add(actor);return;}
        if(!str(q,"type").equals("submit")||!g.phase.equals("FORM")||g.index!=num(q,"round")||g.locked.contains(actor)||System.currentTimeMillis()>=g.deadline)return;
        List<String> raw=strings(q,"answers");var vals=new ArrayList<String>();for(int i=0;i<g.round().categories().size();i++)vals.add(i<raw.size()?raw.get(i):"");
        g.sheets.put(actor,vals);if(bool(q,"locked"))g.locked.add(actor);
    }
    private static void finishRound(){
        var g=game;g.scored=NpatRules.score(g.round(),g.sheets);
        for(String p:g.players)g.totals.merge(p,g.scored.get(p).stream().mapToInt(NpatRules.Answer::points).sum(),Integer::sum);
        g.phase="REVEAL";g.reveal=0;g.deadline=System.currentTimeMillis()+NpatRules.REVEAL_SECONDS*1000L;publish();
    }
    static void tick(){
        long now=System.currentTimeMillis();
        if(Minecraft.getInstance().level==null){if(hasSession()||hasInvite())reset();return;}
        if(!solo&&!invitation.isBlank()&&(!connected()||!room.equals(PartyGamesRelayClient.lobbyCode())||!member(host))){reset();return;}
        if(dirty&&now-pendingAt>=250)submit(false);
        if(game!=null){
            if(!solo&&!isHost()){reset();return;}
            if(now>=game.deadline&&game.phase.equals("FORM"))finishRound();
            else if(now>=game.deadline&&game.phase.equals("REVEAL")){
                if(++game.reveal<game.players.size())game.deadline=now+NpatRules.REVEAL_SECONDS*1000L;
                else if(game.index+1<NpatRules.ROUNDS){game.index++;begin();}
                else{game.phase="RESULT";game.deadline=now;}
                publish();
            }
            if(now-lastSend>=1000)publish();
        }else if(active()&&now-lastSeen>15000){notice="Connection to the NPAT host was lost.";reset();}
        else if(isHost()&&hasInvite()&&now-lastSend>=2000&&!hasSession()){ready.removeIf(p->!member(p));publishLobby();}
    }
    private static JsonObject packet(String type){var q=new JsonObject();q.addProperty("npat",true);q.addProperty("type",type);return q;}
    private static void send(String to,JsonObject q,boolean state){
        if(to.equals(me())){if(state)receiveView(me(),q);else handle(me(),q);return;}
        if(!solo&&member(to)){q.addProperty("to",to);PartyGamesRelayClient.sendDrawingEvent(state?"drawing_view":"drawing_action",q);}
    }
    private static void publishLobby(){
        if(!isHost()||game!=null)return;lastSend=System.currentTimeMillis();
        for(var p:PartyGamesRelayClient.players()){var q=packet("lobby");q.addProperty("invite",invitation);q.addProperty("room",room);q.addProperty("ready",ready.contains(p.id()));q.addProperty("readyCount",ready.size());send(p.id(),q,true);}
    }
    private static void publish(){
        var g=game;if(g==null)return;lastSend=System.currentTimeMillis();g.revision++;
        for(String p:g.players){
            if(p.startsWith("bot-"))continue;
            var q=packet("state");q.addProperty("id",g.id);q.addProperty("invite",invitation);q.addProperty("room",room);q.addProperty("revision",g.revision);q.addProperty("phase",g.phase);q.addProperty("round",g.index);q.addProperty("letter",String.valueOf(g.round().letter()));q.add("categories",stringArray(g.round().categories()));q.addProperty("remaining",Math.max(0,g.deadline-System.currentTimeMillis()));q.addProperty("locked",g.locked.contains(p));q.addProperty("done",g.locked.size());q.addProperty("players",g.players.size());
            if(g.phase.equals("FORM"))q.add("draft",stringArray(g.sheets.get(p)));
            else if(g.phase.equals("REVEAL")){
                String who=g.players.get(g.reveal);q.addProperty("reveal",g.reveal);q.addProperty("name",g.names.get(who));var a=new JsonArray();int total=0;
                for(var answer:g.scored.get(who)){var row=new JsonObject();row.addProperty("text",answer.text());row.addProperty("points",answer.points());a.add(row);total+=answer.points();}q.add("answers",a);q.addProperty("roundScore",total);
                q.addProperty("total",g.totals.get(who));
            }else{
                var a=new JsonArray();g.totals.entrySet().stream().sorted(Map.Entry.<String,Integer>comparingByValue().reversed()).forEach(e->{var row=new JsonObject();row.addProperty("name",g.names.get(e.getKey()));row.addProperty("points",e.getValue());a.add(row);});q.add("scores",a);
            }
            send(p,q,true);
        }
    }
    static void receive(String actor,String event,JsonObject q){
        if(solo||!member(actor)||!me().equals(str(q,"to")))return;
        try{if(event.equals("drawing_view")&&PartyGamesRelayClient.players().stream().anyMatch(p->p.host()&&p.id().equals(actor)))receiveView(actor,q);
        else if(event.equals("drawing_action")&&isHost())handle(actor,q);}catch(RuntimeException ignored){}
    }
    private static void receiveView(String actor,JsonObject q){
        String type=str(q,"type");if(type.equals("lobby")){
            if(hasSession())return;
            if(!str(q,"room").equals(PartyGamesRelayClient.lobbyCode()))return;
            boolean fresh=!invitation.equals(str(q,"invite"));invitation=str(q,"invite");host=actor;room=str(q,"room");view=q.deepCopy();notice=readyLocal()?"Ready! Waiting for the host.":"Press Ready to join.";
            if(fresh&&!actor.equals(me()))chat("§dNPAT invitation: /npat to join and press Ready.");
        }else if(type.equals("state")){
            boolean first=!id.equals(str(q,"id"));if(first&&game==null&&(!readyLocal()||SharedPartyGame.busy()||!invitation.equals(str(q,"invite"))||!host.equals(actor)))return;
            if(!first&&game==null&&!host.equals(actor))return;
            int r=num(q,"round");long revision=q.get("revision").getAsLong();if(!first&&r==draftRound&&revision<rev)return;
            id=str(q,"id");rev=revision;lastSeen=System.currentTimeMillis();view=q.deepCopy();deadline=lastSeen+Math.max(0,Math.min(120000,num(q,"remaining")));
            if(first||draftRound!=r){draftRound=r;draft.clear();draft.addAll(strings(q,"draft"));while(draft.size()<categories().size())draft.add("");localLocked=bool(q,"locked");dirty=false;if(first&&game==null){chat("§aNPAT started! Open /npat to answer.");}}
        }else if(type.equals("close")&&id.equals(str(q,"id"))&&actor.equals(host))reset();
    }
    static void stop(){
        if(game!=null){for(String p:game.players)if(!p.equals(me())&&!p.startsWith("bot-")){var q=packet("close");q.addProperty("id",id);send(p,q,true);}}
        else if(hasSession()&&member(host)){var q=packet("leave");q.addProperty("id",id);send(host,q,false);}
        reset();
    }
    private static void reset(){game=null;solo=false;id="";invitation="";host="";room="";ready.clear();draft.clear();draftRound=-1;localLocked=false;dirty=false;view=new JsonObject();deadline=0;rev=0;}
}
