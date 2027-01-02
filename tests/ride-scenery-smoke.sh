#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
build=$(mktemp -d)
trap 'rm -rf "$build"' EXIT
javac -d "$build" src/main/java/uk/bendiebuildstudios/partygames/{RideScenery,RideScenery3D,RideRouteVisual,RideSweepPcm,RideHitGain}.java tests/{RideScenerySmoke,RideSweepPcmSmoke}.java
java -cp "$build" uk.bendiebuildstudios.partygames.RideScenerySmoke
java -cp "$build" uk.bendiebuildstudios.partygames.RideSweepPcmSmoke

javac -d "$build" src/main/java/uk/bendiebuildstudios/partygames/{RhythmEngine,RideAimPunch}.java tests/RideAimPunchSmoke.java
java -cp "$build" uk.bendiebuildstudios.partygames.RideAimPunchSmoke
