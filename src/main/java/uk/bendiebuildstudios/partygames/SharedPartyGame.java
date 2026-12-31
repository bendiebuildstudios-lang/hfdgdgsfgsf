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
    static final List<String> GAMES=List.of("british","american","arcade","image","hungergames","amongus","hidenseek","hotpotato","checkers","rockpaperscissors","murdermystery","memorybuilders");
    private static String game="british",map="",lobby="";
    private static int ticks;
    static String canonical(String value){
        String s=value.toLowerCase(Locale.ROOT).replace("_","").replace("-","");
        return s.equals("br")||s.equals("hg")?"hungergames":s.equals("bingo")?"british":s;
    }
    static String title(String s){return switch(canonical(s)){
        case "british"->"BRITISH BINGO";case "american"->"AMERICAN BINGO";case "arcade"->"ARCADE BINGO";case "image"->"IMAGE BINGO";
        case "hungergames"->"HUNGER GAMES / BR";case "amongus"->"AMONG US";case "hidenseek"->"HIDE AND SEEK";case "hotpotato"->"HOT POTATO";
        case "rockpaperscissors"->"ROCK PAPER SCISSORS";case "murdermystery"->"MURDER MYSTERY";case "memorybuilders"->"MEMORY BUILDERS";default->"CHECKERS";};}
    static boolean host(){return !PartyGamesRelayClient.isConnected()||PartyGamesRelayClient.isHost();}
    static boolean busy(){return PartyMinigameState.active()||MemoryBuilders.active()||PartyCheckersState.active()||PartyGamesGameState.active&&!PartyGamesGameState.won;}
    static String current(){
        if(PartyMinigameState.active()&&PartyMinigameState.game()!=null)return canonical(PartyMinigameState.game().name());
        if(MemoryBuilders.active())return "memorybuilders";
        if(PartyCheckersState.active())return "checkers";
        if(PartyGamesGameState.active&&!PartyGamesGameState.won)return switch(PartyGamesGameState.mode){case BRITISH_90->"british";case AMERICAN_75->"american";case ARCADE_4X4->"arcade";case IMAGE_5X5->"image";};
        return game;
    }
    static boolean bingoLobby(){return List.of("british","american","arcade","image").contains(current());}
    static String caption(){return title(current());}
    static boolean choose(String value,String arena){
        String id=canonical(value);if(!host()||!GAMES.contains(id)||busy())return false;
        game=id;map=arena==null?"":arena;publish();return true;
    }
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
            case "british"->PartyGamesMenuScreen.startBingoMode(PartyGamesGameState.Mode.BRITISH_90);
            case "american"->PartyGamesMenuScreen.startBingoMode(PartyGamesGameState.Mode.AMERICAN_75);
            case "arcade"->PartyGamesMenuScreen.startBingoMode(PartyGamesGameState.Mode.ARCADE_4X4);
            case "image"->PartyGamesImageVoteScreen.openHostVote();
            case "checkers"->{if(PartyGamesRelayClient.hasPartyMembership())PartyCheckersScreen.openInvitations();else{PartyCheckersState.startSolo();PartyCheckersScreen.open();}}
            case "memorybuilders"->{if(!map.isBlank()&&MemoryBuilders.startNamed(map)){mc.gui.setScreen(null);}else MemoryBuilders.open();}
            case "rockpaperscissors"->PartyGamesMenuScreen.startPartyMode(PartyMinigameState.Game.ROCK_PAPER_SCISSORS);
            default->{var mode=switch(game){case "hungergames"->PartyMinigameState.Game.HUNGER_GAMES;case "amongus"->PartyMinigameState.Game.AMONG_US;case "hidenseek"->PartyMinigameState.Game.HIDE_AND_SEEK;case "hotpotato"->PartyMinigameState.Game.HOT_POTATO;default->PartyMinigameState.Game.MURDER_MYSTERY;};
                if(map.isBlank())PartyMinigameMapScreen.openPlay(mode);else PartyGamesMenuScreen.startMinigameWithMap(mode,map);}
        }
    }
    private static final class Picker extends Screen{
        Picker(){super(Component.literal("Choose party game"));}
        @Override protected void init(){int cols=2,w=Math.max(75,Math.min(210,(width-32)/2)),h=Math.max(17,Math.min(27,(height-77)/6));
            for(int i=0;i<GAMES.size();i++){String id=GAMES.get(i);addRenderableWidget(Button.builder(Component.literal((id.equals(game)?"✓ ":"")+title(id)),button->{if(choose(id,""))open();}).bounds(width/2-w+(i%cols)*w+2,45+i/cols*h,w-4,h-3).build());}
            addRenderableWidget(Button.builder(Component.literal("Back to party"),b->open()).bounds(width/2-65,height-27,130,21).build());
        }
        @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float d){g.fill(0,0,width,height,0xff16132b);g.centeredText(font,Component.literal("CHOOSE YOUR PARTY GAME"),width/2,14,0xffffcf58);g.centeredText(font,Component.literal("Same party code • host chooses the next game"),width/2,29,0xffffffff);super.extractRenderState(g,mx,my,d);}
        @Override public boolean isPauseScreen(){return false;}
    }
}
