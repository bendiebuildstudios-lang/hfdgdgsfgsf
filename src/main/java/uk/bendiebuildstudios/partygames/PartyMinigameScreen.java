package uk.bendiebuildstudios.partygames;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Simple, fully interactive lobby and in-round screen for the party minigames. */
public final class PartyMinigameScreen extends Screen {
    private String lobbyCodeAtInit = "";
    private boolean activeAtInit;
    public PartyMinigameScreen() { super(Component.literal("Party Minigames")); }

    @Override protected void init() {
        lobbyCodeAtInit = PartyGamesRelayClient.lobbyCode();
        activeAtInit = PartyMinigameState.active();
        int cx = width / 2;
        int y = Math.max(72, Math.min(height - 92, height / 2 - 50));
        if (!PartyMinigameState.active()&&PartyMinigameState.game()==PartyMinigameState.Game.ROCK_PAPER_SCISSORS&&!PartyMinigameState.winner().isBlank()){
            addWide("BACK TO PARTY",cx-90,height-48,180,SharedPartyGame::open);add("CLOSE",width-82,12,()->Minecraft.getInstance().gui.setScreen(null));return;
        }
        if (!PartyMinigameState.active()) {
            if (!PartyGamesRelayClient.isConnected() || PartyGamesRelayClient.lobbyCode().isEmpty())
                add("CREATE PARTY", cx - 50, y + 42, () -> PartyGamesRelayClient.createLobby(Minecraft.getInstance().getUser().getName()));
            if (!PartyGamesRelayClient.isConnected() || PartyGamesRelayClient.isHost()) {
                addWide("HUNGER GAMES / BR", cx - 92, y - 30, 184, () -> start(PartyMinigameState.Game.HUNGER_GAMES));
                add("AMONG US", cx - 132, y + 2, () -> start(PartyMinigameState.Game.AMONG_US));
                add("HIDE & SEEK", cx - 44, y + 2, () -> start(PartyMinigameState.Game.HIDE_AND_SEEK));
                add("HOT POTATO", cx + 44, y + 2, () -> start(PartyMinigameState.Game.HOT_POTATO));
            }
        } else {
            PartyMinigameState.Game game = PartyMinigameState.game();
            int row = 0;
            switch (game) {
                case AMONG_US -> {
                    if (isRole("IMPOSTOR")) {
                        if (PartyMinigameState.soloTest()) addWide("KILL NEAREST (Q)", cx - 90, y, 180, () -> action("kill", nearestPracticeBot()));
                        add("SABOTAGE LIGHTS", cx - 90, y + 22, () -> action("sabotage", null));
                        if(PartyMinigameState.soloTest()){
                            add("BLIND PRACTICE BOT",cx-90,y+44,()->action("blind","practice-bot-1"));
                        }
                    } else {
                        if (PartyMinigameState.taskCount() == 0)
                            add("COMPLETE TASK", cx - 90, y, () -> action("task", null));
                        if (PartyMinigameState.lightsSabotaged())
                            add("REPAIR LIGHTS", cx + 110, y, () -> action("repair", null));
                    }
                    if (PartyMinigameState.meetingActive()) {
                        addWide("SKIP VOTE", cx + 5, y + 28, 100, () -> action("vote", "SKIP"));
                        if (PartyGamesRelayClient.isHost()||PartyMinigameState.soloTest())
                            addWide("END VOTING", cx + 5, y + 50, 100, () -> action("endmeeting", null));
                    } else {
                        add("CALL MEETING", cx + 5, y, () -> action("report", null));
                    }
                }
                case HIDE_AND_SEEK -> {
                    if(isRole("SEEKER")&&PartyMinigameState.soloTest())
                        add("TAG PRACTICE BOT",cx-90,y,()->action("tag","practice-bot"));
                    else if(isRole("HIDER"))
                        add("HIDE / UNHIDE", cx - 90, y, () -> action("hide", null));
                }
                case HOT_POTATO -> {
                    if (PartyMinigameState.localPlayerId().equals(PartyMinigameState.potatoHolder())) {
                        EditBox targetName = new EditBox(font, cx - 160, y - 30, 200, 22, Component.literal("Server player name"));
                        targetName.setMaxLength(16);
                        addRenderableWidget(targetName);
                        add("GIVE POTATO", cx + 45, y - 30, () -> {
                            String targetId = PartyMinigameState.playerIdForName(targetName.getValue());
                            if (!targetId.isBlank()) action("pass", targetId);
                        });
                    }
                }
                case ROCK_PAPER_SCISSORS -> {
                    int choiceWidth=Math.min(104,Math.max(68,(width-48)/3));
                    int gap=10,total=choiceWidth*3+gap*2,left=(width-total)/2,choiceY=Math.max(66,Math.min(height-100,height/2-15));
                    addChoice("ROCK",left,choiceY,choiceWidth,()->choose("ROCK"));
                    addChoice("PAPER",left+choiceWidth+gap,choiceY,choiceWidth,()->choose("PAPER"));
                    addChoice("SCISSORS",left+(choiceWidth+gap)*2,choiceY,choiceWidth,()->choose("SCISSORS"));
                }
            }
            if(PartyGamesRelayClient.isHost()||PartyMinigameState.soloTest())
                addWide("END GAME",cx-90,height-48,180,()->{PartyMinigameState.endByHost();Minecraft.getInstance().gui.setScreen(null);});
            else
                addWide("LEAVE GAME",cx-90,height-48,180,()->{PartyMinigameState.leaveGame();Minecraft.getInstance().gui.setScreen(null);});
            for (PartyMinigameState.PlayerState p : PartyMinigameState.players()) {
                if (!p.alive || p.id.equals(PartyMinigameState.localPlayerId())) continue;
                if (game == PartyMinigameState.Game.AMONG_US && PartyMinigameState.meetingActive())
                    add("VOTE " + p.name, cx - 90, y + 38 + row * 24, () -> action("vote", p.id));
                else if (game == PartyMinigameState.Game.HIDE_AND_SEEK && isRole("SEEKER") && "HIDER".equals(p.role))
                    add("TAG " + p.name, cx - 90, y + 38 + row * 24, () -> action("tag", p.id));
                else if (game == PartyMinigameState.Game.HOT_POTATO && PartyMinigameState.localPlayerId().equals(PartyMinigameState.potatoHolder()))
                    add("PASS TO " + p.name, cx - 90, y + 38 + row * 24, () -> action("pass", p.id));
                else if (game == PartyMinigameState.Game.AMONG_US && isRole("IMPOSTOR") && !PartyMinigameState.meetingActive()) {
                    add("KILL " + p.name, cx - 90, y + 38 + row * 24, () -> action("kill", p.id));
                    add("BLIND " + p.name, cx - 90, y + 58 + row * 24, () -> action("blind", p.id));
                    row++;
                }
                else continue;
                row++;
            }
        }
        if (PartyMinigameState.game() != PartyMinigameState.Game.HUNGER_GAMES)
            add("CLOSE", width - 82, 12, () -> Minecraft.getInstance().gui.setScreen(null));
    }

    private void add(String label, int x, int y, Runnable action) {
        if (this.width < 86 || this.height < 24) return;
        int safeX=Math.max(2,Math.min(this.width-84,x));
        int safeY=Math.max(2,Math.min(this.height-20,y));
        addRenderableWidget(Button.builder(Component.literal(label), b -> action.run())
            .bounds(safeX, safeY, 82, 18).build());
    }
    private void addChoice(String label,int x,int y,int buttonWidth,Runnable action){
        int safeX=Math.max(2,Math.min(this.width-buttonWidth-2,x));
        int safeY=Math.max(2,Math.min(this.height-68,y));
        addRenderableWidget(Button.builder(Component.literal(label),b->action.run()).bounds(safeX,safeY,buttonWidth,64).build());
    }

    private void addWide(String label, int x, int y, int width, Runnable action) {
        if (this.width < 6 || this.height < 24) return;
        int safeWidth=Math.max(1,Math.min(width,this.width-4));
        int safeX=Math.max(2,Math.min(this.width-safeWidth-2,x));
        int safeY=Math.max(2,Math.min(this.height-20,y));
        addRenderableWidget(Button.builder(Component.literal(label), b -> action.run())
            .bounds(safeX, safeY, safeWidth, 18).build());
    }

    @Override public void tick() {
        super.tick();
        String currentLobbyCode = PartyGamesRelayClient.lobbyCode();
        if (PartyMinigameState.active() != activeAtInit || !currentLobbyCode.equals(lobbyCodeAtInit))
            Minecraft.getInstance().gui.setScreen(new PartyMinigameScreen());
    }
    private void startBingo(PartyGamesGameState.Mode mode) {PartyGamesGameState.start(mode);Minecraft.getInstance().gui.setScreen(new PartyGamesGameScreen());}
    private void start(PartyMinigameState.Game game) {
        if(PartyGamesRelayClient.isConnected())PartyMinigameState.start(game,PartyGamesRelayClient.players());
        else PartyMinigameState.startSolo(game);
        // The round HUD (including the Potato Tag timer) belongs on the live game
        // screen, not underneath the minigame control menu.
        Minecraft.getInstance().gui.setScreen(null);
    }
    private void action(String action, String target) {
        PartyMinigameState.requestAction(action,target);
        Minecraft.getInstance().gui.setScreen(new PartyMinigameScreen());
    }
    private void choose(String choice) {
        PartyMinigameState.requestChoice(choice);
        Minecraft.getInstance().gui.setScreen(new PartyMinigameScreen());
    }
    private String nearestPracticeBot() {
        var client = Minecraft.getInstance();
        if (client.player == null) return "practice-bot-1";
        return PartyMinigameState.players().stream().filter(p -> p.id.startsWith("practice-bot-") && p.alive && "CREWMATE".equals(p.role))
            .min(java.util.Comparator.comparingDouble(p -> client.player.distanceToSqr(p.botX, p.botY, p.botZ)))
            .map(p -> p.id).orElse("practice-bot-1");
    }

    private boolean isRole(String role) {
        PartyMinigameState.PlayerState p = PartyMinigameState.player(PartyMinigameState.localPlayerId());
        return p != null && role.equals(p.role);
    }

    @Override public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        int cx = width / 2;
        if (PartyMinigameState.game()==PartyMinigameState.Game.ROCK_PAPER_SCISSORS&&(PartyMinigameState.active()||!PartyMinigameState.winner().isBlank())) {
            boolean active=PartyMinigameState.active();int pw=Math.min(width-14,354),left=cx-pw/2;
            graphics.fill(left,16,left+pw,59,0xe516132b);graphics.fill(left,16,left+pw,19,0xffffcf58);
            graphics.centeredText(font,Component.literal("ROCK • PAPER • SCISSORS"),cx,25,0xffffffff);
            var me=PartyMinigameState.player(PartyMinigameState.localPlayerId());
            String status=active?(me!=null&&!me.choice.isBlank()?"CHOICE LOCKED • WAITING":"CHOOSE YOUR MOVE • "+((PartyMinigameState.timer()+19)/20)+"s"):PartyMinigameState.winner();
            graphics.centeredText(font,Component.literal(font.plainSubstrByWidth(status,pw-6)),cx,40,active?0xffffcf58:0xff70ef98);
            if(active){int progress=Math.max(0,Math.min(pw-8,(pw-8)*PartyMinigameState.timer()/200));graphics.fill(left+4,53,left+pw-4,56,0xff403657);graphics.fill(left+4,53,left+4+progress,56,0xffffcf58);}
            super.extractRenderState(graphics,mouseX,mouseY,delta);
            for(var child:children())if(child instanceof Button b&&b.visible){
                String name=b.getMessage().getString();int x=b.getX(),y=b.getY(),w=b.getWidth(),h=b.getHeight();
                boolean hover=mouseX>=x&&mouseX<x+w&&mouseY>=y&&mouseY<y+h;
                var item=switch(name){case "ROCK"->net.minecraft.world.item.Items.COBBLESTONE;case "PAPER"->net.minecraft.world.item.Items.PAPER;case "SCISSORS"->net.minecraft.world.item.Items.SHEARS;default->null;};
                boolean choice=item!=null,locked=choice&&me!=null&&name.equals(me.choice);
                int colour=choice?switch(name){case "ROCK"->0xff586b86;case "PAPER"->0xff5c8a80;default->0xff8d5ba7;}:0xff383357;
                graphics.fill(x,y+3,x+w,y+h+3,0xcb100d1c);
                graphics.fill(x,y,x+w,y+h,hover||locked?0xffffcf58:colour);
                graphics.fill(x+2,y+2,x+w-2,y+h-2,choice?colour:0xff37334f);
                if(choice){
                    int size=Math.min(34,Math.min(w-10,h-25));
                    graphics.pose().pushMatrix();graphics.pose().translate(x+(w-size)/2f,y+5);graphics.pose().scale(size/16f,size/16f);graphics.item(new net.minecraft.world.item.ItemStack(item),0,0);graphics.pose().popMatrix();
                    graphics.fill(x+3,y+h-20,x+w-3,y+h-3,0xd918142b);
                    graphics.centeredText(font,Component.literal(locked?"LOCKED":name),x+w/2,y+h-15,0xffffffff);
                }else graphics.centeredText(font,Component.literal(font.plainSubstrByWidth(name,w-4)),x+w/2,y+(h-8)/2,0xffffffff);
            }
            return;
        }
        if (PartyMinigameState.game() != PartyMinigameState.Game.ROCK_PAPER_SCISSORS)
            graphics.fill(0, 0, width, height, 0xF0101728);
        graphics.centeredText(font, Component.literal("MINECRAFT PARTY GAMES"), cx, 24, 0xFFFFD84D);
        if (!PartyMinigameState.active()) {
            String lobbyMessage = !PartyGamesRelayClient.isConnected()
                ? "SOLO PRACTICE • SELECT ANY MINIGAME OR CLICK THE TOP-RIGHT HEAD 10 TIMES FOR HOT POTATO"
                : PartyGamesRelayClient.lobbyCode().isEmpty() ? "CREATE OR JOIN A PARTY"
                : PartyGamesRelayClient.isHost() ? "HOST: CHOOSE A MINIGAME" : "WAITING FOR THE PARTY HOST";
            graphics.centeredText(font, Component.literal(lobbyMessage), cx, 58, 0xFFFFFFFF);
            graphics.centeredText(font, Component.literal(PartyGamesRelayClient.status()), cx, 78, 0xFFB8C8FF);
            int podiumWidth = Math.min(300, width - 32);
            int podiumLeft = cx - podiumWidth / 2;
            int podiumTop = 104;
            graphics.fill(podiumLeft, podiumTop, podiumLeft + podiumWidth, podiumTop + 116, 0xDD171820);
            graphics.fill(podiumLeft, podiumTop, podiumLeft + podiumWidth, podiumTop + 4, 0xFFFFD84D);
            graphics.centeredText(font, Component.literal("WINNERS PODIUM"), cx, podiumTop + 14, 0xFFFFE45C);
            if(!PartyMinigameState.winner().isBlank())
                graphics.centeredText(font,Component.literal(PartyMinigameState.winnerDetails()),cx,podiumTop+34,0xFFFFFFFF);
            int stepWidth = Math.max(42, (podiumWidth - 32) / 3);
            int firstX = cx - stepWidth - 8;
            int secondX = cx - stepWidth / 2;
            int thirdX = cx + 8;
            graphics.fill(firstX, podiumTop + 56, firstX + stepWidth, podiumTop + 96, 0xFFB78B35);
            graphics.fill(secondX, podiumTop + 72, secondX + stepWidth, podiumTop + 96, 0xFF8D96A5);
            graphics.fill(thirdX, podiumTop + 82, thirdX + stepWidth, podiumTop + 96, 0xFF9A6848);
            graphics.centeredText(font, Component.literal("1ST"), firstX + stepWidth / 2, podiumTop + 66, 0xFFFFFFFF);
            graphics.centeredText(font, Component.literal("2ND"), secondX + stepWidth / 2, podiumTop + 78, 0xFFFFFFFF);
            graphics.centeredText(font, Component.literal("3RD"), thirdX + stepWidth / 2, podiumTop + 84, 0xFFFFFFFF);
        } else {
            graphics.centeredText(font, Component.literal(PartyMinigameState.game().name().replace('_',' ')), cx, 54, 0xFFFFD84D);
            graphics.centeredText(font, Component.literal(PartyMinigameState.status()), cx, 72, 0xFFFFFFFF);
            if (PartyMinigameState.game() == PartyMinigameState.Game.AMONG_US && PartyMinigameState.meetingActive())
                graphics.centeredText(font, Component.literal("MEETING • "+PartyMinigameState.meetingSeconds()+"s LEFT • VOTE OR SKIP"), cx, 132, 0xFFFF7777);
            else if (PartyMinigameState.game() == PartyMinigameState.Game.AMONG_US && PartyMinigameState.lightsSabotaged())
                graphics.centeredText(font, Component.literal("LIGHTS SABOTAGED • CREWMATES: REPAIR LIGHTS"), cx, 132, 0xFFFF5555);
            graphics.centeredText(font, Component.literal("TIME LEFT: " + (PartyMinigameState.timer() / 20) + "s"), cx, 90, 0xFFB8C8FF);
            PartyMinigameState.PlayerState me = PartyMinigameState.player(PartyMinigameState.localPlayerId());
            if (me != null) {
                String privateInfo = PartyMinigameState.game() == PartyMinigameState.Game.AMONG_US
                    ? "YOUR ROLE: " + me.role + " • TASKS: " + me.tasksDone + " • HEALTH: " + me.health + " • ITEM: " + me.item
                    : PartyMinigameState.game() == PartyMinigameState.Game.HIDE_AND_SEEK
                        ? "YOUR ROLE: " + me.role + " • HEALTH: " + me.health
                        : "HEALTH: " + me.health + " • ITEM: " + me.item;
                graphics.centeredText(font, Component.literal(privateInfo), cx, 112, 0xFFFFE45C);
                if (PartyMinigameState.game() == PartyMinigameState.Game.AMONG_US && !PartyMinigameState.meetingActive() && PartyMinigameState.taskCount() > 0)
                    graphics.centeredText(font, Component.literal("MAP TASKS: punch each glowing white block • use the arrow at the top to navigate"),
                        cx, 132, 0xFFB8F3CE);
            }
            int y = 150;
            for (PartyMinigameState.PlayerState p : PartyMinigameState.players()) {
                String[] suitColours={"RED","BLUE","GREEN","YELLOW","PURPLE","CYAN","ORANGE","PINK","LIME","MAGENTA","LIGHT BLUE","LIGHT GRAY","GRAY","BROWN","BLACK","WHITE"};
                String suit=PartyMinigameState.game()==PartyMinigameState.Game.AMONG_US
                    ? "  •  "+suitColours[Math.floorMod(p.woolColour,suitColours.length)] : "";
                String line = PartyMinigameState.game() == PartyMinigameState.Game.ROCK_PAPER_SCISSORS
                    ? p.name + "  •  SCORE " + p.score + "  •  " + (p.choice.isEmpty() ? "CHOOSING" : "LOCKED IN")
                    : (p.alive ? "● " : "✕ ") + p.name + suit + "  " + (p.alive ? "ALIVE" : "OUT")
                        + "  HP " + p.health
                        + (PartyMinigameState.game() == PartyMinigameState.Game.AMONG_US ? "  TASKS " + p.tasksDone : "")
                        + "  " + p.item;
                graphics.centeredText(font, Component.literal(line), cx, y, p.alive ? 0xFFFFFFFF : 0xFF888888);
                y += 16;
            }
            if (PartyMinigameState.game() == PartyMinigameState.Game.HOT_POTATO) {
                PartyMinigameState.PlayerState holderState = PartyMinigameState.player(PartyMinigameState.potatoHolder());
                String holder = holderState == null ? PartyGamesRelayClient.playerName(PartyMinigameState.potatoHolder()) : holderState.name;
                String caption = holder + " • " + PartyMinigameState.potatoSeconds() + "s";
                String holderUuid = PartyGamesRelayClient.players().stream()
                    .filter(player -> player.id().equals(PartyMinigameState.potatoHolder()))
                    .map(PartyGamesRelayClient.Player::uuid).findFirst().orElse(
                        PartyMinigameState.potatoHolder().startsWith("server:")
                            ? PartyMinigameState.potatoHolder().substring("server:".length()) : "");
                try {
                    PartyGamesMenuScreen.drawPlayerHead(graphics,
                        new PartyGamesRelayClient.Player(PartyMinigameState.potatoHolder(), holder, false, holderUuid),
                        cx - 12, 94);
                } catch (RuntimeException ignored) {
                    graphics.fill(cx - 12, 94, cx + 12, 118, 0xFF8B2028);
                    graphics.centeredText(font, Component.literal(holder.isEmpty() ? "?" : holder.substring(0, 1)),
                        cx, 99, 0xFFFFFFFF);
                }
                graphics.centeredText(font, Component.literal(caption), cx, 122, 0xFFFF7777);
                int barWidth = Math.min(280, width - 48);
                int left = cx - barWidth / 2;
                graphics.fill(left - 1, 142, left + barWidth + 1, 154, 0xFF171717);
                graphics.fill(left, 143, left + barWidth, 153, 0xFF4A1717);
                int remaining = Math.round(barWidth * PartyMinigameState.potatoProgress());
                if (remaining > 0) graphics.fill(left, 143, left + remaining, 153, 0xFFE12D35);
            }
            if (!PartyMinigameState.winner().isEmpty())
                graphics.centeredText(font, Component.literal(PartyMinigameState.winner()), cx, height - 48, 0xFFFFD84D);
            int logY = height - 105;
            for (String entry : PartyMinigameState.log()) {
                graphics.centeredText(font, Component.literal(entry), cx, logY, 0xFFB8C8FF);
                logY += 12;
            }
        }
        super.extractRenderState(graphics, mouseX, mouseY, delta);
    }

    @Override public boolean isPauseScreen() { return false; }
}
