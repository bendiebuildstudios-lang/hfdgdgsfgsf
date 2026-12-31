#!/usr/bin/env bash
set -euo pipefail
repo="$(cd "$(dirname "$0")/.." && pwd)"
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
gson="${GSON_JAR:-$tmp/gson.jar}"
if [ ! -f "$gson" ]; then
  curl -fLsS --max-time 60 https://repo.maven.apache.org/maven2/com/google/code/gson/gson/2.11.0/gson-2.11.0.jar -o "$gson"
  printf '%s  %s\n' '57928d6e5a6edeb2abd3770a8f95ba44dce45f3b23b7a9dc2b309c581552a78b' "$gson" | sha256sum -c -
fi
javac -cp "$gson" -d "$tmp" "$repo/src/main/java/uk/bendiebuildstudios/partygames/StageShowFrames.java" "$repo/tests/StageShowSmoke.java"
java -cp "$tmp:$gson" uk.bendiebuildstudios.partygames.StageShowSmoke "$repo/src/main/resources/assets/partygames"
