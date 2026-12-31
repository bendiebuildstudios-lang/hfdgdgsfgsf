package uk.bendiebuildstudios.partygames;

import com.google.gson.*;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.nio.file.*;
import java.util.*;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** Saved spectator boundary and local-only cast interaction. No movement control, collision, or packets. */
final class PartyParadeBoundary {
    private static final Path FILE=FabricLoader.getInstance().getConfigDir().resolve("party-parade-boundaries.json");
    private static final Identifier WHITE=Identifier.fromNamespaceAndPath("minecraft","textures/block/white_concrete.png");
    private static final int MAX=256;
    private static final double STEP=.75, MAX_SEGMENT=12, MAX_ROAD_DISTANCE=24, EPS=.22;
    private enum Side {LEFT,RIGHT}
    private record Lines(List<ParadeTimeline.Point> left,List<ParadeTimeline.Point> right){
        List<ParadeTimeline.Point> get(Side side){return side==Side.LEFT?left:right;}
        Lines with(Side side,List<ParadeTimeline.Point> line){return side==Side.LEFT?new Lines(line,right):new Lines(left,line);}
    }
    private static final Lines EMPTY=new Lines(List.of(),List.of());
    private static final Map<String,Lines> SAVED=new LinkedHashMap<>();
    private static boolean loaded;
    private static String recording="",recordDimension="",preview="",runtimeSession="",remoteSession="",remoteKey="";
    private static Side recordSide,violated;
    private static Object recordWorld,previewWorld,runtimeWorld;
    private static long recordStarted,previewUntil,violationAt;
    private static int recordTicks;
    private static final List<ParadeTimeline.Point> captured=new ArrayList<>();
    private static Lines remoteLines=EMPTY;
    private static final Map<Side,Boolean> armed=new EnumMap<>(Side.class);
    private static ParadeTimeline.Point previous;
    private static final String[] CAST={"marcher_a","marcher_b","marcher_c","marcher_a","marcher_b"};
    private PartyParadeBoundary(){}
    private static String key(String route,String dim){return route+"|"+dim;}
    private static void load(){
        if(loaded)return;loaded=true;
        try{if(Files.isRegularFile(FILE)){var root=JsonParser.parseString(Files.readString(FILE)).getAsJsonObject();
            for(var e:root.entrySet()){if(SAVED.size()>=64)break;try{SAVED.put(e.getKey(),decode(e.getValue().getAsJsonObject()));}catch(RuntimeException ignored){}}
        }}catch(Exception ignored){}
    }
    private static Lines get(String route,String dimension){load();return SAVED.getOrDefault(key(route,dimension),EMPTY);}
    private static void save(String route,String dimension,Lines lines) throws Exception{
        load();var copy=new LinkedHashMap<>(SAVED);String key=key(route,dimension);
        if(lines.left().isEmpty()&&lines.right().isEmpty())copy.remove(key);else copy.put(key,lines);
        if(copy.size()>64)throw new IllegalArgumentException("Too many parade boundaries");
        var root=new JsonObject();copy.forEach((k,v)->root.add(k,encode(v)));
        Files.createDirectories(FILE.getParent());Path tmp=FILE.resolveSibling(FILE.getFileName()+".tmp");Files.writeString(tmp,root.toString());
        try{Files.move(tmp,FILE,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}catch(AtomicMoveNotSupportedException e){Files.move(tmp,FILE,StandardCopyOption.REPLACE_EXISTING);}
        SAVED.clear();SAVED.putAll(copy);
    }
    private static JsonArray encodeLine(List<ParadeTimeline.Point> points){
        JsonArray a=new JsonArray();for(var p:points){JsonArray v=new JsonArray();v.add(Math.round(p.x()*100)/100d);v.add(Math.round(p.y()*100)/100d);v.add(Math.round(p.z()*100)/100d);a.add(v);}return a;
    }
    private static JsonObject encode(Lines l){var j=new JsonObject();j.add("left",encodeLine(l.left()));j.add("right",encodeLine(l.right()));return j;}
    private static List<ParadeTimeline.Point> decodeLine(JsonArray array){
        if(array==null||array.isEmpty())return List.of();
        if(array.size()<2||array.size()>MAX)throw new IllegalArgumentException();
        var result=new ArrayList<ParadeTimeline.Point>();
        for(var value:array){var a=value.getAsJsonArray();if(a.size()!=3)throw new IllegalArgumentException();
            var p=new ParadeTimeline.Point(a.get(0).getAsDouble(),a.get(1).getAsDouble(),a.get(2).getAsDouble());
            if(!result.isEmpty()){var last=result.getLast();if(last.distance(p)>MAX_SEGMENT||Math.hypot(p.x()-last.x(),p.z()-last.z())<.15)throw new IllegalArgumentException();}
            result.add(p);
        }return List.copyOf(result);
    }
    private static Lines decode(JsonObject j){return new Lines(decodeLine(j.getAsJsonArray("left")),decodeLine(j.getAsJsonArray("right")));}
    static JsonObject export(String name,String dim){return encode(get(name,dim));}
    static void applyRemote(String name,String dim,String session,JsonObject json){
        try{remoteLines=decode(json);remoteSession=session;remoteKey=key(name,dim);}catch(RuntimeException e){remoteLines=EMPTY;remoteSession=session;remoteKey=key(name,dim);}
    }
    static void clearRuntime(){runtimeSession="";remoteSession="";remoteKey="";remoteLines=EMPTY;resetCrossing();}
    private static void resetCrossing(){armed.clear();violated=null;previous=null;violationAt=0;}
    private static Lines live(){
        String name=PartyParade.routeName(),dim=PartyParade.worldKey();
        if(PartyParade.boundaryRemote())return PartyParade.boundarySession().equals(remoteSession)&&key(name,dim).equals(remoteKey)?remoteLines:EMPTY;
        return get(name,dim);
    }
    private static int say(FabricClientCommandSource s,String msg,boolean ok){s.sendFeedback(Component.literal((ok?"§a":"§c")+msg));return ok?1:0;}
    private static ParadeTimeline.Point here(){var p=Minecraft.getInstance().player;return new ParadeTimeline.Point(p.getX(),p.getY(),p.getZ());}
    private static int record(String name,Side side,FabricClientCommandSource s){
        var c=Minecraft.getInstance();if(c.level==null||c.player==null||PartyParade.active()||PartyParade.boundaryEditing()||!recording.isBlank())return say(s,"Stop the active parade or recording first.",false);
        if(PartyParade.boundaryPath(name).size()<2)return say(s,"Choose a named route with a recorded street path in this dimension first.",false);
        recording=name;recordDimension=PartyParade.worldKey();recordWorld=c.level;recordSide=side;recordStarted=System.currentTimeMillis();recordTicks=0;captured.clear();captured.add(here());
        return say(s,"Recording "+side.name().toLowerCase(Locale.ROOT)+" spectator boundary for "+name+". Walk the street-edge line; then /amap parade boundary stop.",true);
    }
    private static boolean finish(){
        String name=recording,dim=recordDimension;Side side=recordSide;recording="";recordSide=null;recordWorld=null;
        if(name.isBlank()||captured.size()<2){captured.clear();return false;}
        try{save(name,dim,get(name,dim).with(side,List.copyOf(captured)));captured.clear();return true;}catch(Exception e){captured.clear();return false;}
    }
    private static int preview(String name,FabricClientCommandSource s){
        var c=Minecraft.getInstance();if(c.level==null||PartyParade.boundaryPath(name).size()<2)return say(s,"No route here.",false);
        Lines lines=get(name,PartyParade.worldKey());if(lines.left().isEmpty()&&lines.right().isEmpty())return say(s,"No recorded spectator boundary for that route.",false);
        preview=name;previewWorld=c.level;previewUntil=System.currentTimeMillis()+60_000;
        return say(s,"Previewing spectator boundaries for "+name+" for one minute.",true);
    }
    private static int clear(String name,String side,FabricClientCommandSource s){
        if(PartyParade.active()||!recording.isBlank())return say(s,"Stop the parade or boundary recording first.",false);
        if(PartyParade.boundaryPath(name).isEmpty())return say(s,"Unknown route in this world.",false);
        try{Lines lines=get(name,PartyParade.worldKey());switch(side){case "left"->lines=lines.with(Side.LEFT,List.of());case "right"->lines=lines.with(Side.RIGHT,List.of());case "all"->lines=EMPTY;default->{return say(s,"Use left, right or all.",false);}}
            save(name,PartyParade.worldKey(),lines);return say(s,"Cleared "+side+" boundary for "+name+".",true);
        }catch(Exception e){return say(s,"Could not save: "+e.getMessage(),false);}
    }
    static boolean recording(){return !recording.isBlank();}
    static boolean visible(){return recording()||!preview.isBlank()||violated!=null;}
    static LiteralArgumentBuilder<FabricClientCommandSource> commands(){
        var root=ClientCommands.literal("boundary").requires(s->PartyGamesClient.authorizedDeveloper());
        var rec=ClientCommands.literal("record");
        for(Side side:Side.values())rec.then(ClientCommands.literal(side.name().toLowerCase(Locale.ROOT))
            .executes(c->record(PartyParade.routeName(),side,c.getSource()))
            .then(ClientCommands.argument("route",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(PartyParade.boundaryNames(),b))
                .executes(c->record(StringArgumentType.getString(c,"route"),side,c.getSource()))));
        root.then(rec);
        root.then(ClientCommands.literal("stop").executes(c->{if(!recording()){preview="";return say(c.getSource(),"Boundary preview hidden.",true);}boolean ok=finish();return say(c.getSource(),ok?"Spectator boundary saved.":"Recording was too short or could not be saved.",ok);}));
        root.then(ClientCommands.literal("preview").executes(c->preview(PartyParade.routeName(),c.getSource()))
            .then(ClientCommands.argument("route",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(PartyParade.boundaryNames(),b)).executes(c->preview(StringArgumentType.getString(c,"route"),c.getSource()))));
        var clear=ClientCommands.literal("clear");
        for(String side:List.of("left","right","all"))clear.then(ClientCommands.literal(side).executes(c->clear(PartyParade.routeName(),side,c.getSource()))
            .then(ClientCommands.argument("route",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(PartyParade.boundaryNames(),b)).executes(c->clear(StringArgumentType.getString(c,"route"),side,c.getSource()))));
        root.then(clear);return root;
    }
    /** Segment projection. Only finite street line segments count: no infinite end extensions. */
    private record Projection(double x,double y,double z,double dx,double dz,double t,double distance){}
    private static Projection nearest(List<ParadeTimeline.Point> path,ParadeTimeline.Point p,boolean strict){
        Projection best=null;
        for(int i=1;i<path.size();i++){
            var a=path.get(i-1);var b=path.get(i);double dx=b.x()-a.x(),dz=b.z()-a.z(),l=dx*dx+dz*dz;
            if(l<.0225)continue;
            double t=((p.x()-a.x())*dx+(p.z()-a.z())*dz)/l;
            if(strict&&(t<0||t>1))continue;t=Math.max(0,Math.min(1,t));
            double x=a.x()+dx*t,z=a.z()+dz*t,y=a.y()+(b.y()-a.y())*t,d=Math.hypot(p.x()-x,p.z()-z);
            if(best==null||d<best.distance())best=new Projection(x,y,z,dx,dz,t,d);
        }return best;
    }
    /** Positive = toward the street centre, negative = spectator side. NaN = no reliable local segment. */
    static double signed(List<ParadeTimeline.Point> line,List<ParadeTimeline.Point> road,ParadeTimeline.Point player){
        Projection edge=nearest(line,player,true);if(edge==null||edge.distance()>MAX_ROAD_DISTANCE||Math.abs(player.y()-edge.y())>2.4)return Double.NaN;
        var midpoint=new ParadeTimeline.Point(edge.x(),edge.y(),edge.z());Projection center=nearest(road,midpoint,false);
        if(center==null||Math.abs(center.y()-edge.y())>3)return Double.NaN;
        double len=Math.hypot(edge.dx(),edge.dz()),nx=-edge.dz()/len,nz=edge.dx()/len;
        double toward=(center.x()-edge.x())*nx+(center.z()-edge.z())*nz;
        if(Math.abs(toward)<.35||center.distance()>MAX_ROAD_DISTANCE)return Double.NaN;
        double sign=Math.copySign(1,toward)*((player.x()-edge.x())*nx+(player.z()-edge.z())*nz);
        // Restrict to this road corridor, never punish crossing an unrelated parallel street.
        if(sign>Math.abs(toward)+5)return Double.NaN;
        return sign;
    }
    static void tick(){
        var c=Minecraft.getInstance();long now=System.currentTimeMillis();
        if(recording()){
            if(c.level!=recordWorld||c.player==null||PartyParade.active()||now-recordStarted>1_200_000){finish();}
            else if(++recordTicks>=4){recordTicks=0;var p=here();var last=captured.getLast();
                if(last.distance(p)>MAX_SEGMENT||captured.size()>=MAX)finish();
                else if(Math.hypot(p.x()-last.x(),p.z()-last.z())>=STEP)captured.add(p);
            }
        }
        if(!preview.isBlank()&&(c.level!=previewWorld||now>previewUntil))preview="";
        String session=PartyParade.boundarySession();
        if(c.level!=runtimeWorld||!session.equals(runtimeSession)){runtimeWorld=c.level;runtimeSession=session;resetCrossing();}
        if(session.isBlank()||c.player==null||c.level==null){resetCrossing();return;}
        Lines lines=live();var road=PartyParade.boundaryPath(PartyParade.routeName());if(road.size()<2){resetCrossing();return;}
        var p=here();
        if(previous!=null&&p.distance(previous)>4){resetCrossing();previous=p;return;}
        for(Side side:Side.values()){
            double d=signed(lines.get(side),road,p);
            if(!Double.isFinite(d)){armed.remove(side);if(violated==side){violated=null;violationAt=0;}continue;}
            if(d<=-EPS){armed.put(side,true);if(violated==side){violated=null;violationAt=0;}}
            else if(d>=EPS&&violated==null&&Boolean.TRUE.equals(armed.get(side))&&previous!=null){
                double prior=signed(lines.get(side),road,previous);
                if(Double.isFinite(prior)&&prior<EPS){violated=side;violationAt=now;}
                armed.put(side,false);
            }
        }
        previous=p;
    }
    static void render(LevelRenderContext ctx,PoseStack stack){
        Lines lines=PartyParade.active()?live():!preview.isBlank()?get(preview,PartyParade.worldKey()):EMPTY;
        if(recording())lines=get(recording,recordDimension).with(recordSide,List.copyOf(captured));
        if(lines.left().size()<2&&lines.right().size()<2)return;
        final Lines draw=lines;
        ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entityTranslucent(WHITE),(pose,out)->{
            for(Side side:Side.values()){
                var path=draw.get(side);
                for(int i=1;i<path.size();i++){
                    var a=path.get(i-1);var b=path.get(i);double dx=b.x()-a.x(),dz=b.z()-a.z(),l=Math.hypot(dx,dz);
                    if(l<.15)continue;double nx=-dz/l*.090,nz=dx/l*.090;
                    vertex(out,pose,a.x()-nx,a.y()+.045,a.z()-nz,0,0);vertex(out,pose,a.x()+nx,a.y()+.045,a.z()+nz,0,1);
                    vertex(out,pose,b.x()+nx,b.y()+.045,b.z()+nz,1,1);vertex(out,pose,b.x()-nx,b.y()+.045,b.z()-nz,1,0);
                }
            }
        });
    }
    private static void vertex(com.mojang.blaze3d.vertex.VertexConsumer o,PoseStack.Pose p,double x,double y,double z,float u,float v){
        o.addVertex(p,(float)x,(float)y,(float)z).setColor(255,35,55,238).setUv(u,v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(15728880).setNormal(p,0,1,0);
    }
    static void extract(LevelRenderState state){
        var c=Minecraft.getInstance();if(violated==null||c.player==null||!PartyParade.active())return;
        double age=Math.max(0,(System.currentTimeMillis()-violationAt)/1000d);
        double approach=Math.max(0,1-age/.85),radius=1.45+5*approach;
        // Five local cast models run in from the street and orbit, never become actual entities.
        for(int i=0;i<5;i++){
            double angle=i*Math.PI*2/5+age*1.2;
            double x=c.player.getX()+Math.cos(angle)*radius,z=c.player.getZ()+Math.sin(angle)*radius;
            float yaw=(float)Math.toDegrees(Math.atan2(x-c.player.getX(),c.player.getZ()-z));
            var p=new ParadeTimeline.Pose(x,c.player.getY(),z,yaw);
            PartyParade.renderActor(state,"boundary_cast_"+i,CAST[i],p,yaw,0,(float)(.45+.4*Math.sin(age*14+i)), "");
        }
    }
    static void hud(GuiGraphicsExtractor g){
        if(violated==null||!PartyParade.active())return;
        var c=Minecraft.getInstance();int center=g.guiWidth()/2,y=Math.max(6,g.guiHeight()-71);
        String text="PLEASE STEP BACK BEHIND THE RED LINE";int half=c.font.width(text)/2+8;
        g.fill(center-half,y-3,center+half,y+12,0xd72a1820);
        g.centeredText(c.font,Component.literal(text),center,y,0xffff9898);
    }
}
