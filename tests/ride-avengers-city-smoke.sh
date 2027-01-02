#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
TMP="$(mktemp -d)";trap 'rm -rf "$TMP"' EXIT
P="$TMP/uk/bendiebuildstudios/partygames";mkdir -p "$P"
cp "$ROOT/src/main/java/uk/bendiebuildstudios/partygames/RideAvengersCity.java" "$P/"
cat > "$P/RideScenery.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
final class RideScenery {interface Paint{void rect(int x,int y,int w,int h,int color);}}
JAVA
cat > "$P/RideScenery3D.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
final class RideScenery3D {interface Boxes{void add(float x,float y,float z,float w,float h,float d,int color);default void floor(float x,float y,float z,float w,float h,float d,int color){add(x,y,z,w,h,d,color);}}}
JAVA
cat > "$P/AvengersCityTest.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
import java.util.*;
public class AvengersCityTest {
 static void ok(boolean b){if(!b)throw new AssertionError();}
 static boolean near(double a,double b){return Math.abs(a-b)<.001;}
 public static void main(String[] args){
  long duration=180000;Set<Integer> variety=new HashSet<>();
  for(int n=-5;n<30;n++)for(int side:new int[]{-1,1})for(boolean far:new boolean[]{false,true}){
   var a=RideAvengersCity.building(n,side,500,far);var b=RideAvengersCity.building(n,side,1500,far);
   ok(a.side()==side&&a.index()==n&&a.x()==b.x()&&a.w()==b.w()&&a.d()==b.d()&&a.height()==b.height()&&a.variant()==b.variant());
   ok(near(a.z()-b.z(),RideAvengersCity.SPEED*1000));
   ok(side<0?a.x()+a.w()<=-3.64f:a.x()>=3.64f);variety.add(a.variant());
  }
  ok(variety.size()==6);
  for(int z=60;z>0;z--)ok(RideAvengersCity.baseY(105,234,z)<RideAvengersCity.baseY(105,234,z-1));
  ok(near(RideAvengersCity.baseY(105,234,0),234));
  ok(near(RideAvengersCity.roadEdge(200,.4),200*(.055+1.02*.4)));
  int frames=0,max3=0,max2=0,flyFrames=0;
  for(long t=-3000;t<=duration;t+=137){
   for(boolean extreme:new boolean[]{false,true}){
    int[] count={0},found={0,0};
    RideAvengersCity.draw3D((x,y,z,w,h,d,c)->{
     ok(Float.isFinite(x)&&Float.isFinite(y)&&Float.isFinite(z)&&w>0&&h>0&&d>0);
     ok(y>=RideAvengersCity.GROUND-.141);
     if(near(y,RideAvengersCity.GROUND)&&w>=2.5f&&d>=4.7f&&h>=3.5f){
      if(x>=3.64f)found[0]++;else if(x+w<=-3.64f)found[1]++;
     }
     count[0]++;
    },t,duration,extreme,0);
    ok(found[0]>=7&&found[1]>=7&&count[0]<=650);max3=Math.max(max3,count[0]);frames++;
   }
   for(int[] size:new int[][]{{320,180},{500,300},{1920,1080}}){
    int[] count={0};int sw=size[0],sh=size[1];
    RideAvengersCity.draw2D((x,y,w,h,c)->{ok(x>=0&&y>=0&&w>0&&h>0&&x+w<=sw&&y+h<=sh);count[0]++;},sw,sh,t,duration,0);
    ok(count[0]>20&&count[0]<2000);max2=Math.max(max2,count[0]);
   }
   var f=RideAvengersCity.flight(t,duration);
   if(f!=null){ok(Math.abs(f.x())>=2.71&&Math.abs(f.x())<=3.01&&f.y()>=.6&&f.z()<=49&&f.z()>=-8);flyFrames++;
    var next=RideAvengersCity.flight(t+1,duration);
    if(next!=null)ok(next.side()==f.side()&&Math.abs(next.z()-f.z())<.012f&&Math.abs(next.x()-f.x())<.002f&&Math.abs(next.y()-f.y())<.002f);
   }
  }
  ok(flyFrames>0&&RideAvengersCity.flight(3999,duration)==null&&RideAvengersCity.flight(duration+1,duration)==null);
  System.out.println("Avengers city: "+frames+" world frames; max boxes "+max3+", max clipped rects "+max2+", flight frames "+flyFrames+".");
 }
}
JAVA
javac -d "$TMP/out" $(find "$TMP" -name '*.java')
java -cp "$TMP/out" uk.bendiebuildstudios.partygames.AvengersCityTest
