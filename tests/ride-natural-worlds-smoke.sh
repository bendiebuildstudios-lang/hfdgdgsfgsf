#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
TMP="$(mktemp -d)";trap 'rm -rf "$TMP"' EXIT
P="$TMP/uk/bendiebuildstudios/partygames";mkdir -p "$P"
cp "$ROOT/src/main/java/uk/bendiebuildstudios/partygames/RideNaturalWorlds.java" "$P/"
cat > "$P/RideScenery.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
enum RideScenery { UFO,UNDERWATER,VOLCANO,WORLD; interface Paint{void rect(int x,int y,int w,int h,int color);}
JAVA
# Extract the real pure helper so the standalone stub exercises production ordering.
sed -n '/^    static int scenicVariant(/,/^    }$/p' "$ROOT/src/main/java/uk/bendiebuildstudios/partygames/RideScenery.java" >> "$P/RideScenery.java"
printf '}\n' >> "$P/RideScenery.java"
cat > "$P/RideScenery3D.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
final class RideScenery3D {interface Boxes{void add(float x,float y,float z,float w,float h,float d,int color);default void floor(float x,float y,float z,float w,float h,float d,int color){add(x,y,z,w,h,d,color);}}}
JAVA
cat > "$P/NaturalWorldsTest.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
import java.util.*;
public class NaturalWorldsTest {
 static void ok(boolean b){if(!b)throw new AssertionError();}
 static boolean near(double a,double b){return Math.abs(a-b)<.001;}
 public static void main(String[] args){
  Set<Integer> motifs=new HashSet<>();
  for(int n=-5;n<100;n++)for(int side:new int[]{-1,1}){
   var a=RideNaturalWorlds.station(n,side,1000);var b=RideNaturalWorlds.station(n,side,2000);
   ok(a.index()==n&&a.side()==side&&a.motif()==b.motif());
   ok(near(a.z()-b.z(),RideNaturalWorlds.SPEED*1000));motifs.add(a.motif());
  }
  ok(motifs.size()==6&&!RideNaturalWorlds.supports(RideScenery.WORLD));
  for(long t=0;t<180000;t+=5){
   float x=RideNaturalWorlds.saucerX(t),x2=RideNaturalWorlds.saucerX(t+5);
   ok(Math.abs(x)<=6.301&&Math.abs(x2-x)<.013);
  }
  int frames=0,max=0,props=0;Set<Long> worlds=new HashSet<>();
  long duration=180000;
  for(var theme:new RideScenery[]{RideScenery.UFO,RideScenery.UNDERWATER,RideScenery.VOLCANO}){
   Set<Long> movingHashes=new HashSet<>();
   for(long t=-3000;t<=duration;t+=137)for(boolean extreme:new boolean[]{false,true}){
    int[] count={0},nearProps={0};long[] hash={1};boolean[] colored={false};
    RideNaturalWorlds.draw3D(theme,(x,y,z,w,h,d,c)->{
      ok(Float.isFinite(x)&&Float.isFinite(y)&&Float.isFinite(z)&&Float.isFinite(w)&&w>0&&h>0&&d>0);
      ok(y>=RideNaturalWorlds.GROUND-.141);
      if(theme==RideScenery.VOLCANO&&w>=28f&&y+h<=RideNaturalWorlds.GROUND+.001f&&d>30f)ok(z<=-19f&&z+d>=51);
      if(theme==RideScenery.UNDERWATER){ok(x>=-7.281f&&x+w<=7.281f);if(w>=14.3f&&d<.10f&&z>=50)ok(w<=14.41f);if(w<4&&d<4&&z<46&&y+h>-.85f&&y<1.15f)ok(x>=1.75f||x+w<=-1.75f);if(w>14.3f&&y+h<=RideNaturalWorlds.GROUND+.001f)ok(z<=-19f&&z+d>=51); }
      if(w>=(theme==RideScenery.UNDERWATER?14.3f:28)&&d<.10f&&z>=50&&((c>>16)&255)>25&&((c>>8)&255)>25&&(c&255)>25)colored[0]=true;
      // Small visible objects are not all close verge props: elevated saucers,
      // far reefs/rocks, and lava river banks intentionally sit farther out.
      // Validate real note corridor clearance for ALL small geometry at note
      // height, and count only genuine roadside objects inside the verge.
      if(z<28&&w<4.0f&&d<4.0f){
       float min=x>=0?x:-(x+w),maxX=x>=0?x+w:-x;
       if(y+h>-.85f&&y<1.15f&&min<1.75f-.001)throw new AssertionError("Object intersects note corridor "+theme+" "+x+" width="+w+" z="+z+" y="+y);
       if(y<3.0f&&min>=2.35f&&maxX<=3.85f&&w<1.5f&&d<3.0f)nearProps[0]++;
      }
      count[0]++;hash[0]=hash[0]*31+Float.floatToIntBits(x);hash[0]=hash[0]*31+Float.floatToIntBits(z);hash[0]=hash[0]*31+c;
    },t,duration,extreme,0);
    ok(count[0]>80&&count[0]<=650&&nearProps[0]>12&&colored[0]);
    max=Math.max(max,count[0]);props+=nearProps[0];frames++;
    if(t>1000&&t<6000)movingHashes.add(hash[0]);
    if(t==-3000&&!extreme)worlds.add(hash[0]);
   }
   ok(movingHashes.size()>10);
  }
  ok(worlds.size()==3);
  for(int z=48;z>0;z--)ok(RideNaturalWorlds.foregroundGroundY(105,234,z)<RideNaturalWorlds.foregroundGroundY(105,234,z-1));
  ok(near(RideNaturalWorlds.foregroundGroundY(105,234,0),234));
  int max2=0;Set<Integer> colors=new HashSet<>();Set<Long> motion2D=new HashSet<>();
  for(long t=-3000;t<=duration;t+=137)for(int[] size:new int[][]{{320,180},{500,300},{1920,1080}}){
   int w=size[0],h=size[1],cx=w/2,hy=h*35/100,nearY=h*78/100;double maxW=Math.min(w*.45,h*.69);
   int[] n={0};long[] hash={1};
   RideNaturalWorlds.drawVolcanoForeground2D((x,y,bw,bh,c)->{
    ok(x>=0&&y>=0&&bw>0&&bh>0&&x+bw<=w&&y+bh<=h&&(c>>>24)>0);
    int end=y+bh-1;double road=RideNaturalWorlds.foregroundRoadEdge(maxW,Math.max(0,(end-hy)/(double)Math.max(1,nearY-hy)));
    if(Math.min(Math.abs(x-cx),Math.abs(x+bw-cx))<road-3)throw new AssertionError("2D scenic prop overlaps road at "+x+","+y);
    ok(x+bw<=cx||x>=cx);colors.add(c&0xffffff);n[0]++;hash[0]=hash[0]*31+x;hash[0]=hash[0]*31+y;hash[0]=hash[0]*31+c;
   },w,h,t);
   ok(n[0]>20&&n[0]<1000);max2=Math.max(max2,n[0]);if(t>=0&&t<6000&&w==500)motion2D.add(hash[0]);
  }
  ok(colors.size()>12&&motion2D.size()>10);
  System.out.println("Natural worlds: "+frames+" rendered world frames; max "+max+" boxes; "+props+" lane-safe near props; Volcano 2D peak "+max2+" clipped rectangles, "+colors.size()+" colors.");
 }
}
JAVA
javac -d "$TMP/out" $(find "$TMP" -name '*.java')
java -cp "$TMP/out" uk.bendiebuildstudios.partygames.NaturalWorldsTest
