#!/usr/bin/env bash
set -euo pipefail
D=$(mktemp -d)
trap 'rm -rf "$D"' EXIT
P="$D/uk/bendiebuildstudios/partygames"
mkdir -p "$P"
cp src/main/java/uk/bendiebuildstudios/partygames/{StoryParadeMiddleA,ParadeTimeline,ParadeDeadpoolDance}.java "$P/"
cp tests/StoryParadeMiddleASmoke.java "$P/"
mkdir -p "$D/com/mojang/blaze3d/vertex"
cat > "$D/com/mojang/blaze3d/vertex/PoseStack.java" <<'JAVA'
package com.mojang.blaze3d.vertex; public class PoseStack {}
JAVA
mkdir -p "$D/net/fabricmc/fabric/api/client/rendering/v1/level"
cat > "$D/net/fabricmc/fabric/api/client/rendering/v1/level/LevelRenderContext.java" <<'JAVA'
package net.fabricmc.fabric.api.client.rendering.v1.level; public class LevelRenderContext {}
JAVA
mkdir -p "$D/net/minecraft/client/renderer/state/level"
cat > "$D/net/minecraft/client/renderer/state/level/LevelRenderState.java" <<'JAVA'
package net.minecraft.client.renderer.state.level; public class LevelRenderState {}
JAVA
mkdir -p "$D/uk/bendiebuildstudios/partygames"
cat > "$D/uk/bendiebuildstudios/partygames/PartyParade.java" <<'JAVA'
package uk.bendiebuildstudios.partygames; import java.util.*; import com.mojang.blaze3d.vertex.PoseStack; import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext; import net.minecraft.client.renderer.state.level.LevelRenderState; class PartyParade {static record Box(float x1,float y1,float z1,float x2,float y2,float z2,int color){} static List<Box> last=List.of(); static Set<String> actors=new HashSet<>();static void add(List<Box> b,double x,double y,double z,double X,double Y,double Z,int c){b.add(new Box((float)x,(float)y,(float)z,(float)X,(float)Y,(float)Z,c));} static void draw(LevelRenderContext ctx,PoseStack s,ParadeTimeline.Pose p,List<Box>b){last=List.copyOf(b);}static void renderActor(LevelRenderState state,String key,String role,ParadeTimeline.Pose p,float bodyYaw,float pitch,float swing,String hat){actors.add(key+":"+role);}}
JAVA
mkdir -p "$D/uk/bendiebuildstudios/partygames"
cat > "$D/uk/bendiebuildstudios/partygames/PartyParadeDeadpool.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;import com.mojang.blaze3d.vertex.PoseStack;import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;class PartyParadeDeadpool{static int calls;static void render(LevelRenderContext ctx,PoseStack s,ParadeTimeline.Pose p,long age){calls++;}}
JAVA
javac -d "$D" $(find "$D" -name '*.java')
java -cp "$D" uk.bendiebuildstudios.partygames.StoryParadeMiddleASmoke
