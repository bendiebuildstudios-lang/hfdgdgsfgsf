#!/usr/bin/env bash
set -euo pipefail
DIR=$(mktemp -d)
trap 'rm -rf "$DIR"' EXIT
P="$DIR/uk/bendiebuildstudios/partygames"
mkdir -p "$P"
cp src/main/java/uk/bendiebuildstudios/partygames/HangmanRound.java "$P/"
cat > "$P/HangmanSmoke.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;

import java.util.Random;

final class HangmanSmoke {
    private static void check(boolean condition,String why){
        if(!condition)throw new AssertionError(why);
    }
    public static void main(String[] args){
        var game=new HangmanRound(new HangmanRound.Word("BALLOON","Things"));
        check(game.masked().equals("_______"),"unrevealed answer stays private");
        var first=game.guess("l");
        check(first.accepted()&&first.points()==2&&game.masked().equals("__LL___"),"one guess reveals all occurrences");
        check(!game.guess("L").accepted()&&game.wrong()==0,"repeat guess is not counted");
        check(game.guess("  x  ").accepted()&&game.wrong()==1,"wrong letter counts once");
        check(!game.guess("x").accepted()&&game.wrong()==1,"duplicate wrong guess is free");
        check(!game.guess("B4").accepted()&&!game.guess("wrong").accepted(),"invalid input is rejected");
        check(game.guess("PENGUIN").accepted()&&game.wrong()==2,"wrong full word consumes chance");
        check(!game.guess("PENGUIN").accepted()&&game.wrong()==2,"duplicate whole word is free");
        var solve=game.guess("balloon");
        check(solve.accepted()&&solve.points()==8&&game.won()&&game.finished(),"full word solves and awards remaining letters plus bonus");
        check(game.masked().equals("BALLOON")&&!game.guess("a").accepted(),"finished word is revealed and frozen");

        var loss=new HangmanRound(new HangmanRound.Word("CREEPER","Minecraft"));
        for(char c:"ABDFGH".toCharArray())check(loss.guess(String.valueOf(c)).accepted(),"wrong letter accepted");
        check(loss.finished()&&!loss.won()&&loss.wrong()==6&&loss.masked().equals("CREEPER"),"six wrong attempts reveal word and end game");
        var win=new HangmanRound(new HangmanRound.Word("BEE","Animals"));
        check(win.guess("b").points()==1,"first correct letter");
        check(win.guess("e").points()==5&&win.finished()&&win.won(),"final letter pays duplicate hits plus solve bonus");
        var rng=new Random(211);
        String last="";
        for(int i=0;i<500;i++){
            var word=HangmanRound.randomWord(last,rng);
            check(!word.answer().equals(last)&&word.answer().matches("[A-Z]{3,16}")&&!word.category().isBlank(),"word bank");
            last=word.answer();
        }
        System.out.println("Hangman smoke tests passed.");
    }
}
JAVA
javac -d "$DIR/classes" "$P/"*.java
java -cp "$DIR/classes" uk.bendiebuildstudios.partygames.HangmanSmoke
