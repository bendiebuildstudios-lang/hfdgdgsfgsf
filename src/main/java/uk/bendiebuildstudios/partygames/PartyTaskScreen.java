package uk.bendiebuildstudios.partygames;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
/** Interactive task activities. A task is only reported complete after all stages. */
public final class PartyTaskScreen extends Screen {
 private final int taskIndex,step;
 public PartyTaskScreen(int taskIndex){this(taskIndex,0);}
 private PartyTaskScreen(int taskIndex,int step){super(Component.literal("Crewmate Task"));this.taskIndex=taskIndex;this.step=step;}
 private int kind(){return Math.floorMod(taskIndex,4);}
 private int required(){return switch(kind()){case 0->4;case 1->3;case 2->5;default->4;};}
 private String title(){return switch(kind()){case 0->"FIX WIRING";case 1->"CARD SWIPE";case 2->"DOWNLOAD DATA";default->"CONNECT COMPONENTS";};}
 private String instruction(){return switch(kind()){case 0->"Match each coloured wire to its terminal.";case 1->"Swipe your ID card through the reader.";case 2->"Transfer the data. Keep the terminal connected.";default->"Connect each component in the displayed sequence.";};}
 private String actionLabel(){return switch(kind()){case 0->"CONNECT NEXT WIRE";case 1->"SWIPE CARD";case 2->"DOWNLOAD DATA";default->"CONNECT COMPONENT";};}
 @Override protected void init(){int cx=width/2,cy=height/2;
  addRenderableWidget(Button.builder(Component.literal(actionLabel()),b->advance()).bounds(cx-92,cy+36,184,30).build());
  addRenderableWidget(Button.builder(Component.literal("CANCEL"),b->Minecraft.getInstance().gui.setScreen(null)).bounds(cx-48,cy+76,96,22).build());}
 private void advance(){if(step+1>=required()){PartyMinigameState.completeTaskFromScreen(taskIndex);
  if(Minecraft.getInstance().player!=null)Minecraft.getInstance().player.displayClientMessage(Component.literal("§aTask activity completed."),true);
  Minecraft.getInstance().gui.setScreen(null);}else Minecraft.getInstance().gui.setScreen(new PartyTaskScreen(taskIndex,step+1));}
 @Override public void extractRenderState(GuiGraphicsExtractor graphics,int mouseX,int mouseY,float delta){
  graphics.fill(0,0,width,height,0xE90A111B);int cx=width/2,cy=height/2;
  graphics.fill(cx-150,cy-94,cx+150,cy+110,0xFF17283A);graphics.fill(cx-150,cy-94,cx+150,cy-90,0xFF55E58B);
  graphics.centeredText(font,Component.literal(title()),cx,cy-70,0xFFFFFFFF);
  graphics.centeredText(font,Component.literal(instruction()),cx,cy-42,0xFFD8E7F5);
  graphics.centeredText(font,Component.literal("STEP "+(step+1)+" / "+required()),cx,cy-14,0xFFFFE45C);
  int bx=cx-112,by=cy+5,bw=224;graphics.fill(bx,by,bx+bw,by+10,0xFF071019);graphics.fill(bx,by,bx+bw*(step+1)/required(),by+10,0xFF55E58B);
  String room=PartyMinigameState.taskRoomLabel(taskIndex);if(!room.isBlank())graphics.centeredText(font,Component.literal("ROOM: "+room.toUpperCase(java.util.Locale.ROOT)),cx,cy+23,0xFFB8C8FF);
  super.extractRenderState(graphics,mouseX,mouseY,delta);}
 @Override public boolean isPauseScreen(){return false;}
}