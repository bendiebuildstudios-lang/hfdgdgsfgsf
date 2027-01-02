#!/usr/bin/env bash
set -euo pipefail
DIR=$(mktemp -d)
trap 'rm -rf "$DIR"' EXIT
P="$DIR/uk/bendiebuildstudios/partygames"
mkdir -p "$P"
cp src/main/java/uk/bendiebuildstudios/partygames/{PartyDrawingRules,PartyDrawingCanvas}.java "$P/"
cat > "$P/PartyDrawingGames.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
final class PartyDrawingGames {record Stroke(int x1,int y1,int x2,int y2,int pen,int weight){}}
JAVA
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
        check(PartyDrawingRules.validStroke(500,500,500,500,1,0,12),"valid fill point");
        check(!PartyDrawingRules.validStroke(500,500,600,500,1,0,12),"fill must be a point");
        var raster=new PartyDrawingCanvas();
        var thin=new PartyDrawingGames.Stroke(100,500,900,500,0,1);
        var thick=new PartyDrawingGames.Stroke(100,500,900,500,0,4);
        raster.update(java.util.List.of(thin));
        int x=PartyDrawingCanvas.W/2,y=500*(PartyDrawingCanvas.H-1)/1000;
        check(raster.at(x,y)==0&&raster.at(x,y+3)==11,"thin pen");
        raster.update(java.util.List.of(thick));
        check(raster.at(x,y+3)==0,"thicker pen");
        var box=java.util.List.of(
            new PartyDrawingGames.Stroke(250,250,750,250,0,2),
            new PartyDrawingGames.Stroke(750,250,750,750,0,2),
            new PartyDrawingGames.Stroke(750,750,250,750,0,2),
            new PartyDrawingGames.Stroke(250,750,250,250,0,2));
        var ink=new java.util.ArrayList<>(box);
        ink.add(new PartyDrawingGames.Stroke(500,500,500,500,1,0));
        raster.update(ink);
        check(raster.at(x,y)==1&&raster.at(0,0)==11,"fill remains enclosed");
        ink.add(new PartyDrawingGames.Stroke(0,0,0,0,6,0));raster.update(ink);
        check(raster.at(x,y)==1&&raster.at(0,0)==6,"outside fill doesn't leak");
        raster.update(box);check(raster.at(x,y)==11&&raster.at(0,0)==11,"replay/undo removes fills");
        raster.update(java.util.List.of());check(raster.at(x,y)==11&&raster.at(0,0)==11,"clear resets raster");
        raster.update(ink);check(raster.at(x,y)==1&&raster.at(0,0)==6,"full reveal replays fills");
        for(int n=3;n<=8;n++){
            int[][] author=new int[n][n];
            for(int phase=0;phase<n;phase++)for(int player=0;player<n;player++){
                int chain=PartyDrawingRules.chainFor(player,phase,n);author[chain][phase]=player;
                if(phase>0)check(author[chain][phase-1]!=player,"Gartic sees another person's preceding frame");
            }
        }
        System.out.println("Drawing game smoke tests passed");
    }
}
JAVA
javac -d "$DIR" "$P"/*.java
java -cp "$DIR" uk.bendiebuildstudios.partygames.DrawingSmoke
