#!/usr/bin/env bash
set -euo pipefail
DIR=$(mktemp -d)
trap 'rm -rf "$DIR"' EXIT
P="$DIR/uk/bendiebuildstudios/partygames"
mkdir -p "$P"
cp src/main/java/uk/bendiebuildstudios/partygames/GuessWhoRules.java "$P/"
cat > "$P/GuessWhoSmoke.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
final class GuessWhoSmoke {
    static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
    public static void main(String[] args){
        var r=new GuessWhoRules();
        check(r.setup()&&!r.active()&&r.secret(0)==-1&&r.secret(1)==-1,"private setup");
        check(!r.choose(0,24)&&!r.choose(2,0),"slot/player bounds");
        check(r.choose(0,5)&&!r.choose(0,6)&&r.setup(),"secret immutable");
        check(!r.toggle(0,1,r.epoch()),"no elimination during setup");
        check(r.choose(1,9)&&r.active(),"both selected");
        check(r.turn()==0&&!r.toggle(1,1,r.epoch()),"only current turn");
        check(r.toggle(0,23,r.epoch())&&r.eliminated(0)==(1<<23)&&r.eliminated(1)==0,"private masks");
        check(r.toggle(0,23,r.epoch())&&r.eliminated(0)==0,"undo own elimination");
        int old=r.epoch();check(r.end(0,old)&&r.turn()==1&&!r.end(1,old),"turn rotation rejects stale epoch");
        check(r.toggle(1,9,r.epoch())&&r.eliminated(0)==0,"guest mask independent");
        check(r.guess(1,5,r.epoch())&&r.winner()==1&&r.finished(),"correct final guess wins");
        check(!r.toggle(1,0,r.epoch())&&!r.guess(0,9,r.epoch()),"result immutable");
        var wrong=new GuessWhoRules();wrong.choose(0,2);wrong.choose(1,3);
        check(wrong.guess(0,4,wrong.epoch())&&wrong.winner()==1,"incorrect final guess loses");
        System.out.println("Guess Who setup, private masks, turn authority and guesses passed.");
    }
}
JAVA
javac -d "$DIR/classes" "$P/"*.java
java -cp "$DIR/classes" uk.bendiebuildstudios.partygames.GuessWhoSmoke
