package uk.bendiebuildstudios.partygames;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** A single cosmetic for the existing virtual HG/BR gun projectile, independent from damage and loot. */
final class HungerBulletCosmetic {
    private static final Path FILE=FabricLoader.getInstance().getConfigDir().resolve("partygames-hg-bullet.txt");
    // One bounded cosmetic in the multiplayer round snapshot, not repeated for each weapon.
    private static final int MAX_MODEL=8192;
    private static String saved="",round="";
    private static boolean loaded;
    private static Object decodedLevel;
    private static ItemStack decoded=ItemStack.EMPTY;
    private static long retryAt;
    private HungerBulletCosmetic(){}
    private static boolean valid(String model){return model!=null&&(model.isEmpty()||model.startsWith("nbt64:")&&model.length()<=MAX_MODEL);}
    private static void load(){
        if(loaded)return;loaded=true;
        try{if(Files.isRegularFile(FILE)&&Files.size(FILE)<=MAX_MODEL){String value=Files.readString(FILE);if(valid(value))saved=value;}}catch(Exception ignored){}
    }
    private static boolean save(String value){
        try{
            Files.createDirectories(FILE.getParent());Path tmp=FILE.resolveSibling(FILE.getFileName()+".tmp");Files.writeString(tmp,value);
            try{Files.move(tmp,FILE,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}
            catch(java.nio.file.AtomicMoveNotSupportedException ex){Files.move(tmp,FILE,StandardCopyOption.REPLACE_EXISTING);}
            saved=value;loaded=true;return true;
        }catch(Exception ignored){return false;}
    }
    private static int feedback(FabricClientCommandSource src,String msg,boolean ok){src.sendFeedback(Component.literal((ok?"§a":"§c")+msg));return ok?1:0;}
    static int capture(FabricClientCommandSource src){
        if(!PartyGamesClient.authorizedDeveloper())return feedback(src,"Developer access required.",false);
        var c=Minecraft.getInstance();if(c.player==null||c.level==null||c.player.getMainHandItem().isEmpty())return feedback(src,"Hold the item you want to use as the visual bullet.",false);
        var model=RideCosmeticSnapshot.capture(c.player.getMainHandItem());
        if(!model.ok())return feedback(src,model.error(),false);
        if(!valid(model.model()))return feedback(src,"The exact bullet cosmetic is too large to share in a game.",false);
        if(!save(model.model()))return feedback(src,"Could not save the bullet cosmetic; previous selection unchanged.",false);
        boolean training=PartyMinigameState.hungerTraining();
        if(training){applySnapshot(saved);decoded=model.live();decodedLevel=c.level;}
        return feedback(src,"Saved "+c.player.getMainHandItem().getHoverName().getString()+" as the HG/BR visual bullet for all guns. "+(training?"Active in training now.":"Active from the next round."),true);
    }
    static int reset(FabricClientCommandSource src){
        if(!PartyGamesClient.authorizedDeveloper())return feedback(src,"Developer access required.",false);
        if(!save(""))return feedback(src,"Could not restore the default bullet.",false);
        if(PartyMinigameState.hungerTraining())applySnapshot("");
        return feedback(src,"Restored the default visual bullet.",true);
    }
    static void beginRound(){load();applySnapshot(saved);}
    static String snapshot(){return round;}
    static void applySnapshot(String model){
        String value=valid(model)?model:"";
        if(!round.equals(value)){round=value;decoded=ItemStack.EMPTY;decodedLevel=null;retryAt=0;}
    }
    static ItemStack preview(){
        var c=Minecraft.getInstance();
        if(round.isEmpty())return new ItemStack(Items.IRON_NUGGET);
        if(decodedLevel!=c.level){decodedLevel=c.level;decoded=ItemStack.EMPTY;retryAt=0;}
        long now=System.currentTimeMillis();
        if(decoded.isEmpty()&&now>=retryAt){retryAt=now+2000;decoded=RideCosmeticSnapshot.decode(round);}
        return decoded;
    }
}
