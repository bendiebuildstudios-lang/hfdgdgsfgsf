package uk.bendiebuildstudios.partygames;

import com.google.gson.JsonObject;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.math.Axis;
import java.util.*;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

/** Cosmetic launcher. Only local virtual geometry/audio; never creates actual entities, items,
 * explosions, damage, block changes or Minecraft server packets.
 */
public final class BendieFireworkLauncher {
    private static final Identifier SPARK_TEXTURE=Identifier.fromNamespaceAndPath("minecraft","textures/block/white_wool.png");
    private static final int LIGHT=15728880;
    private static final long IDLE=Long.MIN_VALUE;
    private static final Random RANDOM=new Random();
    private static final Map<String,Long> remoteLast=new HashMap<>();
    private static final Set<String> seen=new LinkedHashSet<>();
    private static volatile List<Shot> shots=List.of();
    private static volatile boolean equipped;
    private static Object world;
    private static long lastShot=IDLE;
    private static Consumer<JsonObject> sender=data->{};
    private BendieFireworkLauncher(){}
    private static long now(){return System.nanoTime()/1_000_000L;}
    private static final class Shot {
        final Identifier skin;final Vec3 origin;final float yaw;final long start,seed;final boolean local;
        boolean blasted,twinkled;
        Shot(Identifier skin,Vec3 origin,float yaw,long start,long seed,boolean local){this.skin=skin;this.origin=origin;this.yaw=yaw;this.start=start;this.seed=seed;this.local=local;}
    }
    /** Root integrates this with the mod's existing party relay, not the Minecraft server. */
    public static void setSender(Consumer<JsonObject> callback){sender=callback==null?data->{}:callback;}
    public static LiteralArgumentBuilder<FabricClientCommandSource> command(){
        return ClientCommands.literal("bendielauncher")
            .executes(c->set(c.getSource(),!equipped))
            .then(ClientCommands.literal("on").executes(c->set(c.getSource(),true)))
            .then(ClientCommands.literal("off").executes(c->set(c.getSource(),false)));
    }
    private static int set(FabricClientCommandSource src,boolean enable){
        var mc=Minecraft.getInstance();if(mc.level==null||mc.player==null){src.sendFeedback(Component.literal("§cJoin a world first."));return 0;}
        resetWorld();if(enable&&conflict()){src.sendFeedback(Component.literal("§cFinish or leave the active game/show before equipping the launcher."));return 0;}
        equipped=enable;
        src.sendFeedback(Component.literal(enable?"§bBendie Launcher equipped. Right-click to fire your skin's sparkly sky portrait. /bendielauncher to put it away.":"§eBendie Launcher put away."));
        return 1;
    }
    private static boolean conflict(){return SharedPartyGame.busy()||QuickDuelState.active()||PartyCheckersState.active()||PartyRhythmRide.active()||PartyMemoryFour.active()||PartyParade.active()||PartyNightShow.active()||PartyStageShow.active();}
    public static boolean equipped(){var mc=Minecraft.getInstance();return equipped&&mc.level!=null&&mc.level==world&&mc.player!=null&&!conflict();}
    /** First-person renderer can use this short visual kick, never a real player swing packet. */
    public static float shotProgress(){return equipped()&&lastShot!=IDLE?BendieFireworkGeometry.recoil(Math.max(0,now()-lastShot)):0;}
    private static void resetWorld(){
        Object next=Minecraft.getInstance().level;if(next==world)return;world=next;equipped=false;shots=List.of();lastShot=IDLE;remoteLast.clear();seen.clear();
    }
    public static boolean visible(){return world!=null&&world==Minecraft.getInstance().level&&!shots.isEmpty()&&!conflict();}
    /** Intercepts both attack/use when equipped; only use (right-click) creates the local effect. */
    public static boolean intercept(boolean rightClick){
        if(!equipped()||Minecraft.getInstance().gui.screen()!=null)return false;
        if(rightClick)launch();
        return true;
    }
    private static void launch(){
        var mc=Minecraft.getInstance();if(mc.player==null||mc.level==null)return;
        long time=now();if(!BendieFireworkGeometry.cooldownReady(lastShot,time))return;
        // This is the exact already loaded skin of the shooter, not a requested external URL.
        Identifier skin=mc.player.getSkin().body().texturePath();if(skin==null)return;
        Vec3 eye=mc.player.getEyePosition(1f);
        float yaw=mc.player.getYRot();if(!Float.isFinite(yaw))return;
        yaw=(yaw%360+360)%360;
        long seed=RANDOM.nextLong();String nonce=UUID.randomUUID().toString();
        lastShot=time;add(new Shot(skin,eye.add(0,-.25,0),yaw,time,seed,true));
        PartyGamesAudio.playMinecraftSound("entity.firework_rocket.launch",1.05f);
        if(PartyGamesRelayClient.isConnected()){
            var payload=new JsonObject();payload.addProperty("nonce",nonce);payload.addProperty("dimension",mc.level.dimension().toString());
            payload.addProperty("x",eye.x);payload.addProperty("y",eye.y);payload.addProperty("z",eye.z);payload.addProperty("yaw",yaw);
            payload.addProperty("seed",Long.toString(seed));
            try{sender.accept(payload);}catch(RuntimeException ignored){}
        }
    }
    private static void add(Shot shot){
        var copy=new ArrayList<>(shots);copy.removeIf(s->!BendieFireworkGeometry.active(Math.max(0,shot.start-s.start)));
        if(copy.size()>=BendieFireworkGeometry.MAX_SHOTS){
            int remove=-1;for(int i=0;i<copy.size();i++)if(!copy.get(i).local){remove=i;break;}
            if(remove<0&&!shot.local)return; // A nearby party effect may never evict a local one.
            copy.remove(remove<0?0:remove);
        }
        copy.add(shot);shots=List.copyOf(copy);
    }
    /** Optional existing party relay integration. Actor must correspond to a nearby real party
     * member's player entity in the same dimension. The packet cannot choose another skin.
     */
    public static void receive(String actor,JsonObject data){
        if(actor==null||actor.isBlank()||actor.length()>128||data==null||data.size()!=7)return;
        for(String k:List.of("nonce","dimension","x","y","z","yaw","seed"))if(!data.has(k)||!data.get(k).isJsonPrimitive())return;
        var copy=data.deepCopy();Minecraft.getInstance().execute(()->accept(actor,copy));
    }
    private static void accept(String actor,JsonObject data){
        try{
            var mc=Minecraft.getInstance();resetWorld();
            if(mc.level==null||mc.player==null||conflict()||!PartyGamesRelayClient.isConnected()||actor.equals(PartyGamesRelayClient.playerId())||
                !mc.level.dimension().toString().equals(data.get("dimension").getAsString()))return;
            var party=PartyGamesRelayClient.players().stream().filter(p->p.id().equals(actor)).findFirst().orElse(null);
            if(party==null||party.uuid()==null||party.uuid().isBlank())return;
            UUID uuid=UUID.fromString(party.uuid());
            AbstractClientPlayer other=mc.level.players().stream().filter(p->p.getUUID().equals(uuid)).findFirst().orElse(null);
            if(other==null||other==mc.player)return;
            String nonce=UUID.fromString(data.get("nonce").getAsString()).toString(),id=actor+"|"+nonce;
            if(seen.contains(id))return;
            double x=data.get("x").getAsDouble(),y=data.get("y").getAsDouble(),z=data.get("z").getAsDouble(),yaw=data.get("yaw").getAsDouble();
            if(!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(z)||!Double.isFinite(yaw)||Math.abs(x)>29_999_900||Math.abs(z)>29_999_900||Math.abs(y)>2048||yaw<0||yaw>=360)return;
            Vec3 eye=new Vec3(x,y,z);
            if(eye.distanceToSqr(other.getEyePosition(1f))>12.25||eye.distanceToSqr(mc.player.position())>4096)return;
            long time=now(),last=remoteLast.getOrDefault(actor,IDLE);
            if(!BendieFireworkGeometry.cooldownReady(last,time))return;
            remoteLast.entrySet().removeIf(e->time-e.getValue()>20_000);
            if(remoteLast.size()>=64&&!remoteLast.containsKey(actor))return;
            long seed=Long.parseLong(data.get("seed").getAsString());Identifier skin=other.getSkin().body().texturePath();if(skin==null)return;
            remoteLast.put(actor,time);seen.add(id);while(seen.size()>64)seen.remove(seen.iterator().next());
            add(new Shot(skin,eye.add(0,-.25,0),(float)yaw,time,seed,false));
        }catch(RuntimeException ignored){}
    }
    public static void tick(){
        resetWorld();if(world==null)return;if(conflict()){equipped=false;shots=List.of();return;}long time=now();
        var copy=new ArrayList<Shot>();for(Shot shot:shots){
            long age=time-shot.start;if(!BendieFireworkGeometry.active(age))continue;
            if(shot.local&&age>=BendieFireworkGeometry.RISE_MS&&!shot.blasted){shot.blasted=true;PartyGamesAudio.playMinecraftSound("entity.firework_rocket.blast",1f);}
            if(shot.local&&age>=BendieFireworkGeometry.RISE_MS+500&&!shot.twinkled){shot.twinkled=true;PartyGamesAudio.playMinecraftSound("entity.firework_rocket.twinkle",1.1f);}
            copy.add(shot);
        }
        shots=List.copyOf(copy);
    }
    public static void render(LevelRenderContext context,PoseStack stack){
        if(!visible())return;long time=now();
        var camera=context.levelState().cameraRenderState;if(camera==null||camera.pos==null)return;
        for(Shot shot:shots){long age=time-shot.start;if(!BendieFireworkGeometry.active(age)||camera.pos.distanceToSqr(shot.origin)>9216)continue;
            stack.pushPose();stack.translate(shot.origin.x,shot.origin.y,shot.origin.z);stack.mulPose(Axis.YP.rotationDegrees(-shot.yaw));
            context.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entityTranslucent(SPARK_TEXTURE),(pose,out)->{
                for(int i=0;i<42;i++){var p=BendieFireworkGeometry.trail(age,i,shot.seed);if(p!=null&&p.alpha()>.025)star(out,pose,p,i%3==0?0xffe0a4:0xd0edff);}
                if(age<BendieFireworkGeometry.RISE_MS){
                    var p=BendieFireworkGeometry.rocket(age);star(out,pose,new BendieFireworkGeometry.Point(p.x(),p.y(),p.z(),p.size()*1.4,p.alpha()),0xffffdf89);
                }else{
                    for(int i=0;i<BendieFireworkGeometry.SPARKS;i++){var p=BendieFireworkGeometry.glitter(age,i,shot.seed);if(p!=null&&p.alpha()>.025)star(out,pose,p,i%4==0?0xffdf9d:i%4==1?0xace8ff:0xfffaf1);}
                }
            });
            if(BendieFireworkGeometry.burst(age))
                context.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entityTranslucent(shot.skin),(pose,out)->{
                    // Each pixel is nine individual glowing squares with the exact corresponding
                    // texture coordinate; no giant flat image, skin downloads or invented colors.
                    for(boolean overlay:new boolean[]{false,true})for(int pixel=0;pixel<BendieFireworkGeometry.PIXELS;pixel++){
                        var uv=BendieFireworkGeometry.uv(pixel,overlay);
                        for(int sub=0;sub<BendieFireworkGeometry.DOTS_PER_PIXEL;sub++){
                            var p=BendieFireworkGeometry.dot(age,pixel,sub,shot.seed);
                            if(p==null||p.alpha()<.025)continue;
                            square(out,pose,p.x(),p.y(),p.z()-(overlay?.012:0),p.size(),uv.u(),uv.v(),alpha(p.alpha(),0xffffff));
                        }
                    }
                });
            stack.popPose();
        }
    }
    private static int alpha(double a,int rgb){return ((int)Math.round(Math.max(0,Math.min(1,a))*255)<<24)|(rgb&0xffffff);}
    private static void vertex(VertexConsumer o,PoseStack.Pose p,float x,float y,float z,float u,float v,int color){
        o.addVertex(p,x,y,z).setColor(color).setUv(u,v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LIGHT).setNormal(p,0,0,-1);
    }
    /** All dots lie in fixed near-facing world planes. UV centers sample one actual skin pixel. */
    private static void square(VertexConsumer out,PoseStack.Pose p,double x,double y,double z,double r,float u,float v,int color){
        float a=(float)(x-r),b=(float)(x+r),c=(float)(y-r),d=(float)(y+r),f=(float)z;
        vertex(out,p,b,c,f,u,v,color);vertex(out,p,a,c,f,u,v,color);vertex(out,p,a,d,f,u,v,color);vertex(out,p,b,d,f,u,v,color);
    }
    private static void star(VertexConsumer out,PoseStack.Pose p,BendieFireworkGeometry.Point s,int rgb){
        square(out,p,s.x(),s.y(),s.z(),s.size(),.5f,.5f,alpha(s.alpha(),rgb));
        if(s.size()>.07) square(out,p,s.x(),s.y(),s.z()-.004,s.size()*.45,.5f,.5f,alpha(s.alpha()*.80,0xffffff));
    }
}
