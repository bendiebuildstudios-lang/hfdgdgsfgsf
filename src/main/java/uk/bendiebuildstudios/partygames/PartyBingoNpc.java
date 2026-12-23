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
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** Client-side Bingo caller, including user-recorded walk and speech gestures. */
public final class PartyBingoNpc {
    private record WalkFrame(double x, double y, double z, float yaw) {}
    private record TalkFrame(float pitch, float yaw) {}
    private static boolean loaded, configured, recordingWalk, recordingTalk, playingWalk;
    private static String loadedForMap = null;
    private static double x, y, z;
    private static float yaw;
    private static String name = "Bingo Caller", skinUrl = "", gameMode = "british", imageTheme = "food";
    private static int number = 1, previewTicks, walkIndex, talkIndex, talkTicks, captureDivider, playbackDivider;
    private static final List<WalkFrame> walkFrames = new ArrayList<>();
    private static final List<TalkFrame> talkFrames = new ArrayList<>();

    private PartyBingoNpc() {}
    private static String hallKey() {
        String hall=BingoHallManager.activeHallName();
        return hall==null||hall.isBlank()?"":hall.trim().replaceAll("[^A-Za-z0-9_-]","_");
    }
    private static Path file() {
        String hall=hallKey();
        String filename=hall.isBlank()?"bingo-npc.json":"bingo-npc-"+hall+".json";
        return Minecraft.getInstance().gameDirectory.toPath().resolve("config/partygames/"+filename);
    }

    private static synchronized void load() {
        String hall=hallKey();
        if (loaded && hall.equals(loadedForMap)) return;
        loaded = true;
        loadedForMap = hall;
        configured=false; x=0; y=0; z=0; yaw=0; name="Bingo Caller"; skinUrl="";
        gameMode="british"; imageTheme="food"; number=1; walkFrames.clear(); talkFrames.clear();
        recordingWalk=false; recordingTalk=false; playingWalk=false; walkIndex=0; talkIndex=0;
        try {
            JsonObject data = JsonParser.parseString(Files.readString(file(), StandardCharsets.UTF_8)).getAsJsonObject();
            configured = data.has("configured") && data.get("configured").getAsBoolean();
            x = data.has("x") ? data.get("x").getAsDouble() : 0;
            y = data.has("y") ? data.get("y").getAsDouble() : 0;
            z = data.has("z") ? data.get("z").getAsDouble() : 0;
            yaw = data.has("yaw") ? data.get("yaw").getAsFloat() : 0;
            name = data.has("name") ? data.get("name").getAsString() : "Bingo Caller";
            skinUrl = data.has("skinUrl") ? data.get("skinUrl").getAsString() : "";
            gameMode = data.has("gameMode") ? data.get("gameMode").getAsString() : "british";
            imageTheme = data.has("imageTheme") ? data.get("imageTheme").getAsString() : "food";
            number = data.has("number") ? Math.max(1, Math.min(90, data.get("number").getAsInt())) : 1;
            walkFrames.clear();
            if (data.has("walkFrames") && data.get("walkFrames").isJsonArray())
                for (var value : data.getAsJsonArray("walkFrames")) {
                    JsonArray a = value.getAsJsonArray();
                    if (a.size() >= 4) walkFrames.add(new WalkFrame(a.get(0).getAsDouble(), a.get(1).getAsDouble(), a.get(2).getAsDouble(), a.get(3).getAsFloat()));
                }
            talkFrames.clear();
            if (data.has("talkFrames") && data.get("talkFrames").isJsonArray())
                for (var value : data.getAsJsonArray("talkFrames")) {
                    JsonArray a = value.getAsJsonArray();
                    if (a.size() >= 2) talkFrames.add(new TalkFrame(a.get(0).getAsFloat(), a.get(1).getAsFloat()));
                }
        } catch (Exception ignored) { configured = false; }
    }

    private static synchronized void save() throws IOException {
        Path path = file(); Files.createDirectories(path.getParent());
        JsonObject data = new JsonObject();
        data.addProperty("configured", configured); data.addProperty("x", x); data.addProperty("y", y); data.addProperty("z", z);
        data.addProperty("yaw", yaw); data.addProperty("name", name); data.addProperty("skinUrl", skinUrl); data.addProperty("number", number);
        data.addProperty("gameMode", gameMode); data.addProperty("imageTheme", imageTheme);
        JsonArray walk = new JsonArray();
        for (WalkFrame f : walkFrames) { JsonArray a = new JsonArray(); a.add(f.x()); a.add(f.y()); a.add(f.z()); a.add(f.yaw()); walk.add(a); }
        data.add("walkFrames", walk);
        JsonArray talk = new JsonArray();
        for (TalkFrame f : talkFrames) { JsonArray a = new JsonArray(); a.add(f.pitch()); a.add(f.yaw()); talk.add(a); }
        data.add("talkFrames", talk);
        Files.writeString(path, data.toString(), StandardCharsets.UTF_8);
    }

    public static synchronized int setup(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        Minecraft c = Minecraft.getInstance(); if (c.player == null) return 0; load();
        x=c.player.getX(); y=c.player.getY(); z=c.player.getZ(); yaw=c.player.getYRot(); configured=true; previewTicks=0;
        return saveFeedback(source, "Bingo caller position saved. Record a walk with /amap recordwalk.");
    }
    public static synchronized int setName(String value, net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        load(); if(value==null||value.isBlank()||value.length()>32){source.sendFeedback(Component.literal("§cNPC name must be 1–32 characters."));return 0;}
        name=value.trim(); return saveFeedback(source,"Bingo caller named "+name+".");
    }
    public static synchronized int setNameAndMode(String value, String mode, String theme, net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        load();
        if (value == null || value.isBlank() || value.length() > 32) { source.sendFeedback(Component.literal("§cNPC name must be 1–32 characters.")); return 0; }
        String selected = mode == null ? "" : mode.toLowerCase(java.util.Locale.ROOT);
        if (!List.of("british","american","arcade","image").contains(selected)) { source.sendFeedback(Component.literal("§cChoose british, american, arcade or image.")); return 0; }
        name = value.trim(); gameMode = selected;
        if (theme != null && !theme.isBlank()) imageTheme = theme.trim().toLowerCase(java.util.Locale.ROOT);
        return saveFeedback(source, "Caller " + name + " configured for " + gameMode + (gameMode.equals("image") ? " / " + imageTheme : "") + ".");
    }
    public static synchronized int setSkinProfile(String url, String mode, String theme, net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        load();
        String selected = mode == null ? "" : mode.toLowerCase(java.util.Locale.ROOT);
        if (!List.of("british","american","arcade","image").contains(selected)) { source.sendFeedback(Component.literal("§cChoose british, american, arcade or image.")); return 0; }
        if (theme != null && !theme.isBlank()) imageTheme = theme.trim().toLowerCase(java.util.Locale.ROOT);
        gameMode = selected;
        return setSkinUrl(url, source);
    }
    public static synchronized String gameMode() { load(); return gameMode; }
    public static synchronized String imageTheme() { load(); return imageTheme; }
    public static synchronized int setNameConfig(String args, net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        String[] parts = args == null ? new String[0] : args.trim().split("\\s+");
        if (parts.length == 0) return setName("", source);
        if (parts.length == 1) return setName(parts[0], source);
        return setNameAndMode(parts[0], parts[1], parts.length > 2 ? parts[2] : "", source);
    }
    public static synchronized int setSkinConfig(String args, net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        String[] parts = args == null ? new String[0] : args.trim().split("\\s+");
        if (parts.length == 0) return setSkinUrl("", source);
        if (parts.length == 1) return setSkinUrl(parts[0], source);
        return setSkinProfile(parts[0], parts[1], parts.length > 2 ? parts[2] : "", source);
    }
    public static synchronized int setSkinUrl(String value, net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        load(); String url=value==null?"":value.trim();
        if(!(url.startsWith("https://")||url.startsWith("http://"))||url.length()>2048){source.sendFeedback(Component.literal("§cUse a direct HTTP(S) skin-image URL."));return 0;}
        skinUrl=url; return saveFeedback(source,"Skin image URL saved for "+name+".");
    }
    public static synchronized int setNumber(int value, net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        load(); number=value; startTalk(); return saveFeedback(source,"Bingo hologram number set to "+number+".");
    }
    public static synchronized void onNumberCalled(int value) {
        load(); number=Math.max(1,Math.min(90,value)); startTalk();
    }
    public static synchronized int preview(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        load(); if(!configured){source.sendFeedback(Component.literal("§cUse /amap setupnpc first."));return 0;}
        previewTicks=20*60; source.sendFeedback(Component.literal("§aCaller preview enabled for 60 seconds.")); return 1;
    }
    public static synchronized int recordWalk(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        Minecraft c=Minecraft.getInstance(); if(c.player==null)return 0; load();
        configured=true; recordingWalk=true; playingWalk=false; walkFrames.clear(); captureDivider=0;
        walkFrames.add(new WalkFrame(c.player.getX(),c.player.getY(),c.player.getZ(),c.player.getYRot()));
        source.sendFeedback(Component.literal("§eRecording caller walk. Walk the route, then use /amap stopwalk."));
        return 1;
    }
    public static synchronized int stopWalk(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        load(); recordingWalk=false;
        if(walkFrames.size()<2){source.sendFeedback(Component.literal("§cWalk recording too short. Record at least a few steps."));return 0;}
        x=walkFrames.get(0).x(); y=walkFrames.get(0).y(); z=walkFrames.get(0).z(); yaw=walkFrames.get(0).yaw();
        int result=saveFeedback(source,"Saved "+walkFrames.size()+" walk frames. Use /amap playwalk to preview the route.");
        return result;
    }
    public static synchronized int playWalk(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        load(); if(walkFrames.size()<2){source.sendFeedback(Component.literal("§cRecord a route first with /amap recordwalk."));return 0;}
        walkIndex=0; playbackDivider=0; playingWalk=true; previewTicks=Math.max(20*60,walkFrames.size()*2+40);
        source.sendFeedback(Component.literal("§aPlaying the recorded caller walk."));
        return 1;
    }
    public static synchronized int recordTalk(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        Minecraft c=Minecraft.getInstance(); if(c.player==null)return 0; load();
        recordingTalk=true; talkFrames.clear(); captureDivider=0;
        talkFrames.add(new TalkFrame(c.player.getXRot(),c.player.getYRot()));
        source.sendFeedback(Component.literal("§eRecording caller speech gesture. Look down/up to make a nod, then /amap stoptalk."));
        return 1;
    }
    public static synchronized int stopTalk(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        load(); recordingTalk=false;
        if(talkFrames.size()<2){source.sendFeedback(Component.literal("§cGesture recording too short."));return 0;}
        return saveFeedback(source,"Saved "+talkFrames.size()+" speech frames. Use /amap playtalk to preview it.");
    }
    public static synchronized int playTalkCommand(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        load(); if(talkFrames.size()<2){source.sendFeedback(Component.literal("§cRecord a gesture first with /amap recordtalk."));return 0;}
        startTalk(); source.sendFeedback(Component.literal("§aPlaying the recorded caller speech gesture.")); return 1;
    }
    private static void startTalk() { if(!talkFrames.isEmpty()){talkIndex=0;talkTicks=talkFrames.size()+1;} }
    private static int saveFeedback(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source,String message) {
        try { save(); source.sendFeedback(Component.literal("§a"+message)); return 1; }
        catch(IOException e){source.sendFeedback(Component.literal("§cCould not save Bingo caller: "+e.getMessage()));return 0;}
    }

    public static synchronized void tick() {
        load(); Minecraft c=Minecraft.getInstance();
        if (recordingWalk && c.player!=null && ++captureDivider%2==0) {
            walkFrames.add(new WalkFrame(c.player.getX(),c.player.getY(),c.player.getZ(),c.player.getYRot()));
        }
        if (recordingTalk && c.player!=null && ++captureDivider%2==0) {
            talkFrames.add(new TalkFrame(c.player.getXRot(),c.player.getYRot()));
        }
        if (playingWalk && !walkFrames.isEmpty()) {
            WalkFrame f=walkFrames.get(Math.min(walkIndex,walkFrames.size()-1));
            x=f.x();y=f.y();z=f.z();yaw=f.yaw();
            playbackDivider++;
            if (playbackDivider % 4 == 0) { walkIndex++; if(walkIndex>=walkFrames.size())playingWalk=false; }
        }
        if (talkTicks>0 && !talkFrames.isEmpty()) {
            talkTicks--;
            if (talkTicks == 0) talkIndex=0;
            else talkIndex=Math.min(talkFrames.size()-1, talkFrames.size()-talkTicks);
        }
        if (previewTicks>0) previewTicks--;
    }
    public static synchronized boolean visible(){load();return configured&&(previewTicks>0||playingWalk||PartyGamesGameState.active);}
    public static synchronized double x(){load();return x;}
    public static synchronized double y(){load();return y;}
    public static synchronized double z(){load();return z;}
    public static synchronized float yaw(){load();return yaw;}
    public static synchronized String name(){load();return name;}
    public static synchronized String skinUrl(){load();return skinUrl;}
    public static synchronized int number(){load();return number;}
    public static synchronized boolean isSpeaking(){ return talkTicks > 0 || PartyGamesAudio.isAnnouncementPlaying(); }
    public static synchronized float headPitch(){
        if(talkTicks<=0||talkFrames.isEmpty())return 0;
        return Math.max(-38.0f,Math.min(38.0f,talkFrames.get(Math.min(talkIndex,talkFrames.size()-1)).pitch()));
    }
    public static synchronized float armSwing(){return talkTicks>0?0.0f:(float)Math.sin((System.currentTimeMillis()%1600L)/1600.0*Math.PI*2.0)*32.0f;}
}
