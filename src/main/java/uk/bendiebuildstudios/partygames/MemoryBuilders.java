package uk.bendiebuildstudios.partygames;

import com.google.gson.*;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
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
    private static final int SIZE=MemoryBuildersRules.SIZE, CELLS=MemoryBuildersRules.CELLS, SPACING=16, MAX_TOTAL=17;
    private record Arena(String name,BlockPos reference,List<BlockPos> plots,String warp){
        Arena(String name,BlockPos reference,List<BlockPos> plots){this(name,reference,plots,"");}
    }
    static record RenderBlock(BlockPos pos,String texture){}
    static record OwnPlot(BlockPos corner,int number){}
    static record BotView(UUID uuid,String name,BlockPos foot,float yaw,boolean swinging,boolean alive){}
    static record ChampionView(UUID skin,String name,net.minecraft.world.phys.Vec3 start){}
    static record GuardianFrame(String session,int round,net.minecraft.world.phys.Vec3 home,net.minecraft.world.phys.Vec3 target,int effectPlot,int effectAge,List<RenderBlock> shattered,ChampionView champion,int finaleAge){}
    private record CornerDraft(String name,int plot,BlockPos corner){}
    private static final class Builder {
        final String id,name;final int plot;boolean alive=true;int score;final Map<Integer,String> blocks=new LinkedHashMap<>();
        boolean entered,reportKnown,reportedInside;int outsideTicks,reportAge=1000,disagreement;String eliminated="";
        int eliminationRound;
        final UUID skin;final int difficulty;List<Map.Entry<Integer,String>> plan=List.of();int cursor,footIndex,desiredFoot,swing;float yaw;
        Builder(String id,String name,int plot){this(id,name,plot,null,0);}
        Builder(String id,String name,int plot,UUID skin,int difficulty){this.id=id;this.name=name;this.plot=plot;this.skin=skin;this.difficulty=difficulty;}
        boolean bot(){return skin!=null;}
    }
    private static final Map<String,Arena> MAPS=new LinkedHashMap<>();
    private static final Map<String,Builder> PLAYERS=new LinkedHashMap<>();
    private static final Path SAVE=FabricLoader.getInstance().getConfigDir().resolve("party-memory-builders.json");
    private static boolean loaded,loadError,solo,preview,authority,legacyLayout,legacyBackedUp;
    // An old overlapping arrangement can be repaired one corner at a time in memory;
    // only a fully separated 9-block layout is written to disk.
    private static Arena repairDraft;
    private static String selected="",localId="",session="",lastSession="",winner="",hostId="",menuStatus="",warpedSession="";
    private static boolean localEntered,returnEligible;private static int localOutsideTicks,positionPulse;
    private static String perfectRoundKey="";private static final Set<String> perfectAnnounced=new HashSet<>();
    private static CornerDraft draft;
    private static long sequence,lastSequence;
    private static Phase phase=Phase.IDLE;
    private static Arena arena;
    private static Object world;
    private static int round,ticks,inputCooldown,buildDuration,returnGrace,memoriseCue=7;
    private static Map<Integer,String> target=Map.of();
    private static Map<String,Integer> palette=Map.of();

    public static synchronized boolean active(){return phase!=Phase.IDLE;}
    private static boolean returned(){return !session.isBlank()&&session.equals(warpedSession);}
    public static synchronized boolean controlsActive(){return active()&&!returned();}
    static synchronized boolean visible(){return active()&&!returned()&&Minecraft.getInstance().level==world||!active()&&BuildGuess.visible()||preview&&!active()&&selectedArena()!=null;}
    static synchronized int plotSize(){return !active()&&BuildGuess.visible()?BuildGuessRules.SIZE:SIZE;}
    static synchronized OwnPlot ownPlot(){
        if(!active()||arena==null||returned()||Minecraft.getInstance().level!=world)return null;
        var me=PLAYERS.get(localId);if(me==null||!me.alive||me.plot<0||me.plot>=arena.plots().size())return null;
        return new OwnPlot(arena.plots().get(me.plot),me.plot+1);
    }
    static synchronized boolean referencePlotPresent(){return !active()&&BuildGuess.visible()||(active()?arena:selectedArena())!=null&&(active()?arena:selectedArena()).reference()!=null;}
    private static JsonArray pos(BlockPos p){var a=new JsonArray();a.add(p.getX());a.add(p.getY());a.add(p.getZ());return a;}
    private static BlockPos pos(JsonArray a){
        if(a.size()!=3)throw new IllegalArgumentException("Invalid position");
        int x=a.get(0).getAsInt(),y=a.get(1).getAsInt(),z=a.get(2).getAsInt();
        if(Math.abs((long)x)>29999980||Math.abs((long)z)>29999980||Math.abs((long)y)>2048)throw new IllegalArgumentException("Invalid plot");
        return new BlockPos(x,y,z);
    }
    private static JsonObject json(Arena a){var j=new JsonObject();j.addProperty("name",a.name());j.add("reference",a.reference()==null?JsonNull.INSTANCE:pos(a.reference()));var list=new JsonArray();for(var p:a.plots())list.add(pos(p));j.add("plots",list);j.addProperty("warp",a.warp());return j;}
    private static Arena arena(JsonObject j){
        String name=j.get("name").getAsString();if(!name.matches("[A-Za-z0-9_-]{1,32}"))throw new IllegalArgumentException("Invalid arena name");
        var list=j.getAsJsonArray("plots");var ref=j.has("reference")&&!j.get("reference").isJsonNull()?pos(j.getAsJsonArray("reference")):null;if(list.size()+(ref==null?0:1)>MAX_TOTAL)throw new IllegalArgumentException("Too many plots");
        var p=new ArrayList<BlockPos>();for(var v:list)p.add(pos(v.getAsJsonArray()));
        String configured=j.has("warp")?j.get("warp").getAsString():"";String warp=BuildingArenaRules.warpName(configured);if(!configured.isBlank()&&warp.isEmpty())throw new IllegalArgumentException("Invalid warp name");
        return new Arena(name,ref,List.copyOf(p),warp);
    }
    private static void load(){
        if(loaded)return;loaded=true;
        try{if(Files.exists(SAVE)){var root=JsonParser.parseString(Files.readString(SAVE)).getAsJsonObject();
            int savedSize=root.has("plotSize")?root.get("plotSize").getAsInt():8;
            if(savedSize!=8&&savedSize!=SIZE)throw new IllegalArgumentException("Unsupported saved plot size");
            legacyLayout=savedSize==8;
            Map<String,Arena> read=new LinkedHashMap<>();for(var v:root.getAsJsonArray("maps")){Arena a=arena(v.getAsJsonObject());if(read.putIfAbsent(a.name(),a)!=null)throw new IllegalArgumentException("Duplicate arena");}MAPS.putAll(read);selected=root.has("selected")?root.get("selected").getAsString():"";if(!MAPS.containsKey(selected))selected="";}}
        catch(Exception e){loadError=true;}
        // A legacy file's exact saved lower corners remain untouched. On the next explicit
        // successful save, copy the original 8³ configuration to a unique backup before writing 9³.
        // A formerly touching pair now overlaps; preview the new volume and require repair before playing.
    }
    private static boolean persist(Map<String,Arena> maps,String selection){
        load();if(loadError)return false;
        Path temp=null;try{var root=new JsonObject();root.addProperty("selected",selection);root.addProperty("plotSize",SIZE);var list=new JsonArray();maps.values().forEach(a->list.add(json(a)));root.add("maps",list);Files.createDirectories(SAVE.getParent());
            if(legacyLayout&&!legacyBackedUp&&Files.exists(SAVE)){
                Path backup=Files.createTempFile(SAVE.getParent(),"party-memory-builders-v8-",".backup.json");
                try{Files.copy(SAVE,backup,StandardCopyOption.REPLACE_EXISTING);legacyBackedUp=true;}
                catch(Exception failure){Files.deleteIfExists(backup);throw failure;}
            }
            temp=Files.createTempFile(SAVE.getParent(),"party-memory-builders-",".tmp");Files.writeString(temp,root.toString());
            try{Files.move(temp,SAVE,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}catch(AtomicMoveNotSupportedException e){Files.move(temp,SAVE,StandardCopyOption.REPLACE_EXISTING);}
            MAPS.clear();MAPS.putAll(maps);selected=selection;legacyLayout=false;return true;
        }catch(Exception e){return false;}finally{if(temp!=null)try{Files.deleteIfExists(temp);}catch(Exception ignored){}}
    }
    private static Arena selectedArena(){load();return repairDraft!=null&&repairDraft.name().equals(selected)?repairDraft:MAPS.get(selected);}
    private static List<String> names(){load();return List.copyOf(MAPS.keySet());}
    private static BlockPos plus(BlockPos p,int x,int y,int z){return new BlockPos(p.getX()+x,p.getY()+y,p.getZ()+z);}
    private static Arena layout(String name,BlockPos p){return new Arena(name,p,List.of(plus(p,-SPACING,0,0),plus(p,SPACING,0,0),plus(p,0,0,-SPACING),plus(p,0,0,SPACING)));}
    private static boolean inBounds(BlockPos p){return Math.abs((long)p.getX())<=29999980&&Math.abs((long)p.getZ())<=29999980&&Math.abs((long)p.getY())<=2048;}
    private static String layoutIssue(Arena a){
        if(a==null)return "Select or create an arena first.";
        if(a.plots().size()+(a.reference()==null?0:1)>MAX_TOTAL)return "At most "+MAX_TOTAL+" total plots (one reference and up to 16 competitors).";
        var all=new ArrayList<BlockPos>();var labels=new ArrayList<String>();if(a.reference()!=null){all.add(a.reference());labels.add("Reference");}
        for(int i=0;i<a.plots().size();i++){all.add(a.plots().get(i));labels.add("Plot "+(i+1));}
        if(all.stream().anyMatch(p->!inBounds(p)))return "Plot coordinates are outside the permitted world range.";
        for(int i=0;i<all.size();i++)for(int j=i+1;j<all.size();j++){
            var p=all.get(i);var q=all.get(j);
            if(MemoryBuildersRules.overlap(p.getX(),p.getY(),p.getZ(),q.getX(),q.getY(),q.getZ()))
                return labels.get(i)+" overlaps "+labels.get(j)+" in the new 9×9×9 volume. Move a corner with /amap memorybuilders plot <n> or reference; leave at least 9 blocks between touching lower corners.";
        }
        return "";
    }
    private static Set<String> overlapPairs(Arena a){
        var corners=new ArrayList<BlockPos>();if(a.reference()!=null)corners.add(a.reference());corners.addAll(a.plots());
        var conflicts=new LinkedHashSet<String>();
        for(int i=0;i<corners.size();i++)for(int j=i+1;j<corners.size();j++){
            var p=corners.get(i);var q=corners.get(j);
            if(MemoryBuildersRules.overlap(p.getX(),p.getY(),p.getZ(),q.getX(),q.getY(),q.getZ()))conflicts.add(i+":"+j);
        }
        return conflicts;
    }
    private static String problem(Arena a){
        String issue=layoutIssue(a);if(!issue.isEmpty())return issue;
        if(a.reference()==null)return "Designate a reference with /amap memorybuilders ref <plot number>.";
        if(a.plots().isEmpty())return "Stand at the centre floor cell and use /amap memorybuilders addplot.";
        return "";
    }
    private static boolean valid(Arena a){return problem(a).isEmpty();}
    private static String label(int plot){return plot<0?"New plot":plot==0?"Reference":"Plot "+plot;}
    private static BlockPos feet(){var p=Minecraft.getInstance().player;return p==null?null:new BlockPos(p.blockPosition().getX(),(int)Math.ceil(p.getY()-.01),p.blockPosition().getZ());}
    private static boolean editingBlocked(){return active()||BuildGuess.active();}
    static int create(String name,FabricClientCommandSource source){
        load();var player=Minecraft.getInstance().player;
        if(editingBlocked()||player==null||!name.matches("[A-Za-z0-9_-]{1,32}")||MAPS.containsKey(name))return feedback(source,"Choose a new arena name while no building round is active.",false);
        return saveArena(new Arena(name,null,List.of()),source,"Created empty arena. Stand at the centre of each plot and use addplot (9×9×9); use addplot ref for the reference.");
    }
    private static int saveArena(Arena a,FabricClientCommandSource source,String message){
        if(editingBlocked())return feedback(source,"End the building round before editing.",false);
        String issue=layoutIssue(a);
        if(!issue.isEmpty()){
            Arena previous=selectedArena();
            if(previous!=null&&previous.name().equals(a.name())&&previous.plots().size()==a.plots().size()&&
                    (previous.reference()==null)==(a.reference()==null)&&issue.contains("overlaps ")){
                var old=overlapPairs(previous);var remaining=overlapPairs(a);
                if(!old.isEmpty()&&old.containsAll(remaining)&&remaining.size()<old.size()){
                    repairDraft=a;draft=null;preview=true;
                    return feedback(source,"Repair staged in preview only ("+remaining.size()+" overlaps remain). "+issue+" Use cancelrepair to discard staged changes. Nothing written yet.",true);
                }
            }
            return feedback(source,issue+" Nothing was saved.",false);
        }
        var next=new LinkedHashMap<>(MAPS);next.put(a.name(),a);
        if(!persist(next,a.name()))return feedback(source,"Could not save arena; existing configuration was left untouched.",false);
        repairDraft=null;draft=null;preview=true;return feedback(source,message,true);
    }
    private static BlockPos cornerOf(Arena a,int plot){return plot==0?a.reference():a.plots().get(plot-1);}
    private static boolean validPlot(Arena a,int plot){return a!=null&&plot>=0&&plot<=a.plots().size();}
    private static Arena replaceCorner(Arena a,int plot,BlockPos p){
        var next=new ArrayList<>(a.plots());if(plot>0)next.set(plot-1,p);
        return new Arena(a.name(),plot==0?p:a.reference(),List.copyOf(next),a.warp());
    }
    private static int setCorner(int plot,FabricClientCommandSource source){
        var old=selectedArena();var p=feet();if(!validPlot(old,plot)||p==null)return feedback(source,"Choose an existing player plot or reference first.",false);
        return saveArena(replaceCorner(old,plot,p),source,"Saved "+label(plot)+" 9×9×9 lower corner.");
    }
    /** The selected centre cell or explicit lower northwest corner defines the nine-block cube. */
    private static int addPlot(boolean reference,boolean atCorner,FabricClientCommandSource source){
        var arena=selectedArena();var p=feet();
        if(editingBlocked()||arena==null||p==null)return feedback(source,"Select an arena outside a building round first.",false);
        if(!atCorner)p=plus(p,-MemoryBuildersRules.centerCell(),0,-MemoryBuildersRules.centerCell());
        if(reference){
            if(arena.reference()!=null)return feedback(source,"A reference already exists. Use /amap memorybuilders reference to move it.",false);
            return saveArena(new Arena(arena.name(),p,arena.plots(),arena.warp()),source,atCorner?"Created reference from this northwest corner.":"Created centered 9×9×9 reference.");
        }
        var next=new ArrayList<>(arena.plots());next.add(p);
        return saveArena(new Arena(arena.name(),arena.reference(),List.copyOf(next),arena.warp()),source,"Created player plot "+next.size()+(atCorner?" from this northwest corner.":" centered on your floor cell."));
    }
    private static int pos1(int plot,FabricClientCommandSource s){
        var a=selectedArena();var p=feet();if(editingBlocked()||a==null||p==null||plot>=0&&!validPlot(a,plot))return feedback(s,"Select an arena/plot outside a building round first.",false);
        draft=new CornerDraft(a.name(),plot,p);return feedback(s,label(plot)+" pos1 recorded. Stand at the opposite corner, 8 blocks along X/Z at the same Y (or 8 blocks higher), then use pos2. Or use addplot for automatic sizing.",true);
    }
    private static int pos2(int plot,FabricClientCommandSource s){return pos2(plot,false,s);}
    private static int pos2(int plot,boolean newRef,FabricClientCommandSource s){
        var a=selectedArena();var p=feet();if(editingBlocked()||a==null||p==null||plot>=0&&!validPlot(a,plot))return feedback(s,"Select an arena/plot outside a building round first.",false);
        if(draft==null||!draft.name().equals(a.name())||draft.plot()!=plot)return feedback(s,"Set "+label(plot)+" pos1 first. Nothing changed.",false);
        BlockPos l=draft.corner(),r=p;
        long dx=Math.abs((long)l.getX()-r.getX())+1,dy=Math.abs((long)l.getY()-r.getY())+1,dz=Math.abs((long)l.getZ()-r.getZ())+1;
        if(!MemoryBuildersRules.validSelection(dx,dy,dz))return feedback(s,"Selection is "+dx+"×"+dy+"×"+dz+"; choose a 9×9 footprint on the same level, or a full 9×9×9 cube. Nothing saved.",false);
        BlockPos lower=new BlockPos(Math.min(l.getX(),r.getX()),Math.min(l.getY(),r.getY()),Math.min(l.getZ(),r.getZ()));
        if(plot>=0)return saveArena(replaceCorner(a,plot,lower),s,"Saved "+label(plot)+" using both corners.");
        var next=new ArrayList<>(a.plots());BlockPos ref=a.reference();if(newRef){if(ref!=null)next.add(ref);ref=lower;}else next.add(lower);
        return saveArena(new Arena(a.name(),ref,List.copyOf(next),a.warp()),s,newRef?"Saved new reference plot.":"Added player plot "+next.size()+". Use ref <number> to designate it.");
    }
    private static int moveArena(FabricClientCommandSource s){
        var a=selectedArena();var dest=feet();if(a==null||dest==null||a.reference()==null&&a.plots().isEmpty())return feedback(s,"Add at least one plot first.",false);
        BlockPos origin=a.reference()!=null?a.reference():a.plots().get(0);int dx=dest.getX()-origin.getX(),dy=dest.getY()-origin.getY(),dz=dest.getZ()-origin.getZ();
        var plots=a.plots().stream().map(c->plus(c,dx,dy,dz)).toList();
        return saveArena(new Arena(a.name(),a.reference()==null?null:dest,plots,a.warp()),s,"Moved the entire arena, retaining every relative plot offset.");
    }
    private static int resetLayout(FabricClientCommandSource s){
        var a=selectedArena();if(a==null)return feedback(s,"Select an arena first.",false);
        BlockPos anchor=a.reference()!=null?a.reference():feet();if(anchor==null)return feedback(s,"Stand at a reference corner first.",false);
        if(!a.plots().isEmpty())return feedback(s,"Default layout is only available with no player plots. Existing custom plots are preserved.",false);
        var fresh=layout(a.name(),anchor);return saveArena(new Arena(fresh.name(),fresh.reference(),fresh.plots(),a.warp()),s,"Created four default player plots at 16-block spacing around the reference.");
    }
    private static int removePlot(int number,FabricClientCommandSource s){
        if(editingBlocked())return feedback(s,"End the building round before editing.",false);
        var a=selectedArena();
        if(a==null)return feedback(s,"Select an arena first.",false);
        if(number==0){
            if(a.reference()==null)return feedback(s,"No reference plot is saved.",false);
            return saveArena(new Arena(a.name(),null,a.plots(),a.warp()),s,"Removed reference plot. Other player plots preserved.");
        }
        if(number<1||number>a.plots().size())return feedback(s,"Choose a plot number from /amap memorybuilders list.",false);
        var next=new ArrayList<>(a.plots());next.remove(number-1);
        return saveArena(new Arena(a.name(),a.reference(),List.copyOf(next),a.warp()),s,"Removed player plot "+number+". Remaining plot numbers have been updated.");
    }
    private static int designate(int number,FabricClientCommandSource s){
        var a=selectedArena();if(a==null||number<1||number>a.plots().size())return feedback(s,"Choose an existing player plot number from list.",false);
        var next=new ArrayList<>(a.plots());BlockPos ref=next.remove(number-1);if(a.reference()!=null)next.add(a.reference());
        return saveArena(new Arena(a.name(),ref,List.copyOf(next),a.warp()),s,"Designated plot "+number+" as the reference. Former reference, if any, became the last player plot.");
    }
    private static int listPlots(FabricClientCommandSource s){
        var a=selectedArena();if(a==null)return feedback(s,"Arenas: "+String.join(", ",names())+" • select one with use.",true);
        StringBuilder msg=new StringBuilder("Arenas: "+String.join(", ",names())+" | Selected: "+a.name()+" | Warp: "+(a.warp().isBlank()?"NOT SET (required for multiplayer)":a.warp())+" | Reference: "+(a.reference()==null?"not set":coords(a.reference())));
        for(int i=0;i<a.plots().size();i++)msg.append("\n").append("Plot ").append(i+1).append(": ").append(coords(a.plots().get(i))).append(" • centre ").append(coords(plus(a.plots().get(i),MemoryBuildersRules.centerCell(),0,MemoryBuildersRules.centerCell())));
        msg.append("\n9×9×9 per plot; saved lower corners preserved.");
        String issue=layoutIssue(a);if(!issue.isEmpty())msg.append("\n").append(issue);
        if(repairDraft!=null&&repairDraft.name().equals(a.name()))msg.append("\nRepairs staged, not saved until all overlaps are resolved.");
        return feedback(s,msg.toString(),true);
    }
    private static String coords(BlockPos p){return p.getX()+", "+p.getY()+", "+p.getZ();}
    private static int setWarp(String input,FabricClientCommandSource s){
        if(repairDraft!=null&&repairDraft.name().equals(selected))return feedback(s,"Finish or cancel staged plot repairs before saving the warp.",false);
        var a=selectedArena();String warp=BuildingArenaRules.warpName(input);
        if(a==null||warp.isBlank())return feedback(s,"Select an arena, then use /amap memorybuilders warp <warp-name> (letters/numbers/_/- only).",false);
        if(editingBlocked())return feedback(s,"End the building round before editing.",false);
        var updated=new Arena(a.name(),a.reference(),a.plots(),warp);var next=new LinkedHashMap<>(MAPS);next.put(a.name(),updated);
        if(!persist(next,a.name()))return feedback(s,"Couldn't save warp; existing arena was left untouched.",false);
        return feedback(s,"Saved /warp "+warp+" for "+a.name()+". Eliminated players and the final winner return here.",true);
    }
    private static boolean sendWarp(String command){
        var mc=Minecraft.getInstance();String warp=BuildingArenaRules.warpName(command);
        if(warp.isBlank()||mc.player==null||mc.player.connection==null)return false;
        try{mc.player.connection.sendCommand("warp "+warp);return true;}catch(RuntimeException e){return false;}
    }
    private static int travel(FabricClientCommandSource s){
        var a=selectedArena();if(editingBlocked()||a==null)return feedback(s,"Choose an arena and travel before a building round starts.",false);
        boolean ok=sendWarp(a.warp());return feedback(s,ok?"Travelling to saved arena warp.":"Configure the arena warp first or join the server.",ok);
    }
    private static void maybeReturn(){
        var me=PLAYERS.get(localId);if(!returnEligible||arena==null||me==null||returned()||(me.alive&&phase!=Phase.FINISHED)||arena.warp().isBlank())return;
        // Players eliminated mid-build remain for their result beam. If this round ends the
        // match, everybody still here watches the entire winner finale before returning.
        if(phase==Phase.FINISHED&&ticks>0)return;
        if(!me.alive&&phase!=Phase.FINISHED){
            if(me.eliminationRound==round&&(phase==Phase.MEMORISE||phase==Phase.BUILD))return;
            if(phase==Phase.RESULT){
                if(PLAYERS.values().stream().filter(b->b.alive).count()<=1)return;
                if(me.eliminationRound==round&&!MemoryBuilderShowRules.finished(effectAge(me)))return;
            }
        }
        if(sendWarp(arena.warp()))warpedSession=session;
    }
    private static boolean selectNamed(String name){
        load();if(editingBlocked()||!MAPS.containsKey(name))return false;
        if(repairDraft!=null&&!repairDraft.name().equals(name))repairDraft=null;
        draft=null;return name.equals(selected)||persist(new LinkedHashMap<>(MAPS),name);
    }
    private static String readyMessage(Arena a){String issue=problem(a);if(!issue.isEmpty())return issue;return a.warp().isBlank()?"Plot layout ready for solo. Set warp <name> before multiplayer.":"Ready • /warp "+a.warp();}
    private static int select(String name,FabricClientCommandSource source){boolean ok=selectNamed(name);return feedback(source,ok?"Selected "+name+". "+readyMessage(selectedArena()):"Unknown arena, round active, or configuration unavailable.",ok);}
    private static int delete(String name,FabricClientCommandSource s){
        load();if(editingBlocked()||!MAPS.containsKey(name))return feedback(s,"Unknown arena or a building round is active.",false);
        var next=new LinkedHashMap<>(MAPS);next.remove(name);String pick=selected.equals(name)?"":selected;
        if(!persist(next,pick))return feedback(s,"Couldn't delete arena; existing configuration was left untouched.",false);
        if(repairDraft!=null&&repairDraft.name().equals(name))repairDraft=null;
        draft=null;if(pick.isBlank())preview=false;return feedback(s,"Deleted Memory Builders arena "+name+". Other arena data was not changed.",true);
    }
    private static int feedback(FabricClientCommandSource s,String message,boolean ok){s.sendFeedback(Component.literal((ok?"§a":"§e")+message));return ok?1:0;}
    static int guide(FabricClientCommandSource s){Minecraft.getInstance().execute(()->Minecraft.getInstance().gui.setScreen(new PartyDeveloperTutorialScreen("memorybuilders")));return 1;}
    static LiteralArgumentBuilder<FabricClientCommandSource> commands(){
        return ClientCommands.literal("memorybuilders").executes(c->guide(c.getSource()))
            .then(ClientCommands.literal("guide").executes(c->guide(c.getSource())))
            .then(ClientCommands.literal("create").then(ClientCommands.argument("name",StringArgumentType.word()).executes(c->create(StringArgumentType.getString(c,"name"),c.getSource()))))
            .then(ClientCommands.literal("use").then(ClientCommands.argument("name",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(names(),b)).executes(c->select(StringArgumentType.getString(c,"name"),c.getSource()))))
            .then(ClientCommands.literal("list").executes(c->listPlots(c.getSource())))
            .then(ClientCommands.literal("cancelrepair").executes(c->{repairDraft=null;draft=null;return feedback(c.getSource(),"Unsaved corner repairs discarded; original saved anchors restored.",true);}))
            .then(ClientCommands.literal("removeplot")
                .then(ClientCommands.argument("number",IntegerArgumentType.integer(1,MAX_TOTAL)).executes(c->removePlot(IntegerArgumentType.getInteger(c,"number"),c.getSource())))
                .then(ClientCommands.literal("ref").executes(c->removePlot(0,c.getSource()))))
            .then(ClientCommands.literal("addplot").executes(c->addPlot(false,false,c.getSource()))
                .then(ClientCommands.literal("ref").executes(c->addPlot(true,false,c.getSource())))
                .then(ClientCommands.literal("corner").executes(c->addPlot(false,true,c.getSource())).then(ClientCommands.literal("ref").executes(c->addPlot(true,true,c.getSource())))))
            .then(ClientCommands.literal("pos1").executes(c->pos1(-1,c.getSource())))
            .then(ClientCommands.literal("pos2").executes(c->pos2(-1,c.getSource()))
                .then(ClientCommands.literal("ref").executes(c->pos2(-1,true,c.getSource()))))
            .then(ClientCommands.literal("delete").then(ClientCommands.argument("name",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(names(),b)).executes(c->delete(StringArgumentType.getString(c,"name"),c.getSource()))))
            .then(ClientCommands.literal("move").executes(c->moveArena(c.getSource())))
            .then(ClientCommands.literal("warp").then(ClientCommands.argument("warpName",StringArgumentType.word()).executes(c->setWarp(StringArgumentType.getString(c,"warpName"),c.getSource()))))
            .then(ClientCommands.literal("travel").executes(c->travel(c.getSource())))
            .then(ClientCommands.literal("resetlayout").executes(c->resetLayout(c.getSource())))
            .then(ClientCommands.literal("autolayout").executes(c->resetLayout(c.getSource())))
            .then(ClientCommands.literal("ref").then(ClientCommands.argument("number",IntegerArgumentType.integer(1,MAX_TOTAL)).executes(c->designate(IntegerArgumentType.getInteger(c,"number"),c.getSource()))))
            .then(ClientCommands.literal("reference").executes(c->setCorner(0,c.getSource()))
                .then(ClientCommands.argument("number",IntegerArgumentType.integer(1,MAX_TOTAL)).executes(c->designate(IntegerArgumentType.getInteger(c,"number"),c.getSource())))
                .then(ClientCommands.literal("pos1").executes(c->pos1(0,c.getSource())))
                .then(ClientCommands.literal("pos2").executes(c->pos2(0,c.getSource()))))
            .then(ClientCommands.literal("plot").then(ClientCommands.argument("number",IntegerArgumentType.integer(1,MAX_TOTAL)).executes(c->setCorner(IntegerArgumentType.getInteger(c,"number"),c.getSource()))
                .then(ClientCommands.literal("pos1").executes(c->pos1(IntegerArgumentType.getInteger(c,"number"),c.getSource())))
                .then(ClientCommands.literal("pos2").executes(c->pos2(IntegerArgumentType.getInteger(c,"number"),c.getSource())))))
            .then(ClientCommands.literal("preview").executes(c->{preview=!preview;return feedback(c.getSource(),"Plot preview "+(preview?"on":"off"),true);}))
            .then(ClientCommands.literal("start").executes(c->{String issue=problem(selectedArena());boolean ok=start(false);return feedback(c.getSource(),ok?"Memory Builders started.":issue.isEmpty()?menuStatus:issue,ok);}))
            .then(ClientCommands.literal("test").executes(c->{String issue=problem(selectedArena());boolean ok=start(true);return feedback(c.getSource(),ok?"Solo NPC competition started.":issue.isEmpty()?menuStatus:issue,ok);}))
            .then(ClientCommands.literal("end").executes(c->{if(!canEnd())return PartyGameLeave.hostOnly(c.getSource());stop();return 1;}))
            .then(ClientCommands.literal("leave").executes(c->{stop();return 1;}));
    }
    static void open(){SharedPartyGame.selectForOpen("memorybuilders");Minecraft.getInstance().gui.setScreen(new Menu());}
    private static final class Menu extends Screen{
        private int page;
        Menu(){super(Component.literal("Memory Builders"));}
        @Override protected void init(){
            int x=width/2-108,y=54,perPage=Math.max(1,(height-125)/25);var all=names();int pages=Math.max(1,(all.size()+perPage-1)/perPage);page=Math.min(page,pages-1);
            for(int i=page*perPage;i<Math.min(all.size(),(page+1)*perPage);i++){String name=all.get(i);
                addRenderableWidget(Button.builder(Component.literal((name.equals(selected)?"✓ ":"")+name+" • "+MAPS.get(name).plots().size()+" plots"),b->{if(!selectNamed(name))menuStatus="Couldn't select arena.";else menuStatus=readyMessage(selectedArena());clearWidgets();init();}).bounds(x,y,216,22).build());y+=25;}
            if(pages>1){addRenderableWidget(Button.builder(Component.literal("<"),b->{page=Math.max(0,page-1);clearWidgets();init();}).bounds(x,height-74,30,19).build());addRenderableWidget(Button.builder(Component.literal(">"),b->{page=Math.min(pages-1,page+1);clearWidgets();init();}).bounds(x+186,height-74,30,19).build());}
            addRenderableWidget(Button.builder(Component.literal("SOLO VS NPCs"),b->{if(start(true))onClose();}).bounds(x,height-53,104,22).build());
            addRenderableWidget(Button.builder(Component.literal("START PARTY"),b->{if(start(false))onClose();}).bounds(x+112,height-53,104,22).build());
            addRenderableWidget(Button.builder(Component.literal("BACK"),b->Minecraft.getInstance().gui.setScreen(new PartyGamesMenuScreen())).bounds(x,height-27,216,20).build());
        }
        @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float d){
            g.fill(0,0,width,height,0xff17142a);g.centeredText(font,Component.literal("MEMORY BUILDERS"),width/2,12,0xffffcf58);
            g.centeredText(font,Component.literal("Use /amap memorybuilders guide to set up"),width/2,28,0xffffffff);
            if(!menuStatus.isBlank())g.centeredText(font,Component.literal(font.plainSubstrByWidth(menuStatus,width-10)),width/2,41,0xffff9999);
            super.extractRenderState(g,mx,my,d);
        }
        @Override public boolean isPauseScreen(){return false;}
    }
    static boolean startNamed(String name){load();if(!MAPS.containsKey(name))return false;selected=name;return start(false);}
    private static String currentHost(){return PartyGamesRelayClient.players().stream().filter(p->p.host()).map(p->p.id()).findFirst().orElse("");}
    private static boolean otherGame(){return BuildBattle.active()||BuildGuess.active()||PartyMinigameState.active()||PartyDrawingGames.active()||PartyHangman.active()||PartyFamilyCards.active()||PartyGamesGameState.active&&!PartyGamesGameState.won;}
    static synchronized boolean start(boolean practice){
        var mc=Minecraft.getInstance();Arena a=selectedArena();
        menuStatus=problem(a);if(!menuStatus.isEmpty())return false;
        if(mc.player==null||mc.level==null||active()||otherGame()){menuStatus="Leave your current game first.";return false;}
        solo=practice||!PartyGamesRelayClient.hasPartyMembership()||PartyGamesRelayClient.players().size()<2;
        if(!solo&&!PartyGamesRelayClient.isHost()){menuStatus="Only the party host starts the match.";return false;}
        if(!solo&&a.warp().isBlank()){menuStatus="Set the arena warp with /amap memorybuilders warp <name> before multiplayer.";return false;}
        if(a.plots().size()<2){menuStatus="Create at least two player plots to compete.";return false;}
        if(!solo&&PartyGamesRelayClient.players().size()>a.plots().size()){menuStatus="Too few player plots: add more or reduce the party.";return false;}
        // A solo layout has one plot for the human; fit named NPCs into the
        // remaining slots without deleting any names from the saved practice roster.
        var practiceRoster=solo&&PracticeBots.custom()?PracticeBots.roster().stream().limit(MemoryBuildersRules.practiceBotCapacity(a.plots().size())).toList():List.<PracticeBots.Bot>of();
        authority=true;arena=a;world=mc.level;preview=false;draft=null;PLAYERS.clear();session=UUID.randomUUID().toString();sequence=0;round=1;winner="";localEntered=false;localOutsideTicks=positionPulse=0;returnEligible=true;
        localId=solo?"local:"+mc.player.getUUID():PartyGamesRelayClient.playerId();hostId=solo?localId:currentHost();
        if(solo){
            PLAYERS.put(localId,new Builder(localId,mc.player.getGameProfile().name(),0));
            var skins=new LinkedHashMap<UUID,String>();
            if(mc.getConnection()!=null)for(var info:mc.getConnection().getOnlinePlayers()){var profile=info.getProfile();if(!profile.id().equals(mc.player.getUUID()))skins.putIfAbsent(profile.id(),profile.name());}
            var available=new ArrayList<>(skins.keySet());Collections.shuffle(available);
            int botCount=MemoryBuildersRules.practiceBotCapacity(a.plots().size());
            for(int p=1;p<=botCount;p++){UUID skin=p<=available.size()?available.get(p-1):UUID.nameUUIDFromBytes(("memory-builders-npc-"+p).getBytes(StandardCharsets.UTF_8));
                String name=p<=practiceRoster.size()?practiceRoster.get(p-1).name()+" [Bot]":"MemoryBot"+p;
                PLAYERS.put("bot:"+p,new Builder("bot:"+p,name,p,skin,(p-1)%3));}
        }else{
            var members=new ArrayList<>(PartyGamesRelayClient.players());members.sort(Comparator.comparing(m->!m.id().equals(localId)));
            int p=0;for(var member:members)PLAYERS.put(member.id(),new Builder(member.id(),SharedPartyGame.memberName(member),p++));
        }
        if(!PLAYERS.containsKey(localId)||PLAYERS.size()<2){clear();menuStatus="Need at least two competitors.";return false;}
        if(!solo)SharedPartyGame.noteGame("memorybuilders",a.name());beginRound();menuStatus="";return true;
    }
    private static void phaseSound(Phase p){
        switch(p){case MEMORISE->PartyGamesAudio.playMinecraftSound("block.note_block.chime",1.0f);case BUILD->PartyGamesAudio.playMinecraftSound("block.note_block.pling",1.15f);case RESULT->PartyGamesAudio.playMinecraftSound("entity.experience_orb.pickup",1.0f);case FINISHED->PartyGamesAudio.playMinecraftSound("entity.player.levelup",1.0f);default->{}}
    }
    private static void beginRound(){
        target=MemoryBuildersRules.patternForRound(round,session.hashCode());palette=MemoryBuildersRules.inventory(target);
        for(var b:PLAYERS.values()){
            b.blocks.clear();b.score=0;b.cursor=b.swing=0;b.footIndex=b.desiredFoot=4;b.yaw=180f;b.entered=false;b.outsideTicks=0;b.reportKnown=false;b.reportAge=1000;b.disagreement=0;
            if(b.bot()&&b.alive)b.plan=new ArrayList<>(MemoryBuildersRules.botPlan(target,b.difficulty,Objects.hash(session,round,b.id)).entrySet());else b.plan=List.of();
        }
        localEntered=false;localOutsideTicks=positionPulse=0;phase=Phase.MEMORISE;returnGrace=0;memoriseCue=7;ticks=MemoryBuildersRules.memoryTicks(round);phaseSound(phase);publish();
    }
    private static void finishRound(){
        var alive=PLAYERS.values().stream().filter(b->b.alive).toList();
        for(var b:alive)b.score=MemoryBuildersRules.accuracy(target,b.blocks);
        if(alive.size()>1){
            int min=alive.stream().mapToInt(b->b.score).min().orElse(0),max=alive.stream().mapToInt(b->b.score).max().orElse(0);
            if(max>min){
                // Eliminate exactly one lowest-scoring competitor. Tied low scores are resolved
                // by the host using this round's stable session seed; perfect/all-score ties advance.
                var lowest=alive.stream().filter(b->b.score==min).toList();
                var b=lowest.get(Math.floorMod(Objects.hash(session,round),lowest.size()));
                b.alive=false;b.eliminated="score";b.eliminationRound=round;
            }
        }
        phase=Phase.RESULT;returnGrace=0;ticks=MemoryBuilderShowRules.resultTicks(roundEliminated().size());phaseSound(phase);publish();maybeReturn();
    }
    // Walk the perimeter instead of standing inside virtual blocks. Every step is cosmetic.
    private static int perimeter(){return 4*(SIZE+1);}
    private static int[] footOffset(int idx){
        int edge=SIZE+1,n=Math.floorMod(idx,perimeter());
        if(n<edge)return new int[]{-1+n,-1};
        if(n<2*edge)return new int[]{SIZE,-1+n-edge};
        if(n<3*edge)return new int[]{SIZE-(n-2*edge),SIZE};
        return new int[]{-1,SIZE-(n-3*edge)};
    }
    private static int closestFoot(int cell){
        int x=cell%SIZE,z=(cell/SIZE)%SIZE,best=0;double dist=Double.MAX_VALUE;
        for(int i=0;i<perimeter();i++){int[] p=footOffset(i);double d=(p[0]-x)*(p[0]-x)+(p[1]-z)*(p[1]-z);if(d<dist){dist=d;best=i;}}
        return best;
    }
    private static void botTick(Builder b){
        if(b.swing>0)b.swing--;if(!b.alive||phase!=Phase.BUILD||b.cursor>=b.plan.size())return;
        var next=b.plan.get(b.cursor);int cell=next.getKey();String colour=next.getValue();b.desiredFoot=closestFoot(cell);
        int elapsed=Math.max(0,buildDuration-ticks);
        if(elapsed%3==0&&b.footIndex!=b.desiredFoot){int clockwise=Math.floorMod(b.desiredFoot-b.footIndex,perimeter());b.footIndex=Math.floorMod(b.footIndex+(clockwise<=perimeter()/2?1:-1),perimeter());}
        int[] p=footOffset(b.footIndex);int x=cell%SIZE,z=(cell/SIZE)%SIZE;
        b.yaw=(float)(-Math.atan2(x-p[0],z-p[1])*180/Math.PI);
        int warmup=Math.min(20,Math.max(4,buildDuration/12))+(b.plot%5)*2,work=Math.max(1,buildDuration-warmup-Math.max(12,buildDuration/10));
        int due=Math.min(b.plan.size(),Math.max(0,elapsed-warmup)*b.plan.size()/work);
        for(int add=0;add<2&&b.cursor<due;add++){
            var move=b.plan.get(b.cursor++);int key=move.getKey();String value=move.getValue();
            if(key>=0&&key<CELLS&&BLOCKS.contains(value)&&remaining(b,value)>0&&!b.blocks.containsKey(key)){b.blocks.put(key,value);b.score=MemoryBuildersRules.accuracy(target,b.blocks);b.swing=7;}
        }
    }
    static synchronized List<BotView> bots(){
        if(!active()||arena==null||!solo||returned()||Minecraft.getInstance().level!=world)return List.of();var result=new ArrayList<BotView>();
        for(var b:PLAYERS.values())if(b.bot()){
            int[] p=footOffset(b.footIndex);result.add(new BotView(b.skin,b.name,plus(arena.plots().get(b.plot),p[0],0,p[1]),b.yaw,b.swing>0,b.alive));
        }return List.copyOf(result);
    }
    private static boolean inPlot(Builder b,net.minecraft.world.entity.player.Player player){
        BlockPos corner=arena.plots().get(b.plot);
        return BuildingArenaRules.insideMemoryFlight(player.getX()-corner.getX(),player.getY()-corner.getY(),player.getZ()-corner.getZ(),SIZE);
    }
    private static Boolean observedInside(Builder b){
        var mc=Minecraft.getInstance();if(mc.player==null||mc.level!=world)return null;
        if(b.id.equals(localId))return inPlot(b,mc.player);
        String uuid=PartyGamesRelayClient.players().stream().filter(p->p.id().equals(b.id)).map(p->p.uuid()).findFirst().orElse("");
        if(uuid.isBlank())return null;
        for(var player:mc.level.players())if(player.getUUID().toString().equalsIgnoreCase(uuid))return inPlot(b,player);
        return null; // unloaded remote entity is not proof of leaving
    }
    private static void reportLocal(){
        var me=PLAYERS.get(localId);var mc=Minecraft.getInstance();
        if(phase!=Phase.BUILD||me==null||!me.alive||mc.player==null||mc.level!=world||returned())return;
        boolean inside=inPlot(me,mc.player),wasEntered=localEntered;int before=localOutsideTicks;
        if(inside||me.entered)localEntered=true;
        localOutsideTicks=BuildingArenaRules.memoryOutsideTicks(phase==Phase.BUILD,returnGrace,localEntered,inside,localOutsideTicks);
        boolean transition=wasEntered!=localEntered||(before==0)!=(localOutsideTicks==0);
        if(authority||++positionPulse%5!=0&&!transition)return;
        BlockPos p=arena.plots().get(me.plot);
        var j=new JsonObject();j.addProperty("kind","position");j.addProperty("session",session);j.addProperty("size",SIZE);j.addProperty("round",round);
        j.addProperty("x",Math.max(-64,Math.min(64,mc.player.getX()-p.getX())));
        j.addProperty("y",Math.max(-64,Math.min(64,mc.player.getY()-p.getY())));
        j.addProperty("z",Math.max(-64,Math.min(64,mc.player.getZ()-p.getZ())));
        PartyGamesRelayClient.sendMemoryAction(j);
    }
    private static boolean enforceBoundaries(){
        if(phase!=Phase.BUILD)return false;boolean changed=false;
        for(var b:PLAYERS.values())if(b.alive&&!b.bot()){
            if(b.reportAge<1000)b.reportAge++;
            Boolean inside=observedInside(b);
            // Favor a loaded server entity. If unloaded, validate recent session-relative telemetry instead.
            // Allow a brief disagreement window for interpolation, never let client telemetry permanently overrule observable world position.
            if(!b.id.equals(localId)&&b.reportKnown&&b.reportAge<=15){
                if(inside==null){inside=b.reportedInside;b.disagreement=0;}
                else if(!inside&&b.reportedInside){b.disagreement=Math.min(10,b.disagreement+1);if(b.disagreement<=4)inside=true;}
                else b.disagreement=0;
            }else b.disagreement=0;
            boolean wasEntered=b.entered;int before=b.outsideTicks;
            if(Boolean.TRUE.equals(inside))b.entered=true;
            b.outsideTicks=BuildingArenaRules.memoryOutsideTicks(true,returnGrace,b.entered,inside,b.outsideTicks);
            if(b.entered!=wasEntered||(before==0)!=(b.outsideTicks==0))changed=true;
            if(b.outsideTicks>=BuildingArenaRules.RETURN_TICKS){
                b.alive=false;b.score=MemoryBuildersRules.accuracy(target,b.blocks);b.eliminated="boundary";b.eliminationRound=round;changed=true;
            }
        }return changed;
    }
    private static void announcePerfect(){
        if(phase!=Phase.BUILD)return;
        String key=session+":"+round;
        if(!key.equals(perfectRoundKey)){perfectRoundKey=key;perfectAnnounced.clear();}
        var mc=Minecraft.getInstance();if(mc.player==null)return;
        for(var b:PLAYERS.values())if(b.alive&&b.score==100&&perfectAnnounced.add(b.id)){
            mc.player.sendSystemMessage(Component.literal("§a"+b.name+" — 100% PERFECT!"));
            if(b.id.equals(localId))PartyGamesAudio.playMinecraftSound("entity.player.levelup",1.1f);
        }
    }
    private static void memoriseCountdown(){
        if(phase!=Phase.MEMORISE||ticks<=0||ticks>MemoryBuildersRules.MEMORY_COUNTDOWN_TICKS)return;
        int second=(ticks+19)/20;if(second>=memoriseCue)return;memoriseCue=second;
        PartyGamesAudio.playMinecraftSound("block.note_block.pling",second==1?1.35f:1.0f);
    }
    public static synchronized void tick(){
        if(!active())return;var mc=Minecraft.getInstance();
        if((mc.level==null||mc.level!=world)&&!returned()||!solo&&(!PartyGamesRelayClient.hasPartyMembership()||!hostId.equals(currentHost()))){lastSession=session;lastSequence=Long.MAX_VALUE;clear();return;}
        if(inputCooldown>0)inputCooldown--;
        reportLocal();announcePerfect();
        if(!authority){if(returnGrace>0)returnGrace--;if(ticks>0)ticks--;memoriseCountdown();MemoryBuilderShow.tick(guardianView());maybeReturn();return;}
        boolean changed=false;
        if(!solo)for(var b:PLAYERS.values())if(b.alive&&PartyGamesRelayClient.players().stream().noneMatch(p->p.id().equals(b.id))){b.alive=false;b.eliminated="disconnect";b.eliminationRound=(phase==Phase.MEMORISE||phase==Phase.BUILD)?round:0;changed=true;}
        if(phase==Phase.BUILD&&returnGrace>0){returnGrace--;if(returnGrace%20==0)changed=true;}
        if(ticks>0)ticks--;memoriseCountdown();if(solo&&phase==Phase.BUILD)for(var b:PLAYERS.values())if(b.bot())botTick(b);
        if(enforceBoundaries())changed=true;
        if(changed||ticks%20==0||ticks%5==0&&PLAYERS.values().stream().anyMatch(b->b.alive&&b.outsideTicks>0))publish();
        MemoryBuilderShow.tick(guardianView());maybeReturn();
        if(phase==Phase.BUILD&&(PLAYERS.values().stream().filter(b->b.alive).count()<=1||PLAYERS.values().stream().filter(b->b.alive).allMatch(b->b.score==100))){finishRound();return;}
        if(ticks>0)return;
        switch(phase){
            case MEMORISE->{phase=Phase.BUILD;returnGrace=BuildingArenaRules.MEMORY_RETURN_GRACE_TICKS;ticks=buildDuration=MemoryBuildersRules.buildTicks(round);phaseSound(phase);publish();}
            case BUILD->finishRound();
            case RESULT->{var remain=PLAYERS.values().stream().filter(b->b.alive).toList();if(remain.size()<=1){winner=remain.isEmpty()?"DRAW":remain.get(0).name+" WINS!";phase=Phase.FINISHED;ticks=MemoryBuilderShowRules.FINALE;phaseSound(phase);recordProfileResult(session);publish();maybeReturn();}else{round++;beginRound();}}
            case FINISHED->stop();
            default->{}
        }
    }
    private static void recordProfileResult(String sid){
        if(solo||sid.isBlank()||PLAYERS.size()<2||!PLAYERS.containsKey(localId))return;
        var survivors=PLAYERS.values().stream().filter(b->b.alive).toList();
        if(survivors.size()<=1)PartyProfileStats.record("MEMORY_BUILDERS",sid,survivors.size()==1&&survivors.get(0).id.equals(localId),0);
    }
    private static void clear(){MemoryBuilderShow.reset();phase=Phase.IDLE;arena=null;world=null;PLAYERS.clear();target=Map.of();palette=Map.of();ticks=returnGrace=0;preview=false;authority=false;solo=false;inputCooldown=0;localEntered=false;localOutsideTicks=positionPulse=0;returnEligible=false;}
    static synchronized boolean canEnd(){return !active()||authority;}
    static synchronized void stop(){if(!active())return;if(authority){phase=Phase.IDLE;publish();}lastSession=session;lastSequence=Long.MAX_VALUE;clear();}
    private static Integer index(BlockPos anchor,BlockPos p,int size){
        int x=p.getX()-anchor.getX(),y=p.getY()-anchor.getY(),z=p.getZ()-anchor.getZ();
        return x>=0&&x<size&&y>=0&&y<size&&z>=0&&z<size?y*size*size+z*size+x:null;
    }
    // Keep the shared virtual building APIs on the independent Build & Guess volume.
    static BlockPos blockPos(BlockPos anchor,int n){return blockPos(anchor,n,BuildGuessRules.SIZE);}
    private static BlockPos blockPos(BlockPos anchor,int n,int size){return plus(anchor,n%size,n/(size*size),(n/size)%size);}
    private static BlockPos point(net.minecraft.world.phys.Vec3 p){return new BlockPos((int)Math.floor(p.x),(int)Math.floor(p.y),(int)Math.floor(p.z));}
    private static String selectedBlock(){var mc=Minecraft.getInstance();if(mc.player==null)return "";int slot=mc.player.getInventory().getSelectedSlot();return new ArrayList<>(palette.keySet()).stream().skip(slot).findFirst().orElse("");}
    private static int remaining(Builder b,String block){return palette.getOrDefault(block,0)-(int)b.blocks.values().stream().filter(block::equals).count();}
    static ItemStack stack(String block,int count){
        if(count<=0||!BLOCKS.contains(block))return ItemStack.EMPTY;
        var item=BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath("minecraft",block));return item==null?ItemStack.EMPTY:new ItemStack(item,Math.min(64,count));
    }
    public static synchronized ItemStack heldStack(){if(BuildGuess.active())return BuildGuess.heldStack();if(!controlsActive())return null;Builder me=PLAYERS.get(localId);String id=selectedBlock();return phase==Phase.BUILD&&me!=null&&me.alive?stack(id,remaining(me,id)):ItemStack.EMPTY;}
    public static synchronized boolean input(boolean place){
        if(BuildGuess.active())return BuildGuess.input(place);if(!controlsActive())return false;
        if(phase!=Phase.BUILD||inputCooldown>0)return true;
        Builder me=PLAYERS.get(localId);var mc=Minecraft.getInstance();if(me==null||!me.alive||mc.player==null||mc.level!=world||!inPlot(me,mc.player))return true;
        BlockPos origin=arena.plots().get(me.plot);
        Integer cell=targetCell(origin,me.blocks,place,SIZE);if(cell==null)return true;
        String block=selectedBlock();if(place&&(block.isBlank()||remaining(me,block)<=0||me.blocks.containsKey(cell))||!place&&!me.blocks.containsKey(cell))return true;
        var action=new JsonObject();action.addProperty("session",session);action.addProperty("size",SIZE);action.addProperty("round",round);action.addProperty("cell",cell);action.addProperty("place",place);action.addProperty("block",block);
        inputCooldown=3;
        PartyGamesAudio.playMinecraftSound(place?"block.wool.place":"block.wool.break",1.0f);
        mc.player.swing(net.minecraft.world.InteractionHand.MAIN_HAND,false);
        if(authority)receiveAction(localId,action);else PartyGamesRelayClient.sendMemoryAction(action);return true;
    }
    static Integer targetCell(BlockPos origin,Map<Integer,String> blocks,boolean place){return targetCell(origin,blocks,place,BuildGuessRules.SIZE);}
    // One shared virtual ray picker with explicit independent plot size. No server blocks are placed or removed.
    private static Integer targetCell(BlockPos origin,Map<Integer,String> blocks,boolean place,int size){
        var mc=Minecraft.getInstance();if(mc.player==null)return null;
        var eye=mc.player.getEyePosition(1f);var ray=mc.player.getLookAngle();double max=6;
        if(mc.hitResult!=null&&mc.hitResult.getType()!=HitResult.Type.MISS)max=Math.min(6,eye.distanceTo(mc.hitResult.getLocation())+.12);
        Integer prev=null,hit=null;
        for(double d=.05;d<=max;d+=.05){Integer n=index(origin,point(eye.add(ray.scale(d))),size);if(n==null){prev=null;continue;}if(blocks.containsKey(n)){hit=n;break;}prev=n;}
        Integer cell=place?(hit!=null?prev:null):hit;
        if(place&&hit==null&&mc.hitResult instanceof BlockHitResult bh&&bh.getType()==HitResult.Type.BLOCK)cell=index(origin,bh.getBlockPos().relative(bh.getDirection()),size);
        // Memory Builders has its own virtual floor. The first block can rest on it even without a real slab or block under the cursor.
        if(place&&hit==null&&cell==null&&size==SIZE&&ray.y<-.0001){double d=(origin.getY()-eye.y)/ray.y;if(d>=0&&d<=max){var q=eye.add(ray.scale(d));cell=index(origin,new BlockPos((int)Math.floor(q.x),origin.getY(),(int)Math.floor(q.z)),size);}}
        return cell;
    }
    static synchronized void receiveAction(String actor,JsonObject action){
        if(!active()||!authority||phase!=Phase.BUILD||(!solo&&!PartyGamesRelayClient.isHost()))return;
        try{var b=PLAYERS.get(actor);if(b==null||b.bot()||!b.alive||!session.equals(action.get("session").getAsString())||action.get("size").getAsInt()!=SIZE||action.get("round").getAsInt()!=round)return;
            if(action.has("kind")&&"position".equals(action.get("kind").getAsString())){
                if(actor.equals(localId))return;double x=action.get("x").getAsDouble(),y=action.get("y").getAsDouble(),z=action.get("z").getAsDouble();
                if(!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(z)||Math.abs(x)>64||Math.abs(y)>64||Math.abs(z)>64)return;
                b.reportKnown=true;b.reportedInside=BuildingArenaRules.insideMemoryFlight(x,y,z,SIZE);b.reportAge=0;return;
            }
            Boolean inside=observedInside(b);if(!Boolean.TRUE.equals(inside)&&!(inside==null&&b.reportKnown&&b.reportAge<=15&&b.reportedInside))return;
            int cell=action.get("cell").getAsInt();if(cell<0||cell>=CELLS)return;
            if(action.get("place").getAsBoolean()){String block=action.get("block").getAsString();if(!BLOCKS.contains(block)||remaining(b,block)<=0||b.blocks.containsKey(cell))return;b.blocks.put(cell,block);}
            else if(b.blocks.remove(cell)==null)return;b.score=MemoryBuildersRules.accuracy(target,b.blocks);publish();
        }catch(RuntimeException ignored){}
    }
    private static final List<String> CODEBOOK=List.of("red_wool","brown_wool","green_wool","lime_wool","yellow_wool","pink_wool","white_wool","blue_wool","black_wool");
    // 729 one-byte cell codes per 9³ plot keeps all 16 competitors below the relay's 64-KiB event ceiling.
    private static String encodeBlocks(Map<Integer,String> blocks){
        char[] data=new char[CELLS];Arrays.fill(data,'0');blocks.forEach((i,v)->{int n=CODEBOOK.indexOf(v);if(i>=0&&i<CELLS&&n>=0)data[i]=(char)('1'+n);});return new String(data);
    }
    private static Map<Integer,String> decodeBlocks(String data){
        if(data.length()!=CELLS)throw new IllegalArgumentException("Invalid 9³ board");Map<Integer,String> blocks=new LinkedHashMap<>();
        for(int i=0;i<data.length();i++){int n=data.charAt(i)-'0';if(n<0||n>CODEBOOK.size())throw new IllegalArgumentException("Invalid palette code");if(n>0)blocks.put(i,CODEBOOK.get(n-1));}return blocks;
    }
    private static void publish(){
        if(solo||!authority||!PartyGamesRelayClient.isHost())return;
        var j=new JsonObject();j.addProperty("session",session);j.addProperty("sequence",++sequence);j.addProperty("size",SIZE);j.addProperty("phase",phase.name());j.addProperty("round",round);j.addProperty("ticks",ticks);j.addProperty("returnGrace",returnGrace);j.addProperty("winner",winner);
        if(arena!=null)j.add("arena",json(arena));if(phase==Phase.MEMORISE||phase==Phase.RESULT||phase==Phase.FINISHED)j.addProperty("target",encodeBlocks(target));
        var p=new JsonObject();palette.forEach(p::addProperty);j.add("palette",p);
        var people=new JsonArray();for(var b:PLAYERS.values()){var v=new JsonObject();v.addProperty("id",b.id);v.addProperty("name",b.name);v.addProperty("plot",b.plot);v.addProperty("alive",b.alive);v.addProperty("score",b.score);v.addProperty("entered",b.entered);v.addProperty("outsideTicks",b.outsideTicks);v.addProperty("eliminated",b.eliminated);v.addProperty("eliminationRound",b.eliminationRound);v.addProperty("blocks",encodeBlocks(b.blocks));people.add(v);}j.add("players",people);
        PartyGamesRelayClient.publishMemorySnapshot(j);
    }
    static synchronized void applySnapshot(JsonObject j){
        if(authority||PartyGamesRelayClient.isHost())return;
        try{String sid=j.get("session").getAsString();long seq=j.get("sequence").getAsLong();
            if(!sid.matches("[A-Za-z0-9-]{1,64}")||seq<0||j.get("size").getAsInt()!=SIZE||sid.equals(lastSession)&&seq<=lastSequence||active()&&!sid.equals(session))return;
            Phase next=Phase.valueOf(j.get("phase").getAsString());if(next==Phase.IDLE){if(sid.equals(session)){
                if(phase==Phase.FINISHED&&j.has("ticks")&&j.get("ticks").getAsInt()<=0){ticks=0;maybeReturn();}
                clear();
            }lastSession=sid;lastSequence=seq;return;}
            var mc=Minecraft.getInstance();if(mc.level==null||otherGame())return;
            Arena a=arena(j.getAsJsonObject("arena"));if(!valid(a)||a.warp().isBlank()||active()&&arena!=null&&!arena.equals(a))return;
            var roster=new LinkedHashMap<String,Builder>();var used=new HashSet<Integer>();
            for(var v:j.getAsJsonArray("players")){
                var p=v.getAsJsonObject();int n=p.get("plot").getAsInt();String id=p.get("id").getAsString(),name=p.get("name").getAsString();
                if(n<0||n>=a.plots().size()||!used.add(n)||roster.size()>=a.plots().size()||id.length()>80||name.length()>64||roster.containsKey(id))return;
                var b=new Builder(id,name,n);b.alive=p.get("alive").getAsBoolean();b.score=Math.max(0,Math.min(100,p.get("score").getAsInt()));b.entered=p.has("entered")&&p.get("entered").getAsBoolean();b.outsideTicks=p.has("outsideTicks")?Math.max(0,Math.min(BuildingArenaRules.RETURN_TICKS,p.get("outsideTicks").getAsInt())):0;b.eliminated=p.has("eliminated")?p.get("eliminated").getAsString():"";if(!Set.of("","score","boundary","disconnect").contains(b.eliminated))return;b.eliminationRound=p.has("eliminationRound")?Math.max(0,Math.min(10000,p.get("eliminationRound").getAsInt())):0;b.blocks.putAll(decodeBlocks(p.get("blocks").getAsString()));roster.put(b.id,b);
            }
            String local=PartyGamesRelayClient.playerId();if(!roster.containsKey(local))return;
            Map<String,Integer> items=new LinkedHashMap<>();for(var e:j.getAsJsonObject("palette").entrySet())if(BLOCKS.contains(e.getKey()))items.put(e.getKey(),Math.max(0,Math.min(CELLS,e.getValue().getAsInt())));
            int nextRound=j.get("round").getAsInt();if(nextRound<1||nextRound>10000)return;
            boolean participated=active()&&sid.equals(lastSession)&&PLAYERS.containsKey(localId),changed=!participated||phase!=next||round!=nextRound;
            Map<Integer,String> nextTarget=j.has("target")?decodeBlocks(j.get("target").getAsString()):Map.of();
            String nextWinner=j.get("winner").getAsString();if(nextWinner.length()>100)return;
            if(!participated){world=mc.level;returnEligible=(next==Phase.MEMORISE||next==Phase.BUILD)&&roster.get(local).alive;}if(changed){localEntered=false;localOutsideTicks=positionPulse=0;memoriseCue=7;}arena=a;PLAYERS.clear();PLAYERS.putAll(roster);localId=local;session=sid;hostId=currentHost();solo=false;authority=false;phase=next;round=nextRound;ticks=Math.max(0,Math.min(2400,j.get("ticks").getAsInt()));returnGrace=next==Phase.BUILD&&j.has("returnGrace")?Math.max(0,Math.min(BuildingArenaRules.MEMORY_RETURN_GRACE_TICKS,j.get("returnGrace").getAsInt())):0;winner=nextWinner;palette=items;target=nextTarget;lastSession=sid;lastSequence=seq;
            if(changed&&!returned())phaseSound(next);if(participated&&next==Phase.FINISHED)recordProfileResult(sid);maybeReturn();
        }catch(RuntimeException ignored){}
    }
    static synchronized List<BlockPos> floorPlots(){if(!active()&&BuildGuess.visible())return BuildGuess.floorPlots();Arena a=active()?arena:selectedArena();if(a==null||!visible())return List.of();var list=new ArrayList<BlockPos>();if(a.reference()!=null)list.add(a.reference());list.addAll(a.plots());return List.copyOf(list);}
    private static List<Builder> roundEliminated(){
        return PLAYERS.values().stream().filter(b->!b.alive&&b.eliminationRound==round).sorted(Comparator.comparingInt(b->b.plot)).toList();
    }
    private static int effectAge(Builder builder){
        var out=roundEliminated();int index=out.indexOf(builder);
        return index<0?Integer.MIN_VALUE:MemoryBuilderShowRules.effectAge(ticks,out.size(),index);
    }
    private static net.minecraft.world.phys.Vec3 plotMiddle(BlockPos p,double height){
        return new net.minecraft.world.phys.Vec3(p.getX()+SIZE*.5,p.getY()+height,p.getZ()+SIZE*.5);
    }
    private static UUID championSkin(Builder b){
        if(b.skin!=null)return b.skin;
        var mc=Minecraft.getInstance();
        if(b.id.equals(localId)&&mc.player!=null)return mc.player.getUUID();
        for(var member:PartyGamesRelayClient.players())if(member.id().equals(b.id))try{return UUID.fromString(member.uuid());}catch(RuntimeException ignored){}
        if(mc.getConnection()!=null)for(var player:mc.getConnection().getOnlinePlayers())if(player.getProfile().name().equalsIgnoreCase(b.name))return player.getProfile().id();
        return UUID.nameUUIDFromBytes(("OfflinePlayer:"+b.name).getBytes(StandardCharsets.UTF_8));
    }
    static synchronized GuardianFrame guardianView(){
        if(!active()||arena==null||arena.reference()==null||returned()||Minecraft.getInstance().level!=world)return null;
        var home=plotMiddle(arena.reference(),SIZE+2.5);
        if(phase==Phase.RESULT){
            var out=roundEliminated();
            for(int i=0;i<out.size();i++){
                int age=MemoryBuilderShowRules.effectAge(ticks,out.size(),i);
                if(!MemoryBuilderShowRules.showing(age))continue;
                var b=out.get(i);BlockPos plot=arena.plots().get(b.plot);var aim=plotMiddle(plot,2);
                var flying=new ArrayList<RenderBlock>();
                if(MemoryBuilderShowRules.destroyed(age))b.blocks.forEach((k,v)->flying.add(new RenderBlock(blockPos(plot,k,SIZE),v)));
                return new GuardianFrame(session,round,home,aim,b.plot,age,List.copyOf(flying),null,-1);
            }
        }
        if(phase==Phase.FINISHED){
            var survivors=PLAYERS.values().stream().filter(b->b.alive).toList();
            if(survivors.size()==1){
                var b=survivors.get(0);var champ=new ChampionView(championSkin(b),b.name,plotMiddle(arena.plots().get(b.plot),1));
                return new GuardianFrame(session,round,home,null,-1,-1,List.of(),champ,Math.max(0,MemoryBuilderShowRules.FINALE-ticks));
            }
        }
        return new GuardianFrame(session,round,home,null,-1,-1,List.of(),null,-1);
    }
    static synchronized List<RenderBlock> renderBlocks(){
        if(!active()&&BuildGuess.visible())return BuildGuess.renderBlocks();
        if(!active()){
            var selected=preview?selectedArena():null;if(selected==null||selected.reference()==null||Minecraft.getInstance().level==null)return List.of();
            var decoration=new ArrayList<RenderBlock>();MemoryBuildersRules.MONUMENT.forEach((k,v)->decoration.add(new RenderBlock(blockPos(selected.reference(),k,SIZE),v)));return List.copyOf(decoration);
        }
        if(arena==null||returned()||Minecraft.getInstance().level!=world)return List.of();var list=new ArrayList<RenderBlock>();
        if(arena.reference()!=null)MemoryBuildersRules.MONUMENT.forEach((k,v)->list.add(new RenderBlock(blockPos(arena.reference(),k,SIZE),v)));
        if(phase==Phase.MEMORISE){
            // Every client inspects the exact reference on their own assigned
            // plot; there is no reason to crowd the old central model.
            var me=PLAYERS.get(localId);
            if(me!=null&&me.alive){BlockPos own=arena.plots().get(me.plot);target.forEach((k,v)->list.add(new RenderBlock(blockPos(own,k,SIZE),v)));}
            return List.copyOf(list);
        }
        for(var b:PLAYERS.values()){
            if(!b.alive&&(phase==Phase.FINISHED||phase==Phase.RESULT&&b.eliminationRound==round&&MemoryBuilderShowRules.destroyed(effectAge(b))))continue;
            b.blocks.forEach((k,v)->list.add(new RenderBlock(blockPos(arena.plots().get(b.plot),k,SIZE),v)));
        }
        return List.copyOf(list);
    }
    static synchronized void hud(GuiGraphicsExtractor g){
        if(BuildGuess.active()){BuildGuess.hud(g);return;}
        if(!active())return;var mc=Minecraft.getInstance();var me=PLAYERS.get(localId);if(me==null||mc.player==null)return;
        int cx=g.guiWidth()/2,y=g.guiHeight()-28;
        String model=MemoryBuildersRules.patternNameForRound(round,session.hashCode()).toUpperCase(Locale.ROOT);
        int displayedTicks=ticks;
        String title=switch(phase){case MEMORISE->me.alive?(ticks>MemoryBuildersRules.MEMORY_COUNTDOWN_TICKS?"MEMORISE "+model:"MEMORISE • PLOT "+(me.plot+1)):"SPECTATING";case BUILD->me.alive?"YOUR PLOT "+(me.plot+1)+" • RECREATE THE MODEL":"SPECTATING";case RESULT->"ACCURACY • "+model;case FINISHED->winner;default->"";};
        boolean minimized=PartyGamesClient.gameScreenMinimized();
        if(minimized){
            g.centeredText(mc.font,Component.literal(mc.font.plainSubstrByWidth(title+" • "+((displayedTicks+19)/20)+"s • F8",g.guiWidth()-8)),cx,7,0xffffcf58);
        }else{
            int panelWidth=Math.min(320,g.guiWidth()-12);g.fill(cx-panelWidth/2,6,cx+panelWidth/2,35,0xe81a1930);
            g.centeredText(mc.font,Component.literal(mc.font.plainSubstrByWidth(title,panelWidth-8)),cx,10,0xffffcf58);
            g.centeredText(mc.font,Component.literal("ROUND "+round+" • "+((displayedTicks+19)/20)+"s"),cx,23,0xffffffff);
            int row=47,count=0,limit=Math.max(1,(g.guiHeight()-96)/13);
            for(var b:PLAYERS.values()){
                if(count>=limit)break;String label=b.name+(b.bot()?" [NPC]":"")+(phase==Phase.RESULT||phase==Phase.FINISHED?" "+b.score+"%":b.alive?(b.score==100?" • 100%":""):" OUT");
                g.text(mc.font,Component.literal(mc.font.plainSubstrByWidth(label,130)),7,row,b.alive?0xffffffff:0xffff9999);row+=13;count++;
            }
            if(count<PLAYERS.size())g.text(mc.font,Component.literal("+"+(PLAYERS.size()-count)+" competitors"),7,row,0xffdddddd);
        }
        if(returned()){
            g.fill(cx-94,42,cx+94,65,0xdd291e2c);
            String note=phase==Phase.FINISHED?"MATCH COMPLETE • RETURNED":me.eliminated.equals("boundary")?"OUT OF PLOT • ELIMINATED":"ELIMINATED • RETURNED";
            g.centeredText(mc.font,Component.literal(note),cx,49,0xffff9999);return;
        }
        if(phase==Phase.MEMORISE&&me.alive){
            g.centeredText(mc.font,Component.literal("Inspect your own model from any angle"),cx,minimized?19:39,0xff60e3ff);
            if(ticks<=MemoryBuildersRules.MEMORY_COUNTDOWN_TICKS&&ticks>0){
                int top=Math.max(44,g.guiHeight()/3-15);g.fill(cx-18,top,cx+18,top+22,0xd91b2430);
                g.centeredText(mc.font,Component.literal(""+((ticks+19)/20)),cx,top+7,0xffffdf55);
            }
        }
        if((phase==Phase.MEMORISE||phase==Phase.BUILD)&&me.alive&&mc.level==world&&!inPlot(me,mc.player)){
            BlockPos corner=arena.plots().get(me.plot);
            double dx=corner.getX()+SIZE/2.0-mc.player.getX(),dz=corner.getZ()+SIZE/2.0-mc.player.getZ();
            double degrees=Math.toDegrees(Math.atan2(-dx,dz))-mc.player.getYRot();
            int bearing=Math.floorMod((int)Math.round(degrees/45),8);
            String hint="↑↗→↘↓↙←↖".charAt(bearing)+" YOUR PLOT "+(me.plot+1)+" • "+(int)Math.ceil(Math.hypot(dx,dz))+"m";
            g.centeredText(mc.font,Component.literal(hint),cx,phase==Phase.MEMORISE?(minimized?30:50):(minimized?19:39),0xff60e3ff);
        }
        if(phase==Phase.BUILD&&returnGrace>0&&me.alive&&mc.level==world&&!inPlot(me,mc.player)){
            int top=Math.max(43,g.guiHeight()/2-48),half=Math.min(112,(g.guiWidth()-10)/2);
            g.fill(cx-half,top,cx+half,top+35,0xee25485c);
            g.centeredText(mc.font,Component.literal("RETURN TO YOUR PLOT"),cx,top+6,0xffffffff);
            g.centeredText(mc.font,Component.literal("RETURN GRACE "+((returnGrace+19)/20)+"s"),cx,top+21,0xffffdc68);
        }
        if(phase==Phase.BUILD&&returnGrace==0&&me.alive&&mc.level==world&&!inPlot(me,mc.player)){
            int outside=Math.max(localOutsideTicks,me.outsideTicks);
            if((localEntered||me.entered)&&outside>0){
                int left=BuildingArenaRules.secondsLeft(outside),top=Math.max(43,g.guiHeight()/2-48),half=Math.min(112,(g.guiWidth()-10)/2);
                g.fill(cx-half,top,cx+half,top+35,0xee9d2430);
                g.centeredText(mc.font,Component.literal("RETURN TO YOUR PLOT!"),cx,top+6,0xffffffff);
                g.centeredText(mc.font,Component.literal(left>0?"ELIMINATED IN "+left+"s":"RETURN NOW!"),cx,top+21,0xffffdc68);
            }
        }
        if(phase==Phase.BUILD&&me.alive){
            if(me.score==100)g.centeredText(mc.font,Component.literal("100% • PERFECT!"),cx,Math.max(45,y-19),0xff55ff66);
            var blocks=new ArrayList<>(palette.keySet());
            for(int slot=0;slot<9;slot++){int x=cx-90+slot*20;g.fill(x,y,x+19,y+25,slot==mc.player.getInventory().getSelectedSlot()?0xffffcf58:0xff34304b);g.fill(x+1,y+1,x+18,y+19,0xff19172b);
                if(slot<blocks.size()){String block=blocks.get(slot);int count=remaining(me,block);if(count>0){g.item(stack(block,1),x+1,y+1);g.text(mc.font,Component.literal(""+count),x+8,y+12,0xffffffff);}}
                g.centeredText(mc.font,Component.literal(""+(slot+1)),x+9,y+18,0xffdddddd);
            }
        }
    }
}
