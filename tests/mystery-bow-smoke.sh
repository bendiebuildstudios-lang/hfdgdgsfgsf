#!/usr/bin/env bash
set -euo pipefail
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
javac -d "$tmp" src/main/java/uk/bendiebuildstudios/partygames/MysteryBowDraw.java tests/MysteryBowDrawSmoke.java
java -cp "$tmp" uk.bendiebuildstudios.partygames.MysteryBowDrawSmoke
