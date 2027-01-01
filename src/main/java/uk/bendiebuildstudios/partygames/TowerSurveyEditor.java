package uk.bendiebuildstudios.partygames;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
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
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

/** Singleplayer-only, read-only-to-the-world hologram editor. The source survey remains untouched. */
public final class TowerSurveyEditor {
    private static final Path DIR=FabricLoader.getInstance().getConfigDir().resolve("party-night-show-exports");
    private static final Identifier WHITE=Identifier.fromNamespaceAndPath("minecraft","textures/block/white_wool.png");
    private static final int FULL_BRIGHT=15728880,MAX_FACES=28000,MAX_LOD_FACES=36000,REACH=128;
    private static TowerSurveyModel model;
    private static Path sourceFile;
    private static Vec3 origin;
    private static Object world;
    private static int[] colours;
    private static boolean shown,editing,loading,saving;
    private static int brushSize=1;
    private static TowerSurveyModel.Cell selection1,selection2;
    private static long generation;
    private TowerSurveyEditor(){}
    private static Minecraft mc(){return Minecraft.getInstance();}
    /** Integrated server only, not a remote server or a singleplayer world opened to LAN. */
    private static boolean singleplayer(){
        var m=mc();return m.player!=null&&m.level!=null&&m.getSingleplayerServer()!=null&&!m.getSingleplayerServer().isPublished();
    }
    private static int say(FabricClientCommandSource s,String text,boolean ok){s.sendFeedback(Component.literal((ok?"§a":"§c")+text));return ok?1:0;}
    private static void notice(String text){var p=mc().player;if(p!=null)p.sendSystemMessage(Component.literal("§b[Tower editor] §r"+text));}
    private static boolean allowed(FabricClientCommandSource s){
        if(singleplayer())return true;say(s,"Open a private singleplayer world first. The importer never edits a multiplayer server.",false);return false;
    }
    static boolean visible(){return shown&&model!=null&&origin!=null&&world==mc().level&&singleplayer();}
    /** Visible imported survey only; never available on a remote/LAN world. */
    static TowerSurveyModel.WorldView surveyView(){
        if(!visible())return null;
        return model.worldView((int)Math.floor(origin.x),(int)Math.floor(origin.y),(int)Math.floor(origin.z));
    }
    static boolean surveyUnchanged(TowerSurveyModel.WorldView view){
        var current=surveyView();return view!=null&&view.unchanged()&&view.equals(current);
    }
    static BlockPos lookedSurvey(){
        var view=surveyView();if(view==null)return null;
        var p=mc().player;var eye=p.getEyePosition(1f);var direction=p.getLookAngle();
        var hit=view.ray(eye.x,eye.y,eye.z,direction.x,direction.y,direction.z,512);
        return hit==null?null:new BlockPos(hit.x(),hit.y(),hit.z());
    }
    public static boolean intercepting(){return editing&&visible()&&mc().gui.screen()==null&&!PartyGameLeave.anyGame();}
    private static String name(String value,boolean output)throws IOException{
        if(value==null||value.isBlank()||value.length()>160||!value.matches("[A-Za-z0-9][A-Za-z0-9._-]*")||value.contains(".."))throw new IOException("Use a plain file name, not a path.");
        if(output&&!value.endsWith(".csv.gz"))value+=".csv.gz";
        if(!value.endsWith(".csv.gz"))throw new IOException("Choose an exported .csv.gz survey.");
        return value;
    }
    private static Path input(String value)throws IOException{
        String filename=name(value,false);Path root=DIR.toRealPath(),file=root.resolve(filename).toRealPath();
        if(!file.getParent().equals(root)||!Files.isRegularFile(file))throw new IOException("Survey not found in the exports folder.");
        return file;
    }
    private static List<String> files(){
        if(!Files.isDirectory(DIR))return List.of();
        try(var ls=Files.list(DIR)){return ls.filter(Files::isRegularFile).map(p->p.getFileName().toString()).filter(n->n.endsWith(".csv.gz")).sorted().limit(100).toList();}catch(IOException ex){return List.of();}
    }
    private static Vec3 location(TowerSurveyModel a,boolean original){
        if(original)return new Vec3(a.minX,a.minY,a.minZ);
        var p=mc().player;var obs=a.observer;
        if(obs!=null&&Math.abs(obs.x()-a.minX)<512&&Math.abs(obs.z()-a.minZ)<512&&Math.abs(obs.y()-a.minY)<512)
            return new Vec3(Math.floor(p.getX()-obs.x()+a.minX),Math.floor(p.getY()-obs.y()+a.minY),Math.floor(p.getZ()-obs.z()+a.minZ));
        return new Vec3(Math.floor(p.getX()-a.width/2.0),Math.floor(p.getY()),Math.floor(p.getZ()+8));
    }
    private static int load(FabricClientCommandSource s,String file,boolean original){
        if(!allowed(s))return 0;if(PartyGameLeave.anyGame())return say(s,"Leave the current experience first.",false);
        if(loading||saving)return say(s,"Wait for the current survey file operation.",false);
        final Path path;try{path=input(file);}catch(IOException e){return say(s,e.getMessage(),false);}
        loading=true;long token=++generation;Object targetWorld=mc().level;
        CompletableFuture.supplyAsync(()->{try{return TowerSurveyModel.read(path);}catch(IOException e){throw new java.util.concurrent.CompletionException(e);}}).whenComplete((loaded,error)->mc().execute(()->{
            if(token!=generation)return;loading=false;
            if(!singleplayer()||mc().level!=targetWorld){notice("Import cancelled: the singleplayer world changed.");return;}
            if(error!=null){notice("Import failed: "+(error.getCause()!=null?error.getCause().getMessage():error.getMessage()));return;}
            model=loaded;sourceFile=path;origin=location(loaded,original);world=targetWorld;colours=loaded.palette.stream().mapToInt(TowerSurveyEditor::colour).toArray();
            shown=true;editing=false;brushSize=1;selection1=selection2=null;
            notice(original?"Original survey world coordinates retained. Use this anchor for transferring Tower stage setup.":"Relative preview anchor: Tower corner selection/scan saves the original-coordinate mapping for automatic server transfer.");
            notice("Imported "+loaded.solid()+" blocks ("+loaded.width+" × "+loaded.height+" × "+loaded.depth+"), "+loaded.unknownColumns()+" unloaded columns. /toweredit edit to punch-remove virtual blocks; /toweredit save to export a new edited copy.");
        }));
        return say(s,"Loading "+path.getFileName()+" in the background…",true);
    }
    private static int save(FabricClientCommandSource s,String output){
        if(!allowed(s))return 0;if(model==null)return say(s,"Import a survey first.",false);if(loading||saving)return say(s,"Wait for the current file operation.",false);
        final Path target;
        try{Files.createDirectories(DIR);Path root=DIR.toRealPath();String n=name(output==null?"edited-tower-"+System.currentTimeMillis():output,true);target=root.resolve(n);
            if(target.equals(sourceFile)||Files.exists(target,LinkOption.NOFOLLOW_LINKS))return say(s,"That file already exists. Choose a new output name.",false);
        }catch(IOException e){return say(s,e.getMessage(),false);}
        var snapshot=model.snapshot();saving=true;
        CompletableFuture.runAsync(()->{try{TowerSurveyModel.write(snapshot,target);}catch(IOException e){throw new java.util.concurrent.CompletionException(e);}}).whenComplete((unneeded,error)->mc().execute(()->{
            saving=false;if(error!=null)notice("Save failed: "+(error.getCause()!=null?error.getCause().getMessage():error.getMessage()));
            else notice("Saved edited survey in ORIGINAL coordinates: "+target.toAbsolutePath()+". The source file was not changed.");
        }));
        return say(s,"Saving edited copy; the original survey will stay unchanged.",true);
    }
    private static int preview(FabricClientCommandSource s){
        if(!allowed(s))return 0;if(model==null)return say(s,"Import a survey first.",false);
        shown=!shown;editing=false;if(shown&&world!=mc().level){origin=location(model,false);world=mc().level;}
        return say(s,shown?"Hologram visible. /toweredit edit enables virtual breaking.":"Hologram hidden; unsaved edits retained.",true);
    }
    private static int edit(FabricClientCommandSource s,Boolean value){
        if(!allowed(s))return 0;if(model==null)return say(s,"Import a survey first.",false);
        if(PartyGameLeave.anyGame())return say(s,"Leave the current experience first.",false);
        editing=value==null?!editing:value;
        if(editing){shown=true;if(world!=mc().level){world=mc().level;origin=location(model,false);}}
        return say(s,editing?"EDIT ON: left-click removes only virtual blocks (128-block reach). /toweredit undo, /toweredit edit off.":"Edit off: normal Minecraft controls restored.",true);
    }
    private static int anchor(FabricClientCommandSource s,boolean original){
        if(!allowed(s))return 0;if(model==null)return say(s,"Import a survey first.",false);
        origin=location(model,original);world=mc().level;shown=true;return say(s,original?"Using original survey world coordinates.":"Survey positioned relative to your current location. New Tower corner selection/scan will save the original-coordinate mapping.",true);
    }
    private static int brush(FabricClientCommandSource s,int size){
        if(!allowed(s))return 0;if(model==null)return say(s,"Import a survey first.",false);
        if(size!=1&&size!=3&&size!=5&&size!=9)return say(s,"Use /toweredit brush 1, 3, 5 or 9 (cube width, not radius).",false);
        if(PartyGameLeave.anyGame())return say(s,"Leave the active experience first.",false);
        brushSize=size;
        editing=true;shown=true;if(world!=mc().level){world=mc().level;origin=location(model,false);}
        return say(s,size==1?"Single-block virtual editing selected. /toweredit edit off restores normal controls.":"Super breaker "+size+"×"+size+"×"+size+" selected. Left-click a virtual block; undo restores the whole click.",true);
    }
    private static int markSelection(FabricClientCommandSource s,boolean first,boolean feet){
        if(!allowed(s)||!visible())return say(s,"Show your imported survey first.",false);
        if(PartyGameLeave.anyGame())return say(s,"Leave the active experience first.",false);
        var view=surveyView();BlockPos p=feet?mc().player.blockPosition():lookedSurvey();
        if(p==null)return say(s,"Aim at a retained virtual block within 512 blocks, or use pos1 feet / pos2 feet.",false);
        var cell=new TowerSurveyModel.Cell(p.getX()-view.ox(),p.getY()-view.oy(),p.getZ()-view.oz());
        if(!model.inside(cell.x(),cell.y(),cell.z()))return say(s,"Selection point is outside the imported hologram volume.",false);
        if(first)selection1=cell;else selection2=cell;
        return say(s,"Virtual corner "+(first?1:2)+" set at "+p.getX()+" "+p.getY()+" "+p.getZ()+". Select both then /toweredit fillair. No real blocks affected.",true);
    }
    private static int fillAir(FabricClientCommandSource s){
        if(!allowed(s)||!visible())return say(s,"Show your imported survey first.",false);
        if(PartyGameLeave.anyGame())return say(s,"Leave the active experience first.",false);
        var a=selection1;var b=selection2;if(a==null||b==null)return say(s,"Select both virtual corners with /toweredit pos1 and pos2 (or feet).",false);
        try{int removed=model.eraseBox(a.x(),a.y(),a.z(),b.x(),b.y(),b.z());
            if(removed==0)return say(s,"No retained virtual blocks in this selection; no undo batch added.",true);
            return say(s,"Removed "+removed+" virtual blocks. One /toweredit undo restores the entire selection; original survey and real world unchanged.",true);
        }catch(IllegalArgumentException ex){return say(s,ex.getMessage(),false);}
    }
    private static int list(FabricClientCommandSource s){
        if(!allowed(s))return 0;var list=files();
        s.sendFeedback(Component.literal("§bSurvey folder: "+DIR.toAbsolutePath()));
        if(list.isEmpty())return say(s,"Copy your exported .csv.gz file into this folder.",false);
        for(String f:list)s.sendFeedback(Component.literal("§e"+f));return 1;
    }
    static LiteralArgumentBuilder<FabricClientCommandSource> commands(String root){
        var command=ClientCommands.literal(root).executes(c->say(c.getSource(),"/toweredit import <file> • edit • brush 3/5/9 • pos1/pos2 • fillair • undo • save [name] • stop",true));
        command.then(ClientCommands.literal("list").executes(c->list(c.getSource())));
        for(String alias:List.of("import","load"))command.then(ClientCommands.literal(alias).then(ClientCommands.argument("file",StringArgumentType.string()).suggests((c,b)->SharedSuggestionProvider.suggest(files(),b))
            .executes(c->load(c.getSource(),StringArgumentType.getString(c,"file"),false))
            .then(ClientCommands.literal("local").executes(c->load(c.getSource(),StringArgumentType.getString(c,"file"),false)))
            .then(ClientCommands.literal("original").executes(c->load(c.getSource(),StringArgumentType.getString(c,"file"),true)))));
        command.then(ClientCommands.literal("anchor").then(ClientCommands.literal("here").executes(c->anchor(c.getSource(),false))).then(ClientCommands.literal("original").executes(c->anchor(c.getSource(),true))));
        command.then(ClientCommands.literal("preview").executes(c->preview(c.getSource())));
        command.then(ClientCommands.literal("edit").executes(c->edit(c.getSource(),null)).then(ClientCommands.literal("on").executes(c->edit(c.getSource(),true))).then(ClientCommands.literal("off").executes(c->edit(c.getSource(),false))));
        command.then(ClientCommands.literal("undo").executes(c->{if(!allowed(c.getSource())||model==null)return 0;int restored=model.undoCount();return say(c.getSource(),restored>0?"Restored "+restored+" virtual blocks from the last edit.":"No recent erased block to restore.",true);}));
        for(String alias:List.of("brush","superbreaker"))command.then(ClientCommands.literal(alias)
            .then(ClientCommands.literal("off").executes(c->brush(c.getSource(),1)))
            .then(ClientCommands.argument("size",IntegerArgumentType.integer(1,9)).executes(c->brush(c.getSource(),IntegerArgumentType.getInteger(c,"size")))));
        for(String label:List.of("pos1","pos2")){boolean first=label.equals("pos1");
            command.then(ClientCommands.literal(label).executes(c->markSelection(c.getSource(),first,false)).then(ClientCommands.literal("feet").executes(c->markSelection(c.getSource(),first,true))));}
        command.then(ClientCommands.literal("fillair").executes(c->fillAir(c.getSource())));
        command.then(ClientCommands.literal("clearselection").executes(c->{selection1=selection2=null;return say(c.getSource(),"Virtual selection cleared.",true);}));
        command.then(ClientCommands.literal("save").executes(c->save(c.getSource(),null)).then(ClientCommands.argument("name",StringArgumentType.string()).executes(c->save(c.getSource(),StringArgumentType.getString(c,"name")))));
        command.then(ClientCommands.literal("stop").executes(c->{shown=editing=false;return say(c.getSource(),"Hologram hidden; edited model retained.",true);}));
        command.then(ClientCommands.literal("clear").executes(c->{generation++;loading=false;shown=editing=false;model=null;sourceFile=null;origin=null;colours=null;world=null;selection1=selection2=null;brushSize=1;return say(c.getSource(),"Hologram unloaded. Unsaved virtual edits discarded; original file unchanged.",true);}));
        return command;
    }
    static void tick(){
        if(world!=null&&(!singleplayer()||world!=mc().level)){world=null;shown=editing=false;}
        if(editing&&PartyGameLeave.anyGame())editing=false;
    }
    private static TowerSurveyModel.Hit target(){
        if(!visible()||mc().player==null)return null;
        var eye=mc().player.getEyePosition(1f);var direction=mc().player.getLookAngle();var base=origin;
        return model.ray(eye.x-base.x,eye.y-base.y,eye.z-base.z,direction.x,direction.y,direction.z,REACH);
    }
    /** Consume the physical attack binding at the start of each client tick, so the hold-to-mine path never reaches real blocks. */
    static void suppressBindings(Minecraft m){if(!intercepting())return;while(m.options.keyAttack.consumeClick())attack();m.options.keyAttack.setDown(false);}
    /** Called at the vanilla attack HEAD. Never passes a click through to a real block in edit mode. */
    public static boolean attack(){
        if(!intercepting())return false;
        var hit=target();if(hit!=null&&model.eraseBrush(hit.x(),hit.y(),hit.z(),brushSize)>0)PartyGamesAudio.playMinecraftSound("block.stone.break",1f);
        return true;
    }
    static void hud(GuiGraphicsExtractor g){
        if(!visible())return;int cx=g.guiWidth()/2,y=45;var hit=editing?target():null;
        String text=editing?"TOWER EDIT "+brushSize+"×"+brushSize+"×"+brushSize+" • "+model.erased()+" removed • "+(hit==null?"aim at a virtual block":model.key(hit.index())):"TOWER HOLOGRAM • /toweredit edit";
        int w=Math.min(g.guiWidth()-12,mc().font.width(text)+12);
        g.fill(cx-w/2,y-3,cx+w/2,y+13,0xC0101C20);g.centeredText(mc().font,Component.literal(mc().font.plainSubstrByWidth(text,w-8)),cx,y,editing?0xffffff66:0xff8eeaff);
    }
    private static int colour(String id){
        String k=id.substring(id.indexOf(':')+1);
        if(k.contains("leaves")||k.contains("vine")||k.contains("moss")||k.contains("grass")||k.contains("sapling"))return 0x527e3d;
        if(k.contains("log")||k.contains("wood")||k.contains("bark"))return 0x79582d;
        if(k.contains("sandstone")||k.contains("sand")||k.contains("birch"))return 0xd6bc87;
        if(k.contains("deepslate")||k.contains("blackstone")||k.contains("black_"))return 0x3e444a;
        if(k.contains("prismarine")||k.contains("oxidized")||k.contains("cyan"))return 0x38a2ac;
        if(k.contains("terracotta")||k.contains("brick")||k.contains("copper"))return 0xb77955;
        if(k.contains("stone")||k.contains("andesite")||k.contains("cobble"))return 0x9b9c98;
        if(k.contains("quartz")||k.contains("white_"))return 0xe5e3d8;
        String[] names={"red","orange","yellow","lime","green","blue","purple","magenta","pink","brown","gray","light_blue"};
        int[] rgb={0xc33e3e,0xe29a42,0xe4cf58,0xa5d348,0x4d8b4e,0x4d6cc7,0x9263c4,0xce62aa,0xe6a2b9,0x81613e,0x9c9a9b,0x6fbde0};
        for(int i=0;i<names.length;i++)if(k.startsWith(names[i]+"_"))return rgb[i];
        int hash=id.hashCode();return ((95+(hash&63))<<16)|((95+(hash>>>8&63))<<8)|(95+(hash>>>16&63));
    }
    static void render(LevelRenderContext ctx,PoseStack stack){
        if(!visible())return;
        var camera=ctx.levelState().cameraRenderState;if(camera==null||camera.pos==null)return;
        var a=model;var base=origin;var palette=colours;double cx=camera.pos.x-base.x,cy=camera.pos.y-base.y,cz=camera.pos.z-base.z;
        var ordered=new ArrayList<TowerSurveyModel.Chunk>();
        // Previously all faces after 24k vanished, leaving holes when flying
        // back. Use a cached 4-block silhouette LOD for the ENTIRE outer view;
        // detailed chunks replace it only where their face budget permits.
        for(var chunk:a.chunks())if((chunk.cells().length>0||chunk.lodCells().length>0)&&distance(chunk,cx,cy,cz)<448*448)ordered.add(chunk);
        ordered.sort(Comparator.comparingDouble(c->distance(c,cx,cy,cz)));
        stack.pushPose();stack.translate(base.x,base.y,base.z);
        ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entityTranslucent(WHITE),(pose,out)->{
            int fine=MAX_FACES;var low=new ArrayList<TowerSurveyModel.Chunk>();int coarseEstimate=0;
            for(var chunk:ordered){
                // Estimate exact visible faces cheaply and use fine geometry
                // only for nearby chunks whose whole surface fits.
                int count=chunk.cells().length*3;
                if(distance(chunk,cx,cy,cz)>84*84||count>fine){
                    low.add(chunk);coarseEstimate+=chunk.lodCells().length*3;continue;
                }
                for(int cell:chunk.cells()){
                    int mask=a.faceMask(cell);if(mask==0)continue;
                    float x=a.x(cell),y=a.y(cell),z=a.z(cell);int colour=palette[a.material(cell)];
                    for(int f=0;f<6;f++){
                        if((mask&(1<<f))==0||!front(f,cx,cy,cz,x,y,z,1,1,1))continue;
                        if(fine<=0)break;fine--;
                        face(out,pose,x,y,z,f,shade(colour,f));
                    }
                }
            }
            // If unusually dense, sample consistently over the whole outer
            // silhouette rather than dropping all distant chunks after a cap.
            int stride=Math.max(1,(coarseEstimate+MAX_LOD_FACES-1)/MAX_LOD_FACES),coarse=MAX_LOD_FACES,ordinal=0;
            for(var chunk:low)for(int cell:chunk.lodCells()){
                if((ordinal++%stride)!=0)continue;int mask=a.lodMask(cell);if(mask==0)continue;
                float x=a.lodX(cell),y=a.lodY(cell),z=a.lodZ(cell),w=Math.min(TowerSurveyModel.LOD_STEP,a.width-x),h=Math.min(TowerSurveyModel.LOD_STEP,a.height-y),d=Math.min(TowerSurveyModel.LOD_STEP,a.depth-z);
                int colour=palette[a.lodMaterial(cell)];
                for(int f=0;f<6;f++){if((mask&(1<<f))==0||!front(f,cx,cy,cz,x,y,z,w,h,d))continue;if(coarse<=0)break;coarse--;face(out,pose,x,y,z,w,h,d,f,shade(colour,f));}
            }
        });
        if(editing){var hit=target();int r=brushSize/2;if(hit!=null)ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.lines(),(pose,out)->outlineBox(out,pose,Math.max(0,hit.x()-r),Math.max(0,hit.y()-r),Math.max(0,hit.z()-r),Math.min(a.width-1,hit.x()+r),Math.min(a.height-1,hit.y()+r),Math.min(a.depth-1,hit.z()+r)));}
        var s1=selection1;var s2=selection2;if(s1!=null&&s2!=null)ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.lines(),(pose,out)->outlineBox(out,pose,Math.min(s1.x(),s2.x()),Math.min(s1.y(),s2.y()),Math.min(s1.z(),s2.z()),Math.max(s1.x(),s2.x()),Math.max(s1.y(),s2.y()),Math.max(s1.z(),s2.z())));
        stack.popPose();
    }
    private static boolean front(int f,double cx,double cy,double cz,float x,float y,float z,float w,float h,float d){
        return !((f==0&&cx>x)||(f==1&&cx<x+w)||(f==2&&cy>y)||(f==3&&cy<y+h)||(f==4&&cz>z)||(f==5&&cz<z+d));
    }
    private static double distance(TowerSurveyModel.Chunk c,double x,double y,double z){double dx=c.cx()*16+8-x,dy=c.cy()*16+8-y,dz=c.cz()*16+8-z;return dx*dx+dy*dy+dz*dz;}
    private static int shade(int color,int face){double b=face==3?1:face==2?.54:face<2?.82:.70;return 0xd8000000|((int)(((color>>16)&255)*b)<<16)|((int)(((color>>8)&255)*b)<<8)|(int)((color&255)*b);}
    private static void v(VertexConsumer out,PoseStack.Pose p,float x,float y,float z,int c,float nx,float ny,float nz){out.addVertex(p,x,y,z).setColor(c).setUv(.5f,.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(p,nx,ny,nz);}
    private static void face(VertexConsumer o,PoseStack.Pose p,float x,float y,float z,int f,int c){face(o,p,x,y,z,1,1,1,f,c);}
    private static void face(VertexConsumer o,PoseStack.Pose p,float x,float y,float z,float w,float h,float d,int f,int c){
        float X=x+w,Y=y+h,Z=z+d;
        switch(f){
            case 0->{v(o,p,x,y,z,c,-1,0,0);v(o,p,x,y,Z,c,-1,0,0);v(o,p,x,Y,Z,c,-1,0,0);v(o,p,x,Y,z,c,-1,0,0);}
            case 1->{v(o,p,X,y,Z,c,1,0,0);v(o,p,X,y,z,c,1,0,0);v(o,p,X,Y,z,c,1,0,0);v(o,p,X,Y,Z,c,1,0,0);}
            case 2->{v(o,p,x,y,Z,c,0,-1,0);v(o,p,x,y,z,c,0,-1,0);v(o,p,X,y,z,c,0,-1,0);v(o,p,X,y,Z,c,0,-1,0);}
            case 3->{v(o,p,x,Y,z,c,0,1,0);v(o,p,x,Y,Z,c,0,1,0);v(o,p,X,Y,Z,c,0,1,0);v(o,p,X,Y,z,c,0,1,0);}
            case 4->{v(o,p,X,y,z,c,0,0,-1);v(o,p,x,y,z,c,0,0,-1);v(o,p,x,Y,z,c,0,0,-1);v(o,p,X,Y,z,c,0,0,-1);}
            default->{v(o,p,x,y,Z,c,0,0,1);v(o,p,X,y,Z,c,0,0,1);v(o,p,X,Y,Z,c,0,0,1);v(o,p,x,Y,Z,c,0,0,1);}
        }
    }
    private static void outlineBox(VertexConsumer o,PoseStack.Pose p,int x,int y,int z,int X,int Y,int Z){
        float a=x-.008f,b=y-.008f,c=z-.008f,A=X+1.008f,B=Y+1.008f,C=Z+1.008f;
        for(float yy:new float[]{b,B}){line(o,p,a,yy,c,A,yy,c);line(o,p,A,yy,c,A,yy,C);line(o,p,A,yy,C,a,yy,C);line(o,p,a,yy,C,a,yy,c);}
        line(o,p,a,b,c,a,B,c);line(o,p,A,b,c,A,B,c);line(o,p,A,b,C,A,B,C);line(o,p,a,b,C,a,B,C);
    }
    private static void line(VertexConsumer o,PoseStack.Pose p,float x,float y,float z,float X,float Y,float Z){
        float dx=X-x,dy=Y-y,dz=Z-z,len=(float)Math.sqrt(dx*dx+dy*dy+dz*dz);
        o.addVertex(p,x,y,z).setColor(0xffffed55).setNormal(p,dx/len,dy/len,dz/len).setLineWidth(2.5f);
        o.addVertex(p,X,Y,Z).setColor(0xffffed55).setNormal(p,dx/len,dy/len,dz/len).setLineWidth(2.5f);
    }
}
