package uk.bendiebuildstudios.partygames;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;

/** Records only the local player's cached position and view while riding normally.
 * No control injection, camera replacement, world modification, network capture or server commands. */
final class PartyRideRecorder {
    private static final Path DIR=FabricLoader.getInstance().getConfigDir().resolve("party-ride-recordings");
    private static final int MAX_PREVIEW_LINES=4500;
    private static Session session;
    private static RidePathRecording.Route lastRoute,preview;
    private static Path lastFile;
    private static String lastStatus="";
    private static boolean saving,loading;
    private static long previewGeneration;
    private static final class Session{
        final String name,scope,dimension;
        final long started;
        final Object connection;
        Object level,player;
        final ArrayList<RidePathRecording.Sample> samples=new ArrayList<>();
        Session(String n,String key,String dim,long t,Minecraft mc){name=n;scope=key;dimension=dim;started=t;connection=mc.getConnection();level=mc.level;player=mc.player;}
    }
    private PartyRideRecorder(){}
    private static Minecraft mc(){return Minecraft.getInstance();}
    private static long now(){return System.nanoTime()/1_000_000L;}
    private static boolean connected(){return mc().player!=null&&mc().level!=null&&mc().getConnection()!=null;}
    private static String scope(){
        try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(PartyNightShowSetup.scope().getBytes(StandardCharsets.UTF_8)));}
        catch(java.security.NoSuchAlgorithmException e){throw new IllegalStateException(e);}
    }
    private static String dimension(){
        // ResourceKey's printable form differs between mappings; keep just its identifier.
        var match=java.util.regex.Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+").matcher(PartyNightShowSetup.dimension());
        String value="minecraft:unknown";while(match.find())value=match.group();return value;
    }
    private static int say(FabricClientCommandSource src,String text,boolean ok){src.sendFeedback(Component.literal((ok?"§a":"§c")+text));return ok?1:0;}
    private static void notice(String text){lastStatus=text;var p=mc().player;if(p!=null)p.sendSystemMessage(Component.literal("§b[Ride recorder] §r"+text));}
    private static String time(long ms){long sec=Math.max(0,ms/1000);return String.format(Locale.ROOT,"%02d:%02d",sec/60,sec%60);}
    private static String clean(String name){return name==null?"":name.trim().replace(' ','_');}
    private static List<String> files(){
        if(!Files.isDirectory(DIR))return List.of();
        try(var ls=Files.list(DIR)){return ls.filter(Files::isRegularFile).map(p->p.getFileName().toString()).filter(n->n.endsWith(".csv.gz")).sorted(Comparator.reverseOrder()).limit(200).toList();}catch(IOException ex){return List.of();}
    }
    private static Path file(String request)throws IOException{
        if(request==null||request.length()>160||request.contains("..")||!request.matches("[A-Za-z0-9][A-Za-z0-9_.-]*"))throw new IOException("Use a recording name or plain .csv.gz file name, not a path.");
        String name=request;
        if(!request.endsWith(".csv.gz")){
            name=files().stream().filter(n->n.toLowerCase(Locale.ROOT).startsWith(request.toLowerCase(Locale.ROOT)+"-")).max(Comparator.comparingLong(PartyRideRecorder::fileTime)).orElseThrow(()->new IOException("No recording by that name. Use /riderecord list."));
        }
        Path root=DIR.toRealPath(),candidate=root.resolve(name).toRealPath();
        if(!candidate.getParent().equals(root)||!Files.isRegularFile(candidate))throw new IOException("Recording not found.");
        return candidate;
    }
    /** Same private local-file resolver used by the recording preview; no network/file export. */
    static RidePathRecording.Route readLocalRecording(String request)throws IOException{return RidePathRecording.read(file(request));}
    static List<String> localRecordings(){return files();}
    static boolean matchesLocalWorld(RidePathRecording.Route route){return connected()&&route.scope().equals(scope())&&route.dimension().equals(dimension());}
    private static long fileTime(String n){try{return Files.getLastModifiedTime(DIR.resolve(n)).toMillis();}catch(IOException e){return 0;}}
    private static int start(FabricClientCommandSource src,String requested){
        if(!connected())return say(src,"Enter the ride world first.",false);
        if(session!=null||saving)return say(src,"Stop/save the current recording first.",false);
        String name=clean(requested);if(!RidePathRecording.validName(name))return say(src,"Use a ride name with 1–48 letters, digits, dashes or underscores.",false);
        preview=null;session=new Session(name,scope(),dimension(),now(),mc());capture(session,0,false);
        if(session.samples.isEmpty()){session=null;return say(src,"Could not read your current position.",false);}
        return say(src,"Recording "+name+". Ride normally; /riderecord stop saves it (up to 45 minutes). Only your local position/view is recorded.",true);
    }
    private static void capture(Session s,long elapsed,boolean changed){
        if(!connected()||elapsed<0||elapsed>RidePathRecording.MAX_DURATION_MS||s.samples.size()>=RidePathRecording.MAX_SAMPLES)return;
        var p=mc().player;var previous=s.samples.isEmpty()?null:s.samples.get(s.samples.size()-1);
        if(previous!=null&&elapsed<=previous.ms())return;
        var point=RidePathRecording.sample(elapsed,p.getX(),p.getY(),p.getZ(),p.getYRot(),p.getXRot(),p.isPassenger(),changed,previous);
        if(RidePathRecording.valid(point))s.samples.add(point);
    }
    static void tick(){
        Session s=session;
        if(s!=null){
            if(!connected()||mc().getConnection()!=s.connection||!s.scope.equals(scope()))finish(false,"World or connection changed");
            else{
                long elapsed=now()-s.started;
                boolean changed=s.level!=mc().level||s.player!=mc().player;
                var previous=s.samples.get(s.samples.size()-1);
                if(changed||elapsed-previous.ms()>=RidePathRecording.INTERVAL_MS){
                    capture(s,Math.min(elapsed,RidePathRecording.MAX_DURATION_MS),changed);s.level=mc().level;s.player=mc().player;
                }
                if(elapsed>=RidePathRecording.MAX_DURATION_MS||s.samples.size()>=RidePathRecording.MAX_SAMPLES)finish(false,"Recording limit reached");
            }
        }
        if(preview!=null&&(!connected()||!preview.scope().equals(scope())))preview=null;
    }
    private static void finish(boolean finalSample,String reason){
        Session s=session;if(s==null)return;
        if(finalSample&&connected()&&mc().getConnection()==s.connection&&s.scope.equals(scope()))capture(s,Math.min(now()-s.started,RidePathRecording.MAX_DURATION_MS),s.level!=mc().level||s.player!=mc().player);
        session=null;
        if(s.samples.size()<2){notice("Recording was too short; no file created.");return;}
        lastRoute=new RidePathRecording.Route(s.name,s.scope,s.dimension,s.samples);lastFile=null;
        persist(lastRoute,reason);
    }
    private static void persist(RidePathRecording.Route route,String reason){
        if(saving)return;saving=true;Path target=DIR.resolve(route.name()+"-"+System.currentTimeMillis()+".csv.gz");
        lastStatus="Saving "+route.name()+"…";
        CompletableFuture.runAsync(()->{try{Files.createDirectories(DIR);RidePathRecording.write(route,target);}catch(IOException e){throw new java.util.concurrent.CompletionException(e);}}).whenComplete((value,error)->mc().execute(()->{
            saving=false;
            if(error!=null){notice("Could not save "+route.name()+": "+(error.getCause()!=null?error.getCause().getMessage():error.getMessage())+". /riderecord save retries.");return;}
            lastFile=target;lastStatus=reason+". Saved "+route.samples().size()+" samples ("+time(route.duration())+"), "+route.breaks()+" flagged route breaks. Upload this file: "+target.toAbsolutePath();var player=mc().player;if(player!=null)player.sendSystemMessage(LocalFileChat.saved("§b[Ride recorder] §r"+reason+". Saved "+route.samples().size()+" samples. Upload this file: ",target));
        }));
    }
    private static int stop(FabricClientCommandSource src){
        if(session!=null){finish(true,"Recording stopped");return say(src,"Finishing the ride recording.",true);}
        if(saving)return say(src,"The recording is being saved.",true);
        if(lastRoute!=null&&lastFile==null){persist(lastRoute,"Recording saved");return say(src,"Retrying save.",true);}
        return say(src,"No ride recording is active.",false);
    }
    private static int status(FabricClientCommandSource src){
        if(session!=null){var s=session;return say(src,"Recording "+s.name+" • "+time(now()-s.started)+" • "+s.samples.size()+" samples. /riderecord stop",true);}
        return say(src,lastStatus.isBlank()?"Not recording. /riderecord start <name>":lastStatus,true);
    }
    private static int list(FabricClientCommandSource src){
        var list=files();src.sendFeedback(Component.literal("§bRide recording folder: ").append(LocalFileChat.path(DIR)));
        for(String name:list.stream().limit(40).toList())src.sendFeedback(Component.literal("§e"+name));
        return list.isEmpty()?say(src,"No saved ride recordings.",false):1;
    }
    private static int togglePreview(FabricClientCommandSource src){
        if(!connected())return say(src,"Enter the recorded ride world first.",false);
        if(preview!=null){preview=null;previewGeneration++;return say(src,"Ride path preview hidden.",true);}
        if(lastRoute==null)return say(src,"Use /riderecord preview <recording-name>.",false);
        if(!lastRoute.scope().equals(scope()))return say(src,"That path belongs to a different world/server.",false);
        preview=lastRoute;return say(src,"Showing fixed recorded path "+preview.name()+". Cyan: ride path. Orange: discontinuities.",true);
    }
    private static int loadPreview(FabricClientCommandSource src,String requested){
        if(!connected())return say(src,"Enter the recorded ride world first.",false);
        if(loading||saving)return say(src,"Wait for the current recording file operation.",false);
        final Path path;try{path=file(clean(requested));}catch(IOException e){return say(src,e.getMessage(),false);}
        loading=true;long token=++previewGeneration;String expected=scope();
        CompletableFuture.supplyAsync(()->{try{return RidePathRecording.read(path);}catch(IOException e){throw new java.util.concurrent.CompletionException(e);}}).whenComplete((route,error)->mc().execute(()->{
            loading=false;if(token!=previewGeneration)return;
            if(error!=null){notice("Could not preview: "+(error.getCause()!=null?error.getCause().getMessage():error.getMessage()));return;}
            if(!connected()||!expected.equals(scope())||!route.scope().equals(expected)){notice("Recording belongs to a different world/server; preview not placed.");return;}
            preview=route;lastRoute=route;lastFile=path;notice("Viewing "+route.name()+" • "+time(route.duration())+" • orange markers are teleport/gap boundaries. /riderecord preview off");
        }));
        return say(src,"Loading "+path.getFileName()+"…",true);
    }
    static LiteralArgumentBuilder<FabricClientCommandSource> commands(){
        return ClientCommands.literal("riderecord").executes(c->status(c.getSource()))
            .then(ClientCommands.literal("start").then(ClientCommands.argument("name",StringArgumentType.string()).executes(c->start(c.getSource(),StringArgumentType.getString(c,"name")))))
            .then(ClientCommands.literal("stop").executes(c->stop(c.getSource())))
            .then(ClientCommands.literal("save").executes(c->stop(c.getSource())))
            .then(ClientCommands.literal("status").executes(c->status(c.getSource())))
            .then(ClientCommands.literal("list").executes(c->list(c.getSource())))
            .then(ClientCommands.literal("preview").executes(c->togglePreview(c.getSource())).then(ClientCommands.literal("off").executes(c->{preview=null;previewGeneration++;return say(c.getSource(),"Ride path preview hidden.",true);}))
                .then(ClientCommands.argument("recording",StringArgumentType.string()).suggests((c,b)->SharedSuggestionProvider.suggest(files(),b)).executes(c->loadPreview(c.getSource(),StringArgumentType.getString(c,"recording")))));
    }
    static boolean visible(){return preview!=null&&connected()&&preview.scope().equals(scope());}
    static void hud(GuiGraphicsExtractor g){
        if(session==null&&!saving)return;var c=mc();int x=g.guiWidth()/2,y=28;
        String text=session!=null?"● REC "+session.name+" "+time(now()-session.started):"SAVING RIDE PATH…";
        int w=Math.min(g.guiWidth()-12,c.font.width(text)+12);g.fill(x-w/2,y-3,x+w/2,y+12,0xcc141621);
        g.centeredText(c.font,Component.literal(c.font.plainSubstrByWidth(text,w-8)),x,y,0xffff7676);
    }
    static void render(LevelRenderContext context,PoseStack stack){
        if(!visible())return;var camera=context.levelState().cameraRenderState;if(camera==null||camera.pos==null)return;var cam=camera.pos;var route=preview.samples();
        // Work in camera-local coordinates to avoid float precision problems at distant server coordinates.
        stack.pushPose();stack.translate(cam.x,cam.y,cam.z);
        context.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.lines(),(pose,out)->{
            int used=0;for(int i=1;i<route.size()&&used<MAX_PREVIEW_LINES;i++){
                var a=route.get(i-1);var b=route.get(i);double ax=a.x()-cam.x,ay=a.y()-cam.y+.2,az=a.z()-cam.z,bx=b.x()-cam.x,by=b.y()-cam.y+.2,bz=b.z()-cam.z;
                boolean nearA=ax*ax+ay*ay+az*az<128*128,nearB=bx*bx+by*by+bz*bz<128*128;if(!nearA&&!nearB)continue;
                if((b.flags()&RidePathRecording.BREAK_MASK)!=0){
                    if(nearA)line(out,pose,ax,ay,az,ax,ay+1.4,az,0xffffa540,3f);
                    if(nearB)line(out,pose,bx,by,bz,bx,by+1.4,bz,0xffffa540,3f);used+=2;continue;
                }
                if(line(out,pose,ax,ay,az,bx,by,bz,(b.flags()&RidePathRecording.VEHICLE)!=0?0xff65eaff:0xff9bff86,2.5f))used++;
            }
        });stack.popPose();
    }
    private static boolean line(VertexConsumer out,PoseStack.Pose p,double x,double y,double z,double X,double Y,double Z,int col,float width){
        double dx=X-x,dy=Y-y,dz=Z-z,len=Math.sqrt(dx*dx+dy*dy+dz*dz);if(len<.025)return false;
        out.addVertex(p,(float)x,(float)y,(float)z).setColor(col).setNormal(p,(float)(dx/len),(float)(dy/len),(float)(dz/len)).setLineWidth(width);
        out.addVertex(p,(float)X,(float)Y,(float)Z).setColor(col).setNormal(p,(float)(dx/len),(float)(dy/len),(float)(dz/len)).setLineWidth(width);
        return true;
    }
}
