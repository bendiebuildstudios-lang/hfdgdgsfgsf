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
    private static final String[] SECTIONS = {"Among Us", "Hide and Seek", "Bingo Hall", "Hunger Games / BR", "Hot Potato", "Cosmetics", "ImagineFun", "Memory Builders"};
    private static final String[] MODES = {"amongus","hidenseek","bingo","hungergames","hotpotato","cosmetics","imaginefun","memorybuilders"};
    private static final List<List<String>> PAGES = List.of(PartySetupGuides.AMONG_US, PartySetupGuides.HIDE_SEEK,
        PartySetupGuides.BINGO, PartySetupGuides.HUNGER_GAMES, PartySetupGuides.HOT_POTATO,
        PartySetupGuides.COSMETICS, PartySetupGuides.IMAGINE_FUN, PartySetupGuides.MEMORY_BUILDERS);

    private static final int[] RESUME_PAGES = new int[SECTIONS.length];
    private int section = -1;
    private int page;
    private Button previousButton;
    private Button nextButton;

    public PartyDeveloperTutorialScreen() {
        this("");
    }

    public PartyDeveloperTutorialScreen(String mode) {
        super(Component.literal("Party Games Developer Tutorials"));
        if ("br".equals(mode)) mode = "hungergames";
        if ("if".equals(mode)) mode = "imaginefun";
        for (int i=0;i<MODES.length;i++) if (MODES[i].equals(mode)) {section=i;page=RESUME_PAGES[i];}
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
                int y = Math.max(88, height / 2 - 58) + (i / 2) * 24;
                addRenderableWidget(Button.builder(Component.literal(SECTIONS[i]), b -> {
                    section = selected;
                    page = RESUME_PAGES[selected];
                    init();
                }).bounds(x, y, buttonWidth, 21).build());
            }
            addRenderableWidget(Button.builder(Component.literal("Close"), b -> onClose())
                .bounds(width / 2 - 70, height - 38, 140, 20).build());
            return;
        }

        RESUME_PAGES[section]=page;
        addRenderableWidget(Button.builder(Component.literal("Back to tutorials"), b -> {
            section = -1;
            page = 0;
            init();
        }).bounds(left, height - 62, Math.min(150,panelWidth/2-4), 20).build());

        previousButton = Button.builder(Component.literal("Previous"), b -> {
            if (page > 0) { page--; init(); }
        }).bounds(left, height - 38, panelWidth/2-4, 20).build();
        previousButton.active = page > 0;
        addRenderableWidget(previousButton);

        nextButton = Button.builder(Component.literal(page == PAGES.get(section).size() - 1 ? "Last page" : "Step done / Next"), b -> {
            if (page < PAGES.get(section).size() - 1) { page++; init(); }
        }).bounds(width/2 + 4, height - 38, panelWidth/2-4, 20).build();
        nextButton.active = page < PAGES.get(section).size() - 1;
        addRenderableWidget(nextButton);

        addRenderableWidget(Button.builder(Component.literal("Show step in chat"), b -> {
            Minecraft client=Minecraft.getInstance();
            if(client.player!=null){
                client.player.sendSystemMessage(Component.literal("§6Tutorial: "+SECTIONS[section]+" — "+(page+1)+"/"+PAGES.get(section).size()));
                client.player.sendSystemMessage(Component.literal("§e"+PAGES.get(section).get(page)));
                client.player.sendSystemMessage(Component.literal("§a[RETURN TO GUIDE]").withStyle(net.minecraft.network.chat.Style.EMPTY
                    .withClickEvent(new net.minecraft.network.chat.ClickEvent.RunCommand("/devtutorial "+MODES[section]))));
            }
            onClose();
        }).bounds(left, height - 84, panelWidth/2-4, 18).build());
        addRenderableWidget(Button.builder(Component.literal("Start practice"), b -> startPractice())
            .bounds(width / 2 + 4, height - 62, panelWidth/2-4, 20).build());
    }

    private void startPractice() {
        Minecraft client = Minecraft.getInstance();
        if(section==7){MemoryBuilders.open();return;}
        if (section == 2 || section == 5 || section == 6) {
            client.gui.setScreen(new PartyGamesMenuScreen());
            return;
        }
        PartyMinigameState.Game game = switch (section) {
            case 0 -> PartyMinigameState.Game.AMONG_US;
            case 1 -> PartyMinigameState.Game.HIDE_AND_SEEK;
            case 4 -> PartyMinigameState.Game.HOT_POTATO;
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
        int top = 10;
        graphics.fill(left, top, left + panelWidth, height - 18, 0xFF202B48);
        graphics.fill(left, top, left + panelWidth, top + 4, 0xFF42D9F5);
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        graphics.centeredText(font, Component.literal("PARTY GAMES • DEVELOPER GUIDE"), width / 2, top + 18, 0xFFFFD85A);
        if (section < 0) {
            graphics.centeredText(font, Component.literal("Choose a setup walkthrough."), width / 2, top + 44, 0xFFFFFFFF);
            graphics.centeredText(font, Component.literal("Use the commands in order while building your map."), width / 2, top + 60, 0xFFB9C8E8);
            return;
        }
        graphics.centeredText(font, Component.literal(SECTIONS[section].toUpperCase(java.util.Locale.ROOT)), width / 2, top + 34, 0xFFFFFFFF);
        graphics.centeredText(font, Component.literal("PAGE " + (page + 1) + " / " + PAGES.get(section).size()), width / 2, top + 49, 0xFFFFD85A);
        String instruction = PAGES.get(section).get(page);
        int maxChars = Math.max(28, Math.min(62, (panelWidth - 44) / 6));
        int y = top + 66;
        for (String line : wrap(instruction, maxChars)) {
            graphics.centeredText(font, Component.literal(line), width / 2, y, 0xFFE7EDFF);
            y += 11;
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
