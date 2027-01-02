package uk.bendiebuildstudios.partygames;
import java.util.*;
public final class RecentPartyChatSmoke{
    static void check(boolean ok,String reason){if(!ok)throw new AssertionError(reason);}
    public static void main(String[] args){
        var b=new RecentPartyChatBuffer();
        b.add("§aKeyboard registered",0);b.add("Keyboard registered",10);
        check(b.recent(20,5).size()==1&&b.recent(20,5).get(0).text().equals("Keyboard registered"),"wrapper/central dedupe and legacy format strip");
        b.add("second\nline",100);b.add("third",200);
        check(b.recent(210,2).stream().map(RecentPartyChatBuffer.Line::text).toList().equals(List.of("second line","third")),"newest chronological lines, whitespace normalized");
        check(RecentPartyChatBuffer.opacity(5700,0)==1&&RecentPartyChatBuffer.opacity(6850,0)>.45&&RecentPartyChatBuffer.opacity(6850,0)<.55&&RecentPartyChatBuffer.opacity(8000,0)==0,"8s lifetime with fade");
        check(b.recent(8001,5).size()==2&&b.recent(8201,5).isEmpty(),"old messages expired");
        for(int i=0;i<100;i++)b.add("Message "+i,9000+i);
        check(b.recent(9100,100).size()==12&&b.recent(9100,5).get(0).text().equals("Message 95"),"bounded ring and display cap");
        b.add("😀".repeat(400),9200);
        String shortened=b.recent(9201,1).get(0).text();
        check(shortened.codePointCount(0,shortened.length())==280&&shortened.endsWith("…"),"Unicode length bound");
        b.clear();check(b.recent(9300,5).isEmpty(),"connection reset clears ephemeral buffer");
        b.add(List.of(new RecentPartyChatBuffer.Span("Rank ",0xffaa00),new RecentPartyChatBuffer.Span("Name",0x55ffff),new RecentPartyChatBuffer.Span(": §aHi §x§1§2§3§4§5§6RGB",RecentPartyChatBuffer.DEFAULT)),9400);
        var rich=b.recent(9401,1).getFirst();
        check(rich.text().equals("Rank Name: Hi RGB"),"styled and legacy text normalize");
        check(rich.spans().stream().anyMatch(s->s.rgb()==0xffaa00)&&rich.spans().stream().anyMatch(s->s.rgb()==0x55ffff)&&rich.spans().stream().anyMatch(s->s.rgb()==0x55ff55)&&rich.spans().stream().anyMatch(s->s.rgb()==0x123456),"real RGB and legacy colors retained");
        check(rich.slice(5,9).equals(List.of(new RecentPartyChatBuffer.Span("Name",0x55ffff))),"wrapping retains span style");
        b.add("Rank Name: Hi RGB",9405);
        check(b.recent(9406,1).getFirst().spans().equals(rich.spans()),"plain duplicate does not erase colours");
        System.out.println("PASS recent chat dedup, order, fade, bounds, Unicode and reset");
    }
}
