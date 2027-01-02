#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
PKG=uk/bendiebuildstudios/partygames
mkdir -p "$TMP/$PKG"
cp "$ROOT/src/main/java/$PKG/RhythmRideEffects.java" "$TMP/$PKG/"
cat > "$TMP/$PKG/LightingEffectsSmoke.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
import java.util.*;
final class LightingEffectsSmoke{
 static void check(boolean yes,String msg){if(!yes)throw new AssertionError(msg);}
 public static void main(String[] a){
  var fallback=RhythmRideEffects.Timeline.from(List.of(2000L,2400L));
  check(!fallback.authored()&&fallback.pulse(0)==0&&fallback.pulse(2000)==1,"fallback");
  var lights=RhythmRideEffects.Timeline.authored(List.of(
    new RhythmRideEffects.LightEvent(100,0,6,1), new RhythmRideEffects.LightEvent(400,0,0,1),
    new RhythmRideEffects.LightEvent(500,1,1,.6),new RhythmRideEffects.LightEvent(800,2,11,.7),
    new RhythmRideEffects.LightEvent(900,1,0,1)));
  check(lights.authored()&&lights.size()==5,"authored");
  check(lights.pulse(99)==0&&lights.pulse(100)==1&&lights.pulse(399)>0&&lights.pulse(400)==0,"intro flash then off");
  int red=lights.tint(100);check(((red>>16)&255)>(red&255),"red source");
  check(Math.abs(lights.pulse(500)-.6)<.0001,"steady brightness");
  int blue=lights.tint(500);check((blue&255)>((blue>>16)&255),"blue source");
  check(Math.abs(lights.pulse(800)-.7)<.0001&&lights.pulse(900)>0&&lights.pulse(1300)==0,"independent group fade");
  for(long ms=-1000;ms<2000;ms++)for(int layer=0;layer<3;layer++){
   double p=lights.pulse(ms);int c=RhythmRideEffects.farLight(p,layer,lights.tint(ms));
   check(Double.isFinite(p)&&p>=0&&p<=1&&(c>>>24)<=195,"bounded local glow");
  }
  System.out.println("Lighting effects: exact intro, on/off, group color, fade, fallback and bounds PASS");
 }
}
JAVA
javac -d "$TMP/classes" "$TMP/$PKG/RhythmRideEffects.java" "$TMP/$PKG/LightingEffectsSmoke.java"
java -cp "$TMP/classes" uk.bendiebuildstudios.partygames.LightingEffectsSmoke
GSON="$(printenv GSON_JAR || true)"
if [ -z "$GSON" ]; then
  GSON="$(find "$HOME/.gradle/caches" -type f -name 'gson-*.jar' 2>/dev/null | grep -vE 'sources|javadoc' | head -1 || true)"
fi
if [ -z "$GSON" ] || [ ! -f "$GSON" ]; then
  echo "Importer integration skipped: set GSON_JAR to Gson from Gradle cache."
  exit 0
fi
cp "$ROOT/src/main/java/$PKG/RideBeatSaberImport.java" "$ROOT/src/main/java/$PKG/RhythmEngine.java" "$TMP/$PKG/"
cat > "$TMP/$PKG/RideLocalAudio.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
final class RideLocalAudio {
 static final int MAX_BYTES=40*1024*1024;static final String PREFIX="local_ride/";
 static long duration(byte[] bytes){throw new AssertionError("chart-only fixture never reads audio");}
}
JAVA
cat > "$TMP/$PKG/LightingImportSmoke.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
import com.google.gson.*;
import java.nio.file.*;
import java.util.*;
final class LightingImportSmoke{
 static void check(boolean yes,String msg){if(!yes)throw new AssertionError(msg);}
 public static void main(String[] args)throws Exception{
  Path imports=Path.of(args[0]),song=Files.createDirectory(imports.resolve("fixture"));
  Files.writeString(song.resolve("Info.dat"),"""
    {"_version":"2.1.0","_songName":"Lighting fixture","_songAuthorName":"Test","_beatsPerMinute":120,
    "_difficultyBeatmapSets":[{"_beatmapCharacteristicName":"Standard","_difficultyBeatmaps":[
    {"_difficulty":"Normal","_beatmapFilename":"Normal.dat"},
    {"_difficulty":"Expert","_beatmapFilename":"Expert.dat"},
    {"_difficulty":"Hard","_beatmapFilename":"Hard.dat"}]}]}
    """);
  Files.writeString(song.resolve("Normal.dat"),"""
    {"_version":"2.0.0","_notes":[{"_time":4,"_type":0},{"_time":5,"_type":1}],
     "_events":[{"_time":0,"_type":0,"_value":6},{"_time":1,"_type":0,"_value":0},
     {"_time":2,"_type":8,"_value":1},{"_time":-1,"_type":0,"_value":1}]}
    """);
  Files.writeString(song.resolve("Expert.dat"),"""
    {"version":"3.2.0","colorNotes":[{"b":4,"c":0},{"b":5,"c":1}],
    "bpmEvents":[{"b":2,"m":240}],"basicBeatmapEvents":[{"b":1,"et":1,"i":1,"f":0.5},
    {"b":3,"et":1,"i":0,"f":1}]}
    """);
  Files.writeString(song.resolve("Hard.dat"),"""
    {"version":"3.2.0","colorNotes":[{"b":4,"c":0},{"b":5,"c":1}],"basicBeatmapEvents":[]}
    """);
  var out=RideBeatSaberImport.convert(imports,"fixture",Set.of()).chart();
  check(out.getAsJsonObject("charts").getAsJsonArray("normal").get(0).getAsJsonObject().get("ms").getAsLong()==2000,"v2 note unchanged");
  check(out.getAsJsonObject("charts").getAsJsonArray("expert").get(0).getAsJsonObject().get("ms").getAsLong()==1500,"v3 BPM note unchanged");
  var source=out.getAsJsonObject("lighting");
  check(source.getAsJsonArray("normal").size()==2&&source.getAsJsonArray("expert").size()==2&&!source.has("hard"),"filtered source event groups");
  check(source.getAsJsonArray("expert").get(1).getAsJsonObject().get("ms").getAsLong()==1250,"v3 lighting BPM alignment");
  long duration=out.get("durationMs").getAsLong();
  var n=RideBeatSaberImport.lightingTimeline(out,"normal",duration);
  var e=RideBeatSaberImport.lightingTimeline(out,"expert",duration);
  check(n.pulse(0)==1&&n.pulse(500)==0,"v2 intro timing");
  check(Math.abs(e.pulse(500)-.5)<.001&&e.pulse(1250)==0,"v3 intro and off timing");
  check(RideBeatSaberImport.lightingTimeline(out,"hard",duration)==null,"missing lights fallback");
  System.out.println("Beat Saber v2/v3 importer: actual source lighting, BPM timings, unmodified notes and fallback PASS");
 }
}
JAVA
mkdir -p "$TMP/imports"
javac -cp "$GSON" -d "$TMP/classes" "$TMP/$PKG/"*.java
java -cp "$TMP/classes:$GSON" uk.bendiebuildstudios.partygames.LightingImportSmoke "$TMP/imports"
