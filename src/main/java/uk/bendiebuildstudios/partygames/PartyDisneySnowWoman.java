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
    private static BlockPos target; // optional manual override, never written by automatic layout
    record Anchor(double x,double y,double z,float yaw){}
    private static Anchor animationAnchor;
    private static final Map<String,double[]> ANIMATION_SOURCES=new LinkedHashMap<>();
    private static float targetYaw;
    private static String olafSkinUrl="";
    public static final float PART_SCALE=1.65f;
    private static int animationTicks = -1;
    private static boolean assembled, previewing;
    private static Object animationLevel;
    private static String loadedHall;
    private static final int FLIGHT_TICKS = 100;
    private static final int ASSEMBLY_TICKS = FLIGHT_TICKS + (PARTS.length-1)*5;
    private static final int PREVIEW_TICKS = ASSEMBLY_TICKS + 20*15;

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
        SOURCES.clear(); target = null; targetYaw = 0; olafSkinUrl=""; resetAnimation();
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
            String skin=data.has("olafSkinUrl")?data.get("olafSkinUrl").getAsString():"";
            if(validSkin(skin))olafSkinUrl=skin;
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
            data.addProperty("olafSkinUrl",olafSkinUrl);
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

    private static boolean validSkin(String value){
        try{var uri=java.net.URI.create(value);return value.length()<=2048&&uri.getHost()!=null&&("https".equalsIgnoreCase(uri.getScheme())||"http".equalsIgnoreCase(uri.getScheme()));}
        catch(RuntimeException e){return false;}
    }
    /** Optional authorized 64x64 direct skin URL; default is the bundled original snowman pixel art. */
    public static synchronized int setSkin(String value,net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
        if(BingoHallManager.resolveTarget("",source).isBlank())return 0;
        load();String previous=olafSkinUrl;
        if("default".equalsIgnoreCase(value))olafSkinUrl="";
        else if(validSkin(value))olafSkinUrl=value;
        else{source.sendFeedback(Component.literal("§cUse a direct HTTP(S) 64×64 skin image URL, or default."));return 0;}
        int result=save(source,"Snow-woman Olaf caller skin saved for this hall.");
        if(result==0)olafSkinUrl=previous;
        return result;
    }
    public static synchronized String olafSkinUrl(){load();return olafSkinUrl;}
    public static synchronized double callerX(){return animationAnchor==null?0:animationAnchor.x();}
    public static synchronized double callerY(){return animationAnchor==null?0:animationAnchor.y();}
    public static synchronized double callerZ(){return animationAnchor==null?0:animationAnchor.z();}
    private static Anchor configuredAnchor(){
        if(target!=null)return new Anchor(target.getX()+.5,target.getY(),target.getZ()+.5,targetYaw);
        return PartyBingoNpc.savedAssemblyAnchor();
    }
    /** A compact floating fan in front of the caller. It is virtual; the hall requires no floor ingredients. */
    static double[] automaticSource(Anchor anchor,int index){
        double[] horizontal={-2.15,2.15,-2.55,2.55,0,-1.15,1.15};
        double[] height={2.1,2.7,1.15,1.15,3.4,2.95,2.95};
        double[] depth={1.35,1.35,1.15,1.15,1.9,2.2,2.2};
        double angle=Math.toRadians(anchor.yaw()),x=horizontal[index],z=depth[index];
        return new double[]{anchor.x()+x*Math.cos(angle)-z*Math.sin(angle),
            anchor.y()+height[index],anchor.z()+x*Math.sin(angle)+z*Math.cos(angle)};
    }
    private static boolean prepareAnimation(){
        animationAnchor=configuredAnchor();ANIMATION_SOURCES.clear();
        if(animationAnchor==null)return false;
        for(int i=0;i<PARTS.length;i++){
            String part=PARTS[i];BlockPos source=SOURCES.get(part);
            ANIMATION_SOURCES.put(part,source==null?automaticSource(animationAnchor,i):
                new double[]{source.getX()+.5,source.getY()+.5,source.getZ()+.5});
        }
        return true;
    }

    public static synchronized int status(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        load();
        int configured = SOURCES.size();
        Anchor anchor=configuredAnchor();
        source.sendFeedback(Component.literal("§eDisney snow-woman setup ["+BingoHallManager.activeHallName()+"]: "+configured+"/7 manual ingredients; "+(7-configured)+" automatic. Assembly anchor: "+(target!=null?"manual "+target.toShortString():anchor!=null?"saved caller":"not set — /bmap setupnpc")+"."));
        return anchor!=null?1:0;
    }

    private static void resetAnimation(){
        animationTicks=-1;assembled=false;previewing=false;animationLevel=null;animationAnchor=null;ANIMATION_SOURCES.clear();
    }

    public static synchronized int preview(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
        if(BingoHallManager.resolveTarget("",source).isBlank())return 0;
        load();
        var client=Minecraft.getInstance();
        if(client.level==null||client.player==null)return 0;
        if(PartyGamesGameState.active){source.sendFeedback(Component.literal("§cFinish Bingo before previewing the snow-woman."));return 0;}
        resetAnimation();if(!prepareAnimation()){status(source);return 0;}
        animationTicks=0;assembled=false;previewing=true;animationLevel=client.level;
        source.sendFeedback(Component.literal("§aSnow-woman rehearsal started. No Bingo game started. /bmap disney snowwoman stop hides it."));
        return 1;
    }

    public static synchronized int stopPreview(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
        if(!previewing){source.sendFeedback(Component.literal("§eNo snow-woman preview is active."));return 0;}
        resetAnimation();source.sendFeedback(Component.literal("§aSnow-woman preview hidden."));return 1;
    }

    public static synchronized void begin() {
        load();resetAnimation();
        if (Minecraft.getInstance().level==null||!prepareAnimation()) return;
        animationTicks = 0;
        animationLevel=Minecraft.getInstance().level;
    }

    public static synchronized void tick() {
        if (animationTicks < 0) return;
        load();
        if(animationTicks<0)return;
        Minecraft client = Minecraft.getInstance();
        boolean disney=PartyGamesGameState.active&&PartyGamesGameState.mode==PartyGamesGameState.Mode.IMAGE_5X5
            &&PartyGamesGameState.imageTheme==PartyGamesImageTheme.Theme.DISNEY;
        if(client.level==null||client.level!=animationLevel||client.player==null||
                (previewing?(PartyGamesGameState.active||animationTicks>=PREVIEW_TICKS):!disney)){
            resetAnimation();return;
        }
        if(!assembled||previewing)animationTicks++;
        if (!assembled&&animationTicks >= ASSEMBLY_TICKS){
            assembled = true;
            for(int i=0;i<28;i++){
                double angle=i*Math.PI*2/28;
                double dx=Math.cos(angle),dz=Math.sin(angle),y=callerY()+.3+(i%7)*.29;
                client.level.addParticle(ParticleTypes.SNOWFLAKE,callerX()+dx*.65,y,callerZ()+dz*.65,dx*.10,.10,dz*.10);
                if(i%3==0)client.level.addParticle(ParticleTypes.END_ROD,callerX()+dx*.45,y,callerZ()+dz*.45,dx*.06,.09,dz*.06);
            }
        }
        if (!assembled && animationTicks % 2 == 0) {
            for (String part : PARTS) {
                if(!ANIMATION_SOURCES.containsKey(part))continue;
                double[] point=position(part);
                client.level.addParticle(ParticleTypes.SNOWFLAKE,point[0],point[1],point[2],0,0.025,0);
                client.level.addParticle(ParticleTypes.END_ROD,point[0],point[1],point[2],0,0.012,0);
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

    public static synchronized boolean visible() { load(); return animationTicks >= 0 && animationAnchor != null; }
    public static synchronized boolean assembled() { return assembled; }
    public static synchronized double x(String part) {
        load(); if (!ANIMATION_SOURCES.containsKey(part) || animationAnchor == null) return 0;
        return position(part)[0];
    }
    public static synchronized double y(String part) {
        load(); if (!ANIMATION_SOURCES.containsKey(part) || animationAnchor == null) return 0;
        return position(part)[1];
    }
    public static synchronized double z(String part) {
        load(); if (!ANIMATION_SOURCES.containsKey(part) || animationAnchor == null) return 0;
        return position(part)[2];
    }
    public static synchronized float yaw() { load(); return animationAnchor==null?targetYaw:animationAnchor.yaw(); }
    public static synchronized String[] parts() { return PARTS.clone(); }

    private static double[] position(String part) {
        double[] from = ANIMATION_SOURCES.get(part);
        double[] end = destination(part);
        double t = assembled ? 1.0 : Math.min(1.0, Math.max(0.0, (animationTicks - PARTS_INDEX(part) * 5) / (double) FLIGHT_TICKS));
        double arc = assembled ? 0 : Math.sin(t * Math.PI) * 1.1;
        double a=from[0],b=from[1],c=from[2];
        double dy=animationAnchor.y()+end[1]*PART_SCALE;
        double angle=Math.toRadians(animationAnchor.yaw());
        double rx = PART_SCALE*(end[0] * Math.cos(angle) - end[2] * Math.sin(angle));
        double rz = PART_SCALE*(end[0] * Math.sin(angle) + end[2] * Math.cos(angle));
        return new double[]{lerp(a, animationAnchor.x()+rx, t), lerp(b, dy, t)+arc, lerp(c, animationAnchor.z()+rz, t)};
    }
}
