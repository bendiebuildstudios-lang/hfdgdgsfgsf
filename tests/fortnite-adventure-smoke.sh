#!/usr/bin/env bash
set -euo pipefail
DIR=$(mktemp -d)
trap 'rm -rf "$DIR"' EXIT
P="$DIR/uk/bendiebuildstudios/partygames"
mkdir -p "$P"
cp src/main/java/uk/bendiebuildstudios/partygames/FortniteArcadeAdventureModel.java "$P/"
cat > "$P/AdventureSmoke.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
import java.util.*;
final class AdventureSmoke {
 static void check(boolean v,String msg){if(!v)throw new AssertionError(msg);}
 public static void main(String[] args){
  var p=new FortniteArcadeAdventureModel.Pac(new Random(5));
  check(p.walls.length==285&&p.ghosts.length==3&&p.lives==3&&p.level==1,"Pac 19x15 and ghosts");
  check(p.next(9,0)==14*19+9&&p.next(7*19,2)==7*19+18,"wrap tunnels");
  for(int level=1;level<=5;level++){p.level=level;p.setup();int[] ds=p.distances(p.player);check(p.left>100,"pellets populated");for(int i=0;i<285;i++)if(p.pellets[i])check(ds[i]<9999,"every pellet reachable");}
  p.level=5;p.setup();Arrays.fill(p.pellets,false);p.left=0;p.input(0);p.tick();check(p.won,"fifth level completion");
  var b=new FortniteArcadeAdventureModel.Bomber(new Random(3));b.place(0);for(int i=0;i<40;i++)b.tick(-1,false);check(b.hp[0]==3,"own bomb never harms player");
  var enemy=new FortniteArcadeAdventureModel.Bomber(new Random(4));enemy.pos[1]=enemy.pos[0]+1;enemy.board[enemy.pos[1]]=0;enemy.place(1);
  var bomb=enemy.bombs.get(0);enemy.explode(bomb);enemy.tick(-1,false);check(enemy.hp[0]==2&&enemy.hp[1]==3,"enemy blast damages; own blast safe");
  var s=new FortniteArcadeAdventureModel.Slither(new Random(1));check(s.snakes.size()==4&&s.snakes.get(0).size()==7&&s.food.size()==64,"Slither initial");
  var a=new FortniteArcadeAdventureModel.Agar(new Random(2));check(a.bots.length==5&&a.food.size()==85,"Agar initial");
  double x=a.player.x;a.target(20,9);a.tick(-1);check(a.player.x>x&&a.player.x<20,"continuous Agar movement");
  for(int i=0;i<2000&&!a.lost;i++)a.tick(i/100%4);check(Double.isFinite(a.player.x)&&Double.isFinite(a.player.mass),"Agar finite");
  System.out.println("Fortnite adventure simulations: Pac-Man, Bomber, Slither and Agar passed.");
 }
}
JAVA
javac -d "$DIR/classes" "$P"/*.java
java -cp "$DIR/classes" uk.bendiebuildstudios.partygames.AdventureSmoke
