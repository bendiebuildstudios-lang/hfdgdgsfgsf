#!/usr/bin/env bash
set -euo pipefail
DIR=$(mktemp -d)
trap 'rm -rf "$DIR"' EXIT
P="$DIR/uk/bendiebuildstudios/partygames"
mkdir -p "$P"
cp src/main/java/uk/bendiebuildstudios/partygames/PartyCheckersState.java "$P/"
cat > "$P/PartyGamesRelayClient.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
import java.util.List;
final class PartyGamesRelayClient {
  record Player(boolean host,String id){}
  static List<Player> players(){return List.of();}
  static boolean isConnected(){return false;}
  static boolean isHost(){return false;}
  static String playerId(){return "";}
  static void publishCheckersSnapshot(String value){}
  static void sendCheckersAction(String value){}
}
JAVA
cat > "$P/SharedPartyGame.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
final class SharedPartyGame {static void noteGame(String game,String map){}}
JAVA
cat > "$P/CheckersSmoke.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
import java.lang.reflect.Field;
import java.util.Arrays;
final class CheckersSmoke {
  static void set(String name,Object value)throws Exception{
    Field field=PartyCheckersState.class.getDeclaredField(name);
    field.setAccessible(true);field.set(null,value);
  }
  static void ensure(boolean value,String message){if(!value)throw new AssertionError(message);}
  static char[] empty(){char[] board=new char[64];Arrays.fill(board,'.');return board;}
  public static void main(String[] args)throws Exception{
    PartyCheckersState.startSolo();
    char[] b=empty();b[42]='r';b[46]='r';b[33]='b';
    set("board",b);
    ensure(PartyCheckersState.canMove(42,24),"legal capture");
    ensure(PartyCheckersState.canSelect(46),"capture is optional");
    ensure(PartyCheckersState.canMove(42,35),"ordinary diagonal allowed with capture available");
    b[42]='R';
    ensure(PartyCheckersState.canMove(42,51),"king can choose a safe backward diagonal");
    b[24]='b';
    ensure(!PartyCheckersState.canMove(42,24),"blocked landing");
    PartyCheckersState.startSolo();
    b=empty();b[8]='b';b[17]='r';b[35]='r';b[56]='r';
    set("board",b);set("redTurn",false);
    PartyCheckersState.tick();
    var first=PartyCheckersState.botMotion();
    ensure(first!=null&&first.from()==8&&first.to()==26,"first jump queued");
    ensure(PartyCheckersState.pieceAt(17).equals("r"),"captured piece stays until landing");
    set("botMoveStarted",0L);PartyCheckersState.tick();
    ensure(PartyCheckersState.pieceAt(17).equals(".")&&PartyCheckersState.pieceAt(35).equals("r"),"only one capture committed");
    ensure(PartyCheckersState.chain()==26&&PartyCheckersState.botMotion()==null,"second jump waits");
    ensure(PartyCheckersState.recentOpponent(8)&&PartyCheckersState.recentOpponent(26),"opponent move highlighted");
    set("lastFrom",56);set("lastTo",56);
    ensure(!PartyCheckersState.recentOpponent(56),"own move must not be highlighted");
    set("botReadyAt",0L);PartyCheckersState.tick();
    var second=PartyCheckersState.botMotion();
    ensure(second!=null&&second.from()==26&&second.to()==44,"same piece continues chain");
    set("botMoveStarted",0L);PartyCheckersState.tick();
    ensure(PartyCheckersState.pieceAt(35).equals(".")&&PartyCheckersState.pieceAt(44).equals("b")&&PartyCheckersState.chain()==-1,"second jump completed");
    System.out.println("Checkers smoke tests passed");
  }
}
JAVA
javac -d "$DIR" "$P/"*.java
java -cp "$DIR" uk.bendiebuildstudios.partygames.CheckersSmoke
