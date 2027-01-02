#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
TMP="$(mktemp -d)";trap 'rm -rf "$TMP"' EXIT
P="$TMP/uk/bendiebuildstudios/partygames";mkdir -p "$P"
SRC="$ROOT/src/main/java/uk/bendiebuildstudios/partygames"
cp "$SRC/"{RideArtistPacks,RideSongEntitlements,RideSongGroups,RideOwnershipMask}.java "$P/"
# Compile the exact atomic pack methods against a temporary in-memory wallet.
cat > "$P/PackProfileHarness.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
import java.util.*;
final class PackProfileHarness {
 static final Properties DATA=new Properties();
 static final Set<String> PLUNDER_OWNED=new HashSet<>();
 static final Map<String,Integer> customPrices=new HashMap<>();
 static boolean developerUnlocks,temporary,saveOk=true;
 static long rideOwnershipEpoch;
 static void load(){}
 static void expirePlunderTokenIfNeeded(){}
 static void migrateLegacyPass(){}
 static boolean permanentOwned(String id){return Boolean.parseBoolean(DATA.getProperty("owned."+id,"false"));}
 static boolean plunderActive(){return temporary;}
 static int bingold(){return Integer.parseInt(DATA.getProperty("bingold","300"));}
 static int shopPrice(String id,int base){return customPrices.getOrDefault(id,base);}
 static boolean save(){return saveOk;}
JAVA
for pattern in 'private static boolean validRidePack' 'private static boolean ownedRidePackEntry' 'static synchronized int rideSongPackPrice' 'static synchronized boolean buyRideSongPack'; do
 sed -n "/^    $pattern(/,/^    }/p" "$SRC/CosmeticProfile.java" >> "$P/PackProfileHarness.java"
done
echo '}' >> "$P/PackProfileHarness.java"
cat > "$P/RideArtistPackSmoke.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
import java.util.*;
public class RideArtistPackSmoke {
 static void ok(boolean b){if(!b)throw new AssertionError();}
 static RideSongEntitlements.Chart c(String id,String title,String artist,int price){return new RideSongEntitlements.Chart(id,title,artist,price);}
 static Properties copy(Properties p){var c=new Properties();c.putAll(p);return c;}
 public static void main(String[] args){
  var rows=List.of(c("dream_a","Lucid Dreams","Juice WRLD",0),c("dream_b","Lucid Dreams","Juice WRLD",0),
   c("robbery","Robbery","Juice Wrld",0),c("go","Come & Go","Juice WRLD ft. Marshmello",0),c("empty","Empty Out Your Pockets","Juice WRLD",0),
   c("sunflower","Sunflower","Post Malone, Swae Lee",0),c("circles","Circles","Post Malone",0),c("goodbyes","Goodbyes","Post Malone",0),
   c("stay_a","STAY","The Kid LAROI ft. Justin Bieber",0),c("stay_b","STAY","The Kid LAROI",0),
   c("what","What Just Happened","The Kid Laroi",0),c("miles","Thousand Miles","The Kid LAROI",0),c("nights","Nights Like This","The Kid LAROI",0),
   c("guest","Robbery","Other Artist feat. Juice WRLD",0),c("paid","Lucid Dreams","Juice WRLD",300));
  var all=RideSongEntitlements.build(rows,100);var packs=RideArtistPacks.curate(all.offers());ok(packs.size()==3);
  var juice=packs.get(0);ok(juice.songs().stream().map(RideSongEntitlements.Offer::title).toList().equals(List.of("Lucid Dreams","Robbery","Come & Go")));
  ok(packs.get(1).songs().size()==3&&packs.get(2).songs().size()==3);
  ok(packs.stream().flatMap(p->p.songs().stream()).noneMatch(o->o.separatelyPriced()||o.representative().equals("guest")));
  ok(juice.songs().get(0).variants().size()==2&&packs.get(2).songs().get(0).variants().size()==2);
  ok(!RideArtistPacks.primaryCredit("Eminem feat. Juice WRLD","Juice WRLD"));
  ok(RideArtistPacks.primaryCredit("The Kid LAROI ft. Justin Bieber","The Kid LAROI"));
  ok(RideArtistPacks.discountedTotal(300)==240&&RideArtistPacks.discountedTotal(200)==160&&RideArtistPacks.discountedTotal(0)==0&&RideArtistPacks.discountedTotal(Long.MAX_VALUE)==Integer.MAX_VALUE);
  Map<String,Integer> prices=new LinkedHashMap<>();juice.songs().forEach(o->prices.put(o.entitlement(),o.price()));
  String one=juice.songs().get(0).entitlement(),two=juice.songs().get(1).entitlement(),three=juice.songs().get(2).entitlement();
  var p=PackProfileHarness.DATA;p.setProperty("bingold","500");p.setProperty("owned.wolf","true");p.setProperty("owned."+one,"true");
  ok(PackProfileHarness.rideSongPackPrice(prices)==160);
  ok(!PackProfileHarness.buyRideSongPack(prices,240)&&PackProfileHarness.bingold()==500);
  ok(PackProfileHarness.buyRideSongPack(prices,160)&&PackProfileHarness.bingold()==340);
  ok(PackProfileHarness.rideSongPackPrice(prices)==0&&PackProfileHarness.buyRideSongPack(prices,0)&&PackProfileHarness.bingold()==340);
  ok(Boolean.parseBoolean(p.getProperty("owned."+two))&&Boolean.parseBoolean(p.getProperty("owned."+three))&&p.getProperty("owned.wolf").equals("true"));
  // The reset masks a real group but never changes its underlying receipt.
  var plan=RideOwnershipMask.plan(p,prices.keySet(),Set.of(),false);ok(RideOwnershipMask.apply(p,plan));
  ok(!PackProfileHarness.buyRideSongPack(prices,240)&&PackProfileHarness.bingold()==340);
  PackProfileHarness.temporary=true;ok(PackProfileHarness.buyRideSongPack(prices,0)&&PackProfileHarness.PLUNDER_OWNED.size()==3&&PackProfileHarness.bingold()==340);
  PackProfileHarness.PLUNDER_OWNED.clear();PackProfileHarness.temporary=false;
  ok(RideOwnershipMask.undo(p)&&PackProfileHarness.rideSongPackPrice(prices)==0&&PackProfileHarness.bingold()==340);
  // No paid charge if a displayed-free token expires before clicking.
  p.remove("owned."+two);p.remove("owned."+three);ok(!PackProfileHarness.buyRideSongPack(prices,0)&&PackProfileHarness.bingold()==340);
  PackProfileHarness.customPrices.put(two,250);ok(PackProfileHarness.rideSongPackPrice(prices)==280);
  Properties before=copy(p);PackProfileHarness.saveOk=false;
  ok(!PackProfileHarness.buyRideSongPack(prices,280)&&p.equals(before)&&PackProfileHarness.PLUNDER_OWNED.isEmpty());
  PackProfileHarness.temporary=true;ok(!PackProfileHarness.buyRideSongPack(prices,0)&&p.equals(before)&&PackProfileHarness.PLUNDER_OWNED.isEmpty());
  PackProfileHarness.saveOk=true;ok(PackProfileHarness.buyRideSongPack(prices,0)&&PackProfileHarness.PLUNDER_OWNED.size()==2&&PackProfileHarness.bingold()==340);
  PackProfileHarness.PLUNDER_OWNED.clear();PackProfileHarness.temporary=false;
  ok(!PackProfileHarness.permanentOwned(two)&&!PackProfileHarness.permanentOwned(three));
  ok(!PackProfileHarness.buyRideSongPack(Map.of("wolf",100,one,100),80));
  System.out.println("Curated artist packs: actual title/credit selection, grouped variants, remaining-only discount, no duplicate charge, token-expiry guard, temporary reset and rollback all passed.");
 }
}
JAVA
javac -d "$TMP/out" $(find "$TMP" -name '*.java')
java -cp "$TMP/out" uk.bendiebuildstudios.partygames.RideArtistPackSmoke
