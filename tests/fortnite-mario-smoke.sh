#!/usr/bin/env bash
set -euo pipefail
DIR=$(mktemp -d)
trap 'rm -rf "$DIR"' EXIT
P="$DIR/uk/bendiebuildstudios/partygames"
mkdir -p "$P"
cp src/main/java/uk/bendiebuildstudios/partygames/FortniteArcadeMarioModel.java "$P/"
cat > "$P/MarioSmoke.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
import java.util.*;
final class MarioSmoke {
 static void check(boolean v,String msg){if(!v)throw new AssertionError(msg);}
 public static void main(String[] args){
  var m=new FortniteArcadeMarioModel(new Random(1),true);
  check(FortniteArcadeMarioModel.WIDTH==72&&FortniteArcadeMarioModel.LEVELS==15,"72 columns and 15 levels");
  check(m.gap(12)&&!m.gap(11),"recovered first stage gap");
  m.player.x=9.5;m.player.y=FortniteArcadeMarioModel.FLOOR;m.player.ground=true;
  m.physics(m.player,0,true,true);
  for(int i=0;i<10;i++)m.physics(m.player,0,false,true);
  check(m.blocks.get(9)==FortniteArcadeMarioModel.USED&&m.player.y-m.player.height()>=4.35-.01,"mystery struck without jump through");
  m.player.big=true;m.invulnerable=0;m.damage(false);check(!m.player.big&&m.lives==3,"grow power absorbs hit");m.damage(false);check(m.lives==3,"damage cooldown");
  for(int level=1;level<=15;level++){m.level=level;m.setup();check(m.coins.size()>10&&m.enemies.size()==4,"level content "+level);if(level==8||level==13)check(m.underwater(),"water stage");}
  m.level=2;m.setup();check(m.pipe(18),"pipe exists");int shown=0;for(int tick=0;tick<150;tick++){m.clock=tick;if(m.piranhaVisible(18))shown++;}check(shown==39,"piranha hides most of cycle");
  m.beginBonus();check(m.underground&&m.undergroundCoins.size()==12,"bonus pipe");m.exitBonus();check(!m.underground&&m.player.x>43,"bonus exit");
  m.level=5;m.setup();m.player.x=71;m.tick(0,false,false);check(m.castle,"castle boss stage");
  m.player.x=15.3;m.tick(0,false,false);check(m.levelPause>0,"castle switch ends level");
  m.level=15;m.setup();m.player.x=71;m.tick(0,false,false);for(int i=0;i<30;i++)m.tick(0,false,false);check(m.won,"final level wins");
  var c=new FortniteArcadeMarioModel(new Random(3),true);c.player.x=25;for(int i=0;i<20;i++)c.tick(0,false,false);check(Math.abs(c.friend.x-c.player.x)<8,"companion follows player");
  System.out.println("Mario stage maps, solid block physics, damage grace, pipe/castle progression and companion passed.");
 }
}
JAVA
javac -d "$DIR/classes" "$P/"*.java
java -cp "$DIR/classes" uk.bendiebuildstudios.partygames.MarioSmoke
