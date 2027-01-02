package uk.bendiebuildstudios.partygames;

import com.google.gson.*;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.nio.file.*;
import java.util.*;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** Per-stage saved local survey pair and temporary show-owned render lease. */
final class TowerShowPreparation {
    private static final Path FILE=FabricLoader.getInstance().getConfigDir().resolve("tower-show-preparation.json");
    private static final Map<String,Plan> plans=new LinkedHashMap<>();
    private static boolean loaded;
    record Plan(String captured,String baseline,int x,int y,int z,int radius){
        Plan{
            if(!file(captured)||!file(baseline)||captured.equalsIgnoreCase(baseline)||radius!=0&&(radius<8||radius>32)||Math.abs((long)x)>30_000_000||Math.abs((long)z)>30_000_000||Math.abs((long)y)>4096)throw new IllegalArgumentException("Invalid survey preparation pair or scope");
        }
        String scopeLabel(){return radius==0?"full comparison":"cube ±"+radius+" around "+x+" "+y+" "+z;}
    }
    private record Lease(String id,String stage,Object world,String scope,String host,long deadline,boolean playback){}
    private static Lease lease;
    private record PublicJob(String id,String stage,String warp,String scope,long due){}
    private static PublicJob publicJob;private static final LinkedHashSet<String> announced=new LinkedHashSet<>();
    private TowerShowPreparation(){}
    private static boolean file(String name){return name!=null&&name.length()<=160&&name.matches("[A-Za-z0-9][A-Za-z0-9._-]*\\.csv\\.gz")&&!name.contains("..");}
    private static String key(String scope,String stage){return scope+"|"+stage.toLowerCase(Locale.ROOT);}
    private static Plan decode(JsonObject j){return new Plan(j.get("captured").getAsString(),j.get("baseline").getAsString(),j.has("x")?j.get("x").getAsInt():0,j.has("y")?j.get("y").getAsInt():0,j.has("z")?j.get("z").getAsInt():0,j.has("radius")?j.get("radius").getAsInt():0);}
    private static JsonObject encode(Plan p){var j=new JsonObject();j.addProperty("captured",p.captured());j.addProperty("baseline",p.baseline());j.addProperty("x",p.x());j.addProperty("y",p.y());j.addProperty("z",p.z());j.addProperty("radius",p.radius());return j;}
    private static void load(){if(loaded)return;loaded=true;try{if(!Files.isRegularFile(FILE)||Files.size(FILE)>131072)return;var root=JsonParser.parseString(Files.readString(FILE)).getAsJsonObject();for(var e:root.entrySet()){if(plans.size()>=128)break;if(e.getKey().length()>600)continue;try{plans.put(e.getKey(),decode(e.getValue().getAsJsonObject()));}catch(RuntimeException ignored){}}}catch(Exception ignored){}}
    private static boolean save(){Path tmp=null;try{Files.createDirectories(FILE.getParent());var j=new JsonObject();plans.forEach((k,v)->j.add(k,encode(v)));tmp=Files.createTempFile(FILE.getParent(),"tower-preparation-",".tmp");Files.writeString(tmp,j.toString());try{Files.move(tmp,FILE,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}catch(AtomicMoveNotSupportedException ex){Files.move(tmp,FILE,StandardCopyOption.REPLACE_EXISTING);}return true;}catch(Exception ex){return false;}finally{if(tmp!=null)try{Files.deleteIfExists(tmp);}catch(Exception ignored){}}}
    static Plan plan(PartyNightShowSetup.Stage stage){load();return stage==null?null:plans.get(key(stage.worldKey(),stage.name()));}
    private static int say(FabricClientCommandSource src,String msg,boolean ok){src.sendFeedback(Component.literal((ok?"§a":"§c")+msg));return ok?1:0;}
    private static void notice(String msg){var p=Minecraft.getInstance().player;if(p!=null)p.sendSystemMessage(Component.literal("§b[Tower preparation] §r"+msg));}
    private static int set(FabricClientCommandSource src,String captured,String baseline,int radius){
        var stage=PartyNightShowSetup.current();var mc=Minecraft.getInstance();if(stage==null||mc.player==null||mc.level==null)return say(src,"Select a Tower stage in its original world first.",false);
        if(lease!=null)return say(src,"Cancel the scheduled preparation before changing it.",false);
        load();try{
            var at=mc.player.blockPosition();Plan p=new Plan(captured,baseline,at.getX(),at.getY(),at.getZ(),radius);
            if(!TowerSurveyOverlay.localPairExists(p))return say(src,"Both local survey files must exist in the Tower exports folder.",false);
            String key=key(stage.worldKey(),stage.name());Plan old=plans.put(key,p);
            if(!save()){if(old==null)plans.remove(key);else plans.put(key,old);return say(src,"Could not save preparation; previous setting retained.",false);}
            return say(src,"Saved "+stage.name()+" preparation: "+captured+" minus "+baseline+"; removals "+p.scopeLabel()+". Validated against source on announcement.",true);
        }catch(RuntimeException ex){return say(src,"Use two distinct plain .csv.gz filenames and an optional near radius 8–32.",false);}
    }
    static LiteralArgumentBuilder<FabricClientCommandSource> commands(){
        var root=ClientCommands.literal("prepareoverlay").requires(s->PartyGamesClient.authorizedDeveloper());
        root.executes(c->{var s=PartyNightShowSetup.current();var p=plan(s);return say(c.getSource(),p==null?"No preparation configured. /amap show prepareoverlay <capture.csv.gz> <baseline.csv.gz> [near <8-32>]":p.captured()+" minus "+p.baseline()+"; "+p.scopeLabel(),true);});
        root.then(ClientCommands.literal("off").executes(c->{var stage=PartyNightShowSetup.current();if(stage==null||lease!=null)return say(c.getSource(),"Select a stage and stop its schedule first.",false);load();String k=key(stage.worldKey(),stage.name());Plan old=plans.remove(k);if(!save()){if(old!=null)plans.put(k,old);return say(c.getSource(),"Could not save previous configuration.",false);}return say(c.getSource(),"Automatic overlay preparation disabled for this stage.",true);}));
        root.then(ClientCommands.argument("captured",StringArgumentType.string()).suggests((c,b)->net.minecraft.commands.SharedSuggestionProvider.suggest(TowerSurveyOverlay.localFiles(),b))
            .then(ClientCommands.argument("baseline",StringArgumentType.string()).suggests((c,b)->net.minecraft.commands.SharedSuggestionProvider.suggest(TowerSurveyOverlay.localFiles(),b))
                .executes(c->set(c.getSource(),StringArgumentType.getString(c,"captured"),StringArgumentType.getString(c,"baseline"),0))
                .then(ClientCommands.literal("near").then(ClientCommands.argument("radius",IntegerArgumentType.integer(8,32)).executes(c->set(c.getSource(),StringArgumentType.getString(c,"captured"),StringArgumentType.getString(c,"baseline"),IntegerArgumentType.getInteger(c,"radius")))))));
        return root;
    }
    static boolean markAnnouncement(String id){boolean fresh=announced.add(id);while(announced.size()>64)announced.remove(announced.iterator().next());return fresh;}
    static void attach(JsonObject payload,Plan plan){if(plan!=null)payload.add("preparation",encode(plan));}
    static void announcement(String id,String name,Plan plan,long due,String host){
        var mc=Minecraft.getInstance();if(plan==null||mc.level==null||mc.player==null||mc.getSingleplayerServer()!=null)return;
        if(lease!=null&&lease.id().equals(id))return;
        if(lease!=null)end(lease.id());String scope=PartyNightShowSetup.scope();
        if(!TowerSurveyOverlay.beginScheduled(id,plan)){if(host!=null)notice("Show preparation requires the same local survey files; no automatic download.");return;}
        lease=new Lease(id,name,mc.level,scope,host,due+30_000L,false);
    }
    static void publicSchedule(JsonObject payload){
        String phase=payload.get("showSchedule").getAsString(),id=payload.get("id").getAsString();
        if(phase.equals("announce")){
            markAnnouncement(id);publicJob=new PublicJob(id,payload.get("name").getAsString(),payload.get("warp").getAsString(),TowerSurveyModel.hashScope(PartyNightShowSetup.scope()),payload.get("due").getAsLong());
        }
        if(publicJob==null||!publicJob.id().equals(id))return;
        sendPublic(phase,"",0);if(phase.equals("cancel"))publicJob=null;
    }
    private static void sendPublic(String phase,String showSession,long started){
        if(publicJob==null)return;var j=new JsonObject();j.addProperty("type","tower_schedule_public");j.addProperty("phase",phase);j.addProperty("id",publicJob.id());j.addProperty("name",publicJob.stage());j.addProperty("warp",publicJob.warp());j.addProperty("scope",publicJob.scope());j.addProperty("due",publicJob.due());
        if(phase.equals("playback")){j.addProperty("showSession",showSession);j.addProperty("started",started);}
        PartyExperienceRelay.towerPublic(j);
    }
    static void publicPlayback(String name,String session,long started){if(publicJob!=null&&publicJob.stage().equalsIgnoreCase(name))sendPublic("playback",session,started);}
    static void publicFinish(){if(publicJob!=null){sendPublic("finish","",0);publicJob=null;}}
    static void publicReceive(JsonObject j){
        try{
            String actor=j.get("actor").getAsString(),phase=j.get("phase").getAsString(),id=uuid(j.get("id").getAsString()),name=j.get("name").getAsString(),warp=j.get("warp").getAsString(),scope=j.get("scope").getAsString();
            if(actor.equals(PartyExperienceRelay.localId())||!PartyExperienceRelay.directPeer(actor)||!name.matches("[A-Za-z0-9_-]{1,80}")||!warp.matches("[A-Za-z0-9_-]{1,80}")||!scope.matches("[0-9a-f]{64}"))return;
            long now=System.currentTimeMillis(),due=j.get("due").getAsLong();
            boolean inScope=scope.equals(TowerSurveyModel.hashScope(PartyNightShowSetup.scope()));
            if(phase.equals("announce")){
                if(due<now-5000||due>now+ShowSchedule.MAX_MINUTES*60_000L+5000)return;
                if(markAnnouncement(id))notice("§6AVENGERS: POWER THE NIGHT §e starts in "+Math.max(1,(due-now+59_999)/60_000)+" minute(s)! §fGo to §b/warp "+warp);
                if(inScope){var stage=PartyNightShowSetup.named(name);announcement(id,name,plan(stage),due,"direct:"+actor);}
            }else if(phase.equals("starting")){
                if(inScope){starting(id);}
            }else if(phase.equals("playback")&&inScope){
                long start=j.get("started").getAsLong();String showSession=uuid(j.get("showSession").getAsString());if(start>now+20_000||start<now-11*60_000)return;
                var stage=PartyNightShowSetup.named(name);
                if(stage!=null&&!activeFor(name))announcement(id,name,plan(stage),now,"direct:"+actor);
                if(activeFor(name))playback(name);
                PartyNightShow.receivePublicPlayback(actor,id,showSession,name,start);
            }else if(phase.equals("cancel")||phase.equals("finish")){
                end(id);PartyNightShow.endPublicPlayback(actor,id);
            }
        }catch(RuntimeException ignored){}
    }
    static void receive(String actor,JsonObject payload){
        if(!PartyGamesRelayClient.isVerifiedDeveloper(actor))return;
        try{
            String phase=payload.get("showSchedule").getAsString(),id=uuid(payload.get("id").getAsString()),name=payload.get("name").getAsString();
            if(phase.equals("cancel")){end(id);return;}
            if(phase.equals("starting")){starting(id);return;}
            if(!phase.equals("announce")||!ShowSchedule.scopedCircle("tower")||!ShowSchedule.scheduledId("tower").equals(id)||!payload.has("preparation"))return;
            long due=payload.has("due")?payload.get("due").getAsLong():System.currentTimeMillis()+30*60_000L;
            announcement(id,name,decode(payload.getAsJsonObject("preparation")),due,actor);
        }catch(RuntimeException ignored){}
    }
    private static String uuid(String id){return UUID.fromString(id).toString();}
    static void starting(String id){if(lease!=null&&lease.id().equals(id))lease=new Lease(id,lease.stage(),lease.world(),lease.scope(),lease.host(),System.currentTimeMillis()+30_000L,false);}
    static void directPlayback(String id,String name,JsonObject plan,String actor){try{announcement(id,name,decode(plan),System.currentTimeMillis(),actor);}catch(RuntimeException ignored){}}
    static boolean activeFor(String name){return lease!=null&&lease.stage().equalsIgnoreCase(name);}
    static void playback(String name){if(lease!=null&&lease.stage().equalsIgnoreCase(name))lease=new Lease(lease.id(),name,lease.world(),lease.scope(),lease.host(),System.currentTimeMillis()+11*60_000L,true);}
    static void end(String id){if(lease!=null&&lease.id().equals(id)){lease=null;TowerSurveyOverlay.endScheduled(id);}}
    static void endPlayback(){if(lease!=null)end(lease.id());}
    static void tick(){
        var old=lease;if(old==null)return;var mc=Minecraft.getInstance();
        if(mc.level!=old.world()||!old.scope().equals(PartyNightShowSetup.scope())||System.currentTimeMillis()>old.deadline()||
            old.host()!=null&&(old.host().startsWith("direct:")?!PartyExperienceRelay.directPeer(old.host().substring(7)):!PartyGamesRelayClient.hasPartyMembership()||PartyGamesRelayClient.players().stream().noneMatch(p->p.host()&&p.id().equals(old.host())))){end(old.id());return;}
        if(!old.playback()&&(old.host()==null||!old.host().startsWith("direct:"))&&ShowSchedule.scheduledId("tower").isBlank()&&System.currentTimeMillis()+30_000L<old.deadline())end(old.id());
    }
}
