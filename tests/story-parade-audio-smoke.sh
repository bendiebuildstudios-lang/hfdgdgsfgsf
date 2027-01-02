#!/usr/bin/env bash
set -euo pipefail
python3 - <<'PY'
import json,pathlib
base=pathlib.Path("src/main/resources/assets/partygames")
j=json.loads((base/"sounds.json").read_text())
keys="magic drone arrival beam shield button ruin rain rift rocket bubble grow rewind snap".split()
for key in keys:
 id="events/story_finale_"+key
 assert j[id]["sounds"][0]["name"]=="partygames:"+id
 f=base/"sounds"/(id+".ogg")
 assert f.read_bytes().startswith(b"OggS") and f.stat().st_size>3000, f
assert "CC0" in pathlib.Path("docs/story-parade-audio.md").read_text()
print("Story parade audio: 14 registered local effects and original rain underscore verified")
PY
