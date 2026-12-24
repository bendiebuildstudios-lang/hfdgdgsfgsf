package uk.bendiebuildstudios.partygames;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

/** Draws continuous map geometry and solid Among Us wool avatars in the world render pass. */
public final class PartyGamesWorldRenderer {
    private static final String[] WOOL = {"red","blue","green","yellow","purple","cyan","orange","pink","lime","magenta","light_blue","light_gray","gray","brown","black","white"};
    private static final int FULL_BRIGHT = 15728880;

    private PartyGamesWorldRenderer() {}

    public static void register() {
        LevelRenderEvents.AFTER_SOLID_FEATURES.register(PartyGamesWorldRenderer::render);
    }

    private static void render(LevelRenderContext context) {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null) return;

        boolean playingMap = PartyMinigameState.active()
            && (PartyMinigameState.game() == PartyMinigameState.Game.AMONG_US
                || PartyMinigameState.game() == PartyMinigameState.Game.HIDE_AND_SEEK);
        boolean amongUs = PartyMinigameState.active()
            && PartyMinigameState.game() == PartyMinigameState.Game.AMONG_US;
        boolean hotPotato = PartyMinigameState.active()
            && PartyMinigameState.game() == PartyMinigameState.Game.HOT_POTATO;
        boolean bingoCaller = PartyBingoNpc.visible();
        List<PartyMapEditor.Point> area = playingMap
            ? PartyMinigameState.mapArea() : PartyMapEditor.activeArea();
        if ((!playingMap && !PartyMapEditor.beacons() && !hotPotato && !bingoCaller) || (area.isEmpty() && !amongUs && !hotPotato && !bingoCaller)) return;

        Vec3 camera = context.gameRenderer().mainCamera().position();
        PoseStack poseStack = context.poseStack();
        poseStack.pushPose();
        poseStack.translate(-camera.x, -camera.y, -camera.z);
        if (!area.isEmpty() && (playingMap || PartyMapEditor.beacons())) {
            drawBlockHolograms(context, poseStack, client, area);
            drawBoundary(context, poseStack, area, client.level.getMaxY());
        }
        if (amongUs) drawAmongUsPlayers(context, poseStack, client);
        if (amongUs || PartyMapEditor.beacons()) drawAmongUsMapProps(context, poseStack);
        if (hotPotato) drawFloatingPotato(context, poseStack, client);
        if (bingoCaller) drawBingoCaller(context, poseStack);
        poseStack.popPose();
    }


    /**
     * Re-renders each recorded floor block with its real baked block model and texture.
     * The vertex tint turns the texture bright green while retaining its detail and
     * transparency, producing a filled hologram rather than a wireframe/particle effect.
     */
    private static void drawBlockHolograms(LevelRenderContext context, PoseStack poseStack,
                                           Minecraft client, List<PartyMapEditor.Point> area) {
        Identifier blockAtlas = Identifier.fromNamespaceAndPath("minecraft", "textures/atlas/blocks.png");
        context.submitNodeCollector().submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(blockAtlas),
            (pose, out) -> {
                PoseStack modelPose = new PoseStack();
                modelPose.mulPose(pose.pose());
                VertexConsumer green = new GreenHologramConsumer(out);
                for (PartyMapEditor.Point point : area) {
                    BlockPos pos = new BlockPos(point.x(), point.y(), point.z());
                    var state = client.level.getBlockState(pos);
                    if (state.isAir() || state.getRenderShape() != net.minecraft.world.level.block.RenderShape.MODEL) continue;
                    client.getBlockRenderer().renderBreakingTexture(state, pos, client.level, modelPose, green);
                }
            });
    }

    /** Multiplies the original block texture by a bright green tint and hologram alpha. */
    private static final class GreenHologramConsumer implements VertexConsumer {
        private final VertexConsumer delegate;

        private GreenHologramConsumer(VertexConsumer delegate) {
            this.delegate = delegate;
        }

        @Override public VertexConsumer addVertex(float x, float y, float z) {
            delegate.addVertex(x, y, z);
            return this;
        }

        @Override public VertexConsumer setColor(int red, int green, int blue, int alpha) {
            delegate.setColor(red * 35 / 255, green, blue * 35 / 255, alpha * 150 / 255);
            return this;
        }

        @Override public VertexConsumer setColor(int color) {
            int alpha = color >>> 24 & 255;
            int red = color >>> 16 & 255;
            int green = color >>> 8 & 255;
            int blue = color & 255;
            return setColor(red, green, blue, alpha);
        }

        @Override public VertexConsumer setUv(float u, float v) {
            delegate.setUv(u, v);
            return this;
        }

        @Override public VertexConsumer setUv1(int u, int v) {
            delegate.setUv1(u, v);
            return this;
        }

        @Override public VertexConsumer setUv2(int u, int v) {
            delegate.setUv2(u, v);
            return this;
        }

        @Override public VertexConsumer setNormal(float x, float y, float z) {
            delegate.setNormal(x, y, z);
            return this;
        }

        @Override public VertexConsumer setLineWidth(float width) {
            delegate.setLineWidth(width);
            return this;
        }
    }

    private static void drawBoundary(LevelRenderContext context, PoseStack poseStack,
                                     List<PartyMapEditor.Point> area, int maxY) {
        if (area.isEmpty()) return;
        int floorY = area.stream().mapToInt(PartyMapEditor.Point::y).min().orElse(0) + 1;
        double hologramY = floorY + 0.012;
        // Extend the perimeter into a proper selection-volume wireframe,
        // rather than drawing a nearly-flat floor lip.
        double edgeY = Math.max(floorY + 2.0, maxY);
        Set<Long> occupied = new HashSet<>();
        for (PartyMapEditor.Point point : area) occupied.add(column(point.x(), point.z()));
        Identifier hologramTexture = Identifier.fromNamespaceAndPath("minecraft", "textures/block/white_wool.png");
        context.submitNodeCollector().submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(hologramTexture), (pose, out) -> {
            for (PartyMapEditor.Point point : area) {
                int x=point.x(), z=point.z();
                floorVertex(out,pose,x,hologramY,z); floorVertex(out,pose,x,hologramY,z+1.0);
                floorVertex(out,pose,x+1.0,hologramY,z+1.0); floorVertex(out,pose,x+1.0,hologramY,z);
            }
        });
        context.submitNodeCollector().submitCustomGeometry(poseStack, RenderTypes.lines(), (pose, out) -> {
            for (PartyMapEditor.Point point : area) {
                int x=point.x(), z=point.z();
                gridLine(out,pose,x,hologramY+0.002,z,x+1.0,hologramY+0.002,z);
                gridLine(out,pose,x+1.0,hologramY+0.002,z,x+1.0,hologramY+0.002,z+1.0);
                gridLine(out,pose,x+1.0,hologramY+0.002,z+1.0,x,hologramY+0.002,z+1.0);
                gridLine(out,pose,x,hologramY+0.002,z+1.0,x,hologramY+0.002,z);
                if(!occupied.contains(column(x,z-1))) edge(out,pose,x,z,x+1.0,z,floorY,edgeY);
                if(!occupied.contains(column(x+1,z))) edge(out,pose,x+1.0,z,x+1.0,z+1.0,floorY,edgeY);
                if(!occupied.contains(column(x,z+1))) edge(out,pose,x+1.0,z+1.0,x,z+1.0,floorY,edgeY);
                if(!occupied.contains(column(x-1,z))) edge(out,pose,x,z+1.0,x,z,floorY,edgeY);
            }
        });
    }

    private static void gridLine(VertexConsumer out, PoseStack.Pose pose,
                                  double x1,double y1,double z1,double x2,double y2,double z2) {
        out.addVertex(pose,(float)x1,(float)y1,(float)z1).setColor(20,255,55,210)
            .setNormal(pose,0,1,0).setLineWidth(1.5f);
        out.addVertex(pose,(float)x2,(float)y2,(float)z2).setColor(20,255,55,210)
            .setNormal(pose,0,1,0).setLineWidth(1.5f);
    }

    private static void floorVertex(VertexConsumer out, PoseStack.Pose pose, double x, double y, double z) {
        out.addVertex(pose, (float)x, (float)y, (float)z)
            .setColor(20, 255, 55, 120).setUv(0.5f, 0.5f)
            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT)
            .setNormal(pose, 0.0f, 1.0f, 0.0f);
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

    /** Draws the passable potato as a small 3D item floating clearly above the holder's head. */
    private static void drawFloatingPotato(LevelRenderContext context, PoseStack poseStack, Minecraft client) {
        PartyMinigameState.PlayerState holder = PartyMinigameState.player(PartyMinigameState.potatoHolder());
        if (holder == null || !holder.alive) return;
        var entity = client.level.players().stream()
            .filter(p -> p.getName().getString().equals(holder.name)).findFirst().orElse(null);
        if (entity == null) return;
        drawPotatoHolderOutline(context, poseStack, entity);
        float bob = (float)Math.sin(client.level.getGameTime() * 0.12) * 0.06f;
        poseStack.pushPose();
        poseStack.translate(entity.getX(), entity.getY() + 2.22 + bob, entity.getZ());
        poseStack.mulPose(Axis.YP.rotationDegrees((client.level.getGameTime() * 2.5f) % 360.0f));
        Identifier potatoTexture = Identifier.fromNamespaceAndPath("minecraft", "textures/item/potato.png");
        context.submitNodeCollector().submitCustomGeometry(poseStack, RenderTypes.entitySolid(potatoTexture),
            (pose, out) -> {
                box(out, pose, -0.48f, -0.16f, -0.31f, 0.48f, 0.39f, 0.31f);
                box(out, pose, -0.09f, 0.36f, -0.09f, 0.09f, 0.56f, 0.09f);
            });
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

    /** Client-only stage caller preview: blocky animated host and a bright seven-segment number hologram. */
    private static void drawBingoCaller(LevelRenderContext context, PoseStack poseStack) {
        double x = PartyBingoNpc.x(), y = PartyBingoNpc.y(), z = PartyBingoNpc.z();
        float swing = PartyBingoNpc.armSwing();
        Identifier cloth = Identifier.fromNamespaceAndPath("minecraft", "textures/block/white_wool.png");
        poseStack.pushPose();
        poseStack.translate(x, y, z);
        poseStack.mulPose(Axis.YP.rotationDegrees(-PartyBingoNpc.yaw()));
        context.submitNodeCollector().submitCustomGeometry(poseStack, RenderTypes.entitySolid(cloth), (pose, out) -> {
            box(out, pose, -0.28f, 0.82f, -0.16f, 0.28f, 1.42f, 0.16f);
            box(out, pose, -0.22f, 0.18f, -0.13f, -0.03f, 0.82f, 0.13f);
            box(out, pose, 0.03f, 0.18f, -0.13f, 0.22f, 0.82f, 0.13f);
        });
        poseStack.pushPose();
        poseStack.translate(0.0, 1.42, 0.0);
        poseStack.mulPose(Axis.XP.rotationDegrees(PartyBingoNpc.headPitch()));
        context.submitNodeCollector().submitCustomGeometry(poseStack, RenderTypes.entitySolid(cloth),
            (pose, out) -> box(out, pose, -0.22f, 0.0f, -0.18f, 0.22f, 0.44f, 0.18f));
        Identifier eyeWool = Identifier.fromNamespaceAndPath("minecraft", "textures/block/black_wool.png");
        Identifier mouthWool = Identifier.fromNamespaceAndPath("minecraft", "textures/block/red_wool.png");
        context.submitNodeCollector().submitCustomGeometry(poseStack, RenderTypes.entitySolid(eyeWool),
            (pose, out) -> {
                box(out, pose, -0.145f, 0.245f, 0.181f, -0.065f, 0.325f, 0.205f);
                box(out, pose, 0.065f, 0.245f, 0.181f, 0.145f, 0.325f, 0.205f);
            });
        float mouthOpen = PartyBingoNpc.isSpeaking() && (System.currentTimeMillis() / 120L % 2L == 0L) ? 0.105f : 0.045f;
        context.submitNodeCollector().submitCustomGeometry(poseStack, RenderTypes.entitySolid(mouthWool),
            (pose, out) -> box(out, pose, -0.085f, 0.07f, 0.182f, 0.085f, 0.07f + mouthOpen, 0.207f));
        poseStack.popPose();
        poseStack.pushPose();
        poseStack.translate(-0.28, 1.34, 0.0);
        poseStack.mulPose(Axis.ZP.rotationDegrees(swing));
        context.submitNodeCollector().submitCustomGeometry(poseStack, RenderTypes.entitySolid(cloth),
            (pose, out) -> box(out, pose, -0.10f, -0.62f, -0.12f, 0.10f, 0.04f, 0.12f));
        poseStack.popPose();
        poseStack.pushPose();
        poseStack.translate(0.28, 1.34, 0.0);
        poseStack.mulPose(Axis.ZP.rotationDegrees(-swing));
        context.submitNodeCollector().submitCustomGeometry(poseStack, RenderTypes.entitySolid(cloth),
            (pose, out) -> box(out, pose, -0.10f, -0.62f, -0.12f, 0.10f, 0.04f, 0.12f));
        poseStack.popPose();
        poseStack.popPose();

        // One shared hologram panel shows every number called in this round.
        List<Integer> called = PartyGamesGameState.called;
        if (!called.isEmpty()) {
            poseStack.pushPose();
            poseStack.translate(x + 1.05, y + 3.25, z + 0.22);
            float digitWidth = 0.060f, digitHeight = 0.14f, digitGap = 0.014f;
            float numberWidth = digitWidth * 2 + digitGap;
            float columnGap = 0.055f;
            float totalWidth = 10 * numberWidth + 9 * columnGap;
            poseStack.translate(-totalWidth / 2.0, 0, 0);
            context.submitNodeCollector().submitCustomGeometry(poseStack, RenderTypes.lines(), (pose, out) -> {
                boolean[][] map = {
                    {true,true,true,true,true,true,false}, {false,true,true,false,false,false,false},
                    {true,true,false,true,true,false,true}, {true,true,true,true,false,false,true},
                    {false,true,true,false,false,true,true}, {true,false,true,true,false,true,true},
                    {true,false,true,true,true,true,true}, {true,true,true,false,false,false,false},
                    {true,true,true,true,true,true,true}, {true,true,true,true,false,true,true}
                };
                float[][] seg = {
                    {0,digitHeight, digitWidth,digitHeight}, {digitWidth,digitHeight, digitWidth,digitHeight*0.52f},
                    {digitWidth,digitHeight*0.52f, digitWidth,0}, {0,0, digitWidth,0},
                    {0,digitHeight*0.52f, 0,0}, {0,digitHeight, 0,digitHeight*0.52f},
                    {0,digitHeight*0.52f, digitWidth,digitHeight*0.52f}
                };
                for (int i = 0; i < called.size(); i++) {
                    String digits = Integer.toString(called.get(i));
                    int col = i % 10, row = i / 10;
                    float nx = col * (numberWidth + columnGap);
                    float ny = -row * 0.25f;
                    float dx = nx + (digits.length() == 1 ? digitWidth + digitGap : 0);
                    for (int d = 0; d < digits.length(); d++) {
                        int digit = digits.charAt(d) - '0';
                        float ox = dx + d * (digitWidth + digitGap);
                        for (int s = 0; s < 7; s++) if (map[digit][s]) {
                            float x1 = ox + seg[s][0], y1 = ny + seg[s][1];
                            float x2 = ox + seg[s][2], y2 = ny + seg[s][3];
                            out.addVertex(pose, x1, y1, 0).setColor(45, 245, 255, 255).setNormal(pose, 0, 0, 1).setLineWidth(2.4f);
                            out.addVertex(pose, x2, y2, 0).setColor(45, 245, 255, 255).setNormal(pose, 0, 0, 1).setLineWidth(2.4f);
                        }
                    }
                }
            });
            poseStack.popPose();
        }
    }

    /** Stable, block-model-style map markers: no particle emitters or random jitter. */
    private static void drawAmongUsMapProps(LevelRenderContext context, PoseStack poseStack) {
        var meeting = PartyMapEditor.activeMeetingButton();
        if (meeting != null) {
            Identifier redWool = Identifier.fromNamespaceAndPath("minecraft", "textures/block/red_wool.png");
            poseStack.pushPose();
            poseStack.translate(meeting.x(), meeting.y(), meeting.z());
            context.submitNodeCollector().submitCustomGeometry(poseStack, RenderTypes.entitySolid(redWool),
                (pose, out) -> box(out, pose, -1.0f, 0.04f, -1.0f, 2.0f, 0.52f, 2.0f));
            poseStack.popPose();
        }
        var lights = PartyMapEditor.activeLightsSwitch();
        if (lights != null) {
            Identifier grayWool = Identifier.fromNamespaceAndPath("minecraft", "textures/block/gray_wool.png");
            poseStack.pushPose();
            poseStack.translate(lights.x(), lights.y(), lights.z());
            context.submitNodeCollector().submitCustomGeometry(poseStack, RenderTypes.entitySolid(grayWool),
                (pose, out) -> box(out, pose, -1.0f, 0.15f, -0.16f, 2.0f, 2.35f, 0.18f));
            poseStack.popPose();
        }
        Identifier markerWool = Identifier.fromNamespaceAndPath("minecraft", "textures/block/white_wool.png");
        for (PartyMapEditor.Point task : PartyMapEditor.activeTasks()) {
            poseStack.pushPose();
            poseStack.translate(task.x() + 0.5, task.y() + 0.05, task.z() + 0.5);
            context.submitNodeCollector().submitCustomGeometry(poseStack, RenderTypes.entitySolid(markerWool),
                (pose, out) -> box(out, pose, -0.16f, 0.0f, -0.16f, 0.16f, 0.32f, 0.16f));
            poseStack.popPose();
        }
        Identifier roomWool = Identifier.fromNamespaceAndPath("minecraft", "textures/block/light_blue_wool.png");
        for (PartyMapEditor.Point room : PartyMapEditor.activeRooms()) {
            poseStack.pushPose();
            poseStack.translate(room.x() + 0.5, room.y() + 0.05, room.z() + 0.5);
            context.submitNodeCollector().submitCustomGeometry(poseStack, RenderTypes.entitySolid(roomWool),
                (pose, out) -> box(out, pose, -0.22f, 0.0f, -0.22f, 0.22f, 0.44f, 0.22f));
            poseStack.popPose();
        }
    }

    private static void drawAmongUsPlayers(LevelRenderContext context, PoseStack poseStack,
                                           Minecraft client) {
        int colourIndex = 0;
        for (PartyMinigameState.PlayerState player : PartyMinigameState.players()) {
            if (player.alive || player.deadBody) {
                var entity = client.level.players().stream()
                    .filter(p -> p.getName().getString().equals(player.name)).findFirst().orElse(null);
                boolean practiceBot = entity == null && player.id.startsWith("practice-bot") && client.player != null;
                if (entity == null && !player.deadBody && !practiceBot) continue;
                int botNumber=1;
                if(practiceBot){try{botNumber=Integer.parseInt(player.id.substring("practice-bot-".length()));}catch(RuntimeException ignored){}}
                double x = player.deadBody ? player.deadX : practiceBot ? player.botX : entity.getX();
                double y = player.deadBody ? player.deadY : practiceBot ? player.botY : entity.getY();
                double z = player.deadBody ? player.deadZ : practiceBot ? player.botZ : entity.getZ();
                float yaw = entity == null ? (practiceBot ? client.player.getYRot() : 0.0f) : entity.getYRot();
                String wool = WOOL[Math.floorMod(player.woolColour >= 0 ? player.woolColour : colourIndex++, WOOL.length)];

                poseStack.pushPose();
                poseStack.translate(x, y, z);
                poseStack.mulPose(Axis.YP.rotationDegrees(-yaw));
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
                Identifier whiteWool = Identifier.fromNamespaceAndPath("minecraft", "textures/block/white_wool.png");
                Identifier blackWool = Identifier.fromNamespaceAndPath("minecraft", "textures/block/black_wool.png");
                Identifier redWool = Identifier.fromNamespaceAndPath("minecraft", "textures/block/red_wool.png");
                context.submitNodeCollector().submitCustomGeometry(poseStack, RenderTypes.entitySolid(whiteWool),
                    (pose, out) -> {
                        box(out, pose, -0.19f, 1.16f, 0.245f, -0.07f, 1.27f, 0.30f);
                        box(out, pose, 0.07f, 1.16f, 0.245f, 0.19f, 1.27f, 0.30f);
                    });
                context.submitNodeCollector().submitCustomGeometry(poseStack, RenderTypes.entitySolid(blackWool),
                    (pose, out) -> {
                        box(out, pose, -0.145f, 1.18f, 0.301f, -0.09f, 1.245f, 0.315f);
                        box(out, pose, 0.09f, 1.18f, 0.301f, 0.145f, 1.245f, 0.315f);
                    });
                context.submitNodeCollector().submitCustomGeometry(poseStack, RenderTypes.entitySolid(redWool),
                    (pose, out) -> box(out, pose, -0.105f, 0.99f, 0.247f, 0.105f, 1.045f, 0.305f));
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
