package uk.bendiebuildstudios.partygames;

import com.google.gson.*;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Style;

/** Shared Hunger Games / Battle Royale arena setup. Both command roots edit the same maps. */
public final class HungerGamesMapManager {
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("partygames-hg-maps.json");
    private static final Map<String, Arena> MAPS = new LinkedHashMap<>();
    private static String active = "default";
    private static int guidePage;
    private static boolean guideActive;
    private static boolean loaded;
    private HungerGamesMapManager() {}

    public record Arena(String name, List<BlockPos> spawns, List<BlockPos> chests,
                        BlockPos podium, BlockPos min, BlockPos max) {}
    private static final class MutableArena {
        String name; List<BlockPos> spawns=new ArrayList<>(), chests=new ArrayList<>();
        BlockPos podium, min, max;
        MutableArena(String name){this.name=name;}
        Arena freeze(){return new Arena(name,List.copyOf(spawns),List.copyOf(chests),podium,min,max);}
    }
    private static final Map<String, MutableArena> DATA = new LinkedHashMap<>();
    private static void load() {
        if(loaded)return; loaded=true;
        try {
            if(!Files.exists(FILE)){DATA.put("default",new MutableArena("default"));save();return;}
            JsonObject root=JsonParser.parseString(Files.readString(FILE)).getAsJsonObject();
            active=root.has("active")?root.get("active").getAsString():"default";
            JsonObject maps=root.getAsJsonObject("maps");
            if(maps!=null) for(var entry:maps.entrySet()){
                JsonObject j=entry.getValue().getAsJsonObject(); MutableArena a=new MutableArena(entry.getKey());
                readPositions(j.getAsJsonArray("spawns"),a.spawns);readPositions(j.getAsJsonArray("chests"),a.chests);
                a.podium=readPos(j.get("podium"));a.min=readPos(j.get("min"));a.max=readPos(j.get("max"));DATA.put(entry.getKey(),a);
            }
        } catch(Exception ignored){DATA.clear();}
        if(DATA.isEmpty())DATA.put("default",new MutableArena("default"));
        if(!DATA.containsKey(active))active=DATA.keySet().iterator().next();
    }
    private static void save(){
        JsonObject root=new JsonObject(), maps=new JsonObject();root.addProperty("active",active);
        for(MutableArena a:DATA.values()){
            JsonObject j=new JsonObject();j.add("spawns",positions(a.spawns));j.add("chests",positions(a.chests));
            if(a.podium!=null)j.add("podium",position(a.podium));if(a.min!=null)j.add("min",position(a.min));if(a.max!=null)j.add("max",position(a.max));
            maps.add(a.name,j);
        }
        root.add("maps",maps);
        try{Files.createDirectories(FILE.getParent());Files.writeString(FILE,new GsonBuilder().setPrettyPrinting().create().toJson(root));}
        catch(IOException ignored){}
    }
    private static JsonArray positions(List<BlockPos> list){JsonArray a=new JsonArray();for(BlockPos p:list)a.add(position(p));return a;}
    private static JsonArray position(BlockPos p){JsonArray a=new JsonArray();a.add(p.getX());a.add(p.getY());a.add(p.getZ());return a;}
    private static BlockPos readPos(JsonElement e){if(e==null||!e.isJsonArray())return null;JsonArray a=e.getAsJsonArray();return a.size()==3?new BlockPos(a.get(0).getAsInt(),a.get(1).getAsInt(),a.get(2).getAsInt()):null;}
    private static void readPositions(JsonArray a,List<BlockPos> out){if(a!=null)for(JsonElement e:a){BlockPos p=readPos(e);if(p!=null)out.add(p);}}
    private static MutableArena current(){load();return DATA.computeIfAbsent(active,MutableArena::new);}
    private static BlockPos here(){Minecraft c=Minecraft.getInstance();return c.player==null?null:c.player.blockPosition();}
    private static int fail(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource s,String msg){s.sendFeedback(Component.literal("§c"+msg));return 0;}
    private static int ok(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource s,String msg){s.sendFeedback(Component.literal("§a"+msg));return 1;}

    public static int create(String name, net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource s){
        load();String n=name.toLowerCase(Locale.ROOT);if(!n.matches("[a-z0-9_-]{1,32}"))return fail(s,"Use a map name with letters, numbers, _ or -.");
        if(DATA.containsKey(n))return fail(s,"That arena already exists.");
        if(PartyMapNameRegistry.takenAnywhere(n))return fail(s,PartyMapNameRegistry.conflictMessage(n));
        DATA.put(n,new MutableArena(n));active=n;save();int r=ok(s,"Created and selected HG arena '"+n+"'.");advanceGuide(0,s);return r;
    }
    /** Creates the HG/BR backing data for an existing shared PartyMapEditor map conversion. */
    public static int createForConversion(String name, net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource s) {
        load();
        String n=name.toLowerCase(Locale.ROOT);
        if(!n.matches("[a-z0-9_-]{1,32}"))return fail(s,"Use a map name with letters, numbers, _ or -.");
        if(DATA.containsKey(n)){active=n;save();return ok(s,"Selected existing HG/BR arena '"+n+"'.");}
        boolean sameSharedMap=PartyMapEditor.savedMapNames().stream().anyMatch(saved->saved.equalsIgnoreCase(n));
        if(!sameSharedMap&&PartyMapNameRegistry.takenAnywhere(n))return fail(s,PartyMapNameRegistry.conflictMessage(n));
        DATA.put(n,new MutableArena(n));active=n;save();int r=ok(s,"Created HG/BR setup data for converted shared map '"+n+"'.");advanceGuide(0,s);return r;
    }
    public static int use(String name, net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource s){
        load();String n=name.toLowerCase(Locale.ROOT);if(!DATA.containsKey(n))return fail(s,"Unknown arena. Use /hgmap list.");active=n;save();int r=ok(s,"Selected shared HG/BR arena '"+n+"'.");advanceGuide(0,s);return r;
    }
    public static int list(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource s){
        load();
        s.sendFeedback(Component.literal("§6SAVED HUNGER GAMES ARENAS — click a name to select it:"));
        for (String name : DATA.keySet()) {
            Component line = Component.literal((name.equals(active) ? "§a▶ " : "§e• ") + name)
                .withStyle(Style.EMPTY.withClickEvent(new ClickEvent.RunCommand("/hungergames map " + name)));
            s.sendFeedback(line);
        }
        s.sendFeedback(Component.literal("§7Active arena: " + active + " • Create one with /hungergames create <name>."));
        return 1;
    }
    public static int delete(String name, net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource s){
        load();String n=name==null?"":name.toLowerCase(Locale.ROOT);
        if(!DATA.containsKey(n))return fail(s,"Unknown HG/BR arena '"+n+"'.");
        DATA.remove(n);
        if(DATA.isEmpty())DATA.put("default",new MutableArena("default"));
        if(active.equals(n))active=DATA.keySet().iterator().next();
        save();
        return ok(s,"Deleted HG/BR arena '"+n+"'.");
    }
    public static List<String> mapNames(){load();return List.copyOf(DATA.keySet());}
    public static boolean selectForMenu(String name) {
        load();
        String selected = name == null ? "" : name.toLowerCase(Locale.ROOT);
        if (!DATA.containsKey(selected)) return false;
        active = selected;
        save();
        return true;
    }
    public static String exportArenaJson(String name) {
        load();
        String selected = name == null ? "" : name.toLowerCase(Locale.ROOT);
        MutableArena arena = DATA.get(selected);
        if (arena == null) return "";
        JsonObject json = new JsonObject();
        json.add("spawns", positions(arena.spawns));
        json.add("chests", positions(arena.chests));
        if (arena.podium != null) json.add("podium", position(arena.podium));
        if (arena.min != null) json.add("min", position(arena.min));
        if (arena.max != null) json.add("max", position(arena.max));
        return json.toString();
    }
    public static boolean importArenaJson(String name, String json) {
        load();
        String selected = name == null ? "" : name.toLowerCase(Locale.ROOT);
        if (!selected.matches("[a-z0-9_-]{1,32}") || json == null || json.isBlank()) return false;
        if (!DATA.containsKey(selected) && PartyMapNameRegistry.takenAnywhere(selected)) return false;
        try {
            JsonObject source = JsonParser.parseString(json).getAsJsonObject();
            MutableArena arena = new MutableArena(selected);
            readPositions(source.getAsJsonArray("spawns"), arena.spawns);
            readPositions(source.getAsJsonArray("chests"), arena.chests);
            arena.podium = readPos(source.get("podium"));
            arena.min = readPos(source.get("min"));
            arena.max = readPos(source.get("max"));
            DATA.put(selected, arena);
            active = selected;
            save();
            return true;
        } catch (RuntimeException ignored) {
            return false;
        }
    }
    public static boolean contains(String name){load();return DATA.containsKey(name == null ? "" : name.toLowerCase(Locale.ROOT));}
    public static int spawn(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource s){BlockPos p=here();if(p==null)return fail(s,"Join a world first.");current().spawns.add(p);save();int r=ok(s,"Added player spawn #"+current().spawns.size()+" at "+fmt(p));advanceGuide(1,s);PartyMapEditor.completeExternalGuideStep(2,s);return r;}
    public static int chest(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource s){BlockPos p=here();if(p==null)return fail(s,"Join a world first.");current().chests.add(p);save();int r=ok(s,"Registered chest #"+current().chests.size()+" at "+fmt(p));advanceGuide(2,s);PartyMapEditor.completeExternalGuideStep(3,s);return r;}
    public static int podium(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource s){BlockPos p=here();if(p==null)return fail(s,"Join a world first.");current().podium=p;save();int r=ok(s,"Podium location saved at "+fmt(p));advanceGuide(5,s);PartyMapEditor.completeExternalGuideStep(6,s);return r;}
    public static int pos1(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource s){BlockPos p=here();if(p==null)return fail(s,"Join a world first.");current().min=p;save();int r=ok(s,"Arena corner 1 saved at "+fmt(p));advanceGuide(3,s);PartyMapEditor.completeExternalGuideStep(4,s);return r;}
    public static int pos2(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource s){BlockPos p=here();if(p==null)return fail(s,"Join a world first.");current().max=p;save();int r=ok(s,"Arena corner 2 saved at "+fmt(p));advanceGuide(4,s);PartyMapEditor.completeExternalGuideStep(5,s);return r;}
    public static int clear(String what,net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource s){
        MutableArena a=current();switch(what.toLowerCase(Locale.ROOT)){
            case "spawns"->a.spawns.clear();case "chests"->a.chests.clear();case "podium"->a.podium=null;case "bounds"->{a.min=null;a.max=null;}case "all"->{a.spawns.clear();a.chests.clear();a.podium=null;a.min=null;a.max=null;}default->{return fail(s,"Choose spawns, chests, podium, bounds or all.");}}
        save();return ok(s,"Cleared "+what+" from arena '"+active+"'.");
    }
    public static int check(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource s) {
        MutableArena a = current();
        s.sendFeedback(Component.literal("§6BATTLE ROYALE / HUNGER GAMES SETUP CHECK"));
        checkLine(s, !a.spawns.isEmpty(), "Player spawn points", a.spawns.size() + " saved");
        checkLine(s, !a.chests.isEmpty(), "Loot chests", a.chests.size() + " saved");
        checkLine(s, a.podium != null, "Winner podium", a.podium == null ? "not set" : fmt(a.podium));
        checkLine(s, a.min != null && a.max != null, "Arena boundaries",
            a.min == null || a.max == null ? "not set" : fmt(a.min) + " to " + fmt(a.max));
        checkLine(s, hasArenaSetup(), "Arena readiness",
            hasArenaSetup() ? "ready for a match" : "finish the missing setup items above");
        return 1;
    }
    private static void checkLine(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource s,
                                  boolean done, String label, String detail) {
        s.sendFeedback(Component.literal((done ? "§a✓ " : "§c✗ ") + label + " §7— " + detail));
    }

    public static int info(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource s){
        MutableArena a=current();String bounds=a.min==null||a.max==null?"not set":fmt(a.min)+" to "+fmt(a.max);
        s.sendFeedback(Component.literal("§6HG/BR arena: §f"+active+"\n§eSpawns: §f"+a.spawns.size()+"\n§eChests: §f"+a.chests.size()+"\n§ePodium: §f"+(a.podium==null?"not set":fmt(a.podium))+"\n§eBounds: §f"+bounds));
        return 1;
    }
    private static final String[] GUIDE = {
        "§6HG/BR MAP GUIDE 1/7\n§fCreate an arena with /hgmap create <name>, or select one with /hgmap use <name>.",
        "§6HG/BR MAP GUIDE 2/7\n§fRegister a player start with /hgmap spawn. Add as many spawn points as needed; the first advances this guide.",
        "§6HG/BR MAP GUIDE 3/7\n§fRegister a loot chest with /hgmap chest. You can keep registering extra chests after the guide advances.",
        "§6HG/BR MAP GUIDE 4/7\n§fStand at one arena corner and run /hgmap pos1.",
        "§6HG/BR MAP GUIDE 5/7\n§fStand at the opposite arena corner and run /hgmap pos2.",
        "§6HG/BR MAP GUIDE 6/7\n§fOptional: set the winner location with /hgmap podium.",
        "§6HG/BR MAP GUIDE 7/7\n§fRun /hgmap info to check setup. /hgmap list shows saved arenas; /hgmap clear resets sections."
    };
    public static int guide(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource s){guidePage=0;guideActive=true;showGuide(s);return 1;}
    public static int nextGuide(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource s){
        if(!guideActive){guideActive=true;guidePage=0;}else guidePage++;
        showGuide(s);return 1;
    }
    private static void showGuide(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource s){
        if(guidePage>=GUIDE.length){guideActive=false;s.sendFeedback(Component.literal("§aHG/BR MAP GUIDE COMPLETE."));return;}
        Component next=Component.literal(" §a§l[NEXT]").withStyle(Style.EMPTY.withClickEvent(new ClickEvent.RunCommand("/hgmap next")));
        s.sendFeedback(Component.literal(GUIDE[guidePage]).append(next));
    }
    private static void advanceGuide(int completedPage,net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource s){
        if(guideActive&&guidePage==completedPage){guidePage++;showGuide(s);}
    }
    private static String fmt(BlockPos p){return p.getX()+", "+p.getY()+", "+p.getZ();}
    public static String activeName(){load();return active;}
    public static Arena activeArena(){return current().freeze();}
    public static int chestIndex(BlockPos pos){List<BlockPos> points=current().chests;for(int i=0;i<points.size();i++)if(points.get(i).equals(pos))return i;return -1;}
    public static boolean hasArenaSetup(){MutableArena a=current();return !a.spawns.isEmpty()&&!a.chests.isEmpty()&&a.min!=null&&a.max!=null;}
}
