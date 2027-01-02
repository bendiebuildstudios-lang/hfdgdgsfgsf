#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
gson="${GSON_JAR:-$(find "${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2/files-2.1/com.google.code.gson/gson" -name 'gson-*.jar' ! -name '*sources*' ! -name '*javadoc*' -print -quit)}"
test -f "$gson"
javac -cp "$gson" -d "$out" src/main/java/uk/bendiebuildstudios/partygames/RideSaberConfig.java tests/RideSaberConfigSmoke.java
java -cp "$out:$gson" uk.bendiebuildstudios.partygames.RideSaberConfigSmoke
