package uk.bendiebuildstudios.partygames;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/** Client-side walk-paint editor. Maps are saved locally as JSON. */
public final class PartyMapEditor {
 public enum Mode { PAINT, ERASE }
 public record Point(int x,int y,int z) {}
 private static final Set<Point> area=new LinkedHashSet<>();
 private static final List<Point> tasks=new ArrayList<>();
 private static String mapName="";
 private static Mode mode=Mode.PAINT;
 private static Point lastPoint;
 private static boolean recording;
 private PartyMapEditor(){}
 private static Path directory(){return Minecraft.getInstance().gameDirectory.toPath().resolve("config/partygames/maps");}
 private static String safeName(String name){return name==null?"map":name.replaceAll("[^A-Za-z0-9_-]","_");}
 public static int create(String name,net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
  mapName=safeName(name);area.clear();tasks.clear();lastPoint=null;mode=Mode.PAINT;recording=true;
  source.sendFeedback(Component.literal("§aRecording "+mapName+". Walk to paint; use /amap save when finished."));return 1;
 }
 public static int setMode(Mode selected,net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
  if(!recording){source.sendFeedback(Component.literal("§cStart with /amap create <name>."));return 0;}
  mode=selected;lastPoint=null;source.sendFeedback(Component.literal("§eMap mode: "+selected.name().toLowerCase(Locale.ROOT)));return 1;
 }
 public static void tick(){
  if(!recording||Minecraft.getInstance().player==null)return;
  BlockPos p=Minecraft.getInstance().player.blockPosition();Point point=new Point(p.getX(),p.getY(),p.getZ());
  if(point.equals(lastPoint))return;lastPoint=point;
  if(mode==Mode.PAINT){if(area.size()<12000)area.add(point);}else area.remove(point);
 }
 public static int setTask(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
  if(!recording||Minecraft.getInstance().player==null){source.sendFeedback(Component.literal("§cStart a map first."));return 0;}
  BlockPos p=Minecraft.getInstance().player.blockPosition();Point point=new Point(p.getX(),p.getY(),p.getZ());
  if(!tasks.contains(point))tasks.add(point);
  source.sendFeedback(Component.literal("§aTask location "+tasks.size()+" added."));return 1;
 }
 public static int fill(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
  if(!recording||area.isEmpty()){source.sendFeedback(Component.literal("§cPaint an outline first."));return 0;}
  int minX=area.stream().mapToInt(Point::x).min().orElse(0),maxX=area.stream().mapToInt(Point::x).max().orElse(0);
  int minZ=area.stream().mapToInt(Point::z).min().orElse(0),maxZ=area.stream().mapToInt(Point::z).max().orElse(0);
  int y=area.stream().mapToInt(Point::y).min().orElse(0);long count=(long)(maxX-minX+1)*(maxZ-minZ+1);
  if(count>12000){source.sendFeedback(Component.literal("§cFill is limited to 12,000 tiles."));return 0;}
  for(int x=minX;x<=maxX;x++)for(int z=minZ;z<=maxZ;z++)area.add(new Point(x,y,z));
  source.sendFeedback(Component.literal("§aFilled "+count+" tiles."));return 1;
 }
 public static int outline(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
  if(!recording||area.isEmpty()){source.sendFeedback(Component.literal("§cPaint two points first."));return 0;}
  int minX=area.stream().mapToInt(Point::x).min().orElse(0),maxX=area.stream().mapToInt(Point::x).max().orElse(0);
  int minZ=area.stream().mapToInt(Point::z).min().orElse(0),maxZ=area.stream().mapToInt(Point::z).max().orElse(0);
  int y=area.stream().mapToInt(Point::y).min().orElse(0);
  for(int x=minX;x<=maxX;x++){area.add(new Point(x,y,minZ));area.add(new Point(x,y,maxZ));}
  for(int z=minZ;z<=maxZ;z++){area.add(new Point(minX,y,z));area.add(new Point(maxX,y,z));}
  source.sendFeedback(Component.literal("§aOutlined the map bounds."));return 1;
 }
 public static int save(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
  if(mapName.isBlank()||area.isEmpty()){source.sendFeedback(Component.literal("§cNo map area to save."));return 0;}
  try{
   Files.createDirectories(directory());JsonObject root=new JsonObject();root.addProperty("name",mapName);
   JsonArray cells=new JsonArray();for(Point p:area){JsonArray a=new JsonArray();a.add(p.x());a.add(p.y());a.add(p.z());cells.add(a);}
   JsonArray markers=new JsonArray();for(Point p:tasks){JsonArray a=new JsonArray();a.add(p.x());a.add(p.y());a.add(p.z());markers.add(a);}
   root.add("area",cells);root.add("tasks",markers);
   Files.writeString(directory().resolve(mapName+".json"),root.toString(),StandardCharsets.UTF_8);
   recording=false;source.sendFeedback(Component.literal("§aSaved "+mapName+" • "+area.size()+" tiles • "+tasks.size()+" tasks."));return 1;
  }catch(IOException e){source.sendFeedback(Component.literal("§cMap save failed: "+e.getMessage()));return 0;}
 }
 public static int stop(net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){recording=false;source.sendFeedback(Component.literal("§eMap recording stopped."));return 1;}
 public static int preview(String name,net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source){
  try{
   JsonObject root=JsonParser.parseString(Files.readString(directory().resolve(safeName(name)+".json"),StandardCharsets.UTF_8)).getAsJsonObject();
   List<Point> cells=readPoints(root.getAsJsonArray("area")),markers=readPoints(root.getAsJsonArray("tasks"));
   Minecraft.getInstance().execute(()->Minecraft.getInstance().gui.setScreen(new PartyMapPreviewScreen(name,cells,markers)));return 1;
  }catch(Exception e){source.sendFeedback(Component.literal("§cMap not found. Save it first with /amap save."));return 0;}
 }
 private static List<Point> readPoints(JsonArray array){
  List<Point> out=new ArrayList<>();if(array!=null)for(var v:array){JsonArray p=v.getAsJsonArray();if(p.size()==3)out.add(new Point(p.get(0).getAsInt(),p.get(1).getAsInt(),p.get(2).getAsInt()));}return out;
 }
}