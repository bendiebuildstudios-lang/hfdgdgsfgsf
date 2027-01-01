package uk.bendiebuildstudios.partygames;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Direct invitation to the HG room only. Existing social parties stay untouched. */
final class HungerRoomInviteScreen extends Screen {
    private int page;private List<PartyGamesRelayClient.Player> shown=List.of();private String revision="";
    HungerRoomInviteScreen(){super(Component.literal("Invite to Hunger Games"));}
    @Override protected void init(){
        clearWidgets();var peers=HungerRelay.invitePeers();revision=peers.toString();int count=Math.max(1,(height-70)/25),pages=Math.max(1,(peers.size()+count-1)/count);
        page=Math.max(0,Math.min(page,pages-1));shown=peers.subList(page*count,Math.min(peers.size(),(page+1)*count));int x=width/2-105;
        addRenderableWidget(Button.builder(Component.literal("← BACK"),b->HungerPublicLobby.openScreen()).bounds(10,10,80,22).build());
        for(int i=0;i<shown.size();i++){var p=shown.get(i);addRenderableWidget(Button.builder(Component.literal(p.name()),b->{HungerRelay.invite(p.id());HungerPublicLobby.tell("Hunger Games invite sent to "+p.name()+".");HungerPublicLobby.openScreen();}).bounds(x+25,45+i*25,180,22).build());}
        if(page>0)addRenderableWidget(Button.builder(Component.literal("←"),b->{page--;init();}).bounds(x,height-23,40,20).build());
        if(page+1<pages)addRenderableWidget(Button.builder(Component.literal("→"),b->{page++;init();}).bounds(x+165,height-23,40,20).build());
    }
    @Override public void tick(){super.tick();if(!HungerRelay.host()||HungerRelay.locked()){HungerPublicLobby.openScreen();return;}if(!revision.equals(HungerRelay.invitePeers().toString()))init();}
    @Override public boolean isPauseScreen(){return false;}
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
        g.fill(0,0,width,height,0xff111c34);g.centeredText(font,Component.literal("INVITE ONLINE MOD PLAYERS"),width/2,18,0xfff5db85);
        int x=width/2-105;
        for(int i=0;i<shown.size();i++)try{var p=shown.get(i);var member=new PartyServerLobby.Member(p.name(),UUID.fromString(p.uuid()),false,false);PlayerFaceExtractor.extractRenderState(g,PartyLobbySkins.skin(member),x,46+i*25,20);}catch(RuntimeException ignored){}
        if(shown.isEmpty())g.centeredText(font,Component.literal("No available mod players."),width/2,80,0xffffffff);
        super.extractRenderState(g,mx,my,delta);
    }
}
