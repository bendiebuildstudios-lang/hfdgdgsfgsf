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
    private int ticksLeft = 20 * 15;
    private boolean submitted;

    public PartyGamesImageVoteScreen(List<PartyGamesImageTheme.Theme> options, boolean hostScreen) {
        super(Component.literal("Vote for Image Bingo Theme"));
        this.options = List.copyOf(options);
        this.hostScreen = hostScreen;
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
        try { screen.votes.put(playerId, PartyGamesImageTheme.Theme.valueOf(themeName)); }
        catch (IllegalArgumentException ignored) { }
    }

    private void vote(PartyGamesImageTheme.Theme theme) {
        if (submitted) return;
        submitted = true;
        if (hostScreen) votes.put(PartyGamesRelayClient.playerId().isBlank() ? "LOCAL" : PartyGamesRelayClient.playerId(), theme);
        else PartyGamesRelayClient.sendImageVote(theme);
        if (!PartyGamesRelayClient.isConnected()) resolveVote();
    }

    @Override
    protected void init() {
        int widthEach = Math.min(180, (width - 48) / Math.max(1, options.size()));
        int gap = 10;
        int total = options.size() * widthEach + (options.size() - 1) * gap;
        int x = (width - total) / 2;
        int y = Math.max(92, height / 2 + 92);
        for (PartyGamesImageTheme.Theme theme : options) {
            addRenderableWidget(Button.builder(Component.literal(theme.displayName().toUpperCase(java.util.Locale.ROOT)),
                button -> vote(theme)).bounds(x, y, widthEach, 36).build());
            x += widthEach + gap;
        }
    }

    @Override
    public void tick() {
        if (!hostScreen) return;
        if (--ticksLeft <= 0) resolveVote();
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

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        graphics.fill(0, 0, width, height, 0xFF171B3B);
        int panelWidth = Math.min(660, width - 24);
        int left = (width - panelWidth) / 2;
        int top = Math.max(30, height / 2 - 112);
        graphics.fill(left, top, left + panelWidth, top + 306, 0xFF343B78);
        graphics.fill(left, top, left + panelWidth / 4, top + 5, 0xFFFF5C8A);
        graphics.fill(left + panelWidth / 4, top, left + panelWidth / 2, top + 5, 0xFF42D9F5);
        graphics.fill(left + panelWidth / 2, top, left + panelWidth * 3 / 4, top + 5, 0xFFFFD84D);
        graphics.fill(left + panelWidth * 3 / 4, top, left + panelWidth, top + 5, 0xFF8BE36B);
        graphics.centeredText(font, Component.literal("IMAGE GAME • PARTY THEME VOTE"), width / 2, top + 22, 0xFFFFD84D);
        graphics.centeredText(font, Component.literal(submitted ? "YOUR VOTE HAS BEEN CAST" : "PICK YOUR PARTY'S IMAGE THEME"),
            width / 2, top + 48, 0xFFFFFFFF);
        int cardGap = 10;
        int cardWidth = Math.min(184, (panelWidth - 48 - cardGap * 2) / 3);
        int cardHeight = 112;
        int cardsWidth = cardWidth * 3 + cardGap * 2;
        int cardX = width / 2 - cardsWidth / 2;
        int imageY = top + 72;
        for (int i = 0; i < options.size() && i < 3; i++) {
            PartyGamesImageTheme.Theme theme = options.get(i);
            int imageX = cardX + i * (cardWidth + cardGap);
            graphics.fill(imageX - 2, imageY - 2, imageX + cardWidth + 2, imageY + cardHeight + 2, 0xFFFFD84D);
            int thumbGap = 3;
            int thumbWidth = (cardWidth - thumbGap * 2) / 3;
            for (int picture = 1; picture <= 3; picture++) {
                int thumbX = imageX + (picture - 1) * (thumbWidth + thumbGap);
                ParkItems.drawTheme(graphics,theme,picture, thumbX, imageY, thumbX + thumbWidth, imageY + cardHeight,
                    0.0F, 1.0F, 0.0F, 1.0F);
            }
        }
        graphics.centeredText(font, Component.literal(hostScreen
            ? "Voting closes in " + ((ticksLeft + 19) / 20) + " seconds • Votes: " + votes.size()
            : "Waiting for the party host to reveal the winning theme..."),
            width / 2, top + 274, 0xFFDDE7FF);
        super.extractRenderState(graphics, mouseX, mouseY, delta);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
