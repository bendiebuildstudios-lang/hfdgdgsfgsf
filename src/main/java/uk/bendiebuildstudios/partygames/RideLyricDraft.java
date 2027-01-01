package uk.bendiebuildstudios.partygames;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/** User-authored lyric text mapped onto locally supplied timing markers. */
final class RideLyricDraft {
    private static final int MAX=1000;
    private static final long MERGE_MS=RideLyricMarkers.DEBOUNCE_MS;
    record Saved(Path file,Path backup){}
    private final String id,title;
    private final long duration;
    private final List<Long> times;
    private final String[] text;
    private int cursor;
    private boolean dirty;
    // Untyped/uncommitted editor buffers are local draft state only, not LRC output.
    private final Map<Integer,String> editorBuffers=new HashMap<>();
    private RideLyricDraft(String id,String title,long duration,List<Long> times,String[] text){
        if(id==null||!id.matches("[a-z0-9_-]{1,40}")||title==null||title.isBlank()||title.length()>80||duration<1000||duration>600000||times.isEmpty()||times.size()>MAX)throw new IllegalArgumentException("Invalid lyric draft or too many line markers.");
        this.id=id;this.title=title;this.duration=duration;this.times=List.copyOf(times);this.text=text;
    }
    static RideLyricDraft fromTimes(String id,String title,long duration,Collection<Long> raw){
        if(raw==null||raw.size()>5000)throw new IllegalArgumentException("Too many timing entries.");
        var sorted=new ArrayList<Long>();for(Long t:raw){if(t==null||t<0||t>duration)throw new IllegalArgumentException("Timing outside song duration.");sorted.add(t);}
        sorted.sort(Long::compareTo);var merged=new ArrayList<Long>();
        for(long t:sorted)if(merged.isEmpty()||t-merged.get(merged.size()-1)>=MERGE_MS)merged.add(t);
        return new RideLyricDraft(id,title,duration,merged,new String[merged.size()]);
    }
    static RideLyricDraft fromCues(String id,String title,long duration,List<RideLyrics.Cue> cues){
        var sorted=RideLyrics.sorted(cues);
        var times=new ArrayList<Long>();var lines=new ArrayList<String>();
        for(var cue:sorted){if(cue.ms()>duration)throw new IllegalArgumentException("Existing caption falls outside the song.");times.add(cue.ms());lines.add(cue.text());}
        return new RideLyricDraft(id,title,duration,times,lines.toArray(String[]::new));
    }
    String id(){return id;}
    String title(){return title;}
    long duration(){return duration;}
    int size(){return times.size();}
    int cursor(){return cursor;}
    boolean dirty(){return dirty||!editorBuffers.isEmpty();}
    boolean hasEditorBuffers(){return !editorBuffers.isEmpty();}
    String editorText(){if(atEnd())return "";return editorBuffers.getOrDefault(cursor,text[cursor]==null?"":text[cursor]);}
    void rememberEditorText(String supplied){if(atEnd()||supplied==null)return;String original=text[cursor]==null?"":text[cursor];if(original.equals(supplied))editorBuffers.remove(cursor);else editorBuffers.put(cursor,supplied.substring(0,Math.min(180,supplied.length())));}
    boolean atEnd(){return cursor>=size();}
    long currentTime(){return atEnd()?-1:times.get(cursor);}
    long nextTime(){return cursor+1<size()?times.get(cursor+1):duration;}
    String currentText(){return atEnd()?null:text[cursor];}
    int resolved(){int n=0;for(String s:text)if(s!=null)n++;return n;}
    int filled(){int n=0;for(String s:text)if(s!=null&&!s.isBlank())n++;return n;}
    boolean complete(){return resolved()==size();}
    boolean next(){if(atEnd())return false;cursor++;return true;}
    boolean prev(){if(cursor==0)return false;cursor--;return true;}
    boolean go(int oneBased){if(oneBased<1||oneBased>size())return false;cursor=oneBased-1;return true;}
    boolean setCurrentText(String supplied){
        if(atEnd()||supplied==null)return false;String value=supplied.strip();
        if(value.isBlank()||value.length()>180||value.codePoints().anyMatch(Character::isISOControl))return false;
        // A leading timestamp would become an extra LRC tag; do not silently mis-time it.
        if(value.matches("^\\[\\d{1,2}:\\d{2}(?:[.:]\\d{1,3})?\\].*"))return false;
        if(!Objects.equals(text[cursor],value)){text[cursor]=value;dirty=true;}
        editorBuffers.remove(cursor);return true;
    }
    boolean edit(String supplied){if(!setCurrentText(supplied))return false;cursor++;return true;}
    boolean skip(){if(atEnd())return false;text[cursor]="";editorBuffers.remove(cursor);dirty=true;cursor++;return true;}
    List<RideLyrics.Cue> cues(){
        var out=new ArrayList<RideLyrics.Cue>();for(int i=0;i<size();i++)if(text[i]!=null&&!text[i].isBlank())out.add(new RideLyrics.Cue(times.get(i),text[i]));return List.copyOf(out);
    }
    static String time(long ms){return String.format(Locale.ROOT,"%02d:%02d.%03d",ms/60000,(ms/1000)%60,ms%1000);}
    String lrc(){
        var out=new StringBuilder();for(var cue:cues())out.append('[').append(time(cue.ms())).append(']').append(cue.text()).append('\n');return out.toString();
    }
    Saved save(Path directory,boolean replace)throws IOException{
        if(!editorBuffers.isEmpty())throw new IOException("Uncommitted editor text remains. Return to those cues and use Done or Skip before saving.");
        if(!complete())throw new IOException("Some markers still need text. Edit or skip them before saving.");
        if(filled()==0)throw new IOException("No supplied lyric text to save.");
        Files.createDirectories(directory);Path file=directory.resolve(id+".lrc");
        boolean exists=Files.exists(file,LinkOption.NOFOLLOW_LINKS);
        if(exists&&!replace)throw new FileAlreadyExistsException(file.toString());
        if(exists&&!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS))throw new IOException("The existing caption path is not a regular file.");
        Path backup=null,temp=Files.createTempFile(directory,id+".lyrics-",".tmp");
        try{
            String output=lrc();if(output.getBytes(StandardCharsets.UTF_8).length>65536)throw new IOException("Caption file exceeds the ride loader’s 64 KB limit.");
            Files.writeString(temp,output,StandardCharsets.UTF_8);
            if(exists){
                backup=directory.resolve(id+".lrc.backup-"+System.currentTimeMillis()+"-"+UUID.randomUUID().toString().substring(0,8));
                Files.copy(file,backup);
                try{Files.move(temp,file,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}catch(AtomicMoveNotSupportedException ex){Files.move(temp,file,StandardCopyOption.REPLACE_EXISTING);}
            }else Files.move(temp,file);
            dirty=false;return new Saved(file,backup);
        }finally{Files.deleteIfExists(temp);}
    }
}
