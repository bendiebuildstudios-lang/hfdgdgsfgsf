#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
TMP="$(mktemp -d)";trap 'rm -rf "$TMP"' EXIT
P="$TMP/uk/bendiebuildstudios/partygames";mkdir -p "$P"
cp "$ROOT/src/main/java/uk/bendiebuildstudios/partygames/"{RideSongGroups,RideSongEntitlements,RideOwnershipMask}.java "$P/"
cat > "$P/RideSongEntitlementSmoke.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
import java.util.*;
public class RideSongEntitlementSmoke {
 static void ok(boolean b){if(!b)throw new AssertionError();}
 static RideSongEntitlements.Chart c(String id,String title,String artist,int price){return new RideSongEntitlements.Chart(id,title,artist,price);}
 public static void main(String[] args){
  var charts=new ArrayList<>(List.of(
   c("stay_a","STAY","The Kid Laroi, Justin Bieber",0),c("stay_b","Stay","The Kid Laroi & Justin Bieber",0),
   c("dream_a","Lucid Dreams","Juice WRLD",0),c("dream_b","Lucid dreams","Juice WRLD feat. credit",0),
   c("exact_a","Song A","Artist",0),c("exact_b","Song A","Artist",0),
   c("unknown_a","Mystery","",0),c("unknown_b","Mystery","",0),
   c("library_stay","STAY","The Kid Laroi, Justin Bieber",350)
  ));
  var catalog=RideSongEntitlements.build(charts,100);var map=catalog.entitlementByChart();
  ok(catalog.offers().size()==6&&map.size()==9);
  ok(map.get("stay_a").equals(map.get("stay_b"))&&map.get("dream_a").equals(map.get("dream_b"))&&map.get("exact_a").equals(map.get("exact_b")));
  ok(!map.get("unknown_a").equals(map.get("unknown_b"))&&!map.get("library_stay").equals(map.get("stay_a")));
  var explicit=catalog.offers().stream().filter(o->o.representative().equals("library_stay")).findFirst().orElseThrow();
  ok(explicit.price()==350&&explicit.separatelyPriced()&&explicit.variants().size()==1&&!catalog.grandfatherIds().contains(explicit.entitlement()));
  var defaultStay=catalog.offers().stream().filter(o->o.representative().equals("stay_a")).findFirst().orElseThrow();
  ok(defaultStay.price()==100&&defaultStay.variants().size()==2&&!defaultStay.separatelyPriced());
  Collections.reverse(charts);ok(catalog.equals(RideSongEntitlements.build(charts,100)));
  charts.add(c("aaa_stay","STAY","The Kid Laroi",0));var expanded=RideSongEntitlements.build(charts,100);
  ok(expanded.entitlementByChart().get("aaa_stay").equals(defaultStay.entitlement()));
  // Real legacy receipt for only the alternate variant migrates once.
  Properties profile=new Properties();profile.setProperty("owned.ride_song_stay_b","true");
  profile.setProperty("bingold","400");profile.setProperty("owned.wolf","true");
  ok(RideOwnershipMask.migrateGroups(profile,catalog.legacyIds(),Set.of()));
  String group=map.get("stay_a");ok(Boolean.parseBoolean(profile.getProperty("owned."+group)));
  ok(!RideOwnershipMask.migrateGroups(profile,catalog.legacyIds(),Set.of()));
  var plan=RideOwnershipMask.plan(profile,catalog.grandfatherIds(),Set.of(),false);
  ok(plan.ids().equals(Set.of(group))&&RideOwnershipMask.apply(profile,plan));
  for(String variant:List.of("stay_a","stay_b"))ok(RideOwnershipMask.masked(profile,map.get(variant)));
  ok(Boolean.parseBoolean(profile.getProperty("owned.ride_song_stay_b"))&&profile.getProperty("bingold").equals("400")&&profile.getProperty("owned.wolf").equals("true"));
  ok(!RideOwnershipMask.migrateGroups(profile,catalog.legacyIds(),Set.of())&&RideOwnershipMask.masked(profile,group));
  ok(RideOwnershipMask.undo(profile)&&!RideOwnershipMask.masked(profile,group));
  // A protected older gift receipt upgrades the group without destroying a
  // legacy receipt and excludes its entire group from the shop testing mask.
  Properties gift=new Properties();gift.setProperty("owned.ride_song_dream_b","true");RideOwnershipMask.markReward(gift,"ride_song_dream_b");
  ok(RideOwnershipMask.migrateGroups(gift,catalog.legacyIds(),Set.of()));
  ok(RideOwnershipMask.markedReward(gift,map.get("dream_a")));
  ok(RideOwnershipMask.plan(gift,catalog.grandfatherIds(),Set.of(),false).ids().isEmpty());
  // From a true fresh profile, only explicit purchase or a migration from
  // a genuine receipt grants the stable product; no hidden free variant grant.
  Properties fresh=new Properties();RideOwnershipMask.grandfather(fresh,List.of());
  ok(!RideOwnershipMask.grandfather(fresh,catalog.grandfatherIds()));
  ok(!RideOwnershipMask.migrateGroups(fresh,catalog.legacyIds(),Set.of()));
  ok(!fresh.containsKey("owned."+group));
  System.out.println("Song groups: one stable entitlement per supplied recording; all default variants share ownership/mask, explicit paid library rows and protected rewards preserved.");
 }
}
JAVA
javac -d "$TMP/out" $(find "$TMP" -name '*.java')
java -cp "$TMP/out" uk.bendiebuildstudios.partygames.RideSongEntitlementSmoke
