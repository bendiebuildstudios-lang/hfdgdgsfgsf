package uk.bendiebuildstudios.partygames;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** One page for public HG discovery, lobby membership, duo selection, and map voting. */
final class HungerLobbyScreen extends Screen {
    private String revision="";
    private int playerPage;
    HungerLobbyScreen(){super(Component.literal("Hunger Games / BR Lobby"));}
    private void add(String label,int x,int y,int w,Runnable action,boolean enabled){
        var b=Button.builder(Component.literal(font.plainSubstrByWidth(label,Math.max(8,w-8))),ignored->action.run()).bounds(x,y,w,22).build();
        b.active=enabled;addRenderableWidget(b);
    }
    private String state(){
        return HungerPublicLobby.active()+"|"+HungerPublicLobby.creating()+"|"+HungerPublicLobby.joining()+"|"+HungerPublicLobby.duos()+"|"+HungerPublicLobby.publicLobby()+"|"+HungerPublicLobby.maps()+"|"+HungerPublicLobby.votes()+"|"+HungerPublicLobby.partners()+"|"+HungerPublicLobby.invites()+"|"+HungerRelay.players()+"|"+PartyExperienceRelay.hgPublic()+"|"+HungerRelay.room()+'|'+HungerRelay.invitation()+'|'+HungerRelay.invitationName()+"|"+HungerPublicLobby.localMaps()+"|"+HungerPublicLobby.localVote()+"|"+HungerPublicLobby.localDuos()+"|"+PracticeBots.roster();
    }
    @Override protected void init(){
        clearWidgets();revision=state();
        int w=Math.min(620,width-22),l=(width-w)/2,half=(w-15)/2;
        add("← BACK",l,12,75,PartyGamesMenuScreen::openMinigames,true);
        if(!HungerPublicLobby.active()){
            boolean connected=HungerRelay.connected();
            boolean free=!connected&&!HungerPublicLobby.creating()&&!HungerPublicLobby.joining();
            add(connected?"OPEN PARTY LOBBY":"CREATE MULTIPLAYER",l,47,half,HungerPublicLobby::create,(!connected||HungerRelay.host())&&!HungerPublicLobby.creating()&&!HungerPublicLobby.joining());
            add(HungerPublicLobby.localDuos()?"PRACTICE: DUOS":"PRACTICE: SOLOS",l+half+15,47,half,HungerPublicLobby::toggleLocalDuos,free);
            var listings=PartyExperienceRelay.hgPublic();
            int y=95,right=l+half+15;
            if(HungerRelay.invitation()){add("ACCEPT "+HungerRelay.invitationName(),l,y,half*2/3,HungerPublicLobby::acceptInvite,free);add("NO",l+half*2/3+2,y,half-half*2/3-2,HungerRelay::decline,true);y+=25;}
            for(var entry:listings.entrySet()){
                if(y>height-35)break;
                var p=PartyExperienceRelay.players().stream().filter(a->a.id().equals(entry.getKey())).findFirst().orElse(null);if(p==null)continue;
                add("JOIN "+p.name()+" • "+entry.getValue()+" players",l,y,half,()->HungerPublicLobby.requestJoin(entry.getKey()),free);
                y+=25;
            }
            y=95;
            for(var map:HungerPublicLobby.localMaps()){
                add((map.equals(HungerPublicLobby.localVote())?"✓ ":"")+map,right,y,half,()->HungerPublicLobby.localVote(map),free);
                y+=24;
            }
            add("START LOCAL PRACTICE",right,height-31,half,HungerPublicLobby::launchLocal,free&&!HungerPublicLobby.localMaps().isEmpty());
            return;
        }
        boolean host=HungerRelay.host();
        if(host){
            add(HungerPublicLobby.publicLobby()?"PUBLIC • TURN OFF":"PRIVATE • GO PUBLIC",l,47,half,HungerPublicLobby::togglePublic,true);
            add(HungerPublicLobby.duos()?"DUOS":"SOLOS",l+half+15,47,half,HungerPublicLobby::toggleDuos,true);
        }
        String me=HungerPublicLobby.self();
        var roster=HungerRelay.players();
        String mate=HungerPublicLobby.partners().get(me);
        int right=l+half+15;
        int y=95;
        for(String map:HungerPublicLobby.maps()){
            long count=HungerPublicLobby.votes().values().stream().filter(map::equals).count();
            add((map.equals(HungerPublicLobby.votes().get(me))?"✓ ":"")+map+" ["+count+"]",right,y,half,()->HungerPublicLobby.action("vote",map),true);
            y+=24;
        }
        if(HungerPublicLobby.duos()&&mate!=null){
            add("LEAVE DUO",l,95,half,()->HungerPublicLobby.action("unpair",""),true);
        } else if(HungerPublicLobby.duos()){
            var players=roster.stream().filter(p->!p.id().equals(me)).toList();
            int per=Math.max(1,(height-147)/24);
            playerPage=Math.min(playerPage,Math.max(0,(players.size()-1)/per));
            int py=95;
            for(int i=playerPage*per;i<Math.min(players.size(),(playerPage+1)*per);i++){
                var p=players.get(i);String id=p.id();String name=SharedPartyGame.memberName(p);
                if(me.equals(HungerPublicLobby.invites().get(id))){
                    add("ACCEPT "+name,l,py,half*2/3,()->HungerPublicLobby.action("accept",id),true);
                    add("NO",l+half*2/3+2,py,half-half*2/3-2,()->HungerPublicLobby.action("decline",id),true);
                }else{
                    boolean paired=HungerPublicLobby.partners().containsKey(id);
                    boolean sent=id.equals(HungerPublicLobby.invites().get(me));
                    add((paired?"PAIRED: ":sent?"INVITED: ":"INVITE ")+name,l,py,half,()->HungerPublicLobby.action("invite",id),!paired&&!sent);
                }
                py+=24;
            }
            if(players.size()>per){
                add("←",l,height-49,half/2-2,()->{playerPage--;init();},playerPage>0);
                add("→",l+half/2,height-49,half/2,()->{playerPage++;init();},(playerPage+1)*per<players.size());
            }
        }
        if(host){
            add("LOCK VOTE & WARP",right,height-51,half,HungerPublicLobby::launch,!HungerPublicLobby.maps().isEmpty());
            add("CLOSE LOBBY",l,height-24,half,()->{HungerPublicLobby.closeLobby();init();},true);
            add("INVITE ONLINE PLAYER",right,height-24,half,()->Minecraft.getInstance().gui.setScreen(new HungerRoomInviteScreen()),true);
        }else{
            add("LEAVE HG LOBBY",right,height-24,half,()->{HungerPublicLobby.closeLobby();init();},true);
        }
    }
    @Override public void tick(){
        super.tick();
        if(PartyMinigameState.active()&&PartyMinigameState.game()==PartyMinigameState.Game.HUNGER_GAMES){Minecraft.getInstance().gui.setScreen(null);return;}
        String now=state();if(!now.equals(revision))init();
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
        int w=Math.min(620,width-22),l=(width-w)/2,half=(w-15)/2;
        g.fill(0,0,width,height,0xff111c34);
        g.fill(l,39,l+w,height-4,0xff243e54);
        g.centeredText(font,Component.literal("HUNGER GAMES / BR"),width/2,21,0xfff5db85);
        if(!HungerPublicLobby.active()){
            g.text(font,Component.literal("OPEN PUBLIC LOBBIES"),l,80,0xffacf5f5);
            int right=l+half+15;
            g.text(font,Component.literal("LOCAL PRACTICE • VOTE FOR MAP"),right,80,0xffacf5f5);
            if(PartyExperienceRelay.hgPublic().isEmpty()&&!HungerRelay.invitation())g.text(font,Component.literal(font.plainSubstrByWidth("No public lobbies.",half)),l,100,0xffdceaf6);
            if(HungerPublicLobby.localMaps().isEmpty())g.text(font,Component.literal(font.plainSubstrByWidth("Create with /hgmap create <name>",half)),right,100,0xffffdf7b);
            else if(height>=205){
                g.text(font,Component.literal(font.plainSubstrByWidth(PracticeBots.roster().size()+" local practice bots",half)),right,170,0xffdceaf6);
                g.text(font,Component.literal(font.plainSubstrByWidth("Aim at floor: /hg addbot [name]",half)),right,181,0xffacf5f5);
            }
            if(HungerPublicLobby.creating()||HungerPublicLobby.joining())g.text(font,Component.literal("Connecting..."),l,height-18,0xffffdf7b);
        }else{
            var mate=HungerPublicLobby.partners().get(HungerPublicLobby.self());
            String name=HungerRelay.players().stream().filter(p->p.id().equals(mate)).map(SharedPartyGame::memberName).findFirst().orElse("");
            String label=HungerPublicLobby.duos()?(mate==null?"CHOOSE YOUR DUO":"DUO: "+name):"SOLO LOBBY";
            g.text(font,Component.literal(font.plainSubstrByWidth(label,half)),l,80,0xffacf5f5);
            g.text(font,Component.literal("VOTE FOR MAP"),l+half+15,80,0xffacf5f5);
            if(HungerPublicLobby.maps().isEmpty())g.text(font,Component.literal(font.plainSubstrByWidth("Host needs configured arenas.",half)),l+half+15,97,0xffffdf7b);
            if(!HungerRelay.host())g.centeredText(font,Component.literal("Waiting for the host to lock the vote."),width/2,height-44,0xfff2f7ff);
            else g.centeredText(font,Component.literal(HungerRelay.players().size()+" players • podiums required after warp"),width/2,height-65,0xfff2f7ff);
        }
        super.extractRenderState(g,mx,my,delta);
    }
}
