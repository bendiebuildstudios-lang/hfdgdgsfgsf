package uk.bendiebuildstudios.partygames;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.BlockHitResult;

/** Physical tabletop placement only. Board rules and all privacy remain in existing game states. */
public final class PartyBoardTables {
    public enum Game {
        CHECKERS("checkers",8,8),CONNECT_FOUR("connectfour",6,7),MEMORY_MATCH("memorymatch",4,4),TIC_TAC_TOE("tictactoe",3,3);
        final String id; final int rows,cols;
        Game(String id,int rows,int cols){this.id=id;this.rows=rows;this.cols=cols;}
        static Game parse(String raw){
            String key=raw.toLowerCase(Locale.ROOT).replace("-","").replace("_","");
            return switch(key){case "checkers","draughts"->CHECKERS;case "connectfour","connect4"->CONNECT_FOUR;case "memorymatch","memory"->MEMORY_MATCH;case "tictactoe","ttt"->TIC_TAC_TOE;default->null;};
        }
        boolean quick(){return this!=CHECKERS;}
    }
    public record Table(Game game,String name,int x,int y,int z,double surface,int turning,String warp){
        Table(Game game,String name,int x,int y,int z,double surface,int turning){this(game,name,x,y,z,surface,turning,"");}
        Table withWarp(String value){return new Table(game,name,x,y,z,surface,turning,value);}
        Table forGame(Game value){return new Table(value,name,x,y,z,surface,turning,warp);}
        BlockPos block(){return new BlockPos(x,y,z);}
    }
    public record View(Table table,int[] cells,boolean[] matched,String[] pieces,String redBoard,String blackBoard,
                       String redPiece,String blackPiece,int selected,int chain,boolean[] recent,PartyCheckersState.BotMotion motion,
                       boolean canAct,int turn,boolean sample){}
    private record Placement(Table table,String match,String peer,boolean local,long received){}
    private record Claim(Table table,String match,String peer,boolean transmit,long sent,String scope){}
    private static final Map<Game,Claim> pendingClaims=new EnumMap<>(Game.class);
    private static final Map<Game,Claim> heldLeases=new EnumMap<>(Game.class);
    private static final Map<Game,Long> finishedAt=new EnumMap<>(Game.class);
    private static final Map<Game,Placement> placements=new EnumMap<>(Game.class);
    private static final Map<Game,Placement> offers=new EnumMap<>(Game.class);
    private static final Map<Game,String> muted=new EnumMap<>(Game.class);
    private static List<Table> saved=List.of();
    private static String loadedKey="";
    private static Object level;
    private static Table preview;
    private static Object previewWorld;
    private static long previewUntil,lastUse,lastPublish;
    private static int selected=-1;
    private static String selectedMatch="";
    private static boolean registered;
    private PartyBoardTables(){}
    public static void register(){
        if(registered)return;registered=true;
        ClientTickEvents.END_CLIENT_TICK.register(c->tick());
        LevelRenderEvents.COLLECT_SUBMITS.register(PartyBoardTableRenderer::render);
    }
    private static String dimension(){var c=Minecraft.getInstance();return c.level==null?"":c.level.dimension().toString();}
    private static String scope(){
        var c=Minecraft.getInstance();String server=c.getCurrentServer()==null?"local":c.getCurrentServer().ip;
        // Local-only server key prevents tables accidentally appearing on unrelated multiplayer networks.
        return server+"|"+dimension();
    }
    private static Path file(){return Minecraft.getInstance().gameDirectory.toPath().resolve("config/partygames/board-tables.json");}
    private static JsonObject root() throws Exception{return Files.isRegularFile(file())?JsonParser.parseString(Files.readString(file())).getAsJsonObject():new JsonObject();}
    private static JsonObject encode(Table t){
        JsonObject v=new JsonObject();v.addProperty("game",t.game().id);v.addProperty("name",t.name());
        v.addProperty("x",t.x());v.addProperty("y",t.y());v.addProperty("z",t.z());v.addProperty("surface",t.surface());v.addProperty("turning",t.turning());if(!t.warp().isBlank())v.addProperty("warp",t.warp());return v;
    }
    private static Table decode(JsonObject v){
        Game g=Game.parse(v.get("game").getAsString());String name=v.get("name").getAsString();
        int x=v.get("x").getAsInt(),y=v.get("y").getAsInt(),z=v.get("z").getAsInt(),r=v.get("turning").getAsInt();double h=v.get("surface").getAsDouble();
        if(g==null||!name.matches("[A-Za-z0-9_-]{1,48}")||Math.abs((long)x)>30_000_000||Math.abs((long)z)>30_000_000||y< -2048||y>2048||r<0||r>3||
            !Double.isFinite(h)||h<y-.001||h>y+1.001)throw new IllegalArgumentException("Invalid table");
        String warp=v.has("warp")?v.get("warp").getAsString():"";if(!warp.isBlank()&&!warp.matches("[A-Za-z0-9_-]{1,48}"))throw new IllegalArgumentException("Invalid warp");
        return new Table(g,name,x,y,z,h,r,warp);
    }
    private static List<Table> read() throws Exception{
        var data=root();List<Table> list=new ArrayList<>();String key=scope();
        if(data.has(key))for(var value:data.getAsJsonArray(key)){if(list.size()>=128)break;list.add(decode(value.getAsJsonObject()));}
        return list;
    }
    private static List<Table> tables(){
        String key=scope();if(!key.equals(loadedKey)){loadedKey=key;try{saved=List.copyOf(read());}catch(Exception ex){saved=List.of();}}
        return saved;
    }
    private static void write(List<Table> list) throws Exception{
        var data=root();JsonArray arr=new JsonArray();for(Table t:list)arr.add(encode(t));data.add(scope(),arr);
        Path p=file(),temp=p.resolveSibling(p.getFileName()+".tmp");Files.createDirectories(p.getParent());Files.writeString(temp,data.toString());
        try{Files.move(temp,p,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}
        catch(java.nio.file.AtomicMoveNotSupportedException ex){Files.move(temp,p,StandardCopyOption.REPLACE_EXISTING);}
        loadedKey="";
    }
    private static int feedback(FabricClientCommandSource s,String message,boolean ok){s.sendFeedback(Component.literal((ok?"§a":"§c")+message));return ok?1:0;}
    private static int set(Game g,String name,FabricClientCommandSource s){
        if(g==null||!name.matches("[A-Za-z0-9_-]{1,48}"))return feedback(s,"Choose a supported game and a short table name.",false);
        var c=Minecraft.getInstance();if(c.player==null||c.level==null||!(c.hitResult instanceof BlockHitResult hit)||hit.getDirection()!=Direction.UP)return feedback(s,"Look directly at the TOP of the table block first.",false);
        var p=hit.getBlockPos();double h=Math.max(p.getY(),Math.min(p.getY()+1,hit.getLocation().y));int facing=Math.floorMod(Math.round(c.player.getYRot()/90f),4);
        Table t=new Table(g,name,p.getX(),p.getY(),p.getZ(),h,facing);
        try{var list=read();
            // Every saved table supports every board game; keep exactly one location per block.
            if(list.stream().anyMatch(old->old.block().equals(t.block())&&!old.name().equalsIgnoreCase(name)))return feedback(s,"That block already has a named table. Reuse its existing name for any game.",false);
            String oldWarp=list.stream().filter(old->old.name().equalsIgnoreCase(name)&&(old.block().equals(t.block())||old.game()==g)).map(Table::warp).findFirst().orElse("");
            list.removeIf(old->old.name().equalsIgnoreCase(name)&&(old.block().equals(t.block())||old.game()==g));
            if(list.size()>=128)return feedback(s,"Too many saved game tables here.",false);
            list.add(t.withWarp(oldWarp));write(list);return feedback(s,"Saved shared game table "+name+". Start any supported match and right-click this block.",true);
        }catch(Exception ex){return feedback(s,"Could not save game table: "+ex.getMessage(),false);}
    }
    private static Table named(Game g,String name){if(g==null)return null;var found=tables().stream().filter(v->v.name().equalsIgnoreCase(name)).toList();Table t=found.stream().filter(v->v.game()==g).findFirst().orElse(found.size()==1?found.get(0):null);return t==null?null:t.forGame(g);}
    private static int preview(Game g,String name,FabricClientCommandSource s){
        if(g==null)return feedback(s,"Unknown game.",false);
        Table t=named(g,name);
        if(t==null)return feedback(s,"No saved "+g.id+" table named "+name+" in this world.",false);
        preview=t;previewWorld=Minecraft.getInstance().level;previewUntil=System.currentTimeMillis()+60_000;
        return feedback(s,"Previewing "+name+" for 60 seconds; this does not modify a game.",true);
    }
    private static int remove(Game g,String name,FabricClientCommandSource s){
        if(g==null)return feedback(s,"Unknown game.",false);
        try{var list=read();Table target=named(g,name);if(target==null||!list.removeIf(t->t.block().equals(target.block())&&t.name().equalsIgnoreCase(name)))return feedback(s,"No matching saved game table in this world.",false);
            write(list);for(Game game:Game.values()){Placement p=placements.get(game);if(p!=null&&p.table().block().equals(target.block()))clear(game,true);}
            if(preview!=null&&preview.block().equals(target.block()))preview=null;
            return feedback(s,"Removed shared table "+name+".",true);
        }catch(Exception ex){return feedback(s,"Could not remove game table: "+ex.getMessage(),false);}
    }
    private static int warp(Game g,String name,String value,FabricClientCommandSource s){
        if(g==null||!value.matches("[A-Za-z0-9_-]{1,48}"))return feedback(s,"Choose a named table and a valid warp name.",false);
        if(value.equalsIgnoreCase("none"))value="";
        try{var list=read();for(int i=0;i<list.size();i++){
            Table t=list.get(i);Table wanted=named(g,name);if(wanted==null||!t.block().equals(wanted.block())||!t.name().equalsIgnoreCase(name))continue;
            Table next=t.withWarp(value);list.set(i,next);write(list);
            Placement current=placements.get(g);if(current!=null&&authority(g)&&isCurrent(g,current)&&current.table().name().equalsIgnoreCase(name)){place(next.forGame(g),true);}
            return feedback(s,"Arrival warp for "+name+": "+(value.isBlank()?"none":"/warp "+value)+". Players choose whether to travel.",true);
        }return feedback(s,"No matching saved game table in this world.",false);}
        catch(Exception ex){return feedback(s,"Could not save table warp: "+ex.getMessage(),false);}
    }
    public static int go(String game,String name,FabricClientCommandSource s){
        Game g=Game.parse(game);if(g==null)return feedback(s,"Unknown game.",false);
        Table t=named(g,name);
        if(t==null||t.warp().isBlank()){Placement offer=offers.get(g);if(offer!=null&&isCurrent(g,offer)&&offer.table().name().equalsIgnoreCase(name))t=offer.table();}
        if(t==null||t.warp().isBlank())return feedback(s,"No arrival warp configured for that table.",false);
        var c=Minecraft.getInstance();if(c.player==null||c.getConnection()==null)return feedback(s,"Join the server first.",false);
        // The only code path that sends a real server command: explicit local /gametable goto.
        c.player.connection.sendCommand("warp "+t.warp());return feedback(s,"Requested /warp "+t.warp()+" for "+t.name()+".",true);
    }
    private static int list(Game game,FabricClientCommandSource s){
        var found=game==null?tables():tables().stream().map(t->t.forGame(game)).toList();
        if(found.isEmpty())return feedback(s,"No saved game tables in this world.",false);
        for(Table t:found)s.sendFeedback(Component.literal("§eShared table "+t.name()+" §f"+t.x()+", "+t.y()+", "+t.z()+" §7• arrival "+(t.warp().isBlank()?"not set":"/warp "+t.warp())));
        return found.size();
    }
    public static LiteralArgumentBuilder<FabricClientCommandSource> commands(){
        var root=ClientCommands.literal("gametable");
        for(String op:List.of("set","preview","remove"))root.then(ClientCommands.literal(op)
            .then(ClientCommands.argument("game",StringArgumentType.word())
                .suggests((c,b)->SharedSuggestionProvider.suggest(List.of("all","checkers","connectfour","memorymatch","tictactoe"),b))
                .then(ClientCommands.argument("name",StringArgumentType.word()).suggests((c,b)->{
                    Game game=Game.parse(StringArgumentType.getString(c,"game"));
                    return SharedSuggestionProvider.suggest(tables().stream().map(Table::name).distinct().toList(),b);
                }).executes(c->{String raw=StringArgumentType.getString(c,"game");Game g=raw.equalsIgnoreCase("all")?Game.CONNECT_FOUR:Game.parse(raw);String name=StringArgumentType.getString(c,"name");return switch(op){case "set"->set(g,name,c.getSource());case "preview"->preview(g,name,c.getSource());default->remove(g,name,c.getSource());};}))));
        root.then(ClientCommands.literal("list").executes(c->list(null,c.getSource()))
            .then(ClientCommands.argument("game",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(List.of("checkers","connectfour","memorymatch","tictactoe"),b))
                .executes(c->{Game game=Game.parse(StringArgumentType.getString(c,"game"));return game==null?feedback(c.getSource(),"Unknown game.",false):list(game,c.getSource());})));
        root.then(ClientCommands.literal("warp").then(ClientCommands.argument("game",StringArgumentType.word())
            .then(ClientCommands.argument("name",StringArgumentType.word()).then(ClientCommands.argument("warp",StringArgumentType.word())
                .executes(c->warp(Game.parse(StringArgumentType.getString(c,"game")),StringArgumentType.getString(c,"name"),StringArgumentType.getString(c,"warp"),c.getSource()))))));
        root.then(ClientCommands.literal("goto").then(ClientCommands.argument("game",StringArgumentType.word())
            .then(ClientCommands.argument("name",StringArgumentType.word()).executes(c->go(StringArgumentType.getString(c,"game"),StringArgumentType.getString(c,"name"),c.getSource())))));
        root.then(ClientCommands.literal("place").then(ClientCommands.argument("game",StringArgumentType.word())
            .suggests((ctx,b)->SharedSuggestionProvider.suggest(List.of("checkers","connectfour","memorymatch","tictactoe"),b))
            .then(ClientCommands.argument("name",StringArgumentType.word())
                .suggests((ctx,b)->SharedSuggestionProvider.suggest(tables().stream().map(Table::name).distinct().toList(),b))
                .executes(ctx->placeNamed(Game.parse(StringArgumentType.getString(ctx,"game")),StringArgumentType.getString(ctx,"name"),ctx.getSource())))));
        root.then(ClientCommands.literal("stop").executes(c->{preview=null;for(Game game:Game.values())clear(game,true);return feedback(c.getSource(),"Table display hidden; game state unchanged.",true);}));
        return root;
    }
    /** Public arrival shortcut; root registers this separately from developer setup. */
    public static LiteralArgumentBuilder<FabricClientCommandSource> arrivalCommands(){
        return ClientCommands.literal("gametable").then(ClientCommands.literal("goto")
            .then(ClientCommands.argument("game",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(List.of("checkers","connectfour","memorymatch","tictactoe"),b))
                .then(ClientCommands.argument("name",StringArgumentType.word()).suggests((c,b)->{
                    Game game=Game.parse(StringArgumentType.getString(c,"game"));var names=new java.util.LinkedHashSet<String>();
                    for(Table t:tables())if(!t.warp().isBlank())names.add(t.name());
                    Placement offer=offers.get(game);if(offer!=null&&isCurrent(game,offer)&&!offer.table().warp().isBlank())names.add(offer.table().name());
                    return SharedSuggestionProvider.suggest(names,b);
                }).executes(c->go(StringArgumentType.getString(c,"game"),StringArgumentType.getString(c,"name"),c.getSource())))));
    }
    private static int placeNamed(Game g,String name,FabricClientCommandSource src){
        if(g==null)return feedback(src,"Choose checkers, connectfour, memorymatch or tictactoe.",false);
        if(!running(g))return feedback(src,"Start an active "+g.id+" match first.",false);
        Table t=named(g,name);if(t==null)return feedback(src,"No saved table named "+name+" in this world.",false);
        var mc=Minecraft.getInstance();
        if(mc.level==null||!closeTo(t,6)||mc.level.getBlockState(t.block()).isAir())return feedback(src,"Stand within six blocks of the saved table.",false);
        if(occupied(t))return feedback(src,"That table already has another active game.",false);
        Placement current=placements.get(g);
        if(current!=null&&isCurrent(g,current)&&current.table().block().equals(t.block())){
            muted.remove(g);return feedback(src,g.id+" board is visible on "+name+".",true);
        }
        requestPlacement(t);
        return 1;
    }
    private static void requestPlacement(Table t){
        Game g=t.game();
        if(!multiplayer(g)||authority(g)){
            place(t,true);
            Placement active=placements.get(g);
            if(active!=null&&isCurrent(g,active)&&active.table().block().equals(t.block()))
                notice("§a"+g.id+" board placed. Right-click its cells to play.");
            else if(pendingClaims.containsKey(g))notice("§eReserving "+t.name()+" for the active match…");
        }else{send(g,"request",t);notice("§eRequested this table from your opponent.");}
    }
    private static boolean match(Game game){
        if(game==Game.CHECKERS)return PartyCheckersState.hasMatch();
        if(!QuickDuelState.hasMatch())return false;
        return game.id.equals(switch(QuickDuelState.game()){case CONNECT_FOUR->"connectfour";case MEMORY_MATCH->"memorymatch";case TIC_TAC_TOE->"tictactoe";default->"";});
    }
    private static boolean running(Game g){return match(g)&&(g==Game.CHECKERS?PartyCheckersState.active():QuickDuelState.active());}
    private static boolean multiplayer(Game g){return g==Game.CHECKERS?PartyCheckersState.multiplayer():QuickDuelState.multiplayer();}
    private static String matchId(Game g){return g==Game.CHECKERS?PartyCheckersState.matchId():QuickDuelState.matchId();}
    private static boolean authority(Game g){return g==Game.CHECKERS?PartyCheckersState.localRed():QuickDuelState.localSide()==0;}
    private static String peer(Game g){return g==Game.CHECKERS?PartyCheckersState.tablePeer():QuickDuelState.tablePeer();}
    private static boolean isCurrent(Game g,Placement p){return match(g)&&matchId(g).equals(p.match())&&(!multiplayer(g)||peer(g).equals(p.peer()));}
    private static boolean closeTo(Table t,double limit){
        var c=Minecraft.getInstance();return c.player!=null&&c.player.distanceToSqr(t.x()+.5,t.surface(),t.z()+.5)<=limit*limit;
    }
    private static boolean nearPeer(String actor,Table t){
        if(actor.isBlank())return false;var c=Minecraft.getInstance();if(c.level==null)return false;
        var peer=PartyGamesRelayClient.players().stream().filter(p->p.id().equals(actor)).findFirst().orElse(null);if(peer==null)return false;
        for(var p:c.level.players())if(!peer.uuid().isBlank()&&p.getUUID().toString().equalsIgnoreCase(peer.uuid()))
            return p.distanceToSqr(t.x()+.5,t.surface(),t.z()+.5)<=144;
        return false;
    }
    private static void send(Game g,String action,Table t){
        if(!multiplayer(g)||peer(g).isBlank()||!PartyGamesRelayClient.isConnected())return;
        JsonObject data=new JsonObject();data.addProperty("action",action);data.addProperty("game",g.id);data.addProperty("match",matchId(g));
        data.addProperty("target",peer(g));data.addProperty("dimension",dimension());if(t!=null)data.add("table",encode(t));
        PartyGamesRelayClient.sendPartyBoardTable(data);
    }
    private static void notice(String text){var p=Minecraft.getInstance().player;if(p!=null)p.sendSystemMessage(Component.literal(text));}
    private static boolean occupied(Table table){
        for(var e:placements.entrySet())if(e.getKey()!=table.game()&&isCurrent(e.getKey(),e.getValue())&&running(e.getKey())&&e.getValue().table().block().equals(table.block()))return true;
        for(var e:pendingClaims.entrySet())if(e.getKey()!=table.game()&&e.getValue().table().block().equals(table.block()))return true;
        return false;
    }
    private static void leasePacket(Claim c,String action){
        JsonObject data=new JsonObject();data.addProperty("action",action);data.addProperty("game",c.table().game().id);data.addProperty("match",c.match());data.addProperty("scope",c.scope());data.addProperty("x",c.table().x());data.addProperty("y",c.table().y());data.addProperty("z",c.table().z());
        PartyGamesRelayClient.sendPartyBoardClaim(data);
    }
    private static void releaseLease(Game g){
        Claim pending=pendingClaims.remove(g),held=heldLeases.remove(g);
        if(pending!=null)leasePacket(pending,"release");if(held!=null&&(pending==null||!pending.table().block().equals(held.table().block())||!pending.match().equals(held.match())))leasePacket(held,"release");
    }
    private static void place(Table t,boolean transmit){
        Game g=t.game();
        if(occupied(t)){notice("§cThis table is currently occupied by another game.");return;}
        if(!PartyGamesRelayClient.isConnected()||multiplayer(g)&&!authority(g)){placeNow(t,transmit);return;}
        Claim current=heldLeases.get(g);
        if(current!=null&&current.match().equals(matchId(g))&&current.table().block().equals(t.block())){placeNow(t,transmit);return;}
        Claim waiting=pendingClaims.get(g);
        if(waiting!=null&&waiting.match().equals(matchId(g))&&waiting.table().block().equals(t.block()))return;
        if(waiting!=null){pendingClaims.remove(g);leasePacket(waiting,"release");}
        Claim c=new Claim(t,matchId(g),peer(g),transmit,System.currentTimeMillis(),scope());pendingClaims.put(g,c);leasePacket(c,"claim");
    }
    private static void placeNow(Table t,boolean transmit){
        Game g=t.game();
        for(Game other:Game.values()){Placement old=placements.get(other);if(other!=g&&old!=null&&old.table().block().equals(t.block())&&!running(other)){clear(other,true);}}
        finishedAt.remove(g);placements.put(g,new Placement(t,matchId(g),peer(g),!multiplayer(g)||authority(g),System.currentTimeMillis()));
        muted.remove(g);if(g==Game.CHECKERS){selected=-1;selectedMatch=matchId(g);}
        if(transmit)send(g,"place",t);
    }
    public static void receiveClaim(JsonObject data){
        try{
            Game g=Game.parse(data.get("game").getAsString());if(g==null)return;String id=data.get("match").getAsString(),claimScope=data.get("scope").getAsString();
            BlockPos block=new BlockPos(data.get("x").getAsInt(),data.get("y").getAsInt(),data.get("z").getAsInt());boolean granted=data.get("granted").getAsBoolean();
            Claim pending=pendingClaims.get(g),held=heldLeases.get(g);
            if(pending!=null&&pending.match().equals(id)&&pending.scope().equals(claimScope)&&pending.table().block().equals(block)){
                pendingClaims.remove(g);
                if(!granted){notice("§cThat table is occupied by another party match.");return;}
                if(!running(g)||!matchId(g).equals(id)||!scope().equals(claimScope)||!closeTo(pending.table(),32)||occupied(pending.table())){leasePacket(pending,"release");return;}
                if(held!=null&&(!held.table().block().equals(block)||!held.match().equals(id)))leasePacket(held,"release");
                heldLeases.put(g,pending);placeNow(pending.table(),pending.transmit());
                notice("§a"+g.id+" board placed. Right-click to play.");return;
            }
            if(held!=null&&held.match().equals(id)&&held.scope().equals(claimScope)&&held.table().block().equals(block)&&!granted){
                heldLeases.remove(g);clear(g,true);notice("§cThe table is occupied by another party match.");
            }
        }catch(RuntimeException ignored){}
    }
    private static void clear(Game g,boolean transmit){
        releaseLease(g);finishedAt.remove(g);Placement p=placements.get(g);if(g==Game.CHECKERS)selected=-1;
        if(p!=null&&transmit&&isCurrent(g,p)&&multiplayer(g)&&!authority(g)){muted.put(g,p.match());return;}
        placements.remove(g);
        if(p!=null&&transmit&&isCurrent(g,p)&&authority(g))send(g,"clear",null);
    }
    public static void receive(String sender,JsonObject data){
        try{
            Game g=Game.parse(data.get("game").getAsString());if(g==null||!match(g)||!multiplayer(g)||!peer(g).equals(sender)||sender.isBlank())return;
            if(!PartyGamesRelayClient.playerId().equals(data.get("target").getAsString())||!matchId(g).equals(data.get("match").getAsString()))return;
            boolean sameDimension=dimension().equals(data.get("dimension").getAsString());
            String action=data.get("action").getAsString();
            if(action.equals("clear")&&!authority(g)){clear(g,false);offers.remove(g);return;}
            if(!action.equals("place")&&!action.equals("request"))return;
            Table t=decode(data.getAsJsonObject("table"));var mc=Minecraft.getInstance();if(t.game()!=g||mc.level==null||occupied(t))return;
            // Accepted peer can offer the warp name from far away; attachment/rendering still
            // requires the exact peer's player entity to be near the actual table in this world.
            if(action.equals("place")&&!authority(g)&&!t.warp().isBlank()){
                Placement oldOffer=offers.put(g,new Placement(t,matchId(g),peer(g),false,System.currentTimeMillis()));
                if(mc.player!=null&&(oldOffer==null||!oldOffer.table().equals(t)))mc.player.sendSystemMessage(Component.literal("§eOpponent's "+g.id+" table: "+t.name()+". Travel yourself with /gametable goto "+g.id+" "+t.name()+"."));
            }
            if(!sameDimension||mc.level.getBlockState(t.block()).isAir()||!nearPeer(sender,t)||!closeTo(t,32))return;
            if(action.equals("request")&&authority(g)){
                // The accepting peer may suggest a nearby table, but only the match authority
                // assigns the shared placement; a request cannot move an already-placed board.
                Placement old=placements.get(g);if(old!=null&&isCurrent(g,old)){send(g,"place",old.table());return;}
                place(t,true);
            }else if(action.equals("place")&&!authority(g)){
                Placement old=placements.get(g);boolean same=old!=null&&old.table().equals(t)&&isCurrent(g,old);
                for(Game other:Game.values()){Placement prev=placements.get(other);if(other!=g&&prev!=null&&prev.table().block().equals(t.block())&&!running(other))clear(other,true);}
                placements.put(g,new Placement(t,matchId(g),peer(g),false,System.currentTimeMillis()));
                if(!same){muted.remove(g);if(g==Game.CHECKERS)selected=-1;}
            }
        }catch(RuntimeException ignored){}
    }
    private static Table lookedActive(BlockHitResult hit){
        for(var e:placements.entrySet())if(isCurrent(e.getKey(),e.getValue())&&running(e.getKey())&&e.getValue().table().block().equals(hit.getBlockPos()))return e.getValue().table();
        for(Table t:tables())if(t.block().equals(hit.getBlockPos())){for(Game g:Game.values())if(running(g))return t.forGame(g);}
        return null;
    }
    /** Exact inverse from recorded facing to canonical grid cell. Both peers see the same board. */
    public static int cellAt(Table t,double worldX,double worldZ){
        double dx=worldX-t.x()-.5,dz=worldZ-t.z()-.5,x,z;
        switch(t.turning()){case 0->{x=-dx;z=-dz;}case 1->{x=-dz;z=dx;}case 2->{x=dx;z=dz;}case 3->{x=dz;z=-dx;}default->{return -1;}}
        double cell=PartyBoardTableRenderer.CARD_SIZE/Math.max(t.game().rows,t.game().cols),w=cell*t.game().cols,h=cell*t.game().rows;
        double bx=x+w/2,bz=z+h/2;if(!Double.isFinite(bx)||!Double.isFinite(bz)||bx<0||bz<0||bx>=w||bz>=h)return -1;
        int row=(int)(bz/cell),col=(int)(bx/cell);return row>=0&&row<t.game().rows&&col>=0&&col<t.game().cols?row*t.game().cols+col:-1;
    }
    private static int pointedCell(Table t,BlockHitResult hit){
        var c=Minecraft.getInstance();if(c.player==null||hit.getDirection()!=Direction.UP||!hit.getBlockPos().equals(t.block()))return -1;
        var eye=c.player.getEyePosition(1f);var end=hit.getLocation();
        double plane=t.surface()+PartyBoardTableRenderer.SURFACE_OFFSET,dy=end.y-eye.y;
        if(Math.abs(end.y-t.surface())>.08||eye.y<=plane||dy>=-1e-7||eye.distanceToSqr(end)>36)return -1;
        double f=(plane-eye.y)/dy;if(f<0||f>1)return -1;
        return cellAt(t,eye.x+(end.x-eye.x)*f,eye.z+(end.z-eye.z)*f);
    }
    private record BoardAim(Table table,int column,double distance){}
    /** Hit the actual upright board plane before considering a real block behind it.
     * Only the local participant's current, visible placement is interactive. */
    private static BoardAim activeConnectFourAim(){
        var c=Minecraft.getInstance();if(c.player==null||c.level==null)return null;
        Game g=Game.CONNECT_FOUR;Placement p=placements.get(g);
        if(p==null||!isCurrent(g,p)||p.match().equals(muted.get(g))||!closeTo(p.table(),6))return null;
        var eye=c.player.getEyePosition(1f);var ray=c.player.getLookAngle();
        double reach=Math.min(6.0,c.player.blockInteractionRange());
        // Respect occlusion by any genuine nearer hit. A MISS or the block behind the board is fine.
        if(c.hitResult!=null&&c.hitResult.getType()!=net.minecraft.world.phys.HitResult.Type.MISS)
            reach=Math.min(reach,eye.distanceTo(c.hitResult.getLocation())+.035);
        Table t=p.table();
        var hit=ConnectFourTableGeometry.aim(t.x(),t.surface(),t.z(),t.turning(),eye.x,eye.y,eye.z,ray.x,ray.y,ray.z,reach);
        return hit==null?null:new BoardAim(t,hit.column(),hit.distance());
    }
    public static boolean interact(){
        var c=Minecraft.getInstance();
        if(c.player==null||c.level==null)return false;
        BoardAim aim=activeConnectFourAim();
        if(aim!=null){
            long now=System.currentTimeMillis(),since=now-lastUse;lastUse=now;
            if(since>=160&&running(Game.CONNECT_FOUR)&&QuickDuelState.canAct())QuickDuelState.move(aim.column());
            return true; // Never forward virtual board clicks to the Minecraft server.
        }
        if(!(c.hitResult instanceof BlockHitResult hit)||hit.getType()==net.minecraft.world.phys.HitResult.Type.MISS)return false;
        Table t=lookedActive(hit);if(t==null||!closeTo(t,6))return false;
        Game g=t.game();long now=System.currentTimeMillis(),since=now-lastUse;lastUse=now;if(since<160)return true;
        Placement p=placements.get(g);boolean here=p!=null&&isCurrent(g,p)&&p.table().block().equals(t.block());
        if(!here){
            // The top surface was recorded at setup. A click on any face of the
            // saved block can attach the board; only actual cell input requires the top.
            requestPlacement(t);
            return true;
        }
        if(p.match().equals(muted.get(g))){muted.remove(g);return true;}
        if(hit.getDirection()!=Direction.UP){
            if(authority(g))clear(g,true);else muted.put(g,p.match());
            c.player.sendSystemMessage(Component.literal("§eTable board hidden. The match is still running."));return true;
        }
        if(g==Game.CONNECT_FOUR)return true; // Upright ray only; no overlapping flat clicks.
        int cell=pointedCell(t,hit);if(cell<0||!running(g))return true;
        if(g==Game.CHECKERS){
            if(!selectedMatch.equals(matchId(g))){selected=-1;selectedMatch=matchId(g);}
            if(PartyCheckersState.chain()>=0&&PartyCheckersState.canSelect(PartyCheckersState.chain()))selected=PartyCheckersState.chain();
            if(selected<0){if(PartyCheckersState.canSelect(cell))selected=cell;}
            else if(selected==cell)selected=-1;
            else if(PartyCheckersState.canMove(selected,cell)){PartyCheckersState.move(selected,cell);selected=PartyCheckersState.chain();}
            else selected=PartyCheckersState.canSelect(cell)?cell:-1;
        }else if(QuickDuelState.canAct())QuickDuelState.move(cell);
        return true; // never deliver virtual board clicks to the Minecraft server
    }
    public static void tick(){
        var c=Minecraft.getInstance();long now=System.currentTimeMillis();
        if(c.level!=level){for(Game g:Game.values())releaseLease(g);placements.clear();offers.clear();muted.clear();finishedAt.clear();preview=null;selected=-1;selectedMatch="";level=c.level;}
        if(!c.options.keyUse.isDown())lastUse=0;
        if(preview!=null&&(c.level!=previewWorld||now>=previewUntil))preview=null;
        for(Game g:Game.values()){
            Claim pending=pendingClaims.get(g);if(pending!=null&&(now-pending.sent()>5000||!running(g)||!matchId(g).equals(pending.match()))) {pendingClaims.remove(g);leasePacket(pending,"release");if(running(g))notice("§cTable reservation timed out. Right-click to try again.");}
            Placement p=placements.get(g);if(p==null)continue;
            if(!isCurrent(g,p)||c.level==null||!closeTo(p.table(),32)||!p.local()&&now-p.received()>6500){releaseLease(g);placements.remove(g);muted.remove(g);finishedAt.remove(g);if(g==Game.CHECKERS)selected=-1;continue;}
            if(!running(g)){long finished=finishedAt.computeIfAbsent(g,unused->now);if(now-finished>=6200){clear(g,true);continue;}}else finishedAt.remove(g);
            Claim held=heldLeases.get(g);
            if(held!=null&&!running(g))releaseLease(g);
            else if(held!=null&&now-lastPublish>=2000)leasePacket(held,"claim");
            if(p.local()&&multiplayer(g)&&running(g)&&now-lastPublish>=2000)send(g,"place",p.table());
        }
        if(now-lastPublish>=2000)lastPublish=now;
        offers.entrySet().removeIf(e->!isCurrent(e.getKey(),e.getValue())||now-e.getValue().received()>30000);
        if(selected>=0&&!PartyCheckersState.canSelect(selected))selected=-1;
    }
    private static View view(Table t,boolean sample){
        Game g=t.game();int n=g.rows*g.cols;int[] cells=new int[n];boolean[] matched=new boolean[n],recent=new boolean[n];String[] pieces=new String[n];
        String redBoard="checker_board_classic",blackBoard=redBoard,redPiece="checker_piece_classic",blackPiece=redPiece;int sel=-1,chain=-1,turn=-1;
        PartyCheckersState.BotMotion motion=null;
        if(g==Game.CHECKERS){
            for(int i=0;i<n;i++){
                int row=i/8,col=i%8;pieces[i]=sample?((row+col)%2==1&&row<3?"b":(row+col)%2==1&&row>=5?"r":"."):PartyCheckersState.pieceAt(i);
                if(!sample)recent[i]=PartyCheckersState.recentOpponent(i);
            }
            if(!sample){boolean red=PartyCheckersState.localRed();redBoard=red?PartyCheckersState.localBoard():PartyCheckersState.opponentBoard();blackBoard=red?PartyCheckersState.opponentBoard():PartyCheckersState.localBoard();
                redPiece=PartyCheckersState.pieceStyle(true);blackPiece=PartyCheckersState.pieceStyle(false);sel=selected;chain=PartyCheckersState.chain();motion=PartyCheckersState.botMotion();
                for(int i=0;i<n;i++)if(PartyCheckersState.canSelect(i)){turn=red?0:1;break;}
            }
        }else{
            for(int i=0;i<n;i++){
                cells[i]=sample?(g==Game.MEMORY_MATCH?-1:0):g==Game.MEMORY_MATCH?QuickDuelState.imageAt(i):QuickDuelState.cell(i);
                matched[i]=!sample&&g==Game.MEMORY_MATCH&&QuickDuelState.matched(i);
            }if(!sample)turn=QuickDuelState.turn();
        }
        return new View(t,cells,matched,pieces,redBoard,blackBoard,redPiece,blackPiece,sel,chain,recent,motion,!sample&&running(g)&&(g==Game.CHECKERS?turn>=0:QuickDuelState.canAct()),turn,sample);
    }
    public static boolean memoryTableVisible(){Placement p=placements.get(Game.MEMORY_MATCH);return p!=null&&isCurrent(Game.MEMORY_MATCH,p)&&!p.match().equals(muted.get(Game.MEMORY_MATCH));}
    public static List<View> views(){
        var result=new ArrayList<View>();
        for(var e:placements.entrySet())if(isCurrent(e.getKey(),e.getValue())&&!e.getValue().match().equals(muted.get(e.getKey())))result.add(view(e.getValue().table(),false));
        if(preview!=null&&result.stream().noneMatch(v->v.table().block().equals(preview.block())))result.add(view(preview,true));
        return List.copyOf(result);
    }
}
