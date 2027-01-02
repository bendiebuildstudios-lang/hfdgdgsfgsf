package uk.bendiebuildstudios.partygames;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.nio.file.Path;
import java.util.*;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** Song-scoped held-item scenery. Everything is a local, noninteractive model. */
final class RidePassingProps {
    private static final Path FILE=FabricLoader.getInstance().getConfigDir().resolve("partygames-ride-passing-props.properties");
    private static Map<String,RidePassingPropData.Prop> models=Map.of();
    private static boolean loaded,loadFailed,renderWarned;
    private static final Map<String,ItemStack> decoded=new HashMap<>();
    private static final Map<String,Long> retry=new HashMap<>(),renderRetry=new HashMap<>();
    private static Object world;
    private static String cachedSong="";
    private static List<RidePassingPropData.Prop> cachedProps=List.of();
    private RidePassingProps(){}
    private record SongRef(String id,String group,String title){}
    private static void load(){if(loaded)return;loaded=true;try{models=RidePassingPropData.load(FILE);}catch(Exception ex){loadFailed=true;}}
    private static boolean save(Map<String,RidePassingPropData.Prop> next){
        if(loadFailed)return false;try{RidePassingPropData.save(FILE,next);models=next;cachedSong="";cachedProps=List.of();decoded.clear();retry.clear();renderRetry.clear();return true;}catch(Exception ex){return false;}
    }
    static List<RidePassingPropData.Prop> catalog(){load();return models.values().stream().sorted(Comparator.comparing(RidePassingPropData.Prop::songTitle).thenComparing(RidePassingPropData.Prop::name,String.CASE_INSENSITIVE_ORDER)).toList();}
    private static SongRef ref(PartyRhythmRide.SongOption song){return new SongRef(song.id(),RideSongGroups.key(song.id(),song.title(),song.artist()),song.title());}
    private static SongRef resolve(String raw){
        if(raw==null)return null;String name=raw.strip();
        if(name.equalsIgnoreCase("selected"))name=PartyRhythmRide.selectedSongId();
        var songs=PartyRhythmRide.propSongOptions();
        for(var song:songs)if(song.id().equalsIgnoreCase(name))return ref(song);
        SongRef chosen=null;for(var song:songs)if(song.title().equalsIgnoreCase(name)){
            SongRef current=ref(song);if(chosen!=null&&!chosen.group().equals(current.group()))return null;if(chosen==null)chosen=current;
        }
        return chosen;
    }
    static String selectedTitle(){SongRef ref=resolve("selected");return ref==null?"":ref.title();}
    private static List<String> suggestions(){
        Set<String> out=new LinkedHashSet<>();out.add("selected");
        for(var song:PartyRhythmRide.propSongOptions()){out.add(song.id());out.add(StringArgumentType.escapeIfRequired(song.title()));}
        return new ArrayList<>(out);
    }
    private static RequiredArgumentBuilder<FabricClientCommandSource,String> songArg(){return ClientCommands.argument("song",StringArgumentType.string()).suggests((c,b)->SharedSuggestionProvider.suggest(suggestions(),b));}
    static LiteralArgumentBuilder<FabricClientCommandSource> commands(){
        var root=ClientCommands.literal("scenery").executes(c->help(c.getSource()));
        root.then(ClientCommands.literal("add").then(songArg().then(ClientCommands.argument("name",StringArgumentType.greedyString()).executes(c->capture(StringArgumentType.getString(c,"song"),StringArgumentType.getString(c,"name"),c.getSource())))));
        root.then(ClientCommands.literal("list").executes(c->list(c.getSource())));
        root.then(ClientCommands.literal("remove").then(songArg().then(ClientCommands.argument("name",StringArgumentType.greedyString()).executes(c->remove(StringArgumentType.getString(c,"song"),StringArgumentType.getString(c,"name"),c.getSource())))));
        root.then(ClientCommands.literal("preview").then(songArg().then(ClientCommands.argument("name",StringArgumentType.greedyString()).executes(c->preview(StringArgumentType.getString(c,"song"),StringArgumentType.getString(c,"name"),c.getSource())))));
        root.then(ClientCommands.literal("fit").then(songArg().then(ClientCommands.argument("side",StringArgumentType.word())
            .suggests((c,b)->SharedSuggestionProvider.suggest(List.of("left","right","both"),b))
            .then(ClientCommands.argument("scale",DoubleArgumentType.doubleArg(.25,4)).then(ClientCommands.argument("yaw",DoubleArgumentType.doubleArg(-360,360))
                .then(ClientCommands.argument("name",StringArgumentType.greedyString()).executes(c->fit(StringArgumentType.getString(c,"song"),StringArgumentType.getString(c,"name"),StringArgumentType.getString(c,"side"),DoubleArgumentType.getDouble(c,"scale"),DoubleArgumentType.getDouble(c,"yaw"),c.getSource()))))))));
        return root;
    }
    private static int feedback(FabricClientCommandSource src,String message,boolean ok){src.sendFeedback(Component.literal((ok?"§a":"§c")+message));return ok?1:0;}
    private static int help(FabricClientCommandSource src){
        src.sendFeedback(Component.literal("§6Ride passing scenery — hold the resource-pack model, then /rhythm cosmetic scenery add <song-id|quoted title|selected> <name>"));
        src.sendFeedback(Component.literal("§e/ride cosmetic scenery list | preview <song> <name> | remove <song> <name>"));
        src.sendFeedback(Component.literal("§e/ride cosmetic scenery fit <song> <left|right|both> <scale 0.25–4> <yaw -360–360> <name>"));
        return 1;
    }
    private static int capture(String song,String name,FabricClientCommandSource src){
        load();if(loadFailed)return feedback(src,"Saved passing prop file could not be read; previous props were kept.",false);
        if(PartyRhythmRide.active())return feedback(src,"Finish the ride before changing scenery props.",false);
        SongRef target=resolve(song);if(target==null)return feedback(src,"Unknown or ambiguous song; use the tab-completed song ID.",false);
        var mc=Minecraft.getInstance();if(mc.level==null||mc.player==null||mc.player.getMainHandItem().isEmpty())return feedback(src,"Hold your actual custom item in a loaded world.",false);
        var snap=RideCosmeticSnapshot.capture(mc.player.getMainHandItem());if(!snap.ok())return feedback(src,snap.error(),false);
        try{
            if(!save(RidePassingPropData.add(models,target.id(),target.group(),target.title(),name,snap.model())))return feedback(src,"Could not save the passing prop. Nothing changed.",false);
            decoded.put(snap.model(),snap.live().copyWithCount(1));
            return feedback(src,"Saved "+name+" for "+target.title()+". It will pass periodically on alternating sides. Use fit to adjust.",true);
        }catch(IllegalArgumentException ex){return feedback(src,ex.getMessage(),false);}
    }
    private static RidePassingPropData.Prop find(String song,String name){
        load();SongRef target=resolve(song);if(target==null)return null;
        try{return models.get(RidePassingPropData.idFor(target.group(),name));}catch(IllegalArgumentException ex){return null;}
    }
    private static int fit(String song,String name,String side,double scale,double yaw,FabricClientCommandSource src){
        if(PartyRhythmRide.active())return feedback(src,"Stop the ride before changing a prop.",false);
        var p=find(song,name);if(p==null)return feedback(src,"Prop not found for that song.",false);
        try{var next=p.fit(RidePassingPropData.Side.valueOf(side.toUpperCase(Locale.ROOT)),scale,yaw);
            return save(RidePassingPropData.update(models,next))?feedback(src,"Updated "+p.name()+" (scale "+scale+", "+side+", yaw "+yaw+").",true):feedback(src,"Could not save; previous settings kept.",false);
        }catch(IllegalArgumentException ex){return feedback(src,"Use left, right or both, scale 0.25–4, and a yaw between -360 and 360.",false);}
    }
    private static int list(FabricClientCommandSource src){
        var list=catalog();if(list.isEmpty())return feedback(src,loadFailed?"Passing prop store could not be read.":"No passing props saved yet.",!loadFailed);
        for(var p:list)src.sendFeedback(Component.literal("§e"+p.songTitle()+" §7("+p.songId()+") • §f"+p.name()+" §7"+p.side()+" / scale "+p.scale()+" / yaw "+p.yaw()));
        return 1;
    }
    private static int remove(String song,String name,FabricClientCommandSource src){
        if(PartyRhythmRide.active())return feedback(src,"Stop the ride before removing a prop.",false);
        var p=find(song,name);if(p==null)return feedback(src,"Prop not found for that song.",false);
        return save(RidePassingPropData.remove(models,p.id()))?feedback(src,"Removed local passing prop "+p.name()+". Your held item and other copies were not changed.",true):feedback(src,"Could not remove the prop.",false);
    }
    private static int preview(String song,String name,FabricClientCommandSource src){
        if(PartyRhythmRide.active())return feedback(src,"Stop the ride before opening a prop preview.",false);
        var p=find(song,name);if(p==null)return feedback(src,"Prop not found for that song.",false);
        if(stack(p).isEmpty())return feedback(src,"Saved model could not be decoded in this world.",false);
        return PartyGamesClient.deferCommandScreen(()->Minecraft.getInstance().gui.setScreen(new Preview(p)));
    }
    /** Copy from another game registration to the current selected song. */
    static boolean transferSelected(String name,String model){
        load();if(loadFailed||PartyRhythmRide.active()||Minecraft.getInstance().level==null||!PartyGamesClient.authorizedDeveloper())return false;
        SongRef target=resolve("selected");if(target==null||RideCosmeticSnapshot.decode(model).isEmpty())return false;
        try{return save(RidePassingPropData.add(models,target.id(),target.group(),target.title(),name,model));}catch(IllegalArgumentException ex){return false;}
    }
    private static ItemStack stack(RidePassingPropData.Prop p){
        var mc=Minecraft.getInstance();if(world!=mc.level){world=mc.level;decoded.clear();retry.clear();renderRetry.clear();renderWarned=false;}
        if(world==null)return ItemStack.EMPTY;
        ItemStack existing=decoded.get(p.model());if(existing!=null)return existing;
        long now=System.currentTimeMillis();if(now<retry.getOrDefault(p.model(),0L))return ItemStack.EMPTY;
        ItemStack item=RideCosmeticSnapshot.decode(p.model());
        if(item.isEmpty()){retry.put(p.model(),now+2500);return ItemStack.EMPTY;}
        decoded.put(p.model(),item);retry.remove(p.model());return item;
    }
    private static List<RidePassingPropData.Prop> active(String id){
        load();if(models.isEmpty()||id==null||id.isBlank())return List.of();
        if(!id.equals(cachedSong)){cachedSong=id;SongRef song=resolve(id);cachedProps=RidePassingPropData.matching(models,id,song==null?"":song.group());}
        return cachedProps;
    }
    private static double distance(long time,long duration,RideScenery scenery){return scenery==RideScenery.DISNEY_CARS?RideCarsRoute.distance(time,duration):Math.max(0,time)*.0064;}
    /** Called only in the original ride-local pose after the arena transform. */
    static void render3D(LevelRenderContext context,PoseStack pose,String id,long time,long duration,RideScenery scenery,boolean curved){
        if(time<0)return;var mc=Minecraft.getInstance();if(mc.level==null)return;
        for(var place:RidePassingPropData.placements(active(id),distance(time,duration,scenery))){
            var prop=place.prop();ItemStack item=stack(prop);if(item.isEmpty()||System.currentTimeMillis()<renderRetry.getOrDefault(prop.model(),0L))continue;
            float z=(float)place.z();
            double x=place.x(),y=place.y();if(curved){if(scenery!=RideScenery.HILLS)x+=RideRouteVisual.x(z,time);if(scenery!=RideScenery.CORNERS)y+=RideRouteVisual.y(z,time);}
            pose.pushPose();try{
                var state=new ItemStackRenderState();mc.getItemModelResolver().updateForTopItem(state,item,ItemDisplayContext.FIXED,mc.level,null,0);
                pose.translate(x,y,z);pose.mulPose(Axis.YP.rotationDegrees((float)prop.yaw()));float scale=(float)prop.scale();pose.scale(scale,scale,scale);
                state.submit(pose,context.submitNodeCollector(),15728880,OverlayTexture.NO_OVERLAY,0);
            }catch(RuntimeException ex){renderRetry.put(prop.model(),System.currentTimeMillis()+2500);if(!renderWarned){renderWarned=true;System.err.println("[Party Games] Passing prop model render skipped: "+ex.getClass().getSimpleName());}}
            finally{pose.popPose();}
        }
    }
    /** Flat view draws the same snapshots outside the hit lanes. */
    static void render2D(GuiGraphicsExtractor g,String id,long time,long duration,RideScenery scenery,int w,int h){
        if(time<0||w<50||h<50)return;
        var placements=RidePassingPropData.placements(active(id),distance(time,duration,scenery));
        for(int i=placements.size()-1;i>=0;i--){
            var place=placements.get(i);if(place.z()<0)continue;var item=stack(place.prop());if(item.isEmpty()||System.currentTimeMillis()<renderRetry.getOrDefault(place.prop().model(),0L))continue;
            double k=3.2/(3.2+place.z());
            int size=Math.max(4,Math.min(Math.min(w/5,h/4),(int)(h*.21*k*place.prop().scale())));
            int x=(int)(w*.5+place.side()*Math.min(w*.46-size/2,w*(.17+.30*k))),y=(int)(h*.35+h*.42*k-size*.5);
            var pose=g.pose();pose.pushMatrix();try{pose.translate(x-size/2f,y-size/2f);pose.scale(size/16f,size/16f);g.item(item,0,0);}catch(RuntimeException ex){renderRetry.put(place.prop().model(),System.currentTimeMillis()+2500);if(!renderWarned){renderWarned=true;System.err.println("[Party Games] Passing prop GUI model skipped: "+ex.getClass().getSimpleName());}}finally{pose.popMatrix();}
        }
    }
    private static final class Preview extends Screen {
        private final RidePassingPropData.Prop prop;
        Preview(RidePassingPropData.Prop prop){super(Component.literal("Passing prop preview"));this.prop=prop;}
        @Override protected void init(){addRenderableWidget(Button.builder(Component.literal("Close"),b->onClose()).bounds(width/2-52,height-28,104,20).build());}
        @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
            g.fill(0,0,width,height,0xff101a2b);int cx=width/2;
            g.centeredText(font,Component.literal(prop.name()),cx,18,0xffffd46c);g.centeredText(font,Component.literal(prop.songTitle()+" • "+prop.side()+" • scale "+prop.scale()+" • yaw "+prop.yaw()),cx,34,0xffdce8f5);
            int size=Math.max(16,Math.min(112,Math.min(width/2,height-100)));var item=stack(prop);
            if(!item.isEmpty()){var pose=g.pose();pose.pushMatrix();try{pose.translate(cx-size/2f,(height-size)/2f);pose.scale(size/16f,size/16f);g.item(item,0,0);}finally{pose.popMatrix();}}
            g.centeredText(font,Component.literal("Exact held model • local visual only"),cx,height-46,0xffa5bbd6);super.extractRenderState(g,mx,my,delta);
        }
        @Override public boolean isPauseScreen(){return false;}
    }
}
