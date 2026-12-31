#!/usr/bin/env bash
set -euo pipefail
DIR=$(mktemp -d)
trap 'rm -rf "$DIR"' EXIT
P="$DIR/uk/bendiebuildstudios/partygames"
mkdir -p "$P"
cp src/main/java/uk/bendiebuildstudios/partygames/PartyDrawingRules.java "$P/"
cat > "$P/DrawingSmoke.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
final class DrawingSmoke {
    static void check(boolean p,String msg){if(!p)throw new AssertionError(msg);}
    public static void main(String[] args){
        for(int n=3;n<=8;n++){
            for(int step=0;step<n;step++){
                boolean[] seen=new boolean[n];
                for(int player=0;player<n;player++){
                    int chain=PartyDrawingRules.chainFor(player,step,n);check(!seen[chain],"chain not unique");
                    seen[chain]=true;
                }
            }
            for(int player=0;player<n;player++){
                boolean[] seen=new boolean[n];
                for(int step=0;step<n;step++){
                    int chain=PartyDrawingRules.chainFor(player,step,n);check(!seen[chain],"same chain twice");
                    seen[chain]=true;
                }
            }
        }
        check(PartyDrawingRules.guessKey(" Ice-Cream! ").equals("icecream"),"normalised guess");
        check(PartyDrawingRules.score(75000)==200&&PartyDrawingRules.score(0)==100&&PartyDrawingRules.score(-100)==100,"score bound");
        check(PartyDrawingRules.validStroke(0,0,1000,1000,11,4,12),"valid canvas bounds");
        check(!PartyDrawingRules.validStroke(-1,0,1000,1000,11,4,12),"invalid coordinates rejected");
        check(!PartyDrawingRules.validStroke(0,0,1000,1000,12,4,12),"invalid palette rejected");
        check(!PartyDrawingRules.validStroke(0,0,1000,1000,1,5,12),"invalid brush rejected");
        System.out.println("Drawing game smoke tests passed");
    }
}
JAVA
javac -d "$DIR" "$P"/*.java
java -cp "$DIR" uk.bendiebuildstudios.partygames.DrawingSmoke
