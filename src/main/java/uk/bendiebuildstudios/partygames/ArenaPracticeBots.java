package uk.bendiebuildstudios.partygames;

import java.util.*;
import java.nio.file.*;
import com.google.gson.*;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.client.Minecraft;

/** Per-game, per-arena local practice roster settings. Existing map files retain spawn positions. */
final class ArenaPracticeBots {
    private static final Path FILE=FabricLoader.getInstance().getConfigDir().resolve("party-arena-practice-bots.json");
    private static final Map<String,Settings> SETTINGS=new LinkedHashMap<>();
    // Shared names are registered once, while each arena keeps its own positions and switches.
    private static final Map<String,String> SHARED=new LinkedHashMap<>();
    private static final String SHARED_KEY="__sharedNames";
    private static PartyMinigameState.Game lastBotGame;
    private static boolean loaded,failed;
    private record Settings(boolean enabled,Map<Integer,String> names,Set<Integer> disabled){}
    private static final Settings DEFAULT=new Settings(true,Map.of(),Set.of());
    private ArenaPracticeBots(){}
    private static boolean hunger(PartyMinigameState.Game game){return game==PartyMinigameState.Game.HUNGER_GAMES;}
    private static boolean supported(PartyMinigameState.Game g){return g==PartyMinigameState.Game.HUNGER_GAMES||g==PartyMinigameState.Game.AMONG_US||g==PartyMinigameState.Game.MURDER_MYSTERY||g==PartyMinigameState.Game.HIDE_AND_SEEK;}
    static PartyMinigameState.Game selectedGame(){
        if(PartyMinigameState.active()&&supported(PartyMinigameState.game()))return PartyMinigameState.game();
        var selected=switch(PartyMapEditor.activeGameMode()){
        case "amongus"->PartyMinigameState.Game.AMONG_US;case "murdermystery"->PartyMinigameState.Game.MURDER_MYSTERY;case "hidenseek"->PartyMinigameState.Game.HIDE_AND_SEEK;case "hungergames","br"->PartyMinigameState.Game.HUNGER_GAMES;default->null;};
        return selected!=null?selected:lastBotGame;
    }
    static String gameCommand(PartyMinigameState.Game g){return switch(g){case HUNGER_GAMES->"hg";case AMONG_US->"amongus";case MURDER_MYSTERY->"murdermystery";case HIDE_AND_SEEK->"hidenseek";default->"partybots";};}
    private static String map(PartyMinigameState.Game game){return hunger(game)?HungerGamesMapManager.activeName():PartyMapEditor.activeMapName();}
    private static String key(PartyMinigameState.Game game){return game.name()+":"+map(game).toLowerCase(Locale.ROOT);}
    private static boolean valid(String name){return PracticeBotRoster.valid(name);}
    private static void remember(String name){PracticeBotRoster.remember(SHARED,name);}
    private static void load(){
        if(loaded)return;loaded=true;
        for(String name:PracticeBots.legacyChoices())remember(name);
        if(!Files.isRegularFile(FILE))return;
        try{
            var root=JsonParser.parseString(Files.readString(FILE)).getAsJsonObject();
            for(var entry:root.entrySet()){
                if(entry.getKey().equals(SHARED_KEY)){if(entry.getValue().isJsonArray())for(var name:entry.getValue().getAsJsonArray())remember(name.getAsString());continue;}
                var value=entry.getValue().getAsJsonObject();Map<Integer,String> names=new LinkedHashMap<>();Set<Integer> disabled=new LinkedHashSet<>();
                for(var name:value.getAsJsonObject("names").entrySet()){int slot=Integer.parseInt(name.getKey());String label=name.getValue().getAsString();if(slot>0&&valid(label)){names.put(slot,label);remember(label);}}
                for(var v:value.getAsJsonArray("disabled")){int slot=v.getAsInt();if(slot>0)disabled.add(slot);}
                SETTINGS.put(entry.getKey(),new Settings(value.get("enabled").getAsBoolean(),Map.copyOf(names),Set.copyOf(disabled)));
            }
        }catch(Exception e){SETTINGS.clear();failed=true;}
    }
    private static boolean save(){
        Path temp=null;try{
            JsonObject root=new JsonObject();JsonArray shared=new JsonArray();SHARED.values().forEach(shared::add);root.add(SHARED_KEY,shared);for(var entry:SETTINGS.entrySet()){
                var s=entry.getValue();JsonObject value=new JsonObject(),names=new JsonObject();JsonArray disabled=new JsonArray();
                value.addProperty("enabled",s.enabled());s.names().forEach((slot,name)->names.addProperty(Integer.toString(slot),name));s.disabled().forEach(disabled::add);value.add("names",names);value.add("disabled",disabled);root.add(entry.getKey(),value);
            }
            Files.createDirectories(FILE.getParent());temp=Files.createTempFile(FILE.getParent(),"party-arena-practice-bots-",".tmp");Files.writeString(temp,root.toString());
            try{Files.move(temp,FILE,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}catch(AtomicMoveNotSupportedException ex){Files.move(temp,FILE,StandardCopyOption.REPLACE_EXISTING);}return true;
        }catch(Exception e){return false;}finally{if(temp!=null)try{Files.deleteIfExists(temp);}catch(Exception ignored){}}
    }
    private static Settings settings(PartyMinigameState.Game game){load();return SETTINGS.getOrDefault(key(game),DEFAULT);}
    private static boolean commit(PartyMinigameState.Game game,Settings value){String k=key(game);Settings old=SETTINGS.put(k,value);var before=new LinkedHashMap<>(SHARED);value.names().values().forEach(ArenaPracticeBots::remember);if(save())return true;if(old==null)SETTINGS.remove(k);else SETTINGS.put(k,old);SHARED.clear();SHARED.putAll(before);return false;}
    private static List<Integer> slots(PartyMinigameState.Game game){if(hunger(game)){List<Integer> out=new ArrayList<>();for(int i=1;i<=16;i++)if(HungerGamesMapManager.botSpawn(i)!=null)out.add(i);return out;}return PartyMapEditor.botIds();}
    static synchronized boolean enabled(PartyMinigameState.Game game){return settings(game).enabled();}
    private static String label(PartyMinigameState.Game game,int slot){
        String name=settings(game).names().get(slot);if(name!=null)return name;
        // Converted shared maps can retain the same named spawn even when played in a new mode.
        if(!hunger(game))for(var other:List.of(PartyMinigameState.Game.AMONG_US,PartyMinigameState.Game.MURDER_MYSTERY,PartyMinigameState.Game.HIDE_AND_SEEK)){
            var cfg=SETTINGS.get(key(other));if(cfg!=null&&(name=cfg.names().get(slot))!=null)return name;
        }
        name=PracticeBots.legacyName(slot);return name==null?"Bot "+slot:name;
    }
    private static List<PracticeBots.Bot> saved(PartyMinigameState.Game game){return slots(game).stream().map(slot->new PracticeBots.Bot(slot,label(game,slot))).toList();}
    static synchronized List<PracticeBots.Bot> roster(PartyMinigameState.Game game){Settings s=settings(game);return !s.enabled()?List.of():saved(game).stream().filter(b->!s.disabled().contains(b.slot())).toList();}
    static synchronized List<String> choices(PartyMinigameState.Game game){return saved(game).stream().map(PracticeBots.Bot::name).toList();}
    static synchronized List<String> sharedChoices(){load();return List.copyOf(SHARED.values());}
    static synchronized List<String> placeChoices(PartyMinigameState.Game game){return PracticeBotRoster.names(choices(game),sharedChoices());}
    private static int reply(FabricClientCommandSource s,String text,boolean ok){s.sendFeedback(Component.literal((ok?"§a":"§c")+text));return ok?1:0;}
    private static boolean editable(PartyMinigameState.Game game,FabricClientCommandSource s){
        load();if(failed){reply(s,"Arena bot settings could not be loaded; no changes made.",false);return false;}
        if(map(game).isBlank()){reply(s,"Choose a map for /"+gameCommand(game)+" first.",false);return false;}
        if(!hunger(game)&&!PartyMapEditor.activeGameModes().contains(PartyMinigameMapScreen.mode(game))){reply(s,"Choose a map for /"+gameCommand(game)+" first.",false);return false;}
        if((hunger(game)&&HungerRelay.connected())||(PartyGameLeave.anyGame()&&!(hunger(game)&&PartyMinigameState.soloTest()&&PartyMinigameState.waitingForHungerPlayers()))){reply(s,"Leave the current game before editing bots.",false);return false;}
        return true;
    }
    private static void refresh(PartyMinigameState.Game game){if(hunger(game))PartyMinigameState.refreshHungerPracticeBots();}
    static synchronized int place(PartyMinigameState.Game game,FabricClientCommandSource s,String requested){return placeAt(game,s,requested,0);}
    private static int placeAt(PartyMinigameState.Game game,FabricClientCommandSource s,String requested,int forcedSlot){
        if(!editable(game,s))return 0;lastBotGame=game;
        var c=Minecraft.getInstance();if(!(c.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit)||hit.getType()!=net.minecraft.world.phys.HitResult.Type.BLOCK||hit.getDirection()!=net.minecraft.core.Direction.UP)return reply(s,"Aim at the top of the floor block where the bot should stand.",false);
        var bots=saved(game);String name=requested==null?"":requested.trim();
        var existing=bots.stream().filter(b->b.name().equalsIgnoreCase(name)).findFirst().orElse(null);
        List<Integer> used=slots(game);int limit=hunger(game)?16:1024;
        int slot=forcedSlot>0?forcedSlot:existing!=null?existing.slot():PracticeBotRoster.firstFree(used,limit);
        if(slot<=0||slot>limit&&!used.contains(slot))return reply(s,"All practice bot slots are used in this arena.",false);
        String title=forcedSlot>0?label(game,slot):name.isBlank()?PracticeBotRoster.autoName(slot,choices(game)):SHARED.getOrDefault(name.toLowerCase(Locale.ROOT),name);
        final String candidate=title;if(forcedSlot>0&&bots.stream().anyMatch(b->b.slot()!=slot&&b.name().equalsIgnoreCase(candidate)))title=PracticeBotRoster.autoName(slot,choices(game));
        if(!valid(title))return reply(s,"Use 1–24 letters, digits, spaces, hyphens or underscores for a nickname.",false);
        Settings previous=settings(game),rawPrevious=SETTINGS.get(key(game));var previousShared=new LinkedHashMap<>(SHARED);var names=new LinkedHashMap<>(previous.names());var disabled=new LinkedHashSet<>(previous.disabled());names.put(slot,title);disabled.remove(slot);
        if(!commit(game,new Settings(previous.enabled(),Map.copyOf(names),Set.copyOf(disabled))))return reply(s,"Could not save the arena bot settings.",false);
        int placed=hunger(game)?HungerGamesMapManager.placeBot(slot,s):PartyMapEditor.setBotSpawn(Integer.toString(slot),s);
        if(placed==0){if(rawPrevious==null)SETTINGS.remove(key(game));else SETTINGS.put(key(game),rawPrevious);SHARED.clear();SHARED.putAll(previousShared);if(!save())reply(s,"Could not restore the bot settings; its position was not placed.",false);return 0;}
        refresh(game);return reply(s,"Saved "+title+" to "+map(game)+(previous.enabled()?".":" (bots off; use /"+gameCommand(game)+" bots on)."),true);
    }
    static synchronized int mode(PartyMinigameState.Game game,FabricClientCommandSource s,boolean on,String name){
        if(!editable(game,s))return 0;lastBotGame=game;Settings old=settings(game);var disabled=new LinkedHashSet<>(old.disabled());
        if(name!=null){var bot=saved(game).stream().filter(b->b.name().equalsIgnoreCase(name)).findFirst().orElse(null);if(bot==null)return reply(s,"No saved bot by that name in this arena.",false);if(on)disabled.remove(bot.slot());else disabled.add(bot.slot());}
        if(!commit(game,new Settings(name==null?on:old.enabled(),old.names(),Set.copyOf(disabled))))return reply(s,"Could not save the arena bot settings.",false);
        refresh(game);return reply(s,(name==null?"Practice bots":name)+(on?" enabled":" disabled")+" for "+map(game)+". Saved positions retained.",true);
    }
    static synchronized int defaults(PartyMinigameState.Game game,FabricClientCommandSource s){
        if(!editable(game,s))return 0;lastBotGame=game;Settings old=settings(game);
        if(!commit(game,new Settings(true,old.names(),Set.of())))return reply(s,"Could not save the arena bot settings.",false);
        refresh(game);return reply(s,"All saved practice bots enabled for "+map(game)+".",true);
    }
    static synchronized int list(PartyMinigameState.Game game,FabricClientCommandSource s){
        lastBotGame=game;Settings config=settings(game);var here=saved(game);String cmd="/"+gameCommand(game);
        if(!hunger(game)&&!PartyMapEditor.activeGameModes().contains(PartyMinigameMapScreen.mode(game)))return reply(s,"Choose a map for "+cmd+" first.",false);
        s.sendFeedback(Component.literal("§b"+map(game)+" • practice bots "+(config.enabled()?"ON":"OFF")+" • "+roster(game).size()+"/"+here.size()+" enabled"));
        for(var bot:here)s.sendFeedback(Component.literal("§7"+bot.name()+" • "+(!config.enabled()||config.disabled().contains(bot.slot())?"off":"on")));
        var other=sharedChoices().stream().filter(name->here.stream().noneMatch(bot->bot.name().equalsIgnoreCase(name))).toList();
        if(!other.isEmpty())s.sendFeedback(Component.literal("§7Available from other maps: "+String.join(", ",other.stream().limit(8).toList())+(other.size()>8?" …":"")));
        s.sendFeedback(Component.literal("§7Aim at the floor: "+cmd+" addbot [name]. "+cmd+" bots on/off [name]."));
        return 1;
    }
    static int disable(PartyMinigameState.Game game,FabricClientCommandSource s,String name){return mode(game,s,false,name);}
    static LiteralArgumentBuilder<FabricClientCommandSource> commands(PartyMinigameState.Game game){
        var root=ClientCommands.literal("bots").executes(c->list(game,c.getSource())).then(ClientCommands.literal("list").executes(c->list(game,c.getSource())));
        for(boolean on:List.of(true,false))root.then(ClientCommands.literal(on?"on":"off").executes(c->mode(game,c.getSource(),on,null)).then(ClientCommands.argument("name",StringArgumentType.greedyString()).suggests((c,b)->SharedSuggestionProvider.suggest(choices(game),b)).executes(c->mode(game,c.getSource(),on,StringArgumentType.getString(c,"name")))));
        return root;
    }
    static LiteralArgumentBuilder<FabricClientCommandSource> placeCommand(String command,PartyMinigameState.Game game){return ClientCommands.literal(command).executes(c->place(game,c.getSource(),null)).then(ClientCommands.argument("name",StringArgumentType.greedyString()).suggests((c,b)->SharedSuggestionProvider.suggest(placeChoices(game),b)).executes(c->place(game,c.getSource(),StringArgumentType.getString(c,"name"))));}
    static LiteralArgumentBuilder<FabricClientCommandSource> disableCommand(PartyMinigameState.Game game){return ClientCommands.literal("removebot").then(ClientCommands.argument("name",StringArgumentType.greedyString()).suggests((c,b)->SharedSuggestionProvider.suggest(choices(game),b)).executes(c->disable(game,c.getSource(),StringArgumentType.getString(c,"name"))));}
    static LiteralArgumentBuilder<FabricClientCommandSource> listCommand(PartyMinigameState.Game game){return ClientCommands.literal("listbots").executes(c->list(game,c.getSource()));}
    // Old numeric map setup stays usable without creating a second roster.
    static synchronized int legacyPlace(PartyMinigameState.Game requested,FabricClientCommandSource s,String name,boolean moveInTest){
        var game=requested!=null?requested:selectedGame();if(game==null)return reply(s,"Choose a game map first, then aim at the floor and use addbot.",false);
        if(name!=null&&name.matches("[0-9]+")){
            int slot;try{slot=Integer.parseInt(name);}catch(NumberFormatException e){slot=0;}if(slot<=0)return reply(s,"Choose a positive bot number.",false);
            if(moveInTest&&PartyMinigameState.active()&&!hunger(game)&&PartyMinigameState.game()==game)return PartyMinigameState.beginBotPlacement(name,s);
            return placeAt(game,s,null,slot);
        }
        return place(game,s,name);
    }
    static LiteralArgumentBuilder<FabricClientCommandSource> legacyPlaceCommand(String command,PartyMinigameState.Game game,boolean moveInTest){return ClientCommands.literal(command).executes(c->legacyPlace(game,c.getSource(),null,moveInTest)).then(ClientCommands.argument("name",StringArgumentType.greedyString()).suggests((c,b)->{var selected=game==null?selectedGame():game;return SharedSuggestionProvider.suggest(selected==null?sharedChoices():placeChoices(selected),b);}).executes(c->legacyPlace(game,c.getSource(),StringArgumentType.getString(c,"name"),moveInTest)));}
}
