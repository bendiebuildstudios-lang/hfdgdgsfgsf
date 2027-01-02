#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
TMP="$(mktemp -d)";trap 'rm -rf "$TMP"' EXIT
P="$TMP/uk/bendiebuildstudios/partygames";mkdir -p "$P"
cp "$ROOT/src/main/java/uk/bendiebuildstudios/partygames/RideCreativeTargets.java" "$P/"
cat > "$P/RideScenery.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
final class RideScenery{interface Paint{void rect(int x,int y,int w,int h,int c);}}
JAVA
cat > "$P/RideScenery3D.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
final class RideScenery3D{interface Boxes{void add(float x,float y,float z,float w,float h,float d,int c);}}
JAVA
cat > "$P/CreativeTargetsTest.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
import java.util.*;
final class CreativeTargetsTest{
 static void ok(boolean b){if(!b)throw new AssertionError();}
 static int distance(int a,int b){int r=(a>>>16&255)-(b>>>16&255),g=(a>>>8&255)-(b>>>8&255),c=(a&255)-(b&255);return r*r+g*g+c*c;}
 public static void main(String[] args){
  int red=0xffff355b,blue=0xff31b8ff;
  ok(RideCreativeTargets.color("ride_block_classic",0,true,red,blue)==RideCreativeTargets.DEFAULT_PAIR);
  ok(RideCreativeTargets.color("legacy",0,true,RideCreativeTargets.DEFAULT_PAIR,blue)!=RideCreativeTargets.DEFAULT_PAIR);
  ok(!RideCreativeTargets.supports(null)&&!RideCreativeTargets.supports("ride_block_bubbles"));
  Set<Long> silhouettes2D=new HashSet<>(),silhouettes3D=new HashSet<>();int max2=0,max3=0;
  for(String style:new String[]{"ride_block_crystal","ride_block_citrus","ride_block_star","ride_block_sweets"}){
   var p=RideCreativeTargets.palette(style);ok(p!=null&&RideCreativeTargets.supports(style));
   for(int lane=0;lane<2;lane++){int c=RideCreativeTargets.color(style,lane,false,red,blue);ok(c==(lane==0?p.left():p.right()));}
   int pair=RideCreativeTargets.color(style,0,true,red,blue);ok(pair==RideCreativeTargets.color(style,1,true,red,blue)&&pair==p.pair());
   ok(distance(p.left(),p.right())>90*90&&distance(pair,p.left())>85*85&&distance(pair,p.right())>85*85);
   for(int size:new int[]{3,7,14,32,50,80}){
    long[] hash={1};int[] count={0};int left=100-size/2,top=90-size/2;
    RideCreativeTargets.draw2D((x,y,w,h,c)->{ok(x>=left&&y>=top&&w>0&&h>0&&x+w<=left+size&&y+h<=top+size);count[0]++;hash[0]=hash[0]*31+Objects.hash(x,y,w,h);},style,100,90,size,pair);
    ok(count[0]>0&&count[0]<=28);max2=Math.max(max2,count[0]);if(size==50)silhouettes2D.add(hash[0]);
   }
   for(float dim:new float[]{.42f,.60f,1.0f}){
    int[] count={0};long[] hash={1};float x0=.96f-dim/2,y0=-.33f-dim/2,z0=2.65f;
    RideCreativeTargets.draw3D((x,y,z,w,h,d,c)->{ok(x>=x0-.0001f&&y>=y0-.0001f&&w>0&&h>0&&d>0&&x+w<=x0+dim+.0001f&&y+h<=y0+dim+.0001f&&z==z0&&z+d<=z0+dim+.0001f);count[0]++;hash[0]=hash[0]*31+Objects.hash(x,y,w,h,d);},style,x0,y0,z0,dim,dim,dim,pair);
    ok(count[0]>0&&count[0]<=28);max3=Math.max(max3,count[0]);if(dim==.42f)silhouettes3D.add(hash[0]);
   }
  }
  ok(silhouettes2D.size()==4&&silhouettes3D.size()==4);
  System.out.println("Creative targets: four distinct 2D/3D silhouettes, contrast pairs, original hit front and bounds PASS; peak "+max2+" rects / "+max3+" boxes.");
 }
}
JAVA
javac -d "$TMP/out" $(find "$TMP" -name '*.java')
java -cp "$TMP/out" uk.bendiebuildstudios.partygames.CreativeTargetsTest
