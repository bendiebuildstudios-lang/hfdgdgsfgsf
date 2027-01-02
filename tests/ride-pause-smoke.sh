#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
SRC="$ROOT/src/main/java/uk/bendiebuildstudios/partygames"
cat > "$TMP/RidePauseSmoke.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
import java.util.List;
final class RidePauseSmoke {
 static void expect(boolean yes){if(!yes)throw new AssertionError();}
 public static void main(String[] args){
  RidePauseClock p=new RidePauseClock();
  long start=10_000_000_000L, now=8_500_000_000L;
  expect(p.pause(now));expect(!p.pause(now+1));expect(p.now(now+5_000_000_000L)-start==-1_500_000_000L);
  now+=5_000_000_000L;start+=p.resume(now);expect(!p.paused());expect(p.now(now)-start==-1_500_000_000L);
  expect(p.resume(now)==0);
  now=start+345_678_901L;long lyricStart=start;
  for(int i=0;i<100;i++){
   long frozen=p.now(now)-start;
   expect(p.pause(now));now+=1_234_567_890L;
   expect(p.now(now)-start==frozen);
   expect(p.now(now)-lyricStart==frozen);
   long shift=p.resume(now);start+=shift;lyricStart+=shift;
   expect(now-start==frozen);expect(now-lyricStart==frozen);
   now+=10_000_000L;
  }
  expect(p.pause(now));p.reset();expect(!p.paused());expect(p.now(now+1)==now+1);
  var chart=new RhythmEngine.Chart("pause-test","Pause test",120,3000,RhythmEngine.Difficulty.EASY,List.of(new RhythmEngine.Note(500,0),new RhythmEngine.Note(1000,1),new RhythmEngine.Note(1700,0)));
  var game=new RhythmEngine(chart);long base=1_000_000_000L,wall=base+500_000_000L;
  expect(game.press(0,(wall-base)/1_000_000)==RhythmEngine.Hit.PERFECT);
  int score=game.score();wall=base+900_000_000L;game.tick((wall-base)/1_000_000);
  p.pause(wall);wall+=12_000_000_000L;
  game.tick((p.now(wall)-base)/1_000_000);
  expect(game.score()==score&&game.misses()==0&&game.combo()==1);
  base+=p.resume(wall);wall+=100_000_000L;
  expect(game.press(1,(wall-base)/1_000_000)==RhythmEngine.Hit.PERFECT);
  wall+=700_000_000L;expect(game.press(0,(wall-base)/1_000_000)==RhythmEngine.Hit.PERFECT);
  expect(game.perfect()==3&&game.misses()==0&&game.combo()==3);
  System.out.println("Ride pause monotonic/countdown/lyrics/score: PASS");
 }
}
JAVA
javac -d "$TMP" "$SRC/RidePauseClock.java" "$SRC/RhythmEngine.java" "$TMP/RidePauseSmoke.java"
java -cp "$TMP" uk.bendiebuildstudios.partygames.RidePauseSmoke
python3 - "$SRC" <<'PY'
from pathlib import Path
import sys
p=Path(sys.argv[1])
core=(p/"PartyRhythmRide.java").read_text()
screen=(p/"PartyRhythmRideScreen.java").read_text()
audio=(p/"RideLocalAudio.java").read_text()
assert '||!session.isBlank()||!PAUSE_CLOCK.pause' in core
assert 'PAUSE_CLOCK.reset();retainedPauseAudio=false;' in core
assert core.index('if(PAUSE_CLOCK.paused()){pollMouse();return;}') < core.index('game.tick(chartTime(t))')
assert 'startNano+=shift;if(lyricAudioStartNano!=0)lyricAudioStartNano+=shift;' in core
assert 'screen.pausedRide=active&&PartyRhythmRide.pauseForMenu();' in screen
assert 'if(pausedRide){pausedRide=false;PartyRhythmRide.resumeFromMenu();}' in screen
assert 'Shared song continues for other riders' in screen
assert 'paused=true;playing.stop();return true;' in audio
assert 'playing.start();paused=false;RideLocalAudio.class.notifyAll();return true;' in audio
assert 'if(playing==null||!started){stop();return false;}' in audio
assert 'new Decoder(RideLyricCueAudio.suppliedOgg(event))' in audio
assert 'while(token==generation&&paused)RideLocalAudio.class.wait();' in audio
assert 'if(written>0)offset+=written;' in audio
print("Pause lifecycle/clock/audio integration: PASS")
PY
