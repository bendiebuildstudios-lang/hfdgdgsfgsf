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
    private boolean choosingPlayer;
    private int playerPage;
    public PartyRhythmScreen(){this(RhythmEngine.Difficulty.NORMAL,false);}
    PartyRhythmScreen(RhythmEngine.Difficulty difficulty,boolean choosingPlayer){super(Component.literal("Keyboard Warrior"));this.difficulty=difficulty;this.choosingPlayer=choosingPlayer;}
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
        label(g,"KEYBOARD WARRIOR",8,QuickDuelUi.GOLD);label(g,"Press D, F, J or K (L also works) as notes reach the line.",21,0xfff1e5d3);
        int w=Math.max(90,Math.min(300,width-16)),x=(width-w)/2,top=43;
        if(PartyRhythm.active()){
            label(g,"The timer continues while menus are open.",top+4,0xffffd56b);
            button(g,"RETURN TO PLAY",x,top+17,w,22,true,mx,my,()->Minecraft.getInstance().gui.setScreen(null));
            button(g,"STOP SESSION",x,top+44,w,22,false,mx,my,()->PartyRhythm.stop(true));
        }else if(PartyRhythm.pending()){
            label(g,PartyRhythm.pendingText(),top+4,0xffffd56b);
            button(g,"CANCEL CHALLENGE",x,top+20,w,22,false,mx,my,PartyRhythm::cancelPending);
        }else if(PartyRhythm.inviteAvailable()){
            label(g,PartyRhythm.invitationText(),top+4,0xffb6e8cc);
            button(g,"ACCEPT CHALLENGE",x,top+20,w,22,true,mx,my,PartyRhythm::joinInvite);
            if(!PartyRhythm.keyboardReady()){
                label(g,"Equip piano / harmonica, or play locally.",top+46,0xffffd56b);
                button(g,"PLAY LOCALLY & ACCEPT",x,top+58,w,22,false,mx,my,()->{if(PartyRhythm.enableLocalPractice())PartyRhythm.joinInvite();});
                button(g,"DECLINE",x,top+84,w,22,false,mx,my,PartyRhythm::cancelPending);
            }else button(g,"DECLINE",x,top+46,w,22,false,mx,my,PartyRhythm::cancelPending);
        }else if(choosingPlayer){
            label(g,"CHOOSE A PARTY MEMBER",top+3,0xffffd56b);
            boolean ready=PartyRhythm.keyboardReady();int listTop=top+17;
            if(!ready){
                label(g,"Equip piano / harmonica, or play locally.",top+17,0xffffd56b);
                button(g,"PLAY LOCALLY (PRACTICE)",x,top+30,w,19,false,mx,my,PartyRhythm::enableLocalPractice);
                listTop=top+53;
            }
            var peers=PartyRhythm.opponents();int per=Math.max(1,Math.min(5,(height-listTop-60)/22));int pages=Math.max(1,(peers.size()+per-1)/per);playerPage=Math.max(0,Math.min(playerPage,pages-1));
            if(peers.isEmpty())label(g,"No other members in your current party.",listTop,0xffcfc6d8);
            for(int i=0;i<per&&playerPage*per+i<peers.size();i++){var p=peers.get(playerPage*per+i);button(g,font.plainSubstrByWidth(p.name(),w-16),x,listTop+i*22,w,20,false,mx,my,()->{if(PartyRhythm.invitePlayer(p.id(),difficulty))choosingPlayer=false;});}
            if(pages>1){int y=height-69;button(g,"<",x,y,44,18,false,mx,my,()->playerPage--);label(g,(playerPage+1)+" / "+pages,y+4,0xfff0e3db);button(g,">",x+w-44,y,44,18,false,mx,my,()->playerPage++);}
            button(g,"BACK TO SONG",x,height-46,w,19,false,mx,my,()->choosingPlayer=false);
        }else{
            int row=Math.max(12,Math.min(21,(height-top-34)/6));int y=top;
            label(g,font.plainSubstrByWidth("SONG • "+PartyRhythm.selectedTitle(),w-54),y+1,0xffb6e8cc);
            button(g,"<",x,y-2,22,row,false,mx,my,()->PartyRhythm.nextSong(-1));
            button(g,">",x+w-22,y-2,22,row,false,mx,my,()->PartyRhythm.nextSong(1));
            y+=row+2;int bw=Math.max(24,(w-8)/3);
            for(int i=0;i<3;i++){var d=RhythmEngine.Difficulty.values()[i];button(g,d.name(),x+i*(bw+4),y,bw,row,d==difficulty,mx,my,()->difficulty=d);}
            y+=row+2;
            boolean instrument=PartyRhythm.instrumentReady(),local=PartyRhythm.localNotes();
            if(instrument)label(g,"LIVE INSTRUMENT READY • D F J K",y+2,0xffb6e8cc);
            else if(local)button(g,"LOCAL PRACTICE • SWITCH TO LIVE",x,y,w,row,true,mx,my,PartyRhythm::toggleLocalNotes);
            else button(g,"PLAY LOCALLY (PRACTICE)",x,y,w,row,false,mx,my,()->{if(PartyRhythm.enableLocalPractice())PartyRhythm.launch(difficulty,false);});
            y+=row+2;
            label(g,instrument?"Keep your instrument equipped.":local?"Local practice • no keyboard needed":"Equip piano in hand or harmonica on head.",y,PartyRhythm.keyboardReady()?0xffb6e8cc:0xffffd56b);
            y+=10;
            button(g,"PLAY SOLO",x,y,w,row,true,mx,my,()->PartyRhythm.launch(difficulty,false));y+=row+2;
            button(g,"CHALLENGE A PLAYER",x,y,w,row,false,mx,my,()->{choosingPlayer=true;playerPage=0;});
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
