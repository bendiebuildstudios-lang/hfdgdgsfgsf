#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
cp src/main/java/uk/bendiebuildstudios/partygames/HungerRules.java "$tmp/"
cp src/main/java/uk/bendiebuildstudios/partygames/HungerHammerRules.java "$tmp/"
cat > "$tmp/HungerRulesSmoke.java" <<'TEST'
package uk.bendiebuildstudios.partygames;
import java.util.*;
public class HungerRulesSmoke {
  static void check(boolean test,String message){if(!test)throw new AssertionError(message);}
  public static void main(String[] args){
    check(HungerHammerRules.isNamedHammer("Thor's Hammer")&&HungerHammerRules.isNamedHammer("Mjölnir")&&!HungerHammerRules.isNamedHammer("Stone Sword"),"existing hammer names recognized"); check(HungerHammerRules.withinRadius(9)&&!HungerHammerRules.withinRadius(9.01)&&!HungerHammerRules.withinRadius(Double.NaN),"small radius only");
    var h=HungerRules.damage(20,10,8);check(h.health()==20&&h.shield()==2,"shield absorbs damage");
    h=HungerRules.damage(20,2,12);check(h.health()==10&&h.shield()==0,"damage spills through shield");
    h=HungerRules.damage(10,0,100);check(h.health()==0,"lethal damage");
    h=HungerRules.heal(18,16,6,10);check(h.health()==20&&h.shield()==20,"heal capped");
    check(HungerRules.allOnDistinctPads(List.of(2),List.of(1,2)),"solo test");
    check(HungerRules.allOnDistinctPads(List.of(1,2),List.of(1,2)),"both ready");
    check(!HungerRules.allOnDistinctPads(List.of(1,1),List.of(1,2)),"duplicate pad");
    check(!HungerRules.allOnDistinctPads(List.of(1,3),List.of(1,2)),"departed pad restarts");
    check(!HungerRules.allOnDistinctPads(List.of(),List.of(1,2)),"empty game");
    check(HungerRules.potionLoot("minecraft:potion","Custom",false)&&HungerRules.potionLoot("minecraft:stick","Shield Potion",false)&&HungerRules.potionLoot("minecraft:diamond_axe","Shield",true),"potions and custom shield drinks identified");
    check(!HungerRules.potionLoot("minecraft:red_mushroom","Big Mushroom",false),"mushrooms not counted as potions");
    Random potionRng=new Random(2027);int normalPotion=0,rarePotion=0;
    for(int i=0;i<10000;i++){if(HungerRules.allowPotionDrop(false,potionRng))normalPotion++;if(HungerRules.allowPotionDrop(true,potionRng))rarePotion++;}
    check(normalPotion>600&&normalPotion<1000&&rarePotion>1300&&rarePotion<1700,"potion spawn gate is rare in both chest types");
    boolean[] all={true,true,true,true,true,true};
    Random a=new Random(2026),b=new Random(2026);int normal=0,rare=0;
    for(int i=0;i<20000;i++){if(HungerRules.chooseRarity(false,all,a)>=2)normal++;if(HungerRules.chooseRarity(true,all,b)>=2)rare++;}
    check(rare>normal*2,"rare chest has substantially better odds");
    check(HungerRules.chooseRarity(false,new boolean[]{false,false,false,false,false,true},a)==5,"only available rarity selected");
    String[] slots={"APPLE","EMPTY","APPLE"};int[] counts={2,0,4};
    check(HungerRules.stackSlot(slots,counts,"APPLE",4)==0,"merge into partial stack first");
    counts[0]=4;check(HungerRules.stackSlot(slots,counts,"APPLE",4)==1,"full stack uses empty slot");
    slots[1]="SWORD";counts[1]=1;check(HungerRules.stackSlot(slots,counts,"APPLE",4)==-1,"full hotbar rejects overflow");
    check(HungerRules.secondsToTicks(1.6)==32&&HungerRules.secondsToTicks(.5)==10,"seconds converted to game ticks");
    try{HungerRules.secondsToTicks(-1);throw new AssertionError("negative duration accepted");}catch(IllegalArgumentException expected){}
    try{HungerRules.secondsToTicks(Double.NaN);throw new AssertionError("non-finite duration accepted");}catch(IllegalArgumentException expected){}
    check(HungerRules.stepDistance(.3,1.6)==.3&&HungerRules.stepDistance(6,1.6)==1.6&&HungerRules.stepDistance(-.1,1.6)==0,"projectiles stop at configured range");
    System.out.println("PASS: shield, healing, lethal damage, distinct podiums and weighted rare loot");
  }
}
TEST
javac -d "$tmp/classes" "$tmp/"*.java
java -cp "$tmp/classes" uk.bendiebuildstudios.partygames.HungerRulesSmoke

javac -d "$tmp/classes" src/main/java/uk/bendiebuildstudios/partygames/GameFovLease.java src/main/java/uk/bendiebuildstudios/partygames/GameMovementPolicy.java tests/GameViewSmoke.java
java -cp "$tmp/classes" uk.bendiebuildstudios.partygames.GameViewSmoke
