package uk.bendiebuildstudios.partygames;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Client-only, world-anchored Small World-inspired scenic overlay.
 * The real boat, server path, collision, inventory, camera and controls are untouched.
 */
public final class PartySmallWorld {
    private PartySmallWorld(){}
    private static final int LIGHT=15728880;
    private static final boolean SODIUM=FabricLoader.getInstance().isModLoaded("sodium");
    private static final double START_RADIUS=12, ROUTE_RADIUS=7.5;
    private static final double AHEAD_BLOCKS=64, BEHIND_BLOCKS=24;
    private static final double STATIC_LOOKAHEAD=56, ANIMATED_RANGE=24;
    private static final String DEFAULT="Pirates";
    private static long generation;
    private static boolean loading;
    private static Session session;
    private static volatile WorldMask activeMask;
    private record WorldMask(ClientLevel level,SmallWorldPath.Mask mask){}
    private record Dirty(ClientLevel world,SmallWorldPath.Section section){}
    private record SceneSlot(int ordinal,int count){}
    private static Map<Integer,SceneSlot> stationSlots(List<SmallWorldPath.Node> nodes){
        Map<Integer,SceneSlot> out=new HashMap<>();List<Integer> run=new ArrayList<>();SmallWorldPath.Theme prior=null;
        for(int i=0;i<nodes.size()-1;i++){var theme=nodes.get(i).theme();if(prior!=null&&theme!=prior){for(int j=0;j<run.size();j++)out.put(run.get(j),new SceneSlot(j,run.size()));run.clear();}if(i%3==0||theme!=prior||i==0)run.add(i);prior=theme;}
        for(int j=0;j<run.size();j++)out.put(run.get(j),new SceneSlot(j,run.size()));return Map.copyOf(out);
    }
    private static final ArrayDeque<Dirty> dirty=new ArrayDeque<>();
    private static final Set<Dirty> dirtySet=new HashSet<>();
    private static final Map<Dirty,Integer> secondPass=new HashMap<>();
    private record Prepared(SmallWorldPath path,Map<Integer,SceneSlot> slots,List<List<Face>> shell,Map<Integer,List<Box>> props,Map<Integer,List<Box>> posedDolls){}
    private static final class Session{
        final SmallWorldPath path;final ClientLevel world;final boolean preview;final Map<Integer,SceneSlot> slots;
        final List<List<Face>> shell;final Map<Integer,List<Box>> props,posedDolls;
        final Map<Integer,List<Box>> frameDolls=new HashMap<>();
        final Map<SmallWorldDolls.Pose,Boolean> nativeDolls=new IdentityHashMap<>();
        SmallWorldPath.Theme lastTitle;
        SmallWorldPath.Mask mask=SmallWorldPath.Mask.empty();
        int cursor,offRoute,unmounted,maskBucket=Integer.MIN_VALUE;
        double distance;
        long ms;
        boolean started,maskOn,maskWarned;
        boolean audioAttempted;
        SimpleSoundInstance audio;
        Session(Prepared p,ClientLevel w,boolean preview){path=p.path();world=w;this.preview=preview;slots=p.slots();shell=p.shell();props=p.props();posedDolls=p.posedDolls();}
    }
    private static Minecraft mc(){return Minecraft.getInstance();}
    static boolean visible(){Session s=session;return PartySmallWorldClassic.visible()||s!=null&&s.world==mc().level&&(s.preview||s.started);}
    static boolean active(){return session!=null||loading||PartySmallWorldClassic.active();}
    private static int say(FabricClientCommandSource s,String text,boolean good){s.sendFeedback(Component.literal((good?"§a":"§e")+text));return good?1:0;}
    private static void notice(String text){var p=mc().player;if(p!=null)p.sendSystemMessage(Component.literal("§d[Small World RELEASE] §r"+text));}
    private static LiteralArgumentBuilder<FabricClientCommandSource> option(String label,boolean preview){
        return ClientCommands.literal(label).executes(c->request(c.getSource(),DEFAULT,preview))
            .then(ClientCommands.argument("recording",StringArgumentType.string()).suggests((c,b)->SharedSuggestionProvider.suggest(PartyRideRecorder.localRecordings(),b))
                .executes(c->request(c.getSource(),StringArgumentType.getString(c,"recording"),preview))
                .then(ClientCommands.literal("release").executes(c->request(c.getSource(),StringArgumentType.getString(c,"recording"),preview)))
                .then(ClientCommands.literal("test").executes(c->PartySmallWorldClassic.request(c.getSource(),StringArgumentType.getString(c,"recording"),preview))));
    }
    static LiteralArgumentBuilder<FabricClientCommandSource> commands(){
        return ClientCommands.literal("smallworld").executes(c->request(c.getSource(),DEFAULT,false))
            .then(option("start",false)).then(option("preview",true)).then(SmallWorldDolls.commands())
            .then(ClientCommands.literal("test").executes(c->PartySmallWorldClassic.request(c.getSource(),DEFAULT,false)))
            .then(ClientCommands.literal("release").executes(c->request(c.getSource(),DEFAULT,false)))
            .then(ClientCommands.literal("stop").executes(c->{stop();return say(c.getSource(),"Small World overlay stopped; original terrain is being restored.",true);}))
            .then(ClientCommands.literal("status").executes(c->{if(PartySmallWorldClassic.active())return PartySmallWorldClassic.statusFeedback(c.getSource());Session s=session;if(loading)return say(c.getSource(),"Preparing RELEASE recorded route…",true);if(s==null)return say(c.getSource(),"No overlay. /smallworld start Pirates test|release",true);return say(c.getSource(),"RELEASE • "+s.path.source().name()+" • "+(s.preview?"preview":s.started?"riding":"waiting for boat")+" • "+(int)(100*s.distance/s.path.length())+"% • "+SmallWorldPath.theme(s.ms,s.path.duration()).title+" • mask "+(s.maskOn?"on":"unavailable/off"),true);}))
            .then(ClientCommands.literal("mask").executes(c->{if(PartySmallWorldClassic.active())return PartySmallWorldClassic.maskFeedback(c.getSource());Session s=session;if(s==null)return say(c.getSource(),"Start or preview a recording first.",false);if(s.maskOn){clearMask(s);return say(c.getSource(),"Original terrain restored; scenic overlay remains.",true);}if(!enableMask(s))return say(c.getSource(),"Renderer mask unavailable. Wait for terrain loading or use supported Sodium/vanilla renderer.",false);return say(c.getSource(),"Local corridor mask enabled.",true);}))
            .then(ClientCommands.literal("guide").executes(c->say(c.getSource(),"At boarding point: /smallworld start Pirates test (original narration) or /smallworld start Pirates release (refined video layout). Board normally. /smallworld preview Pirates test|release previews; /smallworld stop restores terrain. No server blocks/controls are changed.",true)));
    }
    private static int request(FabricClientCommandSource source,String name,boolean preview){
        var c=mc();if(c.player==null||c.level==null||c.getConnection()==null)return say(source,"Enter the recorded ride world first.",false);
        if(active())return say(source,"Stop the current Small World overlay first.",false);
        if(!WorldGameExclusivity.allowOther()||PartyNightShow.active()||PartyStageShow.active())return say(source,"Stop the current game/show first.",false);
        long token=++generation;ClientLevel world=c.level;loading=true;
        CompletableFuture.supplyAsync(()->{try{return prepare(SmallWorldPath.build(PartyRideRecorder.readLocalRecording(name)));}catch(IOException|RuntimeException ex){throw new java.util.concurrent.CompletionException(ex);}})
            .whenComplete((prepared,err)->mc().execute(()->{
                if(token!=generation)return;loading=false;
                if(err!=null){notice(err.getCause()==null?"Could not load this recording.":String.valueOf(err.getCause().getMessage()));return;}
                SmallWorldPath path=prepared.path();
                if(mc().level!=world||mc().player==null||!PartyRideRecorder.matchesLocalWorld(path.source())){notice("Recording belongs to a different server/dimension.");return;}
                var player=mc().player;
                if(path.startDistance(player.getX(),player.getY(),player.getZ())>START_RADIUS){notice("Return to the recorded boat boarding point (within 12 blocks) and start again.");return;}
                Session next=new Session(prepared,world,preview);session=next;
                if(preview){next.started=true;if(!enableMask(next))warnMask(next);notice("Entrance preview ready. /smallworld stop to restore terrain.");}
                else if(player.isPassenger()){begin(next);}
                else{notice("Route armed. Board the real boat normally; overlay and corridor mask start on boarding. /smallworld stop cancels.");}
            }));
        return say(source,"Preparing local "+name+" recording, scenic corridor and render mask…",true);
    }
    private static void begin(Session s){
        s.started=true;if(!s.maskOn&&!s.maskWarned&&!enableMask(s))warnMask(s);
        updateAudio(s);
        notice("Small World overlay started. Ride the real boat normally.");
        showSceneTitle(s);
    }
    private static void stopAudio(Session s){
        if(s.audio!=null){try{mc().getSoundManager().stop(s.audio);}catch(RuntimeException ignored){}s.audio=null;}
    }
    private static void updateAudio(Session s){
        if(s.preview||!s.started||s.audioAttempted)return;
        // The continuous user-supplied recording is queued exactly once on
        // boarding. Never stop/restart at a scenic cue or poll a loading sound.
        s.audioAttempted=true;
        String event="events/small_world_release_full";
        try{
            if(mc().getResourceManager().getResource(Identifier.fromNamespaceAndPath("partygames","sounds/"+event+".ogg")).isEmpty()){notice("Continuous ride audio is not available in this build.");return;}
            s.audio=SimpleSoundInstance.forUI(SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath("partygames",event)),1f,.90f);
            mc().getSoundManager().play(s.audio);
        }catch(RuntimeException ignored){s.audio=null;notice("Could not start continuous ride audio.");}
    }
    private static void warnMask(Session s){if(s.maskWarned)return;s.maskWarned=true;notice("Render mask is not available on this renderer yet; the scenery overlay can still be previewed. /smallworld mask retries.");}
    private static boolean enableMask(Session s){
        if(s.world!=mc().level||!PartyNightShowHideArea.corridorMaskSupported())return false;
        s.maskOn=true;s.maskWarned=false;s.maskBucket=Integer.MIN_VALUE;updateMask(s);return true;
    }
    private static void updateMask(Session s){
        if(!s.maskOn)return;int bucket=SmallWorldPath.distanceBucket(s.distance);if(bucket==s.maskBucket)return;s.maskBucket=bucket;
        SmallWorldPath.Mask next=s.path.maskDistance(s.distance),old=s.mask;s.mask=next;activeMask=new WorldMask(s.world,next);
        schedule(s.world,old.changed(next));
    }
    private static void clearMask(Session s){
        s.maskOn=false;WorldMask w=activeMask;if(w!=null&&w.level==s.world)activeMask=null;
        schedule(s.world,s.mask.changed(SmallWorldPath.Mask.empty()));s.mask=SmallWorldPath.Mask.empty();s.maskBucket=Integer.MIN_VALUE;
    }
    public static boolean hidden(ClientLevel level,int x,int y,int z){WorldMask mask=activeMask;return PartySmallWorldClassic.hidden(level,x,y,z)||mask!=null&&mask.level==level&&mask.mask.hidden(x,y,z);}
    private static void schedule(ClientLevel world,List<SmallWorldPath.Section> sections){
        if(world!=mc().level)return;
        var p=mc().player;int px=p==null?0:Math.floorDiv((int)Math.floor(p.getX()),16),py=p==null?0:Math.floorDiv((int)Math.floor(p.getY()),16),pz=p==null?0:Math.floorDiv((int)Math.floor(p.getZ()),16);
        // Include adjacent sections for exposed faces and ambient occlusion, but
        // enqueue each exact section once instead of rebuilding overlapping
        // 27-section cuboids for every changed section.
        for(var section:sections)for(int dx=-1;dx<=1;dx++)for(int dy=-1;dy<=1;dy++)for(int dz=-1;dz<=1;dz++){
            Dirty d=new Dirty(world,new SmallWorldPath.Section(section.x()+dx,section.y()+dy,section.z()+dz));
            dirtySet.add(d);secondPass.put(d,24);
        }
        dirtySet.removeIf(d->d.world!=world);secondPass.keySet().removeIf(d->d.world!=world);
        List<Dirty> priority=new ArrayList<>(dirtySet);
        priority.sort(Comparator.comparingInt(d->Math.abs(d.section.x()-px)+Math.abs(d.section.y()-py)+Math.abs(d.section.z()-pz)));
        dirty.clear();dirty.addAll(priority);
    }
    private static void refresh(){
        // Wait until a section's primary rebuild is actually queued before
        // scheduling the second pass, even if an earlier load still has work.
        for(var it=secondPass.entrySet().iterator();it.hasNext();){var e=it.next();if(e.getKey().world!=mc().level){it.remove();continue;}
            if(e.getValue()<=1){if(dirtySet.contains(e.getKey())){e.setValue(8);continue;}dirtySet.add(e.getKey());dirty.addLast(e.getKey());it.remove();}
            else e.setValue(e.getValue()-1);
        }
        // At most ten unique sections per client tick. No chunk loads or
        // physical block changes. Original meshes restore via the same queue.
        for(int i=0;i<10&&!dirty.isEmpty();i++){Dirty d=dirty.removeFirst();dirtySet.remove(d);if(d.world!=mc().level)continue;var section=d.section;
            int[] bounds={section.x(),section.y(),section.z(),section.x(),section.y(),section.z()};
            d.world.setSectionRangeDirty(bounds[0],bounds[1],bounds[2],bounds[3],bounds[4],bounds[5]);
            if(SODIUM)SodiumNightShowCompat.rebuild(bounds);
        }
    }
    static void stop(){
        PartySmallWorldClassic.stop();generation++;loading=false;Session s=session;session=null;
        if(s!=null){clearMask(s);stopAudio(s);}SmallWorldDolls.clear();
    }
    static void tick(){
        PartySmallWorldClassic.tick();refresh();Session s=session;if(s==null)return;
        var c=mc();if(c.player==null||c.level!=s.world||!PartyRideRecorder.matchesLocalWorld(s.path.source())||WorldGameExclusivity.active()||PartyNightShow.active()||PartyStageShow.active()){stop();return;}
        var p=c.player;
        if(s.preview){if(s.path.startDistance(p.getX(),p.getY(),p.getZ())>22)stop();return;}
        if(!s.started){if(s.path.startDistance(p.getX(),p.getY(),p.getZ())>START_RADIUS){stop();notice("Left the boarding area; Small World cancelled.");return;}if(p.isPassenger())begin(s);else return;}
        if(!p.isPassenger()){
            // Short vehicle handoffs/splash transitions can temporarily clear the passenger flag.
            // Keep the fixed scenery and continue matching the boat corridor during this grace.
            if(++s.unmounted>80){stop();notice("Boat ride ended; original terrain restored.");return;}
        }else s.unmounted=0;
        SmallWorldPath.Match m=s.path.nearest(p.getX(),p.getY(),p.getZ(),s.cursor,s.distance);
        if(m==null||m.error()>ROUTE_RADIUS){
            if(++s.offRoute>40){stop();notice("Boat left the recorded corridor; original terrain restored.");}
            return;
        }
        s.offRoute=0;
        // Nearest continuous segment, not wall clock or head yaw. Progress never
        // jumps across nearby stacked/parallel segments and doesn't rewind when the boat pauses.
        if(m.distance()+.65>=s.distance){s.cursor=Math.max(s.cursor,m.segment());if(m.distance()>=s.distance){s.distance=m.distance();s.ms=Math.max(s.ms,m.ms());}}
        if(!s.maskOn&&s.maskWarned&&PartyNightShowHideArea.corridorMaskSupported())enableMask(s);
        updateMask(s);updateAudio(s);showSceneTitle(s);
        if(s.distance>=s.path.length()-1.3&&s.ms>=s.path.duration()-4000){stop();notice("Small World route complete. Original terrain restored.");}
    }
    private static void showSceneTitle(Session s){
        var theme=SmallWorldPath.theme(s.ms,s.path.duration());if(theme==s.lastTitle)return;s.lastTitle=theme;
        notice("§f"+theme.title);
    }
    // The remaining code is drawing only. All positions use recorded world nodes.
    private enum Mat{
        PAINT("white_concrete"), OAK("oak_planks"), BIRCH("birch_planks"), SPRUCE("spruce_planks"),
        GOLD("gold_block"), QUARTZ("quartz_block_side"), BLUE("blue_concrete"), CYAN("cyan_concrete"),
        WHITE("white_wool"), RED("red_terracotta"), PINK("pink_terracotta"), GREEN("green_terracotta"),
        BROWN("brown_terracotta"), SAND("sandstone_top"), RED_SAND("red_sandstone"), SNOW("snow"),
        BRICKS("bricks"), DARK("polished_blackstone"), IRON("iron_block"), LAMP("redstone_lamp_on"),
        PRISMARINE("dark_prismarine"), HAY("hay_block_side"), PURPLE("purple_concrete"), LEAVES("oak_leaves"), BLUE_ICE("blue_ice"), PACKED_ICE("packed_ice"), PEACH("orange_terracotta"), LILAC("magenta_concrete"), BLACK_IRON("blackstone"), AQUA("cyan_concrete");
        final Identifier texture;Mat(String path){texture=Identifier.fromNamespaceAndPath("minecraft","textures/block/"+path+".png");}
    }
    private record Box(double x,double y,double z,double w,double h,double d,Mat mat,int color,String model,SmallWorldDolls.Pose doll,int part){
        Box(double x,double y,double z,double w,double h,double d,Mat mat,int color,String model){this(x,y,z,w,h,d,mat,color,model,null,0);}
    }
    private record Face(Vec3 a,Vec3 b,Vec3 c,Vec3 d,Mat mat,int color){}
    private static void box(List<Box> boxes,Mat mat,double x,double y,double z,double w,double h,double d,int color){if(w>0&&h>0&&d>0)boxes.add(new Box(x,y,z,w,h,d,mat,color,null));}
    private static void block(List<Box> boxes,Mat mat,double x,double y,double z,double w,double h,double d){box(boxes,mat,x,y,z,w,h,d,0xffffffff);}
    private static void center(List<Box> boxes,Mat mat,double x,double y,double z,double w,double h,double d,int color){box(boxes,mat,x-w/2,y-h/2,z-d/2,w,h,d,color);}
    private static void prop(List<Box> boxes,String item,double x,double y,double z,double scale){boxes.add(new Box(x,y,z,scale,0,0,Mat.PAINT,0xffffffff,item));}
    private static Vec3 at(SmallWorldPath.Node n,double side,double y){return new Vec3(n.x()+n.nx()*side,n.y()+y,n.z()+n.nz()*side);}
    private static void strip(List<Face> faces,SmallWorldPath.Node a,SmallWorldPath.Node b,double left,double right,double height,Mat mat,int color){
        faces.add(new Face(at(a,left,height),at(b,left,height),at(b,right,height),at(a,right,height),mat,color));
    }
    private static void wall(List<Face> faces,SmallWorldPath.Node a,SmallWorldPath.Node b,double side,double low,double high,Mat mat,int color){
        Face f=new Face(at(a,side,low),at(b,side,low),at(b,side,high),at(a,side,high),mat,color);
        faces.add(f);faces.add(new Face(f.d,f.c,f.b,f.a,mat,color)); // visible from the cabin side at every bend
    }
    private static boolean near(SmallWorldPath.Node n,double x,double y,double z,double r){double dx=n.x()-x,dy=n.y()-y,dz=n.z()-z;return dx*dx+dy*dy+dz*dz<=r*r;}
    private static boolean tunnel(SmallWorldPath.Theme t){return t==SmallWorldPath.Theme.DROP||t==SmallWorldPath.Theme.LIFT;}
    private static double sq(double x){return x*x;}
    private static boolean stationTheme(SmallWorldPath.Theme t){return t==SmallWorldPath.Theme.LOAD||t==SmallWorldPath.Theme.DISPATCH||t==SmallWorldPath.Theme.EXIT;}
    private static boolean flowersTheme(SmallWorldPath.Theme t){return t==SmallWorldPath.Theme.GREETING||t==SmallWorldPath.Theme.RETURN;}
    private static boolean gallery(SmallWorldPath.Theme t){return !stationTheme(t)&&!flowersTheme(t)&&!tunnel(t);}
    private static int floorColor(SmallWorldPath.Theme t){return stationTheme(t)?0xffdab58b:flowersTheme(t)?0xff467b53:0xff27304b;}
    private static List<Face> shellSegment(SmallWorldPath.Node a,SmallWorldPath.Node b){
        List<Face> faces=new ArrayList<>();
            var th=a.theme();boolean enclosed=tunnel(th),stationTheme=stationTheme(th);
            double edge=SmallWorldPath.HALF_WIDTH;
            strip(faces,a,b,-edge,-1.75,-.50,stationTheme?Mat.SAND:Mat.PAINT,floorColor(th));strip(faces,a,b,1.75,edge,-.50,stationTheme?Mat.SAND:Mat.PAINT,floorColor(th));
            // A real boat entity remains visible; this is only a blue textured channel below it.
            strip(faces,a,b,-1.75,1.75,-.86,Mat.CYAN,stationTheme?0xff81e5e7:0xff24497f);
            for(int side:new int[]{-1,1}){
                wall(faces,a,b,side*edge,-.55,5.15,stationTheme?Mat.PEACH:Mat.PAINT,stationTheme?0xfff4d8af:enclosed?0xff25283d:th.back);
                if(gallery(th)){wall(faces,a,b,side*(edge-.07),-.45,.27,Mat.DARK,0xff2f3553);wall(faces,a,b,side*(edge-.09),.27,.43,Mat.PAINT,th.accent);}
                if(stationTheme){wall(faces,a,b,side*(edge-.08),.5,2.7,Mat.PAINT,0xffb8dcb4);}
                wall(faces,a,b,side*(edge-.035),-.45,.22,stationTheme?Mat.SAND:Mat.DARK,stationTheme?0xffe1ba89:th.trim);
                if(!gallery(th))wall(faces,a,b,side*(edge-.045),4.65,4.95,stationTheme?Mat.BLACK_IRON:Mat.DARK,th.trim);
                wall(faces,a,b,side*1.78,-.90,-.45,Mat.AQUA,stationTheme?0xff62b8c4:0xff326586);
            }
            // Sealed roof follows the recorded slope; use reverse winding for the view below.
            if(stationTheme){
                for(int j=0;j<8;j++){double u=-edge+j*edge/4,v=u+edge/4;
                    double uy=4.55+.87*(1-sq(u/edge)),vy=4.55+.87*(1-sq(v/edge));
                    faces.add(new Face(at(a,u,uy),at(a,v,vy),at(b,v,vy),at(b,u,uy),Mat.PAINT,0xffe7e6cc));}
            }else faces.add(new Face(at(a,-edge,5.15),at(a,edge,5.15),at(b,edge,5.15),at(b,-edge,5.15),Mat.DARK,enclosed?0xff343c67:0xff23203a));
        return List.copyOf(faces);
    }
    /** Construct the fixed scene layout in background along with the path mask,
     * before the player boards. Rendering never creates missing station scenery. */
    private static Prepared prepare(SmallWorldPath path){
        List<SmallWorldPath.Node> nodes=path.nodes();Map<Integer,SceneSlot> slots=stationSlots(nodes);
        List<List<Face>> shell=new ArrayList<>(nodes.size()-1);Map<Integer,List<Box>> props=new HashMap<>(),poses=new HashMap<>();
        for(int i=0;i<nodes.size()-1;i++){
            var n=nodes.get(i);shell.add(shellSegment(n,nodes.get(i+1)));SceneSlot slot=slots.get(i);if(slot==null)continue;
            props.put(i,List.copyOf(station(n.theme(),i,slot)));
            if(gallery(n.theme())){List<Box> dolls=new ArrayList<>();for(int side:new int[]{-1,1})perform(dolls,n.theme(),vignette(n.theme(),slot,side),side,i,0);poses.put(i,List.copyOf(dolls));}
        }
        return new Prepared(path,slots,List.copyOf(shell),Map.copyOf(props),Map.copyOf(poses));
    }
    /** Extract nearby native costumes first, then use the same immutable poses in scenic rendering. */
    static void extract(LevelRenderState state){
        Session s=session;if(s==null||!visible()||mc().level!=s.world)return;
        s.frameDolls.clear();s.nativeDolls.clear();
        var camera=state.cameraRenderState;if(camera==null||camera.pos==null){SmallWorldDolls.clear();return;}Vec3 cam=camera.pos;
        var nodes=s.path.nodes();List<Integer> stations=new ArrayList<>();
        int lo=Math.max(0,s.cursor-(int)Math.ceil(BEHIND_BLOCKS/SmallWorldPath.STEP)-2),hi=Math.min(nodes.size()-1,s.cursor+(int)Math.ceil(AHEAD_BLOCKS/SmallWorldPath.STEP)+3);
        for(int index=lo;index<hi;index++){if(!s.slots.containsKey(index))continue;var n=nodes.get(index);if(gallery(n.theme())&&n.distance()>=s.distance-BEHIND_BLOCKS&&n.distance()<=s.distance+AHEAD_BLOCKS&&near(n,cam.x,cam.y,cam.z,STATIC_LOOKAHEAD))stations.add(index);}
        stations.sort(Comparator.comparingDouble(i->{var n=nodes.get(i);return sq(n.x()-cam.x)+sq(n.y()-cam.y)+sq(n.z()-cam.z);}));
        long animation=System.nanoTime()/1_000_000;boolean animate=SmallWorldPath.theme(s.ms,s.path.duration())!=SmallWorldPath.Theme.DROP;
        SmallWorldDolls.begin(s.world);
        try{
            for(int index:stations){
                var n=nodes.get(index);List<Box> dolls=s.posedDolls.getOrDefault(index,List.of());
                if(animate&&near(n,cam.x,cam.y,cam.z,ANIMATED_RANGE)){List<Box> animated=new ArrayList<>();var slot=s.slots.get(index);for(int side:new int[]{-1,1})perform(animated,n.theme(),vignette(n.theme(),slot,side),side,index,animation);dolls=animated;}
                s.frameDolls.put(index,dolls);
                if(!near(n,cam.x,cam.y,cam.z,28))continue;
                Set<SmallWorldDolls.Pose> seen=Collections.newSetFromMap(new IdentityHashMap<>());int number=0;
                for(Box b:dolls)if(b.doll!=null&&seen.add(b.doll)){
                    Boolean head=SmallWorldDolls.extract(state,index+":"+(number++),n,b.doll);if(head!=null)s.nativeDolls.put(b.doll,head);
                }
            }
        }finally{SmallWorldDolls.end();}
    }
    static void render(LevelRenderContext ctx,PoseStack stack){
        if(PartySmallWorldClassic.visible()){PartySmallWorldClassic.render(ctx,stack);return;}
        Session s=session;if(s==null||!visible())return;var player=mc().player;if(player==null)return;
        var camera=ctx.levelState().cameraRenderState;if(camera==null||camera.pos==null)return;Vec3 cam=camera.pos;
        List<SmallWorldPath.Node> nodes=s.path.nodes();List<Face> faces=new ArrayList<>();List<Integer> stations=new ArrayList<>();
        int lo=Math.max(0,s.cursor-(int)Math.ceil(BEHIND_BLOCKS/SmallWorldPath.STEP)-2),hi=Math.min(nodes.size()-1,s.cursor+(int)Math.ceil(AHEAD_BLOCKS/SmallWorldPath.STEP)+3);
        for(int i=lo;i<hi;i++){
            var a=nodes.get(i);var b=nodes.get(i+1);
            if(b.distance()<s.distance-BEHIND_BLOCKS||a.distance()>s.distance+AHEAD_BLOCKS||!near(a,cam.x,cam.y,cam.z,72)&&!near(b,cam.x,cam.y,cam.z,72))continue;
            faces.addAll(s.shell.get(i));
            if(i%3==0||i==0||a.theme()!=nodes.get(Math.max(0,i-1)).theme())stations.add(i);
        }
        // Convert to camera-local geometry to preserve precision at distant world coordinates.
        stack.pushPose();stack.translate(cam.x,cam.y,cam.z);
        EnumMap<Mat,List<Face>> material=new EnumMap<>(Mat.class);for(Face f:faces)material.computeIfAbsent(f.mat,m->new ArrayList<>()).add(f);
        material.forEach((m,group)->ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entitySolid(m.texture),(pose,out)->{for(Face f:group)surface(out,pose,f.a,f.b,f.c,f.d,f.color,true,cam.x,cam.y,cam.z);}));
        stack.popPose();
        long animation=System.nanoTime()/1_000_000;
        var currentTheme=SmallWorldPath.theme(s.ms,s.path.duration());
        for(int index:stations){var n=nodes.get(index);if(!near(n,cam.x,cam.y,cam.z,STATIC_LOOKAHEAD))continue;
            stack.pushPose();stack.translate(n.x(),n.y(),n.z());stack.mulPose(Axis.YP.rotationDegrees((float)-Math.toDegrees(Math.atan2(n.nz(),n.nx()))));
            List<Box> staticProp=s.props.getOrDefault(index,List.of());SceneSlot slot=s.slots.getOrDefault(index,new SceneSlot(0,1));
            submit(ctx,stack,staticProp);
            if(gallery(n.theme())){
                // During descents or at long range the following gallery's models
                // remain visible in their static pose; only nearby scenic animations pause.
                List<Box> frame=s.frameDolls.get(index);
                if(frame!=null)submit(ctx,stack,frame);
                else if(currentTheme!=SmallWorldPath.Theme.DROP&&near(n,cam.x,cam.y,cam.z,ANIMATED_RANGE)){
                    List<Box> dolls=new ArrayList<>();for(int side:new int[]{-1,1})perform(dolls,n.theme(),vignette(n.theme(),slot,side),side,index,animation);submit(ctx,stack,dolls);
                }else submit(ctx,stack,s.posedDolls.getOrDefault(index,List.of()));
            }else if(tunnel(n.theme())){List<Box> stars=new ArrayList<>();for(int side:new int[]{-1,1})for(int j=0;j<3;j++){double glow=.08+(.04*Math.sin(animation*.004+index+j));center(stars,Mat.PAINT,side*4.98,1.1+j*1.18,-2+j*.8,glow,glow,.09,0xfffff1a6);}submit(ctx,stack,stars);}
            stack.popPose();
        }
    }
    private static final Map<Character,String> FONT=Map.ofEntries(
        Map.entry('A',"0E11111F111111"),Map.entry('B',"1E11111E11111E"),Map.entry('C',"0E11101010110E"),
        Map.entry('D',"1E11111111111E"),Map.entry('E',"1F10101E10101F"),Map.entry('F',"1F10101E101010"),
        Map.entry('G',"0E11101711110F"),Map.entry('H',"1111111F111111"),Map.entry('I',"0E04040404040E"),
        Map.entry('J',"0702020212120C"),Map.entry('K',"11121418141211"),Map.entry('L',"1010101010101F"),
        Map.entry('M',"111B1515111111"),Map.entry('N',"11191915131311"),Map.entry('O',"0E11111111110E"),
        Map.entry('P',"1E11111E101010"),Map.entry('Q',"0E11111115120D"),Map.entry('R',"1E11111E141211"),
        Map.entry('S',"0F10100E01011E"),Map.entry('T',"1F040404040404"),Map.entry('U',"1111111111110E"),
        Map.entry('V',"11111111110A04"),Map.entry('W',"11111115151B11"),Map.entry('X',"11110A040A1111"),
        Map.entry('Y',"11110A04040404"),Map.entry('Z',"1F01020408101F"),Map.entry('&',"0C12140C15120D"),Map.entry('\'',"04040800000000"),Map.entry(' ',"00000000000000"),
        Map.entry('0',"0E11131519110E"),Map.entry('1',"040C040404040E"),Map.entry('2',"0E11010204081F"),Map.entry('3',"1E01010601011E"),Map.entry('4',"02060A121F0202"),
        Map.entry('5',"1F10101E01011E"),Map.entry('6',"0E10101E11110E"),Map.entry('7',"1F010204080808"),Map.entry('8',"0E11110E11110E"),Map.entry('9',"0E11110F01010E"),Map.entry('-',"0000001F000000"),Map.entry('_',"0000000000001F"));
    private static void sign(List<Box> b,String text,double x,double y,double z,double px,int c){
        String word=text.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9 &_-]"," ");
        // Boat approaches along local +Z: screen-right is local -X. Mirror each
        // glyph stroke about the plaque center so its front (-Z) reads normally.
        // The canal-side mapping below also inherits the correct handedness.
        double start=x-(word.length()*6-1)*px/2;
        for(int i=0;i<word.length();i++){String glyph=FONT.getOrDefault(word.charAt(i),FONT.get(' '));for(int row=0;row<7;row++){int bits=Integer.parseInt(glyph.substring(row*2,row*2+2),16);int col=0;while(col<5){if((bits&(1<<(4-col)))==0){col++;continue;}int first=col;while(col<5&&(bits&(1<<(4-col)))!=0)col++;double w=(col-first)*px*.97, left=start+(i*6+first)*px;box(b,Mat.PAINT,2*x-left-w,y+(6-row)*px,z,w,px*.91,.025,c);}}}
    }
    private static void panel(List<Box> b,double x,double z,SmallWorldPath.Theme t){
        double low=-.48;center(b,Mat.QUARTZ,x,low+.11,z,1.56,.22,2.50,0xffffffff);
        center(b,Mat.BIRCH,x,low+.27,z,1.46,.10,2.40,0xffffffff);
        center(b,Mat.PAINT,x,low+.38,z,1.48,.12,2.42,t.trim);
    }
    private static void house(List<Box> b,double x,double z,double h,Mat wall,Mat roof,int color){
        center(b,wall,x,.16+h*.5,z,.94,h,.90,0xffffffff);
        for(int i=0;i<5;i++)center(b,roof,x,.17+h+i*.11,z,1.13-i*.18,.15,1.11-i*.15,0xffffffff);
        center(b,Mat.PAINT,x,.14+h*.55,z-.462,.31,.40,.035,color);
        center(b,Mat.GOLD,x,.08+h*.25,z-.47,.17,.25,.035,0xffffffff);
    }
    private static void fir(List<Box> b,double x,double z,double h,int tint){
        center(b,Mat.SPRUCE,x,h*.36,z,.23,h*.72,.22,0xffffffff);
        for(int i=0;i<4;i++){double w=(4-i)*.20;center(b,Mat.GREEN,x,.16+h*.30+i*h*.18,z,w,.26,w,tint);}
    }
    private static void palm(List<Box> b,double x,double z,double h){
        center(b,Mat.SPRUCE,x,h*.5,z,.21,h,.21,0xffffffff);
        for(int j=0;j<4;j++){double a=j*Math.PI/2;center(b,Mat.GREEN,x+Math.cos(a)*.48,h,z+Math.sin(a)*.48,j%2==0?.92:.23,.14,j%2==0?.23:.92,0xffffffff);}
        center(b,Mat.BROWN,x,h-.15,z,.33,.15,.33,0xffffffff);
    }
    private static void flower(List<Box> b,double x,double y,double z,int c){
        center(b,Mat.GREEN,x,y+.18,z,.065,.36,.07,0xffffffff);
        for(int j=0;j<5;j++){double a=j*Math.PI*2/5;center(b,Mat.PAINT,x+Math.cos(a)*.13,y+.39,z+Math.sin(a)*.13,.15,.10,.15,c);}
        center(b,Mat.GOLD,x,y+.43,z,.16,.10,.16,0xffffffff);
    }
    private static void pagoda(List<Box> b,double x,double z,int color){
        for(int k=0;k<3;k++){double y=.20+k*.70,w=1.36-k*.28;center(b,Mat.RED,x,y+.29,z,w,.58,w,0xffffffff);
            for(int r=0;r<3;r++)center(b,Mat.BROWN,x,y+.53+r*.075,z,w+.34-r*.20,.12,w+.34-r*.20,0xffffffff);
            center(b,Mat.PAINT,x,y+.27,z-.5*w-.018,.38,.33,.035,color);
            for(int s:new int[]{-1,1})center(b,Mat.GOLD,x+s*w*.44,y+.57,z,.10,.17,.10,0xffffffff);
        }
        center(b,Mat.GOLD,x,2.38,z,.19,.30,.19,0xffffffff);
    }
    private static void castle(List<Box> b,double x,double z,SmallWorldPath.Theme t,int index){
        center(b,Mat.QUARTZ,x,.68,z,1.15,1.19,1.37,0xffffffff);
        for(double dz:new double[]{-.54,.54}){
            center(b,Mat.PAINT,x,1.02,z+dz,.47,1.88,.47,t.accent);
            for(int n=0;n<4;n++)center(b,Mat.PAINT,x,1.94+n*.11,z+dz,.62-n*.12,.15,.62-n*.12,t.trim);
            center(b,Mat.GOLD,x,2.45,z+dz,.10,.30,.10,0xffffffff);
        }
        center(b,Mat.PAINT,x,.43,z-.70,.52,.81,.035,0xff7f84b6);
    }
    private static void animal(List<Box> b,double x,double z,int index){
        boolean giraffe=(index&1)==0;int base=giraffe?0xffeabb65:0xffbac4c2;
        center(b,Mat.PAINT,x,.65,z,.47,.46,.79,base);
        for(int side:new int[]{-1,1})for(int end:new int[]{-1,1})center(b,Mat.PAINT,x+side*.14,.25,z+end*.26,.14,.42,.14,base);
        if(giraffe){center(b,Mat.PAINT,x,1.19,z-.25,.24,.88,.24,base);center(b,Mat.PAINT,x,1.66,z-.31,.30,.27,.39,base);
            for(int i=0;i<3;i++)center(b,Mat.PAINT,x+.13,.82+i*.22,z-.25,.028,.10,.12,0xff985944);
            for(int side:new int[]{-1,1})center(b,Mat.PAINT,x+side*.12,1.83,z-.25,.075,.18,.08,0xffb77945);
        }else{center(b,Mat.PAINT,x,.70,z-.43,.53,.48,.38,base);for(int side:new int[]{-1,1})center(b,Mat.PAINT,x+side*.28,.75,z-.39,.17,.36,.27,0xff9ca9a7);center(b,Mat.PAINT,x,.38,z-.63,.18,.53,.18,base);}
    }
    /** Each slot follows the user's narrated visual order; 2 slots per station,
     * left first then right, along the actual route tangent. Repeated motifs fill
     * long segments without shuffling the original sequence. */
    private enum V {
        PLANTS,SNOW_HILLS,ICE_SKATE,DEER_MOUNTAIN,WINTER_DANCERS,SWINGS,RAINBOW,
        ELEPHANT_GIRAFFES,DRUM_GUARDS,BIG_BEN,LONDON_BUS,PUPPET_GUARDS,EIFFEL,WINDMILL,FLOWER_SEATS,DUCK_FAMILY,DANCE,SLINKY_TRAIN,BELLS,GOAT_HILLS,BRIDGE_THREE,BLUE_CIRCLE,PEGASUS,SHEEP_MUSIC,TARTAN_ARCH,
        RIBBON_DANCE,KITE,PANDA,CLOUD_TREES,JAPAN_BRIDGE,POLAR_BEARS,CATS,
        INDIA_ELEPHANT,FAN_DANCERS,YAK_TIGER,INDIA_DANCERS,MOSQUE_WATER,
        CAMEL_GENIE,EGYPT_DANCERS,PLATE_DANCE,PYRAMIDS,CARVED_SAND,
        HYENA,HIPPO,ZEBRA_DRUM,MONKEY_DRUM,GIRAFFES,LION,FROGS,CANOPY_DANCE,MONKEYS,MASK_DRUM,
        KANGAROO,CLIMB_BEARS,FISH_MERMAID,CROCODILE,FLYING_FISH,TIGER_UMBRELLA,DUCK_SPIN,BIRDS,ISLAND_CANOPY,ISLAND_MUSIC,YELLOW_BIRD,HIGH_CANOE,
        CACTUS_GUITAR,DONKEY_GUITAR,HILLSIDE,LATIN_CACTI,DONKEY_FIRE,
        HOCKEY,MOOSE,WHITE_HOUSE,WESTERN_CARTS,TWO_BOAT,LIBERTY,NYC_BRIDGE,TAXI,HOLLYWOOD,SPOTLIGHT_DANCE,
        BALLOONS,FINALE_DRUM,CAROUSEL,SKIRT_DANCE,SPIN_DISPLAY,FINALE_SWINGS,FERRIS,FINALE_WINDMILL,ROCKING_BOAT,FINALE_CASTLE,
        WELCOME,FAREWELL,GLACIER,ONION_PALACE,TORII,SPHINX,TROPICAL_TREE,FLAMINGO_MOUNTAIN,SAILBOAT,WHITE_STEAMER,RAINBOW_ARCH
    }
    private static V vignette(SmallWorldPath.Theme theme,SceneSlot slot,int side){
        // Positive normal is boat LEFT. Explicit reference-facing left/right pairs.
        V[] pair=switch(theme){
            case LOAD,DISPATCH,GREETING,RETURN,EXIT->new V[]{V.WELCOME,V.PLANTS};
            case NORTH->new V[]{V.PLANTS,V.GLACIER,V.SNOW_HILLS,V.ICE_SKATE,V.DEER_MOUNTAIN,V.WINTER_DANCERS,V.SWINGS,V.WINTER_DANCERS,V.RAINBOW,V.SNOW_HILLS};
            case EUROPE,MED->new V[]{V.RAINBOW,V.ELEPHANT_GIRAFFES,V.BIG_BEN,V.DRUM_GUARDS,V.PUPPET_GUARDS,V.LONDON_BUS,V.EIFFEL,V.WINDMILL,V.DUCK_FAMILY,V.FLOWER_SEATS,V.DANCE,V.SLINKY_TRAIN,V.GOAT_HILLS,V.BELLS,V.BRIDGE_THREE,V.BLUE_CIRCLE,V.PEGASUS,V.SHEEP_MUSIC,V.TARTAN_ARCH,V.BRIDGE_THREE};
            case PALACE->new V[]{V.ONION_PALACE,V.ONION_PALACE,V.PEGASUS,V.DANCE,V.PUPPET_GUARDS,V.BLUE_CIRCLE};
            case ASIA->new V[]{V.TORII,V.CLOUD_TREES,V.RIBBON_DANCE,V.KITE,V.JAPAN_BRIDGE,V.PANDA,V.POLAR_BEARS,V.CATS};
            case INDIA->new V[]{V.INDIA_ELEPHANT,V.FAN_DANCERS,V.YAK_TIGER,V.INDIA_DANCERS,V.MOSQUE_WATER,V.FAN_DANCERS};
            case EGYPT->new V[]{V.CAMEL_GENIE,V.EGYPT_DANCERS,V.PLATE_DANCE,V.PYRAMIDS,V.CARVED_SAND,V.SPHINX};
            case AFRICA->new V[]{V.GIRAFFES,V.HIPPO,V.LION,V.HYENA,V.ZEBRA_DRUM,V.MONKEY_DRUM,V.GIRAFFES,V.CANOPY_DANCE,V.FROGS,V.MONKEYS,V.MASK_DRUM,V.CANOPY_DANCE};
            case OCEANIA,PACIFIC->new V[]{V.FISH_MERMAID,V.KANGAROO,V.CLIMB_BEARS,V.CROCODILE,V.FLYING_FISH,V.TIGER_UMBRELLA,V.DUCK_SPIN,V.BIRDS,V.ISLAND_CANOPY,V.ISLAND_MUSIC,V.YELLOW_BIRD,V.HIGH_CANOE};
            case TROPICAL->new V[]{V.TROPICAL_TREE,V.FISH_MERMAID,V.ISLAND_CANOPY,V.FLYING_FISH,V.YELLOW_BIRD,V.HIGH_CANOE};
            case LATIN->new V[]{V.FLAMINGO_MOUNTAIN,V.HILLSIDE,V.CACTUS_GUITAR,V.DONKEY_GUITAR,V.LATIN_CACTI,V.PYRAMIDS,V.DONKEY_FIRE,V.BRIDGE_THREE};
            case NORTH_AM,AMERICAS->new V[]{V.WESTERN_CARTS,V.HILLSIDE,V.HOCKEY,V.MOOSE,V.WHITE_HOUSE,V.TWO_BOAT,V.SAILBOAT,V.LIBERTY,V.NYC_BRIDGE,V.TAXI,V.HOLLYWOOD,V.SPOTLIGHT_DANCE};
            case FINALE,FAIR->new V[]{V.CAROUSEL,V.BALLOONS,V.FINALE_SWINGS,V.SKIRT_DANCE,V.FINALE_DRUM,V.SPIN_DISPLAY,V.WHITE_STEAMER,V.ROCKING_BOAT,V.FINALE_WINDMILL,V.FERRIS,V.FINALE_CASTLE,V.FINALE_CASTLE};
            default->new V[]{V.WELCOME,V.WELCOME};
        };
        int pairCount=pair.length/2;
        int i=slot.count()==1?0:Math.min(pairCount-1,slot.ordinal()*(pairCount-1)/Math.max(1,slot.count()-1));
        return pair[2*i+(side>0?0:1)];
    }
    private enum Creature{ELEPHANT,GIRAFFE,DEER,GOAT,SHEEP,DUCK,PANDA,BEAR,POLAR_BEAR,CAT,YAK,TIGER,CAMEL,HYENA,HIPPO,ZEBRA,MONKEY,LION,FROG,KANGAROO,FISH,CROC,BIRD,DONKEY,MOOSE,HORSE,DOG}
    private static void part(List<Box> b,double x,double y,double z,double scale,double px,double py,double pz,double w,double h,double d,int color){
        center(b,Mat.PAINT,x+px*scale,y+py*scale,z+pz*scale,w*scale,h*scale,d*scale,color);
    }
    private static void creature(List<Box> b,Creature animal,int side,double x,double y,double z,double scale){
        // Sculptural Minecraft-style 3D animals, with distinct silhouettes:
        // eyes/muzzles face the boat rather than the player's changing camera.
        int color=switch(animal){
            case ELEPHANT,HIPPO,BEAR->0xffaebac7;case PANDA,ZEBRA,POLAR_BEAR->0xffece8dc;
            case GIRAFFE,CAMEL,DEER,GOAT,DONKEY,YAK,HYENA,MOOSE,HORSE,DOG->0xffc89a69;
            case SHEEP->0xfffaf1d8;case DUCK,BIRD->0xffffd759;case TIGER,LION,KANGAROO->0xffe2a45d;
            case MONKEY->0xff946046;case CAT->0xffe6c6a3;case FROG,CROC->0xff7ebc65;case FISH->0xff6ccad8;
        };
        int dark=0xff473c43;boolean small=animal==Creature.DUCK||animal==Creature.FROG||animal==Creature.FISH||animal==Creature.BIRD;
        double h=small?.29:.46;
        if(animal==Creature.FISH){part(b,x,y,z,scale,0,.48,0,.56,.36,.36,color);part(b,x,y,z,scale,side*.38,.48,0,.16,.39,.36,0xffe5a96a);part(b,x,y,z,scale,-side*.286,.55,.085,.035,.08,.08,dark);creatureTrim(b,animal,side,x,y,z,scale,-side*.29,.48,color);return;}
        if(animal==Creature.CROC){part(b,x,y,z,scale,0,.18,0,1.15,.27,.39,color);part(b,x,y,z,scale,-side*.61,.21,0,.55,.19,.30,color);part(b,x,y,z,scale,-side*.61,.12,0,.53,.065,.28,0xffebefd6);for(int j=0;j<4;j++)part(b,x,y,z,scale,.20*j-.28,.37,0,.10,.13,.18,0xff4b9559);creatureTrim(b,animal,side,x,y,z,scale,-side*.61,.21,color);return;}
        part(b,x,y,z,scale,0,.37+h*.28,0,.64,h,.46,color);
        if(!small)for(int sign:new int[]{-1,1})for(int dz:new int[]{-1,1})part(b,x,y,z,scale,sign*.22,.17,dz*.15,.14,.31,.14,color);
        else for(int dz:new int[]{-1,1})part(b,x,y,z,scale,-side*.08,.09,dz*.11,.20,.14,.15,animal==Creature.DUCK?0xffdd9142:color);
        double hx=-side*.37,hy=small?.59:.70;
        if(animal==Creature.GIRAFFE){part(b,x,y,z,scale,-side*.25,1.00,0,.20,.87,.22,color);hx=-side*.36;hy=1.46;}
        if(animal==Creature.CAMEL){part(b,x,y,z,scale,.13,.79,0,.38,.31,.43,color);part(b,x,y,z,scale,-side*.28,.91,0,.20,.60,.22,color);hx=-side*.40;hy=1.27;}
        if(animal==Creature.KANGAROO){part(b,x,y,z,scale,0,.73,0,.46,.73,.44,color);hx=-side*.17;hy=1.18;part(b,x,y,z,scale,side*.51,.38,0,.69,.16,.20,color);part(b,x,y,z,scale,-side*.31,.65,0,.28,.36,.25,0xfff0c899);part(b,x,y,z,scale,-side*.41,.91,0,.20,.22,.21,0xffe4ad7d);}
        part(b,x,y,z,scale,hx,hy,0,animal==Creature.HIPPO?.65:.38,animal==Creature.ELEPHANT?.51:.37,.40,color);
        part(b,x,y,z,scale,hx-side*.17,hy-.08,0,.24,.19,.30,0xffe5c7a3);
        for(int j:new int[]{-1,1})part(b,x,y,z,scale,hx-side*.13,hy+.06,j*.14,.06,.085,.075,dark);
        if(animal==Creature.ELEPHANT){
            for(int j:new int[]{-1,1})part(b,x,y,z,scale,hx+side*.06,hy,j*.34,.17,.42,.32,0xffc4ccdf);
            for(int i=0;i<3;i++)part(b,x,y,z,scale,hx-side*(.22+i*.09),hy-.13-i*.15,0,.19,.23,.18,color);
        }else if(animal==Creature.DUCK||animal==Creature.BIRD){part(b,x,y,z,scale,hx-side*.27,hy-.02,0,.22,.11,.23,0xffffa33b);if(animal==Creature.BIRD)part(b,x,y,z,scale,0,.45,0,.50,.18,.76,color);}
        else if(animal==Creature.DEER||animal==Creature.MOOSE||animal==Creature.GOAT||animal==Creature.YAK||animal==Creature.GIRAFFE){
            for(int i:new int[]{-1,1}){part(b,x,y,z,scale,hx,hy+.33,i*.15,.09,.38,.09,0xff987961);if(animal==Creature.DEER||animal==Creature.MOOSE){part(b,x,y,z,scale,hx,hy+.44,i*.29,.09,.10,.28,0xff987961);part(b,x,y,z,scale,hx+side*.08,hy+.54,i*.30,.09,.20,.09,0xff987961);}}
        }else if(animal==Creature.PANDA||animal==Creature.BEAR||animal==Creature.POLAR_BEAR||animal==Creature.MONKEY||animal==Creature.HYENA){
            for(int j:new int[]{-1,1})part(b,x,y,z,scale,hx,hy+.22,j*.19,.17,.17,.17,animal==Creature.PANDA?dark:color);
            if(animal==Creature.PANDA){for(int j:new int[]{-1,1})part(b,x,y,z,scale,hx-side*.174,hy+.05,j*.13,.07,.16,.15,dark);}
            if(animal==Creature.MONKEY)part(b,x,y,z,scale,side*.41,.48,0,.42,.10,.10,0xff76503b);
        }else if(animal==Creature.LION){part(b,x,y,z,scale,hx+side*.07,hy,0,.19,.51,.57,0xffa96836);}
        else if(animal==Creature.CAT||animal==Creature.TIGER||animal==Creature.HORSE||animal==Creature.DONKEY||animal==Creature.KANGAROO){
            for(int j:new int[]{-1,1})part(b,x,y,z,scale,hx,hy+.25,j*.14,.13,animal==Creature.KANGAROO?.37:.20,.13,animal==Creature.CAT?0xff936c59:color);
        }
        if(animal==Creature.TIGER||animal==Creature.ZEBRA)for(int j=0;j<3;j++){part(b,x,y,z,scale,-.22+j*.22,.63,0,.08,.06,.47,dark);part(b,x,y,z,scale,-.22+j*.22,.46,.235,.08,.28,.06,dark);}
        if(animal==Creature.GIRAFFE)for(int j=0;j<3;j++)part(b,x,y,z,scale,-.21+j*.21,.57,.236,.14,.12,.035,0xffae7146);
        if(animal==Creature.SHEEP)for(int j=0;j<3;j++)part(b,x,y,z,scale,-.20+j*.20,.58,0,.25,.22,.54,0xfffaf3e3);
        if(animal==Creature.DOG){for(int j=0;j<5;j++)part(b,x,y,z,scale,side*(.16+j*.14),.40,0,.10,.34,.34,0xffa8aba3);part(b,x,y,z,scale,side*.90,.48,0,.16,.14,.15,0xffab6b44);}
        creatureTrim(b,animal,side,x,y,z,scale,hx,hy,color);
    }
    private static void creatureTrim(List<Box> b,Creature animal,int side,double x,double y,double z,double scale,double hx,double hy,int color){
        int dark=0xff453444,cream=0xfff3e5cf,shadow=shade(color,.75),light=0xffead9bd;
        if(animal==Creature.FISH){
            for(int k=0;k<3;k++)for(int j:new int[]{-1,1})part(b,x,y,z,scale,-.12+k*.125,.48+(k%2)*.075,j*.192,.085,.09,.025,light);
            part(b,x,y,z,scale,.09,.74,0,.34,.15,.095,0xffffd086);part(b,x,y,z,scale,0,.25,0,.21,.12,.095,0xffffd086);
            for(int j:new int[]{-1,1}){part(b,x,y,z,scale,hx-side*.055,hy+.085,j*.12,.045,.085,.065,cream);part(b,x,y,z,scale,hx-side*.081,hy+.082,j*.12,.018,.05,.04,dark);}
            return;
        }
        if(animal==Creature.CROC){
            for(int j:new int[]{-1,1}){part(b,x,y,z,scale,hx+side*.13,hy+.17,j*.112,.15,.12,.12,color);part(b,x,y,z,scale,hx+side*.055,hy+.19,j*.112,.04,.06,.085,cream);part(b,x,y,z,scale,hx+side*.031,hy+.19,j*.112,.025,.055,.048,dark);
                for(int k=0;k<4;k++)part(b,x,y,z,scale,hx-side*(.19-k*.11),.10,j*.145,.055,.07,.045,cream);
                for(int k=0;k<2;k++)part(b,x,y,z,scale,-.24+k*.48,.09,j*.30,.26,.11,.28,shadow);}
            for(int k=0;k<3;k++)part(b,x,y,z,scale,side*(.55+k*.19),.18+k*.03,0,.26,.20-k*.03,.26-k*.06,color);
            return;
        }
        for(int j:new int[]{-1,1}){
            double eyeX=hx-side*.161,eyeZ=j*.14;
            part(b,x,y,z,scale,eyeX,hy+.065,eyeZ,.042,.10,.09,cream);
            part(b,x,y,z,scale,eyeX-side*.022,hy+.061,eyeZ,.024,.063,.058,dark);
            part(b,x,y,z,scale,eyeX-side*.038,hy+.083,eyeZ-.015,.013,.023,.025,0xffffffff);
            if(animal!=Creature.DUCK&&animal!=Creature.BIRD){part(b,x,y,z,scale,hx-side*.31,hy-.05,j*.065,.037,.034,.038,dark);}
            if(animal==Creature.DUCK||animal==Creature.BIRD){for(int k=0;k<3;k++)part(b,x,y,z,scale,side*(.05+k*.095),.405+k*.027,j*(.22+k*.032),.145,.11,.095,k%2==0?light:color);}
            else if(animal!=Creature.FROG&&animal!=Creature.KANGAROO){for(int k:new int[]{-1,1})part(b,x,y,z,scale,k*.22,.055,j*.15,.152,.10,.16,shadow);}
            if(animal==Creature.CAT||animal==Creature.TIGER||animal==Creature.LION){for(int k=0;k<3;k++)part(b,x,y,z,scale,hx-side*.26,hy-.105+k*.046,j*(.19+k*.025),.035,.018,.15,cream);}
            if(animal==Creature.ELEPHANT){part(b,x,y,z,scale,hx+side*.04,hy,j*.46,.12,.28,.10,0xffe5bfc9);part(b,x,y,z,scale,hx-side*.29,hy-.23,j*.18,.24,.075,.07,cream);part(b,x,y,z,scale,hx-side*.40,hy-.18,j*.18,.075,.17,.07,cream);}
        }
        if(animal==Creature.GIRAFFE){for(int k=0;k<4;k++)for(int j:new int[]{-1,1})part(b,x,y,z,scale,-side*.25,.72+k*.17,j*.115,.13,.10,.027,0xffad713f);for(int j:new int[]{-1,1})part(b,x,y,z,scale,hx,hy+.48,j*.15,.12,.10,.12,0xff8c6346);}
        if(animal==Creature.TIGER||animal==Creature.ZEBRA){for(int k=0;k<4;k++)for(int j:new int[]{-1,1})part(b,x,y,z,scale,-.26+k*.16,.43,j*.238,.065,.18+(k%2)*.09,.020,dark);}
        if(animal==Creature.SHEEP){for(int k=0;k<4;k++)for(int j:new int[]{-1,1})part(b,x,y,z,scale,-.22+k*.15,.50+(k%2)*.08,j*.235,.19,.19,.10,cream);}
        if(animal==Creature.PANDA){for(int k:new int[]{-1,1})for(int j:new int[]{-1,1})part(b,x,y,z,scale,k*.22,.24,j*.15,.15,.18,.16,dark);}
        if(animal==Creature.HIPPO){for(int j:new int[]{-1,1})part(b,x,y,z,scale,hx-side*.34,hy-.18,j*.105,.075,.075,.075,cream);}
        if(animal==Creature.LION){for(int k=0;k<8;k++){double a=k*Math.PI/4;part(b,x,y,z,scale,hx+side*.10,hy+Math.sin(a)*.26,Math.cos(a)*.26,.16,.16,.16,k%2==0?0xffb87439:0xffd68d48);}}
        if(animal!=Creature.KANGAROO&&animal!=Creature.DOG&&animal!=Creature.FROG&&animal!=Creature.ELEPHANT){
            for(int k=0;k<3;k++)part(b,x,y,z,scale,side*(.34+k*.10),.46+k*.06,0,.15,.105,.115,k==2?shadow:color);
        }
    }
    private static void bridge(List<Box> b,double x,double z,Mat mat){
        for(int i=0;i<13;i++){
            double p=i/12d,y=.12+Math.sin(p*Math.PI)*.49,zz=z-1.15+i*.1917;
            center(b,mat,x,y,zz,1.21,.16,.20,0xffffffff);
            center(b,Mat.PAINT,x,y+.086,zz,1.03,.022,.16,0xfff3d8ac);
            for(int s:new int[]{-1,1}){
                center(b,Mat.GOLD,x+s*.58,y+.38,zz,.10,.10,.21,0xffffffff);
                center(b,Mat.BROWN,x+s*.53,y+.13,zz,.12,.10,.21,0xffffffff);
                if(i%3==0){center(b,Mat.GOLD,x+s*.54,y+.20,zz,.08,.37,.08,0xffffffff);center(b,Mat.PAINT,x+s*.54,y+.40,zz,.15,.13,.15,0xffffdda5);}
            }
            if(i%4==0)center(b,Mat.OAK,x,y-.18,zz,1.29,.16,.13,0xffffffff);
        }
        for(int s:new int[]{-1,1}){center(b,Mat.QUARTZ,x,.01,z+s*1.22,1.47,.28,.30,0xffffffff);center(b,Mat.BROWN,x,.16,z+s*1.23,1.30,.09,.24,0xffffffff);}
    }
    private static void clockTower(List<Box> b,double x,double z){
        center(b,Mat.SAND,x,1.27,z,.83,2.54,.84,0xffffffff);for(int y=0;y<3;y++)center(b,Mat.BROWN,x,.42+y*.73,z,.96,.14,.96,0xffffffff);
        center(b,Mat.SAND,x,2.56,z,.99,.71,.99,0xffffffff);center(b,Mat.PAINT,x,2.57,z-.504,.66,.66,.04,0xfff8e8cd);center(b,Mat.GOLD,x,2.57,z-.538,.09,.45,.035,0xffffffff);center(b,Mat.GOLD,x+.13,2.57,z-.54,.28,.075,.035,0xffffffff);
        for(int i=0;i<5;i++)center(b,Mat.BROWN,x,2.98+i*.13,z,.96-i*.17,.17,.96-i*.17,0xffffffff);
    }
    private static void eiffel(List<Box> b,double x,double z){
        for(int n=0;n<11;n++){double y=n*.29,w=.97-n*.078;for(int dx:new int[]{-1,1})for(int dz:new int[]{-1,1})center(b,Mat.GOLD,x+dx*w*.45,y+.17,z+dz*w*.43,.16,.34,.16,0xffffffff);if(n%3==0){center(b,Mat.BROWN,x,y+.10,z,w+.22,.14,w+.22,0xffffffff);}}
        center(b,Mat.GOLD,x,3.55,z,.14,.42,.14,0xffffffff);
    }
    private static void windmill(List<Box> b,double x,double z){
        house(b,x,z,1.64,Mat.QUARTZ,Mat.BROWN,0xffd7a57a);center(b,Mat.OAK,x,2.09,z-.52,.25,.25,.24,0xffffffff);
    }
    private static void bus(List<Box> b,double x,double z,boolean taxi){
        Mat m=taxi?Mat.GOLD:Mat.RED;center(b,m,x,.47,z,.84,.64,2.02,0xffffffff);
        center(b,Mat.PAINT,x,.89,z,.75,.31,1.77,0xffb9d8e5);center(b,m,x,1.10,z,.87,.12,1.96,0xffffffff);
        for(double dz:new double[]{-.69,.69})for(double dx:new double[]{-.38,.38})center(b,Mat.DARK,x+dx,.26,z+dz,.18,.34,.37,0xffffffff);
        if(!taxi)center(b,Mat.RED,x,1.36,z,.84,.45,1.92,0xffffffff);
    }
    private static void miniBoat(List<Box> b,double x,double y,double z,double scale,int color){
        center(b,Mat.PAINT,x,y,z,.77*scale,.27*scale,1.66*scale,color);center(b,Mat.OAK,x,y+.17*scale,z,.67*scale,.09*scale,1.46*scale,0xffffffff);
        for(int i:new int[]{-1,1})center(b,Mat.PAINT,x,y+.05*scale,z+i*.89*scale,.49*scale,.21*scale,.28*scale,color);
    }
    private static void canopy(List<Box> b,double x,double z,int color){
        for(int s:new int[]{-1,1})for(int d:new int[]{-1,1})center(b,Mat.GOLD,x+s*.57,1.22,z+d*.79,.11,2.33,.11,0xffffffff);
        for(int i=0;i<6;i++)center(b,Mat.PAINT,x,2.38+i*.05,z-1.02+i*.36,1.36,.13,.37,i%2==0?color:0xfff7e9ca);
    }
    private static void pyramid(List<Box> b,double x,double z,double scale){
        for(int i=0;i<6;i++){double w=(1.48-i*.20)*scale;center(b,Mat.SAND,x,.20+i*.22*scale,z,w,.23*scale,w,0xffffffff);}
    }
    private static void cactus(List<Box> b,double x,double z,double scale){
        center(b,Mat.GREEN,x,.71*scale,z,.23*scale,1.42*scale,.24*scale,0xffffffff);for(double j:new double[]{-1,1}){center(b,Mat.GREEN,x,.77*scale,z+j*.25*scale,.20*scale,.18*scale,.53*scale,0xffffffff);center(b,Mat.GREEN,x,1.01*scale,z+j*.45*scale,.21*scale,.48*scale,.20*scale,0xffffffff);}
    }
    private static void rainbow(List<Box> b,double x,double z,double scale){
        int[] colors={0xfff78a97,0xfff9bc77,0xffecd77c,0xff91cf9e,0xff92c8ef,0xffc0a6e6};
        for(int band=0;band<colors.length;band++)for(int i=0;i<=14;i++){double a=i*Math.PI/14,r=(.53+band*.09)*scale;center(b,Mat.PAINT,x,1.12+Math.sin(a)*r,z+Math.cos(a)*r,.15*scale,.15*scale,.15*scale,colors[band]);}
    }
    private static void balloon(List<Box> b,double x,double y,double z,int color){
        center(b,Mat.PAINT,x,y,z,.64,.70,.64,color);center(b,Mat.PAINT,x,y+.23,z,.48,.24,.48,0xfff6d8bb);
        for(int s:new int[]{-1,1})center(b,Mat.GOLD,x+s*.14,y-.49,z,.035,.41,.035,0xffffffff);
        center(b,Mat.OAK,x,y-.75,z,.40,.25,.42,0xffffffff);
    }
    private static void staticVignette(List<Box> b,SmallWorldPath.Theme t,V v,int side,int index){
        double x=side*4.17,z=0;int color=t.accent;
        switch(v){
            case WELCOME,FAREWELL->{castle(b,x,z,t,index);fir(b,side*4.57,-.89,1.65,0xffc5dec4);for(int j=0;j<4;j++)flower(b,side*3.28,-.09,-1.02+j*.68,color);}
            case PLANTS->{for(int j=0;j<3;j++){fir(b,side*(4.37-j*.14),-.84+j*.79,1.35+j*.25,0xffa0c8a3);prop(b,"oak_leaves",side*4.0,.72+j*.43,-1+j*.79,.68);}for(int j=0;j<4;j++){center(b,Mat.GREEN,side*(4.70-j*.46),3.62+j*.20,0,.68,.42,.68,0xff9ec99a);flower(b,side*3.30,-.10,-.98+j*.68,color);}}
            case SNOW_HILLS,DEER_MOUNTAIN->{for(int j=0;j<5;j++)center(b,Mat.SNOW,x,.36+j*.29,z,1.53-j*.19,.37,2.36-j*.31,0xffffffff);house(b,side*3.83,-.75,.85,Mat.SPRUCE,Mat.SNOW,0xffa6cce8);fir(b,side*4.57,.88,1.59,0xffcde1dc);if(v==V.DEER_MOUNTAIN)creature(b,Creature.DEER,side,side*4.02,1.22,.43,.82);}
            case ICE_SKATE,HOCKEY->{center(b,Mat.PAINT,side*3.86,.00,z,1.59,.14,2.66,0xffc0e8f3);for(int j=0;j<4;j++)center(b,Mat.PAINT,side*4.56,.14,-1.1+j*.70,.07,.28,.49,0xffedfbff);if(v==V.HOCKEY){center(b,Mat.QUARTZ,side*4.50,.35,.92,.15,.59,.68,0xffffffff);center(b,Mat.DARK,side*3.65,.11,-.21,.14,.05,.14,0xffffffff);}}
            case WINTER_DANCERS,DANCE,BLUE_CIRCLE,SKIRT_DANCE,SPIN_DISPLAY->{center(b,Mat.PAINT,side*3.83,.07,z,1.57,.24,2.38,t.trim);if(v==V.BLUE_CIRCLE)house(b,side*4.43,.15,1.60,Mat.BLUE,Mat.QUARTZ,0xffd7edf6);else canopy(b,side*4.27,0,color);}
            case SWINGS,FINALE_SWINGS->{for(int j:new int[]{-1,1})center(b,Mat.GOLD,side*4.35,1.65,j*1.06,.15,3.15,.15,0xffffffff);center(b,Mat.PAINT,side*4.35,3.18,0,.38,.23,2.27,t.trim);}
            case RAINBOW->{rainbow(b,side*4.49,0,1.43);for(int j=0;j<4;j++)flower(b,side*3.35,-.13,-1.0+j*.66,color);}
            case ELEPHANT_GIRAFFES->{creature(b,Creature.ELEPHANT,side,side*4.25,.04,-.55,.88);creature(b,Creature.GIRAFFE,side,side*4.46,.04,.48,.72);creature(b,Creature.GIRAFFE,side,side*3.88,.04,1.0,.59);}
            case DRUM_GUARDS,PUPPET_GUARDS->{house(b,side*4.47,0,1.12,Mat.RED,Mat.QUARTZ,0xffefd6a4);for(int j:new int[]{-1,1})center(b,Mat.GOLD,side*4.26,.25,j*.70,.54,.47,.54,0xffffffff);prop(b,"note_block",side*3.88,.22,.02,.66);}
            case BIG_BEN->clockTower(b,x,z);
            case LONDON_BUS->{bridge(b,x,z,Mat.BIRCH);bus(b,x,z,false);}
            case EIFFEL->eiffel(b,x,z);
            case WINDMILL,FINALE_WINDMILL->windmill(b,x,z);
            case FLOWER_SEATS->{for(int j=0;j<6;j++){double a=j*Math.PI/3;center(b,Mat.PAINT,x+Math.cos(a)*.42,.47,z+Math.sin(a)*.42,.48,.23,.48,color);}center(b,Mat.GOLD,x,.60,z,.64,.22,.64,0xffffffff);center(b,Mat.GREEN,x,.24,z,.13,.48,.13,0xffffffff);}
            case DUCK_FAMILY->{center(b,Mat.CYAN,x,.04,z,1.5,.10,2.55,0xffffffff);}
            case SLINKY_TRAIN->{for(int j=0;j<3;j++){double zz=-.82+j*.77;center(b,Mat.RED,x,.40,zz,.65,.55,.74,0xffffffff);for(double dx:new double[]{-.33,.33})center(b,Mat.DARK,x+dx,.19,zz,.15,.27,.35,0xffffffff);}creature(b,Creature.DOG,side,side*3.95,.67,.66,.79);prop(b,"rail",side*3.69,.08,-.84,.72);}
            case BELLS->{canopy(b,x,z,color);for(int j=0;j<3;j++)prop(b,"bell",side*4.33,2.07,-.66+j*.66,.70);}
            case GOAT_HILLS->{for(int j=0;j<3;j++)center(b,Mat.GREEN,x,.22+j*.28,z,1.35-j*.20,.34,2.53-j*.41,0xffffffff);creature(b,Creature.GOAT,side,side*3.97,.85,.40,.77);}
            case BRIDGE_THREE,JAPAN_BRIDGE->{center(b,Mat.CYAN,x,.01,0,1.46,.12,2.38,0xffffffff);bridge(b,x,z,Mat.BIRCH);}
            case PEGASUS->{creature(b,Creature.HORSE,side,side*3.91,2.50,0,.90);for(int j:new int[]{-1,1})center(b,Mat.WHITE,side*3.91,3.42,j*.46,.59,.16,.87,0xfff8f5da);}
            case SHEEP_MUSIC->{creature(b,Creature.SHEEP,side,side*4.33,.09,-.65,.70);creature(b,Creature.SHEEP,side,side*4.23,.09,.70,.68);prop(b,"note_block",side*3.92,.10,.08,.58);}
            case TARTAN_ARCH->{canopy(b,x,z,0xffb65c68);for(int j=0;j<4;j++)center(b,Mat.PAINT,side*4.35,2.51+j*.11,0,.31,.12,2.03,j%2==0?0xffa93851:0xff355b73);center(b,Mat.QUARTZ,x,2.58,z,1.08,.16,2.20,0xffffffff);}
            case RIBBON_DANCE,KITE,PANDA,CLOUD_TREES->{pagoda(b,side*4.51,.30,t.accent);if(v==V.PANDA)creature(b,Creature.PANDA,side,side*3.95,.05,-.41,.86);if(v==V.CLOUD_TREES)for(int j=0;j<4;j++){center(b,Mat.WHITE,side*4.50,2.78+j*.15,-1.00+j*.67,.50,.21,.58,0xffffffff);flower(b,side*3.29,-.12,-1.04+j*.69,color);}}
            case POLAR_BEARS->{center(b,Mat.SNOW,x,.17,0,1.44,.38,2.50,0xffffffff);creature(b,Creature.POLAR_BEAR,side,x,.27,-.66,.81);creature(b,Creature.POLAR_BEAR,side,side*3.89,.27,.68,.66);}
            case CATS->{house(b,side*4.51,0,.78,Mat.BIRCH,Mat.RED,t.accent);creature(b,Creature.CAT,side,side*3.89,.08,-.65,.71);creature(b,Creature.CAT,side,side*3.90,.08,.65,.74);}
            case INDIA_ELEPHANT->{creature(b,Creature.ELEPHANT,side,x,.10,0,1.13);center(b,Mat.PAINT,x,1.36,0,.65,.10,.52,0xffdb718e);palm(b,side*4.58,-.95,2.34);}
            case FAN_DANCERS,INDIA_DANCERS->{canopy(b,x,0,color);for(int i=0;i<3;i++)flower(b,side*3.18,-.12,-.89+i*.82,color);}
            case YAK_TIGER->{creature(b,Creature.YAK,side,x,.08,-.65,.85);creature(b,Creature.TIGER,side,side*4.0,.08,.63,.78);}
            case MOSQUE_WATER->{center(b,Mat.QUARTZ,x,.92,0,1.20,1.71,1.48,0xffffffff);for(int j=0;j<4;j++)center(b,Mat.GOLD,x,1.79+j*.13,0,1.23-j*.22,.18,1.30-j*.22,0xffffffff);for(int j:new int[]{-1,1})center(b,Mat.QUARTZ,x,1.42,j*.87,.23,2.74,.23,0xffffffff);center(b,Mat.CYAN,side*3.41,.04,z,1.20,.10,2.40,0xffffffff);}
            case CAMEL_GENIE->{creature(b,Creature.CAMEL,side,x,.06,-.36,1.02);prop(b,"lantern",side*4.49,.25,.89,.65);}
            case EGYPT_DANCERS,PLATE_DANCE->{canopy(b,x,0,0xffd59d66);pyramid(b,side*4.55,.75,.65);for(int j=0;j<3;j++)center(b,Mat.GOLD,side*4.30,.43,-.66+j*.66,.20,.09,.46,0xffffffff);}
            case PYRAMIDS->{pyramid(b,x,-.53,1.10);pyramid(b,side*4.41,.87,.83);}
            case CARVED_SAND->{center(b,Mat.SAND,x,.58,0,1.24,1.16,2.20,0xffffffff);for(int j=0;j<5;j++)center(b,Mat.RED_SAND,side*3.53,.33+j*.20,-.68+j*.32,.08,.16,.19,0xffffffff);pyramid(b,side*4.49,.87,.65);}
            case HYENA->{creature(b,Creature.HYENA,side,x,.09,-.50,.88);creature(b,Creature.HYENA,side,side*3.93,.09,.65,.68);}
            case HIPPO->{center(b,Mat.CYAN,x,.05,0,1.50,.11,2.42,0xffffffff);creature(b,Creature.HIPPO,side,x,.11,0,1.12);}
            case ZEBRA_DRUM->{creature(b,Creature.ZEBRA,side,x,.10,-.55,.91);prop(b,"note_block",side*3.79,.25,.42,.72);}
            case MONKEY_DRUM,MONKEYS->{palm(b,side*4.56,.86,2.14);creature(b,Creature.MONKEY,side,side*4.25,.18,-.50,.85);prop(b,"note_block",side*3.80,.19,.50,.64);}
            case GIRAFFES->{creature(b,Creature.GIRAFFE,side,x,.09,-.60,.98);creature(b,Creature.GIRAFFE,side,side*4.36,.09,.62,.79);}
            case LION->{creature(b,Creature.LION,side,x,.10,0,1.08);center(b,Mat.SAND,x,.10,0,1.40,.16,2.05,0xffffffff);}
            case FROGS->{center(b,Mat.CYAN,x,.04,0,1.51,.13,2.54,0xffffffff);for(int j=0;j<3;j++){center(b,Mat.GREEN,x,.15,-.79+j*.79,.43,.08,.43,0xffffffff);creature(b,Creature.FROG,side,x,.16,-.79+j*.79,.66);}}
            case CANOPY_DANCE,MASK_DRUM,ISLAND_CANOPY,ISLAND_MUSIC->{canopy(b,x,0,color);prop(b,"note_block",side*3.84,.23,-.74,.65);prop(b,"bell",side*4.35,2.13,.73,.57);}
            case KANGAROO->{creature(b,Creature.KANGAROO,side,x,.06,0,1.08);palm(b,side*4.55,.85,1.91);}
            case CLIMB_BEARS->{palm(b,side*4.47,0,2.45);creature(b,Creature.BEAR,side,side*4.04,.14,-.69,.75);}
            case FISH_MERMAID,CROCODILE,FLYING_FISH->{center(b,Mat.CYAN,x,.04,0,1.51,.10,2.52,0xffffffff);if(v==V.CROCODILE)creature(b,Creature.CROC,side,x,.10,0,1.15);if(v==V.FISH_MERMAID)for(int j=0;j<3;j++)creature(b,Creature.FISH,side,x,.25+j*.16,-.80+j*.80,.57);}
            case TIGER_UMBRELLA->{creature(b,Creature.TIGER,side,x,.09,0,1.04);center(b,Mat.GOLD,x,1.62,0,.075,1.12,.075,0xffffffff);center(b,Mat.PAINT,x,2.14,0,1.32,.14,1.32,color);}
            case DUCK_SPIN->{center(b,Mat.CYAN,x,.05,0,1.43,.10,2.17,0xffffffff);center(b,Mat.GOLD,x,.20,0,.86,.12,.86,0xffffffff);}
            case BIRDS,YELLOW_BIRD->{palm(b,side*4.53,.82,1.86);creature(b,Creature.BIRD,side,x,.28,-.21,v==V.YELLOW_BIRD?1.68:.75);if(v==V.BIRDS)creature(b,Creature.BIRD,side,x,.75,.66,.73);}
            case HIGH_CANOE->{palm(b,side*4.54,-1.0,2.40);miniBoat(b,x,2.55,.15,.94,0xffc18c5d);}
            case CACTUS_GUITAR,LATIN_CACTI->{for(int j=0;j<3;j++)cactus(b,side*4.35,-.83+j*.84,.82+(j%2)*.24);}
            case DONKEY_GUITAR,DONKEY_FIRE->{creature(b,Creature.DONKEY,side,x,.08,-.51,.94);if(v==V.DONKEY_FIRE)prop(b,"campfire",side*3.67,.18,.49,.72);}
            case HILLSIDE->{for(int j=0;j<4;j++)center(b,Mat.BROWN,x,.16+j*.25,0,1.35-j*.16,.31,2.42-j*.34,0xffffffff);house(b,side*4.45,.66,.79,Mat.SAND,Mat.RED,t.accent);}
            case MOOSE->{fir(b,side*4.53,.89,1.78,0xffa0bd94);creature(b,Creature.MOOSE,side,x,.13,-.35,1.04);}
            case WHITE_HOUSE->house(b,x,z,1.42,Mat.QUARTZ,Mat.BROWN,0xffa6bfdc);
            case WESTERN_CARTS->{for(int j=0;j<2;j++){double zz=-.56+j*1.15;center(b,Mat.OAK,x,.42,zz,.82,.43,1.05,0xffffffff);for(double dx:new double[]{-.42,.42})center(b,Mat.DARK,x+dx,.25,zz,.17,.42,.45,0xffffffff);}prop(b,"minecart",side*3.73,.24,.03,.73);}
            case TWO_BOAT->{center(b,Mat.CYAN,x,.04,0,1.50,.10,2.55,0xffffffff);miniBoat(b,x,.22,0,.96,0xffe4ad73);}
            case LIBERTY->{center(b,Mat.QUARTZ,x,.37,0,.84,.70,.84,0xffffffff);center(b,Mat.PRISMARINE,x,1.36,0,.51,1.34,.52,0xffffffff);center(b,Mat.PRISMARINE,x,2.18,0,.38,.38,.37,0xffffffff);for(int j=0;j<5;j++)center(b,Mat.GOLD,x,2.44,(-.28+j*.14),.10,.20,.07,0xffffffff);center(b,Mat.PRISMARINE,x-side*.25,2.03,0,.19,.91,.19,0xffffffff);center(b,Mat.GOLD,x-side*.27,2.60,0,.20,.22,.20,0xffffffff);}
            case NYC_BRIDGE->{for(int j=0;j<4;j++){double zz=-1.02+j*.67,h=1.33+(j%3)*.52;center(b,j%2==0?Mat.QUARTZ:Mat.BRICKS,side*4.57,h/2,zz,.53,h,.52,0xffffffff);for(int k=0;k<4;k++)center(b,Mat.GOLD,side*4.27,.27+k*.31,zz,.035,.15,.13,0xffffffff);}bridge(b,side*3.72,0,Mat.IRON);}
            case TAXI->bus(b,x,z,true);
            case HOLLYWOOD->{for(int j=0;j<4;j++)center(b,Mat.GREEN,x,.16+j*.21,0,1.42-j*.17,.30,2.42-j*.34,0xffffffff);center(b,Mat.PAINT,x,1.33,-.05,.12,.37,2.22,0xfff6e7ca);sign(b,"HOLLYWOOD",side*4.13,1.37,-.26,.035,0xffeee6c7);}
            case SPOTLIGHT_DANCE->{canopy(b,x,0,color);for(int j:new int[]{-1,1}){center(b,Mat.DARK,x,2.59,j*.88,.25,.29,.28,0xffffffff);center(b,Mat.LAMP,x-side*.13,2.53,j*.88,.10,.19,.21,0xffffffff);}}
            case BALLOONS->{balloon(b,x,2.80,-.70,color);balloon(b,side*4.33,3.33,.60,t.trim);}
            case FINALE_DRUM->{canopy(b,x,0,color);for(int j:new int[]{-1,1})prop(b,"note_block",side*4.0,.26,j*.69,.68);}
            case CAROUSEL->{center(b,Mat.GOLD,x,.11,0,1.57,.24,2.20,0xffffffff);center(b,Mat.GOLD,x,1.55,0,.15,2.85,.15,0xffffffff);for(int j=0;j<6;j++)center(b,Mat.PAINT,x,2.87+j*.055,0,1.61-j*.09,.13,2.27-j*.18,j%2==0?color:0xffffe9d1);}
            case FERRIS->{center(b,Mat.QUARTZ,x,.74,0,.17,1.42,1.14,0xffffffff);center(b,Mat.GOLD,x,1.78,0,.34,.34,.34,0xffffffff);}
            case ROCKING_BOAT->{center(b,Mat.CYAN,x,.03,0,1.50,.11,2.36,0xffffffff);}
            case FINALE_CASTLE->{castle(b,x,z,t,index);center(b,Mat.QUARTZ,x,1.71,0,1.25,.16,1.88,0xffffffff);balloon(b,side*4.47,2.85,.88,color);}
            case GLACIER->{for(int j=0;j<7;j++){double h=1.9+1.65*Math.sin(j*Math.PI/6); center(b,j%2==0?Mat.BLUE_ICE:Mat.PACKED_ICE,side*4.56,h/2,-1.12+j*.37,.68,h,.43,0xffffffff);center(b,Mat.SNOW,side*4.56,h-.12,-1.12+j*.37,.76,.25,.47,0xffffffff);}house(b,side*3.86,.25,1.05,Mat.SPRUCE,Mat.SNOW,0xffffd991);fir(b,side*4.17,-.83,1.58,0xffb9e5d9);}
            case ONION_PALACE->{center(b,Mat.LILAC,x,1.09,0,1.60,2.18,2.40,0xfffdb7cf);for(int j:new int[]{-1,1}){center(b,Mat.RED,x,1.64,j*.82,.55,2.96,.55,0xfff5b8b5);for(int k=0;k<6;k++){double w=.30+.51*Math.sin((k+.5)/6*Math.PI);center(b,Mat.PAINT,x,3.20+k*.19,j*.82,w,.20,w,k%2==0?0xfff7c7df:0xffcd5484);}center(b,Mat.GOLD,x,4.40,j*.82,.12,.34,.12,0xffffffff);}center(b,Mat.PAINT,x-side*.82,1.64,0,.05,1.57,.70,0xff623b80);}
            case TORII->{for(double j:new double[]{-.86,.86})center(b,Mat.RED,x,1.25,j,.23,2.55,.24,0xffffffff);center(b,Mat.RED,x,2.60,0,.42,.27,2.34,0xffff835f);center(b,Mat.DARK,x,2.80,0,.48,.15,2.53,0xffffffff);center(b,Mat.RED,x,2.19,0,.20,.16,2.11,0xffffffff);prop(b,"lantern",side*3.8,1.93,.58,.45);}
            case SPHINX->{center(b,Mat.SAND,x,.41,0,1.36,.77,2.20,0xffffffff);center(b,Mat.SAND,x,.86,-.22,1.11,.71,1.50,0xffffffff);center(b,Mat.RED_SAND,x,1.80,-.30,.83,1.05,.94,0xffffffff);center(b,Mat.SAND,x-side*.44,1.72,-.31,.32,.77,.82,0xffffffff);for(int j=0;j<4;j++)center(b,Mat.GOLD,x-side*.58,1.40+j*.21,-.31,.07,.09,.91,0xffffffff);for(int j:new int[]{-1,1})center(b,Mat.SAND,side*3.72,.25,j*.73,.81,.42,.42,0xffffffff);}
            case TROPICAL_TREE->{palm(b,side*4.36,.02,3.1);for(int j=0;j<4;j++){center(b,Mat.LEAVES,side*4.38,2.60+j*.19,-.77+j*.50,.68,.45,.77,0xff86caaa);prop(b,j%2==0?"tropical_fish":"sea_pickle",side*3.65,.22+j*.37,-.69+j*.52,.50);}center(b,Mat.AQUA,x,.03,0,1.68,.13,2.45,0xff50d2cf);}
            case FLAMINGO_MOUNTAIN->{for(int j=0;j<4;j++){double h=.65+.52*Math.sin(j*Math.PI/3);center(b,Mat.GREEN,x,h/2,-1.03+j*.66,1.55,h,.83,0xff86ba56);}for(int j:new int[]{-1,1}){double zz=j*.72;center(b,Mat.PAINT,x,.77,zz,.31,.27,.54,0xfff397ad);center(b,Mat.PAINT,x,1.11,zz-.15,.10,.49,.10,0xfff397ad);center(b,Mat.PAINT,x,1.39,zz-.25,.18,.19,.31,0xffed9ba9);center(b,Mat.DARK,x,1.32,zz-.44,.13,.07,.14,0xffda9d62);center(b,Mat.GOLD,x,.36,zz,.035,.62,.04,0xffffffff);}}
            case SAILBOAT->{miniBoat(b,x,.28,0,1.37,0xff9c764e);center(b,Mat.OAK,x,1.65,.02,.12,2.62,.12,0xffffffff);for(int j=0;j<6;j++)center(b,Mat.PAINT,x-side*.20,1.20+j*.27,-.23+j*.09,.07,.29,1.45-j*.15,0xffffd88b);prop(b,"lantern",side*3.87,.69,-.82,.45);}
            case WHITE_STEAMER->{center(b,Mat.QUARTZ,x,.30,0,1.45,.54,2.65,0xffffffff);center(b,Mat.QUARTZ,x,.91,0,1.20,.80,2.20,0xffffffff);center(b,Mat.GOLD,x,1.39,0,1.27,.12,2.26,0xffffffff);for(int j:new int[]{-1,1}){center(b,Mat.QUARTZ,x,1.93,j*.52,.28,1.07,.27,0xffffffff);center(b,Mat.GOLD,x,2.48,j*.52,.35,.16,.35,0xffffffff);}for(int j=0;j<3;j++)center(b,Mat.LAMP,x-side*.62,.92,-.65+j*.65,.08,.32,.32,0xffffffff);}
            case RAINBOW_ARCH->rainbow(b,x,0,1.65);

        }
    }
    private static void giantBloom(List<Box> b,int side,double z,double height,int color,int core){
        double x=side*4.10;center(b,Mat.GREEN,x,height*.43,z,.16,height*.88,.16,0xff87bc5e);
        for(int j:new int[]{-1,1})center(b,Mat.PAINT,x,height*.47+j*.16,z+j*.27,.14,.23,.46,0xff80c878);
        double r=.39+.07*height;for(int j=0;j<8;j++){double a=j*Math.PI/4;center(b,Mat.PAINT,x,height+Math.sin(a)*r,z+Math.cos(a)*r,.15,.32,.34,color);}
        center(b,Mat.PAINT,x-side*.10,height,z,.21,.49,.51,core);center(b,Mat.PAINT,x-side*.23,height,z,.04,.21,.25,0xfffff3bc);
    }
    private static void flowerStation(List<Box> b,SmallWorldPath.Theme t,int index){
        int[] vivid={0xffed729b,0xfff5bb3d,0xffb97fdf,0xffff8a4b,0xfff4c85d,0xff6fcba8,0xfff1a7cf};
        String[] hello={"HELLO","BONJOUR","HOLA","CIAO","NAMASTE","KONNICHIWA"},bye={"GOODBYE","AU REVOIR","ADIOS","CIAO","FAREWELL"};
        for(int side:new int[]{-1,1}){
            double x=side*4.57;
            // Layered green banks, tall geometric blooms and native flower item models.
            for(int j=0;j<5;j++){double zz=-2.92+j*1.45;double h=.28+.28*(1+Math.sin(index+j));
                center(b,Mat.GREEN,x,h/2,zz,1.12,h,1.50,0xff64ac68);
                giantBloom(b,side,zz,1.05+.61*((j+index)%4),vivid[Math.floorMod(index+j+(side>0?0:2),vivid.length)],0xffffd47e);}
            for(int j=0;j<3;j++)prop(b,new String[]{"allium","sunflower","pink_tulip"}[j],side*3.41,.39,-1.81+j*1.82,.57);
            // Signs face the canal by constructing pixel lettering facing across it.
            String[] words=t==SmallWorldPath.Theme.RETURN?bye:hello;
            List<Box> label=new ArrayList<>();String word=words[Math.floorMod(index+(side>0?1:0),words.length)];
            sign(label,word,0,2.95,0,.035,0xfffff4cb);
            for(Box glyph:label)center(b,glyph.mat,side*3.97, glyph.y+glyph.h/2, -side*(glyph.x+glyph.w/2),glyph.d,glyph.h,glyph.w,glyph.color);
            for(int j=0;j<7;j++){double zz=-3+j;center(b,Mat.PAINT,side*4.93,3.65+.18*Math.sin(j+index),zz,.08,.23,1.01,0xffecb6da);}
        }
    }
    private static void stationCanopy(List<Box> b,SmallWorldPath.Theme t,int index,SceneSlot slot){
        for(int side:new int[]{-1,1}){
            double x=side*4.62;center(b,Mat.BLACK_IRON,x,2.0,0,.17,4.92,.21,0xffffffff);
            center(b,Mat.SAND,x,-.23,0,.91,.52,.86,0xffffffff);center(b,Mat.BLACK_IRON,x,4.53,0,.31,.18,.33,0xffffffff);
            for(int j:new int[]{-1,1}){double z=j*1.72;center(b,Mat.BLACK_IRON,side*2.52,.68,z,.07,1.5,.07,0xffffffff);center(b,Mat.BLACK_IRON,side*2.52,1.46,z,.16,.16,.16,0xffffffff);}
            for(int j=0;j<3;j++){double zz=-1.82+j*1.82;int flag=(index+j+(side>0?1:0))%2==0?0xffe588a6:0xff89b7dc;
                center(b,Mat.PAINT,side*3.95,1.80,zz,.08,1.05,.89,flag);
                for(int k:new int[]{-1,1})center(b,Mat.PAINT,side*3.89,1.82,zz+k*.19,.04,.25,.22,0xfff0d3ad);
                center(b,Mat.PAINT,side*3.87,1.69,zz,.04,.29,.24,0xfff0d3ad);
                center(b,Mat.BLACK_IRON,side*3.96,2.36,zz,.12,.09,1.05,0xffffffff);}
            if(t==SmallWorldPath.Theme.DISPATCH||t==SmallWorldPath.Theme.EXIT){
                for(int j=0;j<4;j++)center(b,Mat.LEAVES,side*5.02,.26,-1.5+j, .35,1.13,1.06,0xff79ae58);
                if(side>0){for(int j=0;j<4;j++)center(b,Mat.PACKED_ICE,side*4.7,1.4+.37*j,-1.23+j*.68,.15,.76,.20,0xffd3f4ed);}
            }
        }
        for(int j=0;j<24;j++){double u=-5.13+10.26*j/23,y=4.55+.87*(1-sq(u/5.25));center(b,Mat.BLACK_IRON,u,y,0,.45,.14,.24,0xffffffff);}
        center(b,Mat.BLACK_IRON,0,5.39,0,.21,.12,6.8,0xffffffff);
        if(slot.ordinal()==0){String title=t==SmallWorldPath.Theme.EXIT?"FAREWELL":"SMALL WORLD";center(b,Mat.SAND,0,4.20,-.15,4.50,.43,.29,0xffffffff);sign(b,title,0,4.07,-.31,.043,0xff9b5c67);}
    }
    private static void archCross(List<Box> b,int color,int trim,int kind){
        // Side pylons never cross the boat channel; stepped arch remains above 3.25.
        for(int side:new int[]{-1,1}){
            center(b,Mat.PAINT,side*3.00,1.40,0,.80,3.65,1.06,color);
            for(int j=0;j<4;j++)center(b,Mat.PAINT,side*3.00,.16+j*.90,0,.90,.13,1.15,trim);
            if(kind==1){for(int j=0;j<4;j++)center(b,Mat.PAINT,side*3.00,3.46+j*.27,0,.84-j*.15,.29,.99-j*.15,trim);}
            else center(b,Mat.GOLD,side*3.00,3.44,0,.83,.28,.98,0xffffffff);
        }
        for(int j=0;j<15;j++){double x=-2.8+j*.40;double y=3.43+1.05*Math.sqrt(Math.max(0,1-sq(x/3.10)));center(b,Mat.PAINT,x,y,0,.47,.38,.58,color);center(b,Mat.PAINT,x,y+.18,-.33,.45,.13,.09,trim);}
        if(kind==2){for(int j=0;j<9;j++){double x=-2.42+.60*j;center(b,Mat.PAINT,x,4.84,0,.35,.38,.51,trim);}}
        for(int j=0;j<17;j++){double x=-2.72+j*.34,y=3.49+1.05*Math.sqrt(Math.max(0,1-sq(x/3.10)));center(b,Mat.GOLD,x,y+.13,-.35,.17,.18,.12,0xffffffff);center(b,Mat.LAMP,x,y+.13,-.43,.07,.08,.05,0xffffe5ad);}
        for(int side:new int[]{-1,1}){center(b,Mat.QUARTZ,side*3,.08,0,.99,.23,1.17,0xffffffff);center(b,Mat.GOLD,side*3,3.19,0,1.04,.21,1.19,0xffffffff);for(int j=0;j<4;j++){center(b,Mat.PAINT,side*3.00,.64+j*.56,-.545,.25,.31,.07,trim);center(b,Mat.GOLD,side*3.00,.64+j*.56,-.59,.13,.14,.045,0xffffffff);}}
    }
    private static void sceneryBackdrop(List<Box> b,SmallWorldPath.Theme t,int side,int index){
        double x=side*4.97;
        int accent=t.accent;
        if(t==SmallWorldPath.Theme.NORTH||t==SmallWorldPath.Theme.NORTH_AM){
            for(int j=0;j<5;j++){double z=-2.7+j*1.35,h=1.5+1.45*Math.abs(Math.sin(j+index*.4));center(b,Mat.PACKED_ICE,x,h/2,z,.38,h,1.40,0xff8cb8d9);center(b,Mat.SNOW,x,h-.05,z,.43,.29,1.42,0xffffffff);}
        }else if(t==SmallWorldPath.Theme.OCEANIA||t==SmallWorldPath.Theme.TROPICAL||t==SmallWorldPath.Theme.PACIFIC){
            for(int j=0;j<5;j++){double z=-2.7+j*1.35,h=1.0+1.7*Math.abs(Math.sin(j+index*.3));center(b,Mat.PAINT,x,h/2,z,.38,h,1.42,j%2==0?0xff317fb6:0xff43b4b1);center(b,Mat.LEAVES,x-side*.18,h-.18,z,.43,.38,1.20,0xff70b3cd);}
            for(int j=0;j<7;j++)center(b,Mat.PAINT,side*4.5,3.80,-2.7+j*.90,.035,1.12,.035,0xff99c9e5);
        }else if(t==SmallWorldPath.Theme.AFRICA||t==SmallWorldPath.Theme.INDIA||t==SmallWorldPath.Theme.LATIN||t==SmallWorldPath.Theme.ASIA){
            for(int j=0;j<5;j++){double z=-2.7+j*1.35,h=1.9+.95*Math.abs(Math.sin(j+index));center(b,Mat.GREEN,x,h/2,z,.44,h,1.45,j%2==0?0xff79cb62:0xff4c9e53);center(b,Mat.LEAVES,x-side*.12,h,z,.45,.51,1.30,0xff68b868);}
            if(index%2==0)palm(b,side*4.83,-2.40,2.9);
        }else if(t==SmallWorldPath.Theme.FINALE){
            for(int j=0;j<5;j++){double z=-2.70+j*1.35,h=1.9+.65*(j%2);center(b,Mat.PAINT,x,h/2,z,.40,h,1.33,j%2==0?0xff9d72c4:0xffc68dd4);center(b,Mat.GOLD,x,h+.10,z,.50,.16,1.41,0xffffffff);}
            for(int j=0;j<7;j++)center(b,Mat.LAMP,side*4.77,3.14,-2.7+j*.90,.08,.13,.13,0xffffffff);
        }else{
            for(int j=0;j<5;j++){double z=-2.70+j*1.35,h=1.35+.65*(j%3);center(b,Mat.PAINT,x,h/2,z,.38,h,1.30,j%2==0?t.trim:accent);center(b,Mat.DARK,x-side*.20,h*.60,z,.04,.48,.40,0xff4f4564);}
        }
    }
    private static void scenePlaque(List<Box> b,SmallWorldPath.Theme t){
        String title=t.title.toUpperCase(Locale.ROOT);double z=-2.65;
        center(b,Mat.GOLD,0,4.10,z,5.55,.50,.16,0xffffffff);
        center(b,Mat.PAINT,0,4.10,z-.092,5.31,.35,.038,0xff544163);
        for(int side:new int[]{-1,1}){center(b,Mat.GOLD,side*2.31,4.62,z,.07,.50,.075,0xffffffff);center(b,Mat.GOLD,side*2.68,4.10,z-.11,.17,.22,.07,0xffffffff);}
        sign(b,title,0,3.99,z-.125,Math.min(.042,5.04/(title.length()*6)),0xffffefc2);
    }
    private static void overheadDetail(List<Box> b,SmallWorldPath.Theme t,int index){
        int cream=0xffffe9c8,accent=t.accent,trim=t.trim;
        // Layered cross-beams, tasselled swags and glowing borders, with safe clearance.
        for(int side:new int[]{-1,1}){
            center(b,Mat.GOLD,side*4.77,4.71,0,.34,.34,.75,0xffffffff);
            center(b,Mat.PAINT,side*4.50,4.60,0,.50,.20,1.36,trim);
            center(b,Mat.GOLD,side*4.31,4.44,0,.19,.20,1.15,0xffffffff);
            for(int j=0;j<3;j++)center(b,Mat.PAINT,side*4.72,3.22+j*.31,-1.20,.22,.18,.19,j%2==0?accent:cream);
        }
        for(int j=0;j<13;j++){
            double x=-4.65+j*.775,y=4.76-.42*(1-sq(x/4.65));
            center(b,Mat.PAINT,x,y,0,.80,.17,.27,j%2==0?trim:accent);
            center(b,Mat.GOLD,x,y+.10,.03,.80,.06,.17,0xffffffff);
            center(b,Mat.LAMP,x,y-.10,-.18,.16,.11,.10,0xffffe5ae);
        }
        for(int side:new int[]{-1,1}){
            double x=side*2.80;
            if(t==SmallWorldPath.Theme.NORTH||t==SmallWorldPath.Theme.NORTH_AM){
                for(int j=0;j<6;j++){double a=j*Math.PI/3;for(int k=1;k<=2;k++){double r=.16*k;center(b,Mat.PAINT,x+Math.cos(a)*r,4.40+Math.sin(a)*r,-.13,.12,.12,.08,0xffd9f5ff);}}
                center(b,Mat.PACKED_ICE,x,4.38,-.13,.15,.15,.12,0xffffffff);
            }else if(t==SmallWorldPath.Theme.AFRICA||t==SmallWorldPath.Theme.TROPICAL||t==SmallWorldPath.Theme.OCEANIA||t==SmallWorldPath.Theme.PACIFIC){
                for(int j=0;j<5;j++){double xx=x+side*(j-2)*.18;center(b,Mat.LEAVES,xx,4.49-.09*Math.abs(j-2),-.15,.23,.16,.22,0xff9dc987);center(b,Mat.PAINT,xx,4.36-.10*Math.abs(j-2),-.26,.12,.12,.09,(j+index)%2==0?accent:trim);}
            }else if(t==SmallWorldPath.Theme.ASIA||t==SmallWorldPath.Theme.INDIA||t==SmallWorldPath.Theme.EGYPT){
                center(b,Mat.GOLD,x,4.61,-.12,.05,.24,.05,0xffffffff);
                center(b,Mat.PAINT,x,4.34,-.12,.35,.36,.35,trim);center(b,Mat.GOLD,x,4.52,-.12,.38,.08,.38,0xffffffff);center(b,Mat.GOLD,x,4.14,-.12,.30,.07,.30,0xffffffff);
                for(int j:new int[]{-1,1})center(b,Mat.LAMP,x+j*.18,4.34,-.12,.045,.22,.23,cream);
            }else{
                for(int j=0;j<8;j++){double a=j*Math.PI/4;center(b,Mat.PAINT,x+Math.cos(a)*.23,4.40+Math.sin(a)*.23,-.16,.13,.13,.09,j%2==0?accent:cream);}
                center(b,Mat.GOLD,x,4.40,-.22,.19,.19,.13,0xffffffff);
            }
        }
    }
    private static List<Box> station(SmallWorldPath.Theme t,int index,SceneSlot slot){
        List<Box> b=new ArrayList<>();
        if(stationTheme(t)){stationCanopy(b,t,index,slot);return b;}
        if(flowersTheme(t)){flowerStation(b,t,index);if(slot.ordinal()==0)scenePlaque(b,t);return b;}
        if(tunnel(t)){
            for(int side:new int[]{-1,1})for(int j=0;j<4;j++){center(b,Mat.PAINT,side*4.91,.7+j*.95,-1.75+j*.83,.16,.16,.10,(j+index)%2==0?t.accent:t.trim);
                if(t==SmallWorldPath.Theme.LIFT)prop(b,"lantern",side*4.61,2.65,-1.1+j*.75,.43);}
            if(slot.ordinal()==0)scenePlaque(b,t);return b;
        }
        if(slot.ordinal()==0)scenePlaque(b,t);overheadDetail(b,t,index);
        if(t==SmallWorldPath.Theme.EUROPE&&slot.ordinal()==Math.max(0,slot.count()/3))archCross(b,0xffd54843,0xfff3c66e,1);
        if(t==SmallWorldPath.Theme.PALACE&&slot.ordinal()==0)archCross(b,0xffe56c95,0xffffd4ca,2);
        if(t==SmallWorldPath.Theme.ASIA&&slot.ordinal()==0)archCross(b,0xffbd4147,0xfff5be77,0);
        if(t==SmallWorldPath.Theme.LATIN&&slot.ordinal()==Math.max(0,slot.count()-1))archCross(b,0xffd98c4f,0xfff0b994,0);
        if(t==SmallWorldPath.Theme.NORTH_AM&&slot.ordinal()==Math.max(0,slot.count()-1))archCross(b,0xffd9434d,0xffe9975a,1);
        if(t==SmallWorldPath.Theme.FINALE&&slot.ordinal()==Math.max(0,slot.count()-1))archCross(b,0xffc695da,0xfff0d9a0,2);
        for(int side:new int[]{-1,1}){
            sceneryBackdrop(b,t,side,index);
            panel(b,side*3.70,0,t);
            staticVignette(b,t,vignette(t,slot,side),side,index);
            // Real vanilla item meshes in foreground; scenery is segmented 3D decoration.
            if(index%2==0)prop(b,"lantern",side*4.45,3.75,1.22,.48);
            if(t==SmallWorldPath.Theme.EUROPE||t==SmallWorldPath.Theme.FINALE)
                for(int j=0;j<3;j++)flower(b,side*2.94,-.20,-1.03+j*.95,t.accent);
        }
        return b;
    }
    private static final int[] SKIN={0xfff1c4a5,0xffc58e68,0xffe0af88,0xff93664c,0xfff5d5bc,0xffb27b60};
    private static final int[] HAIR={0xff593a2c,0xffad793b,0xff2f292d,0xff9c4d38,0xffd3b578,0xff403531};
    private enum Move{IDLE,GUARD,DRUM,DANCE,SKATE,SWING,RIBBON,KITE,FAN,PLATE,BELL,GUITAR,HOCKEY,SEATED}
    private static void actor(List<Box> out,SmallWorldPath.Theme t,int side,double x,double y,double z,double scale,int seed,long time,Move move,double turn){
        // Animated miniature sculpture; the head, hairstyle, clothing and arm
        // props are real independent 3D solids, none are server entities.
        List<Box> b=new ArrayList<>();int skin=SKIN[Math.floorMod(seed,SKIN.length)],hair=HAIR[Math.floorMod(seed+2,HAIR.length)];
        double phase=time*.0038+seed*.53,beat=Math.sin(phase),nod=Math.sin(time*.0024+seed)*.042;
        int shirt=(seed&1)==0?t.accent:t.trim,skirt=t==SmallWorldPath.Theme.FINALE?0xfff9eed1:(seed%3==0?t.back:0xfff4e6d2);
        double sit=move==Move.SEATED?.23:0;
        for(int j:new int[]{-1,1}){double stride=move==Move.GUARD||move==Move.SKATE?.07*beat*j:0;
            center(b,Mat.PAINT,j*.12,.14-sit*.46,stride,.18,.28,.18,shirt);center(b,Mat.PAINT,j*.12,.045-sit*.25,stride-.055,.20,.10,.28,0xff5b4d61);}
        center(b,Mat.PAINT,0,.39+nod-sit,0,.43,.31,.36,shirt);
        int costumeStart=b.size();
        center(b,Mat.PAINT,0,.24-sit,0,move==Move.DANCE?.58:.52,.21,.43,skirt);
        center(b,Mat.GOLD,0,.36-sit,0,.48,.06,.43,0xffffe0a6);
        boolean raised=move==Move.RIBBON||move==Move.FAN||move==Move.KITE||move==Move.PLATE||move==Move.BELL;
        for(int j:new int[]{-1,1}){
            double swing=move==Move.GUARD?.09*beat*j:move==Move.DRUM?.14*beat*j:.10*beat*j;
            double lift=raised?.16:0,sy=.48+swing+lift-sit,sz=move==Move.DRUM?-.17:-.04;
            center(b,Mat.PAINT,j*.29,sy,sz,.17,.26,.17,shirt);
            center(b,Mat.PAINT,j*.34,sy-.12+lift,sz-.07,.15,.18,.16,skin);
        }
        int bodyEnd=b.size();
        center(b,Mat.PAINT,0,.76+nod-sit,0,.41,.42,.37,skin);center(b,Mat.PAINT,0,.96+nod-sit,0,.46,.14,.41,hair);
        for(int j:new int[]{-1,1}){center(b,Mat.PAINT,j*.21,.76+nod-sit,.10,.10,.32,.15,hair);center(b,Mat.PAINT,j*.102,.81+nod-sit,-.194,.067,.063,.026,0xff423347);}
        center(b,Mat.PAINT,0,.68+nod-sit,-.202,.115,.042+.025*Math.abs(beat),.016,0xffb86876);
        // Hand-authored, expressive custom heads (also the distant model fallback).
        for(int j:new int[]{-1,1}){
            center(b,Mat.PAINT,j*.101,.83+nod-sit,-.208,.032,.029,.012,0xfff9eee3);
            center(b,Mat.PAINT,j*.105,.875+nod-sit,-.207,.076,.019,.013,hair);
            center(b,Mat.PAINT,j*.14,.701+nod-sit,-.205,.053,.037,.012,0xffd58c89);
            center(b,Mat.PAINT,j*.212,.756+nod-sit,-.015,.065,.10,.095,skin);
        }
        center(b,Mat.PAINT,0,.753+nod-sit,-.215,.054,.069,.060,skin);
        for(int j=0;j<4;j++){double px=-.15+j*.10;center(b,Mat.PAINT,px,.925+nod-sit,-.199,.095,.068+(j%2)*.025,.070,hair);}
        if(move==Move.GUARD){center(b,Mat.PAINT,0,1.07-sit,0,.46,.28,.42,0xff42384b);center(b,Mat.GOLD,0,.96-sit,-.21,.32,.06,.04,0xffffffff);}
        else if(seed%3==0){center(b,Mat.PAINT,0,1.03+nod-sit,0,.55,.09,.56,t.trim);center(b,Mat.PAINT,0,1.12+nod-sit,0,.33,.13,.33,t.accent);}
        else if(seed%3==1){for(int i=0;i<2;i++)center(b,Mat.PAINT,.19,.62-i*.12+nod-sit,.11,.16,.16,.14,hair);center(b,Mat.GOLD,.19,.45+nod-sit,.12,.10,.10,.12,0xffffffff);}
        else {center(b,Mat.PAINT,0,1.05+nod-sit,0,.32,.15,.31,t.accent);center(b,Mat.PAINT,0,1.17+nod-sit,0,.16,.11,.15,t.trim);}
        int headEnd=b.size();
        // Costume embroidery, miniature clasp, cuffs, contrasting waist trim.
        for(int j=0;j<3;j++)center(b,Mat.GOLD,0,.40+j*.07-sit,-.185,.038,.031,.018,0xffffffff);
        for(int j:new int[]{-1,1})center(b,Mat.PAINT,j*.15,.26-sit,-.227,.10,.038,.025,t.accent);
        switch(move){
            case DRUM->{center(b,Mat.RED,0,.24,-.25,.49,.30,.38,0xffffffff);center(b,Mat.GOLD,0,.42,-.25,.51,.06,.40,0xffffffff);for(int j:new int[]{-1,1})center(b,Mat.BIRCH,j*.16,.50+j*beat*.12,-.27,.07,.18,.26,0xffffffff);}
            case RIBBON->{for(int j=0;j<7;j++)center(b,Mat.PAINT,.38+j*.07,.64+Math.sin(phase+j*.54)*.19,-.18-j*.04,.09,.08,.09,(j%2==0)?t.accent:t.trim);}
            case FAN->{for(int j=0;j<6;j++){double a=j*Math.PI/5;center(b,Mat.PAINT,.36+Math.cos(a)*.22,.70+Math.sin(a)*.20,-.22,.12,.14,.035,j%2==0?t.accent:t.trim);}}
            case PLATE->{center(b,Mat.GOLD,.34,.72,-.13,.055,.28,.055,0xffffffff);center(b,Mat.PAINT,.34+Math.sin(phase)*.06,.89,-.13,.43,.055,.43,t.accent);}
            case BELL->{center(b,Mat.GOLD,.34,.71+beat*.13,-.21,.22,.25,.22,0xffffffff);center(b,Mat.BROWN,.34,.55+beat*.13,-.21,.11,.06,.11,0xffffffff);}
            case GUITAR->{center(b,Mat.BROWN,.05,.38,-.24,.37,.38,.15,0xffffffff);center(b,Mat.OAK,.27,.49,-.24,.12,.48,.11,0xffffffff);center(b,Mat.PAINT,.03,.39,-.325,.10,.10,.025,0xff4c3946);}
            case HOCKEY->{center(b,Mat.BIRCH,.35,.22,-.20,.075,.46,.075,0xffffffff);center(b,Mat.BIRCH,.35,.03,-.35,.08,.08,.36,0xffffffff);}
            case KITE->{for(int j=0;j<5;j++)center(b,Mat.PAINT,.34+j*.045,.74+j*.24,-.14,.025,.26,.025,0xfff4e8c9);center(b,Mat.PAINT,.55,1.85+beat*.10,-.14,.40,.40,.045,t.accent);}
            default->{}
        }
        // Render the whole sculpture in a shared orientated frame. Feet, body,
        // hair and accessories turn together; no world/player camera movement.
        double angle=side>0?-Math.PI/2:Math.PI/2;angle+=turn;
        double c=Math.cos(angle),si=Math.sin(angle);
        var doll=new SmallWorldDolls.Pose(x,y,z,scale,angle,beat,nod,seed,shirt,skirt,t.name().toLowerCase(Locale.ROOT),raised,move==Move.SEATED,move==Move.GUARD||move==Move.SKATE);
        for(int i=0;i<b.size();i++){Box box=b.get(i);double cx=box.x+box.w/2,cy=box.y+box.h/2,cz=box.z+box.d/2;
            double X=x+(cx*c-cz*si)*scale,Z=z+(cx*si+cz*c)*scale;
            double w=(Math.abs(c)*box.w+Math.abs(si)*box.d)*scale,d=(Math.abs(si)*box.w+Math.abs(c)*box.d)*scale,h=box.h*scale;
            int part=i<bodyEnd&&(i<costumeStart||i>=costumeStart+2)?1:i>=bodyEnd&&i<headEnd?2:0;
            double Y=y+(cy+(part==2?.08:0))*scale;
            out.add(new Box(X-w/2,Y-h/2,Z-d/2,w,h,d,box.mat,box.color,null,doll,part));
        }
    }
    private static void couple(List<Box> out,SmallWorldPath.Theme t,int side,double x,double y,int seed,long time,Move move){
        for(int j=0;j<2;j++)actor(out,t,side,x,y,-.49+j*.90,.88,seed+j*7,time,move,move==Move.DANCE?Math.sin(time*.002+j)*.40:0);
    }
    private static void wheel(List<Box> b,SmallWorldPath.Theme t,int side,int seed,long time){
        double x=side*4.12,angle=time*.00040,r=1.19;
        for(int j=0;j<24;j++){double a=j*Math.PI/12+angle;center(b,Mat.GOLD,x,1.83+Math.sin(a)*r,Math.cos(a)*r,.13,.17,.17,0xffffffff);}
        for(int j=0;j<8;j++){double a=j*Math.PI/4+angle;for(int k=1;k<=5;k++)center(b,Mat.IRON,x,1.83+Math.sin(a)*r*k/5,Math.cos(a)*r*k/5,.08,.12,.12,0xffffffff);}
        for(int j=0;j<8;j++){double a=j*Math.PI/4+angle,yy=1.83+Math.sin(a)*r,zz=Math.cos(a)*r;
            center(b,Mat.PAINT,x,yy,zz,.40,.21,.42,j%2==0?t.accent:t.trim);
            actor(b,t,side,x,yy+.09,zz,.34,seed+j,time,Move.SEATED,0);}
    }
    private static void perform(List<Box> b,SmallWorldPath.Theme t,V v,int side,int index,long time){
        int seed=index*17+(side>0?5:0);double x=side*3.28,phase=time*.0026+seed;
        switch(v){
            case ICE_SKATE,HOCKEY->{for(int j=0;j<2;j++){double a=phase+j*Math.PI,z=Math.sin(a)*.84;
                actor(b,t,side,x+side*.24*Math.cos(a),.10,z,.80,seed+j*7,time,v==V.HOCKEY?Move.HOCKEY:Move.SKATE,v==V.ICE_SKATE&&j==0?phase*1.2:Math.sin(a)*.45);}}
            case WINTER_DANCERS,DANCE,BLUE_CIRCLE,INDIA_DANCERS,EGYPT_DANCERS,CANOPY_DANCE,ISLAND_CANOPY,SKIRT_DANCE,SPIN_DISPLAY,SPOTLIGHT_DANCE->{
                int count=(v==V.INDIA_DANCERS||v==V.EGYPT_DANCERS)?3:2;
                for(int j=0;j<count;j++){double a=phase*.52+j*Math.PI*2/count;
                    actor(b,t,side,x+side*.20*Math.cos(a),.06+Math.abs(Math.sin(phase+j))*.055,Math.sin(a)*.75,.83,seed+j*7,time,Move.DANCE,v==V.SPIN_DISPLAY?a:Math.sin(a)*.55);}}
            case SWINGS,FINALE_SWINGS->{for(int j=0;j<2;j++){double zz=-.57+j*1.12+Math.sin(phase+j)*.29,yy=.43+Math.abs(Math.sin(phase+j))*.26;
                for(int k:new int[]{-1,1})center(b,Mat.GOLD,side*4.16+k*.15,(3.08+yy)/2,zz,.035,3.08-yy,.035,0xffffffff);
                center(b,Mat.OAK,side*4.16,yy,zz,.44,.12,.51,0xffffffff);actor(b,t,side,side*4.14,yy+.08,zz,.69,seed+j,time,Move.SEATED,0);}}
            case DRUM_GUARDS,ZEBRA_DRUM,MONKEY_DRUM,MASK_DRUM,FINALE_DRUM,ISLAND_MUSIC->{couple(b,t,side,x,.07,seed,time,Move.DRUM);}
            case PUPPET_GUARDS->{couple(b,t,side,x,.06,seed,time,Move.GUARD);}
            case LONDON_BUS->{for(int j=0;j<6;j++)actor(b,t,side,side*4.05,j<3?1.14:1.59,-.68+(j%3)*.66,.41,seed+j*7,time,Move.SEATED,0);}
            case FLOWER_SEATS->{actor(b,t,side,side*4.0,.65,-.27,.60,seed,time,Move.SEATED,0);actor(b,t,side,side*4.0,.65,.32,.60,seed+9,time,Move.SEATED,0);}
            case DUCK_FAMILY->{for(int j=0;j<4;j++){double a=phase-j*.35;creature(b,Creature.DUCK,side,side*(4.12+.25*Math.cos(a)),.11,Math.sin(a)*.91,j==0?.78:.49);}}
            case SLINKY_TRAIN,WHITE_HOUSE->{actor(b,t,side,x,.04,-.49,.76,seed,time,Move.IDLE,0);}
            case BELLS->{couple(b,t,side,x,.05,seed,time,Move.BELL);}
            case BRIDGE_THREE,JAPAN_BRIDGE->{int count=v==V.BRIDGE_THREE?3:2;for(int j=0;j<count;j++){double z=-.83+((phase*.19+j*.65)%1.65+1.65)%1.65;actor(b,t,side,side*4.10,.21+Math.sin((z+1.0)*Math.PI/2)*.45,z,.65,seed+j,time,Move.GUARD,0);}}
            case SHEEP_MUSIC,CACTUS_GUITAR,DONKEY_GUITAR->{actor(b,t,side,x,.05,-.15,.86,seed,time,Move.GUITAR,0);if(v!=V.SHEEP_MUSIC){double gx=side*3.92;center(b,Mat.BROWN,gx,.75,-.22,.17,.35,.41,0xffffffff);center(b,Mat.OAK,gx,.94,-.03,.12,.48,.13,0xffffffff);center(b,Mat.PAINT,gx-side*.10,.78,-.21,.025,.10,.10,0xff4c3946);center(b,Mat.PAINT,gx-side*.15,.78+Math.sin(phase)*.13,-.24,.13,.18,.13,t.accent);}}
            case TARTAN_ARCH->{for(int j=0;j<3;j++)actor(b,t,side,side*4.13,2.67,-.72+j*.71,.65,seed+j,time,Move.GUARD,0);couple(b,t,side,x,.06,seed+8,time,Move.GUARD);}
            case RIBBON_DANCE->{for(int j=0;j<3;j++)actor(b,t,side,x,.06,-.78+j*.77,.75,seed+j,time,Move.RIBBON,Math.sin(phase+j)*.48);}
            case KITE,PANDA->{couple(b,t,side,x,.05,seed,time,Move.KITE);if(v==V.PANDA){for(int j=0;j<7;j++)center(b,Mat.PAINT,side*(3.97+j*.04),.91+j*.19,-.39+Math.sin(phase)*j*.045,.026,.21,.026,0xfffaf3da);center(b,Mat.PAINT,side*4.23,2.29,-.39+Math.sin(phase)*.32,.50,.50,.07,t.accent);}}
            case FAN_DANCERS->{couple(b,t,side,x,.05,seed,time,Move.FAN);}
            case CAMEL_GENIE->{actor(b,t,side,side*4.09,1.43+Math.sin(phase)*.16,-.18,.65,seed,time,Move.FAN,Math.sin(phase)*.65);}
            case PLATE_DANCE->{couple(b,t,side,x,.06,seed,time,Move.PLATE);}
            case CLIMB_BEARS->{creature(b,Creature.BEAR,side,side*4.28,.8+(1+Math.sin(phase*.55))*.54,.05,.67);}
            case FISH_MERMAID->{actor(b,t,side,x,.16,.0,.90,seed,time,Move.SEATED,Math.sin(phase)*.27);center(b,Mat.PAINT,x+side*.24,.24,0,.52,.19,.36,0xff71c6b3);}
            case FLYING_FISH->{for(int j=0;j<3;j++)creature(b,Creature.FISH,side,side*4.13,.47+Math.sin(phase+j)*.38,-.80+j*.79,.76);}
            case DUCK_SPIN->{double a=phase;creature(b,Creature.DUCK,side,side*(4.10+.42*Math.cos(a)),.30,Math.sin(a)*.60,.84);}
            case HIGH_CANOE->{actor(b,t,side,side*4.14,2.78,-.41,.53,seed,time,Move.SEATED,0);actor(b,t,side,side*4.14,2.78,.42,.53,seed+7,time,Move.SEATED,0);}
            case DONKEY_FIRE->{actor(b,t,side,x,.06,.55,.87,seed,time,Move.IDLE,Math.sin(phase)*.20);}
            case HILLSIDE->{for(int j=0;j<3;j++)actor(b,t,side,side*4.15,.31+j*.24,-.75+j*.71,.68,seed+j,time,Move.DANCE,0);}
            case WESTERN_CARTS,TAXI,TWO_BOAT->{for(int j=0;j<2;j++)actor(b,t,side,side*4.1,v==V.TAXI?.62:.50,-.44+j*.85,.57,seed+j,time,Move.SEATED,0);}
            case WINDMILL,FINALE_WINDMILL->{double a=phase*.44;for(int j=0;j<4;j++)for(int k=1;k<=5;k++){double angle=a+j*Math.PI/2;center(b,Mat.BIRCH,side*4.15,2.10+Math.sin(angle)*k*.17,-.53+Math.cos(angle)*k*.17,.19,.15,.15,0xffffffff);}}
            case CAROUSEL->{for(int j=0;j<4;j++){double a=phase*.47+j*Math.PI/2,xx=side*4.13+Math.cos(a)*.47,zz=Math.sin(a)*.87,yy=.20+Math.sin(a*2)*.18;
                creature(b,Creature.HORSE,side,xx,yy,zz,.48);center(b,Mat.GOLD,xx,(2.85+yy)/2,zz,.045,2.85-yy,.045,0xffffffff);actor(b,t,side,xx,yy+.43,zz,.41,seed+j,time,Move.SEATED,a*.35);}}
            case FERRIS->wheel(b,t,side,seed,time);
            case ROCKING_BOAT->{double zz=Math.sin(phase*.53)*.30,yy=.19+Math.abs(Math.sin(phase*.53))*.18;miniBoat(b,side*4.10,yy,zz,.96,0xffecc48a);for(int j=0;j<2;j++)actor(b,t,side,side*4.10,yy+.18,zz-.44+j*.88,.60,seed+j,time,Move.SEATED,Math.sin(phase)*.08);}
            case WHITE_STEAMER->{for(int j=0;j<3;j++)actor(b,t,side,side*4.13,1.43,-.68+j*.66,.52,seed+j,time,Move.DANCE,0);double a=phase*.45;for(int j=0;j<12;j++){double q=a+j*Math.PI/6;center(b,Mat.GOLD,side*3.39,.62+Math.sin(q)*.49,Math.cos(q)*.49,.10,.13,.13,0xffffffff);}}
            case FINALE_CASTLE->{for(int j=0;j<3;j++)actor(b,t,side,side*4.15,1.83,-.71+j*.71,.58,seed+j,time,Move.DANCE,0);}
            case BALLOONS->{actor(b,t,side,side*4.16,2.16,-.70,.43,seed,time,Move.SEATED,0);}
            case PLANTS,FAREWELL,WELCOME->{if(index%2==0)couple(b,t,side,x,.05,seed,time,Move.IDLE);}
            default->{actor(b,t,side,x,.04,.58,.75,seed,time,Move.IDLE,Math.sin(phase)*.2);}
        }
    }
    private static void submit(LevelRenderContext ctx,PoseStack stack,List<Box> boxes){
        if(boxes.isEmpty())return;EnumMap<Mat,List<Box>> batches=new EnumMap<>(Mat.class);
        Set<SmallWorldDolls.Pose> detachedHeads=Collections.newSetFromMap(new IdentityHashMap<>());
        for(Box b:boxes){var nativeDoll=session==null||b.doll==null?null:session.nativeDolls.get(b.doll);
            if(nativeDoll!=null&&(b.part==1||b.part==2&&nativeDoll))continue;
            if(b.part==2&&b.doll!=null){
                ItemStack head=SmallWorldDolls.headStack(b.doll.role());
                if(!head.isEmpty()){
                    if(detachedHeads.contains(b.doll))continue;
                    if(submitDistantHead(ctx,stack,b.doll,head)){detachedHeads.add(b.doll);continue;}
                }
            }
            if(b.model==null)batches.computeIfAbsent(b.mat,m->new ArrayList<>()).add(b);else submitProp(ctx,stack,b);
        }
        batches.forEach((material,batch)->ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entitySolid(material.texture),(pose,out)->{for(Box b:batch)cube(out,pose,b);}));
    }
    private static boolean submitDistantHead(LevelRenderContext ctx,PoseStack stack,SmallWorldDolls.Pose doll,ItemStack head){
        var c=mc();if(c.level==null)return false;
        try{
            var state=new ItemStackRenderState();c.getItemModelResolver().updateForTopItem(state,head,ItemDisplayContext.FIXED,c.level,null,0);
            stack.pushPose();try{stack.translate(doll.x(),doll.y()+(.85+doll.nod()-(doll.seated()?.23:0))*doll.scale(),doll.z());stack.mulPose(Axis.YP.rotationDegrees((float)(180-Math.toDegrees(doll.angle()))));float scale=(float)(.65*doll.scale());stack.scale(scale,scale,scale);state.submit(stack,ctx.submitNodeCollector(),LIGHT,OverlayTexture.NO_OVERLAY,0);}finally{stack.popPose();}return true;
        }catch(RuntimeException ignored){return false;}
    }
    private static void submitProp(LevelRenderContext ctx,PoseStack stack,Box b){
        var c=mc();if(c.level==null)return;
        try{
            ItemStack item=new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath("minecraft",b.model)));
            if(item.isEmpty())return;
            var state=new ItemStackRenderState();c.getItemModelResolver().updateForTopItem(state,item,ItemDisplayContext.FIXED,c.level,null,0);
            stack.pushPose();try{stack.translate(b.x,b.y,b.z);stack.mulPose(Axis.YP.rotationDegrees(180));stack.scale((float)b.w,(float)b.w,(float)b.w);state.submit(stack,ctx.submitNodeCollector(),LIGHT,OverlayTexture.NO_OVERLAY,0);}finally{stack.popPose();}
        }catch(RuntimeException ignored){}
    }
    private static int shade(int c,double f){return (c&0xff000000)|(int)(((c>>>16)&255)*f)<<16|(int)(((c>>>8)&255)*f)<<8|(int)((c&255)*f);}
    private static Vec3 v(double x,double y,double z){return new Vec3(x,y,z);}
    private static void cube(VertexConsumer out,PoseStack.Pose p,Box b){
        double x=b.x,y=b.y,z=b.z,X=x+b.w,Y=y+b.h,Z=z+b.d;int c=b.color;boolean tile=b.mat!=Mat.PAINT;
        surface(out,p,v(x,y,Z),v(X,y,Z),v(X,Y,Z),v(x,Y,Z),shade(c,.87),tile);
        surface(out,p,v(X,y,z),v(x,y,z),v(x,Y,z),v(X,Y,z),shade(c,.96),tile);
        surface(out,p,v(x,y,z),v(x,y,Z),v(x,Y,Z),v(x,Y,z),shade(c,.80),tile);
        surface(out,p,v(X,y,Z),v(X,y,z),v(X,Y,z),v(X,Y,Z),shade(c,.78),tile);
        surface(out,p,v(x,Y,Z),v(X,Y,Z),v(X,Y,z),v(x,Y,z),c,tile);
        surface(out,p,v(x,y,z),v(X,y,z),v(X,y,Z),v(x,y,Z),shade(c,.65),tile);
    }
    private static Vec3 lerp(Vec3 a,Vec3 b,Vec3 c,Vec3 d,double u,double v){return a.scale((1-u)*(1-v)).add(b.scale(u*(1-v))).add(c.scale(u*v)).add(d.scale((1-u)*v));}
    private static void surface(VertexConsumer out,PoseStack.Pose p,Vec3 a,Vec3 b,Vec3 c,Vec3 d,int color,boolean repeat){surface(out,p,a,b,c,d,color,repeat,0,0,0);}
    private static void surface(VertexConsumer out,PoseStack.Pose p,Vec3 a,Vec3 b,Vec3 c,Vec3 d,int color,boolean repeat,double ox,double oy,double oz){
        double ux=b.x-a.x,uy=b.y-a.y,uz=b.z-a.z,vx=d.x-a.x,vy=d.y-a.y,vz=d.z-a.z,w=Math.sqrt(ux*ux+uy*uy+uz*uz),h=Math.sqrt(vx*vx+vy*vy+vz*vz);
        if(w<1e-6||h<1e-6)return;double nx=uy*vz-uz*vy,ny=uz*vx-ux*vz,nz=ux*vy-uy*vx,n=Math.sqrt(nx*nx+ny*ny+nz*nz);if(n<1e-9)return;
        float normalX=(float)(nx/n),normalY=(float)(ny/n),normalZ=(float)(nz/n);
        int u=repeat?Math.max(1,Math.min(12,(int)Math.ceil(w))):1,v=repeat?Math.max(1,Math.min(12,(int)Math.ceil(h))):1;
        float uw=(float)Math.min(1,w/u),vh=(float)Math.min(1,h/v);
        // No temporary Vec3 products per tessellated vertex; large authored
        // scenes kept at their original world positions and texture tiling.
        for(int row=0;row<v;row++)for(int col=0;col<u;col++){
            double u0=col/(double)u,u1=(col+1)/(double)u,v0=row/(double)v,v1=(row+1)/(double)v;
            vertexAt(out,p,a,b,c,d,u0,v0,ox,oy,oz,0,vh,normalX,normalY,normalZ,color);
            vertexAt(out,p,a,b,c,d,u1,v0,ox,oy,oz,uw,vh,normalX,normalY,normalZ,color);
            vertexAt(out,p,a,b,c,d,u1,v1,ox,oy,oz,uw,0,normalX,normalY,normalZ,color);
            vertexAt(out,p,a,b,c,d,u0,v1,ox,oy,oz,0,0,normalX,normalY,normalZ,color);
        }
    }
    private static void vertexAt(VertexConsumer o,PoseStack.Pose p,Vec3 a,Vec3 b,Vec3 c,Vec3 d,double u,double v,double ox,double oy,double oz,float tu,float tv,float nx,float ny,float nz,int color){
        double A=(1-u)*(1-v),B=u*(1-v),C=u*v,D=(1-u)*v;
        o.addVertex(p,(float)(a.x*A+b.x*B+c.x*C+d.x*D-ox),(float)(a.y*A+b.y*B+c.y*C+d.y*D-oy),(float)(a.z*A+b.z*B+c.z*C+d.z*D-oz)).setColor(color).setUv(tu,tv).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LIGHT).setNormal(p,nx,ny,nz);
    }
}
