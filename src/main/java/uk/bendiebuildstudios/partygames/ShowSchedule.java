package uk.bendiebuildstudios.partygames;

import com.google.gson.JsonObject;
import java.util.*;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** Thirty-minute host announcement and local/party countdown. No public server chat is sent. */
final class ShowSchedule {
    private static final long DELAY=30*60*1000L,HANDOFF=20_000L;
    static final int DEFAULT_MINUTES=30,MAX_MINUTES=120;
    private static final Set<String> KINDS=Set.of("parade","tower","theatre");
    private static final Map<String,Job> JOBS=new LinkedHashMap<>();
    private static final Map<String,Remote> REMOTE=new LinkedHashMap<>();
    private static final Map<String,Circle> CIRCLES=new LinkedHashMap<>();
    private static final Map<String,Long> STARTING=new HashMap<>();
    private static final Map<String,Long> LAST_REMOTE=new HashMap<>();
    private record Job(String kind,String title,String name,String warp,String id,long due,Object world,Object connection,Runnable start,Consumer<JsonObject> relay){}
    private record Remote(String id,String kind,String host,String name,long due,Object world,Object connection){}
    private static final class Circle {
        final double x,y,z;final int radius;final Object world,connection;Object nightOwner;boolean nightActive;
        Circle(double x,double y,double z,int radius,Object world,Object connection){this.x=x;this.y=y;this.z=z;this.radius=radius;this.world=world;this.connection=connection;}
    }
    record TimeLease(Object connection,boolean night){}
    private ShowSchedule(){}
    private static int say(FabricClientCommandSource src,String msg,boolean ok){src.sendFeedback(Component.literal((ok?"§a":"§c")+msg));return ok?1:0;}
    private static void notice(String line){var p=Minecraft.getInstance().player;if(p!=null)p.sendSystemMessage(Component.literal(line));}
    private static boolean partyHost(){return !PartyGamesRelayClient.hasPartyMembership()||PartyGamesRelayClient.isHost();}
    private static boolean safeName(String name){return name!=null&&name.matches("[A-Za-z0-9_-]{1,80}");}
    private static boolean safeWarp(String warp){return warp!=null&&warp.matches("[A-Za-z0-9_-]{1,80}");}
    private static String title(String kind){return switch(kind){case "parade"->"Parade";case "tower"->"Tower of Terror";case "theatre"->"Disney Villains: Unfairly Ever After";default->"Show";};}
    private static String announcement(String title,String name,String warp,int minutes){return "§6"+title.toUpperCase(Locale.ROOT)+" §e starts in "+minutes+" minute"+(minutes==1?"":"s")+"! §fGo to §b/warp "+warp+" §7("+name+").";}
    static int schedule(String kind,String title,String name,String warp,FabricClientCommandSource src,Runnable start,Consumer<JsonObject> relay){return schedule(kind,title,name,warp,DEFAULT_MINUTES,src,start,relay);}
    static int schedule(String kind,String title,String name,String warp,int minutes,FabricClientCommandSource src,Runnable start,Consumer<JsonObject> relay){
        var mc=Minecraft.getInstance();if(mc.player==null||mc.level==null)return say(src,"Join a world first.",false);
        if(minutes<1||minutes>MAX_MINUTES)return say(src,"Countdown must be 1–"+MAX_MINUTES+" minutes.",false);
        if(!KINDS.contains(kind)||!safeName(name)||!safeWarp(warp)||start==null)return say(src,"Save a named show and its warp first.",false);
        if(!partyHost())return say(src,"Only the party host can announce or schedule a show.",false);
        if(JOBS.containsKey(kind))return say(src,"A "+title(kind)+" is already scheduled. Use cancelschedule or skiptimer.",false);
        // Do not schedule competing starts. One announced performance can be skipped or canceled.
        if(!JOBS.isEmpty()||!STARTING.isEmpty()||PartyParade.active()||PartyNightShow.active()||PartyStageShow.active())return say(src,"Finish or cancel the other show first.",false);
        long due=System.currentTimeMillis()+minutes*60_000L;Job job=new Job(kind,title(kind),name,warp,UUID.randomUUID().toString(),due,mc.level,mc.player.connection,start,relay);
        JOBS.put(kind,job);notice(announcement(job.title,job.name,job.warp,minutes));publish(job,"announce");
        return 1;
    }
    static int cancel(String kind,FabricClientCommandSource src){
        Job job=JOBS.get(kind);
        if(job==null)return say(src,"No "+title(kind)+" countdown to cancel.",false);
        if(!partyHost())return say(src,"Only the host can cancel a scheduled show.",false);
        JOBS.remove(kind);STARTING.remove(kind);clearCircle(kind);publish(job,"cancel");return say(src,title(kind)+" announcement canceled.",true);
    }
    static int skip(String kind,FabricClientCommandSource src){
        Job job=JOBS.get(kind);if(job==null)return say(src,"No "+title(kind)+" countdown to skip.",false);
        if(!partyHost())return say(src,"Only the host can skip the scheduled countdown.",false);
        begin(job);
        return say(src,title(kind)+" countdown skipped.",true);
    }
    private static void begin(Job job){
        JOBS.remove(job.kind);STARTING.put(job.kind,System.currentTimeMillis()+HANDOFF);publish(job,"starting");
        notice("§6"+job.title+" §eis starting now! §b/warp "+job.warp);
        try{job.start.run();}catch(RuntimeException e){clearCircle(job.kind);STARTING.remove(job.kind);notice("§cCould not start the scheduled "+job.title+".");}
    }
    private static void publish(Job job,String phase){
        if(job.relay==null)return;
        if(!job.kind.equals("tower")&&(!PartyGamesRelayClient.hasPartyMembership()||!PartyGamesRelayClient.isConnected()||!PartyGamesRelayClient.isHost()))return;
        JsonObject payload=new JsonObject();payload.addProperty("showSchedule",phase);payload.addProperty("kind",job.kind);payload.addProperty("id",job.id);
        payload.addProperty("name",job.name);payload.addProperty("warp",job.warp);payload.addProperty("due",job.due);
        try{job.relay.accept(payload);}catch(RuntimeException ignored){}
    }
    static void circlePayload(JsonObject payload,double x,double y,double z,int radius){
        if(validCircle(x,y,z,radius)){payload.addProperty("circleX",x);payload.addProperty("circleY",y);payload.addProperty("circleZ",z);payload.addProperty("circleRadius",radius);payload.addProperty("circleScope",scopeKey());}
    }
    private static String scopeKey(){return UUID.nameUUIDFromBytes(PartyNightShowSetup.scope().getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString();}
    private static boolean validCircle(double x,double y,double z,int radius){return Double.isFinite(x)&&Double.isFinite(y)&&Double.isFinite(z)&&Math.abs(x)<=30_000_000&&Math.abs(z)<=30_000_000&&Math.abs(y)<=2048&&radius>=4&&radius<=128;}
    static void setCircle(String kind,double x,double y,double z,int radius){
        if(!"tower".equals(kind)||!validCircle(x,y,z,radius))return;
        var mc=Minecraft.getInstance();if(mc.level==null||mc.player==null)return;
        clearCircle(kind);CIRCLES.put(kind,new Circle(x,y,z,radius,mc.level,mc.player.connection));
    }
    static boolean receive(String kind,String actor,JsonObject payload){
        if(payload==null||!payload.has("showSchedule"))return false;
        // Consume any schedule-marked payload; never pass it into the show session parser.
        try{
            if(!KINDS.contains(kind)||!kind.equals(payload.get("kind").getAsString())||!PartyGamesRelayClient.hasPartyMembership()||actor==null||actor.equals(PartyGamesRelayClient.playerId()))return true;
            if(PartyGamesRelayClient.players().stream().noneMatch(p->p.id().equals(actor)&&p.host()))return true;
            String id=UUID.fromString(payload.get("id").getAsString()).toString(),phase=payload.get("showSchedule").getAsString();
            String name=payload.get("name").getAsString(),warp=payload.get("warp").getAsString();if(!safeName(name)||!safeWarp(warp))return true;
            var mc=Minecraft.getInstance();if(mc.level==null||mc.player==null)return true;
            Remote previous=REMOTE.get(kind);long now=System.currentTimeMillis();
            if(phase.equals("announce")){
                if(previous!=null&&previous.id.equals(id))return true;
                if(now-LAST_REMOTE.getOrDefault(kind,0L)<10_000)return true;LAST_REMOTE.put(kind,now);
                long due=payload.has("due")?payload.get("due").getAsLong():now+DELAY;
                if(due<now-5000||due>now+MAX_MINUTES*60_000L+5000)return true;
                REMOTE.put(kind,new Remote(id,kind,actor,name,due,mc.level,mc.player.connection));
                if(!kind.equals("tower")||TowerShowPreparation.markAnnouncement(id))notice(announcement(title(kind),name,warp,(int)Math.max(1,(due-now+59_999)/60_000)));
                if("tower".equals(kind)&&payload.has("circleScope")&&scopeKey().equals(payload.get("circleScope").getAsString())&&payload.has("circleX")&&payload.has("circleY")&&payload.has("circleZ")&&payload.has("circleRadius"))
                    setCircle(kind,payload.get("circleX").getAsDouble(),payload.get("circleY").getAsDouble(),payload.get("circleZ").getAsDouble(),payload.get("circleRadius").getAsInt());
            }else if(previous!=null&&previous.id.equals(id)){
                if(phase.equals("cancel")){REMOTE.remove(kind);STARTING.remove(kind);clearCircle(kind);notice("§e"+title(kind)+" announcement canceled.");}
                else if(phase.equals("starting")){REMOTE.remove(kind);STARTING.put(kind,now+HANDOFF);notice("§6"+title(kind)+" §eis starting now! §b/warp "+warp);}
            }
        }catch(RuntimeException ignored){}
        return true;
    }
    private static boolean same(Object world,Object connection,Minecraft mc){return mc.level!=null&&mc.player!=null&&world==mc.level&&connection==mc.player.connection;}
    private static void resetNight(Circle c){
        var mc=Minecraft.getInstance();
        if(c.nightOwner!=null&&mc.player!=null&&c.nightOwner==mc.player.connection){
            try{mc.player.connection.sendCommand("ptime reset");}catch(RuntimeException ignored){}
        }
        c.nightOwner=null;c.nightActive=false;
    }
    static void clearCircle(String kind){var c=CIRCLES.remove(kind);if(c!=null)resetNight(c);}
    static TimeLease takeCircleConnection(String kind){
        if(!STARTING.containsKey(kind))return null;
        STARTING.remove(kind);Circle circle=CIRCLES.remove(kind);if(circle==null)return null;
        var mc=Minecraft.getInstance();if(!PartyNightShow.autoNightEnabled()||!same(circle.world,circle.connection,mc)){resetNight(circle);return null;}
        Object result=circle.nightOwner;boolean night=circle.nightActive;circle.nightOwner=null;circle.nightActive=false;return result==null?null:new TimeLease(result,night);
    }
    /** Read-only current schedule identity for scoped preshow effects. */
    static String scheduledName(String kind){var mc=Minecraft.getInstance();var j=JOBS.get(kind);if(j!=null&&same(j.world,j.connection,mc))return j.name;var r=REMOTE.get(kind);return r!=null&&same(r.world,r.connection,mc)&&System.currentTimeMillis()<=r.due+HANDOFF?r.name:"";}
    static String scheduledId(String kind){var j=JOBS.get(kind);if(j!=null)return j.id;var r=REMOTE.get(kind);return r==null?"":r.id;}
    static boolean scopedCircle(String kind){var c=CIRCLES.get(kind);var mc=Minecraft.getInstance();return c!=null&&same(c.world,c.connection,mc);}
    static boolean visible(){return CIRCLES.values().stream().anyMatch(c->c.world==Minecraft.getInstance().level);}
    static void render(net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext ctx,com.mojang.blaze3d.vertex.PoseStack stack){
        var camera=ctx.levelState().cameraRenderState;if(camera==null||camera.pos==null)return;
        for(Circle c:List.copyOf(CIRCLES.values())){
            if(c.world!=Minecraft.getInstance().level||camera.pos.distanceToSqr(new net.minecraft.world.phys.Vec3(c.x,c.y,c.z))>Math.pow(c.radius+70,2))continue;
            ctx.submitNodeCollector().submitCustomGeometry(stack,net.minecraft.client.renderer.rendertype.RenderTypes.lines(),(pose,out)->{
                for(int i=0;i<96;i++){double a=i*Math.PI/48,b=(i+1)*Math.PI/48;
                    float x=(float)(c.x+c.radius*Math.cos(a)),y=(float)(c.y+.075),z=(float)(c.z+c.radius*Math.sin(a));
                    float X=(float)(c.x+c.radius*Math.cos(b)),Z=(float)(c.z+c.radius*Math.sin(b)),dx=X-x,dz=Z-z,len=(float)Math.hypot(dx,dz);if(len<1e-5f)continue;
                    out.addVertex(pose,x,y,z).setColor(0xffffba5a).setNormal(pose,dx/len,0,dz/len).setLineWidth(3);
                    out.addVertex(pose,X,y,Z).setColor(0xffffba5a).setNormal(pose,dx/len,0,dz/len).setLineWidth(3);
                }
            });
        }
    }
    static void tick(Minecraft mc){
        long now=System.currentTimeMillis();
        for(Job job:List.copyOf(JOBS.values())){
            if(!same(job.world,job.connection,mc)||!partyHost()){JOBS.remove(job.kind);clearCircle(job.kind);continue;}
            if(now>=job.due)begin(job);
        }
        for(Remote remote:List.copyOf(REMOTE.values())){
            if(!same(remote.world,remote.connection,mc)||!PartyGamesRelayClient.hasPartyMembership()||PartyGamesRelayClient.players().stream().noneMatch(p->p.host()&&p.id().equals(remote.host))){
                REMOTE.remove(remote.kind);clearCircle(remote.kind);
            }else if(now>remote.due+HANDOFF){REMOTE.remove(remote.kind);clearCircle(remote.kind);}
        }
        for(String kind:List.copyOf(STARTING.keySet()))if(now>STARTING.getOrDefault(kind,0L)){STARTING.remove(kind);clearCircle(kind);}
        for(var entry:List.copyOf(CIRCLES.entrySet())){
            String kind=entry.getKey();Circle c=entry.getValue();
            if(!same(c.world,c.connection,mc)||(!JOBS.containsKey(kind)&&!REMOTE.containsKey(kind)&&!STARTING.containsKey(kind))){clearCircle(kind);continue;}
            if(!PartyNightShow.autoNightEnabled()){if(c.nightOwner!=null)resetNight(c);continue;}
            boolean inside=Math.abs(mc.player.getY()-c.y)<=24&&Math.pow(mc.player.getX()-c.x,2)+Math.pow(mc.player.getZ()-c.z,2)<=Math.pow(c.radius,2);
            if(inside&&(c.nightOwner==null||!c.nightActive)){
                try{mc.player.connection.sendCommand("ptime night");c.nightOwner=mc.player.connection;c.nightActive=true;}catch(RuntimeException ignored){}
            }else if(!inside&&c.nightOwner==mc.player.connection&&c.nightActive){
                try{mc.player.connection.sendCommand("ptime day");c.nightActive=false;}catch(RuntimeException ignored){}
            }
        }
    }
}
