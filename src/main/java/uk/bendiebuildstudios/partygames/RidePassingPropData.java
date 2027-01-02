package uk.bendiebuildstudios.partygames;

import java.io.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

/** Atomic local cosmetic registry and deterministic scenery-only moving props. */
final class RidePassingPropData {
    private RidePassingPropData(){}
    static final int MAX=64,MAX_PER_SONG=12,MAX_FILE=12*1024*1024;
    static final double SPACING=64.0,NEAR=-5.5,FAR=35.0;
    enum Side {LEFT,RIGHT,BOTH}
    record Prop(String id,String songId,String group,String songTitle,String name,String model,Side side,double scale,double yaw){
        Prop{
            name=clean(name);if(!id.equals(idFor(group,name))||songId==null||!songId.matches("[a-z0-9_-]{1,40}")||!validGroup(group)||songTitle==null||songTitle.isBlank()||songTitle.length()>180||model==null||!model.startsWith("nbt64:")||model.length()<=6||model.length()>131072||side==null||!Double.isFinite(scale)||scale<.25||scale>4||!Double.isFinite(yaw)||yaw< -360||yaw>360)throw new IllegalArgumentException("Invalid passing prop");
        }
        Prop fit(Side side,double scale,double yaw){return new Prop(id,songId,group,songTitle,name,model,side,scale,yaw);}
    }
    record Placement(Prop prop,int side,double x,double y,double z){}
    static String clean(String name){
        if(name==null)throw new IllegalArgumentException("Name required");
        String n=name.strip();if(n.isBlank()||n.length()>64||n.codePoints().anyMatch(c->Character.isISOControl(c)||c=='§'))throw new IllegalArgumentException("Use a name of 1–64 ordinary characters");
        return n;
    }
    private static boolean validGroup(String group){return group!=null&&group.matches("[a-z0-9:_-]{1,72}");}
    static String idFor(String group,String name){
        if(!validGroup(group))throw new IllegalArgumentException("Invalid song group");
        try{return "prop_"+HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest((group+"|"+clean(name).toLowerCase(Locale.ROOT)).getBytes(StandardCharsets.UTF_8))).substring(0,24);}
        catch(java.security.NoSuchAlgorithmException impossible){throw new IllegalStateException(impossible);}
    }
    static Map<String,Prop> add(Map<String,Prop> old,String id,String group,String title,String name,String model){
        String key=idFor(group,name);
        if(old.containsKey(key))throw new IllegalArgumentException("That prop already exists on this song; remove it or use fit.");
        if(old.size()>=MAX||old.values().stream().filter(p->p.group().equals(group)).count()>=MAX_PER_SONG)throw new IllegalArgumentException("Passing prop limit reached (64 total, 12 per song).");
        Map<String,Prop> next=new LinkedHashMap<>(old);next.put(key,new Prop(key,id,group,title,name,model,Side.BOTH,1.4,0));return Collections.unmodifiableMap(next);
    }
    static Map<String,Prop> update(Map<String,Prop> old,Prop p){if(!old.containsKey(p.id()))throw new IllegalArgumentException("Unknown prop");Map<String,Prop> next=new LinkedHashMap<>(old);next.put(p.id(),p);return Collections.unmodifiableMap(next);}
    static Map<String,Prop> remove(Map<String,Prop> old,String id){if(!old.containsKey(id))throw new IllegalArgumentException("Unknown prop");Map<String,Prop> next=new LinkedHashMap<>(old);next.remove(id);return Collections.unmodifiableMap(next);}
    static List<Prop> matching(Map<String,Prop> models,String songId,String group){return models.values().stream().filter(p->p.songId().equals(songId)||p.group().equals(group)).sorted(Comparator.comparing(Prop::id)).limit(MAX_PER_SONG).toList();}
    /** Every point is stationary in route coordinates, with one passing
     * instance per name at a time. Alternating sides vary across repeat visits. */
    static List<Placement> placements(List<Prop> props,double distance){
        if(!Double.isFinite(distance)||distance<0||props.isEmpty())return List.of();
        var result=new ArrayList<Placement>();
        for(int i=0;i<props.size()&&i<MAX_PER_SONG;i++){
            Prop p=props.get(i);double offset=18.0+i*SPACING/props.size();long n=(long)Math.floor((distance-offset+FAR)/SPACING);
            if(n<0)continue;double z=offset+n*SPACING-distance;if(z<NEAR||z>FAR)continue;
            int side=p.side()==Side.LEFT?-1:p.side()==Side.RIGHT?1:((n+i)%2==0?1:-1);
            double x=side*(3.1+p.scale()*.65),y=-1.68+p.scale()*.52;
            result.add(new Placement(p,side,x,y,z));
        }
        result.sort(Comparator.comparingDouble(Placement::z));return result.size()>8?List.copyOf(result.subList(0,8)):List.copyOf(result);
    }
    static Properties encode(Map<String,Prop> models){
        if(models.size()>MAX)throw new IllegalArgumentException("Too many passing props");
        Properties out=new Properties();out.setProperty("version","1");
        for(Prop p:models.values()){
            String k=p.id()+".";out.setProperty(k+"song",p.songId());out.setProperty(k+"group",p.group());out.setProperty(k+"title",p.songTitle());out.setProperty(k+"name",p.name());out.setProperty(k+"model",p.model());out.setProperty(k+"side",p.side().name());out.setProperty(k+"scale",Double.toString(p.scale()));out.setProperty(k+"yaw",Double.toString(p.yaw()));
        }
        return out;
    }
    static Map<String,Prop> decode(Properties props)throws IOException{
        if(!"1".equals(props.getProperty("version")))throw new IOException("Unknown passing-prop format");
        Map<String,Prop> out=new LinkedHashMap<>();
        try{
            for(String k:props.stringPropertyNames()){
                if(k.equals("version"))continue;
                int dot=k.lastIndexOf('.');if(dot<1)throw new IllegalArgumentException("Bad key");
                String id=k.substring(0,dot),field=k.substring(dot+1);if(!id.matches("prop_[a-f0-9]{24}")||!Set.of("song","group","title","name","model","side","scale","yaw").contains(field))throw new IllegalArgumentException("Bad key");
                if(!field.equals("name"))continue;String prefix=id+".";
                Prop p=new Prop(id,props.getProperty(prefix+"song"),props.getProperty(prefix+"group"),props.getProperty(prefix+"title"),props.getProperty(k),props.getProperty(prefix+"model"),Side.valueOf(props.getProperty(prefix+"side")),Double.parseDouble(props.getProperty(prefix+"scale")),Double.parseDouble(props.getProperty(prefix+"yaw")));out.put(id,p);
            }
            for(String k:props.stringPropertyNames())if(!k.equals("version")&&!out.containsKey(k.substring(0,k.lastIndexOf('.'))))throw new IllegalArgumentException("Orphan prop");
            if(out.size()>MAX)throw new IllegalArgumentException("Too many props");
            Map<String,Integer> counts=new HashMap<>();for(Prop p:out.values())if(counts.merge(p.group(),1,Integer::sum)>MAX_PER_SONG)throw new IllegalArgumentException("Too many props for song");
        }catch(RuntimeException e){throw new IOException("Invalid passing prop store",e);}
        return Collections.unmodifiableMap(out);
    }
    static Map<String,Prop> load(Path path)throws IOException{
        if(!Files.exists(path))return Map.of();if(Files.size(path)>MAX_FILE)throw new IOException("Passing prop store too large");
        Properties p=new Properties();try(InputStream in=Files.newInputStream(path)){p.load(in);}return decode(p);
    }
    static void save(Path path,Map<String,Prop> props)throws IOException{
        Path dir=path.toAbsolutePath().getParent();Files.createDirectories(dir);Path tmp=Files.createTempFile(dir,"ride-props-",".tmp");
        try{try(OutputStream out=Files.newOutputStream(tmp)){encode(props).store(out,"Rhythm Ride passing cosmetic props");}
            if(Files.size(tmp)>MAX_FILE)throw new IOException("Passing prop store too large");
            try{Files.move(tmp,path,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}catch(AtomicMoveNotSupportedException ex){Files.move(tmp,path,StandardCopyOption.REPLACE_EXISTING);}
        }finally{Files.deleteIfExists(tmp);}
    }
}
