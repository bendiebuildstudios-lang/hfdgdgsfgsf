package uk.bendiebuildstudios.partygames;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import net.fabricmc.loader.api.FabricLoader;

/** Enforces one global name namespace for Bingo halls and all minigame arenas. */
public final class PartyMapNameRegistry {
    private PartyMapNameRegistry() {}
    private static String key(String name) {
        return name == null ? "" : name.trim().replace(' ', '_').toLowerCase(Locale.ROOT);
    }
    private static Path mapsDir() { return FabricLoader.getInstance().getGameDir().resolve("config/partygames/maps"); }
    private static Path bingoDir() { return FabricLoader.getInstance().getGameDir().resolve("config/partygames/bingo-halls"); }
    private static Path hgFile() { return FabricLoader.getInstance().getConfigDir().resolve("partygames-hg-maps.json"); }
    private static boolean directoryContains(Path dir, String name) {
        if (!Files.isDirectory(dir)) return false;
        try (var stream = Files.list(dir)) {
            return stream.filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".json"))
                .anyMatch(p -> key(p.getFileName().toString().replaceFirst("(?i)\\.json$", "")).equals(name));
        } catch (Exception ignored) { return false; }
    }
    private static boolean hgContains(String name) {
        if ("default".equals(name)) return true;
        try {
            if (!Files.isRegularFile(hgFile())) return false;
            JsonObject root = JsonParser.parseString(Files.readString(hgFile())).getAsJsonObject();
            JsonObject maps = root.getAsJsonObject("maps");
            if (maps == null) return false;
            for (String saved : maps.keySet()) if (key(saved).equals(name)) return true;
        } catch (Exception ignored) { }
        return false;
    }
    public static boolean takenAnywhere(String requested) {
        String name = key(requested);
        return !name.isBlank() && (directoryContains(mapsDir(), name)
            || directoryContains(bingoDir(), name) || hgContains(name));
    }
    public static String conflictMessage(String requested) {
        return "The name '" + requested + "' is already used by another map or Bingo hall. Choose a unique name.";
    }
}
