#!/usr/bin/env bash
set -euo pipefail
D=$(mktemp -d);trap 'rm -rf "$D"' EXIT
P="$D/uk/bendiebuildstudios/partygames";mkdir -p "$P"
cp src/main/java/uk/bendiebuildstudios/partygames/MemoryBuildersRules.java "$P/"
cat > "$P/MemorySmoke.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
import java.util.*;
class MemorySmoke{
 static void check(boolean b,String text){if(!b)throw new AssertionError(text);}
 public static void main(String[] args){
   var pattern=MemoryBuildersRules.pattern(1);var build=new LinkedHashMap<>(pattern);
   check(MemoryBuildersRules.accuracy(pattern,build)==100,"perfect");
   build.remove(MemoryBuildersRules.cell(3,4,2));
   check(MemoryBuildersRules.accuracy(pattern,build)<100,"missing leaf");
   build.put(MemoryBuildersRules.cell(1,4,2),"green_wool");
   check(MemoryBuildersRules.accuracy(pattern,build)<100,"misplaced leaf");
   check(MemoryBuildersRules.inventory(pattern).get("red_wool")==9,"virtual inventory count");
   check(MemoryBuildersRules.memoryTicks(2)<MemoryBuildersRules.memoryTicks(1),"shorter memory");
   check(MemoryBuildersRules.buildTicks(2)<MemoryBuildersRules.buildTicks(1),"shorter build");
   check(!MemoryBuildersRules.inside(5,0,0),"plot boundary");
   System.out.println("Memory Builders smoke tests passed");
 }
}
JAVA
javac -d "$D" "$P/"*.java
java -cp "$D" uk.bendiebuildstudios.partygames.MemorySmoke
