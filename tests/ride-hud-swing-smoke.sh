#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
TMP="$(mktemp -d)";trap 'rm -rf "$TMP"' EXIT
P="$TMP/uk/bendiebuildstudios/partygames";mkdir -p "$P"
cp "$ROOT/src/main/java/uk/bendiebuildstudios/partygames/RideHudSwing.java" "$P/"
cat > "$P/RideHudSwingTest.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
final class RideHudSwingTest{
 static void ok(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args){
  for(int h:new int[]{90,180,300,540,1080})for(int side=0;side<2;side++){
   int size=Math.max(32,Math.min(64,h/4));
   double up=RideHudSwing.tipY(h,size,side,0),down=RideHudSwing.tipY(h,size,side,.22f);
   ok(down>up+size*.8&&down<h);
   double last=up;
   for(int i=1;i<=220;i++){double y=RideHudSwing.tipY(h,size,side,i/1000f);ok(y>=last-.001);last=y;}
   for(int i=221;i<=1000;i++){double y=RideHudSwing.tipY(h,size,side,i/1000f);ok(y<=last+.001);last=y;}
   ok(Math.abs(last-up)<.0001&&RideHudSwing.amount(0)==0&&RideHudSwing.amount(1)==0);
   ok(Math.abs(RideHudSwing.angle(0,1)+RideHudSwing.angle(1,1))<.0001);
  }
  System.out.println("2D raised rest, fast descending swing, mirrored hands and upward recovery PASS");
 }
}
JAVA
javac -d "$TMP/out" $(find "$TMP" -name '*.java')
java -cp "$TMP/out" uk.bendiebuildstudios.partygames.RideHudSwingTest
python3 - "$ROOT" <<'PY'
from pathlib import Path
import sys
p=Path(sys.argv[1])/"src/main/java/uk/bendiebuildstudios/partygames"
s=(p/"PartyRhythmRideCosmetics.java").read_text()
assert "boolean twoD=tunnel&&!preview;" in s
assert "twoD?RideHudSwing.pivotY(h,size,downstroke):h-size*.34f-whip*size*.75f" in s
assert "twoD?RideHudSwing.angle(side,downstroke)" in s
assert "fit.roll()" in s and "fit.hudDepth()" in s
assert "if(!preview&&hideHeldVisuals()){" in s
assert "player.getSkin().body().texturePath()" in s and "renderSkinArms2D(g)" in s
assert "case PUNCH_GLOVES,BEAT_SABER->true;" in s
assert "int u=side==0?36:44,v=side==0?52:20" in s
t=(p/"RideHitPresentation.java").read_text()
assert "double restY=hy+(near-hy)*.30;" in t and "ty=iy+(hy0-iy)*amount" in t
assert t.count("case PUNCH_GLOVES->{}")==2 and "punchTip(" not in t
print("2D-only swing integration, exact contact, preview/3D/hide rules PASS")
PY
