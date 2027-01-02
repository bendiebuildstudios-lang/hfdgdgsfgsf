package uk.bendiebuildstudios.partygames;

import com.google.gson.*;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.math.Axis;
import java.nio.file.*;
import java.util.*;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.BlockHitResult;

/** Named, client-only Hangman set pieces. The ordinary Hangman GUI still owns all letter guesses. */
public final class PartyHangmanDisplay {
    private static final Path FILE=FabricLoader.getInstance().getConfigDir().resolve("party-hangman-displays.json");
    private static final Identifier STONE=Identifier.fromNamespaceAndPath("minecraft","textures/block/smooth_stone.png");
    private static final Identifier OAK=Identifier.fromNamespaceAndPath("minecraft","textures/block/oak_planks.png");
    private static final Identifier STEVE=Identifier.fromNamespaceAndPath("minecraft","textures/entity/player/wide/steve.png");
    private static final Identifier WHITE=Identifier.fromNamespaceAndPath("minecraft","textures/block/white_wool.png");
    private static final int FULL_BRIGHT=15728880,MAX_SAVED=64;
    private static final long KEEPALIVE=2000,EXPIRE=7000;
    private record Placement(String name,int x,int y,int z,double surface,int rotation,String warp){}
    private static final Map<String,LinkedHashMap<String,Placement>> saved=new LinkedHashMap<>();
    private static final Map<String,String> selected=new LinkedHashMap<>();
    private static boolean loaded;
    private static Placement preview,remote;
    private static Object previewLevel,victoryLevel;
    private static net.minecraft.world.phys.Vec3 victoryAnchor;
    private static long previewUntil,remoteAt,lastPublish,remoteSequence,sequence;
    private static int previewMisses=6;
    private static String remoteScope="",publishScope="";
    private PartyHangmanDisplay(){}
    private static String dimension(){var mc=Minecraft.getInstance();return mc.level==null?"":mc.level.dimension().toString();}
    private static String scope(){return PartyGamesRelayClient.lobbyCode()+"|"+PartyHangman.matchId()+"|"+dimension();}
    private static boolean validName(String name){return name!=null&&name.matches("[A-Za-z0-9_-]{1,32}");}
    private static boolean validWarp(String name){return name!=null&&name.matches("[A-Za-z0-9_-]{1,40}");}
    private static String key(String name){return name.toLowerCase(Locale.ROOT);}
    private static JsonObject encode(Placement p){
        var q=new JsonObject();q.addProperty("name",p.name());q.addProperty("x",p.x());q.addProperty("y",p.y());q.addProperty("z",p.z());
        q.addProperty("surface",p.surface());q.addProperty("rotation",p.rotation());q.addProperty("warp",p.warp());return q;
    }
    private static Placement decode(JsonObject q){
        String name=q.get("name").getAsString();int x=q.get("x").getAsInt(),y=q.get("y").getAsInt(),z=q.get("z").getAsInt(),rot=q.get("rotation").getAsInt();
        double surface=q.get("surface").getAsDouble();String warp=q.has("warp")?q.get("warp").getAsString():"";
        if(!validName(name)||Math.abs((long)x)>29999998||Math.abs((long)z)>29999998||y< -2048||y>2048||
            rot<0||rot>3||!Double.isFinite(surface)||surface<y||surface>y+1.001||(!warp.isBlank()&&!validWarp(warp)))throw new IllegalArgumentException("Invalid display");
        return new Placement(name,x,y,z,surface,rot,warp);
    }
    private static void load(){
        if(loaded)return;loaded=true;
        try{
            if(!Files.isRegularFile(FILE))return;
            var root=JsonParser.parseString(Files.readString(FILE)).getAsJsonObject();
            var maps=root.getAsJsonObject("dimensions");
            if(maps!=null)for(var e:maps.entrySet()){
                if(e.getKey().length()>300||saved.size()>=32)continue;
                var d=e.getValue().getAsJsonObject();var map=new LinkedHashMap<String,Placement>();
                if(d.has("displays"))for(var item:d.getAsJsonArray("displays")){
                    if(map.size()>=MAX_SAVED)break;
                    try{var p=decode(item.getAsJsonObject());map.put(key(p.name()),p);}catch(RuntimeException ignored){}
                }
                saved.put(e.getKey(),map);
                String active=d.has("selected")?d.get("selected").getAsString():"";
                if(map.containsKey(active))selected.put(e.getKey(),active);
            }
        }catch(Exception ignored){}
    }
    private static void write()throws Exception{
        var root=new JsonObject();var maps=new JsonObject();
        for(var e:saved.entrySet()){
            var d=new JsonObject();var list=new JsonArray();for(var p:e.getValue().values())list.add(encode(p));
            d.add("displays",list);d.addProperty("selected",selected.getOrDefault(e.getKey(),""));maps.add(e.getKey(),d);
        }
        root.add("dimensions",maps);var tmp=FILE.resolveSibling(FILE.getFileName()+".tmp");
        Files.createDirectories(FILE.getParent());Files.writeString(tmp,root.toString());
        try{Files.move(tmp,FILE,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}
        catch(AtomicMoveNotSupportedException ex){Files.move(tmp,FILE,StandardCopyOption.REPLACE_EXISTING);}
    }
    private static Map<String,Placement> displays(){
        load();return saved.getOrDefault(dimension(),new LinkedHashMap<>());
    }
    private static Placement local(){
        load();String d=dimension();return displays().get(selected.getOrDefault(d,""));
    }
    private static synchronized List<String> names(){return displays().values().stream().map(Placement::name).toList();}
    private static int feedback(FabricClientCommandSource s,String message,boolean ok){
        s.sendFeedback(Component.literal((ok?"§a":"§c")+message));return ok?1:0;
    }
    private static Placement looked(String name){
        var c=Minecraft.getInstance();
        if(c.level==null||c.player==null||!(c.hitResult instanceof BlockHitResult hit)||hit.getDirection()!=Direction.UP)return null;
        var p=hit.getBlockPos();
        // +Z is the model's front. Face it toward the player who is looking at the floor from the front.
        int rot=Math.floorMod(Math.round((180f-c.player.getYRot())/90f),4);
        return new Placement(name,p.getX(),p.getY(),p.getZ(),Math.max(p.getY(),Math.min(p.getY()+1,hit.getLocation().y)),rot,"");
    }
    private static synchronized int set(String name,FabricClientCommandSource s){
        if(!validName(name))return feedback(s,"Choose a short display name (letters, digits, _ or -).",false);
        Placement p=looked(name);if(p==null)return feedback(s,"Look at the TOP of the floor block at the front-centre of the display, then face it.",false);
        load();String d=dimension();var map=saved.computeIfAbsent(d,k->new LinkedHashMap<>());
        String k=key(name);if(!map.containsKey(k)&&map.size()>=MAX_SAVED)return feedback(s,"Maximum 64 named displays in this dimension.",false);
        var old=map.get(k);if(old!=null)p=new Placement(p.name(),p.x(),p.y(),p.z(),p.surface(),p.rotation(),old.warp());map.put(k,p);String oldSelected=selected.put(d,k);
        try{write();}
        catch(Exception ex){if(old==null)map.remove(k);else map.put(k,old);if(oldSelected==null)selected.remove(d);else selected.put(d,oldSelected);return feedback(s,"Could not save the Hangman display.",false);}
        if(!PartyHangman.hasMatch()){preview=p;previewLevel=Minecraft.getInstance().level;previewMisses=0;previewUntil=System.currentTimeMillis()+60_000;}
        lastPublish=0;return feedback(s,"Saved and selected '"+name+"'. Preview with /amap hangmandisplay preview "+name+"; assign its warp with /amap hangmandisplay warp "+name+" <warp-name>.",true);
    }
    private static synchronized int select(String name,FabricClientCommandSource s){
        String d=dimension();var p=displays().get(key(name));if(p==null)return feedback(s,"Unknown display in this dimension.",false);
        String old=selected.put(d,key(name));
        try{write();}catch(Exception ex){if(old==null)selected.remove(d);else selected.put(d,old);return feedback(s,"Could not save selection.",false);}
        lastPublish=0;return feedback(s,"Selected Hangman display '"+p.name()+"'.",true);
    }
    private static synchronized int remove(String name,FabricClientCommandSource s){
        String d=dimension(),k=key(name);var map=displays();var p=map.remove(k);
        if(p==null)return feedback(s,"Unknown display in this dimension.",false);
        String old=selected.get(d);if(k.equals(old))selected.remove(d);
        try{write();}catch(Exception ex){map.put(k,p);if(old!=null)selected.put(d,old);return feedback(s,"Could not remove display.",false);}
        if(preview!=null&&preview.equals(p))cancelPreview();lastPublish=0;return feedback(s,"Removed Hangman display '"+p.name()+"'.",true);
    }
    private static synchronized int setWarp(String name,String warp,FabricClientCommandSource s){
        if(!validWarp(warp))return feedback(s,"Warp name must contain only letters, digits, _ or - (1–40 characters).",false);
        String k=key(name);var map=displays();var old=map.get(k);if(old==null)return feedback(s,"Unknown display in this dimension.",false);
        var placement=new Placement(old.name(),old.x(),old.y(),old.z(),old.surface(),old.rotation(),warp);map.put(k,placement);
        try{write();}catch(Exception ex){map.put(k,old);return feedback(s,"Could not save the warp.",false);}
        lastPublish=0;return feedback(s,"Saved /warp "+warp+" for Hangman display '"+old.name()+"'. Use /amap hangmandisplay goto "+old.name()+".",true);
    }
    private static synchronized int go(String name,FabricClientCommandSource s){
        var placement=displays().get(key(name));
        if(placement==null&&remote!=null&&remoteScope.equals(scope())&&System.currentTimeMillis()-remoteAt<=EXPIRE&&key(remote.name()).equals(key(name)))placement=remote;
        if(placement==null||!validWarp(placement.warp()))return feedback(s,"No warp assigned to that display. Use /amap hangmandisplay warp "+name+" <warp-name>.",false);
        var player=Minecraft.getInstance().player;if(player==null||player.connection==null)return feedback(s,"Join the server first.",false);
        player.connection.sendCommand("warp "+placement.warp());return feedback(s,"Requested /warp "+placement.warp()+" for "+placement.name()+".",true);
    }
    private static synchronized int preview(String name,int misses,FabricClientCommandSource s){
        var p=displays().get(key(name));if(p==null||Minecraft.getInstance().level==null)return feedback(s,"Unknown display in this dimension.",false);
        preview=p;previewLevel=Minecraft.getInstance().level;previewMisses=Math.max(0,Math.min(6,misses));previewUntil=System.currentTimeMillis()+60000;
        return feedback(s,"Previewing '"+p.name()+"' with "+previewMisses+" Steve pieces for one minute.",true);
    }
    private static synchronized void cancelPreview(){preview=null;previewUntil=0;previewLevel=null;}
    static synchronized void roundChanged(){cancelPreview();remote=null;remoteScope="";remoteSequence=remoteAt=0;lastPublish=0;victoryAnchor=null;victoryLevel=null;}
    static synchronized void celebrateAtPlayer(){
        var c=Minecraft.getInstance();if(c.player==null||c.level==null)return;var f=c.player.getLookAngle();
        double len=Math.hypot(f.x,f.z);double dx=len<1e-6?0:f.x/len*5,dz=len<1e-6?5:f.z/len*5;
        victoryAnchor=c.player.position().add(dx,3.1,dz);victoryLevel=c.level;
    }
    private static boolean victoryVisible(){return victoryAnchor!=null&&victoryLevel==Minecraft.getInstance().level&&PartyHangman.displayPhase()==1&&PartyHangman.resultAge()<2400;}
    private static synchronized int list(FabricClientCommandSource s){
        load();String active=selected.getOrDefault(dimension(),"");var labels=new ArrayList<String>();
        for(var p:displays().values())labels.add((key(p.name()).equals(active)?"✓ ":"")+p.name()+(p.warp().isBlank()?" (no warp)":" → "+p.warp()));
        return feedback(s,labels.isEmpty()?"No saved Hangman displays in this dimension.":"Hangman displays: "+String.join(", ",labels),true);
    }
    private static int help(FabricClientCommandSource s){
        return feedback(s,"Look at front-centre floor: /amap hangmandisplay set <name> • use <name> • preview <name> [0-6] • preview stop • remove <name> • warp <name> <warp-name> • goto <name> • list. Virtual display only; right-click the display or use /hangman. During a round, press T or right-click the set to click the on-screen letters.",true);
    }
    public static LiteralArgumentBuilder<FabricClientCommandSource> commands(){
        return ClientCommands.literal("hangmandisplay").executes(c->help(c.getSource()))
            .then(ClientCommands.literal("guide").executes(c->help(c.getSource())))
            .then(ClientCommands.literal("set").then(ClientCommands.argument("name",StringArgumentType.word()).executes(c->set(StringArgumentType.getString(c,"name"),c.getSource()))))
            .then(ClientCommands.literal("use").then(ClientCommands.argument("name",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(names(),b)).executes(c->select(StringArgumentType.getString(c,"name"),c.getSource()))))
            .then(ClientCommands.literal("list").executes(c->list(c.getSource())))
            .then(ClientCommands.literal("warp").then(ClientCommands.argument("name",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(names(),b))
                .then(ClientCommands.argument("warp",StringArgumentType.word()).executes(c->setWarp(StringArgumentType.getString(c,"name"),StringArgumentType.getString(c,"warp"),c.getSource())))))
            .then(ClientCommands.literal("goto").then(ClientCommands.argument("name",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(names(),b)).executes(c->go(StringArgumentType.getString(c,"name"),c.getSource()))))
            .then(ClientCommands.literal("remove").then(ClientCommands.argument("name",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(names(),b)).executes(c->remove(StringArgumentType.getString(c,"name"),c.getSource()))))
            .then(ClientCommands.literal("preview")
                .then(ClientCommands.literal("stop").executes(c->{cancelPreview();return feedback(c.getSource(),"Preview stopped.",true);}))
                .then(ClientCommands.argument("name",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(names(),b))
                    .executes(c->preview(StringArgumentType.getString(c,"name"),6,c.getSource()))
                    .then(ClientCommands.argument("pieces",IntegerArgumentType.integer(0,6)).executes(c->preview(StringArgumentType.getString(c,"name"),IntegerArgumentType.getInteger(c,"pieces"),c.getSource())))));
    }
    private static boolean previewing(){
        var c=Minecraft.getInstance();if(preview!=null&&(c.level==null||previewLevel!=c.level||System.currentTimeMillis()>previewUntil))cancelPreview();
        return preview!=null;
    }
    private static Placement activePlacement(){
        if(Minecraft.getInstance().level==null)return null;
        if(previewing())return preview;
        if(!PartyHangman.hasMatch())return null;
        if(!PartyHangman.multiplayer()||PartyHangman.isAuthoritative())return local();
        return remote!=null&&remoteScope.equals(scope())&&System.currentTimeMillis()-remoteAt<=EXPIRE?remote:null;
    }
    public static synchronized boolean visible(){return activePlacement()!=null||victoryVisible();}
    /** Show a compact keyboard only around the active world display, not previews or ordinary solo menus. */
    static synchronized boolean keyboardNearby(){
        if(!PartyHangman.active()||previewing())return false;
        var c=Minecraft.getInstance();if(c.player==null||c.level==null)return false;
        var p=activePlacement();
        return p!=null&&c.player.distanceToSqr(p.x()+.5,p.surface()+2,p.z()+.5)<=1024;
    }
    /** Right-click the actual virtual set piece to release the cursor for its keyboard. */
    public static synchronized boolean interact(){
        var c=Minecraft.getInstance();if(c.player==null||c.level==null||c.gui.screen()!=null||WorldGameExclusivity.active())return false;
        var p=activePlacement();if(p==null)return false;
        var eye=c.player.getEyePosition(1f);var ray=c.player.getLookAngle();
        double reach=Math.min(6.0,c.player.blockInteractionRange());
        if(c.hitResult!=null&&c.hitResult.getType()!=net.minecraft.world.phys.HitResult.Type.MISS)
            reach=Math.min(reach,eye.distanceTo(c.hitResult.getLocation())+.035);
        int misses=previewing()?previewMisses:PartyHangman.displayWrong();
        double contact=HangmanSessionPolicy.displayHit(p.x(),p.surface(),p.z(),p.rotation(),misses,eye.x,eye.y,eye.z,ray.x,ray.y,ray.z,reach);
        if(!Double.isFinite(contact))return false;
        PartyHangman.openWorld();return true;
    }
    public static synchronized void tick(){
        previewing();
        String current=scope();
        if(!current.equals(remoteScope)){remote=null;remoteScope=current;remoteSequence=0;remoteAt=0;}
        if(!current.equals(publishScope)){publishScope=current;sequence=0;lastPublish=0;}
        if(!PartyHangman.hasMatch()||!PartyHangman.multiplayer()||!PartyHangman.isAuthoritative()||
            !PartyGamesRelayClient.hasPartyMembership()||Minecraft.getInstance().level==null)return;
        long now=System.currentTimeMillis();if(now-lastPublish<KEEPALIVE)return;lastPublish=now;
        var p=local();var q=new JsonObject();q.addProperty("room",PartyGamesRelayClient.lobbyCode());q.addProperty("round",PartyHangman.matchId());
        q.addProperty("dimension",dimension());q.addProperty("seq",++sequence);q.addProperty("enabled",p!=null);
        if(p!=null)q.add("placement",encode(p));
        PartyGamesRelayClient.sendWordGameEvent("hangman_display",q);
    }
    public static synchronized void receive(String actor,JsonObject q){
        if(q==null||!PartyGamesRelayClient.hasPartyMembership()||PartyGamesRelayClient.isHost()||!PartyHangman.multiplayer()||
            !PartyGamesRelayClient.players().stream().anyMatch(p->p.id().equals(actor)&&p.host()))return;
        try{
            if(!PartyGamesRelayClient.lobbyCode().equals(q.get("room").getAsString())||!PartyHangman.matchId().equals(q.get("round").getAsString())||
                !dimension().equals(q.get("dimension").getAsString()))return;
            String current=scope();if(!current.equals(remoteScope)){remote=null;remoteScope=current;remoteSequence=0;}
            long seq=q.get("seq").getAsLong();if(seq<=remoteSequence)return;
            Placement p=q.get("enabled").getAsBoolean()?decode(q.getAsJsonObject("placement")):null;
            remote=p;remoteAt=System.currentTimeMillis();remoteSequence=seq;
        }catch(RuntimeException ignored){}
    }
    public static synchronized void render(LevelRenderContext ctx,PoseStack stack){
        var p=activePlacement();if(p==null){if(victoryVisible()){
            var anchor=victoryAnchor;long age=PartyHangman.resultAge();stack.pushPose();try{stack.translate(anchor.x,anchor.y,anchor.z);fireworks(ctx,stack,age,0);}finally{stack.popPose();}
        }return;}
        var client=Minecraft.getInstance();
        if(client.player==null||client.player.distanceToSqr(p.x()+.5,p.surface(),p.z()+.5)>4096)return;
        int misses=previewing()?previewMisses:Math.max(0,Math.min(6,PartyHangman.displayWrong()));
        stack.pushPose();
        try{
            stack.translate(p.x()+.5,p.surface()+.018,p.z()+.5);stack.mulPose(Axis.YP.rotationDegrees(p.rotation()*90f));
            // 3×2 slab base; the front-centre floor cell is the saved command anchor.
            ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entitySolid(STONE),(pose,out)->{
                for(int x=0;x<3;x++)for(int z=0;z<2;z++)
                    box(out,pose,-1.5f+x+.012f,0,-1.5f+z+.012f,-.5f+x-.012f,.5f,-.5f+z-.012f,-1);
            });
            ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entitySolid(OAK),(pose,out)->{
                // Four full fence-post segments above the slab, with the horizontal top arm.
                for(int i=0;i<4;i++)box(out,pose,-1.12f,.5f+i,-.96f,-.88f,1.5f+i,-.72f,-1);
                box(out,pose,-1.12f,4.26f,-.96f,.88f,4.50f,-.72f,-1);
                box(out,pose,-.96f,4.04f,-.94f,-.72f,4.31f,-.74f,-1);
            });
            if(misses>0){
                boolean vanilla=client.getResourceManager().getResource(STEVE).isPresent();
                ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entitySolid(vanilla?STEVE:WHITE),(pose,out)->figure(out,pose,misses,vanilla));
            }
            long age=PartyHangman.resultAge();
            if(!previewing()&&PartyHangman.displayPhase()==1&&age<2400)fireworks(ctx,stack,age,4.35f);
        }finally{stack.popPose();}
        if(!previewing()&&PartyHangman.hasMatch())wordDisplay(ctx,stack,p);
    }
    /** Purely visual, fixed-position rising sparks followed by three colored bursts. */
    private static void fireworks(LevelRenderContext ctx,PoseStack stack,long age,float base){
        ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entitySolid(WHITE),(pose,out)->{
            int[] colors={0xffffd84d,0xff56e0c4,0xffff7899,0xffb990ff,0xfff4f9ff};
            for(int b=0;b<3;b++){
                long at=age-b*220L;if(at<0||at>1950)continue;float cx=(b-1)*1.45f,cz=.3f+(b%2)*.65f;
                if(at<450){float yy=base+1.5f*at/450f;for(int i=0;i<6;i++){float y=yy-i*.105f;float q=.032f;box(out,pose,cx-q,y-q,cz-q,cx+q,y+q,cz+q,colors[(i+b)%colors.length]);}continue;}
                double t=(at-450)/1000.0,fade=1-t/1.5;if(fade<=0)continue;
                for(int i=0;i<28;i++){
                    double a=i*2.399963,up=-.85+1.7*(i+.5)/28,flat=Math.sqrt(1-up*up),v=.9+(i%5)*.20;
                    float xx=cx+(float)(Math.cos(a)*flat*v*t),zz=cz+(float)(Math.sin(a)*flat*v*t),yy=base+1.5f+(float)(up*v*t-.48*t*t);
                    float q=(float)(.048*fade);box(out,pose,xx-q,yy-q,zz-q,xx+q,yy+q,zz+q,colors[(i+b)%colors.length]);
                }
            }
        });
    }
    /** Native text submit uses the exact camera snapshot, only revealed dashes/letters and public hint. */
    private static void wordDisplay(LevelRenderContext ctx,PoseStack stack,Placement p){
        var state=ctx.levelState().cameraRenderState;if(state==null||state.pos==null)return;
        var font=Minecraft.getInstance().font;
        String word=PartyHangman.displayMask(),hint=PartyHangman.displayCategory(),turn=PartyHangman.displayTurn();
        if(word.isBlank())return;
        double x=p.x()+.5,y=p.surface()+5.12,z=p.z()+.5;
        double dx=state.pos.x-x,dy=state.pos.y-y,dz=state.pos.z-z;
        float scale=Math.max(.018f,Math.min(.04f,3.25f/Math.max(1,font.width(word))));
        stack.pushPose();try{
            stack.translate(x,y,z);stack.mulPose(Axis.YP.rotationDegrees((float)Math.toDegrees(Math.atan2(dx,dz))));
            stack.mulPose(Axis.XP.rotationDegrees((float)-Math.toDegrees(Math.atan2(dy,Math.hypot(dx,dz)))));stack.scale(scale,-scale,scale);
            int color=PartyHangman.displayPhase()==1?0xff68e2c3:PartyHangman.displayPhase()==2?0xffff8d9e:0xfff4f9ff;
            submitLabel(ctx,stack,font,word,-13,color);
            submitLabel(ctx,stack,font,"THEME: "+hint,0,0xffffd84d);
            submitLabel(ctx,stack,font,turn,12,0xff68e2c3);
        }finally{stack.popPose();}
    }
    private static void submitLabel(LevelRenderContext ctx,PoseStack stack,net.minecraft.client.gui.Font font,String text,int y,int color){
        ctx.submitNodeCollector().submitText(stack,-font.width(text)/2f,y,Component.literal(text).getVisualOrderText(),true,
            net.minecraft.client.gui.Font.DisplayMode.NORMAL,FULL_BRIGHT,color,0x780e1524,0);
    }
    /** Six blocky, intact toy pieces; no wounds, rope, effects, or in-world entity. */
    private static void figure(VertexConsumer out,PoseStack.Pose p,int m,boolean skin){
        // Center at x=.68, z=-.84. The cuboids have the classic wide Steve proportions and atlas UVs.
        if(m>=1)part(out,p,.38f,3.28f,-1.14f,.98f,skin?3.88f:3.72f,-.54f,0,0,8,8,8,0xffb98560,skin);
        if(m>=2)part(out,p,.38f,2.38f,-.99f,.98f,3.28f,-.69f,16,16,8,12,4,0xff2499a0,skin);
        if(m>=3)part(out,p,.08f,2.38f,-.99f,.38f,skin?3.28f:3.02f,-.69f,40,16,4,12,4,0xffb98560,skin);
        if(m>=4)part(out,p,.98f,2.38f,-.99f,1.28f,skin?3.28f:3.02f,-.69f,32,48,4,12,4,0xffb98560,skin);
        if(m>=5)part(out,p,.38f,1.48f,-.99f,.68f,2.38f,-.69f,0,16,4,12,4,0xff373b9b,skin);
        if(m>=6)part(out,p,.68f,1.48f,-.99f,.98f,2.38f,-.69f,16,48,4,12,4,0xff373b9b,skin);
        if(!skin&&m>=1){
            // Recognisable Steve fallback when a pack removes the built-in skin atlas.
            box(out,p,.38f,3.72f,-1.14f,.98f,3.88f,-.54f,0xff4d3325);
            box(out,p,.46f,3.50f,-.54f,.57f,3.57f,-.532f,0xff3d51a8);
            box(out,p,.79f,3.50f,-.54f,.90f,3.57f,-.532f,0xff3d51a8);
            box(out,p,.59f,3.39f,-.54f,.77f,3.43f,-.532f,0xff6c4031);
        }
        if(!skin&&m>=3)box(out,p,.08f,3.02f,-.99f,.38f,3.28f,-.69f,0xff2499a0);
        if(!skin&&m>=4)box(out,p,.98f,3.02f,-.99f,1.28f,3.28f,-.69f,0xff2499a0);
    }
    private static void part(VertexConsumer o,PoseStack.Pose p,float a,float b,float c,float d,float e,float f,int u,int v,int w,int h,int depth,int color,boolean skin){
        if(!skin){box(o,p,a,b,c,d,e,f,color);return;}
        atlas(o,p,a,b,f,d,b,f,d,e,f,a,e,f,0,0,1,u+depth,v+depth,u+depth+w,v+depth+h);
        atlas(o,p,d,b,c,a,b,c,a,e,c,d,e,c,0,0,-1,u+depth+w+depth,v+depth,u+depth+w+depth+w,v+depth+h);
        atlas(o,p,a,b,c,a,b,f,a,e,f,a,e,c,-1,0,0,u,v+depth,u+depth,v+depth+h);
        atlas(o,p,d,b,f,d,b,c,d,e,c,d,e,f,1,0,0,u+depth+w,v+depth,u+depth+w+depth,v+depth+h);
        atlas(o,p,a,e,f,d,e,f,d,e,c,a,e,c,0,1,0,u+depth,v,u+depth+w,v+depth);
        atlas(o,p,a,b,c,d,b,c,d,b,f,a,b,f,0,-1,0,u+depth+w,v,u+depth+w+w,v+depth);
    }
    private static void box(VertexConsumer o,PoseStack.Pose p,float a,float b,float c,float d,float e,float f,int color){
        face(o,p,a,b,f,d,b,f,d,e,f,a,e,f,0,0,1,0,0,1,1,color);
        face(o,p,d,b,c,a,b,c,a,e,c,d,e,c,0,0,-1,0,0,1,1,color);
        face(o,p,a,b,c,a,b,f,a,e,f,a,e,c,-1,0,0,0,0,1,1,color);
        face(o,p,d,b,f,d,b,c,d,e,c,d,e,f,1,0,0,0,0,1,1,color);
        face(o,p,a,e,f,d,e,f,d,e,c,a,e,c,0,1,0,0,0,1,1,color);
        face(o,p,a,b,c,d,b,c,d,b,f,a,b,f,0,-1,0,0,0,1,1,color);
    }
    private static void atlas(VertexConsumer o,PoseStack.Pose p,float x1,float y1,float z1,float x2,float y2,float z2,float x3,float y3,float z3,float x4,float y4,float z4,float nx,float ny,float nz,int u,int v,int u2,int v2){
        face(o,p,x1,y1,z1,x2,y2,z2,x3,y3,z3,x4,y4,z4,nx,ny,nz,u/64f,v/64f,u2/64f,v2/64f,-1);
    }
    private static void face(VertexConsumer o,PoseStack.Pose p,float x1,float y1,float z1,float x2,float y2,float z2,float x3,float y3,float z3,float x4,float y4,float z4,float nx,float ny,float nz,float u,float v,float u2,float v2,int color){
        vertex(o,p,x1,y1,z1,u,v2,nx,ny,nz,color);vertex(o,p,x2,y2,z2,u2,v2,nx,ny,nz,color);
        vertex(o,p,x3,y3,z3,u2,v,nx,ny,nz,color);vertex(o,p,x4,y4,z4,u,v,nx,ny,nz,color);
    }
    private static void vertex(VertexConsumer o,PoseStack.Pose p,float x,float y,float z,float u,float v,float nx,float ny,float nz,int color){
        o.addVertex(p,x,y,z).setColor(color).setUv(u,v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(p,nx,ny,nz);
    }
}
