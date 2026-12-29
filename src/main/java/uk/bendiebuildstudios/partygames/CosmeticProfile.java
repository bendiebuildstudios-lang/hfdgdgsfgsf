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
    private static boolean loaded;
    private static boolean developerUnlocks;
    private static long plunderExpiresAt;
    private static final Set<String> PLUNDER_OWNED = new HashSet<>();
    private static final Map<String, Integer> PLUNDER_CRATES = new HashMap<>();
    private static int PLUNDER_KEYS;
    private static String lastCrateReward = "";
    private CosmeticProfile() {}

    /** Starts a two-minute shop token. Purchases made during it are temporary; crate rewards are not. */
    public static synchronized void activatePlunderToken() {
        load();
        expirePlunderTokenIfNeeded();
        if (plunderExpiresAt <= System.currentTimeMillis()) {
            PLUNDER_OWNED.clear();
            PLUNDER_CRATES.clear();
            PLUNDER_KEYS = 0;
        }
        plunderExpiresAt = System.currentTimeMillis() + 120_000L;
        DATA.setProperty("plunderExpiresAt", Long.toString(plunderExpiresAt));
        if (PLUNDER_OWNED.isEmpty()) DATA.remove("plunderOwned");
        else DATA.setProperty("plunderOwned", String.join(",", PLUNDER_OWNED));
        if (PLUNDER_KEYS <= 0) DATA.remove("plunderKeys");
        else DATA.setProperty("plunderKeys", Integer.toString(PLUNDER_KEYS));
        for (var entry : PLUNDER_CRATES.entrySet())
            DATA.setProperty("plunderCrateCount." + entry.getKey(), Integer.toString(entry.getValue()));
        save();
    }

    public static synchronized int plunderSecondsRemaining() {
        load();
        expirePlunderTokenIfNeeded();
        return (int)Math.max(0L, (plunderExpiresAt - System.currentTimeMillis() + 999L) / 1000L);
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
        if (PLUNDER_OWNED.contains(pet)) DATA.setProperty("equipped", "wolf");
        if (PLUNDER_OWNED.contains(accessory)) DATA.setProperty("equippedAccessory", "");
        for (String key : new java.util.ArrayList<>(DATA.stringPropertyNames())) {
            if (key.startsWith("equippedAccessory.") && PLUNDER_OWNED.contains(DATA.getProperty(key, "")))
                DATA.remove(key);
        }
        if (PLUNDER_OWNED.contains(sound)) DATA.setProperty("equippedSoundPack", "sound_default");
        if (PLUNDER_OWNED.contains(piece)) DATA.setProperty("checkerPiece", "checker_piece_classic");
        if (PLUNDER_OWNED.contains(board)) DATA.setProperty("checkerBoard", "checker_board_classic");
        if (PLUNDER_OWNED.contains(particles)) DATA.setProperty("particleEffect", "particle_hearts");
        if (PLUNDER_OWNED.contains(stamp)) DATA.setProperty("stampColour", "stamp_green");
        if (PLUNDER_OWNED.contains(card)) DATA.setProperty("cardColour", "card_midnight");
        PLUNDER_OWNED.clear();
        PLUNDER_CRATES.clear();
        PLUNDER_KEYS = 0;
        plunderExpiresAt = 0L;
        DATA.remove("plunderOwned");
        DATA.remove("plunderExpiresAt");
        DATA.remove("plunderKeys");
        for (String key : new java.util.ArrayList<>(DATA.stringPropertyNames()))
            if (key.startsWith("plunderCrateCount.")) DATA.remove(key);
        save();
    }

    private static synchronized void load() {
        if (loaded) return;
        loaded = true;
        try {
            if (Files.exists(FILE)) {
                try (var input = Files.newInputStream(FILE)) { DATA.load(input); }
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
                save();
            }
            // Every player starts with one free companion so the pet feature
            // is visible immediately without needing to buy a cosmetic.
            if (!DATA.containsKey("equipped") || DATA.getProperty("equipped", "").isBlank()) {
                DATA.setProperty("owned.wolf", "true");
                DATA.setProperty("equipped", "wolf");
                save();
            }
        } catch (IOException ignored) {
            DATA.setProperty("bingold", "300");
            DATA.setProperty("owned.wolf", "true");
            DATA.setProperty("equipped", "wolf");
        }
    }

    private static synchronized void save() {
        try {
            Files.createDirectories(FILE.getParent());
            try (var output = Files.newOutputStream(FILE)) { DATA.store(output, "Minecraft Party Games cosmetics"); }
        } catch (IOException ignored) {}
    }

    public static synchronized int shopPrice(String id, int defaultPrice) {
        load();
        try { return Math.max(0, Integer.parseInt(DATA.getProperty("cosmeticPrice." + id, Integer.toString(defaultPrice)))); }
        catch (NumberFormatException ignored) { return defaultPrice; }
    }

    public static synchronized int cosmeticTier(String id) {
        load();
        try { return Math.max(0, Integer.parseInt(DATA.getProperty("cosmeticTier." + id, "0"))); }
        catch (NumberFormatException ignored) { return 0; }
    }

    public static synchronized String cosmeticCrate(String id) {
        load();
        return DATA.getProperty("cosmeticCrate." + id, "none");
    }

    public static synchronized boolean setCosmeticPrice(String id, int price) {
        load();
        if (id == null || id.isBlank() || price < 0 || price > 1_000_000) return false;
        DATA.setProperty("cosmeticPrice." + id, Integer.toString(price));
        save();
        return true;
    }

    public static synchronized boolean setCosmeticTier(String id, int tier) {
        load();
        if (id == null || id.isBlank() || tier < 0 || tier > 60) return false;
        DATA.setProperty("cosmeticTier." + id, Integer.toString(tier));
        save();
        return true;
    }

    public static synchronized boolean setCosmeticCrate(String id, String crateId) {
        load();
        if (id == null || id.isBlank() || crateId == null
                || !List.of("none", "crate_companion", "crate_rare", "crate_mythic").contains(crateId)) return false;
        DATA.setProperty("cosmeticCrate." + id, crateId);
        DATA.setProperty("cosmeticCrateWeight." + id, "1");
        save();
        return true;
    }

    public static synchronized int bingold() {
        load();
        return Integer.parseInt(DATA.getProperty("bingold", "300"));
    }

    public static synchronized int wins() {
        load();
        return Integer.parseInt(DATA.getProperty("wins", "0"));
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

    public static synchronized void setDeveloperUnlocks(boolean enabled) {
        load();
        developerUnlocks = enabled;
        if (!enabled) {
            if (!isOwned(equipped())) DATA.setProperty("equipped", "wolf");
            if (!isOwned(equippedAccessory())) DATA.remove("equippedAccessory." + equipped().replaceAll("[^A-Za-z0-9_-]", "_"));
            DATA.remove("equippedAccessory");
            if (!isOwned(equippedSoundPack())) DATA.setProperty("equippedSoundPack", "sound_default");
            save();
        }
    }

    public static synchronized boolean isOwned(String id) {
        load();
        if (developerUnlocks || PLUNDER_OWNED.contains(id)) return true;
        int configuredTier = cosmeticTier(id);
        if (configuredTier > 0 && wins() >= configuredTier) return true;
        if (id.equals("deadpool_pet")) return wins() >= 60 || Boolean.parseBoolean(DATA.getProperty("owned." + id, "false"));
        if (id.equals("sound_default") || id.equals("checker_piece_classic") || id.equals("checker_board_classic") || id.equals("particle_hearts")) return true;
        if (id.startsWith("sound_"))
            return wins() >= soundPackWinsRequired(id) || Boolean.parseBoolean(DATA.getProperty("owned." + id, "false"));
        if (id.equals("stamp_green") || id.equals("card_midnight")) return true;
        if (id.startsWith("card_")) return wins() >= cardColourWinsRequired(id);
        return Boolean.parseBoolean(DATA.getProperty("owned." + id, "false"));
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
        save();
    }

    public static synchronized String petHatAvailability() {
        load();
        return DATA.getProperty("petHatAvailability", "shop");
    }

    public static synchronized int petHatValue() {
        load();
        try { return Integer.parseInt(DATA.getProperty("petHatValue", "0")); }
        catch (NumberFormatException ignored) { return 0; }
    }

    public static synchronized String petHatItem() {
        load();
        return DATA.getProperty("petHatItem", "");
    }

    public static synchronized String petHatName() {
        load();
        return DATA.getProperty("petHatName", petHatItem());
    }

    public static synchronized String equippedAccessory() {
        return equippedAccessoryForPet(equipped());
    }

    /** Each companion keeps its own costume selection when the active pet changes. */
    public static synchronized String equippedAccessoryForPet(String petId) {
        load();
        String safePet = petId == null ? "" : petId.replaceAll("[^A-Za-z0-9_-]", "_");
        return DATA.getProperty("equippedAccessory." + safePet, DATA.getProperty("equippedAccessory", ""));
    }

    public static synchronized String equippedCheckerPiece() {
        load(); return DATA.getProperty("checkerPiece", "checker_piece_classic");
    }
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
        if (id.startsWith("accessory_") || id.equals("custom_pet_hat")) return id.equals(equippedAccessory());
        if (id.startsWith("sound_")) return id.equals(equippedSoundPack());
        if (id.startsWith("checker_piece_")) return id.equals(equippedCheckerPiece());
        if (id.startsWith("checker_board_")) return id.equals(equippedCheckerBoard());
        if (id.startsWith("particle_")) return id.equals(equippedParticleEffect());
        return id.equals(equipped());
    }

    public static synchronized int markColour() {
        load();
        return switch (DATA.getProperty("stampColour", "stamp_green")) {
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
            case "card_ocean" -> 0xFF163D5A;
            case "card_rose" -> 0xFF63344F;
            case "card_gold" -> 0xFF66501E;
            default -> 0xFF285C9B;
        };
    }

    public static synchronized boolean buyOrEquip(String id, int price) {
        load();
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
        if (id.startsWith("stamp_")) DATA.setProperty("stampColour", id);
        else if (id.startsWith("card_")) DATA.setProperty("cardColour", id);
        else if (id.startsWith("accessory_") || id.equals("custom_pet_hat")) {
            String petId = equipped().replaceAll("[^A-Za-z0-9_-]", "_");
            DATA.setProperty("equippedAccessory." + petId, id);
            DATA.remove("equippedAccessory");
        }
        else if (id.startsWith("sound_")) DATA.setProperty("equippedSoundPack", id);
        else if (id.equals("checker_pack_candy")) {
            grantOwnership("checker_piece_gummy");
            grantOwnership("checker_piece_lollipop");
            grantOwnership("checker_piece_jellybean");
            grantOwnership("checker_board_candy");
            DATA.setProperty("checkerPiece", "checker_piece_gummy");
            DATA.setProperty("checkerBoard", "checker_board_candy");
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

    public static synchronized int crateCount(String crateId) {
        load();
        int permanent;
        try { permanent = Math.max(0, Integer.parseInt(DATA.getProperty("crateCount." + crateId, "0"))); }
        catch (NumberFormatException ignored) { permanent = 0; }
        return permanent + Math.max(0, PLUNDER_CRATES.getOrDefault(crateId, 0));
    }

    public static synchronized int crateKeyCount() {
        load();
        int permanent;
        try { permanent = Math.max(0, Integer.parseInt(DATA.getProperty("crateKeys", "0"))); }
        catch (NumberFormatException ignored) { permanent = 0; }
        return permanent + Math.max(0, PLUNDER_KEYS);
    }

    public static synchronized boolean buyCrate(String crateId, int price) {
        load();
        if (crateId == null || !crateId.startsWith("crate_") || price < 0 || (!plunderActive() && bingold() < price)) return false;
        if (!plunderActive()) DATA.setProperty("bingold", Integer.toString(bingold() - price));
        if (plunderActive()) {
            int count = PLUNDER_CRATES.getOrDefault(crateId, 0) + 1;
            PLUNDER_CRATES.put(crateId, count);
            DATA.setProperty("plunderCrateCount." + crateId, Integer.toString(count));
        } else DATA.setProperty("crateCount." + crateId, Integer.toString(crateCount(crateId) + 1));
        save();
        return true;
    }

    public static synchronized boolean buyCrateKey(int price) {
        load();
        if (price < 0 || (!plunderActive() && bingold() < price)) return false;
        if (!plunderActive()) DATA.setProperty("bingold", Integer.toString(bingold() - price));
        if (plunderActive()) {
            PLUNDER_KEYS++;
            DATA.setProperty("plunderKeys", Integer.toString(PLUNDER_KEYS));
        } else DATA.setProperty("crateKeys", Integer.toString(crateKeyCount() + 1));
        save();
        return true;
    }

    public static synchronized String lastCrateReward() { return lastCrateReward; }

    /** Opens one owned crate using one owned key. Crate rewards are permanent, even during Plunder. */
    public static synchronized boolean openCrate(String crateId) {
        load();
        if (crateId == null || !crateId.startsWith("crate_")
                || crateCount(crateId) <= 0 || crateKeyCount() <= 0) return false;
        String[][] pool = switch (crateId) {
            case "crate_companion" -> new String[][] {{"toy_duck","45"},{"mini_bee","35"},{"fox","15"},{"panda","5"}};
            case "crate_rare" -> new String[][] {{"fox","40"},{"panda","30"},{"axolotl","20"},{"turtle","9"},{"ender_dragon","1"}};
            default -> new String[][] {{"axolotl","45"},{"turtle","30"},{"ender_dragon","20"},{"deadpool_pet","5"}};
        };
        java.util.List<String[]> expandedPool = new java.util.ArrayList<>(java.util.Arrays.asList(pool));
        for (String key : DATA.stringPropertyNames()) {
            if (!key.startsWith("cosmeticCrate." ) || !crateId.equals(DATA.getProperty(key))) continue;
            String extraId = key.substring("cosmeticCrate.".length());
            if (expandedPool.stream().anyMatch(entry -> entry[0].equals(extraId))) continue;
            int weight = 1;
            try { weight = Math.max(1, Integer.parseInt(DATA.getProperty("cosmeticCrateWeight." + extraId, "1"))); }
            catch (NumberFormatException ignored) { }
            expandedPool.add(new String[]{extraId, Integer.toString(weight)});
        }
        pool = expandedPool.toArray(new String[0][]);
        java.util.List<String[]> eligible = new java.util.ArrayList<>();
        int total = 0;
        for (String[] reward : pool) if (!isOwned(reward[0])) {
            eligible.add(reward); total += Integer.parseInt(reward[1]);
        }
        if (eligible.isEmpty()) return false;
        int roll = java.util.concurrent.ThreadLocalRandom.current().nextInt(total);
        String rewardId = eligible.get(eligible.size() - 1)[0];
        for (String[] reward : eligible) {
            roll -= Integer.parseInt(reward[1]);
            if (roll < 0) { rewardId = reward[0]; break; }
        }
        int temporaryCrates = PLUNDER_CRATES.getOrDefault(crateId, 0);
        if (temporaryCrates > 0) {
            temporaryCrates--;
            if (temporaryCrates == 0) PLUNDER_CRATES.remove(crateId);
            else PLUNDER_CRATES.put(crateId, temporaryCrates);
            DATA.setProperty("plunderCrateCount." + crateId, Integer.toString(temporaryCrates));
            if (temporaryCrates == 0) DATA.remove("plunderCrateCount." + crateId);
        } else DATA.setProperty("crateCount." + crateId, Integer.toString(crateCount(crateId) - 1));
        if (PLUNDER_KEYS > 0) {
            PLUNDER_KEYS--;
            DATA.setProperty("plunderKeys", Integer.toString(PLUNDER_KEYS));
            if (PLUNDER_KEYS == 0) DATA.remove("plunderKeys");
        } else DATA.setProperty("crateKeys", Integer.toString(crateKeyCount() - 1));
        DATA.setProperty("owned." + rewardId, "true");
        lastCrateReward = rewardId;
        save();
        return true;
    }

    public static synchronized boolean redeemDeveloperCode(String code) {
        load();
        if (!"BINGOLD2026DEV".equalsIgnoreCase(code) ||
            Boolean.parseBoolean(DATA.getProperty("devCodeRedeemed", "false"))) return false;
        DATA.setProperty("bingold", Integer.toString(bingold() + 50000));
        DATA.setProperty("devCodeRedeemed", "true");
        save();
        return true;
    }

    public static synchronized int addBingold(int amount) {
        load();
        if (amount <= 0) return bingold();
        int updated = bingold() + amount;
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

    /** Permanently grants every Battle Pass reward reached by the saved win-based tier. */
    public static synchronized void claimBattlePassRewards() {
        load();
        int currentTier = Math.max(0, Math.min(60, Integer.parseInt(DATA.getProperty("wins", "0"))));
        int claimedTier;
        try { claimedTier = Math.max(0, Integer.parseInt(DATA.getProperty("battlePassClaimedTier", "0"))); }
        catch (NumberFormatException ignored) { claimedTier = 0; }
        if (currentTier <= claimedTier) return;
        for (int tier = claimedTier + 1; tier <= currentTier; tier++) {
            String reward = BATTLE_PASS_REWARD_IDS[tier - 1];
            if (reward.startsWith("bingold:")) {
                int amount = Integer.parseInt(reward.substring("bingold:".length()));
                DATA.setProperty("bingold", Integer.toString(bingold() + amount));
            } else if (reward.startsWith("crate:")) {
                String crate = reward.substring("crate:".length());
                int permanentCount;
                try { permanentCount = Math.max(0, Integer.parseInt(DATA.getProperty("crateCount." + crate, "0"))); }
                catch (NumberFormatException ignored) { permanentCount = 0; }
                DATA.setProperty("crateCount." + crate, Integer.toString(permanentCount + 1));
            } else DATA.setProperty("owned." + reward, "true");
            DATA.setProperty("battlePassClaimedTier", Integer.toString(tier));
        }
        save();
    }

    public static synchronized int battlePassTier() {
        load();
        claimBattlePassRewards();
        return Math.max(0, Math.min(60, Integer.parseInt(DATA.getProperty("wins", "0"))));
    }

    public static synchronized void awardWinBingold() {
        load();
        DATA.setProperty("bingold", Integer.toString(bingold() + 35));
        DATA.setProperty("wins", Integer.toString(wins() + 1));
        claimBattlePassRewards();
        save();
    }
}
