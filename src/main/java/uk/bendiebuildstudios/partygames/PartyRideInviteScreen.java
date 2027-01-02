package uk.bendiebuildstudios.partygames;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Recipient selection happens before picking a song; guests see a specific song invite later. */
final class PartyRideInviteScreen extends Screen {
    enum Mode{PICK,LOBBY,INCOMING}
    private final Mode mode;
    private int page;
    private String fingerprint="";
    private final List<Face> faces=new ArrayList<>();
    private record Face(PartyGamesRelayClient.Player player,int x,int y){}
    PartyRideInviteScreen(Mode mode){super(Component.literal("Rhythm Ride Party"));this.mode=mode;}
    private int rows(){return Math.max(1,(height-133)/25);}
    private int widthOfPanel(){return Math.max(120,Math.min(330,width-24));}
    private void button(String text,int x,int y,int w,int h,boolean enabled,Runnable action){
        var widget=Button.builder(Component.literal(text),b->action.run()).bounds(x,y,w,h).build();widget.active=enabled;addRenderableWidget(widget);
    }
    private String fingerprint(){return mode+"|"+PartyRideInvites.ready()+"|"+PartyRideInvites.peers().stream().map(p->p.id()+":"+PartyExperienceRelay.unavailable(p.id())+":"+PartyRideInvites.selected(p.id())).toList()+"|"+PartyRideInvites.guests()+"|"+PartyRideInvites.incomingAvailable()+"|"+PartyRideInvites.incomingAccepted()+"|"+PartyRideInvites.acceptedCount()+"|"+PartyRideInvites.offeredSong();}
    @Override protected void init(){
        faces.clear();fingerprint=fingerprint();
        int w=widthOfPanel(),x=(width-w)/2,half=(w-5)/2;
        if(mode==Mode.INCOMING){
            if(PartyRideInvites.incomingAvailable()){
                boolean accepted=PartyRideInvites.incomingAccepted();
                button(accepted?"WAITING FOR HOST":"ACCEPT INVITE",x,height/2+20,half,24,!accepted,()->{PartyRideInvites.accept();refresh();});
                button(accepted?"CANCEL ACCEPTANCE":"DECLINE",x+half+5,height/2+20,w-half-5,24,true,()->{PartyRideInvites.decline();PartyRhythmRide.open();});
            }else button("BACK TO RHYTHM RIDE",x,height-30,w,24,true,PartyRhythmRide::open);
            return;
        }
        if(mode==Mode.PICK){
            var members=PartyRideInvites.peers();int rows=rows(),pages=Math.max(1,(members.size()+rows-1)/rows);page=Math.min(page,pages-1);
            for(int i=0;i<rows&&i+page*rows<members.size();i++){
                var p=members.get(i+page*rows);int y=50+i*25;boolean selected=PartyRideInvites.selected(p.id()),busy=PartyExperienceRelay.unavailable(p.id());
                String label=(selected?"✓  ":"")+(busy&&!selected?"BUSY • ":"")+p.name();
                button("       "+font.plainSubstrByWidth(label,w-42),x,y,w,23,selected||!busy,()->{PartyRideInvites.toggle(p.id());refresh();});faces.add(new Face(p,x+4,y+2));
            }
            if(pages>1){button("◀",x,height-75,34,18,page>0,()->{page--;refresh();});button("▶",x+w-34,height-75,34,18,page+1<pages,()->{page++;refresh();});}
            button("BACK",x,height-30,half,24,true,PartyRideInvites::backFromPicker);
            button("CHOOSE SONG ("+PartyRideInvites.selectedCount()+")",x+half+5,height-30,w-half-5,24,PartyRideInvites.selectedCount()>0,PartyRideInvites::continueSelection);
        }else{
            if(PartyRideInvites.offeredSong()==null){button("BACK",x,height-30,w,24,true,PartyRhythmRide::open);return;}
            int per=Math.max(1,(height-125)/12),pages=Math.max(1,(PartyRideInvites.guests().size()+per-1)/per);page=Math.min(page,pages-1);
            if(pages>1){button("◀",x,height-68,30,17,page>0,()->{page--;refresh();});button("▶",x+w-30,height-68,30,17,page+1<pages,()->{page++;refresh();});}
            button("CANCEL",x,height-30,half,24,true,()->{PartyRideInvites.cancelLobby();PartyRhythmRide.open();});
            button("START • "+(PartyRideInvites.acceptedCount()+1)+" RIDERS",x+half+5,height-30,w-half-5,24,PartyRideInvites.acceptedCount()>0,PartyRideInvites::start);
        }
    }
    private void refresh(){clearWidgets();init();}
    @Override public void tick(){super.tick();if(!fingerprint.equals(fingerprint()))refresh();}
    private void center(GuiGraphicsExtractor g,String text,int y,int colour){g.centeredText(font,Component.literal(font.plainSubstrByWidth(text,width-12)),width/2,y,colour);}
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
        g.fill(0,0,width,height,0xff101321);g.fill(0,0,width,39,0xff161d2d);g.fill(0,37,width,39,0xff9c61d7);
        center(g,"RHYTHM RIDE • "+(mode==Mode.PICK?"CHOOSE RIDERS":mode==Mode.LOBBY?"INVITATION LOBBY":"RIDE INVITATION"),10,0xfff4edff);
        center(g,"Your social party stays unchanged.",24,0xffc8c0d8);
        if(mode==Mode.PICK){
            if(PartyRideInvites.peers().isEmpty())center(g,PartyRideInvites.ready()?"No other online mod players.":"Connecting to online mod players…",height/2,0xffd6c8ff);
            center(g,"Selected "+PartyRideInvites.selectedCount()+" of "+(PartyRideInvites.MAX_RIDERS-1),height-53,0xff82e7b1);
        }else if(mode==Mode.INCOMING){
            var offer=PartyRideInvites.incomingSong();
            if(offer!=null&&PartyRideInvites.incomingAvailable()){
                center(g,PartyRideInvites.inviter()+" invited you to play:",height/2-40,0xffe2d5ff);
                center(g,offer.title(),height/2-23,0xfff9d16c);
                center(g,offer.difficulty().name(),height/2-9,0xffb5e4fa);
            }else center(g,"The invitation expired or was cancelled.",height/2,0xffe2d5ff);
        }else{
            var offer=PartyRideInvites.offeredSong();
            if(offer!=null){
                center(g,offer.title()+" • "+offer.difficulty().name(),47,0xfff9d16c);
                int y=63,per=Math.max(1,(height-125)/12);for(var guest:PartyRideInvites.guests().stream().skip((long)page*per).limit(per).toList()){
                    int color=guest.status().equals("ACCEPTED")?0xff7ce4aa:guest.status().equals("QUEUED")||guest.status().equals("INVITED")?0xffe9c16c:0xffb0a7b8;
                    center(g,guest.name()+" • "+guest.status(),y,color);y+=12;
                }
                center(g,"Only accepted riders start with you.",height-50,0xffbbdcff);
            }else center(g,"No invitation lobby.",height/2,0xffe2d5ff);
        }
        String status=PartyRideInvites.status();if(!status.isBlank())center(g,status,mode==Mode.INCOMING?height-13:mode==Mode.LOBBY?height-84:height-68,0xffe7b3ff);
        super.extractRenderState(g,mx,my,delta);
        for(var face:faces)PartyGamesMenuScreen.drawPlayerHead(g,face.player(),face.x(),face.y());
    }
    @Override public void onClose(){
        // Escape from a picker discards a local draft; leaving an invitation screen does not
        // silently accept or reject. The lobby can be reopened before invites expire.
        if(mode==Mode.PICK)PartyRideInvites.backFromPicker();
        else Minecraft.getInstance().gui.setScreen(null);
    }
    @Override public boolean isPauseScreen(){return false;}
}
