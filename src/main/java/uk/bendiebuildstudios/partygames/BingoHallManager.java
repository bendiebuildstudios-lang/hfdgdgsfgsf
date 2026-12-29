package uk.bendiebuildstudios.partygames;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/** Bingo-only venue storage. Deliberately independent from Among Us/Hide and Seek map layouts. */
public final class BingoHallManager {
    public record Point(int x, int y, int z) {}
    private static String activeHall = "";
    private static Point waypoint;
    private static Point warpPoint;
    private static boolean waypointTracking;
    private BingoHallManager() {}

    private static Path directory() {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("config/partygames/bingo-halls");
    }
    private static String safeName(String name) {
        return name == null ? "" : name.trim().replaceAll("[^A-Za-z0-9_-]", "_");
    }
    private static Path file(String name) { return directory().resolve(safeName(name) + ".json"); }
    public static String activeHallName() { return activeHall; }
    public static Point activeWaypoint() { return waypoint; }
    public static Point activeWarpPoint() { return warpPoint; }
    public static boolean waypointTracking() { return waypointTracking && waypoint != null && warpPoint != null; }

    static final java.util.List<String> PRESETS=java.util.List.of("british","american","arcade","food","disney","marvel","fortnite","pokemon","imaginefun");
    static void selectPreset(PartyGamesGameState.Mode mode,PartyGamesImageTheme.Theme theme){
        String id=switch(mode){case BRITISH_90->"british";case AMERICAN_75->"american";case ARCADE_4X4->"arcade";case IMAGE_5X5->theme.id();};
        if(!Files.isRegularFile(file(id)))return;
        try{var data=JsonParser.parseString(Files.readString(file(id))).getAsJsonObject();
            var wp=readPoint(data.get("waypoint"));var warp=readPoint(data.get("warpPoint"));
            activeHall=id;waypoint=wp;warpPoint=warp;waypointTracking=false;
        }catch(Exception ignored){}
    }
    public static void announceBingoStart() {
        Minecraft client=Minecraft.getInstance();
        if(client.player==null)return;
        String place=activeHall.isBlank()?"the selected Bingo venue":activeHall;
        client.player.sendSystemMessage(Component.literal("§6BINGO IS STARTING AT "+place.toUpperCase(java.util.Locale.ROOT)+"!"));
        client.player.sendSystemMessage(Component.literal("§eGoing to the hall is OPTIONAL. To join in person, use /warp shmoozies."));
    }
    public static int create(String requested, net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        String name = safeName(requested);
        if (name.isBlank()) { source.sendFeedback(Component.literal("§cChoose a Bingo hall name.")); return 0; }
        try {
            Files.createDirectories(directory());
            Path target = file(name);
            if (Files.exists(target)) { source.sendFeedback(Component.literal("§cBingo hall already exists: " + name + ". Use /bmap hall edit " + name + " or /bmap hall use " + name + ".")); return 0; }
            if (PartyMapNameRegistry.takenAnywhere(name)) {
                source.sendFeedback(Component.literal("§c" + PartyMapNameRegistry.conflictMessage(name))); return 0;
            }
            JsonObject data = new JsonObject();
            data.addProperty("name", name);
            Files.writeString(target, data.toString(), StandardCharsets.UTF_8);
            activeHall = name; waypoint = null; warpPoint = null; waypointTracking = false;
            source.sendFeedback(Component.literal("§aCreated Bingo hall " + name + ". Bingo NPC setup and animations will be saved separately for this hall."));
            return 1;
        } catch (IOException ex) {
            source.sendFeedback(Component.literal("§cCould not create Bingo hall: " + ex.getMessage())); return 0;
        }
    }

    public static int edit(String requested, net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        return activate(requested, source, true);
    }
    public static int use(String requested, net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        return activate(requested, source, false);
    }
    private static int activate(String requested, net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source, boolean editing) {
        String name = safeName(requested);
        if(PRESETS.contains(name)&&!Files.exists(file(name)))return create(name,source);
        if (name.isBlank() || !Files.isRegularFile(file(name))) {
            source.sendFeedback(Component.literal("§cBingo hall not found. Create it with /bmap hall create " + name + ".")); return 0;
        }
        try {
            JsonObject data = JsonParser.parseString(Files.readString(file(name), StandardCharsets.UTF_8)).getAsJsonObject();
            activeHall = name;
            waypoint = readPoint(data.get("waypoint"));
            warpPoint = readPoint(data.get("warpPoint"));
            waypointTracking = false;
            source.sendFeedback(Component.literal("§a" + (editing ? "Editing" : "Active Bingo hall") + ": " + name + ". Minigame maps are unchanged."));
            return 1;
        } catch (Exception ex) {
            source.sendFeedback(Component.literal("§cCould not load Bingo hall " + name + ": " + ex.getMessage())); return 0;
        }
    }
    public static int list(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        List<String> names = new ArrayList<>();
        try {
            if (Files.isDirectory(directory())) try (var files = Files.list(directory())) {
                files.filter(p -> p.getFileName().toString().endsWith(".json"))
                    .forEach(p -> names.add(p.getFileName().toString().replaceFirst("\\.json$", "")));
            }
        } catch (IOException ex) {
            source.sendFeedback(Component.literal("§cCould not list Bingo halls: " + ex.getMessage())); return 0;
        }
        names.sort(String.CASE_INSENSITIVE_ORDER);
        source.sendFeedback(Component.literal("§eSaved Bingo halls: " + (names.isEmpty() ? "none" : String.join(", ", names))
            + (activeHall.isBlank() ? "" : " • Active: " + activeHall)));
        return names.isEmpty() ? 0 : 1;
    }
    /** Save the block where the server's /warp command deposits players. */
    public static int setWarpPoint(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        if (activeHall.isBlank() || Minecraft.getInstance().player == null) {
            source.sendFeedback(Component.literal("§cSelect a Bingo hall first with /bmap hall use <name>."));
            return 0;
        }
        BlockPos pos = Minecraft.getInstance().player.blockPosition();
        warpPoint = new Point(pos.getX(), pos.getY() - 1, pos.getZ());
        try {
            JsonObject data = JsonParser.parseString(Files.readString(file(activeHall), StandardCharsets.UTF_8)).getAsJsonObject();
            JsonArray p = new JsonArray(); p.add(warpPoint.x()); p.add(warpPoint.y()); p.add(warpPoint.z());
            data.add("warpPoint", p);
            Files.writeString(file(activeHall), data.toString(), StandardCharsets.UTF_8);
            source.sendFeedback(Component.literal("§aWarp starting point saved. Now stand at the Bingo hall and run /bmap hall waypoint."));
            return 1;
        } catch (Exception ex) {
            source.sendFeedback(Component.literal("§cCould not save warp point: " + ex.getMessage()));
            return 0;
        }
    }

    public static int setWaypoint(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        if (activeHall.isBlank() || Minecraft.getInstance().player == null) {
            source.sendFeedback(Component.literal("§cSelect a Bingo hall first with /bmap hall use <name>.")); return 0;
        }
        BlockPos pos = Minecraft.getInstance().player.blockPosition();
        waypoint = new Point(pos.getX(), pos.getY() - 1, pos.getZ());
        try {
            JsonObject data = JsonParser.parseString(Files.readString(file(activeHall), StandardCharsets.UTF_8)).getAsJsonObject();
            JsonArray p = new JsonArray(); p.add(waypoint.x()); p.add(waypoint.y()); p.add(waypoint.z());
            data.add("waypoint", p);
            if (warpPoint != null) { JsonArray start = new JsonArray(); start.add(warpPoint.x()); start.add(warpPoint.y()); start.add(warpPoint.z()); data.add("warpPoint", start); }
            Files.writeString(file(activeHall), data.toString(), StandardCharsets.UTF_8);
            source.sendFeedback(Component.literal("§aBingo waypoint saved for " + activeHall + "."));
            return 1;
        } catch (Exception ex) {
            source.sendFeedback(Component.literal("§cCould not save Bingo waypoint: " + ex.getMessage())); return 0;
        }
    }
    /** Prints the complete Bingo-hall setup walkthrough, including the optional Disney-only snow-woman. */
    public static int guide(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        source.sendFeedback(Component.literal("§b/bmap hall use <preset> then /bmap setupnpc • "+String.join(", ",PRESETS)));
        if(!PartyBingoNpc.hasPokemonSkin())source.sendFeedback(Component.literal("§ePokémon still needs a caller skin."));
        String[] steps = {
            "§6BINGO HALL SETUP — STEP BY STEP",
            "§e1. Create a hall: §f/bmap hall create <name>",
            "§e2. Select an existing hall: §f/bmap hall use <name> §7(or /bmap hall edit <name>)",
            "§e3. Stand where /warp drops players and run §f/bmap hall addwarp",
            "§e4. Stand at the Bingo hall destination and run §f/bmap hall waypoint",
            "§e5. Enable the glowing route with §f/bmap hall track. It guides players from the warp point to the hall.",
            "§e6. Set up the Bingo caller: stand where the caller should appear and run §f/bmap setupnpc",
            "§e7. Optional caller walk: §f/bmap recordwalk §7→ walk the route → §f/bmap stopwalk",
            "§e8. Add a pet hat: hold the item you want on the pet's head and run §f/bmap addhat",
            "§e9. Preview the caller: §f/bmap preview",
            "§e10. Place the large current-number display where you stand: §f/bmap setbingonumber",
            "§e11. Place the independent latest-five display above you: §f/bmap setbingolastfive",
            "§7Both holograms face viewers horizontally and update as calls are made. Reposition either one by running its command again.",
            "§dDISNEY IMAGE BINGO ONLY — SNOW-WOMAN ASSEMBLY",
            "§e12. Build/place the seven ingredients: 2 wool, 2 sticks, 1 carrot and 2 buttons.",
            "§e13. Look directly at each ingredient block and run its matching command:",
            "§f/bmap disney snowwoman wool1   /bmap disney snowwoman wool2",
            "§f/bmap disney snowwoman stick1  /bmap disney snowwoman stick2",
            "§f/bmap disney snowwoman carrot  /bmap disney snowwoman button1",
            "§f/bmap disney snowwoman button2",
            "§e14. Stand where the snow-woman should assemble, face the direction she should look, then run §f/bmap disney snowwoman set",
            "§e15. Check all saved positions with §f/bmap disney snowwoman status",
            "§aWhen Disney Image Bingo starts, the saved ingredients fly in and assemble. Other Bingo themes are unaffected.",
            "§7Hall list: /bmap hall list  •  Warp-to-hall trail: /bmap hall track"
        };
        for (String step : steps) source.sendFeedback(Component.literal(step));
        return 1;
    }

    public static int toggleWaypoint(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        if (waypoint == null || warpPoint == null) { source.sendFeedback(Component.literal("§cSave both ends first: /bmap hall addwarp at the warp landing, then /bmap hall waypoint at the hall.")); return 0; }
        waypointTracking = !waypointTracking;
        source.sendFeedback(Component.literal(waypointTracking ? "§aBingo hall waypoint guidance enabled." : "§eBingo hall waypoint guidance hidden."));
        return 1;
    }
    private static Point readPoint(com.google.gson.JsonElement value) {
        if (value == null || !value.isJsonArray()) return null;
        JsonArray a = value.getAsJsonArray();
        return a.size() == 3 ? new Point(a.get(0).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsInt()) : null;
    }
}
