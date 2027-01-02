package uk.bendiebuildstudios.partygames;

import com.google.gson.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** Host-authoritative party drawing rounds, isolated from the real world and other game states. */
public final class PartyDrawingGames {
    public enum Game { DRAW_GUESS("DRAW & GUESS"), GARTIC_PHONE("GARTIC PHONE");
        final String title; Game(String title){this.title=title;} public String title(){return title;} }
    public record Stroke(int x1,int y1,int x2,int y2,int pen,int weight){}
    private record Frame(String author,String text,List<Stroke> ink){}
    public static final int[] PALETTE={0xff171820,0xffdb3b4b,0xfff58e35,0xfff6d54a,0xff46b96e,0xff36bfc6,0xff3e79e2,0xff9865cd,0xffed76ab,0xff815c47,0xffaeb5c0,0xffffffff};
    private static final int MAX_PLAYERS=8,MAX_STROKES=650;
    private static final long DRAW_MS=75000,WRITE_MS=40000,BREAK_MS=4000;
    private static final String[] WORDS={"apple","banana","snowman","butterfly","bicycle","roller coaster","turtle","octopus","rainbow","birthday cake","rocket","castle","pizza","ice cream","rubber duck","treasure chest","umbrella","penguin","lighthouse","guitar","volcano","balloon","sunflower","moon","watermelon","robot","train","fire truck","carousel","elephant","teddy bear","ladybird","dinosaur","cloud","treehouse","sailboat","cupcake","kangaroo","sunglasses","mermaid","dragon","skateboard","giraffe","cactus","mushroom","popcorn","dolphin","snowflake","soccer ball","hot air balloon","telescope","beach","piano","backpack","beehive","traffic light","spider","book","crown","donut","cherry","panda","crocodile","watering can","astronaut","toaster","swing","parrot","jellyfish","fox"};
    private static Game selected=Game.DRAW_GUESS;
    private static String noticeId="",noticeHost="",noticeGame="";
    private static String lobbyId="",lobbyMode="",lobbyLeader="";
    private static final LinkedHashSet<String> ready=new LinkedHashSet<>();
    private static String screenNotice="";
    private static Session session;
    private static SoloDrawingMatch soloMatch;
    private static SoloGarticPractice soloGartic;
    private static int soloInkCount=-1;
    private static String soloHint="";
    // Guests hold only their own view; the host owns the full chains and secret words.
    private static JsonObject view=new JsonObject();
    private static long viewDeadline,viewRevision=-1;
    private static String viewId="",viewHost="";
    private static long localInkAt;
    private static int localInkCount;
    private static long lastViewAt,lastBusyUnreadyAt;
    private static final class Session {
        final String id=UUID.randomUUID().toString(),host=me(),lobby=lobbyId;
        final Game game;
        final List<String> players;
        final Map<String,String> names=new LinkedHashMap<>();
        final Map<String,Integer> scores=new LinkedHashMap<>();
        final Map<String,List<Stroke>> drafts=new HashMap<>();
        final Map<String,Frame> submissions=new HashMap<>();
        final Map<String,long[]> rate=new HashMap<>();
        final Map<String,Long> submitRate=new HashMap<>(),clearRate=new HashMap<>();
        final Map<String,int[]> reveal=new HashMap<>();
        final List<List<Frame>> chains=new ArrayList<>();
        final Set<String> guessed=new HashSet<>();
        final List<String> usedWords=new ArrayList<>();
        int phase,turn;
        long deadline,revision;
        String stage="",word="",message="";
        Session(Game game,List<String> players){
            this.game=game;this.players=List.copyOf(players);
            for(String id:players){names.put(id,playerName(id));scores.put(id,0);chains.add(new ArrayList<>());reveal.put(id,new int[]{0,0});}
        }
        String drawer(){return players.get(turn);}
    }
    private PartyDrawingGames(){}
    static String me(){return PartyGamesRelayClient.playerId();}
    static boolean connected(){return PartyGamesRelayClient.hasPartyMembership();}
    static boolean isHost(){return connected()&&PartyGamesRelayClient.isHost();}
    private static boolean member(String id){return id!=null&&!id.isBlank()&&connected()&&PartyGamesRelayClient.players().stream().anyMatch(p->p.id().equals(id));}
    static boolean busyOther(){
        return PartyGuessWho.active()||PartyNpat.active()||PartyMinigameState.active()||MemoryBuilders.active()||BuildGuess.active()||PartyHangman.active()||PartyFamilyCards.active()||(PartyGamesGameState.active&&!PartyGamesGameState.won);
    }
    private static String playerName(String id){
        return PartyGamesRelayClient.players().stream().filter(p->p.id().equals(id)).findFirst().map(p->{
            String name=SharedPartyGame.memberName(p);
            if(name==null||name.isBlank()||name.equalsIgnoreCase("Player")) return "Player "+(PartyGamesRelayClient.players().indexOf(p)+1);
            return clean(name,25);
        }).orElse("Player");
    }
    static String clean(String raw,int max){
        if(raw==null)return "";
        String s=raw.replaceAll("[\\p{Cntrl}§]"," ").replaceAll("\\s+"," ").trim();
        return s.length()>max?s.substring(0,max):s;
    }
    static String key(String raw){
        return PartyDrawingRules.guessKey(clean(raw,80));
    }
    /** Each step rotates the same bundle to the next participant, without a duplicate recipient. */
    static int chainFor(int player,int phase,int size){return PartyDrawingRules.chainFor(player,phase,size);}
    static int scoreFor(long remaining){return PartyDrawingRules.score(remaining);}
    public static Game game(){return selected;}
    public static boolean solo(){return soloMatch!=null||soloGartic!=null;}
    public static boolean soloTelephone(){return soloGartic!=null;}
    public static String hint(){return solo()?soloHint:"";}
    public static boolean active(){return !viewId.isBlank()&&!stage().equals("RESULT");}
    public static boolean hasSession(){return !viewId.isBlank();}
    public static String stage(){return str(view,"stage");}
    public static String secret(){return str(view,"word");}
    public static String message(){return hasSession()?str(view,"message"):screenNotice;}
    public static boolean canDraw(){return bool(view,"draw");}
    public static boolean canWrite(){return bool(view,"write");}
    public static boolean guessed(){return bool(view,"guessed");}
    public static boolean submitted(){return bool(view,"submitted");}
    public static int seconds(){return (int)Math.max(0,(viewDeadline-System.currentTimeMillis()+999)/1000);}
    public static int currentStep(){return num(view,"step",0);}
    public static int maxSteps(){return num(view,"maxSteps",0);}
    public static int revealChain(){return num(view,"chain",0);}
    public static int revealFrame(){return num(view,"frame",0);}
    public static String revealAuthor(){return str(view,"author");}
    public static String revealOwner(){return str(view,"owner");}
    public static String revealText(){return str(view,"text");}
    public static boolean isRevealDrawing(){return bool(view,"image");}
    public static String drawerName(){return str(view,"drawer");}
    public static List<String> scoreLines(){
        var lines=new ArrayList<String>();JsonArray a=array(view,"scores");
        for(var e:a)if(e.isJsonObject()){var q=e.getAsJsonObject();lines.add(clean(str(q,"name"),25)+"  "+num(q,"score",0));}
        return List.copyOf(lines);
    }
    public static List<Stroke> strokes(){return readInk(array(view,"ink"));}
    public static List<String> readyNames(){
        var r=new ArrayList<String>();
        if(isHost()){for(String id:ready)if(member(id))r.add(playerName(id));}
        else {for(var e:array(view,"ready"))if(e.isJsonPrimitive())r.add(clean(e.getAsString(),25));}
        return List.copyOf(r);
    }
    public static int readyCount(){return readyNames().size();}
    public static boolean readyLocal(){
        return isHost()?ready.contains(me()):bool(view,"readyLocal");
    }
    public static boolean startAllowed(){
        return isHost()&&!busyOther()&&!hasSession()&&lobbyMode.equals(selected.name())&&readyCount()>=(selected==Game.GARTIC_PHONE?3:2);
    }
    public static String lobbyStatus(){
        if(!connected())return "Play solo practice or join/create the shared party.";
        if(!screenNotice.isBlank())return screenNotice;
        if(isHost())return "Invite players to your shared party, then have them open this game and press Ready.";
        if(!noticeGame.equals(selected.name()))return "Waiting for the party host to open this game.";
        return readyLocal()?"You are ready. Waiting for host.":"Press READY to join.";
    }
    public static void open(Game game){if(!WorldGameExclusivity.allowOther())return;
        if(!hasSession()){
            selected=Objects.requireNonNull(game);
            SharedPartyGame.selectForOpen(game==Game.GARTIC_PHONE?"garticphone":"drawguess");
            if(isHost()&&!busyOther()&&(!lobbyMode.equals(game.name())||lobbyId.isBlank()||!lobbyLeader.equals(me())))createLobby(game);
        }
        Minecraft.getInstance().gui.setScreen(new PartyDrawingScreen());
    }
    public static void openParty(){
        SharedPartyGame.openFor(selected==Game.GARTIC_PHONE?"garticphone":"drawguess");
    }
    public static void startSolo(){
        if(busyOther()||hasSession()&&!solo()){screenNotice="Finish your current game first.";return;}
        if(!WorldGameExclusivity.allowOther())return;
        if(!isHost()&&readyLocal()&&!noticeId.isBlank()&&member(noticeHost)){
            var q=new JsonObject();q.addProperty("type","ready");q.addProperty("id",noticeId);q.addProperty("ready",false);sendAction(noticeHost,q);
        }
        // Solo is isolated from the relay. It never creates or joins a separate party.
        session=null;ready.clear();lobbyId=lobbyMode=lobbyLeader="";noticeId=noticeHost=noticeGame="";
        soloMatch=null;soloGartic=null;
        if(selected==Game.GARTIC_PHONE)soloGartic=new SoloGarticPractice(System.currentTimeMillis(),new Random());
        else soloMatch=new SoloDrawingMatch(System.currentTimeMillis(),new Random());
        viewId="solo-"+UUID.randomUUID();viewHost="";viewRevision=0;soloInkCount=-1;soloHint="";
        updateSolo(System.currentTimeMillis());
    }
    private static void updateSolo(long now){
        if(soloGartic!=null){
            var m=soloGartic;var ink=m.ink(now);soloInkCount=ink.size();soloHint="";
            var q=new JsonObject();q.addProperty("stage",m.stage());q.addProperty("message",m.message());
            q.addProperty("step",m.step());q.addProperty("maxSteps",m.stage().equals("RESULT")?SoloGarticPractice.REVEAL_STEPS:2);
            q.addProperty("draw",m.stage().equals("GARTIC_DRAW"));q.addProperty("write",m.stage().equals("GARTIC_GUESS"));
            q.addProperty("drawer","Sketch Bot");q.addProperty("word",m.prompt());q.addProperty("chain",0);q.addProperty("frame",m.reveal());
            q.addProperty("author",m.revealAuthor());q.addProperty("owner","Solo practice");q.addProperty("text",m.revealText());q.addProperty("image",m.image());
            q.add("ink",encodeInk(ink));view=q;viewDeadline=now+m.remaining(now);return;
        }
        if(soloMatch==null)return;
        var m=soloMatch;var ink=m.ink(now);soloInkCount=ink.size();soloHint=m.hint(now);
        var q=new JsonObject();q.addProperty("stage",m.stage());q.addProperty("message",m.message());
        q.addProperty("step",m.index());q.addProperty("maxSteps",SoloDrawingMatch.ROUNDS);
        q.addProperty("draw",m.canDraw());q.addProperty("write",m.canGuess());q.addProperty("drawer",m.index()%2==0?"You":"Sketch Bot");
        q.addProperty("word",m.answer());q.add("ink",encodeInk(ink));var scores=new JsonArray();var score=new JsonObject();
        score.addProperty("name","Your score");score.addProperty("score",m.score());scores.add(score);var bot=new JsonObject();bot.addProperty("name","Sketch Bot");bot.addProperty("score",m.botScore());scores.add(bot);q.add("scores",scores);
        view=q;viewDeadline=now+m.remaining(now);
    }
    private static void createLobby(Game game){
        lobbyId=UUID.randomUUID().toString();lobbyMode=game.name();lobbyLeader=me();ready.clear();ready.add(me());screenNotice="";
        publishLobby();
    }
    private static void publishLobby(){
        if(!isHost()||lobbyId.isBlank()||session!=null)return;
        for(var p:PartyGamesRelayClient.players()){
            var q=new JsonObject();q.addProperty("type","lobby");q.addProperty("id",lobbyId);q.addProperty("game",lobbyMode);
            q.addProperty("readyLocal",ready.contains(p.id()));JsonArray a=new JsonArray();
            for(String id:ready)if(member(id))a.add(playerName(id));
            q.add("ready",a);sendView(p.id(),q);
        }
    }
    public static void toggleReady(){
        if(!connected()){screenNotice="Join a shared party first.";return;}
        if(busyOther()||hasSession()){screenNotice="Finish your current game first.";return;}
        if(isHost()){if(lobbyId.isBlank()||!lobbyMode.equals(selected.name()))createLobby(selected);else publishLobby();return;}
        if(!noticeGame.equals(selected.name())||noticeId.isBlank()||!member(noticeHost)){screenNotice="Waiting for host to invite you.";return;}
        var q=new JsonObject();q.addProperty("type","ready");q.addProperty("id",noticeId);q.addProperty("ready",!readyLocal());sendAction(noticeHost,q);
    }
    public static void start(){
        if(!startAllowed()){screenNotice="Not enough ready players or another game is running.";return;}
        ArrayList<String> roster=new ArrayList<>();for(String id:ready)if(member(id)&&roster.size()<MAX_PLAYERS)roster.add(id);
        if(roster.size()<(selected==Game.GARTIC_PHONE?3:2))return;
        session=new Session(selected,roster);screenNotice="";
        if(selected==Game.DRAW_GUESS)beginDrawTurn(0);else beginGarticPhase(0);
    }
    public static void tick(){
        if(solo()){
            var mc=Minecraft.getInstance();
            if(mc.level==null||mc.player==null||busyOther()){soloMatch=null;soloGartic=null;clearLocal("Solo drawing practice ended.");return;}
            long now=System.currentTimeMillis();
            if(soloGartic!=null){boolean changed=soloGartic.tick(now);if(changed||soloGartic.ink(now).size()!=soloInkCount)updateSolo(now);}
            else {boolean changed=soloMatch.tick(now);if(changed||soloMatch.ink(now).size()!=soloInkCount||!soloMatch.hint(now).equals(soloHint))updateSolo(now);}
            return;
        }
        if(!connected()){
            if(session!=null||!viewId.isBlank()||!lobbyId.isBlank()||!noticeId.isBlank())resetAll();
            return;
        }
        if(!lobbyId.isBlank()&&(!isHost()||!lobbyLeader.equals(me()))) {lobbyId=lobbyMode=lobbyLeader="";ready.clear();}
        if(!viewHost.isBlank()&&!member(viewHost)){clearLocal("Party host left.");session=null;}
        if(session==null){
            long now=System.currentTimeMillis();
            if(isHost()&&!busyOther()&&Minecraft.getInstance().gui.screen() instanceof PartyDrawingScreen&&(!lobbyMode.equals(selected.name())||lobbyId.isBlank()||!lobbyLeader.equals(me())))createLobby(selected);
            if(!isHost()&&readyLocal()&&busyOther()&&!noticeId.isBlank()&&member(noticeHost)&&now-lastBusyUnreadyAt>2000){
                lastBusyUnreadyAt=now;var q=new JsonObject();q.addProperty("type","ready");q.addProperty("id",noticeId);q.addProperty("ready",false);sendAction(noticeHost,q);
            }
            if(isHost()&&!lobbyId.isBlank()&&now-lastViewAt>5000){lastViewAt=now;ready.removeIf(id->!member(id));publishLobby();}
            return;
        }
        if(!isHost()||!session.host.equals(me())){session=null;clearLocal("Party host changed.");return;}
        if(!session.stage.equals("RESULT")&&session.players.stream().anyMatch(id->!member(id))){finish("A player left the party. Round ended.");return;}
        long now=System.currentTimeMillis();
        if(session.stage.equals("RESULT"))return;
        if(now>=session.deadline){
            if(session.game==Game.DRAW_GUESS){
                if(session.stage.equals("BREAK")){if(session.turn+1>=session.players.size())finish("Round complete!");else beginDrawTurn(session.turn+1);}
                else endDrawTurn("Time is up.");
            }else advanceGartic();
        }
    }
    private static void resetAll(){session=null;ready.clear();lobbyId=lobbyMode=lobbyLeader="";noticeId=noticeHost=noticeGame="";clearLocal("Party disconnected.");}
    private static void clearLocal(String message){view=new JsonObject();viewDeadline=0;viewRevision=-1;viewId=viewHost="";screenNotice=message;}
    private static void beginDrawTurn(int turn){
        var s=session;s.turn=turn;s.stage="DRAW";s.guessed.clear();s.drafts.clear();s.drafts.put(s.drawer(),new ArrayList<>());
        var available=Arrays.stream(WORDS).filter(w->!s.usedWords.contains(w)).toList();
        s.word=available.get(java.util.concurrent.ThreadLocalRandom.current().nextInt(available.size()));s.usedWords.add(s.word);
        s.message="Guess the secret word.";s.deadline=System.currentTimeMillis()+DRAW_MS;publish();
    }
    private static void endDrawTurn(String message){
        var s=session;s.stage="BREAK";s.message=message+" The word was: "+s.word;s.deadline=System.currentTimeMillis()+BREAK_MS;publish();
    }
    private static void beginGarticPhase(int phase){
        var s=session;s.phase=phase;s.submissions.clear();s.drafts.clear();
        s.stage=phase%2==1?"GARTIC_DRAW":phase==0?"GARTIC_PROMPT":"GARTIC_GUESS";
        if(phase%2==1)for(String id:s.players)s.drafts.put(id,new ArrayList<>());
        s.deadline=System.currentTimeMillis()+(phase%2==1?DRAW_MS:WRITE_MS);s.message="";publish();
    }
    private static void advanceGartic(){
        var s=session;int n=s.players.size();
        for(int i=0;i<n;i++){
            String id=s.players.get(i);Frame frame=s.submissions.get(id);
            if(frame==null){if(s.phase%2==1)frame=new Frame(s.names.get(id),"",List.copyOf(s.drafts.getOrDefault(id,List.of())));
                else frame=new Frame(s.names.get(id),s.phase==0?WORDS[(i*7)%WORDS.length]:"(no guess)",List.of());}
            s.chains.get(chainFor(i,s.phase,n)).add(frame);
        }
        if(s.phase+1==n)finish("Telephone finished! Reveal the picture chains.");
        else beginGarticPhase(s.phase+1);
    }
    private static void finish(String message){
        if(session==null)return;session.stage="RESULT";session.deadline=0;session.message=message;publish();
    }
    public static void end(){
        if(solo()){soloMatch=null;soloGartic=null;soloInkCount=-1;soloHint="";clearLocal("Solo drawing practice closed.");return;}
        if(isHost()&&session!=null)closeHost();
        else if(hasSession()&&member(viewHost)){var q=baseAction("leave");sendAction(viewHost,q);clearLocal("You left the drawing game.");}
    }
    private static void closeHost(){
        var s=session;if(s==null)return;
        for(String id:s.players){var q=new JsonObject();q.addProperty("type","close");q.addProperty("id",s.id);sendView(id,q);}
        session=null;ready.clear();lobbyId=lobbyMode=lobbyLeader="";clearLocal("Drawing game closed.");
    }
    public static boolean line(int x1,int y1,int x2,int y2,int pen,int weight){
        if(!canDraw()||!hasSession())return false;
        long now=System.currentTimeMillis();
        if(now-localInkAt>=1000){localInkAt=now;localInkCount=0;}
        if(localInkCount>=45)return false;
        localInkCount++;
        if(soloGartic!=null){boolean ok=soloGartic.line(new Stroke(x1,y1,x2,y2,pen,weight));if(ok)updateSolo(now);return ok;}
        if(soloMatch!=null){boolean ok=soloMatch.line(new Stroke(x1,y1,x2,y2,pen,weight),now);if(ok)updateSolo(now);return ok;}
        var q=baseAction("stroke");q.add("stroke",encode(new Stroke(x1,y1,x2,y2,pen,weight)));
        act(q);return true;
    }
    public static void clear(){
        if(soloGartic!=null){soloGartic.clear();updateSolo(System.currentTimeMillis());return;}
        if(soloMatch!=null){soloMatch.clear();updateSolo(System.currentTimeMillis());return;}
        if(canDraw()&&hasSession())act(baseAction("clear"));
    }
    public static void submit(String text){
        if(soloGartic!=null){long now=System.currentTimeMillis();soloGartic.submit(clean(text,72),now);updateSolo(now);return;}
        if(soloMatch!=null){long now=System.currentTimeMillis();if(soloMatch.canDraw())soloMatch.done(now);else soloMatch.guess(clean(text,72),now);updateSolo(now);return;}
        if(!hasSession())return;
        var q=baseAction("submit");q.addProperty("text",clean(text,72));act(q);
    }
    public static void reveal(int chain,int frame){
        if(soloGartic!=null){soloGartic.show(frame);updateSolo(System.currentTimeMillis());return;}
        if(hasSession()&&stage().equals("RESULT")&&selected==Game.GARTIC_PHONE){
            var q=baseAction("reveal");q.addProperty("chain",chain);q.addProperty("frame",frame);act(q);
        }
    }
    private static JsonObject baseAction(String type){
        var q=new JsonObject();q.addProperty("type",type);q.addProperty("id",viewId);q.addProperty("step",currentStep());return q;
    }
    private static void act(JsonObject q){if(isHost()&&session!=null)handleAction(me(),q);else if(member(viewHost))sendAction(viewHost,q);}
    private static void handleAction(String actor,JsonObject q){
        if(session==null||!isHost()||!session.players.contains(actor)||!session.id.equals(str(q,"id")))return;
        var s=session;String type=str(q,"type");
        if(type.equals("leave")){finish("A player left the game. Round ended.");return;}
        if(type.equals("reveal")&&s.stage.equals("RESULT")&&s.game==Game.GARTIC_PHONE){
            int n=s.players.size(),c=Math.max(0,Math.min(n-1,num(q,"chain",0)));
            int k=Math.max(0,Math.min(s.chains.get(c).size()-1,num(q,"frame",0)));
            s.reveal.put(actor,new int[]{c,k});publishTo(actor);return;
        }
        if(num(q,"step",-1)!=(s.game==Game.DRAW_GUESS?s.turn:s.phase)||s.deadline<System.currentTimeMillis()||s.stage.equals("RESULT")||s.stage.equals("BREAK"))return;
        if(type.equals("stroke")||type.equals("clear")){
            if(!drawerAllowed(s,actor))return;
            if(type.equals("clear")){
                long now=System.currentTimeMillis();if(now-s.clearRate.getOrDefault(actor,0L)<500)return;
                s.clearRate.put(actor,now);s.drafts.get(actor).clear();inkEvent(s,actor,null);return;
            }
            Stroke st=readStroke(q.get("stroke"));if(st==null)return;
            List<Stroke> draft=s.drafts.get(actor);if(draft==null||draft.size()>=MAX_STROKES)return;
            long now=System.currentTimeMillis();long[] r=s.rate.computeIfAbsent(actor,k->new long[]{now,0});
            if(now-r[0]>=1000){r[0]=now;r[1]=0;}if(r[1]++>=60)return;
            draft.add(st);inkEvent(s,actor,st);return;
        }
        if(!type.equals("submit"))return;String answer=clean(str(q,"text"),72);
        long now=System.currentTimeMillis();if(now-s.submitRate.getOrDefault(actor,0L)<250)return;s.submitRate.put(actor,now);
        if(s.game==Game.DRAW_GUESS){
            if(actor.equals(s.drawer())||s.guessed.contains(actor)||answer.isBlank())return;
            if(key(answer).equals(key(s.word))){
                s.guessed.add(actor);s.scores.merge(actor,scoreFor(s.deadline-System.currentTimeMillis()),Integer::sum);s.scores.merge(s.drawer(),50,Integer::sum);
                s.message=s.names.get(actor)+" guessed correctly!";
                if(s.guessed.size()==s.players.size()-1)endDrawTurn("Everyone guessed correctly!");else publish();
            }else{s.message=s.names.get(actor)+": "+answer;publish();}
        }else{
            if(s.submissions.containsKey(actor))return;
            if(s.phase%2==1)s.submissions.put(actor,new Frame(s.names.get(actor),"",List.copyOf(s.drafts.getOrDefault(actor,List.of()))));
            else if(!answer.isBlank())s.submissions.put(actor,new Frame(s.names.get(actor),answer,List.of()));
            if(s.submissions.size()==s.players.size())advanceGartic();else publish();
        }
    }
    private static boolean drawerAllowed(Session s,String actor){
        return s.game==Game.DRAW_GUESS?s.stage.equals("DRAW")&&s.drawer().equals(actor):s.stage.equals("GARTIC_DRAW")&&!s.submissions.containsKey(actor)&&s.drafts.containsKey(actor);
    }
    private static void inkEvent(Session s,String drawer,Stroke st){
        for(String id:s.players)if(s.game==Game.DRAW_GUESS||id.equals(drawer)){
            var q=new JsonObject();q.addProperty("type","ink");q.addProperty("id",s.id);q.addProperty("step",s.game==Game.DRAW_GUESS?s.turn:s.phase);
            if(st!=null)q.add("stroke",encode(st));else q.addProperty("clear",true);
            sendView(id,q);
        }
    }
    private static void publish(){if(session!=null){session.revision++;for(String id:session.players)publishTo(id);}}
    private static void publishTo(String id){
        var s=session;if(s==null)return;
        var v=new JsonObject();v.addProperty("type","state");v.addProperty("id",s.id);v.addProperty("lobby",s.lobby);v.addProperty("game",s.game.name());
        v.addProperty("revision",s.revision);v.addProperty("stage",s.stage);v.addProperty("remaining",Math.max(0,s.deadline-System.currentTimeMillis()));v.addProperty("message",s.message);
        v.addProperty("step",s.game==Game.DRAW_GUESS?s.turn:s.phase);v.addProperty("maxSteps",s.players.size());
        v.addProperty("draw",drawerAllowed(s,id));v.addProperty("submitted",s.submissions.containsKey(id));
        List<Stroke> ink=List.of();
        if(s.game==Game.DRAW_GUESS){
            v.addProperty("drawer",s.names.get(s.drawer()));
            v.addProperty("word",s.drawer().equals(id)||s.stage.equals("BREAK")||s.stage.equals("RESULT")?s.word:"");
            v.addProperty("write",s.stage.equals("DRAW")&&!id.equals(s.drawer())&&!s.guessed.contains(id));v.addProperty("guessed",s.guessed.contains(id));
            ink=s.drafts.getOrDefault(s.drawer(),List.of());
            var scores=new JsonArray();s.scores.entrySet().stream().sorted(Map.Entry.<String,Integer>comparingByValue().reversed()).forEach(entry->{var score=new JsonObject();score.addProperty("name",s.names.get(entry.getKey()));score.addProperty("score",entry.getValue());scores.add(score);});v.add("scores",scores);
        }else if(s.stage.equals("RESULT")){
            int[] page=s.reveal.getOrDefault(id,new int[]{0,0});int c=page[0],k=page[1];v.addProperty("chain",c);v.addProperty("frame",k);v.addProperty("owner",s.names.get(s.players.get(c)));
            var chain=s.chains.get(c);if(k<chain.size()){var f=chain.get(k);v.addProperty("author",f.author());v.addProperty("text",f.text());v.addProperty("image",k%2==1);ink=f.ink();}
        }else{
            int c=chainFor(s.players.indexOf(id),s.phase,s.players.size());v.addProperty("write",s.phase%2==0&&!s.submissions.containsKey(id));
            if(s.phase%2==1){v.addProperty("word",s.chains.get(c).get(s.phase-1).text());ink=s.drafts.getOrDefault(id,List.of());}
            else if(s.phase>0)ink=s.chains.get(c).get(s.phase-1).ink();
            v.addProperty("readyTotal",s.submissions.size());
        }
        v.add("ink",encodeInk(ink));sendView(id,v);
    }
    private static void sendView(String to,JsonObject q){
        if(to.equals(me())){receiveView(me(),q);return;}
        if(member(to)){q.addProperty("to",to);PartyGamesRelayClient.sendDrawingEvent("drawing_view",q);}
    }
    private static void sendAction(String to,JsonObject q){
        if(member(to)){q.addProperty("to",to);PartyGamesRelayClient.sendDrawingEvent("drawing_action",q);}
    }
    public static void receive(String actor,String event,JsonObject q){
        try{
            if(solo()||!member(actor)||actor.equals(me())||q==null||!me().equals(str(q,"to")))return;
            if(event.equals("drawing_view")&&PartyGamesRelayClient.players().stream().anyMatch(p->p.host()&&p.id().equals(actor)))receiveView(actor,q);
            else if(event.equals("drawing_action")&&isHost()){
                if(str(q,"type").equals("ready")&&session==null&&lobbyId.equals(str(q,"id"))&&!lobbyId.isBlank()){
                    if(bool(q,"ready")&&ready.size()<MAX_PLAYERS)ready.add(actor);else if(!bool(q,"ready"))ready.remove(actor);publishLobby();
                }else handleAction(actor,q);
            }
        }catch(RuntimeException ignored){}
    }
    private static void receiveView(String actor,JsonObject q){
        String type=str(q,"type"),id=str(q,"id");
        if(type.equals("lobby")){
            if(hasSession()||id.isBlank())return;
            String mode=str(q,"game");try{Game.valueOf(mode);}catch(RuntimeException ex){return;}
            boolean fresh=!noticeId.equals(id)||!noticeHost.equals(actor);
            noticeId=id;noticeHost=actor;noticeGame=mode;view=q.deepCopy();screenNotice="";
            if(fresh&&!actor.equals(me())&&Minecraft.getInstance().player!=null)
                Minecraft.getInstance().player.sendSystemMessage(Component.literal("§dParty drawing invitation: "+Game.valueOf(mode).title()+". Open the minigame and press READY."));
        }else if(type.equals("state")){
            String mode=str(q,"game");Game g;try{g=Game.valueOf(mode);}catch(RuntimeException ex){return;}
            if(id.isBlank()||!id.equals(viewId)&&(!noticeId.equals(str(q,"lobby"))||!noticeHost.equals(actor)||(!actor.equals(me())&&(!readyLocal()||busyOther()))))return;
            long revision=q.has("revision")?q.get("revision").getAsLong():-1;
            if(id.equals(viewId)&&(!viewHost.equals(actor)||revision<viewRevision))return;
            boolean first=!id.equals(viewId);viewId=id;viewHost=actor;viewRevision=revision;selected=g;
            view=q.deepCopy();viewDeadline=System.currentTimeMillis()+Math.min(DRAW_MS,Math.max(0,num(q,"remaining",0)));
            if(first&&!actor.equals(me())&&Minecraft.getInstance().player!=null)
                Minecraft.getInstance().player.sendSystemMessage(Component.literal("§a"+g.title()+" has started. Open the game to play."));
        }else if(type.equals("close")){
            if(id.equals(viewId)&&actor.equals(viewHost)){clearLocal("Drawing game ended.");noticeId=noticeHost=noticeGame="";}
        }else if(type.equals("ink")){
            if(!id.equals(viewId)||!actor.equals(viewHost)||num(q,"step",-1)!=currentStep())return;
            if(bool(q,"clear"))view.add("ink",new JsonArray());
            else {Stroke st=readStroke(q.get("stroke"));JsonArray ink=array(view,"ink");if(st!=null&&ink.size()<MAX_STROKES){ink.add(encode(st));view.add("ink",ink);}}
        }
    }
    private static JsonArray encode(Stroke s){var a=new JsonArray();a.add(s.x1());a.add(s.y1());a.add(s.x2());a.add(s.y2());a.add(s.pen());a.add(s.weight());return a;}
    private static JsonArray encodeInk(List<Stroke> strokes){var a=new JsonArray();for(var s:strokes)a.add(encode(s));return a;}
    private static Stroke readStroke(JsonElement e){
        try{if(e==null||!e.isJsonArray())return null;var a=e.getAsJsonArray();if(a.size()!=6)return null;
            int x=a.get(0).getAsInt(),y=a.get(1).getAsInt(),x2=a.get(2).getAsInt(),y2=a.get(3).getAsInt(),p=a.get(4).getAsInt(),w=a.get(5).getAsInt();
            if(!PartyDrawingRules.validStroke(x,y,x2,y2,p,w,PALETTE.length))return null;
            return new Stroke(x,y,x2,y2,p,w);
        }catch(RuntimeException ex){return null;}
    }
    private static List<Stroke> readInk(JsonArray a){
        var out=new ArrayList<Stroke>();for(var e:a){Stroke s=readStroke(e);if(s!=null)out.add(s);if(out.size()>=MAX_STROKES)break;}return List.copyOf(out);
    }
    private static JsonArray array(JsonObject q,String k){return q.has(k)&&q.get(k).isJsonArray()?q.getAsJsonArray(k):new JsonArray();}
    private static String str(JsonObject q,String k){try{return q.has(k)?q.get(k).getAsString():"";}catch(RuntimeException ex){return "";}}
    private static int num(JsonObject q,String k,int fallback){try{return q.has(k)?q.get(k).getAsInt():fallback;}catch(RuntimeException ex){return fallback;}}
    private static boolean bool(JsonObject q,String k){try{return q.has(k)&&q.get(k).getAsBoolean();}catch(RuntimeException ex){return false;}}
}
