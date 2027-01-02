#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
p="$tmp/src/uk/bendiebuildstudios/partygames"
mkdir -p "$p" "$tmp/src/net/fabricmc/loader/api" "$tmp/src/net/minecraft/world/item" "$tmp/config"
cp src/main/java/uk/bendiebuildstudios/partygames/{CosmeticProfile,CrateAnimationPlan,CheckerCatalog,TntTagCatalog,BuildBattleWallCatalog,RideOwnershipMask,RideArtistPacks,RideSongEntitlements,RideSongGroups}.java "$p/"
cat > "$tmp/src/net/fabricmc/loader/api/FabricLoader.java" <<'STUB'
package net.fabricmc.loader.api;
public final class FabricLoader {
  public static FabricLoader getInstance(){return new FabricLoader();}
  public java.nio.file.Path getConfigDir(){return java.nio.file.Path.of(System.getProperty("test.config"));}
}
STUB
cat > "$tmp/src/net/minecraft/world/item/ItemStack.java" <<'STUB'
package net.minecraft.world.item;
public class ItemStack {}
STUB
cat > "$p/HeldModel.java" <<'STUB'
package uk.bendiebuildstudios.partygames;
public class HeldModel {
  public static net.minecraft.world.item.ItemStack decode(String model,String item){return new net.minecraft.world.item.ItemStack();}
}
STUB
cat > "$p/ProfileSmoke.java" <<'TEST'
package uk.bendiebuildstudios.partygames;
import java.nio.file.*;
import java.util.*;
public final class ProfileSmoke {
  static void check(boolean result,String message){if(!result)throw new AssertionError(message);}
  public static void main(String[] args)throws Exception{
    Path path=Path.of(System.getProperty("test.config"),"party-games-cosmetics.properties");
    Properties legacy=new Properties();legacy.setProperty("bingold","1234");legacy.setProperty("wins","3");legacy.setProperty("owned.wolf","true");legacy.setProperty("equipped","wolf");
    try(var out=Files.newOutputStream(path)){legacy.store(out,"old save");}
    check(CosmeticProfile.bingold()==1234,"old wallet preserved");
    check(CosmeticProfile.battlePassTier()==3,"old XP migrated");
    check(!CosmeticProfile.claimBattlePass(4,0),"locked reward cannot claim");
    check(CosmeticProfile.claimBattlePass(1,0),"claim unlocked reward");
    check(!CosmeticProfile.claimBattlePass(1,0),"no double claim");
    check(CosmeticProfile.bingold()==1484,"claim grants currency once");
    check(CosmeticProfile.claimBattlePass(3,1),"second reward");
    check(CosmeticProfile.crateCount("crate_companion")==1,"crate granted");
    check(CosmeticProfile.applyRewardReceipt("gift-abc","bingold:200"),"gift receipt");
    check(CosmeticProfile.applyRewardReceipt("gift-abc","bingold:200"),"repeat receipt acknowledged");
    check(CosmeticProfile.bingold()==1684,"duplicate receipt does not pay twice");
    check(CosmeticProfile.buyCrateKey(50),"buy reusable key");
    check(CosmeticProfile.openCrate("crate_companion"),"open crate");
    check(CosmeticProfile.crateKeyCount()==1,"key unchanged");
    int balance=CosmeticProfile.bingold();
    check(CosmeticProfile.equippedBuildBattleWall().equals(BuildBattleWallCatalog.CLASSIC),"legacy wall default");
    check(!CosmeticProfile.buyOrEquip("buildbattle_wall_fake",0),"unknown wall rejected");
    check(CosmeticProfile.buyOrEquip("buildbattle_wall_marble",0),"wall purchased at canonical price");
    balance-=300;
    check(CosmeticProfile.bingold()==balance&&CosmeticProfile.isOwned("buildbattle_wall_marble")&&CosmeticProfile.equippedBuildBattleWall().equals("buildbattle_wall_marble")&&CosmeticProfile.equipped().equals("wolf"),"wall slot independent and price checked");
    check(CosmeticProfile.buyOrEquip("buildbattle_wall_marble",0)&&CosmeticProfile.bingold()==balance,"owned wall equips free");
    CosmeticProfile.setBattlePassColour("light_blue");check(CosmeticProfile.battlePassColour().equals("light_blue"),"palette persists");
    CosmeticProfile.buyOrEquip("animation_roll",0);
    check(CosmeticProfile.buyCrate("crate_rare",0),"stock before Plunder");
    CosmeticProfile.activatePlunderToken();
    check(CosmeticProfile.buyOrEquip("buildbattle_wall_gold",0)&&CosmeticProfile.bingold()==balance,"temporary wall free");
    check(CosmeticProfile.openCrate("crate_rare")&&CosmeticProfile.crateCount("crate_rare")==0,"borrowed opening");
    check(CosmeticProfile.buyOrEquip("animation_comet",100),"free token purchase");
    check(CosmeticProfile.bingold()==balance,"plunder free");
    check(CosmeticProfile.buyCrate("crate_mythic",100),"temporary crate");
    check(CosmeticProfile.openCrate("crate_mythic"),"open temporary crate");
    String permanentDrop=CosmeticProfile.lastCrateReward();
    var field=CosmeticProfile.class.getDeclaredField("plunderExpiresAt");field.setAccessible(true);field.setLong(null,System.currentTimeMillis()-1);
    CosmeticProfile.tick();
    check(!CosmeticProfile.isOwned("buildbattle_wall_gold")&&CosmeticProfile.equippedBuildBattleWall().equals("buildbattle_wall_marble"),"wall token expires to prior permanent wall");
    check(CosmeticProfile.crateCount("crate_rare")==1,"original crate restored");
    check(!CosmeticProfile.isOwned("animation_comet"),"temporary cosmetic expired");
    check(CosmeticProfile.crateAnimation().equals("animation_roll"),"previous animation restored");
    check(CosmeticProfile.isOwned(permanentDrop),"plunder crate drop survives original behavior");
    check(CosmeticProfile.crateCount("crate_mythic")==0,"temporary crate removed");
    CosmeticProfile.setDeveloperUnlocks(true);
    check(CosmeticProfile.bingold()==999999999,"developer wallet");
    CosmeticProfile.buyOrEquip("animation_portal",100);
    check(!CosmeticProfile.applyRewardReceipt("gift-developer","bingold:1"),"no redeem in dev save");
    CosmeticProfile.setDeveloperUnlocks(false);
    check(CosmeticProfile.bingold()==balance,"regular wallet preserved");
    check(!CosmeticProfile.isOwned("animation_portal"),"dev ownership isolated");
    check(CosmeticProfile.battlePassColour().equals("light_blue"),"regular palette restored");
    check(CosmeticProfile.claimBattlePass(2,0),"unclaimed slot retained");
    CosmeticProfile.setPetHatItem("minecraft:paper","Legacy","shop",0);
    CosmeticProfile.setPetHatModel("legacy-model");
    check(CosmeticProfile.buyOrEquip("custom_pet_hat",0),"legacy hat still equippable");
    String a=CosmeticProfile.registerCustomHat("TopHat","minecraft:stick","model-a","shop",0);
    String b=CosmeticProfile.registerCustomHat("Crown","minecraft:gold_ingot","model-b","shop",0);
    check(!a.isBlank()&&!b.isBlank()&&!a.equals(b),"different hats have unique IDs");
    check(CosmeticProfile.customHat("custom_pet_hat").model().equals("legacy-model"),"legacy model preserved");
    check(CosmeticProfile.customHat(a).model().equals("model-a"),"first model preserved");
    check(CosmeticProfile.registerCustomHat("TopHat","minecraft:paper","model-a2","shop",0).equals(a),"same name updates only its model");
    check(CosmeticProfile.customHat(b).model().equals("model-b"),"unrelated model preserved");
    check(CosmeticProfile.buyOrEquip("wolf",0)&&CosmeticProfile.buyOrEquip(a,0),"first pet equipped");
    check(CosmeticProfile.grantPermanentReward("mini_bee"),"second pet granted");
    check(CosmeticProfile.buyOrEquip("mini_bee",0)&&CosmeticProfile.buyOrEquip(b,0),"second pet equipped");
    check(CosmeticProfile.equippedAccessoryForPet("wolf").equals(a),"wolf kept hat");
    check(CosmeticProfile.equippedAccessoryForPet("mini_bee").equals(b),"bee kept hat");
    check(CosmeticProfile.setHatFit("wolf",a,.42,.7),"per-species fit");
    check(CosmeticProfile.hatFit("wolf",a).height()==.42&&CosmeticProfile.hatFit("mini_bee",a).height()==.31,"fit isolated");
    var catalogLoaded=CosmeticProfile.class.getDeclaredField("catalogLoaded");catalogLoaded.setAccessible(true);catalogLoaded.setBoolean(null,false);
    var catalog=CosmeticProfile.class.getDeclaredField("CATALOG");catalog.setAccessible(true);((Properties)catalog.get(null)).clear();
    check(CosmeticProfile.customHat(a).model().equals("model-a2"),"catalog reload preserved first model");
    check(CosmeticProfile.hatFit("wolf",a).height()==.42,"fit persisted");
    String c=CosmeticProfile.registerCustomHat("PassHat1","minecraft:paper","model-c","battlepass",3);
    String d=CosmeticProfile.registerCustomHat("PassHat2","minecraft:paper","model-d","battlepass",3);
    check(CosmeticProfile.battlePassBonusRemaining(3)==2,"two new bonus hats, prior crate still claimed");
    check(CosmeticProfile.claimBattlePass(3,1)&&CosmeticProfile.claimBattlePass(3,1)&&!CosmeticProfile.claimBattlePass(3,1),"two manual bonus claims");
    check(CosmeticProfile.isOwned(c)&&CosmeticProfile.isOwned(d),"both battle pass hats granted");
    check(CosmeticProfile.removeCustomHat("TopHat")&&CosmeticProfile.customHat(b)!=null,"remove only selected hat");
    check(CosmeticProfile.buyCrate("crate_rare",0),"buy another crate");
    Path block=path.resolveSibling(path.getFileName()+".tmp");
    Files.createDirectory(block);
    int crates=CosmeticProfile.crateCount("crate_rare"),keys=CosmeticProfile.crateKeyCount();
    List<String> before=CosmeticProfile.cratePool("crate_rare").stream().map(r->r[0]).toList();
    check(!CosmeticProfile.openCrate("crate_rare"),"failed save cancels reward");
    check(CosmeticProfile.crateCount("crate_rare")==crates&&CosmeticProfile.crateKeyCount()==keys,"failed save preserves crate and key");
    check(CosmeticProfile.cratePool("crate_rare").stream().map(r->r[0]).toList().equals(before),"failed save preserves ownership");
    Files.delete(block);
    check(CosmeticProfile.openCrate("crate_rare"),"opening works after save recovers");
    check(CosmeticProfile.crateKeyCount()==keys&&!CosmeticProfile.openCrate("invalid"),"reusable key and invalid crate guard");
    for(String animation:CosmeticProfile.CRATE_ANIMATIONS)check(CrateAnimationPlan.usesCrate(animation)==(animation.equals("animation_chest")||animation.equals("animation_open")),"only chest reveals use a chest");
    check(CrateAnimationPlan.progress(-1)==0&&CrateAnimationPlan.progress(99999)==1,"animation progress bounds");
    check(CrateAnimationPlan.rollPosition(0)==0&&CrateAnimationPlan.rollPosition(.5)<CrateAnimationPlan.rollPosition(1),"roll settles");
    check(CrateAnimationPlan.rollPosition(1)==CrateAnimationPlan.WINNING_TILE,"roll aligns winning tile");
    check(CrateAnimationPlan.rollReward(List.of("other"),"winner",CrateAnimationPlan.WINNING_TILE).equals("winner"),"roll lands on exact outcome");
    check(CrateAnimationPlan.rollReward(List.of(),"winner",-4).equals("winner"),"empty pool safe");
    int giftBalance=CosmeticProfile.bingold();
    check(!CosmeticProfile.chargeGift(-1)&&!CosmeticProfile.chargeGift(giftBalance+1),"reject invalid and unaffordable gifts");
    check(CosmeticProfile.chargeGift(1)&&CosmeticProfile.bingold()==giftBalance-1,"gift debit");
    check(CosmeticProfile.addBingold(1)==giftBalance,"gift refund");
    check(CosmeticProfile.passExclusive("accessory_hat")&&!CosmeticProfile.passExclusive("crate_key"),"pass exclusivity");
    check(CosmeticProfile.CRATE_ANIMATIONS.contains("animation_open"),"second chest animation");
    check(CosmeticProfile.applyRewardReceipt("gift-present-1","bingold:125","CodeBendie"),"gift grant and presentation saved");
    check(CosmeticProfile.bingold()==giftBalance+125,"gift paid exactly once");
    check(CosmeticProfile.pendingGifts().size()==1&&CosmeticProfile.pendingGifts().get(0).sender().equals("CodeBendie"),"verified sender in inbox");
    check(CosmeticProfile.applyRewardReceipt("gift-present-1","bingold:125","CodeBendie")&&CosmeticProfile.bingold()==giftBalance+125,"retry receipt idempotent");
    CosmeticProfile.setDeveloperUnlocks(true);
    check(CosmeticProfile.pendingGifts().isEmpty(),"developer save has no regular inbox");
    CosmeticProfile.setDeveloperUnlocks(false);
    check(CosmeticProfile.pendingGifts().size()==1,"unopened gift persists on reload");
    check(CosmeticProfile.dismissGift("gift-present-1")&&CosmeticProfile.pendingGifts().isEmpty(),"opening removes only presentation");
    check(CosmeticProfile.applyRewardReceipt("gift-present-1","bingold:125","CodeBendie")&&CosmeticProfile.pendingGifts().isEmpty(),"acked retry cannot reopen");
    Files.createDirectory(block);
    check(!CosmeticProfile.chargeGift(1)&&CosmeticProfile.bingold()==giftBalance+125,"failed gift debit restores wallet");
    check(!CosmeticProfile.applyRewardReceipt("gift-failed","bingold:125","CodeBendie")&&CosmeticProfile.pendingGifts().isEmpty(),"failed save rolls back gift inbox");
    check(CosmeticProfile.bingold()==giftBalance+125,"failed save rolls back wallet");
    Files.delete(block);
    check(CosmeticProfile.importGiftHat("custom_pet_hat_gift_test","Gift Hat","minecraft:paper","gift-model"),"import gifted model");
    check(CosmeticProfile.applyRewardReceipt("gift-hat","custom_pet_hat_gift_test","CodeBendie")&&CosmeticProfile.isOwned("custom_pet_hat_gift_test"),"gift hat ownership");
    check(CosmeticProfile.customHat("custom_pet_hat_gift_test").model().equals("gift-model"),"gift model retained");
    check(CosmeticProfile.importGiftHat("custom_pet_hat_gift_test","Other","minecraft:stick","replacement")&&CosmeticProfile.customHat("custom_pet_hat_gift_test").model().equals("gift-model"),"gift never overwrites a local hat");
    check(CosmeticProfile.setMenuIconModel("hungergames","held-model-hg"),"save HG menu model");
    check(CosmeticProfile.setMenuIconModel("amongus","held-model-au"),"save AU menu model");
    check(CosmeticProfile.menuIconModel("hungergames").equals("held-model-hg"),"distinct menu icon targets");
    check(!CosmeticProfile.setMenuIconModel("../bad","model"),"invalid menu target rejected");
    catalogLoaded.setBoolean(null,false);((Properties)catalog.get(null)).clear();
    check(CosmeticProfile.menuIconModel("amongus").equals("held-model-au"),"menu icons survive catalog reload");
    CosmeticProfile.setDeveloperUnlocks(true);
    check(CosmeticProfile.menuIconModel("hungergames").equals("held-model-hg"),"developer sandbox shares visual icon catalog");
    CosmeticProfile.setDeveloperUnlocks(false);
    Path catalogBlock=path.resolveSibling("party-games-catalog.properties.tmp");
    Files.createDirectory(catalogBlock);
    check(!CosmeticProfile.setMenuIconModel("hungergames","replacement"),"failed icon save rejected");
    check(CosmeticProfile.menuIconModel("hungergames").equals("held-model-hg"),"failed icon save retains model");
    Files.delete(catalogBlock);
    check(CosmeticProfile.setMenuIconModel("hungergames","")&&CosmeticProfile.menuIconModel("hungergames").isBlank(),"reset restores default");
    check(CosmeticProfile.menuIconModel("amongus").equals("held-model-au"),"reset only selected icon");
    check(CosmeticProfile.setCosmeticPrice("wolf",123),"shared price edit");
    var published=CosmeticProfile.sharedCatalogSnapshot();
    check("123".equals(published.get("cosmeticPrice.wolf")),"public price snapshot");
    check(published.keySet().stream().noneMatch(k->k.startsWith("owned.")||k.startsWith("passClaim.")||k.equals("bingold")),"no private profile data published");
    check(CosmeticProfile.acknowledgeSharedCatalog(1,published),"catalogue acknowledgement");
    int previous=CosmeticProfile.bingold();
    check(CosmeticProfile.setPassReward(1,"bingold:20"),"replace old primary reward");
    check(CosmeticProfile.claimBattlePass(1,0)&&!CosmeticProfile.claimBattlePass(1,0),"replacement claim exactly once");
    check(CosmeticProfile.reopenPassReward(1,0,""),"reopen exact reward");
    check(CosmeticProfile.claimBattlePass(1,0)&&!CosmeticProfile.claimBattlePass(1,0),"revised claim exactly once");
    check(CosmeticProfile.bingold()==previous+40,"two explicitly distinct grants");
    check(!CosmeticProfile.applySharedCatalog(2,Map.of("owned.wolf","false")),"reject private profile mutation");
    var fresh=new TreeMap<>(CosmeticProfile.sharedCatalogSnapshot());fresh.put("cosmeticPrice.wolf","321");
    check(CosmeticProfile.applySharedCatalog(2,fresh),"global update");
    check(CosmeticProfile.shopPrice("wolf",0)==321&&CosmeticProfile.bingold()==previous+40,"global price without changing wallet");
    check(!CosmeticProfile.claimBattlePass(1,0),"catalog refresh cannot reset claim");
    var expandedPack=CheckerCatalog.pack("checker_pack_cosmic");
    check(expandedPack!=null&&CosmeticProfile.buyOrEquip(expandedPack.offer().id(),0),"new checker pack purchase");
    check(expandedPack.contents().stream().allMatch(CosmeticProfile::isOwned),"pack grants all boards and pieces");
    check(CosmeticProfile.equippedCheckerBoard().equals("checker_board_nebula")&&CosmeticProfile.equippedCheckerPiece().equals("checker_piece_moon"),"pack equips matching styles");
    check(CosmeticProfile.isOwned(TntTagCatalog.CLASSIC)&&CosmeticProfile.equippedTntSkin().equals(TntTagCatalog.CLASSIC),"classic TNT available by default");
    int tntWallet=CosmeticProfile.bingold();var goldTnt=TntTagCatalog.offer("tnt_skin_gold");
    check(!CosmeticProfile.buyOrEquipTntSkin(goldTnt.id(),0)&&CosmeticProfile.bingold()==tntWallet,"TNT quote cannot bypass price");
    check(CosmeticProfile.buyOrEquipTntSkin(goldTnt.id(),goldTnt.price())&&CosmeticProfile.bingold()==tntWallet-goldTnt.price(),"TNT purchase charges canonical price");
    check(CosmeticProfile.isEquipped(goldTnt.id())&&CosmeticProfile.isOwned(goldTnt.id()),"TNT independently owned and equipped");
    check(CosmeticProfile.buyOrEquipTntSkin(goldTnt.id(),0)&&CosmeticProfile.bingold()==tntWallet-goldTnt.price(),"TNT re-equip free");
    check(CosmeticProfile.activatePlunderToken()&&CosmeticProfile.buyOrEquipTntSkin("tnt_skin_arctic",0),"temporary TNT unlocked under Plunder");
    field.setLong(null,System.currentTimeMillis()-1);CosmeticProfile.tick();
    check(CosmeticProfile.equippedTntSkin().equals(goldTnt.id())&&!CosmeticProfile.isOwned("tnt_skin_arctic"),"expired token restores original TNT skin");
    int rideWallet=CosmeticProfile.bingold();
    check(CosmeticProfile.buyRideItem("ride_saber_crystal","saber",120)&&CosmeticProfile.bingold()==rideWallet-120,"ride saber wallet");
    check(CosmeticProfile.rideEquipment("saber","ride_saber_classic").equals("ride_saber_crystal")&&CosmeticProfile.equippedTntSkin().equals(goldTnt.id()),"ride equipment independent");
    check(CosmeticProfile.activatePlunderToken()&&CosmeticProfile.buyRideItem("ride_saber_royal","saber",160),"borrow premium saber");
    field.setLong(null,System.currentTimeMillis()-1);CosmeticProfile.tick();
    check(CosmeticProfile.rideEquipment("saber","ride_saber_classic").equals("ride_saber_crystal")&&!CosmeticProfile.isOwned("ride_saber_royal"),"ride plunder restored");
    System.out.println("PASS: shared catalogue, revised claims, legacy saves, wallet, Plunder, reusable keys, multi-hat catalogue, per-pet fits, crate rollback, reveal plans, gift receipts, inbox and menu icons");
  }
}
TEST
javac -d "$tmp/classes" $(find "$tmp/src" -name '*.java')
java -Dtest.config="$tmp/config" -cp "$tmp/classes" uk.bendiebuildstudios.partygames.ProfileSmoke

# Checkers engine against an isolated two-seat relay.
cp src/main/java/uk/bendiebuildstudios/partygames/PartyCheckersState.java "$p/"
cp tests/PartyExperienceRelayTestStub.java "$p/"
cat > "$p/CheckersTest.java" <<'TEST'
package uk.bendiebuildstudios.partygames;
import java.util.*;
class PartyGamesRelayClient {
    record Player(String id,String name,boolean host,String uuid){}
    static boolean isConnected(){return true;}
    static boolean isHost(){return false;}
    static String playerId(){return "guest";}
    static List<Player> players(){return List.of(new Player("host","Host",true,""),new Player("guest","Guest",false,""));}
    static void publishCheckersSnapshot(String s){}
    static void sendCheckersAction(String s){}
}
class SharedPartyGame {static boolean busy(){return PartyCheckersState.active();}}
class QuickDuelState {static String incomingInviter(){return "";}static String outgoingTarget(){return "";}}
class CheckersTest {
    public static void main(String[] args)throws Exception{
        PartyCheckersState.startSolo();
        var turn=PartyCheckersState.class.getDeclaredField("redTurn");turn.setAccessible(true);turn.setBoolean(null,true);
        for(int i=0;i<64;i++)if(!PartyCheckersState.pieceAt(i).equals(".")&&(i/8+i%8)%2!=1)throw new AssertionError(i);
        if(!PartyCheckersState.canMove(40,33)||PartyCheckersState.canMove(40,32))throw new AssertionError("opening");
        PartyCheckersState.move(40,33);
        if(!PartyCheckersState.active())throw new AssertionError("reply");
        char[] cells=new char[64];Arrays.fill(cells,'.');cells[17]='B';cells[26]='r';cells[28]='r';cells[1]='b';
        PartyCheckersState.stop();
        String ticket="22222222-2222-2222-2222-222222222222";
        PartyCheckersState.receiveRemoteAction("host","invite:guest:"+ticket);
        if(!PartyCheckersState.acceptInvite())throw new AssertionError("invite");
        PartyCheckersState.applyRemoteSnapshot("host","v3|"+new String(cells)+"B|17|3|17|guest||11111111-1111-1111-1111-111111111111|1|1|0|0|checker_board_classic|checker_board_classic|checker_piece_classic|checker_piece_classic|||host|"+ticket);
        if(!PartyCheckersState.canMove(17,35)||PartyCheckersState.canSelect(1))throw new AssertionError("forced jump");
        System.out.println("PASS Checkers opening, bot and forced jump");
    }
}
TEST
javac -d "$p" "$p/PartyCheckersState.java" "$p/CheckerCatalog.java" "$p/PartyExperienceRelayTestStub.java" "$p/CheckersTest.java"
java -cp "$p" uk.bendiebuildstudios.partygames.CheckersTest

cp src/main/java/uk/bendiebuildstudios/partygames/PartyMysteryRules.java "$p/"
cat > "$p/MysteryTest.java" <<'TEST'
package uk.bendiebuildstudios.partygames;
import static uk.bendiebuildstudios.partygames.PartyMysteryRules.*;
public class MysteryTest {
    public static void main(String[] args){
        for(int coins=0;coins<=10;coins++){
            if(armed("INNOCENT",coins)!=(coins==10)||armed("KILLER",coins))throw new AssertionError("bow rules");
        }
        if(lethal(true,null)||lethal(true,"INNOCENT")||!lethal(true,"KILLER")||!lethal(false,"INNOCENT"))
            throw new AssertionError("hit rules");
        for(int n=2;n<17;n++)for(int local=0;local<n;local++){
            var rng=new java.util.Random(n);
            if(killerIndex(n,local,true,"killer",rng)!=local||killerIndex(n,local,true,"innocent",rng)==local)
                throw new AssertionError("practice role");
            if(killerIndex(n,local,false,"killer",new java.util.Random(n))!=new java.util.Random(n).nextInt(n))
                throw new AssertionError("party role override");
        }
        System.out.println("PASS Mystery gold, hit rules and practice roles");
    }
}
TEST
javac -d "$p" "$p/PartyMysteryRules.java" "$p/MysteryTest.java"
java -cp "$p" uk.bendiebuildstudios.partygames.MysteryTest

cp src/main/java/uk/bendiebuildstudios/partygames/PartyListParser.java "$p/"
cat > "$p/PartyListTest.java" <<'TEST'
package uk.bendiebuildstudios.partygames;
import java.util.*;
public class PartyListTest {
    public static void main(String[] args){
        var parser=new PartyListParser(List.of("CodeBendie","RioHsc","TrueMonkeyKing","BooperDooper","Unrelated"));
        if(parser.accept("Unrelated: Hello everyone"))throw new AssertionError("Unrelated chat");
        parser.accept("§eParty Leader: [VIP] CodeBendie");
        parser.accept("§aMembers (3): RioHsc, TrueMonkeyKing, BooperDooper");
        parser.accept("Unrelated: joined the server");
        if(!parser.leader().equals("CodeBendie")||!parser.names().equals(List.of("CodeBendie","RioHsc","TrueMonkeyKing","BooperDooper")))throw new AssertionError(parser.names());
        var multiline=new PartyListParser(List.of("Alpha","Bravo","Charlie"));
        multiline.accept("Party List (2)");
        multiline.accept(" - Alpha\n - Bravo");
        if(!multiline.names().equals(List.of("Alpha","Bravo")))throw new AssertionError("multiline "+multiline.names());
        var none=new PartyListParser(List.of("Alpha"));
        none.accept("You are not currently in a party.");
        if(!none.noParty()||!none.names().isEmpty())throw new AssertionError("not in party");
        var inline=new PartyListParser(List.of("Alpha","Bravo"));
        inline.accept("Party: Alpha, Bravo");
        if(!inline.names().equals(List.of("Alpha","Bravo")))throw new AssertionError("inline "+inline.names());
        // Exact layout from the supplied server screenshot (including plain rank labels).
        var imagineFun=new PartyListParser(List.of("CodeBendie","ellaslive","TRAINEE","Unrelated"));
        if(imagineFun.accept("PARTY: ellaslive has joined your party!"))throw new AssertionError("party notification");
        imagineFun.accept("§b──────── Party Members ────────");
        imagineFun.accept("§7(2/2) §f☆ §bDVC+ §aCodeBendie, §2TRAINEE §aellaslive");
        imagineFun.accept("━━━━━━━━━━━━━━━━━━━━━━━━━━━━");
        imagineFun.accept("Unrelated");
        if(!imagineFun.names().equals(List.of("CodeBendie","ellaslive"))||!imagineFun.leader().equals("CodeBendie"))
            throw new AssertionError("ImagineFun format "+imagineFun.names()+" leader "+imagineFun.leader());
        var offline=new PartyListParser(List.of("CodeBendie"));
        offline.accept("________ Party Members ________\n(2/2) ★ DVC+ CodeBendie, TRAINEE ellaslive");
        if(!offline.names().equals(List.of("CodeBendie","ellaslive")))throw new AssertionError("offline list "+offline.names());
        System.out.println("PASS server party list formats, leader, and unrelated chat");
    }
}
TEST
javac -d "$p" "$p/PartyListParser.java" "$p/PartyListTest.java"
java -cp "$p" uk.bendiebuildstudios.partygames.PartyListTest

cp src/main/java/uk/bendiebuildstudios/partygames/PartyLobbyLayout.java "$p/"
cat > "$p/PartyLobbyLayoutTest.java" <<'TEST'
package uk.bendiebuildstudios.partygames;
public class PartyLobbyLayoutTest {
    public static void main(String[] args){
        for(int w:new int[]{320,426,640,960})for(int h:new int[]{180,240,360,540})for(int count=0;count<=15;count++){
            var slots=PartyLobbyLayout.slots(w,h,count);
            if(slots.size()!=(count>4?8:4))throw new AssertionError("slot count");
            for(var s:slots){
                if(s.x()<0||s.x()>=w||s.floor()>h-40||s.modelSize()<1||s.avatarTop()>=s.floor())
                    throw new AssertionError("stage bounds "+s);
                if(!s.petHit(s.petX(),s.floor()-s.petSize()/2.0))throw new AssertionError("pet click");
            }
            var lead=slots.stream().filter(s->s.index()==0).findFirst().orElseThrow();
            for(var s:slots)if(!s.rear()&&s.index()!=0){
                if(s.floor()>lead.floor()||s.radiusX()>lead.radiusX())throw new AssertionError("stage perspective");
                if(Math.abs(s.x()-lead.x())<s.radiusX()+lead.radiusX())throw new AssertionError("overlapping front pads");
            }
            if(count>4){
                var rear=slots.stream().filter(s->s.index()==4).findFirst().orElseThrow();
                var front=slots.stream().filter(s->s.index()==0).findFirst().orElseThrow();
                if(rear.floor()>=front.floor()||rear.radiusX()>=front.radiusX())throw new AssertionError("rear row");
            }
            if((PartyLobbyLayout.overflowInset(w,count)>0)!=(count>8))throw new AssertionError("overflow");
        }
        System.out.println("PASS party stage layout, podium count and pet hitboxes");
    }
}
TEST
javac -d "$p" "$p/PartyLobbyLayout.java" "$p/PartyLobbyLayoutTest.java"
java -cp "$p" uk.bendiebuildstudios.partygames.PartyLobbyLayoutTest
