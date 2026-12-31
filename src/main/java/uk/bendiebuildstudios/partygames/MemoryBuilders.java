package uk.bendiebuildstudios.partygames;

import com.google.gson.*;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.nio.file.*;
import java.util.*;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

public final class MemoryBuilders {
    private static final Set<String> BLOCKS=Set.of("red_wool","brown_wool","green_wool","lime_wool","yellow_wool","pink_wool","white_wool","blue_wool","black_wool");
    private enum Phase{IDLE,MEMORISE,BUILD,RESULT,FINISHED}
    private record Arena(String name,BlockPos reference,List<BlockPos> plots){}
    static record RenderBlock(BlockPos pos,String texture){}
    private static final class Builder {
        final String id,name;final int plot;boolean alive=true;int score;final Map<Integer,String> blocks=new LinkedHashMap<>();
        Builder(String id,String name,int plot){this.id=id;this.name=name;this.plot=plot;}
    }
    private static final Map<String,Arena> MAPS=new LinkedHashMap<>();
    private static final Map<String,Builder> PLAYERS=new LinkedHashMap<>();
    private static final Path SAVE=FabricLoader.getInstance().getConfigDir().resolve("party-memory-builders.json");
    private static boolean loaded,solo,preview;
    private static String selected="",localId="",session="",lastSession="",winner="";
    private static long sequence,lastSequence;
    private static Phase phase=Phase.IDLE;
    private static Arena arena;
    private static Object world;
    private static int round,ticks,inputCooldown;
    private static Map<Integer,String> target=Map.of();
    private static Map<String,Integer> palette=Map.of();

    public static synchronized boolean active(){return phase!=Phase.IDLE;}
    static synchronized boolean visible(){return active()||BuildGuess.visible()||preview&&selectedArena()!=null;}
    private static JsonArray pos(BlockPos p){var a=new JsonArray();a.add(p.getX());a.add(p.getY());a.add(p.getZ());return a;}
    private static BlockPos pos(JsonArray a){
        if(a.size()!=3)throw new IllegalArgumentException("Invalid position");
        int x=a.get(0).getAsInt(),y=a.get(1).getAsInt(),z=a.get(2).getAsInt();
        if(Math.abs((long)x)>29999980||Math.abs((long)z)>29999980||Math.abs((long)y)>2048)throw new IllegalArgumentException("Invalid plot");
        return new BlockPos(x,y,z);
    }
    private static JsonObject json(Arena a){var j=new JsonObject();j.addProperty("name",a.name());j.add("reference",pos(a.reference()));var list=new JsonArray();for(var p:a.plots())list.add(pos(p));j.add("plots",list);return j;}
    private static Arena arena(JsonObject j){
        var list=j.getAsJsonArray("plots");if(list.size()!=4)throw new IllegalArgumentException("Four plots required");
        var p=new ArrayList<BlockPos>();for(var v:list)p.add(pos(v.getAsJsonArray()));
        return new Arena(j.get("name").getAsString(),pos(j.getAsJsonArray("reference")),List.copyOf(p));
    }
    private static void load(){
        if(loaded)return;loaded=true;
        try{if(Files.exists(SAVE)){var root=JsonParser.parseString(Files.readString(SAVE)).getAsJsonObject();selected=root.has("selected")?root.get("selected").getAsString():"";for(var v:root.getAsJsonArray("maps")){Arena a=arena(v.getAsJsonObject());MAPS.put(a.name(),a);}}}catch(Exception ignored){}
    }
    private static void save(){
        try{var root=new JsonObject();root.addProperty("selected",selected);var maps=new JsonArray();MAPS.values().forEach(a->maps.add(json(a)));root.add("maps",maps);Files.createDirectories(SAVE.getParent());Files.writeString(SAVE,root.toString());}catch(Exception e){throw new IllegalStateException("Could not save arena",e);}
    }
    private static Arena selectedArena(){load();return MAPS.get(selected);}
    private static List<String> names(){load();return List.copyOf(MAPS.keySet());}
    private static BlockPos plus(BlockPos p,int x,int y,int z){return new BlockPos(p.getX()+x,p.getY()+y,p.getZ()+z);}
    private static Arena layout(String name,BlockPos p){return new Arena(name,p,List.of(plus(p,-8,0,0),plus(p,8,0,0),plus(p,0,0,-8),plus(p,0,0,8)));}
    private static boolean valid(Arena a){
        if(a==null)return false;
        var all=new ArrayList<BlockPos>(a.plots());all.add(a.reference());
        for(int i=0;i<all.size();i++)for(int j=i+1;j<all.size();j++){
            BlockPos p=all.get(i),q=all.get(j);
            if(Math.abs(p.getX()-q.getX())<5&&Math.abs(p.getY()-q.getY())<5&&Math.abs(p.getZ()-q.getZ())<5)return false;
        }return true;
    }
    static int create(String name,FabricClientCommandSource source){
        load();var player=Minecraft.getInstance().player;
        if(active()||BuildGuess.active()||player==null||!name.matches("[A-Za-z0-9_-]{1,32}")||MAPS.containsKey(name))return feedback(source,"Choose a new arena name while no round is active.",false);
        return saveArena(layout(name,player.blockPosition()),source,"Created centre plus four 5×5×5 plots. Use preview or adjust their corners.");
    }
    private static int saveArena(Arena a,FabricClientCommandSource source,String message){
        if(active()||BuildGuess.active()||!valid(a))return feedback(source,"Plots must not overlap. End the round before editing.",false);
        try{MAPS.put(a.name(),a);selected=a.name();save();preview=true;return feedback(source,message,true);}
        catch(RuntimeException e){return feedback(source,"Couldn't save Memory Builders arena.",false);}
    }
    private static int setCorner(int plot,FabricClientCommandSource source){
        var old=selectedArena();var p=Minecraft.getInstance().player;if(old==null||p==null)return feedback(source,"Create or select an arena first.",false);
        var next=new ArrayList<>(old.plots());if(plot>0)next.set(plot-1,p.blockPosition());
        return saveArena(new Arena(old.name(),plot==0?p.blockPosition():old.reference(),List.copyOf(next)),source,"Saved "+(plot==0?"reference":"player plot "+plot)+" corner.");
    }
    private static int select(String name,FabricClientCommandSource source){load();if(active()||BuildGuess.active()||!MAPS.containsKey(name))return feedback(source,"Unknown arena or game active.",false);selected=name;save();return feedback(source,"Selected "+name,true);}
    private static int feedback(FabricClientCommandSource s,String message,boolean ok){s.sendFeedback(Component.literal((ok?"§a":"§e")+message));return ok?1:0;}
    static int guide(FabricClientCommandSource s){
        s.sendFeedback(Component.literal("§6MEMORY BUILDERS SETUP\n§e/amap create <name> memorybuilders §7— stand at the centre plot's lower northwest corner; creates four surrounding plots.\n§e/amap memorybuilders use <name>\n§e/amap memorybuilders reference §7— move centre corner.\n§e/amap memorybuilders plot <1-4> §7— stand at each player's lower corner.\n§e/amap memorybuilders preview §7— toggle plot borders.\n§e/amap memorybuilders test §7— solo practice; start §7— host four players.\n§e/amap memorybuilders end §7— close game.\nMemorise the centre model, then right-click to place, left-click to remove. Blocks are virtual and supplied automatically."));
        return 1;
    }
    static LiteralArgumentBuilder<FabricClientCommandSource> commands(){
        return ClientCommands.literal("memorybuilders").executes(c->guide(c.getSource()))
            .then(ClientCommands.literal("guide").executes(c->guide(c.getSource())))
            .then(ClientCommands.literal("create").then(ClientCommands.argument("name",StringArgumentType.word()).executes(c->create(StringArgumentType.getString(c,"name"),c.getSource()))))
            .then(ClientCommands.literal("use").then(ClientCommands.argument("name",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(names(),b)).executes(c->select(StringArgumentType.getString(c,"name"),c.getSource()))))
            .then(ClientCommands.literal("list").executes(c->feedback(c.getSource(),"Arenas: "+String.join(", ",names()),true)))
            .then(ClientCommands.literal("reference").executes(c->setCorner(0,c.getSource())))
            .then(ClientCommands.literal("plot").then(ClientCommands.argument("number",IntegerArgumentType.integer(1,4)).executes(c->setCorner(IntegerArgumentType.getInteger(c,"number"),c.getSource()))))
            .then(ClientCommands.literal("preview").executes(c->{preview=!preview;return feedback(c.getSource(),"Plot preview "+(preview?"on":"off"),true);}))
            .then(ClientCommands.literal("start").executes(c->feedback(c.getSource(),start(false)?"Memory Builders started.":"Select a ready arena and be the party host; leave other games first.",active())))
            .then(ClientCommands.literal("test").executes(c->feedback(c.getSource(),start(true)?"Solo practice started.":"Select a ready arena and leave other games first.",active())))
            .then(ClientCommands.literal("end").executes(c->{stop();return 1;}));
    }
    static void open(){Minecraft.getInstance().gui.setScreen(new Menu());}
    private static final class Menu extends Screen{
        Menu(){super(Component.literal("Memory Builders"));}
        @Override protected void init(){
            int x=width/2-108,y=55;
            for(String name:names()){
                if(y>height-65)break;
                addRenderableWidget(Button.builder(Component.literal((name.equals(selected)?"✓ ":"")+name),b->{selected=name;save();clearWidgets();init();}).bounds(x,y,216,22).build());y+=25;
            }
            addRenderableWidget(Button.builder(Component.literal("SOLO PRACTICE"),b->{if(start(true))onClose();}).bounds(x,height-53,104,22).build());
            addRenderableWidget(Button.builder(Component.literal("START PARTY"),b->{if(start(false))onClose();}).bounds(x+112,height-53,104,22).build());
            addRenderableWidget(Button.builder(Component.literal("BACK"),b->Minecraft.getInstance().gui.setScreen(new PartyGamesMenuScreen())).bounds(x,height-27,216,20).build());
        }
        @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float d){
            g.fill(0,0,width,height,0xff17142a);g.centeredText(font,Component.literal("MEMORY BUILDERS"),width/2,18,0xffffcf58);
            g.centeredText(font,Component.literal("Set up with /amap memorybuilders guide"),width/2,35,0xffffffff);
            super.extractRenderState(g,mx,my,d);
        }
        @Override public boolean isPauseScreen(){return false;}
    }
    static boolean startNamed(String name){load();if(!MAPS.containsKey(name))return false;selected=name;return start(false);}
    static synchronized boolean start(boolean practice){
        var mc=Minecraft.getInstance();Arena a=selectedArena();
        if(!valid(a)||mc.player==null||mc.level==null||active()||BuildGuess.active()||PartyMinigameState.active()||PartyCheckersState.active()||PartyGamesGameState.active&&!PartyGamesGameState.won)return false;
        solo=practice||!PartyGamesRelayClient.isConnected();if(!solo&&!PartyGamesRelayClient.isHost())return false;
        arena=a;world=mc.level;preview=false;PLAYERS.clear();session=UUID.randomUUID().toString();sequence=0;round=1;winner="";
        localId=solo?"local:"+mc.player.getUUID():PartyGamesRelayClient.playerId();
        if(solo)PLAYERS.put(localId,new Builder(localId,mc.player.getGameProfile().name(),0));
        else {int p=0;for(var member:PartyGamesRelayClient.players()){if(p==4)break;PLAYERS.put(member.id(),new Builder(member.id(),SharedPartyGame.memberName(member),p++));}}
        if(!PLAYERS.containsKey(localId))return false;SharedPartyGame.noteGame("memorybuilders",a.name());beginRound();return true;
    }
    private static void beginRound(){
        target=MemoryBuildersRules.pattern(round);palette=MemoryBuildersRules.inventory(target);
        for(var b:PLAYERS.values()){b.blocks.clear();b.score=0;}
        phase=Phase.MEMORISE;ticks=MemoryBuildersRules.memoryTicks(round);publish();
    }
    private static void finishRound(){
        var alive=PLAYERS.values().stream().filter(b->b.alive).toList();
        for(var b:alive)b.score=MemoryBuildersRules.accuracy(target,b.blocks);
        if(alive.size()>1){
            int min=alive.stream().mapToInt(b->b.score).min().orElse(0),max=alive.stream().mapToInt(b->b.score).max().orElse(0);
            if(max>min)for(var b:alive)if(b.score==min)b.alive=false;
        }
        phase=Phase.RESULT;ticks=100;publish();
    }
    public static synchronized void tick(){
        if(!active())return;var mc=Minecraft.getInstance();
        if(mc.level==null||world!=mc.level||!solo&&!PartyGamesRelayClient.isConnected()){clear();return;}
        if(inputCooldown>0)inputCooldown--;
        if(!solo&&!PartyGamesRelayClient.isHost()){if(ticks>0)ticks--;return;}
        if(!solo)for(var b:PLAYERS.values())if(PartyGamesRelayClient.players().stream().noneMatch(p->p.id().equals(b.id)))b.alive=false;
        if(ticks>0)ticks--;if(ticks%20==0)publish();if(ticks>0)return;
        switch(phase){
            case MEMORISE->{phase=Phase.BUILD;ticks=MemoryBuildersRules.buildTicks(round);publish();}
            case BUILD->finishRound();
            case RESULT->{var remain=PLAYERS.values().stream().filter(b->b.alive).toList();if(!solo&&remain.size()<=1){winner=remain.isEmpty()?"DRAW":remain.get(0).name+" WINS!";phase=Phase.FINISHED;ticks=100;recordProfileResult(session);publish();}else{round++;beginRound();}}
            case FINISHED->stop();
            default->{}
        }
    }
    private static void recordProfileResult(String sid){
        if(solo||sid.isBlank()||PLAYERS.size()<2||!PLAYERS.containsKey(localId))return;
        var survivors=PLAYERS.values().stream().filter(b->b.alive).toList();
        if(survivors.size()<=1)PartyProfileStats.record("MEMORY_BUILDERS",sid,survivors.size()==1&&survivors.get(0).id.equals(localId),0);
    }
    private static void clear(){phase=Phase.IDLE;arena=null;PLAYERS.clear();target=Map.of();palette=Map.of();ticks=0;preview=false;}
    static synchronized void stop(){if(!active())return;if(solo||PartyGamesRelayClient.isHost()){phase=Phase.IDLE;publish();}clear();}
    private static Integer index(BlockPos anchor,BlockPos p){int x=p.getX()-anchor.getX(),y=p.getY()-anchor.getY(),z=p.getZ()-anchor.getZ();return MemoryBuildersRules.inside(x,y,z)?MemoryBuildersRules.cell(x,y,z):null;}
    static BlockPos blockPos(BlockPos anchor,int n){return plus(anchor,n%5,n/25,(n/5)%5);}
    private static BlockPos point(net.minecraft.world.phys.Vec3 p){return new BlockPos((int)Math.floor(p.x),(int)Math.floor(p.y),(int)Math.floor(p.z));}
    private static String selectedBlock(){var mc=Minecraft.getInstance();if(mc.player==null)return "";int slot=mc.player.getInventory().getSelectedSlot();return new ArrayList<>(palette.keySet()).stream().skip(slot).findFirst().orElse("");}
    private static int remaining(Builder b,String block){return palette.getOrDefault(block,0)-(int)b.blocks.values().stream().filter(block::equals).count();}
    static ItemStack stack(String block,int count){
        if(count<=0||!BLOCKS.contains(block))return ItemStack.EMPTY;
        var item=BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath("minecraft",block));return item==null?ItemStack.EMPTY:new ItemStack(item,count);
    }
    public static synchronized ItemStack heldStack(){if(BuildGuess.active())return BuildGuess.heldStack();if(!active())return null;Builder me=PLAYERS.get(localId);String id=selectedBlock();return phase==Phase.BUILD&&me!=null&&me.alive?stack(id,remaining(me,id)):ItemStack.EMPTY;}
    public static synchronized boolean input(boolean place){
        if(BuildGuess.active())return BuildGuess.input(place);
        if(!active())return false;
        if(phase!=Phase.BUILD||inputCooldown>0)return true;
        Builder me=PLAYERS.get(localId);var mc=Minecraft.getInstance();if(me==null||!me.alive||mc.player==null)return true;
        BlockPos origin=arena.plots().get(me.plot);
        Integer cell=targetCell(origin,me.blocks,place);
        if(cell==null)return true;String block=selectedBlock();if(place&&(block.isBlank()||remaining(me,block)<=0))return true;
        var action=new JsonObject();action.addProperty("round",round);action.addProperty("cell",cell);action.addProperty("place",place);action.addProperty("block",block);
        inputCooldown=3;if(solo||PartyGamesRelayClient.isHost())receiveAction(localId,action);else PartyGamesRelayClient.sendMemoryAction(action);return true;
    }
    // One shared virtual ray picker for Memory Builders and Build & Guess.
    static Integer targetCell(BlockPos origin,Map<Integer,String> blocks,boolean place){
        var mc=Minecraft.getInstance();if(mc.player==null)return null;
        var eye=mc.player.getEyePosition(1f);var ray=mc.player.getLookAngle();double max=6;
        if(mc.hitResult!=null&&mc.hitResult.getType()!=HitResult.Type.MISS)max=Math.min(6,eye.distanceTo(mc.hitResult.getLocation())+.12);
        Integer prev=null,hit=null;
        for(double d=.05;d<=max;d+=.05){Integer n=index(origin,point(eye.add(ray.scale(d))));if(n==null){prev=null;continue;}if(blocks.containsKey(n)){hit=n;break;}prev=n;}
        Integer cell=place?(hit!=null?prev:null):hit;
        if(place&&hit==null&&mc.hitResult instanceof BlockHitResult bh&&bh.getType()==HitResult.Type.BLOCK)cell=index(origin,bh.getBlockPos().relative(bh.getDirection()));
        return cell;
    }
    static synchronized void receiveAction(String actor,JsonObject action){
        if(!active()||phase!=Phase.BUILD||(!solo&&!PartyGamesRelayClient.isHost()))return;
        try{var b=PLAYERS.get(actor);int cell=action.get("cell").getAsInt();if(b==null||!b.alive||action.get("round").getAsInt()!=round||cell<0||cell>=125)return;
            if(action.get("place").getAsBoolean()){String block=action.get("block").getAsString();if(!BLOCKS.contains(block)||remaining(b,block)<=0||b.blocks.containsKey(cell))return;b.blocks.put(cell,block);}
            else b.blocks.remove(cell);publish();
        }catch(RuntimeException ignored){}
    }
    private static JsonObject blocks(Map<Integer,String> b){var j=new JsonObject();b.forEach((k,v)->j.addProperty(""+k,v));return j;}
    private static Map<Integer,String> blocks(JsonObject j){Map<Integer,String> b=new LinkedHashMap<>();for(var e:j.entrySet()){try{int k=Integer.parseInt(e.getKey());String v=e.getValue().getAsString();if(k>=0&&k<125&&BLOCKS.contains(v))b.put(k,v);}catch(RuntimeException ignored){}}return b;}
    private static void publish(){
        if(solo||!PartyGamesRelayClient.isHost())return;
        var j=new JsonObject();j.addProperty("session",session);j.addProperty("sequence",++sequence);j.addProperty("phase",phase.name());j.addProperty("round",round);j.addProperty("ticks",ticks);j.addProperty("winner",winner);
        if(arena!=null)j.add("arena",json(arena));if(phase==Phase.MEMORISE||phase==Phase.RESULT||phase==Phase.FINISHED)j.add("target",blocks(target));
        var p=new JsonObject();palette.forEach(p::addProperty);j.add("palette",p);
        var people=new JsonArray();for(var b:PLAYERS.values()){var v=new JsonObject();v.addProperty("id",b.id);v.addProperty("name",b.name);v.addProperty("plot",b.plot);v.addProperty("alive",b.alive);v.addProperty("score",b.score);v.add("blocks",blocks(b.blocks));people.add(v);}j.add("players",people);
        PartyGamesRelayClient.publishMemorySnapshot(j);
    }
    static synchronized void applySnapshot(JsonObject j){
        if(PartyGamesRelayClient.isHost()||solo&&active())return;
        try{String sid=j.get("session").getAsString();long seq=j.get("sequence").getAsLong();if(sid.equals(lastSession)&&seq<=lastSequence)return;
            Phase next=Phase.valueOf(j.get("phase").getAsString());if(next==Phase.IDLE){clear();lastSession=sid;lastSequence=seq;return;}
            var mc=Minecraft.getInstance();if(mc.level==null||BuildGuess.active()||PartyMinigameState.active()||PartyGamesGameState.active)return;
            Arena a=arena(j.getAsJsonObject("arena"));if(!valid(a))return;
            var roster=new LinkedHashMap<String,Builder>();for(var v:j.getAsJsonArray("players")){var p=v.getAsJsonObject();int n=p.get("plot").getAsInt();if(n<0||n>=4||roster.size()>=4)return;var b=new Builder(p.get("id").getAsString(),p.get("name").getAsString(),n);b.alive=p.get("alive").getAsBoolean();b.score=p.get("score").getAsInt();b.blocks.putAll(blocks(p.getAsJsonObject("blocks")));roster.put(b.id,b);}
            String local=PartyGamesRelayClient.playerId();if(!roster.containsKey(local))return;
            Map<String,Integer> items=new LinkedHashMap<>();for(var e:j.getAsJsonObject("palette").entrySet())if(BLOCKS.contains(e.getKey()))items.put(e.getKey(),Math.max(0,Math.min(125,e.getValue().getAsInt())));
            boolean participated=active()&&sid.equals(lastSession)&&PLAYERS.containsKey(localId);
            arena=a;PLAYERS.clear();PLAYERS.putAll(roster);world=mc.level;localId=local;solo=false;phase=next;round=j.get("round").getAsInt();ticks=Math.max(0,j.get("ticks").getAsInt());winner=j.get("winner").getAsString();palette=items;target=j.has("target")?blocks(j.getAsJsonObject("target")):Map.of();lastSession=sid;lastSequence=seq;
            if(participated&&next==Phase.FINISHED)recordProfileResult(sid);
        }catch(RuntimeException ignored){}
    }
    static synchronized List<BlockPos> floorPlots(){if(!active()&&BuildGuess.visible())return BuildGuess.floorPlots();Arena a=active()?arena:selectedArena();if(a==null||!visible())return List.of();var list=new ArrayList<BlockPos>();list.add(a.reference());list.addAll(a.plots());return List.copyOf(list);}
    static synchronized List<RenderBlock> renderBlocks(){
        if(!active()&&BuildGuess.visible())return BuildGuess.renderBlocks();
        if(!active()||arena==null)return List.of();var list=new ArrayList<RenderBlock>();
        if(phase==Phase.MEMORISE||phase==Phase.RESULT||phase==Phase.FINISHED)target.forEach((k,v)->list.add(new RenderBlock(blockPos(arena.reference(),k),v)));
        for(var b:PLAYERS.values())b.blocks.forEach((k,v)->list.add(new RenderBlock(blockPos(arena.plots().get(b.plot),k),v)));return List.copyOf(list);
    }
    static synchronized void hud(GuiGraphicsExtractor g){
        if(BuildGuess.active()){BuildGuess.hud(g);return;}
        if(!active())return;var mc=Minecraft.getInstance();var me=PLAYERS.get(localId);if(me==null||mc.player==null)return;
        int cx=g.guiWidth()/2,y=g.guiHeight()-28;
        String title=switch(phase){case MEMORISE->"MEMORISE THE BUILD";case BUILD->me.alive?"RECREATE THE BUILD • PLOT "+(me.plot+1):"SPECTATING";case RESULT->"ACCURACY RESULTS";case FINISHED->winner;default->"";};
        boolean minimized=PartyGamesClient.gameScreenMinimized();
        if(minimized){
            g.centeredText(mc.font,Component.literal(title+" • "+((ticks+19)/20)+"s • F8"),cx,7,0xffffcf58);
        }else{
            g.fill(cx-115,6,cx+115,35,0xe81a1930);g.centeredText(mc.font,Component.literal(title),cx,10,0xffffcf58);
            g.centeredText(mc.font,Component.literal("ROUND "+round+" • "+((ticks+19)/20)+"s"),cx,23,0xffffffff);
            int row=47;
            for(var b:PLAYERS.values()){String label=b.name+(phase==Phase.RESULT||phase==Phase.FINISHED?" "+b.score+"%":b.alive?"":" OUT");g.text(mc.font,Component.literal(mc.font.plainSubstrByWidth(label,130)),7,row,b.alive?0xffffffff:0xffff9999);row+=13;}
        }
        if(phase==Phase.BUILD&&me.alive){
            int i=0;var blocks=new ArrayList<>(palette.keySet());
            for(int slot=0;slot<9;slot++){int x=cx-90+slot*20;g.fill(x,y,x+19,y+25,slot==mc.player.getInventory().getSelectedSlot()?0xffffcf58:0xff34304b);g.fill(x+1,y+1,x+18,y+19,0xff19172b);
                if(slot<blocks.size()){String block=blocks.get(slot);int count=remaining(me,block);if(count>0){g.item(stack(block,1),x+1,y+1);g.text(mc.font,Component.literal(""+count),x+8,y+12,0xffffffff);}}
                g.centeredText(mc.font,Component.literal(""+(slot+1)),x+9,y+18,0xffdddddd);
            }
        }
    }
}
