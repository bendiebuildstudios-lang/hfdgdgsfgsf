package uk.bendiebuildstudios.partygames;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Developer-facing, paged setup guide. HG and BR intentionally share one
 * tutorial and one start path because they are aliases for the same mode.
 */
public final class PartyDeveloperTutorialScreen extends Screen {
    private static final String[] SECTIONS = {"Among Us", "Hide and Seek", "Bingo Hall", "Hunger Games / Battle Royale"};
    private static final List<List<String>> PAGES = List.of(
        List.of(
            "Create a map while standing at its playable floor: /amap create <name>",
            "Walk the full perimeter, then use /amap save. Reopen it later with /amap edit <name>.",
            "Register task blocks with /amap settask <name> <room>. Register room entrances with /amap setroom <name> <room>.",
            "Look at the meeting block and use /amap setmeetingbutton <name>. Set the lights panel with /amap setlights <name>.",
            "Load and test with /amap test <name> amongus. The test command starts a local practice round."
        ),
        List.of(
            "Among Us and Hide and Seek share the map editor, but each starts its own game rules.",
            "Create or edit a map with /amap create <name> or /amap edit <name>, then save it with /amap save.",
            "Use /amap setwarpmap <name> <command> to store the server warp command for the map.",
            "Test the map with /amap test <name> hidenseek. Hiders and the seeker receive different roles.",
            "Use /amap waypoint to save a route marker and /amap track to toggle its guidance."
        ),
        List.of(
            "Bingo halls are separate from Among Us and Hide and Seek minigame maps.",
            "Create, edit, or select a hall with /amap hall create <name>, /amap hall edit <name>, and /amap hall use <name>.",
            "Use /amap hall list to see saved halls. Set the hall waypoint with /amap hall waypoint.",
            "Set up the Bingo NPC with /amap setupnpc. Configure its displayed name and skin with /amap setnpcname and /amap setnpcskin.",
            "Use /amap setbingonumber <1-90> to set the called number while previewing the hall."
        ),
        List.of(
            "Hunger Games and Battle Royale are the same mode. /hg and /br are aliases; both use the same match, players, loot and rules.",
            "Create and register arsenal items while holding the item you want to configure. All arsenal commands must use the map namespace.",
            "Battle Royale arsenal commands: /BRmap creategrenade, createshield, createfrisbee, creategun, createfood, createdrink, createweapon.",
            "Hunger Games arsenal commands: /HGmap creategrenade, createshield, createfrisbee, creategun, createfood, createdrink, createweapon.",
            "Assign each player a podium before the match. The start countdown must restart if anyone leaves their podium; the match begins only on GO."
        )
    );

    private int section = -1;
    private int page;
    private Button previousButton;
    private Button nextButton;

    public PartyDeveloperTutorialScreen() {
        super(Component.literal("Party Games Developer Tutorials"));
    }

    @Override
    protected void init() {
        clearWidgets();
        int panelWidth = Math.min(430, width - 24);
        int left = (width - panelWidth) / 2;
        int buttonWidth = Math.min(190, (panelWidth - 18) / 2);
        if (section < 0) {
            for (int i = 0; i < SECTIONS.length; i++) {
                final int selected = i;
                int x = left + (i % 2) * (buttonWidth + 12);
                int y = height / 2 - 62 + (i / 2) * 42;
                addRenderableWidget(Button.builder(Component.literal(SECTIONS[i]), b -> {
                    section = selected;
                    page = 0;
                    init();
                }).bounds(x, y, buttonWidth, 30).build());
            }
            addRenderableWidget(Button.builder(Component.literal("Close"), b -> onClose())
                .bounds(width / 2 - 70, height / 2 + 42, 140, 24).build());
            return;
        }

        addRenderableWidget(Button.builder(Component.literal("Back to tutorials"), b -> {
            section = -1;
            page = 0;
            init();
        }).bounds(left, height - 42, 150, 24).build());

        previousButton = Button.builder(Component.literal("Previous"), b -> {
            if (page > 0) { page--; init(); }
        }).bounds(width / 2 - 78, height - 42, 74, 24).build();
        previousButton.active = page > 0;
        addRenderableWidget(previousButton);

        nextButton = Button.builder(Component.literal(page == PAGES.get(section).size() - 1 ? "Last page" : "Next"), b -> {
            if (page < PAGES.get(section).size() - 1) { page++; init(); }
        }).bounds(width / 2 + 4, height - 42, 74, 24).build();
        nextButton.active = page < PAGES.get(section).size() - 1;
        addRenderableWidget(nextButton);

        addRenderableWidget(Button.builder(Component.literal("Start practice"), b -> startPractice())
            .bounds(width - left - 150, height - 42, 150, 24).build());
    }

    private void startPractice() {
        Minecraft client = Minecraft.getInstance();
        if (section == 2) {
            client.gui.setScreen(new PartyGamesMenuScreen());
            return;
        }
        PartyMinigameState.Game game = switch (section) {
            case 0 -> PartyMinigameState.Game.AMONG_US;
            case 1 -> PartyMinigameState.Game.HIDE_AND_SEEK;
            default -> PartyMinigameState.Game.HUNGER_GAMES;
        };
        PartyMinigameState.startSolo(game);
        client.gui.setScreen(new PartyMinigameScreen());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        graphics.fill(0, 0, width, height, 0xF20B1020);
        int panelWidth = Math.min(520, width - 24);
        int left = (width - panelWidth) / 2;
        int top = 28;
        graphics.fill(left, top, left + panelWidth, height - 18, 0xFF202B48);
        graphics.fill(left, top, left + panelWidth, top + 4, 0xFF42D9F5);
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        graphics.centeredText(font, Component.literal("PARTY GAMES • DEVELOPER GUIDE"), width / 2, top + 18, 0xFFFFD85A);
        if (section < 0) {
            graphics.centeredText(font, Component.literal("Choose a game system to learn how to configure it."), width / 2, top + 44, 0xFFFFFFFF);
            graphics.centeredText(font, Component.literal("Bingo halls and minigame maps use separate setup systems."), width / 2, top + 60, 0xFFB9C8E8);
            return;
        }
        graphics.centeredText(font, Component.literal(SECTIONS[section].toUpperCase(java.util.Locale.ROOT)), width / 2, top + 42, 0xFFFFFFFF);
        graphics.centeredText(font, Component.literal("PAGE " + (page + 1) + " / " + PAGES.get(section).size()), width / 2, top + 62, 0xFFFFD85A);
        String instruction = PAGES.get(section).get(page);
        int maxChars = Math.max(28, Math.min(62, (panelWidth - 44) / 6));
        int y = top + 100;
        for (String line : wrap(instruction, maxChars)) {
            graphics.centeredText(font, Component.literal(line), width / 2, y, 0xFFE7EDFF);
            y += 14;
        }
        if (section == 3) {
            graphics.centeredText(font, Component.literal("ONE SHARED GAME • TWO COMMAND ALIASES"), width / 2, height - 78, 0xFF7CF0B2);
        }
    }

    private static List<String> wrap(String text, int max) {
        java.util.ArrayList<String> lines = new java.util.ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.split(" ")) {
            if (line.length() > 0 && line.length() + word.length() + 1 > max) {
                lines.add(line.toString());
                line.setLength(0);
            }
            if (line.length() > 0) line.append(' ');
            line.append(word);
        }
        if (line.length() > 0) lines.add(line.toString());
        return lines;
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
