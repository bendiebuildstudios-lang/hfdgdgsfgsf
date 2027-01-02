package uk.bendiebuildstudios.partygames;
import java.nio.file.*;
import java.util.*;
public final class RideLyricPhrasesSmoke {
    static void check(boolean b){if(!b)throw new AssertionError();}
    static String normalize(String s){return s.strip().replaceAll("\\s+"," ");}
    static void validate(List<RideLyrics.Cue> source,long duration){
        var display=RideLyricPhrases.prepare(source,duration);var phrases=display.phrases();int cursor=0;
        for(int i=0;i<source.size();i++){
            var cue=source.get(i);long end=Math.max(cue.ms(),Math.min(Math.min(duration,cue.ms()+8001),i+1==source.size()?duration:source.get(i+1).ms()));
            var first=phrases.get(cursor);check(first.ms()==cue.ms());StringJoiner text=new StringJoiner(" ");long at=cue.ms();
            do{var p=phrases.get(cursor++);check(p.ms()==at&&p.end()>=p.ms()&&p.end()<=end);at=p.end();text.add(p.text());check(p.text().length()<=32||p.text().split("\\s+").length==1||end==cue.ms());if(p.end()>p.ms())check(display.current(p.ms()).equals(p.text()));}while(at<end);
            check(at==end&&normalize(text.toString()).equals(normalize(cue.text())));
        }
        check(cursor==phrases.size()&&display.flightCues().size()==phrases.size());
        for(long now=0;now<duration;now+=73)check(display.flights(now,2600).size()<=4);
    }
    static void pure(){
        var shortCue=new RideLyrics.Cue(100,"A short  cue.");
        var longCue=new RideLyrics.Cue(2000,"The small green boat turns, then the bright lantern lights the dark river.");
        var denseCue=new RideLyrics.Cue(4000,"One two three four five six seven eight nine ten eleven twelve thirteen.");
        var source=List.of(shortCue,longCue,denseCue,new RideLyrics.Cue(4800,"End."));
        var display=RideLyricPhrases.prepare(source,20000);check(display.phrases().size()>source.size());
        check(display.phrases().getFirst().text().equals(shortCue.text())&&display.phrases().getFirst().ms()==100);
        validate(source,20000);check(display.current(12800).equals("End.")&&display.current(12801).isBlank());
        check(display.current(99).isBlank());
        var last=RideLyricPhrases.prepare(List.of(longCue),2600);check(last.phrases().getLast().end()==2600&&last.current(2600).isBlank());
        check(RideLyricPhrases.prepare(List.of(),5000).phrases().isEmpty());
        var duplicate=RideLyricPhrases.prepare(List.of(new RideLyrics.Cue(1000,"First"),new RideLyrics.Cue(1000,"Second")),2000);
        check(duplicate.current(1000).equals("Second")&&duplicate.phrases().getFirst().end()==1000);
    }
    public static void main(String[] args)throws Exception{
        pure();
        var source=RideLyrics.parse(Files.readString(Path.of(args[0])));
        check(source.size()==102);validate(source,210913);
        var display=RideLyricPhrases.prepare(source,210913);
        check(display.phrases().size()>source.size());
        int max=display.phrases().stream().mapToInt(p->p.text().length()).max().orElse(0);
        System.out.println("Lyric phrase smoke passed: "+source.size()+" supplied cues, "+display.phrases().size()+" display phrases, max "+max+" chars (no lyric text printed)");
    }
}
