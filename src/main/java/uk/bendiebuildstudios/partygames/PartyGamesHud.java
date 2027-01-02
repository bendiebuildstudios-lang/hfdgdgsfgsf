package uk.bendiebuildstudios.partygames;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

public final class PartyGamesHud implements HudElement {
    private static final MenuIcons WALLET_ICONS=new MenuIcons();
    static void drawWallet(GuiGraphicsExtractor graphics,int right,int top){
        var client=Minecraft.getInstance();
        if(client.player==null)return;
        var coin=WALLET_ICONS.stack("coin");
        String amount=coin.isEmpty()?"Bingold: "+CosmeticProfile.bingold():Integer.toString(CosmeticProfile.bingold());
        int left=right-client.font.width(amount)-12-(coin.isEmpty()?0:19);
        graphics.fill(left,top,right,top+20,0xCC171321);
        if(!coin.isEmpty())graphics.item(coin,left+5,top+2);
        int textLeft=left+6+(coin.isEmpty()?0:19);
        graphics.text(client.font,Component.literal(amount),textLeft,top+6,0xFFFFD84D);
    }
    private static void renderRockPaperScissors(GuiGraphicsExtractor graphics) {
        Minecraft client=Minecraft.getInstance();
        int width=graphics.guiWidth(),height=graphics.guiHeight(),centre=width/2;
        graphics.centeredText(client.font,Component.literal("ROCK PAPER SCISSORS"),centre,16,0xFFFFFFFF);
        if(PartyMinigameState.active()){
            graphics.centeredText(client.font,Component.literal("TIME LEFT: "+(PartyMinigameState.timer()/20)+"s"),centre,34,0xFFFFD84D);
            graphics.centeredText(client.font,Component.literal("Choose in chat: /rps rock  •  /rps paper  •  /rps scissors"),centre,54,0xFFFFFFFF);
            int gap=10,boxW=Math.min(124,(width-48-2*gap)/3),boxH=58,total=boxW*3+gap*2,left=(width-total)/2,top=height-105;
            String[] labels={"ROCK","PAPER","SCISSORS"};
            int[] colours={0xFF7C8795,0xFF4A9A72,0xFF8D6AB4};
            for(int i=0;i<3;i++){
                int x=left+i*(boxW+gap);
                graphics.fill(x,top,x+boxW,top+boxH,0xDD111827);
                graphics.fill(x,top,x+boxW,top+4,colours[i]);
                graphics.centeredText(client.font,Component.literal(labels[i]),x+boxW/2,top+23,0xFFFFFFFF);
            }
        }else{
            graphics.fill(centre-145,height/2-34,centre+145,height/2+34,0xDD111827);
            graphics.centeredText(client.font,Component.literal(PartyMinigameState.winner()),centre,height/2-5,0xFFFFD84D);
        }
    }

    /** Compact persistent status; the list reflects actual active sessions, including simultaneous games. */
    private static void renderNowPlaying(GuiGraphicsExtractor g){
        var c=Minecraft.getInstance();if(c.player==null)return;
        var games=new java.util.LinkedHashSet<String>();
        if(PartyGamesGameState.active)games.add(switch(PartyGamesGameState.mode){
            case AMERICAN_75->"American Bingo";case BRITISH_90->"British Bingo";case IMAGE_5X5->"Image Bingo";case ARCADE_4X4->"Arcade Bingo";});
        if(PartyMinigameState.active())games.add(switch(PartyMinigameState.game()){
            case MURDER_MYSTERY->"Murder Mystery";case AMONG_US->"Among Us";case HIDE_AND_SEEK->"Hide & Seek";
            case HOT_POTATO->"Hot Potato";case HUNGER_GAMES->"Hunger Games / BR";case ROCK_PAPER_SCISSORS->"Rock Paper Scissors";});
        if(MemoryBuilders.active())games.add("Memory Builders");
        if(BuildGuess.active())games.add("Build & Guess");
        if(PartyRhythm.active())games.add("Keyboard Warrior");
        if(PartyRhythmRide.active())games.add("Rhythm Ride");
        if(PartyCheckersState.active())games.add("Checkers");
        if(QuickDuelState.active())games.add(switch(QuickDuelState.game()){
            case CONNECT_FOUR->"Connect Four";case TIC_TAC_TOE->"Tic-Tac-Toe";case ROCK_PAPER_SCISSORS->"Rock Paper Scissors";case MEMORY_MATCH->"Memory Match";});
        if(PartyMemoryFour.active())games.add("Memory Four");
        if(PartyDrawingGames.active())games.add(PartyDrawingGames.game()==PartyDrawingGames.Game.GARTIC_PHONE?"Gartic Phone":"Draw & Guess");
        if(PartyHangman.active())games.add("Hangman");
        if(PartyFamilyCards.active())games.add("Party Cards");
        if(games.isEmpty())return;
        int maxWidth=Math.max(40,Math.min(150,g.guiWidth()/3)),x=6,y=5;
        int w=Math.min(maxWidth,Math.max(c.font.width("NOW PLAYING"),games.stream().mapToInt(c.font::width).max().orElse(0))+12);
        g.fill(x,y,x+w,y+14+11*games.size(),0xB5121824);
        g.text(c.font,Component.literal("NOW PLAYING"),x+5,y+3,0xFFFFD84D);
        int line=y+15;for(var name:games){g.text(c.font,Component.literal(c.font.plainSubstrByWidth(name,w-10)),x+5,line,0xFFFFFFFF);line+=11;}
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, net.minecraft.client.DeltaTracker deltaTracker) {
        Minecraft walletClient = Minecraft.getInstance();
        PartyParade.storyHud(graphics);
        if (walletClient.player != null) {
            boolean compact=PartyBingoPopout.enabled()&&PartyGamesGameState.active;
            int right=compact?graphics.guiWidth()-81:graphics.guiWidth()-6;
            drawWallet(graphics,right,5);
        }
        renderNowPlaying(graphics);
        ModelClipboard.hud(graphics);
        TowerSurveyEditor.hud(graphics);
        PartyRideRecorder.hud(graphics);
        PartyPlunderHud.render(graphics);
        PartyRewardService.render(graphics);
        if(walletClient.gui.screen()==null){PartyCheckersPopout.render(graphics);QuickDuelPopout.render(graphics);PartyFamilyCardPopout.render(graphics);}
        if (PartyMinigameState.game() == PartyMinigameState.Game.ROCK_PAPER_SCISSORS
            && (PartyMinigameState.active() || PartyMinigameState.resultVisible())) {
            if(!PartyGamesClient.gameScreenMinimized())renderRockPaperScissors(graphics);
            return;
        }
        if (!PartyGamesGameState.active) return;
        Minecraft client = Minecraft.getInstance();
        int width = graphics.guiWidth();
        int centre = width / 2;
        if (!PartyBingoPopout.hideEntireGui() && !PartyBingoPopout.enabled() && PartyBingoPopout.mainPlayersVisible()) PartyGamesGameScreen.drawPartyHeads(graphics, width,30);
        if (!(client.gui.screen() instanceof PartyGamesGameScreen)&&!(client.gui.screen() instanceof net.minecraft.client.gui.screens.ChatScreen)) PartyBingoPopout.render(graphics);
        int max = PartyGamesGameState.maximumCalls();
        int calls = PartyGamesGameState.called.size();
        int barWidth = 182;
        int left = centre - barWidth / 2;
        int top = 12;

        if(!PartyBingoPopout.hideEntireGui()&&!PartyBingoPopout.hideRecentCalls()&&!PartyBingoPopout.enabled()){
            // Keep the five most recent calls visible when F8 hides the full board.
            var recent = PartyGamesGameState.recentCalls();
            int boxW = 28;
            int gap = 5;
            int stripW = boxW * 5 + gap * 4;
            int stripLeft = centre - stripW / 2;
            graphics.fill(stripLeft - 7, top + 24, stripLeft + stripW + 7, top + 55, 0xAA101318);
            for (int i = 0; i < 5; i++) {
                int x = stripLeft + i * (boxW + gap);
                graphics.fill(x, top + 29, x + boxW, top + 50, 0xFF111318);
            }
            int firstSlot = 5 - recent.size();
            for (int i = 0; i < recent.size(); i++) {
                int x = stripLeft + (firstSlot + i) * (boxW + gap);
                int recentValue = recent.get(i);
                int recentColour = CosmeticProfile.hud();
                int recentTextColour = 0xFFFFFFFF;
                if (PartyGamesGameState.mode == PartyGamesGameState.Mode.ARCADE_4X4) {
                    int colourIndex = Math.min(3, Math.max(0, (recentValue - 1) / 20));
                    int[] arcadeColours = {0xFFFF5555, 0xFFFFFF55, 0xFF5599FF, 0xFFFFFFFF};
                    recentColour = arcadeColours[colourIndex];
                    recentTextColour = colourIndex == 1 || colourIndex == 3 ? 0xFF17202A : 0xFFFFFFFF;
                }
                graphics.fill(x + 1, top + 30, x + boxW - 1, top + 49, recentColour);
                if (PartyGamesGameState.mode == PartyGamesGameState.Mode.IMAGE_5X5) {
                    ParkItems.draw(graphics,recentValue,
                        x + 2, top + 30, x + boxW - 2, top + 49, 0.0F, 1.0F, 0.0F, 1.0F);
                } else {
                    graphics.centeredText(client.font, Component.literal(Integer.toString(recentValue)),
                        x + boxW / 2, top + 35, recentTextColour);
                }
            }
    
    
        }
        if(!PartyBingoPopout.hideEntireGui()&&!PartyBingoPopout.hideCountdown()&&!PartyBingoPopout.enabled()){
            // Countdown bar drains from full to empty between automatic calls.
            graphics.fill(left - 1, top - 1, left + barWidth + 1, top + 11, 0xFF202020);
            graphics.fill(left, top, left + barWidth, top + 10, 0xFF353535);
            float remaining = PartyGamesGameState.callTimerProgress();
            int fillWidth = Math.round(barWidth * remaining);
            if (fillWidth > 0) graphics.fill(left, top, left + fillWidth, top + 10, 0xFF36C96B);
    
            String title = calls == 0 ? "BINGO • First call in " :
                "BINGO • Next number in ";
            int seconds = (PartyGamesGameState.ticksUntilNextCall() + 19) / 20;
            if (PartyGamesGameState.mode == PartyGamesGameState.Mode.AMERICAN_75) seconds = Math.min(10, seconds);
            graphics.centeredText(client.font, Component.literal(title + seconds + "s"), centre, top + 13, 0xFFFFFFFF);
    
    
        }

        if (PartyGamesGameState.winTicks > 0) {
            int height = graphics.guiHeight();
            graphics.fill(centre - 150, height / 2 - 38, centre + 150, height / 2 + 42, 0xCC101010);
            graphics.pose().pushMatrix();
            graphics.pose().scale(3.0F, 3.0F);
            graphics.centeredText(client.font, Component.literal("BINGO!"), centre / 3, (height / 2 - 18) / 3, 0xFFFFFF00);
            graphics.pose().popMatrix();
            graphics.centeredText(client.font, Component.literal("MINECRAFT PARTY GAMES"), centre, height / 2 + 22, 0xFFFFFFFF);
        }
    }
}
