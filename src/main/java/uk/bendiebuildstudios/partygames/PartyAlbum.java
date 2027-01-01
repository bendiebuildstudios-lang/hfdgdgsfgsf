package uk.bendiebuildstudios.partygames;

import com.google.gson.*;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Explicitly equipped, client-only album sleeves. Never changes the player's actual
 * inventory or sends server use-item packets. One installed clip per right-click,
 * picked independently with replacement; fixed configured maximum duration.
 */
public final class PartyAlbum {
    private static final String AUDIO_NS="party_album";
    private static final Map<String,AlbumCatalog.Album> albums=new LinkedHashMap<>();
    private static final Random random=new Random();
    private static boolean loaded,party,remote,heldClick;
    private static Object world;
    private static String equipped="";
    private static int slot=-1;
    private static ItemStack original=ItemStack.EMPTY,visual=ItemStack.EMPTY;
    private static SimpleSoundInstance playback;
    private static long stopAt,lastPress,lastRemote;
    private PartyAlbum(){}

    private static Path file(){return Minecraft.getInstance().gameDirectory.toPath().resolve("config/partygames-albums.json");}
    private static void load(){
        if(loaded)return;loaded=true;for(var a:AlbumCatalog.defaults())albums.put(a.id(),a);
        try{
            Path p=file();if(!Files.isRegularFile(p)||Files.size(p)>1_200_000)return;
            var json=JsonParser.parseString(Files.readString(p,StandardCharsets.UTF_8)).getAsJsonObject();
            if(!json.has("albums"))return;
            for(var value:json.getAsJsonArray("albums")){
                if(albums.size()>=AlbumCatalog.MAX_ALBUMS)break;
                try{
                    var data=value.getAsJsonObject();String id=data.get("id").getAsString();
                    var tracks=new ArrayList<AlbumCatalog.Track>();
                    for(var t:data.getAsJsonArray("tracks")){
                        var obj=t.getAsJsonObject();
                        tracks.add(new AlbumCatalog.Track(obj.get("slot").getAsInt(),obj.get("title").getAsString()));
                    }
                    var a=new AlbumCatalog.Album(id,data.get("title").getAsString(),data.get("seconds").getAsInt(),tracks,data.has("boundModel")?data.get("boundModel").getAsString():"");
                    albums.put(id,a);
                }catch(RuntimeException ignored){}
            }
        }catch(Exception ignored){}
    }
    private static boolean save(){
        try{
            var root=new JsonObject();var list=new JsonArray();
            for(var a:albums.values()){
                var obj=new JsonObject();obj.addProperty("id",a.id());obj.addProperty("title",a.title());obj.addProperty("seconds",a.seconds());
                if(!a.boundModel().isBlank())obj.addProperty("boundModel",a.boundModel());
                var arr=new JsonArray();for(var t:a.tracks()){var tr=new JsonObject();tr.addProperty("slot",t.slot());tr.addProperty("title",t.title());arr.add(tr);}
                obj.add("tracks",arr);list.add(obj);
            }
            root.add("albums",list);Path p=file(),tmp=p.resolveSibling(p.getFileName()+".tmp");
            Files.createDirectories(p.getParent());Files.writeString(tmp,root.toString(),StandardCharsets.UTF_8);
            try{Files.move(tmp,p,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}
            catch(AtomicMoveNotSupportedException ex){Files.move(tmp,p,StandardCopyOption.REPLACE_EXISTING);}
            return true;
        }catch(Exception ex){return false;}
    }
    private static boolean update(AlbumCatalog.Album a){
        var old=albums.put(a.id(),a);if(save()){if(equipped.equals(a.id()))visual=makeVisual(a);return true;}
        if(old==null)albums.remove(a.id());else albums.put(a.id(),old);return false;
    }
    private static String id(String raw){return raw.toLowerCase(Locale.ROOT);}
    private static AlbumCatalog.Album find(String raw){load();return albums.get(id(raw));}
    private static int say(FabricClientCommandSource src,String text,boolean ok){src.sendFeedback(Component.literal((ok?"§a":"§c")+text));return ok?1:0;}
    private static void message(String text){var p=Minecraft.getInstance().player;if(p!=null)p.sendSystemMessage(Component.literal(text));}
    private static boolean conflict(){
        return SharedPartyGame.busy()||WorldGameExclusivity.active()||PartyParade.active()||PartyNightShow.active()||PartyStageShow.active()||BendieFireworkLauncher.equipped();
    }
    private static void resetWorld(){
        var mc=Minecraft.getInstance();
        if(world!=mc.level){world=mc.level;stop();unequip();party=false;lastRemote=lastPress=0;}
    }
    private static ItemStack makeVisual(AlbumCatalog.Album a){
        if(!a.boundModel().isBlank()){
            var item=HeldModel.decode(a.boundModel(),"");if(!item.isEmpty())return item;
        }
        var item=new ItemStack(Items.PAPER);
        item.set(DataComponents.ITEM_MODEL,Identifier.fromNamespaceAndPath(AUDIO_NS,"albums/"+AlbumCatalog.cover(a.id())));
        item.set(DataComponents.CUSTOM_NAME,Component.literal(a.title()+" Album"));
        return item;
    }
    private static int equip(String raw,FabricClientCommandSource src){
        resetWorld();var a=find(raw);var mc=Minecraft.getInstance();
        if(a==null)return say(src,"Unknown album. Use /album list.",false);
        if(mc.player==null||mc.level==null||conflict())return say(src,"Leave the current game first.",false);
        stop();equipped=a.id();slot=mc.player.getInventory().getSelectedSlot();
        original=mc.player.getMainHandItem().copy();visual=makeVisual(a);lastPress=0;
        return say(src,"Equipped "+a.title()+" Album on your current hotbar slot. Right-click for one random clip. /album unequip restores the real held view.",true);
    }
    private static boolean sameSlot(){
        var mc=Minecraft.getInstance();
        return mc.player!=null&&mc.level!=null&&mc.level==world&&slot==mc.player.getInventory().getSelectedSlot()
            &&ItemStack.isSameItemSameComponents(original,mc.player.getMainHandItem());
    }
    public static boolean equipped(){return !equipped.isEmpty()&&sameSlot()&&!conflict();}
    /** Null means the regular renderer must retain its actual item unchanged. */
    public static ItemStack heldStack(){return equipped()?visual:null;}
    private static void unequip(){equipped="";slot=-1;heldClick=false;original=visual=ItemStack.EMPTY;}
    private static void stop(){
        if(playback!=null)Minecraft.getInstance().getSoundManager().stop(playback);
        playback=null;stopAt=0;remote=false;
    }
    public static void tick(Minecraft mc){
        resetWorld();
        if(!mc.options.keyUse.isDown())heldClick=false;
        if(!equipped.isEmpty()&&(conflict()||!sameSlot())){unequip();stop();}
        if(playback!=null&&(conflict()||System.currentTimeMillis()>=stopAt)){stop();}
        if(!PartyGamesRelayClient.hasPartyMembership()){party=false;if(remote)stop();}
    }
    private static Identifier event(AlbumCatalog.Album a,AlbumCatalog.Track t){
        return Identifier.fromNamespaceAndPath(AUDIO_NS,AlbumCatalog.resource(a.id(),t.slot()));
    }
    private static boolean installed(AlbumCatalog.Album a,AlbumCatalog.Track t){
        var path="sounds/"+AlbumCatalog.resource(a.id(),t.slot())+".ogg";
        return Minecraft.getInstance().getResourceManager().getResource(Identifier.fromNamespaceAndPath(AUDIO_NS,path)).isPresent();
    }
    private static List<AlbumCatalog.Track> installed(AlbumCatalog.Album a){return a.tracks().stream().filter(t->installed(a,t)).toList();}
    private static boolean play(AlbumCatalog.Album a,AlbumCatalog.Track t,boolean received){
        if(!installed(a,t))return false;
        stop();
        playback=SimpleSoundInstance.forUI(SoundEvent.createVariableRangeEvent(event(a,t)),1f,1f);
        Minecraft.getInstance().getSoundManager().play(playback);stopAt=System.currentTimeMillis()+1000L*a.seconds();remote=received;
        message("§b♪ "+a.title()+" §7• "+t.title()+" §8("+a.seconds()+"s clip, "+(received?"party":"local")+")");
        return true;
    }
    public static boolean intercept(){
        if(!equipped()||Minecraft.getInstance().gui.screen()!=null)return false;
        long now=System.currentTimeMillis();if(heldClick)return true;heldClick=true;if(now-lastPress<100)return true;lastPress=now;
        playRandom();return true;
    }
    private static boolean playRandom(){
        if(!equipped())return false;
        var a=find(equipped);if(a==null)return false;
        var t=AlbumCatalog.choose(installed(a),random::nextInt);
        if(t==null){message("§eNo supplied audio clips installed for "+a.title()+". Use /album info "+a.id()+" for the exact track slots.");return false;}
        if(!play(a,t,false))return false;
        if(party&&PartyGamesRelayClient.hasPartyMembership()){
            var mc=Minecraft.getInstance();var data=new JsonObject();
            data.addProperty("album",a.id());data.addProperty("slot",t.slot());data.addProperty("seconds",a.seconds());
            data.addProperty("dimension",mc.level.dimension().toString());
            PartyGamesRelayClient.sendAlbumEvent(data);
        }
        return true;
    }
    /** Receives only a clip selection, never audio data, URLs, commands or files. */
    public static void receive(String actor,JsonObject data){
        try{
            resetWorld();var mc=Minecraft.getInstance();
            if(!party||mc.level==null||mc.player==null||conflict()||!PartyGamesRelayClient.hasPartyMembership()||actor.equals(PartyGamesRelayClient.playerId())||data.size()!=4)return;
            if(!mc.level.dimension().toString().equals(data.get("dimension").getAsString()))return;
            var p=PartyGamesRelayClient.players().stream().filter(x->x.id().equals(actor)).findFirst().orElse(null);
            if(p==null||p.uuid()==null||p.uuid().isBlank())return;
            UUID uuid=UUID.fromString(p.uuid());
            if(mc.level.players().stream().noneMatch(x->x.getUUID().equals(uuid)&&x.position().distanceToSqr(mc.player.position())<=1024))return;
            var a=find(data.get("album").getAsString());if(a==null||a.seconds()!=data.get("seconds").getAsInt())return;
            int requested=data.get("slot").getAsInt();var t=a.tracks().stream().filter(x->x.slot()==requested).findFirst().orElse(null);
            long now=System.currentTimeMillis();if(t==null||now-lastRemote<1500||playback!=null&&now<stopAt)return;
            if(play(a,t,true))lastRemote=now;
        }catch(RuntimeException ignored){}
    }
    private static int info(String raw,FabricClientCommandSource src){
        var a=find(raw);if(a==null)return say(src,"Unknown album.",false);
        say(src,a.title()+" • "+a.seconds()+"s fixed clip duration • "+installed(a).size()+"/"+a.tracks().size()+" local clips available.",true);
        for(var t:a.tracks())src.sendFeedback(Component.literal((installed(a,t)?"§a✓ ":"§eMissing: ")+t.slot()+" • "+t.title()+" • "+AUDIO_NS+":sounds/"+AlbumCatalog.resource(a.id(),t.slot())+".ogg"));
        return 1;
    }
    public static LiteralArgumentBuilder<FabricClientCommandSource> commands(){
        return ClientCommands.literal("album").executes(c->{load();return say(c.getSource(),"/album list | equip <id> | info <id> | stop | unequip | party on/off",true);})
            .then(ClientCommands.literal("list").executes(c->{load();for(var a:albums.values())c.getSource().sendFeedback(Component.literal("§b"+a.id()+" §7• "+a.title()+" • "+installed(a).size()+"/"+a.tracks().size()+" clips"));return 1;}))
            .then(ClientCommands.literal("info").then(ClientCommands.argument("id",StringArgumentType.word()).executes(c->info(StringArgumentType.getString(c,"id"),c.getSource()))))
            .then(ClientCommands.literal("equip").then(ClientCommands.argument("id",StringArgumentType.word()).executes(c->equip(StringArgumentType.getString(c,"id"),c.getSource()))))
            .then(ClientCommands.literal("play").executes(c->playRandom()?1:say(c.getSource(),"Equip an album with installed clips first.",false)))
            .then(ClientCommands.literal("stop").executes(c->{stop();return say(c.getSource(),"Album stopped.",true);}))
            .then(ClientCommands.literal("unequip").executes(c->{stop();unequip();return say(c.getSource(),"Album unequipped. Real held item view restored.",true);}))
            .then(ClientCommands.literal("party")
                .then(ClientCommands.literal("on").executes(c->{resetWorld();if(!PartyGamesRelayClient.hasPartyMembership())return say(c.getSource(),"Join a modded party first.",false);party=true;return say(c.getSource(),"Nearby modded party members with party album playback enabled and matching clips may hear your selection.",true);}))
                .then(ClientCommands.literal("off").executes(c->{party=false;if(remote)stop();return say(c.getSource(),"Party album playback disabled. Local only.",true); })))
            .then(ClientCommands.literal("create").then(ClientCommands.argument("id",StringArgumentType.word()).then(ClientCommands.argument("title",StringArgumentType.greedyString()).executes(c->{
                load();String id=id(StringArgumentType.getString(c,"id")),title=StringArgumentType.getString(c,"title");
                if(!AlbumCatalog.validId(id)||!AlbumCatalog.validTitle(title)||albums.containsKey(id)||albums.size()>=AlbumCatalog.MAX_ALBUMS)return say(c.getSource(),"Invalid or existing album ID, title, or album limit reached.",false);
                return say(c.getSource(),"Created "+title+" with no audio. Add named slots using /album track "+id+" <slot> <title>.",update(new AlbumCatalog.Album(id,title,AlbumCatalog.DEFAULT_SECONDS,List.of(),"")));
            }))))
            .then(ClientCommands.literal("track").then(ClientCommands.argument("id",StringArgumentType.word()).then(ClientCommands.argument("slot",IntegerArgumentType.integer(1,AlbumCatalog.MAX_TRACKS)).then(ClientCommands.argument("title",StringArgumentType.greedyString()).executes(c->{
                var a=find(StringArgumentType.getString(c,"id"));String title=StringArgumentType.getString(c,"title");if(a==null||!AlbumCatalog.validTitle(title))return say(c.getSource(),"Invalid album or track title.",false);
                return say(c.getSource(),"Track metadata saved. Supply your exact clip at the path shown in /album info "+a.id()+".",update(a.track(IntegerArgumentType.getInteger(c,"slot"),title)));
            })))))
            .then(ClientCommands.literal("length").then(ClientCommands.argument("id",StringArgumentType.word()).then(ClientCommands.argument("seconds",IntegerArgumentType.integer(1,60)).executes(c->{
                var a=find(StringArgumentType.getString(c,"id"));if(a==null)return say(c.getSource(),"Unknown album.",false);
                return say(c.getSource(),"Fixed duration updated. Use matching-length supplied clips; shorter clips are not padded.",update(a.duration(IntegerArgumentType.getInteger(c,"seconds"))));
            }))))
            .then(ClientCommands.literal("bind").then(ClientCommands.argument("id",StringArgumentType.word()).executes(c->{
                var a=find(StringArgumentType.getString(c,"id"));var p=Minecraft.getInstance().player;
                if(a==null||p==null||p.getMainHandItem().isEmpty())return say(c.getSource(),"Hold the item appearance to capture and specify an album ID.",false);
                String model=HeldModel.encode(p.getMainHandItem());
                if(model.isBlank()||model.length()>32768)return say(c.getSource(),"Could not safely capture this item.",false);
                return say(c.getSource(),"Saved held-item appearance for the virtual album; server item unchanged.",update(a.model(model)));
            })))
            .then(ClientCommands.literal("cover").then(ClientCommands.argument("id",StringArgumentType.word()).executes(c->{
                var a=find(StringArgumentType.getString(c,"id"));if(a==null)return say(c.getSource(),"Unknown album.",false);
                return say(c.getSource(),"Reset to original album sleeve.",update(a.model("")));
            })));
    }
}
