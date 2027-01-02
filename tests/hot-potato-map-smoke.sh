#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
javac -d "$tmp" src/main/java/uk/bendiebuildstudios/partygames/HotPotatoMapPolicy.java tests/HotPotatoMapSmoke.java src/main/java/uk/bendiebuildstudios/partygames/ArenaTravelPolicy.java tests/ArenaTravelPolicySmoke.java
java -cp "$tmp" HotPotatoMapSmoke

java -cp "$tmp" uk.bendiebuildstudios.partygames.ArenaTravelPolicySmoke

javac -d "$tmp" src/main/java/uk/bendiebuildstudios/partygames/AmongRoundRules.java tests/AmongRoundRulesSmoke.java
java -cp "$tmp" uk.bendiebuildstudios.partygames.AmongRoundRulesSmoke

javac -d "$tmp" src/main/java/uk/bendiebuildstudios/partygames/HotPotatoPunchPolicy.java tests/HotPotatoPunchSmoke.java
java -cp "$tmp" uk.bendiebuildstudios.partygames.HotPotatoPunchSmoke
