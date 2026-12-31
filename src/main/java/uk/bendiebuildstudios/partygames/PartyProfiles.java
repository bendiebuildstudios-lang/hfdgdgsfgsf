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
    private record PublicProfile(int wins,int tier,String pet,String hat,Map<String,PartyProfileStats.Stats> stats){}
    private static final Map<String,PublicProfile> CACHE=new HashMap<>();
    private static final Path PREF=FabricLoader.getInstance().getConfigDir().resolve("party-public-profile.txt");
    private static boolean loaded,sharing=true;
    private static String lobby="";
    private static int counter;
    private static void load(){if(loaded)return;loaded=true;try{if(Files.exists(PREF))sharing=Boolean.parseBoolean(Files.readString(PREF).trim());}catch(Exception ignored){}}
    private static boolean sharing(){load();return sharing;}
    private static void toggle(){load();sharing=!sharing;try{Files.createDirectories(PREF.getParent());Files.writeString(PREF,Boolean.toString(sharing));}catch(Exception ignored){}broadcast();}
    private static PublicProfile own(){return new PublicProfile(CosmeticProfile.wins(),CosmeticProfile.earnedBattlePassTier(),CosmeticProfile.equipped(),CosmeticProfile.equippedAccessory(),PartyProfileStats.decode(PartyProfileStats.encode()));}
    private static String safeId(String s){return s!=null&&s.matches("[a-z0-9_]{0,64}")?s:"";}
    private static void broadcast(){
        if(!PartyGamesRelayClient.isConnected()||PartyGamesRelayClient.lobbyCode().isBlank())return;
        var j=new JsonObject();j.addProperty("visible",sharing());
        if(sharing()){var p=own();j.addProperty("wins",p.wins());j.addProperty("tier",p.tier());j.addProperty("pet",safeId(p.pet()));j.addProperty("hat",safeId(p.hat()));j.add("games",PartyProfileStats.encode());}
        PartyGamesRelayClient.publishPublicProfile(j);
    }
    static void tick(){
        PartyProfileStats.tickCheckers();
        String code=PartyGamesRelayClient.lobbyCode();
        if(!Objects.equals(code,lobby)){lobby=code;CACHE.clear();counter=100;}
        CACHE.keySet().removeIf(id->PartyGamesRelayClient.players().stream().noneMatch(p->p.id().equals(id)));
        if(PartyGamesRelayClient.isConnected()&&++counter>=100){counter=0;broadcast();}
    }
    static void receive(String actor,JsonObject data){
        if(actor==null||actor.isBlank()||PartyGamesRelayClient.players().stream().noneMatch(p->p.id().equals(actor)))return;
        try{if(!data.get("visible").getAsBoolean()){CACHE.remove(actor);return;}
            CACHE.put(actor,new PublicProfile(Math.max(0,data.get("wins").getAsInt()),Math.max(0,Math.min(60,data.get("tier").getAsInt())),safeId(data.get("pet").getAsString()),safeId(data.get("hat").getAsString()),PartyProfileStats.decode(data.has("games")&&data.get("games").isJsonObject()?data.getAsJsonObject("games"):null)));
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
    private static PartyGamesRelayClient.Player relayMember(PartyServerLobby.Member member){
        var candidates=PartyGamesRelayClient.players().stream().filter(p->SharedPartyGame.memberName(p).equalsIgnoreCase(member.name())&&
            (member.uuid()==null||member.uuid().toString().equalsIgnoreCase(p.uuid()))).toList();
        return candidates.size()==1?candidates.get(0):null;
    }
    private static PublicProfile data(PartyServerLobby.Member member){
        if(member.local())return own();
        var p=relayMember(member);return p==null?null:CACHE.get(p.id());
    }
    static boolean developerBadge(PartyServerLobby.Member member){
        if(member.local())return PartyDeveloperRoles.localDeveloper();
        var p=relayMember(member);if(p!=null)return PartyGamesRelayClient.isVerifiedDeveloper(p.id());
        if(PartyGamesRelayClient.players().stream().anyMatch(r->SharedPartyGame.memberName(r).equalsIgnoreCase(member.name())))return false;
        var mc=Minecraft.getInstance();
        if(member.uuid()==null||mc.getConnection()==null)return false;
        // Never mark a claimed party UUID or typed username as a verified developer.
        return mc.getConnection().getOnlinePlayers().stream().anyMatch(info->info.getProfile().id().equals(member.uuid())
            &&info.getProfile().name().equalsIgnoreCase(member.name())&&PartyDeveloperRoles.isDeveloperUuid(info.getProfile().id().toString()));
    }
    static void open(){open(self());}
    static void open(PartyGamesRelayClient.Player p){open(fromRelay(p));}
    static void open(PartyServerLobby.Member member){var mc=Minecraft.getInstance();mc.gui.setScreen(new ProfileScreen(mc.gui.screen(),member));}
    private static final class ProfileScreen extends Screen{
        private final Screen parent;private PartyServerLobby.Member member;private EditBox input;private PartySkinPlayer avatar;private String notice="";private int tab;private Button category;
        ProfileScreen(Screen parent,PartyServerLobby.Member member){super(Component.literal("Player profile"));this.parent=parent;this.member=member;}
        @Override protected void init(){
            input=new EditBox(font,width/2-115,43,160,22,Component.literal("Minecraft username"));input.setMaxLength(16);input.setValue(member.name());addRenderableWidget(input);
            addRenderableWidget(Button.builder(Component.literal("VIEW"),b->{String name=input.getValue().trim();if(!name.matches("[A-Za-z0-9_]{1,16}")){notice="Enter a valid Minecraft username.";return;}member=lookup(name);avatar=null;notice="";tab=0;clearWidgets();init();broadcast();}).bounds(width/2+49,43,66,22).build());
            int split=width/2, available=Math.max(50,width-split-12);
            addRenderableWidget(Button.builder(Component.literal("<"),b->selectTab(-1)).bounds(split+5,88,20,20).build());
            category=Button.builder(Component.literal(tabName()),b->selectTab(1)).bounds(split+27,88,Math.max(15,available-44),20).build();addRenderableWidget(category);
            addRenderableWidget(Button.builder(Component.literal(">"),b->selectTab(1)).bounds(width-25,88,20,20).build());
            addRenderableWidget(Button.builder(Component.literal("BACK"),b->onClose()).bounds(8,height-28,71,21).build());
            if(member.local())addRenderableWidget(Button.builder(Component.literal(sharing()?"SHARE MY PROFILE: ON":"SHARE MY PROFILE: OFF"),b->{toggle();b.setMessage(Component.literal(sharing()?"SHARE MY PROFILE: ON":"SHARE MY PROFILE: OFF"));}).bounds(width-152,height-28,144,21).build());
        }
        private String tabName(){return tab==0?"BINGO":switch(PartyProfileStats.GAMES[tab-1]){
            case "HUNGER_GAMES"->"HUNGER GAMES";
            case "ROCK_PAPER_SCISSORS"->"ROCK PAPER SCISSORS";
            default->PartyProfileStats.GAMES[tab-1].replace('_',' ');
        };}
        private void selectTab(int delta){tab=Math.floorMod(tab+delta,PartyProfileStats.GAMES.length+1);category.setMessage(Component.literal(font.plainSubstrByWidth(tabName(),Math.max(8,category.getWidth()-10))));}
        @Override public void onClose(){Minecraft.getInstance().gui.setScreen(parent);}
        @Override public boolean isPauseScreen(){return false;}
        @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float d){
            g.fill(0,0,width,height,0xff121127);int accent=PassArt.palette[CosmeticProfile.tint(false)];
            for(int i=0;i<32;i++)g.fill(0,i*height/32,width,(i+1)*height/32,((68-i*2)<<24)|(accent&0xffffff));
            g.fill(0,0,width,35,0xff16132b);g.fill(0,34,width,36,accent);
            g.centeredText(font,Component.literal("PLAYER PROFILE"),width/2,13,0xffffcf58);
            g.centeredText(font,Component.literal(member.name()+(developerBadge(member)?"   [DEVELOPER]":"")),width/2,72,developerBadge(member)?0xffffcf58:0xffffffff);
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
                String[] lines;
                int textWidth=Math.max(1,width-split-10);
                if(tab==0){
                    lines=new String[]{"BINGO WINS: "+p.wins(),"PASS TIER: "+p.tier()+" / 60","PET: "+(p.pet().isBlank()?"NONE":p.pet().replace('_',' ')),"HAT: "+(p.hat().isBlank()?"NONE":p.hat().replace('_',' '))};
                    // Keep the owned companion in the profile on compact GUI scales
                    // rather than dropping the preview entirely below 251 pixels.
                    int available=height-38-116;
                    float scale=Math.min(.65f,Math.min((width-split)*.42f/108f,available/134f));
                    if(!p.pet().isBlank()&&width-split>=120&&scale>=.20f){
                        int petW=Math.round(108*scale),petH=Math.round(134*scale);
                        int left=width-petW-5,top=116+Math.max(0,(available-petH)/2);
                        PartyGamesGameScreen.drawPetPreviewAt(g,font,left,top,left+petW/2,top+petH/2,scale,p.pet(),p.hat(),"",false);
                        textWidth=Math.max(1,left-split-9);
                    }
                }else{
                    var stat=p.stats().get(PartyProfileStats.GAMES[tab-1]);
                    if(stat==null)lines=new String[]{"STATS NOT AVAILABLE","This player may use an older mod."};
                    else if(tab==1)lines=new String[]{"MATCHES: "+stat.played(),"WINS: "+stat.wins(),"KILLS: "+stat.kills()};
                    else lines=new String[]{"MATCHES: "+stat.played(),"WINS: "+stat.wins()};
                }
                for(int i=0;i<lines.length&&116+i*14<height-34;i++)g.text(font,Component.literal(font.plainSubstrByWidth(lines[i],textWidth)),split+4,116+i*14,0xffffffff);
            }else{
                g.text(font,Component.literal("PROFILE NOT SHARED"),split+4,116,0xffffcf58);
                g.text(font,Component.literal("Skin preview only"),split+4,133,0xffffffff);
                g.text(font,Component.literal("Join the same mod party"),split+4,150,0xffb7b4ce);
            }
            if(!notice.isBlank())g.centeredText(font,Component.literal(notice),width/2,height-45,0xffffcf58);
            super.extractRenderState(g,mx,my,d);
        }
    }
}
