package uk.bendiebuildstudios.partygames;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Search the live player list and send the real server's invite command on selection. */
final class PartyServerInviteScreen extends Screen {
    private record Player(String name,String uuid,boolean live,String shard){}
    private final PartyServerLobbyScreen parent;
    private final List<Button> buttons=new ArrayList<>();
    private final List<Player> visible=new ArrayList<>();
    private EditBox input;
    private Button previous,next,typed;
    private String query="";
    private int page,pages=1,left,panelWidth,rows;
    PartyServerInviteScreen(PartyServerLobbyScreen parent){super(Component.literal("Invite to party"));this.parent=parent;}
    private Button add(String label,int x,int y,int w,int h,Runnable action){
        var b=Button.builder(Component.literal(label),ignored->action.run()).bounds(x,y,w,h).build();
        addRenderableWidget(b);return b;
    }
    @Override protected void init(){
        clearWidgets();buttons.clear();visible.clear();panelWidth=Math.min(360,width-20);left=(width-panelWidth)/2;
        input=new EditBox(font,left+9,38,panelWidth-18,21,Component.literal("Search player name"));
        input.setMaxLength(16);input.setValue(query);addRenderableWidget(input);
        rows=Math.max(1,(height-121)/25);
        for(int i=0;i<rows;i++){
            final int index=i;
            buttons.add(add("",left+36,65+i*25,panelWidth-45,22,()->{if(index<visible.size())invite(visible.get(index).name());}));
        }
        previous=add("<",left+9,height-51,28,18,()->{page--;update();});
        next=add(">",left+panelWidth-37,height-51,28,18,()->{page++;update();});
        add("Back",left+9,height-27,66,20,this::onClose);
        typed=add(parent.hungerLobby()?"Add typed name":"Invite typed name",left+panelWidth-126,height-27,117,20,()->invite(input.getValue().trim()));
        update();
    }
    private boolean eligible(String name){
        var mc=Minecraft.getInstance();
        return name.matches("[A-Za-z0-9_]{1,16}")&&mc.player!=null&&!name.equalsIgnoreCase(mc.player.getGameProfile().name())&&
            parent.roster().stream().noneMatch(m->m.name().equalsIgnoreCase(name));
    }
    private void update(){
        String value=input.getValue();if(!query.equals(value)){query=value;page=0;}
        String term=query.trim().toLowerCase(Locale.ROOT);
        var connection=Minecraft.getInstance().getConnection();
        List<Player> all=new ArrayList<>();
        if(connection!=null)for(var info:connection.getOnlinePlayers()){
            var p=info.getProfile();
            if(eligible(p.name())&&p.name().toLowerCase(Locale.ROOT).contains(term))all.add(new Player(p.name(),p.id().toString(),true,""));
        }
        // Only ordinary server party invitations may use last-seen cross-shard names;
        // Hunger Games roster choices continue to come from the current live tab.
        if(!parent.hungerLobby()){
            var seen=new TreeSet<String>(String.CASE_INSENSITIVE_ORDER);for(Player p:all)seen.add(p.name());
            for(var p:NetworkPlayerScanner.cachedProfiles())if(eligible(p.name())&&p.name().toLowerCase(Locale.ROOT).contains(term)&&seen.add(p.name()))
                all.add(new Player(p.name(),p.uuid().toString(),p.live(),p.shard()));
        }
        all.sort(Comparator.comparing(Player::live).reversed().thenComparing(Player::name,String.CASE_INSENSITIVE_ORDER));
        pages=Math.max(1,(all.size()+rows-1)/rows);page=Math.max(0,Math.min(page,pages-1));
        visible.clear();visible.addAll(all.subList(Math.min(all.size(),page*rows),Math.min(all.size(),(page+1)*rows)));
        for(int i=0;i<buttons.size();i++){
            var b=buttons.get(i);b.visible=i<visible.size();b.active=b.visible;
            if(b.visible){Player p=visible.get(i);b.setMessage(Component.literal((parent.hungerLobby()?"Add ":"Invite ")+p.name()+(p.live()?"":" [last seen "+p.shard()+"]")));}
        }
        previous.active=page>0;next.active=page+1<pages;typed.active=eligible(query.trim());
    }
    private void invite(String name){
        if(!eligible(name))return;
        var mc=Minecraft.getInstance();
        if(mc.getConnection()==null||mc.player==null)return;
        if(parent.hungerLobby()){
            if(!PartyMinigameState.addHungerFromLobby(name))return;
        }else mc.player.connection.sendCommand("party invite "+name);
        parent.inviteRequested(name);
        mc.gui.setScreen(parent);
    }
    @Override public void tick(){super.tick();if(input!=null)update();}
    @Override public void onClose(){Minecraft.getInstance().gui.setScreen(parent);}
    @Override public boolean isPauseScreen(){return false;}
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
        g.fill(0,0,width,height,0xff101d30);
        PartyHudStyle.panel(g,left,8,panelWidth,height-16,PartyHudStyle.MINT);
        g.centeredText(font,Component.literal(parent.hungerLobby()?"ADD PLAYER TO HUNGER GAMES":"INVITE A PLAYER"),width/2,20,PartyHudStyle.TEXT);
        for(int i=0;i<visible.size();i++){
            var p=visible.get(i);
            PartyGamesGameScreen.drawCompactHead(g,new PartyGamesRelayClient.Player(p.uuid(),p.name(),false,p.uuid()),left+12,68+i*25,16);
        }
        if(visible.isEmpty())g.centeredText(font,Component.literal("No matching players"),width/2,75,PartyHudStyle.MUTED);
        g.centeredText(font,Component.literal(page+1+" / "+pages),width/2,height-46,PartyHudStyle.MUTED);
        super.extractRenderState(g,mx,my,delta);
    }
}
