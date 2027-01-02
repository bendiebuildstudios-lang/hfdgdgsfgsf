#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
TMP="$(mktemp -d)"; trap 'rm -rf "$TMP"' EXIT
PKG=uk/bendiebuildstudios/partygames
mkdir -p "$TMP/$PKG"
cp "$ROOT/src/main/java/$PKG/"{TowerPerspectiveProjection,TowerPartialGeometry,TowerHybridProjection,TowerProjectionMarkers,TowerSideProjection}.java "$TMP/$PKG/"
cat > "$TMP/$PKG/TowerDirectFaceRegression.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
import java.util.*;
public class TowerDirectFaceRegression {
    public static void main(String[] args){
        // The reported oak face in captured Tower V6: original SOUTH neighbor is AIR,
        // and the saved marker immediately in front points to this exact face.
        var face=new TowerPerspectiveProjection.Face(-126,3,10,0,0,1);
        var seed=new TowerProjectionMarkers.Seed(44,63,23);
        var mask=new TowerProjectionMarkers.Mask(List.of(TowerProjectionMarkers.pack(seed.x(),seed.y(),seed.z())),false,4);
        if(!TowerProjectionMarkers.pointsToward(Set.of(seed),44,63,22,0,0,1)||
                !TowerProjectionMarkers.expanded(mask,91,83,103).contains(TowerProjectionMarkers.pack(44,63,22)))throw new AssertionError("exact adjacent SOUTH marker");
        var patches=TowerPartialGeometry.patches(TowerPartialGeometry.FULL,face);
        if(patches.size()!=1)throw new AssertionError("cube face");
        var patch=patches.getFirst();
        if(!TowerPartialGeometry.exposed(patch,face,TowerPartialGeometry.AIR).equals(patches))throw new AssertionError("original AIR must retain entire oak face");
        if(!TowerPartialGeometry.exposed(patch,face,TowerPartialGeometry.FULL).isEmpty()||
            !TowerPartialGeometry.exposed(patch,face,null).isEmpty())throw new AssertionError("solid/unloaded must not be painted through");
        var slab=List.of(new TowerPartialGeometry.Box(0,0,0,1,.5,1));
        var partial=TowerPartialGeometry.exposed(patch,face,slab);
        double area=partial.stream().mapToDouble(x->4*x.halfU()*x.halfV()).sum();
        if(Math.abs(area-.5)>1e-9||partial.stream().anyMatch(x->x.y()<.5))throw new AssertionError("slab exposes top half, not entire face");
        var recessed=List.of(new TowerPartialGeometry.Box(0,0,.5,1,1,1));
        if(!TowerPartialGeometry.exposed(patch,face,recessed).equals(patches))throw new AssertionError("neighbor with recessed boundary leaves face exposed");
        var direct=List.of(List.of("upper-owned","upper-extra"),List.of("second-direct"));
        var broad=List.of(List.of("broad1","broad1-extra"),List.of("broad2"),List.of("broad3"));
        var chosen=TowerSideProjection.choosePrioritized(direct,broad,2);
        if(!chosen.selected().equals(List.of("upper-owned","second-direct"))||chosen.missedFaces()!=3)throw new AssertionError("direct faces before broad radius");
        chosen=TowerSideProjection.choosePrioritized(direct,broad,5);
        if(!chosen.selected().equals(List.of("upper-owned","second-direct","broad1","broad2","broad3")))throw new AssertionError("all first face patches before any extra");
        chosen=TowerSideProjection.choosePrioritized(direct,broad,6);
        if(chosen.selected().size()!=6||!chosen.selected().contains("upper-extra"))throw new AssertionError("direct extra before broad extra");
        // Captured original baseline had 9 quads on this face; preserve those already-mapped tiles.
        var historical=TowerProjectionMarkers.appendBudget(20954,36864,8175);
        if(historical.retained()!=20954||historical.available()!=15910||historical.omitted()!=0)throw new AssertionError("historical capture budget");
        System.out.println("Tower exact direct marker, boundary clipping, retention and priority tests passed");
    }
}
JAVA
javac -d "$TMP/out" "$TMP/$PKG/"*.java
java -cp "$TMP/out" uk.bendiebuildstudios.partygames.TowerDirectFaceRegression
