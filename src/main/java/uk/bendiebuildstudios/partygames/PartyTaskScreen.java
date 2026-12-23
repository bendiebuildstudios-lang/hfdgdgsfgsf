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
 private String[] wireColours(){return new String[]{"RED","BLUE","YELLOW","GREEN"};}
 private String expectedWire(){return wireColours()[Math.floorMod(taskIndex+step,4)];}
 private String instruction(){return switch(kind()){case 0->"Connect the "+expectedWire()+" wire to its matching terminal.";case 1->"Insert, swipe and remove your ID card.";case 2->"Transfer the data and verify the downloaded file.";default->"Connect power, data, calibrate, then confirm.";};}
 private String actionLabel(){return switch(kind()){
  case 0->"CONNECT "+expectedWire();
  case 1->new String[]{"INSERT CARD","SWIPE CARD","REMOVE CARD"}[Math.min(step,2)];
  case 2->new String[]{"CONNECT TERMINAL","DOWNLOAD 25%","DOWNLOAD 50%","DOWNLOAD 75%","VERIFY FILE"}[Math.min(step,4)];
  default->new String[]{"CONNECT POWER","CONNECT DATA","CALIBRATE","CONFIRM"}[Math.min(step,3)];
 };}
 @Override protected void init(){int cx=width/2,cy=height/2;
  if(kind()==0){
   String[] colours=wireColours();
   for(int i=0;i<colours.length;i++){final int wire=i;
    addRenderableWidget(Button.builder(Component.literal(colours[i]),b->chooseWire(wire)).bounds(cx-150+i*76,cy+36,70,30).build());}
  }else addRenderableWidget(Button.builder(Component.literal(actionLabel()),b->advance()).bounds(cx-92,cy+36,184,30).build());
  addRenderableWidget(Button.builder(Component.literal("CANCEL"),b->Minecraft.getInstance().gui.setScreen(null)).bounds(cx-48,cy+76,96,22).build());}
 private void advance(){if(step+1>=required()){finishTask();}else Minecraft.getInstance().gui.setScreen(new PartyTaskScreen(taskIndex,step+1));}
 private void chooseWire(int wire){
  if(wire!=Math.floorMod(taskIndex+step,4)){
   if(Minecraft.getInstance().player!=null)Minecraft.getInstance().player.sendSystemMessage(Component.literal("§cWrong wire. Match the colours and try again."));
   Minecraft.getInstance().gui.setScreen(new PartyTaskScreen(taskIndex,0));return;
  }
  advance();
 }
 private void finishTask(){
  PartyMinigameState.completeTaskFromScreen(taskIndex);
  if(Minecraft.getInstance().player!=null)Minecraft.getInstance().player.sendSystemMessage(Component.literal("§aTask activity completed."));
  Minecraft.getInstance().gui.setScreen(null);
 }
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