#!/usr/bin/env bash
set -euo pipefail
T=$(mktemp -d);trap 'rm -rf "$T"' EXIT
cat > "$T/BuildBattleSmoke.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
import java.util.*;
class BuildBattleSmoke{
 static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
 static void bad(Runnable action){try{action.run();throw new AssertionError("bad input accepted");}catch(IllegalArgumentException expected){}}
 public static void main(String[] args){
   int size=BuildBattleRules.SIZE,height=BuildBattleRules.HEIGHT,cells=BuildBattleRules.CELLS;
   check(size==27&&height==50&&cells==36450,"27 x 27 x 50");
   check(BuildBattleRules.cell(26,49,26)==cells-1&&BuildBattleRules.inside(26,49,26)&&!BuildBattleRules.inside(27,49,26)&&!BuildBattleRules.inside(26,50,26),"bounds");
   check(BuildBattleRules.overlap(0,0,0,26,49,26)&&!BuildBattleRules.overlap(0,0,0,27,0,0)&&!BuildBattleRules.overlap(0,0,0,0,50,0),"overlap");
   check(BuildBattleRules.travelCommand("warp","Review_1").equals("warp Review_1")&&BuildBattleRules.travelCommand("visit","Builder").equals("visit Builder"),"trusted commands");
   check(BuildBattleRules.travelCommand("warp","a;op").isEmpty()&&BuildBattleRules.travelCommand("visit","name other").isEmpty()&&BuildBattleRules.travelCommand("say","hello").isEmpty(),"command injection rejected");
   var board=new LinkedHashMap<Integer,String>();board.put(0,"red_wool");board.put(cells-1,"green_terracotta");board.put(900,"purple_concrete");
   check(BuildBattleRules.unpack(BuildBattleRules.pack(board)).equals(board),"sparse board roundtrip");
   var full=new LinkedHashMap<Integer,String>();for(int i=0;i<BuildBattleRules.MAX_BLOCKS;i++)full.put(i*17,BuildBattleRules.PALETTE.get(i%BuildBattleRules.PALETTE.size()));
   check(BuildBattleRules.unpack(BuildBattleRules.pack(full)).equals(full)&&BuildBattleRules.pack(full).length()<9000,"bounded large board");
   full.put(cells-1,"pink_wool");bad(()->BuildBattleRules.pack(full));
   bad(()->BuildBattleRules.unpack("00000"+"00000"));bad(()->BuildBattleRules.unpack("!!!00"));bad(()->BuildBattleRules.unpack("zzz00"));bad(()->BuildBattleRules.unpack("000+1"));
   check(BuildBattleRules.canPlace(Map.of(),0,"gold_block")&&!BuildBattleRules.canPlace(Map.of(),size*size,"gold_block"),"floor or adjacency");
   check(BuildBattleRules.canPlace(Map.of(0,"gold_block"),size*size,"blue_wool")&&!BuildBattleRules.canPlace(Map.of(0,"gold_block"),0,"blue_wool"),"valid placement");
   var live=Set.of("a","b","c");var votes=new LinkedHashMap<String,Integer>();
   check(!BuildBattleRules.validVote("a","a",6,live,votes)&&!BuildBattleRules.validVote("b","a",7,live,votes)&&!BuildBattleRules.validVote("x","a",3,live,votes),"self/outside/invalid vote");
   check(BuildBattleRules.validVote("b","a",6,live,votes),"legal legendary vote");votes.put("b",6);check(!BuildBattleRules.validVote("b","a",1,live,votes),"duplicate vote rejected");votes.put("c",4);
   var five=BuildBattleRules.score(votes);check(five.average()==5.0,"average");
   check(BuildBattleRules.winners(Map.of("a",five,"b",new BuildBattleRules.Score(5,1),"c",new BuildBattleRules.Score(3,1))).equals(Set.of("a","b")),"equal averages tie");
   check(BuildBattleRules.winners(Map.of("empty",new BuildBattleRules.Score(0,0),"best",new BuildBattleRules.Score(6,1))).equals(Set.of("best")),"no votes not winner");
   check(BuildBattleRules.themeWinner(List.of(1,2,3),Map.of("a",2,"b",2,"c",1),7)==2,"majority theme");
   int winner=BuildBattleRules.themeWinner(List.of(1,2,3),Map.of("a",2,"b",1),9);check(winner==1||winner==2,"tie picks offered top option");
   for(int i=1;i<=MemoryBuildersRules.patternCount();i++){var bot=BuildBattleRules.botBuild(i,1,13);check(!bot.isEmpty()&&BuildBattleRules.unpack(BuildBattleRules.pack(bot)).equals(bot),"valid bot practice board");}
   System.out.println("Build Battle rectangular plots, bounded sparse builds, safe travel, six-level ballots, ties and bot plans passed.");
 }
}
JAVA
P=src/main/java/uk/bendiebuildstudios/partygames
javac -d "$T" "$P/BuildGuessRules.java" "$P/MemoryBuildersRules.java" "$P/BuildBattleRules.java" "$T/BuildBattleSmoke.java"
java -cp "$T" uk.bendiebuildstudios.partygames.BuildBattleSmoke
python3 - <<'PY'
from pathlib import Path
app=Path("src/main/java/uk/bendiebuildstudios/partygames/BuildBattle.java").read_text()
relay=Path("relay/src/index.ts").read_text()
assert 'event === "build_battle_snapshot"' in relay and 'event === "build_battle_action"' in relay
assert 'j.addProperty("to",recipient.id())' in app
assert 'phase==Phase.BUILD&&p.id.equals(recipient.id())' in app
assert 'p.id.equals(current)' in app
assert 'p.outside>=60' in app and 'trustedTravel()&&travelNow()' in app
assert 'getInventory().set' not in app and 'setGameMode' not in app and 'setBlock(' not in app
print("Build Battle targeted privacy and virtual-only state guards present.")
PY
