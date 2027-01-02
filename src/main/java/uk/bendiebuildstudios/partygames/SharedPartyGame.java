package uk.bendiebuildstudios.partygames;

import com.google.gson.JsonObject;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** A game choice attached to the existing Bingo relay party, not the server party. */
final class SharedPartyGame {
    static final List<String> GAMES=List.of("british","american","arcade","image","hungergames","amongus","hidenseek","hotpotato","checkers","rockpaperscissors","murdermystery","memorybuilders","connectfour","tictactoe","memorymatch","drawguess","garticphone","npat","hangman","guesswho","partycards","buildguess","buildbattle","rhythm","ride","lava");
    private static String game="british",map="",lobby="";
    private static int ticks;
    static String canonical(String value){
        String s=value.toLowerCase(Locale.ROOT).replace("_","").replace("-","");
        return s.equals("categories")?"npat":s.equals("br")||s.equals("hg")?"hungergames":s.equals("bingo")?"british":s.equals("rps")?"rockpaperscissors":s.equals("rhythmride")||s.equals("beatsaber")?"ride":s.equals("keyboardwarrior")||s.equals("keyboardhero")?"rhythm":s.equals("floorislava")?"lava":s;
    }
    static String title(String s){return switch(canonical(s)){
        case "british"->"BRITISH BINGO";case "american"->"AMERICAN BINGO";case "arcade"->"ARCADE BINGO";case "image"->"IMAGE BINGO";
        case "hungergames"->"HUNGER GAMES / BR";case "amongus"->"AMONG US";case "hidenseek"->"HIDE AND SEEK";case "hotpotato"->"HOT POTATO";
        case "rockpaperscissors"->"ROCK PAPER SCISSORS";case "murdermystery"->"MURDER MYSTERY";case "memorybuilders"->"MEMORY BUILDERS";
        case "connectfour"->"CONNECT FOUR";case "tictactoe"->"TIC-TAC-TOE";case "memorymatch"->"MEMORY MATCH";
        case "drawguess"->"DRAW & GUESS";case "garticphone"->"GARTIC PHONE";case "hangman"->"HANGMAN";case "guesswho"->"GUESS WHO";case "npat"->"NPAT / CATEGORIES";case "partycards"->"PARTY CARDS";case "buildguess"->"BUILD & GUESS";case "buildbattle"->"BUILD BATTLE";case "rhythm"->"KEYBOARD WARRIOR";case "ride"->"RHYTHM RIDE";case "memoryfour"->"MEMORY FOUR";case "toystory"->"TOY STORY MANIA";case "lava"->"FLOOR IS LAVA";case "checkers"->"CHECKERS";default->s.replace('_',' ').replace('-',' ').toUpperCase(Locale.ROOT);};}
    static boolean host(){return !PartyGamesRelayClient.isConnected()||PartyGamesRelayClient.isHost();}
    static boolean busy(){return QuickDuelState.active()||PartyCheckersState.active()||PartyRhythm.active()||PartyRhythmRide.active()||PartyMemoryFour.active()||PartyToyMania.active()||PartyFloorLava.active()||PartyMinigameState.active()||MemoryBuilders.active()||BuildGuess.active()||BuildBattle.active()||PartyDrawingGames.active()||PartyGuessWho.active()||PartyHangman.active()||PartyNpat.active()||PartyFamilyCards.active()||PartyGamesGameState.active&&!PartyGamesGameState.won;}
    static String current(){
        if(PartyMinigameState.active()&&PartyMinigameState.game()!=null)return canonical(PartyMinigameState.game().name());
        if(MemoryBuilders.active())return "memorybuilders";
        if(BuildGuess.active())return "buildguess";
        if(BuildBattle.active())return "buildbattle";
        if(PartyDrawingGames.active())return PartyDrawingGames.game()==PartyDrawingGames.Game.GARTIC_PHONE?"garticphone":"drawguess";
        if(PartyNpat.active())return "npat";
        if(PartyGuessWho.active())return "guesswho";
        if(PartyHangman.active())return "hangman";
        if(PartyFamilyCards.active())return "partycards";
        if(PartyRhythm.active())return "rhythm";
        if(PartyRhythmRide.active())return "ride";
        if(PartyMemoryFour.active())return "memoryfour";
        if(PartyToyMania.active())return "toystory";
        if(PartyFloorLava.active())return "lava";
        if(PartyCheckersState.active())return "checkers";
        if(QuickDuelState.active()&&QuickDuelState.game()!=null)return canonical(PartyTabletopPolicy.id(QuickDuelState.game()));
        if(PartyGamesGameState.active&&!PartyGamesGameState.won)return switch(PartyGamesGameState.mode){case BRITISH_90->"british";case AMERICAN_75->"american";case ARCADE_4X4->"arcade";case IMAGE_5X5->"image";};
        return game;
    }
    static boolean bingoLobby(){return List.of("british","american","arcade","image").contains(current());}
    static String caption(){return title(current());}
    static boolean choose(String value,String arena){
        String id=canonical(value);if(!host()||!GAMES.contains(id)||busy())return false;
        game=id;map=arena==null?"":arena;publish();return true;
    }
    /** Selection is a lobby preference, not a new party. Guests never override the host. */
    static boolean selectForOpen(String value){
        String id=canonical(value);
        if(!GAMES.contains(id)||!host()||busy())return false;
        return id.equals(game)||choose(id,"");
    }
    static void openFor(String value){selectForOpen(value);open();}
    static void noteGame(String value,String arena){if(!host()||!GAMES.contains(canonical(value)))return;game=canonical(value);map=arena==null?"":arena;publish();}
    private static void publish(){
        if(!PartyGamesRelayClient.isHost())return;
        var data=new JsonObject();data.addProperty("game",game);data.addProperty("map",map);data.add("launchers",GameLaunchers.snapshot());PartyGamesRelayClient.publishPartyGame(data);
    }
    static void tick(){
        String code=PartyGamesRelayClient.lobbyCode();if(!Objects.equals(code,lobby)){lobby=code;ticks=0;GameLaunchers.clearRemote();}
        if(PartyGamesRelayClient.isHost()&&++ticks>=40){ticks=0;publish();}
    }
    static void receive(JsonObject data){
        if(host())return;
        try{String id=canonical(data.get("game").getAsString());if(!GAMES.contains(id))return;game=id;map=data.has("map")?data.get("map").getAsString():"";if(data.has("launchers"))GameLaunchers.receive(data.getAsJsonArray("launchers"));}catch(RuntimeException ignored){}
    }
    static String memberName(PartyGamesRelayClient.Player member){
        var mc=Minecraft.getInstance();
        if(mc.player!=null&&mc.player.getUUID().toString().equals(member.uuid()))return mc.player.getGameProfile().name();
        if(mc.getConnection()!=null){var info=mc.getConnection().getOnlinePlayers().stream().filter(p->p.getProfile().id().toString().equals(member.uuid())).findFirst().orElse(null);if(info!=null)return info.getProfile().name();}
        return member.name();
    }
    static List<PartyServerLobby.Member> roster(){
        List<PartyServerLobby.Member> result=new ArrayList<>();var mc=Minecraft.getInstance();
        if(PartyGamesRelayClient.isConnected())for(var p:PartyGamesRelayClient.players()){
            UUID id=null;try{id=UUID.fromString(p.uuid());}catch(RuntimeException ignored){}
            result.add(new PartyServerLobby.Member(memberName(p),id,p.host(),p.id().equals(PartyGamesRelayClient.playerId())));
        }
        if(result.isEmpty()&&mc.player!=null)result.add(new PartyServerLobby.Member(mc.player.getGameProfile().name(),mc.player.getUUID(),true,true));
        result.sort(Comparator.comparingInt(m->m.local()?0:m.leader()?1:2));return List.copyOf(result);
    }
    static void open(){
        var mc=Minecraft.getInstance();
        if(PartyMinigameState.active()&&PartyMinigameState.game()==PartyMinigameState.Game.HUNGER_GAMES&&!PartyMinigameState.hungerTraining()){mc.gui.setScreen(new PartyServerLobbyScreen(true));return;}
        if(HungerPublicLobby.active()){HungerPublicLobby.openScreen();return;}
        if(bingoLobby()){PartyGamesMenuScreen.openSeatedParty();return;}
        mc.gui.setScreen(new PartyServerLobbyScreen(false,true));
    }
    static void picker(){if(!host()){open();return;}Minecraft.getInstance().gui.setScreen(new Picker());}
    static void launchNpc(String mode,String arena){
        if(host()&&!busy()){
            choose(mode,arena);
            if(!PartyGamesRelayClient.isConnected())PartyGamesRelayClient.createLobby(Minecraft.getInstance().getUser().getName());
        }
        open();
    }
    static void play(){
        if(!host()||busy()){var p=Minecraft.getInstance().player;if(p!=null)p.sendSystemMessage(Component.literal("§eThe host can start a new game after the current round ends."));return;}
        var mc=Minecraft.getInstance();
        switch(game){
            case "hungergames"->HungerPublicLobby.openScreen();
            case "british"->PartyGamesMenuScreen.startBingoMode(PartyGamesGameState.Mode.BRITISH_90);
            case "american"->PartyGamesMenuScreen.startBingoMode(PartyGamesGameState.Mode.AMERICAN_75);
            case "arcade"->PartyGamesMenuScreen.startBingoMode(PartyGamesGameState.Mode.ARCADE_4X4);
            case "image"->PartyGamesImageVoteScreen.openHostVote();
            case "checkers"->{if(PartyGamesRelayClient.hasPartyMembership())PartyCheckersScreen.openInvitations();else{PartyCheckersState.startSolo();PartyCheckersScreen.open();}}
            case "memorybuilders"->{if(!map.isBlank()&&MemoryBuilders.startNamed(map)){mc.gui.setScreen(null);}else MemoryBuilders.open();}
            case "rockpaperscissors"->QuickDuelScreen.open(QuickDuelState.Game.ROCK_PAPER_SCISSORS);
            case "connectfour"->QuickDuelScreen.open(QuickDuelState.Game.CONNECT_FOUR);
            case "tictactoe"->QuickDuelScreen.open(QuickDuelState.Game.TIC_TAC_TOE);
            case "memorymatch"->QuickDuelScreen.open(QuickDuelState.Game.MEMORY_MATCH);
            case "drawguess"->PartyDrawingGames.open(PartyDrawingGames.Game.DRAW_GUESS);
            case "garticphone"->PartyDrawingGames.open(PartyDrawingGames.Game.GARTIC_PHONE);
            case "npat"->PartyNpat.open();
            case "hangman"->PartyHangman.open();
            case "guesswho"->PartyGuessWho.open();
            case "partycards"->PartyFamilyCards.open();
            case "rhythm"->PartyRhythm.open();
            case "ride"->PartyRhythmRide.open();
            case "lava"->PartyFloorLava.open();
            case "buildguess"->{if(!map.isBlank()&&BuildGuess.startNamed(map))mc.gui.setScreen(null);else BuildGuess.open();}
            case "buildbattle"->{if(!map.isBlank()&&BuildBattle.startNamed(map))mc.gui.setScreen(null);else BuildBattle.open();}
            default->{var mode=switch(game){case "hungergames"->PartyMinigameState.Game.HUNGER_GAMES;case "amongus"->PartyMinigameState.Game.AMONG_US;case "hidenseek"->PartyMinigameState.Game.HIDE_AND_SEEK;case "hotpotato"->PartyMinigameState.Game.HOT_POTATO;default->PartyMinigameState.Game.MURDER_MYSTERY;};
                if(map.isBlank()){if(!PartyMinigameMapScreen.startNpcVote(mode))PartyMinigameMapScreen.openPlay(mode);}else PartyGamesMenuScreen.startMinigameWithMap(mode,map);}
        }
    }
    private static final class Picker extends Screen{
        private int page;
        Picker(){super(Component.literal("Choose party game"));}
        private int per(){return 2*Math.max(1,Math.min(6,(height-97)/23));}
        private void refresh(){clearWidgets();init();}
        @Override public boolean mouseScrolled(double mx,double my,double sx,double sy){if(sy!=0){int next=MenuWheel.page(page,Math.max(1,(GAMES.size()+per()-1)/per()),sy);if(next!=page){page=next;refresh();}return true;}return super.mouseScrolled(mx,my,sx,sy);}
        @Override protected void init(){int cols=2,w=Math.max(75,Math.min(210,(width-32)/2)),h=23,per=per(),pages=Math.max(1,(GAMES.size()+per-1)/per);
            page=Math.max(0,Math.min(page,pages-1));
            for(int i=0;i<per&&page*per+i<GAMES.size();i++){String id=GAMES.get(page*per+i);addRenderableWidget(Button.builder(Component.literal((id.equals(game)?"✓ ":"")+title(id)),button->{if(choose(id,""))open();}).bounds(width/2-w+(i%cols)*w+2,45+i/cols*h,w-4,h-3).build());}
            if(pages>1){
                addRenderableWidget(Button.builder(Component.literal("Previous"),b->{page--;refresh();}).bounds(10,height-49,70,20).build());
                addRenderableWidget(Button.builder(Component.literal("Next"),b->{page++;refresh();}).bounds(width-80,height-49,70,20).build());
            }
            addRenderableWidget(Button.builder(Component.literal("Back to party"),b->open()).bounds(width/2-65,height-27,130,21).build());
        }
        @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float d){g.fill(0,0,width,height,0xff16132b);g.centeredText(font,Component.literal("CHOOSE YOUR PARTY GAME"),width/2,14,0xffffcf58);g.centeredText(font,Component.literal("Same party code • host chooses the next game"),width/2,29,0xffffffff);g.centeredText(font,Component.literal((page+1)+"/"+Math.max(1,(GAMES.size()+per()-1)/per())),width/2,height-44,0xffffcf58);super.extractRenderState(g,mx,my,d);}
        @Override public boolean isPauseScreen(){return false;}
    }
}
