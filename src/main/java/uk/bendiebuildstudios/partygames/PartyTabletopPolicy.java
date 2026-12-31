package uk.bendiebuildstudios.partygames;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
/** Tabletop games share one slot, independently of Bingo and active world games. */
final class PartyTabletopPolicy{
 private PartyTabletopPolicy(){}
 private static String current(){
  if(PartyCheckersState.active())return "checkers";
  if(QuickDuelState.active())return switch(QuickDuelState.game()){case CONNECT_FOUR->"connectfour";case TIC_TAC_TOE->"tictactoe";case MEMORY_MATCH->"memorymatch";case ROCK_PAPER_SCISSORS->"rps";};
  if(PartyMemoryFour.tabletopActive())return "memoryfour";
  return "";
 }
 static boolean allow(String requested){
  if(!WorldGameExclusivity.allowOther())return false;
  String active=current();
  if(!active.isBlank()&&!active.equals(requested)){
   var p=Minecraft.getInstance().player;if(p!=null)p.sendSystemMessage(Component.literal("§cLeave your current tabletop game ("+active+") first: /"+active+(active.equals("memoryfour")?" stop":" leave")+"."));
   return false;
  }
  if(!requested.equals("checkers")&&!PartyCheckersState.active()&&PartyCheckersState.hasMatch())PartyCheckersState.stop();
  if(!requested.equals("memoryfour"))PartyMemoryFour.closeFinishedTabletop();
  if(!QuickDuelState.active()&&QuickDuelState.hasMatch()){
   String currentQuick=switch(QuickDuelState.game()){case CONNECT_FOUR->"connectfour";case TIC_TAC_TOE->"tictactoe";case MEMORY_MATCH->"memorymatch";case ROCK_PAPER_SCISSORS->"rps";};
   if(!requested.equals(currentQuick))QuickDuelState.stop();
  }
  return true;
 }
 static String id(QuickDuelState.Game game){return switch(game){case CONNECT_FOUR->"connectfour";case TIC_TAC_TOE->"tictactoe";case MEMORY_MATCH->"memorymatch";case ROCK_PAPER_SCISSORS->"rps";};}
}
