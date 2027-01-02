package uk.bendiebuildstudios.partygames;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.gui.screens.ChatScreen;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleTypes;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Style;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.SharedSuggestionProvider;
import java.util.List;
import net.minecraft.resources.Identifier;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class PartyGamesClient implements ClientModInitializer {
    // ChatScreen may close itself after sending a command. Defer screen changes
    // until the end of a client tick so its close cannot clear the new menu.
    private static final java.util.concurrent.atomic.AtomicReference<Runnable> COMMAND_SCREEN =
        new java.util.concurrent.atomic.AtomicReference<>();
    static int deferCommandScreen(Runnable action){COMMAND_SCREEN.set(action);return 1;}
    private static int openCommandDestination(MenuCommandRouting.Destination destination){
        return deferCommandScreen(()->{
            switch(destination){
                case MINIGAMES -> PartyGamesMenuScreen.openMinigames();
                case PARTY -> SharedPartyGame.open();
                case AMONG_US -> PartyMinigameMapScreen.openPlay(PartyMinigameState.Game.AMONG_US);
                case HIDE_AND_SEEK -> PartyMinigameMapScreen.openPlay(PartyMinigameState.Game.HIDE_AND_SEEK);
                case HUNGER_GAMES -> PartyMinigameMapScreen.openPlay(PartyMinigameState.Game.HUNGER_GAMES);
                case MURDER_MYSTERY -> PartyMinigameMapScreen.openPlay(PartyMinigameState.Game.MURDER_MYSTERY);
            }
        });
    }
    private static int setCrateModel(String type,net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
        var player=Minecraft.getInstance().player;
        if(player==null||!CosmeticProfile.setCrateModel(type.toLowerCase(java.util.Locale.ROOT).replace("crate_",""),ModelClipboard.encodeSource())){
            source.sendFeedback(Component.literal("§cHold an item and choose all, companion, rare or mythic."));return 0;
        }
        source.sendFeedback(Component.literal("§aSaved crate model: "+type));return 1;
    }

    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource>
        menuIconCommand(String name, List<String> targets, boolean reset){
        return ClientCommands.literal(name).requires(src->authorizedDeveloper())
            .executes(c->{c.getSource().sendFeedback(Component.literal("§eChoose an icon: "+String.join(", ",targets)));return 0;})
            .then(ClientCommands.argument("target",StringArgumentType.word())
                .suggests((c,b)->SharedSuggestionProvider.suggest(targets,b))
                .executes(c->changeMenuIcon(StringArgumentType.getString(c,"target"),targets,reset,c.getSource())));
    }

    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource>
        passIconCommand(String command,boolean reset){
        return ClientCommands.literal(command).requires(src->authorizedDeveloper())
            .then(ClientCommands.argument("tier",IntegerArgumentType.integer(1,60))
                .executes(ctx->changePassIcon(IntegerArgumentType.getInteger(ctx,"tier"),1,reset,ctx.getSource()))
                .then(ClientCommands.argument("slot",IntegerArgumentType.integer(1,2))
                    .suggests((ctx,builder)->SharedSuggestionProvider.suggest(List.of("1","2"),builder))
                    .executes(ctx->changePassIcon(IntegerArgumentType.getInteger(ctx,"tier"),IntegerArgumentType.getInteger(ctx,"slot"),reset,ctx.getSource()))));
    }
    private static int changePassIcon(int tier,int slot,boolean reset,net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
        String id="pass"+tier+"slot"+(slot-1);
        if(!reset&&CosmeticProfile.battlePassReward(tier,slot-1).isBlank()){
            source.sendFeedback(Component.literal("§cNo reward in that Battle Pass slot."));return 0;
        }
        return changeMenuIcon(id,List.of(id),reset,source);
    }

    private static int changeMenuIcon(String target,List<String> targets,boolean reset,net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
        String id=MenuIcons.canonical(target);
        if(!authorizedDeveloper()||!targets.contains(id)){source.sendFeedback(Component.literal("§cUnknown icon. Choose: "+String.join(", ",targets)));return 0;}
        String model="";
        if(!reset){
            var player=Minecraft.getInstance().player;
            if(player==null||ModelClipboard.source().isEmpty()){
                source.sendFeedback(Component.literal("§cHold the desired icon item in your main hand first."));return 0;
            }
            try{
                var held=ModelClipboard.source();
                model=ModelClipboard.encodeSource();
                if(model.isBlank()||!ModelClipboard.armed()&&!net.minecraft.world.item.ItemStack.isSameItemSameComponents(held,HeldModel.decode(model,"minecraft:air"))){
                    source.sendFeedback(Component.literal("§cCould not preserve the item model. The previous icon was not changed."));return 0;
                }
            }catch(RuntimeException ex){source.sendFeedback(Component.literal("§cCould not read the held item's components."));return 0;}
        }
        if(!CosmeticProfile.setMenuIconModel(id,model)){
            source.sendFeedback(Component.literal("§cCould not save the icon. The previous icon was not changed."));return 0;
        }
        source.sendFeedback(Component.literal((reset?"§aDefault icon restored: ":"§aHeld menu icon saved: ")+id));
        return 1;
    }

    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource>
        menuIconList(List<String> targets){
        return ClientCommands.literal("icons").requires(src->authorizedDeveloper()).executes(c->{
            c.getSource().sendFeedback(Component.literal("§6MENU ICONS"));
            for(String id:targets)c.getSource().sendFeedback(Component.literal("§e"+id+" §7— "+(CosmeticProfile.menuIconModel(id).isBlank()?"default":"custom")));
            return 1;
        });
    }

    // Reuse the existing command nodes so aliases retain the same handlers,
    // permissions, argument types and tab-completion providers.
    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource> commandAlias(
            String name, com.mojang.brigadier.tree.CommandNode<net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource> original) {
        var alias = ClientCommands.literal(name);
        if(original==null)return alias.executes(c->{c.getSource().sendFeedback(Component.literal("§eThis command alias is not available in this build."));return 0;});
        alias.requires(original.getRequirement());
        if (original.getCommand() != null) alias.executes(original.getCommand());
        for (var child : original.getChildren()) alias.then(child);
        return alias;
    }
    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource> mapTest(PartyMinigameState.Game game){
        return ClientCommands.literal("test")
            .executes(c->{if(PartyMinigameState.active())return 0;PartyMinigameState.startSolo(game);return 1;})
            .then(ClientCommands.argument("map",StringArgumentType.word())
                .suggests((c,b)->SharedSuggestionProvider.suggest(PartyMinigameMapScreen.mapsFor(game),b))
                .executes(c->{
                    String map=StringArgumentType.getString(c,"map");
                    if(PartyMinigameState.active()){c.getSource().sendFeedback(Component.literal("Leave your current round first."));return 0;}
                    boolean loaded=game==PartyMinigameState.Game.HUNGER_GAMES?HungerGamesMapManager.selectForMenu(map):
                        PartyMapEditor.selectForMenu(map,PartyMinigameMapScreen.mode(game));
                    if(!loaded){c.getSource().sendFeedback(Component.literal("No saved map for that game by this name."));return 0;}
                    if(game==PartyMinigameState.Game.HOT_POTATO)PartyMinigameState.startSoloHotPotatoMap(map);
                    else PartyMinigameState.startSolo(game);
                    return PartyMinigameState.active()?1:0;
                }));
    }

    private static void organizeCommands(com.mojang.brigadier.CommandDispatcher<net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource> dispatcher) {
        dispatcher.register(ClientCommands.literal("checkers").executes(c->{PartyCheckersScreen.open();return 1;})
            .then(PartyCheckersInviteScreen.inviteCommand())
            .then(ClientCommands.literal("accept").executes(c->PartyCheckersState.acceptInvite()?1:0))
            .then(ClientCommands.literal("decline").executes(c->PartyCheckersState.declineInvite()?1:0))
            .then(ClientCommands.literal("cancelinvite").executes(c->PartyCheckersState.cancelInvite()?1:0))
            .then(ClientCommands.literal("solo").executes(c->{if(!PartyTabletopPolicy.allow("checkers"))return 0;PartyCheckersState.startSolo();PartyCheckersScreen.open();return 1;}))
            .then(ClientCommands.literal("start").executes(c->{if(!PartyTabletopPolicy.allow("checkers"))return 0;if(PartyGamesRelayClient.isConnected())PartyCheckersState.startMultiplayer();else PartyCheckersState.startSolo();PartyCheckersScreen.open();return 1;}))
            .then(ClientCommands.literal("restart").executes(c->{if(!PartyTabletopPolicy.allow("checkers"))return 0;PartyCheckersState.restart();PartyCheckersScreen.open();return 1;}))
            .then(ClientCommands.literal("leave").executes(c->{PartyCheckersState.stop();return 1;}))
            .then(ClientCommands.literal("end").executes(c->{if(!PartyCheckersState.canEnd())return PartyGameLeave.hostOnly(c.getSource());PartyCheckersState.stop();return 1;})));
        var root = dispatcher.getRoot();
        var bmap = root.getChild("bmap");
        bmap.addChild(menuIconCommand("seticon",MenuIcons.BINGO,false).build());
        bmap.addChild(menuIconCommand("reseticon",MenuIcons.BINGO,true).build());
        bmap.addChild(menuIconList(MenuIcons.BINGO).build());
        BingoHallCommands.attach(bmap);
        dispatcher.register(ClientCommands.literal("fortnitearcade").executes(ctx->{FortniteArcadeHub.open();return 1;}));
        dispatcher.register(ClientCommands.literal("leavegame").executes(ctx->PartyGameLeave.leave(ctx.getSource())));
        dispatcher.register(ClientCommands.literal("leavegames").executes(ctx->PartyGameLeave.leave(ctx.getSource())));
        var redeemEditor=ClientCommands.literal("redeem").requires(src->authorizedDeveloper())
            .executes(ctx->{ctx.getSource().sendFeedback(Component.literal("§e/bmap redeem create \"bingold:500\" [five-digit code]"));return 1;})
            .then(redeemCodeCommand("create"));
        bmap.addChild(redeemEditor.build());
        dispatcher.register(redeemCodeCommand("bingocodecreate"));
        bmap.addChild(ClientCommands.literal("developers").requires(src->authorizedDeveloper())
            .executes(c->PartyDeveloperRoles.list(c.getSource()))
            .then(ClientCommands.literal("list").executes(c->PartyDeveloperRoles.list(c.getSource())))
            .then(ClientCommands.literal("grant").requires(src->PartyDeveloperRoles.isOwner())
                .then(ClientCommands.argument("name",StringArgumentType.word()).executes(c->PartyDeveloperRoles.manage("grant",StringArgumentType.getString(c,"name"),c.getSource()))))
            .then(ClientCommands.literal("revoke").requires(src->PartyDeveloperRoles.isOwner())
                .then(ClientCommands.argument("name",StringArgumentType.word()).executes(c->PartyDeveloperRoles.manage("revoke",StringArgumentType.getString(c,"name"),c.getSource()))))
            .then(ClientCommands.literal("kick").requires(src->PartyDeveloperRoles.isOwner())
                .then(ClientCommands.argument("name",StringArgumentType.word()).executes(c->PartyDeveloperRoles.manage("revoke",StringArgumentType.getString(c,"name"),c.getSource())))).build());

        var amap = root.getChild("amap");
        amap.addChild(MemoryBuilders.commands().build());
        amap.addChild(PartyRhythmRide.setupCommands().build());
        amap.addChild(PartyToyMania.setupCommands().build());
        amap.addChild(PartyFloorLava.setupCommands().build());
        amap.addChild(PartyMemoryFour.setupCommands().build());
        amap.addChild(PartyStageShow.commands().build());
        amap.addChild(CharacterWardrobe.commands().build());
        amap.addChild(PartyBoardTables.commands().requires(src->authorizedDeveloper()).build());
        amap.addChild(PartyHangmanDisplay.commands().build());
        amap.addChild(GuessWhoBoard.commands().build());
        amap.addChild(PartyParade.commands().build());
        dispatcher.register(PartyParade.commands());
        amap.addChild(PartyNightShowSetup.commands().then(PartyNightShow.startCommand()).then(PartyNightShow.testCommand()).then(PartyNightShow.stopCommand()).then(PartyNightShow.statusCommand()).then(PartyNightShow.effectsCommand()).then(PartyNightShow.autoNightCommand()).then(PartyNightShow.scheduleCommand()).then(PartyNightShow.announceCommand()).then(PartyNightShow.cancelScheduleCommand()).then(PartyNightShow.skipTimerCommand()).build());
        amap.addChild(BuildGuess.commands().build());
        amap.addChild(BuildBattle.commands("buildbattle").requires(src->authorizedDeveloper()).build());
        dispatcher.register(BuildBattle.commands("buildbattlemap").requires(src->authorizedDeveloper()));
        dispatcher.register(BuildBattle.gameCommands("buildbattle"));
        amap.addChild(GameLaunchers.commands().build());
        dispatcher.register(ClientCommands.literal("mapvote").executes(c->PartyMinigameMapScreen.reopenVote()?1:0).then(ClientCommands.literal("cancel").executes(c->PartyMinigameMapScreen.cancelHostVote()?1:0)));
        amap.addChild(menuIconCommand("seticon",MenuIcons.GAMES,false).build());
        amap.addChild(menuIconCommand("reseticon",MenuIcons.GAMES,true).build());
        amap.addChild(menuIconList(MenuIcons.GAMES).build());
        root.getChild("bingo").addChild(ClientCommands.literal("menu").requires(src->authorizedDeveloper())
            .then(menuIconCommand("seticon",MenuIcons.ALL,false))
            .then(menuIconCommand("reseticon",MenuIcons.ALL,true))
            .then(menuIconList(MenuIcons.ALL)).build());
        var boundary = ClientCommands.literal("boundary")
            .then(ClientCommands.literal("pos1").executes(c->PartyMapEditor.pos1(c.getSource())))
            .then(ClientCommands.literal("pos2").executes(c->PartyMapEditor.pos2(c.getSource())));
        for (String name : List.of("paint","erase","fill","fillinside","outline","done","stop"))
            boundary.then(commandAlias(name, amap.getChild(name)));
        amap.addChild(boundary.build());
        amap.addChild(ClientCommands.literal("route")
            .then(commandAlias("waypoint", amap.getChild("waypoint")))
            .then(ClientCommands.literal("track").executes(c->PartyMapEditor.toggleWaypoint(c.getSource())))
            .then(commandAlias("warp", amap.getChild("setwarp")))
            .then(commandAlias("warpmap", amap.getChild("setwarpmap"))).build());
        amap.addChild(ClientCommands.literal("removebot").then(ClientCommands.argument("game",StringArgumentType.word())
            .suggests((c,b)->SharedSuggestionProvider.suggest(List.of("amongus","hidenseek","murdermystery"),b))
            .executes(c->PartyMapEditor.removeBot(StringArgumentType.getString(c,"game"),c.getSource()))).build());
        var among = ClientCommands.literal("amongus");
        for (String name : List.of("settask","removetask","cleartasks","setroom","setlights","beacon"))
            among.then(commandAlias(name, amap.getChild(name)));
        among.then(ArenaPracticeBots.legacyPlaceCommand("setbot",PartyMinigameState.Game.AMONG_US,false));
        among.then(ArenaPracticeBots.legacyPlaceCommand("placebot",PartyMinigameState.Game.AMONG_US,true));
        among.then(commandAlias("meeting", amap.getChild("setmeetingbutton")));
        among.then(ClientCommands.literal("guide").executes(c->PartyMapEditor.guide("amongus",c.getSource())));
        amap.addChild(among.build());
        var murder=ClientCommands.literal("murdermystery").executes(c->PartyMapEditor.guide("murdermystery",c.getSource()));
        murder.then(ClientCommands.literal("guide").executes(c->PartyMapEditor.guide("murdermystery",c.getSource())));
        murder.then(ClientCommands.literal("create").then(ClientCommands.argument("name",StringArgumentType.word()).executes(c->PartyMapEditor.create(StringArgumentType.getString(c,"name"),"murdermystery",c.getSource()))));
        murder.then(ClientCommands.literal("warp").then(ClientCommands.argument("name",StringArgumentType.word()).then(ClientCommands.argument("command",StringArgumentType.greedyString()).executes(c->PartyMapEditor.setWarp(StringArgumentType.getString(c,"name"),StringArgumentType.getString(c,"command"),c.getSource())))));
        amap.addChild(murder.build());
        for(var game:List.of(PartyMinigameState.Game.AMONG_US,PartyMinigameState.Game.HIDE_AND_SEEK,PartyMinigameState.Game.MURDER_MYSTERY)){
            var cmd=ClientCommands.literal(game==PartyMinigameState.Game.AMONG_US?"amongus":game==PartyMinigameState.Game.MURDER_MYSTERY?"murdermystery":"hidenseek");
            com.mojang.brigadier.Command<net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource> play=c->deferCommandScreen(()->PartyMinigameMapScreen.openPlay(game));
            com.mojang.brigadier.Command<net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource> start=game!=PartyMinigameState.Game.MURDER_MYSTERY?play:c->deferCommandScreen(()->{
                var mc=Minecraft.getInstance();if(PartyMinigameState.active()&&PartyMinigameState.game()==game){mc.gui.setScreen(null);return;}
                String map=PartyMapEditor.activeMapName();if(!WorldGameExclusivity.active()&&!map.isBlank()&&PartyMapEditor.mapHasGameMode(map,"murdermystery"))PartyGamesMenuScreen.startMinigameWithMap(game,map);else PartyMinigameMapScreen.openPlay(game);
            });
            cmd.executes(play).then(ClientCommands.literal("start").executes(start)).then(ClientCommands.literal("startgame").executes(start))
                .then(mapTest(game))
                .then(ClientCommands.literal("end").executes(c->{if(PartyMinigameState.game()!=game)return 0;if(!PartyMinigameState.soloTest()&&!PartyGamesRelayClient.isHost())return PartyGameLeave.hostOnly(c.getSource());PartyMinigameState.endByHost();return 1;}))
                .then(ClientCommands.literal("leave").executes(c->{if(PartyMinigameState.game()!=game)return 0;PartyMinigameState.leaveGame();return 1;}))
                .then(ClientCommands.literal("players").executes(c->{c.getSource().sendFeedback(Component.literal("Playing: "+PartyMinigameState.roster(game)));return 1;}));
            cmd.then(ClientCommands.literal("create").executes(c->{
                if(PartyGamesRelayClient.isConnected())return 0;
                PartyGamesRelayClient.createLobby(Minecraft.getInstance().getUser().getName());return 1;}));
            for(boolean include:List.of(true,false)){
                cmd.then(ClientCommands.literal(include?"addplayer":"removeplayer").then(ClientCommands.argument("player",StringArgumentType.word())
                    .suggests((c,b)->SharedSuggestionProvider.suggest(PartyGamesRelayClient.players().stream().filter(p->!p.host()).map(p->p.name()).toList(),b))
                    .executes(c->PartyMinigameState.select(game,StringArgumentType.getString(c,"player"),include,c.getSource()))));
            }
            if(game==PartyMinigameState.Game.MURDER_MYSTERY)cmd.then(ClientCommands.literal("role")
                .then(ClientCommands.argument("role",StringArgumentType.word())
                    .suggests((c,b)->SharedSuggestionProvider.suggest(List.of("killer","innocent","random"),b))
                    .executes(c->{
                        String role=StringArgumentType.getString(c,"role").toLowerCase(java.util.Locale.ROOT);
                        if(!List.of("killer","innocent","random").contains(role))return 0;
                        PartyMystery.practiceRole=role;
                        c.getSource().sendFeedback(Component.literal("Solo Murder Mystery role for future tests: "+role));
                        return 1;
                    })));
            if(game==PartyMinigameState.Game.AMONG_US)cmd
                .then(ClientCommands.literal("role").then(ClientCommands.argument("role",StringArgumentType.word())
                    .suggests((context,builder)->SharedSuggestionProvider.suggest(List.of("crewmate","impostor"),builder))
                    .executes(context->PartyMinigameState.setSoloRole(StringArgumentType.getString(context,"role"),context.getSource()))))
                .then(ClientCommands.literal("colour").then(ClientCommands.argument("colour",StringArgumentType.word())
                    .suggests((context,builder)->SharedSuggestionProvider.suggest(List.of("red","blue","green","yellow","purple","cyan","orange","pink","lime","magenta","light_blue","light_gray","gray","brown","black","white"),builder))
                    .executes(context->PartyMinigameState.setSoloColour(StringArgumentType.getString(context,"colour"),context.getSource()))))
                .then(ClientCommands.literal("testlights").executes(context->PartyMapEditor.testLights(context.getSource())));
            dispatcher.register(cmd);
        }
        ScopedMapCommands.register(dispatcher);
        dispatcher.register(commandAlias("among_us",root.getChild("amongus")));
        for(String alias:List.of("hideandseek","hide_and_seek"))dispatcher.register(commandAlias(alias,root.getChild("hidenseek")));
        for(String name:List.of("hotpotato","potato")){var node=root.getChild(name);if(node!=null)node.addChild(ClientCommands.literal("leave").executes(ctx->{if(PartyMinigameState.game()!=PartyMinigameState.Game.HOT_POTATO)return 0;PartyMinigameState.leaveGame();return 1;}).build());}
        var hgmap = root.getChild("hgmap");
        for (String mode : List.of("hungergames","br")) {
            var arena = ClientCommands.literal(mode);
            for (var child : hgmap.getChildren()) arena.then(child);
            arena.then(ClientCommands.literal("check").executes(c->HungerGamesMapManager.check(c.getSource())));
            var arsenal = ClientCommands.literal("arsenal");
            for (var child : hgmap.getChildren())
                if (child.getName().startsWith("create") && !child.getName().equals("create") || child.getName().equals("models") || child.getName().equals("mannequin") || child.getName().equals("setbullet") || child.getName().equals("resetbullet") || child.getName().equals("grant"))
                    arsenal.then(child);
            arena.then(arsenal);
            amap.addChild(arena.build());
        }

        // Game play and map editing remain separate families; preserve common aliases.
        var hgPlay=root.getChild("hg");
        for(String name:List.of("hg","br","hungergames","hunger_games","battleroyale","battle_royale","hgmap","brmap","HGmap","BRmap","hmap")){
            var target=root.getChild(name);
            if(target==null)continue;
            boolean editor=name.toLowerCase(java.util.Locale.ROOT).endsWith("map");
            if(editor)target.addChild(commandAlias("maps",hgmap.getChild("list")).build());
            else target.addChild(commandAlias("players",hgPlay.getChild("list")).build());
        }

        for(String name:List.of("leavegame","leaveall","leaveallgames"))root.getChild("bingo").addChild(ClientCommands.literal(name).executes(ctx->PartyGameLeave.leave(ctx.getSource())).build());
        root.getChild("bingo").getChild("leave").addChild(ClientCommands.literal("all").executes(ctx->PartyGameLeave.leave(ctx.getSource()))
            .then(ClientCommands.literal("games").executes(ctx->PartyGameLeave.leave(ctx.getSource()))).build());
        dispatcher.register(commandAlias("partygames",root.getChild("bingo")));
        var cosmetics = root.getChild("bcosmetics");
        cosmetics.addChild(passIconCommand("setpassicon",false).build());
        cosmetics.addChild(passIconCommand("resetpassicon",true).build());
        for(String id:List.of("coin","emerald","mic"))
            cosmetics.addChild(ClientCommands.literal("set"+id).requires(src->authorizedDeveloper()).executes(c->changeMenuIcon(id,MenuIcons.ALL,false,c.getSource())).build());
        for (String name : List.of("createhat","sethat","addhat","removehat","hats","hatfit","setcrate","resetcrate"))
            cosmetics.addChild(commandAlias(name, bmap.getChild(name)).build());
        cosmetics.addChild(ClientCommands.literal("createcosmetics")
            .then(commandAlias("hat", bmap.getChild("createhat")))
            .then(commandAlias("crate", bmap.getChild("setcrate"))).build());
        var set = ClientCommands.literal("setcosmetics");
        for (String name : List.of("price","tier","crate","edit")) set.then(commandAlias(name,cosmetics.getChild(name)));
        cosmetics.addChild(set.then(commandAlias("hat",bmap.getChild("sethat"))).then(passIconCommand("passicon",false)).build());
        cosmetics.addChild(ClientCommands.literal("list").executes(cosmetics.getCommand()).build());
        // Keep the old editor aliases while exposing the complete catalogue inside /bmap.
        cosmetics.addChild(menuIconCommand("seticon",MenuIcons.ALL,false).build());
        cosmetics.addChild(menuIconCommand("reseticon",MenuIcons.ALL,true).build());
        cosmetics.addChild(menuIconList(MenuIcons.ALL).build());
        cosmetics.addChild(menuIconCommand("set",MenuIcons.ALL,false).build());
        cosmetics.addChild(menuIconCommand("reset",MenuIcons.ALL,true).build());
        cosmetics.addChild(ClientCommands.literal("catalog").requires(src->authorizedDeveloper())
            .executes(c->{c.getSource().sendFeedback(Component.literal(PartyCatalogueSync.status()));return 1;})
            .then(ClientCommands.literal("status").executes(c->{c.getSource().sendFeedback(Component.literal(PartyCatalogueSync.status()));return 1;}))
            .then(ClientCommands.literal("publish").executes(c->{PartyCatalogueSync.publishNow();return 1;}))
            .then(ClientCommands.literal("pull").executes(c->{PartyCatalogueSync.refresh();return 1;})).build());
        cosmetics.addChild(ClientCommands.literal("setpassreward").requires(src->authorizedDeveloper())
            .then(ClientCommands.argument("tier",IntegerArgumentType.integer(1,60))
                .then(ClientCommands.argument("reward",StringArgumentType.greedyString()).executes(c->{
                    int tier=IntegerArgumentType.getInteger(c,"tier");
                    boolean ok=CosmeticProfile.setPassReward(tier,StringArgumentType.getString(c,"reward").strip().toLowerCase(java.util.Locale.ROOT));
                    c.getSource().sendFeedback(Component.literal(ok?"§aBattle Pass reward changed. It will publish automatically.":"§cInvalid reward identifier."));return ok?1:0;
                }))).build());
        cosmetics.addChild(ClientCommands.literal("reclaimpass").requires(src->authorizedDeveloper())
            .then(ClientCommands.argument("tier",IntegerArgumentType.integer(1,60))
                .executes(c->reopenPass(IntegerArgumentType.getInteger(c,"tier"),0,"",c.getSource()))
                .then(ClientCommands.argument("slot",IntegerArgumentType.integer(1,2))
                    .executes(c->reopenPass(IntegerArgumentType.getInteger(c,"tier"),IntegerArgumentType.getInteger(c,"slot")-1,"",c.getSource()))
                    .then(ClientCommands.argument("reward",StringArgumentType.greedyString()).executes(c->reopenPass(IntegerArgumentType.getInteger(c,"tier"),IntegerArgumentType.getInteger(c,"slot")-1,StringArgumentType.getString(c,"reward").strip().toLowerCase(java.util.Locale.ROOT),c.getSource()))))).build());
        bmap.addChild(commandAlias("cosmetics",cosmetics).build());
    }

    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource> redeemCodeCommand(String name){
        return ClientCommands.literal(name).requires(src->authorizedDeveloper())
            .then(ClientCommands.argument("reward",StringArgumentType.string())
                .executes(ctx->createRedeemCode(StringArgumentType.getString(ctx,"reward"),"",ctx.getSource()))
                .then(ClientCommands.argument("code",StringArgumentType.word())
                    .executes(ctx->createRedeemCode(StringArgumentType.getString(ctx,"reward"),StringArgumentType.getString(ctx,"code"),ctx.getSource()))));
    }
    private static int createRedeemCode(String reward,String code,net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
        if(!authorizedDeveloper()){source.sendFeedback(Component.literal("§cVerified developer access required."));return 0;}
        if(!CosmeticProfile.validRewardId(reward)||(!code.isBlank()&&!code.matches("[0-9]{5}"))){
            source.sendFeedback(Component.literal("§cChoose a valid reward and an optional five-digit code."));return 0;
        }
        PartyRewardService.createCode(reward,code,res->source.sendFeedback(Component.literal((res.status()==201?"§a":"§c")+res.text())));
        return 1;
    }
    private static int reopenPass(int tier,int slot,String reward,net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
        boolean ok=CosmeticProfile.reopenPassReward(tier,slot,reward);
        source.sendFeedback(Component.literal(ok?"§aThis reward can be claimed once more by eligible players after publication.":"§cThat reward is not in this Battle Pass slot."));
        return ok?1:0;
    }
    private static boolean meetingWasOpen;
    private static int bingoFireworkTicks = 0;
    private static int bingoFireworkFrame = 0;
    private static final java.util.Random BINGO_FIREWORK_RANDOM = new java.util.Random();

    /** Start a short celebratory firework burst for a locally validated Bingo claim. */
    public static void triggerBingoFireworks() {
        bingoFireworkTicks = 100;
        bingoFireworkFrame = 0;
        PartyGamesAudio.playWinnerFireworks();
    }

    private static void tickBingoFireworks(Minecraft client) {
        if (bingoFireworkTicks <= 0 || client.player == null || client.level == null) return;
        bingoFireworkTicks--;
        if (++bingoFireworkFrame % 3 != 0) return;
        for (int i = 0; i < 7; i++) {
            double angle = BINGO_FIREWORK_RANDOM.nextDouble() * Math.PI * 2.0;
            double radius = 0.65 + BINGO_FIREWORK_RANDOM.nextDouble() * 1.65;
            double x = client.player.getX() + Math.cos(angle) * radius;
            double y = client.player.getY() + 1.0 + BINGO_FIREWORK_RANDOM.nextDouble() * 2.1;
            double z = client.player.getZ() + Math.sin(angle) * radius;
            double vx = (BINGO_FIREWORK_RANDOM.nextDouble() - 0.5) * 0.12;
            double vy = 0.035 + BINGO_FIREWORK_RANDOM.nextDouble() * 0.11;
            double vz = (BINGO_FIREWORK_RANDOM.nextDouble() - 0.5) * 0.12;
            client.level.addParticle(ParticleTypes.FIREWORK, x, y, z, vx, vy, vz);
        }
    }
    public static final String MOD_ID = "partygames";
    private static final RunningModVersion RUNNING_VERSION=readRunningVersion();
    /** Retained for callers expecting the original base-version/build pair. */
    public static final String VERSION=RUNNING_VERSION.base();
    public static final int VARIANT=RUNNING_VERSION.build();
    public static final String FULL_VERSION=RUNNING_VERSION.full();
    private static RunningModVersion readRunningVersion(){
        try{
            String actual=net.fabricmc.loader.api.FabricLoader.getInstance().getModContainer(MOD_ID)
                .map(container->container.getMetadata().getVersion().getFriendlyString()).orElse("unknown");
            return RunningModVersion.parse(actual);
        }catch(RuntimeException|LinkageError unavailable){return RunningModVersion.parse(null);}
    }

    private static final KeyMapping.Category BOARD_CATEGORY =
        KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "controls"));
    private static final Pattern DAILY_BINGOLD_REWARD = Pattern.compile(
        "(?i)(?:\\+\\s*|earned\\s+|received\\s+|reward(?:ed)?\\s+(?:you\\s+)?)([0-9][0-9,]*)\\s*bingold");
    private static final Pattern DAILY_BINGOLD_REWARD_ALT = Pattern.compile(
        "(?i)(?:bingold\\s*[:=]\\s*|reward\\s*[:=]\\s*\\+?)([0-9][0-9,]*)");
    private static String lastDailyRewardMessage = "";
    private static boolean developerMode;
    public static boolean authorizedDeveloper(){return PartyDeveloperRoles.localDeveloper();}
    private static int setDevMode(String setting,net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
        if(!authorizedDeveloper()){source.sendFeedback(Component.literal("§cDeveloper access is restricted."));return 0;}
        if(!List.of("on","off").contains(setting.toLowerCase(java.util.Locale.ROOT))){source.sendFeedback(Component.literal("§eUse /amap devmode on or off."));return 0;}
        if(PartyRewardService.busy()){source.sendFeedback(Component.literal("§eWait for the current redemption to finish."));return 0;}
        developerMode="on".equalsIgnoreCase(setting);CosmeticProfile.setDeveloperUnlocks(developerMode);
        source.sendFeedback(Component.literal(developerMode?"§aDeveloper sandbox enabled. Your regular player save is unchanged.":"§eRegular player save restored."));
        return 1;
    }
    private static long lastDailyRewardAt;
    private static final KeyMapping TOGGLE_BOARD = KeyMappingHelper.registerKeyMapping(
        new KeyMapping("key.partygames.toggle_board", InputConstants.Type.KEYSYM, InputConstants.KEY_F8, BOARD_CATEGORY)
    );

    // F8 only changes game screens, never the game or party/session itself.
    private static String minimizedGameSheet="";
    private static boolean screenToggleRequested;
    private static long lastGameSheetToggle;
    private static boolean isGameSheet(net.minecraft.client.gui.screens.Screen screen){return !screenKind(screen).isEmpty();}
    private static String screenKind(net.minecraft.client.gui.screens.Screen screen){
        if(screen instanceof QuickDuelScreen)return "quickduel";
        if(screen instanceof PartyNpatScreen)return "npat";
        if(screen instanceof PartyDrawingScreen)return "drawing";
        if(PartyGuessWho.isScreen(screen))return "guesswho";
        if(PartyHangman.isScreen(screen))return "hangman";
        if(screen instanceof PartyFamilyCardScreen)return "partycards";
        if(screen!=null&&screen.getClass().getEnclosingClass()==BuildGuess.class)return "buildguess";
        if(screen instanceof BuildBattleWallShop||screen!=null&&screen.getClass().getEnclosingClass()==BuildBattle.class)return "buildbattle";
        if(screen instanceof PartyCheckersScreen)return "checkers";
        if(screen instanceof PartyMinigameScreen||screen instanceof PartyMeetingScreen)return "minigame";
        if(screen instanceof PartyGamesGameScreen)return "bingo";
        return "";
    }
    private static void closeConflictingWorldSheet(Minecraft c){
        if(!WorldGameExclusivity.active())return;
        var screen=c.gui.screen();String kind=screenKind(screen),allowed=WorldGameExclusivity.sheet();
        if(screen==null||screen instanceof ChatScreen)return;
        if(!kind.isEmpty()&&!kind.equals(allowed)||screen instanceof PartyGamesTutorialScreen||screen instanceof PartyGamesImageVoteScreen||
                screen instanceof PartyGamesMenuScreen||screen instanceof PartyRhythmScreen||screen instanceof PartyRhythmRideScreen&&!allowed.equals("ride"))
            c.gui.setScreen(null);
    }
    private static boolean sheetAvailable(String kind){
        if(WorldGameExclusivity.active()&&!WorldGameExclusivity.sheet().equals(kind))return false;
        return switch(kind){
            case "quickduel"->QuickDuelState.hasMatch();
            case "checkers"->PartyCheckersState.hasMatch();
            case "minigame"->PartyMinigameState.active()||PartyMinigameState.resultVisible();
            case "memorybuilders"->MemoryBuilders.active();
            case "npat"->PartyNpat.hasSession();
            case "drawing"->PartyDrawingGames.hasSession();
            case "guesswho"->PartyGuessWho.hasMatch();
            case "hangman"->PartyHangman.hasMatch();
            case "partycards"->PartyFamilyCards.active();
            case "buildguess"->BuildGuess.active();
            case "buildbattle"->BuildBattle.active();
            case "bingo"->PartyGamesGameState.active;
            default->false;
        };
    }
    private static String gameSheetKind(){
        if(WorldGameExclusivity.active())return WorldGameExclusivity.sheet();
        if(QuickDuelState.active())return "quickduel";
        if(PartyCheckersState.active())return "checkers";
        if(PartyMinigameState.active())return "minigame";
        if(MemoryBuilders.active())return "memorybuilders";
        if(BuildGuess.active())return "buildguess";
        if(BuildBattle.active())return "buildbattle";
        if(PartyNpat.hasSession())return "npat";
        if(PartyDrawingGames.hasSession())return "drawing";
        if(PartyGuessWho.hasMatch())return "guesswho";
        if(PartyHangman.hasMatch())return "hangman";
        if(PartyFamilyCards.active())return "partycards";
        if(PartyGamesGameState.active&&!PartyGamesGameState.won)return "bingo";
        if(QuickDuelState.hasMatch())return "quickduel";
        if(PartyCheckersState.hasMatch())return "checkers";
        if(PartyMinigameState.resultVisible())return "minigame";
        if(PartyGamesGameState.active)return "bingo";
        return "";
    }
    public static boolean quickDuelScreenMinimized(){
        return QuickDuelPopout.enabled()||"quickduel".equals(minimizedGameSheet)&&QuickDuelState.hasMatch();
    }
    public static boolean gameScreenMinimized(){
        if(PartyCheckersPopout.enabled())return true;
        return !minimizedGameSheet.isEmpty()&&!"quickduel".equals(minimizedGameSheet)&&sheetAvailable(minimizedGameSheet);
    }
    private static void toggleGameSheet(Minecraft client){
        if(PartyMinigameState.meetingActive()||PartyMinigameState.ejectionPresentation()||PartyMinigameState.amongEliminationPresentation()||PartyMinigameHud.amongResultActive())return;
        if(WorldGameExclusivity.active()&&WorldGameExclusivity.sheet().equals("ride"))return;
        if(!WorldGameExclusivity.active()&&PartyRhythm.toggleVisibility())return;
        if(client.level==null||client.player==null)return;
        var current=client.gui.screen();String visible=screenKind(current);
        if(current!=null&&visible.isEmpty()&&!(current instanceof ChatScreen))return;
        long now=System.currentTimeMillis();if(now-lastGameSheetToggle<200)return;
        if(!visible.isEmpty()){
            if(!sheetAvailable(visible))return;
            lastGameSheetToggle=now;minimizedGameSheet=visible;client.gui.setScreen(null);return;
        }
        String kind=sheetAvailable(minimizedGameSheet)?minimizedGameSheet:gameSheetKind();
        if(QuickDuelPopout.enabled()&&(current instanceof ChatScreen||current==null&&(kind.equals("quickduel")||minimizedGameSheet.isEmpty()))){
            lastGameSheetToggle=now;QuickDuelPopout.toggleVisibility();return;
        }
        if(PartyFamilyCardPopout.enabled()&&(current instanceof ChatScreen||current==null&&(kind.equals("partycards")||minimizedGameSheet.isEmpty()))){
            lastGameSheetToggle=now;PartyFamilyCardPopout.toggleVisibility();return;
        }
        if(PartyCheckersPopout.enabled()&&(current instanceof ChatScreen||current==null&&kind.equals("checkers"))){
            lastGameSheetToggle=now;PartyCheckersPopout.toggleVisibility();return;
        }
        if(current!=null||kind.isEmpty())return;
        lastGameSheetToggle=now;
        if(kind.equals("memorybuilders")){minimizedGameSheet=gameScreenMinimized()?"":kind;return;}
        minimizedGameSheet="";
        switch(kind){
            case "quickduel" -> QuickDuelScreen.open();
            case "npat" -> PartyNpat.open();
            case "drawing" -> PartyDrawingGames.open(PartyDrawingGames.game());
            case "guesswho" -> PartyGuessWho.open();
            case "hangman" -> PartyHangman.open();
            case "partycards" -> PartyFamilyCards.open();
            case "buildguess" -> BuildGuess.openGuess();
            case "buildbattle" -> BuildBattle.open();
            case "checkers" -> PartyCheckersScreen.open();
            case "minigame" -> client.gui.setScreen(PartyMinigameState.meetingActive()?new PartyMeetingScreen():new PartyMinigameScreen());
            case "bingo" -> client.gui.setScreen(new PartyGamesGameScreen());
            default -> {}
        }
    }

    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource> hungerGrantCommand(){
        return ClientCommands.literal("grant").requires(src->authorizedDeveloper())
            .then(ClientCommands.argument("model",StringArgumentType.greedyString())
                .suggests((c,b)->SharedSuggestionProvider.suggest(HungerArsenal.grantNames(),b))
                .executes(c->PartyMinigameState.grantHungerItem(StringArgumentType.getString(c,"model"),c.getSource())));
    }
    private static int testImage(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source,
                                 PartyGamesImageTheme.Theme theme) {
        Minecraft.getInstance().execute(() ->
            Minecraft.getInstance().gui.setScreen(new PartyGamesSoundPreviewScreen(theme)));
        source.sendFeedback(Component.literal("§aOpening the full-screen " + theme.displayName()
            + " image test gallery. Click any photo to play its linked sound."));
        return 1;
    }

    private static void handleDailyQuestMessage(String message) {
        if (message == null) return;
        String lower = message.toLowerCase(java.util.Locale.ROOT);
        if (!lower.contains("daily") || !lower.contains("quest") || !lower.contains("bingold")) return;
        Matcher matcher = DAILY_BINGOLD_REWARD.matcher(message);
        boolean found = matcher.find();
        if (!found) {
            matcher = DAILY_BINGOLD_REWARD_ALT.matcher(message);
            found = matcher.find();
        }
        if (!found) return;
        int amount;
        try { amount = Integer.parseInt(matcher.group(1).replace(",", "")); }
        catch (NumberFormatException ignored) { return; }
        if (amount <= 0 || amount > 1_000_000) return;
        long now = System.currentTimeMillis();
        synchronized (PartyGamesClient.class) {
            if (message.equals(lastDailyRewardMessage) && now - lastDailyRewardAt < 5000L) return;
            lastDailyRewardMessage = message;
            lastDailyRewardAt = now;
        }
        int balance = CosmeticProfile.addBingold(amount);
        var client = Minecraft.getInstance();
        if (client.player != null) {
            client.player.sendSystemMessage(Component.literal(
                "§6🪙 Daily quest complete! You earned " + amount + " Bingold. New balance: " + balance + "."));
        }
        PartyGamesAudio.playDailyReward();
    }

    private static List<String> serverTabPlayerNames() {
        var connection = Minecraft.getInstance().getConnection();
        if (connection == null) return List.of();
        return connection.getOnlinePlayers().stream()
            .map(info -> info.getProfile().name())
            .distinct()
            .sorted(String.CASE_INSENSITIVE_ORDER)
            .toList();
    }

    private static List<String> networkTabPlayerNames(){var names=new java.util.TreeSet<String>(String.CASE_INSENSITIVE_ORDER);names.addAll(serverTabPlayerNames());names.addAll(NetworkPlayerScanner.cachedNames());return List.copyOf(names);}

    /** Keep both tick guards identical; spectators can only use flight already granted by the server. */
    private static void restrictMinigameFlight(Minecraft client){
        if(client.player==null||!client.player.getAbilities().flying)return;
        boolean other=PartyDrawingGames.active()||PartyHangman.active()||PartyFamilyCards.active()||PartyGuessWho.active();
        if(HungerSpectatorPolicy.suppressFlight(PartyMinigameState.active(),other,(PartyMinigameState.hungerSpectating()||PartyMinigameState.amongGhost()),client.player.getAbilities().mayfly,PartyMinigameState.hungerJetpackFlying()))
            client.player.getAbilities().flying=false;
    }

    private static int exitHungerGames(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source, boolean end) {
        if(HungerRelay.connected()&&!PartyMinigameState.active()){HungerPublicLobby.closeLobby();source.sendFeedback(Component.literal("§eLeft the Hunger Games lobby. Your social party is unchanged."));return 1;}
        if (PartyMinigameState.game() != PartyMinigameState.Game.HUNGER_GAMES ||
                (end && !PartyMinigameState.active())) {
            source.sendFeedback(Component.literal("§eNo active Hunger Games match."));
            return 0;
        }
        boolean host = PartyMinigameState.soloTest() || PartyMinigameState.netHost();
        if (end && !host) {
            source.sendFeedback(Component.literal("§eOnly the host can end the match. Use /hg leave to leave it."));
            return 0;
        }
        boolean active = PartyMinigameState.active();
        PartyMinigameState.leaveGame();
        String message = !active ? "Hunger Games roster cleared." :
            host ? "Hunger Games ended." : "You left Hunger Games.";
        source.sendFeedback(Component.literal("§e" + message));
        return 1;
    }

    private static int startHungerGames(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        Minecraft.getInstance().execute(()->PartyMinigameMapScreen.openPlay(PartyMinigameState.Game.HUNGER_GAMES));
        source.sendFeedback(Component.literal("§eOpen or join a Hunger Games / BR lobby, or choose a saved solo practice arena."));
        return 1;
    }

    private static int registerCustomHat(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source,
                                         String name, String availability, int value) {
        if(!authorizedDeveloper()){source.sendFeedback(Component.literal("§cDeveloper access is restricted."));return 0;}
        String destination = availability.toLowerCase(java.util.Locale.ROOT);
        if (!destination.equals("shop") && !destination.equals("battlepass")) {
            source.sendFeedback(Component.literal("§cChoose shop or battlepass."));
            return 0;
        }
        if (destination.equals("battlepass") && (value < 1 || value > 60)) {
            source.sendFeedback(Component.literal("§cBattle Pass tier must be between 1 and 60."));
            return 0;
        }
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || ModelClipboard.source().isEmpty()) {
            source.sendFeedback(Component.literal("§cHold the hat item, then run /bmap addhat <name> <shop|battlepass> <price|tier>."));
            return 0;
        }
        String itemId = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(ModelClipboard.source().getItem()).toString();
        String model;
        try {
            var held = ModelClipboard.source();
            model = ModelClipboard.encodeSource();
            if (model.isBlank() || !ModelClipboard.armed()&&!net.minecraft.world.item.ItemStack.isSameItemSameComponents(held, HeldModel.decode(model,itemId))) {
                source.sendFeedback(Component.literal("§cHat data did not survive saving. The existing hat was left unchanged."));
                return 0;
            }
        } catch (RuntimeException ex) {
            source.sendFeedback(Component.literal("§cCould not read the held hat's components. Nothing was changed."));
            return 0;
        }
        String id=CosmeticProfile.registerCustomHat(name,itemId,model,destination,value);
        if(id.isBlank()){source.sendFeedback(Component.literal("§cCould not save named hat. Use a unique name of up to 48 characters."));return 0;}
        String detail = destination.equals("shop") ? "price: " + value + " Bingold" : "Battle Pass tier: " + value;
        source.sendFeedback(Component.literal("§aHat registered: " + name + " (" + itemId + ") — " + detail + ". Catalog ID: "+id));
        return 1;
    }

    private static int removeCustomHat(String name,net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
        if(!authorizedDeveloper())return 0;
        if(name.isBlank()){
            var hats=CosmeticProfile.customHats();if(hats.size()!=1){source.sendFeedback(Component.literal("§eUse /bmap removehat <name> to remove one hat."));return 0;}
            name=hats.get(0).id();
        }
        if(!CosmeticProfile.removeCustomHat(name)){source.sendFeedback(Component.literal("§cHat not found or could not save."));return 0;}
        source.sendFeedback(Component.literal("§eRemoved that hat only."));return 1;
    }
    private static List<String> cosmeticIdsWithHats(List<String> base){
        var ids=new java.util.ArrayList<>(base);ids.addAll(CosmeticProfile.customHatIds());return ids;
    }
    @Override
    public void onInitializeClient() {
        PartyGamesWorldRenderer.register();
        PartyBoardTables.register();
        PartyPetHats.register();
        net.fabricmc.fabric.api.event.player.AttackEntityCallback.EVENT.register((player,world,hand,entity,hit)->{
            PartyMinigameState.onPlayerPunch(player,entity);
            return net.minecraft.world.InteractionResult.PASS;
        });
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if(!overlay)NetworkPlayerScanner.observeSystemMessage(message);
            String text = message.getString();
            if(!overlay)MurderRoomScope.observeSystem(text);
            handleDailyQuestMessage(text);
            PartyCharactersTracker.acceptServerMessage(text);
            if(!overlay)PartyServerLobby.accept(text);
            if (PartyMinigameState.shouldAutoAcceptTeleport(text)) {
                var client = Minecraft.getInstance();
                if (client.player != null) client.player.connection.sendCommand("tpaccept");
            }
        });
        // Fabric delivers server system messages through GAME; this listener handles both
        // ordinary server chat and system-style command output.

        // Observe the server's /characters command without registering a client command with
        // the same name. Registering both causes sendCommand("characters") to be intercepted
        // by the client command dispatcher again, recursively executing until StackOverflowError.
        ClientSendMessageEvents.ALLOW_COMMAND.register(command->{
            String rootCommand=command.strip().toLowerCase(java.util.Locale.ROOT);
            if(HungerMovementLock.blocks(command))return false;
            if((rootCommand.equals("bmap")||rootCommand.startsWith("bmap "))&&!authorizedDeveloper()){
                var client=Minecraft.getInstance();
                if(client.player!=null)client.player.sendSystemMessage(Component.literal("§cDeveloper access is restricted."));
                return false;
            }
            var destination=MenuCommandRouting.route(command);
            if(destination==null)return true;
            openCommandDestination(destination);return false;
        });
        ClientSendMessageEvents.COMMAND.register(command -> {
            NetworkPlayerScanner.observeCommand(command);
            MurderRoomScope.observe(command);
            String trimmed = command.stripLeading();
            if(trimmed.equalsIgnoreCase("party list"))PartyServerLobby.begin();
            if (trimmed.equalsIgnoreCase("characters")
                    || trimmed.regionMatches(true, 0, "characters ", 0, "characters ".length())) {
                PartyCharactersTracker.beginLookup();
            }
        });

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, buildContext) -> {
            dispatcher.register(ModelClipboard.commands());
            java.util.function.Consumer<String> registerCharacterLookup = command -> dispatcher.register(
                ClientCommands.literal(command).executes(context -> {
                    Minecraft client = Minecraft.getInstance();
                    if (client.player == null || client.player.connection == null) {
                        context.getSource().sendFeedback(Component.literal("§cYou must be connected to a server."));
                        return 0;
                    }
                    PartyCharactersTracker.beginLookup();
                    client.player.connection.sendCommand("characters");
                    context.getSource().sendFeedback(Component.literal("§aRequesting the server character list and highlighting matching players locally."));
                    return 1;
                }));
            registerCharacterLookup.accept("character");

            dispatcher.register(ClientCommands.literal("bingoversion").executes(context -> {
                int installs = BingoInstallCounter.successfulInstalls();
                context.getSource().sendFeedback(Component.literal("§aMinecraft Party Games installed version: "
                    + RUNNING_VERSION.display() + "."));
                context.getSource().sendFeedback(Component.literal("§7Successful Bingo hot-updater installs: " + installs));
                return 1;
            }));
            dispatcher.register(ClientCommands.literal("checkversion").executes(context -> {
                int installs = BingoInstallCounter.successfulInstalls();
                context.getSource().sendFeedback(Component.literal("§aMinecraft Party Games installed version: "
                    + RUNNING_VERSION.display() + "."));
                context.getSource().sendFeedback(Component.literal("§7Successful Bingo hot-updater installs: " + installs));
                return 1;
            }));
            java.util.function.Consumer<String> registerFindPlayer = root -> dispatcher.register(ClientCommands.literal(root)
                .then(ClientCommands.literal("clearall").executes(context -> {
                    PartyCharactersTracker.clearAll();
                    context.getSource().sendFeedback(Component.literal("§eAll tracked-player and character glows disabled; pending lookup cancelled."));
                    return 1;
                }))
                .then(ClientCommands.literal("off").executes(context -> {
                    PartyCharactersTracker.clearAll();
                    context.getSource().sendFeedback(Component.literal("§eAll tracked-player and character glows disabled; pending lookup cancelled."));
                    return 1;
                }))
                .then(ClientCommands.literal("toggleline").executes(context -> {
                    if (!PartyCharactersTracker.hasManualTarget()) {
                        context.getSource().sendFeedback(Component.literal("§cChoose a player first with /findplayer <player>."));
                        return 0;
                    }
                    boolean lineEnabled = PartyGamesWorldRenderer.toggleFindPlayerLine();
                    context.getSource().sendFeedback(Component.literal(lineEnabled
                        ? "§aPlayer tracking line enabled. The glow remains on."
                        : "§ePlayer tracking line hidden. The glow remains on."));
                    return 1;
                }))
                .then(ClientCommands.argument("player", StringArgumentType.word())
                    .suggests((context, builder) -> SharedSuggestionProvider.suggest(networkTabPlayerNames(), builder))
                    .executes(context -> {
                        String target = StringArgumentType.getString(context, "player").trim();
                        if(!PartyCharactersTracker.validTargetName(target)){context.getSource().sendFeedback(Component.literal("§cEnter an actual Minecraft username."));return 0;}
                        boolean enabled = PartyCharactersTracker.toggleManualTarget(target);
                        if (enabled) {
                            PartyGamesWorldRenderer.setFindPlayerTarget(target);
                            context.getSource().sendFeedback(Component.literal("§aTracking " + target
                                + " — persistent lime glow enabled; the line is off by default. Use /findplayer toggleline to show/hide it, or repeat /findplayer "
                                + target + " to turn tracking off."));
                        } else {
                            PartyGamesWorldRenderer.setFindPlayerTarget("");
                            context.getSource().sendFeedback(Component.literal("§eTracking " + target + " stopped."));
                        }
                        return 1;
                    }))
                .executes(context -> {
                    PartyCharactersTracker.clearAll();
                    context.getSource().sendFeedback(Component.literal("§eAll tracked-player and character glows disabled; pending lookup cancelled."));
                    return 1;
                }));
            registerFindPlayer.accept("findplayer");
            // Keep the previous command as a compatibility alias.
            
            dispatcher.register(ClientCommands.literal("brcheck")
                .executes(context -> HungerGamesMapManager.check(context.getSource())));
            dispatcher.register(ClientCommands.literal("bingopopout").executes(context -> { PartyBingoPopout.toggle(); context.getSource().sendFeedback(Component.literal(PartyBingoPopout.enabled() ? "§aBingo popout enabled. Open chat to mark your compact card." : "§eBingo popout disabled.")); return 1; }));
            dispatcher.register(ClientCommands.literal("plunder").executes(context -> {
                if(!authorizedDeveloper()){context.getSource().sendFeedback(Component.literal("§cDeveloper access is restricted."));return 0;}
                if(!CosmeticProfile.activatePlunderToken()){
                    context.getSource().sendFeedback(Component.literal("§cCould not save Plunder activation. Your previous token state was restored."));
                    return 0;
                }
                PartyPlunderHud.show();
                context.getSource().sendFeedback(Component.literal("§6Pirate Token activated for you for two minutes. Free purchases expire with the token."));return 1;
            }));
            dispatcher.register(ClientCommands.literal("bingo")
                .then(ClientCommands.literal("menu").executes(c->{Minecraft.getInstance().gui.setScreen(new PartyGamesMenuScreen());return 1;}))
                .then(ClientCommands.literal("leave").executes(c->{PartyGamesGameState.endByHost();PartyGamesRelayClient.leave();return 1;}))
                .then(ClientCommands.literal("end").executes(c->{
                    if(PartyGamesRelayClient.isConnected()&&!PartyGamesRelayClient.isHost()){c.getSource().sendFeedback(Component.literal("Only the host can end Bingo."));return 0;}
                    PartyGamesGameState.endByHost();return 1;}))
                .executes(context -> {
                    if(!WorldGameExclusivity.allowOther())return 0;
                    var client = net.minecraft.client.Minecraft.getInstance();
                    if (PartyGamesGameState.active && !PartyGamesGameState.won) {
                        client.execute(() -> {
                            if (client.gui.screen() instanceof PartyGamesGameScreen) {
                                client.gui.setScreen(null);
                            } else {
                                client.gui.setScreen(new PartyGamesGameScreen());
                            }
                        });
                    } else {
                        client.execute(() -> client.gui.setScreen(new PartyGamesMenuScreen()));
                        context.getSource().sendFeedback(Component.literal("§aMinecraft Party Games " + FULL_VERSION + " • Build " + RUNNING_VERSION.buildLabel()));
                    }
                    return 1;
                })
                .then(ClientCommands.literal("popout").executes(context -> {
                    if(!WorldGameExclusivity.allowOther())return 0;
                    PartyBingoPopout.toggle();
                    context.getSource().sendFeedback(Component.literal(PartyBingoPopout.enabled()
                        ? "§aBingo popout enabled." : "§eBingo popout disabled."));
                    return 1;
                }))
);
            java.util.function.Consumer<String> registerHgMap = root -> dispatcher.register(ClientCommands.literal(root)
                .then(ClientCommands.literal("create").then(ClientCommands.argument("name", StringArgumentType.word())
                    .executes(c -> HungerGamesMapManager.create(StringArgumentType.getString(c,"name"),c.getSource()))))
                .then(ClientCommands.literal("use").then(ClientCommands.argument("name", StringArgumentType.word())
                    .suggests((c,b)->SharedSuggestionProvider.suggest(HungerGamesMapManager.mapNames(),b))
                    .executes(c -> HungerGamesMapManager.use(StringArgumentType.getString(c,"name"),c.getSource()))))
                .then(ArenaPracticeBots.placeCommand("placebot",PartyMinigameState.Game.HUNGER_GAMES))
                .then(ArenaPracticeBots.commands(PartyMinigameState.Game.HUNGER_GAMES))
                .then(ClientCommands.literal("mannequin").requires(src->authorizedDeveloper())
                    .executes(c->PartyMinigameState.placeHungerMannequin(c.getSource()))
                    .then(ClientCommands.literal("remove").executes(c->PartyMinigameState.removeHungerMannequin(c.getSource())))
                    .then(ClientCommands.literal("shoot").executes(c->PartyMinigameState.setTrainingShooter("",c.getSource()))
                        .then(ClientCommands.argument("model",StringArgumentType.greedyString()).suggests((c,b)->SharedSuggestionProvider.suggest(HungerArsenal.roundModels().stream().filter(m->m.type()==HungerArsenal.Type.GUN).map(HungerArsenal.Model::name).toList(),b))
                            .executes(c->PartyMinigameState.setTrainingShooter(StringArgumentType.getString(c,"model"),c.getSource()))))
                    .then(ClientCommands.literal("stopshoot").executes(c->PartyMinigameState.setTrainingShooter("off",c.getSource())))
                    .then(ClientCommands.literal("revive").executes(c->PartyMinigameState.setTrainingVitals(false,20,0,c.getSource())))
                    .then(ClientCommands.literal("vitals").then(ClientCommands.argument("health",IntegerArgumentType.integer(1,20))
                        .then(ClientCommands.argument("shield",IntegerArgumentType.integer(0,20))
                            .executes(c->PartyMinigameState.setTrainingVitals(false,IntegerArgumentType.getInteger(c,"health"),IntegerArgumentType.getInteger(c,"shield"),c.getSource())))))
                    .then(ClientCommands.literal("targetvitals").then(ClientCommands.argument("health",IntegerArgumentType.integer(1,20))
                        .then(ClientCommands.argument("shield",IntegerArgumentType.integer(0,20))
                            .executes(c->PartyMinigameState.setTrainingVitals(true,IntegerArgumentType.getInteger(c,"health"),IntegerArgumentType.getInteger(c,"shield"),c.getSource())))))
                    .then(ClientCommands.literal("equip").then(ClientCommands.argument("model",StringArgumentType.greedyString())
                        .suggests((c,b)->SharedSuggestionProvider.suggest(HungerArsenal.roundModels().stream().map(HungerArsenal.Model::name).toList(),b))
                        .executes(c->PartyMinigameState.equipHungerTraining(StringArgumentType.getString(c,"model"),c.getSource())))))
                .then(ClientCommands.literal("spawn").executes(c->HungerGamesMapManager.spawn(c.getSource())))
                .then(ClientCommands.literal("chest").executes(c->HungerGamesMapManager.chest(c.getSource())))
                .then(ClientCommands.literal("podium").executes(c->HungerGamesMapManager.podium(c.getSource())))
                .then(ClientCommands.literal("countdown").executes(c->HungerGamesMapManager.setCountdown(c.getSource())))
                .then(ClientCommands.literal("setcountdown").executes(c->HungerGamesMapManager.setCountdown(c.getSource())))
                .then(ClientCommands.literal("pos1").executes(c->HungerGamesMapManager.pos1(c.getSource())))
                .then(ClientCommands.literal("pos2").executes(c->HungerGamesMapManager.pos2(c.getSource())))
                .then(ClientCommands.literal("rarechest").executes(c->HungerGamesMapManager.rareChest(c.getSource())))
                .then(ClientCommands.literal("chestitem").executes(c->HungerGamesMapManager.setChestItem(false,c.getSource())))
                .then(ClientCommands.literal("rarechestitem").executes(c->HungerGamesMapManager.setChestItem(true,c.getSource())))
                .then(ClientCommands.literal("rarechance").then(ClientCommands.argument("percent",IntegerArgumentType.integer(0,100)).executes(c->HungerGamesMapManager.setRareChance(IntegerArgumentType.getInteger(c,"percent"),c.getSource()))))
                .then(ClientCommands.literal("warp").executes(c->HungerGamesMapManager.warpStatus(c.getSource())).then(ClientCommands.argument("command",StringArgumentType.greedyString()).executes(c->HungerGamesMapManager.setWarpCommand(StringArgumentType.getString(c,"command"),c.getSource()))))
                .then(ClientCommands.literal("warpstatus").executes(c->HungerGamesMapManager.warpStatus(c.getSource())))
                .then(ClientCommands.literal("testwarp").executes(c->HungerGamesMapManager.testWarp(c.getSource())))
                .then(ClientCommands.literal("warppoint").executes(c->HungerGamesMapManager.setWarpPoint(c.getSource())))
                .then(ClientCommands.literal("startpoint").executes(c->HungerGamesMapManager.setStartPoint(c.getSource())))
                .then(ClientCommands.literal("track").executes(c->HungerGamesMapManager.toggleRoute(c.getSource())))
                .then(ClientCommands.literal("list").executes(c->HungerGamesMapManager.list(c.getSource())))
                .then(ClientCommands.literal("info").executes(c->HungerGamesMapManager.info(c.getSource())))
                .then(ClientCommands.literal("guide").executes(c->HungerGamesMapManager.guide(c.getSource())))
                .then(ClientCommands.literal("next").executes(c->HungerGamesMapManager.nextGuide(c.getSource())))
                .then(ClientCommands.literal("clear").then(ClientCommands.argument("section",StringArgumentType.word())
                    .suggests((c,b)->SharedSuggestionProvider.suggest(java.util.List.of("spawns","chests","podium","countdown","bounds","all"),b))
                    .executes(c->HungerGamesMapManager.clear(StringArgumentType.getString(c,"section"),c.getSource())))));
            java.util.function.Consumer<String> arsenalCommands=root->{
                var branch=ClientCommands.literal(root);
                for(String bulletCommand:List.of("createbullet","setbullet"))branch.then(ClientCommands.literal(bulletCommand).requires(src->authorizedDeveloper()).executes(c->HungerBulletCosmetic.capture("",c.getSource()))
                    .then(ClientCommands.argument("gun",StringArgumentType.greedyString()).suggests((c,b)->SharedSuggestionProvider.suggest(HungerArsenal.models().stream().filter(m->m.type()==HungerArsenal.Type.GUN).map(HungerArsenal.Model::name).toList(),b))
                        .executes(c->HungerBulletCosmetic.capture(StringArgumentType.getString(c,"gun"),c.getSource()))));
                branch.then(ClientCommands.literal("resetbullet").requires(src->authorizedDeveloper()).executes(c->HungerBulletCosmetic.reset("",c.getSource()))
                    .then(ClientCommands.argument("gun",StringArgumentType.greedyString()).suggests((c,b)->SharedSuggestionProvider.suggest(HungerArsenal.models().stream().filter(m->m.type()==HungerArsenal.Type.GUN).map(HungerArsenal.Model::name).toList(),b))
                        .executes(c->HungerBulletCosmetic.reset(StringArgumentType.getString(c,"gun"),c.getSource()))));
                branch.then(ClientCommands.literal("accessories").requires(src->authorizedDeveloper()).executes(c->deferCommandScreen(()->Minecraft.getInstance().gui.setScreen(new PartyAccessoriesScreen(true)))));
                branch.then(hungerGrantCommand());
                branch.then(ClientCommands.literal("models").requires(src->authorizedDeveloper()).executes(c->{
                    Minecraft.getInstance().execute(()->Minecraft.getInstance().gui.setScreen(new HungerArsenalScreen()));return 1;
                }));
                java.util.Map<String,HungerArsenal.Type> types=java.util.Map.ofEntries(
                    java.util.Map.entry("createmodel",HungerArsenal.Type.SWING),
                    java.util.Map.entry("createweapon",HungerArsenal.Type.SWING),
                    java.util.Map.entry("creategrenade",HungerArsenal.Type.GRENADE),
                    java.util.Map.entry("createfood",HungerArsenal.Type.FOOD),
                    java.util.Map.entry("createdrink",HungerArsenal.Type.SHIELD),
                    java.util.Map.entry("createshield",HungerArsenal.Type.SHIELD),
                    java.util.Map.entry("creategun",HungerArsenal.Type.GUN),
                    java.util.Map.entry("createfrisbee",HungerArsenal.Type.THROW),
                    java.util.Map.entry("createthrowableshield",HungerArsenal.Type.THROWABLE_SHIELD),
                    java.util.Map.entry("createthrowable",HungerArsenal.Type.THROWABLE),
                    java.util.Map.entry("createthrow",HungerArsenal.Type.THROWABLE),
                    java.util.Map.entry("createmushroom",HungerArsenal.Type.MUSHROOM),
                    java.util.Map.entry("createbigmushroom",HungerArsenal.Type.MUSHROOM),
                    java.util.Map.entry("createminimushroom",HungerArsenal.Type.MINI_MUSHROOM),
                    java.util.Map.entry("createjetpack",HungerArsenal.Type.JETPACK));
                for(var entry:types.entrySet())branch.then(ClientCommands.literal(entry.getKey()).requires(src->authorizedDeveloper())
                    .executes(c->HungerArsenal.capture(ModelClipboard.sourceName(),entry.getValue(),c.getSource()))
                    .then(ClientCommands.argument("name",StringArgumentType.greedyString()).executes(c->HungerArsenal.capture(StringArgumentType.getString(c,"name"),entry.getValue(),c.getSource()))));
                dispatcher.register(branch);
            };
            arsenalCommands.accept("hgmap");arsenalCommands.accept("brmap");
            arsenalCommands.accept("HGmap");arsenalCommands.accept("BRmap");
            registerHgMap.accept("hgmap");
            registerHgMap.accept("hmap");arsenalCommands.accept("hmap");
            registerHgMap.accept("brmap");
            registerHgMap.accept("HGmap");registerHgMap.accept("BRmap");

            dispatcher.register(ClientCommands.literal("amap")
                .then(ClientCommands.literal("if").then(ClientCommands.argument("entry",StringArgumentType.greedyString()).executes(c->{
                    String spec=StringArgumentType.getString(c,"entry");
                    int slot=ParkItems.nextSlot();
                    int split=spec.indexOf('|');
                    if(split<1||spec.substring(0,split).isBlank()||spec.substring(split+1).isBlank()){
                        c.getSource().sendFeedback(Component.literal("§eHold an item and use /amap if <name> | <subtitle>"));return 0;
                    }
                    if(slot==0){c.getSource().sendFeedback(Component.literal("§eAll 40 IF slots are filled. Use /amap imaginefun <slot> <name> | <subtitle> to replace one."));return 0;}
                    boolean ok=ParkItems.put(slot,spec);
                    c.getSource().sendFeedback(Component.literal(ok?"§aIF #"+slot+" • "+ParkItems.name(slot)+" • "+ParkItems.count()+"/40":"§cCould not save. Hold an item in your main hand."));
                    return ok?1:0;
                })))
                .then(ClientCommands.literal("imaginefun").requires(src->authorizedDeveloper()).then(ClientCommands.argument("slot",IntegerArgumentType.integer(1,40)).then(ClientCommands.argument("name",StringArgumentType.greedyString()).executes(c->{
                    boolean ok=ParkItems.put(IntegerArgumentType.getInteger(c,"slot"),StringArgumentType.getString(c,"name"));c.getSource().sendFeedback(Component.literal(ok?"Model saved. "+ParkItems.count()+"/40":"Hold an item and supply a name."));return ok?1:0;}))))
                .then(ClientCommands.literal("create").then(ClientCommands.argument("name", StringArgumentType.word())
                    .then(ClientCommands.argument("gamemode", StringArgumentType.word())
                        .suggests((context,builder)->SharedSuggestionProvider.suggest(PartySetupGuides.suggestions(),builder))
                        .executes(context -> StringArgumentType.getString(context,"gamemode").equalsIgnoreCase("memorybuilders")?MemoryBuilders.create(StringArgumentType.getString(context,"name"),context.getSource()):StringArgumentType.getString(context,"gamemode").equalsIgnoreCase("buildguess")?BuildGuess.create(StringArgumentType.getString(context,"name"),context.getSource()):StringArgumentType.getString(context,"gamemode").equalsIgnoreCase("buildbattle")?BuildBattle.create(StringArgumentType.getString(context,"name"),context.getSource()):PartyMapEditor.create(StringArgumentType.getString(context,"name"),StringArgumentType.getString(context,"gamemode"),context.getSource())))
                    .executes(context -> {
                        context.getSource().sendFeedback(Component.literal("§eChoose a game mode: /amap create <name> <amongus|hidenseek|hungergames|br|hotpotato|murdermystery>."));
                        return 0;
                    })))
                .then(ClientCommands.literal("edit").then(ClientCommands.argument("name", StringArgumentType.word())
                    .suggests((context, builder) -> SharedSuggestionProvider.suggest(PartyMapEditor.savedMapNames(), builder))
                    .executes(context -> PartyMapEditor.edit(StringArgumentType.getString(context, "name"), context.getSource()))))
                .then(ClientCommands.literal("use").then(ClientCommands.argument("name", StringArgumentType.word())
                    .suggests((context,builder)->SharedSuggestionProvider.suggest(PartyMapEditor.savedMapNames(),builder))
                    .executes(context -> PartyMapEditor.use(StringArgumentType.getString(context, "name"), context.getSource()))))
                .then(ClientCommands.literal("guide").executes(context->PartyMapEditor.guide(context.getSource()))
                    .then(ClientCommands.argument("gamemode",StringArgumentType.word())
                        .suggests((context,builder)->SharedSuggestionProvider.suggest(List.of("amongus","hidenseek","hungergames","br","hotpotato","murdermystery","memorybuilders","buildguess"),builder))
                        .executes(context->PartyMapEditor.guide(StringArgumentType.getString(context,"gamemode"),context.getSource()))))
                .then(ClientCommands.literal("next").executes(context->PartyMapEditor.nextGuide(context.getSource())))
                .then(ClientCommands.literal("guideback").executes(context->PartyMapEditor.previousGuide(context.getSource())))
                .then(ArenaPracticeBots.legacyPlaceCommand("setbot",null,false))
                .then(ClientCommands.literal("preview").executes(context -> PartyMapEditor.preview("",context.getSource()))
                    .then(ClientCommands.argument("name",StringArgumentType.word()).suggests((context,builder)->SharedSuggestionProvider.suggest(PartyMapEditor.savedMapNames(),builder))
                        .executes(context->PartyMapEditor.preview(StringArgumentType.getString(context,"name"),context.getSource()))))
                .then(ClientCommands.literal("convert").then(ClientCommands.argument("name",StringArgumentType.word())
                    .suggests((context,builder)->SharedSuggestionProvider.suggest(PartyMapEditor.savedMapNames(),builder))
                    .then(ClientCommands.argument("gamemode",StringArgumentType.word())
                        .suggests((context,builder)->SharedSuggestionProvider.suggest(List.of("amongus","hidenseek","hungergames","br","hotpotato","murdermystery"),builder))
                        .executes(context->PartyMapEditor.convert(StringArgumentType.getString(context,"name"),StringArgumentType.getString(context,"gamemode"),context.getSource())))))
                .then(ClientCommands.literal("delete").then(ClientCommands.argument("name",StringArgumentType.word())
                    .suggests((context,builder)->SharedSuggestionProvider.suggest(PartyMapEditor.savedMapNames(),builder))
                    .then(ClientCommands.argument("gamemode",StringArgumentType.word())
                        .suggests((context,builder)->SharedSuggestionProvider.suggest(
                            PartyMapEditor.availableGameModes(StringArgumentType.getString(context,"name")),builder))
                        .executes(context->PartyMapEditor.deleteMode(StringArgumentType.getString(context,"name"),StringArgumentType.getString(context,"gamemode"),context.getSource())))))
                .then(ClientCommands.literal("gamemode").then(ClientCommands.argument("mode",StringArgumentType.word())
                    .suggests((context,builder)->SharedSuggestionProvider.suggest(List.of("amongus","hidenseek","hungergames","br","hotpotato","murdermystery"),builder))
                    .executes(context->PartyMapEditor.setGameMode("",StringArgumentType.getString(context,"mode"),context.getSource()))))

                .then(ClientCommands.literal("spawn").executes(context->HungerGamesMapManager.spawn(context.getSource())))
                .then(ClientCommands.literal("chest").executes(context->HungerGamesMapManager.chest(context.getSource())))
                .then(ClientCommands.literal("podium").executes(context->HungerGamesMapManager.podium(context.getSource())))
                .then(ClientCommands.literal("pos1").executes(context->HungerGamesMapManager.pos1(context.getSource())))
                .then(ClientCommands.literal("pos2").executes(context->HungerGamesMapManager.pos2(context.getSource())))
                .then(ClientCommands.literal("rarechest").executes(context->HungerGamesMapManager.rareChest(context.getSource())))
                .then(ClientCommands.literal("chestitem").executes(context->HungerGamesMapManager.setChestItem(false,context.getSource())))
                .then(ClientCommands.literal("rarechestitem").executes(context->HungerGamesMapManager.setChestItem(true,context.getSource())))
                .then(ClientCommands.literal("warp").then(ClientCommands.argument("command",StringArgumentType.greedyString()).executes(context->HungerGamesMapManager.setWarpCommand(StringArgumentType.getString(context,"command"),context.getSource()))))
                .then(ClientCommands.literal("warppoint").executes(context->HungerGamesMapManager.setWarpPoint(context.getSource())))
                .then(ClientCommands.literal("startpoint").executes(context->HungerGamesMapManager.setStartPoint(context.getSource())))
                .then(ClientCommands.literal("track").executes(context->HungerGamesMapManager.toggleRoute(context.getSource())))
                .then(ClientCommands.literal("arenanext").executes(context->HungerGamesMapManager.nextGuide(context.getSource())))
                .then(ClientCommands.literal("arenaclear").then(ClientCommands.argument("section",StringArgumentType.word())
                    .suggests((context,builder)->SharedSuggestionProvider.suggest(List.of("spawns","chests","podium","countdown","bounds","all"),builder))
                    .executes(context->HungerGamesMapManager.clear(StringArgumentType.getString(context,"section"),context.getSource()))))
                .then(ClientCommands.literal("waypoint").executes(context->PartyMapEditor.setWaypoint(context.getSource())))
                .then(ClientCommands.literal("track").executes(context->PartyMapEditor.toggleWaypoint(context.getSource())))
                .then(ClientCommands.literal("paint").executes(context -> PartyMapEditor.setMode(PartyMapEditor.Mode.PAINT, context.getSource())))
                .then(ClientCommands.literal("erase").executes(context -> PartyMapEditor.setMode(PartyMapEditor.Mode.ERASE, context.getSource())))
                .then(ClientCommands.literal("fill").executes(context -> PartyMapEditor.fill(context.getSource())))
                .then(ClientCommands.literal("fillinside").executes(context -> PartyMapEditor.fillInside(context.getSource())))
                .then(ClientCommands.literal("pos1").executes(context -> PartyMapEditor.pos1(context.getSource())))
                .then(ClientCommands.literal("pos2").executes(context -> PartyMapEditor.pos2(context.getSource())))
                .then(ClientCommands.literal("done").executes(context -> PartyMapEditor.done(context.getSource())))
                .then(ClientCommands.literal("outline").executes(context -> PartyMapEditor.outline(context.getSource())))
                .then(ClientCommands.literal("settask").then(ClientCommands.argument("name", StringArgumentType.word())
                    .suggests((context,builder)->SharedSuggestionProvider.suggest(PartyMapEditor.savedMapNames(),builder))
                    .then(ClientCommands.argument("room", StringArgumentType.word())
                        .executes(context -> PartyMapEditor.setTask(StringArgumentType.getString(context, "name"), StringArgumentType.getString(context, "room"), context.getSource())))
                    .executes(context -> PartyMapEditor.setTask(StringArgumentType.getString(context, "name"), "", context.getSource()))))
                .then(ClientCommands.literal("setroom").then(ClientCommands.argument("name", StringArgumentType.word())
                    .suggests((context,builder)->SharedSuggestionProvider.suggest(PartyMapEditor.savedMapNames(),builder))
                    .executes(context -> PartyMapEditor.setRoom(StringArgumentType.getString(context, "name"), context.getSource()))
                    .then(ClientCommands.argument("room", StringArgumentType.word())
                        .executes(context -> PartyMapEditor.setRoom(StringArgumentType.getString(context, "name"), StringArgumentType.getString(context, "room"), context.getSource())))))
                .then(ClientCommands.literal("warpstatus").executes(c->PartyMapEditor.warpStatus(c.getSource())))
                .then(ClientCommands.literal("testwarp").executes(c->PartyMapEditor.testWarp(c.getSource())))
                .then(ClientCommands.literal("setwarp").then(ClientCommands.argument("command",StringArgumentType.greedyString())
                    .executes(context -> PartyMapEditor.setWarp("",StringArgumentType.getString(context,"command"),context.getSource()))))
                .then(ClientCommands.literal("setwarpmap").then(ClientCommands.argument("name",StringArgumentType.word())
                    .then(ClientCommands.argument("command",StringArgumentType.greedyString())
                        .executes(context -> PartyMapEditor.setWarp(StringArgumentType.getString(context,"name"),StringArgumentType.getString(context,"command"),context.getSource())))))
                .then(ClientCommands.literal("setlights").then(ClientCommands.argument("name", StringArgumentType.word())
                    .suggests((context,builder)->SharedSuggestionProvider.suggest(PartyMapEditor.savedMapNames(),builder))
                    .executes(context -> PartyMapEditor.setLights(StringArgumentType.getString(context, "name"), context.getSource()))))
                .then(ClientCommands.literal("test").then(ClientCommands.argument("name", StringArgumentType.word())
                    .suggests((context,builder)->SharedSuggestionProvider.suggest(PartyMapEditor.savedMapNames(),builder))
                    .then(ClientCommands.argument("game",StringArgumentType.word())
                        .suggests((context,builder)->SharedSuggestionProvider.suggest(List.of("amongus","hidenseek","hungergames","br","hotpotato","murdermystery"),builder))
                        .executes(context -> {
                            String map=StringArgumentType.getString(context,"name");
                            String game=StringArgumentType.getString(context,"game").toLowerCase(java.util.Locale.ROOT);
                            PartyMinigameState.Game selected=switch(game){
                                case "hidenseek" -> PartyMinigameState.Game.HIDE_AND_SEEK;
                                case "amongus" -> PartyMinigameState.Game.AMONG_US;
                                case "hungergames","br" -> PartyMinigameState.Game.HUNGER_GAMES;
                                case "murdermystery" -> PartyMinigameState.Game.MURDER_MYSTERY;
                                case "hotpotato" -> PartyMinigameState.Game.HOT_POTATO;
                                default -> null;
                            };
                            if(selected==null){context.getSource().sendFeedback(Component.literal("§cChoose amongus, hidenseek, hungergames/br or hotpotato."));return 0;}
                            if(selected==PartyMinigameState.Game.HOT_POTATO){
                                PartyMinigameState.startSoloHotPotatoMap(map);return PartyMinigameState.active()?1:0;
                            }
                            if(PartyMapEditor.use(map,context.getSource())==0)return 0;
                            PartyMinigameState.startSolo(selected);
                            return 1;
                        }))
                    .executes(context -> {
                        String map=StringArgumentType.getString(context,"name");
                        if(PartyMapEditor.use(map,context.getSource())==0)return 0;
                        String configured=PartyMapEditor.activeGameMode();
                        PartyMinigameState.Game selected=switch(configured){
                            case "hidenseek" -> PartyMinigameState.Game.HIDE_AND_SEEK;
                            case "hungergames","br" -> PartyMinigameState.Game.HUNGER_GAMES;
                            case "murdermystery" -> PartyMinigameState.Game.MURDER_MYSTERY;
                                case "hotpotato" -> PartyMinigameState.Game.HOT_POTATO;
                            default -> PartyMinigameState.Game.AMONG_US;
                        };
                        if(selected==PartyMinigameState.Game.HOT_POTATO)PartyMinigameState.startSoloHotPotatoMap(map);
                        else PartyMinigameState.startSolo(selected);
                        return 1;
                    })))
                .then(ClientCommands.literal("setmeetingbutton").executes(context->PartyMapEditor.setButton("",context.getSource())).then(ClientCommands.argument("name", StringArgumentType.word())
                    .suggests((context,builder)->SharedSuggestionProvider.suggest(PartyMapEditor.savedMapNames(),builder))
                    .executes(context -> PartyMapEditor.setButton(StringArgumentType.getString(context, "name"), context.getSource()))))
                .then(ClientCommands.literal("setmeeting").then(ClientCommands.argument("name", StringArgumentType.word())
                    .suggests((context,builder)->SharedSuggestionProvider.suggest(PartyMapEditor.savedMapNames(),builder))
                    .executes(context -> PartyMapEditor.setButton(StringArgumentType.getString(context, "name"), context.getSource()))))
                .then(ClientCommands.literal("cleartask").then(ClientCommands.argument("name", StringArgumentType.word())
                    .executes(context -> PartyMapEditor.removeTask(StringArgumentType.getString(context, "name"), context.getSource()))))
                .then(ClientCommands.literal("removetask").then(ClientCommands.argument("name", StringArgumentType.word())
                    .suggests((context,builder)->SharedSuggestionProvider.suggest(PartyMapEditor.savedMapNames(),builder))
                    .executes(context -> PartyMapEditor.removeTask(StringArgumentType.getString(context, "name"), context.getSource()))))
                .then(ClientCommands.literal("cleartasks").then(ClientCommands.argument("name", StringArgumentType.word())
                    .suggests((context,builder)->SharedSuggestionProvider.suggest(PartyMapEditor.savedMapNames(),builder))
                    .executes(context -> PartyMapEditor.clearTasks(StringArgumentType.getString(context, "name"), context.getSource()))))
                 .then(ClientCommands.literal("devmode").executes(context->setDevMode(developerMode?"off":"on",context.getSource()))
                    .then(ClientCommands.argument("password",StringArgumentType.word()).executes(context->setDevMode(StringArgumentType.getString(context,"password"),context.getSource()))))
                .then(ClientCommands.literal("button").executes(context -> PartyMapEditor.setButton("", context.getSource()))
                    .then(ClientCommands.argument("name", StringArgumentType.word())
                        .executes(context -> PartyMapEditor.setButton(StringArgumentType.getString(context, "name"), context.getSource()))))
                .then(ArenaPracticeBots.legacyPlaceCommand("placebot",null,true))
                .then(ClientCommands.literal("beacon").executes(context -> PartyMapEditor.toggleBeacons("", context.getSource()))
                    .then(ClientCommands.argument("name", StringArgumentType.word())
                        .executes(context -> PartyMapEditor.toggleBeacons(StringArgumentType.getString(context, "name"), context.getSource()))))
                .then(ClientCommands.literal("list").executes(context->{context.getSource().sendFeedback(Component.literal("§eSaved maps: "+String.join(", ",PartyMapEditor.savedMapNames())));return 1;}))
                .then(ClientCommands.literal("save").executes(context -> PartyMapEditor.save(context.getSource())))
                .then(ClientCommands.literal("stop").executes(context -> PartyMapEditor.stop(context.getSource()))));

            dispatcher.register(ClientCommands.literal("bmap").requires(source->authorizedDeveloper())
                .then(ClientCommands.literal("setcrate")
                    .executes(context -> setCrateModel("all",context.getSource()))
                    .then(ClientCommands.argument("type",StringArgumentType.word())
                        .suggests((context,builder)->SharedSuggestionProvider.suggest(List.of("all","companion","rare","mythic"),builder))
                        .executes(context->setCrateModel(StringArgumentType.getString(context,"type"),context.getSource()))))
                .then(ClientCommands.literal("resetcrate").executes(context->{CosmeticProfile.resetCrateModels();context.getSource().sendFeedback(Component.literal("§aCrate models reset."));return 1;}))
                .then(ClientCommands.literal("hall")
                    .then(ClientCommands.literal("create").then(ClientCommands.argument("name",StringArgumentType.word())
                        .executes(context->BingoHallManager.create(StringArgumentType.getString(context,"name"),context.getSource()))))
                    .then(ClientCommands.literal("edit").then(ClientCommands.argument("name",StringArgumentType.word())
                        .suggests((context,builder)->SharedSuggestionProvider.suggest(BingoHallManager.hallNames(),builder))
                        .executes(context->BingoHallManager.edit(StringArgumentType.getString(context,"name"),context.getSource()))))
                    .then(ClientCommands.literal("use").then(ClientCommands.argument("name",StringArgumentType.word())
                        .suggests((context,builder)->SharedSuggestionProvider.suggest(BingoHallManager.hallNames(),builder))
                        .executes(context->BingoHallManager.use(StringArgumentType.getString(context,"name"),context.getSource()))))
                    .then(ClientCommands.literal("list").executes(context->BingoHallManager.list(context.getSource())))
                    .then(ClientCommands.literal("addwarp").executes(context->BingoHallManager.setWarpPoint(context.getSource())))
                    .then(ClientCommands.literal("waypoint").executes(context->BingoHallManager.setWaypoint(context.getSource())))
                    .then(ClientCommands.literal("track").executes(context->BingoHallManager.toggleWaypoint(context.getSource())))
                    .then(ClientCommands.literal("guide").executes(context->BingoHallManager.guide(context.getSource()))))
                .then(ClientCommands.literal("guide").executes(context -> BingoHallManager.guide(context.getSource())))
                .then(ClientCommands.literal("addhat").then(ClientCommands.argument("name", StringArgumentType.word())
                    .then(ClientCommands.argument("availability", StringArgumentType.word())
                        .suggests((context, builder) -> SharedSuggestionProvider.suggest(List.of("shop", "battlepass"), builder))
                        .then(ClientCommands.argument("value", IntegerArgumentType.integer(0,1000000))
                            .executes(context -> registerCustomHat(context.getSource(),
                                StringArgumentType.getString(context, "name"),
                                StringArgumentType.getString(context, "availability"),
                                IntegerArgumentType.getInteger(context, "value")))))))
                .then(ClientCommands.literal("sethat").then(ClientCommands.argument("name", StringArgumentType.word())
                    .then(ClientCommands.argument("availability", StringArgumentType.word())
                        .suggests((context, builder) -> SharedSuggestionProvider.suggest(List.of("shop", "battlepass"), builder))
                        .then(ClientCommands.argument("value", IntegerArgumentType.integer(0,1000000))
                            .executes(context -> registerCustomHat(context.getSource(),
                                StringArgumentType.getString(context, "name"),
                                StringArgumentType.getString(context, "availability"),
                                IntegerArgumentType.getInteger(context, "value")))))))
                .then(ClientCommands.literal("createhat").then(ClientCommands.argument("name", StringArgumentType.word())
                    .then(ClientCommands.argument("availability", StringArgumentType.word())
                        .suggests((context, builder) -> SharedSuggestionProvider.suggest(List.of("shop", "battlepass"), builder))
                        .then(ClientCommands.argument("value", IntegerArgumentType.integer(0,1000000))
                            .executes(context -> registerCustomHat(context.getSource(),
                                StringArgumentType.getString(context, "name"),
                                StringArgumentType.getString(context, "availability"),
                                IntegerArgumentType.getInteger(context, "value")))))))
                .then(ClientCommands.literal("removehat").requires(src->authorizedDeveloper()).executes(c->removeCustomHat("",c.getSource()))
                    .then(ClientCommands.argument("name",StringArgumentType.word())
                        .suggests((c,b)->SharedSuggestionProvider.suggest(CosmeticProfile.customHats().stream().map(CosmeticProfile.CustomHat::name).toList(),b))
                        .executes(c->removeCustomHat(StringArgumentType.getString(c,"name"),c.getSource()))))
                .then(ClientCommands.literal("hats").requires(src->authorizedDeveloper()).executes(c->{
                    for(var hat:CosmeticProfile.customHats())c.getSource().sendFeedback(Component.literal("§e"+hat.name()+" — "+hat.id()+" — "+hat.availability()));
                    return 1;
                }))
                .then(ClientCommands.literal("hatfit").requires(src->authorizedDeveloper())
                    .then(ClientCommands.argument("name",StringArgumentType.word())
                        .suggests((c,b)->SharedSuggestionProvider.suggest(CosmeticProfile.customHats().stream().map(CosmeticProfile.CustomHat::name).toList(),b))
                        .then(ClientCommands.argument("pet",StringArgumentType.word())
                            .then(ClientCommands.argument("height",com.mojang.brigadier.arguments.DoubleArgumentType.doubleArg(-1,2))
                                .then(ClientCommands.argument("scale",com.mojang.brigadier.arguments.DoubleArgumentType.doubleArg(.1,2))
                                    .executes(c->{
                                        var hat=CosmeticProfile.findCustomHat(StringArgumentType.getString(c,"name"));
                                        boolean ok=hat!=null&&CosmeticProfile.setHatFit(StringArgumentType.getString(c,"pet"),hat.id(),com.mojang.brigadier.arguments.DoubleArgumentType.getDouble(c,"height"),com.mojang.brigadier.arguments.DoubleArgumentType.getDouble(c,"scale"));
                                        c.getSource().sendFeedback(Component.literal(ok?"§aSaved per-pet hat position and size.":"§cUnknown hat or invalid fit."));
                                        return ok?1:0;
                                    }))))))
                .then(ClientCommands.literal("setupnpc").executes(context -> PartyBingoNpc.setup(context.getSource())))
                .then(ClientCommands.literal("disney").then(ClientCommands.literal("snowwoman")
                    .then(ClientCommands.literal("set").executes(context -> PartyDisneySnowWoman.setTarget(context.getSource())))
                    .then(ClientCommands.literal("status").executes(context -> PartyDisneySnowWoman.status(context.getSource())))
                    .then(ClientCommands.literal("preview").executes(context -> PartyDisneySnowWoman.preview(context.getSource())))
                    .then(ClientCommands.literal("stop").executes(context -> PartyDisneySnowWoman.stopPreview(context.getSource())))
                    .then(ClientCommands.argument("part", StringArgumentType.word())
                        .suggests((context,builder) -> SharedSuggestionProvider.suggest(List.of("wool1","wool2","stick1","stick2","carrot","button1","button2"), builder))
                        .executes(context -> PartyDisneySnowWoman.setPart(StringArgumentType.getString(context,"part"), context.getSource())))))
                .then(ClientCommands.literal("setnpcname").then(ClientCommands.argument("name", StringArgumentType.greedyString())
                    .executes(context -> PartyBingoNpc.setNameConfig(StringArgumentType.getString(context, "name"), context.getSource()))))
                .then(ClientCommands.literal("setnpcskin").then(ClientCommands.argument("url", StringArgumentType.greedyString())
                    .executes(context -> PartyBingoNpc.setSkinConfig(StringArgumentType.getString(context, "url"), context.getSource()))))
                .then(ClientCommands.literal("setbingonumber")
                    .executes(context -> BingoHologramManager.setCurrentPosition(context.getSource()))
                    .then(ClientCommands.argument("number", IntegerArgumentType.integer(1, 90))
                        .executes(context -> PartyBingoNpc.setNumber(IntegerArgumentType.getInteger(context, "number"), context.getSource()))))
                .then(ClientCommands.literal("setbingolastfive").executes(context -> BingoHologramManager.setHistoryPosition(context.getSource())))
                .then(ClientCommands.literal("setbingohistory").executes(context -> BingoHologramManager.setHistoryPosition(context.getSource())))
                .then(ClientCommands.literal("recordwalk").executes(context -> PartyBingoNpc.recordWalk(context.getSource())))
                .then(ClientCommands.literal("stopwalk").executes(context -> PartyBingoNpc.stopWalk(context.getSource())))
                .then(ClientCommands.literal("playwalk").executes(context -> PartyBingoNpc.playWalk(context.getSource())))
                .then(ClientCommands.literal("preview").executes(context -> PartyBingoNpc.preview(context.getSource()))));

            dispatcher.register(ClientCommands.literal("partycosmetics").requires(source->authorizedDeveloper()).executes(c->deferCommandScreen(PartyCosmeticTransferScreen::open)).then(ClientCommands.literal("help").executes(context -> {
                var source=context.getSource();
                source.sendFeedback(Component.literal("§6§lPARTY COSMETICS — HELD ITEM SETUP"));
                source.sendFeedback(Component.literal("§e/bcosmetics sethat <name> <shop|battlepass> <price|tier> §7— Save a separate named held model (addhat/createhat aliases)."));
                source.sendFeedback(Component.literal("§e/bcosmetics hats §7— List hats. /bcosmetics hatfit <name> <pet> <height> <scale> — fit a custom hat to one pet."));
                source.sendFeedback(Component.literal("§e/bcosmetics removehat §7— Remove hat."));
                source.sendFeedback(Component.literal("§e/bcosmetics setcrate [companion|rare|mythic] §7— Save held crate model."));
                source.sendFeedback(Component.literal("§e/bcosmetics resetcrate §7— Reset crate models."));
                source.sendFeedback(Component.literal("§e/bcosmetics §7— Edit cosmetic catalog."));
                source.sendFeedback(Component.literal("§e/amap hungergames arsenal models §7— Separate HG/BR arsenal editor."));
                return 1;
            })));
            List<String> cosmeticIds = List.of(
                "wolf","toy_duck","mini_bee","villager","enderman","ender_dragon","slime","fox","axolotl","panda","turtle","parrot",
                "pet_pack_starter","pet_pack_mythic","accessory_hat","accessory_scarf","accessory_wings","accessory_crown",
                "accessory_glasses","accessory_bow","accessory_backpack","accessory_halo",
                "stamp_green","stamp_red","stamp_blue","stamp_pink","stamp_gold","stamp_purple","stamp_cyan","stamp_rainbow",
                "card_midnight","card_ocean","card_rose","card_gold","card_forest","card_lavender",
                "particle_hearts","particle_sparkles","particle_stars","particle_notes","particle_fireflies",
                "sound_default","sound_wolf","sound_dragon","sound_party","sound_robot");
            dispatcher.register(ClientCommands.literal("bcosmetics").requires(source->authorizedDeveloper())
                .then(ClientCommands.literal("accessories").executes(c->deferCommandScreen(()->Minecraft.getInstance().gui.setScreen(new PartyAccessoriesScreen()))).then(ClientCommands.literal("hg").executes(c->deferCommandScreen(()->Minecraft.getInstance().gui.setScreen(new PartyAccessoriesScreen(true))))))
                .executes(context -> {
                    context.getSource().sendFeedback(Component.literal("§b[Accessories • fit to pet]").withStyle(Style.EMPTY.withClickEvent(new ClickEvent.RunCommand("/bcosmetics accessories"))));
                    context.getSource().sendFeedback(Component.literal("§e/bmap cosmetics setcoin • setmic • seticon <id> • setpassicon <tier> [slot] • setpassreward <tier> <id> • reclaimpass <tier> [slot] [id]"));
                    context.getSource().sendFeedback(Component.literal("§6§lCOSMETIC CATALOG — click an item to edit its shop settings:"));
                    for (String id : cosmeticIdsWithHats(cosmeticIds)) {
                        Component line = Component.literal("§e• " + id.replace('_',' '))
                            .withStyle(Style.EMPTY.withClickEvent(new ClickEvent.RunCommand("/bcosmetics edit " + id)));
                        context.getSource().sendFeedback(line);
                    }
                    return 1;
                })
                .then(ClientCommands.literal("edit").executes(c->deferCommandScreen(PartyCosmeticTransferScreen::open)).then(ClientCommands.argument("id", StringArgumentType.word())
                    .suggests((context, builder) -> SharedSuggestionProvider.suggest(cosmeticIdsWithHats(cosmeticIds), builder))
                    .executes(context -> {
                        String id = StringArgumentType.getString(context, "id");
                        var source = context.getSource();
                        source.sendFeedback(Component.literal("§6Editing §e" + id + " §6— price override: "
                            + CosmeticProfile.shopPrice(id, -1) + ", tier: " + CosmeticProfile.cosmeticTier(id)
                            + ", crate: " + CosmeticProfile.cosmeticCrate(id)));
                        source.sendFeedback(Component.literal("§a[SET PRICE]").withStyle(Style.EMPTY.withClickEvent(
                            new ClickEvent.SuggestCommand("/bcosmetics price " + id + " "))));
                        source.sendFeedback(Component.literal("§b[SET TIER]").withStyle(Style.EMPTY.withClickEvent(
                            new ClickEvent.SuggestCommand("/bcosmetics tier " + id + " "))));
                        source.sendFeedback(Component.literal("§d[ADD TO CRATE]").withStyle(Style.EMPTY.withClickEvent(
                            new ClickEvent.SuggestCommand("/bcosmetics crate " + id + " "))));
                        return 1;
                    })))
                .then(ClientCommands.literal("price").then(ClientCommands.argument("id", StringArgumentType.word())
                    .suggests((context, builder) -> SharedSuggestionProvider.suggest(cosmeticIdsWithHats(cosmeticIds), builder))
                    .then(ClientCommands.argument("amount", IntegerArgumentType.integer(0, 1000000))
                        .executes(context -> {
                            String id = StringArgumentType.getString(context, "id");
                            int price = IntegerArgumentType.getInteger(context, "amount");
                            boolean ok = CosmeticProfile.setCosmeticPrice(id, price);
                            context.getSource().sendFeedback(Component.literal(ok
                                ? "§aShop price for " + id + " set to " + price + " Bingold."
                                : "§cInvalid cosmetic or price."));
                            return ok ? 1 : 0;
                        }))))
                .then(ClientCommands.literal("tier").then(ClientCommands.argument("id", StringArgumentType.word())
                    .suggests((context, builder) -> SharedSuggestionProvider.suggest(cosmeticIdsWithHats(cosmeticIds), builder))
                    .then(ClientCommands.argument("tier", IntegerArgumentType.integer(0, 60))
                        .executes(context -> {
                            String id = StringArgumentType.getString(context, "id");
                            int tier = IntegerArgumentType.getInteger(context, "tier");
                            boolean ok = CosmeticProfile.setCosmeticTier(id, tier);
                            context.getSource().sendFeedback(Component.literal(ok
                                ? "§aBattle Pass tier metadata for " + id + " set to " + tier + "."
                                : "§cInvalid cosmetic or tier."));
                            return ok ? 1 : 0;
                        }))))
                .then(ClientCommands.literal("crate").then(ClientCommands.argument("id", StringArgumentType.word())
                    .suggests((context, builder) -> SharedSuggestionProvider.suggest(cosmeticIdsWithHats(cosmeticIds), builder))
                    .then(ClientCommands.argument("crate", StringArgumentType.word())
                        .suggests((context, builder) -> SharedSuggestionProvider.suggest(
                            List.of("none","crate_companion","crate_rare","crate_mythic"), builder))
                        .executes(context -> {
                            String id = StringArgumentType.getString(context, "id");
                            String crate = StringArgumentType.getString(context, "crate");
                            boolean ok = CosmeticProfile.setCosmeticCrate(id, crate);
                            context.getSource().sendFeedback(Component.literal(ok
                                ? "§a" + id + (crate.equals("none") ? " removed from crates." : " added to " + crate + ".")
                                : "§cChoose none, crate_companion, crate_rare or crate_mythic."));
                            return ok ? 1 : 0;
                        })))));
            dispatcher.register(ClientCommands.literal("potato")
                .executes(context->{Minecraft.getInstance().gui.setScreen(new PartyGamesMenuScreen());return 1;})
                .then(ClientCommands.literal("shop").executes(context->PartyGamesClient.deferCommandScreen(TntTagShopScreen::open)))
                .then(ClientCommands.literal("start").executes(context->{PartyGamesMenuScreen.startPartyMode(PartyMinigameState.Game.HOT_POTATO);return 1;})
                    .then(ClientCommands.argument("map",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(PartyMinigameMapScreen.mapsFor(PartyMinigameState.Game.HOT_POTATO),b))
                        .executes(c->{PartyGamesMenuScreen.startMinigameWithMap(PartyMinigameState.Game.HOT_POTATO,StringArgumentType.getString(c,"map"));return PartyMinigameState.active()?1:0;})))
                .then(ClientCommands.literal("add").then(ClientCommands.argument("player", StringArgumentType.word())
                    .suggests((context, builder) -> SharedSuggestionProvider.suggest(serverTabPlayerNames(), builder))
                    .executes(context -> PartyMinigameState.addPotatoPlayer(StringArgumentType.getString(context, "player"), context.getSource()))))
                .then(ClientCommands.literal("remove").then(ClientCommands.argument("player", StringArgumentType.word())
                    .suggests((context, builder) -> SharedSuggestionProvider.suggest(serverTabPlayerNames(), builder))
                    .executes(context -> PartyMinigameState.removePotatoPlayer(StringArgumentType.getString(context, "player"), context.getSource()))))
                .then(ClientCommands.literal("list").executes(context -> PartyMinigameState.listPotatoPlayers(context.getSource())))
                .then(ClientCommands.literal("clear").executes(context -> PartyMinigameState.clearPotatoPlayers(context.getSource()))));
            java.util.function.Consumer<String> registerHotPotatoCommand = root -> dispatcher.register(ClientCommands.literal(root)
                .executes(context -> {Minecraft.getInstance().gui.setScreen(new PartyGamesMenuScreen());return 1;})
                .then(ClientCommands.literal("shop").executes(context->PartyGamesClient.deferCommandScreen(TntTagShopScreen::open)))
                .then(ClientCommands.literal("start").executes(context->{PartyGamesMenuScreen.startPartyMode(PartyMinigameState.Game.HOT_POTATO);return 1;})
                    .then(ClientCommands.argument("map",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(PartyMinigameMapScreen.mapsFor(PartyMinigameState.Game.HOT_POTATO),b))
                        .executes(c->{PartyGamesMenuScreen.startMinigameWithMap(PartyMinigameState.Game.HOT_POTATO,StringArgumentType.getString(c,"map"));return PartyMinigameState.active()?1:0;})))
                .then(ClientCommands.literal("addplayer").then(ClientCommands.argument("player", StringArgumentType.word())
                    .suggests((context, builder) -> SharedSuggestionProvider.suggest(serverTabPlayerNames(), builder))
                    .executes(context -> PartyMinigameState.addPotatoPlayer(StringArgumentType.getString(context, "player"), context.getSource()))))
                .then(ClientCommands.literal("removeplayer").then(ClientCommands.argument("player", StringArgumentType.word())
                    .suggests((context, builder) -> SharedSuggestionProvider.suggest(serverTabPlayerNames(), builder))
                    .executes(context -> PartyMinigameState.removePotatoPlayer(StringArgumentType.getString(context, "player"), context.getSource()))))
                .then(ClientCommands.literal("players").executes(context -> PartyMinigameState.listPotatoPlayers(context.getSource())))
                .then(ClientCommands.literal("end").executes(context -> {
                    boolean ended = PartyMinigameState.endHotPotato();
                    context.getSource().sendFeedback(Component.literal(ended
                        ? "§eHot Potato game ended."
                        : "§cOnly the host can end an active Hot Potato game."));
                    return ended ? 1 : 0;
                })));
            registerHotPotatoCommand.accept("hotpotato");
            registerHotPotatoCommand.accept("tnttag");
            
            dispatcher.register(ClientCommands.literal("testgame").then(ClientCommands.argument("game",StringArgumentType.word()).suggests((context,builder)->SharedSuggestionProvider.suggest(List.of("amongus","hidenseek","hotpotato","hungergames"),builder)).executes(context -> {
                if(!developerMode){context.getSource().sendFeedback(Component.literal("§cDeveloper mode is disabled. Enable it with /amap devmode on."));return 0;}
                String name=StringArgumentType.getString(context,"game").toLowerCase(java.util.Locale.ROOT).replace("_","").replace("-","");
                PartyMinigameState.Game selected=switch(name){case "amongus"->PartyMinigameState.Game.AMONG_US;case "hidenseek"->PartyMinigameState.Game.HIDE_AND_SEEK;case "hotpotato"->PartyMinigameState.Game.HOT_POTATO;case "hungergames"->PartyMinigameState.Game.HUNGER_GAMES;default->null;};
                if(selected==null){context.getSource().sendFeedback(Component.literal("§cUnknown game. Use amongus, hidenseek, hotpotato or hungergames."));return 0;}
                Minecraft.getInstance().execute(()->{PartyMinigameState.startSolo(selected);if(selected==PartyMinigameState.Game.AMONG_US||selected==PartyMinigameState.Game.HIDE_AND_SEEK||selected==PartyMinigameState.Game.HUNGER_GAMES)Minecraft.getInstance().gui.setScreen(null);else Minecraft.getInstance().gui.setScreen(new PartyMinigameScreen());});
                context.getSource().sendFeedback(Component.literal("§aStarting solo test: "+selected.name()+"."));return 1;
            })));
            dispatcher.register(ClientCommands.literal("npcpet").requires(source->authorizedDeveloper())
                .then(ClientCommands.literal("skin").then(ClientCommands.argument("pet",StringArgumentType.word())
                    .then(ClientCommands.argument("url",StringArgumentType.greedyString()).executes(context->{
                        String pet=StringArgumentType.getString(context,"pet").toLowerCase(java.util.Locale.ROOT),url=StringArgumentType.getString(context,"url");
                        if(pet.equals("deadpool"))pet="deadpool_pet";
                        if(!CosmeticProfile.setNpcSkin(pet,url)){context.getSource().sendFeedback(Component.literal("§cUse an NPC identifier and direct HTTPS skin URL."));return 0;}
                        context.getSource().sendFeedback(Component.literal("§aNPC skin saved for "+pet+"."));return 1;
                    })))));
            dispatcher.register(ClientCommands.literal("devtutorial").executes(context -> {
                Minecraft.getInstance().execute(() -> Minecraft.getInstance().gui.setScreen(new PartyDeveloperTutorialScreen()));
                context.getSource().sendFeedback(Component.literal("§aOpening the Party Games developer tutorials."));
                return 1;
            }).then(ClientCommands.argument("mode",StringArgumentType.word())
                .suggests((context,builder)->SharedSuggestionProvider.suggest(PartySetupGuides.suggestions(),builder))
                .executes(context -> {
                    String mode=StringArgumentType.getString(context,"mode").toLowerCase(java.util.Locale.ROOT);
                    Minecraft.getInstance().execute(() -> Minecraft.getInstance().gui.setScreen(new PartyDeveloperTutorialScreen(mode)));
                    return 1;
                })));
            java.util.function.Consumer<String> registerHungerGamesCommands = root -> dispatcher.register(ClientCommands.literal(root)
                .executes(context -> openCommandDestination(MenuCommandRouting.Destination.HUNGER_GAMES))
                .then(ClientCommands.literal("models").requires(src->authorizedDeveloper()).executes(c->{Minecraft.getInstance().execute(()->Minecraft.getInstance().gui.setScreen(new HungerArsenalScreen()));return 1;}))
                .then(ClientCommands.literal("cosmetics").requires(src->authorizedDeveloper()).executes(c->{Minecraft.getInstance().execute(()->Minecraft.getInstance().gui.setScreen(new HungerArsenalScreen()));return 1;}))
                .then(ClientCommands.literal("accessories").requires(src->authorizedDeveloper()).executes(c->deferCommandScreen(()->Minecraft.getInstance().gui.setScreen(new PartyAccessoriesScreen(true)))))
                .then(ClientCommands.literal("lobby").executes(ctx->{if(PartyMinigameState.hungerLobbyActive())Minecraft.getInstance().gui.setScreen(new PartyServerLobbyScreen(true));else HungerPublicLobby.openScreen();return 1;}))
                .then(ClientCommands.literal("solos").executes(ctx->PartyMinigameState.setHungerDuos(false)?1:0))
                .then(ClientCommands.literal("duos").executes(ctx->PartyMinigameState.setHungerDuos(true)?1:0))
                .then(mapTest(PartyMinigameState.Game.HUNGER_GAMES))
                .then(ArenaPracticeBots.placeCommand("addbot",PartyMinigameState.Game.HUNGER_GAMES))
                .then(ArenaPracticeBots.placeCommand("placebot",PartyMinigameState.Game.HUNGER_GAMES))
                .then(ArenaPracticeBots.commands(PartyMinigameState.Game.HUNGER_GAMES))
                .then(ClientCommands.literal("add").then(ClientCommands.argument("player", StringArgumentType.word())
                    .suggests((context, builder) -> SharedSuggestionProvider.suggest(serverTabPlayerNames(), builder))
                    .executes(context -> PartyMinigameState.addHungerGamesPlayer(StringArgumentType.getString(context, "player"), context.getSource()))))
                .then(ClientCommands.literal("remove").then(ClientCommands.argument("player", StringArgumentType.word())
                    .suggests((context, builder) -> SharedSuggestionProvider.suggest(serverTabPlayerNames(), builder))
                    .executes(context -> PartyMinigameState.removeHungerGamesPlayer(StringArgumentType.getString(context, "player"), context.getSource()))))
                .then(hungerGrantCommand())
                .then(ClientCommands.literal("clearinventory").executes(c->PartyMinigameState.clearHungerInventory(c.getSource())))
                .then(ClientCommands.literal("kill").requires(src->authorizedDeveloper()).then(ClientCommands.argument("player",StringArgumentType.greedyString())
                    .executes(c->PartyMinigameState.killHungerTestSubject(StringArgumentType.getString(c,"player"),c.getSource()))))
                .then(ClientCommands.literal("list").executes(context -> PartyMinigameState.listHungerGamesPlayers(context.getSource())))
                .then(ClientCommands.literal("status").executes(context -> PartyMinigameState.hungerStatus(context.getSource())))
                .then(ClientCommands.literal("clear").executes(context -> PartyMinigameState.clearHungerGamesPlayers(context.getSource())))
                .then(ClientCommands.literal("start").executes(context -> startHungerGames(context.getSource())))
                .then(ClientCommands.literal("forcestart").requires(src->authorizedDeveloper()).executes(c->PartyMinigameState.forceHungerStart(c.getSource())))
                .then(ClientCommands.literal("end").executes(context -> exitHungerGames(context.getSource(), true)))
                .then(ClientCommands.literal("leave").executes(context -> exitHungerGames(context.getSource(), false)))
                .then(ClientCommands.literal("removeplayer").then(ClientCommands.argument("player", StringArgumentType.word())
                    .suggests((context, builder) -> SharedSuggestionProvider.suggest(serverTabPlayerNames(), builder))
                    .executes(context -> PartyMinigameState.removeHungerGamesPlayer(StringArgumentType.getString(context, "player"), context.getSource()))))
                .then(ClientCommands.literal("addplayer").then(ClientCommands.argument("player", StringArgumentType.word())
                    .suggests((context, builder) -> SharedSuggestionProvider.suggest(serverTabPlayerNames(), builder))
                    .executes(context -> PartyMinigameState.addHungerGamesPlayer(
                        StringArgumentType.getString(context, "player"), context.getSource()))))
                .then(ClientCommands.literal("create").then(ClientCommands.argument("name", StringArgumentType.word())
                    .executes(context -> HungerGamesMapManager.create(
                        StringArgumentType.getString(context, "name"), context.getSource()))))

                .then(ClientCommands.literal("map").executes(context -> HungerGamesMapManager.list(context.getSource()))
                    .then(ClientCommands.argument("name", StringArgumentType.word())
                        .suggests((context, builder) -> SharedSuggestionProvider.suggest(HungerGamesMapManager.mapNames(), builder))
                        .executes(context -> HungerGamesMapManager.use(
                            StringArgumentType.getString(context, "name"), context.getSource())))));
            registerHungerGamesCommands.accept("hg");
            registerHungerGamesCommands.accept("br");
            for(String alias:List.of("hungergames","hunger_games","battleroyale","battle_royale"))registerHungerGamesCommands.accept(alias);
            dispatcher.register(ClientCommands.literal("memorybuilders").executes(ctx->{Minecraft.getInstance().gui.setScreen(new PartyGamesMenuScreen());return 1;}));
            for(var duelEntry:java.util.Map.of("rockpaperscissors",QuickDuelState.Game.ROCK_PAPER_SCISSORS,"rps",QuickDuelState.Game.ROCK_PAPER_SCISSORS,
                    "connectfour",QuickDuelState.Game.CONNECT_FOUR,"connect4",QuickDuelState.Game.CONNECT_FOUR,
                    "tictactoe",QuickDuelState.Game.TIC_TAC_TOE,"ttt",QuickDuelState.Game.TIC_TAC_TOE,
                    "memorymatch",QuickDuelState.Game.MEMORY_MATCH).entrySet()){
                var duel=duelEntry.getValue();
                dispatcher.register(ClientCommands.literal(duelEntry.getKey()).executes(ctx->{Minecraft.getInstance().execute(()->QuickDuelScreen.open(duel));return 1;})
                    .then(ClientCommands.literal("start").executes(ctx->{Minecraft.getInstance().execute(()->QuickDuelScreen.open(duel));return 1;}))
                    .then(ClientCommands.literal("open").executes(ctx->{Minecraft.getInstance().execute(()->QuickDuelScreen.open(duel));return 1;}))
                    .then(ClientCommands.literal("end").executes(ctx->{if(!QuickDuelState.hasMatch()||QuickDuelState.game()!=duel)return 0;if(!QuickDuelState.canEnd())return PartyGameLeave.hostOnly(ctx.getSource());QuickDuelState.stop();return 1;}))
                    .then(ClientCommands.literal("leave").executes(ctx->{if(!QuickDuelState.hasMatch()||QuickDuelState.game()!=duel)return 0;QuickDuelState.stop();return 1;})));
            }
            for(String alias:List.of("drawguess","skribbl","skribblio"))dispatcher.register(ClientCommands.literal(alias).executes(ctx->{Minecraft.getInstance().execute(()->PartyDrawingGames.open(PartyDrawingGames.Game.DRAW_GUESS));return 1;})
                .then(ClientCommands.literal("end").executes(ctx->{if(!PartyDrawingGames.solo()&&!PartyDrawingGames.isHost())return PartyGameLeave.hostOnly(ctx.getSource());PartyDrawingGames.end();return 1;}))
                .then(ClientCommands.literal("leave").executes(ctx->{PartyDrawingGames.end();return 1;})));
            dispatcher.register(ClientCommands.literal("garticphone").executes(ctx->{Minecraft.getInstance().execute(()->PartyDrawingGames.open(PartyDrawingGames.Game.GARTIC_PHONE));return 1;})
                .then(ClientCommands.literal("end").executes(ctx->{if(!PartyDrawingGames.solo()&&!PartyDrawingGames.isHost())return PartyGameLeave.hostOnly(ctx.getSource());PartyDrawingGames.end();return 1;}))
                .then(ClientCommands.literal("leave").executes(ctx->{PartyDrawingGames.end();return 1;})));
            dispatcher.register(PartyHangman.commands());
            dispatcher.register(PartyGuessWho.commands());
            for(String alias:List.of("npat","categories"))dispatcher.register(ClientCommands.literal(alias).executes(ctx->{Minecraft.getInstance().execute(PartyNpat::open);return 1;}).then(ClientCommands.literal("leave").executes(ctx->{PartyNpat.stop();return 1;})));
            dispatcher.register(PracticeBots.commands());
            for(String alias:List.of("partycards","familycards"))dispatcher.register(ClientCommands.literal(alias).executes(ctx->{Minecraft.getInstance().execute(PartyFamilyCards::open);return 1;})
                .then(ClientCommands.literal("end").executes(ctx->{if(PartyGamesRelayClient.isConnected()&&!PartyFamilyCards.localHost())return PartyGameLeave.hostOnly(ctx.getSource());PartyFamilyCards.stop();return 1;}))
                .then(ClientCommands.literal("leave").executes(ctx->{PartyFamilyCards.stop();return 1;})));
            dispatcher.register(PartyBoardTables.arrivalCommands());
            dispatcher.register(ClientCommands.literal("buildguess").executes(ctx->{Minecraft.getInstance().execute(BuildGuess::open);return 1;})
                .then(ClientCommands.literal("guess").then(ClientCommands.argument("word",StringArgumentType.greedyString()).executes(ctx->BuildGuess.guess(StringArgumentType.getString(ctx,"word"),ctx.getSource()))))
                .then(ClientCommands.literal("end").executes(ctx->{if(!BuildGuess.canEnd())return PartyGameLeave.hostOnly(ctx.getSource());BuildGuess.stop();return 1;}))
                .then(ClientCommands.literal("leave").executes(ctx->{BuildGuess.stop();return 1;})));
            for(String alias:List.of("minigames","partyminigames"))dispatcher.register(ClientCommands.literal(alias)
                .executes(c->openCommandDestination(MenuCommandRouting.Destination.MINIGAMES)));
            dispatcher.register(ClientCommands.literal("bingocreate").executes(context -> {
                PartyGamesRelayClient.createLobby(net.minecraft.client.Minecraft.getInstance().getUser().getName());
                context.getSource().sendFeedback(Component.literal("§eCreating Bingo party..."));
                return 1;
            }));
            dispatcher.register(ClientCommands.literal("bingoleave").executes(context -> {
                PartyGamesGameState.endByHost();
                PartyGamesRelayClient.leave();
                context.getSource().sendFeedback(Component.literal("§eLeft Bingo party."));
                return 1;
            }));
            dispatcher.register(ClientCommands.literal("bingodev").executes(c->{if(!authorizedDeveloper())return 0;Minecraft.getInstance().gui.setScreen(new BingoToolsScreen(null));return 1;})
                .then(ClientCommands.argument("code", StringArgumentType.word()).executes(context -> {
                    boolean redeemed = CosmeticProfile.redeemDeveloperCode(StringArgumentType.getString(context, "code"));
                    context.getSource().sendFeedback(Component.literal(redeemed
                        ? "§aDeveloper code accepted: +50,000 Bingold."
                        : "§cInvalid code or this developer code has already been redeemed."));
                    return redeemed ? 1 : 0;
                })));
            java.util.function.Consumer<String> registerImageTest = root -> dispatcher.register(ClientCommands.literal(root)
                .executes(c->{Minecraft.getInstance().gui.setScreen(new BingoToolsScreen());return 1;})
                .then(ClientCommands.literal("british").executes(c->{Minecraft.getInstance().gui.setScreen(new BingoToolsScreen(PartyGamesGameState.Mode.BRITISH_90));return 1;}))
                .then(ClientCommands.literal("american").executes(c->{Minecraft.getInstance().gui.setScreen(new BingoToolsScreen(PartyGamesGameState.Mode.AMERICAN_75));return 1;}))
                .then(ClientCommands.literal("arcade").executes(c->{Minecraft.getInstance().gui.setScreen(new BingoToolsScreen(PartyGamesGameState.Mode.ARCADE_4X4));return 1;}))
                .then(ClientCommands.literal("pokemon").executes(c -> testImage(c.getSource(), PartyGamesImageTheme.Theme.POKEMON)))
                .then(ClientCommands.literal("imaginefun").executes(c -> testImage(c.getSource(), PartyGamesImageTheme.Theme.IMAGINEFUN)))
                .then(ClientCommands.literal("if").executes(c -> testImage(c.getSource(), PartyGamesImageTheme.Theme.IMAGINEFUN)))
                .then(ClientCommands.literal("food").executes(context -> testImage(context.getSource(), PartyGamesImageTheme.Theme.FOOD)))
                .then(ClientCommands.literal("fortnite").executes(context -> testImage(context.getSource(), PartyGamesImageTheme.Theme.FORTNITE)))
                .then(ClientCommands.literal("marvel").executes(context -> testImage(context.getSource(), PartyGamesImageTheme.Theme.MARVEL)))
                .then(ClientCommands.literal("disney").executes(context -> testImage(context.getSource(), PartyGamesImageTheme.Theme.DISNEY))));
            registerImageTest.accept("bingotestsound");
            registerImageTest.accept("bingosoundpreview");
            dispatcher.register(PartyRhythmRide.commands("rhythm"));
            dispatcher.register(PartyRhythm.commands("keyboardwarrior"));
            dispatcher.register(PartyRhythmRide.commands("ride"));
            dispatcher.register(PartyRhythmRide.commands("rhythmride"));
            for(String alias:List.of("toystory","toystorymania","midwaymania","mania"))dispatcher.register(PartyToyMania.commands(alias));
            for(String alias:List.of("toystory2","toystorymania2","midwaymania2"))dispatcher.register(PartyToyMania.buzzCommands(alias));
            for(String alias:List.of("lava","floorislava"))dispatcher.register(PartyFloorLava.commands(alias));
            dispatcher.register(PartyMemoryFour.commands("memoryfour"));
            dispatcher.register(PartyMemoryFour.commands("insideout"));
            dispatcher.register(ClientCommands.literal("tabletop").executes(ctx->{PartyGamesMenuScreen.openTabletopGames();return 1;}));
            dispatcher.register(BendieFireworkLauncher.command());
            dispatcher.register(TowerSurveyEditor.commands("toweredit"));
            dispatcher.register(PartyRideRecorder.commands());
            dispatcher.register(PartySmallWorld.commands());
            dispatcher.register(PartyAlbum.commands());
            dispatcher.register(NetworkPlayerScanner.commands());
            dispatcher.register(NearbyPlayerVisibility.hideCommand());
            dispatcher.register(NearbyPlayerVisibility.showCommand());
            dispatcher.register(NearbyPlayerVisibility.unhideCommand());
            organizeCommands(dispatcher);
            ShowCommands.register(dispatcher);
        });

        for(var layer:List.of(VanillaHudElements.HOTBAR,VanillaHudElements.HEALTH_BAR,VanillaHudElements.ARMOR_BAR,VanillaHudElements.FOOD_BAR,VanillaHudElements.INFO_BAR,VanillaHudElements.EXPERIENCE_LEVEL,VanillaHudElements.HELD_ITEM_TOOLTIP))
            HudElementRegistry.replaceElement(layer,old->(graphics,delta)->{if(!PartyMinigameState.hungerHudActive()&&!(PartyMystery.playing()&&(layer.equals(VanillaHudElements.HOTBAR)||layer.equals(VanillaHudElements.HELD_ITEM_TOOLTIP)))&&!MemoryBuilders.controlsActive()&&!BuildGuess.controlsActive()&&!BuildBattle.controlsActive()&&!PartyToyMania.controlsActive())old.extractRenderState(graphics,delta);});

        HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR,old->(graphics,delta)->{if(!PartyToyMania.controlsActive())old.extractRenderState(graphics,delta);});
        PartyRhythmRideCosmetics.registerHudFilters();
        HudElementRegistry.addLast(
            Identifier.fromNamespaceAndPath(MOD_ID, "party_games_hud"),
            new PartyGamesHud()
        );

        HudElementRegistry.addLast(
            Identifier.fromNamespaceAndPath(MOD_ID, "party_minigame_task_hud"),
            new PartyMinigameHud()
        );
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(MOD_ID,"memory_builders_hud"),(g,d)->MemoryBuilders.hud(g));
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(MOD_ID,"build_battle_hud"),(g,d)->BuildBattle.hud(g));
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(MOD_ID,"rhythm_hud"),(g,d)->PartyRhythm.render(g));
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(MOD_ID,"toy_mania_hud"),(g,d)->PartyToyMania.hud(g));
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(MOD_ID,"floor_lava_hud"),(g,d)->PartyFloorLava.hud(g));
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(MOD_ID,"memory_four_hud"),(g,d)->PartyMemoryFour.hud(g));
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(MOD_ID,"board_result_hud"),(g,d)->PartyBoardResults.hud(g));
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(MOD_ID,"hangman_letters_hud"),(g,d)->PartyHangmanHud.render(g));
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(MOD_ID,"guesswho_hud"),(g,d)->PartyGuessWho.hud(g));
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(MOD_ID,"parade_hud"),(g,d)->{PartyParadeFinale.renderHud(g);PartyParadeBoundary.hud(g);});
        // Ride is a complete gameplay viewport; draw it after other party overlays, once.
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(MOD_ID,"ride_hud"),(g,d)->PartyRhythmRide.hud(g));

        ScreenEvents.BEFORE_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if(PartyRecentChatOverlay.owns(screen))ScreenEvents.afterExtract(screen).register((current,graphics,mx,my,delta)->PartyRecentChatOverlay.render(current,graphics));
            // Key mappings normally route through gameplay input, not an open Screen.
            // Consume the same rebindable key from active game screens as well.
            if(isGameSheet(screen))net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents.allowKeyPress(screen).register((current,event)->{
                if(TOGGLE_BOARD.matches(event)&&sheetAvailable(screenKind(current))){screenToggleRequested=true;return false;}
                return true;
            });
            if (screen instanceof ChatScreen) {
                net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents.allowKeyPress(screen).register((current,event)->{
                    if((QuickDuelPopout.enabled()||PartyCheckersPopout.enabled()||PartyFamilyCardPopout.enabled())&&TOGGLE_BOARD.matches(event)){screenToggleRequested=true;return false;}return true;
                });
                ScreenEvents.afterExtract(screen).register((currentScreen, graphics, mouseX, mouseY, tickProgress) -> {PartyBingoPopout.render(graphics);PartyCheckersPopout.render(graphics);QuickDuelPopout.render(graphics);PartyFamilyCardPopout.render(graphics);HungerInventoryOverlay.render(graphics,mouseX,mouseY);PartyHangmanHud.renderChat(graphics,mouseX,mouseY);});
                ScreenMouseEvents.allowMouseClick(screen).register((current,click)->!PartyHangmanHud.clickChat(current,click)&&!HungerInventoryOverlay.click(current,click)&&!PartyFamilyCardPopout.click(current,click)&&!QuickDuelPopout.click(current,click)&&!PartyCheckersPopout.click(current,click)&&!PartyBingoPopout.handleChatClick(current,click));
                ScreenMouseEvents.allowMouseDrag(screen).register((current,drag,dx,dy)->!HungerInventoryOverlay.drag(current,drag,dx,dy)&&!PartyFamilyCardPopout.drag(current,drag,dx,dy)&&!QuickDuelPopout.drag(current,drag,dx,dy)&&!PartyCheckersPopout.drag(current,drag,dx,dy)&&!PartyBingoPopout.handleChatDrag(current,drag,dx,dy));
                ScreenMouseEvents.allowMouseRelease(screen).register((current,release)->!HungerInventoryOverlay.release(current,release)&&!PartyFamilyCardPopout.release(current,release)&&!QuickDuelPopout.release(current,release)&&!PartyCheckersPopout.release(current,release)&&!PartyBingoPopout.handleChatRelease(current,release));
            }
        });

        ClientTickEvents.START_CLIENT_TICK.register(client->{
            if(client.player!=null&&client.gui.screen()==null&&client.options.keyPickItem.isDown()&&PartyParadeFinale.handleMiddleClick())
                while(client.options.keyPickItem.consumeClick()){}
        });
        ClientTickEvents.START_CLIENT_TICK.register(PartyGamesClient::restrictMinigameFlight);
        BendieFireworkLauncher.setSender(PartyGamesRelayClient::sendBendieFirework);
        ClientTickEvents.START_CLIENT_TICK.register(HungerInventoryOverlay::tickInput);
        ClientTickEvents.START_CLIENT_TICK.register(PartyMinigameState::suppressHungerKnockedInput);
        ClientTickEvents.START_CLIENT_TICK.register(PartyMinigameState::amongKillInput);
        ClientTickEvents.START_CLIENT_TICK.register(PartyRhythm::suppressBindings);
        ClientTickEvents.START_CLIENT_TICK.register(BuildBattle::suppressBindings);
        ClientTickEvents.START_CLIENT_TICK.register(TowerSurveyEditor::suppressBindings);
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            restrictMinigameFlight(client);
            if(client.level==null)ParkItems.cache.clear();PartyGamesGameScreen.clearPreviewIfWorldChanged(client.level);
            WorldGameExclusivity.tick();closeConflictingWorldSheet(client);
            if(client.level==null)minimizedGameSheet="";
            else if(!minimizedGameSheet.isBlank()&&(!sheetAvailable(minimizedGameSheet)||isGameSheet(client.gui.screen())))minimizedGameSheet="";
            boolean toggleRequested=screenToggleRequested;screenToggleRequested=false;
            while(TOGGLE_BOARD.consumeClick())toggleRequested=true;
            if(toggleRequested)toggleGameSheet(client);
            tickBingoFireworks(client);
            RhythmCelebration.tick(client);
            BendieFireworkLauncher.tick();
            TowerSurveyEditor.tick();
            PartyRideRecorder.tick();
            PartySmallWorld.tick();
            NetworkPlayerScanner.tick(client);
            PartyGamesAudio.tick();
            PartyCharactersTracker.tick(client);
            PartyServerLobby.tick(client);
            PartyExperienceRelay.tick(client);
            PartyGamesGameState.tick();
            PartyCheckersState.tick();
            PartyCheckersPopout.tick(client);
            QuickDuelState.tick();
            PartyBoardResults.tick(client);
            QuickDuelPopout.tick(client);
            MemoryBuilders.tick();
            BuildGuess.tick();
            BuildBattle.tick();
            PartyDrawingGames.tick();
            PartyNpat.tick();
            PartyHangman.tick();
            PartyGuessWho.tick();
            PartyHangmanDisplay.tick();
            PartyParade.tick();
            PartyNightShowSetup.tick();
            ShowSchedule.tick(client);
            PartyNightShow.tick();
            PartyRhythm.tick(client);
            PartyRhythmRide.tick(client);
            PartyToyMania.tick(client);
            PartyFloorLava.tick(client);
            PartyAlbum.tick(client);
            PartyMemoryFour.tick(client);
            PartyStageShow.tick();
            PartyFamilyCards.tick();
            PartyFamilyCardPopout.tick(client);
            SharedPartyGame.tick();
            PartyMinigameMapScreen.tickActiveVote();
            PartyProfiles.tick();
            PartyMinigameState.tick();
            WorldGameExclusivity.tick();closeConflictingWorldSheet(client);
            HungerMovementLock.tick(client);
            boolean meetingNow=PartyMinigameState.meetingActive()&&client.level!=null;
            boolean amongPresentation=PartyMinigameState.ejectionPresentation()||PartyMinigameState.amongEliminationPresentation()||PartyMinigameHud.amongResultActive();
            // An "empty" open Screen is still blurred by the game renderer. Play the
            // HUD animation on the actual world instead, with no voting/task UI behind it.
            if(amongPresentation&&(client.gui.screen() instanceof PartyMeetingScreen||client.gui.screen() instanceof PartyMinigameScreen||client.gui.screen() instanceof PartyTaskScreen))
                client.gui.setScreen(null);
            else if(meetingNow&&!amongPresentation&&!(client.gui.screen() instanceof PartyMeetingScreen)&&(!meetingWasOpen||!(client.gui.screen() instanceof ChatScreen))){
                minimizedGameSheet="";client.gui.setScreen(new PartyMeetingScreen());
            }
            else if(!meetingNow&&client.gui.screen() instanceof PartyMeetingScreen)client.gui.setScreen(null);
            meetingWasOpen=meetingNow;
            if(PartyGameLeave.anyGame())PartyMapEditor.finishEditingForGame();
            PartyMapEditor.tick();
            PartyBingoNpc.tick();
            PartyDisneySnowWoman.tick();
            PartyPlunderHud.tick();
            CosmeticProfile.tick();
            PartyRewardService.tick();
            PartyDeveloperRoles.tick();
            PartyCatalogueSync.tick();
            Runnable commandScreen=COMMAND_SCREEN.getAndSet(null);
            if(commandScreen!=null&&client.player!=null&&client.level!=null)commandScreen.run();
        });
    }
}
