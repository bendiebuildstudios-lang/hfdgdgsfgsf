#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
TMP="$(mktemp -d)";trap 'rm -rf "$TMP"' EXIT
P="$TMP/uk/bendiebuildstudios/partygames"
mkdir -p "$P" "$TMP/net/minecraft/client/gui/screens" "$TMP/net/minecraft/client/input" "$TMP/net/minecraft/client" "$TMP/net/minecraft/network/chat"
cp "$ROOT/src/main/java/uk/bendiebuildstudios/partygames/"{AmongTaskPuzzle,PartyTaskScreen}.java "$P/"
cat > "$TMP/net/minecraft/network/chat/Component.java" <<'JAVA'
package net.minecraft.network.chat;
public record Component(String text){public static Component literal(String t){return new Component(t);}}
JAVA
cat > "$TMP/net/minecraft/client/input/MouseButtonEvent.java" <<'JAVA'
package net.minecraft.client.input;
public record MouseButtonEvent(double x,double y,int button){}
JAVA
cat > "$TMP/net/minecraft/client/gui/screens/Screen.java" <<'JAVA'
package net.minecraft.client.gui.screens;
import net.minecraft.network.chat.Component;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.GuiGraphicsExtractor;
public class Screen {
 public int width=400,height=300;protected final Font font=new Font();
 public static class Font{public String plainSubstrByWidth(String s,int w){return s;}}
 public Screen(Component c){}
 public boolean isPauseScreen(){return false;}
 public void tick(){}
 public void onClose(){net.minecraft.client.Minecraft.getInstance().gui.setScreen(null);}
 public boolean mouseClicked(MouseButtonEvent e,boolean d){return false;}
 public boolean mouseDragged(MouseButtonEvent e,double dx,double dy){return false;}
 public boolean mouseReleased(MouseButtonEvent e){return false;}
 public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){}
}
JAVA
cat > "$TMP/net/minecraft/client/gui/GuiGraphicsExtractor.java" <<'JAVA'
package net.minecraft.client.gui;
import net.minecraft.network.chat.Component;
import net.minecraft.client.gui.screens.Screen;
public class GuiGraphicsExtractor {
 public int rects;
 public void fill(int x,int y,int x2,int y2,int c){if(x2<=x||y2<=y)throw new AssertionError("invalid art rectangle");rects++;}
 public void centeredText(Screen.Font f,Component c,int x,int y,int color){}
 public Pose pose(){return new Pose();}
 public static class Pose{public void pushMatrix(){}public void popMatrix(){}public void translate(float x,float y){}public void scale(float x,float y){}}
}
JAVA
cat > "$TMP/net/minecraft/client/Minecraft.java" <<'JAVA'
package net.minecraft.client;
import net.minecraft.client.gui.screens.Screen;
public class Minecraft {
 private static final Minecraft M=new Minecraft();public static Minecraft getInstance(){return M;}
 public final Gui gui=new Gui();public static final class Gui{private Screen s;public Screen screen(){return s;}public void setScreen(Screen value){s=value;}}
}
JAVA
cat > "$P/PartyMinigameState.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
final class PartyMinigameState{
 static boolean allowed=true,done;static int submissions,last;
 static int taskKind(int i){return i;}static String taskRoomLabel(int i){return "Electrical";}
 static boolean canDoAmongTasks(){return allowed;}static String localPlayerId(){return "test";}
 static boolean taskCompleted(String p,int i){return done;}
 static void completeTaskFromScreen(int i){submissions++;last=i;done=true;}
}
JAVA
cat > "$P/PartyGamesAudio.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
final class PartyGamesAudio {static void playTutorialDing(){}}
JAVA
cat > "$P/AmongTaskPuzzleTest.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.GuiGraphicsExtractor;
public class AmongTaskPuzzleTest{
 static void ok(boolean b){if(!b)throw new AssertionError();}
 static AmongTaskPuzzle model(PartyTaskScreen s)throws Exception{var f=PartyTaskScreen.class.getDeclaredField("task");f.setAccessible(true);return (AmongTaskPuzzle)f.get(s);}
 static MouseButtonEvent pos(double x,double y){return new MouseButtonEvent(200+x,150+y,0);}
 static void click(PartyTaskScreen s,double x,double y){ok(s.mouseClicked(pos(x,y),false));}
 static void drag(PartyTaskScreen s,double x,double y){ok(s.mouseDragged(pos(x,y),0,0));}
 static void release(PartyTaskScreen s,double x,double y){ok(s.mouseReleased(pos(x,y)));}
 static void ticks(PartyTaskScreen s,int n){for(int i=0;i<n;i++)s.tick();}
 static PartyTaskScreen open(int k){PartyMinigameState.allowed=true;PartyMinigameState.done=false;var s=new PartyTaskScreen(k);Minecraft.getInstance().gui.setScreen(s);return s;}
 static void done(PartyTaskScreen s,int k,int before){ok(PartyMinigameState.submissions==before+1&&PartyMinigameState.last==k&&Minecraft.getInstance().gui.screen()==null);s.tick();ok(PartyMinigameState.submissions==before+1);}
 public static void main(String[] args)throws Exception{
  var card=new AmongTaskPuzzle(1,new Random(1));ok(card.drawCard());ok(card.beginSwipe(1000));card.moveSwipe(1);ok(card.releaseSwipe(1200)==AmongTaskPuzzle.Result.TOO_FAST);
  ok(card.beginSwipe(2000));card.moveSwipe(1);ok(card.releaseSwipe(3500)==AmongTaskPuzzle.Result.TOO_SLOW);ok(card.beginSwipe(4000));card.moveSwipe(.9f);card.moveSwipe(.2f);card.moveSwipe(1);ok(card.releaseSwipe(4500)==AmongTaskPuzzle.Result.INCOMPLETE);
  for(int k=0;k<6;k++){
   int before=PartyMinigameState.submissions;var s=open(k);var p=model(s);
   var g=new GuiGraphicsExtractor();s.extractRenderState(g,200,150,0);ok(g.rects>10);
   s.width=160;s.height=90;s.extractRenderState(g,80,45,0);s.width=400;s.height=300;
   switch(k){
    case 0->{click(s,-136,-48);drag(s,136,-48+36*((p.rightRow(0)+1)%4));release(s,136,-48+36*((p.rightRow(0)+1)%4));ok(p.wires==0);
      for(int i=0;i<4;i++){click(s,-136,-48+36*i);drag(s,0,0);release(s,136,-48+36*p.rightRow(i));}}
    case 1->{click(s,-100,45);click(s,-112,-26);drag(s,112,-26);Thread.sleep(420);release(s,112,-26);}
    case 2->{click(s,0,62);ticks(s,AmongTaskPuzzle.DATA_TICKS-1);ok(PartyMinigameState.submissions==before);ticks(s,1);}
    case 3->{int wrong=(p.powerTarget+1)%8;click(s,-126+wrong*36,45);drag(s,-126+wrong*36,-51);release(s,-126+wrong*36,-51);ok(p.powerStage==0);
      click(s,-126+p.powerTarget*36,45);drag(s,-126+p.powerTarget*36,-51);release(s,-126+p.powerTarget*36,-51);ok(PartyMinigameState.submissions==before);click(s,0,0);}
    case 4->{click(s,0,68);ticks(s,20);release(s,0,68);ticks(s,100);ok(p.fuelTicks==20);
      click(s,0,68);ticks(s,AmongTaskPuzzle.FUEL_TICKS-20);ok(p.fuelStage==1&&PartyMinigameState.submissions==before);click(s,0,68);ticks(s,AmongTaskPuzzle.FUEL_TICKS);}
    case 5->{ticks(s,p.revealDuration());int wrong=(p.sequence[0]+1)%9;click(s,50+wrong%3*37,-42+wrong/3*37);ok(p.reactorLength==1&&p.reactorRevealing());
      for(int level=1;level<=5;level++){ticks(s,p.revealDuration());for(int i=0;i<level;i++){int cell=p.sequence[i];click(s,50+cell%3*37,-42+cell/3*37);}}}
   }
   done(s,k,before);
  }
  int before=PartyMinigameState.submissions;var stopped=open(2);click(stopped,0,62);ticks(stopped,10);PartyMinigameState.allowed=false;stopped.tick();ok(Minecraft.getInstance().gui.screen()==null&&PartyMinigameState.submissions==before);
  System.out.println("Six Among Us task screen interactions (actual entry points with GUI stubs), failure paths and one completion each PASS.");
 }
}
JAVA
javac -d "$TMP/classes" $(find "$TMP" -name '*.java')
java -cp "$TMP/classes" uk.bendiebuildstudios.partygames.AmongTaskPuzzleTest
