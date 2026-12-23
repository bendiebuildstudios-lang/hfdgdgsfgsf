package uk.bendiebuildstudios.partygames;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;

/** Local saved wallet and cosmetic ownership. Currency is called Bingold. */
public final class CosmeticProfile {
    private static final Properties DATA = new Properties();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("party-games-cosmetics.properties");
    private static boolean loaded;
    private CosmeticProfile() {}

    private static synchronized void load() {
        if (loaded) return;
        loaded = true;
        try {
            if (Files.exists(FILE)) {
                try (var input = Files.newInputStream(FILE)) { DATA.load(input); }
            } else {
                DATA.setProperty("bingold", "300");
                save();
            }
        } catch (IOException ignored) {
            DATA.setProperty("bingold", "300");
        }
    }

    private static synchronized void save() {
        try {
            Files.createDirectories(FILE.getParent());
            try (var output = Files.newOutputStream(FILE)) { DATA.store(output, "Minecraft Party Games cosmetics"); }
        } catch (IOException ignored) {}
    }

    public static synchronized int bingold() {
        load();
        return Integer.parseInt(DATA.getProperty("bingold", "300"));
    }

    public static synchronized boolean isOwned(String id) {
        load();
        return Boolean.parseBoolean(DATA.getProperty("owned." + id, "false"));
    }

    public static synchronized String equipped() {
        load();
        return DATA.getProperty("equipped", "");
    }

    public static synchronized boolean isEquipped(String id) { return id.equals(equipped()); }

    public static synchronized boolean buyOrEquip(String id, int price) {
        load();
        if (!isOwned(id)) {
            if (bingold() < price) return false;
            DATA.setProperty("bingold", Integer.toString(bingold() - price));
            DATA.setProperty("owned." + id, "true");
        }
        DATA.setProperty("equipped", id);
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

    public static synchronized void awardWinBingold() {
        load();
        DATA.setProperty("bingold", Integer.toString(bingold() + 35));
        save();
    }
}
