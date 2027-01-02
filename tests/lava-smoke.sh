#!/usr/bin/env bash
set -euo pipefail
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
p=src/main/java/uk/bendiebuildstudios/partygames
javac -d "$tmp" "$p/LavaRules.java" "$p/LavaRaceState.java" "$p/LavaFloorGeometry.java" "$p/NightShowHideBounds.java" "$p/LavaDragonMotion.java" tests/LavaSmoke.java tests/LavaFloorGeometrySmoke.java tests/LavaDragonMotionSmoke.java
java -cp "$tmp" uk.bendiebuildstudios.partygames.LavaSmoke

java -cp "$tmp" uk.bendiebuildstudios.partygames.LavaFloorGeometrySmoke
java -cp "$tmp" uk.bendiebuildstudios.partygames.LavaDragonMotionSmoke
