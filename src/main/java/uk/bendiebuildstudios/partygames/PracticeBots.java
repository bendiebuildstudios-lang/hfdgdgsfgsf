package uk.bendiebuildstudios.partygames;

import java.util.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.google.gson.*;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.Component;
import net.minecraft.commands.SharedSuggestionProvider;

/** Legacy duel invitations and compatibility aliases. Arena bot creation uses ArenaPracticeBots only. */
final class PracticeBots {
    record Bot(int slot,String name){}
    private static final int MAX=16;
    private static final Path FILE=FabricLoader.getInstance().getConfigDir().resolve("party-practice-bots.json");
    private static final LinkedHashMap<Integer,Bot> known=new LinkedHashMap<>();
    private static final LinkedHashSet<Integer> invited=new LinkedHashSet<>();
    private static boolean loaded,failed,custom;
    private static void load(){
        if(loaded)return;loaded=true;
        if(!Files.exists(FILE))return;
        try{
            JsonObject data=JsonParser.parseString(Files.readString(FILE)).getAsJsonObject();
            custom=data.has("custom")&&data.get("custom").getAsBoolean();
            for(JsonElement item:data.getAsJsonArray("bots")){
                JsonObject b=item.getAsJsonObject();int slot=b.get("slot").getAsInt();String name=b.get("name").getAsString();
                if(slot<1||slot>MAX||!valid(name)||known.containsKey(slot)||find(name)!=null)throw new IllegalArgumentException("Invalid practice bot registry");
                known.put(slot,new Bot(slot,name));if(b.get("invited").getAsBoolean())invited.add(slot);
            }
        }catch(Exception e){known.clear();invited.clear();custom=false;failed=true;}
    }
    private static boolean valid(String name){return name!=null&&name.matches("[A-Za-z0-9_-]{1,24}");}
    private static Bot find(String name){return known.values().stream().filter(b->b.name().equalsIgnoreCase(name)).findFirst().orElse(null);}
    static synchronized String legacyName(int slot){load();Bot bot=known.get(slot);return bot==null?null:bot.name();}
    static synchronized boolean custom(){load();return custom;}
    static synchronized List<Bot> roster(){load();return invited.stream().map(known::get).filter(Objects::nonNull).toList();}
    static synchronized List<String> legacyChoices(){load();return known.values().stream().map(Bot::name).toList();}
    static synchronized List<String> choices(){return legacyChoices();}
    private static boolean save(){
        Path temp=null;
        try{
            JsonObject data=new JsonObject();data.addProperty("custom",custom);JsonArray bots=new JsonArray();
            for(Bot b:known.values()){JsonObject o=new JsonObject();o.addProperty("slot",b.slot());o.addProperty("name",b.name());o.addProperty("invited",invited.contains(b.slot()));bots.add(o);}
            data.add("bots",bots);Files.createDirectories(FILE.getParent());temp=Files.createTempFile(FILE.getParent(),"party-practice-bots-",".tmp");
            Files.writeString(temp,data.toString(),StandardCharsets.UTF_8);
            try{Files.move(temp,FILE,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}catch(AtomicMoveNotSupportedException e){Files.move(temp,FILE,StandardCopyOption.REPLACE_EXISTING);}
            return true;
        }catch(Exception e){return false;}finally{if(temp!=null)try{Files.deleteIfExists(temp);}catch(Exception ignored){}}
    }
    private static int reply(FabricClientCommandSource s,String text,boolean ok){s.sendFeedback(Component.literal((ok?"§a":"§c")+text));return ok?1:0;}
    private static boolean blocked(){return PartyMinigameState.active()||MemoryBuilders.active();}
    private static synchronized int invite(FabricClientCommandSource s,String name){return invite(s,name,false);}
    private static synchronized int invite(FabricClientCommandSource s,String name,boolean hunger){
        load();if(failed)return reply(s,"Practice roster file could not be loaded; no changes were saved.",false);
        if(blocked()&&!(hunger&&PartyMinigameState.soloTest()&&PartyMinigameState.waitingForHungerPlayers()))return reply(s,"Use /leavegame before editing the practice lobby.",false);
        if(!valid(name))return reply(s,"Use a nickname of 1–24 letters, digits, dashed or underscored characters.",false);
        Bot b=find(name);boolean created=b==null,oldCustom=custom;
        if(created){int slot=1;while(slot<=MAX&&known.containsKey(slot))slot++;if(slot>MAX)return reply(s,"All 16 named bot slots are registered. Reuse an existing nickname.",false);b=new Bot(slot,name);known.put(slot,b);}
        boolean added=invited.add(b.slot());custom=true;
        if(!save()){if(added)invited.remove(b.slot());if(created)known.remove(b.slot());custom=oldCustom;return reply(s,"Could not save the practice lobby.",false);}
        return reply(s,b.name()+" added to your local practice lobby (spawn slot "+b.slot()+").",true);
    }
    private static synchronized int remove(FabricClientCommandSource s,String name){
        load();if(failed||blocked())return reply(s,"Leave the game first or repair the roster file.",false);
        Bot b=find(name);if(b==null||!invited.contains(b.slot()))return reply(s,"That bot is not invited.",false);
        invited.remove(b.slot());if(!save()){invited.add(b.slot());return reply(s,"Could not save the practice lobby.",false);}
        return reply(s,b.name()+" removed from the lobby; its map spawn slots are retained.",true);
    }
    private static synchronized int mode(FabricClientCommandSource s,boolean useCustom){
        load();if(failed||blocked())return reply(s,"Leave the game first or repair the roster file.",false);
        var old=new LinkedHashSet<>(invited);boolean previous=custom;custom=useCustom;invited.clear();
        if(!save()){custom=previous;invited.addAll(old);return reply(s,"Could not save the practice lobby.",false);}
        return reply(s,useCustom?"Practice lobby emptied. Invite bots before playing.":"Saved arena's default practice bots restored.",true);
    }
    private static synchronized int list(FabricClientCommandSource s){
        load();if(failed)return reply(s,"Practice roster file could not be loaded.",false);
        s.sendFeedback(Component.literal("§bLocal duel practice lobby — "+(custom?"custom invitations":"defaults")));
        if(known.isEmpty())s.sendFeedback(Component.literal("§7No registered duel nicknames. /partybots duel invite <name>"));
        for(Bot b:known.values())s.sendFeedback(Component.literal("§7"+b.name()+" · slot "+b.slot()+" · "+(invited.contains(b.slot())?"invited":"not invited")));
        s.sendFeedback(Component.literal("§7For arena bots, aim at the floor: /hg addbot, /amongus addbot or /murdermystery addbot [name]."));
        return 1;
    }
    static int inviteHunger(FabricClientCommandSource s,String name){return placeHunger(s,name);}
    static int placeHunger(FabricClientCommandSource s,String name){return ArenaPracticeBots.place(PartyMinigameState.Game.HUNGER_GAMES,s,name);}
    static int placeNamed(FabricClientCommandSource s,String name){var game=ArenaPracticeBots.selectedGame();return game==null?reply(s,"Select a saved arena for this game first.",false):ArenaPracticeBots.place(game,s,name);}
    private static int arenaList(FabricClientCommandSource s){var game=ArenaPracticeBots.selectedGame();return game==null?list(s):ArenaPracticeBots.list(game,s);}
    private static int arenaInvite(FabricClientCommandSource s,String name){var game=ArenaPracticeBots.selectedGame();return game==null?invite(s,name):ArenaPracticeBots.place(game,s,name);}
    private static int arenaRemove(FabricClientCommandSource s,String name){var game=ArenaPracticeBots.selectedGame();return game==null?remove(s,name):ArenaPracticeBots.disable(game,s,name);}
    private static int arenaMode(FabricClientCommandSource s,boolean custom){var game=ArenaPracticeBots.selectedGame();return game==null?mode(s,custom):custom?ArenaPracticeBots.mode(game,s,false,null):ArenaPracticeBots.defaults(game,s);}
    private static List<String> arenaChoices(boolean placing){var game=ArenaPracticeBots.selectedGame();return game==null?legacyChoices():placing?ArenaPracticeBots.placeChoices(game):ArenaPracticeBots.choices(game);}
    static LiteralArgumentBuilder<FabricClientCommandSource> commands(){
        // Compatibility names route to the same named arena bot as /<game> addbot.
        return ClientCommands.literal("partybots").executes(c->arenaList(c.getSource()))
            .then(ClientCommands.literal("list").executes(c->arenaList(c.getSource())))
            .then(ClientCommands.literal("invite").then(ClientCommands.argument("name",StringArgumentType.greedyString()).suggests((c,b)->SharedSuggestionProvider.suggest(arenaChoices(true),b)).executes(c->arenaInvite(c.getSource(),StringArgumentType.getString(c,"name")))))
            .then(ClientCommands.literal("remove").then(ClientCommands.argument("name",StringArgumentType.greedyString()).suggests((c,b)->SharedSuggestionProvider.suggest(arenaChoices(false),b)).executes(c->arenaRemove(c.getSource(),StringArgumentType.getString(c,"name")))))
            .then(ClientCommands.literal("clear").executes(c->arenaMode(c.getSource(),true)))
            .then(ClientCommands.literal("defaults").executes(c->arenaMode(c.getSource(),false)))
            .then(ClientCommands.literal("duel").executes(c->list(c.getSource()))
                .then(ClientCommands.literal("list").executes(c->list(c.getSource())))
                .then(ClientCommands.literal("invite").then(ClientCommands.argument("name",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(legacyChoices(),b)).executes(c->invite(c.getSource(),StringArgumentType.getString(c,"name")))))
                .then(ClientCommands.literal("remove").then(ClientCommands.argument("name",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(legacyChoices(),b)).executes(c->remove(c.getSource(),StringArgumentType.getString(c,"name")))))
                .then(ClientCommands.literal("clear").executes(c->mode(c.getSource(),true)))
                .then(ClientCommands.literal("defaults").executes(c->mode(c.getSource(),false))));
    }
}
