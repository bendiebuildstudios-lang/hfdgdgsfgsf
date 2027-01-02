#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
TMP="$(mktemp -d)"; trap 'rm -rf "$TMP"' EXIT
PKG=uk/bendiebuildstudios/partygames
mkdir -p "$TMP/$PKG"
cp "$ROOT/src/main/java/$PKG/"{TowerCoverageBudget,TowerPerspectiveProjection,TowerPartialGeometry,TowerHybridProjection,TowerProjectionMarkers,TowerSideProjection,TowerProjectionLight}.java "$TMP/$PKG/"
cat > "$TMP/$PKG/TowerFullCoverageSmoke.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
import java.util.*;
public class TowerFullCoverageSmoke {
    static void check(boolean value,String why){if(!value)throw new AssertionError(why);}
    public static void main(String[] args){
        // Original reported case: an eligible exposed face was missing with 36,864 cached tiles.
        check(TowerCoverageBudget.slots(36864,7000,36864,false)==0,"limited mode");
        check(TowerCoverageBudget.slots(36864,7000,36864,true)==7000,"full mode never starves eligible patches");
        int[] wanted=new int[7000];Arrays.fill(wanted,3);
        int[] refined=TowerCoverageBudget.refinement(wanted,36864,49152);
        check(Arrays.stream(refined).allMatch(x->x>=1),"each patch retained before refinement");
        check(TowerCoverageBudget.total(refined)<=49152-36864,"refine within atlas when possible");
        int[] beyond=new int[55000];Arrays.fill(beyond,4);
        refined=TowerCoverageBudget.refinement(beyond,60000,49152);
        check(Arrays.stream(refined).allMatch(x->x==1)&&TowerCoverageBudget.total(refined)==55000,"atlas overflow coalesces; does not omit geometry");
        check(TowerCoverageBudget.coarse(49151,9,49152),"later conforming faces coarsen rather than disappear");
        var direct=List.of(List.of("marked upper"));
        var broad=List.of(List.of("radius face one"),List.of("radius face two"));
        var selection=TowerSideProjection.choosePrioritized(direct,broad,TowerCoverageBudget.slots(36864,3,36864,true));
        check(selection.selected().size()==3&&selection.missedFaces()==0,"full marker allocation");
        // Standard preview must be an exact ordered prefix even if FULL discovers
        // an alternate coarse representation of the same already visible face.
        record Tile(String face,int sample,int priority){}
        var standard=new ArrayList<Tile>();
        for(int i=0;i<36864;i++)standard.add(new Tile("base"+(i/16),i,2));
        var discoveries=new ArrayList<Tile>();
        discoveries.add(new Tile("base0",999999,0)); // never replace a known tile or UV
        for(int i=0;i<16;i++)discoveries.add(new Tile("upper-right",i,0));
        for(int i=0;i<13000;i++)discoveries.add(new Tile("missing"+(i/2),i,1));
        var additive=TowerCoverageBudget.augment(standard,discoveries,Tile::face,Comparator.comparingInt(group->group.getFirst().priority()),49152);
        check(additive.tiles().subList(0,standard.size()).equals(standard),"all 36,864 original tiles and UVs preserved exactly");
        check(additive.tiles().size()<=49152&&additive.extraTiles()<=12288,"never disable detail globally");
        check(additive.tiles().stream().filter(x->x.face().equals("upper-right")).count()==16,"upper-right group receives complete priority");
        check(additive.tiles().stream().noneMatch(x->x.sample()==999999),"alternate coarse replacement ignored");
        check(additive.skippedFaces()>0,"actual bounded diagnostic omission reported");
        var capped=TowerCoverageBudget.augment(standard,discoveries,Tile::face,Comparator.comparingInt(group->group.getFirst().priority()),36864);
        check(capped.tiles().equals(standard)&&capped.extraTiles()==0,"no spare means unchanged standard");
        check(TowerCoverageBudget.standardPreference("36000")==36000&&TowerCoverageBudget.standardPreference("48000")==48000,"explicit numeric local choices");
        check(TowerCoverageBudget.standardPreference("full")==36000&&TowerCoverageBudget.standardPreference("unlimited")==36000&&TowerCoverageBudget.standardPreference("49152")==36000,"unsafe diagnostic or invalid preference resets to known good");
        // A marker directly below a slab must light the actual underside, not a fake full cube.
        var underside=new TowerPerspectiveProjection.Face(-126,3,10,0,-1,0);
        var seed=new TowerProjectionMarkers.Seed(44,62,22);
        check(TowerProjectionMarkers.pointsToward(Set.of(seed),44,63,22,0,-1,0),"downward explicit marker");
        var low=List.of(new TowerPartialGeometry.Box(0,0,0,1,.5,1));
        var high=List.of(new TowerPartialGeometry.Box(0,.5,0,1,1,1));
        var bottom=TowerPartialGeometry.patches(low,underside).getFirst();
        var raised=TowerPartialGeometry.patches(high,underside).getFirst();
        check(bottom.y()==0&&raised.y()==.5,"real slab underside locations");
        check(TowerPartialGeometry.exposed(bottom,underside,TowerPartialGeometry.AIR).size()==1,"air below visible");
        check(TowerPartialGeometry.exposed(bottom,underside,TowerPartialGeometry.FULL).isEmpty(),"buried shared underside not painted");
        check(TowerPartialGeometry.exposed(raised,underside,TowerPartialGeometry.FULL).size()==1,"top slab underside still has half-block air gap");
        check(underside.uAxis().cross(underside.vAxis()).y()==-1,"downward face basis orientation");
        int dark=0xff131010,dim=0xff554333,original=TowerProjectionLight.color(dim,1.65,null,.2,false);
        int enhanced=TowerProjectionLight.color(dim,1.65,null,.2,false,true);
        check((enhanced>>>24)>=(original>>>24),"character color more solid");
        check(TowerProjectionLight.color(dark,1.65,null,.2,false,true)==0,"black stays unlit");
        check(TowerProjectionLight.color(dark,1.65,null,.2,true,true)==TowerProjectionLight.color(dark,1.65,null,.2,true),"dark mask unchanged");
        check(TowerProjectionLight.color(dim,1.65,null,.2,false,false)==original,"off preserves baseline");
        System.out.println("Tower coverage discovery, exact standard preservation, bounded detail atlas, lower slabs and source-light regression passed");
    }
}
JAVA
javac -d "$TMP/out" "$TMP/$PKG/"*.java
java -cp "$TMP/out" uk.bendiebuildstudios.partygames.TowerFullCoverageSmoke
