package uk.bendiebuildstudios.partygames;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Client-only parade visuals. No entities, particles, blocks, or fireworks are sent to the server. */
public final class PartyParadeFinale {
    private static final int LIGHT=15728880;
    private static final double MYSTERY_SCALE=1.0;
    private static final Path FILE=FabricLoader.getInstance().getConfigDir().resolve("partygames-parade-clubhouse.properties");
    private static final Properties CENTERS=new Properties();
    private static boolean loaded,armed;
    private static String armedRoute="",armedWorld="",remoteRoute="",remoteWorld="",remoteSession="",remoteValue="";
    private static String actorSession="",faceSession="";
    private static Vec3 actorStart;
    private static boolean previewArrival;
    private static String previewRoute="",previewWorld="",remoteArrivalValue="";
    private static List<UUID> faces=List.of();
    private PartyParadeFinale(){}
    private static synchronized void load(){if(loaded)return;loaded=true;try(var in=Files.newInputStream(FILE)){CENTERS.load(in);}catch(Exception ignored){}}
    private static String key(String route,String world){return Base64.getUrlEncoder().withoutPadding().encodeToString((route+"\n"+world).getBytes(StandardCharsets.UTF_8));}
    private static Vec3 parseCenter(String value){
        if(value==null||value.length()>110)return null;
        try{String[] a=value.split(",",-1);if(a.length!=3)return null;
            double x=Double.parseDouble(a[0]),y=Double.parseDouble(a[1]),z=Double.parseDouble(a[2]);
            if(!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(z)||Math.abs(x)>30_000_000||Math.abs(z)>30_000_000||Math.abs(y)>4096)return null;
            return new Vec3(x,y,z);
        }catch(RuntimeException e){return null;}
    }
    private static String arrivalKey(String route,String world){return key(route,world)+".arrival";}
    static synchronized String exportArrival(String route,String world){
        load();var marker=ParadeArrival.parse(CENTERS.getProperty(arrivalKey(route,world),""));return marker==null?"":marker.encode();
    }
    private static synchronized ParadeArrival arrival(){
        String route=PartyParade.routeName(),world=PartyParade.worldKey();
        if(route.equals(remoteRoute)&&world.equals(remoteWorld)&&PartyParade.sessionId().equals(remoteSession)&&!remoteSession.isBlank())return ParadeArrival.parse(remoteArrivalValue);
        return ParadeArrival.parse(exportArrival(route,world));
    }
    static synchronized String finaleWarp(){var a=arrival();return a==null?"":a.warp();}
    public static synchronized String exportCenter(String route,String world){
        load();var a=ParadeArrival.parse(exportArrival(route,world));if(a!=null)return a.center();
        String value=CENTERS.getProperty(key(route,world),"");return parseCenter(value)==null?"":value;
    }
    private static void persist() throws java.io.IOException{
        Files.createDirectories(FILE.getParent());try(var out=Files.newOutputStream(FILE)){CENTERS.store(out,"Party Games parade clubhouse centres");}
    }
    static synchronized int setArrival(FabricClientCommandSource s){
        var p=Minecraft.getInstance().player;String route=PartyParade.routeName(),world=PartyParade.worldKey();
        if(p==null||route.isBlank()||world.isBlank()||PartyParade.active())return feedback(s,"Stop and select a parade route first.",false);
        load();try{var old=ParadeArrival.parse(exportArrival(route,world));
            var a=new ParadeArrival(p.getX(),p.getY(),p.getZ(),p.getYRot(),old==null?8:old.distance(),old==null?"castle":old.warp());
            CENTERS.setProperty(arrivalKey(route,world),a.encode());persist();previewArrival=true;previewRoute=route;previewWorld=world;
            return feedback(s,"Finale arrival saved. Centre is "+a.distance()+" blocks ahead. /parade clubhouse distance <4-64> adjusts it.",true);
        }catch(Exception e){return feedback(s,"Could not save finale arrival.",false);}
    }
    private static int feedback(FabricClientCommandSource s,String msg,boolean ok){s.sendFeedback(Component.literal((ok?"§a":"§e")+msg));return ok?1:0;}
    static synchronized int updateArrival(FabricClientCommandSource s,Double distance,String warp){
        String route=PartyParade.routeName(),world=PartyParade.worldKey();var a=ParadeArrival.parse(exportArrival(route,world));
        if(a==null||PartyParade.active())return feedback(s,"Mark the finale arrival while stopped first: /parade clubhouse arrival",false);
        try{a=distance!=null?a.withDistance(distance):a.withWarp(warp);CENTERS.setProperty(arrivalKey(route,world),a.encode());persist();
            return feedback(s,"Finale arrival updated. Centre "+a.distance()+" blocks ahead, /warp "+a.warp()+".",true);
        }catch(Exception e){return feedback(s,"Invalid arrival setting.",false);}
    }
    static synchronized int togglePreview(FabricClientCommandSource s){
        if(PartyParade.active()||arrival()==null)return feedback(s,"Mark the finale arrival while stopped first.",false);
        previewRoute=PartyParade.routeName();previewWorld=PartyParade.worldKey();previewArrival=!previewArrival;
        return feedback(s,previewArrival?"Finale marker preview visible.":"Finale marker preview hidden.",true);
    }
    static synchronized void hidePreview(){previewArrival=false;}
    static synchronized boolean arrivalPreview(){return previewArrival&&!PartyParade.active()&&previewRoute.equals(PartyParade.routeName())&&previewWorld.equals(PartyParade.worldKey());}
    /** Called only from the validated parade-host snapshot. Never overwrite the developer's local save. */
    static synchronized void applyCenter(String route,String world,String value,String arrival){
        remoteRoute=route;remoteWorld=world;remoteSession=PartyParade.sessionId();remoteValue=parseCenter(value)==null?"":value;
        var mark=ParadeArrival.parse(arrival);remoteArrivalValue=mark==null?"":mark.encode();if(mark!=null)remoteValue=mark.center();
    }
    private static synchronized Vec3 center(){
        String route=PartyParade.routeName(),world=PartyParade.worldKey();
        if(route.equals(remoteRoute)&&world.equals(remoteWorld)&&PartyParade.sessionId().equals(remoteSession)&&!remoteSession.isBlank())return parseCenter(remoteValue);
        return parseCenter(exportCenter(route,world));
    }
    static synchronized Vec3 audioCenter(){return center();}
    public static synchronized int armClubhouse(FabricClientCommandSource source){
        if(!PartyGamesClient.authorizedDeveloper())return 0;
        String route=PartyParade.routeName(),world=PartyParade.worldKey();
        if(route==null||route.isBlank()||world==null||world.isBlank()){source.sendFeedback(Component.literal("§cSelect a parade route in this world first."));return 0;}
        armed=true;armedRoute=route;armedWorld=world;
        source.sendFeedback(Component.literal("§eMiddle-click the ground block for the clubhouse centre."));return 1;
    }
    public static synchronized int setClubhouse(FabricClientCommandSource source){
        if(!PartyGamesClient.authorizedDeveloper())return 0;
        String message=saveLookedAt(PartyParade.routeName(),PartyParade.worldKey());
        source.sendFeedback(Component.literal(message));return message.startsWith("§a")?1:0;
    }
    public static synchronized boolean handleMiddleClick(){
        if(!armed)return false;
        if(!PartyGamesClient.authorizedDeveloper()){armed=false;return false;}
        var mc=Minecraft.getInstance();
        if(!armedRoute.equals(PartyParade.routeName())||!armedWorld.equals(PartyParade.worldKey())){armed=false;return false;}
        String message=saveLookedAt(armedRoute,armedWorld);
        if(message.startsWith("§a"))armed=false;
        if(mc.player!=null)mc.player.sendSystemMessage(Component.literal(message));return true;
    }
    /** Explicit reset affects only the selected route and currently connected world. */
    public static synchronized int clearClubhouse(FabricClientCommandSource source){
        if(!PartyGamesClient.authorizedDeveloper())return 0;
        String route=PartyParade.routeName(),world=PartyParade.worldKey();
        if(route==null||route.isBlank()||world==null||world.isBlank()){source.sendFeedback(Component.literal("§cSelect a parade route first."));return 0;}
        load();CENTERS.remove(key(route,world));CENTERS.remove(arrivalKey(route,world));armed=false;previewArrival=false;
        if(route.equals(remoteRoute)&&world.equals(remoteWorld)){remoteValue="";remoteSession="";}
        try{Files.createDirectories(FILE.getParent());try(var out=Files.newOutputStream(FILE)){CENTERS.store(out,"Party Games parade clubhouse centres");}}
        catch(Exception e){source.sendFeedback(Component.literal("§cCould not clear the clubhouse centre."));return 0;}
        source.sendFeedback(Component.literal("§aClubhouse centre cleared for "+route+" in this world."));return 1;
    }
    /** A missing developer marker must not create a three-minute invisible tail. */
    public static synchronized long showTailMillis(){return center()==null?14_000:ParadeFinaleTiming.END;}
    public static synchronized long performanceTailMillis(){return center()==null?14_000:ParadeFinaleTiming.BALLOON_GONE;}
    private static String saveLookedAt(String route,String world){
        var mc=Minecraft.getInstance();
        if(route==null||route.isBlank()||world==null||world.isBlank())return "§cSelect a parade route first.";
        if(!(mc.hitResult instanceof BlockHitResult hit)||hit.getType()!=HitResult.Type.BLOCK)return "§cLook at a ground block first.";
        var p=hit.getBlockPos();String value=(p.getX()+.5)+","+(p.getY()+1.0)+","+(p.getZ()+.5);
        load();CENTERS.setProperty(key(route,world),value);CENTERS.remove(arrivalKey(route,world));previewArrival=false;remoteSession="";
        try{Files.createDirectories(FILE.getParent());try(var out=Files.newOutputStream(FILE)){CENTERS.store(out,"Party Games parade clubhouse centres");}}
        catch(Exception e){return "§cCould not save clubhouse centre.";}
        return "§aClubhouse centre saved for "+route+" at "+p.getX()+", "+(p.getY()+1)+", "+p.getZ()+".";
    }
    private static long clubAge(){return PartyParade.elapsed()-PartyParade.clubhouseStartMs();}
    public static synchronized boolean clubhouseActive(){return PartyParade.active()&&center()!=null&&clubAge()>=0;}
    /** First fallback is Mickey's position at the shared clubhouse start time. */
    public static synchronized Vec3 actorPosition(Vec3 fallback){
        if(!clubhouseActive())return fallback;
        Vec3 c=center();String session=PartyParade.sessionId();
        if(actorStart==null||!session.equals(actorSession)){var a=arrival();actorStart=a==null?fallback:new Vec3(a.x(),a.y(),a.z());actorSession=session;}
        long age=clubAge();
        if(!ParadeFinaleTiming.castVisible(age,0))return null; // departed basket
        return mickeyPosition(c,actorStart,age);
    }
    public static synchronized boolean mickeyWaving(){long age=clubAge();return clubhouseActive()&&(ParadeFinaleTiming.castWaving(age,0)||age>=ParadeFinaleTiming.SWITCH_PULL-400&&age<ParadeFinaleTiming.SWITCH_PULL+700);}
    public static synchronized float mickeyHeading(float fallback){
        if(!clubhouseActive()||actorStart==null||!actorSession.equals(PartyParade.sessionId()))return fallback;
        Vec3 c=center();if(c==null)return fallback;
        long age=clubAge();Vec3 pos=mickeyPosition(c,actorStart,age);
        float angle=clubAngle(c,actorStart);
        if(age>=ParadeFinaleTiming.SWITCH_ENTER&&age<ParadeFinaleTiming.REVERSE){Vec3 next=castWorld(c,actorStart,age+75,0);if(Math.hypot(next.x-pos.x,next.z-pos.z)>.001)return (float)-Math.toDegrees(Math.atan2(next.x-pos.x,next.z-pos.z));return -angle-90;}
        if(age>=ParadeFinaleTiming.boardEnd(0)||age>=ParadeFinaleTiming.gangIn(0)+ParadeFinaleTiming.GANG_WALK&&age<ParadeFinaleTiming.boardStart(0))return -angle;
        Vec3 target=age>=ParadeFinaleTiming.boardStart(0)
            ?localWorld(c,angle,7.1*ParadeFinaleTiming.CLUB_SCALE,.35,5.7*ParadeFinaleTiming.CLUB_SCALE):c;
        return (float)(-Math.toDegrees(Math.atan2(target.x-pos.x,target.z-pos.z)));
    }
    private static float clubAngle(Vec3 c,Vec3 from){return (float)Math.toDegrees(Math.atan2(from.x-c.x,from.z-c.z));}
    private static Vec3 localWorld(Vec3 c,float angle,double x,double y,double z){
        double r=Math.toRadians(angle),cos=Math.cos(r),sin=Math.sin(r);
        return new Vec3(c.x+x*cos+z*sin,c.y+y,c.z-x*sin+z*cos);
    }
    /** Local basket translation. This is the same deterministic path used by the render and actor. */
    private static Vec3 balloonLocal(long age){
        var p=ParadeFinaleTiming.balloonPose(age);return new Vec3(p.x(),p.y(),p.z());
    }
    private static Vec3 mickeyPosition(Vec3 c,Vec3 from,long age){
        Vec3 stop=approach(c,from);
        if(age<ParadeFinaleTiming.SPELL+1000)return lerp(from,stop,ParadeFinaleTiming.walk(age));
        return castWorld(c,from,age,0);
    }
    private static Vec3 castWorld(Vec3 c,Vec3 from,long age,int member){
        var p=ParadeFinaleTiming.castPose(age,member);
        return localWorld(c,clubAngle(c,from),p.x(),p.y(),p.z());
    }
    record GangActor(String role,Vec3 position,float heading,float swing){}
    static synchronized List<GangActor> gangActors(){
        if(!clubhouseActive()||actorStart==null||!actorSession.equals(PartyParade.sessionId()))return List.of();
        Vec3 c=center();long age=clubAge();float angle=clubAngle(c,actorStart);
        var result=new ArrayList<GangActor>();
        for(int i=1;i<ParadeFinaleTiming.CAST_COUNT;i++){
            if(!ParadeFinaleTiming.castVisible(age,i))continue;
            Vec3 pos=castWorld(c,actorStart,age,i);
            Vec3 ahead=castWorld(c,actorStart,age+80,i);
            float heading=-angle;
            if(age<ParadeFinaleTiming.boardEnd(i)&&Math.hypot(ahead.x-pos.x,ahead.z-pos.z)>.001)
                heading=(float)(-Math.toDegrees(Math.atan2(ahead.x-pos.x,ahead.z-pos.z)));
            float swing=ParadeFinaleTiming.castWaving(age,i)?(float)(.5+.48*Math.sin(age*.014+i)):.12f;
            result.add(new GangActor(ParadeFinaleTiming.GANG_ROLES[i],pos,heading,swing));
        }
        return result;
    }
    private static Vec3 approach(Vec3 c,Vec3 from){
        double dx=from.x-c.x,dz=from.z-c.z,d=Math.hypot(dx,dz);
        if(d<.01){dx=0;dz=1;d=1;}
        return new Vec3(c.x+dx/d*5.4*ParadeFinaleTiming.CLUB_SCALE,c.y,c.z+dz/d*5.4*ParadeFinaleTiming.CLUB_SCALE);
    }
    private static Vec3 lerp(Vec3 a,Vec3 b,double t){return new Vec3(a.x+(b.x-a.x)*t,a.y+(b.y-a.y)*t,a.z+(b.z-a.z)*t);}
    public static boolean visible(){return PartyParade.active()||arrivalPreview();}
    public static synchronized void render(LevelRenderContext ctx,PoseStack stack){
        if(!PartyParade.active()){
            if(arrivalPreview()){
                var a=arrival();if(a!=null){var c=parseCenter(a.center());
                    stack.pushPose();stack.translate(a.x(),a.y()+.08,a.z());boxes(ctx,stack,"lime",b(-.5,0,-.5,.5,.08,.5),b(-.08,0,-.08,.08,2,.08));stack.popPose();
                    stack.pushPose();stack.translate(c.x,c.y+.06,c.z);stack.mulPose(Axis.YP.rotationDegrees(180-a.yaw()));stack.scale((float)ParadeFinaleTiming.CLUB_SCALE,1f,(float)ParadeFinaleTiming.CLUB_SCALE);for(int side:new int[]{-1,1}){boxes(ctx,stack,"yellow",b(-4.5,0,side*3.8-.08,4.5,.10,side*3.8+.08),b(side*4.5-.08,0,-3.8,side*4.5+.08,.10,3.8));}boxes(ctx,stack,"red",b(-.1,0,-.1,.1,2,.1));stack.popPose();
                    for(int n=1;n<a.distance();n++){double q=n/a.distance();stack.pushPose();stack.translate(a.x()+(c.x-a.x())*q,a.y()+.15,a.z()+(c.z-a.z())*q);boxes(ctx,stack,"light_blue",b(-.10,0,-.10,.10,.10,.10));stack.popPose();}
                }
            }return;
        }
        long elapsed=PartyParade.elapsed();
        double offset=PartyParade.mysteryOffset();
        if(PartyParade.progressAt(elapsed,offset)>0){
            var p=PartyParade.poseAt(elapsed,offset);
            // Keep the float at the terminus while its last cosmetic bursts are visible.
            if(p==null&&elapsed>=PartyParade.fireworksStartMs()&&elapsed<PartyParade.fireworksStartMs()+8000)p=PartyParade.endPose();
            if(p!=null){stack.pushPose();stack.translate(p.x(),p.y(),p.z());stack.mulPose(Axis.YP.rotationDegrees((float)-p.yaw()));
            drawSurpriseFloat(ctx,stack);stack.popPose();}
        }
        long start=PartyParade.fireworksStartMs();
        for(int n=0;n<ParadeFinaleTiming.BURSTS;n++){
            long age=ParadeFinaleTiming.burstAge(elapsed,start,n);
            if(ParadeFinaleTiming.burstVisible(age))drawBurst(ctx,stack,age,n,start+n*ParadeFinaleTiming.BURST_SPACING,offset);
        }
        if(clubhouseActive())drawClubhouseScene(ctx,stack,center(),clubAge());
    }
    public static synchronized void renderHud(GuiGraphicsExtractor g){
        if(!clubhouseActive())return;
        int caller=ParadeFinaleTiming.rollCaller(clubAge());
        if(caller<0&&!ParadeFinaleTiming.spell(clubAge()))return;
        var mc=Minecraft.getInstance();
        int w=g.guiWidth(),h=g.guiHeight();
        String phrase=caller<0?"miska muska Mickey Mouse":switch(caller){case 0->"Mickey!";case 1->"Minnie!";case 2->"Donald!";case 3->"Daisy!";case 4->"Goofy!";default->"Pluto!";};
        float scale=Math.max(1.0f,Math.min(3.3f,(w-18f)/Math.max(1,mc.font.width(phrase))));
        g.pose().pushMatrix();g.pose().translate(w*.5f,h*.30f);g.pose().scale(scale,scale);
        // Crisp pale gold lettering with a dark shadow, not a musical or spoken clip.
        g.centeredText(mc.font,Component.literal(phrase),1,1,0xff252047);
        g.centeredText(mc.font,Component.literal(phrase),0,0,0xffffdf75);
        g.pose().popMatrix();
    }
    private static Identifier wool(String color){return Identifier.fromNamespaceAndPath("minecraft","textures/block/"+color+"_wool.png");}
    private static void boxes(LevelRenderContext ctx,PoseStack stack,String color,float[]... shapes){
        ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entitySolid(wool(color)),(pose,out)->{for(var b:shapes)box(out,pose,b[0],b[1],b[2],b[3],b[4],b[5]);});
    }
    private static float[] b(double x,double y,double z,double X,double Y,double Z){return new float[]{(float)x,(float)y,(float)z,(float)X,(float)Y,(float)Z};}
    /** The identity of this float's costumed guest is intentionally not announced. */
    private static void drawSurpriseFloat(LevelRenderContext ctx,PoseStack stack){
        stack.scale((float)MYSTERY_SCALE,(float)MYSTERY_SCALE,(float)MYSTERY_SCALE);
        boxes(ctx,stack,"cyan",b(-2.2,.35,-3.2,2.2,1.0,3.2),b(-1.9,1,-2.8,1.9,1.22,2.8));
        boxes(ctx,stack,"yellow",b(-2.3,.98,-3.3,2.3,1.15,3.3),b(-2.15,.22,-3.15,2.15,.36,3.15),
            b(-2.05,1.15,-2.85,-1.85,1.55,2.85),b(1.85,1.15,-2.85,2.05,1.55,2.85));
        boxes(ctx,stack,"black",b(-2.45,.0,-2.35,-2.05,.78,-1.35),b(2.05,0,-2.35,2.45,.78,-1.35),
            b(-2.45,0,1.35,-2.05,.78,2.35),b(2.05,0,1.35,2.45,.78,2.35));
        boxes(ctx,stack,"light_blue",b(-1.5,1.22,-2.3,1.5,1.48,2.2),b(-.75,1.5,-.8,.75,1.75,.8));
        // Star-shaped lanterns and theatrical riser.
        for(int side:new int[]{-1,1})for(int i=0;i<3;i++){
            double x=side*1.7,z=-2+i*2;
            boxes(ctx,stack,"white",b(x-.11,1.4,z-.11,x+.11,1.92,z+.11),b(x-.25,1.61,z-.1,x+.25,1.73,z+.10));
        }
        stack.pushPose();stack.translate(0,1.65,0);
        // Handcrafted wool costume and facial silhouette; no external skin downloads.
        boxes(ctx,stack,"brown",b(-.37,0,-.25,-.05,.25,.44),b(.05,0,-.25,.37,.25,.44),b(-.34,1.82,-.24,.34,2.18,.27));
        boxes(ctx,stack,"orange",b(-.27,.22,-.13,-.07,.70,.13),b(.07,.22,-.13,.27,.70,.13),b(-.3,1.75,-.21,.3,2.24,.22),b(-.09,1.91,.19,.09,2.01,.55));
        boxes(ctx,stack,"red",b(-.38,.68,-.24,.38,1.08,.24),b(-.23,1.04,-.23,-.11,1.5,-.16),b(.11,1.04,-.23,.23,1.5,-.16),b(.20,2.40,-.03,.28,2.83,.10));
        boxes(ctx,stack,"yellow",b(-.34,1.08,-.23,.34,1.75,.23),b(-.50,1.28,-.17,-.32,1.62,.18),b(.32,1.28,-.17,.50,1.62,.18),
            b(-.40,2.19,-.34,.40,2.31,.34),b(-.28,2.31,-.23,.28,2.49,.23));
        boxes(ctx,stack,"blue",b(-.22,1.54,.23,-.04,1.72,.30),b(.04,1.54,.23,.22,1.72,.30),b(-.05,1.59,.22,.05,1.67,.33),b(-.29,2.30,-.24,.29,2.35,.24));
        boxes(ctx,stack,"white",b(-.53,1.12,-.16,-.30,1.30,.18),b(.30,1.12,-.16,.53,1.30,.18),b(-.22,2.04,.221,-.09,2.16,.255),b(.09,2.04,.221,.22,2.16,.255));
        boxes(ctx,stack,"black",b(-.16,2.06,.256,-.10,2.14,.275),b(.10,2.06,.256,.16,2.14,.275),b(-.12,1.79,.224,.12,1.83,.25));
        stack.popPose();
    }

    private static void resolveFaces(){
        var mc=Minecraft.getInstance();String session=PartyParade.sessionId();
        if(faceSession.equals(session)&&!faces.isEmpty())return;
        LinkedHashSet<UUID> found=new LinkedHashSet<>();
        if(PartyGamesRelayClient.isConnected())for(var p:PartyGamesRelayClient.players())try{
            if(p.id().equals(PartyGamesRelayClient.playerId())&&mc.player!=null)found.add(mc.player.getUUID());
            else if(p.uuid()!=null)found.add(UUID.fromString(p.uuid()));
        }catch(IllegalArgumentException ignored){}
        if(found.isEmpty()&&mc.player!=null)found.add(mc.player.getUUID());
        faces=List.copyOf(found);faceSession=session;
    }
    private static Identifier skin(int index){
        resolveFaces();var mc=Minecraft.getInstance();if(faces.isEmpty())return null;
        UUID id=faces.get(index%faces.size());
        if(mc.player!=null&&mc.player.getUUID().equals(id))return mc.player.getSkin().body().texturePath();
        if(mc.level!=null)for(var p:mc.level.players())if(p.getUUID().equals(id))return p.getSkin().body().texturePath();
        if(mc.getConnection()!=null){var info=mc.getConnection().getPlayerInfo(id);if(info!=null)return info.getSkin().body().texturePath();}
        // Profile IDs are enough for the local vanilla default; never call an external skin service.
        return DefaultPlayerSkin.get(id).body().texturePath();
    }
    private static void drawBurst(LevelRenderContext ctx,PoseStack stack,long age,int index,long launch,double offset){
        var p=PartyParade.poseAt(launch,offset);if(p==null)p=PartyParade.endPose();if(p==null)return;
        double heading=Math.toRadians(p.yaw()),side=(index%2==0?-1:1)*(1.25+(index/2)*.9);
        double x=p.x()+Math.cos(heading)*side,z=p.z()-Math.sin(heading)*side,y=p.y()+4.2;
        double top=8.0+(index%2)*1.5;
        if(age<ParadeFinaleTiming.LAUNCH){
            double t=age/(double)ParadeFinaleTiming.LAUNCH;
            stack.pushPose();stack.translate(x,y+top*t,z);
            for(int i=0;i<5;i++)boxes(ctx,stack,i%2==0?"yellow":"white",b(-.07,-i*.24,-.07,.07,.15-i*.24,.07));
            stack.popPose();return;
        }
        Identifier tex=skin(index);if(tex==null)return;
        double spread=ParadeFinaleTiming.pixelSpread(age),fade=ParadeFinaleTiming.fade(age);
        stack.pushPose();stack.translate(x,y+top,z);
        Vec3 camera=ctx.gameRenderer().mainCamera().position();
        stack.mulPose(Axis.YP.rotationDegrees((float)Math.toDegrees(Math.atan2(camera.x-x,camera.z-z))));
        // 64 individually spaced wool-like cubes sampling exactly one pixel of the player's face.
        float step=(float)(.45*(.15+.85*spread)),tile=(float)(step*.90*Math.max(.02,fade));
        ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entitySolid(tex),(pose,out)->{
            for(int row=0;row<8;row++)for(int col=0;col<8;col++){
                float px=(col-3.5f)*step,py=(3.5f-row)*step;
                float q=(float)((1-spread)*Math.sin((col+row*8)*1.71)*.38);
                float u1=(8+col+.07f)/64f,v1=(8+row+.07f)/64f,u2=(9+col-.07f)/64f,v2=(9+row-.07f)/64f;
                pixelCube(out,pose,px-tile/2,py-tile/2,q,px+tile/2,py+tile/2,q+tile*.48f,u1,v1,u2,v2);
            }
        });
        ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entityTranslucent(tex),(pose,out)->{
            for(int row=0;row<8;row++)for(int col=0;col<8;col++){
                float px=(col-3.5f)*step,py=(3.5f-row)*step,q=(float)((1-spread)*Math.sin((col+row*8)*1.71)*.38)+tile*.48f+.005f;
                quad(out,pose,px-tile/2,py-tile/2,q,px+tile/2,py+tile/2,q,(40+col+.07f)/64f,(8+row+.07f)/64f,(41+col-.07f)/64f,(9+row-.07f)/64f,255);
            }
        });
        stack.popPose();
        // A ring of decorative sparkling block fragments expands around each head.
        for(int i=0;i<12;i++){
            double a=i*Math.PI/6,r=.6+3.1*spread;
            stack.pushPose();stack.translate(x+Math.cos(a)*r,y+top+Math.sin(a)*r,z);
            float q=(float)(.10*fade);boxes(ctx,stack,i%3==0?"yellow":i%3==1?"pink":"light_blue",b(-q,-q,-q,q,q,q));stack.popPose();
        }
    }

    private static void drawClubhouseScene(LevelRenderContext ctx,PoseStack stack,Vec3 c,long age){
        var marker=arrival();
        Vec3 from=actorStart!=null&&actorSession.equals(PartyParade.sessionId())?actorStart:marker!=null?new Vec3(marker.x(),marker.y(),marker.z()):new Vec3(c.x,c.y,c.z+8);
        float angle=clubAngle(c,from);
        if(ParadeFinaleTiming.wand(age)&&ParadeFinaleTiming.castVisible(age,0)){
            Vec3 m=lerp(from,approach(c,from),ParadeFinaleTiming.walk(age));
            stack.pushPose();stack.translate(m.x,m.y+1.05,m.z);stack.mulPose(Axis.YP.rotationDegrees(angle+180));
            stack.translate(.35,.15,.12);stack.mulPose(Axis.ZP.rotationDegrees((float)(-30+27*Math.sin(age/110.0))));
            boxes(ctx,stack,"white",b(-.025,0,-.025,.025,.75,.025));
            boxes(ctx,stack,"yellow",b(-.11,.70,-.05,.11,.77,.05),b(-.04,.62,-.05,.04,.88,.05));
            stack.popPose();
        }
        // Sorcerer Mickey's blue pointed wizard hat follows his native NPC
        // throughout the spell and the house-building beat.
        if(age>=ParadeFinaleTiming.WALK&&age<ParadeFinaleTiming.LANDED+250&&ParadeFinaleTiming.castVisible(age,0)){
            Vec3 m=mickeyPosition(c,from,age);
            stack.pushPose();stack.translate(m.x,m.y+1.77,m.z);stack.mulPose(Axis.YP.rotationDegrees(-mickeyHeading(0)));
            boxes(ctx,stack,"blue",b(-.39,0,-.36,.39,.10,.36),b(-.30,.10,-.29,.30,.34,.29),b(-.23,.34,-.23,.23,.52,.23),
                b(-.15,.52,-.16,.19,.70,.16),b(-.075,.70,-.10,.14,.90,.10),b(.005,.90,-.055,.11,1.02,.055));
            boxes(ctx,stack,"yellow",b(-.06,.29,.295,.06,.41,.316),b(-.13,.33,.295,.13,.37,.316),
                b(-.04,.20,-.295,.04,.40,-.276),b(-.12,.27,-.315,.12,.33,-.276));
            boxes(ctx,stack,"white",b(-.13,.55,.161,.01,.62,.18),b(-.14,.45,.161,-.08,.55,.18),b(-.10,.43,.161,.01,.48,.18),
                b(.202,.39,-.04,.225,.48,.04),b(.202,.42,-.10,.225,.45,.10));
            stack.popPose();
        }
        stack.pushPose();stack.translate(c.x,c.y,c.z);stack.mulPose(Axis.YP.rotationDegrees(angle));
        if(age>=ParadeFinaleTiming.DOORS&&age<ParadeFinaleTiming.DOORS_GONE){
            double q=ParadeFinaleTiming.doors(age),open=ParadeFinaleTiming.smooth((age-ParadeFinaleTiming.SPELL)/1400.0),fly=ParadeFinaleTiming.doorsFly(age);
            for(int side:new int[]{-1,1}){
                stack.pushPose();stack.translate(side*(8.5-7.15*q+18*fly)*ParadeFinaleTiming.CLUB_SCALE,.15+1.1*(1-q)+10*fly,(3.4+2.6*(1-q)+3*fly)*ParadeFinaleTiming.CLUB_SCALE);
                stack.mulPose(Axis.YP.rotationDegrees((float)(side*(78*open+235*fly))));
                stack.mulPose(Axis.ZP.rotationDegrees((float)(side*115*fly)));
                boxes(ctx,stack,side<0?"yellow":"light_blue",b(-.65,0,-.12,.65,2.6,.12));
                boxes(ctx,stack,"white",b(-.73,0,-.17,-.57,2.72,.17),b(.57,0,-.17,.73,2.72,.17),b(-.73,2.58,-.17,.73,2.74,.17));
                boxes(ctx,stack,"orange",b(side*.35-.07,1.12,.12,side*.35+.07,1.26,.25));
                stack.popPose();
            }
        }
        if(ParadeFinaleTiming.spell(age)||ParadeFinaleTiming.building(age)&&age<ParadeFinaleTiming.LANDED){
            for(int i=0;i<18;i++){
                double angle2=i*Math.PI/9+age/340.0,ring=3.2+1.9*Math.sin(age/4000.0),yy=.8+(i%3)*1.2+Math.sin(age/250.0+i)*.6;
                stack.pushPose();stack.translate(Math.cos(angle2)*ring*ParadeFinaleTiming.CLUB_SCALE,yy,Math.sin(angle2)*ring*ParadeFinaleTiming.CLUB_SCALE);
                boxes(ctx,stack,i%2==0?"yellow":"white",b(-.08,-.08,-.08,.08,.08,.08));stack.popPose();
            }
        }
        if(ParadeFinaleTiming.building(age)){
            stack.pushPose();stack.translate(0,-ParadeFinaleTiming.FLOOR_HEIGHT*ParadeFinaleTiming.CLUB_SCALE,0);
            stack.scale((float)ParadeFinaleTiming.CLUB_SCALE,(float)ParadeFinaleTiming.CLUB_SCALE,(float)ParadeFinaleTiming.CLUB_SCALE);
            drawClubhouse(ctx,stack,age);stack.popPose();
        }
        if(age>=ParadeFinaleTiming.SWITCH_PULL-400&&age<ParadeFinaleTiming.REVERSE){
            boolean pulled=age>=ParadeFinaleTiming.SWITCH_PULL;
            stack.pushPose();stack.translate(2.7*ParadeFinaleTiming.CLUB_SCALE,1.35,1.9*ParadeFinaleTiming.CLUB_SCALE);
            boxes(ctx,stack,"light_gray",b(-.13,-.25,-.18,.10,.25,.18));stack.mulPose(Axis.ZP.rotationDegrees(pulled?-48:48));boxes(ctx,stack,"black",b(-.05,0,-.05,.05,.32,.05));boxes(ctx,stack,"red",b(-.095,.27,-.095,.095,.39,.095));stack.popPose();
            if(age>=ParadeFinaleTiming.SWITCH_FLASH){
                double q=ParadeFinaleTiming.unit((age-ParadeFinaleTiming.SWITCH_FLASH)/(double)(ParadeFinaleTiming.REVERSE-ParadeFinaleTiming.SWITCH_FLASH));
                // Original deterministic, bounded coloured ribbons, stars and radiating rings.
                String[] colors={"light_blue","pink","yellow","lime","white"};
                for(int n=0;n<128;n++){double a=n*2.399963+q*2.3,ring=(2.2+n%5*.55)*(1+q*2.0),y=.8+Math.sin(q*Math.PI)*(2+n%7*.55);
                    stack.pushPose();stack.translate(Math.cos(a)*ring,y,Math.sin(a)*ring);double size=.06+.075*Math.abs(Math.sin(a+q*9));boxes(ctx,stack,colors[n%5],b(-size,-size,-size,size,size,size));stack.popPose();}
            }
        }
        // Pluto is a small four-legged virtual parade dog, rather than a player-shaped costume.
        if(ParadeFinaleTiming.castVisible(age,5)){
            var dog=ParadeFinaleTiming.castPose(age,5);var next=ParadeFinaleTiming.castPose(age+80,5);
            double dx=next.x()-dog.x(),dz=next.z()-dog.z();
            float yaw=(float)(Math.hypot(dx,dz)>.001?Math.toDegrees(Math.atan2(dx,dz)):0);
            stack.pushPose();stack.translate(dog.x(),dog.y(),dog.z());stack.mulPose(Axis.YP.rotationDegrees(yaw));
            drawParadeDog(ctx,stack,age);stack.popPose();
        }
        if(ParadeFinaleTiming.castVisible(age,4)){
            var goofy=ParadeFinaleTiming.castPose(age,4);
            double tip=ParadeFinaleTiming.tippingHat(age)?.82:0;
            stack.pushPose();stack.translate(goofy.x()+tip*.62,goofy.y()+1.92-tip*.68,goofy.z());
            stack.mulPose(Axis.ZP.rotationDegrees((float)(tip*-38)));
            boxes(ctx,stack,"green",b(-.28,0,-.22,.28,.12,.22),b(-.19,.12,-.16,.19,.38,.16));
            boxes(ctx,stack,"black",b(-.20,.10,-.17,.20,.17,.17));stack.popPose();
        }
        if(age>=ParadeFinaleTiming.SPELL+950&&age<ParadeFinaleTiming.SPELL+1950){
            double q=ParadeFinaleTiming.unit((age-ParadeFinaleTiming.SPELL-950)/1000.0);
            for(int i=0;i<20;i++){double a=i*2.399;
                stack.pushPose();stack.translate(Math.cos(a)*q*.9,.25+(i%5)*.33+q*.7,5.4*ParadeFinaleTiming.CLUB_SCALE+Math.sin(a)*q*.9);
                boxes(ctx,stack,i%2==0?"yellow":"white",b(-.07,-.07,-.07,.07,.07,.07));stack.popPose();}
        }
        if(ParadeFinaleTiming.balloon(age)){
            Vec3 p=balloonLocal(age);
            stack.pushPose();stack.translate(p.x,p.y,p.z);
            stack.scale((float)ParadeFinaleTiming.BASKET_SCALE_X,1f,(float)ParadeFinaleTiming.BASKET_SCALE_Z);
            drawGloveBalloon(ctx,stack,age);stack.popPose();
        }
        stack.popPose();
    }

    private static void drawParadeDog(LevelRenderContext ctx,PoseStack stack,long age){
        double bob=ParadeFinaleTiming.rollCaller(age)==5?.08*Math.sin(age*.024):0;
        stack.pushPose();stack.translate(0,bob,0);
        boxes(ctx,stack,"yellow",b(-.19,.37,-.38,.19,.65,.40),b(-.21,.51,.31,.21,.91,.68),b(-.16,.52,.66,.16,.73,.86));
        boxes(ctx,stack,"black",b(-.25,.28,.39,-.18,.83,.56),b(.18,.28,.39,.25,.83,.56),b(-.11,.64,.83,.11,.77,.90),b(-.12,.78,.67,-.06,.84,.70),b(.06,.78,.67,.12,.84,.70));
        boxes(ctx,stack,"lime",b(-.20,.48,.27,.20,.57,.39));
        for(int side:new int[]{-1,1})for(int fore:new int[]{-1,1}){
            double step=.08*Math.sin(age*.014+side*fore*3.14);
            boxes(ctx,stack,"yellow",b(side*.13-.07,Math.max(0,step),fore*.25-.07,side*.13+.07,.42,fore*.25+.07));
        }
        stack.pushPose();stack.translate(0,.53,-.38);stack.mulPose(Axis.YP.rotationDegrees((float)(28*Math.sin(age*.016))));
        boxes(ctx,stack,"yellow",b(-.055,0,-.45,.055,.10,0));stack.popPose();stack.popPose();
    }

    /** A white cartoon glove balloon with a woven, hollow boarding basket and a hinged front gate. */
    private static void drawGloveBalloon(LevelRenderContext ctx,PoseStack stack,long age){
        boxes(ctx,stack,"brown",b(-1.03,0,-.90,1.03,.35,.90),b(-1.03,.35,-.90,-.84,1.37,.90),
            b(.84,.35,-.90,1.03,1.37,.90),b(-.84,.35,-.90,.84,1.37,-.71),
            b(-.84,.35,.71,-.56,1.37,.90),b(.56,.35,.71,.84,1.37,.90));
        boxes(ctx,stack,"orange",b(-1.09,1.32,-.94,-.82,1.46,.94),b(.82,1.32,-.94,1.09,1.46,.94),
            b(-.82,1.32,-.94,.82,1.46,-.69),b(-.82,1.32,.69,-.56,1.46,.94),b(.56,1.32,.69,.82,1.46,.94),
            b(-1.09,.21,-.94,1.09,.36,-.83),b(-1.09,.21,.83,1.09,.36,.94));
        // Gate hinges toward the exterior, leaving an unobstructed doorway while boarding.
        stack.pushPose();stack.translate(-.56,.35,.87);
        stack.mulPose(Axis.YP.rotationDegrees((float)(-108*ParadeFinaleTiming.basketDoor(age))));
        boxes(ctx,stack,"brown",b(0,0,-.08,1.12,.92,.08));
        boxes(ctx,stack,"orange",b(0,.83,-.09,1.12,.98,.09),b(.93,.42,.08,1.05,.55,.16));
        stack.popPose();
        // Four visible suspension straps and the cuff underneath the envelope.
        for(int sx:new int[]{-1,1})for(int sz:new int[]{-1,1})
            boxes(ctx,stack,"brown",b(sx*.76-.045,1.43,sz*.60-.045,sx*.76+.045,4.2,sz*.60+.045));
        boxes(ctx,stack,"light_gray",b(-.88,3.98,-.68,.88,4.58,.68));
        boxes(ctx,stack,"white",b(-1.13,4.40,-.80,1.13,4.85,.80),b(-1.2,4.84,-.91,1.65,6.39,.91),
            b(-1.05,4.65,-.77,1.48,6.62,.77),
            b(-1.08,6.22,-.69,-.38,8.15,.69),b(-.98,8.15,-.56,-.48,8.39,.56),
            b(-.34,6.38,-.73,.38,8.64,.73),b(-.23,8.64,-.59,.27,8.86,.59),
            b(.42,6.33,-.69,1.12,8.25,.69),b(.54,8.25,-.54,1.00,8.47,.54),
            b(1.16,6.12,-.58,1.78,7.56,.58),b(1.27,7.56,-.47,1.67,7.79,.47),
            b(-2.10,5.18,-.63,-1.10,6.20,.63),b(-2.28,5.35,-.52,-1.88,6.07,.52));
        // Three iconic glove stitch marks on the palm, kept as stylized fabric geometry.
        boxes(ctx,stack,"light_gray",b(-.65,5.35,.911,-.53,6.04,.96),b(.05,5.38,.911,.17,6.08,.96),b(.75,5.33,.911,.87,5.97,.96));
    }

    /** An original, toy-like block-built clubhouse: stepped round body, black domed roof,
     * oversized ears, colorful entrance, windows, trim and a little yellow shoe-shaped stoop. */
    private static void drawClubhouse(LevelRenderContext ctx,PoseStack stack,long age){
        double base=ParadeFinaleTiming.pieceProgress(age,0);
        stack.pushPose();stack.mulPose(Axis.XP.rotationDegrees((float)(-78*(1-base))));
        stack.scale((float)base,1f,(float)base);
        boxes(ctx,stack,"lime",b(-4.5,0,-3.8,4.5,.28,3.8),b(-3.9,.28,-4.2,3.9,.42,4.2));
        boxes(ctx,stack,"yellow",b(-3.4,.42,-2.75,3.4,.70,2.75),b(-1.5,.42,2.75,1.5,.70,4.15));
        stack.popPose();
        double body=ParadeFinaleTiming.pieceProgress(age,1);
        if(body>.001){stack.pushPose();stack.translate(0,.70*(1-body),0);stack.scale(1f,(float)body,1f);
        // A grounded hollow shell, rather than a solid prop: the player can walk through
        // the 2.3-block-wide, 2.6-block-high entrance and explore the virtual interior.
        List<float[]> red=new ArrayList<>();
        for(int z=-3;z<=3;z++){
            double width=Math.abs(z)==3?1.8:Math.abs(z)==2?2.7:3.25;
            if(z==3){
                red.add(b(-width,.7,z-.5,-ParadeFinaleTiming.DOOR_HALF_WIDTH,3.6,z+.5));red.add(b(ParadeFinaleTiming.DOOR_HALF_WIDTH,.7,z-.5,width,3.6,z+.5));
                red.add(b(-ParadeFinaleTiming.DOOR_HALF_WIDTH,ParadeFinaleTiming.DOOR_HEIGHT,z-.5,ParadeFinaleTiming.DOOR_HALF_WIDTH,3.6,z+.5));
            }else if(z==-3){red.add(b(-width,.7,z-.5,width,3.6,z+.5));}
            else{
                red.add(b(-width,.7,z-.5,-width+.34,3.6,z+.5));
                red.add(b(width-.34,.7,z-.5,width,3.6,z+.5));
                if(Math.abs(z)==2){
                    double edge=z<0?z-.5:z+.16;
                    red.add(b(-width,.7,edge,-1.46,3.6,edge+.34));
                    red.add(b(1.46,.7,edge,width,3.6,edge+.34));
                }
            }
        }
        boxes(ctx,stack,"red",red.toArray(float[][]::new));
        boxes(ctx,stack,"white",b(-1.75,1.65,3.51,-1.26,2.44,3.60),b(1.26,1.65,3.51,1.75,2.44,3.60),
            b(-1.30,.7,3.51,-1.15,3.43,3.67),b(1.15,.7,3.51,1.30,3.43,3.67),b(-1.30,3.25,3.51,1.30,3.43,3.67));
        boxes(ctx,stack,"light_blue",b(-1.68,1.75,3.60,-1.32,2.35,3.66),b(1.32,1.75,3.60,1.68,2.35,3.66),
            b(-3.27,1.6,-1.1,-3.19,2.38,-.10),b(3.19,1.6,-1.1,3.27,2.38,-.10));
        // Yellow arch trim and steps, intentionally no closing door or solid centre block.
        boxes(ctx,stack,"yellow",b(-1.36,.70,3.48,-1.19,3.25,3.63),b(1.19,.70,3.48,1.36,3.25,3.63),
            b(-1.36,3.25,3.48,1.36,3.43,3.66),b(-1.32,.42,3.60,1.32,.70,4.48),b(-1.50,.24,4.48,1.50,.45,4.87));
        // Interior benches and a small bright table leave the central walkway free.
        boxes(ctx,stack,"cyan",b(-2.76,.70,-1.6,-2.01,1.05,.6),b(-2.76,1.05,-1.6,-2.56,1.55,.6),
            b(2.01,.70,-1.6,2.76,1.05,.6),b(2.56,1.05,-1.6,2.76,1.55,.6));
        boxes(ctx,stack,"yellow",b(-.36,.70,-1.8,.36,1.32,-1.08),b(-.82,1.28,-2.10,.82,1.48,-.78));
        stack.popPose();}
        double cap=ParadeFinaleTiming.pieceProgress(age,2);
        if(cap>.001){stack.pushPose();stack.translate(0,3.58*(1-cap),0);stack.scale((float)cap,(float)cap,(float)cap);
        // Stepped black cap and round-profile ear volumes.
        boxes(ctx,stack,"black",b(-3.5,3.58,-2.96,3.5,4.15,2.96),b(-2.85,4.15,-2.55,2.85,4.75,2.55),
            b(-2.0,4.75,-1.75,2.0,5.18,1.75),b(-1.25,5.18,-1.10,1.25,5.40,1.10));
        for(int side:new int[]{-1,1}){
            double x=side*2.35;
            boxes(ctx,stack,"black",b(x-.72,4.66,-.58,x+.72,6.95,.58),b(x-1.10,5.05,-.58,x+1.10,6.57,.58),
                b(x-.96,4.84,-.58,x+.96,6.79,.58));
        }
        boxes(ctx,stack,"orange",b(-.18,5.40,-.18,.18,6.0,.18));
        boxes(ctx,stack,"yellow",b(-.38,5.9,-.05,.38,6.08,.05),b(-.09,5.65,-.05,.09,6.3,.05));
        stack.popPose();}
        // Build the bright shoe-shaped side annex, slide and planted park in separate visual beats.
        double boot=ParadeFinaleTiming.pieceProgress(age,3);
        if(boot>.001){stack.pushPose();stack.translate(3.4,.70,0);stack.scale((float)boot,(float)boot,(float)boot);
            boxes(ctx,stack,"yellow",b(0,0,-1.15,2.55,.6,1.15),b(0,.6,-1.15,1.25,2.3,1.15),
                b(1.1,.6,-.9,2.35,1.15,.9));boxes(ctx,stack,"orange",b(.0,2.2,-1.22,1.3,2.48,1.22));stack.popPose();}
        double slide=ParadeFinaleTiming.pieceProgress(age,4);
        if(slide>.001){stack.pushPose();stack.translate(-4.65,.70,-.2);stack.scale(1f,(float)slide,(float)slide);
            for(int i=0;i<13;i++){double z=i*.4,y=2.85-i*.2375;
                boxes(ctx,stack,"light_blue",b(-.55,y-.12,z,.55,y,z+.43));
                boxes(ctx,stack,"cyan",b(-.68,y,z,-.55,y+.25,z+.43),b(.55,y,z,.68,y+.25,z+.43));}
            boxes(ctx,stack,"white",b(-.8,0,-.35,-.6,2.85,-.15),b(.6,0,-.35,.8,2.85,-.15));stack.popPose();}
        double park=ParadeFinaleTiming.pieceProgress(age,5);
        if(park>.001){stack.pushPose();stack.scale((float)park,1f,(float)park);
            for(int side:new int[]{-1,1}){
                boxes(ctx,stack,"lime",b(side<0?-6.4:4.7,.62,-4.5,side<0?-4.6:6.5,.7,-1.6));
                for(int i=0;i<3;i++){double x=side*5.5,z=-4.2+i*.85;
                    boxes(ctx,stack,"green",b(x-.06,.7,z-.06,x+.06,1.02,z+.06));
                    boxes(ctx,stack,i%2==0?"pink":"yellow",b(x-.18,.98,z-.18,x+.18,1.24,z+.18));}
            }stack.popPose();}
    }

    private static void pixelCube(VertexConsumer out,PoseStack.Pose pose,float x,float y,float z,float X,float Y,float Z,float u1,float v1,float u2,float v2){
        quad(out,pose,x,y,Z,X,Y,Z,u1,v1,u2,v2,255);
        textureFace(out,pose,X,y,z,x,y,z,x,Y,z,X,Y,z,0,0,-1,u1,v1,u2,v2,160);
        textureFace(out,pose,x,y,z,x,y,Z,x,Y,Z,x,Y,z,-1,0,0,u1,v1,u2,v2,175);
        textureFace(out,pose,X,y,Z,X,y,z,X,Y,z,X,Y,Z,1,0,0,u1,v1,u2,v2,175);
        textureFace(out,pose,x,Y,Z,X,Y,Z,X,Y,z,x,Y,z,0,1,0,u1,v1,u2,v2,215);
        textureFace(out,pose,x,y,z,X,y,z,X,y,Z,x,y,Z,0,-1,0,u1,v1,u2,v2,150);
    }
    private static void quad(VertexConsumer out,PoseStack.Pose pose,float x,float y,float z,float X,float Y,float Z,float u1,float v1,float u2,float v2,int shade){
        textureFace(out,pose,x,y,z,X,y,Z,X,Y,Z,x,Y,z,0,0,1,u1,v1,u2,v2,shade);
    }
    private static void box(VertexConsumer out,PoseStack.Pose p,float x,float y,float z,float X,float Y,float Z){
        textureFace(out,p,x,y,Z,X,y,Z,X,Y,Z,x,Y,Z,0,0,1,0,0,1,1,255);
        textureFace(out,p,X,y,z,x,y,z,x,Y,z,X,Y,z,0,0,-1,0,0,1,1,255);
        textureFace(out,p,x,y,z,x,y,Z,x,Y,Z,x,Y,z,-1,0,0,0,0,1,1,220);
        textureFace(out,p,X,y,Z,X,y,z,X,Y,z,X,Y,Z,1,0,0,0,0,1,1,220);
        textureFace(out,p,x,Y,Z,X,Y,Z,X,Y,z,x,Y,z,0,1,0,0,0,1,1,255);
        textureFace(out,p,x,y,z,X,y,z,X,y,Z,x,y,Z,0,-1,0,0,0,1,1,190);
    }
    private static void textureFace(VertexConsumer out,PoseStack.Pose p,
            float x,float y,float z,float X,float Y,float Z,float a,float b,float c,float A,float B,float C,
            float nx,float ny,float nz,float u1,float v1,float u2,float v2,int shade){
        vertex(out,p,x,y,z,u1,v2,nx,ny,nz,shade);vertex(out,p,X,Y,Z,u2,v2,nx,ny,nz,shade);
        vertex(out,p,a,b,c,u2,v1,nx,ny,nz,shade);vertex(out,p,A,B,C,u1,v1,nx,ny,nz,shade);
    }
    private static void vertex(VertexConsumer out,PoseStack.Pose p,float x,float y,float z,float u,float v,float nx,float ny,float nz,int shade){
        out.addVertex(p,x,y,z).setColor(shade,shade,shade,255).setUv(u,v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LIGHT).setNormal(p,nx,ny,nz);
    }
}
