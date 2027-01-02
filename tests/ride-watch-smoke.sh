#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
PKG=uk/bendiebuildstudios/partygames
mkdir -p "$TMP/$PKG"
cp "$ROOT/src/main/java/$PKG/RhythmEngine.java" "$TMP/$PKG/"
cat > "$TMP/$PKG/RideWatchSmoke.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
import java.util.*;
final class RideWatchSmoke {
 static void check(boolean yes,String msg){if(!yes)throw new AssertionError(msg);}
 public static void main(String[] args){
  int tested=0,hitCount=0;
  for(int seed=0;seed<100;seed++){
   var random=new Random(seed);
   var notes=new ArrayList<RhythmEngine.Note>();
   long t=0;
   for(int i=0;i<250;i++){
    t+=35+random.nextInt(220);
    notes.add(new RhythmEngine.Note(t,random.nextInt(2)));
    if(random.nextInt(5)==0)notes.add(new RhythmEngine.Note(t,1-notes.getLast().lane()));
   }
   for(int offset:new int[]{-1000,-333,0,333,1000}){
    long duration=t+1500;int cursor=0;
    var chart=new RhythmEngine.Chart("watch_smoke","Watch smoke",120,duration,RhythmEngine.Difficulty.HARD,notes);
    var engine=new RhythmEngine(chart,230,100,165);
    for(long elapsed=0;elapsed<=duration+4000;elapsed+=1+random.nextInt(2300)){
     long chartNow=elapsed-offset;
     while(cursor<notes.size()&&notes.get(cursor).ms()<=chartNow){
      var n=notes.get(cursor++);
      check(engine.press(n.lane(),n.ms())==RhythmEngine.Hit.PERFECT,"missed exact note "+cursor+" offset "+offset);
     }
     engine.tick(chartNow);
    }
    check(cursor==notes.size(),"not all notes replayed");
    check(engine.hits()==notes.size()&&engine.perfect()==notes.size()&&engine.misses()==0&&engine.wrong()==0&&engine.accuracy()==100.0,"not flawless");
    tested++;hitCount+=notes.size();
   }
  }
  System.out.println("Watch preview: "+tested+" jitter/offset cases, "+hitCount+" exact hits, no misses PASS");
 }
}
JAVA
javac -d "$TMP/classes" "$TMP/$PKG/"*.java
java -cp "$TMP/classes" uk.bendiebuildstudios.partygames.RideWatchSmoke
