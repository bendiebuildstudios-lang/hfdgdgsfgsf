package uk.bendiebuildstudios.partygames;

import com.google.gson.*;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.io.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

/** Client-only, reference-derived night show. All lights are drawn virtual geometry, not real entities or hardware. */
public final class PartyNightShow {
    private static final long COUNTDOWN=4000,END=NightShowFrames.END_MS;
    private static final int FULL_BRIGHT=15728880,MAX_CELLS=4096;
    private static final String TRACK="events/nightshow_avengers";
    private static final Identifier CANVAS=Identifier.fromNamespaceAndPath("minecraft","textures/block/white_wool.png");
    private static final Set<String> RETIRED=new LinkedHashSet<>();
    private static NightShowFrames.Data data;
    private static CompletableFuture<NightShowFrames.Data> loading;
    private static PartyNightShowSetup.Stage stage;
    private static Pending pending;
    private static Object world;
    private static String session="",owner="",ignored="";
    private static boolean shared,remote,audioAttempted,reduced;
    private static Object personalNightConnection;
    private static final java.nio.file.Path NIGHT_PREF=net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("partygames-night-show-autonight.txt");
    private static boolean personalNightEnabled=readNightPreference();
    static boolean autoNightEnabled(){return personalNightEnabled;}
    private static boolean readNightPreference(){try{return !java.nio.file.Files.exists(NIGHT_PREF)||!java.nio.file.Files.readString(NIGHT_PREF).trim().equalsIgnoreCase("off");}catch(Exception e){return true;}}
    private static void setNightPreference(boolean value){personalNightEnabled=value;try{java.nio.file.Files.writeString(NIGHT_PREF,value?"on":"off");}catch(Exception ignored){}if(!value)leaveWatchArea();}
    private static void leaveWatchArea(){Object previous=personalNightConnection;personalNightConnection=null;var c=Minecraft.getInstance();if(previous!=null&&c.player!=null&&c.player.connection==previous){try{c.player.connection.sendCommand("ptime reset");}catch(RuntimeException ignored){}}}
    private static void watchArea(){var c=Minecraft.getInstance();var v=stage==null?null:stage.viewer();boolean inside=personalNightEnabled&&v!=null&&c.player!=null&&world==c.level&&Math.abs(c.player.getY()-v.y())<=24&&Math.pow(c.player.getX()-v.x(),2)+Math.pow(c.player.getZ()-v.z(),2)<=Math.pow(stage.watchRadius(),2);if(!inside){leaveWatchArea();return;}if(personalNightConnection==c.player.connection)return;leaveWatchArea();try{c.player.connection.sendCommand("ptime night");personalNightConnection=c.player.connection;}catch(RuntimeException ignored){}}
    public static LiteralArgumentBuilder<FabricClientCommandSource> autoNightCommand(){return ClientCommands.literal("autonight").then(ClientCommands.literal("on").executes(c->{setNightPreference(true);return feedback(c.getSource(),"Personal night mode enabled for this client.",true);})).then(ClientCommands.literal("off").executes(c->{setNightPreference(false);return feedback(c.getSource(),"Personal night mode disabled for this client.",true);}));}
    private static long startAt,sequence,lastSequence;
    private static int ticks,pairIndex=-1;
    private static NightShowFrames.Pair pair;
    private static ShowSound sound;
    private static List<Cell> cells=List.of();
    private record Pending(PartyNightShowSetup.Stage stage,Object world,boolean practice){}
    private record Cell(float x,float y,float z,float half,int pixel){}
    private PartyNightShow(){}

    private static int feedback(FabricClientCommandSource src,String message,boolean ok){
        src.sendFeedback(Component.literal((ok?"§a":"§c")+message));return ok?1:0;
    }
    private static void notice(String message){
        var c=Minecraft.getInstance();if(c.player!=null)c.player.sendSystemMessage(Component.literal("§b"+message));
    }
    private static boolean inWorld(PartyNightShowSetup.Stage s){
        var c=Minecraft.getInstance();return s!=null&&c.level!=null&&s.dimension().equals(c.level.dimension().toString())&&s.worldKey().equals(PartyNightShowSetup.scope());
    }
    public static LiteralArgumentBuilder<FabricClientCommandSource> startCommand(){return ClientCommands.literal("start")
        .requires(s->PartyGamesClient.authorizedDeveloper())
        .executes(c->request(c.getSource(),null,false))
        .then(ClientCommands.argument("name",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(PartyNightShowSetup.names(),b)).executes(c->request(c.getSource(),StringArgumentType.getString(c,"name"),false)));}
    public static LiteralArgumentBuilder<FabricClientCommandSource> scheduleCommand(){return ClientCommands.literal("schedule")
        .requires(s->PartyGamesClient.authorizedDeveloper())
        .executes(c->schedule(c.getSource(),null))
        .then(ClientCommands.argument("name",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(PartyNightShowSetup.names(),b)).executes(c->schedule(c.getSource(),StringArgumentType.getString(c,"name"))));}
    public static LiteralArgumentBuilder<FabricClientCommandSource> announceCommand(){return ClientCommands.literal("announce")
        .requires(s->PartyGamesClient.authorizedDeveloper())
        .executes(c->schedule(c.getSource(),null))
        .then(ClientCommands.argument("name",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(PartyNightShowSetup.names(),b)).executes(c->schedule(c.getSource(),StringArgumentType.getString(c,"name"))));}
    public static LiteralArgumentBuilder<FabricClientCommandSource> cancelScheduleCommand(){return ClientCommands.literal("cancelschedule")
        .requires(s->PartyGamesClient.authorizedDeveloper())
        .executes(c->ShowSchedule.cancel("tower",c.getSource()));}
    public static LiteralArgumentBuilder<FabricClientCommandSource> skipTimerCommand(){return ClientCommands.literal("skiptimer")
        .requires(s->PartyGamesClient.authorizedDeveloper())
        .executes(c->ShowSchedule.skip("tower",c.getSource()));}
    private static int schedule(FabricClientCommandSource src,String name){
        var selected=name==null?PartyNightShowSetup.current():PartyNightShowSetup.named(name);
        if(!inWorld(selected))return feedback(src,"Select or create a show stage in this world first.",false);
        if(selected.width()<2||selected.height()<2||selected.facade().isEmpty())return feedback(src,"Map and scan the building facade before scheduling.",false);
        if(selected.warp().isBlank())return feedback(src,"Set the arrival warp with /amap show warp "+selected.name()+" <warp> first.",false);
        var viewer=selected.viewer();
        if(viewer==null)return feedback(src,"Set the audience circle center with /amap show viewer "+selected.name()+" first.",false);
        int result=ShowSchedule.schedule("tower","Avengers: Power the Night",selected.name(),selected.warp(),src,()->{
            if(stage!=null||pending!=null||PartyStageShow.active()||PartyParade.active()){notice("The scheduled night show could not start because another show is running.");return;}
            request(src,selected.name(),false);
        },payload->{ShowSchedule.circlePayload(payload,viewer.x(),viewer.y(),viewer.z(),selected.watchRadius());PartyGamesRelayClient.sendNightShowEvent(payload);});
        if(result>0)ShowSchedule.setCircle("tower",viewer.x(),viewer.y(),viewer.z(),selected.watchRadius());
        return result;
    }
    public static LiteralArgumentBuilder<FabricClientCommandSource> testCommand(){return ClientCommands.literal("test")
        .requires(s->PartyGamesClient.authorizedDeveloper())
        .executes(c->request(c.getSource(),null,true))
        .then(ClientCommands.argument("name",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(PartyNightShowSetup.names(),b)).executes(c->request(c.getSource(),StringArgumentType.getString(c,"name"),true)));}
    public static LiteralArgumentBuilder<FabricClientCommandSource> stopCommand(){return ClientCommands.literal("stop")
        .executes(c->{ShowSchedule.clearCircle("tower");if(pending==null&&stage==null){PartyNightShowHideArea.hidePreview();return feedback(c.getSource(),"No night show running; any hide preview restored.",true);}
            if(stage!=null){if(shared&&!remote)publish(false);else if(remote)ignored=session;clear();}pending=null;
            return feedback(c.getSource(),"Night show stopped on this client.",true);});}
    public static LiteralArgumentBuilder<FabricClientCommandSource> statusCommand(){return ClientCommands.literal("status")
        .executes(c->feedback(c.getSource(),stage!=null?"Show "+stage.name()+" ("+Math.max(0,elapsed()/1000)+" / 583 s)":
            pending!=null?"Reference data loading.":"Night show idle.",true));}
    public static LiteralArgumentBuilder<FabricClientCommandSource> effectsCommand(){return ClientCommands.literal("effects")
        .then(ClientCommands.literal("low").executes(c->{reduced=true;return feedback(c.getSource(),"Reduced night show effects.",true);}))
        .then(ClientCommands.literal("full").executes(c->{reduced=false;return feedback(c.getSource(),"Full night show effects.",true);}));}
    private static int request(FabricClientCommandSource source,String name,boolean practice){
        var c=Minecraft.getInstance();var selected=name==null?PartyNightShowSetup.current():PartyNightShowSetup.named(name);
        if(!inWorld(selected))return feedback(source,"Select or create a show stage in this world first.",false);
        if(selected.width()<2||selected.height()<2||selected.facade().isEmpty())return feedback(source,"Mark pos1 and pos2, then scan the building facade before starting.",false);
        if(!practice&&PartyGamesRelayClient.isConnected()&&!PartyGamesRelayClient.isHost())
            return feedback(source,"The party host starts the shared show. Use /amap show test for a local rehearsal.",false);
        if(stage!=null){if(shared&&!remote)publish(false);clear();}
        pending=new Pending(selected,c.level,practice);ensureData();
        if(data!=null){beginPending();return feedback(source,"Night show starts in four seconds.",true);}
        return feedback(source,"Loading the installed night show reference.",true);
    }
    private static void ensureData(){
        if(data!=null||loading!=null)return;
        var resources=Minecraft.getInstance().getResourceManager();
        loading=CompletableFuture.supplyAsync(()->{
            var inputs=new ArrayList<InputStream>();
            try{
                // The visual decoder may publish independently compressed chunks to bound packaging size.
                for(int i=0;i<32;i++){
                    var id=Identifier.fromNamespaceAndPath("partygames",String.format(Locale.ROOT,"nightshow/reference-%02d.mpv1.gz",i));
                    var resource=resources.getResource(id);if(resource.isEmpty())break;
                    inputs.add(resource.get().open());
                }
                if(inputs.isEmpty()){
                    var resource=resources.getResource(Identifier.fromNamespaceAndPath("partygames","nightshow/reference.mpv1.gz"));
                    if(resource.isPresent())inputs.add(resource.get().open());
                }
                var result=NightShowFrames.read(inputs);
                if((long)result.frames().size()*result.period()<END-250||((long)result.frames().size()-1)*result.period()>END+1000)
                    throw new IOException("Incomplete night show reference");
                return result;
            }catch(IOException e){throw new java.util.concurrent.CompletionException(e);}
            finally{for(var in:inputs)try{in.close();}catch(IOException ignored){}}
        });
    }
    private static void beginPending(){
        var p=pending;pending=null;if(p==null||p.world()!=Minecraft.getInstance().level||!inWorld(p.stage()))return;
        if(!p.practice()&&PartyGamesRelayClient.isConnected()&&!PartyGamesRelayClient.isHost()){notice("Only the party host can start the shared show.");return;}
        install(p.stage(),UUID.randomUUID().toString(),System.currentTimeMillis()+COUNTDOWN,false,
            !p.practice()&&PartyGamesRelayClient.isConnected(),PartyGamesRelayClient.playerId());
        publish(true);
    }
    private static void install(PartyNightShowSetup.Stage next,String id,long start,boolean guest,boolean party,String host){
        clear();stage=next;session=id;startAt=start;remote=guest;shared=party;owner=host;
        world=Minecraft.getInstance().level;
        var mc=Minecraft.getInstance();
        if(personalNightEnabled&&mc.player!=null){Object prior=ShowSchedule.takeCircleConnection("tower");if(prior!=null&&prior==mc.player.connection)personalNightConnection=prior;}
        PartyNightShowHideArea.start(next);audioAttempted=false;sequence=lastSequence=0;ticks=0;pairIndex=-1;
        ensureData();if(data!=null)buildCells();
    }
    private static long elapsed(){return System.currentTimeMillis()-startAt;}
    public static boolean visible(){return stage!=null&&data!=null;}
    public static boolean active(){return stage!=null;}
    private static void retire(String id){if(id==null||id.isEmpty())return;RETIRED.add(id);while(RETIRED.size()>32)RETIRED.remove(RETIRED.iterator().next());}
    private static void clear(){
        PartyNightShowHideArea.stop();leaveWatchArea();retire(session);if(sound!=null){try{Minecraft.getInstance().getSoundManager().stop(sound);}catch(RuntimeException ignored){}sound=null;}
        stage=null;world=null;session=owner="";shared=remote=false;pair=null;pairIndex=-1;cells=List.of();
    }
    private static void publish(boolean active){
        if(!shared||remote||stage==null||!PartyGamesRelayClient.isHost())return;
        var payload=new JsonObject();payload.addProperty("session",session);payload.addProperty("active",active);
        payload.addProperty("seq",++sequence);payload.addProperty("elapsed",elapsed());
        if(active)payload.add("stage",PartyNightShowSetup.encodeStage(stage));
        PartyGamesRelayClient.sendNightShowEvent(payload);
    }
    private static boolean host(String actor){return PartyGamesRelayClient.players().stream().anyMatch(p->p.host()&&p.id().equals(actor));}
    public static void receive(String actor,JsonObject message){
        if(ShowSchedule.receive("tower",actor,message))return;
        if(actor==null||actor.equals(PartyGamesRelayClient.playerId())||!PartyGamesRelayClient.isConnected()||!host(actor)||message==null)return;
        try{
            String id=message.get("session").getAsString();UUID.fromString(id);
            if(RETIRED.contains(id)||ignored.equals(id))return;
            long seq=message.get("seq").getAsLong();if(seq<=0||seq>1_000_000)return;
            boolean same=stage!=null&&remote&&session.equals(id)&&owner.equals(actor);
            if(same&&seq<=lastSequence)return;
            if(!message.get("active").getAsBoolean()){if(same)clear();else retire(id);return;}
            long age=message.get("elapsed").getAsLong();
            long now=System.currentTimeMillis(),corrected=NightShowFrames.reconcileStart(startAt,now,age,!same);
            if(!same){
                if(stage!=null&&!remote)return;var next=PartyNightShowSetup.decodeStage(message.getAsJsonObject("stage"));
                if(!inWorld(next)||next.width()<2||next.height()<2||next.facade().isEmpty())return;
                pending=null;install(next,id,corrected,true,true,actor);
            }else startAt=corrected;
            lastSequence=seq;
        }catch(RuntimeException ignored){}
    }
    private static final class ShowSound extends AbstractTickableSoundInstance {
        final String id=session;
        ShowSound(){
            super(SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath("partygames",TRACK)),SoundSource.RECORDS,RandomSource.create());
            looping=false;relative=true;attenuation=SoundInstance.Attenuation.NONE;volume=1;pitch=1;x=y=z=0;
        }
        @Override public void tick(){if(stage==null||!session.equals(id)||elapsed()>END+500)stop();}
    }
    private static void audio(long ms){
        if(audioAttempted||ms<0)return;audioAttempted=true;
        // The sound manager has no seek API. Never start the full soundtrack off-time for a late viewer.
        if(ms>900)return;
        if(Minecraft.getInstance().getResourceManager().getResource(Identifier.fromNamespaceAndPath("partygames","sounds/"+TRACK+".ogg")).isEmpty())return;
        try{sound=new ShowSound();Minecraft.getInstance().getSoundManager().play(sound);}catch(RuntimeException ignored){}
    }
    public static void tick(){
        var c=Minecraft.getInstance();
        if(pending!=null&&pending.world()!=c.level)pending=null;
        if(loading!=null&&loading.isDone()){
            try{data=loading.join();}catch(RuntimeException e){
                if(pending!=null||stage!=null)notice("Night show reference could not be loaded.");
                pending=null;ShowSchedule.clearCircle("tower");if(stage!=null){if(shared&&!remote)publish(false);clear();}
            }finally{loading=null;}
            if(data!=null){if(stage!=null)buildCells();if(pending!=null)beginPending();}
        }
        if(stage==null){leaveWatchArea();return;}
        if(c.level==null||world!=c.level||shared&&!PartyGamesRelayClient.isConnected()||
            remote&&!host(owner)||shared&&!remote&&!PartyGamesRelayClient.isHost()){
            clear();return;
        }
        long ms=elapsed();
        if(ms>END){if(!remote)publish(false);clear();notice("Night show finished.");return;}
        watchArea();
        // Clock/audio remain tied to the supplied soundtrack even if the graphics file is loading.
        audio(ms);
        if(data!=null&&ms>=0){
            int index=data.index(ms);
            if(index!=pairIndex){
                pair=NightShowFrames.pair(data.frames().get(index),data.frames().get(Math.min(index+1,data.frames().size()-1)));
                pairIndex=index;
            }
        }
        if(!remote&&++ticks>=80){ticks=0;publish(true);}
    }

    private static void buildCells(){
        if(data==null||stage==null)return;
        var out=new ArrayList<Cell>();var center=stage.center();
        if(center==null)return;
        int w=stage.width(),h=stage.height();double nx=stage.facing().dx(),nz=stage.facing().dz();
        if(!stage.facade().isEmpty()){
            for(var cell:stage.facade()){
                if(out.size()>=MAX_CELLS)break;
                out.add(new Cell((float)(cell.x()+.5+nx*.51-center.x()),(float)(cell.y()+.5-center.y()),(float)(cell.z()+.5+nz*.51-center.z()),
                    .495f,pixel(cell.u(),cell.v(),w,h)));
            }
        }else{
            int step=Math.max(1,(int)Math.ceil(Math.sqrt((double)w*h/MAX_CELLS)));
            for(int v=0;v<h&&out.size()<MAX_CELLS;v+=step)for(int u=0;u<w&&out.size()<MAX_CELLS;u+=step){
                int cw=Math.min(step,w-u),ch=Math.min(step,h-v);
                var p=stage.at(u+(cw-1)/2,v+(ch-1)/2,0);
                out.add(new Cell((float)(p.x()+nx*.51-center.x()),(float)(p.y()-center.y()),(float)(p.z()+nz*.51-center.z()),Math.min(cw,ch)*.495f,pixel(u+cw/2,v+ch/2,w,h)));
            }
        }
        cells=List.copyOf(out);
    }
    private static int pixel(int u,int v,int w,int h){
        int x=Math.max(0,Math.min(data.width()-1,(int)((u+.5)/w*data.width())));
        int row=Math.max(0,Math.min(data.height()-1,(int)((h-v-.5)/h*data.height())));
        return row*data.width()+x;
    }
    private static boolean near(PartyNightShowSetup.Stage s){
        var p=Minecraft.getInstance().player;var center=s.center();
        if(p==null||center==null)return false;
        double range=Math.min(384,Math.max(176,s.height()*3.0+s.width()));
        return p.distanceToSqr(center.x(),center.y(),center.z())<=range*range;
    }
    public static void render(LevelRenderContext ctx,PoseStack stack){
        var current=stage;var framePair=pair;var activeData=data;
        if(current==null||framePair==null||activeData==null||!near(current))return;
        long ms=elapsed();if(ms<0||ms>END)return;
        // Capture immutable frame references and primitive values; rendering callback may execute later.
        double fraction=activeData.index(ms)==pairIndex?activeData.fraction(ms):1;
        var center=current.center();List<Cell> surface=cells;
        float nx=current.facing().dx(),nz=current.facing().dz(),rx=nz,rz=-nx;
        // Match exact stage left-to-right mapping regardless of facing convention.
        if(current.width()>1){var a=current.at(0,0,0);var b=current.at(1,0,0);rx=(float)(b.x()-a.x());rz=(float)(b.z()-a.z());}
        final float rightX=rx,rightZ=rz,scale=current.height()/1000f,dronePlane=(float)((current.frontX()-center.x())*nx+(current.frontZ()-center.z())*nz);
        final boolean low=reduced;final int height=current.height(),width=current.width();
        stack.pushPose();stack.translate(center.x(),center.y(),center.z());
        ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entityTranslucent(CANVAS),(pose,out)->{
            int skip=low?2:1;
            for(int i=0;i<surface.size();i+=skip){
                var cell=surface.get(i);int color=NightShowFrames.blend(NightShowFrames.pixel(framePair.a(),cell.pixel()),NightShowFrames.pixel(framePair.b(),cell.pixel()),fraction);
                int intensity=NightShowFrames.intensity(color);if(intensity<14)continue;
                quad(out,pose,cell.x(),cell.y(),cell.z(),cell.half(),cell.half(),rightX,rightZ,nx,nz,0xc9000000|color);
            }
            drawPoints(out,pose,framePair,fraction,scale,rightX,rightZ,nx,nz,dronePlane,low);
            if(!low)drawAmbience(out,pose,framePair,fraction,ms,width,height,rightX,rightZ,nx,nz);
        });
        stack.popPose();
    }
    private static void drawPoints(VertexConsumer out,PoseStack.Pose pose,NightShowFrames.Pair pair,double f,float scale,float rx,float rz,float nx,float nz,float plane,boolean low){
        var a=pair.a();var b=pair.b();int stride=low?2:1;
        for(int i=0;i<a.count();i+=stride){
            int j=pair.mapping()[i];if(j<0&&f>=.5)continue;
            double x=a.x()[i],y=a.y()[i];int color=a.color()[i],alpha=255;
            if(j>=0){x+=(b.x()[j]-x)*f;y+=(b.y()[j]-y)*f;color=NightShowFrames.blend(color,b.color()[j],f);}
            else alpha=(int)(255*(1-2*f));
            point(out,pose,(float)x*scale,(float)y*scale,color,alpha,scale,rx,rz,nx,nz,plane,low);
        }
        if(f>=.5)for(int j=0;j<b.count();j+=stride)if(!pair.matched()[j])
            point(out,pose,b.x()[j]*scale,b.y()[j]*scale,b.color()[j],(int)(255*(2*f-1)),scale,rx,rz,nx,nz,plane,low);
    }
    private static void point(VertexConsumer out,PoseStack.Pose pose,float side,float y,int color,int alpha,float scale,float rx,float rz,float nx,float nz,float plane,boolean low){
        if(alpha<=12||NightShowFrames.intensity(color)<10)return;
        float size=Math.max(.09f,Math.min(.48f,scale*3.7f)),x=side*rx+nx*(plane+.07f),z=side*rz+nz*(plane+.07f);
        if(!low)quad(out,pose,x,y,z,size*2.15f,size*2.15f,rx,rz,nx,nz,(alpha/4)<<24|color);
        quad(out,pose,x+nx*.02f,y,z+nz*.02f,size,size,rx,rz,nx,nz,alpha<<24|color);
        if(!low)quad(out,pose,x,y,z,size*.65f,size*.65f,nx,nz,rx,rz,alpha<<24|color);
    }
    private static void drawAmbience(VertexConsumer out,PoseStack.Pose pose,NightShowFrames.Pair pair,double f,long ms,int width,int height,float rx,float rz,float nx,float nz){
        int color=NightShowFrames.blend(pair.a().effect(),pair.b().effect(),f);
        int confidence=(int)Math.round(pair.a().confidence()*(1-f)+pair.b().confidence()*f);
        int power=NightShowFrames.intensity(color);if(power<42||confidence<30)return;
        int alpha=Math.min(105,power/2)*confidence/255;
        for(int i=0;i<4;i++){
            float base=(i-1.5f)*width*.22f;
            float dest=base+(float)Math.sin(ms*.0018+i*1.8)*width*.65f;
            float y=height*(.7f+.16f*(float)Math.sin(ms*.0011+i));
            beam(out,pose,base,dest,y,(alpha<<24)|color,rx,rz,nx,nz);
        }
        if(power>150){
            double beat=(ms%900)/900d;float radius=(float)(height*.05+height*.13*beat);
            for(int i=0;i<14;i++){
                double angle=i*Math.PI*2/14+ms*.001;
                float side=(float)Math.cos(angle)*radius,y=height*1.08f+(float)Math.sin(angle)*radius;
                quad(out,pose,side*rx+nx*.12f,y,side*rz+nz*.12f,.15f,.15f,rx,rz,nx,nz,((int)(alpha*(1-beat))<<24)|color);
            }
        }
    }
    private static void beam(VertexConsumer out,PoseStack.Pose p,float base,float dest,float y,int color,float rx,float rz,float nx,float nz){
        float off=.09f;float x1=(base-.18f)*rx+nx*off,z1=(base-.18f)*rz+nz*off;
        float x2=(base+.18f)*rx+nx*off,z2=(base+.18f)*rz+nz*off;
        float x3=(dest+.8f)*rx+nx*off,z3=(dest+.8f)*rz+nz*off;
        float x4=(dest-.8f)*rx+nx*off,z4=(dest-.8f)*rz+nz*off;
        vertex(out,p,x1,0,z1,0,1,nx,nz,color);vertex(out,p,x2,0,z2,1,1,nx,nz,color);
        vertex(out,p,x3,y,z3,1,0,nx,nz,color&0x00ffffff);vertex(out,p,x4,y,z4,0,0,nx,nz,color&0x00ffffff);
    }
    private static void quad(VertexConsumer out,PoseStack.Pose p,float x,float y,float z,float w,float h,float rx,float rz,float nx,float nz,int color){
        float dx=rx*w,dz=rz*w;
        vertex(out,p,x-dx,y-h,z-dz,0,1,nx,nz,color);vertex(out,p,x+dx,y-h,z+dz,1,1,nx,nz,color);
        vertex(out,p,x+dx,y+h,z+dz,1,0,nx,nz,color);vertex(out,p,x-dx,y+h,z-dz,0,0,nx,nz,color);
    }
    private static void vertex(VertexConsumer out,PoseStack.Pose p,float x,float y,float z,float u,float v,float nx,float nz,int color){
        out.addVertex(p,x,y,z).setColor(color).setUv(u,v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(p,nx,0,nz);
    }
}
