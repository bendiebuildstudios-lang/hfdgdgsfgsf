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
        var close=ParadeAudioMix.mix(new double[]{6,Double.POSITIVE_INFINITY},1,false);
        var pirates=ParadeAudioMix.mix(new double[]{Double.POSITIVE_INFINITY,6},1,false);
        check(close.gain(0)>.90f&&close.background()<.09f&&pirates.gain(1)>close.gain(0)&&pirates.background()<.06f);
        check(ParadeAudioMix.mix(new double[]{20},-1,false).gain(0)>.75);
        var separated=ParadeAudioMix.mix(new double[]{6,22,50},1,false);check(separated.gain(0)>.80&&separated.gain(1)<.1);
        for(int d=0;d<100;d++)for(int e=0;e<100;e++){
            var mix=ParadeAudioMix.mix(new double[]{d,e,35,43,Double.NaN},1,false);double sum=mix.background();for(float gain:mix.floats()){check(Float.isFinite(gain)&&gain>=0&&gain<=1);sum+=gain;}check(sum<=1.00001);
            var speech=ParadeAudioMix.mix(new double[]{d,e,35,43,Double.NaN},1,true);check(speech.gain(0)<=mix.gain(0)&&speech.background()<=mix.background());
        }
        var silence=ParadeAudioMix.mix(new double[]{56,100,Double.POSITIVE_INFINITY},1,false);check(silence.gain(0)==0&&silence.gain(1)==0&&silence.background()>.30f);
        // Both dynamic sails and rigid platform/roof remain within the original route envelope.
        Set<Long> geometry=new HashSet<>();for(long t:new long[]{0,300,1000,2400}){
            int[] total={0},darkSail={0},podium={0};long[] sig={1};ParadePirateFloat.draw((x,y,z,X,Y,Z,c)->{
                check(Double.isFinite(x+y+z+X+Y+Z)&&X>x&&Y>y&&Z>z);
                check(x>=-2.75&&X<=2.75&&y>=0&&Y<=7.5&&z>=-5&&Z<=6.15);
                if(c==0xff34343c||c==0xff272933||c==0xff41434d)darkSail[0]++;
                if(Math.abs(Y-2.45)<.001&&x<0&&X>0&&z<3.1&&Z>3.1)podium[0]++;
                sig[0]=31*sig[0]+Objects.hash(x,y,z,X,Y,Z,c);total[0]++;
            },t);check(total[0]>180&&total[0]<400&&darkSail[0]>=20&&podium[0]==1);geometry.add(sig[0]);
        }check(geometry.size()==4);
        System.out.println("Parade audio timing, normalized foreground mix and pirate ship geometry smoke passed");
    }
}
JAVA
javac -d "$temp" src/main/java/uk/bendiebuildstudios/partygames/{ParadeAudioTiming,ParadeAudioMix,ParadePirateFloat}.java "$temp/ParadeAudioSmoke.java"
java -cp "$temp" "$package.ParadeAudioSmoke"
