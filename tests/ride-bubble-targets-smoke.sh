#!/usr/bin/env bash
set -euo pipefail
d="$(mktemp -d)"
trap 'rm -rf "$d"' EXIT
cat > "$d/RideScenery.java" <<'EOF'
package uk.bendiebuildstudios.partygames;
final class RideScenery{interface Paint{void rect(int x,int y,int w,int h,int c);}}
EOF
cat > "$d/RideScenery3D.java" <<'EOF'
package uk.bendiebuildstudios.partygames;
final class RideScenery3D{interface Boxes{void add(float x,float y,float z,float w,float h,float d,int c);}}
EOF
p=src/main/java/uk/bendiebuildstudios/partygames
javac -d "$d" "$d"/RideScenery*.java "$p/RideBubbleTargets.java" tests/RideBubbleTargetsSmoke.java
java -cp "$d" uk.bendiebuildstudios.partygames.RideBubbleTargetsSmoke
python3 - <<'PY'
from pathlib import Path
p=Path('src/main/java/uk/bendiebuildstudios/partygames')
shop=(p/'RideShop.java').read_text();screen=(p/'PartyRideShopScreen.java').read_text();preview=(p/'RideShop3DPreviewScreen.java').read_text();core=(p/'PartyRhythmRide.java').read_text()
assert 'RideBubbleTargets.ID,Category.BLOCK' in shop
assert 'ride_environment_underwater",Category.ENVIRONMENT,"Underwater","Original underwater environment • already available",0' in shop
assert 'boolean bubbleBlocks(){return RideBubbleTargets.ID.equals(equipped(Category.BLOCK));}' in shop
assert 'lockerOnly' in screen and 'filter(this::owned)' in screen and 'SWING ITEMS' in screen and 'BLOCK SKINS' in screen
assert 'RideBubbleTargets.draw3D(' in preview
assert 'RideShop.bubbleBlocks()' in core and 'RideBubbleTargets.draw2D(' in core and 'RideBubbleTargets.draw3D(' in core
print('Independent underwater/skin, locker and original render hooks validated')
PY
