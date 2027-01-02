package uk.bendiebuildstudios.partygames;

import java.util.ArrayList;
import java.util.List;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Choose a specific online mod player for a private, independent Checkers match. */
final class PartyCheckersInviteScreen extends Screen {
    private int page;
    private String fingerprint="";
    private final List<MemberRow> rows=new ArrayList<>();
    private record MemberRow(PartyGamesRelayClient.Player player,int x,int y){}

    PartyCheckersInviteScreen(){super(Component.literal("Checkers 1v1"));}
    private List<PartyGamesRelayClient.Player> members(){
        return PartyExperienceRelay.peers();
    }
    static LiteralArgumentBuilder<FabricClientCommandSource> inviteCommand(){
        return ClientCommands.literal("invite").then(ClientCommands.argument("player",StringArgumentType.word())
            .suggests((c,b)->{for(var p:PartyExperienceRelay.peers())if(p.name().toLowerCase(java.util.Locale.ROOT).startsWith(b.getRemainingLowerCase()))b.suggest(p.name());return b.buildFuture();})
            .executes(c->{
                String name=StringArgumentType.getString(c,"player");
                var matches=PartyExperienceRelay.peers().stream().filter(p->p.name().equalsIgnoreCase(name)).toList();
                if(matches.size()!=1){c.getSource().sendFeedback(Component.literal("Choose one exact online mod player."));return 0;}
                boolean ok=PartyCheckersState.invite(matches.get(0).id());
                c.getSource().sendFeedback(Component.literal(PartyCheckersState.inviteStatus()));
                if(ok)PartyCheckersScreen.openInvitations();
                return ok?1:0;
            }));
    }
    private String memberName(String id){
        var roster=PartyExperienceRelay.players();
        for(int i=0;i<roster.size();i++){
            var member=roster.get(i);
            if(!member.id().equals(id))continue;
            String label=SharedPartyGame.memberName(member);
            return label.isBlank()||label.equalsIgnoreCase("Player")?"Player "+(i+1):label;
        }
        return "Player";
    }
    private String fingerprint(){
        return PartyExperienceRelay.ready()+"|"+
            PartyCheckersState.incomingInviter()+"|"+PartyCheckersState.outgoingTarget()+"|"+
            PartyCheckersState.inviteStatus()+"|"+members().stream().map(p->p.id()+":"+p.name()+":"+PartyExperienceRelay.unavailable(p.id())).toList();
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
        if(!incoming.isBlank()){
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
                boolean busy=PartyExperienceRelay.unavailable(member.id());
                var invite=Button.builder(Component.literal("        "+(busy?"BUSY • ":"INVITE ")+name),b->{PartyCheckersState.invite(member.id());refresh();}).bounds(x,y,wide,28).build();
                invite.active=!busy&&PartyCheckersState.canInvite(member.id());addRenderableWidget(invite);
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
        g.centeredText(font,Component.literal("INVITE AN ONLINE MOD PLAYER"),width/2,29,0xffffffff);
        String incoming=PartyCheckersState.incomingInviter(),outgoing=PartyCheckersState.outgoingTarget();
        if(!incoming.isBlank()){
            g.centeredText(font,Component.literal(memberName(incoming)+" challenged you to Checkers!"),width/2,height/2-26,0xffffd84d);
            g.centeredText(font,Component.literal("Accept to start a private match."),width/2,height/2-10,0xffffffff);
        }else if(!outgoing.isBlank()){
            g.centeredText(font,Component.literal("Waiting for "+memberName(outgoing)),width/2,height/2-15,0xffffd84d);
            g.centeredText(font,Component.literal("They can accept or decline."),width/2,height/2,0xffffffff);
        }else if(members().isEmpty()){
            g.centeredText(font,Component.literal(PartyExperienceRelay.ready()?"No other mod players are online.":"Connecting to online players…"),width/2,height/2,0xffffffff);
        }else if(members().size()>perPage()){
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
