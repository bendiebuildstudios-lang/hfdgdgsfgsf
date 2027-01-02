#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
PKG=uk/bendiebuildstudios/partygames
mkdir -p "$TMP/$PKG" "$TMP/net/minecraft/client" "$TMP/net/minecraft/sounds"
cp "$ROOT/src/main/java/$PKG/RideMusicMute.java" "$TMP/$PKG/"
cat > "$TMP/net/minecraft/sounds/SoundSource.java" <<'JAVA'
package net.minecraft.sounds;
public enum SoundSource { MUSIC, UI, BLOCKS }
JAVA
cat > "$TMP/net/minecraft/client/Minecraft.java" <<'JAVA'
package net.minecraft.client;
import net.minecraft.sounds.SoundSource;
import uk.bendiebuildstudios.partygames.RideMusicMute;
public final class Minecraft{
 public static final Minecraft INSTANCE=new Minecraft();
 public static Minecraft getInstance(){return INSTANCE;}
 public final Manager actual=new Manager();
 public Manager manager=actual;
 public Manager getSoundManager(){return manager;}
 public static final class Manager{
  public int refreshes;public boolean fail;public float option=.73f,gain=.42f,effective=option*gain;
  public void refreshCategoryVolume(SoundSource source){
   if(source!=SoundSource.MUSIC)throw new AssertionError("unexpected category");
   refreshes++;
   if(fail)throw new IllegalStateException("temporary sound refresh failure");
   effective=RideMusicMute.muted()?0:option*gain;
  }
 }
}
JAVA
cat > "$TMP/$PKG/PartyRhythmRide.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
public final class PartyRhythmRide{
 static boolean active;
 public static boolean muteDefaultMusic(){return active;}
}
JAVA
cat > "$TMP/$PKG/RideMusicMuteSmoke.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
import net.minecraft.client.Minecraft;
final class RideMusicMuteSmoke{
 static void check(boolean v,String m){if(!v)throw new AssertionError(m);}
 public static void main(String[] a){
  var mc=Minecraft.INSTANCE;var manager=mc.actual;
  RideMusicMute.sync();check(manager.refreshes==0&&!RideMusicMute.muted(),"idle");
  PartyRhythmRide.active=true;RideMusicMute.sync();
  check(RideMusicMute.muted()&&manager.effective==0&&manager.option==.73f&&manager.gain==.42f,"entry");
  RideMusicMute.sync();check(manager.refreshes==1,"no repeated refresh");
  // User intentionally changes their regular setting during a ride; never overwrite it.
  manager.option=.29f;
  PartyRhythmRide.active=false;RideMusicMute.sync();
  check(!RideMusicMute.muted()&&manager.effective==manager.option*manager.gain&&manager.option==.29f&&manager.gain==.42f,"exact release");
  manager.fail=true;PartyRhythmRide.active=true;RideMusicMute.sync();
  check(RideMusicMute.muted(),"safe predicate while sound device unavailable");
  manager.fail=false;RideMusicMute.sync();
  check(manager.effective==0,"retry entry");
  mc.manager=null;PartyRhythmRide.active=false;RideMusicMute.sync();
  check(!RideMusicMute.muted(),"immediate release predicate even if disconnected");
  mc.manager=manager;RideMusicMute.sync();
  check(manager.effective==manager.option*manager.gain,"retry restore after sound device returns");
  System.out.println("Ride MUSIC lease: entry, exact setting/gain preservation, disconnect/retry and idempotence PASS");
 }
}
JAVA
javac -d "$TMP/classes" "$TMP"/net/minecraft/sounds/*.java "$TMP"/net/minecraft/client/*.java "$TMP/$PKG/"*.java
java -cp "$TMP/classes" uk.bendiebuildstudios.partygames.RideMusicMuteSmoke
