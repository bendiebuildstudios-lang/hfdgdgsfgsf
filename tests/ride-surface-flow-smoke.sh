#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
TMP="$(mktemp -d)";trap 'rm -rf "$TMP"' EXIT
P="$TMP/uk/bendiebuildstudios/partygames";mkdir -p "$P"
cp "$ROOT/src/main/java/uk/bendiebuildstudios/partygames/"{RideSurfaceFlow,RideTrackGeometry}.java "$P/"
cat > "$P/RideScenery.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
enum RideScenery {WORLD,IMMERSIVE,UFO,MEGAPARTY,UNDERWATER,VOLCANO,CANDYLAND,JUNGLE,WINTER,SUNSET,RETRO,HAUNTED,DEADPOOL,FRUITNINJA,ROOMS,HILLS,CORNERS,MINESHAFT,NETHER,DISNEY_STITCH,DISNEY_BIGHERO,DISNEY_CARS,DISNEY_PIRATES,DISNEY_AVENGERS,DISNEY_UP,DISNEY_TOYSTORY,DISNEY_TANGLED;interface Paint{void rect(int x,int y,int w,int h,int c);}}
JAVA
cat > "$P/RideScenery3D.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
final class RideScenery3D {interface Boxes{void add(float x,float y,float z,float w,float h,float d,int c);default void floor(float x,float y,float z,float w,float h,float d,int c){add(x,y,z,w,h,d,c);}}}
JAVA
cat > "$P/SurfaceFlowTest.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
import java.util.*;
public class SurfaceFlowTest{
 record B(float x,float y,float z,float w,float h,float d,int c){}
 static void ok(boolean b){if(!b)throw new AssertionError();}
 static List<B> world(RideScenery t,double d){
  var boxes=new ArrayList<B>();var sink=RideSurfaceFlow.decorate3D(t,(x,y,z,w,h,dep,c)->boxes.add(new B(x,y,z,w,h,dep,c)),d);
  sink.floor(-10,-1.84f,-6,20,.14f,52,0xff587c51);
  sink.add(-6,-1.7f,-6,.15f,13.5f,52,0xff765965);
  sink.add(6,-1.7f,-6,.15f,13.5f,52,0xff765965);
  sink.add(-10,-1.7f,40,20,8,.1f,0xff789abc);
  return boxes;
 }
 public static void main(String[]args){
  int max=0,frames=0;
  for(var t:RideScenery.values())for(long ms=0;ms<8200;ms+=37){
   double d=RideTrackGeometry.distance(ms);var boxes=world(t,d);
   ok(boxes.size()>=4&&boxes.size()<=4+RideSurfaceFlow.MAX_FLOOR+RideSurfaceFlow.MAX_WALL);
   if(RideSurfaceFlow.excluded(t))ok(boxes.size()==4);else ok(boxes.size()>4);
   for(var b:boxes){ok(Float.isFinite(b.x+b.y+b.z+b.w+b.h+b.d)&&b.w>0&&b.h>0&&b.d>0);if(b.h==.003f){ok(b.y>-1.7f&&b.y<-1.69f&&b.z>=-6.001f&&b.z+b.d<=46.001f);}if(b.w==.003f){ok(b.x< -5.8f||b.x>5.9f);}}
   max=Math.max(max,boxes.size());frames++;
  }
  var a=world(RideScenery.SUNSET,2);var b=world(RideScenery.SUNSET,2.25);
  ok(!a.equals(b));for(var q:a)if(q.h==.003f&&q.z>0&&q.z<40)ok(b.stream().anyMatch(v->v.h==.003f&&Math.abs(v.z-(q.z-.25f))<.0001&&q.c==v.c));
  ok(RideSurfaceFlow.fluid(RideScenery.VOLCANO,0xfffe7629));ok(RideSurfaceFlow.fluid(RideScenery.DISNEY_STITCH,0xff43b7c9));ok(!RideSurfaceFlow.fluid(RideScenery.VOLCANO,0xff3c1b1d));ok(!RideSurfaceFlow.fluid(RideScenery.DISNEY_STITCH,0xffebd3a3));
  for(var t:new RideScenery[]{RideScenery.VOLCANO,RideScenery.DISNEY_STITCH}){
   int[] count={0};var sink=RideSurfaceFlow.decorate3D(t,(x,y,z,w,h,d,c)->count[0]++,5);
   sink.floor(-10,-1.84f,-3,20,.14f,50,t==RideScenery.VOLCANO?0xfffe7629:0xff43b7c9);ok(count[0]==1);
  }
  int peak2D=0;for(var t:RideScenery.values())for(int[] size:new int[][]{{160,90},{320,180},{1920,1080}})for(int ms=0;ms<1300;ms+=29){
   int w=size[0],h=size[1],hy=h*35/100,cx=w/2;int[] n={0};
   var sink=RideSurfaceFlow.decorate2D(t,(x,y,bw,bh,c)->{ok(x>=0&&y>=0&&bw>0&&bh>0&&x+bw<=w&&y+bh<=h);if(n[0]>0)ok(x+bw<=cx||x>=cx);n[0]++;},w,h,RideTrackGeometry.distance(ms));
   sink.rect(0,hy,w,h-hy,0xff52664d);if(RideSurfaceFlow.excluded(t))ok(n[0]==1);else ok(n[0]>1);ok(n[0]<90);peak2D=Math.max(peak2D,n[0]);
  }
  System.out.println("Surface flow: "+frames+" world frames, peak "+max+" bounded boxes, peak "+peak2D+" 2D rects; phase, exclusions, fluid and lane clearance pass.");
 }
}
JAVA
javac -d "$TMP/out" $(find "$TMP" -name '*.java')
java -cp "$TMP/out" uk.bendiebuildstudios.partygames.SurfaceFlowTest
