package uk.bendiebuildstudios.partygames;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/** Fortnite item guessing game, local-only. Uses the user's recovered historical item catalog. */
final class FortniteArcadeAkinatorScreen extends Screen {
    private static final int BG=0xff121a37,PANEL=0xff22305d,PURPLE=0xff8462e4,WHITE=0xfff4f5ff,
            PALE=0xffbbc8ef,GREEN=0xff2e935f,RED=0xffbc495c,GOLD=0xfff1c75c;
    private record Action(int x,int y,int width,int height,Runnable run){}
    private final ArrayList<Action> actions=new ArrayList<>();
    private FortniteArcadeAkinatorRules.Game game=new FortniteArcadeAkinatorRules.Game();
    private FortniteArcadeAkinatorScreen(){super(Component.literal("Fortnite Akinator"));}
    static void open(){Minecraft.getInstance().gui.setScreen(new FortniteArcadeAkinatorScreen());}
    static void open(int id){if(id==52)open();}
    private void cue(String sound){FortniteArcadeAudio.play(sound);}
    private void reset(){game=new FortniteArcadeAkinatorRules.Game();cue("click");}
    private void answer(FortniteArcadeAkinatorRules.Reply reply){if(game.answer(reply))cue("click");}
    private void undo(){if(game.undo())cue("click");}
    private void confirm(){if(game.confirm())cue("win");}
    private void reject(){if(game.reject())cue(game.exhausted()?"bad":"click");}
    private void fill(GuiGraphicsExtractor g,int x,int y,int w,int h,int color){if(w>0&&h>0)g.fill(x,y,x+w,y+h,color);}
    private void text(GuiGraphicsExtractor g,String s,int x,int y,int color){g.centeredText(font,Component.literal(s),x,y,color);}
    private void wrapped(GuiGraphicsExtractor g,String s,int cx,int y,int maxWidth,int color){
        String remaining=s;
        for(int i=0;i<3&&!remaining.isBlank();i++){
            String part=font.plainSubstrByWidth(remaining,maxWidth);
            if(part.length()<remaining.length()&&part.lastIndexOf(' ')>0)part=part.substring(0,part.lastIndexOf(' '));
            if(part.isBlank())break;
            text(g,part,cx,y+i*12,color);remaining=remaining.substring(part.length()).strip();
        }
    }
    private void button(GuiGraphicsExtractor g,String label,int x,int y,int w,int h,int color,boolean enabled,Runnable action){
        fill(g,x,y,w,h,enabled?color:0xff434b67);fill(g,x,y,w,1,enabled?0xffb4b0ff:0xff67728d);
        text(g,font.plainSubstrByWidth(label,Math.max(5,w-6)),x+w/2,y+(h-8)/2,enabled?WHITE:0xffa4aec2);
        if(enabled)actions.add(new Action(x,y,w,h,action));
    }
    private void portrait(GuiGraphicsExtractor g,int cx,int cy,int size){
        int s=Math.max(1,size/9),x=cx-9*s/2,y=cy-9*s/2;
        // Pixel-art fortune teller: original geometric avatar, no external asset.
        fill(g,x+s,y,7*s,s,0xffb393f4);fill(g,x,y+s,9*s,2*s,PURPLE);
        fill(g,x+s,y+3*s,7*s,3*s,0xffdfb58d);fill(g,x+s,y+4*s,2*s,s,0xff3b2737);fill(g,x+6*s,y+4*s,2*s,s,0xff3b2737);
        fill(g,x+2*s,y+5*s,5*s,s,0xff4e293d);fill(g,x+3*s,y+5*s,3*s,Math.max(1,s/2),0xfff5cf9c);
        fill(g,x+2*s,y+6*s,5*s,s,0xff9a76dc);fill(g,x+s,y+7*s,7*s,2*s,PURPLE);fill(g,x+4*s,y+7*s,s,2*s,GOLD);
        fill(g,x+4*s,y+s,s,s,GOLD);
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float dt){
        actions.clear();fill(g,0,0,width,height,BG);fill(g,0,0,width,32,0xff202d59);fill(g,0,31,width,2,PURPLE);
        text(g,"FORTNITE AKINATOR",width/2,6,WHITE);
        text(g,"Weapons • items • consumables • powers",width/2,19,PALE);
        int panelW=Math.max(120,Math.min(420,width-16)),x=(width-panelW)/2,cx=width/2;
        int panelY=40,footerY=height-23;
        int portraitSize=height>=225?Math.max(23,Math.min(62,height/5)):0,portraitY=panelY+portraitSize/2+4;
        if(portraitSize>0)portrait(g,cx,portraitY,portraitSize);
        int statY=panelY+portraitSize+(portraitSize>0?12:2),questionY=statY+17;
        text(g,"QUESTIONS "+game.answered()+"   •   MATCHES "+game.possible()+" OF "+FortniteArcadeAkinatorRules.ITEMS.length,cx,statY,PALE);
        int controlsY=footerY-51,panelHeight=Math.max(32,controlsY-questionY-4);
        fill(g,x,questionY-4,panelW,panelHeight,PANEL);fill(g,x,questionY-4,3,panelHeight,PURPLE);
        if(game.won()){
            text(g,"I KNEW IT!",cx,questionY+3,GREEN);
            wrapped(g,game.guessName(),cx,questionY+17,panelW-12,GOLD);
            text(g,"Play again and choose another item.",cx,controlsY-14,PALE);
            button(g,"PLAY AGAIN",x,controlsY,panelW,25,GREEN,true,this::reset);
        }else if(game.exhausted()){
            text(g,"YOU GOT ME!",cx,questionY+3,GOLD);
            wrapped(g,"No matching items left in this catalog. Go back or try another item.",cx,questionY+17,panelW-12,WHITE);
            button(g,"PLAY AGAIN",x,controlsY,panelW,25,PURPLE,true,this::reset);
        }else if(game.guessing()){
            text(g,game.possible()==1?"ONE MATCHING ITEM":"MY NEXT POSSIBLE MATCH",cx,questionY+3,PALE);
            wrapped(g,game.guessName(),cx,questionY+17,panelW-12,GOLD);
            int w=(panelW-5)/2;
            button(g,"YES, THAT'S IT",x,controlsY,w,24,GREEN,true,this::confirm);
            button(g,"NO, TRY NEXT",x+w+5,controlsY,panelW-w-5,24,RED,true,this::reject);
            if(game.canKeepAsking())button(g,"KEEP ASKING",x,controlsY+27,panelW,18,PANEL,true,()->{game.keepAsking();cue("click");});
        }else{
            wrapped(g,FortniteArcadeAkinatorRules.question(game.currentQuestion()),cx,questionY+7,panelW-12,WHITE);
            int w=(panelW-8)/3;
            button(g,"YES",x,controlsY,w,24,GREEN,true,()->answer(FortniteArcadeAkinatorRules.Reply.YES));
            button(g,"NO",x+w+4,controlsY,w,24,RED,true,()->answer(FortniteArcadeAkinatorRules.Reply.NO));
            button(g,"NOT SURE",x+2*(w+4),controlsY,panelW-2*(w+4),24,0xff505b78,true,()->answer(FortniteArcadeAkinatorRules.Reply.UNKNOWN));
            button(g,"GUESS NOW ("+game.possible()+" MATCHES)",x,controlsY+27,panelW,18,PANEL,true,()->{game.guessNow();cue("click");});
        }
        int w=(panelW-8)/3;
        button(g,"ARCADE",x,footerY,w,18,PANEL,true,FortniteArcadeHub::open);
        button(g,"UNDO",x+w+4,footerY,w,18,PANEL,game.canUndo(),this::undo);
        button(g,"RESTART",x+2*(w+4),footerY,panelW-2*(w+4),18,PANEL,true,this::reset);
        super.extractRenderState(g,mx,my,dt);
    }
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean dbl){
        if(e.button()==0)for(int i=actions.size()-1;i>=0;i--){
            Action a=actions.get(i);if(e.x()>=a.x()&&e.x()<a.x()+a.width()&&e.y()>=a.y()&&e.y()<a.y()+a.height()){a.run().run();return true;}
        }
        return super.mouseClicked(e,dbl);
    }
    @Override public boolean keyPressed(KeyEvent e){
        int key=e.key();
        if(key==GLFW.GLFW_KEY_BACKSPACE){undo();return true;}
        if(key==GLFW.GLFW_KEY_Y){if(game.guessing())confirm();else answer(FortniteArcadeAkinatorRules.Reply.YES);return true;}
        if(key==GLFW.GLFW_KEY_N){if(game.guessing())reject();else answer(FortniteArcadeAkinatorRules.Reply.NO);return true;}
        if(key==GLFW.GLFW_KEY_U){answer(FortniteArcadeAkinatorRules.Reply.UNKNOWN);return true;}
        return super.keyPressed(e);
    }
    @Override public void onClose(){FortniteArcadeHub.open();}
    @Override public boolean isPauseScreen(){return false;}
}
