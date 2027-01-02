#!/usr/bin/env bash
set -euo pipefail
d="$(mktemp -d)"
trap 'rm -rf "$d"' EXIT
javac -d "$d" src/main/java/uk/bendiebuildstudios/partygames/RideCustomSaberData.java tests/RideCustomSaberSmoke.java
java -cp "$d" uk.bendiebuildstudios.partygames.RideCustomSaberSmoke "$d"
