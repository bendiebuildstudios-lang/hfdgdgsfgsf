package uk.bendiebuildstudios.partygames;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/** Ephemeral, bounded recent chat. Preserves colour only, never interactions or disk history. */
final class RecentPartyChatBuffer {
    static final long LIFE_MS=8000,FADE_MS=2300;
    static final int DEFAULT=-1;
    private static final int MAX=12,MAX_CHARS=280,MAX_INPUT=2048;
    private static final String LEGACY="0123456789abcdef";
    private static final int[] COLORS={0x000000,0x0000aa,0x00aa00,0x00aaaa,0xaa0000,0xaa00aa,0xffaa00,0xaaaaaa,0x555555,0x5555ff,0x55ff55,0x55ffff,0xff5555,0xff55ff,0xffff55,0xffffff};
    record Span(String text,int rgb){}
    record Line(String text,long at,List<Span> spans){
        List<Span> slice(int from,int to){
            var out=new ArrayList<Span>();int pos=0;
            for(var span:spans){
                int end=pos+span.text().length(),a=Math.max(from,pos),b=Math.min(to,end);
                if(a<b)out.add(new Span(span.text().substring(a-pos,b-pos),span.rgb()));
                pos=end;if(pos>=to)break;
            }
            return List.copyOf(out);
        }
        int colorCount(){return spans.stream().filter(s->s.rgb()!=DEFAULT).mapToInt(s->s.text().length()).sum();}
    }
    private final ArrayDeque<Line> lines=new ArrayDeque<>();
    synchronized void clear(){lines.clear();}
    private void expire(long now){while(!lines.isEmpty()&&now-lines.peekFirst().at()>=LIFE_MS)lines.removeFirst();}
    synchronized void add(String input,long now){if(input!=null)add(List.of(new Span(input,DEFAULT)),now);}
    private static void append(ArrayList<Span> out,String text,int color){
        if(text.isEmpty())return;
        if(!out.isEmpty()&&out.getLast().rgb()==color){var last=out.removeLast();out.add(new Span(last.text()+text,color));}
        else out.add(new Span(text,color));
    }
    private static int hex(String s,int offset){
        // Minecraft's common legacy RGB format: §x§R§R§G§G§B§B.
        if(offset+14>s.length())return -1;int value=0;
        for(int i=0;i<6;i++){int at=offset+2+i*2;if(s.charAt(at)!='§')return -1;int digit=Character.digit(s.charAt(at+1),16);if(digit<0)return -1;value=value*16+digit;}
        return value;
    }
    synchronized void add(List<Span> input,long now){
        if(input==null)return;expire(now);
        var out=new ArrayList<Span>();int count=0,scanned=0,spaceColor=DEFAULT;boolean space=false,clipped=false;
        outer:for(var span:input){
            if(span==null||span.text()==null)continue;
            String s=span.text();int color=span.rgb();
            for(int i=0;i<s.length();){
                if(scanned++>=MAX_INPUT){clipped=true;break outer;}
                char ch=s.charAt(i);
                if(ch=='§'&&i+1<s.length()){
                    char code=Character.toLowerCase(s.charAt(i+1));int k=LEGACY.indexOf(code);
                    if(k>=0){color=COLORS[k];i+=2;continue;}
                    if(code=='x'){int rgb=hex(s,i);if(rgb>=0){color=rgb;i+=14;continue;}}
                    if(code=='r'){color=DEFAULT;i+=2;continue;}
                    if("klmnox".indexOf(code)>=0){i+=2;continue;}
                }
                int cp=s.codePointAt(i);i+=Character.charCount(cp);
                if(Character.isWhitespace(cp)||Character.isISOControl(cp)){if(count>0&&!space){space=true;spaceColor=color;}continue;}
                if(count+(space?2:1)>MAX_CHARS){clipped=true;break outer;}
                if(space){append(out," ",spaceColor);count++;space=false;}
                append(out,new String(Character.toChars(cp)),color);count++;
            }
        }
        if(clipped&&count>0){
            if(count>=MAX_CHARS){var tail=out.removeLast();String s=tail.text();int end=s.offsetByCodePoints(s.length(),-1);append(out,s.substring(0,end),tail.rgb());count--;}
            append(out,"…",out.isEmpty()?DEFAULT:out.getLast().rgb());
        }
        if(out.isEmpty())return;
        String value=out.stream().map(Span::text).reduce("",String::concat);if(value.isBlank())return;
        var line=new Line(value,now,List.copyOf(out));var previous=lines.peekLast();
        if(previous!=null&&previous.text().equals(value)&&now-previous.at()<=65){
            // A plain wrapper must not erase the rich central delivery.
            if(line.colorCount()>previous.colorCount()){lines.removeLast();lines.addLast(new Line(value,previous.at(),line.spans()));}
            return;
        }
        lines.addLast(line);while(lines.size()>MAX)lines.removeFirst();
    }
    synchronized List<Line> recent(long now,int max){
        expire(now);var result=new ArrayList<>(lines);int n=Math.max(0,Math.min(max,result.size()));
        return List.copyOf(result.subList(result.size()-n,result.size()));
    }
    static double opacity(long now,long at){long age=Math.max(0,now-at);return age>=LIFE_MS?0:age<=LIFE_MS-FADE_MS?1:(LIFE_MS-age)/(double)FADE_MS;}
}
