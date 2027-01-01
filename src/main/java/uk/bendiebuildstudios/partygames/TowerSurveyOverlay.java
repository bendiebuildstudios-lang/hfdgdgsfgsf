package uk.bendiebuildstudios.partygames;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** Explicit multiplayer visual overlay of ONLY locally captured additions/
 * changed solids. Never imports the private editor, no block writes or packets. */
final class TowerSurveyOverlay{
    private static final Path DIR=FabricLoader.getInstance().getConfigDir().resolve("party-night-show-exports");
    private static final Identifier WHITE=Identifier.fromNamespaceAndPath("minecraft","textures/block/white_concrete.png");
    private static final int MAX_FACES=30_000;
    private static TowerSurveyDelta.Delta delta;private static int[] colours;private static String scope="",description="";
    private static Object world;private static long generation;private static boolean loading;
    private TowerSurveyOverlay(){}
    private static Minecraft mc(){return Minecraft.getInstance();}
    private static boolean remote(){var c=mc();return c.level!=null&&c.player!=null&&c.getConnection()!=null&&c.getSingleplayerServer()==null;}
    private static int say(FabricClientCommandSource s,String text,boolean ok){s.sendFeedback(Component.literal((ok?"§a":"§c")+text));return ok?1:0;}
    private static void notice(String text){if(mc().player!=null)mc().player.sendSystemMessage(Component.literal("§b[Tower overlay] §r"+text));}
    static boolean visible(){return delta!=null&&remote()&&world==mc().level&&scope.equals(PartyNightShowSetup.scope());}
    static void stop(){generation++;loading=false;delta=null;colours=null;world=null;scope="";description="";}
    static void tick(){if(world!=null&&(!remote()||world!=mc().level||!scope.equals(PartyNightShowSetup.scope())))stop();}
    private static Path input(String name)throws IOException{
        if(name==null||name.length()>160||!name.matches("[A-Za-z0-9][A-Za-z0-9._-]*\\.csv\\.gz")||name.contains(".."))throw new IOException("Use a plain .csv.gz survey file name.");
        Path root=DIR.toRealPath(),file=root.resolve(name).toRealPath();if(!file.getParent().equals(root)||!Files.isRegularFile(file))throw new IOException("Survey not found in the exports folder.");return file;
    }
    private static List<String> files(){
        try(var paths=Files.list(DIR)){return paths.filter(Files::isRegularFile).map(p->p.getFileName().toString()).filter(n->n.endsWith(".csv.gz")).sorted().limit(100).toList();}
        catch(IOException e){return List.of();}
    }
    private static int start(String captured,String baseline,boolean legacy,FabricClientCommandSource src){
        if(!remote())return say(src,"Join the original multiplayer destination first. This command only renders changed blocks locally there.",false);
        if(loading)return say(src,"An overlay comparison is already running. Use surveyoverlay off to cancel.",false);
        final Path oldFile,newFile;try{oldFile=input(baseline);newFile=input(captured);if(oldFile.equals(newFile))throw new IOException("Choose different baseline and captured survey files.");}catch(IOException e){return say(src,e.getMessage(),false);}
        stop();world=mc().level;scope=PartyNightShowSetup.scope();String capturedScope=scope,dimension=PartyNightShowSetup.dimension();Object target=world;
        long token=++generation;loading=true;String hash=TowerSurveyModel.hashScope(capturedScope);
        CompletableFuture.supplyAsync(()->{try{return TowerSurveyDelta.compare(TowerSurveyModel.read(oldFile),TowerSurveyModel.read(newFile),hash,dimension,legacy);}
            catch(IOException e){throw new java.util.concurrent.CompletionException(e);}}).whenComplete((value,error)->mc().execute(()->{
            if(token!=generation)return;loading=false;
            if(!remote()||mc().level!=target||!capturedScope.equals(PartyNightShowSetup.scope())){stop();return;}
            if(error!=null){notice("Overlay not loaded: "+(error.getCause()==null?error.getMessage():error.getCause().getMessage()));stop();return;}
            delta=value;colours=value.palette().stream().mapToInt(TowerSurveyOverlay::color).toArray();description=captured+" minus "+baseline;
            notice("Showing "+value.added()+" newly added and "+value.changed()+" changed solid blocks at their original coordinates. "+value.removed()+" removed blocks NOT hidden; "+value.unknownColumns()+" unknown columns ignored."+ (value.legacy()?" Legacy source identity unverified.":" Source server/dimension verified.")+" No real blocks or collisions changed.");
        }));
        return say(src,"Comparing local surveys in the background. No server requests or edits.",true);
    }
    static LiteralArgumentBuilder<FabricClientCommandSource> commands(){
        var root=ClientCommands.literal("surveyoverlay").requires(s->PartyGamesClient.authorizedDeveloper());
        root.executes(c->say(c.getSource(),"Use /amap show surveyoverlay <captured.csv.gz> <baseline.csv.gz> [legacy] or off/status.",true));
        root.then(ClientCommands.literal("off").executes(c->{stop();return say(c.getSource(),"Changed-block hologram hidden.",true);}));
        root.then(ClientCommands.literal("status").executes(c->say(c.getSource(),loading?"Comparing survey files…":visible()?description+" • "+delta.added()+" added / "+delta.changed()+" changed • original coordinates":"No changed-block overlay.",true)));
        root.then(ClientCommands.argument("captured",StringArgumentType.string()).suggests((c,b)->SharedSuggestionProvider.suggest(files(),b))
            .then(ClientCommands.argument("baseline",StringArgumentType.string()).suggests((c,b)->SharedSuggestionProvider.suggest(files(),b))
                .executes(c->start(StringArgumentType.getString(c,"captured"),StringArgumentType.getString(c,"baseline"),false,c.getSource()))
                .then(ClientCommands.literal("legacy").executes(c->start(StringArgumentType.getString(c,"captured"),StringArgumentType.getString(c,"baseline"),true,c.getSource())))));
        return root;
    }
    private static int color(String id){
        String k=id.substring(id.indexOf(':')+1);
        if(k.contains("leaves")||k.contains("vine")||k.contains("moss")||k.contains("grass")||k.contains("sapling"))return 0x527e3d;
        if(k.contains("log")||k.contains("wood")||k.contains("bark"))return 0x79582d;
        if(k.contains("sandstone")||k.contains("sand")||k.contains("birch"))return 0xd6bc87;
        if(k.contains("deepslate")||k.contains("blackstone")||k.contains("black_"))return 0x3e444a;
        if(k.contains("prismarine")||k.contains("oxidized")||k.contains("cyan"))return 0x38a2ac;
        if(k.contains("terracotta")||k.contains("brick")||k.contains("copper"))return 0xb77955;
        if(k.contains("stone")||k.contains("andesite")||k.contains("cobble"))return 0x9b9c98;
        if(k.contains("quartz")||k.contains("white_"))return 0xe5e3d8;
        String[] names={"red","orange","yellow","lime","green","blue","purple","magenta","pink","brown","gray","light_blue"};int[] rgb={0xc33e3e,0xe29a42,0xe4cf58,0xa5d348,0x4d8b4e,0x4d6cc7,0x9263c4,0xce62aa,0xe6a2b9,0x81613e,0x9c9a9b,0x6fbde0};
        for(int i=0;i<names.length;i++)if(k.startsWith(names[i]+"_"))return rgb[i];int h=id.hashCode();return ((95+(h&63))<<16)|((95+(h>>>8&63))<<8)|(95+(h>>>16&63));
    }
    static void render(LevelRenderContext ctx,PoseStack stack){
        if(!visible())return;var data=delta;var palette=colours;var camera=ctx.levelState().cameraRenderState;if(camera==null||camera.pos==null)return;
        double cx=camera.pos.x-data.minX(),cy=camera.pos.y-data.minY(),cz=camera.pos.z-data.minZ();
        var chunks=new ArrayList<TowerSurveyDelta.Chunk>();int estimate=0;
        for(var chunk:data.chunks()){double x=chunk.cx()*16+8-cx,y=chunk.cy()*16+8-cy,z=chunk.cz()*16+8-cz;if(x*x+y*y+z*z<384*384){chunks.add(chunk);estimate+=chunk.cells().size()*3;}}
        int stride=Math.max(1,(estimate+MAX_FACES-1)/MAX_FACES);
        stack.pushPose();stack.translate(data.minX(),data.minY(),data.minZ());
        ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entityTranslucent(WHITE),(pose,out)->{
            int ord=0,budget=MAX_FACES;
            for(var chunk:chunks)for(var c:chunk.cells()){
                if(ord++%stride!=0)continue;
                for(int f=0;f<6;f++){
                    if((c.mask()&(1<<f))==0||f==0&&cx>c.x()||f==1&&cx<c.x()+1||f==2&&cy>c.y()||f==3&&cy<c.y()+1||f==4&&cz>c.z()||f==5&&cz<c.z()+1)continue;
                    if(budget--<=0)return;face(out,pose,c.x(),c.y(),c.z(),f,palette[c.material()]);
                }
            }
        });stack.popPose();
    }
    private static void vertex(VertexConsumer o,PoseStack.Pose p,float x,float y,float z,int color,float nx,float ny,float nz){o.addVertex(p,x,y,z).setColor(color).setUv(.5f,.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(15728880).setNormal(p,nx,ny,nz);}
    private static void face(VertexConsumer o,PoseStack.Pose p,float x,float y,float z,int f,int rgb){
        // Tiny outward displacement avoids coplanar z-fighting when replacing
        // the appearance of an existing real server solid. No collision.
        float X=x+1,Y=y+1,Z=z+1,q=.008f;double shade=f==3?1:f==2?.60:f<2?.88:.76;
        int c=0xdf000000|((int)(((rgb>>16)&255)*shade)<<16)|((int)(((rgb>>8)&255)*shade)<<8)|(int)((rgb&255)*shade);
        switch(f){
            case 0->{x-=q;vertex(o,p,x,y,z,c,-1,0,0);vertex(o,p,x,y,Z,c,-1,0,0);vertex(o,p,x,Y,Z,c,-1,0,0);vertex(o,p,x,Y,z,c,-1,0,0);}
            case 1->{X+=q;vertex(o,p,X,y,Z,c,1,0,0);vertex(o,p,X,y,z,c,1,0,0);vertex(o,p,X,Y,z,c,1,0,0);vertex(o,p,X,Y,Z,c,1,0,0);}
            case 2->{y-=q;vertex(o,p,x,y,Z,c,0,-1,0);vertex(o,p,x,y,z,c,0,-1,0);vertex(o,p,X,y,z,c,0,-1,0);vertex(o,p,X,y,Z,c,0,-1,0);}
            case 3->{Y+=q;vertex(o,p,x,Y,z,c,0,1,0);vertex(o,p,x,Y,Z,c,0,1,0);vertex(o,p,X,Y,Z,c,0,1,0);vertex(o,p,X,Y,z,c,0,1,0);}
            case 4->{z-=q;vertex(o,p,X,y,z,c,0,0,-1);vertex(o,p,x,y,z,c,0,0,-1);vertex(o,p,x,Y,z,c,0,0,-1);vertex(o,p,X,Y,z,c,0,0,-1);}
            default->{Z+=q;vertex(o,p,x,y,Z,c,0,0,1);vertex(o,p,X,y,Z,c,0,0,1);vertex(o,p,X,Y,Z,c,0,0,1);vertex(o,p,x,Y,Z,c,0,0,1);}
        }
    }
}
