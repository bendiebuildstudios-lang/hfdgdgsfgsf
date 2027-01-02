package uk.bendiebuildstudios.partygames;

import java.util.*;
import java.util.function.*;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.context.CommandContext;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import uk.bendiebuildstudios.partygames.ShowCommandRouting.Type;
import uk.bendiebuildstudios.partygames.ShowCommandRouting.Ref;

/** One local command entry point for saved Tower, Parade and Villains shows.
 * Legacy command handlers remain authoritative for permissions, configuration and playback. */
final class ShowCommands {
    private static final Set<Type> ALL=EnumSet.allOf(Type.class),TOWER=EnumSet.of(Type.TOWER),PARADE=EnumSet.of(Type.PARADE),THEATRE=EnumSet.of(Type.THEATRE);
    private ShowCommands(){}
    private static int say(FabricClientCommandSource s,String line,boolean ok){s.sendFeedback(Component.literal((ok?"§a":"§c")+line));return ok?1:0;}
    private static String display(Type type){return switch(type){case TOWER->"Tower";case PARADE->"Parade";case THEATRE->"Villains theatre";};}
    private static void add(List<Ref> out,Type type,String name){if(ShowCommandRouting.valid(name)){var ref=new Ref(type,name);if(!out.contains(ref))out.add(ref);}}
    private static List<Ref> saved(){
        var out=new ArrayList<Ref>();
        PartyNightShowSetup.ashowNames().forEach(n->add(out,Type.TOWER,n));
        PartyParade.ashowNames().forEach(n->add(out,Type.PARADE,n));
        PartyStageShow.ashowNames().forEach(n->add(out,Type.THEATRE,n));
        return List.copyOf(out);
    }
    private static List<Ref> playing(){
        var out=new ArrayList<Ref>();add(out,Type.TOWER,PartyNightShow.ashowRunningName());add(out,Type.PARADE,PartyParade.ashowRunningName());add(out,Type.PARADE,PartyParadeBoundary.ashowRecordingName());add(out,Type.THEATRE,PartyStageShow.ashowRunningName());return out;
    }
    private static List<Ref> previews(){
        var out=new ArrayList<Ref>();
        PartyNightShow.ashowPreviewNames().forEach(n->add(out,Type.TOWER,n));
        PartyNightShowSetup.ashowPreviewNames().forEach(n->add(out,Type.TOWER,n));
        add(out,Type.TOWER,PartyNightShowHideArea.ashowPreviewName());
        add(out,Type.PARADE,PartyParade.ashowPreviewName());
        add(out,Type.PARADE,PartyParadeBoundary.ashowPreviewName());
        PartyStageShow.ashowPreviewNames().forEach(n->add(out,Type.THEATRE,n));return out;
    }
    private static List<Ref> scheduled(){var out=new ArrayList<Ref>();for(Type t:Type.values())add(out,t,ShowSchedule.scheduledName(t.id));return out;}
    @SafeVarargs private static List<Ref> combine(List<Ref>... lists){var out=new LinkedHashSet<Ref>();for(List<Ref> list:lists)out.addAll(list);return List.copyOf(out);}
    private static List<Ref> current(){return combine(playing(),previews());}
    private static List<Ref> visibleNames(){return combine(saved(),playing(),previews(),scheduled());}
    private static boolean same(Ref a,Ref b){return a.type()==b.type()&&a.name().equals(b.name());}
    private static boolean contains(List<Ref> list,Ref ref){return list.stream().anyMatch(other->same(other,ref));}
    private static RequiredArgumentBuilder<FabricClientCommandSource,String> nameArg(Supplier<List<Ref>> source,Set<Type> types){
        return ClientCommands.argument("showname",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(ShowCommandRouting.suggestions(source.get(),types),b));
    }
    private static Ref resolve(FabricClientCommandSource s,List<Ref> refs,Set<Type> types,String name){
        var choices=ShowCommandRouting.matches(refs,name,types);
        if(choices.size()==1)return choices.getFirst();
        if(choices.isEmpty())say(s,"No matching saved or active show '"+name+"'. Use /ashow list.",false);
        else say(s,"That name is ambiguous: "+String.join(", ",choices.stream().map(Ref::qualified).toList())+". Enter one of those names.",false);
        return null;
    }
    private static String name(CommandContext<FabricClientCommandSource> c){return StringArgumentType.getString(c,"showname");}
    // No raw user text is ever dispatched as a command. Prefixes are fixed here, numeric values
    // are parsed by Brigadier, and actual saved names are validated by ShowCommandRouting.Ref.
    private static int local(CommandDispatcher<FabricClientCommandSource> dispatcher,FabricClientCommandSource source,String command){
        try{return dispatcher.execute(command,source);}
        catch(CommandSyntaxException ex){return say(source,"Could not run show action: "+ex.getRawMessage().getString(),false);}
        catch(RuntimeException ex){return say(source,"Could not run show action. Check the saved show setup.",false);}
    }
    private static LiteralArgumentBuilder<FabricClientCommandSource> named(CommandDispatcher<FabricClientCommandSource> dispatcher,String label,String operation,Set<Type> types){
        return ClientCommands.literal(label).then(nameArg(ShowCommands::saved,types).executes(c->{Ref ref=resolve(c.getSource(),saved(),types,name(c));return ref==null?0:local(dispatcher,c.getSource(),ShowCommandRouting.namedPath(ref,operation));}));
    }
    private static String state(Ref ref){
        if(contains(playing(),ref))return "running or preparing";
        if(contains(scheduled(),ref))return "scheduled";
        if(contains(previews(),ref))return "previewing";
        return "saved";
    }
    private static int list(FabricClientCommandSource s){
        var all=visibleNames();if(all.isEmpty())return say(s,"No shows saved in this world. Create with /ashow create tower|parade|theatre <name>.",true);
        s.sendFeedback(Component.literal("§bSaved shows • name goes last in common commands"));
        var suggestions=ShowCommandRouting.suggestions(all,ALL);for(Ref ref:all){String id=suggestions.contains(ref.name())?ref.name():ref.qualified();s.sendFeedback(Component.literal("§e"+id+" §7• "+display(ref.type())+" • "+state(ref)));}
        return 1;
    }
    private static int status(FabricClientCommandSource s,String input){
        if(input!=null){Ref ref=resolve(s,visibleNames(),ALL,input);return ref==null?0:say(s,display(ref.type())+" "+ref.name()+" • "+state(ref),true);}
        var active=combine(playing(),previews(),scheduled());if(active.isEmpty())return say(s,"All shows idle.",true);
        for(Ref ref:active)s.sendFeedback(Component.literal("§e"+ref.qualified()+" §7• "+state(ref)));return 1;
    }
    private static Ref chooseCurrent(FabricClientCommandSource s,List<Ref> candidates,String input){
        if(input!=null)return resolve(s,candidates,ALL,input);
        if(candidates.size()==1)return candidates.getFirst();
        if(candidates.isEmpty())say(s,"No matching active show or preview.",false);
        else say(s,"Choose a show name: "+String.join(", ",candidates.stream().map(Ref::qualified).toList()),false);
        return null;
    }
    private static int stop(CommandDispatcher<FabricClientCommandSource> dispatcher,FabricClientCommandSource s,String input){
        var running=playing();Ref ref=chooseCurrent(s,input==null&&!running.isEmpty()?running:current(),input);if(ref==null)return 0;
        if(contains(running,ref)){
            if(ref.type()==Type.PARADE&&PartyParadeBoundary.ashowRecordingName().equals(ref.name()))return local(dispatcher,s,"amap parade boundary stop");
            return local(dispatcher,s,ref.type().path+" stop");
        }
        boolean stopped=switch(ref.type()){
            case TOWER->PartyNightShow.ashowHidePreview(ref.name())|PartyNightShowSetup.ashowHidePreview(ref.name())|PartyNightShowHideArea.ashowHidePreview(ref.name());
            case PARADE->PartyParade.ashowHidePreview(ref.name())|PartyParadeBoundary.ashowHidePreview(ref.name());
            case THEATRE->PartyStageShow.ashowHidePreview(ref.name());
        };
        return say(s,stopped?"Preview stopped: "+ref.name():"No active preview by that name.",stopped);
    }
    private static int timer(CommandDispatcher<FabricClientCommandSource> dispatcher,FabricClientCommandSource s,String name,String operation){
        var candidates=scheduled();Ref ref=chooseCurrent(s,candidates,name);if(ref==null)return 0;
        if(ref.type()==Type.TOWER){if(!PartyGamesClient.authorizedDeveloper())return say(s,"Developer access is restricted.",false);return operation.equals("skiptimer")?ShowSchedule.skip("tower",s):ShowSchedule.cancel("tower",s);}
        return local(dispatcher,s,ref.type().path+" "+operation);
    }
    private static LiteralArgumentBuilder<FabricClientCommandSource> alias(String name,CommandNode<FabricClientCommandSource> node,boolean dev){
        var builder=ClientCommands.literal(name).requires(source->node.getRequirement().test(source)&&(!dev||PartyGamesClient.authorizedDeveloper()));
        if(node.getCommand()!=null)builder.executes(node.getCommand());
        for(var child:node.getChildren())builder.then(child);
        return builder;
    }
    private static void addAliases(LiteralArgumentBuilder<FabricClientCommandSource> root,CommandNode<FabricClientCommandSource> from,boolean dev,String... names){
        if(from==null)return;for(String name:names){var node=from.getChild(name);if(node!=null)root.then(alias(name,node,dev));}
    }
    static void register(CommandDispatcher<FabricClientCommandSource> dispatcher){
        var amap=dispatcher.getRoot().getChild("amap");if(amap==null)return;
        var tower=amap.getChild("show");var parade=amap.getChild("parade");var theatre=amap.getChild("stageshow");
        if(tower==null||parade==null||theatre==null)return;
        var root=ClientCommands.literal("ashow").executes(c->list(c.getSource()));
        root.then(ClientCommands.literal("list").executes(c->list(c.getSource())));
        root.then(ClientCommands.literal("status").executes(c->status(c.getSource(),null)).then(nameArg(ShowCommands::visibleNames,ALL).executes(c->status(c.getSource(),name(c)))));
        root.then(ClientCommands.literal("stop").executes(c->stop(dispatcher,c.getSource(),null)).then(nameArg(ShowCommands::current,ALL).executes(c->stop(dispatcher,c.getSource(),name(c)))));
        for(String operation:List.of("use","preview","test","start"))root.then(named(dispatcher,operation,operation,ALL));
        for(String operation:List.of("schedule","announce")){
            var schedule=ClientCommands.literal(operation).then(nameArg(ShowCommands::saved,ALL).executes(c->{
                Ref ref=resolve(c.getSource(),saved(),ALL,name(c));if(ref==null)return 0;
                return ref.type()==Type.TOWER?PartyNightShow.scheduleFromShortcut(c.getSource(),ref.name(),ShowSchedule.DEFAULT_MINUTES):local(dispatcher,c.getSource(),ShowCommandRouting.namedPath(ref,operation));
            }));
            for(boolean explicit:new boolean[]{false,true}){
                var duration=ClientCommands.argument("minutes",IntegerArgumentType.integer(1,ShowSchedule.MAX_MINUTES))
                    .executes(c->PartyNightShow.scheduleFromShortcut(c.getSource(),null,IntegerArgumentType.getInteger(c,"minutes")))
                    .then(nameArg(ShowCommands::saved,TOWER).executes(c->{Ref ref=resolve(c.getSource(),saved(),TOWER,name(c));return ref==null?0:PartyNightShow.scheduleFromShortcut(c.getSource(),ref.name(),IntegerArgumentType.getInteger(c,"minutes"));}));
                if(explicit)schedule.then(ClientCommands.literal("minutes").then(duration));else schedule.then(duration);
            }
            root.then(schedule);
        }
        for(String operation:List.of("cancelschedule","skiptimer"))root.then(ClientCommands.literal(operation).executes(c->timer(dispatcher,c.getSource(),null,operation)).then(nameArg(ShowCommands::scheduled,ALL).executes(c->timer(dispatcher,c.getSource(),name(c),operation))));
        var create=ClientCommands.literal("create").requires(s->PartyGamesClient.authorizedDeveloper());
        for(Type type:Type.values())create.then(ClientCommands.literal(type.id).then(ClientCommands.argument("showname",StringArgumentType.word()).executes(c->{String name=name(c);return ShowCommandRouting.valid(name)?local(dispatcher,c.getSource(),type.path+" create "+name):say(c.getSource(),"Use a valid show name.",false);})));
        create.then(ClientCommands.literal("villains").then(ClientCommands.argument("showname",StringArgumentType.word()).executes(c->{String name=name(c);return ShowCommandRouting.valid(name)?local(dispatcher,c.getSource(),Type.THEATRE.path+" create "+name):say(c.getSource(),"Use a valid show name.",false);})));
        root.then(create);
        root.then(PartyNightShow.fireworksCommand());
        root.then(ClientCommands.literal("frame").requires(s->PartyGamesClient.authorizedDeveloper()).then(ClientCommands.argument("seconds",IntegerArgumentType.integer(0,582)).then(nameArg(ShowCommands::saved,TOWER).executes(c->{Ref ref=resolve(c.getSource(),saved(),TOWER,name(c));return ref==null?0:local(dispatcher,c.getSource(),ref.type().path+" projection frame "+IntegerArgumentType.getInteger(c,"seconds")+" "+ref.name());}))));
        for(String corner:List.of("pos1","pos2"))root.then(named(dispatcher,corner,corner,EnumSet.of(Type.TOWER,Type.PARADE)));
        root.then(named(dispatcher,"viewer","viewer",EnumSet.of(Type.TOWER,Type.THEATRE)));
        var facing=ClientCommands.literal("facing").requires(s->PartyGamesClient.authorizedDeveloper());
        for(String direction:List.of("north","south","east","west"))facing.then(ClientCommands.literal(direction).then(nameArg(ShowCommands::saved,EnumSet.of(Type.TOWER,Type.THEATRE)).executes(c->{Ref ref=resolve(c.getSource(),saved(),EnumSet.of(Type.TOWER,Type.THEATRE),name(c));return ref==null?0:local(dispatcher,c.getSource(),ShowCommandRouting.namedPath(ref,"facing "+direction));})));root.then(facing);
        root.then(ClientCommands.literal("warp").requires(s->PartyGamesClient.authorizedDeveloper()).then(ClientCommands.argument("warp",StringArgumentType.word()).then(nameArg(ShowCommands::saved,ALL).executes(c->{Ref ref=resolve(c.getSource(),saved(),ALL,name(c));if(ref==null)return 0;String warp=StringArgumentType.getString(c,"warp");if(!warp.matches("[A-Za-z0-9_-]{1,48}"))return say(c.getSource(),"Invalid warp name.",false);if(ref.type()==Type.PARADE&&warp.equalsIgnoreCase("none"))return PartyParade.ashowClearWarp(ref.name(),c.getSource());return local(dispatcher,c.getSource(),ShowCommandRouting.warpPath(ref,warp));}))));
        root.then(ClientCommands.literal("goto").then(nameArg(ShowCommands::saved,EnumSet.of(Type.TOWER,Type.PARADE)).executes(c->{Ref ref=resolve(c.getSource(),saved(),EnumSet.of(Type.TOWER,Type.PARADE),name(c));return ref==null?0:local(dispatcher,c.getSource(),ShowCommandRouting.namedPath(ref,ref.type()==Type.TOWER?"goto":"warp"));})));
        for(String option:List.of("audio","loop")){
            var branch=ClientCommands.literal(option).requires(s->PartyGamesClient.authorizedDeveloper());
            for(String value:List.of("on","off"))branch.then(ClientCommands.literal(value).then(nameArg(ShowCommands::saved,PARADE).executes(c->{Ref ref=resolve(c.getSource(),saved(),PARADE,name(c));return ref==null?0:local(dispatcher,c.getSource(),ShowCommandRouting.namedPath(ref,option)+" "+value);})));root.then(branch);
        }
        root.then(ClientCommands.literal("duration").requires(s->PartyGamesClient.authorizedDeveloper()).then(ClientCommands.argument("minutes",IntegerArgumentType.integer(3,20)).then(nameArg(ShowCommands::saved,PARADE).executes(c->{Ref ref=resolve(c.getSource(),saved(),PARADE,name(c));return ref==null?0:local(dispatcher,c.getSource(),ShowCommandRouting.namedPath(ref,"duration")+" "+IntegerArgumentType.getInteger(c,"minutes"));}))));
        // Full typed editors preserve the original handlers and their native Tab completion.
        root.then(alias("tower",tower,false));root.then(alias("parade",parade,false));root.then(alias("theatre",theatre,false));root.then(alias("villains",theatre,false));
        addAliases(root,tower,false,"projection","drones","preshow","survey","surveyoverlay","prepareoverlay","hidearea","scan","scanvolume","scanarea","scancancel","surveyattach","surveybounds","resize","move","expand","center","watchradius","importstage","copyfrom","transferready","recover","export","listall");
        root.then(ClientCommands.literal("surveybounds").requires(source->PartyGamesClient.authorizedDeveloper())
            .then(ClientCommands.literal("crop").then(ClientCommands.argument("width",IntegerArgumentType.integer(1,256)).then(ClientCommands.argument("height",IntegerArgumentType.integer(1,256)).then(ClientCommands.argument("depth",IntegerArgumentType.integer(1,256)).then(nameArg(ShowCommands::saved,TOWER).executes(c->{Ref ref=resolve(c.getSource(),saved(),TOWER,name(c));return ref==null?0:local(dispatcher,c.getSource(),ShowCommandRouting.namedPath(ref,"surveybounds")+" crop "+IntegerArgumentType.getInteger(c,"width")+" "+IntegerArgumentType.getInteger(c,"height")+" "+IntegerArgumentType.getInteger(c,"depth"));})))))));
        addAliases(root,tower.getChild("projection"),true,"markers","detail","budget","paint","probe","faceenhance");
        addAliases(root,theatre,false,"stage","backdrop","upper","mirror","decor","reference");
        addAliases(root,parade,false,"record","exitrecord","exitadd","exitclear","boundary","clubhouse","skin","warppoint","add","join","leave");
        var editor=dispatcher.getRoot().getChild("toweredit");if(editor!=null)root.then(alias("toweredit",editor,false));
        root.then(ClientCommands.literal("help").executes(c->{c.getSource().sendFeedback(Component.literal("§b/ashow list • preview/test/start/stop/status <showname> • schedule/announce [minutes] <towername> • frame <seconds> <towername> • create <type> <name>. For editing: /ashow tower, /ashow parade, /ashow theatre then Tab. Name last in common commands."));return 1;}));
        dispatcher.register(root);
    }
}
