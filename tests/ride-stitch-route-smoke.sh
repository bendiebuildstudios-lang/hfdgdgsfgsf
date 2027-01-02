#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
TMP="$(mktemp -d)";trap 'rm -rf "$TMP"' EXIT
P="$TMP/uk/bendiebuildstudios/partygames";mkdir -p "$P"
cp "$ROOT/src/main/java/uk/bendiebuildstudios/partygames/RideStitchRoute.java" "$P/"
cat > "$P/RideScenery.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
final class RideScenery {interface Paint{void rect(int x,int y,int w,int h,int color);}}
JAVA
cat > "$P/RideScenery3D.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
final class RideScenery3D {interface Boxes{void add(float x,float y,float z,float w,float h,float d,int color);default void floor(float x,float y,float z,float w,float h,float d,int color){add(x,y,z,w,h,d,color);}}}
JAVA
cat > "$P/StitchRouteTest.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
import java.util.*;
public class StitchRouteTest {
 static void ok(boolean b){if(!b)throw new AssertionError();}
 static boolean near(double a,double b){return Math.abs(a-b)<.001;}
 public static void main(String[] args){
  long duration=180000;Set<Integer> chapters=new HashSet<>();Set<Long> hashes=new HashSet<>();
  for(int n=-5;n<150;n++)for(int side:new int[]{-1,1}){
   var a=RideStitchRoute.station(n,side,1000,duration);var b=RideStitchRoute.station(n,side,2000,duration);
   ok(a.index()==n&&a.side()==side&&a.chapter()==b.chapter()&&a.slot()==b.slot());
   ok(near(a.depth()-b.depth(),RideStitchRoute.SPEED*1000));chapters.add(a.chapter());
  }
  ok(chapters.size()==6);
  for(int c=0;c<6;c++)for(int side:new int[]{-1,1}){Set<String> kinds=new HashSet<>();int same=0;long first=(long)Math.ceil(c*duration/6.0*RideStitchRoute.SPEED/RideStitchRoute.SPACE);for(long n=first;n<first+12;n++){String k=RideStitchRoute.stationKind(n,side,duration);kinds.add(k);if(k.equals(RideStitchRoute.stationKind(n,-side,duration)))same++;}ok(kinds.size()>=3&&same<=4);}
  for(int z=60;z>0;z--)ok(RideStitchRoute.groundY(105,234,z)<RideStitchRoute.groundY(105,234,z-1));
  ok(near(RideStitchRoute.groundY(105,234,0),234));
  int frames=0,max3=0,max2=0,waterFrames=0,mascotFrames=0;
  for(long t=-3000;t<=duration;t+=137){
   for(boolean extreme:new boolean[]{false,true}){
    int[] count={0},water={0},blue={0};
    RideStitchRoute.draw3D((x,y,z,w,h,d,c)->{
      ok(Float.isFinite(x)&&Float.isFinite(y)&&Float.isFinite(z)&&w>0&&h>0&&d>0);
      ok(y>=RideStitchRoute.GROUND-.141);
      if(c==0xff43b7c9)water[0]++;if(c==0xff5495d7)blue[0]++;
      count[0]++;
    },t,duration,extreme,0);
    if(count[0]>650)throw new AssertionError("3D budget "+count[0]+" at "+t);
    ok(count[0]>90);max3=Math.max(max3,count[0]);frames++;
    if(water[0]>0)waterFrames++;if(blue[0]>0)mascotFrames++;
   }
   for(int[] size:new int[][]{{320,180},{500,300},{1920,1080}}){
    int[] count={0};boolean[] ground={false};int sw=size[0],sh=size[1];
    RideStitchRoute.draw2D((x,y,w,h,c)->{ok(x>=0&&y>=0&&w>0&&h>0&&x+w<=sw&&y+h<=sh);
       if(x==0&&y==sh*35/100&&w==sw&&h==sh-y)ground[0]=true;count[0]++;
    },sw,sh,t,duration,0);
    ok(ground[0]&&count[0]>20&&count[0]<2000);max2=Math.max(max2,count[0]);
   }
  }
  for(int c=0;c<6;c++){long[] hash={1};RideStitchRoute.draw2D((x,y,w,h,col)->{
    hash[0]=hash[0]*31+x;hash[0]=hash[0]*31+y;hash[0]=hash[0]*31+w;hash[0]=hash[0]*31+h;hash[0]=hash[0]*31+col;
  },500,300,c*duration/6+10000,duration,0);hashes.add(hash[0]);}
  ok(hashes.size()==6&&waterFrames>0&&mascotFrames>0);
  int mascotVisible=0;for(long t=-3000;t<duration;t+=137){int seen=RideStitchRoute.mascotCount(t,duration);ok(seen<=1);if(seen==1)mascotVisible++;}ok(mascotVisible>0);
  System.out.println("Stitch route: "+frames+" world frames, peak "+max3+" boxes, "+max2+" clipped rects; "+waterFrames+" coast and "+mascotFrames+" mascot-color frames.");
 }
}
JAVA
javac -d "$TMP/out" $(find "$TMP" -name '*.java')
java -cp "$TMP/out" uk.bendiebuildstudios.partygames.StitchRouteTest
