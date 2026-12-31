#!/usr/bin/env bash
set -euo pipefail
D=$(mktemp -d);trap 'rm -rf "$D"' EXIT
cat > "$D/CastSmoke.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
import java.util.*;
class CastSmoke {
  static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
  public static void main(String[] args){
    var all=ParadeCast.walkers();
    check(all.size()<=40,"cast budget");
    var roles=new HashSet<String>();int flying=0;
    for(var w:all){
      roles.add(w.role());
      check(w.before()!=64&&w.after()-w.before()>=14,"no linked float interference");
      check(w.fraction()>=.40&&w.fraction()<=.60&&Math.abs(w.lateral())>=2.8,"outer lane separation");
      check(Math.abs(w.side())==1,"outward greeting side");
      if(w.flying()){
        check(w.role().equals("peter_pan"),"only scripted flying performer");flying++;
        for(long t=0;t<=60000;t+=50)check(ParadeCast.lift(w,t,4)>=.8&&ParadeCast.lift(w,t,4)<=3,"bounded flight");
      }
      for(var v:all)if(w!=v&&w.before()==v.before()){
        double dz=(w.after()-w.before())*(w.fraction()-v.fraction());
        double dx=w.side()*w.lateral()-v.side()*v.lateral();
        check(Math.hypot(dx,dz)>=1.2,"walkers separated");
      }
    }
    check(flying==1,"Peter Pan once");
    check(roles.containsAll(List.of("mirabel","isabela","ralph","vanellope","judy","nick","jessie","bo_peep","mr_incredible","elastigirl","peter_pan","pinocchio","jack_skellington","joy","sadness","thor","black_panther","loki","doctor_strange","scarlet_witch","miguel","merida","linguini","ellie","barley","princess_gold","princess_blue","princess_rose","princess_green")),"all requested characters included");
    System.out.println("Parade cast smoke passed: "+all.size()+" walkers");
  }
}
JAVA
javac -d "$D" src/main/java/uk/bendiebuildstudios/partygames/ParadeCast.java "$D/CastSmoke.java"
java -cp "$D" uk.bendiebuildstudios.partygames.CastSmoke
