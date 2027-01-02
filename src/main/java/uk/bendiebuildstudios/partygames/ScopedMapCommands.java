package uk.bendiebuildstudios.partygames;

import java.util.List;
import java.util.function.ToIntFunction;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.tree.ArgumentCommandNode;
import com.mojang.brigadier.tree.CommandNode;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;

/** Scoped shortcuts for the existing map editor and local named-bot registry; no new map storage. */
final class ScopedMapCommands {
    private ScopedMapCommands(){}
    private record Scope(String command,String mode,PartyMinigameState.Game game){}
    private static final List<Scope> SCOPES=List.of(
        new Scope("aumap","amongus",PartyMinigameState.Game.AMONG_US),
        new Scope("hnsmap","hidenseek",PartyMinigameState.Game.HIDE_AND_SEEK),
        new Scope("mmmap","murdermystery",PartyMinigameState.Game.MURDER_MYSTERY),
        new Scope("hpmap","hotpotato",PartyMinigameState.Game.HOT_POTATO));
    private static int say(FabricClientCommandSource s,String message,boolean ok){s.sendFeedback(Component.literal((ok?"§a":"§c")+message));return ok?1:0;}
    private static boolean idle(FabricClientCommandSource s){
        if(!PartyGameLeave.anyGame())return true;
        say(s,"Leave the current experience before editing a map.",false);return false;
    }
    private static boolean active(Scope scope,FabricClientCommandSource s){
        if(!idle(s))return false;
        if(!PartyMapEditor.activeMapName().isBlank()&&PartyMapEditor.activeGameModes().contains(scope.mode()))return true;
        say(s,"Select a "+scope.mode()+" map first with /"+scope.command()+" use <name> or create <name>.",false);return false;
    }
    private static boolean hasMap(Scope scope,String name,FabricClientCommandSource s){
        if(!idle(s))return false;
        if(PartyMapEditor.mapHasGameMode(name,scope.mode()))return true;
        say(s,"No saved "+scope.mode()+" map named "+name+". Use /"+scope.command()+" list.",false);return false;
    }
    private static boolean select(Scope scope,String name,FabricClientCommandSource s){
        if(!hasMap(scope,name,s))return false;
        if(PartyMapEditor.selectForMenu(name,scope.mode()))return true;
        say(s,"Could not load that map. Save your current edits and try again.",false);return false;
    }
    private static boolean named(Scope scope,String name,FabricClientCommandSource s){
        if(!hasMap(scope,name,s))return false;
        if(name.equalsIgnoreCase(PartyMapEditor.activeMapName())&&PartyMapEditor.activeGameModes().contains(scope.mode()))return true;
        return select(scope,name,s);
    }
    private static String arg(CommandContext<FabricClientCommandSource> c,String name){return StringArgumentType.getString(c,name);}
    private static LiteralArgumentBuilder<FabricClientCommandSource> guarded(Scope scope,String label,ToIntFunction<FabricClientCommandSource> action){
        return ClientCommands.literal(label).executes(c->active(scope,c.getSource())?action.applyAsInt(c.getSource()):0);
    }
    private static RequiredArgumentBuilder<FabricClientCommandSource,String> mapArg(Scope scope){
        return ClientCommands.argument("name",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(PartyMapEditor.savedMapNames(scope.mode()),b));
    }
    private static LiteralArgumentBuilder<FabricClientCommandSource> alias(String name,CommandNode<FabricClientCommandSource> original){
        var root=ClientCommands.literal(name).requires(original.getRequirement());
        if(original.getCommand()!=null)root.executes(original.getCommand());
        for(var child:original.getChildren())root.then(child);
        return root;
    }
    private static void botAliases(CommandNode<FabricClientCommandSource> target,CommandNode<FabricClientCommandSource> bots){
        if(target==null)return;
        target.addChild(alias("addbot",bots.getChild("invite")).build());
        target.addChild(alias("removebot",bots.getChild("remove")).build());
        target.addChild(alias("listbots",bots.getChild("list")).build());
        target.addChild(alias("bots",bots.getChild("list")).build());
    }
    private static RequiredArgumentBuilder<FabricClientCommandSource,String> botName(CommandNode<FabricClientCommandSource> botSpawn,Scope scope){
        // Reuse the registry autocomplete; placement registers and saves in one operation.
        var original=(ArgumentCommandNode<FabricClientCommandSource,?>)botSpawn.getChild("name");
        var result=ClientCommands.argument("name",StringArgumentType.word());
        if(original.getCustomSuggestions()!=null)result.suggests(original.getCustomSuggestions());
        return result.executes(c->active(scope,c.getSource())?PracticeBots.placeNamed(c.getSource(),arg(c,"name")):0);
    }
    private static int test(Scope scope,CommandContext<FabricClientCommandSource> c,String name){
        var s=c.getSource();
        if(name==null){
            if(!active(scope,s))return 0;
            name=PartyMapEditor.activeMapName();
        }
        if(!select(scope,name,s))return 0;
        if(scope.game()==PartyMinigameState.Game.HOT_POTATO)PartyMinigameState.startSoloHotPotatoMap(name);
        else PartyMinigameState.startSolo(scope.game());
        return PartyMinigameState.active()?1:0;
    }
    private static LiteralArgumentBuilder<FabricClientCommandSource> map(Scope scope,CommandNode<FabricClientCommandSource> bots){
        var root=ClientCommands.literal(scope.command()).executes(c->PartyMapEditor.guide(scope.mode(),c.getSource()));
        root.then(ClientCommands.literal("guide").executes(c->PartyMapEditor.guide(scope.mode(),c.getSource())));
        root.then(ClientCommands.literal("list").executes(c->say(c.getSource(),"Saved "+scope.mode()+" maps: "+String.join(", ",PartyMapEditor.savedMapNames(scope.mode())),true)));
        root.then(ClientCommands.literal("create").then(ClientCommands.argument("name",StringArgumentType.word())
            .executes(c->idle(c.getSource())&&PartyMapEditor.finishEditingForGame()?PartyMapEditor.create(arg(c,"name"),scope.mode(),c.getSource()):0)));
        for(String label:List.of("use","select","load"))root.then(ClientCommands.literal(label).then(mapArg(scope)
            .executes(c->select(scope,arg(c,"name"),c.getSource())?say(c.getSource(),"Selected "+scope.mode()+" map "+PartyMapEditor.activeMapName()+".",true):0)));
        root.then(ClientCommands.literal("edit").then(mapArg(scope).executes(c->{
            String name=arg(c,"name");
            if(!named(scope,name,c.getSource()))return 0;
            if(!PartyMapEditor.finishEditingForGame())return 0;
            return PartyMapEditor.edit(name,c.getSource());
        })));
        root.then(ClientCommands.literal("delete").then(mapArg(scope).executes(c->{
            String name=arg(c,"name");
            if(!hasMap(scope,name,c.getSource())||!PartyMapEditor.finishEditingForGame())return 0;
            return PartyMapEditor.deleteMode(name,scope.mode(),c.getSource());
        })));
        root.then(ClientCommands.literal("preview").executes(c->active(scope,c.getSource())&&PartyMapEditor.finishEditingForGame()?PartyMapEditor.preview("",c.getSource()):0)
            .then(mapArg(scope).executes(c->select(scope,arg(c,"name"),c.getSource())?PartyMapEditor.preview(arg(c,"name"),c.getSource()):0)));
        root.then(ClientCommands.literal("test").executes(c->test(scope,c,null)).then(mapArg(scope).executes(c->test(scope,c,arg(c,"name")))));
        root.then(guarded(scope,"pos1",PartyMapEditor::pos1));
        root.then(guarded(scope,"pos2",PartyMapEditor::pos2));
        root.then(guarded(scope,"fillinside",PartyMapEditor::fillInside));
        root.then(guarded(scope,"fill",PartyMapEditor::fillInside));
        root.then(guarded(scope,"outline",PartyMapEditor::outline));
        root.then(guarded(scope,"paint",s->PartyMapEditor.setMode(PartyMapEditor.Mode.PAINT,s)));
        root.then(guarded(scope,"erase",s->PartyMapEditor.setMode(PartyMapEditor.Mode.ERASE,s)));
        root.then(guarded(scope,"save",PartyMapEditor::save));
        root.then(guarded(scope,"done",PartyMapEditor::done));
        root.then(guarded(scope,"stop",PartyMapEditor::stop));
        root.then(guarded(scope,"waypoint",PartyMapEditor::setWaypoint));
        root.then(guarded(scope,"track",PartyMapEditor::toggleWaypoint));
        root.then(guarded(scope,"warpstatus",PartyMapEditor::warpStatus));root.then(guarded(scope,"testwarp",PartyMapEditor::testWarp));
        for(String label:List.of("warp","setwarp"))root.then(ClientCommands.literal(label).then(ClientCommands.argument("command",StringArgumentType.greedyString()).executes(c->active(scope,c.getSource())?PartyMapEditor.setWarp("",arg(c,"command"),c.getSource()):0)));
        root.then(ClientCommands.literal("setwarpmap").then(mapArg(scope).then(ClientCommands.argument("command",StringArgumentType.greedyString()).executes(c->named(scope,arg(c,"name"),c.getSource())?PartyMapEditor.setWarp(arg(c,"name"),arg(c,"command"),c.getSource()):0))));
        if(scope.game()!=PartyMinigameState.Game.HOT_POTATO){
            root.then(ClientCommands.literal("placebot").executes(c->active(scope,c.getSource())?PracticeBots.placeNamed(c.getSource(),null):0).then(botName(bots.getChild("spawn"),scope)));
            root.then(ClientCommands.literal("setbot").then(ClientCommands.argument("id",StringArgumentType.word()).executes(c->active(scope,c.getSource())?PartyMapEditor.setBotSpawn(arg(c,"id"),c.getSource()):0)));
            root.then(guarded(scope,"removebot",s->PartyMapEditor.removeBot(scope.mode(),s)));
        }
        if(scope.game()==PartyMinigameState.Game.AMONG_US){
            root.then(ClientCommands.literal("settask").executes(c->active(scope,c.getSource())?PartyMapEditor.setTask("","",c.getSource()):0).then(mapArg(scope)
                .executes(c->named(scope,arg(c,"name"),c.getSource())?PartyMapEditor.setTask(arg(c,"name"),"",c.getSource()):0)
                .then(ClientCommands.argument("room",StringArgumentType.word()).executes(c->named(scope,arg(c,"name"),c.getSource())?PartyMapEditor.setTask(arg(c,"name"),arg(c,"room"),c.getSource()):0))));
            root.then(ClientCommands.literal("setroom").then(mapArg(scope).executes(c->named(scope,arg(c,"name"),c.getSource())?PartyMapEditor.setRoom(arg(c,"name"),c.getSource()):0)
                .then(ClientCommands.argument("room",StringArgumentType.word()).executes(c->named(scope,arg(c,"name"),c.getSource())?PartyMapEditor.setRoom(arg(c,"name"),arg(c,"room"),c.getSource()):0))));
            root.then(ClientCommands.literal("setlights").executes(c->active(scope,c.getSource())?PartyMapEditor.setLights("",c.getSource()):0)
                .then(mapArg(scope).executes(c->named(scope,arg(c,"name"),c.getSource())?PartyMapEditor.setLights(arg(c,"name"),c.getSource()):0)));
            for(String label:List.of("button","meeting","setmeetingbutton"))root.then(ClientCommands.literal(label).executes(c->active(scope,c.getSource())?PartyMapEditor.setButton("",c.getSource()):0)
                .then(mapArg(scope).executes(c->named(scope,arg(c,"name"),c.getSource())?PartyMapEditor.setButton(arg(c,"name"),c.getSource()):0)));
            root.then(ClientCommands.literal("removetask").executes(c->active(scope,c.getSource())?PartyMapEditor.removeTask("",c.getSource()):0)
                .then(mapArg(scope).executes(c->named(scope,arg(c,"name"),c.getSource())?PartyMapEditor.removeTask(arg(c,"name"),c.getSource()):0)));
            root.then(ClientCommands.literal("cleartasks").executes(c->active(scope,c.getSource())?PartyMapEditor.clearTasks("",c.getSource()):0)
                .then(mapArg(scope).executes(c->named(scope,arg(c,"name"),c.getSource())?PartyMapEditor.clearTasks(arg(c,"name"),c.getSource()):0)));
            root.then(ClientCommands.literal("beacon").executes(c->active(scope,c.getSource())?PartyMapEditor.toggleBeacons("",c.getSource()):0)
                .then(mapArg(scope).executes(c->named(scope,arg(c,"name"),c.getSource())?PartyMapEditor.toggleBeacons(arg(c,"name"),c.getSource()):0)));
            root.then(guarded(scope,"testlights",PartyMapEditor::testLights));
        }
        return root;
    }
    static void register(CommandDispatcher<FabricClientCommandSource> dispatcher){
        var root=dispatcher.getRoot();var bots=PracticeBots.commands().build();
        for(var scope:SCOPES){dispatcher.register(map(scope,bots));if(scope.game()!=PartyMinigameState.Game.HOT_POTATO)botAliases(root.getChild(scope.mode()),bots);}
        // Independent setup managers already scope their own maps and permissions.
        var amap=root.getChild("amap");
        if(amap!=null)for(String mode:List.of("ride","toystory","lava","memoryfour","memorybuilders","buildguess","hangmandisplay")){
            var original=amap.getChild(mode);if(original!=null)dispatcher.register(alias(mode+"map",original));
        }
    }
}
