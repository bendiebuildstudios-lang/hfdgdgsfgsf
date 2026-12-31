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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.BlockHitResult;

/** Opt-in client-side cards on configured hall tables; only the owner can mark cells. No block or inventory packets. */
public final class BingoCardTables {
    public record Table(int x,int y,int z,double surface,int turning,String seat, int chairX,int chairY,int chairZ) {
        Table(int x,int y,int z,double surface,int turning){this(x,y,z,surface,turning,"",0,0,0);}
        boolean linked(){return !seat.isBlank();}
        double chairDistance(double px,double py,double pz){double dx=px-chairX-.5,dz=pz-chairZ-.5;return Math.abs(py-chairY-1)<=1.4?dx*dx+dz*dz:Double.POSITIVE_INFINITY;}
        BlockPos block(){return new BlockPos(x,y,z);}
    }
    public record Display(Table table,PartyGamesGameState.Mode mode,PartyGamesImageTheme.Theme theme,
                          int[][][] cards,boolean[][][] marks,String owner,String pet,int dye,String hat,Stamp stamp){}
    public record Stamp(Cell cell,long started){}
    private static Stamp localStamp;
    public static final long STAMP_MS=420;
    private record Remote(Display display,long updated){}
    private static final Map<String,Remote> remotes=new LinkedHashMap<>();
    private static List<Table> saved=List.of();
    private static String loadedKey="", localHall="", localGame="", localLobby="";
    private static Table local,preview;
    private static Table manuallyHidden;
    private static long previewUntil,lastPublished,lastUse;
    private static int lastCardHash;
    private static String remoteScope="", sharedHall="",sharedScope="";
    private static List<Table> sharedTables=List.of();
    private static long sharedAt,lastLayout;
    private static Object level,previewLevel;
    private static final long KEEPALIVE=2000, EXPIRE=6500;
    private static final int MAX_SHARED_TABLES=256;
    private BingoCardTables(){}
    private static String dimension(){var c=Minecraft.getInstance();return c.level==null?"":c.level.dimension().toString();}
    private static String key(String hall){return hall+"|"+dimension();}
    private static Path file(){return Minecraft.getInstance().gameDirectory.toPath().resolve("config/partygames/bingo-card-tables.json");}
    private static JsonObject root() throws Exception{return Files.isRegularFile(file())?JsonParser.parseString(Files.readString(file())).getAsJsonObject():new JsonObject();}
    private static Table decodeTable(JsonObject v){
        int x=v.get("x").getAsInt(),y=v.get("y").getAsInt(),z=v.get("z").getAsInt(),rot=v.get("rotation").getAsInt();
        double surface=v.get("surface").getAsDouble();
        if(Math.abs((long)x)>30_000_000||Math.abs((long)z)>30_000_000||y< -2048||y>2048||
            !Double.isFinite(surface)||surface<y-.001||surface>y+1.001||rot<0||rot>3)throw new IllegalArgumentException("Invalid table position");
        String seat=v.has("seat")?v.get("seat").getAsString():"";
        if(seat.isBlank())return new Table(x,y,z,surface,rot);
        int cx=v.get("chairX").getAsInt(),cy=v.get("chairY").getAsInt(),cz=v.get("chairZ").getAsInt();
        if(!seat.matches("[A-Za-z0-9_-]{1,40}")||Math.abs((long)cx-x)>3||Math.abs((long)cy-y)>2||Math.abs((long)cz-z)>3)throw new IllegalArgumentException("Invalid chair link");
        return new Table(x,y,z,surface,rot,seat,cx,cy,cz);
    }
    private static JsonObject encodeTable(Table t){
        JsonObject v=new JsonObject();v.addProperty("x",t.x());v.addProperty("y",t.y());v.addProperty("z",t.z());v.addProperty("surface",t.surface());v.addProperty("rotation",t.turning());if(t.linked()){v.addProperty("seat",t.seat());v.addProperty("chairX",t.chairX());v.addProperty("chairY",t.chairY());v.addProperty("chairZ",t.chairZ());}return v;
    }
    private static List<Table> read(String hall) throws Exception{
        JsonObject root=root();String key=key(hall);List<Table> result=new ArrayList<>();
        if(root.has(key))for(var t:root.getAsJsonArray(key)){if(result.size()>=128)break;result.add(decodeTable(t.getAsJsonObject()));}
        return result;
    }
    private static void write(String hall,List<Table> tables) throws Exception{
        JsonObject data=root();JsonArray array=new JsonArray();for(var t:tables)array.add(encodeTable(t));data.add(key(hall),array);
        writeRoot(data);
    }
    private static void writeRoot(JsonObject data) throws Exception{
        Path p=file(),tmp=p.resolveSibling(p.getFileName()+".tmp");Files.createDirectories(p.getParent());Files.writeString(tmp,data.toString());
        try{Files.move(tmp,p,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}
        catch(java.nio.file.AtomicMoveNotSupportedException ex){Files.move(tmp,p,StandardCopyOption.REPLACE_EXISTING);}
        loadedKey="";
    }
    private static String scope(){return PartyGamesRelayClient.lobbyCode()+"|"+PartyGamesGameState.currentGameId()+"|"+dimension();}
    private static boolean sharedValid(){return PartyGamesRelayClient.isConnected()&&!PartyGamesRelayClient.isHost()&&scope().equals(sharedScope)&&System.currentTimeMillis()-sharedAt<EXPIRE;}
    private static String layoutHall(){
        String hall=BingoHallManager.activeHallName();
        return hall.isBlank()?"all":hall;
    }
    private static String effectiveHall(){return sharedValid()?sharedHall:layoutHall();}
    /** Active Bingo rules determine the card, not the hall that recorded its seat. */
    private static List<Table> readUniversal(String preferred) throws Exception{
        JsonObject data=root();String suffix="|"+dimension();
        List<String> keys=BingoSeatLayout.orderedKeys(data.keySet(),suffix,key(preferred));
        List<Table> result=new ArrayList<>();
        for(String entry:keys){
            if(!data.get(entry).isJsonArray())continue;
            for(var raw:data.getAsJsonArray(entry)){
                try{
                    Table t=decodeTable(raw.getAsJsonObject());
                    if(result.stream().noneMatch(old->sameBlock(old,t)||sameChair(old,t)))result.add(t);
                }catch(RuntimeException ignored){}
                if(result.size()>=MAX_SHARED_TABLES)return List.copyOf(result);
            }
        }
        return List.copyOf(result);
    }
    private static List<Table> activeTables(){
        if(sharedValid())return sharedTables;
        String hall=layoutHall(),key=key(hall);
        if(!loadedKey.equals(key)){loadedKey=key;try{saved=readUniversal(hall);}catch(Exception e){saved=List.of();}}
        return saved;
    }
    private static int feedback(FabricClientCommandSource s,String m,boolean ok){s.sendFeedback(Component.literal((ok?"§a":"§c")+m));return ok?1:0;}
    private static Table lookedTable(){
        var c=Minecraft.getInstance();
        if(c.player==null||!(c.hitResult instanceof BlockHitResult hit)||hit.getDirection()!=Direction.UP)return null;
        var p=hit.getBlockPos();int rot=Math.floorMod(Math.round(c.player.getYRot()/90f),4);
        return new Table(p.getX(),p.getY(),p.getZ(),Math.max(p.getY(),Math.min(p.getY()+1,hit.getLocation().y)),rot);
    }
    private static boolean sameBlock(Table a,Table b){return a.x()==b.x()&&a.y()==b.y()&&a.z()==b.z();}
    private static boolean sameChair(Table a,Table b){
        return a.linked()&&b.linked()&&a.chairX()==b.chairX()&&a.chairY()==b.chairY()&&a.chairZ()==b.chairZ();
    }
    private static Table findLooked(List<Table> tables){
        var c=Minecraft.getInstance();if(!(c.hitResult instanceof BlockHitResult hit))return null;
        for(var t:tables)if(t.block().equals(hit.getBlockPos()))return t;return null;
    }
    private static int chair(String requested,String seat,FabricClientCommandSource s){
        String hall=BingoHallManager.resolveTarget(requested,s);if(hall.isBlank())return 0;
        if(!seat.matches("[A-Za-z0-9_-]{1,40}"))return feedback(s,"Choose a short seat name.",false);
        Table looked=lookedTable();if(looked==null)return feedback(s,"Look at the TOP of the chair first.",false);
        try{JsonObject data=root();String k=key(hall)+"|chairs";JsonObject chairs=data.has(k)?data.getAsJsonObject(k):new JsonObject();chairs.add(seat,encodeTable(looked));data.add(k,chairs);writeRoot(data);
            return feedback(s,"Saved "+hall+" chair "+seat+". Look at the table and use /bmap cardtable set "+hall+" "+seat,true);
        }catch(Exception e){return feedback(s,"Could not save chair: "+e.getMessage(),false);}
    }
    private static int set(String requested,String seat,FabricClientCommandSource s){
        String hall=BingoHallManager.resolveTarget(requested,s);if(hall.isBlank())return 0;
        Table t=lookedTable();if(t==null)return feedback(s,"Look directly at the top of the table or block, then run the command.",false);
        try{List<Table> tables=read(hall);if(!seat.isBlank()){
            JsonObject data=root();String k=key(hall)+"|chairs";if(!data.has(k)||!data.getAsJsonObject(k).has(seat))return feedback(s,"Set that chair first with /bmap cardtable chair "+hall+" "+seat,false);
            Table chair=decodeTable(data.getAsJsonObject(k).getAsJsonObject(seat));
            if(Math.abs(t.x()-chair.x())>3||Math.abs(t.z()-chair.z())>3||Math.abs(t.y()-chair.y())>2)return feedback(s,"Choose a table one or two blocks in front of that chair.",false);
            t=new Table(t.x(),t.y(),t.z(),t.surface(),t.turning(),seat,chair.x(),chair.y(),chair.z());
        }
            Table selected=t;tables.removeIf(old->sameBlock(old,selected)||selected.linked()&&old.seat().equals(selected.seat()));if(tables.size()>=128)return feedback(s,"This hall has 128 tables already.",false);
            tables.add(t);write(hall,tables);
            return feedback(s,"Card table saved for "+hall+" at "+t.x()+", "+t.y()+", "+t.z()+". "+(t.linked()?"Walk to chair "+t.seat()+" during any Bingo mode for automatic display.":"Right-click during Bingo to display your card; click cells to mark; click the table side to hide."),true);
        }catch(Exception e){return feedback(s,"Could not save card table: "+e.getMessage(),false);}
    }
    private static int remove(String requested,FabricClientCommandSource s){
        String hall=BingoHallManager.resolveTarget(requested,s);if(hall.isBlank())return 0;
        try{List<Table> tables=read(hall);Table t=findLooked(tables);if(t==null)return feedback(s,"Look at a configured card table in "+hall+" first.",false);
            tables.remove(t);write(hall,tables);if(local!=null&&sameBlock(local,t)&&localHall.equals(hall))hide();
            if(preview!=null&&sameBlock(preview,t))preview=null;
            return feedback(s,"Removed the selected card table from "+hall+".",true);
        }catch(Exception e){return feedback(s,"Could not remove card table: "+e.getMessage(),false);}
    }
    private static int preview(String requested,FabricClientCommandSource s){
        String hall=BingoHallManager.resolveTarget(requested,s);if(hall.isBlank())return 0;
        try{Table t=findLooked(read(hall));if(t==null)return feedback(s,"Look at a configured card table in "+hall+" first.",false);
            preview=t;previewLevel=Minecraft.getInstance().level;previewUntil=System.currentTimeMillis()+60_000;
            return feedback(s,"Previewing card on "+hall+" table for one minute. No card is shared.",true);
        }catch(Exception e){return feedback(s,"Could not preview card table: "+e.getMessage(),false);}
    }
    public static LiteralArgumentBuilder<FabricClientCommandSource> commands(){
        var root=ClientCommands.literal("cardtable");
        root.then(ClientCommands.literal("chair").then(ClientCommands.argument("hall",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(BingoHallManager.hallNames(),b)).then(ClientCommands.argument("seat",StringArgumentType.word()).executes(c->chair(StringArgumentType.getString(c,"hall"),StringArgumentType.getString(c,"seat"),c.getSource())))));
        root.then(ClientCommands.literal("set").then(ClientCommands.argument("hall",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(BingoHallManager.hallNames(),b)).executes(c->set(StringArgumentType.getString(c,"hall"),"",c.getSource())).then(ClientCommands.argument("seat",StringArgumentType.word()).executes(c->set(StringArgumentType.getString(c,"hall"),StringArgumentType.getString(c,"seat"),c.getSource())))));
        for(String op:List.of("remove","preview"))root.then(ClientCommands.literal(op)
            .then(ClientCommands.argument("hall",StringArgumentType.word())
                .suggests((c,b)->SharedSuggestionProvider.suggest(BingoHallManager.hallNames(),b))
                .executes(c->{String h=StringArgumentType.getString(c,"hall");return switch(op){case "remove"->remove(h,c.getSource());default->preview(h,c.getSource());};})));
        root.then(ClientCommands.literal("stop").executes(c->{preview=null;manuallyHidden=local;hide();return feedback(c.getSource(),"Table card hidden.",true);}));
        return root;
    }
    /** Exact inverse of the renderer's 180 - turning*90 degree Y rotation. */
    public record Cell(int ticket,int row,int column){}
    public static Cell cellAt(Table table,double worldX,double worldZ,int tickets,int rows,int columns){
        if(tickets<1||rows<1||columns<1)return null;
        double dx=worldX-table.x()-.5,dz=worldZ-table.z()-.5;
        double x,z;
        switch(table.turning()){
            case 0 -> {x=-dx;z=-dz;}
            case 1 -> {x=-dz;z=dx;}
            case 2 -> {x=dx;z=dz;}
            case 3 -> {x=dz;z=-dx;}
            default -> {return null;}
        }
        // These dimensions are the printed face in PartyGamesWorldRenderer.drawTableCard.
        final double size=.92,gap=tickets>1?.025:0;
        double bx=x+size/2,bz=z+size/2;
        if(!Double.isFinite(bx)||!Double.isFinite(bz)||bx<0||bx>=size||bz<0||bz>=size)return null;
        double cw=size/columns,ch=(size-gap*(tickets-1))/(tickets*rows),ticketStep=rows*ch+gap;
        int ticket=(int)Math.floor(bz/ticketStep),column=(int)Math.floor(bx/cw);
        if(ticket<0||ticket>=tickets||column<0||column>=columns)return null;
        double within=bz-ticket*ticketStep;
        if(within<0||within>=rows*ch)return null; // inter-ticket gap is not a cell
        int row=(int)Math.floor(within/ch);
        if(row<0||row>=rows)return null;
        double margin=Math.min(cw,ch)*.055,insideX=bx-column*cw,insideZ=within-row*ch;
        // Ignore cell borders rather than accidentally marking the adjacent number.
        if(insideX<margin||insideX>=cw-margin||insideZ<margin||insideZ>=ch-margin)return null;
        return new Cell(ticket,row,column);
    }
    private static Cell pointedCell(Table table,BlockHitResult hit){
        var client=Minecraft.getInstance();
        if(client.player==null||hit.getDirection()!=Direction.UP||!table.block().equals(hit.getBlockPos()))return null;
        var eye=client.player.getEyePosition(1f);var end=hit.getLocation();
        // The actual vanilla crosshair must already have reached this table's top.
        // Intersect the same (unoccluded) ray with the printed face just above the recorded surface.
        double plane=table.surface()+.014,dy=end.y-eye.y;
        if(Math.abs(end.y-table.surface())>.08||eye.y<=plane||dy>=-1e-7||eye.distanceToSqr(end)>36)return null;
        double f=(plane-eye.y)/dy;if(f<0||f>1)return null;
        return cellAt(table,eye.x+(end.x-eye.x)*f,eye.z+(end.z-eye.z)*f,
            PartyGamesGameState.ticketCount(),PartyGamesGameState.rows(),PartyGamesGameState.columns());
    }
    public static boolean interact(){
        var c=Minecraft.getInstance();
        if(c.player==null||!PartyGamesRelayClient.hasPartyMembership()||!PartyGamesGameState.active||PartyMinigameState.active()||!(c.hitResult instanceof BlockHitResult hit))return false;
        Table t=findLooked(activeTables());
        if(t==null&&local!=null&&local.block().equals(hit.getBlockPos()))t=local;
        if(t==null){for(var remote:remotes.values())if(remote.display().table().block().equals(hit.getBlockPos())){t=remote.display().table();break;}}
        if(t==null)return false;
        long now=System.currentTimeMillis(),since=now-lastUse;lastUse=now;if(since<150)return true;
        if(local!=null&&sameBlock(local,t)){
            // A side click is an intentional hide; top-face clicks never toggle the card off.
            if(hit.getDirection()!=Direction.UP){manuallyHidden=t;hide();c.player.sendSystemMessage(Component.literal("§eBingo table card hidden."));return true;}
            if(!PartyGamesGameState.won&&localGame.equals(PartyGamesGameState.currentGameId())&&localHall.equals(effectiveHall())){
                Cell cell=pointedCell(local,hit);
                if(cell!=null){boolean before=PartyGamesGameState.markedCards[cell.ticket()][cell.row()][cell.column()];
                    PartyGamesGameState.markCell(cell.ticket(),cell.row(),cell.column());
                    if(!before&&PartyGamesGameState.markedCards[cell.ticket()][cell.row()][cell.column()])localStamp=new Stamp(cell,System.currentTimeMillis());
                }
            }
            return true; // always consume the virtual interaction; never send a vanilla placement/use packet
        }
        for(var remote:remotes.values())if(sameBlock(remote.display().table(),t)){
            c.player.sendSystemMessage(Component.literal("§eOnly the owner can mark this Bingo card."));return true;
        }
        // Do not make an inspection preview interactive; it is not a live owned card.
        if(preview!=null&&sameBlock(preview,t))return true;
        manuallyHidden=null;show(t);c.player.sendSystemMessage(Component.literal("§aYour Bingo card is displayed. Right-click a cell to mark it; right-click the table side to hide."));return true;
    }
    private static void show(Table t){
        hide();local=t;localHall=effectiveHall();localGame=PartyGamesGameState.currentGameId();localLobby=PartyGamesRelayClient.lobbyCode();publish();
    }
    private static Table nearestChair(List<Table> tables,double px,double py,double pz){
        Table best=null;double distance=.82*.82;
        for(Table t:tables)if(t.linked()){
            double d=t.chairDistance(px,py,pz);
            if(d<distance||d==distance&&best!=null&&t.seat().compareTo(best.seat())<0){best=t;distance=d;}
        }
        return best;
    }
    private static void autoSeat(){
        var c=Minecraft.getInstance();var tables=activeTables();Table best=nearestChair(tables,c.player.getX(),c.player.getY(),c.player.getZ());
        if(best==null){manuallyHidden=null;if(local!=null&&local.linked())hide();return;}
        if(manuallyHidden!=null&&sameBlock(best,manuallyHidden))return;
        double distance=best.chairDistance(c.player.getX(),c.player.getY(),c.player.getZ());
        if(PartyGamesRelayClient.isConnected())for(var p:c.level.players())if(p!=c.player&&PartyGamesRelayClient.players().stream().anyMatch(member->member.uuid().equalsIgnoreCase(p.getUUID().toString()))){
            Table other=nearestChair(tables,p.getX(),p.getY(),p.getZ());
            if(other==null||!sameBlock(best,other))continue;
            double d=best.chairDistance(p.getX(),p.getY(),p.getZ());
            if(d<distance-1e-6||Math.abs(d-distance)<1e-6&&p.getUUID().compareTo(c.player.getUUID())<0){if(local!=null&&local.linked())hide();return;}
        }
        if(local==null||local.linked()&&!sameBlock(local,best))show(best);
    }
    private static void hide(){
        if(local!=null&&PartyGamesRelayClient.isConnected()&&localLobby.equals(PartyGamesRelayClient.lobbyCode())){
            JsonObject v=new JsonObject();v.addProperty("show",false);v.addProperty("game",localGame);PartyGamesRelayClient.sendBingoCardTable(v);
        }
        local=null;localStamp=null;localGame="";localHall="";localLobby="";
    }
    private static Display localDisplay(Table t,boolean sample){
        var mode=PartyGamesGameState.mode;var theme=PartyGamesGameState.imageTheme;
        int tickets=PartyGamesGameState.ticketCount(),rows=PartyGamesGameState.rows(),cols=PartyGamesGameState.columns();
        int[][][] cards=new int[tickets][rows][cols];boolean[][][] marks=new boolean[tickets][rows][cols];
        for(int i=0;i<tickets;i++)for(int r=0;r<rows;r++)for(int col=0;col<cols;col++){
            cards[i][r][col]=sample?((i*rows+r)*cols+col)%PartyGamesGameState.maximumCalls()+1:PartyGamesGameState.cards[i][r][col];
            marks[i][r][col]=!sample&&PartyGamesGameState.markedCards[i][r][col];
        }
        if(sample&&(mode==PartyGamesGameState.Mode.IMAGE_5X5||mode==PartyGamesGameState.Mode.AMERICAN_75))cards[0][2][2]=0;
        boolean owned=local!=null&&sameBlock(local,t)&&!sample;
        String pet=owned?CosmeticProfile.equipped():"",hat=owned?CosmeticProfile.equippedAccessory():"";
        return new Display(t,mode,theme,cards,marks,"",safePet(pet),Math.max(0,Math.min(9,CosmeticProfile.dye())),safeHat(hat),owned?localStamp:null);
    }
    private static String safePet(String pet){return PartyServerLobby.knownPet(pet)?pet:"";}
    private static String safeHat(String hat){return hat!=null&&hat.matches("[a-z0-9_]{1,80}")&&(hat.startsWith("accessory_")||CosmeticProfile.isCustomHat(hat)&&CosmeticProfile.customHat(hat)!=null)?hat:"";}
    private static int displayHash(Display d){return java.util.Objects.hash(java.util.Arrays.deepHashCode(d.cards()),java.util.Arrays.deepHashCode(d.marks()),d.pet(),d.dye(),d.hat());}
    private static void publish(){
        if(local==null)return;lastPublished=System.currentTimeMillis();
        if(!PartyGamesRelayClient.isConnected())return;
        Display d=localDisplay(local,false);lastCardHash=displayHash(d);JsonObject v=new JsonObject();v.addProperty("show",true);v.addProperty("game",localGame);
        v.addProperty("hall",localHall);v.addProperty("dimension",dimension());v.addProperty("mode",d.mode().name());v.addProperty("theme",d.theme().name());v.add("table",encodeTable(d.table()));
        JsonArray tickets=new JsonArray(),marks=new JsonArray();
        for(int i=0;i<d.cards().length;i++){JsonArray ticket=new JsonArray(),mark=new JsonArray();for(int r=0;r<d.cards()[i].length;r++){
            JsonArray row=new JsonArray(),mrow=new JsonArray();for(int col=0;col<d.cards()[i][r].length;col++){row.add(d.cards()[i][r][col]);mrow.add(d.marks()[i][r][col]);}ticket.add(row);mark.add(mrow);
        }tickets.add(ticket);marks.add(mark);}
        v.add("cards",tickets);v.add("marks",marks);v.addProperty("pet",d.pet());v.addProperty("dye",d.dye());v.addProperty("hat",d.hat());PartyGamesRelayClient.sendBingoCardTable(v);
    }
    private static void publishLayout(long now){
        if(!PartyGamesRelayClient.isHost()||now-lastLayout<KEEPALIVE)return;
        lastLayout=now;String hall=layoutHall();
        JsonObject v=new JsonObject();v.addProperty("kind","layout");v.addProperty("game",PartyGamesGameState.currentGameId());v.addProperty("dimension",dimension());v.addProperty("hall",hall);
        JsonArray arr=new JsonArray();for(Table t:activeTables())arr.add(encodeTable(t));v.add("tables",arr);PartyGamesRelayClient.sendBingoCardTable(v);
    }
    private static boolean member(String actor){return !actor.isBlank()&&PartyGamesRelayClient.players().stream().anyMatch(p->p.id().equals(actor));}
    private static boolean nearbyOwner(String actor,Table t){
        var c=Minecraft.getInstance();if(c.level==null)return false;
        String uuid=PartyGamesRelayClient.players().stream().filter(p->p.id().equals(actor)).map(PartyGamesRelayClient.Player::uuid).findFirst().orElse("");
        if(uuid.isBlank())return false;
        for(var p:c.level.players())if(p.getUUID().toString().equalsIgnoreCase(uuid)&&p.distanceToSqr(t.x()+.5,t.surface(),t.z()+.5)<64&&(!t.linked()||t.chairDistance(p.getX(),p.getY(),p.getZ())<1.2*1.2))return true;
        return false;
    }
    public static void receive(String sender,JsonObject v){
        if(!PartyGamesRelayClient.hasPartyMembership()||!PartyGamesGameState.active||sender.equals(PartyGamesRelayClient.playerId())||!member(sender))return;
        try{
            if(!PartyGamesGameState.currentGameId().equals(v.get("game").getAsString()))return;
            if(v.has("kind")&&v.get("kind").getAsString().equals("layout")){
                if(PartyGamesRelayClient.isHost()||PartyGamesRelayClient.players().stream().noneMatch(p->p.host()&&p.id().equals(sender))||!dimension().equals(v.get("dimension").getAsString()))return;
                String hall=v.get("hall").getAsString();if(!hall.matches("[A-Za-z0-9_-]{1,80}"))return;
                JsonArray arr=v.getAsJsonArray("tables");if(arr.size()>MAX_SHARED_TABLES)return;List<Table> received=new ArrayList<>();
                for(var value:arr){Table table=decodeTable(value.getAsJsonObject());if(received.stream().anyMatch(old->sameBlock(old,table)||sameChair(old,table)))return;received.add(table);}
                sharedTables=List.copyOf(received);sharedHall=hall;sharedScope=scope();sharedAt=System.currentTimeMillis();return;
            }
            if(!v.get("show").getAsBoolean()){remotes.remove(sender);return;}
            if(!dimension().equals(v.get("dimension").getAsString()))return;
            String hall=v.get("hall").getAsString();if(!hall.matches("[A-Za-z0-9_-]{1,80}"))return;
            String active=effectiveHall();if(!active.isBlank()&&!hall.equalsIgnoreCase(active))return;
            var mode=PartyGamesGameState.Mode.valueOf(v.get("mode").getAsString());
            var theme=PartyGamesImageTheme.Theme.valueOf(v.get("theme").getAsString());
            if(mode!=PartyGamesGameState.mode||theme!=PartyGamesGameState.imageTheme)return;
            Table t=decodeTable(v.getAsJsonObject("table"));
            if(!nearbyOwner(sender,t))return;
            if(sharedValid()||PartyGamesRelayClient.isHost()){if(activeTables().stream().noneMatch(saved->saved.equals(t)))return;}
            int n=PartyGamesGameState.ticketCount(),rows=PartyGamesGameState.rows(),cols=PartyGamesGameState.columns(),max=PartyGamesGameState.maximumCalls();
            var vs=v.getAsJsonArray("cards");var ms=v.getAsJsonArray("marks");if(vs.size()!=n||ms.size()!=n)return;
            int[][][] a=new int[n][rows][cols];boolean[][][] b=new boolean[n][rows][cols];
            for(int i=0;i<n;i++){var card=vs.get(i).getAsJsonArray();var mark=ms.get(i).getAsJsonArray();if(card.size()!=rows||mark.size()!=rows)return;
                for(int r=0;r<rows;r++){var row=card.get(r).getAsJsonArray();var mr=mark.get(r).getAsJsonArray();if(row.size()!=cols||mr.size()!=cols)return;
                    for(int col=0;col<cols;col++){var value=row.get(col).getAsJsonPrimitive();var m=mr.get(col).getAsJsonPrimitive();
                        if(!value.isNumber()||!m.isBoolean())return;int x=value.getAsInt();if(x<0||x>max||value.getAsDouble()!=x)return;
                        a[i][r][col]=x;b[i][r][col]=m.getAsBoolean();
                    }
                }
            }
            String pet=safePet(v.has("pet")?v.get("pet").getAsString():"");
            String hat=safeHat(v.has("hat")?v.get("hat").getAsString():"");
            int dye=Math.max(0,Math.min(9,v.has("dye")?v.get("dye").getAsInt():0));long now=System.currentTimeMillis();
            Stamp stamp=null;var previous=remotes.get(sender);
            if(previous!=null&&sameBlock(previous.display().table(),t)&&java.util.Arrays.deepEquals(previous.display().cards(),a)){
                stamp=previous.display().stamp();var old=previous.display().marks();
                for(int i=0;i<n;i++)for(int r=0;r<rows;r++)for(int col=0;col<cols;col++)if(!old[i][r][col]&&b[i][r][col])
                    stamp=new Stamp(new Cell(i,r,col),now);
            }
            if(remotes.size()<64||remotes.containsKey(sender))remotes.put(sender,new Remote(new Display(t,mode,theme,a,b,PartyGamesRelayClient.playerName(sender),pet,dye,hat,stamp),now));
        }catch(RuntimeException ignored){}
    }
    public static void tick(){
        var c=Minecraft.getInstance();long now=System.currentTimeMillis();
        if(!c.options.keyUse.isDown())lastUse=0;
        if(c.level!=level){hide();remotes.clear();preview=null;sharedTables=List.of();sharedScope="";lastLayout=0;loadedKey="";manuallyHidden=null;level=c.level;}
        if(preview!=null&&(previewLevel!=c.level||now>previewUntil))preview=null;
        if(!PartyGamesRelayClient.hasPartyMembership()||!PartyGamesGameState.active||c.player==null||c.level==null){hide();manuallyHidden=null;remotes.clear();return;}
        if(local!=null&&(!localGame.equals(PartyGamesGameState.currentGameId())||!localHall.equals(effectiveHall())
            ||!localLobby.equals(PartyGamesRelayClient.lobbyCode())||c.player.distanceToSqr(local.x()+.5,local.surface(),local.z()+.5)>64))hide();
        String scope=scope();
        if(!scope.equals(remoteScope)){remotes.clear();remoteScope=scope;manuallyHidden=null;lastLayout=0;}
        publishLayout(now);autoSeat();
        if(local!=null){int h;
            // Compare visible ticket data, not unused backing rows/columns.
            Display d=localDisplay(local,false);h=displayHash(d);
            if(now-lastPublished>=KEEPALIVE||h!=lastCardHash&&now-lastPublished>=150)publish();}
        if(!PartyGamesRelayClient.isConnected())remotes.clear();
        else remotes.entrySet().removeIf(e->now-e.getValue().updated()>EXPIRE||!member(e.getKey())||!nearbyOwner(e.getKey(),e.getValue().display().table()));
    }
    public static List<Display> displays(){
        var result=new ArrayList<Display>();boolean live=PartyGamesRelayClient.hasPartyMembership()&&PartyGamesGameState.active;if(local!=null&&live)result.add(localDisplay(local,false));
        if(preview!=null)result.add(localDisplay(preview,!PartyGamesGameState.active));
        if(live)for(var r:remotes.values())if(result.stream().noneMatch(d->sameBlock(d.table(),r.display().table())))result.add(r.display());
        return List.copyOf(result);
    }
}
