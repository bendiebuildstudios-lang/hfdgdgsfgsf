package uk.bendiebuildstudios.partygames;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.BlockHitResult;

/** Client-only map layout editor. It never places, breaks, or changes server blocks. */
public final class PartyMapEditor {
 public enum Mode { PAINT, ERASE }
 public record Point(int x,int y,int z) {}
 /** Exact held stack and face placement; old task entries have no model. */
 public record TaskModel(String stack,String itemId,float yaw,float x,float y,float z) {
  public static final TaskModel NONE=new TaskModel("","",0,0,0,0);
  public boolean custom(){return !stack.isBlank()&&!itemId.isBlank();}
  public JsonObject json(){JsonObject out=new JsonObject();out.addProperty("stack",stack);out.addProperty("itemId",itemId);out.addProperty("yaw",yaw);out.addProperty("x",x);out.addProperty("y",y);out.addProperty("z",z);return out;}
  public static TaskModel read(com.google.gson.JsonElement value){
   try{JsonObject o=value.getAsJsonObject();return new TaskModel(o.get("stack").getAsString(),o.get("itemId").getAsString(),o.get("yaw").getAsFloat(),o.get("x").getAsFloat(),o.get("y").getAsFloat(),o.get("z").getAsFloat());}
   catch(RuntimeException ex){return NONE;}
  }
 }
 private static final Set<Point> area=new LinkedHashSet<>();
 private static final List<Point> tasks=new ArrayList<>();
 private static String mapName="";
 private static String activeMap="";
 private static String warpCommand="",roomDestination="";
 private static String mapTheme="";
 private static String mapGameMode="";
 private static final Set<String> mapGameModes=new LinkedHashSet<>();
 private static int recordingY=Integer.MIN_VALUE;
 private static Point boundsPos1,boundsPos2;
 private static boolean lightsTest;
 private static Mode mode=Mode.PAINT;
 private static Point lastPoint;
 private static Point meetingButton;
 private static Point lightsSwitch;
 private static Point waypoint;
 private static boolean waypointTracking;
 private static final java.util.Map<String,Point> rooms=new java.util.LinkedHashMap<>();
 private static final List<String> taskRooms=new ArrayList<>();
 private static final List<TaskModel> taskModels=new ArrayList<>();
 private static final java.util.Map<Integer,Point> botSpawns=new java.util.LinkedHashMap<>();
 private static int guideStep=-1;
 private static String guideMode="";
 private static boolean recording,beacons;
 private PartyMapEditor(){}
 private static Path directory(){return Minecraft.getInstance().gameDirectory.toPath().resolve("config/partygames/maps");}
 private static String safeName(String name){return name==null?"map":name.trim().replaceAll("[^A-Za-z0-9_-]","_");}
 private static Path file(String name){return directory().resolve(safeName(name)+".json");}
 public static String activeMap(){return activeMap;}
 public static List<Point> activeTasks(){return List.copyOf(tasks);}
 public static List<Point> activeRooms(){return List.copyOf(rooms.values());}
 public static List<Point> activeArea(){return List.copyOf(area);}
 public static Point activeMeetingButton(){return meetingButton;}
 public static Point activeLightsSwitch(){return lightsSwitch;}
 public static Point activeWaypoint(){return waypoint;}
 public static boolean waypointTracking(){return waypointTracking;}
 public static Point roomEntrance(String room){return rooms.get(room==null?"":room.toLowerCase(Locale.ROOT));}
 public static TaskModel taskModel(int index){return index>=0&&index<taskModels.size()?taskModels.get(index):TaskModel.NONE;}
 public static String taskRoom(int index){return index>=0&&index<taskRooms.size()?taskRooms.get(index):"";}
 public static String activeMapName(){return activeMap;}
 public static String activeWarpCommand(){return warpCommand;}
 public static String activeRoomDestination(){return roomDestination;}
 public static String activeTheme(){return mapTheme;}
 public static String activeGameMode(){return mapGameMode;}
 public static List<String> activeGameModes(){return List.copyOf(mapGameModes);}
 public static List<String> savedMapNames(String gameMode){List<String> out=new ArrayList<>();for(String n:savedMapNames())if(mapHasGameMode(n,gameMode))out.add(n);return out;}
 public static List<String> availableGameModes(String name){try{JsonObject root=JsonParser.parseString(Files.readString(file(name),StandardCharsets.UTF_8)).getAsJsonObject();List<String> modes=new ArrayList<>();if(root.has("gameModes")&&root.get("gameModes").isJsonArray())for(var v:root.getAsJsonArray("gameModes"))modes.add(normaliseGameMode(v.getAsString()));if(modes.isEmpty()&&root.has("gameMode"))modes.add(normaliseGameMode(root.get("gameMode").getAsString()));return modes;}catch(Exception ignored){return List.of();}}
 public static boolean mapHasGameMode(String name,String gameMode){try{JsonObject root=JsonParser.parseString(Files.readString(file(name),StandardCharsets.UTF_8)).getAsJsonObject();String mode=normaliseGameMode(gameMode);if(root.has("gameModes")&&root.get("gameModes").isJsonArray())for(var v:root.getAsJsonArray("gameModes"))if(normaliseGameMode(v.getAsString()).equals(mode))return true;return root.has("gameMode")&&normaliseGameMode(root.get("gameMode").getAsString()).equals(mode);}catch(Exception ignored){return false;}}
 static void clearLightsTest(){lightsTest=false;}
 public static boolean lightsTest(){return lightsTest;}
 public static java.util.List<Integer> botIds(){return botSpawns.keySet().stream().sorted().toList();}
 public static Point botSpawn(int id){return botSpawns.get(id);}
 public static List<String> savedMapNames(){
  List<String> names=new ArrayList<>();
  try{
   Path dir=directory();if(!Files.isDirectory(dir))return names;
   try(var files=Files.list(dir)){files.filter(p->p.getFileName().toString().endsWith(".json"))
    .forEach(p->names.add(p.getFileName().toString().replaceFirst("\\.json$","")));}
  }catch(IOException ignored){}
  return names;
 }
 public static boolean beacons(){return beacons;}
 public static boolean recording(){return recording;}

 /** Selects a saved map from the in-game Play Map screen without requiring a command source. */
 public static synchronized boolean selectForMenu(String name,String requestedMode){
  String safe=safeName(name),gameMode=normaliseGameMode(requestedMode);
  if(!mapHasGameMode(safe,gameMode)||!finishEditingForGame()||!load(safe))return false;
  mapName=safe;activeMap=safe;recording=false;beacons=false;mapGameMode=gameMode;
  return true;
 }
 /** Creates a mode-specific map from the in-game Create Map screen. */
 public static synchronized boolean createForMenu(String requestedName,String requestedMode){
  String safe=safeName(requestedName),gameMode=normaliseGameMode(requestedMode);
  if(safe.isBlank()||!List.of("amongus","hidenseek","hotpotato","murdermystery").contains(gameMode)||Files.exists(file(safe))||PartyMapNameRegistry.takenAnywhere(safe))return false;
  mapName=safe;activeMap=safe;warpCommand="";roomDestination=MurderRoomScope.currentDestination();mapTheme="";mapGameMode=gameMode;mapGameModes.clear();mapGameModes.add(gameMode);
  recordingY=Integer.MIN_VALUE;lightsTest=false;botSpawns.clear();area.clear();tasks.clear();taskRooms.clear();taskModels.clear();rooms.clear();
  meetingButton=null;lightsSwitch=null;waypoint=null;waypointTracking=false;boundsPos1=null;boundsPos2=null;lastPoint=null;mode=Mode.PAINT;recording=true;beacons=false;
  try{
   saveToDisk();
   Minecraft client=Minecraft.getInstance();
   if(client.player!=null)client.player.sendSystemMessage(Component.literal("§aCreated "+safe+" for "+displayGameMode(gameMode)+". Walk the playable perimeter, then use /amap fillinside and /amap save. "+(gameMode.equals("amongus")?"Add tasks, a meeting button and a lights panel.":"Hide and Seek needs no tasks, meeting button or lights panel.")));
   return true;
  }catch(IOException ex){return false;}
 }
 /** Map JSON is included in the party's winning-map event so every member uses identical geometry. */
 public static synchronized String exportMapJson(String name){
  try{return Files.readString(file(name),StandardCharsets.UTF_8);}catch(IOException ex){return "";}
 }
 public static synchronized boolean importMapJson(String name,String json){
  try{
   if(name==null||name.isBlank()||json==null||json.isBlank())return false;
   JsonObject root=JsonParser.parseString(json).getAsJsonObject();
   if(!root.has("name"))return false;
   if(!root.has("gameModes")){
    if(!root.has("gameMode"))return false;
    com.google.gson.JsonArray modes=new com.google.gson.JsonArray();
    modes.add(normaliseGameMode(root.get("gameMode").getAsString()));
    root.add("gameModes",modes);
   }
   String safe=safeName(name);
   if(!Files.exists(file(safe))&&PartyMapNameRegistry.takenAnywhere(safe))return false;
   root.addProperty("name",safe);
   Files.createDirectories(directory());Files.writeString(file(safe),root.toString(),StandardCharsets.UTF_8);
   return true;
  }catch(RuntimeException|IOException ex){return false;}
 }

 public static int create(String name,net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
  mapName=safeName(name);activeMap=mapName;warpCommand="";roomDestination=MurderRoomScope.currentDestination();mapTheme="";mapGameMode="";mapGameModes.clear();recordingY=Integer.MIN_VALUE;lightsTest=false;botSpawns.clear();area.clear();tasks.clear();taskRooms.clear();taskModels.clear();rooms.clear();meetingButton=null;lightsSwitch=null;waypoint=null;waypointTracking=false;boundsPos1=null;boundsPos2=null;lastPoint=null;mode=Mode.PAINT;recording=true;
  source.sendFeedback(Component.literal("§aNew layout "+mapName+". Walk around to record the playable floor. Nothing is built or changed on the server."));completeGuide(0,source);
  return 1;
 }
 /** Reopens an existing layout and appends to its saved area/tasks. */
 public static int edit(String name,net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
  if(!load(name)){source.sendFeedback(Component.literal("§cMap not found. Create it first with /amap create "+name+"."));return 0;}
  mapName=safeName(name);activeMap=mapName;recording=false;beacons=false;lastPoint=null;mode=Mode.PAINT;recordingY=area.isEmpty()?Integer.MIN_VALUE:area.iterator().next().y();
  source.sendFeedback(Component.literal("§aEditing "+mapName+" • "+area.size()+" floor tiles • "+tasks.size()+" tasks. Painting is off. Use /amap paint to start adding floor tiles."));
  return 1;
 }
 public static int use(String name,net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
  if(!load(name)){source.sendFeedback(Component.literal("§cMap not found. Create it first with /amap create "+name+"."));return 0;}
  activeMap=safeName(name);mapName=activeMap;recording=false;beacons=false;
  if(mapGameModes.contains("hungergames") && HungerGamesMapManager.contains(activeMap))
   HungerGamesMapManager.use(activeMap,source);
  source.sendFeedback(Component.literal("§aActive minigame map: "+activeMap+" • game modes: "+String.join(", ",mapGameModes)+"."));
  return 1;
 }
 private static boolean load(String name){
  try{
   JsonObject root=JsonParser.parseString(Files.readString(file(name),StandardCharsets.UTF_8)).getAsJsonObject();
   lightsTest=false;area.clear();tasks.clear();taskRooms.clear();taskModels.clear();rooms.clear();botSpawns.clear();meetingButton=null;lightsSwitch=null;waypoint=null;warpCommand=root.has("warpCommand")?root.get("warpCommand").getAsString():"";roomDestination=MurderRoomScope.key(root.has("roomDestination")?root.get("roomDestination").getAsString():warpCommand);mapTheme=root.has("theme")?root.get("theme").getAsString():"";mapGameMode=root.has("gameMode")?root.get("gameMode").getAsString():"";mapGameModes.clear();if(root.has("gameModes")&&root.get("gameModes").isJsonArray())for(var v:root.getAsJsonArray("gameModes"))mapGameModes.add(normaliseGameMode(v.getAsString()));if(mapGameModes.isEmpty()&&!mapGameMode.isBlank())mapGameModes.add(normaliseGameMode(mapGameMode));area.addAll(readPoints(root.getAsJsonArray("area")));tasks.addAll(readPoints(root.getAsJsonArray("tasks")));
   if(root.has("taskRooms")&&root.get("taskRooms").isJsonArray())for(var v:root.getAsJsonArray("taskRooms"))taskRooms.add(v.getAsString());
   if(root.has("taskModels")&&root.get("taskModels").isJsonArray())for(var v:root.getAsJsonArray("taskModels"))taskModels.add(TaskModel.read(v));
   while(taskRooms.size()<tasks.size())taskRooms.add("");
   while(taskModels.size()<tasks.size())taskModels.add(TaskModel.NONE);
   if(root.has("rooms")&&root.get("rooms").isJsonObject())for(var entry:root.getAsJsonObject("rooms").entrySet())rooms.put(entry.getKey().toLowerCase(Locale.ROOT),readPoint(entry.getValue().getAsJsonArray()));
   meetingButton=root.has("meetingButton")&&root.get("meetingButton").isJsonArray()?readPoint(root.getAsJsonArray("meetingButton")):null;
   lightsSwitch=root.has("lightsSwitch")&&root.get("lightsSwitch").isJsonArray()?readPoint(root.getAsJsonArray("lightsSwitch")):null;
   waypoint=root.has("waypoint")&&root.get("waypoint").isJsonArray()?readPoint(root.getAsJsonArray("waypoint")):null;
   boundsPos1=root.has("pos1")&&root.get("pos1").isJsonArray()?readPoint(root.getAsJsonArray("pos1")):null;
   boundsPos2=root.has("pos2")&&root.get("pos2").isJsonArray()?readPoint(root.getAsJsonArray("pos2")):null;
   if(root.has("bots")&&root.get("bots").isJsonObject())for(var entry:root.getAsJsonObject("bots").entrySet()){try{int id=Integer.parseInt(entry.getKey());Point spawn=readPoint(entry.getValue().getAsJsonArray());if(id>=1&&spawn!=null)botSpawns.put(id,spawn);}catch(RuntimeException ignored){}}
   return true;
  }catch(Exception ignored){return false;}
 }
 public static int setMode(Mode selected,net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
  if(mapName.isBlank()){source.sendFeedback(Component.literal("§cStart or reopen a map with /amap create <name> or /amap edit <name>."));return 0;}
  recording=true;mode=selected;lastPoint=null;source.sendFeedback(Component.literal("§eMap mode: "+selected.name().toLowerCase(Locale.ROOT)));return 1;
 }
 public static void tick(){
  Minecraft client=Minecraft.getInstance();
  if(client.player==null||client.level==null)return;
  if(recording){
   BlockPos p=client.player.blockPosition();
   if(recordingY==Integer.MIN_VALUE)recordingY=p.getY()-1;
   if(client.player.onGround())recordingY=p.getY()-1;
   Point point=new Point(p.getX(),recordingY,p.getZ());
   if(!point.equals(lastPoint)){lastPoint=point;if(mode==Mode.PAINT)area.add(point);else area.remove(point);}
  }
  // Keep task, room and meeting markers; the green perimeter itself is now
  // rendered as continuous world geometry rather than particles.
  if(waypointTracking&&waypoint!=null){
   for(int i=0;i<5;i++)client.level.addParticle(ParticleTypes.END_ROD,waypoint.x()+0.5,waypoint.y()+1.0+i*0.35,waypoint.z()+0.5,0,0.015,0);
  }
  // Static map markers are rendered in the world renderer; avoid particle emitters
  // here because per-tick random particles made the holograms visibly shake.
 }
 public static int setTask(String requested,String room,net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
  String name=requested==null||requested.isBlank()?(activeMap.isBlank()?mapName:activeMap):safeName(requested);
  if(name.isBlank()||Minecraft.getInstance().player==null){source.sendFeedback(Component.literal("§cUsage: /amap settask <map> <roomname> while looking at the task block."));return 0;}
  if(!name.equals(mapName)&&!load(name)){source.sendFeedback(Component.literal("§cMap not found: "+name));return 0;}
  mapName=name;activeMap=name;
  Minecraft client=Minecraft.getInstance();
  if(!(client.hitResult instanceof BlockHitResult hit)||hit.getType()!=net.minecraft.world.phys.HitResult.Type.BLOCK){source.sendFeedback(Component.literal("§cLook directly at a block first."));return 0;}
  BlockPos b=hit.getBlockPos();Point p=new Point(b.getX(),b.getY(),b.getZ());
  var stack=client.player.getMainHandItem();
  TaskModel captured=TaskModel.NONE;
  if(!stack.isEmpty()){
   String snapshot=HeldModel.encode(stack);
   if(snapshot.isBlank()){source.sendFeedback(Component.literal("§cCould not capture the held task model."));return 0;}
   var face=hit.getDirection();
   float yaw=switch(face){case NORTH->180f;case SOUTH->0f;case WEST->90f;case EAST->-90f;default->Math.round(client.player.getYRot()/90f)*90f;};
   captured=new TaskModel(snapshot,BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(),yaw,
    face.getStepX()*.72f,face.getStepY()*.72f,face.getStepZ()*.72f);
  }
  int index=tasks.indexOf(p);if(index<0){tasks.add(p);index=tasks.size()-1;}
  while(taskRooms.size()<tasks.size())taskRooms.add("");
  while(taskModels.size()<tasks.size())taskModels.add(TaskModel.NONE);
  if(captured.custom())taskModels.set(index,captured);
  if(room!=null&&!room.isBlank())taskRooms.set(index,room.trim());
  try{saveToDisk();String label=taskRooms.get(index).isBlank()?"":" in room "+taskRooms.get(index);source.sendFeedback(Component.literal("§aTask "+(index+1)+label+" added at "+p.x()+", "+p.y()+", "+p.z()+(taskModel(index).custom()?" with its custom held-item model.":"." )));completeGuide(2,source);return 1;}
  catch(IOException e){source.sendFeedback(Component.literal("§cCould not save task: "+e.getMessage()));return 0;}
 }
 public static int setRoom(String requested,net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
  String name=requested==null||requested.isBlank()?activeMap:safeName(requested);
  if(name.isBlank()){source.sendFeedback(Component.literal("§cUsage: /amap setroom <map> while looking at a room entrance."));return 0;}
  if(!name.equals(mapName)&&!load(name)){source.sendFeedback(Component.literal("§cMap not found: "+name));return 0;}
  int index=1;while(rooms.containsKey(("Room_"+index).toLowerCase(Locale.ROOT)))index++;
  return setRoom(name,"Room_"+index,source);
 }
 public static int setRoom(String requested,String room,net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
  String name=requested==null||requested.isBlank()?activeMap:safeName(requested);
  if(name.isBlank()||room==null||room.isBlank()){source.sendFeedback(Component.literal("§cUsage: /amap setroom <map> <roomname> while looking at the room entrance."));return 0;}
  if(!name.equals(mapName)&&!load(name)){source.sendFeedback(Component.literal("§cMap not found: "+name));return 0;}
  Minecraft client=Minecraft.getInstance();if(!(client.hitResult instanceof BlockHitResult hit)){source.sendFeedback(Component.literal("§cLook at the room entrance block first."));return 0;}
  mapName=name;activeMap=name;BlockPos b=hit.getBlockPos();rooms.put(room.trim().toLowerCase(Locale.ROOT),new Point(b.getX(),b.getY(),b.getZ()));
  try{saveToDisk();source.sendFeedback(Component.literal("§aRoom entrance saved: "+room.trim()+"."));return 1;}catch(IOException ex){source.sendFeedback(Component.literal("§cCould not save room: "+ex.getMessage()));return 0;}
 }
 /** Read a legacy shared HG map without changing the current editor selection. */
 static String savedHungerWarp(String name){
  if(!mapHasGameMode(name,"hungergames"))return "";
  try{JsonObject root=JsonParser.parseString(Files.readString(file(name),StandardCharsets.UTF_8)).getAsJsonObject();
   return ArenaTravelPolicy.choose(root.has("warpCommand")?root.get("warpCommand").getAsString():"",root.has("roomDestination")?root.get("roomDestination").getAsString():"");
  }catch(Exception ignored){return "";}
 }
 public static boolean validTravelCommand(String value){return value!=null&&!value.isBlank()&&value.length()<=256&&value.codePoints().noneMatch(Character::isISOControl)&&value.matches("/?[A-Za-z0-9_:-]+(?: .*)?");}
 public static int setWarp(String requested,String command,net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
  String name=requested==null||requested.isBlank()?activeMap:safeName(requested);
  String value=command==null?"":command.trim();
  if(!name.isBlank()&&HungerGamesMapManager.contains(name)&&!Files.exists(file(name)))return HungerGamesMapManager.setWarpFor(name,value,source);
  if(name.isBlank()||value.isBlank()){source.sendFeedback(Component.literal("§cUsage: /amap setwarp <map> <command>"));return 0;}
  if(!name.equals(mapName)&&!load(name)){source.sendFeedback(Component.literal("§cMap not found: "+name));return 0;}
  String parsed=ArenaTravelPolicy.configured(value);
  if(!parsed.isBlank())value=parsed;
  else if(value.startsWith("/"))value=value.substring(1);
  if(!validTravelCommand(value)){source.sendFeedback(Component.literal("Use a single server command, e.g. /visit Ellaslive or /spawn."));return 0;}
  mapName=name;activeMap=name;warpCommand=value;roomDestination=MurderRoomScope.key(value);
  try{saveToDisk();source.sendFeedback(Component.literal("§aWarp command saved for "+name+": /"+value));
   if(mapGameModes.contains("hungergames")&&HungerGamesMapManager.contains(name))return HungerGamesMapManager.setWarpFor(name,value,source);
   return 1;}
  catch(IOException ex){source.sendFeedback(Component.literal("§cCould not save warp command: "+ex.getMessage()));return 0;}
 }
 public static int warpStatus(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
  String command=activeWarpCommand();if(command.isBlank())command=activeRoomDestination();String safe=ArenaTravelPolicy.configured(command);
  if(safe.isBlank()){source.sendFeedback(Component.literal("§eNo supported warp saved for "+activeMap+". Use /amap setwarp <name>."));return 0;}
  source.sendFeedback(Component.literal("§aSaved warp for "+activeMap+": /"+safe));return 1;
 }
 public static int testWarp(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
  String command=activeWarpCommand();if(command.isBlank())command=activeRoomDestination();String safe=ArenaTravelPolicy.configured(command);
  if(safe.isBlank())return warpStatus(source);
  var mc=Minecraft.getInstance();if(mc.player==null||mc.getConnection()==null||mc.getCurrentServer()==null){source.sendFeedback(Component.literal("§eJoin the Minecraft server to test this warp."));return 0;}
  mc.player.connection.sendCommand(safe);source.sendFeedback(Component.literal("§aRequested /"+safe+"; the server handles the actual warp."));return 1;
 }
 public static int setLights(String requested,net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
  String name=requested==null||requested.isBlank()?activeMap:safeName(requested);
  if(name.isBlank()){source.sendFeedback(Component.literal("§cUsage: /amap setlights <map> while looking at the lights repair block."));return 0;}
  if(!name.equals(mapName)&&!load(name)){source.sendFeedback(Component.literal("§cMap not found: "+name));return 0;}
  Minecraft client=Minecraft.getInstance();if(!(client.hitResult instanceof BlockHitResult hit)){source.sendFeedback(Component.literal("§cLook at the lights repair block first."));return 0;}
  mapName=name;activeMap=name;BlockPos b=hit.getBlockPos();lightsSwitch=new Point(b.getX(),b.getY(),b.getZ());
  try{saveToDisk();source.sendFeedback(Component.literal("§aLights repair location saved."));completeGuide(4,source);return 1;}catch(IOException ex){source.sendFeedback(Component.literal("§cCould not save lights location: "+ex.getMessage()));return 0;}
 }
 public static int setButton(String requested,net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
  String name=requested==null||requested.isBlank()?activeMap:safeName(requested);
  if(name.isBlank()||Minecraft.getInstance().player==null){source.sendFeedback(Component.literal("§cUsage: /amap button <map> while looking at the meeting block."));return 0;}
  if(!name.equals(mapName)&&!load(name)){source.sendFeedback(Component.literal("§cMap not found: "+name));return 0;}
  mapName=name;activeMap=name;
  Minecraft client=Minecraft.getInstance();
  if(!(client.hitResult instanceof BlockHitResult hit)){source.sendFeedback(Component.literal("§cLook directly at a block first."));return 0;}
  BlockPos b=hit.getBlockPos();meetingButton=new Point(b.getX(),b.getY(),b.getZ());
  try{saveToDisk();source.sendFeedback(Component.literal("§aMeeting button saved as a client-only beacon."));completeGuide(3,source);return 1;}
  catch(IOException e){source.sendFeedback(Component.literal("§cCould not save meeting button: "+e.getMessage()));return 0;}
 }
 public static int removeTask(String requested,net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
  String name=requested==null||requested.isBlank()?activeMap:safeName(requested);
  if(name.isBlank()||(!name.equals(mapName)&&!load(name))){source.sendFeedback(Component.literal("§cMap not found. Use /amap edit <map> first."));return 0;}
  Minecraft client=Minecraft.getInstance();
  if(!(client.hitResult instanceof BlockHitResult hit)){source.sendFeedback(Component.literal("§cLook directly at the task block to remove it."));return 0;}
  BlockPos b=hit.getBlockPos();Point p=new Point(b.getX(),b.getY(),b.getZ());int index=tasks.indexOf(p);
  if(index<0){source.sendFeedback(Component.literal("§eThat block is not a registered task."));return 0;}
  tasks.remove(index);if(index<taskRooms.size())taskRooms.remove(index);if(index<taskModels.size())taskModels.remove(index);
  try{mapName=name;activeMap=name;saveToDisk();source.sendFeedback(Component.literal("§aRemoved task at "+p.x()+", "+p.y()+", "+p.z()+"."));return 1;}
  catch(IOException ex){source.sendFeedback(Component.literal("§cCould not save task removal: "+ex.getMessage()));return 0;}
 }
 public static int clearTasks(String requested,net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
  String name=requested==null||requested.isBlank()?activeMap:safeName(requested);
  if(name.isBlank()||(!name.equals(mapName)&&!load(name))){source.sendFeedback(Component.literal("§cMap not found."));return 0;}
  int removed=tasks.size();tasks.clear();taskRooms.clear();taskModels.clear();mapName=name;activeMap=name;
  try{saveToDisk();source.sendFeedback(Component.literal("§aCleared "+removed+" tasks from "+name+"."));return 1;}
  catch(IOException ex){source.sendFeedback(Component.literal("§cCould not save task removal: "+ex.getMessage()));return 0;}
 }
 public static int toggleBeacons(String requested,net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
  String name=requested==null||requested.isBlank()?activeMap:safeName(requested);
  if(!name.isBlank()&&!name.equals(mapName)){if(!load(name)){source.sendFeedback(Component.literal("§cMap not found: "+name));return 0;}mapName=name;activeMap=name;}
  beacons=!beacons;
  source.sendFeedback(Component.literal(beacons?"§aLayout holograms enabled. Green = playable floor; white = task blocks.":"§eLayout holograms hidden."));
  return 1;
 }
 public static int pos1(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
  if(mapName.isBlank()||Minecraft.getInstance().player==null){source.sendFeedback(Component.literal("§cCreate or edit a map first."));return 0;}
  BlockPos p=Minecraft.getInstance().player.blockPosition();boundsPos1=new Point(p.getX(),p.getY()-1,p.getZ());
  try{saveToDisk();source.sendFeedback(Component.literal("§aAmap corner 1 saved. Stand at the opposite corner and use /amap pos2."));return 1;}catch(IOException ex){source.sendFeedback(Component.literal("§cCould not save corner 1."));return 0;}
 }
 public static int pos2(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
  if(mapName.isBlank()||Minecraft.getInstance().player==null){source.sendFeedback(Component.literal("§cCreate or edit a map first."));return 0;}
  BlockPos p=Minecraft.getInstance().player.blockPosition();boundsPos2=new Point(p.getX(),p.getY()-1,p.getZ());
  try{saveToDisk();source.sendFeedback(Component.literal("§aAmap corner 2 saved. Use /amap fillinside to fill the rectangle, or keep walking the outline."));return 1;}catch(IOException ex){source.sendFeedback(Component.literal("§cCould not save corner 2."));return 0;}
 }
 /** Game entry is an implicit done: preserve edits before moving, and hide all editing markers. */
 static boolean finishEditingForGame(){
  if(!recording&&!beacons)return true;
  recording=false;beacons=false;lastPoint=null;
  if(mapName.isBlank())return true;
  try{saveToDisk();activeMap=mapName;return true;}
  catch(IOException ex){var p=Minecraft.getInstance().player;if(p!=null)p.sendSystemMessage(Component.literal("§cCouldn't save the current map while leaving edit mode. Existing saved map wasn't overwritten; use /amap save to retry."));return false;}
 }
 public static int done(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
  if(mapName.isBlank()){source.sendFeedback(Component.literal("§cNo map creation is active."));return 0;}
  recording=false;beacons=false;
  try{saveToDisk();activeMap=mapName;source.sendFeedback(Component.literal("§aMap creation finished and saved: "+mapName+" ("+area.size()+" floor tiles)."));return 1;}
  catch(IOException ex){source.sendFeedback(Component.literal("§cCould not finish map creation: "+ex.getMessage()));return 0;}
 }
 public static int fillInside(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
  if(boundsPos1!=null&&boundsPos2!=null){
   int minX=Math.min(boundsPos1.x(),boundsPos2.x()),maxX=Math.max(boundsPos1.x(),boundsPos2.x());
   int minZ=Math.min(boundsPos1.z(),boundsPos2.z()),maxZ=Math.max(boundsPos1.z(),boundsPos2.z());
   int floorY=Math.min(boundsPos1.y(),boundsPos2.y());if((long)(maxX-minX+1)*(maxZ-minZ+1)>200000L){source.sendFeedback(Component.literal("§cSelected rectangle is too large (maximum 200,000 floor tiles)."));return 0;}
   var oldArea=new LinkedHashSet<>(area);
   int oldY=recordingY;
   boolean wasRecording=recording,showingBeacons=beacons;
   area.clear();for(int x=minX;x<=maxX;x++)for(int z=minZ;z<=maxZ;z++)area.add(new Point(x,floorY,z));
   recordingY=floorY;recording=false;beacons=true;
   try{saveToDisk();source.sendFeedback(Component.literal("§aFilled the pos1/pos2 rectangle with "+area.size()+" floor tiles. You can still use /amap edit to walk-add or erase tiles."));completeGuide(1,source);return 1;}
   catch(IOException ex){
    area.clear();area.addAll(oldArea);recordingY=oldY;recording=wasRecording;beacons=showingBeacons;
    source.sendFeedback(Component.literal("§cCould not save filled rectangle. Previous boundary restored."));return 0;}
  }
  if(mapName.isBlank()||area.size()<8){source.sendFeedback(Component.literal("§cRecord a closed outline first with /amap create <name>, then walk the complete perimeter."));return 0;}
  int minX=area.stream().mapToInt(Point::x).min().orElse(0),maxX=area.stream().mapToInt(Point::x).max().orElse(0);
  int minZ=area.stream().mapToInt(Point::z).min().orElse(0),maxZ=area.stream().mapToInt(Point::z).max().orElse(0);
  long width=(long)maxX-minX+1,depth=(long)maxZ-minZ+1;
  if(width<3||depth<3){source.sendFeedback(Component.literal("§cOutline is too small to fill."));return 0;}
  java.util.Map<Integer,Integer> heights=new java.util.HashMap<>();for(Point p:area)heights.merge(p.y(),1,Integer::sum);
  int floorY=heights.entrySet().stream().max(java.util.Map.Entry.comparingByValue()).map(java.util.Map.Entry::getKey).orElse(area.iterator().next().y());
  Set<Point> flat=new LinkedHashSet<>();for(Point p:area)flat.add(new Point(p.x(),floorY,p.z()));area.clear();area.addAll(flat);recordingY=floorY;
  Set<Long> wall=new HashSet<>();for(Point p:area)wall.add(column(p.x(),p.z()));
  int left=minX-1,right=maxX+1,top=minZ-1,bottom=maxZ+1;
  Set<Long> outside=new HashSet<>();ArrayDeque<Long> queue=new ArrayDeque<>();
  long start=column(left,top);outside.add(start);queue.add(start);
  int[][] directions={{1,0},{-1,0},{0,1},{0,-1}};
  while(!queue.isEmpty()){
   long current=queue.removeFirst();int x=(int)(current>>32),z=(int)current;
   for(int[] d:directions){int nx=x+d[0],nz=z+d[1];if(nx<left||nx>right||nz<top||nz>bottom)continue;
    long key=column(nx,nz);if(wall.contains(key)||!outside.add(key))continue;queue.addLast(key);
   }
  }
  List<Point> interior=new ArrayList<>();
  for(int x=minX;x<=maxX;x++)for(int z=minZ;z<=maxZ;z++){
   long key=column(x,z);if(!wall.contains(key)&&!outside.contains(key))interior.add(new Point(x,floorY,z));
  }
  if(interior.isEmpty()){source.sendFeedback(Component.literal("§cI couldn't find an enclosed interior. Check that your outline is continuous and fully closed, then try again."));return 0;}
  for(Point p:interior)area.add(p);
  recording=false;beacons=true;
  try{saveToDisk();source.sendFeedback(Component.literal("§aFilled and saved "+interior.size()+" interior tiles ("+area.size()+" total). The outline is now the exact playable map area. Use /amap use "+mapName+"."));completeGuide(1,source);return 1;}
  catch(IOException ex){source.sendFeedback(Component.literal("§cInterior was calculated but could not be saved: "+ex.getMessage()));return 0;}
 }
 private static long column(int x,int z){return ((long)x<<32)^(z&0xffffffffL);}
 public static int fill(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
  source.sendFeedback(Component.literal("§cBlock filling is disabled: this editor is visual-only and does not modify the server world."));
  return 0;
 }
 public static int outline(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
  if(area.isEmpty()){source.sendFeedback(Component.literal("§cUse /amap edit <name> or /amap create <name> <gamemode>, then record or fill the map boundary."));return 0;}
  beacons=!beacons;
  source.sendFeedback(Component.literal(beacons?"§aGreen map boundaries enabled from bedrock to build height.":"§eMap boundaries hidden."));
  return 1;
 }
 private static void saveToDisk()throws IOException{
  Files.createDirectories(directory());JsonObject root=new JsonObject();root.addProperty("name",mapName);root.addProperty("warpCommand",warpCommand);root.addProperty("roomDestination",roomDestination);root.addProperty("theme",mapTheme);root.addProperty("gameMode",mapGameMode);JsonArray modes=new JsonArray();for(String value:mapGameModes)modes.add(value);root.add("gameModes",modes);
  JsonArray cells=new JsonArray();for(Point p:area){JsonArray a=new JsonArray();a.add(p.x());a.add(p.y());a.add(p.z());cells.add(a);}
  JsonArray markers=new JsonArray();for(Point p:tasks){JsonArray a=new JsonArray();a.add(p.x());a.add(p.y());a.add(p.z());markers.add(a);}
  root.add("area",cells);root.add("tasks",markers);
  if(boundsPos1!=null){JsonArray p=new JsonArray();p.add(boundsPos1.x());p.add(boundsPos1.y());p.add(boundsPos1.z());root.add("pos1",p);}
  if(boundsPos2!=null){JsonArray p=new JsonArray();p.add(boundsPos2.x());p.add(boundsPos2.y());p.add(boundsPos2.z());root.add("pos2",p);}
  JsonArray roomLabels=new JsonArray();for(int i=0;i<tasks.size();i++)roomLabels.add(i<taskRooms.size()?taskRooms.get(i):"");root.add("taskRooms",roomLabels);
  JsonArray models=new JsonArray();for(int i=0;i<tasks.size();i++)models.add(taskModel(i).json());root.add("taskModels",models);
  JsonObject roomData=new JsonObject();rooms.forEach((key,value)->{JsonArray coords=new JsonArray();coords.add(value.x());coords.add(value.y());coords.add(value.z());roomData.add(key,coords);});root.add("rooms",roomData);
  if(lightsSwitch!=null){JsonArray lights=new JsonArray();lights.add(lightsSwitch.x());lights.add(lightsSwitch.y());lights.add(lightsSwitch.z());root.add("lightsSwitch",lights);}
  if(meetingButton!=null){JsonArray button=new JsonArray();button.add(meetingButton.x());button.add(meetingButton.y());button.add(meetingButton.z());root.add("meetingButton",button);}
  if(waypoint!=null){JsonArray mark=new JsonArray();mark.add(waypoint.x());mark.add(waypoint.y());mark.add(waypoint.z());root.add("waypoint",mark);}
  JsonObject bots=new JsonObject();botSpawns.forEach((id,point)->{JsonArray pos=new JsonArray();pos.add(point.x());pos.add(point.y());pos.add(point.z());bots.add(Integer.toString(id),pos);});root.add("bots",bots);
  var target=file(mapName);var tmp=target.resolveSibling(target.getFileName()+".tmp");
  Files.writeString(tmp,root.toString(),StandardCharsets.UTF_8);
  try{Files.move(tmp,target,java.nio.file.StandardCopyOption.ATOMIC_MOVE,java.nio.file.StandardCopyOption.REPLACE_EXISTING);}
  catch(java.nio.file.AtomicMoveNotSupportedException ex){Files.move(tmp,target,java.nio.file.StandardCopyOption.REPLACE_EXISTING);}
 }
 public static int setTheme(String requested,String theme,net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
  String name=requested==null||requested.isBlank()?activeMap:safeName(requested);
  String value=theme==null?"":theme.trim().toLowerCase(Locale.ROOT).replace(' ','_');
  if(name.isBlank()||!List.of("disney","arcade","marvel","british","fortnite","food").contains(value)){source.sendFeedback(Component.literal("§cChoose a map and theme: disney, arcade, marvel, british, fortnite or food."));return 0;}
  if(!name.equals(mapName)&&!load(name)){source.sendFeedback(Component.literal("§cMap not found: "+name));return 0;}
  mapName=name;activeMap=name;mapTheme=value;
  try{saveToDisk();source.sendFeedback(Component.literal("§a"+name+" theme saved as "+value+"."));return 1;}catch(IOException ex){source.sendFeedback(Component.literal("§cCould not save theme: "+ex.getMessage()));return 0;}
 }
 private static String normaliseGameMode(String raw){
  String value=raw==null?"":raw.trim().toLowerCase(Locale.ROOT).replace("_","").replace("-","");
  return value.equals("br")?"hungergames":value;
 }
 private static String displayGameMode(String value){return switch(value){case "amongus"->"Among Us";case "hidenseek"->"Hide and Seek";case "hungergames"->"Hunger Games / BR";case "hotpotato"->"Hot Potato";case "murdermystery"->"Murder Mystery";default->value;};}
 public static int setGameMode(String requested,String gameMode,net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
  String name=requested==null||requested.isBlank()?activeMap:safeName(requested);
  String value=normaliseGameMode(gameMode);
  if(name.isBlank()){source.sendFeedback(Component.literal("§cCreate or select a map first with /amap create <name> <gamemode> or /amap use <name>."));return 0;}
  if(!List.of("amongus","hidenseek","hungergames","hotpotato","murdermystery").contains(value)){source.sendFeedback(Component.literal("§cChoose amongus, hidenseek, hungergames/br or hotpotato."));return 0;}
  if(!name.equals(mapName)&&!load(name)){source.sendFeedback(Component.literal("§cMap not found: "+name));return 0;}
  mapName=name;activeMap=name;mapGameModes.add(value);mapGameMode=value;
  if(value.equals("hungergames")) {
   if(HungerGamesMapManager.contains(name)) HungerGamesMapManager.use(name,source);
   else HungerGamesMapManager.createForConversion(name,source);
  }
  try{saveToDisk();source.sendFeedback(Component.literal("§aAdded "+displayGameMode(value)+" to "+name+". Existing game modes are kept: "+String.join(", ",mapGameModes)+"."));guideMode=value;guideStep=1;showGuide(source);return 1;}catch(IOException ex){source.sendFeedback(Component.literal("§cCould not save game mode: "+ex.getMessage()));return 0;}
 }
 public static int convert(String name,String gameMode,net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
  return setGameMode(name,gameMode,source);
 }
 public static int deleteMode(String name,String gameMode,net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
  String safe=safeName(name),mode=normaliseGameMode(gameMode);
  if(!List.of("amongus","hidenseek","hungergames","hotpotato","murdermystery").contains(mode)||!Files.exists(file(safe))||!load(safe)){source.sendFeedback(Component.literal("§cMap or game mode not found."));return 0;}
  if(!mapGameModes.remove(mode)){source.sendFeedback(Component.literal("§c"+safe+" is not registered for "+displayGameMode(mode)+"."));return 0;}
  if(mode.equals("hungergames") && HungerGamesMapManager.contains(safe)) HungerGamesMapManager.delete(safe,source);
  if(mapGameModes.isEmpty()){
   try{Files.deleteIfExists(file(safe));source.sendFeedback(Component.literal("§aDeleted "+safe+" completely; it had no other game modes."));}
   catch(IOException ex){source.sendFeedback(Component.literal("§cCould not delete map: "+ex.getMessage()));return 0;}
   if(activeMap.equals(safe)){activeMap="";mapName="";recording=false;}
   return 1;
  }
  mapGameMode=mapGameModes.iterator().next();mapName=safe;activeMap=safe;
  try{saveToDisk();source.sendFeedback(Component.literal("§aRemoved "+displayGameMode(mode)+" from "+safe+". Kept: "+String.join(", ",mapGameModes)+"."));return 1;}
  catch(IOException ex){source.sendFeedback(Component.literal("§cCould not update map: "+ex.getMessage()));return 0;}
 }
 public static int create(String name,String gameMode,net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
  String value=normaliseGameMode(gameMode);
  if(!List.of("amongus","hidenseek","hungergames","hotpotato","murdermystery").contains(value)){source.sendFeedback(Component.literal("§cChoose amongus, hidenseek, hungergames/br or hotpotato."));return 0;}
  if(Files.exists(file(name))){source.sendFeedback(Component.literal("§cThat map already exists. Use /amap convert "+safeName(name)+" "+value+" to add another game mode without deleting the existing one."));return 0;}
  if(PartyMapNameRegistry.takenAnywhere(name)){source.sendFeedback(Component.literal("§c"+PartyMapNameRegistry.conflictMessage(name)));return 0;}
  guideStep=-1;
  create(name,source);
  mapGameMode=value;mapGameModes.add(value);
  if(value.equals("hungergames"))HungerGamesMapManager.createForConversion(mapName,source);
  try{saveToDisk();source.sendFeedback(Component.literal("§aCreated "+mapName+" for "+displayGameMode(value)+". Only that mode's setup guide will be shown."));guideMode=value;
   if(value.equals("hungergames")){guideStep=-1;HungerGamesMapManager.guide(source);HungerGamesMapManager.nextGuide(source);}
   else {guideStep=1;showGuide(source);}return 1;}
  catch(IOException ex){source.sendFeedback(Component.literal("§cCould not initialise map: "+ex.getMessage()));return 0;}
 }
 public static int testLights(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
  if(mapName.isBlank()&&activeMap.isBlank()){source.sendFeedback(Component.literal("§cLoad or create a map first."));return 0;}
  if(PartyMinigameState.active()){
   if(!PartyMinigameState.testBlackout()){source.sendFeedback(Component.literal("Only the host can test lights in a live crew round."));return 0;}
  }else{
   if(lightsSwitch==null){source.sendFeedback(Component.literal("Set the lights panel with /amap setlights <map> first."));return 0;}
   lightsTest=true;
   PartyMinigameState.prepareLightsTest();
  }
  source.sendFeedback(Component.literal("Lights off. Follow the line and right-click the repair panel to flip its switches."));
  return 1;
 }
 private static void showGuide(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
  String selected=guideMode.isBlank()?mapGameMode:guideMode;
  var steps=PartySetupGuides.forMode(selected);
  if(guideStep<0)guideStep=0;
  var previous=Component.literal(" §b§l[PREVIOUS]").withStyle(Style.EMPTY.withColor(0x55CCFF).withClickEvent(new ClickEvent.RunCommand("/amap guideback")));
  var all=Component.literal(" §e[ALL GUIDES]").withStyle(Style.EMPTY.withColor(0xFFDD55).withClickEvent(new ClickEvent.RunCommand("/amap guide all")));
  if(guideStep>=steps.size()){source.sendFeedback(Component.literal("§a"+PartySetupGuides.label(selected).toUpperCase(Locale.ROOT)+" GUIDE COMPLETE.").append(previous).append(all));return;}
  var line=Component.literal("§6"+PartySetupGuides.label(selected)+" • STEP "+(guideStep+1)+"/"+steps.size()+" — §f"+steps.get(guideStep));
  if(guideStep>0)line.append(previous);
  line.append(Component.literal(" §a§l[NEXT]").withStyle(Style.EMPTY.withColor(0x55FF55).withClickEvent(new ClickEvent.RunCommand("/amap next"))));
  source.sendFeedback(line.append(all));
 }
 public static int guide(String mode,net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
  String selected=PartySetupGuides.canonical(mode);
  if(selected.isBlank()||selected.equals("all"))return guide(source);
  if(selected.equals("current")){selected=PartySetupGuides.canonical(mapGameMode);if(!PartySetupGuides.known(selected))return guide(source);guideMode=selected;guideStep=!mapName.isBlank()&&Files.exists(file(mapName))?1:0;showGuide(source);return 1;}
  if(!PartySetupGuides.known(selected)){source.sendFeedback(Component.literal("§cUnknown guide. Use /amap guide to choose a game or event."));return 0;}
  guideMode=selected;guideStep=0;showGuide(source);return 1;
 }
 public static int guide(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
  Minecraft.getInstance().execute(()->Minecraft.getInstance().gui.setScreen(new PartyDeveloperTutorialScreen()));
  source.sendFeedback(Component.literal("§aOpening all game and event guides. Use /amap guide <mode> for the chat walkthrough or /amap guide current for the edited map."));return 1;
 }
 public static int nextGuide(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
  // An HG map created through the legacy editor retains its existing automatic guide cursor.
  if("hungergames".equals(guideMode)&&guideStep<0)return HungerGamesMapManager.nextGuide(source);
  if(guideMode.isBlank()&&guideStep<0)return guide(source);
  if(guideStep<0)guideStep=0;else guideStep=Math.min(PartySetupGuides.forMode(guideMode).size(),guideStep+1);showGuide(source);return 1;
 }
 public static int previousGuide(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){if(guideMode.isBlank()&&guideStep<0)return guide(source);guideStep=Math.max(0,guideStep-1);showGuide(source);return 1;}
 private static void completeGuide(int step,net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){if(guideStep==step && (guideMode.isBlank() || guideMode.equals(mapGameMode))){guideStep++;showGuide(source);}}
 public static int removeBot(String mode,net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
  var player=Minecraft.getInstance().player;
  if(player==null||mapName.isBlank()||!mapGameModes.contains(normaliseGameMode(mode))||botSpawns.isEmpty()){
   source.sendFeedback(Component.literal("Load a map for that game with saved bot positions first."));return 0;
  }
  int id=botSpawns.keySet().stream().min(java.util.Comparator.comparingDouble(i->{var p=botSpawns.get(i);return player.distanceToSqr(p.x()+.5,p.y(),p.z()+.5);})).orElseThrow();
  Point old=botSpawns.remove(id);
  try{saveToDisk();source.sendFeedback(Component.literal("Removed Bot "+id+" from "+mapName+"."));return 1;}
  catch(IOException e){botSpawns.put(id,old);source.sendFeedback(Component.literal("Could not save bot removal."));return 0;}
 }
 public static int setBotSpawn(String requested,net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
  int id;try{id=Integer.parseInt(requested);}catch(Exception ex){id=0;}
  if(id<1||mapName.isBlank()){source.sendFeedback(Component.literal("§cUse /amap setbot <positive bot number> while editing a map."));return 0;}
  Minecraft client=Minecraft.getInstance();if(!(client.hitResult instanceof BlockHitResult hit) || hit.getType()!=net.minecraft.world.phys.HitResult.Type.BLOCK || hit.getDirection()!=net.minecraft.core.Direction.UP){source.sendFeedback(Component.literal("§cAim at the top of the floor block where the bot should stand."));return 0;}
  BlockPos p=hit.getBlockPos().relative(hit.getDirection());Point previous=botSpawns.put(id,new Point(p.getX(),p.getY(),p.getZ()));
  try{saveToDisk();source.sendFeedback(Component.literal("§aPractice Bot "+id+" spawn saved. It will only appear in solo tests."));completeGuide(mapGameMode.equals("hidenseek")?3:5,source);return 1;}
  catch(IOException ex){if(previous==null)botSpawns.remove(id);else botSpawns.put(id,previous);
   source.sendFeedback(Component.literal("§cCould not save bot spawn: "+ex.getMessage()));return 0;}
 }
 public static int setWaypoint(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
  if(mapName.isBlank()||Minecraft.getInstance().player==null){source.sendFeedback(Component.literal("§cLoad or edit an Among Us/Hide and Seek map first, then use /amap waypoint."));return 0;}
  BlockPos pos=Minecraft.getInstance().player.blockPosition();waypoint=new Point(pos.getX(),pos.getY()-1,pos.getZ());
  try{saveToDisk();source.sendFeedback(Component.literal("§aMinigame map waypoint saved for "+mapName+" at "+waypoint.x()+", "+waypoint.y()+", "+waypoint.z()+"."));if(mapGameMode.equals("hidenseek"))completeGuide(2,source);return 1;}
  catch(IOException ex){source.sendFeedback(Component.literal("§cCould not save waypoint: "+ex.getMessage()));return 0;}
 }
 public static int toggleWaypoint(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
  if(waypoint==null){source.sendFeedback(Component.literal("§cNo waypoint saved for this minigame map. Stand at the destination and use /amap waypoint first."));return 0;}
  waypointTracking=!waypointTracking;
  source.sendFeedback(Component.literal(waypointTracking?"§aMinigame map waypoint guidance enabled. Follow the arrow and beacon.":"§eWaypoint route guidance hidden."));
  return 1;
 }
 public static void completeExternalGuideStep(int step,net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){completeGuide(step,source);}
 public static int save(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
  if(mapName.isBlank()||area.isEmpty()){source.sendFeedback(Component.literal("§cNo map area to save."));return 0;}
  try{saveToDisk();recording=false;beacons=false;activeMap=mapName;source.sendFeedback(Component.literal("§aSaved "+mapName+" • "+area.size()+" floor tiles • "+tasks.size()+" tasks. Use /amap edit "+mapName+" to add more later."));completeGuide(switch(mapGameMode){case "amongus"->6;case "hidenseek"->4;case "hungergames"->7;case "hotpotato"->3;default->2;},source);return 1;}
  catch(IOException e){source.sendFeedback(Component.literal("§cMap save failed: "+e.getMessage()));return 0;}
 }
 public static int stop(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){recording=false;source.sendFeedback(Component.literal("§eMap recording stopped."));return 1;}
 public static int preview(String requested,net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
  String name=requested==null||requested.isBlank()?activeMap:requested;
  if(name.isBlank()||!load(name)){source.sendFeedback(Component.literal("§cMap not found. Use /amap list to see saved maps, or /amap save first."));return 0;}
  activeMap=safeName(name);mapName=activeMap;
  Minecraft.getInstance().execute(()->Minecraft.getInstance().gui.setScreen(new PartyMapPreviewScreen(activeMap,area.stream().toList(),tasks,mapTheme,mapGameMode)));return 1;
 }
 private static Point readPoint(JsonArray p){return p!=null&&p.size()==3?new Point(p.get(0).getAsInt(),p.get(1).getAsInt(),p.get(2).getAsInt()):null;}
 private static List<Point> readPoints(JsonArray array){
  List<Point> out=new ArrayList<>();if(array!=null)for(var v:array){JsonArray p=v.getAsJsonArray();if(p.size()==3)out.add(new Point(p.get(0).getAsInt(),p.get(1).getAsInt(),p.get(2).getAsInt()));}return out;
 }
}