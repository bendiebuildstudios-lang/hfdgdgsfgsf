package uk.bendiebuildstudios.partygames;

import com.google.gson.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import javax.imageio.ImageIO;

/** Chart-only import of one user-provided Beat Saber map. Never extracts ZIP entries or reads audio. */
final class RideBeatSaberImport {
    private static final int MAX_JSON=2_000_000, MAX_ENTRIES=2048, MAX_NOTES=50_000;
    private static final int MAX_LIGHT_EVENTS=5000,MAX_TOTAL_LIGHT_EVENTS=12000,MAX_SOURCE_LIGHT_EVENTS=50000;
    private static final long MAX_ZIP=512L*1024*1024;
    private static final Set<String> DIFFICULTIES=Set.of("easy","normal","hard","expert","expertplus");
    record Imported(String id,String title,JsonObject chart,int difficulties,int notes,byte[] suppliedAudio,byte[] suppliedCover){}
    private record Tempo(double beat,double bpm){}
    private interface Source extends AutoCloseable {
        Set<String> names();
        byte[] read(String name,int limit)throws IOException;
        default byte[] read(String name)throws IOException{return read(name,MAX_JSON);}
        default void close()throws IOException {}
    }
    private RideBeatSaberImport(){}
    static List<String> candidates(Path folder){
        try(var stream=Files.list(folder)){
            return stream.filter(p->!Files.isSymbolicLink(p)&&(Files.isDirectory(p,LinkOption.NOFOLLOW_LINKS)||Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS)&&p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".zip"))).map(p->p.getFileName().toString()).sorted().limit(80).toList();
        }catch(IOException ex){return List.of();}
    }
    private static String safePath(String raw)throws IOException{
        if(raw==null||raw.isBlank()||raw.length()>240||raw.indexOf('\\')>=0||raw.startsWith("/")||raw.contains(":")||raw.chars().anyMatch(c->c<32))throw new IOException("Invalid archive path");
        for(String part:raw.split("/",-1))if(part.isEmpty()||part.equals(".")||part.equals(".."))throw new IOException("Unsafe archive path");
        return raw;
    }
    private static byte[] bounded(InputStream in,int limit)throws IOException{
        byte[] data=in.readNBytes(limit+1);if(data.length>limit)throw new IOException("File exceeds import size limit");return data;
    }
    private static Source zip(Path file)throws IOException{
        if(Files.size(file)>MAX_ZIP)throw new IOException("ZIP exceeds 512 MB");
        ZipFile zip=new ZipFile(file.toFile(),StandardCharsets.UTF_8);
        try{
            Map<String,ZipEntry> entries=new LinkedHashMap<>();int n=0;
            for(var e=zip.entries();e.hasMoreElements();){ZipEntry entry=e.nextElement();if(++n>MAX_ENTRIES)throw new IOException("Too many ZIP entries");
                String name=entry.getName();if(entry.isDirectory()&&name.endsWith("/"))name=name.substring(0,name.length()-1);
                name=safePath(name);
                if(!entry.isDirectory()&&entries.putIfAbsent(name,entry)!=null)throw new IOException("Duplicate ZIP entry");
            }
            return new Source(){public Set<String> names(){return entries.keySet();}
                public byte[] read(String name,int limit)throws IOException{ZipEntry entry=entries.get(name);if(entry==null)throw new IOException("Missing chart "+name);if(entry.getSize()>limit)throw new IOException("File exceeds import size limit");try(var in=zip.getInputStream(entry)){return bounded(in,limit);}}
                public void close()throws IOException{zip.close();}};
        }catch(IOException|RuntimeException ex){zip.close();throw ex;}
    }
    private static Source directory(Path folder)throws IOException{
        Map<String,Path> files=new LinkedHashMap<>();
        try(var paths=Files.walk(folder,8)){
            int n=0;for(Path p:(Iterable<Path>)paths::iterator){if(++n>MAX_ENTRIES)throw new IOException("Too many folder entries");if(Files.isSymbolicLink(p))throw new IOException("Symlinks are not accepted");
                if(Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS))files.put(safePath(folder.relativize(p).toString().replace(File.separatorChar,'/')),p);
            }
        }
        return new Source(){public Set<String> names(){return files.keySet();}
            public byte[] read(String name,int limit)throws IOException{Path p=files.get(name);if(p==null||!Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS)||!p.toRealPath().startsWith(folder.toRealPath()))throw new IOException("Missing or unsafe chart "+name);
                if(Files.size(p)>limit)throw new IOException("File exceeds import size limit");try(var in=Files.newInputStream(p,LinkOption.NOFOLLOW_LINKS)){return bounded(in,limit);}}};
    }
    private static JsonObject json(Source src,String name)throws IOException{
        try{return JsonParser.parseString(new String(src.read(name),StandardCharsets.UTF_8).replaceFirst("^\\uFEFF","")).getAsJsonObject();}catch(RuntimeException ex){throw new IOException("Invalid JSON in "+name,ex);}
    }
    private static String string(JsonObject obj,String key,String fallback){return obj.has(key)&&!obj.get(key).isJsonNull()?obj.get(key).getAsString():fallback;}
    private static double number(JsonObject obj,String key,double fallback)throws IOException{
        double v=obj.has(key)&&!obj.get(key).isJsonNull()?obj.get(key).getAsDouble():fallback;if(!Double.isFinite(v))throw new IOException("Non-finite "+key);return v;
    }
    private static JsonArray array(JsonObject o,String k){return o.has(k)&&o.get(k).isJsonArray()?o.getAsJsonArray(k):new JsonArray();}
    private static String member(Source src,String prefix,String raw)throws IOException{
        String path=prefix+safePath(raw);if(src.names().contains(path))return path;
        var match=src.names().stream().filter(n->n.equalsIgnoreCase(path)).toList();if(match.size()!=1)throw new IOException("Missing or ambiguous chart "+raw);return match.get(0);
    }
    private static List<Tempo> tempos(JsonObject map,double initial)throws IOException{
        if(initial<20||initial>500)throw new IOException("Invalid BPM");
        List<Tempo> out=new ArrayList<>();out.add(new Tempo(0,initial));
        for(JsonElement e:array(map,"bpmEvents")){JsonObject o=e.getAsJsonObject();out.add(new Tempo(number(o,"b",-1),number(o,"m",-1)));}
        if(!array(map,"_BPMChanges").isEmpty()||map.has("_customData")&&map.get("_customData").isJsonObject()&&!array(map.getAsJsonObject("_customData"),"_BPMChanges").isEmpty())throw new IOException("Legacy custom BPM changes are not supported");
        if(out.size()>4096)throw new IOException("Too many BPM changes");
        for(Tempo t:out)if(t.beat()<0||t.beat()>10000||t.bpm()<20||t.bpm()>500)throw new IOException("Invalid BPM event");
        out.sort(Comparator.comparingDouble(Tempo::beat));return out;
    }
    private static long ms(double beat,List<Tempo> tempo)throws IOException{
        if(beat<0||beat>10000)throw new IOException("Invalid note beat");
        double prev=0,bpm=tempo.get(0).bpm(),time=0;
        for(Tempo t:tempo){if(t.beat()>beat)break;time+=(t.beat()-prev)*60000/bpm;prev=t.beat();bpm=t.bpm();}
        long result=Math.round(time+(beat-prev)*60000/bpm);if(result<0||result>597500)throw new IOException("Chart extends beyond 10 minutes");return result;
    }
    private static List<RhythmEngine.Note> notes(JsonObject map,double bpm,String difficulty)throws IOException{
        String version=string(map,"version",string(map,"_version",""));
        boolean v2=map.has("_notes"),v3=map.has("colorNotes");
        if(version.startsWith("4")||(!v2&&!v3))throw new IOException("Only Beat Saber v2/v3 note charts are supported (v4 not yet supported)");
        List<Tempo> tempo=tempos(map,bpm);JsonArray input=array(map,v2?"_notes":"colorNotes");if(input.size()>MAX_NOTES)throw new IOException("Too many source notes");
        ArrayList<RhythmEngine.Note> raw=new ArrayList<>();
        for(JsonElement e:input){JsonObject n=e.getAsJsonObject();double rawColor=number(n,v2?"_type":"c",-1);int color=rawColor==0?0:rawColor==1?1:-1;
            if(color!=0&&color!=1)continue;long time=ms(number(n,v2?"_time":"b",-1),tempo);raw.add(new RhythmEngine.Note(time,color));}
        raw.sort(Comparator.comparingLong(RhythmEngine.Note::ms).thenComparingInt(RhythmEngine.Note::lane));
        long[] last={-1000,-1000};long previous=-1000;long gap=switch(difficulty){case "easy"->650;case "normal"->210;case "hard"->180;case "expert"->160;default->150;};
        ArrayList<RhythmEngine.Note> result=new ArrayList<>();for(var n:raw){if(n.ms()-last[n.lane()]<gap||difficulty.equals("easy")&&n.ms()-previous<550)continue;
            result.add(n);last[n.lane()]=n.ms();previous=n.ms();if(result.size()>5000)throw new IOException("Difficulty exceeds 5000 playable hits");}
        return result;
    }
    /** Standard v2/v3 basic light groups only. Unsupported/custom events never become invented lights. */
    private static List<RhythmRideEffects.LightEvent> lighting(JsonObject map,double bpm)throws IOException{
        boolean v2=map.has("_notes");List<Tempo> tempo=tempos(map,bpm);
        JsonArray source=array(map,v2?"_events":"basicBeatmapEvents");
        var result=new ArrayList<RhythmRideEffects.LightEvent>();
        int inspected=0;
        for(var item:source){
            if(++inspected>MAX_SOURCE_LIGHT_EVENTS)break;
            try{
                if(!item.isJsonObject())continue;var event=item.getAsJsonObject();
                double group=number(event,v2?"_type":"et",-1),value=number(event,v2?"_value":"i",-1);
                if(group!=(int)group||value!=(int)value||group<0||group>4||value<0||value>12)continue;
                double brightness=number(event,v2?"_floatValue":"f",1);
                if(brightness<0)continue;
                long time=ms(number(event,v2?"_time":"b",-1),tempo);
                result.add(new RhythmRideEffects.LightEvent(time,(int)group,(int)value,Math.min(1,brightness)));
            }catch(IOException|RuntimeException ignored){/* Optional malformed event: retain valid chart notes. */}
        }
        result.sort(Comparator.comparingLong(RhythmRideEffects.LightEvent::ms));
        return result;
    }
    private static JsonObject lightJson(RhythmRideEffects.LightEvent e){
        var j=new JsonObject();j.addProperty("ms",e.ms());j.addProperty("type",e.group());j.addProperty("value",e.value());j.addProperty("brightness",e.brightness());return j;
    }
    /** Decode the optional normalized authored-light schema. Missing/invalid data preserves note-pulse fallback. */
    static RhythmRideEffects.Timeline lightingTimeline(JsonObject song,String difficulty,long duration){
        try{
            if(song==null||!song.has("lighting")||!song.get("lighting").isJsonObject())return null;
            JsonArray list=array(song.getAsJsonObject("lighting"),difficulty);
            if(list.isEmpty()||list.size()>MAX_LIGHT_EVENTS)return null;
            var events=new ArrayList<RhythmRideEffects.LightEvent>();
            for(var item:list){
                try{
                    if(!item.isJsonObject())continue;var e=item.getAsJsonObject();
                    double time=number(e,"ms",-1),group=number(e,"type",-1),value=number(e,"value",-1),brightness=number(e,"brightness",1);
                    if(time!=(long)time||group!=(int)group||value!=(int)value||time<0||time>duration||group<0||group>4||value<0||value>12||brightness<0)continue;
                    events.add(new RhythmRideEffects.LightEvent((long)time,(int)group,(int)value,Math.min(1,brightness)));
                }catch(IOException|RuntimeException ignored){}
            }
            return events.isEmpty()?null:RhythmRideEffects.Timeline.authored(events);
        }catch(RuntimeException ignored){return null;}
    }
    /** A cover is only accepted from the same supplied local map. Metadata
     * wins; conventional cover filenames are a narrow, deterministic fallback. */
    private static byte[] cover(Source src,String prefix,JsonObject info){
        LinkedHashSet<String> candidates=new LinkedHashSet<>();
        for(String key:List.of("_coverImageFilename","coverImageFilename"))try{
            String name=string(info,key,"").strip();if(!name.isBlank())candidates.add(member(src,prefix,name));
        }catch(IOException|RuntimeException ignored){}
        for(String name:List.of("cover.png","cover.jpg","cover.jpeg"))try{candidates.add(member(src,prefix,name));}catch(IOException ignored){}
        for(String name:candidates)try{byte[] art=src.read(name,2_000_000);if(validCover(art))return art;}catch(IOException|RuntimeException ignored){}
        return null;
    }
    private static boolean validCover(byte[] art){
        if(art==null||art.length<8||art.length>2_000_000)return false;
        boolean png=art[0]==(byte)0x89&&art[1]==0x50&&art[2]==0x4e&&art[3]==0x47&&art[4]==0x0d&&art[5]==0x0a&&art[6]==0x1a&&art[7]==0x0a;
        boolean jpeg=art[0]==(byte)0xff&&art[1]==(byte)0xd8&&art[2]==(byte)0xff;
        if(!png&&!jpeg)return false;
        try(var stream=ImageIO.createImageInputStream(new ByteArrayInputStream(art))){
            if(stream==null)return false;var readers=ImageIO.getImageReaders(stream);if(!readers.hasNext())return false;
            var reader=readers.next();try{reader.setInput(stream,true,true);int w=reader.getWidth(0),h=reader.getHeight(0);
                if(w<1||h<1||w>4096||h>4096||(long)w*h>8_000_000)return false;
                return reader.read(0)!=null;
            }finally{reader.dispose();}
        }catch(IOException|RuntimeException ignored){return false;}
    }
    static byte[] suppliedCover(Path inputFolder,String filename)throws IOException{
        String name=safePath(filename.trim());if(name.contains("/"))throw new IOException("Choose a ZIP or folder directly inside imports");
        Path path=inputFolder.resolve(name);if(Files.isSymbolicLink(inputFolder)||Files.isSymbolicLink(path)||!Files.exists(path,LinkOption.NOFOLLOW_LINKS))throw new IOException("Invalid import source");
        try(Source src=Files.isDirectory(path,LinkOption.NOFOLLOW_LINKS)?directory(path):name.toLowerCase(Locale.ROOT).endsWith(".zip")&&Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS)?zip(path):null){
            if(src==null)return null;
            var infos=src.names().stream().filter(n->n.substring(n.lastIndexOf('/')+1).equalsIgnoreCase("info.dat")).toList();if(infos.size()!=1)return null;
            String infoName=infos.get(0),prefix=infoName.substring(0,infoName.lastIndexOf('/')+1);return cover(src,prefix,json(src,infoName));
        }
    }
    static Imported convert(Path inputFolder,String filename,Set<String> existing)throws IOException{return convert(inputFolder,filename,existing,false);}
    static Imported convert(Path inputFolder,String filename,Set<String> existing,boolean withAudio)throws IOException{
        String name=safePath(filename.trim());if(name.contains("/"))throw new IOException("Choose a ZIP or folder directly inside the imports folder");
        Path path=inputFolder.resolve(name);if(Files.isSymbolicLink(path)||!Files.exists(path,LinkOption.NOFOLLOW_LINKS))throw new IOException("Import file not found: "+name);
        try(Source src=Files.isDirectory(path,LinkOption.NOFOLLOW_LINKS)?directory(path):name.toLowerCase(Locale.ROOT).endsWith(".zip")&&Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS)?zip(path):null){
            if(src==null)throw new IOException("Use a Beat Saber ZIP or extracted folder");
            List<String> infos=src.names().stream().filter(n->n.substring(n.lastIndexOf('/')+1).equalsIgnoreCase("info.dat")).toList();
            if(infos.size()!=1)throw new IOException("Expected exactly one Info.dat; import one song at a time");
            String infoName=infos.get(0),prefix=infoName.substring(0,infoName.lastIndexOf('/')+1);JsonObject info=json(src,infoName);
            if(string(info,"version",string(info,"_version","")).startsWith("4"))throw new IOException("Beat Saber v4 Info.dat is not supported yet");
            String title=string(info,"_songName","").strip(),artist=string(info,"_songAuthorName","").strip();
            if(title.isBlank()||title.length()>80||artist.length()>100)throw new IOException("Invalid song title/artist");
            double bpm=number(info,"_beatsPerMinute",-1);if(bpm<20||bpm>500)throw new IOException("Missing or invalid BPM");
            JsonArray standard=null;
            for(JsonElement e:array(info,"_difficultyBeatmapSets")){JsonObject set=e.getAsJsonObject();if(string(set,"_beatmapCharacteristicName","").equalsIgnoreCase("Standard")){standard=array(set,"_difficultyBeatmaps");break;}}
            if(standard==null||standard.isEmpty())throw new IOException("No Standard Beat Saber difficulty set found");
            JsonObject charts=new JsonObject(),lights=new JsonObject();long end=0,lightEnd=0;int count=0,lightCount=0;boolean lightsTruncated=false;
            for(JsonElement e:standard){JsonObject d=e.getAsJsonObject();String key=string(d,"_difficulty","").toLowerCase(Locale.ROOT);
                if(!DIFFICULTIES.contains(key)||charts.has(key))continue;
                String chartName=member(src,prefix,string(d,"_beatmapFilename",""));
                if(!chartName.toLowerCase(Locale.ROOT).endsWith(".dat")&&!chartName.toLowerCase(Locale.ROOT).endsWith(".json"))throw new IOException("Expected a chart JSON file");
                JsonObject beatmap=json(src,chartName);var list=notes(beatmap,bpm,key);if(list.isEmpty())continue;
                JsonArray entries=new JsonArray();for(var n:list){JsonObject note=new JsonObject();note.addProperty("ms",n.ms());note.addProperty("side",n.lane());entries.add(note);end=Math.max(end,n.ms());}
                charts.add(key,entries);count+=list.size();
                var authored=lighting(beatmap,bpm);int keep=Math.min(authored.size(),Math.min(MAX_LIGHT_EVENTS,MAX_TOTAL_LIGHT_EVENTS-lightCount));
                if(keep<authored.size())lightsTruncated=true;
                if(keep>0){JsonArray events=new JsonArray();for(int i=0;i<keep;i++){var event=authored.get(i);events.add(lightJson(event));lightEnd=Math.max(lightEnd,event.ms());}lights.add(key,events);lightCount+=keep;}
            }
            if(charts.isEmpty())throw new IOException("No playable red/blue notes");
            long duration=Math.max(Math.max(1000,end+2500),lightEnd);double supplied=number(info,"_songDuration",0);if(supplied>0&&supplied<=600&&supplied*1000>=end)duration=Math.max(duration,Math.round(supplied*1000));
            String slug=title.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+","_").replaceAll("^_+|_+$","");if(slug.isBlank())slug="song";
            slug="import_"+slug.substring(0,Math.min(24,slug.length()));String id=slug;for(int i=2;existing.contains(id);i++)id=slug+"_"+i;
            byte[] audio=null;if(withAudio){String audioName=member(src,prefix,string(info,"_songFilename",""));String ext=audioName.toLowerCase(Locale.ROOT);if(!ext.endsWith(".ogg")&&!ext.endsWith(".egg"))throw new IOException("Optional audio must be a local Ogg/Vorbis .ogg or .egg");audio=src.read(audioName,RideLocalAudio.MAX_BYTES);long actual=RideLocalAudio.duration(audio);if(actual<end)throw new IOException("Supplied audio ends before the last playable hit");duration=actual;}
            JsonObject output=new JsonObject();output.addProperty("id",id);output.addProperty("title",title);output.addProperty("artist",artist);output.addProperty("audio",withAudio?RideLocalAudio.PREFIX+id:"");output.addProperty("durationMs",duration);output.add("charts",charts);
            if(!lights.isEmpty()){output.add("lighting",lights);output.addProperty("lightingSource","beatsaber_basic_events");if(lightsTruncated)output.addProperty("lightingTruncated",true);}
            byte[] cover=cover(src,prefix,info);
            return new Imported(id,title,output,charts.size(),count,audio,cover);
        }catch(IllegalArgumentException|IllegalStateException ex){throw new IOException("Invalid map metadata or note data",ex);}
    }
}
