package uk.bendiebuildstudios.partygames;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** A transparent live fitting panel. The actual first-person items remain visible behind it. */
final class PartyRideSaberFitScreen extends Screen {
    private record Button(int x,int y,int w,int h,Runnable action){}
    private final List<Button> buttons=new ArrayList<>();
    private boolean deadpool,rotation;private int side;private String notice="Changes save immediately.";
    PartyRideSaberFitScreen(boolean deadpool,int side){super(Component.literal("Rhythm Ride Saber Fit"));this.deadpool=deadpool;this.side=side==1?1:0;}
    boolean deadpool(){return deadpool;}
    private static String f(double v){return String.format(Locale.ROOT,"%+.2f",v);}
    private void label(GuiGraphicsExtractor g,String text,int x,int y,int color,int max){g.centeredText(font,Component.literal(font.plainSubstrByWidth(text,Math.max(1,max))),x,y,color);}
    private void button(GuiGraphicsExtractor g,String text,int x,int y,int w,int h,boolean active,int mx,int my,Runnable action){QuickDuelUi.stone(g,font.plainSubstrByWidth(text,Math.max(1,w-5)),x,y,w,h,active,QuickDuelUi.hit(mx,my,x,y,w,h));buttons.add(new Button(x,y,w,h,action));}
    private boolean update(RideSaberFitData.Fit value){boolean ok=RideSaberFits.set(deadpool,side,value);notice=ok?"Saved "+(side==0?"red/left":"blue/right")+" fit.":"Could not save fit; previous values kept.";return ok;}
    private void move(double x,double y,double z,double scale){update(RideSaberFits.get(deadpool,side).shift(x,y,z,scale));}
    private void rotate(double pitch,double yaw,double roll){update(RideSaberFits.get(deadpool,side).rotate(pitch,yaw,roll));}
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
        buttons.clear();
        // No opaque full-screen background: the world and renderer's two hands remain visible.
        // Synthetic and third-person items use the same HUD fallback as real ride gameplay.
        PartyRhythmRideCosmetics.previewHud(g);
        int w=Math.max(100,Math.min(290,width-12)),x=(width-w)/2,center=width/2;
        int row=Math.max(10,Math.min(18,(height-64)/9)),y=5,half=(w-4)/2;
        int panelH=8*(row+2)+49;g.fill(x-3,y-2,x+w+3,y+panelH,0xb8151829);
        label(g,"SABER POSITION / SCALE",center,y,0xfff1f8ff,w);y+=12;
        button(g,"GENERAL",x,y,half,row,!deadpool,mx,my,()->{deadpool=false;notice="General saber fit.";});
        button(g,"DEADPOOL",x+half+4,y,half,row,deadpool,mx,my,()->{deadpool=true;notice="Deadpool katana fit.";});y+=row+2;
        button(g,"RED • LEFT",x,y,half,row,side==0,mx,my,()->{side=0;notice="Editing left hand.";});
        button(g,"BLUE • RIGHT",x+half+4,y,half,row,side==1,mx,my,()->{side=1;notice="Editing right hand.";});y+=row+2;
        button(g,"POSITION",x,y,half,row,!rotation,mx,my,()->rotation=false);button(g,"ROTATION",x+half+4,y,half,row,rotation,mx,my,()->rotation=true);y+=row+2;
        var f=RideSaberFits.get(deadpool,side);int bw=Math.max(29,(w-12)/3),right=x+w-bw;
        if(!rotation){
        button(g,"← LEFT",x,y,bw,row,false,mx,my,()->move(-.05,0,0,0));label(g,"X "+f(f.x()),center,y+(row-8)/2,0xffdce9ff,w-2*bw-4);button(g,"RIGHT →",right,y,bw,row,false,mx,my,()->move(.05,0,0,0));y+=row+2;
        button(g,"↓ DOWN",x,y,bw,row,false,mx,my,()->move(0,-.05,0,0));label(g,"Y "+f(f.y()),center,y+(row-8)/2,0xffdce9ff,w-2*bw-4);button(g,"UP ↑",right,y,bw,row,false,mx,my,()->move(0,.05,0,0));y+=row+2;
        button(g,"FORWARD",x,y,bw,row,false,mx,my,()->move(0,0,-.05,0));label(g,"Z "+f(f.z()),center,y+(row-8)/2,0xffdce9ff,w-2*bw-4);button(g,"BACK",right,y,bw,row,false,mx,my,()->move(0,0,.05,0));y+=row+2;
        button(g,"SHRINK",x,y,bw,row,false,mx,my,()->move(0,0,0,-.1));label(g,String.format(Locale.ROOT,"%.2fx",f.scale()),center,y+(row-8)/2,0xffdce9ff,w-2*bw-4);button(g,"GROW",right,y,bw,row,false,mx,my,()->move(0,0,0,.1));y+=row+2;
        }else{
        button(g,"PITCH −",x,y,bw,row,false,mx,my,()->rotate(-5,0,0));label(g,"P "+Math.round(f.pitch())+"°",center,y+(row-8)/2,0xffdce9ff,w-2*bw-4);button(g,"PITCH +",right,y,bw,row,false,mx,my,()->rotate(5,0,0));y+=row+2;
        button(g,"YAW −",x,y,bw,row,false,mx,my,()->rotate(0,-5,0));label(g,"Y "+Math.round(f.yaw())+"°",center,y+(row-8)/2,0xffdce9ff,w-2*bw-4);button(g,"YAW +",right,y,bw,row,false,mx,my,()->rotate(0,5,0));y+=row+2;
        button(g,"ROLL −",x,y,bw,row,false,mx,my,()->rotate(0,0,-5));label(g,"R "+Math.round(f.roll())+"°",center,y+(row-8)/2,0xffdce9ff,w-2*bw-4);button(g,"ROLL +",right,y,bw,row,false,mx,my,()->rotate(0,0,5));y+=row+2;
        button(g,"FLIP 180°",x,y,w,row,false,mx,my,()->rotate(0,180,0));y+=row+2;
        }
        button(g,"MIRROR OTHER",x,y,half,row,false,mx,my,()->{boolean ok=RideSaberFits.mirror(deadpool,side);notice=ok?"Mirrored the other hand.":"Could not save mirrored fit.";});
        button(g,"RESET HAND",x+half+4,y,half,row,false,mx,my,()->update(RideSaberFitData.DEFAULT));y+=row+2;
        label(g,notice,center,y,0xffffd66e,w);y+=11;
        label(g,rotation?"Pitch tilts, yaw turns, roll spins.":"Forward = away, Back = closer",center,y,0xffc1d4e8,w);y+=11;
        button(g,"DONE",x+half/2,y,half,row,true,mx,my,this::onClose);
        super.extractRenderState(g,mx,my,delta);
    }
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean doubleClick){if(e.button()==0)for(int i=buttons.size()-1;i>=0;i--){Button b=buttons.get(i);if(QuickDuelUi.hit(e.x(),e.y(),b.x(),b.y(),b.w(),b.h())){buttons.clear();b.action().run();return true;}}return super.mouseClicked(e,doubleClick);}
    @Override public void onClose(){Minecraft.getInstance().gui.setScreen(null);}
    @Override public boolean isPauseScreen(){return false;}
}
