package uk.bendiebuildstudios.partygames;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** One text field per supplied lyric cue. Draft changes are local, and normal
 * Rhythm Ride note/chart/flying lyric rendering is never entered by this menu. */
public final class PartyRhythmRideLyricScreen extends Screen {
    private static final int WHITE=0xfff4edf9, SOFT=0xffb8c7d9, GOLD=0xffffd88d;
    private EditBox input;
    private Button prev,next,done,skip,play,preview,stop,save,source;
    private boolean syncing,choosingSource,confirmReplace,previewMode;
    private String notice;
    private List<RideLyrics.Cue> previewCues=List.of();
    private int panelX,panelW,top,inputY,previewY,statusY;
    PartyRhythmRideLyricScreen(String initial){super(Component.literal("Rhythm Ride • Lyric editor"));notice=initial==null?"":initial;}
    private RideLyricDraft draft(){return PartyRhythmRide.editorDraft();}
    private Button widget(String label,int x,int y,int w,int h,Runnable action){
        var button=Button.builder(Component.literal(label),b->action.run()).bounds(x,y,w,h).build();
        return addRenderableWidget(button);
    }
    @Override protected void init(){
        super.init();input=null;prev=next=done=skip=play=preview=stop=save=source=null;
        panelW=Math.max(100,Math.min(480,width-16));panelX=(width-panelW)/2;top=Math.max(3,(height-205)/2);
        boolean compact=height<180;int h=compact?15:19,gap=4;
        statusY=Math.max(top+110,height-25);
        var d=draft();
        if(d==null||choosingSource){
            int y=top+47,w=panelW-20,x=panelX+10;
            widget("Load supplied captions",x,y,w,h,()->load("captions"));y+=h+5;
            widget("Use recorded lyric-line markers",x,y,w,h,()->load("markers"));y+=h+5;
            widget("Use local Expert+ timestamps",x,y,w,h,()->load("expertplus"));y+=h+5;
            widget(d==null?"Close":"Back to draft",x,y,w,h,d==null?this::onClose:()->{choosingSource=false;rebuildWidgets();});
            previewY=y+h+3;return;
        }
        inputY=top+(compact?31:43);
        input=new EditBox(font,panelX+8,inputY,panelW-16,compact?18:21,Component.literal("Current lyric line"));
        input.setMaxLength(180);input.setHint(Component.literal("Type the words for this cue"));
        syncing=true;input.setValue(d.editorText());syncing=false;
        input.setResponder(value->{
            if(syncing)return;var current=draft();if(current!=null&&!current.atEnd())current.rememberEditorText(value);
            if(confirmReplace){confirmReplace=false;updateButtons();}
        });
        addRenderableWidget(input);
        int y=inputY+(compact?18:21)+4,x=panelX+8,w=panelW-16,quarter=(w-3*gap)/4;
        prev=widget("Prev",x,y,quarter,h,()->navigate(false));
        done=widget("Done  >",x+quarter+gap,y,quarter,h,this::done);
        skip=widget("Skip  >",x+2*(quarter+gap),y,quarter,h,this::skip);
        next=widget("Next",x+3*(quarter+gap),y,w-3*(quarter+gap),h,()->navigate(true));
        y+=h+3;int third=(w-2*gap)/3;
        play=widget("Play audio",x,y,third,h,()->listen(false));
        preview=widget("Preview -5s",x+third+gap,y,third,h,()->listen(true));
        stop=widget("Stop audio",x+2*(third+gap),y,w-2*(third+gap),h,this::stopAudio);
        y+=h+3;
        save=widget("Save LRC",x,y,third,h,this::save);
        source=widget("Source",x+third+gap,y,third,h,()->{
            var current=draft();remember();if(current!=null&&current.dirty()){feedback("Save the current draft before changing its source.");return;}
            stopAudio();choosingSource=true;rebuildWidgets();
        });
        widget("Close",x+2*(third+gap),y,w-2*(third+gap),h,this::onClose);
        previewY=y+h+5;updateButtons();
        if(!d.atEnd())setInitialFocus(input);
    }
    private void load(String kind){
        RideLyricCueAudio.stop();previewMode=false;confirmReplace=false;
        var result=PartyRhythmRide.editorLoad(kind);feedback(result.text());
        if(result.ok()){choosingSource=false;rebuildWidgets();}
    }
    private void feedback(String message){notice=message==null?"":message;}
    private void remember(){var d=draft();if(d!=null&&input!=null&&!d.atEnd())d.rememberEditorText(input.getValue());}
    private void updateButtons(){
        var d=draft();if(input==null||d==null)return;boolean cue=!d.atEnd(),busy=RideLyricCueAudio.busy();
        input.active=cue;input.setEditable(cue);
        prev.active=d.cursor()>0;next.active=cue;done.active=cue;skip.active=cue;
        play.active=cue&&!busy;preview.active=cue&&!busy;stop.active=busy;
        source.active=!d.dirty();save.active=d.filled()>0;
        save.setMessage(Component.literal(confirmReplace?"Replace + backup":"Save LRC"));
    }
    private void showCue(){
        var d=draft();if(d==null||input==null)return;
        syncing=true;input.setValue(d.editorText());syncing=false;
        updateButtons();if(!d.atEnd())setInitialFocus(input);
    }
    private void navigate(boolean forward){
        var d=draft();if(d==null)return;remember();stopAudio();confirmReplace=false;
        if(forward?d.next():d.prev()){feedback(d.atEnd()?"Reached end. Save when all cues are marked.":"Cue changed; uncommitted text retained.");showCue();}
    }
    private void done(){
        var d=draft();if(d==null||input==null||d.atEnd())return;
        if(!d.edit(input.getValue())){feedback("Type 1–180 plain characters; use Skip for an intentionally empty cue.");return;}
        stopAudio();confirmReplace=false;feedback(d.atEnd()?"All cue positions reached. Save LRC when ready.":"Line saved in draft. Next cue ready.");showCue();
    }
    private void skip(){
        var d=draft();if(d==null||!d.skip())return;
        stopAudio();confirmReplace=false;feedback(d.atEnd()?"Cue skipped. Save LRC when ready.":"Cue skipped; next cue ready.");showCue();
    }
    private List<RideLyrics.Cue> previewSnapshot(RideLyricDraft d){
        // Preview the current textbox in memory without committing its words or
        // moving any supplied lyric timestamps. No generated words are added.
        var cues=new ArrayList<>(d.cues());if(input==null||d.atEnd())return List.copyOf(cues);
        String old=d.currentText(),typed=input.getValue().strip();long ms=d.currentTime();
        if(old!=null&&!old.isBlank())cues.removeIf(c->c.ms()==ms&&c.text().equals(old));
        if(!typed.isBlank()&&!typed.matches("^\\[\\d{1,2}:\\d{2}(?:[.:]\\d{1,3})?\\].*")&&!typed.codePoints().anyMatch(Character::isISOControl))try{cues.add(new RideLyrics.Cue(ms,typed));}catch(IllegalArgumentException ignored){}
        return RideLyrics.sorted(cues);
    }
    private void listen(boolean leadIn){
        var d=draft();if(d==null||d.atEnd())return;
        remember();confirmReplace=false;previewCues=previewSnapshot(d);previewMode=leadIn;
        boolean ok=PartyRhythmRide.editorListen(leadIn,msg->{if(Minecraft.getInstance().gui.screen()==this)feedback(msg);});
        if(!ok){previewMode=false;previewCues=List.of();}updateButtons();
    }
    private void stopAudio(){RideLyricCueAudio.stop();previewMode=false;previewCues=List.of();updateButtons();}
    private void save(){
        remember();stopAudio();var d=draft();if(d==null)return;
        // A deliberate second click is needed for an existing local LRC. The
        // underlying draft saver makes a backup and atomic replacement.
        var result=PartyRhythmRide.editorSave(confirmReplace);confirmReplace=result.confirmReplace();
        feedback(result.text());updateButtons();
    }
    @Override public void tick(){super.tick();updateButtons();}
    private void centered(GuiGraphicsExtractor g,String message,int y,int color){
        g.centeredText(font,Component.literal(font.plainSubstrByWidth(message,Math.max(20,panelW-16))),width/2,y,color);
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
        g.fill(0,0,width,height,0xff101522);g.fill(panelX,top,panelX+panelW,Math.max(top+32,height-4),0xff1b2234);
        g.fill(panelX,top,panelX+panelW,top+2,0xff7ecfff);
        var d=draft();centered(g,"RHYTHM RIDE • LYRIC EDITOR",top+5,WHITE);
        if(d==null||choosingSource){
            centered(g,PartyRhythmRide.editorSongTitle(),top+20,GOLD);
            centered(g,"Choose supplied words or recorded timestamps",top+32,SOFT);
        }else{
            centered(g,d.title()+" • "+d.resolved()+"/"+d.size()+" marked",top+17,GOLD);
            String cue=d.atEnd()?"END OF DRAFT":("CUE "+(d.cursor()+1)+"/"+d.size()+" • "+RideLyricDraft.time(d.currentTime())+" → "+RideLyricDraft.time(d.nextTime()));
            centered(g,cue,top+(height<180?26:30),SOFT);
            long at=RideLyricCueAudio.positionMs();
            if(at>=0&&previewY<statusY-4){
                centered(g,(previewMode?"RAW PREVIEW":"LISTENING")+" • "+RideLyricDraft.time(at),previewY,0xff82d9ee);
                String text=RideLyrics.current(previewCues,at);
                if(text.isBlank())text="(no marked lyric at this timestamp)";
                if(previewY+10<statusY)centered(g,text,previewY+11,WHITE);
            }else if(previewY<statusY-8)centered(g,"Preview plays the preceding 5 seconds through this cue.",previewY,SOFT);
        }
        if(!notice.isBlank()){
            int y=Math.max(top+60,statusY);g.fill(panelX+4,y-3,panelX+panelW-4,height-4,0xff313044);
            String first=font.plainSubstrByWidth(notice,Math.max(20,panelW-18));
            centered(g,first,y,GOLD);
            String rest=notice.substring(Math.min(first.length(),notice.length())).stripLeading();if(!rest.isBlank()&&y+11<height-3)centered(g,rest,y+11,GOLD);
        }
        super.extractRenderState(g,mx,my,delta);
    }
    @Override public void onClose(){remember();RideLyricCueAudio.stop();Minecraft.getInstance().gui.setScreen(null);}
    @Override public void removed(){remember();RideLyricCueAudio.stop();super.removed();}
    @Override public boolean isPauseScreen(){return false;}
}
