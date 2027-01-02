#!/usr/bin/env bash
set -euo pipefail
d="$(mktemp -d)"
trap 'rm -rf "$d"' EXIT
p=src/main/java/uk/bendiebuildstudios/partygames
javac -d "$d" "$p/RideLyrics.java" "$p/RideLyricPhrases.java" tests/RideLyricPhrasesSmoke.java
java -cp "$d" uk.bendiebuildstudios.partygames.RideLyricPhrasesSmoke src/main/resources/assets/partygames/ride/bundled/lyrics/import_godzilla.lrc
python3 - <<'PY'
from pathlib import Path
s=Path('src/main/java/uk/bendiebuildstudios/partygames/PartyRhythmRide.java').read_text()
assert 'displayLyrics=RideLyricPhrases.prepare(lyrics,s.duration())' in s
assert 'displayLyrics=RideLyricPhrases.prepare(cues,song.duration())' in s
assert 'displayLyrics=RideLyricPhrases.EMPTY;calibrating=false' in s
assert 'displayLyrics.flights(lyricTime(t,false),flyingLyricLead)' in s
assert s.count('displayLyrics.current(lyricTime(t,true))')==2
assert 'var cues=lyricsFor(song.id())' in s
print('Both HUD channels, preview, stop reset and original editor source hooks validated')
PY
