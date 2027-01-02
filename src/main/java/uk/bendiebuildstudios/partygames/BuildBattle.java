package uk.bendiebuildstudios.partygames;

import com.google.gson.*;
import com.mojang.brigadier.arguments.IntegerArgumentType;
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
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** All blocks are virtual, all matches share the existing authenticated party.
 * Host owns phase progression, per-plot edits and ballots; clients only request actions.
 */
public final class BuildBattle {
    private BuildBattle(){}
    private enum Phase{IDLE,THEME,BUILD,TRAVEL,REVIEW,RESULT,FINISHED}
    private record Arena(String name,List<BlockPos> plots,BlockPos review,String travelKind,String travelTarget){
        Arena{plots=List.copyOf(plots);}
        boolean ready(){return !plots.isEmpty();}
        BlockPos display(){return review!=null?review:plots.getFirst();}
        String command(){return BuildBattleRules.travelCommand(travelKind,travelTarget);}
    }
    private static final class Member{
        final String id,name;final int plot;final boolean bot;
        boolean left,entered,reportedInside;int outside,reportAge=999;String floor="smooth_quartz",wall=BuildBattleWallCatalog.CLASSIC;final Map<Integer,String> blocks=new LinkedHashMap<>();
        final Map<Integer,String> plan=new LinkedHashMap<>();
        BuildBattleRules.Score score=new BuildBattleRules.Score(0,0);
        Member(String id,String name,int plot,boolean bot){this.id=id;this.name=name;this.plot=plot;this.bot=bot;}
    }
    private static final Path FILE=FabricLoader.getInstance().getConfigDir().resolve("party-build-battle.json");
    private static final Map<String,Arena> MAPS=new LinkedHashMap<>();
    private static final Map<String,Member> PLAYERS=new LinkedHashMap<>();
    private static final Map<String,Integer> BALLOTS=new LinkedHashMap<>(),THEME_VOTES=new LinkedHashMap<>();
    private static final List<Integer> THEMES=new ArrayList<>();
    private static final List<String> FLOORS=List.of("smooth_quartz","oak_planks","spruce_planks","sandstone","white_wool","blue_wool","green_wool","pink_wool","black_wool");
    private static final Set<String> VOTED=new LinkedHashSet<>();
    private static final List<String> REVIEW_ORDER=new ArrayList<>();
    private static final Map<String,Long> ACTION_TIME=new HashMap<>();
    private static boolean loaded,loadError,preview,authority,solo,dirty,travelRequested;
    private static String selected="",session="",lastSession="",host="",local="",theme="",current="",status="",themeOpenedSession="";
    private static long sequence,lastSequence;
    private static int ticks,reviewNumber,themeIndex,inputCooldown,publishCooldown,slot,wallSyncDelay;
    private static final List<String> hotbar=new ArrayList<>(BuildBattleRules.PALETTE.subList(0,9));
    private static Arena arena;
    private static Object world;
    private static Phase phase=Phase.IDLE;

    public static synchronized boolean active(){return phase!=Phase.IDLE;}
    public static synchronized boolean controlsActive(){return active()&&phase!=Phase.FINISHED&&(PLAYERS.get(local)==null||!PLAYERS.get(local).left);}
    static synchronized boolean canEnd(){return !active()||authority;}
    private static boolean otherGame(){return WorldGameExclusivity.active()&&!active()||PartyDrawingGames.active()||PartyHangman.active()||PartyFamilyCards.active()||PartyGamesGameState.active&&!PartyGamesGameState.won;}
    private static String currentHost(){return PartyGamesRelayClient.players().stream().filter(p->p.host()).map(p->p.id()).findFirst().orElse("");}
    private static boolean member(String id){var p=PLAYERS.get(id);return p!=null&&!p.left&&(p.bot||solo&&id.equals(local)||PartyGamesRelayClient.players().stream().anyMatch(v->v.id().equals(id)));}
    private static Set<String> live(){var out=new LinkedHashSet<String>();for(var p:PLAYERS.values())if(member(p.id))out.add(p.id);return out;}
    private static void notice(String s){var p=Minecraft.getInstance().player;if(p!=null)p.sendSystemMessage(Component.literal("§d[Build Battle] §r"+s));}
    private static int feedback(FabricClientCommandSource s,String value,boolean ok){s.sendFeedback(Component.literal((ok?"§a":"§e")+value));return ok?1:0;}
    private static Arena chosen(){load();return MAPS.get(selected);}
    private static List<String> names(){load();return List.copyOf(MAPS.keySet());}
    private static boolean editable(){return !active()&&!otherGame()&&Minecraft.getInstance().player!=null;}
    private static BlockPos atPlayer(boolean center){var p=Minecraft.getInstance().player.blockPosition();return center?new BlockPos(p.getX()-13,p.getY(),p.getZ()-13):p;}
    private static boolean overlap(BlockPos a,BlockPos b){return BuildBattleRules.overlap(a.getX(),a.getY(),a.getZ(),b.getX(),b.getY(),b.getZ());}
    private static boolean validPos(BlockPos p){return Math.abs((long)p.getX())<29999980&&Math.abs((long)p.getZ())<29999980&&Math.abs((long)p.getY())<=2048;}
    private static JsonArray pos(BlockPos p){var a=new JsonArray();a.add(p.getX());a.add(p.getY());a.add(p.getZ());return a;}
    private static BlockPos pos(JsonArray a){if(a==null||a.size()!=3)throw new IllegalArgumentException();var p=new BlockPos(a.get(0).getAsInt(),a.get(1).getAsInt(),a.get(2).getAsInt());if(!validPos(p))throw new IllegalArgumentException();return p;}
    private static JsonObject json(Arena a){
        var j=new JsonObject();j.addProperty("name",a.name());var plots=new JsonArray();a.plots().forEach(p->plots.add(pos(p)));j.add("plots",plots);
        if(a.review()!=null)j.add("review",pos(a.review()));j.addProperty("travelKind",a.travelKind());j.addProperty("travelTarget",a.travelTarget());return j;
    }
    private static Arena parseArena(JsonObject j){
        String name=j.get("name").getAsString();if(!name.matches("[A-Za-z0-9_-]{1,32}"))throw new IllegalArgumentException();
        var plots=new ArrayList<BlockPos>();for(var v:j.getAsJsonArray("plots")){
            var p=pos(v.getAsJsonArray());if(plots.size()>=BuildBattleRules.MAX_PLAYERS||plots.stream().anyMatch(q->overlap(p,q)))throw new IllegalArgumentException();plots.add(p);
        }
        BlockPos review=j.has("review")?pos(j.getAsJsonArray("review")):null;
        if(review!=null&&plots.stream().anyMatch(p->overlap(p,review)))throw new IllegalArgumentException();
        String kind=j.has("travelKind")?j.get("travelKind").getAsString():"",target=j.has("travelTarget")?j.get("travelTarget").getAsString():"";
        if(!(kind.isBlank()&&target.isBlank())&&BuildBattleRules.travelCommand(kind,target).isBlank())throw new IllegalArgumentException();
        return new Arena(name,plots,review,kind,target);
    }
    private static void load(){
        if(loaded)return;loaded=true;
        try{if(Files.exists(FILE)){var j=JsonParser.parseString(Files.readString(FILE)).getAsJsonObject();var read=new LinkedHashMap<String,Arena>();for(var v:j.getAsJsonArray("arenas")){Arena a=parseArena(v.getAsJsonObject());if(read.putIfAbsent(a.name(),a)!=null)throw new IllegalArgumentException();}MAPS.putAll(read);selected=j.has("selected")?j.get("selected").getAsString():"";if(!MAPS.containsKey(selected))selected="";}}catch(Exception e){loadError=true;}
    }
    private static boolean persist(Map<String,Arena> maps,String selection){
        load();if(loadError)return false;Path tmp=null;
        try{var j=new JsonObject();j.addProperty("selected",selection);var list=new JsonArray();maps.values().forEach(a->list.add(json(a)));j.add("arenas",list);Files.createDirectories(FILE.getParent());tmp=Files.createTempFile(FILE.getParent(),"party-build-battle-",".tmp");Files.writeString(tmp,j.toString());
            try{Files.move(tmp,FILE,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}catch(AtomicMoveNotSupportedException e){Files.move(tmp,FILE,StandardCopyOption.REPLACE_EXISTING);}
            MAPS.clear();MAPS.putAll(maps);selected=selection;return true;
        }catch(Exception e){return false;}finally{if(tmp!=null)try{Files.deleteIfExists(tmp);}catch(Exception ignored){}}
    }
    private static boolean save(Arena a){var next=new LinkedHashMap<>(MAPS);next.put(a.name(),a);return persist(next,a.name());}
    static int create(String name,FabricClientCommandSource s){
        load();if(!editable()||!name.matches("[A-Za-z0-9_-]{1,32}")||MAPS.containsKey(name))return feedback(s,"Choose a new valid arena name outside a match.",false);
        if(!save(new Arena(name,List.of(),null,"","")))return feedback(s,"Could not save arena; old settings preserved.",false);
        preview=true;return feedback(s,"Created "+name+". Set the one shared private building plot; optional separate review display.",true);
    }
    private static boolean selectNamed(String name){load();return !active()&&MAPS.containsKey(name)&&persist(new LinkedHashMap<>(MAPS),name);}
    private static int addPlot(FabricClientCommandSource s,boolean center){
        Arena a=chosen();if(!editable()||a==null)return feedback(s,"Select a Build Battle arena first.",false);
        if(!a.plots().isEmpty())return feedback(s,"One shared plot is enough. Remove plot 1 before relocating it.",false);
        BlockPos p=atPlayer(center);if(!validPos(p)||a.plots().stream().anyMatch(q->overlap(p,q))||a.review()!=null&&overlap(p,a.review()))return feedback(s,"A 27×27×50 plot must not overlap another plot or review display.",false);
        var plots=new ArrayList<>(a.plots());plots.add(p);
        if(!save(new Arena(a.name(),plots,a.review(),a.travelKind(),a.travelTarget())))return feedback(s,"Could not save plot.",false);
        preview=true;return feedback(s,"Added plot "+plots.size()+" at "+coords(p)+".",true);
    }
    private static int removePlot(FabricClientCommandSource s,int number){
        Arena a=chosen();if(!editable()||a==null||number<1||number>a.plots().size())return feedback(s,"Choose an existing plot number.",false);
        var plots=new ArrayList<>(a.plots());plots.remove(number-1);
        boolean ok=save(new Arena(a.name(),plots,a.review(),a.travelKind(),a.travelTarget()));return feedback(s,ok?"Removed plot "+number+".":"Could not save.",ok);
    }
    private static int review(FabricClientCommandSource s,boolean center){
        Arena a=chosen();if(!editable()||a==null)return feedback(s,"Select a Build Battle arena first.",false);
        BlockPos p=atPlayer(center);if(!validPos(p)||a.plots().stream().anyMatch(q->overlap(p,q)))return feedback(s,"Choose a separate clear 27×27×50 review area.",false);
        boolean ok=save(new Arena(a.name(),a.plots(),p,a.travelKind(),a.travelTarget()));if(ok)preview=true;
        return feedback(s,ok?"Review display set at "+coords(p)+". All entries appear here one at a time.":"Could not save.",ok);
    }
    private static int configureTravel(FabricClientCommandSource s,String kind,String target){
        Arena a=chosen();String cmd=BuildBattleRules.travelCommand(kind,target);if(!editable()||a==null||cmd.isBlank())return feedback(s,"Select arena; enter a plain warp name or Minecraft username.",false);
        boolean ok=save(new Arena(a.name(),a.plots(),a.review(),kind,target));return feedback(s,ok?"Saved /"+cmd+" for review travel.":"Could not save.",ok);
    }
    private static int clearTravel(FabricClientCommandSource s){
        Arena a=chosen();if(!editable()||a==null)return feedback(s,"Select an arena first.",false);
        boolean ok=save(new Arena(a.name(),a.plots(),a.review(),"",""));return feedback(s,ok?"Review travel is manual.":"Could not save.",ok);
    }
    private static boolean sendTravel(Arena a){
        var mc=Minecraft.getInstance();String command=a==null?"":a.command();if(command.isBlank()||mc.player==null||mc.player.connection==null)return false;
        try{mc.player.connection.sendCommand(command);return true;}catch(RuntimeException e){return false;}
    }
    private static boolean trustedTravel(){
        load();Arena localArena=arena==null?null:MAPS.get(arena.name());
        return localArena!=null&&localArena.ready()&&localArena.display().equals(arena.display())&&!arena.command().isBlank()&&localArena.command().equals(arena.command());
    }
    private static boolean travelNow(){
        if(!active())return sendTravel(chosen());
        if(phase!=Phase.TRAVEL&&phase!=Phase.REVIEW&&phase!=Phase.RESULT||travelRequested)return false;
        if(sendTravel(arena)){travelRequested=true;return true;}return false;
    }
    private static void beginTravelLocal(){
        travelRequested=false;
        if(trustedTravel()&&travelNow()){notice("Travelling to the review area.");return;}
        notice("Go to the review display at "+coords(arena.display())+(arena.command().isBlank()?".":"; /buildbattle travel runs /"+arena.command()+"."));
    }
    private static String coords(BlockPos p){return p==null?"not set":p.getX()+", "+p.getY()+", "+p.getZ();}
    static int guide(FabricClientCommandSource s){
        Minecraft.getInstance().execute(()->Minecraft.getInstance().gui.setScreen(new PartyDeveloperTutorialScreen("buildbattle")));return feedback(s,"Opened the Build Battle setup guide.",true);
    }
    static LiteralArgumentBuilder<FabricClientCommandSource> commands(String rootName){
        return ClientCommands.literal(rootName).executes(c->guide(c.getSource()))
            .then(ClientCommands.literal("guide").executes(c->guide(c.getSource())))
            .then(ClientCommands.literal("create").then(ClientCommands.argument("name",StringArgumentType.word()).executes(c->create(StringArgumentType.getString(c,"name"),c.getSource()))))
            .then(ClientCommands.literal("use").then(ClientCommands.argument("name",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(names(),b)).executes(c->{boolean ok=selectNamed(StringArgumentType.getString(c,"name"));return feedback(c.getSource(),ok?"Arena selected.":"Unknown arena or active game.",ok);})))
            .then(ClientCommands.literal("list").executes(c->{Arena a=chosen();return feedback(c.getSource(),"Arenas: "+String.join(", ",names())+(a==null?"":" • "+a.name()+": "+a.plots().size()+" plots; review "+coords(a.review())+(a.command().isBlank()?" (manual travel)":"; /"+a.command())),true);}))
            .then(ClientCommands.literal("delete").then(ClientCommands.argument("name",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(names(),b)).executes(c->{String n=StringArgumentType.getString(c,"name");if(!editable()||!MAPS.containsKey(n))return feedback(c.getSource(),"Unknown arena or active game.",false);var next=new LinkedHashMap<>(MAPS);next.remove(n);boolean ok=persist(next,n.equals(selected)?"":selected);return feedback(c.getSource(),ok?"Arena removed.":"Could not save.",ok);})))
            .then(ClientCommands.literal("plot").executes(c->addPlot(c.getSource(),false)))
            .then(ClientCommands.literal("addplot").executes(c->addPlot(c.getSource(),false)))
            .then(ClientCommands.literal("plotcenter").executes(c->addPlot(c.getSource(),true)))
            .then(ClientCommands.literal("removeplot").then(ClientCommands.argument("number",IntegerArgumentType.integer(1,BuildBattleRules.MAX_PLAYERS)).executes(c->removePlot(c.getSource(),IntegerArgumentType.getInteger(c,"number")))))
            .then(ClientCommands.literal("review").executes(c->review(c.getSource(),false)))
            .then(ClientCommands.literal("reviewcenter").executes(c->review(c.getSource(),true)))
            .then(ClientCommands.literal("warp").then(ClientCommands.argument("name",StringArgumentType.word()).executes(c->configureTravel(c.getSource(),"warp",StringArgumentType.getString(c,"name")))))
            .then(ClientCommands.literal("visit").then(ClientCommands.argument("player",StringArgumentType.word()).executes(c->configureTravel(c.getSource(),"visit",StringArgumentType.getString(c,"player")))))
            .then(ClientCommands.literal("cleartravel").executes(c->clearTravel(c.getSource())))
            .then(ClientCommands.literal("travel").executes(c->{boolean ok=travelNow();return feedback(c.getSource(),ok?"Travelling to the review room.":"No saved travel, or already travelled.",ok);}))
            .then(ClientCommands.literal("preview").executes(c->{preview=!preview;return feedback(c.getSource(),"Build Battle preview "+(preview?"on":"off"),true);}))
            .then(ClientCommands.literal("start").executes(c->{boolean ok=start(false);return feedback(c.getSource(),ok?"Build Battle started.":status,ok);}))
            .then(ClientCommands.literal("test").executes(c->{boolean ok=start(true);return feedback(c.getSource(),ok?"Build Battle practice started.":status,ok);}))
            .then(ClientCommands.literal("end").executes(c->{if(!canEnd())return PartyGameLeave.hostOnly(c.getSource());stop();return 1;}));
    }
    static LiteralArgumentBuilder<FabricClientCommandSource> gameCommands(String rootName){
        return ClientCommands.literal(rootName).executes(c->{Minecraft.getInstance().execute(BuildBattle::open);return 1;})
            .then(ClientCommands.literal("start").executes(c->{boolean ok=start(false);return feedback(c.getSource(),ok?"Build Battle started.":status,ok);}))
            .then(ClientCommands.literal("test").executes(c->{boolean ok=start(true);return feedback(c.getSource(),ok?"Build Battle practice started.":status,ok);}))
            .then(ClientCommands.literal("theme").then(ClientCommands.argument("option",IntegerArgumentType.integer(1,5)).executes(c->{int i=IntegerArgumentType.getInteger(c,"option")-1;boolean ok=i<THEMES.size()&&themeVote(THEMES.get(i));return feedback(c.getSource(),ok?"Theme vote submitted.":"Choose a currently offered theme once.",ok);})))
            .then(ClientCommands.literal("floor").executes(c->{openFloor();return 1;}))
            .then(ClientCommands.literal("shop").executes(c->openWallShop(c.getSource())))
            .then(ClientCommands.literal("walls").executes(c->openWallShop(c.getSource())))
            .then(ClientCommands.literal("vote").then(ClientCommands.argument("stars",IntegerArgumentType.integer(1,6)).executes(c->{boolean ok=vote(IntegerArgumentType.getInteger(c,"stars"));return feedback(c.getSource(),ok?"Vote submitted.":"Vote once per other entry during review.",ok);})))
            .then(ClientCommands.literal("travel").executes(c->{boolean ok=travelNow();return feedback(c.getSource(),ok?"Travelling to review.":"No saved travel, or already travelled.",ok);}))
            .then(ClientCommands.literal("stop").executes(c->{if(!canEnd())return PartyGameLeave.hostOnly(c.getSource());stop();return 1;}))
            .then(ClientCommands.literal("leave").executes(c->{stop();return 1;}));
    }
    static void open(){if(active()){Minecraft.getInstance().gui.setScreen(new VoteScreen());return;}if(!WorldGameExclusivity.allowOther())return;SharedPartyGame.selectForOpen("buildbattle");Minecraft.getInstance().gui.setScreen(new Menu());}
    private static int openWallShop(FabricClientCommandSource source){
        if(otherGame())return feedback(source,"Finish your current game before opening the wall shop.",false);
        Minecraft.getInstance().execute(()->Minecraft.getInstance().gui.setScreen(new BuildBattleWallShop(null)));return 1;
    }
    static boolean startNamed(String name){return selectNamed(name)&&start(false);}
    private static final class Menu extends Screen{
        int page;
        Menu(){super(Component.literal("Build Battle"));}
        @Override public boolean mouseScrolled(double mx,double my,double sx,double sy){if(sy!=0){int slots=Math.max(1,(height-118)/25),n=MenuWheel.page(page,Math.max(1,(names().size()+slots-1)/slots),sy);if(n!=page){page=n;rebuild();}return true;}return super.mouseScrolled(mx,my,sx,sy);}
        private void rebuild(){clearWidgets();init();}
        @Override protected void init(){
            var list=names();int x=width/2-108,y=52,slots=Math.max(1,(height-118)/25),pages=Math.max(1,(list.size()+slots-1)/slots);page=Math.min(page,pages-1);
            for(int i=page*slots;i<Math.min(list.size(),(page+1)*slots);i++){String name=list.get(i);Arena a=MAPS.get(name);addRenderableWidget(Button.builder(Component.literal((name.equals(selected)?"✓ ":"")+name+" • "+(a.ready()?"READY":"SETUP")),b->{if(selectNamed(name))status=a.ready()?"Ready to play":"Set the shared building plot.";rebuild();}).bounds(x,y,216,22).build());y+=25;}
            if(pages>1){addRenderableWidget(Button.builder(Component.literal("<"),b->{page=Math.max(0,page-1);rebuild();}).bounds(x,height-75,34,19).build());addRenderableWidget(Button.builder(Component.literal(">"),b->{page=Math.min(pages-1,page+1);rebuild();}).bounds(x+182,height-75,34,19).build());}
            addRenderableWidget(Button.builder(Component.literal("PRACTICE"),b->{if(start(true))onClose();}).bounds(x,height-53,104,22).build());
            addRenderableWidget(Button.builder(Component.literal("START PARTY"),b->{if(start(false))onClose();}).bounds(x+112,height-53,104,22).build());
            addRenderableWidget(Button.builder(Component.literal("BACK"),b->Minecraft.getInstance().gui.setScreen(new PartyGamesMenuScreen())).bounds(x,height-27,104,20).build());
            addRenderableWidget(Button.builder(Component.literal("WALL SHOP"),b->Minecraft.getInstance().gui.setScreen(new BuildBattleWallShop(this))).bounds(x+112,height-27,104,20).build());
        }
        @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
            g.fill(0,0,width,height,0xff181326);g.centeredText(font,Component.literal("BUILD BATTLE"),width/2,12,0xffffcf58);
            g.centeredText(font,Component.literal(names().isEmpty()?"Create with /amap buildbattle create <name>":"Build privately in one space • Rate each entry"),width/2,30,0xffffffff);
            if(!status.isBlank())g.centeredText(font,Component.literal(font.plainSubstrByWidth(status,width-10)),width/2,42,0xffffaaaa);
            super.extractRenderState(g,mx,my,delta);
        }
        @Override public boolean isPauseScreen(){return false;}
    }
    private static final class VoteScreen extends Screen{
        String seen="";
        VoteScreen(){super(Component.literal("Build Battle Review"));}
        @Override protected void init(){
            seen=phase.name()+current+VOTED.contains(local);int x=width/2-100,y=height/2;
            if(phase==Phase.THEME&&!VOTED.contains(local)){
                for(int i=0;i<THEMES.size();i++){final int option=THEMES.get(i);addRenderableWidget(Button.builder(Component.literal(MemoryBuildersRules.patternName(option)),b->{if(themeVote(option))onClose();}).bounds(x,y-35+i*18,200,17).build());}
            }else if(phase==Phase.REVIEW&&!current.equals(local)&&!VOTED.contains(local)){
                for(int i=1;i<=6;i++){final int stars=i;addRenderableWidget(Button.builder(Component.literal(BuildBattleRules.RATING_LABELS.get(i-1)),b->{if(vote(stars))onClose();}).bounds(x+((i-1)%3)*67,y-12+((i-1)/3)*22,65,20).build());}
            }
            if((phase==Phase.TRAVEL||phase==Phase.REVIEW)&&arena!=null&&!arena.command().isBlank()&&!travelRequested)
                addRenderableWidget(Button.builder(Component.literal("TRAVEL /"+arena.command()),b->{if(travelNow())onClose();}).bounds(x,y+34,200,22).build());
            addRenderableWidget(Button.builder(Component.literal("BACK TO WORLD"),b->onClose()).bounds(x,y+62,200,20).build());
        }
        @Override public void tick(){if(!active()){onClose();return;}if(!seen.equals(phase.name()+current+VOTED.contains(local))){clearWidgets();init();}}
        @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
            g.fill(0,0,width,height,0x55131220);int x=width/2,y=height/2;
            g.fill(x-110,y-69,x+110,y+85,0xed201c32);
            g.centeredText(font,Component.literal("BUILD BATTLE • "+theme),x,y-60,0xffffcf58);
            String line=phase==Phase.THEME?(VOTED.contains(local)?"Theme vote submitted":"Choose one theme"):phase==Phase.REVIEW?current.equals(local)?"Your own build — no vote":VOTED.contains(local)?"Vote submitted": "Rate "+name(current)+"'s build":phase==Phase.FINISHED?winner():phase.name();
            g.centeredText(font,Component.literal(font.plainSubstrByWidth(line,205)),x,y-46,0xffffffff);
            super.extractRenderState(g,mx,my,delta);
        }
        @Override public boolean isPauseScreen(){return false;}
    }
    private static String name(String id){Member p=PLAYERS.get(id);return p==null?"Player":p.name;}
    static synchronized boolean start(boolean practice){
        var mc=Minecraft.getInstance();Arena a=chosen();
        if(active()||otherGame()||mc.player==null||mc.level==null||a==null||!a.ready()){status="Select an arena with a shared building plot.";return false;}
        if(!practice&&(!PartyGamesRelayClient.hasPartyMembership()||!PartyGamesRelayClient.isHost()||PartyGamesRelayClient.players().size()<2)){status="Host a party with at least two players.";return false;}
        if(!practice&&PartyGamesRelayClient.players().size()>BuildBattleRules.MAX_PLAYERS){status="Build Battle supports up to 12 players.";return false;}
        solo=practice;authority=true;world=mc.level;arena=a;preview=false;session=UUID.randomUUID().toString();sequence=0;host=solo?"local":PartyGamesRelayClient.playerId();local=host;
        PLAYERS.clear();BALLOTS.clear();THEME_VOTES.clear();VOTED.clear();THEMES.clear();REVIEW_ORDER.clear();ACTION_TIME.clear();status="";theme="";current="";reviewNumber=0;slot=0;travelRequested=false;
        int plot=0;
        if(solo){
            PLAYERS.put(local,new Member(local,mc.player.getGameProfile().name(),0,false));
            for(int i=1;i<4;i++){String id="bot-"+i;PLAYERS.put(id,new Member(id,"Builder "+i,0,true));}
        }else{
            for(var p:PartyGamesRelayClient.players()){if(plot++>=BuildBattleRules.MAX_PLAYERS)break;PLAYERS.put(p.id(),new Member(p.id(),SharedPartyGame.memberName(p),0,false));}
        }
        if(!PLAYERS.containsKey(local)){clear();status="Your account is missing from the party.";return false;}
        PLAYERS.get(local).wall=CosmeticProfile.equippedBuildBattleWall();wallSyncDelay=0;
        var options=new ArrayList<Integer>();for(int i=1;i<=MemoryBuildersRules.patternCount();i++)options.add(i);
        Collections.shuffle(options,new Random(session.hashCode()));THEMES.addAll(options.subList(0,Math.min(5,options.size())));
        phase=Phase.THEME;ticks=BuildBattleRules.THEME_TICKS;dirty=true;publish();
        if(!solo)SharedPartyGame.noteGame("buildbattle",a.name());
        notice("Vote for your theme! Open F8 or /buildbattle.");return true;
    }
    private static void beginBuild(){
        themeIndex=BuildBattleRules.themeWinner(THEMES,THEME_VOTES,session.hashCode());theme=MemoryBuildersRules.patternName(themeIndex);
        VOTED.clear();phase=Phase.BUILD;ticks=BuildBattleRules.BUILD_TICKS;
        for(var p:PLAYERS.values())if(p.bot)p.plan.putAll(BuildBattleRules.botBuild(themeIndex,Math.floorMod(p.id.hashCode(),3),session.hashCode()^p.id.hashCode()));
        publish();notice("Theme: "+theme+" • Find your assigned plot and build!");
    }
    private static void beginTravel(){
        REVIEW_ORDER.clear();for(var p:PLAYERS.values())if(member(p.id))REVIEW_ORDER.add(p.id);
        Collections.shuffle(REVIEW_ORDER,new Random(session.hashCode()^0x13579));
        if(REVIEW_ORDER.isEmpty()){finish();return;}
        reviewNumber=0;current="";VOTED.clear();if(arena.review()==null){beginReview();return;}phase=Phase.TRAVEL;ticks=BuildBattleRules.TRAVEL_TICKS;publish();beginTravelLocal();
    }
    private static void beginReview(){
        while(reviewNumber<REVIEW_ORDER.size()&&!member(REVIEW_ORDER.get(reviewNumber)))reviewNumber++;
        if(reviewNumber>=REVIEW_ORDER.size()){finish();return;}
        current=REVIEW_ORDER.get(reviewNumber);BALLOTS.clear();VOTED.clear();phase=Phase.REVIEW;ticks=BuildBattleRules.REVIEW_TICKS;slot=0;
        if(solo){var random=new Random(session.hashCode()^current.hashCode());
            for(var p:PLAYERS.values())if(p.bot&&!p.id.equals(current)&&member(p.id)){
                // Practice-only ratings are clearly unranked and based loosely on build effort.
                int stars=Math.max(1,Math.min(6,1+PLAYERS.get(current).blocks.size()/12+random.nextInt(2)));
                BALLOTS.put(p.id,stars);VOTED.add(p.id);
            }
        }
        publish();notice("Review "+(reviewNumber+1)+"/"+REVIEW_ORDER.size()+": "+name(current)+" • F8 or /buildbattle vote 1–6.");
    }
    private static void closeReview(){
        var p=PLAYERS.get(current);if(p!=null)p.score=BuildBattleRules.score(BALLOTS);
        phase=Phase.RESULT;ticks=BuildBattleRules.RESULT_TICKS;publish();
    }
    private static Map<String,BuildBattleRules.Score> scores(){
        var out=new LinkedHashMap<String,BuildBattleRules.Score>();for(var p:PLAYERS.values())if(!p.left)out.put(p.id,p.score);return out;
    }
    private static String winner(){
        var w=BuildBattleRules.winners(scores());
        if(w.isEmpty())return "MATCH COMPLETE";
        return (w.size()>1?"TIE • ":"WINNER • ")+String.join(", ",w.stream().map(BuildBattle::name).toList());
    }
    private static void finish(){phase=Phase.FINISHED;ticks=BuildBattleRules.FINISH_TICKS;var w=BuildBattleRules.winners(scores());current=w.stream().findFirst().orElse("");publish();notice(winner());RhythmCelebration.start();}
    private static void clear(){phase=Phase.IDLE;arena=null;world=null;PLAYERS.clear();BALLOTS.clear();THEME_VOTES.clear();VOTED.clear();THEMES.clear();REVIEW_ORDER.clear();ACTION_TIME.clear();authority=false;solo=false;preview=false;travelRequested=false;dirty=false;reportCounter=0;inputCooldown=publishCooldown=wallSyncDelay=0;}
    public static synchronized void stop(){
        if(!active())return;
        if(authority){phase=Phase.IDLE;publish();}
        else PartyGamesRelayClient.sendBuildBattleEvent("build_battle_action",action("leave"));
        lastSession=session;lastSequence=Long.MAX_VALUE;clear();
    }
    private static int reportCounter;
    private static boolean inside(BlockPos a,double x,double y,double z){
        return x>=a.getX()-.25&&x<=a.getX()+BuildBattleRules.SIZE+.25&&z>=a.getZ()-.25&&z<=a.getZ()+BuildBattleRules.SIZE+.25&&y>=a.getY()-.60&&y<=a.getY()+BuildBattleRules.HEIGHT+.25;
    }
    private static boolean ownInside(Member me){
        var p=Minecraft.getInstance().player;if(p==null||me==null||arena==null)return false;
        return inside(arena.plots().get(me.plot),p.getX(),p.getY(),p.getZ());
    }
    /** Clip only local SELF movement during BUILD; vanilla still performs actual movement,
     * and no abilities, on-ground flags, world blocks or network packets are changed. */
    public static synchronized net.minecraft.world.phys.Vec3 clipMovement(net.minecraft.client.player.LocalPlayer player,net.minecraft.world.phys.Vec3 movement){
        var mc=Minecraft.getInstance();
        if(phase!=Phase.BUILD||arena==null||player!=mc.player||mc.level!=world||player.isPassenger()||player.isSpectator())return movement;
        var me=PLAYERS.get(local);if(me==null||me.left)return movement;
        var b=player.getBoundingBox();var origin=arena.plots().get(me.plot);
        var bounds=new BuildBattleCollisionRules.Box(b.minX-origin.getX(),b.minY-origin.getY(),b.minZ-origin.getZ(),b.maxX-origin.getX(),b.maxY-origin.getY(),b.maxZ-origin.getZ());
        var desired=new BuildBattleCollisionRules.Motion(movement.x,movement.y,movement.z);
        if(!desired.finite()||Math.max(Math.abs(movement.x),Math.max(Math.abs(movement.y),Math.abs(movement.z)))>8)return movement;
        var abilities=player.getAbilities();
        var clipped=BuildBattleCollisionRules.clipPlot(bounds,desired,me.blocks.keySet(),BuildBattleRules.SIZE,BuildBattleRules.HEIGHT,abilities.mayfly&&abilities.flying);
        if(clipped.x()==movement.x&&clipped.y()==movement.y&&clipped.z()==movement.z)return movement;
        return new net.minecraft.world.phys.Vec3(clipped.x(),clipped.y(),clipped.z());
    }
    static synchronized void refreshWallStyle(){wallSyncDelay=0;syncLocalWall();}
    private static void syncLocalWall(){
        if(wallSyncDelay>0||!(phase==Phase.THEME||phase==Phase.BUILD))return;
        var me=PLAYERS.get(local);if(me==null||me.left)return;
        String id=CosmeticProfile.equippedBuildBattleWall();if(id.equals(me.wall))return;
        wallSyncDelay=20;var j=action("wall");j.addProperty("wall",id);sendAction(j);
    }
    private static void reportPosition(){
        var p=PLAYERS.get(local);var mc=Minecraft.getInstance();if(p==null||p.left||mc.player==null||++reportCounter%5!=0)return;
        BlockPos origin=arena.plots().get(p.plot);var j=action("position");j.addProperty("x",Math.max(-100,Math.min(100,mc.player.getX()-origin.getX())));j.addProperty("y",Math.max(-100,Math.min(100,mc.player.getY()-origin.getY())));j.addProperty("z",Math.max(-100,Math.min(100,mc.player.getZ()-origin.getZ())));
        PartyGamesRelayClient.sendBuildBattleEvent("build_battle_action",j);
    }
    private static void boundaries(){
        var mc=Minecraft.getInstance();if(mc.level==null)return;
        for(var p:PLAYERS.values())if(!p.bot&&!p.left){
            BlockPos origin=arena.plots().get(p.plot);Boolean in=null;
            if(p.id.equals(local)&&mc.player!=null)in=ownInside(p);
            else{
                String uuid=PartyGamesRelayClient.players().stream().filter(v->v.id().equals(p.id)).map(v->v.uuid()).findFirst().orElse("");var entity=mc.level.players().stream().filter(v->v.getUUID().toString().equals(uuid)).findFirst().orElse(null);
                if(entity!=null)in=inside(origin,entity.getX(),entity.getY(),entity.getZ());
                else if(p.reportAge<=40)in=p.reportedInside;
                if(p.reportAge<999)p.reportAge++;
            }
            if(in==null)continue; // no stale-position elimination.
            if(in){if(!p.entered||p.outside>0)dirty=true;p.entered=true;p.outside=0;}
            else if(p.entered){p.outside++;dirty=true;if(p.outside>=60){p.left=true;if(p.id.equals(local))notice("You left your plot for three seconds and were eliminated.");}}
        }
    }
    public static synchronized void tick(){
        if(inputCooldown>0)inputCooldown--;if(publishCooldown>0)publishCooldown--;if(wallSyncDelay>0)wallSyncDelay--;if(!active())return;
        var mc=Minecraft.getInstance();
        if(!solo&&(!PartyGamesRelayClient.hasPartyMembership()||!host.equals(currentHost()))){lastSession=session;lastSequence=Long.MAX_VALUE;clear();return;}
        if(mc.level==null)return;
        if(phase==Phase.THEME&&!session.equals(themeOpenedSession)&&mc.gui.screen()==null){themeOpenedSession=session;mc.gui.setScreen(new VoteScreen());}
        if(mc.level!=world){
            if(phase==Phase.TRAVEL||phase==Phase.REVIEW||phase==Phase.RESULT||phase==Phase.FINISHED)world=mc.level;
            else{stop();return;}
        }
        syncLocalWall();
        if(ticks>0)ticks--;
        if(!authority){if(phase==Phase.BUILD)reportPosition();return;}
        for(var p:PLAYERS.values())if(!p.bot&&!p.left&&!member(p.id)){p.left=true;dirty=true;}
        if(phase==Phase.THEME&&solo&&ticks==BuildBattleRules.THEME_TICKS-40){
            var rng=new Random(session.hashCode());for(var p:PLAYERS.values())if(p.bot){THEME_VOTES.put(p.id,THEMES.get(rng.nextInt(THEMES.size())));VOTED.add(p.id);}dirty=true;
        }
        if(phase==Phase.BUILD){
            boundaries();
            if(solo&&ticks%10==0)for(var p:PLAYERS.values())if(p.bot&&!p.left&&p.blocks.size()<p.plan.size()){
                p.plan.entrySet().stream().filter(e->!p.blocks.containsKey(e.getKey())).findFirst().ifPresent(e->p.blocks.put(e.getKey(),e.getValue()));dirty=true;
            }
            if(live().isEmpty()){finish();return;}
        }
        if(phase==Phase.FINISHED&&ticks%100==0){var w=new ArrayList<>(BuildBattleRules.winners(scores()));if(w.size()>1){current=w.get(Math.floorMod((BuildBattleRules.FINISH_TICKS-ticks)/100,w.size()));publish();}}
        if(phase==Phase.REVIEW){
            if(!member(current)){reviewNumber++;beginReview();return;}
            if(live().stream().filter(id->!id.equals(current)).allMatch(VOTED::contains)&&ticks<BuildBattleRules.REVIEW_TICKS-20){closeReview();return;}
        }
        if(ticks%20==0||dirty&&publishCooldown==0)publish();
        if(ticks>0)return;
        switch(phase){
            case THEME->beginBuild();
            case BUILD->beginTravel();
            case TRAVEL->beginReview();
            case REVIEW->closeReview();
            case RESULT->{reviewNumber++;beginReview();}
            case FINISHED->stop();
            default->{}
        }
    }
    private static JsonObject action(String kind){var j=new JsonObject();j.addProperty("kind",kind);j.addProperty("session",session);j.addProperty("subject",current);return j;}
    private static void sendAction(JsonObject j){if(authority)receiveAction(local,j);else PartyGamesRelayClient.sendBuildBattleEvent("build_battle_action",j);}
    private static boolean vote(int stars){
        if(phase!=Phase.REVIEW||!BuildBattleRules.validVote(local,current,stars,localLive(),ballotView()))return false;
        var j=action("vote");j.addProperty("stars",stars);sendAction(j);return true;
    }
    private static Set<String> localLive(){var ids=new LinkedHashSet<String>();for(var p:PLAYERS.values())if(!p.left)ids.add(p.id);return ids;}
    private static Map<String,Integer> ballotView(){var map=new HashMap<String,Integer>();for(String id:VOTED)map.put(id,1);return map;}
    private static boolean themeVote(int option){
        var p=PLAYERS.get(local);if(phase!=Phase.THEME||p==null||p.left||VOTED.contains(local)||!THEMES.contains(option))return false;
        var j=action("theme");j.addProperty("option",option);sendAction(j);return true;
    }
    private static String selectedBlock(){return hotbar.get(slot);}
    public static boolean hidePlayer(net.minecraft.world.entity.player.Player player){if(player==null||phase!=Phase.BUILD||solo||Minecraft.getInstance().player==player)return false;return PLAYERS.values().stream().anyMatch(p->!p.bot&&!p.left&&!p.id.equals(local)&&PartyGamesRelayClient.players().stream().anyMatch(v->v.id().equals(p.id)&&v.uuid().equals(player.getUUID().toString())));}
    public static void selectSlot(int i){if(i>=0&&i<(phase==Phase.REVIEW?6:9))slot=i;}
    public static void scrollSlot(double delta){if(delta!=0)slot=Math.floorMod(slot+(delta>0?-1:1),phase==Phase.REVIEW?6:9);}
    public static boolean inventory(){if(!controlsActive()||phase!=Phase.BUILD)return false;Minecraft.getInstance().gui.setScreen(new InventoryScreen());return true;}
    public static boolean interceptKey(int key,int action){
        if(!controlsActive()||Minecraft.getInstance().gui.screen()!=null)return false;
        if(key>='1'&&key<='9'){if(action==1)selectSlot(key-'1');return true;}
        if(key=='E'){if(action==1)inventory();return true;}
        if(key=='Q'||key=='F')return true; // never drop or swap actual items in virtual inventory.
        return false;
    }
    public static boolean interceptScroll(double delta){
        if(!controlsActive()||Minecraft.getInstance().gui.screen()!=null)return false;scrollSlot(delta);return true;
    }
    public static void suppressBindings(Minecraft mc){
        if(!controlsActive()||mc.gui.screen()!=null)return;
        for(int n=0;n<mc.options.keyHotbarSlots.length&&n<9;n++){
            var key=mc.options.keyHotbarSlots[n];while(key.consumeClick())selectSlot(n);key.setDown(false);
        }
        if(mc.options.keyInventory.consumeClick())inventory();
        mc.options.keyInventory.setDown(false);
        mc.options.keyDrop.setDown(false);while(mc.options.keyDrop.consumeClick()){}
        mc.options.keySwapOffhand.setDown(false);while(mc.options.keySwapOffhand.consumeClick()){}
    }
    static ItemStack stack(String id,int count){if(!BuildBattleRules.PALETTE.contains(id)||count<=0)return ItemStack.EMPTY;var item=net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.fromNamespaceAndPath("minecraft",id));return item==null?ItemStack.EMPTY:new ItemStack(item,Math.min(64,count));}
    public static synchronized ItemStack heldStack(){
        if(!controlsActive())return null;var p=PLAYERS.get(local);
        if(phase==Phase.REVIEW&&p!=null&&!p.left&&!current.equals(local)&&!VOTED.contains(local))return stack(BuildBattleRules.RATINGS.get(Math.min(5,slot)),1);
        return phase==Phase.BUILD&&p!=null&&!p.left?stack(selectedBlock(),64):ItemStack.EMPTY;
    }
    private static BlockPos blockPos(BlockPos anchor,int n){int size=BuildBattleRules.SIZE;return new BlockPos(anchor.getX()+n%size,anchor.getY()+n/(size*size),anchor.getZ()+(n/size)%size);}
    private static Integer index(BlockPos origin,BlockPos p){
        int x=p.getX()-origin.getX(),y=p.getY()-origin.getY(),z=p.getZ()-origin.getZ();
        return BuildBattleRules.inside(x,y,z)?BuildBattleRules.cell(x,y,z):null;
    }
    private static BlockPos point(net.minecraft.world.phys.Vec3 p){return new BlockPos((int)Math.floor(p.x),(int)Math.floor(p.y),(int)Math.floor(p.z));}
    private static Integer targetCell(BlockPos origin,Map<Integer,String> blocks,boolean place){
        var mc=Minecraft.getInstance();if(mc.player==null)return null;
        var eye=mc.player.getEyePosition(1f);var ray=mc.player.getLookAngle();double max=6;
        if(mc.hitResult!=null&&mc.hitResult.getType()!=net.minecraft.world.phys.HitResult.Type.MISS)max=Math.min(max,eye.distanceTo(mc.hitResult.getLocation())+.12);
        Integer prev=null,hit=null;
        for(double d=.05;d<=max;d+=.05){Integer n=index(origin,point(eye.add(ray.scale(d))));if(n==null){prev=null;continue;}if(blocks.containsKey(n)){hit=n;break;}prev=n;}
        Integer cell=place?(hit!=null?prev:null):hit;
        if(place&&hit==null&&mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult bh&&bh.getType()==net.minecraft.world.phys.HitResult.Type.BLOCK)cell=index(origin,bh.getBlockPos().relative(bh.getDirection()));
        if(place&&hit==null&&cell==null&&ray.y<-.0001){double d=(origin.getY()-eye.y)/ray.y;if(d>=0&&d<=max){var q=eye.add(ray.scale(d));cell=index(origin,new BlockPos((int)Math.floor(q.x),origin.getY(),(int)Math.floor(q.z)));}}
        return cell;
    }
    private static BlockPos npc(BlockPos a){return new BlockPos(a.getX()+1,a.getY(),a.getZ()+1);}
    private static boolean npcHit(BlockPos origin){
        var mc=Minecraft.getInstance();if(mc.player==null)return false;var p=npc(origin);
        var eye=mc.player.getEyePosition(1f);var ray=mc.player.getLookAngle();
        double max=5;if(mc.hitResult!=null&&mc.hitResult.getType()!=net.minecraft.world.phys.HitResult.Type.MISS)max=Math.min(max,eye.distanceTo(mc.hitResult.getLocation())+.12);
        for(double d=.1;d<=max;d+=.1){var q=eye.add(ray.scale(d));if(q.x>=p.getX()&&q.x<=p.getX()+1&&q.z>=p.getZ()&&q.z<=p.getZ()+1&&q.y>=p.getY()&&q.y<=p.getY()+2)return true;}return false;
    }
    private static void openFloor(){if(phase==Phase.BUILD&&PLAYERS.get(local)!=null&&!PLAYERS.get(local).left&&ownInside(PLAYERS.get(local)))Minecraft.getInstance().gui.setScreen(new FloorScreen());}
    private static final class InventoryScreen extends Screen{
        private net.minecraft.client.gui.components.EditBox search;private String text="";private int page,selectedSlot=slot;
        InventoryScreen(){super(Component.literal("Virtual Build Inventory"));}
        @Override public boolean mouseScrolled(double mx,double my,double sx,double sy){if(sy!=0){int cols=Math.max(1,Math.min(width-18,324)/34),rows=Math.max(1,Math.min(5,(height-115)/30)),per=cols*rows,n=MenuWheel.page(page,Math.max(1,(matches().size()+per-1)/per),sy);if(n!=page){page=n;rebuild();}return true;}return super.mouseScrolled(mx,my,sx,sy);}
        private List<String> matches(){String q=text.toLowerCase(Locale.ROOT).trim().replace(' ','_');return BuildBattleRules.PALETTE.stream().filter(id->id.contains(q)).toList();}
        @Override protected void init(){
            int usable=Math.min(width-18,324),x=(width-usable)/2,y=34,cols=Math.max(1,usable/34),rows=Math.max(1,Math.min(5,(height-115)/30)),per=cols*rows;
            search=new net.minecraft.client.gui.components.EditBox(font,x,y,usable,20,Component.literal("Search blocks"));search.setMaxLength(40);search.setValue(text);search.setResponder(v->{text=v;page=0;rebuild();});addRenderableWidget(search);
            var matches=matches();int pages=Math.max(1,(matches.size()+per-1)/per);page=Math.min(page,pages-1);
            for(int i=0;i<per&&page*per+i<matches.size();i++){final String id=matches.get(page*per+i);addRenderableWidget(Button.builder(Component.literal(""),b->{hotbar.set(selectedSlot,id);slot=selectedSlot;rebuild();}).bounds(x+(i%cols)*34,y+24+(i/cols)*30,32,28).build());}
            int bottom=height-55;addRenderableWidget(Button.builder(Component.literal("<"),b->{page=Math.max(0,page-1);rebuild();}).bounds(x,bottom,34,18).build());addRenderableWidget(Button.builder(Component.literal(">"),b->{page=Math.min(pages-1,page+1);rebuild();}).bounds(x+usable-34,bottom,34,18).build());
            for(int i=0;i<9;i++){final int n=i;int sx=width/2-90+i*20;addRenderableWidget(Button.builder(Component.literal(String.valueOf(i+1)),b->{selectedSlot=n;slot=n;rebuild();}).bounds(sx,height-32,20,20).build());}
        }
        private void rebuild(){clearWidgets();init();setFocused(search);}
        @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
            g.fill(0,0,width,height,0xec171527);g.centeredText(font,Component.literal("VIRTUAL BUILD INVENTORY • SELECT SLOT "+(selectedSlot+1)),width/2,13,0xffffcf58);
            super.extractRenderState(g,mx,my,delta);int usable=Math.min(width-18,324),x=(width-usable)/2,y=34,cols=Math.max(1,usable/34),rows=Math.max(1,Math.min(5,(height-115)/30)),per=cols*rows;
            var matches=matches();String hover="";
            for(int i=0;i<per&&page*per+i<matches.size();i++){String id=matches.get(page*per+i);int bx=x+i%cols*34,by=y+24+i/cols*30;g.item(stack(id,1),bx+8,by+5);if(mx>=bx&&mx<bx+32&&my>=by&&my<by+28)hover=id.replace('_',' ');}
            g.centeredText(font,Component.literal(hover.isBlank()?"Click any block to equip the selected fake slot.":hover),width/2,height-52,0xffffffff);
            for(int i=0;i<9;i++){int sx=width/2-90+i*20;if(i==selectedSlot)g.fill(sx,height-33,sx+20,height-31,0xffffcf58);g.item(stack(hotbar.get(i),1),sx+2,height-30);}
        }
        @Override public boolean isPauseScreen(){return false;}
    }
    private static final class FloorScreen extends Screen{
        FloorScreen(){super(Component.literal("Plot Floor"));}
        @Override protected void init(){int x=width/2-113,y=height/2-39;
            for(int i=0;i<FLOORS.size();i++){String material=FLOORS.get(i);addRenderableWidget(Button.builder(Component.literal(material.replace('_',' ')),b->{if(phase==Phase.BUILD){var j=action("floor");j.addProperty("floor",material);sendAction(j);}onClose();}).bounds(x+(i%3)*76,y+(i/3)*25,74,22).build());}
            addRenderableWidget(Button.builder(Component.literal("DONE"),b->onClose()).bounds(x,height/2+39,110,20).build());
            addRenderableWidget(Button.builder(Component.literal("WALL SHOP"),b->Minecraft.getInstance().gui.setScreen(new BuildBattleWallShop(this))).bounds(x+116,height/2+39,110,20).build());
        }
        @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){g.fill(0,0,width,height,0xb0191628);g.centeredText(font,Component.literal("CHOOSE YOUR PLOT FLOOR"),width/2,height/2-58,0xffffcf58);super.extractRenderState(g,mx,my,delta);}
        @Override public boolean isPauseScreen(){return false;}
    }
    public static synchronized boolean input(boolean place){
        if(!controlsActive())return false;
        if(phase==Phase.REVIEW){if(place)vote(Math.min(5,slot)+1);return true;}
        var me=PLAYERS.get(local);if(phase!=Phase.BUILD||me==null||me.left||!ownInside(me)||inputCooldown>0)return true;
        BlockPos origin=arena.plots().get(me.plot);if(place&&npcHit(origin)){openFloor();inputCooldown=5;return true;}
        Integer cell=targetCell(origin,me.blocks,place);if(cell==null)return true;
        String block=selectedBlock();if(place&&!BuildBattleRules.canPlace(me.blocks,cell,block)||!place&&!me.blocks.containsKey(cell))return true;
        var j=action("block");j.addProperty("cell",cell);j.addProperty("place",place);j.addProperty("block",block);inputCooldown=3;sendAction(j);
        if(!place){var p=Minecraft.getInstance().player;if(p!=null)p.swing(net.minecraft.world.InteractionHand.MAIN_HAND,false);}return true;
    }
    static synchronized void receiveAction(String actor,JsonObject j){
        if(!authority||!active()||!member(actor))return;
        try{
            if(!session.equals(j.get("session").getAsString()))return;
            Member p=PLAYERS.get(actor);if(p==null||p.bot||p.left)return;
            String kind=j.get("kind").getAsString();
            if("leave".equals(kind)){if(!actor.equals(local)){p.left=true;dirty=true;publish();}return;}
            if("theme".equals(kind)&&phase==Phase.THEME){int option=j.get("option").getAsInt();if(!THEMES.contains(option)||THEME_VOTES.containsKey(actor))return;THEME_VOTES.put(actor,option);VOTED.add(actor);dirty=true;publish();return;}
            if("vote".equals(kind)&&phase==Phase.REVIEW&&current.equals(j.get("subject").getAsString())){
                int stars=j.get("stars").getAsInt();if(!BuildBattleRules.validVote(actor,current,stars,live(),BALLOTS))return;BALLOTS.put(actor,stars);VOTED.add(actor);dirty=true;publish();return;
            }
            if("wall".equals(kind)&&(phase==Phase.THEME||phase==Phase.BUILD)){
                String id=j.get("wall").getAsString();if(BuildBattleWallCatalog.find(id)!=null&&!id.equals(p.wall)){p.wall=id;dirty=true;}return;
            }
            if(phase!=Phase.BUILD)return;
            if("position".equals(kind)){
                if(actor.equals(local))return;double x=j.get("x").getAsDouble(),y=j.get("y").getAsDouble(),z=j.get("z").getAsDouble();
                if(!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(z)||Math.abs(x)>100||Math.abs(y)>100||Math.abs(z)>100)return;
                p.reportAge=0;p.reportedInside=x>=-.25&&x<=BuildBattleRules.SIZE+.25&&z>=-.25&&z<=BuildBattleRules.SIZE+.25&&y>=-.60&&y<=BuildBattleRules.HEIGHT+.25;return;
            }
            if("floor".equals(kind)&&p.entered&&p.outside==0){String floor=j.get("floor").getAsString();if(FLOORS.contains(floor)){p.floor=floor;dirty=true;}return;}
            if(!"block".equals(kind)||!p.entered||p.outside>0||actor.equals(local)&&!ownInside(p))return;
            long now=System.currentTimeMillis();if(now-ACTION_TIME.getOrDefault(actor,0L)<60)return;ACTION_TIME.put(actor,now);
            int cell=j.get("cell").getAsInt();if(cell<0||cell>=BuildBattleRules.CELLS)return;
            if(j.get("place").getAsBoolean()){String block=j.get("block").getAsString();if(!BuildBattleRules.canPlace(p.blocks,cell,block))return;p.blocks.put(cell,block);}else if(p.blocks.remove(cell)==null)return;
            dirty=true;
        }catch(RuntimeException ignored){}
    }
    private static void publish(){
        dirty=false;publishCooldown=5;
        if(solo||!authority||!PartyGamesRelayClient.isHost())return;
        long seq=++sequence;
        // Target each client, including only its private board until judging starts.
        for(var recipient:PartyGamesRelayClient.players()){
            if(recipient.id().equals(local)||!PLAYERS.containsKey(recipient.id()))continue;
            var j=new JsonObject();j.addProperty("to",recipient.id());j.addProperty("session",session);j.addProperty("sequence",seq);j.addProperty("phase",phase.name());j.addProperty("theme",theme);j.addProperty("ticks",ticks);j.addProperty("current",current);j.addProperty("reviewNumber",reviewNumber);j.addProperty("reviewTotal",REVIEW_ORDER.size());
            if(arena!=null)j.add("arena",json(arena));var offered=new JsonArray();THEMES.forEach(offered::add);j.add("themes",offered);j.addProperty("voted",VOTED.contains(recipient.id()));
            var list=new JsonArray();for(var p:PLAYERS.values()){
                var item=new JsonObject();item.addProperty("id",p.id);item.addProperty("name",p.name);item.addProperty("plot",p.plot);item.addProperty("bot",p.bot);item.addProperty("left",p.left);item.addProperty("entered",p.entered);item.addProperty("outside",p.outside);item.addProperty("floor",p.floor);item.addProperty("wall",p.wall);
                item.addProperty("sum",p.score.sum());item.addProperty("count",p.score.count());
                boolean show=(phase==Phase.BUILD&&p.id.equals(recipient.id()))||((phase==Phase.REVIEW||phase==Phase.RESULT||phase==Phase.FINISHED)&&p.id.equals(current));
                item.addProperty("blocks",show?BuildBattleRules.pack(p.blocks):"");list.add(item);
            }j.add("players",list);PartyGamesRelayClient.sendBuildBattleEvent("build_battle_snapshot",j);
        }
    }
    private static int reviewTotal;
    static synchronized void applySnapshot(JsonObject j){
        if(authority||PartyGamesRelayClient.isHost())return;
        try{
            String me=PartyGamesRelayClient.playerId();if(!me.equals(j.get("to").getAsString()))return;
            String sid=j.get("session").getAsString();UUID.fromString(sid);long seq=j.get("sequence").getAsLong();if(seq<1||sid.equals(lastSession)&&seq<=lastSequence||active()&&!sid.equals(session))return;
            Phase next=Phase.valueOf(j.get("phase").getAsString());
            if(next==Phase.IDLE){if(sid.equals(session))clear();lastSession=sid;lastSequence=seq;return;}
            var mc=Minecraft.getInstance();if(otherGame()||mc.level==null&&!active())return;
            Arena a=parseArena(j.getAsJsonObject("arena"));if(!a.ready()||active()&&arena!=null&&!arena.equals(a))return;
            var roster=new LinkedHashMap<String,Member>();var plots=new HashSet<Integer>();
            for(var v:j.getAsJsonArray("players")){
                var p=v.getAsJsonObject();String id=p.get("id").getAsString(),n=p.get("name").getAsString();int plot=p.get("plot").getAsInt();
                if(id.isBlank()||id.length()>80||n.length()>64||plot<0||plot>=a.plots().size()||roster.containsKey(id)||roster.size()>=BuildBattleRules.MAX_PLAYERS)return;
                Member m=new Member(id,n,plot,p.get("bot").getAsBoolean());m.left=p.get("left").getAsBoolean();m.entered=p.get("entered").getAsBoolean();m.outside=Math.max(0,Math.min(60,p.get("outside").getAsInt()));
                m.floor=p.get("floor").getAsString();if(!FLOORS.contains(m.floor))return;
                if(p.has("wall"))m.wall=BuildBattleWallCatalog.resolved(p.get("wall").getAsString()).id();
                m.score=new BuildBattleRules.Score(p.get("sum").getAsInt(),p.get("count").getAsInt());m.blocks.putAll(BuildBattleRules.unpack(p.get("blocks").getAsString()));roster.put(id,m);
            }
            if(!roster.containsKey(me))return;
            var offered=new ArrayList<Integer>();for(var v:j.getAsJsonArray("themes")){int i=v.getAsInt();if(i<1||i>MemoryBuildersRules.patternCount()||offered.contains(i)||offered.size()>=5)return;offered.add(i);}
            String subject=j.get("current").getAsString(),nextTheme=j.get("theme").getAsString();if(nextTheme.length()>64||!subject.isEmpty()&&!roster.containsKey(subject))return;
            boolean newMatch=!active(),finale=next==Phase.FINISHED&&(newMatch||phase!=Phase.FINISHED),travel=next==Phase.TRAVEL&&(newMatch||phase!=Phase.TRAVEL),eliminated=roster.get(me).left&&(!active()||PLAYERS.get(me)==null||!PLAYERS.get(me).left);
            if(newMatch){world=mc.level;travelRequested=false;wallSyncDelay=0;}if(mc.level!=null&&next.ordinal()>=Phase.TRAVEL.ordinal())world=mc.level;
            arena=a;session=sid;lastSession=sid;lastSequence=seq;local=me;host=currentHost();authority=false;solo=false;if(next==Phase.REVIEW&&(phase!=Phase.REVIEW||!subject.equals(current)))slot=0;phase=next;theme=nextTheme;current=subject;
            ticks=Math.max(0,Math.min(BuildBattleRules.BUILD_TICKS,j.get("ticks").getAsInt()));reviewNumber=Math.max(0,Math.min(12,j.get("reviewNumber").getAsInt()));reviewTotal=Math.max(0,Math.min(12,j.get("reviewTotal").getAsInt()));
            PLAYERS.clear();PLAYERS.putAll(roster);THEMES.clear();THEMES.addAll(offered);VOTED.clear();if(j.get("voted").getAsBoolean())VOTED.add(me);preview=false;
            if(newMatch&&next==Phase.THEME)notice("Vote for your theme! Open F8 or /buildbattle.");
            if(travel&&!roster.get(me).left)beginTravelLocal();
            if(eliminated)notice("You left your plot for three seconds and were eliminated.");
            if(finale){notice(winner());RhythmCelebration.start();}
        }catch(RuntimeException ignored){}
    }
    private static int totalReviews(){return authority?REVIEW_ORDER.size():reviewTotal;}
    private static BlockPos visiblePlot(){
        if(!active())return null;
        if(phase==Phase.THEME||phase==Phase.BUILD){var p=PLAYERS.get(local);return p!=null&&!p.left?arena.plots().get(p.plot):null;}
        return arena.display();
    }
    static synchronized boolean visible(){return !floorPlots().isEmpty();}
    static synchronized List<BlockPos> floorPlots(){
        if(active()){var p=visiblePlot();return p==null?List.of():List.of(p);}
        Arena a=preview?chosen():null;if(a==null)return List.of();
        var list=new ArrayList<>(a.plots());if(a.review()!=null)list.add(a.review());return list;
    }
    static synchronized List<MemoryBuilders.RenderBlock> renderBlocks(){
        if(!active()||arena==null||Minecraft.getInstance().level!=world)return List.of();
        var p=PLAYERS.get(phase==Phase.BUILD?local:current);var origin=visiblePlot();
        if(p==null||origin==null||phase==Phase.THEME||phase==Phase.TRAVEL)return List.of();
        var out=new ArrayList<MemoryBuilders.RenderBlock>();p.blocks.forEach((n,v)->out.add(new MemoryBuilders.RenderBlock(blockPos(origin,n),v)));return out;
    }
    static record DecorBox(BlockPos corner,int dx,int dy,int dz,String material){}
    static record FloorNpc(BlockPos foot){}
    private static void box(List<DecorBox> list,BlockPos origin,int x,int y,int z,int dx,int dy,int dz,String material){
        list.add(new DecorBox(new BlockPos(origin.getX()+x,origin.getY()+y,origin.getZ()+z),dx,dy,dz,material));
    }
    static synchronized List<DecorBox> decorations(){
        if(active()&&Minecraft.getInstance().level!=world)return List.of();
        var list=new ArrayList<DecorBox>();
        for(BlockPos p:floorPlots()){
            var owner=PLAYERS.get(phase==Phase.BUILD||phase==Phase.THEME?local:current);
            box(list,p,0,-1,0,27,1,27,owner==null?"smooth_quartz":owner.floor);
            // Material-only style: every wall retains the same opaque geometry and 27×27×50 collision.
            var style=BuildBattleWallCatalog.resolved(!active()||phase==Phase.BUILD||phase==Phase.THEME?CosmeticProfile.equippedBuildBattleWall():owner==null?BuildBattleWallCatalog.CLASSIC:owner.wall);
            for(int wall:new int[]{-1,27}){
                box(list,p,wall,0,-1,1,8,29,style.base());box(list,p,-1,0,wall,29,8,1,style.base());
                box(list,p,wall,8,-1,1,42,29,style.upper());box(list,p,-1,8,wall,29,42,1,style.upper());
                for(int n=0;n<27;n+=6){box(list,p,wall,0,n,1,50,1,style.post());box(list,p,n,0,wall,1,50,1,style.post());}
                box(list,p,wall,7,-1,1,1,29,style.trim());box(list,p,-1,7,wall,29,1,1,style.trim());
            }
        }return list;
    }
    static synchronized List<FloorNpc> npcs(){
        if(!active()||phase!=Phase.BUILD||Minecraft.getInstance().level!=world)return List.of();
        BlockPos p=visiblePlot();return p==null?List.of():List.of(new FloorNpc(npc(p)));
    }
    static synchronized void hud(GuiGraphicsExtractor g){
        if(!active())return;var mc=Minecraft.getInstance();if(mc.player==null)return;
        int cx=g.guiWidth()/2,w=Math.min(290,g.guiWidth()-10),y=g.guiHeight()-28;
        var me=PLAYERS.get(local);var p=visiblePlot();
        String title=switch(phase){case THEME->"VOTE FOR A BUILD THEME";case BUILD->"BUILD • "+theme.toUpperCase(Locale.ROOT);case TRAVEL->"TRAVEL TO REVIEW ROOM";case REVIEW->"RATE "+name(current).toUpperCase(Locale.ROOT)+"'S BUILD";case RESULT->name(current)+" • "+scoreText(PLAYERS.get(current));case FINISHED->winner();default->"";};
        g.fill(cx-w/2,5,cx+w/2,57,0xea19172b);
        g.centeredText(mc.font,Component.literal(mc.font.plainSubstrByWidth(title,w-8)),cx,9,0xffffcf58);
        String timer=(ticks+19)/20+"s"+(phase==Phase.REVIEW||phase==Phase.RESULT?" • "+(reviewNumber+1)+"/"+totalReviews():"");
        g.centeredText(mc.font,Component.literal(timer),cx,22,0xffffffff);
        String hint=me!=null&&me.left?"ELIMINATED • left your plot":phase==Phase.THEME?"F8 • choose from 5 themes":phase==Phase.BUILD?me!=null&&me.outside>0?"RETURN TO PLOT • "+Math.max(1,(60-me.outside+19)/20)+"s":"E: blocks • Right place • Left remove • Villager: floor/walls":phase==Phase.TRAVEL?"Review at "+coords(arena.display())+(arena.command().isBlank()?"":" • /buildbattle travel"):phase==Phase.REVIEW?current.equals(local)?"Your build • no self vote":VOTED.contains(local)?"Vote submitted":"Select rating • Right-click to vote • F8":"Scores shown at left";
        g.centeredText(mc.font,Component.literal(mc.font.plainSubstrByWidth(hint,w-8)),cx,36,me!=null&&me.outside>0?0xffff7777:0xffdddddd);
        if(phase==Phase.BUILD&&me!=null&&!me.left){
            g.centeredText(mc.font,Component.literal("YOUR PRIVATE PLOT • "+coords(p)+" • "+me.blocks.size()+"/"+BuildBattleRules.MAX_BLOCKS),cx,Math.max(58,y-14),0xffdddddd);
            for(int slot=0;slot<9;slot++){int x=cx-90+slot*20;g.fill(x,y,x+19,y+25,slot==BuildBattle.slot?0xffffcf58:0xff34304b);g.fill(x+1,y+1,x+18,y+19,0xff19172b);g.item(stack(hotbar.get(slot),1),x+1,y+1);g.centeredText(mc.font,Component.literal(""+(slot+1)),x+9,y+18,0xffdddddd);}
        }
        if(phase==Phase.REVIEW&&me!=null&&!me.left&&!current.equals(local)&&!VOTED.contains(local)){
            int chosen=Math.min(5,slot);g.centeredText(mc.font,Component.literal(BuildBattleRules.RATING_LABELS.get(chosen)),cx,y-15,BuildBattleRules.RATING_COLORS[chosen]);
            for(int n=0;n<6;n++){int x=cx-60+n*20;g.fill(x,y,x+19,y+25,n==chosen?0xffffcf58:0xff34304b);g.fill(x+1,y+1,x+18,y+19,0xff19172b);g.item(stack(BuildBattleRules.RATINGS.get(n),1),x+1,y+1);g.centeredText(mc.font,Component.literal(""+(n+1)),x+9,y+18,0xffdddddd);}
        }
        if(phase==Phase.THEME){int row=63;for(int i=0;i<THEMES.size();i++){g.text(mc.font,Component.literal((i+1)+". "+MemoryBuildersRules.patternName(THEMES.get(i))),8,row,0xffffffff);row+=12;}}
        else if(phase==Phase.RESULT||phase==Phase.FINISHED){int row=63;for(var m:PLAYERS.values())if(!m.left&&row<g.guiHeight()/2){g.text(mc.font,Component.literal(mc.font.plainSubstrByWidth(m.name+" • "+scoreText(m),145)),8,row,0xffffffff);row+=12;}}
    }
    private static String scoreText(Member p){return p==null||p.score.count()==0?"No votes":String.format(Locale.ROOT,"%.1f/6 (%d votes)",p.score.average(),p.score.count());}
}
