#!/usr/bin/env bash
set -euo pipefail
D="$(mktemp -d)"
trap 'rm -rf "$D"' EXIT
P="$D/uk/bendiebuildstudios/partygames"
mkdir -p "$P"
SRC=src/main/java/uk/bendiebuildstudios/partygames
cp "$SRC"/{ParadeTimeline,StoryParadeTimeline}.java "$P/"
cat > "$P/StoryParadeRuntimeSmoke.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
import java.util.*;
public final class StoryParadeRuntimeSmoke{
  static void check(boolean x,String m){if(!x)throw new AssertionError(m);}
  static double dist(ParadeTimeline.Pose a,ParadeTimeline.Pose b){return Math.sqrt(Math.pow(a.x()-b.x(),2)+Math.pow(a.y()-b.y(),2)+Math.pow(a.z()-b.z(),2));}
  public static void main(String[] args){
    for(double length:new double[]{12,45,130,420,900}){
      // Keep each segment beneath the validated recorded-path limit.
      var mainPoints=List.of(new ParadeTimeline.Point(2,64,3),new ParadeTimeline.Point(2,64,3+length*.5),new ParadeTimeline.Point(2+length*.5,65,3+length*.5));
      var main=new ParadeTimeline.Path(mainPoints);
      var fullPoints=new ArrayList<>(mainPoints);fullPoints.add(new ParadeTimeline.Point(12+length*.5,65,3+length*.5));
      var full=new ParadeTimeline.Path(fullPoints);
      for(int duration:new int[]{180,600,1200}){
        var t=new StoryParadeTimeline(main,full,duration,224000);
        check(t.frames(-1).isEmpty(),"countdown");
        check(t.offset(1)-t.offset(0)>=26,"lead procession clearance");
        check(t.end()-t.clubhouseStart()==224000,"exact finale duration");
        for(int i=0;i<35;i++){
          long entrance=t.entrance(i);var f=t.frame(i,entrance);
          check(f!=null&&f.index()==i&&dist(f.pose(),main.sample(0))<.005,"actual recorded entrance");
          if(i>0)check(t.frame(i,entrance-1)==null&&t.offset(i)-t.offset(i-1)>=18,"gapped entrance");
          if(i<34){
            long reaches=(long)Math.ceil((main.length()+t.offset(i))/main.speed()*1000);
            f=t.frame(i,reaches);
            check(f!=null&&f.progress()==1&&dist(f.pose(),main.sample(main.length()))<.005,"each group reaches route end");
            var after=t.frame(i,reaches+1000);
            if(after!=null)check(dist(after.pose(),f.pose())>0,"exit movement");
          }
        }
        var end=t.frame(34,t.clubhouseStart()-1);
        check(end!=null&&dist(end.pose(),main.sample(main.length()))<.005,"clubhouse float follows exact route");
        check(t.frames(t.clubhouseStart()).isEmpty()&&t.finaleAge(t.clubhouseStart())==0,"all movement pauses for finale");
        check(t.frames(t.end()).isEmpty()&&t.finaleAge(t.end())==224000,"finish");
        check(main.points().equals(mainPoints)&&full.points().equals(fullPoints),"route never mutated");
        var again=new StoryParadeTimeline(main,full,duration,224000);
        check(again.clubhouseStart()==t.clubhouseStart()&&again.frames(t.entrance(20)).equals(t.frames(t.entrance(20))),"deterministic peer timeline");
      }
    }
    System.out.println("Story parade: 35 scene entrances, exact waypoint arrival, phase hold and deterministic peer clock passed");
  }
}
JAVA
javac -d "$D/out" "$P/"*.java
java -cp "$D/out" uk.bendiebuildstudios.partygames.StoryParadeRuntimeSmoke
