package uk.bendiebuildstudios.partygames;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.nio.file.Path;
import java.util.*;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Named local shop sabers are exact held-item snapshots, not synthesized art. */
final class RideCustomSabers {
    private static final Path FILE=FabricLoader.getInstance().getConfigDir().resolve("partygames-ride-custom-sabers.properties");
    private static Map<String,RideCustomSaberData.Pair> models=Map.of();
    private static final Map<String,ItemStack> decoded=new HashMap<>();
    private static final Map<String,Long> retry=new HashMap<>();
    private static boolean loaded,loadFailed;
    private static Object world;
    private RideCustomSabers(){}
    private static void load(){if(loaded)return;loaded=true;try{models=RideCustomSaberData.load(FILE);}catch(Exception e){loadFailed=true;}}
    private static int feedback(FabricClientCommandSource src,String text,boolean ok){src.sendFeedback(Component.literal((ok?"§a":"§c")+text));return ok?1:0;}
    static LiteralArgumentBuilder<FabricClientCommandSource> commands(){
        var root=ClientCommands.literal("saber");
        String[] hands={"both","red","blue"};
        for(int i=0;i<hands.length;i++){
            final int side=i-1;
            root.then(ClientCommands.literal(hands[i]).then(ClientCommands.argument("name",StringArgumentType.greedyString()).executes(c->capture(side,StringArgumentType.getString(c,"name"),c.getSource()))));
        }
        return root;
    }
    private static int capture(int side,String name,FabricClientCommandSource src){
        load();if(loadFailed)return feedback(src,"Personal Saber shop could not be read; no previous items were changed.",false);
        if(PartyRhythmRide.active())return feedback(src,"Finish the ride before registering a saber.",false);
        var mc=Minecraft.getInstance();if(mc.player==null||mc.level==null)return feedback(src,"Join the world and hold your actual custom item first.",false);
        try{name=RideCustomSaberData.cleanName(name);}catch(IllegalArgumentException e){return feedback(src,e.getMessage(),false);}
        var snap=RideCosmeticSnapshot.capture(mc.player.getMainHandItem());if(!snap.ok())return feedback(src,snap.error(),false);
        Map<String,RideCustomSaberData.Pair> next;
        try{next=RideCustomSaberData.update(models,name,side,snap.model());}catch(IllegalArgumentException e){return feedback(src,e.getMessage(),false);}
        try{RideCustomSaberData.save(FILE,next);}catch(Exception e){return feedback(src,"Could not save the new saber. Previous models were kept.",false);}
        models=next;decoded.clear();retry.clear();refresh();decoded.put(snap.model(),snap.live().copyWithCount(1));
        return feedback(src,"Saved "+name+" ("+(side==-1?"both hands":side==0?"red hand":"blue hand")+"). Find it free in the Saber shop and Equip. Reuse the same name for the other hand.",true);
    }
    static boolean registered(RideShop.Product p){return p!=null&&registered(p.id());}
    static boolean registered(String id){load();return id!=null&&models.containsKey(id);}
    private static RideShop.Product product(RideCustomSaberData.Pair pair){
        String desc=!pair.red().isEmpty()&&!pair.blue().isEmpty()?"Both hands • saved held-item models":pair.red().isEmpty()?"Blue hand • saved held-item model":"Red hand • saved held-item model";
        return new RideShop.Product(pair.id(),RideShop.Category.SABER,pair.name(),desc,0,0xffff355b,0xff31b8ff,null,"");
    }
    static RideShop.Product product(String id){load();var pair=models.get(id);return pair==null?null:product(pair);}
    static List<RideShop.Product> products(){
        load();return models.values().stream().map(RideCustomSabers::product).sorted(Comparator.comparing(RideShop.Product::name,String.CASE_INSENSITIVE_ORDER)).toList();
    }
    private static void refresh(){var mc=Minecraft.getInstance();if(world!=mc.level){world=mc.level;decoded.clear();retry.clear();}}
    static ItemStack stack(String id,int side){
        load();refresh();if(world==null||side<0||side>1)return ItemStack.EMPTY;
        var pair=models.get(id);if(pair==null)return ItemStack.EMPTY;String model=pair.model(side);if(model.isEmpty())return ItemStack.EMPTY;
        ItemStack cached=decoded.get(model);if(cached!=null)return cached;
        long now=System.currentTimeMillis();if(now<retry.getOrDefault(model,0L))return ItemStack.EMPTY;
        ItemStack result=RideCosmeticSnapshot.decode(model);
        if(result.isEmpty()){retry.put(model,now+2500);return ItemStack.EMPTY;}
        decoded.put(model,result);retry.remove(model);return result;
    }
    static ItemStack preview(RideShop.Product p,int side){var item=p==null?ItemStack.EMPTY:stack(p.id(),side);return item.isEmpty()?ItemStack.EMPTY:item.copyWithCount(1);}
}
