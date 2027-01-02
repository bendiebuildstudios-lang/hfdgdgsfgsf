package uk.bendiebuildstudios.partygames;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.item.ItemDisplayContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

/** Draws map geometry, minigame visuals, and local player-finding markers in the world render pass. */
public final class PartyGamesWorldRenderer {
    private static final String[] WOOL = {"red","blue","green","yellow","purple","cyan","orange","pink","lime","magenta","light_blue","light_gray","gray","brown","black","white"};
    private static final int FULL_BRIGHT = 15728880;
    private static volatile String findPlayerTarget = "";
    private static volatile boolean findPlayerLineEnabled = false;
    public static void setFindPlayerTarget(String name) {
        findPlayerTarget = name == null ? "" : name.trim();
        findPlayerLineEnabled = false;
    }
    public static void setFindPlayerLineEnabled(boolean enabled) {
        findPlayerLineEnabled = enabled && !findPlayerTarget.isEmpty();
    }
    public static boolean toggleFindPlayerLine() {
        findPlayerLineEnabled = !findPlayerLineEnabled && !findPlayerTarget.isEmpty();
        return findPlayerLineEnabled;
    }
    private static boolean hasFindPlayerTarget() { return !findPlayerTarget.isEmpty(); }
    private static boolean hasFindPlayerLine() { return hasFindPlayerTarget() && findPlayerLineEnabled; }

    private PartyGamesWorldRenderer() {}

    public static void register() {
        // Submit while vanilla is still collecting this frame's features.
        // AFTER_SOLID_FEATURES is after prepareFrame/executeSolid in 26.2; submitting
        // there can retain the prior camera transform until the following frame.
        LevelRenderEvents.COLLECT_SUBMITS.register(PartyGamesWorldRenderer::render);
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(client->BingoCardTables.tick());
        LevelExtractionEvents.END_EXTRACTION.register(context -> {
            extractWinner(context.levelState());extractCaller(context.levelState());GameLaunchers.extract(context.levelState());
            extractTablePets(context.levelState());
            extractHungerBots(context.levelState());extractHungerGhosts(context.levelState());extractHideSeekBots(context.levelState());extractMystery(context.levelState());extractMemoryBots(context.levelState());extractBuildBattleNpc(context.levelState());MemoryBuilderShow.extract(context.levelState(),MemoryBuilders.guardianView());PartyParade.extract(context.levelState());PartyStageShow.extract(context.levelState());PartyToyMania.extract(context.levelState());
        });
    }

    private static void render(LevelRenderContext context) {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null) return;

        boolean activeGame=PartyMinigameState.active();
        boolean amongUs=activeGame&&PartyMinigameState.game()==PartyMinigameState.Game.AMONG_US;
        boolean hotPotato=activeGame&&PartyMinigameState.game()==PartyMinigameState.Game.HOT_POTATO;
        boolean editing=!activeGame&&(PartyMapEditor.beacons()||PartyMapEditor.recording());
        boolean amongUsPreview=editing&&"amongus".equals(PartyMapEditor.activeGameMode());
        boolean bingoCaller=PartyBingoNpc.visible();
        var tableCards=BingoCardTables.displays();
        boolean bingoHolograms=BingoHologramManager.previewing()||(PartyGamesGameState.active&&!PartyGamesGameState.called.isEmpty()&&(BingoHologramManager.currentPosition()!=null||BingoHologramManager.historyPosition()!=null));
        boolean disneySnowWoman=PartyDisneySnowWoman.visible();
        boolean bingoHallRoute=BingoHallManager.waypointTracking();
        boolean hungerGamesRoute=HungerGamesMapManager.routeEnabled()&&(!activeGame||PartyMinigameState.game()==PartyMinigameState.Game.HUNGER_GAMES);
        boolean previewPads = PartyMinigameState.previewHungerPads();
        boolean hungerChests=HungerGamesMapManager.markersVisible()&&!PartyMinigameState.hungerTraining();
        boolean hungerCountdown=HungerGamesMapManager.countdownPreview()||!PartyMinigameState.hungerCountdownLabel().isBlank();
        boolean characterGlow=PartyCharactersTracker.hasCharacterGlowTargets();
        List<PartyMapEditor.Point> area=editing?PartyMapEditor.activeArea():List.of();
        if(!PartyMapEditor.lightsTest()&&!PartyMystery.playing()&&!previewPads&&!editing&&!amongUs&&!hotPotato&&!bingoCaller&&tableCards.isEmpty()&&!bingoHolograms&&!disneySnowWoman&&!bingoHallRoute&&!hungerGamesRoute&&!hungerChests&&!hungerCountdown&&!hasFindPlayerTarget()&&!characterGlow
            && !BuildBattle.visible() && !MemoryBuilders.visible() && !PartyHangmanDisplay.visible() && !PartyParade.visible() && !PartyNightShowSetup.visible() && !ShowSchedule.visible() && !PartyNightShow.visible() && !PartyRhythmRide.visible() && !PartyToyMania.visible() && !PartyFloorLava.visible() && !PartyMemoryFour.visible() && !PartyStageShow.visible() && !BendieFireworkLauncher.visible() && !TowerSurveyEditor.visible() && !PartyRideRecorder.visible() && !PartySmallWorld.visible() && !(activeGame&&PartyMinigameState.game()==PartyMinigameState.Game.HUNGER_GAMES))return;

        // Use the same extracted camera position as vanilla entity/block-entity submits.
        // The render pass already applies view rotation and projection (including view bob).
        // Subtract only this frame's camera position; never apply camera rotation/bob a second time.
        var cameraState = context.levelState().cameraRenderState;
        if (cameraState == null || cameraState.pos == null) return;
        Vec3 camera = cameraState.pos;
        // Keep an independent stack instead of depending on or mutating Fabric's shared stack.
        PoseStack poseStack = new PoseStack();
        poseStack.pushPose();
        poseStack.translate(-camera.x, -camera.y, -camera.z);
        if (editing && !area.isEmpty())
            drawNearbyFloorHolograms(context, poseStack, client, area);
        if(MemoryBuilders.visible())drawMemoryBuilders(context,poseStack);
        if(BuildBattle.visible())drawBuildBattle(context,poseStack);
        if(PartyHangmanDisplay.visible())PartyHangmanDisplay.render(context,poseStack);
        if(PartyParade.visible())PartyParade.render(context,poseStack);
        if(PartyNightShowSetup.visible())PartyNightShowSetup.render(context,poseStack);
        if(ShowSchedule.visible())ShowSchedule.render(context,poseStack);
        if(PartyNightShow.visible())PartyNightShow.render(context,poseStack);
        if(PartyRhythmRide.visible())PartyRhythmRide.render(context,poseStack);
        if(PartyToyMania.visible())PartyToyMania.render(context,poseStack);
        if(PartyFloorLava.visible())PartyFloorLava.render(context,poseStack);
        if(PartyMemoryFour.visible())PartyMemoryFour.render(context,poseStack);
        if(PartyStageShow.visible())PartyStageShow.render(context,poseStack);
        if(BendieFireworkLauncher.visible())BendieFireworkLauncher.render(context,poseStack);
        if(TowerSurveyEditor.visible())TowerSurveyEditor.render(context,poseStack);
        if(PartyRideRecorder.visible())PartyRideRecorder.render(context,poseStack);
        if(PartySmallWorld.visible())PartySmallWorld.render(context,poseStack);
        if(PartyMystery.playing())drawMystery(context,poseStack,client);
        if (amongUs) drawAmongUsPlayers(context, poseStack, client);
        if (amongUs || amongUsPreview || PartyMapEditor.lightsTest())drawAmongUsMapProps(context,poseStack);
        var panel=PartyMinigameState.darkPanel();
        if(panel!=null&&client.player!=null&&!PartyMinigameState.localLightsBlindness()){
            // Participants with their normal vision see the same absolute world route.
            // Blinded participants receive its perspective over the opaque blackout HUD.
            List<Vec3> route=AmongBlackoutRoute.route(client,panel);
            context.submitNodeCollector().submitCustomGeometry(poseStack,RenderTypes.lines(),(pose,out)->{
                for(int i=1;i<Math.min(route.size(),91);i++){
                    Vec3 start=route.get(i-1),end=route.get(i),d=end.subtract(start);
                    if(d.lengthSqr()<1e-8)continue;d=d.normalize();
                    for(Vec3 v:List.of(start,end))out.addVertex(pose,(float)v.x,(float)v.y,(float)v.z)
                        .setColor(255,222,70,255).setNormal(pose,(float)d.x,(float)d.y,(float)d.z).setLineWidth(5f);
                }
            });
        }
        if (hotPotato) drawFloatingPotato(context, poseStack, client);
        if (bingoHolograms) drawBingoHolograms(context,poseStack);
        for(var tableCard:tableCards)drawTableCard(context,poseStack,tableCard);
        if (disneySnowWoman) drawDisneySnowWoman(context, poseStack);
        if (bingoHallRoute) drawBingoHallRoute(context, poseStack, client);
        if (hungerGamesRoute) drawHungerGamesRoute(context,poseStack,client);
        if (hungerChests) drawHungerGamesChests(context,poseStack,client);
        if(hungerCountdown)drawHungerCountdown(context,poseStack);
        if (previewPads || (activeGame && PartyMinigameState.game() == PartyMinigameState.Game.HUNGER_GAMES
                && PartyMinigameState.hungerCountdownSeconds() > 0)) {
            var pads = (previewPads ? HungerGamesMapManager.previewArena() : HungerGamesMapManager.activeArena()).spawns();
            BlockPos standing = client.player.blockPosition();
            BlockPos nearest = null;
            double best = Double.POSITIVE_INFINITY;
            if (!pads.contains(standing)) {
                var occupied = new java.util.HashSet<BlockPos>();
                var rosterNames = new java.util.HashSet<String>();
                for (var member : PartyMinigameState.players()) rosterNames.add(member.name);
                for (var p : client.level.players())
                    if (rosterNames.contains(p.getName().getString())) occupied.add(p.blockPosition());
                for (var pad : pads) {
                    if (occupied.contains(pad)) continue;
                    double distance = client.player.distanceToSqr(pad.getX()+.5,pad.getY(),pad.getZ()+.5);
                    if (distance < best) { nearest = pad; best = distance; }
                }
            }
            final BlockPos destination = nearest;
            final Vec3 playerGuideOrigin=client.player.getEyePosition(1f).add(0,-.30,0);
            final double px=playerGuideOrigin.x,py=playerGuideOrigin.y,pz=playerGuideOrigin.z;
            int alpha = 175 + (int)(65 * Math.sin(client.level.getGameTime() * .18));
            context.submitNodeCollector().submitCustomGeometry(poseStack,
                RenderTypes.entityTranslucent(Identifier.fromNamespaceAndPath("minecraft","textures/block/white_wool.png")), (pose,out) -> {
                    for (BlockPos pad : pads) {
                        double x = pad.getX(), y = pad.getY() + .06, z = pad.getZ();
                        floorQuad(out,pose,x,y,z,x+1,y,z+1,35,255,130,alpha);
                        // Keep a raised luminous border visible above slabs and around the player's feet.
                        for (double lift : new double[]{.04, .54}) {
                            double top = y + lift;
                            for (double offset : new double[]{0, .91}) {
                                floorQuad(out,pose,x+offset,top,z,x+offset+.09,top,z+1,100,255,145,245);
                                floorQuad(out,pose,x,top,z+offset,x+1,top,z+offset+.09,100,255,145,245);
                            }
                        }
                        if (!pad.equals(standing)) podiumBeacon(out,pose,x+.5,y,z+.5,alpha);
                        if (pad.equals(destination)) {
                            double dx=x+.5-px, dy=y-py, dz=z+.5-pz;
                            int steps=Math.max(1,Math.min(80,(int)Math.ceil(Math.sqrt(dx*dx+dy*dy+dz*dz)*2)));
                            for(int step=1;step<=steps;step++){
                                double t=(double)step/steps;
                                double tx=px+t*dx, ty=py+t*dy, tz=pz+t*dz;
                                floorQuad(out,pose,tx-.09,ty,tz-.09,tx+.09,ty,tz+.09,100,255,145,245);
                            }
                        }
                        floorQuad(out,pose,x+.16,y+.01,z+.16,x+.84,y,z+.84,255,230,55,235);
                    }
                });
        }
        if(PartyMinigameState.hungerTraining())drawTrainingMannequin(context,poseStack);
        if(PartyMinigameState.active()&&PartyMinigameState.game()==PartyMinigameState.Game.HUNGER_GAMES){
            drawHungerGroundLoot(context,poseStack,client);
            drawHungerProjectiles(context,poseStack,client);
            drawHungerVitals(context,poseStack,client,camera);
        }
        // Player finding is rendered by Minecraft's native entity glow on the
        // actual player model; do not draw a separate wireframe ESP box.
        if (hasFindPlayerLine()) drawFindPlayerLine(context, poseStack, client);
        poseStack.popPose();
    }


    /** Draw a stable glowing breadcrumb trail from the saved /warp landing to the hall. */
    private static void drawBingoHallRoute(LevelRenderContext context, PoseStack poseStack, Minecraft client) {
        BingoHallManager.Point start = BingoHallManager.activeWarpPoint();
        BingoHallManager.Point end = BingoHallManager.activeWaypoint();
        if (start == null || end == null || client.player == null) return;
        double dx = end.x() - start.x(), dz = end.z() - start.z();
        double distance = Math.sqrt(dx * dx + dz * dz);
        int steps = Math.max(1, (int)Math.ceil(distance / 1.5D));
        context.submitNodeCollector().submitCustomGeometry(poseStack,
            RenderTypes.entityTranslucent(Identifier.fromNamespaceAndPath("minecraft", "textures/block/white_wool.png")),
            (pose, out) -> {
                for (int i = 0; i <= steps; i++) {
                    double t = i / (double)steps;
                    double x = start.x() + dx * t + 0.5D;
                    double z = start.z() + dz * t + 0.5D;
                    double y = start.y() + (end.y() - start.y()) * t + 0.035D;
                    floorQuad(out, pose, x - 0.28D, y, z - 0.28D, x + 0.28D, y, z + 0.28D,
                        55, 245, 125, 210);
                }
                double x = end.x() + 0.5D, y = end.y() + 0.05D, z = end.z() + 0.5D;
                floorQuad(out, pose, x - 0.48D, y, z - 0.48D, x + 0.48D, y, z + 0.48D,
                    255, 220, 65, 245);
            });
    }

    /**
     * Submits the actual baked block model for each recorded floor position.
     * Minecraft 26.2 uses BlockModelResolver and BlockModelRenderState for this.
     */
    /** Render only nearby individual green floor tiles; warn red on an unclaimed tile underfoot. */
    private static void drawNearbyFloorHolograms(LevelRenderContext context, PoseStack poseStack,
                                                  Minecraft client, List<PartyMapEditor.Point> area) {
        if (client.player == null) return;
        int px = client.player.blockPosition().getX(), pz = client.player.blockPosition().getZ();
        Set<Long> occupied = new HashSet<>();
        for (PartyMapEditor.Point point : area) occupied.add(column(point.x(), point.z()));
        Identifier texture = Identifier.fromNamespaceAndPath("minecraft", "textures/block/white_wool.png");
        context.submitNodeCollector().submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(texture), (pose, out) -> {
            for (PartyMapEditor.Point point : area) {
                if (Math.abs(point.x() - px) > 50 || Math.abs(point.z() - pz) > 50) continue;
                // Map points store the floor block position (one block below the player's feet).
                // Put the translucent paint just above that block's top face, not inside the player's body.
                double x=point.x(), y=point.y()+1.015, z=point.z();
                floorQuad(out,pose,x,y,z,x+1,y,z+1,35,255,75,115);
            }
            if (!occupied.contains(column(px,pz))) {
                // The warning tile is also a floor overlay: align it with the player's foot plane.
                double x=px,y=client.player.getY()+0.015,z=pz;
                floorQuad(out,pose,x,y,z,x+1,y,z+1,255,45,45,165);
            }
        });
    }
    private static void podiumBeacon(VertexConsumer out, PoseStack.Pose pose, double x, double y, double z, int alpha) {
        for (int side = 0; side < 8; side++) {
            double angle = side * Math.PI / 4;
            double next = (side + 1) * Math.PI / 4;
            for (int corner = 0; corner < 4; corner++) {
                double a = corner < 2 ? angle : next;
                boolean top = corner == 1 || corner == 2;
                double radius = top ? .08 : .32;
                float dx = (float)Math.cos(a), dz = (float)Math.sin(a);
                out.addVertex(pose, (float)(x + radius * dx), (float)(y + (top ? 3.5 : 0)), (float)(z + radius * dz))
                    .setColor(55,255,125,top ? 28 : alpha).setUv(corner < 2 ? 0 : 1, top ? 0 : 1)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose,dx,0,dz);
            }
        }
    }

    private static void floorQuad(VertexConsumer out, PoseStack.Pose pose, double x1,double y,double z1,
                                  double x2,double y2,double z2,int r,int g,int b,int a) {
        out.addVertex(pose,(float)x1,(float)y,(float)z1).setColor(r,g,b,a).setUv(0,0)
            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose,0,1,0);
        out.addVertex(pose,(float)x1,(float)y,(float)z2).setColor(r,g,b,a).setUv(0,1)
            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose,0,1,0);
        out.addVertex(pose,(float)x2,(float)y2,(float)z2).setColor(r,g,b,a).setUv(1,1)
            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose,0,1,0);
        out.addVertex(pose,(float)x2,(float)y2,(float)z1).setColor(r,g,b,a).setUv(1,0)
            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose,0,1,0);
    }

    private static long column(int x, int z) {
        return ((long) x << 32) ^ (z & 0xffffffffL);
    }

    private static void edge(VertexConsumer out, PoseStack.Pose pose,
                             double x1, double z1, double x2, double z2,
                             double bottom, double top) {
        line(out, pose, x1, bottom, z1, x1, top, z1);
        line(out, pose, x2, bottom, z2, x2, top, z2);
        line(out, pose, x1, bottom, z1, x2, bottom, z2);
        line(out, pose, x1, top, z1, x2, top, z2);
    }

    private static void line(VertexConsumer out, PoseStack.Pose pose,
                             double x1, double y1, double z1,
                             double x2, double y2, double z2) {
        out.addVertex(pose, (float) x1, (float) y1, (float) z1)
            .setColor(20, 255, 55, 255).setNormal(pose, 0.0f, 1.0f, 0.0f).setLineWidth(3.0f);
        out.addVertex(pose, (float) x2, (float) y2, (float) z2)
            .setColor(20, 255, 55, 255).setNormal(pose, 0.0f, 1.0f, 0.0f).setLineWidth(3.0f);
    }

    /** Client-only route from the saved warp landing to the Hunger Games starting podium. */
    private static void drawHungerGamesRoute(LevelRenderContext context,PoseStack poseStack,Minecraft client){
        HungerGamesMapManager.Arena arena=HungerGamesMapManager.activeArena();
        BlockPos start=arena.warpPoint(),end=arena.startPoint();
        if(start==null||end==null||client.player==null)return;
        double dx=end.getX()-start.getX(),dz=end.getZ()-start.getZ();
        int steps=Math.max(1,(int)Math.ceil(Math.sqrt(dx*dx+dz*dz)/1.5D));
        context.submitNodeCollector().submitCustomGeometry(poseStack,
            RenderTypes.entityTranslucent(Identifier.fromNamespaceAndPath("minecraft","textures/block/white_wool.png")),(pose,out)->{
                for(int i=0;i<=steps;i++){double t=i/(double)steps;double x=start.getX()+dx*t+0.5,z=start.getZ()+dz*t+0.5,y=start.getY()+(end.getY()-start.getY())*t+0.04;
                    floorQuad(out,pose,x-0.26,y,z-0.26,x+0.26,y,z+0.26,55,245,125,210);}
                double x=end.getX()+0.5,y=end.getY()+0.05,z=end.getZ()+0.5;
                floorQuad(out,pose,x-0.48,y,z-0.48,x+0.48,y,z+0.48,255,220,65,245);
            });
    }
    /** Submit a genuine vanilla player model to the level's normal entity render pass.
     * The NPC is never inserted into the server or even the local entity list. */
    private static net.minecraft.client.player.RemotePlayer winnerNpc;
    private static String winnerNpcName = "";
    private static net.minecraft.client.multiplayer.ClientLevel winnerNpcLevel;
    private static void extractWinner(net.minecraft.client.renderer.state.level.LevelRenderState levelState) {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null || PartyMinigameState.active() ||
                PartyMinigameState.game() != PartyMinigameState.Game.HUNGER_GAMES) {
            winnerNpc = null;
            return;
        }
        BlockPos podium = HungerGamesMapManager.activeArena().podium();
        var champ = PartyMinigameState.players().stream()
            .filter(p -> PartyMinigameState.winner().startsWith(p.name+" WINS")).findFirst().orElse(null);
        if (podium == null || champ == null || client.player == null ||
            client.player.distanceToSqr(podium.getX()+0.5, podium.getY(), podium.getZ()+0.5) > 4096) return;
        if (winnerNpc == null || winnerNpcLevel != client.level || !winnerNpcName.equals(champ.name)) {
            var profile = client.level.players().stream().filter(p -> p.getGameProfile().name().equalsIgnoreCase(champ.name))
                .map(p -> p.getGameProfile()).findFirst().orElse(null);
            if (profile == null && client.getConnection()!=null)
                profile = client.getConnection().getOnlinePlayers().stream().filter(info->info.getProfile().name().equalsIgnoreCase(champ.name))
                    .map(info->info.getProfile()).findFirst().orElse(null);
            if (profile == null) profile = new com.mojang.authlib.GameProfile(
                java.util.UUID.nameUUIDFromBytes(("OfflinePlayer:"+champ.name).getBytes(java.nio.charset.StandardCharsets.UTF_8)), champ.name);
            winnerNpc = new PartySkinPlayer(client.level, profile);
            winnerNpc.setId(-79001);
            winnerNpcLevel = client.level;
            winnerNpcName = champ.name;
        }
        double x=podium.getX()+0.5, y=podium.getY(), z=podium.getZ()+0.5;
        winnerNpc.setPos(x,y,z);
        float yaw=(float)(Math.atan2(-(client.player.getX()-x),client.player.getZ()-z)*180/Math.PI);
        winnerNpc.setYRot(yaw);
        winnerNpc.setYHeadRot(yaw+(float)Math.sin(System.currentTimeMillis()/500.0)*12);
        winnerNpc.yBodyRot=yaw;
        var state=client.getEntityRenderDispatcher().extractEntity(winnerNpc,1.0f);
        state.x=x; state.y=y; state.z=z;
        state.lightCoords=FULL_BRIGHT;
        state.nameTag=net.minecraft.network.chat.Component.literal(champ.name+" • "+champ.eliminations+" KILLS").withColor(0xFFD84D);
        state.nameTagAttachment=new Vec3(0,2.4,0);
        levelState.entityRenderStates.add(state);
    }

    private static final java.util.Map<String,PartySkinPlayer> HIDE_SEEK_BOTS=new java.util.HashMap<>();
    private static Object hideSeekBotLevel;
    private static int hideSeekBotId=-87000;
    /** Add only client render states, never actual entities to the world. */
    private static void extractHideSeekBots(net.minecraft.client.renderer.state.level.LevelRenderState state){
        var c=Minecraft.getInstance();
        if(hideSeekBotLevel!=c.level){HIDE_SEEK_BOTS.clear();hideSeekBotLevel=c.level;hideSeekBotId=-87000;}
        if(c.level==null||!PartyMinigameState.active()||PartyMinigameState.game()!=PartyMinigameState.Game.HIDE_AND_SEEK||!PartyMinigameState.soloTest()){
            HIDE_SEEK_BOTS.clear();return;
        }
        var alive=new HashSet<String>();
        for(var p:PartyMinigameState.players()){
            if(!p.alive||!p.botPositionSet||!p.id.startsWith("practice-bot"))continue;
            alive.add(p.id);
            if(c.player!=null&&c.player.distanceToSqr(p.botX,p.botY,p.botZ)>16384)continue;
            var npc=HIDE_SEEK_BOTS.computeIfAbsent(p.id,id->{
                var profile=new com.mojang.authlib.GameProfile(UUID.nameUUIDFromBytes(("hide-seek:"+id).getBytes(java.nio.charset.StandardCharsets.UTF_8)),p.name.replace(" ","_"));
                var model=new PartySkinPlayer(c.level,profile);model.setId(hideSeekBotId--);
                float yaw=Math.floorMod(id.hashCode(),360);
                model.setYRot(yaw);model.setYHeadRot(yaw);model.yBodyRot=yaw;
                return model;
            });
            npc.setPos(p.botX,p.botY,p.botZ);
            var render=c.getEntityRenderDispatcher().extractEntity(npc,1f);
            render.x=p.botX;render.y=p.botY;render.z=p.botZ;render.lightCoords=FULL_BRIGHT;
            // Do not expose a nametag through walls; the seeker must see the model.
            render.nameTag=null;
            state.entityRenderStates.add(render);
        }
        HIDE_SEEK_BOTS.keySet().retainAll(alive);
    }

    /** Ghost proxies are extracted only on fully eliminated viewers. Real participants remain hidden for all viewers. */
    private static void extractHungerGhosts(net.minecraft.client.renderer.state.level.LevelRenderState state){
        var c=Minecraft.getInstance();if(c.level==null||!PartyMinigameState.hungerSpectating())return;
        for(var p:PartyMinigameState.players()){
            if(!PartyMinigameState.hungerGhostVisible(p))continue;
            var entity=PartyMinigameState.matchEntity(p);if(entity==null||c.player==null||c.player.distanceToSqr(entity)>16384)continue;
            // Never add this proxy to the actual world or change the real player's abilities/gamemode.
            // Vanilla draws an invisible living entity translucently when the viewer is allowed to see it.
            var ghost=new PartySkinPlayer(c.level,entity.getGameProfile()){
                @Override public boolean isInvisibleTo(net.minecraft.world.entity.player.Player viewer){return false;}
            };
            ghost.setInvisible(true);
            ghost.setPos(entity.getX(),entity.getY(),entity.getZ());ghost.setId(-94000-Math.abs(p.id.hashCode()%10000));
            ghost.setYRot(entity.getYRot());ghost.setYHeadRot(entity.getYRot());ghost.yBodyRot=entity.getYRot();
            var render=c.getEntityRenderDispatcher().extractEntity(ghost,1f);
            render.x=entity.getX();render.y=entity.getY();render.z=entity.getZ();render.lightCoords=FULL_BRIGHT;
            render.nameTag=net.minecraft.network.chat.Component.literal("GHOST • "+p.name).withColor(0x80E7FF);
            render.nameTagAttachment=new Vec3(0,2.3,0);state.entityRenderStates.add(render);
        }
    }
    private static void extractHungerBots(net.minecraft.client.renderer.state.level.LevelRenderState state){
        var c=Minecraft.getInstance();
        if(c.level==null)return;
        if(HungerGamesMapManager.previewPracticeBots()){
            for(var bot:ArenaPracticeBots.roster(PartyMinigameState.Game.HUNGER_GAMES)){
                var pos=HungerGamesMapManager.botSpawn(bot.slot());if(pos==null)continue;
                var bodySkin=PartyLobbySkins.skin(new PartyServerLobby.Member(bot.name(),null,false,false));
                var npc=new PartySkinPlayer(c.level,new com.mojang.authlib.GameProfile(
                    java.util.UUID.nameUUIDFromBytes(("hg-preview:"+bot.slot()).getBytes(java.nio.charset.StandardCharsets.UTF_8)),bot.name())){
                    @Override public net.minecraft.world.entity.player.PlayerSkin getSkin(){return bodySkin;}
                };
                npc.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);npc.setId(-78200-bot.slot());
                var render=c.getEntityRenderDispatcher().extractEntity(npc,1f);
                render.x=pos.getX()+.5;render.y=pos.getY();render.z=pos.getZ()+.5;render.lightCoords=FULL_BRIGHT;
                render.nameTag=net.minecraft.network.chat.Component.literal(bot.name());render.nameTagAttachment=new Vec3(0,2.3,0);state.entityRenderStates.add(render);
            }
            return;
        }
        if(!PartyMinigameState.active()||PartyMinigameState.game()!=PartyMinigameState.Game.HUNGER_GAMES||PartyMinigameState.hungerTraining())return;
        var hungerRoster=PartyMinigameState.hungerLobbyMembers();
        for(var p:PartyMinigameState.players())if(p.alive&&(p.botPositionSet||p.hungerKnocked)){
            var entity=PartyMinigameState.matchEntity(p);
            if(!p.botPositionSet&&entity==null)continue;
            var profile=entity==null?new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes(p.id.getBytes(java.nio.charset.StandardCharsets.UTF_8)),p.name.replace(" ","_")):entity.getGameProfile();
            var skinMember=hungerRoster.stream().filter(m->m.name().equalsIgnoreCase(p.name)).findFirst().orElse(new PartyServerLobby.Member(p.name,null,false,false));
            var bodySkin=PartyLobbySkins.skin(skinMember);
            var npc=new PartySkinPlayer(c.level,profile){
                @Override public net.minecraft.world.entity.player.PlayerSkin getSkin(){return bodySkin;}
            };
            double x=p.botPositionSet?p.botX:entity.getX(),y=p.botPositionSet?p.botY:entity.getY(),z=p.botPositionSet?p.botZ:entity.getZ();
            if(entity!=null){npc.setYRot(entity.getYRot());npc.setYHeadRot(entity.getYRot());npc.yBodyRot=entity.getYRot();}
            npc.setPos(x,y,z);npc.setId(-78000-Math.abs(p.id.hashCode()%1000));
            npc.setPose(p.hungerKnocked?net.minecraft.world.entity.Pose.SLEEPING:net.minecraft.world.entity.Pose.STANDING);
            var render=c.getEntityRenderDispatcher().extractEntity(npc,1f);
            render.x=x;render.y=y+(p.hungerKnocked?.18:0);render.z=z;render.lightCoords=FULL_BRIGHT;
            render.nameTag=net.minecraft.network.chat.Component.literal(p.hungerKnocked?"§6DOWNED • "+p.name:p.name);
            render.nameTagAttachment=new Vec3(0,p.hungerKnocked?1.35:2.3,0);state.entityRenderStates.add(render);
        }
    }
    private static void drawTrainingMannequin(LevelRenderContext context,PoseStack poseStack){
        for(var p:PartyMinigameState.players())if(p.botPositionSet){
            poseStack.pushPose();poseStack.translate(p.botX,p.botY,p.botZ);
            var wood=Identifier.fromNamespaceAndPath("minecraft","textures/block/stripped_oak_log.png");
            context.submitNodeCollector().submitCustomGeometry(poseStack,RenderTypes.entitySolid(wood),(pose,out)->{
                box(out,pose,-.36f,0,-.29f,.36f,.10f,.29f);
                box(out,pose,-.07f,.10f,-.07f,.07f,.86f,.07f);
                box(out,pose,-.29f,.82f,-.18f,.29f,1.42f,.18f);
                box(out,pose,-.22f,1.47f,-.19f,.22f,1.90f,.19f);
                box(out,pose,-.50f,.91f,-.10f,-.31f,1.39f,.10f);
                box(out,pose,.31f,.91f,-.10f,.50f,1.39f,.10f);
            });
            var target=Identifier.fromNamespaceAndPath("minecraft","textures/block/"+(p.damageFlashTicks>0?"red_wool":"orange_wool")+".png");
            context.submitNodeCollector().submitCustomGeometry(poseStack,RenderTypes.entitySolid(target),(pose,out)->{
                box(out,pose,-.18f,.96f,-.201f,.18f,1.29f,.201f);
            });
            var mc=Minecraft.getInstance();var model=HungerArsenal.roundModel(p.item);
            if(mc.level!=null&&model!=null&&model.type()==HungerArsenal.Type.GUN){
                var state=new ItemStackRenderState();
                mc.getItemModelResolver().updateForTopItem(state,model.preview(),ItemDisplayContext.FIXED,mc.level,null,0);
                poseStack.pushPose();poseStack.translate(.39,1.19,-.15);HungerModelFits.applyGun(poseStack,model.id());poseStack.scale(.65f,.65f,.65f);
                state.submit(poseStack,context.submitNodeCollector(),FULL_BRIGHT,OverlayTexture.NO_OVERLAY,0);poseStack.popPose();
            }
            poseStack.popPose();
        }
    }
    /** Depth-tested, camera-facing health/shield bars and floating damage digits. */
    private static void drawHungerVitals(LevelRenderContext context,PoseStack stack,Minecraft client,Vec3 camera){
        if(client.player==null)return;
        String local=PartyMinigameState.localPlayerId();
        for(var p:PartyMinigameState.players()){
            if(p.id.equals(local))continue;
            Vec3 pos=null;
            if(p.botPositionSet)pos=new Vec3(p.botX,p.botY,p.botZ);
            else{
                var entity=client.level.players().stream().filter(e->e.getName().getString().equalsIgnoreCase(p.name)).findFirst().orElse(null);
                if(entity!=null)pos=entity.position();
            }
            if(p.alive&&pos!=null&&pos.distanceToSqr(camera)<4096){
                int health=Math.max(0,Math.min(20,p.health)),shield=Math.max(0,Math.min(20,p.shield));
                Vec3 anchor=pos.add(0,p.hungerKnocked?1.05:2.50,0);
                faceCamera(stack,anchor,camera);
                context.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entityTranslucent(Identifier.fromNamespaceAndPath("minecraft","textures/block/white_wool.png")),(pose,out)->{
                    vitalsRect(out,pose,-.52f,-.13f,.52f,.13f,15,20,30,225);
                    vitalsRect(out,pose,-.48f,-.10f,.48f,-.015f,35,55,45,255);
                    vitalsRect(out,pose,-.48f,.015f,.48f,.10f,30,45,75,255);
                    if(p.hungerKnocked){
                        if(p.hungerBleedTicks>0)vitalsRect(out,pose,-.48f,-.10f,-.48f+.96f*p.hungerBleedTicks/HungerReviveRules.BLEED_TICKS,-.015f,255,130,58,255);
                        if(p.hungerReviveTicks>0)vitalsRect(out,pose,-.48f,.015f,-.48f+.96f*p.hungerReviveTicks/HungerReviveRules.REVIVE_TICKS,.10f,68,216,244,255);
                    }else{
                        if(health>0)vitalsRect(out,pose,-.48f,-.10f,-.48f+.96f*health/20f,-.015f,72,225,108,255);
                        if(shield>0)vitalsRect(out,pose,-.48f,.015f,-.48f+.96f*shield/20f,.10f,65,166,255,255);
                    }
                });
                stack.popPose();
            }
            if(p.hitSerial>0&&p.damageFlashTicks>0&&p.lastDamage>0){
                Vec3 anchor=new Vec3(p.hitX,p.hitY+1.75+(24-p.damageFlashTicks)*.035,p.hitZ);
                if(anchor.distanceToSqr(camera)>4096)continue;
                int hp=p.lastHealthDamage,sp=p.lastShieldDamage,alpha=Math.min(255,Math.max(0,p.damageFlashTicks*36));
                faceCamera(stack,anchor,camera);
                context.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entityTranslucent(Identifier.fromNamespaceAndPath("minecraft","textures/block/white_wool.png")),(pose,out)->{
                    if(sp>0)damageDigits(out,pose,Integer.toString(sp),hp>0?-.25f:0,75,183,255,alpha);
                    if(hp>0)damageDigits(out,pose,Integer.toString(hp),sp>0?.25f:0,255,249,239,alpha);
                });
                stack.popPose();
            }
        }
    }
    private static void faceCamera(PoseStack stack,Vec3 anchor,Vec3 camera){
        double dx=camera.x-anchor.x,dy=camera.y-anchor.y,dz=camera.z-anchor.z;
        stack.pushPose();stack.translate(anchor.x,anchor.y,anchor.z);
        stack.mulPose(Axis.YP.rotationDegrees((float)Math.toDegrees(Math.atan2(dx,dz))));
        stack.mulPose(Axis.XP.rotationDegrees((float)-Math.toDegrees(Math.atan2(dy,Math.hypot(dx,dz)))));
        float scale=(float)Math.max(1,Math.min(2.5,Math.sqrt(anchor.distanceToSqr(camera))/13));
        stack.scale(scale,scale,scale);
    }
    private static void vitalsRect(VertexConsumer out,PoseStack.Pose pose,float x1,float y1,float x2,float y2,int r,int g,int b,int a){
        float z=.002f;
        out.addVertex(pose,x1,y1,z).setColor(r,g,b,a).setUv(0,0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose,0,0,1);
        out.addVertex(pose,x2,y1,z).setColor(r,g,b,a).setUv(1,0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose,0,0,1);
        out.addVertex(pose,x2,y2,z).setColor(r,g,b,a).setUv(1,1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose,0,0,1);
        out.addVertex(pose,x1,y2,z).setColor(r,g,b,a).setUv(0,1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose,0,0,1);
    }
    private static final int[] DIGITS={63,6,91,79,102,109,125,7,127,111};
    private static void damageDigits(VertexConsumer out,PoseStack.Pose pose,String digits,float centre,int r,int g,int b,int a){
        float width=.15f,height=.25f,thick=.027f,gap=.035f;
        float left=centre-(digits.length()*width+(digits.length()-1)*gap)/2;
        for(int i=0;i<digits.length();i++){
            int mask=DIGITS[digits.charAt(i)-'0'];float x=left+i*(width+gap),y=-height/2;
            float[][] seg={{x+thick,y+height-thick,x+width-thick,y+height},{x+width-thick,y+height/2+thick/2,x+width,y+height-thick},{x+width-thick,y+thick,x+width,y+height/2-thick/2},{x+thick,y,x+width-thick,y+thick},{x,y+thick,x+thick,y+height/2-thick/2},{x,y+height/2+thick/2,x+thick,y+height-thick},{x+thick,y+height/2-thick/2,x+width-thick,y+height/2+thick/2}};
            for(int bit=0;bit<7;bit++)if((mask&(1<<bit))!=0){var q=seg[bit];vitalsRect(out,pose,q[0]-.008f,q[1]-.008f,q[2]+.008f,q[3]+.008f,20,24,30,a);}
            for(int bit=0;bit<7;bit++)if((mask&(1<<bit))!=0){var q=seg[bit];vitalsRect(out,pose,q[0],q[1],q[2],q[3],r,g,b,a);}
        }
    }
    private static void drawHungerGroundLoot(LevelRenderContext context,PoseStack pose,Minecraft c){
        for(var drop:HungerGroundLoot.views()){
            var model=HungerArsenal.roundModel(drop.model());if(model==null)continue;
            var displayed=model.preview();if(displayed.isEmpty())continue;
            var pos=drop.renderPosition(0f);
            if(c.player==null||c.player.distanceToSqr(pos.x,pos.y,pos.z)>4096)continue;
            var item=new ItemStackRenderState();
            c.getItemModelResolver().updateForTopItem(item,displayed,ItemDisplayContext.FIXED,c.level,null,0);
            pose.pushPose();pose.translate(pos.x,pos.y,pos.z);
            pose.mulPose(Axis.YP.rotationDegrees(drop.age()*9));
            pose.scale(.38f,.38f,.38f);
            item.submit(pose,context.submitNodeCollector(),FULL_BRIGHT,OverlayTexture.NO_OVERLAY,0);pose.popPose();
        }
    }
    private static void drawHungerProjectiles(LevelRenderContext context,PoseStack pose,Minecraft c){
        for(var shot:PartyMinigameState.hungerProjectiles()){
            var model=HungerArsenal.roundModel(shot.model());if(model==null)continue;
            boolean bullet=model.type()==HungerArsenal.Type.GUN;
            ItemStack displayed=bullet?HungerBulletCosmetic.preview(model.id()):model.preview();
            if(displayed.isEmpty())continue;
            var item=new ItemStackRenderState();
            c.getItemModelResolver().updateForTopItem(item,displayed,ItemDisplayContext.FIXED,c.level,null,0);
            pose.pushPose();pose.translate(shot.pos().x,shot.pos().y,shot.pos().z);
            pose.mulPose(Axis.YP.rotationDegrees(shot.age()*24));if(bullet)HungerModelFits.applyBullet(pose,model.id());float scale=bullet?.24f:.5f;pose.scale(scale,scale,scale);
            item.submit(pose,context.submitNodeCollector(),FULL_BRIGHT,OverlayTexture.NO_OVERLAY,0);pose.popPose();
        }
    }
    /** Resolve the complete held stack through the modern item model pipeline. */
    private static void drawHungerGamesChests(LevelRenderContext context,PoseStack poseStack,Minecraft client){
        if(client.player==null||client.level==null)return;
        HungerGamesMapManager.Arena arena=HungerGamesMapManager.activeArena();
        int total=arena.chests().size()+arena.rareChests().size();
        for(int i=0;i<total;i++){
            if(PartyMinigameState.isHungerChestLooted(i))continue;
            BlockPos pos=HungerGamesMapManager.chestAt(i);
            ItemStack stack=HungerGamesMapManager.chestStack(HungerGamesMapManager.isRareChest(i));
            if(stack.isEmpty())continue;
            if(client.player.distanceToSqr(pos.getX()+0.5,pos.getY(),pos.getZ()+0.5)>4096)continue;
            ItemStackRenderState state=new ItemStackRenderState();
            client.getItemModelResolver().updateForTopItem(state,stack,ItemDisplayContext.FIXED,client.level,null,0);
            poseStack.pushPose();
            poseStack.translate(pos.getX()+0.5,pos.getY()+0.8,pos.getZ()+0.5);
            // FIXED models face +Z: turn the front toward the placing player, preserving exact heading.
            poseStack.mulPose(com.mojang.math.Axis.YP.rotationDegrees(180f-arena.chestYaw().getOrDefault(pos,0f)));
            poseStack.scale(1.8f,1.8f,1.8f);
            state.submit(poseStack,context.submitNodeCollector(),FULL_BRIGHT,OverlayTexture.NO_OVERLAY,0);
            poseStack.popPose();
        }
    }

    /** Render vanilla potato item model above the actual UUID-resolved holder; fallback red outline is independent of native glowing. */
    private static void drawFloatingPotato(LevelRenderContext context, PoseStack poseStack, Minecraft client) {
        var entity=PartyMinigameState.potatoCarrierEntity();
        if(entity==null)return;
        // A first-person camera cannot see the model above its own head. The HUD shows the potato and red border instead.
        if(entity==client.player&&client.options.getCameraType().isFirstPerson())return;
        drawPotatoHolderOutline(context,poseStack,entity);
        float bob=(float)Math.sin(client.level.getGameTime()*.12)*.08f;
        var model=new ItemStackRenderState();
        client.getItemModelResolver().updateForTopItem(model,new ItemStack(net.minecraft.world.item.Items.POTATO),ItemDisplayContext.FIXED,client.level,null,0);
        poseStack.pushPose();
        poseStack.translate(entity.getX(),entity.getY()+2.4+bob,entity.getZ());
        poseStack.mulPose(Axis.YP.rotationDegrees((client.level.getGameTime()*2.5f)%360f));
        poseStack.scale(1.55f,1.55f,1.55f);
        model.submit(poseStack,context.submitNodeCollector(),FULL_BRIGHT,OverlayTexture.NO_OVERLAY,0);
        poseStack.popPose();
    }

    /** Draw an unmistakable, continuous red glow outline around the current potato holder. */
    private static void drawPotatoHolderOutline(LevelRenderContext context, PoseStack poseStack,
                                                net.minecraft.world.entity.player.Player entity) {
        var bounds = entity.getBoundingBox().inflate(0.045);
        double x1 = bounds.minX, x2 = bounds.maxX;
        double y1 = bounds.minY, y2 = bounds.maxY;
        double z1 = bounds.minZ, z2 = bounds.maxZ;
        context.submitNodeCollector().submitCustomGeometry(poseStack, RenderTypes.lines(), (pose, out) -> {
            potatoLine(out, pose, x1,y1,z1,x2,y1,z1); potatoLine(out, pose, x2,y1,z1,x2,y1,z2);
            potatoLine(out, pose, x2,y1,z2,x1,y1,z2); potatoLine(out, pose, x1,y1,z2,x1,y1,z1);
            potatoLine(out, pose, x1,y2,z1,x2,y2,z1); potatoLine(out, pose, x2,y2,z1,x2,y2,z2);
            potatoLine(out, pose, x2,y2,z2,x1,y2,z2); potatoLine(out, pose, x1,y2,z2,x1,y2,z1);
            potatoLine(out, pose, x1,y1,z1,x1,y2,z1); potatoLine(out, pose, x2,y1,z1,x2,y2,z1);
            potatoLine(out, pose, x2,y1,z2,x2,y2,z2); potatoLine(out, pose, x1,y1,z2,x1,y2,z2);
        });
        Identifier glowTexture = Identifier.fromNamespaceAndPath("minecraft", "textures/block/white_wool.png");
        double gx1=x1-0.07, gy1=y1-0.04, gz1=z1-0.07, gx2=x2+0.07, gy2=y2+0.04, gz2=z2+0.07;
        context.submitNodeCollector().submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(glowTexture), (pose, out) -> {
            glowQuad(out,pose,gx1,gy1,gz1,gx2,gy1,gz1,gx2,gy2,gz1,gx1,gy2,gz1,0,0,-1);
            glowQuad(out,pose,gx2,gy1,gz2,gx1,gy1,gz2,gx1,gy2,gz2,gx2,gy2,gz2,0,0,1);
            glowQuad(out,pose,gx1,gy1,gz2,gx1,gy1,gz1,gx1,gy2,gz1,gx1,gy2,gz2,-1,0,0);
            glowQuad(out,pose,gx2,gy1,gz1,gx2,gy1,gz2,gx2,gy2,gz2,gx2,gy2,gz1,1,0,0);
            glowQuad(out,pose,gx1,gy2,gz1,gx2,gy2,gz1,gx2,gy2,gz2,gx1,gy2,gz2,0,1,0);
            glowQuad(out,pose,gx1,gy1,gz2,gx2,gy1,gz2,gx2,gy1,gz1,gx1,gy1,gz1,0,-1,0);
        });
    }

    private static void glowQuad(VertexConsumer out, PoseStack.Pose pose,
                                  double x1,double y1,double z1,double x2,double y2,double z2,
                                  double x3,double y3,double z3,double x4,double y4,double z4,
                                  float nx,float ny,float nz) {
        glowVertex(out,pose,x1,y1,z1,0,0,nx,ny,nz);
        glowVertex(out,pose,x2,y2,z2,1,0,nx,ny,nz);
        glowVertex(out,pose,x3,y3,z3,1,1,nx,ny,nz);
        glowVertex(out,pose,x4,y4,z4,0,1,nx,ny,nz);
    }

    private static void glowVertex(VertexConsumer out, PoseStack.Pose pose,
                                   double x,double y,double z,float u,float v,float nx,float ny,float nz) {
        out.addVertex(pose,(float)x,(float)y,(float)z).setColor(255,35,35,38).setUv(u,v)
            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose,nx,ny,nz);
    }

    private static void potatoLine(VertexConsumer out, PoseStack.Pose pose,
                                   double x1,double y1,double z1,double x2,double y2,double z2) {
        out.addVertex(pose,(float)x1,(float)y1,(float)z1).setColor(255,45,45,255).setNormal(pose,0,1,0).setLineWidth(8.0f);
        out.addVertex(pose,(float)x2,(float)y2,(float)z2).setColor(255,45,45,255).setNormal(pose,0,1,0).setLineWidth(6.0f);
    }

    /** Client-only humanoid stage caller; configured hall skin or vanilla default. */
    private static net.minecraft.world.entity.LivingEntity presenter;
    private static String presenterHall="";
    private record TablePet(String type,int dye,net.minecraft.world.entity.LivingEntity mob){}
    private static final java.util.Map<String,TablePet> TABLE_PETS=new java.util.HashMap<>();
    private static Object tablePetLevel;
    private static net.minecraft.world.entity.LivingEntity createTablePet(BingoCardTables.Display d,String key){
        var c=Minecraft.getInstance();if(c.level==null)return null;
        if(d.pet().equals("wolf")){
            @SuppressWarnings("unchecked")
            var type=(net.minecraft.world.entity.EntityType<net.minecraft.world.entity.animal.wolf.Wolf>)(net.minecraft.world.entity.EntityType<?>)net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE
                .get(Identifier.fromNamespaceAndPath("minecraft","wolf")).orElseThrow().value();
            final int dye=d.dye();
            var wolf=new net.minecraft.world.entity.animal.wolf.Wolf(type,c.level){
                @Override public net.minecraft.world.item.DyeColor getCollarColor(){return net.minecraft.world.item.DyeColor.values()[new int[]{14,3,4,5,6,9,10,11,1,15}[dye]];}
            };wolf.setTame(true,true);return wolf;
        }
        return PartyGamesGameScreen.previewMob(d.pet(),"table_"+key);
    }
    /** Extract isolated pet render states; never spawn, track or tick these models in a server world. */
    private static void extractTablePets(net.minecraft.client.renderer.state.level.LevelRenderState state){
        var c=Minecraft.getInstance();if(c.level!=tablePetLevel){TABLE_PETS.clear();tablePetLevel=c.level;}
        if(c.level==null||c.player==null){TABLE_PETS.clear();return;}
        var visible=new java.util.HashSet<String>();
        int count=0;
        for(var d:BingoCardTables.displays()){
            var t=d.table();
            if(d.pet().isBlank()||d.pet().equals("ender_dragon")||c.player.distanceToSqr(t.x()+.5,t.surface(),t.z()+.5)>256||count>=16)continue;
            String key=d.owner()+"|"+t.x()+"|"+t.y()+"|"+t.z();visible.add(key);count++;
            try{
                var stored=TABLE_PETS.get(key);
                if(stored==null||!stored.type().equals(d.pet())||stored.dye()!=d.dye()){
                    var mob=createTablePet(d,key);if(mob==null)continue;
                    var scale=mob.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.SCALE);
                    if(scale==null)continue; // Never submit a full-size unsupported model.
                    double factor=Math.max(.0625,Math.min(.25,Math.min(.18/Math.max(.01,mob.getBbWidth()),.29/Math.max(.01,mob.getBbHeight()))));
                    scale.setBaseValue(factor);mob.setId(-105000-Math.floorMod(key.hashCode(),50000));
                    stored=new TablePet(d.pet(),d.dye(),mob);TABLE_PETS.put(key,stored);
                }
                var mob=stored.mob();double angle=Math.toRadians(180-t.turning()*90);
                double x=t.x()+.5+.41*Math.cos(angle)-.41*Math.sin(angle),z=t.z()+.5-.41*Math.sin(angle)-.41*Math.cos(angle);
                double y=t.surface()+.022;float yaw=(float)(180-t.turning()*90);
                mob.setPos(x,y,z);mob.setYRot(yaw);mob.yBodyRot=yaw;
                mob.setYHeadRot(yaw+(float)Math.sin(System.currentTimeMillis()*.002)*17);mob.setXRot((float)Math.sin(System.currentTimeMillis()*.003)*5);
                PartyPetHats.setHat(mob,d.hat(),d.pet());
                var render=c.getEntityRenderDispatcher().extractEntity(mob,1f);
                render.x=x;render.y=y;render.z=z;render.lightCoords=FULL_BRIGHT;render.nameTag=null;
                state.entityRenderStates.add(render);
            }catch(RuntimeException ignored){} // A malformed cosmetic must not suppress the card.
        }
        TABLE_PETS.keySet().retainAll(visible);
    }

    private static void extractCaller(net.minecraft.client.renderer.state.level.LevelRenderState state){
        var c=Minecraft.getInstance();
        boolean snow=PartyDisneySnowWoman.visible();
        if(c.level==null||(!snow&&!PartyBingoNpc.visible())){presenter=null;return;}
        String hall=BingoHallManager.activeHallName()+"_"+(snow?"snowwoman_olaf":PartyBingoNpc.gameMode()+"_"+PartyBingoNpc.imageTheme());
        if(presenter==null||presenter.level()!=c.level||!presenterHall.equals(hall)){
            presenterHall=hall;
            presenter=new PartyNpcPet(c.level,snow?"snowwoman_olaf":"caller_"+hall);
            if(presenter instanceof PartyNpcPet)presenter.setId(-79002);
        }
        if(presenter==null)return;
        // Preload an optional user-selected skin while the ingredients assemble, but do not show the caller yet.
        if(snow&&!PartyDisneySnowWoman.assembled()){if(presenter instanceof PartyNpcPet npc)npc.getSkin();return;}
        if(presenter instanceof PartyNpcPet npc)npc.syncCallerHat();
        var walk=PartyBingoNpc.renderPose();
        double x=snow?PartyDisneySnowWoman.callerX():walk.x(),y=snow?PartyDisneySnowWoman.callerY():walk.y(),z=snow?PartyDisneySnowWoman.callerZ():walk.z();
        float yaw=snow?PartyDisneySnowWoman.yaw():walk.yaw();
        presenter.setPos(x,y,z);presenter.setYRot(yaw);presenter.setYHeadRot(yaw);presenter.yBodyRot=yaw;presenter.setXRot(PartyBingoNpc.headPitch());
        if(!snow&&PartyGamesAudio.danceUntil>System.currentTimeMillis()&&PartyBingoNpc.gameMode().equals("image")&&PartyBingoNpc.imageTheme().equals("fortnite")){
            double beat=System.currentTimeMillis()*.012;
            x+=.24*Math.sin(beat);y+=.32*Math.abs(Math.cos(beat));
            presenter.setPos(x,y,z);presenter.yBodyRot=yaw+(float)Math.sin(beat)*55;
            presenter.setXRot(PartyBingoNpc.isSpeaking()?PartyBingoNpc.headPitch():(float)Math.cos(beat*2)*22);
            presenter.attackAnim=(float)(.5+.48*Math.sin(beat*2));
        }else presenter.attackAnim=0;
        var render=c.getEntityRenderDispatcher().extractEntity(presenter,1f);
        if(!snow&&render instanceof net.minecraft.client.renderer.entity.state.LivingEntityRenderState living){
            living.walkAnimationPos=walk.limbPhase();living.walkAnimationSpeed=walk.limbSpeed();
        }
        render.x=x;render.y=y;render.z=z;render.lightCoords=FULL_BRIGHT;render.nameTag=null;state.entityRenderStates.add(render);
    }
    private static void billboard(LevelRenderContext context,PoseStack stack,BingoHologramManager.Position p){
        Vec3 camera=context.levelState().cameraRenderState.pos;
        stack.translate(p.x(),p.y(),p.z());
        // Our textured quads face +Z. Orient them toward the actual camera, not the player's look direction.
        float yaw=(float)Math.toDegrees(Math.atan2(camera.x-p.x(),camera.z-p.z()));
        stack.mulPose(Axis.YP.rotationDegrees(yaw));
    }

    private static Identifier bingoWinnerFace(){
        if(!PartyGamesGameState.active||(!PartyGamesGameState.roundClaimed&&!(PartyGamesGameState.won&&PartyGamesGameState.winTicks>0)))return null;
        var ids=PartyGamesGameState.winnersForStage(PartyGamesGameState.roundStage);
        if(ids.isEmpty())return null;
        var mc=Minecraft.getInstance();String id=ids.get((int)((System.currentTimeMillis()/2500)%ids.size()));
        if(mc.player!=null&&(id.equals(PartyGamesRelayClient.playerId())||id.equals("local")||id.equals("local:"+mc.getUser().getProfileId())))return mc.player.getSkin().body().texturePath();
        for(var p:PartyGamesRelayClient.players())if(p.id().equals(id)){
            UUID uuid=null;try{uuid=UUID.fromString(p.uuid());}catch(RuntimeException ignored){}
            var member=new PartyServerLobby.Member(SharedPartyGame.memberName(p),uuid,p.host(),false);
            return PartyLobbySkins.skin(member).body().texturePath();
        }
        return null;
    }
    private static void hologramRect(VertexConsumer out,PoseStack.Pose pose,float x,float y,float w,float h,float z,int r,int g,int b,int alpha,float u1,float v1,float u2,float v2){
        out.addVertex(pose,x,y,z).setColor(r,g,b,alpha).setUv(u1,v2).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose,0,0,1);
        out.addVertex(pose,x+w,y,z).setColor(r,g,b,alpha).setUv(u2,v2).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose,0,0,1);
        out.addVertex(pose,x+w,y+h,z).setColor(r,g,b,alpha).setUv(u2,v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose,0,0,1);
        out.addVertex(pose,x,y+h,z).setColor(r,g,b,alpha).setUv(u1,v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose,0,0,1);
    }
    private static void holoPixel(VertexConsumer out,PoseStack.Pose pose,float x,float y,float w,float h,int r,int g,int b){
        hologramRect(out,pose,x,y,w,h,0,r,g,b,255,0,0,1,1);
    }
    private static void holoNumber(VertexConsumer out,PoseStack.Pose pose,int value,float center,float pixel,int r,int g,int b){
        String digits=Integer.toString(Math.max(0,value));
        float left=center-(digits.length()*4-1)*pixel/2f;
        for(int d=0;d<digits.length();d++){
            String bitmap=tableGlyph(digits.charAt(d));
            for(int row=0;row<5;row++)for(int col=0;col<3;col++)if(bitmap.charAt(row*3+col)=='1'){
                float x=left+(d*4+col)*pixel,y=(4-row)*pixel;
                holoPixel(out,pose,x,y,pixel,pixel,r,g,b);
            }
        }
    }
    private static void drawHungerCountdown(LevelRenderContext context,PoseStack poseStack){
        boolean preview=HungerGamesMapManager.countdownPreview();
        var point=(preview?HungerGamesMapManager.previewArena():HungerGamesMapManager.activeArena()).countdown();
        String label=preview?"10":PartyMinigameState.hungerCountdownLabel();
        if(point==null||label.isBlank())return;
        var cam=context.levelState().cameraRenderState.pos;double x=point.getX()+.5,y=point.getY()+.1,z=point.getZ()+.5;
        poseStack.pushPose();poseStack.translate(x,y,z);poseStack.mulPose(Axis.YP.rotationDegrees((float)Math.toDegrees(Math.atan2(cam.x-x,cam.z-z))));
        var white=Identifier.fromNamespaceAndPath("minecraft","textures/block/white_concrete.png");
        context.submitNodeCollector().submitCustomGeometry(poseStack,RenderTypes.entitySolid(white),(pose,out)->{
            if(label.equals("GO")){
                String[] glyphs={"111100101101111","111101101101111"};
                float pixel=.56f,left=-3.5f*pixel;
                for(int d=0;d<glyphs.length;d++)for(int row=0;row<5;row++)for(int col=0;col<3;col++)if(glyphs[d].charAt(row*3+col)=='1')
                    holoPixel(out,pose,left+(d*4+col)*pixel,(4-row)*pixel,pixel,pixel,85,255,136);
            }else holoNumber(out,pose,Integer.parseInt(label),0,.56f,255,255,255);
        });
        poseStack.popPose();
    }
    private static void drawBingoHolograms(LevelRenderContext context,PoseStack poseStack){
        boolean preview=BingoHologramManager.previewing();
        List<Integer> called=preview?List.of(7,12,23,44,BingoHologramManager.previewValue()):List.copyOf(PartyGamesGameState.called);
        if(called.isEmpty())return;
        Identifier white=Identifier.fromNamespaceAndPath("minecraft","textures/block/white_concrete.png");
        BingoHologramManager.Position current=preview?BingoHologramManager.previewNumber():BingoHologramManager.currentPosition();
        if(current!=null){
            poseStack.pushPose();billboard(context,poseStack,current);
            Identifier face=preview?null:bingoWinnerFace();
            if(face!=null){
                // A real 8x8 Minecraft head front, including its transparent hat layer.
                context.submitNodeCollector().submitCustomGeometry(poseStack,RenderTypes.entitySolid(face),(pose,out)->
                    hologramRect(out,pose,-1.7f,0,3.4f,3.4f,0,255,255,255,255,8f/64,8f/64,16f/64,16f/64));
                context.submitNodeCollector().submitCustomGeometry(poseStack,RenderTypes.entityTranslucent(face),(pose,out)->
                    hologramRect(out,pose,-1.7f,0,3.4f,3.4f,.005f,255,255,255,255,40f/64,8f/64,48f/64,16f/64));
            }else context.submitNodeCollector().submitCustomGeometry(poseStack,RenderTypes.entitySolid(white),(pose,out)->
                holoNumber(out,pose,called.get(called.size()-1),0,.56f,45,245,255));
            poseStack.popPose();
        }
        BingoHologramManager.Position history=preview?BingoHologramManager.previewHistory():BingoHologramManager.historyPosition();
        if(history!=null){
            List<Integer> latest=called.subList(Math.max(0,called.size()-5),called.size());
            poseStack.pushPose();billboard(context,poseStack,history);
            context.submitNodeCollector().submitCustomGeometry(poseStack,RenderTypes.entitySolid(white),(pose,out)->{
                float step=1.68f,border=.045f;
                for(int i=0;i<latest.size();i++){
                    float center=(i-(latest.size()-1)/2f)*step,left=center-.76f;
                    holoPixel(out,pose,left,-.10f,1.52f,border,255,210,75);
                    holoPixel(out,pose,left,1.13f,1.52f,border,255,210,75);
                    holoPixel(out,pose,left,-.10f,border,1.28f,255,210,75);
                    holoPixel(out,pose,left+1.52f-border,-.10f,border,1.28f,255,210,75);
                    holoNumber(out,pose,latest.get(i),center,.195f,255,255,255);
                }
            });
            poseStack.popPose();
        }
    }

    /** A thin read-only card laid on the recorded block surface, using the real card snapshot. */
    private static void drawTableCard(LevelRenderContext ctx,PoseStack stack,BingoCardTables.Display d){
        var t=d.table();int tickets=d.cards().length,rows=d.cards()[0].length,cols=d.cards()[0][0].length;
        double size=.92,left=-size/2,top=-size/2,gap=tickets>1?.025:0;
        double cw=size/cols,ch=(size-gap*(tickets-1))/(tickets*rows);
        var calls=List.copyOf(PartyGamesGameState.called);var recent=calls.subList(Math.max(0,calls.size()-5),calls.size());
        boolean gameActive=PartyGamesGameState.active,allCalled=calls.size()>=PartyGamesGameState.maximumCalls();
        var white=Identifier.fromNamespaceAndPath("minecraft","textures/block/white_concrete.png");
        stack.pushPose();stack.translate(t.x()+.5,t.surface()+.012,t.z()+.5);stack.mulPose(Axis.YP.rotationDegrees(180f-t.turning()*90f));
        ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entityTranslucent(white),(pose,out)->{
            floorQuad(out,pose,left-.018,0,top-.018,left+size+.018,0,top+size+.018,192,154,94,255);
            floorQuad(out,pose,left,.001,top,left+size,.001,top+size,28,35,48,255);
            for(int ticket=0;ticket<tickets;ticket++)for(int row=0;row<rows;row++)for(int col=0;col<cols;col++){
                double x=left+col*cw,z=top+ticket*(rows*ch+gap)+row*ch,margin=Math.min(cw,ch)*.055;
                int value=d.cards()[ticket][row][col];boolean marked=d.marks()[ticket][row][col];
                boolean missed=gameActive&&value>0&&!marked&&calls.contains(value)&&(!recent.contains(value)||allCalled);
                int red=247,green=241,blue=222;
                if(d.mode()==PartyGamesGameState.Mode.ARCADE_4X4){int[][] colors={{245,132,124},{246,216,110},{126,195,246},{245,245,245}};red=colors[col][0];green=colors[col][1];blue=colors[col][2];}
                if(missed){red=255;green=228;blue=92;}
                if(marked){red=70;green=191;blue=110;}
                floorQuad(out,pose,x+margin,.002,z+margin,x+cw-margin,.002,z+ch-margin,red,green,blue,255);
                boolean image=d.mode()==PartyGamesGameState.Mode.IMAGE_5X5;
                if(value>0&&!image)drawCardGlyphs(out,pose,Integer.toString(value),x+cw/2,z+ch/2,cw*.75,ch*.70);
                else if(value==0&&(d.mode()==PartyGamesGameState.Mode.AMERICAN_75||image))drawCardGlyphs(out,pose,"FREE",x+cw/2,z+ch/2,cw*.77,ch*.5);
            }
        });
        if(d.mode()==PartyGamesGameState.Mode.IMAGE_5X5)for(int row=0;row<rows;row++)for(int col=0;col<cols;col++){
            int value=d.cards()[0][row][col];if(value<=0)continue;
            double x=left+col*cw,z=top+row*ch,margin=Math.min(cw,ch)*(d.marks()[0][row][col]?.18:.09);
            var texture=d.theme().textureFor(value);
            ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entityTranslucent(texture),(pose,out)->
                floorQuad(out,pose,x+margin,.004,z+margin,x+cw-margin,.004,z+ch-margin,255,255,255,255));
        }
        var stamp=d.stamp();
        if(stamp!=null){
            double age=(System.currentTimeMillis()-stamp.started())/(double)BingoCardTables.STAMP_MS;
            if(age>=0&&age<1){
                var cell=stamp.cell();double x=left+(cell.column()+.5)*cw,z=top+cell.ticket()*(rows*ch+gap)+(cell.row()+.5)*ch;
                // A small marking stick dips to the surface and scribbles across the marked square.
                double phase=Math.sin(Math.PI*age),strokeX=Math.sin(age*Math.PI*5)*cw*.18,strokeZ=(age-.5)*ch*.32;
                stack.pushPose();stack.translate(x+strokeX,.016+.09*(1-phase),z+strokeZ);
                stack.mulPose(Axis.ZP.rotationDegrees(-24f));stack.mulPose(Axis.XP.rotationDegrees(20f));
                var wood=Identifier.fromNamespaceAndPath("minecraft","textures/block/oak_planks.png");
                var tip=Identifier.fromNamespaceAndPath("minecraft","textures/block/black_concrete.png");
                ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entitySolid(wood),(pose,out)->box(out,pose,-.012f,.025f,-.012f,.012f,.17f,.012f));
                ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entitySolid(tip),(pose,out)->box(out,pose,-.009f,0,-.009f,.009f,.031f,.009f));
                stack.popPose();
                ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entityTranslucent(white),(pose,out)->{
                    double w=cw*.32*phase,z0=z-ch*.11;
                    for(int i=0;i<3;i++)floorQuad(out,pose,x-w,.009,z0+(i-1)*ch*.08,x+w,.009,z0+(i-1)*ch*.08+ch*.045,20,83,52,255);
                });
            }
        }
        // Vanilla dragons ignore the normal living mob scale path. Keep a tiny head token
        // instead of accidentally rendering a full-sized dragon in a crowded hall.
        if(d.pet().equals("ender_dragon")){
            var mc=Minecraft.getInstance();if(mc.level!=null){
                var model=new ItemStackRenderState();mc.getItemModelResolver().updateForTopItem(model,new ItemStack(net.minecraft.world.item.Items.DRAGON_HEAD),ItemDisplayContext.FIXED,mc.level,null,0);
                stack.pushPose();stack.translate(.41,.115,-.41);stack.scale(.12f,.12f,.12f);
                model.submit(stack,ctx.submitNodeCollector(),FULL_BRIGHT,OverlayTexture.NO_OVERLAY,0);stack.popPose();
            }
        }
        stack.popPose();
    }
    private static final String[] TABLE_DIGITS={
        "111101101101111","010110010010111","111001111100111","111001111001111","101101111001001",
        "111100111001111","111100111101111","111001001001001","111101111101111","111101111001111"};
    private static String tableGlyph(char c){
        if(c>='0'&&c<='9')return TABLE_DIGITS[c-'0'];
        return switch(c){case 'F'->"111100110100100";case 'R'->"110101110101101";case 'E'->"111100110100111";default->"000000000000000";};
    }
    private static void drawCardGlyphs(VertexConsumer out,PoseStack.Pose pose,String txt,double centerX,double centerZ,double width,double height){
        double p=Math.min(width/(txt.length()*4-1),height/5),startX=centerX-(txt.length()*4-1)*p/2,startZ=centerZ-2.5*p;
        for(int digit=0;digit<txt.length();digit++){String bits=tableGlyph(txt.charAt(digit));
            for(int row=0;row<5;row++)for(int col=0;col<3;col++)if(bits.charAt(row*3+col)=='1'){
                double x=startX+(digit*4+col)*p,z=startZ+row*p;
                floorQuad(out,pose,x,.006,z,x+p,.006,z+p,22,30,45,255);
            }
        }
    }

    /** Disney-only assembly animation: seven saved ingredients fly into a block-built snow-woman. */
    private static void drawDisneySnowWoman(LevelRenderContext context, PoseStack poseStack) {
        if(PartyDisneySnowWoman.assembled())return; // native Olaf avatar takes over at the marker
        for (String part : PartyDisneySnowWoman.parts()) {
            poseStack.pushPose();
            poseStack.translate(PartyDisneySnowWoman.x(part), PartyDisneySnowWoman.y(part), PartyDisneySnowWoman.z(part));
            poseStack.mulPose(Axis.YP.rotationDegrees(-PartyDisneySnowWoman.yaw()));
            poseStack.scale(PartyDisneySnowWoman.PART_SCALE,PartyDisneySnowWoman.PART_SCALE,PartyDisneySnowWoman.PART_SCALE);
            Identifier texture;
            switch (part) {
                case "wool1", "wool2" -> texture = Identifier.fromNamespaceAndPath("minecraft", "textures/block/white_wool.png");
                case "stick1", "stick2" -> texture = Identifier.fromNamespaceAndPath("minecraft", "textures/block/oak_planks.png");
                case "carrot" -> texture = Identifier.fromNamespaceAndPath("minecraft", "textures/block/orange_wool.png");
                default -> texture = Identifier.fromNamespaceAndPath("minecraft", "textures/block/stone.png");
            }
            context.submitNodeCollector().submitCustomGeometry(poseStack, RenderTypes.entitySolid(texture), (pose, out) -> {
                switch (part) {
                    case "wool1" -> box(out, pose, -0.34f, -0.34f, -0.34f, 0.34f, 0.34f, 0.34f);
                    case "wool2" -> box(out, pose, -0.25f, -0.25f, -0.25f, 0.25f, 0.25f, 0.25f);
                    case "stick1" -> box(out, pose, -0.48f, -0.035f, -0.035f, 0.48f, 0.035f, 0.035f);
                    case "stick2" -> box(out, pose, -0.48f, -0.035f, -0.035f, 0.48f, 0.035f, 0.035f);
                    case "carrot" -> {
                        box(out, pose, -0.055f, -0.055f, -0.17f, 0.055f, 0.055f, 0.20f);
                        box(out, pose, -0.035f, -0.035f, 0.16f, 0.035f, 0.035f, 0.31f);
                    }
                    default -> box(out, pose, -0.075f, -0.075f, -0.045f, 0.075f, 0.075f, 0.045f);
                }
            });
            poseStack.popPose();
        }
        if (!PartyDisneySnowWoman.assembled()) {
            // A little snow sparkle around the assembling figure, kept separate from other Bingo themes.
            Minecraft client = Minecraft.getInstance();
            if (client.level != null && client.level.getGameTime() % 4 == 0) {
                double x = PartyDisneySnowWoman.x("wool1");
                double y = PartyDisneySnowWoman.y("wool1");
                double z = PartyDisneySnowWoman.z("wool1");
                client.level.addParticle(net.minecraft.core.particles.ParticleTypes.SNOWFLAKE, x, y + 0.55, z, 0, 0.025, 0);
            }
        }
    }

    /** Find the loaded entity for a name retained from the server tab list. */
    private static net.minecraft.world.entity.player.Player findTrackedPlayer(Minecraft client) {
        if (client.level == null || findPlayerTarget.isEmpty()) return null;
        return client.level.players().stream()
            .filter(PartyCharactersTracker::isManualTarget)
            .findFirst().orElse(null);
    }

    /** Client-only green player-finding beam; this is rendered locally and never broadcast. */
    private static void drawFindPlayerLine(LevelRenderContext context, PoseStack poseStack, Minecraft client) {
        if (client.player == null) return;
        var target = findTrackedPlayer(client);
        if (target == null) return;
        // Recalculate both endpoints every rendered frame so the line tracks movement continuously.
        var from = client.player.position().add(0.0, client.player.getBbHeight() * 0.72, 0.0);
        var to = target.position().add(0.0, target.getBbHeight() * 0.72, 0.0);
        context.submitNodeCollector().submitCustomGeometry(poseStack, RenderTypes.lines(), (pose, out) -> {
            out.addVertex(pose, (float)from.x, (float)from.y, (float)from.z)
                .setColor(90, 190, 255, 255).setNormal(pose, 0, 1, 0).setLineWidth(5.0f);
            out.addVertex(pose, (float)to.x, (float)to.y, (float)to.z)
                .setColor(35, 255, 75, 255).setNormal(pose, 0, 1, 0).setLineWidth(5.0f);
        });
    }

    /** Stable, block-model-style map markers: no particle emitters or random jitter. */
    private static void drawAmongUsMapProps(LevelRenderContext context, PoseStack poseStack) {
        boolean playing=PartyMinigameState.active()&&PartyMinigameState.game()==PartyMinigameState.Game.AMONG_US;
        var meeting = playing?PartyMinigameState.meetingButtonPosition():PartyMapEditor.activeMeetingButton();
        if(meeting!=null){
            poseStack.pushPose();poseStack.translate(meeting.x()+.5,meeting.y()+1.01,meeting.z()+.5);
            block(context,poseStack,"iron_block",.49f,.14f,.49f);
            poseStack.translate(0,.14,0);block(context,poseStack,"black_wool",.38f,.08f,.38f);
            poseStack.translate(0,.08,0);block(context,poseStack,"red_wool",.31f,.22f,.31f);
            poseStack.translate(0,.22,0);block(context,poseStack,"redstone_block",.24f,.065f,.24f);
            poseStack.popPose();
            drawMapBeacon(context,poseStack,meeting,255,45,45);
        }
        var lights=playing?PartyMinigameState.lightsPanelPosition():PartyMapEditor.activeLightsSwitch();
        if (lights != null) {
            boolean test = PartyMinigameState.darkPanel()!=null;
            drawMapBeacon(context, poseStack, lights, test ? 255 : 80, test ? 55 : 220, test ? 45 : 255);
        }
        var tasks=playing?PartyMinigameState.mapTasks():PartyMapEditor.activeTasks();
        for(int i=0;i<tasks.size();i++){
            if(playing && PartyMinigameState.taskCompleted(PartyMinigameState.localPlayerId(),i)) continue;
            var model=playing?PartyMinigameState.mapTaskModel(i):PartyMapEditor.taskModel(i);
            var point=tasks.get(i);
            var client=Minecraft.getInstance();
            if(model.custom()&&client.level!=null&&client.player!=null&&client.player.distanceToSqr(point.x()+.5,point.y()+.5,point.z()+.5)<=4096){
                ItemStack stack=HeldModel.decode(model.stack(),model.itemId());
                if(!stack.isEmpty()){
                    var state=new ItemStackRenderState();
                    client.getItemModelResolver().updateForTopItem(state,stack,ItemDisplayContext.FIXED,client.level,null,0);
                    poseStack.pushPose();
                    poseStack.translate(point.x()+.5+model.x(),point.y()+.5+model.y(),point.z()+.5+model.z());
                    poseStack.mulPose(Axis.YP.rotationDegrees(model.yaw()));
                    poseStack.scale(.95f,.95f,.95f);
                    state.submit(poseStack,context.submitNodeCollector(),FULL_BRIGHT,OverlayTexture.NO_OVERLAY,0);
                    poseStack.popPose();
                }
            }
            drawMapBeacon(context,poseStack,point,255,230,80);
        }
    }

    /** Tall client-only beacon guide for tasks, meeting button and lights. */
    private static void drawMapBeacon(LevelRenderContext context, PoseStack poseStack,
                                      PartyMapEditor.Point point, int red, int green, int blue) {
        double x=point.x()+0.5, z=point.z()+0.5, y=point.y()+0.15;
        context.submitNodeCollector().submitCustomGeometry(poseStack, RenderTypes.lines(), (pose, out) -> {
            for (double offset : new double[]{-0.055,0.055}) {
                out.addVertex(pose,(float)(x+offset),(float)y,(float)z).setColor(red,green,blue,255).setNormal(pose,0,1,0).setLineWidth(5.0f);
                out.addVertex(pose,(float)(x+offset),(float)(y+48.0),(float)z).setColor(red,green,blue,255).setNormal(pose,0,1,0).setLineWidth(5.0f);
                out.addVertex(pose,(float)x,(float)y,(float)(z+offset)).setColor(red,green,blue,255).setNormal(pose,0,1,0).setLineWidth(5.0f);
                out.addVertex(pose,(float)x,(float)(y+48.0),(float)(z+offset)).setColor(red,green,blue,255).setNormal(pose,0,1,0).setLineWidth(5.0f);
            }
        });
    }

    private static final java.util.Map<String,net.minecraft.client.player.RemotePlayer> models=new java.util.HashMap<>();
    private static void extractMystery(net.minecraft.client.renderer.state.level.LevelRenderState state){
        Minecraft mc=Minecraft.getInstance();
        if(!PartyMystery.playing()||mc.level==null){models.clear();return;}
        for(var p:PartyMinigameState.players()){
            if(!p.deadBody&&!p.botPositionSet)continue;
            var entity=PartyMinigameState.matchEntity(p);
            var model=models.get(p.id);
            if(model==null||model.level()!=mc.level){
                var profile=entity==null?new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes(p.id.getBytes(java.nio.charset.StandardCharsets.UTF_8)),p.name):entity.getGameProfile();
                model=new PartySkinPlayer(mc.level,profile);
                model.setId(-81000-models.size());models.put(p.id,model);
            }
            double x=p.deadBody?p.deadX:p.botX,y=p.deadBody?p.deadY+.24:p.botY,z=p.deadBody?p.deadZ:p.botZ;
            if(p.botPositionSet&&!p.deadBody&&!MurderRoomScope.validBot(x,y,z))continue;
            model.setPos(x,y,z);model.setPose(p.deadBody?net.minecraft.world.entity.Pose.SLEEPING:net.minecraft.world.entity.Pose.STANDING);
            var r=mc.getEntityRenderDispatcher().extractEntity(model,1f);
            r.x=x;r.y=y;r.z=z;r.lightCoords=FULL_BRIGHT;r.nameTag=null;state.entityRenderStates.add(r);
        }
    }
    private static void block(LevelRenderContext ctx,PoseStack stack,String texture,float x,float y,float z){
        ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entitySolid(Identifier.fromNamespaceAndPath("minecraft","textures/block/"+texture+".png")),
            (pose,out)->box(out,pose,-x,0,-z,x,y,z));
    }
    private static final Identifier MEMORY_STONE=Identifier.fromNamespaceAndPath("minecraft","textures/block/smooth_stone.png");
    private static final Identifier MEMORY_TRIM=Identifier.fromNamespaceAndPath("minecraft","textures/block/white_wool.png");
    // A virtual slab rests just above the saved floor. Sample the block, never the player's
    // changing feet/camera, so carpets and bottom slabs cannot cover a coplanar outline.
    private static float memoryFloorLift(net.minecraft.client.multiplayer.ClientLevel level,BlockPos anchor){
        try{
            var shape=level.getBlockState(anchor).getCollisionShape(level,anchor);
            if(!shape.isEmpty())return (float)Math.max(.038,Math.min(1.038,shape.max(net.minecraft.core.Direction.Axis.Y)+.038));
        }catch(RuntimeException ignored){}
        return .038f;
    }
    private static String battleTexture(String material){
        return switch(material){
            case "smooth_quartz"->"quartz_block_bottom";
            case "quartz_block"->"quartz_block_side";
            case "grass_block"->"grass_block_top";
            case "podzol"->"podzol_top";
            case "sandstone"->"sandstone";
            case "smooth_sandstone"->"sandstone_top";
            case "red_sandstone"->"red_sandstone";
            case "copper_block"->"copper_block";
            default->material;
        };
    }
    private static void drawBuildBattle(LevelRenderContext ctx,PoseStack stack){
        var mc=Minecraft.getInstance();if(mc.player==null)return;
        for(var b:BuildBattle.decorations()){
            var p=b.corner();if(mc.player.distanceToSqr(p.getX()+b.dx()*.5,p.getY()+b.dy()*.5,p.getZ()+b.dz()*.5)>16000)continue;
            stack.pushPose();stack.translate(p.getX()+b.dx()*.5,p.getY()+(b.dx()==27&&b.dz()==27&&b.dy()==1?.035:0),p.getZ()+b.dz()*.5);
            block(ctx,stack,battleTexture(b.material()),b.dx()*.5f,b.dy(),b.dz()*.5f);stack.popPose();
        }
        for(var b:BuildBattle.renderBlocks()){
            var p=b.pos();stack.pushPose();stack.translate(p.getX()+.5,p.getY(),p.getZ()+.5);block(ctx,stack,battleTexture(b.texture()),.5f,1f,.5f);stack.popPose();
        }
    }
    /** A real villager render model, no spawned/registered entity or server interaction. */
    private static void extractBuildBattleNpc(net.minecraft.client.renderer.state.level.LevelRenderState state){
        var mc=Minecraft.getInstance();if(mc.level==null||mc.player==null)return;
        for(var value:BuildBattle.npcs()){
            BlockPos p=value.foot();if(mc.player.distanceToSqr(p.getX()+.5,p.getY(),p.getZ()+.5)>4096)continue;
            try{
                var npc=PartyGamesGameScreen.previewMob("villager","build_battle_floor");
                if(npc==null)continue;
                npc.setPos(p.getX()+.5,p.getY(),p.getZ()+.5);
                npc.setYRot(0);npc.yBodyRot=0;npc.setYHeadRot(0);
                var render=mc.getEntityRenderDispatcher().extractEntity(npc,1f);
                render.x=p.getX()+.5;render.y=p.getY();render.z=p.getZ()+.5;render.lightCoords=FULL_BRIGHT;
                render.nameTag=net.minecraft.network.chat.Component.literal("FLOOR DESIGNER • Right click").withColor(0xFFD84D);
                render.nameTagAttachment=new Vec3(0,2.35,0);state.entityRenderStates.add(render);
            }catch(RuntimeException ignored){}
        }
    }
    private static void drawMemoryBuilders(LevelRenderContext ctx,PoseStack stack){
        var plots=MemoryBuilders.floorPlots();
        int size=MemoryBuilders.plotSize();boolean referencePresent=MemoryBuilders.referencePlotPresent();
        var own=MemoryBuilders.ownPlot();
        drawMemoryPlotFloors(ctx,stack,plots,size,referencePresent,own);
        if(size==MemoryBuildersRules.SIZE){
            var level=Minecraft.getInstance().level;
            for(int i=0;i<plots.size();i++){
                BlockPos p=plots.get(i);
                float floor=level==null?.038f:memoryFloorLift(level,p);
                stack.pushPose();
                // The vertices remain in plot-local coordinates, avoiding absolute float precision loss,
                // and use the same world-space camera translation as every other world renderer.
                stack.translate(p.getX(),p.getY(),p.getZ());
                drawMemorySlabBorder(ctx,stack,size,floor,referencePresent&&i==0,own!=null&&p.equals(own.corner()),plots,p);
                stack.popPose();
            }
            if(own!=null)drawOwnMemoryPlotLabel(ctx,stack,own,size);
        }else{
            // Build & Guess intentionally retains its original 5×5 floor layout.
            ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entityTranslucent(MEMORY_TRIM),(pose,out)->{
                for(int i=0;i<plots.size();i++){var p=plots.get(i);double x=p.getX(),y=p.getY()+.016,z=p.getZ();boolean reference=referencePresent&&i==0;int red=reference?255:55,green=reference?220:245,blue=reference?65:160;
                    floorQuad(out,pose,x,y,z,x+size,y,z+.06,red,green,blue,225);floorQuad(out,pose,x,y,z+size-.06,x+size,y,z+size,red,green,blue,225);
                    floorQuad(out,pose,x,y,z,x+.06,y,z+size,red,green,blue,225);floorQuad(out,pose,x+size-.06,y,z,x+size,y,z+size,red,green,blue,225);
                }
            });
        }
        for(var b:MemoryBuilders.renderBlocks()){var p=b.pos();stack.pushPose();stack.translate(p.getX()+.5,p.getY(),p.getZ()+.5);block(ctx,stack,b.texture(),.5f,1f,.5f);stack.popPose();}
        // Elimination shards are render-only copies, not Minecraft blocks or entities.
        for(var flying:MemoryBuilderShow.flying(MemoryBuilders.guardianView())){
            stack.pushPose();stack.translate(flying.pos().x,flying.pos().y,flying.pos().z);
            stack.mulPose(Axis.XP.rotationDegrees(flying.rotationX()));stack.mulPose(Axis.YP.rotationDegrees(flying.rotationY()));
            float h=flying.halfSize();block(ctx,stack,flying.texture(),h,h*2,h);stack.popPose();
        }
    }
    /** Thin client-only game floor at the saved building base. The ground block is directly
     *  below the plot anchor; this plane sits just above its top and never adds collision,
     *  replaces server blocks, or occupies a virtual build cell. The same dynamic footprint
     *  is used for Memory Builders and Build & Guess. */
    private static void drawMemoryPlotFloors(LevelRenderContext ctx,PoseStack stack,List<BlockPos> plots,int size,boolean referencePresent,MemoryBuilders.OwnPlot own){
        for(int i=0;i<plots.size();i++){
            BlockPos p=plots.get(i);boolean reference=referencePresent&&i==0,personal=own!=null&&p.equals(own.corner());
            int red=personal?39:reference?111:49,green=personal?120:reference?94:81,blue=personal?177:reference?48:115;
            int lineR=personal?70:reference?218:116,lineG=personal?218:reference?179:167,lineB=personal?255:reference?87:202;
            stack.pushPose();stack.translate(p.getX(),p.getY(),p.getZ());
            ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entityTranslucent(MEMORY_TRIM),(pose,out)->{
                final double y=.010,gridY=.013,t=.018;
                floorQuad(out,pose,.015,y,.015,size-.015,y,size-.015,red,green,blue,178);
                for(int n=1;n<size;n++){
                    floorQuad(out,pose,n-t,gridY,.04,n+t,gridY,size-.04,lineR,lineG,lineB,178);
                    floorQuad(out,pose,.04,gridY+.001,n-t,size-.04,gridY+.001,n+t,lineR,lineG,lineB,178);
                }
                if(personal&&size==MemoryBuildersRules.SIZE){
                    // Separate flight-safety outline, not part of the nine-block build grid.
                    double outer=BuildingArenaRules.MEMORY_FLIGHT_MARGIN,lo=-outer,hi=size+outer,w=.045,edgeY=gridY+.004;
                    floorQuad(out,pose,lo,edgeY,lo,hi,edgeY,lo+w,70,235,255,220);
                    floorQuad(out,pose,lo,edgeY,hi-w,hi,edgeY,hi,70,235,255,220);
                    floorQuad(out,pose,lo,edgeY,lo,lo+w,edgeY,hi,70,235,255,220);
                    floorQuad(out,pose,hi-w,edgeY,lo,hi,edgeY,hi,70,235,255,220);
                }
                // Odd footprints have one exact centre cell; mark it without changing its buildability.
                if((size&1)==1){
                    double c=size/2.0,r=.28,h=.024,markY=.015;
                    floorQuad(out,pose,c-r,markY,c-h,c+r,markY,c+h,lineR,lineG,lineB,240);
                    floorQuad(out,pose,c-h,markY+.0005,c-r,c+h,markY+.0005,c+r,lineR,lineG,lineB,240);
                }
            });
            stack.popPose();
        }
    }
    private static boolean memoryBorderClear(List<BlockPos> plots,BlockPos anchor,int size,float floor,float top,float x1,float z1,float x2,float z2){
        double minX=anchor.getX()+x1,maxX=anchor.getX()+x2,minZ=anchor.getZ()+z1,maxZ=anchor.getZ()+z2;
        double minY=anchor.getY()+floor,maxY=anchor.getY()+top;
        for(var other:plots){
            if(other.equals(anchor))continue;
            if(minX<other.getX()+size&&maxX>other.getX()&&minZ<other.getZ()+size&&maxZ>other.getZ()
                &&minY<other.getY()+size&&maxY>other.getY())return false;
        }
        return true;
    }
    private static void drawMemorySlabBorder(LevelRenderContext ctx,PoseStack stack,int size,float floor,boolean reference,boolean own,List<BlockPos> plots,BlockPos anchor){
        final float top=floor+.28f,inner=.025f,outer=.285f,seam=.015f;
        final boolean[][] exterior=new boolean[4][size];
        for(int i=0;i<size;i++){
            float a=i+seam,b=i+1-seam;
            exterior[0][i]=memoryBorderClear(plots,anchor,size,floor,top,a,-outer,b,-inner);
            exterior[1][i]=memoryBorderClear(plots,anchor,size,floor,top,a,size+inner,b,size+outer);
            exterior[2][i]=memoryBorderClear(plots,anchor,size,floor,top,-outer,a,-inner,b);
            exterior[3][i]=memoryBorderClear(plots,anchor,size,floor,top,size+inner,a,size+outer,b);
        }
        // Short, solid-textured slabs with real side faces. Every rectangle lies just OUTSIDE
        // the build volume and never replaces or hides any of the player's 9×9×9 build cells.
        ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entitySolid(MEMORY_STONE),(pose,out)->{
            for(int i=0;i<size;i++){
                float a=i+seam,b=i+1-seam;
                if(exterior[0][i])box(out,pose,a,floor,-outer,b,top,-inner);
                if(exterior[1][i])box(out,pose,a,floor,size+inner,b,top,size+outer);
                if(exterior[2][i])box(out,pose,-outer,floor,a,-inner,top,b);
                if(exterior[3][i])box(out,pose,size+inner,floor,a,size+outer,top,b);
            }
            for(float x:new float[]{-outer,size+inner})for(float z:new float[]{-outer,size+inner})
                if(memoryBorderClear(plots,anchor,size,floor,top,x,z,x+outer-inner,z+outer-inner))
                    box(out,pose,x,floor,z,x+outer-inner,top,z+outer-inner);
        });
        int red=own?55:reference?255:92,green=own?225:reference?211:235,blue=own?255:reference?80:178;
        ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entityTranslucent(MEMORY_TRIM),(pose,out)->{
            double y=top+.008,near=.072,far=own?.245:.16;
            for(int i=0;i<size;i++){
                if(exterior[0][i])floorQuad(out,pose,i,y,-far,i+1,y,-near,red,green,blue,245);
                if(exterior[1][i])floorQuad(out,pose,i,y,size+near,i+1,y,size+far,red,green,blue,245);
                if(exterior[2][i])floorQuad(out,pose,-far,y,i,-near,y,i+1,red,green,blue,245);
                if(exterior[3][i])floorQuad(out,pose,size+near,y,i,size+far,y,i+1,red,green,blue,245);
            }
        });
        if(own||reference){
            // Centre cross is in the middle floor cell only; the player's virtual blocks
            // can still cover it. Own borders have a bright continuous inside seam so a
            // neighboring plot cannot conceal its identity when exterior slabs are omitted.
            ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entityTranslucent(MEMORY_TRIM),(pose,out)->{
                double y=floor+.012,c=size/2.0,t=.055,r=.33;
                floorQuad(out,pose,c-r,y,c-t,c+r,y,c+t,red,green,blue,255);
                floorQuad(out,pose,c-t,y+.001,c-r,c+t,y+.001,c+r,red,green,blue,255);
                if(own){
                    double w=.12,edge=.025;
                    floorQuad(out,pose,edge,y,edge,size-edge,y,edge+w,red,green,blue,255);
                    floorQuad(out,pose,edge,y,size-edge-w,size-edge,y,size-edge,red,green,blue,255);
                    floorQuad(out,pose,edge,y+.001,edge,edge+w,y+.001,size-edge,red,green,blue,255);
                    floorQuad(out,pose,size-edge-w,y+.001,edge,size-edge,y+.001,size-edge,red,green,blue,255);
                }
            });
        }
        // Fine corner guides show the actual nine-block building ceiling without solid walls.
        // Manually adjacent plots share a thin luminous seam instead of a slab intruding on another build.
        ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.lines(),(pose,out)->{
            float a=-.018f,b=size+.018f,height=size,seamY=floor+.04f;
            for(int i=0;i<size;i++){
                if(!exterior[0][i])memoryGuide(out,pose,i,seamY,0,i+1,seamY,0,red,green,blue,220);
                if(!exterior[1][i])memoryGuide(out,pose,i,seamY,size,i+1,seamY,size,red,green,blue,220);
                if(!exterior[2][i])memoryGuide(out,pose,0,seamY,i,0,seamY,i+1,red,green,blue,220);
                if(!exterior[3][i])memoryGuide(out,pose,size,seamY,i,size,seamY,i+1,red,green,blue,220);
            }
            for(float x:new float[]{a,b})for(float z:new float[]{a,b})
                memoryGuide(out,pose,x,top,z,x,height,z,red,green,blue,own?245:145);
            for(float v:new float[]{a,b}){
                memoryGuide(out,pose,a,height,v,b,height,v,red,green,blue,own?245:170);
                memoryGuide(out,pose,v,height,a,v,height,b,red,green,blue,own?245:170);
            }
        });
    }
    /** A billboard in an absolute, saved plot position. Pixel glyphs use the same full-bright
     *  geometry path as existing Bingo holograms; no world entities or text APIs needed. */
    private static void drawOwnMemoryPlotLabel(LevelRenderContext ctx,PoseStack stack,MemoryBuilders.OwnPlot own,int size){
        var corner=own.corner();String label="YOUR PLOT "+own.number();
        float pixel=.135f,w=(label.length()*4-1)*pixel,h=5*pixel;
        stack.pushPose();
        billboard(ctx,stack,new BingoHologramManager.Position(corner.getX()+size/2.0,corner.getY()+size+.35,corner.getZ()+size/2.0));
        ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entityTranslucent(MEMORY_TRIM),(pose,out)->{
            hologramRect(out,pose,-w/2-.14f,-.14f,w+.28f,h+.28f,0f,12,25,41,230,0,0,1,1);
            hologramRect(out,pose,-w/2-.14f,h+.07f,w+.28f,.07f,.007f,55,225,255,255,0,0,1,1);
            hologramRect(out,pose,-w/2-.14f,-.14f,w+.28f,.07f,.007f,55,225,255,255,0,0,1,1);
            for(int i=0;i<label.length();i++){
                String bits=memoryPlotGlyph(label.charAt(i));
                for(int row=0;row<5;row++)for(int col=0;col<3;col++)if(bits.charAt(row*3+col)=='1')
                    hologramRect(out,pose,-w/2+(i*4+col)*pixel,(4-row)*pixel,pixel,pixel,.016f,200,250,255,255,0,0,1,1);
            }
        });
        stack.popPose();
    }
    private static String memoryPlotGlyph(char c){
        return switch(c){
            case 'Y'->"101101010010010";case 'O'->"111101101101111";case 'U'->"101101101101111";
            case 'P'->"110101110100100";case 'L'->"100100100100111";case 'T'->"111010010010010";
            default->tableGlyph(c);
        };
    }
    private static void memoryGuide(VertexConsumer out,PoseStack.Pose pose,float x1,float y1,float z1,float x2,float y2,float z2,int r,int g,int b,int alpha){
        float dx=x2-x1,dy=y2-y1,dz=z2-z1,length=(float)Math.sqrt(dx*dx+dy*dy+dz*dz);
        if(length<=0)return;
        out.addVertex(pose,x1,y1,z1).setColor(r,g,b,alpha).setNormal(pose,dx/length,dy/length,dz/length).setLineWidth(1.5f);
        out.addVertex(pose,x2,y2,z2).setColor(r,g,b,alpha).setNormal(pose,dx/length,dy/length,dz/length).setLineWidth(1.5f);
    }
    /** Display-only humanoids: cached for smooth skin resolution and motion; never added to the level. */
    private static final java.util.Map<UUID,MemoryBuilderAvatar> MEMORY_BOTS=new java.util.HashMap<>();
    private static int memoryBotId=-85000;
    private static net.minecraft.client.multiplayer.ClientLevel memoryBotLevel;
    private static final class MemoryBuilderAvatar{
        final PartySkinPlayer npc;
        Vec3 start,target;
        long moved;
        float yaw;
        MemoryBuilderAvatar(PartySkinPlayer npc,Vec3 pos,float angle,long now){
            this.npc=npc;start=target=pos;yaw=angle;moved=now;
        }
        Vec3 sample(long now){
            double t=Math.max(0,Math.min(1,(now-moved)/240d));t=t*t*(3-2*t);
            return start.lerp(target,t);
        }
        Vec3 move(Vec3 to,long now){
            if(!to.equals(target)){
                Vec3 old=sample(now);
                if(old.distanceToSqr(to)>64)old=to;
                start=old;target=to;moved=now;
            }
            return sample(now);
        }
    }
    private static void extractMemoryBots(net.minecraft.client.renderer.state.level.LevelRenderState state){
        Minecraft client=Minecraft.getInstance();
        if(client.level!=memoryBotLevel){MEMORY_BOTS.clear();memoryBotLevel=client.level;memoryBotId=-85000;}
        if(client.level==null){MEMORY_BOTS.clear();return;}
        var bots=MemoryBuilders.bots();
        if(bots.isEmpty()){MEMORY_BOTS.clear();return;}
        Set<UUID> seen=new HashSet<>();
        long now=System.currentTimeMillis();
        for(var bot:bots){
            if(!bot.alive()||bot.uuid()==null||bot.foot()==null)continue;
            UUID id=bot.uuid();seen.add(id);
            BlockPos foot=bot.foot();Vec3 place=new Vec3(foot.getX()+.5,foot.getY(),foot.getZ()+.5);
            if(client.player!=null&&client.player.distanceToSqr(place.x,place.y,place.z)>4096)continue;
            try{
                MemoryBuilderAvatar avatar=MEMORY_BOTS.get(id);
                if(avatar==null){
                    var profile=client.level.players().stream().filter(p->p.getUUID().equals(id)).map(p->p.getGameProfile()).findFirst().orElse(null);
                    if(profile==null&&client.getConnection()!=null)profile=client.getConnection().getOnlinePlayers().stream().filter(p->p.getProfile().id().equals(id)).map(p->p.getProfile()).findFirst().orElse(null);
                    if(profile==null){
                        String name=bot.name()==null?"BuilderBot":bot.name().replaceAll("[^A-Za-z0-9_]","_");
                        if(name.isBlank())name="BuilderBot";
                        if(name.length()>16)name=name.substring(0,16);
                        profile=new com.mojang.authlib.GameProfile(id,name);
                    }
                    PartySkinPlayer npc=new PartySkinPlayer(client.level,profile);npc.setId(memoryBotId--);
                    avatar=new MemoryBuilderAvatar(npc,place,bot.yaw(),now);MEMORY_BOTS.put(id,avatar);
                }
                Vec3 pos=avatar.move(place,now);PartySkinPlayer npc=avatar.npc;
                float turn=(bot.yaw()-avatar.yaw+540f)%360f-180f;
                avatar.yaw=(avatar.yaw+turn*.20f)%360f;
                double beat=now*.012+Math.floorMod(id.hashCode(),61);
                npc.setPos(pos.x,pos.y,pos.z);
                npc.setPose(net.minecraft.world.entity.Pose.STANDING);
                npc.setYRot(avatar.yaw);npc.yBodyRot=avatar.yaw;
                npc.setYHeadRot(avatar.yaw+(float)Math.sin(beat*.42)*6f);
                npc.setXRot(bot.swinging()?16f+(float)Math.sin(beat*.7)*8f:4f+(float)Math.sin(beat*.3)*3f);
                npc.attackAnim=bot.swinging()?(float)(.52+.45*Math.sin(beat*2)):0f;
                // Vanilla player renderer supplies the skinned body, arm joints and outer skin layers.
                var render=client.getEntityRenderDispatcher().extractEntity(npc,1f);
                render.x=pos.x;render.y=pos.y;render.z=pos.z;render.lightCoords=FULL_BRIGHT;
                render.nameTag=net.minecraft.network.chat.Component.literal("BUILDER BOT").withColor(0xFFD84D);
                render.nameTagAttachment=new Vec3(0,2.35,0);state.entityRenderStates.add(render);
            }catch(RuntimeException ignored){} // A failed skin lookup cannot hide the plots or other bots.
        }
        MEMORY_BOTS.keySet().retainAll(seen);
    }
    private static void drawMystery(LevelRenderContext ctx,PoseStack stack,Minecraft mc){
        double t=System.currentTimeMillis()/450d;
        for(var f:PartyMystery.gold()){
            stack.pushPose();stack.translate(f.x()+.5,f.y()+1.12+.055*Math.sin(t+f.x()),f.z()+.5);
            stack.mulPose(Axis.YP.rotationDegrees((float)(t*35)));block(ctx,stack,"gold_block",.21f,.105f,.105f);
            stack.translate(0,.105,0);block(ctx,stack,"gold_block",.17f,.04f,.08f);stack.popPose();
        }
        for(var p:PartyMinigameState.players()){
            if(!p.alive)continue;
            Vec3 pos=PartyMystery.feet(p);if(pos==null)continue;
            if(!p.id.equals(PartyMinigameState.localPlayerId())||!mc.options.getCameraType().isFirstPerson()){
                stack.pushPose();stack.translate(pos.x,pos.y+1.85,pos.z);block(ctx,stack,"yellow_wool",.23f,.46f,.23f);stack.popPose();
            }
            double progress=(System.currentTimeMillis()-p.shotTime)/300d;
            if(progress>=0&&progress<1){
                Vec3 from=pos.add(0,1.5,0),end=new Vec3(p.hitX,p.hitY,p.hitZ);
                for(int j=0;j<10;j++){
                    var point=from.lerp(end,Math.max(0,progress-j*.006));
                    stack.pushPose();stack.translate(point.x,point.y,point.z);block(ctx,stack,j==0?"iron_block":"oak_planks",.025f,.05f,.025f);stack.popPose();
                }
            }
        }
    }

    private static void drawAmongUsPlayers(LevelRenderContext context, PoseStack poseStack,
                                           Minecraft client) {
        int colourIndex = 0;
        for (PartyMinigameState.PlayerState player : PartyMinigameState.players()) {
            if (player.alive || player.deadBody) {
                boolean practiceBot = player.id.startsWith("practice-bot");
                var entity = PartyMinigameState.matchEntity(player);
                if (!player.deadBody && (practiceBot ? !player.botPositionSet : entity == null)) continue;
                if (!player.deadBody && entity == client.player && client.options.getCameraType().isFirstPerson()) continue;
                double x = player.deadBody ? player.deadX : practiceBot ? player.botX : entity.getX();
                double y = player.deadBody ? player.deadY : practiceBot ? player.botY : entity.getY();
                double z = player.deadBody ? player.deadZ : practiceBot ? player.botZ : entity.getZ();
                float yaw = entity == null ? 0.0f : entity.getYRot();
                String wool = WOOL[Math.floorMod(player.woolColour >= 0 ? player.woolColour : colourIndex++, WOOL.length)];

                poseStack.pushPose();
                poseStack.translate(x, y + (player.deadBody ? 0.28 : 0.0), z);
                poseStack.mulPose(Axis.YP.rotationDegrees(-yaw));
                poseStack.scale(1.18f,1.18f,1.18f);
                if(player.deadBody){
                    float progress=Math.min(1f,Math.max(0f,(System.currentTimeMillis()-player.deathTime)/570f));
                    poseStack.mulPose(Axis.XP.rotationDegrees(90*progress*progress));
                }
                Identifier bodyTexture = Identifier.fromNamespaceAndPath("minecraft", "textures/block/" + wool + "_wool.png");
                context.submitNodeCollector().submitCustomGeometry(poseStack, RenderTypes.entitySolid(bodyTexture),
                    (pose, out) -> {
                        box(out, pose, -0.34f, 0.18f, -0.24f, 0.34f, 1.12f, 0.24f);
                        box(out, pose, -0.28f, 1.02f, -0.22f, 0.28f, 1.38f, 0.22f);
                        box(out, pose, -0.49f, 0.48f, -0.15f, -0.30f, 0.98f, 0.15f);
                        box(out, pose, -0.29f, 0.00f, -0.20f, -0.04f, 0.28f, 0.20f);
                        box(out, pose, 0.04f, 0.00f, -0.20f, 0.29f, 0.28f, 0.20f);
                    });
                Identifier visorTexture = Identifier.fromNamespaceAndPath("minecraft", "textures/block/light_blue_stained_glass.png");
                context.submitNodeCollector().submitCustomGeometry(poseStack, RenderTypes.entitySolid(visorTexture),
                    (pose, out) -> box(out, pose, -0.23f, 0.78f, 0.235f, 0.23f, 1.08f, 0.285f));
                poseStack.popPose();
            }
        }
    }

    private static void box(VertexConsumer out, PoseStack.Pose pose,
                            float minX, float minY, float minZ,
                            float maxX, float maxY, float maxZ) {
        face(out, pose, minX,minY,maxZ, maxX,minY,maxZ, maxX,maxY,maxZ, minX,maxY,maxZ, 0,0,1);
        face(out, pose, maxX,minY,minZ, minX,minY,minZ, minX,maxY,minZ, maxX,maxY,minZ, 0,0,-1);
        face(out, pose, minX,minY,minZ, minX,minY,maxZ, minX,maxY,maxZ, minX,maxY,minZ, -1,0,0);
        face(out, pose, maxX,minY,maxZ, maxX,minY,minZ, maxX,maxY,minZ, maxX,maxY,maxZ, 1,0,0);
        face(out, pose, minX,maxY,maxZ, maxX,maxY,maxZ, maxX,maxY,minZ, minX,maxY,minZ, 0,1,0);
        face(out, pose, minX,minY,minZ, maxX,minY,minZ, maxX,minY,maxZ, minX,minY,maxZ, 0,-1,0);
    }

    private static void face(VertexConsumer out, PoseStack.Pose pose,
                             float x1,float y1,float z1, float x2,float y2,float z2,
                             float x3,float y3,float z3, float x4,float y4,float z4,
                             float nx,float ny,float nz) {
        vertex(out, pose, x1,y1,z1, 0,1,nx,ny,nz);
        vertex(out, pose, x2,y2,z2, 1,1,nx,ny,nz);
        vertex(out, pose, x3,y3,z3, 1,0,nx,ny,nz);
        vertex(out, pose, x4,y4,z4, 0,0,nx,ny,nz);
    }

    private static void vertex(VertexConsumer out, PoseStack.Pose pose,
                               float x,float y,float z, float u,float v,
                               float nx,float ny,float nz) {
        out.addVertex(pose, x, y, z).setColor(-1).setUv(u, v)
            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT)
            .setNormal(pose, nx, ny, nz);
    }
}
