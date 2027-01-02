package uk.bendiebuildstudios.partygames;
import java.nio.file.Files;
import java.nio.file.Path;
public final class MenuGameSearchSmoke {
    private static void need(boolean value,String message){if(!value)throw new AssertionError(message);}
    public static void main(String[] args)throws Exception{
        need(MenuGameSearch.matches("hungergames","HUNGER GAMES / BR","battle royale"),"HG alias");
        need(MenuGameSearch.matches("ride","RHYTHM RIDE","BEATSABER"),"compact alias");
        need(MenuGameSearch.matches("tictactoe","TIC-TAC-TOE","tic tac"),"punctuation");
        need(MenuGameSearch.matches("checkers","CHECKERS","draughts"),"tabletop alias");
        need(MenuGameSearch.matches("memoryfour","MEMORY FOUR","memory 4"),"numeric alias");
        need(MenuGameSearch.matches("hotpotato","HOT POTATO","TNT TAG"),"TNT alias");
        need(!MenuGameSearch.matches("rhythm","KEYBOARD WARRIOR","beat saber"),"Separate rhythm games");
        need(!MenuGameSearch.matches("amongus","AMONG US","minecraft bingo"),"No unrelated result");
        need(MenuGameSearch.matches("amongus","AMONG US",""),"Empty search unchanged");
        String ui=Files.readString(Path.of("src/main/java/uk/bendiebuildstudios/partygames/PartyGamesMenuScreen.java"));
        for(String marker:new String[]{"minigameSearch.setResponder","minigamePage=0;wheelChange=null;zones.clear()","MenuGameSearch.matches(value,title,minigameQuery)","super.extractRenderState(graphics,mouseX,mouseY,delta)","minigameSearch.getWidth()","MenuWheel.page(wheelIndex,wheelCount,sy)","searching||!tabletop.contains(value)"})need(ui.contains(marker),marker);
        System.out.println("Game search aliases and menu integration passed.");
    }
}
