#!/usr/bin/env bash
set -euo pipefail
d="$(mktemp -d)"
trap 'rm -rf "$d"' EXIT
p=src/main/java/uk/bendiebuildstudios/partygames
javac -d "$d" "$p/RhythmEngine.java" "$p/RideBrowsePreviewGate.java" "$p/RideAuthoredLightInheritance.java" "$p/RideBundledAssets.java" tests/RideBrowseLightsSmoke.java
java -cp "$d:src/main/resources" uk.bendiebuildstudios.partygames.RideBrowseLightsSmoke "$d"
python3 - <<'PY'
from pathlib import Path
p=Path('src/main/java/uk/bendiebuildstudios/partygames')
core=(p/'PartyRhythmRide.java').read_text();screen=(p/'PartyRhythmRideScreen.java').read_text()
assert 'RideAuthoredLightInheritance.merge(' in core and 'RideBundledAssets.matchesRecording(' in core
assert 'literal("lightsstatus")' in core and 'literal("lightssongs")' in core
assert 'var focus=listFocus(list);autoPreview(focus);' in screen
assert 'autoPreview(focus);' in screen and 'coverHover(' not in screen
assert 'featureBadges(g,song,badgeRight,yy+2' in screen
assert '★ LIGHTS' in screen and 'LYRICS' in screen
assert 'private final RideBrowsePreviewGate previewGate' in screen
assert 'previewGate.ready(System.nanoTime())' in screen
assert 'void removed(){stopPreview();' in screen
print('Light badges and automatic preview entry hooks validated')
PY
