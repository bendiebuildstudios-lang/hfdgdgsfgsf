package uk.bendiebuildstudios.partygames;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;

/** Private singleplayer marker-cleanup transaction log. Confirmed entries are only successful
 *  removals. A durable prepared batch survives interruptions but is deliberately NOT restorable:
 *  a process crash cannot prove which world writes occurred before its journal commit. */
final class TowerMarkerCleanupJournal {
    private static final int MAGIC=0x544d4a31,MAX=90_000,BATCH=128;
    record Marker(int x,int y,int z,boolean sea){
        Marker{if(Math.abs((long)x)>30_000_000||Math.abs((long)z)>30_000_000||Math.abs((long)y)>2048)throw new IllegalArgumentException("Invalid marker position");}
        private String key(){return x+","+y+","+z;}
    }
    private final Path file;
    private final String identity;
    private LinkedHashMap<String,Marker> removed=new LinkedHashMap<>(),uncertain=new LinkedHashMap<>();
    private List<Marker> prepared=List.of();
    private TowerMarkerCleanupJournal(Path file,String identity){this.file=file;this.identity=identity;}
    static TowerMarkerCleanupJournal open(Path directory,String exactAnchor) throws IOException{
        String id;
        try{id=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(exactAnchor.getBytes(StandardCharsets.UTF_8)));}
        catch(Exception e){throw new IOException("Cannot identify cleanup anchor",e);}
        var out=new TowerMarkerCleanupJournal(directory.resolve(id+".tmj"),id);
        if(!Files.exists(out.file))return out;
        if(!Files.isRegularFile(out.file)||Files.size(out.file)>3_000_000)throw new IOException("Invalid cleanup journal");
        try(var in=new DataInputStream(new BufferedInputStream(Files.newInputStream(out.file)))){
            if(in.readInt()!=MAGIC||!id.equals(in.readUTF()))throw new IOException("Cleanup journal anchor does not match");
            out.removed=readMap(in,MAX);out.uncertain=readMap(in,MAX);out.prepared=List.copyOf(readMap(in,BATCH).values());
            if(in.read()!=-1)throw new IOException("Trailing cleanup journal data");
        }catch(IllegalArgumentException e){throw new IOException("Invalid cleanup journal marker",e);}
        return out;
    }
    synchronized List<Marker> confirmed(){
        var blocked=new HashSet<>(uncertain.keySet());for(var m:prepared)blocked.add(m.key());
        return removed.values().stream().filter(m->!blocked.contains(m.key())).toList();
    }
    synchronized int unverifiedCount(){var all=new HashSet<>(uncertain.keySet());for(var m:prepared)all.add(m.key());return all.size();}
    private static LinkedHashMap<String,Marker> readMap(DataInputStream in,int max) throws IOException{
        int n=in.readInt();if(n<0||n>max)throw new IOException("Cleanup journal count out of bounds");
        var out=new LinkedHashMap<String,Marker>();
        for(int i=0;i<n;i++){
            var m=new Marker(in.readInt(),in.readInt(),in.readInt(),in.readBoolean());
            if(out.put(m.key(),m)!=null)throw new IOException("Duplicate marker position in cleanup journal");
        }
        return out;
    }
    private static void writeMap(DataOutputStream out,Collection<Marker> markers) throws IOException{
        out.writeInt(markers.size());for(var m:markers){out.writeInt(m.x());out.writeInt(m.y());out.writeInt(m.z());out.writeBoolean(m.sea());}
    }
    private void write(Map<String,Marker> next,Map<String,Marker> unknown,List<Marker> pending) throws IOException{
        if(next.size()>MAX||unknown.size()>MAX||pending.size()>BATCH)throw new IOException("Cleanup journal capacity reached");
        Files.createDirectories(file.getParent());Path temp=Files.createTempFile(file.getParent(),"marker-journal-",".tmp");
        try{
            try(var stream=new FileOutputStream(temp.toFile());var out=new DataOutputStream(new BufferedOutputStream(stream))){
                out.writeInt(MAGIC);out.writeUTF(identity);writeMap(out,next.values());writeMap(out,unknown.values());writeMap(out,pending);out.flush();stream.getFD().sync();
            }
            // Same directory, strict atomic replace. If not supported the cleanup is refused.
            Files.move(temp,file,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
        }finally{try{Files.deleteIfExists(temp);}catch(IOException ignored){}}
        removed=new LinkedHashMap<>(next);uncertain=new LinkedHashMap<>(unknown);prepared=List.copyOf(pending);
    }
    synchronized void prepare(List<Marker> eligible) throws IOException{
        if(eligible.isEmpty()||eligible.size()>BATCH)throw new IOException("Invalid cleanup batch");
        var unknown=new LinkedHashMap<>(uncertain);for(var m:prepared)unknown.put(m.key(),m);
        var prospective=new HashSet<>(removed.keySet());var unique=new HashSet<String>();
        for(var m:eligible){if(!unique.add(m.key()))throw new IOException("Duplicate cleanup target");prospective.add(m.key());}
        if(prospective.size()>MAX)throw new IOException("Cleanup journal is full; restore recorded markers first");
        write(removed,unknown,List.copyOf(eligible));
    }
    synchronized void completeRemoved(List<Marker> successes) throws IOException{
        var allowed=new HashSet<>(prepared);var next=new LinkedHashMap<>(removed);var unknown=new LinkedHashMap<>(uncertain);
        for(var m:successes){if(!allowed.remove(m))throw new IOException("Attempt to record an unprepared marker");next.put(m.key(),m);unknown.remove(m.key());}
        write(next,unknown,List.of());
    }
    synchronized void completeRestored(List<Marker> successes) throws IOException{
        var next=new LinkedHashMap<>(removed);
        for(var m:successes){if(!m.equals(next.get(m.key())))throw new IOException("Attempt to restore an unrecorded marker");next.remove(m.key());}
        write(next,uncertain,prepared);
    }
}
