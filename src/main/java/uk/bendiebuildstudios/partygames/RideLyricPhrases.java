package uk.bendiebuildstudios.partygames;

import java.util.*;

/** Display-only phrase timing derived from already supplied cues. The source
 * lyrics and manual editor retain the original timestamps and text. */
final class RideLyricPhrases {
    private RideLyricPhrases(){}
    static final int MAX_CHARS=32,MAX_WORDS=5,RAP_CHARS=26,RAP_WORDS=4;
    record Phrase(long ms,long end,String text){}
    record Display(List<Phrase> phrases,List<RideLyrics.Cue> flightCues){
        Display{phrases=List.copyOf(phrases);flightCues=List.copyOf(flightCues);}
        String current(long now){
            int lo=0,hi=phrases.size();while(lo<hi){int mid=(lo+hi)>>>1;if(phrases.get(mid).ms()<=now)lo=mid+1;else hi=mid;}
            if(lo==0)return "";var active=phrases.get(lo-1);return now<active.end()?active.text():"";
        }
        List<RideLyrics.Flight> flights(long now,int lead){return RideLyrics.flights(flightCues,now,lead);}
    }
    static final Display EMPTY=new Display(List.of(),List.of());
    static Display prepare(List<RideLyrics.Cue> original,long duration){
        if(original==null||original.isEmpty())return EMPTY;
        var ordered=original.stream().sorted(Comparator.comparingLong(RideLyrics.Cue::ms)).toList();
        ArrayList<Phrase> phrases=new ArrayList<>();ArrayList<RideLyrics.Cue> flight=new ArrayList<>();
        for(int i=0;i<ordered.size();i++){
            var cue=ordered.get(i);long start=cue.ms();
            long end=Math.max(start,Math.min(Math.min(duration,start+8001),i+1==ordered.size()?duration:ordered.get(i+1).ms()));
            long span=end-start;String[] words=cue.text().strip().split("\\s+");
            boolean fast=span>0&&words.length*1000.0/span>=5.4;
            int maxChars=fast?RAP_CHARS:MAX_CHARS,maxWords=fast?RAP_WORDS:MAX_WORDS;
            // Manually timed short lines retain the exact original spelling and timestamp,
            // even if their read rate happens to be high.
            if(words.length<=MAX_WORDS&&cue.text().length()<=MAX_CHARS){add(phrases,flight,start,end,cue.text());continue;}
            List<String> chunks=split(words,maxChars,maxWords);
            if(chunks.size()<2||span<chunks.size()){add(phrases,flight,start,end,cue.text());continue;}
            int n=chunks.size();long minimum=Math.min(240,span/n),flex=span-minimum*n;
            int total=chunks.stream().mapToInt(RideLyricPhrases::weight).sum(),used=0;long at=start;
            for(int k=0;k<n;k++){
                used+=weight(chunks.get(k));long next=k==n-1?end:start+minimum*(k+1)+flex*used/total;
                add(phrases,flight,at,next,chunks.get(k));at=next;
            }
        }
        return new Display(phrases,flight);
    }
    private static void add(List<Phrase> phrases,List<RideLyrics.Cue> flight,long start,long end,String text){
        phrases.add(new Phrase(start,end,text));flight.add(new RideLyrics.Cue(start,text));
    }
    private static boolean punctuation(String word){return word.matches(".*[,;:!?…—.–]\\p{Punct}*$");}
    private static List<String> split(String[] words,int chars,int maxWords){
        List<String> out=new ArrayList<>();
        for(int i=0;i<words.length;){
            int end=i,length=0,punct=-1;
            while(end<words.length&&end-i<maxWords){int next=length+(end==i?0:1)+words[end].length();if(end>i&&next>chars)break;length=next;end++;
                if(end-i>=2&&length>=12&&punctuation(words[end-1])&&end<words.length-1)punct=end;
            }
            if(end==i)end++;
            if(punct>i&&punct<end&&end-punct<=2)end=punct;
            // Avoid a single trailing word if there is space to keep it with the previous phrase.
            if(words.length-end==1&&end-i<maxWords&&String.join(" ",Arrays.copyOfRange(words,i,words.length)).length()<=chars)end=words.length;
            out.add(String.join(" ",Arrays.copyOfRange(words,i,end)));i=end;
        }
        return out;
    }
    private static int weight(String phrase){int letters=0;for(int i=0;i<phrase.length();i++)if(Character.isLetterOrDigit(phrase.charAt(i)))letters++;return Math.max(1,letters+phrase.split("\\s+").length*2);}
}
