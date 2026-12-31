#!/usr/bin/env bash
set -eu
root=$(cd "$(dirname "$0")/.." && pwd)
pkg=uk/bendiebuildstudios/partygames
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
mkdir -p "$tmp/$pkg"
cp "$root/src/main/java/$pkg/MemoryBuildersRules.java" "$tmp/$pkg/"
cp "$root/src/main/java/$pkg/BuildGuessRules.java" "$tmp/$pkg/"
cat > "$tmp/$pkg/BuildGuessSmoke.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
import java.util.*;
public final class BuildGuessSmoke {
    static void check(boolean ok,String reason){if(!ok)throw new AssertionError(reason);}
    public static void main(String[] args){
        Map<Integer,String> blocks=new HashMap<>();
        check(BuildGuessRules.PALETTE.size()==9&&new HashSet<>(BuildGuessRules.PALETTE).size()==9,"nine unique hotbar colours");
        check(BuildGuessRules.PROMPTS.size()>=30,"prompt variety");
        check(BuildGuessRules.matches("ice cream","ICE-CREAM")&&BuildGuessRules.matches("ice cream","Ice  Cream!"),"normalization");
        check(!BuildGuessRules.matches("flower","flower pot")&&!BuildGuessRules.matches("cat","dog"),"reject incorrect guesses");
        check(BuildGuessRules.guessPoints(BuildGuessRules.BUILD_TICKS)==150&&BuildGuessRules.guessPoints(0)==100&&BuildGuessRules.guessPoints(-100)==100,"time score bounded");
        check(BuildGuessRules.SIZE==15&&BuildGuessRules.CELLS==3375,"15-cube plot");
        check(BuildGuessRules.canPlace(blocks,0,"red_wool")&&BuildGuessRules.canPlace(blocks,224,"red_wool")&&!BuildGuessRules.canPlace(blocks,225,"red_wool"),"entire floor allows starting block but not disconnected floating blocks");
        check(!BuildGuessRules.canPlace(blocks,-1,"red_wool")&&!BuildGuessRules.canPlace(blocks,3375,"red_wool")&&!BuildGuessRules.canPlace(blocks,0,"tnt"),"reject invalid cells or palette");
        blocks.put(0,"red_wool");check(!BuildGuessRules.canPlace(blocks,0,"blue_wool")&&BuildGuessRules.canPlace(blocks,225,"black_wool"),"occupied cell rejected, vertical neighbour allowed");
        blocks.clear();blocks.put(239,"red_wool");check(!BuildGuessRules.canPlace(blocks,240,"blue_wool"),"no wrap across X edges");
        blocks.clear();blocks.put(449,"red_wool");check(!BuildGuessRules.canPlace(blocks,450,"blue_wool"),"no wrap across Z edges");
        blocks.clear();blocks.put(3149,"red_wool");check(BuildGuessRules.canPlace(blocks,3374,"blue_wool"),"top far corner reachable via support");
        check(BuildGuessRules.decodeBlocks(BuildGuessRules.encodeBlocks(blocks)).equals(blocks),"sparse round-trip");
        for(int i=0;i<BuildGuessRules.CELLS;i++)blocks.put(i,BuildGuessRules.PALETTE.get(i%9));
        String encoded=BuildGuessRules.encodeBlocks(blocks);
        check(encoded.length()==3375&&encoded.length()<65536&&BuildGuessRules.decodeBlocks(encoded).equals(blocks),"full board round-trip under relay limit");
        for(String bad:List.of("",encoded.substring(1),"X"+encoded.substring(1))){boolean rejected=false;try{BuildGuessRules.decodeBlocks(bad);}catch(IllegalArgumentException ex){rejected=true;}check(rejected,"invalid encoded board");}
        System.out.println("Build & Guess shared rules smoke passed.");
    }
}
JAVA
javac -d "$tmp/classes" "$tmp/$pkg/"*.java
java -cp "$tmp/classes" uk.bendiebuildstudios.partygames.BuildGuessSmoke
