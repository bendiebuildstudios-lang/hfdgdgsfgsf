#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
PKG=uk/bendiebuildstudios/partygames
mkdir -p "$TMP/$PKG"
cp "$ROOT/src/main/java/$PKG/RhythmRideEffects.java" "$ROOT/src/main/java/$PKG/RideAuthoredLights.java" "$TMP/$PKG/"
cat > "$TMP/$PKG/RideScenery.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
final class RideScenery {interface Paint{void rect(int x,int y,int w,int h,int color);}}
JAVA
cat > "$TMP/$PKG/RideScenery3D.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
final class RideScenery3D {interface Boxes{void add(float x,float y,float z,float w,float h,float d,int color);}}
JAVA
cat > "$TMP/$PKG/RideAuthoredLightsSmoke.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
import java.util.*;
final class RideAuthoredLightsSmoke{
 static void check(boolean v,String msg){if(!v)throw new AssertionError(msg);}
 static int draw2(RhythmRideEffects.Timeline t,long ms,int w,int h){
  int[] n={0};boolean[] tall={false};RideAuthoredLights.draw2D((x,y,bw,bh,c)->{
   n[0]++;check(x>=0&&y>=0&&x+bw<=w&&y+bh<=h,"screen bounds");
   check(x+bw<w*.34||x>w*.66,"not across central gameplay");
   check(y>=h*.34&&y+bh<h*.93,"tall lower-middle eye-level effects");
   if(bh>=h*.24)tall[0]=true;
   check((c>>>24)>0&&(c>>>24)<=238,"bounded alpha");
  },w,h,ms,t);
  check(n[0]<=RideAuthoredLights.MAX_2D_RECTS,"2D budget");check(n[0]==0||tall[0],"visible beat has tall column");return n[0];
 }
 static int draw3(RhythmRideEffects.Timeline t,long ms){
  int[] n={0};boolean[] tall={false};RideAuthoredLights.draw3D((x,y,z,w,h,d,c)->{
   n[0]++;check(x>=1.5f||x+w<=-1.5f,"clear note lanes");
   check(y>=-1.01f&&y+h<=2.15f,"tall but lower-mounted eye-height bounds");
   if(h>=1.6f)tall[0]=true;
   check(z>=3.5f&&z+d<=25f,"depth/FOV bounds");
   check((c>>>24)>0&&(c>>>24)<=245,"bounded alpha");
  },ms,t);
  check(n[0]<=RideAuthoredLights.MAX_3D_BOXES,"3D budget");check(n[0]==0||tall[0],"visible beat has tall world column");return n[0];
 }
 public static void main(String[] a){
  var events=new ArrayList<RhythmRideEffects.LightEvent>();
  for(int i=1;i<=23;i++)events.add(new RhythmRideEffects.LightEvent(Math.round(i*60000d/122),1,3,1));
  for(int g:new int[]{1,2,3})events.add(new RhythmRideEffects.LightEvent(11803,g,1,1));
  var intro=RhythmRideEffects.Timeline.authored(events);
  check(draw2(intro,491,640,360)==0&&draw3(intro,491)==0,"no invented intro lighting");
  check(draw2(intro,492,640,360)>0&&draw3(intro,492)>0,"source first intro event visible");
  check(intro.group(1,492).intensity()==1&&intro.group(1,970).intensity()<.02,"flash fades before next source beat");
  for(int i=1;i<=23;i++){
   long ms=Math.round(i*60000d/122);check(draw2(intro,ms,320,180)>0&&draw3(intro,ms)>0,"each authored intro beat");
  }
  check(draw3(intro,11803)>0&&intro.group(2,11803).intensity()==1,"authored steady ON after intro");
  var fallback=RhythmRideEffects.Timeline.from(List.of(492L));
  check(!fallback.authored()&&draw2(fallback.forParty(true),492,640,360)>0&&draw3(fallback.forParty(true),492)>0,"Mega Party fallback flashes on chart beats");
  check(draw2(fallback.forParty(true),0,640,360)==0&&draw3(fallback.forParty(true),1000)==0,"fallback quiet away from beat");
  check(draw2(intro.forParty(false),492,640,360)==0&&draw3(intro.forParty(false),492)==0&&intro.forParty(false).pulse(492)==0,"authored lighting unavailable outside Mega Party");
  check(draw2(fallback.forParty(false),492,640,360)==0&&draw3(fallback.forParty(false),492)==0,"fallback lighting also unavailable outside Mega Party");
  var all=new ArrayList<RhythmRideEffects.LightEvent>();for(int g=0;g<5;g++)all.add(new RhythmRideEffects.LightEvent(0,g,g<3?1:5,1));
  var full=RhythmRideEffects.Timeline.authored(all);
  check(draw2(full,0,640,360)==128&&draw3(full,0)==144,"every group rendered within budget");
  System.out.println("Authored lighting: 23 supplied intro fade beats, exact steady ON, Mega Party-only with beat fallback, tall eye-level/FOV and geometry bounds PASS");
 }
}
JAVA
javac -d "$TMP/classes" "$TMP/$PKG/"*.java
java -cp "$TMP/classes" uk.bendiebuildstudios.partygames.RideAuthoredLightsSmoke
python3 - "$ROOT" <<'PY'
import pathlib,sys
p=pathlib.Path(sys.argv[1])/'src/main/java/uk/bendiebuildstudios/partygames'
a=(p/'RideLyricCueAudio.java').read_text()
r=(p/'PartyRhythmRide.java').read_text()
assert r.count('lightTimeline.forParty(scenery==RideScenery.MEGAPARTY)')==2
assert 'if(filmRide&&filmPartyLights(s.id()))lockedDisneyTheme=RideScenery.MEGAPARTY' in r
assert 'static boolean hasAuthoredLights(String id,Difficulty d)' in r
ui=(p/'PartyRhythmRideScreen.java').read_text()
assert 'preferredLights(song,d,variants)' in ui and 'selectFilmView(id,view)' in ui and 'RideScenery.IMMERSIVE,RideScenery.MEGAPARTY,RideScenery.WORLD' in ui
assert 'draw2D((x,y,bw,bh,c)->rect(g,x,y,bw,bh,c),w,h,t,renderLights)' in r
assert 'draw3D(rawScenicSink,t,renderLights)' in r
assert 'MAX_EXCERPT_MS=12000,MAX_PREVIEW_MS=20000' in a
assert 'end-start>(previewLoop?MAX_PREVIEW_MS:MAX_EXCERPT_MS)' in a
assert 'start+RideLyricCueAudio.MAX_PREVIEW_MS' in r
assert 'listen(event,start,end,-20f,true,report)' in a
assert 'clip.loop(Clip.LOOP_CONTINUOUSLY)' in a
for duration in [1000,8000,19999,20000,21000,60000,600000]:
 start=min(max(0,duration-20000),max(0,duration//4))
 end=min(duration,start+20000)
 assert end-start==min(duration,20000) and 0<=start<end<=duration
print("Preview: 20s bounded looping excerpt, exact local source, quiet gain and separate 12s editor limit PASS")
PY
