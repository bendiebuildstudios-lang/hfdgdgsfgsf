package uk.bendiebuildstudios.partygames;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

/** Fixed-position local carnival countdown. No entities, explosions, packets or real firework items. */
final class CarnivalFireworkShow {
    private static final Identifier WHITE=Identifier.fromNamespaceAndPath("minecraft","textures/block/white_wool.png");
    private static final int[] COLORS={0xff4088,0xffc842,0x54e6ff,0xb46dff,0x6dff9c,0xff843b};
    private static final int CUES=10;
    private static Vec3 anchor,across;
    private static Object world;
    private static long started,deadline;
    private static int launches,bursts,twinkles;
    private CarnivalFireworkShow(){}
    private static long now(){return System.nanoTime()/1_000_000L;}
    static boolean visible(){return anchor!=null&&Minecraft.getInstance().level==world;}
    private static int reply(FabricClientCommandSource s,String text,boolean ok){s.sendFeedback(Component.literal((ok?"§a":"§c")+text));return ok?1:0;}
    private static int start(FabricClientCommandSource source,int sec){
        var mc=Minecraft.getInstance();if(mc.level==null||mc.player==null)return reply(source,"Enter a world first.",false);
        var p=mc.player;var look=p.getLookAngle();double dx=look.x,dz=look.z,length=Math.hypot(dx,dz);
        if(length<.01){double yaw=Math.toRadians(p.getYRot());dx=-Math.sin(yaw);dz=Math.cos(yaw);length=1;}
        dx/=length;dz/=length;anchor=new Vec3(p.getX()+20*dx,p.getY(),p.getZ()+20*dz);across=new Vec3(dz,0,-dx);
        world=mc.level;started=now();deadline=started+1000L*sec;launches=bursts=twinkles=0;
        return reply(source,"Carnival fireworks in "+sec+" seconds, anchored 20 blocks ahead. /fireworkshow stop cancels.",true);
    }
    private static void clear(){anchor=null;across=null;world=null;}
    static LiteralArgumentBuilder<FabricClientCommandSource> commands(){
        return ClientCommands.literal("fireworkshow").executes(c->start(c.getSource(),30))
            .then(ClientCommands.argument("seconds",IntegerArgumentType.integer(1,600)).executes(c->start(c.getSource(),IntegerArgumentType.getInteger(c,"seconds"))))
            .then(ClientCommands.literal("start").executes(c->start(c.getSource(),30)).then(ClientCommands.argument("seconds",IntegerArgumentType.integer(1,600)).executes(c->start(c.getSource(),IntegerArgumentType.getInteger(c,"seconds")))))
            .then(ClientCommands.literal("preview").executes(c->start(c.getSource(),5)))
            .then(ClientCommands.literal("stop").executes(c->{clear();return reply(c.getSource(),"Firework show stopped.",true);}));
    }
    private static Vec3 cue(int i){return anchor.add(across.scale((i%3-1)*6.5)).add(0,9+(i%2)*3,0);}
    static void tick(){
        if(anchor==null)return;if(!visible()||Minecraft.getInstance().player==null){clear();return;}
        long age=now()-deadline;if(age<0)return;if(age>12500){clear();return;}
        var mc=Minecraft.getInstance();
        if(launches<CUES&&age>=launches*880L){
            Vec3 p=cue(launches++);PartyGamesAudio.playMinecraftSound("entity.firework_rocket.launch",1f);
            for(int k=0;k<7;k++)mc.level.addParticle(ParticleTypes.FIREWORK,p.x,p.y-2+k*.28,p.z,0,.20,0);
        }
        if(bursts<CUES&&age>=bursts*880L+500){burst(mc,bursts++);PartyGamesAudio.playMinecraftSound("entity.firework_rocket.blast",1f);}
        if(twinkles<CUES&&age>=twinkles*880L+980){twinkles++;PartyGamesAudio.playMinecraftSound("entity.firework_rocket.twinkle",1.1f);}
    }
    private static void burst(Minecraft mc,int index){
        Vec3 c=cue(index);int type=index%5,col=COLORS[index%COLORS.length],alt=COLORS[(index+2)%COLORS.length];
        int count=type==0?72:64;
        for(int i=0;i<count;i++){
            double a=2*Math.PI*i/count,x,y,z=0;
            switch(type){
                case 0->{ // Mickey silhouette: one large head and two smaller ears.
                    int part=i/24;double theta=2*Math.PI*(i%24)/24.0,r=part==0?2.25:1.12;
                    x=(part==0?0:part==1?-1.67:1.67)+r*Math.cos(theta);y=(part==0?0:1.94)+r*Math.sin(theta);
                }
                case 1->{double u=1-2*(i+.5)/count,r=Math.sqrt(1-u*u),t=i*2.399963;x=3*r*Math.cos(t);y=3*u;z=3*r*Math.sin(t);}
                case 2->{double r=2.7*(i%2==0?1:.43);x=Math.cos(a)*r;y=Math.sin(a)*r;}
                case 3->{x=2.5*Math.cos(a);y=.9*Math.sin(a);z=1.4*Math.sin(a);}
                default->{x=2.25*Math.pow(Math.sin(a),3);y=(13*Math.cos(a)-5*Math.cos(2*a)-2*Math.cos(3*a)-Math.cos(4*a))*.17;}
            }
            Vec3 p=c.add(across.scale(x)).add(0,y,0).add(-across.z*z,0,across.x*z);
            mc.level.addParticle(new DustParticleOptions(i%3==0?alt:col,1.25f),p.x,p.y,p.z,0,.015,0);
            if(i%6==0)mc.level.addParticle(ParticleTypes.FIREWORK,p.x,p.y,p.z,across.x*x*.025,y*.025,across.z*x*.025);
        }
    }
    static void hud(GuiGraphicsExtractor g){
        if(!visible())return;var mc=Minecraft.getInstance();long remaining=deadline-now();int x=g.guiWidth()/2,y=32;
        String label=remaining>0?"FIREWORKS IN "+((remaining+999)/1000):"CARNIVAL FIREWORKS!";
        g.fill(x-77,y-4,x+77,y+17,0xC5101020);g.centeredText(mc.font,Component.literal(label),x,y+2,0xffffdf77);
    }
    static void render(LevelRenderContext context,PoseStack stack){
        if(!visible())return;var camera=context.levelState().cameraRenderState;if(camera==null||camera.pos==null||camera.pos.distanceToSqr(anchor)>16384)return;
        long time=now();double progress=Math.max(0,Math.min(1,(time-started)/(double)Math.max(1,deadline-started))),height=20-15*progress;
        double rotation=(time-started)*.035;stack.pushPose();stack.translate(anchor.x,anchor.y+height,anchor.z);stack.mulPose(Axis.YP.rotationDegrees((float)rotation));
        context.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entityTranslucent(WHITE),(pose,out)->{
            int rings=12,slices=24;double radius=2.65;
            for(int i=0;i<rings;i++)for(int j=0;j<slices;j++){
                double p0=-Math.PI/2+Math.PI*(i+.04)/rings,p1=-Math.PI/2+Math.PI*(i+.96)/rings;
                double a0=2*Math.PI*(j+.06)/slices,a1=2*Math.PI*(j+.94)/slices;
                int phase=(int)((time/175+j*3L+i*5L)%14),rgb=phase<3?0xffffff:phase<7?COLORS[(i+j)%COLORS.length]:0x9eacdf;
                int color=0xff000000|rgb;
                v(out,pose,radius,p0,a0,color);v(out,pose,radius,p1,a0,color);v(out,pose,radius,p1,a1,color);v(out,pose,radius,p0,a1,color);
                v(out,pose,radius,p0,a1,color);v(out,pose,radius,p1,a1,color);v(out,pose,radius,p1,a0,color);v(out,pose,radius,p0,a0,color);
            }
        });
        stack.popPose();
    }
    private static void v(VertexConsumer out,PoseStack.Pose pose,double r,double lat,double lon,int color){
        float x=(float)(r*Math.cos(lat)*Math.cos(lon)),y=(float)(r*Math.sin(lat)),z=(float)(r*Math.cos(lat)*Math.sin(lon));
        out.addVertex(pose,x,y,z).setColor(color).setUv(.5f,.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(15728880).setNormal(pose,0,1,0);
    }
}
