package uk.bendiebuildstudios.partygames;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import java.nio.file.Path;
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
    private static final String[] SIDES={"red","blue"};
    private static RideSaberConfig.State config=RideSaberConfig.EMPTY;
    // General and Deadpool models have separate decode caches and retry windows.
    private static final ItemStack[][] decoded={{ItemStack.EMPTY,ItemStack.EMPTY},{ItemStack.EMPTY,ItemStack.EMPTY}};
    private static final long[][] retryAt={{0,0},{0,0}};
    private static final long[] swingAt={Long.MIN_VALUE,Long.MIN_VALUE};
    private static Object decodedWorld;
    private static boolean loaded,loadFailed,filtersRegistered;
    private static void load(){
        if(loaded)return;loaded=true;
        try{config=RideSaberConfig.load(FILE);}catch(Exception ex){loadFailed=true;}
    }
    private static int feedback(FabricClientCommandSource src,String text,boolean ok){src.sendFeedback(Component.literal((ok?"§a":"§c")+text));return ok?1:0;}
    public static int capture(int side,FabricClientCommandSource src){return captureSlot(false,side,src);}
    private static int captureSlot(boolean deadpool,int side,FabricClientCommandSource src){
        if(!PartyGamesClient.authorizedDeveloper()||side<-1||side>1||side==-1&&!deadpool)return feedback(src,"Developer access required.",false);
        load();if(loadFailed)return feedback(src,"Cosmetic config is invalid or too large; original saved items were kept.",false);
        var mc=Minecraft.getInstance();if(mc.player==null||mc.level==null)return feedback(src,"Join the world first.",false);
        // The real selected stack is read, copied and serialized; it is never equipped, consumed or changed.
        ItemStack stack=ModelClipboard.source();if(stack.isEmpty())return feedback(src,"Hold the actual custom ride cosmetic item first.",false);
        var snapshot=RideCosmeticSnapshot.capture(stack);if(!snapshot.ok())return feedback(src,snapshot.error(),false);
        String model=snapshot.model();if(model.length()>RideSaberConfig.MAX_MODEL)return feedback(src,"The complete item snapshot exceeds the cosmetic size limit.",false);
        String name=stack.getHoverName().getString();if(name.length()>256)name=name.substring(0,256);
        RideSaberConfig.State next=config.set(deadpool,side,new RideSaberConfig.Slot(model,name));
        try{RideSaberConfig.save(FILE,next);}catch(Exception ex){return feedback(src,"Could not save the cosmetic; previous items kept.",false);}
        config=next;refreshWorld(mc);int group=deadpool?1:0;
        for(int i=0;i<2;i++)if(side==-1||side==i){decoded[group][i]=snapshot.live().copyWithCount(1);retryAt[group][i]=0;}
        String hands=side==-1?"both hands":SIDES[side]+" hand";
        return feedback(src,deadpool?"Saved Deadpool "+hands+": "+name+" • applies only in Deadpool and appears in the Saber shop.":"Saved "+SIDES[side]+" ride cosmetic: "+name+" • complete model retained.",true);
    }
    private static int clearDeadpool(FabricClientCommandSource src){
        if(!PartyGamesClient.authorizedDeveloper())return feedback(src,"Developer access required.",false);
        load();if(loadFailed)return feedback(src,"Cosmetic config is invalid or too large; original saved items were kept.",false);
        RideSaberConfig.State next=config.set(true,-1,RideSaberConfig.EMPTY_SLOT);
        try{RideSaberConfig.save(FILE,next);}catch(Exception ex){return feedback(src,"Could not clear Deadpool cosmetic; previous items kept.",false);}
        config=next;for(int i=0;i<2;i++){decoded[1][i]=ItemStack.EMPTY;retryAt[1][i]=0;}
        return feedback(src,"Deadpool custom katanas cleared. Default virtual blades restored; other saber cosmetics unchanged.",true);
    }
    public static LiteralArgumentBuilder<FabricClientCommandSource> commands(){return commands("setcosmetic");}
    public static LiteralArgumentBuilder<FabricClientCommandSource> commands(String literal){
        var root=ClientCommands.literal(literal);
        for(int i=0;i<2;i++){final int side=i;root.then(ClientCommands.literal(SIDES[i]).executes(c->capture(side,c.getSource())));}
        var deadpool=ClientCommands.literal("deadpool").executes(c->captureSlot(true,-1,c.getSource()));
        for(int i=0;i<2;i++){final int side=i;deadpool.then(ClientCommands.literal(SIDES[i]).executes(c->captureSlot(true,side,c.getSource())));}
        deadpool.then(ClientCommands.literal("clear").executes(c->clearDeadpool(c.getSource())));root.then(deadpool);
        root.then(RideCustomSabers.commands());root.then(RideSaberFits.commands());root.then(RidePassingProps.commands());return root;
    }
    private static void refreshWorld(Minecraft mc){
        if(decodedWorld!=mc.level){decodedWorld=mc.level;for(int i=0;i<2;i++){for(int group=0;group<2;group++){decoded[group][i]=ItemStack.EMPTY;retryAt[group][i]=0;}swingAt[i]=Long.MIN_VALUE;}}
    }
    private static ItemStack decodeSlot(boolean deadpool,int side){
        load();var mc=Minecraft.getInstance();refreshWorld(mc);if(mc.level==null||side<0||side>1)return ItemStack.EMPTY;
        RideSaberConfig.Slot slot=config.slot(deadpool,side);if(slot.model().isBlank())return ItemStack.EMPTY;
        int group=deadpool?1:0;long now=System.currentTimeMillis();
        if(decoded[group][side].isEmpty()&&now>=retryAt[group][side]){retryAt[group][side]=now+2500;decoded[group][side]=RideCosmeticSnapshot.decode(slot.model());}
        return decoded[group][side];
    }
    static String savedModel(int side){load();return side<0||side>1?"":config.slot(false,side).model();}
    static String savedName(int side){load();return side<0||side>1?"":config.slot(false,side).name();}
    /** Global editor import of an exact already-captured typed snapshot, not a reconstructed item ID. */
    static boolean transfer(int side,String name,String model){
        if(!PartyGamesClient.authorizedDeveloper()||side<0||side>1||name==null||model==null||!model.startsWith("nbt64:")||model.length()>RideSaberConfig.MAX_MODEL)return false;
        load();if(loadFailed)return false;var mc=Minecraft.getInstance();if(mc.level==null)return false;
        ItemStack item=RideCosmeticSnapshot.decode(model);if(item.isEmpty())return false;String bounded=name.length()>256?name.substring(0,256):name;
        RideSaberConfig.State next=config.set(false,side,new RideSaberConfig.Slot(model,bounded));
        try{RideSaberConfig.save(FILE,next);}catch(Exception ex){return false;}
        config=next;refreshWorld(mc);decoded[0][side]=item.copyWithCount(1);retryAt[0][side]=0;return true;
    }
    static boolean hasDeadpoolSnapshot(){load();return !config.deadpoolRed().model().isBlank()||!config.deadpoolBlue().model().isBlank();}
    static String deadpoolName(int side){load();return side<0||side>1?"":config.slot(true,side).name();}
    static String deadpoolModel(int side){load();return side<0||side>1?"":config.slot(true,side).model();}
    /** Preview only: returns an independent copy, never a live inventory stack. */
    static ItemStack deadpoolPreview(int side){ItemStack item=decodeSlot(true,side);return item.isEmpty()?ItemStack.EMPTY:item.copyWithCount(1);}
    static ItemStack generalPreview(int side){ItemStack item=decodeSlot(false,side);return item.isEmpty()?ItemStack.EMPTY:item.copyWithCount(1);}
    private static String presentationStyle(){
        if(RideSaberFits.previewActive()){
            if(RideSaberFits.currentDeadpool())return "katana";
            if(PartyRhythmRide.currentTheme()==RideScenery.DEADPOOL)return RideShop.equipped(RideShop.Category.SABER);
        }
        return RideShop.weaponStyle();
    }
    private static ItemStack stack(int side){
        boolean deadpool=RideSaberFits.currentDeadpool();
        if(!deadpool){
            String style=presentationStyle();
            if(RideCustomSabers.registered(style)){
                ItemStack item=RideCustomSabers.stack(style,side);
                return item.isEmpty()?decodeSlot(false,side):item;
            }
            if(!style.equals("ride_saber_classic"))return ItemStack.EMPTY;
        }
        // A missing/invalid Deadpool snapshot falls back to the synthetic katana, not a global saber.
        return decodeSlot(deadpool,side);
    }
    /** Basic Saber Strike deliberately renders no avatar hands or held models. */
    public static boolean hideNativeHands(){return PartyRhythmRide.alternateHitPresentation()&&PartyRhythmRide.currentHitPresentation()==PartyRhythmRide.HitPresentation.SABER_STRIKE;}
    private static boolean bareRideHands(){
        if(!PartyRhythmRide.alternateHitPresentation())return false;
        return switch(PartyRhythmRide.currentHitPresentation()){case PUNCH_GLOVES,BEAT_SABER->true;default->false;};
    }
    private static boolean hideHeldVisuals(){return hideNativeHands()||bareRideHands();}
    /** Configured snapshots remain saved; unarmed styles never substitute a real held item. */
    static boolean hasPresentationModel(int side){return !hideHeldVisuals()&&(!stack(side).isEmpty()||RideShop.customSaber());}
    public static boolean overrideHands(){return PartyRhythmRide.controlsActive()||RideSaberFits.previewActive();}
    /** Called after vanilla skin arm has been submitted; transform only the held item. */
    public static boolean pushHeldFit(PoseStack pose,HumanoidArm arm){return RideSaberFits.push(pose,arm==HumanoidArm.LEFT?0:1);}
    private static boolean mainIsLeft(LocalPlayer p){return p.getMainArm()==HumanoidArm.LEFT;}
    public static ItemStack mainHand(LocalPlayer p){return hideHeldVisuals()?ItemStack.EMPTY:stack(mainIsLeft(p)?0:1);}
    public static ItemStack offHand(LocalPlayer p){return hideHeldVisuals()?ItemStack.EMPTY:stack(mainIsLeft(p)?1:0);}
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
        if(!PartyRhythmRide.controlsActive())return;renderHud(g,tunnel,false);
    }
    static void previewHud(GuiGraphicsExtractor g){if(RideSaberFits.previewActive())renderHud(g,false,true);}
    private static void renderSkinArms2D(GuiGraphicsExtractor g){
        var player=Minecraft.getInstance().player;if(player==null)return;
        var texture=player.getSkin().body().texturePath();
        int w=g.guiWidth(),h=g.guiHeight(),size=Math.max(22,Math.min(52,h/5)),length=Math.max(28,size),half=Math.max(3,length/6);
        for(int side=0;side<2;side++){
            float stroke=RideHudSwing.amount(swingProgress(side));
            float x=side==0?w*.16f:w*.84f,y=RideHudSwing.pivotY(h,size,stroke);
            // Physical left arm uses the atlas's left arm region, right uses the right.
            // Reverse the vertical UV so the fist points away/up from the shoulder.
            int u=side==0?36:44,v=side==0?52:20,outerU=side==0?52:44,outerV=side==0?52:36;
            var pose=g.pose();pose.pushMatrix();
            try{
                pose.translate(x,y);pose.rotate(RideHudSwing.angle(side,stroke));
                g.blit(texture,-half,-length,half,0,u/64f,(u+4)/64f,(v+12)/64f,v/64f);
                g.blit(texture,-half-1,-length-1,half+1,1,outerU/64f,(outerU+4)/64f,(outerV+12)/64f,outerV/64f);
            }finally{pose.popMatrix();}
        }
    }
    private static void renderHud(GuiGraphicsExtractor g,boolean tunnel,boolean preview){
        // Native 3D arm rendering already uses the player's actual skin and empty hands.
        // In the opaque 2D tunnel, draw those same skin atlas sleeve/hand faces instead.
        if(!preview&&hideHeldVisuals()){
            if(tunnel&&PartyRhythmRide.currentHitPresentation()==PartyRhythmRide.HitPresentation.PUNCH_GLOVES)renderSkinArms2D(g);
            return;
        }
        var mc=Minecraft.getInstance();boolean overlay=tunnel||!mc.options.getCameraType().isFirstPerson();
        int w=g.guiWidth(),h=g.guiHeight(),size=Math.max(32,Math.min(64,h/4));
        for(int side=0;side<2;side++){
            ItemStack stack=stack(side);if(!preview&&PartyRhythmRide.alternateHitPresentation()&&stack.isEmpty()&&!RideShop.customSaber())continue;if(!overlay&&!stack.isEmpty())continue;
            float swing=swingProgress(side);float whip=(float)Math.sin(swing*Math.PI),downstroke=RideHudSwing.amount(swing);
            boolean twoD=tunnel&&!preview;
            RideSaberFitData.Fit fit=RideSaberFits.get(RideSaberFits.currentDeadpool(),side);
            float x=(side==0?w*.16f:w*.84f)+(float)(fit.x()*size*1.5);
            float y=(twoD?RideHudSwing.pivotY(h,size,downstroke):h-size*.34f-whip*size*.75f)-(float)(fit.y()*size*1.5);
            float rotation=twoD?RideHudSwing.angle(side,downstroke):(side==0?-1:1)*(.28f+whip*.88f);
            var pose=g.pose();pose.pushMatrix();pose.translate(x,y);pose.rotate(rotation-(float)Math.toRadians(fit.roll()));
            float fitScale=(float)(fit.scale()*fit.hudDepth());pose.scale(fitScale*(float)fit.hudYaw(),fitScale*(float)fit.hudPitch());
            if(!stack.isEmpty()){
                pose.scale(size/16f,size/16f);g.item(stack,-8,-15);
            }else{
                int blade=Math.max(26,size),half=Math.max(2,size/10),color=RideShop.saberColor(side);
                String style=presentationStyle();
                if(style.equals("katana")){
                    // Slender curved steel blade, wrapped grip, lane-marked guard.
                    int bw=Math.max(2,size/18),height=Math.max(32,size+10);
                    g.fill(-bw,-height+8,bw,-6,0xffacb8c5);
                    g.fill(-bw,-height+7,-bw+1,-7,0xfff8fcff);
                    g.fill(-bw-1,-height+3,bw-1,-height+9,0xffdfe8ed);
                    g.fill(-bw-2,-height,bw-2,-height+4,0xffedf4f7);
                    g.fill(bw-1,-height+9,bw+1,-6,color);
                }else if(style.equals("fruitknife")){
                    // Short, broad chef-style virtual blade and distinct lane guard.
                    int fw=Math.max(4,size/9),height=Math.max(22,size*3/4);
                    g.fill(-fw,-height+8,fw,-6,0xffb8cad8);
                    g.fill(-fw,-height+4,fw-2,-height+9,0xffecf4f8);
                    g.fill(-fw,-height,fw-4,-height+5,0xfff7fcff);
                    g.fill(-fw,-height+8,-fw+2,-6,0xfff7fcff);
                    g.fill(fw-2,-height+10,fw,-6,color);
                }else if(style.endsWith("crystal")){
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
                if(style.equals("katana")||style.equals("fruitknife")){g.fill(-half,-5,half,9,0xff202127);g.fill(-half-3,-8,half+3,-4,color);for(int j=-3;j<8;j+=4)g.fill(-half,j,half,j+1,style.equals("katana")?0xff72737d:color);}
            }
            pose.popMatrix();
        }
    }
}
