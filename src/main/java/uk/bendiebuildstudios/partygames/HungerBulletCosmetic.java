package uk.bendiebuildstudios.partygames;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Cosmetic model overrides for existing virtual HG/BR gun shots. No change to gameplay or inventory. */
final class HungerBulletCosmetic {
    private static final Path LEGACY=FabricLoader.getInstance().getConfigDir().resolve("partygames-hg-bullet.txt");
    private static final Path FILE=FabricLoader.getInstance().getConfigDir().resolve("partygames-hg-bullets.json");
    private static final int MAX_MODEL=8192,MAX_TOTAL=20000,MAX_OVERRIDES=64;
    private static String saved="",round="",savedName="";
    private static Map<String,String> savedNames=Map.of();
    record SavedBullet(String gunId,String name,String model){}
    private static Map<String,String> savedGuns=Map.of(),roundGuns=Map.of();
    private static boolean loaded;
    private static Object decodedLevel;
    private record Cached(ItemStack item,long retry){}
    private static final Map<String,Cached> decoded=new LinkedHashMap<>();
    private HungerBulletCosmetic(){}
    private static boolean valid(String model){return model!=null&&(model.isEmpty()||model.startsWith("nbt64:")&&model.length()<=MAX_MODEL);}
    private static boolean validId(String id){return id!=null&&id.matches("[A-Za-z0-9_-]{1,80}");}
    private static boolean validName(String name){return name!=null&&name.length()<=64&&name.chars().noneMatch(c->c<32||c==127||c==167);}
    private static String nameValue(JsonObject json,String key){try{String name=json.get(key).getAsString();return validName(name)?name:"";}catch(RuntimeException e){return "";}}
    private static String value(JsonObject json,String key){
        if(!json.has(key)||!json.get(key).isJsonPrimitive()||!json.get(key).getAsJsonPrimitive().isString())return "";
        String raw=json.get(key).getAsString();return valid(raw)?raw:"";
    }
    private static Map<String,String> decodeOverrides(JsonObject json,String base){
        Map<String,String> keys=new LinkedHashMap<>();int total=base.length();
        if(json==null||json.size()>MAX_OVERRIDES)return Map.of();
        for(var e:json.entrySet()){
            String id=e.getKey(),model=value(json,id);
            if(!validId(id)||model.isEmpty())continue;
            total+=id.length()+model.length()+8;
            if(total>MAX_TOTAL)return Map.of();
            keys.put(id,model);
        }
        return Map.copyOf(keys);
    }
    private static JsonObject overrides(Map<String,String> models){
        JsonObject result=new JsonObject();models.forEach(result::addProperty);return result;
    }
    private static void load(){
        if(loaded)return;loaded=true;
        try{
            if(Files.isRegularFile(FILE)&&Files.size(FILE)<=MAX_TOTAL+8192){
                var json=JsonParser.parseString(Files.readString(FILE)).getAsJsonObject();saved=value(json,"default");
                savedGuns=decodeOverrides(json.has("guns")&&json.get("guns").isJsonObject()?json.getAsJsonObject("guns"):new JsonObject(),saved);savedName=nameValue(json,"defaultName");
                if(json.has("gunNames")&&json.get("gunNames").isJsonObject()){
                    var labels=json.getAsJsonObject("gunNames");var next=new LinkedHashMap<String,String>();for(String id:savedGuns.keySet()){String label=nameValue(labels,id);if(!label.isBlank())next.put(id,label);}savedNames=Map.copyOf(next);
                }
            }else if(Files.isRegularFile(LEGACY)&&Files.size(LEGACY)<=MAX_MODEL){
                String old=Files.readString(LEGACY);if(valid(old))saved=old;
            }
        }catch(Exception ignored){}
    }
    private static boolean save(String base,Map<String,String> models,String name,Map<String,String> names){
        if(!valid(base)||!validName(name)||models.size()>MAX_OVERRIDES||!decodeOverrides(overrides(models),base).equals(models)||!models.keySet().containsAll(names.keySet())||names.values().stream().anyMatch(n->!validName(n)))return false;
        try{
            Files.createDirectories(FILE.getParent());Path tmp=FILE.resolveSibling(FILE.getFileName()+".tmp");
            JsonObject json=new JsonObject();json.addProperty("default",base);json.add("guns",overrides(models));json.addProperty("defaultName",name);json.add("gunNames",overrides(names));Files.writeString(tmp,json.toString());
            try{Files.move(tmp,FILE,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}
            catch(java.nio.file.AtomicMoveNotSupportedException ex){Files.move(tmp,FILE,StandardCopyOption.REPLACE_EXISTING);}
            saved=base;savedGuns=Map.copyOf(models);savedName=name;savedNames=Map.copyOf(names);loaded=true;return true;
        }catch(Exception ignored){return false;}
    }
    private static int feedback(FabricClientCommandSource src,String msg,boolean ok){src.sendFeedback(Component.literal((ok?"§a":"§c")+msg));return ok?1:0;}
    private static HungerArsenal.Model gun(String name){
        return HungerArsenal.resolve(HungerArsenal.models().stream().filter(m->m.type()==HungerArsenal.Type.GUN).toList(),name);
    }
    static int capture(String gunName,FabricClientCommandSource src){
        if(!PartyGamesClient.authorizedDeveloper())return feedback(src,"Developer access required.",false);
        var c=Minecraft.getInstance();if(c.player==null||c.level==null||c.player.getMainHandItem().isEmpty())return feedback(src,"Hold the item you want to use as the visual bullet.",false);
        var gun=gunName.isBlank()?null:gun(gunName);
        if(!gunName.isBlank()&&gun==null)return feedback(src,"Choose a uniquely named gun in /hgmap models.",false);
        var model=RideCosmeticSnapshot.capture(c.player.getMainHandItem());
        if(!model.ok())return feedback(src,model.error(),false);
        if(!valid(model.model()))return feedback(src,"The exact bullet cosmetic is too large to share in a game.",false);
        load();var next=new LinkedHashMap<>(savedGuns);var labels=new LinkedHashMap<>(savedNames);String base=saved,baseName=savedName;
        String display=c.player.getMainHandItem().getHoverName().getString();if(!validName(display))display="";
        if(gun==null){base=model.model();baseName=display;}else{next.put(gun.id(),model.model());labels.put(gun.id(),display);}
        if(!save(base,next,baseName,labels))return feedback(src,"Could not save the bullet cosmetic (size limit or save failure); previous selection unchanged.",false);
        boolean training=PartyMinigameState.hungerTraining();
        if(training){beginRound();decodedLevel=c.level;decoded.put(model.model(),new Cached(model.live(),Long.MAX_VALUE));}
        return feedback(src,"Saved "+c.player.getMainHandItem().getHoverName().getString()+" as "+(gun==null?"the default HG/BR bullet":"the bullet for "+gun.name())+". "+(training?"Active in training now.":"Active from the next round."),true);
    }
    static int reset(String gunName,FabricClientCommandSource src){
        if(!PartyGamesClient.authorizedDeveloper())return feedback(src,"Developer access required.",false);
        var gun=gunName.isBlank()?null:gun(gunName);
        if(!gunName.isBlank()&&gun==null)return feedback(src,"Choose a uniquely named gun in /hgmap models.",false);
        load();var next=new LinkedHashMap<>(savedGuns);var labels=new LinkedHashMap<>(savedNames);String base=saved,baseName=savedName;
        if(gun==null){base="";baseName="";}else{next.remove(gun.id());labels.remove(gun.id());}
        if(!save(base,next,baseName,labels))return feedback(src,"Could not restore the default bullet.",false);
        if(PartyMinigameState.hungerTraining())beginRound();
        return feedback(src,gun==null?"Restored the default visual bullet; individual overrides are unchanged.":"Restored the default bullet for "+gun.name()+".",true);
    }
    static java.util.List<SavedBullet> registered(){
        load();var out=new java.util.ArrayList<SavedBullet>();if(!saved.isBlank())out.add(new SavedBullet("",savedName,saved));
        for(var e:savedGuns.entrySet())out.add(new SavedBullet(e.getKey(),savedNames.getOrDefault(e.getKey(),""),e.getValue()));
        return java.util.List.copyOf(out);
    }
    static String exactSaved(String gunId){load();return gunId.isBlank()?saved:savedGuns.getOrDefault(gunId,"");}
    static boolean transfer(String gunId,String expected,String name,String model){
        if(!PartyGamesClient.authorizedDeveloper()||gunId==null||!validName(name)||name.isBlank()||!valid(model)||model.isBlank()||RideCosmeticSnapshot.decode(model).isEmpty())return false;
        var selected=gunId.isBlank()?null:gun(gunId);if(!gunId.isBlank()&&(selected==null||!selected.id().equals(gunId)))return false;
        load();if(!java.util.Objects.equals(expected,exactSaved(gunId)))return false;
        var next=new LinkedHashMap<>(savedGuns);var labels=new LinkedHashMap<>(savedNames);String base=saved,baseName=savedName;
        if(gunId.isBlank()){base=model;baseName=name;}else{next.put(gunId,model);labels.put(gunId,name);}
        // Registry only. Existing in-progress round projectile snapshots remain stable.
        return save(base,next,baseName,labels);
    }
    static void beginRound(){load();applySnapshot(saved,overrides(savedGuns));}
    static String snapshot(){return round;}
    static JsonObject overrideSnapshot(){return overrides(roundGuns);}
    static void applySnapshot(String model,JsonObject guns){
        String value=valid(model)?model:"";Map<String,String> next=decodeOverrides(guns,value);
        if(!round.equals(value)||!roundGuns.equals(next)){round=value;roundGuns=next;decoded.clear();decodedLevel=null;}
    }
    static ItemStack savedPreview(String gunId){
        load();String model=savedGuns.getOrDefault(gunId,saved);
        var stack=model.isEmpty()?ItemStack.EMPTY:RideCosmeticSnapshot.decode(model);
        return stack.isEmpty()?new ItemStack(Items.IRON_NUGGET):stack;
    }
    static ItemStack preview(String gunId){
        String model=roundGuns.getOrDefault(gunId,round);
        if(model.isEmpty())return new ItemStack(Items.IRON_NUGGET);
        var c=Minecraft.getInstance();
        if(decodedLevel!=c.level){decodedLevel=c.level;decoded.clear();}
        long now=System.currentTimeMillis();Cached cache=decoded.get(model);
        if(cache==null||cache.item().isEmpty()&&now>=cache.retry()){
            ItemStack item=RideCosmeticSnapshot.decode(model);cache=new Cached(item,now+2000);decoded.put(model,cache);
        }
        return cache.item();
    }
}
