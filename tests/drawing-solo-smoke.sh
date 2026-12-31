#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
PKG=uk/bendiebuildstudios/partygames
mkdir -p "$TMP/$PKG"
cp "$ROOT/src/main/java/$PKG/SoloDrawingMatch.java" "$ROOT/src/main/java/$PKG/SoloGarticPractice.java" "$ROOT/src/main/java/$PKG/PartyDrawingRules.java" "$TMP/$PKG/"
cat > "$TMP/$PKG/PartyDrawingGames.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
public final class PartyDrawingGames {
 public record Stroke(int x1,int y1,int x2,int y2,int pen,int weight){}
}
JAVA
cat > "$TMP/$PKG/SoloDrawingSmoke.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
import java.util.*;
final class SoloDrawingSmoke {
 static void check(boolean v,String m){if(!v)throw new AssertionError(m);}
 public static void main(String[] args){
  var pool=SoloDrawingMatch.sketches();check(pool.size()>=10,"sketch pool");
  Set<String> words=new HashSet<>();
  for(var s:pool){
   check(words.add(s.word()),"duplicate word "+s.word());
   check(s.answers().contains(s.word()),"word absent");
   check(!s.ink().isEmpty()&&s.ink().size()<650,"stroke cap");
   for(var p:s.ink())check(PartyDrawingRules.validStroke(p.x1(),p.y1(),p.x2(),p.y2(),p.pen(),p.weight(),12),"stroke bounds "+s.word());
  }
  for(int seed=0;seed<100;seed++){
   long now=1000;
   var m=new SoloDrawingMatch(now,new Random(seed));
   var shuffled=new ArrayList<>(pool);Collections.shuffle(shuffled,new Random(seed));
   int expected=0;
   for(int r=0;r<SoloDrawingMatch.ROUNDS;r++){
    check(m.index()==r&&m.stage().equals("DRAW"),"round start");
    check(m.answer().isEmpty(),"secret leaked");
    check(m.ink(now).size()<m.ink(now+SoloDrawingMatch.REVEAL_MS).size(),"progressive ink");
    check(!m.guess("incorrect",now+10),"wrong guess accepted");
    check(m.guess(shuffled.get(r).answers().getLast(),now+1000),"valid answer rejected");
    check(m.stage().equals("BREAK"),"no break");
    expected+=PartyDrawingRules.score(SoloDrawingMatch.TURN_MS-1000);
    check(m.score()==expected&&m.correct()==r+1,"score/round mismatch");
    check(!m.guess(shuffled.get(r).word(),now+1100),"duplicate score");
    check(m.tick(now+1000+SoloDrawingMatch.BREAK_MS),"advance");
    now+=1000+SoloDrawingMatch.BREAK_MS;
   }
   check(m.stage().equals("RESULT"),"result not reached");
  }
  var timer=new SoloDrawingMatch(0,new Random(777));
  check(timer.tick(SoloDrawingMatch.TURN_MS)&&timer.stage().equals("BREAK"),"timeout");
  check(timer.correct()==0&&timer.score()==0,"timeout scored");
  check(timer.tick(SoloDrawingMatch.TURN_MS+SoloDrawingMatch.BREAK_MS)&&timer.index()==1,"timeout next");
  for(int seed=0;seed<100;seed++){
   var g=new SoloGarticPractice(1000,new Random(seed));
   check(g.stage().equals("GARTIC_GUESS")&&g.prompt().isEmpty(),"Gartic initial");
   check(g.ink(1000).size()<g.ink(1000+SoloGarticPractice.REVEAL_MS).size(),"Gartic progressive sketch");
   check(!g.submit("",2000),"blank description");
   check(g.submit("My description",2000)&&g.stage().equals("GARTIC_DRAW"),"describe → draw");
   check(g.prompt().equals("My description")&&g.ink(2000).isEmpty(),"description/blank canvas");
   var stroke=new PartyDrawingGames.Stroke(30,30,500,500,1,2);
   check(g.line(stroke)&&g.ink(2000).size()==1,"draw");
   g.clear();check(g.ink(2000).isEmpty(),"clear");
   check(g.line(stroke)&&g.submit("",3000)&&g.stage().equals("RESULT"),"draw → reveal");
   g.show(0);check(!g.image()&&!g.revealText().isEmpty(),"prompt reveal");
   g.show(1);check(g.image()&&!g.ink(3000).isEmpty(),"bot art reveal");
   g.show(2);check(!g.image()&&g.revealText().equals("My description"),"description reveal");
   g.show(3);check(g.image()&&g.ink(3000).equals(List.of(stroke)),"recreation reveal");
   check(!g.line(stroke),"result edits");
   g.show(99);check(g.reveal()==3,"reveal upper bound");g.show(-10);check(g.reveal()==0,"reveal lower bound");
  }
  var gTimeout=new SoloGarticPractice(0,new Random(2));
  check(gTimeout.tick(SoloGarticPractice.GUESS_MS)&&gTimeout.stage().equals("GARTIC_DRAW"),"description timeout");
  check(gTimeout.tick(SoloGarticPractice.GUESS_MS+SoloGarticPractice.DRAW_MS)&&gTimeout.stage().equals("RESULT"),"draw timeout");
  System.out.println("Solo drawing: "+pool.size()+" sketches, 500 rounds, aliases, progressive ink, timing and bounds PASS");
 }
}
JAVA
javac -d "$TMP/classes" "$TMP/$PKG/"*.java
java -cp "$TMP/classes" uk.bendiebuildstudios.partygames.SoloDrawingSmoke
