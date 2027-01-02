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
            assert all(p.stat().st_size==524288 for p in parts[:-1]), (id,"bad bundled chunk size")
            assert 0<parts[-1].stat().st_size<=524288, (id,"bad final bundled audio chunk")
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
print("Ride catalog and chart/audio relationships validated:",len(seen))
PY
