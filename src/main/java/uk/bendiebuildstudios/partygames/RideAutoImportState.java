package uk.bendiebuildstudios.partygames;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.MessageDigest;
import java.util.*;

/** Bounded local source observation and durable content receipts. No extraction
 * or network. A partially copied source must stay unchanged for two scans. */
final class RideAutoImportState {
    static final long MAX_BYTES=512L*1024*1024,STABLE_MS=1800;
    static final int MAX_ENTRIES=2048,MAX_RECEIPTS=2000;
    private record FilePart(Path path,String name,long size,long modified,String identity){}
    private record Snapshot(boolean folder,List<FilePart> files){}
    private record Seen(String stamp,long since,boolean handled){}
    private final Map<String,Seen> seen=new HashMap<>();
    private final Map<String,String> bad=new HashMap<>();
    private final Properties receipts=new Properties();
    private boolean loaded;
    private RideAutoImportState(){}
    static RideAutoImportState create(){return new RideAutoImportState();}
    static List<String> candidates(Path dir)throws IOException{
        if(!Files.isDirectory(dir,LinkOption.NOFOLLOW_LINKS)||Files.isSymbolicLink(dir))return List.of();
        try(var paths=Files.list(dir)){return paths.filter(p->!Files.isSymbolicLink(p)&&(Files.isDirectory(p,LinkOption.NOFOLLOW_LINKS)||Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS)&&p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".zip"))).map(p->p.getFileName().toString()).sorted().limit(80).toList();}
    }
    static boolean validName(String name){return name!=null&&!name.isBlank()&&name.length()<=240&&!name.equals(".")&&!name.equals("..")&&!name.contains("/")&&!name.contains("\\")&&!name.contains(":")&&name.chars().noneMatch(c->c<32);}
    private static Path source(Path dir,String name)throws IOException{if(!validName(name)||Files.isSymbolicLink(dir))throw new IOException("Invalid local import path");Path p=dir.resolve(name);if(Files.isSymbolicLink(p))throw new IOException("Symlinks are not accepted");return p;}
    private static FilePart part(Path path,String name)throws IOException{
        BasicFileAttributes a=Files.readAttributes(path,BasicFileAttributes.class,LinkOption.NOFOLLOW_LINKS);
        if(!a.isRegularFile())throw new IOException("Source is not a regular file");
        return new FilePart(path,name,a.size(),a.lastModifiedTime().toMillis(),Objects.toString(a.fileKey(),"")+":"+a.creationTime().toMillis());
    }
    private static Snapshot snapshot(Path dir,String name)throws IOException{
        Path p=source(dir,name);boolean folder=Files.isDirectory(p,LinkOption.NOFOLLOW_LINKS);List<FilePart> list=new ArrayList<>();
        if(folder){try(var paths=Files.walk(p,8)){int count=0;long total=0;
            for(Path file:(Iterable<Path>)paths::iterator){
                if(++count>MAX_ENTRIES)throw new IOException("Too many folder entries");
                if(Files.isSymbolicLink(file))throw new IOException("Symlinks are not accepted");
                if(Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS)){String rel=p.relativize(file).toString().replace(File.separatorChar,'/');FilePart item=part(file,rel);total+=item.size();if(total>MAX_BYTES)throw new IOException("Folder exceeds 512 MB");list.add(item);}
            }
        }}else{
            if(!Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS)||!name.toLowerCase(Locale.ROOT).endsWith(".zip"))throw new IOException("Expected ZIP or extracted folder");
            FilePart item=part(p,"");if(item.size()>MAX_BYTES)throw new IOException("ZIP exceeds 512 MB");
            list.add(item);
        }
        list.sort(Comparator.comparing(FilePart::name));return new Snapshot(folder,List.copyOf(list));
    }
    private static MessageDigest digest(){try{return MessageDigest.getInstance("SHA-256");}catch(java.security.NoSuchAlgorithmException e){throw new IllegalStateException(e);}}
    private static void add(MessageDigest d,String s){d.update(s.getBytes(StandardCharsets.UTF_8));d.update((byte)0);}
    static boolean validFingerprint(String s){return s!=null&&s.matches("[a-f0-9]{64}");}
    static String stamp(Path dir,String name)throws IOException{
        var snap=snapshot(dir,name);MessageDigest d=digest();add(d,snap.folder()?"folder":"zip");
        for(var part:snap.files()){add(d,part.name());add(d,Long.toString(part.size()));add(d,Long.toString(part.modified()));add(d,part.identity());}
        return HexFormat.of().formatHex(d.digest());
    }
    static String fingerprint(Path dir,String name)throws IOException{
        var snap=snapshot(dir,name);MessageDigest d=digest();add(d,snap.folder()?"folder":"zip");
        byte[] buffer=new byte[64*1024];
        for(var part:snap.files()){
            add(d,part.name());add(d,Long.toString(part.size()));long read=0;
            try(InputStream in=Files.newInputStream(part.path(),LinkOption.NOFOLLOW_LINKS)){for(int n;(n=in.read(buffer))>0;){read+=n;if(read>part.size())throw new IOException("Source is changing");d.update(buffer,0,n);}}
            if(read!=part.size()||Files.isSymbolicLink(part.path())||Files.getLastModifiedTime(part.path(),LinkOption.NOFOLLOW_LINKS).toMillis()!=part.modified())throw new IOException("Source is changing");
        }
        return HexFormat.of().formatHex(d.digest());
    }
    static String bytesHash(byte[] bytes){return HexFormat.of().formatHex(digest().digest(bytes));}
    static String fileHash(Path file,long max)throws IOException{
        if(!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS)||Files.size(file)>max)throw new IOException("Unsafe audio file");
        var d=digest();byte[] buf=new byte[65536];long total=0;
        try(var in=Files.newInputStream(file,LinkOption.NOFOLLOW_LINKS)){for(int n;(n=in.read(buf))>0;){total+=n;if(total>max)throw new IOException("Audio too large");d.update(buf,0,n);}}return HexFormat.of().formatHex(d.digest());
    }
    void retain(Collection<String> names){seen.keySet().retainAll(names);bad.keySet().retainAll(names);}
    boolean stable(String name,String stamp,long now){
        bad.remove(name);Seen old=seen.get(name);
        if(old==null||!old.stamp().equals(stamp)){seen.put(name,new Seen(stamp,now,false));return false;}
        return !old.handled()&&now-old.since()>=STABLE_MS;
    }
    void handled(String name){Seen old=seen.get(name);if(old!=null)seen.put(name,new Seen(old.stamp(),old.since(),true));}
    boolean firstBad(String name,String message){String prior=bad.put(name,message);return !Objects.equals(prior,message);}
    void load(Path file)throws IOException{
        if(loaded)return;
        if(Files.exists(file,LinkOption.NOFOLLOW_LINKS)){
            if(!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS)||Files.size(file)>512*1024)throw new IOException("Import receipt file is invalid");
            Properties read=new Properties();try(var in=Files.newInputStream(file,LinkOption.NOFOLLOW_LINKS)){read.load(in);}
            for(String key:read.stringPropertyNames())if(validFingerprint(key)&&read.getProperty(key).matches("failed|ok:[a-z0-9_-]{1,40}"))receipts.setProperty(key,read.getProperty(key));
            if(receipts.size()>MAX_RECEIPTS)throw new IOException("Too many import receipts");
        }loaded=true;
    }
    boolean recorded(String hash){return receipts.containsKey(hash);}
    String recordedId(String hash){String value=receipts.getProperty(hash,"");return value.startsWith("ok:")?value.substring(3):null;}
    void remember(Path file,String hash,String state)throws IOException{
        if(!validFingerprint(hash)||!state.matches("failed|ok:[a-z0-9_-]{1,40}"))throw new IOException("Invalid import receipt");
        if(!receipts.containsKey(hash)&&receipts.size()>=MAX_RECEIPTS)throw new IOException("Import receipt limit reached");
        receipts.setProperty(hash,state);
        Path parent=file.toAbsolutePath().getParent(),tmp=Files.createTempFile(parent,"ride-import-receipts-",".tmp");
        try{try(var out=Files.newOutputStream(tmp)){receipts.store(out,"Local Beat Saber import receipts");}
            try{Files.move(tmp,file,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}catch(AtomicMoveNotSupportedException e){Files.move(tmp,file,StandardCopyOption.REPLACE_EXISTING);}
        }finally{Files.deleteIfExists(tmp);}
    }
}
