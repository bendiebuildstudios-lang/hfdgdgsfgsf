package uk.bendiebuildstudios.partygames;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonParser;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.Identifier;

/** Local public-account portrait collection. Never sends or stores server/party details. */
final class BendieSavedHeads {
    static final int LIMIT=2048;
    private static final Map<String,String> names=new TreeMap<>();
    private static final Map<String,Identifier> textures=new HashMap<>();
    private static boolean loaded;
    private static Path file(){return FabricLoader.getInstance().getConfigDir().resolve("bendie-launcher-heads.json");}
    private static String key(String name){return name.toLowerCase(Locale.ROOT);}
    private static boolean valid(String name){return name!=null&&name.matches("[A-Za-z0-9_]{1,16}");}
    private static void load(){
        if(loaded)return;loaded=true;
        try{
            var file=file();if(!Files.isRegularFile(file)||Files.size(file)>131072)return;
            var parsed=JsonParser.parseString(Files.readString(file,StandardCharsets.UTF_8));
            if(!parsed.isJsonArray())return;
            for(var entry:parsed.getAsJsonArray()){
                if(names.size()>=LIMIT)break;
                if(entry.isJsonPrimitive()&&entry.getAsJsonPrimitive().isString()){
                    String name=entry.getAsString();if(valid(name))names.put(key(name),name);
                }
            }
        }catch(Exception ignored){}
    }
    private static boolean persist(){
        try{
            Path dest=file();Files.createDirectories(dest.getParent());Path tmp=dest.resolveSibling(dest.getFileName()+".tmp");
            var array=new JsonArray();names.values().forEach(array::add);
            Files.writeString(tmp,new Gson().toJson(array),StandardCharsets.UTF_8);
            try{Files.move(tmp,dest,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}
            catch(AtomicMoveNotSupportedException ex){Files.move(tmp,dest,StandardCopyOption.REPLACE_EXISTING);}
            return true;
        }catch(Exception ignored){return false;}
    }
    static List<String> names(){load();return List.copyOf(names.values());}
    static Identifier texture(String name){load();return valid(name)?textures.get(key(name)):null;}
    static void cache(String name,Identifier texture){load();if(valid(name)&&texture!=null&&names.containsKey(key(name)))textures.put(key(name),texture);}
    /** Capture a resolved real texture. Keep the name even after reconnect/restart. */
    static boolean remember(String name,Identifier texture){
        load();if(!valid(name)||(!names.containsKey(key(name))&&names.size()>=LIMIT))return false;
        String old=names.put(key(name),name);
        if(texture!=null)textures.put(key(name),texture);
        if(Objects.equals(old,name))return true;
        if(persist())return true;
        if(old==null)names.remove(key(name));else names.put(key(name),old);
        return false;
    }
    /** Save current visible/tab names in one transaction; lookup only upon selection. */
    static int rememberAll(Collection<String> collection){
        load();var before=new TreeMap<>(names);
        for(String name:collection)if(valid(name)&&(names.size()<LIMIT||names.containsKey(key(name))))names.put(key(name),name);
        int added=names.size()-before.size();
        if(added==0)return 0;
        if(persist())return added;
        names.clear();names.putAll(before);return -1;
    }
    static boolean forget(String name){
        load();if(!valid(name))return false;String k=key(name),old=names.remove(k);if(old==null)return false;
        if(persist()){textures.remove(k);return true;}
        names.put(k,old);return false;
    }
    private BendieSavedHeads(){}
}
