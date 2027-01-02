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
    private static boolean hgRoute;
    private static long botPreviewUntil;
    private static Object botPreviewLevel;
    private static Arena matchArena;
    private static long countdownPreviewUntil;
    private static Object countdownPreviewLevel;
    private HungerGamesMapManager() {}

    public record Arena(String name, List<BlockPos> spawns, List<BlockPos> chests, List<BlockPos> rareChests,
                        BlockPos podium, BlockPos min, BlockPos max, BlockPos warpPoint, BlockPos startPoint,
                        String warpCommand, String chestItemId, String rareChestItemId, String chestModel, String rareChestModel, int rareChance, Map<BlockPos,Float> chestYaw, BlockPos countdown) {}
    private static final class MutableArena {
        String name; List<BlockPos> spawns=new ArrayList<>(), chests=new ArrayList<>(), rareChests=new ArrayList<>();
        BlockPos podium, min, max, warpPoint, startPoint, countdown;
        String warpCommand="", chestItemId="minecraft:chest", rareChestItemId="minecraft:ender_chest", chestModel="", rareChestModel="";
        int rareChance=20;
        Map<BlockPos,Float> chestYaw=new HashMap<>();
        Map<Integer,BlockPos> botSpawns=new LinkedHashMap<>();
        MutableArena(String name){this.name=name;}
        Arena freeze(){return new Arena(name,spawns.stream().distinct().toList(),List.copyOf(chests),List.copyOf(rareChests),podium,min,max,warpPoint,startPoint,warpCommand,chestItemId,rareChestItemId,chestModel,rareChestModel,rareChance,Map.copyOf(chestYaw),countdown);}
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
                readPositions(j.getAsJsonArray("spawns"),a.spawns);readPositions(j.getAsJsonArray("chests"),a.chests);readPositions(j.getAsJsonArray("rareChests"),a.rareChests);readChestYaw(j,a);if(j.has("botSpawns")&&j.get("botSpawns").isJsonObject())for(var bot:j.getAsJsonObject("botSpawns").entrySet())try{int slot=Integer.parseInt(bot.getKey());BlockPos p=readPos(bot.getValue());if(slot>=1&&slot<=16&&p!=null)a.botSpawns.put(slot,p);}catch(RuntimeException ignored){}
                a.podium=readPos(j.get("podium"));a.countdown=readPos(j.get("countdown"));a.min=readPos(j.get("min"));a.max=readPos(j.get("max"));
                a.warpPoint=readPos(j.get("warpPoint"));a.startPoint=readPos(j.get("startPoint"));
                a.warpCommand=j.has("warpCommand")?j.get("warpCommand").getAsString():"";
                a.chestItemId=j.has("chestItemId")?j.get("chestItemId").getAsString():"minecraft:chest";
                a.rareChestItemId=j.has("rareChestItemId")?j.get("rareChestItemId").getAsString():"minecraft:ender_chest";a.chestModel=j.has("chestModel")?j.get("chestModel").getAsString():"";
                a.rareChestModel=j.has("rareChestModel")?j.get("rareChestModel").getAsString():"";
                a.rareChance=j.has("rareChance")?Math.max(0,Math.min(100,j.get("rareChance").getAsInt())):20;
                DATA.put(entry.getKey(),a);
            }
        } catch(Exception ignored){DATA.clear();}
        if(DATA.isEmpty())DATA.put("default",new MutableArena("default"));
        if(!DATA.containsKey(active))active=DATA.keySet().iterator().next();
    }
    private static boolean save(){
        JsonObject root=new JsonObject(), maps=new JsonObject();root.addProperty("active",active);
        for(MutableArena a:DATA.values()){
            JsonObject j=new JsonObject();j.add("spawns",positions(a.spawns));j.add("chests",positions(a.chests));j.add("rareChests",positions(a.rareChests));
            if(a.podium!=null)j.add("podium",position(a.podium));if(a.countdown!=null)j.add("countdown",position(a.countdown));if(a.min!=null)j.add("min",position(a.min));if(a.max!=null)j.add("max",position(a.max));
            if(a.warpPoint!=null)j.add("warpPoint",position(a.warpPoint));if(a.startPoint!=null)j.add("startPoint",position(a.startPoint));
            j.addProperty("warpCommand",a.warpCommand);j.addProperty("chestItemId",a.chestItemId);j.addProperty("rareChestItemId",a.rareChestItemId);
            j.addProperty("chestModel",a.chestModel);j.addProperty("rareChestModel",a.rareChestModel);j.addProperty("rareChance",a.rareChance);
            writeChestYaw(j,a);var bots=new JsonObject();a.botSpawns.forEach((slot,pos)->bots.add(Integer.toString(slot),position(pos)));j.add("botSpawns",bots);maps.add(a.name,j);
        }
        root.add("maps",maps);
        try{Files.createDirectories(FILE.getParent());Files.writeString(FILE,new GsonBuilder().setPrettyPrinting().create().toJson(root));return true;}
        catch(IOException ignored){return false;}
    }
    private static void writeChestYaw(JsonObject json,MutableArena arena){
        JsonArray values=new JsonArray();
        for(var entry:arena.chestYaw.entrySet()){
            JsonObject row=new JsonObject();row.add("pos",position(entry.getKey()));row.addProperty("yaw",entry.getValue());values.add(row);
        }
        json.add("chestYaw",values);
    }
    private static void readChestYaw(JsonObject json,MutableArena arena){
        if(!json.has("chestYaw")||!json.get("chestYaw").isJsonArray())return;
        for(JsonElement element:json.getAsJsonArray("chestYaw"))try{
            JsonObject row=element.getAsJsonObject();BlockPos pos=readPos(row.get("pos"));float yaw=row.get("yaw").getAsFloat();
            if(pos!=null&&Float.isFinite(yaw))arena.chestYaw.put(pos,yaw);
        }catch(RuntimeException ignored){}
    }
    private static void recordChestYaw(BlockPos pos){
        var player=Minecraft.getInstance().player;
        if(player!=null)current().chestYaw.put(pos,net.minecraft.util.Mth.wrapDegrees(player.getYRot()));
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
        DATA.put(n,new MutableArena(n));active=n;clearMatch();save();int r=ok(s,"Created and selected HG arena '"+n+"'.");advanceGuide(0,s);return r;
    }
    /** Creates the HG/BR backing data for an existing shared PartyMapEditor map conversion. */
    public static int createForConversion(String name, net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource s) {
        load();
        String n=name.toLowerCase(Locale.ROOT);
        if(!n.matches("[a-z0-9_-]{1,32}"))return fail(s,"Use a map name with letters, numbers, _ or -.");
        if(DATA.containsKey(n)){active=n;clearMatch();save();return ok(s,"Selected existing HG/BR arena '"+n+"'.");}
        boolean sameSharedMap=PartyMapEditor.savedMapNames().stream().anyMatch(saved->saved.equalsIgnoreCase(n));
        if(!sameSharedMap&&PartyMapNameRegistry.takenAnywhere(n))return fail(s,PartyMapNameRegistry.conflictMessage(n));
        DATA.put(n,new MutableArena(n));active=n;clearMatch();save();int r=ok(s,"Created HG/BR setup data for converted shared map '"+n+"'.");advanceGuide(0,s);return r;
    }
    public static int use(String name, net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource s){
        load();String n=name.toLowerCase(Locale.ROOT);if(!DATA.containsKey(n))return fail(s,"Unknown arena. Use /hgmap list.");active=n;clearMatch();save();int r=ok(s,"Selected shared HG/BR arena '"+n+"'.");advanceGuide(0,s);return r;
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
        clearMatch();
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
        json.add("chests", positions(arena.chests));json.add("rareChests",positions(arena.rareChests));
        if (arena.podium != null) json.add("podium", position(arena.podium));
        if(arena.countdown!=null)json.add("countdown",position(arena.countdown));
        if (arena.min != null) json.add("min", position(arena.min));
        if (arena.max != null) json.add("max", position(arena.max));
        if(arena.warpPoint!=null)json.add("warpPoint",position(arena.warpPoint));if(arena.startPoint!=null)json.add("startPoint",position(arena.startPoint));
        json.addProperty("warpCommand",configuredWarpFor(selected));json.addProperty("chestItemId",arena.chestItemId);json.addProperty("rareChestItemId",arena.rareChestItemId);
        json.addProperty("chestModel",arena.chestModel);json.addProperty("rareChestModel",arena.rareChestModel);json.addProperty("rareChance",arena.rareChance);
        writeChestYaw(json,arena);return json.toString();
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
            readPositions(source.getAsJsonArray("chests"), arena.chests);readPositions(source.getAsJsonArray("rareChests"),arena.rareChests);readChestYaw(source,arena);
            arena.podium = readPos(source.get("podium"));arena.countdown=readPos(source.get("countdown"));
            arena.min = readPos(source.get("min"));
            arena.max = readPos(source.get("max"));arena.warpPoint=readPos(source.get("warpPoint"));arena.startPoint=readPos(source.get("startPoint"));
            arena.warpCommand=source.has("warpCommand")?source.get("warpCommand").getAsString():"";
            arena.chestItemId=source.has("chestItemId")?source.get("chestItemId").getAsString():"minecraft:chest";
            arena.rareChestItemId=source.has("rareChestItemId")?source.get("rareChestItemId").getAsString():"minecraft:ender_chest";
            arena.chestModel=source.has("chestModel")?source.get("chestModel").getAsString():"";
            arena.rareChestModel=source.has("rareChestModel")?source.get("rareChestModel").getAsString():"";
            arena.rareChance=source.has("rareChance")?Math.max(0,Math.min(100,source.get("rareChance").getAsInt())):20;
            if(DATA.containsKey(selected))arena.botSpawns.putAll(DATA.get(selected).botSpawns);
            DATA.put(selected, arena);
            active = selected;
            save();
            return true;
        } catch (RuntimeException ignored) {
            return false;
        }
    }
    static boolean previewPracticeBots(){return !PartyMinigameState.active()&&Minecraft.getInstance().level!=null&&Minecraft.getInstance().level==botPreviewLevel&&System.currentTimeMillis()<botPreviewUntil;}
    static BlockPos botSpawn(int slot){return current().botSpawns.get(slot);}
    static int placeBot(int slot,net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource s){
        if(PartyMinigameState.active()&&(!PartyMinigameState.soloTest()||!PartyMinigameState.waitingForHungerPlayers()))return fail(s,"Use /leavegame before placing practice bot spawns.");
        var c=Minecraft.getInstance();if(!(c.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit)||hit.getType()!=net.minecraft.world.phys.HitResult.Type.BLOCK||hit.getDirection()!=net.minecraft.core.Direction.UP)return fail(s,"Aim at the top of the floor block where the bot should stand.");
        var p=hit.getBlockPos().relative(hit.getDirection());BlockPos previous=current().botSpawns.put(slot,p);if(!save()){if(previous==null)current().botSpawns.remove(slot);else current().botSpawns.put(slot,previous);return fail(s,"Could not save this bot spawn.");}botPreviewLevel=c.level;botPreviewUntil=System.currentTimeMillis()+60000;PartyMinigameState.refreshHungerPracticeBots();return ok(s,"Saved HG/BR practice bot spawn slot "+slot+" at "+fmt(p));
    }
    public static boolean contains(String name){load();return DATA.containsKey(name == null ? "" : name.toLowerCase(Locale.ROOT));}
    public static int spawn(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource s){BlockPos p=here();if(p==null)return fail(s,"Join a world first.");if(current().spawns.contains(p)){
            PartyMinigameState.refreshWaitingPads();
            return ok(s,"Starting pad already saved at "+fmt(p)+". Choose another block for the next player.");
        }
        current().spawns.add(p);save();PartyMinigameState.refreshWaitingPads();int r=ok(s,"Added player spawn #"+current().spawns.size()+" at "+fmt(p));advanceGuide(1,s);PartyMapEditor.completeExternalGuideStep(2,s);return r;}
    public static int chest(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource s){BlockPos p=here();if(p==null)return fail(s,"Join a world first.");current().chests.add(p);recordChestYaw(p);save();int r=ok(s,"Registered chest #"+current().chests.size()+" at "+fmt(p));advanceGuide(2,s);PartyMapEditor.completeExternalGuideStep(3,s);return r;}
    static boolean countdownPreview(){return !PartyMinigameState.active()&&Minecraft.getInstance().level!=null&&Minecraft.getInstance().level==countdownPreviewLevel&&System.currentTimeMillis()<countdownPreviewUntil;}
    public static int setCountdown(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource s){
        if(PartyMinigameState.active()&&(!PartyMinigameState.manageHungerLobby()||!PartyMinigameState.waitingForHungerPlayers()))return fail(s,"Use /leavegame before changing the countdown display.");
        var c=Minecraft.getInstance();BlockPos p=here();if(p==null)return fail(s,"Join a world first.");
        if(c.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit&&hit.getType()==net.minecraft.world.phys.HitResult.Type.BLOCK)p=hit.getBlockPos().relative(hit.getDirection());
        BlockPos previous=current().countdown;current().countdown=p;if(!save()){current().countdown=previous;return fail(s,"Could not save countdown position.");}
        countdownPreviewLevel=c.level;countdownPreviewUntil=System.currentTimeMillis()+15000;PartyMinigameState.refreshWaitingPads();return ok(s,"Countdown hologram saved at "+fmt(p)+". Preview: 10.");
    }
    public static int podium(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource s){BlockPos p=here();if(p==null)return fail(s,"Join a world first.");current().podium=p;save();int r=ok(s,"Winner display location saved at "+fmt(p));advanceGuide(5,s);PartyMapEditor.completeExternalGuideStep(6,s);return r;}
    public static int rareChest(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource s){BlockPos p=here();if(p==null)return fail(s,"Join a world first.");current().rareChests.add(p);recordChestYaw(p);save();return ok(s,"Registered rare chest #"+current().rareChests.size()+" at "+fmt(p));}
    public static int setChestItem(boolean rare,net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource s){
        if(!PartyGamesClient.authorizedDeveloper())return fail(s,"Developer access required.");
        Minecraft c=Minecraft.getInstance();if(c.player==null||c.player.getMainHandItem().isEmpty())return fail(s,"Hold the item you want displayed for this chest, then run this command.");
        String id=net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(c.player.getMainHandItem().getItem()).toString();
        String model=HeldModel.encode(c.player.getMainHandItem());
        if(model.isBlank())return fail(s,"Could not save held item components.");
        if(rare){current().rareChestItemId=id;current().rareChestModel=model;}
        else {current().chestItemId=id;current().chestModel=model;}save();
        return ok(s,(rare?"Rare":"Regular")+" chest appearance set to "+id+".");
    }
    public static net.minecraft.world.item.ItemStack chestStack(boolean rare){
        Arena a=activeArena();return HeldModel.decode(rare?a.rareChestModel():a.chestModel(),rare?a.rareChestItemId():a.chestItemId());
    }
    public static int setRareChance(int chance,net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
        if(!PartyGamesClient.authorizedDeveloper())return fail(source,"Developer access required.");
        current().rareChance=Math.max(0,Math.min(100,chance));save();return ok(source,"Rare chest chance: "+current().rareChance+"%");
    }
    public static int setWarpCommand(String command,net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource s){return setWarpFor(activeName(),command,s);}
    static int setWarpFor(String name,String command,net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource s){
        load();MutableArena arena=DATA.get(name.toLowerCase(Locale.ROOT));if(arena==null)return fail(s,"Unknown HG arena "+name+".");
        String safe=ArenaTravelPolicy.configured(command);if(safe.isBlank())return fail(s,"Use /hgmap warp <name>, /hgmap warp visit <name>, or /hgmap warp spawn.");
        String before=arena.warpCommand;arena.warpCommand=safe;if(!save()){arena.warpCommand=before;return fail(s,"Could not save the warp.");}
        return ok(s,"Arena arrival and return warp saved for "+name+": /"+safe);
    }
    static int warpStatus(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource s){
        String command=configuredWarpFor(activeName());return command.isBlank()?fail(s,"No warp saved for "+activeName()+". Use /hgmap warp <name>."):ok(s,"Saved warp for "+activeName()+": /"+command);
    }
    static int testWarp(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource s){
        String command=configuredWarpFor(activeName());if(command.isBlank())return warpStatus(s);
        var mc=Minecraft.getInstance();if(mc.player==null||mc.getConnection()==null||mc.getCurrentServer()==null)return fail(s,"Join the Minecraft server to test a saved warp.");
        mc.player.connection.sendCommand(command);return ok(s,"Requested /"+command+"; the server handles the actual warp.");
    }
    public static int setWarpPoint(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource s){
        BlockPos p=here();if(p==null)return fail(s,"Join a world first.");current().warpPoint=p;save();return ok(s,"Warp landing position saved.");
    }
    public static int setStartPoint(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource s){
        BlockPos p=here();if(p==null)return fail(s,"Join a world first.");current().startPoint=p;save();return ok(s,"Hunger Games starting point saved. Use /hgmap track to show the route from the warp.");
    }
    public static int toggleRoute(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource s){
        MutableArena a=current();if(a.warpPoint==null||a.startPoint==null)return fail(s,"Save both ends first: /hgmap warpPoint at the warp landing, then /hgmap startpoint at the arena.");
        hgRoute=!hgRoute;return ok(s,hgRoute?"Hunger Games route enabled.":"Hunger Games route hidden.");
    }
    public static int pos1(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource s){BlockPos p=here();if(p==null)return fail(s,"Join a world first.");current().min=p;save();int r=ok(s,"Arena corner 1 saved at "+fmt(p));advanceGuide(3,s);PartyMapEditor.completeExternalGuideStep(4,s);return r;}
    public static int pos2(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource s){BlockPos p=here();if(p==null)return fail(s,"Join a world first.");current().max=p;save();int r=ok(s,"Arena corner 2 saved at "+fmt(p));advanceGuide(4,s);PartyMapEditor.completeExternalGuideStep(5,s);return r;}
    public static int clear(String what,net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource s){
        MutableArena a=current();switch(what.toLowerCase(Locale.ROOT)){
            case "spawns"->a.spawns.clear();case "chests"->{a.chests.clear();a.rareChests.clear();a.chestYaw.clear();}case "podium"->a.podium=null;case "bounds"->{a.min=null;a.max=null;}case "countdown"->a.countdown=null;case "bots"->a.botSpawns.clear();case "all"->{a.botSpawns.clear();a.spawns.clear();a.chests.clear();a.rareChests.clear();a.chestYaw.clear();a.podium=null;a.countdown=null;a.min=null;a.max=null;a.warpPoint=null;a.startPoint=null;a.warpCommand="";}default->{return fail(s,"Choose spawns, chests, podium, countdown, bots, bounds or all.");}}
        save();return ok(s,"Cleared "+what+" from arena '"+active+"'.");
    }
    public static int check(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource s) {
        MutableArena a = current();
        s.sendFeedback(Component.literal("§6BATTLE ROYALE / HUNGER GAMES SETUP CHECK"));
        checkLine(s, !a.spawns.isEmpty(), "Player spawn points", a.spawns.size() + " saved");
        checkLine(s, !a.chests.isEmpty()||!a.rareChests.isEmpty(), "Loot chests", a.chests.size()+" regular, "+a.rareChests.size()+" rare");
        checkLine(s, a.podium != null, "Winner podium", a.podium == null ? "not set" : fmt(a.podium));
        checkLine(s,a.countdown!=null,"Countdown hologram",a.countdown==null?"optional: /hgmap countdown":fmt(a.countdown));
        checkLine(s, a.min != null && a.max != null, "Arena boundaries",
            a.min == null || a.max == null ? "not set" : fmt(a.min) + " to " + fmt(a.max));
        checkLine(s,!a.rareChests.isEmpty(),"Rare chest locations",a.rareChests.size()+" saved");
        checkLine(s,!a.chestModel.isBlank(),"Custom normal chest model",a.chestModel.isBlank()?"default chest":"captured");
        checkLine(s,!a.rareChestModel.isBlank(),"Custom rare chest model",a.rareChestModel.isBlank()?"default rare chest":"captured");
        checkLine(s,!a.warpCommand.isBlank(),"Return warp",a.warpCommand.isBlank()?"not set":a.warpCommand);
        checkLine(s,a.warpPoint!=null&&a.startPoint!=null,"Warp-to-arena route","set both warp landing and arena entrance");
        var models=HungerArsenal.models();
        for(var type:HungerArsenal.Type.values()){
            long count=models.stream().filter(model->model.type()==type).count();
            checkLine(s,count>0,"Arsenal "+(type==HungerArsenal.Type.THROW?"FRISBEE":type.name().replace('_',' ')),count+" custom model(s) — optional for basic play");
        }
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
    private static final String[] GUIDE = PartySetupGuides.HUNGER_GAMES.toArray(new String[0]);
    public static int guide(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource s){guidePage=0;guideActive=true;showGuide(s);return 1;}
    public static int nextGuide(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource s){
        if(!guideActive){guideActive=true;guidePage=0;}else guidePage++;
        showGuide(s);return 1;
    }
    private static void showGuide(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource s){
        if(guidePage>=GUIDE.length){guideActive=false;s.sendFeedback(Component.literal("§aHG/BR MAP GUIDE COMPLETE."));return;}
        Component next=Component.literal(" §a§l[NEXT]").withStyle(Style.EMPTY.withClickEvent(new ClickEvent.RunCommand("/amap hungergames next")));
        s.sendFeedback(Component.literal("§6HG/BR MAP GUIDE "+(guidePage+1)+"/"+GUIDE.length+"\n§f"+GUIDE[guidePage]).append(next));
    }
    private static void advanceGuide(int completedPage,net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource s){
        if(guideActive&&guidePage==completedPage){guidePage++;showGuide(s);}
    }
    private static String fmt(BlockPos p){return p.getX()+", "+p.getY()+", "+p.getZ();}
    public static String activeName(){load();return active;}
    public static Arena previewArena(){return current().freeze();}
    public static Arena activeArena(){return matchArena==null?current().freeze():matchArena;}
    public static void beginMatch(){matchArena=current().freeze();}
    public static void clearMatch(){matchArena=null;}
    public static void applyMatchArena(String name,String data){
        try{
            JsonObject j=JsonParser.parseString(data).getAsJsonObject();MutableArena a=new MutableArena(name);
            readPositions(j.getAsJsonArray("spawns"),a.spawns);readPositions(j.getAsJsonArray("chests"),a.chests);readPositions(j.getAsJsonArray("rareChests"),a.rareChests);readChestYaw(j,a);
            a.podium=readPos(j.get("podium"));a.countdown=readPos(j.get("countdown"));a.min=readPos(j.get("min"));a.max=readPos(j.get("max"));a.warpPoint=readPos(j.get("warpPoint"));a.startPoint=readPos(j.get("startPoint"));
            a.warpCommand=j.has("warpCommand")?j.get("warpCommand").getAsString():"";
            a.chestItemId=j.has("chestItemId")?j.get("chestItemId").getAsString():"minecraft:chest";a.rareChestItemId=j.has("rareChestItemId")?j.get("rareChestItemId").getAsString():"minecraft:ender_chest";
            a.chestModel=j.has("chestModel")?j.get("chestModel").getAsString():"";a.rareChestModel=j.has("rareChestModel")?j.get("rareChestModel").getAsString():"";
            a.rareChance=j.has("rareChance")?j.get("rareChance").getAsInt():20;matchArena=a.freeze();
        }catch(RuntimeException ignored){}
    }
    public static int chestIndex(BlockPos pos){Arena a=activeArena();for(int i=0;i<a.chests().size();i++)if(a.chests().get(i).equals(pos))return i;for(int i=0;i<a.rareChests().size();i++)if(a.rareChests().get(i).equals(pos))return a.chests().size()+i;return -1;}
    public static int rareChestIndex(BlockPos pos){List<BlockPos> points=current().rareChests;for(int i=0;i<points.size();i++)if(points.get(i).equals(pos))return i;return -1;}
    public static boolean isRareChest(int index){return index>=activeArena().chests().size()||PartyMinigameState.randomRareChest(index);}
    public static BlockPos chestAt(int index){Arena a=activeArena();return index<a.chests().size()?a.chests().get(index):a.rareChests().get(index-a.chests().size());}
    public static int totalChestCount(){Arena a=activeArena();return a.chests().size()+a.rareChests().size();}
    static String safeWarp(String command){return ArenaTravelPolicy.safe(command);}
    static String configuredWarpFor(String name){
        load();MutableArena a=DATA.get(name.toLowerCase(Locale.ROOT));if(a==null)return "";
        return ArenaTravelPolicy.choose(a.warpCommand,PartyMapEditor.savedHungerWarp(a.name));
    }
    static String configuredWarp(){
        Arena a=activeArena();return ArenaTravelPolicy.choose(a.warpCommand(),PartyMapEditor.savedHungerWarp(a.name()));
    }
    public static String warpCommand(){Arena a=activeArena();return ArenaTravelPolicy.hunger(configuredWarp(),a.name(),false);}
    public static boolean routeEnabled(){return hgRoute;}
    public static boolean markersVisible(){
        boolean activeGame=PartyMinigameState.active();
        if(activeGame)return PartyMinigameState.hungerChestsVisible()&&totalChestCount()>0;
        return (PartyMapEditor.beacons()||PartyMapEditor.recording())&&"hungergames".equals(PartyMapEditor.activeGameMode())&&totalChestCount()>0;
    }
    public static boolean hasArenaSetup(){MutableArena a=current();return !a.spawns.isEmpty()&&(!a.chests.isEmpty()||!a.rareChests.isEmpty())&&a.min!=null&&a.max!=null;}
}
