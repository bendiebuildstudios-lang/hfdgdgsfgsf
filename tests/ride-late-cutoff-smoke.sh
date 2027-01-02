#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
TMP="$(mktemp -d)";trap 'rm -rf "$TMP"' EXIT
P="$TMP/uk/bendiebuildstudios/partygames";mkdir -p "$P"
cp "$ROOT/src/main/java/uk/bendiebuildstudios/partygames/RhythmEngine.java" "$P/"
cat > "$P/RideLateCutoffTest.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
import java.util.List;
final class RideLateCutoffTest{
 static void ok(boolean b){if(!b)throw new AssertionError();}
 static RhythmEngine.Chart chart(){return new RhythmEngine.Chart("cutoff","Cutoff test",120,3000,RhythmEngine.Difficulty.EASY,List.of(new RhythmEngine.Note(1000,0),new RhythmEngine.Note(1000,1),new RhythmEngine.Note(2000,0)));}
 static RhythmEngine strict(int w,int p,int g){return new RhythmEngine(chart(),w,p,g,0);}
 public static void main(String[] args){
  for(int[] windows:new int[][]{{390,180,265},{320,145,220},{230,100,165}}){
   int w=windows[0],p=windows[1],g=windows[2];
   var early=strict(w,p,g);ok(early.window()==w&&early.lateWindow()==0);
   ok(early.press(0,1000-w)==RhythmEngine.Hit.OK&&early.lastHitNote().ms()==1000);
   ok(early.pressNote(1,1000,1000)==RhythmEngine.Hit.PERFECT&&early.misses()==0);
   var exact=strict(w,p,g);exact.tick(1000);ok(exact.misses()==0&&exact.visible(1000,700).size()==2);
   ok(exact.press(0,1000)==RhythmEngine.Hit.PERFECT&&exact.press(1,1000)==RhythmEngine.Hit.PERFECT);
   var late=strict(w,p,g);ok(late.visible(1001,700).isEmpty());late.tick(1001);
   ok(late.misses()==2&&late.score()==0&&late.hits()==0);
   ok(late.press(0,1001)==RhythmEngine.Hit.WRONG&&late.pressNote(1,1000,1001)==RhythmEngine.Hit.WRONG);
   ok(late.misses()==2&&late.hits()==0&&late.score()==0);
   ok(late.press(0,2000)==RhythmEngine.Hit.PERFECT&&late.hits()==1);
   var clickFirst=strict(w,p,g);ok(clickFirst.press(0,1001)==RhythmEngine.Hit.WRONG&&clickFirst.misses()==2);
   var watch=strict(w,p,g);long chartNow=2230;
   for(var n:watch.chart().notes())if(n.ms()<=chartNow)ok(watch.press(n.lane(),n.ms())==RhythmEngine.Hit.PERFECT);
   watch.tick(chartNow);ok(watch.perfect()==3&&watch.misses()==0);
   var normal=new RhythmEngine(chart(),w,p,g);
   ok(normal.lateWindow()==w&&normal.press(0,1001)==RhythmEngine.Hit.PERFECT&&normal.pressNote(1,1000,1001)==RhythmEngine.Hit.PERFECT);
   ok(normal.misses()==0);
  }
  System.out.println("Ride no-late cutoff, exact-line/pairs, early windows, HUD visibility, Watch and legacy games PASS");
 }
}
JAVA
javac -d "$TMP/out" $(find "$TMP" -name '*.java')
java -cp "$TMP/out" uk.bendiebuildstudios.partygames.RideLateCutoffTest
python3 - "$ROOT" <<'PY'
from pathlib import Path
import sys
p=Path(sys.argv[1])/"src/main/java/uk/bendiebuildstudios/partygames/PartyRhythmRide.java"
s=p.read_text()
assert "d==Difficulty.EASY?265:d==Difficulty.NORMAL?220:165,0);simultaneousNotes" in s
assert "if(dt<0||dt>700)continue;" in s
assert "if(t>=0&&finishedAt==0&&!watching&&!recording&&!calibrating&&!paused())game.tick(chartTime(t));" in s
assert "game.press(n.lane(),n.ms())" in s
print("Ride-only strict construction and render/Watch integration PASS")
PY
