package uk.bendiebuildstudios.partygames;

import com.google.gson.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;

/** Atomic, backwards-compatible local saber snapshot store. Theme slots never mutate general slots. */
final class RideSaberConfig {
    static final int MAX_MODEL=131072,MAX_FILE=2*1024*1024;
    record Slot(String model,String name){
        Slot {if(model==null||name==null||model.length()>MAX_MODEL||name.length()>256)throw new IllegalArgumentException("Invalid cosmetic snapshot");}
    }
    static final Slot EMPTY_SLOT=new Slot("","");
    record State(Slot red,Slot blue,Slot deadpoolRed,Slot deadpoolBlue){
        State{if(red==null||blue==null||deadpoolRed==null||deadpoolBlue==null)throw new IllegalArgumentException("Empty slot reference");}
        Slot slot(boolean deadpool,int side){if(side<0||side>1)throw new IllegalArgumentException("Invalid hand");return deadpool?(side==0?deadpoolRed:deadpoolBlue):(side==0?red:blue);}
        State set(boolean deadpool,int side,Slot value){
            if(value==null||side<-1||side>1||side==-1&&!deadpool)throw new IllegalArgumentException("Invalid hand");
            if(deadpool)return new State(red,blue,side==0||side==-1?value:deadpoolRed,side==1||side==-1?value:deadpoolBlue);
            return new State(side==0?value:red,side==1?value:blue,deadpoolRed,deadpoolBlue);
        }
    }
    static final State EMPTY=new State(EMPTY_SLOT,EMPTY_SLOT,EMPTY_SLOT,EMPTY_SLOT);
    private RideSaberConfig(){}
    private static Slot readSlot(JsonObject root,String key){
        if(!root.has(key))return EMPTY_SLOT;JsonObject object=root.getAsJsonObject(key);
        if(object==null||!object.has("model")||!object.has("name")||!object.get("model").isJsonPrimitive()||!object.get("name").isJsonPrimitive()
                ||!object.get("model").getAsJsonPrimitive().isString()||!object.get("name").getAsJsonPrimitive().isString())throw new IllegalArgumentException("Malformed cosmetic slot");
        return new Slot(object.get("model").getAsString(),object.get("name").getAsString());
    }
    static State load(Path path)throws IOException{
        if(!Files.exists(path,LinkOption.NOFOLLOW_LINKS))return EMPTY;
        if(!Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS)||Files.size(path)>MAX_FILE)throw new IOException("Cosmetic file invalid or oversized");
        try(InputStream in=Files.newInputStream(path,LinkOption.NOFOLLOW_LINKS)){
            byte[] bytes=in.readNBytes(MAX_FILE+1);if(bytes.length>MAX_FILE)throw new IOException("Cosmetic file too large");
            JsonObject root=JsonParser.parseString(new String(bytes,StandardCharsets.UTF_8)).getAsJsonObject();
            JsonObject d=root.has("deadpool")?root.getAsJsonObject("deadpool"):new JsonObject();
            return new State(readSlot(root,"red"),readSlot(root,"blue"),readSlot(d,"red"),readSlot(d,"blue"));
        }catch(RuntimeException e){throw new IOException("Malformed cosmetic configuration; original kept",e);}
    }
    private static JsonObject json(Slot slot){JsonObject object=new JsonObject();object.addProperty("model",slot.model());object.addProperty("name",slot.name());return object;}
    static void save(Path path,State state)throws IOException{
        if(Files.exists(path,LinkOption.NOFOLLOW_LINKS)&&!Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS))throw new IOException("Cosmetic path must be a regular file");
        JsonObject root=new JsonObject();root.add("red",json(state.red()));root.add("blue",json(state.blue()));
        JsonObject d=new JsonObject();d.add("red",json(state.deadpoolRed()));d.add("blue",json(state.deadpoolBlue()));root.add("deadpool",d);
        byte[] bytes=root.toString().getBytes(StandardCharsets.UTF_8);if(bytes.length>MAX_FILE)throw new IOException("Cosmetic config too large");
        Files.createDirectories(path.getParent());Path temp=Files.createTempFile(path.getParent(),"ride-sabers-",".tmp");
        try{Files.write(temp,bytes);try{Files.move(temp,path,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}catch(AtomicMoveNotSupportedException ex){Files.move(temp,path,StandardCopyOption.REPLACE_EXISTING);}}
        finally{Files.deleteIfExists(temp);}
    }
}
