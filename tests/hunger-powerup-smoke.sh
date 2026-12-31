#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
javac -d "$TMP" src/main/java/uk/bendiebuildstudios/partygames/HungerPowerupTimers.java tests/HungerPowerupSmoke.java
java -cp "$TMP" HungerPowerupSmoke
