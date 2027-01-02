package uk.bendiebuildstudios.partygames;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** A shared HG/BR catalog of exact held item stacks. Configuration and match snapshots are separate. */
public final class HungerArsenal {
    public enum Type { SWING, THROW, GRENADE, FOOD, SHIELD, GUN, THROWABLE_SHIELD, THROWABLE, MUSHROOM, MINI_MUSHROOM, JETPACK }
    public enum Rarity { COMMON, UNCOMMON, RARE, EPIC, LEGENDARY, MYTHIC }
    public record Model(String id,String name,String itemId,String stack,Type type,Rarity rarity,int damage,int health,int shield,
                        Integer cooldownTicks,Double knockback,Double range,Integer consumeTicks,Integer stackSize,Integer effectTicks) {
        // Null fields migrate older saved models and older party snapshots.
        public Model(String id,String name,String itemId,String stack,Type type,Rarity rarity,int damage,int health,int shield){
            this(id,name,itemId,stack,type,rarity,damage,health,shield,null,null,null,null,null,null);
        }
        // Preserve older callers while adding configurable effect time.
        public Model(String id,String name,String itemId,String stack,Type type,Rarity rarity,int damage,int health,int shield,
                     Integer cooldownTicks,Double knockback,Double range,Integer consumeTicks,Integer stackSize){
            this(id,name,itemId,stack,type,rarity,damage,health,shield,cooldownTicks,knockback,range,consumeTicks,stackSize,null);
        }
        public static boolean powerup(Type type){return type==Type.MUSHROOM||type==Type.MINI_MUSHROOM||type==Type.JETPACK;}
        public static int defaultEffectTicks(Type type){return type==Type.MUSHROOM?600:type==Type.MINI_MUSHROOM?400:type==Type.JETPACK?HungerPowerupTimers.JETPACK_TICKS:0;}
        public boolean consumable(){return type==Type.FOOD||type==Type.SHIELD||powerup(type);}
        public boolean expendable(){return consumable()||type==Type.THROW||type==Type.GRENADE||type==Type.THROWABLE_SHIELD||type==Type.THROWABLE;}
        public int maxStack(){return expendable()?stackSize:1;}
        public static int defaultCooldown(Type type){return type==Type.SWING?10:8;}
        public static double defaultRange(Type type){return type==Type.SWING?6:type==Type.GUN?64:28;}
        public ItemStack preview(){return HeldModel.decode(stack,itemId);}
        public Model {
            damage=Math.max(0,Math.min(100,damage));
            health=Math.max(0,Math.min(20,health));shield=Math.max(0,Math.min(20,shield));
            if(type==Type.FOOD){damage=0;shield=0;}else if(type==Type.SHIELD||type==Type.MUSHROOM){damage=0;health=0;}else{health=0;shield=0;if(powerup(type))damage=0;}
            if(name==null||name.isBlank())name=id;
            cooldownTicks=cooldownTicks==null?defaultCooldown(type):Math.max(1,Math.min(600,cooldownTicks));
            knockback=knockback==null||!Double.isFinite(knockback)?0:Math.max(0,Math.min(3,knockback));
            range=range==null||!Double.isFinite(range)?defaultRange(type):Math.max(.5,Math.min(64,range));
            consumeTicks=consumeTicks==null?(type==Type.JETPACK?0:32):Math.max(0,Math.min(600,consumeTicks));
            stackSize=stackSize==null?1:Math.max(1,Math.min(64,stackSize));
            effectTicks=type==Type.MINI_MUSHROOM?400:!powerup(type)?0:effectTicks==null?defaultEffectTicks(type):Math.max(20,Math.min(type==Type.JETPACK?HungerPowerupTimers.JETPACK_TICKS:2400,effectTicks));
        }
    }
    private static final Gson GSON=new Gson();
    private static final Path FILE=FabricLoader.getInstance().getConfigDir().resolve("partygames-hg-arsenal.json");
    private static final Map<String,Model> CATALOG=new LinkedHashMap<>();
    private static final Map<String,Model> ROUND=new LinkedHashMap<>();
    private static boolean loaded;
    private HungerArsenal(){}
    private static void load(){
        if(loaded)return;loaded=true;
        try{
            if(Files.exists(FILE))for(var value:JsonParser.parseString(Files.readString(FILE)).getAsJsonArray()){
                Model model=GSON.fromJson(value,Model.class);
                if(model!=null&&model.id()!=null)CATALOG.put(model.id(),model);
            }
        }catch(Exception ignored){}
    }
    private static boolean save(){
        try{Files.createDirectories(FILE.getParent());Path temp=FILE.resolveSibling(FILE.getFileName()+".tmp");
            Files.writeString(temp,GSON.toJson(CATALOG.values()));
            Files.move(temp,FILE,java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            return true;
        }catch(Exception e){return false;}
    }
    public static synchronized List<Model> models(){load();return List.copyOf(CATALOG.values());}
    public static synchronized int capture(String name,Type type,FabricClientCommandSource source){
        if(!PartyGamesClient.authorizedDeveloper()){source.sendFeedback(Component.literal("§cDeveloper access is restricted."));return 0;}
        var c=Minecraft.getInstance();if(c.player==null||ModelClipboard.source().isEmpty()){
            source.sendFeedback(Component.literal("§cHold the item with the model and damage value first."));return 0;
        }
        name=name.trim();if(name.isEmpty()||name.length()>64)return 0;
        String serialized=ModelClipboard.encodeSource();
        if(serialized.isBlank()){source.sendFeedback(Component.literal("§cCould not capture the held stack."));return 0;}
        load();
        String id="hg_"+java.util.UUID.randomUUID().toString().replace("-","");
        String item=BuiltInRegistries.ITEM.getKey(ModelClipboard.source().getItem()).toString();
        Model model=new Model(id,name,item,serialized,type,Rarity.COMMON,
            type==Type.GRENADE?12:type==Type.FOOD||type==Type.SHIELD||Model.powerup(type)?0:5,type==Type.FOOD?8:0,type==Type.SHIELD?10:type==Type.MUSHROOM?1:0);
        CATALOG.put(id,model);
        if(!save()){CATALOG.remove(id);source.sendFeedback(Component.literal("§cCould not save model."));return 0;}
        source.sendFeedback(Component.literal("§aSaved "+name+" including all held item components. Edit with /hgmap models."));
        return 1;
    }
    /** Developer cross-game model registration. Existing round snapshots remain unchanged. */
    static synchronized List<Model> transferTargets(){
        load();var list=new ArrayList<>(CATALOG.isEmpty()?defaults():CATALOG.values());
        for(Model m:powerupDefaults())if(list.stream().noneMatch(v->v.type()==m.type()))list.add(m);
        return List.copyOf(list);
    }
    private static boolean transferName(String name){return name!=null&&!name.isBlank()&&name.length()<=64&&name.chars().noneMatch(c->c<32||c==127||c==167);}
    private static ItemStack exactTransfer(String serialized){
        return serialized!=null&&serialized.startsWith("nbt64:")&&serialized.length()<=131072?RideCosmeticSnapshot.decode(serialized):ItemStack.EMPTY;
    }
    private static void materializeDefaultCatalog(){if(CATALOG.isEmpty())defaults().forEach(m->CATALOG.put(m.id(),m));}
    static synchronized String transferNew(String name,String serialized,Type type){
        if(!PartyGamesClient.authorizedDeveloper()||!transferName(name)||type==null)return "";
        ItemStack itemStack=exactTransfer(serialized);if(itemStack.isEmpty())return "";
        load();if(transferTargets().stream().anyMatch(m->m.name().equalsIgnoreCase(name)))return "";
        var previous=new LinkedHashMap<>(CATALOG);
        materializeDefaultCatalog();
        String id="hg_"+java.util.UUID.randomUUID().toString().replace("-","");
        String item=BuiltInRegistries.ITEM.getKey(itemStack.getItem()).toString();
        Model model=new Model(id,name,item,serialized,type,Rarity.COMMON,
            type==Type.GRENADE?12:type==Type.FOOD||type==Type.SHIELD||Model.powerup(type)?0:5,type==Type.FOOD?8:0,type==Type.SHIELD?10:type==Type.MUSHROOM?1:0);
        CATALOG.put(id,model);if(save())return id;CATALOG.clear();CATALOG.putAll(previous);return "";
    }
    static synchronized boolean transferExisting(Model expected,String name,String serialized){
        if(!PartyGamesClient.authorizedDeveloper()||expected==null||!transferName(name))return false;
        ItemStack itemStack=exactTransfer(serialized);if(itemStack.isEmpty())return false;
        load();var choices=transferTargets();Model original=resolve(choices,expected.id());
        if(!expected.equals(original)||choices.stream().anyMatch(m->!m.id().equals(expected.id())&&m.name().equalsIgnoreCase(name)))return false;
        var previous=new LinkedHashMap<>(CATALOG);materializeDefaultCatalog();
        // All gameplay configuration (including rarity, damage, timing and stack limits) remains
        // exactly that of the chosen existing role; only name and held-model components change.
        String item=BuiltInRegistries.ITEM.getKey(itemStack.getItem()).toString();
        var copied=new Model(original.id(),name,item,serialized,original.type(),original.rarity(),original.damage(),original.health(),original.shield(),
            original.cooldownTicks(),original.knockback(),original.range(),original.consumeTicks(),original.stackSize(),original.effectTicks());
        CATALOG.put(copied.id(),copied);if(save())return true;CATALOG.clear();CATALOG.putAll(previous);return false;
    }
    public static synchronized boolean update(Model model){
        if(!PartyGamesClient.authorizedDeveloper())return false;
        load();Model previous=CATALOG.get(model.id());if(previous==null)return false;
        CATALOG.put(model.id(),model);if(save())return true;CATALOG.put(previous.id(),previous);return false;
    }
    public static synchronized boolean delete(String id){
        if(!PartyGamesClient.authorizedDeveloper())return false;
        load();Model previous=CATALOG.remove(id);if(previous==null)return false;
        if(save())return true;CATALOG.put(id,previous);return false;
    }
    public static synchronized void startRound(){
        load();ROUND.clear();ROUND.putAll(CATALOG);HungerBulletCosmetic.beginRound();
        if(ROUND.isEmpty()){
            defaults().forEach(m->ROUND.put(m.id(),m));
        }
        // Custom saved models replace the corresponding built-in powerup category.
        for(Model model:powerupDefaults())if(ROUND.values().stream().noneMatch(m->m.type()==model.type()))
            ROUND.put(model.id(),model);
    }
    private static List<Model> powerupDefaults(){
        return List.of(new Model("BIG_MUSHROOM","Big Mushroom","minecraft:red_mushroom","",Type.MUSHROOM,Rarity.RARE,0,0,1),
            new Model("MINI_MUSHROOM","Mini Mushroom","minecraft:brown_mushroom","",Type.MINI_MUSHROOM,Rarity.EPIC,0,0,0),
            new Model("JETPACK","Jetpack","minecraft:firework_rocket","",Type.JETPACK,Rarity.LEGENDARY,0,0,0));
    }
    private static List<Model> defaults(){
        return List.of(new Model("WOODEN_SWORD","Wooden Sword","minecraft:wooden_sword","",Type.SWING,Rarity.COMMON,5,0,0),
            new Model("STONE_SWORD","Stone Sword","minecraft:stone_sword","",Type.SWING,Rarity.UNCOMMON,7,0,0),
            new Model("DIAMOND_SWORD","Diamond Sword","minecraft:diamond_sword","",Type.SWING,Rarity.RARE,9,0,0),
            new Model("GOLDEN_APPLE","Healing Apple","minecraft:golden_apple","",Type.FOOD,Rarity.UNCOMMON,0,10,0),
            new Model("SHIELD","Shield","minecraft:shield","",Type.SHIELD,Rarity.COMMON,0,0,10),
            new Model("GRENADE","Grenade","minecraft:fire_charge","",Type.GRENADE,Rarity.EPIC,12,0,0));
    }
    static Model resolve(List<Model> models,String name){
        if(name==null||name.isBlank())return null;
        for(Model m:models)if(m.id().equalsIgnoreCase(name))return m;
        List<Model> matches=models.stream().filter(m->m.name().equalsIgnoreCase(name)).toList();
        return matches.size()==1?matches.get(0):null;
    }
    static synchronized List<String> grantNames(){
        load();var choices=new java.util.LinkedHashSet<String>();
        CATALOG.values().forEach(m->choices.add(m.name()));ROUND.values().forEach(m->choices.add(m.name()));return List.copyOf(choices);
    }
    static synchronized Model grantModel(String name,boolean training){
        if(training){
            load();Model selected=resolve(List.copyOf(CATALOG.values()),name);
            if(selected!=null){ROUND.put(selected.id(),selected);return selected;}
        }
        return resolve(List.copyOf(ROUND.values()),name);
    }
    public static synchronized List<Model> roundModels(){return List.copyOf(ROUND.values());}
    public static synchronized Model roundModel(String id){return ROUND.get(id);}
    public static synchronized Model loot(boolean rare,Random random){
        if(ROUND.isEmpty())return null;
        var groups=new java.util.EnumMap<Rarity,List<Model>>(Rarity.class);
        boolean allowPotions=HungerRules.allowPotionDrop(rare,random);
        for(Model m:ROUND.values())if(allowPotions||!HungerRules.potionLoot(m.itemId(),m.name(),m.type()==Type.SHIELD))groups.computeIfAbsent(m.rarity(),r->new ArrayList<>()).add(m);
        if(groups.isEmpty())for(Model m:ROUND.values())groups.computeIfAbsent(m.rarity(),r->new ArrayList<>()).add(m);
        boolean[] available=new boolean[Rarity.values().length];
        for(Rarity r:groups.keySet())available[r.ordinal()]=true;
        int choice=HungerRules.chooseRarity(rare,available,random);
        if(choice<0)return null;
        var group=groups.get(Rarity.values()[choice]);
        return group.get(random.nextInt(group.size()));
    }
    public static synchronized JsonArray snapshot(){
        return GSON.toJsonTree(ROUND.values()).getAsJsonArray();
    }
    public static synchronized void applySnapshot(JsonArray array){
        if(array==null)return;
        Map<String,Model> next=new LinkedHashMap<>();
        try{
            for(var value:array){if(next.size()>=256)break;Model model=GSON.fromJson(value,Model.class);
                if(model!=null&&model.id()!=null&&model.type()!=null&&model.rarity()!=null)next.put(model.id(),model);}
            ROUND.clear();ROUND.putAll(next);
        }catch(RuntimeException ignored){}
    }
}
