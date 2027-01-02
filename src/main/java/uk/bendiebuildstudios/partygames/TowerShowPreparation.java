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
    private static final Map<String,Plan> plans=new LinkedHashMap<>();private static final Set<String> disabled=new LinkedHashSet<>();
    private static boolean loaded;
    record Plan(String captured,String baseline,int x,int y,int z,int radius){
        Plan{
            if(!file(captured)||!file(baseline)||captured.equalsIgnoreCase(baseline)||radius!=0&&(radius<8||radius>32)||Math.abs((long)x)>30_000_000||Math.abs((long)z)>30_000_000||Math.abs((long)y)>4096)throw new IllegalArgumentException("Invalid survey preparation pair or scope");
        }
        String scopeLabel(){return radius==0?"full comparison":"cube ±"+radius+" around "+x+" "+y+" "+z;}
    }
    private record Lease(String id,String stage,Object world,String scope,String host,long deadline,boolean playback,Plan plan,boolean waiting){}
    private static Lease lease;
    private record PublicJob(String id,String stage,String warp,String scope,long due){}
    private static PublicJob publicJob;private static final LinkedHashSet<String> announced=new LinkedHashSet<>();
    private TowerShowPreparation(){}
    private static boolean file(String name){return name!=null&&name.length()<=160&&name.matches("[A-Za-z0-9][A-Za-z0-9._-]*\\.csv\\.gz")&&!name.contains("..");}
    private static String key(String scope,String stage){return scope+"|"+stage.toLowerCase(Locale.ROOT);}
    private static Plan decode(JsonObject j){return new Plan(j.get("captured").getAsString(),j.get("baseline").getAsString(),j.has("x")?j.get("x").getAsInt():0,j.has("y")?j.get("y").getAsInt():0,j.has("z")?j.get("z").getAsInt():0,j.has("radius")?j.get("radius").getAsInt():0);}
    private static JsonObject encode(Plan p){var j=new JsonObject();j.addProperty("captured",p.captured());j.addProperty("baseline",p.baseline());j.addProperty("x",p.x());j.addProperty("y",p.y());j.addProperty("z",p.z());j.addProperty("radius",p.radius());return j;}
    private static void load(){if(loaded)return;loaded=true;try{if(!Files.isRegularFile(FILE)||Files.size(FILE)>131072)return;var root=JsonParser.parseString(Files.readString(FILE)).getAsJsonObject();if(root.has("__disabled")&&root.get("__disabled").isJsonArray())for(var v:root.getAsJsonArray("__disabled")){try{String k=v.getAsString();if(k.length()<=600&&disabled.size()<128)disabled.add(k);}catch(RuntimeException ignored){}}for(var e:root.entrySet()){if(plans.size()>=128)break;if(e.getKey().length()>600)continue;try{plans.put(e.getKey(),decode(e.getValue().getAsJsonObject()));}catch(RuntimeException ignored){}}}catch(Exception ignored){}}
    private static boolean save(){Path tmp=null;try{Files.createDirectories(FILE.getParent());var j=new JsonObject();plans.forEach((k,v)->j.add(k,encode(v)));var off=new JsonArray();disabled.forEach(off::add);j.add("__disabled",off);tmp=Files.createTempFile(FILE.getParent(),"tower-preparation-",".tmp");Files.writeString(tmp,j.toString());try{Files.move(tmp,FILE,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}catch(AtomicMoveNotSupportedException ex){Files.move(tmp,FILE,StandardCopyOption.REPLACE_EXISTING);}return true;}catch(Exception ex){return false;}finally{if(tmp!=null)try{Files.deleteIfExists(tmp);}catch(Exception ignored){}}}
    static Plan plan(PartyNightShowSetup.Stage stage){load();return stage==null?null:plans.get(key(stage.worldKey(),stage.name()));}
    /** Only adopt an active verified manual pair covering this exact named stage; never infer files. */
    static Plan planForSchedule(PartyNightShowSetup.Stage stage){
        Plan p=plan(stage);if(p!=null||stage==null)return p;String k=key(stage.worldKey(),stage.name());if(disabled.contains(k))return null;
        p=TowerSurveyOverlay.rememberedPlan(stage);if(p!=null){plans.put(k,p);if(!save()){plans.remove(k);notice("Verified current pair will be used for this show, but could not save it for next time.");}else notice("Remembered verified preparation for "+stage.name()+".");}return p;
    }
    private static int say(FabricClientCommandSource src,String msg,boolean ok){src.sendFeedback(Component.literal((ok?"§a":"§c")+msg));return ok?1:0;}
    private static void notice(String msg){var p=Minecraft.getInstance().player;if(p!=null)p.sendSystemMessage(Component.literal("§b[Tower preparation] §r"+msg));}
    private static int set(FabricClientCommandSource src,String captured,String baseline,int radius){
        return setFor(src,PartyNightShowSetup.current(),captured,baseline,radius);
    }
    private static boolean here(PartyNightShowSetup.Stage stage){return stage!=null&&stage.worldKey().equals(PartyNightShowSetup.scope())&&stage.dimension().equals(PartyNightShowSetup.dimension());}
    private static int setFor(FabricClientCommandSource src,PartyNightShowSetup.Stage stage,String captured,String baseline,int radius){
        var mc=Minecraft.getInstance();if(!here(stage)||mc.player==null||mc.level==null)return say(src,"Select a Tower stage in its original world first.",false);
        if(lease!=null)return say(src,"Cancel the scheduled preparation before changing it.",false);
        load();try{
            var at=mc.player.blockPosition();Plan p=new Plan(captured,baseline,at.getX(),at.getY(),at.getZ(),radius);
            if(!TowerSurveyOverlay.localPairExists(p))return say(src,"Both local survey files must exist in the Tower exports folder.",false);
            String key=key(stage.worldKey(),stage.name());Plan old=plans.put(key,p);boolean priorOff=disabled.remove(key);
            if(!save()){if(old==null)plans.remove(key);else plans.put(key,old);if(priorOff)disabled.add(key);return say(src,"Could not save preparation; previous setting retained.",false);}
            return say(src,"Saved "+stage.name()+" preparation: "+captured+" minus "+baseline+"; removals "+p.scopeLabel()+". Validated against source on announcement.",true);
        }catch(RuntimeException ex){return say(src,"Use two distinct plain .csv.gz filenames and an optional near radius 8–32.",false);}
    }
    private static int remember(FabricClientCommandSource src,PartyNightShowSetup.Stage stage){
        if(!here(stage)||lease!=null)return say(src,"Select a stage and cancel any preparation first.",false);
        Plan p=TowerSurveyOverlay.rememberedPlan(stage);if(p==null)return say(src,"Load a verified manual survey comparison covering this stage first. For a new pair use prepareoverlay set.",false);
        load();String k=key(stage.worldKey(),stage.name());Plan old=plans.put(k,p);boolean priorOff=disabled.remove(k);
        if(!save()){if(old==null)plans.remove(k);else plans.put(k,old);if(priorOff)disabled.add(k);return say(src,"Could not remember preparation.",false);}
        return say(src,"Remembered verified "+stage.name()+" preparation. Future schedules activate it automatically.",true);
    }
    private static int apply(FabricClientCommandSource src,PartyNightShowSetup.Stage stage){
        if(!here(stage))return say(src,"Select the original server and named stage first.",false);
        if(lease!=null)return say(src,"A show already owns preparation. Cancel its countdown or finish it first.",false);
        Plan p=plan(stage);if(p==null)return say(src,"No saved preparation for "+stage.name()+". Use /amap show prepareoverlay set "+stage.name()+" <captured.csv.gz> <baseline.csv.gz>.",false);
        return TowerSurveyOverlay.applyPrepared(p,src);
    }
    static LiteralArgumentBuilder<FabricClientCommandSource> commands(){
        var root=ClientCommands.literal("prepareoverlay").requires(s->PartyGamesClient.authorizedDeveloper());
        root.executes(c->{var s=PartyNightShowSetup.current();var p=plan(s);return say(c.getSource(),p==null?"No preparation configured. /amap show prepareoverlay <capture.csv.gz> <baseline.csv.gz> [near <8-32>]":p.captured()+" minus "+p.baseline()+"; "+p.scopeLabel(),true);});
        root.then(ClientCommands.literal("off").executes(c->{var stage=PartyNightShowSetup.current();if(stage==null||lease!=null)return say(c.getSource(),"Select a stage and stop its schedule first.",false);load();String k=key(stage.worldKey(),stage.name());Plan old=plans.remove(k);boolean priorOff=disabled.contains(k);disabled.add(k);if(!save()){if(old!=null)plans.put(k,old);if(!priorOff)disabled.remove(k);return say(c.getSource(),"Could not save previous configuration.",false);}return say(c.getSource(),"Automatic overlay preparation disabled for this stage.",true);}));
        root.then(ClientCommands.literal("apply").executes(c->apply(c.getSource(),PartyNightShowSetup.current()))
            .then(ClientCommands.argument("stage",StringArgumentType.word()).suggests((c,b)->net.minecraft.commands.SharedSuggestionProvider.suggest(PartyNightShowSetup.names(),b))
                .executes(c->apply(c.getSource(),PartyNightShowSetup.named(StringArgumentType.getString(c,"stage"))))));
        root.then(ClientCommands.literal("remember").executes(c->remember(c.getSource(),PartyNightShowSetup.current()))
            .then(ClientCommands.argument("stage",StringArgumentType.word()).suggests((c,b)->net.minecraft.commands.SharedSuggestionProvider.suggest(PartyNightShowSetup.names(),b))
                .executes(c->remember(c.getSource(),PartyNightShowSetup.named(StringArgumentType.getString(c,"stage"))))));
        root.then(ClientCommands.literal("set").then(ClientCommands.argument("stage",StringArgumentType.word()).suggests((c,b)->net.minecraft.commands.SharedSuggestionProvider.suggest(PartyNightShowSetup.names(),b))
            .then(ClientCommands.argument("captured",StringArgumentType.string()).suggests((c,b)->net.minecraft.commands.SharedSuggestionProvider.suggest(TowerSurveyOverlay.localFiles(),b))
                .then(ClientCommands.argument("baseline",StringArgumentType.string()).suggests((c,b)->net.minecraft.commands.SharedSuggestionProvider.suggest(TowerSurveyOverlay.localFiles(),b))
                    .executes(c->setFor(c.getSource(),PartyNightShowSetup.named(StringArgumentType.getString(c,"stage")),StringArgumentType.getString(c,"captured"),StringArgumentType.getString(c,"baseline"),0))
                    .then(ClientCommands.literal("near").then(ClientCommands.argument("radius",IntegerArgumentType.integer(8,32)).executes(c->setFor(c.getSource(),PartyNightShowSetup.named(StringArgumentType.getString(c,"stage")),StringArgumentType.getString(c,"captured"),StringArgumentType.getString(c,"baseline"),IntegerArgumentType.getInteger(c,"radius")))))))));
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
        if(!TowerSurveyOverlay.localPairExists(plan)){notice("Preparation for "+name+" requires the saved local survey files; no automatic download.");return;}
        boolean waiting=TowerSurveyOverlay.comparisonBusy();
        if(!waiting&&!TowerSurveyOverlay.beginScheduled(id,plan)){notice("Could not activate preparation for "+name+"; check the local survey comparison.");return;}
        if(waiting)notice("Preparation queued; applying as soon as the current survey comparison finishes.");
        lease=new Lease(id,name,mc.level,scope,host,due+30_000L,false,plan,waiting);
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
    static void starting(String id){if(lease!=null&&lease.id().equals(id))lease=new Lease(id,lease.stage(),lease.world(),lease.scope(),lease.host(),System.currentTimeMillis()+30_000L,false,lease.plan(),lease.waiting());}
    static void directPlayback(String id,String name,JsonObject plan,String actor){try{announcement(id,name,decode(plan),System.currentTimeMillis(),actor);}catch(RuntimeException ignored){}}
    static boolean activeFor(String name){return lease!=null&&lease.stage().equalsIgnoreCase(name);}
    static void playback(String name){if(lease!=null&&lease.stage().equalsIgnoreCase(name))lease=new Lease(lease.id(),name,lease.world(),lease.scope(),lease.host(),System.currentTimeMillis()+11*60_000L,true,lease.plan(),lease.waiting());}
    static void end(String id){if(lease!=null&&lease.id().equals(id)){lease=null;TowerSurveyOverlay.endScheduled(id);}}
    static void endPlayback(){if(lease!=null)end(lease.id());}
    static void tick(){
        var old=lease;if(old==null)return;var mc=Minecraft.getInstance();
        if(mc.level!=old.world()||!old.scope().equals(PartyNightShowSetup.scope())||System.currentTimeMillis()>old.deadline()||
            old.host()!=null&&(old.host().startsWith("direct:")?!PartyExperienceRelay.directPeer(old.host().substring(7)):!PartyGamesRelayClient.hasPartyMembership()||PartyGamesRelayClient.players().stream().noneMatch(p->p.host()&&p.id().equals(old.host())))){end(old.id());return;}
        if(!old.playback()&&(old.host()==null||!old.host().startsWith("direct:"))&&ShowSchedule.scheduledId("tower").isBlank()&&System.currentTimeMillis()+30_000L<old.deadline()){end(old.id());return;}
        if(old.waiting()){if(!TowerSurveyOverlay.comparisonBusy()){
            if(TowerSurveyOverlay.beginScheduled(old.id(),old.plan()))lease=new Lease(old.id(),old.stage(),old.world(),old.scope(),old.host(),old.deadline(),old.playback(),old.plan(),false);
            else{lease=null;notice("Preparation could not be activated; previous manual overlay is untouched.");}
        }}else if(!TowerSurveyOverlay.ownsScheduled(old.id()))lease=null;
    }
}
