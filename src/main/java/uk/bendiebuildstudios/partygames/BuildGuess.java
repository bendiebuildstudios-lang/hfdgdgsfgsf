package uk.bendiebuildstudios.partygames;

import com.google.gson.*;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.nio.file.*;
import java.util.*;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Build and Guess: one shared virtual 15x15x15 plot, private prompts, timed turns. */
public final class BuildGuess {
    private BuildGuess(){}
    private enum Phase { IDLE, BUILD, REVEAL, FINISHED }
    private record Arena(String name,BlockPos corner,String warp){Arena(String name,BlockPos corner){this(name,corner,"");}}
    private static final class Member{
        final String id,name;
        int score,turns;
        boolean guessed;
        Member(String id,String name){this.id=id;this.name=name;}
    }
    private static final Map<String,Arena> MAPS=new LinkedHashMap<>();
    private static final Map<String,Member> PLAYERS=new LinkedHashMap<>();
    private static final Map<Integer,String> BLOCKS=new LinkedHashMap<>();
    private static final Map<String,Long> GUESS_COOLDOWN=new HashMap<>();
    private static final List<String> TURN_ORDER=new ArrayList<>(),WORDS=new ArrayList<>();
    private static final Path FILE=FabricLoader.getInstance().getConfigDir().resolve("party-build-guess.json");
    private static boolean loaded,loadError,preview,solo,authority,returnEligible;
    private static String selected="",session="",lastSession="",hostId="",localId="",builder="",secret="",localPrompt="",reveal="",status="",warpedSession="";
    private static long sequence,lastSequence;
    private static Object world;
    private static Arena arena;
    private static Phase phase=Phase.IDLE;
    private static int round,ticks,nextTurn,inputCooldown,guessCooldown,feedbackTicks;
    private static String guessFeedback="";

    public static synchronized boolean active(){return phase!=Phase.IDLE;}
    private static boolean returned(){return !session.isBlank()&&session.equals(warpedSession);}
    public static synchronized boolean controlsActive(){return active()&&!returned();}
    static synchronized boolean visible(){return active()&&!returned()&&Minecraft.getInstance().level==world||preview&&!active()&&selectedArena()!=null;}
    private static boolean otherGame(){return BuildBattle.active()||MemoryBuilders.active()||PartyMinigameState.active()||PartyDrawingGames.active()||PartyHangman.active()||PartyFamilyCards.active()||PartyGamesGameState.active&&!PartyGamesGameState.won;}
    private static Arena selectedArena(){load();return MAPS.get(selected);}
    private static List<String> names(){load();return List.copyOf(MAPS.keySet());}
    private static JsonArray pos(BlockPos p){var a=new JsonArray();a.add(p.getX());a.add(p.getY());a.add(p.getZ());return a;}
    private static BlockPos pos(JsonArray v){
        if(v==null||v.size()!=3)throw new IllegalArgumentException();
        int x=v.get(0).getAsInt(),y=v.get(1).getAsInt(),z=v.get(2).getAsInt();
        if(Math.abs((long)x)>29999980||Math.abs((long)z)>29999980||Math.abs((long)y)>2048)throw new IllegalArgumentException();
        return new BlockPos(x,y,z);
    }
    private static JsonObject json(Arena a){var j=new JsonObject();j.addProperty("name",a.name());j.add("corner",pos(a.corner()));j.addProperty("warp",a.warp());return j;}
    private static Arena parseArena(JsonObject j){
        String n=j.get("name").getAsString();if(!n.matches("[A-Za-z0-9_-]{1,32}"))throw new IllegalArgumentException();
        String configured=j.has("warp")?j.get("warp").getAsString():"";String warp=BuildingArenaRules.warpName(configured);if(!configured.isBlank()&&warp.isEmpty())throw new IllegalArgumentException("Invalid warp name");return new Arena(n,pos(j.getAsJsonArray("corner")),warp);
    }
    private static void load(){
        if(loaded)return;loaded=true;
        try{if(Files.exists(FILE)){var j=JsonParser.parseString(Files.readString(FILE)).getAsJsonObject();Map<String,Arena> read=new LinkedHashMap<>();for(var a:j.getAsJsonArray("maps")){Arena v=parseArena(a.getAsJsonObject());if(read.putIfAbsent(v.name(),v)!=null)throw new IllegalArgumentException("Duplicate arena");}MAPS.putAll(read);selected=j.has("selected")?j.get("selected").getAsString():"";if(!MAPS.containsKey(selected))selected="";}}catch(Exception e){loadError=true;}
    }
    private static boolean persist(Map<String,Arena> maps,String selection){
        load();if(loadError)return false;Path temp=null;
        try{var j=new JsonObject();j.addProperty("selected",selection);var a=new JsonArray();maps.values().forEach(v->a.add(json(v)));j.add("maps",a);Files.createDirectories(FILE.getParent());
            temp=Files.createTempFile(FILE.getParent(),"party-build-guess-",".tmp");Files.writeString(temp,j.toString());
            try{Files.move(temp,FILE,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}catch(AtomicMoveNotSupportedException e){Files.move(temp,FILE,StandardCopyOption.REPLACE_EXISTING);}
            MAPS.clear();MAPS.putAll(maps);selected=selection;return true;
        }catch(Exception e){return false;}finally{if(temp!=null)try{Files.deleteIfExists(temp);}catch(Exception ignored){}}
    }
    private static int feedback(FabricClientCommandSource s,String message,boolean ok){s.sendFeedback(Component.literal((ok?"§a":"§e")+message));return ok?1:0;}
    static int create(String name,FabricClientCommandSource s){
        load();var mc=Minecraft.getInstance();
        if(active()||otherGame()||mc.player==null||!name.matches("[A-Za-z0-9_-]{1,32}")||MAPS.containsKey(name))return feedback(s,"Choose a new valid arena name outside a game.",false);
        var next=new LinkedHashMap<>(MAPS);next.put(name,new Arena(name,mc.player.blockPosition()));
        if(!persist(next,name))return feedback(s,"Couldn't create arena; existing configuration was left untouched.",false);
        preview=true;return feedback(s,"Created a 15×15×15 virtual plot. Use /amap buildguess test or start; a return warp is optional.",true);
    }
    private static int quickPlot(FabricClientCommandSource source){
        load();String name="GuessPlot";int i=2;while(MAPS.containsKey(name))name="GuessPlot"+(i++);
        return create(name,source);
    }
    private static boolean selectNamed(String name){load();return !active()&&MAPS.containsKey(name)&&persist(new LinkedHashMap<>(MAPS),name);}
    private static int use(String name,FabricClientCommandSource s){
        if(!selectNamed(name))return feedback(s,"Unknown arena, game active, or configuration unavailable.",false);
        var a=selectedArena();return feedback(s,"Selected "+name+" • "+(a.warp().isBlank()?"No optional return warp":"/warp "+a.warp()),true);
    }
    private static int corner(FabricClientCommandSource s){
        var a=selectedArena();var mc=Minecraft.getInstance();if(active()||otherGame()||a==null||mc.player==null)return feedback(s,"Select an arena outside a game first.",false);
        var next=new LinkedHashMap<>(MAPS);next.put(a.name(),new Arena(a.name(),mc.player.blockPosition(),a.warp()));
        if(!persist(next,a.name()))return feedback(s,"Couldn't save arena; existing configuration was left untouched.",false);
        preview=true;return feedback(s,"Moved plot lower corner.",true);
    }
    private static int setWarp(String input,FabricClientCommandSource s){
        var a=selectedArena();String warp=BuildingArenaRules.warpName(input);
        if(a==null||warp.isBlank()||active()||otherGame())return feedback(s,"Select an arena outside a game, then /amap buildguess warp <warp-name> (letters/numbers/_/- only).",false);
        var next=new LinkedHashMap<>(MAPS);next.put(a.name(),new Arena(a.name(),a.corner(),warp));
        if(!persist(next,a.name()))return feedback(s,"Couldn't save warp; existing configuration was left untouched.",false);
        return feedback(s,"Saved /warp "+warp+" for "+a.name()+". Players return here when the match finishes.",true);
    }
    private static int list(FabricClientCommandSource s){
        var a=selectedArena();return feedback(s,"Arenas: "+String.join(", ",names())+(a==null?"":" | Selected: "+a.name()+" | Warp: "+(a.warp().isBlank()?"not set (optional)":a.warp())),true);
    }
    private static boolean sendWarp(String input){
        var mc=Minecraft.getInstance();String warp=BuildingArenaRules.warpName(input);
        if(warp.isBlank()||mc.player==null||mc.player.connection==null)return false;
        try{mc.player.connection.sendCommand("warp "+warp);return true;}catch(RuntimeException e){return false;}
    }
    private static int travel(FabricClientCommandSource s){
        var a=selectedArena();if(a==null||active()||otherGame())return feedback(s,"Select an arena and travel before starting a game.",false);
        boolean ok=sendWarp(a.warp());return feedback(s,ok?"Travelling to saved arena warp.":"Configure the arena warp first or join the server.",ok);
    }
    private static void maybeReturn(){
        if(!returnEligible||phase!=Phase.FINISHED||arena==null||arena.warp().isBlank()||returned()||!PLAYERS.containsKey(localId))return;
        if(sendWarp(arena.warp()))warpedSession=session;
    }
    static int guide(FabricClientCommandSource s){
        s.sendFeedback(Component.literal("§6BUILD & GUESS\n§e/amap create <name> buildguess §7— stand at the lower northwest corner of a clear 15×15×15 space.\n§e/amap buildguess start §7— start party, test §7— solo practice. No warp needed if everyone is already there.\nOptional: use <name> to select arena, corner to reposition, preview to toggle the border, warp <warp-name> to save a return warp, travel to visit it.\n§e/amap buildguess guess <word> §7— submit privately during a turn.\n§e/amap buildguess end §7— leave/end the game.\nOne builder gets a secret prompt and nine virtual palette colours. Right-click place and left-click remove. Everyone else watches and guesses; no real blocks change."));
        return 1;
    }
    static LiteralArgumentBuilder<FabricClientCommandSource> commands(){
        return ClientCommands.literal("buildguess").executes(c->guide(c.getSource()))
            .then(ClientCommands.literal("guide").executes(c->guide(c.getSource())))
            .then(ClientCommands.literal("plot").executes(c->quickPlot(c.getSource())).then(ClientCommands.argument("name",StringArgumentType.word()).executes(c->create(StringArgumentType.getString(c,"name"),c.getSource()))))
            .then(ClientCommands.literal("create").then(ClientCommands.argument("name",StringArgumentType.word()).executes(c->create(StringArgumentType.getString(c,"name"),c.getSource()))))
            .then(ClientCommands.literal("use").then(ClientCommands.argument("name",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(names(),b)).executes(c->use(StringArgumentType.getString(c,"name"),c.getSource()))))
            .then(ClientCommands.literal("list").executes(c->list(c.getSource())))
            .then(ClientCommands.literal("warp").then(ClientCommands.argument("warpName",StringArgumentType.word()).executes(c->setWarp(StringArgumentType.getString(c,"warpName"),c.getSource()))))
            .then(ClientCommands.literal("travel").executes(c->travel(c.getSource())))
            .then(ClientCommands.literal("corner").executes(c->corner(c.getSource())))
            .then(ClientCommands.literal("preview").executes(c->{preview=!preview;return feedback(c.getSource(),"Build & Guess plot preview "+(preview?"on":"off"),true);}))
            .then(ClientCommands.literal("start").executes(c->{boolean ok=start(false);return feedback(c.getSource(),ok?"Build & Guess started.":status,ok);}))
            .then(ClientCommands.literal("test").executes(c->{boolean ok=start(true);return feedback(c.getSource(),ok?"Build & Guess practice started.":status,ok);}))
            .then(ClientCommands.literal("guess").then(ClientCommands.argument("word",StringArgumentType.greedyString()).executes(c->guess(StringArgumentType.getString(c,"word"),c.getSource()))))
            .then(ClientCommands.literal("end").executes(c->{if(!canEnd())return PartyGameLeave.hostOnly(c.getSource());stop();return 1;}))
            .then(ClientCommands.literal("leave").executes(c->{stop();return 1;}));
    }
    static int guess(String word,FabricClientCommandSource s){boolean ok=submitGuess(word);return feedback(s,ok?"Guess submitted privately.":"You cannot guess now; wait for a new turn.",ok);}
    static void open(){SharedPartyGame.selectForOpen("buildguess");if(active())openGuess();else Minecraft.getInstance().gui.setScreen(new Menu());}
    static void openGuess(){if(active())Minecraft.getInstance().gui.setScreen(new GuessScreen());else open();}
    static boolean startNamed(String name){load();if(!MAPS.containsKey(name))return false;selected=name;return start(false);}
    private static final class Menu extends Screen{
        private int page;
        Menu(){super(Component.literal("Build & Guess"));}
        private void rebuild(){clearWidgets();init();}
        @Override protected void init(){
            var list=names();int x=width/2-108,y=52,slots=Math.max(1,(height-118)/25),pages=Math.max(1,(list.size()+slots-1)/slots);page=Math.min(page,pages-1);
            for(int i=page*slots;i<Math.min(list.size(),(page+1)*slots);i++){String name=list.get(i);
                addRenderableWidget(Button.builder(Component.literal((name.equals(selected)?"✓ ":"")+name),b->{if(!selectNamed(name))status="Couldn't select arena.";else status=selectedArena().warp().isBlank()?"Ready to play":"/warp "+selectedArena().warp();rebuild();}).bounds(x,y,216,22).build());y+=25;
            }
            if(pages>1){addRenderableWidget(Button.builder(Component.literal("<"),b->{page=Math.max(0,page-1);rebuild();}).bounds(x,height-75,34,19).build());addRenderableWidget(Button.builder(Component.literal(">"),b->{page=Math.min(pages-1,page+1);rebuild();}).bounds(x+182,height-75,34,19).build());}
            addRenderableWidget(Button.builder(Component.literal("PRACTICE"),b->{if(start(true))onClose();}).bounds(x,height-53,104,22).build());
            addRenderableWidget(Button.builder(Component.literal("START PARTY"),b->{if(start(false))onClose();}).bounds(x+112,height-53,104,22).build());
            addRenderableWidget(Button.builder(Component.literal("BACK"),b->Minecraft.getInstance().gui.setScreen(new PartyGamesMenuScreen())).bounds(x,height-27,216,20).build());
        }
        @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
            g.fill(0,0,width,height,0xff181326);g.centeredText(font,Component.literal("BUILD & GUESS"),width/2,12,0xffffcf58);
            g.centeredText(font,Component.literal(names().isEmpty()?"Create a plot with /amap create <name> buildguess":"Choose your 15×15×15 building plot"),width/2,30,0xffffffff);
            if(!status.isBlank())g.centeredText(font,Component.literal(font.plainSubstrByWidth(status,width-10)),width/2,42,0xffffaaaa);
            super.extractRenderState(g,mx,my,delta);
        }
        @Override public boolean isPauseScreen(){return false;}
    }
    private static final class GuessScreen extends Screen{
        private EditBox box;
        GuessScreen(){super(Component.literal("Guess the Build"));}
        @Override protected void init(){
            int x=width/2-100,y=height/2;
            if(phase==Phase.BUILD&&!localId.equals(builder)&&!solo){
                box=new EditBox(font,x,y-12,200,20,Component.literal("Your guess"));box.setMaxLength(80);addRenderableWidget(box);
                addRenderableWidget(Button.builder(Component.literal("SUBMIT GUESS"),b->{if(submitGuess(box.getValue()))onClose();}).bounds(x,y+13,200,22).build());
            }
            addRenderableWidget(Button.builder(Component.literal("BACK TO WORLD"),b->onClose()).bounds(x,y+40,200,22).build());
            if(authority||solo)addRenderableWidget(Button.builder(Component.literal("END GAME"),b->{stop();onClose();}).bounds(x,y+65,200,20).build());
        }
        @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
            g.fill(0,0,width,height,0x55131220);int x=width/2,y=height/2;
            g.fill(x-110,y-54,x+110,y+90,0xeb201c32);
            g.centeredText(font,Component.literal(localId.equals(builder)?"YOU ARE THE BUILDER":"GUESS THE BUILD"),x,y-43,0xffffcf58);
            String line=localId.equals(builder)?(privateWord().isBlank()?"Waiting for your prompt":privateWord()):"Your guess stays inside the party game";
            g.centeredText(font,Component.literal(font.plainSubstrByWidth(line,202)),x,y-26,0xffffffff);
            super.extractRenderState(g,mx,my,delta);
        }
        @Override public boolean isPauseScreen(){return false;}
    }
    private static String currentHost(){return PartyGamesRelayClient.players().stream().filter(p->p.host()).map(p->p.id()).findFirst().orElse("");}
    private static boolean participant(String id){return solo?localId.equals(id):PartyGamesRelayClient.players().stream().anyMatch(p->p.id().equals(id));}
    static synchronized boolean start(boolean practice){
        var mc=Minecraft.getInstance();Arena a=selectedArena();
        if(active()||otherGame()||mc.player==null||mc.level==null||a==null){status="Select an arena outside an active game.";return false;}
        
        if(!practice&&(!PartyGamesRelayClient.hasPartyMembership()||!PartyGamesRelayClient.isHost()||PartyGamesRelayClient.players().size()<2)){status="Host a party with at least two players.";return false;}
        solo=practice;authority=true;world=mc.level;arena=a;preview=false;session=UUID.randomUUID().toString();sequence=0;round=0;nextTurn=0;status="";returnEligible=true;
        hostId=solo?"local":PartyGamesRelayClient.playerId();localId=solo?"local":PartyGamesRelayClient.playerId();
        PLAYERS.clear();TURN_ORDER.clear();WORDS.clear();WORDS.addAll(BuildGuessRules.PROMPTS);Collections.shuffle(WORDS);
        if(solo)PLAYERS.put(localId,new Member(localId,mc.player.getGameProfile().name()));
        else for(var member:PartyGamesRelayClient.players()){if(PLAYERS.size()>=12)break;PLAYERS.put(member.id(),new Member(member.id(),SharedPartyGame.memberName(member)));}
        if(!PLAYERS.containsKey(localId)||!solo&&PLAYERS.size()<2){clear();status="At least two participants are required.";return false;}
        TURN_ORDER.addAll(PLAYERS.keySet());Collections.shuffle(TURN_ORDER);if(!solo)SharedPartyGame.noteGame("buildguess",a.name());
        beginTurn();return true;
    }
    private static void beginTurn(){
        while(nextTurn<TURN_ORDER.size()&&(!participant(TURN_ORDER.get(nextTurn))||!PLAYERS.containsKey(TURN_ORDER.get(nextTurn))))nextTurn++;
        if(nextTurn>=TURN_ORDER.size()){finish();return;}
        round++;builder=TURN_ORDER.get(nextTurn++);secret=WORDS.get((round-1)%WORDS.size());localPrompt="";reveal="";guessFeedback="";feedbackTicks=0;BLOCKS.clear();GUESS_COOLDOWN.clear();
        for(var p:PLAYERS.values())p.guessed=false;
        PLAYERS.get(builder).turns++;phase=Phase.BUILD;ticks=BuildGuessRules.BUILD_TICKS;publish();sendPrompt();
    }
    private static void sendPrompt(){
        if(!authority||phase!=Phase.BUILD||builder.equals(localId)||solo)return;
        var j=new JsonObject();j.addProperty("to",builder);j.addProperty("session",session);j.addProperty("round",round);j.addProperty("word",secret);
        PartyGamesRelayClient.sendBuildGuessEvent("build_guess_prompt",j);
    }
    private static String privateWord(){return localId.equals(builder)?(authority?secret:localPrompt):"";}
    private static void endTurn(){if(phase!=Phase.BUILD)return;phase=Phase.REVEAL;reveal=secret;ticks=BuildGuessRules.REVEAL_TICKS;publish();}
    private static int highScore(){return PLAYERS.values().stream().mapToInt(p->p.score).max().orElse(0);}
    private static String winner(){
        int high=highScore();if(solo)return "PRACTICE COMPLETE";
        var win=PLAYERS.values().stream().filter(p->p.score==high).map(p->p.name).toList();
        return win.isEmpty()?"MATCH COMPLETE":(win.size()>1?"DRAW • ":"WINNER • ")+String.join(", ",win);
    }
    private static void finish(){phase=Phase.FINISHED;ticks=BuildGuessRules.FINISH_TICKS;publish();recordResult();maybeReturn();}
    private static void recordResult(){
        if(solo||PLAYERS.size()<2)return;var me=PLAYERS.get(localId);if(me!=null)PartyProfileStats.record("BUILD_GUESS",session,me.score==highScore()&&PLAYERS.values().stream().filter(p->p.score==highScore()).count()==1,0);
    }
    private static void clear(){phase=Phase.IDLE;arena=null;world=null;PLAYERS.clear();TURN_ORDER.clear();WORDS.clear();BLOCKS.clear();GUESS_COOLDOWN.clear();secret=localPrompt=reveal=builder="";ticks=0;feedbackTicks=0;guessFeedback="";authority=false;solo=false;preview=false;returnEligible=false;}
    static synchronized boolean canEnd(){return !active()||authority;}
    public static synchronized void stop(){
        if(!active())return;if(authority){phase=Phase.IDLE;publish();}else{var j=action("leave");PartyGamesRelayClient.sendBuildGuessEvent("build_guess_action",j);}
        lastSession=session;lastSequence=Long.MAX_VALUE;clear();
    }
    public static synchronized void tick(){
        if(inputCooldown>0)inputCooldown--;if(guessCooldown>0)guessCooldown--;if(feedbackTicks>0)feedbackTicks--;if(!active())return;
        var mc=Minecraft.getInstance();if((mc.level==null||mc.level!=world)&&!returned()||!solo&&(!PartyGamesRelayClient.hasPartyMembership()||!hostId.equals(currentHost()))){lastSession=session;lastSequence=Long.MAX_VALUE;clear();return;}
        if(ticks>0)ticks--;if(!authority){maybeReturn();return;}
        if(!solo&&PLAYERS.keySet().stream().filter(BuildGuess::participant).count()<2&&phase==Phase.BUILD){stop();return;}
        if(phase==Phase.BUILD&&!participant(builder)){endTurn();return;}
        if(ticks%20==0)publish();
        if(ticks%100==0&&phase==Phase.BUILD)sendPrompt();
        if(ticks>0)return;
        switch(phase){case BUILD->endTurn();case REVEAL->beginTurn();case FINISHED->stop();default->{}}
    }
    private static JsonObject action(String kind){var j=new JsonObject();j.addProperty("kind",kind);j.addProperty("session",session);j.addProperty("size",BuildGuessRules.SIZE);j.addProperty("round",round);return j;}
    private static String selectedBlock(){var p=Minecraft.getInstance().player;if(p==null)return "";int slot=p.getInventory().getSelectedSlot();return slot>=0&&slot<BuildGuessRules.PALETTE.size()?BuildGuessRules.PALETTE.get(slot):"";}
    static synchronized ItemStack heldStack(){if(!controlsActive())return null;return phase==Phase.BUILD&&localId.equals(builder)?MemoryBuilders.stack(selectedBlock(),64):ItemStack.EMPTY;}
    static synchronized boolean input(boolean place){
        if(!controlsActive())return false;
        if(phase!=Phase.BUILD||!localId.equals(builder)||inputCooldown>0||arena==null)return true;
        Integer cell=MemoryBuilders.targetCell(arena.corner(),BLOCKS,place);if(cell==null)return true;
        String block=selectedBlock();if(place&&!BuildGuessRules.canPlace(BLOCKS,cell,block)||!place&&!BLOCKS.containsKey(cell))return true;
        var j=action("block");j.addProperty("cell",cell);j.addProperty("place",place);j.addProperty("block",block);inputCooldown=3;
        if(authority)receiveAction(localId,j);else PartyGamesRelayClient.sendBuildGuessEvent("build_guess_action",j);
        return true;
    }
    private static synchronized boolean submitGuess(String word){
        var p=PLAYERS.get(localId);
        if(phase!=Phase.BUILD||solo||p==null||p.guessed||localId.equals(builder)||guessCooldown>0||BuildGuessRules.normalise(word).isBlank())return false;
        var j=action("guess");j.addProperty("word",word);guessCooldown=20;
        if(authority)receiveAction(localId,j);else PartyGamesRelayClient.sendBuildGuessEvent("build_guess_action",j);return true;
    }
    static synchronized void receiveAction(String actor,JsonObject j){
        if(!authority||!active()||!participant(actor))return;
        try{
            if(!session.equals(j.get("session").getAsString())||j.get("size").getAsInt()!=BuildGuessRules.SIZE)return;
            Member p=PLAYERS.get(actor);if(p==null)return;String kind=j.get("kind").getAsString();
            if(kind.equals("leave")&&!actor.equals(localId)){PLAYERS.remove(actor);if(actor.equals(builder)&&phase==Phase.BUILD)endTurn();else publish();return;}
            if(phase!=Phase.BUILD||round!=j.get("round").getAsInt())return;
            if(kind.equals("block")&&actor.equals(builder)){
                int cell=j.get("cell").getAsInt();if(cell<0||cell>=BuildGuessRules.CELLS)return;
                if(j.get("place").getAsBoolean()){String block=j.get("block").getAsString();if(!BuildGuessRules.canPlace(BLOCKS,cell,block))return;BLOCKS.put(cell,block);}
                else if(BLOCKS.remove(cell)==null)return;
                publish();return;
            }
            if(!kind.equals("guess")||actor.equals(builder)||p.guessed||solo)return;
            long now=System.currentTimeMillis();if(now-GUESS_COOLDOWN.getOrDefault(actor,0L)<800)return;GUESS_COOLDOWN.put(actor,now);
            String word=j.get("word").getAsString();boolean correct=BuildGuessRules.matches(secret,word);sendGuessFeedback(actor,correct);if(!correct)return;
            p.guessed=true;p.score+=BuildGuessRules.guessPoints(ticks);Member b=PLAYERS.get(builder);if(b!=null)b.score+=50;
            if(PLAYERS.values().stream().filter(m->!m.id.equals(builder)&&participant(m.id)).allMatch(m->m.guessed))endTurn();else publish();
        }catch(RuntimeException ignored){}
    }
    private static void sendGuessFeedback(String recipient,boolean correct){
        if(recipient.equals(localId)){guessFeedback=correct?"CORRECT!":"NOT QUITE • TRY AGAIN";feedbackTicks=60;return;}
        var j=new JsonObject();j.addProperty("to",recipient);j.addProperty("session",session);j.addProperty("round",round);j.addProperty("kind","feedback");j.addProperty("correct",correct);
        PartyGamesRelayClient.sendBuildGuessEvent("build_guess_prompt",j);
    }
    private static void publish(){
        if(solo||!authority||!PartyGamesRelayClient.isHost())return;
        var j=new JsonObject();j.addProperty("session",session);j.addProperty("sequence",++sequence);j.addProperty("size",BuildGuessRules.SIZE);j.addProperty("phase",phase.name());j.addProperty("round",round);
        j.addProperty("ticks",ticks);j.addProperty("builder",builder);j.addProperty("reveal",phase==Phase.REVEAL||phase==Phase.FINISHED?reveal:"");
        if(arena!=null)j.add("arena",json(arena));j.addProperty("blocks",BuildGuessRules.encodeBlocks(BLOCKS));
        var list=new JsonArray();for(Member p:PLAYERS.values()){var item=new JsonObject();item.addProperty("id",p.id);item.addProperty("name",p.name);item.addProperty("score",p.score);item.addProperty("turns",p.turns);item.addProperty("guessed",p.guessed);list.add(item);}j.add("players",list);
        PartyGamesRelayClient.sendBuildGuessEvent("build_guess_snapshot",j);
    }
    static synchronized void applySnapshot(JsonObject j){
        if(authority||PartyGamesRelayClient.isHost())return;
        try{
            String sid=j.get("session").getAsString();long seq=j.get("sequence").getAsLong();if(!sid.matches("[A-Za-z0-9-]{1,64}")||seq<0||j.get("size").getAsInt()!=BuildGuessRules.SIZE||sid.equals(lastSession)&&seq<=lastSequence)return;
            if(active()&&!sid.equals(session))return;
            Phase next=Phase.valueOf(j.get("phase").getAsString());
            if(next==Phase.IDLE){if(sid.equals(session))clear();lastSession=sid;lastSequence=seq;return;}
            var mc=Minecraft.getInstance();if(mc.level==null||otherGame())return;
            var nextArena=parseArena(j.getAsJsonObject("arena"));if(active()&&arena!=null&&!arena.equals(nextArena))return;var roster=new LinkedHashMap<String,Member>();
            for(var v:j.getAsJsonArray("players")){if(roster.size()>=12)return;var p=v.getAsJsonObject();String id=p.get("id").getAsString(),name=p.get("name").getAsString();if(id.length()>80||name.length()>64||roster.containsKey(id))return;
                Member m=new Member(id,name);m.score=Math.max(0,Math.min(100000,p.get("score").getAsInt()));m.turns=Math.max(0,Math.min(120,p.get("turns").getAsInt()));m.guessed=p.get("guessed").getAsBoolean();roster.put(id,m);}
            String me=PartyGamesRelayClient.playerId(),nextBuilder=j.get("builder").getAsString();if(!roster.containsKey(me)||(!roster.containsKey(nextBuilder)&&next==Phase.BUILD)){if(active()&&sid.equals(session))clear();return;}
            Map<Integer,String> build=BuildGuessRules.decodeBlocks(j.get("blocks").getAsString());
            int nextRound=j.get("round").getAsInt();if(nextRound<1||nextRound>120)return;
            if(!sid.equals(session)||round!=nextRound){localPrompt="";guessFeedback="";feedbackTicks=0;}else if(!me.equals(nextBuilder))localPrompt="";
            if(!active()||!sid.equals(session)){world=mc.level;returnEligible=false;}if(next==Phase.BUILD)returnEligible=true;session=sid;lastSession=sid;lastSequence=seq;hostId=currentHost();localId=me;solo=false;authority=false;arena=nextArena;phase=next;round=nextRound;builder=nextBuilder;
            ticks=Math.max(0,Math.min(BuildGuessRules.BUILD_TICKS,j.get("ticks").getAsInt()));reveal=next==Phase.REVEAL||next==Phase.FINISHED?j.get("reveal").getAsString():"";if(reveal.length()>80)reveal="";
            PLAYERS.clear();PLAYERS.putAll(roster);BLOCKS.clear();BLOCKS.putAll(build);preview=false;
            if(next==Phase.FINISHED){recordResult();maybeReturn();}
        }catch(RuntimeException ignored){}
    }
    static synchronized void receivePrompt(JsonObject j){
        if(authority||phase!=Phase.BUILD)return;
        try{if(!localId.equals(j.get("to").getAsString())||!session.equals(j.get("session").getAsString())||round!=j.get("round").getAsInt())return;
            if(j.has("kind")&&"feedback".equals(j.get("kind").getAsString())&&!localId.equals(builder)){guessFeedback=j.get("correct").getAsBoolean()?"CORRECT!":"NOT QUITE • TRY AGAIN";feedbackTicks=60;return;}
            if(!localId.equals(builder))return;String p=j.get("word").getAsString();if(BuildGuessRules.PROMPTS.contains(p))localPrompt=p;
        }catch(RuntimeException ignored){}
    }
    static synchronized List<BlockPos> floorPlots(){Arena a=active()?arena:selectedArena();return a!=null&&visible()?List.of(a.corner()):List.of();}
    static synchronized List<MemoryBuilders.RenderBlock> renderBlocks(){
        if(!active()||arena==null||returned()||Minecraft.getInstance().level!=world)return List.of();var result=new ArrayList<MemoryBuilders.RenderBlock>();
        BLOCKS.forEach((k,v)->result.add(new MemoryBuilders.RenderBlock(MemoryBuilders.blockPos(arena.corner(),k),v)));return List.copyOf(result);
    }
    static synchronized void hud(GuiGraphicsExtractor g){
        if(!active())return;var mc=Minecraft.getInstance();if(mc.player==null)return;
        int cx=g.guiWidth()/2,y=g.guiHeight()-28,w=Math.min(260,g.guiWidth()-10);
        Member me=PLAYERS.get(localId),b=PLAYERS.get(builder);boolean amBuilder=localId.equals(builder);
        String name=b==null?"Builder":b.name,title=switch(phase){case BUILD->amBuilder?"BUILD: "+(privateWord().isBlank()?"WAITING FOR PROMPT":privateWord().toUpperCase(Locale.ROOT)):"GUESS "+name.toUpperCase(Locale.ROOT)+"'S BUILD";case REVEAL->"ANSWER: "+reveal.toUpperCase(Locale.ROOT);case FINISHED->winner();default->"";};
        g.fill(cx-w/2,6,cx+w/2,54,0xe81a1930);
        g.centeredText(mc.font,Component.literal(mc.font.plainSubstrByWidth(title,w-8)),cx,10,0xffffcf58);
        g.centeredText(mc.font,Component.literal("TURN "+round+" • "+((ticks+19)/20)+"s"),cx,23,0xffffffff);
        String hint=returned()?"Returned to /warp "+arena.warp():phase!=Phase.BUILD?"Scores shown at left":amBuilder?"Right-click place • Left-click remove":me!=null&&me.guessed?"Correct guess!":feedbackTicks>0?guessFeedback:"Guess privately: /amap buildguess guess <word>";
        g.centeredText(mc.font,Component.literal(mc.font.plainSubstrByWidth(hint,w-8)),cx,36,0xffdddddd);
        int row=61;for(var p:PLAYERS.values()){if(row>g.guiHeight()/2)break;String line=p.name+" • "+p.score+(p.guessed?" ✓":"")+(p.id.equals(builder)?" • BUILDER":"");g.fill(5,row-2,141,row+10,0x991c192b);g.text(mc.font,Component.literal(mc.font.plainSubstrByWidth(line,130)),8,row,0xffffffff);row+=14;}
        if(arena!=null){BlockPos p=arena.corner();String loc="PLOT "+p.getX()+", "+p.getY()+", "+p.getZ()+(arena.warp().isBlank()?"":" • /warp "+arena.warp());g.centeredText(mc.font,Component.literal(loc),cx,Math.max(57,y-14),0xffdddddd);}
        if(phase==Phase.BUILD&&amBuilder){
            for(int slot=0;slot<9;slot++){int x=cx-90+slot*20;g.fill(x,y,x+19,y+25,slot==mc.player.getInventory().getSelectedSlot()?0xffffcf58:0xff34304b);g.fill(x+1,y+1,x+18,y+19,0xff19172b);g.item(MemoryBuilders.stack(BuildGuessRules.PALETTE.get(slot),1),x+1,y+1);g.centeredText(mc.font,Component.literal(""+(slot+1)),x+9,y+18,0xffdddddd);}
        }
    }
}
