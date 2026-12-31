package uk.bendiebuildstudios.partygames;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.platform.NativeImage;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.entity.player.PlayerModelType;

/** Real vanilla humanoid model with a configurable user-supplied skin, not a second animal. */
public final class PartyNpcPet extends PartySkinPlayer {
    private static final HttpClient HTTP=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
    private static final Map<String,PlayerSkin> SKINS=new ConcurrentHashMap<>();
    private static final Set<String> PENDING=ConcurrentHashMap.newKeySet();
    private static final Map<String,Long> RETRY_AT=new ConcurrentHashMap<>();
    private final String pet;
    public PartyNpcPet(ClientLevel level,String pet){
        super(level,new GameProfile(UUID.nameUUIDFromBytes(("party-pet:"+pet).getBytes(java.nio.charset.StandardCharsets.UTF_8)),pet.length()>16?pet.substring(0,16):pet));
        this.pet=pet;
    }
    private String skinSource(){
        if(pet.equals("screen_host")||pet.equals("tutorial_british")){
            String selected=PartyBingoNpc.screenSkin();
            if(!selected.isBlank())return selected;
            if(PartyGamesGameState.mode==PartyGamesGameState.Mode.BRITISH_90)return BRITISH;
            if(PartyGamesGameState.mode==PartyGamesGameState.Mode.IMAGE_5X5&&PartyGamesGameState.imageTheme==PartyGamesImageTheme.Theme.FORTNITE)return FORTNITE;
            return "";
        }
        if(pet.startsWith("caller_")){
            String configured=PartyBingoNpc.callerSkin();
            if(!configured.isBlank())return configured;
            return "";
        }
        if(pet.startsWith("launcher_"))return GameLaunchers.skinSource(pet.substring(9));
        String value=CosmeticProfile.npcSkin(pet);
        return pet.equals("deadpool_pet")&&value.isBlank()?CosmeticProfile.npcSkin("deadpool"):value;
    }
    private static final String BRITISH="https://cdn.discordapp.com/attachments/1031835444226310196/1587937607562825940/aed9b4f551dec7c1.png?ex=6b36c1a4&is=6b357024&hm=ff998bfc6f24dc9cbaf745db95f8c6e2784562b0cda5f7987da38813540bff37&";
    private static final String FORTNITE="https://cdn.discordapp.com/attachments/1031835444226310196/1587939750877204542/jonesythefirst.png?ex=6b36c3a3&is=6b357223&hm=19d25281dd951a62a12ce7ab0da3a057d13426fb5155b10f1bea4be7648e609f&";
    private static final Identifier DEADPOOL_TEXTURE=Identifier.fromNamespaceAndPath("partygames","textures/entity/npc/deadpool.png");
    private static final PlayerSkin DEADPOOL_SKIN=PlayerSkin.insecure(new ClientAsset.Texture(){
        public Identifier id(){return DEADPOOL_TEXTURE;}
        public Identifier texturePath(){return DEADPOOL_TEXTURE;}
    },null,null,PlayerModelType.WIDE);
    private PlayerSkin fallbackSkin(){
        return "deadpool_pet".equals(pet)?DEADPOOL_SKIN:net.minecraft.client.resources.DefaultPlayerSkin.get(getUUID());
    }
    @Override public PlayerSkin getSkin(){
        if(pet==null)return super.getSkin();
        final String url;
        try{url=skinSource();}catch(RuntimeException invalidConfig){return fallbackSkin();}
        if(url==null||url.isBlank())return fallbackSkin();
        PlayerSkin cached=SKINS.get(url);
        if(cached!=null)return cached;
        if(System.currentTimeMillis()>=RETRY_AT.getOrDefault(url,0L)&&PENDING.add(url)){
            try{
                URI uri=URI.create(url);
                if(uri.getHost()==null||!("https".equalsIgnoreCase(uri.getScheme())||"http".equalsIgnoreCase(uri.getScheme())))
                    throw new IllegalArgumentException("Invalid NPC image URL");
                HTTP.sendAsync(HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(12)).GET().build(),
                    HttpResponse.BodyHandlers.ofInputStream()).whenComplete((response,error)->{
                        RETRY_AT.put(url,System.currentTimeMillis()+30_000L);
                        if(error!=null||response==null){PENDING.remove(url);return;}
                        try(var input=response.body()){
                            if(response.statusCode()!=200)return;
                            byte[] bytes=input.readNBytes(262145);
                            if(bytes.length>262144)return;
                            var img=NativeImage.read(new java.io.ByteArrayInputStream(bytes));
                            if(img.getWidth()!=64||img.getHeight()!=64){img.close();return;}
                            try{
                                Minecraft.getInstance().execute(()->{
                                    DynamicTexture texture=null;
                                    try{
                                        Identifier id=Identifier.fromNamespaceAndPath("partygames","npcskins/"+UUID.nameUUIDFromBytes(url.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
                                        texture=new DynamicTexture(()->"Party NPC "+pet,img);
                                        Minecraft.getInstance().getTextureManager().register(id,texture);
                                        ClientAsset.Texture skin=new ClientAsset.Texture(){
                                            public Identifier id(){return id;}
                                            public Identifier texturePath(){return id;}
                                        };
                                        SKINS.put(url,PlayerSkin.insecure(skin,null,null,PlayerModelType.WIDE));
                                    }catch(RuntimeException ignored){
                                        if(texture==null)img.close();else texture.close();
                                    }
                                });
                            }catch(RuntimeException stopped){img.close();}
                        }catch(Exception ignored){}finally{PENDING.remove(url);}
                    });
            }catch(RuntimeException invalidRequest){
                // A bad/expired configured skin may fall back, but must never
                // break the menu entity extraction or blacklist every NPC.
                RETRY_AT.put(url,System.currentTimeMillis()+30_000L);PENDING.remove(url);
            }
        }
        return fallbackSkin();
    }
}
