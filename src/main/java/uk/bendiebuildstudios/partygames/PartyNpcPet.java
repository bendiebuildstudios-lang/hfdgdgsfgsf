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
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.entity.player.PlayerModelType;

/** Real vanilla humanoid model with a configurable user-supplied skin, not a second animal. */
public final class PartyNpcPet extends RemotePlayer {
    private static final HttpClient HTTP=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
    private static final Map<String,PlayerSkin> SKINS=new ConcurrentHashMap<>();
    private static final Set<String> PENDING=ConcurrentHashMap.newKeySet();
    private static final Map<String,Long> RETRY_AT=new ConcurrentHashMap<>();
    private final String pet;
    public PartyNpcPet(ClientLevel level,String pet){
        super(level,new GameProfile(UUID.nameUUIDFromBytes(("party-pet:"+pet).getBytes(java.nio.charset.StandardCharsets.UTF_8)),pet.length()>16?pet.substring(0,16):pet));
        this.pet=pet;
    }
    @Override public PlayerSkin getSkin(){
        String url=pet.startsWith("caller_")?PartyBingoNpc.skinUrl():CosmeticProfile.npcSkin(pet);
        if(url.isBlank())return super.getSkin();
        PlayerSkin cached=SKINS.get(url);
        if(cached!=null)return cached;
        if(System.currentTimeMillis()>=RETRY_AT.getOrDefault(url,0L)&&PENDING.add(url)){
            HTTP.sendAsync(HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(12)).GET().build(),
                HttpResponse.BodyHandlers.ofInputStream()).whenComplete((response,error)->{
                    RETRY_AT.put(url,System.currentTimeMillis()+30_000L);
                    if(error!=null||response==null){PENDING.remove(url);return;}
                    try(var input=response.body()){
                        if(response.statusCode()!=200)return;
                        byte[] bytes=input.readNBytes(262145);
                        if(bytes.length>262144)return;
                        var img=NativeImage.read(new java.io.ByteArrayInputStream(bytes));
                        if(img.getWidth()!=64||img.getHeight()!=64){img.close();return;}
                        Minecraft.getInstance().execute(()->{
                            Identifier id=Identifier.fromNamespaceAndPath("partygames","npcskins/"+UUID.nameUUIDFromBytes(url.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
                            Minecraft.getInstance().getTextureManager().register(id,new DynamicTexture(()->"Party NPC "+pet,img));
                            ClientAsset.Texture skin=new ClientAsset.Texture(){
                                public Identifier id(){return id;}
                                public Identifier texturePath(){return id;}
                            };
                            SKINS.put(url,PlayerSkin.insecure(skin,null,null,PlayerModelType.WIDE));
                        });
                    }catch(Exception ignored){}finally{PENDING.remove(url);}
                });
        }
        return super.getSkin();
    }
}
