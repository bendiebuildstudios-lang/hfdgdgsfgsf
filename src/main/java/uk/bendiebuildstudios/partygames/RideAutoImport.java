package uk.bendiebuildstudios.partygames;

import com.google.gson.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/** Shared safe local importer. Auto scans do not fetch recordings and do not
 * overwrite source files or an existing user chart. */
final class RideAutoImport {
    private static final RideAutoImportState STATE=RideAutoImportState.create();
    private static final String RECEIPT="auto-beatsaber-receipts.properties",SOURCE="importSourceFingerprint";
    private static final Gson GSON=new GsonBuilder().setPrettyPrinting().create();
    private static boolean capacityReported;
    record Report(String id,String title,String error,boolean repaired){Report(String id,String title,String error){this(id,title,error,false);}boolean imported(){return id!=null&&!id.isBlank()&&!repaired;}}
    private RideAutoImport(){}
    private static void prepare(Path charts,Path imports)throws IOException{
        if(Files.isSymbolicLink(charts)||Files.isSymbolicLink(imports))throw new IOException("Import folders must not be symbolic links");
        Files.createDirectories(charts);Files.createDirectories(imports);
        if(!Files.isDirectory(charts,LinkOption.NOFOLLOW_LINKS)||!Files.isDirectory(imports,LinkOption.NOFOLLOW_LINKS))throw new IOException("Invalid import folder");
    }
    private static List<Path> localCharts(Path charts)throws IOException{
        try(var files=Files.list(charts)){return files.filter(p->p.getFileName().toString().endsWith(".json")&&!p.getFileName().toString().contains(".lyric-timings")).sorted().limit(101).toList();}
    }
    private static Set<String> reserved(Path charts,Set<String> existing)throws IOException{
        Set<String> result=new HashSet<>(existing);
        try(var files=Files.list(charts)){for(Path p:files.toList()){String n=p.getFileName().toString();if(n.endsWith(".json")&&!n.contains(".lyric-timings"))result.add(n.substring(0,n.length()-5));if(n.endsWith(".ogg"))result.add(n.substring(0,n.length()-4));}}
        return result;
    }
    private static JsonObject readChart(Path p){
        try{if(!Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS)||Files.size(p)>2_000_000)return null;return JsonParser.parseString(Files.readString(p)).getAsJsonObject();}catch(Exception ignored){return null;}
    }
    private static String field(JsonObject j,String key){try{return j.has(key)?j.get(key).getAsString():"";}catch(Exception ignored){return "";}}
    private static String importedSource(List<Path> files,String hash){
        for(Path p:files){JsonObject j=readChart(p);if(j!=null&&hash.equals(field(j,SOURCE))){String id=field(j,"id");if(id.matches("[a-z0-9_-]{1,40}"))return id;}}
        return null;
    }
    private static boolean sameChart(JsonObject a,JsonObject b){
        for(String key:List.of("title","artist","durationMs","charts","lighting"))if(!Objects.equals(a.get(key),b.get(key)))return false;
        return true;
    }
    private static String importedContent(Path charts,List<Path> files,RideBeatSaberImport.Imported incoming){
        if(incoming.suppliedAudio()==null)return null;String hash=RideAutoImportState.bytesHash(incoming.suppliedAudio());
        for(Path file:files){
            JsonObject j=readChart(file);if(j==null||!sameChart(j,incoming.chart()))continue;
            String id=field(j,"id");if(!id.matches("[a-z0-9_-]{1,40}")||!field(j,"audio").equals(RideLocalAudio.PREFIX+id))continue;
            try{Path ogg=charts.resolve(id+".ogg");if(Files.size(ogg)==incoming.suppliedAudio().length&&hash.equals(RideAutoImportState.fileHash(ogg,RideLocalAudio.MAX_BYTES)))return id;}catch(IOException ignored){}
        }return null;
    }
    private static boolean missingCover(Path charts,String id){
        return id!=null&&id.matches("[a-z0-9_-]{1,40}")&&!Files.exists(charts.resolve(id+".cover"),LinkOption.NOFOLLOW_LINKS)&&!Files.exists(charts.resolve(id+".cover.png"),LinkOption.NOFOLLOW_LINKS);
    }
    private static Report repairCover(Path charts,String id,byte[] art){
        if(art==null||!missingCover(charts,id))return null;
        JsonObject chart=readChart(charts.resolve(id+".json"));if(chart==null||!id.equals(field(chart,"id")))return null;
        try{Files.write(charts.resolve(id+".cover"),art,StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE);return new Report(id,field(chart,"title"),null,true);}
        catch(IOException ignored){return null;}
    }
    private static Report repairRetainedCover(Path charts,Path imports,String name,String id){
        if(!missingCover(charts,id)||!Files.isRegularFile(charts.resolve(id+".json"),LinkOption.NOFOLLOW_LINKS))return null;
        try{return repairCover(charts,id,RideBeatSaberImport.suppliedCover(imports,name));}catch(IOException ignored){return null;}
    }
    private static RideBeatSaberImport.Imported write(Path charts,RideBeatSaberImport.Imported result,String hash)throws IOException{
        if(hash!=null)result.chart().addProperty(SOURCE,hash);
        String id=result.id();Path destination=charts.resolve(id+".json"),temp=Files.createTempFile(charts,"ride-import-",".tmp");
        Path recording=charts.resolve(id+".ogg");boolean recordingCreated=false,success=false;
        try{
            if(result.suppliedAudio()!=null){Path a=Files.createTempFile(charts,"ride-audio-",".tmp");try{Files.write(a,result.suppliedAudio());Files.move(a,recording);recordingCreated=true;}finally{Files.deleteIfExists(a);}}
            Files.writeString(temp,GSON.toJson(result.chart()),StandardCharsets.UTF_8);
            // CREATE_NEW semantics: never replace an existing chart or audio file.
            Files.move(temp,destination);success=true;
            if(result.suppliedCover()!=null)try{Files.write(charts.resolve(id+".cover"),result.suppliedCover(),StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE);}catch(IOException ignored){}
        }finally{Files.deleteIfExists(temp);if(recordingCreated&&!success)Files.deleteIfExists(recording);}
        return result;
    }
    /** Explicit manual import preserves chart-only choice and the old new-ID behavior.
     * Its fingerprint receipt prevents auto-importing the same source again. */
    static synchronized RideBeatSaberImport.Imported manual(Path charts,Path imports,String filename,Set<String> existing,boolean withAudio)throws IOException{
        prepare(charts,imports);if(localCharts(charts).size()>=100)throw new IOException("Local song limit reached (100)");
        String name=filename.trim(),hash=null;try{hash=RideAutoImportState.fingerprint(imports,name);}catch(IOException ignored){}
        var result=RideBeatSaberImport.convert(imports,name,reserved(charts,existing),withAudio);
        if(hash!=null&&!hash.equals(RideAutoImportState.fingerprint(imports,name)))throw new IOException("Import source changed while reading; wait until copying finishes");
        write(charts,result,hash);
        if(hash!=null)try{Path file=charts.resolve(RECEIPT);STATE.load(file);STATE.remember(file,hash,"ok:"+result.id());}catch(Exception ignored){}
        return result;
    }
    /** One stable source per idle poll, with every candidate observed first.
     * All disk scanning, hashing, decode and writes occur on the worker. */
    static synchronized Report scan(Path charts,Path imports,Set<String> existing,long now)throws IOException{
        prepare(charts,imports);Path receipt=charts.resolve(RECEIPT);STATE.load(receipt);
        List<String> names=RideAutoImportState.candidates(imports);STATE.retain(names);
        var ready=new LinkedHashMap<String,String>();String firstError=null;
        for(String name:names){
            try{String stamp=RideAutoImportState.stamp(imports,name);if(STATE.stable(name,stamp,now))ready.put(name,stamp);}
            catch(IOException ex){String msg=ex.getMessage()==null?"Invalid source":ex.getMessage();if(STATE.firstBad(name,msg)&&firstError==null)firstError=name+": "+msg;}
        }
        if(firstError!=null)return new Report("","",firstError);
        if(ready.isEmpty())return null;
        List<Path> files=localCharts(charts);
        if(files.size()>=100){if(capacityReported)return null;capacityReported=true;return new Report("","","Local song limit reached (100); sources remain ready for import.");}
        capacityReported=false;
        for(var entry:ready.entrySet()){
            String name=entry.getKey(),stamp=entry.getValue(),hash;
            try{hash=RideAutoImportState.fingerprint(imports,name);if(!stamp.equals(RideAutoImportState.stamp(imports,name)))continue;}
            catch(IOException ex){if(STATE.firstBad(name,ex.getMessage())&&firstError==null)firstError=name+": Could not read complete source";STATE.handled(name);continue;}
            if(STATE.recorded(hash)){STATE.handled(name);var repaired=repairRetainedCover(charts,imports,name,STATE.recordedId(hash));if(repaired!=null)return repaired;continue;}
            String same=importedSource(files,hash);
            if(same!=null){try{STATE.remember(receipt,hash,"ok:"+same);}catch(IOException ignored){}STATE.handled(name);var repaired=repairRetainedCover(charts,imports,name,same);if(repaired!=null)return repaired;continue;}
            try{
                var result=RideBeatSaberImport.convert(imports,name,reserved(charts,existing),true);
                if(!stamp.equals(RideAutoImportState.stamp(imports,name))||!hash.equals(RideAutoImportState.fingerprint(imports,name)))continue; // changed mid-read: retry only after stable
                same=importedContent(charts,files,result);
                if(same!=null){try{STATE.remember(receipt,hash,"ok:"+same);}catch(IOException ignored){}STATE.handled(name);continue;}
                write(charts,result,hash);
                STATE.handled(name);try{STATE.remember(receipt,hash,"ok:"+result.id());}catch(IOException ignored){}
                return new Report(result.id(),result.title(),null);
            }catch(Exception ex){
                // A source changing during the attempt has no persistent failure receipt.
                try{if(!stamp.equals(RideAutoImportState.stamp(imports,name)))continue;}catch(IOException ignored){continue;}
                STATE.handled(name);try{STATE.remember(receipt,hash,"failed");}catch(IOException ignored){}
                return new Report("","",name+": "+(ex.getMessage()==null?"Invalid map":ex.getMessage()));
            }
        }
        return firstError==null?null:new Report("","",firstError);
    }
}
