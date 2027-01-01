package uk.bendiebuildstudios.partygames;
import java.util.*;
import java.util.regex.*;
/** Timed captions supplied with a song; never generates or downloads lyrics. */
final class RideLyrics {
    private static final Pattern TAG=Pattern.compile("\\[(\\d{1,2}):(\\d{2})(?:[.:](\\d{1,3}))?\\]");
    record Cue(long ms,String text){Cue{if(ms<0||ms>600000||text==null)throw new IllegalArgumentException("Invalid caption");text=text.strip();if(text.isBlank()||text.length()>180)throw new IllegalArgumentException("Empty/long caption");}}
    record Flight(String text,boolean left,double approach,long ageMs){
        Flight(String text,boolean left,double approach){this(text,left,approach,0);}
        /** Visual emphasis pins the arrival to the same timestamp as the fixed caption. */
        double cuePulse(){return Math.max(0,1-Math.abs(ageMs)/180d);}
    }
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
    static long offsetTime(long elapsed,int shared,int channel){return elapsed-(long)shared-channel;}
    /** Actual audio-time subtitle, independent of the approaching note timing. */
    static String current(List<Cue> cues,long now){
        Cue active=null;for(Cue cue:cues){if(cue.ms()>now)break;active=cue;}
        return active==null||now-active.ms()>8000?"":active.text();
    }
    static final int DEFAULT_FLIGHT_LEAD=2600,MIN_FLIGHT_LEAD=1100,MAX_FLIGHT_LEAD=6000;
    // Keep the exact arrival point and post-cue flight from the previous 1100/1600ms path.
    static double approach(long age,int leadMs){
        int lead=Math.max(MIN_FLIGHT_LEAD,Math.min(MAX_FLIGHT_LEAD,leadMs));
        return age<0?(age+lead)/(double)lead*(1100d/2700d):(age+1100d)/2700d;
    }
    static List<Flight> flights(List<Cue> cues,long now){return flights(cues,now,DEFAULT_FLIGHT_LEAD);}
    static List<Flight> flights(List<Cue> cues,long now,int leadMs){
        int lead=Math.max(MIN_FLIGHT_LEAD,Math.min(MAX_FLIGHT_LEAD,leadMs));
        Flight[] departing=new Flight[2],incoming=new Flight[2];
        for(int i=0;i<cues.size();i++){Cue c=cues.get(i);long age=now-c.ms();if(age< -lead)break;if(age>1600)continue;
            int side=i%2;Flight f=new Flight(c.text(),side==0,approach(age,lead),age);
            if(age>=0)departing[side]=f;else if(incoming[side]==null)incoming[side]=f;
        }
        var visible=new ArrayList<Flight>();
        for(int side=0;side<2;side++){
            if(departing[side]!=null)visible.add(departing[side]);
            // Show the nearest future line on each side, but avoid nearly coincident text.
            if(incoming[side]!=null&&(departing[side]==null||departing[side].approach()-incoming[side].approach()>=.15))visible.add(incoming[side]);
        }
        return visible;
    }
}
