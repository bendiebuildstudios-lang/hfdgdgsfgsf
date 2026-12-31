#!/usr/bin/env bash
set -euo pipefail
DIR=$(mktemp -d)
trap 'rm -rf "$DIR"' EXIT
P="$DIR/uk/bendiebuildstudios/partygames"
mkdir -p "$P"
cp src/main/java/uk/bendiebuildstudios/partygames/PartyParadeClawMotion.java "$P/"
cp src/main/java/uk/bendiebuildstudios/partygames/PartyParadeSkyText.java "$P/"
cp src/main/java/uk/bendiebuildstudios/partygames/ParadeRalphMotion.java "$P/"
cat > "$P/ParadeExtraSmoke.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
import java.util.HashSet;
final class ParadeExtraSmoke {
    static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    static double dist(PartyParadeClawMotion.Point a,PartyParadeClawMotion.Point b){
        return Math.hypot(Math.hypot(a.x()-b.x(),a.y()-b.y()),a.z()-b.z());
    }
    public static void main(String[] args){
        var a=new PartyParadeClawMotion.Point(0,1.42,0,15);
        var b=new PartyParadeClawMotion.Point(3,2.56,-8,100);
        for(double edge:new double[]{.08,.20,.34,.57,.71,.82,.92}){
            var left=PartyParadeClawMotion.at(a,b,edge-1e-7);
            var right=PartyParadeClawMotion.at(a,b,edge+1e-7);
            check(dist(left.figure(),right.figure())<.001,"figure jumped at "+edge);
            check(dist(left.gripper(),right.gripper())<.001,"gripper jumped at "+edge);
        }
        check(PartyParadeClawMotion.at(a,b,0).figure().equals(a),"starts on pickup");
        check(PartyParadeClawMotion.at(a,b,1).figure().equals(b),"finishes on separate float");
        for(int i=20;i<71;i++){
            var t=PartyParadeClawMotion.at(a,b,i/100d);
            check(t.gripping()&&Math.abs(t.gripper().y()-t.figure().y()-2.10)<1e-8,"carry grip alignment");
        }
        check(PartyParadeClawMotion.at(null,b,.5).figure().equals(b)&&PartyParadeClawMotion.at(null,b,.5).gripper()==null,"exit fallback");
        check(PartyParadeClawMotion.at(a,null,.5).figure().equals(a),"entrance fallback");
        check(PartyParadeClawMotion.at(null,null,.5)==null,"off route");
        var pixels=PartyParadeSkyText.pixels();
        check(pixels.size()==161&&pixels.size()>=150&&pixels.size()<=250,"bounded readable pixel artwork");
        check(new HashSet<>(pixels).size()==pixels.size()&&PartyParadeSkyText.width()==59,"unique glyph points");
        double[] start=new double[pixels.size()];
        for(int i=0;i<pixels.size();i++){
            start[i]=.18+.36*i/(pixels.size()-1d);
            check(PartyParadeSkyText.arrival(i,start[i]-1e-6)==null,"launched too soon");
            check(PartyParadeSkyText.arrival(i,.70).arrived()&&PartyParadeSkyText.arrival(i,1).progress()==1,"stable text");
            if(i>0)check(start[i]>start[i-1],"not staggered");
        }
        check(ParadeRalphMotion.phase(0,240,2)==0&&ParadeRalphMotion.phase(1,240,2)==1,"cycle endpoints");
        check(Math.abs(ParadeRalphMotion.phase(.375,240,2)-.875)<1e-9,"repeated stage cycle");
        check(ParadeRalphMotion.hulkY(.25)>ParadeRalphMotion.ralphY(.25)&&ParadeRalphMotion.ralphY(.25)>ParadeRalphMotion.felixY(.25),"staggered climb");
        check(ParadeRalphMotion.hulkY(.85)<2&&ParadeRalphMotion.ralphY(.85)>2&&ParadeRalphMotion.felixY(.85)>7,"staggered jump");
        check(ParadeRalphMotion.ralphY(.91)<2&&ParadeRalphMotion.felixY(.91)>2,"Felix follows last");
        for(int floor=0;floor<ParadeRalphMotion.FLOORS;floor++){
            check(ParadeRalphMotion.brickBreak(floor)<ParadeRalphMotion.windowBreak(floor)&&ParadeRalphMotion.windowBreak(floor)<ParadeRalphMotion.brickRepair(floor),"damage before repair");
            check(ParadeRalphMotion.brickMissing(ParadeRalphMotion.brickBreak(floor)+.001,floor)&&!ParadeRalphMotion.brickMissing(ParadeRalphMotion.brickRepair(floor),floor),"brick repairs");
            check(ParadeRalphMotion.windowMissing(ParadeRalphMotion.windowBreak(floor)+.001,floor)&&!ParadeRalphMotion.windowMissing(ParadeRalphMotion.windowRepair(floor),floor),"window repairs");
            check(!ParadeRalphMotion.windowMissing(0,floor)&&!ParadeRalphMotion.windowMissing(1,floor),"intact at loop seam");
        }
        for(double edge:new double[]{0,.02,.11,.22,.42,.44,.48,.50,.52,.56,.75,.78,.80,.81,.83,.85,.88,.91,.99,1}){
            double l=Math.max(0,edge-1e-7),r=Math.min(1,edge+1e-7);
            check(Math.abs(ParadeRalphMotion.hulkY(l)-ParadeRalphMotion.hulkY(r))<.001&&Math.abs(ParadeRalphMotion.ralphY(l)-ParadeRalphMotion.ralphY(r))<.001&&Math.abs(ParadeRalphMotion.felixY(l)-ParadeRalphMotion.felixY(r))<.001,"no vertical snap at "+edge);
            check(Math.abs(ParadeRalphMotion.hulkZ(l)-ParadeRalphMotion.hulkZ(r))<.001&&Math.abs(ParadeRalphMotion.ralphZ(l)-ParadeRalphMotion.ralphZ(r))<.001&&Math.abs(ParadeRalphMotion.felixZ(l)-ParadeRalphMotion.felixZ(r))<.001,"no horizontal snap at "+edge);
        }
        check(Math.abs(ParadeRalphMotion.hulkY(0)-ParadeRalphMotion.hulkY(1))<1e-9&&Math.abs(ParadeRalphMotion.ralphY(0)-ParadeRalphMotion.ralphY(1))<1e-9&&Math.abs(ParadeRalphMotion.felixY(0)-ParadeRalphMotion.felixY(1))<1e-9,"all back on deck");
        System.out.println("Parade extra choreography tests passed");
    }
}
JAVA
javac -d "$DIR" "$P"/*.java
java -cp "$DIR" uk.bendiebuildstudios.partygames.ParadeExtraSmoke
