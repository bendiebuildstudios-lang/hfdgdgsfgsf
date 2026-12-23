package uk.bendiebuildstudios.partygames;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** Saved client-side configuration and preview controls for the Bingo caller NPC. */
public final class PartyBingoNpc {
    private static boolean loaded;
    private static boolean configured;
    private static double x, y, z;
    private static String name = "Bingo Caller";
    private static String skinUrl = "";
    private static int number = 1;
    private static int previewTicks;

    private PartyBingoNpc() {}

    private static Path file() {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("config/partygames/bingo-npc.json");
    }

    private static synchronized void load() {
        if (loaded) return;
        loaded = true;
        try {
            JsonObject data = JsonParser.parseString(Files.readString(file(), StandardCharsets.UTF_8)).getAsJsonObject();
            configured = data.has("configured") && data.get("configured").getAsBoolean();
            x = data.has("x") ? data.get("x").getAsDouble() : 0;
            y = data.has("y") ? data.get("y").getAsDouble() : 0;
            z = data.has("z") ? data.get("z").getAsDouble() : 0;
            name = data.has("name") ? data.get("name").getAsString() : "Bingo Caller";
            skinUrl = data.has("skinUrl") ? data.get("skinUrl").getAsString() : "";
            number = data.has("number") ? Math.max(1, Math.min(90, data.get("number").getAsInt())) : 1;
        } catch (Exception ignored) {
            configured = false;
        }
    }

    private static synchronized void save() throws IOException {
        Path path = file();
        Files.createDirectories(path.getParent());
        JsonObject data = new JsonObject();
        data.addProperty("configured", configured);
        data.addProperty("x", x); data.addProperty("y", y); data.addProperty("z", z);
        data.addProperty("name", name); data.addProperty("skinUrl", skinUrl);
        data.addProperty("number", number);
        Files.writeString(path, data.toString(), StandardCharsets.UTF_8);
    }

    public static synchronized int setup(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null) return 0;
        load();
        x = client.player.getX(); y = client.player.getY(); z = client.player.getZ();
        configured = true; previewTicks = 0;
        try {
            save();
            source.sendFeedback(Component.literal("§aBingo caller position saved. Use /amap setnpcname, /amap setnpcskin and /amap preview."));
            return 1;
        } catch (IOException error) {
            source.sendFeedback(Component.literal("§cCould not save Bingo caller: " + error.getMessage()));
            return 0;
        }
    }

    public static synchronized int setName(String value, net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        load();
        if (value == null || value.isBlank() || value.length() > 32) {
            source.sendFeedback(Component.literal("§cNPC name must be between 1 and 32 characters."));
            return 0;
        }
        name = value.trim();
        try { save(); source.sendFeedback(Component.literal("§aBingo caller named " + name + ".")); return 1; }
        catch (IOException error) { source.sendFeedback(Component.literal("§cCould not save NPC name.")); return 0; }
    }

    public static synchronized int setSkinUrl(String value, net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        load();
        String url = value == null ? "" : value.trim();
        if (!(url.startsWith("https://") || url.startsWith("http://")) || url.length() > 2048) {
            source.sendFeedback(Component.literal("§cUse a direct HTTP(S) skin-image URL."));
            return 0;
        }
        skinUrl = url;
        try {
            save();
            source.sendFeedback(Component.literal("§aSkin image URL saved for " + name + "."));
            return 1;
        } catch (IOException error) {
            source.sendFeedback(Component.literal("§cCould not save NPC skin URL."));
            return 0;
        }
    }

    public static synchronized int setNumber(int value, net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        load();
        number = value;
        try { save(); source.sendFeedback(Component.literal("§aBingo hologram number set to " + number + ".")); return 1; }
        catch (IOException error) { source.sendFeedback(Component.literal("§cCould not save Bingo number.")); return 0; }
    }

    public static synchronized int preview(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        load();
        if (!configured) {
            source.sendFeedback(Component.literal("§cSet the caller's stage position first with /amap setupnpc."));
            return 0;
        }
        previewTicks = 20 * 30;
        source.sendFeedback(Component.literal("§aBingo caller preview enabled for 30 seconds."));
        return 1;
    }

    public static synchronized void tick() {
        load();
        if (previewTicks > 0) previewTicks--;
    }

    public static synchronized boolean visible() { load(); return configured && previewTicks > 0; }
    public static synchronized double x() { load(); return x; }
    public static synchronized double y() { load(); return y; }
    public static synchronized double z() { load(); return z; }
    public static synchronized String name() { load(); return name; }
    public static synchronized String skinUrl() { load(); return skinUrl; }
    public static synchronized int number() { load(); return number; }
    public static synchronized float armSwing() {
        return (float)Math.sin((System.currentTimeMillis() % 1600L) / 1600.0 * Math.PI * 2.0) * 32.0f;
    }
}
