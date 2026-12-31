package uk.bendiebuildstudios.partygames;

import com.google.gson.*;
import net.minecraft.client.Minecraft;
import java.util.*;

/** Client-only Party Cards table. The party host validates actions, rotates judge and sends private views. */
public final class PartyFamilyCards {
    private PartyFamilyCards(){}
    static final String VIEW="family_cards_view",ACTION="family_cards_action";
    private static final String SOLO="local-practice";
    private static final Set<String> BOTS=Set.of("bot-bee","bot-frog");
    private static final Random RNG=new Random();
    private static PartyCardRules table;
    private static boolean solo;
    private static String session="",code="";
    private static long revision,lastSync;
    private static View current;
    private static String notice="";
    private static final LinkedHashSet<String> retired=new LinkedHashSet<>();
    record Score(String id,String name,int points){}
    record View(String session,String host,String party,PartyCardRules.Phase phase,boolean joined,int round,int prompt,String judge,
                List<Integer> hand,List<Integer> options,List<Score> scores,boolean submitted,int submittedCount,
                String winner,int winningCard,String message,long expiresAt,long revision) {}
    static View view(){return current;}
    static String notice(){return notice;}
    static boolean localHost(){return table!=null&& (solo||PartyGamesRelayClient.isHost());}
    static boolean localSolo(){return solo&&table!=null;}
    public static boolean active(){
        View v=current;
        return v!=null&&v.joined()&&(v.phase()==PartyCardRules.Phase.SUBMIT||v.phase()==PartyCardRules.Phase.JUDGE||v.phase()==PartyCardRules.Phase.RESULT);
    }
    static String me(){return localSolo()?SOLO:PartyGamesRelayClient.playerId();}
    static boolean localJudge(){return current!=null&&current.judge().equals(me());}
    static long remainingSeconds(){return current==null?0:Math.max(0,(current.expiresAt()-System.currentTimeMillis()+999)/1000);}
    public static void open(){if(!WorldGameExclusivity.allowOther())return;
        SharedPartyGame.selectForOpen("partycards");
        Minecraft.getInstance().gui.setScreen(new PartyFamilyCardScreen());
        if(!localHost()&&PartyGamesRelayClient.hasPartyMembership())sendAction("query",-1);
    }
    static boolean canHost(){return PartyGamesRelayClient.hasPartyMembership()&&PartyGamesRelayClient.isHost();}
    static void practice(){
        stop();solo=true;table=new PartyCardRules(RNG);session=UUID.randomUUID().toString();code="";
        table.join(SOLO);table.join("bot-bee");table.join("bot-frog");
        table.start(System.currentTimeMillis());revision=0;notice="";publish();
    }
    static void createTable(){
        if(!canHost()){notice="Only the shared party host can open a table.";return;}
        stop();solo=false;table=new PartyCardRules(RNG);session=UUID.randomUUID().toString();code=PartyGamesRelayClient.lobbyCode();
        table.join(me());revision=0;notice="";publish();
    }
    static void join(){
        if(current==null||current.phase()!=PartyCardRules.Phase.LOBBY||current.joined()||!PartyGamesRelayClient.hasPartyMembership())return;
        sendAction("join",-1);notice="Joining the table...";
    }
    static void start(){
        if(localHost()&&table.start(System.currentTimeMillis())){notice="";publish();}
        else notice="At least three players need to join.";
    }
    static boolean canSubmit(){return current!=null&&current.joined()&&current.phase()==PartyCardRules.Phase.SUBMIT&&!localJudge()&&!current.submitted()&&remainingSeconds()>0;}
    static boolean canChoose(){return current!=null&&current.joined()&&current.phase()==PartyCardRules.Phase.JUDGE&&localJudge()&&remainingSeconds()>0;}
    static void submit(int card){
        if(!canSubmit()||!current.hand().contains(card))return;
        if(localHost()){
            if(table.submit(me(),card,System.currentTimeMillis()))publish();
        }else{
            sendAction("submit",card);notice="Sending your answer...";
        }
    }
    static void choose(int card){
        if(!canChoose()||!current.options().contains(card))return;
        if(localHost()){
            if(table.choose(me(),card,System.currentTimeMillis()))publish();
        }else{
            sendAction("judge",card);notice="Sending your vote...";
        }
    }
    public static void stop(){
        if(localHost()){
            if(!solo&&table!=null){
                for(PartyGamesRelayClient.Player p:PartyGamesRelayClient.players())if(!p.id().equals(me())){
                    JsonObject closed=new JsonObject();
                    closed.addProperty("to",p.id());closed.addProperty("session",session);
                    closed.addProperty("closed",true);closed.addProperty("revision",++revision);
                    PartyGamesRelayClient.sendFamilyCardEvent(VIEW,closed);
                }
            }
            table=null;solo=false;current=null;notice="Table closed.";
        }else if(current!=null){
            if(current.joined())sendAction("leave",-1);
            current=null;notice="You left the table.";
        }
        retire(session);session="";code="";revision=0;
    }
    private static void retire(String id){
        if(id==null||id.isBlank())return;
        if(retired.size()>=32)retired.remove(retired.iterator().next());
        retired.add(id);
    }
    private static String nameFor(String id){
        if(SOLO.equals(id))return "You";
        if("bot-bee".equals(id))return "Buzzy Bee";
        if("bot-frog".equals(id))return "Freddie Frog";
        List<PartyGamesRelayClient.Player> list=PartyGamesRelayClient.players();
        for(int i=0;i<list.size();i++)if(list.get(i).id().equals(id)){
            String n=SharedPartyGame.memberName(list.get(i));
            return n==null||n.isBlank()||"player".equalsIgnoreCase(n)?"Party member "+(i+1):safeName(n);
        }
        return "Party member";
    }
    private static String safeName(String s){
        if(s==null)return "Party member";
        String cleaned=s.replaceAll("[\\p{Cntrl}§]","");
        return cleaned.length()>32?cleaned.substring(0,32):cleaned;
    }
    private static String hostId(){
        return PartyGamesRelayClient.players().stream().filter(PartyGamesRelayClient.Player::host).map(PartyGamesRelayClient.Player::id).findFirst().orElse("");
    }
    private static boolean member(String id){
        return id!=null&&!id.isBlank()&&PartyGamesRelayClient.players().stream().anyMatch(p->p.id().equals(id));
    }
    private static List<Score> scores(){
        return table.players.values().stream().map(p->new Score(p.id,nameFor(p.id),p.score)).toList();
    }
    private static View makeView(String id,long now){
        boolean joined=table.players.containsKey(id);
        List<Score> sc=joined||table.phase==PartyCardRules.Phase.LOBBY?scores():List.of();
        return new View(session,solo?SOLO:me(),code,table.phase,joined,table.round,
            joined?table.prompt:-1,joined?table.judge:"",joined?table.hand(id):List.of(),
            joined&&(table.phase==PartyCardRules.Phase.JUDGE||table.phase==PartyCardRules.Phase.RESULT)?table.choices():List.of(),
            sc,joined&&table.submitted.containsKey(id),joined?table.submitted.size():0,
            joined?table.winner:"",joined?table.winningCard:-1,joined?table.message:"",
            Math.max(now,table.deadline),revision);
    }
    private static void publish(){
        if(table==null)return;
        long now=System.currentTimeMillis();lastSync=now;revision++;
        current=makeView(me(),now);
        if(!solo)for(PartyGamesRelayClient.Player p:PartyGamesRelayClient.players())if(!me().equals(p.id()))sendView(p.id(),makeView(p.id(),now),now);
    }
    private static void sendView(String target,View v,long now){
        // The relay routes this host-only event to data.to, never broadcasts private hands.
        JsonObject d=new JsonObject();d.addProperty("to",target);d.addProperty("session",v.session());
        d.addProperty("revision",v.revision());d.addProperty("phase",v.phase().name());d.addProperty("joined",v.joined());
        d.addProperty("round",v.round());d.addProperty("prompt",v.prompt());d.addProperty("judge",v.judge());
        d.addProperty("submitted",v.submitted());d.addProperty("submittedCount",v.submittedCount());
        d.addProperty("winner",v.winner());d.addProperty("winningCard",v.winningCard());
        d.addProperty("message",v.message());d.addProperty("remaining",Math.max(0,v.expiresAt()-now));
        JsonArray hand=new JsonArray();for(int i:v.hand())hand.add(i);d.add("hand",hand);
        JsonArray choices=new JsonArray();for(int i:v.options())choices.add(i);d.add("options",choices);
        JsonArray sc=new JsonArray();for(Score s:v.scores()){
            JsonObject row=new JsonObject();row.addProperty("id",s.id());row.addProperty("name",s.name());row.addProperty("points",s.points());sc.add(row);
        }d.add("scores",sc);
        PartyGamesRelayClient.sendFamilyCardEvent(VIEW,d);
    }
    private static void sendAction(String action,int card){
        if(!PartyGamesRelayClient.hasPartyMembership())return;
        String host=hostId();if(host.isBlank())return;
        JsonObject d=new JsonObject();
        d.addProperty("to",host);d.addProperty("action",action);d.addProperty("session",current==null?"":current.session());
        d.addProperty("round",current==null?0:current.round());d.addProperty("card",card);
        PartyGamesRelayClient.sendFamilyCardEvent(ACTION,d);
    }
    /** Call every client tick; no world/entity changes. */
    public static void tick(){
        long now=System.currentTimeMillis();
        if(table!=null){
            if(!solo&&(!canHost()||!code.equals(PartyGamesRelayClient.lobbyCode()))){
                table=null;current=null;notice="The shared party ended.";retire(session);session="";code="";return;
            }
            boolean changed=false;
            if(!solo)for(String id:new ArrayList<>(table.players.keySet()))if(!member(id))changed|=table.remove(id,now);
            changed|=table.tick(now,solo?BOTS:Set.of());
            if(changed||now-lastSync>=2000)publish();
        }else if(current!=null&&(!PartyGamesRelayClient.hasPartyMembership()||
                !current.party().equals(PartyGamesRelayClient.lobbyCode())||!current.host().equals(hostId()))){
            retire(current.session());current=null;notice="The shared party ended.";
        }
    }
    /** Route only exact family_cards_view/action events here, on the Minecraft client thread. */
    public static void receive(String actor,String event,JsonObject d){
        if(d==null||actor==null||!member(actor)||!PartyGamesRelayClient.hasPartyMembership()||solo)return;
        try{
            if(ACTION.equals(event)){
                if(!localHost()||!me().equals(getString(d,"to",128))||actor.equals(me()))return;
                String action=getString(d,"action",16);
                if("query".equals(action)){long now=System.currentTimeMillis();sendView(actor,makeView(actor,now),now);return;}
                if(!session.equals(getString(d,"session",64)))return;
                long now=System.currentTimeMillis();boolean changed=false;
                if("join".equals(action))changed=table.join(actor);
                else if("leave".equals(action))changed=table.remove(actor,now);
                else if(d.get("round").getAsInt()==table.round){
                    if("submit".equals(action))changed=table.submit(actor,d.get("card").getAsInt(),now);
                    else if("judge".equals(action))changed=table.choose(actor,d.get("card").getAsInt(),now);
                }
                if(changed)publish();
                else sendView(actor,makeView(actor,now),now);
            }else if(VIEW.equals(event)){
                if(localHost()||!actor.equals(hostId())||!PartyGamesRelayClient.playerId().equals(getString(d,"to",128)))return;
                String incoming=getString(d,"session",64);
                try{UUID.fromString(incoming);}catch(IllegalArgumentException ex){return;}
                if(retired.contains(incoming))return;
                long rev=d.get("revision").getAsLong();if(rev<0)return;
                if(current!=null&&current.session().equals(incoming)&&rev<current.revision())return;
                if(d.has("closed")&&d.get("closed").getAsBoolean()){
                    retire(incoming);if(current==null||current.session().equals(incoming)){current=null;notice="The host closed the table.";}return;
                }
                PartyCardRules.Phase phase=PartyCardRules.Phase.valueOf(getString(d,"phase",16));
                boolean joined=d.get("joined").getAsBoolean();
                int round=d.get("round").getAsInt(),prompt=d.get("prompt").getAsInt(),winningCard=d.get("winningCard").getAsInt(),count=d.get("submittedCount").getAsInt();
                if(round<0||round>48||prompt<-1||prompt>=PartyCardRules.PROMPTS.size()||winningCard<-1||winningCard>=PartyCardRules.ANSWERS.size()||count<0||count>12)return;
                List<Integer> hand=cardList(d,"hand",PartyCardRules.HAND_SIZE),choices=cardList(d,"options",12);
                if(!joined&&(!hand.isEmpty()||!choices.isEmpty()))return;
                JsonArray a=d.getAsJsonArray("scores");if(a.size()>12)return;
                ArrayList<Score> sc=new ArrayList<>();Set<String> ids=new HashSet<>();
                for(JsonElement e:a){
                    JsonObject row=e.getAsJsonObject();String id=getString(row,"id",128);int points=row.get("points").getAsInt();
                    if(id.isBlank()||!ids.add(id)||points<0||points>48)return;
                    sc.add(new Score(id,safeName(getString(row,"name",32)),points));
                }
                if(joined&&!ids.contains(PartyGamesRelayClient.playerId()))return;
                long ms=Math.max(0,Math.min(PartyCardRules.SUBMIT_MS,d.get("remaining").getAsLong()));
                if(current!=null&&!current.session().equals(incoming))retire(current.session());
                current=new View(incoming,actor,PartyGamesRelayClient.lobbyCode(),phase,joined,round,prompt,getString(d,"judge",128),
                    hand,choices,List.copyOf(sc),d.get("submitted").getAsBoolean(),count,getString(d,"winner",128),winningCard,
                    getString(d,"message",160),System.currentTimeMillis()+ms,rev);
                notice="";
            }
        }catch(RuntimeException ignored){}
    }
    private static String getString(JsonObject d,String k,int limit){
        if(!d.has(k))return "";
        String s=d.get(k).getAsString();if(s.length()>limit)throw new IllegalArgumentException("oversize "+k);return s;
    }
    private static List<Integer> cardList(JsonObject d,String k,int limit){
        JsonArray a=d.getAsJsonArray(k);if(a.size()>limit)throw new IllegalArgumentException("oversize cards");
        ArrayList<Integer> list=new ArrayList<>();
        for(JsonElement e:a){int i=e.getAsInt();if(i<0||i>=PartyCardRules.ANSWERS.size()||list.contains(i))throw new IllegalArgumentException("invalid card");list.add(i);}
        return List.copyOf(list);
    }
}
