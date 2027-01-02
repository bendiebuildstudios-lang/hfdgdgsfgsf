package uk.bendiebuildstudios.partygames;

import com.google.gson.*;
import java.io.*;
import java.net.URI;
import javax.net.ssl.HttpsURLConnection;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;

/** Explicit user-triggered, chart-only sync. No remote audio, lyrics or arbitrary URLs. */
final class RideSongLibrary {
    static final int MAX_CHART=2_000_000,MAX_INDEX=64_000,MAX_SONGS=40,MAX_TOTAL=12_000_000;
    private static final String BASE="https://raw.githubusercontent.com/bendiebuildstudios-lang/hfdgdgsfgsf/main/ride-library/";
    private static final String CACHE="library-cache";
    private static final Gson GSON=new GsonBuilder().setPrettyPrinting().create();
    private static final Set<String> DIFFICULTIES=Set.of("easy","normal","hard","expert","expertplus");
    private RideSongLibrary(){}
    record Entry(String id,String chartSha256,String audioSha256,int shopPrice){Entry(String id,String chartSha256,String audioSha256){this(id,chartSha256,audioSha256,0);}}
    record Result(int count){}
    static boolean validId(String id){return id!=null&&id.matches("[a-z0-9_-]{1,40}");}
    static boolean validHash(String hash){return hash!=null&&hash.matches("[a-f0-9]{64}");}
    static String sha(byte[] bytes)throws IOException{
        try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));}
        catch(Exception e){throw new IOException("SHA-256 unavailable",e);}
    }
    private static JsonObject object(byte[] bytes)throws IOException{
        try{return JsonParser.parseString(new String(bytes,StandardCharsets.UTF_8)).getAsJsonObject();}catch(RuntimeException e){throw new IOException("Malformed library JSON");}
    }
    static List<Entry> parseIndex(byte[] bytes)throws IOException{
        if(bytes.length>MAX_INDEX)throw new IOException("Library catalog too large");
        try{
            JsonObject root=object(bytes);if(root.get("version").getAsInt()!=1)throw new IOException("Unsupported library version");
            JsonArray array=root.getAsJsonArray("charts");if(array==null||array.size()>MAX_SONGS)throw new IOException("Too many library charts");
            List<Entry> out=new ArrayList<>();Set<String> unique=new HashSet<>();
            for(var element:array){JsonObject e=element.getAsJsonObject();String id=e.get("id").getAsString(),hash=e.get("chartSha256").getAsString();
                if(!e.has("authorized")||!e.get("authorized").isJsonPrimitive()||!e.get("authorized").getAsJsonPrimitive().isBoolean()||!e.get("authorized").getAsBoolean())throw new IOException("Chart permission missing");
                String audio=e.has("localAudioSha256")?e.get("localAudioSha256").getAsString():"";
                if(!validId(id)||!unique.add(id)||!validHash(hash)||(!audio.isEmpty()&&!validHash(audio)))throw new IOException("Invalid or duplicate library entry");
                int price=e.has("shopPrice")?e.get("shopPrice").getAsInt():0;if(price<0||price>100000)throw new IOException("Invalid shop price");
                out.add(new Entry(id,hash,audio,price));
            }return List.copyOf(out);
        }catch(RuntimeException ex){throw new IOException("Malformed library catalog");}
    }
    static JsonObject validateChart(byte[] bytes,Entry e)throws IOException{
        if(bytes.length>MAX_CHART||!sha(bytes).equals(e.chartSha256()))throw new IOException("Chart hash or size mismatch: "+e.id());
        try{
            JsonObject j=object(bytes);String id=j.get("id").getAsString(),title=j.get("title").getAsString(),artist=j.has("artist")?j.get("artist").getAsString():"";
            long duration=j.get("durationMs").getAsLong();if(!id.equals(e.id())||title.isBlank()||title.length()>80||artist.length()>100||duration<1000||duration>600000)throw new IOException("Invalid chart metadata");
            // Allow only gameplay timing data. Reject embedded audio, text/lyrics, URLs and unknown fields.
            if(!Set.of("id","title","artist","durationMs","charts","recordedDifficulties","audio").containsAll(j.keySet())||j.has("audio")&&!j.get("audio").getAsString().isBlank())throw new IOException("Library entries must be chart-only");
            JsonObject variants=j.getAsJsonObject("charts");if(variants==null||variants.size()<1||!DIFFICULTIES.containsAll(variants.keySet()))throw new IOException("Invalid chart difficulties");
            for(var row:variants.entrySet()){
                JsonArray notes=row.getValue().getAsJsonArray();if(notes.size()>5000)throw new IOException("Too many notes");
                for(var n:notes){JsonObject note=n.getAsJsonObject();if(!note.keySet().equals(Set.of("ms","side")))throw new IOException("Invalid notes");
                    long ms=note.get("ms").getAsLong();int side=note.get("side").getAsInt();if(ms<0||ms>duration||side<0||side>1)throw new IOException("Invalid note");}
            }
            if(j.has("recordedDifficulties")){JsonArray ds=j.getAsJsonArray("recordedDifficulties");if(ds.size()>5)throw new IOException("Invalid recorded difficulties");for(var d:ds)if(!DIFFICULTIES.contains(d.getAsString()))throw new IOException("Invalid recorded difficulty");}
            j.addProperty("audio","");return j;
        }catch(RuntimeException ex){throw new IOException("Malformed chart: "+e.id());}
    }
    private static byte[] read(Path p,int cap)throws IOException{
        if(!Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS)||Files.size(p)>cap)throw new IOException("Invalid local library file");
        try(var in=Files.newInputStream(p,LinkOption.NOFOLLOW_LINKS)){byte[] b=in.readNBytes(cap+1);if(b.length>cap)throw new IOException("Library file too large");return b;}
    }
    private static byte[] fetch(String relative,int cap)throws IOException,InterruptedException{
        HttpsURLConnection connection=(HttpsURLConnection)URI.create(BASE+relative).toURL().openConnection();
        connection.setConnectTimeout(8000);connection.setReadTimeout(8000);connection.setInstanceFollowRedirects(false);
        long deadline=System.nanoTime()+20_000_000_000L;
        try{
            int status=connection.getResponseCode();if(status!=200)throw new IOException("Library unavailable (HTTP "+status+")");
            if(connection.getContentLengthLong()>cap)throw new IOException("Library response too large");
            try(var in=connection.getInputStream();var out=new ByteArrayOutputStream()){
                byte[] buffer=new byte[8192];int n;
                while((n=in.read(buffer))!=-1){if(System.nanoTime()>deadline||out.size()+n>cap)throw new IOException("Library response timed out or too large");out.write(buffer,0,n);}
                return out.toByteArray();
            }
        }finally{connection.disconnect();}
    }
    private static Path cache(Path root)throws IOException{
        if(Files.isSymbolicLink(root))throw new IOException("Chart folder cannot be a symlink");
        Files.createDirectories(root);Path cache=root.resolve(CACHE);if(Files.isSymbolicLink(cache))throw new IOException("Library cache cannot be a symlink");
        Files.createDirectories(cache);return cache;
    }
    private static void write(Path target,byte[] b)throws IOException{
        Path tmp=Files.createTempFile(target.getParent(),"library-",".tmp");
        try{Files.write(tmp,b);try{Files.move(tmp,target,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}
            catch(AtomicMoveNotSupportedException ex){Files.move(tmp,target,StandardCopyOption.REPLACE_EXISTING);}}
        finally{Files.deleteIfExists(tmp);}
    }
    static Result sync(Path root)throws Exception{
        // No user chart writes: files are content-addressed under a separate cache.
        byte[] manifest=fetch("catalog.json",MAX_INDEX);List<Entry> entries=parseIndex(manifest);Path cache=cache(root);int total=0;
        Map<Path,byte[]> pending=new LinkedHashMap<>();
        for(Entry e:entries){
            Path file=cache.resolve(e.chartSha256()+".json");byte[] bytes;
            try{bytes=read(file,MAX_CHART);validateChart(bytes,e);}catch(IOException ex){bytes=fetch("charts/"+e.id()+".json",MAX_CHART);validateChart(bytes,e);pending.put(file,bytes);}
            total+=bytes.length;if(total>MAX_TOTAL)throw new IOException("Library size limit exceeded");
        }
        // Publish manifest last; failed sync keeps prior index available and does not alter local files.
        List<Path> created=new ArrayList<>();
        try{for(var chart:pending.entrySet()){boolean existed=Files.exists(chart.getKey(),LinkOption.NOFOLLOW_LINKS);write(chart.getKey(),chart.getValue());if(!existed)created.add(chart.getKey());}write(cache.resolve("catalog.json"),manifest);}
        catch(IOException ex){for(Path p:created)try{Files.deleteIfExists(p);}catch(IOException ignored){}throw ex;}
        // Cache is dedicated to this library only; remove previous unreferenced content-addressed charts.
        Set<String> keep=new HashSet<>();for(Entry e:entries)keep.add(e.chartSha256()+".json");
        try(var files=Files.list(cache)){for(Path p:files.toList()){String n=p.getFileName().toString();if(n.matches("[a-f0-9]{64}\\.json")&&!keep.contains(n))Files.deleteIfExists(p);}}catch(IOException ignored){}
        return new Result(entries.size());
    }
    static List<JsonObject> load(Path root){
        if(Files.isSymbolicLink(root))return List.of();Path cache=root.resolve(CACHE);if(Files.isSymbolicLink(cache))return List.of();
        try{
            List<Entry> entries=parseIndex(read(cache.resolve("catalog.json"),MAX_INDEX));List<JsonObject> charts=new ArrayList<>();int total=0;
            for(Entry e:entries)try{
                byte[] bytes=read(cache.resolve(e.chartSha256()+".json"),MAX_CHART);total+=bytes.length;if(total>MAX_TOTAL)break;
                JsonObject chart=validateChart(bytes,e);
                // Audio is never fetched. An exact user-supplied local Ogg must match the optional manifest hash.
                if(!e.audioSha256().isBlank())try{if(sha(read(root.resolve(e.id()+".ogg"),40*1024*1024)).equals(e.audioSha256()))chart.addProperty("audio","local_ride/"+e.id());}catch(IOException ignored){}
                if(e.shopPrice()>0)chart.addProperty("libraryShopPrice",e.shopPrice());charts.add(chart);
            }catch(IOException ignored){}
            return List.copyOf(charts);
        }catch(IOException ignored){return List.of();}
    }
}
