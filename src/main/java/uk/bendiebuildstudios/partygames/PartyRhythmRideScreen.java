package uk.bendiebuildstudios.partygames;

import java.util.ArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Song, difficulty, arena and party selection. Gameplay returns to the stationary seat. */
public final class PartyRhythmRideScreen extends Screen {
    private record Button(int x,int y,int w,int h,boolean enabled,Runnable action){}
    private final ArrayList<Button> buttons=new ArrayList<>();
    private String notice="";
    void showNotice(String text){notice=text;}
    private boolean choosingRecord,choosingTheme;
    private PartyRhythmRide.Difficulty difficulty=PartyRhythmRide.Difficulty.NORMAL;
    public PartyRhythmRideScreen(){super(Component.literal("Rhythm Ride"));}
    private void label(GuiGraphicsExtractor g,String text,int y,int color,int max){g.centeredText(font,Component.literal(font.plainSubstrByWidth(text,max)),width/2,y,color);}
    private void button(GuiGraphicsExtractor g,String label,int x,int y,int w,int h,boolean selected,boolean enabled,int mx,int my,Runnable action){
        QuickDuelUi.stone(g,label,x,y,w,h,selected,enabled&&QuickDuelUi.hit(mx,my,x,y,w,h));if(!enabled)g.fill(x,y,x+w,y+h,0xaa15131b);buttons.add(new Button(x,y,w,h,enabled,action));
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
        buttons.clear();g.fill(0,0,width,height,0xff0c101b);g.fill(0,0,width,35,0xff111723);g.fill(0,33,width,35,0xff41b6ff);
        label(g,"RHYTHM RIDE",8,0xffeaffff,width-8);label(g,"Stay seated. Left click red, right click blue.",21,0xfff1e5d3,width-8);
        int w=Math.max(90,Math.min(330,width-16)),x=(width-w)/2,y=39;
        if(PartyRhythmRide.active()){
            label(g,"The music continues while menus are open.",y+4,0xffffd56b,w);y+=17;
            button(g,"RETURN TO RIDE",x,y,w,20,true,true,mx,my,()->Minecraft.getInstance().gui.setScreen(null));y+=24;
            button(g,"STOP RIDE",x,y,w,20,false,true,mx,my,()->PartyRhythmRide.stop(true));
        }else if(choosingTheme){
            label(g,"CHOOSE AN ENVIRONMENT",y,0xffffd56b,w);y+=14;
            int row=Math.max(10,Math.min(18,(height-y-28)/7-2)),half=(w-4)/2;
            RideScenery[] themes=RideScenery.values();
            for(int i=0;i<themes.length;i++){var theme=themes[i];button(g,font.plainSubstrByWidth(theme.title,half-8),x+(i%2)*(half+4),y+(i/2)*(row+2),half,row,theme==PartyRhythmRide.currentTheme(),true,mx,my,()->{if(PartyRhythmRide.selectTheme(theme)){choosingTheme=false;}else showNotice("Could not save theme.");});}
            y+=((themes.length+1)/2)*(row+2);
            button(g,"BACK TO SONG",x,y,w,row,false,true,mx,my,()->choosingTheme=false);
        }else if(choosingRecord){
            label(g,"RECORD A MISSING DIFFICULTY",y,0xffffd56b,w);y+=15;
            int recordRow=Math.max(10,Math.min(17,(height-y-28)/6-2));
            for(var d:PartyRhythmRide.Difficulty.values()){boolean missing=!PartyRhythmRide.hasDifficulty(d);button(g,d.name()+(missing?" • RECORD":" • EXISTS"),x,y,w,recordRow,false,missing,mx,my,()->{if(PartyRhythmRide.recordChart(d))choosingRecord=false;});y+=recordRow+2;}
            button(g,"BACK TO SONG",x,y,w,recordRow,false,true,mx,my,()->choosingRecord=false);
        }else{
            int row=Math.max(12,Math.min(19,(height-y-58)/8));difficulty=PartyRhythmRide.availableDifficulty(difficulty);
            label(g,PartyRhythmRide.selectedTitle(),y+1,0xffb6e8cc,w-50);
            button(g,"<",x,y-2,22,row,false,true,mx,my,()->PartyRhythmRide.nextSong(-1));
            button(g,">",x+w-22,y-2,22,row,false,true,mx,my,()->PartyRhythmRide.nextSong(1));y+=row+1;
            label(g,PartyRhythmRide.selectedArtist(),y,0xffa3a6bf,w);y+=11;
            int bw=(w-8)/3;
            for(int i=0;i<3;i++){var d=PartyRhythmRide.Difficulty.values()[i];button(g,d.name(),x+i*(bw+4),y,bw,row,d==difficulty,PartyRhythmRide.hasDifficulty(d),mx,my,()->difficulty=d);}
            y+=row+2;int half=(w-4)/2;
            for(int i=0;i<2;i++){var d=PartyRhythmRide.Difficulty.values()[i+3];button(g,i==0?"EXPERT":"EXPERT +",x+i*(half+4),y,half,row,d==difficulty,PartyRhythmRide.hasDifficulty(d),mx,my,()->difficulty=d);}
            y+=row+2;
            button(g,"PLAY SOLO",x,y,half,row,true,true,mx,my,()->PartyRhythmRide.launch(difficulty,false));
            button(g,"CALIBRATE",x+half+4,y,half,row,false,true,mx,my,()->PartyRhythmRide.calibrate(difficulty));y+=row+2;
            button(g,"RECORD CHART",x,y,half,row,false,true,mx,my,()->choosingRecord=true);
            if(PartyRhythmRide.inviteAvailable())button(g,"JOIN PARTY RIDE",x+half+4,y,half,row,true,true,mx,my,PartyRhythmRide::join);
            else button(g,"PARTY RIDE",x+half+4,y,half,row,false,PartyGamesRelayClient.hasPartyMembership(),mx,my,()->PartyRhythmRide.launch(difficulty,true));
            y+=row+2;button(g,"ENVIRONMENT • "+PartyRhythmRide.currentTheme().title,x,y,w,row,false,true,mx,my,()->choosingTheme=true);
        }
        if(!notice.isBlank()){
            String first=font.plainSubstrByWidth(notice,w-10);
            String remainder=notice.substring(first.length()).stripLeading();
            g.fill(x,height-50,x+w,height-25,0xff332834);
            label(g,first,height-47,0xffffd56b,w-10);
            if(!remainder.isBlank())label(g,remainder,height-36,0xffffd56b,w-10);
        }
        button(g,"BACK TO PARTY GAMES",x,height-23,w,19,false,true,mx,my,()->Minecraft.getInstance().gui.setScreen(new PartyGamesMenuScreen()));
        super.extractRenderState(g,mx,my,delta);
    }
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean doubleClick){
        if(e.button()==0)for(int i=buttons.size()-1;i>=0;i--){Button b=buttons.get(i);if(QuickDuelUi.hit(e.x(),e.y(),b.x(),b.y(),b.w(),b.h())){if(b.enabled()){buttons.clear();notice="";b.action().run();}return true;}}
        return super.mouseClicked(e,doubleClick);
    }
    @Override public boolean isPauseScreen(){return false;}
}
