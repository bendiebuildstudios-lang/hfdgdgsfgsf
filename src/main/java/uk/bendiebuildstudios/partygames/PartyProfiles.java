package uk.bendiebuildstudios.partygames;

import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;
import java.nio.file.*;
import java.util.*;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.PlayerSkin;

/** Read-only public game profile. Only explicitly public cosmetic fields are
 * exchanged with participants in the existing mod relay party. */
final class PartyProfiles {
    private record PublicProfile(int wins,int tier,String pet,String hat){}
    private static final Map<String,PublicProfile> CACHE=new HashMap<>();
    private static final Path PREF=FabricLoader.getInstance().getConfigDir().resolve("party-public-profile.txt");
    private static boolean loaded,sharing=true;
    private static String lobby="";
    private static int counter;
    private static void load(){if(loaded)return;loaded=true;try{if(Files.exists(PREF))sharing=Boolean.parseBoolean(Files.readString(PREF).trim());}catch(Exception ignored){}}
    private static boolean sharing(){load();return sharing;}
    private static void toggle(){load();sharing=!sharing;try{Files.createDirectories(PREF.getParent());Files.writeString(PREF,Boolean.toString(sharing));}catch(Exception ignored){}broadcast();}
    private static PublicProfile own(){return new PublicProfile(CosmeticProfile.wins(),CosmeticProfile.earnedBattlePassTier(),CosmeticProfile.equipped(),CosmeticProfile.equippedAccessory());}
    private static String safeId(String s){return s!=null&&s.matches("[a-z0-9_]{0,64}")?s:"";}
    private static void broadcast(){
        if(!PartyGamesRelayClient.isConnected()||PartyGamesRelayClient.lobbyCode().isBlank())return;
        var j=new JsonObject();j.addProperty("visible",sharing());
        if(sharing()){var p=own();j.addProperty("wins",p.wins());j.addProperty("tier",p.tier());j.addProperty("pet",safeId(p.pet()));j.addProperty("hat",safeId(p.hat()));}
        PartyGamesRelayClient.publishPublicProfile(j);
    }
    static void tick(){
        String code=PartyGamesRelayClient.lobbyCode();
        if(!Objects.equals(code,lobby)){lobby=code;CACHE.clear();counter=100;}
        if(PartyGamesRelayClient.isConnected()&&++counter>=100){counter=0;broadcast();}
    }
    static void receive(String actor,JsonObject data){
        if(actor==null||actor.isBlank()||PartyGamesRelayClient.players().stream().noneMatch(p->p.id().equals(actor)))return;
        try{if(!data.get("visible").getAsBoolean()){CACHE.remove(actor);return;}
            CACHE.put(actor,new PublicProfile(Math.max(0,data.get("wins").getAsInt()),Math.max(0,Math.min(60,data.get("tier").getAsInt())),safeId(data.get("pet").getAsString()),safeId(data.get("hat").getAsString())));
        }catch(RuntimeException ignored){}
    }
    private static PartyServerLobby.Member self(){
        var mc=Minecraft.getInstance();var p=mc.player;return p==null?new PartyServerLobby.Member(mc.getUser().getName(),null,true,true):new PartyServerLobby.Member(p.getGameProfile().name(),p.getUUID(),true,true);
    }
    private static PartyServerLobby.Member lookup(String name){
        var mc=Minecraft.getInstance();if(name.equalsIgnoreCase(self().name()))return self();
        for(var p:PartyGamesRelayClient.players())if(SharedPartyGame.memberName(p).equalsIgnoreCase(name))return fromRelay(p);
        if(mc.getConnection()!=null)for(var p:mc.getConnection().getOnlinePlayers())if(p.getProfile().name().equalsIgnoreCase(name))return new PartyServerLobby.Member(p.getProfile().name(),p.getProfile().id(),false,false);
        return new PartyServerLobby.Member(name,null,false,false);
    }
    private static PartyServerLobby.Member fromRelay(PartyGamesRelayClient.Player p){
        UUID uuid=null;try{uuid=UUID.fromString(p.uuid());}catch(RuntimeException ignored){}
        return new PartyServerLobby.Member(SharedPartyGame.memberName(p),uuid,p.host(),p.id().equals(PartyGamesRelayClient.playerId()));
    }
    private static PublicProfile data(PartyServerLobby.Member member){
        if(member.local())return own();
        for(var p:PartyGamesRelayClient.players())if((member.uuid()!=null&&member.uuid().toString().equalsIgnoreCase(p.uuid()))||SharedPartyGame.memberName(p).equalsIgnoreCase(member.name()))return CACHE.get(p.id());
        return null;
    }
    static void open(){open(self());}
    static void open(PartyGamesRelayClient.Player p){open(fromRelay(p));}
    static void open(PartyServerLobby.Member member){var mc=Minecraft.getInstance();mc.gui.setScreen(new ProfileScreen(mc.gui.screen(),member));}
    private static final class ProfileScreen extends Screen{
        private final Screen parent;private PartyServerLobby.Member member;private EditBox input;private PartySkinPlayer avatar;private String notice="";
        ProfileScreen(Screen parent,PartyServerLobby.Member member){super(Component.literal("Player profile"));this.parent=parent;this.member=member;}
        @Override protected void init(){
            input=new EditBox(font,width/2-115,43,160,22,Component.literal("Minecraft username"));input.setMaxLength(16);input.setValue(member.name());addRenderableWidget(input);
            addRenderableWidget(Button.builder(Component.literal("VIEW"),b->{String name=input.getValue().trim();if(!name.matches("[A-Za-z0-9_]{1,16}")){notice="Enter a valid Minecraft username.";return;}member=lookup(name);avatar=null;notice="";broadcast();}).bounds(width/2+49,43,66,22).build());
            addRenderableWidget(Button.builder(Component.literal("BACK"),b->onClose()).bounds(8,height-28,71,21).build());
            if(member.local())addRenderableWidget(Button.builder(Component.literal(sharing()?"SHARE MY PROFILE: ON":"SHARE MY PROFILE: OFF"),b->{toggle();b.setMessage(Component.literal(sharing()?"SHARE MY PROFILE: ON":"SHARE MY PROFILE: OFF"));}).bounds(width-152,height-28,144,21).build());
        }
        @Override public void onClose(){Minecraft.getInstance().gui.setScreen(parent);}
        @Override public boolean isPauseScreen(){return false;}
        @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float d){
            g.fill(0,0,width,height,0xff121127);int accent=PassArt.palette[CosmeticProfile.tint(false)];
            for(int i=0;i<32;i++)g.fill(0,i*height/32,width,(i+1)*height/32,((68-i*2)<<24)|(accent&0xffffff));
            g.fill(0,0,width,35,0xff16132b);g.fill(0,34,width,36,accent);
            g.centeredText(font,Component.literal("PLAYER PROFILE"),width/2,13,0xffffcf58);
            g.centeredText(font,Component.literal(member.name()),width/2,72,0xffffffff);
            var mc=Minecraft.getInstance();int split=width/2;
            if(mc.level!=null){try{
                UUID id=PartyLobbySkins.previewId(member);
                if(avatar==null||avatar.level()!=mc.level||!avatar.getUUID().equals(id)){
                    avatar=new PartySkinPlayer(mc.level,new GameProfile(id,member.name().length()>16?member.name().substring(0,16):member.name())){
                        @Override public PlayerSkin getSkin(){return PartyLobbySkins.skin(member);}
                    };
                }
                PartyGamesGameScreen.drawPlayerPreviewSafe(g,8,86,split-9,height-38,Math.max(9,Math.min(65,(height-119)/2)),mx,my,avatar);
            }catch(RuntimeException ignored){}}
            var p=data(member);
            if(p!=null){
                String[] lines={"BINGO WINS: "+p.wins(),"PASS TIER: "+p.tier()+" / 60","PET: "+(p.pet().isBlank()?"NONE":p.pet().replace('_',' ')),"HAT: "+(p.hat().isBlank()?"NONE":p.hat().replace('_',' '))};
                for(int i=0;i<lines.length;i++)g.text(font,Component.literal(font.plainSubstrByWidth(lines[i],Math.max(1,width-split-10))),split+4,95+i*17,0xffffffff);
                if(!p.pet().isBlank()&&height>221)PartyGamesGameScreen.drawPetPreviewAt(g,font,split+Math.max(0,(width-split-96)/2),height-112,split+45,height-77,.65f,p.pet(),p.hat(),"",false);
            }else{
                g.text(font,Component.literal("PROFILE NOT SHARED"),split+4,95,0xffffcf58);
                g.text(font,Component.literal("Skin preview only"),split+4,113,0xffffffff);
                g.text(font,Component.literal("Join the same mod party"),split+4,130,0xffb7b4ce);
            }
            if(!notice.isBlank())g.centeredText(font,Component.literal(notice),width/2,height-45,0xffffcf58);
            super.extractRenderState(g,mx,my,d);
        }
    }
}
