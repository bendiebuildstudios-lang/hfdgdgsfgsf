package uk.bendiebuildstudios.partygames;

import com.google.gson.*;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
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
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** Physical walking input for the existing host-resolved map vote. No real blocks or movement packets. */
final class PartyWorldVotePads {
    private record Pad(String npc,String game,String map,String scope,double x,double y,double z){}
    private record Layout(String game,String scope,List<Pad> pads){}
    private static final int MAX_PADS=12,LIGHT=15728880;
    private static final Identifier WHITE=Identifier.fromNamespaceAndPath("minecraft","textures/block/white_wool.png");
    private static final Path FILE=FabricLoader.getInstance().getConfigDir().resolve("party-world-vote-pads.json");
    private static final Gson GSON=new Gson();
    private static final Map<String,Pad> SAVED=new LinkedHashMap<>();
    private static boolean loaded,editing;
    private static String preferred="",previewNpc="";
    private static WorldVotePadPolicy.Step step=WorldVotePadPolicy.idle();
    private static Layout pending,active;
    private static Object voteWorld;
    private static String scope(){return Minecraft.getInstance().level==null?"":PartyNightShowSetup.scope();}
    private static String key(String npc,String map,String scope){return scope+"|"+npc+"|"+map.toLowerCase(Locale.ROOT);}
    private static String gameId(PartyMinigameState.Game game){return PartyMinigameMapScreen.mode(game);}
    static PartyMinigameState.Game game(String value){return switch(SharedPartyGame.canonical(value)){case "amongus"->PartyMinigameState.Game.AMONG_US;case "hidenseek"->PartyMinigameState.Game.HIDE_AND_SEEK;case "murdermystery"->PartyMinigameState.Game.MURDER_MYSTERY;case "hotpotato"->PartyMinigameState.Game.HOT_POTATO;default->null;};}
    private static boolean valid(Pad p){return p!=null&&p.npc()!=null&&p.npc().matches("[a-z0-9_]{1,24}")&&p.game()!=null&&game(p.game())!=null&&p.map()!=null&&!p.map().isBlank()&&p.map().length()<=64&&p.scope()!=null&&!p.scope().isBlank()&&p.scope().length()<=512&&Double.isFinite(p.x())&&Double.isFinite(p.y())&&Double.isFinite(p.z())&&Math.abs(p.x())<30_000_000&&Math.abs(p.z())<30_000_000&&Math.abs(p.y())<4096;}
    private static void load(){if(loaded)return;loaded=true;try{if(Files.isRegularFile(FILE)&&Files.size(FILE)<1_000_000)for(var el:JsonParser.parseString(Files.readString(FILE)).getAsJsonArray()){if(SAVED.size()>=1024)break;var p=GSON.fromJson(el,Pad.class);if(valid(p))SAVED.put(key(p.npc(),p.map(),p.scope()),p);}}catch(Exception ignored){}}
    private static boolean save(){Path tmp=null;try{Files.createDirectories(FILE.getParent());tmp=Files.createTempFile(FILE.getParent(),"votepads-",".tmp");Files.writeString(tmp,GSON.toJson(SAVED.values()));try{Files.move(tmp,FILE,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}catch(AtomicMoveNotSupportedException e){Files.move(tmp,FILE,StandardCopyOption.REPLACE_EXISTING);}return true;}catch(Exception e){return false;}finally{if(tmp!=null)try{Files.deleteIfExists(tmp);}catch(Exception ignored){}}}
    static void noteLauncher(String id){preferred=id==null?"":id;}
    static boolean requested(PartyMinigameState.Game game){var a=GameLaunchers.voteAnchor(preferred);return a!=null&&gameId(game).equals(a.game())&&scope().equals(a.scope());}
    private static int say(FabricClientCommandSource s,String text,boolean good){s.sendFeedback(Component.literal((good?"§a":"§e")+text));return good?1:0;}
    private static int set(String npc,String map,FabricClientCommandSource s){load();var mc=Minecraft.getInstance();var a=GameLaunchers.voteAnchor(npc);if(mc.player==null||a==null||!scope().equals(a.scope()))return say(s,"Choose a saved NPC in this world.",false);var game=game(a.game());if(game==null)return say(s,"This NPC does not use the shared minigame map vote.",false);String name=PartyMinigameMapScreen.mapsFor(game).stream().filter(m->m.equalsIgnoreCase(map)).findFirst().orElse(null);if(name==null)return say(s,"Unknown saved map for this NPC game.",false);double x=Math.floor(mc.player.getX())+.5,y=mc.player.getY(),z=Math.floor(mc.player.getZ())+.5;
        if(!mc.player.onGround()||Math.hypot(x-a.x(),z-a.z())>24||Math.abs(y-a.y())>4)return say(s,"Stand on the intended floor or plate within 24 blocks of this NPC.",false);
        var p=new Pad(npc,a.game(),name,a.scope(),x,y,z);String k=key(npc,name,a.scope());if(SAVED.values().stream().anyMatch(q->q.scope().equals(p.scope())&&q.npc().equals(npc)&&!q.map().equalsIgnoreCase(name)&&overlap(p,q)))return say(s,"A different map pad already occupies this position.",false);
        if(!SAVED.containsKey(k)&&SAVED.size()>=1024)return say(s,"Saved pad limit reached.",false);var old=SAVED.put(k,p);if(!save()){if(old==null)SAVED.remove(k);else SAVED.put(k,old);return say(s,"Could not save pad.",false);}previewNpc=npc;editing=true;return say(s,"Saved "+name+" vote pad. No server blocks changed.",true);
    }
    private static int remove(String npc,String map,FabricClientCommandSource s){load();String k=key(npc,map,scope());var p=SAVED.remove(k);if(p==null)return say(s,"No matching local pad.",false);if(!save()){SAVED.put(k,p);return say(s,"Could not save removal.",false);}return say(s,"Removed virtual pad only.",true);}
    static LiteralArgumentBuilder<FabricClientCommandSource> commands(){
        var root=ClientCommands.literal("votepad").requires(s->PartyGamesClient.authorizedDeveloper()).executes(c->say(c.getSource(),"Stand on a pad: /amap npc votepad set <npc> <map>; preview <npc>; remove <npc> <map>; list; stop",true));
        root.then(ClientCommands.literal("set").then(ClientCommands.argument("npc",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(GameLaunchers.voteAnchorIds(),b)).then(ClientCommands.argument("map",StringArgumentType.greedyString()).suggests((c,b)->{var a=GameLaunchers.voteAnchor(StringArgumentType.getString(c,"npc"));var g=a==null?null:game(a.game());return SharedSuggestionProvider.suggest(g==null?List.of():PartyMinigameMapScreen.mapsFor(g),b);}).executes(c->set(StringArgumentType.getString(c,"npc"),StringArgumentType.getString(c,"map"),c.getSource())))));
        root.then(ClientCommands.literal("remove").then(ClientCommands.argument("npc",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(GameLaunchers.voteAnchorIds(),b)).then(ClientCommands.argument("map",StringArgumentType.greedyString()).executes(c->remove(StringArgumentType.getString(c,"npc"),StringArgumentType.getString(c,"map"),c.getSource())))));
        root.then(ClientCommands.literal("preview").then(ClientCommands.argument("npc",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(GameLaunchers.voteAnchorIds(),b)).executes(c->{String id=StringArgumentType.getString(c,"npc");var a=GameLaunchers.voteAnchor(id);if(a==null||!scope().equals(a.scope()))return say(c.getSource(),"No NPC in this world.",false);previewNpc=id;editing=true;return say(c.getSource(),"Preview only; no votes are submitted.",true);})));
        root.then(ClientCommands.literal("list").executes(c->{load();var pads=SAVED.values().stream().filter(p->p.scope().equals(scope())).map(p->p.npc()+": "+p.map()+" @ "+p.x()+","+p.y()+","+p.z()).toList();for(String line:pads)say(c.getSource(),line,true);return say(c.getSource(),pads.size()+" saved pads in this world.",true);}));
        root.then(ClientCommands.literal("stop").executes(c->{editing=false;previewNpc="";return say(c.getSource(),"Pad preview hidden.",true);}));
        return root;
    }
    private static boolean overlap(Pad a,Pad b){return Math.abs(a.x()-b.x())<.95&&Math.abs(a.z()-b.z())<.95&&Math.abs(a.y()-b.y())<.5;}
    private static boolean floor(double x,double y,double z){var mc=Minecraft.getInstance();if(mc.level==null)return false;var below=BlockPos.containing(x,y-.1,z);var feet=BlockPos.containing(x,y+.2,z);return mc.level.hasChunkAt(below)&&mc.level.hasChunkAt(feet)&&!mc.level.getBlockState(below).isAir()&&mc.level.getBlockState(below).getFluidState().isEmpty()&&(below.equals(feet)||mc.level.getBlockState(feet).isAir()||mc.level.getBlockState(feet).getBlock() instanceof net.minecraft.world.level.block.BasePressurePlateBlock);}
    private static Layout find(PartyMinigameState.Game game,List<String> maps,GameLaunchers.VoteAnchor anchor){
        load();if(anchor==null||!scope().equals(anchor.scope())||!gameId(game).equals(anchor.game())||maps.isEmpty()||maps.size()>MAX_PADS)return null;
        var out=new ArrayList<Pad>();var remaining=new ArrayList<String>();
        for(String map:maps){var p=SAVED.get(key(anchor.id(),map,anchor.scope()));if(p==null||!valid(p))remaining.add(map);else out.add(p);}
        if(!remaining.isEmpty()){
            double yaw=Math.toRadians(anchor.yaw()),fx=-Math.sin(yaw),fz=Math.cos(yaw),rx=Math.cos(yaw),rz=Math.sin(yaw);
            for(String map:remaining){Pad pick=null;
                for(int row=0;row<3&&pick==null;row++)for(int col=0;col<5&&pick==null;col++){
                    int offset=new int[]{0,-1,1,-2,2}[col];double dist=2.2+row*1.7;
                    double x=Math.floor(anchor.x()+fx*dist+rx*offset*1.6)+.5,z=Math.floor(anchor.z()+fz*dist+rz*offset*1.6)+.5,y=anchor.y();
                    var p=new Pad(anchor.id(),anchor.game(),map,anchor.scope(),x,y,z);
                    if(floor(x,y,z)&&out.stream().noneMatch(q->overlap(q,p)))pick=p;
                }
                if(pick==null)return null;out.add(pick);
            }
        }
        var ordered=new ArrayList<Pad>();for(String map:maps)for(var p:out)if(p.map().equals(map)){ordered.add(p);break;}return ordered.size()==maps.size()?new Layout(game.name(),anchor.scope(),List.copyOf(ordered)):null;
    }
    static JsonObject payload(PartyMinigameState.Game game,List<String> maps){
        var a=GameLaunchers.voteAnchor(preferred);if(a==null||!gameId(game).equals(a.game()))a=GameLaunchers.nearestVoteAnchor(gameId(game));pending=find(game,maps,a);
        if(pending==null)return null;return GSON.toJsonTree(pending).getAsJsonObject();
    }
    static void accept(PartyMinigameState.Game game,List<String> maps,JsonObject payload){
        pending=null;try{if(payload==null||payload.toString().length()>16000)return;var l=GSON.fromJson(payload,Layout.class);if(l==null||!game.name().equals(l.game())||l.scope()==null||l.scope().isBlank()||l.scope().length()>512||l.pads()==null||maps.size()!=l.pads().size()||maps.size()>MAX_PADS)return;
            var seen=new ArrayList<Pad>();for(int i=0;i<l.pads().size();i++){var p=l.pads().get(i);if(!valid(p)||!gameId(game).equals(p.game())||!l.scope().equals(p.scope())||!maps.get(i).equals(p.map())||seen.stream().anyMatch(q->overlap(p,q)))return;seen.add(p);}pending=new Layout(l.game(),l.scope(),List.copyOf(seen));
        }catch(RuntimeException ignored){}
    }
    static boolean begin(PartyMinigameState.Game game,List<String> maps,boolean host){active=null;step=WorldVotePadPolicy.idle();editing=false;voteWorld=Minecraft.getInstance().level;if(pending==null&&host)payload(game,maps);
        var p=pending;pending=null;if(p==null||!p.game().equals(game.name())||!p.pads().stream().map(Pad::map).toList().equals(maps))return false;active=p;return near();}
    static boolean near(){var mc=Minecraft.getInstance();return active!=null&&mc.player!=null&&mc.level!=null&&scope().equals(active.scope())&&active.pads().stream().anyMatch(p->mc.player.distanceToSqr(p.x(),p.y(),p.z())<=24*24);}
    static void clear(){active=null;pending=null;step=WorldVotePadPolicy.idle();voteWorld=null;preferred="";}
    static boolean visible(){return active!=null&&near()||editing&&!previewNpc.isBlank();}
    private static List<Pad> drawPads(){if(active!=null&&near())return active.pads();if(!editing)return List.of();var a=GameLaunchers.voteAnchor(previewNpc);var g=a==null?null:game(a.game());if(g==null)return List.of();var l=find(g,PartyMinigameMapScreen.mapsFor(g),a);if(l!=null)return l.pads();load();return SAVED.values().stream().filter(p->p.npc().equals(previewNpc)&&p.scope().equals(scope())).limit(MAX_PADS).toList();}
    static void tick(){var mc=Minecraft.getInstance();if(active==null)return;if(mc.level!=voteWorld){clear();return;}if(!near()||mc.gui.screen()!=null||!mc.player.onGround()||PartyMinigameMapScreen.activeVoteTicks()<=0){step=WorldVotePadPolicy.idle();return;}
        String now="";for(var p:active.pads())if(WorldVotePadPolicy.contains(mc.player.getX(),mc.player.getY(),mc.player.getZ(),p.x(),p.y(),p.z())){now=p.map();break;}
        var transition=WorldVotePadPolicy.move(step,now,true);step=transition.state();
        if(!transition.vote().isBlank())PartyMinigameMapScreen.submitWorldVote(transition.vote());
    }
    static void render(LevelRenderContext ctx,PoseStack stack){
        var camera=ctx.levelState().cameraRenderState;if(camera==null||camera.pos==null)return;
        var counts=PartyMinigameMapScreen.activeVoteCounts();var choice=PartyMinigameMapScreen.activeVoteLocalChoice();int ticks=PartyMinigameMapScreen.activeVoteTicks();
        for(var p:drawPads()){if(camera.pos.distanceToSqr(p.x(),p.y(),p.z())>900)continue;boolean selected=p.map().equals(choice);int color=selected?0xff46e68c:0xff3ca0e4;
            stack.pushPose();try{stack.translate(p.x(),p.y()+.035,p.z());ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entitySolid(WHITE),(pose,out)->{
                floorQuad(out,pose,-.48f,-.48f,.48f,.48f,0,0xff25344a);floorQuad(out,pose,-.42f,-.42f,.42f,.42f,.008f,color);floorQuad(out,pose,-.33f,-.33f,.33f,.33f,.016f,selected?0xffa1ffbc:0xff9bdcff);
            });}finally{stack.popPose();}
            stack.pushPose();try{stack.translate(p.x(),p.y()+1.15,p.z());stack.mulPose(Axis.YP.rotationDegrees((float)Math.toDegrees(Math.atan2(camera.pos.x-p.x(),camera.pos.z-p.z()))));ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entityTranslucent(GameLauncherVisual.FONT),(pose,out)->{
                GameLauncherVisual.voteLabel(out,pose,GameLauncherVisual.safeLabel(p.map()),.19f,0xffffefbb);
                GameLauncherVisual.voteLabel(out,pose,editing&&active==null?"PREVIEW":counts.getOrDefault(p.map(),0)+" VOTES / "+((ticks+19)/20)+"S",.02f,selected?0xff9effad:0xffdcecff);
            });}finally{stack.popPose();}
        }
    }
    private static void floorQuad(VertexConsumer o,PoseStack.Pose p,float x,float z,float X,float Z,float y,int c){
        vertex(o,p,x,y,Z,0,1,c);vertex(o,p,X,y,Z,1,1,c);vertex(o,p,X,y,z,1,0,c);vertex(o,p,x,y,z,0,0,c);
    }
    private static void vertex(VertexConsumer o,PoseStack.Pose p,float x,float y,float z,float u,float v,int c){o.addVertex(p,x,y,z).setColor(c).setUv(u,v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LIGHT).setNormal(p,0,1,0);}
}
