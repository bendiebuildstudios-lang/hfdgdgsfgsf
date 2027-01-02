#!/usr/bin/env bash
set -euo pipefail
DIR=$(mktemp -d)
trap 'rm -rf "$DIR"' EXIT
P="$DIR/uk/bendiebuildstudios/partygames"
mkdir -p "$P"
cp src/main/java/uk/bendiebuildstudios/partygames/FortniteArcadePuzzleActionModel.java "$P/"
cat > "$P/PuzzleActionSmoke.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
import java.util.*;
final class PuzzleActionSmoke {
 static void check(boolean v,String msg){if(!v)throw new AssertionError(msg);}
 public static void main(String[] args){
  var m=new FortniteArcadePuzzleActionModel.Marble(new Random(5));check(m.chain.size()==14&&m.path.size()>5,"marble initial path");
  m.chain.clear();m.chain.addAll(List.of(1,1,2,2,2,1));double old=m.head;check(m.popAt(3)==6&&m.chain.isEmpty()&&m.head<old,"match, cascade and rollback");
  var p=new FortniteArcadePuzzleActionModel.Peggle(new Random(1));check(p.orange==10&&p.balls==10,"Peggle initial");
  p.pegs.clear();p.pegs.add(new FortniteArcadePuzzleActionModel.Peggle.Peg(170,25,true));p.orange=1;
  check(p.fire(170,100),"launch ball");for(int i=0;i<350&&!p.won&&!p.lost;i++)p.tick();check(p.won&&p.orange==0&&p.score>=10,"peg collision and ball reaches bottom");
  for(int level=1;level<=50;level++){var r=new FortniteArcadePuzzleActionModel.Rope(new Random(level));r.level=level;r.setup();check(r.cut(0)&&r.cut(1),"cut ropes");for(int i=0;i<200&&!r.won&&!r.lost;i++)r.tick();check(r.won,"solvable direct drop level "+level);}
  var c=new FortniteArcadePuzzleActionModel.Candy(new Random(8));check(c.colors.length==64&&c.moves==25,"Candy initial");
  c.special[0]=4;check(c.click(0)&&c.click(1),"powerup swap");check(c.flash>0&&c.moves==24,"swap consumes one move");
  for(int i=0;i<200&&!c.won&&!c.lost;i++)c.tick();check(c.score>=40,"powerup scores");
  System.out.println("Marble, Peggle, all 50 rope drops and Candy powerup tests passed.");
 }
}
JAVA
javac -d "$DIR/classes" "$P"/*.java
java -cp "$DIR/classes" uk.bendiebuildstudios.partygames.PuzzleActionSmoke
