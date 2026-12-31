#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
temp="$(mktemp -d)"
trap 'rm -rf "$temp"' EXIT
package=uk.bendiebuildstudios.partygames
cat > "$temp/ParadeAudioSmoke.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
import java.util.*;
public class ParadeAudioSmoke {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args){
        var consumed=new HashSet<String>();
        long at=ParadeAudioTiming.flightTime(550,120,2.5);
        check(at==244000);
        check(!ParadeAudioTiming.consume(at-1,at,consumed,"voice"));
        check(ParadeAudioTiming.consume(at+25,at,consumed,"voice"));
        check(!ParadeAudioTiming.consume(at+50,at,consumed,"voice"));
        check(!ParadeAudioTiming.consume(at+950,at,consumed,"late"));
        check(!ParadeAudioTiming.consume(at+20,at,consumed,"late"));
        check(ParadeAudioTiming.consume(at+900,at,consumed,"another"));
        check(!ParadeAudioTiming.consume(at+901,at,consumed,"too_late"));
        for(double duration:new double[]{4,20,45,150,600}){
            check(ParadeAudioTiming.buzzMix(.22,duration)==0);
            check(ParadeAudioTiming.buzzMix(.23,duration)==0);
            check(ParadeAudioTiming.buzzMix(.5,duration)==1);
            check(ParadeAudioTiming.buzzMix(.67,duration)==0);
            double old=0;
            for(int i=230;i<=450;i++){
                double now=ParadeAudioTiming.buzzMix(i/1000d,duration);
                check(now>=old-1e-9&&now<=1);
                old=now;
            }
            for(int i=450;i<=670;i++){
                double now=ParadeAudioTiming.buzzMix(i/1000d,duration);
                check(now<=old+1e-9&&now>=0);
                old=now;
            }
        }
        System.out.println("Parade audio timing smoke passed");
    }
}
JAVA
javac -d "$temp" src/main/java/uk/bendiebuildstudios/partygames/ParadeAudioTiming.java "$temp/ParadeAudioSmoke.java"
java -cp "$temp" "$package.ParadeAudioSmoke"
