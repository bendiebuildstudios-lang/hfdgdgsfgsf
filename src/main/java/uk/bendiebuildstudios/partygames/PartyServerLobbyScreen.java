package uk.bendiebuildstudios.partygames;

import com.mojang.authlib.GameProfile;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.monster.cubemob.Slime;
import net.minecraft.world.item.ItemStack;

/** A Minecraft party showroom with models drawn outside the world. */
final class PartyServerLobbyScreen extends Screen {
    private final Map<String,RemotePlayer> avatars=new HashMap<>();
    private int page;
    private static final int INK=0xff121c2e,ICE=0xffacf5f5,GOLD=0xffffdf7b,WHITE=0xfff2f7ff;
    PartyServerLobbyScreen(){super(Component.literal("Server party"));}
    private int capacity(){return Math.max(1,Math.min(5,(width-24)/104));}
    private int pages(){return Math.max(1,(PartyServerLobby.members().size()+capacity()-1)/capacity());}
    void refreshMembers(){page=Math.max(0,Math.min(page,pages()-1));avatars.clear();init();}
    @Override protected void init(){
        clearWidgets();
        addRenderableWidget(Button.builder(Component.literal("Refresh party"),b->PartyServerLobby.refresh()).bounds(12,height-32,100,22).build());
        addRenderableWidget(Button.builder(Component.literal("Back"),b->onClose()).bounds(width-78,height-32,66,22).build());
        if(pages()>1){
            var prev=Button.builder(Component.literal("<"),b->{page--;init();}).bounds(width/2-39,height-32,22,22).build();
            var next=Button.builder(Component.literal(">"),b->{page++;init();}).bounds(width/2+17,height-32,22,22).build();
            prev.active=page>0;next.active=page+1<pages();addRenderableWidget(prev);addRenderableWidget(next);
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
        for(int y=-ry;y<=ry;y++){
            int span=Math.round(rx*(float)Math.sqrt(Math.max(0,1-(y/(float)ry)*(y/(float)ry))));
            g.fill(cx-span,cy+y,cx+span+1,cy+y+1,color);
        }
    }
    private RemotePlayer model(PartyServerLobby.Member member){
        var mc=Minecraft.getInstance();if(mc.level==null)return null;
        var existing=avatars.get(member.name());
        if(existing!=null&&existing.level()==mc.level)return existing;
        UUID id=member.uuid()!=null?member.uuid():UUID.nameUUIDFromBytes(("party:"+member.name()).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        var avatar=new RemotePlayer(mc.level,new GameProfile(id,member.name())){
            @Override public PlayerSkin getSkin(){
                var client=Minecraft.getInstance();
                if(member.local()&&client.player!=null)return client.player.getSkin();
                var info=client.getConnection()==null?null:client.getConnection().getPlayerInfo(id);
                return info!=null?info.getSkin():DefaultPlayerSkin.get(id);
            }
        };
        avatar.setId(-22000-avatars.size());avatars.put(member.name(),avatar);return avatar;
    }
    private void pet(GuiGraphicsExtractor g,PartyServerLobby.Member member,int cx,int floor,int slot,float phase){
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
        int size=Math.max(6,Math.min(Math.min(20,slot/5),(floor-90)/2));
        if(id.equals("ender_dragon"))size=Math.max(4,size/4);
        if(id.equals("enderman"))size=Math.max(8,size*3/4);
        int x=cx+slot/4,y=floor-3;
        PartyGamesGameScreen.drawPlayerPreviewSafe(g,x-slot/4,Math.max(94,y-62),x+slot/4,y+2,size,x+(int)(Math.sin(phase+2)*9),y-29,mob);
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
        int ground=Math.max(90,height-65);
        for(int y=0;y<height;y+=2){
            int colour=blend(0xff111b37,0xff31586b,Math.min(1,y/(float)Math.max(1,ground)));
            if(y>ground)colour=blend(0xff273a4b,0xff101a2d,(y-ground)/(float)Math.max(1,height-ground));
            g.fill(0,y,width,Math.min(height,y+2),colour);
        }
        // Stage lighting, tiled steps and a warm rim light give the showroom its own identity.
        for(int i=0;i<10;i++){
            int half=Math.max(1,width/2-i*width/22);
            g.fill(width/2-half,ground-5-i*3,width/2+half,ground-3-i*3,0x1c9de9ef);
        }
        g.fill(0,0,width,45,INK);g.fill(0,44,width,46,0xff49cbbd);
        g.text(font,Component.literal("PARTY GAMES"),12,9,ICE);
        g.pose().pushMatrix();g.pose().scale(1.5f,1.5f);
        g.text(font,Component.literal("YOUR PARTY"),8,15,WHITE);g.pose().popMatrix();
        String detail=PartyServerLobby.status();
        g.text(font,Component.literal(font.plainSubstrByWidth(detail,Math.max(50,width-24))),12,51,ICE);
        List<PartyServerLobby.Member> all=PartyServerLobby.members();
        int start=page*capacity(),count=Math.min(capacity(),Math.max(0,all.size()-start));
        int slot=Math.min(168,(width-20)/Math.max(1,count)),modelSize=Math.max(8,Math.min(slot*5/12,(ground-98)*4/9));
        float time=(System.currentTimeMillis()%12000)/1000f;
        for(int i=0;i<count;i++){
            var member=all.get(start+i);
            int cx=width/2+(2*i-count+1)*slot/2;
            int floor=ground-3+(member.local()?4:-5);
            int rx=Math.min(65,slot/2-5),ry=Math.max(4,rx/5);
            int pulse=(int)(Math.sin(time*2+i)*12)+25;
            ellipse(g,cx,floor+4,rx+2,ry+2,0xff111c2b);
            ellipse(g,cx,floor,rx,ry,member.local()?0xff59cbbc:0xff668796);
            ellipse(g,cx,floor-1,rx-3,Math.max(2,ry-2),member.local()?0xff9ceee3:0xff375666);
            ellipse(g,cx,floor-1,Math.max(2,rx-9),Math.max(2,ry-3),(pulse<<24)|0xffffff);
            String label=member.name();
            centered(g,font.plainSubstrByWidth(label,slot-12),cx,69,member.local()?ICE:WHITE);
            String role=member.leader()?"PARTY LEADER":member.local()?"YOU":member.uuid()==null?"SKIN UNAVAILABLE":"PARTY MEMBER";
            centered(g,role,cx,81,member.leader()?GOLD:0xff9dbbce);
            try{
                var avatar=model(member);
                int sway=(int)(Math.sin(time*.8+i)*12),bob=(int)Math.round(Math.sin(time*1.3+i));
                var companion=PartyServerLobby.companion(member);
                int px=cx-(companion!=null&&!companion.pet().isBlank()?slot/9:0);
                PartyGamesGameScreen.drawPlayerPreviewSafe(g,px-slot/2+8,94,px+slot/2-8,floor+bob,modelSize,px+sway,(94+floor)/2+9,avatar);
                pet(g,member,cx,floor,slot,time+i);
            }catch(RuntimeException ignored){}
        }
        if(count==0)centered(g,PartyServerLobby.waiting()?"Waiting for the server...":"No party members to display",width/2,height/2,WHITE);
        g.fill(0,height-43,width,height,INK);
        if(pages()>1)centered(g,(page+1)+"/"+pages(),width/2,height-24,WHITE);
        if(PartyServerLobby.waiting())centered(g,"Refreshing...",width/2,height-51,GOLD);
        else if(width>=400)centered(g,"Companions sync with others using this party screen",width/2,height-51,0xffa4c4d2);
        super.extractRenderState(g,mx,my,delta);
    }
}
