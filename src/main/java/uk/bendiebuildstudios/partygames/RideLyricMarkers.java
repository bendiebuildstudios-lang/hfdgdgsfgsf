package uk.bendiebuildstudios.partygames;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/** Records only line-start timings supplied by the player's own clicks. No lyric
 * text, music notes, score chart or audio content are read, inferred or written. */
final class RideLyricMarkers {
    static final long DEBOUNCE_MS=120;
    static final int MAX_MARKERS=2000;
    private final String id,title,artist;
    private final long duration;
    private final ArrayList<Long> markers=new ArrayList<>();
    RideLyricMarkers(String id,String title,String artist,long duration){
        if(id==null||!id.matches("[a-z0-9_-]{1,40}")||title==null||title.isBlank()||title.length()>80||artist==null||artist.length()>100||duration<1000||duration>600000)throw new IllegalArgumentException("Invalid selected song.");
        this.id=id;this.title=title;this.artist=artist;this.duration=duration;
    }
    String id(){return id;}
    String title(){return title;}
    long duration(){return duration;}
    int size(){return markers.size();}
    boolean empty(){return markers.isEmpty();}
    long last(){return markers.isEmpty()?-1:markers.get(markers.size()-1);}
    List<Long> values(){return List.copyOf(markers);}
    boolean mark(long time){
        if(time<0||time>duration||markers.size()>=MAX_MARKERS)return false;
        if(!markers.isEmpty()&&time-last()<DEBOUNCE_MS)return false;
        markers.add(time);return true;
    }
    private static String json(String value){
        StringBuilder b=new StringBuilder("\"");
        for(int i=0;i<value.length();i++){
            char ch=value.charAt(i);
            switch(ch){
                case '"'->b.append("\\\"");case '\\'->b.append("\\\\");case '\b'->b.append("\\b");case '\f'->b.append("\\f");case '\n'->b.append("\\n");case '\r'->b.append("\\r");case '\t'->b.append("\\t");
                default->{if(ch<32)b.append(String.format(Locale.ROOT,"\\u%04x",(int)ch));else b.append(ch);}
            }
        }
        return b.append('"').toString();
    }
    String exportJson(){
        return "{\n  \"version\": 1,\n  \"songId\": "+json(id)+",\n  \"title\": "+json(title)+",\n  \"artist\": "+json(artist)+",\n  \"durationMs\": "+duration+",\n  \"markerType\": \"lyric-line-start\",\n  \"timeBase\": \"song-playback-start\",\n  \"markersMs\": "+markers+"\n}\n";
    }
    Path save(Path directory)throws IOException{
        if(empty())throw new IOException("Tap at least one lyric line before saving.");
        Files.createDirectories(directory);
        Path target=directory.resolve(id+".lyric-timings.json");
        if(Files.exists(target,LinkOption.NOFOLLOW_LINKS))target=directory.resolve(id+".lyric-timings-"+System.currentTimeMillis()+"-"+UUID.randomUUID().toString().substring(0,8)+".json");
        Path temp=Files.createTempFile(directory,id+".lyric-timings-",".tmp");
        try{
            Files.writeString(temp,exportJson(),StandardCharsets.UTF_8);
            // Same-directory rename, without REPLACE_EXISTING. A prior export, audio,
            // .lrc or chart remains unchanged even if another save happens concurrently.
            Files.move(temp,target);
            return target;
        }finally{Files.deleteIfExists(temp);}
    }
}
