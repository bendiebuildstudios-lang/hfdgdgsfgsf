#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
TMP="$(mktemp -d)";trap 'rm -rf "$TMP"' EXIT
P="$TMP/uk/bendiebuildstudios/partygames"
mkdir -p "$P"
cp "$ROOT/src/main/java/uk/bendiebuildstudios/partygames/"{RideHitPresentation,RideAimPunch,RideNoteVisual,RhythmEngine}.java "$P/"
cat > "$P/HitPresentationTest.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
import java.util.*;
public class HitPresentationTest {
 static void check(boolean b){if(!b)throw new AssertionError();}
 static boolean close(double a,double b){return Math.abs(a-b)<.000001;}
 static boolean point(RideAimPunch.Point a,RideAimPunch.Point b){return close(a.x(),b.x())&&close(a.y(),b.y())&&close(a.z(),b.z());}
 static final int RED=0xffff355b,BLUE=0xff31b8ff,WOOD=0xffd2a56d;
 public static void main(String[] args){
  var chart=new RhythmEngine.Chart("hit_style","Style test",100,6000,RhythmEngine.Difficulty.EASY,
      List.of(new RhythmEngine.Note(1000,0),new RhythmEngine.Note(1000,1),new RhythmEngine.Note(1300,0),new RhythmEngine.Note(1700,1)));
  for(boolean drum:new boolean[]{false,true})for(boolean custom0:new boolean[]{false,true})for(boolean custom1:new boolean[]{false,true}){
   var actual=new RhythmEngine(chart,390,180,265);var base=new RhythmEngine(chart,390,180,265);
   var positions=new RideAimPunch.Point[]{new RideAimPunch.Point(.96,-.33,2.65),new RideAimPunch.Point(-1,.36,3.15)};
   check(actual.press(0,1001)==base.press(0,1001));check(actual.lastHitNote().ms()==1000);
   check(actual.press(1,1011)==base.press(1,1011));check(actual.lastHitNote().lane()==1);
   for(int age=0;age<=400;age+=5){
    var left=new RideHitPresentation.Strike(positions[0],1,age);var right=new RideHitPresentation.Strike(positions[1],.88,age+20);
    if(age<=45){check(point(RideHitPresentation.saberTip(0,left),positions[0]));check(point(RideHitPresentation.saberTip(1,right),positions[1]));check(close(RideHitPresentation.drumTip(0,left).y(),-.705));}
    if(age>=330){check(point(RideHitPresentation.saberTip(0,left),RideHitPresentation.saberTip(0,null)));check(point(RideHitPresentation.drumTip(0,left),RideHitPresentation.drumTip(0,null)));}
    int[] counts={0,0},wood={0,0};boolean[] contact={false,false},laneColor={false,false};
    RideHitPresentation.draw3D((x,y,z,w,h,d,c)->{
      check(Float.isFinite(x)&&Float.isFinite(y)&&Float.isFinite(z)&&w>0&&h>0&&d>0);counts[0]++;
      if(c==WOOD)wood[0]++;
      for(int i=0;i<2;i++){var p=positions[i];if(p.x()>=x&&p.x()<=x+w&&p.y()>=y&&p.y()<=y+h&&p.z()>=z&&p.z()<=z+d)contact[i]=true;}
      if(c==RED)laneColor[0]=true;if(c==BLUE)laneColor[1]=true;
    },drum,left,right,RED,BLUE,custom0,custom1);
    RideHitPresentation.draw2D((x,y,w,h,c)->{check(w>0&&h>0);counts[1]++;if(c==WOOD)wood[1]++;},drum,500,300,250,105,234,190,left,right,RED,BLUE,custom0,custom1);
    check(counts[0]<=300&&counts[1]<=600);
    if(!drum&&age<=45)check(contact[0]&&contact[1]&&laneColor[0]&&laneColor[1]);
    if(drum&&custom0&&custom1)check(wood[0]==0&&wood[1]==0);
    if(drum&&(!custom0||!custom1))check(wood[0]>0&&wood[1]>0);
   }
   check(actual.press(0,1300)==base.press(0,1300));check(actual.press(1,1790)==base.press(1,1790));
   actual.tick(7000);base.tick(7000);check(actual.score()==base.score()&&actual.hits()==base.hits()&&actual.accuracy()==base.accuracy());
  }
  // Distinct new styles, accepted contacts and no hidden held-model leakage.
  var left=new RideHitPresentation.Strike(new RideAimPunch.Point(.96,-.33,2.65),1,0);
  var right=new RideHitPresentation.Strike(new RideAimPunch.Point(-1,.36,3.15),.88,0);
  check(point(RideHitPresentation.punchTip(0,left),left.contact())&&point(RideHitPresentation.punchTip(1,right),right.contact()));
  check(point(RideHitPresentation.chopTip(0,left),left.contact())&&point(RideHitPresentation.chopTip(1,right),right.contact()));
  var recovery=new RideHitPresentation.Strike(left.contact(),1,180);
  check(!point(RideHitPresentation.punchTip(0,recovery),RideHitPresentation.chopTip(0,recovery)));
  var signatures=new java.util.HashSet<Long>();
  for(var style:RideHitPresentation.Style.values()){
   int[] count={0,0},wood={0,0};long[] sig={1};boolean[] contact={false,false};
   RideHitPresentation.draw3D((x,y,z,w,h,d,c)->{
    check(Float.isFinite(x)&&Float.isFinite(y)&&Float.isFinite(z)&&w>0&&h>0&&d>0);count[0]++;if(c==WOOD)wood[0]++;
    sig[0]=sig[0]*31+Float.floatToIntBits(x);sig[0]=sig[0]*31+Float.floatToIntBits(y);sig[0]=sig[0]*31+c;
    for(int i=0;i<2;i++){var q=i==0?left.contact():right.contact();if(q.x()>=x&&q.x()<=x+w&&q.y()>=y&&q.y()<=y+h&&q.z()>=z&&q.z()<=z+d)contact[i]=true;}
   },style,left,right,RED,BLUE,false,false);
   RideHitPresentation.draw2D((x,y,w,h,c)->{check(w>0&&h>0);count[1]++;if(c==WOOD)wood[1]++;},style,500,300,250,105,234,190,left,right,RED,BLUE,false,false);
   check(count[0]<=300&&count[1]<=600);signatures.add(sig[0]);
   if(style==RideHitPresentation.Style.CLASSIC)check(count[0]==0&&count[1]==0);
   else check(count[0]>0&&count[1]>0);
   if(style==RideHitPresentation.Style.SABER_STRIKE||style==RideHitPresentation.Style.SABER_STRIKE_EXTREME||style==RideHitPresentation.Style.PUNCH_GLOVES||style==RideHitPresentation.Style.BEAT_SABER)check(contact[0]&&contact[1]);
   if(style==RideHitPresentation.Style.DRUM_PAD)check(wood[0]>0&&wood[1]>0);
   else check(wood[0]==0&&wood[1]==0);
  }
  check(signatures.size()==RideHitPresentation.Style.values().length);
  int[] idle={0};
  RideHitPresentation.draw3D((x,y,z,w,h,d,c)->idle[0]++,RideHitPresentation.Style.SABER_STRIKE,null,null,RED,BLUE,false,false);
  RideHitPresentation.draw2D((x,y,w,h,c)->idle[0]++,RideHitPresentation.Style.SABER_STRIKE,500,300,250,105,234,190,null,null,RED,BLUE,false,false);
  check(idle[0]==0);
  System.out.println("All seven hit styles preserve scoring; distinct contact/recovery, impact-only Saber, gloves, chop, original drums and bare Drum Hands geometry budgets pass.");
 }
}
JAVA
javac -d "$TMP/out" $(find "$TMP" -name '*.java')
java -cp "$TMP/out" uk.bendiebuildstudios.partygames.HitPresentationTest
