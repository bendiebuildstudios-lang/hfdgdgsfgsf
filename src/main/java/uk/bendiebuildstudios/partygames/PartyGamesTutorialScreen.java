package uk.bendiebuildstudios.partygames;

import java.util.Random;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/** Interactive, visual pre-game tutorial shown before every playable Bingo mode. */
public final class PartyGamesTutorialScreen extends Screen {
    private static final Random RANDOM = new Random();
    private final PartyGamesGameState.Mode mode;
    private final PartyGamesImageTheme.Theme theme;
    private final boolean remotePreview;
    private final boolean[][] pattern = new boolean[5][5];
    private int step;
    private int stepTicksRemaining = 160;
    private final Set<String> skipVotes = new HashSet<>();
    private Button skipButton;
    private boolean skipTriggered;

    public PartyGamesTutorialScreen(PartyGamesGameState.Mode mode, PartyGamesImageTheme.Theme theme) {
        this(mode, theme, false);
    }

    public PartyGamesTutorialScreen(PartyGamesGameState.Mode mode, PartyGamesImageTheme.Theme theme, boolean remotePreview) {
        super(Component.literal("Bingo tutorial"));
        this.mode = mode;
        this.theme = theme;
        this.remotePreview = remotePreview;
        // Marvel's longer opening gets five extra seconds before the visual tutorial begins.
        this.stepTicksRemaining = theme == PartyGamesImageTheme.Theme.MARVEL ? 260 : 160;
        PartyGamesGameState.mode = mode;
        if (theme != null) PartyGamesGameState.imageTheme = theme;
        for (int row = 0; row < 5; row++) {
            for (int col = 0; col < 5; col++) pattern[row][col] = RANDOM.nextFloat() < 0.42F;
        }
        pattern[2][2] = true;
        // British 90-ball opens with the traditional "Eyes Down" call, not the generic next-game intro.
        PartyGamesAudio.playAnnouncement(mode == PartyGamesGameState.Mode.BRITISH_90 ? "eyes-down" : "good-luck");
    }

    private int finalStep() { return mode == PartyGamesGameState.Mode.BRITISH_90 ? 4 : 5; }

    @Override
    protected void init() {
        skipButton = Button.builder(skipButtonLabel(), button -> voteToSkip())
            .bounds(Math.max(8, width - 164), Math.max(8, height - 34), 156, 24).build();
        addRenderableWidget(skipButton);
    }

    private void advance() {
        if (step >= finalStep()) return;
        step++;
        int stageDuration = mode == PartyGamesGameState.Mode.BRITISH_90
            ? (step == 1 ? 55 : step == 3 ? 55 : step == 4 ? 45 : 72)
            : step == 1 ? 200
            : mode == PartyGamesGameState.Mode.ARCADE_4X4 && step <= 3 ? 100
            : (mode == PartyGamesGameState.Mode.AMERICAN_75 || mode == PartyGamesGameState.Mode.IMAGE_5X5)
                && step == 3 ? 125
            : mode == PartyGamesGameState.Mode.AMERICAN_75 && step == 2 ? 180
            : step == 5 ? 145 : 90;
        stepTicksRemaining = Math.max(20, theme == PartyGamesImageTheme.Theme.MARVEL && step == 4 ? 165 : stageDuration);
        if (mode == PartyGamesGameState.Mode.BRITISH_90) {
            if (step == 1) PartyGamesAudio.playAnnouncement("first-a-line");
            else if (step == 2) PartyGamesAudio.playAnnouncement("two-lines");
            else if (step == 3) PartyGamesAudio.playAnnouncement("full-house");
        } else {
            if (step == 1) PartyGamesAudio.playAnnouncement("first-a-line");
            else if (step == 4) PartyGamesAudio.playAnnouncement("then-a-pattern");
            else if (step == 5) PartyGamesAudio.playAnnouncement("full-house");
        }
        clearWidgets();
        init();
    }

    @Override
    public void tick() {
        super.tick();
        updateSkipButton();
        if (remotePreview && step >= finalStep() && PartyGamesGameState.active && !PartyGamesGameState.won) {
            Minecraft.getInstance().gui.setScreen(new PartyGamesGameScreen());
            return;
        }
        boolean voiceStep = step == 0 || (mode == PartyGamesGameState.Mode.BRITISH_90
            ? step == 1 || step == 2 || step == 3 : step == 1 || step == 4 || step == 5);
        if (stepTicksRemaining <= 1 && voiceStep && PartyGamesAudio.isAnnouncementPlaying()) return;
        if (--stepTicksRemaining <= 0) {
            if (step < finalStep()) advance();
            else startGame(); // Always leave the final tutorial page automatically.
        }
    }

    private Component skipButtonLabel() {
        if (!PartyGamesRelayClient.isConnected()) return Component.literal("SKIP TUTORIAL");
        int total = Math.max(1, PartyGamesRelayClient.players().size());
        int required = total / 2 + 1;
        int votes = skipVotes.size();
        return Component.literal((skipVotes.contains(PartyGamesRelayClient.playerId()) ? "VOTED  •  " : "VOTE SKIP  •  ")
            + votes + "/" + required);
    }

    private void updateSkipButton() {
        if (skipButton != null) skipButton.setMessage(skipButtonLabel());
    }

    private void voteToSkip() {
        if (skipTriggered) return;
        if (!PartyGamesRelayClient.isConnected()) {
            skipTriggered = true;
            startGame();
            return;
        }
        String ownId = PartyGamesRelayClient.playerId();
        if (ownId.isEmpty() || !skipVotes.add(ownId)) return;
        PartyGamesRelayClient.sendTutorialSkipVote();
        updateSkipButton();
        checkSkipMajority();
    }

    public void receiveSkipVote(String voterId) {
        if (voterId == null || voterId.isEmpty() || skipTriggered) return;
        skipVotes.add(voterId);
        updateSkipButton();
        checkSkipMajority();
    }

    private void checkSkipMajority() {
        if (!PartyGamesRelayClient.isHost() || skipTriggered) return;
        int total = Math.max(1, PartyGamesRelayClient.players().size());
        if (skipVotes.size() >= total / 2 + 1) {
            skipTriggered = true;
            PartyGamesRelayClient.sendTutorialSkip();
            startGame();
        }
    }

    public void skipFromVote() {
        if (skipTriggered) return;
        skipTriggered = true;
        if (remotePreview) {
            // Wait for the host's game-state snapshot if it has not arrived yet;
            // the remote-preview tick will open the game as soon as it becomes active.
            step = finalStep();
            stepTicksRemaining = 1;
            if (PartyGamesGameState.active && !PartyGamesGameState.won) startGame();
            return;
        }
        startGame();
    }

    private void startGame() {
        if (remotePreview) {
            if (PartyGamesGameState.active && !PartyGamesGameState.won) Minecraft.getInstance().gui.setScreen(new PartyGamesGameScreen());
            return;
        }
        if (mode == PartyGamesGameState.Mode.IMAGE_5X5 && theme != null)
            PartyGamesGameState.startImageBingo(theme);
        else
            PartyGamesGameState.start(mode);
        Minecraft.getInstance().gui.setScreen(new PartyGamesGameScreen());
        // British Bingo already played Eyes Down as its opening announcement; other modes play it when the tutorial closes.
        if (mode != PartyGamesGameState.Mode.BRITISH_90 && mode != PartyGamesGameState.Mode.IMAGE_5X5) PartyGamesAudio.playAnnouncement("eyes-down");
    }

    private String titleForStep() {
        if (step == 0) return "WELCOME TO " + modeName();
        if (mode == PartyGamesGameState.Mode.BRITISH_90) {
            return switch (step) {
                case 1 -> "FIRST: ONE LINE";
                case 2 -> "THEN: TWO LINES";
                case 3 -> "FINALLY: ONE FULL TICKET";
                default -> "EYES DOWN — GET READY";
            };
        }
        if(mode==PartyGamesGameState.Mode.ARCADE_4X4){
            return switch(step){
                case 1 -> "ALL 4 HORIZONTAL LINES";
                case 2 -> "BOTH DIAGONALS";
                case 3 -> "ALL 4 VERTICAL LINES";
                case 4 -> "THEN: A RANDOM PATTERN";
                case 5 -> "FINALLY: A FULL HOUSE";
                default -> "EYES DOWN — GET READY";
            };
        }
        return switch (step) {
            case 1 -> "FIRST: ALL HORIZONTAL ROWS";
            case 2 -> "THEN: BOTH DIAGONALS";
            case 3 -> "ALL VERTICAL COLUMNS";
            case 4 -> "THEN: A RANDOM PATTERN";
            default -> "FINALLY: A FULL HOUSE";
        };
    }

    private String modeName() {
        return switch (mode) {
            case BRITISH_90 -> "BRITISH BINGO";
            case AMERICAN_75 -> "AMERICAN BINGO";
            case IMAGE_5X5 -> "IMAGE BINGO";
            case ARCADE_4X4 -> "ARCADE BINGO";
        };
    }

    private String explanation() {
        if (step == 0) return "Watch the example card as each winning pattern is shown. Hosts can use /warp to reach the Bingo hall.";
        if (mode == PartyGamesGameState.Mode.BRITISH_90) {
            return switch (step) {
                case 1 -> "Mark every number in one horizontal row on any of your three tickets.";
                case 2 -> "After the first line is won, the next target is two completed lines.";
                case 3 -> "The final British Bingo win is every number on one single ticket.";
                default -> "Eyes down. The game is about to begin.";
            };
        }
        if(mode==PartyGamesGameState.Mode.ARCADE_4X4){
            return switch(step){
                case 1 -> "Every horizontal row, from the top row down to the bottom row, can win.";
                case 2 -> "Both corner-to-corner diagonals count: top-left to bottom-right and top-right to bottom-left.";
                case 3 -> "Every vertical column, from left to right, can also win.";
                case 4 -> "The next target is a randomly selected pattern. Match every highlighted space.";
                default -> "The final target is a full house: every space on your card is marked.";
            };
        }
        return switch (step) {
            case 1 -> "Complete any horizontal row. The tutorial shows every row from top to bottom.";
            case 2 -> "Both corner-to-corner diagonals count: top-left to bottom-right and top-right to bottom-left.";
            case 3 -> "Vertical columns count too. The tutorial shows them from left to right.";
            case 4 -> "The next target is a randomly selected pattern. Match every highlighted space.";
            default -> "The final target is a full house: every space on your card is marked.";
        };
    }

    private boolean highlighted(int row, int col, int grid) {
        if (step == 0) return false;
        if (step == finalStep()) return true;
        if(mode==PartyGamesGameState.Mode.ARCADE_4X4 && step>=1 && step<=3){
            int cycle=Math.min(3,Math.max(0,(160-stepTicksRemaining)/40));
            if(step==1)return row==cycle;
            if(step==2)return stepTicksRemaining > 80 ? row==col : row==grid-1-col;
            return col==cycle;
        }
        if (mode == PartyGamesGameState.Mode.BRITISH_90) {
            if (step == 1) return row == 0;
            if (step == 2) return row <= 1;
            return true;
        }
        if (step == 1) {
            int duration = 200;
            int interval = Math.max(1, duration / grid);
            return row == Math.min(grid-1,Math.max(0,(duration-stepTicksRemaining)/interval));
        }
        if (step == 2) return stepTicksRemaining > 50 ? row==col : row==grid-1-col;
        if (step == 3) return col == Math.min(grid-1,Math.max(0,(200-stepTicksRemaining)/40));
        if (step == 4) return pattern[row][col];
        return true;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        graphics.fill(0, 0, width, height, 0xFF171B3B);
        if(mode==PartyGamesGameState.Mode.BRITISH_90){
            britishLesson(graphics);super.extractRenderState(graphics,mouseX,mouseY,delta);return;
        }
        if(mode==PartyGamesGameState.Mode.IMAGE_5X5&&step==0&&theme!=null){
            graphics.centeredText(font,Component.literal("NEXT GAME   /   IMAGE BINGO"),width/2,height/2-32,0xffffd84d);
            graphics.centeredText(font,Component.literal(theme.displayName().toUpperCase(java.util.Locale.ROOT)),width/2,height/2,0xffffffff);
            super.extractRenderState(graphics,mouseX,mouseY,delta);return;
        }
        int centre = width / 2;
        int panelWidth = Math.min(560, width - 28);
        int left = centre - panelWidth / 2;
        int top = 22;
        graphics.fill(left, top, left + panelWidth, height - 18, 0xFF343B78);
        graphics.fill(left, top, left + panelWidth / 4, top + 5, 0xFFFF5C8A);
        graphics.fill(left + panelWidth / 4, top, left + panelWidth / 2, top + 5, 0xFF42D9F5);
        graphics.fill(left + panelWidth / 2, top, left + panelWidth * 3 / 4, top + 5, 0xFFFFD84D);
        graphics.fill(left + panelWidth * 3 / 4, top, left + panelWidth, top + 5, 0xFF8BE36B);
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        graphics.centeredText(font, Component.literal("HOW TO PLAY"), centre, top + 18, 0xFFFFE45C);
        graphics.centeredText(font, Component.literal(titleForStep()), centre, top + 43, 0xFFFFFFFF);
        graphics.centeredText(font, Component.literal(explanation()), centre, top + 58, 0xFFDAE4FF);

        int grid = mode == PartyGamesGameState.Mode.BRITISH_90 ? 9 :
            mode == PartyGamesGameState.Mode.ARCADE_4X4 ? 4 : 5;
        {
            int desiredCell = grid == 4 ? 58 : mode == PartyGamesGameState.Mode.IMAGE_5X5 && theme == PartyGamesImageTheme.Theme.DISNEY ? 58 : 48;
            int cell = Math.max(20, Math.min(desiredCell, Math.min((height - 150) / grid, (width - 60) / grid)));
            int gridWidth = grid * cell;
            int startX = centre - gridWidth / 2;
            int startY = Math.max(96, (height - grid * cell) / 2 + 18);
            graphics.fill(startX - 5, startY - 5, startX + gridWidth + 5,
                startY + grid * cell + 5, 0xFF171B3B);
            for (int row = 0; row < grid; row++) {
                for (int col = 0; col < grid; col++) {
                    int x = startX + col * cell;
                    int y = startY + row * cell;
                    boolean active = highlighted(row, col, grid);
                    int base = mode == PartyGamesGameState.Mode.ARCADE_4X4
                        ? new int[]{0xFF9B355B, 0xFF9A7A25, 0xFF285C9B, 0xFF626B9B}[col]
                        : 0xFF4656A0;
                    graphics.fill(x, y, x + cell - 2, y + cell - 2, active ? 0xFFFFD84D : base);
                    String number = Integer.toString(row * grid + col + 1);
                    if (grid==5&&row==2&&col==2) {
                        // Draw FREE once after the grid so no stale card glyph can show through.
                        continue;
                    } else if (mode == PartyGamesGameState.Mode.IMAGE_5X5 && theme != null) {
                        if (row == 2 && col == 2) {
                            graphics.centeredText(font, Component.literal("FREE"), x + cell / 2 - 1,
                                y + cell / 2 - 4, 0xFFFFFFFF);
                        } else {
                            // GuiGraphicsExtractor expects destination end coordinates and normalized UV bounds.
                            ParkItems.draw(graphics,row * 5 + col + 1, x + 4, y + 4,
                                x + cell - 6, y + cell - 6, 0.0F, 1.0F, 0.0F, 1.0F);
                        }
                    } else {
                        graphics.centeredText(font, Component.literal(number), x + cell / 2 - 1,
                            y + cell / 2 - 4, active ? 0xFF111827 : 0xFFFFFFFF);
                    }
                }
            }
            if(grid==5){
                int fx=startX+2*cell,fy=startY+2*cell;
                boolean freeActive=highlighted(2,2,grid);
                graphics.fill(fx,fy,fx+cell-2,fy+cell-2,freeActive?0xFFFFD84D:0xFF4656A0);
                graphics.centeredText(font,Component.literal("FREE"),fx+cell/2,fy+cell/2-4,freeActive?0xFF111827:0xFFFFFFFF);
            }
        }
        graphics.centeredText(font, Component.literal("AUTOMATIC DEMO  •  STEP " + (step + 1) + " OF " + (finalStep() + 1)),
            centre, height - 38, 0xFFFFE45C);
    }

    private PartyNpcPet tutor;
    private final long entrance=System.currentTimeMillis();
    // The real British game gives every player three 3x9 tickets, with
    // exactly five numbers per row. Keep these fixed examples independent of
    // live game state so the tutorial never changes a player's actual tickets.
    private static final int[][][] BRITISH_DEMO_TICKETS = {
        {{4,0,21,0,43,0,63,0,82},{0,12,26,0,47,56,0,77,0},{8,0,0,38,0,59,68,0,90}},
        {{0,14,23,0,42,0,61,0,83},{1,0,28,35,0,52,0,73,0},{7,18,0,39,0,58,0,0,88}},
        {{3,0,22,31,0,54,0,71,0},{0,11,0,36,45,0,64,0,85},{9,16,0,0,49,57,0,79,0}}
    };
    private void britishLesson(GuiGraphicsExtractor g){
        double t=(System.currentTimeMillis()-entrance)/1000d;
        int margin=Math.max(10,width/24), gold=0xffffd45e, white=0xffffffff;
        boolean showTutor=width>=420 && height>=220;
        int left=showTutor?width/3:margin+26;
        int right=width-margin;
        int top=58,bottom=height-66,gap=5;
        int size=Math.max(7,Math.min(32,Math.min((right-left)/9,(bottom-top-2*gap)/9)));
        // On a normal screen the three tickets sit in one vertical stack.
        // Use a compact header/footer on unusually short windows.
        if(size<10){
            top=50;bottom=height-53;gap=3;
            size=Math.max(5,Math.min(32,Math.min((right-left)/9,(bottom-top-2*gap)/9)));
            showTutor=false;
            left=margin+26;
        }
        int stackHeight=9*size+2*gap;
        int x=left+Math.max(0,(right-left-9*size)/2), y=top+Math.max(0,(bottom-top-stackHeight)/2);
        g.fill(0,0,width,36,0xff242956);
        g.centeredText(font,Component.literal("BRITISH BINGO   /   90 BALL"),width/2,13,gold);
        for(int i=0;i<=finalStep();i++){
            int span=(width-margin*2)/(finalStep()+1);
            g.fill(margin+i*span,34,margin+(i+1)*span-4,37,i<=step?gold:0xff494e84);
        }
        g.centeredText(font,Component.literal(titleForStep()),width/2,43,white);
        int[] ticketColours={0xff7061c5,0xff37989d,0xffb95585};
        for(int ticketIndex=0;ticketIndex<BRITISH_DEMO_TICKETS.length;ticketIndex++){
            int ticketY=y+ticketIndex*(3*size+gap);
            int[][] ticket=BRITISH_DEMO_TICKETS[ticketIndex];
            boolean example=ticketIndex==1 && step>=1;
            g.fill(x-2,ticketY-2,x+9*size,ticketY+3*size,example?gold:ticketColours[ticketIndex]);
            g.centeredText(font,Component.literal("T"+(ticketIndex+1)),x-14,ticketY+3*size/2-4,example?gold:white);
            for(int row=0;row<3;row++)for(int col=0;col<9;col++){
                int n=ticket[row][col],l=x+col*size,b=ticketY+row*size;
                // Only numbered spaces are marked. One row, two rows and a
                // full house all belong to one ticket, never across tickets.
                boolean marked=example&&n>0&&row<Math.min(step,3);
                g.fill(l,b,l+size-1,b+size-1,n==0?0xff332e60:marked?gold:0xfffcf7ed);
                if(n>0)g.centeredText(font,Component.literal(""+n),l+size/2,b+size/2-4,0xff171b3b);
            }
        }
        var level=Minecraft.getInstance().level;
        if(showTutor&&level!=null){
            if(tutor==null||tutor.level()!=level){tutor=new PartyNpcPet(level,"tutorial_british");tutor.setId(-79003);}
            int shift=(int)(Math.pow(Math.max(0,1-t/1.4),2)*x);
            int hop=(int)(Math.abs(Math.sin(t*6))*(step>=3?11:shift>0?5:0));
            tutor.syncCallerHat();
            tutor.attackAnim=step==0?.05f:step>=3?(float)(.48+.43*Math.sin(t*6)):.32f;
            drawTutor(g,x-26-shift,hop,y+3*size+gap+size*Math.min(2,Math.max(0,step-1)));
        }
        String caption=switch(step){
            case 0->"You have three tickets. Watch the numbered spaces.";
            case 1->"Mark all five numbers in any horizontal row.";
            case 2->"Complete two rows on the SAME ticket.";
            case 3->"Mark all 15 numbers on ONE ticket.";
            default->"Press BINGO when you reach the target.";
        };
        String hint=switch(step){
            case 0->"Each ticket has three rows and 15 numbers.";
            case 1->"Any of the three tickets counts. Skip blank spaces.";
            case 2->"The two rows cannot be on different tickets.";
            case 3->"You do not need to finish all three tickets.";
            default->"Good luck!";
        };
        g.centeredText(font,Component.literal(caption),width/2,height-55,white);
        g.centeredText(font,Component.literal(hint),width/2,height-43,gold);
    }
    private void drawTutor(GuiGraphicsExtractor g,int right,int hop,int point){
        PartyGamesGameScreen.drawPlayerPreviewSafe(g,right-width/4,43-hop,right-12,height-65-hop,Math.min(width/10,(height-125)/2),right+40,point,tutor);
    }

    public boolean isRemotePreview() { return remotePreview; }

    @Override
    public boolean isPauseScreen() { return false; }
}

