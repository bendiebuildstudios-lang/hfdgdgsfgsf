package uk.bendiebuildstudios.partygames;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;

/** Disney Bingo-only physical snow-woman ingredient setup and animated assembly. */
public final class PartyDisneySnowWoman {
    private static final String[] PARTS = {"wool1","wool2","stick1","stick2","carrot","button1","button2"};
    private static final Map<String, BlockPos> SOURCES = new LinkedHashMap<>();
    private static BlockPos target;
    private static float targetYaw;
    private static int animationTicks = -1;
    private static boolean assembled;
    private static String loadedHall;
    private static final int FLIGHT_TICKS = 100;

    private PartyDisneySnowWoman() {}

    private static Path file() {
        String hall = BingoHallManager.activeHallName();
        String suffix = hall == null || hall.isBlank() ? "" : "-" + hall.replaceAll("[^A-Za-z0-9_-]", "_");
        return Minecraft.getInstance().gameDirectory.toPath().resolve("config/partygames/disney-snowwoman" + suffix + ".json");
    }

    private static void load() {
        String hall = BingoHallManager.activeHallName();
        hall = hall == null ? "" : hall;
        if (hall.equals(loadedHall)) return;
        loadedHall = hall;
        SOURCES.clear(); target = null; targetYaw = 0; animationTicks = -1; assembled = false;
        try {
            JsonObject data = JsonParser.parseString(Files.readString(file(), StandardCharsets.UTF_8)).getAsJsonObject();
            for (String part : PARTS) {
                if (!data.has(part) || !data.get(part).isJsonArray()) continue;
                JsonArray a = data.getAsJsonArray(part);
                if (a.size() == 3) SOURCES.put(part, new BlockPos(a.get(0).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsInt()));
            }
            if (data.has("target") && data.get("target").isJsonArray()) {
                JsonArray a = data.getAsJsonArray("target");
                if (a.size() == 3) target = new BlockPos(a.get(0).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsInt());
            }
            targetYaw = data.has("yaw") ? data.get("yaw").getAsFloat() : 0;
        } catch (Exception ignored) { }
    }

    private static int save(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source, String message) {
        try {
            Path path = file();
            Files.createDirectories(path.getParent());
            JsonObject data = new JsonObject();
            for (String part : PARTS) {
                BlockPos pos = SOURCES.get(part);
                if (pos != null) data.add(part, array(pos));
            }
            if (target != null) data.add("target", array(target));
            data.addProperty("yaw", targetYaw);
            Files.writeString(path, data.toString(), StandardCharsets.UTF_8);
            source.sendFeedback(Component.literal("§a[" + BingoHallManager.activeHallName() + "] " + message));
            return 1;
        } catch (IOException ex) {
            source.sendFeedback(Component.literal("§cCould not save Disney snow-woman setup: " + ex.getMessage()));
            return 0;
        }
    }

    private static JsonArray array(BlockPos pos) {
        JsonArray a = new JsonArray(); a.add(pos.getX()); a.add(pos.getY()); a.add(pos.getZ()); return a;
    }

    public static synchronized int setPart(String part, net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        if(BingoHallManager.resolveTarget("",source).isBlank()) return 0;
        load();
        if (!java.util.List.of(PARTS).contains(part)) {
            source.sendFeedback(Component.literal("§cUnknown part. Use wool1, wool2, stick1, stick2, carrot, button1 or button2."));
            return 0;
        }
        Minecraft client = Minecraft.getInstance();
        if (client.player == null) return 0;
        BlockPos saved = client.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit
            ? hit.getBlockPos() : client.player.blockPosition().below();
        SOURCES.put(part, saved);
        return save(source, "Saved " + part + " at " + saved + ". Look directly at the ingredient block when recording it.");
    }

    public static synchronized int setTarget(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null) return 0;
        if(BingoHallManager.resolveTarget("",source).isBlank()) return 0;
        load();
        target = client.player.blockPosition();
        targetYaw = client.player.getYRot();
        return save(source, "Disney snow-woman assembly position and facing saved.");
    }

    public static synchronized int status(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        load();
        int configured = SOURCES.size();
        source.sendFeedback(Component.literal("§eDisney snow-woman setup [" + BingoHallManager.activeHallName() + "]: " + configured + "/7 ingredients saved; assembly position " + (target == null ? "not set" : target.toShortString()) + "."));
        return configured == 7 && target != null ? 1 : 0;
    }

    public static synchronized void begin() {
        load();
        if (SOURCES.size() != PARTS.length || target == null) return;
        animationTicks = 0;
        assembled = false;
    }

    public static synchronized void tick() {
        if (animationTicks < 0) return;
        Minecraft client = Minecraft.getInstance();
        if (!PartyGamesGameState.active || PartyGamesGameState.mode != PartyGamesGameState.Mode.IMAGE_5X5
                || PartyGamesGameState.imageTheme != PartyGamesImageTheme.Theme.DISNEY) {
            animationTicks = -1;
            assembled = false;
            return;
        }
        animationTicks++;
        if (animationTicks >= FLIGHT_TICKS) assembled = true;
        if (client.level != null && animationTicks < FLIGHT_TICKS && animationTicks % 2 == 0) {
            for (String part : PARTS) {
                double t = Math.min(1.0, Math.max(0.0, (animationTicks - PARTS_INDEX(part) * 5) / (double) FLIGHT_TICKS));
                BlockPos from = SOURCES.get(part);
                if (from == null) continue;
                double[] end = destination(part);
                double x = lerp(from.getX() + 0.5, target.getX() + end[0], t);
                double y = lerp(from.getY() + 0.5, target.getY() + end[1], t) + Math.sin(t * Math.PI) * 1.1;
                double z = lerp(from.getZ() + 0.5, target.getZ() + end[2], t);
                client.level.addParticle(ParticleTypes.SNOWFLAKE, x, y, z, 0, 0.025, 0);
                client.level.addParticle(ParticleTypes.END_ROD, x, y, z, 0, 0.012, 0);
            }
        }
    }

    private static int PARTS_INDEX(String part) {
        for (int i = 0; i < PARTS.length; i++) if (PARTS[i].equals(part)) return i;
        return 0;
    }
    private static double lerp(double a, double b, double t) { return a + (b - a) * t; }

    private static double[] destination(String part) {
        return switch (part) {
            case "wool1" -> new double[]{0, 0.55, 0};
            case "wool2" -> new double[]{0, 1.25, 0};
            case "stick1" -> new double[]{-0.55, 0.95, 0};
            case "stick2" -> new double[]{0.55, 0.95, 0};
            case "carrot" -> new double[]{0, 1.35, 0.42};
            case "button1" -> new double[]{-0.13, 1.25, 0.36};
            default -> new double[]{0.13, 1.25, 0.36};
        };
    }

    public static synchronized boolean visible() { return animationTicks >= 0 && target != null; }
    public static synchronized boolean assembled() { return assembled; }
    public static synchronized double x(String part) {
        load(); BlockPos from = SOURCES.get(part); if (from == null || target == null) return 0;
        return position(part)[0];
    }
    public static synchronized double y(String part) {
        load(); BlockPos from = SOURCES.get(part); if (from == null || target == null) return 0;
        return position(part)[1];
    }
    public static synchronized double z(String part) {
        load(); BlockPos from = SOURCES.get(part); if (from == null || target == null) return 0;
        return position(part)[2];
    }
    public static synchronized float yaw() { load(); return targetYaw; }
    public static synchronized String[] parts() { return PARTS.clone(); }

    private static double[] position(String part) {
        BlockPos from = SOURCES.get(part);
        double[] end = destination(part);
        double t = assembled ? 1.0 : Math.min(1.0, Math.max(0.0, (animationTicks - PARTS_INDEX(part) * 5) / (double) FLIGHT_TICKS));
        double arc = assembled ? 0 : Math.sin(t * Math.PI) * 1.1;
        double a = from.getX() + 0.5, b = from.getY() + 0.5, c = from.getZ() + 0.5;
        double dy = target.getY() + end[1];
        double angle = Math.toRadians(targetYaw);
        double rx = end[0] * Math.cos(angle) - end[2] * Math.sin(angle);
        double rz = end[0] * Math.sin(angle) + end[2] * Math.cos(angle);
        return new double[]{lerp(a, target.getX() + 0.5 + rx, t), lerp(b, dy, t) + arc, lerp(c, target.getZ() + 0.5 + rz, t)};
    }
}
