#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
build=$(mktemp -d)
trap 'rm -rf "$build"' EXIT
gson=$(find "${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2/files-2.1/com.google.code.gson/gson" -name 'gson-*.jar' ! -name '*sources*' ! -name '*javadoc*' -print -quit)
if [ -z "$gson" ]; then echo 'Gson dependency missing: run Gradle build before this test.'; exit 1; fi
javac -cp "$gson" -d "$build" src/main/java/uk/bendiebuildstudios/partygames/RideSongLibrary.java tests/RideSongLibrarySmoke.java
java -cp "$build:$gson" uk.bendiebuildstudios.partygames.RideSongLibrarySmoke
