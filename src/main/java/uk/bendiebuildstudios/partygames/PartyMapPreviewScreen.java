package uk.bendiebuildstudios.partygames;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Top-down 2D preview for a saved local map. */
public final class PartyMapPreviewScreen extends Screen {
 private final String mapName;
 private final List<PartyMapEditor.Point> cells,tasks;
 private final String theme,gameMode;
 public PartyMapPreviewScreen(String name,List<PartyMapEditor.Point> cells,List<PartyMapEditor.Point> tasks,String theme,String gameMode){
  super(Component.literal("Map Preview: "+name));this.mapName=name;this.cells=List.copyOf(cells);this.tasks=List.copyOf(tasks);this.theme=theme;this.gameMode=gameMode;
 }
 @Override public void extractRenderState(GuiGraphicsExtractor g,int mouseX,int mouseY,float delta){
  g.fill(0,0,width,height,0xFF101827);
  g.centeredText(font,Component.literal("MAP PREVIEW • "+mapName),width/2,18,0xFFFFD84D);
  g.centeredText(font,Component.literal(cells.size()+" tiles • "+tasks.size()+" tasks • "+(theme.isBlank()?"No theme":theme)+" • "+(gameMode.isBlank()?"No game mode":gameMode)),width/2,36,0xFFE0E7FF);
  if(!cells.isEmpty()){
   int minX=cells.stream().mapToInt(PartyMapEditor.Point::x).min().orElse(0),maxX=cells.stream().mapToInt(PartyMapEditor.Point::x).max().orElse(0);
   int minZ=cells.stream().mapToInt(PartyMapEditor.Point::z).min().orElse(0),maxZ=cells.stream().mapToInt(PartyMapEditor.Point::z).max().orElse(0);
   int sx=Math.max(1,maxX-minX+1),sz=Math.max(1,maxZ-minZ+1),cell=Math.max(1,Math.min(18,Math.min((width-80)/sx,(height-110)/sz)));
   int left=(width-sx*cell)/2,top=(height-sz*cell)/2+12;
   g.fill(left-4,top-4,left+sx*cell+4,top+sz*cell+4,0xFF34415A);
   for(var p:cells){int x=left+(p.x()-minX)*cell,z=top+(p.z()-minZ)*cell;g.fill(x,z,x+cell-1,z+cell-1,0xFF5B9A73);g.fill(x,z,x+cell-1,z+1,0xFFB7FFD0);g.fill(x,z+cell-1,x+cell-1,z+cell,0xFFB7FFD0);g.fill(x,z,x+1,z+cell-1,0xFFB7FFD0);g.fill(x+cell-1,z,x+cell,z+cell-1,0xFFB7FFD0);}
   for(var p:tasks)g.fill(left+(p.x()-minX)*cell+Math.max(0,cell/4),top+(p.z()-minZ)*cell+Math.max(0,cell/4),left+(p.x()-minX+1)*cell-Math.max(0,cell/4),top+(p.z()-minZ+1)*cell-Math.max(0,cell/4),0xFFFFD84D);
  }
  g.centeredText(font,Component.literal("GREEN = PLAY AREA • YELLOW = TASK • ESC TO CLOSE"),width/2,height-28,0xFFE0E7FF);
  super.extractRenderState(g,mouseX,mouseY,delta);
 }
 @Override public boolean keyPressed(net.minecraft.client.input.KeyEvent event){
  if(event.key()==256){Minecraft.getInstance().gui.setScreen(null);return true;}return super.keyPressed(event);
 }
 @Override public boolean isPauseScreen(){return false;}
}