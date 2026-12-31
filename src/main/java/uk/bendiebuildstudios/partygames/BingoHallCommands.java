package uk.bendiebuildstudios.partygames;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.tree.CommandNode;
import java.util.List;
import java.util.function.ToIntFunction;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.commands.SharedSuggestionProvider;

/** Named Bingo hall editing. Every command is under the developer-only /bmap root. */
final class BingoHallCommands {
    private BingoHallCommands() {}
    private static RequiredArgumentBuilder<FabricClientCommandSource,String> hall(){
        return ClientCommands.argument("hall",StringArgumentType.word())
            .suggests((c,b)->SharedSuggestionProvider.suggest(BingoHallManager.hallNames(),b));
    }
    private static String target(CommandContext<FabricClientCommandSource> c){
        return StringArgumentType.getString(c,"hall");
    }
    private static int withHall(CommandContext<FabricClientCommandSource> c,ToIntFunction<FabricClientCommandSource> edit){
        return BingoHallManager.selectForSetup(target(c),c.getSource())?edit.applyAsInt(c.getSource()):0;
    }
    private static RequiredArgumentBuilder<FabricClientCommandSource,String> choice(String name,String... values){
        return ClientCommands.argument(name,StringArgumentType.word())
            .suggests((c,b)->SharedSuggestionProvider.suggest(List.of(values),b));
    }
    private static LiteralArgumentBuilder<FabricClientCommandSource> alias(String name,CommandNode<FabricClientCommandSource> node){
        var out=ClientCommands.literal(name).requires(node.getRequirement());
        if(node.getCommand()!=null)out.executes(node.getCommand());
        for(var child:node.getChildren())out.then(child);
        return out;
    }
    private static void extend(CommandNode<FabricClientCommandSource> node,ToIntFunction<FabricClientCommandSource> edit){
        node.addChild(hall().executes(c->withHall(c,edit)).build());
    }
    static void attach(CommandNode<FabricClientCommandSource> bmap){
        bmap.addChild(BingoCardTables.commands().build());
        var venue=bmap.getChild("hall");
        venue.addChild(ClientCommands.literal("auto").executes(c->BingoHallManager.auto(c.getSource())).build());
        venue.addChild(ClientCommands.literal("themes").executes(c->{c.getSource().sendFeedback(net.minecraft.network.chat.Component.literal("§eBingo theme templates: "+String.join(", ",BingoHallManager.themes())));return 1;}).build());
        for(String verb:List.of("theme","convert"))venue.addChild(ClientCommands.literal(verb).then(hall().then(ClientCommands.argument("theme",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(BingoHallManager.themes(),b)).executes(c->BingoHallManager.changeTheme(target(c),StringArgumentType.getString(c,"theme"),c.getSource())))).build());
        venue.getChild("create").getChild("name").addChild(ClientCommands.argument("theme",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(BingoHallManager.themes(),b)).executes(c->BingoHallManager.create(StringArgumentType.getString(c,"name"),StringArgumentType.getString(c,"theme"),c.getSource())).build());
        extend(venue.getChild("addwarp"),BingoHallManager::setWarpPoint);
        extend(venue.getChild("waypoint"),BingoHallManager::setWaypoint);
        extend(venue.getChild("track"),BingoHallManager::toggleWaypoint);
        venue.addChild(ClientCommands.literal("status").then(hall()
            .executes(c->BingoHallManager.status(target(c),c.getSource()))).build());
        venue.addChild(ClientCommands.literal("remove").then(hall().then(choice("point","waypoint","warp","all")
            .executes(c->BingoHallManager.removeRoutePoint(target(c),StringArgumentType.getString(c,"point"),c.getSource())))).build());
        for(String name:List.of("create","edit","use","list","waypoint","track","addwarp"))
            bmap.addChild(alias(name,venue.getChild(name)).build());
        bmap.addChild(alias("warp",venue.getChild("addwarp")).build());
        var travel=ClientCommands.literal("warpcommand").then(ClientCommands.argument("hall",StringArgumentType.word())
            .suggests((c,b)->{var names=new java.util.ArrayList<String>(BingoHallManager.hallNames());names.add("all");return SharedSuggestionProvider.suggest(names,b);})
            .then(ClientCommands.argument("command",StringArgumentType.greedyString())
                .executes(c->BingoHallManager.setTravelCommand(target(c),StringArgumentType.getString(c,"command"),c.getSource()))));
        venue.addChild(travel.build());
        bmap.addChild(alias("warpcommand",venue.getChild("warpcommand")).build());

        extend(bmap.getChild("setupnpc"),PartyBingoNpc::setup);
        extend(bmap.getChild("recordwalk"),PartyBingoNpc::recordWalk);
        extend(bmap.getChild("stopwalk"),PartyBingoNpc::stopWalk);
        extend(bmap.getChild("playwalk"),PartyBingoNpc::playWalk);
        extend(bmap.getChild("preview"),PartyBingoNpc::preview);
        for(String name:List.of("setbingolastfive","setbingohistory"))
            bmap.getChild(name).addChild(hall().executes(c->BingoHologramManager.setHistoryPosition(target(c),c.getSource())).build());
        bmap.getChild("setbingonumber").addChild(hall().executes(c->BingoHologramManager.setCurrentPosition(target(c),c.getSource())).build());

        var npc=ClientCommands.literal("npc");
        for(String[] pair:new String[][]{{"setup","setupnpc"},{"recordwalk","recordwalk"},{"stopwalk","stopwalk"},{"playwalk","playwalk"},{"preview","preview"}})
            npc.then(alias(pair[0],bmap.getChild(pair[1])));
        npc.then(ClientCommands.literal("name").then(hall().then(ClientCommands.argument("value",StringArgumentType.greedyString())
            .executes(c->withHall(c,s->PartyBingoNpc.setName(StringArgumentType.getString(c,"value"),s))))));
        npc.then(ClientCommands.literal("skin").then(hall().then(ClientCommands.argument("url",StringArgumentType.greedyString())
            .executes(c->withHall(c,s->PartyBingoNpc.setSkinConfig(StringArgumentType.getString(c,"url"),s))))));
        npc.then(ClientCommands.literal("mode").then(hall().then(choice("mode","british","american","arcade","image")
            .executes(c->withHall(c,s->PartyBingoNpc.setNameAndMode(PartyBingoNpc.name(),StringArgumentType.getString(c,"mode"),PartyBingoNpc.imageTheme(),s)))
            .then(choice("theme","food","disney","marvel","fortnite","pokemon","imaginefun")
                .executes(c->withHall(c,s->PartyBingoNpc.setNameAndMode(PartyBingoNpc.name(),StringArgumentType.getString(c,"mode"),StringArgumentType.getString(c,"theme"),s)))))));
        npc.then(ClientCommands.literal("hat").executes(c->PartyBingoNpc.setHat(c.getSource()))
            .then(hall().executes(c->withHall(c,PartyBingoNpc::setHat))));
        npc.then(ClientCommands.literal("clearhat").executes(c->PartyBingoNpc.clearHat(c.getSource()))
            .then(hall().executes(c->withHall(c,PartyBingoNpc::clearHat))));
        npc.then(ClientCommands.literal("remove").then(hall().then(choice("part","position","walk","skin","hat","all")
            .executes(c->withHall(c,s->PartyBingoNpc.remove(StringArgumentType.getString(c,"part"),s))))));
        bmap.addChild(npc.build());

        var hologram=ClientCommands.literal("hologram");
        hologram.then(ClientCommands.literal("number")
            .executes(c->BingoHologramManager.setCurrentPosition(c.getSource()))
            .then(hall().executes(c->BingoHologramManager.setCurrentPosition(target(c),c.getSource()))));
        hologram.then(ClientCommands.literal("history")
            .executes(c->BingoHologramManager.setHistoryPosition(c.getSource()))
            .then(hall().executes(c->BingoHologramManager.setHistoryPosition(target(c),c.getSource()))));
        hologram.then(ClientCommands.literal("preview").then(hall()
            .executes(c->BingoHologramManager.preview(target(c),"all",42,c.getSource()))
            .then(choice("display","all","number","history")
                .executes(c->BingoHologramManager.preview(target(c),StringArgumentType.getString(c,"display"),42,c.getSource()))
                .then(ClientCommands.argument("sample",IntegerArgumentType.integer(1,90))
                    .executes(c->BingoHologramManager.preview(target(c),StringArgumentType.getString(c,"display"),IntegerArgumentType.getInteger(c,"sample"),c.getSource()))))));
        hologram.then(ClientCommands.literal("remove").then(hall().then(choice("display","all","number","history")
            .executes(c->BingoHologramManager.remove(target(c),StringArgumentType.getString(c,"display"),c.getSource())))));
        hologram.then(ClientCommands.literal("status").then(hall()
            .executes(c->BingoHologramManager.status(target(c),c.getSource()))));
        hologram.then(ClientCommands.literal("stop").executes(c->BingoHologramManager.stopPreview(c.getSource())));
        bmap.addChild(hologram.build());

        var snow=bmap.getChild("disney").getChild("snowwoman");
        snow.addChild(ClientCommands.literal("skin").then(ClientCommands.argument("url",StringArgumentType.greedyString()).executes(context -> PartyDisneySnowWoman.setSkin(StringArgumentType.getString(context,"url"), context.getSource()))).build());
        extend(snow.getChild("set"),PartyDisneySnowWoman::setTarget);
        extend(snow.getChild("status"),PartyDisneySnowWoman::status);
        extend(snow.getChild("preview"),PartyDisneySnowWoman::preview);
        snow.getChild("part").addChild(hall().executes(c->withHall(c,s->PartyDisneySnowWoman.setPart(StringArgumentType.getString(c,"part"),s))).build());
    }
}
