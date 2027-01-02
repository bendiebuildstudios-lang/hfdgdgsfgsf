#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
TMP="$(mktemp -d)";trap 'rm -rf "$TMP"' EXIT
P="$TMP/uk/bendiebuildstudios/partygames";mkdir -p "$P"
SRC="$ROOT/src/main/java/uk/bendiebuildstudios/partygames"
cp "$SRC/RideOwnershipMask.java" "$P/"
# Compile the actual profile ownership/purchase/equipment methods in isolation
# against the filesystem/payment state stubs below, never a real wallet.
cat > "$P/ProfileHarness.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
import java.util.*;
final class ProfileHarness {
 static final Properties DATA=new Properties();
 static final Set<String> PLUNDER_OWNED=new HashSet<>();
 static boolean developerUnlocks,temporary,saveOk=true;
 static long rideOwnershipEpoch;
 static void load(){}
 static void expirePlunderTokenIfNeeded(){}
 static void migrateLegacyPass(){}
 static boolean isCustomHat(String id){return false;}
 static Object customHat(String id){return null;}
 static boolean permanentOwned(String id){return Boolean.parseBoolean(DATA.getProperty("owned."+id,"false"));}
 static boolean plunderActive(){return temporary;}
 static int bingold(){return Integer.parseInt(DATA.getProperty("bingold","300"));}
 static boolean save(){return saveOk;}
JAVA
sed -n '/^    public static synchronized boolean isOwned(String id) {/,/^    }/p' "$SRC/CosmeticProfile.java" >> "$P/ProfileHarness.java"
sed -n '/^    public static synchronized String rideEquipment(String category,String fallback){/,/^    }/p' "$SRC/CosmeticProfile.java" >> "$P/ProfileHarness.java"
sed -n '/^    public static synchronized boolean buyRideItem(String id,String category,int price){/,/^    }/p' "$SRC/CosmeticProfile.java" >> "$P/ProfileHarness.java"
echo '}' >> "$P/ProfileHarness.java"
cat > "$P/RideOwnershipSmoke.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
import java.util.*;
public class RideOwnershipSmoke {
 static void ok(boolean b){if(!b)throw new AssertionError();}
 static Properties copy(Properties p){var c=new Properties();c.putAll(p);return c;}
 public static void main(String[] args){
  final String song="ride_song_local",saber="ride_saber_plasma",crate="ride_block_neon",gift="ride_saber_royal",pass="ride_environment_nebula",historical="ride_environment_aurora";
  var p=ProfileHarness.DATA;p.setProperty("bingold","500");
  for(String id:List.of(song,saber,crate,gift,pass,historical,"wolf","checker_board_gold"))p.setProperty("owned."+id,"true");
  p.setProperty("rideEquip.saber",saber);p.setProperty("equipped","wolf");p.setProperty("checkerBoard","checker_board_gold");
  p.setProperty("giftInbox.abc.reward",gift);p.setProperty("passClaim.4.0."+historical+".revision.2","true");
  RideOwnershipMask.markReward(p,pass);
  Set<String> paid=Set.of(song,saber,crate,gift,pass,historical,"wolf","checker_board_gold");
  Properties original=copy(p);
  var plan=RideOwnershipMask.plan(p,paid,Set.of(crate),false);
  ok(plan.ids().equals(Set.of(song,saber))&&plan.songs()==1&&plan.cosmetics()==1&&plan.protectedCount()==4);
  ok(RideOwnershipMask.apply(p,plan)&&!RideOwnershipMask.apply(p,plan));
  for(String k:original.stringPropertyNames())ok(original.getProperty(k).equals(p.getProperty(k)));
  ok(!ProfileHarness.isOwned(song)&&!ProfileHarness.isOwned(saber));
  ok(ProfileHarness.isOwned(crate)&&ProfileHarness.isOwned(gift)&&ProfileHarness.isOwned(pass)&&ProfileHarness.isOwned(historical));
  ok(ProfileHarness.isOwned("wolf")&&ProfileHarness.isOwned("checker_board_gold"));
  ok(ProfileHarness.rideEquipment("saber","ride_saber_classic").equals("ride_saber_classic"));
  ok(!ProfileHarness.buyRideItem(song,"song",100)&&ProfileHarness.bingold()==500);
  ProfileHarness.developerUnlocks=true;ok(!ProfileHarness.isOwned(song));ProfileHarness.developerUnlocks=false;
  ProfileHarness.temporary=true;
  ok(ProfileHarness.buyRideItem(song,"song",100)&&ProfileHarness.buyRideItem(saber,"saber",200));
  ok(ProfileHarness.isOwned(song)&&ProfileHarness.isOwned(saber)&&ProfileHarness.bingold()==500);
  ok(ProfileHarness.rideEquipment("saber","ride_saber_classic").equals(saber));
  ProfileHarness.PLUNDER_OWNED.clear();ProfileHarness.temporary=false;
  ok(!ProfileHarness.isOwned(song)&&!ProfileHarness.isOwned(saber));
  ok(RideOwnershipMask.undo(p)&&!RideOwnershipMask.undo(p));
  ok(ProfileHarness.isOwned(song)&&ProfileHarness.isOwned(saber)&&ProfileHarness.bingold()==500);
  for(String k:original.stringPropertyNames())ok(original.getProperty(k).equals(p.getProperty(k)));
  ok(RideOwnershipMask.apply(p,RideOwnershipMask.plan(p,paid,Set.of(crate),false)));
  RideOwnershipMask.markReward(p,song);ok(ProfileHarness.isOwned(song)&&!RideOwnershipMask.masked(p,song));ok(RideOwnershipMask.undo(p));
  // A genuine unowned product may be bought once; a transaction failure rolls back.
  String fresh="ride_song_fresh";ok(ProfileHarness.buyRideItem(fresh,"song",100)&&ProfileHarness.bingold()==400);
  ok(ProfileHarness.buyRideItem(fresh,"song",100)&&ProfileHarness.bingold()==400);
  ProfileHarness.saveOk=false;ok(!ProfileHarness.buyRideItem("ride_song_failed","song",100)&&ProfileHarness.bingold()==400&&!ProfileHarness.isOwned("ride_song_failed"));
  ProfileHarness.saveOk=true;
  // Grandfather legacy installs once; brand-new profiles can mark an empty
  // migration to keep newly offered charts genuinely purchasable.
  var legacy=new Properties();ok(RideOwnershipMask.grandfather(legacy,List.of("ride_song_old","wolf")));
  ok(legacy.getProperty("owned.ride_song_old").equals("true")&&!legacy.containsKey("owned.wolf"));
  ok(!RideOwnershipMask.grandfather(legacy,List.of("ride_song_new"))&&!legacy.containsKey("owned.ride_song_new"));
  var newProfile=new Properties();ok(RideOwnershipMask.grandfather(newProfile,List.of()));
  ok(!RideOwnershipMask.grandfather(newProfile,List.of("ride_song_new"))&&!newProfile.containsKey("owned.ride_song_new"));
  System.out.println("Ride-only ownership mask: protected receipts, no duplicate charge, temporary purchase, undo, atomic failure and one-time legacy migration passed.");
 }
}
JAVA
javac -d "$TMP/out" $(find "$TMP" -name '*.java')
java -cp "$TMP/out" uk.bendiebuildstudios.partygames.RideOwnershipSmoke
# Verify core/shop integration retains the free Disney collection.
grep -Fq 'RideDisneyCollection.theme(song.id(),song.title(),song.artist())!=null)continue;' "$SRC/PartyRhythmRide.java"
grep -Fq 'PartyRhythmRide.disneyTheme(id)!=null||CosmeticProfile.isOwned(entitlementByChart.getOrDefault' "$SRC/RideShop.java"
grep -Fq 'if(RideShop.songUnlocked(song.id()))' "$SRC/PartyRhythmRide.java"
grep -Fq 'previewShopSong(String id' "$SRC/PartyRhythmRide.java"
