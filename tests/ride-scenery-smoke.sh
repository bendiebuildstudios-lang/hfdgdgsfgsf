#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
build=$(mktemp -d)
trap 'rm -rf "$build"' EXIT
javac -d "$build" src/main/java/uk/bendiebuildstudios/partygames/RideScenery.java tests/RideScenerySmoke.java
java -cp "$build" uk.bendiebuildstudios.partygames.RideScenerySmoke
