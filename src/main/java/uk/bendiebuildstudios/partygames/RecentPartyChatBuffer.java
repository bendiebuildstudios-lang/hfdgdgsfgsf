package uk.bendiebuildstudios.partygames;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/** Ephemeral, bounded recent chat. Never written to disk or forwarded. */
final class RecentPartyChatBuffer {
    static final long LIFE_MS=8000,FADE_MS=2300;
    private static final int MAX=12,MAX_CHARS=280;
    record Line(String text,long at){}
    private final ArrayDeque<Line> lines=new ArrayDeque<>();
    synchronized void clear(){lines.clear();}
    private void expire(long now){while(!lines.isEmpty()&&now-lines.peekFirst().at()>=LIFE_MS)lines.removeFirst();}
    /** Collapse wrapper/central chat hooks for one delivery, not the vanilla chat itself. */
    synchronized void add(String input,long now){
        if(input==null)return;expire(now);if(input.length()>2048)input=input.substring(0,2048);
        String value=input.replaceAll("(?i)§[0-9A-FK-ORX]","").replaceAll("[\\p{Cntrl}\\s]+"," ").strip();
        if(value.isBlank())return;
        if(value.codePointCount(0,value.length())>MAX_CHARS)value=value.substring(0,value.offsetByCodePoints(0,MAX_CHARS-1))+"…";
        var previous=lines.peekLast();
        if(previous!=null&&previous.text().equals(value)&&now-previous.at()<=65)return;
        lines.addLast(new Line(value,now));while(lines.size()>MAX)lines.removeFirst();
    }
    synchronized List<Line> recent(long now,int max){
        expire(now);var result=new ArrayList<>(lines);int n=Math.max(0,Math.min(max,result.size()));
        return List.copyOf(result.subList(result.size()-n,result.size()));
    }
    static double opacity(long now,long at){
        long age=Math.max(0,now-at);return age>=LIFE_MS?0:age<=LIFE_MS-FADE_MS?1:(LIFE_MS-age)/(double)FADE_MS;
    }
}
