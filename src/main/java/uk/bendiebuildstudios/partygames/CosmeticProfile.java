package uk.bendiebuildstudios.partygames;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.List;
import java.util.HashSet;
import java.util.Set;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;

/** Local saved wallet and cosmetic ownership. Currency is called Bingold. */
public final class CosmeticProfile {
    private static final Properties DATA = new Properties();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("party-games-cosmetics.properties");
    private static final Path DEV_FILE = FILE.resolveSibling("party-games-cosmetics-dev.properties");
    private static boolean loaded;
    private static Path profileFile(){return developerUnlocks?DEV_FILE:FILE;}
    private static final List<String> EQUIPMENT_KEYS=List.of("equipped","equippedAccessory","equippedSoundPack","checkerPiece","checkerBoard","particleEffect","stampColour","cardColour","crateAnimation","buildBattleWall","tntSkin");
    private static boolean developerUnlocks;
    private static long plunderExpiresAt;
    private static final Set<String> PLUNDER_OWNED = new HashSet<>();
    private static final Map<String, Integer> PLUNDER_CRATES = new HashMap<>();
    private static int PLUNDER_KEYS;
    private static String lastCrateReward = "";
    private static long rideOwnershipEpoch;
    private CosmeticProfile() {}

    /** Starts a two-minute shop token. Purchases made during it are temporary; crate rewards are not. */
    public static synchronized boolean activatePlunderToken() {
        load();
        expirePlunderTokenIfNeeded();
        Properties before = new Properties();
        before.putAll(DATA);
        var owned = new HashSet<>(PLUNDER_OWNED);
        var crates = new HashMap<>(PLUNDER_CRATES);
        int keys = PLUNDER_KEYS;
        long expiry = plunderExpiresAt;
        if (plunderExpiresAt <= System.currentTimeMillis()) {
            for(String key:DATA.stringPropertyNames())if(EQUIPMENT_KEYS.contains(key)||key.startsWith("equippedAccessory.")||key.startsWith("rideEquip."))
                DATA.setProperty("plunderBefore."+key,DATA.getProperty(key));
            PLUNDER_OWNED.clear();
            PLUNDER_CRATES.clear();
            PLUNDER_KEYS = 0;
        }
        plunderExpiresAt = System.currentTimeMillis() + 120_000L;
        DATA.setProperty("plunderExpiresAt", Long.toString(plunderExpiresAt));
        // Unlock pass cosmetics as temporary ownership, without modifying XP or receipts.
        for(int tier=1;tier<=60;tier++)for(int slot=0;slot<2;slot++){
            String reward=battlePassReward(tier,slot);
            if(reward.matches("[a-z0-9_]{1,64}")&&!reward.equals("crate_key")&&!reward.equals("name_tag")&&!permanentOwned(reward))PLUNDER_OWNED.add(reward);
        }
        for(var hat:customHats())if("battlepass".equals(hat.availability())&&!permanentOwned(hat.id()))PLUNDER_OWNED.add(hat.id());
        if (PLUNDER_OWNED.isEmpty()) DATA.remove("plunderOwned");
        else DATA.setProperty("plunderOwned", String.join(",", PLUNDER_OWNED));
        if (PLUNDER_KEYS <= 0) DATA.remove("plunderKeys");
        else DATA.setProperty("plunderKeys", Integer.toString(PLUNDER_KEYS));
        for (var entry : PLUNDER_CRATES.entrySet())
            DATA.setProperty("plunderCrateCount." + entry.getKey(), Integer.toString(entry.getValue()));
        if (save()){rideOwnershipEpoch++;return true;}
        DATA.clear(); DATA.putAll(before);
        PLUNDER_OWNED.clear(); PLUNDER_OWNED.addAll(owned);
        PLUNDER_CRATES.clear(); PLUNDER_CRATES.putAll(crates);
        PLUNDER_KEYS = keys;
        plunderExpiresAt = expiry;
        return false;
    }

    public static synchronized int plunderSecondsRemaining() {
        load();
        expirePlunderTokenIfNeeded();
        return (int)Math.max(0L, (plunderExpiresAt - System.currentTimeMillis() + 999L) / 1000L);
    }

    public static synchronized boolean anyPlunderActive(){
        if(plunderSecondsRemaining()>0)return true;
        if(!developerUnlocks||!Files.exists(FILE))return false;
        try(var in=Files.newInputStream(FILE)){Properties regular=new Properties();regular.load(in);
            return Long.parseLong(regular.getProperty("plunderExpiresAt","0"))>System.currentTimeMillis();}
        catch(Exception e){return true;}
    }
    public static synchronized void tick() {
        load();
        expirePlunderTokenIfNeeded();
    }

    private static boolean plunderActive() {
        expirePlunderTokenIfNeeded();
        return plunderExpiresAt > System.currentTimeMillis();
    }

    private static void grantOwnership(String id) {
        if (Boolean.parseBoolean(DATA.getProperty("owned."+id,"false")))return;
        if (permanentOwned(id)) return;
        if (plunderActive()) {
            PLUNDER_OWNED.add(id);
            DATA.setProperty("plunderOwned", String.join(",", PLUNDER_OWNED));
            save();
        } else DATA.setProperty("owned." + id, "true");
    }

    private static void expirePlunderTokenIfNeeded() {
        if (plunderExpiresAt <= 0L || System.currentTimeMillis() < plunderExpiresAt) return;
        String pet = DATA.getProperty("equipped", "");
        String accessory = DATA.getProperty("equippedAccessory", "");
        String sound = DATA.getProperty("equippedSoundPack", "");
        String piece = DATA.getProperty("checkerPiece", "");
        String board = DATA.getProperty("checkerBoard", "");
        String particles = DATA.getProperty("particleEffect", "");
        String stamp = DATA.getProperty("stampColour", "");
        String card = DATA.getProperty("cardColour", "");
        if (PLUNDER_OWNED.contains(pet)) DATA.setProperty("equipped", DATA.getProperty("plunderBefore.equipped", "wolf"));
        if (PLUNDER_OWNED.contains(accessory)) DATA.setProperty("equippedAccessory", DATA.getProperty("plunderBefore.equippedAccessory", ""));
        for (String key : new java.util.ArrayList<>(DATA.stringPropertyNames())) {
            if (key.startsWith("equippedAccessory.") && PLUNDER_OWNED.contains(DATA.getProperty(key, ""))){
                if(DATA.containsKey("plunderBefore."+key))DATA.setProperty(key,DATA.getProperty("plunderBefore."+key));else DATA.remove(key);
            }
        }
        if (PLUNDER_OWNED.contains(sound)) DATA.setProperty("equippedSoundPack", DATA.getProperty("plunderBefore.equippedSoundPack", "sound_default"));
        if (PLUNDER_OWNED.contains(piece)) DATA.setProperty("checkerPiece", DATA.getProperty("plunderBefore.checkerPiece", "checker_piece_classic"));
        if (PLUNDER_OWNED.contains(board)) DATA.setProperty("checkerBoard", DATA.getProperty("plunderBefore.checkerBoard", "checker_board_classic"));
        if(PLUNDER_OWNED.contains(DATA.getProperty("buildBattleWall","")))DATA.setProperty("buildBattleWall",DATA.getProperty("plunderBefore.buildBattleWall","buildbattle_wall_classic"));
        if (PLUNDER_OWNED.contains(particles)) DATA.setProperty("particleEffect", DATA.getProperty("plunderBefore.particleEffect", "particle_hearts"));
        if (PLUNDER_OWNED.contains(stamp)) DATA.setProperty("stampColour", DATA.getProperty("plunderBefore.stampColour", "stamp_green"));
        if (PLUNDER_OWNED.contains(card)) DATA.setProperty("cardColour", DATA.getProperty("plunderBefore.cardColour", "card_midnight"));
        if(PLUNDER_OWNED.contains(DATA.getProperty("crateAnimation","")))DATA.setProperty("crateAnimation",DATA.getProperty("plunderBefore.crateAnimation","animation_chest"));
        if(PLUNDER_OWNED.contains(DATA.getProperty("tntSkin","")))DATA.setProperty("tntSkin",DATA.getProperty("plunderBefore.tntSkin",TntTagCatalog.CLASSIC));
        for(String key:new java.util.ArrayList<>(DATA.stringPropertyNames()))if(key.startsWith("rideEquip.")&&PLUNDER_OWNED.contains(DATA.getProperty(key,""))){if(DATA.containsKey("plunderBefore."+key))DATA.setProperty(key,DATA.getProperty("plunderBefore."+key));else DATA.remove(key);}
        for(String key:new java.util.ArrayList<>(DATA.stringPropertyNames())){
            if(!key.startsWith("plunderBefore."))continue;
            String original=key.substring("plunderBefore.".length());
            DATA.remove(key);
        }
        PLUNDER_OWNED.clear();
        PLUNDER_CRATES.clear();
        PLUNDER_KEYS = 0;
        plunderExpiresAt = 0L;
        DATA.remove("plunderOwned");
        DATA.remove("plunderExpiresAt");
        DATA.remove("plunderKeys");
        for (String key : new java.util.ArrayList<>(DATA.stringPropertyNames()))
            if (key.startsWith("plunderCrateCount.")||key.startsWith("borrowed.")) DATA.remove(key);
        save();rideOwnershipEpoch++;
    }

    private static synchronized void load() {
        if (loaded) return;
        loaded = true;
        try {
            if (Files.exists(profileFile())) {
                try (var input = Files.newInputStream(profileFile())) { DATA.load(input); }
                try { plunderExpiresAt = Long.parseLong(DATA.getProperty("plunderExpiresAt", "0")); }
                catch (NumberFormatException ignored) { plunderExpiresAt = 0L; }
                String temporary = DATA.getProperty("plunderOwned", "");
                if (!temporary.isBlank()) PLUNDER_OWNED.addAll(java.util.Arrays.asList(temporary.split(",")));
                try { PLUNDER_KEYS = Integer.parseInt(DATA.getProperty("plunderKeys", "0")); }
                catch (NumberFormatException ignored) { PLUNDER_KEYS = 0; }
                for (String key : DATA.stringPropertyNames()) {
                    if (!key.startsWith("plunderCrateCount.")) continue;
                    try {
                        PLUNDER_CRATES.put(key.substring("plunderCrateCount.".length()),
                            Integer.parseInt(DATA.getProperty(key, "0")));
                    } catch (NumberFormatException ignored) { }
                }
            } else {
                DATA.setProperty("bingold", "300");
                // Brand-new profiles start with the new paid catalogue, not a legacy grant.
                RideOwnershipMask.grandfather(DATA,List.of());
                save();
            }
            // Every player starts with one free companion so the pet feature
            // is visible immediately without needing to buy a cosmetic.
            if (!DATA.containsKey("equipped") || DATA.getProperty("equipped", "").isBlank()) {
                DATA.setProperty("owned.wolf", "true");
                DATA.setProperty("equipped", "wolf");
                save();
            }
        } catch (IOException | IllegalArgumentException ignored) {
            DATA.putIfAbsent("bingold", "300");
            DATA.setProperty("owned.wolf", "true");
            DATA.setProperty("equipped", "wolf");
        }
    }

    private static synchronized boolean save() {
        try {
            Path file=profileFile();Files.createDirectories(file.getParent());
            Path temp=file.resolveSibling(file.getFileName()+".tmp");
            try (var output = Files.newOutputStream(temp)) { DATA.store(output, "Minecraft Party Games cosmetics"); }
            try{Files.move(temp,file,java.nio.file.StandardCopyOption.REPLACE_EXISTING,java.nio.file.StandardCopyOption.ATOMIC_MOVE);}
            catch(java.nio.file.AtomicMoveNotSupportedException e){Files.move(temp,file,java.nio.file.StandardCopyOption.REPLACE_EXISTING);}
            return true;
        } catch (IOException ignored) {return false;}
    }

    public static synchronized int shopPrice(String id, int defaultPrice) {
        load();
        if(isCustomHat(id)){var hat=customHat(id);if(hat!=null)return hat.price();}
        try { return Math.max(0, Integer.parseInt(catalogValue("cosmeticPrice."+id,Integer.toString(defaultPrice)))); }
        catch (NumberFormatException ignored) { return defaultPrice; }
    }

    public static synchronized int cosmeticTier(String id) {
        load();
        if(isCustomHat(id)){var hat=customHat(id);return hat==null?0:hat.tier();}
        try { return Math.max(0, Integer.parseInt(catalogValue("cosmeticTier."+id,"0"))); }
        catch (NumberFormatException ignored) { return 0; }
    }

    public static synchronized String cosmeticCrate(String id) {
        load();
        return catalogValue("cosmeticCrate."+id,"none");
    }

    public static synchronized boolean setCosmeticPrice(String id, int price) {
        load();
        if (id == null || id.isBlank() || price < 0 || price > 1_000_000) return false;
        if(isCustomHat(id)){
            var hat=customHat(id);if(hat==null)return false;
            return writeCustomHat(hat.id(),hat.name(),hat.itemId(),hat.model(),"shop",price,0);
        }
        return putCatalog("cosmeticPrice."+id,Integer.toString(price));
    }

    public static synchronized boolean setCosmeticTier(String id, int tier) {
        load();
        if (id == null || id.isBlank() || tier < 0 || tier > 60) return false;
        if(isCustomHat(id)){
            var hat=customHat(id);if(hat==null)return false;
            return writeCustomHat(hat.id(),hat.name(),hat.itemId(),hat.model(),tier>0?"battlepass":"shop",hat.price(),tier);
        }
        return putCatalog("cosmeticTier."+id,Integer.toString(tier));
    }

    public static synchronized boolean setCosmeticCrate(String id, String crateId) {
        load();
        if (id == null || id.isBlank() || crateId == null
                || !List.of("none", "crate_companion", "crate_rare", "crate_mythic").contains(crateId)) return false;
        if(isCustomHat(id)){
            if(customHat(id)==null)return false;
            readCatalog();CATALOG.setProperty("cosmeticCrate."+id,crateId);CATALOG.setProperty("cosmeticCrateWeight."+id,"1");
            return saveCatalog();
        }
        readCatalog();Properties before=new Properties();before.putAll(CATALOG);
        CATALOG.setProperty("cosmeticCrate."+id,crateId);CATALOG.setProperty("cosmeticCrateWeight."+id,"1");
        if(saveCatalog())return true;
        CATALOG.clear();CATALOG.putAll(before);return false;
    }

    public static synchronized int bingold() {
        load();
        if(developerUnlocks)return 999_999_999;
        try{return Math.max(0,Integer.parseInt(DATA.getProperty("bingold","300")));}catch(NumberFormatException ignored){return 300;}
    }

    public static synchronized int wins() {
        load();
        try { return Math.max(0, Integer.parseInt(DATA.getProperty("wins", "0").trim())); }
        catch (NumberFormatException ignored) { return 0; }
    }

    public static synchronized int cardColourWinsRequired(String id) {
        return switch (id) {
            case "card_ocean" -> 3;
            case "card_rose" -> 8;
            case "card_gold" -> 20;
            default -> 0;
        };
    }

    public static synchronized int soundPackWinsRequired(String id) {
        return switch (id) {
            case "sound_wolf" -> 5;
            case "sound_dragon" -> 15;
            default -> 0;
        };
    }

    /** Developer purchases/claims never modify the regular player save. */
    public static synchronized void setDeveloperUnlocks(boolean enabled) {
        load();
        if(developerUnlocks==enabled)return;
        save();
        if(enabled&&!Files.exists(DEV_FILE)){
            try{Files.copy(FILE,DEV_FILE);}catch(IOException ignored){}
        }
        developerUnlocks=enabled;rideOwnershipEpoch++;
        loaded=false;DATA.clear();PLUNDER_OWNED.clear();PLUNDER_CRATES.clear();PLUNDER_KEYS=0;plunderExpiresAt=0;
        load();
        expirePlunderTokenIfNeeded();
    }
    public static synchronized boolean developerMode(){return developerUnlocks;}
    private static boolean permanentOwned(String id){
        return Boolean.parseBoolean(DATA.getProperty("owned."+id,"false")) ||
            List.of("sound_default","checker_piece_classic","checker_board_classic","particle_hearts","stamp_green","card_midnight","animation_chest","wolf","buildbattle_wall_classic","ride_saber_classic","ride_block_classic","ride_environment_classic","tnt_skin_classic").contains(id);
    }
    private static void migrateLegacyPass(){
        if(DATA.containsKey("manualPassVersion"))return;
        int wins=wins();
        for(String id:List.of("card_ocean","card_rose","card_gold"))if(wins>=cardColourWinsRequired(id))DATA.setProperty("owned."+id,"true");
        for(String id:List.of("sound_wolf","sound_dragon"))if(wins>=soundPackWinsRequired(id))DATA.setProperty("owned."+id,"true");
        if(wins>=60)DATA.setProperty("owned.deadpool_pet","true");
        for(String key:new java.util.ArrayList<>(DATA.stringPropertyNames()))if(key.startsWith("cosmeticTier.")){
            String id=key.substring("cosmeticTier.".length());
            if(cosmeticTier(id)>0&&wins>=cosmeticTier(id))DATA.setProperty("owned."+id,"true");
        }
        DATA.setProperty("manualPassVersion","2");
        save();
    }
    /** Permanent accomplishment, never granted by temporary Plunder or developer unlocks. */
    static synchronized boolean deadpoolKatanasEarned(){load();return Boolean.parseBoolean(DATA.getProperty("ride.challenge.deadpoolKatanas","false"));}
    static synchronized boolean hasPermanentDeadpoolPack(){load();return permanentOwned("ride_environment_deadpool");}
    static synchronized boolean earnDeadpoolKatanas(){
        load();expirePlunderTokenIfNeeded();
        if(!permanentOwned("ride_environment_deadpool")||deadpoolKatanasEarned())return false;
        String key="ride.challenge.deadpoolKatanas",previous=DATA.getProperty(key);DATA.setProperty(key,"true");
        if(save()){rideOwnershipEpoch++;return true;}
        if(previous==null)DATA.remove(key);else DATA.setProperty(key,previous);return false;
    }

    public static synchronized boolean isOwned(String id) {
        load();expirePlunderTokenIfNeeded();migrateLegacyPass();
        if(id==null||id.isBlank()||(isCustomHat(id)&&customHat(id)==null))return false;
        if(RideOwnershipMask.masked(DATA,id))return PLUNDER_OWNED.contains(id);
        return developerUnlocks || PLUNDER_OWNED.contains(id)||permanentOwned(id);
    }

    public static synchronized String equipped() {
        load();
        return DATA.getProperty("equipped", "");
    }

    public static synchronized void setPetHatItem(String itemId) {
        setPetHatItem(itemId, itemId);
    }

    public static synchronized void setPetHatItem(String itemId, String displayName) {
        setPetHatItem(itemId, displayName, "shop", 0);
    }

    /** Saves the held hat item and where it should be offered: shop price or Battle Pass tier. */
    public static synchronized void setPetHatItem(String itemId, String displayName, String availability, int value) {
        load();
        if (itemId == null || itemId.isBlank()) {
            DATA.remove("petHatItem");
            DATA.remove("petHatName");
            DATA.remove("petHatModel");
            DATA.remove("petHatAvailability");
            DATA.remove("petHatValue");
            DATA.remove("cosmeticPrice.custom_pet_hat");
            DATA.remove("cosmeticTier.custom_pet_hat");
        } else {
            DATA.setProperty("petHatItem", itemId);
            DATA.setProperty("petHatName", displayName == null || displayName.isBlank() ? itemId : displayName);
            DATA.setProperty("petHatAvailability", availability == null ? "shop" : availability);
            DATA.setProperty("petHatValue", Integer.toString(Math.max(0, value)));
            if ("battlepass".equalsIgnoreCase(availability)) {
                DATA.setProperty("cosmeticTier.custom_pet_hat", Integer.toString(Math.max(1, Math.min(60, value))));
            } else {
                DATA.setProperty("cosmeticPrice.custom_pet_hat", Integer.toString(Math.max(0, value)));
                DATA.setProperty("cosmeticTier.custom_pet_hat", "0");
            }
        }
        readCatalog();
        for(String key:List.of("petHatItem","petHatName","petHatAvailability","petHatValue","cosmeticPrice.custom_pet_hat","cosmeticTier.custom_pet_hat")){
            if(DATA.containsKey(key))CATALOG.setProperty(key,DATA.getProperty(key));else CATALOG.remove(key);
        }
        if(itemId==null||itemId.isBlank())CATALOG.remove("petHatModel");
        saveCatalog();
        save();
    }

    private static String hatProperty(String key,String fallback){readCatalog();return CATALOG.getProperty(key,DATA.getProperty(key,fallback));}
    private static boolean saveCatalog(){CATALOG.setProperty("sync.dirty","true");return persistCatalog();}
    private static boolean persistCatalog(){
        try{
            Files.createDirectories(CATALOG_FILE.getParent());Path temp=CATALOG_FILE.resolveSibling(CATALOG_FILE.getFileName()+".tmp");
            try(var out=Files.newOutputStream(temp)){CATALOG.store(out,"Party Games model catalog");}
            try{Files.move(temp,CATALOG_FILE,java.nio.file.StandardCopyOption.REPLACE_EXISTING,java.nio.file.StandardCopyOption.ATOMIC_MOVE);}
            catch(java.nio.file.AtomicMoveNotSupportedException e){Files.move(temp,CATALOG_FILE,java.nio.file.StandardCopyOption.REPLACE_EXISTING);}
            return true;
        }catch(IOException ignored){return false;}
    }
    public static synchronized String petHatAvailability() {
        load();
        return hatProperty("petHatAvailability", "shop");
    }

    public static synchronized int petHatValue() {
        load();
        try { return Integer.parseInt(hatProperty("petHatValue", "0")); }
        catch (NumberFormatException ignored) { return 0; }
    }

    public static synchronized String petHatItem() {
        load();
        return hatProperty("petHatItem", "");
    }

    /** Shared, local visual overrides; independent of wallet and developer sandbox. */
    public static synchronized String menuIconModel(String id){
        readCatalog();return CATALOG.getProperty("menuIcon."+id,"");
    }
    public static synchronized boolean setMenuIconModel(String id,String model){
        if(id==null||!id.matches("[a-z0-9_]{1,48}")||model==null)return false;
        readCatalog();String key="menuIcon."+id,previous=CATALOG.getProperty(key);
        if(model.isBlank())CATALOG.remove(key);else CATALOG.setProperty(key,model);
        if(saveCatalog())return true;
        if(previous==null)CATALOG.remove(key);else CATALOG.setProperty(key,previous);
        return false;
    }
    public static synchronized boolean setCrateModel(String type, String model){
        load();readCatalog();
        if(!List.of("all","companion","rare","mythic").contains(type)||model.isBlank())return false;
        Properties before=new Properties();before.putAll(CATALOG);
        if(type.equals("all"))for(String id:List.of("companion","rare","mythic"))CATALOG.setProperty("crateModel."+id,model);
        else CATALOG.setProperty("crateModel."+type,model);
        if(saveCatalog())return true;
        CATALOG.clear();CATALOG.putAll(before);return false;
    }
    public static synchronized void resetCrateModels(){
        load();readCatalog();for(String id:List.of("companion","rare","mythic"))CATALOG.remove("crateModel."+id);saveCatalog();
    }
    static synchronized String crateModelSnapshot(String id){load();readCatalog();return CATALOG.getProperty("crateModel."+id.replace("crate_",""),"");}
    public static synchronized net.minecraft.world.item.ItemStack crateModel(String id){
        load();readCatalog();String type=id.replace("crate_","");
        return HeldModel.decode(CATALOG.getProperty("crateModel."+type,""),"minecraft:air");
    }
    public static synchronized void setPetHatModel(String model){load();readCatalog();CATALOG.setProperty("petHatModel",model);saveCatalog();}
    public static synchronized net.minecraft.world.item.ItemStack petHatStack(){load();return HeldModel.decode(hatProperty("petHatModel",""),petHatItem());}
    public static synchronized String petHatName() {
        load();
        return hatProperty("petHatName", petHatItem());
    }

    /** Each named hat has a stable ID and its own held-item snapshot and availability. */
    public record CustomHat(String id,String name,String itemId,String model,String availability,int price,int tier){}
    public record HatFit(double height,double scale,double x,double z,double rotation){
        public HatFit(double height,double scale){this(height,scale,0,0,0);}
    }
    static synchronized HatFit adjustment(String pet,String id){
        readCatalog();
        try{
            String[] v=CATALOG.getProperty("adjust."+id+"."+pet,"").split(",");
            double[] d=new double[5];
            for(int i=0;i<5;i++){
                d[i]=Double.parseDouble(v[i]);
                if(!Double.isFinite(d[i])||Math.abs(d[i])>(i==4?180:2))return null;
            }
            return d[1]<.1?null:new HatFit(d[0],d[1],d[2],d[3],d[4]);
        }catch(RuntimeException ignored){return null;}
    }
    static synchronized boolean saveAdjustment(String pet,String id,HatFit fit){
        readCatalog();
        String key="adjust."+id+"."+pet;
        String old=CATALOG.getProperty(key);
        if(fit==null)CATALOG.remove(key);
        else CATALOG.setProperty(key,fit.height()+","+fit.scale()+","+fit.x()+","+fit.z()+","+fit.rotation());
        if(saveCatalog())return true;
        if(old==null)CATALOG.remove(key);else CATALOG.setProperty(key,old);
        return false;
    }
    public static boolean isCustomHat(String id){return id!=null&&(id.equals("custom_pet_hat")||id.startsWith("custom_pet_hat_"));}
    private static int catalogInt(String key,int fallback){try{return Integer.parseInt(CATALOG.getProperty(key,Integer.toString(fallback)));}catch(NumberFormatException ex){return fallback;}}
    public static synchronized CustomHat customHat(String id){
        load();readCatalog();if(!isCustomHat(id))return null;
        String key="hat."+id+".";
        if(CATALOG.containsKey(key+"name")){
            if(Boolean.parseBoolean(CATALOG.getProperty(key+"deleted","false")))return null;
            String item=CATALOG.getProperty(key+"item","");
            if(item.isBlank())return null;
            return new CustomHat(id,CATALOG.getProperty(key+"name",id),item,CATALOG.getProperty(key+"model",""),CATALOG.getProperty(key+"availability","shop"),
                Math.max(0,catalogInt(key+"price",0)),Math.max(0,Math.min(60,catalogInt(key+"tier",0))));
        }
        if(id.equals("custom_pet_hat")&&!Boolean.parseBoolean(CATALOG.getProperty("legacyHatRemoved","false"))&&!petHatItem().isBlank())
            return new CustomHat(id,petHatName(),petHatItem(),hatProperty("petHatModel",""),petHatAvailability(),
                "shop".equals(petHatAvailability())?petHatValue():0,"battlepass".equals(petHatAvailability())?Math.max(1,Math.min(60,petHatValue())):0);
        return null;
    }
    public static synchronized List<CustomHat> customHats(){
        load();readCatalog();var ids=new java.util.TreeSet<String>();ids.add("custom_pet_hat");
        for(String key:CATALOG.stringPropertyNames())if(key.startsWith("hat.")&&key.endsWith(".name"))ids.add(key.substring(4,key.length()-5));
        return ids.stream().map(CosmeticProfile::customHat).filter(java.util.Objects::nonNull).toList();
    }
    public static synchronized List<String> customHatIds(){return customHats().stream().map(CustomHat::id).toList();}
    public static synchronized CustomHat findCustomHat(String name){
        return customHats().stream().filter(h->h.id().equalsIgnoreCase(name)||h.name().equalsIgnoreCase(name)).findFirst().orElse(null);
    }
    private static boolean writeCustomHat(String id,String name,String item,String model,String availability,int price,int tier){
        readCatalog();Properties previous=new Properties();previous.putAll(CATALOG);
        String key="hat."+id+".";
        CATALOG.setProperty(key+"name",name);CATALOG.setProperty(key+"item",item);CATALOG.setProperty(key+"model",model);
        CATALOG.setProperty(key+"availability",availability);CATALOG.setProperty(key+"price",Integer.toString(price));CATALOG.setProperty(key+"tier",Integer.toString(tier));
        CATALOG.remove(key+"deleted");
        if(saveCatalog())return true;
        CATALOG.clear();CATALOG.putAll(previous);return false;
    }
    public static synchronized String registerCustomHat(String name,String item,String model,String destination,int value){
        load();if(name==null||name.isBlank()||name.length()>48||item==null||item.isBlank()||model==null||model.isBlank()
            ||!List.of("shop","battlepass").contains(destination)||value<0||("battlepass".equals(destination)&&(value<1||value>60))||value>1_000_000)return "";
        var old=findCustomHat(name);String id;
        if(old!=null)id=old.id();
        else{
            String safe=name.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9_]+","_").replaceAll("^_+|_+$","");
            if(safe.isBlank())safe="hat";if(safe.length()>32)safe=safe.substring(0,32);
            id="custom_pet_hat_"+safe+"_"+java.util.UUID.nameUUIDFromBytes(name.toLowerCase(java.util.Locale.ROOT).getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString().substring(0,8);
        }
        int price="shop".equals(destination)?value:old==null?0:old.price(),tier="battlepass".equals(destination)?value:0;
        return writeCustomHat(id,name,item,model,destination,price,tier)?id:"";
    }
    public static synchronized boolean removeCustomHat(String name){
        var hat=findCustomHat(name);if(hat==null)return false;
        // Keep a tombstone and the ownership receipt; never silently delete another hat.
        String key="hat."+hat.id()+".";Properties previous=new Properties();previous.putAll(CATALOG);
        CATALOG.setProperty(key+"name",hat.name());CATALOG.setProperty(key+"deleted","true");
        if(!saveCatalog()){CATALOG.clear();CATALOG.putAll(previous);return false;}
        for(String k:new java.util.ArrayList<>(DATA.stringPropertyNames()))if((k.equals("equippedAccessory")||k.startsWith("equippedAccessory."))&&hat.id().equals(DATA.getProperty(k)))DATA.remove(k);
        save();return true;
    }
    public static synchronized net.minecraft.world.item.ItemStack petHatStack(String id){
        var hat=customHat(id);return hat==null?HeldModel.decode("","minecraft:air"):HeldModel.decode(hat.model(),hat.itemId());
    }
    public static synchronized HatFit hatFit(String pet,String id){
        readCatalog();String key="hatFit."+id+"."+pet;
        try{
            String[] values=CATALOG.getProperty(key,"").split(",");
            double h=Double.parseDouble(values[0]),scale=Double.parseDouble(values[1]);
            if(Double.isFinite(h)&&Double.isFinite(scale)&&h>=-1&&h<=2&&scale>=.1&&scale<=2)return new HatFit(h,scale);
        }catch(RuntimeException ignored){}
        return new HatFit(.31,.62);
    }
    public static synchronized boolean setHatFit(String pet,String id,double height,double scale){
        if(pet==null||!pet.matches("[a-z0-9_]{1,48}")||customHat(id)==null||!Double.isFinite(height)||height< -1||height>2||!Double.isFinite(scale)||scale<.1||scale>2)return false;
        String key="hatFit."+id+"."+pet;String previous=CATALOG.getProperty(key);CATALOG.setProperty(key,height+","+scale);
        String adjustmentKey="adjust."+id+"."+pet;
        String old=CATALOG.getProperty(adjustmentKey);
        CATALOG.remove(adjustmentKey);
        if(saveCatalog())return true;
        if(old!=null)CATALOG.setProperty(adjustmentKey,old);
        if(previous==null)CATALOG.remove(key);else CATALOG.setProperty(key,previous);return false;
    }
    public static synchronized String equippedAccessory() {
        return equippedAccessoryForPet(equipped());
    }

    /** Each companion keeps its own costume selection when the active pet changes. */
    public static synchronized String equippedAccessoryForPet(String petId) {
        load();
        String safePet = petId == null ? "" : petId.replaceAll("[^A-Za-z0-9_-]", "_");
        // Migrate the pre-per-pet costume onto the pet that actually wore it.
        if(DATA.containsKey("equippedAccessory")){
            String old=DATA.getProperty("equippedAccessory","");String active=equipped().replaceAll("[^A-Za-z0-9_-]","_");
            if(!old.isBlank()&&!DATA.containsKey("equippedAccessory."+active))DATA.setProperty("equippedAccessory."+active,old);
            DATA.remove("equippedAccessory");save();
        }
        String id=DATA.getProperty("equippedAccessory."+safePet,"");
        return isCustomHat(id)&&customHat(id)==null?"":id;
    }

    public static synchronized String equippedCheckerPiece() {
        load(); return DATA.getProperty("checkerPiece", "checker_piece_classic");
    }
    public static synchronized String equippedTntSkin(){
        load();expirePlunderTokenIfNeeded();String id=DATA.getProperty("tntSkin",TntTagCatalog.CLASSIC);
        return TntTagCatalog.offer(id)!=null&&isOwned(id)?id:TntTagCatalog.CLASSIC;
    }
    public static synchronized boolean buyOrEquipTntSkin(String id,int expectedCost){
        load();expirePlunderTokenIfNeeded();var item=TntTagCatalog.offer(id);if(item==null)return false;
        boolean temporary=plunderActive(),owned=isOwned(id);
        int cost=owned||temporary?0:shopPrice(id,item.price());
        if(cost<0||(expectedCost>=0&&cost!=expectedCost)||cost>bingold())return false;
        Properties before=new Properties();before.putAll(DATA);var oldTemporary=new HashSet<>(PLUNDER_OWNED);
        if(!owned){
            if(temporary){PLUNDER_OWNED.add(id);DATA.setProperty("plunderOwned",String.join(",",PLUNDER_OWNED));}
            else{DATA.setProperty("bingold",Integer.toString(bingold()-cost));DATA.setProperty("owned."+id,"true");}
        }
        DATA.setProperty("tntSkin",id);if(save())return true;
        DATA.clear();DATA.putAll(before);PLUNDER_OWNED.clear();PLUNDER_OWNED.addAll(oldTemporary);return false;
    }
    public static synchronized String equippedBuildBattleWall(){load();expirePlunderTokenIfNeeded();String id=DATA.getProperty("buildBattleWall",BuildBattleWallCatalog.CLASSIC);return BuildBattleWallCatalog.find(id)!=null&&isOwned(id)?id:BuildBattleWallCatalog.CLASSIC;}
    public static synchronized String equippedCheckerBoard() {
        load(); return DATA.getProperty("checkerBoard", "checker_board_classic");
    }
    public static synchronized String equippedParticleEffect() {
        load(); return DATA.getProperty("particleEffect", "particle_hearts");
    }

    /** Sound packs are selected independently of the cosmetic pet companion. */
    public static synchronized String equippedSoundPack() {
        load();
        return DATA.getProperty("equippedSoundPack", "");
    }

    public static synchronized boolean isEquipped(String id) {
        load();
        if (id.startsWith("stamp_")) return id.equals(DATA.getProperty("stampColour", "stamp_green"));
        if (id.startsWith("card_")) return id.equals(DATA.getProperty("cardColour", "card_midnight"));
        if (id.startsWith("accessory_") || isCustomHat(id)) return id.equals(equippedAccessory());
        if (id.startsWith("sound_")) return id.equals(equippedSoundPack());
        if (id.startsWith("checker_piece_")) return id.equals(equippedCheckerPiece());
        if (id.startsWith("checker_board_")) return id.equals(equippedCheckerBoard());
        if (id.startsWith("particle_")) return id.equals(equippedParticleEffect());
        if(id.startsWith("tnt_skin_"))return id.equals(equippedTntSkin());
        if(id.startsWith("buildbattle_wall_"))return id.equals(equippedBuildBattleWall());
        if(id.startsWith("animation_"))return id.equals(crateAnimation());
        return id.equals(equipped());
    }

    public static synchronized int markColour() {
        load();
        return switch (DATA.getProperty("stampColour", "stamp_green")) {
            case "stamp_purple" -> 0xFF984ED9;case "stamp_cyan" -> 0xFF16CFE3;case "stamp_rainbow" -> java.awt.Color.HSBtoRGB((System.currentTimeMillis()%4000)/4000f,.8f,.9f);
            case "stamp_red" -> 0xFFE34B59;
            case "stamp_blue" -> 0xFF398BE8;
            case "stamp_pink" -> 0xFFE879B8;
            case "stamp_gold" -> 0xFFFFC94A;
            default -> 0xFF247A45;
        };
    }

    public static synchronized int cardColour() {
        load();
        return switch (DATA.getProperty("cardColour", "card_midnight")) {
            case "card_coral","card_mint","card_plum","card_sky","card_slate","card_copper" -> swatch(DATA.getProperty("cardColour"));case "card_forest" -> 0xFF215840;case "card_lavender" -> 0xFF705496;case "card_ocean" -> 0xFF163D5A;
            case "card_rose" -> 0xFF63344F;
            case "card_gold" -> 0xFF66501E;
            default -> 0xFF285C9B;
        };
    }

    /** One non-destructive testing layer per local profile. Known crate/pass/gift
     * rewards are not eligible, and real ownership/currency are never removed. */
    public static synchronized long rideOwnershipEpoch(){load();expirePlunderTokenIfNeeded();return rideOwnershipEpoch;}
    public static synchronized boolean rideTestMasked(String id){load();return RideOwnershipMask.masked(DATA,id);}
    static synchronized boolean rideTestActive(){load();return RideOwnershipMask.active(DATA);}
    static synchronized Set<String> rideTestIds(){load();return RideOwnershipMask.masks(DATA);}
    private static Set<String> protectedRideRewards(){
        var ids=new HashSet<String>(RideOwnershipMask.receiptRewards(DATA));
        for(String crate:List.of("crate_companion","crate_rare","crate_mythic"))for(String[] reward:pool(crate,true))
            if(reward.length>0&&RideOwnershipMask.rideId(reward[0]))ids.add(reward[0]);
        for(int tier=1;tier<=60;tier++)for(int slot=0;slot<2;slot++){String id=battlePassReward(tier,slot);if(RideOwnershipMask.rideId(id))ids.add(id);}
        return ids;
    }
    static synchronized RideOwnershipMask.Plan rideOwnershipPlan(java.util.Collection<String> paid){
        load();expirePlunderTokenIfNeeded();return RideOwnershipMask.plan(DATA,paid,protectedRideRewards(),developerUnlocks);
    }
    static synchronized boolean applyRideOwnershipMask(java.util.Collection<String> paid,RideOwnershipMask.Plan expected){
        load();if(anyPlunderActive()||RideOwnershipMask.active(DATA)||expected==null)return false;
        var actual=rideOwnershipPlan(paid);if(!actual.equals(expected))return false;
        Properties before=new Properties();before.putAll(DATA);
        if(!RideOwnershipMask.apply(DATA,actual))return false;
        if(save()){rideOwnershipEpoch++;return true;}
        DATA.clear();DATA.putAll(before);return false;
    }
    static synchronized boolean undoRideOwnershipMask(){
        load();if(anyPlunderActive()||!RideOwnershipMask.active(DATA))return false;
        Properties before=new Properties();before.putAll(DATA);
        if(!RideOwnershipMask.undo(DATA))return false;
        if(save()){rideOwnershipEpoch++;return true;}
        DATA.clear();DATA.putAll(before);return false;
    }
    static synchronized boolean migrateRideSongOwnership(java.util.Collection<String> legacyIds){
        load();Properties before=new Properties();before.putAll(DATA);
        if(!RideOwnershipMask.grandfather(DATA,legacyIds))return true;
        if(save()){rideOwnershipEpoch++;return true;}
        DATA.clear();DATA.putAll(before);return false;
    }
    static synchronized boolean migrateRideSongGroups(java.util.Map<String,Set<String>> legacyIds){
        load();Properties before=new Properties();before.putAll(DATA);
        if(!RideOwnershipMask.migrateGroups(DATA,legacyIds,protectedRideRewards()))return true;
        if(save()){rideOwnershipEpoch++;return true;}
        DATA.clear();DATA.putAll(before);return false;
    }
    /** Ride categories use the same wallet, but never overwrite a pet or another game. */
    public static synchronized String rideEquipment(String category,String fallback){
        load();if(!List.of("saber","block","environment","sound").contains(category))return fallback;
        String id=DATA.getProperty("rideEquip."+category,fallback);
        return id.equals(fallback)||id.startsWith("ride_"+category+"_")&&isOwned(id)?id:fallback;
    }
    public static synchronized boolean buyRideItem(String id,String category,int price){
        load();
        if(!List.of("saber","block","environment","song","sound").contains(category)||id==null||!id.matches("[a-z0-9_-]{1,64}")||!id.startsWith("ride_"+category+"_")||price<0||price>1000000)return false;
        boolean owned=isOwned(id),temporary=plunderActive(),masked=RideOwnershipMask.masked(DATA,id);int balance=bingold();
        if(masked&&!owned&&!temporary)return false; // never charge for temporarily hidden permanent ownership
        if(!owned&&!temporary&&balance<price)return false;
        Properties before=new Properties();before.putAll(DATA);Set<String> priorOwned=new HashSet<>(PLUNDER_OWNED);
        if(!owned){
            if(temporary&&(price>0||masked)){PLUNDER_OWNED.add(id);DATA.setProperty("plunderOwned",String.join(",",PLUNDER_OWNED));}
            else{if(!temporary&&!developerUnlocks)DATA.setProperty("bingold",Integer.toString(balance-price));DATA.setProperty("owned."+id,"true");}
        }
        if(!category.equals("song"))DATA.setProperty("rideEquip."+category,id);
        if(save()){rideOwnershipEpoch++;return true;}
        DATA.clear();DATA.putAll(before);PLUNDER_OWNED.clear();PLUNDER_OWNED.addAll(priorOwned);return false;
    }

    private static boolean validRidePack(Map<String,Integer> prices){
        if(prices==null||prices.size()<2||prices.size()>4)return false;
        for(var e:prices.entrySet())if(!RideOwnershipMask.rideId(e.getKey())||!e.getKey().startsWith("ride_song_")||e.getValue()==null||e.getValue()<0||e.getValue()>1000000)return false;
        return true;
    }
    private static boolean ownedRidePackEntry(String id){
        return RideOwnershipMask.masked(DATA,id)?PLUNDER_OWNED.contains(id):developerUnlocks||PLUNDER_OWNED.contains(id)||permanentOwned(id);
    }
    /** Normal remaining bundle price, ignoring the temporary token for display. */
    static synchronized int rideSongPackPrice(Map<String,Integer> prices){
        load();expirePlunderTokenIfNeeded();migrateLegacyPass();if(!validRidePack(prices))return -1;
        long subtotal=0;
        for(var e:prices.entrySet())if(!ownedRidePackEntry(e.getKey())){
            int p=shopPrice(e.getKey(),e.getValue());if(p<0||p>1000000)return -1;subtotal+=p;
        }
        return RideArtistPacks.discountedTotal(subtotal);
    }
    /** Single atomic transaction for selected paid chart-group entitlements.
     * The supplied expected cost is the amount the user saw before clicking. */
    static synchronized boolean buyRideSongPack(Map<String,Integer> prices,int expectedCost){
        load();expirePlunderTokenIfNeeded();migrateLegacyPass();if(!validRidePack(prices)||expectedCost<0)return false;
        boolean temporary=plunderActive();var missing=new java.util.TreeSet<String>();long subtotal=0;
        for(var e:prices.entrySet()){
            String id=e.getKey();if(ownedRidePackEntry(id))continue;
            if(RideOwnershipMask.masked(DATA,id)&&!temporary)return false;
            int p=shopPrice(id,e.getValue());if(p<0||p>1000000)return false;
            subtotal+=p;missing.add(id);
        }
        int cost=temporary?0:RideArtistPacks.discountedTotal(subtotal);
        if(cost!=expectedCost||cost>bingold())return false;
        if(missing.isEmpty())return true;
        Properties before=new Properties();before.putAll(DATA);Set<String> oldTemporary=new HashSet<>(PLUNDER_OWNED);
        if(temporary){
            PLUNDER_OWNED.addAll(missing);DATA.setProperty("plunderOwned",String.join(",",PLUNDER_OWNED));
        }else{
            DATA.setProperty("bingold",Integer.toString(bingold()-cost));
            for(String id:missing)DATA.setProperty("owned."+id,"true");
        }
        if(save()){rideOwnershipEpoch++;return true;}
        DATA.clear();DATA.putAll(before);PLUNDER_OWNED.clear();PLUNDER_OWNED.addAll(oldTemporary);return false;
    }

    public static synchronized boolean buyOrEquip(String id, int price) {
        load();if(RideOwnershipMask.masked(DATA,id))return false;
        if(id==null||id.isBlank()||price<0)return false;
        if(id.startsWith("tnt_skin_"))return buyOrEquipTntSkin(id,-1);
        if(id.startsWith("buildbattle_wall_"))return buyOrEquipWall(id);
        if(isCustomHat(id)){
            var hat=customHat(id);if(hat==null)return false;
            if(!isOwned(id)){if(!"shop".equals(hat.availability()))return false;price=hat.price();}
        }
        if (id.startsWith("card_")) {
            if (!isOwned(id)) {
                if (!plunderActive()) {
                    if (bingold() < price) return false;
                    DATA.setProperty("bingold", Integer.toString(bingold() - price));
                }
                grantOwnership(id);
            }
            DATA.setProperty("cardColour", id);
            save();
            return true;
        }
        if (id.startsWith("sound_")) {
            if (!isOwned(id)) {
                if (!plunderActive()) {
                    if (bingold() < price) return false;
                    DATA.setProperty("bingold", Integer.toString(bingold() - price));
                }
                grantOwnership(id);
            }
            DATA.setProperty("equippedSoundPack", id);
            save();
            return true;
        }
        if (id.startsWith("particle_")) {
            if (!isOwned(id)) {
                if (!plunderActive()) {
                    if (bingold() < price) return false;
                    DATA.setProperty("bingold", Integer.toString(bingold() - price));
                }
                grantOwnership(id);
            }
            DATA.setProperty("particleEffect", id);
            save();
            return true;
        }
        if (!isOwned(id)) {
            // Plunder makes ordinary shop cosmetics free for its two-minute window.
            // grantOwnership records these as temporary and expiry removes them.
            if (!plunderActive()) {
                if (bingold() < price) return false;
                DATA.setProperty("bingold", Integer.toString(bingold() - price));
            }
            grantOwnership(id);
        }
        if (id.startsWith("animation_")) DATA.setProperty("crateAnimation",id);
        else if (id.startsWith("stamp_")) DATA.setProperty("stampColour", id);
        else if (id.startsWith("card_")) DATA.setProperty("cardColour", id);
        else if (id.startsWith("accessory_") || isCustomHat(id)) {
            String petId = equipped().replaceAll("[^A-Za-z0-9_-]", "_");
            DATA.setProperty("equippedAccessory." + petId, id);
            DATA.remove("equippedAccessory");
        }
        else if (id.startsWith("sound_")) DATA.setProperty("equippedSoundPack", id);
        else if (CheckerCatalog.pack(id)!=null) {
            var pack=CheckerCatalog.pack(id);
            for(String included:pack.contents())grantOwnership(included);
            DATA.setProperty("checkerPiece",pack.pieces().getFirst());
            DATA.setProperty("checkerBoard",pack.boards().getFirst());
        } else if (id.startsWith("checker_piece_")) DATA.setProperty("checkerPiece", id);
        else if (id.startsWith("checker_board_")) DATA.setProperty("checkerBoard", id);
        else if (id.equals("pet_pack_starter")) {
            grantOwnership("toy_duck");
            grantOwnership("mini_bee");
            DATA.setProperty("equipped", "toy_duck");
        } else if (id.equals("pet_pack_mythic")) {
            grantOwnership("villager");
            grantOwnership("enderman");
            grantOwnership("ender_dragon");
            DATA.setProperty("equipped", "ender_dragon");
        } else DATA.setProperty("equipped", id);
        save();
        return true;
    }

    private static boolean buyOrEquipWall(String id){
        var style=BuildBattleWallCatalog.find(id);if(style==null)return false;
        boolean owned=isOwned(id),borrowed=plunderActive();int price=shopPrice(id,style.price());
        if(!owned&&!borrowed&&bingold()<price)return false;
        Properties before=new Properties();before.putAll(DATA);var temporary=new HashSet<>(PLUNDER_OWNED);
        if(!owned){
            if(borrowed){PLUNDER_OWNED.add(id);DATA.setProperty("plunderOwned",String.join(",",PLUNDER_OWNED));}
            else{DATA.setProperty("bingold",Integer.toString(bingold()-price));DATA.setProperty("owned."+id,"true");}
        }
        DATA.setProperty("buildBattleWall",id);
        if(save())return true;
        DATA.clear();DATA.putAll(before);PLUNDER_OWNED.clear();PLUNDER_OWNED.addAll(temporary);return false;
    }
    private static int spent(String id){try{return Math.max(0,Integer.parseInt(DATA.getProperty("borrowed."+id,"0")));}catch(Exception e){return 0;}}
    public static synchronized String petName(String pet){load();return DATA.getProperty("petName."+pet,pet.replace('_',' '));}
    public static synchronized int tags(){load();try{return Integer.parseInt(DATA.getProperty("nameTags","0"));}catch(Exception e){return 0;}}
    public static synchronized boolean rename(String name){
        load();if(tags()<1||name.isBlank()||name.length()>24||equipped().isBlank())return false;
        int old=tags();String key="petName."+equipped(),before=DATA.getProperty(key);
        DATA.setProperty(key,name);DATA.setProperty("nameTags",""+(old-1));
        if(save())return true;
        DATA.setProperty("nameTags",""+old);if(before==null)DATA.remove(key);else DATA.setProperty(key,before);return false;
    }
    public static synchronized boolean dye(int n){if(!isOwned("wolf_dye_"+n)||PLUNDER_OWNED.contains("wolf_dye_"+n))return false;String previous=DATA.getProperty("wolfColour");
        DATA.setProperty("wolfColour",Integer.toString(n));
        if(save())return true;
        if(previous==null)DATA.remove("wolfColour");
        else DATA.setProperty("wolfColour",previous);
        return false;
    }
    public static synchronized int dye(){load();try{return Math.floorMod(Integer.parseInt(DATA.getProperty("wolfColour","0")),10);}catch(Exception e){return 0;}}
    public static synchronized int crateCount(String crateId) {
        load();expirePlunderTokenIfNeeded();
        int permanent;
        try { permanent = Math.max(0, Integer.parseInt(DATA.getProperty("crateCount." + crateId, "0"))); }
        catch (NumberFormatException ignored) { permanent = 0; }
        return (int)Math.min(Integer.MAX_VALUE,(long)Math.max(0,permanent-spent(crateId)) + Math.max(0, PLUNDER_CRATES.getOrDefault(crateId, 0)));
    }

    public static synchronized int crateKeyCount() {
        load();expirePlunderTokenIfNeeded();
        int permanent;
        try { permanent = Math.max(0, Integer.parseInt(DATA.getProperty("crateKeys", "0"))); }
        catch (NumberFormatException ignored) { permanent = 0; }
        return (int)Math.min(Integer.MAX_VALUE,(long)permanent + Math.max(0, PLUNDER_KEYS));
    }

    public static synchronized boolean buyCrate(String crateId, int price) {
        load();
        if (!validCrate(crateId) || price < 0 || crateCount(crateId) == Integer.MAX_VALUE) return false;
        return purchaseCrateItem(crateId, price, false);
    }

    public static synchronized boolean buyCrateKey(int price) {
        load();
        if (price < 0 || crateKeyCount() == Integer.MAX_VALUE) return false;
        return purchaseCrateItem(null, price, true);
    }

    private static boolean purchaseCrateItem(String crateId, int price, boolean key) {
        // Use one token decision for both payment and inventory.
        boolean temporary = plunderActive();
        int balance = bingold();
        if (!temporary && balance < price) return false;

        Properties before = new Properties();
        before.putAll(DATA);
        int oldKeys = PLUNDER_KEYS;
        Integer oldCount = key ? null : PLUNDER_CRATES.get(crateId);
        if (!temporary) {
            if (!incrementRewardCount(key ? "crateKeys" : "crateCount." + crateId)) return false;
            DATA.setProperty("bingold", Integer.toString(balance - price));
        } else if (key) {
            PLUNDER_KEYS++;
            DATA.setProperty("plunderKeys", Integer.toString(PLUNDER_KEYS));
        } else {
            int count = oldCount == null ? 1 : oldCount + 1;
            PLUNDER_CRATES.put(crateId, count);
            DATA.setProperty("plunderCrateCount." + crateId, Integer.toString(count));
        }
        if (save()) return true;
        DATA.clear();
        DATA.putAll(before);
        PLUNDER_KEYS = oldKeys;
        if (!key) {
            if (oldCount == null) PLUNDER_CRATES.remove(crateId);
            else PLUNDER_CRATES.put(crateId, oldCount);
        }
        return false;
    }

    public static synchronized String lastCrateReward() { return lastCrateReward; }

    private static boolean validCrate(String id){return "crate_companion".equals(id)||"crate_rare".equals(id)||"crate_mythic".equals(id);}
    public static synchronized List<String[]> cratePool(String crateId){return pool(crateId,false);}
    public static synchronized List<String[]> pool(String crateId,boolean all){
        load();expirePlunderTokenIfNeeded();
        if(!validCrate(crateId))return List.of();
        String[][] pool = switch (crateId) {
            case "crate_companion" -> new String[][] {{"toy_duck","45"},{"mini_bee","35"},{"fox","15"},{"panda","5"}};
            case "crate_rare" -> new String[][] {{"fox","40"},{"panda","30"},{"axolotl","20"},{"turtle","9"},{"ender_dragon","1"}};
            default -> new String[][] {{"axolotl","45"},{"turtle","30"},{"ender_dragon","20"}};
        };
        java.util.List<String[]> expandedPool = new java.util.ArrayList<>(java.util.Arrays.asList(pool));
        for (String key : catalogKeys("cosmeticCrate.")) {
            if (!crateId.equals(catalogValue(key,"none"))) continue;
            String extraId = key.substring("cosmeticCrate.".length());
            if (isCustomHat(extraId)||expandedPool.stream().anyMatch(entry -> entry[0].equals(extraId))) continue;
            int weight = 1;
            try { weight = Math.max(1,Math.min(100_000,Integer.parseInt(catalogValue("cosmeticCrateWeight."+extraId,"1")))); }
            catch (NumberFormatException ignored) { }
            expandedPool.add(new String[]{extraId, Integer.toString(weight)});
        }
        for(var hat:customHats())if(crateId.equals(cosmeticCrate(hat.id()))&&expandedPool.stream().noneMatch(entry->entry[0].equals(hat.id())))
            expandedPool.add(new String[]{hat.id(),Integer.toString(Math.max(1,Math.min(100_000,catalogInt("cosmeticCrateWeight."+hat.id(),1))))});
        pool = expandedPool.toArray(new String[0][]);
        java.util.List<String[]> eligible = new java.util.ArrayList<>();
        for (String[] reward : pool) if (!reward[0].equals("deadpool_pet")&&(all||developerUnlocks||!permanentOwned(reward[0]))) {
            eligible.add(reward);
        }
        return java.util.List.copyOf(eligible);
    }
    /** A key is reusable. As in the original Plunder behavior, opened crate rewards are permanent. */
    public static synchronized boolean openCrate(String crateId) {
        load();
        if (!validCrate(crateId)||crateCount(crateId)<=0||crateKeyCount()<=0)return false;
        var eligible=cratePool(crateId);
        long total=eligible.stream().mapToLong(reward->Long.parseLong(reward[1])).sum();
        if (eligible.isEmpty() || total <= 0) return false;
        long roll = java.util.concurrent.ThreadLocalRandom.current().nextLong(total);
        String rewardId = eligible.get(eligible.size() - 1)[0];
        for (String[] reward : eligible) {
            roll -= Integer.parseInt(reward[1]);
            if (roll < 0) { rewardId = reward[0]; break; }
        }
        Properties previous=new Properties();previous.putAll(DATA);var oldTemp=new HashMap<>(PLUNDER_CRATES);var oldOwned=new HashSet<>(PLUNDER_OWNED);
        int temporaryCrates = PLUNDER_CRATES.getOrDefault(crateId, 0);
        if (temporaryCrates > 0) {
            temporaryCrates--;
            if (temporaryCrates == 0) PLUNDER_CRATES.remove(crateId);
            else PLUNDER_CRATES.put(crateId, temporaryCrates);
            DATA.setProperty("plunderCrateCount." + crateId, Integer.toString(temporaryCrates));
            if (temporaryCrates == 0) DATA.remove("plunderCrateCount." + crateId);
        } else if(plunderActive())DATA.setProperty("borrowed."+crateId,Integer.toString(spent(crateId)+1));
        else DATA.setProperty("crateCount." + crateId, Integer.toString(crateCount(crateId) - 1));
        DATA.setProperty("owned." + rewardId, "true");RideOwnershipMask.markReward(DATA,rewardId);
        PLUNDER_OWNED.remove(rewardId);
        DATA.setProperty("plunderOwned",String.join(",",PLUNDER_OWNED));
        if(!save()){
            DATA.clear();DATA.putAll(previous);PLUNDER_CRATES.clear();PLUNDER_CRATES.putAll(oldTemp);PLUNDER_OWNED.clear();PLUNDER_OWNED.addAll(oldOwned);return false;
        }
        lastCrateReward = rewardId;if(RideOwnershipMask.rideId(rewardId))rideOwnershipEpoch++;
        return true;
    }

    public static synchronized boolean redeemDeveloperCode(String code) {
        load();
        if (!developerUnlocks || !"BINGOLD2026DEV".equalsIgnoreCase(code)) return false;
        DATA.setProperty("bingold", Integer.toString(bingold() + 50000));
        DATA.setProperty("devCodeRedeemed", "true");
        save();
        return true;
    }

    static synchronized boolean chargeGift(int price){
        int balance=bingold();if(price<0||price>balance)return false;
        DATA.setProperty("bingold",Integer.toString(balance-price));
        if(save())return true;
        DATA.setProperty("bingold",Integer.toString(balance));return false;
    }
    public static synchronized int addBingold(int amount) {
        load();
        if (amount <= 0) return bingold();
        int updated = (int)Math.min(Integer.MAX_VALUE,(long)bingold() + amount);
        DATA.setProperty("bingold", Integer.toString(updated));
        save();
        return updated;
    }

    private static final String[] BATTLE_PASS_REWARD_IDS = {
        "bingold:250","stamp_green","card_midnight","particle_stars","accessory_hat",
        "bingold:350","stamp_pink","card_ocean","particle_fireflies","accessory_scarf",
        "bingold:450","stamp_blue","stamp_gold","mini_bee","sound_wolf",
        "bingold:500","stamp_purple","card_rose","particle_sparkles","accessory_glasses",
        "bingold:600","stamp_cyan","card_lavender","toy_duck","sound_party",
        "bingold:650","stamp_rainbow","card_forest","accessory_bow","particle_notes",
        "bingold:750","accessory_crown","axolotl","sound_dragon","accessory_wings",
        "bingold:850","card_gold","fox","sound_robot","accessory_backpack",
        "bingold:1000","stamp_rainbow","panda","particle_stars","accessory_backpack",
        "bingold:1250","stamp_cyan","turtle","crate:crate_mythic","accessory_halo",
        "bingold:1500","card_forest","parrot","particle_fireflies","ender_dragon",
        "bingold:2000","crate:crate_rare","particle_notes","accessory_halo","deadpool_pet"
    };

    public static synchronized String battlePassReward(int tier,int slot){
        load();
        if(tier<1||tier>60||slot<0||slot>1)return "";
        if(slot==0)return catalogValue("passReward."+tier,BATTLE_PASS_REWARD_IDS[tier-1]);
        var rewards=battlePassBonusRewards(tier);
        for(String id:rewards)if(!hasPassClaim(tier,slot,id))return id;
        return rewards.isEmpty()?"":rewards.get(rewards.size()-1);
    }
    private static int passRevision(int tier,int slot,String id){
        return parseCatalogInt(catalogValue("passRevision."+tier+"."+slot+"."+id,"0"),0);
    }
    private static String passClaimKey(int tier,int slot,String id){
        String key="passClaim."+tier+"."+slot+"."+id;
        int rev=passRevision(tier,slot,id);return rev==0?key:key+".revision."+rev;
    }
    private static boolean hasPassClaim(int tier,int slot,String id){
        return Boolean.parseBoolean(DATA.getProperty(passClaimKey(tier,slot,id),"false"));
    }
    public static synchronized boolean setPassReward(int tier,String id){
        if(tier<1||tier>60||!validRewardId(id))return false;
        if(isCustomHat(id)&&customHat(id)==null)return false;
        return putCatalog("passReward."+tier,id);
    }
    public static synchronized boolean reopenPassReward(int tier,int slot,String requested){
        if(tier<1||tier>60||slot<0||slot>1)return false;
        String id=requested==null||requested.isBlank()?battlePassReward(tier,slot):requested;
        if(!validRewardId(id))return false;
        if(slot==0&&!id.equals(battlePassReward(tier,0)))return false;
        if(slot==1&&!battlePassBonusRewards(tier).contains(id))return false;
        int current=passRevision(tier,slot,id);if(current>=1_000_000)return false;
        return putCatalog("passRevision."+tier+"."+slot+"."+id,Integer.toString(current+1));
    }
    private static List<String> battlePassBonusRewards(int tier){
        var rewards=new java.util.ArrayList<String>();
        for(CustomHat hat:customHats())if("battlepass".equals(hat.availability())&&hat.tier()==tier)rewards.add(hat.id());
        for(String key:catalogKeys("cosmeticTier.")){
            String id=key.substring("cosmeticTier.".length());
            if(!isCustomHat(id)&&validRewardId(id)&&cosmeticTier(id)==tier&&!rewards.contains(id))rewards.add(id);
        }
        if(tier%6==2)rewards.add("name_tag");
        if(tier%6==4)rewards.add("wolf_dye_"+(tier/6));
        String base=switch(tier){
            case 3, 13, 23, 33, 43, 53 -> "crate:crate_companion";
            case 5, 20, 35, 50 -> "crate_key";
            case 10, 30, 45 -> "bingold:150";
            case 15, 40 -> "crate:crate_rare";
            case 25 -> "animation_roll";
            case 55 -> "crate:crate_mythic";
            default -> "";
        };
        if(!base.isBlank())rewards.add(base);
        return rewards.stream().distinct().toList();
    }
    public static synchronized int battlePassBonusRemaining(int tier){
        load();return (int)battlePassBonusRewards(tier).stream().filter(id->!hasPassClaim(tier,1,id)).count();
    }
    private static int legitimateBattlePassXP(){
        load();
        int xp = Math.min(60, wins()) * 1000;
        String saved = DATA.getProperty("battlePassXP");
        if (saved != null) {
            try { xp = Integer.parseInt(saved.trim()); }
            catch (NumberFormatException ignored) { /* Keep the legacy wins-based value. */ }
        }
        return developerUnlocks?60000:Math.max(0,Math.min(60000,xp));
    }
    public static synchronized int battlePassXP(){load();return plunderActive()?60000:legitimateBattlePassXP();}
    public static synchronized int earnedBattlePassTier(){load();return legitimateBattlePassXP()/1000;}
    public static synchronized boolean temporaryPassReward(String id){
        load();return plunderActive() && PLUNDER_OWNED.contains(id) && !"name_tag".equals(id);
    }
    public static synchronized int battlePassTier(){return battlePassXP()/1000;}
    public static synchronized boolean battlePassClaimed(int tier,int slot){
        load();String id=battlePassReward(tier,slot);
        if(id.isBlank())return false;
        int legacy=0;try{legacy=Integer.parseInt(DATA.getProperty("battlePassClaimedTier","0"));}catch(NumberFormatException ignored){}
        return (slot==0&&tier<=legacy&&passRevision(tier,slot,id)==0&&id.equals(BATTLE_PASS_REWARD_IDS[tier-1]))||hasPassClaim(tier,slot,id);
    }
    public static synchronized boolean claimBattlePass(int tier,int slot){
        load();migrateLegacyPass();
        String id=battlePassReward(tier,slot);
        if(id.isBlank()||battlePassClaimed(tier,slot))return false;
        // Plunder already equips temporary access. Only earned tiers create claim receipts.
        if(tier>legitimateBattlePassXP()/1000)return false;
        Properties before=new Properties();before.putAll(DATA);
        Set<String> temp=new HashSet<>(PLUNDER_OWNED);
        if(!grantReward(id))return false;
        DATA.setProperty(passClaimKey(tier,slot,id),"true");
        if(save())return true;
        DATA.clear();DATA.putAll(before);PLUNDER_OWNED.clear();PLUNDER_OWNED.addAll(temp);return false;
    }
    /** Validated reward identifiers from the pass, gifts and redemption service. */
    public static synchronized boolean grantPermanentReward(String id){
        load();
        Properties before=new Properties();before.putAll(DATA);
        Set<String> ownedBefore=new HashSet<>(PLUNDER_OWNED);
        if(!grantReward(id))return false;
        if(save())return true;
        DATA.clear();DATA.putAll(before);
        PLUNDER_OWNED.clear();PLUNDER_OWNED.addAll(ownedBefore);
        return false;
    }
    private static boolean incrementRewardCount(String key){
        int count=0;try{count=Math.max(0,Integer.parseInt(DATA.getProperty(key,"0")));}catch(NumberFormatException ignored){}
        if(count==Integer.MAX_VALUE)return false;
        DATA.setProperty(key,Integer.toString(count+1));return true;
    }
    private static boolean grantReward(String id){
        if(id==null||id.isBlank()||id.length()>90)return false;
        if(id.equals("name_tag"))return incrementRewardCount("nameTags");
        if(id.startsWith("bingold:")){
            try{int amount=Integer.parseInt(id.substring(8));if(amount<1||amount>1_000_000)return false;
                int balance=Integer.parseInt(DATA.getProperty("bingold","300"));
                if(balance>Integer.MAX_VALUE-amount)return false;
                DATA.setProperty("bingold",Integer.toString(balance+amount));}
            catch(NumberFormatException e){return false;}
        }else if(id.startsWith("crate:")){
            String crate=id.substring(6);
            if(!List.of("crate_companion","crate_rare","crate_mythic").contains(crate))return false;
            String key="crateCount."+crate;
            if(!incrementRewardCount(key))return false;
        }else if(id.equals("crate_key")){
            if(!incrementRewardCount("crateKeys"))return false;
        }else if(id.matches("[a-z0-9_]{1,64}")){
            DATA.setProperty("owned."+id,"true");if(RideOwnershipMask.rideId(id)){RideOwnershipMask.markReward(DATA,id);rideOwnershipEpoch++;}
            if(id.equals("wolf"))DATA.setProperty("owned.sound_wolf","true");
            PLUNDER_OWNED.remove(id);DATA.setProperty("plunderOwned",String.join(",",PLUNDER_OWNED));
        }else return false;
        return true;
    }
    /** Delivered gifts remain in a local presentation inbox until opened, independently of grants. */
    public record GiftNotice(String receipt,String reward,String sender){}
    public static synchronized List<GiftNotice> pendingGifts(){
        load();
        if(developerUnlocks)return List.of();
        return DATA.stringPropertyNames().stream().filter(k->k.startsWith("giftInbox.")&&k.endsWith(".reward"))
            .sorted().map(k->{
                String receipt=k.substring("giftInbox.".length(),k.length()-".reward".length());
                return new GiftNotice(receipt,DATA.getProperty(k,""),DATA.getProperty("giftInbox."+receipt+".sender","Party Games"));
            }).filter(gift->!gift.reward().isBlank()).toList();
    }
    public static synchronized boolean dismissGift(String receipt){
        load();if(developerUnlocks||receipt==null||!receipt.matches("[a-zA-Z0-9-]{1,80}"))return false;
        String key="giftInbox."+receipt+".";
        String reward=DATA.getProperty(key+"reward"),sender=DATA.getProperty(key+"sender");
        if(reward==null)return true;
        DATA.remove(key+"reward");DATA.remove(key+"sender");
        if(save())return true;
        DATA.setProperty(key+"reward",reward);if(sender!=null)DATA.setProperty(key+"sender",sender);return false;
    }
    /** Install a gifted model under its original ID; never overwrite a locally defined hat. */
    public static synchronized boolean importGiftHat(String id,String name,String item,String model){
        load();if(developerUnlocks||id==null||!id.matches("custom_pet_hat(?:_[a-z0-9_]+)?")||id.length()>64
            ||name==null||name.isBlank()||name.length()>48||item==null||!item.matches("[a-z0-9_.-]+:[a-z0-9_/.-]+")
            ||item.length()>160||model==null||model.length()>32768)return false;
        if(customHat(id)!=null)return true;
        return writeCustomHat(id,name,item,model,"gift",0,0);
    }
    /** Store the reward and receipt together, so retries do not duplicate rewards. */
    public static synchronized boolean hasRewardReceipt(String receipt){
        load();return DATA.containsKey("rewardReceipt."+receipt);
    }
    public static synchronized boolean applyRewardReceipt(String receipt,String id){
        return applyRewardReceipt(receipt,id,null);
    }
    public static synchronized boolean applyRewardReceipt(String receipt,String id,String sender){
        load();if(developerUnlocks||receipt==null||!receipt.matches("[a-zA-Z0-9-]{1,80}"))return false;
        if(hasRewardReceipt(receipt))return save();
        Properties before=new Properties();before.putAll(DATA);
        Set<String> ownedBefore=new HashSet<>(PLUNDER_OWNED);
        if(!grantReward(id))return false;
        DATA.setProperty("rewardReceipt."+receipt,"true");
        if(sender!=null){
            String key="giftInbox."+receipt+".";
            DATA.setProperty(key+"reward",id);
            DATA.setProperty(key+"sender",sender.matches("[A-Za-z0-9_]{3,16}")?sender:"Party Games");
        }
        if(save())return true;
        DATA.clear();DATA.putAll(before);PLUNDER_OWNED.clear();PLUNDER_OWNED.addAll(ownedBefore);
        return false;
    }
    public static synchronized void addBattlePassXP(int xp){
        load();if(xp<=0)return;
        DATA.setProperty("battlePassXP",Integer.toString((int)Math.min(60000L,(long)legitimateBattlePassXP()+xp)));save();
    }
    public static synchronized void awardWinBingold() {
        load();int xp=legitimateBattlePassXP();
        DATA.setProperty("bingold",Integer.toString((int)Math.min(Integer.MAX_VALUE,(long)bingold()+35)));
        DATA.setProperty("wins",Integer.toString((int)Math.min(Integer.MAX_VALUE, (long)wins()+1)));
        DATA.setProperty("battlePassXP",Integer.toString(Math.min(60000,xp+1000)));save();
    }
    private static final Path CATALOG_FILE=FILE.resolveSibling("party-games-catalog.properties");
    private static final Properties CATALOG=new Properties();
    private static boolean catalogLoaded;
    private static void readCatalog(){
        if(catalogLoaded)return;catalogLoaded=true;
        try{if(Files.exists(CATALOG_FILE))try(var in=Files.newInputStream(CATALOG_FILE)){CATALOG.load(in);}}catch(IOException | IllegalArgumentException ignored){}
    }

    private static int parseCatalogInt(String value,int fallback){try{return Integer.parseInt(value);}catch(Exception e){return fallback;}}
    private static String catalogValue(String key,String fallback){
        load();readCatalog();
        return CATALOG.getProperty(key,catalogRevision()==0?DATA.getProperty(key,fallback):fallback);
    }
    private static Set<String> catalogKeys(String prefix){
        load();readCatalog();var keys=new java.util.TreeSet<String>();
        for(String key:CATALOG.stringPropertyNames())if(key.startsWith(prefix))keys.add(key);
        if(catalogRevision()==0)for(String key:DATA.stringPropertyNames())if(key.startsWith(prefix))keys.add(key);
        return keys;
    }
    private static boolean putCatalog(String key,String value){
        load();readCatalog();Properties before=new Properties();before.putAll(CATALOG);
        CATALOG.setProperty(key,value);
        if(saveCatalog())return true;
        CATALOG.clear();CATALOG.putAll(before);return false;
    }
    static boolean validRewardId(String id){
        return id!=null&&id.matches("(?:bingold:[1-9][0-9]{0,5}|bingold:1000000|crate:crate_(?:companion|rare|mythic)|[a-z0-9_]{1,64})");
    }
    static boolean sharedCatalogKey(String key){
        if(key==null||key.length()>150)return false;
        if(List.of("petHatItem","petHatName","petHatModel","petHatAvailability","petHatValue","legacyHatRemoved").contains(key))return true;
        if(key.matches("(?:cosmeticPrice|cosmeticTier|cosmeticCrate|cosmeticCrateWeight|menuIcon|crateModel)\\.[a-z0-9_]{1,64}"))return true;
        if(key.matches("hat\\.custom_pet_hat(?:_[a-z0-9_]+)?\\.(name|item|model|availability|price|tier|deleted)"))return true;
        if(key.matches("(?:adjust|hatFit)\\.[a-z0-9_]{1,64}\\.[a-z0-9_]{1,64}"))return true;
        if(key.matches("npc\\.[a-z0-9_]{1,48}")&&!key.startsWith("npc.launcher_"))return true;
        if(key.matches("passReward\\.(?:[1-9]|[1-5][0-9]|60)"))return true;
        return key.matches("passRevision\\.(?:[1-9]|[1-5][0-9]|60)\\.[01]\\..+")
            &&validRewardId(key.split("\\.",4)[3]);
    }
    static boolean validSharedCatalogEntry(String key,String value){
        if(!sharedCatalogKey(key)||value==null||value.length()>65536)return false;
        if(key.startsWith("passReward."))return validRewardId(value);
        if(key.startsWith("passRevision."))return value.matches("[1-9][0-9]{0,6}")&&parseCatalogInt(value,-1)<=1_000_000;
        if(key.startsWith("cosmeticTier.")||key.endsWith(".tier")){int n=parseCatalogInt(value,-1);return n>=0&&n<=60;}
        if(key.startsWith("cosmeticPrice.")||key.endsWith(".price")){int n=parseCatalogInt(value,-1);return n>=0&&n<=1_000_000;}
        if(key.startsWith("cosmeticCrateWeight.")){int n=parseCatalogInt(value,-1);return n>0&&n<=100_000;}
        if(key.startsWith("cosmeticCrate."))return List.of("none","crate_companion","crate_rare","crate_mythic").contains(value);
        if(key.startsWith("npc.")){try{return value.length()<=2048&&"https".equalsIgnoreCase(java.net.URI.create(value).getScheme())&&java.net.URI.create(value).getHost()!=null;}catch(RuntimeException ex){return false;}}
        if(key.endsWith(".availability")||key.equals("petHatAvailability"))return List.of("shop","battlepass").contains(value);
        if(key.endsWith(".deleted")||key.equals("legacyHatRemoved"))return List.of("true","false").contains(value);
        return true;
    }
    public static synchronized long catalogRevision(){
        readCatalog();try{return Math.max(0,Long.parseLong(CATALOG.getProperty("sync.revision","0")));}catch(NumberFormatException e){return 0;}
    }
    public static synchronized boolean catalogDirty(){readCatalog();return Boolean.parseBoolean(CATALOG.getProperty("sync.dirty","false"));}
    public static synchronized Map<String,String> sharedCatalogSnapshot(){
        load();readCatalog();Map<String,String> result=new java.util.TreeMap<>();
        // Import only legacy editor metadata, never ownership, balances, claims or player settings.
        if(catalogRevision()==0)for(String key:DATA.stringPropertyNames())
            if((key.startsWith("cosmeticPrice.")||key.startsWith("cosmeticTier.")||key.startsWith("cosmeticCrate.")||key.startsWith("cosmeticCrateWeight."))
                &&validSharedCatalogEntry(key,DATA.getProperty(key)))result.put(key,DATA.getProperty(key));
        for(String key:CATALOG.stringPropertyNames())if(validSharedCatalogEntry(key,CATALOG.getProperty(key)))result.put(key,CATALOG.getProperty(key));
        return Map.copyOf(result);
    }
    private static Set<String> previousSharedKeys(){
        String old=CATALOG.getProperty("sync.remoteKeys","");
        return old.isBlank()?Set.of():new HashSet<>(List.of(old.split(",")));
    }
    private static boolean validCatalogSnapshot(Map<String,String> entries){
        if(entries==null||entries.size()>1500)return false;
        long size=0;
        for(var entry:entries.entrySet()){
            if(!validSharedCatalogEntry(entry.getKey(),entry.getValue()))return false;
            size+=(long)entry.getKey().length()*3+(long)entry.getValue().length()*3;if(size>3_000_000)return false;
        }
        return true;
    }
    public static synchronized boolean applySharedCatalog(long revision,Map<String,String> entries){return applySharedCatalog(revision,entries,true);}
    public static synchronized boolean applySharedCatalog(long revision,Map<String,String> entries,boolean preserveLocalGiftHats){
        readCatalog();if(revision<0||!validCatalogSnapshot(entries))return false;
        Properties before=new Properties();before.putAll(CATALOG);
        var remoteKeys=previousSharedKeys();
        for(String key:new java.util.ArrayList<>(CATALOG.stringPropertyNames())){
            if(!sharedCatalogKey(key))continue;
            // Preserve gift-only/local hat models not part of the published catalogue.
            if(preserveLocalGiftHats&&key.startsWith("hat.")&&!remoteKeys.contains(key)&&!entries.containsKey(key))continue;
            CATALOG.remove(key);
        }
        for(var entry:entries.entrySet())CATALOG.setProperty(entry.getKey(),entry.getValue());
        CATALOG.setProperty("sync.revision",Long.toString(revision));
        CATALOG.setProperty("sync.remoteKeys",String.join(",",new java.util.TreeSet<>(entries.keySet())));
        CATALOG.setProperty("sync.dirty","false");
        if(persistCatalog())return true;CATALOG.clear();CATALOG.putAll(before);return false;
    }
    public static synchronized boolean acknowledgeSharedCatalog(long revision,Map<String,String> sent){
        readCatalog();if(!validCatalogSnapshot(sent)||revision<0)return false;
        Map<String,String> current=sharedCatalogSnapshot();
        Properties before=new Properties();before.putAll(CATALOG);
        // Materialize migrated settings before changing the revision.
        for(var e:current.entrySet())CATALOG.setProperty(e.getKey(),e.getValue());
        CATALOG.setProperty("sync.revision",Long.toString(revision));
        CATALOG.setProperty("sync.remoteKeys",String.join(",",new java.util.TreeSet<>(sent.keySet())));
        CATALOG.setProperty("sync.dirty",Boolean.toString(!current.equals(sent)));
        if(persistCatalog())return true;CATALOG.clear();CATALOG.putAll(before);return false;
    }
    public static synchronized boolean setNpcSkin(String id,String url){
        if(id==null||!id.matches("[a-z0-9_]{1,48}")||url==null||url.length()>2048)return false;
        try{if(!"https".equalsIgnoreCase(java.net.URI.create(url).getScheme())||java.net.URI.create(url).getHost()==null)return false;}catch(RuntimeException e){return false;}
        return putCatalog("npc."+id,url);
    }
    public static synchronized String npcSkin(String id){readCatalog();return CATALOG.getProperty("npc."+id,"");}
    public static synchronized boolean isNpcPet(String id){return "deadpool_pet".equals(id)||!npcSkin(id).isBlank();}
    public static synchronized java.util.List<String> npcPets(){
        readCatalog();return CATALOG.stringPropertyNames().stream().filter(k->k.startsWith("npc.")&&!k.startsWith("npc.launcher_")).map(k->k.substring(4)).sorted().toList();
    }
    /** A registered NPC with an explicitly assigned shop price is a shop pet,
        unless it is a Battle Pass reward. Unpriced/crate-only NPCs are not
        silently offered for free. */
    static synchronized boolean npcHasShopPrice(String id){
        if(id==null||id.equals("deadpool_pet")||!isNpcPet(id)||passExclusive(id)||cosmeticTier(id)>0)return false;
        String price=catalogValue("cosmeticPrice."+id,"");
        if(price.isBlank())return false;
        try{int n=Integer.parseInt(price);return n>=0&&n<=1_000_000;}catch(NumberFormatException ignored){return false;}
    }
    public static final List<String> PASS_COLOURS=List.of("purple","red","blue","light_blue","green","turquoise","pink","orange");
    public static synchronized String battlePassColour(){load();String c=DATA.getProperty("battlePassColour","purple");return PASS_COLOURS.contains(c)?c:"purple";}
    public static synchronized void setBattlePassColour(String value){load();if(PASS_COLOURS.contains(value)){DATA.setProperty("battlePassColour",value);save();}}
    public static final List<String> CRATE_ANIMATIONS=List.of("animation_chest","animation_open","animation_roll","animation_comet","animation_portal","animation_rain","animation_vault");
    public static synchronized String crateAnimation(){load();String id=DATA.getProperty("crateAnimation","animation_chest");return CRATE_ANIMATIONS.contains(id)?id:"animation_chest";}

    static boolean passExclusive(String id){
        if(id.equals("animation_roll")||java.util.Arrays.asList(BATTLE_PASS_REWARD_IDS).contains(id))return true;
        for(int tier=1;tier<=60;tier++)if(id.equals(battlePassReward(tier,0)))return true;return false;
    }
    static boolean passPet(String id){return List.of("deadpool_pet","mini_bee","toy_duck","axolotl","fox","panda","turtle","parrot","ender_dragon").contains(id);}
    static synchronized int tint(boolean hud){load();try{return Math.floorMod(Integer.parseInt(DATA.getProperty(hud?"hudTint":"guiTint","0")),8);}catch(Exception e){return 0;}}
    static synchronized void changeTint(boolean hud){DATA.setProperty(hud?"hudTint":"guiTint",""+((tint(hud)+1)%8));save();}
    static int hud(){return new int[]{0xff342753,0xff632435,0xff1a3863,0xff225976,0xff195440,0xff14565a,0xff672753,0xff75391b}[tint(true)];}
    static int swatch(String id){return switch(id){case "card_coral"->0xffac454b;case "card_mint"->0xff217364;case "card_plum"->0xff673364;case "card_sky"->0xff387eac;case "card_slate"->0xff38465c;case "card_copper"->0xff915231;case "card_ocean"->0xff163d5a;case "card_midnight"->0xff285c9b;case "card_rose"->0xff63344f;case "card_gold"->0xff66501e;case "card_forest"->0xff215840;case "card_lavender"->0xff705496;case "stamp_red"->0xffe34b59;case "stamp_pink"->0xffe879b8;case "stamp_blue"->0xff398be8;case "stamp_gold"->0xffffc94a;case "stamp_cyan"->0xff16cfe3;case "stamp_purple"->0xff984ed9;case "stamp_rainbow"->java.awt.Color.HSBtoRGB((System.currentTimeMillis()%4000)/4000f,.8f,.9f);default->0xff247a45;};}
}
