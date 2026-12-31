#!/usr/bin/env bash
set -euo pipefail
DIR=$(mktemp -d)
trap 'rm -rf "$DIR"' EXIT
P="$DIR/uk/bendiebuildstudios/partygames"
mkdir -p "$P"
cp src/main/java/uk/bendiebuildstudios/partygames/PartyParadeClawMotion.java "$P/"
cp src/main/java/uk/bendiebuildstudios/partygames/PartyParadeSkyText.java "$P/"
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
        System.out.println("Parade extra choreography tests passed");
    }
}
JAVA
javac -d "$DIR" "$P"/*.java
java -cp "$DIR" uk.bendiebuildstudios.partygames.ParadeExtraSmoke
