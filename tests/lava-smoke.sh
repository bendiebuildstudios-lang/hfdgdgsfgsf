#!/usr/bin/env bash
set -euo pipefail
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
p=src/main/java/uk/bendiebuildstudios/partygames
javac -d "$tmp" "$p/LavaRules.java" "$p/LavaRaceState.java" tests/LavaSmoke.java
java -cp "$tmp" uk.bendiebuildstudios.partygames.LavaSmoke
