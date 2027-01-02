#!/usr/bin/env bash
set -euo pipefail
repo="$(cd "$(dirname "$0")/.." && pwd)"
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
javac -d "$tmp" "$repo/src/main/java/uk/bendiebuildstudios/partygames/ToyManiaRules.java" "$repo/tests/ToyManiaSmoke.java"
java -cp "$tmp" uk.bendiebuildstudios.partygames.ToyManiaSmoke


javac -d "$tmp" "$repo/src/main/java/uk/bendiebuildstudios/partygames/RidePathRecording.java" "$repo/src/main/java/uk/bendiebuildstudios/partygames/BuzzRideRoute.java" "$repo/tests/BuzzRideRouteSmoke.java"
java -cp "$tmp" uk.bendiebuildstudios.partygames.BuzzRideRouteSmoke
