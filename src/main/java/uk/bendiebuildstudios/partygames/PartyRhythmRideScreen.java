package uk.bendiebuildstudios.partygames;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Searchable song browser, difficulty, arena, environment and party controls. */
public final class PartyRhythmRideScreen extends Screen {
    private record Button(int x,int y,int w,int h,boolean enabled,Runnable action){}
    private enum Page{SONGS,PLAY,MAPS,THEMES,RECORD}
    private final ArrayList<Button> buttons=new ArrayList<>();
    private String notice="",query="";
    private Page page=Page.SONGS;
    private EditBox search;
    private int scroll;
    private PartyRhythmRide.Difficulty difficulty=PartyRhythmRide.Difficulty.NORMAL;
    public PartyRhythmRideScreen(){super(Component.literal("Rhythm Ride"));}
    void showNotice(String text){notice=text;}
    private int panelWidth(){return Math.max(90,Math.min(420,width-16));}
    private int panelLeft(){return (width-panelWidth())/2;}
    private void switchPage(Page p){page=p;scroll=0;clearWidgets();init();}
    @Override protected void init(){
        search=null;
        if(page==Page.SONGS&&!PartyRhythmRide.active()){
            search=new EditBox(font,panelLeft()+4,56,panelWidth()-80,19,Component.literal("Search songs or artists"));
            search.setMaxLength(80);search.setValue(query);search.setResponder(s->{query=s;scroll=0;});addRenderableWidget(search);
        }
    }
    private void label(GuiGraphicsExtractor g,String text,int y,int color,int max){g.centeredText(font,Component.literal(font.plainSubstrByWidth(text,Math.max(1,max))),width/2,y,color);}
    private void button(GuiGraphicsExtractor g,String label,int x,int y,int w,int h,boolean selected,boolean enabled,int mx,int my,Runnable action){
        QuickDuelUi.stone(g,font.plainSubstrByWidth(label,Math.max(1,w-8)),x,y,w,h,selected,enabled&&QuickDuelUi.hit(mx,my,x,y,w,h));if(!enabled)g.fill(x,y,x+w,y+h,0xaa15131b);buttons.add(new Button(x,y,w,h,enabled,action));
    }
    private List<PartyRhythmRide.SongOption> songs(){String q=query.strip().toLowerCase(Locale.ROOT);return PartyRhythmRide.songOptions().stream().filter(s->(s.title()+" "+s.artist()+" "+s.id()).toLowerCase(Locale.ROOT).contains(q)).toList();}
    private int songRows(){return Math.max(1,(height-129)/21);}
    private int mapRows(){return Math.max(1,(height-110)/21);}
    private int cap(){return Math.max(0,(page==Page.SONGS?songs().size()-songRows():page==Page.MAPS?PartyRhythmRide.arenaNames().size()-mapRows():0));}
    private void nudge(int amount){scroll=Math.max(0,Math.min(cap(),scroll+amount));}
    @Override public boolean mouseScrolled(double mouseX,double mouseY,double scrollX,double scrollY){
        if(page==Page.SONGS||page==Page.MAPS){if(scrollY!=0)nudge(scrollY>0?-1:1);return true;}return super.mouseScrolled(mouseX,mouseY,scrollX,scrollY);
    }
    private void listNav(GuiGraphicsExtractor g,int x,int w,int y,int count,int rows,int mx,int my){
        button(g,"▲",x,y,30,17,false,scroll>0,mx,my,()->nudge(-rows));
        button(g,"▼",x+w-30,y,30,17,false,scroll<cap(),mx,my,()->nudge(rows));
        label(g,count==0?"NO RESULTS":(scroll+1)+"–"+Math.min(count,scroll+rows)+" OF "+count,y+5,0xffb4cbdc,w-68);
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
        buttons.clear();g.fill(0,0,width,height,0xff0c101b);g.fill(0,0,width,35,0xff111723);g.fill(0,33,width,35,0xff41b6ff);
        label(g,"RHYTHM RIDE",8,0xffeaffff,width-8);
        label(g,notice.isBlank()?"Stay seated. Left click red, right click blue.":notice,21,notice.isBlank()?0xfff1e5d3:0xffffd56b,width-8);
        int w=panelWidth(),x=panelLeft(),y=39;
        boolean admin=PartyGamesClient.authorizedDeveloper(),active=PartyRhythmRide.active();
        if(active){
            label(g,"The music continues while menus are open.",y+4,0xffffd56b,w);y+=17;
            button(g,"RETURN TO RIDE",x,y,w,20,true,true,mx,my,()->Minecraft.getInstance().gui.setScreen(null));y+=24;
            button(g,"STOP RIDE",x,y,w,20,false,true,mx,my,()->{PartyRhythmRide.stop(true);switchPage(Page.SONGS);});
        }else if(page==Page.SONGS){
            label(g,"SONG LIBRARY",y+3,0xffb6e8cc,w-110);button(g,"SHOP",x+w-63,y-1,63,16,false,true,mx,my,RideShop::open);
            button(g,PartyRhythmRide.librarySyncing()?"SYNCING":"SYNC",x+w-71,56,67,19,false,!PartyRhythmRide.librarySyncing(),mx,my,PartyRhythmRide::syncLibrary);
            var list=songs();int rows=songRows();scroll=Math.min(scroll,cap());
            int sy=80;
            if(list.isEmpty())label(g,"No matching songs.",sy+5,0xffaaaaaa,w);
            for(int i=0;i<rows&&i+scroll<list.size();i++){
                var s=list.get(i+scroll);String title=s.title()+(s.audible()?"":" [silent]");
                button(g,title+"   •   "+s.artist(),x,sy+i*21,w,19,s.id().equals(PartyRhythmRide.selectedSongId()),true,mx,my,()->{if(PartyRhythmRide.chooseSong(s.id())){difficulty=PartyRhythmRide.availableDifficulty(difficulty);switchPage(Page.PLAY);}});
            }
            listNav(g,x,w,height-46,list.size(),rows,mx,my);
        }else if(page==Page.MAPS){
            label(g,"CHOOSE A SAVED RIDE MAP",y+3,0xffffd56b,w);y+=17;
            var names=PartyRhythmRide.arenaNames();int rows=mapRows();scroll=Math.min(scroll,cap());
            if(names.isEmpty())label(g,"No maps saved in this world. Temporary practice seat available.",y+4,0xffb4cbdc,w);
            for(int i=0;i<rows&&scroll+i<names.size();i++){String name=names.get(scroll+i);button(g,name,x,y+i*21,w,19,name.equalsIgnoreCase(PartyRhythmRide.arenaName()),true,mx,my,()->{if(PartyRhythmRide.selectArena(name))switchPage(Page.PLAY);else showNotice("Could not select that map.");});}
            listNav(g,x,w,height-66,names.size(),rows,mx,my);button(g,"BACK TO SONG",x,height-46,w,19,false,true,mx,my,()->switchPage(Page.PLAY));
        }else if(page==Page.THEMES){
            label(g,"CHOOSE AN ENVIRONMENT",y,0xffffd56b,w);y+=14;
            int row=Math.max(10,Math.min(18,(height-y-28)/7-2)),half=(w-4)/2;
            RideScenery[] themes=RideScenery.values();
            for(int i=0;i<themes.length;i++){var theme=themes[i];button(g,theme.title,x+(i%2)*(half+4),y+(i/2)*(row+2),half,row,theme==PartyRhythmRide.currentTheme(),true,mx,my,()->{if(PartyRhythmRide.selectTheme(theme))switchPage(Page.PLAY);else showNotice("Could not save theme.");});}
            y+=((themes.length+1)/2)*(row+2);
            button(g,"BACK TO SONG",x,y,w,row,false,true,mx,my,()->switchPage(Page.PLAY));
        }else if(page==Page.RECORD&&admin){
            label(g,"RECORD A MISSING DIFFICULTY",y,0xffff6262,w);y+=15;
            int row=Math.max(10,Math.min(17,(height-y-28)/6-2));
            for(var d:PartyRhythmRide.Difficulty.values()){boolean missing=!PartyRhythmRide.hasDifficulty(d);button(g,d.name()+(missing?" • RECORD":" • EXISTS"),x,y,w,row,false,missing,mx,my,()->{if(PartyRhythmRide.recordChart(d))switchPage(Page.PLAY);});y+=row+2;}
            button(g,"BACK TO SONG",x,y,w,row,false,true,mx,my,()->switchPage(Page.PLAY));
        }else{
            int reserve=admin?59:26;int row=Math.max(9,Math.min(19,(height-y-reserve-14)/5-2));difficulty=PartyRhythmRide.availableDifficulty(difficulty);
            button(g,"SHOP",x,y-2,58,row,false,true,mx,my,RideShop::open);label(g,PartyRhythmRide.selectedTitle(),y+1,0xffb6e8cc,w-150);button(g,"SONGS",x+w-78,y-2,78,row,false,true,mx,my,()->switchPage(Page.SONGS));y+=row+1;
            label(g,PartyRhythmRide.selectedArtist(),y,0xffa3a6bf,w);y+=11;
            int bw=(w-8)/3;
            for(int i=0;i<3;i++){var d=PartyRhythmRide.Difficulty.values()[i];button(g,d.name(),x+i*(bw+4),y,bw,row,d==difficulty,PartyRhythmRide.hasDifficulty(d),mx,my,()->difficulty=d);}
            y+=row+2;int half=(w-4)/2;
            for(int i=0;i<2;i++){var d=PartyRhythmRide.Difficulty.values()[i+3];button(g,i==0?"EXPERT":"EXPERT +",x+i*(half+4),y,half,row,d==difficulty,PartyRhythmRide.hasDifficulty(d),mx,my,()->difficulty=d);}
            y+=row+2;
            button(g,"PLAY SOLO",x,y,half,row,true,true,mx,my,()->PartyRhythmRide.launch(difficulty,false));
            if(PartyRhythmRide.inviteAvailable())button(g,"JOIN PARTY RIDE",x+half+4,y,half,row,true,true,mx,my,PartyRhythmRide::join);
            else button(g,"PLAY WITH PARTY",x+half+4,y,half,row,false,PartyGamesRelayClient.hasPartyMembership()&&PartyGamesRelayClient.isHost(),mx,my,()->PartyRhythmRide.launch(difficulty,true));
            y+=row+2;button(g,"MAP • "+PartyRhythmRide.arenaName(),x,y,half,row,false,true,mx,my,()->switchPage(Page.MAPS));button(g,"THEME • "+PartyRhythmRide.currentTheme().title,x+half+4,y,half,row,false,true,mx,my,()->switchPage(Page.THEMES));
            if(admin){
                int adminY=height-57;g.centeredText(font,Component.literal("ADMIN ONLY").withStyle(net.minecraft.ChatFormatting.BOLD),width/2,adminY,0xffff4646);
                button(g,"RECORD CHART",x,adminY+13,half,18,false,true,mx,my,()->switchPage(Page.RECORD));
                button(g,"CALIBRATE",x+half+4,adminY+13,half,18,false,true,mx,my,()->PartyRhythmRide.calibrate(difficulty));
            }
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
