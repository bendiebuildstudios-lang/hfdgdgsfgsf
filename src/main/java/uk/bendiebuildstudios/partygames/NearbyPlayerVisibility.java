package uk.bendiebuildstudios.partygames;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.SharedSuggestionProvider;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/** A local rendering filter. Does not modify entities, send packets, or affect server gameplay. */
public final class NearbyPlayerVisibility {
    private static java.lang.ref.WeakReference<ClientLevel> hiddenWorld=new java.lang.ref.WeakReference<>(null);
    private static final Set<String> shown=new LinkedHashSet<>();
    private static int radius=0; // zero means all loaded remote players
    private NearbyPlayerVisibility(){}
    private static boolean enabled(){var mc=Minecraft.getInstance();return mc.level!=null&&hiddenWorld.get()==mc.level;}
    public static boolean hides(Entity entity){
        var mc=Minecraft.getInstance();
        if(!enabled()||mc.player==null||!(entity instanceof Player player)||player==mc.player||!mc.level.players().contains(player))return false;
        if(shown.contains(player.getGameProfile().name().toLowerCase(Locale.ROOT)))return false;
        return radius==0||player.distanceToSqr(mc.player)<=(double)radius*radius;
    }
    private static int set(FabricClientCommandSource source,boolean hide,int blocks){
        var mc=Minecraft.getInstance();
        if(hide&&(mc.level==null||mc.player==null)){source.sendFeedback(Component.literal("§eEnter a world first."));return 0;}
        if(!hide||!enabled())shown.clear();
        hiddenWorld=new java.lang.ref.WeakReference<>(hide?mc.level:null);radius=hide?blocks:0;
        source.sendFeedback(Component.literal(hide?"§aHidden "+(blocks==0?"all nearby players":("players within "+blocks+" blocks"))+" on your client only. /showplayers to restore.":"§aNearby players are visible again."));
        return 1;
    }
    private static int showOne(FabricClientCommandSource source,String name,boolean reveal){
        if(!enabled()){source.sendFeedback(Component.literal("§eHide nearby players first with /hideplayers."));return 0;}
        String key=name.toLowerCase(Locale.ROOT);
        if(reveal){shown.add(key);source.sendFeedback(Component.literal("§a"+name+" is visible. Everyone else remains filtered."));}
        else{shown.remove(key);source.sendFeedback(Component.literal("§a"+name+" follows the nearby-player filter again."));}
        return 1;
    }
    private static com.mojang.brigadier.builder.RequiredArgumentBuilder<FabricClientCommandSource,String> playerArg(boolean reveal){
        return ClientCommands.argument("player",StringArgumentType.word()).suggests((c,b)->{
            var connection=Minecraft.getInstance().getConnection();
            return SharedSuggestionProvider.suggest(connection==null?java.util.List.<String>of():connection.getOnlinePlayers().stream().map(p->p.getProfile().name()).toList(),b);
        }).executes(c->showOne(c.getSource(),StringArgumentType.getString(c,"player"),reveal));
    }
    public static LiteralArgumentBuilder<FabricClientCommandSource> hideCommand(){
        return ClientCommands.literal("hideplayers")
            .executes(c->set(c.getSource(),!enabled(),0))
            .then(ClientCommands.literal("on").executes(c->set(c.getSource(),true,0)))
            .then(ClientCommands.literal("off").executes(c->set(c.getSource(),false,0)))
            .then(ClientCommands.literal("player").then(playerArg(false)))
            .then(ClientCommands.argument("radius",IntegerArgumentType.integer(1,256)).executes(c->set(c.getSource(),true,IntegerArgumentType.getInteger(c,"radius"))));
    }
    public static LiteralArgumentBuilder<FabricClientCommandSource> showCommand(){
        return ClientCommands.literal("showplayers").executes(c->set(c.getSource(),false,0)).then(playerArg(true));
    }
    public static LiteralArgumentBuilder<FabricClientCommandSource> unhideCommand(){
        return ClientCommands.literal("unhideplayer").then(playerArg(true));
    }
}
