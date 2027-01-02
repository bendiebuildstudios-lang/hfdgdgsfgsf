package uk.bendiebuildstudios.partygames;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Play/Create map flow and host-resolved party map voting for Among Us and Hide and Seek. */
public final class PartyMinigameMapScreen extends Screen {
    private enum View { PLAY, CREATE, VOTE }
    private static final Random RANDOM = new Random();
    private static PartyMinigameMapScreen current,activeVote;
    private final PartyMinigameState.Game game;
    private final View view;
    private final boolean hostVote;
    private final List<String> maps;
    private final Map<String, String> votes = new LinkedHashMap<>();
    private final java.util.Set<String> eligibleAtStart;
    private EditBox mapNameInput;
    private final Map<String,VoteCardUi.MapArt> mapArt=new LinkedHashMap<>();
    private final Map<String,Button> mapButtons=new LinkedHashMap<>();
    private List<String> cardMaps=List.of();private List<VoteCardLayout.Card> cards=List.of();
    private boolean connectedAtOpen;
    private int ticksLeft = 20 * 15;
    private boolean submitted;
    private String selectedMap="";
    private Map<String,Integer> remoteCounts=Map.of();
    private int page, overdue,wheelPages=1;
    private List<String> visibleMaps(int start, int spacing) {
        int perPage = Math.max(1,(height-start-32)/spacing)*2;
        int pages = Math.max(1,(maps.size()+perPage-1)/perPage);wheelPages=pages;
        page = Math.min(page,pages-1);
        if (pages > 1) {
            if (page>0) addRenderableWidget(Button.builder(Component.literal("← PREV"), b->{page--;rebuildWidgets();})
                .bounds(width/2-106,height-27,100,21).build());
            if (page+1<pages) addRenderableWidget(Button.builder(Component.literal("NEXT →"), b->{page++;rebuildWidgets();})
                .bounds(width/2+6,height-27,100,21).build());
        }
        return maps.subList(page*perPage,Math.min(maps.size(),(page+1)*perPage));
    }
    public static void cancelVote(String gameName) {
        var vote=activeVote;if(vote==null||!vote.game.name().equals(gameName))return;
        var client=Minecraft.getInstance();activeVote=null;PartyWorldVotePads.clear();
        if(current==vote)current=null;if(client.gui.screen()==vote)openPlay(vote.game);
        if(client.player!=null)client.player.sendSystemMessage(Component.literal("§eMap vote cancelled."));
    }
    private void leaveVote(){
        if(view!=View.VOTE||activeVote!=this)return;
        if(hostVote&&PartyGamesRelayClient.isHost())PartyGamesRelayClient.cancelMapVote(game);
        activeVote=null;PartyWorldVotePads.clear();if(current==this)current=null;
    }
    @Override public void onClose(){if(view==View.VOTE&&activeVote==this){Minecraft.getInstance().gui.setScreen(null);return;}super.onClose();}
    static boolean cancelHostVote(){var v=activeVote;if(v==null||!v.hostVote||!PartyGamesRelayClient.isHost())return false;v.leaveVote();if(Minecraft.getInstance().gui.screen()==v)Minecraft.getInstance().gui.setScreen(null);return true;}
    static boolean reopenVote(){if(activeVote==null)return false;Minecraft.getInstance().gui.setScreen(activeVote);return true;}
    static PartyMinigameState.Game activeVoteGame(){return activeVote==null?null:activeVote.game;}
    static List<String> activeVoteMaps(){return activeVote==null?List.of():activeVote.maps;}
    static int activeVoteTicks(){return activeVote==null?0:Math.max(0,activeVote.ticksLeft);}
    static String activeVoteLocalChoice(){return activeVote==null?"":activeVote.selectedMap;}
    static Map<String,Integer> activeVoteCounts(){
        var vote=activeVote;if(vote==null)return Map.of();
        var result=new LinkedHashMap<String,Integer>();for(String m:vote.maps)result.put(m,0);
        if(vote.hostVote)for(String m:vote.votes.values())result.computeIfPresent(m,(k,n)->n+1);
        else for(String m:vote.maps)result.put(m,vote.remoteCounts.getOrDefault(m,0));
        return Map.copyOf(result);
    }
    static void applyTallies(String game,List<String> options,Map<String,Integer> counts,int ticks){
        var v=activeVote;if(v==null||v.hostVote||!v.game.name().equals(game)||!v.maps.equals(options)||ticks<0||ticks>300)return;
        var safe=new LinkedHashMap<String,Integer>();for(String m:v.maps){int n=counts.getOrDefault(m,0);if(n<0||n>1000)return;safe.put(m,n);}v.remoteCounts=Map.copyOf(safe);v.ticksLeft=Math.min(v.ticksLeft,ticks);
    }
    static void submitWorldVote(String map){var vote=activeVote;if(vote!=null)vote.castVote(map);}
    static boolean startNpcVote(PartyMinigameState.Game game){
        if(activeVote!=null)return reopenVote();
        if(!PartyWorldVotePads.requested(game)||!PartyGamesRelayClient.isConnected()||!PartyGamesRelayClient.isHost())return false;
        var maps=mapsFor(game);if(maps.isEmpty())return false;PartyGamesRelayClient.sendMinigameMapVoteStart(game,maps);openVote(game,maps,true);return true;
    }

    private PartyMinigameMapScreen(PartyMinigameState.Game game, View view, List<String> maps, boolean hostVote) {
        super(Component.literal(mode(game).toUpperCase(java.util.Locale.ROOT)+" Maps"));
        this.game = game; this.view = view; this.maps = List.copyOf(maps); this.hostVote = hostVote; connectedAtOpen = PartyGamesRelayClient.isConnected(); current = this;
        eligibleAtStart=PartyGamesRelayClient.players().stream().map(PartyGamesRelayClient.Player::id).collect(java.util.stream.Collectors.toUnmodifiableSet());
    }
    static String mode(PartyMinigameState.Game game) {
        return switch(game){case MURDER_MYSTERY->"murdermystery";case AMONG_US->"amongus";case HUNGER_GAMES->"hungergames";case HOT_POTATO->"hotpotato";default->"hidenseek";};
    }
    static List<String> mapsFor(PartyMinigameState.Game game){return game==PartyMinigameState.Game.HUNGER_GAMES?HungerGamesMapManager.mapNames():PartyMapEditor.savedMapNames(mode(game));}
    public static void openPlay(PartyMinigameState.Game game) {
        if(activeVote!=null&&activeVote.game==game){reopenVote();return;}
        if(WorldGameExclusivity.active()){
            if(PartyMinigameState.active()&&PartyMinigameState.game()==PartyMinigameState.Game.MURDER_MYSTERY&&game==PartyMinigameState.Game.MURDER_MYSTERY){Minecraft.getInstance().gui.setScreen(null);return;}
            if(WorldGameExclusivity.main()&&PartyMinigameState.game()==game&&!PartyMinigameState.ejectionPresentation()&&!PartyMinigameState.amongEliminationPresentation()){
                Minecraft.getInstance().gui.setScreen(game==PartyMinigameState.Game.HUNGER_GAMES&&PartyMinigameState.hungerLobbyActive()?new PartyServerLobbyScreen(true):
                    PartyMinigameState.meetingActive()?new PartyMeetingScreen():new PartyMinigameScreen());
            }else WorldGameExclusivity.notice();
            return;
        }
        if(game==PartyMinigameState.Game.HUNGER_GAMES){HungerPublicLobby.openScreen();return;}
        SharedPartyGame.selectForOpen(game.name());
        Minecraft.getInstance().gui.setScreen(new PartyMinigameMapScreen(game, View.PLAY, mapsFor(game), false));
    }
    public static void openVote(PartyMinigameState.Game game, List<String> maps, boolean host) {
        if(WorldGameExclusivity.active()||maps.isEmpty())return;
        if(game==PartyMinigameState.Game.HUNGER_GAMES){HungerPublicLobby.openScreen();return;}
        if(activeVote!=null)return;
        activeVote=new PartyMinigameMapScreen(game, View.VOTE, maps, host);
        boolean world=PartyWorldVotePads.begin(game,maps,host);
        Minecraft.getInstance().gui.setScreen(world?null:activeVote);
        if(world&&Minecraft.getInstance().player!=null)Minecraft.getInstance().player.sendSystemMessage(Component.literal("§aWalk onto a map pad to vote. Step onto another to change. /mapvote opens the voting screen."));
    }
    public static void receiveVote(String voterId, String map) {
        var vote=activeVote;
        if(vote!=null&&vote.hostVote&&vote.ticksLeft>0&&vote.maps.contains(map)&&voterId!=null&&!voterId.isBlank()&&vote.eligibleAtStart.contains(voterId)&&PartyGamesRelayClient.players().stream().anyMatch(p->p.id().equals(voterId)))
            if(!map.equals(vote.votes.put(voterId,map)))VoteDisplayTally.broadcast("map",vote.game.name(),vote.maps,activeVoteCounts(),vote.ticksLeft);
    }
    public static void receiveResult(String gameName, String map, String mapJson) {
        try {
            PartyMinigameState.Game game = PartyMinigameState.Game.valueOf(gameName);
            if (game == PartyMinigameState.Game.HUNGER_GAMES) {
                if (!mapJson.isBlank()) HungerGamesMapManager.importArenaJson(map, mapJson);
                HungerGamesMapManager.selectForMenu(map);
            } else {
                if (!mapJson.isBlank()) PartyMapEditor.importMapJson(map, mapJson);
                PartyMapEditor.selectForMenu(map, mode(game));
            }
            var client = Minecraft.getInstance();
            var vote=activeVote;if(vote!=null&&vote.game==game){activeVote=null;PartyWorldVotePads.clear();if(current==vote)current=null;if(client.gui.screen()==vote)client.gui.setScreen(null);}
        } catch (RuntimeException ignored) { }
    }
    private void show(View next, List<String> options, boolean isHost) {
        Minecraft.getInstance().gui.setScreen(new PartyMinigameMapScreen(game, next, options, isHost));
    }
    private void launchMap(String selected){
        if(PartyGamesRelayClient.isHost())PartyGamesRelayClient.sendMinigameMapVoteResult(game,selected,game==PartyMinigameState.Game.HUNGER_GAMES?HungerGamesMapManager.exportArenaJson(selected):PartyMapEditor.exportMapJson(selected));
        PartyGamesMenuScreen.startMinigameWithMap(game,selected);
    }
    private void showCards(int left,int panelWidth,int top,int bottom){
        int per=VoteCardLayout.PAGE_SIZE,pages=Math.max(1,(maps.size()+per-1)/per);wheelPages=pages;page=Math.max(0,Math.min(page,pages-1));
        cardMaps=maps.subList(page*per,Math.min(maps.size(),(page+1)*per));cards=VoteCardLayout.cards(left,panelWidth,top,bottom,cardMaps.size());
        for(int i=0;i<cards.size();i++){String map=cardMaps.get(i);var c=cards.get(i);var art=mapArt.computeIfAbsent(map,k->new VoteCardUi.MapArt(game,k));
            var b=Button.builder(Component.literal(view==View.VOTE?"VOTE":"PLAY"),ignored->{if(view==View.VOTE)castVote(map);else launchMap(map);}).bounds(c.x()+6,c.buttonY(),c.w()-12,c.buttonH()).build();mapButtons.put(map,b);addRenderableWidget(b);}
        if(cards.isEmpty()&&!cardMaps.isEmpty()){
            // Minimal-height GUI fallback retains every playable choice, even if cards cannot fit.
            int bw=(panelWidth-8)/cardMaps.size();for(int i=0;i<cardMaps.size();i++){String map=cardMaps.get(i);var b=Button.builder(Component.literal(map),ignored->{if(view==View.VOTE)castVote(map);else launchMap(map);}).bounds(left+i*bw,top,bw-3,20).build();mapButtons.put(map,b);addRenderableWidget(b);}
        }
        if(pages>1){int pw=Math.min(86,Math.max(35,panelWidth/3));addRenderableWidget(Button.builder(Component.literal("‹ PREV"),b->{page--;rebuildWidgets();}).bounds(left,height-26,pw,19).build());
            addRenderableWidget(Button.builder(Component.literal("NEXT ›"),b->{page++;rebuildWidgets();}).bounds(left+panelWidth-pw,height-26,pw,19).build());}
    }
    @Override public boolean mouseScrolled(double mx,double my,double sx,double sy){if(sy!=0&&wheelPages>1){int n=MenuWheel.page(page,wheelPages,sy);if(n!=page){page=n;rebuildWidgets();}return true;}return super.mouseScrolled(mx,my,sx,sy);}
    @Override protected void init(){wheelPages=1;
        mapButtons.clear();cards=List.of();cardMaps=List.of();
        int panelWidth=Math.max(30,Math.min(650,width-24)),left=(width-panelWidth)/2;
        addRenderableWidget(Button.builder(Component.literal("‹ BACK"),b->{if(view==View.VOTE){Minecraft.getInstance().gui.setScreen(null);return;}leaveVote();if(view==View.CREATE)show(View.PLAY,mapsFor(game),false);else PartyGamesMenuScreen.openMinigames();}).bounds(left,17,Math.min(78,panelWidth/3),20).build());
        if(view==View.PLAY){
            addRenderableWidget(Button.builder(Component.literal("+ CREATE MAP"),b->show(View.CREATE,List.of(),false)).bounds(left+panelWidth-Math.min(112,panelWidth/3),17,Math.min(112,panelWidth/3),20).build());
            int y=48;boolean host=PartyGamesRelayClient.isConnected()&&PartyGamesRelayClient.isHost(),mayPlay=!PartyGamesRelayClient.isConnected()||host;
            if(host&&!maps.isEmpty()){addRenderableWidget(Button.builder(Component.literal("START PARTY MAP VOTE"),b->startVote()).bounds(left,y,panelWidth,20).build());y+=24;}
            if(game==PartyMinigameState.Game.HOT_POTATO){int half=mayPlay?(panelWidth-4)/2:panelWidth;addRenderableWidget(Button.builder(Component.literal("TNT SHOP"),b->Minecraft.getInstance().gui.setScreen(new TntTagShopScreen(this))).bounds(left,y,half,20).build());
                if(mayPlay)addRenderableWidget(Button.builder(Component.literal("PLAY HERE • NO MAP"),b->PartyGamesMenuScreen.startPartyMode(game)).bounds(left+half+4,y,half,20).build());y+=24;}
            if(mayPlay)showCards(left,panelWidth,y+4,height-38);
        }else if(view==View.CREATE){
            mapNameInput=new EditBox(font,left+14,98,panelWidth-28,26,Component.literal("Map name"));mapNameInput.setMaxLength(32);addRenderableWidget(mapNameInput);
            addRenderableWidget(Button.builder(Component.literal("CREATE "+mode(game).toUpperCase(java.util.Locale.ROOT)+" MAP"),b->createMap()).bounds(left+14,130,panelWidth-28,27).build());
        }else{
            addRenderableWidget(Button.builder(Component.literal("WALK TO PADS / CLOSE"),b->Minecraft.getInstance().gui.setScreen(null)).bounds(left+panelWidth-Math.min(146,panelWidth/2),17,Math.min(146,panelWidth/2),20).build());
            showCards(left,panelWidth,48,height-43);
        }
    }
    private void createMap() {
        String name = mapNameInput == null ? "" : mapNameInput.getValue().trim();
        if (!name.matches("[A-Za-z0-9_-]{1,32}")) {
            if (Minecraft.getInstance().player != null) Minecraft.getInstance().player.sendSystemMessage(
                Component.literal("§cUse 1–32 letters, numbers, underscores or hyphens for the map name."));
            return;
        }
        if (!PartyMapEditor.createForMenu(name, mode(game))) {
            if (Minecraft.getInstance().player != null) Minecraft.getInstance().player.sendSystemMessage(
                Component.literal("§cThat map already exists or could not be created."));
            return;
        }
        Minecraft.getInstance().gui.setScreen(null);
    }
    private void startVote() {
        if (!PartyGamesRelayClient.isHost() || maps.isEmpty()||activeVote!=null) return;
        PartyGamesRelayClient.sendMinigameMapVoteStart(game, maps);
        openVote(game, maps, true);
    }
    private void castVote(String map) {
        if(activeVote!=this||ticksLeft<=0||!maps.contains(map)||selectedMap.equals(map)||!PartyGamesRelayClient.isConnected()||hostVote!=PartyGamesRelayClient.isHost())return;
        selectedMap=map;submitted=true;
        if(hostVote){votes.put(PartyGamesRelayClient.playerId().isBlank()?"HOST":PartyGamesRelayClient.playerId(),map);VoteDisplayTally.broadcast("map",game.name(),maps,activeVoteCounts(),ticksLeft);}
        else PartyGamesRelayClient.sendMinigameMapVote(map);
        if(Minecraft.getInstance().player!=null)Minecraft.getInstance().player.sendSystemMessage(Component.literal("§aVote: "+map+" • you can change until the timer ends."));
    }
    @Override public void tick(){
        if(view==View.PLAY&&PartyGamesRelayClient.isConnected()!=connectedAtOpen&&Minecraft.getInstance().gui.screen()==this)openPlay(game);
    }
    /** Shared timer continues in world, while chat is open, and in the cards screen. */
    static void tickActiveVote(){
        var v=activeVote;if(v==null)return;var mc=Minecraft.getInstance();
        if(mc.player==null||mc.level==null||!PartyGamesRelayClient.isConnected()||v.hostVote!=PartyGamesRelayClient.isHost()||WorldGameExclusivity.active()){
            if(v.hostVote&&PartyGamesRelayClient.isHost())PartyGamesRelayClient.cancelMapVote(v.game);cancelVote(v.game.name());return;
        }
        PartyWorldVotePads.tick();
        if(!v.hostVote){if(v.ticksLeft>0)v.ticksLeft--;else if(++v.overdue>=200)cancelVote(v.game.name());return;}
        var members=PartyGamesRelayClient.players();
        if(!members.isEmpty())v.votes.keySet().removeIf(id->!id.equals("HOST")&&!id.equals(PartyGamesRelayClient.playerId())&&members.stream().noneMatch(p->p.id().equals(id)));
        if(v.ticksLeft%20==0)VoteDisplayTally.broadcast("map",v.game.name(),v.maps,activeVoteCounts(),v.ticksLeft);
        if(--v.ticksLeft<=0)v.resolveVote();
    }
    private void resolveVote() {
        if (!hostVote || activeVote!=this || maps.isEmpty()) return;
        Map<String, Integer> totals = new LinkedHashMap<>();
        for (String map : maps) totals.put(map, 0);
        for (String map : votes.values()) totals.computeIfPresent(map, (key, value) -> value + 1);
        int high = totals.values().stream().mapToInt(Integer::intValue).max().orElse(0);
        List<String> tied = totals.entrySet().stream().filter(e -> e.getValue() == high).map(Map.Entry::getKey).toList();
        String winner = tied.isEmpty() ? maps.get(0) : tied.get(RANDOM.nextInt(tied.size()));
        PartyGamesRelayClient.sendMinigameMapVoteResult(game, winner, game==PartyMinigameState.Game.HUNGER_GAMES?HungerGamesMapManager.exportArenaJson(winner):PartyMapEditor.exportMapJson(winner));
        activeVote=null;PartyWorldVotePads.clear();if(current==this)current=null;
        PartyGamesMenuScreen.startMinigameWithMap(game, winner);
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mouseX,int mouseY,float delta){
        VoteCardUi.backdrop(g,width,height);
        String title=switch(game){case MURDER_MYSTERY->"MURDER MYSTERY";case AMONG_US->"AMONG US";case HUNGER_GAMES->"HUNGER GAMES / BR";case HOT_POTATO->"HOT POTATO";default->"HIDE AND SEEK";};
        VoteCardUi.text(g,font,title+(view==View.PLAY?" • CHOOSE AN ARENA":view==View.CREATE?" • CREATE MAP":" • MAP VOTE"),width/2,7,VoteCardUi.INK,width-12);
        Map<String,Integer> counts=view==View.VOTE?activeVoteCounts():Map.of();String selected=view==View.VOTE?activeVoteLocalChoice():"";
        for(int i=0;i<cards.size();i++){var c=cards.get(i);String map=cardMaps.get(i);boolean voted=map.equals(selected);int n=counts.getOrDefault(map,0);
            String footer=view==View.PLAY?"SAVED ARENA":hostVote||!remoteCounts.isEmpty()?n+" "+(n==1?"VOTE":"VOTES"):"AWAITING TALLY";
            VoteCardUi.card(g,font,c,map,footer,voted,VoteCardUi.mapAccent(game));mapArt.get(map).draw(g,font,c.imageX(),c.imageY(),c.imageSize());}
        if(view==View.VOTE){for(var e:mapButtons.entrySet()){e.getValue().active=activeVoteTicks()>0;e.getValue().setMessage(Component.literal(cards.isEmpty()?(e.getKey().equals(selected)?"✓ ":"")+e.getKey():e.getKey().equals(selected)?"VOTED":"VOTE"));}
            VoteCardUi.text(g,font,(activeVoteTicks()==0?"WAITING FOR HOST RESULT":(selected.isBlank()?"CHOOSE A MAP":"VOTED: "+selected)+" • "+((Math.max(0,activeVoteTicks())+19)/20)+"s"),width/2,height-39,VoteCardUi.MUTED,width-16);
        }else if(view==View.CREATE){
            VoteCardUi.text(g,font,"Give your map a name, then record its layout in-world.",width/2,80,VoteCardUi.MUTED,width-20);
            VoteCardUi.text(g,font,game==PartyMinigameState.Game.AMONG_US?"Set tasks, a meeting button and lights.":"Paint the floor, save a warp and add practice bots.",width/2,164,VoteCardUi.MUTED,width-20);
        }else if(maps.isEmpty()&&game!=PartyMinigameState.Game.HOT_POTATO)VoteCardUi.text(g,font,"NO SAVED MAPS • CREATE ONE TO GET STARTED",width/2,height/2,VoteCardUi.MUTED,width-16);
        else if(PartyGamesRelayClient.isConnected()&&!PartyGamesRelayClient.isHost())VoteCardUi.text(g,font,"Waiting for the party host to start a map vote.",width/2,height/2,VoteCardUi.MUTED,width-16);
        if(maps.size()>VoteCardLayout.PAGE_SIZE&&view!=View.CREATE)VoteCardUi.text(g,font,(page+1)+" / "+((maps.size()+2)/3),width/2,height-21,VoteCardUi.MUTED,80);
        super.extractRenderState(g,mouseX,mouseY,delta);
        for(var child:children())if(child instanceof Button b&&b.visible)VoteCardUi.button(g,font,b,mouseX,mouseY,view==View.VOTE&&mapButtons.get(selected)==b);
    }
    @Override public boolean isPauseScreen() { return false; }
}
