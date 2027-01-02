#!/usr/bin/env bash
set -euo pipefail
d="$(mktemp -d)"
trap 'rm -rf "$d"' EXIT
pkg=uk.bendiebuildstudios.partygames
cat > "$d/RideScenery.java" <<'EOF'
package uk.bendiebuildstudios.partygames;
final class RideScenery { interface Paint {void rect(int x,int y,int w,int h,int c);} }
EOF
cat > "$d/RideScenery3D.java" <<'EOF'
package uk.bendiebuildstudios.partygames;
final class RideScenery3D { interface Boxes {void add(float x,float y,float z,float w,float h,float d,int c);default void floor(float x,float y,float z,float w,float h,float d,int c){add(x,y,z,w,h,d,c);}} }
EOF
javac -d "$d" "$d/RideScenery.java" "$d/RideScenery3D.java" src/main/java/uk/bendiebuildstudios/partygames/{RideInfinityWarRoute,RideInfinityWarWorld}.java tests/RideInfinityWarSmoke.java
java -cp "$d" "$pkg.RideInfinityWarSmoke"
