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
    private static boolean loaded, configured, recordingWalk, playingWalk;
    private static String loadedForMap = null;
    private static double x, y, z;
    private static float yaw;
    private static String name = "Bingo Caller", skinUrl = "", gameMode = "british", imageTheme = "food";
    private static int number = 1, previewTicks, walkIndex, talkTicks, captureDivider, playbackDivider;
    private static final List<WalkFrame> walkFrames = new ArrayList<>();
    private static long lastWalkTickNanos,headPitchNanos;
    private static double walkDistance;
    private static float smoothedHeadPitch;
    record RenderPose(double x,double y,double z,float yaw,float limbPhase,float limbSpeed){}
    private static final int WALK_FRAME_TICKS=4;
    
    private PartyBingoNpc() {}
    private static JsonObject profiles=new JsonObject(), hats=new JsonObject();
    private static final java.util.Map<String,JsonObject> OTHER_HALLS=new java.util.HashMap<>();
    private static String profileKey(String mode,String theme){return mode.equals("image")?"image_"+theme:mode;}
    private static String liveMode(){
        return switch(PartyGamesGameState.mode){
            case BRITISH_90->"british";case AMERICAN_75->"american";case IMAGE_5X5->"image";case ARCADE_4X4->"arcade";
        };
    }
    private static String liveTheme(){return PartyGamesGameState.imageTheme.id();}
    private static String presetProfile(String hall){
        String template=BingoHallManager.themeOf(hall);if(template.isBlank())return "";
        return List.of("british","american","arcade").contains(template)?template:profileKey("image",template);
    }
    private static String configuredProfile(){return profileKey(gameMode,imageTheme);}
    private static JsonObject profileData(String hall) {
        if(hall.equals(hallKey())){
            JsonObject data=new JsonObject();data.add("skins",profiles);data.add("hats",hats);
            data.addProperty("skinUrl",skinUrl);data.addProperty("gameMode",gameMode);data.addProperty("imageTheme",imageTheme);return data;
        }
        return OTHER_HALLS.computeIfAbsent(hall,id->{
            try{return JsonParser.parseString(Files.readString(file(id),StandardCharsets.UTF_8)).getAsJsonObject();}
            catch(Exception ignored){return new JsonObject();}
        });
    }
    private static JsonObject nested(JsonObject object,String name){
        return object.has(name)&&object.get(name).isJsonObject()?object.getAsJsonObject(name):new JsonObject();
    }
    private static String savedText(JsonObject object,String name,String fallback){
        var value=object.get(name);return value!=null&&value.isJsonPrimitive()&&value.getAsJsonPrimitive().isString()?value.getAsString():fallback;
    }
    private static String savedSkin(String hall,String key) {
        var data=profileData(hall);
        String selected=validSkinValue(nested(data,"skins").get(key));
        if(!selected.isBlank())return selected;
        // Legacy single-skin files belong to their preset or explicitly saved mode only.
        String legacyKey=data.has("gameMode")?profileKey(savedText(data,"gameMode","british"),savedText(data,"imageTheme","food")):presetProfile(hall);
        if(!key.equals(legacyKey))return "";
        return validSkinValue(data.get("skinUrl"));
    }
    private record CallerLook(String skin,String hatModel){}
    private static CallerLook gameLook(){
        load();
        String mode=liveMode(),theme=liveTheme(),key=profileKey(mode,theme);
        // The tutorial exists before start()/selectPreset(). Resolve the same preferred/exact hall without switching editor state.
        String hall=PartyGamesGameState.active?BingoHallManager.activeHallName():BingoHallManager.hallForPreset(PartyGamesGameState.mode,PartyGamesGameState.imageTheme);
        if(hall==null)hall="";
        var data=profileData(hall);String skin=savedSkin(hall,key),hat=savedText(nested(data,"hats"),key,"");
        return new CallerLook(skin,hat);
    }
    private static String wardrobeCallerSkin(String key,String existing){
        String override=CharacterWardrobe.skin("bingo_"+key);
        return override==null||override.isBlank()?existing:override;
    }
    static synchronized String screenSkin(){return wardrobeCallerSkin(profileKey(liveMode(),liveTheme()),gameLook().skin());}
    static synchronized String screenHat(){return gameLook().hatModel();}
    static synchronized String snowwomanHat(){load();return savedText(hats,"image_disney","");}
    static synchronized String callerHat(){
        load();return PartyGamesGameState.active?screenHat():savedText(hats,configuredProfile(),"");
    }
    private static boolean validSkinUrl(String url){
        if(url==null||url.isBlank()||url.length()>2048)return false;
        try{
            java.net.URI parsed=java.net.URI.create(url);
            return parsed.getHost()!=null&&("https".equalsIgnoreCase(parsed.getScheme())||"http".equalsIgnoreCase(parsed.getScheme()));
        }catch(RuntimeException ex){return false;}
    }
    private static String validSkinValue(com.google.gson.JsonElement raw){
        if(raw==null||!raw.isJsonPrimitive()||!raw.getAsJsonPrimitive().isString())return "";
        String url=raw.getAsString();return validSkinUrl(url)?url:"";
    }
    private static String hallKey() {
        String hall=BingoHallManager.activeHallName();
        return hall==null||hall.isBlank()?"":hall.trim().replaceAll("[^A-Za-z0-9_-]","_");
    }
    private static Path file(){return file(hallKey());}
    private static Path file(String hall) {
        String filename=hall.isBlank()?"bingo-npc.json":"bingo-npc-"+hall+".json";
        return Minecraft.getInstance().gameDirectory.toPath().resolve("config/partygames/"+filename);
    }

    private static synchronized void load() {
        String hall=hallKey();
        if (loaded && hall.equals(loadedForMap)) return;
        loaded = true;
        loadedForMap = hall;
        profiles=new JsonObject();hats=new JsonObject();OTHER_HALLS.clear();
        configured=false; x=0; y=0; z=0; yaw=0; name="Bingo Caller"; skinUrl="";
        gameMode="british"; imageTheme="food"; number=1; walkFrames.clear();
        String template=BingoHallManager.themeOf(hall);if(!template.isBlank()){gameMode=List.of("british","american","arcade").contains(template)?template:"image";if(gameMode.equals("image"))imageTheme=template;}
        recordingWalk=false; playingWalk=false; walkIndex=0; playbackDivider=0;walkDistance=0;lastWalkTickNanos=0;headPitchNanos=0;smoothedHeadPitch=0; talkTicks=0; previewTicks=0;
        try {
            JsonObject data = JsonParser.parseString(Files.readString(file(), StandardCharsets.UTF_8)).getAsJsonObject();
            configured = data.has("configured") && data.get("configured").getAsBoolean();
            x = data.has("x") ? data.get("x").getAsDouble() : 0;
            y = data.has("y") ? data.get("y").getAsDouble() : 0;
            z = data.has("z") ? data.get("z").getAsDouble() : 0;
            yaw = data.has("yaw") ? data.get("yaw").getAsFloat() : 0;
            name = data.has("name") ? data.get("name").getAsString() : "Bingo Caller";
            skinUrl = validSkinValue(data.get("skinUrl"));
            gameMode = data.has("gameMode") ? data.get("gameMode").getAsString() : gameMode;
            imageTheme = data.has("imageTheme") ? data.get("imageTheme").getAsString() : imageTheme;
            hats=nested(data,"hats");
            if(data.has("skins")&&data.get("skins").isJsonObject())profiles=data.getAsJsonObject("skins");
            else if(!skinUrl.isBlank())profiles.addProperty(profileKey(gameMode,imageTheme),skinUrl);
            number = data.has("number") ? Math.max(1, Math.min(90, data.get("number").getAsInt())) : 1;
            walkFrames.clear();
            if (data.has("walkFrames") && data.get("walkFrames").isJsonArray())
                for (var value : data.getAsJsonArray("walkFrames")) {
                    JsonArray a = value.getAsJsonArray();
                    if (a.size() >= 4) walkFrames.add(new WalkFrame(a.get(0).getAsDouble(), a.get(1).getAsDouble(), a.get(2).getAsDouble(), a.get(3).getAsFloat()));
                }
        } catch (Exception ignored) { configured = false; }
    }

    public static synchronized boolean isRecordingWalk(){load();return recordingWalk;}
    private static boolean requireHall(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
        if(!hallKey().isBlank())return true;
        source.sendFeedback(Component.literal("§cSelect a Bingo hall first: /bmap hall use <name>"));
        return false;
    }
    public static synchronized int remove(String part,net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
        if(!requireHall(source))return 0;load();
        if(recordingWalk){source.sendFeedback(Component.literal("§cStop the walk recording before removing it."));return 0;}
        if(!List.of("position","walk","skin","hat","all").contains(part))return 0;
        if(part.equals("position")||part.equals("all")){configured=false;previewTicks=0;}
        if(part.equals("walk")||part.equals("all")){walkFrames.clear();playingWalk=false;walkIndex=0;}
        if(part.equals("skin")||part.equals("all")){skinUrl="";profiles=new JsonObject();}
        if(part.equals("all"))hats=new JsonObject();
        if(part.equals("hat"))return clearHat(source);
        return saveFeedback(source,"Removed caller "+part+".");
    }
    private static synchronized void save() throws IOException {
        Path path = file(); Files.createDirectories(path.getParent());
        JsonObject data = new JsonObject();
        data.add("skins",profiles);data.add("hats",hats);
        data.addProperty("configured", configured); data.addProperty("x", x); data.addProperty("y", y); data.addProperty("z", z);
        data.addProperty("yaw", yaw); data.addProperty("name", name); data.addProperty("skinUrl", skinUrl); data.addProperty("number", number);
        data.addProperty("gameMode", gameMode); data.addProperty("imageTheme", imageTheme);
        JsonArray walk = new JsonArray();
        for (WalkFrame f : walkFrames) { JsonArray a = new JsonArray(); a.add(f.x()); a.add(f.y()); a.add(f.z()); a.add(f.yaw()); walk.add(a); }
        data.add("walkFrames", walk);
        Files.writeString(path, data.toString(), StandardCharsets.UTF_8);OTHER_HALLS.clear();
    }

    static boolean hasPokemonSkin(){
        try{return !JsonParser.parseString(Files.readString(file().resolveSibling("bingo-npc-pokemon.json"))).getAsJsonObject().get("skinUrl").getAsString().isBlank();}catch(Exception ignored){return false;}
    }
    public static synchronized int setup(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        Minecraft c = Minecraft.getInstance(); if (c.player == null || !requireHall(source)) return 0; load();
        String preset=BingoHallManager.themeOf(hallKey());
        if(BingoHallManager.PRESETS.contains(preset)){
            gameMode=java.util.List.of("british","american","arcade").contains(preset)?preset:"image";
            if(gameMode.equals("image"))imageTheme=preset;
            skinUrl=validSkinValue(profiles.get(configuredProfile()));
        }
        x=c.player.getX(); y=c.player.getY(); z=c.player.getZ(); yaw=c.player.getYRot(); configured=true; previewTicks=120;
        return saveFeedback(source, "Bingo caller position saved. Record a walk with /bmap recordwalk.");
    }
    public static synchronized int setName(String value, net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        if(!requireHall(source))return 0; load(); if(value==null||value.isBlank()||value.length()>32){source.sendFeedback(Component.literal("§cNPC name must be 1–32 characters."));return 0;}
        name=value.trim(); return saveFeedback(source,"Bingo caller named "+name+".");
    }
    public static synchronized int setNameAndMode(String value, String mode, String theme, net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        if(!requireHall(source))return 0; load();
        if (value == null || value.isBlank() || value.length() > 32) { source.sendFeedback(Component.literal("§cNPC name must be 1–32 characters.")); return 0; }
        String selected = mode == null ? "" : mode.toLowerCase(java.util.Locale.ROOT);
        if (!List.of("british","american","arcade","image").contains(selected)) { source.sendFeedback(Component.literal("§cChoose british, american, arcade or image.")); return 0; }
        name = value.trim(); gameMode = selected;
        if (theme != null && !theme.isBlank()) imageTheme = theme.trim().toLowerCase(java.util.Locale.ROOT);
        return saveFeedback(source, "Caller " + name + " configured for " + gameMode + (gameMode.equals("image") ? " / " + imageTheme : "") + ".");
    }
    public static synchronized int setSkinProfile(String url, String mode, String theme, net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        if(!requireHall(source))return 0; load();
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
        if(!requireHall(source))return 0; load(); String url=value==null?"":value.trim();
        if(!validSkinUrl(url)){source.sendFeedback(Component.literal("§cUse a valid direct HTTP(S) skin-image URL."));return 0;}
        profiles.addProperty(profileKey(gameMode,imageTheme),url);skinUrl=url; return saveFeedback(source,"Skin image URL saved for "+name+".");
    }
    public static synchronized int setHat(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
        if(!requireHall(source))return 0;load();
        var player=Minecraft.getInstance().player;
        if(player==null||ModelClipboard.source().isEmpty()){
            source.sendFeedback(Component.literal("§cHold the desired NPC hat, then use /bmap npc hat [hall]."));return 0;
        }
        String model;
        try{
            var held=ModelClipboard.source();
            model=ModelClipboard.encodeSource();
            if(model.isBlank()||!ModelClipboard.armed()&&!net.minecraft.world.item.ItemStack.isSameItemSameComponents(held,HeldModel.decode(model,""))){
                source.sendFeedback(Component.literal("§cHat data could not round-trip. The previous NPC hat is unchanged."));return 0;
            }
        }catch(RuntimeException ex){source.sendFeedback(Component.literal("§cCould not read the NPC hat components."));return 0;}
        var old=hats.deepCopy();hats.addProperty(configuredProfile(),model);
        int result=saveFeedback(source,"Caller hat saved for "+configuredProfile()+".");
        if(result==0)hats=old;return result;
    }
    public static synchronized int clearHat(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
        if(!requireHall(source))return 0;load();
        var old=hats.deepCopy();hats.remove(configuredProfile());
        int result=saveFeedback(source,"Removed caller hat for "+configuredProfile()+".");
        if(result==0)hats=old;return result;
    }
    public static synchronized int setNumber(int value, net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        if(!requireHall(source))return 0;load(); number=value; startTalk(); return saveFeedback(source,"Bingo hologram number set to "+number+".");
    }
    public static synchronized void onNumberCalled(int value) {
        load(); number=Math.max(1,Math.min(90,value)); talkTicks=0;
    }
    public static synchronized int preview(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        if(!requireHall(source))return 0;load(); if(!configured){source.sendFeedback(Component.literal("§cUse /bmap setupnpc first."));return 0;}
        previewTicks=20*60; source.sendFeedback(Component.literal("§aCaller preview enabled for "+hallKey()+" for 60 seconds.")); return 1;
    }
    public static synchronized int recordWalk(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        Minecraft c=Minecraft.getInstance(); if(c.player==null||!requireHall(source))return 0; load();
        configured=true; recordingWalk=true; playingWalk=false; walkFrames.clear(); captureDivider=0;
        walkFrames.add(new WalkFrame(c.player.getX(),c.player.getY(),c.player.getZ(),c.player.getYRot()));
        source.sendFeedback(Component.literal("§eRecording caller walk for "+hallKey()+". Walk the route, then use /bmap npc stopwalk "+hallKey()+"."));
        return 1;
    }
    public static synchronized int stopWalk(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        if(!requireHall(source))return 0;load(); if(!recordingWalk){source.sendFeedback(Component.literal("§cNo walk recording is active for "+hallKey()+"."));return 0;} recordingWalk=false;
        if(walkFrames.size()<2){source.sendFeedback(Component.literal("§cWalk recording too short. Record at least a few steps."));return 0;}
        x=walkFrames.get(0).x(); y=walkFrames.get(0).y(); z=walkFrames.get(0).z(); yaw=walkFrames.get(0).yaw();
        int result=saveFeedback(source,"Saved "+walkFrames.size()+" walk frames. Use /bmap playwalk to preview the route.");
        return result;
    }
    public static synchronized int playWalk(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        if(!requireHall(source))return 0;load(); if(walkFrames.size()<2){source.sendFeedback(Component.literal("§cRecord a route first with /bmap recordwalk."));return 0;}
        walkIndex=0; playbackDivider=0;walkDistance=0;lastWalkTickNanos=System.nanoTime();playingWalk=true;
        var first=walkFrames.get(0);x=first.x();y=first.y();z=first.z();yaw=first.yaw();
        previewTicks=Math.max(20*60,walkFrames.size()*WALK_FRAME_TICKS+40);
        source.sendFeedback(Component.literal("§aPlaying the recorded caller walk for "+hallKey()+"."));
        return 1;
    }
    /** Only a manual hologram-number preview needs a timed cue. Real calls follow sound playback. */
    private static void startTalk() { talkTicks = 60; }

    private static int saveFeedback(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source,String message) {
        try { save(); source.sendFeedback(Component.literal("§a["+hallKey()+"] "+message)); return 1; }
        catch(IOException e){source.sendFeedback(Component.literal("§cCould not save Bingo caller: "+e.getMessage()));return 0;}
    }

    public static synchronized void tick() {
        load(); Minecraft c=Minecraft.getInstance();
        if (recordingWalk && c.player!=null && ++captureDivider%2==0) {
            walkFrames.add(new WalkFrame(c.player.getX(),c.player.getY(),c.player.getZ(),c.player.getYRot()));
        }
        if (playingWalk && !walkFrames.isEmpty()) {
            lastWalkTickNanos=System.nanoTime();
            playbackDivider++;
            int next=Math.min(walkFrames.size()-1,playbackDivider/WALK_FRAME_TICKS);
            while(walkIndex<next){
                walkDistance+=segmentDistance(walkFrames.get(walkIndex),walkFrames.get(walkIndex+1));walkIndex++;
            }
            RenderPose f=walkPose(0);
            x=f.x();y=f.y();z=f.z();yaw=f.yaw();
            if(playbackDivider>=walkFrames.size()*WALK_FRAME_TICKS)playingWalk=false;
        }
        if (talkTicks > 0) talkTicks--;
        if (previewTicks>0) previewTicks--;
    }
    /** Immutable saved caller anchor for automatic snow-woman assembly, not a transient walk frame. */
    static synchronized PartyDisneySnowWoman.Anchor savedAssemblyAnchor(){
        load();if(!configured)return null;
        try{
            JsonObject data=JsonParser.parseString(Files.readString(file(),StandardCharsets.UTF_8)).getAsJsonObject();
            if(!data.has("configured")||!data.get("configured").getAsBoolean())return null;
            double ax=data.get("x").getAsDouble(),ay=data.get("y").getAsDouble(),az=data.get("z").getAsDouble();
            float facing=data.get("yaw").getAsFloat();
            if(!Double.isFinite(ax)||!Double.isFinite(ay)||!Double.isFinite(az)||!Float.isFinite(facing))return null;
            return new PartyDisneySnowWoman.Anchor(ax,ay,az,facing);
        }catch(Exception ignored){return null;}
    }
    private static double segmentDistance(WalkFrame a,WalkFrame b){
        return Math.hypot(b.x()-a.x(),b.z()-a.z());
    }
    private static RenderPose walkPose(double partial){
        double t=playbackDivider+Math.max(0,Math.min(1,partial));
        int from=Math.min(walkFrames.size()-1,(int)(t/WALK_FRAME_TICKS));
        int to=Math.min(walkFrames.size()-1,from+1);
        WalkFrame a=walkFrames.get(from),b=walkFrames.get(to);
        double f=from==to?0:Math.max(0,Math.min(1,(t-from*WALK_FRAME_TICKS)/WALK_FRAME_TICKS));
        double distance=segmentDistance(a,b);
        // A render sample may cross the next segment boundary just before its client tick.
        double travelled=walkDistance;
        if(from>walkIndex)travelled+=segmentDistance(walkFrames.get(walkIndex),a);
        travelled+=distance*f;
        double remaining=(walkFrames.size()-1)*WALK_FRAME_TICKS-t;
        double fade=Math.max(0,Math.min(1,Math.min(t,remaining)/2));
        return new RenderPose(
            BingoCallerWalk.lerp(a.x(),b.x(),f),BingoCallerWalk.lerp(a.y(),b.y(),f),BingoCallerWalk.lerp(a.z(),b.z(),f),
            BingoCallerWalk.yaw(a.yaw(),b.yaw(),f),(float)(travelled*5),
            (float)(Math.min(1,distance*6/WALK_FRAME_TICKS)*fade));
    }
    /** Sample at frame rate while ticks own the route clock; no extra route advancement on a fast GPU. */
    static synchronized RenderPose renderPose(){
        load();
        if(!playingWalk||walkFrames.isEmpty())return new RenderPose(x,y,z,yaw,(float)(walkDistance*5),0);
        double partial=(System.nanoTime()-lastWalkTickNanos)/50_000_000.0;
        return walkPose(partial);
    }
    public static synchronized boolean visible(){load();return configured&&(previewTicks>0||playingWalk||PartyGamesGameState.active);}
    public static synchronized double x(){load();return x;}
    public static synchronized double y(){load();return y;}
    public static synchronized double z(){load();return z;}
    public static synchronized float yaw(){load();return yaw;}
    public static synchronized String name(){load();return name;}
    public static synchronized String skinUrl(){load();return skinUrl;}
    /** Use the selected hall's explicit profile rather than the last skin saved to another mode. */
    public static synchronized String callerSkin(){
        load();
        if(PartyGamesGameState.active)return screenSkin();
        String configuredSkin=validSkinValue(profiles.get(configuredProfile()));
        return wardrobeCallerSkin(configuredProfile(),configuredSkin.isBlank()?skinUrl:configuredSkin);
    }
    public static synchronized boolean hasConfiguredSkin(){return !callerSkin().isBlank();}
    public static synchronized boolean walking(){load();return playingWalk;}
    public static synchronized int number(){load();return number;}
    /** SoundManager tracks the true lifetime of both prerecorded number calls and announcements. */
    public static synchronized boolean isSpeaking(){load();return talkTicks > 0||PartyGamesAudio.isAnnouncementPlaying();}
    public static synchronized float headPitch(){
        long now=System.nanoTime();
        double phase=now/1_000_000_000.0*Math.PI*2.0;
        // Real-time nod with a short, frame-rate independent envelope at speech starts/stops.
        float target=isSpeaking()?(float)(11.0-11.0*Math.cos(phase*2.0)):0;
        double dt=headPitchNanos==0?0:Math.max(0,Math.min(.25,(now-headPitchNanos)/1e9));headPitchNanos=now;
        smoothedHeadPitch+=(target-smoothedHeadPitch)*(float)(1-Math.exp(-dt/.035));
        return smoothedHeadPitch;
    }
    public static synchronized float armSwing(){return isSpeaking()?0.0f:(float)Math.sin((System.currentTimeMillis()%1600L)/1600.0*Math.PI*2.0)*32.0f;}
}
