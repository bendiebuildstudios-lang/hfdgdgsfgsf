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
   check(MemoryBuildersRules.practiceBotCapacity(4)==3&&MemoryBuildersRules.practiceBotCapacity(1)==0,"one human plus available practice bots");
   var monument=MemoryBuildersRules.MONUMENT;
   check(monument.size()>100&&monument.size()<220,"bounded decorative monument geometry");
   check(monument.keySet().stream().allMatch(k->k>=0&&k<MemoryBuildersRules.CELLS),"monument entirely in reference plot");
   check(monument.containsValue("sea_lantern")&&monument.containsValue("prismarine_bricks")&&monument.containsValue("dark_prismarine"),"recognizable ocean monument palette");
   check(!monument.containsKey(MemoryBuildersRules.cell(4,6,4))&&!monument.containsKey(MemoryBuildersRules.cell(4,8,4)),"Guardian shaft clear");
   int size=MemoryBuildersRules.SIZE;
   int cells=size*size*size;
   check(size==9&&cells==729&&MemoryBuildersRules.CELLS==cells,"9 cubed plot");
   check(MemoryBuildersRules.centerCell()==4,"unique centre floor cell");
   check(MemoryBuildersRules.validSelection(9,1,9)&&MemoryBuildersRules.validSelection(9,9,9)&&!MemoryBuildersRules.validSelection(8,1,8),"new corner spacing");
   check(MemoryBuildersRules.overlap(0,0,0,8,0,0)&&!MemoryBuildersRules.overlap(0,0,0,9,0,0),"legacy adjacent 8 plots require repair");
   check(!MemoryBuildersRules.overlap(0,0,0,0,9,0)&&!MemoryBuildersRules.overlap(0,0,0,0,0,9),"9-cube separation on every axis");
   var indices=new HashSet<Integer>();
   for(int y=0;y<size;y++)for(int z=0;z<size;z++)for(int x=0;x<size;x++){
     check(MemoryBuildersRules.inside(x,y,z),"inside cell");
     int i=MemoryBuildersRules.cell(x,y,z);
     check(i>=0&&i<cells&&indices.add(i),"unique index");
     check(i%size==x&&i/(size*size)==y&&(i/size)%size==z,"coordinate roundtrip");
   }
   check(!MemoryBuildersRules.inside(size,0,0)&&!MemoryBuildersRules.inside(0,size,0)&&
      !MemoryBuildersRules.inside(0,0,size)&&!MemoryBuildersRules.inside(-1,0,0),"plot boundary");
   var pattern=MemoryBuildersRules.pattern(1);var build=new LinkedHashMap<>(pattern);
   check(MemoryBuildersRules.accuracy(pattern,build)==100,"perfect");
   int wrong=build.keySet().iterator().next();build.remove(wrong);
   check(MemoryBuildersRules.accuracy(pattern,build)<100,"missing block");
   build.put(wrong,"black_wool");
   check(MemoryBuildersRules.accuracy(pattern,build)<100,"wrong color");
   build.put(wrong,pattern.get(wrong));build.put(MemoryBuildersRules.cell(8,8,8),"green_wool");
   check(MemoryBuildersRules.accuracy(pattern,build)<100,"extra block");
   check(MemoryBuildersRules.MEMORY_TITLE_TICKS==80&&MemoryBuildersRules.MEMORY_COUNTDOWN_TICKS==120&&MemoryBuildersRules.memoryTicks(1)==200&&MemoryBuildersRules.memoryTicks(2)==200,"4-second title and six-second countdown");
   check(MemoryBuildersRules.buildTicks(1)==900&&MemoryBuildersRules.buildTicks(2)<MemoryBuildersRules.buildTicks(1),"45-second first build and shorter subsequent rounds");
   check(MemoryBuildersRules.memoryTicks(100)==200&&MemoryBuildersRules.buildTicks(100)==160,"timer floors");
   int count=MemoryBuildersRules.patternCount();
   check(count>=40,"expanded model library");
   var names=new HashSet<String>();var patterns=new HashSet<Map<Integer,String>>();
   long[] scoreSum=new long[3];int tests=0;boolean missing=false,misplaced=false,wrongColor=false;
   for(int r=1;r<=count;r++){
     var model=MemoryBuildersRules.pattern(r);
     check(names.add(MemoryBuildersRules.patternName(r)),"unique nonblank model name");
     check(patterns.add(model)&&model.size()>=15&&model.size()<=80,"unique manageable model");
     var x=new HashSet<Integer>();var y=new HashSet<Integer>();var z=new HashSet<Integer>();
     for(int i:model.keySet()){check(i>=0&&i<cells,"legal model position");x.add(i%size);y.add(i/(size*size));z.add((i/size)%size);}
     check(x.size()>1&&y.size()>1&&z.size()>1,"genuinely three-dimensional model");
     check(Collections.min(x)==MemoryBuildersRules.centeredStart(Collections.max(x)-Collections.min(x)+1)
         &&Collections.min(z)==MemoryBuildersRules.centeredStart(Collections.max(z)-Collections.min(z)+1),"model centered on footprint");
     var palette=MemoryBuildersRules.inventory(model);
     check(palette.values().stream().mapToInt(v->v).sum()==model.size()&&palette.size()<=9,"exact supported hotbar counts");
     for(long seed=0;seed<30;seed++){
       for(int difficulty=0;difficulty<3;difficulty++){
         var bot=MemoryBuildersRules.botPlan(model,difficulty,seed);
         check(bot.equals(MemoryBuildersRules.botPlan(model,difficulty,seed)),"same seed same bot");
         check(bot.size()<=model.size()&&!bot.isEmpty(),"bounded nonempty bot");
         var spent=MemoryBuildersRules.inventory(bot);for(var e:spent.entrySet())check(e.getValue()<=palette.getOrDefault(e.getKey(),0),"bot spends only owned blocks");
         int previous=-1;
         for(var e:bot.entrySet()){
           int idx=e.getKey();check(idx>=0&&idx<cells&&idx>previous,"floor-up legal bot order");previous=idx;
           if(!model.containsKey(idx))misplaced=true;
           else if(!model.get(idx).equals(e.getValue()))wrongColor=true;
         }
         for(int idx:model.keySet())if(!bot.containsKey(idx))missing=true;
         int score=MemoryBuildersRules.accuracy(model,bot);check(score>0&&score<100,"bot is imperfect and beatable");
         scoreSum[difficulty]+=score;tests++;
       }
     }
   }
   check(MemoryBuildersRules.pattern(count+1).equals(pattern)&&MemoryBuildersRules.patternName(count+1).equals(MemoryBuildersRules.patternName(1)),"pattern cycle");
   var firstDeck=new HashSet<Integer>();var nextDeck=new HashSet<Integer>();
   for(int round=1;round<=count;round++){
     int index=MemoryBuildersRules.patternIndexForRound(round,42L);
     check(index>=0&&index<count&&firstDeck.add(index),"seeded shuffled cycle is unique");
     check(MemoryBuildersRules.patternForRound(round,42L).equals(MemoryBuildersRules.pattern(index+1)),"seeded model matches index");
     check(MemoryBuildersRules.patternNameForRound(round,42L).equals(MemoryBuildersRules.patternName(index+1)),"seeded name matches model");
     check(MemoryBuildersRules.patternIndexForRound(round,42L)==MemoryBuildersRules.patternIndexForRound(round+count,42L),"per match deterministic cycle");
     nextDeck.add(MemoryBuildersRules.patternIndexForRound(round,43L));
   }
   check(nextDeck.equals(firstDeck),"other seed also visits all models");
   boolean changed=false;
   for(int round=1;round<=count;round++)if(MemoryBuildersRules.patternIndexForRound(round,42L)!=MemoryBuildersRules.patternIndexForRound(round,43L))changed=true;
   check(changed,"different matches shuffle order");
   check(scoreSum[0]<scoreSum[1]&&scoreSum[1]<scoreSum[2],"difficulty bands improve accuracy");
   check(missing&&misplaced&&wrongColor,"bot makes all kinds of memory errors");
   System.out.println("Memory Builders smoke tests passed ("+count+" named 3D models, "+tests+" bot plans)");
 }
}
JAVA
javac -d "$D" "$P/"*.java
java -cp "$D" uk.bendiebuildstudios.partygames.MemorySmoke
