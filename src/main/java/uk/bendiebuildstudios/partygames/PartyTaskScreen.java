package uk.bendiebuildstudios.partygames;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import java.util.Random;

/** Original station panels, with real drag/hold/selection interactions. */
public final class PartyTaskScreen extends Screen {
    private static final int INK=0xff111b29,CASE=0xff425165,EDGE=0xff788c9d,PANEL=0xff253447,DARK=0xff142331,
            WHITE=0xffeff9ff,MINT=0xff62e8ae,GOLD=0xffffd36e,RED=0xffff777f,BLUE=0xff72c2ff;
    private static final int[] WIRE={0xfff65c61,0xff69aaf7,GOLD,MINT};
    private final int index;
    private final AmongTaskPuzzle task;
    private int warning,reactorTap=-1,tapTicks;
    private String feedback="";
    private boolean submitted;
    private double pointerX,pointerY;
    public PartyTaskScreen(int index){
        super(Component.literal("Crew station"));
        this.index=index;task=new AmongTaskPuzzle(PartyMinigameState.taskKind(index),new Random());
    }
    static String titleFor(int index){return AmongTaskPuzzle.Kind.values()[Math.floorMod(PartyMinigameState.taskKind(index),6)].title;}
    @Override public boolean isPauseScreen(){return false;}
    private float uiScale(){return Math.max(.20f,Math.min(1f,Math.min((width-8)/360f,(height-8)/250f)));}
    private double lx(double x){return (x-width/2.0)/uiScale();}
    private double ly(double y){return (y-height/2.0)/uiScale();}
    private static long clock(){return System.nanoTime()/1_000_000L;}
    @Override public void tick(){
        if(!PartyMinigameState.canDoAmongTasks()||PartyMinigameState.taskCompleted(PartyMinigameState.localPlayerId(),index)){
            if(Minecraft.getInstance().gui.screen()==this)onClose();return;
        }
        if(warning>0)warning--;if(tapTicks>0)tapTicks--;
        apply(task.tick());
    }
    private void apply(AmongTaskPuzzle.Result result){
        switch(result){
            case NONE->{}
            case PROGRESS->{warning=0;PartyGamesAudio.playTutorialDing();}
            case COMPLETE->{
                if(submitted)return;submitted=true;
                if(PartyMinigameState.canDoAmongTasks()&&!PartyMinigameState.taskCompleted(PartyMinigameState.localPlayerId(),index)){
                    PartyGamesAudio.playTutorialDing();PartyMinigameState.completeTaskFromScreen(index);
                }
                if(Minecraft.getInstance().gui.screen()==this)Minecraft.getInstance().gui.setScreen(null);
            }
            case WRONG->warn(task.kind==AmongTaskPuzzle.Kind.REACTOR?"Sequence incorrect. Watch again.":task.kind==AmongTaskPuzzle.Kind.POWER?"Move the highlighted power slider.":"Wrong socket. Match its symbol.");
            case TOO_FAST->warn("TOO FAST — swipe more slowly.");
            case TOO_SLOW->warn("TOO SLOW — swipe at a steady speed.");
            case INCOMPLETE->warn(task.kind==AmongTaskPuzzle.Kind.CARD?"Swipe all the way across.":task.kind==AmongTaskPuzzle.Kind.POWER?"Move the slider to the top.":"Release on a matching socket.");
        }
    }
    private void warn(String text){feedback=text;warning=38;}
    private static boolean inside(double x,double y,int x0,int y0,int x1,int y1){return x>=x0&&x<=x1&&y>=y0&&y<=y1;}
    private int wireRow(double y){for(int i=0;i<4;i++)if(Math.abs(y-(-48+36*i))<=13)return i;return -1;}
    private int powerChannel(double x){for(int i=0;i<8;i++)if(Math.abs(x-(-126+i*36))<=15)return i;return -1;}
    private int reactorCell(double x,double y){for(int i=0;i<9;i++)if(Math.abs(x-(50+i%3*37))<=16&&Math.abs(y-(-42+i/3*37))<=16)return i;return -1;}
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean twice){
        if(e.button()!=0||submitted||!PartyMinigameState.canDoAmongTasks())return false;
        double x=lx(e.x()),y=ly(e.y());pointerX=x;pointerY=y;
        switch(task.kind){
            case WIRES->{int row=wireRow(y);if(x>=-157&&x<=-115&&task.beginWire(row)){warning=0;return true;}}
            case CARD->{if(task.cardStage==0&&inside(x,y,-150,22,-55,82)){task.drawCard();warning=0;return true;}
                if(task.cardStage==1&&inside(x,y,-137,-57,-84,-6)&&task.beginSwipe(clock())){warning=0;return true;}}
            case DATA->{if(inside(x,y,-72,48,72,81)&&task.startDownload()){warning=0;return true;}}
            case POWER->{if(task.powerStage==1){if(inside(x,y,-66,-17,66,39)){apply(task.acceptPower());return true;}}
                else if(inside(x,y,-148,33,148,59)){int channel=powerChannel(x);if(task.beginPower(channel)){warning=0;return true;}}}
            case FUEL->{if(inside(x,y,-83,52,83,84)&&task.beginFuel()){warning=0;return true;}}
            case REACTOR->{int cell=reactorCell(x,y);if(cell>=0&&!task.reactorRevealing()){reactorTap=cell;tapTicks=6;apply(task.reactorPress(cell));return true;}}
        }
        return super.mouseClicked(e,twice);
    }
    @Override public boolean mouseDragged(MouseButtonEvent e,double dx,double dy){
        if(e.button()!=0||submitted)return false;
        pointerX=lx(e.x());pointerY=ly(e.y());
        if(task.wireStart>=0)return true;
        if(task.swipe){task.moveSwipe((float)((pointerX+112)/224));return true;}
        if(task.powerActive>=0){task.movePower((float)((45-pointerY)/96));return true;}
        if(task.fuelHeld)return true;
        return super.mouseDragged(e,dx,dy);
    }
    @Override public boolean mouseReleased(MouseButtonEvent e){
        if(e.button()!=0)return false;
        pointerX=lx(e.x());pointerY=ly(e.y());
        if(task.wireStart>=0){apply(task.releaseWire(pointerX>=115&&pointerX<=157?wireRow(pointerY):-1));return true;}
        if(task.swipe){task.moveSwipe((float)((pointerX+112)/224));apply(task.releaseSwipe(clock()));return true;}
        if(task.powerActive>=0){task.movePower((float)((45-pointerY)/96));apply(task.releasePower());return true;}
        if(task.fuelHeld){task.releaseFuel();return true;}
        return super.mouseReleased(e);
    }
    private void rect(GuiGraphicsExtractor g,int x,int y,int w,int h,int c){if(w>0&&h>0)g.fill(x,y,x+w,y+h,c);}
    private void label(GuiGraphicsExtractor g,String text,int x,int y,int c){
        g.centeredText(font,Component.literal(font.plainSubstrByWidth(text,330)),x,y-4,c);
    }
    private void border(GuiGraphicsExtractor g,int x,int y,int w,int h,int c){
        rect(g,x,y,w,2,c);rect(g,x,y+h-2,w,2,c);rect(g,x,y,2,h,c);rect(g,x+w-2,y,2,h,c);
    }
    private void button(GuiGraphicsExtractor g,int x,int y,int w,int h,int color,String text){
        rect(g,x,y,w,h,DARK);rect(g,x+2,y+2,w-4,h-5,color);rect(g,x+2,y+h-4,w-4,2,0xff1d2a3b);
        label(g,text,x+w/2,y+h/2,INK);
    }
    private void wire(GuiGraphicsExtractor g,int x0,int y0,int x1,int y1,int color){
        int steps=30;
        int prevX=x0,prevY=y0;
        for(int i=1;i<=steps;i++){double t=i/(double)steps,curve=t*t*(3-2*t);int x=(int)Math.round(x0+(x1-x0)*t),y=(int)Math.round(y0+(y1-y0)*curve);
            rect(g,Math.min(prevX,x)-2,Math.min(prevY,y)-2,Math.abs(x-prevX)+5,Math.abs(y-prevY)+5,INK);
            rect(g,Math.min(prevX,x)-1,Math.min(prevY,y)-1,Math.abs(x-prevX)+3,Math.abs(y-prevY)+3,color);prevX=x;prevY=y;
        }
    }
    private void wiring(GuiGraphicsExtractor g){
        rect(g,-161,-70,322,143,DARK);border(g,-161,-70,322,143,EDGE);
        for(int i=0;i<4;i++)if(task.wireDone(i))wire(g,-116,-48+i*36,116,-48+task.rightRow(i)*36,WIRE[i]);
        if(task.wireStart>=0){int i=task.wireStart;wire(g,-116,-48+i*36,(int)Math.max(-158,Math.min(158,pointerX)),(int)Math.max(-69,Math.min(72,pointerY)),WIRE[i]);}
        for(int i=0;i<4;i++){int y=-48+i*36,other=task.right[i];rect(g,-158,y-13,42,26,EDGE);rect(g,116,y-13,42,26,EDGE);
            button(g,-155,y-10,37,20,WIRE[i],String.valueOf((char)('A'+i)));
            button(g,118,y-10,37,20,WIRE[other],String.valueOf((char)('A'+other)));
        }
    }
    private void card(GuiGraphicsExtractor g){
        rect(g,-152,-66,304,76,CASE);border(g,-152,-66,304,76,EDGE);rect(g,-126,-46,252,36,DARK);border(g,-126,-46,252,36,INK);
        for(int i=-104;i<=104;i+=26)label(g,">",i,-27,0xff788b9f);
        if(task.cardStage==0){
            rect(g,-150,22,95,62,0xff6d4a36);border(g,-150,22,95,62,0xffa68165);
            rect(g,-138,26,72,43,0xffe9ebd8);rect(g,-134,30,16,18,BLUE);rect(g,-110,31,36,4,CASE);rect(g,-110,38,30,3,EDGE);
            label(g,"TAKE CARD",-102,75,WHITE);
        }else{
            int x=-112+(int)(224*task.swipePosition);
            rect(g,x-22,-44,44,31,0xffe9ebd8);rect(g,x-18,-40,12,16,BLUE);rect(g,x-1,-39,18,4,CASE);rect(g,x-1,-32,16,3,EDGE);rect(g,x-18,-19,34,3,INK);
            label(g,"DRAG LEFT TO RIGHT",0,37,WHITE);rect(g,-116,51,232,6,DARK);rect(g,-116,51,(int)(232*task.swipePosition),6,MINT);
        }
        label(g,task.swipe?"SWIPING":task.cardStage==0?"INSERT ID CARD":"READY",0,-57,task.swipe?GOLD:MINT);
    }
    private void folder(GuiGraphicsExtractor g,int x,int y,int c){rect(g,x,y,26,8,c);rect(g,x,y+8,62,37,c);rect(g,x+3,y+15,56,26,0xffb7793e);rect(g,x+7,y+15,48,4,GOLD);}
    private void data(GuiGraphicsExtractor g){
        folder(g,-132,-43,GOLD);folder(g,70,-43,GOLD);label(g,"STATION",-101,7,WHITE);label(g,"DATA CORE",101,7,WHITE);
        if(task.download){for(int i=0;i<5;i++){int x=-55+Math.floorMod(task.dataTicks*3+i*27,112);rect(g,x,-25,9,5,MINT);rect(g,x,-19,5,3,BLUE);}}
        else for(int i=-38;i<=38;i+=19)label(g,">",i,-23,EDGE);
        rect(g,-142,20,284,19,DARK);border(g,-142,20,284,19,EDGE);
        int percent=task.dataTicks*100/AmongTaskPuzzle.DATA_TICKS;rect(g,-139,23,(280*percent)/100,13,MINT);label(g,percent+"%",0,31,WHITE);
        button(g,-72,48,144,33,task.download?EDGE:GOLD,task.download?"TRANSFER IN PROGRESS":"DOWNLOAD");
    }
    private void power(GuiGraphicsExtractor g){
        if(task.powerStage==1){
            label(g,"ACCEPT DIVERTED POWER",0,-44,MINT);rect(g,-115,-8,230,40,DARK);rect(g,-104,7,45,9,GOLD);rect(g,59,7,45,9,GOLD);
            button(g,-66,-17,132,56,MINT,"CONNECT");return;
        }
        rect(g,-151,-65,302,141,DARK);border(g,-151,-65,302,141,EDGE);
        for(int i=0;i<8;i++){
            int x=-126+i*36;boolean target=i==task.powerTarget;
            rect(g,x-8,-51,16,104,0xff3e5263);rect(g,x-3,-46,6,94,0xff131e2b);
            int pos=45-(task.powerActive==i?(int)(96*task.powerPosition):0);
            rect(g,x-13,pos-7,26,14,target?GOLD:EDGE);rect(g,x-10,pos-5,20,4,target?0xffffeb9a:0xffa5b4c1);
            rect(g,x-9,-58,18,5,target?GOLD:CASE);label(g,Integer.toString(i+1),x,63,target?GOLD:WHITE);
        }
        label(g,"DRAG THE LIT SLIDER UP",0,-76,GOLD);
    }
    private void gauge(GuiGraphicsExtractor g,int x,int y,int w,int h,float level,int color){
        rect(g,x,y,w,h,DARK);border(g,x,y,w,h,EDGE);int fill=(int)((h-6)*Math.max(0,Math.min(1,level)));
        rect(g,x+3,y+h-3-fill,w-6,fill,color);
        for(int i=1;i<4;i++)rect(g,x+3,y+h-i*h/4,w/5,1,WHITE);
    }
    private void fuel(GuiGraphicsExtractor g){
        float progress=task.fuelTicks/(float)AmongTaskPuzzle.FUEL_TICKS;
        float can=task.fuelStage==0?progress:1-progress,tank=task.fuelStage==0?0:progress;
        rect(g,-114,-57,84,98,CASE);rect(g,-92,-70,42,13,EDGE);rect(g,-82,-78,22,8,EDGE);gauge(g,-104,-46,64,76,can,GOLD);
        rect(g,30,-57,84,98,CASE);rect(g,43,-64,58,12,EDGE);gauge(g,40,-46,64,76,tank,BLUE);
        label(g,"CANISTER",-72,48,WHITE);label(g,"ENGINE",72,48,WHITE);
        if(task.fuelHeld){for(int i=0;i<5;i++)rect(g,-23+Math.floorMod(task.fuelTicks*2+i*9,46),-19,5,4,GOLD);}
        button(g,-83,56,166,28,task.fuelHeld?MINT:GOLD,task.fuelStage==0?"HOLD TO FILL CANISTER":"HOLD TO REFUEL ENGINE");
    }
    private void reactor(GuiGraphicsExtractor g){
        rect(g,-154,-65,137,126,DARK);rect(g,17,-65,137,126,DARK);border(g,-154,-65,137,126,EDGE);border(g,17,-65,137,126,EDGE);
        int flash=task.reactorFlash();for(int i=0;i<9;i++){
            int x0=-135+i%3*37,x1=50+i%3*37,y=-42+i/3*37;
            button(g,x0-15,y-15,30,30,flash==i?BLUE:CASE,"");
            button(g,x1-15,y-15,30,30,tapTicks>0&&reactorTap==i?MINT:EDGE,Integer.toString(i+1));
        }
        for(int i=0;i<5;i++)rect(g,-44+i*20,72,12,6,i<task.reactorLength-1?MINT:CASE);
        label(g,task.reactorRevealing()?"WATCH THE PATTERN":"REPEAT THE PATTERN",0,-76,task.reactorRevealing()?GOLD:MINT);
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
        pointerX=lx(mx);pointerY=ly(my);var pose=g.pose();pose.pushMatrix();
        try{
            pose.translate(width/2f,height/2f);float scale=uiScale();pose.scale(scale,scale);
            rect(g,-180,-125,360,250,INK);border(g,-180,-125,360,250,EDGE);
            rect(g,-176,-121,352,29,CASE);rect(g,-176,-92,352,2,MINT);
            label(g,task.kind.title.toUpperCase(java.util.Locale.ROOT),0,-112,WHITE);
            String room=PartyMinigameState.taskRoomLabel(index);label(g,room.isBlank()?"CREW STATION":room,0,-100,MINT);
            switch(task.kind){
                case WIRES->wiring(g);case CARD->card(g);case DATA->data(g);case POWER->power(g);case FUEL->fuel(g);case REACTOR->reactor(g);
            }
            String hint=switch(task.kind){
                case WIRES->"Drag each wire to its matching colour / symbol.";
                case CARD->"Swipe steadily, not too fast or too slow.";
                case DATA->"Wait for the transfer to complete.";
                case POWER->task.powerStage==0?"Move the lit slider.":"Accept the diverted connection.";
                case FUEL->"Hold the button until the gauge is full.";
                case REACTOR->"Repeat each sequence as it grows.";
            };
            rect(g,-176,92,352,30,PANEL);label(g,warning>0?feedback:hint,0,100,warning>0?RED:WHITE);label(g,"ESC • EXIT STATION",0,114,0xff9eb5c5);
        }finally{pose.popMatrix();}
    }
}
