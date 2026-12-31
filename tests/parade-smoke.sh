#!/usr/bin/env bash
set -euo pipefail
D=$(mktemp -d);trap 'rm -rf "$D"' EXIT
P="$D/uk/bendiebuildstudios/partygames";mkdir -p "$P"
cp src/main/java/uk/bendiebuildstudios/partygames/ParadeTimeline.java "$P/"
cat > "$P/ParadeSmoke.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
import java.util.*;
class ParadeSmoke{
 static void check(boolean yes,String why){if(!yes)throw new AssertionError(why);}
 static void close(double a,double b){check(Math.abs(a-b)<.0001,"expected "+a+" == "+b);}
 static ParadeTimeline.Point point(double x,double y,double z){return new ParadeTimeline.Point(x,y,z);}
 public static void main(String[] args){
   var path=new ParadeTimeline.Path(List.of(point(0,64,0),point(0,64,10),point(20,64,10)));
   close(path.length(),30);var front=path.sample(5);close(front.x(),0);close(front.z(),5);close(front.yaw(),0);
   var side=front.local(2,1,3);close(side.x(),2);close(side.y(),65);close(side.z(),8);
   var corner=path.sample(15);close(corner.x(),5);close(corner.z(),10);close(corner.yaw(),-90);
   var rotated=corner.local(2,1,3);close(rotated.x(),8);close(rotated.z(),8);
   check(path.sample(-.01)==null&&path.sample(30.1)==null,"strict segment bounds");
   check(path.sampleIncludingTail(35)!=null&&path.sampleIncludingTail(37.1)==null,"tail clears exit marker");
   close(path.sampleIncludingTail(35).x(),25);
   check(path.atTime(-1,0)==null&&path.atTime(0,2)==null,"cast does not appear before its entrance");
   check(path.atTime(10000,0)!=null&&path.durationMs()>10_000,"street timing");
   for(double d:new double[]{25,60,120,220,400,900}){
     double speed=Math.min(ParadeTimeline.SPEED,Math.max(.6,d/30));
     double full=d+35,extra=ParadeTimeline.extraSpacing(d,full,speed,600_000);
     double tail=(full+ParadeTimeline.entranceDistance(ParadeTimeline.TAIL_OFFSET,extra)+ParadeTimeline.CLEARANCE)/speed*1000+500;
     double finish=Math.max(ParadeTimeline.entranceDistance(ParadeTimeline.FINALE_OFFSET,extra)+d*.975,ParadeTimeline.entranceDistance(ParadeTimeline.MYSTERY_OFFSET,extra)+d*.5)/speed*1000+22_000;
     close(Math.max(tail,finish),600_000);
     close(ParadeTimeline.entranceDistance(72,extra)-ParadeTimeline.entranceDistance(64,extra),8);
     check(extra>=0&&speed<=2.65,"natural speed and stretched formation spacing");
     for(double off:new double[]{112,128,144,160,176,192,208})check(ParadeTimeline.entranceDistance(off+16,extra)-ParadeTimeline.entranceDistance(off,extra)>=16,"new floats keep safe spacing");
   }
   close(ParadeTimeline.routeDistance(15000,0,20,2,true,-1),10);
   close(ParadeTimeline.routeDistance(16000,0,20,2,true,15000),12);
   close(ParadeTimeline.routeDistance(25000,0,20,2,true,15000),30);
   check(ParadeTimeline.routeDistance(3000,10,20,2,true,-1)<0,"not yet on street");
   check(ParadeTimeline.routeDistance(10000,40,20,2,true,1000)<0,"unentered loop cast stays backstage when stopping");
   var descent=ParadeTimeline.finale(.10);check(descent.rocketVisible()&&descent.rocketLift()>0&&!descent.buzzVisible(),"rocket descends before actor");
   var landed=ParadeTimeline.finale(.30);close(landed.rocketLift(),0);check(landed.buzzVisible()&&!landed.carVisible(),"landed and actor emerges");
   var fly=ParadeTimeline.finale(.60);check(fly.buzzVisible()&&fly.buzzLift()>1.1&&fly.carVisible()&&fly.woodyVisible(),"separate staged movements");
   var board=ParadeTimeline.finale(.82);check(!board.buzzVisible()&&board.woodyVisible()&&board.riftVisible(),"boarding after goodbye");
   var launch=ParadeTimeline.finale(.90);check(!launch.woodyVisible()&&launch.rocketLift()>0&&launch.riftVisible(),"launch through rift");
   check(!ParadeTimeline.finale(.99).rocketVisible(),"rocket vanishes past rift");
   close(ParadeTimeline.reconcileStart(10000,13000,3000,false),10000);
   close(ParadeTimeline.reconcileStart(10000,13400,3000,false),10150);
   close(ParadeTimeline.reconcileStart(10000,16000,3000,false),13000);
   boolean rejected=false;try{new ParadeTimeline.Path(List.of(point(0,0,0),point(0,0,0)));}catch(IllegalArgumentException e){rejected=true;}check(rejected,"duplicates rejected");
   rejected=false;try{new ParadeTimeline.Path(List.of(point(0,0,0),point(600,0,0)));}catch(IllegalArgumentException e){rejected=true;}check(rejected,"oversized segment rejected");
   System.out.println("Parade timeline tests passed");
 }
}
JAVA
javac -d "$D" "$P/"*.java
java -cp "$D" uk.bendiebuildstudios.partygames.ParadeSmoke
