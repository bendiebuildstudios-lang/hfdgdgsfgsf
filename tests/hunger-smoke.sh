#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
cp src/main/java/uk/bendiebuildstudios/partygames/HungerRules.java "$tmp/"
cat > "$tmp/HungerRulesSmoke.java" <<'TEST'
package uk.bendiebuildstudios.partygames;
import java.util.*;
public class HungerRulesSmoke {
  static void check(boolean test,String message){if(!test)throw new AssertionError(message);}
  public static void main(String[] args){
    var h=HungerRules.damage(20,10,8);check(h.health()==20&&h.shield()==2,"shield absorbs damage");
    h=HungerRules.damage(20,2,12);check(h.health()==10&&h.shield()==0,"damage spills through shield");
    h=HungerRules.damage(10,0,100);check(h.health()==0,"lethal damage");
    h=HungerRules.heal(18,16,6,10);check(h.health()==20&&h.shield()==20,"heal capped");
    check(HungerRules.allOnDistinctPads(List.of(2),List.of(1,2)),"solo test");
    check(HungerRules.allOnDistinctPads(List.of(1,2),List.of(1,2)),"both ready");
    check(!HungerRules.allOnDistinctPads(List.of(1,1),List.of(1,2)),"duplicate pad");
    check(!HungerRules.allOnDistinctPads(List.of(1,3),List.of(1,2)),"departed pad restarts");
    check(!HungerRules.allOnDistinctPads(List.of(),List.of(1,2)),"empty game");
    boolean[] all={true,true,true,true,true,true};
    Random a=new Random(2026),b=new Random(2026);int normal=0,rare=0;
    for(int i=0;i<20000;i++){if(HungerRules.chooseRarity(false,all,a)>=2)normal++;if(HungerRules.chooseRarity(true,all,b)>=2)rare++;}
    check(rare>normal*2,"rare chest has substantially better odds");
    check(HungerRules.chooseRarity(false,new boolean[]{false,false,false,false,false,true},a)==5,"only available rarity selected");
    System.out.println("PASS: shield, healing, lethal damage, distinct podiums and weighted rare loot");
  }
}
TEST
javac -d "$tmp/classes" "$tmp/"*.java
java -cp "$tmp/classes" uk.bendiebuildstudios.partygames.HungerRulesSmoke
