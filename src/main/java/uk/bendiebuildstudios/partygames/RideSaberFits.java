package uk.bendiebuildstudios.partygames;

import java.nio.file.Path;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** Client-only item pose calibration; never changes inventory, note timing or gameplay. */
final class RideSaberFits {
    private static final Path FILE=FabricLoader.getInstance().getConfigDir().resolve("partygames-ride-saber-fits.properties");
    private static RideSaberFitData.State state=RideSaberFitData.EMPTY;
    private static boolean loaded,failed;
    private RideSaberFits(){}
    private static void load(){if(loaded)return;loaded=true;try{state=RideSaberFitData.load(FILE);}catch(Exception ex){failed=true;}}
    static RideSaberFitData.Fit get(boolean deadpool,int side){load();return state.get(deadpool,side);}
    static boolean previewActive(){return Minecraft.getInstance().gui.screen() instanceof PartyRideSaberFitScreen&&!PartyRhythmRide.active();}
    static boolean currentDeadpool(){return RideShop.deadpoolKatanasUnlocked()&&(previewActive()&&Minecraft.getInstance().gui.screen() instanceof PartyRideSaberFitScreen screen?screen.deadpool():PartyRhythmRide.currentTheme()==RideScenery.DEADPOOL);}
    static boolean set(boolean deadpool,int side,RideSaberFitData.Fit next){
        load();if(failed)return false;RideSaberFitData.State updated=state.with(deadpool,side,next);
        try{RideSaberFitData.save(FILE,updated);}catch(Exception ex){return false;}state=updated;return true;
    }
    static boolean mirror(boolean deadpool,int side){return set(deadpool,side,get(deadpool,1-side).mirror());}
    /** Camera-space position and size transform reserved for the item renderer only. */
    static boolean push(PoseStack pose,int side){
        RideSaberFitData.Fit f=get(currentDeadpool(),side);if(f.equals(RideSaberFitData.DEFAULT))return false;
        pose.pushPose();pose.translate(f.x(),f.y(),f.z());
        // Pivot about the vanilla idle first-person hand position instead of the camera origin.
        double anchorX=side==0?-.56:.56,anchorY=-.52,anchorZ=-.72;
        pose.translate(anchorX,anchorY,anchorZ);
        pose.mulPose(Axis.XP.rotationDegrees((float)f.pitch()));pose.mulPose(Axis.YP.rotationDegrees((float)f.yaw()));pose.mulPose(Axis.ZP.rotationDegrees((float)f.roll()));
        float size=(float)f.scale();pose.scale(size,size,size);pose.translate(-anchorX,-anchorY,-anchorZ);return true;
    }
    private static int open(FabricClientCommandSource source,boolean deadpool,int side){
        if(deadpool&&!RideShop.deadpoolKatanasUnlocked()){source.sendFeedback(Component.literal("§cOwn the Deadpool Pack and complete Bye Bye Bye with zero misses to unlock katanas."));return 0;}
        if(PartyRhythmRide.active()||PartyGameLeave.anyGame()){source.sendFeedback(Component.literal("§cStop the current game before adjusting sabers."));return 0;}
        var mc=Minecraft.getInstance();if(mc.player==null||mc.level==null){source.sendFeedback(Component.literal("§cJoin a world to preview sabers."));return 0;}
        return PartyGamesClient.deferCommandScreen(()->Minecraft.getInstance().gui.setScreen(new PartyRideSaberFitScreen(deadpool,side)));
    }
    static LiteralArgumentBuilder<FabricClientCommandSource> commands(){
        var root=ClientCommands.literal("fit").executes(c->open(c.getSource(),PartyRhythmRide.currentTheme()==RideScenery.DEADPOOL,0));
        root.then(ClientCommands.literal("red").executes(c->open(c.getSource(),PartyRhythmRide.currentTheme()==RideScenery.DEADPOOL,0)));
        root.then(ClientCommands.literal("blue").executes(c->open(c.getSource(),PartyRhythmRide.currentTheme()==RideScenery.DEADPOOL,1)));
        var general=ClientCommands.literal("general").executes(c->open(c.getSource(),false,0));
        var deadpool=ClientCommands.literal("deadpool").executes(c->open(c.getSource(),true,0));
        general.then(ClientCommands.literal("red").executes(c->open(c.getSource(),false,0))).then(ClientCommands.literal("blue").executes(c->open(c.getSource(),false,1)));
        deadpool.then(ClientCommands.literal("red").executes(c->open(c.getSource(),true,0))).then(ClientCommands.literal("blue").executes(c->open(c.getSource(),true,1)));
        return root.then(general).then(deadpool);
    }
}
