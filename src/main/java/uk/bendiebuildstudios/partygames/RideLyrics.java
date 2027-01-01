package uk.bendiebuildstudios.partygames;
import java.util.*;
import java.util.regex.*;
/** Timed captions supplied with a song; never generates or downloads lyrics. */
final class RideLyrics {
    private static final Pattern TAG=Pattern.compile("\\[(\\d{1,2}):(\\d{2})(?:[.:](\\d{1,3}))?\\]");
    record Cue(long ms,String text){Cue{if(ms<0||ms>600000||text==null)throw new IllegalArgumentException("Invalid caption");text=text.strip();if(text.isBlank()||text.length()>180)throw new IllegalArgumentException("Empty/long caption");}}
    record Flight(String text,boolean left,double approach){}
    static List<Cue> sorted(List<Cue> cues){return cues.stream().sorted(Comparator.comparingLong(Cue::ms)).distinct().limit(1000).toList();}
    static List<Cue> parse(String lrc){
        var cues=new ArrayList<Cue>();
        for(String line:lrc.split("\\R")){if(cues.size()>=1000)break;Matcher m=TAG.matcher(line);var times=new ArrayList<Long>();int end=0;
            while(m.find()){if(m.start()!=end)break;end=m.end();String frac=m.group(3);long ms=frac==null?0:Long.parseLong((frac+"000").substring(0,3));times.add(Long.parseLong(m.group(1))*60000+Long.parseLong(m.group(2))*1000+ms);}
            String text=line.substring(end).strip();for(long ms:times)try{cues.add(new Cue(ms,text));}catch(IllegalArgumentException ignored){}
        }return sorted(cues);
    }
    /** Display-only offset: negative advances captions; positive delays them. */
    static long offsetTime(long elapsed,int offsetMs){return elapsed-offsetMs;}
    /** Actual audio-time subtitle, independent of the approaching note timing. */
    static String current(List<Cue> cues,long now){
        Cue active=null;for(Cue cue:cues){if(cue.ms()>now)break;active=cue;}
        return active==null||now-active.ms()>8000?"":active.text();
    }
    static List<Flight> flights(List<Cue> cues,long now){
        var visible=new ArrayList<Flight>();for(int i=0;i<cues.size();i++){Cue c=cues.get(i);long age=now-c.ms();if(age< -1100)break;if(age>1600)continue;
            visible.add(new Flight(c.text(),i%2==0,(age+1100)/2700.0));if(visible.size()>=4)break;
        }return visible;
    }
}
