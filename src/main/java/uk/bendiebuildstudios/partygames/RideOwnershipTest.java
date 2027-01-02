package uk.bendiebuildstudios.partygames;

import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** Explicit developer-only reversible test reset. This command never deletes files. */
final class RideOwnershipTest {
    private RideOwnershipTest(){}
    private record Pending(UUID player,boolean dev,RideOwnershipMask.Plan plan,long expires){}
    private static Pending pending;
    static LiteralArgumentBuilder<FabricClientCommandSource> commands(){
        return ClientCommands.literal("ownership").requires(src->PartyGamesClient.authorizedDeveloper())
            .executes(c->status(c.getSource()))
            .then(ClientCommands.literal("preview").executes(c->preview(c.getSource())))
            .then(ClientCommands.literal("confirm").executes(c->confirm(c.getSource())))
            .then(ClientCommands.literal("undo").executes(c->undo(c.getSource())))
            .then(ClientCommands.literal("status").executes(c->status(c.getSource())));
    }
    private static int say(FabricClientCommandSource src,String text,boolean ok){src.sendFeedback(Component.literal((ok?"§a":"§c")+text));return ok?1:0;}
    private static boolean permitted(){return PartyGamesClient.authorizedDeveloper()&&Minecraft.getInstance().player!=null;}
    private static boolean ready(FabricClientCommandSource src){
        if(!permitted()){say(src,"Developer account required.",false);return false;}
        if(PartyRhythmRide.active()||PartyRhythmRide.librarySyncing()){say(src,"Stop the ride or library sync first.",false);return false;}
        if(CosmeticProfile.anyPlunderActive()){say(src,"Wait for the existing Plunder token to end before changing the shop test.",false);return false;}
        return true;
    }
    private static Set<String> paidIds(){
        var ids=new TreeSet<String>();
        for(var c:RideShop.Category.values())for(var p:RideShop.products(c))
            if(p.price()>0&&RideOwnershipMask.rideId(p.id()))ids.add(p.id());
        return Set.copyOf(ids);
    }
    private static String profile(){return CosmeticProfile.developerMode()?"developer sandbox":"regular player profile";}
    private static int status(FabricClientCommandSource src){
        if(!permitted())return say(src,"Developer account required.",false);
        var ids=CosmeticProfile.rideTestIds();
        if(!CosmeticProfile.rideTestActive())return say(src,"No Ride-only testing reset active in your "+profile()+". /ride ownership preview",true);
        long songs=ids.stream().filter(id->id.startsWith("ride_song_")).count();
        return say(src,"Ride-only test active • "+songs+" songs / "+(ids.size()-songs)+" cosmetics masked in "+profile()+". Use /plunder to test or /ride ownership undo. Permanent receipts are intact.",true);
    }
    private static int preview(FabricClientCommandSource src){
        pending=null;if(!ready(src))return 0;
        if(CosmeticProfile.rideTestActive())return say(src,"A Ride test reset already exists. Use /ride ownership status or undo first.",false);
        PartyRhythmRide.refreshSongLibrary();
        var plan=CosmeticProfile.rideOwnershipPlan(paidIds());
        if(plan.ids().isEmpty())return say(src,"No eligible paid Ride ownership to mask. "+plan.protectedCount()+" known permanent reward(s) preserved.",true);
        pending=new Pending(Minecraft.getInstance().player.getUUID(),CosmeticProfile.developerMode(),plan,System.nanoTime()+TimeUnit.SECONDS.toNanos(60));
        say(src,"Preview • "+plan.songs()+" paid songs and "+plan.cosmetics()+" paid Ride cosmetics will become available for temporary Plunder purchases in your "+profile()+". "+plan.protectedCount()+" known permanent rewards excluded.",true);
        return say(src,"Nothing is deleted or charged. Other games, chart/audio/lyrics/cover files and underlying receipts are unchanged. To approve within 60 seconds: /ride ownership confirm. Restore later with /ride ownership undo.",true);
    }
    private static int confirm(FabricClientCommandSource src){
        if(!ready(src))return 0;
        var p=pending;pending=null;
        if(p==null||System.nanoTime()>p.expires||!p.player.equals(Minecraft.getInstance().player.getUUID())||p.dev!=CosmeticProfile.developerMode())return say(src,"Preview expired or profile changed. Use /ride ownership preview again.",false);
        PartyRhythmRide.refreshSongLibrary();
        if(!CosmeticProfile.applyRideOwnershipMask(paidIds(),p.plan))return say(src,"Ownership changed, a test already exists, or saving failed. No change applied; preview again.",false);
        PartyRhythmRide.refreshSongLibrary();
        return say(src,"Ride test reset active: "+p.plan.songs()+" songs, "+p.plan.cosmetics()+" cosmetics. Type /plunder to purchase temporarily. /ride ownership undo restores the prior state.",true);
    }
    private static int undo(FabricClientCommandSource src){
        pending=null;if(!ready(src))return 0;
        if(!CosmeticProfile.undoRideOwnershipMask())return say(src,"No active test reset, or save failed; no permanent ownership changed.",false);
        PartyRhythmRide.refreshSongLibrary();
        return say(src,"Original Ride ownership/equipment restored. Currency, permanent rewards and other games were not changed.",true);
    }
}
