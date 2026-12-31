package uk.bendiebuildstudios.partygames;

import java.util.ArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Compact setup screen. Live play moves back to the world so number keys reach the server keyboard as normal. */
public final class PartyRhythmScreen extends Screen {
    private record Button(int x,int y,int w,int h,Runnable action){}
    private final ArrayList<Button> buttons=new ArrayList<>();
    private RhythmEngine.Difficulty difficulty=RhythmEngine.Difficulty.NORMAL;
    public PartyRhythmScreen(){super(Component.literal("Party Rhythm"));}
    private void label(GuiGraphicsExtractor g,String text,int y,int color){g.centeredText(font,Component.literal(font.plainSubstrByWidth(text,width-8)),width/2,y,color);}
    private void button(GuiGraphicsExtractor g,String label,int x,int y,int w,int h,boolean active,int mx,int my,Runnable action){
        QuickDuelUi.stone(g,label,x,y,w,h,active,QuickDuelUi.hit(mx,my,x,y,w,h));buttons.add(new Button(x,y,w,h,action));
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
        buttons.clear();
        g.fill(0,0,width,height,0xff141322);
        int size=Math.max(16,Math.min(40,width/10));
        for(int y=0;y<height;y+=size)for(int x=0;x<width;x+=size)if(((x/size+y/size)&1)==0)g.fill(x,y,Math.min(width,x+size),Math.min(height,y+size),0xff1b1a2f);
        g.fill(0,0,width,35,0xff111723);g.fill(0,33,width,35,QuickDuelUi.GOLD);
        label(g,"PARTY RHYTHM",8,QuickDuelUi.GOLD);label(g,"Play the nine keys as the falling notes reach the line.",21,0xfff1e5d3);
        int w=Math.max(90,Math.min(300,width-16)),x=(width-w)/2,top=43;
        if(PartyRhythm.active()){
            label(g,"The timer continues while menus are open.",top+4,0xffffd56b);
            button(g,"RETURN TO PLAY",x,top+17,w,22,true,mx,my,()->Minecraft.getInstance().gui.setScreen(null));
            button(g,"STOP SESSION",x,top+44,w,22,false,mx,my,()->PartyRhythm.stop(true));
        }else{
            int row=Math.max(12,Math.min(21,(height-top-34)/6));int y=top;
            label(g,"SONG • "+PartyRhythm.selectedTitle(),y+1,0xffb6e8cc);
            button(g,"<",x,y-2,22,row,false,mx,my,()->PartyRhythm.nextSong(-1));
            button(g,">",x+w-22,y-2,22,row,false,mx,my,()->PartyRhythm.nextSong(1));
            y+=row+2;int bw=Math.max(24,(w-8)/3);
            for(int i=0;i<3;i++){var d=RhythmEngine.Difficulty.values()[i];button(g,d.name(),x+i*(bw+4),y,bw,row,d==difficulty,mx,my,()->difficulty=d);}
            y+=row+2;
            button(g,PartyRhythm.localNotes()?"MODE: LOCAL PRACTICE PIANO":"MODE: SERVER KEYBOARD",x,y,w,row,PartyRhythm.localNotes(),mx,my,PartyRhythm::toggleLocalNotes);
            y+=row+2;
            label(g,"Keys: 1 G · 2 A · 3 B · 4 C · 5 D · 6 E · 7 F · 8 G · 9 A",y,0xffd9d7eb);
            y+=10;
            button(g,"PLAY SOLO",x,y,w,row,true,mx,my,()->PartyRhythm.launch(difficulty,false));y+=row+2;
            if(PartyRhythm.inviteAvailable())button(g,"JOIN PARTY CHALLENGE",x,y,w,row,true,mx,my,PartyRhythm::joinInvite);
            else if(!PartyGamesRelayClient.hasPartyMembership())button(g,"OPEN SHARED PARTY",x,y,w,row,false,mx,my,SharedPartyGame::open);
            else button(g,"START PARTY CHALLENGE",x,y,w,row,false,mx,my,()->PartyRhythm.launch(difficulty,true));
        }
        button(g,"BACK TO PARTY GAMES",x,height-25,w,20,false,mx,my,()->Minecraft.getInstance().gui.setScreen(new PartyGamesMenuScreen()));
        super.extractRenderState(g,mx,my,delta);
    }
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean doubleClick){
        if(e.button()==0)for(int i=buttons.size()-1;i>=0;i--){Button b=buttons.get(i);if(QuickDuelUi.hit(e.x(),e.y(),b.x(),b.y(),b.w(),b.h())){buttons.clear();b.action().run();return true;}}
        return super.mouseClicked(e,doubleClick);
    }
    @Override public boolean isPauseScreen(){return false;}
}
