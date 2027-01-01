package uk.bendiebuildstudios.partygames;

import com.mojang.authlib.GameProfile;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.monster.cubemob.Slime;
import net.minecraft.world.item.ItemStack;
import net.minecraft.client.input.MouseButtonEvent;

/** Client-only showroom for the server's real party. */
final class PartyServerLobbyScreen extends Screen {
    private final Map<String,RemotePlayer> avatars=new HashMap<>();
    private int overflowPage;
    private boolean emoteMenu;
    private String notice="";
    private long noticeUntil;
    private static final int INK=0xff121c2e,ICE=0xffacf5f5,GOLD=0xffffdf7b,WHITE=0xfff2f7ff;
    private final boolean hunger,shared,openedWhileWaiting;
    PartyServerLobbyScreen(){this(false,false);}
    PartyServerLobbyScreen(boolean hunger){this(hunger,false);}
    PartyServerLobbyScreen(boolean hunger,boolean shared){super(Component.literal(hunger?"Hunger Games lobby":shared?"Party Games lobby":"Server party"));this.hunger=hunger;this.shared=shared;this.openedWhileWaiting=hunger&&PartyMinigameState.hungerLobbyActive();}
    boolean serverLobby(){return !hunger&&!shared;}
    boolean hungerLobby(){return hunger;}
    List<PartyServerLobby.Member> roster(){return hunger?PartyMinigameState.hungerLobbyMembers():shared?SharedPartyGame.roster():PartyServerLobby.members();}
    private List<PartyServerLobby.Member> members(){
        if(!hunger)return roster();
        var team=PartyMinigameState.hungerLocalTeam();
        return team.stream().map(p->roster().stream().filter(m->m.name().equalsIgnoreCase(p.name)).findFirst().orElse(null)).filter(java.util.Objects::nonNull).toList();
    }
    private List<PartyLobbyLayout.Slot> slots(){
        if(!hunger)return PartyLobbyLayout.slots(width,height,members().size());
        int count=PartyMinigameState.hungerDuos()?2:1, floor=Math.max(82,height-54),radius=Math.max(15,Math.min(68,width/7)),size=Math.max(8,Math.min(radius,Math.max(10,(floor-76)/2)));
        List<PartyLobbyLayout.Slot> result=new ArrayList<>();
        for(int i=0;i<count;i++){int x=width/2+(count==1?0:(i==0?-1:1)*(radius+11));result.add(new PartyLobbyLayout.Slot(i,x,floor,radius,Math.max(4,radius/5),size,false));}
        return List.copyOf(result);
    }
    private int overflowRows(){return Math.max(1,(height-112)/17);}
    private int overflowPages(){return Math.max(1,(Math.max(0,members().size()-8)+overflowRows()-1)/overflowRows());}
    private void add(String label,int x,int y,int w,int h,Runnable action){
        addRenderableWidget(Button.builder(Component.literal(label),b->action.run()).bounds(x,y,w,h).build());
    }
    void refreshMembers(){
        overflowPage=Math.max(0,Math.min(overflowPage,overflowPages()-1));
        avatars.keySet().removeIf(name->members().stream().noneMatch(m->m.name().equals(name)));
        init();
    }
    void inviteRequested(String name){notice="Invite requested for "+name;noticeUntil=System.currentTimeMillis()+6000;}
    private void openInvite(){emoteMenu=false;Minecraft.getInstance().gui.setScreen(new PartyServerInviteScreen(this));}
    @Override protected void init(){
        clearWidgets();
        int bw=Math.max(44,Math.min(96,(width-34)/4));
        if(hunger){
            if(PartyMinigameState.manageHungerLobby()&&!PartyMinigameState.independentHungerRound()){
                add(PartyMinigameState.hungerDuos()?"DUOS":"SOLOS",8,height-32,bw,22,()->{PartyMinigameState.setHungerDuos(!PartyMinigameState.hungerDuos());init();});
                add("Add player +",14+bw,height-32,bw,22,this::openInvite);
            }
            if(!PartyMinigameState.independentHungerRound()&&PartyGamesRelayClient.isConnected()&&!PartyMinigameState.soloTest())add("Copy code",width-14-2*bw,height-32,bw,22,()->Minecraft.getInstance().keyboardHandler.setClipboard(PartyGamesRelayClient.lobbyCode()));
            add("Enter arena",width-8-bw,height-32,bw,22,()->Minecraft.getInstance().gui.setScreen(null));
            return;
        }
        if(shared){
            if(SharedPartyGame.host()){add("Change game",8,height-32,bw,22,SharedPartyGame::picker);add("Play",14+bw,height-32,bw,22,SharedPartyGame::play);}
            if(PartyGamesRelayClient.isConnected())add("Copy code",width-14-2*bw,height-32,bw,22,()->Minecraft.getInstance().keyboardHandler.setClipboard(PartyGamesRelayClient.lobbyCode()));
            else {add("Create party",8,height-57,bw,22,()->PartyGamesRelayClient.createLobby(Minecraft.getInstance().getUser().getName()));add("Join code",width-14-2*bw,height-32,bw,22,PartyGamesMenuScreen::openJoinParty);}
            add("Home",width-8-bw,height-32,bw,22,()->Minecraft.getInstance().gui.setScreen(new PartyGamesMenuScreen()));return;
        }
        add("Refresh",8,height-32,bw,22,PartyServerLobby::refresh);
        add("Invite +",14+bw,height-32,bw,22,this::openInvite);
        add("Emote",width-14-2*bw,height-32,bw,22,()->{emoteMenu=!emoteMenu;init();});
        add("Back",width-8-bw,height-32,bw,22,this::onClose);
        int count=members().size();
        for(var slot:slots())if(!emoteMenu&&slot.index()>=count){
            int size=slot.rear()?17:23;
            add("+",slot.x()-size/2,slot.floor()-size-9,size,size,this::openInvite);
        }
        if(emoteMenu){
            String[] labels={"Wave","Dance","Celebrate"},ids={"wave","dance","celebrate"};
            int x=Math.max(8,width-182),y=height-112;
            for(int i=0;i<labels.length;i++){
                final String kind=ids[i];
                add(labels[i],x+6,y+5+i*21,160,19,()->{PartyServerLobby.emote(kind);emoteMenu=false;init();});
            }
        }
        if(overflowPages()>1){
            int inset=PartyLobbyLayout.overflowInset(width,count);
            var prev=Button.builder(Component.literal("<"),b->{overflowPage--;init();}).bounds(7,height-76,18,17).build();
            var next=Button.builder(Component.literal(">"),b->{overflowPage++;init();}).bounds(inset-24,height-76,18,17).build();
            prev.active=overflowPage>0;next.active=overflowPage+1<overflowPages();addRenderableWidget(prev);addRenderableWidget(next);
        }
    }
    @Override public boolean isPauseScreen(){return false;}
    private void centered(GuiGraphicsExtractor g,String label,int x,int y,int colour){g.centeredText(font,Component.literal(label),x,y,colour);}
    private static int blend(int a,int b,float t){
        int r=(int)(((a>>16)&255)*(1-t)+((b>>16)&255)*t);
        int g=(int)(((a>>8)&255)*(1-t)+((b>>8)&255)*t);
        int v=(int)((a&255)*(1-t)+(b&255)*t);
        return 0xff000000|r<<16|g<<8|v;
    }
    private void ellipse(GuiGraphicsExtractor g,int cx,int cy,int rx,int ry,int color){
        rx=Math.max(1,rx);ry=Math.max(1,ry);
        for(int y=-ry;y<=ry;y++){
            int span=Math.round(rx*(float)Math.sqrt(Math.max(0,1-(y/(float)ry)*(y/(float)ry))));
            g.fill(cx-span,cy+y,cx+span+1,cy+y+1,color);
        }
    }
    private void gradientEllipse(GuiGraphicsExtractor g,int x,int y,int rx,int ry,int upper,int lower){
        rx=Math.max(1,rx);ry=Math.max(1,ry);
        for(int dy=-ry;dy<=ry;dy++){
            float fraction=dy/(float)ry;
            int span=Math.round(rx*(float)Math.sqrt(Math.max(0,1-fraction*fraction)));
            g.fill(x-span,y+dy,x+span+1,y+dy+1,blend(upper,lower,(fraction+1)*.5f));
        }
    }
    private void podiumGlow(GuiGraphicsExtractor g,PartyLobbyLayout.Slot s,float time){
        int x=s.x(),y=s.floor(),rx=s.radiusX(),ry=s.radiusY(),height=Math.max(14,s.modelSize()*2/3);
        int pulse=3+(int)(Math.sin(time*2+s.index())*3);
        // Soft light behind the character's feet. Empty bays never emit light.
        for(int row=0;row<height;row+=3){
            float t=1-row/(float)height;
            int alpha=Math.max(2,(int)(t*t*(30+pulse)));
            int half=Math.max(2,(int)((rx*.60f)*(1-row/(float)height*.18f)));
            g.fill(x-half,y-row-2,x+half+1,y-row+1,(alpha<<24)|0x26cfe8);
            g.fill(x-half/2,y-row-2,x+half/2+1,y-row+1,((alpha/2)<<24)|0x76ebff);
        }
        ellipse(g,x,y+ry+3,rx+4,ry+4,0x162fe5ff);
        ellipse(g,x,y+ry+4,rx*2/3,Math.max(2,ry/2),0x1941ccff);
    }
    private void podium(GuiGraphicsExtractor g,PartyLobbyLayout.Slot s,boolean occupied,boolean local,float time){
        int x=s.x(),y=s.floor(),rx=s.radiusX(),ry=s.radiusY();
        int thick=Math.max(3,Math.min(7,rx/8)),rim=Math.max(3,rx/10);
        // Thick, bevelled graphite housing with a brushed-alloy face.
        ellipse(g,x,y+thick+2,rx+3,ry+2,0x76101a28);
        gradientEllipse(g,x,y+thick,rx,ry,0xff263e58,0xff080f1d);
        gradientEllipse(g,x,y+thick/2,rx,ry,0xff7995ac,0xff273c53);
        gradientEllipse(g,x,y,rx,ry,0xff4c647c,0xff15283e);
        gradientEllipse(g,x,y-1,rx-2,ry-1,0xffa4b8c9,0xff3b566d);
        gradientEllipse(g,x,y-1,rx-rim,ry-2,0xff0c1b2a,0xff354c60);
        if(occupied){
            int pulse=10+(int)(Math.sin(time*2+s.index())*8);
            ellipse(g,x,y-1,rx-rim-1,ry-2,0xff128eae);
            gradientEllipse(g,x,y-1,rx-rim-3,ry-3,0xffe3ffff,0xff15d2f1);
            gradientEllipse(g,x,y-1,rx-2*rim,ry-4,local?0xfff1ffff:0xffcefbff,0xff69eaff);
            ellipse(g,x,y-1,rx+1,ry+1,((Math.max(4,pulse))<<24)|0x21d8ff);
        }else{
            gradientEllipse(g,x,y-1,rx-rim-2,ry-3,0xff354a5d,0xff1c2c40);
            gradientEllipse(g,x,y-1,rx-2*rim,ry-4,0xff4b6579,0xff293c50);
        }
    }
    private RemotePlayer model(PartyServerLobby.Member member){
        var mc=Minecraft.getInstance();if(mc.level==null)return null;
        UUID id=PartyLobbySkins.previewId(member);
        var existing=avatars.get(member.name());
        if(existing!=null&&existing.level()==mc.level&&existing.getUUID().equals(id))return existing;
        var avatar=new PartySkinPlayer(mc.level,new GameProfile(id,member.name())){
            @Override public PlayerSkin getSkin(){
                return PartyLobbySkins.skin(member);
            }
        };
        avatar.setId(-22000-avatars.size());avatars.put(member.name(),avatar);return avatar;
    }
    private void pet(GuiGraphicsExtractor g,PartyServerLobby.Member member,PartyLobbyLayout.Slot slot,float phase){
        var companion=PartyServerLobby.companion(member);
        if(companion==null||companion.pet().isBlank())return;
        String id=companion.pet();
        String accessory=id.equals("wolf")?"wolf_dye_"+companion.dye():"";
        var mob=PartyGamesGameScreen.previewMob(id,accessory);
        if(mob==null)return;
        PartyPetHats.setHat(mob,"",id);
        mob.setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);
        if(mob instanceof Wolf wolf)wolf.setInSittingPose(false);
        if(mob instanceof Slime slime)slime.setSize(1,true);
        int size=slot.petSize();
        if(id.equals("ender_dragon"))size=Math.max(4,size/4);
        else if(id.equals("enderman")||id.equals("villager")||CosmeticProfile.isNpcPet(id))size=Math.max(6,size*2/3);
        int x=slot.petX(),y=slot.feet()-1;
        float bodyHeight=mob.getBbHeight();
        int halfHeight=Math.max(4,Math.round(bodyHeight*size*.5f));
        int halfWidth=Math.max(7,slot.radiusX()/2);
        PartyGamesGameScreen.drawPlayerPreviewSafe(g,x-halfWidth,y-2*halfHeight-3,x+halfWidth,y+3,size,
            x+(int)(Math.sin(phase+2)*12),y-halfHeight,mob);
        var effect=PartyServerLobby.action(member,true);
        if(effect!=null){
            double t=effect.age()/3000.0;
            for(int i=0;i<8;i++){
                double angle=i*2.399+t*3;
                int px=x+(int)(Math.cos(angle)*(size*.34+t*size*.60));
                int py=y-halfHeight-(int)(t*size*1.5+Math.sin(angle)*size*.33);
                PartyGamesGameScreen.drawPartyParticle(g,effect.kind(),px,py);
            }
        }
    }
    private void avatar(GuiGraphicsExtractor g,PartyServerLobby.Member member,PartyLobbyLayout.Slot slot,float time){
        var avatar=model(member);if(avatar==null)return;
        int x=slot.x(),floor=slot.feet(),size=slot.modelSize(),top=slot.avatarTop();
        int sway=(int)(Math.sin(time*.8+slot.index())*12),lift=0,shift=0;
        avatar.attackAnim=0;
        var motion=PartyServerLobby.action(member,false);
        if(motion!=null){
            double t=motion.age()/1000.0;
            switch(motion.kind()){
                case "wave" -> {sway+=(int)(Math.sin(t*5)*22);avatar.attackAnim=(float)(.45+.42*Math.sin(t*8));}
                case "dance" -> {
                    shift=(int)(Math.sin(t*6)*size*.13);lift=(int)(Math.abs(Math.sin(t*6))*size*.16);
                    sway+=(int)(Math.sin(t*6)*size*1.4);
                    avatar.attackAnim=(float)(.45+.4*Math.sin(t*11));
                }
                case "celebrate" -> {
                    lift=(int)(Math.abs(Math.sin(t*4))*size*.35);
                    sway+=(int)(Math.sin(t*3)*size*.55);
                    avatar.attackAnim=(float)(.50+.4*Math.sin(t*8));
                }
                default -> {}
            }
        }
        x+=shift;top-=lift;floor-=lift;
        PartyGamesGameScreen.drawPlayerPreviewSafe(g,x-slot.radiusX(),top-3,x+slot.radiusX(),floor+3,size,x+sway,(top+floor)/2,avatar);
        String label=member.name();
        int labelW=slot.radiusX()*2-4,nameY=slot.nameY()-lift;
        g.fill(x-Math.min(labelW,font.width(label)+8)/2,nameY-2,x+Math.min(labelW,font.width(label)+8)/2+1,nameY+10,0xd01b2e42);
        centered(g,font.plainSubstrByWidth(label,labelW-5),x,nameY,member.leader()?GOLD:WHITE);
    }
    private void overflow(GuiGraphicsExtractor g,List<PartyServerLobby.Member> all){
        int inset=PartyLobbyLayout.overflowInset(width,all.size());
        if(inset==0)return;
        int start=8+overflowPage*overflowRows(),end=Math.min(all.size(),start+overflowRows());
        PartyHudStyle.panel(g,5,62,inset-10,22+Math.max(0,end-start)*17,0xff8db3cf);
        g.text(font,Component.literal("+"+(all.size()-8)+" members"),10,69,ICE);
        for(int i=start;i<end;i++){
            var m=all.get(i);int y=83+(i-start)*17;
            PlayerFaceExtractor.extractRenderState(g,PartyLobbySkins.skin(m),10,y,12);
            g.text(font,Component.literal(font.plainSubstrByWidth(m.name(),inset-34)),25,y+2,m.leader()?GOLD:WHITE);
        }
        if(overflowPages()>1)centered(g,(overflowPage+1)+"/"+overflowPages(),inset/2,height-72,WHITE);
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
        int ground=Math.max(80,height-70);
        for(int y=0;y<height;y+=2){
            int colour=blend(0xff111b37,0xff31586b,Math.min(1,y/(float)Math.max(1,ground)));
            if(y>ground)colour=blend(0xff273a4b,0xff101a2d,(y-ground)/(float)Math.max(1,height-ground));
            g.fill(0,y,width,Math.min(height,y+2),colour);
        }
        for(int i=0;i<11;i++){
            int half=Math.max(1,width/2-i*width/25);
            g.fill(width/2-half,ground+2-i*4,width/2+half,ground+4-i*4,0x1c9de9ef);
        }
        List<PartyServerLobby.Member> all=members();
        float time=(System.currentTimeMillis()%12000)/1000f;
        for(var slot:slots()){
            boolean occupied=slot.index()<all.size();
            var member=occupied?all.get(slot.index()):null;
            if(occupied)podiumGlow(g,slot,time);
            podium(g,slot,occupied,member!=null&&member.local(),time);
            if(member==null)continue;
            try{avatar(g,member,slot,time);pet(g,member,slot,time+slot.index());}catch(RuntimeException ignored){}
        }
        g.fill(0,0,width,45,INK);g.fill(0,44,width,46,0xff49cbbd);
        g.text(font,Component.literal(hunger?"HUNGER GAMES / BR":shared?SharedPartyGame.caption():"PARTY GAMES"),12,9,ICE);
        g.pose().pushMatrix();g.pose().scale(1.5f,1.5f);
        g.text(font,Component.literal(hunger?(PartyMinigameState.hungerDuos()?"YOUR DUO":"SOLO LOBBY"):"YOUR PARTY"),8,15,WHITE);g.pose().popMatrix();
        String detail=hunger?roster().size()+" players • Hunger Games":shared?roster().size()+" players • "+(PartyGamesRelayClient.isConnected()?"Code "+PartyGamesRelayClient.lobbyCode()+" • Share to join":"Create or join a party"):(PartyServerLobby.waiting()?"Refreshing...":PartyServerLobby.status());
        g.text(font,Component.literal(font.plainSubstrByWidth(detail,Math.max(50,width-24))),12,51,ICE);
        if(hunger){
            int per=Math.max(1,Math.min(10,(width-20)/23));var roster=roster();
            for(int i=0;i<Math.min(20,roster.size());i++){var m=roster.get(i);PlayerFaceExtractor.extractRenderState(g,PartyLobbySkins.skin(m),width-23-(i%per)*23,5+(i/per)*23,18);}
        }else overflow(g,all);
        g.fill(0,height-39,width,height,INK);
        if(System.currentTimeMillis()<noticeUntil)centered(g,notice,width/2,height-48,GOLD);
        for(var slot:slots())if(slot.index()<all.size()&&all.get(slot.index()).local()&&
                !CosmeticProfile.equipped().isBlank()&&slot.petHit(mx,my)&&!emoteMenu){
            int y=Math.min(height-48,slot.floor()+6);
            centered(g,"Pet",slot.petX(),y,ICE);
        }
        if(emoteMenu)PartyHudStyle.panel(g,Math.max(8,width-182),height-112,172,70,PartyHudStyle.MINT);
        super.extractRenderState(g,mx,my,delta);
    }
    @Override public void tick(){super.tick();if(hunger&&(!PartyMinigameState.active()||PartyMinigameState.game()!=PartyMinigameState.Game.HUNGER_GAMES))SharedPartyGame.open();else if(hunger&&openedWhileWaiting&&(!PartyMinigameState.hungerLobbyActive()||!PartyMinigameState.waitingForHungerPlayers()))Minecraft.getInstance().gui.setScreen(null);else if(shared&&SharedPartyGame.bingoLobby())SharedPartyGame.open();}
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean twice){
        if(super.mouseClicked(e,twice))return true;
        if(e.button()!=0||emoteMenu)return false;
        var all=members();
        if(!CosmeticProfile.equipped().isBlank())for(var slot:slots())if(slot.index()<all.size()&&all.get(slot.index()).local()&&slot.petHit(e.x(),e.y())){
            PartyServerLobby.petReaction();return true;
        }
        if(hunger){int per=Math.max(1,Math.min(10,(width-20)/23));var roster=roster();
            for(int i=0;i<Math.min(20,roster.size());i++){int x=width-23-(i%per)*23,y=5+(i/per)*23;if(e.x()>=x&&e.x()<x+18&&e.y()>=y&&e.y()<y+18){PartyProfiles.open(roster.get(i));return true;}}
        }
        for(var slot:slots())if(slot.index()<all.size()&&Math.abs(e.x()-slot.x())<=slot.radiusX()&&e.y()>=slot.avatarTop()-12&&e.y()<=slot.floor()+5){PartyProfiles.open(all.get(slot.index()));return true;}
        return false;
    }
}
