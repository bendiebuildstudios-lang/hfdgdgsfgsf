package uk.bendiebuildstudios.partygames;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** Stores independently positioned current-call and latest-five Bingo holograms. */
public final class BingoHologramManager {
    public record Position(double x, double y, double z) {}
    private static Position current;
    private static Position history;
    private static String loadedKey = "";

    private BingoHologramManager() {}

    private static String key() {
        Minecraft client = Minecraft.getInstance();
        String hall = BingoHallManager.activeHallName();
        String dimension = client.level == null ? "unknown" : client.level.dimension().toString();
        return (hall == null || hall.isBlank() ? "default" : hall) + "|" + dimension;
    }

    private static Path file() {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("config/partygames/bingo-holograms.json");
    }

    private static synchronized void load() {
        String key = key();
        if (key.equals(loadedKey)) return;
        loadedKey = key;
        current = null;
        history = null;
        try {
            Path path = file();
            if (!Files.isRegularFile(path)) return;
            JsonObject root = JsonParser.parseString(Files.readString(path, StandardCharsets.UTF_8)).getAsJsonObject();
            if (!root.has(key) || !root.get(key).isJsonObject()) return;
            JsonObject data = root.getAsJsonObject(key);
            current = read(data.has("current") && data.get("current").isJsonObject() ? data.getAsJsonObject("current") : null);
            history = read(data.has("history") && data.get("history").isJsonObject() ? data.getAsJsonObject("history") : null);
        } catch (Exception ignored) {
            current = null;
            history = null;
        }
    }

    private static Position read(JsonObject value) {
        if (value == null || !value.has("x") || !value.has("y") || !value.has("z")) return null;
        return new Position(value.get("x").getAsDouble(), value.get("y").getAsDouble(), value.get("z").getAsDouble());
    }

    private static JsonObject write(Position position) {
        JsonObject value = new JsonObject();
        value.addProperty("x", position.x());
        value.addProperty("y", position.y());
        value.addProperty("z", position.z());
        return value;
    }

    private static synchronized int save(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source,
                                         boolean currentDisplay) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.level == null) {
            source.sendFeedback(Component.literal("§cJoin a world before positioning a Bingo hologram."));
            return 0;
        }
        load();
        // Anchor the display to the floor block instead of floating above the player's head.
        Position position = new Position(client.player.getX(), client.player.blockPosition().getY() + 0.08, client.player.getZ());
        if (currentDisplay) current = position;
        else history = position;
        try {
            Path path = file();
            Files.createDirectories(path.getParent());
            JsonObject root = Files.isRegularFile(path)
                ? JsonParser.parseString(Files.readString(path, StandardCharsets.UTF_8)).getAsJsonObject()
                : new JsonObject();
            JsonObject data = root.has(loadedKey) && root.get(loadedKey).isJsonObject()
                ? root.getAsJsonObject(loadedKey) : new JsonObject();
            if (current != null) data.add("current", write(current));
            if (history != null) data.add("history", write(history));
            root.add(loadedKey, data);
            Files.writeString(path, root.toString(), StandardCharsets.UTF_8);
            source.sendFeedback(Component.literal(currentDisplay
                ? "§aCurrent-number hologram position saved here. Use /bmap setbingonumber <number> to set its number."
                : "§aLatest-five hologram position saved here. It updates as new numbers are called."));
            return 1;
        } catch (IOException | RuntimeException error) {
            source.sendFeedback(Component.literal("§cCould not save Bingo hologram position: " + error.getMessage()));
            return 0;
        }
    }

    public static int setCurrentPosition(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        return save(source, true);
    }

    public static int setHistoryPosition(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        return save(source, false);
    }

    public static synchronized Position currentPosition() {
        load();
        if (current != null) return current;
        return new Position(PartyBingoNpc.x(), PartyBingoNpc.y() + 3.25, PartyBingoNpc.z() + 1.05);
    }

    public static synchronized Position historyPosition() {
        load();
        return history;
    }
}
