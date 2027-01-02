package uk.bendiebuildstudios.partygames;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;

/** Exact title/artist duplicates and known artist-credit variants merge; raw IDs and original audio/charts remain intact. */
final class RideSongGroups {
    private RideSongGroups(){}
    static String key(String id,String title,String artist){
        String t=title==null?"":title.strip().toLowerCase(Locale.ROOT).replaceAll("\\s+"," "),a=artist==null?"":artist.strip().toLowerCase(Locale.ROOT).replaceAll("\\s+"," ");
        if(t.equals("stay")&&a.contains("kid laroi"))return "stay";
        if(t.equals("lucid dreams")&&a.contains("juice wrld"))return "lucid-dreams";
        if(t.equals("immortals")&&a.equals("fall out boy"))return "immortals";
        if(t.isBlank()||a.isBlank())return "id:"+id;
        return "exact-"+UUID.nameUUIDFromBytes((t.length()+":"+t+a).getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }
    static String prefer(List<String> available,String saved){
        if(available.isEmpty())return "";
        return available.contains(saved)?saved:available.get(0);
    }
    static final class Preferences {
        private final Path path;private final Properties props=new Properties();private boolean loaded;
        Preferences(Path path){this.path=path;}
        private static String pref(String group,String difficulty){return group+"."+difficulty;}
        private void load(){if(loaded)return;loaded=true;
            try{if(Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS)&&Files.size(path)<=8192)try(var in=Files.newInputStream(path)){props.load(in);}}catch(IOException|IllegalArgumentException ignored){}
        }
        private static boolean friendHard(String d,List<String> choices){return d.equals("HARD")&&choices.contains("bs_525b")&&choices.contains("bs_1b51");}
        private static String keyFor(String group,String difficulty,List<String> choices){return pref(group,difficulty)+(friendHard(difficulty,choices)?".preferredRecordingV2":"");}
        String preferred(String group,String difficulty,List<String> choices){load();return prefer(choices,props.getProperty(keyFor(group,difficulty,choices),friendHard(difficulty,choices)?"bs_525b":""));}
        boolean save(String group,String difficulty,String id,List<String> available){
            if(!(Set.of("stay","lucid-dreams","immortals").contains(group)||group.matches("exact-[a-f0-9-]{36}"))||!Set.of("EASY","NORMAL","HARD","EXPERT","EXPERTPLUS").contains(difficulty)||!available.contains(id)||!id.matches("[a-z0-9_-]{1,40}"))return false;
            load();String key=keyFor(group,difficulty,available),old=props.getProperty(key);Path tmp=null;props.setProperty(key,id);
            try{Files.createDirectories(path.getParent());tmp=Files.createTempFile(path.getParent(),"ride-variants-",".tmp");try(var out=Files.newOutputStream(tmp)){props.store(out,"Rhythm Ride chart preferences");}
                try{Files.move(tmp,path,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}catch(AtomicMoveNotSupportedException ex){Files.move(tmp,path,StandardCopyOption.REPLACE_EXISTING);}return true;
            }catch(IOException ex){if(old==null)props.remove(key);else props.setProperty(key,old);return false;}finally{if(tmp!=null)try{Files.deleteIfExists(tmp);}catch(IOException ignored){}}
        }
    }
}
