package uk.bendiebuildstudios.partygames;

import com.google.gson.*;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.nio.file.*;
import java.util.*;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.BlockHitResult;

/** Local nighttime stage geometry and facade sampling; no world blocks or server entities are changed. */
public final class PartyNightShowSetup {
    public enum Facing {
        NORTH(0,-1),EAST(1,0),SOUTH(0,1),WEST(-1,0);
        private final int dx,dz;Facing(int dx,int dz){this.dx=dx;this.dz=dz;}
        public int dx(){return dx;}public int dz(){return dz;}
    }
    public record Point(double x,double y,double z){
        public Point{if(!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(z)||Math.abs(x)>30_000_000||Math.abs(z)>30_000_000||Math.abs(y)>2048)throw new IllegalArgumentException("Invalid point");}
        Point move(int x,int y,int z){return new Point(this.x+x,this.y+y,this.z+z);}
    }
    public record Facade(int x,int y,int z,int u,int v){}
    public record Stage(String name,String worldKey,String dimension,int minX,int minY,int minZ,int maxX,int maxY,int maxZ,Facing facing,Point viewer,Point center,String warp,List<Facade> facade,int watchRadius){
        public Stage(String name,String worldKey,String dimension,int minX,int minY,int minZ,int maxX,int maxY,int maxZ,Facing facing,Point viewer,Point center,String warp,List<Facade> facade){this(name,worldKey,dimension,minX,minY,minZ,maxX,maxY,maxZ,facing,viewer,center,warp,facade,32);}
        public Stage{
            if(watchRadius<4||watchRadius>128)throw new IllegalArgumentException("Watch radius must be 4–128 blocks");
            if(!name.matches("[A-Za-z0-9_-]{1,40}")||worldKey==null||dimension==null||dimension.isBlank()||dimension.length()>160||facing==null||warp==null||!warp.matches("[A-Za-z0-9_-]{0,48}"))throw new IllegalArgumentException("Invalid stage");
            int sx=maxX-minX+1,sy=maxY-minY+1,sz=maxZ-minZ+1;
            if(Math.abs((long)minX)>29_999_900||Math.abs((long)maxX)>29_999_900||Math.abs((long)minZ)>29_999_900||Math.abs((long)maxZ)>29_999_900||minY< -2048||maxY>2048||sx<1||sy<1||sz<1||sx>160||sy>160||sz>160||(long)sx*sy*sz>1_048_576L||(facing.dx()==0?sz:sx)>64)throw new IllegalArgumentException("Stage bounds exceed 160×160×64 or volume limit");
            if(center==null)center=new Point(facing==Facing.WEST?minX:facing==Facing.EAST?maxX+1:(minX+maxX+1)/2d,minY,
                facing==Facing.NORTH?minZ:facing==Facing.SOUTH?maxZ+1:(minZ+maxZ+1)/2d);
            if(center.x()<minX-.01||center.x()>maxX+1.01||center.y()<minY-.01||center.y()>maxY+1.01||center.z()<minZ-.01||center.z()>maxZ+1.01)throw new IllegalArgumentException("Center must be inside the stage");
            facade=List.copyOf(facade);if(facade.size()>4096)throw new IllegalArgumentException("Too many facade samples");
            int w=facing.dx()==0?sx:sz;Set<Long> seen=new HashSet<>();
            for(Facade f:facade)if(f.x()<minX||f.x()>maxX||f.y()<minY||f.y()>maxY||f.z()<minZ||f.z()>maxZ||f.u()<0||f.u()>=w||f.v()!=f.y()-minY||f.v()<0||f.v()>=sy||
                f.u()!=(facing==Facing.NORTH?maxX-f.x():facing==Facing.SOUTH?f.x()-minX:facing==Facing.WEST?f.z()-minZ:maxZ-f.z())||!seen.add((long)f.v()*w+f.u()))throw new IllegalArgumentException("Invalid facade point");
        }
        public int width(){return facing.dx()==0?maxX-minX+1:maxZ-minZ+1;}
        public int height(){return maxY-minY+1;}
        public int depth(){return facing.dx()==0?maxZ-minZ+1:maxX-minX+1;}
        public double frontX(){return facing==Facing.WEST?minX:facing==Facing.EAST?maxX+1:(minX+maxX+1)/2d;}
        public double frontZ(){return facing==Facing.NORTH?minZ:facing==Facing.SOUTH?maxZ+1:(minZ+maxZ+1)/2d;}
        /** Coordinates are centers of facade cells, with u left-to-right as seen by the audience. */
        public Point at(int u,int v,int depth){
            if(u<0||u>=width()||v<0||v>=height()||depth<0||depth>=depth())throw new IllegalArgumentException("Cell outside stage");
            int x,z;
            switch(facing){case NORTH->{x=maxX-u;z=minZ+depth;}case SOUTH->{x=minX+u;z=maxZ-depth;}case WEST->{x=minX+depth;z=minZ+u;}case EAST->{x=maxX-depth;z=maxZ-u;}default->throw new IllegalStateException();}
            return new Point(x+.5,minY+v+.5,z+.5);
        }
        Stage geometry(int a,int b,int c,int d,int e,int f,Facing direction,Point anchor){return new Stage(name,worldKey,dimension,a,b,c,d,e,f,direction,viewer,anchor,warp,List.of(),watchRadius);}
        Stage withViewer(Point p){return new Stage(name,worldKey,dimension,minX,minY,minZ,maxX,maxY,maxZ,facing,p,center,warp,facade,watchRadius);}
        Stage withCenter(Point p){return new Stage(name,worldKey,dimension,minX,minY,minZ,maxX,maxY,maxZ,facing,viewer,p,warp,facade,watchRadius);}
        Stage withWarp(String value){return new Stage(name,worldKey,dimension,minX,minY,minZ,maxX,maxY,maxZ,facing,viewer,center,value,facade,watchRadius);}
        Stage withWatchRadius(int radius){return new Stage(name,worldKey,dimension,minX,minY,minZ,maxX,maxY,maxZ,facing,viewer,center,warp,facade,radius);}
        Stage withFacade(List<Facade> samples){return new Stage(name,worldKey,dimension,minX,minY,minZ,maxX,maxY,maxZ,facing,viewer,center,warp,samples,watchRadius);}
    }
    private static final Path FILE=FabricLoader.getInstance().getConfigDir().resolve("party-night-show-stages.json");
    private static final Path EXPORT=FabricLoader.getInstance().getConfigDir().resolve("party-night-show-exports");
    private static final Map<String,Stage> stages=new LinkedHashMap<>();
    private static final Map<String,String> selected=new HashMap<>();
    private static boolean loaded;
    private static String previewName="";
    private static Object previewWorld;
    private static Scan scan;
    private static final int MAX_FACADE=4096;
    private static final class Scan{
        final Stage stage;final Object world;final int stride,cols,rows,total;final ArrayList<Facade> found=new ArrayList<>();
        int cursor,unloaded;
        Scan(Stage s,Object world){this.stage=s;this.world=world;int step=1;while(((s.width()+step-1)/step)*((s.height()+step-1)/step)>MAX_FACADE)step++;stride=step;cols=(s.width()+step-1)/step;rows=(s.height()+step-1)/step;total=cols*rows;}
    }
    private PartyNightShowSetup(){}
    static String dimension(){var c=Minecraft.getInstance();return c.level==null?"":c.level.dimension().toString();}
    static String scope(){var c=Minecraft.getInstance();String server=c.getCurrentServer()!=null?c.getCurrentServer().ip.toLowerCase(Locale.ROOT):c.getSingleplayerServer()!=null?"local:"+c.getSingleplayerServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).toString():"local";return server+"|"+dimension();}
    private static String key(String world,String name){return world+"|"+name.toLowerCase(Locale.ROOT);}
    private static JsonArray point(Point p){var a=new JsonArray();a.add(p.x());a.add(p.y());a.add(p.z());return a;}
    private static Point point(JsonElement value){var a=value.getAsJsonArray();if(a.size()!=3)throw new IllegalArgumentException("Invalid point");return new Point(a.get(0).getAsDouble(),a.get(1).getAsDouble(),a.get(2).getAsDouble());}
    static JsonObject encodeStage(Stage s){
        var j=new JsonObject();j.addProperty("name",s.name());j.addProperty("dimension",s.dimension());j.addProperty("facing",s.facing().name());
        j.add("min",point(new Point(s.minX(),s.minY(),s.minZ())));j.add("max",point(new Point(s.maxX(),s.maxY(),s.maxZ())));
        j.add("center",point(s.center()));if(s.viewer()!=null)j.add("viewer",point(s.viewer()));j.addProperty("warp",s.warp());j.addProperty("watchRadius",s.watchRadius());
        StringJoiner packed=new StringJoiner(",");
        for(var f:s.facade()){int d=switch(s.facing()){case NORTH->f.z()-s.minZ();case SOUTH->s.maxZ()-f.z();case WEST->f.x()-s.minX();case EAST->s.maxX()-f.x();};
            packed.add(Integer.toString((d*s.height()+f.v())*s.width()+f.u(),36));}
        j.addProperty("facade",packed.toString());return j;
    }
    private static int integral(double n){if(n!=Math.rint(n)||Math.abs(n)>30_000_000)throw new IllegalArgumentException("Nonintegral bound");return (int)n;}
    static Stage decodeStage(JsonObject data){return decode(data,scope());}
    private static Stage decode(JsonObject data,String world){
        Point min=point(data.get("min")),max=point(data.get("max"));Facing facing=Facing.valueOf(data.get("facing").getAsString());
        Stage s=new Stage(data.get("name").getAsString(),world,data.get("dimension").getAsString(),integral(min.x()),integral(min.y()),integral(min.z()),integral(max.x()),integral(max.y()),integral(max.z()),facing,
            data.has("viewer")?point(data.get("viewer")):null,data.has("center")?point(data.get("center")):null,data.has("warp")?data.get("warp").getAsString():"",List.of(),data.has("watchRadius")?data.get("watchRadius").getAsInt():32);
        String packed=data.has("facade")?data.get("facade").getAsString():"";
        if(packed.length()>32768)throw new IllegalArgumentException("Facade data too large");
        ArrayList<Facade> list=new ArrayList<>();if(!packed.isBlank())for(String item:packed.split(",",-1)){
            if(list.size()>=MAX_FACADE||!item.matches("[0-9a-z]{1,6}"))throw new IllegalArgumentException("Invalid facade encoding");
            int code=Integer.parseInt(item,36),u=code%s.width(),v=code/s.width()%s.height(),d=code/s.width()/s.height();Point p=s.at(u,v,d);
            list.add(new Facade((int)Math.floor(p.x()),(int)Math.floor(p.y()),(int)Math.floor(p.z()),u,v));
        }return s.withFacade(list);
    }
    private static void load(){
        if(loaded)return;loaded=true;
        try{if(Files.isRegularFile(FILE)){JsonObject root=JsonParser.parseString(Files.readString(FILE)).getAsJsonObject();
            if(root.has("selected"))for(var e:root.getAsJsonObject("selected").entrySet())selected.put(e.getKey(),e.getValue().getAsString());
            for(var element:root.getAsJsonArray("stages")){if(stages.size()>=64)break;try{var j=element.getAsJsonObject();String world=j.get("world").getAsString();Stage s=decode(j,world);stages.put(key(world,s.name()),s);}catch(RuntimeException ignored){}}
        }}catch(Exception ignored){}
    }
    private static void save() throws Exception{
        var data=new JsonObject();var choices=new JsonObject();selected.forEach(choices::addProperty);data.add("selected",choices);
        JsonArray all=new JsonArray();for(Stage s:stages.values()){var j=encodeStage(s);j.addProperty("world",s.worldKey());all.add(j);}data.add("stages",all);
        Files.createDirectories(FILE.getParent());Path tmp=FILE.resolveSibling(FILE.getFileName()+".tmp");Files.writeString(tmp,data.toString());
        try{Files.move(tmp,FILE,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}catch(AtomicMoveNotSupportedException e){Files.move(tmp,FILE,StandardCopyOption.REPLACE_EXISTING);}
    }
    static Stage current(){load();return named(selected.get(scope()));}
    static Stage named(String name){load();return name==null?null:stages.get(key(scope(),name));}
    static List<String> names(){load();return stages.values().stream().filter(s->s.worldKey().equals(scope())).map(Stage::name).toList();}
    private static int say(FabricClientCommandSource src,String text,boolean ok){src.sendFeedback(Component.literal((ok?"§a":"§c")+text));return ok?1:0;}
    private static void notice(String msg){var p=Minecraft.getInstance().player;if(p!=null)p.sendSystemMessage(Component.literal("§e[Night Show] "+msg));}
    private static BlockPos looked(){var c=Minecraft.getInstance();if(c.player==null)throw new IllegalStateException("Join the world first.");return c.hitResult instanceof BlockHitResult hit?hit.getBlockPos():c.player.blockPosition();}
    private static Facing inferFacing(){var p=Minecraft.getInstance().player;if(p==null)return Facing.NORTH;return switch(p.getDirection()){case NORTH->Facing.SOUTH;case SOUTH->Facing.NORTH;case EAST->Facing.WEST;case WEST->Facing.EAST;default->Facing.NORTH;};}
    private static Stage require(String name){Stage s=name==null||name.isBlank()?current():named(name);if(s==null)throw new IllegalArgumentException("Select a stage with /amap show use <name> first.");return s;}
    private static void commit(Stage s,boolean outline) throws Exception{
        String k=key(s.worldKey(),s.name());Stage old=stages.put(k,s);String before=selected.put(s.worldKey(),s.name());
        try{save();}catch(Exception e){if(old==null)stages.remove(k);else stages.put(k,old);if(before==null)selected.remove(s.worldKey());else selected.put(s.worldKey(),before);throw e;}
        if(outline){previewName=s.name();previewWorld=Minecraft.getInstance().level;}
    }
    private static int create(String name,FabricClientCommandSource src){
        try{load();var c=Minecraft.getInstance();if(c.level==null||c.player==null)throw new IllegalStateException("Join the world first.");if(named(name)!=null)throw new IllegalArgumentException("Stage already exists in this world.");if(stages.size()>=64)throw new IllegalArgumentException("Too many saved stages");
            BlockPos p=looked();Stage s=new Stage(name,scope(),dimension(),p.getX(),p.getY(),p.getZ(),p.getX(),p.getY(),p.getZ(),inferFacing(),null,null,"",List.of());
            commit(s,true);return say(src,"Created "+name+". Use pos1 and pos2 for opposite corners, then facing.",true);
        }catch(Exception e){return say(src,e.getMessage(),false);}
    }
    private static int update(String name,FabricClientCommandSource src,java.util.function.UnaryOperator<Stage> fn){
        try{Stage s=fn.apply(require(name));commit(s,true);return say(src,"Stage "+s.name()+": "+s.width()+" wide × "+s.height()+" high × "+s.depth()+" deep. Facing "+s.facing().name().toLowerCase(Locale.ROOT)+".",true);}
        catch(Exception e){return say(src,e.getMessage()==null?"Could not save stage.":e.getMessage(),false);}
    }
    private static Stage corners(Stage s,boolean first){
        BlockPos p=looked();int x=p.getX(),y=p.getY(),z=p.getZ();
        if(first)return s.geometry(x,y,z,x,y,z,s.facing(),null);
        return s.geometry(Math.min(x,s.minX()),Math.min(y,s.minY()),Math.min(z,s.minZ()),Math.max(x,s.minX()),Math.max(y,s.minY()),Math.max(z,s.minZ()),s.facing(),null);
    }
    private static Stage move(Stage s,String direction,int n){
        int x=0,y=0,z=0;Facing f=s.facing();
        switch(direction){case "forward"->{x=f.dx()*n;z=f.dz()*n;}case "backward"->{x=-f.dx()*n;z=-f.dz()*n;}case "left"->{x=-f.dz()*n;z=f.dx()*n;}case "right"->{x=f.dz()*n;z=-f.dx()*n;}case "up"->y=n;case "down"->y=-n;default->throw new IllegalArgumentException("Unknown direction");}
        return s.geometry(s.minX()+x,s.minY()+y,s.minZ()+z,s.maxX()+x,s.maxY()+y,s.maxZ()+z,f,s.center().move(x,y,z));
    }
    private static Stage expand(Stage s,String axis,int n){
        int x=s.minX(),y=s.minY(),z=s.minZ(),X=s.maxX(),Y=s.maxY(),Z=s.maxZ();Facing f=s.facing();
        switch(axis){
            case "width"->{if(f.dx()==0){x-=n;X+=n;}else{z-=n;Z+=n;}}
            case "height"->Y+=n;
            case "depth"->{switch(f){case NORTH->Z+=n;case SOUTH->z-=n;case EAST->x-=n;case WEST->X+=n;}}
            default->throw new IllegalArgumentException("Unknown axis");
        }
        return s.geometry(x,y,z,X,Y,Z,f,null);
    }
    private static int preview(String name,FabricClientCommandSource src){
        try{Stage s=require(name);selected.put(s.worldKey(),s.name());previewName=s.name();previewWorld=Minecraft.getInstance().level;return say(src,"Stage outline visible for "+s.name()+". /amap show hide to dismiss.",true);}
        catch(Exception e){return say(src,e.getMessage(),false);}
    }
    private static int use(String name,FabricClientCommandSource src){
        try{Stage s=require(name);commit(s,true);return say(src,"Selected stage "+s.name()+".",true);}catch(Exception e){return say(src,e.getMessage(),false);}
    }
    private static int clear(String name,FabricClientCommandSource src){
        try{Stage s=require(name);String k=key(s.worldKey(),s.name());stages.remove(k);String before=selected.get(s.worldKey());boolean was=s.name().equalsIgnoreCase(before==null?"":before);if(was)selected.remove(s.worldKey());
            try{save();}catch(Exception e){stages.put(k,s);if(was)selected.put(s.worldKey(),before);throw e;}
            if(previewName.equalsIgnoreCase(s.name()))previewName="";PartyNightShowHideArea.forget(s);return say(src,"Removed stage "+s.name()+". World unchanged.",true);
        }catch(Exception e){return say(src,e.getMessage(),false);}
    }
    private static Point feet(){var p=Minecraft.getInstance().player;if(p==null)throw new IllegalStateException("Join the world first.");return new Point(p.getX(),p.getY(),p.getZ());}
    private static int startScan(String name,FabricClientCommandSource src){
        try{if(scan!=null)throw new IllegalArgumentException("A facade scan is already running.");var c=Minecraft.getInstance();if(c.level==null)throw new IllegalStateException("Join the world first.");Stage s=require(name);scan=new Scan(s,c.level);return say(src,"Scanning front facade from "+s.facing().name().toLowerCase(Locale.ROOT)+". Only loaded blocks will be sampled.",true);}catch(Exception e){return say(src,e.getMessage(),false);}
    }
    public static void tick(){
        PartyNightShowHideArea.tick();var c=Minecraft.getInstance();if(c.level!=previewWorld)previewName="";
        if(scan==null)return;Scan active=scan;
        if(c.level==null||c.level!=active.world||named(active.stage.name())!=active.stage){scan=null;notice("Facade scan cancelled because the world or stage changed.");return;}
        Stage s=active.stage;int budget=128;
        while(budget-->0&&active.cursor<active.total){
            int i=active.cursor++,u=Math.min(s.width()-1,(i%active.cols)*active.stride),v=Math.min(s.height()-1,(i/active.cols)*active.stride);
            for(int d=0;d<s.depth();d++){
                Point p=s.at(u,v,d);var pos=BlockPos.containing(p.x(),p.y(),p.z());
                if(!c.level.hasChunkAt(pos)){active.unloaded++;break;}
                if(!c.level.getBlockState(pos).isAir()){active.found.add(new Facade(pos.getX(),pos.getY(),pos.getZ(),u,v));break;}
            }
        }
        if(active.cursor>=active.total){scan=null;try{
            commit(s.withFacade(active.found),true);notice("Saved "+active.found.size()+" facade samples"+(active.unloaded>0?" • "+active.unloaded+" rays skipped in unloaded chunks":"")+".");
        }catch(Exception e){notice("Could not save facade scan.");}}
    }
    private static int export(String name,FabricClientCommandSource src){
        try{Stage s=require(name);Files.createDirectories(EXPORT);Path file=EXPORT.resolve(s.name()+".json");
            var j=encodeStage(s);JsonArray coords=new JsonArray();for(Facade f:s.facade()){JsonArray a=new JsonArray();for(int n:new int[]{f.x(),f.y(),f.z(),f.u(),f.v()})a.add(n);coords.add(a);}j.add("facadeCoordinatesXYZUV",coords);Files.writeString(file,new GsonBuilder().setPrettyPrinting().create().toJson(j));
            src.sendFeedback(Component.literal("§e"+s.name()+" ["+s.dimension()+"] • from "+s.minX()+" "+s.minY()+" "+s.minZ()+" to "+s.maxX()+" "+s.maxY()+" "+s.maxZ()+" • facing "+s.facing()));
            src.sendFeedback(Component.literal("§eCenter "+s.center().x()+" "+s.center().y()+" "+s.center().z()+" • viewer "+(s.viewer()==null?"not set":s.viewer().x()+" "+s.viewer().y()+" "+s.viewer().z())));
            return say(src,"Exported "+s.facade().size()+" facade coordinates to "+file,true);
        }catch(Exception e){return say(src,e.getMessage(),false);}
    }
    private static int list(FabricClientCommandSource src){var n=names();if(n.isEmpty())return say(src,"No stages saved in this world.",false);for(String name:n){var s=named(name);src.sendFeedback(Component.literal("§e"+name+" • "+s.width()+"×"+s.height()+"×"+s.depth()+" • "+s.facade().size()+" samples • warp "+(s.warp().isBlank()?"not set":s.warp())));}return n.size();}
    private static LiteralArgumentBuilder<FabricClientCommandSource> namedCommand(String name,java.util.function.BiFunction<String,FabricClientCommandSource,Integer> action){
        return ClientCommands.literal(name).executes(c->action.apply("",c.getSource())).then(ClientCommands.argument("name",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(names(),b)).executes(c->action.apply(StringArgumentType.getString(c,"name"),c.getSource())));
    }
    static LiteralArgumentBuilder<FabricClientCommandSource> commands(){
        var root=ClientCommands.literal("show");
        root.then(ClientCommands.literal("create").requires(s->PartyGamesClient.authorizedDeveloper()).then(ClientCommands.argument("name",StringArgumentType.word()).executes(c->create(StringArgumentType.getString(c,"name"),c.getSource()))));
        for(String op:List.of("pos1","pos2","viewer","center","use","preview","clear","scan","export"))root.then(namedCommand(op,(name,src)->switch(op){
            case "pos1"->update(name,src,s->corners(s,true));case "pos2"->update(name,src,s->corners(s,false));case "viewer"->update(name,src,s->s.withViewer(feet()));
            case "center"->update(name,src,s->{var p=looked();return s.withCenter(new Point(p.getX()+.5,p.getY()+.5,p.getZ()+.5));});
            case "use"->use(name,src);case "preview"->preview(name,src);case "clear"->clear(name,src);case "scan"->startScan(name,src);default->export(name,src);
        }).requires(s->PartyGamesClient.authorizedDeveloper()));
        var face=ClientCommands.literal("facing").requires(s->PartyGamesClient.authorizedDeveloper());
        for(Facing f:Facing.values())face.then(ClientCommands.literal(f.name().toLowerCase(Locale.ROOT))
            .executes(c->update("",c.getSource(),s->s.geometry(s.minX(),s.minY(),s.minZ(),s.maxX(),s.maxY(),s.maxZ(),f,null)))
            .then(ClientCommands.argument("name",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(names(),b)).executes(c->update(StringArgumentType.getString(c,"name"),c.getSource(),s->s.geometry(s.minX(),s.minY(),s.minZ(),s.maxX(),s.maxY(),s.maxZ(),f,null)))));
        root.then(face);
        var move=ClientCommands.literal("move").requires(s->PartyGamesClient.authorizedDeveloper());
        for(String dir:List.of("forward","backward","forwards","backwards","left","right","up","down"))move.then(ClientCommands.literal(dir).then(ClientCommands.argument("blocks",IntegerArgumentType.integer(1,160))
            .executes(c->update("",c.getSource(),s->move(s,dir.equals("forwards")?"forward":dir.equals("backwards")?"backward":dir,IntegerArgumentType.getInteger(c,"blocks"))))
            .then(ClientCommands.argument("name",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(names(),b)).executes(c->update(StringArgumentType.getString(c,"name"),c.getSource(),s->move(s,dir.equals("forwards")?"forward":dir.equals("backwards")?"backward":dir,IntegerArgumentType.getInteger(c,"blocks")))))));
        root.then(move);
        var expand=ClientCommands.literal("expand").requires(s->PartyGamesClient.authorizedDeveloper());
        for(String axis:List.of("width","height","depth"))expand.then(ClientCommands.literal(axis).then(ClientCommands.argument("blocks",IntegerArgumentType.integer(-80,80))
            .executes(c->update("",c.getSource(),s->expand(s,axis,IntegerArgumentType.getInteger(c,"blocks"))))
            .then(ClientCommands.argument("name",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(names(),b)).executes(c->update(StringArgumentType.getString(c,"name"),c.getSource(),s->expand(s,axis,IntegerArgumentType.getInteger(c,"blocks")))))));
        root.then(expand);
        root.then(ClientCommands.literal("warp").requires(s->PartyGamesClient.authorizedDeveloper()).then(ClientCommands.argument("name",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(names(),b))
            .then(ClientCommands.argument("warp",StringArgumentType.word()).executes(c->update(StringArgumentType.getString(c,"name"),c.getSource(),s->s.withWarp(StringArgumentType.getString(c,"warp").equalsIgnoreCase("none")?"":StringArgumentType.getString(c,"warp")))))));
        root.then(ClientCommands.literal("goto").then(ClientCommands.argument("name",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(names(),b)).executes(c->{try{Stage s=require(StringArgumentType.getString(c,"name"));var p=Minecraft.getInstance().player;if(p==null||s.warp().isBlank())return say(c.getSource(),"No arrival warp configured.",false);p.connection.sendCommand("warp "+s.warp());return say(c.getSource(),"Requested /warp "+s.warp(),true);}catch(Exception e){return say(c.getSource(),e.getMessage(),false);}})));
        root.then(ClientCommands.literal("watchradius").requires(s->PartyGamesClient.authorizedDeveloper()).then(ClientCommands.argument("blocks",IntegerArgumentType.integer(4,128)).executes(c->update("",c.getSource(),s->s.withWatchRadius(IntegerArgumentType.getInteger(c,"blocks")))).then(ClientCommands.argument("name",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(names(),b)).executes(c->update(StringArgumentType.getString(c,"name"),c.getSource(),s->s.withWatchRadius(IntegerArgumentType.getInteger(c,"blocks")))))));
        root.then(ClientCommands.literal("list").executes(c->list(c.getSource())));
        root.then(PartyNightShowHideArea.commands());
        for(String op:List.of("hide","done","finish"))root.then(ClientCommands.literal(op).requires(s->PartyGamesClient.authorizedDeveloper()).executes(c->{previewName="";PartyNightShowHideArea.hidePreview();return say(c.getSource(),"Tower setup saved; setup outlines and hide-area preview dismissed.",true);}));
        return root;
    }
    public static boolean visible(){return PartyNightShowHideArea.previewVisible()||!previewName.isBlank()&&previewWorld==Minecraft.getInstance().level;}
    private static void line(VertexConsumer out,PoseStack.Pose pose,double a,double b,double c,double x,double y,double z,int color,float width){
        double dx=x-a,dy=y-b,dz=z-c,len=Math.sqrt(dx*dx+dy*dy+dz*dz);if(len<1e-5)return;
        out.addVertex(pose,(float)a,(float)b,(float)c).setColor((color>>16)&255,(color>>8)&255,color&255,(color>>>24)&255).setNormal(pose,(float)(dx/len),(float)(dy/len),(float)(dz/len)).setLineWidth(width);
        out.addVertex(pose,(float)x,(float)y,(float)z).setColor(color).setNormal(pose,(float)(dx/len),(float)(dy/len),(float)(dz/len)).setLineWidth(width);
    }
    public static void render(LevelRenderContext ctx,PoseStack stack){
        PartyNightShowHideArea.renderPreview(ctx,stack);if(previewName.isBlank()||previewWorld!=Minecraft.getInstance().level)return;Stage s=named(previewName);if(s==null)return;
        double a=s.minX(),b=s.minY(),c=s.minZ(),x=s.maxX()+1d,y=s.maxY()+1d,z=s.maxZ()+1d;
        ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.lines(),(pose,out)->{
            int green=0xff54ff8c,cyan=0xff52dfff,gold=0xffffd45d;
            for(double yy:new double[]{b,y}){
                line(out,pose,a,yy,c,x,yy,c,green,4);line(out,pose,x,yy,c,x,yy,z,green,4);line(out,pose,x,yy,z,a,yy,z,green,4);line(out,pose,a,yy,z,a,yy,c,green,4);
            }
            for(double xx:new double[]{a,x})for(double zz:new double[]{c,z})line(out,pose,xx,b,zz,xx,y,zz,green,4);
            if(s.facing().dx()==0){double f=s.frontZ();line(out,pose,a,b,f,x,b,f,cyan,6);line(out,pose,a,y,f,x,y,f,cyan,6);line(out,pose,a,b,f,a,y,f,cyan,6);line(out,pose,x,b,f,x,y,f,cyan,6);}
            else{double f=s.frontX();line(out,pose,f,b,c,f,b,z,cyan,6);line(out,pose,f,y,c,f,y,z,cyan,6);line(out,pose,f,b,c,f,y,c,cyan,6);line(out,pose,f,b,z,f,y,z,cyan,6);}
            Point p=s.center();line(out,pose,p.x()-.65,p.y(),p.z(),p.x()+.65,p.y(),p.z(),gold,5);line(out,pose,p.x(),p.y()-.65,p.z(),p.x(),p.y()+.65,p.z(),gold,5);line(out,pose,p.x(),p.y(),p.z()-.65,p.x(),p.y(),p.z()+.65,gold,5);
            if(s.viewer()!=null){Point v=s.viewer();line(out,pose,v.x(),v.y(),v.z(),v.x(),v.y()+2,v.z(),gold,5);line(out,pose,v.x(),v.y()+1.5,v.z(),s.frontX(),(b+y)/2,s.frontZ(),gold,2);for(int i=0;i<64;i++){double aa=i*Math.PI/32,bb=(i+1)*Math.PI/32,rr=s.watchRadius();line(out,pose,v.x()+rr*Math.cos(aa),v.y()+.06,v.z()+rr*Math.sin(aa),v.x()+rr*Math.cos(bb),v.y()+.06,v.z()+rr*Math.sin(bb),0xffffa84a,3);}}
        });
    }
}
