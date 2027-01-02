#!/usr/bin/env bash
set -euo pipefail
T=$(mktemp -d)
trap 'rm -rf "$T"' EXIT
cat > "$T/KeyboardHeroSmoke.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
import java.util.List;
class KeyboardHeroSmoke {
    static void check(boolean value){if(!value)throw new AssertionError();}
    public static void main(String[] args){
        var keys=new RhythmKeyInput();keys.reset(0);
        check(keys.poll(8)==8&&keys.poll(8)==0&&keys.poll(0)==0&&keys.poll(8)==8);
        keys.reset(0);
        check(keys.event('D',1)==0&&keys.event('F',1)==1&&keys.event('J',1)==2&&keys.event('K',1)==3);
        check(keys.event('K',0)==-1&&keys.event('K',1)==3&&keys.event('K',2)==-1);
        check(keys.event('L',1)==3&&keys.event('X',1)==-1&&keys.poll(8)==0);
        check(keys.event('K',0)==-1&&keys.event('K',1)==3&&keys.poll(0)==0);
        keys.reset(0);check(keys.poll(8)==8&&keys.event('K',1)==-1&&keys.event('K',0)==-1&&keys.event('K',1)==3);
        keys.reset(8);check(keys.poll(8)==0&&keys.poll(0)==0&&keys.poll(8)==8);
        for(int slot=0;slot<7;slot++){check(!RhythmInstrumentClicks.rightClick(slot,false));check(RhythmInstrumentClicks.rightClick(slot,true));check(RhythmInstrumentClicks.octave(slot,true)==12);}
        for(int slot=7;slot<9;slot++){check(RhythmInstrumentClicks.instrumentSlot(slot)==slot-7);check(RhythmInstrumentClicks.rightClick(slot,false));check(RhythmInstrumentClicks.rightClick(slot,true));check(RhythmInstrumentClicks.octave(slot,true)==0);}
        for(int slot=0;slot<7;slot++)check(RhythmInstrumentClicks.instrumentSlot(slot)==slot);
        var n=new RhythmEngine.Note(1000,0,2,true);
        var second=new RhythmEngine.Note(1500,3,8,false);
        var r=new RhythmEngine(new RhythmEngine.Chart("test","Test",120,2500,RhythmEngine.Difficulty.NORMAL,List.of(n,second)));
        check(r.press(1,1000)==RhythmEngine.Hit.WRONG&&r.lastHitNote()==null);
        check(r.press(0,1000)==RhythmEngine.Hit.PERFECT&&r.lastHitNote().slot()==2&&r.lastHitNote().high());
        check(r.press(0,1100)==RhythmEngine.Hit.WRONG&&r.lastHitNote()==null);
        check(r.press(3,1500)==RhythmEngine.Hit.PERFECT&&r.lastHitNote().slot()==8&&!r.lastHitNote().high());
        check(r.hits()==2&&r.wrong()==2);
        var duel=new RhythmEngine(new RhythmEngine.Chart("dual","Dual",120,2500,RhythmEngine.Difficulty.NORMAL,List.of(new RhythmEngine.Note(1000,0),new RhythmEngine.Note(1000,1))));
        check(duel.press(0,1000)==RhythmEngine.Hit.PERFECT);check(duel.press(1,1000)==RhythmEngine.Hit.PERFECT);
        check(duel.feedback(0)==RhythmEngine.Hit.PERFECT&&duel.feedback(1)==RhythmEngine.Hit.PERFECT&&duel.feedbackAt(0)==1000&&duel.feedbackAt(1)==1000);
        var legacy=new RhythmEngine.Note(2000,1);
        check(legacy.slot()==1&&!legacy.high());
        var ride=new RhythmEngine(new RhythmEngine.Chart("ride","Ride",120,3000,RhythmEngine.Difficulty.NORMAL,List.of(legacy)));
        check(ride.visible(1000,1500).get(0).lane()==1);
        System.out.println("Keyboard four-lane/register and legacy Ride scoring passed.");
    }
}

JAVA
javac -d "$T" src/main/java/uk/bendiebuildstudios/partygames/RhythmEngine.java src/main/java/uk/bendiebuildstudios/partygames/RhythmKeyInput.java src/main/java/uk/bendiebuildstudios/partygames/RhythmInstrumentClicks.java "$T/KeyboardHeroSmoke.java"
java -cp "$T" uk.bendiebuildstudios.partygames.KeyboardHeroSmoke
python3 - <<'PY'
import pathlib,json
base=pathlib.Path("src/main/resources/assets/partygames"); r=base/"rhythm"
ids=json.loads((r/"catalog.json").read_text())
assert ids and len(ids)==len(set(ids))==20
titles=set()
total=0
for id in ids:
    j=json.loads((r/(id+".json")).read_text())
    assert j["id"]==id and j["title"].casefold() not in titles and "audio" not in j
    titles.add(j["title"].casefold())
    original=json.loads((base/"ride"/(j["sourceMapId"]+".json")).read_text())
    exact={note["ms"] for chart in original["charts"].values() for note in chart}
    easy={note["ms"] for note in original["charts"]["easy"]}
    assert j["durationMs"]==original["durationMs"]
    assert all(n["ms"] in easy for n in j["charts"]["easy"])
    assert set(j["charts"])=={"easy","normal","hard"}
    for chart in j["charts"].values():
        assert 0<len(chart)<=5000
        last=-100
        for n in chart:
            assert n["ms"] in exact and 0<=n["ms"]<=j["durationMs"] and n["ms"]-last>=35
            assert 0<=n["slot"]<=8 and n["lane"]==n["slot"]*4//9 and isinstance(n["high"],bool)
            last=n["ms"]
    total+=len(j["charts"]["easy"])
print("Validated "+str(len(ids))+" user-provided Keyboard Hero song reductions, "+str(total)+" Easy targets.")
PY
