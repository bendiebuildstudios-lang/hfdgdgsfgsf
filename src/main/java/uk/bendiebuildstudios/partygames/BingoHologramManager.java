package uk.bendiebuildstudios.partygames;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;

/** Hall+dimension scoped number/history holograms. Named previews never change the active hall. */
public final class BingoHologramManager {
    public record Position(double x, double y, double z) {}
    private record Displays(Position number, Position history, boolean numberDisabled){}
    private static Displays loaded = new Displays(null,null,false);
    private static String loadedKey="";
    private static Position previewNumber,previewHistory;
    private static String previewHall="";
    private static Object previewLevel;
    private static long previewUntil;
    private static int previewValue=65;
    private BingoHologramManager() {}

    private static String dimension() {
        var client=Minecraft.getInstance();
        return client.level==null?"unknown":client.level.dimension().toString();
    }
    private static String key(String hall){return (hall==null||hall.isBlank()?"default":hall)+"|"+dimension();}
    private static Path file(){return Minecraft.getInstance().gameDirectory.toPath().resolve("config/partygames/bingo-holograms.json");}
    private static JsonObject root() throws IOException{
        Path path=file();
        return Files.isRegularFile(path)?JsonParser.parseString(Files.readString(path,StandardCharsets.UTF_8)).getAsJsonObject():new JsonObject();
    }
    private static JsonObject entry(JsonObject root,String key){
        return root.has(key)&&root.get(key).isJsonObject()?root.getAsJsonObject(key):new JsonObject();
    }
    private static Position read(JsonObject value,String field){
        if(!value.has(field)||!value.get(field).isJsonObject())return null;
        try{JsonObject p=value.getAsJsonObject(field);double x=p.get("x").getAsDouble(),y=p.get("y").getAsDouble(),z=p.get("z").getAsDouble();
            return Double.isFinite(x)&&Double.isFinite(y)&&Double.isFinite(z)?new Position(x,y,z):null;
        }catch(RuntimeException ex){return null;}
    }
    private static Displays read(JsonObject data){
        return new Displays(read(data,"current"),read(data,"history"),data.has("numberDisabled")&&data.get("numberDisabled").getAsBoolean());
    }
    private static JsonObject write(Position position) {
        JsonObject value = new JsonObject();
        value.addProperty("x", position.x()); value.addProperty("y", position.y()); value.addProperty("z", position.z());
        return value;
    }
    private static void save(JsonObject data) throws IOException{
        Path path=file();Files.createDirectories(path.getParent());
        Path temp=path.resolveSibling(path.getFileName()+".tmp");
        Files.writeString(temp,data.toString(),StandardCharsets.UTF_8);
        try{Files.move(temp,path,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}
        catch(java.nio.file.AtomicMoveNotSupportedException ex){Files.move(temp,path,StandardCopyOption.REPLACE_EXISTING);}
        loadedKey="";
    }
    private static void load(){
        String target=key(BingoHallManager.activeHallName());
        if(target.equals(loadedKey))return;
        loadedKey=target;loaded=new Displays(null,null,false);
        try{loaded=read(entry(root(),target));}catch(Exception ignored){}
    }
    private static int feedback(FabricClientCommandSource source,String message,boolean ok){
        source.sendFeedback(Component.literal((ok?"§a":"§c")+message));return ok?1:0;
    }
    private static int savePosition(String requested,boolean number,FabricClientCommandSource source){
        String hall=BingoHallManager.resolveTarget(requested,source);if(hall.isBlank())return 0;
        var c=Minecraft.getInstance();
        if(c.player==null||c.level==null)return feedback(source,"Join a world before positioning a Bingo hologram.",false);
        try{
            String key=key(hall);JsonObject data=root(),e=entry(data,key);
            Position position=new Position(c.player.getX(),c.player.getY()+2.0,c.player.getZ());
            e.add(number?"current":"history",write(position));
            if(number)e.remove("numberDisabled");
            data.add(key,e);save(data);
            cancelPreview();
            return feedback(source,(number?"Number":"Latest-five history")+" hologram saved for "+hall+" in "+dimension()+". Preview: /bmap hologram preview "+hall,true);
        }catch(Exception error){return feedback(source,"Could not save Bingo hologram for "+hall+": "+error.getMessage(),false);}
    }
    public static synchronized int setCurrentPosition(FabricClientCommandSource source){return savePosition("",true,source);}
    public static synchronized int setCurrentPosition(String hall,FabricClientCommandSource source){return savePosition(hall,true,source);}
    public static synchronized int setHistoryPosition(FabricClientCommandSource source){return savePosition("",false,source);}
    public static synchronized int setHistoryPosition(String hall,FabricClientCommandSource source){return savePosition(hall,false,source);}
    public static synchronized int remove(String requested,String type,FabricClientCommandSource source){
        String hall=BingoHallManager.resolveTarget(requested,source);if(hall.isBlank())return 0;
        if(Minecraft.getInstance().level==null)return feedback(source,"Join the relevant dimension first.",false);
        if(!java.util.List.of("number","history","all").contains(type))return feedback(source,"Choose number, history or all.",false);
        try{
            String key=key(hall);JsonObject data=root(),e=entry(data,key);
            if(type.equals("number")||type.equals("all")){
                e.remove("current");
                // Explicit removal must not silently reappear beside the caller.
                e.addProperty("numberDisabled",true);
            }
            if(type.equals("history")||type.equals("all"))e.remove("history");
            data.add(key,e);save(data);cancelPreview();
            return feedback(source,"Removed "+type+" hologram(s) for "+hall+" in "+dimension()+".",true);
        }catch(Exception e){return feedback(source,"Could not remove hologram for "+hall+": "+e.getMessage(),false);}
    }
    public static synchronized int preview(String requested,String type,int testNumber,FabricClientCommandSource source){
        String hall=BingoHallManager.resolveTarget(requested,source);if(hall.isBlank())return 0;
        var c=Minecraft.getInstance();
        if(c.level==null)return feedback(source,"Join the relevant dimension first.",false);
        if(PartyGamesGameState.active)return feedback(source,"Finish the live Bingo round before previewing sample numbers.",false);
        if(!java.util.List.of("number","history","all").contains(type))return feedback(source,"Choose number, history or all.",false);
        try{
            Displays d=read(entry(root(),key(hall)));
            Position n=type.equals("history")||d.numberDisabled()?null:d.number();
            Position h=type.equals("number")?null:d.history();
            if(n==null&&h==null)return feedback(source,"No "+type+" hologram saved for "+hall+" in "+dimension()+".",false);
            previewNumber=n;previewHistory=h;previewHall=hall;previewLevel=c.level;previewValue=Math.max(1,Math.min(90,testNumber));
            previewUntil=System.currentTimeMillis()+60_000;
            return feedback(source,"Previewing "+hall+" holograms for 60 seconds (sample calls). Missing displays are not drawn. /bmap hologram stop",true);
        }catch(Exception e){return feedback(source,"Could not preview hologram for "+hall+": "+e.getMessage(),false);}
    }
    private static void cancelPreview(){previewNumber=null;previewHistory=null;previewHall="";previewUntil=0;previewLevel=null;}
    public static synchronized int stopPreview(FabricClientCommandSource source){cancelPreview();return feedback(source,"Hologram preview stopped.",true);}
    public static synchronized boolean previewing(){
        if(PartyGamesGameState.active||Minecraft.getInstance().level!=previewLevel||System.currentTimeMillis()>=previewUntil)cancelPreview();
        return !previewHall.isBlank();
    }
    public static synchronized Position previewNumber(){return previewing()?previewNumber:null;}
    public static synchronized Position previewHistory(){return previewing()?previewHistory:null;}
    public static synchronized int previewValue(){return previewValue;}
    public static synchronized int status(String requested,FabricClientCommandSource source){
        String hall=BingoHallManager.resolveTarget(requested,source);if(hall.isBlank())return 0;
        if(Minecraft.getInstance().level==null)return feedback(source,"Join the relevant dimension first.",false);
        try{
            Displays d=read(entry(root(),key(hall)));
            source.sendFeedback(Component.literal("§e"+hall+" • "+dimension()+" • number: "+(d.numberDisabled()?"disabled":d.number()==null?"caller fallback":d.number())+" • history: "+(d.history()==null?"not placed":d.history())));
            return 1;
        }catch(Exception e){return feedback(source,"Could not read holograms for "+hall+": "+e.getMessage(),false);}
    }
    public static synchronized Position currentPosition(){
        load();
        if(loaded.numberDisabled())return null;
        if(loaded.number()!=null)return loaded.number();
        if(!PartyBingoNpc.visible())return null;
        return new Position(PartyBingoNpc.x(),PartyBingoNpc.y()+3.25,PartyBingoNpc.z()+1.05);
    }
    public static synchronized Position historyPosition(){load();return loaded.history();}
}
