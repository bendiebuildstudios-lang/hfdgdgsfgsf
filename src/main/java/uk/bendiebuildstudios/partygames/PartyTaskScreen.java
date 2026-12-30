package uk.bendiebuildstudios.partygames;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import java.util.Random;

public final class PartyTaskScreen extends Screen {
    private static final int MINT=0xff59edb2, GOLD=0xffffcd62, INK=0xff102132, WHITE=0xffedf6ff;
    private static final int[] WIRE={0xffff7474,0xff7cbaff,GOLD,MINT};
    private static final String[] TITLE={"PATCH BAY","CARD READER","DATA LINK","POWER GRID","FUEL PUMPS","REACTOR"};
    private final int index, kind;
    private final int[] sequence=new int[5];
    private final Random rng=new Random();
    private int ticks, step, selected=-1, mask, warn, target, reveal;
    private String feedback="";
    public PartyTaskScreen(int index){
        super(Component.literal("Crew station"));
        this.index=index;
        kind=PartyMinigameState.taskKind(index);
        for(int i=0;i<sequence.length;i++)sequence[i]=rng.nextInt(4);
        target=rng.nextInt(6);
        if(kind==3){
            do{for(int i=0;i<4;i++)toggle(rng.nextInt(9));}while(mask==0);
        }
        if(kind==5)reveal=70;
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void tick(){
        var me=PartyMinigameState.player(PartyMinigameState.localPlayerId());
        if(!PartyMinigameState.active()||me==null||!me.alive||PartyMinigameState.meetingActive()){
            if(Minecraft.getInstance().gui.screen()==this)onClose();
            return;
        }
        ticks++;
        if(warn>0)warn--;
        if(reveal>0)reveal--;
    }
    private void toggle(int i){
        for(int j=0;j<9;j++)if(Math.abs(i/3-j/3)+Math.abs(i%3-j%3)<=1)mask^=1<<j;
    }
    private void fail(String message){feedback=message;warn=24;}
    private void advance(int goal){
        warn=0;
        PartyGamesAudio.playTutorialDing();
        if(++step>=goal){
            PartyMinigameState.completeTaskFromScreen(index);
            Minecraft.getInstance().gui.setScreen(null);
        }
    }
    private int pointer(){return Math.abs((ticks*(kind==1?5:4))%400-200);}
    private int zone(){return kind==1?new int[]{128,54,102}[Math.min(step,2)]:new int[]{80,144}[Math.min(step,1)];}
    private int pin(int i){return (i*3+1)%4;}
    private int slot(int x,int y){
        if(kind==0){
            for(int i=0;i<4;i++)if(Math.abs(y-(24*i-30))<10){
                if(Math.abs(x+90)<24)return i;
                if(Math.abs(x-90)<24)return 4+pin(i);
            }
        }else if(kind==1||kind==4){
            if(Math.abs(x)<110&&y>=-22&&y<=56)return 0;
        }else{
            int cols=kind==5?2:3, rows=kind==3?3:2;
            for(int i=0;i<cols*rows;i++)if(Math.abs(x-(i%cols*62-(cols-1)*31))<29
                    &&Math.abs(y-(i/cols*32-(rows-1)*16+8))<14)return i;
        }
        return -1;
    }
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean twice){
        int i=slot((int)e.x()-width/2,(int)e.y()-height/2);
        if(i<0||e.button()!=0||reveal>0)return false;
        switch(kind){
            case 0 -> {
                if((mask&(1<<(i%4)))!=0)return true;
                if(i<4)selected=i;
                else if(selected==i-4){mask|=1<<selected;selected=-1;advance(4);}
                else fail("Match the letter on the left");
            }
            case 1,4 -> {
                if(Math.abs(pointer()-zone())<=20)advance(kind==1?3:2);
                else fail("Outside the band - try again");
            }
            case 2 -> {
                if(i!=target)fail("Select the live channel");
                else{target=(target+1+rng.nextInt(5))%6;advance(6);}
            }
            case 3 -> {toggle(i);if(mask==0)advance(1);}
            default -> {
                if(i==sequence[step])advance(5);
                else{step=0;reveal=70;fail("Watch the sequence again");}
            }
        }
        return true;
    }
    private void label(GuiGraphicsExtractor g,String text,int x,int y,int colour){
        g.centeredText(font,Component.literal(text),x,y-4,colour);
    }
    private void pad(GuiGraphicsExtractor g,int x,int y,int w,int h,int colour,String text){
        g.fill(x-w,y-h,x+w,y+h,colour);
        label(g,text,x,y,INK);
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
        int x=width/2,y=height/2;
        g.fill(x-144,y-101,x+144,y+101,INK);
        g.fill(x-144,y-101,x+144,y-98,MINT);
        label(g,TITLE[kind]+"   /   "+font.plainSubstrByWidth(PartyMinigameState.taskRoomLabel(index),138),x,y-81,MINT);
        String help=switch(kind){
            case 0 -> "Choose a left plug, then its matching socket";
            case 1 -> "Click SCAN inside the green band";
            case 2 -> "Download from each lit channel";
            case 3 -> "Turn all lights off. Taps flip adjacent tiles.";
            case 4 -> "Stop each pump inside the green band";
            default -> reveal>0?"Watch the five flashes":"Repeat the sequence";
        };
        label(g,help,x,y-60,WHITE);
        if(kind==0){
            for(int i=0;i<4;i++){
                int a=y-30+24*i,b=y-30+24*pin(i);
                if((mask&(1<<i))!=0)for(int j=0;j<=132;j++){
                    int py=a+(b-a)*j/132;g.fill(x-66+j,py-1,x-65+j,py+2,WIRE[i]);
                }
                if(selected==i)g.fill(x-117,a-12,x-63,a+12,WHITE);
                String name=""+(char)('A'+i);
                pad(g,x-90,a,24,9,WIRE[i],name);
                pad(g,x+90,b,24,9,WIRE[i],name);
            }
        }else if(kind==1||kind==4){
            g.fill(x-100,y-19,x+101,y+7,0xff324761);
            int z=x-100+zone(),p=x-100+pointer();
            g.fill(z-20,y-19,z+21,y+7,MINT);
            g.fill(p-2,y-24,p+3,y+12,WHITE);
            pad(g,x,y+39,110,15,GOLD,kind==1?"SCAN":"STOP PUMP "+(step+1));
        }else{
            int cols=kind==5?2:3,rows=kind==3?3:2;
            for(int i=0;i<rows*cols;i++){
                boolean lit=kind==2?i==target:kind==3?(mask&(1<<i))!=0:
                    reveal>0&&(70-reveal)%14<10&&sequence[(70-reveal)/14]==i;
                pad(g,x+i%cols*62-(cols-1)*31,y+i/cols*32-(rows-1)*16+8,28,13,
                    lit?GOLD:0xff7d9ab6,kind==3?(lit?"ON":"OFF"):""+(i+1));
            }
        }
        String progress=kind==3?Integer.bitCount(mask)+" lights on":step+" / "+new int[]{4,3,6,1,2,5}[kind];
        label(g,warn>0?feedback:progress,x,y+72,warn>0?0xffff9191:MINT);
        label(g,"ESC   Exit station",x,y+89,0xff9db4cc);
    }
}
