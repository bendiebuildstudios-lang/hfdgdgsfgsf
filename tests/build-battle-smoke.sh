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
   collisions();
   System.out.println("Build Battle rectangular plots, bounded sparse builds, safe travel, six-level ballots, ties, bot plans and local movement clipping passed.");
 }
 static void near(double actual,double expected,String message){check(Math.abs(actual-expected)<1e-6,message+" got "+actual);}
 static BuildBattleCollisionRules.Box body(double x,double y,double z){return new BuildBattleCollisionRules.Box(x-.3,y,z-.3,x+.3,y+1.8,z+.3);}
 static void collisions(){
   int w=BuildBattleRules.SIZE,h=BuildBattleRules.HEIGHT;
   var start=body(1.5,1,1.5);
   var right=new BuildBattleCollisionRules.Motion(6,0,0);
   int block=BuildBattleRules.cell(4,1,1);
   var clipped=BuildBattleCollisionRules.clipPlot(start,right,Set.of(block),w,h,false);
   near(clipped.x(),2.2,"swept hit cannot tunnel through virtual block");
   near(clipped.y(),0,"no artificial step-up");
   near(BuildBattleCollisionRules.clipPlot(start,right,Set.of(),w,h,false).x(),6,"empty plot unchanged");
   var edge=body(26.5,1,13.5);var slide=BuildBattleCollisionRules.clipPlot(edge,new BuildBattleCollisionRules.Motion(2,0,1),Set.of(),w,h,false);
   near(slide.x(),.2,"wall collision");near(slide.z(),1,"slide along wall");
   near(BuildBattleCollisionRules.clipPlot(body(.5,1,.5),new BuildBattleCollisionRules.Motion(-2,0,0),Set.of(),w,h,false).x(),-.2,"negative wall clip");
   near(BuildBattleCollisionRules.clipPlot(body(-2,1,13.5),new BuildBattleCollisionRules.Motion(4,0,0),Set.of(),w,h,false).x(),4,"outside player can return");
   near(BuildBattleCollisionRules.clipPlot(body(26.5,51,13.5),right,Set.of(),w,h,true).x(),6,"no hidden ceiling or wall above 50");
   int platform=BuildBattleRules.cell(5,3,5);
   var fall=new BuildBattleCollisionRules.Motion(0,-5,0);var above=body(5.5,6,5.5);
   near(BuildBattleCollisionRules.clipPlot(above,fall,Set.of(platform),w,h,true).y(),-2,"permitted flight can hover at top");
   near(BuildBattleCollisionRules.clipPlot(above,fall,Set.of(platform),w,h,false).y(),-5,"walking gravity remains vanilla");
   near(BuildBattleCollisionRules.clipPlot(body(5.5,1,5.5),new BuildBattleCollisionRules.Motion(0,5,0),Set.of(platform),w,h,true).y(),.2,"flying upward stops at underside");
   near(BuildBattleCollisionRules.clipPlot(body(5.5,2,5.5),fall,Set.of(),w,h,true).y(),-1.965,"permitted flight supports virtual floor");
   near(BuildBattleCollisionRules.clipPlot(body(5.5,2,5.5),fall,Set.of(),w,h,false).y(),-5,"normal floor support belongs to server");
   near(BuildBattleCollisionRules.clipPlot(body(4.5,1,1.5),right,Set.of(block),w,h,false).x(),6,"existing overlap allows escape");
   var rng=new Random(321);
   for(int i=0;i<500;i++){
      var d=new BuildBattleCollisionRules.Motion(rng.nextDouble()*8-4,rng.nextDouble()*8-4,rng.nextDouble()*8-4);
      var result=BuildBattleCollisionRules.clipPlot(body(13.5,10,13.5),d,Set.of(BuildBattleRules.cell(14,9,13),BuildBattleRules.cell(13,8,13)),w,h,i%2==0);
      check(Math.abs(result.x())<=Math.abs(d.x())+1e-7&&Math.abs(result.y())<=Math.abs(d.y())+1e-7&&Math.abs(result.z())<=Math.abs(d.z())+1e-7,"never increases motion");
      check(result.x()*d.x()>=0&&result.y()*d.y()>=0&&result.z()*d.z()>=0,"never reverses direction");
   }
 }
}
JAVA
P=src/main/java/uk/bendiebuildstudios/partygames
javac -d "$T" "$P/BuildGuessRules.java" "$P/MemoryBuildersRules.java" "$P/BuildBattleRules.java" "$P/BuildBattleCollisionRules.java" "$T/BuildBattleSmoke.java"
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
assert 'abilities.mayfly&&abilities.flying' in app
movement=Path("src/main/java/uk/bendiebuildstudios/partygames/mixin/BuildBattleMovementMixin.java").read_text()
assert 'MoverType.SELF' in movement and 'setPos(' not in movement and 'sendPacket' not in movement
print("Build Battle targeted privacy and virtual-only state guards present.")
PY
