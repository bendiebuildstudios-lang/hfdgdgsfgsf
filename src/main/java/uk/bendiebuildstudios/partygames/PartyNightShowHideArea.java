package uk.bendiebuildstudios.partygames;

import com.google.gson.*;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.nio.file.*;
import java.util.*;
import java.util.function.BiFunction;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.BlockHitResult;

/** Local-only visual removal for an explicitly selected Tower show cuboid.
 * Workers read an immutable world-scoped snapshot; server state and physics remain untouched.
 */
public final class PartyNightShowHideArea {
    private static final Path FILE=FabricLoader.getInstance().getConfigDir().resolve("party-night-show-hideareas.json");
    private static final boolean SODIUM=FabricLoader.getInstance().isModLoaded("sodium");
    private static volatile ClientLevel sodiumReadyWorld;
    /** Only the actually invoked optional Sodium slice getter can advertise support. */
    public static void sodiumHookReady(ClientLevel level){
        if(SODIUM&&level!=null&&Minecraft.getInstance().level==level)sodiumReadyWorld=level;
    }
    private static boolean supported(){
        return !SODIUM||sodiumReadyWorld!=null&&sodiumReadyWorld==Minecraft.getInstance().level&&SodiumNightShowCompat.available();
    }
    static boolean corridorMaskSupported(){return supported();}
    private static String rendererStatus(){
        return !SODIUM?"vanilla renderer supported":supported()?"Sodium render-slice mask ready":"Sodium mask hook not ready or unsupported";
    }
    private record Saved(String world,String name,NightShowHideBounds bounds){}
    private record Mark(ClientLevel world,BlockPos first){}
    private record Active(ClientLevel world,NightShowHideBounds bounds,String key,boolean preview){}
    private record Refresh(ClientLevel world,NightShowHideBounds bounds,int ticks){}
    private static volatile Active active;
    private static final Map<String,Saved> saved=new LinkedHashMap<>();
    private static final Map<String,Mark> marks=new HashMap<>();
    private static final ArrayList<Refresh> refreshes=new ArrayList<>();
    private static boolean loaded;
    private PartyNightShowHideArea(){}
    private static String key(String world,String name){return world+"|"+name.toLowerCase(Locale.ROOT);}
    private static String key(PartyNightShowSetup.Stage s){return key(s.worldKey(),s.name());}
    private static void load(){
        if(loaded)return;loaded=true;
        try { if(!Files.isRegularFile(FILE)||Files.size(FILE)>262144)return;
            for(JsonElement el:JsonParser.parseString(Files.readString(FILE)).getAsJsonArray()){
                if(saved.size()>=64)break;
                try {
                    JsonObject j=el.getAsJsonObject(); String w=j.get("world").getAsString(),n=j.get("name").getAsString();
                    if(w.isBlank()||w.length()>512||!n.matches("[A-Za-z0-9_-]{1,40}"))continue;
                    JsonArray b=j.getAsJsonArray("bounds");
                    if(b.size()!=6)continue;
                    int[] p=new int[6];for(int i=0;i<6;i++)p[i]=b.get(i).getAsBigDecimal().intValueExact();
                    saved.put(key(w,n),new Saved(w,n,new NightShowHideBounds(p[0],p[1],p[2],p[3],p[4],p[5])));
                } catch(RuntimeException ignored){}
            }
        } catch(Exception ignored){}
    }
    private static void save() throws Exception{
        JsonArray list=new JsonArray();
        for(Saved s:saved.values()){
            JsonObject j=new JsonObject();j.addProperty("world",s.world);j.addProperty("name",s.name);
            var a=new JsonArray();var b=s.bounds;for(int p:new int[]{b.minX(),b.minY(),b.minZ(),b.maxX(),b.maxY(),b.maxZ()})a.add(p);
            j.add("bounds",a);list.add(j);
        }
        Files.createDirectories(FILE.getParent()); Path tmp=FILE.resolveSibling(FILE.getFileName()+".tmp");
        Files.writeString(tmp,list.toString());
        try{Files.move(tmp,FILE,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}
        catch(AtomicMoveNotSupportedException e){Files.move(tmp,FILE,StandardCopyOption.REPLACE_EXISTING);}
    }
    private static PartyNightShowSetup.Stage require(String name){
        load();var s=name==null||name.isBlank()?PartyNightShowSetup.current():PartyNightShowSetup.named(name);
        if(s==null)throw new IllegalArgumentException("Select a Tower show with /amap show use <name> first.");
        return s;
    }
    private static BlockPos looked(){
        var c=Minecraft.getInstance();if(c.player==null||c.level==null)throw new IllegalStateException("Join the world first.");
        return c.hitResult instanceof BlockHitResult hit?hit.getBlockPos().immutable():c.player.blockPosition();
    }
    private static int say(FabricClientCommandSource src,String msg,boolean ok){src.sendFeedback(Component.literal((ok?"§a":"§c")+msg));return ok?1:0;}
    private static void notice(String msg){var p=Minecraft.getInstance().player;if(p!=null)p.sendSystemMessage(Component.literal("§e[Night Show] "+msg));}
    private static int run(String name,FabricClientCommandSource src,String op){
        try{
            var stage=require(name);String k=key(stage);var c=Minecraft.getInstance();
            if(PartyNightShow.active())return say(src,"Stop the Tower show before editing a hide area.",false);
            switch(op){
                case "pos1" -> {
                    if(c.level==null)throw new IllegalStateException("Join the world first.");
                    stop();BlockPos p=looked();marks.put(k,new Mark(c.level,p));
                    return say(src,"Hide area corner 1: "+p.getX()+" "+p.getY()+" "+p.getZ()+". Select the opposite corner with /amap show hidearea pos2.",true);
                }
                case "pos2" -> {
                    Mark m=marks.get(k);if(m==null||m.world!=c.level)throw new IllegalArgumentException("Mark hidearea pos1 in this world first.");
                    BlockPos p=looked(),q=m.first;
                    var bounds=NightShowHideBounds.between(q.getX(),q.getY(),q.getZ(),p.getX(),p.getY(),p.getZ());
                    if(!saved.containsKey(k)&&saved.size()>=64)throw new IllegalArgumentException("Too many saved hide areas.");
                    Saved old=saved.put(k,new Saved(stage.worldKey(),stage.name(),bounds));
                    try{save();}catch(Exception e){if(old==null)saved.remove(k);else saved.put(k,old);throw e;}
                    marks.remove(k);
                    if(active!=null&&active.preview)stop();
                    return say(src,"Saved local Tower hide area "+bounds.size()+". /amap show hidearea preview to check it; it also hides during the show.",true);
                }
                case "preview" -> {
                    if(active!=null&&active.preview&&active.key.equals(k)){stop();return say(src,"Hide preview stopped; blocks are restored as chunks rebuild.",true);}
                    if(!supported())return say(src,"Sodium hide-area hook is not ready for this world/version. Wait for terrain to finish loading, then retry. The world is unchanged.",false);
                    Saved area=saved.get(k);if(area==null)throw new IllegalArgumentException("Mark both hide-area corners first.");
                    if(!activate(stage,area.bounds,true))return say(src,"Could not refresh the render area in this world; no mask was enabled.",false);
                    return say(src,"Hide preview active inside orange outline; collision is unchanged. Repeat this command to restore.",true);
                }
                case "clear" -> {
                    if(active!=null&&active.key.equals(k))stop();
                    Saved old=saved.remove(k);
                    try{save();}catch(Exception e){if(old!=null)saved.put(k,old);throw e;}
                    marks.remove(k);return say(src,"Hide area cleared. Original blocks remain unchanged.",true);
                }
                case "status" -> {
                    Saved area=saved.get(k);
                    return say(src,area==null?"No hide area for "+stage.name()+".":"Hide area "+stage.name()+": "+area.bounds.size()+
                         (" • "+rendererStatus())+
                         (active!=null&&active.key.equals(k)?" • active":" • inactive"),true);
                }
                default -> throw new IllegalArgumentException("Unknown hide area action");
            }
        } catch(Exception e){return say(src,e.getMessage()==null?"Could not update hide area.":e.getMessage(),false);}
    }
    private static LiteralArgumentBuilder<FabricClientCommandSource> named(String label,BiFunction<String,FabricClientCommandSource,Integer> action){
        return ClientCommands.literal(label).executes(c->action.apply("",c.getSource()))
          .then(ClientCommands.argument("name",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(PartyNightShowSetup.names(),b))
            .executes(c->action.apply(StringArgumentType.getString(c,"name"),c.getSource())));
    }
    private static int adjust(String name,String operation,String direction,int n,FabricClientCommandSource src){
        try{
            var stage=require(name);String k=key(stage);
            if(PartyNightShow.active())return say(src,"Stop the show before adjusting its hide area.",false);
            Saved old=saved.get(k);if(old==null)return say(src,"Mark the two hide area corners first.",false);
            var b=old.bounds();var f=stage.facing();int x=b.minX(),y=b.minY(),z=b.minZ(),X=b.maxX(),Y=b.maxY(),Z=b.maxZ();
            if(operation.equals("move")){
                int dx=0,dy=0,dz=0;
                switch(direction){case "forward"->{dx=f.dx()*n;dz=f.dz()*n;}case "backward"->{dx=-f.dx()*n;dz=-f.dz()*n;}case "left"->{dx=-f.dz()*n;dz=f.dx()*n;}case "right"->{dx=f.dz()*n;dz=-f.dx()*n;}case "up"->dy=n;case "down"->dy=-n;default->throw new IllegalArgumentException("Unknown movement direction");}
                x+=dx;X+=dx;y+=dy;Y+=dy;z+=dz;Z+=dz;
            }else{
                switch(direction){case "width"->{if(f.dx()==0){x-=n;X+=n;}else{z-=n;Z+=n;}}case "height"->Y+=n;case "depth"->{switch(f){case NORTH->Z+=n;case SOUTH->z-=n;case EAST->x-=n;case WEST->X+=n;}}default->throw new IllegalArgumentException("Unknown size axis");}
            }
            var next=new NightShowHideBounds(x,y,z,X,Y,Z);
            boolean wasVisible=active!=null&&active.preview&&active.key.equals(k);
            saved.put(k,new Saved(stage.worldKey(),stage.name(),next));try{save();}catch(Exception e){saved.put(k,old);throw e;}
            marks.remove(k);if(wasVisible&&!activate(stage,next,true))return say(src,"Saved "+next.size()+"; preview refresh unavailable. Retry preview.",true);
            return say(src,"Hide area "+stage.name()+" is now "+next.size()+". World unchanged.",true);
        }catch(Exception e){return say(src,e.getMessage()==null?"Could not adjust hide area.":e.getMessage(),false);}
    }
    static LiteralArgumentBuilder<FabricClientCommandSource> commands(){
        var root=ClientCommands.literal("hidearea").requires(s->PartyGamesClient.authorizedDeveloper());
        for(String op:List.of("pos1","pos2","preview","clear","status"))root.then(named(op,(name,src)->run(name,src,op)));
        for(String op:List.of("move","expand")){
            var branch=ClientCommands.literal(op);
            for(String direction:op.equals("move")?List.of("forward","backward","left","right","up","down"):List.of("width","height","depth")){
                var amount=ClientCommands.argument("blocks",com.mojang.brigadier.arguments.IntegerArgumentType.integer(op.equals("move")?1:-80,160))
                    .executes(ctx->adjust("",op,direction,com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx,"blocks"),ctx.getSource()))
                    .then(ClientCommands.argument("name",StringArgumentType.word()).suggests((ctx,b)->SharedSuggestionProvider.suggest(PartyNightShowSetup.names(),b))
                       .executes(ctx->adjust(StringArgumentType.getString(ctx,"name"),op,direction,com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx,"blocks"),ctx.getSource())));
                branch.then(ClientCommands.literal(direction).then(amount));
            }
            root.then(branch);
        }
        root.then(ClientCommands.literal("guide").executes(c->{
            say(c.getSource(),"Tower visual hide area (local only; collision stays):",true);
            say(c.getSource(),"1. Look at opposite corner blocks: /amap show hidearea pos1 then pos2 [name].",true);
            say(c.getSource(),"2. /amap show hidearea preview [name] hides/restores; orange outline marks the selection.",true);
            say(c.getSource(),"3. Adjust with /amap show hidearea move <direction> <blocks> or expand <width|height|depth> <signed blocks>.",true);
            say(c.getSource(),"4. /amap show test [name] or start [name] applies the saved mask until show ends.",true);
            return say(c.getSource(),"5. /amap show hidearea clear [name] removes the selection. Works with vanilla renderer and compatible Sodium 0.9.x.",true);
        }));
        return root;
    }
    static void start(PartyNightShowSetup.Stage stage){
        load();stop();
        Saved area=saved.get(key(stage));if(area==null)return;
        if(!supported()){notice("The Sodium hide-area hook is not ready for this world/version; the show continues without masking.");return;}
        if(!activate(stage,area.bounds,false))notice("Could not refresh the hide-area renderer; the show continues without masking.");
    }
    private static boolean activate(PartyNightShowSetup.Stage stage,NightShowHideBounds box,boolean preview){
        var c=Minecraft.getInstance();
        if(!supported()||c.level==null||!stage.worldKey().equals(PartyNightShowSetup.scope()))return false;
        stop();Active next=new Active(c.level,box,key(stage),preview);active=next;
        if(invalidate(next.world,next.bounds))return true;
        active=null;invalidate(next.world,next.bounds);return false;
    }
    static void hidePreview(){if(active!=null&&active.preview)stop();}
    static void stop(){
        Active old=active;active=null;
        if(old!=null)invalidate(old.world,old.bounds);
    }
    static void forget(PartyNightShowSetup.Stage stage){
        load();String k=key(stage);if(active!=null&&active.key.equals(k))stop();
        marks.remove(k);Saved old=saved.remove(k);
        if(old!=null)try{save();}catch(Exception e){saved.put(k,old);notice("Could not remove the saved hide area file; clear it before reusing this stage name.");}
    }
    private static boolean dirty(ClientLevel world,NightShowHideBounds box){
        if(Minecraft.getInstance().level!=world)return false;
        int[] s=box.sectionsWithNeighbors();
        // Vanilla notifications remain useful to other rendering mods, but Sodium needs its own queue refreshed.
        world.setSectionRangeDirty(s[0],s[1],s[2],s[3],s[4],s[5]);
        return !SODIUM||SodiumNightShowCompat.rebuild(s);
    }
    private static boolean invalidate(ClientLevel world,NightShowHideBounds box){
        if(Minecraft.getInstance().level!=world)return false;
        boolean success=dirty(world,box);
        // Refresh once again after queued mesh work drains; stale async results must be replaced.
        refreshes.removeIf(r->r.world==world&&r.bounds.equals(box));
        if(refreshes.size()>=16)refreshes.remove(0);
        refreshes.add(new Refresh(world,box,20));
        return success;
    }
    static void tick(){
        var w=Minecraft.getInstance().level;
        if(active!=null&&active.world!=w)active=null;
        if(sodiumReadyWorld!=null&&sodiumReadyWorld!=w)sodiumReadyWorld=null;
        marks.entrySet().removeIf(e->e.getValue().world!=w);
        for(int i=refreshes.size()-1;i>=0;i--){
            var r=refreshes.get(i);
            if(r.world!=w){refreshes.remove(i);continue;}
            if(r.ticks<=1){refreshes.remove(i);dirty(r.world,r.bounds);}
            else refreshes.set(i,new Refresh(r.world,r.bounds,r.ticks-1));
        }
    }
    /** Called only from rendering mixins, including worker threads. */
    public static boolean hidden(ClientLevel level,BlockPos pos){
        return hidden(level,pos.getX(),pos.getY(),pos.getZ());
    }
    public static boolean hidden(ClientLevel level,int x,int y,int z){
        Active a=active;return (a!=null&&a.world==level&&a.bounds.contains(x,y,z))||PartySmallWorld.hidden(level,x,y,z)||RideStageIsolation.hidden(level,x,y,z)||LavaFloorMask.hidden(level,x,y,z);
    }
    static boolean previewVisible(){Active a=active;return a!=null&&a.preview&&a.world==Minecraft.getInstance().level;}
    static String ashowPreviewName(){Active a=active;if(a==null||!previewVisible())return "";Saved selected=saved.get(a.key());return selected==null?"":selected.name();}
    static boolean ashowHidePreview(String name){if(!ashowPreviewName().equalsIgnoreCase(name))return false;hidePreview();return true;}
    private static void line(VertexConsumer out,PoseStack.Pose pose,double a,double b,double c,double x,double y,double z){
        double dx=x-a,dy=y-b,dz=z-c,len=Math.sqrt(dx*dx+dy*dy+dz*dz);if(len<1e-5)return;
        out.addVertex(pose,(float)a,(float)b,(float)c).setColor(0xffff752e).setNormal(pose,(float)(dx/len),(float)(dy/len),(float)(dz/len)).setLineWidth(4);
        out.addVertex(pose,(float)x,(float)y,(float)z).setColor(0xffff752e).setNormal(pose,(float)(dx/len),(float)(dy/len),(float)(dz/len)).setLineWidth(4);
    }
    static void renderPreview(LevelRenderContext ctx,PoseStack stack){
        var p=active;if(p==null||!p.preview||p.world!=Minecraft.getInstance().level)return;var s=p.bounds;
        double a=s.minX(),b=s.minY(),c=s.minZ(),x=s.maxX()+1d,y=s.maxY()+1d,z=s.maxZ()+1d;
        ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.lines(),(pose,out)->{
            for(double yy:new double[]{b,y}){line(out,pose,a,yy,c,x,yy,c);line(out,pose,x,yy,c,x,yy,z);line(out,pose,x,yy,z,a,yy,z);line(out,pose,a,yy,z,a,yy,c);}
            for(double xx:new double[]{a,x})for(double zz:new double[]{c,z})line(out,pose,xx,b,zz,xx,y,zz);
        });
    }
}
