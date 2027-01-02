#!/usr/bin/env bash
set -euo pipefail
DIR=$(mktemp -d)
trap 'rm -rf "$DIR"' EXIT
P="$DIR/uk/bendiebuildstudios/partygames"
mkdir -p "$P"
cp src/main/java/uk/bendiebuildstudios/partygames/{PartyCheckersState,CheckerCatalog}.java "$P/"
cp tests/PartyExperienceRelayTestStub.java "$P/"
cat > "$P/PartyGamesRelayClient.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
import java.util.List;
final class PartyGamesRelayClient {
  record Player(String id,String name,boolean host,String uuid){}
  static boolean connected,host;
  static String local="",sent="",published="";
  static List<Player> players(){return connected?List.of(new Player("host","Host",true,""),new Player("guest","Guest",false,""),new Player("spectator","Spectator",false,"")):List.of();}
  static boolean isConnected(){return connected;}
  static boolean isHost(){return host;}
  static String playerId(){return local;}
  static void publishCheckersSnapshot(String value){published=value;}
  static void sendCheckersAction(String value){sent=value;}
}
JAVA
cat > "$P/SharedPartyGame.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
final class SharedPartyGame {static boolean other;static boolean busy(){return other||PartyCheckersState.active();}static void noteGame(String game,String map){}}
final class QuickDuelState {static String incomingInviter(){return "";}static String outgoingTarget(){return "";}}
JAVA
cat > "$P/CheckersSmoke.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.HashSet;
final class CheckersSmoke {
  static void set(String name,Object value)throws Exception{
    Field field=PartyCheckersState.class.getDeclaredField(name);
    field.setAccessible(true);field.set(null,value);
  }
  static void ensure(boolean value,String message){if(!value)throw new AssertionError(message);}
  static char[] empty(){char[] board=new char[64];Arrays.fill(board,'.');return board;}
  public static void main(String[] args)throws Exception{
    ensure(CheckerCatalog.BOARDS.size()==13&&CheckerCatalog.PIECES.size()==16&&CheckerCatalog.PACKS.size()==6,"ten new boards, ten new pieces, five new packs");
    for(var pack:CheckerCatalog.PACKS){int total=pack.contents().stream().map(CheckerCatalog::offer).mapToInt(CheckerCatalog.Offer::price).sum();ensure(total>pack.offer().price(),"bundle discount");}
    for(var piece:CheckerCatalog.PIECES)if(piece.art()>=0)ensure(CheckerCatalog.u0(piece.art())>=0&&CheckerCatalog.u1(piece.art())<=1&&CheckerCatalog.v1(piece.art(),false)<=1,"atlas coordinates");
    PartyCheckersState.startSolo();set("redTurn",true);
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
    set("board",b);set("redTurn",false);set("botReadyAt",0L);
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
    ensure(PartyCheckersState.capturedPieces(false).equals("rr"),"capture history keeps each captured pawn");
    // An optional capture position with legal tactical alternatives. A seeded bot must
    // sometimes prefer a weaker valid move rather than always maximizing minimax.
    PartyCheckersState.startSolo();
    b=empty();b[17]='b';b[3]='b';b[26]='r';b[58]='r';
    set("board",b);set("redTurn",false);set("forcedFrom",-1);
    var all=PartyCheckersState.class.getDeclaredMethod("allMoves",boolean.class);all.setAccessible(true);
    List<?> legal=(List<?>)all.invoke(null,false);
    var choose=PartyCheckersState.class.getDeclaredMethod("chooseBotMove",List.class,Random.class);choose.setAccessible(true);
    var evaluate=PartyCheckersState.class.getDeclaredMethod("evaluate",legal.get(0).getClass(),boolean.class,int.class,int.class,int.class);evaluate.setAccessible(true);
    int best=-100000;
    for(Object m:legal)best=Math.max(best,(Integer)evaluate.invoke(null,m,false,3,-100000,100000));
    Random seeded=new Random(734);HashSet<Object> chosen=new HashSet<>();boolean mistake=false,strong=false;
    char[] before=b.clone();
    for(int i=0;i<48;i++){
      Object m=choose.invoke(null,legal,seeded);
      ensure(legal.contains(m),"bot only selects a legal move");chosen.add(m);
      int score=(Integer)evaluate.invoke(null,m,false,3,-100000,100000);
      mistake|=score<best;strong|=score==best;
      ensure(Arrays.equals(b,before),"bot search never mutates real board");
    }
    ensure(chosen.size()>1&&mistake&&strong,"casual bot sometimes chooses a weaker move and sometimes a strong move");
    PartyCheckersState.startSolo();
    b=("........"+"b.b.b.b."+".b.b.b.b"+"r.b.b.b."+".r.b.r.r"+"r.r.r.r."+".r.r.r.."+"r.......").toCharArray();
    set("board",b);set("redTurn",true);set("forcedFrom",-1);set("active",true);
    ensure(((List<?>)all.invoke(null,true)).isEmpty()&&((List<?>)all.invoke(null,false)).isEmpty(),"mutually blocked position has no legal moves");
    var blockedUpdate=PartyCheckersState.class.getDeclaredMethod("update");blockedUpdate.setAccessible(true);blockedUpdate.invoke(null);
    ensure(!PartyCheckersState.active()&&PartyCheckersState.message().startsWith("Draw"),"mutually blocked board ends as draw");
    PartyCheckersState.stop();
    boolean sawRed=false,sawBlack=false;
    for(int i=0;i<64;i++){
      PartyCheckersState.startSolo();
      String[] state=PartyCheckersState.snapshot().split("\\|",-1);
      if(state[1].endsWith("R"))sawRed=true;else sawBlack=true;
    }
    ensure(sawRed&&sawBlack,"both starting colors possible");
    PartyCheckersState.stop();
    PartyGamesRelayClient.connected=true;PartyGamesRelayClient.host=false;PartyGamesRelayClient.local="guest";
    PartyCheckersState.setLocalStyles("checker_board_royal","checker_piece_heart");
    PartyCheckersState.startMultiplayer();
    ensure(!PartyCheckersState.hasMatch(),"legacy start cannot bypass invitation");
    ensure(PartyCheckersState.invite("spectator"),"nonhost may invite another nonhost");
    String ticket=PartyCheckersState.outgoingInvitation().ticket();
    PartyCheckersState.receiveRemoteAction("host","accept:guest:"+ticket);
    ensure(!PartyCheckersState.hasMatch(),"uninvited party host cannot accept");
    PartyCheckersState.receiveRemoteAction("spectator","accept:guest:"+ticket);
    ensure(PartyCheckersState.hasMatch()&&PartyCheckersState.localRed(),"accepted nonhost inviter is match authority");
    String id=PartyCheckersState.snapshot().split("\\|",-1)[7];
    PartyCheckersState.receiveRemoteAction("host","restart:"+id);
    ensure(PartyCheckersState.restartVotes()==0,"unrelated party host cannot vote");
    PartyCheckersState.restart();
    ensure(PartyCheckersState.restartVotes()==1&&PartyCheckersState.snapshot().contains(id),"host alone cannot restart");
    PartyCheckersState.receiveRemoteAction("spectator","style:"+id+":checker_board_candy:checker_piece_gummy");
    ensure(PartyCheckersState.opponentBoard().equals("checker_board_candy")&&PartyCheckersState.pieceStyle(false).equals("checker_piece_gummy"),"remote style synchronized");
    PartyCheckersState.receiveRemoteAction("spectator","style:"+id+":unexpected:checker_piece_gummy");
    ensure(PartyCheckersState.opponentBoard().equals("checker_board_candy"),"invalid style ignored");
    PartyCheckersState.receiveRemoteAction("spectator","restart:"+id);
    String newId=PartyCheckersState.snapshot().split("\\|",-1)[7];
    ensure(!newId.equals(id)&&PartyCheckersState.restartVotes()==0&&PartyCheckersState.count(true)==12,"two votes start fresh match");
    PartyCheckersState.receiveRemoteAction("spectator","restart:"+id);
    ensure(PartyCheckersState.restartVotes()==0,"old-match vote ignored");
    set("active",false);set("message","Red wins!");
    ensure(PartyCheckersState.hasMatch(),"finished match remains visible");
    PartyCheckersState.receiveRemoteAction("spectator","restart:"+newId);
    ensure(PartyCheckersState.restartVotes()==1,"guest can vote after game ends");
    PartyCheckersState.restart();
    ensure(PartyCheckersState.active()&&PartyCheckersState.restartVotes()==0,"both players can rematch after finish");
    String hostSnapshot=PartyCheckersState.snapshot();
    set("hasMatch",false);set("active",false);set("multiplayer",false);set("matchId","");set("revision",-1L);
    PartyGamesRelayClient.host=false;PartyGamesRelayClient.local="spectator";
    var used=PartyCheckersState.class.getDeclaredField("usedTickets");used.setAccessible(true);((java.util.Set<?>)used.get(null)).clear();
    PartyCheckersState.applyRemoteSnapshot("guest",hostSnapshot);
    ensure(!PartyCheckersState.hasMatch(),"snapshot before invitation approval cannot start match");
    PartyCheckersState.receiveRemoteAction("guest","invite:spectator:"+ticket);
    ensure(PartyCheckersState.incomingInviter().equals("guest"),"targeted invite received");
    PartyCheckersState.setBusyCheck(()->true);
    ensure(!PartyCheckersState.acceptInvite(),"cannot accept during another game");
    PartyCheckersState.setBusyCheck(()->false);
    ensure(PartyCheckersState.acceptInvite(),"explicit invite acceptance");
    PartyCheckersState.applyRemoteSnapshot("host",hostSnapshot);
    ensure(!PartyCheckersState.hasMatch(),"unrelated host cannot spoof match snapshot");
    PartyCheckersState.applyRemoteSnapshot("guest",hostSnapshot);
    ensure(PartyCheckersState.hasMatch()&&PartyCheckersState.opponentBoard().equals("checker_board_royal"),"guest sees host board style");
    PartyCheckersState.restart();
    ensure(PartyGamesRelayClient.sent.startsWith("restart:")&&PartyCheckersState.active(),"guest asks host rather than restarting locally");
    PartyCheckersState.stop();
    ensure(!PartyCheckersState.hasMatch(),"close clears match view");
    PartyCheckersState.applyRemoteSnapshot("guest",hostSnapshot);
    ensure(!PartyCheckersState.hasMatch(),"late closed snapshot ignored");
    // Authenticated direct roster. No party connection is created, and unrelated
    // direct users cannot accept or see the private match.
    PartyGamesRelayClient.connected=false;PartyGamesRelayClient.local="";
    PartyExperienceRelay.connect(PartyExperienceRelay.A);
    PartyExperienceRelay.busy=java.util.Set.of(PartyExperienceRelay.B);
    ensure(!PartyCheckersState.invite(PartyExperienceRelay.B)&&PartyCheckersState.inviteStatus().equals("This player is already in an experience."),"busy direct user rejected");
    PartyExperienceRelay.busy=java.util.Set.of();
    ensure(PartyCheckersState.invite(PartyExperienceRelay.B),"non-party authenticated direct invite");
    String dt=PartyCheckersState.outgoingInvitation().ticket();
    ensure(PartyExperienceRelay.event.equals("checkers_action")&&PartyExperienceRelay.recipient.equals(PartyExperienceRelay.B)&&PartyExperienceRelay.value.startsWith("invite:"),"direct targeted invitation");
    PartyCheckersState.receiveRemoteAction(PartyExperienceRelay.C,"accept:"+PartyExperienceRelay.A+":"+dt);
    ensure(!PartyCheckersState.hasMatch(),"third-party direct acceptance denied");
    PartyCheckersState.receiveRemoteAction(PartyExperienceRelay.B,"accept:"+PartyExperienceRelay.A+":"+dt);
    ensure(PartyCheckersState.hasMatch()&&PartyCheckersState.localRed()&&PartyExperienceRelay.event.equals("checkers_snapshot")&&PartyExperienceRelay.recipient.equals(PartyExperienceRelay.B),"direct host publishes only to accepted guest");
    String ds=PartyExperienceRelay.value;
    PartyCheckersState.stop();set("matchId","");set("revision",-1L);
    ((java.util.Set<?>)used.get(null)).clear();var retired=PartyCheckersState.class.getDeclaredField("retiredMatches");retired.setAccessible(true);((java.util.Set<?>)retired.get(null)).clear();
    PartyExperienceRelay.connect(PartyExperienceRelay.B);
    PartyCheckersState.applyRemoteSnapshot(PartyExperienceRelay.A,ds);
    ensure(!PartyCheckersState.hasMatch(),"unsolicited direct snapshot denied");
    SharedPartyGame.other=true;
    String bt=java.util.UUID.randomUUID().toString();
    PartyCheckersState.receiveRemoteAction(PartyExperienceRelay.A,"invite:"+PartyExperienceRelay.B+":"+bt);
    ensure(PartyCheckersState.incomingInviter().isBlank()&&PartyExperienceRelay.value.startsWith("busy:"),"busy recipient sends direct busy reply");
    SharedPartyGame.other=false;
    PartyCheckersState.receiveRemoteAction(PartyExperienceRelay.A,"invite:"+PartyExperienceRelay.B+":"+dt);
    ensure(PartyCheckersState.acceptInvite(),"direct explicit acceptance");
    PartyCheckersState.applyRemoteSnapshot(PartyExperienceRelay.A,ds);
    ensure(PartyCheckersState.hasMatch()&&!PartyCheckersState.localRed(),"accepted direct guest gets private board");
    PartyCheckersState.stop();
    System.out.println("Checkers smoke tests passed, including authenticated direct invite boundary");
  }
}
JAVA
javac -d "$DIR" "$P/"*.java
java -cp "$DIR" uk.bendiebuildstudios.partygames.CheckersSmoke
