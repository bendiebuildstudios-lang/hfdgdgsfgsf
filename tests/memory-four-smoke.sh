#!/usr/bin/env bash
set -euo pipefail
T=$(mktemp -d)
trap 'rm -rf "$T"' EXIT
R=src/main/java/uk/bendiebuildstudios/partygames/MemoryFourRules.java
cat > "$T/Smoke.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
import java.util.*;
public class Smoke{
    static void yes(boolean b){if(!b)throw new AssertionError();}
    static void eq(int a,int b){yes(a==b);}
    public static void main(String[] args){
        var r=new MemoryFourRules();
        yes(!r.start());yes(r.select(0,0));yes(!r.select(1,0));yes(r.select(1,1));yes(r.start());
        eq(r.drop(0,0),0);eq(r.drop(1,1),0);eq(r.drop(0,0),1);
        yes(r.select(0,2));eq(r.board()[0],1);eq(r.colors()[0],2);yes(!r.select(1,2));
        yes(r.select(0,2));eq(r.colors()[0],-1);eq(r.drop(1,1),1);eq(r.drop(0,0),-1);
        yes(r.select(0,3));eq(r.drop(0,0),2);eq(r.drop(1,1),2);eq(r.drop(0,0),3);eq(r.winner(),0);eq(r.score()[0],1);
        var copy=new MemoryFourRules();yes(copy.restore(r.board(),r.colors(),r.score(),r.turn(),r.winner(),r.started()));eq(copy.winner(),0);
        int[] bad=r.board();bad[41]=2;yes(!copy.restore(bad,r.colors(),r.score(),r.turn(),r.winner(),r.started()));
        r.reset();yes(!r.started());eq(r.score()[0],1);yes(r.start());
        for(int n=0;n<100;n++){
            var game=new MemoryFourRules();game.select(0,0);game.select(1,1);game.start();Random random=new Random(n);
            for(int i=0;i<42&&game.winner()<0;i++){int col=game.bot(random);yes(col>=0);yes(game.drop(game.turn(),col)>=0);}
            yes(game.winner()>=0);
        }
        int[] diagonal=new int[42];for(int i=0;i<4;i++)diagonal[(3-i)*7+i]=2;yes(MemoryFourRules.winAt(diagonal,0,3,2));
        System.out.println("Memory Four rules smoke passed.");
    }
}
JAVA
javac -d "$T" "$R" "$T/Smoke.java"
java -cp "$T" uk.bendiebuildstudios.partygames.Smoke
