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
    private static String activeHall = "",preferredHall="";
    private static boolean preferenceLoaded;
    private static Point waypoint;
    private static Point warpPoint;
    private static boolean waypointTracking;
    private static String activeWarpCommand="", defaultWarpCommand;
    private static final String LEGACY_WARP="/warp shmoozies";
    private BingoHallManager() {}

    private static Path directory() {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("config/partygames/bingo-halls");
    }
    private static String safeName(String name) {
        return name == null ? "" : name.trim().replaceAll("[^A-Za-z0-9_-]", "_");
    }
    private static Path file(String name) { return directory().resolve(safeName(name) + ".json"); }
    public static String activeHallName() { loadPreference();return activeHall; }
    private static Path selectionFile(){return directory().resolveSibling("bingo-hall-selection.json");}
    private static boolean readVenue(String name){
        if(name==null||name.isBlank()||!Files.isRegularFile(file(name)))return false;
        try{var data=JsonParser.parseString(Files.readString(file(name))).getAsJsonObject();
            var wp=readPoint(data.get("waypoint"));var warp=readPoint(data.get("warpPoint"));
            activeHall=name;waypoint=wp;warpPoint=warp;activeWarpCommand=readWarpCommand(data);waypointTracking=false;return true;
        }catch(Exception ignored){return false;}
    }
    private static void loadPreference(){
        if(preferenceLoaded)return;preferenceLoaded=true;
        try{var j=JsonParser.parseString(Files.readString(selectionFile())).getAsJsonObject();String name=savedHall(j.get("hall").getAsString());if(!name.isBlank()&&readVenue(name))preferredHall=name;}catch(Exception ignored){}
    }
    private static void prefer(String name){
        preferenceLoaded=true;preferredHall=name;
        try{Path path=selectionFile();Files.createDirectories(path.getParent());JsonObject j=new JsonObject();j.addProperty("hall",name);Path tmp=path.resolveSibling(path.getFileName()+".tmp");Files.writeString(tmp,j.toString(),StandardCharsets.UTF_8);
            try{Files.move(tmp,path,java.nio.file.StandardCopyOption.ATOMIC_MOVE,java.nio.file.StandardCopyOption.REPLACE_EXISTING);}catch(java.nio.file.AtomicMoveNotSupportedException e){Files.move(tmp,path,java.nio.file.StandardCopyOption.REPLACE_EXISTING);}
        }catch(Exception ignored){}
    }
    static int auto(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
        if(PartyGamesGameState.active){source.sendFeedback(Component.literal("§cFinish the active Bingo game before changing halls."));return 0;}
        prefer("");source.sendFeedback(Component.literal("§aAutomatic theme-based hall selection enabled. Use /bmap hall use <name> for an all-theme hall."));return 1;
    }
    /** Resolve a saved name exactly or by unambiguous case-insensitive match. Never silently create a hall. */
    public static String savedHall(String requested) {
        if (requested == null || !requested.matches("[A-Za-z0-9_-]+")) return "";
        if (Files.isRegularFile(file(requested))) return requested;
        var matches = hallNames().stream().filter(n -> n.equalsIgnoreCase(requested) && Files.isRegularFile(file(n))).toList();
        return matches.size() == 1 ? matches.getFirst() : "";
    }
    static String resolveTarget(String requested, net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        loadPreference();String name = savedHall(requested == null || requested.isBlank() ? activeHall : requested);
        if(name.isBlank()) source.sendFeedback(Component.literal("§cChoose an existing Bingo hall by name. /bmap hall list • /bmap hall create <name>"));
        return name;
    }
    /** Named setup selects the requested hall explicitly for NPC recording and route preview. */
    static boolean selectForSetup(String requested, net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        String name=resolveTarget(requested,source);
        if(name.isBlank())return false;
        if(name.equals(activeHall))return true;
        if(PartyGamesGameState.active){source.sendFeedback(Component.literal("§cFinish the active Bingo round before switching halls for setup."));return false;}
        if(PartyBingoNpc.isRecordingWalk()){source.sendFeedback(Component.literal("§cStop the caller walk recording for "+activeHall+" before switching halls."));return false;}
        return activate(name,source,true)==1;
    }
    public static Point activeWaypoint() { loadPreference();return waypoint; }
    public static Point activeWarpPoint() { loadPreference();return warpPoint; }
    public static boolean waypointTracking() { loadPreference();return waypointTracking && waypoint != null && warpPoint != null; }

    static final java.util.List<String> PRESETS=java.util.List.of("british","american","arcade","food","disney","marvel","fortnite","pokemon","imaginefun");
    static List<String> themes(){return PRESETS;}
    private static String validTheme(String value){String id=value==null?"":value.toLowerCase(Locale.ROOT).strip();return PRESETS.contains(id)?id:"";}
    /** Templates are identifiers only; saved halls are independently named JSON files. */
    static String themeOf(String hall){
        if(hall==null||hall.isBlank()||!Files.isRegularFile(file(hall)))return "";
        try{JsonObject j=JsonParser.parseString(Files.readString(file(hall))).getAsJsonObject();if(j.has("theme")){String theme=validTheme(j.get("theme").getAsString());if(!theme.isBlank())return theme;}}catch(Exception ignored){}
        return validTheme(hall);
    }
    static String hallForPreset(PartyGamesGameState.Mode mode,PartyGamesImageTheme.Theme theme){
        loadPreference();
        if(!preferredHall.isBlank()&&!savedHall(preferredHall).isBlank())return preferredHall;
        String id=switch(mode){case BRITISH_90->"british";case AMERICAN_75->"american";case ARCADE_4X4->"arcade";case IMAGE_5X5->theme.id();};
        if(id.equals(themeOf(activeHall)))return activeHall;
        String named=hallNames().stream().filter(h->id.equals(themeOf(h))).findFirst().orElse("");
        if(!named.isBlank())return named;
        return !savedHall(activeHall).isBlank()?activeHall:hallNames().stream().findFirst().orElse("");
    }
    static void selectPreset(PartyGamesGameState.Mode mode,PartyGamesImageTheme.Theme theme){
        readVenue(hallForPreset(mode,theme));
    }
    static void selectRemoteHall(String requested,PartyGamesGameState.Mode mode,PartyGamesImageTheme.Theme theme){
        loadPreference();String name=savedHall(requested);
        if(name.isBlank()||!readVenue(name))selectPreset(mode,theme);
    }
    private static Path warpSettings(){return directory().resolveSibling("bingo-warp-command.json");}
    private static String readWarpCommand(JsonObject data){
        try{return BingoWarpCommand.normalize(data.has("warpCommand")?data.get("warpCommand").getAsString():"");}
        catch(RuntimeException ignored){return "";}
    }
    private static String globalWarp(){
        if(defaultWarpCommand==null){
            defaultWarpCommand=LEGACY_WARP;
            try{String cmd=readWarpCommand(JsonParser.parseString(Files.readString(warpSettings())).getAsJsonObject());if(!cmd.isBlank())defaultWarpCommand=cmd;}
            catch(Exception ignored){}
        }
        return defaultWarpCommand;
    }
    public static String travelCommand(){loadPreference();return activeWarpCommand.isBlank()?globalWarp():activeWarpCommand;}
    public static int setTravelCommand(String requested,String value,net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
        boolean all=requested.equalsIgnoreCase("all");
        String hall=all?"all":resolveTarget(requested,source);if(hall.isBlank())return 0;
        String command=BingoWarpCommand.normalize(value);
        if(command.isBlank()){source.sendFeedback(Component.literal("§cEnter a travel command, for example /visit bendie."));return 0;}
        try{
            Path path=all?warpSettings():file(hall);
            JsonObject data=all?new JsonObject():JsonParser.parseString(Files.readString(path)).getAsJsonObject();
            data.addProperty("warpCommand",command);
            Files.createDirectories(path.getParent());
            Path tmp=path.resolveSibling(path.getFileName()+".tmp");
            Files.writeString(tmp,data.toString(),StandardCharsets.UTF_8);
            try{Files.move(tmp,path,java.nio.file.StandardCopyOption.ATOMIC_MOVE,java.nio.file.StandardCopyOption.REPLACE_EXISTING);}
            catch(java.nio.file.AtomicMoveNotSupportedException e){Files.move(tmp,path,java.nio.file.StandardCopyOption.REPLACE_EXISTING);}
            if(all)defaultWarpCommand=command;else if(hall.equals(activeHall))activeWarpCommand=command;
            source.sendFeedback(Component.literal("§aBingo travel command for "+(all?"all halls without an override":hall)+": "+command+" (announcement only; not executed)."));
            return 1;
        }catch(Exception e){source.sendFeedback(Component.literal("§cCould not save Bingo travel command: "+e.getMessage()));return 0;}
    }
    public static void announceBingoStart(){announceBingoStart(activeHall,travelCommand());}
    public static void announceBingoStart(String hall,String command) {
        Minecraft client = Minecraft.getInstance();
        if(client.player==null)return;
        String place=hall!=null&&hall.matches("[A-Za-z0-9_-]{1,80}")?hall:"the selected Bingo venue";
        String travel=BingoWarpCommand.normalize(command);
        client.player.sendSystemMessage(Component.literal("§6BINGO IS STARTING AT "+place.toUpperCase(java.util.Locale.ROOT)+"!"));
        if(!travel.isBlank())client.player.sendSystemMessage(Component.literal("§eGoing to the hall is OPTIONAL. To join in person, use "+travel+"."));
    }
    public static int create(String requested, net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        String legacy=validTheme(requested);return create(requested,legacy.isBlank()?"british":legacy,source);
    }
    public static int create(String requested,String template,net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        loadPreference();String name = safeName(requested),theme=validTheme(template);
        if(theme.isBlank()){source.sendFeedback(Component.literal("§cChoose a theme: "+String.join(", ",PRESETS)));return 0;}
        if (name.isBlank()) { source.sendFeedback(Component.literal("§cChoose a Bingo hall name.")); return 0; }
        if(!name.equals(activeHall)&&PartyBingoNpc.isRecordingWalk()){
            source.sendFeedback(Component.literal("§cStop the caller walk recording before creating another hall."));return 0;
        }
        if(PartyGamesGameState.active){source.sendFeedback(Component.literal("§cFinish the active Bingo round before creating a hall."));return 0;}
        try {
            Files.createDirectories(directory());
            Path target = file(name);
            if (Files.exists(target)) { source.sendFeedback(Component.literal("§cBingo hall already exists: " + name + ". Use /bmap hall edit " + name + " or /bmap hall use " + name + ".")); return 0; }
            if (PartyMapNameRegistry.takenAnywhere(name)) {
                source.sendFeedback(Component.literal("§c" + PartyMapNameRegistry.conflictMessage(name))); return 0;
            }
            JsonObject data = new JsonObject();
            data.addProperty("name", name);data.addProperty("theme",theme);
            Files.writeString(target, data.toString(), StandardCharsets.UTF_8);
            activeHall = name; waypoint = null; warpPoint = null; activeWarpCommand=""; waypointTracking = false;prefer(name);
            source.sendFeedback(Component.literal("§aCreated Bingo hall "+name+" linked to "+theme+". Any Bingo theme can be played here."));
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
        loadPreference();String name = safeName(requested);
        String existing=savedHall(requested);
        if(!existing.isBlank())name=existing;
        if(!name.equals(activeHall)&&PartyBingoNpc.isRecordingWalk()){
            source.sendFeedback(Component.literal("§cStop the caller walk recording for "+activeHall+" before switching halls."));return 0;
        }
        if(!name.equals(activeHall)&&PartyGamesGameState.active){
            source.sendFeedback(Component.literal("§cFinish the active Bingo round before switching halls."));return 0;
        }
        if (name.isBlank() || !Files.isRegularFile(file(name))) {
            source.sendFeedback(Component.literal("§cBingo hall not found. Create it with /bmap hall create "+name+" <theme>.")); return 0;
        }
        try {
            JsonObject data = JsonParser.parseString(Files.readString(file(name), StandardCharsets.UTF_8)).getAsJsonObject();
            activeHall = name;
            waypoint = readPoint(data.get("waypoint"));
            warpPoint = readPoint(data.get("warpPoint"));
            activeWarpCommand=readWarpCommand(data);
            waypointTracking = false;prefer(name);
            String template=themeOf(name);source.sendFeedback(Component.literal("§a"+(editing?"Editing":"Active Bingo hall")+": "+name+(template.isBlank()?"":" • "+template)+" • all themes supported."));
            return 1;
        } catch (Exception ex) {
            source.sendFeedback(Component.literal("§cCould not load Bingo hall " + name + ": " + ex.getMessage())); return 0;
        }
    }
    public static List<String> hallNames() {
        var names = new java.util.LinkedHashSet<String>();
        try {
            if (Files.isDirectory(directory())) try (var files = Files.list(directory())) {
                files.filter(p -> p.getFileName().toString().endsWith(".json"))
                    .forEach(p -> names.add(p.getFileName().toString().replaceFirst("\\.json$", "")));
            }
        } catch (IOException ignored) {}
        return names.stream().sorted(String.CASE_INSENSITIVE_ORDER).toList();
    }
    public static int list(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        loadPreference();List<String> names = new ArrayList<>();
        try {
            if (Files.isDirectory(directory())) try (var files = Files.list(directory())) {
                files.filter(p -> p.getFileName().toString().endsWith(".json"))
                    .forEach(p -> names.add(p.getFileName().toString().replaceFirst("\\.json$", "")));
            }
        } catch (IOException ex) {
            source.sendFeedback(Component.literal("§cCould not list Bingo halls: " + ex.getMessage())); return 0;
        }
        names.sort(String.CASE_INSENSITIVE_ORDER);
        source.sendFeedback(Component.literal("§eSaved Bingo halls: " + (names.isEmpty() ? "none" : String.join(", ", names.stream().map(n->{String theme=themeOf(n);return theme.isBlank()?n:n+" ("+theme+")";}).toList()))
            + (activeHall.isBlank() ? "" : " • Active: " + activeHall)));
        return names.isEmpty() ? 0 : 1;
    }
    /** Change only the association; keep positions, route, NPC files and all other data untouched. */
    static int changeTheme(String requested,String newTheme,net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
        String hall=resolveTarget(requested,source),theme=validTheme(newTheme);if(hall.isBlank())return 0;
        if(theme.isBlank()){source.sendFeedback(Component.literal("§cChoose a theme: "+String.join(", ",PRESETS)));return 0;}
        if(PartyGamesGameState.active){source.sendFeedback(Component.literal("§cFinish Bingo before changing the hall theme."));return 0;}
        try{Path path=file(hall);JsonObject data=JsonParser.parseString(Files.readString(path)).getAsJsonObject();data.addProperty("theme",theme);Path tmp=path.resolveSibling(path.getFileName()+".tmp");Files.writeString(tmp,data.toString(),StandardCharsets.UTF_8);
            try{Files.move(tmp,path,java.nio.file.StandardCopyOption.ATOMIC_MOVE,java.nio.file.StandardCopyOption.REPLACE_EXISTING);}catch(java.nio.file.AtomicMoveNotSupportedException e){Files.move(tmp,path,java.nio.file.StandardCopyOption.REPLACE_EXISTING);}
            source.sendFeedback(Component.literal("§a"+hall+" is now linked to "+theme+". Existing setup kept; all themes remain playable."));return 1;
        }catch(Exception e){source.sendFeedback(Component.literal("§cCould not change the hall theme: "+e.getMessage()));return 0;}
    }
    /** Save the block where the server's /warp command deposits players. */
    public static int setWarpPoint(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        loadPreference();
        if (activeHall.isBlank() || Minecraft.getInstance().player == null) {
            source.sendFeedback(Component.literal("§cSelect a Bingo hall first with /bmap hall use <name>."));
            return 0;
        }
        BlockPos pos = Minecraft.getInstance().player.blockPosition();
        Point newPoint = new Point(pos.getX(), pos.getY() - 1, pos.getZ());
        try {
            JsonObject data = JsonParser.parseString(Files.readString(file(activeHall), StandardCharsets.UTF_8)).getAsJsonObject();
            JsonArray p = new JsonArray(); p.add(newPoint.x()); p.add(newPoint.y()); p.add(newPoint.z());
            data.add("warpPoint", p);
            Files.writeString(file(activeHall), data.toString(), StandardCharsets.UTF_8);
            warpPoint=newPoint;
            source.sendFeedback(Component.literal("§aWarp starting point saved for " + activeHall + ". Run /bmap hall waypoint " + activeHall + " at the hall."));
            return 1;
        } catch (Exception ex) {
            source.sendFeedback(Component.literal("§cCould not save warp point: " + ex.getMessage()));
            return 0;
        }
    }

    public static int setWaypoint(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        loadPreference();
        if (activeHall.isBlank() || Minecraft.getInstance().player == null) {
            source.sendFeedback(Component.literal("§cSelect a Bingo hall first with /bmap hall use <name>.")); return 0;
        }
        BlockPos pos = Minecraft.getInstance().player.blockPosition();
        Point newPoint = new Point(pos.getX(), pos.getY() - 1, pos.getZ());
        try {
            JsonObject data = JsonParser.parseString(Files.readString(file(activeHall), StandardCharsets.UTF_8)).getAsJsonObject();
            JsonArray p = new JsonArray(); p.add(newPoint.x()); p.add(newPoint.y()); p.add(newPoint.z());
            data.add("waypoint", p);
            if (warpPoint != null) { JsonArray start = new JsonArray(); start.add(warpPoint.x()); start.add(warpPoint.y()); start.add(warpPoint.z()); data.add("warpPoint", start); }
            Files.writeString(file(activeHall), data.toString(), StandardCharsets.UTF_8);
            waypoint=newPoint;
            source.sendFeedback(Component.literal("§aBingo waypoint saved for " + activeHall + "."));
            return 1;
        } catch (Exception ex) {
            source.sendFeedback(Component.literal("§cCould not save Bingo waypoint: " + ex.getMessage())); return 0;
        }
    }
    public static int removeRoutePoint(String requested,String kind,net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        String hall=resolveTarget(requested,source);if(hall.isBlank())return 0;
        if(!List.of("waypoint","warp","all").contains(kind))return 0;
        try{
            JsonObject data=JsonParser.parseString(Files.readString(file(hall),StandardCharsets.UTF_8)).getAsJsonObject();
            if(kind.equals("waypoint")||kind.equals("all"))data.remove("waypoint");
            if(kind.equals("warp")||kind.equals("all"))data.remove("warpPoint");
            Files.writeString(file(hall),data.toString(),StandardCharsets.UTF_8);
            if(hall.equals(activeHall)){waypoint=readPoint(data.get("waypoint"));warpPoint=readPoint(data.get("warpPoint"));waypointTracking=false;}
            source.sendFeedback(Component.literal("§aRemoved "+kind+" route point(s) for "+hall+"."));
            return 1;
        }catch(Exception e){source.sendFeedback(Component.literal("§cCould not edit "+hall+": "+e.getMessage()));return 0;}
    }
    public static int status(String requested,net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        String hall=resolveTarget(requested,source); if(hall.isBlank())return 0;
        try{
            JsonObject data=JsonParser.parseString(Files.readString(file(hall),StandardCharsets.UTF_8)).getAsJsonObject();
            source.sendFeedback(Component.literal("§e"+hall+(hall.equals(activeHall)?" (active)":"")+" • theme "+(themeOf(hall).isBlank()?"unlinked":themeOf(hall))+": warp "+readPoint(data.get("warpPoint"))+" • waypoint "+readPoint(data.get("waypoint"))+" • travel command "+(readWarpCommand(data).isBlank()?globalWarp():readWarpCommand(data))));
            return BingoHologramManager.status(hall,source);
        }catch(Exception e){source.sendFeedback(Component.literal("§cCould not read hall "+hall+": "+e.getMessage()));return 0;}
    }
    /** Opens the paged walkthrough instead of flooding chat with the whole guide. */
    public static int guide(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        Minecraft.getInstance().execute(() -> Minecraft.getInstance().gui.setScreen(new PartyDeveloperTutorialScreen("bingo")));
        return 1;
    }

    public static int toggleWaypoint(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        loadPreference();
        if (waypoint == null || warpPoint == null) { source.sendFeedback(Component.literal("§cSave both ends first: /bmap hall addwarp at the warp landing, then /bmap hall waypoint at the hall.")); return 0; }
        waypointTracking = !waypointTracking;
        source.sendFeedback(Component.literal(waypointTracking ? "§aBingo hall waypoint guidance enabled for "+activeHall+"." : "§eBingo hall waypoint guidance hidden for "+activeHall+"."));
        return 1;
    }
    private static Point readPoint(com.google.gson.JsonElement value) {
        if (value == null || !value.isJsonArray()) return null;
        JsonArray a = value.getAsJsonArray();
        return a.size() == 3 ? new Point(a.get(0).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsInt()) : null;
    }
}
