package uk.bendiebuildstudios.partygames;

import com.google.gson.*;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;

/** Saves complete block IDs and block-state properties without editing the world. */
public final class PartySchematicManager {
    private static final int MAX_BLOCKS = 32768, LIGHT = 15728880;
    private static BlockPos pos1, pos2;
    private static boolean visible;
    private static final List<Entry> entries = new ArrayList<>();
    private record Entry(int x,int y,int z,String id,Map<String,String> properties) {}
    private record Ghost(AABB box,int r,int g,int b) {}
    private record ModelGhost(BlockState state,BlockPos pos) {}
    private PartySchematicManager() {}
    private static Path file(String name) {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("config/partygames/schematics")
            .resolve(name.trim().replaceAll("[^A-Za-z0-9_-]","_")+".json");
    }
    public static boolean visible() { return visible && !entries.isEmpty(); }

    public static int corner(int n,FabricClientCommandSource source) {
        Minecraft mc=Minecraft.getInstance();
        if(mc.player==null)return 0;
        BlockPos p=mc.hitResult instanceof BlockHitResult hit?hit.getBlockPos().immutable():mc.player.blockPosition();
        if(n==1)pos1=p;else pos2=p;
        source.sendFeedback(Component.literal("§aSchematic corner "+n+": "+p.getX()+", "+p.getY()+", "+p.getZ()));
        return 1;
    }
    public static int capture(String name,FabricClientCommandSource source) {
        Minecraft mc=Minecraft.getInstance();
        if(pos1==null||pos2==null||mc.level==null){source.sendFeedback(Component.literal("§cSet both corners with /amap schematic pos1 and pos2 first."));return 0;}
        int minX=Math.min(pos1.getX(),pos2.getX()),minY=Math.min(pos1.getY(),pos2.getY()),minZ=Math.min(pos1.getZ(),pos2.getZ());
        int maxX=Math.max(pos1.getX(),pos2.getX()),maxY=Math.max(pos1.getY(),pos2.getY()),maxZ=Math.max(pos1.getZ(),pos2.getZ());
        long volume=(long)(maxX-minX+1)*(maxY-minY+1)*(maxZ-minZ+1);
        if(volume>MAX_BLOCKS){source.sendFeedback(Component.literal("§cSelection exceeds "+MAX_BLOCKS+" blocks."));return 0;}
        List<Entry> next=new ArrayList<>();
        for(int x=minX;x<=maxX;x++)for(int y=minY;y<=maxY;y++)for(int z=minZ;z<=maxZ;z++){
            BlockState s=mc.level.getBlockState(new BlockPos(x,y,z));if(s.isAir())continue;
            Map<String,String> props=new LinkedHashMap<>();
            for(Property<?> p:s.getProperties())props.put(p.getName(),property(s,p));
            next.add(new Entry(x-minX,y-minY,z-minZ,BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString(),props));
        }
        if(next.isEmpty()){source.sendFeedback(Component.literal("§cNo blocks found in that selection."));return 0;}
        entries.clear();entries.addAll(next);
        try{
            Files.createDirectories(file(name).getParent());
            JsonObject root=new JsonObject();root.addProperty("format",1);root.addProperty("name",name);
            root.addProperty("originX",minX);root.addProperty("originY",minY);root.addProperty("originZ",minZ);
            JsonArray arr=new JsonArray();
            for(Entry e:entries){JsonObject b=new JsonObject();b.addProperty("x",e.x());b.addProperty("y",e.y());b.addProperty("z",e.z());b.addProperty("id",e.id());JsonObject p=new JsonObject();e.properties().forEach(p::addProperty);b.add("properties",p);arr.add(b);}
            root.add("blocks",arr);Files.writeString(file(name),root.toString(),StandardCharsets.UTF_8);
            pos1=new BlockPos(minX,minY,minZ);visible=true;
            source.sendFeedback(Component.literal("§aCaptured "+entries.size()+" complete block states in "+name+". Hologram enabled."));
            return 1;
        }catch(IOException ex){source.sendFeedback(Component.literal("§cSchematic save failed: "+ex.getMessage()));return 0;}
    }
    private static <T extends Comparable<T>> String property(BlockState s,Property<T> p){return p.getName(s.getValue(p));}
    public static int show(String name,FabricClientCommandSource source){
        try{
            JsonObject root=JsonParser.parseString(Files.readString(file(name),StandardCharsets.UTF_8)).getAsJsonObject();
            JsonArray arr=root.getAsJsonArray("blocks");if(arr==null||arr.size()>MAX_BLOCKS)throw new IOException("Invalid block list");
            List<Entry> next=new ArrayList<>();
            for(var el:arr){JsonObject b=el.getAsJsonObject();Map<String,String> props=new LinkedHashMap<>();if(b.has("properties"))for(var p:b.getAsJsonObject("properties").entrySet())props.put(p.getKey(),p.getValue().getAsString());next.add(new Entry(b.get("x").getAsInt(),b.get("y").getAsInt(),b.get("z").getAsInt(),b.get("id").getAsString(),props));}
            entries.clear();entries.addAll(next);
            pos1=new BlockPos(root.get("originX").getAsInt(),root.get("originY").getAsInt(),root.get("originZ").getAsInt());
            visible=true;source.sendFeedback(Component.literal("§aLoaded "+name+" ("+entries.size()+" blocks)."));return 1;
        }catch(Exception e){source.sendFeedback(Component.literal("§cCould not load schematic: "+e.getMessage()));return 0;}
    }
    public static int hide(FabricClientCommandSource source){visible=false;source.sendFeedback(Component.literal("§eSchematic hologram hidden."));return 1;}

    @SuppressWarnings({"rawtypes","unchecked"})
    private static BlockState state(Entry e){
        Block block=BuiltInRegistries.BLOCK.get(Identifier.parse(e.id())).orElseThrow().value();
        BlockState s=block.defaultBlockState();
        for(var pair:e.properties().entrySet())for(Property p:s.getProperties())if(p.getName().equals(pair.getKey())){
            var v=p.getValue(pair.getValue());if(v.isPresent())s=s.setValue(p,(Comparable)v.get());
        }
        return s;
    }
    public static void render(net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext context,PoseStack pose,Minecraft mc){
        if(!visible()||mc.level==null||pos1==null)return;
        List<Ghost> ghosts=new ArrayList<>();
        List<ModelGhost> models=new ArrayList<>();
        for(Entry e:entries){
            BlockState expected=state(e);BlockPos p=pos1.offset(e.x(),e.y(),e.z());BlockState actual=mc.level.getBlockState(p);
            boolean matches=actual.equals(expected);
            if(!matches) models.add(new ModelGhost(expected,p));
            int r=matches?35:255,g=matches?235:actual.isAir()?55:155,b=matches?85:20;
            for(AABB shape:expected.getShape(mc.level,p).toAabbs())ghosts.add(new Ghost(new AABB(p.getX()+shape.minX,p.getY()+shape.minY,p.getZ()+shape.minZ,p.getX()+shape.maxX,p.getY()+shape.maxY,p.getZ()+shape.maxZ),r,g,b));
        }
        if(ghosts.isEmpty() && models.isEmpty())return;
        if(!models.isEmpty()) {
            Identifier blockAtlas=Identifier.fromNamespaceAndPath("minecraft","textures/atlas/blocks.png");
            context.submitNodeCollector().submitCustomGeometry(pose,net.minecraft.client.renderer.rendertype.RenderTypes.entityTranslucent(blockAtlas),(mat,out)->{
                for(ModelGhost g:models) mc.getBlockRenderer().renderBreakingTexture(g.state(),g.pos(),mc.level,mat,out);
            });
        }
        Identifier white=Identifier.fromNamespaceAndPath("minecraft","textures/block/white_wool.png");
        context.submitNodeCollector().submitCustomGeometry(pose,net.minecraft.client.renderer.rendertype.RenderTypes.entityTranslucent(white),(mat,out)->{
            for(Ghost g:ghosts)drawBox(out,mat,g.box(),g.r(),g.g(),g.b());
        });
    }
    private static void drawBox(VertexConsumer o,PoseStack.Pose p,AABB b,int r,int g,int bl){
        quad(o,p,b.minX,b.minY,b.maxZ,b.maxX,b.minY,b.maxZ,b.maxX,b.maxY,b.maxZ,b.minX,b.maxY,b.maxZ,0,0,1,r,g,bl);
        quad(o,p,b.maxX,b.minY,b.minZ,b.minX,b.minY,b.minZ,b.minX,b.maxY,b.minZ,b.maxX,b.maxY,b.minZ,0,0,-1,r,g,bl);
        quad(o,p,b.minX,b.minY,b.minZ,b.minX,b.minY,b.maxZ,b.minX,b.maxY,b.maxZ,b.minX,b.maxY,b.minZ,-1,0,0,r,g,bl);
        quad(o,p,b.maxX,b.minY,b.maxZ,b.maxX,b.minY,b.minZ,b.maxX,b.maxY,b.minZ,b.maxX,b.maxY,b.maxZ,1,0,0,r,g,bl);
        quad(o,p,b.minX,b.maxY,b.maxZ,b.maxX,b.maxY,b.maxZ,b.maxX,b.maxY,b.minZ,b.minX,b.maxY,b.minZ,0,1,0,r,g,bl);
        quad(o,p,b.minX,b.minY,b.minZ,b.maxX,b.minY,b.minZ,b.maxX,b.minY,b.maxZ,b.minX,b.minY,b.maxZ,0,-1,0,r,g,bl);
    }
    private static void quad(VertexConsumer o,PoseStack.Pose p,double... v){
        for(int i=0;i<4;i++){int n=i*3;o.addVertex(p,(float)v[n],(float)v[n+1],(float)v[n+2]).setColor((int)v[15],(int)v[16],(int)v[17],105).setUv(.5f,.5f).setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setLight(LIGHT).setNormal(p,(float)v[12],(float)v[13],(float)v[14]);}
    }
}
