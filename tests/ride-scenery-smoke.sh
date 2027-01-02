#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
build=$(mktemp -d)
trap 'rm -rf "$build"' EXIT
javac -d "$build" src/main/java/uk/bendiebuildstudios/partygames/{RideScenery,RideScenery3D,RideRouteVisual,RidePremiumTargets,RideSweepPcm,RideHitGain,RideDisneyCollection,RideDisneyScenery,RideFilmRoute,ToyStoryRideRoute,RideAvengersCity,RideBigHeroRoute,RideBaymaxFlyby,RideCarsRoute,PiratesRideRoute,RideDeadpoolRoute,RideStitchRoute,RideInfinityWarRoute,RideNaturalWorlds,RideNatureScenery,RideClassicRoutes,RideTangledRoute,RideAdventureRoutes}.java tests/{RideScenerySmoke,RideSweepPcmSmoke,RideDisneySmoke,RideFilmRouteSmoke,ToyStoryRideRouteSmoke,RideCarsRouteSmoke,PiratesRideRouteSmoke,RideNatureScenerySmoke,RideTangledRouteSmoke,RideAdventureRoutesSmoke}.java src/test/java/uk/bendiebuildstudios/partygames/{RideClassicRoutesSmoke,RideBigHeroRouteSmoke}.java
java -cp "$build" uk.bendiebuildstudios.partygames.RideScenerySmoke
java -cp "$build" uk.bendiebuildstudios.partygames.ToyStoryRideRouteSmoke
java -cp "$build" uk.bendiebuildstudios.partygames.PiratesRideRouteSmoke
java -cp "$build" uk.bendiebuildstudios.partygames.RideNatureScenerySmoke
java -cp "$build" uk.bendiebuildstudios.partygames.RideTangledRouteSmoke
java -cp "$build" uk.bendiebuildstudios.partygames.RideAdventureRoutesSmoke
java -cp "$build" uk.bendiebuildstudios.partygames.RideClassicRoutesSmoke
java -cp "$build" uk.bendiebuildstudios.partygames.RideBigHeroRouteSmoke
java -cp "$build" uk.bendiebuildstudios.partygames.RideSweepPcmSmoke

javac -d "$build" src/main/java/uk/bendiebuildstudios/partygames/{RhythmEngine,RideAimPunch,RideNoteVisual}.java tests/RideAimPunchSmoke.java
java -cp "$build" uk.bendiebuildstudios.partygames.RideAimPunchSmoke
