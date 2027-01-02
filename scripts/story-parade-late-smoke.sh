#!/usr/bin/env bash
# Pure geometry + dispatch smoke: compile actual late scene source against small renderer stubs.
set -euo pipefail
root="$(cd "$(dirname "$0")/.." && pwd)"
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
pkg="$tmp/uk/bendiebuildstudios/partygames"
mkdir -p "$pkg" "$tmp/com/mojang/blaze3d/vertex" "$tmp/net/fabricmc/fabric/api/client/rendering/v1/level" "$tmp/net/minecraft/client/renderer/state/level"
cp "$root/src/main/java/uk/bendiebuildstudios/partygames/StoryParadeLate.java" "$pkg/"
cat > "$tmp/com/mojang/blaze3d/vertex/PoseStack.java" <<'JAVA'
package com.mojang.blaze3d.vertex; public class PoseStack {}
JAVA
cat > "$tmp/net/fabricmc/fabric/api/client/rendering/v1/level/LevelRenderContext.java" <<'JAVA'
package net.fabricmc.fabric.api.client.rendering.v1.level; public interface LevelRenderContext {}
JAVA
cat > "$tmp/net/minecraft/client/renderer/state/level/LevelRenderState.java" <<'JAVA'
package net.minecraft.client.renderer.state.level; public class LevelRenderState {}
JAVA
cat > "$pkg/ParadeTimeline.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
final class ParadeTimeline {
 record Pose(double x,double y,double z,float yaw) {
   Pose local(double side,double lift,double forward){return new Pose(x+side,y+lift,z+forward,yaw);}
 }
}
JAVA
cat > "$pkg/PartyParade.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
import java.util.*;
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.renderer.state.level.LevelRenderState;
final class PartyParade {
 record Box(float x1,float y1,float z1,float x2,float y2,float z2,int color){}
 static List<Box> latest=List.of();
 static long now=0;
 static int actorCount;
 static long elapsed(){return now;}
 static void add(List<Box> b,double x1,double y1,double z1,double x2,double y2,double z2,int c){b.add(new Box((float)x1,(float)y1,(float)z1,(float)x2,(float)y2,(float)z2,c));}
 static void draw(LevelRenderContext context,PoseStack stack,ParadeTimeline.Pose p,List<Box> b){latest=b;}
 static void renderActor(LevelRenderState state,String key,String role,ParadeTimeline.Pose p,float yaw,float pitch,float swing,String hat,float scale){
  if(!Double.isFinite(p.x())||!Double.isFinite(p.y())||!Double.isFinite(p.z())||scale<=0||!Float.isFinite(yaw))throw new AssertionError("Invalid actor");
  actorCount++;
 }
}
JAVA
cat > "$pkg/Smoke.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
import java.util.*;
final class Smoke {
 static void check(boolean condition,String message){if(!condition)throw new AssertionError(message);}
 public static void main(String[] args){
   var p=new ParadeTimeline.Pose(25,70,80,0);
   for(int scene=27;scene<=34;scene++){
     Set<Integer> hashes=new HashSet<>();int max=0;
     for(long t=0;t<16000;t+=127){
       var boxes=StoryParadeLate.geometry(scene,t);
       check(!boxes.isEmpty()&&boxes.size()<2500,"geometry budget scene "+scene+" n="+boxes.size());
       max=Math.max(max,boxes.size());hashes.add(boxes.hashCode());
       for(var b:boxes){
          check(Float.isFinite(b.x1())&&Float.isFinite(b.y1())&&Float.isFinite(b.z1())&&Float.isFinite(b.x2())&&Float.isFinite(b.y2())&&Float.isFinite(b.z2()),"non-finite");
          check(b.x2()>b.x1()&&b.y2()>b.y1()&&b.z2()>b.z1(),"degenerate");
          check(b.y1()>-.5&&b.y2()<9&&Math.abs(b.x1())<7&&Math.abs(b.x2())<7&&Math.abs(b.z1())<8&&Math.abs(b.z2())<8,"scene envelope "+scene+" "+b);
       }
     }
     check(hashes.size()>5,"static scene "+scene);
     PartyParade.now=4300;PartyParade.actorCount=0;
     StoryParadeLate.render(null,null,scene,p,8900);
     check(PartyParade.latest.equals(StoryParadeLate.geometry(scene,(scene==28||scene==29)?4300:8900)),"wrong render timing");
     StoryParadeLate.extract(null,scene,p,8900);
     int expected=switch(scene){case 29->1;case 30->3;case 31->6;case 34->2;default->0;};
     check(PartyParade.actorCount==expected,"actor count "+scene);
     System.out.println("Scene "+scene+": maximum boxes="+max+", unique poses="+hashes.size());
   }
   check(StoryParadeLate.antScale(0)==1,"adult start");
   check(Math.abs(StoryParadeLate.antScale(5000)-.18)<.01,"shrunken");
   check(Math.abs(StoryParadeLate.antScale(10000)-2.5)<.01,"giant");
   check(StoryParadeLate.geometry(999,0).isEmpty(),"unknown scene");
   System.out.println("Late story-parade geometry and dispatch passed.");
 }
}
JAVA
javac -d "$tmp/classes" $(find "$tmp" -name '*.java')
java -cp "$tmp/classes" uk.bendiebuildstudios.partygames.Smoke
