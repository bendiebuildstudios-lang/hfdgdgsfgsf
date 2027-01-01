#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
javac -d "$tmp" src/main/java/uk/bendiebuildstudios/partygames/AlbumCatalog.java tests/AlbumCatalogSmoke.java
java -ea -cp "$tmp" uk.bendiebuildstudios.partygames.AlbumCatalogSmoke
