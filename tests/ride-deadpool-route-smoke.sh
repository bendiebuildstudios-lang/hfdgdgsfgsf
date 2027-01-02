#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
TMP="$(mktemp -d)";trap 'rm -rf "$TMP"' EXIT
P="$TMP/uk/bendiebuildstudios/partygames";mkdir -p "$P"
cp "$ROOT/src/main/java/uk/bendiebuildstudios/partygames/RideDeadpoolRoute.java" "$P/"
cat > "$P/RideScenery.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
final class RideScenery {interface Paint{void rect(int x,int y,int w,int h,int color);}}
JAVA
cat > "$P/RideScenery3D.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
final class RideScenery3D {interface Boxes{void add(float x,float y,float z,float w,float h,float d,int color);default void floor(float x,float y,float z,float w,float h,float d,int color){add(x,y,z,w,h,d,color);}}}
JAVA
cat > "$P/DeadpoolRouteTest.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
import java.util.*;
public class DeadpoolRouteTest {
 static void ok(boolean b){if(!b)throw new AssertionError();}
 static boolean near(double a,double b){return Math.abs(a-b)<.001;}
 public static void main(String[] args){
  ok(RideDeadpoolRoute.compactStandSafe());
  long duration=180000;Set<Integer> chapterIds=new HashSet<>();Set<Long> frameHashes=new HashSet<>();
  int actors=0,frames=0,max3=0,max2=0;
  for(int n=-5;n<140;n++)for(int side:new int[]{-1,1}){
   var a=RideDeadpoolRoute.station(n,side,1000,duration);var b=RideDeadpoolRoute.station(n,side,2000,duration);
   ok(a.index()==n&&a.side()==side&&a.chapter()==b.chapter()&&a.slot()==b.slot());
   ok(near(a.z()-b.z(),RideDeadpoolRoute.SPEED*1000));
   ok(RideDeadpoolRoute.characterAt(a)==RideDeadpoolRoute.characterAt(b));
   if(RideDeadpoolRoute.characterAt(a))actors++;
   chapterIds.add(a.chapter());
  }
  ok(chapterIds.size()==6&&actors>=20);
  for(int start=-5;start<130;start++){int visible=0;
   for(int n=start;n<=start+6;n++)for(int side:new int[]{-1,1})if(RideDeadpoolRoute.characterAt2D(RideDeadpoolRoute.station(n,side,1000,duration)))visible++;
   ok(visible<=1);
  }
  for(int z=60;z>0;z--)ok(RideDeadpoolRoute.groundY(105,234,z)<RideDeadpoolRoute.groundY(105,234,z-1));
  ok(near(RideDeadpoolRoute.groundY(105,234,0),234));
  for(long t=-3000;t<=duration;t+=137){
   for(boolean extreme:new boolean[]{false,true}){
    int[] n={0};RideDeadpoolRoute.draw3D((x,y,z,w,h,d,c)->{
      ok(Float.isFinite(x)&&Float.isFinite(y)&&Float.isFinite(z)&&w>0&&h>0&&d>0);
      ok(y>=RideDeadpoolRoute.GROUND-.141);
      n[0]++;
    },t,duration,extreme,0);
    if(n[0]>650)throw new AssertionError("3D budget "+n[0]+" at "+t);
    ok(n[0]>100);max3=Math.max(max3,n[0]);frames++;
   }
   for(int[] size:new int[][]{{320,180},{500,300},{1920,1080}}){
    int[] n={0};boolean[] ground={false};int sw=size[0],sh=size[1];
    RideDeadpoolRoute.draw2D((x,y,w,h,c)->{ok(x>=0&&y>=0&&w>0&&h>0&&x+w<=sw&&y+h<=sh);
       if(x==0&&y==sh*35/100&&w==sw&&h==sh-y)ground[0]=true;n[0]++;
    },sw,sh,t,duration,0);
    ok(ground[0]&&n[0]>20&&n[0]<2000);max2=Math.max(max2,n[0]);
   }
  }
  for(int c=0;c<6;c++){long[] hash={1};RideDeadpoolRoute.draw2D((x,y,w,h,col)->{
    hash[0]=hash[0]*31+x;hash[0]=hash[0]*31+y;hash[0]=hash[0]*31+w;hash[0]=hash[0]*31+h;hash[0]=hash[0]*31+col;
  },500,300,c*duration/6+10000,duration,0);frameHashes.add(hash[0]);}
  ok(frameHashes.size()==6);
  System.out.println("Deadpool route: "+frames+" world frames, peak "+max3+" boxes, "+max2+" clipped rects; 6 unique chapters and stable recurring actors.");
 }
}
JAVA
javac -d "$TMP/out" $(find "$TMP" -name '*.java')
java -cp "$TMP/out" uk.bendiebuildstudios.partygames.DeadpoolRouteTest
