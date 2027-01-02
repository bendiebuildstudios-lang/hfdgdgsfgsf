#!/usr/bin/env bash
set -euo pipefail
python3 - <<'PY'
import json, pathlib, re, hashlib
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
    assert sum(map(len,lighting.values()))<=25000, (id,"too many authored events")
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

# Verify all newly supplied exact Ogg bytes and authored event counts.
new_uploads={"bs_139b":{"duration":191216,"sha":"fd1b20df4094be68cbba38b00c551bbe7719906f7edd30b7a31fdeee58fb7e99","cover":"jpg","stats":{"expert":[660,0]}},"bs_ed6c":{"duration":214080,"sha":"cb522092530ce440ab664e722010a6707b1af8f5ee06dc73648de9eecee368bc","cover":"png","stats":{"expert":[814,1345]}},"bs_456":{"duration":241947,"sha":"ea3268d10ac6575ed14956e1903c800e50f600745692459266b5c272080a29d3","cover":"jpg","stats":{"expert":[651,0]}},"bs_c384":{"duration":140401,"sha":"1e133c5ec26dae6ce9cfd209cadc8617a20b3eaa5c65153afd1a97ea5d3b38ae","cover":"png","stats":{"expertplus":[580,793]}},"bs_366dd":{"duration":169872,"sha":"00b9b3a6537ee6371bdda7ff4dddeba603a196f4821a7fd4c851053c80bd4f42","cover":"png","stats":{"expert":[637,317],"expertplus":[637,317]}},"bs_2bb7":{"duration":225402,"sha":"50ae3b2792a08127f77f471727a7bc9aebf8c4f7b05ab145b3587cba5b79e9c4","cover":"jpg","stats":{"hard":[628,1707],"expert":[745,1708]}},"bs_42277":{"duration":168081,"sha":"ba3db2c0974f7025976b4feb01d2cd1439d93d2352ef7ccef279baa4a09b9997","cover":"jpg","stats":{"easy":[223,2644],"normal":[404,2644],"hard":[622,2644],"expert":[836,2644],"expertplus":[1000,2644]}},"bs_53abb":{"duration":158720,"sha":"05eb87b41c2f89ae58761af108d9160d664a1391ec15632d08742ef4660d8b45","cover":"jpg","stats":{"expertplus":[688,1763]}},"bs_45322":{"duration":182939,"sha":"ee8702c427e3f4c9bc8915c4d3bc7815fb023e81f601c50c4577c473e71ac13a","cover":"jpg","stats":{"expert":[567,1743],"expertplus":[567,1743]}},"bs_53397_native":{"duration":185531,"sha":"5deea76a2160b6bdb8203dad6b3f9df37dda84bd599d05e96b9cfb42afa08c47","cover":"png","stats":{"expertplus":[577,0]}},"bs_4ddff":{"duration":144792,"sha":"a371a5111e09fa42a113c6f5f6998afd2a3682b3c1a4472d8d06ffc6bf477783","cover":"jpg","stats":{"easy":[146,1476],"normal":[291,1476],"hard":[349,1476],"expert":[700,1476],"expertplus":[714,1476]}}}
for id, expected in new_uploads.items():
    assert id in seen, id
    chart=json.loads((base/'ride'/(id+'.json')).read_text())
    assert chart['durationMs']==expected['duration'], id
    parts=sorted((base/'ride'/'bundled'/'audio'/id).glob('*.part'),key=lambda p:int(p.stem))
    digest=hashlib.sha256()
    for part in parts: digest.update(part.read_bytes())
    assert digest.hexdigest()==expected['sha'], (id,'source audio hash')
    assert (base/'ride'/'bundled'/'covers'/(id+'.cover.'+expected['cover'])).is_file(), (id,'source cover')
    for diff,(notes,lights) in expected['stats'].items():
        assert len(chart['charts'][diff])==notes, (id,diff,'notes')
        assert len(chart.get('lighting',{}).get(diff,[]))==lights, (id,diff,'lights')
print("Ride catalog and chart/audio/lighting relationships validated:",len(seen))
PY
