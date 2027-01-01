#!/usr/bin/env bash
set -euo pipefail
root="$(cd "$(dirname "$0")/.." && pwd)"
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
cat > "$tmp/RhythmSmoke.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
import java.util.List;
public class RhythmSmoke {
    static void require(boolean ok,String name){if(!ok)throw new AssertionError(name);}
    static RhythmEngine make(RhythmEngine.Difficulty d){
        return new RhythmEngine(new RhythmEngine.Chart("test","Practice",120,3000,d,List.of(
            new RhythmEngine.Note(500,0),new RhythmEngine.Note(1000,1),
            new RhythmEngine.Note(1000,3),new RhythmEngine.Note(1500,8))));
    }
    public static void main(String[] args){
        var e=make(RhythmEngine.Difficulty.NORMAL);
        require(e.press(0,-1)==null,"no pre-start presses");
        require(e.visible(0,750).size()==1,"visible horizon");
        require(e.press(0,500)==RhythmEngine.Hit.PERFECT,"perfect");
        require(e.press(1,1060)==RhythmEngine.Hit.GOOD,"good");
        require(e.press(3,1060)==RhythmEngine.Hit.GOOD,"same-time chord");
        require(e.combo()==3&&e.bestCombo()==3,"combo");
        require(e.press(7,1200)==RhythmEngine.Hit.WRONG,"wrong key");
        require(e.combo()==0,"wrong breaks combo");
        e.tick(1750);require(e.misses()==1,"expired note");
        e.tick(3250);require(e.finished()&&e.hits()==3&&e.wrong()==1,"finish exactly one judgment per note");
        require(Math.abs(e.accuracy()-48.0)<.0001,"weighted accuracy");
        require(e.score()==2430,"bounded combo score");
        var easy=make(RhythmEngine.Difficulty.EASY);
        require(easy.press(0,650)==RhythmEngine.Hit.OK,"easy window");
        require(make(RhythmEngine.Difficulty.EASY).press(0,190)==RhythmEngine.Hit.OK,"leading edge early easy window");
        require(make(RhythmEngine.Difficulty.NORMAL).press(0,660)==RhythmEngine.Hit.OK,"expanded normal window");
        require(make(RhythmEngine.Difficulty.NORMAL).press(0,750)==RhythmEngine.Hit.WRONG,"outside expanded normal window");
        var hard=make(RhythmEngine.Difficulty.HARD);
        require(hard.press(0,650)==RhythmEngine.Hit.WRONG,"harder window");
        require(hard.misses()==1,"expired hard note");
        boolean invalid=false;try{new RhythmEngine.Note(100,9);}catch(IllegalArgumentException ex){invalid=true;}require(invalid,"lane bounds");
        invalid=false;try{new RhythmEngine.Chart("test","X",120,2000,RhythmEngine.Difficulty.NORMAL,List.of(new RhythmEngine.Note(100,1),new RhythmEngine.Note(100,1)));}catch(IllegalArgumentException ex){invalid=true;}require(invalid,"duplicate lane note");
        System.out.println("Rhythm scoring smoke passed");
    }
}
JAVA
javac -d "$tmp" "$root/src/main/java/uk/bendiebuildstudios/partygames/RhythmEngine.java" "$tmp/RhythmSmoke.java"
java -cp "$tmp" uk.bendiebuildstudios.partygames.RhythmSmoke
python3 - "$root" <<'PY'
import pathlib, sys, json
folder=pathlib.Path(sys.argv[1])/'src/main/resources/assets/partygames/rhythm'
files=[f for f in folder.glob('*.json') if f.name!='catalog.json']
assert files, 'No rhythm charts'
for f in files:
    j=json.loads(f.read_text()); assert 30<=j['bpm']<=300
    assert 1000<=j['durationMs']<=600000
    for d,notes in j['charts'].items():
        assert notes and len(notes)<=5000
        previous=-1; lane_last=[-1000]*9
        for n in notes:
            ms,lane=n['ms'],n['lane']
            assert 0<=lane<=8 and previous<=ms<=j['durationMs']
            assert ms-lane_last[lane]>=35
            previous=ms; lane_last[lane]=ms
print('Rhythm chart validation passed: '+', '.join(f.stem for f in files))
PY
