package uk.bendiebuildstudios.partygames;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Original Minecraft-styled council panel. The authoritative host owns vote results. */
public final class PartyMeetingScreen extends Screen {
    private static final int[] COLOURS={0xFFE54D4D,0xFF4889EE,0xFF378C51,0xFFE8CB4B,0xFFA56BE7,0xFF43CFE0,
        0xFFFF9C41,0xFFF58EBF,0xFF99D64D,0xFFC54BBF,0xFF82C5FF,0xFFB4BAC5,0xFF68717B,0xFF956849,0xFF343A48,0xFFEDF3F6};
    private record Card(PartyMinigameState.PlayerState player,int x,int y,int width) {}
    private final java.util.ArrayList<Card> cards=new java.util.ArrayList<>();
    private String selected="";
    private int pendingTicks,page,pages=1,left,panelWidth,top;
    private String signature="";
    public PartyMeetingScreen(){super(Component.literal("Emergency Council"));}

    private boolean canVote(){
        var self=PartyMinigameState.player(PartyMinigameState.localPlayerId());
        return self!=null&&self.alive&&!PartyMinigameState.hasVoted(self.id)&&!PartyMinigameState.meetingResolved()
            &&PartyMinigameState.meetingSeconds()>0&&!PartyMinigameState.meetingTravelPending()&&pendingTicks==0;
    }

    private String signature(){
        StringBuilder result=new StringBuilder().append(PartyMinigameState.meetingResolved()).append(':').append(canVote());
        for(var p:PartyMinigameState.players())result.append('|').append(p.id).append(':').append(p.alive)
            .append(':').append(PartyMinigameState.hasVoted(p.id)).append(':').append(p.woolColour);
        return result.toString();
    }

    @Override protected void init(){
        clearWidgets();cards.clear();signature=signature();
        panelWidth=Math.min(width-12,Math.max(252,Math.min(346,width*2/5)));
        left=width-panelWidth-6;
        int visibleRows=Math.min(5,Math.max(1,(PartyMinigameState.players().size()+1)/2));
        top=Math.max(6,height-122-24*visibleRows);
        int gap=8;
        int columns=2;
        int rows=Math.max(1,(height-top-122)/24);
        int capacity=rows*columns;
        List<PartyMinigameState.PlayerState> players=PartyMinigameState.players();
        pages=Math.max(1,(players.size()+capacity-1)/capacity);
        page=Math.max(0,Math.min(page,pages-1));
        int cardWidth=(panelWidth-24-(columns-1)*gap)/columns;
        boolean voting=canVote(),resolved=PartyMinigameState.meetingResolved();
        for(int index=page*capacity;index<Math.min(players.size(),(page+1)*capacity);index++){
            var player=players.get(index);
            int slot=index-page*capacity;
            int x=left+12+(slot%columns)*(cardWidth+gap),y=top+26+(slot/columns)*24;
            cards.add(new Card(player,x,y,cardWidth));
            boolean picked=player.id.equals(selected)&&voting;
            String label=player.name;
            if(label.length()>16)label=label.substring(0,15)+"…";
            if(!player.alive)label="§m"+label;
            else if(PartyMinigameState.meetingReporter().equals(player.id))label+=" ★";
            if(resolved)label+=" ("+PartyMinigameState.meetingVotesFor(player.id)+")";
            else if(PartyMinigameState.hasVoted(player.id))label+=" ✓";
            label=font.plainSubstrByWidth(label,Math.max(8,cardWidth-(picked?78:33)));
            Button target=Button.builder(Component.literal(label),b->{selected=player.id;init();})
                .bounds(x+25,y+1,Math.max(1,cardWidth-(picked?72:27)),20).build();
            target.active=voting&&player.alive&&!player.id.equals(PartyMinigameState.localPlayerId());
            addRenderableWidget(target);
            if(picked){
                button("§a✔",x+cardWidth-46,y+2,21,this::submit,true);
                button("§c✘",x+cardWidth-23,y+2,21,()->{selected="";init();},true);
            }
        }
        int footer=height-72;
        int segment=Math.max(1,(panelWidth-28)/3);
        if(pages>1){
            button("Previous",left+12,footer-21,segment,()->{page--;init();},page>0);
            button("Next",left+12+segment*2,footer-21,segment,()->{page++;init();},page+1<pages);
        }
        button(resolved?"Skip: "+PartyMinigameState.meetingVotesFor("SKIP"):"Skip vote",left+10,footer,segment,
            ()->{selected="SKIP";init();},voting);
        if(selected.equals("SKIP")){
            button("§a✔",left+14+segment,footer,segment,this::submit,voting);
            button("§c✘",left+18+segment*2,footer,segment,()->{selected="";init();},voting);
        }
        boolean host=PartyGamesRelayClient.isHost()||PartyMinigameState.soloTest();
        button("Meeting",left+10,height-24,segment,()->{},false);
        button(host?"End voting":"Leave game",left+14+segment,height-24,segment,()->{
            if(host)PartyMinigameState.requestAction("endmeeting",null);
            else{PartyMinigameState.leaveGame();onClose();}
        },!host||!resolved&&!PartyMinigameState.meetingTravelPending());
        if(host)button("End game",left+18+segment*2,height-24,segment,()->{PartyMinigameState.endByHost();onClose();},true);
    }

    static void suit(GuiGraphicsExtractor g,int x,int y,int colour){
        g.fill(x-9,y-3,x+6,y+6,0xff142030);
        g.fill(x-6,y-9,x+7,y+7,0xff142030);
        g.fill(x-5,y-8,x+6,y+5,colour);
        g.fill(x-8,y-2,x-5,y+4,colour);
        g.fill(x-5,y+5,x-1,y+9,colour);g.fill(x+2,y+5,x+6,y+9,colour);
        g.fill(x-2,y-6,x+8,y+1,0xff192e42);
        g.fill(x-1,y-5,x+7,y,0xff7cceea);g.fill(x+2,y-5,x+6,y-3,0xffefffff);
    }
    private void submit(){
        if(!canVote()||selected.isBlank())return;
        String target=selected;
        selected="";pendingTicks=40;
        PartyMinigameState.requestAction("vote",target);init();
    }

    private void button(String label,int x,int y,int w,Runnable action,boolean enabled){
        var widget=Button.builder(Component.literal(label),b->action.run()).bounds(x,y,w,18).build();
        widget.active=enabled;addRenderableWidget(widget);
    }

    @Override public void tick(){
        super.tick();
        if(!PartyMinigameState.meetingActive()||PartyMinigameState.ejectionPresentation()){onClose();return;}
        if(pendingTicks>0)pendingTicks--;
        if(!signature().equals(signature)){
            if(!canVote())selected="";
            else if(!selected.isBlank()&&!"SKIP".equals(selected)){
                var target=PartyMinigameState.player(selected);
                if(target==null||!target.alive)selected="";
            }
            init();
        }
    }

    @Override public void extractRenderState(GuiGraphicsExtractor graphics,int mouseX,int mouseY,float delta){
        if(PartyMinigameState.meetingResolved()&&!PartyMinigameState.ejected().isBlank())return;
        int right=left+panelWidth;
        graphics.fill(left-3,top-3,right+3,height-1,0xf4172537);
        graphics.fill(left,top,right,height-4,0xffbcdaf5);
        graphics.fill(left,top,right,top+3,0xff61788e);

        boolean resolved=PartyMinigameState.meetingResolved();
        String heading=resolved?PartyMinigameState.meetingResult():"Who Is The Impostor?";
        graphics.centeredText(font,Component.literal(heading),left+panelWidth/2,top+10,0xff1c344f);
        for(Card card:cards){
            var p=card.player();
            int x=card.x(),y=card.y(),r=x+card.width();
            graphics.fill(x,y,r,y+22,p.alive?0xfff8fcff:0xff95a6b6);
            graphics.fill(x,y,x+3,y+22,p.alive?COLOURS[Math.floorMod(p.woolColour,COLOURS.length)]:0xFF707782);
            if(p.id.equals(selected)){
                graphics.fill(x,y,r,y+2,0xff276395);
                graphics.fill(x,y+20,r,y+22,0xff276395);
            }
            suit(graphics,x+14,y+11,p.alive?COLOURS[Math.floorMod(p.woolColour,16)]:0xff737e87);
            if(PartyMinigameState.hasVoted(p.id)&&!resolved){
                graphics.fill(x,y,x+25,y+8,0xffbd2b50);
                graphics.centeredText(font,Component.literal("VOTE"),x+13,y,0xffffffff);
            }
            if(!p.alive){
                graphics.fill(x+5,y+3,x+24,y+21,0xA0232730);
                graphics.centeredText(font,Component.literal("X"),x+17,y+9,0xFFFF7777);
            }
        }
        int footer=height-72;
        if(selected.isEmpty()&&!resolved)graphics.centeredText(font,Component.literal("★ Reporter"),left+panelWidth*3/4,footer+5,0xff334867);
        if(pages>1)graphics.centeredText(font,Component.literal((page+1)+"/"+pages),left+panelWidth/2,footer-17,0xff203753);
        String status=resolved?"Results close in "+PartyMinigameState.meetingSeconds()+"s":
            PartyMinigameState.hasVoted(PartyMinigameState.localPlayerId())?"Vote locked • waiting for others":
            PartyMinigameState.meetingTravelPending()?"Gathering players…":pendingTicks>0?"Submitting vote…":!canVote()?"Spectating":selected.isEmpty()?"Select a player or skip":"Confirm "+("SKIP".equals(selected)?"skip":PartyMinigameState.player(selected)==null?"vote":PartyMinigameState.player(selected).name);
        graphics.centeredText(font,Component.literal(status),left+panelWidth/2,height-50,0xff223957);
        graphics.centeredText(font,Component.literal(resolved?"":PartyMinigameState.meetingVoteCount()+" votes • Voting ends in "+PartyMinigameState.meetingSeconds()+"s"),
            left+panelWidth/2,height-38,0xff276395);
        super.extractRenderState(graphics,mouseX,mouseY,delta);
    }
    @Override public boolean shouldCloseOnEsc(){return false;}
    @Override public boolean isPauseScreen(){return false;}
}
