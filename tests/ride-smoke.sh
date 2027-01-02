#!/usr/bin/env bash
set -euo pipefail
python3 - <<'PY'
import json, pathlib, re
base=pathlib.Path("src/main/resources/assets/partygames")
catalog=json.loads((base/"ride/catalog.json").read_text())
ids=catalog if isinstance(catalog,list) else catalog["songs"]
events=json.loads((base/"sounds.json").read_text())
assert ids, "No imported ride songs"
assert len(ids)<=100
seen=set()
for entry in ids:
    id=entry if isinstance(entry,str) else entry["id"]
    assert re.fullmatch("[a-z0-9_-]{1,40}",id) and id not in seen,id
    seen.add(id)
    chart=json.loads((base/"ride"/(id+".json")).read_text())
    assert chart["id"]==id and 1000<=chart["durationMs"]<=600000
    assert chart["title"] and len(chart["title"])<=80
    if chart.get("audio"):
        audio=chart["audio"]
        if audio.startswith("local_ride/"):
            key=audio.removeprefix("local_ride/")
            assert key==id, (id,audio)
            folder=base/"ride"/"bundled"/"audio"/key
            parts=sorted(folder.glob("*.part"),key=lambda p:int(p.stem))
            assert parts and [int(p.stem) for p in parts]==list(range(len(parts))), (id,"missing bundled audio chunk")
            assert parts[0].read_bytes().startswith(b"OggS"), (id,"not Ogg audio")
            part_size=parts[0].stat().st_size if len(parts)>1 else 1048576
            assert part_size in (524288,1048576), (id,"unsupported bundled chunk size")
            assert all(p.stat().st_size==part_size for p in parts[:-1]), (id,"bad bundled chunk size")
            assert 0<parts[-1].stat().st_size<=part_size, (id,"bad final bundled audio chunk")
        else:
            event=events[audio]
            for sound in event["sounds"]:
                path=sound["name"] if isinstance(sound,dict) else sound
                namespace,_,p=path.partition(":")
                assert namespace=="partygames"
                assert (base/"sounds"/(p+".ogg")).is_file(),path
    assert set(chart["charts"]).issubset({"easy","normal","hard","expert","expertplus"})
    assert chart["charts"]
    for label,notes in chart["charts"].items():
        assert 0<len(notes)<=5000,(id,label)
        last=[-1000,-1000]
        for note in sorted(notes,key=lambda n:(n["ms"],n["side"])):
            ms,side=note["ms"],note["side"]
            assert side in (0,1) and 0<=ms<=chart["durationMs"],(id,label,ms,side)
            assert ms-last[side]>=35,(id,label,ms,side,"same-side timing")
            last[side]=ms
    lighting=chart.get("lighting",{})
    assert set(lighting).issubset(chart["charts"]), (id,"light difficulty")
    assert sum(map(len,lighting.values()))<=12000, (id,"too many authored events")
    for label,light in lighting.items():
        assert 0<len(light)<=5000 and light==sorted(light,key=lambda e:e["ms"]), (id,label,"light event order/count")
        assert all(0<=e["ms"]<=chart["durationMs"] and 0<=e["type"]<=4 and 0<=e["value"]<=12 and 0<=e["brightness"]<=1 for e in light), (id,label,"invalid light")
alone=json.loads((base/"ride/bs_865.json").read_text())
assert len(alone["lighting"]["hard"])==26
assert all(e["ms"]<alone["charts"]["hard"][0]["ms"] for e in alone["lighting"]["hard"])
assert alone["lighting"]["hard"][0]["ms"]==492
friend=json.loads((base/"ride/bs_525b.json").read_text())
assert friend["durationMs"]==123462 and len(friend["charts"]["normal"])==187 and len(friend["charts"]["expert"])==342 and len(friend["charts"]["hard"])==255
assert len(friend["lighting"]["normal"])==1122 and len(friend["lighting"]["expert"])==1122 and friend["lighting"]["hard"]==friend["lighting"]["expert"]
assert set((n["ms"],n["side"]) for n in friend["charts"]["hard"]).issubset(set((n["ms"],n["side"]) for n in friend["charts"]["expert"]))
last_hard=[-1000,-1000]
for note in friend["charts"]["hard"]:
    assert note["ms"]-last_hard[note["side"]]>=180
    last_hard[note["side"]]=note["ms"]
# This legacy chart contains eight explicit tempo changes: the last note and
# light times exercise the piecewise tempo integration and remain inside audio.
assert friend["charts"]["expert"][-1]["ms"]==121653 and friend["lighting"]["expert"][-1]["ms"]==123043
other_friend=json.loads((base/"ride/bs_1b51.json").read_text())
assert other_friend["durationMs"]==121400 and len(other_friend["charts"]["hard"])==154 and len(other_friend["lighting"]["hard"])==154
assert friend["title"]==other_friend["title"] and friend["artist"]==other_friend["artist"] and friend["audio"]!=other_friend["audio"]
print("Ride catalog and chart/audio/lighting relationships validated:",len(seen))
PY
