#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
javac -d "$tmp" src/main/java/uk/bendiebuildstudios/partygames/HotPotatoMapPolicy.java tests/HotPotatoMapSmoke.java
java -cp "$tmp" HotPotatoMapSmoke
