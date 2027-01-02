#!/usr/bin/env bash
set -euo pipefail
DIR=$(mktemp -d)
trap 'rm -rf "$DIR"' EXIT
P="$DIR/uk/bendiebuildstudios/partygames"
mkdir -p "$P"
cp src/main/java/uk/bendiebuildstudios/partygames/QuickDuelState.java "$P/"
cp tests/PartyExperienceRelayTestStub.java "$P/"
cp src/main/java/uk/bendiebuildstudios/partygames/MemoryThemeDeck.java "$P/"
cp tests/MemoryThemeDeckSmoke.java "$P/"
cp src/main/java/uk/bendiebuildstudios/partygames/PopoutGeometry.java "$P/"
cp tests/PopoutGeometrySmoke.java "$P/"
cat > "$P/PartyGamesRelayClient.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
import java.util.List;
final class PartyGamesRelayClient {
    record Player(String id,String name,boolean host,String uuid){}
    static boolean connected;
    static String local="",sent="",view="";
    static boolean isConnected(){return connected;}
    static String playerId(){return local;}
    static List<Player> players(){return connected?List.of(new Player("host","Host",true,""),new Player("guest","Guest",false,""),new Player("target","Target",false,"")):List.of();}
    static void sendQuickDuelAction(String x){sent=x;}
    static void publishQuickDuelView(String x){view=x;}
}
JAVA
cat > "$P/SharedPartyGame.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
final class SharedPartyGame {static boolean other;static boolean busy(){return other||QuickDuelState.active();}static String memberName(PartyGamesRelayClient.Player p){return p.name();}}
final class PartyCheckersState {static String incomingInviter(){return "";}static String outgoingTarget(){return "";}}
JAVA
cat > "$P/PartyGamesImageTheme.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
final class PartyGamesImageTheme {
    enum Theme{IMAGINEFUN,FOOD,FORTNITE,POKEMON,DISNEY,MARVEL;int imageCount(){return 40;}String id(){return name().toLowerCase();}}
}
JAVA
cat > "$P/ParkItems.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
final class ParkItems {static boolean hasPicture(PartyGamesImageTheme.Theme t,int n){return t!=PartyGamesImageTheme.Theme.IMAGINEFUN;}}
JAVA
cat > "$P/QuickDuelSmoke.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
import java.lang.reflect.*;
import java.util.*;
import static uk.bendiebuildstudios.partygames.QuickDuelState.Game.*;
final class QuickDuelSmoke {
    static Class<?> c=QuickDuelState.class;
    static Field field(String n)throws Exception{var f=c.getDeclaredField(n);f.setAccessible(true);return f;}
    static void set(String n,Object v)throws Exception{field(n).set(null,v);}
    static Object get(String n)throws Exception{return field(n).get(null);}
    static Object call(String n,Class<?>[] types,Object...args)throws Exception{var m=c.getDeclaredMethod(n,types);m.setAccessible(true);return m.invoke(null,args);}
    static void ensure(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
    static boolean move(int side,int cell)throws Exception{return (Boolean)call("applyMove",new Class[]{int.class,int.class},side,cell);}
    static String hash(String match,int round,int choice,String nonce)throws Exception{return (String)call("hash",new Class[]{String.class,int.class,int.class,String.class},match,round,choice,nonce);}
    public static void main(String[] args)throws Exception{
        QuickDuelState.startSolo(CONNECT_FOUR);set("turn",0);
        QuickDuelState.startSolo(TIC_TAC_TOE);ensure(QuickDuelState.game()==CONNECT_FOUR&&QuickDuelState.active(),"active tabletop cannot be replaced by another");
        for(int i=0;i<3;i++){ensure(move(0,0),"C4 drop");ensure(move(1,1),"C4 reply");}
        ensure(QuickDuelState.cell(35)==1&&QuickDuelState.cell(28)==1&&QuickDuelState.cell(21)==1&&QuickDuelState.cell(0)==0,"gravity");
        ensure(move(0,0)&&!QuickDuelState.active()&&QuickDuelState.winner()==0,"four vertically");
        QuickDuelState.stop();QuickDuelState.startSolo(TIC_TAC_TOE);set("turn",0);
        ensure(move(0,0)&&!move(1,0)&&move(1,3)&&move(0,1)&&move(1,4)&&move(0,2),"TTT legal moves");
        ensure(!QuickDuelState.active()&&QuickDuelState.winner()==0,"TTT three in a row");
        QuickDuelState.stop();QuickDuelState.startSolo(MEMORY_MATCH);set("turn",0);
        int[] deck=(int[])get("deck");
        ensure(deck.length==16&&Arrays.stream(deck).distinct().count()==8&&Arrays.stream(deck).allMatch(n->n/1000>0),"eight packaged image pairs");
        for(int i=0;i<16;i++)ensure(QuickDuelState.imageAt(i)==-1,"hidden initial card");
        int same=-1,other=-1;for(int i=1;i<16;i++)if(deck[i]==deck[0])same=i;else other=i;
        ensure(move(0,0)&&!move(0,0)&&move(0,other),"memory mismatch / no same card twice");
        ensure(QuickDuelState.imageAt(0)==deck[0]&&QuickDuelState.imageAt(other)==deck[other]&&!QuickDuelState.canAct(),"mismatch revealed with input locked");
        set("delayUntil",0L);QuickDuelState.tick();
        ensure(QuickDuelState.imageAt(0)==-1&&QuickDuelState.imageAt(other)==-1&&QuickDuelState.turn()==1,"mismatch hides and changes turn");
        set("turn",0);ensure(move(0,0)&&move(0,same)&&QuickDuelState.score(0)==1&&QuickDuelState.matched(0)&&QuickDuelState.turn()==0,"matching pair scores and keeps turn");
        QuickDuelState.stop();QuickDuelState.startSolo(ROCK_PAPER_SCISSORS);
        set("choices",new int[]{0,0});call("resolveRps",new Class[]{});ensure(QuickDuelState.score(0)==0&&QuickDuelState.score(1)==0,"RPS tie");
        set("delayUntil",0L);QuickDuelState.tick();
        set("choices",new int[]{0,2});call("resolveRps",new Class[]{});ensure(QuickDuelState.score(0)==1,"rock beats scissors");
        set("delayUntil",0L);QuickDuelState.tick();
        set("choices",new int[]{1,0});call("resolveRps",new Class[]{});ensure(QuickDuelState.active()&&QuickDuelState.score(0)==2,"two wins does not finish");
        set("delayUntil",0L);QuickDuelState.tick();
        set("choices",new int[]{2,1});call("resolveRps",new Class[]{});ensure(!QuickDuelState.active()&&QuickDuelState.winner()==0&&QuickDuelState.score(0)==3,"first to three wins");
        QuickDuelState.stop();PartyGamesRelayClient.connected=true;PartyGamesRelayClient.local="guest";
        ensure(QuickDuelState.invite(ROCK_PAPER_SCISSORS,"target"),"nonhost invites nonhost");
        String ticket=QuickDuelState.outgoingInvitation().ticket();
        QuickDuelState.receiveAction("host","accept:guest:"+ticket+":ROCK_PAPER_SCISSORS");
        ensure(!QuickDuelState.hasMatch(),"unrelated party host cannot approve");
        QuickDuelState.receiveAction("target","accept:guest:"+ticket+":ROCK_PAPER_SCISSORS");
        ensure(QuickDuelState.hasMatch()&&QuickDuelState.localSide()==0,"inviter owns match");
        String initial=PartyGamesRelayClient.view,id=QuickDuelState.matchId();QuickDuelState.choose(0);
        String[] privateView=PartyGamesRelayClient.view.split("\\|",-1);
        ensure(privateView[21].equals("-1")&&privateView[22].isEmpty()&&QuickDuelState.choice(1)==-1,"host choice not exposed before both lock");
        String nonce=UUID.randomUUID().toString(),commit=hash(id,1,2,nonce);
        QuickDuelState.receiveAction("target","commit:"+id+":1:"+commit);
        ensure(QuickDuelState.locked(0)&&QuickDuelState.locked(1)&&QuickDuelState.choice(1)==-1,"other choice hidden despite commitments");
        QuickDuelState.receiveAction("target","reveal:"+id+":1:1:"+nonce);
        ensure(QuickDuelState.score(0)==0&&QuickDuelState.score(1)==0,"wrong reveal rejected");
        QuickDuelState.receiveAction("target","reveal:"+id+":1:2:"+nonce);
        ensure(QuickDuelState.score(0)==1&&QuickDuelState.choice(1)==2,"verified simultaneous RPS result");
        set("hasMatch",false);set("active",false);set("multiplayer",false);set("match","");set("seq",0L);
        ((Set<?>)get("usedTickets")).clear();PartyGamesRelayClient.local="target";
        QuickDuelState.receiveView("guest",initial);ensure(!QuickDuelState.hasMatch(),"unsolicited snapshot denied");
        QuickDuelState.receiveAction("guest","invite:target:"+ticket+":ROCK_PAPER_SCISSORS");
        ensure(QuickDuelState.acceptInvite(),"explicit acceptance");
        QuickDuelState.receiveView("host",initial);ensure(!QuickDuelState.hasMatch(),"forged authority denied");
        QuickDuelState.receiveView("guest",initial);ensure(QuickDuelState.hasMatch()&&QuickDuelState.localSide()==1,"guest opens accepted duel");
        QuickDuelState.choose(1);ensure(PartyGamesRelayClient.sent.startsWith("commit:")&&QuickDuelState.choice(0)==-1,"guest transmits hash, not raw choice");
        QuickDuelState.stop();ensure(!QuickDuelState.hasMatch(),"close clears board");
        PartyGamesRelayClient.connected=false;PartyGamesRelayClient.local="";
        PartyExperienceRelay.connect(PartyExperienceRelay.A);
        PartyExperienceRelay.busy=Set.of(PartyExperienceRelay.B);
        ensure(!QuickDuelState.invite(TIC_TAC_TOE,PartyExperienceRelay.B)&&QuickDuelState.inviteStatus().equals("This player is already in an experience."),"busy direct target");
        PartyExperienceRelay.busy=Set.of();
        ensure(QuickDuelState.invite(TIC_TAC_TOE,PartyExperienceRelay.B),"non-party direct invite");
        String dt=QuickDuelState.outgoingInvitation().ticket();
        ensure(PartyExperienceRelay.event.equals("quick_duel_action")&&PartyExperienceRelay.recipient.equals(PartyExperienceRelay.B),"direct invite addressed to verified target");
        QuickDuelState.receiveAction(PartyExperienceRelay.C,"accept:"+PartyExperienceRelay.A+":"+dt+":TIC_TAC_TOE");
        ensure(!QuickDuelState.hasMatch(),"unrelated direct user cannot accept");
        QuickDuelState.receiveAction(PartyExperienceRelay.B,"accept:"+PartyExperienceRelay.A+":"+dt+":TIC_TAC_TOE");
        ensure(QuickDuelState.hasMatch()&&PartyExperienceRelay.event.equals("quick_duel_view")&&PartyExperienceRelay.recipient.equals(PartyExperienceRelay.B),"direct accepted view is private");
        String ds=PartyExperienceRelay.value;
        QuickDuelState.stop();set("match","");set("seq",0L);((Set<?>)get("retired")).clear();((Set<?>)get("usedTickets")).clear();
        PartyExperienceRelay.connect(PartyExperienceRelay.B);
        QuickDuelState.receiveView(PartyExperienceRelay.A,ds);ensure(!QuickDuelState.hasMatch(),"unsolicited direct duel view denied");
        SharedPartyGame.other=true;
        QuickDuelState.receiveAction(PartyExperienceRelay.A,"invite:"+PartyExperienceRelay.B+":"+UUID.randomUUID()+":TIC_TAC_TOE");
        ensure(QuickDuelState.incomingInviter().isBlank()&&PartyExperienceRelay.value.startsWith("busy:"),"busy direct recipient declines with reason");
        SharedPartyGame.other=false;
        QuickDuelState.receiveAction(PartyExperienceRelay.A,"invite:"+PartyExperienceRelay.B+":"+dt+":TIC_TAC_TOE");
        ensure(QuickDuelState.acceptInvite(),"direct guest accepts");
        QuickDuelState.receiveView(PartyExperienceRelay.A,ds);ensure(QuickDuelState.hasMatch()&&QuickDuelState.localSide()==1,"direct accepted guest sees duel");
        QuickDuelState.stop();
        System.out.println("Quick duel smoke tests passed, including authenticated direct invite boundary");
    }
}
JAVA
javac -d "$DIR" "$P/"*.java
java -cp "$DIR" uk.bendiebuildstudios.partygames.QuickDuelSmoke
java -cp "$DIR" uk.bendiebuildstudios.partygames.MemoryThemeDeckSmoke
java -cp "$DIR" uk.bendiebuildstudios.partygames.PopoutGeometrySmoke
