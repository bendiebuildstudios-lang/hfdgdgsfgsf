package uk.bendiebuildstudios.partygames;

import java.util.ArrayList;
import java.util.List;
import java.util.LinkedHashMap;
import net.fabricmc.loader.api.FabricLoader;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.KeyEvent;
import org.lwjgl.glfw.GLFW;
import net.minecraft.network.chat.Component;

/** Song library, animated cover browser, difficulty, environment, then launch. */
public final class PartyRhythmRideScreen extends Screen {
    private record Button(int x,int y,int w,int h,boolean enabled,Runnable action){}
    private enum Page{MODE,SONGS,COVERS,STACK,DIFFICULTY,COMPARE,THEMES,READY,HIT_STYLES,SETTINGS,RECORD}
    private static final int BG=0xff080d19,PANEL=0xff142033,EDGE=0xff2e435f,WHITE=0xffeef6ff,MUTED=0xff9db2cc,BLUE=0xff48c8ff,RED=0xffff5270;
    private static final int[] CHART_COLORS={0xff52e49a,0xff43c7ff,0xffe3bd5d,0xffff6f82,0xffc48bff};
    private final ArrayList<Button> buttons=new ArrayList<>();
    private List<PartyRhythmRide.SongOption> rawCache=List.of();
    private static final RideSongGroups.Preferences VARIANTS=new RideSongGroups.Preferences(FabricLoader.getInstance().getConfigDir().resolve("partygames-ride-variants.properties"));
    private static PartyRhythmRideScreen comparisonReturn;
    private static RideBrowserOrigin pendingOrigin,activeOrigin,lastOrigin;
    private Page browserPage=Page.SONGS;private int browserScroll;
    private PartyRhythmRide.SongOption compareSong;
    private PartyRhythmRide.Difficulty compareDifficulty;
    static void reopenComparison(){var screen=comparisonReturn;comparisonReturn=null;if(screen!=null){screen.switchPage(Page.COMPARE);Minecraft.getInstance().gui.setScreen(screen);}}
    static void noteRideInstall(String id){
        // A canceled invitation must not attach its old browser to a later command-launched ride.
        if(pendingOrigin!=null&&pendingOrigin.shared()&&PartyRideInvites.offeredSong()==null)pendingOrigin=null;
        activeOrigin=RideBrowserOrigin.bind(pendingOrigin,id,Minecraft.getInstance().level);pendingOrigin=null;lastOrigin=null;
    }
    static void noteRideExit(){lastOrigin=activeOrigin;activeOrigin=null;}
    static void openLastBrowse(){
        var mc=Minecraft.getInstance();boolean active=PartyRhythmRide.active();RideBrowserOrigin origin=active?activeOrigin:lastOrigin;
        if(origin!=null&&!origin.validIn(mc.level))origin=null;if(!active){lastOrigin=null;pendingOrigin=null;}
        var screen=new PartyRhythmRideScreen();if(origin!=null)screen.restoreBrowser(origin,active);mc.gui.setScreen(screen);screen.pausedRide=active&&PartyRhythmRide.pauseForMenu();
    }
    private static boolean browser(Page p){return p==Page.SONGS||p==Page.COVERS||p==Page.STACK;}
    private RideBrowserOrigin.Layout layout(){return switch(browserPage){case COVERS->RideBrowserOrigin.Layout.COVERS;case STACK->RideBrowserOrigin.Layout.STACK;default->RideBrowserOrigin.Layout.LIST;};}
    private void restoreBrowser(RideBrowserOrigin origin,boolean active){
        browserPage=switch(origin.layout()){case COVERS->Page.COVERS;case STACK->Page.STACK;default->Page.SONGS;};page=browserPage;disneyOnly=origin.disney();query=origin.query();scroll=browserScroll=origin.scroll();sharedChoice=origin.shared();
        if(!active&&!origin.songId().isBlank())PartyRhythmRide.chooseSong(origin.songId());
    }
    private void launchWithOrigin(){
        var previous=pendingOrigin;pendingOrigin=RideBrowserOrigin.pending(layout(),disneyOnly,PartyRhythmRide.selectedSongId(),query,browserScroll,sharedChoice);
        if(!PartyRhythmRide.launch(difficulty,sharedChoice))pendingOrigin=previous;
    }
    private void stopToBrowser(){PartyRhythmRide.stop(true);if(lastOrigin!=null)openLastBrowse();else{disneyOnly=false;backToBrowser();}}
    private void backToBrowser(){int old=browserScroll;switchPage(browserPage);scroll=old;}
    private String notice="",query="",slideFromId="",listFocusId="";
    private boolean previewEnabled=true;
    private final RideBrowsePreviewGate previewGate=new RideBrowsePreviewGate();
    private long slideStart;
    private int slideDirection,scroll;
    private Page page=Page.MODE,returnPage=Page.MODE,styleReturn=Page.READY,themeReturn=Page.DIFFICULTY;
    private boolean sharedChoice,returnAfterDifficulty,disneyOnly;
    private RideScenery.Dimension renderDimension=PartyRhythmRide.currentDimension();
    private PartyRhythmRide.ControlMode pendingControls;
    private PartyRhythmRide.ControlMode displayedControls(){return pendingControls!=null?pendingControls:PartyRhythmRide.preferredControlMode();}
    private EditBox search;
    private PartyRhythmRide.Difficulty difficulty=PartyRhythmRide.Difficulty.NORMAL;
    public PartyRhythmRideScreen(){super(Component.literal("Rhythm Ride"));if(!PartyRhythmRide.watching())comparisonReturn=null;}
    void showNotice(String text){notice=text;}
    private int panelWidth(){return Math.max(90,Math.min(560,width-16));}
    private int panelLeft(){return (width-panelWidth())/2;}
    private void stopPreview(){if(!previewGate.target().isBlank())RideLyricCueAudio.stop();previewGate.clear();}
    static void openDisneyCollection(String songId){
        if(PartyRhythmRide.active())return;var screen=new PartyRhythmRideScreen();screen.disneyOnly=true;screen.page=Page.SONGS;
        if(songId!=null&&!songId.isBlank())PartyRhythmRide.chooseSong(songId);Minecraft.getInstance().gui.setScreen(screen);
    }
    private void toggleDisney(){stopPreview();disneyOnly=!disneyOnly;query="";browserScroll=0;switchPage(page);}
    private boolean lockedFilm(String id){return id!=null&&PartyRhythmRide.disneyTheme(id)!=null;}
    private void switchPage(Page p){if(page!=p){stopPreview();listFocusId="";}if(browser(page)&&!browser(p))browserScroll=scroll;if(browser(p))browserPage=p;if(p==Page.MODE||p==Page.SETTINGS||p==Page.RECORD)stopPreview();if(p==Page.MODE||p==Page.SONGS||p==Page.COVERS||p==Page.STACK)returnAfterDifficulty=false;if(p==Page.THEMES){renderDimension=PartyRhythmRide.currentDimension();pendingControls=null;}page=p;scroll=0;slideDirection=0;slideFromId="";clearWidgets();init();}
    @Override protected void init(){
        search=null;
        if(page==Page.SONGS&&!PartyRhythmRide.active()){
            int w=panelWidth();
            search=new EditBox(font,panelLeft()+2,47,Math.max(30,w-74),19,Component.literal("Search songs or artists"));
            search.setMaxLength(80);search.setValue(query);search.setResponder(s->{query=s;scroll=0;listFocusId="";stopPreview();});addRenderableWidget(search);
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
    private static String group(PartyRhythmRide.SongOption song){return RideSongGroups.key(song.id(),song.title(),song.artist());}
    private static boolean sameGroup(PartyRhythmRide.SongOption a,PartyRhythmRide.SongOption b){return a!=null&&b!=null&&group(a).equals(group(b));}
    private List<PartyRhythmRide.SongOption> rawSongs(){return rawCache.isEmpty()?PartyRhythmRide.songOptions():rawCache;}
    private PartyRhythmRide.SongOption rawSelected(){return rawSongs().stream().filter(song->song.id().equals(PartyRhythmRide.selectedSongId())).findFirst().orElse(null);}
    private List<PartyRhythmRide.SongOption> members(PartyRhythmRide.SongOption song){return song==null?List.of():rawSongs().stream().filter(s->sameGroup(s,song)).toList();}
    private PartyRhythmRide.SongOption representative(List<PartyRhythmRide.SongOption> list){
        if(list.isEmpty())return null;var first=list.getFirst();
        if(group(first).equals("stay"))return list.stream().filter(a->a.artist().toLowerCase(Locale.ROOT).contains("bieber")).findFirst().orElse(first);
        if(list.stream().anyMatch(a->a.id().equals("bs_525b")))return list.stream().filter(a->a.id().equals("bs_525b")).findFirst().orElse(first);
        return first;
    }
    private List<PartyRhythmRide.SongOption> songs(){
        String q=query.strip().toLowerCase(Locale.ROOT);var groups=new LinkedHashMap<String,List<PartyRhythmRide.SongOption>>();
        for(var song:rawSongs())groups.computeIfAbsent(group(song),k->new ArrayList<>()).add(song);
        return groups.values().stream().filter(items->!disneyOnly||items.stream().anyMatch(a->lockedFilm(a.id()))).filter(items->items.stream().anyMatch(a->(a.title()+" "+a.artist()+" "+a.id()+" "+java.util.Objects.toString(PartyRhythmRide.disneyFilm(a.id()),"")).toLowerCase(Locale.ROOT).contains(q))).map(this::representative).toList();
    }
    private PartyRhythmRide.SongOption selected(){return representative(members(rawSelected()));}
    private List<PartyRhythmRide.VariantInfo> chartVariants(PartyRhythmRide.SongOption song,PartyRhythmRide.Difficulty d){return members(song).stream().map(a->PartyRhythmRide.variantInfo(a.id(),d)).filter(java.util.Objects::nonNull).toList();}
    private String preferred(PartyRhythmRide.SongOption song,PartyRhythmRide.Difficulty d,List<PartyRhythmRide.VariantInfo> variants){
        if(song==null)return "";return VARIANTS.preferred(group(song),d.name(),variants.stream().map(PartyRhythmRide.VariantInfo::id).toList());
    }
    private boolean preferredLights(PartyRhythmRide.SongOption song,PartyRhythmRide.Difficulty d,List<PartyRhythmRide.VariantInfo> variants){return PartyRhythmRide.hasAuthoredLights(preferred(song,d,variants),d);}
    private String lyricsBadge(PartyRhythmRide.SongOption song){var group=members(song);long available=group.stream().filter(a->PartyRhythmRide.hasLyrics(a.id())).count();return available==0?"":available==group.size()?" • HAS LYRICS":" • SOME LYRICS";}
    private boolean groupLights(PartyRhythmRide.SongOption song){return members(song).stream().anyMatch(a->java.util.Arrays.stream(PartyRhythmRide.Difficulty.values()).anyMatch(d->PartyRhythmRide.hasAuthoredLights(a.id(),d)));}
    private boolean groupLyrics(PartyRhythmRide.SongOption song){return members(song).stream().anyMatch(a->PartyRhythmRide.hasLyrics(a.id()));}
    private String featureLabel(PartyRhythmRide.SongOption song){return (groupLights(song)?"★ LIGHTS":"")+(groupLyrics(song)?(groupLights(song)?"  •  ":"")+"LYRICS":"");}
    private int featureBadges(GuiGraphicsExtractor g,PartyRhythmRide.SongOption song,int right,int y,boolean compact){
        if(groupLyrics(song)){String name=compact?"LYR":"LYRICS";int w=font.width(name)+6;box(g,right-w,y,w,11,0xff27486a);text(g,name,right-w/2,y+2,0xffc8f3ff,w-2);right-=w+3;}
        if(groupLights(song)){String name=compact?"★":"★ LIGHTS";int w=font.width(name)+6;box(g,right-w,y,w,11,0xff5a4319);text(g,name,right-w/2,y+2,0xffffe993,w-2);right-=w+3;}
        return right;
    }
    private boolean overlaps(PartyRhythmRide.SongOption song){for(var d:PartyRhythmRide.Difficulty.values())if(chartVariants(song,d).size()>1)return true;return false;}
    private PartyRhythmRide.Difficulty available(PartyRhythmRide.SongOption song,PartyRhythmRide.Difficulty wanted){
        if(!chartVariants(song,wanted).isEmpty())return wanted;
        for(var d:PartyRhythmRide.Difficulty.values())if(!chartVariants(song,d).isEmpty())return d;return wanted;
    }
    private void pickDifficulty(PartyRhythmRide.SongOption song,PartyRhythmRide.Difficulty d){
        var variants=chartVariants(song,d);String id=preferred(song,d,variants);
        if(!id.isBlank()&&PartyRhythmRide.chooseSong(id)){difficulty=d;var v=variants.stream().filter(a->a.id().equals(id)).findFirst().orElse(null);if(v!=null){previewSelection(id,v.audible());}Page next=returnAfterDifficulty||lockedFilm(id)?Page.READY:Page.THEMES;if(next==Page.THEMES)themeReturn=Page.DIFFICULTY;returnAfterDifficulty=false;switchPage(next);}
    }
    private boolean easyChartAvailable(){return !chartVariants(selected(),PartyRhythmRide.Difficulty.EASY).isEmpty();}
    private void toggleAimControl(boolean immediate){
        var controls=immediate?PartyRhythmRide.currentControlMode():displayedControls();
        var next=difficulty==PartyRhythmRide.Difficulty.EASY?controls.next():PartyRhythmRide.ControlMode.AIM_PUNCH;
        if(next.aiming()&&difficulty!=PartyRhythmRide.Difficulty.EASY){
            var song=selected();var easy=PartyRhythmRide.Difficulty.EASY;var variants=chartVariants(song,easy);String id=preferred(song,easy,variants);
            if(id.isBlank()||!PartyRhythmRide.chooseSong(id)){showNotice("This song has no Easy chart.");return;}
            difficulty=easy;
        }
        if(immediate){if(!PartyRhythmRide.selectControlMode(next)){showNotice("Could not save control preference.");return;}}
        else pendingControls=next;
        showNotice(next.title+" • "+next.help);
    }
    private void compare(PartyRhythmRide.SongOption song,PartyRhythmRide.Difficulty d){if(PartyGamesClient.authorizedDeveloper()&&chartVariants(song,d).size()>1){compareSong=song;compareDifficulty=d;switchPage(Page.COMPARE);}}
    private void watch(PartyRhythmRide.VariantInfo variant){
        comparisonReturn=this;if(!PartyRhythmRide.watchVariant(variant.id(),compareDifficulty)){comparisonReturn=null;notice="Could not start this chart watch. Check your ride seat and local audio.";}
    }
    private void saveVariant(PartyRhythmRide.VariantInfo variant,List<PartyRhythmRide.VariantInfo> variants){
        if(VARIANTS.save(group(compareSong),compareDifficulty.name(),variant.id(),variants.stream().map(PartyRhythmRide.VariantInfo::id).toList())){PartyRhythmRide.chooseSong(variant.id());notice="Preferred "+compareDifficulty.name()+" chart saved: "+variant.id();}
        else notice="Could not save chart preference.";
    }
    private int songRows(){return Math.max(1,(height-122-(disneyOnly?13:0))/29);}
    private int cap(){return Math.max(0,songs().size()-songRows());}
    private void nudge(int amount){int old=scroll;scroll=Math.max(0,Math.min(cap(),scroll+amount));var list=songs();if(scroll!=old&&!list.isEmpty())listFocusId=list.get(Math.min(scroll,list.size()-1)).id();}
    private PartyRhythmRide.SongOption listFocus(List<PartyRhythmRide.SongOption> list){
        if(list.isEmpty())return null;int end=Math.min(list.size(),scroll+songRows());
        for(int i=scroll;i<end;i++)if(list.get(i).id().equals(listFocusId))return list.get(i);
        var current=rawSelected();for(int i=scroll;i<end;i++)if(sameGroup(list.get(i),current)){listFocusId=list.get(i).id();return list.get(i);}
        var focus=list.get(Math.min(scroll,list.size()-1));listFocusId=focus.id();return focus;
    }
    private void moveListFocus(int direction){var list=songs();if(list.isEmpty())return;var focus=listFocus(list);int index=Math.max(0,list.indexOf(focus));index=Math.max(0,Math.min(list.size()-1,index+direction));listFocusId=list.get(index).id();if(index<scroll)scroll=index;else if(index>=scroll+songRows())scroll=index-songRows()+1;}
    private void choose(PartyRhythmRide.SongOption s){if(s!=null&&(sameGroup(s,rawSelected())||PartyRhythmRide.chooseSong(s.id()))){difficulty=available(s,difficulty);returnAfterDifficulty=false;switchPage(Page.DIFFICULTY);}}
    private int selectedIndex(List<PartyRhythmRide.SongOption> list){var current=rawSelected();for(int i=0;i<list.size();i++)if(sameGroup(list.get(i),current))return i;return 0;}
    private boolean sliding(){return slideDirection!=0&&RideCoverMotion.progress(System.nanoTime()-slideStart)<1;}
    private void swipe(int direction){
        var list=songs();if(list.size()<2||sliding())return;int i=selectedIndex(list);
        if(PartyRhythmRide.chooseSong(list.get(Math.floorMod(i+direction,list.size())).id())){
            stopPreview();slideFromId=list.get(i).id();slideDirection=direction;slideStart=System.nanoTime();

        }
    }
    /** Click selects; browsing alone never overwrites the saved list selection. */
    private void clickSong(PartyRhythmRide.SongOption song){
        if(song==null)return;var actual=rawSelected();if(!sameGroup(song,actual))actual=song;
        if(!PartyRhythmRide.chooseSong(actual.id()))return;
        listFocusId=song.id();previewSelection(actual.id(),actual.audible());
    }
    private void previewSelection(String id,boolean audible){offerPreview(id,audible,true);}
    private void offerPreview(String id,boolean audible,boolean immediate){
        if(!previewEnabled||!audible||id==null||id.isBlank()){stopPreview();return;}
        String before=previewGate.target();if(previewGate.focus(id,System.nanoTime(),immediate)&&!before.isBlank())RideLyricCueAudio.stop();
        tickPreview();
    }
    private void autoPreview(PartyRhythmRide.SongOption focus){
        if(focus==null){stopPreview();return;}
        var actual=rawSelected();if(!sameGroup(focus,actual))actual=focus;
        if(!actual.audible())actual=members(focus).stream().filter(PartyRhythmRide.SongOption::audible).findFirst().orElse(actual);
        offerPreview(actual.id(),actual.audible(),false);
    }
    private void tickPreview(){
        if(!previewEnabled||!previewGate.ready(System.nanoTime())||RideLyricCueAudio.busy())return;
        String id=previewGate.target();previewGate.requested();
        boolean ok=PartyRhythmRide.previewSong(id,msg->{
            if(previewGate.target().equals(id)&&(msg.startsWith("Cue playback unavailable")||msg.startsWith("Your audio device")))notice="Preview unavailable for this recording.";
        });
        if(!ok&&previewGate.target().equals(id))notice="Preview unavailable for this recording.";
    }
    @Override public boolean keyPressed(KeyEvent event){
        int k=event.key();
        if(!PartyRhythmRide.active()){
            if(k==GLFW.GLFW_KEY_ESCAPE&&escapeBack())return true;
            if(page==Page.SONGS&&(search==null||!search.isFocused())&&(k==GLFW.GLFW_KEY_UP||k==GLFW.GLFW_KEY_DOWN)){moveListFocus(k==GLFW.GLFW_KEY_UP?-1:1);return true;}
            if((page==Page.COVERS||page==Page.STACK)&&(k==GLFW.GLFW_KEY_LEFT||k==GLFW.GLFW_KEY_RIGHT)){swipe(k==GLFW.GLFW_KEY_LEFT?-1:1);return true;}
        }
        return super.keyPressed(event);
    }
    private boolean escapeBack(){
        switch(page){
            case THEMES -> switchPage(themeReturn);
            case HIT_STYLES -> closeHitStyles();
            case DIFFICULTY -> {if(returnAfterDifficulty){returnAfterDifficulty=false;switchPage(Page.READY);}else backToBrowser();}
            case READY -> {var song=rawSelected();if(song!=null&&lockedFilm(song.id())){returnAfterDifficulty=false;switchPage(Page.DIFFICULTY);}else{themeReturn=Page.DIFFICULTY;switchPage(Page.THEMES);}}
            case COMPARE -> switchPage(Page.DIFFICULTY);
            case RECORD -> switchPage(Page.SETTINGS);
            case SETTINGS -> switchPage(returnPage);
            case SONGS,COVERS,STACK -> switchPage(Page.MODE);
            case MODE -> {return false;}
        }
        return true;
    }
    @Override public boolean mouseScrolled(double mx,double my,double sx,double sy){
        if(page==Page.SONGS){if(sy!=0)nudge(sy>0?-1:1);return true;}
        if(page==Page.COVERS||page==Page.STACK){double d=Math.abs(sx)>Math.abs(sy)?sx:sy;if(d!=0)swipe(d>0?-1:1);return true;}
        if(page==Page.COMPARE&&compareSong!=null&&compareDifficulty!=null){if(sy!=0)scroll=Math.max(0,Math.min(chartVariants(compareSong,compareDifficulty).size()-1,scroll+(sy>0?-1:1)));return true;}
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
        var current=rawSelected();var focus=listFocus(list);autoPreview(focus);
        if(split){int px=x+listW+8,pw=w-listW-8;box(g,px,sy,pw,Math.max(32,height-sy-29),PANEL);
            int sz=Math.max(16,Math.min(pw-16,height-sy-95)),cx=px+pw/2;
            cover(g,focus,cx-sz/2,sy+7,sz,true);
            if(focus!=null){text(g,focus.title(),cx,sy+sz+12,WHITE,pw-8);text(g,focus.artist(),cx,sy+sz+23,MUTED,pw-8);text(g,featureLabel(focus),cx,sy+sz+34,0xffffdd78,pw-8);
                buttons.add(new Button(cx-sz/2,sy+7,sz,sz,true,()->clickSong(focus)));
            }else text(g,"Browse songs to hear a preview",cx,sy+12,MUTED,pw-8);
            difficultyStrip(g,px+5,height-49,pw-10,focus,true,mx,my);
        }else difficultyStrip(g,x,height-49,w,focus,true,mx,my);
        if(list.isEmpty())text(g,"No matching songs",x+listW/2,sy+12,MUTED,listW-8);
        for(int i=0;i<songRows()&&scroll+i<list.size();i++){
            var song=list.get(scroll+i);int yy=sy+i*29;boolean selected=sameGroup(song,current),focused=sameGroup(song,focus),hov=hit(mx,my,x,yy,listW,27);
            box(g,x,yy,listW,27,focused?0xff24476a:hov?0xff1b304b:selected?0xff1d354b:PANEL);
            if(focused)g.fill(x,yy+2,x+3,yy+25,BLUE);else if(selected)g.fill(x,yy+2,x+2,yy+25,MUTED);
            int badge=Math.max(4,Math.min(7,(listW-80)/12)),gap=2,badgeSpace=5*(badge+gap)+5;
            cover(g,song,x+5,yy+2,23,false);int badgeRight=x+listW-5,badgeLeft=featureBadges(g,song,badgeRight,yy+2,listW<166);left(g,song.title(),x+34,yy+4,WHITE,Math.max(8,badgeLeft-x-36));left(g,song.artist(),x+34,yy+15,song.audible()?MUTED:0xffdcae7a,Math.max(8,listW-40-badgeSpace));
            for(int k=0;k<5;k++){boolean has=!chartVariants(song,PartyRhythmRide.Difficulty.values()[k]).isEmpty();int xx=x+listW-badgeSpace+k*(badge+gap),cy=yy+21-badge/2;g.fill(xx,cy,xx+badge,cy+badge,has?CHART_COLORS[k]:0xff344252);}
            buttons.add(new Button(x,yy,listW,27,true,()->clickSong(song)));
        }
        if(cap()>0){int barH=Math.max(8,songRows()*29),thumbH=Math.max(7,barH*songRows()/Math.max(1,list.size()));int yy=sy+(barH-thumbH)*scroll/Math.max(1,cap());g.fill(x+listW-2,sy,x+listW,sy+barH,0xff25364e);g.fill(x+listW-2,yy,x+listW,yy+thumbH,BLUE);}
        if(disneyOnly)text(g,"Disney songs only • ALL SONGS returns to the full list",x+listW/2,height-61,0xffffcf70,listW-6);
        button(g,PartyRhythmRide.librarySyncing()?"SYNCING":"SYNC",x+w-67,47,65,19,false,!PartyRhythmRide.librarySyncing(),mx,my,PartyRhythmRide::syncLibrary);
        tickPreview();
    }
    /** Clip side art to the carousel panel, retaining proportional UVs instead of cropping the centre cover. */
    private void carouselArt(GuiGraphicsExtractor g,PartyRhythmRide.SongOption song,double center,int cy,double size,boolean selected,int clipL,int clipR){
        if(song==null)return;int sz=(int)Math.round(size),x=(int)Math.round(center-size/2),y=cy-sz/2;
        if(sz<8||y<0||y+sz>height)return;
        int lo=Math.max(x,clipL),hi=Math.min(x+sz,clipR);if(hi<=lo)return;
        int pad=selected?2:1,borderL=Math.max(x-pad,clipL),borderR=Math.min(x+sz+pad,clipR);
        g.fill(borderL,y-pad,borderR,y+sz+pad,selected?BLUE:EDGE);
        var art=RideCoverArt.get(song.id());
        if(art!=null)g.blit(art,lo,y,hi,y+sz,(lo-x)/(float)sz,(hi-x)/(float)sz,0f,1f);
        else{
            g.fill(lo,y,hi,y+sz,0xff000000|((song.id().hashCode()&0x5f5f5f)|0x303048));
            for(int k=0;k<4;k++){int start=Math.max(lo,x+k*sz/5),end=Math.min(hi,x+k*sz/5+Math.max(1,sz/17));if(end>start)g.fill(start,y,end,y+sz,0x3539c6ff);}
            if(x+sz/2>=lo+5&&x+sz/2<=hi-5)text(g,"♫",x+sz/2,y+sz/2-5,WHITE,sz-4);
        }
        if(hi-lo>=44&&sz>=28)featureBadges(g,song,hi-2,y+2,hi-lo<98);
    }
    private void coverBrowser(GuiGraphicsExtractor g,int x,int w,int mx,int my,boolean stackMode){
        var list=songs();if(list.isEmpty()){text(g,"No matching songs",width/2,80,MUTED,w);stopPreview();return;}
        int i=selectedIndex(list);var focus=list.get(i);if(!sameGroup(focus,rawSelected()))PartyRhythmRide.chooseSong(focus.id());
        int center=width/2,sz=Math.max(24,Math.min(Math.min(260,w*52/100),height-150)),side=Math.max(18,(int)(sz*.74));
        int cy=45+sz/2,step=(sz+side)/2+Math.max(5,sz/15),lo=x+2,hi=x+w-2;
        double p=RideCoverMotion.progress(System.nanoTime()-slideStart);
        int old=-1;for(int j=0;j<list.size();j++)if(list.get(j).id().equals(slideFromId)){old=j;break;}
        boolean anim=slideDirection!=0&&p<1&&old>=0;
        if(!anim){slideDirection=0;slideFromId="";}
        if(list.size()>1&&(stackMode||!anim)){
            if(!anim){
                if(!stackMode)carouselArt(g,list.get(Math.floorMod(i-1,list.size())),center-step,cy,side,false,lo,hi);
                carouselArt(g,list.get(Math.floorMod(i+1,list.size())),center+step,cy,side,false,lo,hi);
            }else if(slideDirection>0){
                // Keep the old centre fixed. The incoming right cover overlays it.
                if(list.size()>2)carouselArt(g,list.get(Math.floorMod(i+1,list.size())),center+step,cy,side,false,lo,hi);
            }else{
                // The prior album is already centred underneath; peel the current album back right.
                carouselArt(g,list.get(Math.floorMod(old+1,list.size())),center+step,cy,side,false,lo,hi);
            }
        }
        if(anim&&!stackMode){
            // Traditional cover-flow: both cards travel together, swapping centre/side size.
            double ease=p*p*(3-2*p),shift=slideDirection*(1-ease);var order=new ArrayList<Integer>();
            for(int j=-2;j<=2;j++)order.add(j);order.sort((a,b)->Double.compare(Math.abs(b+shift),Math.abs(a+shift)));
            for(int j:order){double at=j+shift,cardSize=side+(sz-side)*Math.max(0,1-Math.abs(at));double xx=center+at*step;
                if(xx+cardSize/2>=lo&&xx-cardSize/2<=hi)carouselArt(g,list.get(Math.floorMod(i+j,list.size())),xx,cy,cardSize,Math.abs(at)<.5,lo,hi);}
        }else if(anim){
            var motion=RideCoverMotion.stack(slideDirection,p,center,step,sz,side);
            var below=slideDirection>0?list.get(old):focus;var top=slideDirection>0?focus:list.get(old);
            carouselArt(g,below,motion.underneath().x(),cy,motion.underneath().size(),motion.underneath().selected(),lo,hi);
            carouselArt(g,top,motion.top().x(),cy,motion.top().size(),motion.top().selected(),lo,hi);
        }else{
            carouselArt(g,focus,center,cy,sz,true,lo,hi);
            buttons.add(new Button(center-sz/2,cy-sz/2,sz,sz,true,()->clickSong(focus)));
        }
        autoPreview(focus);
        int yy=cy+sz/2+9,arrowY=yy+24;int aw=Math.min(54,Math.max(23,w/5));
        text(g,focus.title(),center,yy,WHITE,w-16);text(g,focus.artist()+"  •  "+(i+1)+"/"+list.size(),center,yy+11,MUTED,w-16);
        button(g,"◀",center-aw-14,arrowY,aw,20,false,list.size()>1&&!anim,mx,my,()->swipe(-1));
        button(g,"▶",center+14,arrowY,aw,20,false,list.size()>1&&!anim,mx,my,()->swipe(1));
        difficultyStrip(g,x,height-48,w,focus,!anim,mx,my);
        if(disneyOnly)text(g,"Disney songs only • select ALL SONGS to return",center,height-60,0xffffcf70,w-10);
        tickPreview();
    }
    private void difficultyStrip(GuiGraphicsExtractor g,int x,int y,int w,PartyRhythmRide.SongOption song,boolean enabled,int mx,int my){
        boolean canCompare=PartyGamesClient.authorizedDeveloper()&&overlaps(song);
        int compareW=canCompare?Math.min(84,Math.max(30,w/4)):0,usable=w-compareW-(canCompare?3:0),bw=(usable-8)/5;
        String[] full={"EASY","NORMAL","HARD","EXPERT","EXPERT+"},compact={"E","N","H","EX","EX+"};
        for(int i=0;i<5;i++){
            var d=PartyRhythmRide.Difficulty.values()[i];var variants=chartVariants(song,d);boolean available=!variants.isEmpty(),star=preferredLights(song,d,variants);
            int bx=x+i*(bw+2);button(g,bw>=54?full[i]:compact[i],bx,y,bw,18,available,enabled&&available,mx,my,()->pickDifficulty(song,d));if(available&&bw>7)g.fill(bx+2,y+15,bx+bw-2,y+17,CHART_COLORS[i]);if(star&&bw>8){g.fill(bx+bw-6,y+2,bx+bw-2,y+6,0xffffdc64);}
        }
        if(canCompare)button(g,compareW>=64?"COMPARE":"CMP",x+usable+3,y,compareW,18,false,enabled,mx,my,()->choose(song));
    }
    private void difficultyPage(GuiGraphicsExtractor g,int x,int w,int mx,int my){
        var song=selected();text(g,"CHOOSE DIFFICULTY  •  ★ AUTHORED LIGHTS",width/2,43,BLUE,w);int y=58,sz=Math.max(22,Math.min(76,height-104));boolean split=w>=260;
        if(split){cover(g,song,x+6,y,sz,true);if(song!=null){left(g,song.title(),x+6,y+sz+5,WHITE,w/3);left(g,song.artist(),x+6,y+sz+16,MUTED,w/3);}}
        int bx=split?x+Math.max(w/3,sz+16):x,bw=x+w-bx,row=Math.max(11,Math.min(25,(height-y-28)/5-2));int[] colors=CHART_COLORS;
        for(int k=0;k<5;k++){var d=PartyRhythmRide.Difficulty.values()[k];var variants=chartVariants(song,d);boolean available=!variants.isEmpty(),canCompare=variants.size()>1&&PartyGamesClient.authorizedDeveloper();int yy=y+k*(row+2),cw=canCompare?Math.min(94,bw/2):0;
            box(g,bx,yy,bw,row,available?0xff21354e:0xff101a29);g.fill(bx,yy+1,bx+3,yy+row-1,available?colors[k]:EDGE);
            if(available&&hit(mx,my,bx,yy,bw-cw,row))box(g,bx+3,yy+1,bw-cw-4,row-2,0xff345374);
            left(g,(d==PartyRhythmRide.Difficulty.EXPERTPLUS?"EXPERT +":d.name())+(preferredLights(song,d,variants)?" ★":""),bx+9,yy+Math.max(1,(row-8)/2),available?WHITE:MUTED,bw-cw-25);
            buttons.add(new Button(bx,yy,bw-cw,row,available,()->pickDifficulty(song,d)));
            if(canCompare)button(g,"COMPARE "+variants.size(),bx+bw-cw,yy,cw,row,false,true,mx,my,()->compare(song,d));
            else if(bw>=116)text(g,available?"SELECT ›":"UNAVAILABLE",bx+bw-31,yy+Math.max(1,(row-8)/2),available?colors[k]:0xff657185,60);
        }
    }
    private void comparePage(GuiGraphicsExtractor g,int x,int w,int mx,int my){
        if(!PartyGamesClient.authorizedDeveloper()||compareSong==null||compareDifficulty==null){switchPage(Page.DIFFICULTY);return;}
        var variants=chartVariants(compareSong,compareDifficulty);String pref=preferred(compareSong,compareDifficulty,variants);
        text(g,compareSong.title()+" • "+compareDifficulty.name()+" • CHART COMPARISON",width/2,43,BLUE,w-4);
        int y=58,row=Math.max(37,Math.min(64,(height-112)/Math.max(1,variants.size()))),visible=Math.max(1,(height-111)/row);scroll=Math.max(0,Math.min(scroll,Math.max(0,variants.size()-visible)));int i=scroll;
        for(var v:variants.subList(scroll,variants.size())){if(y+row>height-53)break;int yy=y;boolean chosen=v.id().equals(pref);int bw=Math.max(34,Math.min(72,w/4)),art=Math.min(40,row-6);
            box(g,x,yy,w,row-2,chosen?0xff24476a:PANEL);var raw=rawSongs().stream().filter(s->s.id().equals(v.id())).findFirst().orElse(null);
            cover(g,raw,x+3,yy+3,art,chosen);left(g,"CHART "+(++i)+(PartyRhythmRide.hasAuthoredLights(v.id(),compareDifficulty)?" ★":"")+" • "+v.id(),x+art+9,yy+4,WHITE,w-art-14-2*bw);
            left(g,v.notes()+" notes • "+String.format(Locale.ROOT,"%d:%02d",v.duration()/60000,v.duration()/1000%60)+" • "+(v.audible()?"audio":"silent"),x+art+9,yy+17,MUTED,w-art-14-2*bw);
            button(g,"WATCH",x+w-2*bw-6,yy+4,bw,Math.min(22,row-8),false,true,mx,my,()->watch(v));
            button(g,chosen?"PREFERRED":"USE",x+w-bw-3,yy+4,bw,Math.min(22,row-8),chosen,!chosen,mx,my,()->saveVariant(v,variants));
            y+=row;
        }
        button(g,"BACK",x,height-48,w/3-2,19,false,true,mx,my,()->switchPage(Page.DIFFICULTY));
        button(g,"CONTINUE WITH PREFERRED",x+w/3,height-48,w-w/3,19,true,!pref.isBlank(),mx,my,()->pickDifficulty(compareSong,compareDifficulty));
    }
    private void openHitStyles(){styleReturn=page;switchPage(Page.HIT_STYLES);}
    private void closeHitStyles(){
        var dimension=renderDimension;var controls=pendingControls;switchPage(styleReturn);
        if(styleReturn==Page.THEMES){renderDimension=dimension;pendingControls=controls;}
    }
    private String hitStyleLabel(){return "HIT STYLE • "+PartyRhythmRide.currentHitPresentation().title;}
    private void hitStylesPage(GuiGraphicsExtractor g,int x,int w,int mx,int my){
        text(g,"HIT PRESENTATION",width/2,43,BLUE,w);
        text(g,"Independent of scenery and saved saber choices.",width/2,55,MUTED,w);
        var styles=PartyRhythmRide.HitPresentation.values();
        int cols=w>=400?4:w>=255?3:2,rows=(styles.length+cols-1)/cols,gap=4,cardW=(w-(cols-1)*gap)/cols;
        int h=Math.max(8,Math.min(86,(height-124-(rows-1)*gap)/rows));
        for(int i=0;i<styles.length;i++){
            var style=styles[i];boolean selected=PartyRhythmRide.currentHitPresentation()==style;
            int col=i%cols,xx=x+col*(cardW+gap),yy=72+(i/cols)*(h+gap),ww=col==cols-1?w-col*(cardW+gap):cardW;
            int accent=switch(style){case CLASSIC->BLUE;case SABER_STRIKE->RED;case SABER_STRIKE_EXTREME->0xffff8e9b;case PUNCH_GLOVES->0xffffb366;case BEAT_SABER->0xff9fc5fc;};
            String detail=switch(style){case CLASSIC->"Original ride hits";case SABER_STRIKE->"Impact only • no hands";case SABER_STRIKE_EXTREME->"Your held item & swing";case PUNCH_GLOVES->"Arm & glove punch";case BEAT_SABER->"Open-hand chop";};
            box(g,xx,yy,ww,h,selected?accent:EDGE);box(g,xx+1,yy+1,ww-2,h-2,selected?0xff244057:0xff142033);
            if(h>=57){
                int cx=xx+ww/2,iy=yy+16;
                switch(style){
                    case CLASSIC->{g.fill(cx-15,iy-7,cx-2,iy+5,RED);g.fill(cx+2,iy-7,cx+15,iy+5,BLUE);}
                    case SABER_STRIKE->{for(int p=0;p<16;p++){g.fill(cx-12+p,iy+7-p/2,cx-9+p,iy+10-p/2,RED);g.fill(cx+9-p,iy+7-p/2,cx+12-p,iy+10-p/2,BLUE);}g.fill(cx-2,iy-4,cx+2,iy+1,WHITE);}
                    case SABER_STRIKE_EXTREME->{g.fill(cx-10,iy-9,cx-5,iy+6,RED);g.fill(cx+5,iy-9,cx+10,iy+6,BLUE);g.fill(cx-12,iy+6,cx-3,iy+11,MUTED);g.fill(cx+3,iy+6,cx+12,iy+11,MUTED);}
                    case PUNCH_GLOVES->{box(g,cx-16,iy-7,13,14,RED);box(g,cx+3,iy-7,13,14,BLUE);g.fill(cx-14,iy+5,cx-5,iy+9,MUTED);g.fill(cx+5,iy+5,cx+14,iy+9,MUTED);}
                    case BEAT_SABER->{for(int p=0;p<4;p++){g.fill(cx-15+p*3,iy-8,cx-13+p*3,iy,WHITE);g.fill(cx+4+p*3,iy-8,cx+6+p*3,iy,WHITE);}g.fill(cx-15,iy,cx-4,iy+6,RED);g.fill(cx+4,iy,cx+15,iy+6,BLUE);}
                }
            }
            int labelY=h>=57?yy+31:yy+Math.max(1,(h-(h>=30?20:8))/2);
            text(g,style.title+(selected?" ✓":""),xx+ww/2,labelY,selected?WHITE:accent,ww-7);
            if(h>=30)text(g,detail,xx+ww/2,labelY+11,MUTED,ww-7);
            if(selected&&h>=8)g.fill(xx+4,yy+h-3,xx+ww-4,yy+h-1,accent);
            buttons.add(new Button(xx,yy,ww,h,true,()->{if(!PartyRhythmRide.selectHitPresentation(style))showNotice("Cannot change the hit style during a ride.");}));
        }
        button(g,"DONE",x,height-48,w,19,true,true,mx,my,this::closeHitStyles);
    }
    private void themesPage(GuiGraphicsExtractor g,int x,int w,int mx,int my){
        if(lockedFilm(PartyRhythmRide.selectedSongId())){filmThemesPage(g,x,w,mx,my);return;}
        text(g,"02  /  CHOOSE ENVIRONMENT",width/2,43,BLUE,w);int half=(w-4)/2;boolean twoD=renderDimension==RideScenery.Dimension.TWO_D,canAim=!twoD&&easyChartAvailable();var controls=displayedControls();button(g,!canAim?(twoD?"CONTROLS • CLASSIC (2D)":"CONTROLS • CLASSIC (AIM EASY ONLY)"):"CONTROLS • "+(difficulty==PartyRhythmRide.Difficulty.EASY?controls.title:"CLASSIC → AIM (EASY)"),x,55,(w-4)/2,16,canAim&&difficulty==PartyRhythmRide.Difficulty.EASY&&controls.aiming(),canAim,mx,my,()->toggleAimControl(false));button(g,hitStyleLabel(),x+(w-4)/2+4,55,w-(w-4)/2-4,16,false,true,mx,my,this::openHitStyles);button(g,"3D",x,73,half,16,renderDimension==RideScenery.Dimension.THREE_D,true,mx,my,()->renderDimension=RideScenery.Dimension.THREE_D);button(g,"2D",x+half+4,73,w-half-4,16,renderDimension==RideScenery.Dimension.TWO_D,true,mx,my,()->renderDimension=RideScenery.Dimension.TWO_D);int cols=w>=300?3:2;RideScenery[] themes=java.util.Arrays.stream(RideScenery.values()).filter(theme->!theme.collectionOnly()&&RideShop.canUseTheme(theme)&&canShowScenery(theme,renderDimension)).toArray(RideScenery[]::new);int rows=(themes.length+cols-1)/cols;int h=Math.max(8,Math.min(29,(height-142)/Math.max(1,rows)-2)),bw=(w-(cols-1)*4)/cols;
        for(int i=0;i<themes.length;i++){var theme=themes[i];int xx=x+(i%cols)*(bw+4),yy=93+(i/cols)*(h+2);boolean owned=RideShop.canUseTheme(theme),supported=theme.supportsDimension(renderDimension);button(g,theme.title+(!supported?" • 2D/3D":owned?"":" • LOCKED"),xx,yy,bw,h,theme==PartyRhythmRide.currentTheme(),supported,mx,my,()->{if(!RideShop.canUseTheme(theme)){RideShop.openFrom(this,theme);return;}if(PartyRhythmRide.selectTheme(theme,renderDimension)){if(canAim&&pendingControls!=null&&!PartyRhythmRide.selectControlMode(pendingControls))showNotice("Could not save control preference.");pendingControls=null;switchPage(Page.READY);}else showNotice("Could not save environment.");});}
        button(g,"MORE WORLDS • SHOP",x,height-43,w,16,false,true,mx,my,()->{stopPreview();RideShop.openEnvironmentsFrom(this);});
    }
    private boolean canShowScenery(RideScenery view,RideScenery.Dimension mode){
        return view.supportsDimension(mode)&&(view!=RideScenery.MEGAPARTY||mode==RideScenery.Dimension.TWO_D||PartyRhythmRide.hasAuthoredLights(PartyRhythmRide.selectedSongId(),difficulty));
    }
    private void selectFilmDimension(RideScenery.Dimension mode){
        String id=PartyRhythmRide.selectedSongId();
        if(!canShowScenery(PartyRhythmRide.filmView(id),mode))PartyRhythmRide.selectFilmView(id,RideScenery.IMMERSIVE);
        PartyRhythmRide.selectDimension(mode);
    }
    private void cycleFilmScenery(){
        String id=PartyRhythmRide.selectedSongId();RideScenery film=PartyRhythmRide.disneyTheme(id);
        if(film==null)return;
        RideScenery[] options={film,RideScenery.IMMERSIVE,RideScenery.MEGAPARTY,RideScenery.WORLD};
        int i=java.util.Arrays.asList(options).indexOf(PartyRhythmRide.filmView(id));
        for(int j=1;j<=options.length;j++){RideScenery next=options[(i+j)%options.length];if(canShowScenery(next,PartyRhythmRide.currentDimension())){if(!PartyRhythmRide.selectFilmView(id,next))showNotice("Could not change scenery.");break;}}
    }
    private void filmThemesPage(GuiGraphicsExtractor g,int x,int w,int mx,int my){
        String id=PartyRhythmRide.selectedSongId();RideScenery film=PartyRhythmRide.disneyTheme(id);
        if(film==null){switchPage(Page.READY);return;}text(g,"CHOOSE SCENERY",width/2,43,BLUE,w);
        int half=(w-4)/2;button(g,"3D",x,56,half,18,renderDimension==RideScenery.Dimension.THREE_D,true,mx,my,()->renderDimension=RideScenery.Dimension.THREE_D);
        button(g,"2D",x+half+4,56,half,18,renderDimension==RideScenery.Dimension.TWO_D,true,mx,my,()->renderDimension=RideScenery.Dimension.TWO_D);
        RideScenery[] options={film,RideScenery.IMMERSIVE,RideScenery.MEGAPARTY,RideScenery.WORLD};
        String[] labels={"FILM • "+film.title,"BLACK TUNNEL","MEGA PARTY","BLUE SKY WORLD"};
        int y=79,row=Math.max(8,Math.min(34,(height-y-56)/2));
        for(int i=0;i<options.length;i++){var view=options[i];if(!canShowScenery(view,renderDimension))continue;button(g,labels[i],x+(i%2)*(half+4),y+(i/2)*(row+4),half,row,PartyRhythmRide.filmView(id)==view,true,mx,my,()->{if(PartyRhythmRide.selectFilmView(id,view)&&PartyRhythmRide.selectDimension(renderDimension))switchPage(Page.READY);});}
        if(height>=210)text(g,"3D Mega Party requires authored lighting.",width/2,y+2*(row+4)+2,MUTED,w);
        button(g,"BACK",x,height-48,w,19,false,true,mx,my,()->switchPage(Page.READY));
    }
    private void readyPage(GuiGraphicsExtractor g,int x,int w,int mx,int my){
        text(g,"03  /  READY TO RIDE",width/2,43,BLUE,w);var s=rawSelected();boolean fixed=s!=null&&lockedFilm(s.id());if(s!=null&&!canShowScenery(fixed?PartyRhythmRide.filmView(s.id()):PartyRhythmRide.currentTheme(),PartyRhythmRide.currentDimension())){if(fixed)PartyRhythmRide.selectFilmView(s.id(),RideScenery.IMMERSIVE);else PartyRhythmRide.selectTheme(RideScenery.IMMERSIVE);}
        int styleY=height-(fixed?119:97),summaryH=Math.max(0,styleY-56);
        int size=Math.min(78,summaryH-3);boolean showCover=size>=20;
        if(showCover)cover(g,s,x+6,56,size,true);
        int cx=showCover?x+(w+size)/2:width/2,tw=showCover?w-size-10:w-8;
        if(s!=null&&summaryH>=8){
            text(g,s.title(),cx,56,WHITE,tw);
            if(summaryH>=23)text(g,s.artist()+(PartyRhythmRide.hasLyrics(s.id())?" • HAS LYRICS":""),cx,69,MUTED,tw);
            if(summaryH>=36)text(g,difficulty.name()+(PartyRhythmRide.hasAuthoredLights(PartyRhythmRide.selectedSongId(),difficulty)?" ★":"")+"  •  "+(fixed?PartyRhythmRide.filmView(s.id()).title:PartyRhythmRide.currentTheme().title)+"  •  "+PartyRhythmRide.currentDimension().title,cx,82,BLUE,tw);
            if(fixed&&summaryH>=50)text(g,PartyRhythmRide.filmPartyLights(s.id())?"Mega Party • chart lighting":"Film or standard scenery",cx,95,0xffffcf70,tw);
        }
        int styleW=(w-4)/2;button(g,hitStyleLabel(),x,styleY,styleW,19,false,true,mx,my,this::openHitStyles);button(g,PartyRhythmRide.shortTrack()?"8 BLOCKS":"INFINITE",x+styleW+4,styleY,w-styleW-4,19,PartyRhythmRide.shortTrack(),PartyRhythmRide.currentDimension()==RideScenery.Dimension.THREE_D,mx,my,()->{if(!PartyRhythmRide.toggleTrackDistance())showNotice("Could not save ride distance.");});
        int half=(w-4)/2;int y=height-74;
        boolean canWatch=PartyGamesClient.authorizedDeveloper()&&s!=null&&s.audible()&&!sharedChoice;int startW=canWatch?w*2/3-2:w;
        button(g,sharedChoice?"START PARTY RIDE":"START SOLO RIDE",x,y,startW,23,true,true,mx,my,this::launchWithOrigin);
        if(canWatch)button(g,"WATCH",x+startW+4,y,w-startW-4,23,false,true,mx,my,()->{stopPreview();comparisonReturn=this;if(!PartyRhythmRide.watchVariant(s.id(),difficulty)){comparisonReturn=null;showNotice("Could not start this chart watch.");}});
        button(g,"CHANGE DIFFICULTY",x,height-48,half,19,false,true,mx,my,()->{returnAfterDifficulty=true;switchPage(Page.DIFFICULTY);});if(fixed){boolean twoD=PartyRhythmRide.currentDimension()==RideScenery.Dimension.TWO_D,canAim=!twoD&&easyChartAvailable();button(g,!canAim?(twoD?"CLASSIC (2D)":"CLASSIC (AIM EASY ONLY)"):"CONTROLS • "+(difficulty==PartyRhythmRide.Difficulty.EASY?PartyRhythmRide.currentControlMode().title:"CLASSIC → AIM (EASY)"),x+half+4,height-48,half,19,false,canAim,mx,my,()->toggleAimControl(true));int q=(w-4)/3,yy=height-97;button(g,"VIEW • "+PartyRhythmRide.currentDimension().title,x,yy,q,17,true,true,mx,my,()->selectFilmDimension(PartyRhythmRide.currentDimension()==RideScenery.Dimension.TWO_D?RideScenery.Dimension.THREE_D:RideScenery.Dimension.TWO_D));button(g,"SCENERY • "+PartyRhythmRide.filmView(s.id()).title,x+q+4,yy,w-q-4,17,false,true,mx,my,this::cycleFilmScenery);}else button(g,"CHANGE ENVIRONMENT",x+half+4,height-48,half,19,false,true,mx,my,()->{themeReturn=Page.READY;switchPage(Page.THEMES);});
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
        buttons.clear();rawCache=PartyRhythmRide.active()?List.of():PartyRhythmRide.songOptions();g.fill(0,0,width,height,BG);g.fill(0,0,width,36,0xff111d31);g.fill(0,35,width,36,0xff35516d);g.fill(0,35,width/3,36,RED);g.fill(width*2/3,35,width,36,BLUE);
        boolean browsing=page==Page.SONGS||page==Page.COVERS||page==Page.STACK;
        if(browsing){text(g,notice.isBlank()?(disneyOnly?"RHYTHM RIDE • DISNEY COLLECTION":"RHYTHM RIDE"):notice,width/2,3,notice.isBlank()?WHITE:0xffffcf70,width-12);}
        else {text(g,"RHYTHM RIDE",width/2,5,WHITE,width-112);text(g,notice.isBlank()?(disneyOnly?"DISNEY COLLECTION • THEMED OR PARTY":"SELECT YOUR TRACK"):notice,width/2,20,notice.isBlank()?MUTED:0xffffcf70,width-100);}
        int w=panelWidth(),x=panelLeft();boolean admin=PartyGamesClient.authorizedDeveloper(),active=PartyRhythmRide.active();
        if(!active)tickPreview();
        if(!active){
            if(browsing){
                int gear=admin?21:0,shopW=Math.max(30,Math.min(64,w/6)),audioW=Math.max(20,Math.min(44,w/8)),right=shopW+audioW+gear+7,tab=Math.max(12,Math.min(54,(w-right-5)/3));
                button(g,tab>=31?"LIST":"L",x,16,tab,17,page==Page.SONGS,true,mx,my,()->switchPage(Page.SONGS));
                button(g,tab>=44?"COVERS":"C",x+tab+2,16,tab,17,page==Page.COVERS,true,mx,my,()->switchPage(Page.COVERS));
                button(g,tab>=39?"STACK":"S",x+2*(tab+2),16,tab,17,page==Page.STACK,true,mx,my,()->switchPage(Page.STACK));
                int shopX=x+w-gear-shopW;button(g,previewEnabled?"♫ ON":"♫ OFF",shopX-audioW-3,16,audioW,17,previewEnabled,true,mx,my,()->{previewEnabled=!previewEnabled;stopPreview();});
                button(g,shopW>=48?"SHOP ›":"SHOP",shopX,14,shopW,20,true,true,mx,my,()->{stopPreview();RideShop.openFrom(this,null);});g.fill(shopX+4,31,shopX+shopW-4,33,RED);
                if(admin)button(g,"⚙",x+w-19,16,19,17,false,true,mx,my,()->{if(page!=Page.SETTINGS)returnPage=page;switchPage(Page.SETTINGS);});
            }else {if(page!=Page.MODE)button(g,"‹ SONGS",x,8,54,20,false,true,mx,my,this::backToBrowser);
                if(admin)button(g,"⚙",x+w-20,8,20,20,false,true,mx,my,()->{if(page!=Page.SETTINGS)returnPage=page;switchPage(Page.SETTINGS);});}
        }
        if(active){stopPreview();text(g,PartyRhythmRide.paused()?"RIDE PAUSED":"SHARED RIDE IN PROGRESS",width/2,43,BLUE,w);text(g,PartyRhythmRide.paused()?"Song, chart and countdown paused":"Shared song continues for other riders",width/2,56,MUTED,w);button(g,"RETURN TO RIDE",x,72,w,23,true,true,mx,my,()->Minecraft.getInstance().gui.setScreen(null));button(g,"STOP RIDE",x,100,w,23,false,true,mx,my,this::stopToBrowser);}
        else switch(page){
            case MODE->{text(g,"HOW DO YOU WANT TO PLAY?",width/2,49,BLUE,w);int gap=7,half=(w-gap)/2,y=67,cardH=Math.max(48,Math.min(92,height-y-46));box(g,x,y,half,cardH,PANEL);box(g,x+half+gap,y,half,cardH,PANEL);text(g,"SOLO",x+half/2,y+12,BLUE,half-8);text(g,"Play at your own pace",x+half/2,y+26,MUTED,half-10);text(g,"PARTY",x+half+gap+half/2,y+12,RED,half-8);text(g,"Invite others to the ride",x+half+gap+half/2,y+26,MUTED,half-10);button(g,"PLAY SOLO",x+5,y+cardH-25,half-10,20,true,true,mx,my,()->{PartyRideInvites.clearDraft();sharedChoice=false;backToBrowser();});button(g,"PLAY WITH PARTY",x+half+gap+5,y+cardH-25,half-10,20,true,true,mx,my,()->PartyRideInvites.pickRecipients(()->{sharedChoice=true;Minecraft.getInstance().gui.setScreen(this);backToBrowser();}));if(PartyRhythmRide.inviteAvailable())button(g,"ACCEPT RIDE INVITATION",x,height-48,w,19,true,true,mx,my,PartyRhythmRide::join);}
            case SONGS->songBrowser(g,x,w,mx,my);
            case COVERS->coverBrowser(g,x,w,mx,my,false);
            case STACK->coverBrowser(g,x,w,mx,my,true);
            case DIFFICULTY->difficultyPage(g,x,w,mx,my);
            case COMPARE->comparePage(g,x,w,mx,my);
            case THEMES->themesPage(g,x,w,mx,my);
            case READY->readyPage(g,x,w,mx,my);
            case HIT_STYLES->hitStylesPage(g,x,w,mx,my);
            case SETTINGS->{if(admin){g.centeredText(font,Component.literal("ADMIN ONLY").withStyle(net.minecraft.ChatFormatting.BOLD),width/2,45,RED);text(g,"Recording and calibration tools",width/2,59,MUTED,w);button(g,"RECORD CHART",x,75,w,23,false,true,mx,my,()->switchPage(Page.RECORD));button(g,"CALIBRATE SELECTED DIFFICULTY",x,103,w,23,false,true,mx,my,()->PartyRhythmRide.calibrate(PartyRhythmRide.availableDifficulty(difficulty)));button(g,"BACK",x,height-48,w,19,false,true,mx,my,()->switchPage(returnPage));}else switchPage(Page.SONGS);}
            case RECORD->{if(admin){text(g,"ADMIN ONLY  /  RECORD A MISSING DIFFICULTY",width/2,44,RED,w);int row=Math.max(10,Math.min(21,(height-82)/5-2));for(int i=0;i<5;i++){var d=PartyRhythmRide.Difficulty.values()[i];boolean missing=!PartyRhythmRide.hasDifficulty(d);button(g,d.name()+(missing?"  •  RECORD":"  •  EXISTS"),x,58+i*(row+2),w,row,false,missing,mx,my,()->{if(PartyRhythmRide.recordChart(d))switchPage(Page.SONGS);});}}else switchPage(Page.SONGS);}
        }
        if(!active&&(page==Page.SONGS||page==Page.COVERS||page==Page.STACK)){int bw=Math.min(100,Math.max(22,w/3-4)),dw=Math.min(125,Math.max(22,w/3-4));button(g,"BACK",x,height-23,bw,19,false,true,mx,my,()->switchPage(Page.MODE));button(g,disneyOnly?"ALL SONGS":"DISNEY SONGS",x+bw+4,height-23,dw,19,disneyOnly,true,mx,my,this::toggleDisney);button(g,"BACK TO PARTY GAMES",x+bw+dw+8,height-23,w-bw-dw-8,19,false,true,mx,my,()->{stopPreview();Minecraft.getInstance().gui.setScreen(new PartyGamesMenuScreen());});}else button(g,"BACK TO PARTY GAMES",x,height-23,w,19,false,true,mx,my,()->{stopPreview();Minecraft.getInstance().gui.setScreen(new PartyGamesMenuScreen());});
        super.extractRenderState(g,mx,my,delta);
    }
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean doubleClick){
        if(e.button()==0)for(int i=buttons.size()-1;i>=0;i--){Button b=buttons.get(i);if(QuickDuelUi.hit(e.x(),e.y(),b.x(),b.y(),b.w(),b.h())){if(b.enabled()){buttons.clear();notice="";b.action().run();}return true;}}
        return super.mouseClicked(e,doubleClick);
    }
    private boolean pausedRide;
    @Override public void removed(){stopPreview();if(pausedRide){pausedRide=false;PartyRhythmRide.resumeFromMenu();}super.removed();}
    @Override public boolean isPauseScreen(){return false;}
}
