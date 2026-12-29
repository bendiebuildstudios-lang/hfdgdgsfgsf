#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
p="$tmp/src/uk/bendiebuildstudios/partygames"
mkdir -p "$p" "$tmp/src/net/fabricmc/loader/api" "$tmp/src/net/minecraft/world/item" "$tmp/config"
cp src/main/java/uk/bendiebuildstudios/partygames/CosmeticProfile.java "$p/"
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
    CosmeticProfile.setBattlePassColour("light_blue");check(CosmeticProfile.battlePassColour().equals("light_blue"),"palette persists");
    CosmeticProfile.buyOrEquip("animation_roll",0);
    CosmeticProfile.activatePlunderToken();
    check(CosmeticProfile.buyOrEquip("animation_comet",100),"free token purchase");
    check(CosmeticProfile.bingold()==balance,"plunder free");
    check(CosmeticProfile.buyCrate("crate_mythic",100),"temporary crate");
    check(CosmeticProfile.openCrate("crate_mythic"),"open temporary crate");
    String permanentDrop=CosmeticProfile.lastCrateReward();
    var field=CosmeticProfile.class.getDeclaredField("plunderExpiresAt");field.setAccessible(true);field.setLong(null,System.currentTimeMillis()-1);
    CosmeticProfile.tick();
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
    System.out.println("PASS: legacy save, XP, claims, receipts, reusable keys, Plunder, palette, isolated developer save");
  }
}
TEST
javac -d "$tmp/classes" $(find "$tmp/src" -name '*.java')
java -Dtest.config="$tmp/config" -cp "$tmp/classes" uk.bendiebuildstudios.partygames.ProfileSmoke
