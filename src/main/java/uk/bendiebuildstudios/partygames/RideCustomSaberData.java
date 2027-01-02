package uk.bendiebuildstudios.partygames;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;

/** Personal named exact-model pairs. An absent lane is deliberately left unset. */
final class RideCustomSaberData {
    static final int MAX_ENTRIES=48,MAX_MODEL=131072,MAX_NAME=64,MAX_FILE=14*1024*1024;
    static final String PREFIX="ride_saber_user_";
    record Pair(String id,String name,String red,String blue){
        Pair{
            name=cleanName(name);if(!id.equals(idFor(name))||!validModel(red)||!validModel(blue)||(red.isEmpty()&&blue.isEmpty()))throw new IllegalArgumentException("Invalid saber pair");
        }
        String model(int side){return side==0?red:side==1?blue:"";}
    }
    private RideCustomSaberData(){}
    static String cleanName(String name){
        if(name==null)throw new IllegalArgumentException("Name required");
        String n=name.strip().replaceAll("\\s+"," ");
        if(n.isEmpty()||n.length()>MAX_NAME||n.codePoints().anyMatch(c->Character.isISOControl(c)||c=='§'))throw new IllegalArgumentException("Use a name of 1–64 ordinary characters");
        return n;
    }
    static String idFor(String name){
        try{return PREFIX+HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(cleanName(name).toLowerCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8))).substring(0,24);}
        catch(java.security.NoSuchAlgorithmException e){throw new IllegalStateException(e);}
    }
    static boolean validModel(String s){return s!=null&&(s.isEmpty()||s.length()<=MAX_MODEL&&s.startsWith("nbt64:")&&s.length()>6);}
    static Map<String,Pair> update(Map<String,Pair> old,String name,int side,String model){
        if(side< -1||side>1||!validModel(model)||model.isEmpty())throw new IllegalArgumentException("Invalid saber model");
        name=cleanName(name);String id=idFor(name);Pair prior=old.get(id);
        if(prior==null&&old.size()>=MAX_ENTRIES)throw new IllegalArgumentException("Personal Saber shop is full (48 names)");
        String red=side==0||side==-1?model:prior==null?"":prior.red();
        String blue=side==1||side==-1?model:prior==null?"":prior.blue();
        Map<String,Pair> next=new LinkedHashMap<>(old);next.put(id,new Pair(id,name,red,blue));return Collections.unmodifiableMap(next);
    }
    static Properties encode(Map<String,Pair> pairs){
        if(pairs.size()>MAX_ENTRIES)throw new IllegalArgumentException("Too many saber pairs");
        Properties p=new Properties();p.setProperty("version","1");for(Pair pair:pairs.values()){
            p.setProperty(pair.id()+".name",pair.name());p.setProperty(pair.id()+".red",pair.red());p.setProperty(pair.id()+".blue",pair.blue());
        }return p;
    }
    static Map<String,Pair> decode(Properties p)throws IOException{
        if(!"1".equals(p.getProperty("version")))throw new IOException("Unsupported saber shop format");
        Map<String,Pair> result=new LinkedHashMap<>();
        try{
            for(String key:p.stringPropertyNames()){
                if(key.equals("version"))continue;
                if(!key.matches("ride_saber_user_[a-f0-9]{24}\\.(name|red|blue)"))throw new IllegalArgumentException("Invalid store key");
                if(!key.endsWith(".name"))continue;
                String id=key.substring(0,key.length()-5);Pair entry=new Pair(id,p.getProperty(key),p.getProperty(id+".red",""),p.getProperty(id+".blue",""));result.put(id,entry);
            }
            for(String key:p.stringPropertyNames())if(!key.equals("version")&&!result.containsKey(key.substring(0,key.lastIndexOf('.'))))throw new IllegalArgumentException("Orphan saber data");
            if(result.size()>MAX_ENTRIES)throw new IllegalArgumentException("Too many entries");
        }catch(IllegalArgumentException e){throw new IOException("Invalid saber shop data",e);}
        return Collections.unmodifiableMap(result);
    }
    static Map<String,Pair> load(Path file)throws IOException{
        if(!Files.exists(file))return Map.of();
        if(Files.size(file)>MAX_FILE)throw new IOException("Saber shop too large");
        Properties p=new Properties();try(InputStream in=Files.newInputStream(file)){p.load(in);}return decode(p);
    }
    static void save(Path file,Map<String,Pair> pairs)throws IOException{
        Path dir=file.toAbsolutePath().getParent();Files.createDirectories(dir);Path tmp=Files.createTempFile(dir,"saber-shop-",".tmp");
        try{
            try(OutputStream out=Files.newOutputStream(tmp)){encode(pairs).store(out,"Personal Rhythm Ride saber models");}
            if(Files.size(tmp)>MAX_FILE)throw new IOException("Saber shop too large");
            try{Files.move(tmp,file,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}
            catch(AtomicMoveNotSupportedException e){Files.move(tmp,file,StandardCopyOption.REPLACE_EXISTING);}
        }finally{Files.deleteIfExists(tmp);}
    }
}
