#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
javac -d "$tmp" src/main/java/uk/bendiebuildstudios/partygames/RideBundledAssets.java src/main/java/uk/bendiebuildstudios/partygames/RideLyrics.java tests/RideBundledAssetsSmoke.java
java -cp "$tmp:src/main/resources" uk.bendiebuildstudios.partygames.RideBundledAssetsSmoke
