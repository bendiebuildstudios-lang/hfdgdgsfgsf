#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
TMP="$(mktemp -d)";trap 'rm -rf "$TMP"' EXIT
P="$TMP/uk/bendiebuildstudios/partygames"
mkdir -p "$P" "$TMP/net/minecraft/client" "$TMP/net/minecraft/world/entity"
cp "$ROOT/src/main/java/uk/bendiebuildstudios/partygames/"{RidePitchLimit,RideAimPunch,RideTuning}.java "$P/"
cat > "$TMP/net/minecraft/world/entity/Entity.java" <<'JAVA'
package net.minecraft.world.entity;
public class Entity {public float pitch,xRotO;public float getXRot(){return pitch;}public void setXRot(float p){pitch=p;}}
JAVA
cat > "$TMP/net/minecraft/client/Minecraft.java" <<'JAVA'
package net.minecraft.client;
import net.minecraft.world.entity.Entity;
public class Minecraft {
 public Object level=new Object();public Entity player=new Entity();public Gui gui=new Gui();
 private static final Minecraft INSTANCE=new Minecraft();
 public static Minecraft getInstance(){return INSTANCE;}
 public static class Gui {public Object screen; public Object screen(){return screen;}}
}
JAVA
cat > "$P/PartyRhythmRide.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
public class PartyRhythmRide {static float minimum=Float.NaN;public static float maxUpwardPitch(){return minimum;}}
JAVA
cat > "$P/RhythmEngine.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
final class RhythmEngine {record Visible(long ms,int lane,int slot,boolean high){}}
JAVA
cat > "$P/PitchTest.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
public class PitchTest {
 static void check(boolean b){if(!b)throw new AssertionError();}
 static void rotation(Entity e,float p,float old){e.pitch=p;e.xRotO=old;}
 public static void main(String[] args){
  var mc=Minecraft.getInstance();var p=mc.player;
  rotation(p,-80,-70);RidePitchLimit.apply(p);check(p.pitch==-80&&p.xRotO==-70);
  PartyRhythmRide.minimum=0;RidePitchLimit.apply(p);check(p.pitch==0&&p.xRotO==0);
  rotation(p,20,-15);RidePitchLimit.apply(p);check(p.pitch==20&&p.xRotO==0);
  rotation(p,-35,-40);PartyRhythmRide.minimum=-25;RidePitchLimit.apply(p);check(p.pitch==-25&&p.xRotO==-25);
  rotation(p,-18,-22);RidePitchLimit.apply(p);check(p.pitch==-18&&p.xRotO==-22);
  rotation(p,-70,-80);mc.gui.screen=new Object();RidePitchLimit.apply(p);check(p.pitch==-70&&p.xRotO==-80);mc.gui.screen=null;
  var other=new Entity();rotation(other,-70,-80);RidePitchLimit.apply(other);check(other.pitch==-70&&other.xRotO==-80);
  mc.level=null;RidePitchLimit.apply(p);check(p.pitch==-70&&p.xRotO==-80);mc.level=new Object();
  var origin=new RideAimPunch.Point(0,0,0);int tests=0;boolean[] slots=new boolean[9];
  for(int speed:new int[]{50,100,180})for(float travel:new float[]{1f,10f,28f})for(int lane=0;lane<2;lane++)for(long t=10000;t<10200;t++)for(int delta:new int[]{-180,0,180}){
   long lead=new RideTuning(0,speed).leadMs(4500);
   var n=new RhythmEngine.Visible(t,lane,0,false);var target=RideAimPunch.target(n,t+delta,lead,travel,2.65f,180);var c=target.center();
   slots[(int)Math.round(c.x()+1)+3*(int)Math.round((c.y()+.42)/.72)]=true;
   // Pick a point just inside the back face, at the center or a little below it.
   double z=c.z()+target.depth()/2-.002,y=c.y()-0.10;
   float yaw=(float)-Math.toDegrees(Math.atan2(c.x(),z));
   float pitch=(float)-Math.toDegrees(Math.atan2(y,Math.hypot(c.x(),z)));
   check(pitch>=-25);
   check(Double.isFinite(RideAimPunch.intersection(origin,RideAimPunch.look(yaw,pitch,0),target)));tests++;
  }
  for(boolean b:slots)check(b);
  System.out.println("Local pitch gate and "+tests+" grid/perfect-window reachability cases passed.");
 }
}
JAVA
javac -d "$TMP/out" $(find "$TMP" -name '*.java')
java -cp "$TMP/out" uk.bendiebuildstudios.partygames.PitchTest
