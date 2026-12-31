package uk.bendiebuildstudios.partygames;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Choose a member of the existing shared party for a private Checkers match. */
final class PartyCheckersInviteScreen extends Screen {
    private int page;
    private String fingerprint="";
    private final List<MemberRow> rows=new ArrayList<>();
    private record MemberRow(PartyGamesRelayClient.Player player,int x,int y){}

    PartyCheckersInviteScreen(){super(Component.literal("Checkers 1v1"));}
    private List<PartyGamesRelayClient.Player> members(){
        if(!PartyGamesRelayClient.hasPartyMembership())return List.of();
        String me=PartyGamesRelayClient.playerId();
        return PartyGamesRelayClient.players().stream().filter(p->!p.id().isBlank()&&!p.id().equals(me)).toList();
    }
    private String memberName(String id){
        var roster=PartyGamesRelayClient.players();
        for(int i=0;i<roster.size();i++){
            var member=roster.get(i);
            if(!member.id().equals(id))continue;
            String label=SharedPartyGame.memberName(member);
            return label.isBlank()||label.equalsIgnoreCase("Player")?"Party member "+(i+1):label;
        }
        return "Party member";
    }
    private String fingerprint(){
        return PartyGamesRelayClient.hasPartyMembership()+"|"+PartyGamesRelayClient.lobbyCode()+"|"+
            PartyCheckersState.incomingInviter()+"|"+PartyCheckersState.outgoingTarget()+"|"+
            PartyCheckersState.inviteStatus()+"|"+members().stream().map(PartyGamesRelayClient.Player::id).toList();
    }
    private void button(String label,int x,int y,int w,int h,Runnable action){
        addRenderableWidget(Button.builder(Component.literal(label),b->action.run()).bounds(x,y,w,h).build());
    }
    private int perPage(){return Math.max(1,(height-141)/31);}
    private void refresh(){clearWidgets();init();}
    @Override protected void init(){
        rows.clear();
        fingerprint=fingerprint();
        int cx=width/2,wide=Math.min(290,width-24);
        String incoming=PartyCheckersState.incomingInviter(),outgoing=PartyCheckersState.outgoingTarget();
        if(!PartyGamesRelayClient.hasPartyMembership()){
            button("OPEN SHARED PARTY",cx-wide/2,height/2-8,wide,28,SharedPartyGame::open);
        }else if(!incoming.isBlank()){
            int w=(wide-6)/2;
            button("ACCEPT 1V1",cx-wide/2,height/2+12,w,27,()->{PartyCheckersState.acceptInvite();refresh();});
            button("DECLINE",cx+3,height/2+12,w,27,()->{PartyCheckersState.declineInvite();refresh();});
        }else if(!outgoing.isBlank()){
            button("CANCEL INVITATION",cx-wide/2,height/2+12,wide,27,()->{PartyCheckersState.cancelInvite();refresh();});
        }else{
            var members=members();int per=perPage(),pages=Math.max(1,(members.size()+per-1)/per);
            page=Math.max(0,Math.min(page,pages-1));
            for(int i=0;i<per&&page*per+i<members.size();i++){
                var member=members.get(page*per+i);
                int x=cx-wide/2,y=60+i*31;
                String name=font.plainSubstrByWidth(memberName(member.id()),Math.max(20,wide-90));
                button("        INVITE "+name,x,y,wide,28,()->{PartyCheckersState.invite(member.id());refresh();});
                rows.add(new MemberRow(member,x+3,y+2));
            }
            if(pages>1){
                button("PREV",cx-92,height-55,64,20,()->{page--;refresh();});
                button("NEXT",cx+28,height-55,64,20,()->{page++;refresh();});
            }
        }
        button("BACK TO CHECKERS",cx-75,height-29,150,22,()->Minecraft.getInstance().gui.setScreen(new PartyCheckersScreen()));
    }
    @Override public void tick(){
        super.tick();
        if(PartyCheckersState.hasMatch()){PartyCheckersScreen.open();return;}
        if(!fingerprint.equals(fingerprint()))refresh();
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
        g.fill(0,0,width,height,0xff16141f);
        int unit=Math.max(16,Math.min(40,width/12));
        for(int y=0;y<height;y+=unit)for(int x=0;x<width;x+=unit)
            g.fill(x,y,Math.min(x+unit,width),Math.min(y+unit,height),((x/unit+y/unit)&1)==0?0xff323238:0xff19191f);
        g.fill(0,0,width,48,0xff101521);
        g.fill(0,46,width,48,0xffd8b073);
        g.centeredText(font,Component.literal("CHECKERS • PARTY 1V1"),width/2,12,0xffffd84d);
        g.centeredText(font,Component.literal(PartyGamesRelayClient.hasPartyMembership()?"PARTY "+PartyGamesRelayClient.lobbyCode()+" • INVITE ONE PLAYER":"JOIN OR CREATE YOUR SHARED PARTY"),width/2,29,0xffffffff);
        String incoming=PartyCheckersState.incomingInviter(),outgoing=PartyCheckersState.outgoingTarget();
        if(!incoming.isBlank()){
            g.centeredText(font,Component.literal(memberName(incoming)+" challenged you to Checkers!"),width/2,height/2-26,0xffffd84d);
            g.centeredText(font,Component.literal("Accept to start a private match."),width/2,height/2-10,0xffffffff);
        }else if(!outgoing.isBlank()){
            g.centeredText(font,Component.literal("Waiting for "+memberName(outgoing)),width/2,height/2-15,0xffffd84d);
            g.centeredText(font,Component.literal("They can accept or decline."),width/2,height/2,0xffffffff);
        }else if(PartyGamesRelayClient.hasPartyMembership()&&members().isEmpty()){
            g.centeredText(font,Component.literal("Invite someone to your party first."),width/2,height/2,0xffffffff);
        }else if(PartyGamesRelayClient.hasPartyMembership()&&members().size()>perPage()){
            int pages=(members().size()+perPage()-1)/perPage();
            g.centeredText(font,Component.literal((page+1)+"/"+pages),width/2,height-49,0xffffffff);
        }
        String status=PartyCheckersState.inviteStatus();
        if(!status.isBlank())g.centeredText(font,Component.literal(font.plainSubstrByWidth(status,width-16)),width/2,height-73,0xffffd84d);
        super.extractRenderState(g,mx,my,delta);
        for(var row:rows)PartyGamesMenuScreen.drawPlayerHead(g,row.player(),row.x(),row.y());
    }
    @Override public boolean isPauseScreen(){return false;}
}
