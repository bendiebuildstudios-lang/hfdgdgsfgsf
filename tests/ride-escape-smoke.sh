#!/usr/bin/env bash
set -euo pipefail
# Compile the actual Escape gate against minimal Minecraft/GLFW interfaces, exercising screen and session boundaries.
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
P="$TMP/uk/bendiebuildstudios/partygames"
mkdir -p "$P" "$TMP/net/minecraft/client" "$TMP/org/lwjgl/glfw"
cp "$ROOT/src/main/java/uk/bendiebuildstudios/partygames/RideEscapeMenu.java" "$P/"
cat >"$TMP/net/minecraft/client/Minecraft.java" <<'JAVA'
package net.minecraft.client;
public class Minecraft {
 public Object level=new Object(),player=new Object();
 public Gui gui=new Gui();
 private static final Minecraft INSTANCE=new Minecraft();
 public static Minecraft getInstance(){return INSTANCE;}
 public static class Gui {Object screen;public Object screen(){return screen;}public void setScreen(Object v){screen=v;}}
}
JAVA
cat >"$TMP/org/lwjgl/glfw/GLFW.java" <<'JAVA'
package org.lwjgl.glfw;
public class GLFW {
 public static final int GLFW_KEY_ESCAPE=256, GLFW_PRESS=1;
 public static long current=123;
 public static long glfwGetCurrentContext(){return current;}
}
JAVA
cat >"$P/PartyRhythmRide.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
public class PartyRhythmRide {
 static boolean live,controls;
 public static boolean muteDefaultMusic(){return live;}
 public static boolean controlsActive(){return controls;}
}
JAVA
cat >"$P/PartyRhythmRideScreen.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
public class PartyRhythmRideScreen { static void openLastBrowse(){net.minecraft.client.Minecraft.getInstance().gui.setScreen(new PartyRhythmRideScreen());} }
JAVA
cat >"$P/EscapeTest.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
import net.minecraft.client.Minecraft;
public class EscapeTest {
 static final Minecraft mc=Minecraft.getInstance();
 static void yes(boolean v){if(!v)throw new AssertionError("Expected intercept");}
 static void no(boolean v){if(v)throw new AssertionError("Unexpected intercept");}
 public static void main(String[] args){
  no(RideEscapeMenu.intercept(123,1,256)); // idle
  PartyRhythmRide.live=PartyRhythmRide.controls=true;
  no(RideEscapeMenu.intercept(123,0,256)); // release
  no(RideEscapeMenu.intercept(123,2,256)); // repeat
  no(RideEscapeMenu.intercept(123,1,65)); // other key
  no(RideEscapeMenu.intercept(456,1,256)); // other window
  no(RideEscapeMenu.intercept(0,1,256));
  Object chat=new Object();mc.gui.setScreen(chat);
  no(RideEscapeMenu.intercept(123,1,256));yes(mc.gui.screen()==chat);
  mc.gui.setScreen(null);mc.player=null;
  no(RideEscapeMenu.intercept(123,1,256));
  mc.player=new Object();mc.level=null;
  no(RideEscapeMenu.intercept(123,1,256));
  mc.level=new Object();
  PartyRhythmRide.controls=false;no(RideEscapeMenu.intercept(123,1,256));
  PartyRhythmRide.controls=true;yes(RideEscapeMenu.intercept(123,1,256));
  yes(mc.gui.screen() instanceof PartyRhythmRideScreen);
  no(RideEscapeMenu.intercept(123,1,256)); // Escape while own screen open goes through vanilla
  mc.gui.setScreen(null);PartyRhythmRide.live=false;
  no(RideEscapeMenu.intercept(123,1,256)); // finished
  System.out.println("Ride Escape gate passes.");
 }
}
JAVA
javac -d "$TMP/out" $(find "$TMP" -name '*.java')
java -cp "$TMP/out" uk.bendiebuildstudios.partygames.EscapeTest
# Actual screen must not pause, and the mixin callback must consume only intercepted input.
grep -Fq 'public boolean isPauseScreen(){return false;}' "$ROOT/src/main/java/uk/bendiebuildstudios/partygames/PartyRhythmRideScreen.java"
grep -Fq 'if(RideEscapeMenu.intercept(window,action,event.key()))ci.cancel();' "$ROOT/src/main/java/uk/bendiebuildstudios/partygames/mixin/RideEscapeMenuMixin.java"
