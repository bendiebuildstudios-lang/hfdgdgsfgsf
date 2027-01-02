package uk.bendiebuildstudios.partygames;

import com.google.gson.*;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.nio.file.*;
import java.util.List;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;

/** Client-only dual saber snapshots and ride-specific HUD visibility. No real inventory changes. */
public final class PartyRhythmRideCosmetics {
    private PartyRhythmRideCosmetics(){}
    private static final Path FILE=FabricLoader.getInstance().getConfigDir().resolve("partygames-ride-cosmetics.json");
    private static final int MAX_MODEL=131072;
    private static final String[] SIDES={"red","blue"};
    private static final int[] COLOR={0xffff355b,0xff31b8ff};
    private static final String[] models={"",""};
    private static final String[] names={"",""};
    private static final ItemStack[] decoded={ItemStack.EMPTY,ItemStack.EMPTY};
    private static final long[] retryAt={0,0};
    private static final long[] swingAt={Long.MIN_VALUE,Long.MIN_VALUE};
    private static Object decodedWorld;
    private static boolean loaded,filtersRegistered;
    private static void load(){
        if(loaded)return;loaded=true;
        try{if(!Files.isRegularFile(FILE)||Files.size(FILE)>MAX_MODEL*4L)return;JsonObject root=JsonParser.parseString(Files.readString(FILE)).getAsJsonObject();
            for(int i=0;i<2;i++)if(root.has(SIDES[i])){JsonObject o=root.getAsJsonObject(SIDES[i]);String model=o.get("model").getAsString(),name=o.get("name").getAsString();if(model.length()<=MAX_MODEL&&name.length()<=256){models[i]=model;names[i]=name;}}
        }catch(Exception ignored){}
    }
    private static void save()throws Exception{
        JsonObject root=new JsonObject();for(int i=0;i<2;i++){JsonObject o=new JsonObject();o.addProperty("model",models[i]);o.addProperty("name",names[i]);root.add(SIDES[i],o);}
        Files.createDirectories(FILE.getParent());Path temp=FILE.resolveSibling(FILE.getFileName()+".tmp");Files.writeString(temp,root.toString());
        try{Files.move(temp,FILE,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}catch(AtomicMoveNotSupportedException ex){Files.move(temp,FILE,StandardCopyOption.REPLACE_EXISTING);}
    }
    private static int feedback(FabricClientCommandSource src,String text,boolean ok){src.sendFeedback(Component.literal((ok?"§a":"§c")+text));return ok?1:0;}
    public static int capture(int side,FabricClientCommandSource src){
        if(!PartyGamesClient.authorizedDeveloper()||side<0||side>1)return feedback(src,"Developer access required.",false);
        var mc=Minecraft.getInstance();if(mc.player==null||mc.level==null)return feedback(src,"Join the world first.",false);
        ItemStack stack=mc.player.getMainHandItem();if(stack.isEmpty())return feedback(src,"Hold the actual custom ride cosmetic item first.",false);
        var snapshot=RideCosmeticSnapshot.capture(stack);if(!snapshot.ok())return feedback(src,snapshot.error(),false);
        String model=snapshot.model();if(model.length()>MAX_MODEL)return feedback(src,"The complete item snapshot exceeds the cosmetic size limit.",false);
        load();String before=models[side],beforeName=names[side];String name=stack.getHoverName().getString();if(name.length()>256)name=name.substring(0,256);
        models[side]=model;names[side]=name;
        try{save();}catch(Exception ex){models[side]=before;names[side]=beforeName;return feedback(src,"Could not save the cosmetic.",false);}
        refreshWorld(mc);decoded[side]=snapshot.live();retryAt[side]=0;
        return feedback(src,"Saved "+SIDES[side]+" ride cosmetic: "+name+". Its full resource-pack item model will render during Rhythm Ride.",true);
    }
    public static LiteralArgumentBuilder<FabricClientCommandSource> commands(){return commands("setcosmetic");}
    public static LiteralArgumentBuilder<FabricClientCommandSource> commands(String literal){
        var root=ClientCommands.literal(literal);
        for(int i=0;i<2;i++){final int side=i;root.then(ClientCommands.literal(SIDES[i]).executes(c->capture(side,c.getSource())));}
        return root;
    }
    private static void refreshWorld(Minecraft mc){
        if(decodedWorld!=mc.level){decodedWorld=mc.level;for(int i=0;i<2;i++){decoded[i]=ItemStack.EMPTY;retryAt[i]=0;swingAt[i]=Long.MIN_VALUE;}}
    }
    private static ItemStack stack(int side){
        load();var mc=Minecraft.getInstance();refreshWorld(mc);if(RideShop.customSaber()||mc.level==null||models[side].isBlank())return ItemStack.EMPTY;
        long now=System.currentTimeMillis();if(decoded[side].isEmpty()&&now>=retryAt[side]){retryAt[side]=now+2500;decoded[side]=RideCosmeticSnapshot.decode(models[side]);}
        return decoded[side];
    }
    public static boolean overrideHands(){return PartyRhythmRide.controlsActive();}
    private static boolean mainIsLeft(LocalPlayer p){return p.getMainArm()==HumanoidArm.LEFT;}
    public static ItemStack mainHand(LocalPlayer p){return stack(mainIsLeft(p)?0:1);}
    public static ItemStack offHand(LocalPlayer p){return stack(mainIsLeft(p)?1:0);}
    public static void swing(int side){
        var mc=Minecraft.getInstance();if(side<0||side>1||mc.player==null||!PartyRhythmRide.controlsActive())return;
        refreshWorld(mc);swingAt[side]=System.nanoTime();
        boolean main=side==0?mainIsLeft(mc.player):!mainIsLeft(mc.player);
        // Two-argument inherited swing animates locally; no interaction or animation packet is sent.
        mc.player.swing(main?InteractionHand.MAIN_HAND:InteractionHand.OFF_HAND,false);
    }
    private static float swingProgress(int side){
        if(swingAt[side]==Long.MIN_VALUE)return 0f;double age=(System.nanoTime()-swingAt[side])/1_000_000.0;
        return age<0||age>=330?0:(float)(age/330);
    }
    /** Independent progress for both physical hands, if the renderer hook supports it. */
    public static float swingProgress(LocalPlayer p,InteractionHand hand,float vanilla){
        if(!overrideHands())return vanilla;
        int side=(hand==InteractionHand.MAIN_HAND)==mainIsLeft(p)?0:1;return swingProgress(side);
    }
    /** Round ends or menus open -> vanilla UI returns immediately. No global options are changed. */
    public static boolean cleanHud(){return PartyRhythmRide.controlsActive();}
    public static void registerHudFilters(){
        if(filtersRegistered)return;filtersRegistered=true;
        // All identifiers are public in the project's Fabric Rendering API 25.3.3 for 26.2.
        for(var layer:List.of(VanillaHudElements.MISC_OVERLAYS,VanillaHudElements.CROSSHAIR,VanillaHudElements.SPECTATOR_MENU,
            VanillaHudElements.HOTBAR,VanillaHudElements.ARMOR_BAR,VanillaHudElements.HEALTH_BAR,VanillaHudElements.FOOD_BAR,
            VanillaHudElements.AIR_BAR,VanillaHudElements.MOUNT_HEALTH,VanillaHudElements.INFO_BAR,VanillaHudElements.EXPERIENCE_LEVEL,
            VanillaHudElements.HELD_ITEM_TOOLTIP,VanillaHudElements.SPECTATOR_TOOLTIP,VanillaHudElements.MOB_EFFECTS,VanillaHudElements.BOSS_BAR,
            VanillaHudElements.SLEEP,VanillaHudElements.DEMO_TIMER,VanillaHudElements.SCOREBOARD,VanillaHudElements.OVERLAY_MESSAGE,
            VanillaHudElements.TITLE_AND_SUBTITLE,VanillaHudElements.CHAT,VanillaHudElements.PLAYER_LIST,VanillaHudElements.SUBTITLES))
            HudElementRegistry.replaceElement(layer,old->(g,d)->{if(!cleanHud())old.extractRenderState(g,d);});
    }
    /** Opaque tunnel and third-person modes would obscure rendered hands. Use the exact GUI model as a fallback. */
    public static void hud(GuiGraphicsExtractor g,boolean tunnel){
        if(!PartyRhythmRide.controlsActive())return;var mc=Minecraft.getInstance();boolean overlay=tunnel||!mc.options.getCameraType().isFirstPerson();
        int w=g.guiWidth(),h=g.guiHeight(),size=Math.max(32,Math.min(64,h/4));
        for(int side=0;side<2;side++){
            ItemStack stack=stack(side);if(!overlay&&!stack.isEmpty())continue;
            float swing=swingProgress(side);float whip=(float)Math.sin(swing*Math.PI);
            float x=side==0?w*.16f:w*.84f;float y=h-size*.34f-whip*size*.75f;
            var pose=g.pose();pose.pushMatrix();pose.translate(x,y);pose.rotate((side==0?-1:1)*(.28f+whip*.88f));
            if(!stack.isEmpty()){
                pose.scale(size/16f,size/16f);g.item(stack,-8,-15);
            }else{
                int blade=Math.max(26,size),half=Math.max(2,size/10),color=RideShop.saberColor(side);
                String style=RideShop.equipped(RideShop.Category.SABER);
                if(style.endsWith("crystal")){
                    g.fill(-half,-blade-3,half,-blade+5,color);g.fill(-half-2,-blade+5,half+2,-6,color);
                    g.fill(-half,-blade+7,half,-6,0xffdefaff);g.fill(-1,-blade,2,-7,0xffffffff);
                }else if(style.endsWith("plasma")){
                    g.fill(-half-4,-blade,half+4,-6,color);g.fill(-half-2,-blade+2,half+2,-8,0xff1f2756);
                    g.fill(-half,-blade+1,half,-7,color);g.fill(-1,-blade+1,2,-7,0xfff4fbff);
                }else{
                    g.fill(-half-2,-blade-2,half+2,-6,color);g.fill(-half,-blade,half,-6,0xfff4fbff);
                }
                g.fill(-half-1,-6,half+1,8,0xff666474);g.fill(-half-2,-6,half+2,-2,style.endsWith("royal")?0xffffca57:0xffc1bdcd);
                if(style.endsWith("royal")){g.fill(-half-1,4,half+1,8,0xffd5a745);g.fill(-half-4,-7,half+4,-4,0xfff7dc8b);}
                if(style.endsWith("plasma"))g.fill(-half,0,half,3,color);
            }
            pose.popMatrix();
        }
    }
}
