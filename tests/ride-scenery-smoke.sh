#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
build=$(mktemp -d)
trap 'rm -rf "$build"' EXIT
javac -d "$build" src/main/java/uk/bendiebuildstudios/partygames/{RideScenery,RideScenery3D,RideRouteVisual,RidePremiumTargets,RideSweepPcm,RideHitGain,RideDisneyCollection,RideDisneyScenery,RideFilmRoute}.java tests/{RideScenerySmoke,RideSweepPcmSmoke,RideDisneySmoke,RideFilmRouteSmoke}.java
java -cp "$build" uk.bendiebuildstudios.partygames.RideScenerySmoke
java -cp "$build" uk.bendiebuildstudios.partygames.RideSweepPcmSmoke

javac -d "$build" src/main/java/uk/bendiebuildstudios/partygames/{RhythmEngine,RideAimPunch,RideNoteVisual}.java tests/RideAimPunchSmoke.java
java -cp "$build" uk.bendiebuildstudios.partygames.RideAimPunchSmoke
