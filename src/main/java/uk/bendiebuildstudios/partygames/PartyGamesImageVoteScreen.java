package uk.bendiebuildstudios.partygames;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Party-wide image theme vote. The host resolves the plurality after the vote timer. */
public final class PartyGamesImageVoteScreen extends Screen {
    private static final Random RANDOM = new Random();
    private static PartyGamesImageVoteScreen current;
    private final List<PartyGamesImageTheme.Theme> options;
    private final boolean hostScreen;
    private final Map<String, PartyGamesImageTheme.Theme> votes = new LinkedHashMap<>();
    private final Map<PartyGamesImageTheme.Theme,VoteCardUi.ThemeArt> art=new LinkedHashMap<>();
    private final Map<PartyGamesImageTheme.Theme,Button> voteButtons=new LinkedHashMap<>();
    private Map<String,Integer> remoteCounts=Map.of();private int remoteTicks=-1;private PartyGamesImageTheme.Theme localChoice;
    private List<VoteCardLayout.Card> cards=List.of();
    private int ticksLeft = 20 * 15;
    private boolean submitted;

    public PartyGamesImageVoteScreen(List<PartyGamesImageTheme.Theme> options, boolean hostScreen) {
        super(Component.literal("Vote for Image Bingo Theme"));
        this.options = List.copyOf(options);
        this.hostScreen = hostScreen;
        for(var theme:this.options)art.put(theme,new VoteCardUi.ThemeArt(theme));
        current = this;
    }

    public static void openHostVote() {
        if(PartyGamesRelayClient.isConnected()&&!PartyGamesRelayClient.isHost()){if(Minecraft.getInstance().player!=null)Minecraft.getInstance().player.sendSystemMessage(Component.literal("§eWaiting for the party host to start the theme vote."));return;}
        List<PartyGamesImageTheme.Theme> all = new ArrayList<>(List.of(PartyGamesImageTheme.Theme.values()));
        if(!ParkItems.ready())all.remove(PartyGamesImageTheme.Theme.IMAGINEFUN);
        java.util.Collections.shuffle(all, RANDOM);
        List<PartyGamesImageTheme.Theme> choices = List.copyOf(all.subList(0, Math.min(3, all.size())));
        boolean localHost = !PartyGamesRelayClient.isConnected() || PartyGamesRelayClient.isHost();
        Minecraft.getInstance().gui.setScreen(new PartyGamesImageVoteScreen(choices, localHost));
        if (PartyGamesRelayClient.isConnected() && localHost) PartyGamesRelayClient.sendImageVoteStart(choices);
    }

    public static void receiveVote(String playerId, String themeName) {
        if (current == null || !(Minecraft.getInstance().gui.screen() instanceof PartyGamesImageVoteScreen screen)
            || !screen.hostScreen) return;
        try {var theme=PartyGamesImageTheme.Theme.valueOf(themeName);if(!screen.options.contains(theme)||playerId==null||playerId.isBlank()||PartyGamesRelayClient.players().stream().noneMatch(p->p.id().equals(playerId)))return;screen.votes.put(playerId,theme);screen.broadcast();}
        catch (IllegalArgumentException ignored) { }
    }

    private void vote(PartyGamesImageTheme.Theme theme) {
        if (submitted) return;
        submitted = true;localChoice=theme;refreshButtons();
        if (hostScreen) votes.put(PartyGamesRelayClient.playerId().isBlank() ? "LOCAL" : PartyGamesRelayClient.playerId(), theme);
        else PartyGamesRelayClient.sendImageVote(theme);
        if(hostScreen)broadcast();
        if (!PartyGamesRelayClient.isConnected()) resolveVote();
    }

    private List<String> keys(){return options.stream().map(Enum::name).toList();}
    private Map<String,Integer> tallies(){return hostScreen?VoteDisplayTally.count(keys(),votes.values().stream().map(Enum::name).toList()):remoteCounts;}
    private void broadcast(){VoteDisplayTally.broadcast("image","",keys(),tallies(),ticksLeft);}
    static void applyTallies(List<String> options,Map<String,Integer> counts,int ticks){
        var screen=current;if(screen==null||screen.hostScreen||Minecraft.getInstance().gui.screen()!=screen||!screen.keys().equals(options))return;
        screen.remoteCounts=Map.copyOf(counts);screen.remoteTicks=ticks;
    }
    private void refreshButtons(){for(var e:voteButtons.entrySet()){e.getValue().active=!submitted;e.getValue().setMessage(Component.literal(e.getKey()==localChoice?"VOTED":"VOTE"));}}
    @Override protected void init(){
        voteButtons.clear();cards=VoteCardLayout.cards(10,width-20,45,height-22,options.size());
        for(int i=0;i<cards.size();i++){var theme=options.get(i);var c=cards.get(i);var b=Button.builder(Component.literal("VOTE"),button->vote(theme)).bounds(c.x()+6,c.buttonY(),c.w()-12,c.buttonH()).build();voteButtons.put(theme,b);addRenderableWidget(b);}
        refreshButtons();
    }
    @Override public void tick(){
        if(!hostScreen)return;
        if(--ticksLeft<=0)resolveVote();
        else if(ticksLeft%20==0)broadcast();
    }
    private void resolveVote() {
        if (!hostScreen || Minecraft.getInstance().gui.screen() != this) return;
        Map<PartyGamesImageTheme.Theme, Integer> totals = new LinkedHashMap<>();
        for (PartyGamesImageTheme.Theme theme : options) totals.put(theme, 0);
        for (PartyGamesImageTheme.Theme theme : votes.values()) totals.computeIfPresent(theme, (key, value) -> value + 1);
        int max = totals.values().stream().mapToInt(Integer::intValue).max().orElse(0);
        List<PartyGamesImageTheme.Theme> tied = totals.entrySet().stream()
            .filter(entry -> entry.getValue() == max).map(Map.Entry::getKey).toList();
        PartyGamesImageTheme.Theme winner = tied.isEmpty() ? options.get(RANDOM.nextInt(options.size()))
            : tied.get(RANDOM.nextInt(tied.size()));
        current = null;
        PartyGamesMenuScreen.startImageBingo(winner);
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g,int mouseX,int mouseY,float delta){
        VoteCardUi.backdrop(g,width,height);
        VoteCardUi.text(g,font,"IMAGE BINGO • THEME VOTE",width/2,9,VoteCardUi.INK,width-14);
        VoteCardUi.text(g,font,submitted?"YOUR VOTE HAS BEEN CAST":PartyGamesRelayClient.isConnected()?"CHOOSE YOUR PARTY'S IMAGE THEME":"CHOOSE YOUR IMAGE THEME",width/2,21,VoteCardUi.MUTED,width-14);
        Map<String,Integer> counts=tallies();
        for(int i=0;i<cards.size();i++){var theme=options.get(i);var c=cards.get(i);boolean selected=theme==localChoice;int n=counts.getOrDefault(theme.name(),!hostScreen&&remoteTicks<0&&selected?1:0);
            String count=n+" "+(n==1?"VOTE":"VOTES");
            if(!hostScreen&&remoteTicks<0&&!selected)count="AWAITING TALLY";
            VoteCardUi.card(g,font,c,theme.displayName(),count,selected,VoteCardUi.themeAccent(theme));art.get(theme).draw(g,font,c.imageX(),c.imageY(),c.imageSize());
        }
        String footer=hostScreen?"Voting closes in "+((ticksLeft+19)/20)+"s • "+votes.size()+" votes received":remoteTicks>=0?"Voting closes in "+((remoteTicks+19)/20)+"s • "+counts.values().stream().mapToInt(Integer::intValue).sum()+" votes received":"Waiting for the host tally...";
        VoteCardUi.text(g,font,footer,width/2,height-14,VoteCardUi.MUTED,width-12);
        super.extractRenderState(g,mouseX,mouseY,delta);
        for(var entry:voteButtons.entrySet())VoteCardUi.button(g,font,entry.getValue(),mouseX,mouseY,entry.getKey()==localChoice);
    }
    @Override
    public boolean isPauseScreen() { return false; }
}
