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

/** Song library, animated cover browser, difficulty, environment, then launch. */
public final class PartyRhythmRideScreen extends Screen {
    private record Button(int x,int y,int w,int h,boolean enabled,Runnable action){}
    private enum Page{MODE,SONGS,COVERS,DIFFICULTY,THEMES,READY,SETTINGS,RECORD}
    private static final int BG=0xff080d19,PANEL=0xff142033,EDGE=0xff2e435f,WHITE=0xffeef6ff,MUTED=0xff9db2cc,BLUE=0xff48c8ff,RED=0xffff5270;
    private final ArrayList<Button> buttons=new ArrayList<>();
    private String notice="",query="",previewTarget="",previewRequested="";
    private boolean previewEnabled=true;
    private long previewSince,slideStart;
    private int slideDirection,scroll;
    private Page page=Page.MODE,returnPage=Page.MODE;
    private boolean sharedChoice;
    private RideScenery.Dimension renderDimension=PartyRhythmRide.currentDimension();
    private EditBox search;
    private PartyRhythmRide.Difficulty difficulty=PartyRhythmRide.Difficulty.NORMAL;
    public PartyRhythmRideScreen(){super(Component.literal("Rhythm Ride"));}
    void showNotice(String text){notice=text;}
    private int panelWidth(){return Math.max(90,Math.min(560,width-16));}
    private int panelLeft(){return (width-panelWidth())/2;}
    private void stopPreview(){RideLyricCueAudio.stop();previewTarget="";previewRequested="";previewSince=0;}
    private void switchPage(Page p){stopPreview();page=p;scroll=0;slideDirection=0;clearWidgets();init();}
    @Override protected void init(){
        search=null;
        if(page==Page.SONGS&&!PartyRhythmRide.active()){
            int w=panelWidth();
            search=new EditBox(font,panelLeft()+2,47,Math.max(30,w-74),19,Component.literal("Search songs or artists"));
            search.setMaxLength(80);search.setValue(query);search.setResponder(s->{query=s;scroll=0;stopPreview();});addRenderableWidget(search);
        }
    }
    private void text(GuiGraphicsExtractor g,String text,int cx,int y,int color,int max){g.centeredText(font,Component.literal(font.plainSubstrByWidth(text,Math.max(1,max))),cx,y,color);}
    private void left(GuiGraphicsExtractor g,String text,int x,int y,int color,int max){String s=font.plainSubstrByWidth(text,Math.max(1,max));text(g,s,x+font.width(s)/2,y,color,max);}
    private static boolean hit(int mx,int my,int x,int y,int w,int h){return QuickDuelUi.hit(mx,my,x,y,w,h);}
    private void box(GuiGraphicsExtractor g,int x,int y,int w,int h,int color){if(w<2||h<2)return;g.fill(x+1,y,x+w-1,y+h,color);g.fill(x,y+1,x+w,y+h-1,color);}
    private void button(GuiGraphicsExtractor g,String label,int x,int y,int w,int h,boolean selected,boolean enabled,int mx,int my,Runnable action){
        if(w<=2||h<=2)return;boolean hovered=enabled&&hit(mx,my,x,y,w,h);
        box(g,x,y,w,h,selected?BLUE:hovered?0xff658aa8:EDGE);
        box(g,x+1,y+1,w-2,h-2,selected?0xff184864:hovered?0xff263e59:0xff111c2f);
        if(selected)g.fill(x+2,y+3,x+4,y+h-3,BLUE);
        text(g,label,x+w/2,y+Math.max(1,(h-8)/2),enabled?WHITE:0xff68778a,w-9);
        buttons.add(new Button(x,y,w,h,enabled,action));
    }
    private List<PartyRhythmRide.SongOption> songs(){String q=query.strip().toLowerCase(Locale.ROOT);return PartyRhythmRide.songOptions().stream().filter(s->(s.title()+" "+s.artist()+" "+s.id()).toLowerCase(Locale.ROOT).contains(q)).toList();}
    private PartyRhythmRide.SongOption selected(){return PartyRhythmRide.songOptions().stream().filter(s->s.id().equals(PartyRhythmRide.selectedSongId())).findFirst().orElse(null);}
    private int songRows(){return Math.max(1,(height-100)/29);}
    private int cap(){return Math.max(0,songs().size()-songRows());}
    private void nudge(int amount){scroll=Math.max(0,Math.min(cap(),scroll+amount));}
    private void choose(PartyRhythmRide.SongOption s){if(s!=null&&PartyRhythmRide.chooseSong(s.id())){difficulty=PartyRhythmRide.availableDifficulty(difficulty);switchPage(Page.DIFFICULTY);}}
    private int selectedIndex(List<PartyRhythmRide.SongOption> list){for(int i=0;i<list.size();i++)if(list.get(i).id().equals(PartyRhythmRide.selectedSongId()))return i;return 0;}
    private void swipe(int direction){var list=songs();if(list.size()<2)return;int i=selectedIndex(list);if(PartyRhythmRide.chooseSong(list.get(Math.floorMod(i+direction,list.size())).id())){stopPreview();slideDirection=direction;slideStart=System.nanoTime();}}
    private void preview(String id){
        if(!previewEnabled||id==null||id.isBlank()){if(!previewTarget.isBlank())stopPreview();return;}
        if(!id.equals(previewTarget)){stopPreview();previewTarget=id;previewSince=System.nanoTime();return;}
        if(previewRequested.equals(id)||System.nanoTime()-previewSince<650_000_000L||RideLyricCueAudio.busy())return;
        previewRequested=id;PartyRhythmRide.previewSong(id,s->{if(previewTarget.equals(id)&&s.startsWith("Cue playback unavailable"))notice="Preview unavailable for this recording.";});
    }
    @Override public boolean mouseScrolled(double mx,double my,double sx,double sy){
        if(page==Page.SONGS){if(sy!=0)nudge(sy>0?-1:1);return true;}
        if(page==Page.COVERS){double d=Math.abs(sx)>Math.abs(sy)?sx:sy;if(d!=0)swipe(d>0?-1:1);return true;}
        return super.mouseScrolled(mx,my,sx,sy);
    }
    private void cover(GuiGraphicsExtractor g,PartyRhythmRide.SongOption s,int x,int y,int size,boolean selected){
        if(s==null||size<8||x<0||x+size>width||y<0||y+size>height)return;
        int pad=selected?2:1;
        box(g,x-pad,y-pad,size+pad*2,size+pad*2,selected?BLUE:EDGE);
        var art=RideCoverArt.get(s.id());
        if(art!=null)g.blit(art,x,y,x+size,y+size,0f,1f,0f,1f);
        else{
            int color=0xff000000|((s.id().hashCode()&0x5f5f5f)|0x303048);
            g.fill(x,y,x+size,y+size,color);
            for(int k=0;k<4;k++){int off=k*size/5;g.fill(x+off,y,x+off+Math.max(1,size/17),y+size,0x3539c6ff);}
            text(g,"♫",x+size/2,y+Math.max(1,size/2-5),WHITE,size-4);
        }
    }
    private void songBrowser(GuiGraphicsExtractor g,int x,int w,int mx,int my){
        var list=songs();scroll=Math.min(scroll,cap());boolean split=w>=310;int listW=split?w*55/100:w,sy=71;
        if(split){int px=x+listW+8,pw=w-listW-8;box(g,px,sy,pw,Math.max(32,height-sy-29),PANEL);
            int rowAt=(my-sy)/29;var s=my>=sy&&mx>=x&&mx<x+listW&&rowAt>=0&&rowAt<songRows()&&scroll+rowAt<list.size()?list.get(scroll+rowAt):selected();int sz=Math.max(16,Math.min(pw-16,height-sy-82));int cx=px+pw/2;
            cover(g,s,cx-sz/2,sy+7,sz,true);
            if(s!=null){text(g,s.title(),cx,sy+sz+12,WHITE,pw-8);text(g,s.artist(),cx,sy+sz+23,MUTED,pw-8);button(g,"SELECT SONG",px+6,height-49,pw-12,18,true,true,mx,my,()->choose(s));}
        }
        String hovering="";
        if(list.isEmpty())text(g,"No matching songs",x+listW/2,sy+12,MUTED,listW-8);
        for(int i=0;i<songRows()&&scroll+i<list.size();i++){
            var s=list.get(scroll+i);int yy=sy+i*29;boolean selected=s.id().equals(PartyRhythmRide.selectedSongId()),hov=hit(mx,my,x,yy,listW,27);
            box(g,x,yy,listW,27,selected?0xff24476a:hov?0xff1b304b:PANEL);
            if(selected)g.fill(x,yy+2,x+3,yy+25,BLUE);
            cover(g,s,x+5,yy+2,23,false);left(g,s.title(),x+34,yy+4,WHITE,listW-40);left(g,s.artist(),x+34,yy+15,s.audible()?MUTED:0xffdcae7a,listW-40);
            buttons.add(new Button(x,yy,listW,27,true,()->choose(s)));if(hov)hovering=s.id();
        }
        if(cap()>0){int barH=Math.max(8,songRows()*29),thumbH=Math.max(7,barH*songRows()/Math.max(1,list.size()));int yy=sy+(barH-thumbH)*scroll/Math.max(1,cap());g.fill(x+listW-2,sy,x+listW,sy+barH,0xff25364e);g.fill(x+listW-2,yy,x+listW,yy+thumbH,BLUE);}
        button(g,PartyRhythmRide.librarySyncing()?"SYNCING":"SYNC",x+w-67,47,65,19,false,!PartyRhythmRide.librarySyncing(),mx,my,PartyRhythmRide::syncLibrary);
        preview(hovering);
    }
    private void coverBrowser(GuiGraphicsExtractor g,int x,int w,int mx,int my){
        var list=songs();if(list.isEmpty()){text(g,"No matching songs",width/2,80,MUTED,w);preview("");return;}
        int i=selectedIndex(list);var focus=list.get(i);if(!focus.id().equals(PartyRhythmRide.selectedSongId()))PartyRhythmRide.chooseSong(focus.id());
        int center=width/2,sz=Math.max(36,Math.min(Math.min(124,w/3),height-127)),side=Math.max(20,(int)(sz*.78)),step=Math.min(sz+12,(w-side-12)/2);int cy=50+sz/2;
        double p=Math.min(1,Math.max(0,(System.nanoTime()-slideStart)/280_000_000d));double ease=1-Math.pow(1-p,3),shift=slideDirection*(1-ease)*step;
        if(p>=1)slideDirection=0;
        // Farther neighbours peek in, the selected cover grows as it reaches the centre.
        for(int j=-3;j<=3;j++){if(j==0||Math.abs(j)>=list.size()||list.size()<2)continue;int idx=Math.floorMod(i+j,list.size());double distance=j+(step==0?0:shift/step);
            int size=(int)Math.round(side+(sz-side)*Math.max(0,1-Math.abs(distance))),xx=(int)Math.round(center+j*step+shift)-size/2;cover(g,list.get(idx),xx,cy-size/2,size,false);}
        double d=Math.abs(step==0?0:shift/step);int focusSize=(int)Math.round(sz-(sz-side)*Math.min(1,d));cover(g,focus,(int)Math.round(center+shift)-focusSize/2,cy-focusSize/2,focusSize,true);
        int yy=cy+sz/2+12;text(g,focus.title(),center,yy,WHITE,w-20);text(g,focus.artist()+"  •  "+(i+1)+"/"+list.size(),center,yy+12,MUTED,w-16);
        button(g,"◀",x,cy-13,30,26,false,list.size()>1,mx,my,()->swipe(-1));button(g,"▶",x+w-30,cy-13,30,26,false,list.size()>1,mx,my,()->swipe(1));
        button(g,"CHOOSE DIFFICULTY",x+w/5,height-48,w*3/5,20,true,true,mx,my,()->choose(focus));
        preview(focus.id());
    }
    private void difficultyPage(GuiGraphicsExtractor g,int x,int w,int mx,int my){
        var s=selected();text(g,"01  /  CHOOSE DIFFICULTY",width/2,43,BLUE,w);int y=58,sz=Math.max(22,Math.min(76,height-104));boolean split=w>=260;
        if(split){cover(g,s,x+6,y,sz,true);if(s!=null){left(g,s.title(),x+6,y+sz+5,WHITE,w/3);left(g,s.artist(),x+6,y+sz+16,MUTED,w/3);}}
        int bx=split?x+Math.max(w/3,sz+16):x,bw=x+w-bx,row=Math.max(11,Math.min(25,(height-y-28)/5-2));int[] colors={0xff52e49a,0xff43c7ff,0xffe3bd5d,0xffff6f82,0xffc48bff};
        for(int k=0;k<5;k++){var d=PartyRhythmRide.Difficulty.values()[k];boolean available=PartyRhythmRide.hasDifficulty(d);int yy=y+k*(row+2);
            box(g,bx,yy,bw,row,available?0xff21354e:0xff101a29);g.fill(bx,yy+1,bx+3,yy+row-1,available?colors[k]:EDGE);
            if(available&&hit(mx,my,bx,yy,bw,row))box(g,bx+3,yy+1,bw-4,row-2,0xff345374);
            left(g,d==PartyRhythmRide.Difficulty.EXPERTPLUS?"EXPERT +":d.name(),bx+9,yy+Math.max(1,(row-8)/2),available?WHITE:MUTED,bw-60);
            text(g,available?"SELECT ›":"UNAVAILABLE",bx+bw-31,yy+Math.max(1,(row-8)/2),available?colors[k]:0xff657185,60);
            buttons.add(new Button(bx,yy,bw,row,available,()->{difficulty=d;switchPage(Page.THEMES);}));
        }
    }
    private void themesPage(GuiGraphicsExtractor g,int x,int w,int mx,int my){
        text(g,"02  /  CHOOSE ENVIRONMENT",width/2,43,BLUE,w);int half=(w-4)/2;button(g,"CONTROLS • "+PartyRhythmRide.currentControlMode().title,x,55,w,16,PartyRhythmRide.currentControlMode()==PartyRhythmRide.ControlMode.AIM_PUNCH,true,mx,my,()->PartyRhythmRide.selectControlMode(PartyRhythmRide.currentControlMode()==PartyRhythmRide.ControlMode.CLASSIC?PartyRhythmRide.ControlMode.AIM_PUNCH:PartyRhythmRide.ControlMode.CLASSIC));button(g,"2D SCENERY",x,73,half,16,renderDimension==RideScenery.Dimension.TWO_D,true,mx,my,()->renderDimension=RideScenery.Dimension.TWO_D);button(g,"3D SCENERY",x+half+4,73,half,16,renderDimension==RideScenery.Dimension.THREE_D,true,mx,my,()->renderDimension=RideScenery.Dimension.THREE_D);int cols=w>=300?3:2;RideScenery[] themes=RideScenery.values();int rows=(themes.length+cols-1)/cols;int h=Math.max(8,Math.min(29,(height-116)/rows-2)),bw=(w-(cols-1)*4)/cols;
        for(int i=0;i<themes.length;i++){var theme=themes[i];int xx=x+(i%cols)*(bw+4),yy=93+(i/cols)*(h+2);button(g,theme.title,xx,yy,bw,h,theme==PartyRhythmRide.currentTheme(),true,mx,my,()->{if(PartyRhythmRide.selectTheme(theme,renderDimension))switchPage(Page.READY);else showNotice("Could not save environment.");});}
    }
    private void readyPage(GuiGraphicsExtractor g,int x,int w,int mx,int my){
        text(g,"03  /  READY TO RIDE",width/2,43,BLUE,w);var s=selected();int size=Math.max(20,Math.min(78,height-130));cover(g,s,x+6,58,size,true);
        int cx=x+(w+size)/2;int tw=w-size-10;
        if(s!=null){text(g,s.title(),cx,61,WHITE,tw);text(g,s.artist(),cx,74,MUTED,tw);text(g,difficulty.name()+"  •  "+PartyRhythmRide.currentTheme().title+" "+(PartyRhythmRide.currentControlMode()==PartyRhythmRide.ControlMode.AIM_PUNCH?"3D":PartyRhythmRide.currentDimension().title),cx,87,BLUE,tw);}
        int half=(w-4)/2;int y=height-74;
        button(g,sharedChoice?"START PARTY RIDE":"START SOLO RIDE",x,y,w,23,true,true,mx,my,()->PartyRhythmRide.launch(difficulty,sharedChoice));
        button(g,"CHANGE DIFFICULTY",x,height-48,half,19,false,true,mx,my,()->switchPage(Page.DIFFICULTY));button(g,"CHANGE ENVIRONMENT",x+half+4,height-48,half,19,false,true,mx,my,()->switchPage(Page.THEMES));
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
        buttons.clear();g.fill(0,0,width,height,BG);g.fill(0,0,width,36,0xff111d31);g.fill(0,35,width,36,0xff35516d);g.fill(0,35,width/3,36,RED);g.fill(width*2/3,35,width,36,BLUE);
        text(g,"RHYTHM RIDE",width/2,5,WHITE,width-112);text(g,notice.isBlank()?"SELECT YOUR TRACK":notice,width/2,20,notice.isBlank()?MUTED:0xffffcf70,width-100);
        int w=panelWidth(),x=panelLeft();boolean admin=PartyGamesClient.authorizedDeveloper(),active=PartyRhythmRide.active();
        if(!active){
            if(page==Page.SONGS||page==Page.COVERS){
                button(g,page==Page.SONGS?"COVERS":"LIST",x,8,54,20,false,true,mx,my,()->switchPage(page==Page.SONGS?Page.COVERS:Page.SONGS));
                button(g,previewEnabled?"♫ ON":"♫ OFF",x+w-94,8,44,20,previewEnabled,true,mx,my,()->{previewEnabled=!previewEnabled;stopPreview();});
            }else if(page!=Page.MODE)button(g,"‹ SONGS",x,8,54,20,false,true,mx,my,()->switchPage(Page.SONGS));
            if(admin)button(g,"⚙",x+w-20,8,20,20,false,true,mx,my,()->{if(page!=Page.SETTINGS)returnPage=page;switchPage(Page.SETTINGS);});
            if(page==Page.SONGS||page==Page.COVERS)button(g,"SHOP",x+w-48,8,26,20,false,true,mx,my,()->{stopPreview();RideShop.open();});
        }
        if(active){stopPreview();text(g,"RIDE IN PROGRESS",width/2,52,BLUE,w);button(g,"RETURN TO RIDE",x,72,w,23,true,true,mx,my,()->Minecraft.getInstance().gui.setScreen(null));button(g,"STOP RIDE",x,100,w,23,false,true,mx,my,()->{PartyRhythmRide.stop(true);switchPage(Page.SONGS);});}
        else switch(page){
            case MODE->{text(g,"HOW DO YOU WANT TO PLAY?",width/2,49,BLUE,w);int gap=7,half=(w-gap)/2,y=67,cardH=Math.max(48,Math.min(92,height-y-46));box(g,x,y,half,cardH,PANEL);box(g,x+half+gap,y,half,cardH,PANEL);text(g,"SOLO",x+half/2,y+12,BLUE,half-8);text(g,"Play at your own pace",x+half/2,y+26,MUTED,half-10);text(g,"PARTY",x+half+gap+half/2,y+12,RED,half-8);text(g,"Invite others to the ride",x+half+gap+half/2,y+26,MUTED,half-10);button(g,"PLAY SOLO",x+5,y+cardH-25,half-10,20,true,true,mx,my,()->{PartyRideInvites.clearDraft();sharedChoice=false;switchPage(Page.SONGS);});button(g,"PLAY WITH PARTY",x+half+gap+5,y+cardH-25,half-10,20,true,true,mx,my,()->PartyRideInvites.pickRecipients(()->{sharedChoice=true;Minecraft.getInstance().gui.setScreen(this);switchPage(Page.SONGS);}));if(PartyRhythmRide.inviteAvailable())button(g,"ACCEPT RIDE INVITATION",x,height-48,w,19,true,true,mx,my,PartyRhythmRide::join);}
            case SONGS->songBrowser(g,x,w,mx,my);
            case COVERS->coverBrowser(g,x,w,mx,my);
            case DIFFICULTY->difficultyPage(g,x,w,mx,my);
            case THEMES->themesPage(g,x,w,mx,my);
            case READY->readyPage(g,x,w,mx,my);
            case SETTINGS->{if(admin){g.centeredText(font,Component.literal("ADMIN ONLY").withStyle(net.minecraft.ChatFormatting.BOLD),width/2,45,RED);text(g,"Recording and calibration tools",width/2,59,MUTED,w);button(g,"RECORD CHART",x,75,w,23,false,true,mx,my,()->switchPage(Page.RECORD));button(g,"CALIBRATE SELECTED DIFFICULTY",x,103,w,23,false,true,mx,my,()->PartyRhythmRide.calibrate(PartyRhythmRide.availableDifficulty(difficulty)));button(g,"BACK",x,height-48,w,19,false,true,mx,my,()->switchPage(returnPage));}else switchPage(Page.SONGS);}
            case RECORD->{if(admin){text(g,"ADMIN ONLY  /  RECORD A MISSING DIFFICULTY",width/2,44,RED,w);int row=Math.max(10,Math.min(21,(height-82)/5-2));for(int i=0;i<5;i++){var d=PartyRhythmRide.Difficulty.values()[i];boolean missing=!PartyRhythmRide.hasDifficulty(d);button(g,d.name()+(missing?"  •  RECORD":"  •  EXISTS"),x,58+i*(row+2),w,row,false,missing,mx,my,()->{if(PartyRhythmRide.recordChart(d))switchPage(Page.SONGS);});}}else switchPage(Page.SONGS);}
        }
        if(!active&&(page==Page.SONGS||page==Page.COVERS)){int bw=Math.min(100,w/3);button(g,sharedChoice?"PARTY MODE":"SOLO MODE",x,height-23,bw,19,false,true,mx,my,()->switchPage(Page.MODE));button(g,"BACK TO PARTY GAMES",x+bw+4,height-23,w-bw-4,19,false,true,mx,my,()->{stopPreview();Minecraft.getInstance().gui.setScreen(new PartyGamesMenuScreen());});}else button(g,"BACK TO PARTY GAMES",x,height-23,w,19,false,true,mx,my,()->{stopPreview();Minecraft.getInstance().gui.setScreen(new PartyGamesMenuScreen());});
        super.extractRenderState(g,mx,my,delta);
    }
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean doubleClick){
        if(e.button()==0)for(int i=buttons.size()-1;i>=0;i--){Button b=buttons.get(i);if(QuickDuelUi.hit(e.x(),e.y(),b.x(),b.y(),b.w(),b.h())){if(b.enabled()){buttons.clear();notice="";b.action().run();}return true;}}
        return super.mouseClicked(e,doubleClick);
    }
    @Override public void removed(){stopPreview();super.removed();}
    @Override public boolean isPauseScreen(){return false;}
}
