#!/usr/bin/env bash
set -euo pipefail
D=$(mktemp -d);trap 'rm -rf "$D"' EXIT
cat > "$D/GreetingSmoke.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
class GreetingSmoke {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args){
        var p=new ParadeTimeline.Pose(10,64,10,0);
        check(Double.isFinite(ParadeGreeting.score(p,1,14,64,10)));
        check(!Double.isFinite(ParadeGreeting.score(p,-1,14,64,10)));
        check(!Double.isFinite(ParadeGreeting.score(p,1,14,66,10)));
        check(!Double.isFinite(ParadeGreeting.score(p,1,20,64,10)));
        check(!Double.isFinite(ParadeGreeting.score(p,1,10,64,10)));
        var r=ParadeGreeting.begin("actor",1000,p,1,14,10);
        check(Math.abs(r.side())<=1.8&&Math.abs(r.forward())<=.65);
        check(ParadeGreeting.weight(0)==0&&ParadeGreeting.weight(900)==1&&ParadeGreeting.weight(3100)==0);
        for(String role:new String[]{"princess_gold","princess_blue","princess_rose","princess_green","marcher_a"}){
           for(long age=0;age<=3100;age+=100){
              var step=ParadeGreeting.step(r,p,1000+age,14,10,role,0,0,.2f);
              check(Math.hypot(step.pose().x()-p.x(),step.pose().z()-p.z())<2);
              check(Math.abs(step.pose().y()-p.y())<.25&&step.swing()>=0&&step.swing()<=1);
           }
           var end=ParadeGreeting.step(r,p,4100,14,10,role,0,0,.2f);
           check(Math.abs(end.pose().x()-10)<.001&&Math.abs(end.pose().z()-10)<.001);
           check(Math.abs(Math.sin(Math.toRadians(end.facing())))<.001);
        }
        var gold=ParadeGreeting.step(r,p,2400,14,10,"princess_gold",0,0,.2f);
        var plain=ParadeGreeting.step(r,p,2400,14,10,"marcher_a",0,0,.2f);
        check(gold.facing()!=plain.facing());
        int chosen=0;
        for(int i=0;i<1000;i++){
           String actor="walker_"+i;
           boolean selected=ParadeGreeting.selected("test-session",actor,0);
           if(selected)chosen++;
           check(selected==ParadeGreeting.selected("test-session",actor,0));
           int pick=ParadeGreeting.choose("test-session",actor,0,3);
           check(pick>=0&&pick<3&&pick==ParadeGreeting.choose("test-session",actor,0,3));
        }
        check(chosen>430&&chosen<570);
        check(ParadeGreeting.choose("test","solo",0,1)==0&&ParadeGreeting.choose("test","none",0,0)==-1);
        System.out.println("Parade greeting smoke passed");
    }
}
JAVA
javac -d "$D" src/main/java/uk/bendiebuildstudios/partygames/{ParadeTimeline,ParadeGreeting}.java "$D/GreetingSmoke.java"
java -cp "$D" uk.bendiebuildstudios.partygames.GreetingSmoke
